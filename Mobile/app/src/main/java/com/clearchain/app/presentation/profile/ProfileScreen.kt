package com.clearchain.app.presentation.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.clearchain.app.R
import com.clearchain.app.domain.model.Organization
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.VerificationStatus
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.*
import com.clearchain.app.util.UiEvent

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onLogout: () -> Unit,
    onNavigateToAnalytics: () -> Unit = {},
    onNavigateToHelp: () -> Unit = {},
    onNavigateToAccountDetail: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToChangePassword: () -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    BlockBackWhile(state.isUploadingAvatar)
    val snackbarHostState = remember { SnackbarHostState() }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showAvatarPickerDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.uiEvent.collect { event ->
            when (event) {
                is UiEvent.ShowSnackbar -> launchSnackbar(snackbarHostState, event.message)
                is UiEvent.Navigate -> onLogout()
                else -> Unit
            }
        }
    }

    val profileTitle = stringResource(R.string.nav_profile)
    BrandScaffold(
        header = BrandHeader.Hero {
            state.user?.let { user ->
                ProfileHero(
                    user = user,
                    isUploadingAvatar = state.isUploadingAvatar,
                    onChangeAvatar = { showAvatarPickerDialog = true }
                )
            }
        },
        modifier = Modifier.semantics { paneTitle = profileTitle },
        snackbarHostState = snackbarHostState
    ) {
        when {
            state.isLoading && state.user == null ->
                LoadingState(Modifier.fillMaxWidth())

            state.user != null ->
                ProfileMenu(
                    isAdmin = state.user?.type == OrganizationType.ADMIN,
                    onNavigateToAccountDetail = onNavigateToAccountDetail,
                    onNavigateToAnalytics = onNavigateToAnalytics,
                    onNavigateToSettings = onNavigateToSettings,
                    onNavigateToHelp = onNavigateToHelp,
                    onNavigateToChangePassword = onNavigateToChangePassword,
                    onLogout = { showLogoutDialog = true },
                    onDeleteAccount = { showDeleteAccountDialog = true }
                )

            else ->
                EmptyState(
                    icon = Icons.Default.ErrorOutline,
                    title = stringResource(R.string.error_generic),
                    subtitle = state.error,
                    actionLabel = stringResource(R.string.retry),
                    onAction = { viewModel.onEvent(ProfileEvent.Refresh) }
                )
        }
    }

    if (showLogoutDialog) {
        LogoutDialog(
            isLoading = state.isLoggingOut,
            onConfirm = { viewModel.onEvent(ProfileEvent.Logout) },
            onDismiss = { showLogoutDialog = false }
        )
    }

    // The photo dialog stays open (confirm spinning) until the upload settles. Delete account stays open
    // until the account is gone, when the screen leaves; a failure shows in the dialog.
    DismissWhenFinished(state.isUploadingAvatar) { showAvatarPickerDialog = false }

    if (showAvatarPickerDialog) {
        PhotoPickerDialog(
            onPhotoSelected = { uri -> viewModel.onEvent(ProfileEvent.AvatarSelected(uri)) },
            confirmLoading = state.isUploadingAvatar,
            onDismiss = { showAvatarPickerDialog = false },
            title = stringResource(R.string.label_change_avatar),
            message = stringResource(R.string.msg_avatar_source),
            previewMessage = stringResource(R.string.msg_use_this_avatar)
        )
    }

    val user = state.user
    if (showDeleteAccountDialog && user != null) {
        DeleteAccountDialog(
            type = user.type,
            isLoading = state.isDeletingAccount,
            error = state.deleteAccountError,
            onPasswordEdited = { viewModel.onEvent(ProfileEvent.ClearDeleteAccountError) },
            onDismiss = {
                showDeleteAccountDialog = false
                viewModel.onEvent(ProfileEvent.ClearDeleteAccountError)
            },
            onConfirm = { password -> viewModel.onEvent(ProfileEvent.DeleteAccount(password)) }
        )
    }
}

/**
 * Profile's menu on the brand sheet, in groups: your organization, the app, your sign-in, and Delete account
 * set apart at the end. Rows that open a screen end in a chevron; Log out and Delete account open a dialog.
 */
