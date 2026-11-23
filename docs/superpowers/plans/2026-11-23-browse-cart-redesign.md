# Browse and Cart Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild the path an NGO takes from Browse to a submitted pickup request (Browse, location
picker, listing details, Cart, pickup form), and fix findings 9, 16, 17, 18, 19 and 20.

**Architecture:**
- **Each task is one shared component or one screen.** Browse is one screen in three tasks: list, filter
  sheet and map.
- **Shared components come first** (Tasks 1–19). A component task also makes the one-for-one swaps its
  call sites need, so the app keeps compiling, and updates the `CLAUDE.md` paragraph that describes it.
- **Screens follow** (Tasks 20–27). A screen task also changes the screen's route in `NavGraph`.

**Tech Stack:** Kotlin 2.4.20, Jetpack Compose (BOM 2026.06.01) with Material 3 1.4.0, Navigation Compose
2.9.8, Hilt, maps-compose 8.3.0 on Maps SDK 20.0.0, Accompanist permissions. `minSdk` 26.

**Spec:** `docs/superpowers/specs/2026-11-23-browse-cart-redesign-design.md`. The approved mockups are in
`docs/superpowers/specs/2026-11-23-browse-cart-redesign/`. Where they differ, the spec wins.

**Path shorthand:** `K/` is `Mobile/app/src/main/java/com/clearchain/app/`, and `R/` is
`Mobile/app/src/main/res/`. "Both strings files" are `R/values/strings.xml` and
`R/values-vi/strings.xml`. Line numbers are from the start of the branch; earlier tasks may move them.

**Not in this plan:**
- **Tests, builds, lint, screenshots and reviews.** The repo has no automated tests, and the user asked
  for these steps to be left out. The spec's *Verification* section lists the checks for later.
- **The design-system artifact update.** It's published separately, with the user's OK.

## Global Constraints

- **UI only.** No change to any ViewModel, `*State`, `*Event`, use case, repository, API or DTO, except:
  - Task 21: `LocationPickerViewModel` uses `""` in place of `"Unknown"` (three places) and
    `"Profile Location"` (one)
  - Task 27: `CartViewModel.submitCheckout` formats one date
- **No literals.** The five screens' composables and the components in Tasks 2–19 contain no dp, colour
  or alpha literals when their task is done. (`SearchBar` and `ResultsCountAndSort` share a file with
  components this plan leaves alone.) Every other line a task changes follows the same rule.
  - A new token goes in `K/ui/theme/`, with a KDoc naming its design-system token in backticks, as the
    existing ones do. Values and names are in the spec's *Tokens to add*.
  - Existing tokens for existing values: 6dp `IconGap`, 8dp `ListGap`, 10dp `TileGap`, 12dp
    `CardPadding`, 14dp `DetailIconSize`, 16dp `ScreenHPadding`, 18dp `ControlIconSize`, 20dp
    `TitleIconSize`, 24dp `ActionIconButtonSize`, 1dp `BorderWidth`, 2dp rings `AvatarRingWidth`,
    disabled content `Alpha.Disabled`.
- **Strings.**
  - The exact text of every key a task names is in the spec's *Strings* tables.
  - Every new or changed string goes in both strings files. Counts use `<plurals>`; Vietnamese has only
    `other`.
  - A key a task leaves unused is deleted from both files, after a repo-wide search confirms nothing
    else uses it. Each task names the keys it should expect to delete.
- **Heights.** Controls use `heightIn(min = …)`, never a fixed height.
- **Every screen** works in light and dark, in English and Vietnamese (about 30% longer), at 360×640dp,
  and at font scale 2.0.
- **Screen-reader labels** say what the control does. A picture or avatar inside a control that already
  names itself is silent.
- **Cart calls keep their lock.** One runs at a time, the control that started it spins, the others wait,
  and Back is blocked until it settles.
- **Code style.** Star imports, no trailing commas, KDoc on every new declaration, `// ── Title ───`
  dividers padded to column 80 in sentence case, LF, 4-space indents, lines under 120 columns, no
  change-log comments.
- **Commits.** Each task ends with one commit on `ui/browse-cart`: a sentence-case imperative subject, a
  short body, and
  ```
  Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
  ```

## Review Focus

The user asked for no test steps. So each line below is written as an explicit requirement inside the
task that owns the code, marked **(Review Focus N)**.

1. **Font scale 2.0 in Vietnamese at 360dp.** Nothing clips:
   - the count row and the area row wrap (Tasks 2, 22)
   - the wheels and the stepper grow (Tasks 6, 11)
   - the bottom bar wraps (Task 17)
   - the picker's controls scroll (Task 21)
   - the pop-up's cart control moves below its text (Task 24)
2. **A removal that fails, or that takes the control's item away.** The dialog closes when the call ends
   either way, and survives the control turning back into "Add" under it (Tasks 12, 13, 25, 26).
3. **Coming back to a screen.** Browse doesn't reopen the picker and the picker isn't locked (Task 21).
   Listing details keeps its content and carts don't stack up (Task 25). Cart reloads once and keeps its
   list (Task 26).
4. **No location.** None saved, permission refused, or a place with no name: the picker and Browse always
   offer a way on, and never show "Unknown" (Tasks 21, 22).
5. **Missing data.** No expiry date, no hours, no pickup window, a fractional `maxQuantity`: the line is
   left out, and nothing prints "N/A", "null" or "3.0" (Tasks 16, 19, 25–27).

---

## Shared components

### Task 1: `DateTimeUtils.formatDate`

**Files:**
- Modify: `K/util/DateTimeUtils.kt:12-26`
- Modify: `CLAUDE.md` (*Form pieces*)

**Interfaces:**
- Produces: `DateTimeUtils.formatDate(isoDate: String): String`, same signature.

- [ ] **Step 1: Rework it (finding 18).** Parse `isoDate.take(10)` as a `LocalDate`, and format it with
  `DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())`: "Nov 17, 2026"
  in English, "17 thg 11, 2026" in Vietnamese. Input it can't parse comes back unchanged. Build the
  formatter per call, because the default locale moves with the app's language. Delete
  `DISPLAY_DATE_FORMAT`. `formatTime`, `formatDateTime` and `getTimeAgo` don't change.

- [ ] **Step 2: `CLAUDE.md`.** A **Dates** item: shown through `formatDate`, in the locale's order.

- [ ] **Step 3: Commit.** Subject: `Write dates in the language's own order`.

### Task 2: `ResultsCountAndSort`

