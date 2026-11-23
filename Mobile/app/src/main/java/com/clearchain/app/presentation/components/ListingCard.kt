package com.clearchain.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.clearchain.app.R
import com.clearchain.app.domain.model.*
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.BadgeIconSize
import com.clearchain.app.ui.theme.BadgeVPadding
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.ControlPadding
import com.clearchain.app.ui.theme.ExpiryColors
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ListingPhotoHeight
import com.clearchain.app.ui.theme.PhotoPlaceholderIconSize
import com.clearchain.app.util.DateTimeUtils
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

@Composable
fun ListingCard(
    listing: Listing,
    modifier: Modifier = Modifier,
    showGroceryInfo: Boolean = false,
    showPickupTime: Boolean = true,
    onClick: (() -> Unit)? = null,
    cartAction: (@Composable () -> Unit)? = null,
    secondaryActions: (@Composable RowScope.() -> Unit)? = null,
    topRightAction: (@Composable () -> Unit)? = null,
    onGroceryAvatarClick: (() -> Unit)? = null
) {
    val daysUntilExpiry: Long = remember(listing.expiryDate) { daysUntil(listing.expiryDate) }
    val expiryColor = expiryTextColor(daysUntilExpiry)
    val expiryText = expiryLabel(daysUntilExpiry, listing.expiryDate)

    ClearChainCard(modifier = modifier, onClick = onClick) {
        Column {
            // ── Image ────────────────────────────────────────────────────────
            val imageUrl = listing.imageUrl?.takeIf { it.isNotBlank() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ListingPhotoHeight)
            ) {
                if (imageUrl != null) {
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(imageUrl).crossfade(true).build(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        loading = { FoodImagePlaceholder(Modifier.fillMaxSize()) },
                        error = { FoodImagePlaceholder(Modifier.fillMaxSize()) }
                    )
                } else {
                    FoodImagePlaceholder(Modifier.fillMaxSize())
                }

                ExpiryUrgencyBanner(daysUntilExpiry, Modifier.align(Alignment.BottomCenter))

                // Status badge overlay (top-right)
                Box(modifier = Modifier.align(Alignment.TopEnd).padding(ListGap)) {
                    ListingStatusBadge(listing.status)
                }

                // Grocery avatar (bottom-left, Browse mode only)
                if (onGroceryAvatarClick != null) {
                    OverlayAvatar(
                        imageUrl = listing.groceryProfilePictureUrl,
                        name = listing.groceryName,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(ListGap),
                        onClick = onGroceryAvatarClick
                    )
                }

                // Cart action (bottom-right, Browse mode only)
                if (cartAction != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(ListGap)
                    ) {
                        cartAction()
                    }
                }
            }

            // ── Content ──────────────────────────────────────────────────────
            Column(
                modifier = Modifier.padding(CardPadding),
                verticalArrangement = Arrangement.spacedBy(IconGap)
            ) {
                // Name + category, the category below when they don't fit; topRightAction on the right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(IconGap),
                        verticalArrangement = Arrangement.spacedBy(LabelGap),
                        itemVerticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = listing.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        CategoryBadge(listing.category)
                    }
                    topRightAction?.invoke()
                }

                if (listing.description.isNotBlank()) {
                    Text(
                        listing.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                CompactDetailRow(
                    icon = Icons.Default.Scale,
                    text = "${listing.quantity} ${listing.unit}",
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant
                )

                CompactDetailRow(
                    icon = Icons.Default.CalendarToday,
                    text = expiryText,
                    textColor = expiryColor
                )

                val hours = listingHours(listing)
                if (showPickupTime && hours != null) {
                    CompactDetailRow(
                        icon = Icons.Default.Schedule,
                        text = hours,
                        textColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (showGroceryInfo) {
                    val grocery = if (listing.location.isBlank()) {
                        listing.groceryName
                    } else {
                        stringResource(R.string.listing_by_grocery, listing.groceryName, listing.location)
                    }
                    val distance = listing.distanceKm?.let { stringResource(R.string.distance_km_away, it) }
                    CompactDetailRow(
                        icon = Icons.Default.Storefront,
                        text = listOfNotNull(grocery, distance).joinToString(" · "),
                        textColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    listing.distanceKm?.let { DistanceBadge(it) }
                }

                secondaryActions?.let {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                        content = it
                    )
                }
            }
        }
    }
}

/**
 * When [listing] can be picked up: the grocery's hours, or else the listing's own window, or null
 * when it has neither.
 */
internal fun listingHours(listing: Listing): String? {
    val window = listOf(listing.pickupTimeStart, listing.pickupTimeEnd)
    return listing.groceryHours?.takeIf { it.isNotBlank() }
        ?: window.joinToString(" - ").takeIf { window.none { time -> time.isBlank() } }
}

// ── Expiry, shared with InventoryItemCard ────────────────────────────────────

/** Whole days from today to [date] (yyyy-MM-dd, time ignored); [Long.MAX_VALUE] when unparseable. */
internal fun daysUntil(date: String): Long =
    try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(date)!!
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.time
        TimeUnit.MILLISECONDS.toDays(parsed.time - today.time)
    } catch (_: Exception) {
        Long.MAX_VALUE
    }

@Composable
internal fun expiryTextColor(daysUntilExpiry: Long): Color = when {
    daysUntilExpiry <= 0L -> MaterialTheme.colorScheme.error
    daysUntilExpiry <= 3L -> ExpiryColors.Soon
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
internal fun expiryLabel(daysUntilExpiry: Long, date: String): String = when {
    daysUntilExpiry < 0 -> stringResource(R.string.listing_expired_label)
    daysUntilExpiry == 0L -> stringResource(R.string.listing_expires_today)
    daysUntilExpiry == 1L -> stringResource(R.string.listing_expires_tomorrow)
    daysUntilExpiry in 2..3 -> stringResource(R.string.listing_expires_in_days, daysUntilExpiry.toInt())
    else -> stringResource(R.string.listing_expires_on, DateTimeUtils.formatDate(date))
}

/**
 * The full-width strip across the bottom of a card's photo once food is three days or less
 * from expiry; draws nothing before that.
 */
@Composable
internal fun ExpiryUrgencyBanner(daysUntilExpiry: Long, modifier: Modifier = Modifier) {
    val text = when {
        daysUntilExpiry < 0L -> stringResource(R.string.listing_expired_label)
        daysUntilExpiry == 0L -> stringResource(R.string.listing_expires_today)
        daysUntilExpiry == 1L -> stringResource(R.string.listing_expires_tomorrow)
        daysUntilExpiry <= 3L -> stringResource(R.string.listing_expiring_soon)
        else -> return
    }
    val color = when {
        daysUntilExpiry <= 0L -> ExpiryColors.BannerExpired
        daysUntilExpiry == 1L -> ExpiryColors.BannerTomorrow
        else -> ExpiryColors.BannerSoon
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(color)
            .padding(vertical = LabelGap),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = ExpiryColors.OnBanner
        )
    }
}

@Composable
internal fun FoodImagePlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Default.PhotoCamera,
            contentDescription = null,
            modifier = Modifier.size(PhotoPlaceholderIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = Alpha.PhotoPlaceholder)
        )
    }
}

@Composable
private fun DistanceBadge(km: Double) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(50)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ControlPadding, vertical = BadgeVPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BadgeVPadding)
        ) {
            Icon(
                Icons.Default.NearMe,
                contentDescription = null,
                modifier = Modifier.size(BadgeIconSize),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                stringResource(R.string.distance_km_away, km),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
