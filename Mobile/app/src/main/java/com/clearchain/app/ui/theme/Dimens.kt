package com.clearchain.app.ui.theme

import androidx.compose.ui.unit.dp

// ── Component sizes ──────────────────────────────────────────────────────────

/**
 * Design system `control-height`: buttons, text fields, search and the sort pill. Compose
 * still widens the touch area to 48dp on its own.
 */
val ControlHeight = 32.dp

/** Design system `control-icon`: icons inside buttons, fields, search and the bottom bar. */
val ControlIconSize = 18.dp

/** Design system `action-icon-button`: the small circular action buttons in list headers. */
val ActionIconButtonSize = 24.dp

/**
 * Design system `back-button`: the circular back button beside a screen title, and the bell disc
 * on the gradient header.
 */
val BackButtonSize = 36.dp

/** Design system `title-icon`: icons in screen titles, such as the back arrow, and in stat tiles. */
val TitleIconSize = 20.dp

/** Design system `bottom-bar-height`: the bottom bar's smallest height; it grows when labels wrap. */
val BottomBarHeight = 64.dp

/** Design system `nav-indicator-width`: the width of the pill behind a bottom-bar tab's icon. */
val NavIndicatorWidth = 48.dp

/** Design system `nav-indicator-height`: the height of the pill behind a bottom-bar tab's icon. */
val NavIndicatorHeight = 26.dp

/** Design system `nav-tab-gap`: between a bottom-bar tab's indicator and its label, and at its sides. */
val NavTabGap = 4.dp

/** Design system `header-avatar`: the organization's avatar on the dashboard greeting. */
val HeaderAvatarSize = 40.dp

/** Design system `profile-avatar`: the avatar in Profile's gradient header and on an organization's page. */
val ProfileAvatarSize = 64.dp

/** Design system `avatar-ring`: the white ring around an avatar on the gradient or on a photo. */
val AvatarRingWidth = 2.dp

/** Design system `icon-tile`: the rounded icon tile on dashboard action cards and Profile rows. */
val IconTileSize = 48.dp

/** The icon tile at the start of a menu row, in Settings and on Profile. No design-system token. */
val MenuIconTileSize = 40.dp

/** Design system `field-end-button`: the clear and visibility buttons at the end of a field. */
val FieldEndButtonSize = 24.dp

/**
 * Design system `quantity-min-width`: the smallest width of the Add button, the quantity chip and
 * the stepper's quantity.
 */
val QuantityMinWidth = 72.dp

/** Design system `border-width`: the outline of fields, code cells, role cards and document rows. */
val BorderWidth = 1.dp

/** Design system `status-disc`: the primary-container disc of the status picture. */
val StatusDiscSize = 56.dp

/** Design system `status-disc-icon`: the icon inside the status picture's disc. */
val StatusDiscIconSize = 28.dp

/** Design system `status-rings`: the two rings around the status picture's disc. */
val StatusRingsSize = 100.dp

/** Design system `touch-target`: the smallest height of a tappable row or link. */
val MinTouchTarget = 48.dp

/** Design system `wheel-row`: the smallest height of a time wheel's row; it grows with the text. */
val WheelRowHeight = 40.dp

/** Design system `wheel-min-width`: the smallest width of a time wheel. */
val WheelMinWidth = 72.dp

/** Design system `code-cell`: the smallest height of a one-time-code cell; it grows with the text. */
val CodeCellMinHeight = 52.dp

/** Design system `logo-disc-hero`: the logo disc in the Login hero. */
val LogoDiscHeroSize = 64.dp

/** Design system `logo-mark-hero`: the leaf inside the Login hero's disc. */
val LogoMarkHeroSize = 38.dp

/** Design system `step-bar`: the height of the onboarding step bars and the password meter. */
val StepBarHeight = 4.dp

/** Design system `logo-disc-splash`: the logo disc on the splash, app and system alike. */
val LogoDiscSplashSize = 96.dp

/** Design system `logo-mark-splash`: the leaf inside the splash's disc. */
val LogoMarkSplashSize = 56.dp

/** Design system `tile-icon`: icons on action-card tiles and the Register role cards. */
val TileIconSize = 24.dp

/** Design system `detail-icon`: the icon in a card detail row. */
val DetailIconSize = 14.dp

/** Design system `badge-icon`: the icon in a listing card's distance badge. */
val BadgeIconSize = 12.dp

// ── Photos ───────────────────────────────────────────────────────────────────

/** Design system `listing-photo`: the height of a listing card's photo. */
val ListingPhotoHeight = 140.dp

/** Design system `detail-photo`: the height of the photo on listing details. */
val DetailPhotoHeight = 180.dp

/** Design system `similar-card`: the width of a card in the similar listings row. */
val SimilarCardWidth = 220.dp

/** Design system `photo-placeholder-icon`: the camera standing in for a missing food photo. */
val PhotoPlaceholderIconSize = 40.dp

/** Design system `overlay-avatar`: the organization's avatar on a photo, and on its row on details screens. */
val OverlayAvatarSize = 38.dp

/** Design system `thumbnail`: a product's picture in a list row. */
val ThumbnailSize = 48.dp

/** Design system `listing-thumbnail`: a listing's picture in My listings' rows and in the listing form's photo row. */
val ListingThumbnailSize = 56.dp

/** The request card's item thumbnails (the design system's RequestCard draws 44px); no design-system token yet. */
val ItemThumbnailSize = 44.dp

/** The other party's avatar on a request card (the design system's RequestCard, 38px); no design-system token yet. */
val CardAvatarSize = 38.dp