@Composable
private fun ProfileMenu(
    isAdmin: Boolean,
    onNavigateToAccountDetail: () -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToHelp: () -> Unit,
    onNavigateToChangePassword: () -> Unit,
    onLogout: () -> Unit,
    onDeleteAccount: () -> Unit
) {
    val chevron: @Composable () -> Unit = { MenuRowTrailingIcon(Icons.Default.ChevronRight) }
    val errorContainer = MaterialTheme.colorScheme.errorContainer
    val error = MaterialTheme.colorScheme.error

    DashboardSection(title = "") {
        MenuRow(
            icon = Icons.Default.Storefront,
            title = stringResource(R.string.account_detail),
            subtitle = stringResource(R.string.profile_menu_account_subtitle),
            onClick = onNavigateToAccountDetail,
            trailing = chevron
        )
        // Admins have their own Stats tab; the analytics screen reports
        // reputation and pickup figures that only apply to an NGO or grocery.
        if (!isAdmin) {
            MenuRowDivider()
            MenuRow(
                icon = Icons.Default.BarChart,
                title = stringResource(R.string.label_analytics),
                subtitle = stringResource(R.string.profile_menu_analytics_subtitle),
                onClick = onNavigateToAnalytics,
                trailing = chevron
            )
        }
    }
    DashboardSection(title = "") {
        MenuRow(
            icon = Icons.Default.Settings,
            title = stringResource(R.string.settings),
            subtitle = stringResource(R.string.profile_menu_settings_subtitle),
            onClick = onNavigateToSettings,
            trailing = chevron
        )
        MenuRowDivider()
        MenuRow(
            icon = Icons.AutoMirrored.Filled.HelpOutline,
            title = stringResource(R.string.label_help_faq),
            onClick = onNavigateToHelp,
            trailing = chevron
        )
    }
    DashboardSection(title = "") {
        MenuRow(
            icon = Icons.Default.Lock,
            title = stringResource(R.string.label_change_password),
            onClick = onNavigateToChangePassword,
            trailing = chevron
        )
        MenuRowDivider()
        MenuRow(
            icon = Icons.AutoMirrored.Filled.Logout,
            title = stringResource(R.string.logout),
            iconContainerColor = errorContainer,
            iconTint = error,
            titleColor = error,
            onClick = onLogout
        )
    }
    // A wider gap, so closing the account is never a slip from the row above.
    Spacer(Modifier.height(ListGap))
    DashboardSection(title = "") {
        MenuRow(
            icon = Icons.Default.DeleteForever,
            title = stringResource(R.string.label_delete_account),
            subtitle = stringResource(R.string.profile_menu_delete_subtitle),
            iconContainerColor = errorContainer,
            iconTint = error,
            titleColor = error,
            onClick = onDeleteAccount
        )
    }
}

/**
 * Profile's gradient header: the avatar (the picture, or the initial, ringed in white) with its camera disc,
 * the organization's name, and its type and verification badges. The avatar is the one button that changes the
 * photo; the disc beside it takes taps too but isn't read separately. It wraps its content, so it grows with
 * large text instead of clipping.
 */
