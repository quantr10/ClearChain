package com.clearchain.app.presentation.grocery.createlisting

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import coil.compose.AsyncImage
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.FoodAnalysisData
import com.clearchain.app.presentation.components.ClearChainButton
import com.clearchain.app.presentation.components.ClearChainOutlinedButton
import com.clearchain.app.presentation.components.EqualOrStackedRow
import com.clearchain.app.presentation.components.SectionCard
import com.clearchain.app.presentation.components.UpdatingBar
import com.clearchain.app.presentation.grocery.listingform.ListingField
import com.clearchain.app.presentation.grocery.listingform.ListingFormValues
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.ControlIconSize
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListingThumbnailSize
import com.clearchain.app.ui.theme.ThumbnailShape
import com.clearchain.app.ui.theme.TileIconSize

// ── Suggestion ───────────────────────────────────────────────────────────────

/** What AI suggested, normalised the way `ApplyAISuggestions` applies it. */
@Immutable
data class AiSuggestion(
    val title: String,
    val category: String,
    val expiryDate: String,
    val description: String,
    val notes: String
)

/** This result as the form would hold it: the category uppercased, the expiry's date part. */
fun FoodAnalysisData.toSuggestion(): AiSuggestion = AiSuggestion(
    title = title,
    category = category.uppercase(),
    expiryDate = expiryDate.take(10),
    description = description,
    notes = notes
)

/** The fields whose value equals a non-blank value of this suggestion: the ones still holding what AI put there. */
fun AiSuggestion.filledFields(values: ListingFormValues): Set<ListingField> = buildSet {
    fun check(field: ListingField, suggested: String, current: String) {
        if (suggested.isNotBlank() && suggested == current) add(field)
    }
    check(ListingField.TITLE, title, values.title)
    check(ListingField.CATEGORY, category, values.category)
    check(ListingField.EXPIRY, expiryDate, values.expiryDate)
    check(ListingField.DESCRIPTION, description, values.description)
    check(ListingField.NOTES, notes, values.notes)
}

/**
 * True when the grocery hasn't touched anything AI fills: title, description, notes and expiry are blank or still
 * [previous]'s values, and the category is unchosen or still [previous]'s.
 */
fun ListingFormValues.isUntouched(previous: AiSuggestion?): Boolean {
    fun untouched(current: String, suggested: String?) = current.isBlank() || current == suggested
    return untouched(title, previous?.title) &&
        untouched(description, previous?.description) &&
        untouched(notes, previous?.notes) &&
        untouched(expiryDate, previous?.expiryDate) &&
        untouched(category, previous?.category)
}

/** [field]'s value in these values. */
fun ListingFormValues.valueOf(field: ListingField): String = when (field) {
    ListingField.TITLE -> title
    ListingField.CATEGORY -> category
    ListingField.QUANTITY -> quantity
    ListingField.UNIT -> unit
    ListingField.EXPIRY -> expiryDate
    ListingField.DESCRIPTION -> description
    ListingField.NOTES -> notes
}

/** Saves an [AiSuggestion] or null across recreation, as its five strings. */
val AiSuggestionSaver: Saver<AiSuggestion?, Any> = listSaver(
    save = { s -> s?.let { listOf(it.title, it.category, it.expiryDate, it.description, it.notes) }.orEmpty() },
    restore = { saved -> if (saved.isEmpty()) null else AiSuggestion(saved[0], saved[1], saved[2], saved[3], saved[4]) }
)

// ── Block ────────────────────────────────────────────────────────────────────

/** What the photo block is showing. */
sealed interface PhotoAiState {
    /** No photo yet: one button that adds one. */
    data object Empty : PhotoAiState

    /** The photo is being analysed; the form stays usable. */
    data object Analyzing : PhotoAiState

    /** The analysis failed; the photo will still be posted. */
    data object Failed : PhotoAiState

    /** AI has a result but the grocery has typed already: replace theirs? */
    data class Asking(val title: String) : PhotoAiState

    /** AI filled [count] fields that still hold its values. [scores] is the result's line, when it's still known. */
    data class Filled(val count: Int, val scores: FoodAnalysisData?) : PhotoAiState

    /** A photo with nothing from AI to show. */
    data object PhotoOnly : PhotoAiState
}

/**
 * The listing's photo and what AI made of it, in one card at the top of the form. Every action is a text button;
 * Keep mine and Use AI details share a row or stack.
 */