/** A star you tap to rate a pickup, inside a `MinTouchTarget` button; no design-system token yet. */
val RatingStarSize = 32.dp

/** A step's disc in request details' progress (Requested, Approved, Ready, Picked up); no design-system token yet. */
val StepDiscSize = 28.dp

/** The icon inside a [StepDiscSize] disc; no design-system token yet. */
val StepIconSize = 16.dp

/** The line joining two step discs; no design-system token yet. */
val StepLineWidth = 2.dp

/** The printed QR label's width, the same at every font scale; no design-system token yet. */
val QrLabelWidth = 260.dp

/** The code on the QR label, large enough to scan from a printout; no design-system token yet. */
val QrCodeSize = 160.dp

/** The proof-of-pickup photo on request details, which pinches to zoom; no design-system token yet. */
val ProofPhotoHeight = 220.dp

/** The tallest the chat's message list grows before it scrolls; no design-system token yet. */
val ChatMaxHeight = 320.dp

/** The widest a chat message grows before it wraps; no design-system token yet. */
val ChatBubbleMaxWidth = 280.dp

/** The photo on a dispute card, the NGO's evidence; no design-system token yet. */
val DisputePhotoHeight = 160.dp

/** The photo an NGO picked for its report, before sending; no design-system token yet. */
val EvidenceThumbnailSize = 72.dp

// ── Dashboards ───────────────────────────────────────────────────────────────

/** The disc holding an activity or dispute row's icon (the mockup's 32px); no design-system token yet. */
val ActivityDiscSize = 32.dp

/** The status disc on a "Waiting on you" row (the mockup's 36px); no design-system token yet. */
val WaitingDiscSize = 36.dp

/** The still map on the NGO dashboard's "Food near you" card; no design-system token yet. */
val MiniMapHeight = 220.dp

/** The activity sparkline's chart (the mockup's 64px); no design-system token yet. */
val SparklineHeight = 64.dp

/** The tinted disc holding an impact figure's icon; no design-system token yet. */
val ImpactDiscSize = 36.dp

/** The weekly goal's progress bar; no design-system token yet. */
val GoalBarHeight = 8.dp

/** The trophy beside the weekly goal's title; no design-system token yet. */
val GoalIconSize = 16.dp

/** The unread dot on an inbox row; no design-system token yet. */
val UnreadDotSize = 8.dp

// ── Charts ───────────────────────────────────────────────────────────────────

/** A donut chart's diameter at 100% text; it grows with the font scale. No design-system token yet. */
val DonutDiameter = 104.dp

/** The dot beside each name in a chart's legend; no design-system token yet. */
val LegendDotSize = 10.dp

/** The height of a bar measured against a scale (leaderboards, dispute reasons); no design-system token yet. */
val MeterBarHeight = 6.dp

/** The width of a dispute reason's bar on Stats; no design-system token yet. */
val ReasonBarWidth = 72.dp

/** The smallest width of a dispute reason's count, so the bars above and below line up; no design-system token yet. */
val ReasonCountMinWidth = 20.dp

/** The rank disc at the start of a leaderboard row; no design-system token yet. */
val RankBadgeSize = 24.dp

/** The organization's avatar on a leaderboard row; no design-system token yet. */
val LeaderAvatarSize = 32.dp

/** The border that marks the Stats card the admin dashboard opened; no design-system token yet. */
val HighlightBorderWidth = 2.dp

// ── Maps ─────────────────────────────────────────────────────────────────────

/** Design system `map-pin`: a grocery's pin, and the location picker's. */
val MapPinSize = 44.dp

/** Design system `map-pin-badge`: the smallest size of the listing count on a grocery's pin. */
val MapPinBadgeSize = 18.dp

/** Design system `map-min-height`: the smallest height of the location picker's map. */
val MapMinHeight = 200.dp

/** Design system `map-dot`: the centre of the search area on Browse's map. */
val MapDotSize = 16.dp

/** Design system `map-circle-stroke`: the edge of the search area on a map. */
val MapCircleStroke = 2.dp

// ── Elevations ───────────────────────────────────────────────────────────────

/** Design system `elevation-2`: the photo on listing details, like the section cards under it. */
val SectionElevation = 2.dp

/** Design system `elevation-3`: controls, labels and pins over a photo or a map. */
val OverlayElevation = 3.dp

// ── Loading indicators ───────────────────────────────────────────────────────

/** Design system `spinner-inline`: the spinner inside a control whose action is running. */
val SpinnerInlineSize = 16.dp

/** Design system `spinner-inline-stroke`: the stroke of the inline spinner. */
val SpinnerInlineStroke = 2.dp

/** Design system `spinner-area`: the spinner filling an area that has nothing to show yet. */
val SpinnerAreaSize = 40.dp

/** Design system `updating-bar`: the bar along the top of content that is being updated. */
val UpdatingBarHeight = 2.dp

// ── Empty states ─────────────────────────────────────────────────────────────

/** Design system `empty-state-padding`: the inset around an empty state's picture and text. */
val EmptyStatePadding = 40.dp

/** Design system `empty-action-min-width`: the smallest width of an empty state's button. */
val EmptyActionMinWidth = 160.dp

// ── Photo viewer and documents ───────────────────────────────────────────────

/** The full-screen photo viewer's close icon; no design-system token yet. */
val PhotoViewerCloseIconSize = 32.dp

/** The height of a verification document's preview on the admin's review screen; no design-system token yet. */
val DocumentPreviewHeight = 200.dp
