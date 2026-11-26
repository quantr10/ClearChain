package com.clearchain.app.presentation.grocery.listingform

import androidx.annotation.PluralsRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.clearchain.app.R
import com.clearchain.app.domain.model.FoodCategory
import com.clearchain.app.presentation.components.ClearChainTextField
import com.clearchain.app.presentation.components.DatePickerField
import com.clearchain.app.presentation.components.DropdownField
import com.clearchain.app.presentation.components.EqualOrStackedRow
import com.clearchain.app.presentation.components.LocalFieldLabel
import com.clearchain.app.presentation.components.OptionalFieldLabel
import com.clearchain.app.presentation.components.SectionCard
import com.clearchain.app.presentation.components.TodayOrLaterDates
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.BadgeIconSize
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import java.time.DateTimeException
import java.time.LocalDate

/** The listing form's fields, in the order the form shows them. */
enum class ListingField { TITLE, CATEGORY, QUANTITY, UNIT, EXPIRY, DESCRIPTION, NOTES }

/** What the listing form holds. [category] is a [FoodCategory] name, or "" when none is chosen. */
data class ListingFormValues(
    val title: String,
    val category: String,
    val quantity: String,
    val unit: String,
    /** `yyyy-MM-dd`, or "". */
    val expiryDate: String,
    val description: String,
    val notes: String
)

/** Saves a [ListingFormValues] or null across recreation, as its seven strings. */
val ListingFormValuesSaver: Saver<ListingFormValues?, Any> = listSaver(
    save = { values ->
        values?.let {
            listOf(it.title, it.category, it.quantity, it.unit, it.expiryDate, it.description, it.notes)
        }.orEmpty()
    },
    restore = { saved ->
        if (saved.isEmpty()) null else ListingFormValues(saved[0], saved[1], saved[2], saved[3], saved[4], saved[5], saved[6])
    }
)

/** The ViewModel's error for each field, or null. Notes have none. */
data class ListingFormErrors(
    val title: String? = null,
    val category: String? = null,
    val quantity: String? = null,
    val unit: String? = null,
    val expiryDate: String? = null,
    val description: String? = null
)

/** The units a listing can be measured in, stored as written. */
val ListingUnits: List<String> = listOf("kg", "g", "L", "mL", "pieces", "boxes", "bags")

private val IsoDate = Regex("^\\d{4}-\\d{2}-\\d{2}$")

/**
 * The fields wrong now, by the same rules as the create and edit ViewModels' validation, in form order. The form
 * shows a ViewModel's error only while its field is in this set.
 */
fun listingFormProblems(values: ListingFormValues, today: LocalDate = LocalDate.now()): Set<ListingField> =
    ListingField.entries.filter { field ->
        when (field) {
            ListingField.TITLE -> values.title.isBlank() || values.title.length < 3
            ListingField.CATEGORY -> values.category.isBlank()
            ListingField.QUANTITY -> (values.quantity.toIntOrNull() ?: 0) <= 0
            ListingField.UNIT -> values.unit.isBlank()
            ListingField.EXPIRY -> !isValidExpiry(values.expiryDate, today)
            ListingField.DESCRIPTION -> values.description.isBlank()
            ListingField.NOTES -> false
        }
    }.toSet()

private fun isValidExpiry(date: String, today: LocalDate): Boolean {
    if (!IsoDate.matches(date)) return false
    return try {
        !LocalDate.parse(date).isBefore(today)
    } catch (_: DateTimeException) {
        false
    }
}

/** Brings the listing form's first wrong field into view. */
@OptIn(ExperimentalFoundationApi::class)
@Stable
class ListingFormScroll internal constructor() {
    internal val requesters: Map<ListingField, BringIntoViewRequester> =
        ListingField.entries.associateWith { BringIntoViewRequester() }

    /** Scrolls the form so the first of [problems], in form order, is in view. */
    suspend fun showFirst(problems: Set<ListingField>) {
        val first = ListingField.entries.firstOrNull { it in problems } ?: return
        requesters.getValue(first).bringIntoView()
    }
}

