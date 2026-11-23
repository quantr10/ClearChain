# Browse and Cart Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild the path an NGO takes from Browse to a submitted pickup request (Browse, location
picker, listing details, Cart, pickup form), and fix findings 9, 16, 17, 18, 19 and 20.

**Architecture:**
- **Shared pieces come first** (Tasks 1–10): dates, counts, "(optional)", the date and time fields, the
  snackbar helper, one map wrapper, the cart controls, the listing card and the bottom action bar. Each
  task also makes the one-for-one swaps its call sites need, so the app keeps compiling.
- **Screens follow** (Tasks 11–16), one at a time. Docs come last (Task 17).

**Tech Stack:** Kotlin 2.4.20, Jetpack Compose (BOM 2026.06.01) with Material 3 1.4.0, Navigation Compose
2.9.8, Hilt, maps-compose 8.3.0 on Maps SDK 20.0.0, Accompanist permissions. `minSdk` 26.

**Spec:** `docs/superpowers/specs/2026-11-23-browse-cart-redesign-design.md`. The approved mockups are in
`docs/superpowers/specs/2026-11-23-browse-cart-redesign/`. Where they differ, the spec wins.

**Path shorthand:** `K/` is `Mobile/app/src/main/java/com/clearchain/app/`, and `R/` is
`Mobile/app/src/main/res/`.

**Not in this plan:**
- **Tests, builds, lint, screenshots and reviews.** The repo has no automated tests, and the approved
  spec leaves verification with the user. Its *Verification* section lists the checks for later.
- **The design-system artifact update.** It's published separately, with the user's OK.

## Global Constraints

- **UI only.** No change to any ViewModel, `*State`, `*Event`, use case, repository, API or DTO, except:
  - Task 11: `LocationPickerViewModel` uses `""` in place of `"Unknown"` (three places) and
    `"Profile Location"` (one)
  - Task 16: `CartViewModel.submitCheckout` formats one date
- **No literals.** The five screens' composables and the components named in the spec's *Shared pieces*
  contain no dp, colour or alpha literals when done. Every other line a task changes follows the same
  rule.
  - A new token goes in `K/ui/theme/`, with a KDoc naming its design-system token in backticks, as the
    existing ones do. Values and names are in the spec's *Tokens to add*.
  - Existing tokens for existing values: 6dp `IconGap`, 8dp `ListGap`, 10dp `TileGap`, 12dp
    `CardPadding`, 14dp `DetailIconSize`, 16dp `ScreenHPadding`, 18dp `ControlIconSize`, 24dp
    `ActionIconButtonSize`, 1dp `BorderWidth`, 2dp rings `AvatarRingWidth`, disabled content
    `Alpha.Disabled`.
- **Strings.**
  - The exact text of every key a task names is in the spec's *Strings* tables.
  - Every new or changed string goes in both `R/values/strings.xml` and `R/values-vi/strings.xml`.
  - Counts use `<plurals>`. Vietnamese has only `other`.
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

There are no test steps, so each line below is written as an explicit requirement inside the task that
owns the code, marked **(Review Focus N)**.

1. **Font scale 2.0 in Vietnamese at 360dp.** The count row, the area row, the cart control on a photo and
   in the pop-up, the bottom bar, the picker's controls and the time wheels wrap, stack or grow. Nothing
   clips (Tasks 2, 5, 8, 10–13).
2. **A removal that fails, or that takes the control's item away.** The dialog closes when the call ends
   either way, and survives the control turning back into "Add" underneath it (Tasks 8, 15).
3. **Coming back to a screen.** Cart reloads once and keeps its list. Listing details keeps its content.
   Browse doesn't reopen the picker. The picker isn't locked. Carts don't stack up (Tasks 11, 14, 15).
4. **No location.** None saved, permission refused, no coordinates, or a place with no name: Browse and
   the picker always offer a way on, and never show "Unknown" (Tasks 11, 12).
5. **Missing data.** No expiry date, no hours, no pickup window, a blank description, a fractional
   `maxQuantity`: the line is left out, and nothing prints "N/A", "null" or "3.0" (Tasks 9, 14–16).

---

## Shared pieces

### Task 1: Dates in the locale's order

**Files:**
- Modify: `K/util/DateTimeUtils.kt:12-26`

**Interfaces:**
- Produces: `DateTimeUtils.formatDate(isoDate: String): String`, same signature.

- [ ] **Step 1: Rework `formatDate` (finding 18).** Parse `isoDate.take(10)` as a `LocalDate`, and format
  it with `DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault())`. It
  gives "Nov 17, 2026" in English and "17 thg 11, 2026" in Vietnamese. Input it can't parse comes back
  unchanged. Build the formatter per call, because the default locale moves with the app's language.
  Delete `DISPLAY_DATE_FORMAT`. `formatTime`, `formatDateTime` and `getTimeAgo` don't change.

- [ ] **Step 2: Commit.** Subject: `Write dates in the language's own order`.

### Task 2: Counts that translate and wrap

