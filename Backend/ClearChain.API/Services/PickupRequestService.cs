using ClearChain.API.Common;
using ClearChain.API.DTOs.Inventory;
using ClearChain.API.DTOs.PickupRequests;
using ClearChain.Domain.Entities;
using ClearChain.Domain.Enums;
using ClearChain.Infrastructure.Data;
using Microsoft.EntityFrameworkCore;
using System.Linq.Expressions;

namespace ClearChain.API.Services;

public enum PickupRequestServiceError
{
    NotFound,
    Forbidden,
    InvalidStatus,
    InvalidInput,
    StorageError,
    DatabaseError,
    Conflict
}

public record PickupRequestServiceResult(
    bool Success,
    PickupRequestServiceError? Error = null,
    string? ErrorMessage = null,
    PickupRequestData? Data = null,
    PickupRequestsResponse? ListData = null,
    InventoryItemData? InventoryData = null
);

/// <summary>What <see cref="IPickupRequestService.CloseAccountAsync"/> ended, for the notifications.</summary>
public record AccountClosure(
    List<PickupRequest> RejectedRequests,
    List<PickupRequest> CancelledRequests,
    List<Guid> RemovedListingIds);

public interface IPickupRequestService
{
    Task<PickupRequestServiceResult> CancelAsync(Guid requestId, Guid callerId, string? reason = null, bool isSystemCancelled = false);
    Task<AccountClosure> CloseAccountAsync(Guid organizationId);
    Task NotifyAccountClosedAsync(AccountClosure closure);
    Task<PickupRequestServiceResult> MarkPickedUpAsync(Guid requestId, Guid callerId, Stream photoStream, string fileName, string contentType);
    Task<PickupRequestServiceResult> GetByIdAsync(Guid requestId, Guid callerId, bool isAdmin, bool includeContacts = false);
    Task<PickupRequestServiceResult> GetNgoRequestsAsync(Guid ngoId, int page, int pageSize);
    Task<PickupRequestServiceResult> GetGroceryRequestsAsync(Guid groceryId, int page, int pageSize);
    Task<PickupRequestServiceResult> ApproveAsync(Guid requestId, Guid groceryId);
    Task<PickupRequestServiceResult> MarkReadyAsync(Guid requestId, Guid groceryId);
}

public class PickupRequestService : IPickupRequestService
{
    private readonly ApplicationDbContext _context;
    private readonly ILogger<PickupRequestService> _logger;
    private readonly IStorageService _storageService;
    private readonly IPickupNotificationService _notificationService;
    private readonly IListingNotificationService _listingNotificationService;
    private readonly IInventoryNotificationService _inventoryNotificationService;
    private readonly IAdminNotificationService _adminNotificationService;
    private readonly IPushNotificationService _pushNotificationService;

    public PickupRequestService(
        ApplicationDbContext context,
        ILogger<PickupRequestService> logger,
        IStorageService storageService,
        IPickupNotificationService notificationService,
        IListingNotificationService listingNotificationService,
        IInventoryNotificationService inventoryNotificationService,
        IAdminNotificationService adminNotificationService,
        IPushNotificationService pushNotificationService)
    {
        _context = context;
        _logger = logger;
        _storageService = storageService;
        _notificationService = notificationService;
        _listingNotificationService = listingNotificationService;
        _inventoryNotificationService = inventoryNotificationService;
        _adminNotificationService = adminNotificationService;
        _pushNotificationService = pushNotificationService;
    }

    /// <summary>
    /// Ends what an organization leaves open when its account is deleted, on whichever side of a
    /// pickup it stands.
    ///
    /// Only stages the changes: the caller saves them along with the account deletion so the two
    /// can't come apart, then passes the result to <see cref="NotifyAccountClosedAsync"/>.
    /// </summary>
    public async Task<AccountClosure> CloseAccountAsync(Guid organizationId)
    {
        var (rejected, removedListingIds) = await CloseGroceryAsync(organizationId);
        var cancelled = await WithdrawNgoRequestsAsync(organizationId);
        return new AccountClosure(rejected, cancelled, removedListingIds);
    }

    private Task<List<PickupRequest>> LoadOpenRequestsAsync(Expression<Func<PickupRequest, bool>> party) =>
        _context.PickupRequests
            .Include(p => p.Ngo)
            .Include(p => p.Grocery)
            .Include(p => p.Items)
            .Where(party)
            .Where(p => p.Status == PickupRequestStatus.Pending ||
                p.Status == PickupRequestStatus.Approved ||
                p.Status == PickupRequestStatus.Ready)
            .ToListAsync();

