package com.clearchain.app.presentation.shared.requestdetail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import coil.compose.AsyncImage
import com.clearchain.app.R
import com.clearchain.app.data.remote.dto.DisputeListItemData
import com.clearchain.app.data.remote.dto.MyDisputeData
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.dispute.DisputeStatusBadge
import com.clearchain.app.presentation.dispute.NgoDisputeReason
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.CardShape
import com.clearchain.app.ui.theme.ControlPadding
import com.clearchain.app.ui.theme.DisputePhotoHeight
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap

/**
 * The dispute on a pickup, as the admin sees it: where it stands (open or one of the outcomes),
 * what the NGO reported, and, while it is open, the button that resolves it. The party contact
 * details are already on the request screen, so they are not repeated here.
 */
@Composable
internal fun AdminDisputeSection(
    dispute: DisputeListItemData,
    onResolve: () -> Unit
) {
    DisputeSummaryCard(
        title = stringResource(R.string.dispute_title),
        status = dispute.status,
        reason = dispute.reason,
        description = dispute.ngoStatement,
        groceryStatement = dispute.groceryStatement,
        adminResolution = dispute.adminResolution,
        photoUrl = dispute.photoEvidenceUrl
    ) {
        // An open dispute is resolved directly; there is no review step to claim it first.
        if (dispute.status == "open") {
            ClearChainButton(
                text = stringResource(R.string.dispute_resolve_title),
                icon = Icons.Default.Gavel,
                onClick = onResolve
            )
        }
    }
}

/** The NGO's own dispute on a pickup: the same card the admin sees, without the actions. */
@Composable
internal fun MyDisputeSection(dispute: MyDisputeData) {
    DisputeSummaryCard(
        title = stringResource(R.string.report_yours),
        status = dispute.status,
        reason = dispute.reason,
        description = dispute.ngoStatement,
        groceryStatement = null,
        adminResolution = dispute.adminResolution,
        photoUrl = dispute.photoEvidenceUrl
    )
}

@Composable
private fun DisputeSummaryCard(
    title: String,
    status: String,
    reason: String,
    description: String?,
    groceryStatement: String?,
    adminResolution: String?,
    photoUrl: String?,
    actions: @Composable ColumnScope.() -> Unit = {}
) {
    SectionCard(
        title = title,
        action = { DisputeStatusBadge(status) }
    ) {
        // Reasons are stored as keys; older rows may hold free text, which is shown as-is.
        val reasonLabel = NgoDisputeReason.label(reason)
        DisputeField(stringResource(R.string.dispute_reason_section), reasonLabel)

        description?.takeIf { it.isNotBlank() }?.let {
            DisputeField(stringResource(R.string.dispute_ngo_statement), it)
        }
        groceryStatement?.takeIf { it.isNotBlank() }?.let {
            DisputeField(stringResource(R.string.dispute_grocery_statement), it)
        }
        adminResolution?.takeIf { it.isNotBlank() }?.let {
            DisputeField(stringResource(R.string.dispute_admin_resolution), it)
        }

        photoUrl?.takeIf { it.isNotBlank() }?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = stringResource(R.string.dispute_photo_evidence),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(DisputePhotoHeight)
                    .clip(CardShape)
            )
        }

        actions()
    }
}

@Composable
private fun DisputeField(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(LabelGap)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // One line is exactly as tall as the action buttons; longer text grows from there.
        ClearChainSurfaceCard {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = ClearChainButtonDefaults.Height)
                    .padding(horizontal = CardPadding, vertical = ControlPadding),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    value,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
internal fun ResolveDisputeDialog(
    outcome: String,
    groceryStatement: String,
    note: String,
    isResolving: Boolean,
    onOutcomeChange: (String) -> Unit,
    onGroceryStatementChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val outcomes = listOf(
        "resolved_ngo" to stringResource(R.string.dispute_outcome_ngo),
        "resolved_grocery" to stringResource(R.string.dispute_outcome_grocery),
        "dismissed" to stringResource(R.string.dispute_outcome_dismissed)
    )
    // The note is required; a press without one marks the field rather than showing a snackbar behind the dialog.
    var noteMissing by rememberSaveable { mutableStateOf(false) }

    ConfirmDialog(
        onDismiss = onDismiss,
        icon = Icons.Default.Gavel,
        title = stringResource(R.string.dispute_resolve_title),
        confirmLabel = stringResource(R.string.dispute_mark_resolved),
        dismissLabel = stringResource(R.string.cancel),
        confirmEnabled = !isResolving,
        confirmLoading = isResolving,
        onConfirm = {
            if (note.isBlank()) noteMissing = true else onConfirm()
        }
    ) {
        Text(stringResource(R.string.dispute_resolve_outcome_label), style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(LabelGap))
        Column(modifier = Modifier.selectableGroup()) {
            outcomes.forEach { (value, label) ->
                RadioOptionRow(
                    label = label,
                    selected = outcome == value,
                    onClick = { onOutcomeChange(value) },
                    enabled = !isResolving
                )
            }
        }

        Spacer(Modifier.height(ListGap))
        ClearChainTextField(
            value = groceryStatement,
            onValueChange = onGroceryStatementChange,
            label = stringResource(R.string.dispute_grocery_statement),
            isOptional = true,
            placeholder = stringResource(R.string.dispute_grocery_statement_placeholder),
            singleLine = false,
            minLines = 2,
            enabled = !isResolving,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(ListGap))
        ClearChainTextField(
            value = note,
            onValueChange = {
                noteMissing = false
                onNoteChange(it)
            },
            label = stringResource(R.string.dispute_resolution_note),
            placeholder = stringResource(R.string.dispute_resolution_note_placeholder),
            isError = noteMissing,
            errorMessage = if (noteMissing) stringResource(R.string.error_resolution_note_required) else null,
            singleLine = false,
            minLines = 2,
            enabled = !isResolving,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