**Files:**
- Modify: `K/presentation/components/FilterComponents.kt:40-113, 430-467`
- Modify the `ResultsCountAndSort` call in: `K/presentation/admin/transactions/TransactionsScreen.kt:113`,
  `K/presentation/admin/verification/VerificationQueueScreen.kt:183`,
  `K/presentation/grocery/managerequests/ManageRequestsScreen.kt:114`,
  `K/presentation/grocery/mylistings/MyListingsScreen.kt:225`,
  `K/presentation/ngo/inventory/InventoryScreen.kt:159`,
  `K/presentation/ngo/myrequests/MyRequestsScreen.kt:167`,
  `K/presentation/ngo/browselistings/BrowseListingsScreen.kt:252`,
  `K/presentation/ngo/cart/CartScreen.kt:95`
- Modify: `R/values/strings.xml`, `R/values-vi/strings.xml`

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

- [ ] **Step 2: Rework `ResultsCountAndSort` (finding 20).** `countLabel` replaces `itemName`; the text is
  `countText ?: pluralStringResource(countLabel, count, count)`. The outer `Row` becomes a `FlowRow` with
  `Arrangement.SpaceBetween`, `ListGap` between lines and its items centred. **(Review Focus 1)** The
  count keeps its natural width, so when it and the sort pill don't fit, the sort moves below.

- [ ] **Step 3: Move the callers.** Listings (My listings, Browse): `n_listings`. Requests (both lists):
  `n_requests`. Inventory and Cart: `n_items`. Verify: `n_organizations`. History: `n_transactions`. Each
  existing `countText` stays.

- [ ] **Step 4: `SearchBar`** uses `heightIn(min = ControlHeight)` in place of `height`, its row fills the
  width and takes the same minimum height, and its 24.dp clear button becomes `FieldEndButtonSize`.

- [ ] **Step 5: Commit.** Subject: `Translate list counts and let their row wrap`.

### Task 3: A translated "(optional)"

**Files:**
- Modify: `K/presentation/components/OptionalFieldLabel.kt`
- Modify: `K/presentation/ngo/cart/CartPickupScreen.kt:345`
- Modify: `K/presentation/shared/requestdetail/RequestDetailScreen.kt:1796`
- Modify: `R/values/strings.xml`, `R/values-vi/strings.xml`

**Interfaces:**
- `OptionalFieldLabel`'s signature doesn't change.
- Produces: `label_optional`, and `label_comments` (renamed from `label_comments_optional`).

- [ ] **Step 1: Add `label_optional`. Rename `label_comments_optional` to `label_comments`** with its new
  text in both files, and point `RequestDetailScreen` at it.

- [ ] **Step 2: Rework `OptionalFieldLabel` (finding 19).** It appends
  `stringResource(R.string.label_optional)`, read before `buildAnnotatedString`, in the same italic.
  Delete `OptionalSuffixRegex`; the text is used as given.

- [ ] **Step 3: The pickup form's notes card** uses `R.string.label_notes`. Delete `label_notes_optional`.

- [ ] **Step 4: Commit.** Subject: `Translate the optional mark and say it once`.

### Task 4: Date and time fields

**Files:**
- Modify: `K/presentation/components/DatePickerField.kt:35-161`
- Modify: `K/presentation/components/TimePickerField.kt:27-145`
- Modify: `K/presentation/components/ClearChainTextField.kt:192-208` (beside `clearButtonLabel`)

