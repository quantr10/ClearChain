# Admin tools redesign

**Date:** 2026-12-07 · **Branch:** `ui/admin` · **Status:** approved 2026-12-07

This redesign covers the admin's two working screens in the Android app (`Mobile/`):

- **Verify** (`presentation/admin/verification/`): the queue of organizations, the verification document, and the
  approve and reject dialogs.
- **History** (`presentation/admin/transactions/`): every pickup request on the platform.

No numbered finding was assigned to this section. The last open part of finding 2 is on Verify, though: the "… selected"
count is still English. This work removes it with the bulk selection (see *Goals*). The findings are in
`D:\ClearChain-screens\before\README.md`.

The before screenshots are in `D:\ClearChain-screens\before\5-admin`, each in `dark-en`, `light-en` and `light-vi`:

- `02-verify-pending-empty`, `03-verify-all`, `04-verify-filters`, `05-verify-document`
- `07-history`
- `08-request-detail`

`08` predates the requests redesign, which already covered the admin's request details and its dispute card. It's in
scope only as the screen History opens. The queue was empty when the screenshots were taken, so no pending card was
captured, and neither were the approve and reject dialogs.

The approved mockups are in `2026-12-07-admin-tools-redesign/`, next to this file:

- `verify-structure.html`: option B was chosen, "Review on its own screen".
- `verify-flow.html`: the queue's empty state, the approve and reject dialogs, and an already-decided organization.
- `history-structure.html`: option A was chosen, "Request cards in sections".

Where a mockup and this document differ, this document wins. The known differences:

- **All wording.** The mockups' wording is a sample. The final strings are in *Strings*.
- **Emails and names.** The mockups' email address, "Fresh Mart" and "Jane Doe" are made up.
- **Colours.** The mockups draw the Open disputes heading's icon in red. It's amber (see *History*).
- **The review screen's sections.** The mockups show a shortened page. The full order is under *The review screen*.

## Intent

The user asked for Verify and History to be redesigned on the design system and the shared components, with the
TODO.md items that touch them. The constraints:

- UI only, unless something needs more, and the design says so where it does.
- Theme tokens and the shared components, with no dp, colour or alpha literals.
- Light and dark, English and Vietnamese (about 30% longer), a 720×1280 screen, and large text.
- Every new string in both languages, with counts as plurals.
- Screen-reader labels that say what each control does.

The admin's job on Verify is a decision: is this a real grocery store or charity, and can it be reached? So Verify
becomes a **queue and a review**. The queue lists organizations in short rows, with what's waiting first. A row opens
a review screen that puts everything the checklist asks about in one place, with Reject and Approve in a bar at the
bottom, the way request details holds its actions. History becomes the platform's **record of requests**, drawn with
the same card as the grocery's and NGO's lists, and grouped so that what an admin might act on comes first.

## Goals

- **Every approval is one organization, looked at.** Approve All skipped the checklist and Reject All sent no reason,
  and neither asked first. Both go, with the long-press selection that led to them. One organization is approved or
  rejected at a time, and every rejection carries a reason, because the reason is all the organization sees about
  what to fix.
- **The admin sees what the checklist asks about.** The checklist keeps its six items unchanged. Today the admin can't
  see the contact person it asks about, because the server doesn't send it. The review screen shows the contact
  person, the full address, the hours, the description and the picture, with the document large.
- **The queue reads as a queue.** Organizations are grouped into Waiting for review, Approved and Rejected. When
  nothing is waiting, the screen says "Nothing to review" instead of "No organizations in this category / Switch
  filter to see other organizations".
- **A rejected organization shows the reason it was given.**
- **History reads like the other request lists.** It uses the shared request card, so finished requests show no
  orange or red expiry date and say how they ended, as on the grocery's and NGO's lists. The status chips add
  Cancelled and Rejected, which the list shows but can't filter by today.
- **What an admin might act on comes first.** Open disputes, then requests waiting on the grocery for over 3 days,
  then those under way, then finished ones.
