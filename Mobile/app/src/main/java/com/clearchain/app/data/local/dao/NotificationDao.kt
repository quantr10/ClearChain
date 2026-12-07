package com.clearchain.app.data.local.dao

import androidx.room.*
import com.clearchain.app.data.local.entity.NotificationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {

    @Query("SELECT * FROM notifications ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(notification: NotificationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notifications: List<NotificationEntity>)

    @Query("SELECT * FROM notifications")
    suspend fun getAll(): List<NotificationEntity>

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markAsRead(id: String)

    @Query("UPDATE notifications SET isRead = 1")
    suspend fun markAllAsRead()

    /** The newest unread row of a type about one thing, for a phone alert that carried no inbox id. */
    @Query(
        "SELECT id FROM notifications WHERE type = :type AND relatedId IS :relatedId AND isRead = 0 " +
            "ORDER BY createdAt DESC LIMIT 1"
    )
    suspend fun newestUnreadId(type: String, relatedId: String?): String?

    @Query("DELETE FROM notifications WHERE createdAt < :timestamp")
    suspend fun deleteOlderThan(timestamp: Long)

    @Query("DELETE FROM notifications")
    suspend fun clearAll()
}
