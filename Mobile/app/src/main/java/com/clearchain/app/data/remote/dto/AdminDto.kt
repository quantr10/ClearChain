package com.clearchain.app.data.remote.dto

import android.annotation.SuppressLint
import com.clearchain.app.domain.model.AdminStats
import com.clearchain.app.domain.model.Organization
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.VerificationStatus
import kotlinx.serialization.Serializable

// ── Organization DTOs ────────────────────────────────────────────────────────

@SuppressLint("UnsafeOptInUsageError")
@Serializable
data class AdminOrganizationDto(
    val id: String,
    val name: String,
    val email: String,
    val type: String,
    val phone: String,
    val address: String,
    val location: String,
    val verified: Boolean,
    val verificationStatus: String,
    val createdAt: String,
    val documentUrl: String? = null,
    val documentMimeType: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val contactPerson: String? = null,
    val hours: String? = null,
    val description: String? = null,
    val profilePictureUrl: String? = null,
    val verificationNotes: String? = null,
    val state: String? = null,
    val zipCode: String? = null
)

@SuppressLint("UnsafeOptInUsageError")
@Serializable
data class OrganizationListResponse(
    val message: String,
    val data: List<AdminOrganizationDto>
)

@SuppressLint("UnsafeOptInUsageError")
@Serializable
data class OrganizationResponse(
    val message: String,
    val data: AdminOrganizationDto
)

@SuppressLint("UnsafeOptInUsageError")
@Serializable
data class RejectOrganizationBody(
    val reason: String? = null
)

// ── Stats DTO ────────────────────────────────────────────────────────────────

@SuppressLint("UnsafeOptInUsageError")
@Serializable
data class AdminStatsDto(
    // Organization stats
    val totalOrganizations: Int,
    val totalGroceries: Int,
    val totalNgos: Int,
    val pendingGroceries: Int = 0,
    val pendingNgos: Int = 0,

    // Listing stats
    val activeListings: Int,
    val reservedListings: Int,
    val expiredListings: Int = 0,

    // Pickup request stats
    val totalPickupRequests: Int,
    val pendingRequests: Int,
    val approvedRequests: Int,
    val readyRequests: Int,
    val completedRequests: Int,
    val cancelledRequests: Int
)

@SuppressLint("UnsafeOptInUsageError")
@Serializable
data class AdminStatsResponse(
    val message: String,
    val data: AdminStatsDto
)

// ── Domain mapping ───────────────────────────────────────────────────────────

fun AdminStatsDto.toDomain(): AdminStats {
    return AdminStats(
        totalOrganizations = totalOrganizations,
        totalGroceries = totalGroceries,
        totalNgos = totalNgos,
        pendingGroceries = pendingGroceries,
        pendingNgos = pendingNgos,
        activeListings = activeListings,
        reservedListings = reservedListings,
        expiredListings = expiredListings,
        totalPickupRequests = totalPickupRequests,
        pendingRequests = pendingRequests,
        approvedRequests = approvedRequests,
        readyRequests = readyRequests,
        completedRequests = completedRequests,
        cancelledRequests = cancelledRequests
    )
}

fun AdminOrganizationDto.toDomain(): Organization = Organization(
    id = id, name = name,
    type = when (type.uppercase()) {
        "GROCERY" -> OrganizationType.GROCERY
        "NGO" -> OrganizationType.NGO
        "ADMIN" -> OrganizationType.ADMIN
        else -> OrganizationType.NGO
    },
    email = email, phone = phone,
    address = address, location = location,
    verified = verified,
    verificationStatus = when (verificationStatus.uppercase()) {
        "APPROVED", "VERIFIED" -> VerificationStatus.APPROVED
        "REJECTED" -> VerificationStatus.REJECTED
        else -> VerificationStatus.PENDING
    },
    verificationNotes = verificationNotes,
    hours = hours, profilePictureUrl = profilePictureUrl, createdAt = createdAt,
    latitude = latitude,
    longitude = longitude,
    state = state,
    zipCode = zipCode,
    contactPerson = contactPerson,
    description = description,
    documentUrl = documentUrl,
    documentMimeType = documentMimeType
)
