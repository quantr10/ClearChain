# Analytics redesign

**Date:** 2026-12-07 · **Branch:** `ui/analytics` · **Status:** approved 2026-12-07

This redesign covers the analytics screens of the Android app (`Mobile/`):

- **Analytics** (`presentation/analytics/AnalyticsScreen.kt`): one screen for groceries and NGOs, opened from
  Profile. Each role gets its own version.
- **Stats** (`presentation/admin/analytics/`): the admin's Stats tab, which the admin dashboard's cards also open
  at a given section.

It fixes the part of finding 18 that remains: the short dates under the Stats chart use a fixed pattern, and in
Vietnamese they run together ("thg 10 12thg 10 17…"). The request named finding 10 (the red category chip). That
finding is fixed on `main` and these screens show no category, but its lesson applies here: red marks errors only.
Both findings are in `D:\ClearChain-screens\before\README.md`.

The before screenshots, in `D:\ClearChain-screens\before`, predate this branch:

- `2-grocery/12-analytics`
- `3-ngo/16-analytics`
- `5-admin/06-stats`

Each comes in `dark-en`, `light-en` and `light-vi`.

The approved mockups are in `2026-12-07-analytics-redesign/`, next to this file:

- `analytics-structure.html`: option A was chosen, "your track record".
- `admin-stats.html`: option A was chosen, where requests use the same ring as Analytics.

Where a mockup and this document differ, this document wins. The known differences:

- **Card titles.** The mockups' "How your requests end" becomes "Your requests". The ring also counts requests that
  are still under way, so they haven't all ended.
- **All wording.** The mockups' wording is a sample. The final strings are in *Strings*.
- **Card shape.** The Analytics mockup draws the detail-screen card (14px corners). Both screens use the dashboard
  card (`DashboardSection`, 16px), whose title is a heading.

## Intent

The user asked for the three analytics screens to be redesigned on the design system, with the TODO.md swap of
`ShareBar` for `DonutChart`, and with any other TODO.md items that touch these screens. The constraints:

- UI only, unless a finding needs more, and the design says so where it does.
- Theme tokens and the shared components, with no dp, colour or alpha literals.
- Light and dark, English and Vietnamese (about 30% longer), a 720×1280 screen, and large text.
- Every new string in both languages, with counts as plurals.
- Screen-reader labels that say what each control does.

Since the dashboards redesign, the grocery and NGO dashboards already show impact, the listing or inventory
tiles and the week's activity. So Analytics becomes the **track record**: what the organization's food has added
up to, how its requests end, how busy the last 30 days were, and where its listings or inventory stand. The
admin's Stats uses the same chart vocabulary, so a ring means the same thing on every screen.

## Goals

- **One completion rate.** A grocery and an NGO looking at the same requests see the same rate. Today Walmart
  sees 100% and AmericanRedCross 60% for the same five requests, because the grocery's figure leaves out
  cancellations. The rate goes in the centre of a ring whose slices are the requests behind it, on Analytics
  and on Stats alike.
- **Rings that add up.** Every slice of a ring is counted in its centre. Today the grocery's listing ring leaves
  out archived listings, but its centre counts them.
- **Dates that fit (finding 18).** The 30-day chart shows the first day, the middle day and today, written the
  way the app's language writes a short date ("Oct 12", "12 thg 10"). When three don't fit, it shows fewer.
- **No red for what isn't an error.** A low completion rate and the dispute reasons are drawn in neutral
  colours.
- **The dispute bar becomes a ring** (TODO.md, *Dispute outcomes: bar or donut*), and `ShareBar` goes.
- **A leaderboard you can read.** Two chips pick the side instead of a filled and an outlined button. Scores are
  plain text with a neutral bar, a rating has the app's star, and the "rated at least N times" rule shows under
  the ratings. Each row reads as one sentence and is announced by what it opens.
- **Disputes in proportion.** A line compares the disputes with the completed pickups. Once any dispute has been
  closed, a second line gives the median time to resolve. The PDF already reports both.
- **"Tranh chấp" on the admin side.** In Vietnamese the Stats screen says "Khiếu nại". By finding 22's rule the
  admin side says "tranh chấp".
- **Snackbars that don't hold up events** (TODO.md, *Snackbars hold up the next event*): both screens' collectors
  switch to `launchSnackbar`.
- **Tokens throughout** the files this touches.

