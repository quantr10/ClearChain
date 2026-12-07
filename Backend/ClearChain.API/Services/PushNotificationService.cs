using ClearChain.API.DTOs.Admin;
using ClearChain.API.DTOs.Disputes;
using ClearChain.API.DTOs.Inventory;
using ClearChain.API.DTOs.Listings;
using ClearChain.API.DTOs.Notifications;
using ClearChain.API.DTOs.PickupRequests;
using ClearChain.API.Hubs;
using ClearChain.Infrastructure.Data;
using FirebaseAdmin;
using FirebaseAdmin.Messaging;
using Google.Apis.Auth.OAuth2;
using Microsoft.AspNetCore.SignalR;
using Microsoft.EntityFrameworkCore;
// FirebaseAdmin.Messaging also defines a Notification; alias the entity so the two never blur.
using NotificationRow = ClearChain.Domain.Entities.Notification;

namespace ClearChain.API.Services;

/// <summary>
/// Every user-facing notification goes through <see cref="SendNotificationAsync"/>, which persists
/// an inbox row, broadcasts it over SignalR and pushes it to the user's devices.
///
/// The three legs fail independently on purpose: a device with a stale FCM token, or a client
/// that isn't connected, must not stop the notification from being recorded. The inbox row is
/// what the app reads on next launch, so it is written first and its id travels with the push
/// and the broadcast to let the client dedupe the same notification arriving twice.
/// </summary>
public class PushNotificationService : IPushNotificationService
{
    /// <summary>FCM rejects multicasts larger than this.</summary>
    private const int _multicastBatchSize = 500;

    private readonly ApplicationDbContext _context;
    private readonly IHubContext<NotificationHub> _hubContext;
    private readonly ILogger<PushNotificationService> _logger;

    private static readonly object _initLock = new();
    private static bool _firebaseInitialized;

    public PushNotificationService(
        ApplicationDbContext context,
        IHubContext<NotificationHub> hubContext,
        ILogger<PushNotificationService> logger)
    {
        _context = context;
        _hubContext = hubContext;
        _logger = logger;

        InitializeFirebase();
    }

