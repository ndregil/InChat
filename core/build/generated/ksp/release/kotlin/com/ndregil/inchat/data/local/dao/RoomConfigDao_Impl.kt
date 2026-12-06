package com.ndregil.inchat.`data`.local.dao

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.ndregil.inchat.`data`.local.entity.RoomConfigEntity
import javax.`annotation`.processing.Generated
import kotlin.Boolean
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.Suppress
import kotlin.Unit
import kotlin.collections.List
import kotlin.collections.MutableList
import kotlin.collections.mutableListOf
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class RoomConfigDao_Impl(
  __db: RoomDatabase,
) : RoomConfigDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfRoomConfigEntity: EntityInsertAdapter<RoomConfigEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfRoomConfigEntity = object : EntityInsertAdapter<RoomConfigEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `room_configs` (`roomJid`,`roomName`,`nickname`,`password`,`isAutoJoin`,`notificationsEnabled`,`notificationMode`,`subject`,`isBookmarked`,`colorHex`,`createdAt`,`lastJoinedAt`,`bubbleTheme`,`wallpaperStyle`,`isGroupChat`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: RoomConfigEntity) {
        statement.bindText(1, entity.roomJid)
        statement.bindText(2, entity.roomName)
        statement.bindText(3, entity.nickname)
        val _tmpPassword: String? = entity.password
        if (_tmpPassword == null) {
          statement.bindNull(4)
        } else {
          statement.bindText(4, _tmpPassword)
        }
        val _tmp: Int = if (entity.isAutoJoin) 1 else 0
        statement.bindLong(5, _tmp.toLong())
        val _tmp_1: Int = if (entity.notificationsEnabled) 1 else 0
        statement.bindLong(6, _tmp_1.toLong())
        statement.bindLong(7, entity.notificationMode.toLong())
        statement.bindText(8, entity.subject)
        val _tmp_2: Int = if (entity.isBookmarked) 1 else 0
        statement.bindLong(9, _tmp_2.toLong())
        statement.bindText(10, entity.colorHex)
        statement.bindLong(11, entity.createdAt)
        statement.bindLong(12, entity.lastJoinedAt)
        statement.bindText(13, entity.bubbleTheme)
        statement.bindText(14, entity.wallpaperStyle)
        val _tmp_3: Int = if (entity.isGroupChat) 1 else 0
        statement.bindLong(15, _tmp_3.toLong())
      }
    }
  }

  public override suspend fun insertOrUpdateConfig(config: RoomConfigEntity): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfRoomConfigEntity.insert(_connection, config)
  }

  public override suspend fun insertOrUpdateConfigs(configs: List<RoomConfigEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfRoomConfigEntity.insert(_connection, configs)
  }

  public override fun getAllRoomConfigs(): Flow<List<RoomConfigEntity>> {
    val _sql: String = "SELECT * FROM room_configs ORDER BY roomName ASC"
    return createFlow(__db, false, arrayOf("room_configs")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfRoomName: Int = getColumnIndexOrThrow(_stmt, "roomName")
        val _columnIndexOfNickname: Int = getColumnIndexOrThrow(_stmt, "nickname")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsAutoJoin: Int = getColumnIndexOrThrow(_stmt, "isAutoJoin")
        val _columnIndexOfNotificationsEnabled: Int = getColumnIndexOrThrow(_stmt,
            "notificationsEnabled")
        val _columnIndexOfNotificationMode: Int = getColumnIndexOrThrow(_stmt, "notificationMode")
        val _columnIndexOfSubject: Int = getColumnIndexOrThrow(_stmt, "subject")
        val _columnIndexOfIsBookmarked: Int = getColumnIndexOrThrow(_stmt, "isBookmarked")
        val _columnIndexOfColorHex: Int = getColumnIndexOrThrow(_stmt, "colorHex")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfLastJoinedAt: Int = getColumnIndexOrThrow(_stmt, "lastJoinedAt")
        val _columnIndexOfBubbleTheme: Int = getColumnIndexOrThrow(_stmt, "bubbleTheme")
        val _columnIndexOfWallpaperStyle: Int = getColumnIndexOrThrow(_stmt, "wallpaperStyle")
        val _columnIndexOfIsGroupChat: Int = getColumnIndexOrThrow(_stmt, "isGroupChat")
        val _result: MutableList<RoomConfigEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: RoomConfigEntity
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpRoomName: String
          _tmpRoomName = _stmt.getText(_columnIndexOfRoomName)
          val _tmpNickname: String
          _tmpNickname = _stmt.getText(_columnIndexOfNickname)
          val _tmpPassword: String?
          if (_stmt.isNull(_columnIndexOfPassword)) {
            _tmpPassword = null
          } else {
            _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          }
          val _tmpIsAutoJoin: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsAutoJoin).toInt()
          _tmpIsAutoJoin = _tmp != 0
          val _tmpNotificationsEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfNotificationsEnabled).toInt()
          _tmpNotificationsEnabled = _tmp_1 != 0
          val _tmpNotificationMode: Int
          _tmpNotificationMode = _stmt.getLong(_columnIndexOfNotificationMode).toInt()
          val _tmpSubject: String
          _tmpSubject = _stmt.getText(_columnIndexOfSubject)
          val _tmpIsBookmarked: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfIsBookmarked).toInt()
          _tmpIsBookmarked = _tmp_2 != 0
          val _tmpColorHex: String
          _tmpColorHex = _stmt.getText(_columnIndexOfColorHex)
          val _tmpCreatedAt: Long
          _tmpCreatedAt = _stmt.getLong(_columnIndexOfCreatedAt)
          val _tmpLastJoinedAt: Long
          _tmpLastJoinedAt = _stmt.getLong(_columnIndexOfLastJoinedAt)
          val _tmpBubbleTheme: String
          _tmpBubbleTheme = _stmt.getText(_columnIndexOfBubbleTheme)
          val _tmpWallpaperStyle: String
          _tmpWallpaperStyle = _stmt.getText(_columnIndexOfWallpaperStyle)
          val _tmpIsGroupChat: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsGroupChat).toInt()
          _tmpIsGroupChat = _tmp_3 != 0
          _item =
              RoomConfigEntity(_tmpRoomJid,_tmpRoomName,_tmpNickname,_tmpPassword,_tmpIsAutoJoin,_tmpNotificationsEnabled,_tmpNotificationMode,_tmpSubject,_tmpIsBookmarked,_tmpColorHex,_tmpCreatedAt,_tmpLastJoinedAt,_tmpBubbleTheme,_tmpWallpaperStyle,_tmpIsGroupChat)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAllRoomConfigsList(): List<RoomConfigEntity> {
    val _sql: String = "SELECT * FROM room_configs ORDER BY roomName ASC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfRoomName: Int = getColumnIndexOrThrow(_stmt, "roomName")
        val _columnIndexOfNickname: Int = getColumnIndexOrThrow(_stmt, "nickname")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsAutoJoin: Int = getColumnIndexOrThrow(_stmt, "isAutoJoin")
        val _columnIndexOfNotificationsEnabled: Int = getColumnIndexOrThrow(_stmt,
            "notificationsEnabled")
        val _columnIndexOfNotificationMode: Int = getColumnIndexOrThrow(_stmt, "notificationMode")
        val _columnIndexOfSubject: Int = getColumnIndexOrThrow(_stmt, "subject")
        val _columnIndexOfIsBookmarked: Int = getColumnIndexOrThrow(_stmt, "isBookmarked")
        val _columnIndexOfColorHex: Int = getColumnIndexOrThrow(_stmt, "colorHex")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfLastJoinedAt: Int = getColumnIndexOrThrow(_stmt, "lastJoinedAt")
        val _columnIndexOfBubbleTheme: Int = getColumnIndexOrThrow(_stmt, "bubbleTheme")
        val _columnIndexOfWallpaperStyle: Int = getColumnIndexOrThrow(_stmt, "wallpaperStyle")
        val _columnIndexOfIsGroupChat: Int = getColumnIndexOrThrow(_stmt, "isGroupChat")
        val _result: MutableList<RoomConfigEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: RoomConfigEntity
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpRoomName: String
          _tmpRoomName = _stmt.getText(_columnIndexOfRoomName)
          val _tmpNickname: String
          _tmpNickname = _stmt.getText(_columnIndexOfNickname)
          val _tmpPassword: String?
          if (_stmt.isNull(_columnIndexOfPassword)) {
            _tmpPassword = null
          } else {
            _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          }
          val _tmpIsAutoJoin: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsAutoJoin).toInt()
          _tmpIsAutoJoin = _tmp != 0
          val _tmpNotificationsEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfNotificationsEnabled).toInt()
          _tmpNotificationsEnabled = _tmp_1 != 0
          val _tmpNotificationMode: Int
          _tmpNotificationMode = _stmt.getLong(_columnIndexOfNotificationMode).toInt()
          val _tmpSubject: String
          _tmpSubject = _stmt.getText(_columnIndexOfSubject)
          val _tmpIsBookmarked: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfIsBookmarked).toInt()
          _tmpIsBookmarked = _tmp_2 != 0
          val _tmpColorHex: String
          _tmpColorHex = _stmt.getText(_columnIndexOfColorHex)
          val _tmpCreatedAt: Long
          _tmpCreatedAt = _stmt.getLong(_columnIndexOfCreatedAt)
          val _tmpLastJoinedAt: Long
          _tmpLastJoinedAt = _stmt.getLong(_columnIndexOfLastJoinedAt)
          val _tmpBubbleTheme: String
          _tmpBubbleTheme = _stmt.getText(_columnIndexOfBubbleTheme)
          val _tmpWallpaperStyle: String
          _tmpWallpaperStyle = _stmt.getText(_columnIndexOfWallpaperStyle)
          val _tmpIsGroupChat: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsGroupChat).toInt()
          _tmpIsGroupChat = _tmp_3 != 0
          _item =
              RoomConfigEntity(_tmpRoomJid,_tmpRoomName,_tmpNickname,_tmpPassword,_tmpIsAutoJoin,_tmpNotificationsEnabled,_tmpNotificationMode,_tmpSubject,_tmpIsBookmarked,_tmpColorHex,_tmpCreatedAt,_tmpLastJoinedAt,_tmpBubbleTheme,_tmpWallpaperStyle,_tmpIsGroupChat)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getAutoJoinRoomConfigs(): Flow<List<RoomConfigEntity>> {
    val _sql: String = "SELECT * FROM room_configs WHERE isAutoJoin = 1"
    return createFlow(__db, false, arrayOf("room_configs")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfRoomName: Int = getColumnIndexOrThrow(_stmt, "roomName")
        val _columnIndexOfNickname: Int = getColumnIndexOrThrow(_stmt, "nickname")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsAutoJoin: Int = getColumnIndexOrThrow(_stmt, "isAutoJoin")
        val _columnIndexOfNotificationsEnabled: Int = getColumnIndexOrThrow(_stmt,
            "notificationsEnabled")
        val _columnIndexOfNotificationMode: Int = getColumnIndexOrThrow(_stmt, "notificationMode")
        val _columnIndexOfSubject: Int = getColumnIndexOrThrow(_stmt, "subject")
        val _columnIndexOfIsBookmarked: Int = getColumnIndexOrThrow(_stmt, "isBookmarked")
        val _columnIndexOfColorHex: Int = getColumnIndexOrThrow(_stmt, "colorHex")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfLastJoinedAt: Int = getColumnIndexOrThrow(_stmt, "lastJoinedAt")
        val _columnIndexOfBubbleTheme: Int = getColumnIndexOrThrow(_stmt, "bubbleTheme")
        val _columnIndexOfWallpaperStyle: Int = getColumnIndexOrThrow(_stmt, "wallpaperStyle")
        val _columnIndexOfIsGroupChat: Int = getColumnIndexOrThrow(_stmt, "isGroupChat")
        val _result: MutableList<RoomConfigEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: RoomConfigEntity
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpRoomName: String
          _tmpRoomName = _stmt.getText(_columnIndexOfRoomName)
          val _tmpNickname: String
          _tmpNickname = _stmt.getText(_columnIndexOfNickname)
          val _tmpPassword: String?
          if (_stmt.isNull(_columnIndexOfPassword)) {
            _tmpPassword = null
          } else {
            _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          }
          val _tmpIsAutoJoin: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsAutoJoin).toInt()
          _tmpIsAutoJoin = _tmp != 0
          val _tmpNotificationsEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfNotificationsEnabled).toInt()
          _tmpNotificationsEnabled = _tmp_1 != 0
          val _tmpNotificationMode: Int
          _tmpNotificationMode = _stmt.getLong(_columnIndexOfNotificationMode).toInt()
          val _tmpSubject: String
          _tmpSubject = _stmt.getText(_columnIndexOfSubject)
          val _tmpIsBookmarked: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfIsBookmarked).toInt()
          _tmpIsBookmarked = _tmp_2 != 0
          val _tmpColorHex: String
          _tmpColorHex = _stmt.getText(_columnIndexOfColorHex)
          val _tmpCreatedAt: Long
          _tmpCreatedAt = _stmt.getLong(_columnIndexOfCreatedAt)
          val _tmpLastJoinedAt: Long
          _tmpLastJoinedAt = _stmt.getLong(_columnIndexOfLastJoinedAt)
          val _tmpBubbleTheme: String
          _tmpBubbleTheme = _stmt.getText(_columnIndexOfBubbleTheme)
          val _tmpWallpaperStyle: String
          _tmpWallpaperStyle = _stmt.getText(_columnIndexOfWallpaperStyle)
          val _tmpIsGroupChat: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsGroupChat).toInt()
          _tmpIsGroupChat = _tmp_3 != 0
          _item =
              RoomConfigEntity(_tmpRoomJid,_tmpRoomName,_tmpNickname,_tmpPassword,_tmpIsAutoJoin,_tmpNotificationsEnabled,_tmpNotificationMode,_tmpSubject,_tmpIsBookmarked,_tmpColorHex,_tmpCreatedAt,_tmpLastJoinedAt,_tmpBubbleTheme,_tmpWallpaperStyle,_tmpIsGroupChat)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAutoJoinRoomConfigsList(): List<RoomConfigEntity> {
    val _sql: String = "SELECT * FROM room_configs WHERE isAutoJoin = 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfRoomName: Int = getColumnIndexOrThrow(_stmt, "roomName")
        val _columnIndexOfNickname: Int = getColumnIndexOrThrow(_stmt, "nickname")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsAutoJoin: Int = getColumnIndexOrThrow(_stmt, "isAutoJoin")
        val _columnIndexOfNotificationsEnabled: Int = getColumnIndexOrThrow(_stmt,
            "notificationsEnabled")
        val _columnIndexOfNotificationMode: Int = getColumnIndexOrThrow(_stmt, "notificationMode")
        val _columnIndexOfSubject: Int = getColumnIndexOrThrow(_stmt, "subject")
        val _columnIndexOfIsBookmarked: Int = getColumnIndexOrThrow(_stmt, "isBookmarked")
        val _columnIndexOfColorHex: Int = getColumnIndexOrThrow(_stmt, "colorHex")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfLastJoinedAt: Int = getColumnIndexOrThrow(_stmt, "lastJoinedAt")
        val _columnIndexOfBubbleTheme: Int = getColumnIndexOrThrow(_stmt, "bubbleTheme")
        val _columnIndexOfWallpaperStyle: Int = getColumnIndexOrThrow(_stmt, "wallpaperStyle")
        val _columnIndexOfIsGroupChat: Int = getColumnIndexOrThrow(_stmt, "isGroupChat")
        val _result: MutableList<RoomConfigEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: RoomConfigEntity
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpRoomName: String
          _tmpRoomName = _stmt.getText(_columnIndexOfRoomName)
          val _tmpNickname: String
          _tmpNickname = _stmt.getText(_columnIndexOfNickname)
          val _tmpPassword: String?
          if (_stmt.isNull(_columnIndexOfPassword)) {
            _tmpPassword = null
          } else {
            _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          }
          val _tmpIsAutoJoin: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsAutoJoin).toInt()
          _tmpIsAutoJoin = _tmp != 0
          val _tmpNotificationsEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfNotificationsEnabled).toInt()
          _tmpNotificationsEnabled = _tmp_1 != 0
          val _tmpNotificationMode: Int
          _tmpNotificationMode = _stmt.getLong(_columnIndexOfNotificationMode).toInt()
          val _tmpSubject: String
          _tmpSubject = _stmt.getText(_columnIndexOfSubject)
          val _tmpIsBookmarked: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfIsBookmarked).toInt()
          _tmpIsBookmarked = _tmp_2 != 0
          val _tmpColorHex: String
          _tmpColorHex = _stmt.getText(_columnIndexOfColorHex)
          val _tmpCreatedAt: Long
          _tmpCreatedAt = _stmt.getLong(_columnIndexOfCreatedAt)
          val _tmpLastJoinedAt: Long
          _tmpLastJoinedAt = _stmt.getLong(_columnIndexOfLastJoinedAt)
          val _tmpBubbleTheme: String
          _tmpBubbleTheme = _stmt.getText(_columnIndexOfBubbleTheme)
          val _tmpWallpaperStyle: String
          _tmpWallpaperStyle = _stmt.getText(_columnIndexOfWallpaperStyle)
          val _tmpIsGroupChat: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsGroupChat).toInt()
          _tmpIsGroupChat = _tmp_3 != 0
          _item =
              RoomConfigEntity(_tmpRoomJid,_tmpRoomName,_tmpNickname,_tmpPassword,_tmpIsAutoJoin,_tmpNotificationsEnabled,_tmpNotificationMode,_tmpSubject,_tmpIsBookmarked,_tmpColorHex,_tmpCreatedAt,_tmpLastJoinedAt,_tmpBubbleTheme,_tmpWallpaperStyle,_tmpIsGroupChat)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getRoomConfig(roomJid: String): Flow<RoomConfigEntity?> {
    val _sql: String = "SELECT * FROM room_configs WHERE LOWER(roomJid) = LOWER(?) LIMIT 1"
    return createFlow(__db, false, arrayOf("room_configs")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfRoomName: Int = getColumnIndexOrThrow(_stmt, "roomName")
        val _columnIndexOfNickname: Int = getColumnIndexOrThrow(_stmt, "nickname")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsAutoJoin: Int = getColumnIndexOrThrow(_stmt, "isAutoJoin")
        val _columnIndexOfNotificationsEnabled: Int = getColumnIndexOrThrow(_stmt,
            "notificationsEnabled")
        val _columnIndexOfNotificationMode: Int = getColumnIndexOrThrow(_stmt, "notificationMode")
        val _columnIndexOfSubject: Int = getColumnIndexOrThrow(_stmt, "subject")
        val _columnIndexOfIsBookmarked: Int = getColumnIndexOrThrow(_stmt, "isBookmarked")
        val _columnIndexOfColorHex: Int = getColumnIndexOrThrow(_stmt, "colorHex")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfLastJoinedAt: Int = getColumnIndexOrThrow(_stmt, "lastJoinedAt")
        val _columnIndexOfBubbleTheme: Int = getColumnIndexOrThrow(_stmt, "bubbleTheme")
        val _columnIndexOfWallpaperStyle: Int = getColumnIndexOrThrow(_stmt, "wallpaperStyle")
        val _columnIndexOfIsGroupChat: Int = getColumnIndexOrThrow(_stmt, "isGroupChat")
        val _result: RoomConfigEntity?
        if (_stmt.step()) {
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpRoomName: String
          _tmpRoomName = _stmt.getText(_columnIndexOfRoomName)
          val _tmpNickname: String
          _tmpNickname = _stmt.getText(_columnIndexOfNickname)
          val _tmpPassword: String?
          if (_stmt.isNull(_columnIndexOfPassword)) {
            _tmpPassword = null
          } else {
            _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          }
          val _tmpIsAutoJoin: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsAutoJoin).toInt()
          _tmpIsAutoJoin = _tmp != 0
          val _tmpNotificationsEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfNotificationsEnabled).toInt()
          _tmpNotificationsEnabled = _tmp_1 != 0
          val _tmpNotificationMode: Int
          _tmpNotificationMode = _stmt.getLong(_columnIndexOfNotificationMode).toInt()
          val _tmpSubject: String
          _tmpSubject = _stmt.getText(_columnIndexOfSubject)
          val _tmpIsBookmarked: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfIsBookmarked).toInt()
          _tmpIsBookmarked = _tmp_2 != 0
          val _tmpColorHex: String
          _tmpColorHex = _stmt.getText(_columnIndexOfColorHex)
          val _tmpCreatedAt: Long
          _tmpCreatedAt = _stmt.getLong(_columnIndexOfCreatedAt)
          val _tmpLastJoinedAt: Long
          _tmpLastJoinedAt = _stmt.getLong(_columnIndexOfLastJoinedAt)
          val _tmpBubbleTheme: String
          _tmpBubbleTheme = _stmt.getText(_columnIndexOfBubbleTheme)
          val _tmpWallpaperStyle: String
          _tmpWallpaperStyle = _stmt.getText(_columnIndexOfWallpaperStyle)
          val _tmpIsGroupChat: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsGroupChat).toInt()
          _tmpIsGroupChat = _tmp_3 != 0
          _result =
              RoomConfigEntity(_tmpRoomJid,_tmpRoomName,_tmpNickname,_tmpPassword,_tmpIsAutoJoin,_tmpNotificationsEnabled,_tmpNotificationMode,_tmpSubject,_tmpIsBookmarked,_tmpColorHex,_tmpCreatedAt,_tmpLastJoinedAt,_tmpBubbleTheme,_tmpWallpaperStyle,_tmpIsGroupChat)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getRoomConfigSync(roomJid: String): RoomConfigEntity? {
    val _sql: String = "SELECT * FROM room_configs WHERE LOWER(roomJid) = LOWER(?) LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfRoomName: Int = getColumnIndexOrThrow(_stmt, "roomName")
        val _columnIndexOfNickname: Int = getColumnIndexOrThrow(_stmt, "nickname")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsAutoJoin: Int = getColumnIndexOrThrow(_stmt, "isAutoJoin")
        val _columnIndexOfNotificationsEnabled: Int = getColumnIndexOrThrow(_stmt,
            "notificationsEnabled")
        val _columnIndexOfNotificationMode: Int = getColumnIndexOrThrow(_stmt, "notificationMode")
        val _columnIndexOfSubject: Int = getColumnIndexOrThrow(_stmt, "subject")
        val _columnIndexOfIsBookmarked: Int = getColumnIndexOrThrow(_stmt, "isBookmarked")
        val _columnIndexOfColorHex: Int = getColumnIndexOrThrow(_stmt, "colorHex")
        val _columnIndexOfCreatedAt: Int = getColumnIndexOrThrow(_stmt, "createdAt")
        val _columnIndexOfLastJoinedAt: Int = getColumnIndexOrThrow(_stmt, "lastJoinedAt")
        val _columnIndexOfBubbleTheme: Int = getColumnIndexOrThrow(_stmt, "bubbleTheme")
        val _columnIndexOfWallpaperStyle: Int = getColumnIndexOrThrow(_stmt, "wallpaperStyle")
        val _columnIndexOfIsGroupChat: Int = getColumnIndexOrThrow(_stmt, "isGroupChat")
        val _result: RoomConfigEntity?
        if (_stmt.step()) {
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpRoomName: String
          _tmpRoomName = _stmt.getText(_columnIndexOfRoomName)
          val _tmpNickname: String
          _tmpNickname = _stmt.getText(_columnIndexOfNickname)
          val _tmpPassword: String?
          if (_stmt.isNull(_columnIndexOfPassword)) {
            _tmpPassword = null
          } else {
            _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          }
          val _tmpIsAutoJoin: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsAutoJoin).toInt()
          _tmpIsAutoJoin = _tmp != 0
          val _tmpNotificationsEnabled: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfNotificationsEnabled).toInt()
          _tmpNotificationsEnabled = _tmp_1 != 0
          val _tmpNotificationMode: Int
          _tmpNotificationMode = _stmt.getLong(_columnIndexOfNotificationMode).toInt()
          val _tmpSubject: String
          _tmpSubject = _stmt.getText(_columnIndexOfSubject)
          val _tmpIsBookmarked: Boolean
          val _tmp_2: Int
          _tmp_2 = _stmt.getLong(_columnIndexOfIsBookmarked).toInt()
          _tmpIsBookmarked = _tmp_2 != 0
          val _tmpColorHex: String
          _tmpColorHex = _stmt.getText(_columnIndexOfColorHex)
          val _tmpCreatedAt: Long
          _tmpCreatedAt = _stmt.getLong(_columnIndexOfCreatedAt)
          val _tmpLastJoinedAt: Long
          _tmpLastJoinedAt = _stmt.getLong(_columnIndexOfLastJoinedAt)
          val _tmpBubbleTheme: String
          _tmpBubbleTheme = _stmt.getText(_columnIndexOfBubbleTheme)
          val _tmpWallpaperStyle: String
          _tmpWallpaperStyle = _stmt.getText(_columnIndexOfWallpaperStyle)
          val _tmpIsGroupChat: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsGroupChat).toInt()
          _tmpIsGroupChat = _tmp_3 != 0
          _result =
              RoomConfigEntity(_tmpRoomJid,_tmpRoomName,_tmpNickname,_tmpPassword,_tmpIsAutoJoin,_tmpNotificationsEnabled,_tmpNotificationMode,_tmpSubject,_tmpIsBookmarked,_tmpColorHex,_tmpCreatedAt,_tmpLastJoinedAt,_tmpBubbleTheme,_tmpWallpaperStyle,_tmpIsGroupChat)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateGroupChatStatus(roomJid: String, isGroupChat: Boolean) {
    val _sql: String = "UPDATE room_configs SET isGroupChat = ? WHERE LOWER(roomJid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: Int = if (isGroupChat) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateAutoJoin(roomJid: String, isAutoJoin: Boolean) {
    val _sql: String = "UPDATE room_configs SET isAutoJoin = ? WHERE LOWER(roomJid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: Int = if (isAutoJoin) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateNickname(roomJid: String, nickname: String) {
    val _sql: String = "UPDATE room_configs SET nickname = ? WHERE LOWER(roomJid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, nickname)
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updatePassword(roomJid: String, password: String?) {
    val _sql: String = "UPDATE room_configs SET password = ? WHERE LOWER(roomJid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        if (password == null) {
          _stmt.bindNull(_argIndex)
        } else {
          _stmt.bindText(_argIndex, password)
        }
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateSubject(roomJid: String, subject: String) {
    val _sql: String = "UPDATE room_configs SET subject = ? WHERE LOWER(roomJid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, subject)
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateNotifications(roomJid: String, enabled: Boolean) {
    val _sql: String =
        "UPDATE room_configs SET notificationsEnabled = ? WHERE LOWER(roomJid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: Int = if (enabled) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateBookmark(roomJid: String, isBookmarked: Boolean) {
    val _sql: String = "UPDATE room_configs SET isBookmarked = ? WHERE LOWER(roomJid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: Int = if (isBookmarked) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateLastJoinedAt(roomJid: String, time: Long) {
    val _sql: String = "UPDATE room_configs SET lastJoinedAt = ? WHERE LOWER(roomJid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, time)
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateThemeAndWallpaper(
    roomJid: String,
    bubbleTheme: String,
    wallpaperStyle: String,
  ) {
    val _sql: String =
        "UPDATE room_configs SET bubbleTheme = ?, wallpaperStyle = ? WHERE LOWER(roomJid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, bubbleTheme)
        _argIndex = 2
        _stmt.bindText(_argIndex, wallpaperStyle)
        _argIndex = 3
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateColor(roomJid: String, colorHex: String) {
    val _sql: String = "UPDATE room_configs SET colorHex = ? WHERE LOWER(roomJid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, colorHex)
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteConfig(roomJid: String) {
    val _sql: String = "DELETE FROM room_configs WHERE LOWER(roomJid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearAllConfigs() {
    val _sql: String = "DELETE FROM room_configs"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
