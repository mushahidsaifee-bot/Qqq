package com.example.adhan

import android.content.Context
import com.example.R
import java.util.Locale

object AdhanAudioResolver {
  private val TOKEN_SPLIT_REGEX = Regex("[^a-z0-9]+")

  private val FAJR_TOKENS = setOf("fajr", "fajar", "fajir", "subh")
  private val DHUHR_TOKENS =
    setOf("dhuhr", "duhar", "duhr", "dhuhar", "zuhr", "zohar", "zuhar", "zuhur")
  private val ASR_TOKENS = setOf("asr", "asar")
  private val MAGHRIB_TOKENS = setOf("maghrib", "magrib", "maghreb", "magreb")
  private val ISHA_TOKENS = setOf("isha", "esha", "ishaa", "eshah", "ishah")
  private val JUMMAH_TOKENS =
    setOf("jummah", "jumma", "jumah", "jumha", "juma", "jumuah", "jumuaa")

  private val ALLOWED_PRAYER_TOKENS =
    FAJR_TOKENS + DHUHR_TOKENS + ASR_TOKENS + MAGHRIB_TOKENS + ISHA_TOKENS + JUMMAH_TOKENS

  private fun sanitize(input: String): String =
    input.trim().lowercase(Locale.ROOT).replace("'", "").replace("’", "")

  private fun tokenize(vararg inputs: String): Set<String> {
    return inputs
      .asSequence()
      .flatMap { sanitize(it).splitToSequence(TOKEN_SPLIT_REGEX) }
      .filter { it.isNotEmpty() }
      .toSet()
  }

  fun isFajrPrayer(prayerId: String, prayerName: String): Boolean {
    return tokenize(prayerId, prayerName).any { it in FAJR_TOKENS }
  }

  fun isJummahPrayer(
    prayerId: String,
    prayerName: String,
    category: String = "",
  ): Boolean {
    return tokenize(prayerId, prayerName, category).any { it in JUMMAH_TOKENS }
  }

  fun isAllowedAdhanPrayer(
    prayerId: String,
    prayerName: String,
    category: String = "",
  ): Boolean {
    val normalizedCategory = sanitize(category)
    val isCategoryAllowed =
      normalizedCategory.isEmpty() ||
        normalizedCategory == "daily" ||
        normalizedCategory in JUMMAH_TOKENS
    if (!isCategoryAllowed) return false

    return tokenize(prayerId, prayerName).any { it in ALLOWED_PRAYER_TOKENS }
  }

  fun resolveRawResId(prayerId: String, prayerName: String): Int {
    return if (isFajrPrayer(prayerId, prayerName)) {
      R.raw.adhan_fajr
    } else {
      R.raw.adhan_demo
    }
  }

  fun resolveRawResId(context: Context, prayerId: String, prayerName: String): Int {
    return resolveRawResId(prayerId, prayerName)
  }
}
