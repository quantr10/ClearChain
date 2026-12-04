package com.clearchain.app.presentation.ngo.inventorydetail

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import com.clearchain.app.R
import com.clearchain.app.domain.model.InventoryItem
import com.clearchain.app.presentation.components.ClearChainButton
import com.clearchain.app.presentation.components.ClearChainSnackbarHost
import com.clearchain.app.presentation.components.FeedSheetHeader
import com.clearchain.app.presentation.components.launchSnackbar
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.HeaderPadding
import com.clearchain.app.ui.theme.LabelColors
import com.clearchain.app.ui.theme.ScreenHPadding
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The cache folder the shared label pictures go in; `res/xml/file_paths.xml` lets FileProvider serve it. */
private const val LABELS_DIR = "labels"

/** PNG is lossless, so the quality argument is ignored; 100 says so. */
private const val PNG_QUALITY = 100

/**
 * The item's QR label in a sheet, with a line on what it's for and Share label, which sends the label as a PNG to
 * print or keep. A share that fails says so inside the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrLabelSheet(item: InventoryItem, storeName: String?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val labelLayer = rememberGraphicsLayer()
    var sharing by remember { mutableStateOf(false) }
    val shareFailed = stringResource(R.string.snack_label_share_failed)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Box {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = ScreenHPadding)
                    .padding(bottom = HeaderPadding),
                verticalArrangement = Arrangement.spacedBy(CardPadding)
            ) {
                FeedSheetHeader(title = stringResource(R.string.qr_label_title), onClose = onDismiss)
                Text(
                    text = stringResource(R.string.qr_label_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                InventoryLabel(
                    item = item,
                    storeName = storeName,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .drawWithContent {
                            labelLayer.record { this@drawWithContent.drawContent() }
                            drawLayer(labelLayer)
                        }
                )
                ClearChainButton(
                    text = stringResource(R.string.btn_share_label),
                    onClick = {
                        if (!sharing) {
                            sharing = true
                            scope.launch {
                                val shared = runCatching {
                                    shareLabelPng(context, item.id, labelLayer.toImageBitmap())
                                }.getOrDefault(false)
                                sharing = false
                                if (!shared) launchSnackbar(snackbarHostState, shareFailed)
                            }
                        }
                    },
                    loading = sharing,
                    icon = Icons.Default.Share
                )
            }
            ClearChainSnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/**
 * Writes [bitmap] to `cache/labels/<itemId>.png` on white, so the corners outside the label's rounded card print
 * white, and opens the share sheet for it. False when the file couldn't be written or nothing could be started.
 */
suspend fun shareLabelPng(context: Context, itemId: String, bitmap: ImageBitmap): Boolean {
    val uri = withContext(Dispatchers.IO) {
        runCatching {
            val source = bitmap.asAndroidBitmap().let {
                // A hardware bitmap can't be drawn on a software canvas.
                if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it
            }
            val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
            Canvas(output).apply {
                drawColor(LabelColors.Paper.toArgb())
                drawBitmap(source, 0f, 0f, null)
            }
            val dir = File(context.cacheDir, LABELS_DIR).apply { mkdirs() }
            val file = File(dir, "$itemId.png")
            file.outputStream().use { output.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()
    } ?: return false
    return runCatching {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_item_label)))
    }.isSuccess
}
