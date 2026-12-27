@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.unciv.renderer3d.dev

import com.badlogic.gdx.Audio
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics
import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.unciv.UncivGame
import java.io.File
import java.nio.ByteBuffer
import java.nio.channels.Channels
import java.util.Locale

/**
 * Films the game picture by picture: each shows 1/60 s more, however long it took to draw. So films are smooth on any computer.
 *
 * What was to be heard is written next to it, as lines of seconds, volume and file. Only for the GL thread.
 */
internal class Film(private val name: String) {
    private val width = Gdx.graphics.backBufferWidth
    private val height = Gdx.graphics.backBufferHeight
    private val pixels = ByteBuffer.allocateDirect(width * height * 4)
    private val encoder = ProcessBuilder("ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb0", "-s", "${width}x$height", "-r", "$RATE", "-i", "-",
        "-vf", "vflip", "-c:v", "libx264", "-preset", "veryfast", "-crf", "12", "-pix_fmt", "yuv420p", File(GameHarness.out, "$name.mp4").path)
        .redirectErrorStream(true).redirectOutput(File(GameHarness.out, "$name.log")).start()
    private val picture = Channels.newChannel(encoder.outputStream)
    private val batch = SpriteBatch()

    /** Where the mouse is, in pixels from the top left, or `null` for none in the picture */
    var pointer: Pair<Float, Float>? = null

    /** @param script gets the seconds since the start, before each picture is drawn */
    fun shoot(seconds: Float, script: (Float) -> Unit) {
        heard.clear()
        for (frame in 0 until (seconds * RATE).toInt()) {
            now = frame / RATE.toFloat()
            deltaTime.setFloat(Gdx.graphics, 1f / RATE)
            runPosted()
            pointer?.let { Gdx.input.inputProcessor.mouseMoved(it.first.toInt(), it.second.toInt()) }
            script(now)
            UncivGame.Current.render()
            pointer?.let { drawPointer(it.first, it.second) }
            pixels.clear()
            Gdx.gl.glReadPixels(0, 0, width, height, GL20.GL_RGBA, GL20.GL_UNSIGNED_BYTE, pixels)
            while (pixels.hasRemaining()) picture.write(pixels)
        }
        picture.close()
        GameHarness.check("$name was filmed", encoder.waitFor() == 0)
        File(GameHarness.out, "$name.sounds").writeText(heard.joinToString("") { it + "\n" })
        batch.dispose()
    }

    /** The application does this between pictures, which there is no time for here */
    private fun runPosted() {
        val application = Gdx.app as Lwjgl3Application
        @Suppress("UNCHECKED_CAST")
        val posted = runnables.get(application) as com.badlogic.gdx.utils.Array<Runnable>
        val now = synchronized(posted) { posted.toList().also { posted.clear() } }
        for (runnable in now) runnable.run()
    }

    private fun drawPointer(x: Float, y: Float) {
        batch.projectionMatrix.setToOrtho2D(0f, 0f, width.toFloat(), height.toFloat())
        batch.begin()
        batch.draw(arrow, x - 2, height - y - arrow.height + 2)
        batch.end()
    }

    companion object {
        const val RATE = 60
        private var now = 0f
        private val heard = ArrayList<String>()
        private val deltaTime = Lwjgl3Graphics::class.java.getDeclaredField("deltaTime").apply { isAccessible = true }
        private val runnables = Lwjgl3Application::class.java.getDeclaredField("runnables").apply { isAccessible = true }

        /** Sounds are written down instead of played from now on */
        fun listen() {
            UncivGame.Current.settings.soundEffectsVolume = 0.5f
            Gdx.audio = object : Audio by Gdx.audio {
                override fun newSound(file: FileHandle) = WrittenSound(file)
            }
        }

        private class WrittenSound(private val file: FileHandle) : Sound {
            override fun play() = play(1f)
            override fun play(volume: Float): Long {
                heard += String.format(Locale.ROOT, "%.3f %.2f %s", now, volume, file.path())
                return 1
            }
            override fun play(volume: Float, pitch: Float, pan: Float) = play(volume)
            override fun loop() = 1L
            override fun loop(volume: Float) = 1L
            override fun loop(volume: Float, pitch: Float, pan: Float) = 1L
            override fun stop() {}
            override fun pause() {}
            override fun resume() {}
            override fun dispose() {}
            override fun stop(soundId: Long) {}
            override fun pause(soundId: Long) {}
            override fun resume(soundId: Long) {}
            override fun setLooping(soundId: Long, looping: Boolean) {}
            override fun setPitch(soundId: Long, pitch: Float) {}
            override fun setVolume(soundId: Long, volume: Float) {}
            override fun setPan(soundId: Long, pan: Float, volume: Float) {}
        }

        /** The usual arrow, as the real one is not part of the picture */
        private val arrow by lazy {
            val scale = 4
            val outline = intArrayOf(2, 2, 2, 24, 7, 19, 11, 27, 15, 25, 11, 17, 18, 17)
            val large = Pixmap(22 * scale, 30 * scale, Pixmap.Format.RGBA8888)
            fun inside(x: Float, y: Float, grow: Float): Boolean {
                var result = false
                var near = Float.MAX_VALUE
                for (i in 0 until 7) {
                    val ax = outline[i * 2].toFloat(); val ay = outline[i * 2 + 1].toFloat()
                    val bx = outline[(i * 2 + 2) % 14].toFloat(); val by = outline[(i * 2 + 3) % 14].toFloat()
                    if ((ay > y) != (by > y) && x < (bx - ax) * (y - ay) / (by - ay) + ax) result = !result
                    val t = (((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / ((bx - ax) * (bx - ax) + (by - ay) * (by - ay))).coerceIn(0f, 1f)
                    near = minOf(near, kotlin.math.hypot(x - ax - t * (bx - ax), y - ay - t * (by - ay)))
                }
                return result || near < grow
            }
            for (x in 0 until large.width) for (y in 0 until large.height) {
                val px = (x + 0.5f) / scale; val py = (y + 0.5f) / scale
                if (inside(px, py, 0f)) large.drawPixel(x, y, Color.rgba8888(Color.WHITE))
                else if (inside(px, py, 1.4f)) large.drawPixel(x, y, Color.rgba8888(0.05f, 0.05f, 0.05f, 1f))
            }
            val small = Pixmap(33, 45, Pixmap.Format.RGBA8888)
            small.filter = Pixmap.Filter.BiLinear
            small.drawPixmap(large, 0, 0, large.width, large.height, 0, 0, small.width, small.height)
            large.dispose()
            Texture(small)
        }
    }
}
