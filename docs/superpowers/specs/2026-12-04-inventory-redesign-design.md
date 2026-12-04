# NGO inventory redesign

**Date:** 2026-12-04 · **Branch:** `ui/inventory` · **Status:** approved 2026-12-04

Covers the screens an NGO uses to track the food it has picked up, in the Android app (`Mobile/`):

- the inventory list (the Inventory tab), with its filter sheet and bulk selection
- item details
- the QR label, and a new way to scan one

Before screenshots are in `D:\ClearChain-screens\before\3-ngo` (08–11). They show only expired items, so the
Distribute button and the QR label were never captured. The approved mockups are in `2026-12-04-inventory-redesign/`
next to this file. They open in a plain browser (they load Google Fonts and Material Icons):

- `list.html`: option A was chosen
- `details.html`: option B was chosen (the QR label as an icon in the title row)

Where a mockup and this document differ, this document wins. The known differences:

- **Rows** follow My listings' `ListingRow`: the selection circle is at the start, and the category is text in the
  quantity line ("3 kg · Meat"), not a chip. The mockups draw a chip and a circle at the top right.
- **"In stock" in Vietnamese** is "Còn hàng", the existing `status_in_stock` that Analytics already uses. The
  mockups say "Còn trong kho".
- **Details have no "Picked up" row.** The Timeline's Received step gives the same date.
- **The pickup row's caption** is "From a pickup of 2 items", not "Part of a pickup of 2 items".
- **The label sheet's line** says "Scanning it with ClearChain opens this item." The mockup says anyone with the app
  can mark it distributed, but the server opens an item only for the NGO that owns it.
- **A distributed item's last step** is "Expiry date", in date order after Distributed.

## Intent

The user accepted this account of how an NGO uses inventory:

- **Hand food out before it spoils.** Food lands in inventory when a pickup is confirmed, one row per item picked
  up. The NGO's job is to hand it out before its expiry date and record that it went out.
- **Keep an honest record** of what came in, from which store, and when it went out, for the NGO's own reports
  (the CSV export) and to trace food back to its source.
- **Expired food is history, not a task.** The server has no way to discard an item, so expired items stay as a
  record.

A printed **QR label** ties a box on the shelf to its record. A volunteer scans the label with ClearChain, the item
opens, and they mark it distributed on the spot.

Today each part fails somewhere:

- **The list hides what matters.** It opens on Active, so an NGO whose stock has all expired sees "No items match
  your filters" though nothing was filtered. Each card is a 140dp photo plus four lines, about one and a half per
  screen. "Newest" and "Oldest" sort the same way: both use `"distributed_date"`, which sorts by the date
  distributed, so stock still on the shelf stays in server order.
- **Details can't act.** Mark as distributed is only on the list's cards. The server's "expires in 2 days" push
  (`CheckExpiringInventory`) opens details, which can't do what the push asks.
- **Details repeat themselves and mislead.** Quantity, expiry and received date appear in the header, in Item
  Details and again in Item Lifecycle. For a cart pickup, Source Traceability shows "Listing: 2 items", the server's
  English summary of the whole request (`PickupRequestSummary.Title`), and "Original qty: 4", the sum of every item
  in it, with no unit.
- **The QR code isn't real.** `generateQrMatrix` draws a pattern from the id's bytes that no scanner can read, in
  `onSurface`, so in the dark theme it's light on dark. The app has no QR library and nothing scans.

This work fixes the remaining parts of finding 2 from `D:\ClearChain-screens\before\README.md` on these screens,
the `TODO.md` entry *Snackbars hold up the next event* for `InventoryScreen` and `InventoryDetailScreen`, the
inventory part of the *Units are shown as stored* entry, and the problems above. Those problems come from reading
the code and the screenshots; none has been reproduced on a device beyond the screenshots.

## Goals

- **The list leads with what to hand out next:** Expiring soon, then In stock, then Expired and Distributed.
- **Mark as distributed is one tap away** on the list, on details and from the expiry push, and always asks first.
- **Details say each fact once**, and say truthfully where the food came from.
- **A real QR label** that scans, prints black on white in both themes, and opens the item from ClearChain's own
  scanner.
- **Fix finding 2 on these screens:**
  - the hard-coded "N items selected"
  - the raw category on the QR label
  - the server's English "2 items" on the Source card
  - Vietnamese using both "phân phát" and "phân phối" for "distributed"
- **Units read right on these screens** ("5 cái", "1 piece", "2 kg" rather than "2.0 kg").
- **Work everywhere:** light and dark, English and Vietnamese (Vietnamese runs about 30% longer), a 720×1280
  (360×640dp) screen, and font scales up to 200%.
- **Screen-reader labels say what each control does.**

## Non-goals