**Files:**
- Modify: `K/presentation/components/FilterComponents.kt:428-467`
- Modify the call in: `K/presentation/admin/transactions/TransactionsScreen.kt:113`,
  `K/presentation/admin/verification/VerificationQueueScreen.kt:183`,
  `K/presentation/grocery/managerequests/ManageRequestsScreen.kt:114`,
  `K/presentation/grocery/mylistings/MyListingsScreen.kt:225`,
  `K/presentation/ngo/inventory/InventoryScreen.kt:159`,
  `K/presentation/ngo/myrequests/MyRequestsScreen.kt:167`,
  `K/presentation/ngo/browselistings/BrowseListingsScreen.kt:252`,
  `K/presentation/ngo/cart/CartScreen.kt:95`
- Modify: both strings files

**Interfaces:**
- Produces:
  ```kotlin
  @Composable
  fun ResultsCountAndSort(
      count: Int,
      @PluralsRes countLabel: Int,
      selectedSort: SortOption,
      onSortSelected: (SortOption) -> Unit,
      sortOptions: List<SortOption>,
      modifier: Modifier = Modifier,
      countText: String? = null,
      leadingContent: (@Composable RowScope.() -> Unit)? = null
  )
  ```
- Produces plurals `n_listings`, `n_items`, `n_requests`, `n_organizations`, `n_transactions`.

- [ ] **Step 1: Add the five plurals.**

- [ ] **Step 2: Rework it (finding 20).** `countLabel` replaces `itemName`; the text is
  `countText ?: pluralStringResource(countLabel, count, count)`. The outer `Row` becomes a `FlowRow` with
  `Arrangement.SpaceBetween`, `ListGap` between lines and its items centred. **(Review Focus 1)** The
  count keeps its natural width, so when it and the sort pill don't fit, the sort moves below.

- [ ] **Step 3: Move the callers.** My listings and Browse: `n_listings`. Both request lists:
  `n_requests`. Inventory and Cart: `n_items`. Verify: `n_organizations`. History: `n_transactions`. Each
  existing `countText` stays.

- [ ] **Step 4: Commit.** Subject: `Translate list counts and let their row wrap`.

### Task 3: `SearchBar`

**Files:**
- Modify: `K/presentation/components/FilterComponents.kt:40-113`

**Interfaces:**
- The signature doesn't change.

- [ ] **Step 1: Let it grow.** `heightIn(min = ControlHeight)` in place of `height`; its inner row fills
  the width and takes the same minimum height. The 1.dp border becomes `BorderWidth`, and the 24.dp clear
  button `FieldEndButtonSize`.

- [ ] **Step 2: Commit.** Subject: `Let the search field grow with large text`.

### Task 4: `OptionalFieldLabel`

**Files:**
- Modify: `K/presentation/components/OptionalFieldLabel.kt`
- Modify the label in: `K/presentation/ngo/cart/CartPickupScreen.kt:345`,
  `K/presentation/shared/requestdetail/RequestDetailScreen.kt:1796`
- Modify: both strings files

**Interfaces:**
- The signature doesn't change.
- Produces: `label_optional`, and `label_comments` (renamed from `label_comments_optional`).

- [ ] **Step 1: Strings.** Add `label_optional`. Rename `label_comments_optional` to `label_comments` with
  its new text, and point `RequestDetailScreen` at it, so the rating dialog doesn't say it twice.

- [ ] **Step 2: Rework it (finding 19).** It appends `stringResource(R.string.label_optional)`, read before
  `buildAnnotatedString`, in the same italic. Delete `OptionalSuffixRegex`; the text is used as given.

- [ ] **Step 3: The pickup form's notes card** uses `R.string.label_notes`. Delete `label_notes_optional`.

- [ ] **Step 4: Commit.** Subject: `Translate the optional mark and say it once`.

### Task 5: `DatePickerField`

**Files:**
- Modify: `K/presentation/components/DatePickerField.kt:35-161`
- Modify: `K/presentation/components/ClearChainTextField.kt:192-208` (beside `clearButtonLabel`)
- Modify: `K/ui/theme/Spacing.kt`, `CLAUDE.md` (*Form pieces*)

**Interfaces:**
- Consumes: `formatDate` (Task 1).
- Produces: `@Composable internal fun pickerFieldName(label: String, shown: String): String`, and token
  `LabelGap`. `DatePickerField`'s signature doesn't change.

- [ ] **Step 1: `pickerFieldName`** joins the field's own `label`, or else `LocalFieldLabel.current`, with
  `shown` by ", ". It leaves out whichever is blank.

- [ ] **Step 2: The field** shows `DateTimeUtils.formatDate(value)`. The value it takes and returns stays
  ISO. The clickable box has `Role.Button` and the content description
  `pickerFieldName(label, <value or placeholder shown>)`; the inner text clears its semantics. The clear
  button stays its own node. The 4.dp gaps become `LabelGap` and the 14.dp icons `DetailIconSize`.

- [ ] **Step 3: `CLAUDE.md`.** A **Picker fields** item: date and time fields are named by their label,
  then their value.

- [ ] **Step 4: Commit.** Subject: `Show picked dates as dates and name the date field`.

### Task 6: `WheelTimePicker`

**Files:**
- Modify: `K/presentation/components/WheelTimePicker.kt`
- Modify: `K/ui/theme/Dimens.kt`, `K/ui/theme/Alpha.kt`, both strings files

**Interfaces:**
- `WheelTimePicker`'s signature doesn't change. `NumberWheel` gains `label: String` after
  `onSelectedChange`; only `WheelTimePicker` calls it.
- Produces tokens `WheelRowHeight`, `WheelMinWidth` and `Alpha.WheelHighlight`, and strings
  `cd_wheel_hour` and `cd_wheel_minute`.

- [ ] **Step 1: Add the tokens and strings.** The highlight's 10.dp corners become `ButtonShape`, the 8.dp
  beside the colon `ListGap`, and the unselected rows' 0.5 `Alpha.Placeholder`.

- [ ] **Step 2: Size (Review Focus 1).** A row is the larger of `WheelRowHeight` and the scaled line height
  of `headlineSmall`. The wheel's height, its padding and the highlight follow it. A wheel is at least
  `WheelMinWidth` wide and never wraps its two digits.

- [ ] **Step 3: Semantics.** Each wheel is one node: content description `label`, state description
  `format(selected)`, `progressBarRangeInfo` over the value indices with one step per value, and
  `setProgress` that calls `onSelectedChange` with the value at the rounded index. When `selected` changes
  and the wheel isn't being dragged, it scrolls to it.

- [ ] **Step 4: Commit.** Subject: `Name the time wheels and let them grow with the text`.

