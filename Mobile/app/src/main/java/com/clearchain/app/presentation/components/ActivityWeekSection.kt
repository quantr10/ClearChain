package com.clearchain.app.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.ActivityItemData
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.TileGap
import com.clearchain.app.ui.theme.TitleIconSize
import com.clearchain.app.util.PagedFeed

/** How many of the week's rows the dashboard shows before "View all". */
private const val ROWS_ON_DASHBOARD = 5

/**
 * "Activity this week" on the grocery and NGO dashboards: the sparkline of [week], the first
 * rows of [feed], and "View all N" when there are more. An empty week is one line instead.
 */
@Composable
fun ActivityWeekSection(
    week: List<ActivityItemData>,
    feed: PagedFeed<ActivityItemData>,
    viewer: OrganizationType,
    onOpen: (route: String) -> Unit,
    onViewAll: () -> Unit
) {
    DashboardSection(title = stringResource(R.string.label_actions_this_week)) {
        if (week.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TileGap)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(TitleIconSize)
                )
                Text(
                    text = stringResource(R.string.activity_empty_week),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            ActivitySparklineCard(data = buildDailyActivityCounts(week))
            Spacer(Modifier.height(CardPadding))
            ActivityRows(items = feed.items.take(ROWS_ON_DASHBOARD), viewer = viewer, onOpen = onOpen)
            if (feed.total > ROWS_ON_DASHBOARD) {
                Spacer(Modifier.height(ListGap))
                ClearChainOutlinedButton(
                    text = pluralStringResource(R.plurals.activity_view_all, feed.total, feed.total),
                    onClick = onViewAll,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
