package com.clearchain.app.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.clearchain.app.R
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.PickupRequest
import com.clearchain.app.domain.model.PickupRequestStatus
import com.clearchain.app.ui.theme.BadgeIconSize
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.CardAvatarSize
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.ExpiryColors
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.ItemThumbnailSize
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ThumbnailShape
import com.clearchain.app.util.DateTimeUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

/** A status-changing call on one pickup request that is waiting on the backend. */
enum class RequestAction { APPROVE, REJECT, MARK_READY, CANCEL, CONFIRM_PICKUP }

/** The destructive actions a card asks about before calling them. */
private enum class CardQuestion { REJECT, CANCEL }

/** Days within which a request's expiry date turns orange. */
private const val EXPIRY_SOON_DAYS = 3L

/**
 * One pickup request in a list, for the grocery or the NGO it's between, or for an admin (History):
 * - who it's with, and its status; for an admin, both parties ("Walmart, to AmericanRedCross")
 * - what food it holds, named on one line under the thumbnails
 * - while it's active, the pickup time, the expiry date and the handling notes; once it's finished, just the one
 *   date its details show
 * - the waiting line while it's the other side's turn, and the actions this [viewer] can take now. An admin's card
 *   shows who every active request waits on, adds [waitingDays] when given, shows its dispute's status, and has
 *   no actions.
 *
 * Reject and Cancel request ask first. While [pendingAction] runs, every button is off and its dialog spins.
 */