    /// <summary>
    /// A closing grocery's requests are rejected whatever stage they reached, since nobody is left
    /// to hand the food over, and all its listings go, which also takes them out of NGOs' carts
    /// and saved lists.
    /// </summary>
    private async Task<(List<PickupRequest> Rejected, List<Guid> RemovedListingIds)> CloseGroceryAsync(Guid groceryId)
    {
        var openRequests = await LoadOpenRequestsAsync(p => p.GroceryId == groceryId);

        foreach (var request in openRequests)
        {
            // Rejected, not Cancelled: the grocery ended it, and Cancelled counts against the NGO
            // on the admin leaderboard.
            request.Status = PickupRequestStatus.Rejected;
            request.CancellationReason = "The grocery closed its account";
            request.ListingId = null;
        }

        // Finished requests can still point at a listing they came from, so this covers them too.
        var listingReferences = await _context.PickupRequestItems
            .Where(i => i.PickupRequest!.GroceryId == groceryId &&
                (i.OriginalListingId != null || i.ReservedListingId != null))
            .ToListAsync();
        foreach (var item in listingReferences)
        {
            item.OriginalListingId = null;
            item.ReservedListingId = null;
        }

        var listings = await _context.ClearanceListings
            .Where(l => l.GroceryId == groceryId)
            .ToListAsync();
        var groups = await _context.ListingGroups
            .Where(g => g.GroceryId == groceryId)
            .ToListAsync();
        var groupsWithHistory = await _context.PickupRequestItems
            .Where(i => i.PickupRequest!.GroceryId == groceryId && i.ListingGroupId != null)
            .Select(i => i.ListingGroupId!.Value)
            .Distinct()
            .ToListAsync();

        foreach (var group in groups)
        {
            if (!groupsWithHistory.Contains(group.Id))
            {
                _context.ListingGroups.Remove(group);
                continue;
            }

            group.TotalRemoved += listings.Where(l => l.GroupId == group.Id).Sum(l => l.Quantity);
            group.TotalAvailable = 0;
            group.TotalReserved = 0;
            group.OriginalListingId = null;
            group.IsFullyConsumed = group.TotalCompleted + group.TotalRemoved >= group.OriginalQuantity;
            group.UpdatedAt = DateTime.UtcNow;
        }

        _context.ClearanceListings.RemoveRange(listings);

        return (openRequests, listings.Select(l => l.Id).ToList());
    }

    /// <summary>
    /// A closing NGO's requests are withdrawn whatever stage they reached, and what they reserved
    /// goes back on offer the same way it does when an NGO cancels.
    /// </summary>
    private async Task<List<PickupRequest>> WithdrawNgoRequestsAsync(Guid ngoId)
    {
        var openRequests = await LoadOpenRequestsAsync(p => p.NgoId == ngoId);

        foreach (var request in openRequests)
        {
            request.Status = PickupRequestStatus.Cancelled;
            request.CancellationReason = "The NGO closed its account";
            await ReleaseReservationAsync(request);
        }

        return openRequests;
    }

    public async Task NotifyAccountClosedAsync(AccountClosure closure)
    {
        foreach (var request in closure.RejectedRequests)
        {
            var data = MapToData(request);
            await _notificationService.NotifyPickupRequestCancelledAsync(data);
            await _pushNotificationService.SendPickupRequestGroceryClosedNotification(request.NgoId, data);
        }

        foreach (var request in closure.CancelledRequests)
        {
            var data = MapToData(request);
            await _notificationService.NotifyPickupRequestCancelledAsync(data);
            await _pushNotificationService.SendPickupRequestCancelledNotification(
                request.GroceryId, data, cause: "account_closed");
        }

        foreach (var listingId in closure.RemovedListingIds)
        {
            await _listingNotificationService.NotifyListingDeletedAsync(listingId.ToString());
        }
    }

