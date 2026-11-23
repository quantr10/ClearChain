package com.clearchain.app.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The app's snackbar: `inverse-on-surface` text on `inverse-surface`, with `shape-extra-small`
 * corners. A long message wraps onto as many lines as it needs rather than being cut off.
 */
@Composable
fun ClearChainSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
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
