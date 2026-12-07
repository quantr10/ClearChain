package com.clearchain.app.presentation.notifications

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearchain.app.R
import com.clearchain.app.data.local.entity.toDomain
import com.clearchain.app.data.remote.dto.toEntity
import com.clearchain.app.data.remote.signalr.SignalRService
import com.clearchain.app.domain.repository.NotificationRepository
import com.clearchain.app.util.UiEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@HiltViewModel
class NotificationInboxViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notificationRepository: NotificationRepository,
    private val signalRService: SignalRService
) : ViewModel() {

    private val _state = MutableStateFlow(NotificationInboxState())
    val state: StateFlow<NotificationInboxState> = _state.asStateFlow()

    private val _uiEvent = Channel<UiEvent>()
    val uiEvent = _uiEvent.receiveAsFlow()

    init {
        viewModelScope.launch {
            combine(
                notificationRepository.observeAll(),
                notificationRepository.observeUnreadCount()
            ) { notifications, unreadCount -> notifications to unreadCount }
                .collect { (notifications, unreadCount) ->
                    // Copied onto current state rather than replacing it: the retention window
                    // comes from sync, and rebuilding the state here would drop it on every
                    // Room emission.
                    _state.update {
                        it.copy(notifications = notifications, unreadCount = unreadCount)
                    }
                }
        }

        // Catches up on anything that arrived while the app was closed, or whose push was
        // dropped — neither reaches FCMService, so Room alone would be missing it.
        syncQuietly()

        // While the inbox is open, a notification should appear as it is sent rather than on the
        // next manual refresh.
        viewModelScope.launch {
            signalRService.notificationReceived.collect { notification ->
                notificationRepository.insert(notification.toEntity().toDomain())
            }
        }
    }

    /** The sync the screen starts with: no indicator, and a failure only shows when there's nothing cached. */
    private fun syncQuietly() {
        viewModelScope.launch {
            val result = notificationRepository.sync()
            _state.update {
                it.copy(
                    retention = result.getOrNull() ?: it.retention,
                    isSyncing = false,
                    syncFailed = result.isFailure
                )
            }
        }
    }

    /** A pull to refresh, or Try again: shows the indicator, and says so when it fails. */
    fun refresh() {
        if (_state.value.isRefreshing) return
        viewModelScope.launch {
            _state.update { it.copy(isRefreshing = true) }
            val result = notificationRepository.sync()
            _state.update {
                it.copy(
                    retention = result.getOrNull() ?: it.retention,
                    isSyncing = false,
                    isRefreshing = false,
                    syncFailed = result.isFailure
                )
            }
            if (result.isFailure) {
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.error_refresh_notifications)))
            }
        }
    }

    fun markAsRead(id: String) {
        viewModelScope.launch { notificationRepository.markAsRead(id) }
    }

    fun markAllAsRead() {
        viewModelScope.launch {
            notificationRepository.markAllAsRead().onFailure {
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.error_mark_all_read_failed)))
            }
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            notificationRepository.clearAll().onFailure {
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.error_clear_notifications_failed)))
            }
        }
    }
}
