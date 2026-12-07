# Settings, help and notifications redesign

**Date:** 2026-12-07 · **Branch:** `ui/settings` · **Status:** approved 2026-12-07

This redesign covers three screens in the Android app (`Mobile/`), for every role:

- **Settings:** the theme, the language, the phone alerts, and About.
- **Help and FAQ:** questions grouped by the reader's role, and the support email.
- **The notification inbox:** with it come the phone alerts that the app draws from the same notifications.

The redesign fixes the remaining part of finding 2: the FAQ is in English. It also fixes the inbox's part of finding 18: the inbox's short dates use a fixed pattern. Both findings are in `D:\ClearChain-screens\before\README.md`.

The before screenshots are in `D:\ClearChain-screens\before`. They predate this branch:

- `4-shared` 08–11: the theme and language menus, Help, and an expanded FAQ
- `2-grocery`, `3-ngo` and `5-admin`: `02-notifications` and `12-notifications`
- `3-ngo` 17 and `5-admin` 11: Settings

The approved mockups are in `2026-12-07-settings-help-notifications-redesign/`, next to this file. They open in a plain browser, which loads Google Fonts and Material Icons:

- `help.html`: option A was chosen, one page whose questions fold open.
- `settings.html`: option A was chosen, where the value sits under the name and a dialog changes it.
- `inbox.html`: option A was chosen, grouped by day.

Where a mockup and this document differ, this document wins. These are the known differences:

- **All wording.** The questions, the notification titles and bodies, and the switch subtitles in the mockups are samples. The wording is in the sections below.
- **Vietnamese terms.** The mockups write "Tin đăng" for listings and "duyệt" for approve. The app says "Niêm yết" and "Chấp nhận", and so does this document.
- **The note above the switches.** Its wording is in *Settings* below.

## Intent

The user asked for these three screens to be redesigned on the design system, with these constraints:

- UI only, unless a finding needs more.
- Theme tokens and the shared components, with no dp, colour or alpha literals.
- Light and dark, English and Vietnamese, a 720×1280 screen, and large text.
- Every string in both languages, with counts as plurals.
- Screen-reader labels that say what each control does.

The design follows these facts and decisions from the conversation:

- **Notifications are written in the app's language.** Today the server writes every title and body in English, with emoji. This is the largest Vietnamese gap left after finding 2.
  - The user chose the activity feed's model: the server sends each notification's type and its facts, and the app writes the sentence.
  - The inbox and the phone's alerts both use the app's text, so changing the language rewrites the whole inbox.
  - The user approved the changes beyond the UI that this needs.
- **The inbox is a record that people come back to.** It is grouped by day, so a row stays where it is after it's read. Each row opens what it's about.
  - Today no row opens anything: the destination code checks for type names the server never sends.
  - Every icon is the bell, for the same reason.
- **Help is read by all three roles, and by organizations on Pending review.** People waiting for verification can do nothing else in the app yet.
  - The user chose one list per role, plus a shared group.
  - The user chose one page whose questions fold open.
  - Today everyone gets the same ten English questions, and several point to buttons that no longer exist.
- **Settings' switches only silence the phone.** The inbox keeps every notification, and the screen should say so.
  - Theme and Language move to a value under the name, changed in a dialog. The user asked for a recommendation, and this was it.

## Goals

- **Fix finding 2** on these screens. That covers:
  - the FAQ, the notification titles and bodies, and the phone alerts' text, in Vietnamese
  - the notification channel's name and description in both languages
- **Fix the inbox's part of finding 18.** Times read like the activity feed, and day headings use the app's date format.
- **Every inbox row and every phone alert opens what it's about**, the same place from either.
- **Nothing destructive happens without asking.** Clear all asks first.
- **Settings says what it really does.** That means:
  - The switches name what they cover.
  - A note says the inbox keeps everything.
  - A warning appears when the phone blocks ClearChain.
  - "New food listings nearby" stops claiming "nearby": every NGO gets every new listing.
- **Help answers the reader's role**, and describes the app as it is today.
- **Screen readers:**
  - One stop per switch row.
  - Theme and Language are announced with their value.
  - FAQ questions are announced as collapsed or expanded.
  - Unread rows are announced as unread.
  - Each inbox row is named by where it opens.
- **Close the inbox's entry in the snackbar item in `TODO.md`.**
- **Work everywhere:** light and dark, English and Vietnamese, 360×640dp, and font scales up to 200%.

## Non-goals