/** A [ListingFormScroll] that lives as long as the form. */
@Composable
fun rememberListingFormScroll(): ListingFormScroll = remember { ListingFormScroll() }

// ── Form ─────────────────────────────────────────────────────────────────────

/**
 * The listing form shared by Create and Edit: [photoBlock], then title, category, quantity with unit and expiry in
 * one card, description and notes in another, and the pickup hours under them.
 *
 * Each field shows its [errors] message only while it's in [problems]. A field in [aiFilled] carries an "AI" mark
 * after its label, and an AI expiry asks to be checked against the label.
 */
@Composable
fun ListingFormFields(
    values: ListingFormValues,
    errors: ListingFormErrors,
    problems: Set<ListingField>,
    onChange: (ListingField, String) -> Unit,
    enabled: Boolean,
    groceryHours: String?,
    onOpenProfile: () -> Unit,
    scroll: ListingFormScroll,
    modifier: Modifier = Modifier,
    aiFilled: Set<ListingField> = emptySet(),
    photoBlock: @Composable () -> Unit = {}
) {
    fun errorOf(field: ListingField, message: String?): String? = message.takeIf { field in problems }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ListGap)) {
        photoBlock()

        SectionCard(title = "", contentSpacing = ListGap) {
            FormField(ListingField.TITLE, stringResource(R.string.label_title), aiFilled, scroll, enabled) {
                val error = errorOf(ListingField.TITLE, errors.title)
                ClearChainTextField(
                    value = values.title,
                    onValueChange = { onChange(ListingField.TITLE, it) },
                    placeholder = stringResource(R.string.label_title_placeholder),
                    imeAction = ImeAction.Next,
                    isError = error != null,
                    errorMessage = error,
                    enabled = enabled
                )
            }
            FormField(ListingField.CATEGORY, stringResource(R.string.label_category), aiFilled, scroll, enabled) {
                val error = errorOf(ListingField.CATEGORY, errors.category)
                DropdownField(
                    value = FoodCategory.entries.firstOrNull { it.name == values.category },
                    options = FoodCategory.entries,
                    optionLabel = { stringResource(it.labelResId) },
                    onSelect = { onChange(ListingField.CATEGORY, it.name) },
                    placeholder = stringResource(R.string.hint_choose_category),
                    isError = error != null,
                    errorMessage = error,
                    enabled = enabled
                )
            }
            EqualOrStackedRow(modifier = Modifier.fillMaxWidth()) {
                FormField(ListingField.QUANTITY, stringResource(R.string.label_quantity_short), aiFilled, scroll, enabled) {
                    val error = errorOf(ListingField.QUANTITY, errors.quantity)
                    ClearChainTextField(
                        value = values.quantity,
                        onValueChange = { onChange(ListingField.QUANTITY, it) },
                        placeholder = stringResource(R.string.hint_quantity_number),
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next,
                        isError = error != null,
                        errorMessage = error,
                        enabled = enabled
                    )
                }
                FormField(ListingField.UNIT, stringResource(R.string.label_unit), aiFilled, scroll, enabled) {
                    val error = errorOf(ListingField.UNIT, errors.unit)
                    DropdownField(
                        value = values.unit.takeIf { it.isNotBlank() },
                        options = ListingUnits,
                        optionLabel = { it },
                        onSelect = { onChange(ListingField.UNIT, it) },
                        isError = error != null,
                        errorMessage = error,
                        enabled = enabled
                    )
                }
            }
            FormField(ListingField.EXPIRY, stringResource(R.string.label_expiry_date), aiFilled, scroll, enabled) {
                val error = errorOf(ListingField.EXPIRY, errors.expiryDate)
                DatePickerField(
                    value = values.expiryDate,
                    onDateSelected = { onChange(ListingField.EXPIRY, it) },
                    placeholder = stringResource(R.string.hint_select_expiry_date),
                    isError = error != null,
                    errorMessage = error,
                    enabled = enabled,
                    selectableDates = TodayOrLaterDates,
                    onClearDate = { onChange(ListingField.EXPIRY, "") }
                )
                if (ListingField.EXPIRY in aiFilled) {
                    Text(
                        text = stringResource(R.string.hint_ai_expiry),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = LabelGap)
                    )
                }
            }
        }

        SectionCard(title = "", contentSpacing = ListGap) {
            FormField(ListingField.DESCRIPTION, stringResource(R.string.label_description), aiFilled, scroll, enabled) {
                val error = errorOf(ListingField.DESCRIPTION, errors.description)
                ClearChainTextField(
                    value = values.description,
                    onValueChange = { onChange(ListingField.DESCRIPTION, it) },
                    placeholder = stringResource(R.string.label_description_placeholder),
                    imeAction = ImeAction.Next,
                    isError = error != null,
                    errorMessage = error,
                    enabled = enabled,
                    singleLine = false,
                    minLines = 2
                )
            }
            FormField(
                field = ListingField.NOTES,
                label = stringResource(R.string.label_notes),
                aiFilled = aiFilled,
                scroll = scroll,
                enabled = enabled,
                optional = true
            ) {
                ClearChainTextField(
                    value = values.notes,
                    onValueChange = { onChange(ListingField.NOTES, it) },
                    placeholder = stringResource(R.string.label_notes_placeholder),
                    imeAction = ImeAction.Default,
                    enabled = enabled,
                    singleLine = false,
                    minLines = 2
                )
            }
        }

        PickupHoursLine(groceryHours = groceryHours, onOpenProfile = onOpenProfile)
    }
}

