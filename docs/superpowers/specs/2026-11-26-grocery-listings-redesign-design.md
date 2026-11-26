# Grocery listings redesign

**Date:** 2026-11-26 · **Branch:** `ui/grocery-listings` · **Status:** approved 2026-11-26

Covers the screens a grocery uses to post and manage surplus, in the Android app (`Mobile/`):

- My listings, with its filter sheet and bulk selection
- listing details, as the grocery that owns the listing sees it
- Create listing, with its preview
- Edit listing

Before screenshots are in `D:\ClearChain-screens\before\2-grocery` (03–07, 13). The approved mockups are in
`2026-11-26-grocery-listings-redesign/` next to this file. They open in a plain browser (they load Google Fonts and
Material Icons):

- `my-listings.html`: option A was chosen
- `create-form.html`: option A was chosen, with Preview moved into the title row as an icon button
- `preview.html`: option A was chosen, without the section labels and without the box of missing fields
- `details-edit.html`: option A was chosen for details; Edit was approved as shown

Where a mockup and this document differ, this document wins. The known differences:

- Create's title row shows Preview as an outlined button; it's an icon button (see *Create listing*).
- The preview shows "On Browse" and "When an NGO opens it" labels and, in Vietnamese, a box of missing fields.
  Neither exists.
- The Create mockups start with Fruits as the category; the category starts empty (see *Category is required*).
- Edit's photo line says "after posting"; it says "here".
- The photo block's mockups have no Remove photo link; it has one.
- The dark mockups draw `expiry-soon` lighter than the app does. The app keeps `ExpiryColors.Soon`.

## Intent

The user's three goals for a grocery, in their words:

- **Post fast:** a compact form, Create always in reach, and AI filling in the details.
- **Post right, with confidence:** a clear preview, clear word of what's missing, and no duplicate posts.
- **Manage easily:** My listings shows at once what is about to expire and what someone has reserved.

When "fast" and "right" pull apart, **right wins**: every new listing is pushed to every NGO at once
(`SendNewListingNotificationToAllNGOs`), and a post can't be recalled from their phones.

Today each goal fails somewhere:

- **Slow.** The form is about two screens long, Create sits at the very end, and the preview's eye button covers it.
  While the photo is analysed, the whole form is locked. AI results need a second tap to apply.
- **Wrong.** Create is greyed out until the form is valid and never says why. Pressing Create in the preview with
  blank fields does nothing visible, because the errors land on the hidden form. After a successful post, the filled
  form stays live for about four seconds (`TODO.md`, *Snackbars hold up the next event*), and a second tap posts again
  and notifies every NGO again. The category starts as Fruits, so food posted without touching it is filed as fruit.
  The pencil is offered on archived listings, but the server edits only available ones, so that edit always fails.
- **Hard to manage.** My listings shows about one and a half cards per screen, opens on Available, which hides
  everything reserved, and loads only the newest 20 listings, so the older ones, the likeliest to expire, are the
  ones cut off.

This work fixes findings 10, 11, 18 and 21 from `D:\ClearChain-screens\before\README.md` where they touch these
screens, the *Snackbars hold up the next event* entry in `TODO.md` for the three screens here, and the problems above.
Those problems come from reading the code; none has been reproduced on a device.

## Goals

- **One screen to see what needs attention:** expiring soon first, then reserved, then the rest.
- **Create in reach at all times**, in a bar above the tab bar and above the keyboard.
- **AI fills the form** as soon as a photo is analysed, marks what it filled, and never overwrites what the grocery
  typed without asking.
- **Every Create and Save says what's wrong**, and the form scrolls to it.
- **The preview shows what NGOs will see**, and says what's missing in place of "—".
- **No duplicate posts**, and no edit that can't succeed.
- **Fix the findings:**
  - **10:** the red category chip.
  - **11:** the bare listing preview.
  - **18:** the raw date in the photo analysis on Create.
  - **21:** "Edit Qty" on the listings list.
- **Work everywhere:** light and dark, English and Vietnamese (Vietnamese runs about 30% longer), a 720×1280
  (360×640dp) screen, and font scales up to 200%.
- **Screen-reader labels say what each control does.**

## Non-goals

- **Other sections' findings and dates.** Finding 18's other dates (request detail, the dashboards, the inbox, the
  Stats chart) belong to their own screens. Findings 2, 5, 6, 8, 22 and 23 stay open, except the parts the shared
  pieces cover anyway (see *Findings map*).
- **Units.** Units are stored as English text ("pieces", "boxes") and shown as stored on every screen, including the
  Vietnamese ones. Translating them means a key-to-label mapping like the dispute reasons, across every screen that
  shows a quantity. It becomes a `TODO.md` entry.
