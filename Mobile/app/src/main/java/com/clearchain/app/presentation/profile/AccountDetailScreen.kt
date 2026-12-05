package com.clearchain.app.presentation.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.clearchain.app.R
import com.clearchain.app.domain.model.Organization
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.util.UiEvent
import kotlinx.coroutines.launch

/** The form's fields that can be marked, in the order they appear. */
private enum class EditField { NAME, ADDRESS, CITY, STATE_ZIP, HOURS, CONTACT_PERSON, EMAIL, PHONE }

/**
 * The signed-in organization's details, as other organizations see them, with a pencil that turns the page into
 * the form on this screen. The form keeps Save changes in a bar that rides above the keyboard: a press with problems
 * marks them, says how many fields to fix and brings the first into view. Back with unsaved edits asks first.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AccountDetailScreen(
    onNavigateBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val user = state.user
    var confirmingDiscard by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val fieldsInView = remember { EditField.entries.associateWith { BringIntoViewRequester() } }
    SnackbarMessageEffect(snackbarHostState, state.error)

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            if (event is UiEvent.ShowSnackbar) launchSnackbar(snackbarHostState, event.message)
        }
    }

    val back: () -> Unit = {
        when {
            state.isSavingProfile -> Unit
            state.isEditing && state.hasUnsavedEdits() -> confirmingDiscard = true
            state.isEditing -> viewModel.onEvent(ProfileEvent.CancelEdit)
            else -> onNavigateBack()
        }
    }
    BackHandler(state.isEditing, onBack = back)

    val save: () -> Unit = {
        viewModel.onEvent(ProfileEvent.SaveProfile)
        // Validation runs synchronously, so the marks are already in the state.
        viewModel.state.value.firstMarkedField()?.let { field ->
            scope.launch { fieldsInView.getValue(field).bringIntoView() }
        }
    }

    if (confirmingDiscard) {
        ConfirmDialog(
            onDismiss = { confirmingDiscard = false },
            onConfirm = {
                confirmingDiscard = false
                viewModel.onEvent(ProfileEvent.CancelEdit)
            },
            title = stringResource(R.string.dialog_discard_changes_title),
            message = stringResource(R.string.dialog_discard_account_message),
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
            if (state.isEditing && user != null) {
                BottomActionBar {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ListGap)) {
                        FixFieldsLine(state.markedFieldCount(), R.plurals.form_fix_fields_save)
                        ClearChainButton(
                            text = stringResource(R.string.action_save_changes),
                            onClick = save,
                            loading = state.isSavingProfile,
                            icon = Icons.Default.Save
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val editLabel = stringResource(R.string.title_edit_account_details)
            ScreenTitleRow(
                title = if (state.isEditing) editLabel else stringResource(R.string.title_account_details),
                backEnabled = !state.isSavingProfile,
                onBack = back,
                modifier = Modifier.padding(horizontal = ScreenHPadding),
                actions = {
                    if (user != null && !state.isEditing) {
                        ClearChainActionIconButton(
                            icon = Icons.Default.Edit,
                            contentDescription = editLabel,
                            onClick = { viewModel.onEvent(ProfileEvent.StartEdit) }
                        )
                    }
                }
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.isLoading && user == null -> LoadingState(Modifier.fillMaxSize())

                    user == null -> EmptyState(
                        icon = Icons.Default.ErrorOutline,
                        title = stringResource(R.string.error_generic),
                        subtitle = state.error,
                        actionLabel = stringResource(R.string.retry),
                        onAction = { viewModel.onEvent(ProfileEvent.Refresh) }
                    )

                    state.isEditing -> AccountDetailEditContent(
                        user = user,
                        state = state,
                        fieldsInView = fieldsInView,
                        onEvent = viewModel::onEvent
                    )

                    else -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(ScreenPadding)
                    ) {
                        OrganizationProfileSections(
                            info = user.toProfileInfo(state.averageRating, state.reviewCount),
                            isOwner = true
                        )
                    }
                }
            }
        }
    }
}

/** The form, in the page's order: about the organization, where and when, then who to contact. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountDetailEditContent(
    user: Organization,
    state: ProfileState,
    fieldsInView: Map<EditField, BringIntoViewRequester>,
    onEvent: (ProfileEvent) -> Unit
) {
    val busy = state.isSavingProfile
    val hasContactPerson = user.type == OrganizationType.NGO || user.type == OrganizationType.GROCERY
    fun inView(field: EditField) = Modifier.bringIntoViewRequester(fieldsInView.getValue(field))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(ListGap)
    ) {
        // ── About ────────────────────────────────────────────────────────────
        FieldCard(label = stringResource(R.string.org_name_label), modifier = inView(EditField.NAME)) {
            ClearChainTextField(
                value = state.editName,
                onValueChange = { onEvent(ProfileEvent.EditNameChanged(it)) },
                placeholder = stringResource(R.string.org_name_placeholder),
                leadingIcon = Icons.Default.Business,
                imeAction = ImeAction.Next,
                isError = state.editNameError != null,
                errorMessage = state.editNameError,
                enabled = !busy
            )
        }

        FieldCard(label = stringResource(R.string.label_description), isOptional = true) {
            ClearChainTextField(
                value = state.editDescription,
                onValueChange = { onEvent(ProfileEvent.EditDescriptionChanged(it)) },
                placeholder = stringResource(R.string.hint_org_description),
                leadingIcon = Icons.Default.Description,
                imeAction = ImeAction.Next,
                enabled = !busy,
                singleLine = false,
                minLines = 2,
                maxLines = 4
            )
        }

        // ── Location and hours ───────────────────────────────────────────────
        FieldCard(label = stringResource(R.string.onboarding_address_label), modifier = inView(EditField.ADDRESS)) {
            AddressSuggestionField(
                value = state.editAddress,
                onValueChange = { onEvent(ProfileEvent.EditAddressChanged(it)) },
                onAddressSelected = { suggestion ->
                    onEvent(ProfileEvent.EditAddressChanged(suggestion.streetAddress))
                    onEvent(ProfileEvent.EditLocationChanged(suggestion.city))
                    onEvent(ProfileEvent.EditStateChanged(suggestion.state))
                    onEvent(ProfileEvent.EditZipCodeChanged(suggestion.zipCode))
                    onEvent(ProfileEvent.EditLocationCoordsChanged(suggestion.latitude, suggestion.longitude))
                },
                showLabel = false,
                placeholder = stringResource(R.string.onboarding_address_placeholder),
                enabled = !busy,
                isError = state.editAddressError != null,
                errorMessage = state.editAddressError
            )
        }

        FieldCard(label = stringResource(R.string.onboarding_city_label), modifier = inView(EditField.CITY)) {
            ClearChainTextField(
                value = state.editLocation,
                onValueChange = { onEvent(ProfileEvent.EditLocationChanged(it)) },
                placeholder = stringResource(R.string.onboarding_city_placeholder),
                leadingIcon = Icons.Default.Place,
                imeAction = ImeAction.Next,
                isError = state.editLocationError != null,
                errorMessage = state.editLocationError,
                enabled = !busy
            )
        }

        FieldCard(label = stringResource(R.string.onboarding_state_label), modifier = inView(EditField.STATE_ZIP)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CardPadding)
            ) {
                ClearChainTextField(
                    value = state.editState,
                    onValueChange = { onEvent(ProfileEvent.EditStateChanged(it)) },
                    placeholder = stringResource(R.string.onboarding_state_placeholder),
                    leadingIcon = Icons.Default.Map,
                    imeAction = ImeAction.Next,
                    isError = state.editStateError != null,
                    errorMessage = state.editStateError,
                    enabled = !busy,
                    modifier = Modifier.weight(1f)
                )
                ClearChainTextField(
                    value = state.editZipCode,
                    onValueChange = { onEvent(ProfileEvent.EditZipCodeChanged(it)) },
                    placeholder = stringResource(R.string.onboarding_zip_placeholder),
                    leadingIcon = Icons.Default.LocalPostOffice,
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                    isError = state.editZipCodeError != null,
                    errorMessage = state.editZipCodeError,
                    enabled = !busy,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        FieldCard(label = stringResource(R.string.onboarding_hours_label), modifier = inView(EditField.HOURS)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CardPadding)
            ) {
                Box(Modifier.weight(1f)) {
                    TimePickerField(
                        value = state.editOpenTime,
                        onTimeSelected = { onEvent(ProfileEvent.EditOpenTimeChanged(it)) },
                        label = "",
                        isError = state.editOpenTimeError != null,
                        errorMessage = state.editOpenTimeError,
                        enabled = !busy,
                        clearLabel = stringResource(R.string.cd_clear_opening_time)
                    )
                }
                Box(Modifier.weight(1f)) {
                    TimePickerField(
                        value = state.editCloseTime,
                        onTimeSelected = { onEvent(ProfileEvent.EditCloseTimeChanged(it)) },
                        label = "",
                        isError = state.editCloseTimeError != null,
                        errorMessage = state.editCloseTimeError,
                        enabled = !busy,
                        clearLabel = stringResource(R.string.cd_clear_closing_time)
                    )
                }
            }
        }

        if (user.type == OrganizationType.GROCERY) {
            FieldCard(
                label = stringResource(R.string.onboarding_pickup_instructions_label),
                isOptional = true
            ) {
                ClearChainTextField(
                    value = state.editPickupInstructions,
                    onValueChange = { onEvent(ProfileEvent.EditPickupInstructionsChanged(it)) },
                    placeholder = stringResource(R.string.hint_pickup_instructions_long),
                    leadingIcon = Icons.AutoMirrored.Filled.DirectionsWalk,
                    imeAction = ImeAction.Next,
                    enabled = !busy,
                    singleLine = false,
                    minLines = 2,
                    maxLines = 3
                )
            }
        }

        // ── Contact ──────────────────────────────────────────────────────────
        if (hasContactPerson) {
            FieldCard(
                label = stringResource(R.string.label_contact_person),
                modifier = inView(EditField.CONTACT_PERSON)
            ) {
                ClearChainTextField(
                    value = state.editContactPerson,
                    onValueChange = { onEvent(ProfileEvent.EditContactPersonChanged(it)) },
                    placeholder = stringResource(R.string.hint_contact_person),
                    leadingIcon = Icons.Default.Person,
                    imeAction = ImeAction.Next,
                    isError = state.editContactPersonError != null,
                    errorMessage = state.editContactPersonError,
                    enabled = !busy
                )
            }
        }

        FieldCard(label = stringResource(R.string.label_email), modifier = inView(EditField.EMAIL)) {
            ClearChainTextField(
                value = state.editEmail,
                onValueChange = { onEvent(ProfileEvent.EditEmailChanged(it)) },
                placeholder = stringResource(R.string.hint_email_org),
                leadingIcon = Icons.Default.Email,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
                isError = state.editEmailError != null,
                errorMessage = state.editEmailError,
                enabled = !busy
            )
            // The same test the ViewModel uses to word its snackbar after saving.
            if (!state.editEmail.equals(user.email, ignoreCase = true)) EmailChangeNote()
        }

        FieldCard(label = stringResource(R.string.onboarding_phone_label), modifier = inView(EditField.PHONE)) {
            ClearChainTextField(
                value = state.editPhone,
                onValueChange = { onEvent(ProfileEvent.EditPhoneChanged(it)) },
                placeholder = stringResource(R.string.hint_phone_profile),
                leadingIcon = Icons.Default.Phone,
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done,
                isError = state.editPhoneError != null,
                errorMessage = state.editPhoneError,
                enabled = !busy
            )
        }
    }
}

/** Says, before saving, that a new email has to be confirmed before it can be used to sign in. */
@Composable
private fun EmailChangeNote() {
    Row(horizontalArrangement = Arrangement.spacedBy(LabelGap)) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            modifier = Modifier.size(DetailIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.msg_email_change_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The first marked field in the form's order, to bring into view after a press of Save. */
private fun ProfileState.firstMarkedField(): EditField? = when {
    editNameError != null -> EditField.NAME
    editAddressError != null -> EditField.ADDRESS
    editLocationError != null -> EditField.CITY
    editStateError != null || editZipCodeError != null -> EditField.STATE_ZIP
    editOpenTimeError != null || editCloseTimeError != null -> EditField.HOURS
    editContactPersonError != null -> EditField.CONTACT_PERSON
    editEmailError != null -> EditField.EMAIL
    editPhoneError != null -> EditField.PHONE
    else -> null
}

/** How many fields the ViewModel has marked, for "Fix 2 fields to save". */
private fun ProfileState.markedFieldCount(): Int = listOf(
    editNameError,
    editAddressError,
    editLocationError,
    editStateError,
    editZipCodeError,
    editOpenTimeError,
    editCloseTimeError,
    editContactPersonError,
    editEmailError,
    editPhoneError
).count { it != null }

/** Whether any field differs from what `startEdit` filled it with from the saved organization. */
private fun ProfileState.hasUnsavedEdits(): Boolean {
    val saved = user ?: return false
    return editName != saved.name ||
        editDescription != (saved.description ?: "") ||
        editAddress != saved.address ||
        editLocation != saved.location ||
        editState != (saved.state ?: "") ||
        editZipCode != (saved.zipCode ?: "") ||
        editOpenTime != (saved.hours?.substringBefore(" - ", "") ?: "") ||
        editCloseTime != (saved.hours?.substringAfter(" - ", "") ?: "") ||
        editPickupInstructions != (saved.pickupInstructions ?: "") ||
        editContactPerson != (saved.contactPerson ?: "") ||
        editEmail != saved.email ||
        editPhone != saved.phone
}
