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

/**
 * Manages blocked XMPP contacts using local persistent storage and XEP-0191 (Blocking Command)
 * when supported by the connected XMPP server.
 */
class BlockedContactsManager(
    context: Context,
    private val connectionManager: XmppConnectionManager
) {
    companion object {
        private const val TAG = "BlockedContactsManager"
        private const val PREFS_NAME = "inchat_blocked_contacts"
        private const val KEY_BLOCKED_JIDS = "blocked_jids"

        fun isJidBlocked(context: Context, jid: String?): Boolean {
            if (jid.isNullOrBlank()) return false
            val bare = jid.trim().substringBefore("/").lowercase()
            if (bare.isBlank()) return false
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getStringSet(KEY_BLOCKED_JIDS, emptySet()) ?: emptySet()
            return raw.any { it.trim().substringBefore("/").lowercase() == bare }
        }
    }

    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _blockedJids = MutableStateFlow<Set<String>>(loadPersistedBlockedJids())
    val blockedJids: StateFlow<Set<String>> = _blockedJids.asStateFlow()

    private fun loadPersistedBlockedJids(): Set<String> {
        val raw = prefs.getStringSet(KEY_BLOCKED_JIDS, emptySet()) ?: emptySet()
        return raw.map { it.trim().substringBefore("/").lowercase() }
            .filter { it.isNotBlank() }
            .toSet()
    }

    private fun persistBlockedJids(jids: Set<String>) {
        prefs.edit().putStringSet(KEY_BLOCKED_JIDS, jids).apply()
    }

    /**
     * Checks if a JID is blocked (compared by bare JID in lowercase).
     */
    fun isBlocked(jid: String?): Boolean {
        if (jid.isNullOrBlank()) return false
        val bare = jid.trim().substringBefore("/").lowercase()
        return _blockedJids.value.contains(bare)
    }

    /**
     * Synchronizes server-side XEP-0191 block list with local block list.
     */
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

                    // If we have local blocks not yet on the server, upload them
                    val missingOnServer = _blockedJids.value - serverJids
                    if (missingOnServer.isNotEmpty()) {
                        val toBlock = missingOnServer.mapNotNull {
                            runCatching { JidCreate.from(it) }.getOrNull()
                        }
                        if (toBlock.isNotEmpty()) {
                            blockingManager.blockContacts(toBlock)
                        }
                    }
                    Log.i(TAG, "Synced XEP-0191 block list: ${merged.size} blocked JIDs.")
                } else {
                    Log.d(TAG, "Server does not support XEP-0191. Local blocking remains active.")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync XEP-0191 block list: ${e.message}")
            }
        }
    }

    /**
     * Blocks a contact by JID.
     */
    suspend fun blockContact(jid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanJid = jid.trim().substringBefore("/").lowercase()
        if (cleanJid.isBlank()) return@withContext Result.failure(IllegalArgumentException("Empty JID"))

        val updated = _blockedJids.value + cleanJid
        _blockedJids.value = updated
        persistBlockedJids(updated)
        Log.i(TAG, "Contact $cleanJid blocked locally.")

        val connection = connectionManager.getRawConnection()
        if (connection != null && connection.isAuthenticated) {
            try {
                val blockingManager = BlockingCommandManager.getInstanceFor(connection)
                if (blockingManager.isSupportedByServer) {
                    val jidObj = JidCreate.from(cleanJid)
                    blockingManager.blockContacts(listOf(jidObj))
                    Log.i(TAG, "Contact $cleanJid blocked on XMPP server (XEP-0191).")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not send block stanza to server for $cleanJid: ${e.message}")
            }
        }
        Result.success(Unit)
    }

    /**
     * Unblocks a contact by JID.
     */
    suspend fun unblockContact(jid: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanJid = jid.trim().substringBefore("/").lowercase()
        if (cleanJid.isBlank()) return@withContext Result.failure(IllegalArgumentException("Empty JID"))

        val updated = _blockedJids.value - cleanJid
        _blockedJids.value = updated
        persistBlockedJids(updated)
        Log.i(TAG, "Contact $cleanJid unblocked locally.")

        val connection = connectionManager.getRawConnection()
        if (connection != null && connection.isAuthenticated) {
            try {
                val blockingManager = BlockingCommandManager.getInstanceFor(connection)
                if (blockingManager.isSupportedByServer) {
                    val jidObj = JidCreate.from(cleanJid)
                    blockingManager.unblockContacts(listOf(jidObj))
                    Log.i(TAG, "Contact $cleanJid unblocked on XMPP server (XEP-0191).")
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not send unblock stanza to server for $cleanJid: ${e.message}")
            }
        }
        Result.success(Unit)
    }
}
