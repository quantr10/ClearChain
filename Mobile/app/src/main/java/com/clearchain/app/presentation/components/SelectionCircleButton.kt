package com.clearchain.app.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import com.clearchain.app.ui.theme.ActionIconButtonSize
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.DetailIconSize

/**
 * The round check shown while a list is selecting.
 *
 * - With a null [onCheckedChange] it's only drawn: the row around it is the control, and the circle isn't read.
 * - With a [name] it's a checkbox read by that name and its state.
 * - Otherwise it's a clickable circle, as on Verify and Inventory.
 */
@Composable
fun SelectionCircleButton(
    checked: Boolean,
    onCheckedChange: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    name: String? = null
) {
    val color = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val border = if (checked) null else BorderStroke(BorderWidth, MaterialTheme.colorScheme.outlineVariant)
    val content: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (checked) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(DetailIconSize),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }

    if (onCheckedChange == null) {
        Surface(
            modifier = modifier.size(ActionIconButtonSize).clearAndSetSemantics { },
            shape = CircleShape,
            color = color,
            border = border,
            content = content
        )
    } else {
        Surface(
            onClick = onCheckedChange,
            modifier = modifier
                .size(ActionIconButtonSize)
                .disabledIf(!enabled)
                .then(
                    if (name != null) {
                        Modifier.semantics {
                            contentDescription = name
                            role = Role.Checkbox
                            toggleableState = ToggleableState(checked)
                        }
                    } else {
                        Modifier
                    }
                ),
            enabled = enabled,
            shape = CircleShape,
            color = color,
            border = border,
            content = content
        )
    }
}
