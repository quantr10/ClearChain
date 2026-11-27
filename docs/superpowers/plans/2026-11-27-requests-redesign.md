# Requests Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild the screens around a pickup request (both request lists, request details for all three roles, the
rating dialog and the report form), and fix findings 2, 5, 6 and 22.

**Architecture:**
- **Each task is one screen or one shared component.** A component task also makes the swaps its call sites need, so
  the app keeps compiling. A screen can take several tasks: request details takes eight, one per piece, and each
  leaves a working screen.
- **App-wide pieces come first** (Tasks 1–2): ViewModel text in the chosen language (finding 6), and server times in
  the phone's time zone.
- **Shared components** (Tasks 3–12): the status text, the list section heading, request sections, the card's click
  label, the request card, a title-less section card, rating stars, a radio row, the fix-fields line, and the dispute
  reason label.
- **Screens** (Tasks 13–23): the two lists, one word on listing details, then request details: the split, the status
  card, the Pickup/Parties/Items cards, the frame, the bottom bar, the rating, the report form and the admin's
  dispute card.
- A task records its own `CLAUDE.md` and `TODO.md` changes; there's no separate docs task.

**Tech Stack:** Kotlin, Jetpack Compose with Material 3, Navigation Compose, Hilt, Coil, `java.time`. `minSdk` 26.

**Spec:** `docs/superpowers/specs/2026-11-27-requests-redesign-design.md`. The approved mockups are in
`docs/superpowers/specs/2026-11-27-requests-redesign/`. Where they differ, the spec wins; its opening lists the known
differences.

**Path shorthand:** `K/` is `Mobile/app/src/main/java/com/clearchain/app/`, and `R/` is `Mobile/app/src/main/res/`.
"Both strings files" are `R/values/strings.xml` and `R/values-vi/strings.xml`. Line numbers are from the start of the
branch; earlier tasks move them.

**Not in this plan:**
- **Tests, builds, lint, screenshots and reviews.** The repo has no automated tests, and the user asked for these
  steps to be left out. The spec's *Verification* section lists the checks for later.
- **The design-system artifact update** (the proposed `rating-star` token). It's published separately, with the
  user's OK.

## Global Constraints

- **UI only.** No change to any ViewModel, `*State`, `*Event`, use case, repository, API or DTO, except:
  - Task 1: `ClearChainApplication`, `LocaleUtils`, `MainActivity.attachBaseContext`, and `SettingsStore`'s language
    key made public
  - Task 2: `DateTimeUtils`
  - Task 16: `RequestDetailViewModel` and `RequestDetailState` move to their own files, unchanged
  - Task 19: `RequestDetailViewModel.loadRequest` loads messages only for the request's two parties; `NavGraph`
    gives `RequestDetail` `SystemBarInsets.StatusBar`
  - Task 20: `RequestDetailViewModel.runAction`'s fallback message becomes a string resource
  - Task 21: `RequestDetailViewModel` and `RequestDetailState` lose the automatic rating dialog
- **No literals.** When a task is done, the composables it owns contain no dp, colour or alpha literals. Those are
  both list screens, everything in `K/presentation/shared/requestdetail/`, `RequestCard.kt`, and the components
  Tasks 3–12 create or change. Every other line a task changes follows the same rule.
  - **Existing tokens:**
    - spacing and borders: 1dp `BorderWidth`, 3dp `BadgeVPadding`, 4dp `LabelGap`, 6dp `IconGap`, 8dp `ListGap` /
      `ControlPadding` / `ScreenVPadding`, 12dp `CardPadding`, 16dp `ScreenHPadding`, 24dp `HeaderPadding`,
      `ScreenPadding`
    - sizes: 12dp `BadgeIconSize`, 14dp `DetailIconSize`, 18dp `ControlIconSize`, 20dp `TitleIconSize`, 24dp
      `ActionIconButtonSize`, 32dp `ControlHeight`, 40dp `HeaderAvatarSize`, 48dp `ThumbnailSize` / `IconTileSize` /
      `MinTouchTarget`
    - elevation: 2dp `SectionElevation`
    - shapes: `ThumbnailShape`, `CardShape`, `ButtonShape`, `ShapeMedium`
    - colours and alphas: `StatusColors.*`, `ExpiryColors.Soon`, `Alpha.Disabled`, `Alpha.Placeholder`
  - **New tokens** are named in their task. Each gets a KDoc naming its design-system token in backticks, or saying
    there is none yet.
- **Strings.**
  - The exact text of every key a task names is in the task or in the spec's tables.
  - Every new or changed string goes in both strings files. Counts use `<plurals>`; Vietnamese has only `other`.
  - A key a task leaves unused is deleted from both files, after a repo-wide search confirms nothing else uses it.
    Each task names the keys to expect.
  - Sentence case.
  - **Vietnamese terms:**
    - "chấp nhận" for approving a request; "duyệt" stays for an admin approving an organization
    - "báo cáo" / "sự cố" on the NGO's side of a dispute, "tranh chấp" on the admin's side
    - "niêm yết" for a listing
- **Heights.** Controls use `heightIn(min = …)`, never a fixed height.
- **The viewer** is the signed-in `OrganizationType` (`GROCERY`, `NGO`, `ADMIN`). No new enum.
- **Every screen** works in light and dark, in English and Vietnamese (about 30% longer), at 360×640dp, and at font
  scale 2.0.
- **Screen-reader labels** say what the control does. A picture inside a control that already names itself is silent.
- **Snackbars** on the three request screens go through `launchSnackbar`.
- **Code style.**
  - Star imports, no trailing commas, KDoc on every new declaration.
  - `// ── Title ───` dividers padded to column 80, in sentence case.
  - LF, 4-space indents, lines under 120 columns, no change-log comments.
- **Commits.** Each task ends with one commit on `ui/requests`: a sentence-case imperative subject, a short body, and
  ```
  Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
  ```

## Review Focus

There are no test steps, so each line below is written as a requirement inside the task that owns the code, marked
**(Review Focus N)**.

1. **Font scale 2.0 in Vietnamese at 360dp.** Nothing clips:
   - the status headline and the step labels wrap, with the four discs still in a line (Task 17)
   - section headings wrap (Task 4)
   - a card's long name wraps beside its badge, and two-button rows stack (Tasks 7, 20)
   - radio labels wrap (Task 10)
   - the title row keeps its icon while the title wraps (Task 19)
   - the report bar's fix line and button wrap (Task 22)
   - the rating dialog's five stars still fit (Task 21)
2. **Odd request data.** None of these crashes, prints "null" or leaves an empty row (Tasks 3, 7, 12, 18):
   - a request made before carts (`items` empty)
   - a Completed request with neither pickup timestamp
   - a blank party name
   - a grocery profile with no address or phone, or no `distanceKm`
   - a null or blank `listingExpiryDate`
   - a dispute whose reason isn't a known key
   - an unparseable timestamp
3. **Rotation mid-flow.** These survive (Tasks 20–22):
   - the report form's reason, description and photo, and its open discard question
   - the rating dialog's chosen stars and comment
   - an open Cancel request dialog
4. **Double taps and in-flight calls.** One approve, reject, mark-ready, cancel, confirm, rating or report per press.
   Back waits while a call runs (Tasks 7, 20–22).
