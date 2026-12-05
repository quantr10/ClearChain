# Profile and Account Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild the Profile tab, Account details, the public profile, Change password and the log-out and
delete-account dialogs around one organization page that both owner and visitors see, and fix finding 8.

**Architecture:**
- **Shared pieces first** (Tasks 1–3): pickup instructions in the public-profile API, the menu row that Profile and
  Settings share, and the organization page (a UI model, its two mappers, the header card and the sections).
- **Screens** (Tasks 4–7): Change password (new screen and route, with its ViewModel changes), the Profile tab (hero,
  menu, both dialogs, the delete error), Account details (view and edit), and the public profile, which deletes the
  old summary card.
- A task records its own `CLAUDE.md` and `TODO.md` changes; there's no separate docs task.

**Tech Stack:** Kotlin, Jetpack Compose with Material 3, Navigation Compose, Hilt, Retrofit
(`retrofit2.HttpException`); ASP.NET Core 8 for the one backend line.

**Spec:** `docs/superpowers/specs/2026-12-05-profile-account-redesign-design.md`. The approved mockups are in
`docs/superpowers/specs/2026-12-05-profile-account-redesign/`. Where a mockup and the spec differ, the spec wins; the
spec lists the known differences. The *Strings* table below holds the exact English and Vietnamese for every key this
plan adds or rewords.

**Path shorthand:** `K/` is `Mobile/app/src/main/java/com/clearchain/app/`, `R/` is `Mobile/app/src/main/res/`, and
`B/` is `Backend/ClearChain.API/`. "Both strings files" are `R/values/strings.xml` and `R/values-vi/strings.xml`.

**Not in this plan:**
- **Tests, builds, lint, screenshots and reviews.** The repo has no automated tests, and the user asked for these
  steps to be left out.

## Global Constraints

- **UI only,** except what the spec's *Changes beyond the UI* allows:
  - Task 1: `pickupInstructions` in `GetPublicProfile` and `PublicProfileData`
  - Task 4: `ProfileState.changePasswordError`, `ProfileEvent.ClearChangePasswordError`, the change-password branch of
    `ProfileViewModel`, `Screen.ChangePassword` and its route
  - Task 5: `ProfileState.deleteAccountError`, `ProfileEvent.ClearDeleteAccountError`, the delete branch of
    `ProfileViewModel`
  - Task 6: Account details' route insets
- **No literals.** When a task is done, the composables it owns contain no dp, colour or alpha literals. Existing
  tokens: 4dp `LabelGap`, 6dp `IconGap`, 8dp `ListGap` / `ControlPadding`, 10dp `TileGap`, 12dp `CardPadding`,
  16dp `ScreenHPadding`, `ScreenPadding`, 2dp `AvatarRingWidth`, 14dp `DetailIconSize`, 18dp `ControlIconSize`,
  20dp `TitleIconSize`, 24dp `TileIconSize` / `ActionIconButtonSize`, 48dp `MinTouchTarget`, 64dp
  `ProfileAvatarSize`, 220dp `SimilarCardWidth`, `ThumbnailShape` (8dp), `CardShape` (12dp), `ActionCardShape`,
  `Alpha.*`, `StatusColors.*`, `RatingStar`, `OnBrandGradient`, `MaterialTheme.colorScheme.*`. A new token is named
  in its task and carries a KDoc naming its design-system token in backticks, or saying there is none.
- **Strings.** Every new or reworded string goes in both strings files, as in the *Strings* table. Counts use
  `<plurals>`; Vietnamese has only `other`. Sentence case. A key a task leaves unused is deleted from both files after
  a repo-wide search confirms nothing else uses it; each task names the keys to expect. Reword a key only when these
  screens are its only callers; otherwise add a new key.
- **Heights.** Rows and controls use `heightIn(min = …)`, never a fixed height. A row that opens something is at
  least `MinTouchTarget` tall.
- **Every screen** works in light and dark, in English and Vietnamese (about 30% longer), at 360×640dp, and at font
  scale 2.0.
- **Screen-reader labels** say what the control does. A row that opens something is one item with an
  `onClickLabel`. A picture inside a control that already names itself is silent.
- **Snackbars** from a `uiEvent` collector go through `launchSnackbar(hostState, message)`; a screen that closes
  after a success posts to `LandingMessages` right after navigating.
- **Code style.** Star imports, no trailing commas, KDoc on every new declaration, `// ── Title ───` dividers padded
  to column 80 in sentence case, LF, 4-space indents, lines under 120 columns, no change-log comments. C#:
  file-scoped namespaces, braces on their own line.
- **Commits.** Each task ends with one commit on `ui/profile`: a sentence-case imperative subject, a short body, and
  ```
  Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
  ```

## Review Focus

There are no test steps, so each line below is written as a requirement inside the task that owns the code, marked
**(Review Focus N)**.

