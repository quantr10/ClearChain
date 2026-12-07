package com.clearchain.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import com.clearchain.app.R
import com.clearchain.app.data.remote.api.PublicProfileData
import com.clearchain.app.domain.model.Organization
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.model.VerificationStatus
import com.clearchain.app.ui.theme.Alpha
import com.clearchain.app.ui.theme.CardPadding
import com.clearchain.app.ui.theme.ControlPadding
import com.clearchain.app.ui.theme.DetailIconSize
import com.clearchain.app.ui.theme.IconGap
import com.clearchain.app.ui.theme.LabelGap
import com.clearchain.app.ui.theme.ListGap
import com.clearchain.app.ui.theme.MinTouchTarget
import com.clearchain.app.ui.theme.ProfileAvatarSize
import com.clearchain.app.ui.theme.RatingStar
import com.clearchain.app.ui.theme.StatusColors
import com.clearchain.app.ui.theme.TileGap
import com.clearchain.app.util.DateTimeUtils
import com.clearchain.app.util.dialPhone
import com.clearchain.app.util.mapsQuery
import com.clearchain.app.util.openInGoogleMaps
import com.clearchain.app.util.sendEmail

// ── Model ────────────────────────────────────────────────────────────────────

/**
 * What the organization page shows, from either the signed-in organization ([Organization.toProfileInfo]) or
 * another organization's public profile ([PublicProfileData.toProfileInfo]). Blank text is null.
 */
data class OrganizationProfileInfo(
    val name: String,
    /** Null for a type string the app doesn't know: no role badge, no Impact. */
    val type: OrganizationType?,
    val verificationStatus: VerificationStatus,
    val profilePictureUrl: String?,
    val createdAt: String,
    val averageRating: Double,
    val reviewCount: Int,
    val description: String?,
    /** Street, city, state and ZIP on one line. */
    val address: String?,
    val latitude: Double?,
    val longitude: Double?,
    val hours: String?,
    /** A grocery's only; null for every other type. */
    val pickupInstructions: String?,
    val contactPerson: String?,
    val email: String?,
    val phone: String?,
    /** The public profile's figures; null on the owner's page. */
    val impact: OrganizationImpact?
)

/** The public profile's three figures, as the server weighs and converts them. */
data class OrganizationImpact(val completedPickups: Int, val foodKg: Int, val meals: Int)

/** The signed-in organization's page. Its rating comes from its public profile, loaded separately. */
fun Organization.toProfileInfo(averageRating: Double, reviewCount: Int): OrganizationProfileInfo =
    OrganizationProfileInfo(
        name = name,
        type = type,
        verificationStatus = verificationStatus,
        profilePictureUrl = profilePictureUrl.orNullIfBlank(),
        createdAt = createdAt,
        averageRating = averageRating,
        reviewCount = reviewCount,
        description = description.orNullIfBlank(),
        address = oneLineAddress(address, location, state, zipCode),
        latitude = latitude,
        longitude = longitude,
        hours = hours.orNullIfBlank(),
        pickupInstructions = pickupInstructions.orNullIfBlank().takeIf { type == OrganizationType.GROCERY },
        contactPerson = contactPerson.orNullIfBlank(),
        email = email.orNullIfBlank(),
        phone = phone.orNullIfBlank(),
        impact = null
    )

