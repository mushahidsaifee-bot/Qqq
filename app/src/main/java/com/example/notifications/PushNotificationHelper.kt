package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.adhan.AdhanPlaybackService
import com.example.notifications.data.PushNotificationRepository
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import java.util.concurrent.atomic.AtomicInteger

object PushNotificationHelper {
  private const val TAG = "PushNotificationHelper"
  const val EXTRA_OPEN_NOTIFICATIONS = "extra_open_notifications"
  const val EXTRA_NOTIFICATION_TITLE = "extra_notification_title"
  const val EXTRA_NOTIFICATION_BODY = "extra_notification_body"
  const val EXTRA_NOTIFICATION_MESSAGE_KEY = "extra_notification_message_key"
  private const val EXTRA_LAUNCH_HANDLED = "extra_notification_launch_handled"

  private val DEFAULT_TOPICS = listOf("all", "masjid_announcements")
  private val notificationIdCounter = AtomicInteger(8000)

  fun ensurePushNotificationChannel(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val channelId = context.getString(R.string.push_channel_id)
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (manager.getNotificationChannel(channelId) != null) return

    val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    val audioAttributes =
      AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    val channel =
      NotificationChannel(
          channelId,
          context.getString(R.string.push_channel_name),
          NotificationManager.IMPORTANCE_HIGH,
        )
        .apply {
          description = context.getString(R.string.push_channel_description)
          enableVibration(true)
          enableLights(true)
          lightColor = ContextCompat.getColor(context, R.color.masjid_gold)
          setSound(soundUri, audioAttributes)
          lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

    manager.createNotificationChannel(channel)
  }

  fun initializeFcm(context: Context) {
    val appContext = context.applicationContext
    val firebaseApp =
      runCatching {
          if (FirebaseApp.getApps(appContext).isNotEmpty()) {
            FirebaseApp.getInstance()
          } else {
            FirebaseApp.initializeApp(appContext)
          }
        }
        .getOrNull()

    if (firebaseApp == null) {
      Log.w(
        TAG,
        "FirebaseApp not initialized (add app/google-services.json from Firebase Console to enable FCM push notifications).",
      )
      return
    }

    runCatching {
        val messaging = FirebaseMessaging.getInstance()
        messaging.isAutoInitEnabled = true
        @Suppress("DEPRECATION")
        messaging.token.addOnCompleteListener { task ->
          if (task.isSuccessful) {
            Log.d(TAG, "FCM registration token ready: ${task.result}")
          } else {
            Log.w(TAG, "Failed to retrieve FCM registration token", task.exception)
          }
        }
        subscribeToDefaultTopics()
      }
      .onFailure { err -> Log.w(TAG, "Failed to configure FirebaseMessaging", err) }
  }

  fun subscribeToDefaultTopics() {
    runCatching {
        val messaging = FirebaseMessaging.getInstance()
        for (topic in DEFAULT_TOPICS) {
          messaging.subscribeToTopic(topic)
        }
      }
      .onFailure { err -> Log.w(TAG, "Failed to subscribe to default FCM topics", err) }
  }

  @SuppressLint("MissingPermission")
  fun showSystemNotification(
    context: Context,
    title: String,
    body: String,
    messageKey: String? = null,
  ) {
    ensurePushNotificationChannel(context)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) {
        Log.w(TAG, "Skipping push notification display because POST_NOTIFICATIONS is not granted")
        return
      }
    }

    val notificationId = notificationIdCounter.incrementAndGet()
    val launchIntent =
      Intent(context, MainActivity::class.java).apply {
        flags =
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(EXTRA_OPEN_NOTIFICATIONS, true)
        putExtra(EXTRA_NOTIFICATION_TITLE, title)
        putExtra(EXTRA_NOTIFICATION_BODY, body)
        if (!messageKey.isNullOrBlank()) {
          putExtra(EXTRA_NOTIFICATION_MESSAGE_KEY, messageKey)
        }
      }
    val contentIntent =
      PendingIntent.getActivity(
        context,
        notificationId,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val channelId = context.getString(R.string.push_channel_id)
    val builder =
      NotificationCompat.Builder(context, channelId)
        .setSmallIcon(R.drawable.ic_stat_notification)
        .setColor(ContextCompat.getColor(context, R.color.masjid_emerald_deep))
        .setContentTitle(title)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setDefaults(NotificationCompat.DEFAULT_ALL)
        .setCategory(NotificationCompat.CATEGORY_MESSAGE)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setAutoCancel(true)
        .setContentIntent(contentIntent)

    if (body.isNotBlank()) {
      builder.setContentText(body)
      builder.setStyle(NotificationCompat.BigTextStyle().bigText(body))
    }

    NotificationManagerCompat.from(context).notify(notificationId, builder.build())
  }

  fun consumeLaunchIntent(intent: Intent?): NotificationLaunchInfo? {
    if (intent == null) return null
    if (intent.getBooleanExtra(EXTRA_LAUNCH_HANDLED, false)) return null

    val extras = intent.extras ?: return null
    val map = HashMap<String, String?>()
    for (key in extras.keySet()) {
      @Suppress("DEPRECATION")
      val value = extras.get(key)
      map[key] = value?.toString()
    }
    val openFlag = intent.getBooleanExtra(EXTRA_OPEN_NOTIFICATIONS, false)
    val sentTime =
      when (val raw = extras.get("google.sent_time")) {
        is Long -> raw
        is String -> raw.toLongOrNull() ?: System.currentTimeMillis()
        else -> System.currentTimeMillis()
      }

    val info = PushNotificationPayloadParser.parseLaunchExtras(map, openFlag, sentTime)
    if (!info.shouldOpenNotificationsPage) return null

    intent.putExtra(EXTRA_LAUNCH_HANDLED, true)
    return info
  }

  suspend fun syncActiveTrayNotifications(context: Context) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
      ?: return
    val repo = PushNotificationRepository(context.applicationContext)
    val active = runCatching { manager.activeNotifications }.getOrNull() ?: return

    for (sbn in active) {
      if (sbn.id == AdhanPlaybackService.NOTIFICATION_ID ||
        sbn.id == AdhanPlaybackService.NOTIFICATION_ID + 1
      ) {
        continue
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val ch = sbn.notification.channelId.orEmpty()
        if (ch.startsWith("adhan_")) continue
      }

      val extras = sbn.notification.extras ?: continue
      val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
      val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
      val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
      val body = bigText.ifEmpty { text }
      if (title.isEmpty() && body.isEmpty()) continue

      val trayKey =
        sbn.tag?.takeIf { it.isNotBlank() }?.let { "tray_${it}_${sbn.postTime}" }
          ?: "tray_${sbn.id}_${sbn.postTime}"

      repo.saveIncomingNotification(
        messageKey = trayKey,
        title = title,
        body = body,
        receivedAtMillis = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis(),
      )
    }
  }
}
