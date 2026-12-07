# Settings, Help and Notifications Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild Settings, Help and FAQ, and the notification inbox on the design system. The server sends each notification's facts, and the app writes every notification's words in its own language, for the inbox and the phone's alerts.

**Architecture:**
- **Server first** (Tasks 1–2): a `facts` JSON column and the `NotificationFacts` DTO travel through the existing funnel, and then every sender fills its facts.
- **App plumbing** (Tasks 3–5): facts through the DTO, domain, Room and SignalR layers; one registry per notification type that holds the icon, title, body and destination; and the phone's alerts through that registry, including what a tap opens.
- **Screens** (Tasks 6–8): the inbox, Settings and Help.
- A task records its own `CLAUDE.md` and `TODO.md` changes. There is no separate docs task.

**Tech Stack:**
- Server: ASP.NET Core 8, EF Core with Npgsql, System.Text.Json, FirebaseAdmin.
- App: Kotlin, Jetpack Compose with Material 3, Navigation Compose, Hilt, Room, kotlinx.serialization (Retrofit), and the SignalR Java client (Gson).

**Spec:** `docs/superpowers/specs/2026-12-07-settings-help-notifications-redesign-design.md`.
- The approved mockups are in `docs/superpowers/specs/2026-12-07-settings-help-notifications-redesign/`.
- Where a mockup and the spec differ, the spec wins.
- The spec's tables of types, switches and FAQ questions are the source for every value this plan cites by name.
- The *Strings* table at the end holds the exact English and Vietnamese for every key this plan adds or rewords. The FAQ's Vietnamese is the exception (see Task 8).

**Path shorthand:**
- `K/` is `Mobile/app/src/main/java/com/clearchain/app/`.
- `R/` is `Mobile/app/src/main/res/`.
- `B/` is `Backend/ClearChain.API/`.
- "Both strings files" are `R/values/strings.xml` and `R/values-vi/strings.xml`.

**Not in this plan:**
- **Tests, builds, lint, screenshots and reviews.** The repo has no automated tests, and the user asked for these steps to be left out.

## Global Constraints

- **Beyond the UI, only the spec's *Changes beyond the UI*:**

  | Task | Allowed changes |
  |---|---|
  | 1 | the `facts` column, `NotificationFacts`, and the funnel |
  | 2 | each sender's facts and signature changes, `CancelAsync`'s flag, and the dispute controller's loads |
  | 3 | the app's DTO, domain, entity, DAO and repository additions, and Room version 13 |
  | 5 | `FCMService`, `MainActivity`, Splash's routing, and `PendingAlertRoute` |
  | 6 | `NotificationInboxState`'s three load fields and `refresh` |
  | 8 | `HelpViewModel`, and `sendEmail` returning `Boolean` |

- **The hand-run SQL comes first.** Run `ALTER TABLE notifications ADD COLUMN facts text NULL;` against the database before any server code that maps `Facts` runs. Task 1 says when.
- **Installed apps keep working.** The server keeps every `title` and `body` exactly as it writes them today, in English, in the DTO and in the push. A sender whose parameters change still builds the same English text from the same values.
- **No literals.** When a task is done, the composables it owns contain no dp, colour or alpha literals. The existing tokens are:
  - spacing: `LabelGap` (4dp), `IconGap` (6dp), `ListGap` (8dp), `TileGap` (10dp), `CardPadding` (12dp), `ScreenHPadding` (16dp), `ScreenVPadding` (8dp), `ScreenPadding`
  - sizes: `ControlIconSize` (18dp), `TitleIconSize` (20dp), `ActivityDiscSize` (32dp), `MinTouchTarget` (48dp)
  - shapes: `ActionCardShape`, `ThumbnailShape`
  - elevation: `SectionElevation`
  - opacity: `Alpha.TileTint`, `Alpha.Chevron`
  - colour: `MaterialTheme.colorScheme.*`

  The one new token is `UnreadDotSize` (Task 6).
- **Strings.** Every new or reworded string goes in both strings files, as the *Strings* table gives it.
  - Counts use `<plurals>`. Vietnamese has only `other`.
  - Use sentence case.
  - Delete a key a task leaves unused only after a repo-wide search confirms nothing else uses it. Each task names the keys to expect.
- **Heights.** Rows and controls use `heightIn(min = …)`, never a fixed height. A row that opens something is at least `MinTouchTarget` tall.
- **Every screen works** in light and dark, in English and Vietnamese (about 30% longer), at 360×640dp, and at font scale 2.0.
- **Screen-reader labels say what the control does.** A row that opens something is one item with an `onClickLabel`. A picture inside a control that already names itself is silent.
- **Snackbars** from a `uiEvent` collector go through `launchSnackbar(hostState, message)`.
- **Gson and nullability.** The SignalR client parses `NotificationData` with Gson, which ignores Kotlin defaults. Every field of `NotificationFactsDto` is nullable, and the DTO's `facts` is nullable.
- **Code style:**
  - Star imports in Kotlin, and no trailing commas.
  - KDoc or `<summary>` on every new declaration.
  - `// ── Title ───` dividers padded to column 80, in sentence case.
  - LF line endings, 4-space indents, lines under 120 columns, no change-log comments.
  - C#: file-scoped namespaces, and braces on their own line.
- **Commits.** Each task ends with one commit on `ui/settings`: a sentence-case imperative subject, a short body, and
  ```
  Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
  ```

## Review Focus

There are no test steps. Each line below is written as a requirement inside the task that owns the code, marked **(Review Focus N)**.

1. **Rows from before this change, and types the app doesn't know.** A row with null facts, an unknown `type`, or facts missing the names its wording needs shows its stored title and body with the leading emoji removed. It never shows "null", an empty title, or "{party}". A row with no destination isn't clickable. (Tasks 4, 6)
2. **One notification, one row.** A push without `notificationId` never inserts a row. A push with one replaces the same row that the SignalR event or the sync brings. The unread badge counts an NGO's background "New food" alerts after the sync. (Tasks 3, 5)
3. **Tapping an alert,** both from a cold start and while the app is open on any screen. It lands on the destination with the role's dashboard under it. A signed-out or unverified user lands where Splash's gates send them, and the pending route is dropped. Verification alerts still recreate the activity. (Task 5)
4. **Language switches.** After switching language in Settings, every inbox row is rewritten, including its day headings and times, and the next phone alert and the channel's name use the new language. (Tasks 4, 5, 6, 7)
5. **Font scale 2.0 in Vietnamese at 360dp.** These must all hold:
   - Settings' switch subtitles and the blocked warning wrap, and the switch stays visible.
   - The radio labels wrap.
   - The FAQ's questions and their chevron wrap without clipping.
   - The inbox's title row keeps both action buttons, and day headings and bodies wrap.

   (Tasks 6, 7, 8)

---

## Server

### Task 1: Facts through the notification funnel

**Files:**
- Modify: `Backend/ClearChain.Domain/Entities/Notification.cs`
- Create: `B/DTOs/Notifications/NotificationFacts.cs`
- Modify: `B/DTOs/Notifications/NotificationDtos.cs` (`NotificationDto`)
- Modify: `B/Services/IPushNotificationService.cs` (`SendNotificationAsync`)
- Modify: `B/Services/PushNotificationService.cs` (`SendNotificationAsync`, `SendToOrganizationType`, `PersistAsync`, `PushToUserAsync`, `PushToTokensAsync`)