5. **Time strings.** Each of these shows the right local date and time, or comes back as it is, and a plain date never
   moves to another day (Task 2):
   - a `Z` instant, also with seven fraction digits ("…:00.1234567Z", .NET's "o")
   - an offset (`+07:00`)
   - an offset-less date-time
   - a plain `yyyy-MM-dd`
   - garbage

---

## App-wide pieces

### Task 1: The app's language for ViewModels (finding 6)

**Files:**
- Modify: `K/util/LocaleUtils.kt`, `K/ClearChainApplication.kt`, `K/MainActivity.kt:64-70`
- Modify: `K/data/local/SettingsStore.kt` (make `SYNC_KEY_LANGUAGE` public)
- Modify: `CLAUDE.md` (*Strings*)

**Interfaces:**
- Produces: `fun LocaleUtils.storedLanguage(context: Context): String`, which reads `SettingsStore.SYNC_PREFS` /
  `SYNC_KEY_LANGUAGE`, defaulting to `SettingsStore.LANG_EN`.

- [ ] **Step 1: One reader.** Add `storedLanguage`; `MainActivity.attachBaseContext` calls it instead of reading the
  preference itself.
- [ ] **Step 2: The Application follows it.**
  - `ClearChainApplication` overrides `getResources()`. It returns the `Resources` of
    `createConfigurationContext(config)` for `storedLanguage(this)`, where `config` is a copy of the base
    configuration with that locale set.
  - Cache the result in a `@Volatile` pair of language and `Resources`, rebuilt only when the stored language
    differs.
  - Before the base context is attached, return `super.getResources()`.
  - Don't call `Locale.setDefault` here; `MainActivity` still does.
- [ ] **Step 3: A switch at runtime.** Confirm that Settings writes the sync preference before `languageApplied`
  fires; `MainActivity` relies on the same order. Then the first `context.getString` after the Activity is recreated
  resolves in the new language, with no process restart. Text already held in a state keeps its language until that
  state reloads.
- [ ] **Step 4: `CLAUDE.md`.** Under *Strings*: `ClearChainApplication` resolves resources in the language chosen in
  Settings, so a ViewModel's `context.getString` through `@ApplicationContext` is translated.
- [ ] **Step 5: Commit.** Subject: `Translate ViewModel messages into the chosen language`.

### Task 2: Server times in the phone's time zone

**Files:**
- Modify: `K/util/DateTimeUtils.kt`
- Modify: `CLAUDE.md` (*Form pieces*, **Dates**)

**Interfaces:**
- Produces: the same public functions, same signatures: `formatDate(isoDate: String): String`,
  `formatTime(isoDate: String): String`, `formatDateTime(isoDate: String): String` (deleted in Task 17), and
  `getTimeAgo(context: Context, isoDate: String): String`.

- [ ] **Step 1: One parser.** A private `toLocal(isoDate: String): ZonedDateTime?` that tries, in this order:
  - `Instant.parse`
  - `OffsetDateTime.parse`
  - `LocalDateTime.parse` taken as UTC

  This is the order `NotificationDto.toEpochMillis` uses. The result is `.atZone(ZoneId.systemDefault())`, or null
  when nothing parses **(Review Focus 5)**.
- [ ] **Step 2: `formatDate`.**
  - A 10-character string that `LocalDate.parse` accepts formats as today, with no time zone.
  - A date-time formats the local date of `toLocal`.
  - Anything else comes back as it is.
- [ ] **Step 3: `formatTime`** writes `HH:mm` of `toLocal` (24-hour). `formatDateTime` uses the same time.
- [ ] **Step 4: `getTimeAgo`** measures from `toLocal`'s instant to now. A future instant (clock skew) counts as "just
  now". `SimpleDateFormat` and the `hh:mm a` patterns go.
- [ ] **Step 5: `CLAUDE.md`.** In **Dates**: server times are UTC instants, shown in the phone's time zone in 24-hour
  time; plain dates have no time zone.
- [ ] **Step 6: Commit.** Subject: `Show server times in the phone's time zone`.

## Shared components

### Task 3: The status text (finding 5)

**Files:**
- Create: `K/presentation/components/RequestStatusText.kt`
- Modify: both strings files, `CLAUDE.md` (*Shell pieces*, a **Request status** item)

**Interfaces:**
- Consumes: Task 2.
- Produces:
  ```kotlin
  /** A request's headline and the line under it, as one viewer should read them. */
  data class RequestStatusText(val headline: String, val line: String)

  @Composable
  fun requestStatusText(request: PickupRequest, viewer: OrganizationType): RequestStatusText

  /** Completed, Cancelled or Rejected. */
  val PickupRequestStatus.isFinished: Boolean

  /** Waits on the side that isn't [viewer]: the grocery's Ready, the NGO's Pending and Approved; never for ADMIN. */
  fun PickupRequest.waitsOnOtherSide(viewer: OrganizationType): Boolean
  ```
- Produces strings:

  | Key | English | Vietnamese |
  |---|---|---|
  | `request_headline_wait_approve` | Waiting for %1$s to approve it | Đang chờ %1$s chấp nhận |
  | `request_headline_you_approve` | Waiting for you to approve it | Đang chờ bạn chấp nhận |
  | `request_headline_wait_prepare` | Waiting for %1$s to prepare it | Đang chờ %1$s chuẩn bị |
  | `request_headline_you_prepare` | Waiting for you to prepare it | Đang chờ bạn chuẩn bị |
  | `request_headline_wait_pickup` | Waiting for %1$s to pick it up | Đang chờ %1$s đến nhận |
  | `request_headline_you_pickup` | Waiting for you to pick it up | Đang chờ bạn đến nhận |
  | `request_headline_picked_up` | Picked up | Đã nhận hàng |
  | `request_headline_picked_up_by` | Picked up by %1$s | %1$s đã nhận hàng |
  | `request_headline_cancelled` | Cancelled | Đã hủy |
  | `request_headline_rejected` | Rejected | Đã từ chối |
  | `request_headline_rejected_by` | Rejected by %1$s | %1$s đã từ chối |
  | `request_line_requested_at` | Requested %1$s at %2$s | Đã yêu cầu %1$s lúc %2$s |
  | `request_line_requested` | Requested %1$s | Đã yêu cầu %1$s |
  | `request_line_picked_up_at` | Picked up %1$s at %2$s | Đã nhận hàng %1$s lúc %2$s |

- [ ] **Step 1: Strings.**
- [ ] **Step 2: The headline.** It follows the spec's table under *The status text*. "{grocery}" is
  `request.groceryName` and "{ngo}" is `request.ngoName`; a blank name falls back to `label_grocery_party` or
  `label_ngo_party` **(Review Focus 2)**.
- [ ] **Step 3: The line.**
  - Pending: `request_line_requested_at` with `formatDate`/`formatTime(createdAt)`.
  - Approved and Ready: `label_pickup_on_at` with `formatDate(pickupDate)` and `pickupTime`.
  - Completed: `request_line_picked_up_at` from `confirmedReceivedAt ?: markedPickedUpAt`. With neither, the Approved
    line **(Review Focus 2)**.
  - Cancelled and Rejected: `request_line_requested` with `formatDate(createdAt)`.
- [ ] **Step 4: `CLAUDE.md`.** A **Request status** item:
  - `requestStatusText` gives a request's headline and line for a viewer, and both the request card and request
    details use it.
  - Its two rules: "Waiting for {who} to {step} it" while someone has to act; the outcome, plus "by {party}" when the
    other party caused it, once finished.
- [ ] **Step 5: Commit.** Subject: `Word a request's status for whoever is looking`.

### Task 4: List section heading

**Files:**
- Create: `K/presentation/components/ListSectionHeading.kt`
- Modify: `K/presentation/grocery/mylistings/MyListingsScreen.kt:429-475` (`SectionHeading` and its caller)
- Modify: `CLAUDE.md` (*Shell pieces*, a **List sections** item)

**Interfaces:**
- Produces:
  ```kotlin
  @Composable
  fun ListSectionHeading(
      icon: ImageVector,
      iconTint: Color,
      label: String,
      count: Int,
      @PluralsRes countLabel: Int,
      modifier: Modifier = Modifier,
      action: (@Composable () -> Unit)? = null
  )
  ```

- [ ] **Step 1: Move it.** Today's `SectionHeading` body becomes `ListSectionHeading`. `action` sits at the end of the
  `FlowRow`, wrapping below when it doesn't fit **(Review Focus 1)**. The heading part reads as one heading named
  "{label}, {countLabel(count)}".
- [ ] **Step 2: My listings** calls it with its section's icon, tint, `n_listings`, and for Reserved its
  `action_view_requests` text button as `action`. It looks and reads as before.
- [ ] **Step 3: `CLAUDE.md`.** One line: a sectioned list heads each section with `ListSectionHeading`.
- [ ] **Step 4: Commit.** Subject: `Share the list section heading`.

### Task 5: Request sections

**Files:**
- Create: `K/presentation/components/RequestSections.kt`
- Modify: both strings files

**Interfaces:**
- Consumes: Task 3 (`isFinished`), Task 4.
- Produces:
  ```kotlin
  enum class RequestSection { NEEDS_ACTION, WAITING_FOR_PICKUP, READY_TO_PICK_UP, WAITING_FOR_GROCERY, FINISHED }

  /** [requests] grouped into [viewer]'s sections, in section order, each keeping the list's order. */
  fun requestSections(
      requests: List<PickupRequest>,
      viewer: OrganizationType
  ): List<Pair<RequestSection, List<PickupRequest>>>

  /** Each non-empty section as a [ListSectionHeading] item, then one [card] item per request (key: its id). */
  fun LazyListScope.requestSectionItems(
      requests: List<PickupRequest>,
      viewer: OrganizationType,
      card: @Composable (PickupRequest) -> Unit
  )
  ```
- Produces strings:

  | Key | English | Vietnamese |
  |---|---|---|
  | `request_section_needs_action` | Needs your action | Cần bạn xử lý |
  | `request_section_waiting_for_pickup` | Waiting for pickup | Đang chờ lấy hàng |
  | `request_section_ready_to_pick_up` | Ready to pick up | Sẵn sàng để nhận |
  | `request_section_waiting_for_grocery` | Waiting for the grocery | Đang chờ cửa hàng |
  | `request_section_finished` | Finished | Đã kết thúc |

- [ ] **Step 1: Strings.**
- [ ] **Step 2: Sections.** Use the spec's table under *Request lists*.
  - Grocery: `NEEDS_ACTION` (Pending, Approved; `PendingActions`, `StatusColors.Pending`), `WAITING_FOR_PICKUP`
    (Ready; `HourglassTop`, `StatusColors.Ready`), `FINISHED`.
  - NGO: `READY_TO_PICK_UP` (Ready; `Inventory2`, `StatusColors.Ready`), `WAITING_FOR_GROCERY` (Pending, Approved;
    `HourglassTop`, `StatusColors.Pending`), `FINISHED`.
  - `FINISHED` covers Completed, Cancelled and Rejected (`History`, `onSurfaceVariant`).
  - `ADMIN` isn't a list viewer; for it, `requestSections` uses the grocery's sections.
- [ ] **Step 3: Items.** `requestSectionItems` emits each section as a heading item keyed
  `"section_${section.name}"` (`ListSectionHeading` with `n_requests`), then its cards keyed by request id.
- [ ] **Step 4: Commit.** Subject: `Group requests by whose turn it is`.

### Task 6: A click label on `ClearChainCard`

**Files:**
- Modify: `K/presentation/components/ClearChainCard.kt`

**Interfaces:**
- Produces: `ClearChainCard` gains `onClickLabel: String? = null`, right after `onClick`.

- [ ] **Step 1: The label.** When `onClick` and `onClickLabel` are both set, the card's click action is announced
  with `onClickLabel`. Callers that don't pass it don't change.
- [ ] **Step 2: Commit.** Subject: `Let a clickable card say what it opens`.

### Task 7: The request card

**Files:**
- Modify: `K/presentation/components/RequestCard.kt`
- Modify: `K/presentation/grocery/managerequests/ManageRequestsScreen.kt:134-146` and
  `K/presentation/ngo/myrequests/MyRequestsScreen.kt:187-195, 308-331` (call sites only)
- Check: `K/presentation/admin/transactions/TransactionsScreen.kt:294, 318`
- Modify: `K/ui/theme/Dimens.kt`, both strings files, `CLAUDE.md` (*Shell pieces*, a **Request cards** item)

**Interfaces:**
- Consumes: Tasks 3, 6.
- Produces:
  ```kotlin
  @Composable
  fun RequestCard(
      request: PickupRequest,
      viewer: OrganizationType,
      onOpen: () -> Unit,
      modifier: Modifier = Modifier,
      onApprove: () -> Unit = {},
      onReject: () -> Unit = {},
      onMarkReady: () -> Unit = {},
      onCancel: () -> Unit = {},
      onConfirmPickup: () -> Unit = {},
      pendingAction: RequestAction? = null
  )

  @Composable fun ExpiryDetailRow(expiryDate: String?, muted: Boolean = false)
  @Composable fun RequestItemsPreview(request: PickupRequest, describeItems: Boolean = true)
  ```
  - `RequestViewMode` is deleted; `RequestAction` stays.
  - New tokens: `CardAvatarSize = 38.dp` and `ItemThumbnailSize = 44.dp` (both from the design system's RequestCard,
    no token there yet).
  - New string: `cd_open_request_details` ("Open request details" / "Mở chi tiết yêu cầu").
  - Changed strings: `action_mark_ready` → "Mark as ready"; `action_confirm_pickup_photo` → "Confirm pickup with
    photo".

- [ ] **Step 1: Tokens and strings.**
- [ ] **Step 2: Head and food.**
  - The head: `AvatarImage(size = CardAvatarSize)`, then the name in `titleMedium` Bold (up to two lines), then
    `PickupStatusBadge`. The name wraps beside the badge **(Review Focus 1)**.
  - A divider, then `RequestItemsPreview(request, describeItems = false)`, then one line of the items'
    `listingTitle`s joined with ", ", ellipsized. A request without items shows `request.listingTitle` and no
    thumbnails **(Review Focus 2)**.
  - `RequestItemsPreview` uses `ItemThumbnailSize` and `ThumbnailShape`, with its tiles `IconGap` apart. With
    `describeItems = false` its thumbnails are silent. History keeps the default.
- [ ] **Step 3: Rows.**
  - For the NGO: `GroceryLocationRow`, as today.
  - **An active request:**
    - `label_pickup_on_at`
    - `ExpiryDetailRow(listingExpiryDate)`, which shows nothing for a null or blank date
    - the handling notes
  - **A finished request (`isFinished`):** one `CompactDetailRow` with `requestStatusText(…).line`, its icon
    `TaskAlt` for Completed and `AutoMirrored.Filled.Send` otherwise.
  - `ExpiryDetailRow(muted = true)` draws in `onSurfaceVariant` whatever the date.
- [ ] **Step 4: Waiting line and actions.**
  - **The waiting line,** when `waitsOnOtherSide(viewer)`: an `HourglassTop` icon and the headline, in `labelSmall`
    SemiBold `onSurfaceVariant`.
  - **Grocery Pending:** an `EqualOrStackedRow` with Reject (outlined, `error`, `Close`) and Approve (`Check`,
    spinning while `APPROVE`).
  - **Grocery Approved:** Mark as ready, spinning while `MARK_READY`.
  - **NGO Pending:** Cancel request (outlined, `error`, `Cancel`) under the waiting line.
  - **NGO Ready:** `action_confirm_pickup_photo` (`PhotoCamera`).
  - **While `pendingAction != null`,** every button is disabled **(Review Focus 4)**.
  - **Reject and Cancel request** open today's dialogs, which spin and close through `DismissWhenFinished`. The dead
    "approve" and "ready" branches go.
  - `ADMIN` shows no actions and no waiting line; nothing passes it.
- [ ] **Step 5: Opening.** `ClearChainCard(onClick = onOpen, onClickLabel = cd_open_request_details)`.
- [ ] **Step 6: Call sites.**
  - The grocery's list passes `OrganizationType.GROCERY` and lambdas that close over `request.id`. Its `Box` wrapper
    and `Modifier.clickable` go.
  - My requests drops `RequestCardWithExtras` and its `Card(RoundedCornerShape(16.dp))`.

  The lists' layout changes in Tasks 13–14.
- [ ] **Step 7: Clean up.** Expect to delete `confirm_pickup_photo`, `waiting_for_confirm`,
  `note_waiting_grocery_prepare`, `dialog_approve_title`, `dialog_approve_message`, `dialog_ready_title` and
  `dialog_ready_message`. `label_submitted_on_at` stays, because History uses it.
- [ ] **Step 8: `CLAUDE.md`.** A **Request cards** item:
  - pickup first
  - one-line item names
  - a finished card shows one date
  - the waiting line in place of the coloured strips
  - actions by viewer and status
- [ ] **Step 9: Commit.** Subject: `Rebuild the request card around the next step`.

### Task 8: A section card with no title

**Files:**
- Modify: `K/presentation/components/SharedDetailComponents.kt` (`SectionCard`)

**Interfaces:**
- Produces: `SectionCard` leaves out its title row when `title` is blank. Its signature doesn't change.

- [ ] **Step 1: No title.** With a blank `title` and no `action`, the content starts at the card's top padding.
  `SectionCard`'s changed lines use `SectionElevation` and `IconGap`.
- [ ] **Step 2: Commit.** Subject: `Let a section card go without a title`.

### Task 9: Rating stars

**Files:**
- Create: `K/presentation/components/RatingStars.kt`
- Modify: `K/ui/theme/Color.kt`, `K/ui/theme/Dimens.kt`
- Modify: `K/presentation/components/ProfileSummaryCard.kt:133` (the token's other user)
- Modify: both strings files, `CLAUDE.md` (*Theme tokens*)

**Interfaces:**
- Produces:
  ```kotlin
  /** Five stars showing [rating], silent to screen readers: the caller names the rating. */
  @Composable
  fun RatingStars(rating: Int, starSize: Dp, modifier: Modifier = Modifier, emptyColor: Color = MaterialTheme.colorScheme.outline)

  /** Five star buttons, each MinTouchTarget and named "Rate N stars"; a tap calls [onRate] with its count. */
  @Composable
  fun RatingStarsInput(rating: Int, onRate: (stars: Int) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true)
  ```
  - New tokens:
    - `RatingStar = Color(0xFFFFC107)`, the same in both themes. Its KDoc: the design system has no token yet;
      `rating-star` is proposed.
    - `RatingStarSize = 32.dp`.
  - New plural `cd_rate_n_stars`: "Rate %d star" / "Rate %d stars"; Vietnamese "Đánh giá %d sao".

- [ ] **Step 1: Tokens and string.**
- [ ] **Step 2: `RatingStars`.**
  - A row of five icons `LabelGap` apart.
  - The first `rating` are `Star` in `RatingStar`; the rest are `StarBorder` in `emptyColor`.
  - The row is `clearAndSetSemantics {}`.
- [ ] **Step 3: `RatingStarsInput`.**
  - A centred row of five buttons, each `MinTouchTarget`, holding a `RatingStarSize` icon: filled in `RatingStar` up
    to `rating`, `StarBorder` in `outline` after it.
  - Each button is named `cd_rate_n_stars(n)`.
  - It's disabled (`Alpha.Disabled`) when `!enabled`.
- [ ] **Step 4: `ProfileSummaryCard`.** Its `Color(0xFFFFC107)` becomes `RatingStar`.
- [ ] **Step 5: `CLAUDE.md`.** Under *Theme tokens*: rating stars use `RatingStar`, through `RatingStars` and
  `RatingStarsInput`.
- [ ] **Step 6: Commit.** Subject: `Add rating stars built from a token`.

### Task 10: A radio row

**Files:**
- Create: `K/presentation/components/RadioOptionRow.kt`

**Interfaces:**
- Produces:
  ```kotlin
  /** One choice in a group the caller wraps in Modifier.selectableGroup(); the whole row selects it. */
  @Composable
  fun RadioOptionRow(
      label: String,
      selected: Boolean,
      onClick: () -> Unit,
      modifier: Modifier = Modifier,
      enabled: Boolean = true
  )
  ```

- [ ] **Step 1: Build it.**
  - The row is `selectable(selected, enabled, role = Role.RadioButton, onClick)` with `heightIn(min =
    MinTouchTarget)`.
  - It holds `RadioButton(selected, onClick = null, enabled)`, then the label in `bodySmall`, `ListGap` apart.
  - The label wraps **(Review Focus 1)** and is at `Alpha.Disabled` when `!enabled`.
- [ ] **Step 2: Commit.** Subject: `Add a radio row that selects as a whole`.

### Task 11: The fix-fields line, shared

**Files:**
- Create: `K/presentation/components/FixFieldsLine.kt`
- Modify: `K/presentation/grocery/listingform/ListingForm.kt:394` (remove it there) and its importers
- Modify: `CLAUDE.md` (*Form pieces*, **Submitting a form**)

**Interfaces:**
- Produces: `fun FixFieldsLine(count: Int, @PluralsRes text: Int, modifier: Modifier = Modifier)` in `components`,
  unchanged.

- [ ] **Step 1: Move it** with its KDoc; the listing form, Create and Edit import it from `components`.
- [ ] **Step 2: `CLAUDE.md`.** **Submitting a form** names `FixFieldsLine` as a shared component.
- [ ] **Step 3: Commit.** Subject: `Share the fix-fields line`.

### Task 12: The dispute reason label

**Files:**
- Modify: `K/presentation/dispute/DisputeComponents.kt`
- Modify (call sites): `K/presentation/admin/analytics/AdminAnalyticsScreen.kt:319`,
  `K/presentation/admin/analytics/AdminAnalyticsViewModel.kt:261`,
  `K/presentation/admin/dashboard/AdminDashboardViewModel.kt:82`,
  `K/presentation/shared/requestdetail/AdminDisputeSection.kt:83`
- Modify: `TODO.md`

**Interfaces:**
- Produces, in `NgoDisputeReason`'s companion:
  ```kotlin
  /** The reason's label, or [key] itself for a value saved before keys existed. */
  @Composable fun label(key: String): String
  fun label(context: Context, key: String): String
  ```

- [ ] **Step 1: The helper,** and the four call sites switch to it **(Review Focus 2)**.
- [ ] **Step 2: `TODO.md`.** Remove *Dispute reason labels* from *Minor*.
- [ ] **Step 3: Commit.** Subject: `Label dispute reasons in one place`.

## Screens

### Task 13: The grocery's Requests list

**Files:**
- Modify: `K/presentation/grocery/managerequests/ManageRequestsScreen.kt`
- Modify: both strings files, `TODO.md`

**Interfaces:**
- Consumes: Tasks 5, 7.
- Produces: plural `filters_show_requests` ("Show %d request" / "Show %d requests"; "Hiện %d yêu cầu").

- [ ] **Step 1: Strings.** Also the Vietnamese `snack_request_approved` → "Đã chấp nhận yêu cầu".
- [ ] **Step 2: Frame.**
  - The collector uses `launchSnackbar`.
  - The filter button is named `cd_open_filters` or `cd_open_filters_active`, and its badge gets
    `clearAndSetSemantics {}`.
  - The `LazyColumn` (`ScreenPadding`, `ListGap` apart) calls `requestSectionItems(state.filteredRequests, GROCERY)`
    with a `RequestCard` per request: `onOpen` → `onNavigateToRequestDetail(id)`, and the three actions send today's
    events.
  - The trailing `Spacer(16.dp)` goes.
- [ ] **Step 3: Filter sheet.**
  - The title row is a `FlowRow` (`ListGap`): `advanced_filters`, then Clear all.
  - The category section is titled `filter_category`.
  - The apply button says `filters_show_requests` with `state.filteredRequests.size`, and closes the sheet.
  - Literals become tokens.
  - Expect to delete `filter_listing_category`. `action_apply_filters` stays (other screens use it).
- [ ] **Step 4: `TODO.md`.** Remove `ManageRequestsScreen` from *Snackbars hold up the next event on other screens*.
- [ ] **Step 5: Commit.** Subject: `Group the grocery's requests by whose turn it is`.

### Task 14: The NGO's My requests

**Files:**
- Modify: `K/presentation/ngo/myrequests/MyRequestsScreen.kt`
- Modify: both strings files, `TODO.md`

**Interfaces:**
- Consumes: Tasks 5, 7, 13 (`filters_show_requests`).

- [ ] **Step 1: String.** The Vietnamese `snack_your_request_approved` → "Yêu cầu của bạn đã được chấp nhận!".
- [ ] **Step 2: Frame.** As Task 13, Step 2:
  - `launchSnackbar`
  - the filter button's name
  - `requestSectionItems(state.filteredRequests, NGO)` with `RequestCard`: `onCancel` → `CancelRequest(id)`, and
    `onConfirmPickup` → `showChecklistForId = id`
  - the checklist and photo picker flow stays as it is
- [ ] **Step 3: Upload error.**
  - When `state.uploadError != null`, the top of the screen shows a `ClearChainCard(containerColor = errorContainer,
    contentColor = onErrorContainer)`, inset `ScreenHPadding`.
  - It holds `uploadError` in `bodySmall`, wrapping, then an end-aligned `FlowRow`: Close (outlined) and, while
    `uploadAttempts < 3`, Retry (spinning while `isUploading`).
  - The bare button row goes.
- [ ] **Step 4: Filter sheet.** As Task 13, Step 3 (its title row, `filters_show_requests`).
- [ ] **Step 5: `TODO.md`.** Remove `MyRequestsScreen` from the snackbar entry.
- [ ] **Step 6: Commit.** Subject: `Group the NGO's requests by whose turn it is`.

### Task 15: Listing details, one word

**Files:**
- Modify: `R/values-vi/strings.xml` (`listing_reserved_info`, shown on the grocery's reserved listing)

- [ ] **Step 1: The word.** `listing_reserved_info` → "Một NGO đã đặt phần này. Bạn chấp nhận và hẹn giờ lấy trong Yêu
  cầu."
- [ ] **Step 2: Commit.** Subject: `Say chấp nhận for approving a request on listing details`.

### Task 16: Request details, split the file

**Files:**
- Create: `K/presentation/shared/requestdetail/RequestDetailState.kt`,
  `K/presentation/shared/requestdetail/RequestDetailViewModel.kt`
- Modify: `K/presentation/shared/requestdetail/RequestDetailScreen.kt:93-539`

**Interfaces:**
- Produces: `RequestDetailState` (with `PICKUP_CHECKLIST_SIZE`) and `RequestDetailViewModel` in their own files, same
  package, same names, same code.

- [ ] **Step 1: Move** the state section and `PICKUP_CHECKLIST_SIZE` to `RequestDetailState.kt`, and the ViewModel
  section to `RequestDetailViewModel.kt`. Move their imports too, and drop the ones the screen no longer needs. No
  other change.
- [ ] **Step 2: Commit.** Subject: `Move request details' ViewModel and state into their own files`.

### Task 17: Request details, the status card

**Files:**
- Create: `K/presentation/shared/requestdetail/RequestStatusCard.kt`
- Modify: `K/presentation/shared/requestdetail/RequestDetailScreen.kt` (`LifecycleTimeline` and its call)
- Modify: `K/ui/theme/Dimens.kt`, both strings files
- Modify: `K/util/DateTimeUtils.kt` and `CLAUDE.md` (**Dates**): `formatDateTime` goes once this task removes its last
  caller

**Interfaces:**
- Consumes: Tasks 3, 8.
- Produces:
  - `@Composable fun RequestStatusCard(request: PickupRequest, viewer: OrganizationType, modifier: Modifier = Modifier)`
  - New tokens: `StepDiscSize = 28.dp`, `StepIconSize = 16.dp` and `StepLineWidth = 2.dp` (no design-system tokens
    yet).
  - Strings:

    | Key | English | Vietnamese |
    |---|---|---|
    | `request_step_requested` | Requested | Đã gửi |
    | `request_step_approved` | Approved | Đã chấp nhận |
    | `request_step_ready` | Ready | Sẵn sàng |
    | `request_step_picked_up` | Picked up | Đã nhận |
    | `cd_request_step` | Step %1$d of %2$d: %3$s | Bước %1$d/%2$d: %3$s |

- [ ] **Step 1: Tokens and strings.**
- [ ] **Step 2: Text.** `SectionCard(title = "")`. Inside it: the headline in `titleMedium` SemiBold, wrapping, then
  the line in `bodySmall` `onSurfaceVariant`.
- [ ] **Step 3: Steps.** For every status but Cancelled and Rejected, a row of four equal-width columns, each holding
  a disc and its label:
  - **Steps and icons:** `AutoMirrored.Filled.Send`, `Check`, `Inventory2`, `TaskAlt`. Pending is step 1, Approved
    step 2, Ready step 3, Completed step 4.
  - **A reached disc:** `StepDiscSize`, `primary` fill, its icon (`StepIconSize`) in `onPrimary`.
  - **A disc not yet reached:** `surface` fill, a `BorderWidth` `outlineVariant` border, its icon in
    `onSurfaceVariant`.
  - **The lines:** drawn behind, at the discs' centre, `StepLineWidth` thick. `primary` up to the current step,
    `outlineVariant` after it.
  - **The labels:** `labelSmall`, centred; `onSurface` when reached, `onSurfaceVariant` otherwise, the current one
    Bold. They wrap; the discs stay top-aligned in a line **(Review Focus 1)**.
  - **Semantics:** the row is `clearAndSetSemantics { contentDescription = cd_request_step(n, 4, label) }`.
- [ ] **Step 4: Ended.** Cancelled and Rejected show no steps. A `StepDiscSize` disc in `StatusColors.RejectedBg`,
  with `Cancel` or `Block` in `RejectedOnBg`, sits before the headline, top-aligned.
- [ ] **Step 5: Swap it in.**
  - `RequestDetailContent` calls `RequestStatusCard(req, viewer)`, with `viewer` from `state.currentUserType`.
    Nothing shows until that's known.
  - Delete `LifecycleTimeline`.
  - Expect to delete `label_status_submitted`, `_approved`, `_ready`, `_completed`, `_cancelled` and `_rejected`, and
    `label_requested_on_at`, `label_approved_on`, `label_ready_pickup_by`, `label_completed_on_at`,
    `label_cancelled_on` and `label_rejected_on`.
  - Delete `DateTimeUtils.formatDateTime` (now unused) and its mention in `CLAUDE.md`'s **Dates**.
- [ ] **Step 6: Commit.** Subject: `Say where a request stands, for whoever is looking`.

### Task 18: Request details, the Pickup, Parties and Items cards

**Files:**
- Create: `K/presentation/shared/requestdetail/RequestPickupCard.kt` (Pickup and Parties),
  `K/presentation/shared/requestdetail/RequestItemsCard.kt`
- Modify: `K/presentation/shared/requestdetail/RequestDetailScreen.kt` (the party card, the request-info card, About
  Us, the items card, `RequestedItemRow`, `ZoomablePhoto`)
- Modify: `K/ui/theme/Dimens.kt`, both strings files

**Interfaces:**
- Consumes: Tasks 3, 7 (`CardAvatarSize`, `ExpiryDetailRow(muted)`), 17.
- Produces:
  ```kotlin
  @Composable
  fun RequestPickupCard(
      request: PickupRequest,
      viewer: OrganizationType,
      groceryProfile: PublicProfileData?,
      onOpenProfile: (orgId: String) -> Unit,
      modifier: Modifier = Modifier
  )

  @Composable
  fun RequestPartiesCard(request: PickupRequest, onOpenProfile: (orgId: String) -> Unit, modifier: Modifier = Modifier)

  @Composable
  fun RequestItemsCard(request: PickupRequest, modifier: Modifier = Modifier)
  ```
  - New token: `ProofPhotoHeight = 220.dp`.
  - Strings:

    | Key | English | Vietnamese |
    |---|---|---|
    | `request_pickup_title` | Pickup | Lấy hàng |
    | `request_parties_title` | Parties | Các bên |
    | `label_date_at_time` | %1$s at %2$s | %1$s lúc %2$s |
    | `label_km_away` | %1$.1f km away | Cách %1$.1f km |
    | `cd_call_named` | Call %1$s | Gọi %1$s |

  - Changed string: `label_grocery_party` → "Grocery store".

- [ ] **Step 1: Token and strings.**
- [ ] **Step 2: Pickup card.** `SectionCard(request_pickup_title)`.
  - **The other party, except for ADMIN:** a row whose parts are `IconGap` apart.
    - `AvatarImage(size = CardAvatarSize)`, silent.
    - A column holding the name in `titleSmall` SemiBold (wrapping) and `label_ngo_party` or `label_grocery_party`
      in `bodySmall` `onSurfaceVariant`.
    - `AutoMirrored.Filled.KeyboardArrowRight` in `onSurfaceVariant`, silent.
    - The row is `clickable(onClickLabel = cd_open_profile_of(name))` → `onOpenProfile(otherId)`.
  - **A divider** (`BorderWidth`, `outlineVariant`), then `CompactDetailRow`s in `onSurfaceVariant`, wrapping:
    - **When:** `AccessTime`, `label_date_at_time(formatDate(pickupDate), pickupTime)`.
    - **The NGO only, from `groceryProfile`:**
      - **Address:** `Place`, in `primary`. It's today's street + city + state + ZIP join, and the row is clickable
        with `action_get_directions` → `openInGoogleMaps(mapsQuery(…))`.
      - **Distance:** `NearMe`, `label_km_away(distanceKm)`.
      - **Phone:** `Phone`, in `primary`. Clickable with `cd_call_named(groceryName)` → `dialPhone`.

      Each row shows only when its value is there **(Review Focus 2)**.
    - **Notes:** `AutoMirrored.Filled.StickyNote2`, today's handling parts joined with " · ".
- [ ] **Step 3: Parties card.** `SectionCard(request_parties_title)` with today's two `PartyContactRow`s, NGO first,
  `ListGap` apart.
- [ ] **Step 4: Items card.**
  - `SectionCard(cart_requested_items, action = n_items count in labelSmall onSurfaceVariant)`.
  - **Each item:** a row with a silent `ProductThumbnail(ThumbnailSize)`; then a column with the title (`labelSmall`
    SemiBold, up to two lines) and `ExpiryDetailRow(item.listingExpiryDate, muted = request.status.isFinished)`;
    then the quantity chip.
  - **The quantity chip:** "2 kg" in `labelSmall` Bold `onPrimaryContainer`, on `primaryContainer`, shape
    `shapes.extraSmall`, padding `ControlPadding` × `LabelGap`.
  - **Dividers** go between rows.
  - **A request without items** gets one row from its own `listingTitle`, `requestedQuantity`, `listingUnit` and
    `listingExpiryDate`, with `ProductThumbnail(null)` **(Review Focus 2)**.
  - A blank unit shows the number alone.
- [ ] **Step 5: Swap them in.**
  - The party header card, the request-info card, About Us and the old items card are replaced by the three new
    cards in today's places. Task 19 sets the order.
  - The Description card stays.
  - `ZoomablePhoto` uses `ProofPhotoHeight` and `CardShape`.
  - Delete `RequestedItemRow`, the screen's own expiry computation and its `Color(0xFFE65100)`.
  - Expect to delete `label_request_information` and `section_about_us`. `label_expires_date` stays (the receipt PDF
    uses it).
- [ ] **Step 6: Commit.** Subject: `Gather who, when and where into one Pickup card`.

### Task 19: Request details, the frame and the section order

**Files:**
- Create: `K/presentation/shared/requestdetail/ChatSheet.kt`
- Modify: `K/presentation/shared/requestdetail/RequestDetailScreen.kt`
- Modify: `K/presentation/shared/requestdetail/RequestDetailViewModel.kt` (`loadRequest`)
- Modify: `K/presentation/navigation/NavGraph.kt:356-368` (this screen's route)
- Delete: `K/presentation/components/FabScaffold.kt` once this screen, its only user, stops using it
- Modify: `K/ui/theme/Dimens.kt`, `K/ui/theme/Shape.kt`, both strings files, `TODO.md`

**Interfaces:**
- Consumes: Tasks 17–18.
- Produces:
  ```kotlin
  @Composable
  fun ChatSheet(
      messages: List<MessageData>,
      currentUserId: String,
      messageInput: String,
      isSending: Boolean,
      isLoading: Boolean,
      onInputChanged: (String) -> Unit,
      onSend: () -> Unit,
      onDismiss: () -> Unit
  )
  ```
  - `RequestDetailScreen` holds `val detailsScroll = rememberScrollState()` and passes it to
    `RequestDetailContent(…, scrollState = detailsScroll)`. Task 22 relies on it surviving the report form.
  - Its `Scaffold` has an empty `bottomBar` slot for Task 20.
  - New tokens: `ChatMaxHeight = 320.dp`, `ChatBubbleMaxWidth = 280.dp`, and in `Shape.kt` `ChatBubbleMineShape` /
    `ChatBubbleTheirsShape` (16dp corners with a 4dp corner at the top end or start). No design-system tokens yet.
  - Strings `cd_messages_with` ("Messages with %1$s" / "Tin nhắn với %1$s") and `cd_share_receipt` ("Share receipt" /
    "Chia sẻ biên lai").

- [ ] **Step 1: Messages only for the parties.** In `loadRequest`, call `loadMessages(requestId)` only when the
  signed-in organization's id equals `req.ngoId` or `req.groceryId`. When the state doesn't hold the id yet, read it
  from `getCurrentUserUseCase()` the way `userType` is read.
- [ ] **Step 2: Route and frame.**
  - The route gets `insets = SystemBarInsets.StatusBar`.
  - The screen uses `Scaffold(containerColor = background, contentWindowInsets = KeyboardOrNavigationBar,
    snackbarHost = { ClearChainSnackbarHost(…) }, bottomBar = { })`, with content padded by the scaffold's padding.
  - The collector uses `launchSnackbar`.
- [ ] **Step 3: Title row.** `ScreenTitleRow(title_request_details, actions = …)`, with at most one icon:
  - **Messages:** `ClearChainActionIconButton(AutoMirrored.Filled.Chat, cd_messages_with(other party))`, shown while
    `isChatVisible`. It opens the chat sheet and calls `loadMessages`.
  - **Share receipt:** `ClearChainActionIconButton(ReceiptLong, cd_share_receipt, loading = isGeneratingReceipt)` →
    `generateReceipt()`, on a completed request when `isMyRequest`.

  The title wraps while the icon stays **(Review Focus 1)**. The FAB and `FabScaffold` go.
- [ ] **Step 4: Chat sheet.** Move `ChatSection` and `ChatBubble` into `ChatSheet.kt` inside the
  `ModalBottomSheet`, content unchanged.
  - **Literals become tokens:** padding `ScreenHPadding` / `HeaderPadding`, `ListGap`, `ChatMaxHeight`,
    `ChatBubbleMaxWidth`, the bubble shapes, and `Alpha.Placeholder`.
  - **The input** uses `heightIn(min = ControlHeight)`.
  - **The send button** is a `ControlHeight` circle with a `MinTouchTarget` touch area
    (`minimumInteractiveComponentSize`). Its icon is `ControlIconSize` in `onPrimary`, and its spinner is `onPrimary`;
    `Color.White` goes.
  - **The title** uses `label_messages_section`.
- [ ] **Step 5: Section order.** `RequestDetailContent` lays out sections per the spec's *Section order* table, in a
  `verticalScroll(scrollState)` column (`ScreenPadding`, `ListGap` apart):
  - **NGO or grocery, active:** Status, Pickup, Items.
  - **Completed:**
    - NGO: Status, Rating, Items, Pickup, Report, Proof photo.
    - Grocery: Status, Rating from NGO, Items, Pickup, Proof photo.
  - **Cancelled or Rejected:** Status, Items, Pickup.
  - **ADMIN:** Status, Parties, Dispute, Rating from NGO (completed), Items, Pickup, Proof photo (completed).
  - **The Description card** follows Items when `listingDescription` is set.
  - Today's rating, dispute and action blocks sit in their new places until Tasks 20–23 replace them.
- [ ] **Step 6: Clean up.** Expect to delete `cd_download_receipt`. `ImageActionButton` stays (inventory detail uses
  it).
- [ ] **Step 7: `TODO.md`.** Remove `RequestDetailScreen` from the snackbar entry.
- [ ] **Step 8: Commit.** Subject: `Lay out request details by what each viewer needs`.

### Task 20: Request details, the bottom bar

**Files:**
- Create: `K/presentation/shared/requestdetail/RequestDetailBar.kt`
- Modify: `K/presentation/shared/requestdetail/RequestDetailScreen.kt`,
  `K/presentation/shared/requestdetail/RequestDetailViewModel.kt` (`runAction`)
- Modify: both strings files

**Interfaces:**
- Consumes: Tasks 3, 19.
- Produces:
  ```kotlin
  /** The request's next step for [viewer], in a BottomActionBar; nothing when there is none. */
  @Composable
  fun RequestDetailBar(
      request: PickupRequest,
      viewer: OrganizationType,
      isMyRequest: Boolean,
      pendingAction: RequestAction?,
      onApprove: () -> Unit,
      onReject: () -> Unit,
      onMarkReady: () -> Unit,
      onCancel: () -> Unit,
      onConfirmPickup: () -> Unit
  )
  ```
  - String `error_action_failed` ("Something went wrong. Try again." / "Đã xảy ra lỗi. Hãy thử lại.").

- [ ] **Step 1: String.** `runAction` falls back to `context.getString(R.string.error_action_failed)` instead of
  "Action failed".
- [ ] **Step 2: The bar.** Only when `isMyRequest`:

  | Viewer | Pending | Approved | Ready |
  |---|---|---|---|
  | Grocery | an `EqualOrStackedRow`: Reject (outlined, `error`, `Close`) and Approve (`Check`, spinning while `APPROVE`) | Mark as ready (`Check`, spinning while `MARK_READY`) | none |
  | NGO | Cancel request (outlined, `error`, `Cancel`) | none | `action_confirm_pickup_photo` (`PhotoCamera`) |

  - Buttons fill the bar's width and wrap their labels **(Review Focus 1)**.
  - All of them are disabled while `pendingAction != null` **(Review Focus 4)**.
- [ ] **Step 3: Cancel asks first.**
  - A screen-level `var confirmingCancel by rememberSaveable { mutableStateOf(false) }` opens a `ConfirmDialog`:
    `Cancel` icon, `dialog_cancel_title`, `dialog_cancel_message`, confirm `cancel_request`, destructive.
  - It shows `confirmLoading` while `pendingAction == CANCEL`, and `DismissWhenFinished` closes it
    **(Review Focus 3, 4)**.
  - Reject keeps the ViewModel's `showRejectDialog`.
- [ ] **Step 4: Wire it.** The `Scaffold`'s `bottomBar` calls `RequestDetailBar`. Confirm pickup opens the checklist
  as today. Delete the in-content action buttons.
- [ ] **Step 5: Commit.** Subject: `Keep a request's next step in a bar at the bottom`.

### Task 21: Request details, the rating

**Files:**
- Create: `K/presentation/shared/requestdetail/RatingCard.kt`
- Modify: `K/presentation/shared/requestdetail/RequestDetailScreen.kt` (`RatingDialog`, the rating block)
- Modify: `K/presentation/shared/requestdetail/RequestDetailViewModel.kt`, `RequestDetailState.kt`
- Modify: `K/presentation/shared/requestdetail/ReviewSection.kt`
- Modify: both strings files

**Interfaces:**
- Consumes: Tasks 9, 19.
- Produces:
  ```kotlin
  /** Five stars to rate a completed pickup; tapping one calls [onRate] with its count. */
  @Composable fun RateYourPickupCard(onRate: (stars: Int) -> Unit, modifier: Modifier = Modifier)

  @Composable
  fun RatingDialog(
      groceryName: String,
      initialRating: Int,
      isSubmitting: Boolean,
      onDismiss: () -> Unit,
      onSubmit: (rating: Int, comment: String?) -> Unit
  )
  ```
  - Strings:

    | Key | English | Vietnamese |
    |---|---|---|
    | `rate_pickup_title` | Rate your pickup | Đánh giá lần nhận hàng |
    | `rate_pickup_hint` | Tap a star to rate it | Chạm vào một ngôi sao để đánh giá |
    | `rate_pickup_from` | Rate your pickup from %1$s | Đánh giá lần nhận hàng từ %1$s |
    | `hint_rating_comment` | What went well, or what could be better? | Điều gì tốt, điều gì cần cải thiện? |

- [ ] **Step 1: Strings.**
- [ ] **Step 2: No pop-up.** Delete `showAutoRatingSheet`, `dismissAutoRatingSheet`, `autoSheetShownFor` and the
  `request_detail_prefs` block in `loadMyReview`, and the screen's auto-sheet `RatingDialog` call.
- [ ] **Step 3: The card.** `SectionCard(rate_pickup_title)` holding `RatingStarsInput(rating = 0, onRate)`, then
  `rate_pickup_hint` centred in `bodySmall` `onSurfaceVariant`.
- [ ] **Step 4: Open with a rating.** The screen keeps `var ratingStart by rememberSaveable { mutableIntStateOf(0) }`.
  A star sets it and calls `openRatingSheet()`. While `state.showRatingSheet && state.myReview == null`, it shows
  `RatingDialog(initialRating = ratingStart.coerceIn(1, 5), …)`, and `onDismiss` → `closeRatingSheet()`.
- [ ] **Step 5: The dialog.** A `ConfirmDialog`:
  - **Frame:** `Star` icon; title `rate_pickup_from(groceryName)`; confirm `cd_send`; dismiss `cancel`.
  - **Enabling:** `confirmEnabled = rating > 0 && !isSubmitting`, `confirmLoading = isSubmitting`,
    `dismissible = !isSubmitting` **(Review Focus 4)**.
  - **Width:** `modifier = Modifier.widthIn(min = MinTouchTarget * 5 + HeaderPadding * 2)`, so five full-size stars
    fit **(Review Focus 1)**.
  - **Content:**
    - `RatingStarsInput(rating, onRate = { rating = it }, enabled = !isSubmitting)`
    - the score's word (`review_rating_*`), centred, in `labelSmall` Medium
    - `ClearChainTextField(label_comments, isOptional = true, placeholder = hint_rating_comment)`, 2 to 4 lines
  - **State:** the rating and the comment are `rememberSaveable`, seeded from `initialRating` **(Review Focus 3)**.
- [ ] **Step 6: Placement.** For the NGO on a completed request:
  - not rated: `RateYourPickupCard`
  - rated: `ReviewSection(your_rating, …)`
  - `reviewLoadFailed`: nothing
- [ ] **Step 7: `ReviewSection` and `NoReviewYet`.**
  - Their stars become `RatingStars`: `TitleIconSize` in `ReviewSection`, and `ControlIconSize` with
    `emptyColor = outlineVariant` in `NoReviewYet`.
  - `StarAmber` goes.
  - Their other literals become `IconTileSize`, `CardShape`, `CardPadding`, `ControlPadding` and `LabelGap`.
- [ ] **Step 8: Clean up.** Expect to delete `label_rate_experience`, `msg_rate_experience`, `rate_and_review`,
  `hint_pickup_experience`, `action_show` and `cd_star_n`.
- [ ] **Step 9: Commit.** Subject: `Rate a pickup from the stars on the request`.

### Task 22: Request details, the report form (finding 22)

**Files:**
- Create: `K/presentation/shared/requestdetail/ReportIssueScreen.kt`
- Modify: `K/presentation/shared/requestdetail/RequestDetailScreen.kt` (`DisputeDialog`, the dispute block)
- Modify: `K/presentation/shared/requestdetail/AdminDisputeSection.kt` (`DisputeSummaryCard`, `MyDisputeSection`,
  `DisputeField`)
- Modify: `K/ui/theme/Dimens.kt`, both strings files, `CLAUDE.md` (*Form pieces*)

**Interfaces:**
- Consumes: Tasks 8, 10, 11, 19, 20; `FieldCard`, `ClearChainTextField`, `BottomActionBar`, `ConfirmDialog`.
- Produces:
  ```kotlin
  /** The NGO's report on a completed pickup, shown in place of request details. */
  @Composable
  fun ReportIssueScreen(
      groceryName: String,
      isSubmitting: Boolean,
      snackbarHostState: SnackbarHostState,
      onSubmit: (reason: NgoDisputeReason, statement: String, photo: Uri?) -> Unit,
      onClose: () -> Unit
  )
  ```
  - `DisputeSummaryCard` gains `title: String` as its first parameter.
  - New tokens: `DisputePhotoHeight = 160.dp` and `EvidenceThumbnailSize = 72.dp` (no design-system tokens yet).
  - Strings:

    | Key | English | Vietnamese |
    |---|---|---|
    | `report_intro` | Tell us what went wrong with your pickup from %1$s. An admin will review your report. | Hãy cho chúng tôi biết lần nhận hàng từ %1$s đã gặp vấn đề gì. Quản trị viên sẽ xem xét báo cáo của bạn. |
    | `report_send` | Send report | Gửi báo cáo |
    | `report_yours` | Your report | Báo cáo của bạn |
    | `report_error_reason` | Choose what went wrong | Chọn vấn đề đã xảy ra |
    | `report_error_description` | Describe what happened | Mô tả những gì đã xảy ra |
    | `report_discard_title` | Discard this report? | Bỏ báo cáo này? |
    | `form_fix_fields_report` (plural) | Fix %d field to send your report / Fix %d fields to send your report | Sửa %d mục để gửi báo cáo |

  - Changed keys:
    - `snack_dispute_submitted` → "Report sent. An admin will review it within 24 hours." / "Đã gửi báo cáo. Quản trị
      viên sẽ xem xét trong 24 giờ."
    - `error_submit_dispute_failed` → "Couldn't send your report. Try again." / "Không gửi được báo cáo. Hãy thử lại."

- [ ] **Step 1: Tokens and strings.**
- [ ] **Step 2: The prompt.** For the NGO on a completed request, when `disputeChecked` and `myDispute == null`, a
  `SectionCard(title = "")`. It holds `hint_dispute_report` in `bodySmall` `onSurfaceVariant`, then a full-width
  outlined `open_dispute` button (`Flag`) → `openDisputeSheet()`.
- [ ] **Step 3: Sent.** `MyDisputeSection` passes `report_yours` to `DisputeSummaryCard`. In `DisputeSummaryCard` and
  `DisputeField`, literals become `DisputePhotoHeight`, `CardShape`, `CardPadding` × `ControlPadding`,
  `heightIn(min = ControlHeight)` and `LabelGap`.
- [ ] **Step 4: The screen.** Its own `Scaffold(contentWindowInsets = KeyboardOrNavigationBar, snackbarHost =
  ClearChainSnackbarHost(snackbarHostState), bottomBar = …)`.
  - **Title row:** `ScreenTitleRow(open_dispute, onBack = back)`.
  - **Content:** one `verticalScroll` column (`ScreenPadding`, `ListGap` apart):
    - `report_intro(groceryName)` in `bodySmall` `onSurfaceVariant`.
    - `FieldCard(dispute_reason)`: the six `NgoDisputeReason`s as `RadioOptionRow`s
      (`enabled = !isSubmitting`) in a `selectableGroup()` column. With problems shown and no reason,
      `report_error_reason` shows under them in `error`.
    - `FieldCard(dispute_statement_label)`: `ClearChainTextField` (placeholder `dispute_statement_hint`, 3 to 6
      lines), with `report_error_description` as its error while it's blank and problems are shown.
    - `FieldCard(dispute_photo_evidence, isOptional = true)`:
      - With no photo: an outlined `label_add_photo` button (`AddPhotoAlternate`) that launches
        `PickVisualMedia(ImageOnly)`.
      - With one: a row holding the `EvidenceThumbnailSize` image (`ThumbnailShape`), a remove `IconButton` named
        `action_remove_photo`, and an `action_change_photo` text button.
  - **State:** `reason`, `statement` and `photo` are `rememberSaveable` **(Review Focus 3)**, and so is
    `showProblems`.
- [ ] **Step 5: Send.** The `bottomBar` is a `BottomActionBar` holding a full-width column: `FixFieldsLine(count,
  form_fix_fields_report)` while `showProblems`, then `report_send` (`AutoMirrored.Filled.Send`,
  `loading = isSubmitting`).
  - **A press with problems** (no reason, blank statement) sets `showProblems` and brings the first problem's card
    into view (`BringIntoViewRequester`).
  - **Otherwise** it calls `onSubmit(reason, statement.trim(), photo)`.
  - The ViewModel's `isSubmittingDispute` guard and `loading` make a second press do nothing **(Review Focus 4)**.
  - The fix line and the button wrap **(Review Focus 1)**.
- [ ] **Step 6: Back.** `BackHandler` and the title row's back do the same:
  - while `isSubmitting`, nothing
  - with any input, a destructive `ConfirmDialog` (`report_discard_title`, `dialog_discard_listing_message`, confirm
    `action_discard`, dismiss `action_keep_editing`); its open state is `rememberSaveable` **(Review Focus 3)**
  - otherwise `onClose()`
- [ ] **Step 7: Swap it in.**
  - `RequestDetailScreen` shows `ReportIssueScreen` instead of its details scaffold while
    `state.showDisputeSheet && state.myDispute == null`, with `onClose = viewModel::closeDisputeSheet`.
  - The details come back at `detailsScroll`'s position.
  - Delete `DisputeDialog`.
  - Expect to delete `action_file_dispute`, `dispute_submit`, `dispute_photo` and `msg_dispute_report`.
- [ ] **Step 8: `CLAUDE.md`.** Under *Form pieces*: the report form swaps in on request details like Create's
  preview.
- [ ] **Step 9: Commit.** Subject: `Report a problem with a pickup on its own screen`.

### Task 23: Request details, the admin's dispute card

**Files:**
- Modify: `K/presentation/shared/requestdetail/AdminDisputeSection.kt` (`AdminDisputeSection`,
  `ResolveDisputeDialog`)
- Modify: both strings files

**Interfaces:**
- Consumes: Tasks 10, 12, 22 (`DisputeSummaryCard(title, …)`).
- Produces: string `dispute_title` ("Dispute" / "Tranh chấp").

- [ ] **Step 1: The card.** `AdminDisputeSection` passes `dispute_title`. While the dispute is open, the button says
  `dispute_resolve_title` (`Gavel`).
- [ ] **Step 2: The dialog.**
  - The outcome rows become `RadioOptionRow`s (`enabled = !isResolving`) in a `selectableGroup()` column.
  - Pressing `dispute_mark_resolved` with a blank note marks the note field with `error_resolution_note_required`
    instead of calling `onConfirm`. The ViewModel keeps its own check.
  - The `Spacer`s become `LabelGap` and `ListGap`.
- [ ] **Step 3: Clean up.** Expect to delete `disputes`.
- [ ] **Step 4: Commit.** Subject: `Resolve a dispute from a card that says so`.
