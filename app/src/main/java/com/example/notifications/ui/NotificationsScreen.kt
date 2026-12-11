package com.example.notifications.ui

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.notifications.data.PushNotificationEntity
import com.example.ui.theme.Champagne
import com.example.ui.theme.Charcoal
import com.example.ui.theme.Cream
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldRich
import com.example.ui.theme.ForestDark
import com.example.ui.theme.Ivory
import com.example.ui.theme.WarmGold
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun NotificationsScreen(
  viewModel: NotificationsViewModel,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  var showClearDialog by remember { mutableStateOf(false) }

  BackHandler(onBack = onBack)

  LaunchedEffect(Unit) { viewModel.refreshFromTray() }

  Scaffold(
    modifier = modifier.fillMaxSize().testTag("notifications_screen"),
    containerColor = Ivory,
    contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout),
    topBar = {
      Surface(
        color = ForestDark,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = onBack,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("notifications_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.notifications_back_cd),
                tint = Ivory,
              )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = stringResource(R.string.notifications_screen_title),
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                  color = Ivory,
                )
                if (uiState.unreadCount > 0) {
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WarmGold,
                  ) {
                    Text(
                      text = stringResource(R.string.notifications_unread_badge, uiState.unreadCount),
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = ForestDark,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                  }
                }
              }
              Text(
                text = stringResource(R.string.push_default_title),
                style = MaterialTheme.typography.labelMedium,
                color = Champagne,
              )
            }

            if (uiState.unreadCount > 0) {
              IconButton(
                onClick = { viewModel.markAllRead() },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("mark_all_read_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DoneAll,
                  contentDescription = stringResource(R.string.notifications_mark_all_read),
                  tint = WarmGold,
                )
              }
            }

            if (uiState.notifications.isNotEmpty()) {
              IconButton(
                onClick = { showClearDialog = true },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("clear_all_notifications_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.DeleteSweep,
                  contentDescription = stringResource(R.string.notifications_clear_all),
                  tint = Ivory.copy(alpha = 0.85f),
                )
              }
            }
          }
          HorizontalDivider(color = WarmGold.copy(alpha = 0.35f), thickness = 1.dp)
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize()
          .padding(
            top = innerPadding.calculateTopPadding(),
            bottom = innerPadding.calculateBottomPadding(),
          ),
      contentAlignment = Alignment.TopCenter,
    ) {
      if (uiState.notifications.isEmpty()) {
        NotificationsEmptyState(
          modifier = Modifier.fillMaxSize().widthIn(max = 560.dp).padding(24.dp),
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("notifications_list"),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(uiState.notifications, key = { it.id }) { item ->
            NotificationHistoryCard(
              item = item,
              onClick = { if (!item.isRead) viewModel.markRead(item.id) },
              onDelete = { viewModel.deleteNotification(item.id) },
            )
          }
        }
      }
    }
  }

  if (showClearDialog) {
    AlertDialog(
      onDismissRequest = { showClearDialog = false },
      containerColor = Ivory,
      titleContentColor = ForestDark,
      textContentColor = Charcoal,
      title = {
        Text(
          text = stringResource(R.string.notifications_clear_dialog_title),
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Text(text = stringResource(R.string.notifications_clear_dialog_message))
      },
      confirmButton = {
        TextButton(
          onClick = {
            showClearDialog = false
            viewModel.clearAll()
          },
          modifier = Modifier.testTag("confirm_clear_notifications_button"),
        ) {
          Text(
            text = stringResource(R.string.notifications_clear_confirm),
            color = EmeraldDeep,
            fontWeight = FontWeight.Bold,
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearDialog = false }) {
          Text(
            text = stringResource(R.string.notifications_clear_cancel),
            color = Charcoal.copy(alpha = 0.75f),
          )
        }
      },
    )
  }
}

