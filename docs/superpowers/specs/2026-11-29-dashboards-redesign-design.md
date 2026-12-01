# Dashboards redesign

**Date:** 2026-11-29 · **Branch:** `ui/dashboards` · **Status:** approved 2026-12-01

Covers the Home tab of each role in the Android app (`Mobile/`):

- the grocery dashboard (`GroceryDashboardScreen`)
- the NGO dashboard (`NgoDashboardScreen`)
- the admin dashboard (`AdminDashboardScreen`)
- the activity sheet that the grocery and NGO dashboards open
- the admin's alert sheet, which becomes the open-disputes sheet

Before screenshots are in `D:\ClearChain-screens\before`: `2-grocery`, `3-ngo` and `5-admin`, files
`01-dashboard__{dark-en,light-en,light-vi}[__pN].png`. The approved mockups are in `2026-11-29-dashboards-redesign/`
next to this file. They open in a plain browser (they load Google Fonts and Material Icons):

- `waiting-card.html`: option A (rows) was chosen. The empty card and the page order at the bottom were approved as
  shown.
- `activity.html`: option A (where things stand) was chosen. The phones under "The same in both options" (the
  disputes sheet and the empty week) were approved as shown.

Where a mockup and this document differ, this document wins. The known differences:

- The option B phones in each file were never chosen.
- `activity.html` shows Vietnamese request rows only for the NGO. The grocery's Vietnamese wording is under
  *Wording*.
- The mockups crop each phone, so they don't show every section in *Page order*.

## Intent

The dashboard is the first screen each role sees after signing in. Today it's a stack of figures, then three shortcut
cards that repeat the tab bar. What the user has to do next isn't there at all: a grocery with three requests to
approve sees "3" only as a bar in a chart, if anywhere. The user chose to lead every dashboard with what's waiting on
that user, and to drop the shortcut cards. The goals below were proposed during the brainstorm and accepted as
written.

Today the screens get in the way like this:

- **The next step is buried.** Nothing on the grocery or NGO dashboard says what's waiting on them. The admin's open
  disputes are an "Alert Feed" card below four charts.
- **The wrong words** (finding 23). Activity rows are English sentences built by the server, so they stay English on
  a Vietnamese screen. They have no plurals ("Received 1 items of Chicken sausages"), and a request with several
  items says "3 items". Today's pickups shows the same "3 items" for a multi-item request.
- **The wrong time.** Activity rows format the server's UTC time with a fixed pattern (`MMM d, HH:mm`). So they show
  UTC instead of the phone's time zone, and Vietnamese gets "thg 10 6". A request's row is dated when the request was
  made but shows its current status: "Pickup completed · Oct 6, 11:25", where 11:25 is when someone asked for the
  food.
- **English left over.** The sparkline's "Last 7 days" and its fallback day names are English. `goal_remaining` and
  `label_n_available` aren't plurals.
- **Rows that go nowhere, controls that don't say where.** Activity rows and today's pickups can't be tapped. The
  admin's chart cards and alert rows can, but don't say what they open. The sheets' close buttons are 32dp.
- **Snackbars hold up the next event** on all three dashboards (`TODO.md`).

This work fixes finding 23 from `D:\ClearChain-screens\before\README.md`, and the *Snackbars hold up the next event*
entry in `TODO.md` for the three dashboards. Findings 4 ("… refreshed" snackbars) and 7 (inconsistent headers) are
already fixed on `main`, and this work must keep them fixed (see *Anti-goals*).

## Goals

- **What's waiting on you comes first.** The grocery sees requests to approve and to prepare, the NGO requests to
  pick up, the admin organizations to verify and open disputes. Each is one tap from where it gets done, and the
  count is current when you come back.
- **Today at a glance.** Today's pickups, each opening its request.
- **Activity tells the truth, in your language.** Every row is written by the app in the language chosen in
  Settings, with plurals. Its time is when it happened, in the phone's time zone. A request's row shows the
  request's status now.
- **One way to each tab.** The tab bar opens the tabs; the dashboard doesn't repeat it.
- **Work everywhere:** light and dark, English and Vietnamese (Vietnamese runs about 30% longer), a 720×1280
  (360×640dp) screen, and font scales up to 200%.
- **Screen-reader labels say what each control does.**

## Non-goals

