# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

ClearChain connects grocery stores (post surplus as listings) with NGOs (claim it as pickup requests, then
track it as inventory); admins verify organizations and resolve disputes. Two apps share one repo:
`Backend/` (ASP.NET Core 8 API + SignalR + Hangfire, PostgreSQL on Supabase) and `Mobile/` (Kotlin, Jetpack
Compose, Hilt). The README holds setup, every config variable, the hub/event table, the job schedule and
the route list. Read it rather than re-deriving those, and keep its tables up to date when you change them.

## Commands

Backend (run from `Backend/ClearChain.API`, because `.env` and `firebase-adminsdk.json` are read from the
current directory):

```bash
dotnet run                                   # http profile, port 5000, Development (Swagger at /swagger)
dotnet build ../ClearChain.sln
dotnet build ClearChain.API.csproj -o <scratch-dir>   # compile-check while the API is running (it locks bin/*.dll)
dotnet format ../ClearChain.sln --verify-no-changes   # style per .editorconfig
```

Mobile (from `Mobile/`; on PowerShell use `.\gradlew.bat`):

```bash
./gradlew assembleDebug
./gradlew installDebug
./gradlew spotlessCheck      # ktlint 1.0.1 via Spotless; spotlessApply to fix
./gradlew lint
```

There are **no automated tests**. The test projects were removed on purpose (commit `f560fe2`), so
verify changes by building, running `spotlessCheck`/`lint`, and exercising the flow. There are also
**no EF migrations**, and `DATABASE_URL` is normally a live Supabase database, so running the API or the
app writes real rows.

## Backend architecture

Three projects: `ClearChain.Domain` (entities and enums, no dependencies), `ClearChain.Infrastructure`
(only `ApplicationDbContext`), and `ClearChain.API` (everything else). `Program.cs` holds all DI, auth,
the Hangfire job registrations and the hub routes.

- **Required config fails fast.** `Program.cs` throws at startup if a key in `requiredConfigKeys` is
  missing. A new required variable goes in that list, in `.env.example` and in the README's table.
- **Data access is mostly in controllers.** Most controllers query `ApplicationDbContext` directly. Auth
  and organization logic sits in `AuthService` and `OrganizationService`. The two flows that move stock,
  `CartService` and `PickupRequestService`, return a result record with an error enum
  (`CartServiceResult`/`CartServiceError`, `PickupRequestServiceResult`/`PickupRequestServiceError`) that
  the controller maps to an HTTP status.
- **Response shape.** Every error carries a top-level `message`. Successes wrap the payload in `data`,
  often alongside a `message`. Paged lists add `total`, `page`, `pageSize` and `totalPages`, and
  `Common/PageRequest.cs` does the clamping. The app reads `message` from error bodies
  (`util/ApiErrorUtils.kt`), so server error text is what users see, and it is English only.
  `ErrorHandlingMiddleware` maps `ArgumentException` to 400, `KeyNotFoundException` to 404 and
  `UnauthorizedAccessException` to 401.
- **Identity and roles.** Use `this.TryGetUserId(out var userId)` (`Common/ControllerBaseExtensions.cs`).
  The role is the string `Organization.Type` (`grocery` / `ngo` / `admin`), also issued as the JWT role
  claim. Endpoints that create activity carry `[RequireVerifiedOrganization]`, which reads the DB on
  every call. `DeletedAccountTokenCheck` runs on token validation and caches its answer for one minute.
- **Schema conventions.** Table names and column names are all lowercase (the column name is the
  property name lowercased, in a loop at the end of `OnModelCreating`). Enums are stored as lowercase
  strings. Because there are no migrations, adding, dropping or renaming a column also needs the matching
  SQL run against the database by hand.
- **Stock accounting.** A `ListingGroup` holds the totals for one posted item (`TotalAvailable`,
  `TotalReserved`, `TotalCompleted`, `TotalRemoved`). Reserving part of a listing splits off a child
  `ClearanceListing` in the same group with `Status = Reserved` (`CartService.ReserveListing`). Cart
  checkout is per grocery and creates one `PickupRequest` with many `PickupRequestItem`s, each holding a
  snapshot of the listing's title, unit and photo. `ClearanceListing` and `ListingGroup` use Postgres
  `xmin` as an optimistic concurrency token. Any code that changes quantities must keep the group totals
  consistent and handle `DbUpdateConcurrencyException`, usually by returning a Conflict.
