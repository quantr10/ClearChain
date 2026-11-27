package com.clearchain.app.presentation.shared.requestdetail

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import com.clearchain.app.R
import com.clearchain.app.data.remote.api.PublicProfileData
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.PickupRequest
import com.clearchain.app.presentation.components.AvatarImage
import com.clearchain.app.presentation.components.CompactDetailRow
import com.clearchain.app.presentation.components.PartyContactRow
import com.clearchain.app.presentation.components.SectionCard
import com.clearchain.app.presentation.components.groceryLabel
import com.clearchain.app.presentation.components.ngoLabel
import com.clearchain.app.ui.theme.BorderWidth
import com.clearchain.app.ui.theme.CardAvatarSize
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.util.DateTimeUtils
import com.clearchain.app.util.dialPhone
import com.clearchain.app.util.mapsQuery
import com.clearchain.app.util.openInGoogleMaps

/**
 * Who, when and where for a pickup. The grocery and the NGO see the other party first (it opens their profile);
 * then the pickup time; for the NGO, the grocery's address (it opens directions), how far it is and its phone
 * (it dials); then the handling notes. A row with nothing to say is left out.
 */
@Composable
fun RequestPickupCard(
    request: PickupRequest,
    viewer: OrganizationType,
    groceryProfile: PublicProfileData?,
    onOpenProfile: (orgId: String) -> Unit
) {
    val context = LocalContext.current
    val isNgo = viewer == OrganizationType.NGO
    SectionCard(stringResource(R.string.request_pickup_title)) {
        if (viewer != OrganizationType.ADMIN) {
            val otherId = if (isNgo) request.groceryId else request.ngoId
            val otherName = if (isNgo) request.groceryLabel() else request.ngoLabel()
            val otherPicture = if (isNgo) request.groceryProfilePictureUrl else request.ngoProfilePictureUrl
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(R.string.cd_open_profile_of, otherName)) {
                        onOpenProfile(otherId)
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IconGap)
            ) {
                AvatarImage(
                    imageUrl = otherPicture,
                    name = otherName,
                    size = CardAvatarSize,
                    modifier = Modifier.clearAndSetSemantics {}
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = otherName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(if (isNgo) R.string.label_grocery_party else R.string.label_ngo_party),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(thickness = BorderWidth, color = MaterialTheme.colorScheme.outlineVariant)
        }

        CompactDetailRow(
            icon = Icons.Default.AccessTime,
            text = stringResource(
                R.string.label_date_at_time,
                DateTimeUtils.formatDate(request.pickupDate),
                request.pickupTime
            ),
            textColor = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (isNgo) {
            groceryProfile?.let { profile ->
                // Street (up to the first comma, in case the stored address already holds the city), city, state
                // and ZIP on one line, as Location & Hours writes it.
                val address = listOfNotNull(
                    profile.address?.substringBefore(',')?.trim()?.takeIf { it.isNotBlank() },
                    profile.location?.trim()?.takeIf { it.isNotBlank() },
                    profile.state?.trim()?.takeIf { it.isNotBlank() },
                    profile.zipCode?.trim()?.takeIf { it.isNotBlank() }
                ).joinToString(", ").takeIf { it.isNotBlank() }
                address?.let {
                    CompactDetailRow(
                        icon = Icons.Default.Place,
                        text = it,
                        textColor = MaterialTheme.colorScheme.primary,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable(onClickLabel = stringResource(R.string.action_get_directions)) {
                            openInGoogleMaps(context, mapsQuery(profile.latitude, profile.longitude, it))
                        }
                    )
                }
            }
            request.distanceKm?.let { km ->
                CompactDetailRow(
                    icon = Icons.Default.NearMe,
                    text = stringResource(R.string.label_km_away, km),
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            groceryProfile?.phone?.takeIf { it.isNotBlank() }?.let { phone ->
                CompactDetailRow(
                    icon = Icons.Default.Phone,
                    text = phone,
                    textColor = MaterialTheme.colorScheme.primary,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(
                        onClickLabel = stringResource(R.string.cd_call_named, request.groceryLabel())
                    ) { dialPhone(context, phone) }
                )
            }
        }

        val notes = buildList {
            if (request.requiresRefrigeration) add(stringResource(R.string.note_needs_refrigeration))
            if (request.isFragile) add(stringResource(R.string.note_fragile_items))
            if (request.isHeavy) add(stringResource(R.string.note_heavy_load))
            request.notes?.takeIf { it.isNotBlank() }?.let { add(it) }
        }
        if (notes.isNotEmpty()) {
            CompactDetailRow(
                icon = Icons.AutoMirrored.Filled.StickyNote2,
                text = notes.joinToString(" · "),
                textColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** The admin's view of who a pickup is between: the NGO, then the grocery, each with mail and call buttons. */
@Composable
fun RequestPartiesCard(request: PickupRequest, onOpenProfile: (orgId: String) -> Unit) {
    SectionCard(stringResource(R.string.request_parties_title), contentSpacing = ListGap) {
        PartyContactRow(
            role = stringResource(R.string.label_ngo_party),
            name = request.ngoLabel(),
            avatarUrl = request.ngoProfilePictureUrl,
            email = request.ngoEmail,
            phone = request.ngoPhone,
            onOpenProfile = { onOpenProfile(request.ngoId) }
        )
        PartyContactRow(
            role = stringResource(R.string.label_grocery_party),
            name = request.groceryLabel(),
            avatarUrl = request.groceryProfilePictureUrl,
            email = request.groceryEmail,
            phone = request.groceryPhone,
            onOpenProfile = { onOpenProfile(request.groceryId) }
        )
    }
}
