package com.example.notifications.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.notifications.PushNotificationHelper
import com.example.notifications.data.PushNotificationEntity
import com.example.notifications.data.PushNotificationRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotificationsUiState(
  val notifications: List<PushNotificationEntity> = emptyList(),
  val unreadCount: Int = 0,
)

class NotificationsViewModel(application: Application) : AndroidViewModel(application) {
  private val repository = PushNotificationRepository(application)

  val uiState: StateFlow<NotificationsUiState> =
    combine(repository.allNotifications, repository.unreadCount) { items, unread ->
        NotificationsUiState(notifications = items, unreadCount = unread)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = NotificationsUiState(),
      )

  fun refreshFromTray() {
    viewModelScope.launch(Dispatchers.IO) {
      PushNotificationHelper.syncActiveTrayNotifications(getApplication())
    }
  }

  fun markRead(id: Long) {
    viewModelScope.launch(Dispatchers.IO) { repository.markRead(id) }
  }

  fun markAllRead() {
    viewModelScope.launch(Dispatchers.IO) { repository.markAllRead() }
  }

  fun deleteNotification(id: Long) {
    viewModelScope.launch(Dispatchers.IO) { repository.deleteById(id) }
  }

  fun clearAll() {
    viewModelScope.launch(Dispatchers.IO) { repository.clearAll() }
  }
}