- **Who reserved a listing.** The app has nothing that links a listing to its request (the user chose option A: show
  that it's reserved and lead to Requests). Naming the NGO or opening the exact request needs new API fields.
- **Changing the photo of a posted listing.** Edit shows it, as today.
- **View and request counts.** The server never counts views, and its request count misses every request made from a
  cart, so the line is dropped from the list rather than redesigned. Fixing or removing the fields end to end
  becomes a `TODO.md` entry.
- **More than 100 listings.** The page size rises to the server's maximum of 100. Real paging is a `TODO.md` entry.
- **The CSV export.** Its English headers and chooser title live in the ViewModel and stay.
- **Server text.** Errors and AI results from the API stay in English.
- **Tab back stack.** Reading the code suggests `navigateToTab`'s `popUpTo(graph.startDestinationId)` never pops,
  because the start destination (Splash) has already left the back stack, so tab switches stack up instead of saving
  and restoring each tab. If so, leaving the Add tab and tapping it again opens an empty form while the half-filled
  one stays deeper in the stack. Not verified on a device; it becomes a `TODO.md` entry to check.
- **The design system's known contrast shortfalls** (12sp `primary` text, `outline-variant` borders, `expiry-soon`).
  This work adds no new instance where an alternative exists.

## Anti-goals

The work fails, even if it looks right, if any of these happen:

- **A listing can be posted twice from one form.** No second tap, no second post, no second push to NGOs.
- **A listing is posted or saved with an expiry date that has passed.**
- **Create or Save does nothing visible.** Every press either succeeds, shows a spinner, or marks what's wrong.
- **AI overwrites something the grocery typed** without asking.
- **An AI-filled value is posted unmarked.** Until the grocery touches it, a field AI filled says so.
- **An action is offered that the server will refuse:** Edit on anything but an available listing, Delete on a
  reserved or completed one, Archive on anything but an available one.
- **A destructive action happens without asking:** delete, bulk archive, bulk restore, bulk delete, or leaving a
  form with unsaved input.
- **Navigation breaks.** Watch:
  - Back from Create (a tab root) and from its preview
  - the dashboard's Create listing card → create → My listings
  - My listings → details → Edit → Save → details → Back → My listings
  - details → Delete → back where details was opened from (My listings, a notification, a deep link)
  - the deep link `clearchain://listing/{listingId}` and the `my_listings` notification target
- **The NGO's view of listing details changes**, other than the grey category chip and the "Pick up from" card no
  longer flashing for a grocery.
- **Text clips or truncates**, in Vietnamese or at 200%.
- **dp, colour or alpha literals reappear** in the changed components and lines.

## Constraints

- **UI only, with these exceptions:**
  - **`MyListingsViewModel`** asks for 100 listings (`getMyListingsUseCase(pageSize = 100)`) in its load and its
    refresh. The server caps the page at 100.
  - **`MyListingsState.activeTab`** defaults to `ALL`.
  - **`CreateListingState`** keeps the signed-in grocery's `Organization` (name, location, picture), set where the
    ViewModel already reads it for `groceryHours`. The preview needs it (finding 11).
  - **Category is required.** `CreateListingState.category` starts empty, the state gains `categoryError`, and
    `validateInputs` sets it when the category is blank. Edit loads a category, so its state is unchanged.
  - **`CreateListingViewModel`** stops sending its three analysis snackbars (`snack_ai_detected`,
    `snack_analysis_failed`, `snack_ai_applied`). The photo block says the same thing in place.
  - **A past expiry date is refused.** `CreateListingViewModel.validateInputs` and `EditListingViewModel.validate`
    set the expiry error to "This date has passed" when the date is before today on the phone. Cart already refuses
    a past-dated item ("This listing is expired"), so such a post would push a notification for food no NGO can
    request.
  - **The profile stays current.** Both ViewModels collect `getCurrentUserUseCase()` instead of reading it once with
    `.first()`, so pickup hours changed through the form's "Change" link show when the grocery comes back, on the form
    and in the preview (finding 11).
  - **`NavGraph`** gives Edit `SystemBarInsets.StatusBar` (it gains a `BottomActionBar`) and passes the new
    navigation callbacks (see *Navigation*).

  Every other ViewModel, `*State`, `*Event`, use case, API call and DTO stays as it is. New controls send existing
  events or navigate.
- **Tokens.** Use `ui/theme` and `presentation/components`.
  - The four screens' composables and the components named under *Shared pieces* contain no dp, colour or alpha
    literals when done.
  - In other files, the lines this work changes follow the same rule.
  - A missing token goes in `Dimens.kt`, `Spacing.kt`, `Shape.kt`, `Color.kt` or `Alpha.kt`, with KDoc naming its
    design-system token.
- **Strings.** Every new or changed string goes in both `res/values/strings.xml` and `res/values-vi/strings.xml`.
  Counts use `<plurals>`. Keys that become unused are removed, after a search confirms nothing else uses them. New
  text is in sentence case. Vietnamese says "niêm yết" for a listing.
- **No automated tests**, and `DATABASE_URL` is the live Supabase database. Posting a listing pushes a notification
  to every NGO.
- **Code style.** Star imports, no trailing commas, KDoc on declarations, and `// ── Title ───` dividers.

## Approaches

1. **Shared pieces first, then one screen at a time (chosen).**
   - Build or rework the pieces the screens share: the grey category chip, a dropdown field, one form body for
     Create and Edit, the compact listing row, labelled selection, and a helper that hands a confirmation to the
     screen you land on. Then move My listings, Create with its preview, Edit and details onto them. It's how the
     last two sections were built.
   - Trade-off: the category chip and the confirmation helper reach Browse, inventory and public profile, so those
     screens need a look.
2. **Screen by screen, each with its own copies.** Rejected: Create and Edit already carry four copies of the same
   dropdown code and would drift apart again.
3. **Merge Create and Edit into one screen in two modes.** Rejected: the least code in the end, but it rewrites
   both ViewModels, their state and their events, well past the small exceptions agreed.

## Decisions made with the user

- **Intent:** post fast, post right with confidence, manage easily, with "right" winning over "fast" (proposed, not
  objected to).
- **Reserved, option A:** show which listings are reserved and lead to Requests; don't name the NGO.
- **My listings A:** compact rows grouped by urgency, opening on All.
- **Create A:** three blocks with a small photo row, and a bottom bar holding Create listing alone. Preview is an
  **icon button in the title row**, like the other title-row actions (the user's change).
- **Preview A, trimmed:** the Browse card, then the description and notes in full, with no section labels and no box
  listing what's missing (the user's change). Blank fields say what's missing in place.
- **Details A:** Edit stays an icon at the top right; the other actions move to a bottom bar that follows the status.
- **Edit as shown:** Create's layout, Save changes alone in the bar, Back replacing Cancel, and a question before
  discarding changes.
- **The calls in the playback were accepted** ("all good"): rows lose the view and request counts and the unused
  quantity dialog; a long-press on All jumps to the listing's tab; bulk archive and restore ask; the category starts
  empty; the AI snackbars go; pickup hours become one line with a link; the preview card leaves out Add and the heart;
  confirmations show on the screen you land on; one grey category chip for listings and inventory; units stay as
  stored; the ViewModel and state exceptions above.
- **Approach 1.**
- **A past expiry date is refused** on Create and on Edit (option A, after the builder check).

## Design

### Shared pieces

#### Category chip (finding 10)

- **`CategoryBadge(category: FoodCategory)`** becomes neutral: `surfaceVariant` fill, `onSurface` text in
  `labelSmall` SemiBold, `shape-extra-small`, `ControlPadding` × `BadgeVPadding` inside, no icon. The red and orange
  category colours go from every badge. `onSurface` rather than `onSurfaceVariant`, because the variant text on
  `surfaceVariant` is 4.0:1 in dark.
- **Inventory uses the same chip.** `InventoryCategoryBadge` maps its category string to a `FoodCategory` and shows the
  translated label, so inventory cards and inventory detail stop showing English in Vietnamese (part of finding 2).
  A string that isn't a known category is shown as today, formatted.
- **What becomes unused** (`FoodCategory.chartColor()`, `CategoryColors`, `Alpha.CategoryTint`, `formatCategoryName` if
  nothing else needs it) is removed, after a search confirms no chart or legend reads it.

#### Dropdown field

`DropdownField` (new, `presentation/components`), for Category and Unit on Create and Edit, replacing the four copies.

- A field like `ClearChainTextField`: a label above, a box of at least `ControlHeight` that grows with the text, the
  value or a placeholder, an arrow at the end, and an error line below.
- It opens Material's exposed dropdown menu. The menu lists the options in `labelSmall`, with the current one marked.
- It's named like the picker fields (`pickerFieldName`): its label, then its value or placeholder ("Category, Meat",
  "Category, Choose a category"). It reads as a dropdown and says whether it's expanded.
