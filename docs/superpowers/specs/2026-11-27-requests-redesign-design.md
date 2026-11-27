# Requests redesign

**Date:** 2026-11-27 · **Branch:** `ui/requests` · **Status:** approved 2026-11-27

Covers the screens around a pickup request in the Android app (`Mobile/`):

- the grocery's Requests list and the NGO's My requests, with their filter sheets
- request details, as the grocery, the NGO and the admin see it, in all six statuses
- the rating dialog
- the NGO's report form (a dispute, on the server)

Before screenshots are in `D:\ClearChain-screens\before`: `2-grocery` (08–09), `3-ngo` (12–13), `4-shared` (01–04, 15)
and `5-admin` (08) for the admin's view. The approved mockups are in `2026-11-27-requests-redesign/` next to this
file. They open in a plain browser (they load Google Fonts and Material Icons):

- `details.html`: option A was chosen, with the unified headlines (see *The status text*)
- `lists.html`: option A was chosen
- `after-pickup.html`: option A was chosen for the report form; the rating, sent-report and admin phones were
  approved as shown

Where a mockup and this document differ, this document wins. The known differences:

- The option B phones in each file keep the old wording. B was never chosen.
- `details.html` writes the status card's second line as "Pickup Nov 12, 2026 at 08:00"; it's "Pickup on Nov 12,
  2026 at 08:00", the same string the list cards use.
- `details.html` titles the Vietnamese rating card "Đánh giá lần nhận hàng này"; it's "Đánh giá lần nhận hàng", the
  translation of "Rate your pickup" in `after-pickup.html`.
- `after-pickup.html` shows the admin's sections only down to the dispute. The full order is under *Section order*.

## Intent

ClearChain moves food from a grocery to an NGO through a pickup request. These screens are where each side does its
part of that: the grocery approves and prepares, the NGO collects and confirms, and the admin settles disputes. The
user didn't state goals in their own words; the goals below were proposed during the brainstorm and accepted as
written.

Today each screen gets in the way somewhere:

- **The wrong words.** The status card says "Your request is completed." to the grocery and the admin, whose
  request it isn't (finding 5). Its second line shows the pickup date as "Approved on…" and the request date as
  "Cancelled on…", because the API keeps no approve, cancel or reject time.
- **The wrong time.** Times from the server are UTC, and the app shows them as if they were local, so outside UTC
  every request time is off by the phone's offset. Found by reading the code; not yet seen on a device, because the
  emulator runs in UTC.
- **The wrong language.** Every ViewModel message follows the phone's language rather than the one chosen in
  Settings (finding 6), and the item count says "2 items" in Vietnamese too (finding 2). The NGO reads "Report an
  issue", "File a Dispute" and "Submit Dispute" for one flow, and Vietnamese mixes "khiếu nại", "sự cố" and "tranh
  chấp" (finding 22).
- **Hard to act.** On request details the actions sit below the address card, so they need a scroll. The NGO's
  Cancel request there doesn't ask first. The lists are one long list newest first, so an approved request from
  last week sinks below newer requests that have already ended.
- **Alarming history.** Every finished request shows a red expiry date, and a completed one says "Expired".
- **Cramped forms.** The report form is a dialog that fills a 720×1280 screen, its description field sits under the
  keyboard, and Send stays greyed out without saying what's missing. The rating dialog opens by itself on the first
  visit after a pickup.

This work fixes findings 2, 5, 6 and 22 from `D:\ClearChain-screens\before\README.md`, finding 18's leftovers on
these screens, the *Snackbars hold up the next event* entry in `TODO.md` for the three screens here, and the
*Dispute reason labels* entry under *Minor* in `TODO.md`.

## Goals

- **Grocery: act without hunting.** The list shows first what's waiting on the grocery (Pending to approve,
  Approved to prepare), and the grocery can act from the card. On request details the next action stays in a
  bottom bar.
- **NGO: know what to do next, and when and where.** Cards lead with the pickup time and place. Confirm pickup is
  always in reach. After a pickup, rating it and reporting a problem are easy to find, but nothing pops up unasked.
- **Admin: a neutral view.** Both parties, the dispute and the rating, in wording that doesn't say "your request".
- **History stays calm.** Finished requests show no orange or red expiry dates.
- **One language at a time.** Every message comes out in the language chosen in Settings, and disputes use one term
  per language.
