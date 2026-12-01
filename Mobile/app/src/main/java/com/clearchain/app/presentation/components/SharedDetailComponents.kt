package com.clearchain.app.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clearchain.app.ui.theme.ActionCardShape
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.SectionElevation

/**
 * A card on a dashboard (or a block like one elsewhere): a [title] read as a heading, an
 * optional [action] at the end of the title row, then [content]. A blank title with no action
 * leaves out the title row.
 */
@Composable
fun DashboardSection(
    title: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val resolvedContentColor = contentColorFor(containerColor)
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = containerColor,
        contentColor = resolvedContentColor,
        shape = ActionCardShape,
        shadowElevation = SectionElevation
    ) {
        Column(
            modifier = Modifier.padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(IconGap)
        ) {
            if (title.isNotBlank() || action != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (title.isNotBlank()) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = resolvedContentColor,
                            // Wraps beside the action rather than pushing it off the row.
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .semantics { heading() }
                        )
                    }
                    action?.invoke()
                }
            }
            content()
        }
    }
}

/**
 * A titled card for one section of a detail screen. The header row is left out when there is
 * neither a [title] nor an [action], so a blank [title] gives a card whose content starts at the
 * top padding (request details' status card).
 */
@Composable
fun SectionCard(
    title: String,
    action: (@Composable () -> Unit)? = null,
    contentSpacing: Dp = IconGap,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = SectionElevation)
    ) {
        Column(
            modifier = Modifier.padding(CardPadding),
            verticalArrangement = Arrangement.spacedBy(contentSpacing)
        ) {
            if (title.isNotBlank() || action != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (title.isNotBlank()) {
                        Text(
                            title,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    action?.invoke()
                }
            }
            content()
        }
    }
}

/** Icon plus one line of compact text, the row style used inside cards and section cards. */
@Composable
fun CompactDetailRow(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    iconTint: Color = textColor,
    maxLines: Int = Int.MAX_VALUE
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(IconGap)
    ) {
        Icon(icon, null, Modifier.size(DetailIconSize), tint = iconTint)
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Small round icon button laid over an image, e.g. to share or zoom it. */
@Composable
fun ImageActionButton(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(24.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (loading) {
                InlineSpinner(color = tint)
            } else {
                Icon(icon, label, Modifier.size(18.dp), tint = tint)
            }
        }
    }
}

/** Shows state-backed feedback through the app's single Material snackbar pattern. */
@Composable
fun SnackbarMessageEffect(
    snackbarHostState: SnackbarHostState,
    message: String?,
    duration: SnackbarDuration = SnackbarDuration.Short
) {
    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message = message, duration = duration)
        }
    }
}