    public async Task<PickupRequestServiceResult> CancelAsync(Guid requestId, Guid callerId, string? reason = null, bool isSystemCancelled = false)
    {
        var pr = await _context.PickupRequests
            .Include(p => p.Ngo)
            .Include(p => p.Grocery)
            .Include(p => p.Items)
            .FirstOrDefaultAsync(p => p.Id == requestId &&
                (p.NgoId == callerId || p.GroceryId == callerId));

        if (pr == null)
            return Fail(PickupRequestServiceError.NotFound, "Pickup request not found");
        if (pr.Status != PickupRequestStatus.Pending)
            return Fail(PickupRequestServiceError.InvalidStatus,
                $"Cannot cancel request with status: {pr.Status.ToString().ToLower()}. Only PENDING requests can be cancelled.");

        bool isGroceryRejecting = pr.GroceryId == callerId;

        try
        {
            pr.Status = isGroceryRejecting ? PickupRequestStatus.Rejected : PickupRequestStatus.Cancelled;
            pr.CancellationReason = reason;

            await ReleaseReservationAsync(pr);

            await _context.SaveChangesAsync();
        }
        catch (DbUpdateConcurrencyException)
        {
            // The stale-request job cancels many requests on one context; unsaved changes left
            // tracked here would be retried, and fail again, by every later cancel.
            _context.ChangeTracker.Clear();
            return Fail(PickupRequestServiceError.Conflict,
                "This listing changed while cancelling the request. Please try again.");
        }
        catch (Exception ex)
        {
            _context.ChangeTracker.Clear();
            _logger.LogError(ex, "Saving failed during CancelAsync for request {Id}", requestId);
            return Fail(PickupRequestServiceError.DatabaseError, "An error occurred. Please try again.");
        }

        var data = MapToData(pr);

        if (isGroceryRejecting)
        {
            await _notificationService.NotifyPickupRequestCancelledAsync(data);
            await _pushNotificationService.SendPickupRejectedNotification(pr.NgoId, data);
        }
        else
        {
            await _notificationService.NotifyPickupRequestCancelledAsync(data);
            // The stale-request job cancels as the NGO, but the NGO didn't withdraw it: the grocery
            // never answered, and its notification has to say so.
            await _pushNotificationService.SendPickupRequestCancelledNotification(
                pr.GroceryId, data, cause: isSystemCancelled ? "no_answer" : null);

            // A human NGO cancelling its own request already knows - only the grocery needs
            // telling. A job cancelling on the NGO's behalf is news to both sides.
            if (isSystemCancelled)
                await _pushNotificationService.SendPickupRequestAutoCancelledNotification(pr.NgoId, data);
        }

        return new PickupRequestServiceResult(true, Data: data);
    }