- **Units.** Units stay as stored, in English ("5 pieces" on Vietnamese screens). `TODO.md` already has the entry.
- **When a request was approved, cancelled or rejected.** The API keeps no times for those, so a request's activity
  row stays dated when it was requested, beside a badge showing its status now.
- **Other `TODO.md` entries on these screens stay open:**
  - *Live stats updates overwrite the admin dashboard's all-time figures*: the completion rate can still drop after
    the hourly push.
  - *Admin dashboard reloads alerts on events that can't change them*.
  - *Other admins aren't told when a dispute is resolved*: another admin's open-disputes count stays stale until
    their dashboard reloads, which now includes coming back to it.
- **Today's date on the server.** `GetTodaySummary` compares the pickup date with the UTC date, so in Vietnam
  (UTC+7) "today" is still yesterday until 07:00. Fixing it means sending the phone's date to the API. A new
  `TODO.md` entry records it.
- **The request lists' 20-request limit.** `ManageRequestsViewModel` and `MyRequestsViewModel` load the first page
  of 20, newest first, while the waiting counts cover every request. A store with more than 20 requests can see a
  count larger than the section it opens. Fixing it changes how those tabs load, so it gets a `TODO.md` entry.
- **New figures or charts.** The stat tiles, the impact row, the weekly goal (still fixed at 10) and the admin's
  charts keep their data.
- **The Stats screens** (`AnalyticsScreen`, `AdminAnalyticsScreen`). Analytics reads the activity feed only for its
  timestamps, so the API change doesn't touch it.
- **The admin alert DTO** (`AdminAlertItem`) stays as it is.
- **Server text.** Errors and push notifications from the API stay in English.

## Anti-goals

The work fails, even if it looks right, if any of these happen:

- **A "waiting" count disagrees with the tab it opens.** The grocery's two rows add up to the Requests tab's "Needs
  your action" section, the NGO's row matches My requests' "Ready to pick up", and the admin's verify row matches the
  Verify tab. One known exception: the request lists load only the newest 20 requests, so an older pending request
  is counted but not listed (see *Non-goals*).
- **The card says nothing is waiting before it knows.** It isn't drawn until the figures it counts have loaded.
- **The dashboard is stale after you act.** Approve a request, resolve a dispute, or confirm a pickup, then come
  back, and the counts, today's pickups and the activity badges show the change without a pull.
- **A snackbar shows after a successful refresh** (finding 4 again), **or a reload on return shows a spinner or a
  snackbar.**
- **The three dashboards' headers differ** (finding 7 again). They keep `BrandScaffold` with `BrandHeader.Hero` and
  `DashboardGreeting`, as now.
- **Text clips or truncates**, in Vietnamese or at 200%, apart from the one-line food names.
- **dp, colour or alpha literals reappear** in the changed components and lines.
- **A row opens the wrong thing**, or something that's gone.
- **Navigation breaks.** Watch:
  - each waiting row → its tab, then Back. A tab opens the way the bar opens it (`navigateToTab`), so Back behaves
    as it does after a tap on the bar.
  - today's pickup → request details → Back
  - an activity row → details → Back, from the card and from the sheet (the sheet is open again, at the same place)
  - the disputes sheet → request details → Back
  - Food near you → Browse
  - an admin chart card → its Stats section → Back

## Constraints

- **UI only, with these exceptions:**
  - **Finding 23: the activity feed** (`GET /api/organizations/my/activity`). The server sends facts instead of
    sentences, and the app writes the sentences. See *The activity API*. This changes `ActivityDto`, `GetMyActivity`,
    the mobile `ActivityItemData` and the dashboards that show it.
  - **Finding 23 on Today's pickups** (`GET /api/organizations/my/today-summary`). `listingTitle` ("3 items" for a
    multi-item request) is replaced by `itemNames`, in the server's anonymous object and in `UpcomingPickupData`. The
    NGO's list is also ordered by pickup time, as the grocery's already is.
  - **The three dashboard ViewModels reload on return** (decided with the user). See *Reloading on return*.
  - **Profile's unused activity load goes.** `ProfileViewModel.loadActivitySuspend` loads the feed into
    `ProfileState.activity`, which nothing shows. It reads `title` and `subtitle`, which no longer exist. Remove the
    load, the field and `domain/model/ActivityItem.kt`, which only it uses.

  Every other ViewModel, `*State`, `*Event`, use case, API call and DTO stays as it is. The waiting counts come from
  data the dashboards already load (see *Waiting on you*). New controls send existing events or navigate.