/**
 * One field with the form's own label row above it. The field gets the label through [LocalFieldLabel], so its
 * clear button and picker name use it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FormField(
    field: ListingField,
    label: String,
    aiFilled: Set<ListingField>,
    scroll: ListingFormScroll,
    enabled: Boolean,
    optional: Boolean = false,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(scroll.requesters.getValue(field)),
        verticalArrangement = Arrangement.spacedBy(LabelGap)
    ) {
        FieldLabelRow(label = label, optional = optional, aiFilled = field in aiFilled, enabled = enabled)
        CompositionLocalProvider(LocalFieldLabel provides label) {
            content()
        }
    }
}

/** A field's label, "(optional)" when it is, and the "AI" mark when AI filled it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FieldLabelRow(label: String, optional: Boolean, aiFilled: Boolean, enabled: Boolean) {
    val color = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = Alpha.Disabled)
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(IconGap),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        OptionalFieldLabel(
            text = label,
            isOptional = optional,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = color
        )
        if (aiFilled) {
            val markName = stringResource(R.string.cd_ai_filled)
            Row(
                modifier = Modifier.clearAndSetSemantics { contentDescription = markName },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LabelGap)
            ) {
                Icon(
                    Icons.Default.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(BadgeIconSize),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.label_ai_mark),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/** Where pickup hours come from: the grocery's profile, with a way there to change or add them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PickupHoursLine(groceryHours: String?, onOpenProfile: () -> Unit) {
    val hours = groceryHours?.takeIf { it.isNotBlank() }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(IconGap),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Schedule,
            contentDescription = null,
            modifier = Modifier.size(DetailIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = if (hours != null) {
                stringResource(R.string.label_pickup_hours_profile, hours)
            } else {
                stringResource(R.string.label_no_pickup_hours)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = onOpenProfile) {
            Text(
                text = stringResource(if (hours != null) R.string.action_change else R.string.action_add_in_profile),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * "Fix 2 fields to …" above a form's bottom-bar button, in error, as a polite live region. Draws nothing for a
 * [count] of 0.
 */
@Composable
fun FixFieldsLine(count: Int, @PluralsRes text: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    Row(
        modifier = modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(IconGap)
    ) {
        Icon(
            Icons.Default.ErrorOutline,
            contentDescription = null,
            modifier = Modifier.size(DetailIconSize),
            tint = MaterialTheme.colorScheme.error
        )
        Text(
            text = pluralStringResource(text, count, count),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}