- Disabled, its label, value and arrow drop to `Alpha.Disabled`.

#### Listing form body

One form body in the grocery package, used by Create and by Edit, with the photo block as a slot.

- **Block 1, the photo** (see *Create listing* and *Edit listing*).
- **Block 2:** Title, Category, Quantity with Unit on one row, Expiry date. Quantity and Unit share the row through
  `EqualOrStackedRow` and stack when either doesn't fit.
- **Block 3:** Description, then Notes with `isOptional`.
- **Pickup hours:** one line under the blocks, not a field (see below).
- Each block is a card (`SectionCard` shape and elevation, `CardPadding`), and the fields inside sit `ListGap`
  apart. Fields take their own `label`; `FieldCard` isn't used here.
- **Field details:**
  - **Title:** no leading icon (the cart icon now only means the cart). Placeholder "e.g. Fresh bread assortment".
  - **Category:** starts empty with "Choose a category".
  - **Quantity:** number keyboard, placeholder "e.g. 10".
  - **Expiry date:** `DatePickerField`, placeholder "Select expiry date", today or later, with its clear button. It
    shows the date in the app language's own form. A date before today, from AI or from a listing that has already
    passed it, shows "This date has passed" and counts as a problem.
  - **Description:** multi-line, at least two lines, growing with the text.
  - **Notes:** multi-line, optional; the placeholder loses its "(optional)".
- **Pickup hours line:** a schedule icon and "Pickup hours 08:00 - 19:00, from your profile", then a "Change" link
  that opens Account details. Without hours: "No pickup hours yet" and "Add in profile". It wraps in full.
- **Errors.** A field shows its error only while it's still wrong, so a value AI fills in clears an earlier error,
  and one letter typed into an empty title doesn't. The ViewModels clear an error on any change and
  `ApplyAISuggestions` clears none, so the form body checks the fields itself, with one copy of the ViewModels' rules
  shared by Create and Edit (the screens already copy them today). It shows a ViewModel error only while its own
  check agrees.
- **"Fix N fields" line.** After a press of Create or Save finds problems, the bottom bar shows "Fix 2 fields to
  create this listing" (or "… to save") above its button, in `error` with an error icon, as a polite live region. It
  counts the fields still wrong and goes when none are. The form scrolls so the first wrong field is in view.
- **Enabled while the photo is analysed.** Only a running create or save disables the fields.

#### Compact listing row

`ListingRow` (new), for My listings.

- A `ClearChainCard` (`CardShape`, `CardPadding`) holding a `ListingThumbnailSize` (56dp) thumbnail on
  `ThumbnailShape`, and beside it:
  - the title in `titleSmall` SemiBold, wrapping in full;
  - "12 kg · Fruits" in `bodySmall` `onSurfaceVariant` (reserved: "2 kg reserved · Meat");
  - the expiry line, with `expiryLabel` and `expiryTextColor` from `ListingCard.kt`.
- **Pencil** at the end of the title line, only on available listings and not while selecting:
  `ClearChainActionIconButton`, named "Edit Ripe bananas". It opens Edit.
- **Tap** opens listing details. **Long-press** selects (see *My listings*), with the click label "Select".
- **Selecting:** a selection circle comes before the thumbnail, and a selected row gets a `BorderWidth` `primary`
  border. The whole row is one checkbox, named by its content and saying whether it's checked; the circle itself
  isn't read.
- No description, no photo strip and no status badge: the section heading says the status.

#### Selection circle

`SelectionCircleButton` moves onto tokens (`ActionIconButtonSize`, `DetailIconSize`, `BorderWidth`; the 0.95 alpha
goes) and gains an optional name. With a name it's a checkbox that reads it; without one it's decorative. My listings'
select-all circle is named "Select all" or "Clear selection". Verify and Inventory keep their current behaviour.

