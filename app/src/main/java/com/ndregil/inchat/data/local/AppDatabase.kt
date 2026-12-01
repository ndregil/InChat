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
    version = 25,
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
                        MIGRATION_24_25
                    )
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

