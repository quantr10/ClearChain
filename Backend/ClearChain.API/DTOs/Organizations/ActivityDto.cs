namespace ClearChain.API.DTOs.Organizations;

/// <summary>
/// One row of an organization's activity, as facts. The app writes the sentence in its own
/// language, so nothing here is display text.
/// </summary>
public class ActivityDto
{
    public string Id { get; set; } = string.Empty;

    /// <summary>What the row is about: listing | request | inventory.</summary>
    public string Kind { get; set; } = string.Empty;

    /// <summary>The food: every item of a request, or the one product of a listing or inventory row.</summary>
    public List<string> ItemNames { get; set; } = new();

    /// <summary>Listing and inventory rows: the listing's quantity now, or the inventory item's.</summary>
    public decimal? Quantity { get; set; }

    /// <summary>Listing and inventory rows: the unit as stored.</summary>
    public string? Unit { get; set; }

    /// <summary>Request rows: the other side's name (the NGO for a grocery, the grocery for an NGO).</summary>
    public string? PartyName { get; set; }

    /// <summary>Request rows: the request's status now, lowercased (pending … rejected).</summary>
    public string? Status { get; set; }

    /// <summary>ISO-8601 timestamp used for sorting and display.</summary>
    public string Timestamp { get; set; } = string.Empty;

    public string? RelatedId { get; set; }
}
