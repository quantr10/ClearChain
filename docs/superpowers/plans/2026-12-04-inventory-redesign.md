# Inventory Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild the NGO's inventory list, filter sheet, item details and QR label around handing food out before it
spoils, with a real, scannable label, and fix finding 2's leftovers on these screens.

**Architecture:**
- **Shared pieces first** (Tasks 1–5): the quantity helper, the wording, the inventory row, the QR code with its
  link, and the scanner. A task that adds a piece also makes the swaps its call sites need, so the app keeps
  compiling.
- **The list** (Tasks 6–8): sections, rows and header, then selecting, then the filter sheet.
- **Details** (Tasks 9–11): the ViewModel's two exceptions, the screen, then the label sheet that replaces the fake
  QR dialog.
- A task records its own `CLAUDE.md`, `TODO.md` and `README.md` changes; there's no separate docs task.

**Tech Stack:** Kotlin, Jetpack Compose with Material 3 (BOM 2026.06.01: `rememberGraphicsLayer`,
`GraphicsLayer.toImageBitmap()`), Navigation Compose, Hilt, Retrofit (`retrofit2.HttpException`). New:
`com.google.zxing:core` 3.5.3 and `com.google.android.gms:play-services-code-scanner` 16.1.0. `minSdk` 26.

**Spec:** `docs/superpowers/specs/2026-12-04-inventory-redesign-design.md`. The approved mockups are in
`docs/superpowers/specs/2026-12-04-inventory-redesign/`. Where a mockup and the spec differ, the spec wins; the spec
lists the known differences. The spec's *Strings* table holds the exact English and Vietnamese for every key this
plan names; a task gives the text only for keys the table doesn't have.

**Path shorthand:** `K/` is `Mobile/app/src/main/java/com/clearchain/app/`, `R/` is `Mobile/app/src/main/res/`, and
`M/` is `Mobile/`. "Both strings files" are `R/values/strings.xml` and `R/values-vi/strings.xml`.

**Not in this plan:**
- **Tests, builds, lint, screenshots and reviews.** The repo has no automated tests, and the user asked for these
  steps to be left out. The spec's *Verification* section lists the checks for later.

## Global Constraints

- **UI only.** No change to any ViewModel, `*State`, `*Event`, use case, repository, API or DTO, except:
  - Task 6: `InventoryState`'s defaults and sort options, the `"distributed_date"` branch in `InventoryViewModel`,
    and `CommonSortOptions.DISTRIBUTED_DATE_*`
  - Task 9: `InventoryDetailViewModel` and `InventoryDetailState` (distribute, not found)
  - Tasks 4, 5: the two libraries, the manifest's scanner meta-data, and the link
- **No literals.** When a task is done, the composables it owns contain no dp, colour or alpha literals:
  `InventoryScreen`, `InventoryDetailScreen`, and every component Tasks 1–11 create or change. Every other line a
  task changes follows the same rule.
  - **Existing tokens:**
    - spacing: 3dp `BadgeVPadding`, 4dp `LabelGap`, 6dp `IconGap`, 8dp `ListGap` / `ControlPadding`, 10dp
      `TileGap`, 12dp `CardPadding`, 16dp `ScreenHPadding`, 24dp `HeaderPadding`, `ScreenPadding`
    - sizes: 1dp `BorderWidth`, 12dp `BadgeIconSize`, 14dp `DetailIconSize`, 18dp `ControlIconSize`, 20dp
      `TitleIconSize`, 28dp `StepDiscSize`, 16dp `StepIconSize`, 2dp `StepLineWidth`, 56dp `ListingThumbnailSize`,
      180dp `DetailPhotoHeight`, 220dp `SimilarCardWidth`, 48dp `MinTouchTarget`
    - elevation: 2dp `SectionElevation`
    - shapes: `ThumbnailShape`, `CardShape`, `ButtonShape`, `ShapeMedium`, `MaterialTheme.shapes.medium`
    - colours: `StatusColors.*`, `ExpiryColors.Soon`, `MaterialTheme.colorScheme.*`
    - type: `WordmarkHeaderStyle` (`K/ui/theme/Type.kt`)
  - **New tokens** are named in their task, each with a KDoc naming its design-system token in backticks or saying
    there is none.
- **Strings.**
  - Every new or changed string goes in both strings files. Counts use `<plurals>`; Vietnamese has only `other`.
  - A key a task leaves unused is deleted from both files after a repo-wide search confirms nothing else uses it.
    Each task names the keys to expect.
  - Sentence case. Vietnamese says "phân phối" for distribute and "mặt hàng" for an item.
- **Heights.** Rows and controls use `heightIn(min = …)`, never a fixed height.
- **Every screen** works in light and dark, in English and Vietnamese (about 30% longer), at 360×640dp, and at font
  scale 2.0.
- **Screen-reader labels** say what the control does. A row that opens something is one item with an
  `onClickLabel`. A picture inside a control that already names itself is silent.
- **Snackbars** from a `uiEvent` collector go through `launchSnackbar(hostState, message)`
  (`K/presentation/components/ClearChainSnackbarHost.kt`), never a suspending `showSnackbar`.
- **Code style.** Star imports, no trailing commas, KDoc on every new declaration, `// ── Title ───` dividers padded
  to column 80 in sentence case, LF, 4-space indents, lines under 120 columns, no change-log comments.
- **Commits.** Each task ends with one commit on `ui/inventory`: a sentence-case imperative subject, a short body,
  and
  ```
  Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
  ```

## Review Focus

There are no test steps, so each line below is written as a requirement inside the task that owns the code, marked
**(Review Focus N)**.

1. **Font scale 2.0 in Vietnamese at 360dp.** Nothing clips: a row's name and "4 kg · Bánh mì và đồ nướng" wrap and
   its Distribute button stays whole (Task 3); details' name drops its category chip below (Task 10); the label's
   text wraps inside its fixed width and the sheet scrolls (Task 11); the bulk bar's label wraps (Task 7).
