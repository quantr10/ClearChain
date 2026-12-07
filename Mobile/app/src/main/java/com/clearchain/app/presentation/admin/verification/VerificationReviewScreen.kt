package com.clearchain.app.presentation.admin.verification

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.clearchain.app.R
import com.clearchain.app.domain.model.Organization
import com.clearchain.app.domain.model.VerificationStatus
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.DocumentPreviewHeight
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.ui.theme.ShapeMedium
import com.clearchain.app.ui.theme.StatusColors
import com.clearchain.app.ui.theme.TitleIconSize
import com.clearchain.app.util.UiEvent

/**
 * One organization as the admin reviews it: the organization page with blanks shown as "Not set", its verification
 * document, and for a rejected one the reason it was given. While it's pending, Reject and Approve sit in a bar at
 * the bottom and open their dialogs. A decision closes the screen and lands its message on the queue.
 *
 * It shares [viewModel] with the Verify tab, so it reads the organization from the list the queue loaded.
 */
@Composable
fun VerificationReviewScreen(
    orgId: String,
    viewModel: VerificationQueueViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val org = state.organizations.firstOrNull { it.id == orgId }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            if (event is UiEvent.ShowSnackbar) scope.launchSnackbar(snackbarHostState, event.message)
        }
    }
    LaunchedEffect(Unit) {
        viewModel.decided.collect { message ->
            onNavigateBack()
            LandingMessages.post(message)
        }
    }

    if (org != null && state.showChecklistForId == orgId) {
        ApproveOrganizationDialog(
            orgName = org.name,
            checkedItems = state.checkedItems,
            checklistComplete = state.checklistComplete,
            isSubmitting = state.isProcessing,
            onToggle = { viewModel.onEvent(VerificationQueueEvent.ToggleChecklistItem(it)) },
            onConfirm = { viewModel.onEvent(VerificationQueueEvent.ConfirmApprove) },
            onDismiss = { viewModel.onEvent(VerificationQueueEvent.DismissChecklist) }
        )
    }
    if (org != null && state.showRejectDialogForId == orgId) {
        RejectOrganizationDialog(
            orgName = org.name,
            reason = state.rejectionReason,
            isSubmitting = state.isProcessing,
            onReasonChange = { viewModel.onEvent(VerificationQueueEvent.RejectionReasonChanged(it)) },
            onSelectTemplate = { viewModel.onEvent(VerificationQueueEvent.SelectRejectionTemplate(it)) },
            onConfirm = { viewModel.onEvent(VerificationQueueEvent.ConfirmReject) },
            onDismiss = { viewModel.onEvent(VerificationQueueEvent.DismissRejectDialog) }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = KeyboardOrNavigationBar,
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        bottomBar = {
            if (org?.verificationStatus == VerificationStatus.PENDING) {
                DecisionBar(
                    enabled = !state.isProcessing,
                    onReject = { viewModel.onEvent(VerificationQueueEvent.ShowRejectDialog(orgId)) },
                    onApprove = { viewModel.onEvent(VerificationQueueEvent.ShowChecklist(orgId)) }
                )
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ScreenTitleRow(
                title = org?.let { stringResource(R.string.verify_review_title, it.name) }.orEmpty(),
                onBack = onNavigateBack,
                backEnabled = !state.isProcessing,
                modifier = Modifier.padding(horizontal = ScreenHPadding)
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    org != null -> ReviewContent(
                        org = org,
                        onShowMessage = { scope.launchSnackbar(snackbarHostState, it) }
                    )
                    state.isLoading -> LoadingState(Modifier.fillMaxSize())
                    else -> EmptyState(
                        icon = Icons.Default.Business,
                        title = stringResource(R.string.verify_org_gone),
                        actionLabel = stringResource(R.string.back),
                        onAction = onNavigateBack
                    )
                }
            }
        }
    }
}

// ── Content ──────────────────────────────────────────────────────────────────

/**
 * The organization page in review mode, with the rejection reason (for a rejected organization) and the
 * verification document right under its header.
 */
@Composable
private fun ReviewContent(org: Organization, onShowMessage: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding)
    ) {
        OrganizationProfileSections(
            info = org.toProfileInfo(averageRating = 0.0, reviewCount = 0),
            isOwner = true,
            forReview = true,
            afterHeader = {
                val reason = org.verificationNotes?.takeIf { it.isNotBlank() }
                if (org.verificationStatus == VerificationStatus.REJECTED && reason != null) {
                    RejectionReasonCard(reason)
                }
                VerificationDocumentCard(org, onShowMessage)
            }
        )
    }
}

/** The reason a rejected organization was given, in the Rejected badge's colours. */
@Composable
private fun RejectionReasonCard(reason: String) {
    Surface(
        shape = ShapeMedium,
        color = StatusColors.RejectedBg,
        contentColor = StatusColors.RejectedOnBg,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(CardPadding), verticalArrangement = Arrangement.spacedBy(LabelGap)) {
            Text(
                text = stringResource(R.string.verify_reason_given),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(text = reason, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * The organization's verification document: an image as a preview that opens full screen, a PDF as a row that
 * opens it in another app (or says no app can), or a line saying none was uploaded.
 */
@Composable
private fun VerificationDocumentCard(org: Organization, onShowMessage: (String) -> Unit) {
    val context = LocalContext.current
    val url = org.documentUrl?.takeIf { it.isNotBlank() }
    val isPdf = url != null &&
        (url.endsWith(".pdf", ignoreCase = true) || org.documentMimeType?.contains("pdf", ignoreCase = true) == true)
    val documentName = stringResource(R.string.cd_document_of, org.name)
    val noPdfApp = stringResource(R.string.error_no_pdf_app)
    var showFullPhoto by rememberSaveable { mutableStateOf(false) }

    SectionCard(title = stringResource(R.string.verify_document_title)) {
        when {
            url == null -> Text(
                text = stringResource(R.string.verify_no_document),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            isPdf -> Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ListGap)
            ) {
                Icon(
                    Icons.Default.PictureAsPdf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(TitleIconSize)
                )
                Text(
                    text = stringResource(R.string.verify_document_pdf),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                ClearChainOutlinedButton(
                    text = stringResource(R.string.action_open),
                    contentDescription = stringResource(R.string.cd_open_document_of, org.name),
                    onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
                        } catch (_: ActivityNotFoundException) {
                            onShowMessage(noPdfApp)
                        }
                    }
                )
            }
            else -> AsyncImage(
                model = url,
                contentDescription = documentName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(DocumentPreviewHeight)
                    .clip(ShapeMedium)
                    .clickable(onClickLabel = stringResource(R.string.action_open)) { showFullPhoto = true }
            )
        }
    }

    if (showFullPhoto && url != null) {
        FullPhotoDialog(photoUrl = url, onDismiss = { showFullPhoto = false }, contentDescription = documentName)
    }
}

// ── Decision bar ─────────────────────────────────────────────────────────────

/** Reject and Approve for a pending organization, side by side or stacked when either doesn't fit. */
@Composable
private fun DecisionBar(enabled: Boolean, onReject: () -> Unit, onApprove: () -> Unit) {
    BottomActionBar {
        EqualOrStackedRow(Modifier.fillMaxWidth()) {
            ClearChainOutlinedButton(
                text = stringResource(R.string.reject),
                onClick = onReject,
                enabled = enabled,
                icon = Icons.Default.Close,
                contentColor = MaterialTheme.colorScheme.error,
                fillMaxWidth = true
            )
            ClearChainButton(
                text = stringResource(R.string.verify_approve),
                onClick = onApprove,
                enabled = enabled,
                icon = Icons.Default.Check
            )
        }
    }
}
