# Grocery Listings Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild the screens a grocery uses to post and manage surplus (My listings, the grocery's view of listing
details, Create listing with its preview, Edit listing), and fix findings 10, 11, 18 and 21.

**Architecture:**
- **Each task is one shared component or one screen.** My listings is one screen in two tasks (the list, then
  selection), and Create listing one screen in three (the form, the photo and AI, the preview). A task records in
  `TODO.md` what its own work leaves open; there's no separate docs task.
- **Shared components come first** (Tasks 1–7): the grey category chip, the selection circle, a dropdown field,
  landing messages, the listing card's preview mode, the compact listing row, and one form body for Create and Edit.
  A component task also makes the swaps its call sites need, so the app keeps compiling, and updates the `CLAUDE.md`
  paragraph that describes it.
- **Screens follow** (Tasks 8–14). A screen task also changes its route in `NavGraph` and makes its share of the
  agreed ViewModel exceptions.

**Tech Stack:** Kotlin, Jetpack Compose with Material 3, Navigation Compose, Hilt, Coil. `minSdk` 26.

**Spec:** `docs/superpowers/specs/2026-11-26-grocery-listings-redesign-design.md`. The approved mockups are in
`docs/superpowers/specs/2026-11-26-grocery-listings-redesign/`. Where they differ, the spec wins; its opening lists
the known differences.

**Path shorthand:** `K/` is `Mobile/app/src/main/java/com/clearchain/app/`, and `R/` is `Mobile/app/src/main/res/`.
"Both strings files" are `R/values/strings.xml` and `R/values-vi/strings.xml`. Line numbers are from the start of the
branch; earlier tasks may move them.

**Not in this plan:**
- **Tests, builds, lint, screenshots and reviews.** The repo has no automated tests, and the user asked for these
  steps to be left out. The spec's *Verification* section lists the checks for later.
- **The design-system artifact update.** It's published separately, with the user's OK.

## Global Constraints

- **UI only.** No change to any ViewModel, `*State`, `*Event`, use case, repository, API or DTO, except:
  - Task 8: `MyListingsViewModel` asks for `pageSize = 100`; `MyListingsState.activeTab` defaults to `ALL`
  - Task 11: `EditListingViewModel` refuses a past expiry date and keeps watching the profile
  - Task 12: `CreateListingState` holds `grocery: Organization?` in place of `groceryHours`, its `category` starts
    `""`, it gains `categoryError`; `CreateListingViewModel` requires a category, refuses a past expiry date and
    keeps watching the profile
  - Task 13: `CreateListingViewModel` stops sending `snack_ai_detected`, `snack_analysis_failed` and
    `snack_ai_applied`
  - Tasks 10–12: `NavGraph` routes and callbacks, as each task says
- **No literals.** The four screens' composables and the components in Tasks 1–7 contain no dp, colour or alpha
  literals when their task is done. Every other line a task changes follows the same rule.
  - Existing tokens: 1dp `BorderWidth`, 3dp `BadgeVPadding`, 4dp `LabelGap`, 6dp `IconGap`, 8dp `ListGap` /
    `ControlPadding`, 12dp `CardPadding`, 14dp `DetailIconSize`, 16dp `ScreenHPadding`, 18dp `ControlIconSize`,
    24dp `ActionIconButtonSize`, 32dp `ControlHeight`, 48dp `MinTouchTarget`, `ThumbnailShape`, `CardShape`,
    `ShapeMedium`, `Alpha.Disabled`, `Alpha.Placeholder`.
  - The one new token is `ListingThumbnailSize` = 56dp, design-system token `listing-thumbnail` (Task 6). Any other
    new token goes in `K/ui/theme/` with a KDoc naming its design-system token in backticks.
- **Strings.**
  - The exact text of every key a task names is in the spec's *Strings* tables.
  - Every new or changed string goes in both strings files. Counts use `<plurals>`; Vietnamese has only `other`.
  - A key a task leaves unused is deleted from both files, after a repo-wide search confirms nothing else uses it.
    Each task names the keys to expect.
  - Sentence case. Vietnamese says "niêm yết" for a listing.
- **Heights.** Controls use `heightIn(min = …)`, never a fixed height.
- **Every screen** works in light and dark, in English and Vietnamese (about 30% longer), at 360×640dp, and at font
  scale 2.0.
- **Screen-reader labels** say what the control does. A picture inside a control that already names itself is silent.
- **Snackbars** on the four screens go through `launchSnackbar`.
- **Code style.** Star imports, no trailing commas, KDoc on every new declaration, `// ── Title ───` dividers padded
  to column 80 in sentence case, LF, 4-space indents, lines under 120 columns, no change-log comments.
- **Commits.** Each task ends with one commit on `ui/grocery-listings`: a sentence-case imperative subject, a short
  body, and
  ```
  Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
  ```

## Review Focus

There are no test steps, so each line below is written as a requirement inside the task that owns the code, marked
**(Review Focus N)**.

1. **Font scale 2.0 in Vietnamese at 360dp.** Nothing clips: the row's lines and the section headings with "View
   requests" wrap (Tasks 6, 8); Quantity and Unit stack and the dropdown grows (Tasks 3, 7); the photo block's links
   and the AI buttons wrap (Task 13); two-button bars stack (Tasks 9, 10); a title row keeps its icon button while the
   title wraps (Tasks 11, 12, 14).
2. **Rotation or process recreation mid-flow.** The AI suggestion, the Undo values, an open "Replace yours?"
   question, Edit's original values, the "Fix N fields" line and the preview all survive, and an analysis result is
   handled once, not again after recreation (Tasks 11–14).
3. **Double taps and in-flight calls.** One post, one save, one delete, one bulk action per press; Back waits while
   a call runs (Tasks 9–12).
4. **Odd listing data.** A blank expiry (the server sends `""` for none), an unknown category string, quantity 0, no
   pickup hours, an available listing already past its date, an archived listing opened from a notification: no
   crash, and nothing prints "null", "Expires on " or "0 kg" outside the preview (Tasks 1, 5, 6, 8, 10).
