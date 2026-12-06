package com.ndregil.inchat.`data`.local.dao

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.ndregil.inchat.`data`.local.entity.ClientCapabilityEntity
import com.ndregil.inchat.`data`.model.ClientPlatform
import javax.`annotation`.processing.Generated
import kotlin.IllegalArgumentException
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
public class ClientCapabilityDao_Impl(
  __db: RoomDatabase,
) : ClientCapabilityDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfClientCapabilityEntity: EntityInsertAdapter<ClientCapabilityEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfClientCapabilityEntity = object :
        EntityInsertAdapter<ClientCapabilityEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `client_capabilities` (`jid`,`clientName`,`softwareName`,`source`,`version`,`os`,`platform`,`nodeUri`,`hash`,`ver`,`iconResId`,`rawNode`,`updatedTimestamp`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: ClientCapabilityEntity) {
        statement.bindText(1, entity.jid)
        statement.bindText(2, entity.clientName)
        statement.bindText(3, entity.softwareName)
        statement.bindText(4, entity.source)
        statement.bindText(5, entity.version)
        statement.bindText(6, entity.os)
        statement.bindText(7, __ClientPlatform_enumToString(entity.platform))
        statement.bindText(8, entity.nodeUri)
        statement.bindText(9, entity.hash)
        statement.bindText(10, entity.ver)
        val _tmpIconResId: Int? = entity.iconResId
        if (_tmpIconResId == null) {
          statement.bindNull(11)
        } else {
          statement.bindLong(11, _tmpIconResId.toLong())
        }
        statement.bindText(12, entity.rawNode)
        statement.bindLong(13, entity.updatedTimestamp)
      }
    }
  }

  public override suspend fun insertCapability(capability: ClientCapabilityEntity): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfClientCapabilityEntity.insert(_connection, capability)
  }

  public override suspend fun getCapability(jid: String): ClientCapabilityEntity? {
    val _sql: String = "SELECT * FROM client_capabilities WHERE jid = ? LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, jid)
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfClientName: Int = getColumnIndexOrThrow(_stmt, "clientName")
        val _columnIndexOfSoftwareName: Int = getColumnIndexOrThrow(_stmt, "softwareName")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfVersion: Int = getColumnIndexOrThrow(_stmt, "version")
        val _columnIndexOfOs: Int = getColumnIndexOrThrow(_stmt, "os")
        val _columnIndexOfPlatform: Int = getColumnIndexOrThrow(_stmt, "platform")
        val _columnIndexOfNodeUri: Int = getColumnIndexOrThrow(_stmt, "nodeUri")
        val _columnIndexOfHash: Int = getColumnIndexOrThrow(_stmt, "hash")
        val _columnIndexOfVer: Int = getColumnIndexOrThrow(_stmt, "ver")
        val _columnIndexOfIconResId: Int = getColumnIndexOrThrow(_stmt, "iconResId")
        val _columnIndexOfRawNode: Int = getColumnIndexOrThrow(_stmt, "rawNode")
        val _columnIndexOfUpdatedTimestamp: Int = getColumnIndexOrThrow(_stmt, "updatedTimestamp")
        val _result: ClientCapabilityEntity?
        if (_stmt.step()) {
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpClientName: String
          _tmpClientName = _stmt.getText(_columnIndexOfClientName)
          val _tmpSoftwareName: String
          _tmpSoftwareName = _stmt.getText(_columnIndexOfSoftwareName)
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpVersion: String
          _tmpVersion = _stmt.getText(_columnIndexOfVersion)
          val _tmpOs: String
          _tmpOs = _stmt.getText(_columnIndexOfOs)
          val _tmpPlatform: ClientPlatform
          _tmpPlatform = __ClientPlatform_stringToEnum(_stmt.getText(_columnIndexOfPlatform))
          val _tmpNodeUri: String
          _tmpNodeUri = _stmt.getText(_columnIndexOfNodeUri)
          val _tmpHash: String
          _tmpHash = _stmt.getText(_columnIndexOfHash)
          val _tmpVer: String
          _tmpVer = _stmt.getText(_columnIndexOfVer)
          val _tmpIconResId: Int?
          if (_stmt.isNull(_columnIndexOfIconResId)) {
            _tmpIconResId = null
          } else {
            _tmpIconResId = _stmt.getLong(_columnIndexOfIconResId).toInt()
          }
          val _tmpRawNode: String
          _tmpRawNode = _stmt.getText(_columnIndexOfRawNode)
          val _tmpUpdatedTimestamp: Long
          _tmpUpdatedTimestamp = _stmt.getLong(_columnIndexOfUpdatedTimestamp)
          _result =
              ClientCapabilityEntity(_tmpJid,_tmpClientName,_tmpSoftwareName,_tmpSource,_tmpVersion,_tmpOs,_tmpPlatform,_tmpNodeUri,_tmpHash,_tmpVer,_tmpIconResId,_tmpRawNode,_tmpUpdatedTimestamp)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun observeCapability(jid: String): Flow<ClientCapabilityEntity?> {
    val _sql: String = "SELECT * FROM client_capabilities WHERE jid = ? LIMIT 1"
    return createFlow(__db, false, arrayOf("client_capabilities")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, jid)
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfClientName: Int = getColumnIndexOrThrow(_stmt, "clientName")
        val _columnIndexOfSoftwareName: Int = getColumnIndexOrThrow(_stmt, "softwareName")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfVersion: Int = getColumnIndexOrThrow(_stmt, "version")
        val _columnIndexOfOs: Int = getColumnIndexOrThrow(_stmt, "os")
        val _columnIndexOfPlatform: Int = getColumnIndexOrThrow(_stmt, "platform")
        val _columnIndexOfNodeUri: Int = getColumnIndexOrThrow(_stmt, "nodeUri")
        val _columnIndexOfHash: Int = getColumnIndexOrThrow(_stmt, "hash")
        val _columnIndexOfVer: Int = getColumnIndexOrThrow(_stmt, "ver")
        val _columnIndexOfIconResId: Int = getColumnIndexOrThrow(_stmt, "iconResId")
        val _columnIndexOfRawNode: Int = getColumnIndexOrThrow(_stmt, "rawNode")
        val _columnIndexOfUpdatedTimestamp: Int = getColumnIndexOrThrow(_stmt, "updatedTimestamp")
        val _result: ClientCapabilityEntity?
        if (_stmt.step()) {
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpClientName: String
          _tmpClientName = _stmt.getText(_columnIndexOfClientName)
          val _tmpSoftwareName: String
          _tmpSoftwareName = _stmt.getText(_columnIndexOfSoftwareName)
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpVersion: String
          _tmpVersion = _stmt.getText(_columnIndexOfVersion)
          val _tmpOs: String
          _tmpOs = _stmt.getText(_columnIndexOfOs)
          val _tmpPlatform: ClientPlatform
          _tmpPlatform = __ClientPlatform_stringToEnum(_stmt.getText(_columnIndexOfPlatform))
          val _tmpNodeUri: String
          _tmpNodeUri = _stmt.getText(_columnIndexOfNodeUri)
          val _tmpHash: String
          _tmpHash = _stmt.getText(_columnIndexOfHash)
          val _tmpVer: String
          _tmpVer = _stmt.getText(_columnIndexOfVer)
          val _tmpIconResId: Int?
          if (_stmt.isNull(_columnIndexOfIconResId)) {
            _tmpIconResId = null
          } else {
            _tmpIconResId = _stmt.getLong(_columnIndexOfIconResId).toInt()
          }
          val _tmpRawNode: String
          _tmpRawNode = _stmt.getText(_columnIndexOfRawNode)
          val _tmpUpdatedTimestamp: Long
          _tmpUpdatedTimestamp = _stmt.getLong(_columnIndexOfUpdatedTimestamp)
          _result =
              ClientCapabilityEntity(_tmpJid,_tmpClientName,_tmpSoftwareName,_tmpSource,_tmpVersion,_tmpOs,_tmpPlatform,_tmpNodeUri,_tmpHash,_tmpVer,_tmpIconResId,_tmpRawNode,_tmpUpdatedTimestamp)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAllCapabilities(): List<ClientCapabilityEntity> {
    val _sql: String = "SELECT * FROM client_capabilities"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfClientName: Int = getColumnIndexOrThrow(_stmt, "clientName")
        val _columnIndexOfSoftwareName: Int = getColumnIndexOrThrow(_stmt, "softwareName")
        val _columnIndexOfSource: Int = getColumnIndexOrThrow(_stmt, "source")
        val _columnIndexOfVersion: Int = getColumnIndexOrThrow(_stmt, "version")
        val _columnIndexOfOs: Int = getColumnIndexOrThrow(_stmt, "os")
        val _columnIndexOfPlatform: Int = getColumnIndexOrThrow(_stmt, "platform")
        val _columnIndexOfNodeUri: Int = getColumnIndexOrThrow(_stmt, "nodeUri")
        val _columnIndexOfHash: Int = getColumnIndexOrThrow(_stmt, "hash")
        val _columnIndexOfVer: Int = getColumnIndexOrThrow(_stmt, "ver")
        val _columnIndexOfIconResId: Int = getColumnIndexOrThrow(_stmt, "iconResId")
        val _columnIndexOfRawNode: Int = getColumnIndexOrThrow(_stmt, "rawNode")
        val _columnIndexOfUpdatedTimestamp: Int = getColumnIndexOrThrow(_stmt, "updatedTimestamp")
        val _result: MutableList<ClientCapabilityEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: ClientCapabilityEntity
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpClientName: String
          _tmpClientName = _stmt.getText(_columnIndexOfClientName)
          val _tmpSoftwareName: String
          _tmpSoftwareName = _stmt.getText(_columnIndexOfSoftwareName)
          val _tmpSource: String
          _tmpSource = _stmt.getText(_columnIndexOfSource)
          val _tmpVersion: String
          _tmpVersion = _stmt.getText(_columnIndexOfVersion)
          val _tmpOs: String
          _tmpOs = _stmt.getText(_columnIndexOfOs)
          val _tmpPlatform: ClientPlatform
          _tmpPlatform = __ClientPlatform_stringToEnum(_stmt.getText(_columnIndexOfPlatform))
          val _tmpNodeUri: String
          _tmpNodeUri = _stmt.getText(_columnIndexOfNodeUri)
          val _tmpHash: String
          _tmpHash = _stmt.getText(_columnIndexOfHash)
          val _tmpVer: String
          _tmpVer = _stmt.getText(_columnIndexOfVer)
          val _tmpIconResId: Int?
          if (_stmt.isNull(_columnIndexOfIconResId)) {
            _tmpIconResId = null
          } else {
            _tmpIconResId = _stmt.getLong(_columnIndexOfIconResId).toInt()
          }
          val _tmpRawNode: String
          _tmpRawNode = _stmt.getText(_columnIndexOfRawNode)
          val _tmpUpdatedTimestamp: Long
          _tmpUpdatedTimestamp = _stmt.getLong(_columnIndexOfUpdatedTimestamp)
          _item =
              ClientCapabilityEntity(_tmpJid,_tmpClientName,_tmpSoftwareName,_tmpSource,_tmpVersion,_tmpOs,_tmpPlatform,_tmpNodeUri,_tmpHash,_tmpVer,_tmpIconResId,_tmpRawNode,_tmpUpdatedTimestamp)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteCapability(jid: String) {
    val _sql: String = "DELETE FROM client_capabilities WHERE jid = ?"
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

  public override suspend fun clearAll() {
    val _sql: String = "DELETE FROM client_capabilities"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  private fun __ClientPlatform_enumToString(_value: ClientPlatform): String = when (_value) {
    ClientPlatform.ANDROID -> "ANDROID"
    ClientPlatform.IOS -> "IOS"
    ClientPlatform.DESKTOP -> "DESKTOP"
    ClientPlatform.WEB -> "WEB"
    ClientPlatform.BOT -> "BOT"
    ClientPlatform.UNKNOWN -> "UNKNOWN"
  }

  private fun __ClientPlatform_stringToEnum(_value: String): ClientPlatform = when (_value) {
    "ANDROID" -> ClientPlatform.ANDROID
    "IOS" -> ClientPlatform.IOS
    "DESKTOP" -> ClientPlatform.DESKTOP
    "WEB" -> ClientPlatform.WEB
    "BOT" -> ClientPlatform.BOT
    "UNKNOWN" -> ClientPlatform.UNKNOWN
    else -> throw IllegalArgumentException("Can't convert value to enum, unknown value: " + _value)
  }

  public companion object {
    public fun getRequiredConverters(): List<KClass<*>> = emptyList()
  }
}
