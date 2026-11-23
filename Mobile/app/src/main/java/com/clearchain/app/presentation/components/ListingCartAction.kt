package com.clearchain.app.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.CartItemData
import com.clearchain.app.domain.model.Listing
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.ButtonShape
import com.clearchain.app.ui.theme.ControlHeight
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.ControlPadding
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.MinTouchTarget
import com.clearchain.app.ui.theme.OverlayElevation
import com.clearchain.app.ui.theme.QuantityMinWidth
import com.clearchain.app.util.HapticUtils

/**
 * Screen-wide touch signal used to collapse an expanded cart stepper: every touch-down
 * anywhere on screen bumps `tick`, and carries the position + root coordinate space so a
 * listener can tell whether that touch landed on its own stepper (and should be ignored).
 */
data class GlobalTouch(
    val tick: Int,
    val position: Offset?,
    val rootCoordinates: LayoutCoordinates?
)

/** Records touches for [GlobalTouch]; attach it to the screen's root with [trackGlobalTouch]. */
@Stable
class GlobalTouchTracker {
    internal var tick by mutableIntStateOf(0)
    internal var position by mutableStateOf<Offset?>(null)
    internal var rootCoordinates by mutableStateOf<LayoutCoordinates?>(null)

    val current: GlobalTouch get() = GlobalTouch(tick, position, rootCoordinates)
}

@Composable
fun rememberGlobalTouchTracker(): GlobalTouchTracker = remember { GlobalTouchTracker() }

fun Modifier.trackGlobalTouch(tracker: GlobalTouchTracker): Modifier = this
    .onGloballyPositioned { tracker.rootCoordinates = it }
    .pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val down = event.changes.firstOrNull { it.changedToDown() }
                if (down != null) {
                    tracker.position = down.position
                    tracker.tick++
                }
            }
        }
    }

/** Whether a cart control shows its stepper. Hoist it when the layout around it depends on that. */
@Stable
class CartActionState {
    var expanded: Boolean by mutableStateOf(false)
        internal set
}

/** The [CartActionState] of one listing's cart control, starting collapsed. */
@Composable
fun rememberCartActionState(listingId: String): CartActionState = remember(listingId) { CartActionState() }

/**
 * A listing's cart control: a labelled Add button, then a chip with the quantity in the cart. The chip opens into a
 * stepper and a bin, as adding does, and closes on the next touch outside them. The bin asks before it removes.
 * [enabled] covers the other listings waiting on a cart call, and [loading] this listing's own. [overPhoto] lifts
 * the button and the chip off what's behind them.
 */