5. **A landing message shows once,** on the screen the user lands on: never on the screen being left, never twice,
   and also when Create was opened from the dashboard card (Tasks 4, 10–12).

---

## Shared components

### Task 1: Grey category chip (finding 10)

**Files:**
- Modify: `K/presentation/components/StatusBadge.kt:99-154`
- Modify: `K/ui/theme/Color.kt` (`CategoryColors`), `K/ui/theme/Alpha.kt` (`CategoryTint`)
- Check: `K/presentation/components/InventoryItemCard.kt:93`,
  `K/presentation/ngo/inventorydetail/InventoryDetailScreen.kt:386`
- Modify: `CLAUDE.md` (*Mobile architecture*, a **Category chip** item under *Shell pieces*)

**Interfaces:**
- Produces: `CategoryBadge(category: FoodCategory, modifier: Modifier = Modifier)` and
  `InventoryCategoryBadge(category: String, modifier: Modifier = Modifier)`, both drawing the same chip.

- [ ] **Step 1: The chip.** One private composable: `surfaceVariant` fill, `onSurface` text in `labelSmall`
  SemiBold, `shapes.extraSmall`, `ControlPadding` × `BadgeVPadding`, no icon. `CategoryBadge` shows
  `stringResource(category.labelResId)`.
- [ ] **Step 2: Inventory.** `InventoryCategoryBadge` finds the `FoodCategory` whose `name` equals the trimmed string,
  ignoring case, and shows `CategoryBadge`. Any other string shows the same chip with `formatCategoryName(category)`
  (kept, private) **(Review Focus 4)**.
- [ ] **Step 3: Clean up.** Delete `FoodCategory.chartColor()`, `CategoryColors` and `Alpha.CategoryTint` once a
  repo-wide search shows nothing else reads them.
- [ ] **Step 4: `CLAUDE.md`.** One line: categories show as one grey chip, translated, for listings and inventory.
- [ ] **Step 5: Commit.** Subject: `Show categories as one grey chip`.

### Task 2: `SelectionCircleButton`

**Files:**
- Modify: `K/presentation/components/SelectionCircleButton.kt`

**Interfaces:**
- Produces:
  ```kotlin
  @Composable
  fun SelectionCircleButton(
      checked: Boolean,
      onCheckedChange: (() -> Unit)?,
      modifier: Modifier = Modifier,
      enabled: Boolean = true,
      name: String? = null
  )
  ```

- [ ] **Step 1: Three behaviours.** `onCheckedChange == null`: drawn only, not clickable, `clearAndSetSemantics {}`.
  `name != null`: a checkbox (`Role.Checkbox`, its checked state) named `name`. Otherwise: as today, so Verify and
  Inventory don't change.
- [ ] **Step 2: Tokens.** `ActionIconButtonSize`, `DetailIconSize` for the check, `BorderWidth`; the fill is plain
  `surface` (the 0.95 alpha goes) and the shadow goes.
- [ ] **Step 3: Commit.** Subject: `Let the selection circle be named or decorative`.

### Task 3: `DropdownField`

**Files:**
- Create: `K/presentation/components/DropdownField.kt`
- Modify: `CLAUDE.md` (*Form pieces*)

**Interfaces:**
- Consumes: `pickerFieldName(label, shown)` and `LocalFieldLabel` (`ClearChainTextField.kt`, `FieldCard.kt`).
- Produces:
  ```kotlin
  @Composable
  fun <T> DropdownField(
      value: T?,
      options: List<T>,
      optionLabel: @Composable (T) -> String,
      onSelect: (T) -> Unit,
      modifier: Modifier = Modifier,
      label: String = "",
      placeholder: String = "",
      isError: Boolean = false,
      errorMessage: String? = null,
      enabled: Boolean = true
  )
  ```

- [ ] **Step 1: Build it.** Looks like `ClearChainTextField`: optional label above (`labelSmall` Medium), a box of at
  least `ControlHeight` on `ShapeMedium` with a `BorderWidth` border (`outlineVariant`, `error` with `isError`),
  `ControlPadding` inside, the value in `onSurface` or the placeholder at `Alpha.Placeholder`, an arrow of
  `ControlIconSize` at the end, and the error line under it in `error`, indented `LabelGap`. Text wraps and the box
  grows **(Review Focus 1)**. Disabled: label, value and arrow at `Alpha.Disabled`.
- [ ] **Step 2: Menu.** `ExposedDropdownMenuBox` with its own `expanded` state, `menuAnchor(PrimaryNotEditable)`, and
  `ExposedDropdownMenu` listing `options` in `labelSmall`, with a `primary` check before the current one (the slot
  always taken, as `SortDropdown` does).
- [ ] **Step 3: Name.** The anchor's name is `pickerFieldName(label, shown)`, so a field with no label of its own
  takes the enclosing `LocalFieldLabel`: "Category, Meat". The inner text is cleared from semantics. It keeps the
  anchor's dropdown role and expanded state.
- [ ] **Step 4: `CLAUDE.md`.** A **Dropdowns** item: `DropdownField`, named like the picker fields.
- [ ] **Step 5: Commit.** Subject: `Add a dropdown field named by its label`.

### Task 4: Landing messages

**Files:**
- Modify: `K/presentation/components/ClearChainSnackbarHost.kt`
- Modify: `CLAUDE.md` (*Snackbars*)

**Interfaces:**
- Produces:
  ```kotlin
  /** A message for the screen the user lands on after the one sending it closes. */
  object LandingMessages {
      fun post(message: String)
  }
  ```
  Callers post **right after** their navigation call, never before.

- [ ] **Step 1: The holder.** A private `MutableStateFlow<String?>`; `post` replaces whatever is pending.
- [ ] **Step 2: The host shows it.** `ClearChainSnackbarHost` collects the holder while
  `LocalLifecycleOwner.current` is at least `RESUMED` (`repeatOnLifecycle`). On a non-null value it takes it (sets the
  flow back to null only if it still holds that value) and shows it with `launchSnackbar`. A destination that's
  leaving has already dropped below `RESUMED` when the message is posted, so only the landing screen shows it, once
  **(Review Focus 5)**.