    public async Task<PickupRequestServiceResult> MarkPickedUpAsync(
        Guid requestId, Guid callerId, Stream photoStream, string fileName, string contentType)
    {
        var pickupRequest = await _context.PickupRequests
            .Include(p => p.Ngo)
            .Include(p => p.Grocery)
            .Include(p => p.Items)
            .FirstOrDefaultAsync(pr => pr.Id == requestId &&
                (pr.GroceryId == callerId || pr.NgoId == callerId));

        if (pickupRequest == null)
            return Fail(PickupRequestServiceError.NotFound, "Pickup request not found");
        if (pickupRequest.Status != PickupRequestStatus.Ready)
            return Fail(PickupRequestServiceError.InvalidStatus, "Can only mark ready requests as picked up");

        var listing = pickupRequest.ListingId.HasValue
            ? await _context.ClearanceListings
                .Include(l => l.Group)
                .FirstOrDefaultAsync(l => l.Id == pickupRequest.ListingId.Value)
            : null;

        // Uploaded before the transaction opens, so a slow upload never holds it.
        string proofPhotoUrl;
        try
        {
            proofPhotoUrl = await _storageService.UploadPickupProofAsync(photoStream, fileName, contentType);
            _logger.LogInformation("Proof photo uploaded: {Url}", proofPhotoUrl);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Error uploading proof photo");
            return Fail(PickupRequestServiceError.StorageError, "Error uploading photo. Please try again.");
        }

        InventoryItemData? inventoryDto = null;
        await using var tx = await _context.Database.BeginTransactionAsync();
        try
        {
            pickupRequest.Status = PickupRequestStatus.Completed;
            pickupRequest.MarkedPickedUpAt = DateTime.UtcNow;
            pickupRequest.ConfirmedReceivedAt = DateTime.UtcNow;
            pickupRequest.ProofPhotoUrl = proofPhotoUrl;
            pickupRequest.ListingId = null;

            if (pickupRequest.Items.Any())
            {
                var reservedIds = pickupRequest.Items
                    .Where(i => i.ReservedListingId.HasValue)
                    .Select(i => i.ReservedListingId!.Value)
                    .ToList();
                var reservedListings = await _context.ClearanceListings
                    .Include(l => l.Group)
                    .Where(l => reservedIds.Contains(l.Id))
                    .ToListAsync();

                foreach (var item in pickupRequest.Items)
                {
                    var reserved = item.ReservedListingId.HasValue
                        ? reservedListings.FirstOrDefault(l => l.Id == item.ReservedListingId.Value)
                        : null;
                    var expiryDate = reserved?.ExpirationDate.HasValue == true
                        ? DateTime.SpecifyKind(reserved.ExpirationDate.Value, DateTimeKind.Utc)
                        : DateTime.UtcNow.AddDays(7);

                    var inventoryItem = new Inventory
                    {
                        Id = Guid.NewGuid(),
                        NgoId = pickupRequest.NgoId,
                        PickupRequestId = pickupRequest.Id,
                        ProductName = item.ListingTitle,
                        Category = item.ListingCategory,
                        Quantity = item.RequestedQuantity,
                        Unit = item.ListingUnit,
                        ExpiryDate = expiryDate,
                        PhotoUrl = item.ListingPhotoUrl ?? ListingFields.FirstImageUrl(reserved?.PhotoUrl),
                        Status = InventoryStatus.Active,
                        ReceivedAt = DateTime.UtcNow,
                        CreatedAt = DateTime.UtcNow,
                        UpdatedAt = DateTime.UtcNow
                    };
                    _context.Inventories.Add(inventoryItem);

                    if (reserved != null)
                    {
                        if (reserved.Group != null)
                        {
                            reserved.Group.TotalReserved -= reserved.Quantity;
                            reserved.Group.TotalCompleted += reserved.Quantity;
                            reserved.Group.UpdatedAt = DateTime.UtcNow;
                            if (reserved.Group.TotalCompleted + reserved.Group.TotalRemoved >= reserved.Group.OriginalQuantity)
                                reserved.Group.IsFullyConsumed = true;
                        }
                        item.ReservedListingId = null;
                        if (item.OriginalListingId == reserved.Id)
                            item.OriginalListingId = null;
                        _context.ClearanceListings.Remove(reserved);
                    }

                    inventoryDto ??= new InventoryItemData
                    {
                        Id = inventoryItem.Id.ToString(),
                        NgoId = inventoryItem.NgoId.ToString(),
                        ProductName = inventoryItem.ProductName,
                        Category = inventoryItem.Category,
                        Quantity = inventoryItem.Quantity,
                        Unit = inventoryItem.Unit,
                        ExpiryDate = inventoryItem.ExpiryDate.ToString("yyyy-MM-dd"),
                        Status = inventoryItem.Status.ToString().ToLower(),
                        ReceivedAt = inventoryItem.ReceivedAt.ToString("o"),
                        PickupRequestId = inventoryItem.PickupRequestId.ToString(),
                        PhotoUrl = inventoryItem.PhotoUrl
                    };
                }
            }
            else if (listing != null)
            {
                var expiryDate = listing.ExpirationDate.HasValue
                    ? DateTime.SpecifyKind(listing.ExpirationDate.Value, DateTimeKind.Utc)
                    : DateTime.UtcNow.AddDays(7);

                var inventoryItem = new Inventory
                {
                    Id = Guid.NewGuid(),
                    NgoId = pickupRequest.NgoId,
                    PickupRequestId = pickupRequest.Id,
                    ProductName = listing.ProductName,
                    Category = listing.Category,
                    Quantity = pickupRequest.RequestedQuantity ?? 0,
                    Unit = listing.Unit,
                    ExpiryDate = expiryDate,
                    PhotoUrl = ListingFields.FirstImageUrl(listing.PhotoUrl),
                    Status = InventoryStatus.Active,
                    ReceivedAt = DateTime.UtcNow,
                    CreatedAt = DateTime.UtcNow,
                    UpdatedAt = DateTime.UtcNow
                };
                _context.Inventories.Add(inventoryItem);

                if (listing.Group != null)
                {
                    listing.Group.TotalReserved -= listing.Quantity;
                    listing.Group.TotalCompleted += listing.Quantity;
                    listing.Group.UpdatedAt = DateTime.UtcNow;

                    if (listing.Group.TotalCompleted + listing.Group.TotalRemoved >= listing.Group.OriginalQuantity)
                        listing.Group.IsFullyConsumed = true;

                    var remainingChildren = await _context.ClearanceListings
                        .Where(l => l.GroupId == listing.GroupId && l.Id != listing.Id)
                        .CountAsync();

                    if (remainingChildren == 0 && listing.Group.IsFullyConsumed)
                    {
                        var hasPickupHistory = await _context.PickupRequestItems
                            .AnyAsync(i => i.ListingGroupId == listing.Group.Id);
                        if (!hasPickupHistory)
                            _context.ListingGroups.Remove(listing.Group);
                    }
                }

                _context.ClearanceListings.Remove(listing);

                inventoryDto = new InventoryItemData
                {
                    Id = inventoryItem.Id.ToString(),
                    NgoId = inventoryItem.NgoId.ToString(),
                    ProductName = inventoryItem.ProductName,
                    Category = inventoryItem.Category,
                    Quantity = inventoryItem.Quantity,
                    Unit = inventoryItem.Unit,
                    ExpiryDate = inventoryItem.ExpiryDate.ToString("yyyy-MM-dd"),
                    Status = inventoryItem.Status.ToString().ToLower(),
                    ReceivedAt = inventoryItem.ReceivedAt.ToString("o"),
                    PickupRequestId = inventoryItem.PickupRequestId.ToString(),
                    PhotoUrl = inventoryItem.PhotoUrl
                };
            }

            await _context.SaveChangesAsync();
            await tx.CommitAsync();
        }
        catch (Exception ex)
        {
            await tx.RollbackAsync();
            _logger.LogError(ex, "Transaction failed during MarkPickedUpAsync for request {Id}", requestId);
            return Fail(PickupRequestServiceError.DatabaseError, "An error occurred while completing the pickup. Please try again.");
        }

        var data = MapToData(pickupRequest, proofPhotoUrl: proofPhotoUrl);

        // A cart request has no single listing; its summary title and unit stand in for one.
        var productName = listing?.ProductName ?? pickupRequest.ListingTitle ?? "";
        var unit = listing?.Unit ?? pickupRequest.ListingUnit ?? "";

        if (inventoryDto != null)
            await _inventoryNotificationService.NotifyInventoryItemAddedAsync(inventoryDto);

        await _notificationService.NotifyPickupRequestStatusChangedAsync(data);

        try
        {
            await _adminNotificationService.NotifyTransactionCompletedAsync(new TransactionCompletedNotification
            {
                TransactionId = pickupRequest.Id.ToString(),
                NgoId = pickupRequest.NgoId.ToString(),
                NgoName = pickupRequest.Ngo?.Name ?? "",
                GroceryId = pickupRequest.GroceryId.ToString(),
                GroceryName = pickupRequest.Grocery?.Name ?? "",
                ProductName = productName,
                Quantity = pickupRequest.RequestedQuantity ?? 0,
                Unit = unit,
                CompletedAt = DateTime.UtcNow
            });

            var today = DateTime.UtcNow.Date;
            await _adminNotificationService.NotifyStatsUpdatedAsync(new PlatformStatsNotification
            {
                TotalNGOs = await _context.Organizations.CountAsync(o => o.Type == "ngo"),
                TotalGroceries = await _context.Organizations.CountAsync(o => o.Type == "grocery"),
                TotalDonations = await _context.PickupRequests.CountAsync(),
                ActiveListings = await _context.ClearanceListings.CountAsync(l => l.Status == ListingStatus.Open),
                PendingRequests = await _context.PickupRequests.CountAsync(r => r.Status == PickupRequestStatus.Pending),
                CompletedToday = await _context.PickupRequests.CountAsync(r =>
                    r.Status == PickupRequestStatus.Completed && r.RequestedAt.Date == today),
                UpdatedAt = DateTime.UtcNow
            });
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "Failed to send admin transaction notification");
        }

