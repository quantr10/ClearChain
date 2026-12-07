package com.clearchain.app.presentation.admin.verification

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.clearchain.app.R
import com.clearchain.app.domain.model.Organization
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.VerificationStatus
import com.clearchain.app.presentation.components.AvatarImage
import com.clearchain.app.presentation.components.ClearChainCard
import com.clearchain.app.presentation.components.MenuRowTrailingIcon
import com.clearchain.app.ui.theme.CardAvatarSize
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.util.DateTimeUtils

/**
 * One organization in the Verify queue: its picture, its name, and one line with its type, its city and, while
 * it's waiting for review, when it signed up. The status is left to the section the row sits in. The whole row
 * opens the review ([onOpen]) and is announced as "Open review".
 */
@Composable
fun OrganizationRow(organization: Organization, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val details = buildList {
        when (organization.type) {
            OrganizationType.GROCERY -> add(stringResource(R.string.role_grocery))
            OrganizationType.NGO -> add(stringResource(R.string.role_ngo))
            OrganizationType.ADMIN -> add(stringResource(R.string.role_admin))
        }
        organization.location.takeIf { it.isNotBlank() }?.let { add(it) }
        if (organization.verificationStatus == VerificationStatus.PENDING) {
            add(stringResource(R.string.verify_row_signed_up, DateTimeUtils.formatDate(organization.createdAt)))
        }
    }.joinToString(" · ")

    ClearChainCard(
        modifier = modifier,
        onClick = onOpen,
        onClickLabel = stringResource(R.string.cd_open_review)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(CardPadding),
            horizontalArrangement = Arrangement.spacedBy(CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarImage(
                imageUrl = organization.profilePictureUrl,
                name = organization.name,
                size = CardAvatarSize,
                modifier = Modifier.clearAndSetSemantics {}
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(LabelGap)) {
                Text(
                    text = organization.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            MenuRowTrailingIcon(Icons.Default.ChevronRight)
        }
    }
}
