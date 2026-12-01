# Dashboards Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild the grocery, NGO and admin dashboards around what's waiting on the user, with activity the app
writes itself in the chosen language (finding 23), and keep them current when the user comes back.

**Architecture:**
- **The API first** (Task 1). The activity feed and today's summary send facts instead of English sentences. The
  app can't read the new responses until Tasks 5 and 8 land, so Tasks 1, 5 and 8 ship together.
- **Shared components** (Tasks 2–9): the section card, the impact row and weekly goal, the admin's disputes sheet,
  the activity row, the week's activity section, the activity sheet, today's pickups, and the waiting card. A
  component task also makes the swaps its call sites need, so the app keeps compiling.
- **Screens** (Tasks 10–12), one per dashboard. Each sets its page order, places the waiting card, drops the
  shortcut cards, moves its snackbars to `launchSnackbar`, and makes its ViewModel reload quietly on return.
- A task records its own `CLAUDE.md` and `TODO.md` changes; there's no separate docs task.

**Tech Stack:** ASP.NET Core 8 with EF Core (Npgsql). Kotlin, Jetpack Compose with Material 3, Navigation Compose,
Hilt, kotlinx.serialization, `androidx.lifecycle:lifecycle-runtime-compose` 2.10 (`LifecycleEventEffect`),
`kotlinx.coroutines.sync.Mutex`. `minSdk` 26.

**Spec:** `docs/superpowers/specs/2026-11-29-dashboards-redesign-design.md`. The approved mockups are in
`docs/superpowers/specs/2026-11-29-dashboards-redesign/`. Where a mockup and the spec differ, the spec wins.

**Path shorthand:** `K/` is `Mobile/app/src/main/java/com/clearchain/app/`, `R/` is `Mobile/app/src/main/res/`, and
`B/` is `Backend/ClearChain.API/`. "Both strings files" are `R/values/strings.xml` and `R/values-vi/strings.xml`.

**Not in this plan:**
- **Tests, builds, lint, screenshots and reviews.** The repo has no automated tests, and the user asked for these
  steps to be left out. The spec's *Verification* section lists the checks for later.

## Global Constraints

- **UI only.** No change to any ViewModel, `*State`, `*Event`, use case, repository, API or DTO, except:
  - Task 1: `ActivityDto`, `OrganizationsController.GetMyActivity` and `GetTodaySummary`
  - Task 5: `ActivityItemData`; `ProfileViewModel` and `ProfileState` lose the unused activity load, and
    `K/domain/model/ActivityItem.kt` is deleted
  - Task 8: `UpcomingPickupData`
  - Tasks 10–12: each dashboard ViewModel gains a quiet reload on return and runs one load at a time; the admin's
    `AdminDashboardEvent` gains `ReloadOnReturn`
- **No literals.** When a task is done, the composables it owns contain no dp, colour or alpha literals: the three
  dashboard screens, `DashboardSection`, `ActivitySparklineCard`, `ImpactSummaryRow`, `WeeklyGoalCard`, and every
  component Tasks 4–9 create. Every other line a task changes follows the same rule.
  - **Existing tokens:**
    - spacing: 4dp `LabelGap`, 6dp `IconGap`, 8dp `ListGap` / `ControlPadding`, 10dp `TileGap`, 12dp `CardPadding`,
      16dp `ScreenHPadding`, 24dp `HeaderPadding`
    - sizes: 1dp `BorderWidth`, 12dp `BadgeIconSize`, 14dp `DetailIconSize`, 18dp `ControlIconSize`, 20dp
      `TitleIconSize`, 32dp `ControlHeight`, 48dp `IconTileSize` / `MinTouchTarget`
    - elevation: 2dp `SectionElevation`, 3dp `OverlayElevation`
    - shapes: `ThumbnailShape`, `CardShape`, `ButtonShape`, `ShapeMedium`, `ActionCardShape`
    - colours and alphas: `StatusColors.*` (each status has `X`, `XBg`, `XOnBg`), `Alpha.TileTint`,
      `Alpha.Placeholder`, `Alpha.Disabled`
  - **New tokens** are named in their task. Each gets a KDoc naming its design-system token in backticks, or saying
    there is none yet.
- **Strings.**
  - The exact text of every key a task names is in the task.
  - Every new or changed string goes in both strings files. Counts use `<plurals>`; Vietnamese has only `other`.
  - A key a task leaves unused is deleted from both files, after a repo-wide search confirms nothing else uses it.
    Each task names the keys to expect.
  - Sentence case.
  - **Vietnamese terms:** "chấp nhận" for approving a request, "chuẩn bị" for preparing, "đến nhận" for picking up,
    "duyệt" for an admin verifying an organization, "tranh chấp" on the admin's side of a dispute, "niêm yết" for a
    listing.
- **Heights.** Rows and controls use `heightIn(min = …)`, never a fixed height.
- **The viewer** is `OrganizationType` (`GROCERY`, `NGO`, `ADMIN`), passed as a constant by each dashboard.
- **Navigation.** A tab opens through `navController.navigateToTab(route)` (`K/presentation/navigation/BottomNavBar.kt`).
  Everything else uses `navigate`.
- **Every screen** works in light and dark, in English and Vietnamese (about 30% longer), at 360×640dp, and at font
  scale 2.0.
- **Screen-reader labels** say what the control does. A row that opens something is one item (`mergeDescendants`)
  with an `onClickLabel`. A picture inside a control that already names itself is silent.
- **Code style.**
  - Kotlin: star imports, no trailing commas, KDoc on every new declaration.
  - C#: file-scoped namespaces, braces on their own line, XML `<summary>` on new members.
  - `// ── Title ───` dividers padded to column 80, in sentence case.
  - LF, 4-space indents, lines under 120 columns, no change-log comments.
- **Commits.** Each task ends with one commit on `ui/dashboards`: a sentence-case imperative subject, a short body,
  and
  ```
  Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
  ```

## Review Focus

There are no test steps, so each line below is written as a requirement inside the task that owns the code, marked
**(Review Focus N)**.

