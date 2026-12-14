package io.onedirect.kit.visual

enum class EtaSignalFreshness {
    CURRENT,
    PREVIOUS,
    HIDDEN,
}

data class FloatRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    fun union(other: FloatRect): FloatRect = FloatRect(
        left = minOf(left, other.left),
        top = minOf(top, other.top),
        right = maxOf(right, other.right),
        bottom = maxOf(bottom, other.bottom),
    )
}

data class EtaSignalDigitOffset(
    val dxDp: Float = 0f,
    val dyDp: Float = 0f,
)

data class EtaSignalPlacement(
    val leftPx: Float,
    val topPx: Float,
    val sizePx: Float,
)

data class EtaSignalArcPlan(
    val drawInnerActive: Boolean,
    val drawOuterActive: Boolean,
    val drawOuterInactive: Boolean,
)

/**
 * Geometry and color tokens for the ETA counter's concentric signal wave.
 *
 * The signal is anchored to measured glyph ink rather than the text layout box
 * so the inner arc hugs the upper-right edge of each digit consistently.
 */
object EtaSignalGeometry {
    const val VIEWPORT = 868f
    const val CENTER_X = 54f
    const val CENTER_Y = 814f
    const val INNER_RADIUS = 570f
    const val OUTER_RADIUS = 760f
    const val INNER_STROKE = 76f
    const val OUTER_STROKE = 100f
    const val START_ANGLE = -90f
    const val SWEEP_ANGLE = 90f

    const val INK_HEIGHT_RATIO = 0.38f
    const val LEFT_INSET_RATIO = 0.38f
    const val INK_TOP_GAP_DP = 2f

    const val INACTIVE_COLOR_ARGB: Int = -0x2E2E2A // #D1D1D6

    private val digitOffsets: Map<Char, EtaSignalDigitOffset> = mapOf(
        '0' to EtaSignalDigitOffset(dxDp = -2.5f, dyDp = 1.7f),
        '1' to EtaSignalDigitOffset(dxDp = 0f, dyDp = 0f),
        '2' to EtaSignalDigitOffset(dxDp = -2f, dyDp = 1.25f),
        '3' to EtaSignalDigitOffset(dxDp = -1.85f, dyDp = 1.25f),
        '4' to EtaSignalDigitOffset(dxDp = 0f, dyDp = 0f),
        '5' to EtaSignalDigitOffset(dxDp = -0.2f, dyDp = 0.2f),
        '6' to EtaSignalDigitOffset(dxDp = -1.25f, dyDp = 1.25f),
        '7' to EtaSignalDigitOffset(dxDp = 0f, dyDp = 0f),
        '8' to EtaSignalDigitOffset(dxDp = -2.15f, dyDp = 1.25f),
        '9' to EtaSignalDigitOffset(dxDp = -2.25f, dyDp = 1.5f),
    )

    fun digitOffset(character: Char): EtaSignalDigitOffset =
        digitOffsets[character] ?: EtaSignalDigitOffset()

    fun digitOffsets(): Map<Char, EtaSignalDigitOffset> = digitOffsets.toMap()

    fun arcPlan(freshness: EtaSignalFreshness): EtaSignalArcPlan = when (freshness) {
        EtaSignalFreshness.CURRENT -> EtaSignalArcPlan(
            drawInnerActive = true,
            drawOuterActive = true,
            drawOuterInactive = false,
        )

        EtaSignalFreshness.PREVIOUS -> EtaSignalArcPlan(
            drawInnerActive = true,
            drawOuterActive = false,
            drawOuterInactive = true,
        )

        EtaSignalFreshness.HIDDEN -> EtaSignalArcPlan(
            drawInnerActive = false,
            drawOuterActive = false,
            drawOuterInactive = false,
        )
    }

    fun placement(
        inkBounds: FloatRect,
        density: Float,
        digitOffset: EtaSignalDigitOffset = EtaSignalDigitOffset(),
    ): EtaSignalPlacement {
        require(density > 0f && density.isFinite()) { "density must be positive and finite" }
        require(inkBounds.width > 0f && inkBounds.height > 0f) {
            "inkBounds must have positive dimensions"
        }
        val visibleHeightRatio =
            (OUTER_RADIUS + OUTER_STROKE) / VIEWPORT
        val signalSize =
            inkBounds.height / visibleHeightRatio * INK_HEIGHT_RATIO
        val innerVisibleTop =
            (CENTER_Y - INNER_RADIUS - INNER_STROKE / 2f) / VIEWPORT
        return EtaSignalPlacement(
            leftPx = inkBounds.right - signalSize * LEFT_INSET_RATIO +
                digitOffset.dxDp * density,
            topPx = inkBounds.top - INK_TOP_GAP_DP * density -
                signalSize * innerVisibleTop + digitOffset.dyDp * density,
            sizePx = signalSize,
        )
    }
}

data class EtaFlipLayerFrame(
    val translationYFraction: Float,
    val rotationXDegrees: Float,
    val alpha: Float,
)

data class EtaFlipFrame(
    val incoming: EtaFlipLayerFrame,
    val outgoing: EtaFlipLayerFrame,
)

/**
 * Top-down clipped vertical transition.
 *
 * The incoming digit travels from above the clipped cell down into place while
 * the outgoing digit travels downward out of the same cell. A caller must clip
 * both layers to the digit cell (`clipToBounds`) for the boundary mask to work.
 */
object EtaFlipMotion {
    const val DURATION_MILLIS: Int = 480

    fun frame(progress: Float): EtaFlipFrame {
        val p = progress.coerceIn(0f, 1f)
        return EtaFlipFrame(
            incoming = EtaFlipLayerFrame(
                translationYFraction = -1f + p,
                rotationXDegrees = -90f * (1f - p),
                alpha = p,
            ),
            outgoing = EtaFlipLayerFrame(
                translationYFraction = p,
                rotationXDegrees = 90f * p,
                alpha = (1f - p).coerceIn(0f, 1f),
            ),
        )
    }
}

