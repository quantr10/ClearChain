package com.clearchain.app.presentation.navigation

import androidx.navigation.NavController
import com.clearchain.app.presentation.notifications.NotificationDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/**
 * The destination a tapped phone alert asked for, until a screen takes it. From a cold start, Splash takes it once
 * its session and verification gates have opened the dashboard; while the app runs, `NavGraph` takes it at once.
 */
object PendingAlertRoute {
    private val _route = MutableStateFlow<NotificationDestination?>(null)

    /** The pending destination, or null. */
    val route: StateFlow<NotificationDestination?> = _route.asStateFlow()

    /** Asks for [destination] to be opened. */
    fun post(destination: NotificationDestination) {
        _route.value = destination
    }

    /** Returns the pending destination and clears it. */
    fun take(): NotificationDestination? = _route.getAndUpdate { null }
}

/** Opens a notification's destination: a tab the way the bar does, anything else on top of the current screen. */
fun NavController.openNotificationDestination(destination: NotificationDestination) {
    if (destination.isTab) navigateToTab(destination.route) else navigate(destination.route)
}
