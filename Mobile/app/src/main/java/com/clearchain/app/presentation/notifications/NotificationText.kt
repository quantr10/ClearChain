package com.clearchain.app.presentation.notifications

import android.content.Context
import androidx.annotation.StringRes
import com.clearchain.app.R
import com.clearchain.app.domain.model.AppNotification
import com.clearchain.app.domain.model.NotificationFacts
import com.clearchain.app.presentation.components.quantityText
import com.clearchain.app.presentation.dispute.NgoDisputeReason

/** A notification's title and body, ready to show. */
data class NotificationText(val title: String, val body: String)

/** The values of the `outcome` fact, from the reader's side. */
private object NotificationOutcome {
    const val FOR_YOU = "for_you"
    const val FOR_OTHER = "for_other"
    const val DISMISSED = "dismissed"
}

/**
 * A notification's title and body in the app's language, written from its [type] and [facts]. When the app can't
 * write it (a type it doesn't know, no facts, or facts missing what the wording needs), it falls back to the
 * server's stored English [storedTitle] and [storedBody] with their leading emoji removed.
 *
 * Not a composable, so the push service can write a phone alert with it; pass an application context, which
 * resolves strings in the app's language.
 */
fun notificationText(
    context: Context,
    type: String,
    facts: NotificationFacts?,
    storedTitle: String,
    storedBody: String
): NotificationText {
    val kind = NotificationKind.of(type)
    val written = if (kind != null && facts != null) NotificationWriter(context, facts).write(kind) else null
    return written ?: NotificationText(stripLeadingEmoji(storedTitle), stripLeadingEmoji(storedBody))
}

/** This row's title and body; see [notificationText]. */
fun AppNotification.text(context: Context): NotificationText = notificationText(context, type, facts, title, body)

/**
 * [text] without its leading emoji and the space after them: "🆕 New Food Available!" becomes "New Food Available!".
 * Text that doesn't start with one comes back unchanged.
 */
fun stripLeadingEmoji(text: String): String {
    var index = 0
    while (index < text.length) {
        val codePoint = text.codePointAt(index)
        val type = Character.getType(codePoint)
        val isEmojiPart = type == Character.OTHER_SYMBOL.toInt() ||
            type == Character.SURROGATE.toInt() ||
            codePoint == VARIATION_SELECTOR ||
            codePoint == ZERO_WIDTH_JOINER
        if (!isEmojiPart) break
        index += Character.charCount(codePoint)
    }
    return text.substring(index).trimStart()
}

/** Makes the preceding character an emoji, as in "⚠️". */
private const val VARIATION_SELECTOR = 0xFE0F

/** Joins two emoji into one. */
private const val ZERO_WIDTH_JOINER = 0x200D

/** Writes one notification from its facts; each `write` returns null when a fact the wording needs is missing. */
private class NotificationWriter(private val context: Context, private val facts: NotificationFacts) {

    private val items: String? = facts.itemNames.joinToString(", ").takeIf { it.isNotBlank() }

    private val quantity: String? = facts.quantity?.let { quantityText(context, it, facts.unit.orEmpty()) }

    private fun string(@StringRes id: Int, vararg args: Any): String = context.getString(id, *args)

    /** The other side's name, or [fallback] ("Grocery store", "NGO") when it's blank. */
    private fun party(@StringRes fallback: Int): String = facts.party?.takeIf { it.isNotBlank() } ?: string(fallback)

    /** The organization's type in words, or null when the fact is missing or unknown. */
    private fun organizationType(): String? = when (facts.organizationType) {
        "grocery" -> string(R.string.notif_org_grocery)
        "ngo" -> string(R.string.notif_org_ngo)
        else -> null
    }

    private fun text(@StringRes title: Int, body: String) = NotificationText(string(title), body)

