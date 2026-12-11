package com.example

import com.example.notifications.PushNotificationPayloadParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PushNotificationPayloadParserTest {

  @Test
  fun extractsNotificationPayloadWhenTitleAndBodyPresent() {
    val result =
      PushNotificationPayloadParser.extractContent(
        notificationTitle = "Jummah Khutbah",
        notificationBody = "Khutbah begins at 1:15 PM today.",
        data = emptyMap(),
        fallbackTitle = "Masjid-E-Ahle Baith",
      )
    assertNotNull(result)
    assertEquals("Jummah Khutbah", result!!.title)
    assertEquals("Khutbah begins at 1:15 PM today.", result.body)
  }

  @Test
  fun fallsBackToDataPayloadAndDefaultTitleWhenNotificationFieldsMissing() {
    val result =
      PushNotificationPayloadParser.extractContent(
        notificationTitle = null,
        notificationBody = null,
        data = mapOf("message" to "Ramadan Moon Sighted"),
        fallbackTitle = "Masjid-E-Ahle Baith",
      )
    assertNotNull(result)
    assertEquals("Masjid-E-Ahle Baith", result!!.title)
    assertEquals("Ramadan Moon Sighted", result.body)
  }

  @Test
  fun returnsNullForCompletelyEmptyPayload() {
    val result =
      PushNotificationPayloadParser.extractContent(
        notificationTitle = " ",
        notificationBody = null,
        data = emptyMap(),
        fallbackTitle = "Masjid-E-Ahle Baith",
      )
    assertNull(result)
  }

  @Test
  fun detectsNotificationClickFromCustomPendingIntent() {
    val launch =
      PushNotificationPayloadParser.parseLaunchExtras(
        extrasMap =
          mapOf(
            "extra_notification_message_key" to "msg_123",
            "extra_notification_title" to "Jummah Update",
            "extra_notification_body" to "Khutbah at 1:15 PM",
          ),
        openNotificationsFlag = true,
        sentTimeMillis = 1700000000000L,
      )
    org.junit.Assert.assertTrue(launch.shouldOpenNotificationsPage)
    assertEquals("msg_123", launch.messageKey)
    assertEquals("Jummah Update", launch.title)
    assertEquals("Khutbah at 1:15 PM", launch.body)
  }

  @Test
  fun detectsBackgroundFcmLaunchViaGoogleMessageId() {
    val launch =
      PushNotificationPayloadParser.parseLaunchExtras(
        extrasMap =
          mapOf(
            "google.message_id" to "0:1700000000%abc",
            "title" to "Eid Announcement",
            "body" to "Eid Salah at 7:30 AM",
          ),
        openNotificationsFlag = false,
        sentTimeMillis = 1700000000000L,
      )
    org.junit.Assert.assertTrue(launch.shouldOpenNotificationsPage)
    assertEquals("0:1700000000%abc", launch.messageKey)
    assertEquals("Eid Announcement", launch.title)
    assertEquals("Eid Salah at 7:30 AM", launch.body)
  }

  @Test
  fun normalLauncherIntentDoesNotOpenNotificationsPage() {
    val launch =
      PushNotificationPayloadParser.parseLaunchExtras(
        extrasMap = emptyMap(),
        openNotificationsFlag = false,
        sentTimeMillis = 0L,
      )
    org.junit.Assert.assertFalse(launch.shouldOpenNotificationsPage)
  }

  @Test
  fun extractsBackgroundNotificationFromGcmNKeys() {
    val content =
      PushNotificationPayloadParser.extractFromRawExtras(
        extrasMap =
          mapOf(
            "google.message_id" to "0:12345",
            "gcm.n.e" to "1",
            "gcm.n.title" to "Maghrib Update",
            "gcm.n.body" to "Iftar & Maghrib Jamaat at 6:15 PM.",
          ),
        fallbackTitle = "Masjid-E-Ahle Baith",
      )
    assertNotNull(content)
    assertEquals("Maghrib Update", content!!.title)
    assertEquals("Iftar & Maghrib Jamaat at 6:15 PM.", content.body)
  }

  @Test
  fun ignoresDeletedMessagesControlIntent() {
    val content =
      PushNotificationPayloadParser.extractFromRawExtras(
        extrasMap =
          mapOf(
            "message_type" to "deleted_messages",
            "gcm.n.title" to "Should Ignore",
          ),
        fallbackTitle = "Masjid-E-Ahle Baith",
      )
    assertNull(content)
  }
}