2. **Odd data.** None of these crashes, prints "null" or "2.0", or leaves an empty line (Tasks 1, 3, 10, 11):
   a fractional quantity (2.5), a quantity of 0, a blank or unknown unit, an unknown or blank category, an
   unparseable expiry date (`daysUntil` gives `Long.MAX_VALUE`), no photo, an item with no `pickupRequestId`, a
   request with no `items`, a blank store name.
3. **Codes and links that aren't ours.** A QR code with plain text, an `https://` link, `clearchain://inventory/`
   with no id, a non-UUID id, an upper-case UUID, a cancelled scan, no Play services, and another NGO's item id each
   end in the right message, never a crash or "HTTP 404" (Tasks 4, 5, 6, 9).
4. **Actions in flight.** A second tap on Distribute, Mark as distributed or Share does nothing while the first runs;
   Back waits on details while distributing; a row's confirmation closes if its item leaves the list; a bulk
   distribute can't be started twice (Tasks 6, 7, 9, 10, 11).
5. **The label in dark.** The code and label are black on white in the dark theme, on screen and in the shared PNG,
   and the PNG's corners outside the rounded card are white, not black (Tasks 4, 11).

---

## Shared pieces

### Task 1: Quantities in the app's language

**Files:**
- Create: `K/presentation/components/Quantity.kt`
- Modify: both strings files, `TODO.md`, `CLAUDE.md`

**Interfaces:**
- Produces:
  ```kotlin
  /** A quantity and its unit in the app's language: "2 kg", "2.5 kg", "1 piece", "5 cái". */
  @Composable
  fun quantityText(quantity: Double, unit: String): String

  /** [quantityText] for a whole quantity. */
  @Composable
  fun quantityText(quantity: Int, unit: String): String
  ```
  Tasks 3, 10 and 11 use it.