**Interfaces:**
- Produces:
  ```csharp
  /// <summary>One notification's facts; the app writes the sentence from them. Nothing here is display text.</summary>
  public class NotificationFacts
  {
      public List<string>? ItemNames { get; set; }
      public decimal? Quantity { get; set; }
      public string? Unit { get; set; }
      public string? Party { get; set; }
      public int? Days { get; set; }
      public string? OrganizationType { get; set; }
      public string? Reason { get; set; }
      public string? Outcome { get; set; }
      public string? Note { get; set; }
      public string? Cause { get; set; }

      /// <summary>camelCase, nulls left out: the column's and the push's shape.</summary>
      public static readonly JsonSerializerOptions JsonOptions;
      public string ToJson();
      public static NotificationFacts? FromJson(string? json);   // null on null, blank or unreadable
  }
  ```
  - `Notification.Facts` is a `string?`.
  - `NotificationDto.Facts` is a `NotificationFacts?`.
  - `Task SendNotificationAsync(Guid userId, string title, string body, Dictionary<string, string> data, NotificationFacts? facts = null)`.
  - The private `SendToOrganizationType(string organizationType, string title, string body, Dictionary<string, string> data, NotificationFacts? facts = null)`.
  - Task 2 uses all of these.

- [ ] **Step 1: The column.** Ask the user to run `ALTER TABLE notifications ADD COLUMN facts text NULL;` on the Supabase database. Wait for them to confirm before Step 2.
- [ ] **Step 2: The entity.** Add `public string? Facts { get; set; }` to `Notification`, with a summary: the facts as JSON, null for rows written before facts existed. The lowercase loop names the column `facts`. `ApplicationDbContext` needs no change.
- [ ] **Step 3: `NotificationFacts`.**
  - Each property's summary is the spec's *Changes beyond the UI*, item 2 table row.
  - `Outcome` lists `for_you | for_other | dismissed`, and `Cause` lists `account_closed | no_answer`.
  - `JsonOptions` is `new(JsonSerializerDefaults.Web) { DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull }`.
  - `FromJson` catches `JsonException`.
- [ ] **Step 4: The DTO.** Add `public NotificationFacts? Facts { get; set; }` to `NotificationDto`. In `From`, set it to `NotificationFacts.FromJson(n.Facts)`. The inbox list and the `NotificationReceived` broadcast both carry it through ASP.NET's and SignalR's default camelCase.
- [ ] **Step 5: The funnel.**
  - `SendNotificationAsync` and `SendToOrganizationType` gain the trailing `facts` parameter, and so does the interface's `SendNotificationAsync`.
  - Both write `Facts = facts?.ToJson()` on the rows they build. `PersistAsync` takes the facts too.
  - `PushToUserAsync` and `PushToTokensAsync` take `NotificationFacts? facts` and add `payload["facts"] = facts.ToJson()` only when `facts != null`.
  - `title` and `body` stay in the payload, unchanged.
- [ ] **Step 6: Commit.** Subject: `Store and send each notification's facts`.

### Task 2: Every sender fills its facts

**Files:**
- Modify: `B/Services/IPushNotificationService.cs`
- Modify: `B/Services/PushNotificationService.cs` (every `Send*` method)
- Modify: `B/Services/PickupRequestSummary.cs` (gains `ItemNames`)
- Modify: `B/Controllers/OrganizationsController.cs` (`ItemNamesOf` moves out)
- Modify: `B/Services/PickupRequestService.cs` (`CancelAsync`, `NotifyAccountClosedAsync`, `MarkPickedUpAsync`)
- Modify: `B/Controllers/DisputesController.cs` (`CreateDispute`'s pickup load and send, `ResolveDispute`'s sends)

**Interfaces:**
- Consumes: Task 1's `NotificationFacts` and the `facts` parameters.
- Produces these signatures, which replace today's:
  ```csharp
  public static List<string> ItemNames(PickupRequest request)   // in PickupRequestSummary; today's ItemNamesOf rule
  Task SendPickupRequestCancelledNotification(Guid groceryId, PickupRequestData request, string? cause = null);
  Task SendInventoryAddedNotification(Guid userId, PickupRequestData request);
  Task SendNewDisputeAlertToAdmins(Guid disputeId, Guid pickupRequestId, string reasonKey, string initiatorName, IReadOnlyList<string> itemNames);
  Task SendDisputeResolvedNotification(Guid userId, Guid pickupRequestId, string reason, string status, string? adminResolution, string screen, string outcome, string partyName, IReadOnlyList<string> itemNames);
  ```

- [ ] **Step 1: Item names.**
  - Move `OrganizationsController.ItemNamesOf` to `PickupRequestSummary.ItemNames`, as a public static method with its summary, and call it from `OrganizationsController`.
  - In `PushNotificationService`, add `private static List<string> ItemNames(PickupRequestData request)`. It applies the same rule to `request.Items` (non-blank `ListingTitle`s), falling back to `[request.ListingTitle]` when that isn't blank, or else `[]`.
- [ ] **Step 2: The request senders** pass `new NotificationFacts { ItemNames = ItemNames(request), Party = … }`.
  - `Party` is `request.NgoName` for the grocery's types (created, completed, cancelled).
  - `Party` is `request.GroceryName` for the NGO's (approved, ready, rejected, auto-cancelled, grocery-closed).
  - `SendPickupRequestGroceryClosedNotification` adds `Cause = "account_closed"`.
  - `SendPickupRequestCancelledNotification` passes its `cause` argument through.
- [ ] **Step 3: The cancel paths.**
  - `NotifyAccountClosedAsync`'s grocery send passes `cause: "account_closed"`.
  - `CancelAsync`'s grocery send passes `cause: isSystemCancelled ? "no_answer" : null`.
- [ ] **Step 4: Inventory added.**
  - `SendInventoryAddedNotification(userId, request)` sends `ItemNames = ItemNames(request)`.
  - When `request.Items.Count == 1` (or there are no items), it also sends `Quantity` and `Unit` from that item or from the summary.
  - Its English body stays `$"{quantity} {unit} of {name} added to your inventory"`, built from `request.RequestedQuantity`, `request.ListingUnit` and `request.ListingTitle`, which hold today's values.
  - `MarkPickedUpAsync` passes `data`, and its `productName` and `unit` locals go if nothing else uses them.
- [ ] **Step 5: Listings and inventory.**

  | Sender | Facts |
  |---|---|
  | new listing | `ItemNames = [listing.Title]`, `Quantity = listing.Quantity`, `Unit = listing.Unit`, `Party = listing.GroceryName` |
  | listing created | `ItemNames`, `Quantity`, `Unit` |
  | listing expiring soon | `ItemNames`, `Days = DaysUntil(listing.ExpiryDate)` |
  | listing expired | `ItemNames` |
  | inventory expiring soon | `ItemNames = [item.ProductName]`, `Quantity`, `Unit`, `Days` |
  | inventory expired | `ItemNames` |

- [ ] **Step 6: Onboarding and admin.**

  | Sender | Facts |
  |---|---|
  | welcome | `OrganizationType = organization.Type.ToLowerInvariant()` |
  | new registration, resubmission | `Party = organization.Name`, `OrganizationType` (lowercased) |
  | verification rejected | `Note = reason`, when it isn't blank |
  | verification approved | null facts |

- [ ] **Step 7: New dispute.**
  - In `CreateDispute`, the pickup query gains `.Include(pr => pr.Items)`.
  - The send becomes `SendNewDisputeAlertToAdmins(dispute.Id, pickup.Id, dispute.Reason, initiator?.Name ?? "An NGO", PickupRequestSummary.ItemNames(pickup))`.
  - The sender's data gains `{ "requestId", pickupRequestId.ToString() }`, so `DeriveRelatedId` picks the request.
  - Its facts are `ItemNames`, `Party = initiatorName` and `Reason = reasonKey`.
  - Its English body uses `DisputeReasons.Label(reasonKey)`, as today.
