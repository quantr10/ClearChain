package com.clearchain.app.presentation.ngo.cart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.CartGroupData
import com.clearchain.app.data.remote.dto.CartItemData
import com.clearchain.app.presentation.components.daysUntil
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.IconGap
import java.text.NumberFormat
import java.util.Locale

private const val STATUS_OPEN = "open"
private const val STATUS_EXPIRED = "expired"

/** Why a cart item can't be requested as it is. */
internal sealed interface CartItemNote {
    /** Its expiry date has passed. */
    data object Expired : CartItemNote

    /** Its listing was taken down, or is no longer on offer. */
    data object Unavailable : CartItemNote

    /** Nothing is left of its listing. */
    data object NoneLeft : CartItemNote

    /** More is in the cart than the [quantity] left. */
    data class OnlyLeft(val quantity: String) : CartItemNote

    /** A [reason] only the server knows, in English. */
    data class Other(val reason: String) : CartItemNote
}

/**
 * Why this item can't be requested, or null when it can. Worked out from the item's own fields rather
 * than from the server's reason, so it's in the app's language.
 */
internal fun CartItemData.note(): CartItemNote? = when {
    isValid -> null
    status.equals(STATUS_EXPIRED, ignoreCase = true) || expiryDate?.let { daysUntil(it) < 0 } == true ->
        CartItemNote.Expired
    !status.equals(STATUS_OPEN, ignoreCase = true) -> CartItemNote.Unavailable
    maxQuantity <= 0 -> CartItemNote.NoneLeft
    requestedQuantity > maxQuantity -> CartItemNote.OnlyLeft(shortNumber(maxQuantity))
    else -> invalidReason?.takeIf { it.isNotBlank() }?.let { CartItemNote.Other(it) }
}

/** [value] in the app's language, with no decimals when it has none. */
private fun shortNumber(value: Double): String =
    NumberFormat.getNumberInstance(Locale.getDefault())
        .apply { isGroupingUsed = false }
        .format(value)

/** The note as it's shown under the item, whose quantity is in [unit]. */
@Composable
internal fun CartItemNote.text(unit: String): String = when (this) {
    CartItemNote.Expired -> stringResource(R.string.listing_expired_label)
    CartItemNote.Unavailable -> stringResource(R.string.cart_note_unavailable)
    CartItemNote.NoneLeft -> stringResource(R.string.cart_note_none_left)
    is CartItemNote.OnlyLeft -> stringResource(R.string.cart_note_only_left, quantity, unit)
    is CartItemNote.Other -> reason
}

/** Says what stops [group] from being requested; draws nothing when no item is noted. */
@Composable
internal fun FixMarkedItemsLine(group: CartGroupData, modifier: Modifier = Modifier) {
    val markedCount = group.items.count { it.note() != null }
    if (markedCount == 0) return
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(IconGap)
    ) {
        Icon(
            Icons.Outlined.Info,
            contentDescription = null,
            modifier = Modifier.size(DetailIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            pluralStringResource(R.plurals.cart_fix_marked, markedCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
