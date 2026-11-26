package com.clearchain.app.presentation.grocery.createlisting

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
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
import com.clearchain.app.presentation.grocery.listingform.listingFormProblems
import com.clearchain.app.presentation.grocery.listingform.rememberListingFormScroll
import com.clearchain.app.presentation.navigation.Screen
import com.clearchain.app.ui.theme.ScreenHPadding
import com.clearchain.app.ui.theme.ScreenPadding
import com.clearchain.app.util.UiEvent

private val CreateListingIconSize = 18.dp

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
                    photoBlock = { AiAnalysisCard(state = state, viewModel = viewModel) }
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

/** The listing as it stands, on its own scroll. */
@Composable
private fun ColumnScope.CreateListingPreview(state: CreateListingState, onBack: () -> Unit) {
    ScreenTitleRow(
        title = stringResource(R.string.cd_preview),
        onBack = onBack,
        modifier = Modifier.padding(horizontal = ScreenHPadding)
    )
    val previewListing = Listing(
        id = "",
        groceryId = "",
        groceryName = "",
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
        location = "",
        createdAt = "",
        groceryHours = state.grocery?.hours
    )
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(ScreenPadding)
    ) {
        ListingCard(listing = previewListing)
    }
}

// ── AI analysis card ─────────────────────────────────────────────────────────

@Composable
private fun AiAnalysisCard(state: CreateListingState, viewModel: CreateListingViewModel) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(CreateListingIconSize)
                    )
                    Text(
                        stringResource(R.string.label_ai_food_analysis),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (state.selectedImageUri != null) {
                    IconButton(
                        onClick = { viewModel.onEvent(CreateListingEvent.ClearImage) },
                        modifier = Modifier.size(24.dp).disabledIf(state.isLoading),
                        enabled = !state.isLoading
                    ) {
                        Icon(
                            Icons.Default.Close,
                            null,
                            Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (state.selectedImageUri != null) {
                // Image preview
                AsyncImage(
                    model = state.selectedImageUri,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )

                when {
                    state.isAnalyzing -> {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UpdatingBar(visible = true)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    null,
                                    Modifier.size(CreateListingIconSize),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    stringResource(R.string.label_analyzing_food),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    state.analysisResult != null -> {
                        val result = state.analysisResult

                        // Detected title
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                null,
                                Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                result.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        // Stat chips: Confidence | Quality | Freshness
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AiStatChip(
                                value = "${(result.confidence * 100).toInt()}%",
                                label = stringResource(R.string.label_stat_confidence),
                                modifier = Modifier.weight(1f)
                            )
                            AiStatChip(
                                value = result.qualityGrade,
                                label = stringResource(R.string.label_stat_quality),
                                modifier = Modifier.weight(1f)
                            )
                            AiStatChip(
                                value = "${result.freshnessScore}/100",
                                label = stringResource(R.string.label_stat_freshness),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        AiDetailRow(
                            Icons.Default.Category,
                            stringResource(R.string.label_category),
                            result.category.lowercase().replaceFirstChar { it.titlecase() }
                        )
                        AiDetailRow(
                            Icons.Default.CalendarToday,
                            stringResource(R.string.label_expiry_date),
                            result.expiryDate.take(10)
                        )
                        if (result.description.isNotBlank()) {
                            AiDetailRow(
                                Icons.Default.Description,
                                stringResource(R.string.label_description),
                                result.description
                            )
                        }
                        if (result.notes.isNotBlank()) {
                            AiDetailRow(
                                Icons.AutoMirrored.Filled.StickyNote2,
                                stringResource(R.string.label_notes),
                                result.notes
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        // Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ClearChainOutlinedButton(
                                text = stringResource(R.string.action_enter_manually),
                                onClick = { viewModel.onEvent(CreateListingEvent.DismissAnalysis) },
                                modifier = Modifier.weight(1f),
                                enabled = !state.isLoading
                            )
                            ClearChainButton(
                                text = stringResource(R.string.action_apply_ai),
                                onClick = { viewModel.onEvent(CreateListingEvent.ApplyAISuggestions) },
                                modifier = Modifier.weight(1f),
                                enabled = !state.isLoading,
                                icon = Icons.Default.AutoAwesome
                            )
                        }
                    }

                    state.analysisError != null -> Unit
                }
            } else {
                ClearChainOutlinedButton(
                    text = stringResource(R.string.action_take_photo),
                    onClick = { viewModel.onEvent(CreateListingEvent.ToggleImagePicker) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isLoading,
                    icon = Icons.Default.CameraAlt
                )
                Text(
                    stringResource(R.string.label_ai_analyze_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AiStatChip(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AiDetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            icon,
            null,
            Modifier.size(CreateListingIconSize).padding(top = 2.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(88.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
