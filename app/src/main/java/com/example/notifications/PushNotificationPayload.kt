package com.example.notifications

data class PushNotificationContent(
  val title: String,
  val body: String,
)

data class NotificationLaunchInfo(
  val shouldOpenNotificationsPage: Boolean,
  val messageKey: String?,
  val title: String?,
  val body: String?,
  val sentTimeMillis: Long,
)

object PushNotificationPayloadParser {
  fun extractContent(
    notificationTitle: String?,
    notificationBody: String?,
    data: Map<String, String>,
    fallbackTitle: String,
  ): PushNotificationContent? {
    val resolvedTitle =
      notificationTitle?.trim()?.takeIf { it.isNotEmpty() }
        ?: data["title"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: fallbackTitle

    val resolvedBody =
      notificationBody?.trim()?.takeIf { it.isNotEmpty() }
        ?: data["body"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: data["message"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: data["text"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: ""

    val hasCustomTitle =
      !notificationTitle.isNullOrBlank() || !data["title"].isNullOrBlank()
    if (!hasCustomTitle && resolvedBody.isEmpty()) {
      return null
    }

    return PushNotificationContent(
      title = resolvedTitle,
      body = resolvedBody,
    )
  }

  fun extractFromRawExtras(
    extrasMap: Map<String, String?>,
    fallbackTitle: String,
  ): PushNotificationContent? {
    val msgType = extrasMap["message_type"]?.trim()
    if (!msgType.isNullOrEmpty() && msgType != "gcm") {
      return null
    }

    val notificationTitle =
      extrasMap["gcm.n.title"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: extrasMap["gcm.notification.title"]?.trim()?.takeIf { it.isNotEmpty() }

    val notificationBody =
      extrasMap["gcm.n.body"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: extrasMap["gcm.notification.body"]?.trim()?.takeIf { it.isNotEmpty() }

    val dataMap = HashMap<String, String>()
    for ((k, v) in extrasMap) {
      if (v != null) dataMap[k] = v
    }

    return extractContent(
      notificationTitle = notificationTitle,
      notificationBody = notificationBody,
      data = dataMap,
      fallbackTitle = fallbackTitle,
    )
  }

  fun parseLaunchExtras(
    extrasMap: Map<String, String?>,
    openNotificationsFlag: Boolean,
    sentTimeMillis: Long,
  ): NotificationLaunchInfo {
    val messageId =
      extrasMap["extra_notification_message_key"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: extrasMap["google.message_id"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: extrasMap["gcm.message_id"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: extrasMap["message_id"]?.trim()?.takeIf { it.isNotEmpty() }

    val hasFcmMarkers =
      openNotificationsFlag ||
        messageId != null ||
        extrasMap.containsKey("google.sent_time") ||
        (extrasMap.containsKey("from") && extrasMap.containsKey("collapse_key"))

    val title =
      extrasMap["extra_notification_title"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: extrasMap["gcm.n.title"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: extrasMap["gcm.notification.title"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: extrasMap["title"]?.trim()?.takeIf { it.isNotEmpty() }

    val body =
      extrasMap["extra_notification_body"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: extrasMap["gcm.n.body"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: extrasMap["gcm.notification.body"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: extrasMap["body"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: extrasMap["message"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: extrasMap["text"]?.trim()?.takeIf { it.isNotEmpty() }

    return NotificationLaunchInfo(
      shouldOpenNotificationsPage = hasFcmMarkers,
      messageKey = messageId,
      title = title,
      body = body,
      sentTimeMillis = sentTimeMillis,
    )
  }
}
