package com.clearchain.app.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.clearchain.app.R
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap

/**
 * The title row of a sheet that pages through a feed (the dashboards' activity, the admin's open
 * disputes): the title as a heading, then [extra] such as a count, and a full-size close button
 * at the end. The title and [extra] wrap onto more lines rather than squeezing the button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedSheetHeader(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    extra: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(ListGap),
            verticalArrangement = Arrangement.spacedBy(LabelGap),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            extra?.invoke()
        }
        // IconButton's own size is the full touch target.
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
        }
    }
}
