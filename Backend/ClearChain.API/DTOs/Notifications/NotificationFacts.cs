using System.Text.Json;
using System.Text.Json.Serialization;

namespace ClearChain.API.DTOs.Notifications;

/// <summary>
/// One notification's facts. The app writes the title and body from them in its own language, so
/// nothing here is display text, apart from names and notes people typed.
/// </summary>
public class NotificationFacts
{
    /// <summary>
    /// The food: every item of a request, or the one product of a listing or inventory item.
    /// </summary>
    public List<string>? ItemNames { get; set; }

    /// <summary>
    /// A listing's or inventory item's quantity, or the one item's quantity added to inventory.
    /// </summary>
    public decimal? Quantity { get; set; }

    /// <summary>The unit as stored, which goes with <see cref="Quantity"/>.</summary>
    public string? Unit { get; set; }

    /// <summary>
    /// The other organization's name: the NGO, grocery, registering organization or reporting NGO.
    /// </summary>
    public string? Party { get; set; }

    /// <summary>Days until expiry, for the expiring-soon types.</summary>
    public int? Days { get; set; }

    /// <summary>grocery | ngo, for welcome and the two registration alerts.</summary>
    public string? OrganizationType { get; set; }

    /// <summary>A dispute reason key from DisputeReasons, never its label.</summary>
    public string? Reason { get; set; }

    /// <summary>A dispute outcome from the recipient's side: for_you | for_other | dismissed.</summary>
    public string? Outcome { get; set; }

    /// <summary>Free text an admin typed: the rejection reason, or the resolution note.</summary>
    public string? Note { get; set; }

    /// <summary>
    /// Why a request ended, when the type alone doesn't say: account_closed | no_answer.
    /// </summary>
    public string? Cause { get; set; }

    /// <summary>camelCase, nulls left out: the shape of the column and of the push's facts entry.</summary>
    public static readonly JsonSerializerOptions JsonOptions = new(JsonSerializerDefaults.Web)
    {
        DefaultIgnoreCondition = JsonIgnoreCondition.WhenWritingNull
    };

    /// <summary>These facts as JSON, for the column and the push.</summary>
    public string ToJson() => JsonSerializer.Serialize(this, JsonOptions);

    /// <summary>Facts read back from JSON; null for null, blank or unreadable text.</summary>
    public static NotificationFacts? FromJson(string? json)
    {
        if (string.IsNullOrWhiteSpace(json)) return null;

        try
        {
            return JsonSerializer.Deserialize<NotificationFacts>(json, JsonOptions);
        }
        catch (JsonException)
        {
            return null;
        }
    }
}
