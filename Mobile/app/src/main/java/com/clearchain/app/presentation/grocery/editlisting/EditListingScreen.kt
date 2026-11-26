package com.clearchain.app.presentation.grocery.editlisting

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.clearchain.app.R
import com.clearchain.app.presentation.components.*
import com.clearchain.app.presentation.grocery.listingform.FixFieldsLine
import com.clearchain.app.presentation.grocery.listingform.ListingField
import com.clearchain.app.presentation.grocery.listingform.ListingFormErrors
import com.clearchain.app.presentation.grocery.listingform.ListingFormFields
import com.clearchain.app.presentation.grocery.listingform.ListingFormValues
import com.clearchain.app.presentation.grocery.listingform.ListingFormValuesSaver
import com.clearchain.app.presentation.grocery.listingform.listingFormProblems
import com.clearchain.app.presentation.grocery.listingform.rememberListingFormScroll
import com.clearchain.app.presentation.navigation.Screen
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListingThumbnailSize
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.util.UiEvent
import kotlinx.coroutines.launch

/**
 * Edits a posted listing on the shared form, with Save changes kept in a bar at the bottom. Leaving with unsaved
 * changes asks first.
 */
@Composable
fun EditListingScreen(
    listingId: String,
    navController: NavController,
    viewModel: EditListingViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val formScroll = rememberListingFormScroll()
    var loadAsked by rememberSaveable { mutableStateOf(false) }
    var saveTried by rememberSaveable { mutableStateOf(false) }
    var original by rememberSaveable(stateSaver = ListingFormValuesSaver) { mutableStateOf<ListingFormValues?>(null) }
    var confirmingDiscard by rememberSaveable { mutableStateOf(false) }

    // Loads once: coming back from the profile link, or after a rotation, keeps what's being edited.
    LaunchedEffect(listingId) {
        if (state.listingId != listingId) viewModel.loadListing(listingId)
        loadAsked = true
    }

    LaunchedEffect(Unit) {
        // A save closes the screen right after its snackbar, so that message goes to the screen below.
        var lastMessage: String? = null
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> {
                    lastMessage = event.message
                    launchSnackbar(snackbarHostState, event.message)
                }
                is UiEvent.NavigateUp -> {
                    navController.navigateUp()
                    lastMessage?.let { LandingMessages.post(it) }
                }
                else -> Unit
            }
        }
    }

    val values = ListingFormValues(
        title = state.title,
        category = state.category,
        quantity = state.quantity,
        unit = state.unit,
        expiryDate = state.expiryDate,
        description = state.description,
        notes = state.notes
    )
    val problems = listingFormProblems(values)
    val loaded = state.listingId.isNotBlank() && !state.isLoading
    LaunchedEffect(loaded) {
        if (loaded && original == null) original = values
    }
    val hasChanges = original != null && values != original

    val requestBack: () -> Unit = {
        if (hasChanges) {
            confirmingDiscard = true
        } else {
            navController.navigateUp()
        }
    }
    BackHandler(enabled = hasChanges && !state.isSaving) { confirmingDiscard = true }

    if (confirmingDiscard) {
        ConfirmDialog(
            title = stringResource(R.string.dialog_discard_changes_title),
            message = stringResource(R.string.dialog_discard_changes_message, original?.title ?: state.title),
            confirmLabel = stringResource(R.string.action_discard),
            dismissLabel = stringResource(R.string.action_keep_editing),
            isDestructive = true,
            onConfirm = {
                confirmingDiscard = false
                navController.navigateUp()
            },
            onDismiss = { confirmingDiscard = false }
        )
    }

    Scaffold(
        contentWindowInsets = KeyboardOrNavigationBar,
        snackbarHost = { ClearChainSnackbarHost(snackbarHostState) },
        bottomBar = {
            if (loaded) {
                BottomActionBar {
                    FixFieldsLine(
                        count = if (saveTried) problems.size else 0,
                        text = R.plurals.form_fix_fields_save,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ClearChainButton(
                        text = stringResource(R.string.action_save_changes),
                        onClick = {
                            viewModel.onEvent(EditListingEvent.SaveListing)
                            if (problems.isNotEmpty()) {
                                saveTried = true
                                scope.launch { formScroll.showFirst(problems) }
                            }
                        },
                        enabled = !state.isSaving,
                        loading = state.isSaving,
                        icon = Icons.Default.Save
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ScreenTitleRow(
                title = stringResource(R.string.edit_listing),
                backEnabled = !state.isSaving,
                onBack = requestBack,
                modifier = Modifier.padding(horizontal = ScreenHPadding)
            )
            val area = Modifier
                .weight(1f)
                .fillMaxWidth()
            when {
                loaded -> ListingFormFields(
                    values = values,
                    errors = ListingFormErrors(
                        title = state.titleError,
                        quantity = state.quantityError,
                        unit = state.unitError,
                        expiryDate = state.expiryDateError,
                        description = state.descriptionError
                    ),
                    problems = problems,
                    onChange = { field, value -> viewModel.onEvent(editEventFor(field, value)) },
                    enabled = !state.isSaving,
                    groceryHours = state.groceryHours,
                    onOpenProfile = { navController.navigate(Screen.AccountDetail.route) },
                    scroll = formScroll,
                    modifier = area
                        .verticalScroll(rememberScrollState())
                        .padding(ScreenPadding),
                    photoBlock = { EditPhotoBlock(imageUrl = state.imageUrl) }
                )
                loadAsked && !state.isLoading -> Box(area) {
                    EmptyState(
                        icon = Icons.Default.ErrorOutline,
                        title = stringResource(R.string.error_generic),
                        actionLabel = stringResource(R.string.retry),
                        onAction = { viewModel.loadListing(listingId) }
                    )
                }
                else -> LoadingState(area)
            }
        }
    }
}

/** The [EditListingEvent] that changes [field] to [value]. */
private fun editEventFor(field: ListingField, value: String): EditListingEvent = when (field) {
    ListingField.TITLE -> EditListingEvent.TitleChanged(value)
    ListingField.CATEGORY -> EditListingEvent.CategoryChanged(value)
    ListingField.QUANTITY -> EditListingEvent.QuantityChanged(value)
    ListingField.UNIT -> EditListingEvent.UnitChanged(value)
    ListingField.EXPIRY -> EditListingEvent.ExpiryDateChanged(value)
    ListingField.DESCRIPTION -> EditListingEvent.DescriptionChanged(value)
    ListingField.NOTES -> EditListingEvent.NotesChanged(value)
}

/** The posted photo, which this screen can't change. Nothing without a photo. */
@Composable
private fun EditPhotoBlock(imageUrl: String) {
    if (imageUrl.isBlank()) return
    SectionCard(title = "") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CardPadding)
        ) {
            ProductThumbnail(imageUrl = imageUrl, contentDescription = null, size = ListingThumbnailSize)
            Column(verticalArrangement = Arrangement.spacedBy(LabelGap)) {
                Text(
                    text = stringResource(R.string.label_photo),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.label_photo_locked),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
