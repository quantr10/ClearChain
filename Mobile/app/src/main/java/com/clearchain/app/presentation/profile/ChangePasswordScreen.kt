package com.clearchain.app.presentation.profile

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.clearchain.app.R
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.util.UiEvent
import kotlinx.coroutines.launch

/** The shortest new password the server takes (`ChangePasswordRequest`). */
private const val MIN_PASSWORD_LENGTH = 8

/** The server's rules for a new password, each with the line that names it under the field. */
private enum class PasswordRule(@StringRes val label: Int, val isMetBy: (String) -> Boolean) {
    LENGTH(R.string.password_rule_length, { it.length >= MIN_PASSWORD_LENGTH }),
    CASES(
        R.string.password_rule_case,
        { password -> password.any { it.isUpperCase() } && password.any { it.isLowerCase() } }
    ),
    NUMBER(R.string.password_rule_number, { password -> password.any { it.isDigit() } })
}

/**
 * Changes the signed-in organization's password: the current one, a new one whose rules tick as it's typed, and the
 * new one again, with Change password in a bar that rides above the keyboard. The button stays enabled; a press with
 * problems marks them, says how many fields to fix and brings the first into view. A wrong current password stays in
 * the form, under its field. Back with anything typed asks first, and waits while the change is sent. On success the
 * screen returns to Profile, which says so. What's typed survives a rotation.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChangePasswordScreen(
    onNavigateBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var current by rememberSaveable { mutableStateOf("") }
    var newPassword by rememberSaveable { mutableStateOf("") }
    var confirmation by rememberSaveable { mutableStateOf("") }
    var showProblems by rememberSaveable { mutableStateOf(false) }
    var confirmingDiscard by rememberSaveable { mutableStateOf(false) }
    val busy = state.isChangingPassword

    val currentMissing = current.isEmpty()
    val breaksRules = PasswordRule.entries.any { !it.isMetBy(newPassword) }
    val mismatch = confirmation != newPassword
    val currentError = state.changePasswordError
        ?: stringResource(R.string.error_current_password_required).takeIf { showProblems && currentMissing }
    val newMarked = showProblems && breaksRules
    val confirmMarked = showProblems && mismatch
    val markedCount = listOf(currentError != null, newMarked, confirmMarked).count { it }
    val hasInput = current.isNotEmpty() || newPassword.isNotEmpty() || confirmation.isNotEmpty()

    val currentInView = remember { BringIntoViewRequester() }
    val newInView = remember { BringIntoViewRequester() }
    val confirmationInView = remember { BringIntoViewRequester() }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> launchSnackbar(snackbarHostState, event.message)
                UiEvent.NavigateUp -> {
                    onNavigateBack()
                    LandingMessages.post(context.getString(R.string.snack_password_changed))
                }
                else -> Unit
            }
        }
    }

    // The server refused the current password: show it where the error is.
    LaunchedEffect(state.changePasswordError) {
        if (state.changePasswordError != null) currentInView.bringIntoView()
    }

    val submit: () -> Unit = {
        if (!busy) {
            showProblems = true
            when {
                currentMissing -> scope.launch { currentInView.bringIntoView() }
                breaksRules -> scope.launch { newInView.bringIntoView() }
                mismatch -> scope.launch { confirmationInView.bringIntoView() }
                else -> viewModel.onEvent(ProfileEvent.ChangePassword(current, newPassword))
            }
        }
    }
    val back: () -> Unit = {
        when {
            busy -> Unit
            hasInput -> confirmingDiscard = true
            else -> onNavigateBack()
        }
    }
    BackHandler(onBack = back)

    if (confirmingDiscard) {
        ConfirmDialog(
            onDismiss = { confirmingDiscard = false },
            onConfirm = {
                confirmingDiscard = false
                onNavigateBack()
            },
            title = stringResource(R.string.dialog_discard_changes_title),
            message = stringResource(R.string.dialog_discard_password_message),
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
                    FixFieldsLine(markedCount, R.plurals.form_fix_fields_change_password)
                    ClearChainButton(
                        text = stringResource(R.string.label_change_password),
                        onClick = submit,
                        loading = busy,
                        icon = Icons.Default.Lock
                    )
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ScreenTitleRow(
                title = stringResource(R.string.label_change_password),
                onBack = back,
                backEnabled = !busy,
                modifier = Modifier.padding(horizontal = ScreenHPadding)
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(ListGap)
            ) {
                FieldCard(
                    label = stringResource(R.string.label_current_password),
                    modifier = Modifier.bringIntoViewRequester(currentInView)
                ) {
                    ClearChainTextField(
                        value = current,
                        onValueChange = {
                            current = it
                            if (state.changePasswordError != null) {
                                viewModel.onEvent(ProfileEvent.ClearChangePasswordError)
                            }
                        },
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next,
                        isPassword = true,
                        isError = currentError != null,
                        errorMessage = currentError,
                        enabled = !busy
                    )
                }

                FieldCard(
                    label = stringResource(R.string.label_change_password_new),
                    modifier = Modifier.bringIntoViewRequester(newInView)
                ) {
                    ClearChainTextField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next,
                        isPassword = true,
                        isError = newMarked,
                        errorMessage = stringResource(R.string.error_password_rules).takeIf { newMarked },
                        enabled = !busy
                    )
                    PasswordRules(newPassword)
                }

                FieldCard(
                    label = stringResource(R.string.label_confirm_new_password),
                    modifier = Modifier.bringIntoViewRequester(confirmationInView)
                ) {
                    ClearChainTextField(
                        value = confirmation,
                        onValueChange = { confirmation = it },
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                        onImeAction = submit,
                        isPassword = true,
                        isError = confirmMarked,
                        errorMessage = stringResource(R.string.error_passwords_dont_match).takeIf { confirmMarked },
                        enabled = !busy
                    )
                }
            }
        }
    }
}

/** The new password's rules, each ticked once it's met. */
@Composable
private fun PasswordRules(password: String) {
    Column(verticalArrangement = Arrangement.spacedBy(LabelGap)) {
        PasswordRule.entries.forEach { rule ->
            PasswordRuleLine(text = stringResource(rule.label), met = rule.isMetBy(password))
        }
    }
}

/** One rule: a tick in primary once met, an empty circle before, read with its state ("met", "not met"). */
@Composable
private fun PasswordRuleLine(text: String, met: Boolean) {
    val stateText = stringResource(if (met) R.string.password_rule_met else R.string.password_rule_not_met)
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) { stateDescription = stateText },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LabelGap)
    ) {
        Icon(
            imageVector = if (met) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            modifier = Modifier.size(DetailIconSize),
            tint = if (met) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        // Text stays in the neutral colours: primary text at this size falls short of contrast in light.
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (met) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
