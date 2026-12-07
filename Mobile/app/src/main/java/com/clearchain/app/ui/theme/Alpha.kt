package com.clearchain.app.ui.theme

/** The design system's opacity tokens: alphas the app applies over its colours. */
object Alpha {
    /** `disabled`: disabled controls, including a disabled primary button's fill. */
    val Disabled = 0.38f

    /** `placeholder`: placeholder text, as on-surface-variant at this alpha. */
    val Placeholder = 0.5f

    /** `tile-tint`: the stat-tile fill, and the selected tab's indicator, as primary at this alpha. */
    val TileTint = 0.10f

    /**
     * `logo-disc`: white at this alpha on the brand gradient: the logo disc, the header back
     * circle, the step-bar track, the bell disc and the Profile avatar's fill.
     */
    val LogoDisc = 0.2f

    /** `eyebrow-alpha`: the role eyebrow, white at this alpha on the brand gradient. */
    val Eyebrow = 0.75f

    /** `subtitle-alpha`: header subtitles, white at this alpha on the brand gradient. */
    val Subtitle = 0.8f

    /** `ring-outer`: the status picture's outer ring, as primary at this alpha. */
    val RingOuter = 0.08f

    /** `ring-inner`: the status picture's inner ring, as primary at this alpha. */
    val RingInner = 0.12f

    /** `photo-placeholder-alpha`: the missing photo's camera, as on-surface-variant at this alpha. */
    val PhotoPlaceholder = 0.3f

    /** `stepper-border`: the border of the quantity stepper's buttons, as primary at this alpha. */
    val StepperBorder = 0.45f

    /** `wheel-highlight`: the selected row of a time wheel, as primary-container at this alpha. */
    val WheelHighlight = 0.35f

    /** `scrim`: the dark wash over a picture while it uploads, as the theme's scrim at this alpha. */
    val Scrim = 0.35f

    /** The area under the activity sparkline, as primary at this alpha; no design-system token yet. */
    val SparklineFill = 0.15f

    /** The activity sparkline's line and dots when every day is zero; no design-system token yet. */
    val SparklineMuted = 0.35f

    /** An impact figure's icon disc, as the figure's colour at this alpha; no design-system token yet. */
    val ImpactDisc = 0.15f

    /** An impact figure's value pill, as the figure's colour at this alpha; no design-system token yet. */
    val ImpactPill = 0.12f

    /** A menu row's trailing chevron or link icon, as on-surface-variant at this alpha. No design-system token. */
    val Chevron = 0.5f

    /** The photo viewer's "Pinch to zoom" hint, as its content colour at this alpha; no design-system token yet. */
    val PhotoViewerHint = 0.7f
}
