package com.ndregil.inchat.data.network

import android.util.Log
import com.ndregil.inchat.data.model.RosterContact
import com.ndregil.inchat.data.model.UserPresence
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import org.jivesoftware.smack.packet.Presence
import org.jivesoftware.smack.packet.PresenceBuilder
import org.jivesoftware.smack.roster.Roster
import org.jivesoftware.smack.roster.RosterEntry
import org.jivesoftware.smack.roster.RosterGroup
import org.jivesoftware.smack.roster.RosterListener
import org.jivesoftware.smack.roster.RosterLoadedListener
import org.jxmpp.jid.BareJid
import org.jxmpp.jid.Jid
import org.jxmpp.jid.impl.JidCreate

/**
 * Manager class using Smack's Roster API to fetch, add, remove, rename, and
 * monitor online/offline presence status of XMPP contacts.
 *
 * Implements [RosterListener] to observe real-time roster updates and presence broadcasts.
 */
class RosterManager(
    private val connectionManager: XmppConnectionManager,
    private val avatarManager: XmppAvatarManager,
    private val coroutineScope: CoroutineScope = CoroutineScope(Dispatchers.Default + SupervisorJob()),
    private val accountJid: String = ""
) {
    companion object {
        private const val TAG = "RosterManager"
    }

    // Reactive StateFlows for UI observation
    private val _contacts = MutableStateFlow<List<RosterContact>>(emptyList())
    val contacts: StateFlow<List<RosterContact>> = _contacts.asStateFlow()

    private val _presenceMap = MutableStateFlow<Map<String, UserPresence>>(emptyMap())
    val presenceMap: StateFlow<Map<String, UserPresence>> = _presenceMap.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _autoApproveSubscription = MutableStateFlow(true)
    val autoApproveSubscription: StateFlow<Boolean> = _autoApproveSubscription.asStateFlow()

    private val _pendingSubscriptionRequests = MutableStateFlow<Set<String>>(emptySet())
    val pendingSubscriptionRequests: StateFlow<Set<String>> = _pendingSubscriptionRequests.asStateFlow()

    private val rosterRefreshLock = Any()

    fun setInitialContacts(persistedContacts: List<RosterContact>) {
        if (persistedContacts.isNotEmpty()) {
            val offlineContacts = persistedContacts.map {
                it.copy(presence = UserPresence.OFFLINE, statusMessage = "")
            }
            _contacts.update { offlineContacts }
            _presenceMap.update {
                offlineContacts.associate { normalizeBareJidKey(it.jid) to UserPresence.OFFLINE }
            }
            _isLoaded.value = true
        }
    }

    fun setAutoApproveSubscription(enabled: Boolean) {
        _autoApproveSubscription.value = enabled
        activeRoster?.let { roster ->
            roster.subscriptionMode = if (enabled) Roster.SubscriptionMode.accept_all else Roster.SubscriptionMode.manual
        }
    }

    // Active Smack Roster instance & attached connection listeners
    @Volatile
    private var activeRoster: Roster? = null

    @Volatile
    private var attachedListenerConnection: org.jivesoftware.smack.tcp.XMPPTCPConnection? = null
    private var pepStanzaListener: org.jivesoftware.smack.StanzaListener? = null
    private var subscriptionStanzaListener: org.jivesoftware.smack.StanzaListener? = null

    private data class PendingPresence(
        val bareJid: String,
        val presence: UserPresence,
        val statusMessage: String,
        val clientCaps: com.ndregil.inchat.data.model.ClientCaps?,
        val nickname: String?
    )

    private val pendingPresences = ConcurrentHashMap<String, PendingPresence>()
    private val activeFullJidByBare = ConcurrentHashMap<String, String>()
    private val presenceFlushLock = Any()
    @Volatile
    private var presenceFlushJob: Job? = null
    @Volatile
    private var isReleased: Boolean = false

    private fun normalizeBareJidKey(jidString: String): String {
        return jidString.trim().substringBefore("/").lowercase()
    }

    init {
        coroutineScope.launch {
            avatarManager.avatarUpdates.collect { updatedJid ->
                if (_contacts.value.isEmpty()) return@collect
                when {
                    updatedJid == "cleared" -> {
                        _contacts.update { list -> list.map { it.copy(avatar = null) } }
                    }
                    updatedJid == "preloaded" || updatedJid == "connection_ready" || updatedJid == "own_avatar_updated" -> {
                        if (activeRoster?.isLoaded == true) {
                            refreshContactsFromRoster()
                        } else {
                            _contacts.update { list ->
                                var anyChanged = false
                                val updated = list.map { contact ->
                                    val cached = avatarManager.getCachedAvatarOnly(contact.jid)
                                    if (cached != null && !cached.contentEquals(contact.avatar)) {
                                        anyChanged = true
                                        contact.copy(avatar = cached)
                                    } else contact
                                }
                                if (anyChanged) updated else list
                            }
                        }
                    }
                    updatedJid.isNotBlank() -> {
                        val updatedBare = normalizeBareJidKey(updatedJid)
                        val newAvatar = avatarManager.getCachedAvatarOnly(updatedBare)
                        _contacts.update { list ->
                            var anyChanged = false
                            val updated = list.map { contact ->
                                if (normalizeBareJidKey(contact.jid) == updatedBare &&
                                    !newAvatar.contentEquals(contact.avatar)
                                ) {
                                    anyChanged = true
                                    contact.copy(avatar = newAvatar)
                                } else contact
                            }
                            if (anyChanged) updated else list
                        }
                    }
                }
            }
        }
    }

    private fun schedulePresenceFlush() {
        synchronized(presenceFlushLock) {
            if (isReleased) return
            if (presenceFlushJob?.isActive == true) return
            presenceFlushJob = coroutineScope.launch {
                try {
                    delay(300L)
                    flushPendingPresences()
                } finally {
                    synchronized(presenceFlushLock) {
                        presenceFlushJob = null
                        if (!isReleased && pendingPresences.isNotEmpty()) {
                            schedulePresenceFlush()
                        }
                    }
                }
            }
        }
    }

    private fun flushPendingPresences() {
        if (isReleased || pendingPresences.isEmpty()) return
        val batch = LinkedHashMap<String, PendingPresence>()
        val iterator = pendingPresences.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (pendingPresences.remove(entry.key, entry.value)) {
                batch[entry.key] = entry.value
            }
        }
        if (batch.isEmpty() || isReleased) return

        _presenceMap.update { current ->
            val updated = current.toMutableMap()
            for ((key, pending) in batch) {
                updated[key] = pending.presence
            }
            updated
        }

        _contacts.update { list ->
            var anyChanged = false
            val updatedList = list.map { contact ->
                val pending = batch[normalizeBareJidKey(contact.jid)]
                if (pending != null) {
                    anyChanged = true
                    val nextCaps = when {
                        pending.clientCaps != null && pending.clientCaps.hasClientInfo() -> pending.clientCaps
                        else -> {
                            val cached = ClientRegistryManager.getCachedCaps(
                                jid = contact.jid,
                                ver = pending.clientCaps?.ver?.takeIf { it.isNotBlank() },
                                node = pending.clientCaps?.rawNode?.takeIf { it.isNotBlank() },
                                hash = pending.clientCaps?.hash?.takeIf { it.isNotBlank() },
                                accountJid = accountJid
                            )?.takeIf { it.hasClientInfo() }
                            cached ?: if (pending.clientCaps != null &&
                                pending.clientCaps.rawNode.isNotBlank() &&
                                !pending.clientCaps.rawNode.equals(contact.clientCaps.rawNode, ignoreCase = true)
                            ) {
                                pending.clientCaps
                            } else {
                                contact.clientCaps
                            }
                        }
                    }
                    contact.copy(
                        presence = pending.presence,
                        statusMessage = pending.statusMessage,
                        clientCaps = nextCaps,
                        nickname = pending.nickname ?: contact.nickname
                    )
                } else {
                    contact
                }
            }
            if (anyChanged) updatedList else list
        }
    }

    // Listener for Roster events
    private val rosterListener = object : RosterListener {
        override fun entriesAdded(addresses: Collection<Jid>) {
            Log.d(TAG, "Roster entries added: ${addresses.map { it.toString() }}")
            coroutineScope.launch {
                refreshContactsFromRoster()
            }
        }

        override fun entriesUpdated(addresses: Collection<Jid>) {
            Log.d(TAG, "Roster entries updated: ${addresses.map { it.toString() }}")
            coroutineScope.launch {
                refreshContactsFromRoster()
            }
        }

        override fun entriesDeleted(addresses: Collection<Jid>) {
            Log.d(TAG, "Roster entries deleted: ${addresses.map { it.toString() }}")
            val deletedBareJids = addresses.map { normalizeBareJidKey(it.asBareJid().toString()) }.toSet()
            deletedBareJids.forEach {
                pendingPresences.remove(it)
                activeFullJidByBare.remove(it)
            }
            _contacts.update { list -> list.filterNot { normalizeBareJidKey(it.jid) in deletedBareJids } }
            _presenceMap.update { map -> map.filterKeys { normalizeBareJidKey(it) !in deletedBareJids } }
        }

        override fun presenceChanged(presence: Presence) {
            if (isReleased) return
            val bareJidObj = presence.from?.asBareJid() ?: return
            val fromJid = bareJidObj.toString()
            val bareKey = normalizeBareJidKey(fromJid)
            val fullJid = presence.from?.toString() ?: fromJid

            val aggregatedPresence = activeRoster?.getPresence(bareJidObj) ?: presence
            val userPresence = aggregatedPresence.toUserPresence()
            val statusMsg = aggregatedPresence.status ?: ""

            // Prefer the winning available resource's presence so secondary/offline devices never overwrite active caps
            val capsPresence = if (aggregatedPresence.isAvailable &&
                !aggregatedPresence.from?.toString().equals(fullJid, ignoreCase = true)
            ) {
                aggregatedPresence
            } else {
                presence
            }
            val capsFullJid = capsPresence.from?.toString() ?: fullJid

            // XEP-0115: Entity Capabilities (extracted from stanza)
            val rawExtracted = ClientRegistryManager.extractCapsTripleFromPresence(presence)
            if (rawExtracted != null) {
                ClientRegistryManager.invalidateJidIfCapsChanged(fullJid, rawExtracted.first, rawExtracted.second, accountJid = accountJid)
            }

            val extractedCaps = ClientRegistryManager.extractCapsTripleFromPresence(capsPresence)
            val nodeStr = extractedCaps?.first ?: ""
            val verStr = extractedCaps?.second ?: ""
            val hashStr = extractedCaps?.third ?: "sha-1"

            if (extractedCaps != null && (capsPresence.isAvailable || !aggregatedPresence.isAvailable)) {
                ClientRegistryManager.invalidateJidIfCapsChanged(capsFullJid, nodeStr, verStr, accountJid = accountJid)
                ClientRegistryManager.invalidateJidIfCapsChanged(fromJid, nodeStr, verStr, accountJid = accountJid)
            }

            // XEP-0172: User Nickname
            val extractedNick = extractNickname(capsPresence) ?: extractNickname(presence)

            val existing = _contacts.value.find { it.jid.equals(fromJid, ignoreCase = true) }

            val prevActiveFullJid = if (userPresence == UserPresence.OFFLINE) {
                activeFullJidByBare.remove(bareKey)
            } else {
                activeFullJidByBare.put(bareKey, capsFullJid)
            }
            val sameActiveFullJid = prevActiveFullJid != null && prevActiveFullJid.equals(capsFullJid, ignoreCase = true)

            val effectiveNode = nodeStr.ifBlank {
                if (sameActiveFullJid && userPresence != UserPresence.OFFLINE) existing?.clientCaps?.rawNode ?: "" else ""
            }
            val effectiveVer = verStr.ifBlank {
                if (sameActiveFullJid && userPresence != UserPresence.OFFLINE) existing?.clientCaps?.ver ?: "" else ""
            }
            val effectiveHash = when {
                extractedCaps != null -> hashStr
                sameActiveFullJid && userPresence != UserPresence.OFFLINE -> existing?.clientCaps?.hash ?: "sha-1"
                else -> "sha-1"
            }

            var contactCaps = com.ndregil.inchat.data.model.ClientCaps.resolveFor(
                name = "",
                jid = capsFullJid,
                node = effectiveNode,
                ver = effectiveVer,
                hash = effectiveHash
            )
            if (!contactCaps.hasClientInfo()) {
                try {
                    val discoInfo = (if (capsPresence.from != null) {
                        org.jivesoftware.smackx.caps.EntityCapsManager.getDiscoverInfoByUser(capsPresence.from)
                    } else null) ?: if (effectiveNode.isNotBlank() && effectiveVer.isNotBlank()) {
                        org.jivesoftware.smackx.caps.EntityCapsManager.getDiscoveryInfoByNodeVer("$effectiveNode#$effectiveVer")
                    } else null
                    val resolvedFromDisco = ClientRegistryManager.fromDiscoverInfo(
                        discoInfo = discoInfo,
                        node = effectiveNode,
                        ver = effectiveVer,
                        hash = effectiveHash,
                        jid = capsFullJid
                    )
                    if (resolvedFromDisco != null && resolvedFromDisco.hasClientInfo()) {
                        contactCaps = resolvedFromDisco
                    }
                } catch (e: Exception) {
                    Log.d(TAG, "Failed to resolve disco caps for $capsFullJid: ${e.message}")
                }
            }
            if (!contactCaps.hasClientInfo()) {
                val cached = ClientRegistryManager.getCachedCaps(
                    jid = capsFullJid,
                    ver = effectiveVer.takeIf { it.isNotBlank() },
                    node = effectiveNode.takeIf { it.isNotBlank() },
                    hash = effectiveHash,
                    accountJid = accountJid
                ) ?: ClientRegistryManager.getCachedCaps(
                    jid = fromJid,
                    ver = effectiveVer.takeIf { it.isNotBlank() },
                    node = effectiveNode.takeIf { it.isNotBlank() },
                    hash = effectiveHash,
                    accountJid = accountJid
                )
                if (cached != null && cached.hasClientInfo()) {
                    contactCaps = cached
                }
            }
            val needsAutoDiscovery = userPresence != UserPresence.OFFLINE &&
                !contactCaps.isIdentified() &&
                contactCaps.platform == com.ndregil.inchat.data.model.ClientPlatform.UNKNOWN &&
                (capsFullJid.contains("/") || fullJid.contains("/"))
            if (needsAutoDiscovery) {
                val primaryTarget = if (capsFullJid.contains("/")) capsFullJid else fullJid
                val fallbackTarget = fullJid.takeIf { it.contains("/") && !it.equals(primaryTarget, ignoreCase = true) }
                val existingHint = contactCaps.takeIf { it.hasClientInfo() }
                coroutineScope.launch {
                    val resolved = ClientRegistryManager.resolveUnknownPeerCapabilities(
                        connection = connectionManager.getRawConnection(),
                        primaryFullJid = primaryTarget,
                        fallbackFullJid = fallbackTarget,
                        node = nodeStr,
                        ver = verStr,
                        hash = hashStr,
                        existingCaps = existingHint
                    )
                    if (resolved != null && resolved.hasClientInfo()) {
                        ClientRegistryManager.putCachedCaps(primaryTarget, resolved, accountJid = accountJid)
                        if (!primaryTarget.contains("/")) {
                            ClientRegistryManager.putCachedCaps(fromJid, resolved, accountJid = accountJid)
                        }
                        if (!isReleased && activeFullJidByBare[bareKey].equals(primaryTarget, ignoreCase = true)) {
                            pendingPresences[bareKey]?.let { curPending ->
                                pendingPresences[bareKey] = curPending.copy(clientCaps = resolved)
                            }
                            _contacts.update { list ->
                                list.map { contact ->
                                    if (contact.jid.equals(fromJid, ignoreCase = true)) {
                                        contact.copy(clientCaps = resolved)
                                    } else contact
                                }
                            }
                        }
                    }
                }
            }
            if (contactCaps.hasClientInfo()) {
                ClientRegistryManager.putCachedCaps(capsFullJid, contactCaps, accountJid = accountJid)
                if (!capsFullJid.contains("/") && (capsPresence.isAvailable || !aggregatedPresence.isAvailable)) {
                    ClientRegistryManager.putCachedCaps(fromJid, contactCaps, accountJid = accountJid)
                }
            }

            Log.d(TAG, "Presence changed for $fromJid: $userPresence ($statusMsg), nick: $extractedNick, caps: ${contactCaps.clientName}")

            val prevPending = pendingPresences[bareKey]
            val mergedCaps = if (extractedCaps != null || contactCaps.hasClientInfo()) {
                contactCaps
            } else {
                prevPending?.clientCaps ?: contactCaps
            }
            val mergedNick = extractedNick ?: prevPending?.nickname
            val mergedStatus = if (userPresence == UserPresence.OFFLINE) "" else statusMsg

            pendingPresences[bareKey] = PendingPresence(
                bareJid = fromJid,
                presence = userPresence,
                statusMessage = mergedStatus,
                clientCaps = mergedCaps,
                nickname = mergedNick
            )
            schedulePresenceFlush()
        }
    }

    private val rosterLoadedListener = object : RosterLoadedListener {
        override fun onRosterLoaded(roster: Roster) {
            Log.i(TAG, "Smack Roster loaded callback received. Entry count: ${roster.entries.size}")
            _isLoaded.value = true
            coroutineScope.launch {
                refreshContactsFromRoster()
            }
        }

        override fun onRosterLoadingFailed(exception: Exception) {
            Log.e(TAG, "Smack Roster loading failed: ${exception.message}", exception)
            _isLoading.value = false
        }
    }

    private fun setupPepStanzaListener(connection: org.jivesoftware.smack.tcp.XMPPTCPConnection) {
        pepStanzaListener?.let { oldListener ->
            try { attachedListenerConnection?.removeAsyncStanzaListener(oldListener) } catch (e: Exception) {
                Log.d(TAG, "Failed to remove previous PEP listener: ${e.message}")
            }
            try { connection.removeAsyncStanzaListener(oldListener) } catch (e: Exception) {
                Log.d(TAG, "Failed to remove PEP listener on current connection: ${e.message}")
            }
        }
        val filter = org.jivesoftware.smack.filter.StanzaTypeFilter(org.jivesoftware.smack.packet.Message::class.java)
        val listener = org.jivesoftware.smack.StanzaListener { stanza ->
            val msg = stanza as? org.jivesoftware.smack.packet.Message ?: return@StanzaListener
            val fromJid = msg.from?.asBareJid()?.toString() ?: return@StanzaListener

            val event = try {
                org.jivesoftware.smackx.pubsub.EventElement.from(msg)
            } catch (e: Exception) { null } ?: return@StanzaListener

            var activity: String? = null
            var mood: String? = null
            var tune: String? = null
            var pepStatus: String? = null
            var pepNick: String? = null

            event.extensions.filterIsInstance<org.jivesoftware.smackx.pubsub.ItemsExtension>().forEach { items ->
                when (items.node) {
                    "http://jabber.org/protocol/tune" -> {
                        val item = items.items.firstOrNull() as? org.jivesoftware.smackx.pubsub.PayloadItem<*>
                        val xml = item?.payload?.toString() ?: ""
                        val artist = "artist>([^<]+)<".toRegex().find(xml)?.groupValues?.get(1)
                        val title = "title>([^<]+)<".toRegex().find(xml)?.groupValues?.get(1)
                        if (!title.isNullOrBlank()) {
                            tune = if (!artist.isNullOrBlank()) "$artist - $title" else title
                        }
                    }
                    "http://jabber.org/protocol/activity" -> {
                        val item = items.items.firstOrNull() as? org.jivesoftware.smackx.pubsub.PayloadItem<*>
                        val xml = item?.payload?.toString() ?: ""
                        val act = "text>([^<]+)<".toRegex().find(xml)?.groupValues?.get(1)
                        if (!act.isNullOrBlank()) activity = act
                    }
                    "http://jabber.org/protocol/mood" -> {
                        val item = items.items.firstOrNull() as? org.jivesoftware.smackx.pubsub.PayloadItem<*>
                        val xml = item?.payload?.toString() ?: ""
                        val md = "text>([^<]+)<".toRegex().find(xml)?.groupValues?.get(1)
                        if (!md.isNullOrBlank()) mood = md
                    }
                    "http://jabber.org/protocol/status" -> {
                        val item = items.items.firstOrNull() as? org.jivesoftware.smackx.pubsub.PayloadItem<*>
                        val xml = item?.payload?.toString() ?: ""
                        val st = "status>([^<]+)<".toRegex().find(xml)?.groupValues?.get(1)
                        if (!st.isNullOrBlank()) pepStatus = st
                    }
                    "http://jabber.org/protocol/nick" -> {
                        val item = items.items.firstOrNull() as? org.jivesoftware.smackx.pubsub.PayloadItem<*>
                        val xml = item?.payload?.toString() ?: ""
                        val nk = "<nick[^>]*>([^<]+)</nick>".toRegex().find(xml)?.groupValues?.get(1)
                            ?: "<text[^>]*>([^<]+)</text>".toRegex().find(xml)?.groupValues?.get(1)
                        if (!nk.isNullOrBlank()) pepNick = nk.trim()
                    }
                }
            }

            if (activity != null || mood != null || tune != null || pepStatus != null || pepNick != null) {
                _contacts.update { list ->
                    list.map { contact ->
                        if (contact.jid.equals(fromJid, ignoreCase = true)) {
                            contact.copy(
                                pepActivity = activity ?: contact.pepActivity,
                                pepMood = mood ?: contact.pepMood,
                                pepTune = tune ?: contact.pepTune,
                                pepStatus = pepStatus ?: contact.pepStatus,
                                statusMessage = pepStatus ?: contact.statusMessage,
                                nickname = pepNick ?: contact.nickname
                            )
                        } else contact
                    }
                }
            }
        }
        pepStanzaListener = listener
        attachedListenerConnection = connection
        connection.addAsyncStanzaListener(listener, filter)
    }

    private fun setupSubscriptionListener(connection: org.jivesoftware.smack.tcp.XMPPTCPConnection) {
        subscriptionStanzaListener?.let { oldListener ->
            try { attachedListenerConnection?.removeAsyncStanzaListener(oldListener) } catch (_: Exception) {}
            try { connection.removeAsyncStanzaListener(oldListener) } catch (_: Exception) {}
        }
        val filter = org.jivesoftware.smack.filter.StanzaTypeFilter(org.jivesoftware.smack.packet.Presence::class.java)
        val listener = org.jivesoftware.smack.StanzaListener { stanza ->
            val presence = stanza as? org.jivesoftware.smack.packet.Presence ?: return@StanzaListener
            when (presence.type) {
                org.jivesoftware.smack.packet.Presence.Type.subscribe -> {
                    val fromJid = presence.from?.asBareJid() ?: return@StanzaListener
                    val fromKey = normalizeBareJidKey(fromJid.toString())
                    if (!_autoApproveSubscription.value) {
                        Log.i(TAG, "Auto-approve subscription is disabled. Queuing incoming request from $fromKey")
                        _pendingSubscriptionRequests.update { it + fromKey }
                        return@StanzaListener
                    }
                    _pendingSubscriptionRequests.update { it - fromKey }
                    Log.i(TAG, "Auto-accepting subscription request from $fromJid with mutual subscription")
                    try {
                        val roster = activeRoster ?: Roster.getInstanceFor(connection)

                        // 1. Accept incoming subscription request only if Smack accept_all hasn't already replied
                        if (roster.subscriptionMode != Roster.SubscriptionMode.accept_all) {
                            val response = PresenceBuilder.buildPresence()
                                .ofType(org.jivesoftware.smack.packet.Presence.Type.subscribed)
                                .to(fromJid)
                                .build()
                            connection.sendStanza(response)
                        }

                        // 2. Create roster item only when auto-approve mode is active
                        if (_autoApproveSubscription.value && !roster.contains(fromJid)) {
                            roster.createItem(fromJid, fromJid.localpartOrNull?.asUnescapedString() ?: fromJid.toString(), null)
                        }

                        // 3. Request mutual presence subscription back only if entry is not already 'to' or 'both'
                        val existingEntry = roster.getEntry(fromJid)
                        val alreadySubscribedToPeer = existingEntry != null &&
                            (existingEntry.type == org.jivesoftware.smack.roster.packet.RosterPacket.ItemType.to ||
                                existingEntry.type == org.jivesoftware.smack.roster.packet.RosterPacket.ItemType.both)
                        if (!alreadySubscribedToPeer) {
                            val subscribeBack = PresenceBuilder.buildPresence()
                                .ofType(org.jivesoftware.smack.packet.Presence.Type.subscribe)
                                .to(fromJid)
                                .build()
                            connection.sendStanza(subscribeBack)
                        }

                        coroutineScope.launch {
                            refreshContactsFromRoster()
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to auto-accept subscription: ${e.message}", e)
                    }
                }
                org.jivesoftware.smack.packet.Presence.Type.subscribed -> {
                    Log.i(TAG, "Subscription accepted by peer: ${presence.from}")
                    coroutineScope.launch {
                        refreshContactsFromRoster()
                    }
                }
                org.jivesoftware.smack.packet.Presence.Type.unsubscribe,
                org.jivesoftware.smack.packet.Presence.Type.unsubscribed -> {
                    presence.from?.asBareJid()?.toString()?.let { from ->
                        val fromKey = normalizeBareJidKey(from)
                        _pendingSubscriptionRequests.update { it - fromKey }
                    }
                    Log.i(TAG, "Subscription removed by peer: ${presence.from}")
                    coroutineScope.launch {
                        refreshContactsFromRoster()
                    }
                }
                else -> {
                    // Handled by rosterListener
                }
            }
        }
        subscriptionStanzaListener = listener
        attachedListenerConnection = connection
        connection.addAsyncStanzaListener(listener, filter)
    }

    @Synchronized
    private fun ensureRosterAttached(connection: org.jivesoftware.smack.tcp.XMPPTCPConnection): Roster {
        synchronized(presenceFlushLock) {
            isReleased = false
        }
        val roster = Roster.getInstanceFor(connection)
        if (activeRoster !== roster) {
            try {
                activeRoster?.removeRosterListener(rosterListener)
                activeRoster?.removeRosterLoadedListener(rosterLoadedListener)
            } catch (_: Exception) {}
            activeRoster = roster
            roster.subscriptionMode = if (_autoApproveSubscription.value) {
                Roster.SubscriptionMode.accept_all
            } else {
                Roster.SubscriptionMode.manual
            }
            roster.removeRosterListener(rosterListener)
            roster.addRosterListener(rosterListener)
            roster.removeRosterLoadedListener(rosterLoadedListener)
            roster.addRosterLoadedListener(rosterLoadedListener)
        }
        if (attachedListenerConnection !== connection || pepStanzaListener == null || subscriptionStanzaListener == null) {
            setupPepStanzaListener(connection)
            setupSubscriptionListener(connection)
        }
        return roster
    }

    /**
     * Initializes the Smack Roster for the active connection, sets subscription mode,
     * and attaches listeners.
     */
    suspend fun initializeRoster(): Result<Unit> = withContext(Dispatchers.IO) {
        val connection = connectionManager.getRawConnection()
        if (connection == null || !connection.isAuthenticated) {
            Log.d(TAG, "Not connected or authenticated. Skipping Smack Roster init.")
            _isLoaded.value = true
            return@withContext Result.success(Unit)
        }

        try {
            _isLoading.value = true
            _lastError.value = null

            val roster = ensureRosterAttached(connection)

            if (roster.isLoaded) {
                _isLoaded.value = true
                refreshContactsFromRoster()
            } else {
                try {
                    roster.reload()
                } catch (e: Exception) {
                    Log.w(TAG, "Initial roster reload warning: ${e.message}")
                }
            }

            _isLoading.value = false
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize Smack Roster: ${e.message}", e)
            _lastError.value = e.localizedMessage ?: "Roster initialization failure"
            _isLoading.value = false
            Result.failure(e)
        }
    }

    /**
     * Fetches or refreshes contacts list from Smack Roster, with offline fallback.
     */
    suspend fun loadContacts(forceReload: Boolean = false): Result<List<RosterContact>> = withContext(Dispatchers.IO) {
        val connection = connectionManager.getRawConnection()
        if (connection == null || !connection.isAuthenticated) {
            _isLoaded.value = true
            return@withContext Result.success(_contacts.value)
        }

        try {
            _isLoading.value = true
            _lastError.value = null

            val roster = ensureRosterAttached(connection)

            if (!roster.isLoaded || forceReload) {
                try {
                    roster.reloadAndWait()
                } catch (e: Exception) {
                    Log.w(TAG, "Roster reloadAndWait caught non-fatal exception: ${e.message}")
                }
            }

            val contactsList = refreshContactsFromRoster()
            _isLoading.value = false
            _isLoaded.value = true
            Result.success(contactsList)
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching contacts from Roster: ${e.message}", e)
            _lastError.value = e.localizedMessage ?: "Failed to load contacts"
            _isLoading.value = false
            Result.failure(e)
        }
    }

    /**
     * Adds a new contact (XEP-0160 / RFC 6121) to the roster, assigning optional group,
     * and sends a subscription request stanza.
     */
    suspend fun addContact(
        jidString: String,
        name: String,
        groupName: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val normalizedInput = jidString.trim()
            .removePrefix("xmpp:")
            .substringBefore("?")
            .substringBefore("/")
            .trim()
        if (normalizedInput.isBlank() || !normalizedInput.contains("@")) {
            return@withContext Result.failure(
                IllegalArgumentException("Format JID tidak valid: '$normalizedInput'. Gunakan format user@domain.")
            )
        }

        val bareJid: BareJid = try {
            JidCreate.bareFrom(normalizedInput)
        } catch (e: Exception) {
            return@withContext Result.failure(
                IllegalArgumentException("Format JID tidak valid: '$normalizedInput'")
            )
        }

        val bareJidStr = bareJid.toString()
        if (!bareJid.hasLocalpart()) {
            return@withContext Result.failure(
                IllegalArgumentException("Format JID harus menyertakan nama pengguna (user@domain).")
            )
        }

        val cleanName = name.trim().ifBlank { bareJid.localpartOrNull?.asUnescapedString() ?: bareJidStr }
        val cleanGroup = groupName?.trim()?.ifBlank { null }
        val connection = connectionManager.getRawConnection()

        if (connection != null && connection.isAuthenticated) {
            if (connection.user?.asBareJid()?.equals(bareJid) == true) {
                return@withContext Result.failure(
                    IllegalArgumentException("Tidak dapat menambahkan akun Anda sendiri sebagai kontak.")
                )
            }
            try {
                val roster = ensureRosterAttached(connection)
                if (!roster.isLoaded) {
                    try {
                        roster.reloadAndWait()
                    } catch (e: Exception) {
                        Log.w(TAG, "Roster reloadAndWait warning before addContact: ${e.message}")
                    }
                }

                val existingEntry = roster.getEntry(bareJid)
                if (existingEntry != null) {
                    // Contact already exists in Smack roster: update display name / group & re-send subscribe if needed
                    if (name.trim().isNotBlank() && existingEntry.name != cleanName) {
                        existingEntry.name = cleanName
                    }
                    if (cleanGroup != null) {
                        val grp = roster.getGroup(cleanGroup) ?: roster.createGroup(cleanGroup)
                        if (!grp.contains(existingEntry)) {
                            grp.addEntry(existingEntry)
                        }
                    }
                    if (existingEntry.type != org.jivesoftware.smack.roster.packet.RosterPacket.ItemType.to &&
                        existingEntry.type != org.jivesoftware.smack.roster.packet.RosterPacket.ItemType.both
                    ) {
                        val subscribePresence = PresenceBuilder.buildPresence()
                            .ofType(Presence.Type.subscribe)
                            .to(bareJid)
                            .build()
                        connection.sendStanza(subscribePresence)
                    }
                } else {
                    val groups = if (cleanGroup != null) arrayOf(cleanGroup) else null
                    roster.createItem(bareJid, cleanName, groups)

                    val subscribePresence = PresenceBuilder.buildPresence()
                        .ofType(Presence.Type.subscribe)
                        .to(bareJid)
                        .build()
                    connection.sendStanza(subscribePresence)
                }

                Log.i(TAG, "Contact added to roster and subscription sent: $bareJidStr")

                val existingContact = _contacts.value.find { it.jid.equals(bareJidStr, ignoreCase = true) }
                val immediateContact = (existingContact ?: RosterContact(
                    jid = bareJidStr,
                    name = cleanName,
                    presence = UserPresence.OFFLINE,
                    statusMessage = "Menunggu konfirmasi...",
                    groups = if (cleanGroup != null) listOf(cleanGroup) else emptyList(),
                    subscriptionType = "none",
                    isPendingApproval = true
                )).copy(
                    name = if (name.trim().isNotBlank()) cleanName else (existingContact?.name?.ifBlank { cleanName } ?: cleanName),
                    groups = if (cleanGroup != null) ((existingContact?.groups ?: emptyList()) + cleanGroup).distinct() else (existingContact?.groups ?: emptyList())
                )

                // Update state immediately first so UI shows the contact without waiting for Roster Push
                _contacts.update { list -> list.filterNot { it.jid.equals(bareJidStr, ignoreCase = true) } + immediateContact }
                _presenceMap.update { it + (normalizeBareJidKey(bareJidStr) to immediateContact.presence) }

                // Only rebuild from Smack Roster if the server's Roster Push has already populated the entry
                if (roster.getEntry(bareJid) != null) {
                    refreshContactsFromRoster()
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to add contact '$bareJidStr' to Smack roster: ${e.message}", e)
                val msg = when (e) {
                    is org.jivesoftware.smack.XMPPException.XMPPErrorException ->
                        "Server menolak kontak (${e.stanzaError.condition}): ${e.stanzaError.descriptiveText ?: e.message}"
                    is org.jivesoftware.smack.SmackException.NoResponseException ->
                        "Server XMPP tidak merespons tepat waktu. Coba lagi."
                    is org.jivesoftware.smack.SmackException.NotConnectedException ->
                        "Koneksi XMPP terputus. Tunggu hingga terhubung kembali."
                    else -> e.localizedMessage ?: "Gagal menambahkan kontak"
                }
                _lastError.value = msg
                Result.failure(Exception(msg, e))
            }
        } else {
            val msg = "Belum terhubung ke server XMPP. Pastikan akun sudah terhubung sebelum menambah kontak."
            _lastError.value = msg
            Result.failure(IllegalStateException(msg))
        }
    }

    /**
     * Removes an entry from the XMPP roster and sends an unsubscribe stanza.
     */
    suspend fun removeContact(jidString: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanJid = jidString.trim()
        val bareJid = try {
            JidCreate.bareFrom(cleanJid)
        } catch (e: Exception) {
            return@withContext Result.failure(IllegalArgumentException("Invalid JID: $cleanJid"))
        }

        val connection = connectionManager.getRawConnection()
        if (connection != null && connection.isAuthenticated) {
            try {
                val roster = ensureRosterAttached(connection)
                val entry = roster.getEntry(bareJid)
                if (entry != null) {
                    roster.removeEntry(entry)
                }

                // Send unsubscribe stanza
                val unsubscribePresence = PresenceBuilder.buildPresence()
                    .ofType(Presence.Type.unsubscribe)
                    .to(bareJid)
                    .build()
                connection.sendStanza(unsubscribePresence)

                val bareJidStr = bareJid.toString()
                val bareKey = normalizeBareJidKey(bareJidStr)
                pendingPresences.remove(bareKey)
                _pendingSubscriptionRequests.update { it - bareKey }
                _contacts.update { list -> list.filterNot { it.jid.equals(bareJidStr, ignoreCase = true) } }
                _presenceMap.update { map -> map.filterKeys { !it.equals(bareKey, ignoreCase = true) } }

                Log.i(TAG, "Contact removed from roster: $bareJid")
                refreshContactsFromRoster()
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to remove contact $cleanJid: ${e.message}", e)
                _lastError.value = e.localizedMessage ?: "Failed to remove contact"
                Result.failure(e)
            }
        } else {
            val msg = "Belum terhubung ke server XMPP."
            _lastError.value = msg
            Result.failure(IllegalStateException(msg))
        }
    }

    /**
     * Renames a contact's display name in the roster.
     */
    suspend fun renameContact(jidString: String, newName: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanName = newName.trim()
        if (cleanName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Name cannot be blank"))
        }

        val cleanJid = jidString.trim()
        val connection = connectionManager.getRawConnection()

        if (connection != null && connection.isAuthenticated) {
            try {
                val bareJid = JidCreate.bareFrom(cleanJid)
                val roster = ensureRosterAttached(connection)
                val entry = roster.getEntry(bareJid)
                    ?: return@withContext Result.failure(IllegalStateException("Kontak tidak ditemukan di roster."))
                entry.name = cleanName
                Log.i(TAG, "Contact renamed in Smack roster: $bareJid -> $cleanName")
                refreshContactsFromRoster()
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to rename contact $cleanJid: ${e.message}", e)
                Result.failure(e)
            }
        } else {
            val msg = "Belum terhubung ke server XMPP."
            _lastError.value = msg
            Result.failure(IllegalStateException(msg))
        }
    }

    /**
     * Adds a contact to a specified group in the roster.
     */
    suspend fun addContactToGroup(jidString: String, groupName: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cleanGroup = groupName.trim()
        if (cleanGroup.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Group name cannot be blank"))
        }

        val cleanJid = jidString.trim()
        val connection = connectionManager.getRawConnection()

        if (connection != null && connection.isAuthenticated) {
            try {
                val bareJid = JidCreate.bareFrom(cleanJid)
                val roster = ensureRosterAttached(connection)
                val entry = roster.getEntry(bareJid)
                    ?: return@withContext Result.failure(IllegalStateException("Contact not found in roster"))

                var group = roster.getGroup(cleanGroup)
                if (group == null) {
                    group = roster.createGroup(cleanGroup)
                }
                group.addEntry(entry)

                Log.i(TAG, "Added contact $cleanJid to group $cleanGroup")
                refreshContactsFromRoster()
                Result.success(Unit)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to assign group: ${e.message}", e)
                Result.failure(e)
            }
        } else {
            val msg = "Belum terhubung ke server XMPP."
            _lastError.value = msg
            Result.failure(IllegalStateException(msg))
        }
    }

    /**
     * Queries presence for a given JID from cache or Smack Roster.
     */
    fun getContactPresence(jidString: String): UserPresence {
        val bareKey = normalizeBareJidKey(jidString)
        if (bareKey.isBlank()) return UserPresence.OFFLINE
        _presenceMap.value[bareKey]?.let { return it }

        val connection = connectionManager.getRawConnection()
        if (connection != null && connection.isAuthenticated) {
            try {
                val bareJid = JidCreate.bareFrom(bareKey)
                val roster = activeRoster ?: Roster.getInstanceFor(connection)
                val presence = roster.getPresence(bareJid)
                val userPresence = presence.toUserPresence()
                _presenceMap.update { it + (bareKey to userPresence) }
                return userPresence
            } catch (e: Exception) {
                // Ignore parsing errors
            }
        }
        return UserPresence.OFFLINE
    }

    /**
     * Sends a manual subscription request to a peer.
     */
    suspend fun sendSubscriptionRequest(jidString: String): Result<Unit> = withContext(Dispatchers.IO) {
        val connection = connectionManager.getRawConnection()
        if (connection == null || !connection.isConnected || !connection.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("Belum terhubung ke server XMPP."))
        }

        try {
            val bareJid = JidCreate.bareFrom(jidString.trim())
            val presence = PresenceBuilder.buildPresence()
                .ofType(Presence.Type.subscribe)
                .to(bareJid)
                .build()
            connection.sendStanza(presence)
            Log.i(TAG, "Sent subscription request to $bareJid")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed sending subscription request: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Accepts an incoming subscription request and requests mutual subscription back.
     */
    suspend fun acceptSubscriptionRequest(jidString: String): Result<Unit> = withContext(Dispatchers.IO) {
        val connection = connectionManager.getRawConnection()
        if (connection == null || !connection.isConnected || !connection.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("Belum terhubung ke server XMPP."))
        }

        try {
            val bareJid = JidCreate.bareFrom(jidString.trim())
            val bareKey = normalizeBareJidKey(bareJid.toString())
            val roster = ensureRosterAttached(connection)

            // 1. Send subscribed response
            val response = PresenceBuilder.buildPresence()
                .ofType(Presence.Type.subscribed)
                .to(bareJid)
                .build()
            connection.sendStanza(response)

            // 2. Ensure roster item exists
            if (!roster.contains(bareJid)) {
                roster.createItem(bareJid, bareJid.localpartOrNull?.asUnescapedString() ?: bareJid.toString(), null)
            }

            // 3. Send subscribe back only if not already 'to' or 'both'
            val existingEntry = roster.getEntry(bareJid)
            val alreadySubscribedToPeer = existingEntry != null &&
                (existingEntry.type == org.jivesoftware.smack.roster.packet.RosterPacket.ItemType.to ||
                    existingEntry.type == org.jivesoftware.smack.roster.packet.RosterPacket.ItemType.both)
            if (!alreadySubscribedToPeer) {
                val subscribeBack = PresenceBuilder.buildPresence()
                    .ofType(Presence.Type.subscribe)
                    .to(bareJid)
                    .build()
                connection.sendStanza(subscribeBack)
            }

            _pendingSubscriptionRequests.update { it - bareKey }
            refreshContactsFromRoster()
            Log.i(TAG, "Accepted subscription request from $bareJid")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed accepting subscription request: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Rejects an incoming subscription request or revokes subscription.
     */
    suspend fun rejectSubscriptionRequest(jidString: String): Result<Unit> = withContext(Dispatchers.IO) {
        val connection = connectionManager.getRawConnection()
        if (connection == null || !connection.isConnected || !connection.isAuthenticated) {
            return@withContext Result.failure(IllegalStateException("Belum terhubung ke server XMPP."))
        }

        try {
            val bareJid = JidCreate.bareFrom(jidString.trim())
            val bareKey = normalizeBareJidKey(bareJid.toString())
            val response = PresenceBuilder.buildPresence()
                .ofType(Presence.Type.unsubscribed)
                .to(bareJid)
                .build()
            connection.sendStanza(response)
            _pendingSubscriptionRequests.update { it - bareKey }
            refreshContactsFromRoster()
            Log.i(TAG, "Rejected subscription request from $bareJid")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed rejecting subscription request: ${e.message}", e)
            Result.failure(e)
        }
    }


    /**
     * Internal helper to convert Smack Roster entries to [RosterContact] list
     * and update [_contacts] and [_presenceMap].
     */
    private fun refreshContactsFromRoster(): List<RosterContact> = synchronized(rosterRefreshLock) {
        val roster = activeRoster ?: return@synchronized _contacts.value

        val entries: Set<RosterEntry> = try {
            roster.entries
        } catch (e: Exception) {
            Log.w(TAG, "Could not fetch entries from roster: ${e.message}")
            emptySet()
        }

        if (!roster.isLoaded && entries.isEmpty()) {
            return@synchronized _contacts.value
        }

        if (entries.isEmpty() && !connectionManager.isAuthenticated()) {
            return@synchronized _contacts.value
        }

        val existingMap = _contacts.value.associateBy { it.jid.lowercase() }

        val mappedContacts = entries.map { entry ->
            val bareJid = entry.jid
            val jidString = bareJid.toString()
            val existing = existingMap[jidString.lowercase()]
            val presence = roster.getPresence(bareJid)
            val userPresence = presence.toUserPresence()
            val statusMsg = if (userPresence == UserPresence.OFFLINE) "" else (presence.status ?: "")
            val groupNames = entry.groups.map { it.name }

            // XEP-0115 Entity Capabilities
            val extractedCaps = ClientRegistryManager.extractCapsTripleFromPresence(presence)
            val nodeStr = extractedCaps?.first ?: ""
            val verStr = extractedCaps?.second ?: ""
            val hashStr = extractedCaps?.third ?: "sha-1"
            val fullFrom = presence.from?.toString() ?: jidString

            if (extractedCaps != null) {
                ClientRegistryManager.invalidateJidIfCapsChanged(fullFrom, nodeStr, verStr, accountJid = accountJid)
                ClientRegistryManager.invalidateJidIfCapsChanged(jidString, nodeStr, verStr, accountJid = accountJid)
            }

            // XEP-0172 User Nickname
            val nickFromPresence = extractNickname(presence) ?: existing?.nickname

            val bareKey = normalizeBareJidKey(jidString)
            val prevActiveFullJid = if (userPresence == UserPresence.OFFLINE) {
                activeFullJidByBare.remove(bareKey)
            } else {
                activeFullJidByBare.put(bareKey, fullFrom)
            }
            val sameActiveFullJid = prevActiveFullJid != null && prevActiveFullJid.equals(fullFrom, ignoreCase = true)

            val effectiveNode = nodeStr.ifBlank {
                if (sameActiveFullJid && userPresence != UserPresence.OFFLINE) existing?.clientCaps?.rawNode ?: "" else ""
            }
            val effectiveVer = verStr.ifBlank {
                if (sameActiveFullJid && userPresence != UserPresence.OFFLINE) existing?.clientCaps?.ver ?: "" else ""
            }
            val effectiveHash = when {
                extractedCaps != null -> hashStr
                sameActiveFullJid && userPresence != UserPresence.OFFLINE -> existing?.clientCaps?.hash ?: "sha-1"
                else -> "sha-1"
            }

            var contactCaps = com.ndregil.inchat.data.model.ClientCaps.resolveFor(
                name = "",
                jid = fullFrom,
                node = effectiveNode,
                ver = effectiveVer,
                hash = effectiveHash
            )
            if (!contactCaps.hasClientInfo()) {
                try {
                    val discoInfo = (if (presence.from != null) {
                        org.jivesoftware.smackx.caps.EntityCapsManager.getDiscoverInfoByUser(presence.from)
                    } else null) ?: if (effectiveNode.isNotBlank() && effectiveVer.isNotBlank()) {
                        org.jivesoftware.smackx.caps.EntityCapsManager.getDiscoveryInfoByNodeVer("$effectiveNode#$effectiveVer")
                    } else null
                    val resolvedFromDisco = ClientRegistryManager.fromDiscoverInfo(
                        discoInfo = discoInfo,
                        node = effectiveNode,
                        ver = effectiveVer,
                        hash = effectiveHash,
                        jid = fullFrom
                    )
                    if (resolvedFromDisco != null && resolvedFromDisco.hasClientInfo()) {
                        contactCaps = resolvedFromDisco
                    }
                } catch (_: Exception) {}
            }
            if (!contactCaps.hasClientInfo()) {
                val cached = ClientRegistryManager.getCachedCaps(
                    jid = fullFrom,
                    ver = effectiveVer.takeIf { it.isNotBlank() },
                    node = effectiveNode.takeIf { it.isNotBlank() },
                    hash = effectiveHash,
                    accountJid = accountJid
                ) ?: ClientRegistryManager.getCachedCaps(
                    jid = jidString,
                    ver = effectiveVer.takeIf { it.isNotBlank() },
                    node = effectiveNode.takeIf { it.isNotBlank() },
                    hash = effectiveHash,
                    accountJid = accountJid
                )
                if (cached != null && cached.hasClientInfo()) {
                    contactCaps = cached
                }
            }
            if (userPresence != UserPresence.OFFLINE &&
                !contactCaps.isIdentified() &&
                contactCaps.platform == com.ndregil.inchat.data.model.ClientPlatform.UNKNOWN &&
                fullFrom.contains("/")
            ) {
                val existingHint = contactCaps.takeIf { it.hasClientInfo() }
                coroutineScope.launch {
                    val resolved = ClientRegistryManager.resolveUnknownPeerCapabilities(
                        connection = connectionManager.getRawConnection(),
                        primaryFullJid = fullFrom,
                        fallbackFullJid = null,
                        node = nodeStr,
                        ver = verStr,
                        hash = hashStr,
                        existingCaps = existingHint
                    )
                    if (resolved != null && resolved.hasClientInfo()) {
                        ClientRegistryManager.putCachedCaps(fullFrom, resolved, accountJid = accountJid)
                        if (!fullFrom.contains("/")) {
                            ClientRegistryManager.putCachedCaps(jidString, resolved, accountJid = accountJid)
                        }
                        if (!isReleased && activeFullJidByBare[bareKey].equals(fullFrom, ignoreCase = true)) {
                            _contacts.update { list ->
                                list.map { contact ->
                                    if (contact.jid.equals(jidString, ignoreCase = true)) {
                                        contact.copy(clientCaps = resolved)
                                    } else contact
                                }
                            }
                        }
                    }
                }
            }
            if (contactCaps.hasClientInfo()) {
                val fromKey = presence.from?.toString()
                if (!fromKey.isNullOrBlank()) {
                    ClientRegistryManager.putCachedCaps(fromKey, contactCaps, accountJid = accountJid)
                }
                if (fromKey.isNullOrBlank() || !fromKey.contains("/")) {
                    ClientRegistryManager.putCachedCaps(jidString, contactCaps, accountJid = accountJid)
                }
            }

            val resolvedName = entry.name?.takeIf { it.isNotBlank() }
                ?: existing?.name?.takeIf { it.isNotBlank() }
                ?: ""

            RosterContact(
                jid = jidString,
                name = resolvedName,
                presence = userPresence,
                statusMessage = statusMsg,
                groups = groupNames,
                subscriptionType = entry.type.name.lowercase(),
                isPendingApproval = entry.isSubscriptionPending ||
                    entry.type == org.jivesoftware.smack.roster.packet.RosterPacket.ItemType.none ||
                    entry.type == org.jivesoftware.smack.roster.packet.RosterPacket.ItemType.from,
                avatar = existing?.avatar ?: avatarManager.getCachedAvatarOnly(jidString) ?: avatarManager.getAvatar(jidString),
                clientCaps = contactCaps,
                pepActivity = existing?.pepActivity,
                pepMood = existing?.pepMood,
                pepTune = existing?.pepTune,
                pepStatus = existing?.pepStatus,
                nickname = nickFromPresence
            )
        }

        _contacts.update { mappedContacts }
        _presenceMap.update { mappedContacts.associate { normalizeBareJidKey(it.jid) to it.presence } }
        return@synchronized mappedContacts
    }

    /**
     * Extracts user nickname from presence stanza in accordance with XEP-0172.
     */
    fun extractNickname(presence: Presence?): String? {
        if (presence == null) return null
        // 1. Try Smack Nick extension (org.jivesoftware.smackx.nick.packet.Nick)
        try {
            val nick = presence.getExtension(org.jivesoftware.smackx.nick.packet.Nick::class.java)
            if (nick != null && !nick.name.isNullOrBlank()) {
                return nick.name.trim()
            }
        } catch (_: Throwable) {}
        // 2. Try XML extension parsing for xmlns='http://jabber.org/protocol/nick'
        try {
            val ext = presence.extensions.firstOrNull { it.elementName == "nick" && it.namespace == "http://jabber.org/protocol/nick" }
            if (ext is org.jivesoftware.smackx.nick.packet.Nick) {
                return ext.name?.trim()
            }
            if (ext != null) {
                val xml = ext.toXML(null as org.jivesoftware.smack.packet.XmlEnvironment?).toString()
                val match = "<nick[^>]*>([^<]+)</nick>".toRegex().find(xml)?.groupValues?.get(1)
                if (!match.isNullOrBlank()) {
                    return match.trim()
                }
            }
        } catch (_: Throwable) {}
        return null
    }

    fun refreshClientCapsFromCache(): Boolean {
        var anyChanged = false
        val rosterSnapshot = activeRoster
        _contacts.update { list ->
            list.map { contact ->
                val current = contact.clientCaps
                val activeFullJid = try {
                    val bare = JidCreate.bareFrom(contact.jid.trim())
                    rosterSnapshot?.getPresence(bare)?.from?.toString()?.takeIf { it.contains("/") }
                } catch (_: Exception) {
                    null
                }
                val verArg = current.ver.takeIf { it.isNotBlank() }
                val nodeArg = current.rawNode.takeIf { it.isNotBlank() }
                val hashArg = current.hash.takeIf { it.isNotBlank() }
                val cached = (if (activeFullJid != null) {
                    ClientRegistryManager.getCachedCaps(activeFullJid, verArg, nodeArg, hashArg, accountJid = accountJid)
                } else null) ?: ClientRegistryManager.getCachedCaps(contact.jid, verArg, nodeArg, hashArg, accountJid = accountJid)

                if (cached != null && cached.hasClientInfo() &&
                    (!current.hasClientInfo() ||
                        (cached.iconResId != null && current.iconResId == null) ||
                        (cached.platform != com.ndregil.inchat.data.model.ClientPlatform.UNKNOWN &&
                            current.platform == com.ndregil.inchat.data.model.ClientPlatform.UNKNOWN) ||
                        (cached.source == com.ndregil.inchat.data.model.ClientCapsSource.VERSION &&
                            current.source != com.ndregil.inchat.data.model.ClientCapsSource.VERSION) ||
                        (cached.features.size > current.features.size))
                ) {
                    anyChanged = true
                    contact.copy(clientCaps = cached)
                } else {
                    contact
                }
            }
        }
        return anyChanged
    }

    fun clearPresenceMap() {
        pendingPresences.clear()
        activeFullJidByBare.clear()
        _presenceMap.update { emptyMap() }
        _contacts.update { list ->
            if (list.any { it.presence != UserPresence.OFFLINE }) {
                list.map {
                    if (it.presence == UserPresence.OFFLINE) it else it.copy(presence = UserPresence.OFFLINE)
                }
            } else {
                list
            }
        }
    }

    /**
     * Cleans up listeners when disconnecting.
     */
    fun release() {
        synchronized(presenceFlushLock) {
            isReleased = true
            presenceFlushJob?.cancel()
            presenceFlushJob = null
            pendingPresences.clear()
            activeFullJidByBare.clear()
        }
        try {
            activeRoster?.removeRosterListener(rosterListener)
            activeRoster?.removeRosterLoadedListener(rosterLoadedListener)
            pepStanzaListener?.let { attachedListenerConnection?.removeAsyncStanzaListener(it) }
            subscriptionStanzaListener?.let { attachedListenerConnection?.removeAsyncStanzaListener(it) }
        } catch (e: Exception) {
            Log.w(TAG, "Exception during RosterManager release: ${e.message}")
        } finally {
            activeRoster = null
            attachedListenerConnection = null
            pepStanzaListener = null
            subscriptionStanzaListener = null
            _isLoaded.value = false
            _contacts.update { emptyList() }
            _presenceMap.update { emptyMap() }
            _pendingSubscriptionRequests.update { emptySet() }
            pendingPresences.clear()
        }
    }
}

/**
 * Maps Smack's [Presence] stanza mode/type to application domain [UserPresence].
 */
fun Presence.toUserPresence(): UserPresence {
    if (!isAvailable || type == Presence.Type.unavailable) {
        return UserPresence.OFFLINE
    }
    return when (mode) {
        Presence.Mode.chat -> UserPresence.CHAT
        Presence.Mode.available -> UserPresence.ONLINE
        Presence.Mode.away -> UserPresence.AWAY
        Presence.Mode.xa -> UserPresence.XA
        Presence.Mode.dnd -> UserPresence.DND
        null -> UserPresence.ONLINE
    }
}