- [ ] **Step 8: Dispute resolved.** `ResolveDispute` computes each recipient's outcome:

  | Recipient | `resolved_ngo` | `resolved_grocery` | `dismissed` |
  |---|---|---|---|
  | NGO (initiator) | `for_you` | `for_other` | `dismissed` |
  | Grocery | `for_other` | `for_you` | `dismissed` |

  - **The NGO's send** has party = `dispute.PickupRequest.Grocery?.Name ?? ""`.
  - **The grocery's send** has party = `dispute.Initiator?.Name ?? ""`.
  - **Both** take `PickupRequestSummary.ItemNames(dispute.PickupRequest)`.
  - **Facts:** `ItemNames`, `Party`, `Outcome`, and `Note = adminResolution` when it isn't blank.
  - **English text:** unchanged. The existing `reason` (the label) and `status` parameters keep building today's title and body. The three new trailing parameters only feed the facts.
- [ ] **Step 9: Commit.** Subject: `Send the facts each notification is written from`.

## App plumbing

### Task 3: Facts through the app's data layer

**Files:**
- Modify: `K/data/remote/dto/NotificationDto.kt`
- Create: `K/domain/model/NotificationFacts.kt`
- Modify: `K/domain/model/AppNotification.kt`
- Modify: `K/data/local/entity/NotificationEntity.kt`
- Create: `K/data/local/entity/NotificationFactsJson.kt`
- Modify: `K/data/local/database/ClearChainDatabase.kt` (`version = 13`)
- Modify: `K/data/local/dao/NotificationDao.kt`
- Modify: `K/domain/repository/NotificationRepository.kt`, `K/data/repository/NotificationRepositoryImpl.kt`

**Interfaces:**
- Produces:
  ```kotlin
  /** The facts a notification is written from; see the spec's fact table. */
  data class NotificationFacts(
      val itemNames: List<String> = emptyList(),
      val quantity: Double? = null,
      val unit: String? = null,
      val party: String? = null,
      val days: Int? = null,
      val organizationType: String? = null,
      val reason: String? = null,
      val outcome: String? = null,
      val note: String? = null,
      val cause: String? = null
  )

  @Serializable
  data class NotificationFactsDto(   // every field nullable: SignalR parses with Gson
      val itemNames: List<String>? = null, val quantity: Double? = null, val unit: String? = null,
      val party: String? = null, val days: Int? = null, val organizationType: String? = null,
      val reason: String? = null, val outcome: String? = null, val note: String? = null, val cause: String? = null
  )
  fun NotificationFactsDto.toDomain(): NotificationFacts
  fun NotificationFacts.toDto(): NotificationFactsDto

  // NotificationFactsJson.kt
  fun NotificationFactsDto.toJson(): String
  fun String?.toFactsDto(): NotificationFactsDto?   // null on null, blank or unreadable

  // NotificationRepository
  /** Marks the row an opened phone alert belongs to as read, here and on the server. */
  suspend fun markReadFromAlert(notificationId: String?, type: String, relatedId: String?)

  // NotificationDao
  @Query("SELECT id FROM notifications WHERE type = :type AND relatedId IS :relatedId AND isRead = 0 ORDER BY createdAt DESC LIMIT 1")
  suspend fun newestUnreadId(type: String, relatedId: String?): String?
  ```
  - `NotificationData.facts: NotificationFactsDto? = null`.
  - `AppNotification.facts: NotificationFacts? = null`.
  - `NotificationEntity.factsJson: String? = null`.
  - Tasks 4–6 use these.

- [ ] **Step 1: The DTO and the domain model.**
  - Add `NotificationFactsDto` beside `NotificationData`, and add `facts` to `NotificationData` after `relatedId`.
  - Add `NotificationFacts` with a KDoc.
  - `toDomain()` maps a null list to empty, drops blank names, and trims names.
  - Add `facts` to `AppNotification` after `relatedId`.
- [ ] **Step 2: JSON for Room.**
  - `NotificationFactsJson.kt` holds `private val FactsJson = Json { ignoreUnknownKeys = true }`, plus the two functions.
  - `toFactsDto()` uses `runCatching`.
- [ ] **Step 3: The entity and its mappings.**
  - Add `val factsJson: String? = null` after `relatedId`.
  - `toDomain()` sets `facts = factsJson.toFactsDto()?.toDomain()`.
  - `AppNotification.toEntity()` sets `factsJson = facts?.toDto()?.toJson()`.
  - `NotificationData.toEntity()` sets `factsJson = facts?.toJson()`.
  - Bump `ClearChainDatabase` to `version = 13`. Its KDoc or comment, if it lists versions, says why: notification facts.
- [ ] **Step 4: Marking an alert's row read.**
  - Add `newestUnreadId` to the DAO.
  - `markReadFromAlert` uses `notificationId` when it isn't null. Otherwise it uses `newestUnreadId(type, relatedId)`. With an id, it calls today's `markAsRead(id)`. With none, it does nothing.
- [ ] **Step 5: Commit.** Subject: `Carry notification facts through the app's data layer`.

### Task 4: One registry for every notification type

