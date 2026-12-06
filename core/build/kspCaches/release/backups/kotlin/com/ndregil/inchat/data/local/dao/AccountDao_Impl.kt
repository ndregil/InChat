package com.ndregil.inchat.`data`.local.dao

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.ndregil.inchat.`data`.local.entity.AccountEntity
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
public class AccountDao_Impl(
  __db: RoomDatabase,
) : AccountDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfAccountEntity: EntityInsertAdapter<AccountEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfAccountEntity = object : EntityInsertAdapter<AccountEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `accounts` (`jid`,`username`,`domain`,`nickname`,`host`,`port`,`useTls`,`statusMessage`,`password`,`isActive`,`lastActiveTime`) VALUES (?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: AccountEntity) {
        statement.bindText(1, entity.jid)
        statement.bindText(2, entity.username)
        statement.bindText(3, entity.domain)
        statement.bindText(4, entity.nickname)
        statement.bindText(5, entity.host)
        statement.bindLong(6, entity.port.toLong())
        val _tmp: Int = if (entity.useTls) 1 else 0
        statement.bindLong(7, _tmp.toLong())
        statement.bindText(8, entity.statusMessage)
        statement.bindText(9, entity.password)
        val _tmp_1: Int = if (entity.isActive) 1 else 0
        statement.bindLong(10, _tmp_1.toLong())
        statement.bindLong(11, entity.lastActiveTime)
      }
    }
  }

  public override suspend fun saveAccount(account: AccountEntity): Unit = performSuspending(__db,
      false, true) { _connection ->
    __insertAdapterOfAccountEntity.insert(_connection, account)
  }

  public override fun getAllAccounts(): Flow<List<AccountEntity>> {
    val _sql: String = "SELECT * FROM accounts ORDER BY lastActiveTime DESC"
    return createFlow(__db, false, arrayOf("accounts")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfUsername: Int = getColumnIndexOrThrow(_stmt, "username")
        val _columnIndexOfDomain: Int = getColumnIndexOrThrow(_stmt, "domain")
        val _columnIndexOfNickname: Int = getColumnIndexOrThrow(_stmt, "nickname")
        val _columnIndexOfHost: Int = getColumnIndexOrThrow(_stmt, "host")
        val _columnIndexOfPort: Int = getColumnIndexOrThrow(_stmt, "port")
        val _columnIndexOfUseTls: Int = getColumnIndexOrThrow(_stmt, "useTls")
        val _columnIndexOfStatusMessage: Int = getColumnIndexOrThrow(_stmt, "statusMessage")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsActive: Int = getColumnIndexOrThrow(_stmt, "isActive")
        val _columnIndexOfLastActiveTime: Int = getColumnIndexOrThrow(_stmt, "lastActiveTime")
        val _result: MutableList<AccountEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: AccountEntity
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpUsername: String
          _tmpUsername = _stmt.getText(_columnIndexOfUsername)
          val _tmpDomain: String
          _tmpDomain = _stmt.getText(_columnIndexOfDomain)
          val _tmpNickname: String
          _tmpNickname = _stmt.getText(_columnIndexOfNickname)
          val _tmpHost: String
          _tmpHost = _stmt.getText(_columnIndexOfHost)
          val _tmpPort: Int
          _tmpPort = _stmt.getLong(_columnIndexOfPort).toInt()
          val _tmpUseTls: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfUseTls).toInt()
          _tmpUseTls = _tmp != 0
          val _tmpStatusMessage: String
          _tmpStatusMessage = _stmt.getText(_columnIndexOfStatusMessage)
          val _tmpPassword: String
          _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          val _tmpIsActive: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsActive).toInt()
          _tmpIsActive = _tmp_1 != 0
          val _tmpLastActiveTime: Long
          _tmpLastActiveTime = _stmt.getLong(_columnIndexOfLastActiveTime)
          _item =
              AccountEntity(_tmpJid,_tmpUsername,_tmpDomain,_tmpNickname,_tmpHost,_tmpPort,_tmpUseTls,_tmpStatusMessage,_tmpPassword,_tmpIsActive,_tmpLastActiveTime)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAllAccountsList(): List<AccountEntity> {
    val _sql: String = "SELECT * FROM accounts ORDER BY lastActiveTime DESC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfUsername: Int = getColumnIndexOrThrow(_stmt, "username")
        val _columnIndexOfDomain: Int = getColumnIndexOrThrow(_stmt, "domain")
        val _columnIndexOfNickname: Int = getColumnIndexOrThrow(_stmt, "nickname")
        val _columnIndexOfHost: Int = getColumnIndexOrThrow(_stmt, "host")
        val _columnIndexOfPort: Int = getColumnIndexOrThrow(_stmt, "port")
        val _columnIndexOfUseTls: Int = getColumnIndexOrThrow(_stmt, "useTls")
        val _columnIndexOfStatusMessage: Int = getColumnIndexOrThrow(_stmt, "statusMessage")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsActive: Int = getColumnIndexOrThrow(_stmt, "isActive")
        val _columnIndexOfLastActiveTime: Int = getColumnIndexOrThrow(_stmt, "lastActiveTime")
        val _result: MutableList<AccountEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: AccountEntity
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpUsername: String
          _tmpUsername = _stmt.getText(_columnIndexOfUsername)
          val _tmpDomain: String
          _tmpDomain = _stmt.getText(_columnIndexOfDomain)
          val _tmpNickname: String
          _tmpNickname = _stmt.getText(_columnIndexOfNickname)
          val _tmpHost: String
          _tmpHost = _stmt.getText(_columnIndexOfHost)
          val _tmpPort: Int
          _tmpPort = _stmt.getLong(_columnIndexOfPort).toInt()
          val _tmpUseTls: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfUseTls).toInt()
          _tmpUseTls = _tmp != 0
          val _tmpStatusMessage: String
          _tmpStatusMessage = _stmt.getText(_columnIndexOfStatusMessage)
          val _tmpPassword: String
          _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          val _tmpIsActive: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsActive).toInt()
          _tmpIsActive = _tmp_1 != 0
          val _tmpLastActiveTime: Long
          _tmpLastActiveTime = _stmt.getLong(_columnIndexOfLastActiveTime)
          _item =
              AccountEntity(_tmpJid,_tmpUsername,_tmpDomain,_tmpNickname,_tmpHost,_tmpPort,_tmpUseTls,_tmpStatusMessage,_tmpPassword,_tmpIsActive,_tmpLastActiveTime)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getActiveAccount(): Flow<AccountEntity?> {
    val _sql: String = "SELECT * FROM accounts ORDER BY lastActiveTime DESC LIMIT 1"
    return createFlow(__db, false, arrayOf("accounts")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfUsername: Int = getColumnIndexOrThrow(_stmt, "username")
        val _columnIndexOfDomain: Int = getColumnIndexOrThrow(_stmt, "domain")
        val _columnIndexOfNickname: Int = getColumnIndexOrThrow(_stmt, "nickname")
        val _columnIndexOfHost: Int = getColumnIndexOrThrow(_stmt, "host")
        val _columnIndexOfPort: Int = getColumnIndexOrThrow(_stmt, "port")
        val _columnIndexOfUseTls: Int = getColumnIndexOrThrow(_stmt, "useTls")
        val _columnIndexOfStatusMessage: Int = getColumnIndexOrThrow(_stmt, "statusMessage")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsActive: Int = getColumnIndexOrThrow(_stmt, "isActive")
        val _columnIndexOfLastActiveTime: Int = getColumnIndexOrThrow(_stmt, "lastActiveTime")
        val _result: AccountEntity?
        if (_stmt.step()) {
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpUsername: String
          _tmpUsername = _stmt.getText(_columnIndexOfUsername)
          val _tmpDomain: String
          _tmpDomain = _stmt.getText(_columnIndexOfDomain)
          val _tmpNickname: String
          _tmpNickname = _stmt.getText(_columnIndexOfNickname)
          val _tmpHost: String
          _tmpHost = _stmt.getText(_columnIndexOfHost)
          val _tmpPort: Int
          _tmpPort = _stmt.getLong(_columnIndexOfPort).toInt()
          val _tmpUseTls: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfUseTls).toInt()
          _tmpUseTls = _tmp != 0
          val _tmpStatusMessage: String
          _tmpStatusMessage = _stmt.getText(_columnIndexOfStatusMessage)
          val _tmpPassword: String
          _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          val _tmpIsActive: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsActive).toInt()
          _tmpIsActive = _tmp_1 != 0
          val _tmpLastActiveTime: Long
          _tmpLastActiveTime = _stmt.getLong(_columnIndexOfLastActiveTime)
          _result =
              AccountEntity(_tmpJid,_tmpUsername,_tmpDomain,_tmpNickname,_tmpHost,_tmpPort,_tmpUseTls,_tmpStatusMessage,_tmpPassword,_tmpIsActive,_tmpLastActiveTime)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getActiveAccountSync(): AccountEntity? {
    val _sql: String =
        "SELECT * FROM accounts WHERE isActive = 1 ORDER BY lastActiveTime DESC LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfUsername: Int = getColumnIndexOrThrow(_stmt, "username")
        val _columnIndexOfDomain: Int = getColumnIndexOrThrow(_stmt, "domain")
        val _columnIndexOfNickname: Int = getColumnIndexOrThrow(_stmt, "nickname")
        val _columnIndexOfHost: Int = getColumnIndexOrThrow(_stmt, "host")
        val _columnIndexOfPort: Int = getColumnIndexOrThrow(_stmt, "port")
        val _columnIndexOfUseTls: Int = getColumnIndexOrThrow(_stmt, "useTls")
        val _columnIndexOfStatusMessage: Int = getColumnIndexOrThrow(_stmt, "statusMessage")
        val _columnIndexOfPassword: Int = getColumnIndexOrThrow(_stmt, "password")
        val _columnIndexOfIsActive: Int = getColumnIndexOrThrow(_stmt, "isActive")
        val _columnIndexOfLastActiveTime: Int = getColumnIndexOrThrow(_stmt, "lastActiveTime")
        val _result: AccountEntity?
        if (_stmt.step()) {
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpUsername: String
          _tmpUsername = _stmt.getText(_columnIndexOfUsername)
          val _tmpDomain: String
          _tmpDomain = _stmt.getText(_columnIndexOfDomain)
          val _tmpNickname: String
          _tmpNickname = _stmt.getText(_columnIndexOfNickname)
          val _tmpHost: String
          _tmpHost = _stmt.getText(_columnIndexOfHost)
          val _tmpPort: Int
          _tmpPort = _stmt.getLong(_columnIndexOfPort).toInt()
          val _tmpUseTls: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfUseTls).toInt()
          _tmpUseTls = _tmp != 0
          val _tmpStatusMessage: String
          _tmpStatusMessage = _stmt.getText(_columnIndexOfStatusMessage)
          val _tmpPassword: String
          _tmpPassword = _stmt.getText(_columnIndexOfPassword)
          val _tmpIsActive: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsActive).toInt()
          _tmpIsActive = _tmp_1 != 0
          val _tmpLastActiveTime: Long
          _tmpLastActiveTime = _stmt.getLong(_columnIndexOfLastActiveTime)
          _result =
              AccountEntity(_tmpJid,_tmpUsername,_tmpDomain,_tmpNickname,_tmpHost,_tmpPort,_tmpUseTls,_tmpStatusMessage,_tmpPassword,_tmpIsActive,_tmpLastActiveTime)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteAccount(jid: String) {
    val _sql: String = "DELETE FROM accounts WHERE jid = ?"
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

  public override suspend fun clearAccounts() {
    val _sql: String = "DELETE FROM accounts"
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