- **Deleting a single notification.** The server has no endpoint for it, and rows expire after the retention window anyway.
- **Server-written translations.** The server keeps writing its English title and body, for app versions already installed. It doesn't write Vietnamese.
- **What the switches cover.** `SettingsStore.allowsNotification` keeps its mapping, and the switches stay on the device. Nothing about them goes to the server.
- **The grocery's "Listing posted" receipt** (`listing_created`) stays. It gets the app's wording like every other type.
- **Links opened while the app runs.** The `TODO.md` entry *Links don't open while the app is running* covers `VIEW` intents such as a scanned QR label. It stays open. Only taps on ClearChain's own alerts are fixed here.
- **The rest of finding 18 and finding 2:** the Stats chart's short dates, and Verify's "… selected" count.
- **The retention window**, the dashboards' bell, and the unread count.

## Anti-goals

The work fails, even if it looks right, if any of these happen:

- **A notification shows twice in the inbox**, or a notification the server sent never reaches the inbox.
- **An installed copy of today's app breaks or shows blanks.** The server must keep sending `title` and `body`.
- **A new notification shows English in the Vietnamese app**, other than names people typed: food, organizations, and an admin's reason or note.
- **A row or an alert opens the wrong screen**, or looks tappable and does nothing.
- **Turning a switch off hides notifications from the inbox.**
- **Help shows another role's questions**, or an answer that names a button the app doesn't have.
- **Navigation breaks.** Check these paths:
  - each inbox row type → its screen → Back to the inbox
  - a phone alert tapped from a cold start, and while the app is running; Back from where it lands
  - Profile → Help → Back
  - Pending review → Help → Back
  - Settings → Language → the screen comes back in that language
- **dp, colour or alpha literals remain** in the changed files.

## Approaches

These are the ways of carrying the facts that were considered. The user chose 1.

1. **One project, with the facts stored as a single JSON column (chosen).**
   - Each notification gets one new nullable `facts` column, a JSON object.
   - The same object travels with the inbox list and the SignalR event, and as one field of the push.
   - One function in the app turns a type and its facts into a title and body, and another turns them into a destination.
   - The work goes server first, then the inbox, Settings and Help, all on `ui/settings`.
   - Adding a notification type never touches the database again.
   - What it gives up: nothing checks that the fact names match between the server and the app. The activity feed already works this way, and the contract goes in CLAUDE.md.
2. **One project, with typed columns.** Each fact gets its own nullable column and field, which the compiler would check. But every new kind of fact means another column, another hand-run SQL change and two more fields.
3. **Two projects.** Redesign the three screens on today's data now, and add the app's wording later. The first step is smaller, but the Vietnamese inbox stays English until the second project, and the inbox rows get built twice.

The other choices, each made with the user, with mockups in the folder:

- **Help** is one list per role plus a shared group, rather than one list for everyone under headings. It is one page whose questions fold open, rather than topics first, then a page per topic.
- **Theme and Language** show their value under the name and open a dialog of radio buttons. Keeping the pill and its menu was rejected because, at 200% in Vietnamese, the pill takes half the row.
- **The inbox** is grouped by day, rather than New, then Earlier, so a row doesn't move once it has been read.

## Changes beyond the UI

The user approved these through option B, or as part of the playbacks.

### The server

1. **A `facts` column.**
   - Run `ALTER TABLE notifications ADD COLUMN facts text NULL;` by hand on the Supabase database.
   - Add `string? Facts` to `Domain/Entities/Notification.cs`. The lowercase-name loop names the column `facts`.
   - It is plain `text` holding JSON, not `jsonb`, because the project has no JSON column mapping yet.
2. **`NotificationFacts`** goes in `DTOs/Notifications`. It is a class with optional properties, serialised in camelCase with nulls left out:

   | Fact | Type | Meaning |
   |---|---|---|
   | `itemNames` | list of strings | The food: every item of a request, or the one product of a listing or inventory item. |
   | `quantity` | decimal | A listing's or inventory item's quantity, or the one item's quantity added to inventory. |
   | `unit` | string | The unit as stored, which goes with `quantity`. |
   | `party` | string | The other organization's name: the NGO, grocery, registering organization or reporting NGO. |
   | `days` | int | Days until expiry, for the expiring-soon types. |
   | `organizationType` | string | `grocery` or `ngo`. Used by welcome and the two registration alerts. |
   | `reason` | string | A dispute reason key from `DisputeReasons`, never its label. |
   | `outcome` | string | A dispute outcome, seen from the recipient's side: `for_you`, `for_other` or `dismissed`. |
   | `note` | string | Free text typed by an admin: the rejection reason, or the resolution note. |
   | `cause` | string | Why a request ended, when the type alone doesn't say: `account_closed` (the other side closed its account) or `no_answer` (the grocery didn't answer before the pickup date). |

