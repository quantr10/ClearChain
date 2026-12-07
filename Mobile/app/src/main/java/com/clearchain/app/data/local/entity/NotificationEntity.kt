package com.clearchain.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.clearchain.app.data.remote.dto.toDomain
import com.clearchain.app.data.remote.dto.toDto
import com.clearchain.app.domain.model.AppNotification

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val type: String,
    val title: String,
    val body: String,
    val relatedId: String? = null,
    /** The server's facts as JSON; null for rows written before facts existed. */
    val factsJson: String? = null,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

fun NotificationEntity.toDomain() = AppNotification(
    id = id,
    type = type,
    title = title,
    body = body,
    relatedId = relatedId,
    facts = factsJson.toFactsDto()?.toDomain(),
    isRead = isRead,
    createdAt = createdAt.toString()
)

fun AppNotification.toEntity() = NotificationEntity(
    id = id,
    type = type,
    title = title,
    body = body,
    relatedId = relatedId,
    factsJson = facts?.toDto()?.toJson(),
    isRead = isRead,
    createdAt = createdAt.toLongOrNull() ?: System.currentTimeMillis()
)