- **Deployment.** The API change and the app ship together. An older installed build can't parse the new activity
  response (it needs `title`), so its dashboard activity fails to load. The user accepted this when choosing the
  approach.
- **Tokens.** Use `ui/theme` and `presentation/components`.
  - The three dashboard screens and the components they use (`DashboardSection`, `ActivitySparklineCard`,
    `ImpactSummaryRow`, `WeeklyGoalCard`, `StatOverview`, and the new shared pieces) contain no dp, colour or alpha
    literals when done.
  - In other files, the lines this work changes follow the same rule.
  - A missing token goes in `Dimens.kt`, `Spacing.kt`, `Shape.kt`, `Color.kt` or `Alpha.kt`, with KDoc naming its
    design-system token. See *Tokens*.
- **Strings.** Every new or changed string goes in both `res/values/strings.xml` and `res/values-vi/strings.xml`.
  Counts use `<plurals>`. Keys that become unused are removed, after a search confirms nothing else uses them. New
  and changed text is in sentence case.
- **No automated tests**, and `DATABASE_URL` is the live Supabase database. The two endpoints changed here only read,
  but checking the rows on a device needs real listings, requests and inventory on the test accounts.

## Approaches

The open question was how to build finding 23. Three ways were considered:

1. **The server sends facts and the app writes the sentence (chosen).** `title` and `subtitle` are removed end to
   end. Each row carries what it's about, the food names, quantity and unit, the other party and the request's
   status, and the app writes the line with plurals in both languages. Cancelled and rejected become two states
   (today both arrive as `pickup_cancelled`). An older installed build can't read the new response.
2. **The same facts, sent alongside the old sentences.** Older builds keep working, but every row is described
   twice. That goes against the repo's rule of removing unused fields across all layers together, and the old
   fields have to be deleted later.
3. **The server writes Vietnamese too**, chosen by `Accept-Language`. Dropped: server text is English only, and the
   app writes every other translated sentence.

The user chose 1.

