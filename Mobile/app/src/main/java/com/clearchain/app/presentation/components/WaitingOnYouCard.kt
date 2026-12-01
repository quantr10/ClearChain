package com.clearchain.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.clearchain.app.R
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.MinTouchTarget
import com.clearchain.app.ui.theme.ThumbnailShape
import com.clearchain.app.ui.theme.TitleIconSize
import com.clearchain.app.ui.theme.WaitingDiscSize

/**
 * One kind of work waiting on the viewer: how many, the sentence that says so ("3 requests to
 * approve"), its status colours and icon, and where it's done ([clickLabel] says where).
 */
data class WaitingItem(
    val count: Int,
    val text: String,
    val icon: ImageVector,
    val background: Color,
    val content: Color,
    val clickLabel: String,
    val onClick: () -> Unit
)

/**
 * "Waiting on you": a row for each of [items] with a count above zero, in order, each opening
 * where that work is done. With none, one line says nothing is waiting, so the card keeps its
 * place on the page.
 */
@Composable
fun WaitingOnYouCard(items: List<WaitingItem>) {
    val waiting = items.filter { it.count > 0 }
    DashboardSection(title = stringResource(R.string.section_waiting_on_you)) {
        if (waiting.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CardPadding)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(TitleIconSize)
                )
                Text(
                    text = stringResource(R.string.waiting_nothing),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                waiting.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(thickness = BorderWidth, color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    WaitingRow(item)
                }
            }
        }
    }
}

/** One waiting row: the status disc, the sentence with its count in bold, and a chevron. */
@Composable
private fun WaitingRow(item: WaitingItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ThumbnailShape)
            .clickable(role = Role.Button, onClickLabel = item.clickLabel, onClick = item.onClick)
            .heightIn(min = MinTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CardPadding)
    ) {
        Box(
            modifier = Modifier
                .size(WaitingDiscSize)
                .clip(CircleShape)
                .background(item.background),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = item.content,
                modifier = Modifier.size(TitleIconSize)
            )
        }
        Text(
            text = boldCount(item.text, item.count),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** [text] with the first occurrence of [count] in bold; plain when the translation spells it differently. */
private fun boldCount(text: String, count: Int): AnnotatedString {
    val number = count.toString()
    val start = text.indexOf(number)
    if (start < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text.substring(0, start))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(number) }
        append(text.substring(start + number.length))
    }
}