- **Work everywhere:** light and dark, English and Vietnamese (Vietnamese runs about 30% longer), a 720×1280
  (360×640dp) screen, and font scales up to 200%.
- **Screen-reader labels say what each control does.**

## Non-goals

- **Units.** Units stay as stored, in English ("5 pieces" on Vietnamese screens). `TODO.md` already has the entry.
- **When a request was approved, cancelled or rejected.** The API stores only `RequestedAt`, `MarkedReadyAt`,
  `MarkedPickedUpAt` and `ConfirmedReceivedAt`, and sends the last two. Showing more needs new columns. The screens
  show only dates the app has (see *The status text*).
- **Why a request was cancelled.** The server keeps `CancellationReason` but doesn't send it.
- **Other request lists.** The admin's History list (`TransactionsScreen`) and the dashboards' pickup lists keep
  their look. The time zone fix and the 24-hour change still reach them, and every other screen that shows a time,
  because they share `DateTimeUtils`.
- **The confirm-pickup steps.** `PickupChecklistDialog` and `PhotoPickerDialog` stay as they are; only what opens
  them moves.
- **The chat.** It stays a bottom sheet with today's content. Only its opener moves, and its literals become tokens.
- **Server text.** Errors and push notifications from the API stay in English.
- **New filters.** The filter sheets only line up with My listings' sheet (see *Filter sheets*).
- **The design system's known contrast shortfalls** (12sp `primary` text, `outline-variant` borders,
  `expiry-soon`). This work adds no new instance where an alternative exists.

## Anti-goals

The work fails, even if it looks right, if any of these happen:

- **An action is offered that the server will refuse.** Cancel request shows only on the NGO's Pending requests,
  Approve and Reject only on the grocery's Pending ones, Mark as ready only on the grocery's Approved ones, and
  Confirm pickup only on the NGO's Ready ones.
- **Reject or Cancel request happens without asking**, on a card or on details.
- **A rating or a report is sent twice** from one press, a double tap or a tap during the send.
- **A report's text or photo is lost** on a failed send or a rotation.
- **A headline or date line claims a date the app doesn't have**, or shows a time in UTC instead of the phone's
  time zone.
- **A card and its details disagree** about the status, the headline or the date.
- **Text clips or truncates**, in Vietnamese or at 200%, apart from the one-line item names on list cards.
- **dp, colour or alpha literals reappear** in the changed components and lines.
- **Navigation breaks.** Watch:
  - Requests (either role) → details → Back, with the list's sections, chip and scroll intact
  - the deep link `clearchain://request/{requestId}` from a notification, and Back from there
  - the dashboards' pickup cards → details
  - My listings' "View requests" → the Requests tab
  - details → the other party's profile → Back
  - details → Report an issue → Back (with and without input) → details at the same scroll position

## Constraints

- **UI only, with these exceptions:**
  - **Finding 6, for the whole app.** `ClearChainApplication` resolves resources in the language stored in Settings,
    and keeps doing so after the language changes at runtime, without a process restart. Every ViewModel's
    `context.getString(…)` through `@ApplicationContext`, and the receipt PDF (`PickupReceiptPdf`), then come out in
    the app's language. The mechanism is the builder's call. One way: override `getResources()` in
    `ClearChainApplication` to return a `createConfigurationContext(…)` copy for the stored language, cached per
    language, reading the same `SettingsStore.SYNC_PREFS` key that `MainActivity.attachBaseContext` reads.
  - **`RequestDetailViewModel`:**
    - **Messages load only for the two parties.** `loadRequest` calls `loadMessages` for every viewer, but
      `MessagesController` refuses anyone who isn't the request's NGO or grocery. So every admin visit fails it and
      shows "Some details couldn't be loaded." (the snackbar in finding 6's screenshot). Skip the load unless the
      viewer is the request's NGO or grocery.
    - **The fallback "Action failed"** in `runAction` becomes a string resource (finding 2).
    - **The automatic rating dialog goes:** `showAutoRatingSheet`, `dismissAutoRatingSheet`, `autoSheetShownFor` and
      the `request_detail_prefs` "seen_complete_…" flag. The stars on the screen replace it.
    - **It moves** into `RequestDetailViewModel.kt`, with its state in `RequestDetailState.kt`, in the same package.
      The move itself changes nothing.
  - **`DateTimeUtils`:**
    - **The phone's time zone.** The server sends times as UTC instants (`RequestedAt.ToString("o")`, so
      `2026-11-10T12:31:00Z`), but `formatDate`, `formatTime`, `formatDateTime` and `getTimeAgo` drop the "Z" and
      read the wall time as phone-local. A phone in Vietnam (UTC+7) shows a 19:31 request as "12:31", and near
      midnight the date moves too. They read the offset and show the instant in the phone's time zone. Plain dates
      (`pickupDate`, expiry dates, `yyyy-MM-dd`) have no time zone and stay as they are. This reaches every screen
      that shows a server time.
    - **24-hour time.** `formatTime` and `formatDateTime` show "19:31", as the design system asks.
  - **`NavGraph`** gives `RequestDetail` `SystemBarInsets.StatusBar`, since the screen gains a `BottomActionBar`.

  Every other ViewModel, `*State`, `*Event`, use case, API call and DTO stays as it is. New controls send existing
  events or call existing ViewModel functions.