#### Confirmations on the screen you land on

When a screen sends a snackbar and then `NavigateUp`, the snackbar would show only during the crossfade. A small
helper hands that message to the screen the user lands on, which shows it with `launchSnackbar`. `LoginScreen`'s
`resultHandle` is the precedent. It's used by:

- Create: "Listing posted", shown on My listings
- Edit: "Listing updated", shown on the screen Edit was opened from
- listing details: "Listing deleted", shown on the screen details was opened from

Every event collector on these four screens uses `launchSnackbar` (the `TODO.md` entry, for these screens).

#### Listing card

`ListingCard` (shared with Browse, similar listings, inventory detail and public profiles):

- **Category:** the grey chip.
- **Placeholders** for the preview: a blank title, a zero quantity, a blank expiry and a blank category show "No
  title yet", "No quantity yet", "No expiry date yet" and "No category yet" in `onSurfaceVariant` italic, in place of
  "—", "0 kg" and an empty "Expires on". Only the preview passes a listing with these blanks.
- **The grocery's avatar can show without a click**, for the preview: an `OverlayAvatar` that isn't clickable isn't
  read.
- Everything else is unchanged.

### My listings

#### Header

1. **Search row:** the search field, Export CSV, and the filter button. The filter button is named "Open filters" or
   "Open filters, 2 active", and its badge is hidden from accessibility, as on Browse.
2. **Chips:** All, Available, Archived, Reserved, Expired, as today. **All is selected when the screen opens.**
3. **Count and sort**, as today. While selecting, the count reads "2 listings selected" (plural), after the
   select-all circle.

The floating "+" goes: the Add tab sits right under the list, and the button covered the end of the rows.

#### Sections

The list is grouped, in this order, with each section shown only when it has rows:

| Section | Rows | Heading |
|---|---|---|
| Expiring soon | Available, with an expiry today or within 3 days, or already past (the nightly job hasn't caught it yet) | schedule icon in `ExpiryColors.Soon` |
| Reserved | Reserved | lock icon, with a "View requests" link at the end |
| Available | the other available listings | check icon |
| Expired | Expired | warning icon |
| Archived | Archived | archive icon |
| Completed | Completed | done icon |

- Headings are `labelSmall` Bold in `onSurface`, with the count after them in `onSurfaceVariant`. Each is a heading
  read as "Expiring soon, 2 listings". Status icons use the status colours; the heading text never does.
- The chips, search, filters and sort apply first; sections group what's left. Within a section the chosen sort
  holds.
- "View requests" opens the Requests tab.
- Rows `ListGap` apart; headings sit `ListGap` above their first row.

#### Selection

- Long-press on an available, archived or expired row selects it. On All, it first switches to that row's chip (the
  ViewModel allows bulk actions only on Available, Archived and Expired), then selects it. Reserved and completed rows
  can't be selected, as today.
