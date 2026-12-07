package com.clearchain.app.presentation.help

import androidx.annotation.StringRes
import com.clearchain.app.R
import com.clearchain.app.domain.model.OrganizationType

/** One question and its answer. */
data class FaqItem(@StringRes val question: Int, @StringRes val answer: Int)

/** A titled group of questions. */
data class FaqGroup(@StringRes val title: Int, val items: List<FaqItem>)

private val GroceryGroups = listOf(
    FaqGroup(
        R.string.faq_group_listings,
        listOf(
            FaqItem(R.string.faq_grocery_post_q, R.string.faq_grocery_post_a),
            FaqItem(R.string.faq_grocery_edit_q, R.string.faq_grocery_edit_a),
            FaqItem(R.string.faq_grocery_expiry_q, R.string.faq_grocery_expiry_a)
        )
    ),
    FaqGroup(
        R.string.faq_group_requests,
        listOf(
            FaqItem(R.string.faq_grocery_requests_q, R.string.faq_grocery_requests_a),
            FaqItem(R.string.faq_grocery_no_answer_q, R.string.faq_grocery_no_answer_a),
            FaqItem(R.string.faq_grocery_messages_q, R.string.faq_grocery_messages_a),
            FaqItem(R.string.faq_grocery_report_q, R.string.faq_grocery_report_a)
        )
    )
)

private val NgoGroups = listOf(
    FaqGroup(
        R.string.faq_group_finding_food,
        listOf(
            FaqItem(R.string.faq_ngo_find_q, R.string.faq_ngo_find_a),
            FaqItem(R.string.faq_ngo_save_q, R.string.faq_ngo_save_a),
            FaqItem(R.string.faq_ngo_request_q, R.string.faq_ngo_request_a)
        )
    ),
    FaqGroup(
        R.string.faq_group_pickups,
        listOf(
            FaqItem(R.string.faq_ngo_after_q, R.string.faq_ngo_after_a),
            FaqItem(R.string.faq_ngo_cancel_q, R.string.faq_ngo_cancel_a),
            FaqItem(R.string.faq_ngo_confirm_q, R.string.faq_ngo_confirm_a),
            FaqItem(R.string.faq_ngo_report_q, R.string.faq_ngo_report_a)
        )
    ),
    FaqGroup(
        R.string.faq_group_inventory,
        listOf(
            FaqItem(R.string.faq_ngo_inventory_q, R.string.faq_ngo_inventory_a),
            FaqItem(R.string.faq_ngo_distribute_q, R.string.faq_ngo_distribute_a),
            FaqItem(R.string.faq_ngo_qr_q, R.string.faq_ngo_qr_a)
        )
    )
)

private val AdminGroups = listOf(
    FaqGroup(
        R.string.faq_group_verifying,
        listOf(
            FaqItem(R.string.faq_admin_verify_q, R.string.faq_admin_verify_a),
            FaqItem(R.string.faq_admin_batch_q, R.string.faq_admin_batch_a)
        )
    ),
    FaqGroup(
        R.string.faq_group_disputes,
        listOf(
            FaqItem(R.string.faq_admin_disputes_where_q, R.string.faq_admin_disputes_where_a),
            FaqItem(R.string.faq_admin_disputes_resolve_q, R.string.faq_admin_disputes_resolve_a)
        )
    )
)

/** "Your account": verification and the organization's details only for groceries and NGOs, the rest for all. */
private fun accountGroup(role: OrganizationType?): FaqGroup {
    val transacts = role == OrganizationType.GROCERY || role == OrganizationType.NGO
    return FaqGroup(
        R.string.faq_group_account,
        listOfNotNull(
            FaqItem(R.string.faq_account_verification_q, R.string.faq_account_verification_a).takeIf { transacts },
            FaqItem(R.string.faq_account_alerts_q, R.string.faq_account_alerts_a),
            FaqItem(R.string.faq_account_language_q, R.string.faq_account_language_a),
            FaqItem(R.string.faq_account_details_q, R.string.faq_account_details_a).takeIf { transacts },
            FaqItem(R.string.faq_account_password_q, R.string.faq_account_password_a),
            FaqItem(R.string.faq_account_delete_q, R.string.faq_account_delete_a)
        )
    )
}

/**
 * The reader's role's groups, then "Your account". Only "Your account" when the role is null. An organization on
 * Pending review gets the same list, which tells it what it can do once it's verified.
 */
fun faqGroupsFor(role: OrganizationType?): List<FaqGroup> {
    val roleGroups = when (role) {
        OrganizationType.GROCERY -> GroceryGroups
        OrganizationType.NGO -> NgoGroups
        OrganizationType.ADMIN -> AdminGroups
        null -> emptyList()
    }
    return roleGroups + accountGroup(role)
}
