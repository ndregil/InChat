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

    @Test
    fun migrate23To24_preservesAvatarsStoriesStoryViewersClientCapabilities_andIndices() {
        val db = helper.createDatabase(TEST_DB, 23)

        db.execSQL("""
            INSERT INTO avatars (jid, avatarBytes, timestamp)
            VALUES ('buddy@example.com', X'89504E47', 1700000000000)
        """)
        db.execSQL("""
            INSERT INTO stories (id, senderJid, senderName, text, mediaUrl, mediaType, backgroundColorHex, timestamp, isMine, isViewed)
            VALUES ('story-1', 'buddy@example.com', 'Buddy', 'Halo Story', NULL, 'TEXT', '#0284C7', 1700000001000, 0, 0)
        """)
        db.execSQL("""
            INSERT INTO story_viewers (id, storyId, viewerJid, viewerName, viewedAt)
            VALUES ('sv-1', 'story-1', 'user@example.com', 'UserOne', 1700000002000)
        """)
        db.execSQL("""
            INSERT INTO client_capabilities (jid, clientName, version, os, platform, nodeUri, hash, ver, iconResId, rawNode, updatedTimestamp)
            VALUES ('buddy@example.com/mobile', 'InChat', '1.6.1', 'Android', 'ANDROID', 'https://inchat.app', 'sha-1', 'abc123', NULL, 'https://inchat.app', 1700000003000)
        """)
        db.close()

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 24, true, AppDatabase.MIGRATION_23_24)

        val avatarCursor = migratedDb.query("SELECT jid, length(avatarBytes), timestamp FROM avatars WHERE jid = 'buddy@example.com'")
        assertTrue(avatarCursor.moveToFirst())
        assertEquals(4, avatarCursor.getInt(1))
        assertEquals(1700000000000L, avatarCursor.getLong(2))
        avatarCursor.close()

        val storyCursor = migratedDb.query("SELECT id, senderJid, text, mediaType FROM stories WHERE id = 'story-1'")
        assertTrue(storyCursor.moveToFirst())
        assertEquals("buddy@example.com", storyCursor.getString(1))
        assertEquals("Halo Story", storyCursor.getString(2))
        assertEquals("TEXT", storyCursor.getString(3))
        storyCursor.close()

        val viewerCursor = migratedDb.query("SELECT id, storyId, viewerJid, viewerName FROM story_viewers WHERE id = 'sv-1'")
        assertTrue(viewerCursor.moveToFirst())
        assertEquals("story-1", viewerCursor.getString(1))
        assertEquals("user@example.com", viewerCursor.getString(2))
        assertEquals("UserOne", viewerCursor.getString(3))
        viewerCursor.close()

        val capsCursor = migratedDb.query("SELECT jid, clientName, version, platform, ver FROM client_capabilities WHERE jid = 'buddy@example.com/mobile'")
        assertTrue(capsCursor.moveToFirst())
        assertEquals("InChat", capsCursor.getString(1))
        assertEquals("1.6.1", capsCursor.getString(2))
        assertEquals("ANDROID", capsCursor.getString(3))
        assertEquals("abc123", capsCursor.getString(4))
        capsCursor.close()

        val expectedIndices = setOf(
            "index_stories_senderJid",
            "index_stories_timestamp",
            "index_story_viewers_storyId",
            "index_story_viewers_viewerJid",
            "index_story_viewers_storyId_viewerJid"
        )
        val idxCursor = migratedDb.query("SELECT name FROM sqlite_master WHERE type = 'index' AND tbl_name IN ('stories', 'story_viewers')")
        val foundIndices = mutableSetOf<String>()
        while (idxCursor.moveToNext()) {
            foundIndices.add(idxCursor.getString(0))
        }
        idxCursor.close()
        assertTrue("Expected indices $expectedIndices, found $foundIndices", foundIndices.containsAll(expectedIndices))

        migratedDb.close()
    }

    @Test
    fun migrate18To24_fullChain_validatesSchemaAndPreservesCoreData() {
        val db = helper.createDatabase(TEST_DB, 18)
        db.execSQL("""
            INSERT INTO accounts (jid, username, domain, nickname, host, port, useTls, statusMessage, password, isActive, lastActiveTime)
            VALUES ('alice@example.com', 'alice', 'example.com', 'Alice', 'example.com', 5222, 1, 'Hi', 'pw', 1, 1700000000000)
        """)
        db.execSQL("""
            INSERT INTO avatars (jid, avatarBytes, timestamp)
            VALUES ('alice@example.com', X'010203', 1700000000000)
        """)
        db.execSQL("""
            INSERT INTO client_capabilities (jid, clientName, version, os, platform, nodeUri, hash, ver, iconResId, rawNode, updatedTimestamp)
            VALUES ('alice@example.com/res', 'InChat', '1.6.1', 'Android', 'ANDROID', 'https://inchat.app', 'sha-1', 'v1', NULL, 'https://inchat.app', 1700000000000)
        """)
        db.close()

        val migratedDb = helper.runMigrationsAndValidate(
            TEST_DB,
            24,
            true,
            AppDatabase.MIGRATION_18_19,
            AppDatabase.MIGRATION_19_20,
            AppDatabase.MIGRATION_20_21,
            AppDatabase.MIGRATION_21_22,
            AppDatabase.MIGRATION_22_23,
            AppDatabase.MIGRATION_23_24
        )

        val accCursor = migratedDb.query("SELECT jid FROM accounts WHERE jid = 'alice@example.com'")
        assertTrue(accCursor.moveToFirst())
        accCursor.close()

        val avCursor = migratedDb.query("SELECT jid FROM avatars WHERE jid = 'alice@example.com'")
        assertTrue(avCursor.moveToFirst())
        avCursor.close()

        val capCursor = migratedDb.query("SELECT clientName FROM client_capabilities WHERE jid = 'alice@example.com/res'")
        assertTrue(capCursor.moveToFirst())
        assertEquals("InChat", capCursor.getString(0))
        capCursor.close()

        migratedDb.close()
    }

    @Test
    fun migrate24To25_addsSoftwareNameSourceAndClearsLegacyVersionOs() {
        val db = helper.createDatabase(TEST_DB, 24)
        db.execSQL("""
            INSERT INTO client_capabilities (jid, clientName, version, os, platform, nodeUri, hash, ver, iconResId, rawNode, updatedTimestamp)
            VALUES ('peer@example.com/pc', 'Gajim', '1.0', 'Linux', 'DESKTOP', 'http://gajim.org', 'sha-1', 'abc123', NULL, 'http://gajim.org', 1700000003000)
        """)
        db.close()

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 25, true, AppDatabase.MIGRATION_24_25)
        val cursor = migratedDb.query("SELECT clientName, softwareName, source, version, os FROM client_capabilities WHERE jid = 'peer@example.com/pc'")
        assertTrue(cursor.moveToFirst())
        assertEquals("Gajim", cursor.getString(0))
        assertEquals("", cursor.getString(1))
        assertEquals("PRESENCE", cursor.getString(2))
        assertEquals("", cursor.getString(3))
        assertEquals("", cursor.getString(4))
        cursor.close()
        migratedDb.close()
    }

    @Test
    fun migrate14To24_manualSqliteSetup_passesRoomSchemaValidationAndPreservesData() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dbName = "manual_migration_14_to_24.db"
        context.deleteDatabase(dbName)

        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(14) {
                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `accounts` (`jid` TEXT NOT NULL, `username` TEXT NOT NULL, `domain` TEXT NOT NULL, `nickname` TEXT NOT NULL, `host` TEXT NOT NULL, `port` INTEGER NOT NULL, `useTls` INTEGER NOT NULL, `statusMessage` TEXT NOT NULL, `password` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `lastActiveTime` INTEGER NOT NULL, PRIMARY KEY(`jid`))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `rooms` (`jid` TEXT NOT NULL, `name` TEXT NOT NULL, `topic` TEXT NOT NULL, `myNickname` TEXT NOT NULL, `occupantCount` INTEGER NOT NULL, `unreadCount` INTEGER NOT NULL, `lastMessageText` TEXT NOT NULL, `lastMessageTime` INTEGER NOT NULL, `isJoined` INTEGER NOT NULL, `isBookmarked` INTEGER NOT NULL, `myRole` TEXT NOT NULL, `myAffiliation` TEXT NOT NULL, `colorHex` TEXT NOT NULL, `password` TEXT, `isAutoJoin` INTEGER NOT NULL, `bubbleTheme` TEXT NOT NULL, `wallpaperStyle` TEXT NOT NULL, `isGroupChat` INTEGER NOT NULL, PRIMARY KEY(`jid`))")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_rooms_isJoined` ON `rooms` (`isJoined`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_rooms_lastMessageTime` ON `rooms` (`lastMessageTime`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `messages` (`id` TEXT NOT NULL, `roomJid` TEXT NOT NULL, `senderJid` TEXT NOT NULL, `senderNickname` TEXT NOT NULL, `body` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `isMine` INTEGER NOT NULL, `messageType` TEXT NOT NULL, `status` TEXT NOT NULL, `recipientNickname` TEXT, `serverMsgId` TEXT, `fileUrl` TEXT, `fileMimeType` TEXT, `fileName` TEXT, `fileSize` INTEGER, `replyToMessageId` TEXT, `replyToSender` TEXT, `replyToText` TEXT, `voiceDurationSeconds` INTEGER, `translatedBody` TEXT, `translationLanguage` TEXT, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_roomJid` ON `messages` (`roomJid`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_roomJid_timestamp` ON `messages` (`roomJid`, `timestamp`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_timestamp` ON `messages` (`timestamp`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `room_configs` (`roomJid` TEXT NOT NULL, `roomName` TEXT NOT NULL, `nickname` TEXT NOT NULL, `password` TEXT, `isAutoJoin` INTEGER NOT NULL, `notificationsEnabled` INTEGER NOT NULL, `notificationMode` INTEGER NOT NULL, `subject` TEXT NOT NULL, `isBookmarked` INTEGER NOT NULL, `colorHex` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `lastJoinedAt` INTEGER NOT NULL, `bubbleTheme` TEXT NOT NULL, `wallpaperStyle` TEXT NOT NULL, `isGroupChat` INTEGER NOT NULL, PRIMARY KEY(`roomJid`))")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_room_configs_isAutoJoin` ON `room_configs` (`isAutoJoin`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_room_configs_isBookmarked` ON `room_configs` (`isBookmarked`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `contacts` (`jid` TEXT NOT NULL, `name` TEXT NOT NULL, `nickname` TEXT, `presence` TEXT NOT NULL, `statusMessage` TEXT NOT NULL, `groups` TEXT NOT NULL, `subscriptionType` TEXT NOT NULL, `isPendingApproval` INTEGER NOT NULL, `avatar` BLOB, `clientCapsNode` TEXT NOT NULL, `clientCapsVer` TEXT NOT NULL, `clientCapsName` TEXT NOT NULL, `pepActivity` TEXT, `pepMood` TEXT, `pepTune` TEXT, `pepStatus` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`jid`))")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_contacts_subscriptionType` ON `contacts` (`subscriptionType`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_contacts_isPendingApproval` ON `contacts` (`isPendingApproval`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `avatars` (`jid` TEXT NOT NULL, `avatarBytes` BLOB NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`jid`))")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `stories` (`id` TEXT NOT NULL, `senderJid` TEXT NOT NULL, `senderName` TEXT NOT NULL, `text` TEXT NOT NULL, `mediaUrl` TEXT, `mediaType` TEXT NOT NULL, `backgroundColorHex` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `isMine` INTEGER NOT NULL, `isViewed` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_stories_senderJid` ON `stories` (`senderJid`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_stories_timestamp` ON `stories` (`timestamp`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `client_capabilities` (`jid` TEXT NOT NULL, `clientName` TEXT NOT NULL, `version` TEXT NOT NULL, `os` TEXT NOT NULL, `platform` TEXT NOT NULL, `nodeUri` TEXT NOT NULL, `hash` TEXT NOT NULL, `ver` TEXT NOT NULL, `iconResId` INTEGER, `rawNode` TEXT NOT NULL, `updatedTimestamp` INTEGER NOT NULL, PRIMARY KEY(`jid`))")

                    db.execSQL("INSERT INTO accounts VALUES ('u@ex.com', 'u', 'ex.com', 'U', 'ex.com', 5222, 1, 'Online', 'pw', 1, 1000)")
                    db.execSQL("INSERT INTO messages (id, roomJid, senderJid, senderNickname, body, timestamp, isMine, messageType, status) VALUES ('m1', 'r@c.ex.com', 'u@ex.com', 'U', 'Pesan lama v14', 1000, 1, 'CHAT', 'SENT')")
                    db.execSQL("INSERT INTO avatars VALUES ('b@ex.com', X'AABBCC', 1000)")
                    db.execSQL("INSERT INTO stories VALUES ('s1', 'b@ex.com', 'B', 'Story v14', NULL, 'TEXT', '#000000', 1000, 0, 0)")
                    db.execSQL("INSERT INTO client_capabilities VALUES ('b@ex.com/r', 'InChat', '1.0', 'Android', 'ANDROID', 'https://inchat.app', 'sha-1', 'v14', NULL, 'https://inchat.app', 1000)")
                }

                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()

        val sqliteHelper = factory.create(config)
        sqliteHelper.writableDatabase.close()
        sqliteHelper.close()

        val roomDb = androidx.room.Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .addMigrations(
                AppDatabase.MIGRATION_14_15,
                AppDatabase.MIGRATION_15_16,
                AppDatabase.MIGRATION_16_17,
                AppDatabase.MIGRATION_17_18,
                AppDatabase.MIGRATION_18_19,
                AppDatabase.MIGRATION_19_20,
                AppDatabase.MIGRATION_20_21,
                AppDatabase.MIGRATION_21_22,
                AppDatabase.MIGRATION_22_23,
                AppDatabase.MIGRATION_23_24,
                AppDatabase.MIGRATION_24_25,
                AppDatabase.MIGRATION_25_26
            )
            .build()

        kotlinx.coroutines.runBlocking {
            val acc = roomDb.accountDao().getActiveAccountSync()
            assertEquals("u@ex.com", acc?.jid)
            val msg = roomDb.messageDao().getMessageByIdSyncForAccount("u@ex.com", "m1")
            assertEquals("Pesan lama v14", msg?.body)
            assertEquals(false, msg?.isEncrypted)
            val avatar = roomDb.avatarDao().getAvatarByJid("b@ex.com")
            assertEquals(3, avatar?.avatarBytes?.size)
            val cap = roomDb.clientCapabilityDao().getCapability("b@ex.com/r")
            assertEquals("InChat", cap?.clientName)
            assertEquals("", cap?.softwareName)
            assertEquals("PRESENCE", cap?.source)
            assertEquals("", cap?.version)
            assertEquals("", cap?.os)
            val viewers = roomDb.storyDao().getViewersForStoryList("s1")
            assertTrue(viewers.isEmpty())
        }
        roomDb.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun migrate25To26_scopesTablesByAccountJidAndSupportsDuplicateRoomAcrossAccounts() {
        val db = helper.createDatabase(TEST_DB, 25)
        db.execSQL("""
            INSERT INTO accounts (jid, username, domain, nickname, host, port, useTls, statusMessage, password, isActive, lastActiveTime)
            VALUES ('Alice@Example.com/mob', 'alice', 'example.com', 'Alice', 'example.com', 5222, 1, 'Online', 'pw', 1, 1700000000000)
        """)
        db.execSQL("""
            INSERT INTO rooms (jid, name, topic, myNickname, occupantCount, unreadCount, lastMessageText, lastMessageTime, isJoined, isBookmarked, myRole, myAffiliation, colorHex, password, isAutoJoin, bubbleTheme, wallpaperStyle, isGroupChat)
            VALUES ('inchat@conference.siacs.eu', 'InChat', 'Public', 'Alice', 5, 1, 'Halo', 1700000100000, 1, 1, 'PARTICIPANT', 'MEMBER', '#0284C7', NULL, 1, 'dregil-theme', 'default', 1)
        """)
        db.execSQL("""
            INSERT INTO messages (id, roomJid, senderJid, senderNickname, body, timestamp, isMine, messageType, status, isEncrypted)
            VALUES ('msg-1', 'inchat@conference.siacs.eu', 'alice@example.com', 'Alice', 'Hai!', 1700000100000, 1, 'GROUPCHAT', 'SENT', 0)
        """)
        db.close()

        val migratedDb = helper.runMigrationsAndValidate(TEST_DB, 26, true, AppDatabase.MIGRATION_25_26)

        val roomCursor = migratedDb.query("SELECT accountJid, jid, unreadCount FROM rooms WHERE jid = 'inchat@conference.siacs.eu'")
        assertTrue(roomCursor.moveToFirst())
        assertEquals("alice@example.com", roomCursor.getString(0))
        assertEquals(1, roomCursor.getInt(2))
        roomCursor.close()

        migratedDb.execSQL("""
            INSERT INTO rooms (jid, name, topic, myNickname, occupantCount, unreadCount, lastMessageText, lastMessageTime, isJoined, isBookmarked, myRole, myAffiliation, colorHex, password, isAutoJoin, bubbleTheme, wallpaperStyle, isGroupChat, accountJid)
            VALUES ('inchat@conference.siacs.eu', 'InChat', 'Public', 'Bob', 5, 0, '', 1700000200000, 1, 1, 'PARTICIPANT', 'MEMBER', '#0284C7', NULL, 1, 'dregil-theme', 'default', 1, 'bob@example.com')
        """)
        val allRooms = migratedDb.query("SELECT COUNT(*) FROM rooms WHERE jid = 'inchat@conference.siacs.eu'")
        assertTrue(allRooms.moveToFirst())
        assertEquals(2, allRooms.getInt(0))
        allRooms.close()

        migratedDb.close()
    }
}
