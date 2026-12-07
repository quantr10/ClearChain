package com.clearchain.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.clearchain.app.R
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.PhotoViewerBackground
import com.clearchain.app.ui.theme.PhotoViewerCloseIconSize
import com.clearchain.app.ui.theme.PhotoViewerContent
import com.clearchain.app.ui.theme.ScreenHPadding

/**
 * A photo filling the screen on black, with pinch-to-zoom and a close button. Screen readers name it by
 * [contentDescription], or as a proof photo when that's null.
 */
@Composable
fun FullPhotoDialog(
    photoUrl: String,
    onDismiss: () -> Unit,
    contentDescription: String? = null
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PhotoViewerBackground)
        ) {
            // Photo with pinch-to-zoom
            AsyncImage(
                model = photoUrl,
                contentDescription = contentDescription ?: stringResource(R.string.proof_photo),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY
                    )
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            if (scale > 1f) {
                                offsetX += pan.x
                                offsetY += pan.y
                            } else {
                                offsetX = 0f
                                offsetY = 0f
                            }
                        }
                    },
                contentScale = ContentScale.Fit
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(ScreenHPadding)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = PhotoViewerContent,
                    modifier = Modifier.size(PhotoViewerCloseIconSize)
                )
            }

            // Hint text
            if (scale == 1f) {
                Text(
                    text = stringResource(R.string.hint_pinch_to_zoom),
                    color = PhotoViewerContent.copy(alpha = Alpha.PhotoViewerHint),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(ScreenHPadding)
                )
            }
        }
    }
}
