// The world screen keeps most of what a player can do internal
@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.unciv.renderer3d.dev

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.backends.lwjgl3.CountingGL30
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.math.Vector2
import com.unciv.UncivGame
import com.unciv.logic.files.UncivFiles
import com.unciv.models.metadata.GameSettings.MapQuality3D
import com.unciv.renderer3d.dev.GameHarness.capture
import com.unciv.renderer3d.dev.GameHarness.check
import com.unciv.renderer3d.dev.GameHarness.closePopups
import com.unciv.renderer3d.dev.GameHarness.map
import com.unciv.renderer3d.dev.GameHarness.onGL
import com.unciv.renderer3d.dev.GameHarness.out
import com.unciv.renderer3d.dev.GameHarness.settle
import com.unciv.renderer3d.dev.GameHarness.waitFor
import com.unciv.renderer3d.dev.GameHarness.world
import com.unciv.renderer3d.dev.LateGame.read
import com.unciv.renderer3d.game.QualityChooser
import com.unciv.renderer3d.render.MapRenderer3D
import com.unciv.renderer3d.render.ShaderLibrary
import com.unciv.ui.screens.worldscreen.worldmap.WorldMapRenderer3D
import org.lwjgl.opengl.GL32
import org.lwjgl.opengl.GL33
import java.io.File
import java.lang.management.ManagementFactory
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * How fast the game is on this computer, in the crowded world of [LateGame]. See docs/PERFORMANCE.md.
 *
 * Each frame shows nearly the same in every run, however long it takes: the camera moves by frames, not by time.
 */
internal object Benchmark {
    private const val FRAMES = 600
    /** The last ones drag the map quickly, which needs both shadow maps in every frame. More than 1 in 20, so they count for the 95%. */
    private const val DRAGGED = 120
    private const val WARM_UP = 60
    /** Laptops get hot within seconds, and then slow down: without a rest, each result depends on what was measured before */
    private const val REST_SECONDS = 12L
    /** Heights of the view */
    private const val RADIUS = 0.4
    private const val SCROLL_PER_FRAME = 0.5 / 60
    private const val DRAG_PER_FRAME = 4.0 / 60
    private const val TURNS = 7
    /** What is drawn besides the map */
    private const val INTERFACE = "Interface"

    fun play(options: Map<String, String>) {
        val started = System.currentTimeMillis() - ManagementFactory.getRuntimeMXBean().startTime
        val qualities = options.getValue("benchmark").let { chosen ->
            if (chosen == "true") MapQuality3D.entries else chosen.split(',').map { MapQuality3D.valueOf(it) }
        }
        val size = options["window"] ?: "1920x1080"
        val (width, height) = size.split('x').map { it.toInt() }
        onGL {
            Gdx.graphics.setUndecorated(true) // A title bar would take some of the screen's height
            Gdx.graphics.setWindowedMode(width, height)
        }
        Thread.sleep(1000)
        val center = LateGame.prepare(options)
        val actual = onGL { "${Gdx.graphics.backBufferWidth}x${Gdx.graphics.backBufferHeight}" }
        check("the picture's size is $actual", actual == size)
        val quickly = onGL(timeoutSeconds = 60) { measureQuickly() }
        System.gc()
        val heap = Runtime.getRuntime().run { totalMemory() - freeMemory() } shr 20

        val results = ArrayList<BenchmarkResult>()
        for (quality in qualities) for ((name, zoom) in LateGame.zooms) {
            onGL { UncivGame.Current.settings.worldMap3DQuality = quality }
            LateGame.lookAt(center, zoom)
            settle("$quality $name")
            capture("$quality-$name".lowercase())
            Thread.sleep(REST_SECONDS * 1000)
            results += onGL(timeoutSeconds = 600) { measure(quality.name, name) }
            val result = results.last()
            println("HARNESS $quality $name: median %.2f ms, 95%% %.2f, worst %.2f, graphics card %.2f".format(Locale.ROOT, result.frame.median, result.frame.p95, result.frame.worst, result.graphics.median))
        }
        val memory = ComputerInfo.usedMemory()
        val turns = FrameTimes(DoubleArray(TURNS) { nextTurn() })
        val (read, shown) = load()

        val facts = ComputerInfo.describe() + linkedMapOf(
            "Graphics card" to onGL { Gdx.gl.glGetString(GL20.GL_RENDERER) + ", " + Gdx.gl.glGetString(GL20.GL_VERSION) },
            "Size" to actual,
            "Chosen by itself" to quickly,
            "Start until the main menu" to "%.1f s".format(Locale.ROOT, started / 1000.0),
            "Loading the game" to "%.1f s, and %.1f s more until the map is complete".format(Locale.ROOT, read, shown),
            "Next turn until one can play" to "median %.0f ms, worst %.0f ms of $TURNS".format(Locale.ROOT, turns.median, turns.worst),
            "Memory in use" to "$heap MB of Java objects, ${memory ?: "unknown"} MB altogether",
        )
        val report = facts.entries.joinToString("\n") { "- ${it.key}: ${it.value}" } + "\n\n" + BenchmarkReport.toMarkdown(results)
        File(out, "benchmark.md").writeText(report)
        println(report)
        check("GL error", onGL { Gdx.gl.glGetError() } == GL20.GL_NO_ERROR)
    }