## Non-goals

- **Server events.** Two TODO.md entries stay open, because each needs server work:
  - *Admin screens wait for pickup events that admins never receive.*
  - *Other admins aren't told when a dispute is resolved.*

  The admin dashboard's `StatsUpdated` bug stays open as well.
- **The admin dashboard's own charts.** It keeps its column chart and its organizations donut (with its legend
  first). It changes only where a shared piece does (see *Shared pieces*): the donut's legend and scaling, the
  card title "Requests", and the completion meter's rounding.
- **`ColumnBarChart`** stays as it is, hard-coded 9sp label included, for the admin dashboard, its only caller
  after this.
- **The impact pills' contrast** (2.9 to 3.6:1, noted in the design system). Fixing it would change the dashboards'
  look, and no finding asks for it.
- **The PDF** keeps its layout and its English duration abbreviations ("2d"). Changing the PDF means changing the
  ViewModel. A TODO.md entry records it.
- **New periods, filters or figures** beyond those the DTOs already carry.
- **Unused statistics fields** (`Timing`, `OldestPendingDays`). Their TODO.md entry stays.

## Anti-goals

The work fails, even if it looks right, if any of these happen:

- **The two sides disagree.** For the same requests, a grocery's and an NGO's rates differ, or a ring's centre
  rate disagrees with its own slices.
- **A ring doesn't add up.** Its slices and its centre count different things.
- **The admin dashboard lands on the wrong card.** Its cards open Stats at a section by scroll index, so the
  sections must keep their order: Requests, Leaderboards, Disputes, Organizations. Each must also stay one list
  item.
- **Meaning rests on colour alone.** Every slice and bar keeps a written label and its count.
- **Red for something that isn't an error.**
- **Clipped or overlapping text** in Vietnamese at 200% text on a 720×1280 screen: date labels, ring centres,
  legends, chips, leaderboard names or reason labels.
- **Loose numbers to a screen reader.** TalkBack reads "3", "1" or "W" without saying what they count.

## Approaches

These are the ways of building it that were considered. The user chose 1.

1. **Upgrade the shared chart pieces in place (chosen).**
   - `DonutChart` moves to tokens and gets a legend that wraps and a ring that grows with the text.
   - A new shared `RequestsRing` draws requests on both screens.
   - `MeterBar` moves to `components/`.
   - `ShareBar` and `RateContent` go.
   - The date fix lands in `ActivitySparklineCard`.

   What it gives up: the admin dashboard's organizations donut, and the grocery and NGO dashboards' sparkline and
   impact row, change too. They pick up the same fixes, so they need checking. This is the single chart
   vocabulary that the TODO.md ShareBar entry asks for.
2. **Build the cards inside the two screen files.** Nothing outside these screens moves. But the bar/donut
   duplication comes back as two rings, and the dashboards keep today's legend and label bugs.
3. **A new chart kit beside the old one.** It's a clean start, but the app has two chart vocabularies until the
   dashboards migrate.

The other choices, each made with the user, with mockups in the folder:

- **Analytics** is the track record (A). The rejected options were the same five cards restyled (B) and only what
  the dashboard lacks (C). C would have dropped impact, which Profile's row promises ("Your pickups and impact").
- **Stats** draws requests as the Analytics ring, with the completion rate in its centre (A). The rejected option
  kept six columns (B). With the ring, the admin dashboard's completion meter opens a card that shows the rate it
  was tapped for. With the columns, four of the six labels wrap in Vietnamese.

## Changes beyond the UI

One, in the ViewModel, needed for the one-rate goal:

- **`AnalyticsViewModel` stops loading the NGO's reputation.** Both roles' rate comes from `requestStatus` in
  `getMyStats`, so the centre, the slices and the line under them come from one object and can't disagree.
  - The NGO's reputation endpoint counts the same requests. But the server rounds it to one decimal and the app
    then cut it with `toInt()`, so a third way of rounding could creep in.
  - Removed: `AnalyticsState.ngoReputation`, the `getNgoReputation` call, and the app's `getNgoReputation` and
    `NgoReputationData` in `OrganizationApi.kt`, which have no other caller.
  - The server endpoint stays. A TODO.md entry notes it has no caller left.

`AdminAnalyticsViewModel`, both states and both events are unchanged. So are the DTOs, apart from
`NgoReputationData` going.

