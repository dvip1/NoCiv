package com.unciv.renderer3d

import com.unciv.models.metadata.GameSettings.MapQuality3D
import com.unciv.renderer3d.game.QualityChooser
import org.junit.Assert.assertEquals
import org.junit.Test

class QualityChooserTest {
    /** Low to ultra as measured on a Radeon 860M laptop, see docs/PERFORMANCE.md */
    private val at1080p = listOf(1.18f, 3.17f, 7.51f, 8.60f)
    private val at1440p = listOf(1.80f, 4.93f, 11.37f, 12.56f)
    private val measured = ArrayList<MapQuality3D>()

    /** @param slower How many times slower than that laptop */
    private fun choose(times: List<Float>, slower: Float = 1f): MapQuality3D {
        measured.clear()
        return QualityChooser.choose { measured += it; times[it.ordinal] * slower }
    }

    @Test
    fun `chooses what the benchmark shows to be smooth`() {
        assertEquals(MapQuality3D.Ultra, choose(at1080p))
        assertEquals(MapQuality3D.High, choose(at1440p))
    }

    @Test
    fun `slower computers get less, faster ones more`() {
        assertEquals(MapQuality3D.High, choose(at1080p, slower = 1.5f))
        assertEquals(MapQuality3D.Medium, choose(at1080p, slower = 2f))
        assertEquals(MapQuality3D.Low, choose(at1080p, slower = 7f))
        assertEquals(MapQuality3D.Ultra, choose(at1440p, slower = 0.3f))
    }

    @Test
    fun `slow computers don't have to draw what is too much for them`() {
        choose(at1080p, slower = 7f)
        assertEquals(listOf(MapQuality3D.Low), measured)
        choose(at1080p, slower = 2f)
        assertEquals(listOf(MapQuality3D.Low, MapQuality3D.Medium, MapQuality3D.High), measured)
    }
}
