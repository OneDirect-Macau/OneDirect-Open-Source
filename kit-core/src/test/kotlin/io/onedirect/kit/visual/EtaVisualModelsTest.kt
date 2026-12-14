package io.onedirect.kit.visual

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EtaVisualModelsTest {
    @Test
    fun `signal geometry matches approved concentric arcs`() {
        assertEquals(76f, EtaSignalGeometry.INNER_STROKE, 0f)
        assertEquals(100f, EtaSignalGeometry.OUTER_STROKE, 0f)
        assertEquals(570f, EtaSignalGeometry.INNER_RADIUS, 0f)
        assertEquals(760f, EtaSignalGeometry.OUTER_RADIUS, 0f)
        assertEquals(-90f, EtaSignalGeometry.START_ANGLE, 0f)
        assertEquals(90f, EtaSignalGeometry.SWEEP_ANGLE, 0f)
        assertEquals(
            102f,
            EtaSignalGeometry.OUTER_RADIUS -
                EtaSignalGeometry.INNER_RADIUS -
                (EtaSignalGeometry.INNER_STROKE + EtaSignalGeometry.OUTER_STROKE) / 2f,
            0f,
        )
        assertEquals(
            0xFFD1D1D6L,
            EtaSignalGeometry.INACTIVE_COLOR_ARGB.toLong() and 0xFFFF_FFFFL,
        )
    }

    @Test
    fun `current previous and hidden signal plans match freshness states`() {
        assertEquals(
            EtaSignalArcPlan(
                drawInnerActive = true,
                drawOuterActive = true,
                drawOuterInactive = false,
            ),
            EtaSignalGeometry.arcPlan(EtaSignalFreshness.CURRENT),
        )
        assertEquals(
            EtaSignalArcPlan(
                drawInnerActive = true,
                drawOuterActive = false,
                drawOuterInactive = true,
            ),
            EtaSignalGeometry.arcPlan(EtaSignalFreshness.PREVIOUS),
        )
        assertEquals(
            EtaSignalArcPlan(
                drawInnerActive = false,
                drawOuterActive = false,
                drawOuterInactive = false,
            ),
            EtaSignalGeometry.arcPlan(EtaSignalFreshness.HIDDEN),
        )
    }

    @Test
    fun `every decimal digit has an independent offset entry`() {
        val offsets = EtaSignalGeometry.digitOffsets()

        assertEquals(('0'..'9').toList(), offsets.keys.toList())
        assertEquals(EtaSignalDigitOffset(-2.5f, 1.7f), offsets.getValue('0'))
        assertEquals(EtaSignalDigitOffset(0f, 0f), offsets.getValue('1'))
        assertEquals(EtaSignalDigitOffset(-2.25f, 1.5f), offsets.getValue('9'))
        offsets.values.forEach { offset ->
            assertTrue(offset.dxDp.isFinite())
            assertTrue(offset.dyDp.isFinite())
            assertTrue(offset.dxDp in -3.5f..3.5f)
            assertTrue(offset.dyDp in -3f..3f)
        }
    }

    @Test
    fun `digit offset moves only its own wave placement`() {
        val ink = FloatRect(left = 0f, top = -35f, right = 45.934f, bottom = 0f)
        val base = EtaSignalGeometry.placement(ink, density = 2f)
        val nudged = EtaSignalGeometry.placement(
            inkBounds = ink,
            density = 2f,
            digitOffset = EtaSignalDigitOffset(dxDp = 0.25f, dyDp = -0.5f),
        )

        assertEquals(0.5f, nudged.leftPx - base.leftPx, 0.0001f)
        assertEquals(-1f, nudged.topPx - base.topPx, 0.0001f)
        assertEquals(base.sizePx, nudged.sizePx, 0f)
    }

    @Test
    fun `seven and eighteen hug the glyph corner without overlap`() {
        val glyphs = listOf(
            FloatRect(left = 0f, top = -34.1f, right = 22.7f, bottom = 0f),
            FloatRect(left = 0f, top = -35f, right = 45.934f, bottom = 0f),
        )
        val placements = glyphs.map { EtaSignalGeometry.placement(it, density = 1f) }

        glyphs.zip(placements).forEach { (ink, placement) ->
            val waveLeft = placement.leftPx +
                (EtaSignalGeometry.CENTER_X - EtaSignalGeometry.OUTER_STROKE / 2f) /
                EtaSignalGeometry.VIEWPORT * placement.sizePx
            val waveRight = placement.leftPx +
                (EtaSignalGeometry.CENTER_X + EtaSignalGeometry.OUTER_RADIUS +
                    EtaSignalGeometry.OUTER_STROKE / 2f) /
                EtaSignalGeometry.VIEWPORT * placement.sizePx
            val innerTop = placement.topPx +
                (EtaSignalGeometry.CENTER_Y - EtaSignalGeometry.INNER_RADIUS -
                    EtaSignalGeometry.INNER_STROKE / 2f) /
                EtaSignalGeometry.VIEWPORT * placement.sizePx
            val visibleHeight =
                (EtaSignalGeometry.OUTER_RADIUS + EtaSignalGeometry.OUTER_STROKE) /
                    EtaSignalGeometry.VIEWPORT * placement.sizePx

            assertTrue(waveLeft < ink.right)
            assertTrue((waveRight - ink.right) / placement.sizePx in 0.55f..0.65f)
            assertTrue(ink.top - innerTop in 1.5f..2f)
            assertTrue(visibleHeight / ink.height in 0.35f..0.40f)
        }
        assertTrue(placements[1].leftPx > placements[0].leftPx)
    }

    @Test
    fun `signal stroke fits inside canvas with anti-alias margin`() {
        val halfOuterStroke = EtaSignalGeometry.OUTER_STROKE / 2f
        val left = EtaSignalGeometry.CENTER_X - halfOuterStroke
        val right = EtaSignalGeometry.CENTER_X + EtaSignalGeometry.OUTER_RADIUS + halfOuterStroke
        val top = EtaSignalGeometry.CENTER_Y - EtaSignalGeometry.OUTER_RADIUS - halfOuterStroke
        val bottom = EtaSignalGeometry.CENTER_Y + halfOuterStroke

        assertTrue(left >= 0f)
        assertTrue(top >= 0f)
        assertTrue(right <= EtaSignalGeometry.VIEWPORT)
        assertTrue(bottom <= EtaSignalGeometry.VIEWPORT)
    }

    @Test
    fun `flip motion is clipped vertically from top to bottom`() {
        val start = EtaFlipMotion.frame(0f)
        val middle = EtaFlipMotion.frame(0.5f)
        val end = EtaFlipMotion.frame(1f)

        assertEquals(-1f, start.incoming.translationYFraction, 0f)
        assertEquals(0f, start.outgoing.translationYFraction, 0f)
        assertEquals(0f, start.incoming.alpha, 0f)
        assertEquals(1f, start.outgoing.alpha, 0f)
        assertEquals(-90f, start.incoming.rotationXDegrees, 0f)

        assertTrue(middle.incoming.translationYFraction < 0f)
        assertTrue(middle.outgoing.translationYFraction > 0f)
        assertEquals(-0.5f, middle.incoming.translationYFraction, 0.0001f)
        assertEquals(0.5f, middle.outgoing.translationYFraction, 0.0001f)
        assertEquals(0.5f, middle.incoming.alpha, 0f)
        assertEquals(0.5f, middle.outgoing.alpha, 0f)

        assertEquals(0f, end.incoming.translationYFraction, 0f)
        assertEquals(1f, end.outgoing.translationYFraction, 0f)
        assertEquals(1f, end.incoming.alpha, 0f)
        assertEquals(0f, end.outgoing.alpha, 0f)
        assertEquals(90f, end.outgoing.rotationXDegrees, 0f)

        assertFalse(EtaFlipMotion.frame(-2f).incoming.translationYFraction < -1f)
        assertFalse(EtaFlipMotion.frame(4f).outgoing.translationYFraction > 1f)
    }

    @Test
    fun `float rect union covers both glyph bounds`() {
        val union = FloatRect(2f, -3f, 10f, 8f).union(FloatRect(0f, 1f, 12f, 6f))

        assertEquals(FloatRect(0f, -3f, 12f, 8f), union)
    }
}

