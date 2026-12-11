package com.example.notifications.data

import android.content.Context
import com.example.adhan.data.MasjidLocalDatabase
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PushNotificationRepository(context: Context) {
  private val dao = MasjidLocalDatabase.getInstance(context.applicationContext).pushNotificationDao()

  val allNotifications: Flow<List<PushNotificationEntity>> = dao.observeAll()
  val unreadCount: Flow<Int> = dao.observeUnreadCount()

  suspend fun saveIncomingNotification(
    messageKey: String?,
    title: String,
    body: String,
    receivedAtMillis: Long = System.currentTimeMillis(),
  ) {
    val cleanTitle = title.trim()
    val cleanBody = body.trim()
    if (cleanTitle.isEmpty() && cleanBody.isEmpty()) return

    val resolvedTitle = cleanTitle.ifEmpty { "Masjid-E-Ahle Baith" }
    val normalizedKey =
      messageKey?.trim()?.takeIf { it.isNotEmpty() }
        ?: "local_${receivedAtMillis}_${resolvedTitle.hashCode()}_${cleanBody.hashCode()}_${UUID.randomUUID()}"

    writeMutex.withLock {
      if (dao.findByMessageKey(normalizedKey) != null) return
      if (dao.findSimilarRecent(resolvedTitle, cleanBody, receivedAtMillis) != null) return

      dao.insert(
        PushNotificationEntity(
          messageKey = normalizedKey,
          title = resolvedTitle,
          body = cleanBody,
          receivedAtMillis = receivedAtMillis,
          isRead = false,
        )
      )
    }
  }

  suspend fun markRead(id: Long) {
    dao.markRead(id)
  }

  suspend fun markAllRead() {
    dao.markAllRead()
  }

  suspend fun deleteById(id: Long) {
    dao.deleteById(id)
  }

  suspend fun clearAll() {
    dao.clearAll()
  }

  companion object {
    private val writeMutex = Mutex()
  }
}
