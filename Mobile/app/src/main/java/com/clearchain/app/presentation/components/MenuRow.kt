package com.clearchain.app.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.CardShape
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.MenuIconTileSize
import com.clearchain.app.ui.theme.ThumbnailShape
import com.clearchain.app.ui.theme.TitleIconSize
import com.clearchain.app.util.HapticUtils

/** The tinted square behind a menu row's icon. */
@Composable
fun MenuIconTile(
    icon: ImageVector,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    Surface(
        color = containerColor,
        shape = CardShape,
        modifier = Modifier.size(MenuIconTileSize)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(TitleIconSize),
                tint = tint
            )
        }
    }
}

/**
 * One line in a grouped menu card (Settings, Profile): the icon tile, the title, an optional
 * subtitle and optional [trailing] content. With [onClick] the whole row is one button, named by
 * its text. Title and subtitle wrap, so large text and long Vietnamese grow the row instead of
 * clipping. The row draws no trailing icon of its own; pass [MenuRowTrailingIcon].
 */
@Composable
fun MenuRow(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val row: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = ListGap),
            horizontalArrangement = Arrangement.spacedBy(CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MenuIconTile(icon, containerColor = iconContainerColor, tint = iconTint)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = titleColor
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            trailing?.invoke()
        }
    }

    if (onClick != null) {
        Surface(
            onClick = {
                HapticUtils.tick(context)
                onClick()
            },
            modifier = modifier,
            color = Color.Transparent,
            shape = ThumbnailShape
        ) { row() }
    } else {
        Box(modifier) { row() }
    }
}

/** A menu row's trailing icon, such as a chevron or open-in-new, in on-surface-variant at [Alpha.Chevron]. */
@Composable
fun MenuRowTrailingIcon(icon: ImageVector) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(ControlIconSize),
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = Alpha.Chevron)
    )
}

/** The divider between two rows of one menu card. */
@Composable
fun MenuRowDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}
