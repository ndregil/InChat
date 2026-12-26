package com.ndregil.inchat

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ndregil.inchat.core.AppRes
import com.ndregil.inchat.data.local.AppDatabase
import com.ndregil.inchat.data.local.entity.RoomEntity
import com.ndregil.inchat.data.model.CallInfo
import com.ndregil.inchat.data.model.CallState
import com.ndregil.inchat.data.model.OccupantAffiliation
import com.ndregil.inchat.data.model.OccupantRole
import com.ndregil.inchat.data.network.fcm.FcmPushManager
import com.ndregil.inchat.data.network.fcm.NotificationActionReceiver
import com.ndregil.inchat.data.network.fcm.PushMessagePayload
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FcmPushNotificationTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private val testRoomJid = "general@conference.xmpp.today"

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        FcmPushManager.init(context)
        FcmPushManager.createNotificationChannels(context)
        FcmPushManager.setPushEnabled(context, true)
        FcmPushManager.isAppInForeground = false
        FcmPushManager.activeRoomJid = null
        FcmPushManager.activeAccountJid = null
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun testNotificationChannelsCreated() {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val mucChannel = notificationManager.getNotificationChannel(FcmPushManager.CHANNEL_MUC)
        val whisperChannel = notificationManager.getNotificationChannel(FcmPushManager.CHANNEL_WHISPER)
        val directChannel = notificationManager.getNotificationChannel(FcmPushManager.CHANNEL_DIRECT)

        assertNotNull("MUC notification channel should exist", mucChannel)
        assertNotNull("Whisper notification channel should exist", whisperChannel)
        assertNotNull("Direct notification channel should exist", directChannel)
        assertEquals(AppRes.str(context, "notif_channel_muc_name"), mucChannel.name)
        assertEquals(AppRes.str(context, "notif_channel_whisper_name"), whisperChannel.name)
        assertEquals(AppRes.str(context, "notif_channel_direct_name"), directChannel.name)
    }

    @Test
    fun testTokenUpdateAndPreferences() {
        val testToken = "test_fcm_token_12345"
        FcmPushManager.updateToken(context, testToken)

        assertEquals(testToken, FcmPushManager.fcmToken.value)

        val prefs = context.getSharedPreferences("xmpp_fcm_prefs", Context.MODE_PRIVATE)
        assertEquals(testToken, prefs.getString("fcm_token", null))
    }

    @Test
    fun testPushEnableDisableToggle() {
        FcmPushManager.setPushEnabled(context, false)
        assertFalse(FcmPushManager.isPushEnabled.value)

        FcmPushManager.setPushEnabled(context, true)
        assertTrue(FcmPushManager.isPushEnabled.value)
    }

    @Test
    fun testSystemNotificationDispatchedForBackgroundMessage() {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = shadowOf(notificationManager)

        val payload = PushMessagePayload(
            roomJid = testRoomJid,
            senderNickname = "ServerBot",
            body = "Pengujian pesan FCM di latar belakang",
            isWhisper = false
        )

        FcmPushManager.showSystemNotification(context, payload)

        val notifications = shadowNotificationManager.allNotifications
        assertTrue("Notification should be posted to system", notifications.isNotEmpty())

        val notification = notifications.last()
        val title = notification.extras.getString("android.title")
        val text = notification.extras.getCharSequence("android.text")?.toString()

        assertTrue(title?.contains("ServerBot") == true)
        assertEquals("Pengujian pesan FCM di latar belakang", text)
    }

    @Test
    fun testDirectMessageUsesDirectChannel() {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = shadowOf(notificationManager)

        val directPayload = PushMessagePayload(
            roomJid = "alice@xmpp.today",
            senderNickname = "Alice Wonderland",
            body = "Halo dari pesan langsung 1-on-1",
            isWhisper = false,
            isDirect = true,
            roomTitle = "Alice Wonderland"
        )

        FcmPushManager.showSystemNotification(context, directPayload)

        val notification = shadowNotificationManager.allNotifications
            .last { (it.flags and Notification.FLAG_GROUP_SUMMARY) == 0 }
        assertEquals(FcmPushManager.CHANNEL_DIRECT, notification.channelId)
        val title = notification.extras.getCharSequence("android.title")?.toString()
        assertEquals("Alice Wonderland", title)
    }

    @Test
    fun testNotificationSuppressedWhenRoomIsActiveInForeground() {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = shadowOf(notificationManager)
        val initialCount = shadowNotificationManager.allNotifications.size

        // Set the active room and foreground
        FcmPushManager.activeRoomJid = testRoomJid
        FcmPushManager.isAppInForeground = true

        val payload = PushMessagePayload(
            roomJid = testRoomJid,
            senderNickname = "ServerBot",
            body = "Pesan ini seharusnya tidak memunculkan notifikasi sistem",
            isWhisper = false
        )

        FcmPushManager.showSystemNotification(context, payload)

        assertEquals("No new notification should be posted when room is active in foreground", initialCount, shadowNotificationManager.allNotifications.size)
    }

    @Test
    fun testNotificationFiresWhenAppIsBackgroundedEvenIfRoomWasActive() {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = shadowOf(notificationManager)

        // User was in this room, but app is now in background
        FcmPushManager.activeRoomJid = testRoomJid
        FcmPushManager.isAppInForeground = false

        val payload = PushMessagePayload(
            roomJid = testRoomJid,
            senderNickname = "ServerBot",
            body = "Pesan masuk saat aplikasi di background harus memunculkan notifikasi",
            isWhisper = false
        )

        FcmPushManager.showSystemNotification(context, payload)

        val notification = shadowNotificationManager.allNotifications.last()
        assertNotNull(notification)
        assertEquals("Pesan masuk saat aplikasi di background harus memunculkan notifikasi", notification.extras.getCharSequence("android.text")?.toString())
    }

    @Test
    fun testWhisperPushNotificationUsesWhisperChannel() {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = shadowOf(notificationManager)

        val payload = PushMessagePayload(
            roomJid = testRoomJid,
            senderNickname = "Alice",
            body = "Pesan rahasia bisikan",
            isWhisper = true
        )

        FcmPushManager.showSystemNotification(context, payload)

        val notification = shadowNotificationManager.allNotifications
            .last { (it.flags and Notification.FLAG_GROUP_SUMMARY) == 0 }
        assertEquals(FcmPushManager.CHANNEL_WHISPER, notification.channelId)
        val title = notification.extras.getCharSequence("android.title")?.toString().orEmpty()
        val expectedConversationTitle = AppRes.str(context, "notif_whisper_conversation_title", "general")
        assertTrue(
            "Expected title '$title' to contain '$expectedConversationTitle' and 'Alice'",
            title.contains(expectedConversationTitle) && title.contains("Alice")
        )
    }

    @Test
    fun testNotificationActionReceiverMarksRoomAsRead() = runBlocking {
        val appDb = AppDatabase.getDatabase(context)
        val roomDao = appDb.roomDao()
        val initialRoom = RoomEntity(
            jid = testRoomJid,
            name = "Ruang Umum",
            topic = "Topik",
            myNickname = "MyNick",
            occupantCount = 3,
            unreadCount = 5,
            lastMessageText = "Pesan lama",
            lastMessageTime = System.currentTimeMillis() - 5000,
            isJoined = true,
            isBookmarked = false,
            myRole = OccupantRole.MEMBER,
            myAffiliation = OccupantAffiliation.MEMBER,
            colorHex = "#4F46E5"
        )
        roomDao.insertOrUpdateRoom(initialRoom)

        val notificationId = (testRoomJid.hashCode() and 0x7FFFFFFF)

        val intent = Intent(FcmPushManager.ACTION_MARK_AS_READ).apply {
            putExtra(FcmPushManager.EXTRA_ROOM_JID, testRoomJid)
            putExtra(FcmPushManager.EXTRA_NOTIFICATION_ID, notificationId)
        }

        val receiver = NotificationActionReceiver()
        receiver.onReceive(context, intent)

        // Give coroutine brief moment to execute
        kotlinx.coroutines.delay(200)

        // Check unread count is reset in the DB
        val updatedRoom = roomDao.getRoomByJid(testRoomJid)
        assertNotNull(updatedRoom)
        assertEquals(0, updatedRoom?.unreadCount)
    }

    @Test
    fun testIncomingCallNotificationPostedWithMultipleAccountsAndUniqueId() {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotificationManager = shadowOf(notificationManager)

        FcmPushManager.hasMultipleAccounts = true
        val incomingCall = CallInfo(
            callId = "call-multi-jid-001",
            remoteJid = "caller@xmpp.today",
            remoteNickname = "Caller",
            callType = "Video",
            state = CallState.INCOMING_RINGING,
            isVideoEnabled = true,
            isSpeakerOn = true,
            accountJid = "second@xmpp.today"
        )

        assertNotEquals(
            "Call notification ID must not collide with XmppForegroundService ID 9999",
            9999,
            FcmPushManager.CALL_NOTIFICATION_ID
        )
        assertNotEquals(
            "Call notification ID must not collide with CallForegroundService ID 9997",
            9997,
            FcmPushManager.CALL_NOTIFICATION_ID
        )

        val posted = FcmPushManager.showIncomingCallNotification(context, incomingCall)
        assertTrue("Incoming call notification should post when multi-account is enabled", posted)

        val activeNotif = shadowNotificationManager.getNotification(FcmPushManager.CALL_NOTIFICATION_ID)
        assertNotNull("Incoming call notification must be retrievable by CALL_NOTIFICATION_ID", activeNotif)
        assertEquals(FcmPushManager.CHANNEL_CALL, activeNotif.channelId)
        assertEquals(Notification.CATEGORY_CALL, activeNotif.category)
        assertEquals("second@xmpp.today", activeNotif.extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString())

        FcmPushManager.cancelIncomingCallNotification(context, incomingCall.callId)
        assertNull(shadowNotificationManager.getNotification(FcmPushManager.CALL_NOTIFICATION_ID))
    }

    @Test
    fun testRegisteredPushStateIsolatedPerAccount() {
        FcmPushManager.clearRegisteredPushState(context)
        val token = "shared_fcm_device_token"
        FcmPushManager.saveRegisteredPushState(context, "first@xmpp.today", "push.xmpp.today", token, token)
        FcmPushManager.saveRegisteredPushState(context, "second@xmpp.today", "push.xmpp.today", token, token)

        assertTrue(FcmPushManager.isPushRegisteredFor(context, "first@xmpp.today", "push.xmpp.today", token, token))
        assertTrue(FcmPushManager.isPushRegisteredFor(context, "second@xmpp.today", "push.xmpp.today", token, token))

        FcmPushManager.clearRegisteredPushState(context, "first@xmpp.today")
        assertNull(FcmPushManager.getRegisteredPushState(context, "first@xmpp.today"))
        val secondState = FcmPushManager.getRegisteredPushState(context, "second@xmpp.today")
        assertNotNull(secondState)
        assertEquals("second@xmpp.today", secondState?.accountJid)
        assertEquals(token, secondState?.token)
    }
}
