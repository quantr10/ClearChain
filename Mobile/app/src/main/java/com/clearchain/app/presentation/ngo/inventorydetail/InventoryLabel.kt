package com.clearchain.app.presentation.ngo.inventorydetail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.clearchain.app.R
import com.clearchain.app.domain.model.InventoryItem
import com.clearchain.app.presentation.components.QrCode
import com.clearchain.app.presentation.components.inventoryCategoryLabel
import com.clearchain.app.presentation.components.quantityText
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.CardShape
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.LabelColors
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.QrCodeSize
import com.clearchain.app.ui.theme.QrLabelWidth
import com.clearchain.app.ui.theme.WordmarkHeaderStyle
import com.clearchain.app.util.DateTimeUtils
import com.clearchain.app.util.InventoryLabelLink

/** How many characters of the item's id the label prints, for telling labels apart by eye. */
private const val SHORT_ID_LENGTH = 8

/**
 * The QR label as it prints, black on white in both themes and in the app's language: the mark, a code holding the
 * item's link, its name, quantity and category, expiry, where and when it came in, and a short id. The same
 * composable draws the sheet's preview and the shared PNG. It's read as one: "QR label for Bananas, …".
 */
@Composable
fun InventoryLabel(item: InventoryItem, storeName: String?, modifier: Modifier = Modifier) {
    val quantity = quantityText(item.quantity, item.unit)
    val category = inventoryCategoryLabel(item.category)
    val facts = if (category.isBlank()) quantity else "$quantity · $category"
    val expires = stringResource(R.string.listing_expires_on, DateTimeUtils.formatDate(item.expiryDate))
    val receivedOn = DateTimeUtils.formatDate(item.receivedAt)
    val source = storeName?.takeIf { it.isNotBlank() }
        ?.let { stringResource(R.string.label_from_received, it, receivedOn) }
        ?: stringResource(R.string.label_received_on, receivedOn)
    val description = listOf(stringResource(R.string.cd_qr_label_for, item.productName), facts, expires, source)
        .filter { it.isNotBlank() }
        .joinToString(", ")
    val titleSmall = MaterialTheme.typography.titleSmall

    Surface(
        modifier = modifier
            .width(QrLabelWidth)
            .clearAndSetSemantics { contentDescription = description },
        shape = CardShape,
        color = LabelColors.Paper,
        contentColor = LabelColors.Ink,
        border = BorderStroke(BorderWidth, LabelColors.Ink)
    ) {
        Column(
            modifier = Modifier.padding(CardPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(LabelGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LabelGap)
            ) {
                Icon(Icons.Default.Eco, contentDescription = null, modifier = Modifier.size(ControlIconSize))
                Text(
                    text = stringResource(R.string.app_name),
                    style = WordmarkHeaderStyle.copy(fontSize = titleSmall.fontSize, lineHeight = titleSmall.lineHeight)
                )
            }
            QrCode(content = InventoryLabelLink.uri(item.id), modifier = Modifier.size(QrCodeSize))
            Text(
                text = item.productName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            if (facts.isNotBlank()) {
                Text(text = facts, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
            Text(
                text = expires,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(text = source, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            Text(
                text = item.id.take(SHORT_ID_LENGTH).uppercase(),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
            )
        }
    }
}
