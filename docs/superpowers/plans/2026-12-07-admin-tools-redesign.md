# Admin Tools Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild the admin's Verify and History tabs on the design system. Verify becomes a queue of short rows that
open a review screen, where the admin approves or rejects one organization at a time. History lists requests with the
shared request card, grouped so that what an admin might act on comes first.

**Architecture:**
- **Data first** (Task 1): the admin's organization list carries seven more fields, so the review screen can show
  the contact person, hours, description, picture, full address and rejection reason.
- **Shared pieces** (Tasks 2–3): the organization page gains a review mode, and the photo viewer gains a name and
  tokens.
- **Verify** (Tasks 4–5): the review screen and its dialogs come first, sharing `VerificationQueueViewModel` through
  the Verify tab's back-stack entry. Then the queue moves to rows and sections, and bulk decisions go. Every commit
  leaves a way to approve and reject.
- **History** (Tasks 6–7): the request card gains the admin's view, then History moves onto it, in sections.
- Each task records its own `CLAUDE.md`, `TODO.md` and README changes. There is no separate docs task.

**Tech Stack:** Kotlin, Jetpack Compose with Material 3, Hilt, Navigation Compose, kotlinx.serialization; ASP.NET
Core 8 for Task 1's server half.

**Spec:** `docs/superpowers/specs/2026-12-07-admin-tools-redesign-design.md`.
- The approved mockups are in `docs/superpowers/specs/2026-12-07-admin-tools-redesign/`. Where a mockup and the
  spec differ, the spec wins.
- The spec's *Strings* tables hold the exact English and Vietnamese for every key this plan adds or rewords.

**Path shorthand:**
- `K/` is `Mobile/app/src/main/java/com/clearchain/app/`.
- `R/` is `Mobile/app/src/main/res/`.
- `B/` is `Backend/ClearChain.API/`.
- "Both strings files" are `R/values/strings.xml` and `R/values-vi/strings.xml`.

**Not in this plan:** tests, builds, lint, screenshots and reviews. The repo has no automated tests, and the user
asked for these steps to be left out. When the result is tried on a device: approving and rejecting write to the
live database and notify the organization, so use a test organization only.

## Global Constraints

- **Beyond the UI, only what the spec allows:**

  | Task | Allowed change |
  |---|---|
  | 1 | `OrganizationData` and `AdminOrganizationDto` gain `ContactPerson`, `Hours`, `Description`, `ProfilePictureUrl`, `VerificationNotes`, `State` and `ZipCode`; `AdminController` builds `OrganizationData` in one helper |
  | 4 | `VerificationQueueViewModel` gains the `decided` flow and names the organization in its success messages |
  | 5 | `VerificationQueueViewModel`, `VerificationQueueState` and `VerificationQueueEvent` lose bulk selection; the new-sign-up snackbar translates the type |

  `TransactionsViewModel`, `TransactionsState`, `TransactionsEvent`, every other ViewModel and every other DTO stay
  as they are. No database change.
- **Decisions.** No path approves without the six-item checklist, and no path rejects with a blank reason.
- **No literals.** When a task is done, the composables it owns contain no dp, colour or alpha literals.
  - Map each value to an existing token by meaning: the spacing tokens (`ListGap`, `IconGap`, `LabelGap`,
    `CardPadding`, `ScreenHPadding`, `ScreenPadding`), `CardAvatarSize`, `ShapeMedium`, `BorderWidth`,
    `MaterialTheme.colorScheme.*`, `StatusColors.*`.
  - Where none fits, add one to `K/ui/theme/` whose KDoc ends "no design-system token yet". Each task names the new
    tokens it adds.
- **No red outside errors.** Sections, waiting lines and dispute lines never take `colorScheme.error` or
  `StatusColors.Rejected`. The Reject button keeps `error`, and a rejected organization's reason card and badge keep
  the Rejected status pair.
- **Strings.**
  - Every new or reworded string goes in both strings files, exactly as the spec's *Strings* tables give it.
  - Counts use `<plurals>`. Vietnamese has only `other`.
  - Delete a key a task leaves unused only after a repo-wide search confirms nothing else uses it.
- **Screen readers.** A row or card is one control, named by what it opens. A checkbox or radio row is one control
  with its label. Decorative icons and chevrons are silent.
- **Snackbars** go through `launchSnackbar`, and a collector never waits for one.
- **Comments** follow `CLAUDE.md`: KDoc on declarations, `// ── Title ───` dividers padded to column 80, and no
  change-log comments.

## Review Focus

These are the conditions most likely to break for a real user, and no step tests them. Each owning task names its
line again.

