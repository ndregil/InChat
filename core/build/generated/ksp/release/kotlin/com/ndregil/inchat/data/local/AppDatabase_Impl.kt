package com.ndregil.inchat.`data`.local

import androidx.room.InvalidationTracker
import androidx.room.RoomOpenDelegate
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.room.util.TableInfo
import androidx.room.util.TableInfo.Companion.read
import androidx.room.util.dropFtsSyncTriggers
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.ndregil.inchat.`data`.local.dao.AccountDao
import com.ndregil.inchat.`data`.local.dao.AccountDao_Impl
import com.ndregil.inchat.`data`.local.dao.AvatarDao
import com.ndregil.inchat.`data`.local.dao.AvatarDao_Impl
import com.ndregil.inchat.`data`.local.dao.ClientCapabilityDao
import com.ndregil.inchat.`data`.local.dao.ClientCapabilityDao_Impl
import com.ndregil.inchat.`data`.local.dao.ContactDao
import com.ndregil.inchat.`data`.local.dao.ContactDao_Impl
import com.ndregil.inchat.`data`.local.dao.MessageDao
import com.ndregil.inchat.`data`.local.dao.MessageDao_Impl
import com.ndregil.inchat.`data`.local.dao.RoomConfigDao
import com.ndregil.inchat.`data`.local.dao.RoomConfigDao_Impl
import com.ndregil.inchat.`data`.local.dao.RoomDao
import com.ndregil.inchat.`data`.local.dao.RoomDao_Impl
import com.ndregil.inchat.`data`.local.dao.StoryDao
import com.ndregil.inchat.`data`.local.dao.StoryDao_Impl
import javax.`annotation`.processing.Generated
import kotlin.Lazy
import kotlin.String
import kotlin.Suppress
import kotlin.collections.List
import kotlin.collections.Map
import kotlin.collections.MutableList
import kotlin.collections.MutableMap
import kotlin.collections.MutableSet
import kotlin.collections.Set
import kotlin.collections.mutableListOf
import kotlin.collections.mutableMapOf
import kotlin.collections.mutableSetOf
import kotlin.reflect.KClass

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class AppDatabase_Impl : AppDatabase() {
  private val _accountDao: Lazy<AccountDao> = lazy {
    AccountDao_Impl(this)
  }

  private val _roomDao: Lazy<RoomDao> = lazy {
    RoomDao_Impl(this)
  }

  private val _messageDao: Lazy<MessageDao> = lazy {
    MessageDao_Impl(this)
  }

  private val _roomConfigDao: Lazy<RoomConfigDao> = lazy {
    RoomConfigDao_Impl(this)
  }

  private val _contactDao: Lazy<ContactDao> = lazy {
    ContactDao_Impl(this)
  }

  private val _avatarDao: Lazy<AvatarDao> = lazy {
    AvatarDao_Impl(this)
  }

  private val _storyDao: Lazy<StoryDao> = lazy {
    StoryDao_Impl(this)
  }

  private val _clientCapabilityDao: Lazy<ClientCapabilityDao> = lazy {
    ClientCapabilityDao_Impl(this)
  }

  protected override fun createOpenDelegate(): RoomOpenDelegate {
    val _openDelegate: RoomOpenDelegate = object : RoomOpenDelegate(25,
        "df3ac4083fccacc6ccb02f6bacb2749e", "1418f927c3e3d5ef23bc5887f2f8b92d") {
      public override fun createAllTables(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS `accounts` (`jid` TEXT NOT NULL, `username` TEXT NOT NULL, `domain` TEXT NOT NULL, `nickname` TEXT NOT NULL, `host` TEXT NOT NULL, `port` INTEGER NOT NULL, `useTls` INTEGER NOT NULL, `statusMessage` TEXT NOT NULL, `password` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `lastActiveTime` INTEGER NOT NULL, PRIMARY KEY(`jid`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `rooms` (`jid` TEXT NOT NULL, `name` TEXT NOT NULL, `topic` TEXT NOT NULL, `myNickname` TEXT NOT NULL, `occupantCount` INTEGER NOT NULL, `unreadCount` INTEGER NOT NULL, `lastMessageText` TEXT NOT NULL, `lastMessageTime` INTEGER NOT NULL, `isJoined` INTEGER NOT NULL, `isBookmarked` INTEGER NOT NULL, `myRole` TEXT NOT NULL, `myAffiliation` TEXT NOT NULL, `colorHex` TEXT NOT NULL, `password` TEXT, `isAutoJoin` INTEGER NOT NULL, `bubbleTheme` TEXT NOT NULL, `wallpaperStyle` TEXT NOT NULL, `isGroupChat` INTEGER NOT NULL, PRIMARY KEY(`jid`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_rooms_isJoined` ON `rooms` (`isJoined`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_rooms_lastMessageTime` ON `rooms` (`lastMessageTime`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `messages` (`id` TEXT NOT NULL, `roomJid` TEXT NOT NULL, `senderJid` TEXT NOT NULL, `senderNickname` TEXT NOT NULL, `body` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `isMine` INTEGER NOT NULL, `messageType` TEXT NOT NULL, `status` TEXT NOT NULL, `recipientNickname` TEXT, `serverMsgId` TEXT, `fileUrl` TEXT, `fileMimeType` TEXT, `fileName` TEXT, `fileSize` INTEGER, `replyToMessageId` TEXT, `replyToSender` TEXT, `replyToText` TEXT, `voiceDurationSeconds` INTEGER, `translatedBody` TEXT, `translationLanguage` TEXT, `isEncrypted` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_roomJid` ON `messages` (`roomJid`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_roomJid_timestamp` ON `messages` (`roomJid`, `timestamp`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_timestamp` ON `messages` (`timestamp`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_serverMsgId` ON `messages` (`serverMsgId`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_messages_roomJid_serverMsgId` ON `messages` (`roomJid`, `serverMsgId`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `room_configs` (`roomJid` TEXT NOT NULL, `roomName` TEXT NOT NULL, `nickname` TEXT NOT NULL, `password` TEXT, `isAutoJoin` INTEGER NOT NULL, `notificationsEnabled` INTEGER NOT NULL, `notificationMode` INTEGER NOT NULL, `subject` TEXT NOT NULL, `isBookmarked` INTEGER NOT NULL, `colorHex` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `lastJoinedAt` INTEGER NOT NULL, `bubbleTheme` TEXT NOT NULL, `wallpaperStyle` TEXT NOT NULL, `isGroupChat` INTEGER NOT NULL, PRIMARY KEY(`roomJid`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_room_configs_isAutoJoin` ON `room_configs` (`isAutoJoin`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_room_configs_isBookmarked` ON `room_configs` (`isBookmarked`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `contacts` (`jid` TEXT NOT NULL, `name` TEXT NOT NULL, `nickname` TEXT, `presence` TEXT NOT NULL, `statusMessage` TEXT NOT NULL, `groups` TEXT NOT NULL, `subscriptionType` TEXT NOT NULL, `isPendingApproval` INTEGER NOT NULL, `avatar` BLOB, `clientCapsNode` TEXT NOT NULL, `clientCapsVer` TEXT NOT NULL, `clientCapsName` TEXT NOT NULL, `pepActivity` TEXT, `pepMood` TEXT, `pepTune` TEXT, `pepStatus` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`jid`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_contacts_subscriptionType` ON `contacts` (`subscriptionType`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_contacts_isPendingApproval` ON `contacts` (`isPendingApproval`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `avatars` (`jid` TEXT NOT NULL, `avatarBytes` BLOB NOT NULL, `timestamp` INTEGER NOT NULL, PRIMARY KEY(`jid`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `stories` (`id` TEXT NOT NULL, `senderJid` TEXT NOT NULL, `senderName` TEXT NOT NULL, `text` TEXT NOT NULL, `mediaUrl` TEXT, `mediaType` TEXT NOT NULL, `backgroundColorHex` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `isMine` INTEGER NOT NULL, `isViewed` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_stories_senderJid` ON `stories` (`senderJid`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_stories_timestamp` ON `stories` (`timestamp`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `story_viewers` (`id` TEXT NOT NULL, `storyId` TEXT NOT NULL, `viewerJid` TEXT NOT NULL, `viewerName` TEXT NOT NULL, `viewedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_story_viewers_storyId` ON `story_viewers` (`storyId`)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_story_viewers_viewerJid` ON `story_viewers` (`viewerJid`)")
        connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_story_viewers_storyId_viewerJid` ON `story_viewers` (`storyId`, `viewerJid`)")
        connection.execSQL("CREATE TABLE IF NOT EXISTS `client_capabilities` (`jid` TEXT NOT NULL, `clientName` TEXT NOT NULL, `softwareName` TEXT NOT NULL DEFAULT '', `source` TEXT NOT NULL DEFAULT 'PRESENCE', `version` TEXT NOT NULL, `os` TEXT NOT NULL, `platform` TEXT NOT NULL, `nodeUri` TEXT NOT NULL, `hash` TEXT NOT NULL, `ver` TEXT NOT NULL, `iconResId` INTEGER, `rawNode` TEXT NOT NULL, `updatedTimestamp` INTEGER NOT NULL, PRIMARY KEY(`jid`))")
        connection.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
        connection.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'df3ac4083fccacc6ccb02f6bacb2749e')")
      }

      public override fun dropAllTables(connection: SQLiteConnection) {
        connection.execSQL("DROP TABLE IF EXISTS `accounts`")
        connection.execSQL("DROP TABLE IF EXISTS `rooms`")
        connection.execSQL("DROP TABLE IF EXISTS `messages`")
        connection.execSQL("DROP TABLE IF EXISTS `room_configs`")
        connection.execSQL("DROP TABLE IF EXISTS `contacts`")
        connection.execSQL("DROP TABLE IF EXISTS `avatars`")
        connection.execSQL("DROP TABLE IF EXISTS `stories`")
        connection.execSQL("DROP TABLE IF EXISTS `story_viewers`")
        connection.execSQL("DROP TABLE IF EXISTS `client_capabilities`")
      }

      public override fun onCreate(connection: SQLiteConnection) {
      }

      public override fun onOpen(connection: SQLiteConnection) {
        internalInitInvalidationTracker(connection)
      }

      public override fun onPreMigrate(connection: SQLiteConnection) {
        dropFtsSyncTriggers(connection)
      }

      public override fun onPostMigrate(connection: SQLiteConnection) {
      }

      public override fun onValidateSchema(connection: SQLiteConnection):
          RoomOpenDelegate.ValidationResult {
        val _columnsAccounts: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsAccounts.put("jid", TableInfo.Column("jid", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsAccounts.put("username", TableInfo.Column("username", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsAccounts.put("domain", TableInfo.Column("domain", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsAccounts.put("nickname", TableInfo.Column("nickname", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsAccounts.put("host", TableInfo.Column("host", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsAccounts.put("port", TableInfo.Column("port", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsAccounts.put("useTls", TableInfo.Column("useTls", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsAccounts.put("statusMessage", TableInfo.Column("statusMessage", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsAccounts.put("password", TableInfo.Column("password", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsAccounts.put("isActive", TableInfo.Column("isActive", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsAccounts.put("lastActiveTime", TableInfo.Column("lastActiveTime", "INTEGER", true,
            0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysAccounts: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesAccounts: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoAccounts: TableInfo = TableInfo("accounts", _columnsAccounts, _foreignKeysAccounts,
            _indicesAccounts)
        val _existingAccounts: TableInfo = read(connection, "accounts")
        if (!_infoAccounts.equals(_existingAccounts)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |accounts(com.ndregil.inchat.data.local.entity.AccountEntity).
              | Expected:
              |""".trimMargin() + _infoAccounts + """
              |
              | Found:
              |""".trimMargin() + _existingAccounts)
        }
        val _columnsRooms: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsRooms.put("jid", TableInfo.Column("jid", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("name", TableInfo.Column("name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("topic", TableInfo.Column("topic", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("myNickname", TableInfo.Column("myNickname", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("occupantCount", TableInfo.Column("occupantCount", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("unreadCount", TableInfo.Column("unreadCount", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("lastMessageText", TableInfo.Column("lastMessageText", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("lastMessageTime", TableInfo.Column("lastMessageTime", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("isJoined", TableInfo.Column("isJoined", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("isBookmarked", TableInfo.Column("isBookmarked", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("myRole", TableInfo.Column("myRole", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("myAffiliation", TableInfo.Column("myAffiliation", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("colorHex", TableInfo.Column("colorHex", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("password", TableInfo.Column("password", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("isAutoJoin", TableInfo.Column("isAutoJoin", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("bubbleTheme", TableInfo.Column("bubbleTheme", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("wallpaperStyle", TableInfo.Column("wallpaperStyle", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsRooms.put("isGroupChat", TableInfo.Column("isGroupChat", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysRooms: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesRooms: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesRooms.add(TableInfo.Index("index_rooms_isJoined", false, listOf("isJoined"),
            listOf("ASC")))
        _indicesRooms.add(TableInfo.Index("index_rooms_lastMessageTime", false,
            listOf("lastMessageTime"), listOf("ASC")))
        val _infoRooms: TableInfo = TableInfo("rooms", _columnsRooms, _foreignKeysRooms,
            _indicesRooms)
        val _existingRooms: TableInfo = read(connection, "rooms")
        if (!_infoRooms.equals(_existingRooms)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |rooms(com.ndregil.inchat.data.local.entity.RoomEntity).
              | Expected:
              |""".trimMargin() + _infoRooms + """
              |
              | Found:
              |""".trimMargin() + _existingRooms)
        }
        val _columnsMessages: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsMessages.put("id", TableInfo.Column("id", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("roomJid", TableInfo.Column("roomJid", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("senderJid", TableInfo.Column("senderJid", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("senderNickname", TableInfo.Column("senderNickname", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("body", TableInfo.Column("body", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("timestamp", TableInfo.Column("timestamp", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("isMine", TableInfo.Column("isMine", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("messageType", TableInfo.Column("messageType", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("status", TableInfo.Column("status", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("recipientNickname", TableInfo.Column("recipientNickname", "TEXT",
            false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("serverMsgId", TableInfo.Column("serverMsgId", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("fileUrl", TableInfo.Column("fileUrl", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("fileMimeType", TableInfo.Column("fileMimeType", "TEXT", false, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("fileName", TableInfo.Column("fileName", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("fileSize", TableInfo.Column("fileSize", "INTEGER", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("replyToMessageId", TableInfo.Column("replyToMessageId", "TEXT", false,
            0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("replyToSender", TableInfo.Column("replyToSender", "TEXT", false, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("replyToText", TableInfo.Column("replyToText", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("voiceDurationSeconds", TableInfo.Column("voiceDurationSeconds",
            "INTEGER", false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("translatedBody", TableInfo.Column("translatedBody", "TEXT", false, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("translationLanguage", TableInfo.Column("translationLanguage", "TEXT",
            false, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsMessages.put("isEncrypted", TableInfo.Column("isEncrypted", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysMessages: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesMessages: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesMessages.add(TableInfo.Index("index_messages_roomJid", false, listOf("roomJid"),
            listOf("ASC")))
        _indicesMessages.add(TableInfo.Index("index_messages_roomJid_timestamp", false,
            listOf("roomJid", "timestamp"), listOf("ASC", "ASC")))
        _indicesMessages.add(TableInfo.Index("index_messages_timestamp", false, listOf("timestamp"),
            listOf("ASC")))
        _indicesMessages.add(TableInfo.Index("index_messages_serverMsgId", false,
            listOf("serverMsgId"), listOf("ASC")))
        _indicesMessages.add(TableInfo.Index("index_messages_roomJid_serverMsgId", false,
            listOf("roomJid", "serverMsgId"), listOf("ASC", "ASC")))
        val _infoMessages: TableInfo = TableInfo("messages", _columnsMessages, _foreignKeysMessages,
            _indicesMessages)
        val _existingMessages: TableInfo = read(connection, "messages")
        if (!_infoMessages.equals(_existingMessages)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |messages(com.ndregil.inchat.data.local.entity.MessageEntity).
              | Expected:
              |""".trimMargin() + _infoMessages + """
              |
              | Found:
              |""".trimMargin() + _existingMessages)
        }
        val _columnsRoomConfigs: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsRoomConfigs.put("roomJid", TableInfo.Column("roomJid", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRoomConfigs.put("roomName", TableInfo.Column("roomName", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRoomConfigs.put("nickname", TableInfo.Column("nickname", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRoomConfigs.put("password", TableInfo.Column("password", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRoomConfigs.put("isAutoJoin", TableInfo.Column("isAutoJoin", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsRoomConfigs.put("notificationsEnabled", TableInfo.Column("notificationsEnabled",
            "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsRoomConfigs.put("notificationMode", TableInfo.Column("notificationMode", "INTEGER",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsRoomConfigs.put("subject", TableInfo.Column("subject", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRoomConfigs.put("isBookmarked", TableInfo.Column("isBookmarked", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsRoomConfigs.put("colorHex", TableInfo.Column("colorHex", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRoomConfigs.put("createdAt", TableInfo.Column("createdAt", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsRoomConfigs.put("lastJoinedAt", TableInfo.Column("lastJoinedAt", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsRoomConfigs.put("bubbleTheme", TableInfo.Column("bubbleTheme", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsRoomConfigs.put("wallpaperStyle", TableInfo.Column("wallpaperStyle", "TEXT", true,
            0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsRoomConfigs.put("isGroupChat", TableInfo.Column("isGroupChat", "INTEGER", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysRoomConfigs: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesRoomConfigs: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesRoomConfigs.add(TableInfo.Index("index_room_configs_isAutoJoin", false,
            listOf("isAutoJoin"), listOf("ASC")))
        _indicesRoomConfigs.add(TableInfo.Index("index_room_configs_isBookmarked", false,
            listOf("isBookmarked"), listOf("ASC")))
        val _infoRoomConfigs: TableInfo = TableInfo("room_configs", _columnsRoomConfigs,
            _foreignKeysRoomConfigs, _indicesRoomConfigs)
        val _existingRoomConfigs: TableInfo = read(connection, "room_configs")
        if (!_infoRoomConfigs.equals(_existingRoomConfigs)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |room_configs(com.ndregil.inchat.data.local.entity.RoomConfigEntity).
              | Expected:
              |""".trimMargin() + _infoRoomConfigs + """
              |
              | Found:
              |""".trimMargin() + _existingRoomConfigs)
        }
        val _columnsContacts: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsContacts.put("jid", TableInfo.Column("jid", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("name", TableInfo.Column("name", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("nickname", TableInfo.Column("nickname", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("presence", TableInfo.Column("presence", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("statusMessage", TableInfo.Column("statusMessage", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("groups", TableInfo.Column("groups", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("subscriptionType", TableInfo.Column("subscriptionType", "TEXT", true,
            0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("isPendingApproval", TableInfo.Column("isPendingApproval", "INTEGER",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("avatar", TableInfo.Column("avatar", "BLOB", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("clientCapsNode", TableInfo.Column("clientCapsNode", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("clientCapsVer", TableInfo.Column("clientCapsVer", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("clientCapsName", TableInfo.Column("clientCapsName", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("pepActivity", TableInfo.Column("pepActivity", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("pepMood", TableInfo.Column("pepMood", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("pepTune", TableInfo.Column("pepTune", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("pepStatus", TableInfo.Column("pepStatus", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsContacts.put("updatedAt", TableInfo.Column("updatedAt", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysContacts: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesContacts: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesContacts.add(TableInfo.Index("index_contacts_subscriptionType", false,
            listOf("subscriptionType"), listOf("ASC")))
        _indicesContacts.add(TableInfo.Index("index_contacts_isPendingApproval", false,
            listOf("isPendingApproval"), listOf("ASC")))
        val _infoContacts: TableInfo = TableInfo("contacts", _columnsContacts, _foreignKeysContacts,
            _indicesContacts)
        val _existingContacts: TableInfo = read(connection, "contacts")
        if (!_infoContacts.equals(_existingContacts)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |contacts(com.ndregil.inchat.data.local.entity.ContactEntity).
              | Expected:
              |""".trimMargin() + _infoContacts + """
              |
              | Found:
              |""".trimMargin() + _existingContacts)
        }
        val _columnsAvatars: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsAvatars.put("jid", TableInfo.Column("jid", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsAvatars.put("avatarBytes", TableInfo.Column("avatarBytes", "BLOB", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsAvatars.put("timestamp", TableInfo.Column("timestamp", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysAvatars: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesAvatars: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoAvatars: TableInfo = TableInfo("avatars", _columnsAvatars, _foreignKeysAvatars,
            _indicesAvatars)
        val _existingAvatars: TableInfo = read(connection, "avatars")
        if (!_infoAvatars.equals(_existingAvatars)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |avatars(com.ndregil.inchat.data.local.entity.AvatarEntity).
              | Expected:
              |""".trimMargin() + _infoAvatars + """
              |
              | Found:
              |""".trimMargin() + _existingAvatars)
        }
        val _columnsStories: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsStories.put("id", TableInfo.Column("id", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStories.put("senderJid", TableInfo.Column("senderJid", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStories.put("senderName", TableInfo.Column("senderName", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStories.put("text", TableInfo.Column("text", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStories.put("mediaUrl", TableInfo.Column("mediaUrl", "TEXT", false, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStories.put("mediaType", TableInfo.Column("mediaType", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStories.put("backgroundColorHex", TableInfo.Column("backgroundColorHex", "TEXT",
            true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsStories.put("timestamp", TableInfo.Column("timestamp", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStories.put("isMine", TableInfo.Column("isMine", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStories.put("isViewed", TableInfo.Column("isViewed", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysStories: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesStories: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesStories.add(TableInfo.Index("index_stories_senderJid", false, listOf("senderJid"),
            listOf("ASC")))
        _indicesStories.add(TableInfo.Index("index_stories_timestamp", false, listOf("timestamp"),
            listOf("ASC")))
        val _infoStories: TableInfo = TableInfo("stories", _columnsStories, _foreignKeysStories,
            _indicesStories)
        val _existingStories: TableInfo = read(connection, "stories")
        if (!_infoStories.equals(_existingStories)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |stories(com.ndregil.inchat.data.local.entity.StoryEntity).
              | Expected:
              |""".trimMargin() + _infoStories + """
              |
              | Found:
              |""".trimMargin() + _existingStories)
        }
        val _columnsStoryViewers: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsStoryViewers.put("id", TableInfo.Column("id", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStoryViewers.put("storyId", TableInfo.Column("storyId", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStoryViewers.put("viewerJid", TableInfo.Column("viewerJid", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStoryViewers.put("viewerName", TableInfo.Column("viewerName", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsStoryViewers.put("viewedAt", TableInfo.Column("viewedAt", "INTEGER", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysStoryViewers: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesStoryViewers: MutableSet<TableInfo.Index> = mutableSetOf()
        _indicesStoryViewers.add(TableInfo.Index("index_story_viewers_storyId", false,
            listOf("storyId"), listOf("ASC")))
        _indicesStoryViewers.add(TableInfo.Index("index_story_viewers_viewerJid", false,
            listOf("viewerJid"), listOf("ASC")))
        _indicesStoryViewers.add(TableInfo.Index("index_story_viewers_storyId_viewerJid", true,
            listOf("storyId", "viewerJid"), listOf("ASC", "ASC")))
        val _infoStoryViewers: TableInfo = TableInfo("story_viewers", _columnsStoryViewers,
            _foreignKeysStoryViewers, _indicesStoryViewers)
        val _existingStoryViewers: TableInfo = read(connection, "story_viewers")
        if (!_infoStoryViewers.equals(_existingStoryViewers)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |story_viewers(com.ndregil.inchat.data.local.entity.StoryViewerEntity).
              | Expected:
              |""".trimMargin() + _infoStoryViewers + """
              |
              | Found:
              |""".trimMargin() + _existingStoryViewers)
        }
        val _columnsClientCapabilities: MutableMap<String, TableInfo.Column> = mutableMapOf()
        _columnsClientCapabilities.put("jid", TableInfo.Column("jid", "TEXT", true, 1, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsClientCapabilities.put("clientName", TableInfo.Column("clientName", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsClientCapabilities.put("softwareName", TableInfo.Column("softwareName", "TEXT",
            true, 0, "''", TableInfo.CREATED_FROM_ENTITY))
        _columnsClientCapabilities.put("source", TableInfo.Column("source", "TEXT", true, 0,
            "'PRESENCE'", TableInfo.CREATED_FROM_ENTITY))
        _columnsClientCapabilities.put("version", TableInfo.Column("version", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsClientCapabilities.put("os", TableInfo.Column("os", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsClientCapabilities.put("platform", TableInfo.Column("platform", "TEXT", true, 0,
            null, TableInfo.CREATED_FROM_ENTITY))
        _columnsClientCapabilities.put("nodeUri", TableInfo.Column("nodeUri", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsClientCapabilities.put("hash", TableInfo.Column("hash", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsClientCapabilities.put("ver", TableInfo.Column("ver", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsClientCapabilities.put("iconResId", TableInfo.Column("iconResId", "INTEGER", false,
            0, null, TableInfo.CREATED_FROM_ENTITY))
        _columnsClientCapabilities.put("rawNode", TableInfo.Column("rawNode", "TEXT", true, 0, null,
            TableInfo.CREATED_FROM_ENTITY))
        _columnsClientCapabilities.put("updatedTimestamp", TableInfo.Column("updatedTimestamp",
            "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY))
        val _foreignKeysClientCapabilities: MutableSet<TableInfo.ForeignKey> = mutableSetOf()
        val _indicesClientCapabilities: MutableSet<TableInfo.Index> = mutableSetOf()
        val _infoClientCapabilities: TableInfo = TableInfo("client_capabilities",
            _columnsClientCapabilities, _foreignKeysClientCapabilities, _indicesClientCapabilities)
        val _existingClientCapabilities: TableInfo = read(connection, "client_capabilities")
        if (!_infoClientCapabilities.equals(_existingClientCapabilities)) {
          return RoomOpenDelegate.ValidationResult(false, """
              |client_capabilities(com.ndregil.inchat.data.local.entity.ClientCapabilityEntity).
              | Expected:
              |""".trimMargin() + _infoClientCapabilities + """
              |
              | Found:
              |""".trimMargin() + _existingClientCapabilities)
        }
        return RoomOpenDelegate.ValidationResult(true, null)
      }
    }
    return _openDelegate
  }

  protected override fun createInvalidationTracker(): InvalidationTracker {
    val _shadowTablesMap: MutableMap<String, String> = mutableMapOf()
    val _viewTables: MutableMap<String, Set<String>> = mutableMapOf()
    return InvalidationTracker(this, _shadowTablesMap, _viewTables, "accounts", "rooms", "messages",
        "room_configs", "contacts", "avatars", "stories", "story_viewers", "client_capabilities")
  }

  public override fun clearAllTables() {
    super.performClear(false, "accounts", "rooms", "messages", "room_configs", "contacts",
        "avatars", "stories", "story_viewers", "client_capabilities")
  }

  protected override fun getRequiredTypeConverterClasses(): Map<KClass<*>, List<KClass<*>>> {
    val _typeConvertersMap: MutableMap<KClass<*>, List<KClass<*>>> = mutableMapOf()
    _typeConvertersMap.put(AccountDao::class, AccountDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(RoomDao::class, RoomDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(MessageDao::class, MessageDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(RoomConfigDao::class, RoomConfigDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(ContactDao::class, ContactDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(AvatarDao::class, AvatarDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(StoryDao::class, StoryDao_Impl.getRequiredConverters())
    _typeConvertersMap.put(ClientCapabilityDao::class,
        ClientCapabilityDao_Impl.getRequiredConverters())
    return _typeConvertersMap
  }

  public override fun getRequiredAutoMigrationSpecClasses(): Set<KClass<out AutoMigrationSpec>> {
    val _autoMigrationSpecsSet: MutableSet<KClass<out AutoMigrationSpec>> = mutableSetOf()
    return _autoMigrationSpecsSet
  }

  public override
      fun createAutoMigrations(autoMigrationSpecs: Map<KClass<out AutoMigrationSpec>, AutoMigrationSpec>):
      List<Migration> {
    val _autoMigrations: MutableList<Migration> = mutableListOf()
    return _autoMigrations
  }

  public override fun accountDao(): AccountDao = _accountDao.value

  public override fun roomDao(): RoomDao = _roomDao.value

  public override fun messageDao(): MessageDao = _messageDao.value

  public override fun roomConfigDao(): RoomConfigDao = _roomConfigDao.value

  public override fun contactDao(): ContactDao = _contactDao.value

  public override fun avatarDao(): AvatarDao = _avatarDao.value

  public override fun storyDao(): StoryDao = _storyDao.value

  public override fun clientCapabilityDao(): ClientCapabilityDao = _clientCapabilityDao.value
}
