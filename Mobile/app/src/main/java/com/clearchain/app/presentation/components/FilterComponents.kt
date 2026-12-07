package com.clearchain.app.presentation.components

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clearchain.app.R
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.ButtonShape
import com.clearchain.app.ui.theme.ControlHeight
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.ControlPadding
import com.clearchain.app.ui.theme.FieldEndButtonSize
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ShapeMedium
import com.clearchain.app.util.HapticUtils

// ── Search bar ───────────────────────────────────────────────────────────────

@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search...",
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val borderColor = if (isFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ControlHeight)
            .disabledIf(!enabled)
            .border(BorderWidth, borderColor, ShapeMedium)
            .padding(horizontal = ControlPadding),
        enabled = enabled,
        textStyle = MaterialTheme.typography.labelSmall.copy(
            color = MaterialTheme.colorScheme.onSurface
        ),
        singleLine = true,
        interactionSource = interactionSource,
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = ControlHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IconGap)
            ) {
                Icon(
                    Icons.Default.Search,
                    null,
                    Modifier.size(ControlIconSize),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            placeholder,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = Alpha.Placeholder)
                        )
                    }
                    innerTextField()
                }
                if (trailingIcon != null) {
                    trailingIcon()
                } else if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(FieldEndButtonSize),
                        enabled = enabled
                    ) {
                        Icon(
                            Icons.Default.Clear,
                            stringResource(R.string.cd_clear_search),
                            Modifier.size(ControlIconSize),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    )
}

/**
 * Row 1 of every list-screen header: a full-width [SearchBar] plus optional trailing
 * action buttons (filter / cart / location / export …). Owns the header's horizontal
 * gutter and vertical rhythm so screens can't drift apart.
 */
@Composable
fun ListHeaderSearchRow(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    // Disable the 48.dp min-touch-target inflation so the 32.dp search field + 24.dp action
    // buttons don't add 8.dp of dead space above/below the row — keeps it flush on the
    // header's 8.dp rhythm.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = ScreenHPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ListGap)
        ) {
            SearchBar(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = placeholder,
                modifier = Modifier.weight(1f)
            )
            actions()
        }
    }
}

/**
 * Stacks a list screen's header rows ([ListHeaderSearchRow], [FilterChipsRow],
 * [ResultsCountAndSort], …) on the SAME 8.dp vertical rhythm the content [LazyColumn]
 * uses for its cards (`verticalArrangement = Arrangement.spacedBy(8.dp)`), so the gaps
 * between header rows match the gaps between cards. No bottom padding — the list's own
 * `contentPadding` supplies the 8.dp gap to the first card.
 */
@Composable
fun ListScreenHeader(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = ListGap),
        verticalArrangement = Arrangement.spacedBy(ListGap),
        content = content
    )
}

// ── Sort dropdown: a tonal pill that opens a menu, as in Settings ────────────

@Composable
fun SortDropdown(
    selectedSort: SortOption,
    onSortSelected: (SortOption) -> Unit,
    sortOptions: List<SortOption>,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = stringResource(R.string.sort_by) + ": ",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box {
            // A clickable Surface pads itself out to the 48.dp touch-target size, which would make this
            // row 48.dp tall and push the 32.dp pill 8.dp away from the rows above and below it. The
            // header's search row switches that off for the same reason. Taps still reach the pill:
            // Compose widens the hit area to 48.dp on its own.
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                Surface(
                    onClick = {
                        HapticUtils.tick(context)
                        expanded = true
                    },
                    shape = ButtonShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Row(
                        // Same padding, text size and arrow as the language pill in Settings.
                        modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(selectedSort.labelResId),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                sortOptions.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(option.labelResId), style = MaterialTheme.typography.bodyMedium)
                        },
                        onClick = {
                            expanded = false
                            if (option != selectedSort) {
                                HapticUtils.tick(context)
                                onSortSelected(option)
                            }
                        },
                        leadingIcon = {
                            // Always occupies the slot, so the labels stay on one left edge
                            // instead of shifting as the selection moves between rows.
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (option == selectedSort) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Transparent
                                }
                            )
                        }
                    )
                }
            }
        }
    }
}

// ── Filter chips row ─────────────────────────────────────────────────────────

@Composable
fun FilterChipsRow(
    filters: List<FilterChipData>,
    selectedFilter: String?,
    onFilterSelected: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ListGap),
        contentPadding = PaddingValues(horizontal = ScreenHPadding)
    ) {
        items(filters) { filter ->
            val context = LocalContext.current
            HeaderChip(
                selected = selectedFilter == filter.value,
                label = filter.labelResId?.let { stringResource(it) } ?: filter.label,
                onClick = {
                    HapticUtils.tick(context)
                    onFilterSelected(if (selectedFilter == filter.value) null else filter.value)
                }
            )
        }
    }
}

/**
 * Typed variant of [FilterChipsRow] for a fixed tab set whose value is an enum / boolean /
 * nullable string rather than a [FilterChipData] list. Single-select, no toggle-off.
 * Same gutter, spacing, chip shape and label style as the [FilterChipData] overload.
 */
