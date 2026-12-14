package io.onedirect.kit.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import io.onedirect.kit.visual.EtaFlipMotion
import io.onedirect.kit.visual.EtaSignalFreshness
import io.onedirect.kit.visual.EtaSignalGeometry
import io.onedirect.kit.visual.FloatRect
import kotlin.math.roundToInt

private val FlipEasing = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1f)

/**
 * ETA counter with a top-down, boundary-clipped vertical flip and a concentric
 * signal wave anchored to the rendered glyph ink.
 *
 * The clip container is deliberate: the outgoing value rolls downward out of
 * the text cell while the incoming value rolls in from above, clipped at both
 * horizontal boundaries.
 */
@Composable
fun EtaFlipCounter(
    value: String,
    freshness: EtaSignalFreshness,
    textStyle: TextStyle,
    textColor: Color,
    signalColor: Color,
    modifier: Modifier = Modifier,
    inactiveSignalColor: Color = EtaWaveInactiveColor,
    signalOutlineColor: Color = Color.Transparent,
    animated: Boolean = true,
    liveStateDescription: String = "Live ETA",
    previousStateDescription: String = "Previous ETA",
) {
    val density = LocalDensity.current
    val measuredStyle = remember(textStyle, textColor) {
        textStyle.copy(color = textColor)
    }
    val textMeasurer = rememberTextMeasurer(cacheSize = 24)

    var displayedValue by remember { mutableStateOf(value) }
    var previousValue by remember { mutableStateOf(value) }
    val flipProgress = remember { Animatable(1f) }

    LaunchedEffect(value, animated) {
        if (!animated) {
            previousValue = value
            displayedValue = value
            flipProgress.snapTo(1f)
            return@LaunchedEffect
        }
        if (value == displayedValue) return@LaunchedEffect

        previousValue = displayedValue
        displayedValue = value
        flipProgress.snapTo(0f)
        flipProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = EtaFlipMotion.DURATION_MILLIS,
                easing = FlipEasing,
            ),
        )
        previousValue = displayedValue
        flipProgress.snapTo(1f)
    }

    val currentLayout = remember(displayedValue, measuredStyle, textMeasurer) {
        textMeasurer.measure(
            text = AnnotatedString(displayedValue),
            style = measuredStyle,
            softWrap = false,
            maxLines = 1,
        )
    }
    val previousLayout = remember(previousValue, measuredStyle, textMeasurer) {
        textMeasurer.measure(
            text = AnnotatedString(previousValue),
            style = measuredStyle,
            softWrap = false,
            maxLines = 1,
        )
    }
    val positioningInk = remember(currentLayout, previousLayout) {
        safeInkBounds(currentLayout).unionInk(safeInkBounds(previousLayout))
    }
    val digitOffset = EtaSignalGeometry.digitOffset(
        displayedValue.singleOrNull() ?: '\u0000',
    )
    val placement = remember(positioningInk, density.density, digitOffset) {
        EtaSignalGeometry.placement(
            inkBounds = positioningInk.toFloatRect(),
            density = density.density,
            digitOffset = digitOffset,
        )
    }
    val signalSize = with(density) { placement.sizePx.toDp() }

    val stateDescriptionText = when (freshness) {
        EtaSignalFreshness.CURRENT -> liveStateDescription
        EtaSignalFreshness.PREVIOUS -> previousStateDescription
        EtaSignalFreshness.HIDDEN -> null
    }
    val semanticsModifier = stateDescriptionText?.let { description ->
        Modifier.semantics(mergeDescendants = true) {
            stateDescription = description
        }
    } ?: Modifier
    val cameraDistancePx = 16f * density.density

    Box(modifier = modifier.then(semanticsModifier)) {
        Box(modifier = Modifier.clipToBounds()) {
            BasicText(
                text = previousValue,
                style = measuredStyle,
                softWrap = false,
                maxLines = 1,
                modifier = Modifier.graphicsLayer {
                    val outgoing = EtaFlipMotion.frame(flipProgress.value).outgoing
                    translationY = size.height * outgoing.translationYFraction
                    rotationX = outgoing.rotationXDegrees
                    alpha = outgoing.alpha
                    cameraDistance = cameraDistancePx
                },
            )
            BasicText(
                text = displayedValue,
                style = measuredStyle,
                softWrap = false,
                maxLines = 1,
                modifier = Modifier.graphicsLayer {
                    val incoming = EtaFlipMotion.frame(flipProgress.value).incoming
                    translationY = size.height * incoming.translationYFraction
                    rotationX = incoming.rotationXDegrees
                    alpha = incoming.alpha
                    cameraDistance = cameraDistancePx
                },
            )
        }
        EtaSignalWave(
            freshness = freshness,
            activeColor = signalColor,
            inactiveColor = inactiveSignalColor,
            outlineColor = signalOutlineColor,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset {
                    IntOffset(
                        x = placement.leftPx.roundToInt(),
                        y = placement.topPx.roundToInt(),
                    )
                }
                .size(signalSize),
        )
    }
}

private fun safeInkBounds(layout: TextLayoutResult): Rect {
    val textLength = layout.layoutInput.text.length
    if (textLength > 0) {
        val pathBounds = layout.getPathForRange(0, textLength).getBounds()
        if (pathBounds.width > 0f && pathBounds.height > 0f) {
            return pathBounds
        }
    }
    return Rect(
        left = 0f,
        top = 0f,
        right = layout.size.width.toFloat(),
        bottom = layout.size.height.toFloat(),
    )
}

private fun Rect.unionInk(other: Rect): Rect = Rect(
    left = minOf(left, other.left),
    top = minOf(top, other.top),
    right = maxOf(right, other.right),
    bottom = maxOf(bottom, other.bottom),
)

private fun Rect.toFloatRect(): FloatRect = FloatRect(
    left = left,
    top = top,
    right = right,
    bottom = bottom,
)
