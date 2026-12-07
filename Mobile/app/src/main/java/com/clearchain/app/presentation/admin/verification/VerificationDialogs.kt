package com.clearchain.app.presentation.admin.verification

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.clearchain.app.R
import com.clearchain.app.presentation.components.ClearChainTextField
import com.clearchain.app.presentation.components.ConfirmDialog
import com.clearchain.app.presentation.components.RadioOptionRow
import com.clearchain.app.presentation.components.disabledIf
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.MinTouchTarget

/** The six things an admin confirms before approving an organization, in order. */
private val ChecklistItems = listOf(
    R.string.verify_check_1,
    R.string.verify_check_2,
    R.string.verify_check_3,
    R.string.verify_check_4,
    R.string.verify_check_5,
    R.string.verify_check_6
)

/** The reasons an admin can pick when rejecting an organization; "Another reason" follows them. */
private val RejectionTemplates = listOf(
    R.string.reject_template_1,
    R.string.reject_template_2,
    R.string.reject_template_3,
    R.string.reject_template_4,
    R.string.reject_template_5,
    R.string.reject_template_6
)

/**
 * "Approve Kroger?": the six checklist items, each a full-width row that is one checkbox. Approve stays off until
 * every item is ticked ([checklistComplete]), and spins while the call runs ([isSubmitting]).
 */
@Composable
fun ApproveOrganizationDialog(
    orgName: String,
    checkedItems: Set<Int>,
    checklistComplete: Boolean,
    isSubmitting: Boolean,
    onToggle: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    ConfirmDialog(
        onDismiss = onDismiss,
        onConfirm = onConfirm,
        icon = Icons.Default.Checklist,
        title = stringResource(R.string.verify_approve_title, orgName),
        message = stringResource(R.string.verification_confirm_items),
        confirmLabel = stringResource(R.string.verify_approve),
        dismissLabel = stringResource(R.string.cancel),
        confirmEnabled = checklistComplete,
        confirmLoading = isSubmitting
    ) {
        // ConfirmDialog's body doesn't scroll; at large text the six rows need to.
        Column(Modifier.verticalScroll(rememberScrollState())) {
            ChecklistItems.forEachIndexed { index, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = MinTouchTarget)
                        .toggleable(
                            value = index in checkedItems,
                            enabled = !isSubmitting,
                            role = Role.Checkbox,
                            onValueChange = { onToggle(index) }
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ListGap)
                ) {
                    Checkbox(checked = index in checkedItems, onCheckedChange = null, enabled = !isSubmitting)
                    Text(
                        text = stringResource(item),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f).disabledIf(isSubmitting)
                    )
                }
            }
        }
    }
}

/**
 * "Reject Kroger?": the template reasons and "Another reason" as radio rows. Another reason opens a text field for
 * the admin's own words. Reject stays off until there's a reason, and spins while the call runs ([isSubmitting]).
 */
@Composable
fun RejectOrganizationDialog(
    orgName: String,
    reason: String,
    isSubmitting: Boolean,
    onReasonChange: (String) -> Unit,
    onSelectTemplate: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    // Whether "Another reason" is chosen is the dialog's own: typed text may match a template, or be empty.
    var otherChosen by rememberSaveable { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val templates = RejectionTemplates.map { stringResource(it) }

    ConfirmDialog(
        onDismiss = onDismiss,
        onConfirm = onConfirm,
        icon = Icons.Default.Cancel,
        title = stringResource(R.string.verify_reject_title, orgName),
        message = stringResource(R.string.verify_reject_message, orgName),
        confirmLabel = stringResource(R.string.reject),
        dismissLabel = stringResource(R.string.cancel),
        isDestructive = true,
        confirmEnabled = reason.isNotBlank(),
        confirmLoading = isSubmitting
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(ListGap)
        ) {
            Column(Modifier.selectableGroup()) {
                templates.forEach { template ->
                    RadioOptionRow(
                        label = template,
                        selected = !otherChosen && reason == template,
                        enabled = !isSubmitting,
                        onClick = {
                            otherChosen = false
                            onSelectTemplate(template)
                        }
                    )
                }
                RadioOptionRow(
                    label = stringResource(R.string.verify_reject_other),
                    selected = otherChosen,
                    enabled = !isSubmitting,
                    onClick = {
                        if (!otherChosen) {
                            otherChosen = true
                            onReasonChange("")
                        }
                    }
                )
            }

            if (otherChosen) {
                // Focusing the field also scrolls it into view above the keyboard.
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
                ClearChainTextField(
                    value = reason,
                    onValueChange = onReasonChange,
                    label = stringResource(R.string.label_rejection_reason),
                    placeholder = stringResource(R.string.hint_rejection_reason),
                    enabled = !isSubmitting,
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                )
            }
        }
    }
}
