package com.example.notifications.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PushNotificationDao {
  @Query("SELECT * FROM push_notifications ORDER BY receivedAtMillis DESC, id DESC")
  fun observeAll(): Flow<List<PushNotificationEntity>>

  @Query("SELECT COUNT(*) FROM push_notifications WHERE isRead = 0")
  fun observeUnreadCount(): Flow<Int>

  @Query("SELECT * FROM push_notifications WHERE messageKey = :messageKey LIMIT 1")
  suspend fun findByMessageKey(messageKey: String): PushNotificationEntity?

  @Query(
    "SELECT * FROM push_notifications " +
      "WHERE title = :title AND body = :body AND ABS(receivedAtMillis - :receivedAtMillis) <= :windowMillis " +
      "LIMIT 1"
  )
  suspend fun findSimilarRecent(
    title: String,
    body: String,
    receivedAtMillis: Long,
    windowMillis: Long = 120_000L,
  ): PushNotificationEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insert(entity: PushNotificationEntity): Long

  @Query("UPDATE push_notifications SET isRead = 1 WHERE id = :id")
  suspend fun markRead(id: Long)

  @Query("UPDATE push_notifications SET isRead = 1 WHERE isRead = 0")
  suspend fun markAllRead()

  @Query("DELETE FROM push_notifications WHERE id = :id")
  suspend fun deleteById(id: Long)

  @Query("DELETE FROM push_notifications")
  suspend fun clearAll()
}
