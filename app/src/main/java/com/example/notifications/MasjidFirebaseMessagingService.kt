package com.example.notifications

import android.util.Log
import com.example.R
import com.example.notifications.data.PushNotificationRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

class MasjidFirebaseMessagingService : FirebaseMessagingService() {

  @Suppress("OVERRIDE_DEPRECATION", "DEPRECATION")
  override fun onNewToken(token: String) {
    super.onNewToken(token)
    Log.d(TAG, "FCM token refreshed: $token")
    PushNotificationHelper.subscribeToDefaultTopics()
  }

  override fun onMessageReceived(remoteMessage: RemoteMessage) {
    super.onMessageReceived(remoteMessage)
    val content =
      PushNotificationPayloadParser.extractContent(
        notificationTitle = remoteMessage.notification?.title,
        notificationBody = remoteMessage.notification?.body,
        data = remoteMessage.data,
        fallbackTitle = getString(R.string.push_default_title),
      ) ?: return

    val receivedAt =
      remoteMessage.sentTime.takeIf { it > 0L } ?: System.currentTimeMillis()
    val messageKey =
      remoteMessage.messageId?.takeIf { it.isNotBlank() }
        ?: "fcm_${receivedAt}_${content.title.hashCode()}_${content.body.hashCode()}"

    runCatching {
      runBlocking(Dispatchers.IO) {
        PushNotificationRepository(applicationContext).saveIncomingNotification(
          messageKey = messageKey,
          title = content.title,
          body = content.body,
          receivedAtMillis = receivedAt,
        )
      }
    }.onFailure { err -> Log.e(TAG, "Failed to save incoming FCM notification", err) }

    PushNotificationHelper.showSystemNotification(
      context = applicationContext,
      title = content.title,
      body = content.body,
      messageKey = messageKey,
    )
  }

  companion object {
    private const val TAG = "MasjidFcmService"
  }
}
