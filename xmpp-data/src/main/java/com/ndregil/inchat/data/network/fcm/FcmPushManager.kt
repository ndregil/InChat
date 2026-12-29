package com.ndregil.inchat.data.network.fcm

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.ndregil.inchat.core.AppBuildInfo
import com.ndregil.inchat.core.AppRes
import com.ndregil.inchat.data.model.CallInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class PushMessagePayload(
    val messageId: String = UUID.randomUUID().toString(),
    val roomJid: String,
    val senderNickname: String,
    val body: String,
    val isWhisper: Boolean = false,
    val isDirect: Boolean = false,
    val roomTitle: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val isMention: Boolean = false,
    val serverMsgId: String? = null,
    val stanzaId: String? = null,
    val accountJid: String = ""
)

data class RegisteredPushState(
    val accountJid: String,
    val pushServiceJid: String,
    val node: String,
    val token: String
)

enum class FeedNotificationType {
    COMMENT,
    POST_LIKE,
    COMMENT_LIKE
}

object FcmPushManager {

    const val CHANNEL_MUC = "xmpp_muc_channel"
    const val CHANNEL_WHISPER = "xmpp_whisper_channel"
    const val CHANNEL_DIRECT = "xmpp_direct_channel"
    const val CHANNEL_FEED = "xmpp_feed_channel"
    const val CHANNEL_CALL = "xmpp_call_channel"
    const val EXTRA_ROOM_JID = "target_room_jid"
    const val EXTRA_ACCOUNT_JID = "extra_account_jid"
    const val EXTRA_NOTIFICATION_ID = "notification_id"
    const val EXTRA_IS_DIRECT = "extra_is_direct"
    const val EXTRA_IS_WHISPER = "extra_is_whisper"
    const val EXTRA_SENDER_NICKNAME = "extra_sender_nickname"
    const val EXTRA_WHISPER_TOKEN = "extra_whisper_token"
    const val EXTRA_REPLY_TEXT = "extra_reply_text"
    const val EXTRA_FEED_POST_ID = "extra_feed_post_id"
    const val EXTRA_FEED_COMMENT_ID = "extra_feed_comment_id"
    const val EXTRA_FEED_OPEN_COMMENTS = "extra_feed_open_comments"
    const val EXTRA_CALL_ID = "extra_call_id"
    const val EXTRA_CALL_TYPE = "extra_call_type"
    const val ACTION_MARK_AS_READ = "com.ndregil.inchat.ACTION_MARK_AS_READ"
    const val ACTION_REPLY = "com.ndregil.inchat.ACTION_REPLY"
    const val ACTION_OPEN_WHISPER = "com.ndregil.inchat.ACTION_OPEN_WHISPER"
    const val ACTION_OPEN_ROOM = "com.ndregil.inchat.ACTION_OPEN_ROOM"
    const val ACTION_OPEN_FEED = "com.ndregil.inchat.ACTION_OPEN_FEED"
    const val ACTION_OPEN_CALL = "com.ndregil.inchat.ACTION_OPEN_CALL"
    const val ACTION_ACCEPT_CALL = "com.ndregil.inchat.ACTION_ACCEPT_CALL"
    const val ACTION_REJECT_CALL = "com.ndregil.inchat.ACTION_REJECT_CALL"

    private const val PREFS_NAME = "xmpp_fcm_prefs"
    private const val KEY_FCM_TOKEN = "fcm_token"
    private const val KEY_PUSH_ENABLED = "push_enabled"
    private const val KEY_PUSH_SERVICE_JID = "push_service_jid"
    private const val KEY_PUSH_NODE_LEGACY = "push_node"
    private const val KEY_MUC_NOTIFICATION_MODE = "muc_notification_mode"
    private const val KEY_FEED_NOTIF_ENABLED = "feed_notif_enabled"
    private const val KEY_FEED_COMMENTS_ENABLED = "feed_comments_enabled"
    private const val KEY_FEED_LIKES_ENABLED = "feed_likes_enabled"
    private const val KEY_PRIVATE_SOUND = "private_notification_sound"
    private const val KEY_MUC_SOUND = "muc_notification_sound"
    private const val KEY_VIBRATION_ENABLED = "notification_vibration_enabled"
    private const val KEY_USER_CLOSED_APP = "user_closed_app"
    private const val KEY_NOTIF_PERM_REQUESTED = "notif_perm_requested"
    private const val KEY_BATTERY_OPT_PROMPT_SHOWN = "battery_opt_prompt_shown"
    private const val KEY_REG_ACCOUNT_JID = "xep0357_account_jid"
    private const val KEY_REG_PUSH_JID = "xep0357_push_jid"
    private const val KEY_REG_PUSH_NODE = "xep0357_push_node"
    private const val KEY_REG_FCM_TOKEN = "xep0357_fcm_token"
    private const val DEFAULT_PUSH_SERVICE_JID = "push.xmpp.today"

    private const val NOTIFICATION_GROUP_KEY = "com.ndregil.inchat.MESSAGE_GROUP"
    private const val SUMMARY_NOTIFICATION_ID = 10_000
    private const val SUMMARY_REQUEST_CODE = 1
    const val CALL_NOTIFICATION_ID = 9_995
    private const val CALL_CONTENT_REQUEST_CODE = 2
    private const val CALL_ACCEPT_REQUEST_CODE = 3
    private const val CALL_REJECT_REQUEST_CODE = 4
    private const val ROOM_NOTIFICATION_ID_BASE = 10_001
    private const val ROOM_NOTIFICATION_ID_RANGE = 10_000_000
    private const val MAX_MESSAGES_PER_ROOM = 5
    private const val MAX_RECENT_DEDUP_KEYS = 500
    private const val NOTIFICATION_COLOR = 0xFF1F89E8.toInt()
    private val VIBRATION_PATTERN = longArrayOf(0, 250, 150, 250)
    private val CALL_VIBRATION_PATTERN = longArrayOf(0, 700, 500, 700)

    @Volatile
    private var activeIncomingCallId: String? = null

    private data class NotificationHistoryItem(
        val messageId: String,
        val senderName: String,
        val text: String,
        val timestamp: Long,
        val isSelf: Boolean,
        val dedupKey: String? = null
    )

    private data class RoomNotificationState(
        val roomJid: String,
        var accountJid: String = "",
        var channelId: String,
        var roomTitle: String?,
        var isDirect: Boolean,
        var isWhisper: Boolean,
        var lastSenderNickname: String,
        val messages: MutableList<NotificationHistoryItem> = mutableListOf()
    )

    private data class RoomNotificationSnapshot(
        val roomJid: String,
        val accountJid: String,
        val channelId: String,
        val roomTitle: String?,
        val isDirect: Boolean,
        val isWhisper: Boolean,
        val lastSenderNickname: String,
        val messages: List<NotificationHistoryItem>
    )

    private val idLock = Any()
    private val roomNotificationIds = ConcurrentHashMap<String, Int>()
    private val usedNotificationIds = ConcurrentHashMap.newKeySet<Int>()

