package com.clearchain.app.presentation.ngo.inventory

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.clearchain.app.util.InventoryLabelLink
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Starts Google's code scanner for QR codes, which needs Google Play services and no camera permission. A ClearChain
 * label calls [onItem] with its item id, any other code [onNotALabel], and a scanner that can't start (no Play
 * services, or its module couldn't be downloaded) [onUnavailable]. A cancelled scan calls nothing.
 */
@Composable
fun rememberLabelScanner(
    onItem: (itemId: String) -> Unit,
    onNotALabel: () -> Unit,
    onUnavailable: () -> Unit
): () -> Unit {
    val context = LocalContext.current
    val currentOnItem by rememberUpdatedState(onItem)
    val currentOnNotALabel by rememberUpdatedState(onNotALabel)
    val currentOnUnavailable by rememberUpdatedState(onUnavailable)
    return remember<() -> Unit>(context) {
        {
            val options = GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .enableAutoZoom()
                .build()
            GmsBarcodeScanning.getClient(context, options)
                .startScan()
                .addOnSuccessListener { barcode ->
                    val itemId = barcode.rawValue?.let(InventoryLabelLink::parse)
                    if (itemId != null) currentOnItem(itemId) else currentOnNotALabel()
                }
                // A cancelled scan reaches neither listener.
                .addOnFailureListener { currentOnUnavailable() }
        }
    }
}
