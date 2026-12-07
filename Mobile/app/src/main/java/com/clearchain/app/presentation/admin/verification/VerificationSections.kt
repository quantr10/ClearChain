package com.clearchain.app.presentation.admin.verification

import androidx.annotation.StringRes
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.clearchain.app.R
import com.clearchain.app.domain.model.Organization
import com.clearchain.app.domain.model.VerificationStatus
import com.clearchain.app.presentation.components.ListSectionHeading
import com.clearchain.app.ui.theme.StatusColors

/** The Verify queue's sections, in the order they show: what's waiting first, then the decided. */
enum class VerificationSection(
    @StringRes val label: Int,
    val icon: ImageVector,
    val status: VerificationStatus
) {
    WAITING(R.string.verify_section_waiting, Icons.Default.PendingActions, VerificationStatus.PENDING),
    APPROVED(R.string.verify_status_approved, Icons.Default.Verified, VerificationStatus.APPROVED),
    REJECTED(R.string.status_rejected, Icons.Default.Block, VerificationStatus.REJECTED)
}

/** The heading icon's tint: the status colour of what's waiting or approved, plain grey for the rejected. */
@Composable
private fun VerificationSection.tint(): Color = when (this) {
    VerificationSection.WAITING -> StatusColors.Pending
    VerificationSection.APPROVED -> StatusColors.Available
    VerificationSection.REJECTED -> MaterialTheme.colorScheme.onSurfaceVariant
}

/**
 * [organizations] grouped by verification status into [VerificationSection]s: each non-empty section as a
 * [ListSectionHeading] item, then one [row] item per organization (key: its id), each section keeping the list's
 * order.
 */
fun LazyListScope.verificationSectionItems(
    organizations: List<Organization>,
    row: @Composable (Organization) -> Unit
) {
    val grouped = organizations.groupBy { it.verificationStatus }
    VerificationSection.entries.forEach { section ->
        val sectionOrgs = grouped[section.status] ?: return@forEach
        item(key = "section_${section.name}") {
            ListSectionHeading(
                icon = section.icon,
                iconTint = section.tint(),
                label = stringResource(section.label),
                count = sectionOrgs.size,
                countLabel = R.plurals.n_organizations
            )
        }
        items(sectionOrgs, key = { it.id }) { org -> row(org) }
    }
}
