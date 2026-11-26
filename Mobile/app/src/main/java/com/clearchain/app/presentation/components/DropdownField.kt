package com.clearchain.app.presentation.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.ControlHeight
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.ControlPadding
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ShapeMedium

/**
 * A field that picks one of [options] from a menu, drawn like [ClearChainTextField]: an optional [label] above,
 * the value (or [placeholder]) in a box that grows with the text, and an error line below.
 *
 * It's named like the picker fields: its label, or else the enclosing [LocalFieldLabel], then what it shows
 * ("Category, Meat").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> DropdownField(
    value: T?,
    options: List<T>,
    optionLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "",
    placeholder: String = "",
    isError: Boolean = false,
    errorMessage: String? = null,
    enabled: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    val shown = value?.let { optionLabel(it) } ?: placeholder
    val fieldName = pickerFieldName(label, shown)

    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = Alpha.Disabled)
    }
    val iconTint = if (enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = Alpha.Disabled)
    }
    val valueColor = when {
        value == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = Alpha.Placeholder)
        else -> contentColor
    }
    val borderColor = when {
        isError -> MaterialTheme.colorScheme.error
        !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = Alpha.Disabled)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(LabelGap)) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = contentColor
            )
        }
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { if (enabled) expanded = it }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = ControlHeight)
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled)
                    .border(BorderWidth, borderColor, ShapeMedium)
                    .semantics { contentDescription = fieldName }
                    .padding(horizontal = ControlPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IconGap)
            ) {
                Text(
                    text = shown,
                    style = MaterialTheme.typography.labelSmall,
                    color = valueColor,
                    modifier = Modifier
                        .weight(1f)
                        .clearAndSetSemantics { }
                )
                Icon(
                    if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(ControlIconSize),
                    tint = iconTint
                )
            }
            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(optionLabel(option), style = MaterialTheme.typography.labelSmall) },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        },
                        leadingIcon = {
                            // Always takes the slot, so the labels stay on one edge as the selection moves.
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(ControlIconSize),
                                tint = if (option == value) MaterialTheme.colorScheme.primary else Color.Transparent
                            )
                        }
                    )
                }
            }
        }
        if (isError && !errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = LabelGap)
            )
        }
    }
}
