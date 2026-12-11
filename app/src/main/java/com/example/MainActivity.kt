package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.notifications.PushNotificationHelper
import com.example.notifications.data.PushNotificationRepository
import com.example.notifications.ui.NotificationsScreen
import com.example.notifications.ui.NotificationsViewModel
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  private val notificationsViewModel: NotificationsViewModel by viewModels()
  private var showNotificationsScreen by mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(Color.parseColor("#082F25")),
      navigationBarStyle =
        SystemBarStyle.light(
          scrim = Color.parseColor("#F8F5EC"),
          darkScrim = Color.parseColor("#082F25"),
        ),
    )

    handleNotificationIntent(intent)

    setContent {
      MyApplicationTheme {
        val uiState by notificationsViewModel.uiState.collectAsStateWithLifecycle()

        Box(modifier = Modifier.fillMaxSize()) {
          MasjidWebViewScreen(
            unreadNotificationCount = uiState.unreadCount,
            isNotificationsOpen = showNotificationsScreen,
            onOpenNotifications = { showNotificationsScreen = true },
            modifier = Modifier.fillMaxSize(),
          )

          AnimatedVisibility(
            visible = showNotificationsScreen,
            enter = slideInHorizontally { it } + fadeIn(),
            exit = slideOutHorizontally { it } + fadeOut(),
          ) {
            NotificationsScreen(
              viewModel = notificationsViewModel,
              onBack = { showNotificationsScreen = false },
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleNotificationIntent(intent)
  }

  override fun onResume() {
    super.onResume()
    notificationsViewModel.refreshFromTray()
  }

  private fun handleNotificationIntent(launchIntent: Intent?) {
    val info = PushNotificationHelper.consumeLaunchIntent(launchIntent) ?: return
    showNotificationsScreen = true

    lifecycleScope.launch(Dispatchers.IO) {
      PushNotificationHelper.syncActiveTrayNotifications(applicationContext)
      if (!info.title.isNullOrBlank() || !info.body.isNullOrBlank()) {
        PushNotificationRepository(applicationContext).saveIncomingNotification(
          messageKey = info.messageKey,
          title = info.title.orEmpty(),
          body = info.body.orEmpty(),
          receivedAtMillis = info.sentTimeMillis,
        )
      }
    }
  }
}