    fun write(kind: NotificationKind): NotificationText? = when (kind) {
        NotificationKind.REQUEST_CREATED -> items?.let {
            text(R.string.notif_title_request_new, string(R.string.notif_body_request_new, party(R.string.label_ngo_party), it))
        }
        NotificationKind.REQUEST_APPROVED -> items?.let {
            text(
                R.string.notif_title_request_approved,
                string(R.string.notif_body_request_approved, party(R.string.label_grocery_party), it)
            )
        }
        NotificationKind.REQUEST_READY -> items?.let {
            text(
                R.string.notif_title_request_ready,
                string(R.string.notif_body_request_ready, party(R.string.label_grocery_party), it)
            )
        }
        NotificationKind.REQUEST_COMPLETED -> items?.let {
            text(
                R.string.notif_title_request_picked_up,
                string(R.string.notif_body_request_picked_up, party(R.string.label_ngo_party), it)
            )
        }
        NotificationKind.REQUEST_REJECTED -> items?.let {
            val grocery = party(R.string.label_grocery_party)
            if (facts.cause == NotificationCause.ACCOUNT_CLOSED) {
                text(R.string.notif_title_request_cancelled, string(R.string.notif_body_request_rejected_closed, grocery, it))
            } else {
                text(R.string.notif_title_request_rejected, string(R.string.notif_body_request_rejected, grocery, it))
            }
        }
        NotificationKind.REQUEST_CANCELLED -> items?.let {
            val body = when (facts.cause) {
                NotificationCause.ACCOUNT_CLOSED -> R.string.notif_body_request_cancelled_closed
                NotificationCause.NO_ANSWER -> R.string.notif_body_request_cancelled_no_answer
                else -> R.string.notif_body_request_cancelled
            }
            text(R.string.notif_title_request_cancelled, string(body, party(R.string.label_ngo_party), it))
        }
        NotificationKind.REQUEST_AUTO_CANCELLED -> items?.let {
            text(
                R.string.notif_title_request_cancelled,
                string(R.string.notif_body_request_auto_cancelled, party(R.string.label_grocery_party), it)
            )
        }
        NotificationKind.INVENTORY_ADDED -> items?.let {
            val body = if (facts.itemNames.size == 1 && quantity != null) {
                string(R.string.notif_body_inventory_added_one, quantity, it)
            } else {
                string(R.string.notif_body_inventory_added, it)
            }
            text(R.string.notif_title_inventory_added, body)
        }
        NotificationKind.NEW_LISTING -> whenBoth(items, quantity) { names, amount ->
            text(
                R.string.notif_title_new_food,
                string(R.string.notif_body_new_food, party(R.string.label_grocery_party), amount, names)
            )
        }
        NotificationKind.LISTING_CREATED -> whenBoth(items, quantity) { names, amount ->
            text(R.string.notif_title_listing_posted, string(R.string.notif_body_listing_posted, amount, names))
        }
        NotificationKind.LISTING_EXPIRING -> whenBoth(items, facts.days) { names, days ->
            text(
                R.string.notif_title_listing_expiring,
                context.resources.getQuantityString(R.plurals.notif_body_listing_expiring, days, days, names)
            )
        }
        NotificationKind.LISTING_EXPIRED -> items?.let {
            text(R.string.notif_title_listing_expired, string(R.string.notif_body_listing_expired, it))
        }
        NotificationKind.INVENTORY_EXPIRING -> whenBoth(items, facts.days) { names, days ->
            quantity?.let { amount ->
                text(
                    R.string.notif_title_food_expiring,
                    context.resources.getQuantityString(R.plurals.notif_body_food_expiring, days, days, amount, names)
                )
            }
        }
        NotificationKind.INVENTORY_EXPIRED -> items?.let {
            text(R.string.notif_title_food_expired, string(R.string.notif_body_food_expired, it))
        }
        NotificationKind.WELCOME -> when (facts.organizationType) {
            "grocery" -> text(R.string.notif_title_welcome, string(R.string.notif_body_welcome_grocery))
            "ngo" -> text(R.string.notif_title_welcome, string(R.string.notif_body_welcome_ngo))
            else -> null
        }
        NotificationKind.NEW_REGISTRATION -> registration(R.string.notif_title_new_registration, R.string.notif_body_new_registration)
        NotificationKind.RESUBMITTED -> registration(R.string.notif_title_resubmitted, R.string.notif_body_resubmitted)
        NotificationKind.VERIFIED -> text(R.string.notif_title_verified, string(R.string.notif_body_verified))
        NotificationKind.NOT_VERIFIED -> {
            val note = facts.note?.takeIf { it.isNotBlank() }
            val body = if (note != null) {
                string(R.string.notif_body_not_verified_reason, note)
            } else {
                string(R.string.notif_body_not_verified)
            }
            text(R.string.notif_title_not_verified, body)
        }
        NotificationKind.NEW_DISPUTE -> whenBoth(items, facts.reason) { names, reason ->
            text(
                R.string.notif_title_new_dispute,
                string(
                    R.string.notif_body_new_dispute,
                    party(R.string.label_ngo_party),
                    names,
                    NgoDisputeReason.label(context, reason)
                )
            )
        }
        NotificationKind.DISPUTE_RESOLVED -> items?.let { disputeResolved(it) }
    }

    /** A new or resubmitted organization: its name (or its type's fallback) and its type in words. */
    private fun registration(@StringRes title: Int, @StringRes body: Int): NotificationText? {
        val type = organizationType() ?: return null
        val fallback = if (facts.organizationType == "grocery") R.string.label_grocery_party else R.string.label_ngo_party
        return text(title, string(body, party(fallback), type))
    }

    /** The outcome from the reader's side, plus the admin's note on a line of its own. */
    private fun disputeResolved(names: String): NotificationText? {
        val outcome = when (facts.outcome) {
            NotificationOutcome.FOR_YOU -> string(R.string.notif_body_report_for_you, names)
            NotificationOutcome.FOR_OTHER -> {
                // Whose favour it went in can't be named without the other side's name.
                val other = facts.party?.takeIf { it.isNotBlank() } ?: return null
                string(R.string.notif_body_report_for_other, names, other)
            }
            NotificationOutcome.DISMISSED -> string(R.string.notif_body_report_dismissed, names)
            else -> return null
        }
        val note = facts.note?.takeIf { it.isNotBlank() }
        val body = if (note != null) outcome + "\n" + string(R.string.notif_body_admin_note, note) else outcome
        return text(R.string.notif_title_report_closed, body)
    }

    private inline fun <A : Any, B : Any> whenBoth(a: A?, b: B?, block: (A, B) -> NotificationText?): NotificationText? =
        if (a != null && b != null) block(a, b) else null
}