## The screens

### Analytics (`analytics-structure.html`, option A)

**Frame.**
- The `Scaffold` takes `background`. Today it takes `surfaceVariant` at 0.4, which is an alpha literal.
- `ScreenTitleRow` ("Analytics", with back) stays above every state.
- The content is a scrolling column inset by `ScreenPadding`, with cards `ListGap` apart and no trailing spacer.
- **States.**
  - The first load shows `LoadingState`, as today.
  - A failed first load shows `EmptyState` with Retry, and pull is off (`HapticPullToRefreshBox(enabled = …)`), as
    elsewhere in the app.
  - A failed refresh keeps the figures and sends the snackbar, now through `launchSnackbar`.

**Cards**, each a `DashboardSection`, in this order for both roles:

1. **Impact** (`analytics_impact`): `ImpactSummaryRow`, as on the dashboards (see *Shared pieces*).
2. **Your requests** (`analytics_your_requests`): `RequestsRing` over `requestStatus`.
3. **Activity** (`analytics_activity_trend`, now "Activity").
   - "Last 30 days" (`analytics_last_30_days`) sits in the section's `action` slot, in `labelSmall`
     `onSurfaceVariant`.
   - The body is `ActivitySparklineCard` with no title of its own, over
     `buildDailyActivityCounts(activities, days = 30)`.
   - It shows three date labels (see *Shared pieces*) and reads as one summary: `analytics_activity_summary`
     ("4 actions in the last 30 days"). The count is the sum of the chart's daily counts.
   - With no activity it keeps today's flat line and "Nothing here yet."
4. **Your listings** (grocery, `analytics_listings_overview`, now "Your listings") or **Your inventory** (NGO,
   `analytics_inventory_status`, now "Your inventory"). Each is a `DonutChart` with the total and "Total" in the
   centre.

   | Role | Slices, in order |
   |---|---|
   | Grocery | Active (`open`, `StatusColors.Available`), Reserved (`StatusColors.Reserved`), Expired (`StatusColors.Expired`), Archived (`status_archived`, `colorScheme.outline`) |
   | NGO | In stock (`StatusColors.Available`), Distributed (`StatusColors.Distributed`), Expired (`StatusColors.Expired`) |

   - **Archived is new** in the ring, so the slices add up to the centre. It takes `outline` because on a badge
     Archived shares Expired's grey, and two grey slices side by side would read as one. The legend names it.
   - **Collected listings** are deleted on pickup, so the grocery's ring covers listings that haven't been picked
     up. Today's code comment says so, and it stays.
   - **With a total of 0**, the card shows a note instead of the ring: `analytics_no_listings` or
     `analytics_no_inventory`.

The completion-rate card and the six-column status card go. Their figures live in the requests ring.

### Stats (`admin-stats.html`, option A)

**Frame.**
- The title row ("Stats & Analytics" and the PDF export button) is unchanged.
- The `LazyColumn` keeps one item per section in `AnalyticsSection` order, `ListGap` apart.
- Loading, the error state, pull, the PDF export and the jump from the admin dashboard are unchanged.
- The highlight border takes tokens: a new `HighlightBorderWidth` (2dp, no design-system token yet) on
  `ActionCardShape`. The 2.4s delay stays.
- The snackbar collector switches to `launchSnackbar`.

**Requests** (`section_request_status_breakdown`, now "Requests"):
- `RequestsRing` over `data.funnel`'s six counts.
- When `funnel.requests` is 0, the card shows `chart_no_requests`, as today.
- The new title also shows on the admin dashboard's drill-down card and as the PDF's heading, so all three say
  the same thing.

