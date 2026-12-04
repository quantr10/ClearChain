package com.clearchain.app.util

import android.net.Uri

/**
 * The link a QR label holds, `clearchain://inventory/{itemId}`. The app opens it on item details, from its own
 * scanner or from a phone camera that offers the link.
 */
object InventoryLabelLink {
    /** The navigation deep-link pattern for item details. */
    const val PATTERN = "clearchain://inventory/{itemId}"

    private const val SCHEME = "clearchain"
    private const val HOST = "inventory"
    private val ItemId = Regex("^[0-9a-fA-F]{8}-([0-9a-fA-F]{4}-){3}[0-9a-fA-F]{12}$")

    /** The label's link for [itemId]. */
    fun uri(itemId: String): String = "$SCHEME://$HOST/$itemId"

    /**
     * The item id, lower-cased, when [raw] is a label's link with a UUID; null for anything else: plain text, another
     * scheme or host, a missing or extra path segment, or an id that isn't a UUID.
     */
    fun parse(raw: String): String? {
        val uri = runCatching { Uri.parse(raw.trim()) }.getOrNull() ?: return null
        if (!uri.scheme.equals(SCHEME, ignoreCase = true) || !uri.host.equals(HOST, ignoreCase = true)) return null
        val segments = uri.pathSegments
        if (segments.size != 1) return null
        return segments[0].takeIf { ItemId.matches(it) }?.lowercase()
    }
}