1. **The list reloads under an open review** (Task 4): a new sign-up's SignalR event reloads `organizations` while a
   dialog is open. The dialog and the call stay on the reviewed organization (`showChecklistForId` and
   `showRejectDialogForId` are compared with the screen's `orgId`), and the page doesn't jump to another one.
2. **The close event during the transition** (Tasks 4–5): only the review screen collects `decided`. The queue's
   collector handles `ShowSnackbar` alone, so a decision never pops the Verify tab.
3. **A failed decision** (Task 4): the server refuses or the network drops. The review stays open, the error shows
   in its own snackbar host, and the bar's buttons come back.
4. **200% text in Vietnamese on 720×1280** (Tasks 4–7): both dialogs scroll to every item with their buttons in
   view; queue rows, History's card heads and section headings wrap without clipping; the bar's buttons stack.
5. **Missing data on the review** (Task 4): no document, a PDF with no app to open it, a blank contact person or
   phone ("Not set"), and an organization the list no longer holds.

---

### Task 1: More of each organization for the admin

**Files:**
- Modify: `B/DTOs/Admin/OrganizationListResponse.cs`
- Modify: `B/Controllers/AdminController.cs` (`GetAllOrganizations`, `SetVerification`)
- Modify: `K/data/remote/dto/AdminDto.kt` (`AdminOrganizationDto`, `AdminOrganizationDto.toDomain()`)
- Modify: `TODO.md` (line numbers into `AdminController.cs`)

**Interfaces:**
- Produces: `Organization` values from `adminApi.getAllOrganizations()` with `contactPerson`, `hours`,
  `description`, `profilePictureUrl`, `verificationNotes`, `state` and `zipCode` filled from the server. Every later
  Verify task reads them.

- [ ] **Step 1: Add seven properties to `OrganizationData`**

  `public string? ContactPerson`, `Hours`, `Description`, `ProfilePictureUrl`, `VerificationNotes`, `State`,
  `ZipCode`, each `{ get; set; }` with no initializer, after `DocumentMimeType`.

- [ ] **Step 2: Build `OrganizationData` in one helper**

  Add `private static OrganizationData ToOrganizationData(Organization organization)` to `AdminController`, with an
  XML `<summary>`. It fills today's fields as both call sites do (`Phone ?? ""`, `Address ?? ""`,
  `Location ?? ""`, `VerificationStatus ?? "pending"`, `CreatedAt.ToString("o")`) and the seven new ones as stored.
  `GetAllOrganizations` maps with it, and `SetVerification` returns `Data = ToOrganizationData(organization)`.

- [ ] **Step 3: Receive the fields in the app**

  `AdminOrganizationDto` gains `contactPerson`, `hours`, `description`, `profilePictureUrl`, `verificationNotes`,
  `state` and `zipCode`, each `String? = null`, after `longitude`. `toDomain()` passes all seven to `Organization`
  instead of `hours = null, profilePictureUrl = null`.

- [ ] **Step 4: Update `TODO.md`'s links into `AdminController.cs`**

  The entries *Live stats updates overwrite…* (`#L130`), *Admin screens wait for pickup events…* (`#L77`) and *Drop
  the statistics fields…* (`#L301`, `#L368`) link to lines that move. Point each at its method's new line.

- [ ] **Step 5: Commit**

  ```bash
  git add Backend/ClearChain.API/DTOs/Admin/OrganizationListResponse.cs Backend/ClearChain.API/Controllers/AdminController.cs Mobile/app/src/main/java/com/clearchain/app/data/remote/dto/AdminDto.kt TODO.md
  git commit -m "Send admins each organization's contact, hours, picture and rejection reason"
  ```

### Task 2: The organization page's review mode

**Files:**
- Modify: `K/presentation/components/OrganizationProfile.kt` (`OrganizationProfileSections`,
  `OrganizationHeaderCard`, `LocationSection`)

**Interfaces:**
- Produces:
  `OrganizationProfileSections(info: OrganizationProfileInfo, isOwner: Boolean, modifier: Modifier = Modifier, forReview: Boolean = false, afterHeader: @Composable () -> Unit = {})`

  Account details and the public profile keep calling it with two or three arguments and look and read the same.

- [ ] **Step 1: Add `forReview` and `afterHeader`**

  - `afterHeader` is drawn right after the header card, inside the same column, so its sections sit `ListGap`
    apart like the rest.
  - With `forReview`, the header card leaves out `RatingLine`, and `LocationSection` leaves out the
    pickup-instructions row. Pass the flag down as a parameter of each.
  - Extend the KDoc: the admin's review uses `isOwner = true` so blanks read "Not set", and `forReview` drops what
    the admin's data doesn't carry or the review doesn't need.

- [ ] **Step 2: Commit**

  ```bash
  git add Mobile/app/src/main/java/com/clearchain/app/presentation/components/OrganizationProfile.kt
  git commit -m "Let the organization page leave out what a review doesn't need"
  ```

