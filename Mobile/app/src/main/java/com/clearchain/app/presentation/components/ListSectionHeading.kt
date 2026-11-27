package com.clearchain.app.presentation.components

import androidx.annotation.PluralsRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.IconGap

/**
 * The heading of one section in a sectioned list: an icon in [iconTint], the bold [label] and the [count], read as
 * one heading ("Expiring soon, 2 listings", with [countLabel] for the plural). An optional [action] sits at the
 * end, and wraps below when both don't fit.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ListSectionHeading(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    count: Int,
    @PluralsRes countLabel: Int,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    val name = "$label, ${pluralStringResource(countLabel, count, count)}"
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.clearAndSetSemantics {
                heading()
                contentDescription = name
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(IconGap)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(DetailIconSize), tint = iconTint)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        action?.invoke()
    }
}