- **Notifications have two paths, and a state change usually uses both:**
  1. `I{Pickup,Listing,Inventory,Admin}NotificationService` broadcast data events over SignalR to hub
     groups (`user_{id}`, `all_listings`, `listing_{id}`, `pickup_{id}`, `item_{id}`, `admins`). These keep
     open screens live.
  2. `PushNotificationService.SendNotificationAsync` sends user-facing notifications. It saves an inbox
     row, broadcasts it on `NotificationHub`, then pushes it over FCM. Each step can fail without
     stopping the others, and the client uses the inbox row's id to drop duplicates. A push fanned out
     to every NGO or admin (`SendToOrganizationType`) carries no row id, because each recipient's row
     has its own, so `FCMService` syncs the inbox instead of saving a second copy. With no
     `firebase-adminsdk.json`, push is skipped and the other two steps still run. Each notification
     also carries `NotificationFacts`, and the app writes its title and body from them
     (`notificationText`) for the inbox and the phone's alert; the stored English text is for
     older app versions.

  `ListingsController.CreateListing` is a compact example of the full sequence.
- **Background jobs** live in `Jobs/NotificationJobs.cs` and are registered with cron expressions in
  `Program.cs`. A new job also needs an entry in the hard-coded `/api/health/jobs` list and in the README.

## Mobile architecture

The package is `com.clearchain.app`, split into `data` / `domain` / `presentation` layers wired with Hilt
(`di/`).

- **Two data-access styles.** The core entities (auth, listings, pickup requests, inventory,
  notifications, organizations) go through `domain/repository` interfaces and use cases. Their
  `*RepositoryImpl` writes API results to Room and falls back to the Room cache when the network fails.
  The other features (cart, disputes, messages, reviews, saved listings, admin, image analysis) inject the
  Retrofit `*Api` straight into the ViewModel.
- **Screen pattern.** Each feature folder has `XScreen`, `XViewModel`, `XState` and `XEvent`. `XState` is
  an immutable data class held in a `MutableStateFlow` and changed with `_state.update { it.copy(...) }`.
  `XEvent` is a sealed class handled by `onEvent()`. One-shot effects go through
  `Channel<UiEvent>` (`util/UiEvent.kt`: snackbar, navigate, navigate up, share file). Server-paged feeds
  use `util/FeedPager.kt`.