- **Distributing part of an item.** `PUT /inventory/{id}/distribute` marks the whole item distributed.
- **Discarding expired food.** The server has no endpoint for it.
- **Units on other screens.** Cart, requests, Browse, My listings and the dashboards keep showing the stored unit.
  They can switch to the shared quantity helper when their sections come up; the `TODO.md` entry shrinks to them.
- **The CSV export.** Its English headers and chooser title live in the ViewModel and stay, as on My listings.
- **Server text.** Other errors from the API stay in English.
- **Printing from the app.** Share sends the label as a PNG; printing goes through whatever app receives it.
- **Links while the app is running.** `MainActivity` is `singleTask`, and `onNewIntent` handles notification
  extras but never passes a `clearchain://` link to the `NavController`. So a phone camera that opens a label's link
  while ClearChain is running only brings the app forward. This is true of every `clearchain://` link today. It
  becomes a `TODO.md` entry. ClearChain's own scanner doesn't go through intents and isn't affected. A link opened
  while signed out behaves as the existing `clearchain://listing/{id}` and `request/{id}` links do.
- **Scanning without Google Play services.** The scanner needs it; without it, the scan button says it can't open.
- **Expiring inventory in the dashboard's "Waiting on you" card.**
- **"More from this store"** keeps its `ListingCard`s; only its title and width change.

## Anti-goals

The work fails, even if it looks right, if any of these happen:

- **Food is marked distributed without asking:** from a row, in bulk or on details. The server can't undo it.
- **A label doesn't scan.** The code must be dark on light with its quiet zone, in both themes, on screen and in
  the shared PNG.
- **A scan or a link misbehaves:** opens another NGO's item, crashes on a code that isn't ClearChain's, or shows
  "HTTP 404".
- **Distribute is offered for food that isn't in stock**, or the QR label for expired or distributed food.
- **The list says "No items match your filters" when nothing was filtered.**
- **Navigation breaks.** Watch:
  - Inventory → details → Back
  - the "expires in 2 days" push and the inbox's `inventory` target → details
  - scan → details → Back → the list where it was
  - the link `clearchain://inventory/{id}` from a cold start
  - details → the store's profile, the request, a listing in "More from", and back
- **Other screens change**, beyond "In stock" on the NGO dashboard's tile and in Analytics, and "phân phối" in
  Vietnamese.
- **Text clips or truncates** in Vietnamese or at 200%.
- **dp, colour or alpha literals reappear** in the changed components and lines.

## Constraints

- **UI only, with these exceptions:**
  - **`InventoryState`**
    - `selectedStatusTab` defaults to `null` (All).
    - `selectedSort` defaults to `CommonSortOptions.EXPIRY_ASC`.
    - `availableSortOptions` becomes `EXPIRY_ASC`, `EXPIRY_DESC`, `CREATED_DATE_DESC`, `CREATED_DATE_ASC`,
      `NAME_ASC`, `NAME_DESC`. The `CREATED_DATE_*` options carry `date_desc` and `date_asc`, which
      `InventoryViewModel.applyFilters` already sorts by `receivedAt`. This fixes the Newest/Oldest bug.
    - `CommonSortOptions.DISTRIBUTED_DATE_ASC` and `DISTRIBUTED_DATE_DESC`, and the `"distributed_date"` branch in
      `applyFilters`, go: nothing else uses them.
  - **`InventoryDetailViewModel`**
    - Injects `DistributeItemUseCase`. A new `distribute()` sets `isDistributing` (new in `InventoryDetailState`),
      calls the use case once, puts the returned item in the state, and sends `snack_item_distributed`. On a failure
      it sends the server's message (`ApiErrorUtils.messageOr`) with `error_distribute_item_failed` as the fallback.
      A second call while one is in flight does nothing.
    - In `loadItem`, an `HttpException` with code 404 or 400 sets `error` to the new `error_item_not_in_inventory`
      rather than `e.message` ("HTTP 404 …"). It still falls back to the Room cache first, as the repository does.
  - **`NavGraph`**: `InventoryDetail` gets the link `clearchain://inventory/{itemId}` and moves to
    `SystemBarInsets.StatusBar`, because it gains a `BottomActionBar`.
  - **Dependencies:** `com.google.zxing:core` to draw codes, and `com.google.android.gms:play-services-code-scanner`
    to read them (no camera permission). See *Dependencies*.

  Every other ViewModel, `*State`, `*Event`, use case, API call and DTO stays as it is. New controls send existing
  events or navigate. `InventoryViewModel`'s events are enough for the new list.
