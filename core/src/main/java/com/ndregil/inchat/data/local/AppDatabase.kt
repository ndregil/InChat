package com.ndregil.inchat.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.ndregil.inchat.data.local.dao.AccountDao
import com.ndregil.inchat.data.local.dao.ChatMessageDao
import com.ndregil.inchat.data.local.dao.ContactDao
import com.ndregil.inchat.data.local.dao.MessageDao
import com.ndregil.inchat.data.local.dao.RoomConfigDao
import com.ndregil.inchat.data.local.dao.RoomDao
import com.ndregil.inchat.data.local.entity.AccountEntity
import com.ndregil.inchat.data.local.entity.ContactEntity
import com.ndregil.inchat.data.local.entity.MessageEntity
import com.ndregil.inchat.data.local.entity.RoomConfigEntity
import com.ndregil.inchat.data.local.entity.RoomEntity
import com.ndregil.inchat.data.model.DeliveryStatus
import com.ndregil.inchat.data.model.MessageType
import com.ndregil.inchat.data.model.OccupantAffiliation
import com.ndregil.inchat.data.model.OccupantRole
import com.ndregil.inchat.data.model.UserPresence

class Converters {
    @TypeConverter
    fun fromMessageType(value: MessageType): String = value.name

    @TypeConverter
    fun toMessageType(value: String): MessageType = try {
        MessageType.valueOf(value)
    } catch (e: Exception) {
        MessageType.GROUPCHAT
    }

    @TypeConverter
    fun fromDeliveryStatus(value: DeliveryStatus): String = value.name

    @TypeConverter
    fun toDeliveryStatus(value: String): DeliveryStatus = try {
        DeliveryStatus.valueOf(value)
    } catch (e: Exception) {
        DeliveryStatus.SENT
    }

    @TypeConverter
    fun fromOccupantRole(value: OccupantRole): String = value.name

    @TypeConverter
    fun toOccupantRole(value: String): OccupantRole = try {
        OccupantRole.valueOf(value)
    } catch (e: Exception) {
        OccupantRole.MEMBER
    }

    @TypeConverter
    fun fromOccupantAffiliation(value: OccupantAffiliation): String = value.name

    @TypeConverter
    fun toOccupantAffiliation(value: String): OccupantAffiliation = try {
        OccupantAffiliation.valueOf(value)
    } catch (e: Exception) {
        OccupantAffiliation.MEMBER
    }

    @TypeConverter
    fun fromUserPresence(value: UserPresence): String = value.name

    @TypeConverter
    fun toUserPresence(value: String): UserPresence = try {
        UserPresence.valueOf(value)
    } catch (e: Exception) {
        UserPresence.OFFLINE
    }
}