3. **The funnel carries facts.**
   - `SendNotificationAsync` and `SendToOrganizationType` take a `NotificationFacts?` and store it as JSON in `Facts`.
   - `NotificationDto` gains `Facts`, the object deserialised from the column, or null for older rows. The inbox list and the `NotificationReceived` broadcast both send it.
   - The push payload gains one string entry, `facts`, holding the JSON, but only when there are facts.
   - `title` and `body` stay in every payload, in today's English, so installed apps keep working.
4. **Each sender fills its facts** as the type table in *The inbox* lists. Beyond filling facts, these senders change:
   - **`SendNewDisputeAlertToAdmins`** also puts `requestId` (the disputed pickup) in its data, so `DeriveRelatedId` gives the row the request's id. It passes the reason key instead of `DisputeReasons.Label`, and adds the request's item names and the reporter's name.
   - **`SendDisputeResolvedNotification`** sends `outcome` from each recipient's side:
     - The NGO gets `for_you` when the status is `resolved_ngo`, and `for_other` when it's `resolved_grocery`.
     - The grocery gets the reverse.
     - Both get `dismissed` for a dismissal.
     - `party` is the other side's name, and `note` is `AdminResolution`.
   - **`SendInventoryAddedNotification`** takes the request's items instead of one product name, which is the request's summary ("3 items") for a cart request. It sends every item's name, plus `quantity` and `unit` only when there is one item.
   - **`NotifyAccountClosedAsync`'s two sends** add `cause = account_closed`. Their types stay `pickup_rejected` and `pickup_cancelled`.
   - **The stale-request job's cancel** sends the grocery `pickup_cancelled` with `cause = no_answer`. Today `CancelAsync(…, isSystemCancelled: true)` sends it as if the NGO had withdrawn. `CancelAsync` passes the flag through to `SendPickupRequestCancelledNotification`. *(My call after review: today's sentence, "{party} cancelled its request", would be false here.)*
   - **Requests' item names** come from the request's items, falling back to the summary title for a request made before items existed. That is the same rule as `ItemNamesOf` in `OrganizationsController`, which can move somewhere both can use.

### The app

5. **The data layer.**
   - `NotificationData` (DTO) gains `facts: NotificationFactsDto? = null`.
   - `AppNotification` gains a domain `facts`.
   - `NotificationEntity` gains the facts as a JSON string column.
   - `ClearChainDatabase` goes from version 12 to 13, which signs every user out once.
   - The mappings carry facts through every layer, including the SignalR insert and `FCMService`'s insert.
6. **One writer and one destination for every notification.**
   - The writer is a plain function, not a composable, so `FCMService` can call it. It turns a type, its facts and the stored text into a title and body, using `applicationContext` for resources (localized, per CLAUDE.md).
   - The destination function turns a type and `relatedId` into a route, or null.
   - The inbox and the phone's alerts both use the pair.
   - When a type is unknown, or a fact the type's wording needs is missing, the writer returns the stored title and body with emoji removed. That covers rows from before this change and types added on the server later.
