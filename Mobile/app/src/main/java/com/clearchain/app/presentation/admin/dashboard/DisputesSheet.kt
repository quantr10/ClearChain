package com.clearchain.app.presentation.admin.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.AdminAlertItem
import com.clearchain.app.presentation.components.EmptyState
import com.clearchain.app.presentation.components.FeedSheetHeader
import com.clearchain.app.presentation.components.PagedFeedFooter
import com.clearchain.app.presentation.dispute.NgoDisputeReason
import com.clearchain.app.ui.theme.ActivityDiscSize
import com.clearchain.app.ui.theme.BadgeVPadding
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.HeaderPadding
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.MinTouchTarget
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.StatusColors
import com.clearchain.app.ui.theme.ThumbnailShape
import com.clearchain.app.ui.theme.TileGap
import com.clearchain.app.util.DateTimeUtils
import com.clearchain.app.util.PagedFeed

/**
 * Every open dispute, a page at a time, opened from the dashboard's "open disputes" row. A row
 * opens the request, where the admin resolves the dispute.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisputesSheet(
    feed: PagedFeed<AdminAlertItem>,
    onLoadMore: () -> Unit,
    onOpenRequest: (requestId: String) -> Unit,
    onDismiss: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ScreenHPadding)
                .padding(bottom = HeaderPadding)
        ) {
            FeedSheetHeader(
                title = stringResource(R.string.sheet_open_disputes),
                onClose = onDismiss,
                extra = { AlertCountPill(feed.total) }
            )
            if (feed.items.isEmpty() && !feed.isLoading) {
                // The last one was resolved while the sheet was open.
                EmptyState(
                    icon = Icons.Default.CheckCircle,
                    title = stringResource(R.string.disputes_none_open)
                )
            } else {
                LazyColumn(state = listState) {
                    itemsIndexed(feed.items, key = { _, alert -> alert.id }) { index, alert ->
                        if (index > 0) {
                            HorizontalDivider(thickness = BorderWidth, color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        DisputeRow(alert = alert, onOpenRequest = onOpenRequest)
                    }
                    item { PagedFeedFooter(feed, onLoadMore) }
                }
            }
        }
    }
}

/**
 * One open dispute: its reason, the NGO's statement and how long ago it was opened, read as one
 * item. Tapping it opens the request; without a request id it's plain text.
 */
@Composable
fun DisputeRow(
    alert: AdminAlertItem,
    onOpenRequest: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val reason = alert.reason?.takeIf { it.isNotBlank() }?.let { NgoDisputeReason.label(it) }
        ?: stringResource(R.string.dispute_title)
    val onClick = alert.openAction(onOpenRequest)
    val clickLabel = stringResource(R.string.cd_open_request_details)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(ThumbnailShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClickLabel = clickLabel, onClick = onClick)
                } else {
                    Modifier.semantics(mergeDescendants = true) {}
                }
            )
            .heightIn(min = MinTouchTarget)
            .padding(vertical = ListGap),
        horizontalArrangement = Arrangement.spacedBy(TileGap),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(ActivityDiscSize)
                .clip(CircleShape)
                .background(StatusColors.RejectedBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.ReportProblem,
                contentDescription = null,
                tint = StatusColors.RejectedOnBg,
                modifier = Modifier.size(ControlIconSize)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LabelGap)
        ) {
            Text(
                text = reason,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            if (alert.body.isNotBlank()) {
                Text(
                    text = alert.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = DateTimeUtils.getTimeAgo(context, alert.createdAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** The open-disputes count, in error colours. */
@Composable
fun AlertCountPill(count: Int) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = CircleShape
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = ListGap, vertical = BadgeVPadding)
        )
    }
}

/** Opens the pickup request the dispute belongs to; null when the feed didn't send one. */
private fun AdminAlertItem.openAction(onOpenRequest: (String) -> Unit): (() -> Unit)? =
    pickupRequestId?.takeIf { it.isNotBlank() }?.let { requestId -> { onOpenRequest(requestId) } }
