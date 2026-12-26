package com.ndregil.inchat.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.ndregil.inchat.data.local.entity.AccountEntity
import com.ndregil.inchat.data.local.entity.ContactEntity
import com.ndregil.inchat.data.local.entity.MessageEntity
import com.ndregil.inchat.data.local.entity.RoomConfigEntity
import com.ndregil.inchat.data.local.entity.RoomEntity
import com.ndregil.inchat.data.model.DeliveryStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY LOWER(jid) ASC")
    fun getAllAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY LOWER(jid) ASC")
    suspend fun getAllAccountsList(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE isActive = 1 ORDER BY lastActiveTime DESC LIMIT 1")
    fun getActiveAccount(): Flow<AccountEntity?>

    @Query("SELECT * FROM accounts WHERE isActive = 1 ORDER BY lastActiveTime DESC LIMIT 1")
    suspend fun getActiveAccountSync(): AccountEntity?

    @Query("SELECT * FROM accounts WHERE isActive = 1 ORDER BY lastActiveTime DESC")
    fun getEnabledAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE isActive = 1 ORDER BY lastActiveTime DESC")
    suspend fun getEnabledAccountsSync(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE LOWER(jid) = LOWER(:jid) LIMIT 1")
    suspend fun getAccountByJidSync(jid: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAccount(account: AccountEntity)

    @Query("UPDATE accounts SET isActive = 0")
    suspend fun clearAllActiveFlags()

    @Query("UPDATE accounts SET isActive = 1, lastActiveTime = :timestamp WHERE LOWER(jid) = LOWER(:jid)")
    suspend fun markAccountActive(jid: String, timestamp: Long)

    @Query("UPDATE accounts SET isActive = :enabled, lastActiveTime = CASE WHEN :enabled = 1 THEN :timestamp ELSE lastActiveTime END WHERE LOWER(jid) = LOWER(:jid)")
    suspend fun setAccountEnabled(jid: String, enabled: Boolean, timestamp: Long = System.currentTimeMillis())

    @Transaction
    suspend fun setActiveAccount(jid: String, timestamp: Long = System.currentTimeMillis()) {
        clearAllActiveFlags()
        markAccountActive(jid, timestamp)
    }

    @Query("DELETE FROM accounts WHERE jid = :jid")
    suspend fun deleteAccount(jid: String)

    @Query("DELETE FROM accounts WHERE LOWER(jid) = LOWER(:jid)")
    suspend fun deleteAccountByJid(jid: String)

    @Query("DELETE FROM accounts")
    suspend fun clearAccounts()
}

@Dao
interface RoomDao {
    @Query("SELECT * FROM rooms ORDER BY lastMessageTime DESC")
    fun getAllRooms(): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms WHERE LOWER(accountJid) = LOWER(:accountJid) ORDER BY lastMessageTime DESC")
    fun getAllRoomsForAccount(accountJid: String): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms ORDER BY lastMessageTime DESC")
    suspend fun getAllRoomsList(): List<RoomEntity>

    @Query("SELECT * FROM rooms WHERE LOWER(accountJid) = LOWER(:accountJid) ORDER BY lastMessageTime DESC")
    suspend fun getAllRoomsListForAccount(accountJid: String): List<RoomEntity>

    @Query("SELECT * FROM rooms WHERE isBookmarked = 1 ORDER BY lastMessageTime DESC")
    fun getSavedRooms(): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms WHERE LOWER(accountJid) = LOWER(:accountJid) AND isBookmarked = 1 ORDER BY lastMessageTime DESC")
    fun getSavedRoomsForAccount(accountJid: String): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms WHERE LOWER(jid) = LOWER(:roomJid) LIMIT 1")
    suspend fun getRoomByJid(roomJid: String): RoomEntity?

    @Query("SELECT * FROM rooms WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid) LIMIT 1")
    suspend fun getRoomByJidForAccount(accountJid: String, roomJid: String): RoomEntity?

    @Query("SELECT * FROM rooms WHERE LOWER(jid) = LOWER(:roomJid) LIMIT 1")
    fun observeRoomByJid(roomJid: String): Flow<RoomEntity?>

    @Query("SELECT * FROM rooms WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid) LIMIT 1")
    fun observeRoomByJidForAccount(accountJid: String, roomJid: String): Flow<RoomEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateRoom(room: RoomEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRooms(rooms: List<RoomEntity>)

    @Query("UPDATE rooms SET isBookmarked = :isBookmarked WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateBookmark(roomJid: String, isBookmarked: Boolean)

    @Query("UPDATE rooms SET isBookmarked = :isBookmarked WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateBookmarkForAccount(accountJid: String, roomJid: String, isBookmarked: Boolean)

    @Query("UPDATE rooms SET unreadCount = 0 WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun markRoomAsRead(roomJid: String)

    @Query("UPDATE rooms SET unreadCount = 0 WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun markRoomAsReadForAccount(accountJid: String, roomJid: String)

    @Query("UPDATE rooms SET unreadCount = 0 WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun resetUnreadCount(roomJid: String)

    @Query("UPDATE rooms SET unreadCount = 0 WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun resetUnreadCountForAccount(accountJid: String, roomJid: String)

    @Query("UPDATE rooms SET topic = :newTopic WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateTopic(roomJid: String, newTopic: String)

    @Query("UPDATE rooms SET topic = :newTopic WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateTopicForAccount(accountJid: String, roomJid: String, newTopic: String)

    @Query("UPDATE rooms SET name = :name WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateRoomName(roomJid: String, name: String)

    @Query("UPDATE rooms SET name = :name WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateRoomNameForAccount(accountJid: String, roomJid: String, name: String)

    @Query("UPDATE rooms SET isJoined = :isJoined WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateJoinStatus(roomJid: String, isJoined: Boolean)

    @Query("UPDATE rooms SET isJoined = :isJoined WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateJoinStatusForAccount(accountJid: String, roomJid: String, isJoined: Boolean)

    @Query("UPDATE rooms SET isJoined = 0 WHERE isGroupChat = 1")
    suspend fun resetGroupJoined()

    @Query("UPDATE rooms SET isJoined = 0 WHERE LOWER(accountJid) = LOWER(:accountJid) AND isGroupChat = 1")
    suspend fun resetGroupJoinedForAccount(accountJid: String)

    @Query("UPDATE rooms SET isGroupChat = :isGroupChat WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateGroupChatStatus(roomJid: String, isGroupChat: Boolean)

    @Query("UPDATE rooms SET isGroupChat = :isGroupChat WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateGroupChatStatusForAccount(accountJid: String, roomJid: String, isGroupChat: Boolean)

    @Query("UPDATE rooms SET isAutoJoin = :isAutoJoin WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateAutoJoin(roomJid: String, isAutoJoin: Boolean)

    @Query("UPDATE rooms SET isAutoJoin = :isAutoJoin WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateAutoJoinForAccount(accountJid: String, roomJid: String, isAutoJoin: Boolean)

    @Query("UPDATE rooms SET password = :password WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun updatePassword(roomJid: String, password: String?)

    @Query("UPDATE rooms SET password = :password WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun updatePasswordForAccount(accountJid: String, roomJid: String, password: String?)

    @Query("UPDATE rooms SET myNickname = :nickname WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateNickname(roomJid: String, nickname: String)

    @Query("UPDATE rooms SET myNickname = :nickname WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateNicknameForAccount(accountJid: String, roomJid: String, nickname: String)

    @Query("UPDATE rooms SET bubbleTheme = :bubbleTheme, wallpaperStyle = :wallpaperStyle WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateThemeAndWallpaper(roomJid: String, bubbleTheme: String, wallpaperStyle: String)

    @Query("UPDATE rooms SET bubbleTheme = :bubbleTheme, wallpaperStyle = :wallpaperStyle WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateThemeAndWallpaperForAccount(accountJid: String, roomJid: String, bubbleTheme: String, wallpaperStyle: String)

    @Query("UPDATE rooms SET colorHex = :colorHex WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateColor(roomJid: String, colorHex: String)

    @Query("UPDATE rooms SET colorHex = :colorHex WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateColorForAccount(accountJid: String, roomJid: String, colorHex: String)

    @Query("UPDATE rooms SET myRole = :role, myAffiliation = :affiliation WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateOccupantRoleAndAffiliation(roomJid: String, role: com.ndregil.inchat.data.model.OccupantRole, affiliation: com.ndregil.inchat.data.model.OccupantAffiliation)

    @Query("UPDATE rooms SET myRole = :role, myAffiliation = :affiliation WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateOccupantRoleAndAffiliationForAccount(accountJid: String, roomJid: String, role: com.ndregil.inchat.data.model.OccupantRole, affiliation: com.ndregil.inchat.data.model.OccupantAffiliation)

    @Query("UPDATE rooms SET occupantCount = :count WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateOccupantCount(roomJid: String, count: Int)

    @Query("UPDATE rooms SET occupantCount = :count WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateOccupantCountForAccount(accountJid: String, roomJid: String, count: Int)

    @Query("UPDATE rooms SET lastMessageText = :text, lastMessageTime = :time, unreadCount = unreadCount + :unreadIncrement WHERE LOWER(jid) = LOWER(:roomJid) AND (:time >= lastMessageTime OR lastMessageTime IS NULL OR lastMessageTime = 0)")
    suspend fun updateLastMessage(roomJid: String, text: String, time: Long, unreadIncrement: Int): Int

    @Query("UPDATE rooms SET lastMessageText = :text, lastMessageTime = :time, unreadCount = unreadCount + :unreadIncrement WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid) AND (:time >= lastMessageTime OR lastMessageTime IS NULL OR lastMessageTime = 0)")
    suspend fun updateLastMessageForAccount(accountJid: String, roomJid: String, text: String, time: Long, unreadIncrement: Int): Int

    @Query("UPDATE rooms SET unreadCount = unreadCount + :unreadIncrement WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun incrementUnreadCount(roomJid: String, unreadIncrement: Int)

    @Query("UPDATE rooms SET unreadCount = unreadCount + :unreadIncrement WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun incrementUnreadCountForAccount(accountJid: String, roomJid: String, unreadIncrement: Int)

    @Query("UPDATE rooms SET unreadCount = :unreadCount WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun setUnreadCount(roomJid: String, unreadCount: Int)

    @Query("UPDATE rooms SET unreadCount = :unreadCount WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun setUnreadCountForAccount(accountJid: String, roomJid: String, unreadCount: Int)

    @Query("UPDATE rooms SET lastMessageText = :text, lastMessageTime = :time WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateLastMessagePreviewOnly(roomJid: String, text: String, time: Long)

    @Query("UPDATE rooms SET lastMessageText = :text, lastMessageTime = :time WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun updateLastMessagePreviewOnlyForAccount(accountJid: String, roomJid: String, text: String, time: Long)

    @Query("DELETE FROM rooms WHERE LOWER(jid) = LOWER(:roomJid)")
    suspend fun deleteRoom(roomJid: String)

    @Query("DELETE FROM rooms WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:roomJid)")
    suspend fun deleteRoomForAccount(accountJid: String, roomJid: String)

    @Query("DELETE FROM rooms")
    suspend fun clearAllRooms()

    @Query("DELETE FROM rooms WHERE LOWER(accountJid) = LOWER(:accountJid)")
    suspend fun clearRoomsForAccount(accountJid: String)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) ORDER BY timestamp ASC")
    fun getMessagesForRoom(roomJid: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) ORDER BY timestamp ASC")
    fun getMessagesForRoomForAccount(accountJid: String, roomJid: String): Flow<List<MessageEntity>>

    @Query("""
        SELECT * FROM messages 
        WHERE LOWER(roomJid) = LOWER(:roomJid) 
          AND timestamp >= COALESCE(
            (
              SELECT MIN(timestamp) FROM (
                SELECT timestamp FROM messages 
                WHERE LOWER(roomJid) = LOWER(:roomJid) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE') 
                ORDER BY timestamp DESC LIMIT :limit
              )
            ),
            (
              SELECT MIN(timestamp) FROM (
                SELECT timestamp FROM messages 
                WHERE LOWER(roomJid) = LOWER(:roomJid) 
                ORDER BY timestamp DESC LIMIT :limit
              )
            ),
            0
          )
        ORDER BY timestamp ASC
    """)
    fun getRecentMessagesForRoom(roomJid: String, limit: Int = 30): Flow<List<MessageEntity>>

    @Query("""
        SELECT * FROM messages 
        WHERE LOWER(accountJid) = LOWER(:accountJid)
          AND LOWER(roomJid) = LOWER(:roomJid) 
          AND timestamp >= COALESCE(
            (
              SELECT MIN(timestamp) FROM (
                SELECT timestamp FROM messages 
                WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE') 
                ORDER BY timestamp DESC LIMIT :limit
              )
            ),
            (
              SELECT MIN(timestamp) FROM (
                SELECT timestamp FROM messages 
                WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) 
                ORDER BY timestamp DESC LIMIT :limit
              )
            ),
            0
          )
        ORDER BY timestamp ASC
    """)
    fun getRecentMessagesForRoomForAccount(accountJid: String, roomJid: String, limit: Int = 30): Flow<List<MessageEntity>>

    @Query("""
        SELECT * FROM (
            SELECT * FROM messages
            WHERE LOWER(roomJid) = LOWER(:roomJid) AND messageType = 'WHISPER'
            ORDER BY timestamp DESC LIMIT :limit
        )
        ORDER BY timestamp ASC
    """)
    fun getRecentWhisperMessagesForRoom(roomJid: String, limit: Int = 60): Flow<List<MessageEntity>>

    @Query("""
        SELECT * FROM (
            SELECT * FROM messages
            WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND messageType = 'WHISPER'
            ORDER BY timestamp DESC LIMIT :limit
        )
        ORDER BY timestamp ASC
    """)
    fun getRecentWhisperMessagesForRoomForAccount(accountJid: String, roomJid: String, limit: Int = 60): Flow<List<MessageEntity>>

    @Query("SELECT MIN(timestamp) FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE')")
    suspend fun getEarliestMessageTimestamp(roomJid: String): Long?

    @Query("SELECT MIN(timestamp) FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE')")
    suspend fun getEarliestMessageTimestampForAccount(accountJid: String, roomJid: String): Long?

    @Query("SELECT * FROM messages ORDER BY timestamp ASC")
    suspend fun getAllMessagesList(): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) ORDER BY timestamp ASC")
    suspend fun getAllMessagesListForAccount(accountJid: String): List<MessageEntity>

    @Query("SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentMessages(roomJid: String, limit: Int = 100): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentMessagesForAccount(accountJid: String, roomJid: String, limit: Int = 100): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND body LIKE '%' || :query || '%' ORDER BY timestamp ASC")
    fun searchMessages(roomJid: String, query: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND body LIKE '%' || :query || '%' ORDER BY timestamp ASC")
    fun searchMessagesForAccount(accountJid: String, roomJid: String, query: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE id = :id")
    fun getMessageById(id: String): Flow<MessageEntity?>

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND id = :id LIMIT 1")
    fun getMessageByIdForAccount(accountJid: String, id: String): Flow<MessageEntity?>

    @Query("SELECT * FROM messages WHERE id = :id")
    suspend fun getMessageByIdSync(id: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND id = :id LIMIT 1")
    suspend fun getMessageByIdSyncForAccount(accountJid: String, id: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND serverMsgId = :serverMsgId LIMIT 1")
    suspend fun getMessageByServerIdSync(roomJid: String, serverMsgId: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND serverMsgId = :serverMsgId LIMIT 1")
    suspend fun getMessageByServerIdSyncForAccount(accountJid: String, roomJid: String, serverMsgId: String): MessageEntity?

    @Query("SELECT serverMsgId FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND serverMsgId IS NOT NULL AND serverMsgId IN (:ids)")
    suspend fun getExistingServerIdsChunk(roomJid: String, ids: List<String>): List<String>

    @Query("SELECT serverMsgId FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND serverMsgId IS NOT NULL AND serverMsgId IN (:ids)")
    suspend fun getExistingServerIdsChunkForAccount(accountJid: String, roomJid: String, ids: List<String>): List<String>

    suspend fun getExistingServerIds(roomJid: String, ids: List<String>): List<String> {
        val distinctIds = ids.filter { it.isNotBlank() }.distinct()
        if (distinctIds.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        for (chunk in distinctIds.chunked(500)) {
            result.addAll(getExistingServerIdsChunk(roomJid, chunk))
        }
        return result
    }

    suspend fun getExistingServerIdsForAccount(accountJid: String, roomJid: String, ids: List<String>): List<String> {
        val distinctIds = ids.filter { it.isNotBlank() }.distinct()
        if (distinctIds.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        for (chunk in distinctIds.chunked(500)) {
            result.addAll(getExistingServerIdsChunkForAccount(accountJid, roomJid, chunk))
        }
        return result
    }

    @Query("SELECT id FROM messages WHERE id IN (:ids)")
    suspend fun getExistingIdsChunk(ids: List<String>): List<String>

    @Query("SELECT id FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND id IN (:ids)")
    suspend fun getExistingIdsChunkForAccount(accountJid: String, ids: List<String>): List<String>

    suspend fun getExistingIds(ids: List<String>): List<String> {
        val distinctIds = ids.filter { it.isNotBlank() }.distinct()
        if (distinctIds.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        for (chunk in distinctIds.chunked(500)) {
            result.addAll(getExistingIdsChunk(chunk))
        }
        return result
    }

    suspend fun getExistingIdsForAccount(accountJid: String, ids: List<String>): List<String> {
        val distinctIds = ids.filter { it.isNotBlank() }.distinct()
        if (distinctIds.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        for (chunk in distinctIds.chunked(500)) {
            result.addAll(getExistingIdsChunkForAccount(accountJid, chunk))
        }
        return result
    }

    @Query("SELECT COUNT(*) FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid)")
    fun getMessageCount(roomJid: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid)")
    fun getMessageCountForAccount(accountJid: String, roomJid: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun getMessageCountSync(roomJid: String): Int

    @Query("SELECT COUNT(*) FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun getMessageCountSyncForAccount(accountJid: String, roomJid: String): Int

    @Query("SELECT COUNT(*) FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION')")
    suspend fun getNonSystemMessageCountSync(roomJid: String): Int

    @Query("SELECT COUNT(*) FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION')")
    suspend fun getNonSystemMessageCountSyncForAccount(accountJid: String, roomJid: String): Int

    @Query("SELECT COUNT(*) FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND isMine = 0 AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION', 'CALL_SIGNALLING')")
    suspend fun getNonSystemIncomingMessageCountSync(roomJid: String): Int

    @Query("SELECT COUNT(*) FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND isMine = 0 AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION', 'CALL_SIGNALLING')")
    suspend fun getNonSystemIncomingMessageCountSyncForAccount(accountJid: String, roomJid: String): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessage(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessageIfAbsent(message: MessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<MessageEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(messages: List<MessageEntity>)

    @Query("SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND (body = :body OR translatedBody = :body) AND isMine = :isMine ORDER BY timestamp DESC LIMIT 1")
    suspend fun findRecentMessage(roomJid: String, body: String, isMine: Boolean): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND (body = :body OR translatedBody = :body) AND isMine = :isMine ORDER BY timestamp DESC LIMIT 1")
    suspend fun findRecentMessageForAccount(accountJid: String, roomJid: String, body: String, isMine: Boolean): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND isMine = 1 AND (body = :text OR translatedBody = :text) ORDER BY timestamp DESC LIMIT 1")
    suspend fun findRecentOutgoingMessage(roomJid: String, text: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND isMine = 1 AND (body = :text OR translatedBody = :text) ORDER BY timestamp DESC LIMIT 1")
    suspend fun findRecentOutgoingMessageForAccount(accountJid: String, roomJid: String, text: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND isMine = 1 AND fileUrl = :fileUrl ORDER BY timestamp DESC LIMIT 1")
    suspend fun findRecentOutgoingByFileUrl(roomJid: String, fileUrl: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND isMine = 1 AND fileUrl = :fileUrl ORDER BY timestamp DESC LIMIT 1")
    suspend fun findRecentOutgoingByFileUrlForAccount(accountJid: String, roomJid: String, fileUrl: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND isMine = 1 ORDER BY timestamp DESC LIMIT 1")
    suspend fun findLatestMineMessage(roomJid: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND isMine = 1 ORDER BY timestamp DESC LIMIT 1")
    suspend fun findLatestMineMessageForAccount(accountJid: String, roomJid: String): MessageEntity?

    @Query(
        """
        SELECT * FROM messages
        WHERE LOWER(roomJid) = LOWER(:roomJid)
          AND id LIKE 'fcm_%'
          AND isMine = 0
          AND body = :body
          AND ABS(timestamp - :timestamp) < :windowMs
        ORDER BY ABS(timestamp - :timestamp) ASC
        LIMIT 1
        """
    )
    suspend fun findFcmPlaceholderMessage(
        roomJid: String,
        body: String,
        timestamp: Long,
        windowMs: Long = 60_000L
    ): MessageEntity?

    @Query(
        """
        SELECT * FROM messages
        WHERE LOWER(accountJid) = LOWER(:accountJid)
          AND LOWER(roomJid) = LOWER(:roomJid)
          AND id LIKE 'fcm_%'
          AND isMine = 0
          AND body = :body
          AND ABS(timestamp - :timestamp) < :windowMs
        ORDER BY ABS(timestamp - :timestamp) ASC
        LIMIT 1
        """
    )
    suspend fun findFcmPlaceholderMessageForAccount(
        accountJid: String,
        roomJid: String,
        body: String,
        timestamp: Long,
        windowMs: Long = 60_000L
    ): MessageEntity?

    @Query("UPDATE messages SET id = :newId, serverMsgId = :serverMsgId WHERE id = :oldId")
    suspend fun upgradeFcmMessageIds(oldId: String, newId: String, serverMsgId: String?)

    @Query("UPDATE messages SET id = :newId, serverMsgId = :serverMsgId WHERE LOWER(accountJid) = LOWER(:accountJid) AND id = :oldId")
    suspend fun upgradeFcmMessageIdsForAccount(accountJid: String, oldId: String, newId: String, serverMsgId: String?)

    @Query("""
        UPDATE messages SET status = :status
        WHERE id = :id
          AND NOT (
            (:status = 'DELIVERED' AND status = 'READ') OR
            (:status = 'SENT' AND status IN ('DELIVERED', 'READ'))
          )
    """)
    suspend fun updateMessageStatus(id: String, status: DeliveryStatus)

    @Query("""
        UPDATE messages SET status = :status
        WHERE LOWER(accountJid) = LOWER(:accountJid)
          AND id = :id
          AND NOT (
            (:status = 'DELIVERED' AND status = 'READ') OR
            (:status = 'SENT' AND status IN ('DELIVERED', 'READ'))
          )
    """)
    suspend fun updateMessageStatusForAccount(accountJid: String, id: String, status: DeliveryStatus)

    @Query("""
        UPDATE messages SET status = :status
        WHERE LOWER(roomJid) = LOWER(:roomJid)
          AND id = :id
          AND isMine = 1
          AND NOT (
            (:status = 'DELIVERED' AND status = 'READ') OR
            (:status = 'SENT' AND status IN ('DELIVERED', 'READ'))
          )
    """)
    suspend fun updateMineMessageStatusForRoom(roomJid: String, id: String, status: DeliveryStatus)

    @Query("""
        UPDATE messages SET status = :status
        WHERE LOWER(accountJid) = LOWER(:accountJid)
          AND LOWER(roomJid) = LOWER(:roomJid)
          AND id = :id
          AND isMine = 1
          AND NOT (
            (:status = 'DELIVERED' AND status = 'READ') OR
            (:status = 'SENT' AND status IN ('DELIVERED', 'READ'))
          )
    """)
    suspend fun updateMineMessageStatusForRoomForAccount(accountJid: String, roomJid: String, id: String, status: DeliveryStatus)

    @Query("UPDATE messages SET status = :status WHERE id = :id AND status = 'SENDING'")
    suspend fun updateMessageStatusIfSending(id: String, status: DeliveryStatus)

    @Query("UPDATE messages SET status = :status WHERE LOWER(accountJid) = LOWER(:accountJid) AND id = :id AND status = 'SENDING'")
    suspend fun updateMessageStatusIfSendingForAccount(accountJid: String, id: String, status: DeliveryStatus)

    @Query("UPDATE messages SET serverMsgId = :serverMsgId WHERE id = :id AND (serverMsgId IS NULL OR serverMsgId = '')")
    suspend fun updateServerMsgIdIfAbsent(id: String, serverMsgId: String)

    @Query("UPDATE messages SET serverMsgId = :serverMsgId WHERE LOWER(accountJid) = LOWER(:accountJid) AND id = :id AND (serverMsgId IS NULL OR serverMsgId = '')")
    suspend fun updateServerMsgIdIfAbsentForAccount(accountJid: String, id: String, serverMsgId: String)

    @Query("UPDATE messages SET status = :status, isEncrypted = :isEncrypted WHERE id = :id")
    suspend fun updateMessageStatusAndEncrypted(id: String, status: DeliveryStatus, isEncrypted: Boolean)

    @Query("UPDATE messages SET status = :status, isEncrypted = :isEncrypted WHERE LOWER(accountJid) = LOWER(:accountJid) AND id = :id")
    suspend fun updateMessageStatusAndEncryptedForAccount(accountJid: String, id: String, status: DeliveryStatus, isEncrypted: Boolean)

    @Query("UPDATE messages SET status = :status, isEncrypted = :isEncrypted, body = :body WHERE id = :id")
    suspend fun updateMessageFailure(id: String, status: DeliveryStatus, isEncrypted: Boolean, body: String)

    @Query("UPDATE messages SET status = :status, isEncrypted = :isEncrypted, body = :body WHERE LOWER(accountJid) = LOWER(:accountJid) AND id = :id")
    suspend fun updateMessageFailureForAccount(accountJid: String, id: String, status: DeliveryStatus, isEncrypted: Boolean, body: String)

    @Query("SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND (id = :idOrServerId OR serverMsgId = :idOrServerId) LIMIT 1")
    suspend fun getMessageByAnyIdSync(roomJid: String, idOrServerId: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND (id = :idOrServerId OR serverMsgId = :idOrServerId) LIMIT 1")
    suspend fun getMessageByAnyIdSyncForAccount(accountJid: String, roomJid: String, idOrServerId: String): MessageEntity?

    @Query("UPDATE messages SET body = :newBody, translatedBody = NULL, translationLanguage = NULL, isEdited = 1, editedAt = :editedAt WHERE LOWER(roomJid) = LOWER(:roomJid) AND id = :targetId")
    suspend fun updateMessageEditedBody(roomJid: String, targetId: String, newBody: String, editedAt: Long)

    @Query("UPDATE messages SET body = :newBody, translatedBody = NULL, translationLanguage = NULL, isEdited = 1, editedAt = :editedAt WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND id = :targetId")
    suspend fun updateMessageEditedBodyForAccount(accountJid: String, roomJid: String, targetId: String, newBody: String, editedAt: Long)

    @Query("UPDATE messages SET translatedBody = :translatedBody, translationLanguage = :language WHERE id = :id")
    suspend fun updateMessageTranslation(id: String, translatedBody: String, language: String)

    @Query("UPDATE messages SET translatedBody = :translatedBody, translationLanguage = :language WHERE LOWER(accountJid) = LOWER(:accountJid) AND id = :id")
    suspend fun updateMessageTranslationForAccount(accountJid: String, id: String, translatedBody: String, language: String)

    @Query("UPDATE messages SET status = :status WHERE LOWER(roomJid) = LOWER(:roomJid) AND isMine = 1 AND status != :status")
    suspend fun updateMineMessagesStatusForRoom(roomJid: String, status: DeliveryStatus)

    @Query("UPDATE messages SET status = :status WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND isMine = 1 AND status != :status")
    suspend fun updateMineMessagesStatusForRoomForAccount(accountJid: String, roomJid: String, status: DeliveryStatus)

    @Query("SELECT MAX(timestamp) FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE')")
    suspend fun getLatestMessageTimestamp(roomJid: String): Long?

    @Query("SELECT MAX(timestamp) FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE')")
    suspend fun getLatestMessageTimestampForAccount(accountJid: String, roomJid: String): Long?

    @Query("SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND isMine = 0 AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION') ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestIncomingMessageSync(roomJid: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND isMine = 0 AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION') ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestIncomingMessageSyncForAccount(accountJid: String, roomJid: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestAnyMessageSync(roomJid: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestAnyMessageSyncForAccount(accountJid: String, roomJid: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'CALL_SIGNALLING') ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestNonPresenceMessageSync(roomJid: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'CALL_SIGNALLING') ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestNonPresenceMessageSyncForAccount(accountJid: String, roomJid: String): MessageEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND body = :body AND messageType IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS'))")
    suspend fun isBodyFromPresenceMessageSync(roomJid: String, body: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND body = :body AND messageType IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS'))")
    suspend fun isBodyFromPresenceMessageSyncForAccount(accountJid: String, roomJid: String, body: String): Boolean

    @Query("SELECT MAX(timestamp) FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION', 'CALL_SIGNALLING')")
    suspend fun getLatestNonSystemAnyTimestampSync(roomJid: String): Long?

    @Query("SELECT MAX(timestamp) FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND messageType NOT IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION', 'CALL_SIGNALLING')")
    suspend fun getLatestNonSystemAnyTimestampSyncForAccount(accountJid: String, roomJid: String): Long?

    @Query("SELECT COUNT(*) FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND isMine = 0 AND timestamp > :afterTimestamp AND messageType IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION', 'CALL_SIGNALLING')")
    suspend fun getSystemOrPresenceCountAfterSync(roomJid: String, afterTimestamp: Long): Int

    @Query("SELECT COUNT(*) FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND isMine = 0 AND timestamp > :afterTimestamp AND messageType IN ('SYSTEM_JOIN', 'SYSTEM_LEAVE', 'SYSTEM_STATUS', 'SYSTEM_TOPIC', 'MODERATION', 'CALL_SIGNALLING')")
    suspend fun getSystemOrPresenceCountAfterSyncForAccount(accountJid: String, roomJid: String, afterTimestamp: Long): Int

    @Query("SELECT MIN(timestamp) FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid) AND messageType = 'OMEMO_DECRYPT_FAILED' AND timestamp >= :minTimestamp")
    suspend fun getEarliestOmemoDecryptFailedTimestamp(roomJid: String, minTimestamp: Long): Long?

    @Query("SELECT MIN(timestamp) FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) AND messageType = 'OMEMO_DECRYPT_FAILED' AND timestamp >= :minTimestamp")
    suspend fun getEarliestOmemoDecryptFailedTimestampForAccount(accountJid: String, roomJid: String, minTimestamp: Long): Long?

    @Query("""
        SELECT DISTINCT roomJid FROM messages
        WHERE LTRIM(body) LIKE '[FEED_COMMENT]%'
           OR LTRIM(body) LIKE '[FEED_LIKE]%'
           OR LTRIM(body) LIKE '[FEED_COMMENT_LIKE]%'
           OR LTRIM(body) LIKE '[STORY_UPDATE]%'
           OR LTRIM(body) LIKE '[STORY_VIEWED]%'
    """)
    suspend fun getRoomJidsWithInternalControlMessages(): List<String>

    @Query("""
        SELECT DISTINCT roomJid FROM messages
        WHERE LOWER(accountJid) = LOWER(:accountJid)
          AND (
               LTRIM(body) LIKE '[FEED_COMMENT]%'
            OR LTRIM(body) LIKE '[FEED_LIKE]%'
            OR LTRIM(body) LIKE '[FEED_COMMENT_LIKE]%'
            OR LTRIM(body) LIKE '[STORY_UPDATE]%'
            OR LTRIM(body) LIKE '[STORY_VIEWED]%'
          )
    """)
    suspend fun getRoomJidsWithInternalControlMessagesForAccount(accountJid: String): List<String>

    @Query("""
        DELETE FROM messages
        WHERE LTRIM(body) LIKE '[FEED_COMMENT]%'
           OR LTRIM(body) LIKE '[FEED_LIKE]%'
           OR LTRIM(body) LIKE '[FEED_COMMENT_LIKE]%'
           OR LTRIM(body) LIKE '[STORY_UPDATE]%'
           OR LTRIM(body) LIKE '[STORY_VIEWED]%'
    """)
    suspend fun deleteInternalControlMessages(): Int

    @Query("""
        DELETE FROM messages
        WHERE LOWER(accountJid) = LOWER(:accountJid)
          AND (
               LTRIM(body) LIKE '[FEED_COMMENT]%'
            OR LTRIM(body) LIKE '[FEED_LIKE]%'
            OR LTRIM(body) LIKE '[FEED_COMMENT_LIKE]%'
            OR LTRIM(body) LIKE '[STORY_UPDATE]%'
            OR LTRIM(body) LIKE '[STORY_VIEWED]%'
          )
    """)
    suspend fun deleteInternalControlMessagesForAccount(accountJid: String): Int

    @Query("DELETE FROM messages WHERE id = :id")
    suspend fun deleteMessage(id: String)

    @Query("DELETE FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND id = :id")
    suspend fun deleteMessageForAccount(accountJid: String, id: String)

    @Query("DELETE FROM messages WHERE LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun clearRoomMessages(roomJid: String)

    @Query("DELETE FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun clearRoomMessagesForAccount(accountJid: String, roomJid: String)

    @Query("DELETE FROM messages")
    suspend fun clearAllMessages()

    @Query("DELETE FROM messages WHERE LOWER(accountJid) = LOWER(:accountJid)")
    suspend fun clearMessagesForAccount(accountJid: String)
}

typealias ChatMessageDao = MessageDao

@Dao
interface RoomConfigDao {
    @Query("SELECT * FROM room_configs ORDER BY roomName ASC")
    fun getAllRoomConfigs(): Flow<List<RoomConfigEntity>>

    @Query("SELECT * FROM room_configs WHERE LOWER(accountJid) = LOWER(:accountJid) ORDER BY roomName ASC")
    fun getAllRoomConfigsForAccount(accountJid: String): Flow<List<RoomConfigEntity>>

    @Query("SELECT * FROM room_configs ORDER BY roomName ASC")
    suspend fun getAllRoomConfigsList(): List<RoomConfigEntity>

    @Query("SELECT * FROM room_configs WHERE LOWER(accountJid) = LOWER(:accountJid) ORDER BY roomName ASC")
    suspend fun getAllRoomConfigsListForAccount(accountJid: String): List<RoomConfigEntity>

    @Query("SELECT * FROM room_configs WHERE isAutoJoin = 1")
    fun getAutoJoinRoomConfigs(): Flow<List<RoomConfigEntity>>

    @Query("SELECT * FROM room_configs WHERE LOWER(accountJid) = LOWER(:accountJid) AND isAutoJoin = 1")
    fun getAutoJoinRoomConfigsForAccount(accountJid: String): Flow<List<RoomConfigEntity>>

    @Query("SELECT * FROM room_configs WHERE isAutoJoin = 1")
    suspend fun getAutoJoinRoomConfigsList(): List<RoomConfigEntity>

    @Query("SELECT * FROM room_configs WHERE LOWER(accountJid) = LOWER(:accountJid) AND isAutoJoin = 1")
    suspend fun getAutoJoinRoomConfigsListForAccount(accountJid: String): List<RoomConfigEntity>

    @Query("SELECT * FROM room_configs WHERE LOWER(roomJid) = LOWER(:roomJid) LIMIT 1")
    fun getRoomConfig(roomJid: String): Flow<RoomConfigEntity?>

    @Query("SELECT * FROM room_configs WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) LIMIT 1")
    fun getRoomConfigForAccount(accountJid: String, roomJid: String): Flow<RoomConfigEntity?>

    @Query("SELECT * FROM room_configs WHERE LOWER(roomJid) = LOWER(:roomJid) LIMIT 1")
    suspend fun getRoomConfigSync(roomJid: String): RoomConfigEntity?

    @Query("SELECT * FROM room_configs WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid) LIMIT 1")
    suspend fun getRoomConfigSyncForAccount(accountJid: String, roomJid: String): RoomConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateConfig(config: RoomConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateConfigs(configs: List<RoomConfigEntity>)

    @Query("UPDATE room_configs SET isGroupChat = :isGroupChat WHERE LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateGroupChatStatus(roomJid: String, isGroupChat: Boolean)

    @Query("UPDATE room_configs SET isGroupChat = :isGroupChat WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateGroupChatStatusForAccount(accountJid: String, roomJid: String, isGroupChat: Boolean)

    @Query("UPDATE room_configs SET isAutoJoin = :isAutoJoin WHERE LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateAutoJoin(roomJid: String, isAutoJoin: Boolean)

    @Query("UPDATE room_configs SET isAutoJoin = :isAutoJoin WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateAutoJoinForAccount(accountJid: String, roomJid: String, isAutoJoin: Boolean)

    @Query("UPDATE room_configs SET nickname = :nickname WHERE LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateNickname(roomJid: String, nickname: String)

    @Query("UPDATE room_configs SET nickname = :nickname WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateNicknameForAccount(accountJid: String, roomJid: String, nickname: String)

    @Query("UPDATE room_configs SET password = :password WHERE LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updatePassword(roomJid: String, password: String?)

    @Query("UPDATE room_configs SET password = :password WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updatePasswordForAccount(accountJid: String, roomJid: String, password: String?)

    @Query("UPDATE room_configs SET subject = :subject WHERE LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateSubject(roomJid: String, subject: String)

    @Query("UPDATE room_configs SET subject = :subject WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateSubjectForAccount(accountJid: String, roomJid: String, subject: String)

    @Query("UPDATE room_configs SET notificationsEnabled = :enabled WHERE LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateNotifications(roomJid: String, enabled: Boolean)

    @Query("UPDATE room_configs SET notificationsEnabled = :enabled WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateNotificationsForAccount(accountJid: String, roomJid: String, enabled: Boolean)

    @Query("UPDATE room_configs SET isBookmarked = :isBookmarked WHERE LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateBookmark(roomJid: String, isBookmarked: Boolean)

    @Query("UPDATE room_configs SET isBookmarked = :isBookmarked WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateBookmarkForAccount(accountJid: String, roomJid: String, isBookmarked: Boolean)

    @Query("UPDATE room_configs SET lastJoinedAt = :time WHERE LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateLastJoinedAt(roomJid: String, time: Long)

    @Query("UPDATE room_configs SET lastJoinedAt = :time WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateLastJoinedAtForAccount(accountJid: String, roomJid: String, time: Long)

    @Query("UPDATE room_configs SET bubbleTheme = :bubbleTheme, wallpaperStyle = :wallpaperStyle WHERE LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateThemeAndWallpaper(roomJid: String, bubbleTheme: String, wallpaperStyle: String)

    @Query("UPDATE room_configs SET bubbleTheme = :bubbleTheme, wallpaperStyle = :wallpaperStyle WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateThemeAndWallpaperForAccount(accountJid: String, roomJid: String, bubbleTheme: String, wallpaperStyle: String)

    @Query("UPDATE room_configs SET colorHex = :colorHex WHERE LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateColor(roomJid: String, colorHex: String)

    @Query("UPDATE room_configs SET colorHex = :colorHex WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun updateColorForAccount(accountJid: String, roomJid: String, colorHex: String)

    @Query("DELETE FROM room_configs WHERE LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun deleteConfig(roomJid: String)

    @Query("DELETE FROM room_configs WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(roomJid) = LOWER(:roomJid)")
    suspend fun deleteConfigForAccount(accountJid: String, roomJid: String)

    @Query("DELETE FROM room_configs")
    suspend fun clearAllConfigs()

    @Query("DELETE FROM room_configs WHERE LOWER(accountJid) = LOWER(:accountJid)")
    suspend fun clearConfigsForAccount(accountJid: String)
}

@Dao
interface ContactDao {
    @Query("SELECT * FROM contacts ORDER BY name ASC")
    fun getAllContacts(): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts WHERE LOWER(accountJid) = LOWER(:accountJid) ORDER BY name ASC")
    fun getAllContactsForAccount(accountJid: String): Flow<List<ContactEntity>>

    @Query("SELECT * FROM contacts ORDER BY name ASC")
    suspend fun getAllContactsList(): List<ContactEntity>

    @Query("SELECT * FROM contacts WHERE LOWER(accountJid) = LOWER(:accountJid) ORDER BY name ASC")
    suspend fun getAllContactsListForAccount(accountJid: String): List<ContactEntity>

    @Query("SELECT * FROM contacts WHERE jid = :jid")
    suspend fun getContactByJid(jid: String): ContactEntity?

    @Query("SELECT * FROM contacts WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:jid) LIMIT 1")
    suspend fun getContactByJidForAccount(accountJid: String, jid: String): ContactEntity?

    @Query("SELECT * FROM contacts WHERE LOWER(jid) = LOWER(:jid) LIMIT 1")
    suspend fun getContactByJidIgnoreCase(jid: String): ContactEntity?

    @Query("SELECT * FROM contacts WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:jid) LIMIT 1")
    suspend fun getContactByJidIgnoreCaseForAccount(accountJid: String, jid: String): ContactEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateContact(contact: ContactEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateContacts(contacts: List<ContactEntity>)

    @Query("DELETE FROM contacts WHERE jid = :jid")
    suspend fun deleteContact(jid: String)

    @Query("DELETE FROM contacts WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) = LOWER(:jid)")
    suspend fun deleteContactForAccount(accountJid: String, jid: String)

    @Query("DELETE FROM contacts WHERE jid NOT IN (:activeJids)")
    suspend fun deleteContactsNotIn(activeJids: List<String>)

    @Query("DELETE FROM contacts WHERE LOWER(accountJid) = LOWER(:accountJid) AND LOWER(jid) NOT IN (:activeJids)")
    suspend fun deleteContactsNotInForAccount(accountJid: String, activeJids: List<String>)

    @Query("DELETE FROM contacts")
    suspend fun clearAllContacts()

    @Query("DELETE FROM contacts WHERE LOWER(accountJid) = LOWER(:accountJid)")
    suspend fun clearContactsForAccount(accountJid: String)
}
