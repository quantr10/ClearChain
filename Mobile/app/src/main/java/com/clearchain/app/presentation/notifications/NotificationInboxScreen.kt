package com.clearchain.app.presentation.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.clearchain.app.R
import com.clearchain.app.domain.model.AppNotification
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.*
import com.clearchain.app.util.DateTimeUtils
import com.clearchain.app.util.UiEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The inbox: every notification the server keeps, grouped by the day it arrived, each written in the app's language
 * and opening what it's about. Mark all as read and Clear all sit in the title row; Clear all asks first.
 */
@Composable
fun NotificationInboxScreen(
    onNavigateBack: () -> Unit,
    onOpen: (NotificationDestination) -> Unit,
    viewModel: NotificationInboxViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmingClear by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            if (event is UiEvent.ShowSnackbar) launchSnackbar(snackbarHostState, event.message)
        }
    }

    Scaffold(
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ScreenTitleRow(
                title = stringResource(R.string.notifications),
                onBack = onNavigateBack,
                modifier = Modifier.padding(horizontal = ScreenHPadding),
                actions = {
                    if (state.unreadCount > 0) {
                        ClearChainActionIconButton(
                            icon = Icons.Default.DoneAll,
                            contentDescription = stringResource(R.string.mark_all_read),
                            onClick = viewModel::markAllAsRead
                        )
                    }
                    if (state.notifications.isNotEmpty()) {
                        ClearChainActionIconButton(
                            icon = Icons.Default.DeleteSweep,
                            contentDescription = stringResource(R.string.cd_clear_notifications),
                            onClick = { confirmingClear = true },
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )

            val retentionDays = state.retention.retentionDays
            val areaState = when {
                state.notifications.isNotEmpty() -> ListAreaState.Content
                state.isSyncing -> ListAreaState.Loading
                state.syncFailed -> ListAreaState.Error(
                    title = stringResource(R.string.error_load_notifications),
                    message = null,
                    onRetry = viewModel::refresh
                )
                else -> ListAreaState.Empty(
                    icon = Icons.Default.Notifications,
                    title = stringResource(R.string.no_notifications),
                    subtitle = pluralStringResource(R.plurals.no_notifications_subtitle, retentionDays, retentionDays)
                )
            }

            ListArea(
                state = areaState,
                isRefreshing = state.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                InboxList(
                    notifications = state.notifications,
                    retentionDays = retentionDays,
                    onOpen = { notification, destination ->
                        if (!notification.isRead) viewModel.markAsRead(notification.id)
                        onOpen(destination)
                    }
                )
            }
        }
    }

    if (confirmingClear) {
        val count = state.notifications.size
        ConfirmDialog(
            onDismiss = { confirmingClear = false },
            title = pluralStringResource(R.plurals.title_clear_notifications, count, count),
            message = stringResource(R.string.msg_clear_notifications),
            confirmLabel = stringResource(R.string.action_clear_all_notifications),
            isDestructive = true,
            icon = Icons.Default.DeleteSweep,
            onConfirm = {
                confirmingClear = false
                viewModel.clearAll()
            }
        )
    }
}

// ── The list ─────────────────────────────────────────────────────────────────

/** One day's notifications, newest first, as Room orders them. */
private data class InboxDay(val date: LocalDate, val notifications: List<AppNotification>)

/** [notifications] grouped by the day they arrived in the phone's time zone; an unreadable time counts as today. */
private fun notificationsByDay(notifications: List<AppNotification>, zone: ZoneId): List<InboxDay> {
    val today = LocalDate.now(zone)
    return notifications
        .groupBy { notification ->
            notification.createdAt.toLongOrNull()?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } ?: today
        }
        .map { (date, rows) -> InboxDay(date, rows) }
}

/** The days, each a heading over a card of rows, then how long notifications are kept. */
@Composable
private fun InboxList(
    notifications: List<AppNotification>,
    retentionDays: Int,
    onOpen: (AppNotification, NotificationDestination) -> Unit
) {
    val days = remember(notifications) { notificationsByDay(notifications, ZoneId.systemDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(ListGap)
    ) {
        items(days, key = { it.date.toString() }) { day ->
            InboxDaySection(day = day, onOpen = onOpen)
        }
        item(key = "retention") {
            Text(
                text = pluralStringResource(R.plurals.notif_retention_line, retentionDays, retentionDays),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** "Today", "Yesterday", or the date in the app language's own order ("Dec 4, 2026", "4 thg 12, 2026"). */
@Composable
private fun dayLabel(date: LocalDate): String {
    val today = LocalDate.now(ZoneId.systemDefault())
    return when (date) {
        today -> stringResource(R.string.notif_day_today)
        today.minusDays(1) -> stringResource(R.string.notif_day_yesterday)
        else -> DateTimeUtils.formatDate(date.toString())
    }
}

/** A day's heading, read as a heading, over a card holding that day's rows. */
@Composable
private fun InboxDaySection(day: InboxDay, onOpen: (AppNotification, NotificationDestination) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(LabelGap)) {
        Text(
            text = dayLabel(day.date),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(horizontal = LabelGap)
                .semantics { heading() }
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = ActionCardShape,
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = SectionElevation
        ) {
            Column {
                day.notifications.forEachIndexed { index, notification ->
                    if (index > 0) MenuRowDivider()
                    NotificationRow(notification = notification, onOpen = onOpen)
                }
            }
        }
    }
}

// ── A row ────────────────────────────────────────────────────────────────────

/**
 * One notification, laid out like an activity row: its type's icon in a disc, the title (bold, with a dot, while
 * unread), the body in full and how long ago it came. A row with a destination is one button named by it ("Open
 * request details"); an unread row is also read as "Unread". A row with nowhere to go is read as one item.
 */
@Composable
private fun NotificationRow(
    notification: AppNotification,
    onOpen: (AppNotification, NotificationDestination) -> Unit
) {
    val context = LocalContext.current
    val text = notification.text(context)
    val destination = notification.destination()
    val unread = !notification.isRead
    val unreadLabel = stringResource(R.string.cd_unread)
    val clickLabel = destination?.let { d ->
        d.clickLabelArg?.let { stringResource(d.clickLabel, stringResource(it)) } ?: stringResource(d.clickLabel)
    }
    val time = notification.createdAt.toLongOrNull()
        ?.let { DateTimeUtils.getTimeAgo(context, Instant.ofEpochMilli(it).toString()) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (unread) {
                    Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = Alpha.TileTint))
                } else {
                    Modifier
                }
            )
            .then(
                if (destination != null) {
                    Modifier.clickable(role = Role.Button, onClickLabel = clickLabel) {
                        onOpen(notification, destination)
                    }
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {
                if (unread) stateDescription = unreadLabel
            }
            .heightIn(min = MinTouchTarget)
            .padding(horizontal = CardPadding, vertical = ListGap),
        horizontalArrangement = Arrangement.spacedBy(TileGap),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(ActivityDiscSize)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = Alpha.TileTint)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = notification.icon(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(ControlIconSize)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(LabelGap)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IconGap)
            ) {
                Text(
                    text = text.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (unread) {
                    Box(
                        modifier = Modifier
                            .size(UnreadDotSize)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
            Text(
                text = text.body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (time != null) {
                Text(
                    text = time,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
