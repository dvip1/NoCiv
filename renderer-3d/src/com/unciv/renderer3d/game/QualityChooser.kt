package com.unciv.renderer3d.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.unciv.models.metadata.GameSettings.MapQuality3D
import com.unciv.renderer3d.map.FixtureMap
import com.unciv.renderer3d.map.HexGeometry
import com.unciv.renderer3d.render.MapRenderer3D
import com.unciv.renderer3d.render.QualitySettings
import com.unciv.utils.Log
import kotlin.math.max

/**
 * Finds the best quality this computer can draw smoothly, by drawing a map where nobody sees it.
 *
 * Not the player's own map: that is nearly empty in the first turn, and full of cities, forests and units later.
 */
internal object QualityChooser {
    /** Milliseconds for a frame, for 60 of them in a second */
    private const val LIMIT = 16.7f
    /** How much longer a frame takes late in the game than what is measured here, relative to Low. It hardly depends on the quality.
     *  Found by comparing with the benchmark, see `docs/PERFORMANCE.md`. */
    private const val CROWD = 2.5f
    private const val FRAMES = 4
    private const val LEAST_ROUNDS = 3
    /** Graphics cards need a moment until they run at full speed */
    private const val LEAST_NANOS = 200_000_000L

    /** From the lowest on, so a slow computer never has to draw what is far too much for it
     *  @param measure Milliseconds for a frame */
    fun choose(measure: (MapQuality3D) -> Float): MapQuality3D {
        var best = MapQuality3D.Low
        val lowest = measure(best)
        for (quality in MapQuality3D.entries.drop(1)) {
            // None can be faster than Low
            if (lowest + CROWD * lowest > LIMIT || measure(quality) + CROWD * lowest > LIMIT) break
            best = quality
        }
        return best
    }

    /** Takes about a second. Afterwards the [renderer] is empty. */
    fun choose(renderer: MapRenderer3D) = measuring(renderer) { measure ->
        choose { quality -> measure(quality).also { Log.debug("3D map in quality %s: %s ms", quality, it) } }
    }

    /** Lets [action] measure milliseconds for a frame */
    fun <T> measuring(renderer: MapRenderer3D, action: ((MapQuality3D) -> Float) -> T): T {
        // The window may be small now and fill the screen later
        val screen = Gdx.graphics.displayMode
        val target = FrameBuffer(Pixmap.Format.RGBA8888, max(screen.width, Gdx.graphics.backBufferWidth), max(screen.height, Gdx.graphics.backBufferHeight), false)
        try {
            renderer.setMap(FixtureMap())
            return action { quality -> measure(renderer, QualitySettings.of(quality), target) }
        } finally {
            target.dispose()
            renderer.reset(0)
        }
    }

    private fun measure(renderer: MapRenderer3D, quality: QualitySettings, target: FrameBuffer): Float {
        renderer.quality = quality
        val center = HexGeometry.fromColumnRow(CENTER_COLUMN, CENTER_ROW)
        var moved = 0f
        fun drawFrames(): Long {
            val start = System.nanoTime()
            repeat(FRAMES) {
                moved += 0.01f
                renderer.camera.jump(HexGeometry.centerX(center) + moved, HexGeometry.centerY(center), ZOOM)
                renderer.update(0f)
                renderer.render(target, target.width, target.height)
            }
            Gdx.gl.glFinish()
            return System.nanoTime() - start
        }
        drawFrames() // Compiles shaders and uploads everything
        val start = System.nanoTime()
        var best = Long.MAX_VALUE
        var rounds = 0
        // Whatever else the computer is doing can only make it slower
        while (rounds++ < LEAST_ROUNDS || System.nanoTime() - start < LEAST_NANOS) best = minOf(best, drawFrames())
        return best / 1e6f / FRAMES
    }

    /** Forests, mountains, a river, a city and some water */
    private const val CENTER_COLUMN = -3
    private const val CENTER_ROW = -1
    private const val ZOOM = 0.5f
}
