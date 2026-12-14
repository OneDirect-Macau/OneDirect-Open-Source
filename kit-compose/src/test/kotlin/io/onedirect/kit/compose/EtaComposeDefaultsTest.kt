package io.onedirect.kit.compose

import androidx.compose.ui.graphics.toArgb
import io.onedirect.kit.visual.EtaFlipMotion
import org.junit.Assert.assertEquals
import org.junit.Test

class EtaComposeDefaultsTest {
    @Test
    fun `compose defaults preserve approved inactive signal color and duration`() {
        assertEquals(0xFFD1D1D6.toInt(), EtaWaveInactiveColor.toArgb())
        assertEquals(480, EtaFlipMotion.DURATION_MILLIS)
    }
}
