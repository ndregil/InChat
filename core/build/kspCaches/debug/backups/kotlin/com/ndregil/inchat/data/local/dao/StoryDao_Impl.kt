package com.ndregil.inchat.`data`.local.dao

import androidx.room.EntityInsertAdapter
import androidx.room.RoomDatabase
import androidx.room.coroutines.createFlow
import androidx.room.util.getColumnIndexOrThrow
import androidx.room.util.performSuspending
import androidx.sqlite.SQLiteStatement
import com.ndregil.inchat.`data`.local.entity.StoryEntity
import com.ndregil.inchat.`data`.local.entity.StoryViewerEntity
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
public class StoryDao_Impl(
  __db: RoomDatabase,
) : StoryDao {
  private val __db: RoomDatabase

  private val __insertAdapterOfStoryEntity: EntityInsertAdapter<StoryEntity>

  private val __insertAdapterOfStoryViewerEntity: EntityInsertAdapter<StoryViewerEntity>
  init {
    this.__db = __db
    this.__insertAdapterOfStoryEntity = object : EntityInsertAdapter<StoryEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `stories` (`id`,`senderJid`,`senderName`,`text`,`mediaUrl`,`mediaType`,`backgroundColorHex`,`timestamp`,`isMine`,`isViewed`) VALUES (?,?,?,?,?,?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: StoryEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.senderJid)
        statement.bindText(3, entity.senderName)
        statement.bindText(4, entity.text)
        val _tmpMediaUrl: String? = entity.mediaUrl
        if (_tmpMediaUrl == null) {
          statement.bindNull(5)
        } else {
          statement.bindText(5, _tmpMediaUrl)
        }
        statement.bindText(6, entity.mediaType)
        statement.bindText(7, entity.backgroundColorHex)
        statement.bindLong(8, entity.timestamp)
        val _tmp: Int = if (entity.isMine) 1 else 0
        statement.bindLong(9, _tmp.toLong())
        val _tmp_1: Int = if (entity.isViewed) 1 else 0
        statement.bindLong(10, _tmp_1.toLong())
      }
    }
    this.__insertAdapterOfStoryViewerEntity = object : EntityInsertAdapter<StoryViewerEntity>() {
      protected override fun createQuery(): String =
          "INSERT OR REPLACE INTO `story_viewers` (`id`,`storyId`,`viewerJid`,`viewerName`,`viewedAt`) VALUES (?,?,?,?,?)"

      protected override fun bind(statement: SQLiteStatement, entity: StoryViewerEntity) {
        statement.bindText(1, entity.id)
        statement.bindText(2, entity.storyId)
        statement.bindText(3, entity.viewerJid)
        statement.bindText(4, entity.viewerName)
        statement.bindLong(5, entity.viewedAt)
      }
    }
  }

  public override suspend fun insertOrUpdateStory(story: StoryEntity): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfStoryEntity.insert(_connection, story)
  }

  public override suspend fun insertStories(stories: List<StoryEntity>): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfStoryEntity.insert(_connection, stories)
  }

  public override suspend fun insertOrUpdateViewer(viewer: StoryViewerEntity): Unit =
      performSuspending(__db, false, true) { _connection ->
    __insertAdapterOfStoryViewerEntity.insert(_connection, viewer)
  }

  public override fun getAllStories(): Flow<List<StoryEntity>> {
    val _sql: String = "SELECT * FROM stories ORDER BY timestamp DESC"
    return createFlow(__db, false, arrayOf("stories")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderName: Int = getColumnIndexOrThrow(_stmt, "senderName")
        val _columnIndexOfText: Int = getColumnIndexOrThrow(_stmt, "text")
        val _columnIndexOfMediaUrl: Int = getColumnIndexOrThrow(_stmt, "mediaUrl")
        val _columnIndexOfMediaType: Int = getColumnIndexOrThrow(_stmt, "mediaType")
        val _columnIndexOfBackgroundColorHex: Int = getColumnIndexOrThrow(_stmt,
            "backgroundColorHex")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfIsViewed: Int = getColumnIndexOrThrow(_stmt, "isViewed")
        val _result: MutableList<StoryEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: StoryEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderName: String
          _tmpSenderName = _stmt.getText(_columnIndexOfSenderName)
          val _tmpText: String
          _tmpText = _stmt.getText(_columnIndexOfText)
          val _tmpMediaUrl: String?
          if (_stmt.isNull(_columnIndexOfMediaUrl)) {
            _tmpMediaUrl = null
          } else {
            _tmpMediaUrl = _stmt.getText(_columnIndexOfMediaUrl)
          }
          val _tmpMediaType: String
          _tmpMediaType = _stmt.getText(_columnIndexOfMediaType)
          val _tmpBackgroundColorHex: String
          _tmpBackgroundColorHex = _stmt.getText(_columnIndexOfBackgroundColorHex)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpIsViewed: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsViewed).toInt()
          _tmpIsViewed = _tmp_1 != 0
          _item =
              StoryEntity(_tmpId,_tmpSenderJid,_tmpSenderName,_tmpText,_tmpMediaUrl,_tmpMediaType,_tmpBackgroundColorHex,_tmpTimestamp,_tmpIsMine,_tmpIsViewed)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getActiveStories(expiryThreshold: Long): Flow<List<StoryEntity>> {
    val _sql: String = "SELECT * FROM stories WHERE timestamp >= ? ORDER BY timestamp DESC"
    return createFlow(__db, false, arrayOf("stories")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, expiryThreshold)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderName: Int = getColumnIndexOrThrow(_stmt, "senderName")
        val _columnIndexOfText: Int = getColumnIndexOrThrow(_stmt, "text")
        val _columnIndexOfMediaUrl: Int = getColumnIndexOrThrow(_stmt, "mediaUrl")
        val _columnIndexOfMediaType: Int = getColumnIndexOrThrow(_stmt, "mediaType")
        val _columnIndexOfBackgroundColorHex: Int = getColumnIndexOrThrow(_stmt,
            "backgroundColorHex")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfIsViewed: Int = getColumnIndexOrThrow(_stmt, "isViewed")
        val _result: MutableList<StoryEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: StoryEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderName: String
          _tmpSenderName = _stmt.getText(_columnIndexOfSenderName)
          val _tmpText: String
          _tmpText = _stmt.getText(_columnIndexOfText)
          val _tmpMediaUrl: String?
          if (_stmt.isNull(_columnIndexOfMediaUrl)) {
            _tmpMediaUrl = null
          } else {
            _tmpMediaUrl = _stmt.getText(_columnIndexOfMediaUrl)
          }
          val _tmpMediaType: String
          _tmpMediaType = _stmt.getText(_columnIndexOfMediaType)
          val _tmpBackgroundColorHex: String
          _tmpBackgroundColorHex = _stmt.getText(_columnIndexOfBackgroundColorHex)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpIsViewed: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsViewed).toInt()
          _tmpIsViewed = _tmp_1 != 0
          _item =
              StoryEntity(_tmpId,_tmpSenderJid,_tmpSenderName,_tmpText,_tmpMediaUrl,_tmpMediaType,_tmpBackgroundColorHex,_tmpTimestamp,_tmpIsMine,_tmpIsViewed)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getMyStories(): Flow<List<StoryEntity>> {
    val _sql: String = "SELECT * FROM stories WHERE isMine = 1 ORDER BY timestamp DESC"
    return createFlow(__db, false, arrayOf("stories")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderName: Int = getColumnIndexOrThrow(_stmt, "senderName")
        val _columnIndexOfText: Int = getColumnIndexOrThrow(_stmt, "text")
        val _columnIndexOfMediaUrl: Int = getColumnIndexOrThrow(_stmt, "mediaUrl")
        val _columnIndexOfMediaType: Int = getColumnIndexOrThrow(_stmt, "mediaType")
        val _columnIndexOfBackgroundColorHex: Int = getColumnIndexOrThrow(_stmt,
            "backgroundColorHex")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfIsViewed: Int = getColumnIndexOrThrow(_stmt, "isViewed")
        val _result: MutableList<StoryEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: StoryEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderName: String
          _tmpSenderName = _stmt.getText(_columnIndexOfSenderName)
          val _tmpText: String
          _tmpText = _stmt.getText(_columnIndexOfText)
          val _tmpMediaUrl: String?
          if (_stmt.isNull(_columnIndexOfMediaUrl)) {
            _tmpMediaUrl = null
          } else {
            _tmpMediaUrl = _stmt.getText(_columnIndexOfMediaUrl)
          }
          val _tmpMediaType: String
          _tmpMediaType = _stmt.getText(_columnIndexOfMediaType)
          val _tmpBackgroundColorHex: String
          _tmpBackgroundColorHex = _stmt.getText(_columnIndexOfBackgroundColorHex)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpIsViewed: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsViewed).toInt()
          _tmpIsViewed = _tmp_1 != 0
          _item =
              StoryEntity(_tmpId,_tmpSenderJid,_tmpSenderName,_tmpText,_tmpMediaUrl,_tmpMediaType,_tmpBackgroundColorHex,_tmpTimestamp,_tmpIsMine,_tmpIsViewed)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getMyStoryById(storyId: String): StoryEntity? {
    val _sql: String = "SELECT * FROM stories WHERE id = ? AND isMine = 1 LIMIT 1"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, storyId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfSenderJid: Int = getColumnIndexOrThrow(_stmt, "senderJid")
        val _columnIndexOfSenderName: Int = getColumnIndexOrThrow(_stmt, "senderName")
        val _columnIndexOfText: Int = getColumnIndexOrThrow(_stmt, "text")
        val _columnIndexOfMediaUrl: Int = getColumnIndexOrThrow(_stmt, "mediaUrl")
        val _columnIndexOfMediaType: Int = getColumnIndexOrThrow(_stmt, "mediaType")
        val _columnIndexOfBackgroundColorHex: Int = getColumnIndexOrThrow(_stmt,
            "backgroundColorHex")
        val _columnIndexOfTimestamp: Int = getColumnIndexOrThrow(_stmt, "timestamp")
        val _columnIndexOfIsMine: Int = getColumnIndexOrThrow(_stmt, "isMine")
        val _columnIndexOfIsViewed: Int = getColumnIndexOrThrow(_stmt, "isViewed")
        val _result: StoryEntity?
        if (_stmt.step()) {
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpSenderJid: String
          _tmpSenderJid = _stmt.getText(_columnIndexOfSenderJid)
          val _tmpSenderName: String
          _tmpSenderName = _stmt.getText(_columnIndexOfSenderName)
          val _tmpText: String
          _tmpText = _stmt.getText(_columnIndexOfText)
          val _tmpMediaUrl: String?
          if (_stmt.isNull(_columnIndexOfMediaUrl)) {
            _tmpMediaUrl = null
          } else {
            _tmpMediaUrl = _stmt.getText(_columnIndexOfMediaUrl)
          }
          val _tmpMediaType: String
          _tmpMediaType = _stmt.getText(_columnIndexOfMediaType)
          val _tmpBackgroundColorHex: String
          _tmpBackgroundColorHex = _stmt.getText(_columnIndexOfBackgroundColorHex)
          val _tmpTimestamp: Long
          _tmpTimestamp = _stmt.getLong(_columnIndexOfTimestamp)
          val _tmpIsMine: Boolean
          val _tmp: Int
          _tmp = _stmt.getLong(_columnIndexOfIsMine).toInt()
          _tmpIsMine = _tmp != 0
          val _tmpIsViewed: Boolean
          val _tmp_1: Int
          _tmp_1 = _stmt.getLong(_columnIndexOfIsViewed).toInt()
          _tmpIsViewed = _tmp_1 != 0
          _result =
              StoryEntity(_tmpId,_tmpSenderJid,_tmpSenderName,_tmpText,_tmpMediaUrl,_tmpMediaType,_tmpBackgroundColorHex,_tmpTimestamp,_tmpIsMine,_tmpIsViewed)
        } else {
          _result = null
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getViewersForStory(storyId: String): Flow<List<StoryViewerEntity>> {
    val _sql: String = "SELECT * FROM story_viewers WHERE storyId = ? ORDER BY viewedAt DESC"
    return createFlow(__db, false, arrayOf("story_viewers")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, storyId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfStoryId: Int = getColumnIndexOrThrow(_stmt, "storyId")
        val _columnIndexOfViewerJid: Int = getColumnIndexOrThrow(_stmt, "viewerJid")
        val _columnIndexOfViewerName: Int = getColumnIndexOrThrow(_stmt, "viewerName")
        val _columnIndexOfViewedAt: Int = getColumnIndexOrThrow(_stmt, "viewedAt")
        val _result: MutableList<StoryViewerEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: StoryViewerEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpStoryId: String
          _tmpStoryId = _stmt.getText(_columnIndexOfStoryId)
          val _tmpViewerJid: String
          _tmpViewerJid = _stmt.getText(_columnIndexOfViewerJid)
          val _tmpViewerName: String
          _tmpViewerName = _stmt.getText(_columnIndexOfViewerName)
          val _tmpViewedAt: Long
          _tmpViewedAt = _stmt.getLong(_columnIndexOfViewedAt)
          _item = StoryViewerEntity(_tmpId,_tmpStoryId,_tmpViewerJid,_tmpViewerName,_tmpViewedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun getViewersForStoryList(storyId: String): List<StoryViewerEntity> {
    val _sql: String = "SELECT * FROM story_viewers WHERE storyId = ? ORDER BY viewedAt DESC"
    return performSuspending(__db, true, false) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, storyId)
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfStoryId: Int = getColumnIndexOrThrow(_stmt, "storyId")
        val _columnIndexOfViewerJid: Int = getColumnIndexOrThrow(_stmt, "viewerJid")
        val _columnIndexOfViewerName: Int = getColumnIndexOrThrow(_stmt, "viewerName")
        val _columnIndexOfViewedAt: Int = getColumnIndexOrThrow(_stmt, "viewedAt")
        val _result: MutableList<StoryViewerEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: StoryViewerEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpStoryId: String
          _tmpStoryId = _stmt.getText(_columnIndexOfStoryId)
          val _tmpViewerJid: String
          _tmpViewerJid = _stmt.getText(_columnIndexOfViewerJid)
          val _tmpViewerName: String
          _tmpViewerName = _stmt.getText(_columnIndexOfViewerName)
          val _tmpViewedAt: Long
          _tmpViewedAt = _stmt.getLong(_columnIndexOfViewedAt)
          _item = StoryViewerEntity(_tmpId,_tmpStoryId,_tmpViewerJid,_tmpViewerName,_tmpViewedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override fun getAllStoryViewers(): Flow<List<StoryViewerEntity>> {
    val _sql: String = "SELECT * FROM story_viewers ORDER BY viewedAt DESC"
    return createFlow(__db, false, arrayOf("story_viewers")) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        val _columnIndexOfId: Int = getColumnIndexOrThrow(_stmt, "id")
        val _columnIndexOfStoryId: Int = getColumnIndexOrThrow(_stmt, "storyId")
        val _columnIndexOfViewerJid: Int = getColumnIndexOrThrow(_stmt, "viewerJid")
        val _columnIndexOfViewerName: Int = getColumnIndexOrThrow(_stmt, "viewerName")
        val _columnIndexOfViewedAt: Int = getColumnIndexOrThrow(_stmt, "viewedAt")
        val _result: MutableList<StoryViewerEntity> = mutableListOf()
        while (_stmt.step()) {
          val _item: StoryViewerEntity
          val _tmpId: String
          _tmpId = _stmt.getText(_columnIndexOfId)
          val _tmpStoryId: String
          _tmpStoryId = _stmt.getText(_columnIndexOfStoryId)
          val _tmpViewerJid: String
          _tmpViewerJid = _stmt.getText(_columnIndexOfViewerJid)
          val _tmpViewerName: String
          _tmpViewerName = _stmt.getText(_columnIndexOfViewerName)
          val _tmpViewedAt: Long
          _tmpViewedAt = _stmt.getLong(_columnIndexOfViewedAt)
          _item = StoryViewerEntity(_tmpId,_tmpStoryId,_tmpViewerJid,_tmpViewerName,_tmpViewedAt)
          _result.add(_item)
        }
        _result
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun markStoryViewed(storyId: String) {
    val _sql: String = "UPDATE stories SET isViewed = 1 WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, storyId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteStory(storyId: String) {
    val _sql: String = "DELETE FROM stories WHERE id = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, storyId)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteExpiredStories(expiryThreshold: Long) {
    val _sql: String = "DELETE FROM stories WHERE timestamp < ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindLong(_argIndex, expiryThreshold)
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun clearAllStories() {
    val _sql: String = "DELETE FROM stories"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        _stmt.step()
      } finally {
        _stmt.close()
      }
    }
  }

  public override suspend fun deleteViewersForStory(storyId: String) {
    val _sql: String = "DELETE FROM story_viewers WHERE storyId = ?"
    return performSuspending(__db, false, true) { _connection ->
      val _stmt: SQLiteStatement = _connection.prepare(_sql)
      try {
        var _argIndex: Int = 1
        _stmt.bindText(_argIndex, storyId)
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