7. **`FCMService`:**
   - It writes the alert's title and body with the writer, in the language set when the push arrives.
   - It names the channel from strings: "ClearChain" and "Requests, listings, inventory and account updates", translated. It re-creates the channel on each alert, which renames it after a language change.
   - **A push without `notificationId` starts a sync instead of saving a row.**
     - A fanned-out push (new listings to NGOs, and the admins' alerts) carries no id. Today it is saved under the FCM message id, and then saved again under the server's id by the SignalR event or the next sync, so it shows twice.
     - The server's comment in `SendToOrganizationType` says the client dedupes on type and `relatedId`; it doesn't.
     - `FCMService` calls `NotificationRepository.sync()` instead. The server's row arrives under its own id, so the dashboard's unread badge still counts alerts that came in while the app was in the background.
     - A push that carries `notificationId` is saved as today.
     - *(My call after review. Saving no row would have left the badge short until the inbox was opened, because SignalR doesn't replay missed events and the bell syncs only when it's created.)*
8. **Tapping an alert opens the row's destination,** from a cold start and while the app runs.
   - The alert's intent carries `type`, `relatedId` and `notificationId`, and MainActivity works out the route with the destination function.
   - **From a cold start:** Splash keeps its session and verification gates, then opens the role's dashboard with the destination on top, so Back returns to the dashboard.
   - **While running:** the route goes straight to the `NavController`.
   - Opening an alert marks its row read. An alert that carries `notificationId` marks that row. One without an id marks the newest unread row with the same type and `relatedId`, if the sync has brought it in.
   - `verification_*` alerts keep today's path: recreate, and let Splash's gate decide.
   - The old `pending_screen` / `pending_request_id` handling goes.
9. **Help needs the reader's role.** A small `HelpViewModel` reads it the way `SettingsViewModel` does. Today Help has no ViewModel.
10. **The inbox needs its load state.**
    - `NotificationInboxState` gains whether the first sync is running, whether a pull is running, and whether the last sync failed.
    - `refresh()` gains a quiet form for the start-up sync and a visible form for a pull.
    - A failed pull sends a snackbar, "Couldn't refresh notifications".

## The screens

### Settings (`settings.html`)

- **The title row:** back and "Settings". The screen is a `LazyColumn` padded by `ScreenPadding`, as now.
- **General** is a `DashboardSection` titled "General", with two `MenuRow`s:
  - Theme (`Palette`), whose subtitle is the current value: "System default", "Light" or "Dark".
  - Language (`Language`), whose subtitle is "English" or "Tiếng Việt".
  - Neither row has a chevron, because each opens a dialog. Each row is one button, read as its title and value.
- **The dialogs.** Each is a `ConfirmDialog` titled "Theme" or "Language", with no confirm button and Cancel to dismiss.
  - The options are `RadioOptionRow`s in a `selectableGroup()` column, with the current one selected.
  - Tapping an option applies it and closes the dialog. Tapping the current one just closes it.
  - Language still recreates the activity through `languageApplied`.
  - `SettingsDropdownRow` goes.
- **Phone alerts** is a `DashboardSection` titled "Phone alerts". Under the title is a note in `bodySmall`, `onSurfaceVariant`: "These only silence your phone. Every notification still appears in Notifications."
  - **When the phone blocks ClearChain,** a warning row comes first, in `errorContainer`:
    - It shows `NotificationsOff` in `error`, "Your phone is blocking ClearChain's notifications", and a "Turn on" text button.
    - "Turn on" opens the system's notification settings for the app (`Settings.ACTION_APP_NOTIFICATION_SETTINGS`). Its name, "Turn on notifications for ClearChain", says where it goes.
    - The check is `NotificationManagerCompat.areNotificationsEnabled()`, or the ClearChain channel's importance being `IMPORTANCE_NONE`, run on every `ON_RESUME`. It lives in the screen; the ViewModel doesn't change.
    - The switches stay usable while the phone blocks the app.
  - **The switches.** Each row is a `MenuRow` whose whole row is one `toggleable(role = Role.Switch)`. Its `Switch` is drawn with `onCheckedChange = null` and no scaling. A screen reader hears the title, subtitle and state once.

    | Role | Icon | Title | Subtitle | State |
    |---|---|---|---|---|
    | NGO | `LocalGroceryStore` | New food | When a store posts a listing | `notifNewListing` |
    | NGO | `LocalShipping` | Requests | Approved, ready, rejected or cancelled, and report outcomes | `notifRequestUpdate` |
    | NGO | `Timer` | Expiry reminders | Food in your inventory about to expire, or expired | `notifExpiry` |
    | Grocery | `LocalShipping` | Requests | New requests, pickups, cancellations and report outcomes | `notifRequestUpdate` |
    | Grocery | `Timer` | Expiry reminders | Listings about to expire, or expired | `notifExpiry` |
    | Admin | `PersonAdd` | New registrations | Organizations waiting to be verified, new or resubmitted | `notifAdminRegistration` |
    | Admin | `Gavel` | New disputes | When an NGO reports a pickup | `notifAdminDispute` |

- **About** is a `DashboardSection` titled "About": Terms of service and Privacy policy, as now, with the open-in-new icon and the snackbar when there's no browser. The Version row goes from the menu.
- **The version** is a plain line after the last card, centred, in `bodySmall` and `onSurfaceVariant`: "Version 1.0". It is not a button.
- **Literals** become tokens: the `8.dp` gap becomes `ListGap`, the `16.dp` spacer becomes `ScreenVPadding` (or nothing), and the pill's padding, the icon sizes and the `0.8f` scale go with the pill.

### Help and FAQ (`help.html`, option A)

- **The title row:** back and "Help and FAQ". The same string names Profile's row and Pending review's link (see *Strings*).
- **The groups.** The reader's role's groups come first, then "Your account". If the role can't be read, only "Your account" shows.
  - An organization on Pending review sees the same list as a verified one. The answers describe the app it will use once verified, including the four that point to Profile or Settings. `HelpViewModel` needs only the role. *(My call after review.)* Each group is a `DashboardSection` with the group's title and its questions, separated by `MenuRowDivider`.
- **A question row** is one button for the full row's width, at least `MinTouchTarget` tall.
  - It shows the question in `titleSmall` SemiBold, wrapping, and `ExpandMore` at the end in `onSurfaceVariant` at `Alpha.Chevron`. The icon turns half a turn while the row is open.
  - Tapping it opens the answer under the question, in `bodySmall` and `onSurfaceVariant`.
  - Any number of rows can be open. Which ones are open survives rotation (`rememberSaveable`).
  - A screen reader hears the question, then "Collapsed" or "Expanded" as its state. The click label is "Show answer" or "Hide answer".
- **Still need help?** comes last: a `ClearChainCard` in `primaryContainer`.
  - It holds `MailOutline`, "Still need help?", "Email support@clearchain.app", and `OpenInNew` at `Alpha.Chevron`.
  - The whole card is one button named "Email ClearChain support". It opens an email to the address with the subject "ClearChain help".
  - With no email app, a snackbar says so, as Settings does for links.
  - The address is a `translatable="false"` string, like the Terms link.
- **Literals** become tokens: `CardPadding`, `ListGap`, `Alpha.Chevron`, and no `lineHeight` override.

**The questions.** The English text is below. The Vietnamese follows *Strings*' glossary. Each question and each answer is one string. The answers name what's on screen today.

*Grocery: Your listings*

1. **How do I post food?** Open Add and take a photo of the food. AI suggests a name, category and expiry date for you to check. Add the quantity, tap Preview to see the listing as NGOs will, then post it. NGOs can pick it up during the opening hours in your account details.
2. **Can I change a listing after posting it?** While it's available, open it from Listings and tap the pencil. Once an NGO has reserved it, it can't be edited. Archive hides a listing until you restore it, and Delete removes it.
3. **What happens when food expires?** You get a reminder the day before. Once it expires, NGOs can no longer see it, and it moves to Expired in Listings.

*Grocery: Requests*

4. **What do I do when an NGO requests food?** It shows in Requests under "Needs your action". Approve or reject it. When the food is packed, tap Mark as ready, and the NGO is told it can come.
5. **What if I don't answer a request?** If the pickup date passes while a request is still waiting for you, it's cancelled and the food goes back on offer.
6. **How do I talk to the NGO?** Open the request and tap the message icon at the top. Messages stay open until the request is finished.
7. **What if an NGO reports a problem?** An NGO can report an issue with a completed pickup. An admin reviews it, usually within 24 hours, and you're both told the outcome.

*NGO: Finding food*

1. **How do I find food near me?** Browse shows what stores have posted, as a list or on a map. Set your search area, and use the filters to narrow it down.
2. **Can I save a listing for later?** Tap the heart on a listing. To see only the ones you've saved, open Browse's filters and choose Saved only.
3. **How do I request food?** Tap Add on a listing, or Add to cart on its page. Then open Cart from Browse and send one request per store, with a pickup time inside the store's opening hours.

*NGO: Pickups*

4. **What happens after I send a request?** The store approves or rejects it, then marks it ready when the food is packed. You're notified at each step, and the request says whose turn it is.
5. **Can I cancel a request?** Yes, until the store approves it: open the request and tap Cancel request. After that, message the store.
6. **How do I confirm a pickup?** When you collect the food, open the request and tap Confirm pickup with photo. The food goes into your inventory, and you can rate the store.
7. **Something was wrong with my pickup. What can I do?** Open the completed request and tap Report an issue. An admin reviews it, usually within 24 hours. Each pickup can be reported once.

*NGO: Inventory*

8. **What is Inventory for?** It lists the food you've picked up, grouped by what to hand out first: expiring soon, in stock, expired and distributed.
9. **How do I record that food went out?** Tap Distribute on an item, or select several and mark them together. This can't be undone.
10. **What are QR labels for?** Each item has a label you can share or print from its page. Scanning one with Inventory's scan button opens the item.

*Admin: Verifying organizations*

1. **How do I verify an organization?** Open Verify, check its details and documents, then approve it, or reject it with a reason. A rejected organization can fix its details and send them again, and it comes back to Verify.
2. **Can I handle several at once?** Select them in Verify, then use Approve all or Reject all.

*Admin: Disputes*

3. **Where do I find disputes?** Open disputes are listed on Home, under Waiting on you. Each one opens the pickup it's about.
4. **How do I resolve a dispute?** On the pickup, read the report and choose an outcome: for the NGO, for the store, or dismissed. Add a note if it helps. Both sides are told the outcome.

*Everyone: Your account*

1. **How long does verification take?** Usually 1–3 business days, and you're notified when it's done. If something needs changing, Pending review says what, and you can send your details again. *(Groceries and NGOs only.)*
2. **Why isn't my phone showing notifications?** Check Settings, under Phone alerts: a switch may be off, or your phone may be blocking ClearChain, in which case Settings offers to turn it on. Every notification still appears in Notifications.
3. **How do I change the language or theme?** In Settings, under General. The app switches straight away.
4. **How do I update my organization's details?** Open Profile, then Account details, and tap the pencil. That's what other organizations see. *(Groceries and NGOs only.)*
5. **How do I change my password?** Open Profile, then Change password. You'll need your current password.
6. **How do I delete my account?** Open Profile, then Delete account. You'll need your password, and it can't be undone. The dialog lists what closing your account ends.

### The notification inbox (`inbox.html`, option A)

- **The title row:** back and "Notifications". Its actions are `ClearChainActionIconButton`s:
  - Mark all as read (`DoneAll`, named "Mark all as read"), shown while anything is unread.
  - Clear all (`DeleteSweep` in `error`, named "Clear all notifications"), shown while the list has rows.
- **Clear all asks first.** The dialog is a destructive `ConfirmDialog`:
  - Title: "Clear all %d notifications?" (a plural).
  - Message: "This can't be undone."
  - Buttons: Cancel and Clear all.
  - On a failure, the ViewModel's snackbar stays as it is.
- **The list** goes through `ListArea`:
  - `Loading`: the first sync is running and Room is empty.
  - `Error`: the first sync failed and Room is empty. The title is "Couldn't load notifications", with Try again.
  - `Empty`: today's `no_notifications` with its retention plural.
  - `Content`: the list.
  - Pulling syncs, with the indicator. A successful pull shows no snackbar.
- **Days.** Rows are grouped by the day they arrived, in the phone's time zone: "Today", "Yesterday", then `DateTimeUtils.formatDate` ("Dec 4, 2026", "4 thg 12, 2026").
  - A day's heading is `labelSmall` bold in `onSurfaceVariant`, read as a heading, above a card (`ActionCardShape`, `SectionElevation`) holding that day's rows with `MenuRowDivider` between them.
  - The list keeps Room's order, newest first.
- **A row** is laid out like `ActivityRow`:
  - **The disc:** the type's icon in an `ActivityDiscSize` disc, primary at `Alpha.TileTint`.
  - **The title:** `bodyMedium`, bold while unread.
  - **The body:** `bodySmall` in `onSurfaceVariant`, never cut off.
  - **The time:** `DateTimeUtils.getTimeAgo` ("2 hours ago", then the date after a week), in `bodySmall`.
  - **An unread row:**
    - Its background is primary at `Alpha.TileTint` across the card's full width.
    - Its title ends in a dot of `UnreadDotSize` in primary.
    - It is read as "Unread", before or after its text (the builder's call).
  - **Tapping** marks the row read, then opens the destination. The click label names the destination ("Open request details").
  - **A row with no destination** isn't clickable. It is read as one item.
- **Retention.** After the last day comes a centred line: "Notifications are kept for %d days." (a plural of `retentionDays`).
- **Snackbars** go through `launchSnackbar`.
- **Literals:** the `14.dp`, `40.dp`, `10.dp` and `0.15f` go, along with `SimpleDateFormat`.

**The types.** Every type the server sends, what it carries, how the app writes it, and where it opens. `{items}` is `itemNames` joined with ", ", as `ActivityRow` joins them. `{qty}` is `quantityText(quantity, unit)`. `{party}` falls back to "Grocery store" or "NGO", the strings that `groceryLabel()` and `ngoLabel()` use, depending on whose name it is. A plural is marked (p).

| Type (recipient) | Facts | Icon | Title | Body | Opens |
|---|---|---|---|---|---|
| `pickup_request_created` (grocery) | items, party | `AddShoppingCart` | New request | {party} requested {items}. | Request details |
| `pickup_approved` (NGO) | items, party | `ThumbUp` | Request approved | {party} approved your request for {items}. | Request details |
| `pickup_ready` (NGO) | items, party | `ShoppingBag` | Ready to pick up | {party} has your food ready: {items}. | Request details |
| `pickup_completed` (grocery) | items, party | `TaskAlt` | Picked up | {party} picked up {items}. | Request details |
| `pickup_rejected` (NGO) | items, party | `Cancel` | Request rejected | {party} rejected your request for {items}. | Request details |
| `pickup_rejected` + `cause` (NGO) | items, party, cause | `Cancel` | Request cancelled | {party} closed its account, so your request for {items} was cancelled. | Request details |
| `pickup_cancelled` (grocery) | items, party | `Cancel` | Request cancelled | {party} cancelled its request for {items}. | Request details |
| `pickup_cancelled` + `cause` (grocery) | items, party, cause | `Cancel` | Request cancelled | {party} closed its account, so its request for {items} was cancelled. | Request details |
| `pickup_cancelled` + `cause = no_answer` (grocery) | items, party, cause | `EventBusy` | Request cancelled | {party}'s request for {items} was cancelled because it wasn't answered before the pickup date. | Request details |
| `pickup_request_auto_cancelled` (NGO) | items, party | `EventBusy` | Request cancelled | {party} didn't answer before the pickup date, so your request for {items} was cancelled. | Request details |
| `inventory_added` (NGO) | items; qty when one item | `Inventory2` | Added to inventory | {qty} of {items} added to your inventory. / {items} added to your inventory. | The Inventory tab |
| `new_listing` (NGO) | items, qty, party | `LocalGroceryStore` | New food | {party} posted {qty} of {items}. | Listing details |
| `listing_created` (grocery) | items, qty | `AddCircle` | Listing posted | {qty} of {items} is now offered to NGOs. | Listing details |
| `listing_expiring_soon` (grocery) | items, days | `Timer` | Listing expiring soon | {items} expires in %d day(s). (p) | Listing details |
| `listing_expired` (grocery) | items | `TimerOff` | Listing expired | {items} has expired and is no longer offered. | Listing details |
| `inventory_expiring_soon` (NGO) | items, qty, days | `Timer` | Food expiring soon | {qty} of {items} expires in %d day(s). (p) | Item details |
| `inventory_expired` (NGO) | items | `TimerOff` | Food expired | {items} in your inventory has expired. | Item details |
| `welcome` (grocery, NGO) | organizationType | `Eco` | Welcome to ClearChain | Grocery: Once you're verified, you can post surplus food from Add. NGO: Once you're verified, you can request food from Browse. | Help |
| `new_registration` (admin) | party, organizationType | `PersonAdd` | New organization to verify | {party} ({type}) is waiting to be verified. | The Verify tab |
| `organization_resubmitted` (admin) | party, organizationType | `PersonAdd` | Details sent again | {party} ({type}) updated its details and is waiting for review. | The Verify tab |
| `verification_approved` | none | `Verified` | Organization verified | Your account is fully active. | Account details |
| `verification_rejected` | note (optional) | `ErrorOutline` | Verification not approved | Reason: {note}. Update your details and send them again. / Update your details and send them again. | Account details |
| `new_dispute` (admin) | items, party, reason | `Gavel` | New dispute | {party} reported a problem with {items}: {reason}. | Request details |
| `dispute_resolved` (NGO, grocery) | items, party, outcome, note (optional) | `Gavel` | Report closed | for_you: An admin decided the report about {items} in your favour. for_other: An admin decided the report about {items} in {party}'s favour. dismissed: An admin dismissed the report about {items}. Plus, on its own line: Admin's note: {note} | Request details |

- `{type}` is "grocery store" or "NGO", translated. `{reason}` is `NgoDisputeReason.label(key)`, translated, which already shows a value that isn't a known key as written.
- **"Request details", "Listing details" and "Item details"** use `relatedId`. That's `requestId`, `listingId` or `inventoryId`, as `DeriveRelatedId` picks them. A row whose `relatedId` is null opens nothing.
- **The tabs** open through `navigateToTab` and are named with `cd_open_tab` ("Open Inventory", "Open Verify").
- **The icons** are suggestions from the extended set. Where one is missing, the builder picks the closest one and keeps the meaning.
- **Vietnamese.** These are the titles: Yêu cầu mới, Yêu cầu đã được chấp nhận, Sẵn sàng để lấy, Đã lấy hàng, Yêu cầu bị từ chối, Yêu cầu đã bị hủy, Đã thêm vào kho hàng, Thực phẩm mới, Đã đăng niêm yết, Niêm yết sắp hết hạn, Niêm yết đã hết hạn, Thực phẩm sắp hết hạn, Thực phẩm đã hết hạn, Chào mừng đến với ClearChain, Tổ chức mới cần xác minh, Thông tin đã được gửi lại, Tổ chức đã được xác minh, Xác minh chưa được duyệt, Tranh chấp mới, Báo cáo đã được xử lý. The bodies follow the English with the glossary's terms. The NGO and grocery side says "báo cáo"; the admin's alert says "tranh chấp".

## Shared pieces

- **The notification writer and destination** (*Changes beyond the UI*, item 6) are one registry of types: icon, title, body, click label and route, like `ActivityKind`. Its home and names are the builder's call. It sits where `FCMService`, `MainActivity` and the inbox can all reach it.
- **`UnreadDotSize`** is a new 8dp token in `Dimens.kt`, with the KDoc "the unread dot on an inbox row; no design-system token yet".
- **No new shared component** is needed for the FAQ row, the inbox's day heading or the blocked-alerts row. Each lives in its screen's file unless a second caller appears.

## Strings

- **Both files.** Every new string goes in `values/strings.xml` and `values-vi/strings.xml`. These are plurals: the expiring-soon bodies, the Clear all title, and the retention line.
- **Sentence case:** "Phone alerts", "Help and FAQ", "Mark all as read".
- **Renamed:**
  - `notif_new_listing`: "New food" / "Thực phẩm mới"
  - `notif_request_update`: "Requests" / "Yêu cầu"
  - `notif_admin_dispute`: "New disputes" / "Tranh chấp mới". This replaces the admin side's "khiếu nại".
  - `notifications_settings`: "Phone alerts" / "Thông báo trên điện thoại"
- **One name for Help.** `label_help_faq` becomes "Help and FAQ" / "Trợ giúp và câu hỏi thường gặp", and Help's title and Pending review's link use it too. `help` ("Help & support") is removed once nothing uses it.
- **Settings' Vietnamese:**
  - the note: "Mục này chỉ tắt thông báo trên điện thoại. Mọi thông báo vẫn có trong mục Thông báo."
  - the warning: "Điện thoại đang chặn thông báo của ClearChain", with the button "Bật"
- **Removed** once they have no callers: the inbox's `SimpleDateFormat` text, `app_version`'s menu use (the string stays for the line), and the hard-coded FAQ and support text. Check each for other callers first.
- **The FAQ's Vietnamese glossary,** taken from the app's own strings:

  | English | Vietnamese |
  |---|---|
  | Listings | Niêm yết |
  | Add | Thêm |
  | Requests | Yêu cầu |
  | approve | Chấp nhận |
  | Mark as ready | Đánh dấu sẵn sàng |
  | pickup | lấy hàng |
  | Browse | Duyệt |
  | Cart | Giỏ hàng |
  | Add to cart | Thêm vào giỏ hàng |
  | Saved only | Đã lưu |
  | Cancel request | Hủy yêu cầu |
  | Confirm pickup with photo | Xác nhận lấy hàng bằng ảnh |
  | Report an issue | Báo cáo sự cố |
  | Inventory | Kho hàng |
  | Distribute | Phân phối |
  | QR label | nhãn QR |
  | Verify | Xác minh |
  | dispute (admin) | tranh chấp |
  | Profile | Hồ sơ |
  | Account details | Chi tiết tài khoản |
  | Change password | Đổi mật khẩu |
  | Delete account | Xóa tài khoản |
  | Settings | Cài đặt |
  | General | Chung |

## Housekeeping

- **`TODO.md`:** remove `NotificationInboxScreen` from *Snackbars hold up the next event on other screens*.
- **CLAUDE.md:**
  - Under *Contracts that span both apps*, add the notification types and fact names. They must match on both sides, nothing checks them, and an unknown type falls back to the stored text.
  - Under *Shell pieces*, describe the inbox's rows and days, Help's role groups and folding rows, and Settings' dialogs and switch rows.
  - In *Notifications have two paths*, add that the server sends facts and the app writes the words.
- **README:** the hub table doesn't change, because the event name stays. If the README describes notification payloads anywhere, add `facts` there.
- **`D:\ClearChain-screens\before\README.md`:** after merging, mark finding 2's FAQ and the inbox's part of finding 18 fixed, with the commits, the way earlier entries do.

## Left to the builder

- Names and files for the type registry, the FAQ's string keys and the `HelpViewModel`'s state.
- How the cold-start and running paths hand a route to the `NavController`. One shared pending-route holder is fine.
- How emoji are stripped from stored text: leading emoji and the space after them, at least.
- Whether "Unread" is read before or after the row's text. Click labels reuse `cd_open_request_details`, `cd_open_listing_details`, `cd_open_inventory_item`, `cd_open_account_details` and `cd_open_tab`; Help's ("Open Help") is new.
- Whether the start-up sync's failure shows anything when Room already has rows. It shouldn't, beyond what a pull shows.
