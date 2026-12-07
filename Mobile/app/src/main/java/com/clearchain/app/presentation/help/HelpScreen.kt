package com.clearchain.app.presentation.help

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.clearchain.app.R
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.*
import com.clearchain.app.util.sendEmail

/** A half turn: the chevron of an open question points up. */
private const val OPEN_CHEVRON_ROTATION = 180f

/**
 * Help and FAQ: the reader's role's questions, then "Your account", each folding open in place, and a card that emails
 * support. Opened from Profile and from Pending review.
 */
@Composable
fun HelpScreen(
    onNavigateBack: () -> Unit,
    viewModel: HelpViewModel = hiltViewModel()
) {
    val role by viewModel.role.collectAsState()
    val groups = remember(role) { faqGroupsFor(role) }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Question string ids, so any number can be open and they stay open across rotation.
    var openQuestions by rememberSaveable { mutableStateOf(setOf<Int>()) }

    val supportEmail = stringResource(R.string.support_email)
    val emailSubject = stringResource(R.string.help_email_subject)
    val noEmailApp = stringResource(R.string.error_no_email_app)

    Scaffold(
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = ScreenPadding,
            verticalArrangement = Arrangement.spacedBy(ListGap)
        ) {
            item {
                ScreenTitleRow(
                    title = stringResource(R.string.label_help_faq),
                    onBack = onNavigateBack
                )
            }
            items(groups, key = { it.title }) { group ->
                DashboardSection(title = stringResource(group.title)) {
                    group.items.forEachIndexed { index, item ->
                        if (index > 0) MenuRowDivider()
                        FaqRow(
                            item = item,
                            expanded = item.question in openQuestions,
                            onToggle = {
                                openQuestions = if (item.question in openQuestions) {
                                    openQuestions - item.question
                                } else {
                                    openQuestions + item.question
                                }
                            }
                        )
                    }
                }
            }
            item {
                SupportCard(
                    email = supportEmail,
                    onClick = {
                        if (!sendEmail(context, supportEmail, emailSubject)) {
                            scope.launchSnackbar(snackbarHostState, noEmailApp)
                        }
                    }
                )
            }
        }
    }
}

/**
 * One question: a full-width button that opens its answer in place. It's read as the question with "Collapsed" or
 * "Expanded", and its click label says what a tap does ("Show answer").
 */
@Composable
private fun FaqRow(item: FaqItem, expanded: Boolean, onToggle: () -> Unit) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) OPEN_CHEVRON_ROTATION else 0f,
        label = "chevronRotation"
    )
    val clickLabel = stringResource(if (expanded) R.string.cd_hide_answer else R.string.cd_show_answer)
    val state = stringResource(if (expanded) R.string.state_expanded else R.string.state_collapsed)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable(role = Role.Button, onClickLabel = clickLabel, onClick = onToggle)
            .semantics { stateDescription = state }
            .animateContentSize()
            .padding(vertical = ListGap),
        verticalArrangement = Arrangement.spacedBy(LabelGap)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ListGap)
        ) {
            Text(
                text = stringResource(item.question),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = Alpha.Chevron),
                modifier = Modifier.rotate(chevronRotation)
            )
        }
        if (expanded) {
            Text(
                text = stringResource(item.answer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** "Still need help?": one button that opens an email to [email]. */
@Composable
private fun SupportCard(email: String, onClick: () -> Unit) {
    ClearChainCard(
        onClick = onClick,
        onClickLabel = stringResource(R.string.cd_email_support),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Row(
            modifier = Modifier.padding(CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CardPadding)
        ) {
            Icon(imageVector = Icons.Outlined.MailOutline, contentDescription = null)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.help_still_need),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.help_email_line, email),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = Alpha.Chevron)
            )
        }
    }
}
