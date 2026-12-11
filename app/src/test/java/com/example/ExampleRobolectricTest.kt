package com.example

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.adhan.AdhanAlarmScheduler
import com.example.adhan.data.PrayerEntity
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Ahle Baith", appName)
  }

  @Test
  fun `schedules all five daily prayers and preserves adjacent minute after fired prayer`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val shadowAlarmManager = shadowOf(alarmManager)

    val nowCal =
      Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 10, 5, 15, 0)
        set(Calendar.MILLISECOND, 0)
      }
    val fajrTriggerMillis = nowCal.timeInMillis

    val prayers =
      listOf(
        PrayerEntity("fajr", "Fajr", "", "daily", "05:15 AM", sortOrder = 1, updatedAtMillis = 0L),
        PrayerEntity("dhuhr", "Dhuhr", "", "daily", "05:16 AM", sortOrder = 2, updatedAtMillis = 0L),
        PrayerEntity("asr", "Asr", "", "daily", "04:45 PM", sortOrder = 3, updatedAtMillis = 0L),
        PrayerEntity("maghrib", "Maghrib", "", "daily", "06:10 PM", sortOrder = 4, updatedAtMillis = 0L),
        PrayerEntity("isha", "Isha", "", "daily", "07:45 PM", sortOrder = 5, updatedAtMillis = 0L),
      )

    AdhanAlarmScheduler.scheduleAllUpcoming(
      context = context,
      prayers = prayers,
      nowMillis = fajrTriggerMillis + 500L,
      firedPrayerId = "fajr",
      firedTriggerMillis = fajrTriggerMillis,
    )

    val scheduled = shadowAlarmManager.scheduledAlarms
    assertEquals(5, scheduled.size)

    val nextAlarm = shadowAlarmManager.peekNextScheduledAlarm()
    assertNotNull(nextAlarm)
    val expectedDhuhrMillis = fajrTriggerMillis + 60_000L
    assertEquals(expectedDhuhrMillis, nextAlarm!!.triggerAtMs)
  }
}