- **No red for what isn't an error.** The "Overdue" badge and red border go. A long wait is a section in amber.
- **Screen readers hear what things do.**
  - The document viewer says "Kroger's verification document", not "Proof photo".
  - History's card says "From Walmart to AmericanRedCross" instead of reading out an arrow.
  - Every row and checkbox reads as one control.
- **Nothing in English on a Vietnamese screen.** The "… selected" count goes with the selection. The filter sheet's
  hard-coded "Grocery" and "NGO" chips and the new-registration snackbar's raw type ("grocery") are translated.
- **No crash on a PDF.** A PDF document opens in another app. When the phone has none, a snackbar says so.
- **Snackbars that don't hold up events** (TODO.md, *Snackbars hold up the next event*): both screens' collectors
  switch to `launchSnackbar`.
- **Tokens throughout** the files this touches.

## Non-goals

- **Live updates from other admins.** The TODO.md entry *Admin screens wait for pickup events that admins never
  receive* stays open, because it needs server events. Neither screen hears about another admin's decision or a
  request's status change.
- **Undoing a decision.** An approved or rejected organization can't be changed from the app, as today. The server
  would allow it.
- **The earlier rejection reason on a resubmission.** When a rejected organization resubmits,
  `OrganizationService.ResubmitIfRejected` clears `VerificationNotes`, so the admin can't compare a resubmission
  with what was asked. Keeping it needs a database change. A TODO.md entry records it.
- **The language of the reason sent.** A template reason is sent in the admin's language, as today, and the server's
  notification carries it as written.
- **The checklist's content.** The six items stay as they are, including the two the app already guarantees (the
  email is confirmed before sign-in; onboarding requires a phone number and an address).
- **Request details** (`08`). It was redesigned with the requests. Only the way History opens it is checked.
- **CSV share-sheet titles.** Every screen's export passes an English title ("Share Organizations CSV"). This is
  app-wide, so a TODO.md entry records it. The CSV's own headers stay English.
- **New filters, sorts or figures.** The filter sheets keep their filters and only line up with the other lists'
  sheets.

## Anti-goals

The work fails, even if it looks right, if any of these happen:

- **An organization is approved without the checklist,** by any path.
- **An organization is rejected with no reason,** by any path.
- **A decision lands on the wrong organization,** for example because the review screen showed one organization and
  the dialog acted on another, or because the list reloaded underneath it.
- **Back from the review screen leaves Verify,** or the queue screen reacts to the review screen's close event and
  pops the Verify tab.
- **Meaning rests on colour alone.** Every section has a written heading, and every status a word.
- **Red for something that isn't an error.**
- **Clipped or overlapping text** in Vietnamese at 200% text on a 720×1280 screen: the rows, the review page, the two
  dialogs, History's chips, its section headings and its cards.
- **A control with the wrong name.** A screen reader announces something other than what tapping it does.

## Approaches

These are the ways of building the review screen that were considered. The user chose 1.

1. **The review screen shares Verify's ViewModel (chosen).** A new route whose screen takes
   `VerificationQueueViewModel` from the Verify tab's back-stack entry and reads the organization from the list
   Verify already loaded. The approve and reject dialogs move onto it. The server sends the extra fields in the list.
   - **For:** one copy of the data, so the queue already shows the decision on return; the smallest ViewModel change.
   - **Against:** the screen only works when opened from Verify, so a notification or link can't open it directly.
     Those open the Verify tab, as they do today.
2. **The review screen gets its own ViewModel and loads the organization by id.** A notification could open it. But
   the server has no endpoint that returns one organization to an admin, the approve and reject logic would move or be
   copied, and Verify would have to reload on return.
3. **The public profile gets an admin mode** with the document and the decision bar. It reuses a screen that already
   shows the contact person, but the public profile API would have to send the document and the rejection reason to
   admins only, and the decision logic would move into the profile's ViewModel.

The other choices, each made with the user, with mockups in the folder:

- **Where the admin decides.** On a review screen (B), not on the list card (A). A kept everything on one screen,
  but every card was tall, and the checklist's subjects were split between the card and the public profile.
- **History's list.** The shared request card in sections (A), not a compact log (B), which would have been a third
  way of laying out requests in the app.
- **Bulk decisions** go. The checklist stays as it is.

