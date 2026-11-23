package com.clearchain.app.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenHPadding

/**
 * The bar that keeps a screen's main action at the bottom. Its surface fills the navigation-bar inset below it, it
 * rides above the keyboard, and its content wraps onto more rows when it doesn't fit.
 *
 * The route uses `SystemBarInsets.StatusBar`, and the screen is
 * `Scaffold(contentWindowInsets = KeyboardOrNavigationBar, snackbarHost = { ClearChainSnackbarHost(…) },
 * bottomBar = { … })` with its content padded by the scaffold's padding. While there's no bar, that padding keeps
 * the content clear of the navigation bar and the keyboard instead.
 */
@Composable
fun BottomActionBar(modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit) {
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(thickness = BorderWidth, color = MaterialTheme.colorScheme.outlineVariant)
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(KeyboardOrNavigationBar)
                    .padding(horizontal = ScreenHPadding, vertical = ListGap),
                horizontalArrangement = Arrangement.spacedBy(ListGap),
                verticalArrangement = Arrangement.spacedBy(ListGap),
                itemVerticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}