1. **Font scale 2.0 in Vietnamese at 360dp.** The header's name and badges wrap and never leave an empty band
   (Task 3); the Impact tiles stack (Task 3); menu titles and subtitles wrap (Task 2); the delete dialog's body
   scrolls with both buttons on screen (Task 5); Change password's button stays above the keyboard (Task 4).
2. **Sparse or odd data.** No "null", no blank row and no crash for: a blank description, phone, hours, address or
   contact person; an admin with nothing set; an unknown `type` or `verificationStatus` string; an unparseable
   `createdAt`; pickup instructions on a non-grocery; `averageRating` > 0 with `reviewCount` 0 (Task 3).
3. **Input that must not be lost.** Back while saving, changing or deleting does nothing; Back with edits asks; a
   wrong password keeps every field; rotating keeps Change password's fields (Tasks 4, 5, 6).
4. **Server answers.** A 400 shows the translated wrong-password line under its field; a network failure shows a
   message, never "HTTP 400" or "HTTP 500"; typing clears the error; a second tap while a call runs does nothing
   (Tasks 4, 5).
5. **Ways in and out.** Every entry to the public profile (listing details, request details, item details, Verify,
   Stats, the inbox) still opens it; Change password → success shows "Password changed" on Profile; Log out and
   Delete land on Login; the Profile tab stays selected on Change password (Tasks 4, 5, 7).

---

## Shared pieces

### Task 1: Pickup instructions in the public profile

**Files:**
- Modify: `B/Controllers/OrganizationsController.cs` (`GetPublicProfile`, the anonymous `data` object)
- Modify: `K/data/remote/api/OrganizationApi.kt` (`PublicProfileData`)

**Interfaces:**
- Produces: `PublicProfileData.pickupInstructions: String?` (default `null`). Task 3 reads it.

- [ ] **Step 1: Server.** Add `pickupInstructions = org.Type == "grocery" ? org.PickupInstructions : null` after
  `contactPerson`, so only a grocery's instructions ever leave the server.
- [ ] **Step 2: App.** Add `val pickupInstructions: String? = null` to `PublicProfileData` after `contactPerson`,
  with a one-line comment: a grocery's pickup instructions, null for other types.
- [ ] **Step 3: Commit.** Subject: `Send a grocery's pickup instructions with its public profile`.

### Task 2: The menu row, shared with Settings

**Files:**
- Create: `K/presentation/components/MenuRow.kt`
- Modify: `K/presentation/settings/SettingsScreen.kt` (delete `SettingsIconTile`, `SettingsRowDivider`, `SettingsRow`;
  `SettingsDropdownRow` and `SettingsSwitchRow` use `MenuIconTile`)
- Modify: `K/ui/theme/Dimens.kt`, `K/ui/theme/Alpha.kt`, `CLAUDE.md`

**Interfaces:**
- Produces:
  ```kotlin
  /** The tinted square behind a menu row's icon. */
  @Composable
  fun MenuIconTile(
      icon: ImageVector,
      containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
      tint: Color = MaterialTheme.colorScheme.primary
  )

  /** One line in a grouped menu card: icon tile, title, optional subtitle, optional trailing content. */
  @Composable
  fun MenuRow(
      icon: ImageVector,
      title: String,
      modifier: Modifier = Modifier,
      subtitle: String? = null,
      iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
      iconTint: Color = MaterialTheme.colorScheme.primary,
      titleColor: Color = MaterialTheme.colorScheme.onSurface,
      onClick: (() -> Unit)? = null,
      trailing: (@Composable () -> Unit)? = null
  )

  /** A row's trailing icon (chevron, open-in-new) in on-surface-variant at Alpha.Chevron. */
  @Composable
  fun MenuRowTrailingIcon(icon: ImageVector)

  /** The divider between two rows of one menu card. */
  @Composable
  fun MenuRowDivider()
  ```
  Task 5 uses all four.
- Produces tokens: `MenuIconTileSize = 40.dp` (`Dimens.kt`, KDoc: no design-system token; the tile in Settings' and
  Profile's menu rows) and `Alpha.Chevron = 0.5f` (KDoc: the trailing chevron's opacity, as `DashboardActionCard`
  drew it; no design-system token).

- [ ] **Step 1: `MenuRow.kt`.** Move today's `SettingsRow` look over unchanged, in tokens: tile `MenuIconTileSize` on
  `CardShape`, icon `TitleIconSize`; row padding `ListGap` vertical, `CardPadding` between tile and text; title
  `titleSmall` SemiBold in `titleColor`, subtitle `bodySmall` `onSurfaceVariant`, both wrapping in a
  `weight(1f)` column **(Review Focus 1)**; with `onClick`, a transparent `Surface(onClick)` on `ThumbnailShape`
  with `HapticUtils.tick`, so the row is one button named by its text. `MenuRowTrailingIcon` is
  `ControlIconSize`. `MenuRow` draws no trailing icon on its own.
