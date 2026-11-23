# Browse and cart redesign

**Date:** 2026-11-23 · **Branch:** `ui/browse-cart` · **Status:** approved 2026-11-23

Covers the path an NGO takes from seeing food to requesting it, in the Android app (`Mobile/`):

- Browse: list, map and filter sheet
- the location picker
- listing details, which the grocery's view shares
- Cart
- the pickup form

Before screenshots are in `D:\ClearChain-screens\before\3-ngo` (03–07c, 18, 19). The approved mockups
are in `2026-11-23-browse-cart-redesign/` next to this file. They're fragments for the brainstorm
viewer, and also open in a plain browser (they load Google Fonts and Material Icons):

- `listing-details.html`: option A was chosen
- `browse.html`: option A was chosen
- `location-picker.html`: option A was chosen
- `cart-and-pickup.html`: approved as shown, with the short notes

Where a mockup and this document differ, this document wins.

## Intent

Someone at an NGO should get from seeing food to a submitted request **without missing a step, losing
an item by accident, or being told something untrue.** Today each of the three goes wrong:

- **Missed steps.** Add to cart is an unlabelled "+" on a photo. "Choose this location" is below the
  fold of a dialog. Nothing on Browse says where it's searching.
- **Accidents.** The bin removes at once, and so does "−" at a quantity of 1.
- **Untrue things.** Adding to the cart says "Item added to inventory". A cart search with no match says
  "Your cart is empty". Vietnamese screens mix in English, and dates come in three formats.

This work fixes findings 9, 16, 17, 18, 19 and 20 from `D:\ClearChain-screens\before\README.md`, and
the problems found while exploring that sit in the same pieces (see *Findings map*). Those extra
problems come from reading the code; none has been reproduced on a device.

## Goals

- **One labelled way to add, change and remove** a cart item, on cards, the map and listing details.
- **Removing always asks.**
- **The next step stays on screen**: Add to cart, Choose this location and Submit request sit in a
  bottom bar.
- **Browse says what it's searching.**
- **One date format, one "(optional)" and one set of counts**, in the shared code, in both languages.
- **A dark map in dark mode.**
- **Fix the findings:**
  - **9:** the map ignores dark mode.
  - **16:** Add to cart is hidden on listing details.
  - **17:** cart removal isn't confirmed.
  - **18:** dates are inconsistent, and in the wrong order in Vietnamese.
  - **19:** the pickup form mixes languages and repeats its labels.
  - **20:** counts on Browse stay in English.
- **Work everywhere:** light and dark, English and Vietnamese (Vietnamese runs about 30% longer), a
  720×1280 (360×640dp) screen, and font scales up to 200%.
- **Screen-reader labels say what each control does.**

## Non-goals

- **Other sections' findings:** 2, 5, 6, 8, 10, 11 and 21–23, except the parts the shared fixes cover
  anyway (see *Findings map*). The red category chip (finding 10) stays red on these screens.
- **TODO.md items.** Two touch these screens, "Stock put back on offer isn't broadcast to listing
  screens" and "Radius search never shows groceries without coordinates". Both are backend work and
  stay where they are.
- **Changing a quantity by more than one at a time.** Each "+" or "−" is still one call.
- **Dates with a time:** `formatDateTime`, `formatTime` and the dashboards' own patterns. They belong to
  the request and dashboard sections.
- **Snackbar handling on other screens** (see *Snackbars*). It becomes a TODO.md entry.
- **Server text.** Errors from the API stay in English.
- **The design system's known contrast shortfalls** (12sp `primary` text, `outline-variant` borders,
  category badges). This work adds no new instance where an alternative exists.

## Anti-goals

The work fails, even if it looks right, if any of these happen:

- **Anything removes a cart item without asking**, or "−" reaches 0.
- **A cart call loses its lock.** One cart call runs at a time, the control that started it spins, the
  others wait, and Back is blocked until it settles, as today.
- **Navigation breaks.** Watch:
  - Browse keeps its state and scroll across tabs
  - the deep links `clearchain://browse` and `clearchain://listing/{listingId}`
  - Browse → Cart → Request pickup → Back → Back
  - a listing opened from Browse, Cart, My listings, notifications, inventory detail and a public
    profile
- **The grocery loses an action** on listing details: edit, archive, restore, delete.
- **Other sections' screens change** in ways not listed under *Shared pieces* or *Strings*.
- **Text clips or truncates**, in Vietnamese or at 200%.
- **dp, colour or alpha literals reappear** in the changed components and lines.

## Constraints

- **UI only, with these exceptions:**
  - **Finding 20:** `LocationPickerViewModel` saves a blank name instead of the English `"Unknown"`
    (three places) and `"Profile Location"` (one). `saveAndFinish` already turns a blank name into the
    translated `label_selected_location`. Browse now shows this name, so the English would appear there.
  - **Finding 18:** `CartViewModel.submitCheckout` formats the date it puts in
    `error_pickup_date_after_expiry`, with `DateTimeUtils.formatDate`.
  - **`NavGraph`** gets new callbacks, pops the pickup form after a submit, and lets three routes draw
    their bottom bar behind the navigation bar (see *Navigation*).

  Every other ViewModel, `*State`, `*Event`, use case, API call and DTO stays as it is. New controls
  send existing events or navigate.