@Composable
fun ListingCartAction(
    listing: Listing,
    cartItem: CartItemData?,
    enabled: Boolean,
    globalTouch: GlobalTouch,
    onAddToCart: (String) -> Unit,
    onIncrementCartItem: (String) -> Unit,
    onDecrementCartItem: (String) -> Unit,
    onRemoveFromCart: (String) -> Unit,
    modifier: Modifier = Modifier,
    availableQuantity: Int = listing.quantity,
    loading: Boolean = false,
    state: CartActionState = rememberCartActionState(listing.id),
    overPhoto: Boolean = true
) {
    var expandTick by remember(listing.id) { mutableIntStateOf(0) }
    var expandedBounds by remember(listing.id) { mutableStateOf<Rect?>(null) }
    // Outside the three forms below, so it outlives the item leaving the cart.
    var confirmingRemoval by remember(listing.id) { mutableStateOf(false) }
    // The buttons answer touches this far outside their edges.
    val touchMargin = with(LocalDensity.current) { ((MinTouchTarget - ControlHeight) / 2).toPx() }

    fun expand() {
        expandTick = globalTouch.tick
        state.expanded = true
    }

    LaunchedEffect(globalTouch.tick) {
        if (state.expanded && globalTouch.tick != expandTick) {
            expandTick = globalTouch.tick
            val position = globalTouch.position
            val bounds = expandedBounds?.inflate(touchMargin)
            val touchedControl = position != null && bounds != null && bounds.contains(position)
            if (!touchedControl) {
                state.expanded = false
            }
        }
    }

    when {
        cartItem == null || cartItem.requestedQuantity <= 0 -> CartActionButton(
            icon = Icons.Default.Add,
            label = stringResource(R.string.cart_add_short),
            name = stringResource(R.string.cd_add_to_cart, listing.title),
            contentColor = MaterialTheme.colorScheme.primary,
            onClick = {
                onAddToCart(listing.id)
                expand()
            },
            enabled = enabled && availableQuantity > 0,
            loading = loading,
            overPhoto = overPhoto,
            modifier = modifier
        )
        state.expanded -> Row(
            modifier = modifier.onGloballyPositioned { coordinates ->
                expandedBounds = globalTouch.rootCoordinates?.localBoundingBoxOf(coordinates)
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(IconGap)
        ) {
            ClearChainQuantityStepper(
                quantity = cartItem.requestedQuantity,
                unit = listing.unit,
                itemName = listing.title,
                canIncrement = cartItem.requestedQuantity < availableQuantity,
                enabled = enabled,
                onDecrement = { onDecrementCartItem(listing.id) },
                onIncrement = { onIncrementCartItem(listing.id) },
                modifier = Modifier.weight(1f, fill = false),
                loading = loading
            )
            ClearChainActionIconButton(
                icon = Icons.Default.Delete,
                contentDescription = stringResource(R.string.cd_cart_remove, listing.title),
                onClick = { confirmingRemoval = true },
                tint = MaterialTheme.colorScheme.error,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                enabled = enabled && !loading
            )
        }
        else -> CartActionButton(
            icon = Icons.Default.ShoppingCart,
            label = "${cartItem.requestedQuantity} ${listing.unit}",
            name = stringResource(
                R.string.cd_cart_quantity,
                listing.title,
                cartItem.requestedQuantity,
                listing.unit
            ),
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = { expand() },
            enabled = enabled,
            loading = loading,
            overPhoto = overPhoto,
            modifier = modifier
        )
    }

    if (confirmingRemoval) {
        RemoveFromCartDialog(
            itemName = listing.title,
            loading = loading,
            onConfirm = {
                state.expanded = false
                onRemoveFromCart(listing.id)
            },
            onDismiss = { confirmingRemoval = false }
        )
    }
}

/** The collapsed cart control, named [name]: an icon and [label] on a bordered surface. */
@Composable
private fun CartActionButton(
    icon: ImageVector,
    label: String,
    name: String,
    contentColor: Color,
    onClick: () -> Unit,
    enabled: Boolean,
    loading: Boolean,
    overPhoto: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shownColor = if (enabled || loading) contentColor else contentColor.copy(alpha = Alpha.Disabled)
    // Keeps the layout at the control's own size; Compose widens the touch area to 48.dp on its own.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Surface(
            onClick = {
                if (!loading) {
                    HapticUtils.tick(context)
                    onClick()
                }
            },
            modifier = modifier
                .heightIn(min = ControlHeight)
                .widthIn(min = QuantityMinWidth)
                .then(if (overPhoto) Modifier.shadow(OverlayElevation, ButtonShape) else Modifier)
                .semantics {
                    contentDescription = name
                    role = Role.Button
                },
            enabled = enabled || loading,
            shape = ButtonShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(BorderWidth, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = ControlPadding, vertical = LabelGap)
                    .clearAndSetSemantics { },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IconGap, Alignment.CenterHorizontally)
            ) {
                if (loading) {
                    InlineSpinner(color = contentColor)
                } else {
                    Icon(icon, contentDescription = null, Modifier.size(ControlIconSize), tint = shownColor)
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = shownColor
                    )
                }
            }
        }
    }
}
