package com.clearchain.app.ui.theme

import androidx.compose.ui.graphics.Color

// ── Brand colors ─────────────────────────────────────────────────────────────
val BrandGreen = Color(0xFF16A34A)

val BrandTeal = Color(0xFF0D9488)
val BrandTealLight = Color(0xFFF0FDFA)
val BrandTealDark = Color(0xFF0F766E)

/**
 * Design system `white`: text, icons and rings on the brand gradient, and rings on photos and
 * maps. Fixed in both themes, because what it sits on is.
 */
val OnBrandGradient = Color.White

// ── Status colors ────────────────────────────────────────────────────────────

object StatusColors {
    // Also used for open and active.
    val Available = Color(0xFF16A34A)
    val AvailableBg = Color(0xFFDCFCE7)
    val AvailableOnBg = Color(0xFF166534)

    val Pending = Color(0xFFF59E0B)
    val PendingBg = Color(0xFFFEF3C7)
    val PendingOnBg = Color(0xFF92400E)

    val Approved = Color(0xFF3B82F6)
    val ApprovedBg = Color(0xFFDBEAFE)
    val ApprovedOnBg = Color(0xFF1E40AF)

    val Ready = Color(0xFF8B5CF6)
    val ReadyBg = Color(0xFFEDE9FE)
    val ReadyOnBg = Color(0xFF5B21B6)

    val Completed = Color(0xFF0D9488)
    val CompletedBg = Color(0xFFCCFBF1)
    val CompletedOnBg = Color(0xFF115E59)

    // Also used for errors.
    val Rejected = Color(0xFFEF4444)
    val RejectedBg = Color(0xFFFEE2E2)
    val RejectedOnBg = Color(0xFF991B1B)

    val Reserved = Color(0xFFF97316)
    val ReservedBg = Color(0xFFFFF7ED)
    val ReservedOnBg = Color(0xFF9A3412)

    val Expired = Color(0xFF6B7280)
    val ExpiredBg = Color(0xFFF3F4F6)
    val ExpiredOnBg = Color(0xFF374151)

    val Distributed = Color(0xFF06B6D4)
    val DistributedBg = Color(0xFFCFFAFE)
    val DistributedOnBg = Color(0xFF155E75)
}

// ── Expiry colors ────────────────────────────────────────────────────────────

/**
 * Listing and request cards escalate an expiry date through these as it nears. The same in
 * both themes, like the status colours.
 */
object ExpiryColors {
    /** `expiry-soon`: expiry text and icon one to three days before expiry. */
    val Soon = Color(0xFFE65100)

    /** `expiry-banner-expired`: the photo strip once expired, or on the last day (80% opaque). */
    val BannerExpired = Color(0xCCB71C1C)

    /** `expiry-banner-tomorrow`: the photo strip the day before expiry. */
    val BannerTomorrow = Color(0xCCE65100)

    /** `expiry-banner-soon`: the photo strip two or three days before expiry. */
    val BannerSoon = Color(0xCCF57F17)

    /** `white`: the photo strip's text. */
    val OnBanner = Color.White
}

// ── Label colors ─────────────────────────────────────────────────────────────

/**
 * The printed QR label's colours. The design system has no token for them. The same in both themes, because
 * scanners need dark on light.
 */
object LabelColors {
    /** The label's background and the QR code's quiet zone. */
    val Paper = Color.White

    /** The QR code's modules and the label's text. */
    val Ink = Color.Black
}

/** The full-screen photo viewer's background, black in both themes like any photo viewer; no design-system token yet. */
val PhotoViewerBackground = Color.Black

/** The full-screen photo viewer's controls and hint, on [PhotoViewerBackground]; no design-system token yet. */
val PhotoViewerContent = Color.White

// ── Rating colors ────────────────────────────────────────────────────────────

/**
 * A filled rating star, the same in both themes. The design system has no token for it yet; `rating-star` is
 * proposed.
 */
val RatingStar = Color(0xFFFFC107)

// ── Neutral colors ───────────────────────────────────────────────────────────
val Gray50 = Color(0xFFF9FAFB)
val Gray100 = Color(0xFFF3F4F6)
val Gray200 = Color(0xFFE5E7EB)
val Gray300 = Color(0xFFD1D5DB)
val Gray500 = Color(0xFF6B7280)
val Gray900 = Color(0xFF111827)

// ── Light theme palette ──────────────────────────────────────────────────────
val LightPrimary = BrandTeal
val LightOnPrimary = Color.White
val LightPrimaryContainer = BrandTealLight
val LightOnPrimaryContainer = BrandTealDark
val LightSecondary = Color(0xFF3B82F6)
val LightTertiary = Color(0xFF8B5CF6)
val LightBackground = Color(0xFFFAFAFA)
val LightSurface = Color.White
val LightSurfaceVariant = Gray100
val LightOnBackground = Gray900
val LightOnSurface = Gray900
val LightOnSurfaceVariant = Gray500
val LightError = Color(0xFFDC2626)
val LightErrorContainer = Color(0xFFFEE2E2)
val LightOnErrorContainer = Color(0xFF991B1B)

// ── Dark theme palette ───────────────────────────────────────────────────────
val DarkPrimary = Color(0xFF2DD4BF)
val DarkOnPrimary = Color(0xFF003733)
val DarkPrimaryContainer = Color(0xFF0F766E)
val DarkOnPrimaryContainer = Color(0xFFA7F3D0)
val DarkSecondary = Color(0xFF60A5FA)
val DarkTertiary = Color(0xFFA78BFA)
val DarkBackground = Color(0xFF0F172A)
val DarkSurface = Color(0xFF1E293B)
val DarkSurfaceVariant = Color(0xFF334155)
val DarkOnBackground = Color(0xFFF1F5F9)
val DarkOnSurface = Color(0xFFF1F5F9)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)
val DarkError = Color(0xFFFCA5A5)
val DarkErrorContainer = Color(0xFF7F1D1D)
val DarkOnErrorContainer = Color(0xFFFECACA)
