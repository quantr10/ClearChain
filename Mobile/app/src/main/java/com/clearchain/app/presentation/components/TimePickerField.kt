package com.clearchain.app.presentation.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.clearchain.app.R
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.ControlHeight
import com.clearchain.app.ui.theme.ControlPadding
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.FieldEndButtonSize
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ShapeMedium

/**
 * A field that opens the time wheels. [value] and what [onTimeSelected] gets are "HH:mm" times, or blank for none.
 * The wheels offer [hours], and [minutesForHour] of the hour picked; with no hours the field doesn't open.
 */
@Composable
fun TimePickerField(
    value: String,
    onTimeSelected: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    isOptional: Boolean = false,
    isError: Boolean = false,
    errorMessage: String? = null,
    enabled: Boolean = true,
    hours: List<Int> = FULL_HOURS,
    minutesForHour: (Int) -> List<Int> = { FULL_MINUTES },
    dialogTitle: String = stringResource(R.string.label_select_time),
    fieldHeight: Dp = ControlHeight,
    fieldShape: Shape = ShapeMedium,
    clearLabel: String? = null
) {
    var showPicker by remember { mutableStateOf(false) }
    val shown = value.ifBlank { placeholder }
    val fieldName = pickerFieldName(label, shown)

    val borderColor = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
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

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(LabelGap)) {
        if (label.isNotEmpty()) {
            OptionalFieldLabel(
                text = label,
                isOptional = isOptional,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = contentColor
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = fieldHeight)
                .border(BorderWidth, borderColor, fieldShape)
                .clickable(enabled = enabled && hours.isNotEmpty(), role = Role.Button) { showPicker = true }
                .semantics { contentDescription = fieldName }
                .padding(horizontal = ControlPadding)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = fieldHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IconGap)
            ) {
                Icon(Icons.Default.AccessTime, null, Modifier.size(DetailIconSize), tint = iconTint)
                Text(
                    text = shown,
                    modifier = Modifier.weight(1f).clearAndSetSemantics { },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (value.isNotBlank()) {
                        contentColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = Alpha.Placeholder)
                    }
                )
                if (value.isNotBlank()) {
                    IconButton(
                        onClick = { onTimeSelected("") },
                        modifier = Modifier.size(FieldEndButtonSize),
                        enabled = enabled
                    ) {
                        Icon(
                            Icons.Default.Clear,
                            clearButtonLabel(clearLabel, label, R.string.cd_clear_time),
                            Modifier.size(DetailIconSize),
                            tint = iconTint
                        )
                    }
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

    if (showPicker) {
        val initialHour = value.takeIf { it.length >= 5 }?.substring(0, 2)?.toIntOrNull()
            ?.takeIf { it in hours }
            ?: hours.firstOrNull()
            ?: 0
        val initialMinutes = minutesForHour(initialHour)
        val initialMinute = value.takeIf { it.length >= 5 }?.substring(3, 5)?.toIntOrNull()
            ?.takeIf { it in initialMinutes }
            ?: initialMinutes.firstOrNull()
            ?: 0
        var hour by remember { mutableIntStateOf(initialHour) }
        var minute by remember { mutableIntStateOf(initialMinute) }

        ConfirmDialog(
            onDismiss = { showPicker = false },
            icon = Icons.Default.AccessTime,
            title = dialogTitle,
            message = stringResource(R.string.msg_select_time_wheels),
            confirmLabel = stringResource(R.string.ok),
            dismissLabel = stringResource(R.string.cancel),
            onConfirm = {
                val h = hour.toString().padStart(2, '0')
                val m = minute.toString().padStart(2, '0')
                onTimeSelected("$h:$m")
                showPicker = false
            }
        ) {
            WheelTimePicker(
                hours = hours,
                minutesForHour = minutesForHour,
                selectedHour = hour,
                selectedMinute = minute,
                onHourChange = { hour = it },
                onMinuteChange = { minute = it }
            )
        }
    }
}

private val FULL_HOURS = (0..23).toList()
private val FULL_MINUTES = (0..59).toList()
