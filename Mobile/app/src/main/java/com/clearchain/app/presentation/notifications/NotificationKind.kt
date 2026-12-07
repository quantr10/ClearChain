package com.clearchain.app.presentation.notifications

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.clearchain.app.R
import com.clearchain.app.domain.model.AppNotification
import com.clearchain.app.presentation.navigation.Screen

/**
 * Every notification type the server sends, with its icon. The keys match the `type` values in
 * `PushNotificationService`; a type missing here is shown with its stored text and opens nothing.
 */
enum class NotificationKind(val key: String, val icon: ImageVector) {
    REQUEST_CREATED("pickup_request_created", Icons.Default.AddShoppingCart),
    REQUEST_APPROVED("pickup_approved", Icons.Default.ThumbUp),
    REQUEST_READY("pickup_ready", Icons.Default.ShoppingBag),
    REQUEST_COMPLETED("pickup_completed", Icons.Default.TaskAlt),
    REQUEST_REJECTED("pickup_rejected", Icons.Default.Cancel),
    REQUEST_CANCELLED("pickup_cancelled", Icons.Default.Cancel),
    REQUEST_AUTO_CANCELLED("pickup_request_auto_cancelled", Icons.Default.EventBusy),
    INVENTORY_ADDED("inventory_added", Icons.Default.Inventory2),
    NEW_LISTING("new_listing", Icons.Default.LocalGroceryStore),
    LISTING_CREATED("listing_created", Icons.Default.AddCircle),
    LISTING_EXPIRING("listing_expiring_soon", Icons.Default.Timer),
    LISTING_EXPIRED("listing_expired", Icons.Default.TimerOff),
    INVENTORY_EXPIRING("inventory_expiring_soon", Icons.Default.Timer),
    INVENTORY_EXPIRED("inventory_expired", Icons.Default.TimerOff),
    WELCOME("welcome", Icons.Default.Eco),
    NEW_REGISTRATION("new_registration", Icons.Default.PersonAdd),
    RESUBMITTED("organization_resubmitted", Icons.Default.PersonAdd),
    VERIFIED("verification_approved", Icons.Default.Verified),
    NOT_VERIFIED("verification_rejected", Icons.Default.ErrorOutline),
    NEW_DISPUTE("new_dispute", Icons.Default.Gavel),
    DISPUTE_RESOLVED("dispute_resolved", Icons.Default.Gavel);

    companion object {
        /** The kind for a server `type`, or null for one the app doesn't know. */
        fun of(type: String): NotificationKind? = entries.find { it.key == type }
    }
}

/** The values of the `cause` fact. */
object NotificationCause {
    const val ACCOUNT_CLOSED = "account_closed"
    const val NO_ANSWER = "no_answer"
}

/** The row's icon: its kind's, an unanswered request's calendar, or the bell for a type the app doesn't know. */
fun AppNotification.icon(): ImageVector = when {
    facts?.cause == NotificationCause.NO_ANSWER -> Icons.Default.EventBusy
    else -> NotificationKind.of(type)?.icon ?: Icons.Default.Notifications
}

/** Where a notification opens, and how the control that opens it is named. */
data class NotificationDestination(
    val route: String,
    /** Opens through `navigateToTab` rather than `navigate`. */
    val isTab: Boolean,
    @StringRes val clickLabel: Int,
    /** The `%1$s` of [clickLabel] (`cd_open_tab`), or null. */
    @StringRes val clickLabelArg: Int? = null
)

/**
 * Where a notification of [type] about [relatedId] opens: the request, listing or inventory item it's about, a tab,
 * Account details or Help. Null for a type the app doesn't know, or when the id it needs is missing.
 */
fun notificationDestination(type: String, relatedId: String?): NotificationDestination? {
    val id = relatedId?.takeIf { it.isNotBlank() }
    return when (NotificationKind.of(type)) {
        NotificationKind.REQUEST_CREATED, NotificationKind.REQUEST_APPROVED, NotificationKind.REQUEST_READY,
        NotificationKind.REQUEST_COMPLETED, NotificationKind.REQUEST_REJECTED, NotificationKind.REQUEST_CANCELLED,
        NotificationKind.REQUEST_AUTO_CANCELLED, NotificationKind.NEW_DISPUTE, NotificationKind.DISPUTE_RESOLVED ->
            id?.let { NotificationDestination(Screen.RequestDetail.createRoute(it), false, R.string.cd_open_request_details) }

        NotificationKind.NEW_LISTING, NotificationKind.LISTING_CREATED, NotificationKind.LISTING_EXPIRING,
        NotificationKind.LISTING_EXPIRED ->
            id?.let { NotificationDestination(Screen.ListingDetail.createRoute(it), false, R.string.cd_open_listing_details) }

        NotificationKind.INVENTORY_EXPIRING, NotificationKind.INVENTORY_EXPIRED ->
            id?.let { NotificationDestination(Screen.InventoryDetail.createRoute(it), false, R.string.cd_open_inventory_item) }

        NotificationKind.INVENTORY_ADDED ->
            NotificationDestination(Screen.Inventory.route, true, R.string.cd_open_tab, R.string.nav_inventory)

        NotificationKind.NEW_REGISTRATION, NotificationKind.RESUBMITTED ->
            NotificationDestination(Screen.Verification.route, true, R.string.cd_open_tab, R.string.nav_verify)

        NotificationKind.VERIFIED, NotificationKind.NOT_VERIFIED ->
            NotificationDestination(Screen.AccountDetail.route, false, R.string.cd_open_account_details)

        NotificationKind.WELCOME ->
            NotificationDestination(Screen.Help.route, false, R.string.cd_open_tab, R.string.label_help_faq)

        null -> null
    }
}

/** [notificationDestination] for this row. */
fun AppNotification.destination(): NotificationDestination? = notificationDestination(type, relatedId)
