package com.clearchain.app.presentation.admin.analytics

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.*
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.dispute.NgoDisputeReason
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ReasonBarWidth
import com.clearchain.app.ui.theme.ReasonCountMinWidth
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.ui.theme.StatusColors
import com.clearchain.app.ui.theme.TileGap
import com.clearchain.app.util.UiEvent
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// Admin Stats & Analytics.
//
// The screen is a fixed ladder of sections, in the order of AnalyticsSection, each
// one a card. Nothing is ever dropped for being empty: a section that has no data
// says so, which keeps the position of every other section - and therefore the
// deep links the admin home uses to jump into one - stable.
//
// Every figure covers the platform's whole history; the organization register is the
// platform as it stands now. Requests and the other part-to-whole figures are rings,
// the same vocabulary as the grocery and NGO Analytics screen.

/** The sections are the list's only items, so the first sits at index 0. */
private const val FIRST_SECTION_INDEX = 0

/** How long a card linked from the admin home stays marked. */
private const val HIGHLIGHT_MILLIS = 2400L

@Composable
fun AdminAnalyticsScreen(
    onOpenOrganization: (String) -> Unit,
    viewModel: AdminAnalyticsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var highlighted by remember { mutableStateOf<AnalyticsSection?>(null) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> launchSnackbar(snackbarHostState, event.message)
                else -> {}
            }
        }
    }

    // Opened from an admin home tile: jump to the matching card and mark it, so the
    // number tapped on the previous screen is visibly the one being explained here.
    LaunchedEffect(state.focusedSection, state.data != null) {
        val section = state.focusedSection ?: return@LaunchedEffect
        if (state.data == null) return@LaunchedEffect
        listState.animateScrollToItem(FIRST_SECTION_INDEX + section.ordinal)
        highlighted = section
        viewModel.onEvent(AdminAnalyticsEvent.FocusConsumed)
    }

    // Kept out of the effect above: that one is cancelled the moment the focus is
    // consumed, which would leave the marker on the card for good.
    LaunchedEffect(highlighted) {
        if (highlighted != null) {
            delay(HIGHLIGHT_MILLIS)
            highlighted = null
        }
    }

    val paneName = stringResource(R.string.nav_stats)
    Scaffold(
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).semantics { paneTitle = paneName }) {
            // Above every state, so the screen keeps its title while loading and on an error.
            ScreenTitleRow(
                title = stringResource(R.string.stats_analytics_title),
                onBack = null,
                modifier = Modifier.padding(horizontal = ScreenHPadding)
            ) {
                ClearChainActionIconButton(
                    icon = Icons.Default.FileDownload,
                    contentDescription = stringResource(R.string.cd_export_pdf),
                    onClick = { viewModel.onEvent(AdminAnalyticsEvent.ExportPdf) },
                    enabled = !state.isExporting && state.data != null
                )
            }
            Box(Modifier.weight(1f)) {
                when {
                    state.isLoading && state.data == null -> LoadingState(Modifier.fillMaxSize())

                    state.data == null ->
                        EmptyState(
                            icon = Icons.Default.BarChart,
                            title = stringResource(R.string.stats_unavailable),
                            subtitle = state.error ?: stringResource(R.string.stats_unavailable_subtitle),
                            actionLabel = stringResource(R.string.retry),
                            onAction = { viewModel.onEvent(AdminAnalyticsEvent.Load) }
                        )

                    else -> {
                        val data = state.data!!
                        HapticPullToRefreshBox(
                            isRefreshing = state.isRefreshing,
                            onRefresh = { viewModel.onEvent(AdminAnalyticsEvent.Refresh) }
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = ScreenPadding,
                                verticalArrangement = Arrangement.spacedBy(ListGap)
                            ) {
                                // One item per section, in enum order: see FIRST_SECTION_INDEX.
                                item { RequestStatusCard(data, highlighted) }
                                item { LeaderboardCard(data, highlighted, onOpenOrganization) }
                                item { QualityCard(data, highlighted) }
                                item { OrganizationsCard(data, highlighted) }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ── Requests ─────────────────────────────────────────────────────────────────

/**
 * Where every request ever raised stands now, with the completion rate in the ring's centre: the rate the admin
 * dashboard's meter shows, which opens this card.
 */
@Composable
private fun RequestStatusCard(data: AdminDetailedStatsData, highlighted: AnalyticsSection?) {
    val f = data.funnel

    AnalyticsCard(AnalyticsSection.REQUESTS, stringResource(R.string.section_request_status_breakdown), highlighted) {
        RequestsRing(
            pending = f.pending,
            approved = f.approved,
            ready = f.ready,
            completed = f.completed,
            cancelled = f.cancelled,
            rejected = f.rejected
        )
    }
}

// ── Leaderboards ─────────────────────────────────────────────────────────────

/** Which boards are on show, and how that side is labelled. */
private enum class LeaderboardSide(
    @StringRes val labelRes: Int,
    val board: (StatsLeaderboards) -> StatsLeaderboard
) {
    STORES(R.string.org_type_groceries, { it.groceries }),
    NGOS(R.string.org_type_ngos, { it.ngos })
}

private enum class LeaderMetric { PICKUPS, RATING }

/**
 * The top ten stores or NGOs by pickups, then by rating, with the rule that decides who is rated. Two chips pick the
 * side; inside the card they wrap rather than scroll.
 */
@Composable
private fun LeaderboardCard(
    data: AdminDetailedStatsData,
    highlighted: AnalyticsSection?,
    onOpenOrganization: (String) -> Unit
) {
    var side by rememberSaveable { mutableStateOf(LeaderboardSide.STORES) }
    val board = side.board(data.leaderboards)

    AnalyticsCard(AnalyticsSection.LEADERBOARDS, stringResource(R.string.section_leaderboards), highlighted) {
        FilterChipsFlow(
            tabs = LeaderboardSide.entries.map { it to stringResource(it.labelRes) },
            selectedTab = side,
            onTabSelected = { side = it }
        )

        SubHeading(stringResource(R.string.leaderboard_metric_pickups))
        LeaderList(
            board.byPickups,
            LeaderMetric.PICKUPS,
            stringResource(R.string.chart_no_activity),
            onOpenOrganization
        )

        SubHeading(stringResource(R.string.leaderboard_metric_rating))
        LeaderList(
            board.byRating,
            LeaderMetric.RATING,
            stringResource(R.string.leaderboard_no_ratings),
            onOpenOrganization
        )
        // Always shown: it also explains an empty ranking.
        val minRatings = data.leaderboards.minRatingsToRank
        Text(
            pluralStringResource(R.plurals.leaderboard_rating_note, minRatings, minRatings),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** One ranking, best first, or [emptyText] when nobody qualifies for it. */
@Composable
private fun LeaderList(
    leaders: List<StatsLeader>,
    metric: LeaderMetric,
    emptyText: String,
    onOpenOrganization: (String) -> Unit
) {
    if (leaders.isEmpty()) {
        ChartEmptyNote(emptyText)
        return
    }
    val unknown = stringResource(R.string.label_unknown_item)
    val deleted = stringResource(R.string.leaderboard_deleted_account)
    val top = leaders.first()
    Column {
        leaders.forEach { leader ->
            val name = leader.name.ifBlank { unknown }
            val rating = formatRating(leader.averageRating ?: 0.0)
            val summary = when (metric) {
                LeaderMetric.PICKUPS -> pluralStringResource(
                    R.plurals.cd_leader_pickups,
                    leader.completedPickups,
                    leader.rank,
                    name,
                    leader.completedPickups
                )
                LeaderMetric.RATING -> stringResource(R.string.cd_leader_rating, leader.rank, name, rating)
            }
            LeaderRow(
                rank = leader.rank,
                name = name,
                pictureUrl = leader.profilePictureUrl,
                score = when (metric) {
                    LeaderMetric.PICKUPS -> leader.completedPickups.toString()
                    LeaderMetric.RATING -> rating
                },
                isRating = metric == LeaderMetric.RATING,
                fraction = when (metric) {
                    LeaderMetric.PICKUPS -> leader.completedPickups.toFloat() / top.completedPickups.coerceAtLeast(1)
                    // Against the whole scale, not the leader: 4.2 is not "84% of first place".
                    LeaderMetric.RATING -> ((leader.averageRating ?: 0.0) / MAX_RATING).toFloat()
                },
                // A deleted account's profile is gone, so its row says so instead of opening it.
                caption = deleted.takeIf { leader.isDeleted },
                description = if (leader.isDeleted) "$summary, $deleted" else summary,
                onClick = { onOpenOrganization(leader.id) }.takeUnless { leader.isDeleted }
            )
        }
    }
}

private const val MAX_RATING = 5.0

// ── Disputes ─────────────────────────────────────────────────────────────────

/**
 * Every dispute opened: how many against the pickups completed, where they stand now, what they were about, and how
 * long closing them took. Empty parts are left out, since a zero row says nothing.
 */
@Composable
private fun QualityCard(data: AdminDetailedStatsData, highlighted: AnalyticsSection?) {
    val q = data.quality
    val o = q.disputeOutcomes

    AnalyticsCard(AnalyticsSection.QUALITY, stringResource(R.string.section_quality), highlighted) {
        if (q.disputesOpened == 0) {
            ChartEmptyNote(stringResource(R.string.quality_no_data))
            return@AnalyticsCard
        }

        val opened = q.disputesOpened
        val pickups = data.funnel.completed
        Text(
            stringResource(
                R.string.quality_summary,
                pluralStringResource(R.plurals.quality_dispute_count, opened, opened),
                pluralStringResource(R.plurals.quality_completed_pickup_count, pickups, pickups)
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SubHeading(stringResource(R.string.quality_dispute_status_title))
        DonutChart(
            slices = listOf(
                BarData(stringResource(R.string.dispute_status_open), o.open, StatusColors.Pending),
                BarData(stringResource(R.string.quality_outcome_ngo_short), o.resolvedForNgo, StatusColors.Approved),
                BarData(stringResource(R.string.quality_outcome_grocery_short), o.resolvedForGrocery, StatusColors.Available),
                BarData(stringResource(R.string.dispute_status_dismissed), o.dismissed, StatusColors.Expired)
            ),
            centerValue = opened.toString(),
            centerLabel = stringResource(R.string.stat_total)
        )

        if (q.disputeReasons.isNotEmpty()) {
            SubHeading(stringResource(R.string.quality_dispute_reasons_title))
            // Against every dispute, not the top reason: three reasons at one each are a
            // third apiece, not three full bars.
            Column(verticalArrangement = Arrangement.spacedBy(ListGap)) {
                q.disputeReasons.forEach { reason ->
                    ReasonRow(
                        label = NgoDisputeReason.label(reason.key),
                        count = reason.count,
                        fraction = reason.count.toFloat() / opened
                    )
                }
            }
        }

        val medianHours = q.medianHoursToResolve
        if (q.disputesResolved > 0 && medianHours != null) {
            Text(
                pluralStringResource(
                    R.plurals.quality_resolution_time,
                    q.disputesResolved,
                    durationText(medianHours),
                    q.disputesResolved
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** A reason on one line or more: its name, which wraps, a bar for its share of all disputes, and its count. */
@Composable
private fun ReasonRow(label: String, count: Int, fraction: Float) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TileGap)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
        MeterBar(
            fraction = fraction,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(ReasonBarWidth)
        )
        Text(
            count.toString(),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = ReasonCountMinWidth)
        )
    }
}

/**
 * A median time in words, in the app's language ("45 minutes", "5 hours", "2 days"), at the thresholds
 * `formatDuration` uses for the PDF: minutes under an hour, hours under two days, then days.
 */
@Composable
private fun durationText(hours: Double): String = when {
    hours < 1 -> (hours * MINUTES_PER_HOUR).roundToInt().let { pluralStringResource(R.plurals.duration_minutes, it, it) }
    hours < HOURS_BEFORE_DAYS -> hours.roundToInt().let { pluralStringResource(R.plurals.duration_hours, it, it) }
    else -> (hours / HOURS_PER_DAY).roundToInt().let { pluralStringResource(R.plurals.duration_days, it, it) }
}

private const val MINUTES_PER_HOUR = 60
private const val HOURS_BEFORE_DAYS = 48
private const val HOURS_PER_DAY = 24

// ── Organizations ────────────────────────────────────────────────────────────

/** Who is on the platform now: the register as it stands. */
@Composable
private fun OrganizationsCard(data: AdminDetailedStatsData, highlighted: AnalyticsSection?) {
    val o = data.organizations

    AnalyticsCard(AnalyticsSection.ORGANIZATIONS, stringResource(R.string.section_organizations), highlighted) {
        if (o.total == 0) {
            ChartEmptyNote(stringResource(R.string.chart_no_organizations))
            return@AnalyticsCard
        }

        // The slices split every org exactly once: an applicant still in the queue
        // is counted as awaiting, not under its type as well, so the ring adds up
        // to the total in the middle.
        DonutChart(
            slices = listOf(
                BarData(stringResource(R.string.org_type_groceries), o.groceries - o.pendingGroceries, StatusColors.Available),
                BarData(stringResource(R.string.org_type_ngos), o.ngos - o.pendingNgos, StatusColors.Approved),
                BarData(stringResource(R.string.stat_awaiting_verification), o.pendingGroceries + o.pendingNgos, StatusColors.Pending)
            ),
            centerValue = o.total.toString(),
            centerLabel = stringResource(R.string.stat_total)
        )
    }
}