- **Tokens.** Use `ui/theme` and `presentation/components`.
  - The request screens' composables (both lists, request details and everything in `shared/requestdetail/`,
    `RequestCard`) contain no dp, colour or alpha literals when done.
  - In other files, the lines this work changes follow the same rule.
  - A missing token goes in `Dimens.kt`, `Spacing.kt`, `Shape.kt`, `Color.kt` or `Alpha.kt`, with KDoc naming its
    design-system token. See *Tokens* for the ones expected.
- **Strings.** Every new or changed string goes in both `res/values/strings.xml` and `res/values-vi/strings.xml`.
  Counts use `<plurals>`. Keys that become unused are removed, after a search confirms nothing else uses them. New
  and changed text is in sentence case. In Vietnamese the request flow says "chấp nhận" for approve (see *Wording*).
- **No automated tests**, and `DATABASE_URL` is the live Supabase database. Approving, rejecting, rating and
  reporting write real rows and push real notifications to the other party.

## Approaches

Three ways to build this were considered:

1. **Split the file, then rebuild piece by piece (chosen).** `RequestDetailScreen.kt` is 1,800 lines holding the
   ViewModel, its state, the screen and four dialogs. The first commit moves the ViewModel and state into their own
   files unchanged, as every other feature folder is laid out. Each new piece then becomes its own composable in
   `shared/requestdetail/`, one commit each, checkable on a device. `RequestCard` is rewritten in place and the
   lists gain sections the way My listings has them.
2. **Edit in place.** The same result inside today's file. Smaller diffs, but every change lands in one file that
   keeps mixing the ViewModel, the screen and the dialogs.
3. **New screens beside the old ones, switched at the end.** Two copies for a while, with no switch to choose
   between them. Dropped.

The user chose 1.

## Design

### The status text

One function gives a request's headline and the line under it, for a viewer who is the request's grocery, its NGO
or an admin. Request details' status card and the list cards both use it, so they can't disagree. A natural home
is `presentation/components/RequestStatusText.kt`.

**The headline** follows one of two rules:

- **While someone still has to act:** "Waiting for {who} to {step} it", with "you" when it's the viewer's turn.
- **Once it's finished:** the outcome, plus "by {party}" when the other party caused it. Cancelled never names
  anyone, because the stale-request job and a closed account also cancel.

| Status | NGO | Grocery | Admin |
|---|---|---|---|
| Pending | Waiting for Walmart to approve it | Waiting for you to approve it | Waiting for Walmart to approve it |
| Approved | Waiting for Walmart to prepare it | Waiting for you to prepare it | Waiting for Walmart to prepare it |
| Ready | Waiting for you to pick it up | Waiting for AmericanRedCross to pick it up | Waiting for AmericanRedCross to pick it up |
| Completed | Picked up | Picked up by AmericanRedCross | Picked up by AmericanRedCross |
| Cancelled | Cancelled | Cancelled | Cancelled |
| Rejected | Rejected by Walmart | Rejected | Rejected by Walmart |