- [ ] **Step 3: `CLAUDE.md`.** In *Snackbars*: a screen that closes after a success posts its message to
  `LandingMessages` after navigating, and the next resumed snackbar host shows it.
- [ ] **Step 4: Commit.** Subject: `Show a closing screen's message on the screen you land on`.

### Task 5: `ListingCard` preview mode

**Files:**
- Modify: `K/presentation/components/ListingCard.kt`
- Modify: both strings files

**Interfaces:**
- Consumes: Task 1.
- Produces: `ListingCard` gains `preview: Boolean = false` and `categoryMissing: Boolean = false` (both last).
  Strings `preview_no_title`, `preview_no_category`, `preview_no_quantity`, `preview_no_expiry`.

- [ ] **Step 1: Strings.**
- [ ] **Step 2: Preview mode.** With `preview`:
  - a blank title, `quantity <= 0`, a blank `expiryDate` and `categoryMissing` show the four placeholders in
    `onSurfaceVariant` italic, in their own places (the category placeholder where the chip sits);
  - with `showGroceryInfo`, the grocery's avatar shows bottom-left as an `OverlayAvatar` with no click (silent), and
    the grocery line leaves out a blank name;
  - the card isn't clickable.
- [ ] **Step 3: Blank expiry outside the preview.** A blank `expiryDate` leaves out the expiry row and the photo strip,
  instead of printing "Expires on " **(Review Focus 4)**.
- [ ] **Step 4: Commit.** Subject: `Let the listing card preview a listing that isn't finished`.

### Task 6: `ListingRow`

**Files:**
- Create: `K/presentation/grocery/mylistings/ListingRow.kt`
- Modify: `K/ui/theme/Dimens.kt`, both strings files

