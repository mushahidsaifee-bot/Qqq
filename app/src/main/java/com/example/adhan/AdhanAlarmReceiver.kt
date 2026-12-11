package com.example.adhan

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.adhan.data.PrayerScheduleRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AdhanAlarmReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action != ACTION_PLAY_ADHAN) return

    val prayerId = intent.getStringExtra(EXTRA_PRAYER_ID).orEmpty()
    val prayerName = intent.getStringExtra(EXTRA_PRAYER_NAME).orEmpty().ifBlank { "Prayer" }
    val prayerCategory = intent.getStringExtra(EXTRA_PRAYER_CATEGORY).orEmpty()
    val adhanTime = intent.getStringExtra(EXTRA_ADHAN_TIME).orEmpty()
    val triggerMillis = intent.getLongExtra(EXTRA_TRIGGER_MILLIS, System.currentTimeMillis())

    if (!AdhanAudioResolver.isAllowedAdhanPrayer(prayerId, prayerName, prayerCategory)) {
      Log.d(TAG, "Ignoring non-allowlisted prayer alarm: $prayerName ($prayerId, $prayerCategory)")
      val pendingResult = goAsync()
      CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
          PrayerScheduleRepository(context.applicationContext)
            .rescheduleFromOfflineCache(nowMillis = System.currentTimeMillis())
        } finally {
          pendingResult.finish()
        }
      }
      return
    }

    Log.d(TAG, "Alarm received for $prayerName ($adhanTime)")

    acquireHandoffWakeLock(context.applicationContext)

    val serviceIntent =
      Intent(context, AdhanPlaybackService::class.java).apply {
        action = AdhanPlaybackService.ACTION_PLAY
        putExtra(AdhanPlaybackService.EXTRA_PRAYER_ID, prayerId)
        putExtra(AdhanPlaybackService.EXTRA_PRAYER_NAME, prayerName)
        putExtra(AdhanPlaybackService.EXTRA_PRAYER_CATEGORY, prayerCategory)
        putExtra(AdhanPlaybackService.EXTRA_ADHAN_TIME, adhanTime)
      }

    val started =
      runCatching { ContextCompat.startForegroundService(context, serviceIntent) }
        .onFailure { err ->
          Log.e(TAG, "Failed to start AdhanPlaybackService from background", err)
          releaseHandoffWakeLock()
          postFallbackAdhanNotification(context, prayerId, prayerName, adhanTime)
        }
        .isSuccess

    if (!started) {
      Log.w(TAG, "Used fallback notification for $prayerName")
    }

    val pendingResult = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
      try {
        PrayerScheduleRepository(context.applicationContext)
          .rescheduleFromOfflineCache(
            nowMillis = System.currentTimeMillis(),
            firedPrayerId = prayerId,
            firedTriggerMillis = triggerMillis,
          )
      } finally {
        pendingResult.finish()
      }
    }
  }

  companion object {
    private const val TAG = "AdhanAlarmReceiver"
    private const val FALLBACK_CHANNEL_FAJR_ID = "adhan_fallback_fajr_v1"
    private const val FALLBACK_CHANNEL_DEFAULT_ID = "adhan_fallback_default_v1"
    const val ACTION_PLAY_ADHAN = "com.example.adhan.ACTION_PLAY_ADHAN"
    const val EXTRA_PRAYER_ID = "extra_prayer_id"
    const val EXTRA_PRAYER_NAME = "extra_prayer_name"
    const val EXTRA_PRAYER_CATEGORY = "extra_prayer_category"
    const val EXTRA_ADHAN_TIME = "extra_adhan_time"
    const val EXTRA_TRIGGER_MILLIS = "extra_trigger_millis"

    private val wakeLockGuard = Any()
    @Volatile private var handoffWakeLock: PowerManager.WakeLock? = null

    fun acquireHandoffWakeLock(context: Context) {
      synchronized(wakeLockGuard) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val lock =
          handoffWakeLock
            ?: pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AhleBait:AdhanAlarmReceiverLock")
              .apply { setReferenceCounted(false) }
              .also { handoffWakeLock = it }
        lock.acquire(20_000L)
      }
    }

    fun releaseHandoffWakeLock() {
      synchronized(wakeLockGuard) {
        handoffWakeLock?.let { lock ->
          if (lock.isHeld) {
            runCatching { lock.release() }
          }
        }
      }
    }

    fun postFallbackAdhanNotification(
      context: Context,
      prayerId: String,
      prayerName: String,
      adhanTime: String,
    ) {
      val isFajr = AdhanAudioResolver.isFajrPrayer(prayerId, prayerName)
      val rawResId = AdhanAudioResolver.resolveRawResId(prayerId, prayerName)
      val soundUri = Uri.parse("android.resource://${context.packageName}/$rawResId")
      val channelId = if (isFajr) FALLBACK_CHANNEL_FAJR_ID else FALLBACK_CHANNEL_DEFAULT_ID

      ensureFallbackChannel(context, channelId, isFajr, soundUri)

      val contentIntent =
        PendingIntent.getActivity(
          context,
          103,
          Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
          },
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
      val notification =
        NotificationCompat.Builder(context, channelId)
          .setSmallIcon(R.drawable.ic_stat_notification)
          .setColor(ContextCompat.getColor(context, R.color.masjid_emerald_deep))
          .setContentTitle(context.getString(R.string.adhan_notification_title, prayerName))
          .setContentText(
            if (adhanTime.isNotBlank()) context.getString(R.string.adhan_notification_body, adhanTime)
            else context.getString(R.string.app_name)
          )
          .setCategory(NotificationCompat.CATEGORY_ALARM)
          .setPriority(NotificationCompat.PRIORITY_HIGH)
          .setSound(soundUri)
          .setAutoCancel(true)
          .setContentIntent(contentIntent)
          .build()

      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      manager.notify(AdhanPlaybackService.NOTIFICATION_ID + 1, notification)
    }

    private fun ensureFallbackChannel(
      context: Context,
      channelId: String,
      isFajr: Boolean,
      soundUri: Uri,
    ) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(channelId) == null) {
          val audioAttributes =
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ALARM)
              .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
              .build()
          val channelName =
            if (isFajr) {
              "${context.getString(R.string.adhan_channel_name)} (Fajr Alarm)"
            } else {
              "${context.getString(R.string.adhan_channel_name)} (Alarm)"
            }
          val channel =
            NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_HIGH).apply {
              description = context.getString(R.string.adhan_channel_description)
              setSound(soundUri, audioAttributes)
              enableVibration(true)
              lockscreenVisibility = Notification.VISIBILITY_PUBLIC
              setBypassDnd(true)
            }
          manager.createNotificationChannel(channel)
        }
      }
    }
  }
}
