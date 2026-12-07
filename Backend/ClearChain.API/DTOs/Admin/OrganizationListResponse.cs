namespace ClearChain.API.DTOs.Admin;

public class OrganizationListResponse
{
    public string Message { get; set; } = string.Empty;
    public List<OrganizationData> Data { get; set; } = new();
}

public class OrganizationData
{
    public string Id { get; set; } = string.Empty;
    public string Name { get; set; } = string.Empty;
    public string Email { get; set; } = string.Empty;
    public string Type { get; set; } = string.Empty;
    public string Phone { get; set; } = string.Empty;
    public string Address { get; set; } = string.Empty;
    public string Location { get; set; } = string.Empty;
    public bool Verified { get; set; }
    public string VerificationStatus { get; set; } = string.Empty;
    public string CreatedAt { get; set; } = string.Empty;
    public string? DocumentUrl { get; set; }
    public string? DocumentMimeType { get; set; }
    public string? ContactPerson { get; set; }
    public string? Hours { get; set; }
    public string? Description { get; set; }
    public string? ProfilePictureUrl { get; set; }
    public string? VerificationNotes { get; set; }
    public string? State { get; set; }
    public string? ZipCode { get; set; }
    public double? Latitude { get; set; }
    public double? Longitude { get; set; }
}
