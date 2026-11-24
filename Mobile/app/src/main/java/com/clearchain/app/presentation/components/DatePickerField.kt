package com.clearchain.app.presentation.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import com.clearchain.app.util.DateTimeUtils
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Allows today and any later day; the picker reports days as UTC midnight. */
@OptIn(ExperimentalMaterial3Api::class)
object TodayOrLaterDates : SelectableDates {
    override fun isSelectableDate(utcTimeMillis: Long): Boolean =
        !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneId.of("UTC")).toLocalDate().isBefore(LocalDate.now())
}

/**
 * A field that opens the calendar. [value] and what [onDateSelected] gets are ISO `yyyy-MM-dd` dates; the field
 * shows the date in the app language's own form, and is named by its label and then that date.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    value: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "",
    placeholder: String = "",
    isError: Boolean = false,
    errorMessage: String? = null,
    enabled: Boolean = true,
    selectableDates: SelectableDates = DatePickerDefaults.AllDates,
    onClearDate: (() -> Unit)? = null,
    clearLabel: String? = null
) {
    var showPicker by remember { mutableStateOf(false) }
    val shown = if (value.isBlank()) placeholder else DateTimeUtils.formatDate(value)
    val fieldName = pickerFieldName(label, shown)

    val borderColor = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
    val borderWidth = BorderWidth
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
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ControlHeight)
                .border(borderWidth, borderColor, ShapeMedium)
                .clickable(enabled = enabled, role = Role.Button) { showPicker = true }
                .semantics { contentDescription = fieldName }
                .padding(horizontal = ControlPadding)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = ControlHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IconGap)
            ) {
                Icon(Icons.Default.CalendarToday, null, Modifier.size(DetailIconSize), tint = iconTint)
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
                if (value.isNotBlank() && onClearDate != null) {
                    IconButton(
                        onClick = { onClearDate() },
                        modifier = Modifier.size(FieldEndButtonSize),
                        enabled = enabled
                    ) {
                        Icon(
                            Icons.Default.Clear,
                            clearButtonLabel(clearLabel, label, R.string.cd_clear_date),
                            Modifier.size(DetailIconSize),
                            tint = iconTint
                        )
                    }
                }
            }
        }
        if (isError && errorMessage != null) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = LabelGap)
            )
        }
    }

    if (showPicker) {
        // Built when the dialog opens, not once per field: the selectable days can change
        // while the field is on screen (a range's other end moves, data arrives), and the
        // calendar should open on the date the field currently shows.
        val initialMillis = runCatching {
            LocalDate.parse(value.take(10)).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        }.getOrNull()
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            selectableDates = selectableDates
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                ClearChainButton(
                    text = stringResource(R.string.ok),
                    fillMaxWidth = false,
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val date = Instant.ofEpochMilli(millis)
                                .atZone(ZoneId.of("UTC"))
                                .toLocalDate()
                            onDateSelected(date.toString())
                        }
                        showPicker = false
                    }
                )
            },
            dismissButton = {
                ClearChainOutlinedButton(
                    text = stringResource(R.string.cancel),
                    onClick = { showPicker = false }
                )
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