@Composable
private fun NotificationHistoryCard(
  item: PushNotificationEntity,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  val todayLabel = stringResource(R.string.notifications_today_prefix)
  val yesterdayLabel = stringResource(R.string.notifications_yesterday_prefix)
  val formattedTime =
    remember(item.receivedAtMillis, todayLabel, yesterdayLabel) {
      formatNotificationTimestamp(item.receivedAtMillis, todayLabel, yesterdayLabel)
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = if (item.isRead) Cream.copy(alpha = 0.72f) else Cream,
    border =
      BorderStroke(
        width = if (item.isRead) 1.dp else 1.5.dp,
        color = if (item.isRead) EmeraldDeep.copy(alpha = 0.14f) else WarmGold,
      ),
    shadowElevation = if (item.isRead) 1.dp else 4.dp,
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .testTag("notification_item_${item.id}"),
  ) {
    Row(
      modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier.size(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
              Brush.linearGradient(
                colors =
                  if (item.isRead) {
                    listOf(EmeraldDeep.copy(alpha = 0.12f), EmeraldRich.copy(alpha = 0.08f))
                  } else {
                    listOf(ForestDark, EmeraldDeep)
                  }
              )
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector =
            if (item.isRead) Icons.Rounded.Campaign else Icons.Rounded.NotificationsActive,
          contentDescription = null,
          tint = if (item.isRead) EmeraldDeep else WarmGold,
          modifier = Modifier.size(22.dp),
        )
      }

      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (!item.isRead) {
            Box(
              modifier = Modifier.size(8.dp).clip(CircleShape).background(WarmGold),
            )
          }
          Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (item.isRead) FontWeight.SemiBold else FontWeight.Bold,
            color = ForestDark,
          )
        }

        if (item.body.isNotBlank()) {
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text = item.body,
            style = MaterialTheme.typography.bodyMedium,
            color = Charcoal.copy(alpha = 0.88f),
          )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = formattedTime,
          style = MaterialTheme.typography.labelSmall,
          color = EmeraldDeep.copy(alpha = 0.72f),
        )
      }

      IconButton(
        onClick = onDelete,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Icon(
          imageVector = Icons.Outlined.DeleteOutline,
          contentDescription = stringResource(R.string.notifications_delete_item),
          tint = Charcoal.copy(alpha = 0.5f),
          modifier = Modifier.size(20.dp),
        )
      }
    }
  }
}

@Composable
private fun NotificationsEmptyState(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier =
        Modifier.size(88.dp)
          .clip(CircleShape)
          .background(
            Brush.radialGradient(
              colors = listOf(WarmGold.copy(alpha = 0.28f), EmeraldDeep.copy(alpha = 0.12f))
            )
          ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Outlined.NotificationsNone,
        contentDescription = null,
        tint = EmeraldDeep,
        modifier = Modifier.size(44.dp),
      )
    }

    Spacer(modifier = Modifier.height(20.dp))

    Text(
      text = stringResource(R.string.notifications_empty_title),
      style = MaterialTheme.typography.headlineSmall,
      fontWeight = FontWeight.Bold,
      color = ForestDark,
      textAlign = TextAlign.Center,
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
      text = stringResource(R.string.notifications_empty_subtitle),
      style = MaterialTheme.typography.bodyMedium,
      color = Charcoal.copy(alpha = 0.75f),
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(horizontal = 16.dp),
    )
  }
}

private fun formatNotificationTimestamp(
  timestampMillis: Long,
  todayLabel: String,
  yesterdayLabel: String,
): String {
  val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
  val dateFormat = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
  val date = Date(timestampMillis)
  val timeStr = timeFormat.format(date)

  return when {
    DateUtils.isToday(timestampMillis) -> "$todayLabel • $timeStr"
    isYesterday(timestampMillis) -> "$yesterdayLabel • $timeStr"
    else -> "${dateFormat.format(date)} • $timeStr"
  }
}

private fun isYesterday(timestampMillis: Long): Boolean {
  val yesterday =
    Calendar.getInstance().apply {
      add(Calendar.DAY_OF_YEAR, -1)
    }
  val target = Calendar.getInstance().apply { timeInMillis = timestampMillis }
  return yesterday.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
    yesterday.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
}