In Vietnamese: "Đang chờ Walmart chấp nhận", "Đang chờ bạn chấp nhận", "Đang chờ Walmart chuẩn bị", "Đang chờ bạn
chuẩn bị", "Đang chờ bạn đến nhận", "Đang chờ AmericanRedCross đến nhận", "Đã nhận hàng", "AmericanRedCross đã
nhận hàng", "Đã hủy", "Đã từ chối", "Walmart đã từ chối".

**The line under it** shows the one date the app has:

| Status | Line | Source |
|---|---|---|
| Pending | Requested Nov 10, 2026 at 19:31 | `createdAt` |
| Approved, Ready | Pickup on Nov 12, 2026 at 08:00 | `pickupDate`, `pickupTime` (`label_pickup_on_at`) |
| Completed | Picked up Nov 12, 2026 at 08:14 | `confirmedReceivedAt`, else `markedPickedUpAt`; with neither, the Approved line |
| Cancelled, Rejected | Requested Nov 10, 2026 | `createdAt`, date only |

Dates go through `DateTimeUtils.formatDate` and times through `formatTime`, now 24-hour. The six "Your request is…"
strings and `label_approved_on`, `label_ready_pickup_by`, `label_cancelled_on`, `label_rejected_on`,
`label_requested_on_at` and `label_completed_on_at` are removed once nothing uses them.

### Request details

**Title row.** `ScreenTitleRow("Request details")` with up to one action icon (`ClearChainActionIconButton`):

- **Messages**, while the viewer is a party and the request is active (today's `isChatVisible`). It's named
  "Messages with {other party}" and opens today's chat sheet, loading the messages as the FAB does now.
- **Share receipt**, on a completed request whose viewer is a party. It spins while the PDF is built (`loading`)
  and opens the share sheet, as today. It's named "Share receipt", because it shares rather than downloads.

The floating chat button goes. `FabScaffold` is deleted if nothing else uses it.

**Scaffold.** As `BottomActionBar`'s KDoc says: `SystemBarInsets.StatusBar` on the route, and
`Scaffold(contentWindowInsets = KeyboardOrNavigationBar, …)` with the bar in `bottomBar`.

**Section order.**

| Viewer | Active (Pending, Approved, Ready) | Completed | Cancelled, Rejected |
|---|---|---|---|
| NGO | Status, Pickup, Items | Status, Rating, Items, Pickup, Report, Proof photo | Status, Items, Pickup |
| Grocery | Status, Pickup, Items | Status, Rating from NGO, Items, Pickup, Proof photo | Status, Items, Pickup |
| Admin | Status, Parties, Dispute, Items, Pickup | Status, Parties, Dispute, Rating from NGO, Items, Pickup, Proof photo | Status, Parties, Dispute, Items, Pickup |

The admin's Dispute and Rating from NGO show only when they exist. When `listingDescription` is set (requests made
before carts), a "Description" card follows Items. The "Request Information" and "About Us" cards go; their content
moves into Pickup and Items.

**Status card.** A section card with no title:

- **The headline** in `titleMedium` SemiBold, wrapping, then the line under it in `bodySmall` `onSurfaceVariant`.
- **The steps.** Four steps for every status except Cancelled and Rejected: Requested, Approved, Ready, Picked up
  (Đã gửi, Đã chấp nhận, Sẵn sàng, Đã nhận).
  - A reached step is a `primary` disc with its icon in `onPrimary`. A step not yet reached is an outlined disc
    with an `onSurfaceVariant` icon. The line between two reached steps is `primary`, otherwise `outlineVariant`.
  - The current step's label is bold.
  - Labels wrap under their discs at large text, and the discs stay in a line.
  - The four steps are read as one: "Step 3 of 4: Ready".
- **Cancelled and Rejected** show no steps. A small disc in the status-rejected pair (Cancel or Block icon) sits
  before the headline instead.

**Pickup card**, titled "Pickup":

- **The other party**, except for an admin. An avatar (`AvatarImage`), the name in `titleSmall`, the role under it
  ("NGO", "Grocery store") and a chevron. The whole row opens their public profile and is named "Open Walmart's
  profile".
