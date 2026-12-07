package com.clearchain.app.data.remote.dto

import com.clearchain.app.data.local.entity.toJson
import com.clearchain.app.domain.model.NotificationFacts
import kotlinx.serialization.Serializable

@Serializable
data class NotificationData(
    val id: String,
    val type: String,
    val title: String,
    val body: String,
    val relatedId: String? = null,
    /** What the app writes the notification from; null for rows written before facts existed. */
    val facts: NotificationFactsDto? = null,
    val isRead: Boolean = false,
    val createdAt: String
)

/**
 * A notification's facts as the server sends them. Every field is nullable because the SignalR client parses with
 * Gson, which ignores Kotlin defaults.
 */
@Serializable
data class NotificationFactsDto(
    val itemNames: List<String>? = null,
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

/** The facts with blank names dropped and the rest trimmed. */
fun NotificationFactsDto.toDomain() = NotificationFacts(
    itemNames = itemNames.orEmpty().map { it.trim() }.filter { it.isNotEmpty() },
    quantity = quantity,
    unit = unit,
    party = party,
    days = days,
    organizationType = organizationType,
    reason = reason,
    outcome = outcome,
    note = note,
    cause = cause
)

/** The facts in the server's shape, for storing in Room. */
fun NotificationFacts.toDto() = NotificationFactsDto(
    itemNames = itemNames,
    quantity = quantity,
    unit = unit,
    party = party,
    days = days,
    organizationType = organizationType,
    reason = reason,
    outcome = outcome,
    note = note,
    cause = cause
)

@Serializable
data class NotificationListResponse(
    val message: String = "",
    val data: List<NotificationData> = emptyList(),
    val unreadCount: Int = 0,
    val totalPages: Int = 1,
    /** How long the server keeps a notification — the window this list was drawn from. */
    val retentionDays: Int = 30
)

/**
 * Server timestamps arrive in .NET's round-trip ("o") format; Room stores epoch millis.
 * Falls back to "now" so a notification with an unreadable timestamp still reaches the
 * inbox rather than being dropped.
 */
private fun String?.toEpochMillis(): Long? {
    if (this.isNullOrBlank()) return null
    return runCatching { java.time.Instant.parse(this).toEpochMilli() }
        .recoverCatching { java.time.OffsetDateTime.parse(this).toInstant().toEpochMilli() }
        .recoverCatching { java.time.LocalDateTime.parse(this).toInstant(java.time.ZoneOffset.UTC).toEpochMilli() }
        .getOrNull()
}

fun NotificationData.toEntity() = com.clearchain.app.data.local.entity.NotificationEntity(
    id = id,
    type = type,
    title = title,
    body = body,
    relatedId = relatedId,
    factsJson = facts?.toJson(),
    isRead = isRead,
    createdAt = createdAt.toEpochMillis() ?: System.currentTimeMillis()
)
