package com.clearchain.app.data.local.entity

import com.clearchain.app.data.remote.dto.NotificationFactsDto
import kotlinx.serialization.json.Json

/** Reads and writes the facts column; unknown keys from a newer server are ignored. */
private val FactsJson = Json { ignoreUnknownKeys = true }

/** These facts as the JSON Room stores. */
fun NotificationFactsDto.toJson(): String = FactsJson.encodeToString(NotificationFactsDto.serializer(), this)

/** Facts read back from JSON: from Room, or from a push's `facts` entry. Null for null, blank or unreadable text. */
fun String?.toFactsDto(): NotificationFactsDto? {
    if (isNullOrBlank()) return null
    return runCatching { FactsJson.decodeFromString(NotificationFactsDto.serializer(), this) }.getOrNull()
}