1. **Font scale 2.0 in Vietnamese at 360dp.** Nothing clips:
   - a waiting row's sentence wraps beside its disc and chevron (Task 9)
   - an activity row's or pickup row's badge drops below the text instead of squeezing it (Tasks 5, 8)
   - a sheet's title wraps beside its close button and count pill (Tasks 4, 7)
   - the Food near you title row wraps beside its chevron (Task 11)
2. **Odd data.** None of these crashes, prints "null" or leaves an empty line (Tasks 1, 4, 5, 8):
   - a request made before carts (no items), or with blank item names
   - a blank or missing party name
   - a kind or status the app doesn't know
   - a listing or inventory row with no quantity or unit
   - an unparseable timestamp
   - a dispute with no reason, or a blank statement
   - a pickup with no `pickupTime`
3. **Overlapping loads.** A reload on return never overlaps another load. A pull during one keeps its spinner until
   its own load lands. Rotating or returning from the background reloads once and shows nothing (Tasks 10–12).
4. **Coming back to a sheet.** After a row in the activity or disputes sheet opens something, Back shows the sheet
   again at the same scroll. A sheet the user closed stays closed. A rotation keeps an open sheet open (Tasks 4, 7,
   10–12).
5. **Counts before and between loads.** The waiting card isn't drawn before `stats` has loaded. All zero shows the
   "nothing waiting" line. A failed reload keeps the last counts (Tasks 9–12).

---

## The API

### Task 1: Activity and today's pickups as facts (finding 23)

**Files:**
- Modify: `B/DTOs/Organizations/ActivityDto.cs`
- Modify: `B/Controllers/OrganizationsController.cs` (`GetMyActivity`, `GetTodaySummary`)

**Interfaces:**
- Produces, as JSON (camelCase): each activity row is
  `{ id, kind, itemNames, quantity, unit, partyName, status, timestamp, relatedId }`, and each pickup in
  `my/today-summary` is `{ id, itemNames, ngoName | groceryName, pickupTime, status }`. Tasks 5 and 8 read these.
  - `kind` is `listing`, `request` or `inventory`.
  - `status` is the request's status lowercased (`pending` … `rejected`), on request rows only.

- [ ] **Step 1: `ActivityDto`.** Replace `Type`, `Title` and `Subtitle` with:
  ```csharp
  public string Kind { get; set; } = string.Empty;
  public List<string> ItemNames { get; set; } = new();
  public decimal? Quantity { get; set; }
  public string? Unit { get; set; }
  public string? PartyName { get; set; }
  public string? Status { get; set; }
  ```
  Keep `Id`, `Timestamp` and `RelatedId`. Each new property's `<summary>` says which rows carry it (the spec's table
  under *The activity API*).
- [ ] **Step 2: A helper for a request's food names.** In `OrganizationsController`:
  `private static List<string> ItemNamesOf(PickupRequest request)` returns the items' `ListingTitle`s, in the order
  EF loads them, skipping blank ones. With no items, it returns `[request.ListingTitle]`, or an empty list when that's
  blank **(Review Focus 2)**.
- [ ] **Step 3: Grocery rows in `GetMyActivity`.**
  - `listingsQuery` adds `.Where(l => l.GroupId == null || l.Group!.OriginalListingId == l.Id)`, so a reserved part
    split off a listing isn't a "listed" row. `total` counts through the same query.
  - Listing rows: `Kind = "listing"`, `ItemNames = [l.ProductName]`, `Quantity = l.Quantity`, `Unit = l.Unit`.
  - `requestsQuery` adds `.Include(pr => pr.Items)`. Request rows: `Kind = "request"`, `ItemNames = ItemNamesOf(r)`,
    `PartyName = r.Ngo?.Name`, `Status = r.Status.ToString().ToLowerInvariant()`. The `switch` over statuses and the
    "An NGO" fallback go.
- [ ] **Step 4: NGO rows in `GetMyActivity`.**
  - Request rows as in Step 3, with `PartyName = r.Grocery?.Name`. The "the grocery" fallback goes.
  - Inventory rows: `Kind = "inventory"`, `ItemNames = [i.ProductName]`, `Quantity = i.Quantity`, `Unit = i.Unit`.
  - The method's `<summary>` says the rows carry facts and the app writes the text.
- [ ] **Step 5: `GetTodaySummary`.**
  - Both branches `Include(pr => pr.Items)`, load the requests, then map in memory, because `ItemNamesOf` can't be
    translated to SQL. The anonymous object's `listingTitle` becomes `itemNames = ItemNamesOf(pr)`.
  - The NGO branch orders by `PickupTime`, as the grocery's does.
- [ ] **Step 6: Commit.** Subject: `Send activity and today's pickups as facts, not sentences`. The body says the app
  needs Tasks 5 and 8 to read them.

## Shared components

### Task 2: The section card

**Files:**
- Modify: `K/presentation/components/SharedDetailComponents.kt` (`DashboardSection`)

**Interfaces:**
- Produces: `DashboardSection(title, modifier, containerColor, action, content)`, signature unchanged. Every later
  task's sections use it.

- [ ] **Step 1: The title is a heading.** The title `Text` gets `Modifier.semantics { heading() }`. It wraps; no
  `maxLines`.
- [ ] **Step 2: Tokens.** `shadowElevation = 1.dp` becomes `SectionElevation`, and `spacedBy(6.dp)` becomes `IconGap`.
  The change also reaches `AnalyticsBlocks.kt` and `SettingsScreen.kt`. That's intended (spec, *Section cards*).
- [ ] **Step 3: Commit.** Subject: `Make a dashboard section's title a heading`.

### Task 3: The impact row and the weekly goal

**Files:**
- Modify: `K/presentation/components/ImpactSummaryRow.kt`, `K/presentation/components/WeeklyGoalCard.kt`
- Modify: `K/ui/theme/Dimens.kt`, both strings files

**Interfaces:**
- Produces tokens:
  - `ImpactDividerHeight = 64.dp` (no design-system token yet)
  - `GoalBarHeight = 8.dp` and `GoalIconSize = 16.dp` (no design-system tokens yet)
