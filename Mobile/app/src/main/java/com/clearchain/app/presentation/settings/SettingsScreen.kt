package com.clearchain.app.presentation.settings

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.clearchain.app.BuildConfig
import com.clearchain.app.R
import com.clearchain.app.data.local.SettingsStore
import com.clearchain.app.data.remote.firebase.FCMService
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.presentation.components.*
import com.clearchain.app.ui.theme.*
import com.clearchain.app.util.HapticUtils
import com.clearchain.app.util.LocaleUtils

/** Which choice dialog is open, kept across rotation. */
private const val CHOICE_THEME = "theme"
private const val CHOICE_LANGUAGE = "language"

@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val openLinkFailed = stringResource(R.string.settings_open_link_failed)
    var linkError by remember { mutableStateOf(false) }
    var choosing by rememberSaveable { mutableStateOf<String?>(null) }
    var alertsBlocked by remember { mutableStateOf(false) }

    LaunchedEffect(linkError) {
        if (linkError) {
            snackbarHostState.showSnackbar(openLinkFailed)
            linkError = false
        }
    }

    // Resources are resolved when the Activity is built, so a locale change only takes effect on
    // the next build of it. Recreating puts the user back on this screen, now fully translated.
    LaunchedEffect(Unit) {
        viewModel.languageApplied.collect {
            LocaleUtils.findActivity(context)?.recreate()
        }
    }

    // Checked on every return, because the user may have just turned notifications on in the
    // phone's settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        alertsBlocked = phoneBlocksAlerts(context)
    }

    // A browser is the only thing that can render these; a device without one is told so
    // rather than having the tap quietly do nothing.
    val openLink: (String) -> Unit = { url ->
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        } catch (e: ActivityNotFoundException) {
            linkError = true
        }
    }

    val openNotificationSettings: () -> Unit = {
        try {
            context.startActivity(
                Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
            )
        } catch (e: ActivityNotFoundException) {
            linkError = true
        }
    }

    val themeOptions = listOf(
        SettingsStore.THEME_SYSTEM to stringResource(R.string.theme_system),
        SettingsStore.THEME_LIGHT to stringResource(R.string.theme_light),
        SettingsStore.THEME_DARK to stringResource(R.string.theme_dark)
    )
    val languageOptions = listOf(
        SettingsStore.LANG_EN to stringResource(R.string.language_english),
        SettingsStore.LANG_VI to stringResource(R.string.language_vietnamese)
    )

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
                    title = stringResource(R.string.settings),
                    onBack = onNavigateBack
                )
            }

            // ── General ──────────────────────────────────────────────────────
            item {
                DashboardSection(title = stringResource(R.string.settings_general)) {
                    // No chevron: each row opens a dialog, not a screen.
                    MenuRow(
                        icon = Icons.Default.Palette,
                        title = stringResource(R.string.theme),
                        subtitle = labelOf(themeOptions, state.theme),
                        onClick = { choosing = CHOICE_THEME }
                    )

                    MenuRowDivider()

                    MenuRow(
                        icon = Icons.Default.Language,
                        title = stringResource(R.string.language),
                        subtitle = labelOf(languageOptions, state.language),
                        onClick = { choosing = CHOICE_LANGUAGE }
                    )
                }
            }

            // ── Phone alerts ─────────────────────────────────────────────────
            item {
                DashboardSection(title = stringResource(R.string.notifications_settings)) {
                    Text(
                        text = stringResource(R.string.settings_phone_alerts_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (alertsBlocked) {
                        AlertsBlockedRow(onTurnOn = openNotificationSettings)
                    }

                    AlertSwitches(state = state, onEvent = viewModel::onEvent)
                }
            }

            // ── About ────────────────────────────────────────────────────────
            item {
                val termsUrl = stringResource(R.string.url_terms_of_service)
                val privacyUrl = stringResource(R.string.url_privacy_policy)

                DashboardSection(title = stringResource(R.string.about)) {
                    MenuRow(
                        icon = Icons.AutoMirrored.Filled.Article,
                        title = stringResource(R.string.terms_of_service),
                        onClick = { openLink(termsUrl) },
                        trailing = { MenuRowTrailingIcon(Icons.AutoMirrored.Filled.OpenInNew) }
                    )

                    MenuRowDivider()

                    MenuRow(
                        icon = Icons.Default.PrivacyTip,
                        title = stringResource(R.string.privacy_policy),
                        onClick = { openLink(privacyUrl) },
                        trailing = { MenuRowTrailingIcon(Icons.AutoMirrored.Filled.OpenInNew) }
                    )
                }
            }

            // The version is something to read, not to tap, so it isn't a menu row.
            item {
                Text(
                    text = stringResource(R.string.app_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    when (choosing) {
        CHOICE_THEME -> SettingsChoiceDialog(
            title = stringResource(R.string.theme),
            options = themeOptions,
            selected = state.theme,
            onSelect = { viewModel.onEvent(SettingsEvent.ThemeChanged(it)) },
            onDismiss = { choosing = null }
        )
        CHOICE_LANGUAGE -> SettingsChoiceDialog(
            title = stringResource(R.string.language),
            options = languageOptions,
            selected = state.language,
            onSelect = { viewModel.onEvent(SettingsEvent.LanguageChanged(it)) },
            onDismiss = { choosing = null }
        )
    }
}

// ── Sub-components ───────────────────────────────────────────────────────────
// Rows are the shared MenuRow, inside one DashboardSection card per group rather than as separate
// cards, because a setting is a line in a group, not a destination of its own.

/** The label of the option whose value is [selected], or the value itself for one the list doesn't know. */
private fun labelOf(options: List<Pair<String, String>>, selected: String): String =
    options.firstOrNull { it.first == selected }?.second ?: selected

/** True when the phone won't show ClearChain's alerts: notifications are off for the app, or its channel is. */
private fun phoneBlocksAlerts(context: Context): Boolean {
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return true
    val channel = context.getSystemService(NotificationManager::class.java)
        ?.getNotificationChannel(FCMService.CHANNEL_ID)
    return channel?.importance == NotificationManager.IMPORTANCE_NONE
}

/**
 * The phone-alert switches for the viewer's role, each saying what it covers. Admins get registrations and
 * disputes; groceries get requests and expiry; NGOs get new food as well, since only they are sent it.
 */
@Composable
private fun AlertSwitches(state: SettingsState, onEvent: (SettingsEvent) -> Unit) {
    if (state.currentUserType == OrganizationType.ADMIN) {
        SettingsSwitchRow(
            icon = Icons.Default.PersonAdd,
            title = stringResource(R.string.notif_admin_registration),
            subtitle = stringResource(R.string.notif_admin_registration_subtitle),
            checked = state.notifAdminRegistration,
            onCheckedChange = { onEvent(SettingsEvent.NotifAdminRegistrationChanged(it)) }
        )

        MenuRowDivider()

        SettingsSwitchRow(
            icon = Icons.Default.Gavel,
            title = stringResource(R.string.notif_admin_dispute),
            subtitle = stringResource(R.string.notif_admin_dispute_subtitle),
            checked = state.notifAdminDispute,
            onCheckedChange = { onEvent(SettingsEvent.NotifAdminDisputeChanged(it)) }
        )
        return
    }

    val isGrocery = state.currentUserType == OrganizationType.GROCERY
    if (!isGrocery) {
        SettingsSwitchRow(
            icon = Icons.Default.LocalGroceryStore,
            title = stringResource(R.string.notif_new_listing),
            subtitle = stringResource(R.string.notif_new_listing_subtitle),
            checked = state.notifNewListing,
            onCheckedChange = { onEvent(SettingsEvent.NotifNewListingChanged(it)) }
        )

        MenuRowDivider()
    }

    SettingsSwitchRow(
        icon = Icons.Default.LocalShipping,
        title = stringResource(R.string.notif_request_update),
        subtitle = stringResource(
            if (isGrocery) R.string.notif_request_update_subtitle_grocery else R.string.notif_request_update_subtitle_ngo
        ),
        checked = state.notifRequestUpdate,
        onCheckedChange = { onEvent(SettingsEvent.NotifRequestUpdateChanged(it)) }
    )

    MenuRowDivider()

    SettingsSwitchRow(
        icon = Icons.Default.Timer,
        title = stringResource(R.string.notif_expiry_reminder),
        subtitle = stringResource(
            if (isGrocery) R.string.notif_expiry_subtitle_grocery else R.string.notif_expiry_subtitle_ngo
        ),
        checked = state.notifExpiry,
        onCheckedChange = { onEvent(SettingsEvent.NotifExpiryChanged(it)) }
    )
}

/**
 * A switch setting: the whole row is one switch, read once as its title, what it covers and whether it's on. The
 * [Switch] only draws the state and takes no click of its own.
 */
@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    MenuRow(
        icon = icon,
        title = title,
        subtitle = subtitle,
        modifier = Modifier.toggleable(
            value = checked,
            role = Role.Switch,
            onValueChange = {
                HapticUtils.tick(context)
                onCheckedChange(it)
            }
        ),
        trailing = { Switch(checked = checked, onCheckedChange = null) }
    )
}

/** Shown while the phone blocks ClearChain's notifications; "Turn on" opens the phone's settings for the app. */
@Composable
private fun AlertsBlockedRow(onTurnOn: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = ThumbnailShape
    ) {
        Row(
            modifier = Modifier.padding(horizontal = CardPadding, vertical = ListGap),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CardPadding)
        ) {
            Icon(
                imageVector = Icons.Default.NotificationsOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(TitleIconSize)
            )
            Text(
                text = stringResource(R.string.settings_alerts_blocked),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            ClearChainOutlinedButton(
                text = stringResource(R.string.action_turn_on),
                onClick = onTurnOn,
                contentColor = MaterialTheme.colorScheme.error,
                contentDescription = stringResource(R.string.cd_turn_on_alerts)
            )
        }
    }
}

/**
 * Theme or Language: the options as radio buttons, the current one selected. Choosing one applies it and closes the
 * dialog; choosing the current one just closes it.
 */
@Composable
private fun SettingsChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    ConfirmDialog(
        onDismiss = onDismiss,
        title = title,
        showConfirmButton = false
    ) {
        Column(modifier = Modifier.selectableGroup()) {
            options.forEach { (value, label) ->
                RadioOptionRow(
                    label = label,
                    selected = value == selected,
                    onClick = {
                        if (value != selected) {
                            HapticUtils.tick(context)
                            onSelect(value)
                        }
                        onDismiss()
                    }
                )
            }
        }
    }
}