**Interfaces:**
- Consumes: `formatDate` (Task 1).
- Produces:
  ```kotlin
  @Composable
  internal fun pickerFieldName(label: String, shown: String): String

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
  Every existing caller uses named arguments. `DatePickerField`'s signature doesn't change.

- [ ] **Step 1: `pickerFieldName`** joins the field's own `label`, or else `LocalFieldLabel.current`, with
  `shown` by ", ". It leaves out whichever is blank.

- [ ] **Step 2: `DatePickerField`** shows `DateTimeUtils.formatDate(value)`. The value it takes and returns
  stays ISO. The clickable box has `Role.Button` and the content description
  `pickerFieldName(label, <value or placeholder shown>)`; the inner text clears its semantics. The clear
  button stays its own node.

- [ ] **Step 3: `TimePickerField`**
  - The same naming as Step 2, and it shows `placeholder` when `value` is blank.
  - The dialog uses `dialogTitle`, `hours` and `minutesForHour`. It starts on the value's hour when
    `hours` has it, otherwise on the first, and on its minute the same way, as
    `CartPickupScreen.PickupTimeDialog` does today. With no `hours`, the field doesn't open.

- [ ] **Step 4: Commit.** Subject: `Show picked dates as dates and name the picker fields`.

### Task 5: Time wheels

**Files:**
- Modify: `K/presentation/components/WheelTimePicker.kt`
- Modify: `R/values/strings.xml`, `R/values-vi/strings.xml`

**Interfaces:**
- `WheelTimePicker`'s signature doesn't change. `NumberWheel` gains `label: String` after
  `onSelectedChange`; only `WheelTimePicker` calls it.

- [ ] **Step 1: Add `cd_wheel_hour` and `cd_wheel_minute`.**

- [ ] **Step 2: Row height (Review Focus 1).** A row is the larger of `WheelItemHeight` and the scaled
  line height of `headlineSmall`. The wheel's height, its padding and the highlight follow it. The two
  72.dp widths become a minimum, so two digits never wrap.

- [ ] **Step 3: Semantics.** Each wheel is one node: content description `label`, state description
  `format(selected)`, `progressBarRangeInfo` over the value indices with one step per value, and
  `setProgress` that calls `onSelectedChange` with the value at the rounded index. When `selected` changes
  and the wheel isn't being dragged, it scrolls to it.

- [ ] **Step 4: Commit.** Subject: `Name the time wheels and let them grow with the text`.

### Task 6: Snackbars that don't hold up events

**Files:**
- Modify: `K/presentation/components/ClearChainSnackbarHost.kt`
- Modify the `ShowSnackbar` branch in: `K/presentation/ngo/browselistings/BrowseListingsScreen.kt:78`,
  `K/presentation/ngo/listingdetail/ListingDetailScreen.kt:70`,
  `K/presentation/ngo/cart/CartScreen.kt:52`, `K/presentation/ngo/cart/CartPickupScreen.kt:50`,
  `K/presentation/ngo/locationpicker/LocationPickerScreen.kt:349`
- Modify: `R/values/strings.xml`, `R/values-vi/strings.xml`

**Interfaces:**
- Produces:
  ```kotlin
  /** Shows [message] without waiting for it, in place of the snackbar on screen. */
  fun CoroutineScope.launchSnackbar(hostState: SnackbarHostState, message: String): Job
  ```

- [ ] **Step 1: Add `launchSnackbar`.** It launches a coroutine that dismisses
  `hostState.currentSnackbarData` and then calls `showSnackbar(message)`. Its KDoc says why: the screens'
  event channels have no buffer, so a collector that waits for a snackbar holds up the next event.

- [ ] **Step 2: The five screens** call it on their `LaunchedEffect`'s scope instead of `showSnackbar`.

- [ ] **Step 3: `snack_item_added`** gets its new text. Its key and senders don't change.

- [ ] **Step 4: Commit.** Subject: `Stop snackbars holding up the cart, and say "Added to cart"`.

### Task 7: `ClearChainMap`

**Files:**
- Create: `K/presentation/components/ClearChainMap.kt`
- Modify: `K/ui/theme/Theme.kt`, `K/ui/theme/Dimens.kt`
- Modify: `K/presentation/components/BrandScaffold.kt:54, 74`
- Modify: `K/presentation/ngo/NgoDashboardScreen.kt:395-407`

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
  between 2 and 18. The constant is metres per dp at zoom 0 on the equator, and gets a named `const`.

- [ ] **Step 5: The NGO dashboard map** uses `ClearChainMap(gesturesEnabled = false)`. Its markers, zoom
  and badge don't change.

- [ ] **Step 6: Commit.** Subject: `Follow the app's theme on the map`.

### Task 8: Cart controls and the remove dialog

**Files:**
- Modify: `K/presentation/components/ClearChainQuantityStepper.kt`
- Modify: `K/presentation/components/ListingCartAction.kt:68-171`
- Create: `K/presentation/components/RemoveFromCartDialog.kt`
- Modify: `K/presentation/ngo/cart/CartScreen.kt:264-275` (the stepper call)
- Modify: `K/ui/theme/Dimens.kt`, `K/ui/theme/Alpha.kt`, `R/values/strings.xml`, `R/values-vi/strings.xml`

