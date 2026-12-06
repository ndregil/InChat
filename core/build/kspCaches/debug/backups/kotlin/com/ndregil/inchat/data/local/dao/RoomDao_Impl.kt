package com.ndregil.inchat.`data`.local.dao

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.getTotalChangedRows
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.ndregil.inchat.`data`.local.Converters
import com.ndregil.inchat.`data`.local.entity.RoomEntity
import com.ndregil.inchat.`data`.model.OccupantAffiliation
import com.ndregil.inchat.`data`.model.OccupantRole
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
public class RoomDao_Impl(
  __db: RoomDatabase,
) : RoomDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfRoomEntity: EntityInsertAdapter<RoomEntity>

  private val __converters: Converters = Converters()
  init {
    this.__db = __db
    this.__insertAdapterOfRoomEntity = object : EntityInsertAdapter<RoomEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `rooms` (`jid`,`name`,`topic`,`myNickname`,`occupantCount`,`unreadCount`,`lastMessageText`,`lastMessageTime`,`isJoined`,`isBookmarked`,`myRole`,`myAffiliation`,`colorHex`,`password`,`isAutoJoin`,`bubbleTheme`,`wallpaperStyle`,`isGroupChat`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: RoomEntity) {
        statement.bindText(1, entity.jid)
        statement.bindText(2, entity.name)
        statement.bindText(3, entity.topic)
        statement.bindText(4, entity.myNickname)
        statement.bindLong(5, entity.occupantCount.toLong())
        statement.bindLong(6, entity.unreadCount.toLong())
        statement.bindText(7, entity.lastMessageText)
        statement.bindLong(8, entity.lastMessageTime)
        val _tmp: Int = if (entity.isJoined) 1 else 0
        statement.bindLong(9, _tmp.toLong())
        val _tmp_1: Int = if (entity.isBookmarked) 1 else 0
        statement.bindLong(10, _tmp_1.toLong())
        val _tmp_2: String = __converters.fromOccupantRole(entity.myRole)
        statement.bindText(11, _tmp_2)
        val _tmp_3: String = __converters.fromOccupantAffiliation(entity.myAffiliation)
        statement.bindText(12, _tmp_3)
        statement.bindText(13, entity.colorHex)
        val _tmpPassword: String? = entity.password
        if (_tmpPassword == null) {
          statement.bindNull(14)
        } else {
          statement.bindText(14, _tmpPassword)
        }
        val _tmp_4: Int = if (entity.isAutoJoin) 1 else 0
        statement.bindLong(15, _tmp_4.toLong())
        statement.bindText(16, entity.bubbleTheme)
        statement.bindText(17, entity.wallpaperStyle)
        val _tmp_5: Int = if (entity.isGroupChat) 1 else 0
        statement.bindLong(18, _tmp_5.toLong())
      }
    }
  }

  public override suspend fun insertOrUpdateRoom(room: RoomEntity): Unit = performSuspending(__db,
      false, true) { _connection ->
    __insertAdapterOfRoomEntity.insert(_connection, room)
  }

  public override suspend fun insertRooms(rooms: List<RoomEntity>): Unit = performSuspending(__db,
      false, true) { _connection ->
    __insertAdapterOfRoomEntity.insert(_connection, rooms)
  }

  public override fun getAllRooms(): Flow<List<RoomEntity>> {
    val _sql: String = "SELECT * FROM rooms ORDER BY lastMessageTime DESC"
    return createFlow(__db, false, arrayOf("rooms")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfTopic: Int = getColumnIndexOrThrow(_stmt, "topic")
        val _columnIndexOfMyNickname: Int = getColumnIndexOrThrow(_stmt, "myNickname")
        val _columnIndexOfOccupantCount: Int = getColumnIndexOrThrow(_stmt, "occupantCount")
        val _columnIndexOfUnreadCount: Int = getColumnIndexOrThrow(_stmt, "unreadCount")
        val _columnIndexOfLastMessageText: Int = getColumnIndexOrThrow(_stmt, "lastMessageText")
        val _columnIndexOfLastMessageTime: Int = getColumnIndexOrThrow(_stmt, "lastMessageTime")
        val _columnIndexOfIsJoined: Int = getColumnIndexOrThrow(_stmt, "isJoined")
        val _columnIndexOfIsBookmarked: Int = getColumnIndexOrThrow(_stmt, "isBookmarked")
        val _columnIndexOfMyRole: Int = getColumnIndexOrThrow(_stmt, "myRole")
        val _columnIndexOfMyAffiliation: Int = getColumnIndexOrThrow(_stmt, "myAffiliation")
        val _columnIndexOfColorHex: Int = getColumnIndexOrThrow(_stmt, "colorHex")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsAutoJoin: Int = getColumnIndexOrThrow(_stmt, "isAutoJoin")
        val _columnIndexOfBubbleTheme: Int = getColumnIndexOrThrow(_stmt, "bubbleTheme")
        val _columnIndexOfWallpaperStyle: Int = getColumnIndexOrThrow(_stmt, "wallpaperStyle")
        val _columnIndexOfIsGroupChat: Int = getColumnIndexOrThrow(_stmt, "isGroupChat")
        val _result: MutableList<RoomEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: RoomEntity
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpTopic: String
          _tmpTopic = _stmt.getText(_columnIndexOfTopic)
          val _tmpMyNickname: String
          _tmpMyNickname = _stmt.getText(_columnIndexOfMyNickname)
          val _tmpOccupantCount: Int
          _tmpOccupantCount = _stmt.getLong(_columnIndexOfOccupantCount).toInt()
          val _tmpUnreadCount: Int
          _tmpUnreadCount = _stmt.getLong(_columnIndexOfUnreadCount).toInt()
          val _tmpLastMessageText: String
          _tmpLastMessageText = _stmt.getText(_columnIndexOfLastMessageText)
          val _tmpLastMessageTime: Long
          _tmpLastMessageTime = _stmt.getLong(_columnIndexOfLastMessageTime)
          val _tmpIsJoined: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsJoined).toInt()
          _tmpIsJoined = _tmp != 0
          val _tmpIsBookmarked: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsBookmarked).toInt()
          _tmpIsBookmarked = _tmp_1 != 0
          val _tmpMyRole: OccupantRole
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfMyRole)
          _tmpMyRole = __converters.toOccupantRole(_tmp_2)
          val _tmpMyAffiliation: OccupantAffiliation
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfMyAffiliation)
          _tmpMyAffiliation = __converters.toOccupantAffiliation(_tmp_3)
          val _tmpColorHex: String
          _tmpColorHex = _stmt.getText(_columnIndexOfColorHex)
          val _tmpPassword: String?
          if (_stmt.isNull(_columnIndexOfPassword)) {
            _tmpPassword = null
          } else {
            _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          }
          val _tmpIsAutoJoin: Boolean
          val _tmp_4: Int
          _tmp_4 = _stmt.getLong(_columnIndexOfIsAutoJoin).toInt()
          _tmpIsAutoJoin = _tmp_4 != 0
          val _tmpBubbleTheme: String
          _tmpBubbleTheme = _stmt.getText(_columnIndexOfBubbleTheme)
          val _tmpWallpaperStyle: String
          _tmpWallpaperStyle = _stmt.getText(_columnIndexOfWallpaperStyle)
          val _tmpIsGroupChat: Boolean
          val _tmp_5: Int
          _tmp_5 = _stmt.getLong(_columnIndexOfIsGroupChat).toInt()
          _tmpIsGroupChat = _tmp_5 != 0
          _item =
              RoomEntity(_tmpJid,_tmpName,_tmpTopic,_tmpMyNickname,_tmpOccupantCount,_tmpUnreadCount,_tmpLastMessageText,_tmpLastMessageTime,_tmpIsJoined,_tmpIsBookmarked,_tmpMyRole,_tmpMyAffiliation,_tmpColorHex,_tmpPassword,_tmpIsAutoJoin,_tmpBubbleTheme,_tmpWallpaperStyle,_tmpIsGroupChat)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAllRoomsList(): List<RoomEntity> {
    val _sql: String = "SELECT * FROM rooms ORDER BY lastMessageTime DESC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfTopic: Int = getColumnIndexOrThrow(_stmt, "topic")
        val _columnIndexOfMyNickname: Int = getColumnIndexOrThrow(_stmt, "myNickname")
        val _columnIndexOfOccupantCount: Int = getColumnIndexOrThrow(_stmt, "occupantCount")
        val _columnIndexOfUnreadCount: Int = getColumnIndexOrThrow(_stmt, "unreadCount")
        val _columnIndexOfLastMessageText: Int = getColumnIndexOrThrow(_stmt, "lastMessageText")
        val _columnIndexOfLastMessageTime: Int = getColumnIndexOrThrow(_stmt, "lastMessageTime")
        val _columnIndexOfIsJoined: Int = getColumnIndexOrThrow(_stmt, "isJoined")
        val _columnIndexOfIsBookmarked: Int = getColumnIndexOrThrow(_stmt, "isBookmarked")
        val _columnIndexOfMyRole: Int = getColumnIndexOrThrow(_stmt, "myRole")
        val _columnIndexOfMyAffiliation: Int = getColumnIndexOrThrow(_stmt, "myAffiliation")
        val _columnIndexOfColorHex: Int = getColumnIndexOrThrow(_stmt, "colorHex")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsAutoJoin: Int = getColumnIndexOrThrow(_stmt, "isAutoJoin")
        val _columnIndexOfBubbleTheme: Int = getColumnIndexOrThrow(_stmt, "bubbleTheme")
        val _columnIndexOfWallpaperStyle: Int = getColumnIndexOrThrow(_stmt, "wallpaperStyle")
        val _columnIndexOfIsGroupChat: Int = getColumnIndexOrThrow(_stmt, "isGroupChat")
        val _result: MutableList<RoomEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: RoomEntity
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpTopic: String
          _tmpTopic = _stmt.getText(_columnIndexOfTopic)
          val _tmpMyNickname: String
          _tmpMyNickname = _stmt.getText(_columnIndexOfMyNickname)
          val _tmpOccupantCount: Int
          _tmpOccupantCount = _stmt.getLong(_columnIndexOfOccupantCount).toInt()
          val _tmpUnreadCount: Int
          _tmpUnreadCount = _stmt.getLong(_columnIndexOfUnreadCount).toInt()
          val _tmpLastMessageText: String
          _tmpLastMessageText = _stmt.getText(_columnIndexOfLastMessageText)
          val _tmpLastMessageTime: Long
          _tmpLastMessageTime = _stmt.getLong(_columnIndexOfLastMessageTime)
          val _tmpIsJoined: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsJoined).toInt()
          _tmpIsJoined = _tmp != 0
          val _tmpIsBookmarked: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsBookmarked).toInt()
          _tmpIsBookmarked = _tmp_1 != 0
          val _tmpMyRole: OccupantRole
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfMyRole)
          _tmpMyRole = __converters.toOccupantRole(_tmp_2)
          val _tmpMyAffiliation: OccupantAffiliation
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfMyAffiliation)
          _tmpMyAffiliation = __converters.toOccupantAffiliation(_tmp_3)
          val _tmpColorHex: String
          _tmpColorHex = _stmt.getText(_columnIndexOfColorHex)
          val _tmpPassword: String?
          if (_stmt.isNull(_columnIndexOfPassword)) {
            _tmpPassword = null
          } else {
            _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          }
          val _tmpIsAutoJoin: Boolean
          val _tmp_4: Int
          _tmp_4 = _stmt.getLong(_columnIndexOfIsAutoJoin).toInt()
          _tmpIsAutoJoin = _tmp_4 != 0
          val _tmpBubbleTheme: String
          _tmpBubbleTheme = _stmt.getText(_columnIndexOfBubbleTheme)
          val _tmpWallpaperStyle: String
          _tmpWallpaperStyle = _stmt.getText(_columnIndexOfWallpaperStyle)
          val _tmpIsGroupChat: Boolean
          val _tmp_5: Int
          _tmp_5 = _stmt.getLong(_columnIndexOfIsGroupChat).toInt()
          _tmpIsGroupChat = _tmp_5 != 0
          _item =
              RoomEntity(_tmpJid,_tmpName,_tmpTopic,_tmpMyNickname,_tmpOccupantCount,_tmpUnreadCount,_tmpLastMessageText,_tmpLastMessageTime,_tmpIsJoined,_tmpIsBookmarked,_tmpMyRole,_tmpMyAffiliation,_tmpColorHex,_tmpPassword,_tmpIsAutoJoin,_tmpBubbleTheme,_tmpWallpaperStyle,_tmpIsGroupChat)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getSavedRooms(): Flow<List<RoomEntity>> {
    val _sql: String = "SELECT * FROM rooms WHERE isBookmarked = 1 ORDER BY lastMessageTime DESC"
    return createFlow(__db, false, arrayOf("rooms")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfTopic: Int = getColumnIndexOrThrow(_stmt, "topic")
        val _columnIndexOfMyNickname: Int = getColumnIndexOrThrow(_stmt, "myNickname")
        val _columnIndexOfOccupantCount: Int = getColumnIndexOrThrow(_stmt, "occupantCount")
        val _columnIndexOfUnreadCount: Int = getColumnIndexOrThrow(_stmt, "unreadCount")
        val _columnIndexOfLastMessageText: Int = getColumnIndexOrThrow(_stmt, "lastMessageText")
        val _columnIndexOfLastMessageTime: Int = getColumnIndexOrThrow(_stmt, "lastMessageTime")
        val _columnIndexOfIsJoined: Int = getColumnIndexOrThrow(_stmt, "isJoined")
        val _columnIndexOfIsBookmarked: Int = getColumnIndexOrThrow(_stmt, "isBookmarked")
        val _columnIndexOfMyRole: Int = getColumnIndexOrThrow(_stmt, "myRole")
        val _columnIndexOfMyAffiliation: Int = getColumnIndexOrThrow(_stmt, "myAffiliation")
        val _columnIndexOfColorHex: Int = getColumnIndexOrThrow(_stmt, "colorHex")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsAutoJoin: Int = getColumnIndexOrThrow(_stmt, "isAutoJoin")
        val _columnIndexOfBubbleTheme: Int = getColumnIndexOrThrow(_stmt, "bubbleTheme")
        val _columnIndexOfWallpaperStyle: Int = getColumnIndexOrThrow(_stmt, "wallpaperStyle")
        val _columnIndexOfIsGroupChat: Int = getColumnIndexOrThrow(_stmt, "isGroupChat")
        val _result: MutableList<RoomEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: RoomEntity
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpTopic: String
          _tmpTopic = _stmt.getText(_columnIndexOfTopic)
          val _tmpMyNickname: String
          _tmpMyNickname = _stmt.getText(_columnIndexOfMyNickname)
          val _tmpOccupantCount: Int
          _tmpOccupantCount = _stmt.getLong(_columnIndexOfOccupantCount).toInt()
          val _tmpUnreadCount: Int
          _tmpUnreadCount = _stmt.getLong(_columnIndexOfUnreadCount).toInt()
          val _tmpLastMessageText: String
          _tmpLastMessageText = _stmt.getText(_columnIndexOfLastMessageText)
          val _tmpLastMessageTime: Long
          _tmpLastMessageTime = _stmt.getLong(_columnIndexOfLastMessageTime)
          val _tmpIsJoined: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsJoined).toInt()
          _tmpIsJoined = _tmp != 0
          val _tmpIsBookmarked: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsBookmarked).toInt()
          _tmpIsBookmarked = _tmp_1 != 0
          val _tmpMyRole: OccupantRole
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfMyRole)
          _tmpMyRole = __converters.toOccupantRole(_tmp_2)
          val _tmpMyAffiliation: OccupantAffiliation
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfMyAffiliation)
          _tmpMyAffiliation = __converters.toOccupantAffiliation(_tmp_3)
          val _tmpColorHex: String
          _tmpColorHex = _stmt.getText(_columnIndexOfColorHex)
          val _tmpPassword: String?
          if (_stmt.isNull(_columnIndexOfPassword)) {
            _tmpPassword = null
          } else {
            _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          }
          val _tmpIsAutoJoin: Boolean
          val _tmp_4: Int
          _tmp_4 = _stmt.getLong(_columnIndexOfIsAutoJoin).toInt()
          _tmpIsAutoJoin = _tmp_4 != 0
          val _tmpBubbleTheme: String
          _tmpBubbleTheme = _stmt.getText(_columnIndexOfBubbleTheme)
          val _tmpWallpaperStyle: String
          _tmpWallpaperStyle = _stmt.getText(_columnIndexOfWallpaperStyle)
          val _tmpIsGroupChat: Boolean
          val _tmp_5: Int
          _tmp_5 = _stmt.getLong(_columnIndexOfIsGroupChat).toInt()
          _tmpIsGroupChat = _tmp_5 != 0
          _item =
              RoomEntity(_tmpJid,_tmpName,_tmpTopic,_tmpMyNickname,_tmpOccupantCount,_tmpUnreadCount,_tmpLastMessageText,_tmpLastMessageTime,_tmpIsJoined,_tmpIsBookmarked,_tmpMyRole,_tmpMyAffiliation,_tmpColorHex,_tmpPassword,_tmpIsAutoJoin,_tmpBubbleTheme,_tmpWallpaperStyle,_tmpIsGroupChat)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getRoomByJid(roomJid: String): RoomEntity? {
    val _sql: String = "SELECT * FROM rooms WHERE LOWER(jid) = LOWER(?) LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfTopic: Int = getColumnIndexOrThrow(_stmt, "topic")
        val _columnIndexOfMyNickname: Int = getColumnIndexOrThrow(_stmt, "myNickname")
        val _columnIndexOfOccupantCount: Int = getColumnIndexOrThrow(_stmt, "occupantCount")
        val _columnIndexOfUnreadCount: Int = getColumnIndexOrThrow(_stmt, "unreadCount")
        val _columnIndexOfLastMessageText: Int = getColumnIndexOrThrow(_stmt, "lastMessageText")
        val _columnIndexOfLastMessageTime: Int = getColumnIndexOrThrow(_stmt, "lastMessageTime")
        val _columnIndexOfIsJoined: Int = getColumnIndexOrThrow(_stmt, "isJoined")
        val _columnIndexOfIsBookmarked: Int = getColumnIndexOrThrow(_stmt, "isBookmarked")
        val _columnIndexOfMyRole: Int = getColumnIndexOrThrow(_stmt, "myRole")
        val _columnIndexOfMyAffiliation: Int = getColumnIndexOrThrow(_stmt, "myAffiliation")
        val _columnIndexOfColorHex: Int = getColumnIndexOrThrow(_stmt, "colorHex")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsAutoJoin: Int = getColumnIndexOrThrow(_stmt, "isAutoJoin")
        val _columnIndexOfBubbleTheme: Int = getColumnIndexOrThrow(_stmt, "bubbleTheme")
        val _columnIndexOfWallpaperStyle: Int = getColumnIndexOrThrow(_stmt, "wallpaperStyle")
        val _columnIndexOfIsGroupChat: Int = getColumnIndexOrThrow(_stmt, "isGroupChat")
        val _result: RoomEntity?
        if (_stmt.step()) {
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpTopic: String
          _tmpTopic = _stmt.getText(_columnIndexOfTopic)
          val _tmpMyNickname: String
          _tmpMyNickname = _stmt.getText(_columnIndexOfMyNickname)
          val _tmpOccupantCount: Int
          _tmpOccupantCount = _stmt.getLong(_columnIndexOfOccupantCount).toInt()
          val _tmpUnreadCount: Int
          _tmpUnreadCount = _stmt.getLong(_columnIndexOfUnreadCount).toInt()
          val _tmpLastMessageText: String
          _tmpLastMessageText = _stmt.getText(_columnIndexOfLastMessageText)
          val _tmpLastMessageTime: Long
          _tmpLastMessageTime = _stmt.getLong(_columnIndexOfLastMessageTime)
          val _tmpIsJoined: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsJoined).toInt()
          _tmpIsJoined = _tmp != 0
          val _tmpIsBookmarked: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsBookmarked).toInt()
          _tmpIsBookmarked = _tmp_1 != 0
          val _tmpMyRole: OccupantRole
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfMyRole)
          _tmpMyRole = __converters.toOccupantRole(_tmp_2)
          val _tmpMyAffiliation: OccupantAffiliation
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfMyAffiliation)
          _tmpMyAffiliation = __converters.toOccupantAffiliation(_tmp_3)
          val _tmpColorHex: String
          _tmpColorHex = _stmt.getText(_columnIndexOfColorHex)
          val _tmpPassword: String?
          if (_stmt.isNull(_columnIndexOfPassword)) {
            _tmpPassword = null
          } else {
            _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          }
          val _tmpIsAutoJoin: Boolean
          val _tmp_4: Int
          _tmp_4 = _stmt.getLong(_columnIndexOfIsAutoJoin).toInt()
          _tmpIsAutoJoin = _tmp_4 != 0
          val _tmpBubbleTheme: String
          _tmpBubbleTheme = _stmt.getText(_columnIndexOfBubbleTheme)
          val _tmpWallpaperStyle: String
          _tmpWallpaperStyle = _stmt.getText(_columnIndexOfWallpaperStyle)
          val _tmpIsGroupChat: Boolean
          val _tmp_5: Int
          _tmp_5 = _stmt.getLong(_columnIndexOfIsGroupChat).toInt()
          _tmpIsGroupChat = _tmp_5 != 0
          _result =
              RoomEntity(_tmpJid,_tmpName,_tmpTopic,_tmpMyNickname,_tmpOccupantCount,_tmpUnreadCount,_tmpLastMessageText,_tmpLastMessageTime,_tmpIsJoined,_tmpIsBookmarked,_tmpMyRole,_tmpMyAffiliation,_tmpColorHex,_tmpPassword,_tmpIsAutoJoin,_tmpBubbleTheme,_tmpWallpaperStyle,_tmpIsGroupChat)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeRoomByJid(roomJid: String): Flow<RoomEntity?> {
    val _sql: String = "SELECT * FROM rooms WHERE LOWER(jid) = LOWER(?) LIMIT 1"
    return createFlow(__db, false, arrayOf("rooms")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfTopic: Int = getColumnIndexOrThrow(_stmt, "topic")
        val _columnIndexOfMyNickname: Int = getColumnIndexOrThrow(_stmt, "myNickname")
        val _columnIndexOfOccupantCount: Int = getColumnIndexOrThrow(_stmt, "occupantCount")
        val _columnIndexOfUnreadCount: Int = getColumnIndexOrThrow(_stmt, "unreadCount")
        val _columnIndexOfLastMessageText: Int = getColumnIndexOrThrow(_stmt, "lastMessageText")
        val _columnIndexOfLastMessageTime: Int = getColumnIndexOrThrow(_stmt, "lastMessageTime")
        val _columnIndexOfIsJoined: Int = getColumnIndexOrThrow(_stmt, "isJoined")
        val _columnIndexOfIsBookmarked: Int = getColumnIndexOrThrow(_stmt, "isBookmarked")
        val _columnIndexOfMyRole: Int = getColumnIndexOrThrow(_stmt, "myRole")
        val _columnIndexOfMyAffiliation: Int = getColumnIndexOrThrow(_stmt, "myAffiliation")
        val _columnIndexOfColorHex: Int = getColumnIndexOrThrow(_stmt, "colorHex")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsAutoJoin: Int = getColumnIndexOrThrow(_stmt, "isAutoJoin")
        val _columnIndexOfBubbleTheme: Int = getColumnIndexOrThrow(_stmt, "bubbleTheme")
        val _columnIndexOfWallpaperStyle: Int = getColumnIndexOrThrow(_stmt, "wallpaperStyle")
        val _columnIndexOfIsGroupChat: Int = getColumnIndexOrThrow(_stmt, "isGroupChat")
        val _result: RoomEntity?
        if (_stmt.step()) {
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpTopic: String
          _tmpTopic = _stmt.getText(_columnIndexOfTopic)
          val _tmpMyNickname: String
          _tmpMyNickname = _stmt.getText(_columnIndexOfMyNickname)
          val _tmpOccupantCount: Int
          _tmpOccupantCount = _stmt.getLong(_columnIndexOfOccupantCount).toInt()
          val _tmpUnreadCount: Int
          _tmpUnreadCount = _stmt.getLong(_columnIndexOfUnreadCount).toInt()
          val _tmpLastMessageText: String
          _tmpLastMessageText = _stmt.getText(_columnIndexOfLastMessageText)
          val _tmpLastMessageTime: Long
          _tmpLastMessageTime = _stmt.getLong(_columnIndexOfLastMessageTime)
          val _tmpIsJoined: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsJoined).toInt()
          _tmpIsJoined = _tmp != 0
          val _tmpIsBookmarked: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsBookmarked).toInt()
          _tmpIsBookmarked = _tmp_1 != 0
          val _tmpMyRole: OccupantRole
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfMyRole)
          _tmpMyRole = __converters.toOccupantRole(_tmp_2)
          val _tmpMyAffiliation: OccupantAffiliation
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfMyAffiliation)
          _tmpMyAffiliation = __converters.toOccupantAffiliation(_tmp_3)
          val _tmpColorHex: String
          _tmpColorHex = _stmt.getText(_columnIndexOfColorHex)
          val _tmpPassword: String?
          if (_stmt.isNull(_columnIndexOfPassword)) {
            _tmpPassword = null
          } else {
            _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          }
          val _tmpIsAutoJoin: Boolean
          val _tmp_4: Int
          _tmp_4 = _stmt.getLong(_columnIndexOfIsAutoJoin).toInt()
          _tmpIsAutoJoin = _tmp_4 != 0
          val _tmpBubbleTheme: String
          _tmpBubbleTheme = _stmt.getText(_columnIndexOfBubbleTheme)
          val _tmpWallpaperStyle: String
          _tmpWallpaperStyle = _stmt.getText(_columnIndexOfWallpaperStyle)
          val _tmpIsGroupChat: Boolean
          val _tmp_5: Int
          _tmp_5 = _stmt.getLong(_columnIndexOfIsGroupChat).toInt()
          _tmpIsGroupChat = _tmp_5 != 0
          _result =
              RoomEntity(_tmpJid,_tmpName,_tmpTopic,_tmpMyNickname,_tmpOccupantCount,_tmpUnreadCount,_tmpLastMessageText,_tmpLastMessageTime,_tmpIsJoined,_tmpIsBookmarked,_tmpMyRole,_tmpMyAffiliation,_tmpColorHex,_tmpPassword,_tmpIsAutoJoin,_tmpBubbleTheme,_tmpWallpaperStyle,_tmpIsGroupChat)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateBookmark(roomJid: String, isBookmarked: Boolean) {
    val _sql: String = "UPDATE rooms SET isBookmarked = ? WHERE LOWER(jid) = LOWER(?)"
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

  public override suspend fun markRoomAsRead(roomJid: String) {
    val _sql: String = "UPDATE rooms SET unreadCount = 0 WHERE LOWER(jid) = LOWER(?)"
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

  public override suspend fun resetUnreadCount(roomJid: String) {
    val _sql: String = "UPDATE rooms SET unreadCount = 0 WHERE LOWER(jid) = LOWER(?)"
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

  public override suspend fun updateTopic(roomJid: String, newTopic: String) {
    val _sql: String = "UPDATE rooms SET topic = ? WHERE LOWER(jid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, newTopic)
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateRoomName(roomJid: String, name: String) {
    val _sql: String = "UPDATE rooms SET name = ? WHERE LOWER(jid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, name)
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateJoinStatus(roomJid: String, isJoined: Boolean) {
    val _sql: String = "UPDATE rooms SET isJoined = ? WHERE LOWER(jid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: Int = if (isJoined) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun resetGroupJoined() {
    val _sql: String = "UPDATE rooms SET isJoined = 0 WHERE isGroupChat = 1"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateGroupChatStatus(roomJid: String, isGroupChat: Boolean) {
    val _sql: String = "UPDATE rooms SET isGroupChat = ? WHERE LOWER(jid) = LOWER(?)"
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
    val _sql: String = "UPDATE rooms SET isAutoJoin = ? WHERE LOWER(jid) = LOWER(?)"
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

  public override suspend fun updatePassword(roomJid: String, password: String?) {
    val _sql: String = "UPDATE rooms SET password = ? WHERE LOWER(jid) = LOWER(?)"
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

  public override suspend fun updateNickname(roomJid: String, nickname: String) {
    val _sql: String = "UPDATE rooms SET myNickname = ? WHERE LOWER(jid) = LOWER(?)"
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

  public override suspend fun updateThemeAndWallpaper(
    roomJid: String,
    bubbleTheme: String,
    wallpaperStyle: String,
  ) {
    val _sql: String =
        "UPDATE rooms SET bubbleTheme = ?, wallpaperStyle = ? WHERE LOWER(jid) = LOWER(?)"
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
    val _sql: String = "UPDATE rooms SET colorHex = ? WHERE LOWER(jid) = LOWER(?)"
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

  public override suspend fun updateOccupantRoleAndAffiliation(
    roomJid: String,
    role: OccupantRole,
    affiliation: OccupantAffiliation,
  ) {
    val _sql: String = "UPDATE rooms SET myRole = ?, myAffiliation = ? WHERE LOWER(jid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: String = __converters.fromOccupantRole(role)
        _stmt.bindText(_argIndex, _tmp)
        _argIndex = 2
        val _tmp_1: String = __converters.fromOccupantAffiliation(affiliation)
        _stmt.bindText(_argIndex, _tmp_1)
        _argIndex = 3
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateOccupantCount(roomJid: String, count: Int) {
    val _sql: String = "UPDATE rooms SET occupantCount = ? WHERE LOWER(jid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, count.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateLastMessage(
    roomJid: String,
    text: String,
    time: Long,
    unreadIncrement: Int,
  ): Int {
    val _sql: String =
        "UPDATE rooms SET lastMessageText = ?, lastMessageTime = ?, unreadCount = unreadCount + ? WHERE LOWER(jid) = LOWER(?) AND (? >= lastMessageTime OR lastMessageTime IS NULL OR lastMessageTime = 0)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, text)
        _argIndex = 2
        _stmt.bindLong(_argIndex, time)
        _argIndex = 3
        _stmt.bindLong(_argIndex, unreadIncrement.toLong())
        _argIndex = 4
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 5
        _stmt.bindLong(_argIndex, time)
        _stmt.step()
        getTotalChangedRows(_connection)
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun incrementUnreadCount(roomJid: String, unreadIncrement: Int) {
    val _sql: String = "UPDATE rooms SET unreadCount = unreadCount + ? WHERE LOWER(jid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, unreadIncrement.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun setUnreadCount(roomJid: String, unreadCount: Int) {
    val _sql: String = "UPDATE rooms SET unreadCount = ? WHERE LOWER(jid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, unreadCount.toLong())
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateLastMessagePreviewOnly(
    roomJid: String,
    text: String,
    time: Long,
  ) {
    val _sql: String =
        "UPDATE rooms SET lastMessageText = ?, lastMessageTime = ? WHERE LOWER(jid) = LOWER(?)"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, text)
        _argIndex = 2
        _stmt.bindLong(_argIndex, time)
        _argIndex = 3
        _stmt.bindText(_argIndex, roomJid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteRoom(roomJid: String) {
    val _sql: String = "DELETE FROM rooms WHERE LOWER(jid) = LOWER(?)"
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

  public override suspend fun clearAllRooms() {
    val _sql: String = "DELETE FROM rooms"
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