        await _pushNotificationService.SendPickupCompletedNotification(pickupRequest.GroceryId, data);
        await _pushNotificationService.SendInventoryAddedNotification(pickupRequest.NgoId, data);

        return new PickupRequestServiceResult(true, Data: data, InventoryData: inventoryDto);
    }

    public async Task<PickupRequestServiceResult> GetByIdAsync(
        Guid requestId, Guid callerId, bool isAdmin, bool includeContacts = false)
    {
        // Only the two parties and admins may read a request; anyone else gets the same
        // "not found" as for an id that does not exist, so ids cannot be probed.
        var pr = await _context.PickupRequests
            .Include(p => p.Ngo)
            .Include(p => p.Grocery)
            .Include(p => p.Items)
            .FirstOrDefaultAsync(p => p.Id == requestId &&
                (isAdmin || p.NgoId == callerId || p.GroceryId == callerId));

        if (pr == null)
            return Fail(PickupRequestServiceError.NotFound, "Pickup request not found");

        var listing = pr.ListingId.HasValue
            ? await _context.ClearanceListings.FindAsync(pr.ListingId.Value)
            : null;

        var data = MapToData(pr, includeContacts: includeContacts);
        if (listing != null)
        {
            if (string.IsNullOrEmpty(data.ListingTitle)) data.ListingTitle = listing.ProductName;
            if (string.IsNullOrEmpty(data.ListingCategory)) data.ListingCategory = listing.Category;
            data.ListingDescription = listing.Description;
        }

        return new PickupRequestServiceResult(true, Data: data);
    }

    public async Task<PickupRequestServiceResult> GetNgoRequestsAsync(Guid ngoId, int page, int pageSize)
    {
        var paging = PageRequest.Clamp(page, pageSize, maxSize: 100);
        var baseQuery = _context.PickupRequests.Where(pr => pr.NgoId == ngoId);
        var total = await baseQuery.CountAsync();

        var items = await baseQuery
            .Include(pr => pr.Ngo)
            .Include(pr => pr.Grocery)
            .Include(pr => pr.Items)
            .OrderByDescending(pr => pr.RequestedAt)
            .Skip(paging.SkipWithin(total))
            .Take(paging.Size)
            .ToListAsync();

        return new PickupRequestServiceResult(true, ListData: ToPagedResponse(items, total, paging));
    }

    public async Task<PickupRequestServiceResult> GetGroceryRequestsAsync(Guid groceryId, int page, int pageSize)
    {
        var paging = PageRequest.Clamp(page, pageSize, maxSize: 100);
        var baseQuery = _context.PickupRequests.Where(pr => pr.GroceryId == groceryId);
        var total = await baseQuery.CountAsync();

        var items = await baseQuery
            .Include(pr => pr.Ngo)
            .Include(pr => pr.Grocery)
            .Include(pr => pr.Items)
            .OrderByDescending(pr => pr.RequestedAt)
            .Skip(paging.SkipWithin(total))
            .Take(paging.Size)
            .ToListAsync();

        return new PickupRequestServiceResult(true, ListData: ToPagedResponse(items, total, paging));
    }

    public async Task<PickupRequestServiceResult> ApproveAsync(Guid requestId, Guid groceryId)
    {
        var pr = await _context.PickupRequests
            .Include(p => p.Ngo)
            .Include(p => p.Grocery)
            .Include(p => p.Items)
            .FirstOrDefaultAsync(p => p.Id == requestId && p.GroceryId == groceryId);

        if (pr == null)
            return Fail(PickupRequestServiceError.NotFound, "Pickup request not found");
        if (pr.Status != PickupRequestStatus.Pending)
            return Fail(PickupRequestServiceError.InvalidStatus,
                $"Cannot approve request with status: {pr.Status.ToString().ToLower()}");

        pr.Status = PickupRequestStatus.Approved;
        await _context.SaveChangesAsync();

        var listing = pr.ListingId.HasValue
            ? await _context.ClearanceListings.FindAsync(pr.ListingId.Value)
            : null;

        var data = MapToData(pr);
        if (listing != null)
        {
            data.ListingTitle = listing.ProductName;
            data.ListingCategory = listing.Category;
        }

        await _notificationService.NotifyPickupRequestStatusChangedAsync(data);
        await _pushNotificationService.SendPickupApprovedNotification(pr.NgoId, data);

        return new PickupRequestServiceResult(true, Data: data);
    }

    public async Task<PickupRequestServiceResult> MarkReadyAsync(Guid requestId, Guid groceryId)
    {
        var pr = await _context.PickupRequests
            .Include(p => p.Ngo)
            .Include(p => p.Grocery)
            .Include(p => p.Items)
            .FirstOrDefaultAsync(p => p.Id == requestId && p.GroceryId == groceryId);

        if (pr == null)
            return Fail(PickupRequestServiceError.NotFound, "Pickup request not found");
        if (pr.Status != PickupRequestStatus.Approved)
            return Fail(PickupRequestServiceError.InvalidStatus,
                $"Can only mark approved requests as ready. Current status: {pr.Status.ToString().ToLower()}");

        pr.Status = PickupRequestStatus.Ready;
        pr.MarkedReadyAt = DateTime.UtcNow;
        await _context.SaveChangesAsync();

        var listing = pr.ListingId.HasValue
            ? await _context.ClearanceListings.FindAsync(pr.ListingId.Value)
            : null;

        var data = MapToData(pr);
        if (listing != null)
        {
            data.ListingTitle = listing.ProductName;
            data.ListingCategory = listing.Category;
        }

        await _notificationService.NotifyPickupRequestStatusChangedAsync(data);
        await _pushNotificationService.SendPickupReadyNotification(pr.NgoId, data);

        return new PickupRequestServiceResult(true, Data: data);
    }

    // ── Private helpers ──────────────────────────────────────────────────────

    private static PickupRequestServiceResult Fail(PickupRequestServiceError error, string message) =>
        new(false, error, message);

    private static PickupRequestData MapToData(
        PickupRequest pr,
        string? proofPhotoUrl = null,
        bool includeContacts = false)
    {
        return new PickupRequestData
        {
            Id = pr.Id.ToString(),
            ListingId = pr.ListingId?.ToString() ?? "",
            NgoId = pr.NgoId.ToString(),
            NgoName = pr.Ngo?.Name ?? "",
            NgoProfilePictureUrl = pr.Ngo?.ProfilePictureUrl,
            GroceryId = pr.GroceryId.ToString(),
            GroceryName = pr.Grocery?.Name ?? "",
            GroceryProfilePictureUrl = pr.Grocery?.ProfilePictureUrl,
            NgoEmail = includeContacts ? pr.Ngo?.Email : null,
            NgoPhone = includeContacts ? pr.Ngo?.Phone : null,
            GroceryEmail = includeContacts ? pr.Grocery?.Email : null,
            GroceryPhone = includeContacts ? pr.Grocery?.Phone : null,
            Status = pr.Status.ToString().ToLower(),
            RequestedQuantity = pr.RequestedQuantity ?? 0,
            PickupDate = pr.PickupDate.ToString("yyyy-MM-dd"),
            PickupTime = pr.PickupTime ?? "09:00",
            Notes = pr.Notes ?? "",
            ListingTitle = pr.ListingTitle ?? "",
            ListingCategory = pr.ListingCategory ?? "",
            ListingExpiryDate = pr.ListingExpiryDate,
            ListingUnit = pr.ListingUnit ?? "",
            CreatedAt = pr.RequestedAt.ToString("o"),
            ProofPhotoUrl = proofPhotoUrl ?? pr.ProofPhotoUrl,
            MarkedPickedUpAt = pr.MarkedPickedUpAt?.ToString("o"),
            ConfirmedReceivedAt = pr.ConfirmedReceivedAt?.ToString("o"),
            RequiresRefrigeration = pr.RequiresRefrigeration,
            IsFragile = pr.IsFragile,
            IsHeavy = pr.IsHeavy,
            GroceryLocation = pr.Grocery?.Location ?? pr.Grocery?.Address,
            // Both organizations store their own coordinates, so the distance needs no
            // caller context; it is null whenever either side never set one.
            DistanceKm = HaversineKm(
                pr.Ngo?.Latitude, pr.Ngo?.Longitude,
                pr.Grocery?.Latitude, pr.Grocery?.Longitude),
            Items = pr.Items.Select(PickupRequestItemData.From).ToList()
        };
    }

    private static double? HaversineKm(double? lat1, double? lon1, double? lat2, double? lon2)
    {
        if (lat1 is null || lon1 is null || lat2 is null || lon2 is null)
            return null;

        const double earthRadiusKm = 6371;
        static double ToRadians(double degrees) => degrees * Math.PI / 180;

        var dLat = ToRadians(lat2.Value - lat1.Value);
        var dLon = ToRadians(lon2.Value - lon1.Value);
        var a = Math.Sin(dLat / 2) * Math.Sin(dLat / 2) +
                Math.Cos(ToRadians(lat1.Value)) * Math.Cos(ToRadians(lat2.Value)) *
                Math.Sin(dLon / 2) * Math.Sin(dLon / 2);
        var c = 2 * Math.Atan2(Math.Sqrt(a), Math.Sqrt(1 - a));
        return Math.Round(earthRadiusKm * c, 1);
    }

    private static PickupRequestsResponse ToPagedResponse(
        List<PickupRequest> items, int total, PageRequest paging)
    {
        return new PickupRequestsResponse
        {
            Message = "Pickup requests retrieved successfully",
            Data = items.Select(pr => MapToData(pr)).ToList(),
            Total = total,
            Page = paging.Page,
            PageSize = paging.Size,
            TotalPages = paging.TotalPages(total)
        };
    }

    /// <summary>
    /// Puts what a request reserved back on offer and clears its references to the reservation:
    /// its items' reserved listings, or for a request that predates cart items, its ListingId.
    /// </summary>
    private async Task ReleaseReservationAsync(PickupRequest pr)
    {
        var legacyListingId = pr.ListingId;
        pr.ListingId = null;

        if (pr.Items.Any())
        {
            var reservedIds = pr.Items
                .Where(i => i.ReservedListingId.HasValue)
                .Select(i => i.ReservedListingId!.Value)
                .ToList();
            var reservedListings = await _context.ClearanceListings
                .Include(l => l.Group)
                .Where(l => reservedIds.Contains(l.Id))
                .ToListAsync();
            await LoadOpenListingsAsync(reservedListings);
            foreach (var reserved in reservedListings)
            {
                if (reserved.Group != null)
                    SmartMergeOnCancel(reserved, reserved.Group);
            }

            var deletedReservedIds = reservedListings
                .Where(l => _context.Entry(l).State == EntityState.Deleted)
                .Select(l => l.Id)
                .ToHashSet();

            foreach (var item in pr.Items)
            {
                if (item.OriginalListingId.HasValue && deletedReservedIds.Contains(item.OriginalListingId.Value))
                    item.OriginalListingId = null;
                item.ReservedListingId = null;
            }
        }
        else if (legacyListingId.HasValue)
        {
            var listing = await _context.ClearanceListings
                .Include(l => l.Group)
                .FirstOrDefaultAsync(l => l.Id == legacyListingId.Value);
            if (listing?.Group != null)
            {
                await LoadOpenListingsAsync([listing]);
                SmartMergeOnCancel(listing, listing.Group);
            }
        }
    }

    /// <summary>
    /// Tracks the Open listings of the released listings' groups, in one query, so
    /// <see cref="SmartMergeOnCancel"/> can pick its merge target from Local.
    /// </summary>
    private Task LoadOpenListingsAsync(IReadOnlyCollection<ClearanceListing> released)
    {
        var groupIds = released
            .Where(l => l.GroupId.HasValue)
            .Select(l => l.GroupId!.Value)
            .Distinct()
            .ToList();
        return groupIds.Count == 0
            ? Task.CompletedTask
            : _context.ClearanceListings
                .Where(l => l.GroupId.HasValue && groupIds.Contains(l.GroupId.Value) &&
                    l.Status == ListingStatus.Open)
                .LoadAsync();
    }

    /// <summary>
    /// Puts a released reservation back on offer: merged into an Open listing of the same group
    /// when there is one, otherwise reopened where it is. Expects the group's Open listings to
    /// be tracked already (<see cref="LoadOpenListingsAsync"/>).
    /// </summary>
    private void SmartMergeOnCancel(ClearanceListing cancelledListing, ListingGroup group)
    {
        if (cancelledListing.GroupId == null) return;

        // Picking from Local sees this context's unsaved changes. An account closure releases
        // several reservations before it saves, so a sibling the previous release reopened is
        // still Reserved in the database. Local also leaves out a listing an earlier merge removed.
        var target = _context.ClearanceListings.Local.FirstOrDefault(l =>
            l.GroupId == group.Id && l.Id != cancelledListing.Id && l.Status == ListingStatus.Open);

        if (target != null)
        {
            target.Quantity += cancelledListing.Quantity;
            target.UpdatedAt = DateTime.UtcNow;
            group.TotalReserved -= cancelledListing.Quantity;
            group.TotalAvailable += cancelledListing.Quantity;
            group.UpdatedAt = DateTime.UtcNow;
            _context.ClearanceListings.Remove(cancelledListing);
        }
        else
        {
            cancelledListing.Status = ListingStatus.Open;
            cancelledListing.UpdatedAt = DateTime.UtcNow;
            group.TotalReserved -= cancelledListing.Quantity;
            group.TotalAvailable += cancelledListing.Quantity;
            group.UpdatedAt = DateTime.UtcNow;
        }
    }
}