### Task 3: The photo viewer's name and tokens

**Files:**
- Modify: `K/presentation/components/FullPhotoDialog.kt`
- Modify: `K/ui/theme/Color.kt`, `K/ui/theme/Alpha.kt`, `K/ui/theme/Dimens.kt`

**Interfaces:**
- Produces:
  `FullPhotoDialog(photoUrl: String, onDismiss: () -> Unit, contentDescription: String? = null)`. Null reads
  `proof_photo`, so the listing and inventory callers are unchanged.
- New tokens, each with "no design-system token yet":
  - `PhotoViewerBackground = Color.Black` and `PhotoViewerContent = Color.White` in `Color.kt`, the viewer's
    colours in both themes
  - `Alpha.PhotoViewerHint = 0.7f`
  - `PhotoViewerCloseIconSize = 32.dp` in `Dimens.kt`

- [ ] **Step 1: Add the tokens and use them**

  The background, the close icon's tint and size, and the hint's colour take the new tokens. Both `16.dp` paddings
  become `ScreenHPadding`. The image's `contentDescription` is the parameter, or `proof_photo` when it's null. Add
  KDoc to `FullPhotoDialog`: a full-screen photo on black with pinch-to-zoom, named by `contentDescription`.

- [ ] **Step 2: Commit**

  ```bash
  git add Mobile/app/src/main/java/com/clearchain/app/presentation/components/FullPhotoDialog.kt Mobile/app/src/main/java/com/clearchain/app/ui/theme/Color.kt Mobile/app/src/main/java/com/clearchain/app/ui/theme/Alpha.kt Mobile/app/src/main/java/com/clearchain/app/ui/theme/Dimens.kt
  git commit -m "Name the full-screen photo and draw it from tokens"
  ```

### Task 4: The review screen and its dialogs

The spec's *The review screen*, *The approve dialog* and *The reject dialog*. After this task the queue still
draws its old cards, but they use the new dialogs. Task 5 points the queue at this screen.

**Files:**
- Create: `K/presentation/admin/verification/VerificationReviewScreen.kt`
- Create: `K/presentation/admin/verification/VerificationDialogs.kt`
- Modify: `K/presentation/admin/verification/VerificationQueueViewModel.kt` (`approveOrganization`,
  `rejectOrganization`, the new `decided` flow)
- Modify: `K/presentation/admin/verification/VerificationQueueScreen.kt` (its two dialog calls; the private
  `ApprovalChecklistDialog` and `RejectOrgDialog` go)
- Modify: `K/presentation/navigation/Screen.kt`, `K/presentation/navigation/NavGraph.kt`
- Modify: `K/ui/theme/Dimens.kt`
- Modify: both strings files
- Modify: `CLAUDE.md` (*System bars*)

**Interfaces:**
- Consumes: Task 1's fields on `Organization`; Task 2's `OrganizationProfileSections(…, forReview, afterHeader)`;
  Task 3's `FullPhotoDialog(…, contentDescription)`.
- Produces:
  - `Screen.VerificationReview`, route `"admin/verification/review/{orgId}"`, with
    `fun createRoute(orgId: String) = "admin/verification/review/$orgId"`
  - `VerificationReviewScreen(orgId: String, viewModel: VerificationQueueViewModel, onNavigateBack: () -> Unit)`
  - `VerificationQueueViewModel.decided: Flow<String>`: one message per successful decision, naming the
    organization
  - `ApproveOrganizationDialog(orgName: String, checkedItems: Set<Int>, checklistComplete: Boolean, isSubmitting: Boolean, onToggle: (Int) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit)`
  - `RejectOrganizationDialog(orgName: String, reason: String, isSubmitting: Boolean, onReasonChange: (String) -> Unit, onSelectTemplate: (String) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit)`
  - token `DocumentPreviewHeight = 200.dp` ("no design-system token yet")

- [ ] **Step 1: Add the strings**

  From the spec's *Verify* table: `verify_review_title`, `verify_org_gone`, `verify_reason_given`,
  `verify_document_title`, `verify_document_pdf`, `verify_no_document`, `cd_open_document_of`, `cd_document_of`,
  `error_no_pdf_app`, `verify_approve`, `verify_approve_title`, `verify_reject_title`, `verify_reject_message`,
  `verify_reject_other`, `snack_org_approved_named`, `snack_org_rejected_named`, and the new value of
  `verification_confirm_items`. Also `action_open`: "Open" / "Mở", for the PDF row's button (the spec names the
  button but its table has no key; nothing in the app says "Open" today).