- [ ] **Step 2: Settings.** Swap to the new pieces. Terms and Privacy pass
  `trailing = { MenuRowTrailingIcon(Icons.AutoMirrored.Filled.OpenInNew) }`, so Settings looks exactly as before.
  Update the sub-components comment to name `MenuRow`.
- [ ] **Step 3: `CLAUDE.md`,** *Shell pieces*: add **Menus.** "A grouped menu (Settings, Profile) is a
  `DashboardSection` with a blank title holding `MenuRow`s split by `MenuRowDivider`; a row that opens a screen ends
  in a chevron (`MenuRowTrailingIcon`)."
- [ ] **Step 4: Commit.** Subject: `Share the menu row between Settings and Profile`.

### Task 3: The organization page

**Files:**
- Create: `K/presentation/components/OrganizationProfile.kt`
- Modify: both strings files, `CLAUDE.md`

**Interfaces:**
- Consumes: `PublicProfileData.pickupInstructions` (Task 1).
- Produces:
  ```kotlin
  /** What the organization page shows, from either the signed-in organization or a public profile. */
  data class OrganizationProfileInfo(
      val name: String,
      val type: OrganizationType?,               // null for a type string the app doesn't know
      val verificationStatus: VerificationStatus,
      val profilePictureUrl: String?,
      val createdAt: String,
      val averageRating: Double,
      val reviewCount: Int,
      val description: String?,
      val address: String?,                      // one line, from oneLineAddress
      val latitude: Double?,
      val longitude: Double?,
      val hours: String?,
      val pickupInstructions: String?,
      val contactPerson: String?,
      val email: String?,
      val phone: String?,
      val impact: OrganizationImpact?            // null on the owner's page
  )

  /** The public profile's three figures. */
  data class OrganizationImpact(val completedPickups: Int, val foodKg: Int, val meals: Int)

  fun Organization.toProfileInfo(averageRating: Double, reviewCount: Int): OrganizationProfileInfo
  fun PublicProfileData.toProfileInfo(): OrganizationProfileInfo

  /** The header card and sections, for the owner (isOwner: "Not set" rows, no Impact) or a visitor (blanks left out). */
  @Composable
  fun OrganizationProfileSections(info: OrganizationProfileInfo, isOwner: Boolean, modifier: Modifier = Modifier)
  ```
  Tasks 6 and 7 call `OrganizationProfileSections`.