**Leaderboards** (`section_leaderboards`):
- **Side chips.** Grocery Stores and NGOs are two single-choice chips (`FilterChipsRow`'s look). Inside a card they
  wrap onto a second line rather than scroll sideways (see *Shared pieces*). The choice stays in
  `rememberSaveable`. The side no longer has a colour of its own.
- **Lists.** The Pickups subheading comes first, then its list, then the Rating subheading and its list.
- **The rating rule.** Under the ratings, the rule shows in `bodySmall` `onSurfaceVariant`:
  `leaderboard_rating_note` with `minRatingsToRank` ("Only organizations rated at least 3 times are ranked."). It
  shows even when the list is empty, so it explains "No rankings yet."
- **Subheadings** (`SubHeading`) sit below the card title in the hierarchy: `labelSmall` Medium in
  `onSurfaceVariant`, with heading semantics. Today they're `labelLarge`, larger than the card title.
- **A row** (`LeaderRow`) keeps the rank badge, the avatar, the name (and "Deleted account" under it), the score
  and the bar.
  - The score is `onSurface`. Today it's the side's colour, and BrandGreen text fails contrast.
  - The bar is `primary`.
  - A rating's score is `formatRating` followed by a filled star icon in `RatingStar`.
  - For pickups, the bar is measured against the leader's count. For ratings, it's measured against 5.
  - **Screen readers** hear the whole row as one, with the bar left out:
    - pickups: `cd_leader_pickups` ("Rank 1, Walmart, 3 pickups")
    - ratings: `cd_leader_rating` ("Rank 1, Walmart, rated 3.7")
    - plus "Deleted account" when it applies.

    A clickable row's click label is `cd_open_profile_of` ("Open Walmart's profile"). A deleted account's row
    isn't clickable.

**Disputes** (`section_quality`; in Vietnamese "Tranh chấp"):
- With no disputes, the card shows `quality_no_data`, as today.
- **A summary line** in `bodySmall` `onSurfaceVariant` comes first: `quality_summary`, built from
  `quality_dispute_count` and `quality_completed_pickup_count` ("3 disputes on 3 completed pickups"). The pickups
  are `funnel.completed`.
- **Status:** the subheading, then a `DonutChart` (centre: the dispute total and "Total"). The slices are:
  - Open: `StatusColors.Pending`
  - NGO's favor: `StatusColors.Approved`
  - Grocery's favor: `StatusColors.Available`
  - Dismissed: `StatusColors.Expired`

  This replaces `ShareBar`.
- **Reasons:** the subheading, then one row per reason. Each row holds the translated label, which wraps rather
  than being cut, then a `MeterBar` in `primary` against all disputes, then the count. The bar is no longer
  `error`.
- **When `disputesResolved` > 0**, a last line gives the time to resolve: `quality_resolution_time`, with the
  median written through the new `duration_*` plurals ("Median 2 days to resolve · 1 closed").
  - Under 1 hour, it's minutes. Under 48 hours, hours. Otherwise, days. These are the thresholds `formatDuration`
    uses.
  - With no median, the line is left out.

**Organizations** (`section_organizations`):
- Today's `DonutChart` slices: groceries and NGOs net of those awaiting verification, then Awaiting verification.
- The ring now comes first, like every other ring on these screens. The admin dashboard keeps its own legend-first
  donut.
- With no organizations, the card shows `chart_no_organizations`, as today.

## Shared pieces

All in `presentation/components/` unless noted.

- **`DonutChart`** (`AnalyticsCharts.kt`)
  - **Size.** The diameter becomes a token, `DonutDiameter` (104dp, no design-system token yet), multiplied by
    the font scale when that's above 1, so the hole keeps room for its centre text. The stroke (22% of the
    diameter) and the 2° gap between slices become named constants.
  - **Layout.** The ring sits beside the legend while the legend gets at least half the width. Otherwise the ring
    goes above the legend, centred. `legendFirst` stays, for the admin dashboard, and applies only side by side.
  - **Legend rows.** The label wraps (no `maxLines = 1`). The dot lines up with its first line, and the count sits
    at the end.
  - **Centre.** The value is `titleMedium` Bold. The label is `labelSmall` `onSurfaceVariant`, centred, and wraps
    within the hole, two lines at most.
  - **Zero slices** are left out, as today. Callers show their empty note instead of a ring with nothing in it.
  - **Screen readers.**
    - The ring's canvas is silent.
    - The centre reads as one ("60% completed", "10 Total").
    - Each legend row reads as one ("Completed, 3").
    - The footnote reads as text.
- **`RequestsRing`** (new, `AnalyticsCharts.kt`). It takes the six request counts, in the order
  `requestStatusBars` takes them.
  - Its slices come from `requestStatusBars`.
  - The centre is the rate (`label_percent`) over `analytics_ring_completed` ("completed").
  - The footnote is `analytics_completed_of_requests` ("3 completed of 5 total requests").
  - The rate is `completed / total × 100`, rounded to the nearest whole number. The total is all six, including
    requests still under way, which is how the admin dashboard and the server's reputation count it.
  - The rate is written by one shared function (`completionPercent`, say). The admin dashboard's completion meter
    uses it too, in place of `toInt()`, which cuts 66.7 to 66. Otherwise the meter would say 66% and open a card
    that says 67%. That one line is the dashboard's only other change.
  - With a total of 0, it shows `chart_no_requests`. Analytics and Stats both use it.
