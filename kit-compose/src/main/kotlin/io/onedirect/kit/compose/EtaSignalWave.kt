package io.onedirect.kit.compose

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.onedirect.kit.visual.EtaSignalFreshness
import io.onedirect.kit.visual.EtaSignalGeometry
import kotlin.math.max
import kotlin.math.min

/**
 * Default outer-arc color for a previous ETA round.
 */
val EtaWaveInactiveColor: Color = Color(0xFFD1D1D6)

/**
 * Draws the two concentric signal arcs.
 *
 * - CURRENT: both arcs use [activeColor].
 * - PREVIOUS: the inner arc stays active and the outer arc uses [inactiveColor].
 * - HIDDEN: nothing is drawn.
 */
@Composable
fun EtaSignalWave(
    freshness: EtaSignalFreshness,
    activeColor: Color,
    modifier: Modifier = Modifier,
    inactiveColor: Color = EtaWaveInactiveColor,
    outlineColor: Color = Color.Transparent,
) {
    if (freshness == EtaSignalFreshness.HIDDEN) return

    Canvas(modifier) {
        val scale = min(size.width, size.height) / EtaSignalGeometry.VIEWPORT
        if (scale <= 0f) return@Canvas

        val center = Offset(
            x = EtaSignalGeometry.CENTER_X * scale,
            y = EtaSignalGeometry.CENTER_Y * scale,
        )
        val arcPlan = EtaSignalGeometry.arcPlan(freshness)
        val activeArcs = buildList {
            if (arcPlan.drawInnerActive) {
                add(
                    EtaSignalGeometry.INNER_RADIUS * scale to
                        EtaSignalGeometry.INNER_STROKE * scale,
                )
            }
            if (arcPlan.drawOuterActive) {
                add(
                    EtaSignalGeometry.OUTER_RADIUS * scale to
                        EtaSignalGeometry.OUTER_STROKE * scale,
                )
            }
        }

        if (arcPlan.drawOuterInactive) {
            drawEtaArc(
                center = center,
                radius = EtaSignalGeometry.OUTER_RADIUS * scale,
                color = inactiveColor,
                strokeWidth = EtaSignalGeometry.OUTER_STROKE * scale,
            )
        }
        if (outlineColor.alpha > 0f) {
            activeArcs.forEach { (radius, strokeWidth) ->
                val outlinePadding = max(strokeWidth * 0.55f, 1.25.dp.toPx())
                drawEtaArc(
                    center = center,
                    radius = radius,
                    color = outlineColor,
                    strokeWidth = strokeWidth + outlinePadding,
                )
            }
        }
        activeArcs.forEach { (radius, strokeWidth) ->
            drawEtaArc(
                center = center,
                radius = radius,
                color = activeColor,
                strokeWidth = strokeWidth,
            )
        }
    }
}

private fun DrawScope.drawEtaArc(
    center: Offset,
    radius: Float,
    color: Color,
    strokeWidth: Float,
) {
    drawArc(
        color = color,
        startAngle = EtaSignalGeometry.START_ANGLE,
        sweepAngle = EtaSignalGeometry.SWEEP_ANGLE,
        useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2f, radius * 2f),
        style = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
        ),
    )
}

