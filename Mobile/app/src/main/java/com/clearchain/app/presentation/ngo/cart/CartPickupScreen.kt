package com.clearchain.app.presentation.ngo.cart

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.CartGroupData
import com.clearchain.app.data.remote.dto.CartItemData
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.ControlPadding
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.MinTouchTarget
import com.clearchain.app.ui.theme.OverlayAvatarSize
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.ui.theme.ThumbnailShape
import com.clearchain.app.util.UiEvent
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

/** Where the date and time fields are in the form's list, after the summary card. */
private const val DATE_ITEM_INDEX = 1
private const val TIME_ITEM_INDEX = 2

/** How a time is written in the pickup window. */
private val ShortTime: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** The form that turns one grocery's cart items into a pickup request. */
@Composable
fun CartPickupScreen(
    groceryId: String,
    onNavigate: (String) -> Unit,
    onNavigateBack: () -> Unit = {},
    viewModel: CartViewModel = hiltViewModel()
) {
    val liveState by viewModel.state.collectAsState()
    // Once the request is in, the form stays as it was while the screen leaves.
    var submittedState by remember { mutableStateOf<CartState?>(null) }
    val state = submittedState ?: liveState
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(groceryId) {
        viewModel.onEvent(CartEvent.ShowCheckout(groceryId))
    }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> launchSnackbar(snackbarHostState, event.message)
                is UiEvent.Navigate -> {
                    submittedState = viewModel.state.value
                    onNavigate(event.route)
                }
                else -> Unit
            }
        }
    }

    // A field the form refuses scrolls into view, so its error shows.
    LaunchedEffect(state.pickupDateError, state.pickupTimeError) {
        when {
            state.pickupDateError != null -> listState.animateScrollToItem(DATE_ITEM_INDEX)
            state.pickupTimeError != null -> listState.animateScrollToItem(TIME_ITEM_INDEX)
        }
    }

    val group = state.groups.firstOrNull { it.groceryId == groceryId }
    Scaffold(
        contentWindowInsets = KeyboardOrNavigationBar,
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        bottomBar = {
            if (group != null) {
                BottomActionBar {
                    if (!group.canCheckout) FixMarkedItemsLine(group, Modifier.fillMaxWidth())
                    ClearChainButton(
                        text = stringResource(R.string.action_submit_request),
                        onClick = {
                            viewModel.onEvent(CartEvent.SubmitCheckout)
                            // Tapped again, the errors are already there and don't scroll to themselves.
                            val missingItem = when {
                                state.pickupDate.isBlank() -> DATE_ITEM_INDEX
                                state.pickupTime.isBlank() -> TIME_ITEM_INDEX
                                else -> null
                            }
                            missingItem?.let { scope.launch { listState.animateScrollToItem(it) } }
                        },
                        enabled = group.canCheckout && !state.isSubmitting,
                        loading = state.isSubmitting,
                        icon = Icons.AutoMirrored.Filled.Send
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenTitleRow(
                title = stringResource(R.string.title_request_pickup),
                backEnabled = !state.isSubmitting,
                onBack = onNavigateBack,
                modifier = Modifier.padding(horizontal = ScreenHPadding)
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    group != null -> CartPickupContent(
                        group = group,
                        state = state,
                        listState = listState,
                        onEvent = viewModel::onEvent
                    )
                    state.isLoading -> LoadingState(Modifier.fillMaxSize())
                    state.error != null -> EmptyState(
                        icon = Icons.Default.ErrorOutline,
                        title = stringResource(R.string.error_generic),
                        subtitle = state.error,
                        actionLabel = stringResource(R.string.retry),
                        onAction = { viewModel.onEvent(CartEvent.LoadCart) }
                    )
                    else -> EmptyState(
                        icon = Icons.Default.ShoppingCart,
                        title = stringResource(R.string.pickup_group_gone_title)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CartPickupContent(
    group: CartGroupData,
    state: CartState,
    listState: LazyListState,
    onEvent: (CartEvent) -> Unit
) {
    val expiryMaxDate = remember(group.earliestExpiryDate) {
        group.earliestExpiryDate?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
    }
    val pickupSelectableDates = remember(expiryMaxDate) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val date = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneId.of("UTC")).toLocalDate()
                val today = LocalDate.now()
                return !date.isBefore(today) && (expiryMaxDate == null || !date.isAfter(expiryMaxDate))
            }
        }
    }
    val storeStart = remember(group.pickupTimeStart) {
        group.pickupTimeStart?.let { runCatching { LocalTime.parse(it.take(5)) }.getOrNull() } ?: LocalTime.MIN
    }
    val storeEnd = remember(group.pickupTimeEnd) {
        group.pickupTimeEnd?.let { runCatching { LocalTime.parse(it.take(5)) }.getOrNull() } ?: LocalTime.of(23, 59)
    }
    val isPickupToday = remember(state.pickupDate) {
        runCatching { LocalDate.parse(state.pickupDate.take(10)) == LocalDate.now() }.getOrDefault(false)
    }
    // If picking up today, nothing sooner than 2 hours from now is selectable, counted from the
    // next whole minute. LocalTime arithmetic wraps at midnight, so route through LocalDateTime to
    // detect that "now + 2h" actually rolled into tomorrow (e.g. it's 11pm) - in that case no time
    // today qualifies.
    val minTime = remember(storeStart, isPickupToday) {
        if (!isPickupToday) {
            storeStart
        } else {
            val nowPlus2h = LocalDateTime.now().plusHours(2).plusMinutes(1).truncatedTo(ChronoUnit.MINUTES)
            val floorToday = if (nowPlus2h.toLocalDate() == LocalDate.now()) nowPlus2h.toLocalTime() else LocalTime.MAX
            maxOf(floorToday, storeStart)
        }
    }
    val maxTime = storeEnd
    val hasValidPickupTimes = !minTime.isAfter(maxTime)
    val validHours = remember(minTime, maxTime, hasValidPickupTimes) {
        if (!hasValidPickupTimes) emptyList() else (minTime.hour..maxTime.hour).toList()
    }
    val validMinutesForHour: (Int) -> List<Int> = remember(minTime, maxTime) {
        { hour ->
            val lo = if (hour == minTime.hour) minTime.minute else 0
            val hi = if (hour == maxTime.hour) maxTime.minute else 59
            if (lo > hi) emptyList() else (lo..hi).toList()
        }
    }
    val hasStoreHours = !group.pickupTimeStart.isNullOrBlank() && !group.pickupTimeEnd.isNullOrBlank()
    val enabled = !state.isSubmitting

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenPadding,
        verticalArrangement = Arrangement.spacedBy(ListGap)
    ) {
        item { PickupSummaryCard(group) }

        item {
            FieldCard(label = stringResource(R.string.label_pickup_date_section)) {
                DatePickerField(
                    value = state.pickupDate,
                    onDateSelected = { onEvent(CartEvent.PickupDateChanged(it)) },
                    placeholder = stringResource(R.string.label_select_pickup_date),
                    enabled = enabled,
                    selectableDates = pickupSelectableDates,
                    onClearDate = { onEvent(CartEvent.PickupDateChanged("")) },
                    isError = state.pickupDateError != null,
                    errorMessage = state.pickupDateError
                )
            }
        }

        item {
            FieldCard(label = stringResource(R.string.label_pickup_time_field)) {
                if (!hasValidPickupTimes) {
                    Text(
                        stringResource(R.string.no_pickup_times_today),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (hasStoreHours || isPickupToday) {
                    Text(
                        stringResource(
                            R.string.label_pickup_time_window,
                            minTime.format(ShortTime),
                            maxTime.format(ShortTime)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TimePickerField(
                    value = state.pickupTime,
                    onTimeSelected = { onEvent(CartEvent.PickupTimeChanged(it)) },
                    label = "",
                    placeholder = stringResource(R.string.label_select_pickup_time),
                    isError = state.pickupTimeError != null,
                    errorMessage = state.pickupTimeError,
                    enabled = enabled && hasValidPickupTimes,
                    hours = validHours,
                    minutesForHour = validMinutesForHour,
                    dialogTitle = stringResource(R.string.label_select_pickup_time)
                )
            }
        }

        item {
            FieldCard(label = stringResource(R.string.label_special_handling), isOptional = true) {
                SpecialHandlingRow(
                    icon = Icons.Default.AcUnit,
                    label = stringResource(R.string.label_needs_refrigeration),
                    checked = state.requiresRefrigeration,
                    enabled = enabled,
                    onToggle = { onEvent(CartEvent.ToggleRefrigeration) }
                )
                SpecialHandlingRow(
                    icon = Icons.Default.Warning,
                    label = stringResource(R.string.fragile_items),
                    checked = state.isFragile,
                    enabled = enabled,
                    onToggle = { onEvent(CartEvent.ToggleFragile) }
                )
                SpecialHandlingRow(
                    icon = Icons.Default.FitnessCenter,
                    label = stringResource(R.string.label_heavy_load),
                    checked = state.isHeavy,
                    enabled = enabled,
                    onToggle = { onEvent(CartEvent.ToggleHeavy) }
                )
            }
        }

        item {
            FieldCard(label = stringResource(R.string.label_notes), isOptional = true) {
                ClearChainTextField(
                    value = state.notes,
                    onValueChange = { onEvent(CartEvent.NotesChanged(it)) },
                    placeholder = stringResource(R.string.hint_additional_instructions),
                    leadingIcon = Icons.Default.Edit,
                    imeAction = ImeAction.Done,
                    enabled = enabled,
                    singleLine = false,
                    minLines = 3,
                    maxLines = 5
                )
            }
        }
    }
}

/** What is being requested, and from whom. */
@Composable
private fun PickupSummaryCard(group: CartGroupData) {
    ClearChainCard {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(ListGap)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ListGap)
            ) {
                AvatarImage(
                    imageUrl = group.groceryProfilePictureUrl,
                    name = group.groceryName,
                    size = OverlayAvatarSize,
                    modifier = Modifier.clearAndSetSemantics { }
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        group.groceryName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        pluralStringResource(R.plurals.n_items, group.items.size, group.items.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            group.items.forEach { item -> PickupItemRow(item) }
        }
    }
}

@Composable
private fun PickupItemRow(item: CartItemData) {
    val note = item.note()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ListGap)
    ) {
        ProductThumbnail(imageUrl = item.imageUrl, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LabelGap)) {
            Text(
                item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            val expiryDate = item.expiryDate?.takeIf { it.isNotBlank() && note != CartItemNote.Expired }
            if (expiryDate != null) {
                val daysUntilExpiry = remember(expiryDate) { daysUntil(expiryDate) }
                CompactDetailRow(
                    icon = Icons.Default.CalendarToday,
                    text = expiryLabel(daysUntilExpiry, expiryDate),
                    textColor = expiryTextColor(daysUntilExpiry)
                )
            }
            note?.let {
                CompactDetailRow(
                    icon = Icons.Default.ErrorOutline,
                    text = it.text(item.unit),
                    textColor = MaterialTheme.colorScheme.error
                )
            }
        }
        Surface(
            shape = ThumbnailShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Text(
                text = "${item.requestedQuantity} ${item.unit}",
                modifier = Modifier.padding(horizontal = ControlPadding, vertical = LabelGap),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

/** One way the load needs handling: the whole row is one checkbox named [label]. */
@Composable
private fun SpecialHandlingRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { onToggle() }
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CardPadding)
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(ControlIconSize).disabledIf(!enabled),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            label,
            modifier = Modifier.weight(1f).disabledIf(!enabled),
            style = MaterialTheme.typography.bodySmall
        )
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}
