using ClearChain.API.DTOs.Admin;
using ClearChain.API.DTOs.Inventory;
using ClearChain.API.DTOs.Listings;
using ClearChain.API.DTOs.Notifications;
using ClearChain.API.DTOs.PickupRequests;

namespace ClearChain.API.Services;

/// <summary>
/// The single funnel every user-facing notification goes through. One call does three things:
/// persists a row in the notification inbox, pushes to every device the user has registered,
/// and emits the same notification over SignalR so a connected client updates immediately.
///
/// The inbox row is the durable record — FCM delivery is best-effort and SignalR only reaches
/// clients that happen to be connected, so neither can be the source of truth on its own.
/// </summary>
public interface IPushNotificationService
{
    // ── Pickup request notifications ─────────────────────────────────────────
    Task SendPickupRequestCreatedNotification(Guid groceryId, PickupRequestData request);
    /// <summary>
    /// Tells the grocery an NGO's request was cancelled. <paramref name="cause"/> is account_closed
    /// or no_answer when the NGO didn't withdraw it itself.
    /// </summary>
    Task SendPickupRequestCancelledNotification(Guid groceryId, PickupRequestData request, string? cause = null);
    Task SendPickupRequestAutoCancelledNotification(Guid ngoId, PickupRequestData request);
    Task SendPickupRequestGroceryClosedNotification(Guid ngoId, PickupRequestData request);
    Task SendPickupRejectedNotification(Guid userId, PickupRequestData request);
    Task SendPickupApprovedNotification(Guid userId, PickupRequestData request);
    Task SendPickupReadyNotification(Guid userId, PickupRequestData request);
    Task SendPickupCompletedNotification(Guid userId, PickupRequestData request);
    Task SendInventoryAddedNotification(Guid userId, PickupRequestData request);

    // ── Listing notifications ────────────────────────────────────────────────
    Task SendNewListingNotificationToAllNGOs(ListingData listing);
    Task SendListingCreatedConfirmationNotification(Guid groceryId, ListingData listing);
    Task SendListingExpiringSoonNotification(Guid groceryId, ListingData listing);
    Task SendListingExpiredNotification(Guid groceryId, ListingData listing);

    // ── Inventory notifications ──────────────────────────────────────────────
    Task SendInventoryExpiringSoonNotification(Guid ngoId, InventoryItemData item);
    Task SendInventoryExpiredNotification(Guid ngoId, InventoryItemData item);

    // ── Onboarding and admin notifications ───────────────────────────────────
    Task SendWelcomeNotification(OrganizationData organization);
    Task SendNewRegistrationAlertToAdmins(OrganizationData organization);
    Task SendResubmissionAlertToAdmins(OrganizationData organization);
    Task SendVerificationApprovedNotification(Guid organizationId, string organizationType);
    Task SendVerificationRejectedNotification(Guid organizationId, string? reason);
    Task SendNewDisputeAlertToAdmins(
        Guid disputeId,
        Guid pickupRequestId,
        string reasonKey,
        string initiatorName,
        IReadOnlyList<string> itemNames);
    Task SendDisputeResolvedNotification(
        Guid userId,
        Guid pickupRequestId,
        string reason,
        string status,
        string? adminResolution,
        string screen,
        string outcome,
        string partyName,
        IReadOnlyList<string> itemNames);

    // ── Generic sender ───────────────────────────────────────────────────────

    /// <summary>
    /// Persists, pushes and broadcasts one notification. The title and body are the English text for
    /// clients that predate <paramref name="facts"/>; current clients write their own from the facts.
    /// </summary>
    Task SendNotificationAsync(
        Guid userId,
        string title,
        string body,
        Dictionary<string, string> data,
        NotificationFacts? facts = null);

    /// <summary>
    /// Drops one device's token at logout so the next person to use that device doesn't
    /// receive the previous account's notifications.
    /// </summary>
    Task RemoveTokenAsync(Guid userId, string token);
}
