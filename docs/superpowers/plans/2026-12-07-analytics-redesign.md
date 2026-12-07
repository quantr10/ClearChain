# Analytics Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild the grocery and NGO Analytics screen and the admin's Stats tab on the design system. Analytics
becomes the organization's track record, and both screens share one chart vocabulary: a requests ring with the one
completion rate, rings that add up, short dates in the app's language, and no red outside errors.

**Architecture:**
- **Shared pieces first** (Tasks 1–5), each in `presentation/components/`: the sparkline and its dates, `DonutChart`,
  the requests ring with the meter bar and the empty note, the impact row, and chips that wrap in a card.
- **Then the two screens** (Tasks 6–7). Each task records its own `CLAUDE.md` and `TODO.md` changes. There is no
  separate docs task.
- **Shared pieces change other screens too.** The grocery and NGO dashboards' sparkline and impact row change
  (Tasks 1, 4). So do the admin dashboard's donut, completion meter (Tasks 2–3) and card title (Task 7).

**Tech Stack:** Kotlin, Jetpack Compose with Material 3, Hilt, Retrofit with kotlinx.serialization.

**Spec:** `docs/superpowers/specs/2026-12-07-analytics-redesign-design.md`.
- The approved mockups are in `docs/superpowers/specs/2026-12-07-analytics-redesign/`. Where a mockup and the spec
  differ, the spec wins.
- The spec's *Strings* table holds the exact English and Vietnamese for every key this plan adds or rewords.

**Path shorthand:**
- `K/` is `Mobile/app/src/main/java/com/clearchain/app/`.
- `R/` is `Mobile/app/src/main/res/`.
- "Both strings files" are `R/values/strings.xml` and `R/values-vi/strings.xml`.

**Not in this plan:** tests, builds, lint, screenshots and reviews. The repo has no automated tests, and the user
asked for these steps to be left out.

## Global Constraints

- **Beyond the UI, only what the spec allows:**

  | Task | Allowed change |
  |---|---|
  | 3 | the admin dashboard's completion meter rounds through `completionPercent` |
  | 6 | `AnalyticsViewModel` stops loading the reputation. `AnalyticsState.ngoReputation`, `OrganizationApi.getNgoReputation`, `NgoReputationData` and `NgoReputationResponse` go. |

  `AdminAnalyticsViewModel`, `AdminAnalyticsState`, both event classes and every other DTO stay as they are.
- **The admin sections keep their order.** `AnalyticsSection` stays REQUESTS, LEADERBOARDS, QUALITY,
  ORGANIZATIONS, and each section stays exactly one `LazyColumn` item. The admin dashboard opens Stats by that
  index.
- **No literals.** When a task is done, the composables it owns contain no dp, colour or alpha literals.
  - Map each value to an existing token by meaning: the spacing tokens, `CardPadding`, `TitleIconSize`,
    `ActionCardShape`, `MaterialTheme.colorScheme.*`, `StatusColors.*`, `RatingStar`.
  - Where none fits, add one to `K/ui/theme/` whose KDoc ends "no design-system token yet". Each task names the new
    tokens it adds.
  - Canvas pixel ratios (stroke fractions, gap angles) become named `private const val`s.
- **Strings.**
  - Every new or reworded string goes in both strings files, exactly as the spec's *Strings* table gives it.
  - Counts use `<plurals>`. Vietnamese has only `other`.
  - Delete a key a task leaves unused only after a repo-wide search confirms nothing else uses it.
- **No red outside errors.** A rate, a meter or a reason never takes `colorScheme.error` or `StatusColors.Rejected`.
  Rejected keeps its colour as a request status in `requestStatusBars`.
- **Screen readers.** A chart's canvas and its date labels are silent. Figures are read with what they count, and a
  clickable row is announced by what it opens.
- **Comments** follow `CLAUDE.md`: KDoc on declarations, `// ── Title ───` dividers padded to column 80, and no
  change-log comments.

## Review Focus

These are the conditions most likely to break for a real user, and no step tests them. Each owning task names its
line again.