- **Tokens.** Use `ui/theme` and `presentation/components`.
  - The five screens' composables and the components named under *Shared pieces* contain no dp, colour
    or alpha literals when done.
  - In other files, the lines this work changes follow the same rule.
  - A missing token goes in `Dimens.kt`, `Spacing.kt`, `Shape.kt`, `Color.kt` or `Alpha.kt`, with KDoc
    naming its design-system token.
- **Strings.** Every new or changed string goes in both `res/values/strings.xml` and
  `res/values-vi/strings.xml`. Counts use `<plurals>`. Keys that become unused are removed, after a
  search confirms nothing else uses them. New text is in sentence case.
- **No automated tests**, and `DATABASE_URL` is the live Supabase database.
- **Code style.** Star imports, no trailing commas, KDoc on declarations, and `// ── Title ───` dividers.

## Approaches

1. **Shared pieces first, then one screen at a time (chosen).**
   - Problems get fixed where they are: the date formatter, the count line, "(optional)", the date and
     time fields, the cart control, one map wrapper and one bottom bar. Then each screen moves onto
     them. It's how the last two sections were built.
   - Trade-off: other sections' screens change too, so they need a look. Dates are used in about 12
     files, the count line on 8 lists, "(optional)" on 5 screens and the listing card in 6 places.
2. **Screen by screen, with opt-in parameters.** Rejected: the app would keep two ways of writing dates,
   counts and "(optional)", and the remove dialog would be wired up in four places.
3. **Two rounds**, the shared fixes first and the redesign after. Rejected: two plans, and these five
   screens would be checked twice.

## Decisions made with the user

- **Removing asks first** (option A). The bin opens a confirm dialog, and "−" stops at 1.
- **Listing details A:** Add to cart is in a bar fixed at the bottom.
- **Browse A:** the search area and one view switch share a row.
- **Location picker A:** a full screen, with search, map, controls and button from top to bottom.
- **Cart and pickup form** as shown, with the first version of the item note, cut down to the bare fact
  ("Only 3 kg left", "Expired").
- **Approach 1.**
- **The three bugs are in scope:** the locked picker, the stale cart after a submit, and the "added to
  inventory" message.
- **Shared-code fixes are wanted**, though they change other sections' screens.

## Design

### Shared pieces

#### Dates (finding 18)

- **`DateTimeUtils.formatDate`** writes the locale's medium date: "Nov 17, 2026" in English and
  "17 thg 11, 2026" in Vietnamese. `DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)` with
  `Locale.getDefault()` gives both, because `LocaleUtils` moves the default locale with the app's
  language. It still accepts a date or a date-time, and still returns its input when it can't parse it.
- **Every caller changes with it**, with no edits of their own.
- **Raw dates on these screens** go through it: the pickup form's item rows, the share text, and
  `error_pickup_date_after_expiry`.
- **The expiry rules stop being copied.** Cart and listing details use `daysUntil`, `expiryTextColor`,
  `expiryLabel` and `ExpiryUrgencyBanner` from `ListingCard.kt` instead of their own copies. The banner's
  white text becomes `ExpiryColors.OnBanner`.

#### Counts (finding 20)

- **`ResultsCountAndSort`** takes a plurals resource instead of the English `itemName`. `countText` still
  overrides it. All eight callers move: `n_listings`, `n_items`, `n_requests`, `n_organizations` and
  `n_transactions`. Cart counts items, not listings.
- **The row wraps**: when the count and the sort pill don't fit on one line (Vietnamese at large text),
  the sort moves below.
- `SearchBar` gets a minimum height instead of a fixed one, like the other fields.

#### "(optional)" (finding 19)

- **`OptionalFieldLabel`** appends `label_optional`: "(optional)" or "(tùy chọn)". The regex that strips
  the English word goes.
- **Labels that spell it out lose it.** `label_notes_optional` is replaced by `label_notes`.
  `label_comments_optional` becomes `label_comments` ("Comments", "Nhận xét"), otherwise the rating
  dialog would say it twice in Vietnamese.

#### Date and time fields

- **`DatePickerField`** shows its value through `formatDate`. The value it takes and returns stays ISO.
- **`TimePickerField`** gains a placeholder, and optional `hours` and `minutesForHour` for a limited
  range, so the pickup form can use it instead of its own fixed-height copy of the field and dialog.