- A divider, then the rows, each wrapping:
  - **When:** "Nov 12, 2026 at 08:00".
  - **Where, for the NGO only**, from the grocery's profile: the address in `primary` (it opens directions,
    `action_get_directions`), "0.3 km away" from `request.distanceKm`, and the phone in `primary` (it dials and is
    named "Call Walmart"). Rows with no data are left out. If the profile failed to load, these rows are absent and
    the partial-failure snackbar says so, as today.
  - **Handling notes:** refrigeration, fragile, heavy and the free-text note, joined with " · ".

**Parties card, for the admin**, titled "Parties". The two `PartyContactRow`s from today, NGO first, with their mail
and call buttons.

**Items card**, titled "Requested items", with the count at its end from `n_items` ("2 items", "2 mặt hàng"):

- **Each row:** a 48dp thumbnail, the title (up to two lines), the expiry row and the quantity chip ("2 kg",
  `primaryContainer`). A divider separates rows.
- **The expiry row** on an active request uses `ExpiryDetailRow`'s colours. On a finished request it's
  `onSurfaceVariant`.
- **A request made before carts** (no `items`) gets one row from the request's own `listingTitle`,
  `requestedQuantity`, `listingUnit` and `listingExpiryDate`, with the photo placeholder.

**Bottom bar**, by viewer and status:

| Viewer | Pending | Approved | Ready | Finished |
|---|---|---|---|---|
| Grocery | Reject (outlined, `error`) and Approve, in an `EqualOrStackedRow` | Mark as ready | none | none |
| NGO | Cancel request (outlined, `error`) | none | Confirm pickup with photo | none |
| Admin | none | none | none | none |

- **Reject and Cancel request ask first.**
  - Reject keeps today's dialog.
  - Cancel request on details gets the same dialog the card uses (`dialog_cancel_title`, `dialog_cancel_message`).
    Today it cancels at once.
  - Each dialog spins until its call settles.
- **Confirm pickup** opens today's checklist, then the photo picker.
- **While a call is in flight**, its button spins, the others are disabled and Back waits, as today.

**Rating, for the NGO that made the request**, once it's completed:

- **Not rated yet** (and the review lookup worked): a card "Rate your pickup" with five star buttons and "Tap a star
  to rate it" under them.
  - Each star is a 48dp touch target with a 32dp outlined icon, named "Rate 4 stars".
  - Tapping one opens the rating dialog with that many stars chosen.
  - The screen remembers the tapped star itself. `openRatingSheet()` doesn't change.
- **Rated:** `ReviewSection` titled "Your rating", as today.
- **Lookup failed:** nothing, as today.

**Rating dialog.** A `ConfirmDialog`:

- **The top:** a star icon and the title "Rate your pickup from Walmart".
- **The stars:** chosen ones filled in `RatingStar`, the others outlined in `outline`. Under them, the word for the
  score (`review_rating_poor` … `review_rating_excellent`).
- **Comments (optional):** a multi-line field with the placeholder "What went well, or what could be better?".
- **The buttons:** Cancel and Send.
  - Send is enabled once a star is chosen, which it always is on opening.
  - Send spins while sending, and the dialog can't be dismissed until the call settles.
  - On success the card becomes "Your rating" and the snackbar says `snack_review_submitted`.
- **Fit:** the five 48dp stars must fit. Widen the dialog if `ConfirmDialog`'s default width is too narrow.

**Rating from NGO, for the grocery** that received the request: `ReviewSection`, or "Not yet rated for this pickup"
(`NoReviewYet`), as today. **For the admin:** only when the rating exists, as today.

**Report, for the NGO that made the request**, once it's completed and the dispute lookup has answered
(`disputeChecked`):

- **Nothing sent yet:** a card with "Something wrong with this pickup?" and a full-width outlined "Report an issue"
  button (Flag icon), which opens the report form.
- **Sent:** the dispute card titled "Your report", with its status badge (Open, Resolved, Dismissed), the reason,
  the description, the admin's resolution note when there is one, and the photo.

**Report form.** It replaces the details on the same screen while `showDisputeSheet` is true, the way Create
listing swaps in its preview (`BackHandler`, no new route):