- [ ] **Step 2: Tell the review screen when a decision succeeds**

  - Add `private val _decided = Channel<String>()` and `val decided: Flow<String> = _decided.receiveAsFlow()`, with
    KDoc: only the review screen collects it, so the queue screen can't act on it.
  - On success, `approveOrganization` sends `snack_org_approved_named` and `rejectOrganization`
    `snack_org_rejected_named` to `_decided`, formatted with the organization's name from `organizations` (looked
    up by the id before the call). They no longer send `snack_org_approved` / `snack_org_rejected` as a
    `ShowSnackbar`. Everything else, including failures, the reload and resetting `isProcessing`, is unchanged.

- [ ] **Step 3: Write the two dialogs in `VerificationDialogs.kt`**

  Both are `ConfirmDialog`s whose `content` column scrolls (`verticalScroll`), with `confirmLoading = isSubmitting`,
  per the spec:
  - **`ApproveOrganizationDialog`:** icon Checklist, title `verify_approve_title` with `orgName`, message
    `verification_confirm_items`, confirm `verify_approve` enabled by `checklistComplete`. The six `verify_check_*`
    items are rows, each `Modifier.toggleable(value, role = Role.Checkbox, enabled = !isSubmitting)` around a
    `Checkbox(checked, onCheckedChange = null)` and the wrapping label, at least `MinTouchTarget` tall.
  - **`RejectOrganizationDialog`:** `isDestructive`, icon Cancel, title `verify_reject_title`, message
    `verify_reject_message`, both with `orgName`, confirm `reject` enabled while `reason.isNotBlank()`. A
    `Modifier.selectableGroup()` column holds the six `reject_template_*` `RadioOptionRow`s and `verify_reject_other`.
    - `otherChosen` is `rememberSaveable` state. A template row is selected when `!otherChosen && reason == template`,
      and choosing it sets `otherChosen = false` and calls `onSelectTemplate(template)`.
    - Choosing "Another reason" sets `otherChosen = true` and calls `onReasonChange("")`. Under the rows a
      `ClearChainTextField` appears (label `label_rejection_reason`, placeholder `hint_rejection_reason`, `minLines`
      2, `maxLines` 4, `singleLine = false`), which takes focus through a `FocusRequester` and is brought into view.
  - KDoc on both.

- [ ] **Step 4: Point the queue's dialogs at the new file**

  `VerificationQueueScreen` calls `ApproveOrganizationDialog` and `RejectOrganizationDialog`, passing the name of
  the organization whose id is in `showChecklistForId` / `showRejectDialogForId`. Delete `ApprovalChecklistDialog`
  and `RejectOrgDialog`.

  Until Task 5, the queue's old cards still decide, and `_decided` has no buffer, so a send nobody collects would
  hang with `isProcessing` on. So the queue also collects `viewModel.decided` for now and shows each message with
  `launchSnackbar`. Task 5 removes this collector.

- [ ] **Step 5: Write `VerificationReviewScreen`**

  - **Frame.** `Scaffold(contentWindowInsets = KeyboardOrNavigationBar, snackbarHost = { ClearChainSnackbarHost(…) }, bottomBar = { … })`
    per `BottomActionBar`'s KDoc. A `ScreenTitleRow` titled `verify_review_title` with `onNavigateBack` and
    `backEnabled = !state.isProcessing`, then the content, scrolling, inset by `ScreenPadding`.
  - **Which organization.** `state.organizations.firstOrNull { it.id == orgId }`. When it's null: `LoadingState` while
    `state.isLoading`, else `EmptyState(icon = Icons.Default.Business, title = verify_org_gone, actionLabel = stringResource(R.string.back), onAction = onNavigateBack)`.
  - **Content.** `OrganizationProfileSections(info = org.toProfileInfo(0.0, 0), isOwner = true, forReview = true, afterHeader = { … })`.
    `afterHeader` holds:
    - for a `REJECTED` organization with non-blank `verificationNotes`: a `Surface(shape = ShapeMedium, color = StatusColors.RejectedBg, contentColor = StatusColors.RejectedOnBg)`
      with `CardPadding`, holding `verify_reason_given` in `labelMedium` SemiBold over the reason in `bodySmall`.
    - the document card, a private `VerificationDocumentCard` in a `SectionCard(verify_document_title)`:
      - **image:** an `AsyncImage` `fillMaxWidth`, `DocumentPreviewHeight` tall, `ContentScale.Crop`, clipped to
        `ShapeMedium`, silent to screen readers, inside a click target with `onClickLabel = cd_open_document_of`
        that opens `FullPhotoDialog(contentDescription = cd_document_of)`.
      - **PDF** (`documentMimeType` contains "pdf", or the URL ends ".pdf", ignoring case): a row with the
        PictureAsPdf icon, `verify_document_pdf` and a `ClearChainOutlinedButton` labelled `action_open` whose
        `contentDescription` is `cd_open_document_of`. It starts
        `Intent(Intent.ACTION_VIEW, url.toUri())`; on `ActivityNotFoundException` it shows `error_no_pdf_app` with
        `launchSnackbar`.
      - **none:** `verify_no_document` in `bodySmall` `onSurfaceVariant`.
  - **The bar**, only while `org.verificationStatus == PENDING`: `BottomActionBar { EqualOrStackedRow(Modifier.fillMaxWidth()) { … } }`
    with Reject (`ClearChainOutlinedButton`, Close icon, `contentColor = colorScheme.error`, `fillMaxWidth = true`)
    calling `ShowRejectDialog(orgId)`, and Approve (`ClearChainButton`, Check icon, `verify_approve`) calling
    `ShowChecklist(orgId)`. Both are off while `isProcessing`.
  - **Dialogs.** `ApproveOrganizationDialog` while `state.showChecklistForId == orgId`, and
    `RejectOrganizationDialog` while `state.showRejectDialogForId == orgId`, wired to the existing events.
  - **Events.** One `LaunchedEffect` collects `viewModel.uiEvent` and shows `ShowSnackbar` through
    `launchSnackbar`. Another collects `viewModel.decided`: `onNavigateBack()`, then `LandingMessages.post(message)`.
  - `BlockBackWhile(state.isProcessing)`.
  - KDoc on the screen.