- **Both are named by their label.** The field is one button that reads its label (its own, or the
  enclosing `FieldCard`'s) and then its value or placeholder: "Pickup date, Nov 16, 2026". Today it reads
  only the value.
- **`WheelTimePicker`**: rows grow with the text instead of staying 40dp. Each wheel is one adjustable
  control named "Hour" or "Minute" that reads its value, and swiping up or down changes it.

#### Snackbars

- **The problem.** Each screen collects its events with `showSnackbar(…)` inside the collector, which
  suspends until the snackbar goes. `UiEvent` channels have no buffer, so the next `send` waits too:
  - after an add, the Cart button does nothing for about four seconds, because `Navigate` is waiting
  - a second "+" keeps its spinner that long, because `updatingCartListingId` is cleared after the send
  - a submitted request stays on the form that long before it opens
- **The fix, in the five screens:** show a snackbar without waiting for it, and let a new one replace the
  one on screen. One helper beside `ClearChainSnackbarHost`.
- **After a submit** the screen changes at once, so "Pickup request created" shows only during the
  crossfade. The request's own screen is the confirmation.
- **Other screens** have the same collector. They get a TODO.md entry, not a change here.
- **`snack_item_added`** becomes "Added to cart". Only the two cart adds use it.

#### Map (finding 9)

- **`ClearChainMap`** (new, `presentation/components`) wraps `GoogleMap` for all three maps: Browse, the
  location picker and the NGO dashboard.
- **Colour scheme.** It passes `ComposeMapColorScheme.DARK` or `LIGHT` from the app's theme, never
  `FOLLOW_SYSTEM`, because Settings can override the system. maps-compose 8.3.0 and Maps SDK 20 both
  have it, and the SDK's javadoc names no map-ID requirement. If it does turn out to need one, fall back
  to a JSON night style.
- **The NGO dashboard map** changes colour scheme only.
- **The search area** is a `Circle` with a `primary` stroke (`MapCircleStroke`) and a `primary` fill at
  `Alpha.TileTint`.
- **The whole circle fits.** Today's fixed zoom levels are too close: at 10 km the map shows about 11 km
  across, so the tint covers everything and no edge is visible. One shared helper works out the camera
  from the radius and the map's size, so the circle fits with a margin. The picker and Browse both use
  it, in place of `getZoomForRadius` and zoom 12.

#### Cart control (findings 16 and 17)

`ListingCartAction` and `ClearChainQuantityStepper`, reworked. Used on listing cards, in the map pop-up
and, as a bar, on listing details.

- **Not in the cart:** a labelled button, "Add" with a plus icon. It's `surface` on `button-shape` with a
  `BorderWidth` `outlineVariant` border, a `primary` label and icon, at least `ControlHeight` tall and
  `QuantityMinWidth` wide. On a photo it has `OverlayElevation`.
- **In the cart, collapsed:** the same shape with a cart icon and the quantity, "3 kg", in `onSurface`.
- **Expanded:** "−", the quantity, "+", and the bin. It opens after an add and on a tap of the chip, and
  collapses on a touch elsewhere, as today.
- **Sizes.** "−" and "+" are `ControlHeight` circles. Nothing has a fixed height. Where the expanded
  control doesn't fit beside other content, it goes below.
- **"−" stops at 1.** The stepper gains `canDecrement`. Both buttons are `primary`, since neither removes
  any more.
- **The bin asks.** A destructive `ConfirmDialog`: title "Remove from cart", message
  `Remove "Chicken sausages" from your cart?`, buttons Cancel and Remove. It stays open with
  `confirmLoading` while the call runs and closes when it finishes, whether it worked or not.
- **In flight.** The control that started a call spins and the rest wait, as today.

#### Bottom action bar

`BottomActionBar` (new, `presentation/components`), used by listing details, the location picker and the
pickup form.

- `surface`, with a `BorderWidth` top edge in `outlineVariant`, `ScreenHPadding` at the sides and
  `ListGap` above and below.
- Its surface fills the navigation-bar inset below it, as the tab bar's does. With the keyboard open, it
  sits above the keyboard.
- Its content wraps onto more rows when it doesn't fit.
- The snackbar shows above it.

#### Listing card

`ListingCard` is shared with My listings, the create-listing preview, similar listings, inventory detail
and public profiles. These changes apply everywhere unless noted.

- **Quantity** uses the `Scale` icon, as inventory cards do. A cart icon now only means the cart.
- **Grocery line** (with `showGroceryInfo`, so only on Browse): "Walmart, Greencastle · 0.3 km away",
  in `onSurfaceVariant`, with a storefront icon. It wraps.
- **Distance** elsewhere uses `distance_km_away` instead of "0.3km".
- **Title and category** wrap: the badge drops below the title when they don't fit.
- **The photo** has no description, because the title below says the same.
- **The avatar** is named by what it opens: "Open Walmart's profile".
- **The whole card** is tappable through `onClick`, so the ripple follows its corners. Browse wraps it in
  `clickable` today.
- **Literals** become tokens, with the values unchanged.

### Browse

#### Header

1. **Search row:** the search field, the cart button and the filter button. The location pin goes.
2. **Area row:**
   - **Area button:** a pin, "Greencastle · 10 km" and a down arrow, on `surfaceVariant` with
     `button-shape`. It opens the location picker. With no location it says "Choose a location". With a
     blank name it says "Selected location".
   - **View switch:** one outlined button that switches to the other view, "Map" or "List". The List and
     Map chips go.
   - The switch wraps below when the two don't fit. The area text wraps, and is never cut off.
3. **Count and sort**, in the list view only, as today.

#### States

In order, for both views (the map shows them in place of the map, except where noted):

- **Checking the saved location:** loading. Today this flashes "No available listings nearby".
- **No location set:** an empty state with a pin, "Where should we look?", `msg_choose_location` and a
  "Choose location" button.
- **Loading, error, empty and content** as today. "Change location" on the nothing-nearby state opens the
  picker. The map still shows for an empty result.

**First time.** With no saved location, Browse opens the picker by itself, once. The flag is saved with
the tab's state, so coming back without choosing leads to the "Where should we look?" state and stays
there.

#### List

Cards as described under *Listing card*, with the save heart and the cart control.

#### Map

- **Search area:** the circle, and a dot (`MapDotSize`, `primary` with an `AvatarRingWidth` white ring)
  at its centre, under the grocery pins. It replaces the azure marker that the pins cover.
- **Count:** "3 listings" (`n_listings`) on `surface` with `button-shape`, top left. It counts the pins'
  listings, as today.
- **Recentre button:** top right, a `surface` button that frames the search area again.
- **Pins:** as today, built with tokens, and named "Walmart, 2 listings".
- **Pop-up:** one `surface` card over the bottom of the map.
  - **Header:** the avatar and name (opens the profile), "2 listings · 0.3 km away" under it, and Close.
  - **Rows:** one per listing, each with a `ThumbnailSize` thumbnail, the title, "5 kg · Expires on
    Nov 17, 2026" in the expiry colour, and the cart control. A tap on a row opens the listing. An
    expanded control goes below the row's text.
  - It takes at most about 60% of the map's height and scrolls inside it.
  - The pager, its dots and the save heart go. The heart stays on the cards and on listing details.
- **Pop-up and Close** behave as today: a tap on the empty map or Close hides it.

#### Filter sheet

- **Title:** "Filters" (`advanced_filters` changes its text, so every filter sheet says it).
- **Sections** as today: saved, category, expiry.
- **Button:** "Show 2 listings" (`filters_show_listings`), counting the current view. It closes the sheet,
  as today. Filters already apply as they're tapped.
- **The filter button** is named "Open filters", or "Open filters, 2 active". Its badge is hidden from
  accessibility.
- **`saved_listings`** in Vietnamese becomes "Niêm yết đã lưu".

### Location picker

`LocationPickerScreen` becomes a full-screen route. The dialog on Browse and the `showTopBar` parameter
go.

- **Top to bottom:** `ScreenTitleRow` "Choose location" with Back, the search field, the map, the
  controls, and `BottomActionBar` with "Choose this location". The title row and Back also show while the
  location is being detected.
- **Map:** it takes the space that's left, and is at least `MapMinHeight` tall. It isn't inside a scroll,
  so dragging pans it. Centre pin and circle in `primary`. The place name sits on it in a `surface`
  label, with the inline spinner while it's looked up. Both announce as one polite live region.
- **Controls:** the radius card, then "Use my location" and "Use our address". The two buttons stack when
  they don't fit side by side. When the controls don't fit under the map, they scroll.
- **Radius card:** "Search radius" with "10 km" beside it, the slider, and "1 km" and "50 km" under it.
  The slider is named "Search radius" and reads "10 km".
- **Suggestions:** while there are any, they cover everything under the search field, including the bar,
  above the keyboard. Each is a row at least `MinTouchTarget` tall. Picking one clears the focus and
  moves the map. The map stays composed underneath.
- **No spot yet.** With no saved or profile location and no GPS, the map opens on the whole US, and
  "Choose this location" is off until the user searches, uses one of the buttons or moves the map.
- **Permission refused.** Today nothing happens after a refusal, so "Detecting your location…" spins
  forever. The screen calls the existing `autoDetectLocation`, which fails safely without the permission,
  ends the detecting state and sends "Couldn't detect your location. Search or pick a spot on the map."
- **Reopening.** As its own route, the screen gets a fresh ViewModel each time. Today the dialog shares
  Browse's, whose `isSavingLocation` stays true after a save, so the picker opens locked.

### Listing details

One screen for NGOs and for the grocery that owns the listing.

- **Ground:** `background`. Today's `surfaceVariant` at 40% hides the cards in dark mode.
- **Title row:** "Listing details", with actions:
  - **NGO:** save (the heart, which spins while it saves, as today) and share.
  - **Grocery:** edit (pencil), named "Edit listing", under the same conditions as today.
- **Photo:** `DetailPhotoHeight`, on `shape-medium`, with the status badge top right and the expiry strip
  along the bottom. Nothing else sits on it. Tapping it opens it full screen, named "View photo of …".
- **Title:** `headlineSmall`, wrapping in full, a `heading()`, with the category badge below it.
- **Facts card:** "5 kg available", the expiry, "Pickup 08:00 - 19:00" and, when known, "0.3 km away".
  The hours come from the grocery's profile, then `groceryHours`, then the listing's own window.
- **"Pick up from" card** (NGO only), in place of Contact and Location & Hours: the grocery's avatar and
  name with a chevron (opens the public profile), then address, email and phone, each with its own
  action. They wrap in full.
- **Description and Notes:** in full. Today they stop at four lines.
- **Grocery actions:** archive or restore, and delete, as today, below Notes.
- **Similar listings:** as today.
- **Bottom bar** (NGO only, and only while the listing is available):
  - **Not in the cart:** "Add to cart", filled, with a cart icon. Off when none are left.
  - **In the cart:** the stepper, the bin, and an outlined "View cart". The stepper is always expanded.
  - It shows once the user is known to be an NGO, so a grocery never sees it flash.
- **Loading.** A reload keeps the listing on screen. Today returning to the screen blanks it.
- **Share text** is translated and uses the formatted expiry. The chooser's title is `cd_share`.
- **The unused quantity dialog** (`showEditQty` is never set) goes.

### Cart

- **Title row, search, count and sort** as today. The count is in items.
- **Grocery card:**
  - **Header:** avatar, name, "2 items · Pickup 08:00 - 19:00" under it, and a chevron. It opens the
    public profile.
  - **Items**, separated by dividers.
  - **"Request pickup"**, filled. While an item needs attention, it's off, with a line above it.
- **Item:**
  - **Top:** the thumbnail, the title (wraps), the expiry with its colour, the note if any, and the bin at
    the end, away from "+". The top row opens the listing.
  - **Below, at the end:** the stepper.
  - A missing expiry date leaves out its line. Today it says "N/A".
- **Notes.** The screen works out the reason from the item's own fields, in this order, so it's
  translated:

  | Case | Note | Stepper |
  |---|---|---|
  | `isValid` | none | on |
  | `status` is `expired`, or the expiry date has passed | Expired (in place of the expiry line) | none |
  | `status` isn't `open` | No longer available | none |
  | `maxQuantity` is 0 | None left | none |
  | more requested than `maxQuantity` | Only 3 kg left | "−" on, "+" off |
  | anything else | the server's `invalidReason` | none |

  Notes are `labelSmall` in `error` with an error icon. The line above the button is `bodySmall` in
  `onSurfaceVariant` with an info icon: "Fix or remove the marked item to request pickup."
  (`cart_fix_marked`, plural). It counts the group's items, not the search results.
- **Today's stepper is off on an over-ordered item**, while the server's text says "Reduce quantity".
- **Removal:** the same dialog as the cart control's.
- **States:**
  - **Nothing in the cart:** as today.
  - **No match for the search:** "No items match your search", "Try a different name". Today it says the
    cart is empty.
  - **Reloading:** the list stays. Loading shows only when there's nothing to show yet.
- **Coming back on screen** sends the existing `CartEvent.LoadCart`, skipping the first resume, as Browse
  does with its cart.

### Pickup form

- **Summary card:** avatar, name and "1 item", then each item with its thumbnail, title, formatted expiry
  (left out when missing) and quantity.
- **Fields**, each in its `FieldCard`:
  - **Pickup date:** placeholder "Select pickup date".
  - **Pickup time:** placeholder "Select pickup time", with a hint above it: "Between 08:00 and 19:00".
    The hint is the window the wheels offer, so for today it starts two hours from now. It's left out
    when the grocery has no hours and the date isn't today, and replaced by `no_pickup_times_today` when
    none are left. The field gains the clear button that other time fields have.
  - **Special handling (optional):** three rows at least `MinTouchTarget` tall, each one named checkbox.
    Today each is a row and an unnamed checkbox.
  - **Notes (optional).**
- **Bottom bar:** "Submit request". It's on whenever the group can be checked out. Tapping it early shows
  the ViewModel's own "Pickup date is required" and "Pickup time is required" under the fields, and the
  form scrolls to the first one. Today the button is off until both are filled, so they never show.
- **While submitting**, the button spins and the fields are off, as today.
- **If the group can't be checked out any more**, the bar shows the same line as Cart, and Submit is off.
- **If the group is gone**, an empty state says "These items are no longer in your cart". Today it says
  the whole cart is empty.
- **The keyboard** doesn't cover the focused field or the bar.

### Navigation

- **Browse → picker:** `Screen.LocationPicker`, from the area button, "Choose location", "Change
  location" and the first-time opening. Choosing or Back returns to the same Browse entry. The ViewModel
  already watches the saved location and reloads.
- **Listing details → Cart:** "View cart" goes back to a Cart already below it, and opens one otherwise,
  so carts don't stack up.
- **Pickup form → request detail:** the form leaves the back stack, so Back goes to Cart.
- **Insets:** listing details, the picker and the pickup form pad for the status bar and leave the
  navigation bar to their bottom bar. Without a bar (loading, error, the grocery's view), the content
  keeps clear of the navigation bar. No other route changes, and nothing jumps.

### Accessibility

Names not given above:

| Control | Name |
|---|---|
| Area button | "Search area: Greencastle, within 10 km", click action "Change location" |
| View switch | "Show map" or "Show list" |
| Add | "Add Chicken sausages to cart" |
| Quantity chip | "Chicken sausages in cart: 3 kg. Change quantity" |
| "−", "+" | "Decrease quantity of Chicken sausages", "Increase quantity of Chicken sausages" |
| Bin | "Remove Chicken sausages from cart" |
| Recentre | "Center map on your search area" |
| Centre dot | "Center of your search area" |
| Centre pin in the picker | none, the place label names it |
| Share | "Share listing" |
| Email, phone, address | their text, with the click actions "Send email", "Call" and `action_get_directions` |
| Grocery rows | the name, with the click action "Open Walmart's profile" |

The quantity in an expanded stepper is a polite live region. Section titles stay plain text; screen and
listing titles are headings.

### Tokens to add

| Kotlin | Value | Design-system token | Used by |
|---|---|---|---|
| `ListingPhotoHeight` | 140dp | `listing-photo` | Listing cards |
| `DetailPhotoHeight` | 180dp | `detail-photo` | Listing details |
| `PhotoPlaceholderIconSize` | 40dp | `photo-placeholder-icon` | Photo placeholder |
| `OverlayAvatarSize` | 38dp | `overlay-avatar` | Avatars on photos and grocery rows |
| `ThumbnailSize` | 48dp | `thumbnail` | Product thumbnails |
| `ThumbnailShape` | 8dp corners | `thumbnail-shape` | Product thumbnails |
| `QuantityMinWidth` | 72dp | `quantity-min-width` | Add button, quantity chip, stepper |
| `SimilarCardWidth` | 220dp | `similar-card` | Similar listings |
| `BadgeIconSize` | 12dp | `badge-icon` | The listing card's distance badge |
| `MapPinSize`, `MapPinBadgeSize` | 44, 18dp | `map-pin`, `map-pin-badge` | Grocery pins, the picker's pin |
| `MapDotSize` | 16dp | `map-dot` | Search-area centre |
| `MapCircleStroke` | 2dp | `map-circle-stroke` | Search-area circle |
| `MapMinHeight` | 200dp | `map-min-height` | Location picker |
| `LabelGap` | 4dp | `label-gap` | A field's label, the lines of an item |
| `SectionElevation`, `OverlayElevation` | 2, 3dp | `elevation-2`, `elevation-3` | The detail photo, controls over photos and maps |
| `WheelRowHeight`, `WheelMinWidth` | 40, 72dp | `wheel-row`, `wheel-min-width` | Time wheels |
| `Alpha.PhotoPlaceholder` | 0.3 | `photo-placeholder-alpha` | Photo placeholder |
| `Alpha.StepperBorder` | 0.45 | `stepper-border` | "−" and "+" borders |
| `Alpha.WheelHighlight` | 0.35 | `wheel-highlight` | The selected row of a time wheel |
| `ExpiryColors.OnBanner` | white | `white` | Expiry strip text |

Existing literals map to existing tokens where one fits: 6dp `IconGap`, 8dp `ListGap`, 10dp `TileGap`,
12dp `CardPadding`, 14dp `DetailIconSize`, 16dp `ScreenHPadding`, 18dp `ControlIconSize`, 24dp
`ActionIconButtonSize`, 1dp `BorderWidth`, 2dp rings `AvatarRingWidth`, disabled content
`Alpha.Disabled`. `OnBrandGradient`'s KDoc widens to cover rings on photos and maps. The builder may add
a token for a value none fits, following the same rule.

### Strings

New keys, in both files:

| Key | en | vi |
|---|---|---|
| `label_optional` | (optional) | (tùy chọn) |
| `n_listings` (plurals) | one: %d listing · other: %d listings | other: %d niêm yết |
| `n_items` (plurals) | one: %d item · other: %d items | other: %d mặt hàng |
| `n_requests` (plurals) | one: %d request · other: %d requests | other: %d yêu cầu |
| `n_organizations` (plurals) | one: %d organization · other: %d organizations | other: %d tổ chức |
| `n_transactions` (plurals) | one: %d transaction · other: %d transactions | other: %d giao dịch |
| `cart_add_short` | Add | Thêm |
| `cd_add_to_cart` | Add %1$s to cart | Thêm %1$s vào giỏ hàng |
| `cd_cart_quantity` | %1$s in cart: %2$d %3$s. Change quantity | %1$s trong giỏ hàng: %2$d %3$s. Thay đổi số lượng |
| `cd_cart_decrease` | Decrease quantity of %1$s | Giảm số lượng %1$s |
| `cd_cart_increase` | Increase quantity of %1$s | Tăng số lượng %1$s |
| `cd_cart_remove` | Remove %1$s from cart | Xóa %1$s khỏi giỏ hàng |
| `dialog_remove_from_cart_title` | Remove from cart | Xóa khỏi giỏ hàng |
| `dialog_remove_from_cart_message` | Remove "%1$s" from your cart? | Xóa "%1$s" khỏi giỏ hàng của bạn? |
| `action_view_cart` | View cart | Xem giỏ hàng |
| `browse_area` | %1$s · %2$d km | %1$s · %2$d km |
| `browse_choose_area` | Choose a location | Chọn một vị trí |
| `cd_search_area` | Search area: %1$s, within %2$d km | Khu vực tìm kiếm: %1$s, trong bán kính %2$d km |
| `cd_show_map` | Show map | Hiện bản đồ |
| `cd_show_list` | Show list | Hiện danh sách |
| `cd_open_filters` | Open filters | Mở bộ lọc |
| `cd_open_filters_active` (plurals) | one: Open filters, %d active · other: Open filters, %d active | other: Mở bộ lọc, đang dùng %d |
| `filters_show_listings` (plurals) | one: Show %d listing · other: Show %d listings | other: Hiện %d niêm yết |
| `listing_by_grocery` | %1$s, %2$s | %1$s, %2$s |
| `empty_no_location_title` | Where should we look? | Bạn muốn tìm ở đâu? |
| `action_choose_location` | Choose location | Chọn vị trí |
| `cd_center_on_area` | Center map on your search area | Đưa bản đồ về khu vực tìm kiếm của bạn |
| `cd_search_area_center` | Center of your search area | Tâm khu vực tìm kiếm của bạn |
| `cd_grocery_pin` (plurals) | one: %2$s, %1$d listing · other: %2$s, %1$d listings | other: %2$s, %1$d niêm yết |
| `cd_open_profile_of` | Open %1$s's profile | Mở hồ sơ của %1$s |
| `location_radius_value` | %1$d km | %1$d km |
| `listing_quantity_available` | %1$d %2$s available | Còn %1$d %2$s |
| `listing_pickup_hours` | Pickup %1$s | Lấy hàng %1$s |
| `section_pick_up_from` | Pick up from | Lấy hàng tại |
| `cd_view_photo` | View photo of %1$s | Xem ảnh %1$s |
| `share_listing_hours` | Hours: %1$s | Giờ mở cửa: %1$s |
| `share_listing_at` | At: %1$s, %2$s | Tại: %1$s, %2$s |
| `cart_note_only_left` | Only %1$s %2$s left | Chỉ còn %1$s %2$s |
| `cart_note_none_left` | None left | Đã hết hàng |
| `cart_note_unavailable` | No longer available | Không còn nữa |
| `cart_fix_marked` (plurals) | one: Fix or remove the marked item to request pickup. · other: Fix or remove the marked items to request pickup. | other: Sửa hoặc xóa mặt hàng được đánh dấu để yêu cầu lấy hàng. |
| `empty_cart_no_match_title` | No items match your search | Không có mặt hàng nào phù hợp |
| `empty_cart_no_match_subtitle` | Try a different name | Hãy thử tên khác |
| `pickup_group_gone_title` | These items are no longer in your cart | Các mặt hàng này không còn trong giỏ hàng của bạn |
| `label_select_pickup_date` | Select pickup date | Chọn ngày lấy hàng |
| `cd_wheel_hour` | Hour | Giờ |
| `cd_wheel_minute` | Minute | Phút |

"Expired" in Cart reuses `listing_expired_label`. `cart_note_only_left` takes the number as text, without
a trailing ".0".

Changed text:

| Key | en | vi |
|---|---|---|
| `snack_item_added` | Added to cart | Đã thêm vào giỏ hàng |
| `advanced_filters` | Filters | Bộ lọc |
| `saved_listings` | (unchanged) | Niêm yết đã lưu |
| `msg_choose_location` | (unchanged) | Chọn khu vực bạn muốn tìm niêm yết. |
| `snack_new_listing` | (unchanged) | Có niêm yết mới: %1$s |
| `distance_km_away` | (unchanged) | Cách %1$.1f km |
| `location_picker_title` | Choose location | (unchanged) |
| `location_search_radius` | Search radius | (unchanged) |
| `location_current` | Use my location | Dùng vị trí của tôi |
| `location_profile` | Use our address | Dùng địa chỉ tổ chức |
| `label_selected_location` | Selected location | (unchanged) |
| `cd_share` | Share listing | Chia sẻ niêm yết |
| `label_pickup_date_section` | Pickup date | (unchanged) |
| `label_pickup_time_field` | Pickup time | (unchanged) |
| `label_pickup_time_window` | Between %1$s and %2$s | Từ %1$s đến %2$s |
| `label_special_handling` | Special handling | (unchanged) |
| `label_heavy_load` | Heavy load (over 20 kg) | Hàng nặng (trên 20 kg) |
| `action_submit_request` | Submit request | (unchanged) |
| `label_comments_optional`, renamed `label_comments` | Comments | Nhận xét |

Remove, after a search confirms nothing else uses each one: `label_notes_optional`, `cart_decrease`,
`cart_increase`, `cd_return_to_location`, `label_n_listings_nearby`, `listing_pickup_from`.
`cart_remove` stays as the dialog's button, and `label_distance_km` stays for request cards.

### Findings map

| Finding | Fixed by |
|---|---|
| 9 Map ignores dark mode | `ClearChainMap` on all three maps |
| 16 Hidden Add to cart | The bottom bar on listing details, and a labelled Add on cards and the map |
| 17 No confirmation on removal | The bin's dialog everywhere, and "−" stopping at 1 |
| 18 Inconsistent dates | `formatDate` in the locale's order, the date field, and the raw dates on these screens |
| 19 Mixed-language pickup form | `label_optional`, and the notes and time labels |
| 20 Untranslated Browse text | Plurals for every count, and the picker's place names |

The shared fixes also cover part of these, which stay open otherwise:

- **2:** the English count lines on all eight lists.
- **21:** the pencil's name on listing details, and the raw expiry in the edit screen's date field.
- **22:** the doubled "(tùy chọn) (optional)" in the rating dialog.

Also fixed, found while exploring:

- **The picker opens locked** after its first save.
- **A refused location permission** leaves the picker spinning forever, in a dialog that can't be closed.
- **The radius circle** is bigger than the map, so it shows as a tint.
- **After a submit,** Back shows "Your cart is empty", and Cart still lists the requested items.
- **Snackbars hold up** the Cart button, the second "+" and the new request.
- **"Item added to inventory"** when adding to the cart.
- **The stepper is off** on an item that needs a smaller quantity.
- **A cart search with no match** says the cart is empty.
- **Browse flashes "nothing nearby"** while it checks the saved location.
- **Listing details** hides its cards in dark mode, never names the grocery, and cuts off notes and
  addresses.

## Verification

What to check. As with the app shell, the user runs the build, `spotlessCheck`, `lint` and the device
checks, and captures the after set (see *Calls I made*).

- **Build and lint.** From `Mobile/`, `./gradlew assembleDebug spotlessCheck lint`, with no new lint
  warnings. A search of the five screens and the components named under *Shared pieces* finds no `.dp`
  literals, `Color(` / `Color.White`, or `alpha =` with a number.
- **Visual matrix.** The 720×1280 Android 16 emulator, in dark-en, light-en and light-vi: Browse (list,
  map, pop-up, filters, first time), the picker (map, suggestions, no spot yet), listing details (not in
  the cart, in the cart, grocery), Cart (normal, marked items, no match, the dialog) and the form (empty,
  errors, filled, time dialog). At font scale 1.3 and 2.0 in both languages, nothing clips, overlaps or
  truncates.
- **Cart.**
  - Add, "+", "−" to 1, the bin and Cancel, the bin and Remove: on a card, in the pop-up, on details and
    in Cart.
  - Removing the last item leaves the Add button, and the dialog closes.
  - A failed call (airplane mode) keeps the item, closes the dialog and shows the error.
  - Add, then tap Cart at once: it opens at once. Two quick "+" taps both count.
  - An over-ordered item can be reduced, and Request pickup turns on.
- **Submit.** It opens the request at once. Back goes to Cart, without the requested items.
- **Dates and counts.** In English and Vietnamese, on these screens and on My listings, Requests,
  Inventory, Verify, History, the edit-listing form and a request's details.
- **Picker.** Choose, reopen and choose again. Refuse the permission with no saved or profile location.
  The circle's edge is visible at 1, 10 and 50 km.
- **Dark map** on Browse, the picker and the NGO dashboard, with the theme set in Settings against the
  system's.
- **TalkBack.** The names under *Accessibility*, the wheels, the checkboxes, and each title as a heading.
- **Navigation.** The paths under *Anti-goals*, and Cart → listing → View cart → Back.
- **Live data.** Submitting a request, or adding to a cart, writes real rows.

## Design system update

The theme mirrors the design system, so the artifact
(`https://claude.ai/artifact/W5MSxyo1uFx8jmaEF2iCuS`) gets these changes, published only once the user
OKs it. Its `tokens.json` doesn't have the tokens the sign-in and app-shell sections added either.

- **`tokens.json`:** the tokens in the table above.
- **`ListingCard` README:** the labelled Add button, the cart icon on the chip, the stepper that stops at
  1, the remove dialog, the grocery line and the `Scale` icon.
- **`TextField` README:** the date field's format, and how date and time fields are named.
- **`FilterChips` README:** the count's plurals, and the row that wraps.
- **New pages:** `BottomActionBar` and `ClearChainMap`.
- **`README.md`:**
  - *Voice:* "Added to cart" instead of "Item added to inventory"; dates in the locale's order.
  - *Dark theme:* the map follows the theme.
  - *Spacing and layout:* details and forms keep their main action in a bottom bar.

## Docs

- **`CLAUDE.md`:** the bottom bar, `ClearChainMap`, the remove dialog, dates through `formatDate`,
  snackbars that don't hold up events, and the new inset kind under *System bars*.
- **`TODO.md`:** a new entry for the snackbar collectors on the other screens, and corrected line links.

## Left to the builder

- `ClearChainMap`'s API, how it knows the theme is dark, and how the camera is worked out from the radius.
- `BottomActionBar`'s API, and the `SystemBarInsets` mechanism.
- How `ListingCartAction` splits into the card, pop-up and bar forms.
- The snackbar helper's name and shape.
- How the picker tells that there's no spot yet.
- `TimePickerField`'s new parameters.
- Whether the cart rows and the pop-up rows share a composable.
- Names of any extra tokens.

## Calls I made

These weren't discussed with the user, or only in passing. Check them while reading.

1. **The grey line in Cart uses a plural**, and the notes are worked out on the phone, so they're
   translated. An expired item's note replaces its date.
2. **"Taken down" and "none left" notes** were cut to the bare fact too, like the two the user named.
3. **The bar keeps the bin next to "+"** on listing details, as in the approved mockup, though Cart moves
   it away. The dialog catches a mis-tap.
4. **The map frames the whole search area** by default, so it opens further out than today.
5. **"Filters"** replaces "Advanced Filters" on every filter sheet, because they share the string.
6. **The picker's controls scroll, not the map.** The mockup's first wording had both scroll, but a map in
   a scroll can't be panned.
7. **The picker opens on the whole US** when there's no spot, since the organizations are in the US.
8. **Vietnamese says "niêm yết" for a listing** in every string this work touches. Other strings still mix
   "danh mục", "danh sách" and "tin đăng".
9. **The time wheels get names and grow with the text**, since the pickup form's dialog uses them. The
   grocery's time fields get it too.
10. **`SearchBar` and the count row** stop clipping at large text, on every list.
11. **Title Case on these screens' own strings** becomes sentence case.
12. **Place names already saved as "Unknown"** on a phone stay until the location is chosen again.
13. **Verification stays with the user**, as it did for the app shell.
