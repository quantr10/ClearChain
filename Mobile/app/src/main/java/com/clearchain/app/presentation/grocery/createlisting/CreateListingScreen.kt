package com.clearchain.app.presentation.grocery.createlisting

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import com.clearchain.app.R
import com.clearchain.app.domain.model.FoodCategory
import com.clearchain.app.domain.model.Listing
import com.clearchain.app.domain.model.ListingStatus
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
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.util.UiEvent

/**
 * Posts a new listing: the shared form, with Create listing always in a bar at the bottom and Preview in the title
 * row. Create says what's missing instead of greying out; once the post succeeds, My listings opens.
 */
@Composable
fun CreateListingScreen(
    navController: NavController,
    onPosted: () -> Unit,
    viewModel: CreateListingViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val formScroll = rememberListingFormScroll()
    val formScrollState = rememberScrollState()
    var createTried by rememberSaveable { mutableStateOf(false) }
    var scrollToProblem by rememberSaveable { mutableStateOf(false) }
    var confirmingDiscard by rememberSaveable { mutableStateOf(false) }

    // AI: the suggestion last applied, what the fields held before it, an open "replace yours?", and the last result
    // reacted to, so a result is handled once and not again after recreation.
    var suggestion by rememberSaveable(stateSaver = AiSuggestionSaver) { mutableStateOf<AiSuggestion?>(null) }
    var undoValues by rememberSaveable(stateSaver = ListingFormValuesSaver) { mutableStateOf<ListingFormValues?>(null) }
    var asking by rememberSaveable { mutableStateOf(false) }
    var handled by rememberSaveable(stateSaver = AiSuggestionSaver) { mutableStateOf<AiSuggestion?>(null) }

    LaunchedEffect(Unit) {
        // A post closes the screen right after its snackbar, so that message goes to My listings.
        var lastMessage: String? = null
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> {
                    lastMessage = event.message
                    launchSnackbar(snackbarHostState, event.message)
                }
                is UiEvent.NavigateUp -> {
                    onPosted()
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
    val hasInput = listOf(state.title, state.description, state.notes, state.quantity, state.expiryDate, state.category)
        .any { it.isNotBlank() } || state.selectedImageUri != null

    val applyAi: (AiSuggestion) -> Unit = { result ->
        undoValues = values
        viewModel.onEvent(CreateListingEvent.ApplyAISuggestions)
        suggestion = result
        asking = false
    }
    LaunchedEffect(state.analysisResult) {
        val result = state.analysisResult?.toSuggestion()
        if (result == null) {
            // A new photo, Keep mine or Remove: the next result is new, even if it reads the same.
            handled = null
            return@LaunchedEffect
        }
        if (result == handled) return@LaunchedEffect
        handled = result
        if (values.isUntouched(suggestion)) applyAi(result) else asking = true
    }
    val aiFilled = suggestion?.filledFields(values).orEmpty()
    val photoState = when {
        state.selectedImageUri == null -> PhotoAiState.Empty
        state.isAnalyzing -> PhotoAiState.Analyzing
        state.analysisError != null -> PhotoAiState.Failed
        asking && state.analysisResult != null -> PhotoAiState.Asking(state.analysisResult!!.title)
        aiFilled.isNotEmpty() -> PhotoAiState.Filled(aiFilled.size, state.analysisResult)
        else -> PhotoAiState.PhotoOnly
    }

    // Scrolls once the form is on screen: right away, or after leaving the preview.
    LaunchedEffect(scrollToProblem, state.isPreviewMode) {
        if (scrollToProblem && !state.isPreviewMode) {
            formScroll.showFirst(problems)
            scrollToProblem = false
        }
    }

    val submit: () -> Unit = {
        viewModel.onEvent(CreateListingEvent.CreateListing)
        if (problems.isNotEmpty()) {
            createTried = true
            if (state.isPreviewMode) viewModel.onEvent(CreateListingEvent.TogglePreview)
            scrollToProblem = true
        }
    }

    BackHandler(state.isPreviewMode) { viewModel.onEvent(CreateListingEvent.TogglePreview) }
    BackHandler(!state.isPreviewMode && !state.isLoading && hasInput) { confirmingDiscard = true }
    BlockBackWhile(state.isLoading)

    if (confirmingDiscard) {
        ConfirmDialog(
            title = stringResource(R.string.dialog_discard_listing_title),
            message = stringResource(R.string.dialog_discard_listing_message),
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
            BottomActionBar {
                FixFieldsLine(
                    count = if (createTried) problems.size else 0,
                    text = R.plurals.form_fix_fields_create,
                    modifier = Modifier.fillMaxWidth()
                )
                ClearChainButton(
                    text = stringResource(R.string.btn_create_listing),
                    onClick = submit,
                    enabled = !state.isLoading,
                    loading = state.isLoading
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (state.isPreviewMode) {
                CreateListingPreview(state = state, onBack = { viewModel.onEvent(CreateListingEvent.TogglePreview) })
            } else {
                ScreenTitleRow(
                    title = stringResource(R.string.title_create_listing),
                    onBack = null,
                    modifier = Modifier.padding(horizontal = ScreenHPadding)
                ) {
                    ClearChainActionIconButton(
                        icon = Icons.Default.Visibility,
                        contentDescription = stringResource(R.string.cd_preview),
                        onClick = { viewModel.onEvent(CreateListingEvent.TogglePreview) },
                        enabled = !state.isLoading
                    )
                }
                ListingFormFields(
                    values = values,
                    errors = ListingFormErrors(
                        title = state.titleError,
                        category = state.categoryError,
                        quantity = state.quantityError,
                        unit = state.unitError,
                        expiryDate = state.expiryDateError,
                        description = state.descriptionError
                    ),
                    problems = problems,
                    onChange = { field, value -> viewModel.onEvent(createEventFor(field, value)) },
                    enabled = !state.isLoading,
                    groceryHours = state.grocery?.hours,
                    onOpenProfile = { navController.navigate(Screen.AccountDetail.route) },
                    scroll = formScroll,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(formScrollState)
                        .padding(ScreenPadding),
                    aiFilled = aiFilled,
                    photoBlock = {
                        PhotoAiBlock(
                            photo = state.selectedImageUri,
                            block = photoState,
                            onAddPhoto = { viewModel.onEvent(CreateListingEvent.ToggleImagePicker) },
                            onChangePhoto = { viewModel.onEvent(CreateListingEvent.ToggleImagePicker) },
                            onRemovePhoto = {
                                asking = false
                                viewModel.onEvent(CreateListingEvent.ClearImage)
                            },
                            onRetry = {
                                state.selectedImageUri?.let { viewModel.onEvent(CreateListingEvent.AddImage(it)) }
                            },
                            onKeepMine = {
                                asking = false
                                viewModel.onEvent(CreateListingEvent.DismissAnalysis)
                            },
                            onUseAi = { state.analysisResult?.let { applyAi(it.toSuggestion()) } },
                            onUndo = {
                                undoValues?.let { previous ->
                                    ListingField.entries.forEach { field ->
                                        viewModel.onEvent(createEventFor(field, previous.valueOf(field)))
                                    }
                                }
                                suggestion = null
                                undoValues = null
                            },
                            enabled = !state.isLoading
                        )
                    }
                )
            }
        }
    }

    if (state.showImagePicker) {
        PhotoPickerDialog(
            onPhotoSelected = { uri -> viewModel.onEvent(CreateListingEvent.AddImage(uri)) },
            onDismiss = { viewModel.onEvent(CreateListingEvent.ToggleImagePicker) },
            // Choosing a photo only starts the AI analysis; it is uploaded with the listing.
            confirmLabel = stringResource(R.string.action_use_photo)
        )
    }
}

/** The [CreateListingEvent] that changes [field] to [value]. */
private fun createEventFor(field: ListingField, value: String): CreateListingEvent = when (field) {
    ListingField.TITLE -> CreateListingEvent.TitleChanged(value)
    ListingField.CATEGORY -> CreateListingEvent.CategoryChanged(value)
    ListingField.QUANTITY -> CreateListingEvent.QuantityChanged(value)
    ListingField.UNIT -> CreateListingEvent.UnitChanged(value)
    ListingField.EXPIRY -> CreateListingEvent.ExpiryDateChanged(value)
    ListingField.DESCRIPTION -> CreateListingEvent.DescriptionChanged(value)
    ListingField.NOTES -> CreateListingEvent.NotesChanged(value)
}

// ── Preview ──────────────────────────────────────────────────────────────────

/**
 * The listing as NGOs will see it: the Browse card with the grocery's name, then the description and notes in
 * full. Blanks say what's missing. It has its own scroll, so the form keeps its place.
 */
@Composable
private fun ColumnScope.CreateListingPreview(state: CreateListingState, onBack: () -> Unit) {
    ScreenTitleRow(
        title = stringResource(R.string.title_preview),
        onBack = onBack,
        modifier = Modifier.padding(horizontal = ScreenHPadding)
    )
    val grocery = state.grocery
    val previewListing = Listing(
        id = "",
        groceryId = grocery?.id.orEmpty(),
        groceryName = grocery?.name.orEmpty(),
        groceryProfilePictureUrl = grocery?.profilePictureUrl,
        title = state.title,
        description = state.description,
        notes = state.notes,
        category = FoodCategory.entries.firstOrNull { it.name == state.category } ?: FoodCategory.OTHER,
        quantity = state.quantity.toIntOrNull() ?: 0,
        unit = state.unit,
        expiryDate = state.expiryDate,
        pickupTimeStart = "",
        pickupTimeEnd = "",
        status = ListingStatus.AVAILABLE,
        imageUrl = state.selectedImageUri?.toString(),
        location = grocery?.location.orEmpty(),
        createdAt = "",
        groceryHours = grocery?.hours
    )
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(ListGap)
    ) {
        ListingCard(
            listing = previewListing,
            showGroceryInfo = true,
            preview = true,
            categoryMissing = state.category.isBlank()
        )
        SectionCard(title = stringResource(R.string.label_description)) {
            if (state.description.isBlank()) {
                Text(
                    text = stringResource(R.string.preview_no_description),
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = state.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (state.notes.isNotBlank()) {
            SectionCard(title = stringResource(R.string.label_notes)) {
                Text(
                    text = state.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