- **`MeterBar`** moves from `admin/analytics/AnalyticsBlocks.kt` to `AnalyticsCharts.kt`.
  - The leaderboard and the reasons both use it, at one height: a new token, `MeterBarHeight`. The reason bar's
    fixed width gets a token too.
  - It stays silent to screen readers, and a NaN fraction still draws an empty track.
- **`ChartEmptyNote`.** `EmptyChartNote` moves from `AnalyticsBlocks.kt` to `components/`, because Analytics uses
  it too. Its padding takes a token.
- **`ShareBar`** (`AdminAnalyticsScreen.kt`) and **`RateContent`** (`AnalyticsCharts.kt`) are deleted.
  `ColumnBarChart` and `requestStatusBars` stay.
- **`ActivitySparklineCard` and `buildDailyActivityCounts`** (`ActivitySparklineCard.kt`)
  - **Date format.** Labels for dates are written through a new `DateTimeUtils.formatShortDate(LocalDate)`,
    built with Android's best pattern for "MMMd" in the app's locale ("Oct 12", "12 thg 10"). The `labelPattern`
    parameter goes. The 7-day week keeps its weekday names ("EEE").
  - **Which labels.** The caller says how many labels it wants. They are spaced evenly and always include the
    first day and today: three for Analytics, seven for the week. If they don't fit on one line at the current
    text size, the chart shows the most evenly spaced set that fits, down to the first and last. This replaces
    the stride sampling, which gives four labels for 30 days.
  - **Screen readers.** Date labels are hidden from screen readers. A new optional `summary` parameter makes the
    chart read as one sentence. Analytics passes `analytics_activity_summary`; the dashboards pass none.
  - **The dashboards' week** picks up the fit rule and the hidden labels too.
- **`ImpactSummaryRow` and `ImpactStatCell`**
  - The cells align to the top, so a two-line Vietnamese label doesn't push its icon down.
  - Labels wrap without a line limit.
  - The kilogram values go through `quantityText(kg, "kg")` ("9 kg", as the design system writes quantities).
  - The disc size, the icon size, both tint alphas and the pill padding take tokens. The new ones are
    `ImpactDiscSize`, `Alpha.ImpactDisc` and `Alpha.ImpactPill`, each with no design-system token yet.
  - This shows on the grocery and NGO dashboards too.
- **Chips in a card** (`FilterComponents.kt`). The typed `FilterChipsRow` is a `LazyRow` with the screen gutter.
  Inside a card, the leaderboard needs the same chips with no gutter, wrapping onto a second line. Add that
  without changing the list screens' chip rows. The chips still share `HeaderChip`.

**Tokens.** Every dp, colour and alpha in the files this touches comes from `ui/theme`. Where none fits, add one
with its KDoc saying "no design-system token yet", as `Dimens.kt` and `Alpha.kt` already do.

## Large text and Vietnamese