@Composable
fun PhotoAiBlock(
    photo: Uri?,
    block: PhotoAiState,
    onAddPhoto: () -> Unit,
    onChangePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onRetry: () -> Unit,
    onKeepMine: () -> Unit,
    onUseAi: () -> Unit,
    onUndo: () -> Unit,
    enabled: Boolean
) {
    SectionCard(title = "") {
        if (photo == null || block == PhotoAiState.Empty) {
            AddPhotoRow(onAddPhoto = onAddPhoto, enabled = enabled)
            return@SectionCard
        }
        Row(horizontalArrangement = Arrangement.spacedBy(CardPadding), verticalAlignment = Alignment.Top) {
            AsyncImage(
                model = photo,
                contentDescription = null,
                modifier = Modifier
                    .size(ListingThumbnailSize)
                    .clip(ThumbnailShape),
                contentScale = ContentScale.Crop
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LabelGap)) {
                val change = stringResource(R.string.action_change_photo) to onChangePhoto
                val remove = stringResource(R.string.action_remove_photo) to onRemovePhoto
                when (block) {
                    PhotoAiState.Analyzing -> {
                        IconLine(Icons.Default.AutoAwesome, stringResource(R.string.label_analyzing_food))
                        UpdatingBar(visible = true)
                        Links(listOf(change, remove), enabled)
                    }
                    PhotoAiState.Failed -> {
                        IconLine(
                            Icons.Default.ErrorOutline,
                            stringResource(R.string.ai_failed_title),
                            color = MaterialTheme.colorScheme.error
                        )
                        SupportText(stringResource(R.string.ai_failed_message))
                        Links(listOf(stringResource(R.string.retry) to onRetry, change), enabled)
                    }
                    is PhotoAiState.Asking -> {
                        IconLine(Icons.Default.AutoAwesome, stringResource(R.string.ai_conflict_title, block.title))
                        SupportText(stringResource(R.string.ai_conflict_message))
                        EqualOrStackedRow(modifier = Modifier.fillMaxWidth()) {
                            ClearChainOutlinedButton(
                                text = stringResource(R.string.action_keep_mine),
                                onClick = onKeepMine,
                                enabled = enabled,
                                fillMaxWidth = true
                            )
                            ClearChainButton(
                                text = stringResource(R.string.action_use_ai_details),
                                onClick = onUseAi,
                                enabled = enabled
                            )
                        }
                    }
                    is PhotoAiState.Filled -> {
                        IconLine(
                            Icons.Default.AutoAwesome,
                            pluralStringResource(R.plurals.ai_filled_fields, block.count, block.count),
                            color = MaterialTheme.colorScheme.primary
                        )
                        block.scores?.let { result ->
                            SupportText(
                                stringResource(
                                    R.string.ai_scores,
                                    (result.confidence * 100).toInt(),
                                    result.qualityGrade,
                                    result.freshnessScore
                                )
                            )
                        }
                        Links(listOf(change, remove, stringResource(R.string.action_undo) to onUndo), enabled)
                    }
                    PhotoAiState.PhotoOnly, PhotoAiState.Empty -> Links(listOf(change, remove), enabled)
                }
            }
        }
    }
}

/** The empty block: one button, a dashed box with the add-photo icon, what it does, and a chevron. */
@Composable
private fun AddPhotoRow(onAddPhoto: () -> Unit, enabled: Boolean) {
    val outline = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onAddPhoto),
        horizontalArrangement = Arrangement.spacedBy(CardPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(ListingThumbnailSize)
                .drawBehind {
                    val dash = LabelGap.toPx()
                    drawRoundRect(
                        color = outline,
                        cornerRadius = CornerRadius(LabelGap.toPx() * 2),
                        style = Stroke(
                            width = BorderWidth.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash))
                        )
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.AddAPhoto,
                contentDescription = null,
                modifier = Modifier.size(TileIconSize),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LabelGap)) {
            Text(
                text = stringResource(R.string.label_add_photo),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            SupportText(stringResource(R.string.label_photo_ai_hint))
        }
        Icon(
            Icons.Default.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(ControlIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The block's headline: an icon and one line, wrapping. */
@Composable
private fun IconLine(icon: ImageVector, text: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Row(horizontalArrangement = Arrangement.spacedBy(IconGap), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(DetailIconSize), tint = color)
        Text(text = text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = color)
    }
}

/** A supporting line in on-surface-variant. */
@Composable
private fun SupportText(text: String) {
    Text(text = text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The block's actions as text buttons that wrap onto more rows. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Links(links: List<Pair<String, () -> Unit>>, enabled: Boolean) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(IconGap)) {
        links.forEach { (label, onClick) ->
            TextButton(onClick = onClick, enabled = enabled) {
                Text(text = label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
