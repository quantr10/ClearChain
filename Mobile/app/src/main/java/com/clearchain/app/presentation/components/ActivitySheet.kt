package com.clearchain.app.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.ActivityItemData
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.HeaderPadding
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.util.PagedFeed

/**
 * The week's activity, a page at a time, opened from "View all N" on a dashboard. A row opens
 * what it's about through [onOpen]. The caller holds [listState], so the sheet comes back at the
 * same place after Back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivitySheet(
    feed: PagedFeed<ActivityItemData>,
    viewer: OrganizationType,
    onLoadMore: () -> Unit,
    onOpen: (route: String) -> Unit,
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
            FeedSheetHeader(title = stringResource(R.string.label_actions_this_week), onClose = onDismiss)
            LazyColumn(state = listState) {
                itemsIndexed(feed.items, key = { _, item -> item.id }) { index, item ->
                    if (index > 0) {
                        HorizontalDivider(thickness = BorderWidth, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    ActivityRow(item = item, viewer = viewer, onOpen = onOpen)
                }
                item { PagedFeedFooter(feed, onLoadMore) }
            }
        }
    }
}
