package com.clearchain.app.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.clearchain.app.R
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.ButtonShape
import com.clearchain.app.ui.theme.ControlHeight
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.ControlPadding
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.QuantityMinWidth
import com.clearchain.app.util.HapticUtils

/**
 * "−", the quantity of [itemName] in the cart, and "+". By default "−" stops at one, because removing an item is a
 * control of its own that asks first. While [loading], the quantity is a spinner and both buttons wait.
 */
@Composable
fun ClearChainQuantityStepper(
    quantity: Int,
    unit: String,
    itemName: String,
    canIncrement: Boolean,
    enabled: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    canDecrement: Boolean = quantity > 1,
    loading: Boolean = false
) {
    val quantityText = "$quantity $unit"
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(IconGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepperButton(
            icon = Icons.Default.Remove,
            contentDescription = stringResource(R.string.cd_cart_decrease, itemName),
            onClick = onDecrement,
            enabled = enabled && canDecrement && !loading
        )
        Surface(
            modifier = Modifier
                .weight(1f, fill = false)
                .heightIn(min = ControlHeight)
                .widthIn(min = QuantityMinWidth)
                // Set here rather than on the text, so it's still there while the spinner is.
                .clearAndSetSemantics {
                    contentDescription = quantityText
                    liveRegion = LiveRegionMode.Polite
                },
            shape = ButtonShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(BorderWidth, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (loading) {
                    InlineSpinner()
                } else {
                    Text(
                        text = quantityText,
                        modifier = Modifier.padding(horizontal = ControlPadding, vertical = LabelGap),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = if (enabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = Alpha.Disabled)
                        }
                    )
                }
            }
        }
        StepperButton(
            icon = Icons.Default.Add,
            contentDescription = stringResource(R.string.cd_cart_increase, itemName),
            onClick = onIncrement,
            enabled = enabled && canIncrement && !loading
        )
    }
}

@Composable
private fun StepperButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    enabled: Boolean
) {
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        onClick = {
            HapticUtils.tick(context)
            onClick()
        },
        modifier = Modifier.size(ControlHeight),
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = BorderWidth,
            color = if (enabled) {
                primary.copy(alpha = Alpha.StepperBorder)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(ControlIconSize),
                tint = if (enabled) {
                    primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = Alpha.Disabled)
                }
            )
        }
    }
}
