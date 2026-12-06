package com.ndregil.inchat.`data`.local.dao

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.appendPlaceholders
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.ndregil.inchat.`data`.local.Converters
import com.ndregil.inchat.`data`.local.entity.ContactEntity
import com.ndregil.inchat.`data`.model.UserPresence
import javax.`annotation`.processing.Generated
import kotlin.Boolean
import kotlin.ByteArray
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
public class ContactDao_Impl(
  __db: RoomDatabase,
) : ContactDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfContactEntity: EntityInsertAdapter<ContactEntity>

  private val __converters: Converters = Converters()
  init {
    this.__db = __db
    this.__insertAdapterOfContactEntity = object : EntityInsertAdapter<ContactEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `contacts` (`jid`,`name`,`nickname`,`presence`,`statusMessage`,`groups`,`subscriptionType`,`isPendingApproval`,`avatar`,`clientCapsNode`,`clientCapsVer`,`clientCapsName`,`pepActivity`,`pepMood`,`pepTune`,`pepStatus`,`updatedAt`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: ContactEntity) {
        statement.bindText(1, entity.jid)
        statement.bindText(2, entity.name)
        val _tmpNickname: String? = entity.nickname
        if (_tmpNickname == null) {
          statement.bindNull(3)
        } else {
          statement.bindText(3, _tmpNickname)
        }
        val _tmp: String = __converters.fromUserPresence(entity.presence)
        statement.bindText(4, _tmp)
        statement.bindText(5, entity.statusMessage)
        statement.bindText(6, entity.groups)
        statement.bindText(7, entity.subscriptionType)
        val _tmp_1: Int = if (entity.isPendingApproval) 1 else 0
        statement.bindLong(8, _tmp_1.toLong())
        val _tmpAvatar: ByteArray? = entity.avatar
        if (_tmpAvatar == null) {
          statement.bindNull(9)
        } else {
          statement.bindBlob(9, _tmpAvatar)
        }
        statement.bindText(10, entity.clientCapsNode)
        statement.bindText(11, entity.clientCapsVer)
        statement.bindText(12, entity.clientCapsName)
        val _tmpPepActivity: String? = entity.pepActivity
        if (_tmpPepActivity == null) {
          statement.bindNull(13)
        } else {
          statement.bindText(13, _tmpPepActivity)
        }
        val _tmpPepMood: String? = entity.pepMood
        if (_tmpPepMood == null) {
          statement.bindNull(14)
        } else {
          statement.bindText(14, _tmpPepMood)
        }
        val _tmpPepTune: String? = entity.pepTune
        if (_tmpPepTune == null) {
          statement.bindNull(15)
        } else {
          statement.bindText(15, _tmpPepTune)
        }
        val _tmpPepStatus: String? = entity.pepStatus
        if (_tmpPepStatus == null) {
          statement.bindNull(16)
        } else {
          statement.bindText(16, _tmpPepStatus)
        }
        statement.bindLong(17, entity.updatedAt)
      }
    }
  }

  public override suspend fun insertOrUpdateContact(contact: ContactEntity): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfContactEntity.insert(_connection, contact)
  }

  public override suspend fun insertOrUpdateContacts(contacts: List<ContactEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfContactEntity.insert(_connection, contacts)
  }

  public override fun getAllContacts(): Flow<List<ContactEntity>> {
    val _sql: String = "SELECT * FROM contacts ORDER BY name ASC"
    return createFlow(__db, false, arrayOf("contacts")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfNickname: Int = getColumnIndexOrThrow(_stmt, "nickname")
        val _columnIndexOfPresence: Int = getColumnIndexOrThrow(_stmt, "presence")
        val _columnIndexOfStatusMessage: Int = getColumnIndexOrThrow(_stmt, "statusMessage")
        val _columnIndexOfGroups: Int = getColumnIndexOrThrow(_stmt, "groups")
        val _columnIndexOfSubscriptionType: Int = getColumnIndexOrThrow(_stmt, "subscriptionType")
        val _columnIndexOfIsPendingApproval: Int = getColumnIndexOrThrow(_stmt, "isPendingApproval")
        val _columnIndexOfAvatar: Int = getColumnIndexOrThrow(_stmt, "avatar")
        val _columnIndexOfClientCapsNode: Int = getColumnIndexOrThrow(_stmt, "clientCapsNode")
        val _columnIndexOfClientCapsVer: Int = getColumnIndexOrThrow(_stmt, "clientCapsVer")
        val _columnIndexOfClientCapsName: Int = getColumnIndexOrThrow(_stmt, "clientCapsName")
        val _columnIndexOfPepActivity: Int = getColumnIndexOrThrow(_stmt, "pepActivity")
        val _columnIndexOfPepMood: Int = getColumnIndexOrThrow(_stmt, "pepMood")
        val _columnIndexOfPepTune: Int = getColumnIndexOrThrow(_stmt, "pepTune")
        val _columnIndexOfPepStatus: Int = getColumnIndexOrThrow(_stmt, "pepStatus")
        val _columnIndexOfUpdatedAt: Int = getColumnIndexOrThrow(_stmt, "updatedAt")
        val _result: MutableList<ContactEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ContactEntity
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpNickname: String?
          if (_stmt.isNull(_columnIndexOfNickname)) {
            _tmpNickname = null
          } else {
            _tmpNickname = _stmt.getText(_columnIndexOfNickname)
          }
          val _tmpPresence: UserPresence
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfPresence)
          _tmpPresence = __converters.toUserPresence(_tmp)
          val _tmpStatusMessage: String
          _tmpStatusMessage = _stmt.getText(_columnIndexOfStatusMessage)
          val _tmpGroups: String
          _tmpGroups = _stmt.getText(_columnIndexOfGroups)
          val _tmpSubscriptionType: String
          _tmpSubscriptionType = _stmt.getText(_columnIndexOfSubscriptionType)
          val _tmpIsPendingApproval: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsPendingApproval).toInt()
          _tmpIsPendingApproval = _tmp_1 != 0
          val _tmpAvatar: ByteArray?
          if (_stmt.isNull(_columnIndexOfAvatar)) {
            _tmpAvatar = null
          } else {
            _tmpAvatar = _stmt.getBlob(_columnIndexOfAvatar)
          }
          val _tmpClientCapsNode: String
          _tmpClientCapsNode = _stmt.getText(_columnIndexOfClientCapsNode)
          val _tmpClientCapsVer: String
          _tmpClientCapsVer = _stmt.getText(_columnIndexOfClientCapsVer)
          val _tmpClientCapsName: String
          _tmpClientCapsName = _stmt.getText(_columnIndexOfClientCapsName)
          val _tmpPepActivity: String?
          if (_stmt.isNull(_columnIndexOfPepActivity)) {
            _tmpPepActivity = null
          } else {
            _tmpPepActivity = _stmt.getText(_columnIndexOfPepActivity)
          }
          val _tmpPepMood: String?
          if (_stmt.isNull(_columnIndexOfPepMood)) {
            _tmpPepMood = null
          } else {
            _tmpPepMood = _stmt.getText(_columnIndexOfPepMood)
          }
          val _tmpPepTune: String?
          if (_stmt.isNull(_columnIndexOfPepTune)) {
            _tmpPepTune = null
          } else {
            _tmpPepTune = _stmt.getText(_columnIndexOfPepTune)
          }
          val _tmpPepStatus: String?
          if (_stmt.isNull(_columnIndexOfPepStatus)) {
            _tmpPepStatus = null
          } else {
            _tmpPepStatus = _stmt.getText(_columnIndexOfPepStatus)
          }
          val _tmpUpdatedAt: Long
          _tmpUpdatedAt = _stmt.getLong(_columnIndexOfUpdatedAt)
          _item =
              ContactEntity(_tmpJid,_tmpName,_tmpNickname,_tmpPresence,_tmpStatusMessage,_tmpGroups,_tmpSubscriptionType,_tmpIsPendingApproval,_tmpAvatar,_tmpClientCapsNode,_tmpClientCapsVer,_tmpClientCapsName,_tmpPepActivity,_tmpPepMood,_tmpPepTune,_tmpPepStatus,_tmpUpdatedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAllContactsList(): List<ContactEntity> {
    val _sql: String = "SELECT * FROM contacts ORDER BY name ASC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfNickname: Int = getColumnIndexOrThrow(_stmt, "nickname")
        val _columnIndexOfPresence: Int = getColumnIndexOrThrow(_stmt, "presence")
        val _columnIndexOfStatusMessage: Int = getColumnIndexOrThrow(_stmt, "statusMessage")
        val _columnIndexOfGroups: Int = getColumnIndexOrThrow(_stmt, "groups")
        val _columnIndexOfSubscriptionType: Int = getColumnIndexOrThrow(_stmt, "subscriptionType")
        val _columnIndexOfIsPendingApproval: Int = getColumnIndexOrThrow(_stmt, "isPendingApproval")
        val _columnIndexOfAvatar: Int = getColumnIndexOrThrow(_stmt, "avatar")
        val _columnIndexOfClientCapsNode: Int = getColumnIndexOrThrow(_stmt, "clientCapsNode")
        val _columnIndexOfClientCapsVer: Int = getColumnIndexOrThrow(_stmt, "clientCapsVer")
        val _columnIndexOfClientCapsName: Int = getColumnIndexOrThrow(_stmt, "clientCapsName")
        val _columnIndexOfPepActivity: Int = getColumnIndexOrThrow(_stmt, "pepActivity")
        val _columnIndexOfPepMood: Int = getColumnIndexOrThrow(_stmt, "pepMood")
        val _columnIndexOfPepTune: Int = getColumnIndexOrThrow(_stmt, "pepTune")
        val _columnIndexOfPepStatus: Int = getColumnIndexOrThrow(_stmt, "pepStatus")
        val _columnIndexOfUpdatedAt: Int = getColumnIndexOrThrow(_stmt, "updatedAt")
        val _result: MutableList<ContactEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ContactEntity
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpNickname: String?
          if (_stmt.isNull(_columnIndexOfNickname)) {
            _tmpNickname = null
          } else {
            _tmpNickname = _stmt.getText(_columnIndexOfNickname)
          }
          val _tmpPresence: UserPresence
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfPresence)
          _tmpPresence = __converters.toUserPresence(_tmp)
          val _tmpStatusMessage: String
          _tmpStatusMessage = _stmt.getText(_columnIndexOfStatusMessage)
          val _tmpGroups: String
          _tmpGroups = _stmt.getText(_columnIndexOfGroups)
          val _tmpSubscriptionType: String
          _tmpSubscriptionType = _stmt.getText(_columnIndexOfSubscriptionType)
          val _tmpIsPendingApproval: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsPendingApproval).toInt()
          _tmpIsPendingApproval = _tmp_1 != 0
          val _tmpAvatar: ByteArray?
          if (_stmt.isNull(_columnIndexOfAvatar)) {
            _tmpAvatar = null
          } else {
            _tmpAvatar = _stmt.getBlob(_columnIndexOfAvatar)
          }
          val _tmpClientCapsNode: String
          _tmpClientCapsNode = _stmt.getText(_columnIndexOfClientCapsNode)
          val _tmpClientCapsVer: String
          _tmpClientCapsVer = _stmt.getText(_columnIndexOfClientCapsVer)
          val _tmpClientCapsName: String
          _tmpClientCapsName = _stmt.getText(_columnIndexOfClientCapsName)
          val _tmpPepActivity: String?
          if (_stmt.isNull(_columnIndexOfPepActivity)) {
            _tmpPepActivity = null
          } else {
            _tmpPepActivity = _stmt.getText(_columnIndexOfPepActivity)
          }
          val _tmpPepMood: String?
          if (_stmt.isNull(_columnIndexOfPepMood)) {
            _tmpPepMood = null
          } else {
            _tmpPepMood = _stmt.getText(_columnIndexOfPepMood)
          }
          val _tmpPepTune: String?
          if (_stmt.isNull(_columnIndexOfPepTune)) {
            _tmpPepTune = null
          } else {
            _tmpPepTune = _stmt.getText(_columnIndexOfPepTune)
          }
          val _tmpPepStatus: String?
          if (_stmt.isNull(_columnIndexOfPepStatus)) {
            _tmpPepStatus = null
          } else {
            _tmpPepStatus = _stmt.getText(_columnIndexOfPepStatus)
          }
          val _tmpUpdatedAt: Long
          _tmpUpdatedAt = _stmt.getLong(_columnIndexOfUpdatedAt)
          _item =
              ContactEntity(_tmpJid,_tmpName,_tmpNickname,_tmpPresence,_tmpStatusMessage,_tmpGroups,_tmpSubscriptionType,_tmpIsPendingApproval,_tmpAvatar,_tmpClientCapsNode,_tmpClientCapsVer,_tmpClientCapsName,_tmpPepActivity,_tmpPepMood,_tmpPepTune,_tmpPepStatus,_tmpUpdatedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getContactByJid(jid: String): ContactEntity? {
    val _sql: String = "SELECT * FROM contacts WHERE jid = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, jid)
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfNickname: Int = getColumnIndexOrThrow(_stmt, "nickname")
        val _columnIndexOfPresence: Int = getColumnIndexOrThrow(_stmt, "presence")
        val _columnIndexOfStatusMessage: Int = getColumnIndexOrThrow(_stmt, "statusMessage")
        val _columnIndexOfGroups: Int = getColumnIndexOrThrow(_stmt, "groups")
        val _columnIndexOfSubscriptionType: Int = getColumnIndexOrThrow(_stmt, "subscriptionType")
        val _columnIndexOfIsPendingApproval: Int = getColumnIndexOrThrow(_stmt, "isPendingApproval")
        val _columnIndexOfAvatar: Int = getColumnIndexOrThrow(_stmt, "avatar")
        val _columnIndexOfClientCapsNode: Int = getColumnIndexOrThrow(_stmt, "clientCapsNode")
        val _columnIndexOfClientCapsVer: Int = getColumnIndexOrThrow(_stmt, "clientCapsVer")
        val _columnIndexOfClientCapsName: Int = getColumnIndexOrThrow(_stmt, "clientCapsName")
        val _columnIndexOfPepActivity: Int = getColumnIndexOrThrow(_stmt, "pepActivity")
        val _columnIndexOfPepMood: Int = getColumnIndexOrThrow(_stmt, "pepMood")
        val _columnIndexOfPepTune: Int = getColumnIndexOrThrow(_stmt, "pepTune")
        val _columnIndexOfPepStatus: Int = getColumnIndexOrThrow(_stmt, "pepStatus")
        val _columnIndexOfUpdatedAt: Int = getColumnIndexOrThrow(_stmt, "updatedAt")
        val _result: ContactEntity?
        if (_stmt.step()) {
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpNickname: String?
          if (_stmt.isNull(_columnIndexOfNickname)) {
            _tmpNickname = null
          } else {
            _tmpNickname = _stmt.getText(_columnIndexOfNickname)
          }
          val _tmpPresence: UserPresence
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfPresence)
          _tmpPresence = __converters.toUserPresence(_tmp)
          val _tmpStatusMessage: String
          _tmpStatusMessage = _stmt.getText(_columnIndexOfStatusMessage)
          val _tmpGroups: String
          _tmpGroups = _stmt.getText(_columnIndexOfGroups)
          val _tmpSubscriptionType: String
          _tmpSubscriptionType = _stmt.getText(_columnIndexOfSubscriptionType)
          val _tmpIsPendingApproval: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsPendingApproval).toInt()
          _tmpIsPendingApproval = _tmp_1 != 0
          val _tmpAvatar: ByteArray?
          if (_stmt.isNull(_columnIndexOfAvatar)) {
            _tmpAvatar = null
          } else {
            _tmpAvatar = _stmt.getBlob(_columnIndexOfAvatar)
          }
          val _tmpClientCapsNode: String
          _tmpClientCapsNode = _stmt.getText(_columnIndexOfClientCapsNode)
          val _tmpClientCapsVer: String
          _tmpClientCapsVer = _stmt.getText(_columnIndexOfClientCapsVer)
          val _tmpClientCapsName: String
          _tmpClientCapsName = _stmt.getText(_columnIndexOfClientCapsName)
          val _tmpPepActivity: String?
          if (_stmt.isNull(_columnIndexOfPepActivity)) {
            _tmpPepActivity = null
          } else {
            _tmpPepActivity = _stmt.getText(_columnIndexOfPepActivity)
          }
          val _tmpPepMood: String?
          if (_stmt.isNull(_columnIndexOfPepMood)) {
            _tmpPepMood = null
          } else {
            _tmpPepMood = _stmt.getText(_columnIndexOfPepMood)
          }
          val _tmpPepTune: String?
          if (_stmt.isNull(_columnIndexOfPepTune)) {
            _tmpPepTune = null
          } else {
            _tmpPepTune = _stmt.getText(_columnIndexOfPepTune)
          }
          val _tmpPepStatus: String?
          if (_stmt.isNull(_columnIndexOfPepStatus)) {
            _tmpPepStatus = null
          } else {
            _tmpPepStatus = _stmt.getText(_columnIndexOfPepStatus)
          }
          val _tmpUpdatedAt: Long
          _tmpUpdatedAt = _stmt.getLong(_columnIndexOfUpdatedAt)
          _result =
              ContactEntity(_tmpJid,_tmpName,_tmpNickname,_tmpPresence,_tmpStatusMessage,_tmpGroups,_tmpSubscriptionType,_tmpIsPendingApproval,_tmpAvatar,_tmpClientCapsNode,_tmpClientCapsVer,_tmpClientCapsName,_tmpPepActivity,_tmpPepMood,_tmpPepTune,_tmpPepStatus,_tmpUpdatedAt)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getContactByJidIgnoreCase(jid: String): ContactEntity? {
    val _sql: String = "SELECT * FROM contacts WHERE LOWER(jid) = LOWER(?) LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, jid)
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfName: Int = getColumnIndexOrThrow(_stmt, "name")
        val _columnIndexOfNickname: Int = getColumnIndexOrThrow(_stmt, "nickname")
        val _columnIndexOfPresence: Int = getColumnIndexOrThrow(_stmt, "presence")
        val _columnIndexOfStatusMessage: Int = getColumnIndexOrThrow(_stmt, "statusMessage")
        val _columnIndexOfGroups: Int = getColumnIndexOrThrow(_stmt, "groups")
        val _columnIndexOfSubscriptionType: Int = getColumnIndexOrThrow(_stmt, "subscriptionType")
        val _columnIndexOfIsPendingApproval: Int = getColumnIndexOrThrow(_stmt, "isPendingApproval")
        val _columnIndexOfAvatar: Int = getColumnIndexOrThrow(_stmt, "avatar")
        val _columnIndexOfClientCapsNode: Int = getColumnIndexOrThrow(_stmt, "clientCapsNode")
        val _columnIndexOfClientCapsVer: Int = getColumnIndexOrThrow(_stmt, "clientCapsVer")
        val _columnIndexOfClientCapsName: Int = getColumnIndexOrThrow(_stmt, "clientCapsName")
        val _columnIndexOfPepActivity: Int = getColumnIndexOrThrow(_stmt, "pepActivity")
        val _columnIndexOfPepMood: Int = getColumnIndexOrThrow(_stmt, "pepMood")
        val _columnIndexOfPepTune: Int = getColumnIndexOrThrow(_stmt, "pepTune")
        val _columnIndexOfPepStatus: Int = getColumnIndexOrThrow(_stmt, "pepStatus")
        val _columnIndexOfUpdatedAt: Int = getColumnIndexOrThrow(_stmt, "updatedAt")
        val _result: ContactEntity?
        if (_stmt.step()) {
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpName: String
          _tmpName = _stmt.getText(_columnIndexOfName)
          val _tmpNickname: String?
          if (_stmt.isNull(_columnIndexOfNickname)) {
            _tmpNickname = null
          } else {
            _tmpNickname = _stmt.getText(_columnIndexOfNickname)
          }
          val _tmpPresence: UserPresence
          val _tmp: String
          _tmp = _stmt.getText(_columnIndexOfPresence)
          _tmpPresence = __converters.toUserPresence(_tmp)
          val _tmpStatusMessage: String
          _tmpStatusMessage = _stmt.getText(_columnIndexOfStatusMessage)
          val _tmpGroups: String
          _tmpGroups = _stmt.getText(_columnIndexOfGroups)
          val _tmpSubscriptionType: String
          _tmpSubscriptionType = _stmt.getText(_columnIndexOfSubscriptionType)
          val _tmpIsPendingApproval: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsPendingApproval).toInt()
          _tmpIsPendingApproval = _tmp_1 != 0
          val _tmpAvatar: ByteArray?
          if (_stmt.isNull(_columnIndexOfAvatar)) {
            _tmpAvatar = null
          } else {
            _tmpAvatar = _stmt.getBlob(_columnIndexOfAvatar)
          }
          val _tmpClientCapsNode: String
          _tmpClientCapsNode = _stmt.getText(_columnIndexOfClientCapsNode)
          val _tmpClientCapsVer: String
          _tmpClientCapsVer = _stmt.getText(_columnIndexOfClientCapsVer)
          val _tmpClientCapsName: String
          _tmpClientCapsName = _stmt.getText(_columnIndexOfClientCapsName)
          val _tmpPepActivity: String?
          if (_stmt.isNull(_columnIndexOfPepActivity)) {
            _tmpPepActivity = null
          } else {
            _tmpPepActivity = _stmt.getText(_columnIndexOfPepActivity)
          }
          val _tmpPepMood: String?
          if (_stmt.isNull(_columnIndexOfPepMood)) {
            _tmpPepMood = null
          } else {
            _tmpPepMood = _stmt.getText(_columnIndexOfPepMood)
          }
          val _tmpPepTune: String?
          if (_stmt.isNull(_columnIndexOfPepTune)) {
            _tmpPepTune = null
          } else {
            _tmpPepTune = _stmt.getText(_columnIndexOfPepTune)
          }
          val _tmpPepStatus: String?
          if (_stmt.isNull(_columnIndexOfPepStatus)) {
            _tmpPepStatus = null
          } else {
            _tmpPepStatus = _stmt.getText(_columnIndexOfPepStatus)
          }
          val _tmpUpdatedAt: Long
          _tmpUpdatedAt = _stmt.getLong(_columnIndexOfUpdatedAt)
          _result =
              ContactEntity(_tmpJid,_tmpName,_tmpNickname,_tmpPresence,_tmpStatusMessage,_tmpGroups,_tmpSubscriptionType,_tmpIsPendingApproval,_tmpAvatar,_tmpClientCapsNode,_tmpClientCapsVer,_tmpClientCapsName,_tmpPepActivity,_tmpPepMood,_tmpPepTune,_tmpPepStatus,_tmpUpdatedAt)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteContact(jid: String) {
    val _sql: String = "DELETE FROM contacts WHERE jid = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, jid)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteContactsNotIn(activeJids: List<String>) {
    val _stringBuilder: StringBuilder = StringBuilder()
    _stringBuilder.append("DELETE FROM contacts WHERE jid NOT IN (")
    val _inputSize: Int = activeJids.size
    appendPlaceholders(_stringBuilder, _inputSize)
    _stringBuilder.append(")")
    val _sql: String = _stringBuilder.toString()
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        for (_item: String in activeJids) {
          _stmt.bindText(_argIndex, _item)
          _argIndex++
        }
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearAllContacts() {
    val _sql: String = "DELETE FROM contacts"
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