- **Shell pieces.**
  - **Bottom bar.** Five tabs for every role; NGOs reach Cart from Browse. All labels share one size:
    the user's text size, unless a label wouldn't fit in two lines. `NavController.navigateToTab`
    (`navigation/BottomNavBar.kt`) opens a tab the way the bar does.
  - **Titles.** Tab screens with a search row have no visible title: the search row is the header, and
    the root sets `semantics { paneTitle = … }` to its `nav_*` label so screen readers name the screen.
    Stats, Create listing (a tab with no search row, so its title row has no back button) and every
    screen opened from a tab start with `ScreenTitleRow`, padded by `ScreenHPadding`. Its title wraps and
    is a heading. A screen's extra actions are icon buttons (`ClearChainActionIconButton`) at the end of
    that row, like Create's Preview, the pencil on listing details and on Account details, and request
    details' Messages ("Messages with Walmart") or Share receipt.
  - **List states.** A list screen's states go through `ListArea`/`ListAreaState`, which keeps loading,
    error and empty states inside the pull area. Pull is off during the first load and on errors;
    `HapticPullToRefreshBox(enabled = …)` and `BrandScaffold(refreshEnabled = …)` do the same elsewhere.
    A sectioned list (My listings, both request lists, Inventory, and the admin's Verify and History) heads
    each section with `ListSectionHeading`. The request lists group by whose turn it is through
    `requestSectionItems` (`RequestSections.kt`): the grocery's needs your action, waiting for pickup,
    finished; the NGO's ready to pick up, waiting for the grocery, finished. History groups by what an admin
    might act on (`adminRequestSectionItems`, same file): open disputes, waiting over 3 days, under way,
    finished. Verify groups by verification status (`verificationSectionItems`): waiting for review,
    approved, rejected. Inventory groups by what to hand out next (`InventorySection`): expiring soon, in
    stock, expired, distributed. Each section keeps the list's sort.
    "Expiring soon" is `EXPIRING_SOON_DAYS` (three days, beside `daysUntil` in `ListingCard.kt`) for My
    listings and Inventory alike, as for the photo strip and the expiry colour.
  - **Loading and empty.** `LoadingIndicators.kt` holds the three kinds of waiting. The area spinner
    stays invisible for its first 300ms, so a load from the cache doesn't flash it. `EmptyState`
    scrolls in an area of bounded height and keeps its natural height inside a parent that scrolls.
  - **Snackbars** go through `ClearChainSnackbarHost`. A successful refresh doesn't get one, because
    the pull indicator already shows it's done. Failures and the results of user actions do. Event
    collectors show them with `launchSnackbar`, which doesn't wait: the event channels have no buffer,
    so a collector that waits for a snackbar holds up the next event. `TODO.md` lists the screens whose
    collectors still wait. A screen that closes after a success posts its message to `LandingMessages`
    right after navigating, and the next resumed snackbar host shows it.
  - **Bottom action bars.** A screen that keeps its main action at the bottom (listing details, the
    location picker, the pickup form, Create and Edit listing, My listings' and Inventory's bulk
    actions, request details and its report form, item details, Account details' edit form, Change
    password) puts it in a `BottomActionBar`, whose KDoc gives the `Scaffold` to use. The bar rides
    above the keyboard and wraps. Two buttons side by side go in an `EqualOrStackedRow`, so they stack
    when either doesn't fit. On a tab screen the bar sits above the tab bar. A grocery's own listing gets a bar that follows
    its status (archive or restore beside delete, delete alone, or the way to Requests when reserved).
    Request details' bar (`RequestDetailBar`) follows the viewer and status the same way.
  - **Cart controls.** On Browse's cards and map pop-up, the cart control is `ListingCartAction`: a
    labelled Add, then a quantity chip that opens into `ClearChainQuantityStepper` and a bin. Listing
    details and Cart show the stepper and the bin themselves. "−" stops at 1, and every bin opens
    `RemoveFromCartDialog`, so nothing leaves the cart without asking. Why an item can't be requested
    is `CartItemData.note()` (`ngo/cart/CartItemNotes.kt`), shown in Cart and on the pickup form.
  - **Rows that wrap.** `ResultsCountAndSort` is a list's count and its sort. It takes the count's
    plural (`countLabel`), and the sort goes below the count when both don't fit on one line.
    `EqualOrStackedRow` shares the width between its children, or stacks them when one of them doesn't
    fit its share on one line. With `equalHeights`, children side by side all take the tallest one's
    height, so tiles with a background line up (the public profile's Impact tiles). `FilterChipsFlow`
    is `FilterChipsRow`'s single choice for inside a card: no screen gutter, and the chips wrap onto a
    second line instead of scrolling past the card's edge (Stats' leaderboard side).
  - **Menus.** A grouped menu (Settings, Profile) is a `DashboardSection` with a blank title holding
    `MenuRow`s split by `MenuRowDivider`. A row that opens a screen ends in a chevron
    (`MenuRowTrailingIcon`); one that opens a dialog has none. Settings' Theme and Language show their
    value as the subtitle and open a radio dialog, and a switch row is one
    `toggleable(role = Role.Switch)` whose `Switch` takes no click of its own.
  - **Organization page.** Account details and the public profile draw one page,
    `OrganizationProfileSections`, from `OrganizationProfileInfo` (mapped from `Organization` or
    `PublicProfileData`): the header card, About, Location and hours, Contact, and Impact for visitors.
    The owner sees "Not set" for a blank; a visitor sees blanks left out. Only groceries have a rating
    line or pickup instructions. The header grows with its content, so it never leaves an empty band,
    and its badge shows the verification status. The address, email and phone are link rows named by
    what they do (directions, send an email, call). The admin's organization review draws the same page
    as its owner sees it (blanks as "Not set") with `forReview`, which leaves out the rating line and the
    pickup instructions, and puts the rejection reason and the verification document in `afterHeader`.
  - **Full-screen photos.** `FullPhotoDialog` shows a photo on black in both themes (`PhotoViewerBackground`),
    with pinch-to-zoom. Pass `contentDescription` to say what it shows ("Kroger's verification
    document"); without one it reads as a proof photo.
  - **Maps.** Every map is a `ClearChainMap`, which follows the app's theme (Settings can override the
    system's). A search area is drawn with `SearchAreaCircle` and framed with `searchAreaZoom`, which
    fits the whole circle.
  - **Avatars.** A clickable `AvatarImage` takes `clickLabel`, so it's announced by what it opens
    ("Open account details") rather than as a picture. A clickable `OverlayAvatar` names itself ("Open
    Walmart's profile"), and one that isn't clickable isn't read.
  - **Category chip.** A food category shows as one grey chip (`CategoryBadge`), translated, for listings and
    inventory alike. Categories have no colours of their own. Inventory stores its category as text:
    `inventoryCategoryLabel` translates a known one and formats the rest, for `InventoryCategoryBadge` and
    wherever the category is plain text (the inventory row, the QR label).
  - **Charts** (`AnalyticsCharts.kt`, `ActivitySparklineCard.kt`). A part-to-whole figure is a `DonutChart`:
    its slices add up to the number in its centre, its legend names every slice with its count, and with
    large text the ring grows and the legend drops below it when it would get less than half the width.
    Requests are always a `RequestsRing`, whose centre is `completionPercent` (completed over every
    request, rounded): the one completion rate, which the admin dashboard's meter uses too. A bar against
    a scale is a `MeterBar`, and a chart with nothing to show says so with `ChartEmptyNote`. The sparkline
    writes its dates through `formatShortDate` and thins them out when they don't fit. Red is for errors
    only: a low rate or a dispute reason is never red. To screen readers a ring's canvas is silent, its
    centre reads as one ("60% completed") and so does each legend row ("Completed, 3"); the sparkline's
    date labels are silent, and its `summary` makes the whole chart one sentence ("4 actions in the last
    30 days").
  - **Quantities.** `quantityText` (`Quantity.kt`) writes a quantity and its unit in the app's language
    ("2 kg", "5 cái"). The inventory screens, notifications and the impact row use it; other screens
    still show the stored unit. `quantityText(context, …)` does the same outside composition, for text a service or a
    ViewModel builds.
  - **QR labels.** `QrCode` draws a code black on white (`LabelColors`) in both themes, because scanners
    need dark on light. `InventoryLabelLink` builds and reads an item's link, `clearchain://inventory/{id}`,
    which opens item details. Inventory's scan button reads labels through Google's code scanner
    (`rememberLabelScanner`), which needs Google Play services and no camera permission.
    Item details' title-row icon opens `QrLabelSheet`. `InventoryLabel` draws the label once, in the app's
    language, for the sheet and for the PNG that Share label sends.
  - **Listing cards.** `ListingCard(preview = true)` shows a listing that isn't posted yet: a blank
    title, quantity, expiry or category (`categoryMissing`) says what's missing in its place, the
    grocery's avatar shows without a click, and nothing on it is clickable. Outside the preview, a
    listing with no expiry date leaves out its expiry row. My listings uses the compact `ListingRow`
    (`grocery/mylistings`) instead, grouped into sections by what needs attention. Inventory uses
    `InventoryRow` (`ngo/inventory`) the same way, with a labelled Distribute in place of the pencil. A
    button whose label repeats down a list names its item to screen readers: `ClearChainOutlinedButton`
    takes `contentDescription` ("Distribute Bananas"), as the pencil is "Edit Chicken sausages".
  - **Selecting rows.** While a list is selecting, each row is one checkbox
    (`toggleable(role = Role.Checkbox)`) and draws `SelectionCircleButton(onCheckedChange = null)`,
    which isn't read. The select-all circle passes `name` ("Select all", "Clear selection"); a clickable
    circle must have one. A bulk action asks first, with the count in its dialog's title. My listings and
    Inventory work this way. Verify has no selection: an admin decides one organization at a time.
  - **Verify** (`admin/verification`). The queue groups `OrganizationRow`s into Waiting for review,
    Approved and Rejected (`verificationSectionItems`), and a row opens the organization's review
    (`VerificationReviewScreen`). The review takes `VerificationQueueViewModel` from the Verify tab's
    back-stack entry, so it reads the list the queue loaded. It shows the organization page in review mode
    (`OrganizationProfileSections(forReview = true)`, blanks as "Not set"), the verification document, and
    a rejected organization's reason; while it's pending, Reject and Approve sit in a `BottomActionBar`.
    Approving takes the six-item checklist (`ApproveOrganizationDialog`) and rejecting a reason
    (`RejectOrganizationDialog`). A decision sends its message on `decided`, which only the review
    collects: it closes and posts the message to `LandingMessages`.
  - **Request status.** `requestStatusText(request, viewer)` gives a request's headline and the line
    under it, and both the request card and request details use it. While someone has to act, it
    says "Waiting for {who} to {step} it" ("you" on the viewer's turn); once finished, the outcome,
    plus "by {party}" when the other party caused it. The line shows only a date the app has. A
    party's name is shown or announced through `groceryLabel()` / `ngoLabel()`, which fall back to
    "Grocery store" / "NGO" when it's blank.
  - **Request cards.** `RequestCard` names the food on one line under its thumbnails. An active
    request shows its pickup time, expiry and handling notes; a finished one shows only its status
    line's date, with no expiry colour. While it's the other side's turn, a grey waiting line uses
    the headline. Its actions follow the viewer and status, and Reject and Cancel request ask first.
    The whole card opens details. A clickable `ClearChainCard` takes `onClickLabel` to say what it
    opens ("Open request details"). An admin's card (History) names both parties ("Walmart, to
    AmericanRedCross", read "From Walmart to AmericanRedCross"), always shows who an active request
    waits on, adds the days once it has waited over 3 (`waitingDays`), shows its dispute's status, and
    has no actions. History groups requests into Open disputes, Waiting over 3 days, Under way and
    Finished (`adminRequestSectionItems`).
  - **Request details** (`shared/requestdetail`) start with `RequestStatusCard`: the headline, its
    line and four labelled steps, read as one ("Step 3 of 4: Ready"), or a cancel mark once a request
    is cancelled or rejected. It's a `SectionCard` with a blank title, which leaves out the title
    row. The sections follow the viewer and status (`RequestDetailContent`): when and where
    (`RequestPickupCard`, which opens the other party's profile) before what (`RequestItemsCard`)
    while a request is active, and the rating first once it's done. The NGO rates from the stars on
    `RateYourPickupCard`, which open `RatingDialog` at the star tapped; nothing pops up by itself.
  - **Item details** (`ngo/inventorydetail`) start with the photo (status badge, and the expiry strip
    until the food goes out), then the name with its category chip through `BadgeBesideOrBelow`, and one
    line of quantity and the item's dated line. That line comes from `inventoryStatusLine`, which
    `InventoryRow` shows too: the expiry while in stock, else when it expired or went out. A Timeline
    card puts received, expiry and distribution in date order, and "Where it came from" names the store
    (opening its profile) and the pickup's own items (opening the request). While the food is in stock,
    Mark as distributed sits in a `BottomActionBar` and the QR label in the title row. Distributing asks
    first through `DistributeConfirmDialog`, which the list's rows use as well, because the server can't
    undo it.
  - **Activity rows.** The activity feed sends facts (kind, food names, quantity and unit, the other party,
    the request's status), and `ActivityRow` writes the line in the app's language ("Requested by
    AmericanRedCross · 3 hours ago"). A request's row is dated when it was requested and shows its status
    now as a badge. `BadgeBesideOrBelow` puts a badge after the text, or under it when the text would get
    less than half the width. `ActivityItemData.route()` says what a row opens (the request, listing or
    inventory item), and `pickupRequestStatusOf(key)` reads the API's lowercase status key, for today's
    pickups too.
  - **Help.** `faqGroupsFor(role)` (`help/FaqContent.kt`) gives the reader's role's groups, then "Your
    account"; an organization on Pending review gets the same list. Each question is a folding row,
    read with "Collapsed" or "Expanded". The answers name the app's real buttons, so renaming a
    button means rewording its answer in both strings files.
  - **Inbox.** Notifications are grouped by the day they arrived ("Today", "Yesterday", then the date),
    each day a heading over a card of rows. A row is written by `notificationText`, takes its icon from
    `NotificationKind` (both in `presentation/notifications`) and is laid out like an activity row; an
    unread row is tinted, bold and dotted, and read as "Unread". Each row opens
    `notificationDestination`, announced by where it goes, and a row with no destination isn't
    clickable. Mark all as read and Clear all are title-row icon buttons, and Clear all asks first.
  - **Feed sheets.** A sheet that pages through a feed (`ActivitySheet`, the admin's `DisputesSheet`)
    opens fully expanded, starts with `FeedSheetHeader` (the title as a heading, an optional count and
    a full-size close button) and ends with `PagedFeedFooter`. A row that opens another screen hides
    the sheet and sets a saved "reopen" flag. The screen's `LifecycleEventEffect(ON_RESUME)` shows the
    sheet again, and the list state lives in the screen, so Back returns to the same place. A sheet the
    user closed stays closed.
- **Realtime.** `data/remote/signalr/SignalRService.kt` is a singleton that holds connections to all five
  hubs and exposes one `SharedFlow` per server event. ViewModels collect those flows.
  `RealtimeLifecycleObserver` connects when the app comes to the foreground and disconnects when it goes
  to the background. Joined rooms are replayed on reconnect. The SignalR client parses events with Gson,
  which ignores Kotlin defaults, so a field a DTO it parses may lack is nullable (as in
  `NotificationFactsDto`).
- **Phone alerts.** `FCMService` writes each alert with `notificationText(applicationContext, …)`, in the
  language set when it arrives, and names its channel from strings. A tapped alert's intent carries
  `type`, `relatedId` and `notificationId`. `MainActivity` marks the row read and posts its
  `notificationDestination` to `PendingAlertRoute`. From a cold start, Splash opens it on top of the
  role's dashboard after its session and verification gates; while the app runs, `NavGraph` opens it
  once the user is past the sign-in and first-run screens. `openNotificationDestination` opens a
  destination for both and for the inbox: a tab through `navigateToTab`, anything else on top.
  Verification alerts recreate the activity instead, so Splash's gate decides where they land.
- **Networking.** `util/Constants.kt` derives both `BASE_URL` and the SignalR root from the
  `API_BASE_URL` build config field. `AuthInterceptor` attaches the token and `TokenAuthenticator`
  refreshes it on a 401. `Json { ignoreUnknownKeys = true }`, so extra server fields are harmless, but a
  missing non-nullable field fails to parse.
- **Room** (`data/local/database/ClearChainDatabase.kt`) uses `fallbackToDestructiveMigration`. Changing
  an entity means bumping `version`, which wipes the cache, including the stored auth token, so every
  user is signed out once.
- **Strings.** Every user-visible string must exist in both `res/values/strings.xml` (en) and
  `res/values-vi/strings.xml` (vi). Counts use `<plurals>`. The language switches at runtime from
  Settings, which is why the bundle's language split is disabled. `ClearChainApplication` resolves
  resources in that language too, so a ViewModel's `context.getString` through `@ApplicationContext`
  is translated.
- **Theme tokens.** `ui/theme` mirrors the ClearChain design system: `Color.kt` (with `ExpiryColors`,
  `OnBrandGradient`, and `LabelColors` for the printed QR label and the `PhotoViewer` colours, which have no
  design-system token),
  `Type.kt` (plus the wordmark and eyebrow styles), `Shape.kt`, `Spacing.kt`, `Dimens.kt` (component sizes)
  and `Alpha.kt` (opacities). Each declaration's KDoc names its design system token. Shared components use
  these names rather than repeating dp, alpha or colour literals, so a change to a token is one edit. Code
  that needs to know whether the theme is dark asks `MaterialTheme.colorScheme.isDark`, because Settings can
  override the system's theme. Rating stars use `RatingStar`, through `RatingStars` (showing a rating) and
  `RatingStarsInput` (rating).
- **System bars.** `MainActivity`'s outer `Scaffold` applies no system-bar insets. `NavGraph` registers
  every route through `destination(…)` with a `SystemBarInsets`: `None` for the seven sign-in and
  first-run routes (Splash, Login, Register, ForgotPassword, EmailVerification, Onboarding,
  PendingReview), which draw behind both bars; `NavigationBar` for the three dashboards and Profile,
  whose gradient runs behind the status bar; `StatusBar` for listing details, Edit listing, the location
  picker, the pickup form, request details, item details, Account details, Change password and the admin's
  organization review, whose `BottomActionBar` runs behind the navigation bar; `Both` for everything else.
  It also provides each destination's transition as `LocalDestinationTransition`.
- **Dashboards.**
  - **The page.** Each dashboard leads with `WaitingOnYouCard`: what's waiting on the viewer, one row
    per kind of work (`WaitingItem`), each opening where it's done. Its counts are the request lists'
    "your turn" sections (the grocery's pending and approved, the NGO's ready) and, for the admin,
    organizations to verify and open disputes. There are no shortcut cards; the tab bar opens the
    tabs. A row that opens a tab does it through `navigateToTab` and is announced with `cd_open_tab`
    ("Open Requests").
  - **Cards.** Every card is a `DashboardSection`, whose title is a heading; a blank title with no
    action leaves out the title row. `TodaysPickupsCard` (three rows, then "View all N pickups") and
    `ActivityWeekSection` (the sparkline, five `ActivityRows`, then "View all N", or one line for an
    empty week) serve both the grocery and the NGO. `ActivitySparklineCard` has no title of its own;
    the section around it titles it.
  - **Loading.** Each dashboard ViewModel runs one load at a time behind a `Mutex` and reloads quietly
    on `ON_RESUME` (`reloadOnReturn()`, or the admin's `ReloadOnReturn` event), with no spinner or
    snackbar. A reload on return is skipped while another load runs; a pull waits for it.
- **Brand screens** (sign-in, first run, the three dashboards and Profile) are built on `BrandScaffold`
  (`presentation/components`). It takes either `BrandHeader.Hero(content)` or `BrandHeader.Compact`: a
  title, an optional back circle and onboarding's step bars. The hero holds Login's `LogoHero`, a
  dashboard's `DashboardGreeting` or Profile's avatar block; it scrolls away with the content, can pull
  to refresh, and keeps a teal strip pinned behind the status bar. Only text that passes contrast on
  the gradient sits there: a dashboard's role eyebrow and subtitle go on the sheet in `DashboardIntro`.
  Content sits on a sheet with rounded top corners, and there's an optional fixed `bottomBar`. While a
  brand screen is shown, `LightStatusBarIcons` keeps the status-bar icons light. It counts its callers,
  and through `LocalDestinationTransition` it switches at a crossfade's midpoint, so the icons change
  once between a brand screen and a plain one and never between two brand screens. Splash uses
  `BrandGradient` and `LightStatusBarIcons` directly.
- **Form pieces.**
  - **Clear buttons.** `ClearChainTextField`, `TimePickerField` and `DatePickerField` name their clear
    button "Clear <label>". The label comes from `clearLabel`, then the field's own `label`, then the
    enclosing `FieldCard` (through `LocalFieldLabel`). When none of those exists, the button says
    "Clear text", "Clear time" or "Clear date". Pass `clearLabel` when two fields share one card, as the
    opening and closing hours do.
  - **Heights.** Buttons and fields have a 32dp minimum height (`heightIn(min = …)`), so they grow
    with large text. Don't put a fixed height back on them.
  - **One-time codes** use `CodeInputField`. It's a single text field drawn as cells, so screen
    readers hear one field.
  - **Dates** are shown through `DateTimeUtils.formatDate`, which writes them in the app language's own
    order ("Nov 17, 2026", "17 thg 11, 2026"). Server times are UTC instants; `DateTimeUtils` shows
    them in the phone's time zone, in 24-hour time ("19:31"). Plain dates (`yyyy-MM-dd`, such as
    pickup and expiry dates) have no time zone and never move. Short dates without a year
    ("Oct 12", "12 thg 10") go through `DateTimeUtils.formatShortDate`, in the language's own order.
  - **Picker fields.** A date or time field is one button, named by its label and then its value or
    placeholder (`pickerFieldName`). `TimePickerField` can offer part of the day (`hours`,
    `minutesForHour`), and doesn't open when there are no hours.
  - **Dropdowns** use `DropdownField`, named like the picker fields: its label, then its value or
    placeholder ("Category, Meat").
  - **Listing form.** Create and Edit share `ListingFormFields` (`grocery/listingform`). It checks its
    fields with `listingFormProblems`, the ViewModels' rules, and shows a ViewModel error only while its
    own check agrees, so a value AI fills in clears an earlier error. Each field's label row is drawn by
    the form, which hands the label to the field through `LocalFieldLabel`; a field in `aiFilled`
    carries an "AI" mark there until it changes.
  - **Submitting a form.** The submit button in the bar stays enabled. A press with problems marks the
    fields, shows `FixFieldsLine` (a shared component: "Fix 2 fields to …") above the button and
    scrolls to the first (`ListingFormScroll.showFirst` on the listing form). The NGO's report form on
    request details (`ReportIssueScreen`), Account details' edit form and Change password
    (`ChangePasswordScreen`, whose rules tick as the new password is typed) work the same way. The
    report form swaps in for the details while it's open, as Create swaps in its preview. Leaving a
    form with unsaved input asks first ("Discard this listing?" on Create, "Discard changes?" on Edit,
    Account details and Change password).
  - **Rejected input.** When the server refuses what was typed (a wrong current password on Change
    password, a wrong password in Delete account's dialog), the ViewModel keeps a translated message in
    state (`changePasswordError`, `deleteAccountError`) rather than sending a snackbar. The field shows
    it as its error and keeps what was typed, a form counts it in `FixFieldsLine`, and typing in the
    field clears it. A dialog like that stays open until its call succeeds, and scrolls its own
    `content`, because `ConfirmDialog`'s body doesn't scroll.
  - **Optional fields** set `isOptional`, which adds the translated "(optional)" after the label
    (`OptionalFieldLabel`). The label's own string leaves it out.
  - **Radio groups** are `RadioOptionRow`s in a `Modifier.selectableGroup()` column. The whole row
    is one radio button with a full touch target, and its label wraps (the report form's reasons,
    the admin's dispute outcomes).
  - **The status picture** (the icon in a disc inside two rings) is `StatusDisc`. `EmptyState` uses it.
  - **Address entry.** `AddressSuggestionField` shows its suggestions in the layout under the field,
    only while the field has focus, and only US addresses.
- **Launcher icon and splash.** The adaptive icon (`res/drawable/ic_launcher_*`) and the Android 12+
  system splash (`res/values-v31/themes.xml`, `res/drawable/splash_mark.xml`) use colours from
  `res/values/colors.xml`. Those colours copy `BrandTeal`, `BrandGreen`, and `OnBrandGradient` at
  `Alpha.LogoDisc`, so change them together with `Color.kt`. `splash_mark` draws the app splash's
  96dp disc with its 56dp leaf (`LogoDiscSplashSize`, `LogoMarkSplashSize`) at the screen's centre,
  so the system splash hands over to the app splash without a jump. Change the two together.

## Contracts that span both apps

- An API change is end to end. Update the backend DTO, the mobile DTO in `data/remote/dto`, the domain
  model, and the Room entity if the data is cached. Recent commits remove unused fields from all of these
  layers together.
- SignalR event names are plain strings, `SendAsync("ListingCreated", ...)` on the server and a matching
  handler in `SignalRService`. Rename or add them on both sides and in the README's hub table.
- Dispute reason keys in `Backend/.../DTOs/Disputes/DisputeReasons.cs` must match `NgoDisputeReason` in
  `Mobile/.../presentation/dispute/DisputeComponents.kt`. The server stores and returns keys and the app
  translates them through `NgoDisputeReason.label(key)`, which shows the stored text for a value
  saved before keys existed. Nothing checks that the two lists match.
- The activity feed's `kind` (`listing`, `request`, `inventory`) and request `status` keys, set in
  `OrganizationsController.GetMyActivity`, must match `ActivityKind` and `pickupRequestStatusOf` in
  `Mobile/.../presentation/components/ActivityRow.kt`. A kind the app doesn't know shows the row's names
  and time, and the row can't be opened; a status it doesn't know drops the badge. Nothing checks that
  the two match.
- Notification `type` keys, set in `PushNotificationService`, and the fact names in `NotificationFacts`
  must match `NotificationKind` and `NotificationFactsDto` in `Mobile/.../presentation/notifications/`.
  The `outcome` values (`for_you`, `for_other`, `dismissed`, from the reader's side) and `cause` values
  (`account_closed`, `no_answer`) are fixed. A type the app doesn't know, or facts missing what its
  wording needs, shows the stored English text with its emoji removed. Nothing checks that the two
  match.
- `CartItemData.note()` in the app repeats the rules of `CartService.ValidateItems`, so that the notes are
  in the app's language. A new rule on the server needs a note in the app. Until it has one, the app
  shows the server's English `InvalidReason`.
- Upload size and type limits in `Common/StorageBucketPolicy.cs` must match the Supabase bucket settings.

## Code style

The rules come from `.editorconfig` and `.gitattributes`. Files use LF line endings and 4-space indents.
Lines should stay under 120 columns, but this isn't enforced for Kotlin.

- **C#.** Use file-scoped namespaces, opening braces on their own line, `_camelCase` private fields, and
  an `I` prefix on interfaces.
- **Kotlin.** Star imports are the agreed style, there are no trailing commas, and `@Composable` functions
  are PascalCase. A file can hold several composables. The ktlint rule overrides appear in both
  `.editorconfig` and `Mobile/build.gradle.kts`, so change both together.
- **Comments** (commit `ff17ee3`):
  - Document declarations with doc comments (KDoc or XML `<summary>`) and keep `//` for notes inside
    method bodies.
  - Section dividers look like `// ── Title ───`, padded to column 80, in sentence case.
  - Don't write change-log comments ("NEW", "used to") or comments that repeat what the code says.
