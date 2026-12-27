package com.unciv.renderer3d

import com.unciv.renderer3d.dev.BenchmarkReport
import com.unciv.renderer3d.dev.BenchmarkResult
import com.unciv.renderer3d.dev.FrameTimes
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class BenchmarkReportTest {
    @Test
    fun `one frame is every percentile`() {
        val times = FrameTimes(doubleArrayOf(7.5))
        assertEquals(1, times.count)
        assertEquals(7.5, times.median, 0.0)
        assertEquals(7.5, times.p95, 0.0)
        assertEquals(7.5, times.worst, 0.0)
    }

    @Test
    fun `20 unsorted frames give the 10th as median and the 19th as 95 percent`() {
        val times = FrameTimes(doubleArrayOf(13.0, 2.0, 19.0, 7.0, 1.0, 20.0, 5.0, 11.0, 16.0, 9.0, 4.0, 18.0, 3.0, 14.0, 8.0, 12.0, 6.0, 17.0, 10.0, 15.0))
        assertEquals(20, times.count)
        assertEquals(10.0, times.median, 0.0)
        assertEquals(19.0, times.p95, 0.0)
        assertEquals(20.0, times.worst, 0.0)
    }

    @Test
    fun `500 frames give the 250th as median and the 475th as 95 percent`() {
        val times = FrameTimes(DoubleArray(500) { (500 - it).toDouble() })
        assertEquals(250.0, times.median, 0.0)
        assertEquals(475.0, times.p95, 0.0)
        assertEquals(500.0, times.worst, 0.0)
    }

    @Test
    fun `the array given stays as it was`() {
        val given = doubleArrayOf(3.0, 1.0, 2.0)
        val copy = given.copyOf()
        FrameTimes(given)
        assertArrayEquals(copy, given, 0.0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `no frames at all is an error`() {
        FrameTimes(DoubleArray(0))
    }

    @Test
    fun `tables with a part one result lacks`() {
        val first = BenchmarkResult(
            "High", "Near",
            frame = FrameTimes(doubleArrayOf(13.0, 2.0, 19.0, 7.0, 1.0, 20.0, 5.0, 11.0, 16.0, 9.0, 4.0, 18.0, 3.0, 14.0, 8.0, 12.0, 6.0, 17.0, 10.0, 15.0)),
            processor = FrameTimes(doubleArrayOf(6.0)),
            graphics = FrameTimes(doubleArrayOf(4.5, 3.5, 5.25)),
            parts = linkedMapOf("Terrain" to 1.5, "Units" to 0.25, "Shadows" to 2.0),
            drawCalls = 1055, triangles = 2_290_000L,
        )
        val second = BenchmarkResult(
            "Low", "Far",
            frame = FrameTimes(doubleArrayOf(8.0, 2.0)),
            processor = FrameTimes(doubleArrayOf(1.0)),
            graphics = FrameTimes(doubleArrayOf(1.5, 2.5)),
            parts = linkedMapOf("Terrain" to 2.0, "Units" to 0.5),
            drawCalls = 980, triangles = 1_500_000L,
        )
        val expected = """
            | Quality | Zoom | Median | 95% | Worst | Processor | Graphics card | Draw calls | Triangles |
            | --- | --- | --- | --- | --- | --- | --- | --- | --- |
            | High | Near | 10.00 | 19.00 | 20.00 | 6.00 | 4.50 | 1,055 | 2.29M |
            | Low | Far | 2.00 | 8.00 | 8.00 | 1.00 | 1.50 | 980 | 1.50M |

            | Quality | Zoom | Terrain | Units | Shadows |
            | --- | --- | --- | --- | --- |
            | High | Near | 1.50 | 0.25 | 2.00 |
            | Low | Far | 2.00 | 0.50 | - |
        """.trimIndent() + "\n"
        assertEquals(expected, BenchmarkReport.toMarkdown(listOf(first, second)))
    }

    @Test
    fun `no results give no text`() {
        assertEquals("", BenchmarkReport.toMarkdown(emptyList()))
    }
}
