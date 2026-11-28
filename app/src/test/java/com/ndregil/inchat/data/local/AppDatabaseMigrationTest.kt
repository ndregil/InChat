package com.ndregil.inchat.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseMigrationTest {

    private val TEST_DB = "migration_test_db"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory()
    )

    @Test
    fun migrate18To20_preservesOldData_andCreatesFeedTablesWithMigrations18To19And19To20() {
        // 1. Create database at version 18 and insert sample data into old tables
        val db = helper.createDatabase(TEST_DB, 18)
        db.execSQL("""
            INSERT INTO accounts (jid, username, domain, nickname, host, port, useTls, statusMessage, password, isActive, lastActiveTime)
            VALUES ('alice@example.com', 'alice', 'example.com', 'Alice', 'example.com', 5222, 1, 'Available', 'pass', 1, 1700000000000)
        """)
        db.close()

        // 2. Run migration chain 18 -> 19 -> 20 and validate against exported 20.json
        val migratedDb = helper.runMigrationsAndValidate(
            TEST_DB,
            20,
            true,
            AppDatabase.MIGRATION_18_19,
            AppDatabase.MIGRATION_19_20
        )

        // 3. Verify old accounts data is completely preserved
        val accountCursor = migratedDb.query("SELECT jid, username, nickname FROM accounts WHERE jid = 'alice@example.com'")
        assertTrue("Old account should exist after migration", accountCursor.moveToFirst())
        assertEquals("alice@example.com", accountCursor.getString(0))
        assertEquals("alice", accountCursor.getString(1))
        assertEquals("Alice", accountCursor.getString(2))
        accountCursor.close()

        // 4. Verify feed_posts table exists with composite primary key (authorJid, id) and pendingDelete
        migratedDb.execSQL("""
            INSERT INTO feed_posts (authorJid, id, authorName, text, cw, visibility, mediaUrls, createdAt, replyTo, boostOf, tags, fetchedAt, pendingDelete)
            VALUES ('bob@example.com', 'post-uuid-1', 'Bob', 'Hello InChat Feed!', NULL, 'public', '[]', 1700000001000, NULL, NULL, NULL, 1700000001000, 0)
        """)
        val feedCursor = migratedDb.query("SELECT authorJid, id, text, visibility, mediaUrls, pendingDelete FROM feed_posts WHERE authorJid = 'bob@example.com' AND id = 'post-uuid-1'")
        assertTrue("New feed post should be readable", feedCursor.moveToFirst())
        assertEquals("bob@example.com", feedCursor.getString(0))
        assertEquals("post-uuid-1", feedCursor.getString(1))
        assertEquals("Hello InChat Feed!", feedCursor.getString(2))
        assertEquals("public", feedCursor.getString(3))
        assertEquals("[]", feedCursor.getString(4))
        assertEquals(0, feedCursor.getInt(5))
        feedCursor.close()

        // 5. Verify follows, muted_blocked, and follow_tombstones tables exist
        migratedDb.execSQL("INSERT INTO follows (jid, nickname, followedAt, subscribed) VALUES ('bob@example.com', 'Bob', 1700000002000, 1)")
        migratedDb.execSQL("INSERT INTO muted_blocked (jid, isMuted, isBlocked, updatedAt) VALUES ('spammer@example.com', 1, 0, 1700000003000)")
        migratedDb.execSQL("INSERT INTO follow_tombstones (jid, unfollowedAt) VALUES ('charlie@example.com', 1700000005000)")

        val tombstoneCursor = migratedDb.query("SELECT jid, unfollowedAt FROM follow_tombstones WHERE jid = 'charlie@example.com'")
        assertTrue(tombstoneCursor.moveToFirst())
        assertEquals("charlie@example.com", tombstoneCursor.getString(0))
        assertEquals(1700000005000L, tombstoneCursor.getLong(1))
        tombstoneCursor.close()
        migratedDb.close()
    }

    @Test
    fun migrate20To21_createsExplorePostsTableWithIndices() {
        val db = helper.createDatabase(TEST_DB, 20)
        db.execSQL("""
            INSERT INTO feed_posts (authorJid, id, authorName, text, cw, visibility, mediaUrls, createdAt, replyTo, boostOf, tags, fetchedAt, pendingDelete)
            VALUES ('alice@example.com', 'post-20', 'Alice', 'Preserved across 20->21', NULL, 'public', '[]', 1700000001000, NULL, NULL, NULL, 1700000001000, 0)
        """)
        db.close()

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 21, true, AppDatabase.MIGRATION_20_21)

        // Verify feed_posts preserved
        val feedCursor = migratedDb.query("SELECT text FROM feed_posts WHERE authorJid = 'alice@example.com' AND id = 'post-20'")
        assertTrue(feedCursor.moveToFirst())
        assertEquals("Preserved across 20->21", feedCursor.getString(0))
        feedCursor.close()

        // Verify explore_posts table created and writable
        migratedDb.execSQL("""
            INSERT INTO explore_posts (id, authorJid, authorName, text, cw, mediaUrls, createdAt, reportCount, fetchedAt, reportedByMe)
            VALUES ('explore-1', 'bob@example.com', 'Bob', 'Halo Jelajah', NULL, '[]', 1700000010000, 0, 1700000010000, 0)
        """)
        val exploreCursor = migratedDb.query("SELECT id, authorJid, text, reportCount, reportedByMe FROM explore_posts WHERE id = 'explore-1'")
        assertTrue(exploreCursor.moveToFirst())
        assertEquals("explore-1", exploreCursor.getString(0))
        assertEquals("bob@example.com", exploreCursor.getString(1))
        assertEquals("Halo Jelajah", exploreCursor.getString(2))
        assertEquals(0, exploreCursor.getInt(3))
        assertEquals(0, exploreCursor.getInt(4))
        exploreCursor.close()
        migratedDb.close()
    }

    @Test
    fun migrate21To22_migratesReportedPosts_addsOwnerUid_kindKey_andIsPublishedToExplore() {
        val db = helper.createDatabase(TEST_DB, 21)
        db.execSQL("""
            INSERT INTO feed_posts (authorJid, id, authorName, text, cw, visibility, mediaUrls, createdAt, replyTo, boostOf, tags, fetchedAt, pendingDelete)
            VALUES ('alice@example.com', 'own-21', 'Alice', 'PEP post', NULL, 'public', '[]', 1700000001000, NULL, NULL, NULL, 1700000001000, 0)
        """)
        db.execSQL("""
            INSERT INTO muted_blocked (jid, isMuted, isBlocked, updatedAt)
            VALUES ('spam@example.com', 1, 0, 1700000002000)
        """)
        db.execSQL("""
            INSERT INTO explore_posts (id, authorJid, authorName, text, cw, mediaUrls, createdAt, reportCount, fetchedAt, reportedByMe)
            VALUES ('exp-rep', 'bad@example.com', 'Bad', 'Reported post', NULL, '[]', 1700000003000, 1, 1700000009000, 1)
        """)
        db.execSQL("""
            INSERT INTO explore_posts (id, authorJid, authorName, text, cw, mediaUrls, createdAt, reportCount, fetchedAt, reportedByMe)
            VALUES ('exp-ok', 'good@example.com', 'Good', 'Normal post', NULL, '[]', 1700000004000, 0, 1700000009500, 0)
        """)
        db.close()

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 22, true, AppDatabase.MIGRATION_21_22)

        // 1. feed_posts has new isPublishedToExplore defaulting to 0
        val feedCursor = migratedDb.query("SELECT isPublishedToExplore FROM feed_posts WHERE authorJid = 'alice@example.com' AND id = 'own-21'")
        assertTrue(feedCursor.moveToFirst())
        assertEquals(0, feedCursor.getInt(0))
        feedCursor.close()

        // 2. explore_reported contains only previously reportedByMe = 1 rows
        val repCursor = migratedDb.query("SELECT postId, reportedAt FROM explore_reported")
        assertTrue(repCursor.moveToFirst())
        assertEquals("exp-rep", repCursor.getString(0))
        assertEquals(1700000009000L, repCursor.getLong(1))
        assertEquals(1, repCursor.count)
        repCursor.close()

        // 3. explore_posts has ownerUid column defaulting to ''
        val expCursor = migratedDb.query("SELECT id, ownerUid FROM explore_posts WHERE id = 'exp-ok'")
        assertTrue(expCursor.moveToFirst())
        assertEquals("exp-ok", expCursor.getString(0))
        assertEquals("", expCursor.getString(1))
        expCursor.close()

        // 4. muted_blocked migrated existing rows with kind='jid' and supports kind='uid'
        val mbCursor = migratedDb.query("SELECT jid, kind, isMuted FROM muted_blocked WHERE jid = 'spam@example.com'")
        assertTrue(mbCursor.moveToFirst())
        assertEquals("spam@example.com", mbCursor.getString(0))
        assertEquals("jid", mbCursor.getString(1))
        assertEquals(1, mbCursor.getInt(2))
        mbCursor.close()

        migratedDb.execSQL("INSERT INTO muted_blocked (jid, kind, isMuted, isBlocked, updatedAt) VALUES ('uid_999', 'uid', 0, 1, 1700000010000)")
        val uidCursor = migratedDb.query("SELECT kind, isBlocked FROM muted_blocked WHERE jid = 'uid_999'")
        assertTrue(uidCursor.moveToFirst())
        assertEquals("uid", uidCursor.getString(0))
        assertEquals(1, uidCursor.getInt(1))
        uidCursor.close()

        migratedDb.close()
    }

    @Test
    fun migrate22To23_createsExploreVerificationsTable() {
        val db = helper.createDatabase(TEST_DB, 22)
        db.execSQL("""
            INSERT INTO explore_posts (id, authorJid, ownerUid, authorName, text, cw, mediaUrls, createdAt, reportCount, fetchedAt)
            VALUES ('exp-22', 'alice@example.com', 'uid_alice', 'Alice', 'Post v22', NULL, '[]', 1700000001000, 0, 1700000002000)
        """)
        db.close()

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 23, true, AppDatabase.MIGRATION_22_23)

        val expCursor = migratedDb.query("SELECT id, text FROM explore_posts WHERE id = 'exp-22'")
        assertTrue(expCursor.moveToFirst())
        assertEquals("Post v22", expCursor.getString(1))
        expCursor.close()

        migratedDb.execSQL("""
            INSERT INTO explore_verifications (postId, authorJid, isVerified, checkedAt)
            VALUES ('exp-22', 'alice@example.com', 1, 1700000005000)
        """)
        val verCursor = migratedDb.query("SELECT postId, authorJid, isVerified, checkedAt FROM explore_verifications WHERE postId = 'exp-22'")
        assertTrue(verCursor.moveToFirst())
        assertEquals("exp-22", verCursor.getString(0))
        assertEquals("alice@example.com", verCursor.getString(1))
        assertEquals(1, verCursor.getInt(2))
        assertEquals(1700000005000L, verCursor.getLong(3))
        verCursor.close()

        migratedDb.close()
    }

    @Test
    fun migrate23To24_dropsFeedAndExploreTables_andPreservesChatData() {
        val db = helper.createDatabase(TEST_DB, 23)

        // Insert real chat data across accounts, rooms, room_configs, messages, and contacts
        db.execSQL("""
            INSERT INTO accounts (jid, username, domain, nickname, host, port, useTls, statusMessage, password, isActive, lastActiveTime)
            VALUES ('user@example.com', 'user', 'example.com', 'UserOne', 'example.com', 5222, 1, 'Online', 'secret123', 1, 1700000000000)
        """)
        db.execSQL("""
            INSERT INTO rooms (jid, name, topic, myNickname, occupantCount, unreadCount, lastMessageText, lastMessageTime, isJoined, isBookmarked, myRole, myAffiliation, colorHex, password, isAutoJoin, bubbleTheme, wallpaperStyle, isGroupChat)
            VALUES ('general@conference.example.com', 'General Chat', 'Chat Only', 'UserOne', 12, 2, 'Halo semua', 1700000100000, 1, 1, 'PARTICIPANT', 'MEMBER', '#0284C7', NULL, 1, 'dregil-theme', 'default', 1)
        """)
        db.execSQL("""
            INSERT INTO room_configs (roomJid, roomName, nickname, password, isAutoJoin, notificationsEnabled, notificationMode, subject, isBookmarked, colorHex, createdAt, lastJoinedAt, bubbleTheme, wallpaperStyle, isGroupChat)
            VALUES ('general@conference.example.com', 'General Chat', 'UserOne', NULL, 1, 1, 0, 'Chat Only', 1, '#0284C7', 1700000000000, 1700000100000, 'dregil-theme', 'default', 1)
        """)
        db.execSQL("""
            INSERT INTO messages (id, roomJid, senderJid, senderNickname, body, timestamp, isMine, messageType, status, recipientNickname, serverMsgId, fileUrl, fileMimeType, fileName, fileSize, replyToMessageId, replyToSender, replyToText, voiceDurationSeconds, translatedBody, translationLanguage, isEncrypted)
            VALUES ('msg-101', 'general@conference.example.com', 'buddy@example.com', 'Buddy', 'Halo semua!', 1700000100000, 0, 'GROUPCHAT', 'DELIVERED', NULL, 'srv-101', NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1)
        """)
        db.execSQL("""
            INSERT INTO contacts (jid, name, nickname, presence, statusMessage, groups, subscriptionType, isPendingApproval, avatar, clientCapsNode, clientCapsVer, clientCapsName, pepActivity, pepMood, pepTune, pepStatus, updatedAt)
            VALUES ('buddy@example.com', 'Buddy', 'Bud', 'AVAILABLE', 'Siap ngobrol', 'Friends', 'both', 0, NULL, 'https://inchat.app', '1.0', 'InChat', NULL, NULL, NULL, NULL, 1700000050000)
        """)

        // Insert legacy feed/explore rows in v23 that should be dropped cleanly
        db.execSQL("""
            INSERT INTO feed_posts (authorJid, id, authorName, text, cw, visibility, mediaUrls, createdAt, replyTo, boostOf, tags, fetchedAt, pendingDelete, isPublishedToExplore)
            VALUES ('buddy@example.com', 'fp-1', 'Buddy', 'Old Feed Post', NULL, 'public', '[]', 1700000001000, NULL, NULL, NULL, 1700000002000, 0, 0)
        """)
        db.execSQL("INSERT INTO follows (jid, nickname, followedAt, subscribed) VALUES ('buddy@example.com', 'Bud', 1700000001000, 1)")
        db.execSQL("INSERT INTO follow_tombstones (jid, unfollowedAt) VALUES ('old@example.com', 1700000001000)")
        db.execSQL("INSERT INTO muted_blocked (jid, kind, isMuted, isBlocked, updatedAt) VALUES ('spam@example.com', 'jid', 1, 0, 1700000001000)")
        db.execSQL("""
            INSERT INTO explore_posts (id, authorJid, ownerUid, authorName, text, cw, mediaUrls, createdAt, reportCount, fetchedAt)
            VALUES ('exp-1', 'buddy@example.com', 'uid_buddy', 'Buddy', 'Old Explore Post', NULL, '[]', 1700000001000, 0, 1700000002000)
        """)
        db.execSQL("INSERT INTO explore_reported (postId, reportedAt) VALUES ('exp-1', 1700000003000)")
        db.execSQL("INSERT INTO explore_verifications (postId, authorJid, isVerified, checkedAt) VALUES ('exp-1', 'buddy@example.com', 1, 1700000004000)")
        db.close()

        // Run migration 23 -> 24 and validate against exported 24.json
        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 24, true, AppDatabase.MIGRATION_23_24)

        // Verify all 7 feed/explore tables are dropped
        val droppedCursor = migratedDb.query(
            """
            SELECT name FROM sqlite_master
            WHERE type = 'table' AND name IN (
                'feed_posts', 'follows', 'follow_tombstones', 'muted_blocked',
                'explore_posts', 'explore_reported', 'explore_verifications'
            )
            """.trimIndent()
        )
        assertEquals("All feed and explore tables must be dropped in v24", 0, droppedCursor.count)
        droppedCursor.close()

        // Verify real chat data remains completely intact
        val accountCursor = migratedDb.query("SELECT jid, nickname, isActive FROM accounts WHERE jid = 'user@example.com'")
        assertTrue(accountCursor.moveToFirst())
        assertEquals("user@example.com", accountCursor.getString(0))
        assertEquals("UserOne", accountCursor.getString(1))
        assertEquals(1, accountCursor.getInt(2))
        accountCursor.close()

        val roomCursor = migratedDb.query("SELECT jid, name, unreadCount, lastMessageText FROM rooms WHERE jid = 'general@conference.example.com'")
        assertTrue(roomCursor.moveToFirst())
        assertEquals("General Chat", roomCursor.getString(1))
        assertEquals(2, roomCursor.getInt(2))
        assertEquals("Halo semua", roomCursor.getString(3))
        roomCursor.close()

        val configCursor = migratedDb.query("SELECT roomJid, isAutoJoin, isBookmarked FROM room_configs WHERE roomJid = 'general@conference.example.com'")
        assertTrue(configCursor.moveToFirst())
        assertEquals(1, configCursor.getInt(1))
        assertEquals(1, configCursor.getInt(2))
        configCursor.close()

        val msgCursor = migratedDb.query("SELECT id, body, senderNickname, isEncrypted FROM messages WHERE id = 'msg-101'")
        assertTrue(msgCursor.moveToFirst())
        assertEquals("Halo semua!", msgCursor.getString(1))
        assertEquals("Buddy", msgCursor.getString(2))
        assertEquals(1, msgCursor.getInt(3))
        msgCursor.close()

        val contactCursor = migratedDb.query("SELECT jid, name, subscriptionType FROM contacts WHERE jid = 'buddy@example.com'")
        assertTrue(contactCursor.moveToFirst())
        assertEquals("Buddy", contactCursor.getString(1))
        assertEquals("both", contactCursor.getString(2))
        contactCursor.close()

        migratedDb.close()
    }
}