- Produces strings:

  | Key | English | Vietnamese |
  |---|---|---|
  | `weekly_pickups` (changed) | Weekly pickups | Lần lấy hàng trong tuần (unchanged) |
  | `goal_remaining` (now `<plurals>`) | one: %d more pickup to reach your weekly goal · other: %d more pickups to reach your weekly goal | other: Còn %d lần nữa để đạt mục tiêu tuần |

- [ ] **Step 1: `ImpactSummaryRow`.** The two `VerticalDivider` heights use `ImpactDividerHeight`. Any other literal
  becomes a token.
- [ ] **Step 2: `WeeklyGoalCard`.**
  - `goal_remaining` is read with `pluralStringResource(R.plurals.goal_remaining, n, n)`. Drop its
    `tools:ignore="PluralsCandidate"`.
  - `spacedBy(12.dp)` becomes `CardPadding`, the 16dp icon becomes `GoalIconSize`, the bar's height becomes
    `GoalBarHeight`, and its 4dp corners (half the bar's height) become `CircleShape`.
- [ ] **Step 3: Strings.** As in the table.
- [ ] **Step 4: Commit.** Subject: `Count the weekly goal in plurals and use tokens in the impact row`.

### Task 4: The disputes sheet (admin)

**Files:**
- Create: `K/presentation/admin/dashboard/DisputesSheet.kt`
- Modify: `K/presentation/admin/dashboard/AdminDashboardScreen.kt`, both strings files

**Interfaces:**
- Consumes: `NgoDisputeReason.label(key: String)` (composable, `K/presentation/dispute/DisputeComponents.kt`),
  `DateTimeUtils.getTimeAgo(context, iso)`, `PagedFeedFooter`, `EmptyState`.
- Produces:
  ```kotlin
  /** Every open dispute, a page at a time. A row opens the request where it's resolved. */
  @Composable
  fun DisputesSheet(
      feed: PagedFeed<AdminAlertItem>,
      onLoadMore: () -> Unit,
      onOpenRequest: (requestId: String) -> Unit,
      onDismiss: () -> Unit,
      listState: LazyListState = rememberLazyListState()
  )

  /** One open dispute: its reason, the NGO's statement and how long ago it was opened. */
  @Composable
  fun DisputeRow(alert: AdminAlertItem, onOpenRequest: (String) -> Unit, modifier: Modifier = Modifier)

  /** The open-disputes count, in error colours. */
  @Composable
  fun AlertCountPill(count: Int)
  ```
- Produces strings:

  | Key | English | Vietnamese |
  |---|---|---|
  | `sheet_open_disputes` | Open disputes | Tranh chấp đang mở |
  | `disputes_none_open` | No open disputes | Không có tranh chấp nào đang mở |

- [ ] **Step 1: `DisputeRow`** (spec, *The disputes sheet*).
  - A 32dp disc (`ActivityDiscSize`, created here in `Dimens.kt`, the mockup's row disc; no design-system token yet) in
    `StatusColors.RejectedBg` with a `ReportProblem` icon (`ControlIconSize`) in `StatusColors.RejectedOnBg`.
  - Line 1: `NgoDisputeReason.label(reason)`, or `dispute_title` when `reason` is null or blank
    **(Review Focus 2)**. `bodyMedium`, `FontWeight.Medium`.
  - Line 2: `body`, `bodySmall` in `onSurface`, `maxLines = 2` with an ellipsis. Left out when blank
    **(Review Focus 2)**.
  - Line 3: `getTimeAgo(context, createdAt)`, `bodySmall` in `onSurfaceVariant`.
  - The whole row is one clickable with `onClickLabel = cd_open_request_details` and a `MinTouchTarget` minimum
    height, built from the existing `openAction`. Without a `pickupRequestId` it isn't clickable.
- [ ] **Step 2: `DisputesSheet`.**
  - `ModalBottomSheet(onDismissRequest, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true))`
    with the default drag handle.
  - Header: a `FlowRow` with `sheet_open_disputes` (`titleLarge`, bold, `heading()`), then `AlertCountPill(total)`,
    then a close `IconButton` at `MinTouchTarget` with the content description `close`. The title wraps, and the
    close button stays at the end **(Review Focus 1)**.
  - A `LazyColumn(state = listState)` of `DisputeRow`s divided by `HorizontalDivider(thickness = BorderWidth,
    color = outlineVariant)`, then `PagedFeedFooter(feed, onLoadMore)`.
  - With no items and `!feed.isLoading`: `EmptyState` with `disputes_none_open`.
  - Padding: `ScreenHPadding` at the sides and `HeaderPadding` at the bottom.
- [ ] **Step 3: `AlertCountPill`** moves here from `AdminDashboardScreen.kt`. Its padding uses `ListGap` and
  `BadgeVPadding`.
- [ ] **Step 4: Swap.** In `AdminDashboardScreen.kt`:
  - the Alert Feed card's `AlertList` draws `DisputeRow`s
  - its sheet is `DisputesSheet`
  - `AlertList`, `AlertFeedSheet`, `AlertRowWithDivider` and the old pill go, and with them the screen's last
    `ActivityItemData` and `ActivityFeedItem` uses

  The card itself goes in Task 12.
- [ ] **Step 5: Clean up.** Expect to delete `dispute_status_open` if nothing else uses it.
- [ ] **Step 6: Commit.** Subject: `List open disputes in a sheet of their own`.

### Task 5: The activity row (finding 23)

**Files:**
- Create: `K/presentation/components/ActivityRow.kt`
- Modify: `K/data/remote/dto/OrganizationDto.kt` (`ActivityItemData`)
- Modify: `K/presentation/ngo/NgoDashboardScreen.kt`, `K/presentation/grocery/GroceryDashboardScreen.kt`
- Modify: `K/presentation/profile/ProfileViewModel.kt`, `K/presentation/profile/ProfileState.kt`
- Delete: `K/domain/model/ActivityItem.kt`
- Modify: both strings files

**Interfaces:**
- Consumes: Task 1's JSON, Task 4's `ActivityDiscSize`, `PickupStatusBadge(status)`.
- Produces:
  ```kotlin
  @Serializable
  data class ActivityItemData(
      val id: String,
      val kind: String,
      val itemNames: List<String> = emptyList(),
      val quantity: Double? = null,
      val unit: String? = null,
      val partyName: String? = null,
      val status: String? = null,
      val timestamp: String,
      val relatedId: String? = null
  )

  /** A request status from the API's lowercase key; null for one the app doesn't know. */
  fun pickupRequestStatusOf(key: String?): PickupRequestStatus?

  /** Where a row leads: request details, listing details or the inventory item; null when it can't be opened. */
  fun ActivityItemData.route(): String?

  /** One activity row, written by the app in the chosen language. Opens [route] through [onOpen]. */
  @Composable
  fun ActivityRow(
      item: ActivityItemData,
      viewer: OrganizationType,
      onOpen: (route: String) -> Unit,
      modifier: Modifier = Modifier
  )

  /** [items] as rows with dividers between them, for a non-lazy column. */
  @Composable
  fun ActivityRows(items: List<ActivityItemData>, viewer: OrganizationType, onOpen: (String) -> Unit)
  ```
- Produces strings:

  | Key | English | Vietnamese |
  |---|---|---|
  | `activity_requested_by` | Requested by %1$s · %2$s | %1$s đã yêu cầu · %2$s |
  | `activity_requested_from` | Requested from %1$s · %2$s | Đã gửi yêu cầu đến %1$s · %2$s |
  | `activity_listed` | %1$s listed · %2$s | Đã niêm yết %1$s · %2$s |
  | `activity_added_to_inventory` | %1$s added to inventory · %2$s | Đã thêm %1$s vào kho hàng · %2$s |
  | `cd_open_listing_details` | Open listing details | Mở chi tiết niêm yết |
  | `cd_open_inventory_item` | Open inventory item | Mở mặt hàng trong kho |

- [ ] **Step 1: The DTO.** `ActivityItemData` as above. `pickupRequestStatusOf` (in `ActivityRow.kt`) matches
  `PickupRequestStatus.entries` by name, ignoring case.
- [ ] **Step 2: `route()`.** `relatedId` blank or null → null. Otherwise, by `kind`:
  - `request` → `Screen.RequestDetail.createRoute(id)`
  - `listing` → `Screen.ListingDetail.createRoute(id)`
  - `inventory` → `Screen.InventoryDetail.createRoute(id)`
  - anything else → null **(Review Focus 2)**
- [ ] **Step 3: `ActivityRow`** (spec, *Activity rows*; mockup `activity.html` option A).
  - **Disc:** `ActivityDiscSize`, `primary` at `Alpha.TileTint`, with the icon (`ControlIconSize`) in `primary`:
    `LocalShipping` for a request, `AddCircle` for a listing, `Inventory` for an inventory row, `History` otherwise.
  - **Line 1:** `itemNames` (blank ones dropped) joined with ", ", in `bodyMedium` with `FontWeight.Medium`,
    `maxLines = 1`, ellipsis. Left out when empty **(Review Focus 2)**.
  - **Line 2:** `bodySmall` in `onSurfaceVariant`, wrapping. The time is `getTimeAgo(context, timestamp)`.
    - request, `GROCERY`: `activity_requested_by`
    - request, `NGO`: `activity_requested_from`
    - listing: `activity_listed`
    - inventory: `activity_added_to_inventory`
    - anything else: the time alone
    - The party falls back to `label_ngo_party` for the grocery's row and `label_grocery_party` for the NGO's, when
      `partyName` is null or blank **(Review Focus 2)**.
    - The quantity is `"{quantity} {unit}"`, trimmed, with no decimals when it's a whole number. With no quantity,
      just the unit, and with neither, `activity_listed` / `activity_added_to_inventory` aren't used: the line is
      the time alone **(Review Focus 2)**.
  - **Badge:** on a request row with a known status, `PickupStatusBadge(status)` at the end. When the row is too
    narrow for the text and the badge side by side, the badge goes below line 2 (a `FlowRow` of the text column and
    the badge, or the builder's own) **(Review Focus 1)**.
  - **Click:** when `route()` isn't null, the whole row is one clickable with `Role.Button`, a `MinTouchTarget`
    minimum height, `mergeDescendants`, and `onClickLabel` by kind: `cd_open_request_details`,
    `cd_open_listing_details`, `cd_open_inventory_item`. Otherwise it's plain text.
  - **TalkBack** hears line 1, line 2 and the badge as one item, then the click label.
  - **Spacing:** `TileGap` between the disc and the text, `ListGap` above and below the row.
- [ ] **Step 4: `ActivityRows`.** A `Column` of `ActivityRow`s with `HorizontalDivider(thickness = BorderWidth,
  color = outlineVariant)` between them.
- [ ] **Step 5: Swap.**
  - Both dashboards call `ActivityRows(activityFeed.items.take(5), viewer, onOpen = { navController.navigate(it) })`
    where they call `ActivityFeedList` today.
  - `ActivityHistorySheet` draws `ActivityRow`s with the same dividers. It gets `viewer` and `onOpen` parameters,
    and the grocery and NGO pass theirs.
  - Delete `ActivityFeedItem`, `ActivityFeedList` and `ActivityFeedItemWithDivider` from `NgoDashboardScreen.kt`.
- [ ] **Step 6: Profile.** Delete `ProfileViewModel.loadActivitySuspend` and its callers, `ProfileState.activity`,
  and `K/domain/model/ActivityItem.kt`.
- [ ] **Step 7: Strings.** As in the table.
- [ ] **Step 8: `CLAUDE.md`.** Under *Shell pieces*, an **Activity rows** item: the API sends facts (kind, food names,
  quantity, party, status) and `ActivityRow` writes the line in the app's language; a request row shows its status
  now beside the time it was requested.
- [ ] **Step 9: Commit.** Subject: `Write activity rows in the app's language from the API's facts`.

### Task 6: The week's activity section

**Files:**
- Create: `K/presentation/components/ActivityWeekSection.kt`
- Modify: `K/presentation/components/ActivitySparklineCard.kt`
- Modify: `K/presentation/grocery/GroceryDashboardScreen.kt`, `K/presentation/ngo/NgoDashboardScreen.kt`
- Modify: `K/ui/theme/Dimens.kt`, `K/ui/theme/Alpha.kt`, both strings files

**Interfaces:**
- Consumes: Task 5 (`ActivityRows`), Task 2.
- Produces:
  ```kotlin
  fun ActivitySparklineCard(
      data: List<Pair<String, Int>>,
      modifier: Modifier = Modifier,
      title: String? = null,
      periodLabel: String? = null,
      maxLabels: Int = 7
  )

  /** "Activity this week": the sparkline, the first five rows and "View all N", or one line for an empty week. */
  @Composable
  fun ActivityWeekSection(
      week: List<ActivityItemData>,
      feed: PagedFeed<ActivityItemData>,
      viewer: OrganizationType,
      onOpen: (route: String) -> Unit,
      onViewAll: () -> Unit
  )
  ```
- Produces tokens:
  - `SparklineHeight = 64.dp` (the mockup's chart height; no design-system token yet)
  - in `Alpha.kt`: `SparklineFill = 0.15f`, `SparklineMuted = 0.35f` (no design-system tokens yet)
- Produces strings:

  | Key | English | Vietnamese |
  |---|---|---|
  | `label_actions_this_week` (changed) | Activity this week | Hoạt động tuần này (unchanged) |
  | `activity_empty_week` | No activity this week yet | Chưa có hoạt động nào trong tuần này |
  | `activity_view_all` (`<plurals>`) | one: View all %d · other: View all %d | other: Xem tất cả %d |

- [ ] **Step 1: `ActivitySparklineCard`.**
  - The header row shows only when `title` or `periodLabel` isn't null. `periodLabel`'s "Last 7 days" default goes.
    `AnalyticsScreen` already passes both by name and doesn't change.
  - The English `"Sun".."Sat"` fallback goes. `buildDailyActivityCounts` always returns one entry a day, labelled in
    `Locale.getDefault()`. With empty `data`, the card draws no chart.
  - Tokens: `.height(76.dp)` → `SparklineHeight`; `spacedBy(10.dp)` → `TileGap`; fill alpha → `Alpha.SparklineFill`;
    the empty-state 0.05 and line/dot 0.35 → `Alpha.SparklineMuted`; the labels' `onSurfaceVariant.copy(0.6f)` →
    plain `onSurfaceVariant`; the dots' `Color.White` → `MaterialTheme.colorScheme.surface`. The canvas's own
    pixel radii stay.
- [ ] **Step 2: `ActivityWeekSection`.** A `DashboardSection(title = label_actions_this_week)`:
  - `week` empty: one row with a `History` icon (`TitleIconSize`, `onSurfaceVariant`) and `activity_empty_week`
    (`bodyMedium`, `onSurfaceVariant`), wrapping. No chart.
  - Otherwise: `ActivitySparklineCard(data = buildDailyActivityCounts(week))` with no title or period, then
    `ActivityRows(feed.items.take(5), viewer, onOpen)`, then, when `feed.total > 5`, a full-width
    `ClearChainOutlinedButton` with `pluralStringResource(R.plurals.activity_view_all, total, total)` calling
    `onViewAll`. `CardPadding` between the chart and the rows, `ListGap` above the button.
- [ ] **Step 3: Swap.** Both dashboards replace their "Activity trend and recent activity" block with
  `ActivityWeekSection(state.activities, activityFeed, viewer, onOpen = { navController.navigate(it) },
  onViewAll = { showActivitySheet = true })`.
- [ ] **Step 4: Clean up.** Expect to delete `section_activity_trend` if the sheet no longer uses it (Task 7 checks
  again), and `no_data` only if nothing else uses it.
- [ ] **Step 5: Commit.** Subject: `Show the week's activity in one section, and one line when it's empty`.

### Task 7: The activity sheet

**Files:**
- Create: `K/presentation/components/ActivitySheet.kt`
- Modify: `K/presentation/ngo/NgoDashboardScreen.kt`, `K/presentation/grocery/GroceryDashboardScreen.kt`

**Interfaces:**
- Consumes: Task 5 (`ActivityRow`), `PagedFeedFooter`.
- Produces:
  ```kotlin
  /** The week's activity, a page at a time, opened from "View all N". */
  @Composable
  fun ActivitySheet(
      feed: PagedFeed<ActivityItemData>,
      viewer: OrganizationType,
      onLoadMore: () -> Unit,
      onOpen: (route: String) -> Unit,
      onDismiss: () -> Unit,
      listState: LazyListState = rememberLazyListState()
  )
  ```

- [ ] **Step 1: `ActivitySheet`.** Built like Task 4's `DisputesSheet`:
  - `skipPartiallyExpanded = true` and the default drag handle
  - a header with `label_actions_this_week` (`titleLarge`, bold, `heading()`) and the `MinTouchTarget` close
    button, the title wrapping **(Review Focus 1)**
  - a `LazyColumn(state = listState)` of `ActivityRow`s keyed by `id`, with `BorderWidth` dividers, then
    `PagedFeedFooter(feed, onLoadMore)`
- [ ] **Step 2: Swap.** Both dashboards show `ActivitySheet` where they show `ActivityHistorySheet`, passing
  `viewModel::loadMoreActivity`. Delete `ActivityHistorySheet` from `NgoDashboardScreen.kt`.
- [ ] **Step 3: Back to the sheet** **(Review Focus 4)**. In both dashboards:
  - `showActivitySheet` and a new `reopenActivitySheet` are `rememberSaveable` booleans, and the list state is
    hoisted to the screen (`rememberLazyListState()`), so all three survive navigation and rotation.
  - A row tapped in the sheet sets `showActivitySheet = false` and `reopenActivitySheet = true`, then navigates.
    Closing the sheet (dismiss or the close button) leaves `reopenActivitySheet` false.
  - `LifecycleEventEffect(Lifecycle.Event.ON_RESUME)` reopens the sheet when `reopenActivitySheet` is set, then
    clears it. Tasks 10 and 11 add the reload to this same effect.
- [ ] **Step 4: Clean up.** Expect to delete `section_activity_trend`.
- [ ] **Step 5: Commit.** Subject: `Page through the week's activity in a sheet you can come back to`.

### Task 8: Today's pickups

**Files:**
- Create: `K/presentation/components/TodaysPickupsCard.kt`
- Modify: `K/data/remote/dto/OrganizationDto.kt` (`UpcomingPickupData`)
- Modify: `K/presentation/grocery/GroceryDashboardScreen.kt`, `K/presentation/ngo/NgoDashboardScreen.kt`
- Modify: both strings files, `TODO.md`

**Interfaces:**
- Consumes: Task 1's JSON, Task 5's `pickupRequestStatusOf`, Task 2.
- Produces:
  ```kotlin
  @Serializable
  data class UpcomingPickupData(
      val id: String,
      val itemNames: List<String> = emptyList(),
      val groceryName: String = "",
      val ngoName: String = "",
      val pickupTime: String? = null,
      val status: String
  )

  /** Today's approved and ready pickups, three at a time; each row opens its request. */
  @Composable
  fun TodaysPickupsCard(
      pickups: List<UpcomingPickupData>,
      viewer: OrganizationType,
      onOpenRequest: (requestId: String) -> Unit,
      onViewAll: () -> Unit
  )
  ```
- Produces strings:

  | Key | English | Vietnamese |
  |---|---|---|
  | `section_todays_pickups` | Today's pickups | Lấy hàng hôm nay |

- [ ] **Step 1: The DTO.** As above. `pickupTime` becomes nullable **(Review Focus 2)**.
- [ ] **Step 2: `TodaysPickupsCard`** (spec, *Today's pickups*). A `DashboardSection(title = section_todays_pickups)`:
  - Up to three rows. Each row is one clickable with `Role.Button`, a `MinTouchTarget` minimum height,
    `mergeDescendants`, and `onClickLabel = cd_open_request_details`:
    - the time (`titleSmall`), left out when blank
    - the food names joined with ", " (`bodyMedium`, `Medium`, one line, ellipsis)
    - the party (`bodySmall`, `onSurfaceVariant`): `ngoName` for `GROCERY`, `groceryName` for `NGO`, falling back to
      `label_ngo_party` / `label_grocery_party` when blank
    - `PickupStatusBadge` when the status is known, dropping below the text when it doesn't fit
      **(Review Focus 1)**
  - `BorderWidth` dividers between rows.
  - When there are more than three, a full-width `ClearChainOutlinedButton` with `view_all_pickups`, calling
    `onViewAll`.
- [ ] **Step 3: Swap.**
  - Each dashboard shows `TodaysPickupsCard` when `todaySummary?.upcomingPickups` isn't empty.
    `onOpenRequest = { navController.navigate(Screen.RequestDetail.createRoute(it)) }`, and `onViewAll` opens the
    requests tab: `navigateToTab(Screen.PickupRequests.route)` for the grocery, `Screen.MyRequests.route` for the NGO.
  - Delete `GroceryUpcomingPickupsTimeline`, `GroceryPickupTimelineItem`, `UpcomingPickupsTimeline` and
    `PickupTimelineItem`.
- [ ] **Step 4: `TODO.md`.** Add *Today's pickups use the server's UTC date* under *Bugs*:
  - `GetTodaySummary` compares `PickupDate` with `DateTime.UtcNow.Date`, so east of UTC "today" is still yesterday
    until local midnight reaches UTC (07:00 in Vietnam).
  - Fix: send the phone's date as a query parameter.
  - Why deferred: an API change outside the dashboards redesign.
- [ ] **Step 5: Commit.** Subject: `Show today's pickups as rows that open their request`.

### Task 9: The waiting card

**Files:**
- Create: `K/presentation/components/WaitingOnYouCard.kt`
- Modify: `K/ui/theme/Dimens.kt`, both strings files

**Interfaces:**
- Consumes: Task 2.
- Produces:
  ```kotlin
  /** One kind of work waiting on the viewer: its sentence, its status colours, and where it's done. */
  data class WaitingItem(
      val count: Int,
      val text: String,
      val icon: ImageVector,
      val background: Color,
      val content: Color,
      val clickLabel: String,
      val onClick: () -> Unit
  )

  /** "Waiting on you": a row for each item with a count above zero, or one line when there are none. */
  @Composable
  fun WaitingOnYouCard(items: List<WaitingItem>)
  ```
- Produces token: `WaitingDiscSize = 36.dp` (the mockup's disc; no design-system token yet).
- Produces strings:

  | Key | English | Vietnamese |
  |---|---|---|
  | `section_waiting_on_you` | Waiting on you | Đang chờ bạn |
  | `waiting_nothing` | Nothing is waiting on you | Không có gì đang chờ bạn |
  | `cd_open_tab` | Open %1$s | Mở %1$s |

- [ ] **Step 1: The card.** A `DashboardSection(title = section_waiting_on_you)`. It draws the items whose `count > 0`,
  in order, divided by `BorderWidth` dividers. With none, one row with a `CheckCircle` (`TitleIconSize`, `primary`)
  and `waiting_nothing` (`bodyMedium`), wrapping **(Review Focus 5)**.
- [ ] **Step 2: A row** (spec, *Waiting on you*; mockup `waiting-card.html` option A):
  - a `WaitingDiscSize` circle in `background`, with `icon` (`TitleIconSize`) in `content`
  - `text` in `bodyMedium`, wrapping, with the first occurrence of `count.toString()` in bold
    (`buildAnnotatedString`). When it isn't found, plain **(Review Focus 1)**.
  - a `ChevronRight` in `onSurfaceVariant`, with no content description
  - `CardPadding` between the parts; the row is one clickable with `Role.Button`, `mergeDescendants`,
    `onClickLabel = clickLabel` and a `MinTouchTarget` minimum height
- [ ] **Step 3: Strings.** As in the table. The screens add each row's plural (Tasks 10–12).
- [ ] **Step 4: Commit.** Subject: `Add the card that says what's waiting on you`.

## Screens

### Task 10: The grocery dashboard

**Files:**
- Modify: `K/presentation/grocery/GroceryDashboardScreen.kt`, `K/presentation/grocery/GroceryDashboardViewModel.kt`
- Modify: both strings files, `TODO.md`

**Interfaces:**
- Consumes: Tasks 2, 3, 5–9.
- Produces: `GroceryDashboardViewModel.reloadOnReturn()`.
- Produces strings:

  | Key | English | Vietnamese |
  |---|---|---|
  | `waiting_requests_to_approve` (`<plurals>`) | one: %d request to approve · other: %d requests to approve | other: %d yêu cầu đang chờ bạn chấp nhận |
  | `waiting_requests_to_prepare` (`<plurals>`) | one: %d request to prepare · other: %d requests to prepare | other: %d yêu cầu đang chờ bạn chuẩn bị |

- [ ] **Step 1: One load at a time** **(Review Focus 3)**. In the ViewModel:
  - `loadAll()` becomes `private suspend fun loadSections(): Boolean`: the same parallel loads, without the snackbar.
  - A `private val loadMutex = Mutex()`.
  - `init` and `refresh()` run `loadMutex.withLock { loadSections() }` and send `error_dashboard_partial` when it
    returns false, as now. `refresh()` keeps `isRefreshing` around the whole wait, so a pull during a reload keeps
    its spinner until its own load lands.
  - `fun reloadOnReturn()` launches, returns at once if `loadMutex.tryLock()` fails, and otherwise runs
    `loadSections()` and unlocks in `finally`. It touches no `isLoading` or `isRefreshing`, and sends nothing on
    failure. The first `ON_RESUME` comes while `init` holds the lock, so it's skipped.
- [ ] **Step 2: The page** (spec, *Page order*): the hero and intro as now; `LoadingState` while `isLoading`; then
  - `WaitingOnYouCard`, once `stats` isn't null **(Review Focus 5)**, with two items:
    - `requestStatus.pending`, `waiting_requests_to_approve`, `Schedule`, `StatusColors.PendingBg` /
      `PendingOnBg`
    - `requestStatus.approved`, `waiting_requests_to_prepare`, `ThumbUp`, `ApprovedBg` / `ApprovedOnBg`

    Both have `clickLabel = cd_open_tab` with `nav_requests` and open `navigateToTab(Screen.PickupRequests.route)`.
  - Today's pickups (Task 8), Impact, Listings, Weekly pickups (`DashboardSection(title = "")` as now, since
    `WeeklyGoalCard` shows `weekly_pickups` itself), then `ActivityWeekSection`.
  - The three `DashboardActionCard`s go. `DashboardActionCard` itself stays: Profile uses it.
- [ ] **Step 3: Snackbars and the return.**
  - The collector calls `launchSnackbar(snackbarHostState, event.message)`.
  - Task 7's `ON_RESUME` effect also calls `viewModel.reloadOnReturn()`.
- [ ] **Step 4: Clean up.** Expect to delete `action_create_listing_subtitle`, `action_my_listings`,
  `action_my_listings_subtitle`, `action_pickup_requests` and `action_pickup_requests_subtitle`, each only after the
  search. `action_create_listing` is likely still used by Create.
- [ ] **Step 5: `TODO.md`.**
  - Remove `GroceryDashboardScreen` from *Snackbars hold up the next event*.
  - Add *Request lists load only the newest 20 requests*: `ManageRequestsViewModel` and `MyRequestsViewModel` call
    their use cases with `pageSize = 20`, while the dashboards' waiting counts cover every request, so a store with
    more than 20 can see a count higher than the section it opens. Fix: page the lists to `total`, as My listings
    does up to 100. Why deferred: the request lists' loading, outside the dashboards.
- [ ] **Step 6: Commit.** Subject: `Lead the grocery dashboard with what's waiting, and reload it on return`.

### Task 11: The NGO dashboard

**Files:**
- Modify: `K/presentation/ngo/NgoDashboardScreen.kt`, `K/presentation/ngo/NgoDashboardViewModel.kt`
- Modify: `K/ui/theme/Dimens.kt`, both strings files, `TODO.md`

**Interfaces:**
- Consumes: Tasks 2, 3, 5–9; Task 10's pattern for the ViewModel.
- Produces: `NgoDashboardViewModel.reloadOnReturn()`.
- Produces token: `MiniMapHeight = 220.dp` (no design-system token yet).
- Produces strings:

  | Key | English | Vietnamese |
  |---|---|---|
  | `waiting_requests_to_pick_up` (`<plurals>`) | one: %d request to pick up · other: %d requests to pick up | other: %d yêu cầu đang chờ bạn đến nhận |
  | `section_food_near_you` | Food near you | Thực phẩm gần bạn |
  | `label_n_available` (now `<plurals>`) | one: %d available · other: %d available | other: %d có sẵn |

- [ ] **Step 1: One load at a time** **(Review Focus 3)**, as Task 10 Step 1 (`loadSections`, `loadMutex`,
  `reloadOnReturn`).
- [ ] **Step 2: Food near you** (spec, *Food near you*). `NearbyListingsMiniMap` becomes `FoodNearYouCard`, still
  shown only when the user has coordinates:
  - a `DashboardSection` whose title row is `section_food_near_you` with a `ChevronRight` at the end, wrapping
    **(Review Focus 1)**
  - the map as now (gestures off, same pins), its `220.dp` → `MiniMapHeight`, its 16dp corners → `ActionCardShape`,
    and `clearAndSetSemantics { }`, so it isn't read
  - the count badge as now, with `pluralStringResource(R.plurals.label_n_available, n, n)`. Its 10dp offset and
    horizontal padding become `TileGap`, its 6dp vertical padding `IconGap`, its corners `ButtonShape`, its
    elevation `OverlayElevation`, and its icon `DetailIconSize`.
  - the whole section is one clickable with `Role.Button`, `mergeDescendants` and `onClickLabel` = `cd_open_tab`
    with `nav_browse`, opening `navigateToTab(Screen.BrowseListings.route)`. The map view takes touches even with
    gestures off, so a `Box(Modifier.matchParentSize())` over the map, with no semantics, calls the same action from
    `pointerInput { detectTapGestures { … } }`.
  - "Browse All Listings" goes.
- [ ] **Step 3: The page:**
  - `WaitingOnYouCard` once `stats` isn't null **(Review Focus 5)**, with one item: `requestStatus.ready`,
    `waiting_requests_to_pick_up`, `CheckCircle`, `StatusColors.ReadyBg` / `ReadyOnBg`, `cd_open_tab` with
    `nav_requests`, opening `navigateToTab(Screen.MyRequests.route)`.
  - Then Today's pickups, Impact, Inventory, Food near you, Weekly pickups, `ActivityWeekSection`.
  - The three `DashboardActionCard`s go.
- [ ] **Step 4: Snackbars and the return,** as Task 10 Step 3.
- [ ] **Step 5: Clean up.** Expect to delete `action_browse_all_listings`, `action_browse_food`,
  `action_browse_food_subtitle`, `action_my_requests`, `action_my_requests_subtitle`, `action_inventory` and
  `action_inventory_subtitle`, each only after the search. Drop `label_n_available`'s `tools:ignore`.
- [ ] **Step 6: `TODO.md`.**
  - Remove `NgoDashboardScreen` from *Snackbars hold up the next event*.
  - Remove *Dashboard activity can go back to an older page*: both dashboards now run one load at a time, so two
    `loadAll`s can't overlap. Keep its two notes under *In the same code* as a smaller entry, *Dashboard activity
    downloads its first page twice past 200 items*: the `reload()` fallback in `FeedPager.refreshFrom`, and the two
    identical `loadActivity` functions.
- [ ] **Step 7: Commit.** Subject: `Lead the NGO dashboard with what's waiting, and reload it on return`.

### Task 12: The admin dashboard

**Files:**
- Modify: `K/presentation/admin/dashboard/AdminDashboardScreen.kt`,
  `K/presentation/admin/dashboard/AdminDashboardViewModel.kt`, `K/presentation/admin/dashboard/AdminDashboardEvent.kt`
- Modify: both strings files, `TODO.md`, `CLAUDE.md`

**Interfaces:**
- Consumes: Tasks 2, 4, 9.
- Produces: `AdminDashboardEvent.ReloadOnReturn`.
- Produces strings:

  | Key | English | Vietnamese |
  |---|---|---|
  | `waiting_orgs_to_verify` (`<plurals>`) | one: %d organization to verify · other: %d organizations to verify | other: %d tổ chức đang chờ bạn duyệt |
  | `waiting_open_disputes` (`<plurals>`) | one: %d open dispute · other: %d open disputes | other: %d tranh chấp đang mở |
  | `cd_show_open_disputes` | Show open disputes | Xem tranh chấp đang mở |
  | `cd_open_request_statistics` | Open request statistics | Mở thống kê yêu cầu |
  | `cd_open_organization_statistics` | Open organization statistics | Mở thống kê tổ chức |
  | `label_percent` | %1$d%% | %1$d%% |

- [ ] **Step 1: One load at a time** **(Review Focus 3)**.
  - `loadAll()` becomes `loadSections(): Boolean` without the snackbar, behind a `Mutex`.
  - The first load, `RefreshStats` and the three SignalR reloads wait for the lock (`withLock`) and send
    `error_dashboard_partial` on failure, as now.
  - `ReloadOnReturn` is skipped when `tryLock()` fails, and is otherwise quiet like Task 10's.
- [ ] **Step 2: The page:**
  - `WaitingOnYouCard` once `stats` isn't null **(Review Focus 5)**, with two items:
    - `pendingGroceries + pendingNgos`, `waiting_orgs_to_verify`, `VerifiedUser`, `StatusColors.PendingBg` /
      `PendingOnBg`, `cd_open_tab` with `nav_verify`, opening `navigateToTab(Screen.Verification.route)`
    - `alertFeed.total`, `waiting_open_disputes`, `ReportProblem`, `RejectedBg` / `RejectedOnBg`,
      `cd_show_open_disputes`, showing the disputes sheet
  - Then Listings, Completion rate, Request status, Organizations.
  - The Alert Feed card and the three `DashboardActionCard`s go.
- [ ] **Step 3: The disputes sheet and Back** **(Review Focus 4)**. `showDisputesSheet`, `reopenDisputesSheet` and the
  sheet's list state work as Task 7 Step 3: a row hides the sheet, sets the flag and opens the request; `ON_RESUME`
  reopens it and sends `ReloadOnReturn`.
- [ ] **Step 4: The chart cards.** `DrillDownSection`'s `clickable` gets `role = Role.Button` and an `onClickLabel`:
  `cd_open_request_statistics` for `AnalyticsSection.REQUESTS`, `cd_open_organization_statistics` for
  `ORGANIZATIONS`. The completion rate's `fontSize = 14.sp` becomes a typography style (`titleSmall`), and
  `"$rate%"` becomes `label_percent`. Its other literals become tokens.
- [ ] **Step 5: Snackbars.** The collector calls `launchSnackbar`.
- [ ] **Step 6: Clean up.** Expect to delete `section_alert_feed`, `verification_queue`,
  `admin_review_organizations`, `admin_view_transactions`, `transactions` and `statistics`, each only after the
  search (`system_health` stays: it's the intro's subtitle).
- [ ] **Step 7: `TODO.md`.** Remove `AdminDashboardScreen` from *Snackbars hold up the next event*. In *Other admins
  aren't told when a dispute is resolved*, note that an admin's own dashboard now reloads on return.
- [ ] **Step 8: `CLAUDE.md`.** Under *Mobile architecture*, a **Dashboards** item:
  - each dashboard leads with `WaitingOnYouCard`, whose counts are the request lists' "your turn" sections (the
    grocery's pending and approved, the NGO's ready) and the admin's organizations to verify and open disputes; no
    shortcut cards, since the tab bar opens the tabs
  - each dashboard ViewModel runs one load at a time and reloads quietly on `ON_RESUME`, with no spinner or
    snackbar
  - the activity and disputes sheets reopen after Back from a row they opened
- [ ] **Step 9: Commit.** Subject: `Lead the admin dashboard with what's waiting, and reload it on return`.