How it's split up is the builder's call, within one rule: the pieces used by more than one dashboard (the waiting
card, the activity row, the activity sheet, today's pickups) become shared components in `presentation/components`.
Each dashboard screen keeps only its page order and its own sections. `ActivityHistorySheet`, `ActivityFeedItem` and
`ActivityFeedList` leave `NgoDashboardScreen.kt`, and the two copies of the pickups timeline (`GroceryDashboardScreen`
and `NgoDashboardScreen`) become one.

## Design

### Page order

Decided with the user: lead with *Waiting on you*, and the shortcut cards (`DashboardActionCard` ×3 on each
dashboard) go. The order below is from `waiting-card.html`.

| Grocery | NGO | Admin |
|---|---|---|
| Greeting hero, intro | Greeting hero, intro | Greeting hero, intro |
| Waiting on you | Waiting on you | Waiting on you |
| Today's pickups (when there are any) | Today's pickups (when there are any) | Listings |
| Impact | Impact | Completion rate |
| Listings | Inventory | Request status |
| Weekly pickups | Food near you | Organizations |
| Activity this week | Weekly pickups | |
| | Activity this week | |

- **Unchanged:** the hero (`BrandScaffold`, `BrandHeader.Hero`, `DashboardGreeting`), `DashboardIntro`, pull to
  refresh, and the whole-screen `LoadingState` during the first load.
- **The admin's Alert Feed card goes.** Its rows move to the disputes sheet, opened from *Waiting on you*.
- **`DashboardActionCard`** is removed if nothing else uses it.

### Section cards

Every section is a `DashboardSection`. It changes for all its callers:

- **Its title is a heading** (`semantics { heading() }`), so TalkBack users can jump between sections.
- **Its literals become tokens.** `shadowElevation = 1.dp` becomes `SectionElevation`, which is 2dp: the design
  system's value for a section card, so the cards lift a little. `spacedBy(6.dp)` becomes `IconGap`.

Its other callers (`AnalyticsBlocks.kt`, `SettingsScreen.kt`) get the same heading and elevation. That's intended.

### Waiting on you

A `DashboardSection` titled "Waiting on you". It holds one row for each kind of work that has a count above zero, in
the table's order:

| Role | Row (English) | Count | Badge colours, icon | Opens |
|---|---|---|---|---|
| Grocery | **3** requests to approve | `stats.requestStatus.pending` | Pending, `Schedule` | Requests tab |
| Grocery | **1** request to prepare | `stats.requestStatus.approved` | Approved, `ThumbUp` | Requests tab |
| NGO | **2** requests to pick up | `stats.requestStatus.ready` | Ready, `CheckCircle` | My requests tab |
| Admin | **2** organizations to verify | `stats.pendingGroceries + stats.pendingNgos` | Pending, `VerifiedUser` | Verify tab |
| Admin | **3** open disputes | `alertFeed.total` | Rejected, `ReportProblem` | the disputes sheet |

- **A row** is one clickable with `Role.Button` and a `MinTouchTarget` minimum height:
  - a status disc in the status's `*Bg` colour, with the icon in `*OnBg`. The icons match `PickupStatusBadge`'s for
    the same status.
  - the sentence from a `<plurals>`, with the count in bold. It wraps; it never truncates.
  - a `ChevronRight` icon at the end, which isn't read.
- **TalkBack** hears each row as one item: "3 requests to approve", with the click label "Open Requests". The label
  is "Open {tab}", built from the tab's `nav_*` string, or "Open open disputes" for the sheet's row. The builder
  words that last one better, for example "Show open disputes".
- **Tabs open through `navigateToTab`**, as the bar opens them. The Requests tab's first section is already the one
  the row counts ("Needs your action" for the grocery, "Ready to pick up" for the NGO), so the tab doesn't need to
  scroll. The tab comes back as it was left, with its search, chip and scroll, just as it does from the bar.
- **When every count is zero**, the card stays, so the page doesn't jump. It holds one line with a `CheckCircle`
  icon: "Nothing is waiting on you".
- **Before the counts load** the card isn't drawn. The grocery's and NGO's counts come with `stats`, which every
  section below already waits for.
- **The admin's counts come from two loads.** Verify comes from `stats`, disputes from the alert feed. If the alert
  feed fails while `stats` loads, the disputes row reads the feed's last total (0 on a first load). The
  partial-failure snackbar ("Some data couldn't be loaded. Pull down to try again.") already says so. Telling the two apart
  would need new state, which this work doesn't add.
- **Keeping it current.** The counts reload whenever the dashboard comes back into view (see *Reloading on
  return*), on a pull, and, for the admin, on the SignalR events that already reload the figures.

### Today's pickups

A `DashboardSection` titled "Today's pickups", shown only when `todaySummary.upcomingPickups` isn't empty, as now.
One shared component replaces `GroceryUpcomingPickupsTimeline` and `UpcomingPickupsTimeline`.

- **Up to three rows**, then, when there are more, "View all N pickups" (`view_all_pickups`). It opens the Requests
  or My requests tab through `navigateToTab` instead of `navigate`.
- **A row** is one clickable with a `MinTouchTarget` minimum height, and it opens request details for `id`:
  - the pickup time (`pickupTime`, as sent)
  - the food names, joined with ", " as the request cards do, on one line with an ellipsis
  - the other party's name (`ngoName` for the grocery, `groceryName` for the NGO), with the same fallback as
    `groceryLabel()` / `ngoLabel()` when it's blank
  - a `PickupStatusBadge` for the status. It replaces today's coloured status text, the `BrandGreen` and `tertiary`
    tints, and the timeline's dots and line.
- **When the badge doesn't fit** beside the names, at 200% or in long Vietnamese, it goes below them. The builder
  picks the mechanism.
- **TalkBack** hears one item, "14:00, Chicken sausages, AmericanRedCross, Approved", with the click label "Open
  request details" (`cd_open_request_details`).

### Impact, Listings, Inventory and Weekly pickups

These keep their components and their data:

- **`ImpactSummaryRow`**: its 64dp dividers and other literals become tokens.
- **`StatOverview`** for Listings (grocery, admin) and Inventory (NGO): unchanged, read-only.
- **`WeeklyGoalCard`**:
  - `goal_remaining` becomes a `<plurals>`: "1 more pickup to reach your weekly goal" / "%d more pickups to reach
    your weekly goal". Vietnamese is "Còn %d lần nữa để đạt mục tiêu tuần".
  - `weekly_pickups` becomes sentence case, "Weekly pickups".
  - Literals become tokens.

### Food near you (NGO)

`NearbyListingsMiniMap` becomes a `DashboardSection` titled "Food near you":

- **The whole card is one button** that opens the Browse tab (`navigateToTab`). Its title row ends in a
  `ChevronRight`, as the waiting rows do. The "Browse All Listings" button goes, because the card does its job.
- **The map** stays as now, with gestures off and the same pins, and it isn't read. Its 220dp height becomes a token.
- **The count badge** uses `label_n_available` as a `<plurals>` ("1 available" / "%d available"; "%d có sẵn").
- **TalkBack** hears "Food near you, 12 available", with the click label "Open Browse".

### Activity this week (grocery and NGO)

A `DashboardSection` titled "Activity this week". `label_actions_this_week` changes its English to "Activity this
week"; the Vietnamese "Hoạt động tuần này" stays.

- **The sparkline** (`ActivitySparklineCard`):
  - **"Last 7 days" goes.** `periodLabel` loses its English default and becomes optional, and the dashboards pass
    none.
  - **Its title moves** to the section, so it's said once. `title` becomes optional too, and the dashboards pass
    none. `AnalyticsScreen` keeps passing its own title and its translated "Last 30 days", so it doesn't change.
  - **Day labels** come from the app's locale, with no English fallback.
  - **Literals become tokens**: `Color.White` for the dots, the 0.15/0.6/0.35/0.05 alphas and the 76dp height.
- **The rows**: the first five of the feed as *Activity rows*, then "View all N", which opens the activity sheet.
  N is the feed's total, through a new `<plurals>`. The button shows only when the total is more than five.
- **An empty week** shows one line with a `History` icon instead of the chart and rows: "No activity this week
  yet" / "Chưa có hoạt động nào trong tuần này". It replaces the flat chart and "Nothing here yet.".

### Activity rows

One shared component draws a row, on the card and in the sheet:

- **A disc** with the row's icon, tinted `primary` at `Alpha.TileTint`. The status colour is the badge's job.
  - request: `LocalShipping`
  - listing: `AddCircle`
  - inventory: `Inventory`
- **Line 1:** the food names joined with ", ", in a bold body style, on one line with an ellipsis.
- **Line 2:** what happened and how long ago (`DateTimeUtils.getTimeAgo`, so it's local time, and a date after a
  week). It wraps.

  | Viewer | Row | English | Vietnamese |
  |---|---|---|---|
  | Grocery | request | Requested by AmericanRedCross · 3 hours ago | AmericanRedCross đã yêu cầu · 3 giờ trước |
  | Grocery | listing | 12 pieces listed · 5 hours ago | Đã đăng 12 pieces · 5 giờ trước |
  | NGO | request | Requested from Walmart · 1 day ago | Đã gửi yêu cầu đến Walmart · 1 ngày trước |
  | NGO | inventory | 5 kg added to inventory · 2 hours ago | Đã thêm 5 kg vào kho hàng · 2 giờ trước |

  - The party's name falls back like `groceryLabel()` / `ngoLabel()` when it's blank.
  - The quantity and unit are written as `ListingCard` writes them ("{quantity} {unit}"). A whole number shows no
    decimals.
- **At the end, for a request row only:** a `PickupStatusBadge` of the request's status now. It goes below line 2
  when it doesn't fit, as on today's pickups. Listing and inventory rows have no badge (as in the mockup).
- **The whole row is one clickable** with a `MinTouchTarget` minimum height. It opens:

  | Row | Opens | Click label |
  |---|---|---|
  | request | `Screen.RequestDetail` | "Open request details" (`cd_open_request_details`) |
  | listing | `Screen.ListingDetail` | "Open listing details" (new) |
  | inventory | `Screen.InventoryDetail` | "Open inventory item" (new) |

- **TalkBack** hears one item: "Chicken sausages, requested by AmericanRedCross, 3 hours ago, Pending", then the
  click label.
- **A row of a kind or status the app doesn't know** (a newer server) shows its names and time, with no badge, and
  isn't clickable.
- **Rows are divided** by a plain `outlineVariant` divider (today's 0.7 alpha goes).

### The activity sheet

One shared sheet replaces `ActivityHistorySheet`:

- A `ModalBottomSheet` with `skipPartiallyExpanded = true` and the default drag handle.
- **Header:** "Activity this week" in `titleLarge` bold, as My listings' filter sheet titles itself, as a heading.
  At the end, a close `IconButton` with a full `MinTouchTarget` and the content description "Close" (`close`).
- **The rows**, then `PagedFeedFooter`, which loads the next page through the ViewModels' existing
  `loadMoreActivity()`.
- **After a row opens something**, Back returns to the dashboard with the sheet open again, scrolled where it was.
  The sheet's open flag and list state are saveable.

### The disputes sheet (admin)

Replaces the Alert Feed card and `AlertFeedSheet`. It opens from the "open disputes" row.

- **Header:** "Open disputes", then `AlertCountPill` with the total, as a heading. The close button is the same as
  the activity sheet's.
- **A row:**
  - a `ReportProblem` disc in the Rejected status colours
  - line 1: the reason, through `NgoDisputeReason.label(context, reason)`
  - line 2: the NGO's statement (`body`), up to two lines with an ellipsis, left out when blank
  - line 3: `getTimeAgo(createdAt)`

  The "Open ·" prefix goes, since every row in the sheet is open.
- **The row opens** request details for `pickupRequestId`, where the dispute is resolved. Its click label is "Open
  request details". A row without a `pickupRequestId` isn't clickable, as now.
- **Then `PagedFeedFooter`**, through the existing `LoadMoreAlerts` event.
- **If the list empties while the sheet is open** (a pull elsewhere resolved the last one), the sheet shows
  `EmptyState` with "No open disputes".
- **Back** behaves as in the activity sheet.
- **`AlertRowWithDivider`'s conversion** to `ActivityItemData` goes, since that DTO no longer has `title` and
  `subtitle`.

### Admin chart cards

`DrillDownSection` (Completion rate, Request status, Organizations) keeps opening `Screen.AdminStatistics` at its
section:

- **It says where it goes.** `Role.Button` and `onClickLabel`: "Open request statistics" for both request cards,
  "Open organization statistics" for Organizations.
- **The completion rate:** `fontSize = 14.sp` becomes a typography style, and `"$rate%"` becomes a string resource
  (`%1$d%%`).

### Reloading on return

Decided with the user. Today the grocery and NGO dashboards load in `init` and on a pull, and nothing else. The
admin's loads on its own SignalR events too, but resolving a dispute sends none. So without this change, the waiting
card would show the old count right after the user acted on it.

- **When:** each time the dashboard comes back into view after the first load: Back from a tab, from details or from
  a sheet's row, and the app returning from the background. The dashboard's `ON_RESUME` covers all of these. The
  first resume is skipped, because `init` has just loaded.
- **What:**
  - grocery and NGO: everything `loadAll` loads (stats, today's pickups, the activity's first page, and the NGO's
    map listings)
  - admin: the statistics and the alert feed
- **Quietly:**
  - no pull spinner (`isRefreshing` stays false), and no whole-screen `LoadingState`
  - no snackbar when it fails: what's on screen stays, and the next return or a pull tries again
  - a pull still shows its spinner, and still reports a failure as today
- **One load at a time.** Each ViewModel runs its loads one after another, for example behind a `Mutex`.
  - A reload on return that finds a load running is skipped.
  - A pull or an admin SignalR reload that finds one running waits for it, then runs its own.

  This closes *Dashboard activity can go back to an older page* in `TODO.md`. Its race needs two `loadAll`s at once,
  and they can no longer overlap. `FeedPager` doesn't change.
- **An open sheet** (activity or disputes) shows the reloaded feed. `FeedPager.refreshFrom` keeps how far it was read,
  as it does on a pull.

Each ViewModel gains one entry point for this, for example `reloadOnReturn()`, or an event on the admin's
`AdminDashboardEvent`. Its name is the builder's call. No state is added.

### Snackbars

The three screens' collectors call `launchSnackbar(snackbarHostState, event.message)` instead of waiting on
`showSnackbar`. No screen here navigates away after a snackbar, so `LandingMessages` isn't needed. A successful
refresh still shows none.

### The activity API

`ActivityDto` (`Backend/ClearChain.API/DTOs/Organizations/ActivityDto.cs`) becomes:

| Field | Type | Rows | Meaning |
|---|---|---|---|
| `Id` | string | all | unchanged |
| `Kind` | string | all | `listing`, `request` or `inventory` |
| `ItemNames` | string[] | all | the food; one name for a listing or inventory row |
| `Quantity` | decimal? | listing, inventory | the listing's quantity now (what's still listed, as My listings shows it; a partial reservation lowers it); the inventory item's quantity |
| `Unit` | string? | listing, inventory | as stored |
| `PartyName` | string? | request | the other side's name: the NGO for a grocery, the grocery for an NGO |
| `Status` | string? | request | `pending`, `approved`, `ready`, `completed`, `cancelled` or `rejected` |
| `Timestamp` | string | all | unchanged: created at, requested at, received at |
| `RelatedId` | string? | all | unchanged: the listing, request or inventory id |

`Type`, `Title` and `Subtitle` go.

In `GetMyActivity`:

- **Request rows** read `ItemNames` from the request's items (`Include(pr => pr.Items)`), in the order request
  details lists them. A request with no items (made before items existed) uses `[ListingTitle]`.
- **`PartyName`** is the name as stored, or null. The English fallbacks ("An NGO", "the grocery") go, because the
  app has its own.
- **Listing rows** are only the listings a grocery posted, not the reserved part split off one
  (`CartService.ReserveListing` creates that with a new `CreatedAt`, so today each partial reservation shows up as a
  new "listed" row). A listing counts when it has no group or is its group's `OriginalListingId`. The count query
  for `total` uses the same filter.
- **Unchanged:** paging, the merge order, the window and `Timestamp`.

The mobile `ActivityItemData` mirrors it: `kind: String`, `itemNames: List<String> = emptyList()`,
`quantity: Double? = null`, `unit: String? = null`, `partyName: String? = null`, `status: String? = null`, with
`id`, `timestamp` and `relatedId` as now. Nothing caches it in Room. Update the endpoint's doc comment, and the
README's route table if it describes these fields (today it doesn't).

