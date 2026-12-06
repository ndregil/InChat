package com.ndregil.inchat.`data`.local.dao

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.appendPlaceholders
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.ndregil.inchat.`data`.local.Converters
import com.ndregil.inchat.`data`.local.entity.MessageEntity
import com.ndregil.inchat.`data`.model.DeliveryStatus
import com.ndregil.inchat.`data`.model.MessageType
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
import kotlin.text.StringBuilder
import kotlinx.coroutines.flow.Flow

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class MessageDao_Impl(
  __db: RoomDatabase,
) : MessageDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfMessageEntity: EntityInsertAdapter<MessageEntity>

  private val __converters: Converters = Converters()

  private val __insertAdapterOfMessageEntity_1: EntityInsertAdapter<MessageEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfMessageEntity = object : EntityInsertAdapter<MessageEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR IGNORE INTO `messages` (`id`,`roomJid`,`senderJid`,`senderNickname`,`body`,`timestamp`,`isMine`,`messageType`,`status`,`recipientNickname`,`serverMsgId`,`fileUrl`,`fileMimeType`,`fileName`,`fileSize`,`replyToMessageId`,`replyToSender`,`replyToText`,`voiceDurationSeconds`,`translatedBody`,`translationLanguage`,`isEncrypted`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: MessageEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.roomJid)
        statement.bindText(3, entity.senderJid)
        statement.bindText(4, entity.senderNickname)
        statement.bindText(5, entity.body)
        statement.bindLong(6, entity.timestamp)
        val _tmp: Int = if (entity.isMine) 1 else 0
        statement.bindLong(7, _tmp.toLong())
        val _tmp_1: String = __converters.fromMessageType(entity.messageType)
        statement.bindText(8, _tmp_1)
        val _tmp_2: String = __converters.fromDeliveryStatus(entity.status)
        statement.bindText(9, _tmp_2)
        val _tmpRecipientNickname: String? = entity.recipientNickname
        if (_tmpRecipientNickname == null) {
          statement.bindNull(10)
        } else {
          statement.bindText(10, _tmpRecipientNickname)
        }
        val _tmpServerMsgId: String? = entity.serverMsgId
        if (_tmpServerMsgId == null) {
          statement.bindNull(11)
        } else {
          statement.bindText(11, _tmpServerMsgId)
        }
        val _tmpFileUrl: String? = entity.fileUrl
        if (_tmpFileUrl == null) {
          statement.bindNull(12)
        } else {
          statement.bindText(12, _tmpFileUrl)
        }
        val _tmpFileMimeType: String? = entity.fileMimeType
        if (_tmpFileMimeType == null) {
          statement.bindNull(13)
        } else {
          statement.bindText(13, _tmpFileMimeType)
        }
        val _tmpFileName: String? = entity.fileName
        if (_tmpFileName == null) {
          statement.bindNull(14)
        } else {
          statement.bindText(14, _tmpFileName)
        }
        val _tmpFileSize: Long? = entity.fileSize
        if (_tmpFileSize == null) {
          statement.bindNull(15)
        } else {
          statement.bindLong(15, _tmpFileSize)
        }
        val _tmpReplyToMessageId: String? = entity.replyToMessageId
        if (_tmpReplyToMessageId == null) {
          statement.bindNull(16)
        } else {
          statement.bindText(16, _tmpReplyToMessageId)
        }
        val _tmpReplyToSender: String? = entity.replyToSender
        if (_tmpReplyToSender == null) {
          statement.bindNull(17)
        } else {
          statement.bindText(17, _tmpReplyToSender)
        }
        val _tmpReplyToText: String? = entity.replyToText
        if (_tmpReplyToText == null) {
          statement.bindNull(18)
        } else {
          statement.bindText(18, _tmpReplyToText)
        }
        val _tmpVoiceDurationSeconds: Int? = entity.voiceDurationSeconds
        if (_tmpVoiceDurationSeconds == null) {
          statement.bindNull(19)
        } else {
          statement.bindLong(19, _tmpVoiceDurationSeconds.toLong())
        }
        val _tmpTranslatedBody: String? = entity.translatedBody
        if (_tmpTranslatedBody == null) {
          statement.bindNull(20)
        } else {
          statement.bindText(20, _tmpTranslatedBody)
        }
        val _tmpTranslationLanguage: String? = entity.translationLanguage
        if (_tmpTranslationLanguage == null) {
          statement.bindNull(21)
        } else {
          statement.bindText(21, _tmpTranslationLanguage)
        }
        val _tmp_3: Int = if (entity.isEncrypted) 1 else 0
        statement.bindLong(22, _tmp_3.toLong())
      }
    }
    this.__insertAdapterOfMessageEntity_1 = object : EntityInsertAdapter<MessageEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `messages` (`id`,`roomJid`,`senderJid`,`senderNickname`,`body`,`timestamp`,`isMine`,`messageType`,`status`,`recipientNickname`,`serverMsgId`,`fileUrl`,`fileMimeType`,`fileName`,`fileSize`,`replyToMessageId`,`replyToSender`,`replyToText`,`voiceDurationSeconds`,`translatedBody`,`translationLanguage`,`isEncrypted`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: MessageEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.roomJid)
        statement.bindText(3, entity.senderJid)
        statement.bindText(4, entity.senderNickname)
        statement.bindText(5, entity.body)
        statement.bindLong(6, entity.timestamp)
        val _tmp: Int = if (entity.isMine) 1 else 0
        statement.bindLong(7, _tmp.toLong())
        val _tmp_1: String = __converters.fromMessageType(entity.messageType)
        statement.bindText(8, _tmp_1)
        val _tmp_2: String = __converters.fromDeliveryStatus(entity.status)
        statement.bindText(9, _tmp_2)
        val _tmpRecipientNickname: String? = entity.recipientNickname
        if (_tmpRecipientNickname == null) {
          statement.bindNull(10)
        } else {
          statement.bindText(10, _tmpRecipientNickname)
        }
        val _tmpServerMsgId: String? = entity.serverMsgId
        if (_tmpServerMsgId == null) {
          statement.bindNull(11)
        } else {
          statement.bindText(11, _tmpServerMsgId)
        }
        val _tmpFileUrl: String? = entity.fileUrl
        if (_tmpFileUrl == null) {
          statement.bindNull(12)
        } else {
          statement.bindText(12, _tmpFileUrl)
        }
        val _tmpFileMimeType: String? = entity.fileMimeType
        if (_tmpFileMimeType == null) {
          statement.bindNull(13)
        } else {
          statement.bindText(13, _tmpFileMimeType)
        }
        val _tmpFileName: String? = entity.fileName
        if (_tmpFileName == null) {
          statement.bindNull(14)
        } else {
          statement.bindText(14, _tmpFileName)
        }
        val _tmpFileSize: Long? = entity.fileSize
        if (_tmpFileSize == null) {
          statement.bindNull(15)
        } else {
          statement.bindLong(15, _tmpFileSize)
        }
        val _tmpReplyToMessageId: String? = entity.replyToMessageId
        if (_tmpReplyToMessageId == null) {
          statement.bindNull(16)
        } else {
          statement.bindText(16, _tmpReplyToMessageId)
        }
        val _tmpReplyToSender: String? = entity.replyToSender
        if (_tmpReplyToSender == null) {
          statement.bindNull(17)
        } else {
          statement.bindText(17, _tmpReplyToSender)
        }
        val _tmpReplyToText: String? = entity.replyToText
        if (_tmpReplyToText == null) {
          statement.bindNull(18)
        } else {
          statement.bindText(18, _tmpReplyToText)
        }
        val _tmpVoiceDurationSeconds: Int? = entity.voiceDurationSeconds
        if (_tmpVoiceDurationSeconds == null) {
          statement.bindNull(19)
        } else {
          statement.bindLong(19, _tmpVoiceDurationSeconds.toLong())
        }
        val _tmpTranslatedBody: String? = entity.translatedBody
        if (_tmpTranslatedBody == null) {
          statement.bindNull(20)
        } else {
          statement.bindText(20, _tmpTranslatedBody)
        }
        val _tmpTranslationLanguage: String? = entity.translationLanguage
        if (_tmpTranslationLanguage == null) {
          statement.bindNull(21)
        } else {
          statement.bindText(21, _tmpTranslationLanguage)
        }
        val _tmp_3: Int = if (entity.isEncrypted) 1 else 0
        statement.bindLong(22, _tmp_3.toLong())
      }
    }
  }

  public override suspend fun insertMessage(message: MessageEntity): Unit = performSuspending(__db,
      false, true) { _connection ->
    __insertAdapterOfMessageEntity.insert(_connection, message)
  }

  public override suspend fun insertMessageIfAbsent(message: MessageEntity): Long =
      performSuspending(__db, false, true) { _connection ->
    val _result: Long = __insertAdapterOfMessageEntity.insertAndReturnId(_connection, message)
    _result
  }

  public override suspend fun upsertMessage(message: MessageEntity): Unit = performSuspending(__db,
      false, true) { _connection ->
    __insertAdapterOfMessageEntity_1.insert(_connection, message)
  }

  public override suspend fun insertMessages(messages: List<MessageEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfMessageEntity_1.insert(_connection, messages)
  }

  public override suspend fun insertAll(messages: List<MessageEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfMessageEntity.insert(_connection, messages)
  }

  public override fun getMessagesForRoom(roomJid: String): Flow<List<MessageEntity>> {
    val _sql: String =
        "SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(?) ORDER BY timestamp ASC"
    return createFlow(__db, false, arrayOf("messages")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MutableList<MessageEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: MessageEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _item =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getRecentMessagesForRoom(roomJid: String, limit: Int):
      Flow<List<MessageEntity>> {
    val _sql: String = """
        |
        |        SELECT * FROM messages 
        |        WHERE LOWER(roomJid) = LOWER(?) 
        |          AND timestamp >= COALESCE(
        |            (
        |              SELECT MIN(timestamp) FROM (
        |                SELECT timestamp FROM messages 
        |                WHERE LOWER(roomJid) = LOWER(?) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE') 
        |                ORDER BY timestamp DESC LIMIT ?
        |              )
        |            ),
        |            (
        |              SELECT MIN(timestamp) FROM (
        |                SELECT timestamp FROM messages 
        |                WHERE LOWER(roomJid) = LOWER(?) 
        |                ORDER BY timestamp DESC LIMIT ?
        |              )
        |            ),
        |            0
        |          )
        |        ORDER BY timestamp ASC
        |    
        """.trimMargin()
    return createFlow(__db, false, arrayOf("messages")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 3
        _stmt.bindLong(_argIndex, limit.toLong())
        _argIndex = 4
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 5
        _stmt.bindLong(_argIndex, limit.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MutableList<MessageEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: MessageEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _item =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getEarliestMessageTimestamp(roomJid: String): Long? {
    val _sql: String =
        "SELECT MIN(timestamp) FROM messages WHERE LOWER(roomJid) = LOWER(?) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE')"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _result: Long?
        if (_stmt.step()) {
          val _tmp: Long?
          if (_stmt.isNull(0)) {
            _tmp = null
          } else {
            _tmp = _stmt.getLong(0)
          }
          _result = _tmp
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAllMessagesList(): List<MessageEntity> {
    val _sql: String = "SELECT * FROM messages ORDER BY timestamp ASC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MutableList<MessageEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: MessageEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _item =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getRecentMessages(roomJid: String, limit: Int): Flow<List<MessageEntity>> {
    val _sql: String =
        "SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(?) ORDER BY timestamp DESC LIMIT ?"
    return createFlow(__db, false, arrayOf("messages")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 2
        _stmt.bindLong(_argIndex, limit.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MutableList<MessageEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: MessageEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _item =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun searchMessages(roomJid: String, query: String): Flow<List<MessageEntity>> {
    val _sql: String =
        "SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(?) AND body LIKE '%' || ? || '%' ORDER BY timestamp ASC"
    return createFlow(__db, false, arrayOf("messages")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 2
        _stmt.bindText(_argIndex, query)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MutableList<MessageEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: MessageEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _item =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getMessageById(id: String): Flow<MessageEntity?> {
    val _sql: String = "SELECT * FROM messages WHERE id = ?"
    return createFlow(__db, false, arrayOf("messages")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, id)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MessageEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _result =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getMessageByIdSync(id: String): MessageEntity? {
    val _sql: String = "SELECT * FROM messages WHERE id = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, id)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MessageEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _result =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getMessageByServerIdSync(roomJid: String, serverMsgId: String):
      MessageEntity? {
    val _sql: String =
        "SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(?) AND serverMsgId = ? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 2
        _stmt.bindText(_argIndex, serverMsgId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MessageEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _result =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getExistingServerIdsChunk(roomJid: String, ids: List<String>):
      List<String> {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("SELECT serverMsgId FROM messages WHERE LOWER(roomJid) = LOWER(")
    _stringBuilder.append("?")
    _stringBuilder.append(") AND serverMsgId IS NOT NULL AND serverMsgId IN (")
    val _inputSize: Int = ids.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(")")
    val _sql: String = _stringBuilder.toString()
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 2
        for (_item: String in ids) {
          _stmt.bindText(_argIndex, _item)
          _argIndex++
        }
        val _result: MutableList<String> = mutableListOf()
        while (_stmt.step()) {
          val _item_1: String
          _item_1 = _stmt.getText(0)
          _result.add(_item_1)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getExistingIdsChunk(ids: List<String>): List<String> {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("SELECT id FROM messages WHERE id IN (")
    val _inputSize: Int = ids.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(")")
    val _sql: String = _stringBuilder.toString()
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        for (_item: String in ids) {
          _stmt.bindText(_argIndex, _item)
          _argIndex++
        }
        val _result: MutableList<String> = mutableListOf()
        while (_stmt.step()) {
          val _item_1: String
          _item_1 = _stmt.getText(0)
          _result.add(_item_1)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getMessageCount(roomJid: String): Flow<Int> {
    val _sql: String = "SELECT COUNT(*) FROM messages WHERE LOWER(roomJid) = LOWER(?)"
    return createFlow(__db, false, arrayOf("messages")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getMessageCountSync(roomJid: String): Int {
    val _sql: String = "SELECT COUNT(*) FROM messages WHERE LOWER(roomJid) = LOWER(?)"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getNonSystemMessageCountSync(roomJid: String): Int {
    val _sql: String =
        "SELECT COUNT(*) FROM messages WHERE LOWER(roomJid) = LOWER(?) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION')"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getNonSystemIncomingMessageCountSync(roomJid: String): Int {
    val _sql: String =
        "SELECT COUNT(*) FROM messages WHERE LOWER(roomJid) = LOWER(?) AND isMine = 0 AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION', 'CALL_SIGNALLING')"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun findRecentMessage(
    roomJid: String,
    body: String,
    isMine: Boolean,
  ): MessageEntity? {
    val _sql: String =
        "SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(?) AND (body = ? OR translatedBody = ?) AND isMine = ? ORDER BY timestamp DESC LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 2
        _stmt.bindText(_argIndex, body)
        _argIndex = 3
        _stmt.bindText(_argIndex, body)
        _argIndex = 4
        val _tmp: Int = if (isMine) 1 else 0
        _stmt.bindLong(_argIndex, _tmp.toLong())
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MessageEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp_1 != 0
          val _tmpMessageType: MessageType
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_2)
          val _tmpStatus: DeliveryStatus
          val _tmp_3: String
          _tmp_3 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_3)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_4: Int
          _tmp_4 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_4 != 0
          _result =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun findRecentOutgoingMessage(roomJid: String, text: String):
      MessageEntity? {
    val _sql: String =
        "SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(?) AND isMine = 1 AND (body = ? OR translatedBody = ?) ORDER BY timestamp DESC LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 2
        _stmt.bindText(_argIndex, text)
        _argIndex = 3
        _stmt.bindText(_argIndex, text)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MessageEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _result =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun findRecentOutgoingByFileUrl(roomJid: String, fileUrl: String):
      MessageEntity? {
    val _sql: String =
        "SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(?) AND isMine = 1 AND fileUrl = ? ORDER BY timestamp DESC LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 2
        _stmt.bindText(_argIndex, fileUrl)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MessageEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _result =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun findLatestMineMessage(roomJid: String): MessageEntity? {
    val _sql: String =
        "SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(?) AND isMine = 1 ORDER BY timestamp DESC LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MessageEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _result =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun findFcmPlaceholderMessage(
    roomJid: String,
    body: String,
    timestamp: Long,
    windowMs: Long,
  ): MessageEntity? {
    val _sql: String = """
        |
        |        SELECT * FROM messages
        |        WHERE LOWER(roomJid) = LOWER(?)
        |          AND id LIKE 'fcm_%'
        |          AND isMine = 0
        |          AND body = ?
        |          AND ABS(timestamp - ?) < ?
        |        ORDER BY ABS(timestamp - ?) ASC
        |        LIMIT 1
        |        
        """.trimMargin()
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 2
        _stmt.bindText(_argIndex, body)
        _argIndex = 3
        _stmt.bindLong(_argIndex, timestamp)
        _argIndex = 4
        _stmt.bindLong(_argIndex, windowMs)
        _argIndex = 5
        _stmt.bindLong(_argIndex, timestamp)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MessageEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _result =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getLatestMessageTimestamp(roomJid: String): Long? {
    val _sql: String =
        "SELECT MAX(timestamp) FROM messages WHERE LOWER(roomJid) = LOWER(?) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE')"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _result: Long?
        if (_stmt.step()) {
          val _tmp: Long?
          if (_stmt.isNull(0)) {
            _tmp = null
          } else {
            _tmp = _stmt.getLong(0)
          }
          _result = _tmp
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getLatestIncomingMessageSync(roomJid: String): MessageEntity? {
    val _sql: String =
        "SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(?) AND isMine = 0 AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION') ORDER BY timestamp DESC LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MessageEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _result =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getLatestAnyMessageSync(roomJid: String): MessageEntity? {
    val _sql: String =
        "SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(?) ORDER BY timestamp DESC LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MessageEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _result =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getLatestNonPresenceMessageSync(roomJid: String): MessageEntity? {
    val _sql: String =
        "SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(?) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'CALL_SIGNALLING') ORDER BY timestamp DESC LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfRoomJid: Int = getColumnIndexOrThrow(_stmt, "roomJid")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderNickname: Int = getColumnIndexOrThrow(_stmt, "senderNickname")
        val _columnIndexOfBody: Int = getColumnIndexOrThrow(_stmt, "body")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfMessageType: Int = getColumnIndexOrThrow(_stmt, "messageType")
        val _columnIndexOfStatus: Int = getColumnIndexOrThrow(_stmt, "status")
        val _columnIndexOfRecipientNickname: Int = getColumnIndexOrThrow(_stmt, "recipientNickname")
        val _columnIndexOfServerMsgId: Int = getColumnIndexOrThrow(_stmt, "serverMsgId")
        val _columnIndexOfFileUrl: Int = getColumnIndexOrThrow(_stmt, "fileUrl")
        val _columnIndexOfFileMimeType: Int = getColumnIndexOrThrow(_stmt, "fileMimeType")
        val _columnIndexOfFileName: Int = getColumnIndexOrThrow(_stmt, "fileName")
        val _columnIndexOfFileSize: Int = getColumnIndexOrThrow(_stmt, "fileSize")
        val _columnIndexOfReplyToMessageId: Int = getColumnIndexOrThrow(_stmt, "replyToMessageId")
        val _columnIndexOfReplyToSender: Int = getColumnIndexOrThrow(_stmt, "replyToSender")
        val _columnIndexOfReplyToText: Int = getColumnIndexOrThrow(_stmt, "replyToText")
        val _columnIndexOfVoiceDurationSeconds: Int = getColumnIndexOrThrow(_stmt,
            "voiceDurationSeconds")
        val _columnIndexOfTranslatedBody: Int = getColumnIndexOrThrow(_stmt, "translatedBody")
        val _columnIndexOfTranslationLanguage: Int = getColumnIndexOrThrow(_stmt,
            "translationLanguage")
        val _columnIndexOfIsEncrypted: Int = getColumnIndexOrThrow(_stmt, "isEncrypted")
        val _result: MessageEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpRoomJid: String
          _tmpRoomJid = _stmt.getText(_columnIndexOfRoomJid)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderNickname: String
          _tmpSenderNickname = _stmt.getText(_columnIndexOfSenderNickname)
          val _tmpBody: String
          _tmpBody = _stmt.getText(_columnIndexOfBody)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpMessageType: MessageType
          val _tmp_1: String
          _tmp_1 = _stmt.getText(_columnIndexOfMessageType)
          _tmpMessageType = __converters.toMessageType(_tmp_1)
          val _tmpStatus: DeliveryStatus
          val _tmp_2: String
          _tmp_2 = _stmt.getText(_columnIndexOfStatus)
          _tmpStatus = __converters.toDeliveryStatus(_tmp_2)
          val _tmpRecipientNickname: String?
          if (_stmt.isNull(_columnIndexOfRecipientNickname)) {
            _tmpRecipientNickname = null
          } else {
            _tmpRecipientNickname = _stmt.getText(_columnIndexOfRecipientNickname)
          }
          val _tmpServerMsgId: String?
          if (_stmt.isNull(_columnIndexOfServerMsgId)) {
            _tmpServerMsgId = null
          } else {
            _tmpServerMsgId = _stmt.getText(_columnIndexOfServerMsgId)
          }
          val _tmpFileUrl: String?
          if (_stmt.isNull(_columnIndexOfFileUrl)) {
            _tmpFileUrl = null
          } else {
            _tmpFileUrl = _stmt.getText(_columnIndexOfFileUrl)
          }
          val _tmpFileMimeType: String?
          if (_stmt.isNull(_columnIndexOfFileMimeType)) {
            _tmpFileMimeType = null
          } else {
            _tmpFileMimeType = _stmt.getText(_columnIndexOfFileMimeType)
          }
          val _tmpFileName: String?
          if (_stmt.isNull(_columnIndexOfFileName)) {
            _tmpFileName = null
          } else {
            _tmpFileName = _stmt.getText(_columnIndexOfFileName)
          }
          val _tmpFileSize: Long?
          if (_stmt.isNull(_columnIndexOfFileSize)) {
            _tmpFileSize = null
          } else {
            _tmpFileSize = _stmt.getLong(_columnIndexOfFileSize)
          }
          val _tmpReplyToMessageId: String?
          if (_stmt.isNull(_columnIndexOfReplyToMessageId)) {
            _tmpReplyToMessageId = null
          } else {
            _tmpReplyToMessageId = _stmt.getText(_columnIndexOfReplyToMessageId)
          }
          val _tmpReplyToSender: String?
          if (_stmt.isNull(_columnIndexOfReplyToSender)) {
            _tmpReplyToSender = null
          } else {
            _tmpReplyToSender = _stmt.getText(_columnIndexOfReplyToSender)
          }
          val _tmpReplyToText: String?
          if (_stmt.isNull(_columnIndexOfReplyToText)) {
            _tmpReplyToText = null
          } else {
            _tmpReplyToText = _stmt.getText(_columnIndexOfReplyToText)
          }
          val _tmpVoiceDurationSeconds: Int?
          if (_stmt.isNull(_columnIndexOfVoiceDurationSeconds)) {
            _tmpVoiceDurationSeconds = null
          } else {
            _tmpVoiceDurationSeconds = _stmt.getLong(_columnIndexOfVoiceDurationSeconds).toInt()
          }
          val _tmpTranslatedBody: String?
          if (_stmt.isNull(_columnIndexOfTranslatedBody)) {
            _tmpTranslatedBody = null
          } else {
            _tmpTranslatedBody = _stmt.getText(_columnIndexOfTranslatedBody)
          }
          val _tmpTranslationLanguage: String?
          if (_stmt.isNull(_columnIndexOfTranslationLanguage)) {
            _tmpTranslationLanguage = null
          } else {
            _tmpTranslationLanguage = _stmt.getText(_columnIndexOfTranslationLanguage)
          }
          val _tmpIsEncrypted: Boolean
          val _tmp_3: Int
          _tmp_3 = _stmt.getLong(_columnIndexOfIsEncrypted).toInt()
          _tmpIsEncrypted = _tmp_3 != 0
          _result =
              MessageEntity(_tmpId,_tmpRoomJid,_tmpSenderJid,_tmpSenderNickname,_tmpBody,_tmpTimestamp,_tmpIsMine,_tmpMessageType,_tmpStatus,_tmpRecipientNickname,_tmpServerMsgId,_tmpFileUrl,_tmpFileMimeType,_tmpFileName,_tmpFileSize,_tmpReplyToMessageId,_tmpReplyToSender,_tmpReplyToText,_tmpVoiceDurationSeconds,_tmpTranslatedBody,_tmpTranslationLanguage,_tmpIsEncrypted)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun isBodyFromPresenceMessageSync(roomJid: String, body: String):
      Boolean {
    val _sql: String =
        "SELECT EXISTS(SELECT 1 FROM messages WHERE LOWER(roomJid) = LOWER(?) AND body = ? AND messageType IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS'))"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 2
        _stmt.bindText(_argIndex, body)
        val _result: Boolean
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp != 0
        } else {
          _result = false
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getLatestNonSystemAnyTimestampSync(roomJid: String): Long? {
    val _sql: String =
        "SELECT MAX(timestamp) FROM messages WHERE LOWER(roomJid) = LOWER(?) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION', 'CALL_SIGNALLING')"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        val _result: Long?
        if (_stmt.step()) {
          val _tmp: Long?
          if (_stmt.isNull(0)) {
            _tmp = null
          } else {
            _tmp = _stmt.getLong(0)
          }
          _result = _tmp
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getSystemOrPresenceCountAfterSync(roomJid: String,
      afterTimestamp: Long): Int {
    val _sql: String =
        "SELECT COUNT(*) FROM messages WHERE LOWER(roomJid) = LOWER(?) AND isMine = 0 AND timestamp > ? AND messageType IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION', 'CALL_SIGNALLING')"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 2
        _stmt.bindLong(_argIndex, afterTimestamp)
        val _result: Int
        if (_stmt.step()) {
          val _tmp: Int
          _tmp = _stmt.getLong(0).toInt()
          _result = _tmp
        } else {
          _result = 0
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getEarliestOmemoDecryptFailedTimestamp(roomJid: String,
      minTimestamp: Long): Long? {
    val _sql: String =
        "SELECT MIN(timestamp) FROM messages WHERE LOWER(roomJid) = LOWER(?) AND messageType = 'OMEMO_DECRYPT_FAILED' AND timestamp >= ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 2
        _stmt.bindLong(_argIndex, minTimestamp)
        val _result: Long?
        if (_stmt.step()) {
          val _tmp: Long?
          if (_stmt.isNull(0)) {
            _tmp = null
          } else {
            _tmp = _stmt.getLong(0)
          }
          _result = _tmp
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun upgradeFcmMessageIds(
    oldId: String,
    newId: String,
    serverMsgId: String?,
  ) {
    val _sql: String = "UPDATE messages SET id = ?, serverMsgId = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, newId)
        _argIndex = 2
        if (serverMsgId == null) {
          _stmt.bindNull(_argIndex)
        } else {
          _stmt.bindText(_argIndex, serverMsgId)
        }
        _argIndex = 3
        _stmt.bindText(_argIndex, oldId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateMessageStatus(id: String, status: DeliveryStatus) {
    val _sql: String = "UPDATE messages SET status = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: String = __converters.fromDeliveryStatus(status)
        _stmt.bindText(_argIndex, _tmp)
        _argIndex = 2
        _stmt.bindText(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateMessageStatusIfSending(id: String, status: DeliveryStatus) {
    val _sql: String = "UPDATE messages SET status = ? WHERE id = ? AND status = 'SENDING'"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: String = __converters.fromDeliveryStatus(status)
        _stmt.bindText(_argIndex, _tmp)
        _argIndex = 2
        _stmt.bindText(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateServerMsgIdIfAbsent(id: String, serverMsgId: String) {
    val _sql: String =
        "UPDATE messages SET serverMsgId = ? WHERE id = ? AND (serverMsgId IS NULL OR serverMsgId = '')"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, serverMsgId)
        _argIndex = 2
        _stmt.bindText(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateMessageStatusAndEncrypted(
    id: String,
    status: DeliveryStatus,
    isEncrypted: Boolean,
  ) {
    val _sql: String = "UPDATE messages SET status = ?, isEncrypted = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: String = __converters.fromDeliveryStatus(status)
        _stmt.bindText(_argIndex, _tmp)
        _argIndex = 2
        val _tmp_1: Int = if (isEncrypted) 1 else 0
        _stmt.bindLong(_argIndex, _tmp_1.toLong())
        _argIndex = 3
        _stmt.bindText(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateMessageFailure(
    id: String,
    status: DeliveryStatus,
    isEncrypted: Boolean,
    body: String,
  ) {
    val _sql: String = "UPDATE messages SET status = ?, isEncrypted = ?, body = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: String = __converters.fromDeliveryStatus(status)
        _stmt.bindText(_argIndex, _tmp)
        _argIndex = 2
        val _tmp_1: Int = if (isEncrypted) 1 else 0
        _stmt.bindLong(_argIndex, _tmp_1.toLong())
        _argIndex = 3
        _stmt.bindText(_argIndex, body)
        _argIndex = 4
        _stmt.bindText(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateMessageTranslation(
    id: String,
    translatedBody: String,
    language: String,
  ) {
    val _sql: String =
        "UPDATE messages SET translatedBody = ?, translationLanguage = ? WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, translatedBody)
        _argIndex = 2
        _stmt.bindText(_argIndex, language)
        _argIndex = 3
        _stmt.bindText(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun updateMineMessagesStatusForRoom(roomJid: String,
      status: DeliveryStatus) {
    val _sql: String =
        "UPDATE messages SET status = ? WHERE LOWER(roomJid) = LOWER(?) AND isMine = 1 AND status != ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        val _tmp: String = __converters.fromDeliveryStatus(status)
        _stmt.bindText(_argIndex, _tmp)
        _argIndex = 2
        _stmt.bindText(_argIndex, roomJid)
        _argIndex = 3
        val _tmp_1: String = __converters.fromDeliveryStatus(status)
        _stmt.bindText(_argIndex, _tmp_1)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteMessage(id: String) {
    val _sql: String = "DELETE FROM messages WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, id)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearRoomMessages(roomJid: String) {
    val _sql: String = "DELETE FROM messages WHERE LOWER(roomJid) = LOWER(?)"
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

  public override suspend fun clearAllMessages() {
    val _sql: String = "DELETE FROM messages"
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