    private val historyLock = Any()
    private val roomHistories = ConcurrentHashMap<String, RoomNotificationState>()
    private val recentNotificationKeys = object : LinkedHashMap<String, String?>(MAX_RECENT_DEDUP_KEYS + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String?>?): Boolean {
            return size > MAX_RECENT_DEDUP_KEYS
        }
    }

    @Volatile
    private var cachedLargeIcon: Bitmap? = null
    private val largeIconLock = Any()

    private val _fcmToken = MutableStateFlow<String?>(null)
    val fcmToken: StateFlow<String?> = _fcmToken.asStateFlow()

    private val _isPushEnabled = MutableStateFlow(true)
    val isPushEnabled: StateFlow<Boolean> = _isPushEnabled.asStateFlow()

    private val _isMucMentionOnly = MutableStateFlow(true)
    val isMucMentionOnly: StateFlow<Boolean> = _isMucMentionOnly.asStateFlow()

    private val _isFeedNotifEnabled = MutableStateFlow(true)
    val isFeedNotifEnabled: StateFlow<Boolean> = _isFeedNotifEnabled.asStateFlow()

    private val _isFeedCommentsNotifEnabled = MutableStateFlow(true)
    val isFeedCommentsNotifEnabled: StateFlow<Boolean> = _isFeedCommentsNotifEnabled.asStateFlow()

    private val _isFeedLikesNotifEnabled = MutableStateFlow(true)
    val isFeedLikesNotifEnabled: StateFlow<Boolean> = _isFeedLikesNotifEnabled.asStateFlow()

    private val _privateSound = MutableStateFlow("Default")
    val privateSound: StateFlow<String> = _privateSound.asStateFlow()

    private val _mucSound = MutableStateFlow("Default")
    val mucSound: StateFlow<String> = _mucSound.asStateFlow()

    private val _isVibrationEnabled = MutableStateFlow(true)
    val isVibrationEnabled: StateFlow<Boolean> = _isVibrationEnabled.asStateFlow()

    private val _pushServiceJid = MutableStateFlow(DEFAULT_PUSH_SERVICE_JID)
    val pushServiceJid: StateFlow<String> = _pushServiceJid.asStateFlow()

    private val _lastReceivedPayload = MutableStateFlow<PushMessagePayload?>(null)
    val lastReceivedPayload: StateFlow<PushMessagePayload?> = _lastReceivedPayload.asStateFlow()

    // Tracks currently active/foreground room JID and owning account JID to avoid spamming alerts while viewing
    @Volatile
    var activeRoomJid: String? = null

    @Volatile
    var activeAccountJid: String? = null

    @Volatile
    var hasMultipleAccounts: Boolean = false

    private val initLock = Any()
    @Volatile
    private var isInitialized = false

    private val _appInForegroundFlow = MutableStateFlow(false)
    val appInForegroundFlow: StateFlow<Boolean> = _appInForegroundFlow.asStateFlow()

    // Managed by ProcessLifecycleOwner (ON_START / ON_STOP) in InChatApplication
    @Volatile
    var isAppInForeground: Boolean = false
        set(value) {
            field = value
            _appInForegroundFlow.value = value
        }

    fun ensureInitialized(context: Context) {
        if (isInitialized) return
        synchronized(initLock) {
            if (isInitialized) return
            val appContext = context.applicationContext
            createNotificationChannels(appContext)
            loadPreferences(appContext)
            isInitialized = true
        }
    }

    fun init(context: Context) {
        val appContext = context.applicationContext
        ensureInitialized(appContext)

        // Attempt to fetch live FCM Token from FirebaseMessaging
        try {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        updateToken(appContext, token)
                    }
                }
                .addOnFailureListener {
                    // Handled gracefully in environments without full Play Services
                }
        } catch (_: Throwable) {
            // Handled gracefully
        }
    }

    private fun loadPreferences(context: Context) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedToken = prefs.getString(KEY_FCM_TOKEN, null)
        _fcmToken.value = savedToken?.takeIf { it.isNotBlank() }
        _isPushEnabled.value = prefs.getBoolean(KEY_PUSH_ENABLED, true)
        _isMucMentionOnly.value = prefs.getBoolean(KEY_MUC_NOTIFICATION_MODE, true)
        _isFeedNotifEnabled.value = prefs.getBoolean(KEY_FEED_NOTIF_ENABLED, true)
        _isFeedCommentsNotifEnabled.value = prefs.getBoolean(KEY_FEED_COMMENTS_ENABLED, true)
        _isFeedLikesNotifEnabled.value = prefs.getBoolean(KEY_FEED_LIKES_ENABLED, true)
        _privateSound.value = prefs.getString(KEY_PRIVATE_SOUND, "Default")?.takeIf { it.isNotBlank() } ?: "Default"
        _mucSound.value = prefs.getString(KEY_MUC_SOUND, "Default")?.takeIf { it.isNotBlank() } ?: "Default"
        _isVibrationEnabled.value = prefs.getBoolean(KEY_VIBRATION_ENABLED, true)

        val savedServiceJid = prefs.getString(KEY_PUSH_SERVICE_JID, null)
        if (!savedServiceJid.isNullOrBlank()) {
            _pushServiceJid.value = savedServiceJid
        } else {
            val legacyNode = prefs.getString(KEY_PUSH_NODE_LEGACY, null)
            if (!legacyNode.isNullOrBlank()) {
                _pushServiceJid.value = legacyNode
                prefs.edit()
                    .putString(KEY_PUSH_SERVICE_JID, legacyNode)
                    .remove(KEY_PUSH_NODE_LEGACY)
                    .apply()
            } else {
                _pushServiceJid.value = DEFAULT_PUSH_SERVICE_JID
            }
        }
    }

    fun updateToken(context: Context, token: String) {
        val appContext = context.applicationContext
        _fcmToken.value = token
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_FCM_TOKEN, token).apply()
    }

    fun setPushEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        _isPushEnabled.value = enabled
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_PUSH_ENABLED, enabled).apply()
    }

    fun setMucNotificationMode(context: Context, mentionOnly: Boolean) {
        val appContext = context.applicationContext
        _isMucMentionOnly.value = mentionOnly
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_MUC_NOTIFICATION_MODE, mentionOnly).apply()
    }

    fun setFeedNotifEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        _isFeedNotifEnabled.value = enabled
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_FEED_NOTIF_ENABLED, enabled).apply()
    }

    fun setFeedCommentsNotifEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        _isFeedCommentsNotifEnabled.value = enabled
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_FEED_COMMENTS_ENABLED, enabled).apply()
    }

    fun setFeedLikesNotifEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        _isFeedLikesNotifEnabled.value = enabled
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_FEED_LIKES_ENABLED, enabled).apply()
    }

    fun setPrivateSound(context: Context, sound: String) {
        val appContext = context.applicationContext
        val sanitized = sound.trim().ifBlank { "Default" }
        _privateSound.value = sanitized
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_PRIVATE_SOUND, sanitized).apply()
    }

    fun setMucSound(context: Context, sound: String) {
        val appContext = context.applicationContext
        val sanitized = sound.trim().ifBlank { "Default" }
        _mucSound.value = sanitized
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_MUC_SOUND, sanitized).apply()
    }

    fun setVibrationEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        _isVibrationEnabled.value = enabled
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_VIBRATION_ENABLED, enabled).apply()
    }

    fun canPostNotifications(context: Context): Boolean {
        val appContext = context.applicationContext
        val notificationManager = NotificationManagerCompat.from(appContext)
        return canPostNotifications(appContext, notificationManager)
    }

    fun setPushServiceJid(context: Context, serviceJid: String) {
        val appContext = context.applicationContext
        val sanitized = serviceJid.trim().ifBlank { DEFAULT_PUSH_SERVICE_JID }
        _pushServiceJid.value = sanitized
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_PUSH_SERVICE_JID, sanitized)
            .remove(KEY_PUSH_NODE_LEGACY)
            .apply()
    }

    fun isUserClosedApp(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_USER_CLOSED_APP, false)
    }

    fun setUserClosedApp(context: Context, closed: Boolean) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_USER_CLOSED_APP, closed).apply()
    }

    fun hasRequestedNotificationPermission(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_NOTIF_PERM_REQUESTED, false)
    }

    fun markNotificationPermissionRequested(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_NOTIF_PERM_REQUESTED, true).apply()
    }

    fun hasShownBatteryOptimizationPrompt(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_BATTERY_OPT_PROMPT_SHOWN, false)
    }

    fun markBatteryOptimizationPromptShown(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_BATTERY_OPT_PROMPT_SHOWN, true).apply()
    }

    private fun normalizeAccountKey(accountJid: String): String =
        accountJid.trim().substringBefore("/").lowercase(Locale.ROOT)

    fun getRegisteredPushState(context: Context, accountJid: String = ""): RegisteredPushState? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cleanAcct = normalizeAccountKey(accountJid)
        if (cleanAcct.isNotBlank()) {
            val suffix = "_$cleanAcct"
            val acctPushJid = prefs.getString("$KEY_REG_PUSH_JID$suffix", null)?.takeIf { it.isNotBlank() }
            val acctNode = prefs.getString("$KEY_REG_PUSH_NODE$suffix", null)?.takeIf { it.isNotBlank() }
            val acctToken = prefs.getString("$KEY_REG_FCM_TOKEN$suffix", null)?.takeIf { it.isNotBlank() }
            if (acctPushJid != null && acctNode != null && acctToken != null) {
                return RegisteredPushState(cleanAcct, acctPushJid, acctNode, acctToken)
            }
            val legacyAcct = prefs.getString(KEY_REG_ACCOUNT_JID, null)?.let(::normalizeAccountKey).orEmpty()
            if (legacyAcct != cleanAcct) return null
        }
        val acct = prefs.getString(KEY_REG_ACCOUNT_JID, null)?.takeIf { it.isNotBlank() } ?: return null
        val pushJid = prefs.getString(KEY_REG_PUSH_JID, null)?.takeIf { it.isNotBlank() } ?: return null
        val node = prefs.getString(KEY_REG_PUSH_NODE, null)?.takeIf { it.isNotBlank() } ?: return null
        val token = prefs.getString(KEY_REG_FCM_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
        return RegisteredPushState(acct, pushJid, node, token)
    }

    fun isPushRegisteredFor(
        context: Context,
        accountJid: String,
        pushServiceJid: String,
        node: String,
        token: String
    ): Boolean {
        val existing = getRegisteredPushState(context, accountJid) ?: return false
        return existing.accountJid.equals(accountJid, ignoreCase = true) &&
            existing.pushServiceJid.equals(pushServiceJid, ignoreCase = true) &&
            existing.node == node &&
            existing.token == token
    }

    fun saveRegisteredPushState(
        context: Context,
        accountJid: String,
        pushServiceJid: String,
        node: String,
        token: String
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cleanAcct = normalizeAccountKey(accountJid)
        prefs.edit().apply {
            if (cleanAcct.isNotBlank()) {
                val suffix = "_$cleanAcct"
                putString("$KEY_REG_ACCOUNT_JID$suffix", cleanAcct)
                putString("$KEY_REG_PUSH_JID$suffix", pushServiceJid)
                putString("$KEY_REG_PUSH_NODE$suffix", node)
                putString("$KEY_REG_FCM_TOKEN$suffix", token)
            }
            putString(KEY_REG_ACCOUNT_JID, cleanAcct.ifBlank { accountJid })
            putString(KEY_REG_PUSH_JID, pushServiceJid)
            putString(KEY_REG_PUSH_NODE, node)
            putString(KEY_REG_FCM_TOKEN, token)
            apply()
        }
    }

    fun clearRegisteredPushState(context: Context, accountJid: String = "") {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cleanAcct = normalizeAccountKey(accountJid)
        prefs.edit().apply {
            if (cleanAcct.isNotBlank()) {
                val suffix = "_$cleanAcct"
                remove("$KEY_REG_ACCOUNT_JID$suffix")
                remove("$KEY_REG_PUSH_JID$suffix")
                remove("$KEY_REG_PUSH_NODE$suffix")
                remove("$KEY_REG_FCM_TOKEN$suffix")
                val legacyAcct = prefs.getString(KEY_REG_ACCOUNT_JID, null)?.let(::normalizeAccountKey).orEmpty()
                if (legacyAcct == cleanAcct) {
                    remove(KEY_REG_ACCOUNT_JID)
                    remove(KEY_REG_PUSH_JID)
                    remove(KEY_REG_PUSH_NODE)
                    remove(KEY_REG_FCM_TOKEN)
                }
            } else {
                prefs.all.keys
                    .filter { it.startsWith("xep0357_") }
                    .forEach { remove(it) }
            }
            apply()
        }
    }

    /**
     * Single source of truth for notification eligibility across both live XMPP and FCM push paths.
     */
    fun shouldNotify(
        roomJid: String,
        notificationMode: Int,
        isMention: Boolean,
        isWhisper: Boolean,
        isDirect: Boolean,
        isOmemo: Boolean = false,
        accountJid: String = ""
    ): Boolean {
        if (!_isPushEnabled.value) return false
        val matchesActiveRoom = !activeRoomJid.isNullOrBlank() &&
            activeRoomJid.equals(roomJid, ignoreCase = true)
        val cleanAcct = normalizeAccountKey(accountJid)
        val matchesActiveAccount = activeAccountJid.isNullOrBlank() ||
            cleanAcct.isBlank() ||
            activeAccountJid.equals(cleanAcct, ignoreCase = true)
        if (isAppInForeground && matchesActiveRoom && matchesActiveAccount) {
            return false
        }
        return when (notificationMode) {
            2 -> false // Muted
            1 -> isDirect || isWhisper || isMention
            0 -> {
                if (!isWhisper && !isDirect && _isMucMentionOnly.value && !isMention && !isOmemo) {
                    false
                } else {
                    true
                }
            }
            else -> true
        }
    }

    fun createNotificationChannels(context: Context) {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val notificationManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
                val defaultSoundUri = runCatching {
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                }.getOrNull()
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()

                // MUC Group Chat Channel
                val mucChannel = NotificationChannel(
                    CHANNEL_MUC,
                    AppRes.str(appContext, "notif_channel_muc_name"),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = AppRes.str(appContext, "notif_channel_muc_desc")
                    if (defaultSoundUri != null) setSound(defaultSoundUri, audioAttributes)
                    enableVibration(true)
                    vibrationPattern = VIBRATION_PATTERN
                    setShowBadge(true)
                }

                // Private Whisper Channel
                val whisperChannel = NotificationChannel(
                    CHANNEL_WHISPER,
                    AppRes.str(appContext, "notif_channel_whisper_name"),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = AppRes.str(appContext, "notif_channel_whisper_desc")
                    if (defaultSoundUri != null) setSound(defaultSoundUri, audioAttributes)
                    enableVibration(true)
                    vibrationPattern = VIBRATION_PATTERN
                    setShowBadge(true)
                }

                // Direct 1-on-1 Chat Channel
                val directChannel = NotificationChannel(
                    CHANNEL_DIRECT,
                    AppRes.str(appContext, "notif_channel_direct_name"),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = AppRes.str(appContext, "notif_channel_direct_desc")
                    if (defaultSoundUri != null) setSound(defaultSoundUri, audioAttributes)
                    enableVibration(true)
                    vibrationPattern = VIBRATION_PATTERN
                    setShowBadge(true)
                }

                // InChat Feed Channel
                val feedChannel = NotificationChannel(
                    CHANNEL_FEED,
                    AppRes.str(appContext, "notif_channel_feed_name"),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = AppRes.str(appContext, "notif_channel_feed_desc")
                    if (defaultSoundUri != null) setSound(defaultSoundUri, audioAttributes)
                    enableVibration(true)
                    vibrationPattern = VIBRATION_PATTERN
                    setShowBadge(true)
                }

                // InChat Call Channel
                val ringtoneUri = runCatching {
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                }.getOrNull()
                val ringtoneAudioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val callChannel = NotificationChannel(
                    CHANNEL_CALL,
                    AppRes.str(appContext, "notif_channel_call_name"),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = AppRes.str(appContext, "notif_channel_call_desc")
                    if (ringtoneUri != null) setSound(ringtoneUri, ringtoneAudioAttrs)
                    enableVibration(true)
                    vibrationPattern = CALL_VIBRATION_PATTERN
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setShowBadge(true)
                }

                notificationManager.createNotificationChannel(mucChannel)
                notificationManager.createNotificationChannel(whisperChannel)
                notificationManager.createNotificationChannel(directChannel)
                notificationManager.createNotificationChannel(feedChannel)
                notificationManager.createNotificationChannel(callChannel)
            } catch (t: Throwable) {
                android.util.Log.w("FcmPushManager", "Failed to create FCM notification channels: ${t.message}")
            }
        }
    }

    /**
     * Shows an Android system notification for an incoming message (live XMPP or FCM).
     */
    fun showSystemNotification(
        context: Context,
        payload: PushMessagePayload,
        bypassDedup: Boolean = false
    ): Boolean {
        ensureInitialized(context)
        if (!_isPushEnabled.value) return false

        // If the user is currently viewing this room for this account in foreground, suppress notification
        val cleanPayloadAcct = normalizeAccountKey(payload.accountJid)
        val matchesActiveRoom = activeRoomJid != null && activeRoomJid.equals(payload.roomJid, ignoreCase = true)
        val matchesActiveAccount = activeAccountJid.isNullOrBlank() ||
            cleanPayloadAcct.isBlank() ||
            activeAccountJid.equals(cleanPayloadAcct, ignoreCase = true)
        if (!bypassDedup && isAppInForeground && matchesActiveRoom && matchesActiveAccount) {
            return false
        }

        val appContext = context.applicationContext
        val channelId = when {
            payload.isWhisper -> CHANNEL_WHISPER
            payload.isDirect -> CHANNEL_DIRECT
            else -> CHANNEL_MUC
        }

        val notificationId = getNotificationId(payload.roomJid, cleanPayloadAcct)
        val normalizedKey = normalizeRoomKey(payload.roomJid, cleanPayloadAcct)
        val senderDisplay = resolveSenderDisplayName(appContext, payload)

        val explicitServerOrStanzaId = payload.serverMsgId?.trim()?.takeIf { it.isNotBlank() }
            ?: payload.stanzaId?.trim()?.takeIf { it.isNotBlank() }
        val idDedupKey = explicitServerOrStanzaId?.let { "$normalizedKey|id|$it" }
        val roundedBucket = payload.timestamp / 5_000L
        val fallbackHash = sha256Hex("${payload.senderNickname.trim().lowercase(Locale.ROOT)}|${payload.body.trim()}|$roundedBucket")
        val fallbackDedupKey = "$normalizedKey|hash|$fallbackHash"
        val primaryDedupKey = if (bypassDedup) "$normalizedKey|test|${payload.messageId}" else (idDedupKey ?: fallbackDedupKey)

        val snapshot = synchronized(historyLock) {
            if (!bypassDedup) {
                val isDuplicateByKey = if (idDedupKey != null) {
                    recentNotificationKeys.containsKey(idDedupKey) ||
                        (recentNotificationKeys.containsKey(fallbackDedupKey) && recentNotificationKeys[fallbackDedupKey] == null)
                } else {
                    recentNotificationKeys.containsKey(fallbackDedupKey)
                }
                if (isDuplicateByKey) {
                    return false
                }
            }

            val state = roomHistories.getOrPut(normalizedKey) {
                RoomNotificationState(
                    roomJid = payload.roomJid,
                    accountJid = cleanPayloadAcct,
                    channelId = channelId,
                    roomTitle = payload.roomTitle,
                    isDirect = payload.isDirect,
                    isWhisper = payload.isWhisper,
                    lastSenderNickname = senderDisplay
                )
            }
            if (cleanPayloadAcct.isNotBlank()) {
                state.accountJid = cleanPayloadAcct
            }

            if (!bypassDedup) {
                val alreadyInRoomHistory = state.messages.any { item ->
                    item.messageId == payload.messageId ||
                        item.dedupKey == primaryDedupKey ||
                        (idDedupKey != null && item.dedupKey == fallbackDedupKey)
                }
                if (alreadyInRoomHistory) {
                    return false
                }
                if (idDedupKey != null) {
                    recentNotificationKeys[idDedupKey] = explicitServerOrStanzaId
                }
                recentNotificationKeys.putIfAbsent(fallbackDedupKey, explicitServerOrStanzaId)
            }

            state.channelId = channelId
            if (!payload.roomTitle.isNullOrBlank()) {
                state.roomTitle = payload.roomTitle
            }
            state.isDirect = payload.isDirect
            state.isWhisper = payload.isWhisper
            state.lastSenderNickname = senderDisplay

            state.messages.add(
                NotificationHistoryItem(
                    messageId = payload.messageId,
                    senderName = senderDisplay,
                    text = payload.body,
                    timestamp = payload.timestamp,
                    isSelf = false,
                    dedupKey = primaryDedupKey
                )
            )
            while (state.messages.size > MAX_MESSAGES_PER_ROOM) {
                state.messages.removeAt(0)
            }
            state.toSnapshot()
        }

        _lastReceivedPayload.value = payload
        return postConversationAndSummary(appContext, notificationId, snapshot, onlyAlertOnce = false)
    }

    fun showIncomingCallNotification(context: Context, call: CallInfo): Boolean {
        val appContext = context.applicationContext
        ensureInitialized(appContext)
        val notificationManager = NotificationManagerCompat.from(appContext)
        if (!canPostNotifications(appContext, notificationManager)) {
            android.util.Log.w(
                "FcmPushManager",
                "[${call.accountJid}] Cannot post incoming call notification (callId=${call.callId}): notifications disabled or permission missing"
            )
            return false
        }

        val isVideo = call.callType.equals("Video", ignoreCase = true)
        val callerDisplay = call.remoteNickname.ifBlank {
            call.remoteJid.substringBefore("@").ifBlank { AppRes.str(appContext, "notif_default_sender") }
        }
        val subtitleText = if (isVideo) {
            AppRes.str(appContext, "notif_incoming_video_call")
        } else {
            AppRes.str(appContext, "notif_incoming_voice_call")
        }

        val launchClass = AppBuildInfo.launchActivityClass
        fun buildCallActivityIntent(intentAction: String): Intent {
            return (if (launchClass != null) {
                Intent(appContext, launchClass)
            } else {
                appContext.packageManager.getLaunchIntentForPackage(appContext.packageName) ?: Intent()
            }).apply {
                action = intentAction
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_CALL_ID, call.callId)
                putExtra(EXTRA_CALL_TYPE, call.callType)
                if (call.accountJid.isNotBlank()) {
                    putExtra(EXTRA_ACCOUNT_JID, call.accountJid)
                }
            }
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            appContext,
            CALL_CONTENT_REQUEST_CODE,
            buildCallActivityIntent(ACTION_OPEN_CALL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val acceptPendingIntent = PendingIntent.getActivity(
            appContext,
            CALL_ACCEPT_REQUEST_CODE,
            buildCallActivityIntent(ACTION_ACCEPT_CALL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val rejectIntent = Intent(appContext, NotificationActionReceiver::class.java).apply {
            action = ACTION_REJECT_CALL
            putExtra(EXTRA_CALL_ID, call.callId)
            if (call.accountJid.isNotBlank()) {
                putExtra(EXTRA_ACCOUNT_JID, call.accountJid)
            }
        }
        val rejectPendingIntent = PendingIntent.getBroadcast(
            appContext,
            CALL_REJECT_REQUEST_CODE,
            rejectIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val smallIconId = AppRes.drawableId(appContext, "ic_notification_small")
            .takeIf { it != 0 } ?: android.R.drawable.sym_call_incoming
        val bareRemoteJid = call.remoteJid.substringBefore("/").trim()
        val avatarBytes = if (bareRemoteJid.isNotBlank()) {
            runCatching {
                com.ndregil.inchat.core.AvatarCacheRegistry.provider?.getCachedAvatarOnly(appContext, bareRemoteJid)
                    ?: com.ndregil.inchat.core.AvatarCacheRegistry.provider?.getRoomAvatar(appContext, bareRemoteJid)
            }.getOrNull()
        } else null
        val callerAvatarBitmap = avatarBytes?.takeIf { it.isNotEmpty() }?.let { bytes ->
            runCatching { android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()
        }
        val largeIconBitmap = callerAvatarBitmap ?: getLargeIconBitmap(appContext)
        val callerPerson = Person.Builder()
            .setName(callerDisplay)
            .apply {
                if (callerAvatarBitmap != null) {
                    setIcon(androidx.core.graphics.drawable.IconCompat.createWithBitmap(callerAvatarBitmap))
                }
            }
            .build()

        val localizedSubtitle = runCatching {
            val prefLang = kotlinx.coroutines.runBlocking {
                com.ndregil.inchat.data.local.ThemePreferencesManager(appContext).themePreferences.first().appLanguage
            }
            val effectiveLang = if (prefLang.isBlank() || prefLang.equals("system", ignoreCase = true)) {
                Locale.getDefault().language
            } else {
                prefLang
            }
            val s = com.ndregil.inchat.ui.i18n.getAppStrings(effectiveLang)
            if (isVideo) s.incomingVideoCallNotif else s.incomingVoiceCallNotif
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: subtitleText

        val notification = NotificationCompat.Builder(appContext, CHANNEL_CALL)
            .setSmallIcon(smallIconId)
            .apply {
                if (largeIconBitmap != null) setLargeIcon(largeIconBitmap)
                if (call.accountJid.isNotBlank() && hasMultipleAccounts) setSubText(call.accountJid)
            }
            .setColor(NOTIFICATION_COLOR)
            .setContentTitle(callerDisplay)
            .setContentText(localizedSubtitle)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setTimeoutAfter(45_000L)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setStyle(
                NotificationCompat.CallStyle.forIncomingCall(
                    callerPerson,
                    rejectPendingIntent,
                    acceptPendingIntent
                ).setIsVideo(isVideo)
            )
            .build().apply {
                flags = flags or Notification.FLAG_INSISTENT
            }

        return try {
            activeIncomingCallId = call.callId
            notificationManager.notify(CALL_NOTIFICATION_ID, notification)
            android.util.Log.i(
                "FcmPushManager",
                "[${call.accountJid}] Posted incoming call notification (id=$CALL_NOTIFICATION_ID, callId=${call.callId}, multiAcct=$hasMultipleAccounts)"
            )
            true
        } catch (se: SecurityException) {
            android.util.Log.w("FcmPushManager", "[${call.accountJid}] Failed posting incoming call notification (SecurityException): ${se.message}")
            false
        } catch (e: Exception) {
            android.util.Log.w("FcmPushManager", "[${call.accountJid}] Failed posting incoming call notification: ${e.message}", e)
            false
        }
    }

    fun cancelIncomingCallNotification(context: Context, callId: String? = null) {
        val currentId = activeIncomingCallId
        if (!callId.isNullOrBlank() && currentId != null && currentId != callId) return
        activeIncomingCallId = null
        try {
            NotificationManagerCompat.from(context.applicationContext).cancel(CALL_NOTIFICATION_ID)
        } catch (_: Exception) {
        }
    }

    /**
     * Shows a dedicated Feed notification (for Feed likes and comments) that opens the Feed tab
     * without polluting 1-on-1 chat history or showing chat Direct Reply actions.
     */
    fun shouldNotifyFeed(feedType: FeedNotificationType): Boolean {
        if (!_isPushEnabled.value || !_isFeedNotifEnabled.value) return false
        return when (feedType) {
            FeedNotificationType.COMMENT -> _isFeedCommentsNotifEnabled.value
            FeedNotificationType.POST_LIKE,
            FeedNotificationType.COMMENT_LIKE -> _isFeedLikesNotifEnabled.value
        }
    }

    fun showFeedNotification(
        context: Context,
        eventKey: String,
        messageId: String,
        senderJid: String,
        senderName: String,
        bodyText: String,
        timestamp: Long = System.currentTimeMillis(),
        postId: String? = null,
        commentId: String? = null,
        openComments: Boolean = false,
        feedType: FeedNotificationType = FeedNotificationType.COMMENT,
        bypassDedup: Boolean = false
    ): Boolean {
        ensureInitialized(context)
        if (!shouldNotifyFeed(feedType)) return false

        val appContext = context.applicationContext
        val notificationManager = NotificationManagerCompat.from(appContext)
        if (!canPostNotifications(appContext, notificationManager)) return false

        val cleanSenderJid = senderJid.trim().substringBefore("/").lowercase(Locale.ROOT)
        val cleanTitle = senderName.trim().ifBlank {
            cleanSenderJid.substringBefore("@").ifBlank { AppRes.str(appContext, "app_name") }
        }
        val cleanBody = bodyText.trim().ifBlank { AppRes.str(appContext, "notif_channel_feed_name") }
        val normalizedFeedKey = "feed_notif:${eventKey.trim().lowercase(Locale.ROOT)}"
        val roundedBucket = timestamp / 5_000L
        val idDedupKey = messageId.trim().takeIf { it.isNotBlank() }?.let { "$normalizedFeedKey|id|$it" }
        val fallbackDedupKey = "$normalizedFeedKey|hash|${sha256Hex("$cleanSenderJid|$cleanBody|$roundedBucket")}"

        if (!bypassDedup) {
            synchronized(historyLock) {
                val isDuplicate = (idDedupKey != null && recentNotificationKeys.containsKey(idDedupKey)) ||
                    recentNotificationKeys.containsKey(fallbackDedupKey)
                if (isDuplicate) return false
                if (idDedupKey != null) {
                    recentNotificationKeys[idDedupKey] = messageId
                }
                recentNotificationKeys.putIfAbsent(fallbackDedupKey, messageId)
            }
        }

        val notificationId = getNotificationId("feed_notif:${cleanSenderJid}:${postId.orEmpty()}")
        val launchClass = AppBuildInfo.launchActivityClass
        val contentIntent = (if (launchClass != null) {
            Intent(appContext, launchClass)
        } else {
            appContext.packageManager.getLaunchIntentForPackage(appContext.packageName) ?: Intent()
        }).apply {
            action = ACTION_OPEN_FEED
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!postId.isNullOrBlank()) {
                putExtra(EXTRA_FEED_POST_ID, postId)
            }
            if (!commentId.isNullOrBlank()) {
                putExtra(EXTRA_FEED_COMMENT_ID, commentId)
            }
            putExtra(EXTRA_FEED_OPEN_COMMENTS, openComments || !commentId.isNullOrBlank())
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            getContentRequestCode(notificationId),
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val smallIconId = AppRes.drawableId(appContext, "ic_notification_small")
            .takeIf { it != 0 } ?: android.R.drawable.stat_notify_chat
        val largeIconBitmap = getLargeIconBitmap(appContext)
        val channelName = AppRes.str(appContext, "notif_channel_feed_name")

        val notification = NotificationCompat.Builder(appContext, CHANNEL_FEED)
            .setSmallIcon(smallIconId)
            .apply {
                if (largeIconBitmap != null) {
                    setLargeIcon(largeIconBitmap)
                }
            }
            .setColor(NOTIFICATION_COLOR)
            .setSubText(channelName)
            .setContentTitle(cleanTitle)
            .setContentText(cleanBody)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(cleanTitle)
                    .bigText(cleanBody)
            )
            .setWhen(timestamp)
            .setShowWhen(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setAutoCancel(true)
            .setGroup("com.ndregil.inchat.FEED_GROUP")
            .setContentIntent(contentPendingIntent)
            .apply {
                if (!_isVibrationEnabled.value) {
                    setVibrate(longArrayOf(0L))
                }
            }
            .build()

        return try {
            notificationManager.notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun clearRoomNotificationHistory(context: Context, roomJid: String, accountJid: String = "") {
        val appContext = context.applicationContext
        val cleanRoom = roomJid.trim().lowercase(Locale.ROOT)
        val cleanAcct = normalizeAccountKey(accountJid)
        val idsToCancel = mutableListOf<Int>()
        val activeSnapshots: List<RoomNotificationSnapshot>
        synchronized(historyLock) {
            if (cleanAcct.isNotBlank()) {
                val normalizedKey = normalizeRoomKey(roomJid, cleanAcct)
                roomHistories.remove(normalizedKey)
                idsToCancel += getNotificationId(roomJid, cleanAcct)
            } else {
                val matchingKeys = roomHistories.keys.filter { key ->
                    key == cleanRoom || key.endsWith("|$cleanRoom")
                }
                matchingKeys.forEach { key ->
                    val removed = roomHistories.remove(key)
                    idsToCancel += getNotificationId(roomJid, removed?.accountJid.orEmpty())
                }
                idsToCancel += getNotificationId(roomJid, "")
            }
            activeSnapshots = roomHistories.values.map { it.toSnapshot() }
        }
        val notificationManager = NotificationManagerCompat.from(appContext)
        idsToCancel.distinct().forEach { id ->
            try {
                notificationManager.cancel(id)
            } catch (_: Exception) {
            }
        }
        updateOrCancelSummary(appContext, notificationManager, activeSnapshots)
    }

    fun appendReplyAndUpdateNotification(
        context: Context,
        roomJid: String,
        replyText: String,
        notificationId: Int,
        accountJid: String = ""
    ) {
        val appContext = context.applicationContext
        val cleanAcct = normalizeAccountKey(accountJid)
        val normalizedKey = normalizeRoomKey(roomJid, cleanAcct)
        val snapshot = synchronized(historyLock) {
            val state = roomHistories.getOrPut(normalizedKey) {
                RoomNotificationState(
                    roomJid = roomJid,
                    accountJid = cleanAcct,
                    channelId = CHANNEL_MUC,
                    roomTitle = null,
                    isDirect = false,
                    isWhisper = false,
                    lastSenderNickname = roomJid.substringBefore("@")
                )
            }
            state.messages.add(
                NotificationHistoryItem(
                    messageId = UUID.randomUUID().toString(),
                    senderName = AppRes.str(appContext, "notif_person_me"),
                    text = replyText,
                    timestamp = System.currentTimeMillis(),
                    isSelf = true
                )
            )
            while (state.messages.size > MAX_MESSAGES_PER_ROOM) {
                state.messages.removeAt(0)
            }
            state.toSnapshot()
        }
        postConversationAndSummary(appContext, notificationId, snapshot, onlyAlertOnce = true)
    }

    fun refreshNotificationReplyIndicator(
        context: Context,
        roomJid: String,
        notificationId: Int,
        isDirect: Boolean = false,
        isWhisper: Boolean = false,
        senderNickname: String = "",
        accountJid: String = ""
    ) {
        if (notificationId == -1) return
        val appContext = context.applicationContext
        val cleanAcct = normalizeAccountKey(accountJid)
        val normalizedKey = normalizeRoomKey(roomJid, cleanAcct)
        val snapshot = synchronized(historyLock) {
            roomHistories[normalizedKey]?.toSnapshot()
        }
        if (snapshot != null) {
            postConversationAndSummary(appContext, notificationId, snapshot, onlyAlertOnce = true)
        } else {
            val fallbackSnapshot = buildFallbackSnapshot(
                roomJid = roomJid,
                accountJid = cleanAcct,
                isDirect = isDirect,
                isWhisper = isWhisper,
                senderNickname = senderNickname,
                fallbackMessage = AppRes.str(appContext, "notif_default_body")
            )
            postConversationAndSummary(appContext, notificationId, fallbackSnapshot, onlyAlertOnce = true)
        }
    }

    fun updateNotificationReplyFailure(
        context: Context,
        roomJid: String,
        notificationId: Int,
        errorMessage: String,
        isDirect: Boolean = false,
        isWhisper: Boolean = false,
        senderNickname: String = "",
        accountJid: String = ""
    ) {
        if (notificationId == -1) return
        val appContext = context.applicationContext
        val cleanAcct = normalizeAccountKey(accountJid)
        val normalizedKey = normalizeRoomKey(roomJid, cleanAcct)
        val shortError = errorMessage.trim()
            .ifBlank { AppRes.str(appContext, "notif_reply_failed_default") }
            .take(80)
        val baseSnapshot = synchronized(historyLock) {
            roomHistories[normalizedKey]?.toSnapshot()
        } ?: buildFallbackSnapshot(
            roomJid = roomJid,
            accountJid = cleanAcct,
            isDirect = isDirect,
            isWhisper = isWhisper,
            senderNickname = senderNickname,
            fallbackMessage = shortError
        )
        val failureItem = NotificationHistoryItem(
            messageId = "err_${UUID.randomUUID()}",
            senderName = AppRes.str(appContext, "notif_reply_failed_sender"),
            text = shortError,
            timestamp = System.currentTimeMillis(),
            isSelf = false
        )
        val failureMessages = (baseSnapshot.messages + failureItem).takeLast(MAX_MESSAGES_PER_ROOM)
        val failureSnapshot = baseSnapshot.copy(messages = failureMessages)
        postConversationAndSummary(
            appContext = appContext,
            notificationId = notificationId,
            snapshot = failureSnapshot,
            onlyAlertOnce = true,
            subTextOverride = shortError
        )
    }

    private fun buildFallbackSnapshot(
        roomJid: String,
        accountJid: String = "",
        isDirect: Boolean,
        isWhisper: Boolean,
        senderNickname: String,
        fallbackMessage: String
    ): RoomNotificationSnapshot {
        val channelId = when {
            isWhisper -> CHANNEL_WHISPER
            isDirect -> CHANNEL_DIRECT
            else -> CHANNEL_MUC
        }
        val sender = senderNickname.takeIf { it.isNotBlank() } ?: roomJid.substringBefore("@")
        return RoomNotificationSnapshot(
            roomJid = roomJid,
            accountJid = normalizeAccountKey(accountJid),
            channelId = channelId,
            roomTitle = if (isDirect) sender else roomJid.substringBefore("@"),
            isDirect = isDirect,
            isWhisper = isWhisper,
            lastSenderNickname = sender,
            messages = listOf(
                NotificationHistoryItem(
                    messageId = UUID.randomUUID().toString(),
                    senderName = sender,
                    text = fallbackMessage,
                    timestamp = System.currentTimeMillis(),
                    isSelf = false
                )
            )
        )
    }

    private fun postConversationAndSummary(
        appContext: Context,
        notificationId: Int,
        snapshot: RoomNotificationSnapshot,
        onlyAlertOnce: Boolean,
        subTextOverride: String? = null
    ): Boolean {
        val notificationManager = NotificationManagerCompat.from(appContext)
        if (!canPostNotifications(appContext, notificationManager)) {
            return false
        }

        val notification = buildConversationNotification(
            appContext = appContext,
            notificationId = notificationId,
            snapshot = snapshot,
            onlyAlertOnce = onlyAlertOnce,
            subTextOverride = subTextOverride
        )

        val activeSnapshots = synchronized(historyLock) {
            roomHistories.values.map { it.toSnapshot() }
        }

        return try {
            notificationManager.notify(notificationId, notification)
            updateOrCancelSummary(appContext, notificationManager, activeSnapshots)
            true
        } catch (e: SecurityException) {
            // Missing POST_NOTIFICATIONS permission
            false
        } catch (e: Exception) {
            // Handled safely
            false
        }
    }

    private fun buildConversationNotification(
        appContext: Context,
        notificationId: Int,
        snapshot: RoomNotificationSnapshot,
        onlyAlertOnce: Boolean,
        subTextOverride: String? = null
    ): Notification {
        val launchClass = AppBuildInfo.launchActivityClass
        val contentIntent = (if (launchClass != null) {
            Intent(appContext, launchClass)
        } else {
            appContext.packageManager.getLaunchIntentForPackage(appContext.packageName) ?: Intent()
        }).apply {
            action = if (snapshot.isWhisper) ACTION_OPEN_WHISPER else ACTION_OPEN_ROOM
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_ROOM_JID, snapshot.roomJid)
            if (snapshot.accountJid.isNotBlank()) {
                putExtra(EXTRA_ACCOUNT_JID, snapshot.accountJid)
            }
            putExtra(EXTRA_IS_WHISPER, snapshot.isWhisper)
            putExtra(EXTRA_IS_DIRECT, snapshot.isDirect)
            putExtra(EXTRA_SENDER_NICKNAME, snapshot.lastSenderNickname)
            if (snapshot.isWhisper) {
                putExtra(EXTRA_WHISPER_TOKEN, System.currentTimeMillis())
            }
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            getContentRequestCode(notificationId),
            contentIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action 1: Direct Reply via RemoteInput
        val remoteInput = RemoteInput.Builder(EXTRA_REPLY_TEXT)
            .setLabel(AppRes.str(appContext, "notif_reply_hint"))
            .build()

        val replyIntent = Intent(appContext, NotificationActionReceiver::class.java).apply {
            action = ACTION_REPLY
            putExtra(EXTRA_ROOM_JID, snapshot.roomJid)
            if (snapshot.accountJid.isNotBlank()) {
                putExtra(EXTRA_ACCOUNT_JID, snapshot.accountJid)
            }
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_IS_DIRECT, snapshot.isDirect)
            putExtra(EXTRA_IS_WHISPER, snapshot.isWhisper)
            putExtra(EXTRA_SENDER_NICKNAME, snapshot.lastSenderNickname)
        }
        val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val replyPendingIntent = PendingIntent.getBroadcast(
            appContext,
            getReplyRequestCode(notificationId),
            replyIntent,
            replyFlags
        )
        val replyAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send,
            AppRes.str(appContext, "notif_action_reply"),
            replyPendingIntent
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .build()

        // Action 2: Mark as Read
        val markReadIntent = Intent(appContext, NotificationActionReceiver::class.java).apply {
            action = ACTION_MARK_AS_READ
            putExtra(EXTRA_ROOM_JID, snapshot.roomJid)
            if (snapshot.accountJid.isNotBlank()) {
                putExtra(EXTRA_ACCOUNT_JID, snapshot.accountJid)
            }
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val markReadPendingIntent = PendingIntent.getBroadcast(
            appContext,
            getMarkReadRequestCode(notificationId),
            markReadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val markReadAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_close_clear_cancel,
            AppRes.str(appContext, "notif_action_mark_read"),
            markReadPendingIntent
        ).build()

        val roomDisplay = snapshot.roomTitle?.takeIf { it.isNotBlank() }
            ?: snapshot.roomJid.substringBefore("@")
        val fallbackTitle = when {
            snapshot.isWhisper -> {
                if (!snapshot.roomTitle.isNullOrBlank()) {
                    AppRes.str(
                        appContext,
                        "notif_whisper_title_with_room",
                        snapshot.lastSenderNickname,
                        snapshot.roomTitle
                    )
                } else {
                    AppRes.str(appContext, "notif_whisper_title", snapshot.lastSenderNickname)
                }
            }
            snapshot.isDirect -> roomDisplay
            else -> AppRes.str(
                appContext,
                "notif_muc_title",
                snapshot.lastSenderNickname,
                roomDisplay
            )
        }
        val latestMessageText = snapshot.messages.lastOrNull()?.text.orEmpty()

        val mePerson = Person.Builder()
            .setName(AppRes.str(appContext, "notif_person_me"))
            .build()
        val messagingStyle = NotificationCompat.MessagingStyle(mePerson)
        messagingStyle.setGroupConversation(!snapshot.isDirect)
        if (!snapshot.isDirect) {
            val conversationTitleText = if (snapshot.isWhisper) {
                AppRes.str(appContext, "notif_whisper_conversation_title", roomDisplay)
            } else {
                roomDisplay
            }
            messagingStyle.setConversationTitle(conversationTitleText)
        }
        snapshot.messages.forEach { item ->
            val person = if (item.isSelf) {
                null
            } else {
                Person.Builder().setName(item.senderName).build()
            }
            messagingStyle.addMessage(item.text, item.timestamp, person)
        }

        val smallIconId = AppRes.drawableId(appContext, "ic_notification_small")
            .takeIf { it != 0 } ?: android.R.drawable.stat_notify_chat

        val publicVersion = NotificationCompat.Builder(appContext, snapshot.channelId)
            .setSmallIcon(smallIconId)
            .setColor(NOTIFICATION_COLOR)
            .setContentTitle(AppRes.str(appContext, "app_name"))
            .setContentText(AppRes.str(appContext, "notif_public_hidden_content"))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .build()

        val largeIconBitmap = getLargeIconBitmap(appContext)

        val effectiveSubText = subTextOverride?.takeIf { it.isNotBlank() }
            ?: snapshot.accountJid.takeIf { it.isNotBlank() && hasMultipleAccounts }
        val selectedSound = if (snapshot.isDirect || snapshot.isWhisper) _privateSound.value else _mucSound.value
        val isSilentSound = selectedSound.equals("Silent", ignoreCase = true)
        val vibEnabled = _isVibrationEnabled.value
        return NotificationCompat.Builder(appContext, snapshot.channelId)
            .setSmallIcon(smallIconId)
            .apply {
                if (largeIconBitmap != null) {
                    setLargeIcon(largeIconBitmap)
                }
                if (!effectiveSubText.isNullOrBlank()) {
                    setSubText(effectiveSubText)
                }
                if (isSilentSound) {
                    setSilent(true)
                } else if (!vibEnabled) {
                    setVibrate(longArrayOf(0L))
                }
            }
            .setColor(NOTIFICATION_COLOR)
            .setContentTitle(fallbackTitle)
            .setContentText(latestMessageText)
            .setStyle(messagingStyle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setOnlyAlertOnce(onlyAlertOnce)
            .setGroup(NOTIFICATION_GROUP_KEY)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(contentPendingIntent)
            .addAction(replyAction)
            .addAction(markReadAction)
            .build()
    }

    private fun updateOrCancelSummary(
        appContext: Context,
        notificationManager: NotificationManagerCompat,
        activeSnapshots: List<RoomNotificationSnapshot>
    ) {
        if (activeSnapshots.isEmpty()) {
            try {
                notificationManager.cancel(SUMMARY_NOTIFICATION_ID)
            } catch (_: Exception) {
            }
            return
        }

        if (!canPostNotifications(appContext, notificationManager)) {
            return
        }

        val roomCount = activeSnapshots.size
        val totalMessages = activeSnapshots.sumOf { it.messages.size }
        val summaryChannelId = activeSnapshots.lastOrNull()?.channelId ?: CHANNEL_MUC

        val launchClass = AppBuildInfo.launchActivityClass
        val summaryIntent = (if (launchClass != null) {
            Intent(appContext, launchClass)
        } else {
            appContext.packageManager.getLaunchIntentForPackage(appContext.packageName) ?: Intent()
        }).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val summaryPendingIntent = PendingIntent.getActivity(
            appContext,
            SUMMARY_REQUEST_CODE,
            summaryIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val inboxStyle = NotificationCompat.InboxStyle()
            .setBigContentTitle(AppRes.str(appContext, "notif_summary_title"))
            .setSummaryText(AppRes.str(appContext, "notif_summary_subtext", roomCount))
        activeSnapshots.takeLast(MAX_MESSAGES_PER_ROOM).forEach { room ->
            val latest = room.messages.lastOrNull()
            if (latest != null) {
                inboxStyle.addLine("${latest.senderName}: ${latest.text}")
            }
        }

        val smallIconId = AppRes.drawableId(appContext, "ic_notification_small")
            .takeIf { it != 0 } ?: android.R.drawable.stat_notify_chat

        val publicSummary = NotificationCompat.Builder(appContext, summaryChannelId)
            .setSmallIcon(smallIconId)
            .setColor(NOTIFICATION_COLOR)
            .setContentTitle(AppRes.str(appContext, "app_name"))
            .setContentText(AppRes.str(appContext, "notif_public_hidden_content"))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .build()

        val summaryNotification = NotificationCompat.Builder(appContext, summaryChannelId)
            .setSmallIcon(smallIconId)
            .setColor(NOTIFICATION_COLOR)
            .setContentTitle(AppRes.str(appContext, "notif_summary_title"))
            .setContentText(AppRes.str(appContext, "notif_summary_text", totalMessages, roomCount))
            .setStyle(inboxStyle)
            .setGroup(NOTIFICATION_GROUP_KEY)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicSummary)
            .setAutoCancel(true)
            .setContentIntent(summaryPendingIntent)
            .build()

        try {
            notificationManager.notify(SUMMARY_NOTIFICATION_ID, summaryNotification)
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    private fun canPostNotifications(
        appContext: Context,
        notificationManager: NotificationManagerCompat
    ): Boolean {
        if (!notificationManager.areNotificationsEnabled()) {
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return true
    }

    private fun getLargeIconBitmap(context: Context): Bitmap? {
        val existing = cachedLargeIcon
        if (existing != null && !existing.isRecycled) {
            return existing
        }
        return synchronized(largeIconLock) {
            val recheck = cachedLargeIcon
            if (recheck != null && !recheck.isRecycled) {
                recheck
            } else {
                try {
                    val largeIconId = AppRes.drawableId(context, "ic_notifications")
                    if (largeIconId != 0) {
                        BitmapFactory.decodeResource(context.applicationContext.resources, largeIconId)
                            ?.also { cachedLargeIcon = it }
                    } else null
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    private fun resolveSenderDisplayName(appContext: Context, payload: PushMessagePayload): String {
        return when {
            payload.isDirect -> payload.roomTitle?.takeIf { it.isNotBlank() }
                ?: payload.senderNickname.ifBlank { payload.roomJid.substringBefore("@") }
            payload.senderNickname.isNotBlank() -> payload.senderNickname
            else -> AppRes.str(appContext, "app_name")
        }
    }

    private fun normalizeRoomKey(roomJid: String, accountJid: String = ""): String {
        val cleanRoom = roomJid.trim().lowercase(Locale.ROOT)
        val cleanAcct = normalizeAccountKey(accountJid)
        return if (cleanAcct.isNotBlank()) "$cleanAcct|$cleanRoom" else cleanRoom
    }

    private fun getNotificationId(roomJid: String, accountJid: String = ""): Int {
        val key = normalizeRoomKey(roomJid, accountJid)
        roomNotificationIds[key]?.let { return it }
        return synchronized(idLock) {
            roomNotificationIds[key]?.let { return it }
            val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
            val rawInt = ByteBuffer.wrap(digest, 0, 4).int and 0x7FFFFFFF
            var candidate = ROOM_NOTIFICATION_ID_BASE + (rawInt % ROOM_NOTIFICATION_ID_RANGE)
            while (!usedNotificationIds.add(candidate)) {
                candidate = if (candidate >= ROOM_NOTIFICATION_ID_BASE + ROOM_NOTIFICATION_ID_RANGE - 1) {
                    ROOM_NOTIFICATION_ID_BASE
                } else {
                    candidate + 1
                }
            }
            roomNotificationIds[key] = candidate
            candidate
        }
    }

    private fun getContentRequestCode(notificationId: Int): Int = notificationId * 4

    private fun getMarkReadRequestCode(notificationId: Int): Int = notificationId * 4 + 1

    private fun getReplyRequestCode(notificationId: Int): Int = notificationId * 4 + 2

    private fun RoomNotificationState.toSnapshot(): RoomNotificationSnapshot =
        RoomNotificationSnapshot(
            roomJid = roomJid,
            accountJid = accountJid,
            channelId = channelId,
            roomTitle = roomTitle,
            isDirect = isDirect,
            isWhisper = isWhisper,
            lastSenderNickname = lastSenderNickname,
            messages = messages.toList()
        )
}