`GetTodaySummary` sends `itemNames` (from the items, the same way) instead of `listingTitle`, and orders the NGO's
list by `PickupTime`. `UpcomingPickupData` swaps `listingTitle: String` for `itemNames: List<String> = emptyList()`.

### Wording

| Where | English | Vietnamese |
|---|---|---|
| Section | Waiting on you | Đang chờ bạn |
| Nothing waiting | Nothing is waiting on you | Không có gì đang chờ bạn |
| Grocery row | %d request to approve / %d requests to approve | %d yêu cầu đang chờ bạn chấp nhận |
| Grocery row | %d request to prepare / %d requests to prepare | %d yêu cầu đang chờ bạn chuẩn bị |
| NGO row | %d request to pick up / %d requests to pick up | %d yêu cầu đang chờ bạn đến nhận |
| Admin row | %d organization to verify / %d organizations to verify | %d tổ chức đang chờ bạn duyệt |
| Admin row | %d open dispute / %d open disputes | %d tranh chấp đang mở |
| Section | Today's pickups | Lấy hàng hôm nay |
| Section | Food near you | Thực phẩm gần bạn |
| Section, sheet | Activity this week | Hoạt động tuần này |
| Empty week | No activity this week yet | Chưa có hoạt động nào trong tuần này |
| Card button | View all %d (plural) | Xem tất cả %d |
| Sheet | Open disputes | Tranh chấp đang mở |
| Sheet, empty | No open disputes | Không có tranh chấp nào đang mở |