### Task 7: `TimePickerField`

**Files:**
- Modify: `K/presentation/components/TimePickerField.kt:27-147`

**Interfaces:**
- Consumes: `pickerFieldName`, `LabelGap` (Task 5).
- Produces:
  ```kotlin
  @Composable
  fun TimePickerField(
      value: String,
      onTimeSelected: (String) -> Unit,
      label: String,
      modifier: Modifier = Modifier,
      placeholder: String = "",
      isOptional: Boolean = false,
      isError: Boolean = false,
      errorMessage: String? = null,
      enabled: Boolean = true,
      hours: List<Int> = FULL_HOURS,
      minutesForHour: (Int) -> List<Int> = { FULL_MINUTES },
      dialogTitle: String = stringResource(R.string.label_select_time),
      fieldHeight: Dp = ControlHeight,
      fieldShape: Shape = ShapeMedium,
      clearLabel: String? = null
  )
  ```
  Every existing caller uses named arguments, and none needs a change.

- [ ] **Step 1: The field** is named as Task 5's is, and shows `placeholder` when `value` is blank. Literals
  become `LabelGap` and `DetailIconSize`.

- [ ] **Step 2: The dialog** uses `dialogTitle`, `hours` and `minutesForHour`. It starts on the value's hour
  when `hours` has it, otherwise on the first, and on its minute the same way, as
  `CartPickupScreen.PickupTimeDialog` does today. With no `hours`, the field doesn't open.

- [ ] **Step 3: Commit.** Subject: `Let the time field offer a limited range`.

### Task 8: `ClearChainSnackbarHost`

**Files:**
- Modify: `K/presentation/components/ClearChainSnackbarHost.kt`
- Modify: `CLAUDE.md` (*Shell pieces*, Snackbars), `TODO.md` (*Bugs*)

**Interfaces:**
- Produces, beside the host (Tasks 21, 22 and 25–27 use it):
  ```kotlin
  /** Shows [message] without waiting for it, in place of the snackbar on screen. */
  fun CoroutineScope.launchSnackbar(hostState: SnackbarHostState, message: String): Job
  ```

- [ ] **Step 1: Add `launchSnackbar`.** It launches a coroutine that dismisses
  `hostState.currentSnackbarData` and then calls `showSnackbar(message)`. Its KDoc says why: the screens'
  event channels have no buffer, so a collector that waits for a snackbar holds up the next event.

- [ ] **Step 2: `CLAUDE.md`.** Event collectors show snackbars with `launchSnackbar`, for the same reason.

- [ ] **Step 3: `TODO.md`.** A new entry, "Snackbars hold up the next event on other screens": what happens,
  that the fix is `launchSnackbar`, and the files under `presentation/` whose collectors call
  `showSnackbar(` today, leaving out the five screens this branch changes.

- [ ] **Step 4: Commit.** Subject: `Add a snackbar helper that doesn't hold up events`.

### Task 9: `ClearChainMap`

**Files:**
- Create: `K/presentation/components/ClearChainMap.kt`
- Modify: `K/ui/theme/Theme.kt`, `K/ui/theme/Dimens.kt`, `CLAUDE.md` (*Shell pieces*)
- Modify: `K/presentation/components/BrandScaffold.kt:54, 74` (one-for-one swap)

**Interfaces:**
- Produces:
  ```kotlin
  /** Whether this scheme is the dark one; Settings can differ from the system. */
  val ColorScheme.isDark: Boolean        // Theme.kt

  @Composable
  fun ClearChainMap(
      cameraPositionState: CameraPositionState,
      modifier: Modifier = Modifier,
      gesturesEnabled: Boolean = true,
      onMapClick: ((LatLng) -> Unit)? = null,
      content: @Composable @GoogleMapComposable () -> Unit
  )

  @Composable
  @GoogleMapComposable
  fun SearchAreaCircle(center: LatLng, radiusKm: Int)

  fun searchAreaZoom(radiusKm: Int, latitude: Double, mapSize: Dp): Float
  ```
- Produces token `MapCircleStroke`.

- [ ] **Step 1: `ColorScheme.isDark`** holds `BrandScaffold`'s luminance test and its `DARK_LUMINANCE`.
  `BrandScaffold` uses it.

- [ ] **Step 2: `ClearChainMap` (finding 9)** wraps `GoogleMap` with
  `mapColorScheme = if (isDark) ComposeMapColorScheme.DARK else ComposeMapColorScheme.LIGHT`, no zoom or
  my-location buttons, and all gestures on or off by `gesturesEnabled`. Never `FOLLOW_SYSTEM`.

- [ ] **Step 3: `SearchAreaCircle`** has a `primary` stroke of `MapCircleStroke` in pixels, and a `primary`
  fill at `Alpha.TileTint`.

- [ ] **Step 4: `searchAreaZoom`** is the zoom at which the circle's diameter, with 15% to spare, fills
  `mapSize`, the map's smaller side:
  `log2(156543.03392 * cos(latitude in radians) * mapSize.value / (2 * radiusKm * 1000 * 1.15))`, kept
  between 2 and 18. The first constant is metres per dp at zoom 0 on the equator. Both get named `const`s.

- [ ] **Step 5: `CLAUDE.md`.** A **Maps** item: every map is a `ClearChainMap`, which follows the app's
  theme, and a search area is framed with `searchAreaZoom`.

- [ ] **Step 6: Commit.** Subject: `Add a map that follows the app's theme`.

### Task 10: `GroceryPinContent`

**Files:**
- Modify: `K/presentation/components/GroceryPinContent.kt`
- Modify: `K/ui/theme/Dimens.kt`, `K/ui/theme/Color.kt`

**Interfaces:**
- The signature doesn't change.
- Produces tokens `MapPinSize`, `MapPinBadgeSize` and `OverlayElevation`. `LabelGap` is Task 5's.

- [ ] **Step 1: Tokens.** 44.dp `MapPinSize`, 18.dp `MapPinBadgeSize`, the 2.dp ring `AvatarRingWidth`,
  `Color.White` `OnBrandGradient` (its KDoc widens to rings on photos and maps), the elevation
  `OverlayElevation`, and the 4.dp insets and offsets `LabelGap`.

- [ ] **Step 2: Commit.** Subject: `Build the grocery pin from tokens`.

### Task 11: `ClearChainQuantityStepper`

**Files:**
- Modify: `K/presentation/components/ClearChainQuantityStepper.kt`
- Modify the call in: `K/presentation/components/ListingCartAction.kt:123`,
  `K/presentation/ngo/cart/CartScreen.kt:264`