- **Title row:** "Report an issue", with Back.
- **Content, scrolling as one column:**
  - an intro line: "Tell us what went wrong with your pickup from Walmart. An admin will review your report."
  - a card "What went wrong?" with the six `NgoDisputeReason`s as radio rows. Each whole row is selectable
    (`Role.RadioButton`, at least `MinTouchTarget` tall) inside a `selectableGroup()`, and `RadioButton(onClick =
    null)`.
  - a card "Description" with a required multi-line `ClearChainTextField` (3 to 6 lines).
  - a card "Photo evidence" (optional). "Add photo" opens the photo picker. Once a photo is picked, it shows as a
    72dp thumbnail with a remove button ("Remove photo") and a "Change photo" link.
- **Bar:** "Send report" (filled, Send icon), always enabled, spinning while `isSubmittingDispute`. A press with
  problems:
  - marks the fields ("Choose what went wrong", "Describe what happened")
  - shows `FixFieldsLine` above the button ("Fix 1 field to send your report")
  - scrolls to the first marked field, as the listing form does
- **Back**, from the title row or the system, while not sending: with any input it asks "Discard this report?"
  (Discard, destructive / Keep editing); without input it closes. While sending, Back waits.
- **What survives:** the reason, description and photo survive a rotation (`rememberSaveable`) and a failed send.
  On success the ViewModel closes the form and the snackbar says "Report sent…". The details come back at the
  scroll position they had, so hoist their `ScrollState`.
- **The bar rides above the keyboard**, so Send stays in reach while typing.

**Admin's dispute card**, titled "Dispute" (singular; a request has at most one):

- **Content:** the status badge, then Reason, NGO's statement, Grocery's statement, Resolution note and the photo,
  each when present.
- **While open:** a "Resolve dispute" button (Gavel icon) opens `ResolveDisputeDialog`:
  - its outcome rows become selectable radio rows like the report form's
  - an empty resolution note is marked on the field when Mark resolved is pressed, rather than by a snackbar behind
    the dialog. The ViewModel's own check stays as a guard.
  - its confirm button keeps "Mark resolved".

**Proof photo.** The card "Proof photo" with today's zoomable photo, built from tokens.

**Chat sheet.** Today's content. The send button becomes a `MinTouchTarget` button whose icon is `onPrimary` (today
it's white, which fails on dark theme's light `primary`), and its literals become tokens.

**Snackbars** go through `launchSnackbar` (`TODO.md`, *Snackbars hold up the next event*).

### Request lists

Both lists keep their header: search, export, the filter button, status chips, then the count and the sort. The
filter button is named like My listings' ("Open filters", "Open filters, 2 active"), and its badge is hidden from
screen readers.

**Sections.** The screen groups `filteredRequests` into sections, keeping their order within each, so the chosen
sort still applies inside every section. An empty section isn't shown. A status chip narrows the list as today, so
"Pending" alone shows one section.

| List | Section (English / Vietnamese) | Statuses | Icon, tint |
|---|---|---|---|
| Grocery | Needs your action / Cần bạn xử lý | Pending, Approved | PendingActions, `StatusColors.Pending` |
| Grocery | Waiting for pickup / Đang chờ lấy hàng | Ready | HourglassTop, `StatusColors.Ready` |
| Grocery | Finished / Đã kết thúc | Completed, Cancelled, Rejected | History, `onSurfaceVariant` |
| NGO | Ready to pick up / Sẵn sàng để nhận | Ready | Inventory2, `StatusColors.Ready` |
| NGO | Waiting for the grocery / Đang chờ cửa hàng | Pending, Approved | HourglassTop, `StatusColors.Pending` |
| NGO | Finished / Đã kết thúc | Completed, Cancelled, Rejected | History, `onSurfaceVariant` |

A heading looks like My listings' (icon, bold label, count) and is read as one heading: "Needs your action, 2
requests". My listings' private `SectionHeading` moves to `presentation/components` so both use it. Its Reserved
"View requests" link stays an optional trailing action, and My listings looks and reads the same.

**The card** (`RequestCard`, rewritten; the unused `ADMIN` mode goes):

- **Head:** a 38dp avatar, the other party's name (`titleMedium` Bold, up to two lines) and the status badge.
- **The food:** a divider, up to five 44dp thumbnails (a sixth tile says "+N"), then the item names on one line,
  ellipsized: "Chicken sausages, Ripe bananas". The thumbnails are hidden from screen readers, since the line names
  the food. A request made before carts shows its `listingTitle` with no thumbnails.