- **The activity rows' lines** are in *Activity rows*. Each is one string with two arguments (what, and the time),
  so a language can reorder them.
- **The verbs** are the request flow's: "chấp nhận" for approve, "chuẩn bị" for prepare, "đến nhận" for pick up, and
  "duyệt" for an admin verifying an organization.
- **The click labels** ("Open {tab}", "Show open disputes", "Open listing details", "Open inventory item", "Open
  request statistics", "Open organization statistics") are the builder's to word in Vietnamese, using these terms.
- **Strings that become unused** are removed after a search, for example `section_alert_feed`,
  `section_activity_trend`, `action_browse_all_listings`, and the shortcut cards' titles and subtitles.

### Tokens

Expected additions (names are the builder's; reuse an existing token when the value and meaning match):

- **`Dimens.kt`:**
  - the waiting row's status disc (36dp in the mockup)
  - the activity row's icon disc, if `IconTileSize` (48dp) is too large for it
  - the sparkline's height (76dp)
  - the mini map's height (220dp)
  - the impact row's divider height (64dp)
- **`Color.kt`:** the sparkline's dot fill, today `Color.White`. Use `surface` if that's what it means, so it follows
  the theme.
- **`Alpha.kt`:** the sparkline's fill and line alphas, if no existing one matches.

## Findings map

| Finding | Fixed by |
|---|---|
| 4: "… refreshed" snackbars | already fixed; kept by *Anti-goals* and *Snackbars* |
| 7: inconsistent headers | already fixed; kept by *Page order* ("Unchanged") |
| 23: plural mistake | *The activity API*, *Activity rows*, and today's pickups' `itemNames` |
| Not in the README: activity in UTC with a fixed pattern | *Activity rows* (`getTimeAgo`) |
| Not in the README: a row dated at the request but showing its status | *Activity rows* (the badge) |
| `TODO.md`: snackbars hold up the next event | *Snackbars* |
| `TODO.md`: dashboard activity can go back to an older page | *Reloading on return* (one load at a time) |
| Found in review: the dashboard stays stale after you act | *Reloading on return* |

## Verification

- **Build:**
  - `dotnet build ../ClearChain.sln` and `dotnet format ../ClearChain.sln --verify-no-changes` from
    `Backend/ClearChain.API`
  - `./gradlew assembleDebug spotlessCheck lint` from `Mobile/`
- **The API:** call `my/activity` and `my/today-summary` as a grocery and as an NGO.
  - Each row carries the fields in its *Rows* column.
  - A multi-item request lists every name.
  - A partly reserved listing appears once.
  - `total` matches the rows across pages.
- **On a device or emulator at 720×1280**, for each dashboard, in light and dark, English and Vietnamese, and at 200%
  font scale:
  - **Waiting on you:** with counts, with all zero, and for the admin with the alert feed failing (airplane mode
    after the stats load).
  - **Today's pickups:** none, one, more than three, and a multi-item request.
  - **Activity:** an empty week, under five rows, more than five. Each kind of row, and each request status,
    including rejected. Open each kind, and go Back from the sheet.
  - **The disputes sheet:** a long statement, a blank one, more than one page.
- **Reloading on return:**
  - Approve a request from the waiting row's tab, then go back to Home: the count drops without a pull.
  - Resolve a dispute from the disputes sheet, then go Back: the sheet and the count no longer show it.
  - Switch on airplane mode, leave and come back: nothing changes, no spinner, no snackbar.
  - Pull during a reload on return: the spinner shows until both have landed, and the activity list doesn't jump
    back to an older page.
  - Background the app and bring it back: the dashboard reloads once.
- **TalkBack:** the waiting rows ("3 requests to approve", "Open Requests"), section headings, one announcement per
  activity row and pickup row with its click label, the map card, the chart cards' labels, and the sheets' close
  buttons.
- **The time zone:** with the emulator in Asia/Ho_Chi_Minh, a new request's activity row says "Just now", and an
  older one shows the local date.
- **Navigation:** the list in *Anti-goals*.
- **Real rows.** The checks need listings, requests and inventory on the test accounts, and creating them writes to
  the live database and notifies the other party.

## Documentation

- **`CLAUDE.md`** (*Mobile architecture*): a *Dashboards* entry for:
  - the page order's rule: what's waiting first, no shortcut cards
  - the waiting card and its counts' sources
  - the shared activity row and sheet, and that the app writes activity text from the API's facts
  - that each dashboard reloads quietly on return, one load at a time
- **`TODO.md`:**
  - remove *Dashboard activity can go back to an older page*. Keep its two notes under *In the same code* (the
    double download past 200 items, the two identical `loadActivity` functions) as a smaller entry, unless the build
    clears them.
  - remove `GroceryDashboardScreen`, `NgoDashboardScreen` and `AdminDashboardScreen` from *Snackbars hold up the
    next event*
  - add *Today's pickups use the server's UTC date*
  - add *Request lists load only the newest 20 requests*, which links to the waiting counts
- **`README.md`:** only if its route table describes the activity or today-summary fields.

## Left to the builder

- The file split for the shared components and their names, within *Approaches*' rule.
- Token and string key names, and the Vietnamese for the click labels within *Wording*'s terms.
- How the badge drops below the text when it doesn't fit, on activity and pickup rows.
- How the count is set in bold inside a translated plural.
- How the whole map card takes the click while the map has gestures off.
