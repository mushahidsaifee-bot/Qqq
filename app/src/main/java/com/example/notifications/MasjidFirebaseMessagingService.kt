package com.example.notifications

import android.content.Intent
import android.os.Bundle
import android.util.Log
import com.example.R
import com.example.notifications.data.PushNotificationRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

class MasjidFirebaseMessagingService : FirebaseMessagingService() {

  override fun handleIntent(intent: Intent) {
    val action = intent.action
    if (action == ACTION_C2DM_RECEIVE || action == ACTION_DIRECT_BOOT_REMOTE_INTENT) {
      persistIncomingIntent(intent.extras)
    }
    super.handleIntent(intent)
  }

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

  private fun persistIncomingIntent(extras: Bundle?) {
    if (extras == null) return
    val extrasMap = HashMap<String, String?>()
    for (key in extras.keySet()) {
      @Suppress("DEPRECATION")
      val value = extras.get(key)
      extrasMap[key] = value?.toString()
    }

    val content =
      PushNotificationPayloadParser.extractFromRawExtras(
        extrasMap = extrasMap,
        fallbackTitle = getString(R.string.push_default_title),
      ) ?: return

    val sentTimeRaw =
      @Suppress("DEPRECATION")
      when (val raw = extras.get("google.sent_time")) {
        is Long -> raw
        is String -> raw.toLongOrNull() ?: 0L
        else -> 0L
      }
    val receivedAt = sentTimeRaw.takeIf { it > 0L } ?: System.currentTimeMillis()

    val messageKey =
      extras.getString("google.message_id")?.trim()?.takeIf { it.isNotEmpty() }
        ?: extras.getString("message_id")?.trim()?.takeIf { it.isNotEmpty() }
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
    }.onFailure { err -> Log.e(TAG, "Failed to persist background FCM notification", err) }
  }

  companion object {
    private const val TAG = "MasjidFcmService"
    private const val ACTION_C2DM_RECEIVE = "com.google.android.c2dm.intent.RECEIVE"
  }
}