@Composable
fun <T> FilterChipsRow(
    tabs: List<Pair<T, String>>,
    selectedTab: T,
    onTabSelected: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ListGap),
        contentPadding = PaddingValues(horizontal = ScreenHPadding)
    ) {
        items(tabs) { (tab, label) ->
            HeaderChip(
                selected = selectedTab == tab,
                label = label,
                onClick = {
                    HapticUtils.tick(context)
                    onTabSelected(tab)
                }
            )
        }
    }
}

/**
 * The typed single choice of [FilterChipsRow], for inside a card: no screen gutter, and the chips wrap onto a second
 * line rather than scroll past the card's edge, as "Cửa hàng thực phẩm" does at large text. Same chips, spacing and
 * haptic tick.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> FilterChipsFlow(
    tabs: List<Pair<T, String>>,
    selectedTab: T,
    onTabSelected: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ListGap),
        verticalArrangement = Arrangement.spacedBy(ListGap)
    ) {
        tabs.forEach { (tab, label) ->
            HeaderChip(
                selected = selectedTab == tab,
                label = label,
                onClick = {
                    HapticUtils.tick(context)
                    onTabSelected(tab)
                }
            )
        }
    }
}

/**
 * A [FilterChip] rendered at its 32.dp visual pill height, with the 48.dp minimum-touch-target
 * inflation disabled so header chip rows sit flush on the same 8.dp vertical rhythm as the search
 * row and the content cards. (The chips are wide, so horizontal touch area stays comfortable.)
 */
@Composable
private fun HeaderChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit
) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        FilterChip(
            selected = selected,
            onClick = onClick,
            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
            shape = RoundedCornerShape(50)
        )
    }
}

// ── Filter sheet content ─────────────────────────────────────────────────────

/**
 * The scrolling body of an advanced-filters bottom sheet. Switches off the 48.dp
 * min-touch-target inflation, as [HeaderChip] does, so the 32.dp chips sit on the 8.dp
 * rhythm instead of 8.dp of dead space above and below every chip row.
 */
@Composable
fun FilterSheetContent(content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenHPadding)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(ListGap),
            content = content
        )
    }
}

// ── Filter section wrapper ───────────────────────────────────────────────────

@Composable
fun FilterSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        content()
    }
}

// ── Date filter ──────────────────────────────────────────────────────────────

/**
 * A filter-sheet date field that opens the calendar. Holds an ISO `yyyy-MM-dd` date, or
 * null for any date; the clear button sets it back to null.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateFilterField(
    date: String?,
    onDateChanged: (String?) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "",
    selectableDates: SelectableDates = DatePickerDefaults.AllDates
) {
    DatePickerField(
        value = date.orEmpty(),
        onDateSelected = { onDateChanged(it) },
        modifier = modifier,
        label = label,
        placeholder = stringResource(R.string.filter_any),
        selectableDates = selectableDates,
        onClearDate = { onDateChanged(null) }
    )
}

/** The "Expires by" filter shared by the listing, inventory and request filter sheets. */
@Composable
fun ExpiresByFilterSection(
    expiresBy: String?,
    onExpiresByChanged: (String?) -> Unit
) {
    FilterSection(title = stringResource(R.string.filter_expires_by)) {
        DateFilterField(
            date = expiresBy,
            onDateChanged = onExpiresByChanged,
            selectableDates = TodayOrLaterDates
        )
    }
}

// ── Results count and sort row ───────────────────────────────────────────────

/**
 * A list's count and its sort, on one line when both fit and the sort below the count otherwise. [countLabel] is
 * the plural the count is written with, unless [countText] replaces it. [leadingContent] comes before the count.
 */
@Composable
fun ResultsCountAndSort(
    count: Int,
    @PluralsRes countLabel: Int,
    selectedSort: SortOption,
    onSortSelected: (SortOption) -> Unit,
    sortOptions: List<SortOption>,
    modifier: Modifier = Modifier,
    countText: String? = null,
    leadingContent: (@Composable RowScope.() -> Unit)? = null
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenHPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(ListGap),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ListGap)
        ) {
            leadingContent?.invoke(this)
            Text(
                text = countText ?: pluralStringResource(countLabel, count, count),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
        }
        SortDropdown(
            selectedSort = selectedSort,
            onSortSelected = onSortSelected,
            sortOptions = sortOptions
        )
    }
}

// ── Data classes ─────────────────────────────────────────────────────────────

data class SortOption(val value: String, @StringRes val labelResId: Int)
data class FilterChipData(val value: String?, val label: String = "", @StringRes val labelResId: Int? = null)

// ── Common sort options ──────────────────────────────────────────────────────

object CommonSortOptions {
    val CREATED_DATE_DESC = SortOption("date_desc", R.string.sort_newest)
    val CREATED_DATE_ASC = SortOption("date_asc", R.string.sort_oldest)
    val NAME_ASC = SortOption("name_asc", R.string.sort_a_to_z)
    val NAME_DESC = SortOption("name_desc", R.string.sort_z_to_a)
    val EXPIRY_ASC = SortOption("expiry_asc", R.string.sort_expiring_soon)
    val EXPIRY_DESC = SortOption("expiry_desc", R.string.sort_expiring_later)
    val PICKUP_DATE_ASC = SortOption("pickup_date_asc", R.string.sort_oldest)
    val PICKUP_DATE_DESC = SortOption("pickup_date_desc", R.string.sort_newest)
}
