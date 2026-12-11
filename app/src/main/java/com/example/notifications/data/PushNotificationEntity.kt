package com.example.notifications.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "push_notifications",
  indices = [Index(value = ["messageKey"], unique = true)],
)
data class PushNotificationEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val messageKey: String,
  val title: String,
  val body: String,
  val receivedAtMillis: Long,
  val isRead: Boolean = false,
)