- **For the NGO:** the grocery's town and distance row, as today.
- **An active request:** "Pickup on Nov 12, 2026 at 08:00", then the expiry row (`ExpiryDetailRow`), then the
  handling notes. "Submitted on" goes; the Newest and Oldest sorts still use it.
- **A finished request:** one row with its line from *The status text* ("Picked up Nov 12, 2026 at 08:14",
  "Requested Nov 10, 2026"), with a TaskAlt or Send icon. No expiry, no notes.
- **The waiting line,** when it's the other side's turn: an hourglass and the headline ("Waiting for Kroger to
  approve it") in `onSurfaceVariant` SemiBold, the same for both roles. It replaces today's `primaryContainer` and
  `secondaryContainer` strips.
- **Actions:**

  | Viewer | Pending | Approved | Ready |
  |---|---|---|---|
  | Grocery | Reject and Approve in an `EqualOrStackedRow`; Reject asks first | Mark as ready | waiting line |
  | NGO | waiting line, then Cancel request (asks first) | waiting line | Confirm pickup with photo |

- **Opening it.** The whole card opens request details through `ClearChainCard(onClick = …)`, named "Open request
  details". The clickable modifier and the NGO's extra `Card` wrapper go.

**The NGO's upload error.** Today, when a confirm-pickup upload fails, the top of My requests shows only Close and
Retry, with no text. It becomes an `errorContainer` card holding `uploadError`'s text and the two buttons. Retry
shows while attempts remain, as today.

**Filter sheets** line up with My listings' sheet:

- the title row is a `FlowRow` (title, then Clear all), so it wraps in Vietnamese
- the category section is "Category" in both (the grocery's says "Listing category" today)
- the apply button says "Show 4 requests" (a new plural over the filtered count) instead of "Apply Filters"

### Wording

Decided with the user, beyond the tables above:

- **The NGO reports an issue; the admin resolves a dispute.** On the NGO's side:

  | Where | English | Vietnamese |
  |---|---|---|
  | Card button, form title | Report an issue | Báo cáo sự cố |
  | Submit | Send report | Gửi báo cáo |
  | Success snackbar | Report sent. An admin will review it within 24 hours. | Đã gửi báo cáo. Quản trị viên sẽ xem xét trong 24 giờ. |
  | Failure snackbar | Couldn't send your report. Try again. | Không gửi được báo cáo. Hãy thử lại. |
  | Sent card | Your report | Báo cáo của bạn |

  The admin's screens keep "dispute" and "tranh chấp", and the admin's card title becomes the singular "Dispute".
  `action_file_dispute` ("File a Dispute", "Gửi khiếu nại") goes.
- **Sentence case, one string each:** "Mark as ready"; "Confirm pickup with photo" replaces both
  `confirm_pickup_photo` and `action_confirm_pickup_photo`.
- **Vietnamese "chấp nhận" for approving a request,** as the button and the chip already say:
  - `dialog_approve_title` → "Chấp nhận yêu cầu?"
  - `snack_request_approved` → "Đã chấp nhận yêu cầu"
  - `snack_your_request_approved` → "Yêu cầu của bạn đã được chấp nhận!"
  - `listing_reserved_info` → "… Bạn chấp nhận và hẹn giờ lấy trong Yêu cầu."

  "Duyệt" stays for an admin approving an organization.
- **Finding 2:** the item count uses `n_items`. "Action failed" becomes a string ("Something went wrong. Try
  again." / "Đã xảy ra lỗi. Hãy thử lại.").
- **The admin's button:** "Resolve dispute" (today "Mark resolved", which stays the dialog's confirm label).

The Vietnamese for the other new strings (step labels, section names, the rating and report text, accessibility
labels) is the builder's to write, using these terms. Proposals: "Đánh giá lần nhận hàng", "Chạm vào một ngôi sao
để đánh giá", "Đánh giá lần nhận hàng từ %1$s", "Đánh giá %1$d sao", "Lấy hàng", "Các bên", "Tin nhắn với %1$s",
"Chia sẻ biên lai", "Bỏ báo cáo này?".

### Tokens

Expected additions (names are the builder's; reuse an existing token when the value and meaning match):

- **`Color.kt`:**
  - `RatingStar`, today's amber (`#FFC107`), the same in both themes. It replaces the literal in `ReviewSection`,
    the rating dialog and `ProfileSummaryCard`. The design system has no token for it yet, so the KDoc says so.
- **`Dimens.kt`:**
  - the step disc (28dp) and its icon (16dp)
  - the rating star icon (32dp; its touch target is `MinTouchTarget`)
  - the card thumbnail (44dp, the design system's RequestCard value) and the card avatar (38dp)
  - the proof photo height (220dp) and the dispute photo height (160dp)
  - the chat list's maximum height (320dp) and a chat bubble's maximum width (280dp)
- **`Shape.kt`:** the chat bubble's corners.
- **Already exists:** `ExpiryColors.Soon` replaces details' `Color(0xFFE65100)`.

### Dispute reason labels

`TODO.md` (*Minor*) asks for one helper for `NgoDisputeReason.fromKey(key)?.let { label } ?: key`, written out in
four places. Add it to `NgoDisputeReason`, use it in the dispute cards, and switch the other three places
(`AdminAnalyticsScreen.kt`, `AdminAnalyticsViewModel.kt`, `AdminDashboardViewModel.kt`) to it. Each is a one-line
change. Then remove the entry.

## Findings map

| Finding | Fixed by |
|---|---|
| 2: untranslated Vietnamese | details' item count (`n_items`), "Action failed". The FAQ and the "… selected" counts on Verify and Inventory belong to other screens. |
| 5: wrong request wording | *The status text* |
| 6: English error over Vietnamese | the app-wide language fix, and admins no longer loading messages |
| 18: inconsistent dates (leftovers here) | no false dates in the status line; 24-hour times |
| 22: mixed dispute terms | *Wording* |
| Not in the README: times shown in UTC | `DateTimeUtils` reads the offset (*Constraints*) |

## Verification

- **Build:** `./gradlew assembleDebug spotlessCheck lint` from `Mobile/`.
- **On a device or emulator at 720×1280**, for each piece, in light and dark, English and Vietnamese, and at 200%
  font scale:
  - **Details:**
    - the grocery: Pending, Approved, Ready, Completed (rated and not), Rejected
    - the NGO: Pending, Approved, Ready, Completed (with and without a rating and a report), Cancelled
    - the admin: a request with an open dispute, and one without
  - **Both lists**, with each chip, each sort and search, and a list with only finished requests.
  - **The rating dialog and the report form**, including:
    - Send with nothing chosen
    - Back with input
    - a rotation with input
    - a failed send (airplane mode)
- **TalkBack:** the steps (one announcement), the stars ("Rate 4 stars"), the party row ("Open Walmart's
  profile"), the radio rows, the title-row icons, section headings, and the cards' "Open request details".
- **The language fix:** switch the language in Settings, then without restarting trigger ViewModel snackbars on
  request details, My listings and Browse, and share a receipt. All come out in the new language.
- **The admin:** opening a request shows no "Some details couldn't be loaded." snackbar.
- **The time zone:**
  - Set the emulator to a zone away from UTC (Asia/Ho_Chi_Minh), create a request and check it shows the local time
    on its card, its details, the grocery's dashboard activity, the inbox and the chat ("just now").
  - Pickup and expiry dates must not move.
- **Real rows.** Every action writes to the live database and notifies the other party. Use the test accounts, and
  don't rate or report a real pickup unless that's intended.

## Documentation

- **`CLAUDE.md`:**
  - the status text helper and its two rules
  - the shared section heading
  - the request card
  - the report form's in-screen swap
  - `RatingStar`
  - under *Strings*: the Application context follows the chosen language, so a ViewModel's `context.getString` is
    translated
  - beside *Dates*: server times are UTC instants, shown in the phone's time zone, in 24-hour time
- **`TODO.md`:**
  - remove `ManageRequestsScreen`, `MyRequestsScreen` and `RequestDetailScreen` from *Snackbars hold up the next
    event*
  - remove the *Dispute reason labels* entry

## Left to the builder

- The mechanism of the app-wide language fix, within *Constraints*.
- The file split inside `shared/requestdetail/` and the composables' names.
- Token and string key names, and the Vietnamese for new strings within *Wording*'s terms.
- Whether `FixFieldsLine` moves from `grocery/listingform` to `presentation/components` now that two forms use it.
