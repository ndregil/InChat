package com.ndregil.inchat.`data`.local.dao

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.ndregil.inchat.`data`.local.entity.AvatarEntity
import javax.`annotation`.processing.Generated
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

@Generated(value = ["androidx.room.RoomProcessor"])
@Suppress(names = ["UNCHECKED_CAST", "DEPRECATION", "REDUNDANT_PROJECTION", "REMOVAL"])
public class AvatarDao_Impl(
  __db: RoomDatabase,
) : AvatarDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfAvatarEntity: EntityInsertAdapter<AvatarEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfAvatarEntity = object : EntityInsertAdapter<AvatarEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `avatars` (`jid`,`avatarBytes`,`timestamp`) VALUES (?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: AvatarEntity) {
        statement.bindText(1, entity.jid)
        statement.bindBlob(2, entity.avatarBytes)
        statement.bindLong(3, entity.timestamp)
      }
    }
  }

  public override suspend fun insertAvatar(avatar: AvatarEntity): Unit = performSuspending(__db,
      false, true) { _connection ->
    __insertAdapterOfAvatarEntity.insert(_connection, avatar)
  }

  public override suspend fun getAvatarByJid(jid: String): AvatarEntity? {
    val _sql: String = "SELECT * FROM avatars WHERE jid = ?"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, jid)
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfAvatarBytes: Int = getColumnIndexOrThrow(_stmt, "avatarBytes")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _result: AvatarEntity?
        if (_stmt.step()) {
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpAvatarBytes: ByteArray
          _tmpAvatarBytes = _stmt.getBlob(_columnIndexOfAvatarBytes)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          _result = AvatarEntity(_tmpJid,_tmpAvatarBytes,_tmpTimestamp)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getAllAvatars(): List<AvatarEntity> {
    val _sql: String = "SELECT * FROM avatars"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfJid: Int = getColumnIndexOrThrow(_stmt, "jid")
        val _columnIndexOfAvatarBytes: Int = getColumnIndexOrThrow(_stmt, "avatarBytes")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _result: MutableList<AvatarEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: AvatarEntity
          val _tmpJid: String
          _tmpJid = _stmt.getText(_columnIndexOfJid)
          val _tmpAvatarBytes: ByteArray
          _tmpAvatarBytes = _stmt.getBlob(_columnIndexOfAvatarBytes)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          _item = AvatarEntity(_tmpJid,_tmpAvatarBytes,_tmpTimestamp)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteAvatar(jid: String) {
    val _sql: String = "DELETE FROM avatars WHERE jid = ?"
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

  public override suspend fun deleteAvatarsWithoutAt() {
    val _sql: String = "DELETE FROM avatars WHERE jid NOT LIKE '%@%'"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearAllAvatars() {
    val _sql: String = "DELETE FROM avatars"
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