- [ ] **Step 6: Register the route**

  - Add `Screen.VerificationReview` to `Screen.kt` beside `Verification`.
  - In `NavGraph`, `destination(route = Screen.VerificationReview.route, insets = SystemBarInsets.StatusBar, arguments = listOf(navArgument("orgId") { type = NavType.StringType }))`.
    Its content hides the tab bar (`onShowBottomBar(false, null)`), takes
    `val parent = remember(entry) { navController.getBackStackEntry(Screen.Verification.route) }`, and calls
    `VerificationReviewScreen(orgId, viewModel = hiltViewModel(parent), onNavigateBack = { navController.navigateUp() })`.
    No deep link.

- [ ] **Step 7: Remove the strings this task leaves unused**

  After a repo-wide search: `snack_org_approved`, `snack_org_rejected`, `verification_checklist_title`,
  `verification_approve_org`, `verification_reject_org`, `verification_select_reason`, from both strings files.

- [ ] **Step 8: Update `CLAUDE.md`**

  In *System bars*, add the organization review to the `StatusBar` list ("…, Account details, Change password and
  the admin's organization review").

- [ ] **Step 9: Commit**

  ```bash
  git add Mobile/app/src/main/java/com/clearchain/app/presentation/admin/verification Mobile/app/src/main/java/com/clearchain/app/presentation/navigation Mobile/app/src/main/java/com/clearchain/app/ui/theme/Dimens.kt Mobile/app/src/main/res/values/strings.xml Mobile/app/src/main/res/values-vi/strings.xml CLAUDE.md
  git commit -m "Review an organization on its own screen, with its document and a bar to decide"
  ```

### Task 5: The queue

The spec's *The queue (Verify tab)*, and the bulk decisions going.

**Files:**
- Create: `K/presentation/admin/verification/OrganizationRow.kt`
- Create: `K/presentation/admin/verification/VerificationSections.kt`
- Modify: `K/presentation/admin/verification/VerificationQueueScreen.kt` (most of it)
- Modify: `K/presentation/admin/verification/VerificationQueueViewModel.kt`, `VerificationQueueState.kt`,
  `VerificationQueueEvent.kt`
- Modify: `K/presentation/navigation/NavGraph.kt` (Verify's callback)
- Modify: `K/presentation/components/SelectionCircleButton.kt`, if its clickable unnamed mode is left unused
- Modify: both strings files
- Modify: `CLAUDE.md`, `TODO.md`, `D:\ClearChain-screens\before\README.md` (outside the repo, not committed)

**Interfaces:**
- Consumes: Task 4's `Screen.VerificationReview.createRoute(orgId)`.
- Produces:
  - `VerificationQueueScreen(onOpenReview: (String) -> Unit, viewModel: VerificationQueueViewModel = hiltViewModel())`
  - `OrganizationRow(organization: Organization, onOpen: () -> Unit, modifier: Modifier = Modifier)`
  - `enum class VerificationSection(@StringRes val label: Int, val icon: ImageVector) { WAITING, APPROVED, REJECTED }`
    and `fun LazyListScope.verificationSectionItems(organizations: List<Organization>, row: @Composable (Organization) -> Unit)`

- [ ] **Step 1: Add the strings**

  From the spec's *Verify* table: `verify_status_approved`, `verify_section_waiting`, `verify_row_signed_up`,
  `cd_open_review`, `verify_empty_title`, `verify_empty_subtitle`, `filters_show_organizations` (plural),
  `snack_new_signup`, and the new value of `empty_no_org_category`.

- [ ] **Step 2: Remove bulk selection from the ViewModel, state and events**

  - Events: `ToggleBatchMode`, `ToggleOrgSelection`, `SelectAllVisible`, `ClearSelection`, `BatchApprove`,
    `BatchReject`, with their branches in `onEvent` and `isLockedWhileBusy`.
  - State: `isBatchMode`, `selectedOrgIds`, `batchOperation`, `allSelected`, and `VerificationBatchOperation`.
  - ViewModel: `batchApprove`, `batchReject`, and the `BulkResult` import.
  - The new-registration snackbar sends `snack_new_signup` with `notification.name` and the type through
    `role_grocery` or `role_ngo` (matched on `notification.type` ignoring case; any other value as sent).

- [ ] **Step 3: Write `OrganizationRow`**

  Per the spec's *A row*, after `ListingRow`: a `ClearChainCard(onClick = onOpen, onClickLabel = cd_open_review)`
  holding a `Row` padded by `CardPadding` (`CardPadding` apart, centred):
  - `AvatarImage(imageUrl = profilePictureUrl, name, size = CardAvatarSize)`, silent;
  - a column: the name in `titleSmall` Bold, up to two lines, ellipsized; then one wrapping line in `bodySmall`
    `onSurfaceVariant` joining with " · " the type (`role_grocery` / `role_ngo`), the city (`location`, when not
    blank) and, for a pending organization, `verify_row_signed_up` with `DateTimeUtils.formatDate(createdAt)`;
  - a `ChevronRight` in `onSurfaceVariant` at `Alpha.Chevron`, silent.
  - KDoc.

- [ ] **Step 4: Write the sections in `VerificationSections.kt`**

  `VerificationSection` maps `WAITING` → `verify_section_waiting`, PendingActions, `StatusColors.Pending`;
  `APPROVED` → `verify_status_approved`, Verified, `StatusColors.Available`; `REJECTED` → `status_rejected`, Block,
  `onSurfaceVariant`. `verificationSectionItems` groups by `verificationStatus` in that order, skips empty sections,
  keeps each section's order, and emits a `ListSectionHeading(…, countLabel = R.plurals.n_organizations)` item
  (key `"section_${name}"`) then one row item per organization (key: its id), as `requestSectionItems` does. KDoc.

- [ ] **Step 5: Rebuild `VerificationQueueScreen`**

  - **Removed:** the `Scaffold`'s `bottomBar`, `BackHandler`, the batch `countText` and `leadingContent`,
    `OrganizationCard` with its `FullPhotoDialog` and long-press, the two dialogs and their state reads, Task 4's
    interim `decided` collector (from now on only the review screen collects it), and `onNavigateToPublicProfile`
    (now `onOpenReview`).
  - **Chips:** the Approved chip's label is `verify_status_approved`.
  - **List:** a `LazyColumn` (`contentPadding = ScreenPadding`, `spacedBy(ListGap)`, no trailing spacer) with
    `verificationSectionItems(state.filteredOrgs) { OrganizationRow(it, onOpen = { onOpenReview(it.id) }) }`.
  - **`ListAreaState`, in this order:**
    1. `Loading` while `isLoading` and `organizations` is empty;
    2. `Empty(Business, empty_no_organizations, empty_no_organizations_subtitle)` when `organizations` is empty;
    3. `Empty(TaskAlt, verify_empty_title, verify_empty_subtitle)` when `selectedStatus == "PENDING"`,
       `searchQuery` is blank, `filterOrgType` is null and `pendingOrgs` is empty;
    4. `Empty(FilterAlt, empty_no_org_category, empty_try_filters)` when `filteredOrgs` is empty;
    5. `Content`.
  - **Filter sheet:** the title row is the `FlowRow` from `ManageRequestsScreen`'s sheet; the type chips say
    `filter_all`, `role_grocery`, `role_ngo` in a `FlowRow` spaced `ListGap`; the apply button says
    `filters_show_organizations` over `filteredOrgs.size`.
  - **Events:** the collector shows `ShowSnackbar` through `launchSnackbar` and ignores everything else.
  - **Tokens:** no literals remain (`8.dp`, `16.dp`, `14.dp`, `0.3f`, `0.15f`, `RoundedCornerShape(6.dp)`,
    `BrandGreen` all go).

- [ ] **Step 6: Open the review from Verify**

  In `NavGraph`, Verify's destination passes
  `onOpenReview = { orgId -> navController.navigate(Screen.VerificationReview.createRoute(orgId)) }`.

- [ ] **Step 7: Retire `SelectionCircleButton`'s unnamed clickable mode, if unused**

  Search for callers that pass an `onCheckedChange` without a `name`. If none remain, make the clickable mode
  require `name` (a non-null `name` whenever `onCheckedChange` is non-null, enforced by the signature or a
  `require`), and drop "as on Verify and Inventory" from the KDoc. If any remain, leave the mode and only drop
  "Verify" from the KDoc.

- [ ] **Step 8: Remove the strings this task leaves unused**

  After a repo-wide search: `action_approve_all_batch`, `action_reject_all_batch`, `snack_n_orgs_approved`,
  `snack_n_orgs_rejected`, `snack_new_registration`, `label_view_document`, `empty_no_org_category_subtitle`, from
  both strings files.

- [ ] **Step 9: Update the docs**

  - **`CLAUDE.md`:**
    - *Selecting rows*: drop "Verify still uses the unnamed clickable circle".
    - Add a **Verify** bullet under *Shell pieces*: the queue's sections (Waiting for review, Approved, Rejected)
      of `OrganizationRow`s; each row opens the review screen, which shares `VerificationQueueViewModel` through the
      Verify entry and holds the document, the organization page in review mode and the Reject/Approve bar;
      approving takes the six-item checklist and rejecting a reason, one organization at a time; a decision closes
      the review through `decided` and lands its message on the queue.
  - **`TODO.md`:**
    - Remove `VerificationQueueScreen` from *Snackbars hold up the next event*.
    - Add under *Deferred cleanups*: **A resubmission erases the rejection reason**
      (`OrganizationService.ResubmitIfRejected` clears `VerificationNotes`, so the admin can't compare a resubmitted
      organization with what was asked; keeping it needs a column for the last reason), and **CSV share-sheet titles
      are English** (every export passes a literal `chooserTitle` such as "Share Organizations CSV"; move them to
      both strings files).
  - **`D:\ClearChain-screens\before\README.md`** (outside the repo): in finding 2, replace "Only the "… selected"
    count on Verify is still English." with a note that Verify no longer selects, on `ui/admin`.

- [ ] **Step 10: Commit**

  ```bash
  git add Mobile/app/src/main/java/com/clearchain/app/presentation/admin/verification Mobile/app/src/main/java/com/clearchain/app/presentation/navigation/NavGraph.kt Mobile/app/src/main/java/com/clearchain/app/presentation/components/SelectionCircleButton.kt Mobile/app/src/main/res/values/strings.xml Mobile/app/src/main/res/values-vi/strings.xml CLAUDE.md TODO.md
  git commit -m "List organizations to verify in sections that open a review, one decision at a time"
  ```

### Task 6: The request card's admin view

The spec's *The card* under *History*.

**Files:**
- Modify: `K/presentation/components/RequestCard.kt`
- Modify: both strings files

**Interfaces:**
- Produces: `RequestCard(…, pendingAction: RequestAction? = null, waitingDays: Int? = null)`. With
  `viewer = OrganizationType.ADMIN` it draws the admin's view; `waitingDays` is only read then. The grocery's and
  NGO's cards are unchanged.

- [ ] **Step 1: Add the strings**

  `label_to_party`, `cd_from_to`, `history_dispute_open`, `history_dispute_resolved`, `history_dispute_dismissed`,
  from the spec's *History* table.

- [ ] **Step 2: Draw the admin's view**

  When `viewer == ADMIN`:
  - **Head:** the grocery's avatar (`groceryProfilePictureUrl`, `groceryLabel()`), then a column with the grocery's
    name (`titleMedium` Bold, two lines max) over `label_to_party` with `ngoLabel()` (`bodySmall`
    `onSurfaceVariant`, two lines max). The column is `clearAndSetSemantics { contentDescription = cd_from_to(grocery, ngo) }`.
    The status badge stays at the end.
  - **Waiting line:** for every request that isn't finished, the hourglass row with `status.headline`, plus
    `" · " + duration_days(waitingDays)` when `waitingDays` isn't null. The grocery's and NGO's rule
    (`waitsOnOtherSide`) is unchanged.
  - **Dispute line**, when `disputeStatus` isn't null: a `CompactDetailRow` with ReportProblem in `onSurfaceVariant`:
    `open` → `history_dispute_open`; `resolved_ngo` and `resolved_grocery` → `history_dispute_resolved`;
    `dismissed` → `history_dispute_dismissed`; anything else shows no line.
  - No location row, no actions.
  - Update the KDoc: the card serves the grocery, the NGO and the admin.

- [ ] **Step 3: Commit**

  ```bash
  git add Mobile/app/src/main/java/com/clearchain/app/presentation/components/RequestCard.kt Mobile/app/src/main/res/values/strings.xml Mobile/app/src/main/res/values-vi/strings.xml
  git commit -m "Show an admin who a request runs between, how long it has waited and its dispute"
  ```

### Task 7: History

The spec's *History (History tab)*.

**Files:**
- Modify: `K/presentation/admin/transactions/TransactionsScreen.kt`
- Modify: `K/presentation/components/RequestSections.kt`
- Modify: both strings files
- Modify: `CLAUDE.md`, `TODO.md`

**Interfaces:**
- Consumes: Task 6's `RequestCard(…, waitingDays)`.
- Produces: `enum class AdminRequestSection(@StringRes val label: Int, val icon: ImageVector) { OPEN_DISPUTES, WAITING_LONG, UNDER_WAY, FINISHED }`
  and `fun LazyListScope.adminRequestSectionItems(requests: List<PickupRequest>, waitingLongIds: Set<String>, card: @Composable (PickupRequest) -> Unit)`
  in `RequestSections.kt`.

- [ ] **Step 1: Add and reword the strings**

  From the spec's *History* table: `history_section_disputes`, `history_section_waiting_long`,
  `history_section_under_way`, and the new values of `search_transactions_placeholder`, `admin_transactions_empty`,
  `transactions_empty_subtitle`, `empty_no_transactions_filter`, `snack_no_transactions_export`,
  `error_load_transactions` and `error_refresh_transactions`.

- [ ] **Step 2: Add the admin's sections to `RequestSections.kt`**

  A request's section is the first that matches: `disputeStatus == "open"` → `OPEN_DISPUTES`; id in
  `waitingLongIds` → `WAITING_LONG`; not finished → `UNDER_WAY`; else `FINISHED`. Labels, icons and tints:
  `history_section_disputes`, ReportProblem, `StatusColors.Pending`; `history_section_waiting_long`, HourglassTop,
  `StatusColors.Pending`; `history_section_under_way`, LocalShipping, `StatusColors.Ready`;
  `request_section_finished`, History, `onSurfaceVariant`. `adminRequestSectionItems` emits headings and cards as
  `requestSectionItems` does, with `n_requests` and keys prefixed `"admin_section_"`. Reword `sectionOf`'s KDoc,
  which says an admin gets the grocery's sections.

- [ ] **Step 3: Rebuild `TransactionsScreen`**

  - **Chips:** add `CANCELLED` (`status_cancelled`) and `REJECTED` (`status_rejected`) after Completed.
  - **Count:** `ResultsCountAndSort` counts with `R.plurals.n_requests`.
  - **List:** a `LazyColumn` (`ScreenPadding`, `spacedBy(ListGap)`, no trailing spacer) with
    `adminRequestSectionItems(state.filteredTransactions, state.flaggedIds) { request -> RequestCard(request, viewer = OrganizationType.ADMIN, onOpen = { onNavigateToRequestDetail(request.id) }, waitingDays = …) }`.
    `waitingDays` is non-null only for ids in `flaggedIds`: whole days from `LocalDate.parse(createdAt.take(10))` to
    `LocalDate.now()`, the arithmetic `TransactionsViewModel.computeFlaggedIds` uses, in a private helper.
  - **Removed:** `TransactionCard` and its imports.
  - **Filter sheet:** the title row is the same `FlowRow`; the apply button says `filters_show_requests` over
    `filteredTransactions.size`; the chip rows space by `ListGap`.
  - **Events:** the collector shows `ShowSnackbar` through `launchSnackbar`.
  - **Tokens:** no literals remain.

- [ ] **Step 4: Remove the strings this task leaves unused**

  After a repo-wide search: `label_overdue`, `label_org_transfer`, `n_transactions`, from both strings files.

- [ ] **Step 5: Update the docs**

  - **`CLAUDE.md`**, *Request cards*: add that an admin's card (History) names both parties ("Walmart, to
    AmericanRedCross", read "From Walmart to AmericanRedCross"), always shows who an active request waits on, adds
    the days once it's waited over 3, shows a dispute's status, and has no actions; History groups requests into
    Open disputes, Waiting over 3 days, Under way and Finished (`adminRequestSectionItems`).
  - **`TODO.md`:** remove `TransactionsScreen` from *Snackbars hold up the next event*. With both admin screens
    gone, the entry's **Admin** line goes. Check that *Admin screens wait for pickup events…* still points at the
    right lines of `TransactionsViewModel.kt`.

- [ ] **Step 6: Commit**

  ```bash
  git add Mobile/app/src/main/java/com/clearchain/app/presentation/admin/transactions/TransactionsScreen.kt Mobile/app/src/main/java/com/clearchain/app/presentation/components/RequestSections.kt Mobile/app/src/main/res/values/strings.xml Mobile/app/src/main/res/values-vi/strings.xml CLAUDE.md TODO.md
  git commit -m "List History's requests on the shared card, disputes and long waits first"
  ```