- Back leaves selection, as today. Changing chips clears it.
- **Bulk bar:** a `BottomActionBar` above the tab bar, in `surface` (today it's white in dark mode). Available:
  Archive and Delete. Archived: Restore and Delete. Expired: Delete. Delete is a filled `error` button, the others
  outlined.
- **Every bulk action asks**, with `confirmLoading` while it runs:
  - Delete: "Delete 2 listings?", "This can't be undone.", destructive.
  - Archive: "Archive 2 listings?", "They'll be hidden from NGOs until you restore them."
  - Restore: "Restore 2 listings?", "NGOs will see them again."

#### States

- Loading and error as today, through `ListArea`.
- **Empty, no listings at all:** "No listings yet", "Create your first listing to get started", and "Create listing",
  which opens the Add tab.
- **Empty chip, nothing searched or filtered:** "No available listings" (with Create listing), "Nothing is reserved
  right now", "No expired listings", "No archived listings" (each with "Show all listings", which selects All).
- **Nothing matches the search or filters:** "No listings match your filters", "Try adjusting your search or
  filters", and "Clear search and filters", which sends the existing clear and search events.

#### Filter sheet

As Browse's: title "Filters", the category and expiry sections as today, "Clear all" while any filter is on, and a
full-width "Show 3 listings" (`filters_show_listings`) that closes the sheet. Filters apply as they're tapped, as
today.

### Create listing

#### Frame

- **Title row:** `ScreenTitleRow` "Create listing" with no back button (it's a tab), and a Preview
  `ClearChainActionIconButton` (an eye) at the end, named "Preview listing". The title wraps; the button stays.
- **The form body** (see *Listing form body*) scrolls under it.
- **Bottom bar:** a `BottomActionBar` with "Create listing", filled, full width. It sits above the tab bar, and above
  the keyboard while typing. The route keeps `SystemBarInsets.Both`.
- **Ground:** `background`. Today's `surfaceVariant` at 40% hides the cards in dark mode.

#### Photo block

- **No photo:** one button row: a `ListingThumbnailSize` box with a dashed `onSurfaceVariant` outline and a
  `primary` add-photo icon, "Add a photo", "AI fills in the details for you to check", and a chevron. It opens the
  existing photo dialog.
- **Analysing:** the photo, "Analyzing your food…" and an `UpdatingBar`; "Change photo" and "Remove photo" stay.
  The form stays usable.
- **AI filled the form:** the photo; "AI filled in 5 fields. Check them." in `primary` with the sparkle icon;
  "Confidence 95% · Quality A · Freshness 85/100" in `bodySmall`; then "Change photo", "Remove photo" and "Undo".
  The count is the fields that still hold AI's value.
- **The grocery had already typed:** the photo, "AI has details for "Chicken sausages"", "You've already typed some.
  Replace yours?", and "Keep mine" (outlined) and "Use AI details" (filled), sharing a row or stacking.
- **Analysis failed:** the photo, "Couldn't analyze this photo" in `error`, "It will still be posted with the
  listing. Fill in the details, or try again.", then "Retry" and "Change photo". Retry analyses the same photo again.
- **After Keep mine, Undo or Remove photo,** the block shows just the photo with Change and Remove (or the empty
  state), and no AI marks remain.
- Links are text buttons in `primary`, at least `MinTouchTarget` tall.

#### How AI fills the form

- **The screen keeps its own copy of the suggestion it last applied**, because the ViewModel clears
  `analysisResult` on Remove photo and on Change photo. The marks, the count and Undo work from that copy.
- **Untouched.** A field is untouched when it's blank, or still holds the value AI last put in it. The category is
  untouched when none was chosen, or it still holds AI's.
- **When a result arrives** and title, description, notes, expiry and category are all untouched, the form is filled
  at once (the existing `ApplyAISuggestions`). Otherwise the block asks, and Use AI details applies the same event.
- **Undo** puts back what the fields held before the fill (blanks and the earlier category), through the existing
  change events.
- **AI marks.** A field whose value equals the kept suggestion shows a small "AI" mark with a sparkle after its
  label, read as "Filled in by AI". The mark goes when the value changes. Quantity is never filled, so it never has
  one.
- **Expiry from AI** also shows "Suggested by AI. Check it against the label." under the field while the mark is
  there.
- **Remove photo** removes the photo only. Filled values stay, with their marks.
- **Change photo** keeps the values and marks while the new photo is analysed. When its result arrives, the usual
  rule applies: a form whose fields are all untouched (blank or holding the old AI values) is refilled without
  asking; one the grocery has changed asks.

#### Category is required

The category starts empty, the dropdown says "Choose a category", and Create marks it with "Choose a category" when
it's still empty. AI fills it like the other fields.

#### Create

- **Create listing is always enabled**, except while it runs (spinner; the form and Back wait, as today).
- **With problems,** the ViewModel's own errors show under the fields, the "Fix N fields" line shows, and the form
  scrolls to the first wrong field. Today's greyed-out button never says why.
- **On success,** Create leaves the back stack and My listings opens the way its tab does, then selects All and
  clears any search and filters (existing events), so the new listing is in view beside "Listing posted". The form
  is never on screen after the post succeeds, so it can't be posted twice.

#### Back

- From the preview, Back returns to the form, as today.
- From the form, with anything entered (a field, a category or a photo), Back asks first: "Discard this listing?",
  "What you've entered won't be saved.", "Keep editing" and "Discard", destructive. With nothing entered it leaves
  at once.

### Preview (finding 11)

- **Title row:** `ScreenTitleRow` "Preview" with a back button that returns to the form.
- **The card:** `ListingCard` exactly as NGOs see it on Browse: the photo (or the placeholder camera), the status
  badge, the expiry strip, the title and the grey chip, the description cut to two lines, quantity, expiry, pickup
  hours, and the grocery line "Walmart, Greencastle" with the grocery's avatar on the photo. Blanks use the card's
  placeholders. The Add button and the heart are left out: they'd be buttons that do nothing.
- **Under it:** a "Description" card with the description in full (or "No description yet"), and a "Notes" card when
  there are notes. No section labels.
- **Bottom bar:** "Create listing". With problems it goes back to the form, which shows the errors, the "Fix N
  fields" line and the first wrong field, as a press on the form does. It never does nothing.
- The form and the preview keep their own scroll positions.

### Edit listing

- **Title row:** "Edit listing" with Back. While saving, Back waits, as today.
- **Photo block:** the photo at `ListingThumbnailSize`, "Photo", and "The photo can't be changed here." Without a
  photo, the block is left out.
- **The form body**, filled from the listing. No AI.
- **Bottom bar:** "Save changes", filled, full width, with a save icon. Always enabled except while saving. Problems
  are shown as on Create, with "Fix N fields to save". An available listing whose date has already passed can't be
  saved until the date moves to today or later; archiving or deleting it stays open on details.
- **On success:** back to the screen Edit was opened from, which shows "Listing updated".
- **Back with unsaved changes** asks: "Discard changes?", "Your changes to "Chicken sausages" won't be saved.",
  "Keep editing" and "Discard". Unchanged, it leaves at once. Cancel goes; Back does its job.
- **Loading:** the area spinner. **Load failed:** an error state with Retry, instead of today's blank form with a
  snackbar.
- **Route:** `SystemBarInsets.StatusBar`, so the bar runs behind the navigation bar, as on listing details.
- **Ground:** `background`.

### Listing details, the grocery's view

The NGO's view is unchanged apart from the grey chip.

- **Title row:** "Listing details", with the pencil ("Edit listing") **only on available listings**.
- **Photo, title, chip, facts, description and notes** as today.
- **Reserved:** the facts card says "2 kg reserved" in place of "2 kg available", and adds a line with an info icon:
  "An NGO has reserved this. Approve it and agree a pickup time in Requests."
- **"Pick up from"** shows only once the user is known to be an NGO. Today it flashes for the grocery while the user
  loads.
- **Bottom bar** (grocery only), following the status. Each button keeps today's confirm dialog:

  | Status | Bar |
  |---|---|
  | Available | Archive (outlined), Delete (outlined, `error` label) |
  | Archived | Restore (outlined), Delete (outlined, `error` label) |
  | Expired | Delete (outlined, `error` label) |
  | Reserved | View requests (outlined, shipping icon), which opens the Requests tab |
  | Completed | no bar |

  Two buttons share the bar's width, and stack when either doesn't fit.
- **After Delete,** details closes and the screen it was opened from shows "Listing deleted". After Archive or
  Restore it stays and reloads, as today, and the bar changes with the status.
- The archive, restore and delete rows at the end of the content go.

### Navigation

- **Create → My listings** after a post: Create leaves the back stack, then My listings opens with
  `navigateToTab`, selects All and clears search and filters. This holds from the Add tab and from the dashboard's
  Create listing card.
- **"Create listing"** on My listings' empty states opens the Add tab with `navigateToTab`.
- **"View requests"** (the Reserved heading and the details bar) opens the Requests tab with `navigateToTab`.
- **The pickup-hours link** opens Account details.
- **Edit** uses `SystemBarInsets.StatusBar`. No other route's insets change.

### Accessibility

| Control | Name |
|---|---|
| Preview (title row) | "Preview listing" |
| Photo row, no photo | one button: "Add a photo. AI fills in the details for you to check" |
| Change photo, Remove photo, Undo, Retry, Keep mine, Use AI details | their text |
| AI mark | "Filled in by AI", read after the field's label |
| Dropdown fields | "Category, Meat" or "Category, Choose a category", as a dropdown, with expanded or collapsed |
| "Fix N fields" line | its text, as a polite live region |
| Listing row | one button: its title, quantity line and expiry; long-press action "Select" |
| Listing row while selecting | one checkbox with the same name, checked or not |
| Row pencil | "Edit Ripe bananas" |
| Select-all circle | "Select all" or "Clear selection" |
| Section headings | headings: "Expiring soon, 2 listings" |
| View requests | its text |
| Filter button | "Open filters" or "Open filters, 2 active"; the badge isn't read |
| Details bar, Edit's bar, Create's bar | their text |

Screen titles stay headings. Section titles inside cards stay plain text.

### Tokens to add

| Kotlin | Value | Design-system token | Used by |
|---|---|---|---|
| `ListingThumbnailSize` | 56dp | `listing-thumbnail` | Listing rows, the photo block on Create and Edit |

Existing tokens cover the rest: `ControlHeight`, `ControlPadding`, `BadgeVPadding`, `CardPadding`, `ListGap`,
`LabelGap`, `IconGap`, `BorderWidth`, `DetailIconSize`, `ControlIconSize`, `ActionIconButtonSize`, `MinTouchTarget`,
`ThumbnailShape`, `CardShape`, `ShapeMedium`, `Alpha.Disabled`, `Alpha.Placeholder`. The builder may add a token for a
value none fits, following the same rule.

### Strings

New keys, in both files:

| Key | en | vi |
|---|---|---|
| `title_create_listing` | Create listing | Tạo niêm yết |
| `title_preview` | Preview | Xem trước |
| `label_photo_ai_hint` | AI fills in the details for you to check | AI điền sẵn để bạn soát lại |
| `ai_filled_fields` (plurals) | one: AI filled in %d field. Check it. · other: AI filled in %d fields. Check them. | other: AI đã điền %d mục. Hãy soát lại. |
| `ai_scores` | Confidence %1$d%% · Quality %2$s · Freshness %3$d/100 | Độ tin cậy %1$d%% · Chất lượng %2$s · Độ tươi %3$d/100 |
| `action_change_photo` | Change photo | Đổi ảnh |
| `action_remove_photo` | Remove photo | Xóa ảnh |
| `action_undo` | Undo | Hoàn tác |
| `ai_conflict_title` | AI has details for "%1$s" | AI có thông tin cho "%1$s" |
| `ai_conflict_message` | You've already typed some. Replace yours? | Bạn đã nhập một phần. Thay bằng thông tin của AI? |
| `action_keep_mine` | Keep mine | Giữ của tôi |
| `action_use_ai_details` | Use AI details | Dùng thông tin AI |
| `ai_failed_title` | Couldn't analyze this photo | Không phân tích được ảnh này |
| `ai_failed_message` | It will still be posted with the listing. Fill in the details, or try again. | Ảnh vẫn được đăng kèm niêm yết. Hãy tự điền thông tin hoặc thử lại. |
| `label_ai_mark` | AI | AI |
| `cd_ai_filled` | Filled in by AI | Do AI điền |
| `hint_ai_expiry` | Suggested by AI. Check it against the label. | AI gợi ý. Hãy đối chiếu với nhãn. |
| `hint_choose_category` | Choose a category | Chọn danh mục |
| `error_category_required` | Choose a category | Hãy chọn danh mục |
| `error_expiry_past` | This date has passed | Ngày này đã qua |
| `label_unit` | Unit | Đơn vị |
| `hint_select_expiry_date` | Select expiry date | Chọn ngày hết hạn |
| `label_pickup_hours_profile` | Pickup hours %1$s, from your profile | Giờ lấy hàng %1$s, theo hồ sơ của bạn |
| `label_no_pickup_hours` | No pickup hours yet | Chưa có giờ lấy hàng |
| `action_add_in_profile` | Add in profile | Thêm trong hồ sơ |
| `form_fix_fields_create` (plurals) | one: Fix %d field to create this listing · other: Fix %d fields to create this listing | other: Sửa %d mục để tạo niêm yết này |
| `form_fix_fields_save` (plurals) | one: Fix %d field to save · other: Fix %d fields to save | other: Sửa %d mục để lưu |
| `preview_no_title` | No title yet | Chưa có tiêu đề |
| `preview_no_category` | No category yet | Chưa có danh mục |
| `preview_no_quantity` | No quantity yet | Chưa có số lượng |
| `preview_no_expiry` | No expiry date yet | Chưa có ngày hết hạn |
| `preview_no_description` | No description yet | Chưa có mô tả |
| `dialog_discard_listing_title` | Discard this listing? | Bỏ niêm yết này? |
| `dialog_discard_listing_message` | What you've entered won't be saved. | Những gì bạn đã nhập sẽ không được lưu. |
| `dialog_discard_changes_title` | Discard changes? | Bỏ thay đổi? |
| `dialog_discard_changes_message` | Your changes to "%1$s" won't be saved. | Thay đổi của bạn cho "%1$s" sẽ không được lưu. |
| `action_keep_editing` | Keep editing | Tiếp tục sửa |
| `action_discard` | Discard | Bỏ |
| `action_save_changes` | Save changes | Lưu thay đổi |
| `label_photo` | Photo | Ảnh |
| `label_photo_locked` | The photo can't be changed here. | Không thể đổi ảnh ở đây. |
| `action_view_requests` | View requests | Xem yêu cầu |
| `listing_quantity_reserved` | %1$d %2$s reserved | Đã đặt %1$d %2$s |
| `listing_reserved_info` | An NGO has reserved this. Approve it and agree a pickup time in Requests. | Một NGO đã đặt phần này. Bạn duyệt và hẹn giờ lấy trong Yêu cầu. |
| `cd_edit_named` | Edit %1$s | Sửa %1$s |
| `n_listings_selected` (plurals) | one: %d listing selected · other: %d listings selected | other: Đã chọn %d niêm yết |
| `cd_select_all` | Select all | Chọn tất cả |
| `cd_clear_selection` | Clear selection | Bỏ chọn tất cả |
| `action_select` | Select | Chọn |
| `bulk_delete_title` (plurals) | one: Delete %d listing? · other: Delete %d listings? | other: Xóa %d niêm yết? |
| `msg_cannot_undo` | This can't be undone. | Không thể hoàn tác. |
| `bulk_archive_title` (plurals) | one: Archive %d listing? · other: Archive %d listings? | other: Lưu trữ %d niêm yết? |
| `bulk_archive_message` | They'll be hidden from NGOs until you restore them. | NGO sẽ không thấy các niêm yết này cho đến khi bạn khôi phục. |
| `bulk_restore_title` (plurals) | one: Restore %d listing? · other: Restore %d listings? | other: Khôi phục %d niêm yết? |
| `bulk_restore_message` | NGOs will see them again. | NGO sẽ thấy lại các niêm yết này. |
| `empty_no_available_listings` | No available listings | Không có niêm yết nào đang có sẵn |
| `empty_no_reserved_listings` | Nothing is reserved right now | Hiện chưa có niêm yết nào được đặt |
| `empty_no_expired_listings` | No expired listings | Không có niêm yết nào hết hạn |
| `empty_no_archived_listings` | No archived listings | Không có niêm yết nào được lưu trữ |
| `action_show_all_listings` | Show all listings | Xem tất cả niêm yết |
| `action_clear_search_filters` | Clear search and filters | Xóa tìm kiếm và bộ lọc |

A message with one item uses the `one` form; "Archive %d listing?" reads naturally for one.

Changed text:

| Key | en | vi |
|---|---|---|
| `nav_listings` | (unchanged) | Niêm yết |
| `action_create_listing` | Create listing | Tạo niêm yết |
| `btn_create_listing` | Create listing | (unchanged) |
| `cd_preview` | Preview listing | Xem trước niêm yết |
| `label_title` | Title | Tiêu đề |
| `label_expiry_date` | Expiry date | Ngày hết hạn |
| `label_title_placeholder` | e.g. Fresh bread assortment | (unchanged) |
| `hint_quantity_number` | e.g. 10 | Ví dụ: 10 |
| `label_notes_placeholder` | Condition, storage tips or anything else | Tình trạng, cách bảo quản hoặc lưu ý khác |
| `label_add_photo` | Add a photo | (unchanged) |
| `snack_listing_created` | Listing posted | Đã đăng niêm yết |
| `snack_listing_updated` | Listing updated | Đã cập nhật niêm yết |
| `snack_listing_deleted` | (unchanged) | Đã xóa niêm yết |

Remove, after a search confirms nothing else uses each one: `action_edit_qty`, `label_edit_quantity`,
`label_current_qty`, `label_new_quantity`, `error_invalid_number`, `error_must_be_positive`, `error_same_as_current`,
`label_request_count_short`, `cd_edit`, `label_ai_food_analysis`, `action_take_photo`, `label_ai_analyze_hint`,
`label_stat_confidence`, `label_stat_quality`, `label_stat_freshness`, `action_enter_manually`, `action_apply_ai`,
`snack_ai_detected`, `snack_ai_applied`, `snack_analysis_failed`, `label_pickup_hours_from_profile`,
`label_pickup_hours_not_set`, `bulk_delete`. `delete_account_confirm` stays for account deletion, and
`action_apply_filters` stays for the other filter sheets.

### Findings map

| Finding | Fixed by |
|---|---|
| 10 Red category chip | The grey `CategoryBadge`, everywhere it's used |
| 11 Bare listing preview | The preview: the Browse card with the grocery's name, placeholders for blanks, the full text, and a Create that never does nothing |
| 18 Inconsistent dates (Create's photo analysis) | AI's expiry goes into the date field, which shows the app language's own form; the raw "2026-11-17" line goes |
| 21 "Edit Qty" | The row pencil is named "Edit <title>" and shows only on available listings; the unused quantity dialog goes |

The shared pieces also cover part of finding 2, which stays open otherwise: the "… selected" count on My listings,
and the English category on inventory cards and inventory detail.

## Verification

What to check. As with the earlier sections, the user runs the build, `spotlessCheck`, `lint` and the device checks,
and captures the after set.

- **Build and lint.** From `Mobile/`, `./gradlew assembleDebug spotlessCheck lint`, with no new lint warnings. A search
  of the four screens and the components named under *Shared pieces* finds no `.dp` literals, `Color(` /
  `Color.White`, or `alpha =` with a number.
- **Visual matrix.** The 720×1280 Android 16 emulator, in dark-en, light-en and light-vi:
  - My listings: All with every section, each chip, selecting, each bulk dialog, the empty states, the filter sheet
  - Create: empty, analysing, AI filled, AI asking, AI failed, problems after Create, the discard dialog
  - Preview: complete and with blanks, with and without a photo
  - Edit: filled, problems after Save, the discard dialog, a failed load
  - Details (grocery): available, archived, expired, reserved, completed

  At font scale 1.3 and 2.0 in both languages, nothing clips, overlaps or truncates.
- **Posting.**
  - A full post: Create once, land on My listings with "Listing posted", the listing in its section.
  - Tap Create twice quickly: one listing.
  - Create with blanks, from the form and from the preview: the fields are marked, the form scrolls to the first.
  - Pick a photo, then type while it's analysed; pick a photo on an empty form; Undo; Keep mine; Use AI details;
    Retry after a failure (airplane mode during analysis).
  - After AI fills the form: Remove photo keeps the values and marks; Change photo refills an untouched form and
    asks once a field has been changed.
  - The category must be chosen. A past expiry date is refused.
  - Change the pickup hours through the form's link and come back: the form and the preview show the new hours.
  - Post while My listings was left on Archived with a search: it lands on All, cleared, with the new listing.
- **Editing.** Save with changes, Save with a blank field, Save with a past date, Back with and without changes.
  Edit isn't offered on an archived listing.
- **Details.** Archive, Restore and Delete from the bar; Delete lands back where details was opened from, with
  "Listing deleted". View requests opens Requests.
- **My listings.** More than 20 listings all appear. A long-press on All jumps to the row's chip with it selected.
- **TalkBack.** The names under *Accessibility*, the dropdowns, the rows while selecting, and each heading.
- **Navigation.** The paths under *Anti-goals*.
- **Live data.** Every post pushes a notification to every NGO, and every bulk action changes real rows. Use the test
  grocery, and delete what the checks post.

## Design system update

The theme mirrors the design system, so the artifact (`https://claude.ai/artifact/W5MSxyo1uFx8jmaEF2iCuS`) gets these
changes, published only once the user OKs it:

- **`tokens.json`:** `listing-thumbnail`; the `category-*` colours and `category-tint` go if the app stops using them.
- **`StatusBadge` README:** the category badge is neutral (`surface-variant` with `on-surface`), shared by listings and
  inventory.
- **`ListingCard` README:** the grey chip, and the preview's placeholders.
- **`FilterChips` README:** My listings' sections.
- **`TextField` README:** the dropdown field, and AI marks on a field's label.
- **New page:** `ListingRow`.
- **`README.md`:**
  - *Colour, Categories:* categories are no longer coloured on badges.
  - *Spacing and layout, Lists:* grocery listings no longer have a floating create button; they're grouped by urgency.
  - *Voice:* "Listing posted" and "Listing updated" replace the "…successfully!" snackbars.

## Docs

- **`CLAUDE.md`:** the dropdown field, the shared listing form body, the confirmation hand-off, the grey category
  chip, and Edit's inset kind under *System bars*.
- **`TODO.md`:**
  - the snackbar entry no longer lists `CreateListingScreen`, `EditListingScreen` and `MyListingsScreen`
  - new: units stored as English text
  - new: My listings is capped at 100
  - new: listing view and request counts
  - new: check whether tab switches stack up instead of saving and restoring each tab

## Left to the builder

- The APIs of `DropdownField`, the form body, `ListingRow`, and the selection circle's name.
- The confirmation hand-off's mechanism.
- How the card gets its placeholders and an avatar without a click.
- How the form scrolls to the first wrong field.
- How "untouched" and "unsaved changes" are worked out, and how Undo remembers the earlier values.
- Where `ListingRow` lives (`presentation/components` or the grocery package).
- Exact string key names, as long as both files match.
- Names of any extra tokens.

## Calls I made

These weren't discussed with the user, or only in passing. Check them while reading.

1. **"Right" wins over "fast"** when they conflict, because posts reach every NGO at once.
2. **The analysis no longer locks the form**, and Create works while it runs; a post made mid-analysis just has no
   AI marks.
3. **Quality and freshness stay**, as one line under the AI message, because they help the grocery judge the
   result. They aren't posted.
4. **AI's expiry always carries "Check it against the label"**, because it may be an estimate rather than the
   printed date.
5. **The photo block has Remove photo**, which the mockups left out.
6. **Edit's photo line says "here"**, because the server would accept a new photo; the app just can't send one.
7. **Expired-but-still-available listings sit in Expiring soon**, where their "Expired" line in `error` gets seen,
   until the nightly job moves them.
8. **A Completed section** exists for completeness; cart pickups delete their reserved listings, so it's usually
   empty.
9. **Empty states differ by chip**, each with one way out.
10. **Bulk Delete is filled `error`**, while details' Delete is outlined with an `error` label: the bulk bar has no
    other filled action, and the design system keeps filled `error` for a destructive primary.
11. **Category chips use `onSurface` text**, not the inventory chip's `onSurfaceVariant` at 70%, because that misses
    4.5:1 in dark.
12. **The unused category colours are removed**, and the design system drops them.
13. **Vietnamese "Tạo danh mục" becomes "Tạo niêm yết"** on the dashboard card too, since "danh mục" means category.
14. **Verification stays with the user**, as for the earlier sections.

From the builder check:

15. **Remove photo keeps AI's values and marks**, and Change photo refills only an untouched form. The screen keeps
    its own copy of the suggestion to do this.
16. **The form checks fields itself** for "while still wrong", with one shared copy of the ViewModels' rules, rather
    than a ViewModel change.
17. **After a post, My listings selects All and clears search and filters**, so "Listing posted" sits beside the new
    listing.
18. **The ViewModels keep watching the profile** (a sixth exception), so changed pickup hours show at once.