    private void InitializeFirebase()
    {
        if (_firebaseInitialized) return;

        lock (_initLock)
        {
            if (_firebaseInitialized) return;

            try
            {
                // An app created by an earlier instance still counts as initialized. Setting the
                // flag only when this instance creates it would leave every later instance
                // silently skipping every push.
                if (FirebaseApp.DefaultInstance != null)
                {
                    _firebaseInitialized = true;
                    return;
                }

                var credentialPath = Path.Combine(Directory.GetCurrentDirectory(), "firebase-adminsdk.json");

                if (!File.Exists(credentialPath))
                {
                    _logger.LogWarning("⚠️ firebase-adminsdk.json not found. Push delivery disabled — " +
                                       "notifications are still recorded and delivered over SignalR.");
                    return;
                }

                FirebaseApp.Create(new AppOptions
                {
                    Credential = GoogleCredential.FromFile(credentialPath)
                });

                _firebaseInitialized = true;
                _logger.LogInformation("✅ Firebase Admin SDK initialized successfully");
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "❌ Failed to initialize Firebase Admin SDK");
            }
        }
    }

    // ── Pickup request notifications ─────────────────────────────────────────

    public Task SendPickupRequestCreatedNotification(Guid groceryId, PickupRequestData request) =>
        SendNotificationAsync(
            groceryId,
            "📝 New Pickup Request",
            $"{request.NgoName} requested {request.RequestedQuantity} of {request.ListingTitle}",
            new Dictionary<string, string>
            {
                { "type", "pickup_request_created" },
                { "requestId", request.Id },
                { "screen", "grocery_requests" }
            }, RequestFacts(request, request.NgoName));

    public Task SendPickupApprovedNotification(Guid userId, PickupRequestData request) =>
        SendNotificationAsync(
            userId,
            "🎉 Pickup Request Approved!",
            $"Your request for {request.ListingTitle} has been approved by {request.GroceryName}",
            new Dictionary<string, string>
            {
                { "type", "pickup_approved" },
                { "requestId", request.Id },
                { "screen", "my_requests" }
            }, RequestFacts(request, request.GroceryName));

    public Task SendPickupReadyNotification(Guid userId, PickupRequestData request) =>
        SendNotificationAsync(
            userId,
            "✅ Food Ready!",
            $"{request.ListingTitle} is ready at {request.GroceryName}",
            new Dictionary<string, string>
            {
                { "type", "pickup_ready" },
                { "requestId", request.Id },
                { "screen", "my_requests" }
            }, RequestFacts(request, request.GroceryName));

    public Task SendPickupCompletedNotification(Guid userId, PickupRequestData request) =>
        SendNotificationAsync(
            userId,
            "🎊 Pickup Completed!",
            $"Thank you! {request.RequestedQuantity} {request.ListingTitle} marked as received",
            new Dictionary<string, string>
            {
                { "type", "pickup_completed" },
                { "requestId", request.Id },
                { "screen", "inventory" }
            }, RequestFacts(request, request.NgoName));

    public Task SendPickupRejectedNotification(Guid userId, PickupRequestData request) =>
        SendNotificationAsync(
            userId,
            "❌ Pickup Request Rejected",
            $"Your request for {request.ListingTitle} was declined by {request.GroceryName}",
            new Dictionary<string, string>
            {
                { "type", "pickup_rejected" },
                { "requestId", request.Id },
                { "screen", "browse_listings" }
            }, RequestFacts(request, request.GroceryName));

    public Task SendPickupRequestCancelledNotification(Guid groceryId, PickupRequestData request, string? cause = null) =>
        SendNotificationAsync(
            groceryId,
            "❌ Pickup Request Cancelled",
            $"{request.NgoName} cancelled pickup for {request.ListingTitle}",
            new Dictionary<string, string>
            {
                { "type", "pickup_cancelled" },
                { "requestId", request.Id },
                { "screen", "grocery_requests" }
            }, RequestFacts(request, request.NgoName, cause));

    public Task SendPickupRequestAutoCancelledNotification(Guid ngoId, PickupRequestData request) =>
        SendNotificationAsync(
            ngoId,
            "⏰ Pickup Request Cancelled",
            $"Your request for {request.ListingTitle} was automatically cancelled — the pickup date passed without a response from {request.GroceryName}",
            new Dictionary<string, string>
            {
                { "type", "pickup_request_auto_cancelled" },
                { "requestId", request.Id },
                { "screen", "my_requests" }
            }, RequestFacts(request, request.GroceryName));

    public Task SendPickupRequestGroceryClosedNotification(Guid ngoId, PickupRequestData request) =>
        SendNotificationAsync(
            ngoId,
            "❌ Pickup Request Cancelled",
            $"Your request for {request.ListingTitle} was cancelled because {request.GroceryName} closed its account",
            new Dictionary<string, string>
            {
                { "type", "pickup_rejected" },
                { "requestId", request.Id },
                { "screen", "my_requests" }
            }, RequestFacts(request, request.GroceryName, "account_closed"));

    /// <summary>
    /// Names every item the pickup added. A quantity goes with it only for a single item, because
    /// a cart pickup's total mixes units.
    /// </summary>
    public Task SendInventoryAddedNotification(Guid userId, PickupRequestData request)
    {
        var oneItem = request.Items.Count <= 1;
        var item = request.Items.Count == 1 ? request.Items[0] : null;

        return SendNotificationAsync(
            userId,
            "📦 New Inventory Added!",
            $"{request.RequestedQuantity} {request.ListingUnit} of {request.ListingTitle} added to your inventory",
            new Dictionary<string, string>
            {
                { "type", "inventory_added" },
                { "screen", "inventory" }
            }, new NotificationFacts
            {
                ItemNames = ItemNames(request),
                Quantity = oneItem ? item?.RequestedQuantity ?? request.RequestedQuantity : null,
                Unit = oneItem ? item?.ListingUnit ?? request.ListingUnit : null
            });
    }

    // ── Listing notifications ────────────────────────────────────────────────

    public Task SendNewListingNotificationToAllNGOs(ListingData listing) =>
        SendToOrganizationType(
            "ngo",
            "🆕 New Food Available!",
            $"{listing.GroceryName} posted {listing.Quantity} {listing.Unit} {listing.Title}",
            new Dictionary<string, string>
            {
                { "type", "new_listing" },
                { "listingId", listing.Id },
                { "groceryId", listing.GroceryId },
                { "screen", "browse_listings" }
            }, new NotificationFacts
            {
                ItemNames = [listing.Title],
                Quantity = listing.Quantity,
                Unit = listing.Unit,
                Party = listing.GroceryName
            });

    /// <summary>
    /// Confirms to the grocery that just posted it that the listing is live. Unlike the NGO
    /// broadcast above, this is a receipt of the grocery's own action, not discretionary
    /// content - so it isn't gated by the "new listings nearby" preference (which only
    /// applies to NGOs anyway).
    /// </summary>
    public Task SendListingCreatedConfirmationNotification(Guid groceryId, ListingData listing) =>
        SendNotificationAsync(
            groceryId,
            "✅ Listing Posted!",
            $"Your listing for {listing.Quantity} {listing.Unit} {listing.Title} is now live.",
            new Dictionary<string, string>
            {
                { "type", "listing_created" },
                { "listingId", listing.Id },
                { "screen", "my_listings" }
            }, new NotificationFacts { ItemNames = [listing.Title], Quantity = listing.Quantity, Unit = listing.Unit });

    public Task SendListingExpiringSoonNotification(Guid groceryId, ListingData listing) =>
        SendNotificationAsync(
            groceryId,
            "⚠️ Listing Expiring Soon",
            $"{listing.Title} expires in {DaysUntil(listing.ExpiryDate)} day(s)! Consider clearance.",
            new Dictionary<string, string>
            {
                { "type", "listing_expiring_soon" },
                { "listingId", listing.Id },
                { "screen", "my_listings" }
            }, new NotificationFacts { ItemNames = [listing.Title], Days = DaysUntil(listing.ExpiryDate) });

    public Task SendListingExpiredNotification(Guid groceryId, ListingData listing) =>
        SendNotificationAsync(
            groceryId,
            "🚨 Listing Expired",
            $"{listing.Title} has expired. Please update or remove this listing.",
            new Dictionary<string, string>
            {
                { "type", "listing_expired" },
                { "listingId", listing.Id },
                { "screen", "my_listings" }
            }, new NotificationFacts { ItemNames = [listing.Title] });

    // ── Inventory notifications ──────────────────────────────────────────────

    public Task SendInventoryExpiringSoonNotification(Guid ngoId, InventoryItemData item) =>
        SendNotificationAsync(
            ngoId,
            "⚠️ Food Expiring Soon",
            $"{item.ProductName} ({item.Quantity} {item.Unit}) expires in {DaysUntil(item.ExpiryDate)} day(s)!",
            new Dictionary<string, string>
            {
                { "type", "inventory_expiring_soon" },
                { "inventoryId", item.Id },
                { "screen", "inventory" }
            }, new NotificationFacts
            {
                ItemNames = [item.ProductName],
                Quantity = item.Quantity,
                Unit = item.Unit,
                Days = DaysUntil(item.ExpiryDate)
            });

    public Task SendInventoryExpiredNotification(Guid ngoId, InventoryItemData item) =>
        SendNotificationAsync(
            ngoId,
            "🚨 Expired Food Alert",
            $"{item.ProductName} has expired. Please remove from inventory.",
            new Dictionary<string, string>
            {
                { "type", "inventory_expired" },
                { "inventoryId", item.Id },
                { "screen", "inventory" }
            }, new NotificationFacts { ItemNames = [item.ProductName] });

    // ── Onboarding and admin notifications ───────────────────────────────────

    public Task SendWelcomeNotification(OrganizationData organization)
    {
        if (!Guid.TryParse(organization.Id, out var organizationId))
        {
            _logger.LogWarning("Welcome notification skipped — unparseable organization id {Id}", organization.Id);
            return Task.CompletedTask;
        }

        var actionText = organization.Type.Equals("ngo", StringComparison.OrdinalIgnoreCase)
            ? "Start browsing available food items!"
            : "Start posting surplus food items!";

        return SendNotificationAsync(
            organizationId,
            "👋 Welcome to ClearChain!",
            $"Hi {organization.Name}! Thank you for joining ClearChain. {actionText}",
            new Dictionary<string, string>
            {
                { "type", "welcome" },
                { "organizationType", organization.Type },
                { "screen", DashboardFor(organization.Type) }
            }, new NotificationFacts { OrganizationType = organization.Type.ToLowerInvariant() });
    }

    public Task SendNewRegistrationAlertToAdmins(OrganizationData organization) =>
        SendToOrganizationType(
            "admin",
            "📢 New Registration",
            $"{organization.Name} ({organization.Type}) needs verification",
            new Dictionary<string, string>
            {
                { "type", "new_registration" },
                { "organizationId", organization.Id },
                { "organizationType", organization.Type },
                { "screen", "admin_verification" }
            }, OrganizationFacts(organization));

    public Task SendResubmissionAlertToAdmins(OrganizationData organization) =>
        SendToOrganizationType(
            "admin",
            "🔄 Resubmission for review",
            $"{organization.Name} ({organization.Type}) updated their profile after rejection — needs re-review",
            new Dictionary<string, string>
            {
                { "type", "organization_resubmitted" },
                { "organizationId", organization.Id },
                { "organizationType", organization.Type },
                { "screen", "admin_verification" }
            }, OrganizationFacts(organization));

    public Task SendVerificationApprovedNotification(Guid organizationId, string organizationType) =>
        SendNotificationAsync(
            organizationId,
            "✅ Your organization has been approved!",
            "Welcome aboard — your ClearChain account is now fully active.",
            new Dictionary<string, string>
            {
                { "type", "verification_approved" },
                { "organizationType", organizationType },
                { "screen", DashboardFor(organizationType) }
            }, new NotificationFacts());

    public Task SendVerificationRejectedNotification(Guid organizationId, string? reason) =>
        SendNotificationAsync(
            organizationId,
            "⚠️ Verification not approved",
            string.IsNullOrWhiteSpace(reason)
                ? "Your verification was not approved. Please review your profile and documents, then resubmit."
                : $"Your verification was not approved: {reason}",
            new Dictionary<string, string>
            {
                { "type", "verification_rejected" },
                { "screen", "pending_review" }
            }, new NotificationFacts { Note = string.IsNullOrWhiteSpace(reason) ? null : reason });

    /// <summary>
    /// Carries the disputed pickup's id, so the admin's row opens the request the report is about.
    /// </summary>
    public Task SendNewDisputeAlertToAdmins(
        Guid disputeId,
        Guid pickupRequestId,
        string reasonKey,
        string initiatorName,
        IReadOnlyList<string> itemNames) =>
        SendToOrganizationType(
            "admin",
            "⚠️ New Dispute Opened",
            $"{initiatorName} opened a dispute: {DisputeReasons.Label(reasonKey)}",
            new Dictionary<string, string>
            {
                { "type", "new_dispute" },
                { "disputeId", disputeId.ToString() },
                { "requestId", pickupRequestId.ToString() },
                { "screen", "admin_alerts" }
            }, new NotificationFacts
            {
                ItemNames = itemNames.ToList(),
                Party = initiatorName,
                Reason = reasonKey
            });

    /// <summary>
    /// "Favor" framing would read backwards depending on which party receives it, so the English
    /// outcome is spelled out in the third person — correct for both recipients without inverting
    /// it. The facts' <paramref name="outcome"/> is already from this recipient's side
    /// (for_you | for_other | dismissed), and <paramref name="partyName"/> is the other side's name.
    /// </summary>
    public Task SendDisputeResolvedNotification(
        Guid userId,
        Guid pickupRequestId,
        string reason,
        string status,
        string? adminResolution,
        string screen,
        string outcome,
        string partyName,
        IReadOnlyList<string> itemNames)
    {
        var outcomeText = status switch
        {
            "resolved_ngo" => "Resolved in the NGO's favor",
            "resolved_grocery" => "Resolved in the grocery's favor",
            "dismissed" => "Dismissed",
            _ => "Resolved"
        };
        var body = string.IsNullOrWhiteSpace(adminResolution)
            ? $"Your dispute over \"{reason}\" has been closed. Outcome: {outcomeText}."
            : $"Your dispute over \"{reason}\" has been closed. Outcome: {outcomeText}. {adminResolution}";

        return SendNotificationAsync(
            userId,
            "⚖️ Dispute Resolved",
            body,
            new Dictionary<string, string>
            {
                { "type", "dispute_resolved" },
                { "requestId", pickupRequestId.ToString() },
                { "screen", screen }
            }, new NotificationFacts
            {
                ItemNames = itemNames.ToList(),
                Party = partyName,
                Outcome = outcome,
                Note = string.IsNullOrWhiteSpace(adminResolution) ? null : adminResolution
            });
    }

    // ── The funnel ───────────────────────────────────────────────────────────

    public async Task SendNotificationAsync(
        Guid userId,
        string title,
        string body,
        Dictionary<string, string> data,
        NotificationFacts? facts = null)
    {
        var dto = await PersistAsync(userId, title, body, data, facts);
        if (dto == null) return;

        await BroadcastAsync(userId, dto);
        await PushToUserAsync(userId, title, body, data, facts, dto.Id);
    }

    /// <summary>
    /// Fans one notification out to every organization of a given type (all NGOs, all admins).
    /// Inbox rows are written in a single batch, then the push goes out as one multicast per
    /// 500 tokens rather than a send per recipient.
    /// </summary>
    private async Task SendToOrganizationType(
        string organizationType,
        string title,
        string body,
        Dictionary<string, string> data,
        NotificationFacts? facts = null)
    {
        // Unverified organizations are blocked from the screens these notifications point at
        // (see RequireVerifiedOrganizationAttribute), so notifying them is noise they can't act
        // on — and it would fill their inbox before they are even approved.
        var recipientIds = await _context.Organizations
            .Where(o => o.Type.ToLower() == organizationType.ToLower() && o.Verified && !o.IsDeleted)
            .Select(o => o.Id)
            .ToListAsync();

        if (recipientIds.Count == 0)
        {
            _logger.LogInformation("No verified {Type} organizations to notify", organizationType);
            return;
        }

        var relatedId = DeriveRelatedId(data);
        var type = data.GetValueOrDefault("type", "general");
        var now = DateTime.UtcNow;
        var factsJson = facts?.ToJson();

        var rows = recipientIds.Select(id => new NotificationRow
        {
            Id = Guid.NewGuid(),
            RecipientId = id,
            Type = type,
            Title = title,
            Body = body,
            RelatedId = relatedId,
            Facts = factsJson,
            IsRead = false,
            CreatedAt = now
        }).ToList();

        try
        {
            _context.Notifications.AddRange(rows);
            await _context.SaveChangesAsync();
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to persist {Count} {Type} notifications", rows.Count, organizationType);
            return;
        }

        foreach (var row in rows)
        {
            await BroadcastAsync(row.RecipientId, NotificationDto.From(row));
        }

        var tokens = await _context.FCMTokens
            .Where(t => recipientIds.Contains(t.OrganizationId))
            .Select(t => t.Token)
            .Distinct()
            .ToListAsync();

        // The inbox id is per-recipient here, so the multicast carries none. A client that
        // receives it syncs to fetch its own row instead of saving a copy under another id.
        await PushToTokensAsync(tokens, title, body, data, facts, notificationId: null);
    }

    private async Task<NotificationDto?> PersistAsync(
        Guid userId,
        string title,
        string body,
        IReadOnlyDictionary<string, string> data,
        NotificationFacts? facts)
    {
        try
        {
            var relatedId = DeriveRelatedId(data);

            var notification = new NotificationRow
            {
                Id = Guid.NewGuid(),
                RecipientId = userId,
                Type = data.GetValueOrDefault("type", "general"),
                Title = title,
                Body = body,
                RelatedId = relatedId,
                Facts = facts?.ToJson(),
                IsRead = false,
                CreatedAt = DateTime.UtcNow
            };

            _context.Notifications.Add(notification);
            await _context.SaveChangesAsync();

            return NotificationDto.From(notification);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to persist notification for user {UserId}", userId);
            return null;
        }
    }

    /// <summary>
    /// Pushes the notification itself and nothing more. The client's unread badge counts its
    /// own cached rows, so it updates the moment this row is inserted — a separate unread-count
    /// event would only repeat what the client already knows.
    /// </summary>
    private async Task BroadcastAsync(Guid userId, NotificationDto dto)
    {
        try
        {
            await _hubContext.Clients
                .Group($"user_{userId}")
                .SendAsync("NotificationReceived", dto);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to broadcast notification to user {UserId}", userId);
        }
    }

    private async Task PushToUserAsync(
        Guid userId,
        string title,
        string body,
        IReadOnlyDictionary<string, string> data,
        NotificationFacts? facts,
        string notificationId)
    {
        var tokens = await _context.FCMTokens
            .Where(t => t.OrganizationId == userId)
            .Select(t => t.Token)
            .Distinct()
            .ToListAsync();

        if (tokens.Count == 0)
        {
            // Not an error: the user may simply have no device registered yet. The inbox row
            // is already written, so nothing is lost.
            _logger.LogInformation("No FCM token registered for user {UserId} — inbox only", userId);
            return;
        }

        await PushToTokensAsync(tokens, title, body, data, facts, notificationId);
    }

    private async Task PushToTokensAsync(
        List<string> tokens,
        string title,
        string body,
        IReadOnlyDictionary<string, string> data,
        NotificationFacts? facts,
        string? notificationId)
    {
        if (!_firebaseInitialized || tokens.Count == 0) return;

        // Data-only. A message carrying a `notification` block is drawn by the system when the
        // app is backgrounded and never reaches onMessageReceived, so the app could not record
        // it in the inbox. Sending data-only hands every message to the client, which builds
        // the system notification itself.
        var payload = new Dictionary<string, string>(data)
        {
            ["title"] = title,
            ["body"] = body
        };
        if (notificationId != null) payload["notificationId"] = notificationId;
        // FCM data is a map of strings, so the facts ride as one JSON string.
        if (facts != null) payload["facts"] = facts.ToJson();

        for (var offset = 0; offset < tokens.Count; offset += _multicastBatchSize)
        {
            var batch = tokens.Skip(offset).Take(_multicastBatchSize).ToList();

            try
            {
                var message = new MulticastMessage
                {
                    Tokens = batch,
                    Data = payload,
                    Android = new AndroidConfig
                    {
                        Priority = Priority.High
                    }
                };

                var response = await FirebaseMessaging.DefaultInstance.SendEachForMulticastAsync(message);

                if (response.FailureCount > 0)
                {
                    await PruneRejectedTokensAsync(batch, response);
                }

                _logger.LogInformation(
                    "✅ Push delivered to {Success}/{Total} devices", response.SuccessCount, batch.Count);
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "❌ Push batch failed for {Count} devices", batch.Count);
            }
        }
    }

    /// <summary>
    /// Deletes only the tokens FCM actually rejected, so one unregistered device never takes the
    /// user's other devices out of notifications with it.
    /// </summary>
    private async Task PruneRejectedTokensAsync(List<string> batch, BatchResponse response)
    {
        var dead = new List<string>();

        for (var i = 0; i < response.Responses.Count && i < batch.Count; i++)
        {
            var result = response.Responses[i];
            if (result.IsSuccess) continue;

            var code = result.Exception?.MessagingErrorCode;
            if (code == MessagingErrorCode.Unregistered || code == MessagingErrorCode.InvalidArgument)
            {
                dead.Add(batch[i]);
            }
        }

        if (dead.Count == 0) return;

        try
        {
            await _context.FCMTokens
                .Where(t => dead.Contains(t.Token))
                .ExecuteDeleteAsync();

            _logger.LogInformation("🗑️ Removed {Count} rejected FCM token(s)", dead.Count);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to prune rejected FCM tokens");
        }
    }

    public async Task RemoveTokenAsync(Guid userId, string token)
    {
        try
        {
            await _context.FCMTokens
                .Where(t => t.OrganizationId == userId && t.Token == token)
                .ExecuteDeleteAsync();

            _logger.LogInformation("🗑️ Unregistered device token for user {UserId}", userId);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to remove FCM token for user {UserId}", userId);
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /// <summary>
    /// Maps the push payload's entity key onto the inbox row's RelatedId, so a notification
    /// opened from the inbox deep-links the same way as one opened from the tray.
    /// </summary>
    private static string? DeriveRelatedId(IReadOnlyDictionary<string, string> data)
    {
        foreach (var key in new[] { "requestId", "listingId", "inventoryId", "organizationId" })
        {
            if (data.TryGetValue(key, out var id)) return id;
        }
        return null;
    }

    private static string DashboardFor(string organizationType) => organizationType.ToLower() switch
    {
        "ngo" => "ngo_dashboard",
        "grocery" => "grocery_dashboard",
        _ => "profile"
    };

    private static int DaysUntil(string isoDate) =>
        DateTime.TryParse(isoDate, out var parsed)
            ? Math.Max(0, (parsed.Date - DateTime.UtcNow.Date).Days)
            : 0;

    /// <summary>A request's food and the other side's name, plus why it ended when the type alone doesn't say.</summary>
    private static NotificationFacts RequestFacts(PickupRequestData request, string party, string? cause = null) => new()
    {
        ItemNames = ItemNames(request),
        Party = party,
        Cause = cause
    };

    /// <summary>A registering or resubmitting organization's name and type, for the admins' alerts.</summary>
    private static NotificationFacts OrganizationFacts(OrganizationData organization) => new()
    {
        Party = organization.Name,
        OrganizationType = organization.Type.ToLowerInvariant()
    };

    /// <summary>
    /// The food a request moves, from its items, skipping blank names; a request made before items
    /// existed falls back to its summary title. The same rule as <see cref="PickupRequestSummary.ItemNames"/>.
    /// </summary>
    private static List<string> ItemNames(PickupRequestData request)
    {
        var names = request.Items
            .Select(i => i.ListingTitle)
            .Where(t => !string.IsNullOrWhiteSpace(t))
            .ToList();
        if (names.Count > 0) return names;

        return string.IsNullOrWhiteSpace(request.ListingTitle) ? [] : [request.ListingTitle];
    }
}
