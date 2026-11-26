package com.clearchain.app.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * The app's snackbar: `inverse-on-surface` text on `inverse-surface`, with `shape-extra-small`
 * corners. A long message wraps onto as many lines as it needs rather than being cut off.
 *
 * It also shows a message posted to [LandingMessages], once its screen is fully on screen.
 */
@Composable
fun ClearChainSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, hostState) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            LandingMessages.pending.filterNotNull().collect { message ->
                if (LandingMessages.pending.compareAndSet(message, null)) {
                    launchSnackbar(hostState, message)
                }
            }
        }
    }
    SnackbarHost(hostState, modifier) { data ->
        Snackbar(
            snackbarData = data,
            shape = MaterialTheme.shapes.extraSmall,
            containerColor = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface
        )
    }
}

/**
 * Shows [message] without waiting for it, in place of the snackbar on screen. The screens' event channels have no
 * buffer, so a collector that waits for a snackbar holds up the next event until the snackbar goes.
 */
fun CoroutineScope.launchSnackbar(hostState: SnackbarHostState, message: String): Job = launch {
    hostState.currentSnackbarData?.dismiss()
    hostState.showSnackbar(message)
}

/**
 * A message for the screen the user lands on after the one sending it closes. Post it right after the navigation
 * call, never before: the screen being left has then dropped below resumed, so only the next resumed
 * [ClearChainSnackbarHost] shows it, once.
 */
object LandingMessages {
    internal val pending = MutableStateFlow<String?>(null)

    /** Replaces any message still waiting. */
    fun post(message: String) {
        pending.value = message
    }
}