1. **Nothing to show** (Tasks 3, 6, 7): no requests, no listings, an empty inventory, no disputes, or no
   organizations. Each card shows its note, never an empty ring or a 0% centre, and `completionPercent(0, 0)` is 0.
2. **200% text in Vietnamese on a 360dp-wide screen** (Tasks 1, 2, 4, 5):
   - a ring grows and drops its legend below it, and its centre label wraps inside the hole;
   - the date labels thin out instead of overlapping;
   - the leaderboard chips wrap;
   - impact labels wrap with their cells top-aligned.
3. **Rounding** (Task 3): 2 of 3 is 67% on the ring and on the admin dashboard's meter, never 66% on one of them.
4. **Language switched in Settings** (Tasks 1, 7): the chart dates and the resolution time follow the new language
   without a restart. `formatShortDate` reads `Locale.getDefault()` on each call.
5. **A deleted account on a leaderboard** (Task 7): its row isn't clickable, has no click label, and is read with
   "Deleted account".

---

### Task 1: Short dates and the activity sparkline

Fixes finding 18's chart dates. The grocery and NGO dashboards' weekly sparkline changes too.

**Files:**
- Modify: `K/util/DateTimeUtils.kt`
- Modify: `K/presentation/components/ActivitySparklineCard.kt`
- Modify: `K/presentation/analytics/AnalyticsScreen.kt` (its one call, so the commit compiles)
- Modify: `CLAUDE.md` (the *Dates* bullet)

**Interfaces:**
- Produces:
  - `DateTimeUtils.formatShortDate(date: LocalDate): String`
  - `buildDailyActivityCounts(activities: List<ActivityItemData>, days: Int = 7, labelOf: (LocalDate) -> String = ::weekdayLabel): List<Pair<String, Int>>`
  - `ActivitySparklineCard(data: List<Pair<String, Int>>, modifier: Modifier = Modifier, labelCount: Int = 7, summary: String? = null)`

`ActivityWeekSection`'s call, `ActivitySparklineCard(data = buildDailyActivityCounts(week))`, keeps working
unchanged.

- [ ] **Step 1: Add `formatShortDate(date: LocalDate): String` to `DateTimeUtils`**

  The pattern is `android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMd")`, formatted with
  `DateTimeFormatter.ofPattern(pattern, Locale.getDefault())`. Build both on each call, as `formatDate` does,
  because the locale moves with the app's language. The output is "Oct 12" in English and "12 thg 10" in
  Vietnamese. KDoc says both.

- [ ] **Step 2: Rework `buildDailyActivityCounts`**

  - Replace `labelPattern: String` with `labelOf: (LocalDate) -> String`. Its default is a private
    `weekdayLabel(date: LocalDate): String`, which is `"EEE"` in `Locale.getDefault()`.
  - Label each day with `labelOf(date)`. The fallback `key.takeLast(2)` goes, since dates are no longer parsed back
    from strings.
  - Update the KDoc.

- [ ] **Step 3: Rework `ActivitySparklineCard`**
  - **Parameters.** Remove `title`, `periodLabel` and `maxLabels`, and the header row they drew; the dashboards pass
    none and Analytics titles its section instead. Add `labelCount: Int = 7` and `summary: String? = null`.
  - **Which labels.** For `k` labels over `n` points, the label indices are `round(i × (n − 1) / (k − 1))` for
    `i = 0 until k`. That always includes the first point and the last.
    - Measure in a `Layout` (`BadgeBesideOrBelow.kt` is the precedent). Use the largest `k` from `labelCount` down
      to 2 whose labels' widths plus `(k − 1) × ListGap` fit the width.
    - Place the chosen labels with the first at the start edge, the last at the end edge, and the rest evenly
      between.
    - At `k = 2`, place both even if they don't fit.
    - This replaces the stride sampling.
  - **Screen readers.** The labels are silent (`clearAndSetSemantics {}`). With a `summary`, the whole card reads as
    that one sentence and nothing else. Without one, the "Nothing here yet." line stays readable.
  - **Canvas constants.** Name the canvas's pixel constants (stroke, dot radii, the `0.18f`/`0.85f`/`0.05f` ratios)
    as `private const val`s.