/** Another organization's page. A status the app doesn't know falls back on [PublicProfileData.verified]. */
fun PublicProfileData.toProfileInfo(): OrganizationProfileInfo {
    val orgType = OrganizationType.entries.firstOrNull { it.name.equals(type, ignoreCase = true) }
    val status = VerificationStatus.entries.firstOrNull { it.name.equals(verificationStatus, ignoreCase = true) }
        ?: if (verified) VerificationStatus.APPROVED else VerificationStatus.PENDING
    return OrganizationProfileInfo(
        name = name,
        type = orgType,
        verificationStatus = status,
        profilePictureUrl = profilePictureUrl.orNullIfBlank(),
        createdAt = createdAt,
        averageRating = averageRating,
        reviewCount = reviewCount,
        description = description.orNullIfBlank(),
        address = oneLineAddress(address, location, state, zipCode),
        latitude = latitude,
        longitude = longitude,
        hours = hours.orNullIfBlank(),
        pickupInstructions = pickupInstructions.orNullIfBlank().takeIf { orgType == OrganizationType.GROCERY },
        contactPerson = contactPerson.orNullIfBlank(),
        email = email.orNullIfBlank(),
        phone = phone.orNullIfBlank(),
        impact = OrganizationImpact(completedPickups, foodSaved, mealsEstimate)
            .takeIf { orgType == OrganizationType.GROCERY || orgType == OrganizationType.NGO }
    )
}

private fun String?.orNullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

/** The street up to its first comma (it may already hold the city), then city, state and ZIP, blanks dropped. */
private fun oneLineAddress(street: String?, city: String?, state: String?, zip: String?): String? =
    listOfNotNull(
        street?.substringBefore(',').orNullIfBlank(),
        city.orNullIfBlank(),
        state.orNullIfBlank(),
        zip.orNullIfBlank()
    ).joinToString(", ").takeIf { it.isNotEmpty() }

/**
 * [createdAt] as a date, or null when it's blank or doesn't parse ([DateTimeUtils.formatDate] returns what it
 * can't read).
 */
private fun joinedDate(createdAt: String): String? =
    createdAt.takeIf { it.isNotBlank() }
        ?.let { DateTimeUtils.formatDate(it) }
        ?.takeIf { it.isNotBlank() && it != createdAt }

// ── Page ─────────────────────────────────────────────────────────────────────

/**
 * An organization's page: the header card, About, Location and hours, Contact, and for a visitor the Impact
 * figures. The owner ([isOwner]) sees "Not set" where a value is blank, so they know what to fill in; a visitor
 * sees blanks left out, and a section with nothing in it goes. Only groceries have a rating line and pickup
 * instructions; only groceries and NGOs have a contact person and Impact.
 *
 * The admin's review of an organization uses `isOwner = true`, so blanks read "Not set", and [forReview], which
 * leaves out the rating line and the pickup instructions: the admin's data doesn't carry them, and the review
 * doesn't need them. [afterHeader] is drawn right after the header card, spaced like the sections.
 */
@Composable
fun OrganizationProfileSections(
    info: OrganizationProfileInfo,
    isOwner: Boolean,
    modifier: Modifier = Modifier,
    forReview: Boolean = false,
    afterHeader: @Composable () -> Unit = {}
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(ListGap)) {
        OrganizationHeaderCard(info, showRating = !forReview)
        afterHeader()
        AboutSection(info, isOwner)
        LocationSection(info, isOwner, showPickupInstructions = !forReview)
        ContactSection(info, isOwner)
        if (!isOwner) info.impact?.let { ImpactSection(it, info.type) }
    }
}

/**
 * Avatar, name and badges, then the rating for a grocery (unless [showRating] is off) and the date it joined.
 * Grows with its content.
 */
