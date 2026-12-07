package com.clearchain.app.domain.model

/**
 * The facts a notification is written from, in the app's language. Names and notes are as people typed them;
 * everything else is a value or a key: [outcome] is `for_you`, `for_other` or `dismissed` from the reader's side,
 * and [cause] is `account_closed` or `no_answer` when a request's type alone doesn't say why it ended.
 */
data class NotificationFacts(
    /** The food: every item of a request, or the one product of a listing or inventory item. */
    val itemNames: List<String> = emptyList(),
    /** A listing's or inventory item's quantity, or the one item's quantity added to inventory. */
    val quantity: Double? = null,
    /** The unit as stored, which goes with [quantity]. */
    val unit: String? = null,
    /** The other organization's name. */
    val party: String? = null,
    /** Days until expiry, for the expiring-soon types. */
    val days: Int? = null,
    /** `grocery` or `ngo`, for welcome and the registration alerts. */
    val organizationType: String? = null,
    /** A dispute reason key. */
    val reason: String? = null,
    val outcome: String? = null,
    /** Free text an admin typed: a rejection reason or a resolution note. */
    val note: String? = null,
    val cause: String? = null
)