**Interfaces:**
- Consumes: `DismissWhenFinished`, `ConfirmDialog`, `GlobalTouch` (existing).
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

  @Composable
  fun RemoveFromCartDialog(itemName: String, loading: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit)

  /** Whether a cart control shows its stepper. Hoist it when the layout around it depends on that. */
  @Stable
  class CartActionState { var expanded: Boolean /* observable, private set by the control */ }

  @Composable
  fun rememberCartActionState(listingId: String): CartActionState
  ```
  `ListingCartAction` keeps its parameters and adds `modifier`, `state: CartActionState =
  rememberCartActionState(listing.id)` and `overPhoto: Boolean = true`.
- Produces tokens `QuantityMinWidth`, `OverlayElevation`, `Alpha.StepperBorder`, and strings
  `cart_add_short`, `cd_add_to_cart`, `cd_cart_quantity`, `cd_cart_decrease`, `cd_cart_increase`,
  `cd_cart_remove`, `dialog_remove_from_cart_title`, `dialog_remove_from_cart_message`.

- [ ] **Step 1: Add the tokens and strings.**

- [ ] **Step 2: The stepper (finding 17)**
  - `expanded` and `buttonSize` go. "−" and "+" are `ControlHeight` circles, both `primary`, with the
    border at `Alpha.StepperBorder`. "−" is on only when `canDecrement`.
  - Names: `cd_cart_decrease` and `cd_cart_increase` with `itemName`. The quantity is a polite live
    region. **(Review Focus 1)** Everything uses minimum heights, so the stepper grows on a photo, in the
    pop-up and in the bar.
  - Delete `cart_decrease` and `cart_increase`.

- [ ] **Step 3: `RemoveFromCartDialog`** is a destructive `ConfirmDialog` with the delete icon, the two new
  strings, confirm label `cart_remove` and `confirmLoading = loading`. It calls
  `DismissWhenFinished(loading, onDismiss)` itself **(Review Focus 2)**, so it closes when the call ends,
  whether it worked or not.

- [ ] **Step 4: `ListingCartAction` (finding 16).** Three forms, as the spec's *Cart control* describes:
  - **Not in the cart:** the labelled Add button, named `cd_add_to_cart`.
  - **In the cart, collapsed:** the same shape with a cart icon and "3 kg", named `cd_cart_quantity`.
  - **Expanded:** the stepper and the bin, named `cd_cart_remove`. The bin opens `RemoveFromCartDialog`.
  - Button and chip share one private composable: `surface`, `ButtonShape`, `BorderWidth`
    `outlineVariant`, at least `ControlHeight` × `QuantityMinWidth`, and `OverlayElevation` only when
    `overPhoto`.
  - Whether the dialog is open is held outside the three branches **(Review Focus 2)**, so it survives the
    item leaving the cart.
  - Expanding after an add and collapsing on an outside touch work as today, now through
    `CartActionState`.

- [ ] **Step 5: `CartScreen`'s stepper call** passes `itemName = item.title` and drops `expanded` and
  `buttonSize`.

- [ ] **Step 6: Commit.** Subject: `Label the cart control and ask before removing`.

### Task 9: Listing card

**Files:**
- Modify: `K/presentation/components/ListingCard.kt`
- Modify: `K/presentation/components/AvatarHeader.kt:121-164` (`OverlayAvatar`)
- Modify: `K/presentation/components/ProductThumbnail.kt`, `K/presentation/components/ClearChainCard.kt`,
  `K/presentation/components/StatusBadge.kt` (`StatusBadge`'s own sizes)
- Modify: `K/presentation/ngo/browselistings/BrowseListingsScreen.kt:313-318` (the list's card)
- Modify: `K/ui/theme/Dimens.kt`, `Spacing.kt`, `Shape.kt`, `Color.kt`, `Alpha.kt`,
  `R/values/strings.xml`, `R/values-vi/strings.xml`

**Interfaces:**
- `ListingCard`'s signature doesn't change.
- Produces `internal fun listingHours(listing: Listing): String?`: `groceryHours`, or else
  "start - end" from the listing's own window, or null when neither is there **(Review Focus 5)**.
- `daysUntil`, `expiryTextColor`, `expiryLabel`, `ExpiryUrgencyBanner` and `FoodImagePlaceholder` keep
  their signatures. Tasks 13–16 use them.
- Produces tokens `ListingPhotoHeight`, `PhotoPlaceholderIconSize`, `OverlayAvatarSize`, `ThumbnailSize`,
  `ThumbnailShape`, `BadgeIconSize`, `LabelGap`, `CardElevation`, `Alpha.PhotoPlaceholder` and
  `ExpiryColors.OnBanner`, and strings `listing_by_grocery` and `cd_open_profile_of`.

- [ ] **Step 1: Add the tokens and strings.** Widen `OnBrandGradient`'s KDoc to rings on photos and maps.
  `distance_km_away` gets its Vietnamese text.

- [ ] **Step 2: Rework the card** as the spec's *Listing card* describes:
  - **Quantity** with `Icons.Default.Scale`.
  - **Title and category** in a `FlowRow`. The title loses `maxLines`; the two-line description preview
    stays.
  - **Pickup row** from `listingHours`, left out when it's null. Delete `listing_pickup_from`.
  - **Grocery line** (with `showGroceryInfo`): storefront icon, then `listing_by_grocery` (or the name
    alone when there's no location) and `distance_km_away`, joined by " · ", in `onSurfaceVariant`. It
    wraps and replaces the location row.
  - **Distance badge** elsewhere: `distance_km_away`.
  - **Photo:** no content description.
  - **Literals** become tokens, values unchanged.

- [ ] **Step 3: `OverlayAvatar`.** With `onClick`, it's one button named `cd_open_profile_of`, and neither
  the picture nor the initial is read. Without it, it's silent.

- [ ] **Step 4: Browse's list** passes `onClick` instead of `Modifier.clickable`.

- [ ] **Step 5: Commit.** Subject: `Name the grocery on listing cards and let them wrap`.

### Task 10: `BottomActionBar`

**Files:**
- Create: `K/presentation/components/BottomActionBar.kt`
- Modify: `K/presentation/components/BrandScaffold.kt:406-408`
- Modify: `K/presentation/navigation/NavGraph.kt:79-116`

**Interfaces:**
- Produces:
  ```kotlin
  @Composable
  fun BottomActionBar(modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit)
  ```
  and `SystemBarInsets.StatusBar`. `KeyboardOrNavigationBar` becomes `internal`.

- [ ] **Step 1: `BottomActionBar`** is `surface` with a `BorderWidth` `outlineVariant` top edge. Inside, it
  pads `ScreenHPadding` at the sides and `ListGap` above and below, and then for
  `KeyboardOrNavigationBar`, so its surface fills the inset below it and it rides above the keyboard.
  **(Review Focus 1)** Content is a `FlowRow` with `ListGap` both ways and its items centred.

- [ ] **Step 2: `SystemBarInsets.StatusBar`** pads the status bar only. Its KDoc: "Pads for the status bar;
  the screen's bottom action bar runs behind the navigation bar". No route uses it yet.

- [ ] **Step 3: The pattern Tasks 11, 14 and 16 use:** `Scaffold(contentWindowInsets =
  KeyboardOrNavigationBar, snackbarHost = { ClearChainSnackbarHost(…) }, bottomBar = { … })`, with the
  content padded by the scaffold's padding. Without a bar, the content then keeps clear of the navigation
  bar and the keyboard. Put this in `BottomActionBar`'s KDoc.

- [ ] **Step 4: Commit.** Subject: `Add a bottom action bar`.

---

## Screens

### Task 11: Location picker

**Files:**
- Modify: `K/presentation/ngo/locationpicker/LocationPickerScreen.kt` (the screen; in the ViewModel only
  lines 260, 314 and 316)
- Create: `K/presentation/components/EqualOrStackedRow.kt`
- Modify: `K/presentation/ngo/browselistings/BrowseListingsScreen.kt:65-73, 105-130, 177-200`
- Modify: `K/presentation/navigation/NavGraph.kt:298-308`
- Modify: `K/ui/theme/Dimens.kt`, `R/values/strings.xml`, `R/values-vi/strings.xml`

**Interfaces:**
- Consumes: `ClearChainMap`, `SearchAreaCircle`, `searchAreaZoom` (Task 7), `BottomActionBar` and
  `SystemBarInsets.StatusBar` (Task 10).
- Produces:
  ```kotlin
  @Composable
  fun LocationPickerScreen(
      onLocationSelected: () -> Unit,
      onNavigateBack: () -> Unit,
      viewModel: LocationPickerViewModel = hiltViewModel()
  )

  /** Children share the width when each fits its share on one line; otherwise each takes a full row. */
  @Composable
  fun EqualOrStackedRow(modifier: Modifier = Modifier, content: @Composable () -> Unit)
  ```
- Produces tokens `MapPinSize` and `MapMinHeight`, string `location_radius_value`, and the changed text of
  `location_picker_title`, `location_search_radius`, `location_current`, `location_profile` and
  `label_selected_location`.

- [ ] **Step 1: ViewModel strings (finding 20).** `"Unknown"` (both in line 314 and the one in 316) and
  `"Profile Location"` (line 260) become `""`. Nothing else in the ViewModel changes.

- [ ] **Step 2: `EqualOrStackedRow`** is a `Layout` with `ListGap` between children. It compares each
  child's max intrinsic width with its equal share.

- [ ] **Step 3: The screen**, top to bottom as the spec's *Location picker* describes:
  - **Frame:** `Scaffold` as in Task 10, then `ScreenTitleRow` with Back (off while saving). The title row
    also shows while `isInitializing`.
  - **Body:** the search field with `UpdatingBar`, then a `BoxWithConstraints` with the map
    (`weight(1f)`, `shape-medium` corners) over the controls. The controls scroll inside
    `heightIn(max = maxHeight - MapMinHeight - ListGap)` **(Review Focus 1)**. The map is never inside a
    scroll.
  - **On the map:** `SearchAreaCircle`, the `MapPinSize` pin with no description, and the place label: a
    `surface` pill (`ButtonShape`, `OverlayElevation`) with the inline spinner or a pin icon, in a polite
    live region. It says the place name,
    or `label_selected_location` when there's a spot with no name **(Review Focus 4)**, or
    `location_move_to_select` when there's no spot.
  - **Radius:** a `SectionCard` with `location_search_radius`, `location_radius_value` beside it, the
    slider, and its two ends. The slider's content description is `location_search_radius` and its state
    description `location_radius_value`.
  - **Buttons:** "Use my location" and, with a profile location, "Use our address", in an
    `EqualOrStackedRow`.
  - **Bar:** "Choose this location", off while GPS loads or with no spot, spinning while it saves.
  - **Suggestions:** while `showSuggestions`, an opaque `background` list covers the body and the bar is
    left out. Rows are at least `MinTouchTarget` tall. Picking one clears the focus. The map stays
    composed.

- [ ] **Step 4: Camera.** `hasSpot` is latitude or longitude not 0. With one, the camera uses
  `searchAreaZoom`, replacing `getZoomForRadius`. Without one, it starts on the whole US (39.8, −98.6 at
  zoom 3), and `onMapCenterChanged` is called only once the user has moved the map
  (`cameraMoveStartedReason == GESTURE`) **(Review Focus 4)**. The radius effect runs only with a spot.

- [ ] **Step 5: Refused permission (Review Focus 4).** `rememberPermissionState`'s `onPermissionResult`
  calls `viewModel.autoDetectLocation(context, geocoder)` when it's refused, and clears `pendingGps`.
  `autoDetectLocation` returns at once unless it's still detecting, and without the permission it ends
  detecting and sends its message.

- [ ] **Step 6: Route.** `Screen.LocationPicker` uses `SystemBarInsets.StatusBar`. `onLocationSelected` and
  `onNavigateBack` are both `navController.navigateUp()`.

- [ ] **Step 7: Browse.** The dialog, `showLocationSheet` and the `LocationPickerScreen` import go. The pin
  button and the empty state's "Change location" navigate to `Screen.LocationPicker.route`. With
  `!isCheckingLocation && !isLocationSet`, Browse navigates there once, guarded by a `rememberSaveable`
  flag **(Review Focus 3)**.

- [ ] **Step 8: Commit.** Subject: `Open the location picker as a full screen`.

### Task 12: Browse header, states, list and filter sheet

**Files:**
- Modify: `K/presentation/ngo/browselistings/BrowseListingsScreen.kt` (everything except the map view)
- Modify: `R/values/strings.xml`, `R/values-vi/strings.xml`

**Interfaces:**
- Consumes: Tasks 2, 8, 9 and 11.
- Produces strings `browse_area`, `browse_choose_area`, `cd_search_area`, `cd_show_map`, `cd_show_list`,
  `cd_open_filters`, `cd_open_filters_active`, `filters_show_listings`, `empty_no_location_title` and
  `action_choose_location`, and the changed text of `advanced_filters`, `saved_listings`,
  `msg_choose_location` and `snack_new_listing`.

- [ ] **Step 1: Add and change the strings.**

- [ ] **Step 2: Header.** The search row keeps the cart and filter buttons. The pin button and the
  List/Map `FilterChipsRow` go. Below it, a `FlowRow` with `ListGap` both ways **(Review Focus 1)**:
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

- [ ] **Step 5: List.** The save heart uses `ActionIconButtonSize` and `ControlIconSize`. `ListGap` between
  cards.

- [ ] **Step 6: Filter sheet.** The title uses the changed `advanced_filters`. The header wraps. The button
  is `filters_show_listings` with the current view's count: `filteredListings.size`, or in the map view
  the number of `mapFilteredListings` that have coordinates. It still closes the sheet.

- [ ] **Step 7: Commit.** Subject: `Show the search area on Browse and translate its header`.

### Task 13: Browse map

**Files:**
- Modify: `K/presentation/ngo/browselistings/BrowseListingsScreen.kt` (`GroceryMapView`,
  `GroceryPinPopup`)
- Modify: `K/presentation/components/GroceryPinContent.kt`
- Modify: `K/ui/theme/Dimens.kt`, `R/values/strings.xml`, `R/values-vi/strings.xml`

**Interfaces:**
- Consumes: Task 7, `ListingCartAction` with `CartActionState` and `overPhoto = false` (Task 8), and
  `expiryLabel`, `expiryTextColor`, `daysUntil` (Task 9).
- Produces tokens `MapPinBadgeSize` and `MapDotSize` (`MapPinSize` is Task 11's), and strings
  `cd_center_on_area`, `cd_search_area_center` and `cd_grocery_pin`.

- [ ] **Step 1: Add the tokens and strings.**

- [ ] **Step 2: Map.** `ClearChainMap`, `SearchAreaCircle` around the saved location, and the camera from
  `searchAreaZoom` with the box's smaller side. It moves when the location or radius changes. The
  Ho Chi Minh City fallback goes, since the map only shows with a location.
  - **Dot:** a `MarkerComposable` of `MapDotSize`, `primary` with an `AvatarRingWidth` `OnBrandGradient`
    ring, centred on its position, under the pins, named `cd_search_area_center`. It replaces the azure
    marker.
  - **Pins:** built with tokens, named `cd_grocery_pin`.

- [ ] **Step 3: Overlays.**
  - **Count**, top left: `n_listings` on `surface`, `ButtonShape`, `OverlayElevation`.
  - **Recentre**, top right: `surface`, `OverlayElevation`, named `cd_center_on_area`, frames the search
    area again.
  - Delete `cd_return_to_location` and `label_n_listings_nearby`.

- [ ] **Step 4: Pop-up.** One `surface` card, `ActionCardShape`, `OverlayElevation`, with the same fade
  and scale. It's at most 60% of the map's height (a named fraction) and its rows scroll.
  - **Header:** one button with the silent avatar, the name and "2 listings · 0.3 km away" (distance left
    out when unknown), click label `cd_open_profile_of`, then Close.
  - **Row:** the silent thumbnail, the title, and "5 kg · <expiryLabel>" in `expiryTextColor`, wrapping.
    It opens the listing. The cart control sits at the end while collapsed, and below the text when
    `CartActionState.expanded` **(Review Focus 1)**.
  - The pager, its dots, the full cards and the save heart go, with `onToggleFavorite` and `favoritedIds`.

- [ ] **Step 5: Commit.** Subject: `Draw the search area on the map and shrink its pop-up`.

### Task 14: Listing details

**Files:**
- Modify: `K/presentation/ngo/listingdetail/ListingDetailScreen.kt`
- Modify: `K/presentation/navigation/NavGraph.kt:311-331`
- Modify: `K/ui/theme/Dimens.kt`, `R/values/strings.xml`, `R/values-vi/strings.xml`

**Interfaces:**
- Consumes: Tasks 1, 8, 9 and 10.
- Produces: `ListingDetailScreen` gains `onOpenCart: () -> Unit = {}`.
- Produces tokens `DetailPhotoHeight`, `SectionElevation` and `SimilarCardWidth`, and strings
  `action_view_cart`, `listing_quantity_available`, `listing_pickup_hours`, `section_pick_up_from`,
  `cd_view_photo`, `share_listing_hours` and `share_listing_at`, and the changed text of `cd_share`.

- [ ] **Step 1: Add the tokens and strings.**

- [ ] **Step 2: Frame.** `Scaffold` as in Task 10, on `background`. The title row's actions: for an NGO,
  save (spinning while `isTogglingFave`) and share; for a grocery, under today's conditions, the pencil
  named `edit_listing`. A reload keeps the listing: the spinner shows only while `listing == null`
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
    taking the rest of the row. The bin opens `RemoveFromCartDialog`, held at the screen's level
    **(Review Focus 2)**.

- [ ] **Step 5: Share.** Lines of `listing.title`, `listing_quantity_available`, `listing_expires_on` with
  `formatDate`, `share_listing_hours` when there are hours, and `share_listing_at`. The chooser's title is
  `cd_share`.

- [ ] **Step 6: Remove** the `showEditQty` dialog and the copied expiry rules.

- [ ] **Step 7: Route.** `SystemBarInsets.StatusBar`. `onOpenCart` pops back to `Screen.Cart` when it's
  below, and otherwise navigates to it **(Review Focus 3)**:
  `if (!popBackStack(Screen.Cart.route, inclusive = false)) navigate(Screen.Cart.route)` on `navController`.

- [ ] **Step 8: Commit.** Subject: `Put Add to cart in a bar on listing details`.

### Task 15: Cart

**Files:**
- Modify: `K/presentation/ngo/cart/CartScreen.kt`
- Modify: `R/values/strings.xml`, `R/values-vi/strings.xml`

**Interfaces:**
- Consumes: `ClearChainQuantityStepper`, `RemoveFromCartDialog` (Task 8), `daysUntil`, `expiryLabel`,
  `expiryTextColor` (Task 9).
- Produces:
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
  internal fun FixMarkedItemsLine(group: CartGroupData, modifier: Modifier = Modifier)
  ```
  Task 16 uses `FixMarkedItemsLine`.
