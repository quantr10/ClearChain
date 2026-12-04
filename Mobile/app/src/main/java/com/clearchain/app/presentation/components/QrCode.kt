package com.clearchain.app.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.clearchain.app.ui.theme.LabelColors
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlin.math.floor

/** Modules of blank paper kept around the code on every side, as the QR standard asks, so scanners find its edge. */
private const val QUIET_ZONE_MODULES = 4

/**
 * [content] as a QR code, [LabelColors.Ink] on [LabelColors.Paper] in both themes, with its quiet zone, filling
 * [modifier]'s square size. It isn't read: whatever holds it names it.
 */
@Composable
fun QrCode(content: String, modifier: Modifier = Modifier) {
    val matrix = remember(content) { encodeQr(content) }
    Canvas(modifier) {
        drawRect(LabelColors.Paper)
        if (matrix == null) return@Canvas
        val cells = matrix.width + QUIET_ZONE_MODULES * 2
        // Whole pixels per module, so neighbouring modules meet without hairlines between them.
        val module = floor(size.minDimension / cells)
        if (module < 1f) return@Canvas
        val originX = floor((size.width - module * cells) / 2f) + QUIET_ZONE_MODULES * module
        val originY = floor((size.height - module * cells) / 2f) + QUIET_ZONE_MODULES * module
        val moduleSize = Size(module, module)
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix[x, y]) {
                    drawRect(LabelColors.Ink, Offset(originX + x * module, originY + y * module), moduleSize)
                }
            }
        }
    }
}

/** One module per cell, with no margin of its own; null if [content] can't be encoded. */
private fun encodeQr(content: String): BitMatrix? = runCatching {
    QRCodeWriter().encode(
        content,
        BarcodeFormat.QR_CODE,
        0,
        0,
        mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 0)
    )
}.getOrNull()