@Composable
private fun ProfileHero(
    user: Organization,
    isUploadingAvatar: Boolean,
    onChangeAvatar: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenHPadding)
            .padding(top = ScreenVPadding, bottom = ScreenHPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ListGap)
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            AvatarImage(
                imageUrl = user.profilePictureUrl,
                name = user.name,
                size = ProfileAvatarSize,
                backgroundColor = OnBrandGradient.copy(alpha = Alpha.LogoDisc),
                textColor = OnBrandGradient,
                borderColor = OnBrandGradient,
                onClick = onChangeAvatar.takeUnless { isUploadingAvatar },
                clickLabel = stringResource(R.string.cd_change_avatar)
            )

            if (isUploadingAvatar) {
                Box(
                    modifier = Modifier
                        .size(ProfileAvatarSize)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = Alpha.Scrim)),
                    contentAlignment = Alignment.Center
                ) {
                    InlineSpinner(color = OnBrandGradient)
                }
            }

            // Hangs half a gap past the avatar's edge, as a badge does.
            Box(
                modifier = Modifier
                    .offset(x = ListGap / 2, y = ListGap / 2)
                    .size(ActionIconButtonSize)
                    .clip(CircleShape)
                    .background(OnBrandGradient)
                    .clearAndSetSemantics { }
                    .clickable(enabled = !isUploadingAvatar, onClick = onChangeAvatar),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoCamera,
                    contentDescription = null,
                    modifier = Modifier.size(DetailIconSize),
                    // Brand teal rather than the theme's primary: the disc is white in both themes.
                    tint = BrandTeal
                )
            }
        }

        Text(
            text = user.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = OnBrandGradient,
            textAlign = TextAlign.Center
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(ListGap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusBadge(
                label = when (user.type) {
                    OrganizationType.GROCERY -> stringResource(R.string.role_grocery)
                    OrganizationType.NGO -> stringResource(R.string.role_ngo)
                    OrganizationType.ADMIN -> stringResource(R.string.role_admin)
                },
                backgroundColor = OnBrandGradient.copy(alpha = Alpha.LogoDisc),
                contentColor = OnBrandGradient
            )
            when (user.verificationStatus) {
                VerificationStatus.APPROVED ->
                    StatusBadge(
                        label = stringResource(R.string.label_verified_badge),
                        backgroundColor = OnBrandGradient.copy(alpha = Alpha.LogoDisc),
                        contentColor = OnBrandGradient,
                        icon = Icons.Default.CheckCircle
                    )
                VerificationStatus.PENDING ->
                    StatusBadge(
                        label = stringResource(R.string.label_pending_review_badge),
                        backgroundColor = StatusColors.PendingBg,
                        contentColor = StatusColors.PendingOnBg,
                        icon = Icons.Default.Schedule
                    )
                VerificationStatus.REJECTED ->
                    StatusBadge(
                        label = stringResource(R.string.label_rejected_badge),
                        backgroundColor = StatusColors.RejectedBg,
                        contentColor = StatusColors.RejectedOnBg,
                        icon = Icons.Default.Cancel
                    )
            }
        }
    }
}

// ── Logout dialog ────────────────────────────────────────────────────────────

@Composable
private fun LogoutDialog(
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    ConfirmDialog(
        onDismiss = onDismiss,
        onConfirm = onConfirm,
        title = stringResource(R.string.title_logout_confirm),
        message = stringResource(R.string.msg_logout_confirm),
        confirmLabel = stringResource(R.string.logout),
        dismissLabel = stringResource(R.string.cancel),
        isDestructive = true,
        icon = Icons.AutoMirrored.Filled.Logout,
        confirmEnabled = !isLoading,
        confirmLoading = isLoading,
        dismissEnabled = !isLoading,
        dismissible = !isLoading
    )
}

// ── Delete account dialog ────────────────────────────────────────────────────

/**
 * Asks for the password before closing the account, and says what closing ends for this [type] of
 * organization (from the server's `CloseAccountAsync`). A wrong password shows under the field as [error], and
 * the dialog stays open with what was typed. Its body scrolls, so large text never pushes the buttons off.
 */
@Composable
private fun DeleteAccountDialog(
    type: OrganizationType,
    isLoading: Boolean,
    error: String?,
    onPasswordEdited: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    val effects = buildList {
        when (type) {
            OrganizationType.GROCERY -> {
                add(R.string.delete_effect_listings)
                add(R.string.delete_effect_ngo_requests_rejected)
            }
            OrganizationType.NGO -> add(R.string.delete_effect_requests_cancelled)
            OrganizationType.ADMIN -> Unit
        }
        add(R.string.delete_effect_sign_in)
    }

    ConfirmDialog(
        onDismiss = onDismiss,
        onConfirm = { if (password.isNotBlank()) onConfirm(password) },
        icon = Icons.Default.DeleteForever,
        title = stringResource(R.string.title_delete_account_confirm),
        confirmLabel = stringResource(R.string.label_delete_account),
        dismissLabel = stringResource(R.string.cancel),
        isDestructive = true,
        confirmEnabled = password.isNotBlank() && !isLoading,
        confirmLoading = isLoading,
        dismissEnabled = !isLoading,
        dismissible = !isLoading
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(CardPadding)
        ) {
            Text(
                text = stringResource(R.string.msg_delete_account_warning),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(verticalArrangement = Arrangement.spacedBy(LabelGap)) {
                effects.forEach { BulletLine(stringResource(it)) }
            }
            ClearChainTextField(
                value = password,
                onValueChange = {
                    password = it
                    if (error != null) onPasswordEdited()
                },
                label = stringResource(R.string.label_confirm_password),
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done,
                isPassword = true,
                isError = error != null,
                errorMessage = error,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading
            )
        }
    }
}

/** One line of a dialog's list, after a bullet, in the dialog message's style. */
@Composable
private fun BulletLine(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(IconGap)) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