@Composable
fun RequestCard(
    request: PickupRequest,
    viewer: OrganizationType,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onApprove: () -> Unit = {},
    onReject: () -> Unit = {},
    onMarkReady: () -> Unit = {},
    onCancel: () -> Unit = {},
    onConfirmPickup: () -> Unit = {},
    pendingAction: RequestAction? = null,
    waitingDays: Int? = null
) {
    var question by rememberSaveable { mutableStateOf<CardQuestion?>(null) }
    DismissWhenFinished(pendingAction != null) { question = null }
    val status = requestStatusText(request, viewer)
    val isAdmin = viewer == OrganizationType.ADMIN
    // The NGO sees the grocery and the grocery the NGO; an admin's card leads with the grocery, the food's source.
    val otherName = if (viewer == OrganizationType.GROCERY) request.ngoLabel() else request.groceryLabel()
    val otherPicture = if (viewer == OrganizationType.GROCERY) {
        request.ngoProfilePictureUrl
    } else {
        request.groceryProfilePictureUrl
    }

    ClearChainCard(
        modifier = modifier,
        onClick = onOpen,
        onClickLabel = stringResource(R.string.cd_open_request_details)
    ) {
        Column(
            modifier = Modifier.padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(IconGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ListGap)
            ) {
                AvatarImage(
                    imageUrl = otherPicture,
                    name = otherName,
                    size = CardAvatarSize,
                    modifier = Modifier.clearAndSetSemantics {}
                )
                if (isAdmin) {
                    PartiesHead(request, Modifier.weight(1f))
                } else {
                    Text(
                        text = otherName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                PickupStatusBadge(request.status)
            }

            HorizontalDivider(thickness = BorderWidth, color = MaterialTheme.colorScheme.outlineVariant)
            if (request.items.isNotEmpty()) RequestItemsPreview(request, describeItems = false)
            Text(
                text = itemNames(request),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Where the food is, and how far the NGO has to go for it.
            if (viewer == OrganizationType.NGO) {
                GroceryLocationRow(location = request.groceryLocation, distanceKm = request.distanceKm)
            }

            if (request.status.isFinished) {
                CompactDetailRow(
                    icon = if (request.status == PickupRequestStatus.COMPLETED) {
                        Icons.Default.TaskAlt
                    } else {
                        Icons.AutoMirrored.Filled.Send
                    },
                    text = status.line,
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                CompactDetailRow(
                    icon = Icons.Default.AccessTime,
                    text = stringResource(
                        R.string.label_pickup_on_at,
                        DateTimeUtils.formatDate(request.pickupDate),
                        request.pickupTime
                    ),
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ExpiryDetailRow(request.listingExpiryDate)
                val notes = handlingNotes(request)
                if (notes.isNotEmpty()) {
                    CompactDetailRow(
                        icon = Icons.AutoMirrored.Filled.StickyNote2,
                        text = notes,
                        textColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // It's never an admin's turn, so an admin sees who every active request waits on.
            if (request.waitsOnOtherSide(viewer) || (isAdmin && !request.status.isFinished)) {
                val days = waitingDays?.takeIf { isAdmin }
                CompactDetailRow(
                    icon = Icons.Default.HourglassTop,
                    text = if (days == null) {
                        status.headline
                    } else {
                        "${status.headline} · ${pluralStringResource(R.plurals.duration_days, days, days)}"
                    },
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val dispute = if (isAdmin) disputeLabel(request.disputeStatus) else null
            if (dispute != null) {
                CompactDetailRow(
                    icon = Icons.Default.ReportProblem,
                    text = dispute,
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            RequestCardActions(
                request = request,
                viewer = viewer,
                pendingAction = pendingAction,
                onApprove = onApprove,
                onAskReject = { question = CardQuestion.REJECT },
                onMarkReady = onMarkReady,
                onAskCancel = { question = CardQuestion.CANCEL },
                onConfirmPickup = onConfirmPickup
            )
        }
    }

    when (question) {
        CardQuestion.REJECT -> ConfirmDialog(
            icon = Icons.Default.Cancel,
            title = stringResource(R.string.dialog_reject_title),
            message = stringResource(R.string.dialog_reject_message, request.ngoLabel()),
            confirmLabel = stringResource(R.string.reject),
            isDestructive = true,
            // Stays open and spinning until the call settles (DismissWhenFinished above).
            confirmLoading = pendingAction != null,
            onConfirm = onReject,
            onDismiss = { question = null }
        )
        CardQuestion.CANCEL -> ConfirmDialog(
            icon = Icons.Default.Cancel,
            title = stringResource(R.string.dialog_cancel_title),
            message = stringResource(R.string.dialog_cancel_message),
            confirmLabel = stringResource(R.string.cancel_request),
            isDestructive = true,
            confirmLoading = pendingAction != null,
            onConfirm = onCancel,
            onDismiss = { question = null }
        )
        null -> {}
    }
}

/**
 * An admin's head for [request]: the grocery's name over "to" the NGO's, read as one ("From Walmart to
 * AmericanRedCross").
 */
@Composable
private fun PartiesHead(request: PickupRequest, modifier: Modifier = Modifier) {
    val grocery = request.groceryLabel()
    val ngo = request.ngoLabel()
    val description = stringResource(R.string.cd_from_to, grocery, ngo)
    Column(modifier = modifier.clearAndSetSemantics { contentDescription = description }) {
        Text(
            text = grocery,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stringResource(R.string.label_to_party, ngo),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Where the dispute on a request stands, for an admin: open, resolved (either way) or dismissed. Null when there's
 * none, or for a status the app doesn't know.
 */
@Composable
private fun disputeLabel(disputeStatus: String?): String? = when (disputeStatus) {
    "open" -> stringResource(R.string.history_dispute_open)
    "resolved_ngo", "resolved_grocery" -> stringResource(R.string.history_dispute_resolved)
    "dismissed" -> stringResource(R.string.history_dispute_dismissed)
    else -> null
}

/** The food on [request], one name after another; a request made before carts has only its own title. */
private fun itemNames(request: PickupRequest): String =
    if (request.items.isEmpty()) {
        request.listingTitle
    } else {
        request.items.joinToString(", ") { it.listingTitle }
    }

/** The handling flags and the free-text note, joined with " · ", or "" when there are none. */
@Composable
private fun handlingNotes(request: PickupRequest): String = buildList {
    if (request.requiresRefrigeration) add(stringResource(R.string.note_needs_refrigeration))
    if (request.isFragile) add(stringResource(R.string.note_fragile_items))
    if (request.isHeavy) add(stringResource(R.string.note_heavy_load))
    request.notes?.takeIf { it.isNotBlank() }?.let { add(it) }
}.joinToString(" · ")

/** What [viewer] can do with [request] now, if anything. */
@Composable
private fun RequestCardActions(
    request: PickupRequest,
    viewer: OrganizationType,
    pendingAction: RequestAction?,
    onApprove: () -> Unit,
    onAskReject: () -> Unit,
    onMarkReady: () -> Unit,
    onAskCancel: () -> Unit,
    onConfirmPickup: () -> Unit
) {
    val idle = pendingAction == null
    when {
        viewer == OrganizationType.GROCERY && request.status == PickupRequestStatus.PENDING -> EqualOrStackedRow {
            ClearChainOutlinedButton(
                text = stringResource(R.string.reject),
                onClick = onAskReject,
                enabled = idle,
                icon = Icons.Default.Close,
                contentColor = MaterialTheme.colorScheme.error,
                fillMaxWidth = true
            )
            ClearChainButton(
                text = stringResource(R.string.approve),
                onClick = onApprove,
                enabled = idle,
                loading = pendingAction == RequestAction.APPROVE,
                icon = Icons.Default.Check
            )
        }
        viewer == OrganizationType.GROCERY && request.status == PickupRequestStatus.APPROVED -> ClearChainButton(
            text = stringResource(R.string.action_mark_ready),
            onClick = onMarkReady,
            enabled = idle,
            loading = pendingAction == RequestAction.MARK_READY,
            icon = Icons.Default.Check
        )
        viewer == OrganizationType.NGO && request.status == PickupRequestStatus.PENDING -> ClearChainOutlinedButton(
            text = stringResource(R.string.cancel_request),
            onClick = onAskCancel,
            enabled = idle,
            icon = Icons.Default.Cancel,
            contentColor = MaterialTheme.colorScheme.error,
            fillMaxWidth = true
        )
        viewer == OrganizationType.NGO && request.status == PickupRequestStatus.READY -> ClearChainButton(
            text = stringResource(R.string.action_confirm_pickup_photo),
            onClick = onConfirmPickup,
            enabled = idle,
            icon = Icons.Default.PhotoCamera
        )
    }
}

/**
 * A listing's expiry line, "Expires on Nov 17, 2026". The wording stays the same at any distance and only the
 * colour escalates: orange from three days out, red once it's past. [muted] keeps it grey, for a request that has
 * already finished. A missing date shows nothing.
 */
@Composable
fun ExpiryDetailRow(expiryDate: String?, muted: Boolean = false) {
    val expiry = expiryDate?.takeIf { it.isNotBlank() } ?: return

    val daysUntilExpiry: Long = remember(expiry) {
        try {
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(expiry)!!
            val today = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.time
            TimeUnit.MILLISECONDS.toDays(date.time - today.time)
        } catch (_: Exception) {
            Long.MAX_VALUE
        }
    }

    CompactDetailRow(
        icon = Icons.Default.CalendarToday,
        text = stringResource(R.string.listing_expires_on, DateTimeUtils.formatDate(expiry)),
        textColor = when {
            muted -> MaterialTheme.colorScheme.onSurfaceVariant
            daysUntilExpiry <= 0L -> MaterialTheme.colorScheme.error
            daysUntilExpiry <= EXPIRY_SOON_DAYS -> ExpiryColors.Soon
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    )
}

/** The grocery's town and how far it is, for the NGO. Shows nothing when neither is known. */
@Composable
private fun GroceryLocationRow(location: String?, distanceKm: Double?) {
    val place = location?.takeIf { it.isNotBlank() }
    if (place == null && distanceKm == null) return

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(IconGap)
    ) {
        if (place != null) {
            Icon(
                Icons.Default.Place,
                null,
                Modifier.size(DetailIconSize),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                place,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
        distanceKm?.let { km ->
            if (place != null) {
                Text(
                    "·",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.Default.NearMe,
                null,
                Modifier.size(BadgeIconSize),
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                stringResource(R.string.label_distance_km, km),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * Up to five thumbnails of a request's items, then a "+N" tile for the rest. [describeItems] names each picture by
 * its item; a caller that names the items in text beside them passes false, and the row is silent.
 */
@Composable
fun RequestItemsPreview(request: PickupRequest, describeItems: Boolean = true) {
    val visibleItems = request.items.take(5)
    val hiddenCount = request.items.size - visibleItems.size

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (describeItems) Modifier else Modifier.clearAndSetSemantics {}),
        horizontalArrangement = Arrangement.spacedBy(IconGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        visibleItems.forEach { item ->
            ProductThumbnail(
                imageUrl = item.listingPhotoUrl,
                contentDescription = if (describeItems) item.listingTitle else null,
                size = ItemThumbnailSize
            )
        }
        if (hiddenCount > 0) {
            Surface(
                modifier = Modifier.size(ItemThumbnailSize),
                shape = ThumbnailShape,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "+$hiddenCount",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
