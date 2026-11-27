package com.clearchain.app.presentation.shared.requestdetail

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.clearchain.app.R
import com.clearchain.app.presentation.components.BottomActionBar
import com.clearchain.app.presentation.components.ClearChainButton
import com.clearchain.app.presentation.components.ClearChainOutlinedButton
import com.clearchain.app.presentation.components.ClearChainSnackbarHost
import com.clearchain.app.presentation.components.ClearChainTextField
import com.clearchain.app.presentation.components.ConfirmDialog
import com.clearchain.app.presentation.components.FieldCard
import com.clearchain.app.presentation.components.FixFieldsLine
import com.clearchain.app.presentation.components.KeyboardOrNavigationBar
import com.clearchain.app.presentation.components.RadioOptionRow
import com.clearchain.app.presentation.components.ScreenTitleRow
import com.clearchain.app.presentation.dispute.NgoDisputeReason
import com.clearchain.app.ui.theme.EvidenceThumbnailSize
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.ui.theme.ThumbnailShape
import kotlinx.coroutines.launch

/**
 * The NGO's report on a completed pickup, shown in place of request details: what went wrong, a description, and an
 * optional photo, with Send report in a bar that rides above the keyboard. Send stays enabled; a press with something
 * missing marks it, says how many fields to fix and scrolls to the first. Back with anything filled in asks first,
 * and waits while the report is sending. Everything typed survives a rotation and a failed send.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReportIssueScreen(
    groceryName: String,
    isSubmitting: Boolean,
    snackbarHostState: SnackbarHostState,
    onSubmit: (reason: NgoDisputeReason, statement: String, photo: Uri?) -> Unit,
    onClose: () -> Unit
) {
    var reason by rememberSaveable { mutableStateOf<NgoDisputeReason?>(null) }
    var statement by rememberSaveable { mutableStateOf("") }
    var photo by rememberSaveable { mutableStateOf<Uri?>(null) }
    var showProblems by rememberSaveable { mutableStateOf(false) }
    var confirmingDiscard by rememberSaveable { mutableStateOf(false) }

    val reasonMissing = reason == null
    val statementMissing = statement.isBlank()
    val problemCount = listOf(reasonMissing, statementMissing).count { it }
    val hasInput = reason != null || statement.isNotBlank() || photo != null

    val reasonInView = remember { BringIntoViewRequester() }
    val statementInView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photo = uri
    }
    val pickPhoto = {
        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    val back: () -> Unit = {
        when {
            isSubmitting -> {}
            hasInput -> confirmingDiscard = true
            else -> onClose()
        }
    }
    BackHandler(onBack = back)

    if (confirmingDiscard) {
        ConfirmDialog(
            onDismiss = { confirmingDiscard = false },
            onConfirm = {
                confirmingDiscard = false
                onClose()
            },
            title = stringResource(R.string.report_discard_title),
            message = stringResource(R.string.dialog_discard_listing_message),
            confirmLabel = stringResource(R.string.action_discard),
            dismissLabel = stringResource(R.string.action_keep_editing),
            isDestructive = true
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = KeyboardOrNavigationBar,
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        bottomBar = {
            BottomActionBar {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ListGap)) {
                    if (showProblems) FixFieldsLine(problemCount, R.plurals.form_fix_fields_report)
                    ClearChainButton(
                        text = stringResource(R.string.report_send),
                        onClick = {
                            val picked = reason
                            if (picked == null || statementMissing) {
                                showProblems = true
                                scope.launch {
                                    if (reasonMissing) reasonInView.bringIntoView() else statementInView.bringIntoView()
                                }
                            } else {
                                onSubmit(picked, statement.trim(), photo)
                            }
                        },
                        loading = isSubmitting,
                        icon = Icons.AutoMirrored.Filled.Send
                    )
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ScreenTitleRow(
                title = stringResource(R.string.open_dispute),
                onBack = back,
                backEnabled = !isSubmitting,
                modifier = Modifier.padding(horizontal = ScreenHPadding)
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(ListGap)
            ) {
                Text(
                    text = stringResource(R.string.report_intro, groceryName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FieldCard(
                    label = stringResource(R.string.dispute_reason),
                    modifier = Modifier.bringIntoViewRequester(reasonInView)
                ) {
                    Column(modifier = Modifier.selectableGroup()) {
                        NgoDisputeReason.entries.forEach { option ->
                            RadioOptionRow(
                                label = stringResource(option.labelRes),
                                selected = reason == option,
                                onClick = { reason = option },
                                enabled = !isSubmitting
                            )
                        }
                    }
                    if (showProblems && reasonMissing) {
                        Text(
                            text = stringResource(R.string.report_error_reason),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                FieldCard(
                    label = stringResource(R.string.dispute_statement_label),
                    modifier = Modifier.bringIntoViewRequester(statementInView)
                ) {
                    ClearChainTextField(
                        value = statement,
                        onValueChange = { statement = it },
                        placeholder = stringResource(R.string.dispute_statement_hint),
                        isError = showProblems && statementMissing,
                        errorMessage = if (showProblems && statementMissing) {
                            stringResource(R.string.report_error_description)
                        } else {
                            null
                        },
                        singleLine = false,
                        minLines = 3,
                        maxLines = 6,
                        enabled = !isSubmitting,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                FieldCard(label = stringResource(R.string.dispute_photo_evidence), isOptional = true) {
                    val picked = photo
                    if (picked == null) {
                        ClearChainOutlinedButton(
                            text = stringResource(R.string.label_add_photo),
                            onClick = pickPhoto,
                            enabled = !isSubmitting,
                            icon = Icons.Default.AddPhotoAlternate,
                            fillMaxWidth = true
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ListGap)
                        ) {
                            AsyncImage(
                                model = picked,
                                contentDescription = stringResource(R.string.dispute_photo_evidence),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(EvidenceThumbnailSize).clip(ThumbnailShape)
                            )
                            IconButton(onClick = { photo = null }, enabled = !isSubmitting) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_remove_photo))
                            }
                            TextButton(onClick = pickPhoto, enabled = !isSubmitting) {
                                Text(stringResource(R.string.action_change_photo))
                            }
                        }
                    }
                }
            }
        }
    }
}