**Files:**
- Create: `K/presentation/notifications/NotificationKind.kt`
- Create: `K/presentation/notifications/NotificationText.kt`
- Modify: `K/presentation/components/Quantity.kt` (a `Context` overload)
- Modify: both strings files (the *Strings* table's `notif_title_*`, `notif_body_*`, `notif_org_*` and `notif_channel_*` rows)

**Interfaces:**
- Consumes: Task 3's `AppNotification.facts` and `NotificationFacts`.
- Produces:
  ```kotlin
  /** Every type the server sends, with its icon. Keys match PushNotificationService's "type" values. */
  enum class NotificationKind(val key: String, val icon: ImageVector) {
      REQUEST_CREATED("pickup_request_created", …), REQUEST_APPROVED("pickup_approved", …),
      REQUEST_READY("pickup_ready", …), REQUEST_COMPLETED("pickup_completed", …),
      REQUEST_REJECTED("pickup_rejected", …), REQUEST_CANCELLED("pickup_cancelled", …),
      REQUEST_AUTO_CANCELLED("pickup_request_auto_cancelled", …), INVENTORY_ADDED("inventory_added", …),
      NEW_LISTING("new_listing", …), LISTING_CREATED("listing_created", …),
      LISTING_EXPIRING("listing_expiring_soon", …), LISTING_EXPIRED("listing_expired", …),
      INVENTORY_EXPIRING("inventory_expiring_soon", …), INVENTORY_EXPIRED("inventory_expired", …),
      WELCOME("welcome", …), NEW_REGISTRATION("new_registration", …),
      RESUBMITTED("organization_resubmitted", …), VERIFIED("verification_approved", …),
      NOT_VERIFIED("verification_rejected", …), NEW_DISPUTE("new_dispute", …),
      DISPUTE_RESOLVED("dispute_resolved", …);
      companion object { fun of(type: String): NotificationKind? }
  }

  /** Where a notification opens, and how its button is named. */
  data class NotificationDestination(
      val route: String,
      /** Opens through navigateToTab rather than navigate. */
      val isTab: Boolean,
      @StringRes val clickLabel: Int,
      /** The %1$s of [clickLabel] (cd_open_tab), or null. */
      @StringRes val clickLabelArg: Int? = null
  )
  fun notificationDestination(type: String, relatedId: String?): NotificationDestination?

  data class NotificationText(val title: String, val body: String)
  /** The title and body in the app's language, or the stored text without emoji when the facts can't write it. */
  fun notificationText(context: Context, type: String, facts: NotificationFacts?, storedTitle: String, storedBody: String): NotificationText
  fun AppNotification.text(context: Context): NotificationText

  /** Leading emoji and the space after them, removed: "🆕 New Food Available!" → "New Food Available!". */
  fun stripLeadingEmoji(text: String): String

  // Quantity.kt
  /** [quantityText] outside composition, for text a service or a ViewModel builds. */
  fun quantityText(context: Context, quantity: Double, unit: String): String
  ```

- [ ] **Step 1: `NotificationKind`.** Use the icons from the spec's type table (`Icons.Default.*`, or `Icons.AutoMirrored.Filled.*` where the extended set has moved one). Where an icon is missing, pick the closest one that keeps the meaning. `of` matches `key` exactly.
- [ ] **Step 2: `notificationDestination`.** Follow the table's *Opens* column:

  | Types | Needs | Route | Click label |
  |---|---|---|---|
  | the seven `pickup_*` types, `new_dispute`, `dispute_resolved` | `relatedId` | `Screen.RequestDetail.createRoute(id)` | `cd_open_request_details` |
  | `new_listing`, `listing_created`, `listing_expiring_soon`, `listing_expired` | `relatedId` | `Screen.ListingDetail.createRoute(id)` | `cd_open_listing_details` |
  | `inventory_expiring_soon`, `inventory_expired` | `relatedId` | `Screen.InventoryDetail.createRoute(id)` | `cd_open_inventory_item` |
  | `inventory_added` | — | `Screen.Inventory.route`, a tab | `cd_open_tab` + `nav_inventory` |
  | `new_registration`, `organization_resubmitted` | — | `Screen.Verification.route`, a tab | `cd_open_tab` + `nav_verify` |
  | `verification_approved`, `verification_rejected` | — | `Screen.AccountDetail.route` | `cd_open_account_details` |
  | `welcome` | — | `Screen.Help.route` | `cd_open_tab` + `label_help_faq` |
  | anything else, or a needed `relatedId` that's null | — | null | — |

- [ ] **Step 3: `quantityText(context, …)`.**
  - It does today's logic with `context.resources.configuration.locales[0]` and `context.resources.getQuantityString`.
  - The composable `quantityText(Double, String)` reads `LocalConfiguration.current` (to recompose on a locale change) and returns `quantityText(LocalContext.current, quantity, unit)`.
  - The `Int` overload stays.
- [ ] **Step 4: `notificationText`.** Write the title and body from the spec's type table, using the *Strings* table's keys.
  - `{items}` is `facts.itemNames.joinToString(", ")`.
  - `{qty}` is `quantityText(context, quantity, unit ?: "")`.
  - A blank `{party}` falls back by whose name it is:

    | Types | The party is | Fallback |
    |---|---|---|
    | the NGO's request types (approved, ready, rejected, auto-cancelled), `new_listing` | a grocery | `label_grocery_party` |
    | the grocery's request types (created, completed, cancelled), `new_dispute` | an NGO | `label_ngo_party` |
    | `new_registration`, `organization_resubmitted` | either | by `organizationType` |
    | `dispute_resolved` with `for_other` | either side | the fallback text below |
  - `{type}` is `notif_org_grocery` or `notif_org_ngo`.
  - `{reason}` is `NgoDisputeReason.label(context, reason)`.
  - **Branches:**
    - `cause` picks `…_closed` or `…_no_answer`.
    - `outcome` picks `notif_body_report_for_you`, `…_for_other` or `…_dismissed`. A note adds `"\n" + notif_body_admin_note`.
    - `inventory_added` uses `notif_body_inventory_added_one` only when there's one name and a `quantity`.
    - `welcome` picks by `organizationType`.
    - `verification_rejected` picks by whether `note` is blank.
  - **The fallback** returns `NotificationText(stripLeadingEmoji(storedTitle), stripLeadingEmoji(storedBody))`. It applies when `facts` is null, the kind is unknown, or the type's wording needs names and `itemNames` is empty (for the expiring types, also when `days` is null). **(Review Focus 1)**
  - `AppNotification.text(context)` calls it with the row's fields.
- [ ] **Step 5: `stripLeadingEmoji`.** Drop leading code points whose type is `Character.OTHER_SYMBOL` or `SURROGATE`, along with variation selectors (U+FE0F) and zero-width joiners (U+200D). Then trim the start. Text with no emoji comes back unchanged.
- [ ] **Step 6: Strings.** Add the `notif_title_*`, `notif_body_*`, `notif_org_*` and `notif_channel_*` rows to both strings files.
- [ ] **Step 7: CLAUDE.md.**
  - Under *Contracts that span both apps*, add an entry. The notification `type` keys, set in `PushNotificationService`, and the fact names in `NotificationFacts` must match `NotificationKind` and `NotificationFactsDto` in the app. The `outcome` and `cause` values are fixed. An unknown type, or missing facts, shows the stored English text with emoji removed. Nothing checks that the two match.
  - In *Notifications have two paths*, add one sentence: each notification also carries facts, and the app writes its title and body from them (`notificationText`) for the inbox and the phone's alert.
- [ ] **Step 8: Commit.** Subject: `Write notifications in the app's language from their facts`.

### Task 5: Phone alerts through the registry

**Files:**
- Modify: `K/data/remote/firebase/FCMService.kt`
- Create: `K/presentation/navigation/PendingAlertRoute.kt`
- Modify: `K/MainActivity.kt` (`handleNotificationIntent`, `onNewIntent`, an injected `NotificationRepository`)
- Modify: `K/presentation/splash/SplashScreen.kt` (the deep-link block)
- Modify: `K/presentation/navigation/NavGraph.kt` (a collector for routes posted while running)

**Interfaces:**
- Consumes: Task 3's `toFactsDto()`, `toJson()`, `toDomain()`, `NotificationRepository.sync()` and `markReadFromAlert`. Task 4's `notificationText` and `notificationDestination`.
- Produces:
  ```kotlin
  /** The destination a tapped phone alert asked for, until Splash or the running NavGraph takes it. */
  object PendingAlertRoute {
      val route: StateFlow<NotificationDestination?>
      fun post(destination: NotificationDestination)
      /** Returns the pending destination and clears it. */
      fun take(): NotificationDestination?
  }
  ```

- [ ] **Step 1: `FCMService.onMessageReceived`.**
  - Read `type`, `relatedId(data)` and `data["facts"].toFactsDto()`.
  - Write the text with `notificationText(applicationContext, type, factsDto?.toDomain(), data["title"] ?: "", data["body"] ?: "")`.
  - **With `data["notificationId"]`:** insert the row as today, plus `factsJson = data["facts"]`, keeping the server's English `title` and `body` in the row.
  - **Without it:** call `notificationRepository.sync()` instead of inserting. Inject `NotificationRepository`, and drop the `messageId` and `UUID` fallback. **(Review Focus 2)**
  - Show the alert with the written title and body, under today's `allowsNotification` rule.
- [ ] **Step 2: The channel and the tap intent.**
  - The channel's name and description come from `getString(R.string.notif_channel_name)` and `…_description`. They are re-created on each alert, as today.
  - The intent keeps today's extras and adds `relatedId`. `notificationId` and `type` are already in `data`.
  - `CHANNEL_NAME` goes.
- [ ] **Step 3: `PendingAlertRoute`.** A `MutableStateFlow` behind `route`, with KDoc.
- [ ] **Step 4: `MainActivity`.**
  - `handleNotificationIntent` reads `type`, `relatedId` and `notificationId`. When `type` is present, it launches `notificationRepository.markReadFromAlert(notificationId, type, relatedId)` in `lifecycleScope`. When `notificationDestination(type, relatedId)` isn't null and the type isn't `verification_*`, it posts that destination.
  - The `deeplink` SharedPreferences writes go.
  - `onNewIntent` keeps its `verification_*` recreate.
- [ ] **Step 5: Splash.**
  - The `pending_screen` / `pending_request_id` block goes.
  - After the gates send a signed-in, verified user to the role's dashboard (the existing `destination` navigate), `PendingAlertRoute.take()?.let { … }` opens it on top: `navController.navigateToTab(it.route)` when `isTab`, otherwise `navController.navigate(it.route)`.
  - On every other branch (logged out, the verification gate, onboarding), call `PendingAlertRoute.take()` and drop the result. **(Review Focus 3)**
- [ ] **Step 6: NavGraph while running.**
  - Add a `LaunchedEffect(navController)` that collects `PendingAlertRoute.route.filterNotNull()`.
  - It acts only when `navController.currentDestination?.route` is none of Splash, Login, Register, ForgotPassword, EmailVerification, Onboarding or PendingReview. It then calls `take()` and navigates the same way Splash does.
  - On those routes it leaves the value for Splash, or for the dashboard the user reaches next.
- [ ] **Step 7: Commit.** Subject: `Write phone alerts in the app's language and open what they're about`.

## Screens

### Task 6: The notification inbox

**Files:**
- Modify: `K/presentation/notifications/NotificationInboxScreen.kt`
- Modify: `K/presentation/notifications/NotificationInboxViewModel.kt`, `NotificationInboxState.kt`
- Modify: `K/presentation/navigation/NavGraph.kt` (the inbox destination)
- Modify: `K/ui/theme/Dimens.kt`
- Modify: both strings files, `TODO.md` and `CLAUDE.md`

**Interfaces:**
- Consumes: Task 4's `AppNotification.text(context)`, `NotificationKind.of(type)?.icon` and `notificationDestination`.
- Produces:
  - `NotificationInboxScreen(onNavigateBack: () -> Unit, onOpen: (NotificationDestination) -> Unit, viewModel: …)` replaces `onNavigateToDetail`.
  - `UnreadDotSize`.

- [ ] **Step 1: State and ViewModel.**
  - `NotificationInboxState` gains three fields: `isSyncing: Boolean = true` (the start-up sync), `isRefreshing: Boolean = false` (a pull) and `syncFailed: Boolean = false`.
  - Init runs a private `syncQuietly()`. It clears `isSyncing` when done, and sets `syncFailed` on failure.
  - `refresh()` sets `isRefreshing` while it runs. On failure it sends `UiEvent.ShowSnackbar(context.getString(R.string.error_refresh_notifications))`, and on success it clears `syncFailed`.
  - `markAsRead`, `markAllAsRead` and `clearAll` stay.
- [ ] **Step 2: `UnreadDotSize`.** Add `val UnreadDotSize = 8.dp` to `Dimens.kt` under *Dashboards*, with the KDoc "The unread dot on an inbox row; no design-system token yet."
- [ ] **Step 3: The title row and Clear all.**
  - The `ScreenTitleRow` "Notifications" takes `actions`: `ClearChainActionIconButton(Icons.Default.DoneAll, stringResource(R.string.mark_all_read))` while `unreadCount > 0`.
  - It also takes `ClearChainActionIconButton(Icons.Default.DeleteSweep, stringResource(R.string.cd_clear_notifications), tint = colorScheme.error)` while the list isn't empty. This opens a `rememberSaveable` confirm.
  - The confirm is a `ConfirmDialog(isDestructive = true, icon = Icons.Default.DeleteSweep)`, with:
    - title: `pluralStringResource(R.plurals.title_clear_notifications, n, n)`
    - message: `msg_clear_notifications`
    - confirm label: `action_clear_all_notifications`
    - on confirm: `clearAll()`, then close
  - The `FlowRow` of outlined buttons goes. At font scale 2.0 in Vietnamese, the title wraps and both buttons stay in the row. **(Review Focus 5)**
- [ ] **Step 4: The list area.**
  - `ListArea(state = …, isRefreshing = state.isRefreshing, onRefresh = viewModel::refresh)` picks its state in this order:
    1. `Content` when rows exist.
    2. `Loading` while `isSyncing`.
    3. `Error(stringResource(R.string.error_load_notifications), null, onRetry = viewModel::refresh)` when `syncFailed`.
    4. Otherwise `Empty(Icons.Default.Notifications, no_notifications, the retention plural)`.
  - The collector uses `launchSnackbar`.
- [ ] **Step 5: Days.**
  - Group the rows by `LocalDate` of `createdAt.toLongOrNull()` (`Instant.ofEpochMilli(…).atZone(ZoneId.systemDefault())`), keeping Room's order. Treat an unparseable `createdAt` as today.
  - Each day is a `LazyColumn` item:
    - **The heading:** `notif_day_today`, `notif_day_yesterday`, or `DateTimeUtils.formatDate(localDate.toString())`. It is `labelSmall` bold in `onSurfaceVariant`, with `semantics { heading() }`.
    - **The card:** a `Surface(shape = ActionCardShape, shadowElevation = SectionElevation)` holding the day's rows, with `MenuRowDivider()` between them.
  - Content padding is `ScreenPadding`, and the gap between items is `ListGap`.
- [ ] **Step 6: The row.**
  - It is laid out like `ActivityRow` (`K/presentation/components/ActivityRow.kt`): the disc, then a column.
  - **The column:** the title in `bodyMedium` (`FontWeight.Bold` while unread, `Medium` otherwise), followed by an unread dot of `UnreadDotSize` in primary. Then the body in `bodySmall` and `onSurfaceVariant`, with no `maxLines`. Then `DateTimeUtils.getTimeAgo(context, Instant.ofEpochMilli(ms).toString())` in `bodySmall`.
  - **An unread row** has a background of primary at `Alpha.TileTint`, edge to edge inside the card.
  - **Padding:** `CardPadding` horizontally and `ListGap` vertically, at least `MinTouchTarget` tall.
  - **With a destination:**
    - `clickable(role = Role.Button, onClickLabel = label)`. The label is `stringResource(clickLabel)`, or `stringResource(clickLabel, stringResource(clickLabelArg))`.
    - On click, it calls `markAsRead(id)`, then `onOpen(destination)`.
    - `semantics(mergeDescendants = true)`, with `stateDescription = stringResource(R.string.cd_unread)` while unread.
  - **Without a destination:** merged semantics only. **(Review Focus 1, 4)**
- [ ] **Step 7: The retention line.** It is the last item, centred `bodySmall` in `onSurfaceVariant`: `pluralStringResource(R.plurals.notif_retention_line, days, days)`.
- [ ] **Step 8: NavGraph.** The inbox destination passes `onOpen = { d -> if (d.isTab) navController.navigateToTab(d.route) else navController.navigate(d.route) }`. The old string-matching `when` goes.
- [ ] **Step 9: Literals and leftovers.**
  - The `14.dp`, `40.dp`, `10.dp`, `0.15f`, `SimpleDateFormat`, `formatTime` and `notificationIcon` go.
  - The strings to add are `notif_day_*`, `cd_unread`, `title_clear_notifications`, `msg_clear_notifications`, `action_clear_all_notifications`, `notif_retention_line`, `error_load_notifications` and `error_refresh_notifications`.
- [ ] **Step 10: TODO.md and CLAUDE.md.**
  - Remove `NotificationInboxScreen` from *Snackbars hold up the next event on other screens*. If the *Shared* line is left with only `AnalyticsScreen`, keep it as that one.
  - In CLAUDE.md, under *Shell pieces*, add a bullet **Inbox**: rows are grouped by day and written by `notificationText`, unread rows are tinted with a dot and read as "Unread", and each row opens `notificationDestination`, so Clear all asks first.
- [ ] **Step 11: Commit.** Subject: `Group the inbox by day and open what each notification is about`.

### Task 7: Settings

**Files:**
- Modify: `K/presentation/settings/SettingsScreen.kt`
- Modify: both strings files and `CLAUDE.md`

**Interfaces:**
- Consumes: `MenuRow`, `MenuRowDivider`, `MenuRowTrailingIcon`, `DashboardSection`, `ConfirmDialog`, `RadioOptionRow`, and `FCMService.CHANNEL_ID`.
- Produces: nothing other tasks use.

- [ ] **Step 1: General.**
  - `SettingsDropdownRow` goes. Theme and Language are `MenuRow(icon, title, subtitle = current label, onClick = { open its dialog })`, with no trailing icon.
  - Which dialog is open is a `rememberSaveable` value.
- [ ] **Step 2: The choice dialog.** Add a private `SettingsChoiceDialog(title: String, options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit, onDismiss: () -> Unit)`:
  - It is a `ConfirmDialog(title = title, showConfirmButton = false, onDismiss = onDismiss)`.
  - Its `content` is a `Column(Modifier.selectableGroup())` of `RadioOptionRow`s.
  - Selecting an option calls `onSelect` when it differs, then `onDismiss`. A haptic tick fires on a change, as today.
  - Language keeps today's recreate through `languageApplied`.
- [ ] **Step 3: Phone alerts.**
  - The `DashboardSection(title = notifications_settings)` starts with the note `settings_phone_alerts_note` in `bodySmall` and `onSurfaceVariant`.
  - The rows follow the spec's switch table, using `notif_*` titles and the `*_subtitle` keys by role.
- [ ] **Step 4: The switch row.**
  - `SettingsSwitchRow(icon, title, subtitle, checked, onCheckedChange)` becomes `MenuRow(modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = { tick; onCheckedChange(it) }), …, trailing = { Switch(checked = checked, onCheckedChange = null) })`.
  - The `scale(0.8f)` goes.
- [ ] **Step 5: The blocked warning.**
  - `var blocked by remember { mutableStateOf(false) }`, set in `LifecycleEventEffect(Lifecycle.Event.ON_RESUME)` to `!NotificationManagerCompat.from(context).areNotificationsEnabled() || context.getSystemService(NotificationManager::class.java).getNotificationChannel(FCMService.CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE`.
  - When `blocked`, the section's first row is a `Surface(color = errorContainer, shape = ThumbnailShape)`. It holds a `Row` with:
    - `Icons.Default.NotificationsOff` in `error`, at `TitleIconSize`
    - `settings_alerts_blocked` in `bodyMedium`, `onErrorContainer`, wrapping, with `weight(1f)`
    - a `TextButton` `action_turn_on`, in `error`, whose semantics name it `cd_turn_on_alerts`
  - The button opens `Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)`. If that throws `ActivityNotFoundException`, it shows the existing `linkError` snackbar.
  - Padding is `CardPadding` and `ListGap`. **(Review Focus 5)**
- [ ] **Step 6: About and the version.**
  - The Version `MenuRow` and its divider go.
  - After the About section comes an item: `Text(stringResource(R.string.app_version, BuildConfig.VERSION_NAME))`, centred `bodySmall` in `onSurfaceVariant`, full width.
  - The trailing `Spacer(16.dp)` goes, and the list's gap is `ListGap`.
- [ ] **Step 7: Strings.**
  - Reword `notifications_settings`, `notif_new_listing`, `notif_request_update` and `notif_admin_dispute`.
  - Add `settings_phone_alerts_note`, `settings_alerts_blocked`, `action_turn_on`, `cd_turn_on_alerts` and the seven `*_subtitle` keys.
- [ ] **Step 8: CLAUDE.md.** Under *Menus*, add one sentence: Settings' Theme and Language show their value as the subtitle and open a radio dialog (no chevron), and a switch row is one `toggleable(role = Role.Switch)` whose `Switch` takes no click of its own.
- [ ] **Step 9: Commit.** Subject: `Choose theme and language in a dialog, and say what the alert switches do`.

### Task 8: Help and FAQ

**Files:**
- Modify: `K/presentation/help/HelpScreen.kt`
- Create: `K/presentation/help/HelpViewModel.kt`
- Create: `K/presentation/help/FaqContent.kt`
- Modify: `K/util/ContactIntents.kt` (`sendEmail` returns `Boolean`)
- Modify: `K/presentation/pendingreview/PendingReviewScreen.kt` (its link's label)
- Modify: both strings files and `CLAUDE.md`

**Interfaces:**
- Consumes: `DashboardSection`, `MenuRowDivider`, `ClearChainCard`, `GetCurrentUserUseCase`, `OrganizationType`.
- Produces:
  ```kotlin
  /** One question and its answer. */
  data class FaqItem(@StringRes val question: Int, @StringRes val answer: Int)
  /** A titled group of questions. */
  data class FaqGroup(@StringRes val title: Int, val items: List<FaqItem>)
  /** The reader's role's groups, then "Your account"; only "Your account" when the role is null. */
  fun faqGroupsFor(role: OrganizationType?): List<FaqGroup>

  @HiltViewModel
  class HelpViewModel @Inject constructor(getCurrentUserUseCase: GetCurrentUserUseCase) : ViewModel() {
      /** The reader's role, or null until it's read or when it can't be. */
      val role: StateFlow<OrganizationType?>
  }

  fun sendEmail(context: Context, email: String, subject: String? = null): Boolean   // true when an app opened
  ```

- [ ] **Step 1: The FAQ strings.**
  - Add the group titles from the *Strings* table.
  - Add one `…_q` and one `…_a` key per question in the spec's *The questions*, English verbatim from the spec:
    - `faq_grocery_post`, `faq_grocery_edit`, `faq_grocery_expiry`, `faq_grocery_requests`, `faq_grocery_no_answer`, `faq_grocery_messages`, `faq_grocery_report`
    - `faq_ngo_find`, `faq_ngo_save`, `faq_ngo_request`, `faq_ngo_after`, `faq_ngo_cancel`, `faq_ngo_confirm`, `faq_ngo_report`, `faq_ngo_inventory`, `faq_ngo_distribute`, `faq_ngo_qr`
    - `faq_admin_verify`, `faq_admin_batch`, `faq_admin_disputes_where`, `faq_admin_disputes_resolve`
    - `faq_account_verification`, `faq_account_alerts`, `faq_account_language`, `faq_account_details`, `faq_account_password`, `faq_account_delete`
  - The Vietnamese is written from the spec's glossary, keeping the English meaning and the app's own button names.
- [ ] **Step 2: `FaqContent.kt`.**
  - `faqGroupsFor` returns the role's groups in the spec's order:

    | Role | Groups |
    |---|---|
    | Grocery | Your listings (post, edit, expiry); Requests (requests, no answer, messages, report) |
    | NGO | Finding food (find, save, request); Pickups (after, cancel, confirm, report); Inventory (inventory, distribute, QR) |
    | Admin | Verifying organizations (verify, batch); Disputes (where, resolve) |

  - "Your account" follows for every role. It holds verification and details for groceries and NGOs only, and alerts, language, password and delete for all.
  - A pending reader gets the same list.
- [ ] **Step 3: `HelpViewModel`.** `role` is the first `getCurrentUserUseCase()` value's `type`, or null on error, through a `MutableStateFlow`.
- [ ] **Step 4: The folding row.**
  - Add a private `FaqRow(item: FaqItem, expanded: Boolean, onToggle: () -> Unit)`.
  - It is a `Column`, full width, at least `MinTouchTarget` tall, with `clickable(role = Role.Button, onClickLabel = cd_show_answer / cd_hide_answer)` and `semantics { stateDescription = state_expanded / state_collapsed }`.
  - **The top line:** a `Row` holding the question in `titleSmall` SemiBold with `weight(1f)`, and `Icons.Default.ExpandMore` in `onSurfaceVariant` at `Alpha.Chevron`, rotated by `animateFloatAsState(if (expanded) 180f else 0f)`.
  - **While expanded,** the answer follows in `bodySmall` and `onSurfaceVariant`.
  - **Padding:** `ListGap` vertically and `LabelGap` between the lines, with `animateContentSize()`. At font scale 2.0 in Vietnamese, the question wraps beside the chevron and nothing clips. **(Review Focus 5)**
  - The open questions are a `rememberSaveable` set of question ids (`Int`s), so any number can be open.
- [ ] **Step 5: The screen.**
  - A `LazyColumn` with `ScreenPadding` and a `ListGap` gap holds:
    1. `ScreenTitleRow(stringResource(R.string.label_help_faq), onBack)`
    2. one `DashboardSection(title = stringResource(group.title))` per group, with its `FaqRow`s separated by `MenuRowDivider()`
    3. the support card
  - `HelpScreen` takes `viewModel: HelpViewModel = hiltViewModel()`, and the NavGraph call doesn't change.
- [ ] **Step 6: The support card.**
  - `ClearChainCard(onClick = …, containerColor = primaryContainer, contentColor = onPrimaryContainer)`, with semantics `contentDescription = cd_email_support`.
  - It holds a `Row` with `CardPadding` and a `CardPadding` gap:
    - `Icons.Outlined.MailOutline`
    - a `Column(weight(1f))` of `help_still_need` (`titleSmall` SemiBold) and `stringResource(R.string.help_email_line, supportEmail)` (`bodySmall`)
    - `Icons.AutoMirrored.Filled.OpenInNew` at `Alpha.Chevron`
  - On click it calls `sendEmail(context, supportEmail, stringResource(R.string.help_email_subject))`. If that returns `false`, it shows `error_no_email_app` in a `ClearChainSnackbarHost`.
  - `sendEmail` returns `runCatching { … }.isSuccess`, and its other callers ignore the result.
- [ ] **Step 7: One name for Help.**
  - `label_help_faq` is reworded to "Help and FAQ".
  - `PendingReviewScreen` uses `R.string.label_help_faq`.
  - `help` is deleted from both files once nothing uses it.
  - The hard-coded `FAQS`, `FaqCard` and the support text go, along with the `12.dp`, `0.8f`, `0.6f`, `16.dp` and `18.sp` literals.
- [ ] **Step 8: CLAUDE.md.** Under *Shell pieces*, add a bullet **Help**: `faqGroupsFor(role)` gives the reader's groups plus "Your account". Each question is a folding row read as collapsed or expanded. Answers name the app's real buttons, so a renamed button means a reworded answer in both strings files.
- [ ] **Step 9: Commit.** Subject: `Answer each role's questions in Help, in both languages`.

## After merging

- In `D:\ClearChain-screens\before\README.md`:
  - **Finding 2:** say the FAQ is translated and the inbox and phone alerts are written in the app's language.
  - **Finding 18:** say the inbox's dates are fixed.
  - Give the commits, as earlier entries do. Only Verify's "… selected" count and the Stats chart's short dates remain.

## Strings

These are every key this plan adds or rewords, except the FAQ's questions and answers (Task 8, Step 1). Plurals list `one` / `other` in English; Vietnamese has only `other`.

| Key | English | Vietnamese |
|---|---|---|
| `notif_title_request_new` | New request | Yêu cầu mới |
| `notif_title_request_approved` | Request approved | Yêu cầu đã được chấp nhận |
| `notif_title_request_ready` | Ready to pick up | Sẵn sàng để lấy |
| `notif_title_request_picked_up` | Picked up | Đã lấy hàng |
| `notif_title_request_rejected` | Request rejected | Yêu cầu bị từ chối |
| `notif_title_request_cancelled` | Request cancelled | Yêu cầu đã bị hủy |
| `notif_title_inventory_added` | Added to inventory | Đã thêm vào kho hàng |
| `notif_title_new_food` | New food | Thực phẩm mới |
| `notif_title_listing_posted` | Listing posted | Đã đăng niêm yết |
| `notif_title_listing_expiring` | Listing expiring soon | Niêm yết sắp hết hạn |
| `notif_title_listing_expired` | Listing expired | Niêm yết đã hết hạn |
| `notif_title_food_expiring` | Food expiring soon | Thực phẩm sắp hết hạn |
| `notif_title_food_expired` | Food expired | Thực phẩm đã hết hạn |
| `notif_title_welcome` | Welcome to ClearChain | Chào mừng đến với ClearChain |
| `notif_title_new_registration` | New organization to verify | Tổ chức mới cần xác minh |
| `notif_title_resubmitted` | Details sent again | Thông tin đã được gửi lại |
| `notif_title_verified` | Organization verified | Tổ chức đã được xác minh |
| `notif_title_not_verified` | Verification not approved | Xác minh chưa được duyệt |
| `notif_title_new_dispute` | New dispute | Tranh chấp mới |
| `notif_title_report_closed` | Report closed | Báo cáo đã được xử lý |
| `notif_body_request_new` | %1$s requested %2$s. | %1$s đã yêu cầu %2$s. |
| `notif_body_request_approved` | %1$s approved your request for %2$s. | %1$s đã chấp nhận yêu cầu %2$s của bạn. |
| `notif_body_request_ready` | %1$s has your food ready: %2$s. | %1$s đã chuẩn bị xong thực phẩm cho bạn: %2$s. |
| `notif_body_request_picked_up` | %1$s picked up %2$s. | %1$s đã lấy %2$s. |
| `notif_body_request_rejected` | %1$s rejected your request for %2$s. | %1$s đã từ chối yêu cầu %2$s của bạn. |
| `notif_body_request_rejected_closed` | %1$s closed its account, so your request for %2$s was cancelled. | %1$s đã đóng tài khoản nên yêu cầu %2$s của bạn đã bị hủy. |
| `notif_body_request_cancelled` | %1$s cancelled its request for %2$s. | %1$s đã hủy yêu cầu %2$s. |
| `notif_body_request_cancelled_closed` | %1$s closed its account, so its request for %2$s was cancelled. | %1$s đã đóng tài khoản nên yêu cầu %2$s đã bị hủy. |
| `notif_body_request_cancelled_no_answer` | %1$s\'s request for %2$s was cancelled because it wasn\'t answered before the pickup date. | Yêu cầu %2$s của %1$s đã bị hủy vì không được trả lời trước ngày lấy hàng. |
| `notif_body_request_auto_cancelled` | %1$s didn\'t answer before the pickup date, so your request for %2$s was cancelled. | %1$s không trả lời trước ngày lấy hàng nên yêu cầu %2$s của bạn đã bị hủy. |
| `notif_body_inventory_added_one` | %1$s of %2$s added to your inventory. | Đã thêm %1$s %2$s vào kho hàng. |
| `notif_body_inventory_added` | %1$s added to your inventory. | Đã thêm %1$s vào kho hàng. |
| `notif_body_new_food` | %1$s posted %2$s of %3$s. | %1$s vừa đăng %2$s %3$s. |
| `notif_body_listing_posted` | %1$s of %2$s is now offered to NGOs. | %1$s %2$s đã được mở cho các tổ chức. |
| `notif_body_listing_expiring` (plurals) | %2$s expires in %1$d day. / %2$s expires in %1$d days. | %2$s sẽ hết hạn sau %1$d ngày. |
| `notif_body_listing_expired` | %1$s has expired and is no longer offered. | %1$s đã hết hạn và không còn được mở. |
| `notif_body_food_expiring` (plurals) | %2$s of %3$s expires in %1$d day. / %2$s of %3$s expires in %1$d days. | %2$s %3$s sẽ hết hạn sau %1$d ngày. |
| `notif_body_food_expired` | %1$s in your inventory has expired. | %1$s trong kho hàng đã hết hạn. |
| `notif_body_welcome_grocery` | Once you\'re verified, you can post surplus food from Add. | Sau khi được xác minh, bạn có thể đăng thực phẩm dư thừa từ mục Thêm. |
| `notif_body_welcome_ngo` | Once you\'re verified, you can request food from Browse. | Sau khi được xác minh, bạn có thể yêu cầu thực phẩm từ mục Duyệt. |
| `notif_body_new_registration` | %1$s (%2$s) is waiting to be verified. | %1$s (%2$s) đang chờ xác minh. |
| `notif_body_resubmitted` | %1$s (%2$s) updated its details and is waiting for review. | %1$s (%2$s) đã cập nhật thông tin và đang chờ xem xét. |
| `notif_body_verified` | Your account is fully active. | Tài khoản của bạn đã hoạt động đầy đủ. |
| `notif_body_not_verified_reason` | Reason: %1$s. Update your details and send them again. | Lý do: %1$s. Hãy cập nhật thông tin và gửi lại. |
| `notif_body_not_verified` | Update your details and send them again. | Hãy cập nhật thông tin và gửi lại. |
| `notif_body_new_dispute` | %1$s reported a problem with %2$s: %3$s. | %1$s đã báo cáo sự cố với %2$s: %3$s. |
| `notif_body_report_for_you` | An admin decided the report about %1$s in your favour. | Quản trị viên đã giải quyết báo cáo về %1$s theo hướng có lợi cho bạn. |
| `notif_body_report_for_other` | An admin decided the report about %1$s in %2$s\'s favour. | Quản trị viên đã giải quyết báo cáo về %1$s theo hướng có lợi cho %2$s. |
| `notif_body_report_dismissed` | An admin dismissed the report about %1$s. | Quản trị viên đã bác bỏ báo cáo về %1$s. |
| `notif_body_admin_note` | Admin\'s note: %1$s | Ghi chú của quản trị viên: %1$s |
| `notif_org_grocery` | grocery store | cửa hàng thực phẩm |
| `notif_org_ngo` | NGO | tổ chức từ thiện |
| `notif_channel_name` | ClearChain | ClearChain |
| `notif_channel_description` | Requests, listings, inventory and account updates | Cập nhật về yêu cầu, niêm yết, kho hàng và tài khoản |
| `notif_day_today` | Today | Hôm nay |
| `notif_day_yesterday` | Yesterday | Hôm qua |
| `cd_unread` | Unread | Chưa đọc |
| `title_clear_notifications` (plurals) | Clear all %d notification? / Clear all %d notifications? | Xóa tất cả %d thông báo? |
| `msg_clear_notifications` | This can\'t be undone. | Thao tác này không thể hoàn tác. |
| `action_clear_all_notifications` | Clear all | Xóa tất cả |
| `notif_retention_line` (plurals) | Notifications are kept for %d day. / Notifications are kept for %d days. | Thông báo được giữ trong %d ngày. |
| `error_load_notifications` | Couldn\'t load notifications | Không tải được thông báo |
| `error_refresh_notifications` | Couldn\'t refresh notifications | Không làm mới được thông báo |
| `notifications_settings` (reworded) | Phone alerts | Thông báo trên điện thoại |
| `settings_phone_alerts_note` | These only silence your phone. Every notification still appears in Notifications. | Mục này chỉ tắt thông báo trên điện thoại. Mọi thông báo vẫn có trong mục Thông báo. |
| `settings_alerts_blocked` | Your phone is blocking ClearChain\'s notifications | Điện thoại đang chặn thông báo của ClearChain |
| `action_turn_on` | Turn on | Bật |
| `cd_turn_on_alerts` | Turn on notifications for ClearChain | Bật thông báo cho ClearChain |
| `notif_new_listing` (reworded) | New food | Thực phẩm mới |
| `notif_new_listing_subtitle` | When a store posts a listing | Khi một cửa hàng đăng niêm yết |
| `notif_request_update` (reworded) | Requests | Yêu cầu |
| `notif_request_update_subtitle_ngo` | Approved, ready, rejected or cancelled, and report outcomes | Được chấp nhận, sẵn sàng, bị từ chối hoặc bị hủy, và kết quả báo cáo |
| `notif_request_update_subtitle_grocery` | New requests, pickups, cancellations and report outcomes | Yêu cầu mới, lượt lấy hàng, yêu cầu bị hủy và kết quả báo cáo |
| `notif_expiry_subtitle_ngo` | Food in your inventory about to expire, or expired | Thực phẩm trong kho hàng sắp hết hạn hoặc đã hết hạn |
| `notif_expiry_subtitle_grocery` | Listings about to expire, or expired | Niêm yết sắp hết hạn hoặc đã hết hạn |
| `notif_admin_registration_subtitle` | Organizations waiting to be verified, new or resubmitted | Tổ chức đang chờ xác minh, mới đăng ký hoặc gửi lại |
| `notif_admin_dispute` (reworded) | New disputes | Tranh chấp mới |
| `notif_admin_dispute_subtitle` | When an NGO reports a pickup | Khi một tổ chức báo cáo một lần lấy hàng |
| `label_help_faq` (reworded) | Help and FAQ | Trợ giúp và câu hỏi thường gặp |
| `faq_group_listings` | Your listings | Niêm yết của bạn |
| `faq_group_requests` | Requests | Yêu cầu |
| `faq_group_finding_food` | Finding food | Tìm thực phẩm |
| `faq_group_pickups` | Pickups | Lấy hàng |
| `faq_group_inventory` | Inventory | Kho hàng |
| `faq_group_verifying` | Verifying organizations | Xác minh tổ chức |
| `faq_group_disputes` | Disputes | Tranh chấp |
| `faq_group_account` | Your account | Tài khoản của bạn |
| `cd_show_answer` | Show answer | Hiện câu trả lời |
| `cd_hide_answer` | Hide answer | Ẩn câu trả lời |
| `state_expanded` | Expanded | Đã mở |
| `state_collapsed` | Collapsed | Đã thu gọn |
| `help_still_need` | Still need help? | Vẫn cần trợ giúp? |
| `help_email_line` | Email %1$s | Gửi email tới %1$s |
| `cd_email_support` | Email ClearChain support | Gửi email cho bộ phận hỗ trợ ClearChain |
| `help_email_subject` | ClearChain help | Trợ giúp ClearChain |
| `support_email` (`translatable="false"`, English file only) | support@clearchain.app | — |
| `error_no_email_app` | No email app to open | Không có ứng dụng email để mở |