- Modify: `K/ui/theme/Dimens.kt`, `K/ui/theme/Alpha.kt`, both strings files

**Interfaces:**
- Produces:
  ```kotlin
  @Composable
  fun ClearChainQuantityStepper(
      quantity: Int,
      unit: String,
      itemName: String,
      canIncrement: Boolean,
      enabled: Boolean,
      onDecrement: () -> Unit,
      onIncrement: () -> Unit,
      modifier: Modifier = Modifier,
      canDecrement: Boolean = quantity > 1,
      loading: Boolean = false
  )
  ```
- Produces tokens `QuantityMinWidth` and `Alpha.StepperBorder`, and strings `cd_cart_decrease` and
  `cd_cart_increase`.

- [ ] **Step 1: Add the tokens and strings.**

- [ ] **Step 2: Rework it (finding 17).**
  - `expanded` and `buttonSize` go. "−" and "+" are `ControlHeight` circles, both `primary`, with the
    border at `Alpha.StepperBorder`. "−" is on only when `canDecrement`.
  - Names: `cd_cart_decrease` and `cd_cart_increase` with `itemName`. The quantity is a polite live
    region. Delete `cart_decrease` and `cart_increase`.
  - **(Review Focus 1)** The quantity box has a minimum height and grows with the text.

- [ ] **Step 3: The two callers** pass `itemName` (`listing.title`, `item.title`) and drop the removed
  arguments.

- [ ] **Step 4: Commit.** Subject: `Stop the quantity stepper at one and name its buttons`.

### Task 12: `RemoveFromCartDialog`

**Files:**
- Create: `K/presentation/components/RemoveFromCartDialog.kt`
- Modify: both strings files

**Interfaces:**
- Consumes: `ConfirmDialog`, `DismissWhenFinished` (existing).
- Produces:
  ```kotlin
  @Composable
  fun RemoveFromCartDialog(itemName: String, loading: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit)
  ```
- Produces strings `dialog_remove_from_cart_title` and `dialog_remove_from_cart_message`.

- [ ] **Step 1: Build it (finding 17).** A destructive `ConfirmDialog` with the delete icon, the two
  strings, confirm label `cart_remove`, dismiss label `cancel` and `confirmLoading = loading`.
  **(Review Focus 2)** It calls `DismissWhenFinished(loading, onDismiss)` itself, so it closes when the
  call ends, whether it worked or not.

- [ ] **Step 2: Commit.** Subject: `Add a dialog that asks before removing from the cart`.

### Task 13: `ListingCartAction`

**Files:**
- Modify: `K/presentation/components/ListingCartAction.kt:68-171`
- Modify: both strings files, `CLAUDE.md` (*Shell pieces*)

**Interfaces:**
- Consumes: Tasks 11 and 12, `OverlayElevation` (Task 10).
- Produces:
  ```kotlin
  /** Whether a cart control shows its stepper. Hoist it when the layout around it depends on that. */
  @Stable
  class CartActionState {
      var expanded: Boolean by mutableStateOf(false)
          internal set
  }

  @Composable
  fun rememberCartActionState(listingId: String): CartActionState
  ```
  `ListingCartAction` keeps its parameters and adds `modifier: Modifier = Modifier`,
  `state: CartActionState = rememberCartActionState(listing.id)` and `overPhoto: Boolean = true`.
- Produces strings `cart_add_short`, `cd_add_to_cart`, `cd_cart_quantity` and `cd_cart_remove`, and the
  changed text of `snack_item_added`. `cart_add_to_cart` is unused until Task 25, which needs it.

- [ ] **Step 1: Add and change the strings.**

- [ ] **Step 2: Three forms (finding 16)**, as the spec's *Cart control* describes:
  - **Not in the cart:** the labelled Add button, named `cd_add_to_cart`.
  - **In the cart, collapsed:** the same shape with a cart icon and "3 kg", named `cd_cart_quantity`.
  - **Expanded:** the stepper and the bin, named `cd_cart_remove`, which opens `RemoveFromCartDialog`.

  Button and chip share one private composable: `surface`, `ButtonShape`, `BorderWidth` `outlineVariant`,
  at least `ControlHeight` × `QuantityMinWidth`, and `OverlayElevation` only when `overPhoto`.

- [ ] **Step 3: State.** Expanding after an add and collapsing on an outside touch work as today, through
  `CartActionState`. **(Review Focus 2)** Whether the dialog is open is held outside the three forms, so it
  survives the item leaving the cart.

- [ ] **Step 4: `CLAUDE.md`.** A **Cart controls** item: removing always asks, "−" stops at 1, and where the
  controls live.

- [ ] **Step 5: Commit.** Subject: `Label the cart control and ask before removing`.

### Task 14: `ProductThumbnail`

**Files:**
- Modify: `K/presentation/components/ProductThumbnail.kt`
- Modify: `K/ui/theme/Dimens.kt`, `K/ui/theme/Shape.kt`

**Interfaces:**
- The signature doesn't change; `size` defaults to `ThumbnailSize`.
- Produces tokens `ThumbnailSize` and `ThumbnailShape`.

- [ ] **Step 1: Tokens.** 48.dp `ThumbnailSize`, the 8.dp corners `ThumbnailShape`, and the 20.dp icon
  `TitleIconSize`.

- [ ] **Step 2: Commit.** Subject: `Build the product thumbnail from tokens`.

### Task 15: `OverlayAvatar`

**Files:**
- Modify: `K/presentation/components/AvatarHeader.kt:121-164`
- Modify: `K/ui/theme/Dimens.kt`, both strings files, `CLAUDE.md` (*Shell pieces*, Avatars)

**Interfaces:**
- The signature doesn't change; `size` defaults to `OverlayAvatarSize`.
- Produces token `OverlayAvatarSize` and string `cd_open_profile_of`.

- [ ] **Step 1: Name it.** With `onClick`, it's one button named `cd_open_profile_of`, and neither the
  picture nor the initial is read, as `AvatarImage` does with `clickLabel`. Without it, it's silent.

- [ ] **Step 2: Tokens.** `OverlayAvatarSize`, `AvatarRingWidth`, `OnBrandGradient`, `OverlayElevation`.

- [ ] **Step 3: `CLAUDE.md`.** The Avatars item covers it.

- [ ] **Step 4: Commit.** Subject: `Name the avatar on a photo by what it opens`.

### Task 16: `ListingCard`

**Files:**
- Modify: `K/presentation/components/ListingCard.kt`
- Modify: `K/ui/theme/Dimens.kt`, `K/ui/theme/Color.kt`, `K/ui/theme/Alpha.kt`, both strings files