Check each screen at 200% text in Vietnamese on 720×1280 (the before screenshots' emulator):

- **Rings.** The ring grows and the legend drops below it, and the centre label ("hoàn thành", "Tổng") wraps
  inside the hole.
- **Date labels.** They thin out to the first and last day rather than overlap.
- **Leaderboard chips.** "Cửa hàng thực phẩm" and "NGO" wrap onto two lines rather than scroll.
- **Leaderboard rows.** A long name ellipsizes on one line, as today. The score keeps its width.
- **Reasons** wrap within the space left by the bar and the count.
- **Impact labels** wrap to as many lines as they need, with the cells top-aligned.

## Strings

New strings and changed values, in English and Vietnamese. Counts are plurals.

| Key | English | Vietnamese |
|---|---|---|
| `analytics_your_requests` (new) | Your requests | Yêu cầu của bạn |
| `analytics_ring_completed` (new) | completed | hoàn thành |
| `analytics_activity_trend` (value) | Activity | Hoạt động |
| `analytics_listings_overview` (value) | Your listings | Niêm yết của bạn |
| `analytics_inventory_status` (value) | Your inventory | Kho hàng của bạn |
| `analytics_no_listings` (new) | No listings yet. | Chưa có niêm yết nào. |
| `analytics_no_inventory` (new) | Nothing in your inventory yet. | Kho hàng của bạn chưa có gì. |
| `analytics_activity_summary` (new plural) | %d action / %d actions in the last 30 days | %d hoạt động trong 30 ngày qua |
| `section_request_status_breakdown` (value) | Requests | Yêu cầu |
| `quality_summary` (new) | %1$s on %2$s | %1$s trên %2$s |
| `quality_dispute_count` (new plural) | %d dispute / %d disputes | %d tranh chấp |
| `quality_completed_pickup_count` (new plural) | %d completed pickup / %d completed pickups | %d lượt lấy hàng đã hoàn thành |
| `duration_minutes` (new plural) | %d minute / %d minutes | %d phút |
| `duration_hours` (new plural) | %d hour / %d hours | %d giờ |
| `duration_days` (new plural) | %d day / %d days | %d ngày |
| `cd_leader_pickups` (new plural on the count) | Rank %1$d, %2$s, %3$d pickup / pickups | Hạng %1$d, %2$s, %3$d lượt lấy hàng |
| `cd_leader_rating` (new) | Rank %1$d, %2$s, rated %3$s | Hạng %1$d, %2$s, đánh giá %3$s |

**Vietnamese only**, so the admin side says "tranh chấp" (finding 22):

| Key | Now | Becomes |
|---|---|---|
| `section_quality` | Khiếu nại | Tranh chấp |
| `quality_disputes` | Khiếu nại đã mở | Tranh chấp đã mở |
| `quality_no_data` | Chưa có khiếu nại nào. | Chưa có tranh chấp nào. |
| `pdf_dispute_rate` | Tỷ lệ khiếu nại | Tỷ lệ tranh chấp |
| `snack_new_dispute` (the admin dashboard's snackbar) | Khiếu nại mới: %1$s từ %2$s | Tranh chấp mới: %1$s từ %2$s |

The comment above that block in `values-vi/strings.xml` changes the same way.

**Removed** once nothing uses them: `analytics_pickup_completion_rate`, in both files. Lint's unused-resource check
confirms the rest.

**Reused:**
- `analytics_impact`, `analytics_last_30_days`, `analytics_completed_of_requests`, `label_percent`, `stat_total`
- the status names, `status_archived`
- `chart_no_requests`, `chart_no_organizations`, `quality_no_data`
- `leaderboard_rating_note`, `quality_resolution_time`, `cd_open_profile_of`
- `org_type_groceries`, `org_type_ngos`, `stat_awaiting_verification`
- the dispute status and outcome strings

## Housekeeping

- **TODO.md**
  - Remove *Dispute outcomes: bar or donut*.
  - Remove `AdminAnalyticsScreen` and `AnalyticsScreen` from *Snackbars hold up the next event*.
  - Add two entries: the PDF's English duration abbreviations, and the reputation endpoint with no caller left.
  - Check the line numbers that the remaining admin-analytics entries cite.
- **CLAUDE.md:** add a **Charts** bullet under *Shell pieces*:
  - `DonutChart` (slices add up to the centre; the legend wraps, and the ring grows and stacks with large text)
  - `RequestsRing` (the one completion rate)
  - `MeterBar`
  - the sparkline's date labels, through `formatShortDate`
  - no red outside errors
- **Comments** follow the style rules: KDoc on declarations, `// ── Title ───` dividers, no change-log comments.
  The new components get KDoc.

## Left to the builder

- **Names.** The new tokens' and composables' names, and whether `RequestsRing` takes six ints or a small data
  holder.
- **Measuring.** How `DonutChart`'s side-by-side-or-stacked rule and the sparkline's fit rule measure. A custom
  `Layout` or `SubcomposeLayout` are both fine. `BadgeBesideOrBelow` and `EqualOrStackedRow` are precedents.
- **Wrapping chips.** The API for wrapping chips (a parameter or a sibling composable), as long as the list
  screens' rows don't change.
- **Files.** Whether `AnalyticsViewModel` moves out of `AnalyticsScreen.kt`. It's fine to leave it, and the
  screen pattern would split it.
- **Commits.** The order of work and how it splits into commits.
