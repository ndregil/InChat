package com.ndregil.inchat.data.network

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.jivesoftware.smack.XMPPConnection
import org.jivesoftware.smackx.csi.ClientStateIndicationManager
import java.lang.ref.WeakReference

/**
 * Manages XEP-0352 Client State Indication (`urn:xmpp:csi:0`) independently
 * for a single [com.ndregil.inchat.data.repository.XmppAccountSession].
 *
 * Uses Smack's [ClientStateIndicationManager] nonzas (`<active/>` / `<inactive/>`), which
 * do not affect XEP-0198 stanza counters and are safely ignored when a server
 * does not advertise the `urn:xmpp:csi:0` stream feature.
 */
class Xep0352CsiManager(
    private val connectionManager: XmppConnectionManager,
    private val accountJid: String
) {
    companion object {
        private const val TAG = "Xep0352CsiManager"
        const val NS_CSI = "urn:xmpp:csi:0"

        /**
         * Resolves the desired XEP-0352 client state for an account session.
         * Keeps the stream active while the app is in the foreground OR while
         * this account has an active (non-ended) Jingle call so call signaling
         * is never delayed/throttled by the server.
         */
        fun resolveDesiredActive(
            isAppInForeground: Boolean,
            hasActiveCall: Boolean = false
        ): Boolean = isAppInForeground || hasActiveCall

        /**
         * Pure decision helper for whether a `<active/>` or `<inactive/>` nonza
         * should be transmitted on the current connection.
         */
        fun shouldSendState(
            isServerSupported: Boolean,
            isAuthenticated: Boolean,
            lastSentActive: Boolean?,
            desiredActive: Boolean,
            forceSync: Boolean = false
        ): Boolean {
            if (!isServerSupported || !isAuthenticated) return false
            if (forceSync) return true
            return lastSentActive == null || lastSentActive != desiredActive
        }
    }

    private val stateLock = Any()

    @Volatile
    private var lastConnectionRef: WeakReference<XMPPConnection>? = null

    @Volatile
    private var lastSentActive: Boolean? = null

    @Volatile
    private var isReleased: Boolean = false

    private val _isSupported = MutableStateFlow(false)
    val isSupported: StateFlow<Boolean> = _isSupported.asStateFlow()

    // null = unknown / not initialized for current stream, true = active, false = inactive
    private val _currentStateActive = MutableStateFlow<Boolean?>(null)
    val currentStateActive: StateFlow<Boolean?> = _currentStateActive.asStateFlow()

    private fun accountTag(): String = accountJid.ifBlank { "default" }

    /**
     * Checks whether the current active connection's server advertised
     * XEP-0352 (`urn:xmpp:csi:0`) in its stream features.
     */
    fun checkServerSupport(explicitConnection: XMPPConnection? = null): Boolean {
        val conn = explicitConnection ?: connectionManager.getRawConnection() ?: return false
        return safeIsSupported(conn)
    }

    private fun safeIsSupported(conn: XMPPConnection): Boolean = try {
        ClientStateIndicationManager.isSupported(conn)
    } catch (t: Throwable) {
        Log.w(TAG, "[${accountTag()}] Unable to query CSI support: ${t.message}")
        false
    }

    /**
     * Synchronizes CSI state right after authentication completes (initial login,
     * fresh reconnect, or XEP-0198 stream resumption).
     *
     * - When [resumed] is `false`, XEP-0352 §4 defines a newly opened stream as
     *   starting in the `active` state on the server. If the app is currently
     *   in the foreground (or has an active call), we record `active` without
     *   sending a redundant nonza; if in the background, we immediately send
     *   `<inactive/>`.
     * - When [resumed] is `true`, the server may hold a stale CSI state from
     *   before the socket drop, so we force-send the current desired state to
     *   guarantee client and server agree.
     */
    fun onSessionAuthenticated(
        conn: XMPPConnection,
        desiredActive: Boolean,
        resumed: Boolean
    ): Boolean {
        return synchronized(stateLock) {
            if (isReleased) return@synchronized false
            if (!conn.isConnected || !conn.isAuthenticated) return@synchronized false

            val supported = safeIsSupported(conn)
            _isSupported.value = supported
            lastConnectionRef = WeakReference(conn)

            if (!supported) {
                lastSentActive = null
                _currentStateActive.value = null
                Log.d(TAG, "[${accountTag()}] Server does not advertise XEP-0352 (urn:xmpp:csi:0); skipping CSI.")
                return@synchronized false
            }

            if (!resumed) {
                // Fresh stream starts in 'active' per XEP-0352 §4.
                lastSentActive = true
                _currentStateActive.value = true
                if (desiredActive) {
                    Log.d(TAG, "[${accountTag()}] Fresh session (resumed=false): stream defaults to CSI active.")
                    return@synchronized true
                }
                return@synchronized sendStateLocked(conn, desiredActive = false, reason = "fresh_background_auth")
            }

            // Resumed stream: force sync so server state always matches client state.
            sendStateLocked(conn, desiredActive = desiredActive, reason = "stream_resumed")
        }
    }

    /**
     * Ensures CSI state is initialized for [conn] if it has not been synced yet
     * on that connection instance (idempotent fallback for connection status listeners).
     */
    fun syncIfNeeded(conn: XMPPConnection, desiredActive: Boolean): Boolean {
        return synchronized(stateLock) {
            if (isReleased) return@synchronized false
            if (!conn.isConnected || !conn.isAuthenticated) return@synchronized false
            if (lastConnectionRef?.get() === conn && lastSentActive != null) {
                return@synchronized false
            }
            val supported = safeIsSupported(conn)
            _isSupported.value = supported
            lastConnectionRef = WeakReference(conn)
            if (!supported) {
                lastSentActive = null
                _currentStateActive.value = null
                return@synchronized false
            }
            sendStateLocked(conn, desiredActive = desiredActive, reason = "initial_sync_fallback")
        }
    }

    /**
     * Sends `<active/>` or `<inactive/>` if the server supports CSI, the
     * connection is authenticated, and the state differs from the last sent
     * state (unless [forceSync] is `true`).
     *
     * Must be invoked off the main thread (e.g., `Dispatchers.IO`).
     */
    fun syncState(
        desiredActive: Boolean,
        forceSync: Boolean = false,
        explicitConnection: XMPPConnection? = null
    ): Boolean {
        return synchronized(stateLock) {
            if (isReleased) return@synchronized false
            val conn = explicitConnection ?: connectionManager.getRawConnection() ?: return@synchronized false
            val authenticated = conn.isConnected && conn.isAuthenticated
            if (!authenticated) return@synchronized false

            if (lastConnectionRef?.get() !== conn) {
                lastConnectionRef = WeakReference(conn)
                lastSentActive = null
            }

            val supported = safeIsSupported(conn)
            _isSupported.value = supported

            if (!shouldSendState(
                    isServerSupported = supported,
                    isAuthenticated = authenticated,
                    lastSentActive = lastSentActive,
                    desiredActive = desiredActive,
                    forceSync = forceSync
                )
            ) {
                return@synchronized false
            }

            sendStateLocked(conn, desiredActive = desiredActive, reason = if (forceSync) "force_sync" else "state_change")
        }
    }

    private fun sendStateLocked(
        conn: XMPPConnection,
        desiredActive: Boolean,
        reason: String
    ): Boolean {
        return try {
            if (desiredActive) {
                ClientStateIndicationManager.active(conn)
            } else {
                ClientStateIndicationManager.inactive(conn)
            }
            lastSentActive = desiredActive
            _currentStateActive.value = desiredActive
            Log.d(
                TAG,
                "[${accountTag()}] Sent CSI <${if (desiredActive) "active" else "inactive"}/> (reason=$reason)."
            )
            true
        } catch (ie: InterruptedException) {
            Thread.currentThread().interrupt()
            Log.w(TAG, "[${accountTag()}] Interrupted sending CSI state: ${ie.message}")
            false
        } catch (e: Exception) {
            Log.w(
                TAG,
                "[${accountTag()}] Failed sending CSI <${if (desiredActive) "active" else "inactive"}/> (reason=$reason): ${e.message}"
            )
            false
        }
    }

    /**
     * Clears per-connection tracking when a stream is reset or torn down.
     * Safe to call multiple times; the manager remains reusable on reconnect.
     */
    fun reset() {
        synchronized(stateLock) {
            lastConnectionRef = null
            lastSentActive = null
            _isSupported.value = false
            _currentStateActive.value = null
        }
    }

    /**
     * Permanently marks this manager as released during session teardown.
     */
    fun release() {
        synchronized(stateLock) {
            isReleased = true
            lastConnectionRef = null
            lastSentActive = null
            _isSupported.value = false
            _currentStateActive.value = null
        }
    }
}
