package com.ndregil.inchat.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.ndregil.inchat.data.local.entity.StoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StoryDao {
    @Query("SELECT * FROM stories ORDER BY timestamp DESC")
    fun getAllStories(): Flow<List<StoryEntity>>

    @Query("SELECT * FROM stories WHERE timestamp >= :expiryThreshold ORDER BY timestamp DESC")
    fun getActiveStories(expiryThreshold: Long): Flow<List<StoryEntity>>

    @Query("SELECT * FROM stories WHERE isMine = 1 ORDER BY timestamp DESC")
    fun getMyStories(): Flow<List<StoryEntity>>

    @Query("SELECT * FROM stories WHERE id = :storyId AND isMine = 1 LIMIT 1")
    suspend fun getMyStoryById(storyId: String): StoryEntity?

    @Query("SELECT * FROM stories WHERE LOWER(accountJid) = LOWER(:accountJid) ORDER BY timestamp DESC")
    fun getAllStoriesForAccount(accountJid: String): Flow<List<StoryEntity>>

    @Query("SELECT * FROM stories WHERE LOWER(accountJid) = LOWER(:accountJid) AND timestamp >= :expiryThreshold ORDER BY timestamp DESC")
    fun getActiveStoriesForAccount(accountJid: String, expiryThreshold: Long): Flow<List<StoryEntity>>

    @Query("SELECT * FROM stories WHERE LOWER(accountJid) = LOWER(:accountJid) AND isMine = 1 ORDER BY timestamp DESC")
    fun getMyStoriesForAccount(accountJid: String): Flow<List<StoryEntity>>

    @Query("SELECT * FROM stories WHERE LOWER(accountJid) = LOWER(:accountJid) AND id = :storyId AND isMine = 1 LIMIT 1")
    suspend fun getMyStoryByIdForAccount(accountJid: String, storyId: String): StoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateStory(story: StoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStories(stories: List<StoryEntity>)

    @Query("UPDATE stories SET isViewed = 1 WHERE id = :storyId")
    suspend fun markStoryViewed(storyId: String)

    @Query("UPDATE stories SET isViewed = 1 WHERE LOWER(accountJid) = LOWER(:accountJid) AND id = :storyId")
    suspend fun markStoryViewedForAccount(accountJid: String, storyId: String)

    @Query("DELETE FROM stories WHERE id = :storyId")
    suspend fun deleteStory(storyId: String)

    @Query("DELETE FROM stories WHERE LOWER(accountJid) = LOWER(:accountJid) AND id = :storyId")
    suspend fun deleteStoryForAccount(accountJid: String, storyId: String)

    @Query("DELETE FROM stories WHERE timestamp < :expiryThreshold")
    suspend fun deleteExpiredStories(expiryThreshold: Long)

    @Query("DELETE FROM stories WHERE LOWER(accountJid) = LOWER(:accountJid) AND timestamp < :expiryThreshold")
    suspend fun deleteExpiredStoriesForAccount(accountJid: String, expiryThreshold: Long)

    @Query("DELETE FROM stories")
    suspend fun clearAllStories()

    @Query("DELETE FROM stories WHERE LOWER(accountJid) = LOWER(:accountJid)")
    suspend fun clearStoriesForAccount(accountJid: String)

    // --- Story Viewers ---
    @Query("SELECT * FROM story_viewers WHERE storyId = :storyId ORDER BY viewedAt DESC")
    fun getViewersForStory(storyId: String): Flow<List<com.ndregil.inchat.data.local.entity.StoryViewerEntity>>

    @Query("SELECT * FROM story_viewers WHERE storyId = :storyId ORDER BY viewedAt DESC")
    suspend fun getViewersForStoryList(storyId: String): List<com.ndregil.inchat.data.local.entity.StoryViewerEntity>

    @Query("SELECT * FROM story_viewers ORDER BY viewedAt DESC")
    fun getAllStoryViewers(): Flow<List<com.ndregil.inchat.data.local.entity.StoryViewerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateViewer(viewer: com.ndregil.inchat.data.local.entity.StoryViewerEntity)

    @Query("DELETE FROM story_viewers WHERE storyId = :storyId")
    suspend fun deleteViewersForStory(storyId: String)

    @Query("DELETE FROM story_viewers WHERE storyId IN (SELECT id FROM stories WHERE LOWER(accountJid) = LOWER(:accountJid))")
    suspend fun deleteViewersForAccountStories(accountJid: String)
}
