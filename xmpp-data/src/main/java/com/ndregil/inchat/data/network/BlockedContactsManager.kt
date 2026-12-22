package com.ndregil.inchat.data.network

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jivesoftware.smack.tcp.XMPPTCPConnection
import org.jivesoftware.smackx.blocking.BlockingCommandManager
import org.jxmpp.jid.impl.JidCreate

class BlockedContactsManager(
    context: Context,
    private val connectionManager: XmppConnectionManager,
    initialAccountJid: String = ""
) {
    companion object {
        private const val TAG = "BlockedContactsManager"
        private const val PREFS_NAME = "inchat_blocked_contacts"
        private const val KEY_BLOCKED_JIDS = "blocked_jids"

        fun isJidBlocked(context: Context, accountJid: String, jid: String?): Boolean {
            if (jid.isNullOrBlank()) return false
            val bare = jid.trim().substringBefore("/").lowercase()
            if (bare.isBlank()) return false
            val cleanAccount = accountJid.trim().substringBefore("/").lowercase()
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val key = if (cleanAccount.isBlank()) KEY_BLOCKED_JIDS else "blocked_jids_$cleanAccount"
            val raw = prefs.getStringSet(key, emptySet()) ?: emptySet()
            return raw.any { it.trim().substringBefore("/").lowercase() == bare }
        }

        fun isJidBlocked(context: Context, jid: String?): Boolean {
            if (jid.isNullOrBlank()) return false
            val bare = jid.trim().substringBefore("/").lowercase()
            if (bare.isBlank()) return false
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return prefs.all.any { (key, value) ->
                (key == KEY_BLOCKED_JIDS || key.startsWith("blocked_jids_")) &&
                    (value as? Set<*>)?.any {
                        (it as? String)?.trim()?.substringBefore("/")?.lowercase() == bare
                    } == true
            }
        }
    }

    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var currentAccountJid: String = initialAccountJid.trim().lowercase().substringBefore("/")

    fun setActiveAccount(accountJid: String) {
        currentAccountJid = accountJid.trim().lowercase().substringBefore("/")
        _blockedJids.value = loadPersistedBlockedJids()
    }

    fun clearAccountData(accountJid: String) {
        val clean = accountJid.trim().lowercase().substringBefore("/")
        if (clean.isNotBlank()) {
            prefs.edit().remove("blocked_jids_$clean").apply()
            if (clean == currentAccountJid) {
                _blockedJids.value = emptySet()
            }
        }
    }

    private fun getPrefsKey(): String {
        return if (currentAccountJid.isBlank()) KEY_BLOCKED_JIDS else "blocked_jids_$currentAccountJid"
    }

    private val _blockedJids = MutableStateFlow<Set<String>>(loadPersistedBlockedJids())
    val blockedJids: StateFlow<Set<String>> = _blockedJids.asStateFlow()

    private fun loadPersistedBlockedJids(): Set<String> {
        val raw = prefs.getStringSet(getPrefsKey(), emptySet()) ?: emptySet()
        return raw.map { it.trim().substringBefore("/").lowercase() }
            .filter { it.isNotBlank() }
            .toSet()
    }

    private fun persistBlockedJids(jids: Set<String>) {
        prefs.edit().putStringSet(getPrefsKey(), jids).apply()
    }

    fun isBlocked(jid: String?): Boolean {
        if (jid.isNullOrBlank()) return false
        val bare = jid.trim().substringBefore("/").lowercase()
        return _blockedJids.value.contains(bare)
    }

    fun syncWithServer(connection: XMPPTCPConnection?) {
        if (connection == null || !connection.isAuthenticated) return
        scope.launch {
            try {
                val blockingManager = BlockingCommandManager.getInstanceFor(connection)
                if (blockingManager.isSupportedByServer) {
                    val serverList = blockingManager.blockList
                    val serverJids = serverList.map { it.asBareJid().toString().lowercase() }.toSet()
                    val merged = _blockedJids.value + serverJids
                    _blockedJids.value = merged
                    persistBlockedJids(merged)

                    val missingOnServer = _blockedJids.value - serverJids
                    if (missingOnServer.isNotEmpty()) {
                        val toBlock = missingOnServer.mapNotNull {
                            runCatching { JidCreate.from(it) }.getOrNull()
                        }
                        if (toBlock.isNotEmpty()) {
                            blockingManager.blockContacts(toBlock)
                        }
                    }
                    Log.i(TAG, "[$currentAccountJid] Synced XEP-0191 block list: ${merged.size} blocked JIDs.")
                }
            } catch (e: Exception) {
                Log.w(TAG, "[$currentAccountJid] Failed to sync XEP-0191 block list: ${e.message}")
            }
        }
    }

    suspend fun blockContact(jid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanJid = jid.trim().substringBefore("/").lowercase()
        if (cleanJid.isBlank()) return@withContext Result.failure(IllegalArgumentException("Empty JID"))

        val connection = connectionManager.getRawConnection()
        if (connection == null || !connection.isConnected || !connection.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("Not connected to server."))
        }

        try {
            val blockingManager = BlockingCommandManager.getInstanceFor(connection)
            if (blockingManager.isSupportedByServer) {
                val jidObj = JidCreate.from(cleanJid)
                blockingManager.blockContacts(listOf(jidObj))
            }
        } catch (e: Exception) {
            Log.w(TAG, "[$currentAccountJid] Could not send block stanza to server for $cleanJid: ${e.message}")
            return@withContext Result.failure(e)
        }

        val updated = _blockedJids.value + cleanJid
        _blockedJids.value = updated
        persistBlockedJids(updated)
        Result.success(Unit)
    }

    suspend fun unblockContact(jid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanJid = jid.trim().substringBefore("/").lowercase()
        if (cleanJid.isBlank()) return@withContext Result.failure(IllegalArgumentException("Empty JID"))

        val connection = connectionManager.getRawConnection()
        if (connection == null || !connection.isConnected || !connection.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("Not connected to server."))
        }

        try {
            val blockingManager = BlockingCommandManager.getInstanceFor(connection)
            if (blockingManager.isSupportedByServer) {
                val jidObj = JidCreate.from(cleanJid)
                blockingManager.unblockContacts(listOf(jidObj))
            }
        } catch (e: Exception) {
            Log.w(TAG, "[$currentAccountJid] Could not send unblock stanza to server for $cleanJid: ${e.message}")
            return@withContext Result.failure(e)
        }

        val updated = _blockedJids.value - cleanJid
        _blockedJids.value = updated
        persistBlockedJids(updated)
        Result.success(Unit)
    }
}