- Produces strings `cart_note_only_left`, `cart_note_none_left`, `cart_note_unavailable`,
  `cart_fix_marked`, `empty_cart_no_match_title` and `empty_cart_no_match_subtitle`.

- [ ] **Step 1: Add the strings.**

- [ ] **Step 2: `note()`**, in the spec's order (ignore case in `status`): valid → null; `expired` or
  `daysUntil(expiryDate) < 0` → `Expired`; not `open` → `Unavailable`; `maxQuantity <= 0` → `NoneLeft`;
  more requested than `maxQuantity` → `OnlyLeft`, with the number written without a trailing ".0"
  **(Review Focus 5)**; otherwise `Other(invalidReason)`, or null when that's blank.

- [ ] **Step 3: Group card.**
  - **Header:** silent avatar, name, then `n_items` and `listing_pickup_hours` joined by " · " (hours left
    out when the group has none), and a chevron. One row, click label `cd_open_profile_of`.
  - **Request pickup** with `FixMarkedItemsLine` above it while `!canCheckout`. The line counts the noted
    items of the group as loaded, not as searched, so it's passed the unfiltered group.

- [ ] **Step 4: Item.** As the spec's *Cart* describes:
  - The top row opens the listing: silent thumbnail, wrapping title, expiry line, note, and the bin at the
    end, named `cd_cart_remove`. A missing expiry date leaves out its line **(Review Focus 5)**, and an
    `Expired` note replaces it.
  - The stepper is below, at the end. It's left out for every note but `OnlyLeft`. It's on when the item
    is valid or `OnlyLeft` and no call runs; "+" also needs `requestedQuantity < maxQuantity`.
  - The bin sets a screen-level `itemToRemove`, which shows `RemoveFromCartDialog` with
    `loading = state.removingItemId == item.id` **(Review Focus 2)** and sends `RemoveItem`.

