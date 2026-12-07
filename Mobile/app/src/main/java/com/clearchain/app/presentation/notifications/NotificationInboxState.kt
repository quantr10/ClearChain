package com.clearchain.app.presentation.notifications

import com.clearchain.app.domain.model.AppNotification
import com.clearchain.app.domain.model.NotificationRetention

data class NotificationInboxState(
    val notifications: List<AppNotification> = emptyList(),
    val unreadCount: Int = 0,
    /** The server's retention window, so the list can say how far back it goes. */
    val retention: NotificationRetention = NotificationRetention(),
    /** The sync the screen starts with is running; with no cached rows, the list shows a spinner. */
    val isSyncing: Boolean = true,
    /** A pull to refresh is running. */
    val isRefreshing: Boolean = false,
    /** The last sync failed; with no cached rows, the list shows the error. */
    val syncFailed: Boolean = false
)