- [ ] **Step 1: Mappers.** Blank strings become `null`. `address` comes from a private
  `oneLineAddress(street, city, state, zip)`: the street up to its first comma, then city, state and ZIP, each
  trimmed, blanks dropped, joined with ", ", `null` when nothing is left (today's rule in both screens). From
  `PublicProfileData`: `type` through `OrganizationType.entries.firstOrNull { it.name.equals(type, true) }`;
  `verificationStatus` the same way, falling back to `APPROVED` when `verified`, else `PENDING`; `impact` from
  `completedPickups`, `foodSaved`, `mealsEstimate` for a grocery or NGO, else `null`. `pickupInstructions` is kept
  only for a grocery, in both mappers **(Review Focus 2)**.
- [ ] **Step 2: Header card** (`SectionCard` with a blank title):
  - A row: `AvatarImage(size = ProfileAvatarSize)` with `clearAndSetSemantics {}`, then a column with
    `BadgeBesideOrBelow(text = name, badge = FlowRow of the two badges)`. The name is `titleMedium` SemiBold,
    wraps, and is a heading. The badges: the role (`role_grocery` / `role_ngo` / `role_admin`, none for a `null`
    type) as `StatusBadge` on `surfaceVariant` with `onSurface`; the verification status as `StatusBadge` with
    `StatusColors.AvailableBg`/`AvailableOnBg` and `CheckCircle` (`label_verified_badge`), `PendingBg`/`PendingOnBg`
    and `Schedule` (`label_pending_review_badge`), or `RejectedBg`/`RejectedOnBg` and `Cancel`
    (`label_rejected_badge`). The card grows with its content: no fixed height anywhere **(Review Focus 1)**.
  - Groceries only, the rating: with `reviewCount > 0`, a `Star` in `RatingStar` and `profile_rating_summary`
    (the rating to one decimal in the app's locale, the count), read as `cd_rating_summary`; with none,
    `StarOutline` in `onSurfaceVariant` and `profile_no_reviews` **(Review Focus 2)**.
  - `profile_joined` with `DateTimeUtils.formatDate(createdAt)` and the `Event` icon, in `onSurfaceVariant`; left
    out when `createdAt` is blank or the formatted date is blank.
- [ ] **Step 3: Sections,** each a `SectionCard`, in this order:
  - **About** (`about`): the description in `bodySmall` `onSurfaceVariant`.
  - **Location and hours** (`section_location_hours`): the address as a link row (`Place`) that calls
    `openInGoogleMaps(context, mapsQuery(latitude, longitude, address))`, named `action_get_directions`; the hours
    (`Schedule`) as stored; for a grocery, the pickup instructions (`DirectionsWalk`).
  - **Contact** (`section_contact`): for a grocery or NGO, `profile_contact_person` (`Person`); the email as a link
    row (`Email`, `sendEmail`, `action_send_email`); the phone as a link row (`Phone`, `dialPhone`, `action_call`).
  - **Impact** (`profile_section_impact`), visitors only and only with `impact`: with `completedPickups == 0`, one
    line `profile_impact_none`; otherwise an `EqualOrStackedRow` of three figure tiles, `completedPickups` over
    `profile_impact_pickups`, `quantityText(foodKg, "kg")` over `profile_impact_food_given` (grocery) or
    `profile_impact_food_distributed` (NGO), `meals` over `profile_impact_meals`. A tile is `primary` at
    `Alpha.TileTint` on `MaterialTheme.shapes.small`, padded `ControlPadding` by `TileGap`, the figure `titleLarge`
    Bold `primary`, the caption `labelSmall` `onSurfaceVariant`, merged so it reads as one phrase. The row stacks the
    tiles when one doesn't fit **(Review Focus 1)**.
  - Rows and their blanks: a link row is a private composable, clickable with its `onClickLabel`, at least
    `MinTouchTarget` tall, `DetailIconSize` icon in `onSurfaceVariant` and `labelSmall` SemiBold `primary` text that
    wraps. A plain row is `CompactDetailRow`. For the owner, a blank value shows `label_not_set` in
    `onSurfaceVariant` and isn't clickable; a blank About shows it too. For a visitor, a blank value is left out, and
    a section with nothing in it goes **(Review Focus 2)**.
- [ ] **Step 4: Strings.** Add `profile_joined`, `profile_contact_person`, `profile_no_reviews`,
  `cd_rating_summary`, `profile_impact_pickups`, `profile_impact_food_given`, `profile_impact_food_distributed`,
  `profile_impact_meals`, `profile_impact_none`; reword `profile_rating_summary`, `section_location_hours` and
  `label_pending_review_badge` (its only caller is Profile's hero).
- [ ] **Step 5: `CLAUDE.md`,** *Shell pieces*: add **Organization page.** "Account details and the public profile
  draw one page, `OrganizationProfileSections`, from `OrganizationProfileInfo` (mapped from `Organization` or
  `PublicProfileData`): the header card, About, Location and hours, Contact, and Impact for visitors. The owner sees
  'Not set' for a blank; a visitor sees blanks left out. Only groceries have a rating line or pickup instructions."
- [ ] **Step 6: Commit.** Subject: `Draw an organization's page once, for its owner and its visitors`.

## Screens

### Task 4: Change password, on its own screen

**Files:**
- Create: `K/presentation/profile/ChangePasswordScreen.kt`
- Modify: `K/presentation/profile/ProfileState.kt`, `ProfileEvent.kt`, `ProfileViewModel.kt`
- Modify: `K/presentation/profile/ProfileScreen.kt` (delete `ChangePasswordDialog`, its `showChangePasswordDialog`
  and its `DismissWhenFinished`; the Change Password card calls `onNavigateToChangePassword`)
- Modify: `K/presentation/navigation/Screen.kt`, `NavGraph.kt`, `BottomNavBar.kt` (`profileRoutes`)
- Modify: both strings files, `CLAUDE.md`

**Interfaces:**
- Produces: `ProfileState.changePasswordError: String? = null`; `ProfileEvent.ClearChangePasswordError` (an
  `object`); `Screen.ChangePassword` (`"change_password"`);
  `ProfileScreen(…, onNavigateToChangePassword: () -> Unit = {}, …)`;
  `ChangePasswordScreen(onNavigateBack: () -> Unit, viewModel: ProfileViewModel = hiltViewModel())`.
  Task 5 keeps `onNavigateToChangePassword` on Profile's row.

- [ ] **Step 1: ViewModel.** `changePassword` clears `changePasswordError` when it starts. On success it sends
  `UiEvent.NavigateUp` and no snackbar. On failure: an `HttpException` with `code() == 400` sets
  `changePasswordError` to `error_current_password_incorrect`; anything else sends a snackbar with
  `ApiErrorUtils.messageOr(e, context.getString(R.string.error_change_password_failed))`
  **(Review Focus 4)**. `ClearChangePasswordError` sets it to `null`.
- [ ] **Step 2: Route.** `destination(Screen.ChangePassword.route, SystemBarInsets.StatusBar)`, with
  `onShowBottomBar(false, null)` and `onNavigateBack = { navController.navigateUp() }`. Profile's destination passes
  `onNavigateToChangePassword = { navController.navigate(Screen.ChangePassword.route) }`. Add the route to
  `profileRoutes` **(Review Focus 5)**.
- [ ] **Step 3: The screen.** `Scaffold(contentWindowInsets = KeyboardOrNavigationBar, containerColor = background)`,
  `ScreenTitleRow(label_change_password)`, then a scrolling column (`ScreenPadding`, `ListGap`) of three `FieldCard`s
  (`label_current_password`, `label_new_password`, `label_confirm_new_password`), each a
  `ClearChainTextField(isPassword = true, keyboardType = KeyboardType.Password)`: `ImeAction.Next` on the first two,
  `ImeAction.Done` with `onImeAction` = submit on the last. The three values are `rememberSaveable`
  **(Review Focus 3)**. All fields and Back are disabled while `isChangingPassword`. With the keyboard open, the
  bar rides above it and the fields scroll behind it **(Review Focus 1)**.
- [ ] **Step 4: Rules,** under the new password field, a private `PasswordRules(password: String)`: three lines,
  `password_rule_length` (length ≥ 8), `password_rule_case` (an uppercase and a lowercase letter),
  `password_rule_number` (a digit). Each is a `DetailIconSize` `CheckCircle` in `primary` when met or
  `RadioButtonUnchecked` in `onSurfaceVariant` when not, with `labelSmall` text in the same colour, merged and given
  `stateDescription` `password_rule_met` / `password_rule_not_met`.
- [ ] **Step 5: Submit.** A `BottomActionBar` holds a column (`ListGap`) of `FixFieldsLine(count,
  R.plurals.form_fix_fields_change_password)` and `ClearChainButton(label_change_password, icon = Lock,
  loading = isChangingPassword)`. It stays enabled. A press sets `showProblems`; the problems are: a blank current
  password (`error_current_password_required`), a new password that breaks a rule (`error_password_rules`), a
  confirmation that differs (`error_passwords_dont_match`). With problems, mark those fields and bring the first into
  view (`BringIntoViewRequester` per card); without, send `ProfileEvent.ChangePassword(current, new)`. The count also
  includes `changePasswordError` while it's set.
- [ ] **Step 6: The server's answer.** `changePasswordError` shows as the current field's error, and its arrival
  brings that field into view. Typing in the current field sends `ClearChangePasswordError` when one is set. The
  collector: `NavigateUp` → `onNavigateBack()`, then `LandingMessages.post(getString(snack_password_changed))`;
  `ShowSnackbar` → `launchSnackbar` **(Review Focus 4, 5)**.
- [ ] **Step 7: Leaving.** One `back` lambda for the title row and a `BackHandler`: nothing while
  `isChangingPassword`; with any field non-empty, a `ConfirmDialog(isDestructive = true)` with
  `dialog_discard_changes_title`, `dialog_discard_password_message`, `action_discard`, `action_keep_editing`;
  otherwise `onNavigateBack()` **(Review Focus 3)**.
- [ ] **Step 8: Strings.** Add `password_rule_length`, `password_rule_case`, `password_rule_number`,
  `password_rule_met`, `password_rule_not_met`, `error_password_rules`, `error_current_password_incorrect`,
  `dialog_discard_password_message`, plurals `form_fix_fields_change_password`; reword `label_change_password`,
  `label_current_password`, `label_new_password`, `label_confirm_new_password`, `snack_password_changed`. Expect
  these to become unused: `msg_change_password`, `action_change`, `error_new_password_required`,
  `error_password_min_length`, `error_password_needs_uppercase`, `error_password_needs_lowercase`,
  `error_password_needs_number`.
- [ ] **Step 9: `CLAUDE.md`.** *System bars*: add Change password to the `StatusBar` list. *Bottom action bars*: add
  Change password. *Submitting a form*: add Change password beside the report form.
- [ ] **Step 10: Commit.** Subject: `Change the password on a screen of its own`.

### Task 5: The Profile tab

**Files:**
- Modify: `K/presentation/profile/ProfileScreen.kt`
- Modify: `K/presentation/profile/ProfileState.kt`, `ProfileEvent.kt`, `ProfileViewModel.kt`
- Delete: `K/presentation/components/DashboardActionCard.kt`
- Modify: both strings files, `TODO.md`

**Interfaces:**
- Consumes: `MenuRow`, `MenuIconTile`, `MenuRowTrailingIcon`, `MenuRowDivider` (Task 2);
  `onNavigateToChangePassword` (Task 4).
- Produces: `ProfileState.deleteAccountError: String? = null`; `ProfileEvent.ClearDeleteAccountError` (an `object`).

- [ ] **Step 1: ViewModel.** `deleteAccount` clears `deleteAccountError` when it starts. On failure it sets
  `deleteAccountError` and sends no snackbar: `error_incorrect_password` for an `HttpException` with
  `code() == 400`, else `ApiErrorUtils.messageOr(e, context.getString(R.string.error_delete_account_failed))`
  **(Review Focus 4)**. `ClearDeleteAccountError` sets it to `null`.
- [ ] **Step 2: Hero.** In `ProfileHero`, the avatar becomes `AvatarImage(size = ProfileAvatarSize)`: the picture or
  the initial in `OnBrandGradient` on `OnBrandGradient.copy(alpha = Alpha.LogoDisc)`, ringed in `OnBrandGradient`
  (`AvatarRingWidth`). The avatar and the camera disc sit in one clickable `Box` that is the only button, announced
  as `cd_change_avatar`; the image, the initial and the camera icon are silent. The upload spinner overlay stays,
  clipped to `CircleShape`. Name and badges stay as they are.
- [ ] **Step 3: Menu.** Replace `ProfileViewContent`'s cards with `DashboardSection(title = "")` groups of `MenuRow`s
  and `MenuRowDivider`s:
  1. `account_detail` (`Storefront`, subtitle `profile_menu_account_subtitle`); except for admins,
     `label_analytics` (`BarChart`, `profile_menu_analytics_subtitle`).
  2. `settings` (`Settings`, `profile_menu_settings_subtitle`); `label_help_faq` (`AutoMirrored.HelpOutline`).
  3. `label_change_password` (`Lock`); `logout` (`AutoMirrored.Logout`) with `errorContainer` / `error` tile and
     `error` title, and no chevron.
  4. After an extra `ListGap` above it, alone: `label_delete_account` (`DeleteForever`,
     `profile_menu_delete_subtitle`), in the same error colours, no chevron.
  Rows that open a screen end in `MenuRowTrailingIcon(Icons.Default.ChevronRight)`.
- [ ] **Step 4: Log out dialog.** Title `title_logout_confirm`, message `msg_logout_confirm` (reworded); the rest as
  now.
- [ ] **Step 5: Delete dialog.** Title `title_delete_account_confirm`, no `message`; `content` is a column with
  `verticalScroll(rememberScrollState())` **(Review Focus 1)** holding `msg_delete_account_warning` (reworded) in
  `bodyMedium` `onSurfaceVariant`, then the role's lines as a bulleted list in the same style (grocery:
  `delete_effect_listings`, `delete_effect_ngo_requests_rejected`; NGO: `delete_effect_requests_cancelled`; every
  role: `delete_effect_sign_in`), then the password field (`label_confirm_password`, reworded) with
  `deleteAccountError` as its error. Typing sends `ClearDeleteAccountError` when one is set. Delete
  `DismissWhenFinished(state.isDeletingAccount)`; closing the dialog also sends `ClearDeleteAccountError`
  **(Review Focus 3)**. Confirm stays enabled once the password isn't blank, and nothing dismisses it while deleting.
- [ ] **Step 6: Snackbars.** The collector calls `launchSnackbar`. Remove `ProfileScreen` from the `TODO.md` entry
  *Snackbars hold up the next event*.
- [ ] **Step 7: Clean up.** Delete `DashboardActionCard.kt` (no callers left; check). Strings: add
  `profile_menu_account_subtitle`, `profile_menu_analytics_subtitle`, `profile_menu_settings_subtitle`,
  `profile_menu_delete_subtitle`, `title_logout_confirm`, `title_delete_account_confirm`, `delete_effect_listings`,
  `delete_effect_ngo_requests_rejected`, `delete_effect_requests_cancelled`, `delete_effect_sign_in`,
  `error_incorrect_password`; reword `label_delete_account`, `msg_logout_confirm`, `msg_delete_account_warning`,
  `label_confirm_password`. Expect these to become unused: `cd_org_type`, `cd_profile_photo_of`.
- [ ] **Step 8: Commit.** Subject: `Group Profile's menu and say what deleting an account ends`.

### Task 6: Account details

**Files:**
- Modify: `K/presentation/profile/AccountDetailScreen.kt`
- Modify: `K/presentation/navigation/NavGraph.kt` (Account details' insets)
- Modify: both strings files, `TODO.md`, `CLAUDE.md`

**Interfaces:**
- Consumes: `Organization.toProfileInfo`, `OrganizationProfileSections` (Task 3).

- [ ] **Step 1: Frame.** The route moves to `SystemBarInsets.StatusBar`. The screen is
  `Scaffold(contentWindowInsets = KeyboardOrNavigationBar, containerColor = background)`, with the bottom bar only
  while editing. `ScreenTitleRow` shows `title_account_details` and, once the user is loaded and not editing, a
  `ClearChainActionIconButton(Edit, contentDescription = title_edit_account_details)` that sends `StartEdit`; while
  editing it shows `title_edit_account_details` and no action.
- [ ] **Step 2: View.** The scrolling column (`ScreenPadding`, `ListGap`) holds
  `OrganizationProfileSections(user.toProfileInfo(state.averageRating, state.reviewCount), isOwner = true)`. Loading,
  error and `SnackbarMessageEffect(state.error)` stay. Delete `OrganizationSummaryCard`, `CompactAccountDetailRow`,
  `TeamMembersCard` and `MemberRow`.
- [ ] **Step 3: Form order.** Keep each field as it is today (component, icon, keyboard, error, `clearLabel`s), but
  in the view's order: Organization name, Description; Street address, City, State and ZIP, Opening and closing
  hours, Pickup instructions (grocery); Contact person (grocery and NGO), Email, Phone. The row gaps use
  `CardPadding`. Cancel, Save and the trailing spacer go.
- [ ] **Step 4: Email note.** While `editEmail.trim()` differs from `user.email` ignoring case, a line under the email
  field: `Info` icon (`DetailIconSize`) and `msg_email_change_note`, `labelSmall` `onSurfaceVariant`.
- [ ] **Step 5: Save.** `BottomActionBar` with a column (`ListGap`) of `FixFieldsLine(count,
  R.plurals.form_fix_fields_save)` and `ClearChainButton(action_save_changes, icon = Save, loading =
  isSavingProfile)`, enabled throughout. `count` is the number of non-null `edit*Error` fields. A press sends
  `SaveProfile`; validation is synchronous, so right after it the screen reads the errors and brings the first
  marked field, in form order, into view.
- [ ] **Step 6: Leaving the form.** One `back` lambda for the title row and the `BackHandler(isEditing)`: nothing
  while `isSavingProfile`; with unsaved edits, `ConfirmDialog(isDestructive = true)` with
  `dialog_discard_changes_title`, `dialog_discard_account_message`, `action_discard`, `action_keep_editing`, whose
  Discard sends `CancelEdit`; without, `CancelEdit`. Not editing, Back is `onNavigateBack`. "Unsaved edits" is a
  private `ProfileState.hasUnsavedEdits(): Boolean` comparing every `edit*` field with what `startEdit` fills it
  from `user` (the hours split on `" - "`, `null` as `""`) **(Review Focus 3)**.
- [ ] **Step 7: Snackbars and literals.** The collector calls `launchSnackbar`; remove `AccountDetailScreen` from the
  `TODO.md` entry. No dp or alpha literal remains in the file.
- [ ] **Step 8: Strings.** Add `title_edit_account_details`, `msg_email_change_note`,
  `dialog_discard_account_message`. Expect these to become unused: `label_invite_team_member`, `label_coming_soon`.
  `section_team_members` and `label_contact_badge` are still used by the public profile until Task 7.
- [ ] **Step 9: `CLAUDE.md`.** *System bars*: move Account details to the `StatusBar` list. *Bottom action bars*:
  add Account details' edit form. *Submitting a form*: add Account details' edit form.
- [ ] **Step 10: Commit.** Subject: `Show account details as others see them, and edit them with a bar to save`.

### Task 7: The public profile

**Files:**
- Modify: `K/presentation/publicprofile/PublicProfileScreen.kt`
- Delete: `K/presentation/components/ProfileSummaryCard.kt`
- Modify: both strings files, `TODO.md`

**Interfaces:**
- Consumes: `PublicProfileData.toProfileInfo`, `OrganizationProfileSections` (Task 3).

- [ ] **Step 1: Frame.** `containerColor = MaterialTheme.colorScheme.background`; title `title_organization_profile`
  (reworded). Loading, error and pull to refresh stay. The route, its `orgId` argument and `onNavigateToListingDetail`
  don't change, so every way in still works **(Review Focus 5)**.
- [ ] **Step 2: Content.** The scrolling column (`ScreenPadding`, `ListGap`) holds
  `OrganizationProfileSections(profile.toProfileInfo(), isOwner = false)`, then, for a grocery with listings,
  `SectionCard(label_more_from_store)` with today's `LazyRow` of `ListingCard`s, `SimilarCardWidth` wide and `ListGap`
  apart. Delete `PublicProfileHeader`, `ProfileStatsGrid`, `StatCell`, `ContactInformationSection` and
  `ContactLinkRow`.
- [ ] **Step 3: Snackbars and literals.** The collector calls `launchSnackbar`; remove `PublicProfileScreen` from the
  `TODO.md` entry, and the entry's *Shared* line if it's now empty. No dp, colour or alpha literal remains.
- [ ] **Step 4: Clean up.** Delete `ProfileSummaryCard.kt` (no callers left; check). Expect these to become unused:
  `profile_stat_joined_since`, `profile_stat_orders_processed`, `profile_stat_food_distributed`,
  `profile_stat_meals_saved`, `profile_detail_no_reviews`, `section_team_members`, `label_contact_badge`,
  `cd_edit_profile`.
- [ ] **Step 5: Commit.** Subject: `Show another organization's page with its pickup instructions and impact`.

## Strings

Every key this plan adds or rewords. Plurals list `one` / `other` in English; Vietnamese has only `other`.

| Key | English | Vietnamese |
|---|---|---|
| `profile_menu_account_subtitle` | What other organizations see | Những gì các tổ chức khác thấy |
| `profile_menu_analytics_subtitle` | Your pickups and impact | Lượt lấy hàng và tác động của bạn |
| `profile_menu_settings_subtitle` | Theme, language and notifications | Giao diện, ngôn ngữ và thông báo |
| `profile_menu_delete_subtitle` | Close it for good | Đóng tài khoản vĩnh viễn |
| `label_change_password` (reworded) | Change password | Đổi mật khẩu |
| `label_delete_account` (reworded) | Delete account | Xóa tài khoản |
| `title_logout_confirm` | Log out? | Đăng xuất? |
| `msg_logout_confirm` (reworded) | You'll need your email and password to sign in again. | Bạn sẽ cần email và mật khẩu để đăng nhập lại. |
| `title_delete_account_confirm` | Delete your account? | Xóa tài khoản của bạn? |
| `msg_delete_account_warning` (reworded) | This can't be undone. | Thao tác này không thể hoàn tác. |
| `delete_effect_listings` | Your listings are removed. | Tin đăng của bạn bị gỡ. |
| `delete_effect_ngo_requests_rejected` | Open requests from NGOs are rejected. | Các yêu cầu đang mở từ các tổ chức bị từ chối. |
| `delete_effect_requests_cancelled` | Your open pickup requests are cancelled, and their food goes back on offer. | Các yêu cầu lấy hàng đang mở của bạn bị hủy, và thực phẩm được mở lại cho các tổ chức khác. |
| `delete_effect_sign_in` | You can't sign in again. Completed pickups stay on record. | Bạn không thể đăng nhập lại. Các lượt lấy hàng đã hoàn tất vẫn được lưu lại. |
| `label_confirm_password` (reworded) | Enter your password to confirm | Nhập mật khẩu để xác nhận |
| `error_incorrect_password` | Incorrect password | Mật khẩu không đúng |
| `label_current_password` (reworded) | Current password | Mật khẩu hiện tại |
| `label_new_password` (reworded) | New password | Mật khẩu mới |
| `label_confirm_new_password` (reworded) | Confirm new password | Xác nhận mật khẩu mới |
| `password_rule_length` | At least 8 characters | Ít nhất 8 ký tự |
| `password_rule_case` | An uppercase and a lowercase letter | Có chữ in hoa và chữ thường |
| `password_rule_number` | A number | Có ít nhất một số |
| `password_rule_met` | Met | Đã đạt |
| `password_rule_not_met` | Not met | Chưa đạt |
| `error_password_rules` | Meet all three rules | Đáp ứng cả ba yêu cầu |
| `error_current_password_incorrect` | Current password is incorrect | Mật khẩu hiện tại không đúng |
| `form_fix_fields_change_password` (plurals) | Fix %d field to change your password / Fix %d fields to change your password | Sửa %d mục để đổi mật khẩu |
| `dialog_discard_password_message` | Your new password won't be saved. | Mật khẩu mới sẽ không được lưu. |
| `snack_password_changed` (reworded) | Password changed | Đã đổi mật khẩu |
| `title_edit_account_details` | Edit account details | Sửa chi tiết tài khoản |
| `msg_email_change_note` | You'll need to confirm the new address before you can sign in with it. | Bạn cần xác nhận địa chỉ mới trước khi đăng nhập bằng địa chỉ đó. |
| `dialog_discard_account_message` | Your edits to your account details won't be saved. | Những thay đổi trong chi tiết tài khoản sẽ không được lưu. |
| `profile_joined` | Joined %1$s | Tham gia %1$s |
| `profile_contact_person` | %1$s · contact person | %1$s · người liên hệ |
| `profile_rating_summary` (plurals, reworded) | %1$s · %2$d review / %1$s · %2$d reviews | %1$s · %2$d đánh giá |
| `cd_rating_summary` (plurals) | Rated %1$s from %2$d review / Rated %1$s from %2$d reviews | Được đánh giá %1$s từ %2$d lượt |
| `profile_no_reviews` | No reviews yet | Chưa có đánh giá |
| `section_location_hours` (reworded) | Location and hours | Địa điểm và giờ hoạt động |
| `label_pending_review_badge` (reworded) | Pending review | Đang xem xét |
| `title_organization_profile` (reworded) | Organization profile | Hồ sơ tổ chức |
| `profile_impact_pickups` (plurals) | pickup completed / pickups completed | lượt lấy hàng hoàn tất |
| `profile_impact_food_given` | food given | thực phẩm đã trao |
| `profile_impact_food_distributed` | food distributed | thực phẩm đã phân phối |
| `profile_impact_meals` (plurals) | meal / meals | bữa ăn |
| `profile_impact_none` | No completed pickups yet | Chưa có lượt lấy hàng nào hoàn tất |