**Interfaces:**
- `ListingCard`'s signature doesn't change. `daysUntil`, `expiryTextColor`, `expiryLabel`,
  `ExpiryUrgencyBanner` and `FoodImagePlaceholder` keep theirs; Tasks 19 and 24–27 use them.
- Produces `internal fun listingHours(listing: Listing): String?`: `groceryHours`, or else "start - end"
  from the listing's own window, or null when neither is there **(Review Focus 5)**.
- Produces tokens `ListingPhotoHeight`, `PhotoPlaceholderIconSize`, `BadgeIconSize`,
  `Alpha.PhotoPlaceholder` and `ExpiryColors.OnBanner`, string `listing_by_grocery`, and the changed text
  of `distance_km_away`.

- [ ] **Step 1: Add the tokens and strings.**

- [ ] **Step 2: Rework it**, as the spec's *Listing card* describes:
  - **Quantity** with `Icons.Default.Scale`.
  - **Title and category** in a `FlowRow`. The title loses `maxLines`; the two-line description preview
    stays.
  - **Pickup row** from `listingHours`, left out when it's null. Delete `listing_pickup_from`.
  - **Grocery line** (with `showGroceryInfo`), in place of the location row: storefront icon, then
    `listing_by_grocery` (or the name alone when there's no location) and `distance_km_away`, joined by
    " · ", in `onSurfaceVariant`. It wraps.
  - **Distance badge** elsewhere: `distance_km_away`.
  - **Photo:** no content description. Its own corner clip goes, because the card clips already.

- [ ] **Step 3: Commit.** Subject: `Name the grocery on listing cards and let them wrap`.

### Task 17: `BottomActionBar`

**Files:**
- Create: `K/presentation/components/BottomActionBar.kt`
- Modify: `K/presentation/components/BrandScaffold.kt:406-408` (visibility only)
- Modify: `K/presentation/navigation/NavGraph.kt:79-116` (`SystemBarInsets` and `destination`)
- Modify: `CLAUDE.md` (*Shell pieces*, *System bars*)

**Interfaces:**
- Produces:
  ```kotlin
  @Composable
  fun BottomActionBar(modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit)
  ```
  and `SystemBarInsets.StatusBar`. `KeyboardOrNavigationBar` becomes `internal`.

- [ ] **Step 1: The bar** is `surface` with a `BorderWidth` `outlineVariant` top edge. Inside, it pads
  `ScreenHPadding` at the sides and `ListGap` above and below, and then for `KeyboardOrNavigationBar`, so
  its surface fills the inset below it and it rides above the keyboard. **(Review Focus 1)** Content is a
  `FlowRow` with `ListGap` both ways and its items centred.

- [ ] **Step 2: Its KDoc gives the pattern Tasks 21, 25 and 27 use:**
  `Scaffold(contentWindowInsets = KeyboardOrNavigationBar, snackbarHost = { ClearChainSnackbarHost(…) },
  bottomBar = { … })`, with the content padded by the scaffold's padding. Without a bar, the content then
  keeps clear of the navigation bar and the keyboard.

- [ ] **Step 3: `SystemBarInsets.StatusBar`** pads the status bar only: "Pads for the status bar; the
  screen's bottom action bar runs behind the navigation bar". No route uses it yet.

- [ ] **Step 4: `CLAUDE.md`.** A **Bottom action bars** item, and the new inset kind with its three routes
  (listing details, location picker, pickup form).

- [ ] **Step 5: Commit.** Subject: `Add a bottom action bar`.

### Task 18: `EqualOrStackedRow`

**Files:**
- Create: `K/presentation/components/EqualOrStackedRow.kt`

**Interfaces:**
- Produces:
  ```kotlin
  /** Children share the width when each fits its share on one line; otherwise each takes a full row. */
  @Composable
  fun EqualOrStackedRow(modifier: Modifier = Modifier, content: @Composable () -> Unit)
  ```

- [ ] **Step 1: Build it** as a `Layout` with `ListGap` between children. It compares each child's max
  intrinsic width with its equal share of the width, and measures every child at the width it ends up with.

- [ ] **Step 2: Commit.** Subject: `Add a row that stacks when its children don't fit`.

### Task 19: `CartItemNotes`

**Files:**
- Create: `K/presentation/ngo/cart/CartItemNotes.kt`
- Modify: both strings files

**Interfaces:**
- Consumes: `daysUntil` (Task 16's file).
- Produces, for Tasks 26 and 27:
  ```kotlin
  /** Why a cart item can't be requested as it is. */
  internal sealed interface CartItemNote {
      data object Expired : CartItemNote
      data object Unavailable : CartItemNote
      data object NoneLeft : CartItemNote
      data class OnlyLeft(val quantity: String) : CartItemNote
      data class Other(val reason: String) : CartItemNote
  }

  internal fun CartItemData.note(): CartItemNote?

  @Composable
  internal fun CartItemNote.text(unit: String): String

  /** Says what stops [group] from being requested; draws nothing when no item is noted. */
  @Composable
  internal fun FixMarkedItemsLine(group: CartGroupData, modifier: Modifier = Modifier)
  ```
- Produces strings `cart_note_only_left`, `cart_note_none_left`, `cart_note_unavailable` and
  `cart_fix_marked`.

- [ ] **Step 1: Add the strings.**

- [ ] **Step 2: `note()`**, in this order, ignoring case in `status`:
  1. `isValid`: null.
  2. `status` is `expired`, or `daysUntil(expiryDate) < 0`: `Expired`.
  3. `status` isn't `open`: `Unavailable`.
  4. `maxQuantity <= 0`: `NoneLeft`.
  5. `requestedQuantity > maxQuantity`: `OnlyLeft`, with the number written without a trailing ".0"
     **(Review Focus 5)**.
  6. Otherwise `Other(invalidReason)`, or null when that's blank.

- [ ] **Step 3: `text()`** uses `listing_expired_label` and the three `cart_note_*` strings.

- [ ] **Step 4: `FixMarkedItemsLine`** is an info icon and `cart_fix_marked` for the number of noted items,
  `bodySmall` in `onSurfaceVariant`, wrapping.

- [ ] **Step 5: Commit.** Subject: `Work out why a cart item can't be requested`.

---

## Screens

### Task 20: NGO dashboard map

**Files:**
- Modify: `K/presentation/ngo/NgoDashboardScreen.kt:395-407`

**Interfaces:**
- Consumes: `ClearChainMap` (Task 9).

- [ ] **Step 1: The mini-map** uses `ClearChainMap(gesturesEnabled = false)` (finding 9). Its markers, zoom
  and badge don't change.

- [ ] **Step 2: Commit.** Subject: `Follow the app's theme on the dashboard map`.

### Task 21: Location picker

**Files:**
- Modify: `K/presentation/ngo/locationpicker/LocationPickerScreen.kt` (the screen; in the ViewModel only
  lines 260, 314 and 316)
- Modify: `K/presentation/ngo/browselistings/BrowseListingsScreen.kt:65-73, 105-130, 177-200` (the call
  site: from a dialog to a route)
- Modify: `K/presentation/navigation/NavGraph.kt:298-308`
- Modify: `K/ui/theme/Dimens.kt`, both strings files

**Interfaces:**
- Consumes: `launchSnackbar` (Task 8), Task 9, `MapPinSize` and `OverlayElevation` (Task 10), Task 17,
  `EqualOrStackedRow` (Task 18).
- Produces:
  ```kotlin
  @Composable
  fun LocationPickerScreen(
      onLocationSelected: () -> Unit,
      onNavigateBack: () -> Unit,
      viewModel: LocationPickerViewModel = hiltViewModel()
  )
  ```
- Produces token `MapMinHeight`, string `location_radius_value`, and the changed text of
  `location_picker_title`, `location_search_radius`, `location_current`, `location_profile` and
  `label_selected_location`.

- [ ] **Step 1: ViewModel strings (finding 20).** `"Unknown"` (twice in line 314, once in 316) and
  `"Profile Location"` (line 260) become `""`. Nothing else in the ViewModel changes.

- [ ] **Step 2: Frame.** Task 17's `Scaffold`, then `ScreenTitleRow` with Back, off while saving. The title
  row also shows while `isInitializing`. Snackbars use `launchSnackbar`.

- [ ] **Step 3: Body**, top to bottom as the spec's *Location picker* describes:
  - **Search field** with `UpdatingBar`.
  - **Map and controls** in a `BoxWithConstraints`: the map takes `weight(1f)` with `shapes.medium`
    corners, over the controls. The controls scroll inside
    `heightIn(max = maxHeight - MapMinHeight - ListGap)` **(Review Focus 1)**. The map is never inside a
    scroll.
  - **On the map:** `SearchAreaCircle`, the `MapPinSize` pin with no description, and the place label: a
    `surface` pill (`ButtonShape`, `OverlayElevation`) with the inline spinner or a pin icon, in a polite
    live region. It says the place name, or `label_selected_location` when there's a spot with no name
    **(Review Focus 4)**, or `location_move_to_select` when there's no spot.
  - **Radius:** a `SectionCard` with `location_search_radius`, `location_radius_value` beside it, the
    slider, and its two ends. The slider's content description is `location_search_radius` and its state
    description `location_radius_value`.
  - **Buttons:** "Use my location" and, with a profile location, "Use our address", in an
    `EqualOrStackedRow`.

- [ ] **Step 4: Bar.** "Choose this location", off while GPS loads or with no spot, spinning while it saves.

- [ ] **Step 5: Suggestions.** While `showSuggestions`, an opaque `background` list covers the body, and the
  bar is left out. Rows are at least `MinTouchTarget` tall. Picking one clears the focus. The map stays
  composed.

- [ ] **Step 6: Camera.** `hasSpot` is latitude or longitude not 0. With one, the camera uses
  `searchAreaZoom`, replacing `getZoomForRadius`. Without one, it starts on the whole US (39.8, −98.6 at
  zoom 3), and `onMapCenterChanged` is called only once the user has moved the map
  (`cameraMoveStartedReason == GESTURE`) **(Review Focus 4)**. The radius effect runs only with a spot.

- [ ] **Step 7: Refused permission (Review Focus 4).** `rememberPermissionState`'s `onPermissionResult`
  calls `viewModel.autoDetectLocation(context, geocoder)` when it's refused, and clears `pendingGps`.
  `autoDetectLocation` returns at once unless it's still detecting, and without the permission it ends
  detecting and sends its message.

- [ ] **Step 8: Route and call site.**
  - `Screen.LocationPicker` uses `SystemBarInsets.StatusBar`. Both callbacks are
    `navController.navigateUp()`. A fresh entry means a fresh ViewModel, so it's never locked
    **(Review Focus 3)**.
  - In Browse, the dialog and `showLocationSheet` go. The pin button and the empty state's "Change
    location" navigate to `Screen.LocationPicker.route`. With `!isCheckingLocation && !isLocationSet`,
    Browse navigates there once, guarded by a `rememberSaveable` flag **(Review Focus 3)**.

- [ ] **Step 9: Commit.** Subject: `Open the location picker as a full screen`.

### Task 22: Browse list

**Files:**
- Modify: `K/presentation/ngo/browselistings/BrowseListingsScreen.kt` (everything except
  `GroceryMapView`, `GroceryPinPopup` and `AdvancedFilterSheet`)
- Modify: both strings files

**Interfaces:**
- Consumes: Tasks 2, 8, 13, 16 and 21.
- Produces strings `browse_area`, `browse_choose_area`, `cd_search_area`, `cd_show_map`, `cd_show_list`,
  `cd_open_filters`, `cd_open_filters_active`, `empty_no_location_title` and `action_choose_location`, and
  the changed text of `msg_choose_location` and `snack_new_listing`.

- [ ] **Step 1: Add and change the strings. Snackbars use `launchSnackbar`.**

- [ ] **Step 2: Header.** The search row keeps the cart and filter buttons; the pin button and the List/Map
  `FilterChipsRow` go. Below it, a `FlowRow` with `ListGap` both ways **(Review Focus 1)**:
  - **Area button** (`weight(1f)`): `surfaceVariant`, `ButtonShape`, at least `ControlHeight`, a `primary`
    pin, `browse_area` in `labelSmall` SemiBold that wraps, and a down arrow. It opens the picker. Named
    `cd_search_area` with the click label `cd_change_location`. With no location it says
    `browse_choose_area`. With a blank name it uses `label_selected_location` **(Review Focus 4)**.
  - **View switch:** `ClearChainOutlinedButton`, "Map" with `Icons.Default.Map` or "List" with
    `Icons.AutoMirrored.Filled.ViewList`, named `cd_show_map` or `cd_show_list`, sending `ToggleMapView`.

- [ ] **Step 3: Filter button.** Named `cd_open_filters`, or `cd_open_filters_active` when filters are on.
  Its badge clears its semantics.

- [ ] **Step 4: States**, in this order, for both views (the map shows `Loading`, `Error` and the
  no-location state in its place):
  1. `isCheckingLocation`: `Loading`.
  2. `!isLocationSet`: `Empty` with the place icon, `empty_no_location_title`, `msg_choose_location` and
     `action_choose_location`, which opens the picker.
  3. The existing ones, unchanged.

- [ ] **Step 5: List.** Cards pass `onClick` instead of `Modifier.clickable`. The save heart uses
  `ActionIconButtonSize` and `ControlIconSize`. `ListGap` between cards.

- [ ] **Step 6: Commit.** Subject: `Show the search area on Browse and translate its header`.

### Task 23: Browse filter sheet

**Files:**
- Modify: `K/presentation/ngo/browselistings/BrowseListingsScreen.kt` (`AdvancedFilterSheet`)
- Modify: both strings files

**Interfaces:**
- Produces string `filters_show_listings`, and the changed text of `advanced_filters` and
  `saved_listings`.

- [ ] **Step 1: The sheet.** The header is a `FlowRow`, so Clear all drops below the title when they don't
  fit. The saved chip's 16.dp icon becomes `ControlIconSize` and the 8.dp gaps `ListGap`. The button is
  `filters_show_listings` with the current view's count: `filteredListings.size`, or in the map view the
  number of `mapFilteredListings` that have coordinates. It still closes the sheet. The sections stay as
  they are.

- [ ] **Step 2: Commit.** Subject: `Say what the Browse filter button shows`.

### Task 24: Browse map

**Files:**
- Modify: `K/presentation/ngo/browselistings/BrowseListingsScreen.kt` (`GroceryMapView`,
  `GroceryPinPopup`)
- Modify: `K/ui/theme/Dimens.kt`, both strings files

**Interfaces:**
- Consumes: Tasks 9 and 10, `ListingCartAction` with `CartActionState` and `overPhoto = false` (Task 13),
  `ProductThumbnail` (Task 14), `cd_open_profile_of` (Task 15), and `expiryLabel`, `expiryTextColor`,
  `daysUntil` (Task 16).
- Produces token `MapDotSize`, and strings `cd_center_on_area`, `cd_search_area_center` and
  `cd_grocery_pin`.

- [ ] **Step 1: Add the token and strings.**

- [ ] **Step 2: Map.** `ClearChainMap`, `SearchAreaCircle` around the saved location, and the camera from
  `searchAreaZoom` with the box's smaller side. It moves when the location or radius changes. The
  Ho Chi Minh City fallback goes, since the map only shows with a location.
  - **Dot:** a `MarkerComposable` of `MapDotSize`, `primary` with an `AvatarRingWidth` `OnBrandGradient`
    ring, centred on its position, under the pins, named `cd_search_area_center`. It replaces the azure
    marker.
  - **Pins:** named `cd_grocery_pin`.

- [ ] **Step 3: Overlays.**
  - **Count**, top left: `n_listings` on `surface`, `ButtonShape`, `OverlayElevation`.
  - **Recentre**, top right: `surface`, `OverlayElevation`, named `cd_center_on_area`, frames the search
    area again.
  - Delete `cd_return_to_location` and `label_n_listings_nearby`.

- [ ] **Step 4: Pop-up.** One `surface` card, `ActionCardShape`, `OverlayElevation`, with the same fade and
  scale. It's at most 60% of the map's height (a named fraction) and its rows scroll.
  - **Header:** one button with the silent avatar, the name and "2 listings · 0.3 km away" (distance left
    out when unknown), click label `cd_open_profile_of`, then Close.
  - **Row:** the silent thumbnail, the title, and "5 kg · <expiryLabel>" in `expiryTextColor`, wrapping.
    It opens the listing. The cart control sits at the end while collapsed, and below the text when
    `CartActionState.expanded` **(Review Focus 1)**.
  - The pager, its dots, the full cards and the save heart go, with `onToggleFavorite` and `favoritedIds`.

- [ ] **Step 5: Commit.** Subject: `Draw the search area on the map and shrink its pop-up`.

### Task 25: Listing details

**Files:**
- Modify: `K/presentation/ngo/listingdetail/ListingDetailScreen.kt`
- Modify: `K/presentation/navigation/NavGraph.kt:311-333`
- Modify: `K/ui/theme/Dimens.kt`, both strings files

**Interfaces:**
- Consumes: Tasks 1, 8, 11, 12, 15, 16 and 17.
- Produces: `ListingDetailScreen` gains `onOpenCart: () -> Unit = {}`.
- Produces tokens `DetailPhotoHeight`, `SectionElevation` and `SimilarCardWidth`, strings
  `action_view_cart`, `listing_quantity_available`, `listing_pickup_hours`, `section_pick_up_from`,
  `cd_view_photo`, `share_listing_hours` and `share_listing_at`, and the changed text of `cd_share`.

- [ ] **Step 1: Add the tokens and strings. Snackbars use `launchSnackbar`.**

- [ ] **Step 2: Frame.** Task 17's `Scaffold` on `background`. The title row's actions: for an NGO, save
  (spinning while `isTogglingFave`) and share; for a grocery, under today's conditions, the pencil named
  `edit_listing`. A reload keeps the listing: the spinner shows only while `listing == null`
  **(Review Focus 3)**.

- [ ] **Step 3: Content**, in the spec's order:
  - **Photo:** `DetailPhotoHeight`, `shapes.medium`, `SectionElevation`, with the status badge top right,
    `ExpiryUrgencyBanner`, and `FoodImagePlaceholder` when there's none. Tapping it opens it full screen,
    named `cd_view_photo`. The one-image carousel goes.
  - **Title:** `headlineSmall`, wrapping, a heading, with `CategoryBadge` below.
  - **Facts:** an untitled `SectionCard`: `listing_quantity_available` with `displayQty`, the expiry from
    `expiryLabel` and `expiryTextColor`, `listing_pickup_hours` (the profile's hours, or else
    `listingHours`; left out when there are none), and `distance_km_away` when known **(Review Focus 5)**.
  - **Pick up from** (NGO): `section_pick_up_from`. The grocery row (silent avatar, name, chevron, click
    label `cd_open_profile_of`), then address, email and phone with today's actions as click labels,
    wrapping in full. Each clickable row is at least `ControlHeight` tall.
  - **Description, Notes:** in full. Left out when blank.
  - **Grocery actions, Similar listings:** as today, with tokens.

- [ ] **Step 4: Bottom bar (finding 16).** Only when `currentUserType == NGO` and the listing is
  `AVAILABLE`.
  - **Not in the cart:** `ClearChainButton`, `cart_add_to_cart`, `Icons.Default.AddShoppingCart`, off when
    `displayQty` is 0 or another call runs, spinning for its own.
  - **In the cart:** the stepper and bin as one item, and `ClearChainOutlinedButton(action_view_cart)`
    taking the rest of the row. The bin, named `cd_cart_remove`, opens `RemoveFromCartDialog`, held at the
    screen's level **(Review Focus 2)**.

- [ ] **Step 5: Share.** Lines of `listing.title`, `listing_quantity_available`, `listing_expires_on` with
  `formatDate`, `share_listing_hours` when there are hours, and `share_listing_at`. The chooser's title is
  `cd_share`.

- [ ] **Step 6: Remove** the `showEditQty` dialog and the copied expiry rules.

- [ ] **Step 7: Route.** `SystemBarInsets.StatusBar`. `onOpenCart` pops back to `Screen.Cart` when it's
  below, and otherwise navigates to it **(Review Focus 3)**:
  `if (!popBackStack(Screen.Cart.route, inclusive = false)) navigate(Screen.Cart.route)` on `navController`.

- [ ] **Step 8: Commit.** Subject: `Put Add to cart in a bar on listing details`.

### Task 26: Cart

**Files:**
- Modify: `K/presentation/ngo/cart/CartScreen.kt`
- Modify: both strings files

**Interfaces:**
- Consumes: Tasks 8, 11, 12, 14, 16 and 19, `cd_cart_remove` (Task 13), `cd_open_profile_of` (Task 15) and
  `listing_pickup_hours` (Task 25).
- Produces strings `empty_cart_no_match_title` and `empty_cart_no_match_subtitle`.

- [ ] **Step 1: Add the strings. Snackbars use `launchSnackbar`.**

- [ ] **Step 2: Group card.**
  - **Header:** silent avatar, name, then `n_items` and `listing_pickup_hours` joined by " · " (hours left
    out when the group has none **(Review Focus 5)**), and a chevron. One row, click label
    `cd_open_profile_of`.
  - **Request pickup** with `FixMarkedItemsLine` above it while `!canCheckout`. The line gets the group as
    loaded, not as searched, so it counts every noted item.

- [ ] **Step 3: Item.** As the spec's *Cart* describes:
  - The top row opens the listing: silent thumbnail, wrapping title, expiry line, note (`labelSmall`,
    `error`, error icon), and the bin at the end, named `cd_cart_remove`. A missing expiry date leaves out
    its line **(Review Focus 5)**, and an `Expired` note replaces it.
  - The stepper is below, at the end. It's left out for every note but `OnlyLeft`. It's on when the item is
    valid or `OnlyLeft` and no call runs; "+" also needs `requestedQuantity < maxQuantity`.
  - The bin sets a screen-level `itemToRemove`, which shows `RemoveFromCartDialog` with
    `loading = state.removingItemId == item.id` **(Review Focus 2)** and sends `RemoveItem`.

- [ ] **Step 4: States**, in this order: error with nothing loaded; loading with nothing loaded; no match (a
  search, and the cart isn't empty): `Icons.Default.SearchOff` with the two new strings; empty cart;
  content. A reload with items on screen stays on content **(Review Focus 3)**.

- [ ] **Step 5: Reload on return (Review Focus 3).** `LifecycleEventEffect(ON_RESUME)` sends
  `CartEvent.LoadCart`, skipping the first resume with a `rememberSaveable` flag, as
  `BrowseListingsScreen` does.

- [ ] **Step 6: Remove** `cartItemExpiryColor` and the remaining literals.

- [ ] **Step 7: Commit.** Subject: `Ask before removing from Cart and say what needs fixing`.

### Task 27: Pickup form

**Files:**
- Modify: `K/presentation/ngo/cart/CartPickupScreen.kt`
- Modify: `K/presentation/ngo/cart/CartViewModel.kt:124`
- Modify: `K/presentation/navigation/NavGraph.kt:255-267`
- Modify: both strings files

**Interfaces:**
- Consumes: Tasks 1, 5, 7, 8, 14, 16, 17 and 19.
- Produces strings `label_select_pickup_date` and `pickup_group_gone_title`, and the changed text of
  `label_pickup_date_section`, `label_pickup_time_field`, `label_pickup_time_window`,
  `label_special_handling`, `label_heavy_load` and `action_submit_request`.

- [ ] **Step 1: Add and change the strings. Snackbars use `launchSnackbar`.**

- [ ] **Step 2: ViewModel (finding 18).** `error_pickup_date_after_expiry` gets
  `group?.earliestExpiryDate?.let { DateTimeUtils.formatDate(it) }.orEmpty()`. Nothing else changes.

- [ ] **Step 3: Summary card.** A `ClearChainCard`: silent avatar, name and `n_items`, then each item with
  its silent thumbnail, wrapping title, expiry (left out when missing **(Review Focus 5)**) and quantity.

- [ ] **Step 4: Fields (finding 19).** While submitting, every field is off, as today.
  - **Date:** `DatePickerField` with the placeholder `label_select_pickup_date`.
  - **Time:** `TimePickerField` with the placeholder and dialog title `label_select_pickup_time`, and
    `validHours` and `validMinutesForHour`, off when no times are left. `PickupTimeDialog` and the
    hand-built field go. Above it, `label_pickup_time_window` with `minTime` and `maxTime` as "HH:mm",
    left out when the group has no hours and the date isn't today. `no_pickup_times_today` replaces it
    when none are left.
  - **Special handling:** each row is at least `MinTouchTarget` tall and
    `toggleable(role = Role.Checkbox)`, with `Checkbox(onCheckedChange = null)`.
  - **Notes:** as today.

- [ ] **Step 5: Bar.** `ClearChainButton(action_submit_request)`, on when `group.canCheckout` and not
  submitting, and spinning while it submits. With `!canCheckout`, `FixMarkedItemsLine` sits above it.
  Tapping it sends `SubmitCheckout` and scrolls to the date when it's blank, otherwise to the time when
  that is. A new `pickupDateError` or `pickupTimeError` scrolls there too.

- [ ] **Step 6: Group gone.** `EmptyState` with the cart icon and `pickup_group_gone_title`.

- [ ] **Step 7: Route.** `SystemBarInsets.StatusBar`. `onNavigate` adds
  `popUpTo(Screen.CartPickup.route) { inclusive = true }`.

- [ ] **Step 8: Commit.** Subject: `Keep Submit in reach on the pickup form and tidy its wording`.