    /** What the game measures at its first start, to compare with the tables */
    private fun measureQuickly(): String {
        val shaders = ShaderLibrary()
        val renderer = MapRenderer3D(shaders)
        val start = System.nanoTime()
        val times = QualityChooser.measuring(renderer) { measure -> MapQuality3D.entries.associateWith(measure) }
        val seconds = (System.nanoTime() - start) / 1e9
        renderer.dispose()
        shaders.dispose()
        val screen = Gdx.graphics.displayMode
        return "${QualityChooser.choose { times.getValue(it) }}, at ${screen.width}x${screen.height} " +
            times.entries.joinToString(prefix = "(", postfix = ")") { "%s %.2f ms".format(Locale.ROOT, it.key.name, it.value) } + ", measured in %.1f s".format(Locale.ROOT, seconds)
    }

    private fun measure(quality: String, zoom: String): BenchmarkResult {
        val middle = Vector2(map.scrollX, map.scrollY)
        val viewHeight = world.stage.height / map.scaleX
        var angle = 0.0
        fun frame(i: Int) {
            angle += (if (i % FRAMES < FRAMES - DRAGGED) SCROLL_PER_FRAME else DRAG_PER_FRAME) / RADIUS
            val distance = (RADIUS * viewHeight).toFloat()
            map.scrollTo(middle.x + distance * sin(angle).toFloat(), middle.y + distance * cos(angle).toFloat(), immediately = true)
            // What moves by itself does so at the same pace on every computer
            deltaTime.setFloat(Gdx.graphics, 1 / 60f)
            UncivGame.Current.render()
        }

        val counter = CountingGL30()
        LateGame.withoutDrawing(counter) { for (i in 0 until FRAMES) frame(i) }
        for (i in 0 until WARM_UP) frame(i)
        Gdx.gl.glFinish()

        angle = 0.0
        val renderer = WorldMapRenderer3D.getIfEnabled()!!.read("renderer") as MapRenderer3D
        val clock = GraphicsClock()
        val processor = DoubleArray(FRAMES)
        val fences = LongArray(FRAMES)
        renderer.onPass = { clock.mark(it?.name ?: INTERFACE) }
        try {
            for (i in 0 until FRAMES) {
                val start = System.nanoTime()
                clock.mark(INTERFACE)
                frame(i)
                clock.endFrame()
                processor[i] = (System.nanoTime() - start) / 1e6
                fences[i] = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0)
                Gdx.gl.glFlush() // As showing it would. Else the driver may keep it back until there is more to do.
                // As in play, the processor may prepare a frame while the graphics card draws the one before
                if (i > 0) GL32.glClientWaitSync(fences[i - 1], GL32.GL_SYNC_FLUSH_COMMANDS_BIT, 10_000_000_000L)
            }
        } finally {
            renderer.onPass = null
        }
        fences.forEach { GL32.glDeleteSync(it) }
        map.scrollTo(middle.x, middle.y, immediately = true)
        val (frames, drawn) = clock.read()
        val parts = drawn.flatMap { it.keys }.distinct()
        // For looking into what makes some frames slower than others
        File(out, "$quality-$zoom.csv".lowercase()).writeText((listOf("frame", "processor") + parts).joinToString(",") + "\n" +
            frames.indices.joinToString("\n") { i -> (listOf(frames[i], processor[i]) + parts.map { drawn[i][it] ?: 0.0 }).joinToString(",") { "%.3f".format(Locale.ROOT, it) } })
        return BenchmarkResult(quality, zoom, FrameTimes(frames), FrameTimes(processor), FrameTimes(drawn.map { it.values.sum() }.toDoubleArray()),
            parts.associateWith { part -> drawn.sumOf { it[part] ?: 0.0 } / FRAMES }, counter.draws / FRAMES, counter.triangles / FRAMES)
    }

    private val deltaTime = Lwjgl3Graphics::class.java.getDeclaredField("deltaTime").apply { isAccessible = true }

    /** When the graphics card gets to something, which is long after it was told to. While it waits for the processor, that counts for the part before. */
    private class GraphicsClock {
        private class Mark(val part: String?, val query: Int)
        private val marks = ArrayList<Mark>()

        fun mark(part: String) = add(part)
        fun endFrame() = add(null)
        private fun add(part: String?) {
            val query = GL33.glGenQueries()
            GL33.glQueryCounter(query, GL33.GL_TIMESTAMP)
            marks += Mark(part, query)
        }

        /**
         * Milliseconds for each frame: from when the one before was finished until it was, and by part.
         * The processor would see that less exactly, as the driver may tell it about two frames at once.
         */
        fun read(): Pair<DoubleArray, List<Map<String, Double>>> {
            Gdx.gl.glFinish()
            val times = marks.map { GL33.glGetQueryObjecti64(it.query, GL33.GL_QUERY_RESULT) / 1e6 }
            marks.forEach { GL33.glDeleteQueries(it.query) }
            val frames = arrayListOf(LinkedHashMap<String, Double>())
            for ((i, mark) in marks.withIndex()) {
                if (mark.part == null) frames += LinkedHashMap<String, Double>()
                else frames.last().merge(mark.part, times[i + 1] - times[i], Double::plus)
            }
            val ends = marks.indices.filter { marks[it].part == null }.map { times[it] }
            return DoubleArray(ends.size) { ends[it] - if (it == 0) times[0] else ends[it - 1] } to frames.dropLast(1)
        }
    }

    /** @return milliseconds */
    private fun nextTurn(): Double {
        closePopups()
        val before = world
        val turn = before.gameInfo.turns
        val start = System.nanoTime()
        onGL { before.nextTurn() }
        waitFor("turn after $turn", pause = 1) {
            UncivGame.Current.worldScreen.let { it != null && it !== before && it.gameInfo.turns > turn && it.isPlayersTurn }
        }
        return (System.nanoTime() - start) / 1e6
    }

    /** @return seconds until the game is there, and from then on until its map is complete */
    private fun load(): Pair<Double, Double> {
        val saved = UncivFiles.gameInfoToString(world.gameInfo)
        val start = System.nanoTime()
        GameHarness.load(UncivFiles.gameInfoFromString(saved))
        val loaded = System.nanoTime()
        waitFor("map", pause = 1) { !GameHarness.isBusy() }
        return (loaded - start) / 1e9 to (System.nanoTime() - loaded) / 1e9
    }
}
