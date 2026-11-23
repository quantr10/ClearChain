package com.clearchain.app.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.res.stringResource
import com.clearchain.app.R

/** How many frames a confirmed call gets to show as loading before it counts as over. */
private const val CALL_START_FRAMES = 3

/**
 * Asks before [itemName] leaves the cart. Once confirmed it stays open while the call is [loading], and closes
 * when the call ends, whether it worked or not.
 */
@Composable
fun RemoveFromCartDialog(itemName: String, loading: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    var confirmed by remember { mutableStateOf(false) }
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    DismissWhenFinished(loading, onDismiss)
    // A call that fails at once, as it does offline, can be over before a frame shows it loading.
    LaunchedEffect(confirmed, loading) {
        if (confirmed && !loading) {
            repeat(CALL_START_FRAMES) { withFrameNanos { } }
            latestOnDismiss()
        }
    }

    ConfirmDialog(
        onDismiss = onDismiss,
        icon = Icons.Default.Delete,
        title = stringResource(R.string.dialog_remove_from_cart_title),
        message = stringResource(R.string.dialog_remove_from_cart_message, itemName),
        confirmLabel = stringResource(R.string.cart_remove),
        dismissLabel = stringResource(R.string.cancel),
        isDestructive = true,
        confirmLoading = loading,
        onConfirm = {
            if (!confirmed) {
                confirmed = true
                onConfirm()
            }
        }
    )
}