- [ ] **Step 4: Keep Analytics compiling**

  `AnalyticsScreen.ActivityTrendSection` is the only other caller. Task 6 replaces it, but this commit must still
  build.
  - Its `SectionCard` takes `analytics_activity_trend` as its title and `analytics_last_30_days` as its `action`.
  - The call becomes `ActivitySparklineCard(data = buildDailyActivityCounts(activities, days = 30, labelOf = DateTimeUtils::formatShortDate), labelCount = 3)`.

- [ ] **Step 5: Update `CLAUDE.md`'s *Dates* bullet**

  Replace its last sentence ("The short dates on the dashboards, the inbox and the Stats chart still have fixed
  patterns.") with: "Short dates without a year ("Oct 12", "12 thg 10") go through `DateTimeUtils.formatShortDate`,
  in the language's own order."

- [ ] **Step 6: Commit**

```bash
git add Mobile/app/src/main/java/com/clearchain/app/util/DateTimeUtils.kt Mobile/app/src/main/java/com/clearchain/app/presentation/components/ActivitySparklineCard.kt Mobile/app/src/main/java/com/clearchain/app/presentation/analytics/AnalyticsScreen.kt CLAUDE.md
git commit -m "Write the sparkline's dates in the app's language and thin them out to fit"
```

---

### Task 2: DonutChart

The admin dashboard's organizations donut changes too. It keeps `legendFirst = true`.

**Files:**
- Modify: `K/presentation/components/AnalyticsCharts.kt` (`DonutChart`, `DonutRing`, `DonutLegend`)
- Modify: `K/ui/theme/Dimens.kt`: add `DonutDiameter = 104.dp` and `LegendDotSize = 10.dp`
- Modify: `K/ui/theme/Spacing.kt`: add `DonutLegendGap = 20.dp`, between the ring and the legend

**Interfaces:**
- Produces: `DonutChart(slices: List<BarData>, modifier: Modifier = Modifier, centerValue: String? = null, centerLabel: String? = null, footnote: String? = null, legendFirst: Boolean = false)`.
  The `diameter: Int` parameter goes; no caller passes it.

- [ ] **Step 1: Size and layout**
  - **Diameter.** It is `DonutDiameter × max(1f, LocalDensity.current.fontScale)`.
  - **Constants.** `STROKE_FRACTION = 0.22f`, `SLICE_GAP_DEGREES = 2f` and `MIN_SWEEP_DEGREES = 0.5f`.
  - **Beside or stacked.** Measure in a `Layout`. The ring and the legend sit side by side, centred vertically, while
    `maxWidth − diameter − DonutLegendGap ≥ maxWidth / 2`. Otherwise the ring sits centred above a full-width legend,
    `TileGap` apart.
  - **`legendFirst`** swaps the order only when side by side.

- [ ] **Step 2: Centre**

  - The value is `titleMedium` Bold.
  - The label is `labelSmall` `onSurfaceVariant`, `TextAlign.Center`, `maxLines = 2` with an ellipsis. Its width is
    capped at the hole, `diameter × (1 − 2 × STROKE_FRACTION)`.
  - The centre `Column` merges its semantics, so it reads as one ("60% completed"). The canvas is silent.

- [ ] **Step 3: Legend**

  - Each row is a dot of `LegendDotSize`, then the label (`bodySmall` `onSurfaceVariant`, wrapping, no `maxLines`),
    then the count (`bodySmall` SemiBold) at the end.
  - The dot lines up with the label's first line, and the count stays on its first line.
  - Each row merges its semantics ("Completed, 3").
  - Rows are `LabelGap` apart. The footnote stays `labelSmall` `onSurfaceVariant`.

- [ ] **Step 4: Commit**

```bash
git add Mobile/app/src/main/java/com/clearchain/app/presentation/components/AnalyticsCharts.kt Mobile/app/src/main/java/com/clearchain/app/ui/theme/Dimens.kt Mobile/app/src/main/java/com/clearchain/app/ui/theme/Spacing.kt
git commit -m "Let the donut's legend wrap and the ring grow with large text"
```

---

### Task 3: Requests ring, meter bar and chart note

**Files:**
- Modify: `K/presentation/components/AnalyticsCharts.kt`: add `completionPercent`, `RequestsRing`, `MeterBar` and
  `ChartEmptyNote`
- Modify: `K/presentation/admin/analytics/AnalyticsBlocks.kt`: remove `MeterBar` and `EmptyChartNote`
- Modify: `K/presentation/admin/analytics/AdminAnalyticsScreen.kt`: rename its `EmptyChartNote` calls to
  `ChartEmptyNote`
- Modify: `K/presentation/admin/dashboard/AdminDashboardScreen.kt` (the completion meter)
- Modify: `K/ui/theme/Dimens.kt`: add `MeterBarHeight = 6.dp`
- Modify: both strings files: `analytics_ring_completed`
- Modify: `CLAUDE.md` (a *Charts* bullet)

**Interfaces:**
- Consumes: `DonutChart` (Task 2), `requestStatusBars` (unchanged).
- Produces:
  - `fun completionPercent(completed: Int, total: Int): Int`
  - `@Composable fun RequestsRing(pending: Int, approved: Int, ready: Int, completed: Int, cancelled: Int, rejected: Int, modifier: Modifier = Modifier)`
  - `@Composable fun MeterBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = MeterBarHeight)`
  - `@Composable fun ChartEmptyNote(text: String, modifier: Modifier = Modifier)`

- [ ] **Step 1: Add `completionPercent`**

  It returns `(completed × 100.0 / total).roundToInt()`, and 0 when `total` is 0. KDoc: completed over every
  request, rounded, the one completion rate every screen shows.

- [ ] **Step 2: Add `RequestsRing`**

  - `total` is the sum of the six counts.
  - With `total == 0`, it shows `ChartEmptyNote(stringResource(R.string.chart_no_requests))` (Review Focus 1).
  - Otherwise it draws a `DonutChart` with:
    - `slices = requestStatusBars(…)`
    - `centerValue = stringResource(R.string.label_percent, completionPercent(completed, total))`
    - `centerLabel = stringResource(R.string.analytics_ring_completed)`
    - `footnote = pluralStringResource(R.plurals.analytics_completed_of_requests, total, completed, total)`

  Add `analytics_ring_completed` to both strings files.

- [ ] **Step 3: Move `MeterBar` and `EmptyChartNote` into `AnalyticsCharts.kt`**

  - **`MeterBar`.** Make it public with the signature above, keeping its body: silent, and a NaN fraction draws an
    empty track.
  - **`EmptyChartNote`** becomes public `ChartEmptyNote`, with `padding(vertical = CardPadding)`.
  - **Callers.** Delete both from `AnalyticsBlocks.kt`, and add `import com.clearchain.app.presentation.components.MeterBar`
    there: it imports components one by one, and `LeaderRow` uses the bar. Rename the four `EmptyChartNote(` calls in
    `AdminAnalyticsScreen.kt`, which imports `components.*`. The existing `MeterBar` calls compile as they are,
    since they name their arguments.

- [ ] **Step 4: Round the admin dashboard's meter the same way**

  In `AdminDashboardScreen.kt`, replace `(stats.completedRequests.toFloat() / stats.totalPickupRequests * 100).toInt()`
  with `completionPercent(stats.completedRequests, stats.totalPickupRequests)` (Review Focus 3).

- [ ] **Step 5: Add a *Charts* bullet to `CLAUDE.md`, under *Shell pieces*, after *Category chip***

  > **Charts** (`AnalyticsCharts.kt`, `ActivitySparklineCard.kt`).
  > - **Rings.** A part-to-whole figure is a `DonutChart`. Its slices add up to the number in its centre, and its
  >   legend names every slice with its count. With large text the ring grows, and the legend drops below it when
  >   it would get less than half the width.
  > - **Requests** are always a `RequestsRing`. Its centre is `completionPercent` (completed over every request,
  >   rounded), the one completion rate, which the admin dashboard's meter uses too.
  > - **Bars and notes.** A bar against a scale is a `MeterBar`, and a chart with nothing to show says so with
  >   `ChartEmptyNote`.
  > - **Date labels.** The sparkline writes its dates through `formatShortDate`, and thins them out when they don't
  >   fit.
  > - **Colour.** Red is for errors only: a low rate or a dispute reason is never red.

- [ ] **Step 6: Commit**

```bash
git add Mobile/app/src/main/java/com/clearchain/app/presentation/components/AnalyticsCharts.kt Mobile/app/src/main/java/com/clearchain/app/presentation/admin Mobile/app/src/main/java/com/clearchain/app/ui/theme/Dimens.kt Mobile/app/src/main/res/values/strings.xml Mobile/app/src/main/res/values-vi/strings.xml CLAUDE.md
git commit -m "Add the requests ring with one completion rate, and share the meter bar and chart note"
```

---

### Task 4: Impact row

The grocery and NGO dashboards change too.

**Files:**
- Modify: `K/presentation/components/ImpactSummaryRow.kt`
- Modify: `K/presentation/components/AnalyticsCharts.kt` (`ImpactStatCell`)
- Modify: `K/ui/theme/Dimens.kt`: add `ImpactDiscSize = 36.dp`. Delete `ImpactDividerHeight` if Step 1 leaves it
  unused.
- Modify: `K/ui/theme/Alpha.kt`: add `ImpactDisc = 0.15f` and `ImpactPill = 0.12f`
- Modify: `K/ui/theme/Spacing.kt`: add `ImpactPillPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)`

**Interfaces:** the signatures don't change.

- [ ] **Step 1: `ImpactSummaryRow`**

  - The row aligns its cells to the top.
  - The dividers run the row's height: the row takes `height(IntrinsicSize.Min)`, and each `VerticalDivider` takes
    `fillMaxHeight()`.
  - Both kilogram values go through `quantityText(kgSaved, "kg")` and `quantityText(co2EstimateKg, "kg")`, giving
    "9 kg".

- [ ] **Step 2: `ImpactStatCell`**

  - The disc is `ImpactDiscSize` at `Alpha.ImpactDisc`, with the icon at `TitleIconSize`.
  - The label has no `maxLines`, so it wraps fully (Review Focus 2).
  - The pill is at `Alpha.ImpactPill`, padded by `ImpactPillPadding`.
  - Cell items are `LabelGap` apart.

- [ ] **Step 3: Commit**

```bash
git add Mobile/app/src/main/java/com/clearchain/app/presentation/components/ImpactSummaryRow.kt Mobile/app/src/main/java/com/clearchain/app/presentation/components/AnalyticsCharts.kt Mobile/app/src/main/java/com/clearchain/app/ui/theme
git commit -m "Top-align the impact row, let its labels wrap and write 9 kg"
```

---

### Task 5: Chips that wrap in a card

**Files:**
- Modify: `K/presentation/components/FilterComponents.kt`

**Interfaces:**
- Produces: `@Composable fun <T> FilterChipsFlow(tabs: List<Pair<T, String>>, selectedTab: T, onTabSelected: (T) -> Unit, modifier: Modifier = Modifier)`

- [ ] **Step 1: Add `FilterChipsFlow` beside the typed `FilterChipsRow`**

  - It is a `FlowRow` with `ListGap` between chips in both directions, and no gutter.
  - Each chip is the existing `HeaderChip`, with the same haptic tick on selection.
  - KDoc: single choice inside a card, where chips wrap onto a second line rather than scroll past the card's edge.
  - The list screens' `FilterChipsRow` doesn't change.

- [ ] **Step 2: Commit**

```bash
git add Mobile/app/src/main/java/com/clearchain/app/presentation/components/FilterComponents.kt
git commit -m "Add chips that wrap inside a card"
```

---

### Task 6: Analytics (grocery and NGO)

**Files:**
- Modify: `K/presentation/analytics/AnalyticsScreen.kt` (the ViewModel, the state and the screen)
- Modify: `K/data/remote/api/OrganizationApi.kt`: remove `getNgoReputation`, `NgoReputationData` and
  `NgoReputationResponse`
- Modify: `K/presentation/components/AnalyticsCharts.kt`: delete `RateContent`
- Modify: both strings files
- Modify: `TODO.md`

**Interfaces:**
- Consumes:
  - `buildDailyActivityCounts`, `ActivitySparklineCard`, `DateTimeUtils.formatShortDate` (Task 1)
  - `DonutChart` (Task 2)
  - `RequestsRing`, `ChartEmptyNote` (Task 3)
  - `ImpactSummaryRow` (Task 4)

- [ ] **Step 1: Stop loading the reputation**

  - Remove `AnalyticsState.ngoReputation`, the `getNgoReputation` call in `loadAll` and its import.
  - Remove `getNgoReputation` and the two reputation classes from `OrganizationApi.kt`, after a repo-wide search
    confirms they have no other caller.
  - Nothing else in the ViewModel changes.

- [ ] **Step 2: Frame**

  - The `Scaffold` takes `containerColor = MaterialTheme.colorScheme.background`.
  - The collector calls `launchSnackbar(snackbarHostState, event.message)`.
  - `HapticPullToRefreshBox` takes `enabled = state.stats != null`.
  - The content column takes `Arrangement.spacedBy(ListGap)`.
  - Delete the trailing `Spacer` and `RATE_CARD_SPACING`. The loading and error states stay.

- [ ] **Step 3: Content**

  Replace `GroceryAnalytics`, `NgoAnalytics`, `ActivityTrendSection`, `RequestStatusSection` and
  `AnalyticsImpactSection` with these `DashboardSection` cards. The order is the same for both roles:

  1. **Impact.** Titled `analytics_impact`, holding `ImpactSummaryRow(s.foodSaved, s.mealsEstimate, s.co2EstimateKg)`.
  2. **Your requests.** Titled `analytics_your_requests`, holding `RequestsRing` over `s.requestStatus`'s six
     counts.
  3. **Activity.**
     - The title is `analytics_activity_trend`. The `action` is `Text(analytics_last_30_days)` in `labelSmall`
       `onSurfaceVariant`.
     - The data is `buildDailyActivityCounts(activities, days = 30, labelOf = DateTimeUtils::formatShortDate)`.
     - The chart is `ActivitySparklineCard(data, labelCount = 3, summary = pluralStringResource(R.plurals.analytics_activity_summary, total, total))`,
       where `total` is the sum of the daily counts.
  4. **Holdings.**
     - **Grocery:** titled `analytics_listings_overview`, over `s.listingStatus`:
       - Active (`open`, `StatusColors.Available`)
       - Reserved (`StatusColors.Reserved`)
       - Expired (`StatusColors.Expired`)
       - Archived (`status_archived`, `MaterialTheme.colorScheme.outline`)
     - **NGO:** titled `analytics_inventory_status`, over `s.inventoryStatus`:
       - In stock (`StatusColors.Available`)
       - Distributed (`StatusColors.Distributed`)
       - Expired (`StatusColors.Expired`)
     - The centre is the total over `stat_total`.
     - With a total of 0, the card shows `ChartEmptyNote` with `analytics_no_listings` or `analytics_no_inventory`
       (Review Focus 1).
     - Keep the comment that collected listings are deleted on pickup.

- [ ] **Step 4: Delete `RateContent`** from `AnalyticsCharts.kt`. It has no caller left.

- [ ] **Step 5: Strings**

  - **Add,** from the spec's table:
    - `analytics_your_requests`
    - `analytics_no_listings`
    - `analytics_no_inventory`
    - the plural `analytics_activity_summary`
  - **Change the values** of `analytics_activity_trend`, `analytics_listings_overview` and
    `analytics_inventory_status`.
  - **Delete** `analytics_pickup_completion_rate` from both files.

- [ ] **Step 6: `TODO.md`**

  - **Snackbars.** In *Snackbars hold up the next event on other screens*, add `AnalyticsScreen` to the list of
    screens that use `launchSnackbar`. Remove the *Shared* bullet, which named only it.
  - **New entry,** under *Deferred cleanups*: *The NGO reputation endpoint has no caller*.
    `OrganizationsController.GetNgoReputation` is no longer called by the app, since Analytics reads the rate from
    `requestStatus`. Remove it, or use it on the NGO's public profile.

- [ ] **Step 7: Commit**

```bash
git add Mobile/app/src/main/java/com/clearchain/app/presentation/analytics Mobile/app/src/main/java/com/clearchain/app/data/remote/api/OrganizationApi.kt Mobile/app/src/main/java/com/clearchain/app/presentation/components/AnalyticsCharts.kt Mobile/app/src/main/res/values/strings.xml Mobile/app/src/main/res/values-vi/strings.xml TODO.md
git commit -m "Make Analytics the track record: impact, your requests, activity and holdings"
```

---

### Task 7: Stats (admin)

**Files:**
- Modify: `K/presentation/admin/analytics/AdminAnalyticsScreen.kt`
- Modify: `K/presentation/admin/analytics/AnalyticsBlocks.kt` (`AnalyticsCard`, `SubHeading`, `LeaderRow`,
  `RankBadge`)
- Modify: `K/ui/theme/Dimens.kt`: add these tokens:
  - `HighlightBorderWidth = 2.dp`
  - `ReasonBarWidth = 72.dp`
  - `RankBadgeSize = 24.dp`
  - `LeaderAvatarSize = 32.dp`
- Modify: both strings files
- Modify: `TODO.md`

**Interfaces:**
- Consumes:
  - `DonutChart` (Task 2)
  - `RequestsRing`, `MeterBar`, `ChartEmptyNote` (Task 3)
  - `FilterChipsFlow` (Task 5)
  - `formatRating` (unchanged)
- Produces: `LeaderRow(rank: Int, name: String, pictureUrl: String?, score: String, isRating: Boolean, fraction: Float, caption: String?, description: String, onClick: (() -> Unit)?)`

- [ ] **Step 1: Frame and highlight**

  - The collector calls `launchSnackbar`.
  - The `LazyColumn` takes `Arrangement.spacedBy(ListGap)`.
  - **`AnalyticsCard`.**
    - It draws `border(HighlightBorderWidth, borderColor, ActionCardShape)`.
    - Its content is `TileGap` apart.
    - The 2.4s delay stays.
  - The four `item { }` calls stay in enum order.

- [ ] **Step 2: Requests card**

  `RequestStatusCard` draws `RequestsRing(f.pending, f.approved, f.ready, f.completed, f.cancelled, f.rejected)` and
  drops its own empty check. `RequestsRing` shows the note.

- [ ] **Step 3: Leaderboards**
  - **Side.** `LeaderboardSide` loses `color`. The two buttons become `FilterChipsFlow`, with the side kept in
    `rememberSaveable`.
  - **Subheadings.** `SubHeading` is `labelSmall` Medium `onSurfaceVariant`, with `semantics { heading() }` and top
    padding `LabelGap`.
  - **The rating rule.** After the rating list, always:
    `pluralStringResource(R.plurals.leaderboard_rating_note, minRatingsToRank, minRatingsToRank)`, in `bodySmall`
    `onSurfaceVariant`.
  - **`LeaderRow`**, with the signature above:
    - The score is `titleSmall` Bold `onSurface`. When `isRating`, a filled `Icons.Default.Star` in `RatingStar`, at
      `DetailIconSize`, follows it.
    - The bar is `MeterBar(fraction, MaterialTheme.colorScheme.primary, …)`. It keeps today's start padding, so it
      begins under the name, now `RankBadgeSize + TileGap + LeaderAvatarSize + TileGap`.
    - `RankBadgeSize`, `LeaderAvatarSize` and `TileGap` replace `LeaderBadge`, `LEADER_AVATAR_SIZE` and `LeaderGap`.
  - **Screen readers.** The row is one element: `clearAndSetSemantics { contentDescription = description }`.
    Clearing removes the `clickable`'s own action, so when `onClick` isn't null, set it again in the same block,
    `onClick(label = stringResource(R.string.cd_open_profile_of, name)) { onClick(); true }`, with the label read
    outside the block. A deleted account's row gets no click action (Review Focus 5).
  - **`LeaderList` builds `description`:**
    - pickups: `pluralStringResource(R.plurals.cd_leader_pickups, pickups, rank, name, pickups)`
    - ratings: `stringResource(R.string.cd_leader_rating, rank, name, formatRating(avg))`
    - followed by `", " + deleted` for a deleted account.

- [ ] **Step 4: Disputes**
  - **Order.** Under the card title come: the summary line, then the Status subheading and its `DonutChart`, then
    the Reasons subheading and its rows, then the resolution line.
  - **Summary line.**
    `stringResource(R.string.quality_summary, pluralStringResource(R.plurals.quality_dispute_count, opened, opened), pluralStringResource(R.plurals.quality_completed_pickup_count, done, done))`,
    where `opened = q.disputesOpened` and `done = data.funnel.completed`. It is `bodySmall` `onSurfaceVariant`.
  - **Status.** Replace `ShareBar` with `DonutChart(slices = today's four outcome slices, centerValue = opened.toString(), centerLabel = stringResource(R.string.stat_total))`.
    Delete `ShareBar`.
  - **`ReasonRow`.**
    - The label wraps: drop `maxLines` and the ellipsis.
    - The bar is `MeterBar(fraction, MaterialTheme.colorScheme.primary, Modifier.width(ReasonBarWidth))`.
    - The count stays at the end.
  - **Resolution line.** Show it only when `q.disputesResolved > 0` and `q.medianHoursToResolve != null`:
    `pluralStringResource(R.plurals.quality_resolution_time, resolved, durationText(hours), resolved)`, in
    `bodySmall` `onSurfaceVariant`. Add a private composable `durationText(hours: Double): String`:
    - under 1 hour: `duration_minutes` with `(hours × 60).roundToInt()`
    - under 48 hours: `duration_hours` with `hours.roundToInt()`
    - otherwise: `duration_days` with `(hours / 24).roundToInt()`

    `formatDuration` stays, for the PDF.

- [ ] **Step 5: Organizations.** Drop `legendFirst = true`, so the ring comes first.

- [ ] **Step 6: Strings**
  - **Add,** from the spec's table:
    - `quality_summary`
    - the plurals `quality_dispute_count` and `quality_completed_pickup_count`
    - the plurals `duration_minutes`, `duration_hours` and `duration_days`
    - the plural `cd_leader_pickups`
    - `cd_leader_rating`
  - **Change `section_request_status_breakdown`** to "Requests" / "Yêu cầu".
  - **In Vietnamese only,** change `section_quality`, `quality_disputes`, `quality_no_data`, `pdf_dispute_rate` and
    `snack_new_dispute` to the spec's "tranh chấp" values. Change the comment "Thống kê admin: khiếu nại" to
    "Thống kê admin: tranh chấp".

- [ ] **Step 7: `TODO.md`**
  - Remove *Dispute outcomes: bar or donut* under *Design decisions*. If the heading is left empty, remove it too.
  - In *Snackbars hold up the next event on other screens*, move `AdminAnalyticsScreen` from the *Admin* bullet to
    the list of screens that use `launchSnackbar`.
  - **New entry,** under *Deferred cleanups*: *The stats PDF writes durations in English*.
    `AdminAnalyticsViewModel.writePdf` writes the median time to resolve through `formatDuration` ("2d", "5h"). The
    screen now writes it with the `duration_*` plurals. Pass the PDF the same words.
  - Re-check the line numbers that entries cite in `AdminAnalyticsScreen.kt` and `AdminAnalyticsViewModel.kt`, and
    update them.

- [ ] **Step 8: Commit**

```bash
git add Mobile/app/src/main/java/com/clearchain/app/presentation/admin/analytics Mobile/app/src/main/java/com/clearchain/app/ui/theme/Dimens.kt Mobile/app/src/main/res/values/strings.xml Mobile/app/src/main/res/values-vi/strings.xml TODO.md
git commit -m "Rebuild Stats on the shared rings, with readable leaderboards and disputes in proportion"
```