@Database(
    entities = [
        AccountEntity::class,
        RoomEntity::class,
        MessageEntity::class,
        RoomConfigEntity::class,
        ContactEntity::class,
        com.ndregil.inchat.data.local.entity.AvatarEntity::class,
        com.ndregil.inchat.data.local.entity.StoryEntity::class,
        com.ndregil.inchat.data.local.entity.StoryViewerEntity::class,
        com.ndregil.inchat.data.local.entity.ClientCapabilityEntity::class
    ],
    version = 27,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun roomDao(): RoomDao
    abstract fun messageDao(): MessageDao
    fun chatMessageDao(): ChatMessageDao = messageDao()
    abstract fun roomConfigDao(): RoomConfigDao
    abstract fun contactDao(): ContactDao
    abstract fun avatarDao(): com.ndregil.inchat.data.local.dao.AvatarDao
    abstract fun storyDao(): com.ndregil.inchat.data.local.dao.StoryDao
    abstract fun clientCapabilityDao(): com.ndregil.inchat.data.local.dao.ClientCapabilityDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_14_15 = object : androidx.room.migration.Migration(14, 15) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE messages ADD COLUMN isEncrypted INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_15_16 = object : androidx.room.migration.Migration(15, 16) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS story_viewers (
                        id TEXT NOT NULL PRIMARY KEY,
                        storyId TEXT NOT NULL,
                        viewerJid TEXT NOT NULL,
                        viewerName TEXT NOT NULL,
                        viewedAt INTEGER NOT NULL
                    )
                """)
                database.execSQL("CREATE INDEX IF NOT EXISTS index_story_viewers_storyId ON story_viewers(storyId)")
                database.execSQL("CREATE INDEX IF NOT EXISTS index_story_viewers_viewerJid ON story_viewers(viewerJid)")
                database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_story_viewers_storyId_viewerJid ON story_viewers(storyId, viewerJid)")
            }
        }

        val MIGRATION_16_17 = object : androidx.room.migration.Migration(16, 17) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `accounts_new` (
                        `jid` TEXT NOT NULL,
                        `username` TEXT NOT NULL,
                        `domain` TEXT NOT NULL,
                        `nickname` TEXT NOT NULL,
                        `host` TEXT NOT NULL,
                        `port` INTEGER NOT NULL,
                        `useTls` INTEGER NOT NULL,
                        `statusMessage` TEXT NOT NULL,
                        `password` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `lastActiveTime` INTEGER NOT NULL,
                        PRIMARY KEY(`jid`)
                    )
                """)
                database.execSQL("""
                    INSERT INTO `accounts_new` (jid, username, domain, nickname, host, port, useTls, statusMessage, password, isActive, lastActiveTime)
                    SELECT jid, username, domain, nickname, host, port, useTls, statusMessage, password, isActive, lastActiveTime
                    FROM `accounts`
                """)
                database.execSQL("DROP TABLE `accounts`")
                database.execSQL("ALTER TABLE `accounts_new` RENAME TO `accounts`")
            }
        }

        val MIGRATION_17_18 = object : androidx.room.migration.Migration(17, 18) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_serverMsgId` ON `messages` (`serverMsgId`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_roomJid_serverMsgId` ON `messages` (`roomJid`, `serverMsgId`)")
            }
        }

        val MIGRATION_18_19 = object : androidx.room.migration.Migration(18, 19) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `feed_posts` (
                        `authorJid` TEXT NOT NULL,
                        `id` TEXT NOT NULL,
                        `authorName` TEXT NOT NULL,
                        `text` TEXT NOT NULL,
                        `cw` TEXT,
                        `visibility` TEXT NOT NULL,
                        `mediaUrls` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `replyTo` TEXT,
                        `boostOf` TEXT,
                        `tags` TEXT,
                        `fetchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`authorJid`, `id`)
                    )
                """)
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_feed_posts_authorJid` ON `feed_posts` (`authorJid`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_feed_posts_createdAt` ON `feed_posts` (`createdAt`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_feed_posts_fetchedAt` ON `feed_posts` (`fetchedAt`)")

                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `follows` (
                        `jid` TEXT NOT NULL,
                        `nickname` TEXT,
                        `followedAt` INTEGER NOT NULL,
                        `subscribed` INTEGER NOT NULL,
                        PRIMARY KEY(`jid`)
                    )
                """)

                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `muted_blocked` (
                        `jid` TEXT NOT NULL,
                        `isMuted` INTEGER NOT NULL,
                        `isBlocked` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`jid`)
                    )
                """)
            }
        }

        val MIGRATION_19_20 = object : androidx.room.migration.Migration(19, 20) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE `feed_posts` ADD COLUMN `pendingDelete` INTEGER NOT NULL DEFAULT 0")
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `follow_tombstones` (
                        `jid` TEXT NOT NULL,
                        `unfollowedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`jid`)
                    )
                """)
            }
        }

        val MIGRATION_20_21 = object : androidx.room.migration.Migration(20, 21) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `explore_posts` (
                        `id` TEXT NOT NULL,
                        `authorJid` TEXT NOT NULL,
                        `authorName` TEXT NOT NULL,
                        `text` TEXT NOT NULL,
                        `cw` TEXT,
                        `mediaUrls` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `reportCount` INTEGER NOT NULL,
                        `fetchedAt` INTEGER NOT NULL,
                        `reportedByMe` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """)
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_explore_posts_createdAt` ON `explore_posts` (`createdAt`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_explore_posts_authorJid` ON `explore_posts` (`authorJid`)")
            }
        }

        val MIGRATION_21_22 = object : androidx.room.migration.Migration(21, 22) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE `feed_posts` ADD COLUMN `isPublishedToExplore` INTEGER NOT NULL DEFAULT 0")

                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `explore_reported` (
                        `postId` TEXT NOT NULL,
                        `reportedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`postId`)
                    )
                """)
                database.execSQL("""
                    INSERT OR IGNORE INTO `explore_reported` (`postId`, `reportedAt`)
                    SELECT `id`, `fetchedAt` FROM `explore_posts` WHERE `reportedByMe` = 1
                """)

                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `explore_posts_new` (
                        `id` TEXT NOT NULL,
                        `authorJid` TEXT NOT NULL,
                        `ownerUid` TEXT NOT NULL,
                        `authorName` TEXT NOT NULL,
                        `text` TEXT NOT NULL,
                        `cw` TEXT,
                        `mediaUrls` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `reportCount` INTEGER NOT NULL,
                        `fetchedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """)
                database.execSQL("""
                    INSERT INTO `explore_posts_new` (`id`, `authorJid`, `ownerUid`, `authorName`, `text`, `cw`, `mediaUrls`, `createdAt`, `reportCount`, `fetchedAt`)
                    SELECT `id`, `authorJid`, '', `authorName`, `text`, `cw`, `mediaUrls`, `createdAt`, `reportCount`, `fetchedAt`
                    FROM `explore_posts`
                """)
                database.execSQL("DROP TABLE `explore_posts`")
                database.execSQL("ALTER TABLE `explore_posts_new` RENAME TO `explore_posts`")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_explore_posts_createdAt` ON `explore_posts` (`createdAt`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_explore_posts_authorJid` ON `explore_posts` (`authorJid`)")

                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `muted_blocked_new` (
                        `jid` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `isMuted` INTEGER NOT NULL,
                        `isBlocked` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`kind`, `jid`)
                    )
                """)
                database.execSQL("""
                    INSERT OR IGNORE INTO `muted_blocked_new` (`jid`, `kind`, `isMuted`, `isBlocked`, `updatedAt`)
                    SELECT `jid`, 'jid', `isMuted`, `isBlocked`, `updatedAt`
                    FROM `muted_blocked`
                """)
                database.execSQL("DROP TABLE `muted_blocked`")
                database.execSQL("ALTER TABLE `muted_blocked_new` RENAME TO `muted_blocked`")
            }
        }

        val MIGRATION_22_23 = object : androidx.room.migration.Migration(22, 23) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `explore_verifications` (
                        `postId` TEXT NOT NULL,
                        `authorJid` TEXT NOT NULL,
                        `isVerified` INTEGER NOT NULL,
                        `checkedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`postId`)
                    )
                """)
            }
        }

        val MIGRATION_23_24 = object : androidx.room.migration.Migration(23, 24) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("DROP TABLE IF EXISTS `feed_posts`")
                database.execSQL("DROP TABLE IF EXISTS `follows`")
                database.execSQL("DROP TABLE IF EXISTS `follow_tombstones`")
                database.execSQL("DROP TABLE IF EXISTS `muted_blocked`")
                database.execSQL("DROP TABLE IF EXISTS `explore_posts`")
                database.execSQL("DROP TABLE IF EXISTS `explore_reported`")
                database.execSQL("DROP TABLE IF EXISTS `explore_verifications`")
            }
        }

        val MIGRATION_24_25 = object : androidx.room.migration.Migration(24, 25) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE client_capabilities ADD COLUMN softwareName TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE client_capabilities ADD COLUMN source TEXT NOT NULL DEFAULT 'PRESENCE'")
                database.execSQL("UPDATE client_capabilities SET version = '', os = ''")
            }
        }

        val MIGRATION_25_26 = object : androidx.room.migration.Migration(25, 26) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                // Normalize stored account JIDs to bare lowercase JIDs so multi-account keys match consistently
                database.execSQL("""
                    UPDATE `accounts`
                    SET `jid` = CASE
                        WHEN instr(TRIM(`jid`), '/') > 0 THEN substr(LOWER(TRIM(`jid`)), 1, instr(TRIM(`jid`), '/') - 1)
                        ELSE LOWER(TRIM(`jid`))
                    END
                """)

                val legacyAccountSubquery = """
                    COALESCE(
                        (SELECT `jid` FROM `accounts` WHERE `isActive` = 1 ORDER BY `lastActiveTime` DESC LIMIT 1),
                        (SELECT `jid` FROM `accounts` ORDER BY `lastActiveTime` DESC LIMIT 1),
                        ''
                    )
                """.trimIndent()

                // 1. Rebuild rooms with composite PK (accountJid, jid)
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `rooms_new` (
                        `jid` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `topic` TEXT NOT NULL,
                        `myNickname` TEXT NOT NULL,
                        `occupantCount` INTEGER NOT NULL,
                        `unreadCount` INTEGER NOT NULL,
                        `lastMessageText` TEXT NOT NULL,
                        `lastMessageTime` INTEGER NOT NULL,
                        `isJoined` INTEGER NOT NULL,
                        `isBookmarked` INTEGER NOT NULL,
                        `myRole` TEXT NOT NULL,
                        `myAffiliation` TEXT NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `password` TEXT,
                        `isAutoJoin` INTEGER NOT NULL,
                        `bubbleTheme` TEXT NOT NULL,
                        `wallpaperStyle` TEXT NOT NULL,
                        `isGroupChat` INTEGER NOT NULL,
                        `accountJid` TEXT NOT NULL,
                        PRIMARY KEY(`accountJid`, `jid`)
                    )
                """)
                database.execSQL("""
                    INSERT OR REPLACE INTO `rooms_new` (
                        `jid`, `name`, `topic`, `myNickname`, `occupantCount`, `unreadCount`,
                        `lastMessageText`, `lastMessageTime`, `isJoined`, `isBookmarked`,
                        `myRole`, `myAffiliation`, `colorHex`, `password`, `isAutoJoin`,
                        `bubbleTheme`, `wallpaperStyle`, `isGroupChat`, `accountJid`
                    )
                    SELECT
                        `jid`, `name`, `topic`, `myNickname`, `occupantCount`, `unreadCount`,
                        `lastMessageText`, `lastMessageTime`, `isJoined`, `isBookmarked`,
                        `myRole`, `myAffiliation`, `colorHex`, `password`, `isAutoJoin`,
                        `bubbleTheme`, `wallpaperStyle`, `isGroupChat`, $legacyAccountSubquery
                    FROM `rooms`
                """)
                database.execSQL("DROP TABLE `rooms`")
                database.execSQL("ALTER TABLE `rooms_new` RENAME TO `rooms`")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_rooms_accountJid` ON `rooms` (`accountJid`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_rooms_isJoined` ON `rooms` (`isJoined`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_rooms_lastMessageTime` ON `rooms` (`lastMessageTime`)")

                // 2. Rebuild messages with composite PK (accountJid, id)
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `messages_new` (
                        `id` TEXT NOT NULL,
                        `roomJid` TEXT NOT NULL,
                        `senderJid` TEXT NOT NULL,
                        `senderNickname` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `isMine` INTEGER NOT NULL,
                        `messageType` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `recipientNickname` TEXT,
                        `serverMsgId` TEXT,
                        `fileUrl` TEXT,
                        `fileMimeType` TEXT,
                        `fileName` TEXT,
                        `fileSize` INTEGER,
                        `replyToMessageId` TEXT,
                        `replyToSender` TEXT,
                        `replyToText` TEXT,
                        `voiceDurationSeconds` INTEGER,
                        `translatedBody` TEXT,
                        `translationLanguage` TEXT,
                        `isEncrypted` INTEGER NOT NULL,
                        `accountJid` TEXT NOT NULL,
                        PRIMARY KEY(`accountJid`, `id`)
                    )
                """)
                database.execSQL("""
                    INSERT OR REPLACE INTO `messages_new` (
                        `id`, `roomJid`, `senderJid`, `senderNickname`, `body`, `timestamp`,
                        `isMine`, `messageType`, `status`, `recipientNickname`, `serverMsgId`,
                        `fileUrl`, `fileMimeType`, `fileName`, `fileSize`, `replyToMessageId`,
                        `replyToSender`, `replyToText`, `voiceDurationSeconds`, `translatedBody`,
                        `translationLanguage`, `isEncrypted`, `accountJid`
                    )
                    SELECT
                        `id`, `roomJid`, `senderJid`, `senderNickname`, `body`, `timestamp`,
                        `isMine`, `messageType`, `status`, `recipientNickname`, `serverMsgId`,
                        `fileUrl`, `fileMimeType`, `fileName`, `fileSize`, `replyToMessageId`,
                        `replyToSender`, `replyToText`, `voiceDurationSeconds`, `translatedBody`,
                        `translationLanguage`, `isEncrypted`, $legacyAccountSubquery
                    FROM `messages`
                """)
                database.execSQL("DROP TABLE `messages`")
                database.execSQL("ALTER TABLE `messages_new` RENAME TO `messages`")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_accountJid` ON `messages` (`accountJid`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_accountJid_roomJid` ON `messages` (`accountJid`, `roomJid`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_roomJid` ON `messages` (`roomJid`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_roomJid_timestamp` ON `messages` (`roomJid`, `timestamp`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_timestamp` ON `messages` (`timestamp`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_serverMsgId` ON `messages` (`serverMsgId`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_roomJid_serverMsgId` ON `messages` (`roomJid`, `serverMsgId`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_id` ON `messages` (`id`)")

                // 3. Rebuild room_configs with composite PK (accountJid, roomJid)
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `room_configs_new` (
                        `roomJid` TEXT NOT NULL,
                        `roomName` TEXT NOT NULL,
                        `nickname` TEXT NOT NULL,
                        `password` TEXT,
                        `isAutoJoin` INTEGER NOT NULL,
                        `notificationsEnabled` INTEGER NOT NULL,
                        `notificationMode` INTEGER NOT NULL,
                        `subject` TEXT NOT NULL,
                        `isBookmarked` INTEGER NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `lastJoinedAt` INTEGER NOT NULL,
                        `bubbleTheme` TEXT NOT NULL,
                        `wallpaperStyle` TEXT NOT NULL,
                        `isGroupChat` INTEGER NOT NULL,
                        `accountJid` TEXT NOT NULL,
                        PRIMARY KEY(`accountJid`, `roomJid`)
                    )
                """)
                database.execSQL("""
                    INSERT OR REPLACE INTO `room_configs_new` (
                        `roomJid`, `roomName`, `nickname`, `password`, `isAutoJoin`,
                        `notificationsEnabled`, `notificationMode`, `subject`, `isBookmarked`,
                        `colorHex`, `createdAt`, `lastJoinedAt`, `bubbleTheme`, `wallpaperStyle`,
                        `isGroupChat`, `accountJid`
                    )
                    SELECT
                        `roomJid`, `roomName`, `nickname`, `password`, `isAutoJoin`,
                        `notificationsEnabled`, `notificationMode`, `subject`, `isBookmarked`,
                        `colorHex`, `createdAt`, `lastJoinedAt`, `bubbleTheme`, `wallpaperStyle`,
                        `isGroupChat`, $legacyAccountSubquery
                    FROM `room_configs`
                """)
                database.execSQL("DROP TABLE `room_configs`")
                database.execSQL("ALTER TABLE `room_configs_new` RENAME TO `room_configs`")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_room_configs_accountJid` ON `room_configs` (`accountJid`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_room_configs_isAutoJoin` ON `room_configs` (`isAutoJoin`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_room_configs_isBookmarked` ON `room_configs` (`isBookmarked`)")

                // 4. Rebuild contacts with composite PK (accountJid, jid)
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `contacts_new` (
                        `jid` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `nickname` TEXT,
                        `presence` TEXT NOT NULL,
                        `statusMessage` TEXT NOT NULL,
                        `groups` TEXT NOT NULL,
                        `subscriptionType` TEXT NOT NULL,
                        `isPendingApproval` INTEGER NOT NULL,
                        `avatar` BLOB,
                        `clientCapsNode` TEXT NOT NULL,
                        `clientCapsVer` TEXT NOT NULL,
                        `clientCapsName` TEXT NOT NULL,
                        `pepActivity` TEXT,
                        `pepMood` TEXT,
                        `pepTune` TEXT,
                        `pepStatus` TEXT,
                        `updatedAt` INTEGER NOT NULL,
                        `accountJid` TEXT NOT NULL,
                        PRIMARY KEY(`accountJid`, `jid`)
                    )
                """)
                database.execSQL("""
                    INSERT OR REPLACE INTO `contacts_new` (
                        `jid`, `name`, `nickname`, `presence`, `statusMessage`, `groups`,
                        `subscriptionType`, `isPendingApproval`, `avatar`, `clientCapsNode`,
                        `clientCapsVer`, `clientCapsName`, `pepActivity`, `pepMood`, `pepTune`,
                        `pepStatus`, `updatedAt`, `accountJid`
                    )
                    SELECT
                        `jid`, `name`, `nickname`, `presence`, `statusMessage`, `groups`,
                        `subscriptionType`, `isPendingApproval`, `avatar`, `clientCapsNode`,
                        `clientCapsVer`, `clientCapsName`, `pepActivity`, `pepMood`, `pepTune`,
                        `pepStatus`, `updatedAt`, $legacyAccountSubquery
                    FROM `contacts`
                """)
                database.execSQL("DROP TABLE `contacts`")
                database.execSQL("ALTER TABLE `contacts_new` RENAME TO `contacts`")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_contacts_accountJid` ON `contacts` (`accountJid`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_contacts_subscriptionType` ON `contacts` (`subscriptionType`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_contacts_isPendingApproval` ON `contacts` (`isPendingApproval`)")

                // 5. Rebuild stories with composite PK (accountJid, id)
                database.execSQL("""
                    CREATE TABLE IF NOT EXISTS `stories_new` (
                        `id` TEXT NOT NULL,
                        `senderJid` TEXT NOT NULL,
                        `senderName` TEXT NOT NULL,
                        `text` TEXT NOT NULL,
                        `mediaUrl` TEXT,
                        `mediaType` TEXT NOT NULL,
                        `backgroundColorHex` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL,
                        `isMine` INTEGER NOT NULL,
                        `isViewed` INTEGER NOT NULL,
                        `accountJid` TEXT NOT NULL,
                        PRIMARY KEY(`accountJid`, `id`)
                    )
                """)
                database.execSQL("""
                    INSERT OR REPLACE INTO `stories_new` (
                        `id`, `senderJid`, `senderName`, `text`, `mediaUrl`, `mediaType`,
                        `backgroundColorHex`, `timestamp`, `isMine`, `isViewed`, `accountJid`
                    )
                    SELECT
                        `id`, `senderJid`, `senderName`, `text`, `mediaUrl`, `mediaType`,
                        `backgroundColorHex`, `timestamp`, `isMine`, `isViewed`, $legacyAccountSubquery
                    FROM `stories`
                """)
                database.execSQL("DROP TABLE `stories`")
                database.execSQL("ALTER TABLE `stories_new` RENAME TO `stories`")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_stories_accountJid` ON `stories` (`accountJid`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_stories_senderJid` ON `stories` (`senderJid`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_stories_timestamp` ON `stories` (`timestamp`)")
                database.execSQL("CREATE INDEX IF NOT EXISTS `index_stories_id` ON `stories` (`id`)")
            }
        }

        val MIGRATION_26_27 = object : androidx.room.migration.Migration(26, 27) {
            override fun migrate(database: androidx.sqlite.db.SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE `messages` ADD COLUMN `isEdited` INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE `messages` ADD COLUMN `editedAt` INTEGER")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "xmpp_multiroom_database"
                )
                    .addMigrations(
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17,
                        MIGRATION_17_18,
                        MIGRATION_18_19,
                        MIGRATION_19_20,
                        MIGRATION_20_21,
                        MIGRATION_21_22,
                        MIGRATION_22_23,
                        MIGRATION_23_24,
                        MIGRATION_24_25,
                        MIGRATION_25_26,
                        MIGRATION_26_27
                    )
                    .fallbackToDestructiveMigrationFrom(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13)
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