@Composable
private fun OrganizationHeaderCard(info: OrganizationProfileInfo, showRating: Boolean) {
    SectionCard(title = "") {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CardPadding)
        ) {
            AvatarImage(
                imageUrl = info.profilePictureUrl,
                name = info.name,
                size = ProfileAvatarSize,
                modifier = Modifier.clearAndSetSemantics { }
            )
            BadgeBesideOrBelow(
                modifier = Modifier.weight(1f),
                text = {
                    Text(
                        text = info.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.semantics { heading() }
                    )
                },
                badge = {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(IconGap),
                        verticalArrangement = Arrangement.spacedBy(IconGap)
                    ) {
                        info.type?.let { RoleBadge(it) }
                        VerificationBadge(info.verificationStatus)
                    }
                }
            )
        }
        if (showRating && info.type == OrganizationType.GROCERY) RatingLine(info.averageRating, info.reviewCount)
        joinedDate(info.createdAt)?.let {
            CompactDetailRow(
                icon = Icons.Default.Event,
                text = stringResource(R.string.profile_joined, it),
                textColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** The organization's role, as the neutral chip. */
@Composable
private fun RoleBadge(type: OrganizationType) {
    StatusBadge(
        label = when (type) {
            OrganizationType.GROCERY -> stringResource(R.string.role_grocery)
            OrganizationType.NGO -> stringResource(R.string.role_ngo)
            OrganizationType.ADMIN -> stringResource(R.string.role_admin)
        },
        backgroundColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface
    )
}

/** Where the organization stands with the admins: verified, waiting for review, or rejected. */
@Composable
private fun VerificationBadge(status: VerificationStatus) {
    when (status) {
        VerificationStatus.APPROVED -> StatusBadge(
            label = stringResource(R.string.label_verified_badge),
            backgroundColor = StatusColors.AvailableBg,
            contentColor = StatusColors.AvailableOnBg,
            icon = Icons.Default.CheckCircle
        )
        VerificationStatus.PENDING -> StatusBadge(
            label = stringResource(R.string.label_pending_review_badge),
            backgroundColor = StatusColors.PendingBg,
            contentColor = StatusColors.PendingOnBg,
            icon = Icons.Default.Schedule
        )
        VerificationStatus.REJECTED -> StatusBadge(
            label = stringResource(R.string.label_rejected_badge),
            backgroundColor = StatusColors.RejectedBg,
            contentColor = StatusColors.RejectedOnBg,
            icon = Icons.Default.Cancel
        )
    }
}

/** A grocery's rating from NGOs' reviews, or that it has none yet. */
@Composable
private fun RatingLine(averageRating: Double, reviewCount: Int) {
    if (reviewCount > 0) {
        val rating = String.format(LocalConfiguration.current.locales[0], "%.1f", averageRating)
        val description = pluralStringResource(R.plurals.cd_rating_summary, reviewCount, rating, reviewCount)
        CompactDetailRow(
            icon = Icons.Default.Star,
            text = pluralStringResource(R.plurals.profile_rating_summary, reviewCount, rating, reviewCount),
            iconTint = RatingStar,
            modifier = Modifier.clearAndSetSemantics { contentDescription = description }
        )
    } else {
        CompactDetailRow(
            icon = Icons.Default.StarOutline,
            text = stringResource(R.string.profile_no_reviews),
            textColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ── Sections ─────────────────────────────────────────────────────────────────

@Composable
private fun AboutSection(info: OrganizationProfileInfo, isOwner: Boolean) {
    val description = info.description
    if (description == null && !isOwner) return
    SectionCard(stringResource(R.string.about)) {
        Text(
            text = description ?: stringResource(R.string.label_not_set),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LocationSection(info: OrganizationProfileInfo, isOwner: Boolean, showPickupInstructions: Boolean) {
    val context = LocalContext.current
    val hasInstructionsRow = info.type == OrganizationType.GROCERY && showPickupInstructions
    val hasAny = info.address != null || info.hours != null || (hasInstructionsRow && info.pickupInstructions != null)
    if (!hasAny && !isOwner) return
    SectionCard(stringResource(R.string.section_location_hours)) {
        val address = info.address
        if (address != null) {
            ProfileLinkRow(Icons.Default.Place, address, stringResource(R.string.action_get_directions)) {
                openInGoogleMaps(context, mapsQuery(info.latitude, info.longitude, address))
            }
        } else if (isOwner) {
            NotSetRow(Icons.Default.Place)
        }
        ValueRow(Icons.Default.Schedule, info.hours, isOwner)
        if (hasInstructionsRow) ValueRow(Icons.AutoMirrored.Filled.DirectionsWalk, info.pickupInstructions, isOwner)
    }
}

@Composable
private fun ContactSection(info: OrganizationProfileInfo, isOwner: Boolean) {
    val context = LocalContext.current
    val hasContactPerson = info.type == OrganizationType.GROCERY || info.type == OrganizationType.NGO
    val contactPerson = info.contactPerson?.takeIf { hasContactPerson }
    if (contactPerson == null && info.email == null && info.phone == null && !isOwner) return
    SectionCard(stringResource(R.string.section_contact)) {
        if (hasContactPerson) {
            ValueRow(
                icon = Icons.Default.Person,
                value = contactPerson?.let { stringResource(R.string.profile_contact_person, it) },
                isOwner = isOwner
            )
        }
        val email = info.email
        if (email != null) {
            ProfileLinkRow(Icons.Default.Email, email, stringResource(R.string.action_send_email)) {
                sendEmail(context, email)
            }
        } else if (isOwner) {
            NotSetRow(Icons.Default.Email)
        }
        val phone = info.phone
        if (phone != null) {
            ProfileLinkRow(Icons.Default.Phone, phone, stringResource(R.string.action_call)) {
                dialPhone(context, phone)
            }
        } else if (isOwner) {
            NotSetRow(Icons.Default.Phone)
        }
    }
}

/** Pickups completed, food in kg and meals, or one line while there are no completed pickups. */
@Composable
private fun ImpactSection(impact: OrganizationImpact, type: OrganizationType?) {
    SectionCard(stringResource(R.string.profile_section_impact)) {
        if (impact.completedPickups == 0) {
            Text(
                text = stringResource(R.string.profile_impact_none),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            EqualOrStackedRow(equalHeights = true) {
                FigureTile(
                    figure = impact.completedPickups.toString(),
                    caption = pluralStringResource(R.plurals.profile_impact_pickups, impact.completedPickups)
                )
                FigureTile(
                    figure = quantityText(impact.foodKg, "kg"),
                    caption = stringResource(
                        if (type == OrganizationType.GROCERY) {
                            R.string.profile_impact_food_given
                        } else {
                            R.string.profile_impact_food_distributed
                        }
                    )
                )
                FigureTile(
                    figure = impact.meals.toString(),
                    caption = pluralStringResource(R.plurals.profile_impact_meals, impact.meals)
                )
            }
        }
    }
}

// ── Rows and tiles ───────────────────────────────────────────────────────────

/** A value that opens something (directions, an email, a call), named by what it opens. */
@Composable
private fun ProfileLinkRow(icon: ImageVector, text: String, onClickLabel: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchTarget)
            .clickable(onClickLabel = onClickLabel, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(IconGap)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(DetailIconSize),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
    }
}

/** A plain value, "Not set" on the owner's page when it's blank, or nothing for a visitor. */
@Composable
private fun ValueRow(icon: ImageVector, value: String?, isOwner: Boolean) {
    when {
        value != null -> CompactDetailRow(icon = icon, text = value)
        isOwner -> NotSetRow(icon)
    }
}

@Composable
private fun NotSetRow(icon: ImageVector) {
    CompactDetailRow(
        icon = icon,
        text = stringResource(R.string.label_not_set),
        textColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** One Impact figure over its caption, on a stat-tile tint, read as one phrase ("12 pickups completed"). */
@Composable
private fun FigureTile(figure: String, caption: String) {
    Column(
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = Alpha.TileTint))
            .padding(horizontal = TileGap, vertical = ControlPadding)
            .semantics(mergeDescendants = true) { },
        verticalArrangement = Arrangement.spacedBy(LabelGap)
    ) {
        Text(
            text = figure,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = caption,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.then(WidestAsLongestWord)
        )
    }
}

/**
 * Reports its content's longest word as its widest line, so a caption that can wrap doesn't make
 * [EqualOrStackedRow] stack the tiles; only a figure too wide for its share does.
 */
private object WidestAsLongestWord : LayoutModifier {
    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int =
        measurable.minIntrinsicWidth(height)
}
