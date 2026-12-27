package com.unciv.renderer3d.dev

import java.util.Locale

/** Milliseconds of many frames */
internal class FrameTimes(times: DoubleArray) {
    private val sorted: DoubleArray

    init {
        require(times.isNotEmpty()) { "No frames to measure" }
        sorted = times.sortedArray()
    }

    val count = times.size
    val median = nearestRank(50)
    /** 95 of 100 frames took at most this long */
    val p95 = nearestRank(95)
    val worst = sorted.last()

    /** Position ceil(percent / 100 * count), counted from 1; integers, so no rounding surprises */
    private fun nearestRank(percent: Int) = sorted[(percent * count + 99) / 100 - 1]
}

/** @property parts Average milliseconds on the graphics card, by the part of the picture, in the order they are drawn. Not the median, as shadows aren't drawn in every frame. */
internal class BenchmarkResult(
    val quality: String, val zoom: String,
    val frame: FrameTimes, val processor: FrameTimes, val graphics: FrameTimes,
    val parts: Map<String, Double>,
    val drawCalls: Int, val triangles: Long,
)

internal object BenchmarkReport {
    fun toMarkdown(results: List<BenchmarkResult>): String {
        if (results.isEmpty()) return ""
        val frames = table(
            listOf("Quality", "Zoom", "Median", "95%", "Worst", "Processor", "Graphics card", "Draw calls", "Triangles"),
            results.map { r ->
                listOf(r.quality, r.zoom, ms(r.frame.median), ms(r.frame.p95), ms(r.frame.worst),
                    ms(r.processor.median), ms(r.graphics.median),
                    String.format(Locale.ROOT, "%,d", r.drawCalls), String.format(Locale.ROOT, "%.2fM", r.triangles / 1e6))
            })
        val parts = results.flatMap { it.parts.keys }.distinct()
        val byPart = table(
            listOf("Quality", "Zoom") + parts,
            results.map { r -> listOf(r.quality, r.zoom) + parts.map { part -> r.parts[part]?.let { ms(it) } ?: "-" } })
        return frames + "\n\n" + byPart + "\n"
    }

    private fun table(header: List<String>, rows: List<List<String>>) =
        (listOf(row(header), row(header.map { "---" })) + rows.map { row(it) }).joinToString("\n")

    private fun row(cells: List<String>) = cells.joinToString(" | ", "| ", " |")

    private fun ms(value: Double) = String.format(Locale.ROOT, "%.2f", value)
}
