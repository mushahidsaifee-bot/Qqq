package com.example.adhan.data

import com.example.adhan.AdhanAudioResolver
import java.util.Calendar
import java.util.Locale

data class AdhanClockTime(val hour24: Int, val minute: Int)

object AdhanTimeParser {
  private val TIME_REGEX =
    Regex("(\\d{1,2})\\s*:\\s*(\\d{2})(?:\\s*:\\s*\\d{2})?(?:\\s*(AM|PM))?", RegexOption.IGNORE_CASE)

  private fun normalizeRawTime(rawTime: String?): String {
    if (rawTime.isNullOrBlank()) return ""
    val asciiDigits = buildString(rawTime.length) {
      for (ch in rawTime) {
        when (ch) {
          in '٠'..'٩' -> append('0' + (ch - '٠'))
          in '۰'..'۹' -> append('0' + (ch - '۰'))
          '\u00A0', '\u2007', '\u202F' -> append(' ')
          else -> append(ch)
        }
      }
    }
    return asciiDigits
      .trim()
      .replace(Regex("\\b([ap])\\s*\\.\\s*m\\s*\\.?", RegexOption.IGNORE_CASE)) {
        "${it.groupValues[1].uppercase(Locale.ROOT)}M"
      }
      .replace(Regex("(\\d{1,2})\\.(\\d{2})"), "$1:$2")
      .replace(Regex("\\s+"), " ")
  }

  private fun extractRawParts(rawTime: String?): Triple<Int, Int, String>? {
    val normalized = normalizeRawTime(rawTime)
    if (normalized.isEmpty() || normalized.contains("--")) return null
    val match = TIME_REGEX.find(normalized) ?: return null

    val hours = match.groupValues[1].toIntOrNull() ?: return null
    val minutes = match.groupValues[2].toIntOrNull() ?: return null
    val meridiem = match.groupValues[3].uppercase(Locale.ROOT)
    return Triple(hours, minutes, meridiem)
  }

  fun parse(rawTime: String?): AdhanClockTime? {
    val (rawHours, minutes, meridiem) = extractRawParts(rawTime) ?: return null
    var hours = rawHours

    if (meridiem == "PM" && hours < 12) hours += 12
    if (meridiem == "AM" && hours == 12) hours = 0

    if (hours !in 0..23 || minutes !in 0..59) return null
    return AdhanClockTime(hour24 = hours, minute = minutes)
  }

  fun parseForPrayer(
    rawTime: String?,
    prayerId: String,
    prayerName: String,
  ): AdhanClockTime? {
    val (rawHours, minutes, meridiem) = extractRawParts(rawTime) ?: return null
    var hours = rawHours

    if (meridiem == "PM" && hours < 12) {
      hours += 12
    } else if (meridiem == "AM" && hours == 12) {
      hours = 0
    } else if (meridiem.isEmpty() && hours in 1..11) {
      val key = "${prayerId.trim()} ${prayerName.trim()}".lowercase(Locale.ROOT)
      val shouldInferPm =
        when {
          key.contains("fajr") || key.contains("fajar") || key.contains("fajir") ||
            key.contains("subh") -> false
          key.contains("dhuhr") || key.contains("duhar") || key.contains("duhr") ||
            key.contains("zuhr") || key.contains("zohar") || key.contains("zuhar") ||
            key.contains("jummah") || key.contains("jumma") || key.contains("jumah") ||
            key.contains("jumha") || key.contains("juma") -> hours in 1..6
          key.contains("asr") || key.contains("asar") -> hours in 1..8
          key.contains("maghrib") || key.contains("magrib") -> hours in 1..9
          key.contains("isha") || key.contains("esha") -> hours in 1..11
          else -> false
        }
      if (shouldInferPm) {
        hours += 12
      }
    }

    if (hours !in 0..23 || minutes !in 0..59) return null
    return AdhanClockTime(hour24 = hours, minute = minutes)
  }

  fun scheduleReferenceMillis(
    prayerId: String,
    nowMillis: Long,
    firedPrayerId: String? = null,
    firedTriggerMillis: Long = 0L,
  ): Long {
    val normalizedId = prayerId.trim().lowercase(Locale.ROOT)
    val normalizedFired = firedPrayerId?.trim()?.lowercase(Locale.ROOT).orEmpty()
    return if (normalizedFired.isNotEmpty() && normalizedId == normalizedFired) {
      maxOf(nowMillis, firedTriggerMillis + 61_000L)
    } else {
      nowMillis
    }
  }

  fun nextTriggerMillis(
    prayer: PrayerEntity,
    nowMillis: Long = System.currentTimeMillis(),
    firedPrayerId: String? = null,
    firedTriggerMillis: Long = 0L,
  ): Long? {
    if (!AdhanAudioResolver.isAllowedAdhanPrayer(prayer.id, prayer.name, prayer.category)) {
      return null
    }
    val isJummah = AdhanAudioResolver.isJummahPrayer(prayer.id, prayer.name, prayer.category)

    val effectiveNowMillis =
      scheduleReferenceMillis(
        prayerId = prayer.id,
        nowMillis = nowMillis,
        firedPrayerId = firedPrayerId,
        firedTriggerMillis = firedTriggerMillis,
      )

    val clock = parseForPrayer(prayer.adhanTime, prayer.id, prayer.name) ?: return null
    val cal = Calendar.getInstance().apply {
      timeInMillis = effectiveNowMillis
      set(Calendar.HOUR_OF_DAY, clock.hour24)
      set(Calendar.MINUTE, clock.minute)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }

    if (isJummah) {
      while (
        cal.get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY ||
          cal.timeInMillis <= effectiveNowMillis
      ) {
        cal.add(Calendar.DAY_OF_YEAR, 1)
      }
      return cal.timeInMillis
    }

    if (cal.timeInMillis <= effectiveNowMillis) {
      cal.add(Calendar.DAY_OF_YEAR, 1)
    }
    return cal.timeInMillis
  }
}