- Produces strings: `unit_pieces`, `unit_boxes`, `unit_bags` (plurals, from the spec's table).

- [ ] **Step 1: The number.** A whole quantity prints with no decimals ("2", not "2.0"). Otherwise up to two
  decimals through `NumberFormat.getNumberInstance(LocalConfiguration.current.locales[0])` with
  `maximumFractionDigits = 2`, so Vietnamese gets "2,5" **(Review Focus 2)**.
- [ ] **Step 2: The unit**, matched with `equals(ignoreCase = true)` after `trim()`:
  - `pieces`, `boxes`, `bags`: `pluralStringResource(R.plurals.unit_<x>, count, number)`, where `count` is the whole
    value (capped at `Int.MAX_VALUE`), or 2 for a fraction so English picks `other`.
  - blank: the number alone **(Review Focus 2)**.
  - anything else, including `kg`, `g`, `L`, `mL`: "<number> <unit as stored>".
- [ ] **Step 3: KDoc.** The file's KDoc says other screens still show the stored unit and should move to
  `quantityText` (Cart, requests, Browse, My listings, the dashboards).
- [ ] **Step 4: Docs.**
  - `TODO.md`, *Units are shown as stored*: say the inventory screens and the QR label use `quantityText`
    (`components/Quantity.kt`), and narrow the fix to moving the remaining screens and the unit dropdown onto it.
  - `CLAUDE.md`, *Mobile architecture*: add a bullet under *Shell pieces*: **Quantities.** `quantityText` writes a
    quantity and its unit in the app's language; the inventory screens use it, and other screens still show the
    stored unit.
- [ ] **Step 5: Commit.** Subject: `Write quantities and units in the app's language`.

### Task 2: Say "In stock" and "phân phối"

**Files:**
- Modify: both strings files, `K/presentation/ngo/NgoDashboardScreen.kt` (the inventory tile)

**Interfaces:**
- Produces strings (values only; keys exist): `status_in_stock` English "In stock"; Vietnamese
  `status_distributed` "Đã phân phối", `error_distribute_item_failed` "Không thể phân phối mặt hàng",
  `profile_stat_food_distributed` "Thực phẩm đã phân phối".

- [ ] **Step 1: Strings.** As above. After this, `phân phát` appears nowhere in `R/values-vi/strings.xml` except in
  `not_yet_distributed`, which Task 10 deletes.
- [ ] **Step 2: The NGO dashboard.** The inventory tile's hero label uses `R.string.status_in_stock` instead of
  `status_active`. The grocery and admin dashboards keep `status_active` for listings.
- [ ] **Step 3: Commit.** Subject: `Say "In stock" for inventory and "phân phối" throughout`.

### Task 3: The inventory row

**Files:**
- Create: `K/presentation/ngo/inventory/InventoryRow.kt`, `K/presentation/ngo/inventory/InventoryLines.kt`
- Modify: `K/presentation/components/StatusBadge.kt`, `K/presentation/components/ClearChainButton.kt`
  (`ClearChainOutlinedButton`), both strings files

**Interfaces:**
- Consumes: `quantityText` (Task 1); `daysUntil`, `expiryLabel`, `expiryTextColor` (internal,
  `K/presentation/components/ListingCard.kt`); `CompactDetailRow`, `ProductThumbnail`, `ClearChainCard`,
  `SelectionCircleButton`; `DateTimeUtils.formatDate`.
- Produces:
  ```kotlin
  // StatusBadge.kt
  /** An inventory item's category as text: a known FoodCategory translated, anything else formatted. */
  @Composable
  fun inventoryCategoryLabel(category: String): String

  // InventoryLines.kt
  /** What an item's dated line says, in which colour, beside which icon. */
  data class InventoryStatusLine(val text: String, val color: Color, val icon: ImageVector)

  /** The item's dated line: its expiry while in stock, else when it expired or went out. */
  @Composable
  fun inventoryStatusLine(item: InventoryItem): InventoryStatusLine

  // InventoryRow.kt
  /**
   * One item in the inventory list. A tap calls [onOpen] and a long-press [onSelect] (none when null). [onDistribute]
   * adds the Distribute button. While the list is selecting, [selected] is non-null and the row is one checkbox.
   */
  @Composable
  fun InventoryRow(
      item: InventoryItem,
      onOpen: () -> Unit,
      modifier: Modifier = Modifier,
      onSelect: (() -> Unit)? = null,
      onDistribute: (() -> Unit)? = null,
      selected: Boolean? = null,
      onToggleSelected: () -> Unit = {}
  )

  // ClearChainButton.kt: a new last parameter on ClearChainOutlinedButton
  contentDescription: String? = null
  ```
  Tasks 6, 7, 10 and 11 use these.
- Produces strings: `action_distribute`, `cd_distribute_named`, `inventory_expired_on`, `inventory_distributed_on`.

- [ ] **Step 1: `inventoryCategoryLabel`.** Move the lookup out of `InventoryCategoryBadge` (match
  `FoodCategory.name` ignoring case after `trim()`, else `formatCategoryName`); the badge calls it. A blank category
  gives "" **(Review Focus 2)**.
- [ ] **Step 2: `inventoryStatusLine`.**
  - `ACTIVE`: `expiryLabel(daysUntil(item.expiryDate), item.expiryDate)`, `expiryTextColor(days)`, `Icons.Default.Event`.
  - `EXPIRED`: `inventory_expired_on` with `DateTimeUtils.formatDate(item.expiryDate)`, `colorScheme.error`,
    `Icons.Default.EventBusy`.
  - `DISTRIBUTED`: `inventory_distributed_on` with the formatted `distributedAt`, or `status_distributed` alone when
    `distributedAt` is null, `colorScheme.onSurfaceVariant`, `Icons.Default.VolunteerActivism`
    **(Review Focus 2)**.
- [ ] **Step 3: `ClearChainOutlinedButton(contentDescription)`.** When set, the button is announced as exactly that
  text once (its label isn't read a second time). Existing callers are unchanged.
- [ ] **Step 4: `InventoryRow`.** Built like `ListingRow` (`K/presentation/grocery/mylistings/ListingRow.kt`):
  - `ClearChainCard` with a `BorderWidth` `primary` border while `selected == true`; the row inside is padded by
    `CardPadding`, `spacedBy(CardPadding)`, centred vertically.
  - While selecting: `SelectionCircleButton(checked = selected == true, onCheckedChange = null)` first, and the
    whole row is `toggleable(role = Role.Checkbox)`. Otherwise `combinedClickable(onClick = onOpen, onClickLabel =
    cd_open_inventory_item, onLongClick = onSelect, onLongClickLabel = action_select when onSelect != null)`.
  - `ProductThumbnail(item.photoUrl, contentDescription = null, size = ListingThumbnailSize)`.
  - A column (`weight(1f)`, `spacedBy(LabelGap)`): the name (`titleSmall` SemiBold, `onSurface`, wraps); then
    `"${quantityText(item.quantity, item.unit)} · ${inventoryCategoryLabel(item.category)}"` in `bodySmall`
    `onSurfaceVariant`, dropping " · " when the category is blank; then `CompactDetailRow` from
    `inventoryStatusLine(item)` (`textColor` and `icon` from it).
  - When `onDistribute != null` and not selecting: under the column's lines, aligned to the end,
    `ClearChainOutlinedButton(text = action_distribute, icon = Icons.Default.VolunteerActivism, contentDescription =
    cd_distribute_named(item.productName), onClick = onDistribute)`. In Vietnamese at 2.0 the name and category
    wrap and the button keeps its whole label **(Review Focus 1)**.
- [ ] **Step 5: Commit.** Subject: `Add a compact inventory row`.

### Task 4: The QR code and the label's link

**Files:**
- Create: `K/presentation/components/QrCode.kt`, `K/util/InventoryLabelLink.kt`
- Modify: `M/gradle/libs.versions.toml`, `M/app/build.gradle.kts`, `K/ui/theme/Color.kt`,
  `K/presentation/navigation/NavGraph.kt` (the `InventoryDetail` destination), `TODO.md`, `CLAUDE.md`

**Interfaces:**
- Produces:
  ```kotlin
  // Color.kt
  /** The printed label's colours: no design-system token. The same in both themes, because scanners need dark on light. */
  object LabelColors {
      val Paper = Color.White
      val Ink = Color.Black
  }

  // QrCode.kt
  /** [content] as a QR code, Ink on Paper with a four-module quiet zone, filling [modifier]'s square size. Not read. */
  @Composable
  fun QrCode(content: String, modifier: Modifier = Modifier)

  // InventoryLabelLink.kt
  /** The link a QR label holds: clearchain://inventory/{itemId}. */
  object InventoryLabelLink {
      const val PATTERN = "clearchain://inventory/{itemId}"
      fun uri(itemId: String): String
      /** The item id when [raw] is a label's link with a UUID, else null. */
      fun parse(raw: String): String?
  }
  ```
  Task 5 uses `parse`; Task 11 uses `QrCode`, `uri` and `LabelColors`.

- [ ] **Step 1: The library.** `libs.versions.toml`: `zxing = "3.5.3"` and
  `zxing-core = { group = "com.google.zxing", name = "core", version.ref = "zxing" }`. `build.gradle.kts`:
  `implementation(libs.zxing.core)`.
- [ ] **Step 2: `LabelColors`** in `Color.kt`, as above.
- [ ] **Step 3: `QrCode`.** `remember(content)` a `BitMatrix` from `QRCodeWriter().encode(content,
  BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
  EncodeHintType.MARGIN to 0))`. A `Canvas` fills `LabelColors.Paper`, then draws each set module as an `Ink`
  square, with the matrix inset by four modules on every side; module size is the canvas width over (matrix width
  + 8). Draw modules on whole pixels so adjacent squares leave no hairlines **(Review Focus 5)**.
- [ ] **Step 4: `InventoryLabelLink`.**
  - `uri(id)` = `"clearchain://inventory/$id"`.
  - `parse(raw)`: `trim()`, then accept only scheme `clearchain` and host `inventory` (ignoring case) with exactly one
    path segment matching `^[0-9a-fA-F]{8}-([0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$`, returned lower-cased. Plain text,
    other schemes, a missing or extra segment, or a non-UUID give null **(Review Focus 3)**.
- [ ] **Step 5: The deep link.** `NavGraph`'s `InventoryDetail` destination gets
  `deepLinks = listOf(navDeepLink { uriPattern = InventoryLabelLink.PATTERN })`. Its insets change in Task 10.
- [ ] **Step 6: Docs.**
  - `TODO.md`, new entry under *Bugs*, **Links don't open while the app is running**: `MainActivity` is
    `singleTask`, and `onNewIntent` handles notification extras but never passes a `clearchain://` link to the
    `NavController`, so a link opened while the app runs (a phone camera scanning a QR label, a shared listing link)
    only brings the app forward. Fix: hand the intent to `navController.handleDeepLink`. Why deferred: app-shell
    navigation, outside the inventory screens.
  - `CLAUDE.md`, under *Shell pieces*, a bullet **QR labels.** `QrCode` draws a code black on white
    (`LabelColors`) in both themes; `InventoryLabelLink` builds and reads an item's link,
    `clearchain://inventory/{id}`, which opens item details.
- [ ] **Step 7: Commit.** Subject: `Draw real QR codes and give inventory items a link`.

### Task 5: The label scanner

**Files:**
- Create: `K/presentation/ngo/inventory/LabelScanner.kt`
- Modify: `M/gradle/libs.versions.toml`, `M/app/build.gradle.kts`, `M/app/src/main/AndroidManifest.xml`, `README.md`,
  `CLAUDE.md`

**Interfaces:**
- Consumes: `InventoryLabelLink.parse` (Task 4).
- Produces:
  ```kotlin
  /**
   * Starts Google's code scanner for QR codes. A ClearChain label calls [onItem] with its item id, any other code
   * [onNotALabel], and a scanner that can't start [onUnavailable]. A cancelled scan calls nothing.
   */
  @Composable
  fun rememberLabelScanner(
      onItem: (itemId: String) -> Unit,
      onNotALabel: () -> Unit,
      onUnavailable: () -> Unit
  ): () -> Unit
  ```
  Task 6 uses it.

- [ ] **Step 1: The library.** `libs.versions.toml`: `playServicesCodeScanner = "16.1.0"` and
  `play-services-code-scanner = { group = "com.google.android.gms", name = "play-services-code-scanner",
  version.ref = "playServicesCodeScanner" }`. `build.gradle.kts`: `implementation(libs.play.services.code.scanner)`.
- [ ] **Step 2: The manifest.** Inside `<application>`:
  `<meta-data android:name="com.google.mlkit.vision.DEPENDENCIES" android:value="barcode_ui" />`.
- [ ] **Step 3: `rememberLabelScanner`.** Holds the three callbacks with `rememberUpdatedState`. The returned
  function builds `GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAutoZoom()`,
  gets `GmsBarcodeScanning.getClient(LocalContext.current, options)`, and calls `startScan()` with
  `addOnSuccessListener` (`rawValue` through `parse`: id → `onItem`, null or no `rawValue` → `onNotALabel`),
  `addOnCanceledListener` (nothing) and `addOnFailureListener` (`onUnavailable`) **(Review Focus 3)**.
- [ ] **Step 4: Docs.**
  - `README.md`, *Dependencies*: "An emulator image or device with Google Play services, to scan QR labels".
  - `CLAUDE.md`, the *QR labels* bullet: Inventory's scan button uses Google's code scanner
    (`rememberLabelScanner`), which needs Google Play services and no camera permission.
- [ ] **Step 5: Commit.** Subject: `Scan QR labels with Google's code scanner`.

## The inventory list

### Task 6: The list, grouped by what to do next

**Files:**
- Create: `K/presentation/ngo/inventory/InventorySections.kt`
- Modify: `K/presentation/ngo/inventory/InventoryScreen.kt`, `InventoryState.kt`, `InventoryViewModel.kt`;
  `K/presentation/components/FilterComponents.kt` (`CommonSortOptions`), `K/presentation/components/ListingCard.kt`,
  `K/presentation/grocery/mylistings/MyListingsScreen.kt`; both strings files; `TODO.md`, `CLAUDE.md`
- Delete: `K/presentation/components/InventoryItemCard.kt`

**Interfaces:**
- Consumes: `InventoryRow` (Task 3), `rememberLabelScanner` (Task 5), `ListSectionHeading`, `ListAreaState`,
  `ConfirmDialog`, `DismissWhenFinished`, `launchSnackbar`.
- Produces:
  ```kotlin
  // ListingCard.kt, beside daysUntil
  /** Days within which food in stock counts as expiring soon, as the photo strip and expiry colour do. */
  internal const val EXPIRING_SOON_DAYS = 3L

  // InventorySections.kt
  /** The list's groups in order, each with its heading's label, icon and tint. */
  enum class InventorySection(@StringRes val label: Int, val icon: ImageVector, val tint: Color)

  /** [items] grouped by section, sections in order, each keeping the items' order; empty sections dropped. */
  fun groupBySection(items: List<InventoryItem>): List<Pair<InventorySection, List<InventoryItem>>>
  ```
- Produces strings: `cd_scan_qr_label`, `snack_not_a_clearchain_label`, `snack_scanner_unavailable`,
  `distribute_confirm_title`, `distribute_confirm_message`, `empty_nothing_in_stock`,
  `empty_nothing_in_stock_subtitle`, `empty_nothing_distributed`, `empty_nothing_expired`, and
  `action_mark_distributed` English changed to "Mark as distributed".
- Removes strings, after a search: `mark_distributed_confirm`.

- [ ] **Step 1: State and sort.**
  - `InventoryState`: `selectedStatusTab` defaults to `null`; `selectedSort` to `CommonSortOptions.EXPIRY_ASC`;
    `availableSortOptions` = `EXPIRY_ASC`, `EXPIRY_DESC`, `CREATED_DATE_DESC`, `CREATED_DATE_ASC`, `NAME_ASC`,
    `NAME_DESC`.
  - `InventoryViewModel.applyFilters`: drop the `"distributed_date"` branch.
  - `CommonSortOptions`: delete `DISTRIBUTED_DATE_ASC` and `DISTRIBUTED_DATE_DESC`.
- [ ] **Step 2: The shared threshold.** Add `EXPIRING_SOON_DAYS` to `ListingCard.kt`; `MyListingsScreen` drops its
  private copy and uses it.
- [ ] **Step 3: `InventorySection`.** Entries in order, per the spec (*Inventory sections*):
  `EXPIRING_SOON(listing_expiring_soon, Schedule, ExpiryColors.Soon)`,
  `IN_STOCK(status_in_stock, Inventory2, StatusColors.Available)`,
  `EXPIRED(status_expired, Warning, StatusColors.Expired)`,
  `DISTRIBUTED(status_distributed, Done, StatusColors.Distributed)`. An `ACTIVE` item is `EXPIRING_SOON` when
  `daysUntil(expiryDate) <= EXPIRING_SOON_DAYS`, so an unreadable date (`Long.MAX_VALUE`) is `IN_STOCK`
  **(Review Focus 2)**.
- [ ] **Step 4: The header.**
  - `ListHeaderSearchRow` actions, in order: Scan (`ClearChainActionIconButton(Icons.Default.QrCodeScanner,
    cd_scan_qr_label)`, calling the scanner), Export CSV (as today), Filters in its `BadgedBox` (named
    `cd_open_filters`, or `cd_open_filters_active` with the count while filters are set).
  - The scanner: `onItem` → `onNavigateToItemDetail(id)`; `onNotALabel` and `onUnavailable` → `launchSnackbar` with
    their strings.
  - Chips: `filter_all` (null), `status_in_stock` (`ACTIVE`), `status_distributed`, `status_expired`.
- [ ] **Step 5: The list.** In the `LazyColumn` (`ScreenPadding`, `spacedBy(ListGap)`), for each
  `groupBySection(state.filteredItems)` pair: an item keyed `"section_${name}"` with `ListSectionHeading(icon, tint,
  label, count, countLabel = R.plurals.n_items)`, then an `InventoryRow` per item keyed by id:
  - `onOpen`: `onNavigateToItemDetail(item.id)`; `onToggleSelected`: `ToggleItemSelection(item.id)`.
  - `onDistribute`: for `ACTIVE` items while not selecting; it sets the screen's `confirmingItemId`.
  - `onSelect`: for `ACTIVE` items only. When the chip isn't In stock, send `StatusTabChanged(ACTIVE)` first; then
    `ToggleItemSelection(item.id)`.
  - `selected`: `item.id in state.selectedIds` while `state.isSelectionMode`, else null.
  - The trailing `Spacer(80.dp)` and the old `Box` overlay go.
- [ ] **Step 6: The row's confirmation.** `var confirmingItemId by rememberSaveable { mutableStateOf<String?>(null) }`.
  While it names an item still in `state.filteredItems`, show `ConfirmDialog(icon = VolunteerActivism, title =
  distribute_confirm_title(name), message = distribute_confirm_message, confirmLabel = action_mark_distributed,
  confirmIcon = VolunteerActivism, confirmLoading = state.distributingItemId == id, onConfirm =
  DistributeItem(id))`. `DismissWhenFinished(state.distributingItemId == id)` clears it; so does the item leaving
  the list **(Review Focus 4)**.
- [ ] **Step 7: Empty states.** When `filteredItems` is empty and `allItems` isn't:
  - a blank search, no category and no expires-by date (only the chip): `ACTIVE` → `ListAreaState.Empty(Inventory2,
    empty_nothing_in_stock, empty_nothing_in_stock_subtitle, empty_action_browse_food, onBrowseFood)`; `DISTRIBUTED`
    → `(VolunteerActivism, empty_nothing_distributed)`; `EXPIRED` → `(EventBusy, empty_nothing_expired)`.
  - otherwise: as today (`empty_no_inventory_filter`, `empty_try_filters`).
  - No inventory at all, loading and error: as today.
- [ ] **Step 8: Snackbars and literals.** The collector uses `launchSnackbar`. Replace every dp literal in the file
  with its token, except in the bulk bar's `Surface`, which Task 7 replaces whole; the no-literals rule applies to
  this file once Task 7 is done.
- [ ] **Step 9: Delete `InventoryItemCard.kt`.** Search first: nothing else uses `InventoryItemCard` or
  `CompactInventoryRow`.
- [ ] **Step 10: Docs.**
  - `TODO.md`, *Snackbars hold up the next event*: the NGO line keeps only `InventoryDetailScreen`.
  - `CLAUDE.md`, *List states*: add Inventory to the sectioned lists ("My listings, both request lists, Inventory"),
    and say Inventory's sections are Expiring soon, In stock, Expired and Distributed (`InventorySection`), keeping
    the list's sort. *Listing cards*: after "My listings uses the compact `ListingRow`", add that Inventory uses
    `InventoryRow` (`ngo/inventory`) the same way, with a labelled Distribute in place of the pencil.
- [ ] **Step 11: Commit.** Subject: `Group inventory by what to hand out next`.

### Task 7: Selecting and bulk distribute

**Files:**
- Modify: `K/presentation/ngo/inventory/InventoryScreen.kt`, both strings files, `CLAUDE.md`

**Interfaces:**
- Consumes: `BottomActionBar`, `SelectionCircleButton(name)`, `ResultsCountAndSort(countText, leadingContent)`,
  `ConfirmDialog`.
- Produces strings: `n_items_selected`, `action_mark_n_distributed`, `bulk_distribute_confirm_title`,
  `bulk_distribute_confirm_message` (all plurals).
- Removes strings, after a search: `action_distribute_count`.

- [ ] **Step 1: The count row.** While selecting, `countText = pluralStringResource(n_items_selected, n, n)` (the
  hard-coded English goes) and `leadingContent` is `SelectionCircleButton(checked = state.allSelected,
  onCheckedChange = SelectAll / DeselectAll, enabled = !state.isBulkOperating, name = cd_clear_selection when all
  are selected, else cd_select_all)`.
- [ ] **Step 2: Changing chips ends the selection.** While `state.isSelectionMode`, a chip tap sends `DeselectAll`
  before `StatusTabChanged`.
- [ ] **Step 3: The bar.** Replace the hand-built `Surface` with a `BottomActionBar` placed as My listings'
  `BulkActionBar` (`K/presentation/grocery/mylistings/MyListingsScreen.kt`), shown while selecting with
  `selectedCount > 0` (same slide animation). It holds one full-width `ClearChainButton(text =
  action_mark_n_distributed(activeSelectedCount), icon = VolunteerActivism, enabled = activeSelectedCount > 0 &&
  !isBulkOperating, loading = isBulkOperating)` that opens the bulk confirmation. Its label wraps at 2.0 in
  Vietnamese **(Review Focus 1)**.
- [ ] **Step 4: The bulk confirmation.** `var confirmingBulk by rememberSaveable { mutableStateOf(false) }`.
  `ConfirmDialog(icon = VolunteerActivism, title = bulk_distribute_confirm_title(n), message =
  bulk_distribute_confirm_message(n), confirmLabel = action_mark_distributed, confirmIcon = VolunteerActivism)`,
  `n` = `activeSelectedCount`. Confirm sends `BulkDistribute` and closes it; the button is disabled while
  `isBulkOperating`, so it can't run twice **(Review Focus 4)**.
- [ ] **Step 5: Docs.** `CLAUDE.md`, *Selecting rows*: "My listings and Inventory work this way; Verify still uses the
  unnamed clickable circle."
- [ ] **Step 6: Commit.** Subject: `Ask before marking a selection distributed`.

### Task 8: The filter sheet

**Files:**
- Modify: `K/presentation/ngo/inventory/InventoryScreen.kt` (`InventoryFilterSheet`), both strings files

**Interfaces:**
- Produces strings: `filters_show_items` (plurals).

- [ ] **Step 1: Rebuild `InventoryFilterSheet` as `MyListingsFilterSheet`**
  (`K/presentation/grocery/mylistings/MyListingsScreen.kt`): the title row is a `FlowRow` (`advanced_filters`, then
  Clear All while `activeFilterCount > 0`); the category `FlowRow` spaced by `ListGap`; `ExpiresByFilterSection`;
  a full-width `ClearChainButton(pluralStringResource(filters_show_items, n, n))` with `n =
  state.filteredItems.size`, which dismisses. No literals; the fully-qualified `FlowRow` becomes an import.
- [ ] **Step 2: Commit.** Subject: `Say how many items the inventory filters leave`.

## Item details

### Task 9: Distribute from details, and say when an item isn't yours

**Files:**
- Modify: `K/presentation/ngo/inventorydetail/InventoryDetailViewModel.kt`, `InventoryDetailState.kt`, both strings
  files

**Interfaces:**
- Consumes: `DistributeItemUseCase` (`K/domain/usecase/inventory/`, returns `Result<InventoryItem>`),
  `ApiErrorUtils.messageOr`.
- Produces:
  ```kotlin
  // InventoryDetailState
  val isDistributing: Boolean = false

  // InventoryDetailViewModel
  /** Marks the item distributed once; the screen asks first. */
  fun distribute()
  ```
  Task 10 uses them.
- Produces strings: `error_item_not_in_inventory`.

- [ ] **Step 1: `distribute()`.** Returns at once if `isDistributing` or the item isn't `ACTIVE`. Sets
  `isDistributing`, calls the use case, clears it. Success: `item` becomes the result and `snack_item_distributed`
  is sent. Failure: `ApiErrorUtils.messageOr(e, context.getString(R.string.error_distribute_item_failed))` is sent
  **(Review Focus 4)**.
- [ ] **Step 2: Not found.** In `loadItem`'s failure branch, an `HttpException` with `code()` 404 or 400 gives
  `context.getString(R.string.error_item_not_in_inventory)`; other failures keep today's message
  **(Review Focus 3)**.
- [ ] **Step 3: Commit.** Subject: `Distribute from item details and say when an item isn't yours`.

### Task 10: Item details

**Files:**
- Modify: `K/presentation/ngo/inventorydetail/InventoryDetailScreen.kt`,
  `K/presentation/components/SharedDetailComponents.kt` (delete `ImageActionButton`),
  `K/presentation/navigation/NavGraph.kt`, both strings files, `TODO.md`, `CLAUDE.md`

**Interfaces:**
- Consumes: Task 9's `isDistributing` and `distribute()`; `quantityText`; `inventoryStatusLine`;
  `InventoryCategoryBadge`, `InventoryStatusBadge`, `ExpiryUrgencyBanner`, `FoodImagePlaceholder`,
  `BadgeBesideOrBelow`, `SectionCard`, `AvatarImage(clickLabel)`, `BottomActionBar`, `ScreenTitleRow(actions)`,
  `ClearChainActionIconButton`, `ListingCard`, `PickupRequest.groceryLabel()`.
- Produces strings: `inventory_detail_title` (new text), `cd_show_qr_label`, `section_timeline`, `inventory_not_yet`,
  `inventory_not_distributed`, `inventory_step_expiry_date`, `section_where_from`, `inventory_pickup_of_n_items`
  (plurals), `more_from_named`.
- Removes strings, after a search: `section_item_details`, `section_lifecycle`, `section_source`, `label_listing`,
  `label_original_qty`, `view_full_request`, `action_view_grocery_profile`, `not_yet_distributed`,
  `label_more_from_store`, `generate_qr_label`.

- [ ] **Step 1: Scaffold and insets.** `Scaffold(contentWindowInsets = KeyboardOrNavigationBar, containerColor =
  colorScheme.background, snackbarHost, bottomBar)`, as `ListingDetailScreen` does. `NavGraph`'s `InventoryDetail`
  moves to `SystemBarInsets.StatusBar`. The collector uses `launchSnackbar`. Loading and error stay as today
  (`LoadingState`; `EmptyState` with the message and Retry), the message now translated by Task 9.
- [ ] **Step 2: Title row.** `ScreenTitleRow(inventory_detail_title, onBack, backEnabled = !state.isDistributing)`;
  for an `ACTIVE` item its `actions` hold `ClearChainActionIconButton(Icons.Default.QrCode2, cd_show_qr_label,
  onClick = viewModel::showQrSheet)` **(Review Focus 4)**.
- [ ] **Step 3: Header.** A scrolling `Column` (`ScreenPadding`, `spacedBy(ListGap)`):
  - The photo, built like `ListingDetailScreen`'s private `ListingPhoto`: `Surface` at `DetailPhotoHeight`,
    `shapes.medium`, `SectionElevation`; the image opens `FullPhotoDialog`, announced `cd_view_photo(name)`;
    `FoodImagePlaceholder` without one **(Review Focus 2)**. `InventoryStatusBadge` at the top end; for `ACTIVE`
    or `EXPIRED`, `ExpiryUrgencyBanner(daysUntil(expiry))` at the bottom. No avatar, no QR button.
  - `BadgeBesideOrBelow(text = the name in headlineSmall Bold, badge = InventoryCategoryBadge)`, the badge left out
    for a blank category **(Review Focus 1)**.
  - One line: `quantityText(...)` in `onSurface` SemiBold, " · ", then the status line's text in its colour.
- [ ] **Step 4: Timeline.** `SectionCard(section_timeline)` replacing both old cards. The old `LifecycleStep` becomes
  a step drawn with `StepDiscSize`, `StepIconSize` and joined by a `StepLineWidth` rail in `outlineVariant`; each
  step is one node read "<name>, <value>" (`mergeDescendants`). Steps, per the spec (*Timeline*):
  - `ACTIVE`: Received (done) · `inventory_step_expires` in `expiryTextColor` · Distributed, `inventory_not_yet`
  - `EXPIRED`: Received (done) · `inventory_step_expired` in `error` · Distributed, `inventory_not_distributed`
  - `DISTRIBUTED`: Received (done) · Distributed (done) · `inventory_step_expiry_date`, `onSurfaceVariant`
  A done step's disc is `primaryContainer` with a `primary` icon; a pending one `surfaceVariant` with
  `onSurfaceVariant`.
- [ ] **Step 5: Where it came from.** While `isLoadingRequest`, a `SectionCard(section_where_from)` with
  `LoadingState(message = loading_source_info)`. Once `relatedRequest` is set:
  - Donated by: a row (`heightIn(min = MinTouchTarget)`, one node, `clickable(onClickLabel =
    cd_open_profile_of(groceryLabel()))` → `onNavigateToPublicProfile(groceryId)`): `AvatarImage` (silent), a
    column of `donated_by` over the store's name, and `Icons.Default.ChevronRight`.
  - The pickup: the same shape (`onClickLabel = cd_open_request_details` → `onNavigateToRequestDetail(id)`):
    `ReceiptLong`, a column of `inventory_pickup_of_n_items(n)` over the names. Names are `items.map {
    it.listingTitle }.filter { it.isNotBlank() }`, joined with ", ", with `n = items.size`; with no items, the
    request's `listingTitle` and `n = 1`. A blank list of names leaves the second line out **(Review Focus 2)**.
  - No request, or it failed: no card.
- [ ] **Step 6: More from the store.** As today, titled `more_from_named(groceryLabel())`, each `ListingCard` at
  `SimilarCardWidth`, `LazyRow` spaced by `CardPadding`.
- [ ] **Step 7: Bottom bar.** For an `ACTIVE` item, `BottomActionBar { ClearChainButton(action_mark_distributed,
  icon = VolunteerActivism, loading = state.isDistributing, onClick = open the confirmation) }`. The confirmation is
  Task 6's (`distribute_confirm_title`, `distribute_confirm_message`), held in `rememberSaveable`, confirm calling
  `viewModel.distribute()` and closing when `isDistributing` settles (`DismissWhenFinished`). After success the item
  is `DISTRIBUTED`, so the bar and the QR icon go.
- [ ] **Step 8: Cleanup.** Delete `InventoryHeroCard`, `InventoryDetailRow`, `formatInventoryQuantity`,
  `daysUntilExpiry`, `expirySummaryText`, `expirySummaryColor` and every literal (`Color(0xCC…)`, `0.4f`, dp). Keep
  `QrLabelDialog` until Task 11. Delete `ImageActionButton` after a search shows no other caller.
- [ ] **Step 9: Docs.**
  - `TODO.md`, *Snackbars hold up the next event*: drop the NGO line.
  - `CLAUDE.md`, *System bars*: add item details to the `StatusBar` list. *Bottom action bars*: add item details to
    the screens that keep their main action in a `BottomActionBar`.
- [ ] **Step 10: Commit.** Subject: `Lay out item details as one timeline and its source, with distribute at hand`.

### Task 11: The QR label sheet

**Files:**
- Create: `K/presentation/ngo/inventorydetail/InventoryLabel.kt`, `K/presentation/ngo/inventorydetail/QrLabelSheet.kt`
- Modify: `K/presentation/ngo/inventorydetail/InventoryDetailScreen.kt`, `K/ui/theme/Dimens.kt`,
  `R/xml/file_paths.xml`, both strings files, `CLAUDE.md`

**Interfaces:**
- Consumes: `QrCode`, `LabelColors`, `InventoryLabelLink.uri` (Task 4); `quantityText` (Task 1);
  `inventoryCategoryLabel` (Task 3); `FeedSheetHeader`; `ClearChainButton(loading)`.
- Produces:
  ```kotlin
  // Dimens.kt
  /** The QR label's printed width: no design-system token yet. */
  val QrLabelWidth = 260.dp
  /** The code on the QR label: no design-system token yet. */
  val QrCodeSize = 160.dp

  // InventoryLabel.kt
  /** The label as printed: the mark, the code, and the item's facts, black on white. Read as one. */
  @Composable
  fun InventoryLabel(item: InventoryItem, storeName: String?, modifier: Modifier = Modifier)

  // QrLabelSheet.kt
  /** The QR label in a sheet, with Share label. */
  @Composable
  fun QrLabelSheet(item: InventoryItem, storeName: String?, onDismiss: () -> Unit)

  /** Writes [bitmap] to cache/labels/<itemId>.png and opens the share sheet; false when it couldn't. */
  suspend fun shareLabelPng(context: Context, itemId: String, bitmap: ImageBitmap): Boolean
  ```
- Produces strings: `qr_label_title`, `qr_label_message`, `cd_qr_label_for`, `label_from_received`,
  `label_received_on`, `snack_label_share_failed`, and `btn_share_label` English changed to "Share label".
- Removes strings, after a search: `qr_item_label_title`, `msg_qr_label`, `label_product`, `label_category_short`,
  `label_quantity_short`, `label_expires_short`, `label_id`.

- [ ] **Step 1: `InventoryLabel`.** A `Surface(color = LabelColors.Paper, contentColor = LabelColors.Ink, shape =
  CardShape, border = BorderStroke(BorderWidth, LabelColors.Ink))` of `width(QrLabelWidth)`, padded by
  `CardPadding`, a centred column spaced by `LabelGap`:
  - a row at the start: `Icons.Default.Eco` at `ControlIconSize` and "ClearChain" in
    `WordmarkHeaderStyle.copy(fontSize = typography.titleSmall.fontSize)`
  - `QrCode(InventoryLabelLink.uri(item.id), Modifier.size(QrCodeSize))`
  - the name (`titleMedium` Bold, centred, wraps)
  - `quantityText` · `inventoryCategoryLabel` (" · " dropped for a blank category)
  - `listing_expires_on(formatDate(expiry))`, Bold
  - `label_from_received(storeName, formatDate(receivedAt))`, or `label_received_on(...)` when `storeName` is
    null or blank
  - the first eight characters of `item.id`, upper-cased, in `FontFamily.Monospace`
  Text wraps; the label grows taller at 2.0 **(Review Focus 1, 2)**. The whole label is one node with
  `contentDescription = cd_qr_label_for(name)` followed by its lines (`clearAndSetSemantics`).
- [ ] **Step 2: `QrLabelSheet`.** `ModalBottomSheet(skipPartiallyExpanded = true)`, a scrolling column padded by
  `ScreenHPadding` and spaced by `CardPadding`: `FeedSheetHeader(qr_label_title, onClose = onDismiss)`;
  `qr_label_message` in `bodyMedium` `onSurfaceVariant`; the label centred, drawn through a `rememberGraphicsLayer()`
  recorded in `drawWithContent`; a full-width `ClearChainButton(btn_share_label, icon = Share, loading = sharing)`;
  then `HeaderPadding` of space below it.
  Share (ignored while `sharing`) calls `toImageBitmap()` on the layer and then `shareLabelPng`; `false` shows
  `snack_label_share_failed` through a local `SnackbarHostState` in the sheet **(Review Focus 4)**.
- [ ] **Step 3: `shareLabelPng`.** On `Dispatchers.IO`: draw the bitmap onto a white `android.graphics.Bitmap` of the
  same size (so the corners outside the rounded card are white, not transparent or black)
  **(Review Focus 5)**, compress it as PNG to `File(context.cacheDir, "labels/<itemId>.png")`, and get its URI from
  `FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)`. Then on the main thread start
  `Intent.createChooser(Intent(ACTION_SEND).setType("image/png").putExtra(EXTRA_STREAM, uri)
  .addFlags(FLAG_GRANT_READ_URI_PERMISSION), share_item_label)`. Any exception returns false.
- [ ] **Step 4: `file_paths.xml`.** Add `<cache-path name="labels" path="labels/" />`.
- [ ] **Step 5: Wire it.** `InventoryDetailScreen` shows `QrLabelSheet(item, state.relatedRequest?.groceryLabel(),
  onDismiss = viewModel::dismissQrSheet)` while `state.showQrSheet` and the item is `ACTIVE`. Delete
  `QrLabelDialog`, `LabelRow` and `generateQrMatrix`.
- [ ] **Step 6: Docs.** `CLAUDE.md`, the *QR labels* bullet: item details' title-row icon opens `QrLabelSheet`;
  `InventoryLabel` draws the label once for the sheet and the shared PNG, in the app's language.
- [ ] **Step 7: Commit.** Subject: `Print a real QR label and share it as a picture`.