- [ ] **Step 5: States**, in this order: error with nothing loaded; loading with nothing loaded; no match
  (a search, and the cart isn't empty): `Icons.Default.SearchOff` with the two new strings; empty cart;
  content. A reload with items on screen stays on content **(Review Focus 3)**.

- [ ] **Step 6: Reload on return.** `LifecycleEventEffect(ON_RESUME)` sends `CartEvent.LoadCart`, skipping
  the first resume with a `rememberSaveable` flag, as `BrowseListingsScreen` does.

- [ ] **Step 7: Remove** `cartItemExpiryColor` and the remaining literals.

- [ ] **Step 8: Commit.** Subject: `Ask before removing from Cart and say what needs fixing`.

### Task 16: Pickup form

**Files:**
- Modify: `K/presentation/ngo/cart/CartPickupScreen.kt`
- Modify: `K/presentation/ngo/cart/CartViewModel.kt:124`
- Modify: `K/presentation/navigation/NavGraph.kt:255-267`
- Modify: `R/values/strings.xml`, `R/values-vi/strings.xml`

**Interfaces:**
- Consumes: `TimePickerField` (Task 4), `BottomActionBar` (Task 10), `FixMarkedItemsLine` (Task 15),
  `expiryLabel`, `expiryTextColor`, `daysUntil` (Task 9).
- Produces strings `label_select_pickup_date` and `pickup_group_gone_title`, and the changed text of
  `label_pickup_date_section`, `label_pickup_time_field`, `label_pickup_time_window`,
  `label_special_handling`, `label_heavy_load` and `action_submit_request`.

- [ ] **Step 1: Add and change the strings.**

- [ ] **Step 2: ViewModel (finding 18).** `error_pickup_date_after_expiry` gets
  `group?.earliestExpiryDate?.let { DateTimeUtils.formatDate(it) }.orEmpty()`. Nothing else changes.

- [ ] **Step 3: Summary card.** A `ClearChainCard`: silent avatar, name and `n_items`, then each item with
  its silent thumbnail, wrapping title, expiry (left out when missing **(Review Focus 5)**) and quantity.

- [ ] **Step 4: Fields (finding 19).**
  - **Date:** `DatePickerField` with the placeholder `label_select_pickup_date`.
  - **Time:** `TimePickerField` with the placeholder and dialog title `label_select_pickup_time`, and
    `validHours` and `validMinutesForHour`, off when no times are left. `PickupTimeDialog` and the
    hand-built field go. Above it, `label_pickup_time_window` with `minTime` and `maxTime` as "HH:mm",
    left out when the group has no hours and the date isn't today. `no_pickup_times_today` replaces it
    when none are left.
  - **Special handling:** each row is at least `MinTouchTarget` tall and `toggleable(role =
    Role.Checkbox)`, with `Checkbox(onCheckedChange = null)`.
  - **Notes:** as today. While submitting, every field is off, as today.

- [ ] **Step 5: Bar.** `ClearChainButton(action_submit_request)`, on when `group.canCheckout` and not
  submitting, and spinning while it submits. With `!canCheckout`, `FixMarkedItemsLine` sits above it. Tapping it sends `SubmitCheckout`
  and scrolls to the date when it's blank, otherwise to the time when that is. A new `pickupDateError` or
  `pickupTimeError` scrolls there too.

- [ ] **Step 6: Group gone.** `EmptyState` with the cart icon and `pickup_group_gone_title`.

- [ ] **Step 7: Route.** `SystemBarInsets.StatusBar`. `onNavigate` adds
  `popUpTo(Screen.CartPickup.route) { inclusive = true }`.

- [ ] **Step 8: Commit.** Subject: `Keep Submit in reach on the pickup form and tidy its wording`.

### Task 17: Docs

**Files:**
- Modify: `CLAUDE.md` (*Mobile architecture*)
- Modify: `TODO.md`

- [ ] **Step 1: `CLAUDE.md`.**
  - *Shell pieces*, a **Bottom action bars** item: `BottomActionBar`, the `Scaffold` pattern, and the
    three screens that use it. And in *Snackbars*: `launchSnackbar`, and why a collector must not wait for
    a snackbar.
  - *System bars*: `SystemBarInsets.StatusBar` and its three routes.
  - *Form pieces*: dates are shown through `DateTimeUtils.formatDate`, in the locale's order; picker
    fields are named by their label; "(optional)" comes from `label_optional`.
  - A new **Cart and maps** item: the cart controls and `RemoveFromCartDialog` (removing always asks, "−"
    stops at 1), and `ClearChainMap` with `searchAreaZoom`.

- [ ] **Step 2: `TODO.md`.** A new entry under *Bugs*, "Snackbars hold up the next event on other screens":
  the collectors still wait in `showSnackbar`, the channels have no buffer, and the fix is
  `launchSnackbar`. List the screens with a search for `showSnackbar(` at the time. Check every line link
  in the file against the code.

- [ ] **Step 3: Commit.** Subject: `Document the browse and cart pieces and note the remaining snackbars`.
