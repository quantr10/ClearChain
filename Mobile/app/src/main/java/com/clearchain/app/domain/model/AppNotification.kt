package com.clearchain.app.domain.model

data class AppNotification(
    val id: String,
    val type: String,
    val title: String,
    val body: String,
    val relatedId: String?,
    /** What the app writes the title and body from; null for rows written before facts existed. */
    val facts: NotificationFacts? = null,
    val isRead: Boolean,
    val createdAt: String
)