**Interfaces:**
- Consumes: Tasks 1 and 2; `daysUntil`, `expiryLabel`, `expiryTextColor` (`ListingCard.kt`); `ProductThumbnail`.
- Produces: token `ListingThumbnailSize`; strings `listing_quantity_reserved`, `cd_edit_named`, `action_select`;
  ```kotlin
  @Composable
  fun ListingRow(
      listing: Listing,
      onOpen: () -> Unit,
      modifier: Modifier = Modifier,
      onSelect: (() -> Unit)? = null,
      onEdit: (() -> Unit)? = null,
      selected: Boolean? = null,
      onToggleSelected: () -> Unit = {}
  )
  ```
  `onSelect` is the long-press (null when the row can't be selected), `onEdit` shows the pencil, and a non-null
  `selected` means the list is selecting.

- [ ] **Step 1: Token and strings.** `ListingThumbnailSize = 56.dp` in `Dimens.kt` under *Photos*, KDoc
  `listing-thumbnail`.
- [ ] **Step 2: Layout.** A `surface` card on `CardShape` with `CardPadding`, clipped so the ripple follows the
  corners. A row: while selecting, `SelectionCircleButton(checked, onCheckedChange = null)` first; then a silent
  `ProductThumbnail` of `ListingThumbnailSize`; then a column, `LabelGap` apart:
  - the title in `titleSmall` SemiBold, wrapping, with the pencil at the end when `onEdit != null` and not selecting:
    `ClearChainActionIconButton(Icons.Default.Edit, cd_edit_named(title))`;
  - "12 kg · Fruits" in `bodySmall` `onSurfaceVariant`; for `RESERVED`, `listing_quantity_reserved` in place of the
    quantity; the category is its translated label;
  - the expiry from `expiryLabel` and `expiryTextColor` with a calendar icon, left out when the date is blank.

  Every line wraps **(Review Focus 1, 4)**.
- [ ] **Step 3: Semantics.** Not selecting: `combinedClickable(onClick = onOpen, onLongClick = onSelect,
  onLongClickLabel = action_select)`, the row's text merged into its name. Selecting: `toggleable(value = selected,
  role = Role.Checkbox, onValueChange = { onToggleSelected() })` with the same name, and a `BorderWidth` `primary`
  border when selected.
- [ ] **Step 4: Commit.** Subject: `Add a compact listing row`.

### Task 7: Listing form body

**Files:**
- Create: `K/presentation/grocery/listingform/ListingForm.kt`
- Modify: both strings files, `CLAUDE.md` (*Form pieces*), `TODO.md`

**Interfaces:**
- Consumes: Tasks 3; `ClearChainTextField`, `DatePickerField`, `TodayOrLaterDates`, `EqualOrStackedRow`,
  `OptionalFieldLabel`, `LocalFieldLabel`.
- Produces:
  ```kotlin
  enum class ListingField { TITLE, CATEGORY, QUANTITY, UNIT, EXPIRY, DESCRIPTION, NOTES }

  data class ListingFormValues(
      val title: String,
      val category: String,      // a FoodCategory name, or "" when none is chosen
      val quantity: String,
      val unit: String,
      val expiryDate: String,    // yyyy-MM-dd, or ""
      val description: String,
      val notes: String
  )

  data class ListingFormErrors(
      val title: String? = null,
      val category: String? = null,
      val quantity: String? = null,
      val unit: String? = null,
      val expiryDate: String? = null,
      val description: String? = null
  )

  val ListingUnits: List<String>   // "kg", "g", "L", "mL", "pieces", "boxes", "bags"

  /** The fields wrong now, by the ViewModels' rules, in form order. */
  fun listingFormProblems(values: ListingFormValues, today: LocalDate = LocalDate.now()): Set<ListingField>

  @Stable class ListingFormScroll { suspend fun showFirst(problems: Set<ListingField>) }
  @Composable fun rememberListingFormScroll(): ListingFormScroll

  @Composable
  fun ListingFormFields(
      values: ListingFormValues,
      errors: ListingFormErrors,
      problems: Set<ListingField>,
      onChange: (ListingField, String) -> Unit,
      enabled: Boolean,
      groceryHours: String?,
      onOpenProfile: () -> Unit,
      scroll: ListingFormScroll,
      modifier: Modifier = Modifier,
      aiFilled: Set<ListingField> = emptySet(),
      photoBlock: @Composable () -> Unit = {}
  )

  /** "Fix 2 fields to …" above a form's bottom-bar button; draws nothing for 0. */
  @Composable fun FixFieldsLine(count: Int, @PluralsRes text: Int, modifier: Modifier = Modifier)
  ```
- Produces strings `label_unit`, `hint_choose_category`, `hint_select_expiry_date`, `label_pickup_hours_profile`,
  `label_no_pickup_hours`, `action_add_in_profile`, `label_ai_mark`, `cd_ai_filled`, `hint_ai_expiry`,
  `form_fix_fields_create`, `form_fix_fields_save`, and the changed text of `label_title`, `label_expiry_date`,
  `label_title_placeholder`, `hint_quantity_number`, `label_notes_placeholder`.

- [ ] **Step 1: Strings.**
- [ ] **Step 2: `listingFormProblems`.** The rules the ViewModels apply, nothing more: title blank or shorter than
  3; category blank; quantity not an integer above 0; unit blank; expiry blank, not `yyyy-MM-dd`, or before `today`;
  description blank. Notes never.
- [ ] **Step 3: Blocks.** `photoBlock()`, then two cards (`SectionCard` look, `CardPadding`, fields `ListGap` apart):
  - **Card 1:** Title (no leading icon, placeholder `label_title_placeholder`); Category (`DropdownField` over
    `FoodCategory.entries`, translated, placeholder `hint_choose_category`); Quantity (number keyboard, placeholder
    `hint_quantity_number`) and Unit (`DropdownField` over `ListingUnits`) in one `EqualOrStackedRow`
    **(Review Focus 1)**; Expiry (`DatePickerField`, placeholder `hint_select_expiry_date`, `TodayOrLaterDates`,
    clear button).
  - **Card 2:** Description (multi-line, at least two lines), Notes (multi-line, `isOptional`).
  - **Pickup hours** under the cards: a schedule icon and `label_pickup_hours_profile` with a text-button link
    `action_change`, or `label_no_pickup_hours` with `action_add_in_profile`; both call `onOpenProfile`. It wraps.
- [ ] **Step 4: Labels.** The form draws each field's label row itself (`labelSmall` Medium, "(optional)" through
  `OptionalFieldLabel`, then for a field in `aiFilled` the `label_ai_mark` with an `AutoAwesome` icon in `primary`,
  read as `cd_ai_filled`). Each field gets `label = ""` and sits inside
  `CompositionLocalProvider(LocalFieldLabel provides label)`, so its clear button and picker name use the label.
  `EXPIRY` in `aiFilled` also shows `hint_ai_expiry` under the field in `onSurfaceVariant`.
- [ ] **Step 5: Errors.** A field shows its `errors` message only while it's in `problems`.
- [ ] **Step 6: Scroll.** Each field registers a `BringIntoViewRequester`; `showFirst` brings the first of `problems`
  in form order into view.
- [ ] **Step 7: `FixFieldsLine`.** An error icon and `pluralStringResource(text, count, count)` in `labelSmall`
  `error`, wrapping, as a polite live region.
- [ ] **Step 8: `CLAUDE.md`.** A **Listing form** item: Create and Edit share `ListingFormFields`; it checks its
  fields with `listingFormProblems` and shows a ViewModel error only while its own check agrees.
- [ ] **Step 9: `TODO.md`.** A new entry, with *Why deferred*: **Units are stored as English text** ("pieces",
  "boxes", from `ListingUnits`) and shown as stored on every screen, including the Vietnamese ones. Fix: a
  key-to-label mapping, like the dispute reasons, wherever a quantity is shown.
- [ ] **Step 10: Commit.** Subject: `Add one form body for creating and editing a listing`.

---

## Screens

### Task 8: My listings, the list

**Files:**
- Modify: `K/presentation/grocery/mylistings/MyListingsScreen.kt`
- Modify: `K/presentation/grocery/mylistings/MyListingsViewModel.kt` (the two `getMyListingsUseCase()` calls)
- Modify: `K/presentation/grocery/mylistings/MyListingsState.kt:22`
- Modify: `K/presentation/navigation/NavGraph.kt:220-223`
- Modify: both strings files, `TODO.md`

**Interfaces:**
- Consumes: Tasks 1, 6; `ListArea`, `ListScreenHeader`, `ListHeaderSearchRow`, `FilterChipsRow`,
  `ResultsCountAndSort`, `navigateToTab`.
- Produces:
  ```kotlin
  const val SHOW_NEW_LISTING_KEY = "show_new_listing"   // in MyListingsScreen.kt
  fun MyListingsScreen(
      navController: NavController,
      resultHandle: SavedStateHandle,
      viewModel: MyListingsViewModel = hiltViewModel()
  )
  ```
  When `resultHandle[SHOW_NEW_LISTING_KEY] == true`, the screen sends `TabChanged(ALL)`, `ClearAdvancedFilters` and
  `SearchQueryChanged("")`, then sets it back to false.
- Produces strings `action_view_requests`, `empty_no_available_listings`, `empty_no_reserved_listings`,
  `empty_no_expired_listings`, `empty_no_archived_listings`, `action_show_all_listings`,
  `action_clear_search_filters`, and the Vietnamese `nav_listings` "Niêm yết".

- [ ] **Step 1: ViewModel and state.** `getMyListingsUseCase(pageSize = MY_LISTINGS_PAGE_SIZE)` in `loadListings` and
  `refreshListings`, with `private const val MY_LISTINGS_PAGE_SIZE = 100`. `activeTab` defaults to
  `MyListingsTab.ALL`.
- [ ] **Step 2: Strings. Snackbars use `launchSnackbar`.**
- [ ] **Step 3: Frame.** A plain `Scaffold(contentWindowInsets = KeyboardOrNavigationBar)` on `background` with
  `ClearChainSnackbarHost`; `FabScaffold` and the "+" go. The pane title stays `nav_listings`.
- [ ] **Step 4: Header.** Search row with Export CSV and the filter button named as on Browse (`cd_open_filters` or
  `cd_open_filters_active`, badge `clearAndSetSemantics {}`); the five chips as today; `ResultsCountAndSort` as today
  (Task 9 adds selection).
- [ ] **Step 5: Sections.** A private enum in section order with its label, icon and icon tint:
  `EXPIRING_SOON` (`listing_expiring_soon`, `Schedule`, `ExpiryColors.Soon`), `RESERVED` (`status_reserved`, `Lock`,
  `StatusColors.Reserved`), `AVAILABLE` (`status_available`, `CheckCircle`, `StatusColors.Available`), `EXPIRED`
  (`status_expired`, `Warning`, `StatusColors.Expired`), `ARCHIVED` (`status_archived`, `Archive`,
  `StatusColors.Expired`), `COMPLETED` (`status_completed`, `Done`, `StatusColors.Completed`). A listing is
  `EXPIRING_SOON` when it's `AVAILABLE` and `daysUntil(expiryDate) <= 3` (past dates included; an unparseable date
  gives `Long.MAX_VALUE` and isn't) **(Review Focus 4)**. Group `state.filteredListings` by section, keeping its
  order inside each.
- [ ] **Step 6: List.** In the `LazyColumn` (`ScreenPadding`, `ListGap` apart), each non-empty section is a heading
  item then its `ListingRow`s. The heading: icon (tinted), label in `labelSmall` Bold `onSurface`, count in
  `onSurfaceVariant`; it's a heading named "Expiring soon, 2 listings" (`n_listings`). `RESERVED`'s heading ends with
  a `primary` text button `action_view_requests` → `navigateToTab(Screen.PickupRequests.route)`, wrapping below when
  it doesn't fit **(Review Focus 1)**. Rows: `onOpen` → listing details; `onEdit` only for `AVAILABLE` →
  `Screen.EditListing`.
- [ ] **Step 7: States**, through `ListAreaState`:
  - no listings: `PostAdd`, `empty_no_listings`, `empty_no_listings_subtitle`, action `btn_create_listing` →
    `navigateToTab(Screen.CreateListing.route)`;
  - search or a filter on: `FilterAlt`, `empty_no_listings_filter`, `empty_try_filters`, action
    `action_clear_search_filters` → `ClearAdvancedFilters` and `SearchQueryChanged("")`;
  - otherwise by chip: Available `Inventory2`, `empty_no_available_listings`, action `btn_create_listing`; Reserved
    `Lock`, `empty_no_reserved_listings`; Expired `EventBusy`, `empty_no_expired_listings`; Archived `Archive`,
    `empty_no_archived_listings`; the last three with `action_show_all_listings` → `TabChanged(ALL)`.
- [ ] **Step 8: Filter sheet.** Title `advanced_filters`; "Clear all" while a filter is on; category chips in a
  `FlowRow` `ListGap` apart; `ExpiresByFilterSection`; a full-width `filters_show_listings` with
  `state.filteredListings.size` that closes the sheet.
- [ ] **Step 9: Landing.** Read `SHOW_NEW_LISTING_KEY` from `resultHandle.getStateFlow`, as described above. Route:
  `destination(Screen.MyListings.route, SystemBarInsets.Both) { entry -> … MyListingsScreen(navController,
  entry.savedStateHandle) }`.
- [ ] **Step 10: Remove** `EditQuantityDialog`, the `showEditQty` state and the views and requests line. Expect to
  delete `action_edit_qty`, `label_edit_quantity`, `label_current_qty`, `label_new_quantity`, `error_invalid_number`,
  `error_must_be_positive`, `error_same_as_current`, `label_request_count_short`.
- [ ] **Step 11: `TODO.md`.** Remove `MyListingsScreen` from *Snackbars hold up the next event on other screens*.
  New entries, each with *Why deferred*:
  - **My listings loads at most 100 listings** (`MY_LISTINGS_PAGE_SIZE`). Fix: page through `GetMyListings`.
  - **Listing view and request counts.** `ViewCount` is never incremented, and `GetMyListings`' `RequestCount` counts
    only `PickupRequests.ListingId`, which cart checkouts leave null. The app no longer shows them; the CSV export
    still does. Fix or remove them end to end.
- [ ] **Step 12: Commit.** Subject: `Group My listings by what needs attention`.

### Task 9: My listings, selection and bulk actions

**Files:**
- Modify: `K/presentation/grocery/mylistings/MyListingsScreen.kt`
- Modify: both strings files

**Interfaces:**
- Consumes: Tasks 2, 6, 8; `BottomActionBar`, `ConfirmDialog`, `DismissWhenFinished`, `BlockBackWhile`.
- Produces strings `n_listings_selected`, `cd_select_all`, `cd_clear_selection`, `bulk_delete_title`,
  `msg_cannot_undo`, `bulk_archive_title`, `bulk_archive_message`, `bulk_restore_title`, `bulk_restore_message`.

- [ ] **Step 1: Strings.**
- [ ] **Step 2: Long-press.** `onSelect` is set for `AVAILABLE`, `ARCHIVED` and `EXPIRED` rows. On the All chip it
  sends `TabChanged(<that status's chip>)`, then `ToggleItemSelection(id)`; on those chips just
  `ToggleItemSelection(id)`. While selecting, rows get `selected` and `onToggleSelected` → `ToggleItemSelection`.
- [ ] **Step 3: Count row.** While selecting: `countText = n_listings_selected` and a leading
  `SelectionCircleButton(name = cd_select_all or cd_clear_selection)` sending `SelectAll` / `DeselectAll`.
- [ ] **Step 4: Bulk bar.** The `Scaffold`'s `bottomBar`: an `AnimatedVisibility` (slide) `BottomActionBar` while
  selecting with at least one selected. Available: outlined `action_archive` + filled-`error` `delete`. Archived:
  outlined `action_restore` + filled-`error` `delete`. Expired: filled-`error` `delete`. Two buttons share the width
  through `EqualOrStackedRow` and stack when either doesn't fit **(Review Focus 1)**. The white surface and its shadow
  go.
- [ ] **Step 5: Dialogs.** One pending operation at a time (`MyListingsBulkOperation?`). Each button opens its
  `ConfirmDialog` with `confirmLoading` while `state.bulkOperation` is that operation, closed by
  `DismissWhenFinished` **(Review Focus 3)**: Delete (`DeleteForever`, `bulk_delete_title`, `msg_cannot_undo`,
  `delete`, destructive) → `BulkDelete`; Archive (`Archive`, `bulk_archive_title`, `bulk_archive_message`,
  `action_archive`) → `BulkArchive`; Restore (`Unarchive`, `bulk_restore_title`, `bulk_restore_message`,
  `action_restore`) → `BulkRestore`. Titles use `selectedCount`. Back leaves selection, and waits while a bulk call
  runs, as today. Expect to delete `bulk_delete`.
- [ ] **Step 6: Commit.** Subject: `Ask before every bulk action on My listings`.

### Task 10: Listing details, the grocery's view

**Files:**
- Modify: `K/presentation/ngo/listingdetail/ListingDetailScreen.kt`
- Modify: `K/presentation/navigation/NavGraph.kt:316-343`
- Modify: both strings files

**Interfaces:**
- Consumes: Task 4; `BottomActionBar`, `EqualOrStackedRow`.
- Produces: `ListingDetailScreen` gains `onViewRequests: () -> Unit = {}`; NavGraph passes
  `{ navController.navigateToTab(Screen.PickupRequests.route) }`. Strings `listing_reserved_info`; the Vietnamese
  `snack_listing_deleted` "Đã xóa niêm yết".

- [ ] **Step 1: Strings.**
- [ ] **Step 2: Rules.** `EditableStatuses = setOf(AVAILABLE)` (the pencil); `DeletableStatuses` stays available,
  archived, expired **(Review Focus 4)**.
- [ ] **Step 3: Facts.** For `RESERVED`, the first line is `listing_quantity_reserved`, and the card ends with an
  `Info` icon and `listing_reserved_info` in `bodySmall` `onSurfaceVariant`, wrapping.
- [ ] **Step 4: Pick up from** shows only when `currentUserType != null && !isGrocery`, so it no longer flashes for
  the grocery.
- [ ] **Step 5: Grocery bar.** When `isGrocery`, the `Scaffold`'s `bottomBar` is a `BottomActionBar` holding one
  `EqualOrStackedRow` **(Review Focus 1)**: Available: outlined `action_archive` (`Archive`) and outlined `delete`
  with `contentColor = error` (`Delete`); Archived: `action_restore` (`Unarchive`) and `delete`; Expired: `delete`;
  Reserved: outlined `action_view_requests` (`LocalShipping`) → `onViewRequests`; Completed: none. The buttons open
  today's dialogs, and are off while their call runs. The archive, restore and delete row at the end of the content
  goes.
- [ ] **Step 6: Delete lands.** Keep the last snackbar message the collector showed. On `UiEvent.NavigateUp`, call
  `onNavigateBack()`, then post that message, when there is one, to `LandingMessages` **(Review Focus 5)**. Tasks 11
  and 12 follow the same pattern.
- [ ] **Step 7: Commit.** Subject: `Keep the grocery's listing actions in a bar that follows the status`.

### Task 11: Edit listing

**Files:**
- Modify: `K/presentation/grocery/editlisting/EditListingScreen.kt` (rewritten)
- Modify: `K/presentation/grocery/editlisting/EditListingViewModel.kt` (`loadListing`, `validate`, `init`)
- Modify: `K/presentation/navigation/NavGraph.kt:210-218`
- Modify: both strings files, `CLAUDE.md` (*System bars*), `TODO.md`

**Interfaces:**
- Consumes: Tasks 4, 6 (token), 7; `ProductThumbnail`, `ScreenTitleRow`, `BottomActionBar`, `ConfirmDialog`.
- Produces strings `error_expiry_past`, `action_save_changes`, `label_photo`, `label_photo_locked`,
  `dialog_discard_changes_title`, `dialog_discard_changes_message`, `action_keep_editing`, `action_discard`; the
  changed text of `snack_listing_updated`.

- [ ] **Step 1: ViewModel.** `init` collects `getCurrentUserUseCase()` into `groceryHours`; `loadListing` stops reading
  it with `.first()`. `validate` sets `expiryDateError = error_expiry_past` when the date parses and is before
  `LocalDate.now()`.
- [ ] **Step 2: Strings.**
- [ ] **Step 3: Frame.** `Scaffold(contentWindowInsets = KeyboardOrNavigationBar, snackbarHost, bottomBar)` on
  `background`. `ScreenTitleRow(edit_listing, backEnabled = !isSaving, onBack = requestBack)`
  **(Review Focus 1)**. Route: `SystemBarInsets.StatusBar`.
- [ ] **Step 4: Loading and failure.** A saveable "load asked" flag set when the `LaunchedEffect` calls
  `loadListing`. `isLoading` → `LoadingState`; asked, not loading and `listingId` blank → `EmptyState`
  (`ErrorOutline`, `error_generic`, `retry` → `loadListing(listingId)`).
- [ ] **Step 5: Form.** `ListingFormFields` with the state's values and errors, `problems =
  listingFormProblems(values)`, `onChange` mapped to the `EditListingEvent`s, `enabled = !isSaving`, `groceryHours`,
  `onOpenProfile` → `Screen.AccountDetail`. The photo block: a silent `ProductThumbnail` of `ListingThumbnailSize`,
  `label_photo` and `label_photo_locked`; left out without a photo.
- [ ] **Step 6: Save.** The bar: `FixFieldsLine(count, form_fix_fields_save)` above a full-width
  `ClearChainButton(action_save_changes, Icons.Default.Save, loading = isSaving)`, enabled unless saving. A press
  sends `SaveListing`; when `problems` isn't empty it also sets a saveable "save tried" flag and calls
  `scroll.showFirst(problems)`. The line shows `problems.size` while the flag is set **(Review Focus 2, 3)**.
- [ ] **Step 7: Leaving.** The original values are saved (`rememberSaveable`) when the listing first loads. Back and the
  title row's back: unchanged → `navigateUp()`; changed → a destructive `ConfirmDialog`
  (`dialog_discard_changes_title`, `dialog_discard_changes_message` with the title, `action_keep_editing`,
  `action_discard`) **(Review Focus 2)**. On `UiEvent.NavigateUp` after a save: `navigateUp()`, then
  `LandingMessages.post(lastMessage)` **(Review Focus 5)**. Cancel goes.
- [ ] **Step 8: `CLAUDE.md`.** *System bars*: Edit listing joins the `StatusBar` routes.
- [ ] **Step 9: Remove** the old field cards. Expect to delete nothing yet (Create still uses the old keys).
- [ ] **Step 10: `TODO.md`.** Remove `EditListingScreen` from *Snackbars hold up the next event on other screens*.
- [ ] **Step 11: Commit.** Subject: `Rebuild Edit listing on the shared form`.

### Task 12: Create listing, the form

**Files:**
- Modify: `K/presentation/grocery/createlisting/CreateListingScreen.kt` (rewritten, except the photo dialog)
- Modify: `K/presentation/grocery/createlisting/CreateListingState.kt`, `CreateListingViewModel.kt`
- Modify: `K/presentation/navigation/NavGraph.kt:205-208`
- Modify: both strings files, `TODO.md`

**Interfaces:**
- Consumes: Tasks 4, 6 (token), 7, 8 (`SHOW_NEW_LISTING_KEY`); `ScreenTitleRow`, `BottomActionBar`, `ConfirmDialog`,
  `PhotoPickerDialog`.
- Produces: `CreateListingState.grocery: Organization?` (replacing `groceryHours`), `category = ""`,
  `categoryError: String? = null`. `CreateListingScreen(navController, onPosted: () -> Unit, viewModel)`. NavGraph's
  `onPosted`:
  ```kotlin
  navController.popBackStack()
  navController.navigateToTab(Screen.MyListings.route)
  navController.getBackStackEntry(Screen.MyListings.route).savedStateHandle[SHOW_NEW_LISTING_KEY] = true
  ```
- Produces strings `title_create_listing`, `error_category_required`, `dialog_discard_listing_title`,
  `dialog_discard_listing_message`; the changed text of `cd_preview`, `btn_create_listing`, `action_create_listing`,
  `snack_listing_created`.

- [ ] **Step 1: State and ViewModel.** The state fields above. `loadGroceryHours` becomes a collector of
  `getCurrentUserUseCase()` into `grocery`. `CategoryChanged` also clears `categoryError`. `validateInputs` sets
  `categoryError = error_category_required` for a blank category and `expiryDateError = error_expiry_past` for a
  well-formed date before `LocalDate.now()`.
- [ ] **Step 2: Strings.**
- [ ] **Step 3: Frame.** `Scaffold(contentWindowInsets = KeyboardOrNavigationBar)` on `background`; the route keeps
  `SystemBarInsets.Both`. Title row: `ScreenTitleRow(title_create_listing, onBack = null)` with
  `ClearChainActionIconButton(Icons.Default.Visibility, cd_preview, enabled = !isLoading)` → `TogglePreview`
  **(Review Focus 1)**. `FabScaffold` goes.
- [ ] **Step 4: Form.** `ListingFormFields` as in Task 11, with `enabled = !isLoading` (analysis no longer locks it),
  `groceryHours = grocery?.hours`, and a plain photo block for now: no photo → one button row (a
  `ListingThumbnailSize` box with a dashed `onSurfaceVariant` outline and a `primary` `AddAPhoto` icon,
  `label_add_photo`, a chevron) opening `PhotoPickerDialog`; with a photo → its thumbnail. Task 13 completes it.
- [ ] **Step 5: Create.** The bar: `FixFieldsLine(count, form_fix_fields_create)` above a full-width
  `ClearChainButton(btn_create_listing, loading = isLoading)`, enabled unless loading. A press works like Task 11's
  Save, with `CreateListing` **(Review Focus 3)**.
- [ ] **Step 6: Posted.** On `UiEvent.NavigateUp`: `onPosted()`, then `LandingMessages.post(lastMessage)`
  **(Review Focus 5)**. The form is gone before the post's snackbar, so it can't be pressed twice.
- [ ] **Step 7: Back.** `BackHandler` while not in preview, not loading, and anything is entered (a text field, the
  expiry, a category or a photo) → a destructive `ConfirmDialog` (`dialog_discard_listing_title`,
  `dialog_discard_listing_message`, `action_keep_editing`, `action_discard` → `navigateUp()`). Nothing entered: Back
  as usual.
- [ ] **Step 8: Remove** the old field cards, the pickup-hours card and the FAB. Expect to delete `cd_edit`,
  `label_pickup_hours_from_profile`, `label_pickup_hours_not_set` (after Task 11 stopped using them).
- [ ] **Step 9: `TODO.md`.** Remove `CreateListingScreen` from *Snackbars hold up the next event on other screens*.
  A new entry, with *Why deferred*: **Tab switches may stack up.** `navigateToTab`'s
  `popUpTo(graph.startDestinationId)` names Splash, which has already left the back stack, so it may never pop or save
  a tab. If so, leaving the Add tab and tapping it again opens an empty form with the half-filled one deeper in the
  stack. Check on a device first.
- [ ] **Step 10: Commit.** Subject: `Keep Create in reach and say what's missing`.

### Task 13: Create listing, the photo and AI

**Files:**
- Create: `K/presentation/grocery/createlisting/PhotoAiBlock.kt`
- Modify: `K/presentation/grocery/createlisting/CreateListingScreen.kt`, `CreateListingViewModel.kt`
- Modify: both strings files

**Interfaces:**
- Consumes: Tasks 7, 12.
- Produces:
  ```kotlin
  /** What AI suggested, normalised as ApplyAISuggestions applies it (category uppercased, expiry's first 10 chars). */
  @Immutable data class AiSuggestion(
      val title: String, val category: String, val expiryDate: String, val description: String, val notes: String
  )
  fun FoodAnalysisData.toSuggestion(): AiSuggestion
  /** The fields whose value equals a non-blank value of the suggestion. */
  fun AiSuggestion.filledFields(values: ListingFormValues): Set<ListingField>
  /** Title, description, notes and expiry blank or equal to [previous]'s; category blank or equal to [previous]'s. */
  fun ListingFormValues.isUntouched(previous: AiSuggestion?): Boolean
  ```
- Produces strings `label_photo_ai_hint`, `ai_filled_fields`, `ai_scores`, `action_change_photo`,
  `action_remove_photo`, `action_undo`, `ai_conflict_title`, `ai_conflict_message`, `action_keep_mine`,
  `action_use_ai_details`, `ai_failed_title`, `ai_failed_message`; the changed text of `label_add_photo`.

- [ ] **Step 1: ViewModel.** Delete the three `ShowSnackbar` sends in `analyzeImage` (success and failure) and
  `applyAISuggestions`. Nothing else changes.
- [ ] **Step 2: Strings.**
- [ ] **Step 3: Screen state**, all `rememberSaveable` (`listSaver`s of strings) **(Review Focus 2)**: `suggestion:
  AiSuggestion?` (the last applied), `undoValues: ListingFormValues?`, `asking: Boolean`, `handled: AiSuggestion?` (the
  last result reacted to).
- [ ] **Step 4: A result arrives.** A `LaunchedEffect(state.analysisResult)`: for a non-null result whose
  `toSuggestion()` differs from `handled`, set `handled`; if `values.isUntouched(suggestion)` → `undoValues = values`,
  send `ApplyAISuggestions`, `suggestion = new`; otherwise `asking = true`.
- [ ] **Step 5: The block**, a card in the form's `photoBlock` slot, the photo a `ListingThumbnailSize` image on
  `ThumbnailShape`, chosen by:
  - no photo → Task 12's button row, with `label_add_photo` and `label_photo_ai_hint`, one button with both as its
    name;
  - `isAnalyzing` → `label_analyzing_food` with an `AutoAwesome` icon and an `UpdatingBar`; Change and Remove;
  - `analysisError != null` → `ai_failed_title` in `error`, `ai_failed_message`; `retry` →
    `AddImage(selectedImageUri)`, Change;
  - `asking` → `ai_conflict_title` with the result's title, `ai_conflict_message`, outlined `action_keep_mine`
    (`asking = false`, `DismissAnalysis`) and filled `action_use_ai_details` (`undoValues = values`,
    `ApplyAISuggestions`, `suggestion = new`, `asking = false`) in one `EqualOrStackedRow`;
  - `suggestion?.filledFields(values)` not empty → `ai_filled_fields` with that count in `primary` with
    `AutoAwesome`, `ai_scores` from the last result when it's still there (confidence × 100, grade, freshness), then
    Change, Remove and `action_undo`;
  - otherwise → the photo with Change and Remove.

  Change → `ToggleImagePicker`; Remove → `ClearImage` (values and marks stay); Undo → send each of `undoValues`'
  fields through the change events, then clear `suggestion` and `undoValues`. Links are `primary` text buttons at
  least `MinTouchTarget` tall, in a `FlowRow` **(Review Focus 1)**. The old AI card, its stat chips and detail rows
  go, and with them the raw expiry date (finding 18).
- [ ] **Step 6: Marks.** `ListingFormFields(aiFilled = suggestion?.filledFields(values).orEmpty())`.
- [ ] **Step 7: Remove.** Expect to delete `label_ai_food_analysis`, `action_take_photo`, `label_ai_analyze_hint`,
  `label_stat_confidence`, `label_stat_quality`, `label_stat_freshness`, `action_enter_manually`, `action_apply_ai`,
  `snack_ai_detected`, `snack_ai_applied`, `snack_analysis_failed`.
- [ ] **Step 8: Commit.** Subject: `Let AI fill the listing form and mark what it filled`.

### Task 14: Create listing, the preview (finding 11)

**Files:**
- Modify: `K/presentation/grocery/createlisting/CreateListingScreen.kt`
- Modify: both strings files

**Interfaces:**
- Consumes: Tasks 5, 7, 12.
- Produces strings `title_preview`, `preview_no_description`.

- [ ] **Step 1: Strings.**
- [ ] **Step 2: Frame.** In preview: `ScreenTitleRow(title_preview, onBack = TogglePreview)`, the system Back does
  the same (today's `BackHandler`), and the bar keeps Create. The form and the preview each have their own
  `rememberScrollState()` **(Review Focus 2)**.
- [ ] **Step 3: Card.** Build a `Listing` from the state: the grocery's id, name, picture and location from
  `grocery` (blank when not loaded), `category` = the matching `FoodCategory` or `OTHER`, `quantity =
  toIntOrNull() ?: 0`, `imageUrl = selectedImageUri?.toString()`, `status = AVAILABLE`, `groceryHours =
  grocery?.hours`. Show `ListingCard(listing, showGroceryInfo = true, preview = true, categoryMissing =
  state.category.isBlank())` with no cart control and no heart.
- [ ] **Step 4: Text.** A `SectionCard(label_description)` with the description in full in `bodySmall`
  `onSurfaceVariant`, or `preview_no_description` italic; a `SectionCard(label_notes)` only when notes aren't blank.
- [ ] **Step 5: Create from the preview.** With `listingFormProblems` not empty: `TogglePreview`, `CreateListing`,
  set "create tried", then `scroll.showFirst(problems)` once the form is back. Otherwise `CreateListing`, spinning in
  the bar.
- [ ] **Step 6: Commit.** Subject: `Preview a listing as NGOs will see it`.
