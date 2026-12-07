namespace ClearChain.Domain.Entities;

public class Notification
{
    public Guid Id { get; set; }
    public Guid RecipientId { get; set; }
    public string Type { get; set; } = string.Empty;   // new_listing, request_update, expiry_reminder, etc.
    public string Title { get; set; } = string.Empty;
    public string Body { get; set; } = string.Empty;
    public string? RelatedId { get; set; }       // ID of related entity (listing, request, etc.)

    /// <summary>
    /// The facts the app writes the notification from, as JSON; null for rows written before facts existed.
    /// </summary>
    public string? Facts { get; set; }

    public bool IsRead { get; set; } = false;
    public DateTime CreatedAt { get; set; }
}
