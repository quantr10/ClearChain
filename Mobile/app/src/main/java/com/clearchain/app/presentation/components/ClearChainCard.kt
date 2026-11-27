package com.clearchain.app.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.clearchain.app.ui.theme.CardShape

/**
 * The list card: a `surface` card on `card-shape`. With [onClick] the whole card is clickable, and
 * [onClickLabel] says what a click does ("Open request details") instead of a bare "double tap to activate".
 */
@Composable
fun ClearChainCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    elevation: Dp = 1.dp,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardColors = CardDefaults.cardColors(
        containerColor = containerColor,
        contentColor = contentColor
    )
    val cardElevation = CardDefaults.cardElevation(defaultElevation = elevation)

    if (onClick != null && onClickLabel != null) {
        // Material's clickable Card takes no click label, so the click goes on the content, which fills the card;
        // the card's shape clips its ripple.
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = CardShape,
            colors = cardColors,
            elevation = cardElevation,
            border = border
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().clickable(onClickLabel = onClickLabel, onClick = onClick),
                content = content
            )
        }
    } else if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = CardShape,
            colors = cardColors,
            elevation = cardElevation,
            border = border,
            content = content
        )
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = CardShape,
            colors = cardColors,
            elevation = cardElevation,
            border = border,
            content = content
        )
    }
}

@Composable
fun ClearChainSurfaceCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    content: @Composable ColumnScope.() -> Unit
) {
    ClearChainCard(
        modifier = modifier,
        containerColor = containerColor,
        contentColor = contentColor,
        elevation = 0.dp,
        content = content
    )
}