## Changes beyond the UI

### The API: more of each organization for the admin

`GET api/admin/organizations` and the verify and unverify responses send each organization as `OrganizationData`
(`Backend/ClearChain.API/DTOs/Admin/OrganizationListResponse.cs`). It gains seven nullable fields, all existing
`Organization` columns:

| Field | Why |
|---|---|
| `ContactPerson` | The checklist's "Contact person identified" |
| `Hours` | The review page's Location and hours |
| `Description` | The review page's About |
| `ProfilePictureUrl` | The avatars on the rows and the review page |
| `VerificationNotes` | A rejected organization's reason |
| `State`, `ZipCode` | The full address on one line, as the organization page writes it |

The five discussed with the user, plus `State` and `ZipCode`, which the organization page needs to write the address
in full (a builder's call, recorded here).

- **Server.** `AdminController` builds `OrganizationData` in two places (`GetAllOrganizations` and
  `SetVerification`). Both fill the new fields, through one helper so they can't drift.
- **App.** `AdminOrganizationDto` (`data/remote/dto/AdminDto.kt`) gains the same fields, nullable with `null`
  defaults, and `toDomain()` maps them instead of setting `hours` and `profilePictureUrl` to null. The domain
  `Organization` already has every field.
- **Nothing else.** No database change, no Room entity (the admin's list isn't cached), and no README change: the
  route is the same. Older app versions ignore the new fields.

### `VerificationQueueViewModel`, state and events

- **Bulk decisions go.**
  - Events: `ToggleBatchMode`, `ToggleOrgSelection`, `SelectAllVisible`, `ClearSelection`, `BatchApprove`,
    `BatchReject`.
  - State: `isBatchMode`, `selectedOrgIds`, `batchOperation`, `allSelected`, and the `VerificationBatchOperation`
    enum.
  - The ViewModel's `batchApprove`, `batchReject` and their `isLockedWhileBusy` entries.
- **A decision closes the review screen.** After a successful approve or reject, the ViewModel tells the screen that
  the decision succeeded, with a message that names the organization ("Kroger approved"). The review screen
  navigates up and posts that message to `LandingMessages`, so the queue's snackbar host shows it. On failure,
  nothing changes: the dialog closes and the review screen shows the error, as the queue does today.
- **The new-registration snackbar** writes the organization's type through `role_grocery` or `role_ngo` instead of
  the server's raw `type` (see *Strings*).

The rejection reason needs no change: a template goes through `SelectRejectionTemplate` and typed text through
`RejectionReasonChanged`, as today.

`TransactionsViewModel`, its state and its events are unchanged. History's new chips and sections are UI over
`filteredTransactions` and `flaggedIds`.

## The screens

### The queue (Verify tab)

**Frame.** The tab keeps its layout: the search row with export and the filter button, the status chips, then the
count and sort over the list. The `Scaffold` has no bottom bar any more.

**Chips.** All, Pending, Approved and Rejected, as today. Pending stays the default. On Verify, Approved is written
for organizations: "Approved" / "Đã duyệt" (in Vietnamese the request statuses say "Đã chấp nhận", and the admin's
approval of an organization is "duyệt").

**Sections.** The list groups `filteredOrgs` into sections, keeping their order within each, so the chosen sort
still applies inside every section. An empty section isn't shown. Each is headed by `ListSectionHeading`, with
`n_organizations` for the count:

| Section (English / Vietnamese) | Status | Icon, tint |
|---|---|---|
| Waiting for review / Đang chờ xét duyệt (`verify_section_waiting`) | Pending | PendingActions, `StatusColors.Pending` |
| Approved / Đã duyệt (`verify_status_approved`) | Approved | Verified, `StatusColors.Available` |
| Rejected / Đã từ chối (`status_rejected`) | Rejected | Block, `onSurfaceVariant` |

The review screen's header keeps the organization page's badge, which says "Verified" for an approved organization,
as Account details and the public profile do.

**A row** (`OrganizationRow`, new, in `admin/verification`) follows `ListingRow` and `InventoryRow`:

- a `ClearChainCard` holding the avatar (`AvatarImage`, `CardAvatarSize`, with the picture when there is one), then
  the name in `titleSmall` Bold, up to two lines, then one line in `bodySmall` `onSurfaceVariant`: the type
  (`role_grocery` / `role_ngo`) and the city, joined with " · ". A pending row adds when it signed up
  (`verify_row_signed_up`, "Signed up Nov 10, 2026"), written through `DateTimeUtils.formatDate`. The line wraps.
- a chevron at the end, hidden from screen readers.
- the whole row opens the review screen, with the click label `cd_open_review` ("Open review"). It has no long press.

The row carries no status badge, because its section says it.

**States**, through `ListArea`:

- The first load shows the area spinner.
- **Nothing waiting:** with the Pending chip on, no search, no type filter and nothing pending, the area shows
  `EmptyState` with TaskAlt, "Nothing to review" and "New organizations show up here when they finish signing up."
- **No organizations at all:** today's `empty_no_organizations` and its subtitle.
- **Nothing matches** the chip, search or filter: "No organizations match" (`empty_no_org_category`, new value) over
  `empty_try_filters`.

**The filter sheet** lines up with the other lists' sheets:

- the title row is a `FlowRow` (the title, then Clear all), so it wraps in Vietnamese
- the type chips say `filter_all`, `role_grocery` and `role_ngo`; today two of them are hard-coded English
- the apply button says "Show 3 organizations" (`filters_show_organizations`, new plural over the filtered count)

**Dialogs.** The queue no longer draws the approve and reject dialogs; the review screen does.

**Snackbars** go through `launchSnackbar`. The queue's collector handles `ShowSnackbar` only: the close event belongs
to the review screen, and acting on it here would pop the Verify tab.

### The review screen

A new destination, `admin/verification/review/{orgId}` (`Screen.VerificationReview`), opened from a row.

- **Route.** It takes `VerificationQueueViewModel` from the Verify tab's back-stack entry. It isn't a deep link.
  `NavGraph` registers it with `SystemBarInsets.StatusBar` and hides the tab bar (`onShowBottomBar(false, null)`), as
  request details does.
- **Title.** `ScreenTitleRow` with back: "Review Kroger" (`verify_review_title`).
- **Which organization.** The screen reads its organization from the ViewModel's `organizations` by id. While the list
  is loading and the organization isn't there yet, it shows the area spinner. If the list has loaded without it, it
  shows `EmptyState`: "This organization isn't in the list any more." with a Back button.

**Content**, a scrolling column inset by `ScreenPadding`, sections `ListGap` apart, in this order:

1. **The header card** from the organization page (`OrganizationProfileSections`' header): avatar, name, type badge,
   the verification badge ("Pending review", "Verified" or "Rejected"), and the date it joined. The grocery's rating
   line is left out here: a new organization has none, and it isn't part of the review.
2. **The reason**, for a rejected organization with `verificationNotes`: a card on `ShapeMedium` titled "Reason
   given" (`verify_reason_given`) over the reason, in the Rejected status pair (`StatusColors.RejectedBg` with
   `RejectedOnBg`), the same as the Rejected badge above it.
3. **Verification document** (`verify_document_title`), a `SectionCard`:
   - **An image:** the picture across the card's width at a fixed height (a new token, `DocumentPreviewHeight`),
     cropped to fill, on `ShapeMedium`. Tapping it opens `FullPhotoDialog`; its click label is
     `cd_open_document_of` ("Open Kroger's verification document").
   - **A PDF** (by `documentMimeType` or the `.pdf` ending, as today): a row with the PictureAsPdf icon, "PDF document"
     and an outlined Open button, named `cd_open_document_of`. It opens the file with `ACTION_VIEW`. When no app can
     handle it, a snackbar says `error_no_pdf_app`.
   - **None:** "No document uploaded" (`verify_no_document`) in `onSurfaceVariant`.
4. **About, Location and hours, Contact** from the organization page, as its owner sees them: a blank shows "Not set",
   so a missing contact person or phone number stands out. The address, email and phone stay link rows (directions,
   send an email, call). No Impact. A grocery's pickup-instructions row is left out: the admin's data doesn't carry
   it, so it would always read "Not set", and it isn't part of the review.

The page comes from `Organization.toProfileInfo(averageRating = 0.0, reviewCount = 0)`. `OrganizationProfileSections`
gets whatever it needs for this: a slot after the header, and a way to leave out the rating line and the
pickup-instructions row. Account details and the public profile must look and read the same afterwards.

The queue no longer opens the public profile. `VerificationQueueScreen`'s `onNavigateToPublicProfile` becomes the way
to open the review screen.

**The bar.** For a pending organization only, a `BottomActionBar` holds an `EqualOrStackedRow`: Reject
(`ClearChainOutlinedButton`, `error` content, Close icon) and Approve (`ClearChainButton`, Check icon,
`verify_approve`). Reject opens the reject dialog and Approve the approve dialog, through `ShowRejectDialog(orgId)`
and `ShowChecklist(orgId)`. An approved or rejected organization has no bar, and the column then pads itself above
the navigation bar.

**While a decision runs** (`isProcessing`): the dialog's confirm spins, both bar buttons are off, and
`BlockBackWhile` holds Back.

**After a decision:** the screen closes and the queue shows "Kroger approved" or "Kroger rejected" (see *Changes
beyond the UI*). The organization has moved to its new section by then, because the list reloads on success.

**Snackbars** on this screen go through its own `ClearChainSnackbarHost`, with `launchSnackbar`.

### The approve dialog

A `ConfirmDialog`:

- **Icon** Checklist, `primary`. **Title** "Approve Kroger?" (`verify_approve_title`).
- **Message** "Tick each item once you've checked it." (`verification_confirm_items`, new value).
- **Content:** the six `verify_check_*` items, each a full-width row that is one checkbox to screen readers
  (`Modifier.toggleable(role = Role.Checkbox)`), drawing a `Checkbox` with `onCheckedChange = null`. The label wraps.
  The rows keep a full touch target. The column scrolls, because `ConfirmDialog`'s body doesn't.
- **Buttons:** Cancel, and Approve (`verify_approve`), which stays off until all six are ticked and spins while the
  call runs.

### The reject dialog

A `ConfirmDialog` with `isDestructive`:

- **Icon** Cancel. **Title** "Reject Kroger?" (`verify_reject_title`).
- **Message** "Kroger sees this reason and can fix it and send its details again." (`verify_reject_message`).
- **Content**, scrolling:
  - the six `reject_template_*` reasons as `RadioOptionRow`s in a `selectableGroup()` column, then "Another reason"
    (`verify_reject_other`). A template row is selected while `rejectionReason` equals its text.
  - Choosing "Another reason" clears the reason (`RejectionReasonChanged("")`) and shows a `ClearChainTextField`
    under the rows, labelled `label_rejection_reason`, with `hint_rejection_reason`, two to four lines, which takes
    focus.
  - Whether "Another reason" is chosen is the dialog's own state (`rememberSaveable`), so it stays selected while its
    field is empty, or holds text that happens to match a template. A template row is selected when "Another
    reason" isn't and `rejectionReason` equals its text. Choosing a template turns "Another reason" off.
- **Buttons:** Cancel, and Reject, which stays off until the reason isn't blank and spins while the call runs.

### The document viewer

`FullPhotoDialog` stays the full-screen viewer with pinch-to-zoom and a close button. It gains:

- a `contentDescription` parameter, defaulting to today's `proof_photo` for its other callers. The review screen
  passes `cd_document_of` ("Kroger's verification document").
- tokens for its colours and sizes. It draws on black in both themes, like a photo viewer. The black, the white of
  its controls, the hint's alpha and the close icon's size become tokens, each with "no design-system token yet".

### History (History tab)

**Frame.** The tab keeps its layout: the search row with export and the filter button, the status chips, then the
count and sort over the list. Its wording says requests, not transactions: "Search requests…", the `n_requests` count,
and the empty states (see *Strings*).

**Chips.** All, Pending, Approved, Ready, Completed, Cancelled and Rejected, in a `FilterChipsRow` that scrolls
sideways as today.

**Sections.** The list groups `filteredTransactions` into sections, keeping their order within each, so the chosen
sort still applies inside every section. A request belongs to the first section that matches it. An empty section
isn't shown. A status chip narrows the list, so some sections empty out.

| Section (English / Vietnamese) | A request belongs here when | Icon, tint |
|---|---|---|
| Open disputes / Tranh chấp đang mở | its `disputeStatus` is `open` | ReportProblem, `StatusColors.Pending` |
| Waiting over 3 days / Chờ hơn 3 ngày | its id is in `flaggedIds` (pending, requested more than 3 days ago) | HourglassTop, `StatusColors.Pending` |
| Under way / Đang thực hiện | it isn't finished | LocalShipping, `StatusColors.Ready` |
| Finished / Đã kết thúc | Completed, Cancelled or Rejected | History, `onSurfaceVariant` |

Each heading is `ListSectionHeading` with `n_requests`. The grouping lives beside `requestSections` in
`RequestSections.kt`, whose comment about the admin getting the grocery's sections changes.

**The card** is `RequestCard` with `viewer = ADMIN`. The `TransactionCard` composable goes. For the admin:

- **Head:** the grocery's avatar, the grocery's name (`titleMedium` Bold, up to two lines), and under it "to
  AmericanRedCross" (`label_to_party`) in `bodySmall` `onSurfaceVariant`, up to two lines; the status badge at the
  end. The two names read as one: "From Walmart to AmericanRedCross" (`cd_from_to`).
- **The food,** the active rows (pickup, expiry, handling notes) and the finished request's status line: as for the
  grocery and the NGO. A finished request shows no expiry.
- **The waiting line** shows for every active request, because it's never the admin's turn: the hourglass and
  `requestStatusText(request, ADMIN).headline` ("Waiting for Walmart to approve it"). In the Waiting over 3 days
  section it adds how long, through `duration_days`: "Waiting for Walmart to approve it · 5 days". The days are
  counted the way `computeFlaggedIds` decides the section (the request's date against `LocalDate.now()`), so a
  request in that section always shows more than 3.
- **The dispute line,** when `disputeStatus` is set: a ReportProblem icon and "Dispute open", "Dispute resolved" or
  "Dispute dismissed" (`resolved_ngo` and `resolved_grocery` both read "resolved"), in `onSurfaceVariant`. The list
  doesn't receive the dispute's reason.
- **No actions.** The whole card opens request details, named `cd_open_request_details`, as today.

`waitsOnOtherSide` keeps returning false for an admin. How the card decides to show the admin's waiting line is the
builder's call.

**The filter sheet** lines up with the other lists' sheets: the title row is a `FlowRow`, and the apply button says
"Show 4 requests" (`filters_show_requests`). Its filters (dispute, category, pickup date, expires by) are unchanged.

**States**, through `ListArea`, as today, with the new wording:
- no requests at all: "No requests yet" over "Requests show up here when NGOs make them."
- nothing matches: "No requests match your filters" over `empty_try_filters`.

**Snackbars** go through `launchSnackbar`.

## Shared pieces

All in `presentation/components/` unless noted.

- **`RequestCard`** gains the admin's view described under *History*. The grocery's and NGO's cards look and read the
  same afterwards.
- **`RequestSections.kt`** gains the admin's grouping.
- **`OrganizationProfileSections`** gains what the review screen needs (a slot after the header, no rating line).
- **`FullPhotoDialog`** gains `contentDescription` and tokens.
- **`SelectionCircleButton`.** Once Verify stops using it, check whether anything still uses the unnamed clickable
  mode ("as on Verify and Inventory"). If nothing does, remove that mode and update the KDoc.
- **`OrganizationRow`** (new, `admin/verification`) and the review screen (new, `admin/verification`).

**Tokens.** Every dp, colour and alpha in the files this touches comes from `ui/theme`. Where none fits, add one
with its KDoc saying "no design-system token yet", as `Dimens.kt` and `Alpha.kt` already do. Today's Verify and
History files have many literals (`14.dp`, `0.3f`, `0.15f`, `RoundedCornerShape(6.dp)`, `BrandGreen`, the flagged
border's `0.5f`); all of them go.

## Large text and Vietnamese

Check each screen at 200% text in Vietnamese on 720×1280 (the before screenshots' emulator):

- **Queue rows.** The name wraps to two lines and the type-and-city line wraps; the chevron stays centred.
- **Section headings** wrap without pushing the count off the line.
- **The review page.** The header card grows; the bar's two buttons stack when either doesn't fit.
- **The approve dialog.** All six items can be reached by scrolling, and the buttons stay visible.
- **The reject dialog.** All seven rows and the text field can be reached by scrolling; the field scrolls into view
  when "Another reason" is chosen.
- **History's chips** scroll sideways; none is cut.
- **History's cards.** Both names wrap to two lines beside the badge; the waiting line and the dispute line wrap.

## Strings

New strings and changed values, in English and Vietnamese. Counts are plurals.

**Verify**

| Key | English | Vietnamese |
|---|---|---|
| `verify_status_approved` (new) | Approved | Đã duyệt |
| `verify_section_waiting` (new) | Waiting for review | Đang chờ xét duyệt |
| `verify_row_signed_up` (new) | Signed up %1$s | Đăng ký %1$s |
| `cd_open_review` (new) | Open review | Mở trang xét duyệt |
| `verify_empty_title` (new) | Nothing to review | Không có gì cần xét duyệt |
| `verify_empty_subtitle` (new) | New organizations show up here when they finish signing up. | Tổ chức mới sẽ xuất hiện ở đây khi hoàn tất đăng ký. |
| `empty_no_org_category` (value) | No organizations match | Không có tổ chức phù hợp |
| `filters_show_organizations` (new plural) | Show %d organization / Show %d organizations | Hiện %d tổ chức |
| `verify_review_title` (new) | Review %1$s | Xét duyệt %1$s |
| `verify_org_gone` (new) | This organization isn\'t in the list any more. | Tổ chức này không còn trong danh sách. |
| `verify_reason_given` (new) | Reason given | Lý do đã đưa ra |
| `verify_document_title` (new) | Verification document | Giấy tờ xác minh |
| `verify_document_pdf` (new) | PDF document | Tài liệu PDF |
| `verify_no_document` (new) | No document uploaded | Chưa tải lên giấy tờ |
| `action_open` (new) | Open | Mở |
| `cd_open_document_of` (new) | Open %1$s\'s verification document | Mở giấy tờ xác minh của %1$s |
| `cd_document_of` (new) | %1$s\'s verification document | Giấy tờ xác minh của %1$s |
| `error_no_pdf_app` (new) | No app on this phone can open PDFs | Điện thoại này không có ứng dụng mở được PDF |
| `verify_approve` (new) | Approve | Duyệt |
| `verify_approve_title` (new) | Approve %1$s? | Duyệt %1$s? |
| `verification_confirm_items` (value) | Tick each item once you\'ve checked it. | Đánh dấu từng mục sau khi bạn đã kiểm tra. |
| `verify_reject_title` (new) | Reject %1$s? | Từ chối %1$s? |
| `verify_reject_message` (new) | %1$s sees this reason and can fix it and send its details again. | %1$s sẽ thấy lý do này và có thể sửa rồi gửi lại thông tin. |
| `verify_reject_other` (new) | Another reason | Lý do khác |
| `snack_org_approved_named` (new) | %1$s approved | Đã duyệt %1$s |
| `snack_org_rejected_named` (new) | %1$s rejected | Đã từ chối %1$s |
| `snack_new_signup` (new) | New sign-up: %1$s (%2$s) | Đăng ký mới: %1$s (%2$s) |

`snack_new_signup` takes the name, then the translated type.

**History**

| Key | English | Vietnamese |
|---|---|---|
| `history_section_disputes` (new) | Open disputes | Tranh chấp đang mở |
| `history_section_waiting_long` (new) | Waiting over 3 days | Chờ hơn 3 ngày |
| `history_section_under_way` (new) | Under way | Đang thực hiện |
| `label_to_party` (new) | to %1$s | cho %1$s |
| `cd_from_to` (new) | From %1$s to %2$s | Từ %1$s cho %2$s |
| `history_dispute_open` (new) | Dispute open | Tranh chấp đang mở |
| `history_dispute_resolved` (new) | Dispute resolved | Tranh chấp đã giải quyết |
| `history_dispute_dismissed` (new) | Dispute dismissed | Tranh chấp đã đóng |
| `search_transactions_placeholder` (value) | Search requests… | Tìm kiếm yêu cầu… |
| `admin_transactions_empty` (value) | No requests yet | Chưa có yêu cầu nào |
| `transactions_empty_subtitle` (value) | Requests show up here when NGOs make them. | Yêu cầu sẽ xuất hiện ở đây khi các tổ chức gửi. |
| `empty_no_transactions_filter` (value) | No requests match your filters | Không có yêu cầu phù hợp bộ lọc |
| `snack_no_transactions_export` (value) | No requests to export | Không có yêu cầu để xuất |
| `error_load_transactions` (value) | Couldn\'t load requests | Không thể tải yêu cầu |
| `error_refresh_transactions` (value) | Couldn\'t refresh requests | Không thể làm mới yêu cầu |

**Reused:** `n_organizations`, `n_requests`, `filters_show_requests`, `duration_days`, `role_grocery`, `role_ngo`,
`filter_all`, the status names, `request_section_finished`, `empty_no_organizations` and its subtitle,
`empty_try_filters`, `label_rejection_reason`, `hint_rejection_reason`, `verify_check_*`, `reject_template_*`,
`label_not_set`, `cd_open_request_details`, `reject`, `cancel`.

**Removed** once nothing uses them, in both files: `action_approve_all_batch`, `action_reject_all_batch`,
`snack_n_orgs_approved`, `snack_n_orgs_rejected`, `snack_org_approved`, `snack_org_rejected`,
`snack_new_registration`, `verification_checklist_title`, `verification_approve_org`, `verification_reject_org`,
`verification_select_reason`, `label_view_document`, `label_overdue`, `label_org_transfer`, `n_transactions`. Lint's
unused-resource check confirms the rest.

## Housekeeping

- **TODO.md**
  - Remove `TransactionsScreen` and `VerificationQueueScreen` from *Snackbars hold up the next event*.
  - Add two entries: the earlier rejection reason that a resubmission erases, and the English CSV share-sheet titles.
  - Check the line numbers that *Admin screens wait for pickup events that admins never receive* cites.
- **CLAUDE.md**
  - Under *Selecting rows*, remove "Verify still uses the unnamed clickable circle".
  - Add a **Verify** bullet under *Shell pieces*: the queue's sections and rows, the review screen sharing the
    queue's ViewModel, the two dialogs, one decision at a time with a reason for every rejection.
  - Extend *Request cards* with the admin's view and History's sections.
- **The screenshots README** (`D:\ClearChain-screens\before\README.md`): finding 2's last open part ("Only the
  '… selected' count on Verify is still English") is fixed by this work.
- **Comments** follow the style rules: KDoc on declarations, `// ── Title ───` dividers, no change-log comments.
  The new composables get KDoc.

## Testing it

There are no automated tests, so each change is built (`./gradlew assembleDebug`, `dotnet build`), checked
(`spotlessCheck`, `lint`, `dotnet format --verify-no-changes`) and tried on the emulator.

**Approving and rejecting write to the live database and notify the organization.** Use a test organization only,
for example the Kroger test account from the screenshots, and never approve or reject a real one.

## Left to the builder

- **Names.** The new tokens', composables' and route's names.
- **The close event.** How the ViewModel tells the review screen that a decision succeeded (a new `UiEvent` or a
  state field), as long as the queue screen can't act on it and the message names the organization.
- **`OrganizationProfileSections`.** How it takes the slot after the header and leaves out the rating line.
- **`RequestCard`'s admin parameters**, such as how it receives the waiting days and how it decides to show the
  admin's waiting line.
- **Section enums.** Whether History's sections extend `RequestSection` or get their own enum.
- **Commits.** The order of work and how it splits into commits. The API change goes first, so the review screen has
  its data.