- **Tokens.** Use `ui/theme` and `presentation/components`.
  - The inventory screens, the new components and the components this work changes contain no dp, colour or alpha
    literals when done.
  - In other files, the lines this work changes follow the same rule.
  - A missing token goes in `Dimens.kt`, `Spacing.kt`, `Shape.kt`, `Color.kt` or `Alpha.kt`, with KDoc naming its
    design-system token, or saying it has none (the label's print colours).
- **Strings.** Every new or changed string goes in both `res/values/strings.xml` and `res/values-vi/strings.xml`.
  Counts use `<plurals>`. Keys that become unused are removed, after a search confirms nothing else uses them. New
  text is in sentence case. Vietnamese says "phân phối" for distribute and "mặt hàng" for an item.
- **No automated tests**, and `DATABASE_URL` is the live Supabase database. Marking an item distributed writes a
  real row and can't be undone; use test items.
- **Code style.** Star imports, no trailing commas, KDoc on declarations, and `// ── Title ───` dividers.

## Approaches

1. **Shared pieces first, then each screen, with an inventory row of its own (chosen).**
   - Build the pieces: the quantity helper, `InventoryRow`, the inventory sections, the QR code, the label (one
     composable for the sheet and the PNG), the PNG export, the scanner, and the label's link. Then move the list
     with its sheet, details and the label sheet onto them. It's how the last three sections were built.
   - Trade-off: `InventoryRow` and `ListingRow` repeat about 40 lines of layout.
2. **The same order, with one row shared by My listings and Inventory.** Rejected: it reopens My listings, just
   finished, and the rows differ in their action (pencil or labelled button), their dated line, their quantity
   (My listings adds "reserved") and which rows can be selected, so the shared row would be mostly parameters.
3. **Screen by screen, each in place.** Rejected: details, the label sheet and the list's scan share the QR and
   label pieces, so building them inside one screen means moving them out later.

## Decisions made with the user

- **Intent:** hand food out before it spoils, keep an honest record, expired food is history (proposed, not
  objected to).
- **QR label, option 1:** a real, scannable label holding the item's link, shared as a picture to print, and a Scan
  button on Inventory using Google's code scanner. The two libraries and the link are accepted exceptions to
  "UI only".
- **List A:** opens on All, grouped into Expiring soon, In stock, Expired and Distributed, each keeping the sort.
- **The calls shown with the list were accepted:** "In stock" for Active, "phân phối" throughout, the default sort
  "Expiring soon", the Newest/Oldest fix, a long-press on All switching to In stock, and bulk distribute asking
  first.
- **Details B:** the QR label is an icon in the title row ("Show QR label"); the bar holds Mark as distributed alone.
- **The details playback was accepted:** one Timeline card, "Where it came from" naming the pickup's items, the
  avatar off the photo, the label black on white, the not-found message, and the NGO dashboard's tile saying
  "In stock".
- **Units, option 1:** a shared quantity helper, used on the inventory screens and the label now.
- **Approach 1.**

## Design

### Shared pieces

**Quantity** (`components/Quantity.kt`, new)

- `quantityText(quantity: Double, unit: String): String`, composable, and an `Int` overload.
- The number: a whole quantity shows without decimals ("2 kg", not "2.0 kg"); otherwise up to two decimals, with the
  app language's decimal separator.
- The unit, matched without case:
  - `kg`, `g`, `L`, `mL`: as stored, after the number ("2 kg").
  - `pieces`, `boxes`, `bags`: through plurals `unit_pieces`, `unit_boxes`, `unit_bags`, each with the number as
    `%1$s` ("1 piece", "5 pieces"; "5 cái", "5 hộp", "5 túi"). A whole quantity picks the plural by its value; a
    fraction picks `other`.
  - anything else: "<number> <unit>", as stored.
- KDoc says the other screens should move to it (see *Docs to update*).

**Category label** (`components/StatusBadge.kt`)

- Pull the lookup out of `InventoryCategoryBadge` into `inventoryCategoryLabel(category: String): String`
  (composable): a known `FoodCategory` gives its translated name, anything else the formatted text. The badge, the
  row and the label all use it.

**Status lines** (`ngo/inventory/InventoryLines.kt`, new)

- One composable that gives an item's dated line, its colour and its icon, so the row and the details header agree:
  - in stock: `expiryLabel(days, date)` ("Expires tomorrow", "Expires in 2d", "Expires on Dec 12, 2026") in
    `expiryTextColor(days)`, with `Event`
  - expired: "Expired Dec 1, 2026" (`inventory_expired_on`) in `error`, with `EventBusy`
  - distributed: "Distributed Nov 30, 2026" (`inventory_distributed_on`) in `onSurfaceVariant`, with
    `VolunteerActivism`
- Dates go through `DateTimeUtils.formatDate`.

**`InventoryRow`** (`ngo/inventory/InventoryRow.kt`, new; replaces `components/InventoryItemCard.kt`)

- Follows `ListingRow`: a `ClearChainCard` (primary border while selected), padded by `CardPadding`, holding:
  - the selection circle first, while selecting (`SelectionCircleButton(onCheckedChange = null)`, not read)
  - `ProductThumbnail` at `ListingThumbnailSize`
  - a column: the name (`titleSmall` SemiBold, wraps), then "3 kg · Meat" (`bodySmall`, `onSurfaceVariant`, from
    `quantityText` and `inventoryCategoryLabel`), then the status line as a `CompactDetailRow`
  - **Distribute**: a `ClearChainOutlinedButton` with `VolunteerActivism`, at the end under the column, only when
    `onDistribute` is set and the list isn't selecting. It's announced as "Distribute Chicken sausages"
    (`cd_distribute_named`). If `ClearChainOutlinedButton` has no way to set that name, give it an optional
    `contentDescription` parameter.
- **Interaction** (as `ListingRow`):
  - Not selecting: a tap calls `onOpen`, announced "Open inventory item" (`cd_open_inventory_item`). A long-press
    calls `onSelect`, labelled "Select" (`action_select`), and only when `onSelect` isn't null.
  - Selecting: the whole row is one checkbox (`toggleable(role = Role.Checkbox)`).
- `InventoryItemCard.kt` goes, with `CompactInventoryRow` and its distribute dialog: nothing else uses them.
  `ImageActionButton` stays if listing details still use it.

**Inventory sections** (`ngo/inventory/InventorySections.kt`, new)

- `InventorySection` in this order, each with its heading's icon and tint, as `MyListingsScreen`'s `ListingSection`:
  - `EXPIRING_SOON`: active and `daysUntil(expiry) <= 3`; `listing_expiring_soon`, `Schedule`, `ExpiryColors.Soon`
  - `IN_STOCK`: the other active items; `status_in_stock`, `Inventory2`, `StatusColors.Available`
  - `EXPIRED`: `status_expired`, `Warning`, `StatusColors.Expired`
  - `DISTRIBUTED`: `status_distributed`, `Done`, `StatusColors.Distributed`
- A grouping function that keeps each section's items in the list's order and drops empty sections.
- The three-day threshold is the one My listings uses. Move `EXPIRING_SOON_DAYS` somewhere both can read it
  (beside `daysUntil` in `components/ListingCard.kt`) rather than copying it.

**QR code** (`components/QrCode.kt`, new)

- `QrCode(content: String, modifier)`: encodes with ZXing's `QRCodeWriter` (error correction M, margin 0) and draws
  the matrix on a `Canvas`, with a quiet zone of four modules around it. The ink and paper are `LabelColors.Ink` and
  `LabelColors.Paper` in both themes. Its size comes from the modifier. It has no content description; its
  container names it.

**Label link** (`util/InventoryLabelLink.kt`, new)

- `uri(itemId)` gives `clearchain://inventory/{itemId}`. `parse(raw): String?` gives the id when `raw` is that link
  with a UUID, else null.
- One `const` for the pattern, used by `NavGraph`'s deep link.

**The label** (`ngo/inventorydetail/InventoryLabel.kt`, new)

- A fixed-width card (`QrLabelWidth`) in `LabelColors.Paper`, text in `LabelColors.Ink`, with a thin border.
  Centred, top to bottom:
  - the `Eco` leaf and "ClearChain" (wordmark style), at the start
  - the `QrCode` at `QrCodeSize`
  - the name (bold, wraps)
  - "3 kg · Meat"
  - "Expires on Dec 5, 2026" (`listing_expires_on`), bold
  - "From Walmart · received Dec 3, 2026" (`label_from_received`); when the request isn't loaded,
    "Received Dec 3, 2026" (`label_received_on`). The store's name goes through `groceryLabel()`.
  - the short ID: the first eight characters of the id, upper case, monospaced
- Text wraps at large font scales, and the label grows taller.
- Read as one: "QR label for Chicken sausages" (`cd_qr_label_for`) followed by its lines.
- In the app's language.

**Label export** (`ngo/inventorydetail/LabelShare.kt`, new)

- The sheet draws the label into a `GraphicsLayer` (`rememberGraphicsLayer`, recorded in `drawWithContent`). Share
  turns it into a bitmap (`toImageBitmap()`) and writes `cache/labels/<itemId>.png` off the main thread. It then
  opens the share sheet: `ACTION_SEND`, `image/png`, the file's `FileProvider` URI with read permission, and the
  chooser title `share_item_label`.
- `res/xml/file_paths.xml` gains `<cache-path name="labels" path="labels/" />`.
- While the file is written, the Share button shows its spinner. A failure shows `snack_label_share_failed`.

**The scanner** (`ngo/inventory/LabelScanner.kt`, new)

- `rememberLabelScanner(onItem: (String) -> Unit, onNotALabel: () -> Unit, onUnavailable: () -> Unit): () -> Unit`
  starts `GmsBarcodeScanning` restricted to QR codes, with auto-zoom.
  - success: `InventoryLabelLink.parse(rawValue)` gives `onItem(id)` or `onNotALabel()`
  - cancelled: nothing
  - failure (no Play services, the module couldn't download): `onUnavailable()`

### Inventory list

`InventoryScreen`, on the existing `ListScreenHeader`, `ListArea` and `ResultsCountAndSort`.

**Header**

- Search row actions, in order:
  - **Scan**: `QrCodeScanner`, "Scan a QR label" (`cd_scan_qr_label`). A scanned label calls `onNavigateToItemDetail(id)`.
    Anything else shows `snack_not_a_clearchain_label`; no scanner shows `snack_scanner_unavailable`, both through
    `launchSnackbar`.
  - **Export CSV**, as today.
  - **Filters**, with its count badge, named `cd_open_filters` / `cd_open_filters_active` like the other lists.
- Chips: All, In stock (`status_in_stock`), Distributed, Expired. The list opens on All.
- Count and sort: "6 items" (`n_items`), Sort by, defaulting to Expiring soon.

**List**

- Sections from `InventorySection`, each headed by `ListSectionHeading` (icon, tint, label, count with `n_items`),
  then its `InventoryRow`s. The sections show under every chip; under In stock that's Expiring soon and In stock.
- Each row:
  - `onOpen`: `onNavigateToItemDetail(item.id)`
  - `onDistribute`: for active items, when the list isn't selecting. It opens the row's confirmation (below).
  - `onSelect`: for active items only. On All, Distributed or Expired it first sends `StatusTabChanged(ACTIVE)`,
    then `ToggleItemSelection(id)`; on In stock it only toggles. Expired and distributed rows have no long-press.
- No trailing spacer: the bar is in the `Scaffold`.

**Selecting**

- The count becomes "2 items selected" (`n_items_selected`), led by the select-all circle, named "Select all" or
  "Clear selection" (`cd_select_all`, `cd_clear_selection`).
- Rows show the circle and become checkboxes; their Distribute button hides.
- A `BottomActionBar` above the tab bar, placed as My listings' `BulkActionBar` is, holds one `ClearChainButton`:
  "Mark 2 as distributed" (`action_mark_n_distributed`, `VolunteerActivism`), loading while `isBulkOperating`. It
  shows while selecting with at least one selected, and opens the bulk confirmation.
- Picking another chip while selecting ends the selection: the screen sends `DeselectAll` before
  `StatusTabChanged`, as My listings' ViewModel does on a tab change. So rows that can't be distributed never become
  checkboxes.
- Back leaves selection, as today. `BlockBackWhile` stays.

**Confirmations** (`ConfirmDialog`, held by the screen in `rememberSaveable` state)

- **One row:** "Mark Chicken sausages as distributed?" (`distribute_confirm_title`), "It moves to Distributed. You
  can't undo this." (`distribute_confirm_message`), confirm "Mark as distributed" (`action_mark_distributed`) with
  `VolunteerActivism`. Confirm sends `DistributeItem(id)`; the button spins while `distributingItemId` is that id,
  and the dialog closes when it settles (`DismissWhenFinished`).
- **Bulk:** "Mark 2 items as distributed?" (`bulk_distribute_confirm_title`), the plural of the same message
  (`bulk_distribute_confirm_message`), the same confirm. Confirm sends `BulkDistribute` and closes.

**Empty and error states** (`ListAreaState`)

- No inventory at all: as today ("No items in inventory", Browse food).
- A search or a filter is set and nothing matches: as today ("No items match your filters").
- Only a chip is set and it's empty:
  - In stock: "Nothing in stock" (`empty_nothing_in_stock`), "Food you pick up lands here, ready to hand out."
    (`empty_nothing_in_stock_subtitle`), and Browse food.
  - Distributed: "Nothing distributed yet" (`empty_nothing_distributed`).
  - Expired: "Nothing has expired" (`empty_nothing_expired`).
- Loading and error: as today.

**Events**

- The `uiEvent` collector calls `launchSnackbar`.

### Filter sheet

As `MyListingsFilterSheet`:

- The title row is a `FlowRow` ("Filters", then Clear All while a filter is set), so it wraps.
- Category chips in a `FlowRow` at `ListGap`, All first, then every `FoodCategory`.
- `ExpiresByFilterSection`.
- The button says how many items the filters leave: "Show 2 items" (`filters_show_items`), and closes the sheet.
- No literals.

### Item details

`InventoryDetailScreen`, on a `Scaffold` with `ClearChainSnackbarHost` and `background`. Insets as listing details
(also `StatusBar`) handles them: the bar runs behind the navigation bar, and without a bar the content still clears
it.

**Title row**

- `ScreenTitleRow`: "Item details" (`inventory_detail_title`, new text). Back waits while distributing.
- For an active item, a `ClearChainActionIconButton` with `QrCode2`, "Show QR label" (`cd_show_qr_label`), calls
  `showQrSheet()`.

**Header**

- The photo at `DetailPhotoHeight`, with the card shape listing details use. `FoodImagePlaceholder` without a photo.
  A tap opens `FullPhotoDialog`, announced "View photo of Chicken sausages" (`cd_view_photo`).
- On the photo: `InventoryStatusBadge` at the top right, and `ExpiryUrgencyBanner` at the bottom for an active or
  expired item (it already says "Expired" past the date). Nothing else: no avatar, no QR button.
- The name (`headlineSmall` Bold) with the category chip (`InventoryCategoryBadge`) through `BadgeBesideOrBelow`,
  so a long Vietnamese category drops under the name.
- One line: the quantity (`quantityText`, SemiBold) · the status line in its colour ("3 kg · Expires tomorrow").

**Timeline** (`SectionCard`, "Timeline", `section_timeline`)

- Steps in date order, each an icon in a disc beside its name and date, read as one ("Received, Dec 3, 2026"):
  - in stock: Received (done) · Expires, in the expiry colour · Distributed, "Not yet" (`inventory_not_yet`)
  - expired: Received (done) · Expired, in `error` · Distributed, "Not distributed" (`inventory_not_distributed`)
  - distributed: Received (done) · Distributed (done) · "Expiry date" (`inventory_step_expiry_date`), no colour
- A short rail (`outlineVariant`) joins the discs. Disc and icon sizes are tokens; the existing `LifecycleStep`
  becomes this, without literals.

**Where it came from** (`SectionCard`, `section_where_from`)

- Shown once `relatedRequest` has loaded. While it loads, the card shows `LoadingState` with `loading_source_info`,
  as today. If the item has no request, or it fails to load, there's no card.
- **Donated by:** `AvatarImage` of the store, "Donated by" (`donated_by`) over the name (`groceryLabel()`), and a
  chevron. The whole row opens the store's profile, announced "Open Walmart's profile" (`cd_open_profile_of`).
- **The pickup:** `ReceiptLong`, "From a pickup of 2 items" (`inventory_pickup_of_n_items`, the count of
  `relatedRequest.items`), over the items' names joined with ", " (`listingTitle`; when `items` is empty, the
  request's own `listingTitle` and a count of 1). A chevron. The whole row opens the request, announced "Open request
  details" (`cd_open_request_details`).
- "Listing", "Pickup date", "Original qty", "Notes" and the two outlined buttons go.

**More from the store** (`SectionCard`, "More from Walmart", `more_from_named`)

- As today: `ListingCard`s in a `LazyRow`, `SimilarCardWidth` wide, each opening its listing.

**Bottom bar**

- For an active item, a `BottomActionBar` with one `ClearChainButton`: "Mark as distributed"
  (`action_mark_distributed`, `VolunteerActivism`), loading while `isDistributing`. It opens the same confirmation
  as a row, whose confirm calls `distribute()`. After success, details stay open: the item becomes Distributed, the
  bar and the QR icon go, and the snackbar says "Item marked as distributed".
- Expired and distributed items have no bar.

**Errors and loading**

- Loading: `LoadingState`, as today.
- Error: `EmptyState` with `error_generic`, the message (now "This item isn't in your inventory" for a 404 or 400),
  and Retry.

**Events**

- The `uiEvent` collector calls `launchSnackbar`.

### QR label sheet

- A `ModalBottomSheet` (fully expanded) while `state.showQrSheet`, dismissed with `dismissQrSheet()`.
- `FeedSheetHeader("QR label", onClose)` (`qr_label_title`).
- One line in `bodyMedium`, `onSurfaceVariant`: "Print it and stick it on the box. Scanning it with ClearChain opens
  this item." (`qr_label_message`).
- The `InventoryLabel`, centred, recorded for the export.
- A full-width `ClearChainButton`: "Share label" (`btn_share_label`, new text) with `Share`.
- The content scrolls at large font scales. Bottom padding comes from tokens.

### Navigation

- `InventoryDetail`: `deepLinks = listOf(navDeepLink { uriPattern = InventoryLabelLink.PATTERN })`, and
  `SystemBarInsets.StatusBar`.
- `InventoryScreen`'s callbacks are unchanged; scanning uses `onNavigateToItemDetail`.

### Other screens

- **NGO dashboard:** the inventory tile's hero says "In stock" (`status_in_stock`) instead of "Active".
- **Analytics** already uses `status_in_stock`, so it picks up the new English casing.
- **`status_distributed`** in Vietnamese becomes "Đã phân phối" wherever it shows (dashboard, Analytics).

### Strings

New or changed (English / Vietnamese). Counts are plurals; Vietnamese plurals have only `other`.

| Key | English | Vietnamese |
|---|---|---|
| `inventory_detail_title` (changed) | Item details | Chi tiết mặt hàng |
| `status_in_stock` (changed) | In stock | Còn hàng (unchanged) |
| `status_distributed` (changed) | Distributed (unchanged) | Đã phân phối |
| `action_mark_distributed` (changed) | Mark as distributed | Đánh dấu đã phân phối (unchanged) |
| `btn_share_label` (changed) | Share label | Chia sẻ nhãn (unchanged) |
| `qr_label_title` | QR label | Nhãn QR |
| `qr_label_message` | Print it and stick it on the box. Scanning it with ClearChain opens this item. | In nhãn và dán lên thùng hàng. Quét nhãn bằng ClearChain sẽ mở mặt hàng này. |
| `cd_qr_label_for` | QR label for %1$s | Nhãn QR của %1$s |
| `label_from_received` | From %1$s · received %2$s | Từ %1$s · nhận ngày %2$s |
| `label_received_on` | Received %1$s | Nhận ngày %1$s |
| `snack_label_share_failed` | Couldn't share the label. Try again. | Không chia sẻ được nhãn. Hãy thử lại. |
| `cd_show_qr_label` | Show QR label | Hiện nhãn QR |
| `cd_scan_qr_label` | Scan a QR label | Quét nhãn QR |
| `snack_not_a_clearchain_label` | That's not a ClearChain label | Đây không phải nhãn ClearChain |
| `snack_scanner_unavailable` | Couldn't open the scanner. Make sure Google Play services is up to date. | Không mở được trình quét. Hãy cập nhật Dịch vụ Google Play. |
| `action_distribute` | Distribute | Phân phối |
| `cd_distribute_named` | Distribute %1$s | Phân phối %1$s |
| `distribute_confirm_title` | Mark %1$s as distributed? | Đánh dấu %1$s là đã phân phối? |
| `distribute_confirm_message` | It moves to Distributed. You can't undo this. | Mặt hàng sẽ chuyển sang Đã phân phối. Bạn không thể hoàn tác. |
| `bulk_distribute_confirm_title` (plurals) | Mark %d item / items as distributed? | Đánh dấu %d mặt hàng là đã phân phối? |
| `bulk_distribute_confirm_message` (plurals) | It moves / They move to Distributed. You can't undo this. | Các mặt hàng sẽ chuyển sang Đã phân phối. Bạn không thể hoàn tác. |
| `action_mark_n_distributed` (plurals) | Mark %d as distributed | Đánh dấu %d mặt hàng đã phân phối |
| `n_items_selected` (plurals) | %d item / items selected | Đã chọn %d mặt hàng |
| `filters_show_items` (plurals) | Show %d item / items | Hiện %d mặt hàng |
| `empty_nothing_in_stock` | Nothing in stock | Không còn hàng trong kho |
| `empty_nothing_in_stock_subtitle` | Food you pick up lands here, ready to hand out. | Thực phẩm bạn nhận về sẽ ở đây, sẵn sàng để phân phối. |
| `empty_nothing_distributed` | Nothing distributed yet | Chưa phân phối mặt hàng nào |
| `empty_nothing_expired` | Nothing has expired | Không có mặt hàng nào hết hạn |
| `inventory_expired_on` | Expired %1$s | Đã hết hạn %1$s |
| `inventory_distributed_on` | Distributed %1$s | Đã phân phối %1$s |
| `section_timeline` | Timeline | Dòng thời gian |
| `inventory_not_yet` | Not yet | Chưa |
| `inventory_not_distributed` | Not distributed | Không được phân phối |
| `inventory_step_expiry_date` | Expiry date | Hạn sử dụng |
| `section_where_from` | Where it came from | Nguồn gốc |
| `inventory_pickup_of_n_items` (plurals) | From a pickup of %d item / items | Từ lần lấy hàng gồm %d mặt hàng |
| `more_from_named` | More from %1$s | Thêm từ %1$s |
| `error_item_not_in_inventory` | This item isn't in your inventory | Mặt hàng này không có trong kho của bạn |
| `unit_pieces` (plurals) | %1$s piece / pieces | %1$s cái |
| `unit_boxes` (plurals) | %1$s box / boxes | %1$s hộp |
| `unit_bags` (plurals) | %1$s bag / bags | %1$s túi |

Kept as they are: `donated_by`, `loading_source_info`, `inventory_step_received`, `inventory_step_expires`,
`inventory_step_expired`, `inventory_step_distributed`, `snack_item_distributed`, `share_item_label`,
`listing_expires_on`, `listing_expiring_soon`, and the existing `cd_*` keys named above.

Likely unused afterwards, to remove after a search: `generate_qr_label`, `qr_item_label_title`, `msg_qr_label`,
`label_product`, `label_category_short`, `label_quantity_short`, `label_expires_short`, `label_id`,
`section_item_details`, `section_lifecycle`, `section_source`, `label_listing`, `label_original_qty`,
`view_full_request`, `action_view_grocery_profile`, `not_yet_distributed`, `mark_distributed_confirm`,
`action_distribute_count`, `label_more_from_store`.

### Tokens

New, each with KDoc:

- `Color.kt`: `LabelColors.Paper` (white) and `LabelColors.Ink` (black): print colours with no design-system token,
  the same in both themes, because scanners need dark on light.
- `Dimens.kt`: `QrLabelWidth`, `QrCodeSize`, the timeline's disc and icon sizes, and the rail's length, if none of
  the existing sizes fits.
- The label's own padding and gaps use `Spacing.kt`; its corners `CardShape`; its border `BorderWidth`.

### Dependencies

- `gradle/libs.versions.toml` and `app/build.gradle.kts`: `com.google.zxing:core` and
  `com.google.android.gms:play-services-code-scanner`, at their current stable versions. If nothing on the classpath
  gives `Task.await()`, use the task's listeners rather than adding another library.
- `AndroidManifest.xml`: `<meta-data android:name="com.google.mlkit.vision.DEPENDENCIES"
  android:value="barcode_ui" />`, so Play services downloads the scanner when the app is installed rather than at
  the first scan.
- Check that the release build's R8 keeps what the two libraries need (both ship their own rules).

### Docs to update

- **`CLAUDE.md`:**
  - the inventory pieces: `InventoryRow`, the sections, the quantity helper (and that other screens should move to
    it), the QR code, label, export and scanner, and the label link
  - `InventoryDetail` in the `StatusBar` list under *System bars*
  - Inventory in the list of screens with a `BottomActionBar`
  - *Selecting rows*: Inventory now works like My listings (Verify still uses the unnamed circle)
- **`TODO.md`:**
  - *Snackbars hold up the next event:* drop the NGO line.
  - *Units are shown as stored:* the inventory screens and the label use `quantityText`; list the screens left.
  - New entry: links while the app is running (see *Non-goals*).
- **`README.md`:** the two new dependencies, if it lists dependencies, and the new link if it lists links.

## Findings map

| Finding | On these screens | Done by |
|---|---|---|
| 2, "… selected" in English | Inventory's selection count | `n_items_selected` |
| 2, raw category | QR label | `inventoryCategoryLabel` on the label |
| 2, server English | "Listing: 2 items" on Source | the pickup row names its items |
| 2, mixed Vietnamese | "phân phát" beside "phân phối" | `status_distributed` |
| 2, untranslated units | "pieces" on Vietnamese inventory | `quantityText` |
| 10, red category chip | (already grey) | unchanged |
| 18, dates | inventory dates | `DateTimeUtils.formatDate` throughout |
| `TODO.md`, snackbars wait | both inventory collectors | `launchSnackbar` |

Finding 2's FAQ and Verify's "… selected" stay open; they belong to other sections. The CSV's English headers stay
(see *Non-goals*).

## Verification

There are no automated tests. For each screen:

- `./gradlew assembleDebug`, `spotlessCheck` and `lint` pass.
- On the 720×1280 emulator, in light-en, dark-en and light-vi, and at 200% font scale:
  - the list on each chip, empty chips, a search with no match, selecting (from All and from In stock), both
    confirmations, the filter sheet
  - details for an active, an expiring, an expired and a distributed item; Mark as distributed; the store and request
    rows; More from; Back
  - the QR sheet in both themes; Share label, opening the PNG
- **Scanning:**
  - the in-app scanner reads the label on another screen or the shared PNG (on the emulator, add the PNG to the
    camera's virtual scene in Extended controls)
  - a code that isn't ClearChain's shows the snackbar
  - another NGO's label opens details with "This item isn't in your inventory"
  - a phone camera opens `clearchain://inventory/{id}` from a cold start
- **Live database:** distribute only test items.

## Left to the builder

- File names beyond those given, and whether a piece lives in `components` or the feature folder, as long as shared
  pieces are in `components`.
- Token names, and reusing an existing size where one fits.
- How `ClearChainOutlinedButton` gets a content description, if it needs one.
- The exact number format for fractional quantities.
- The plan's task order, within approach 1.
