package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.badlogic.gdx.utils.Scaling
import com.unciv.ui.images.ImageGetter
import kotlin.math.ceil

/** The cutout is drawn as quads so the same atlas and SpriteBatch can draw it and the rim. */
private class CircularImage(private val region: TextureRegion, private val zoom: Float) : BaseDrawable() {
    private val quad = FloatArray(20)

    override fun draw(batch: Batch, x: Float, y: Float, width: Float, height: Float) {
        val centerX = x + width / 2
        val centerY = y + height / 2
        val tint = batch.packedColor
        for (segment in 0 until SEGMENTS) {
            vertex(0, centerX, centerY, 0f, 0f, tint)
            val a = segment * MathUtils.PI2 / SEGMENTS
            val b = (segment + 1) * MathUtils.PI2 / SEGMENTS
            val ax = MathUtils.cos(a)
            val ay = MathUtils.sin(a)
            val bx = MathUtils.cos(b)
            val by = MathUtils.sin(b)
            vertex(1, centerX + ax * width / 2, centerY + ay * height / 2, ax, ay, tint)
            vertex(2, centerX + bx * width / 2, centerY + by * height / 2, bx, by, tint)
            vertex(3, centerX, centerY, 0f, 0f, tint)
            batch.draw(region.texture, quad, 0, quad.size)
        }
    }

    private fun vertex(index: Int, x: Float, y: Float, u: Float, v: Float, color: Float) {
        val offset = index * 5
        quad[offset] = x
        quad[offset + 1] = y
        quad[offset + 2] = color
        quad[offset + 3] = MathUtils.lerp(region.u, region.u2, .5f + u / (2 * zoom))
        quad[offset + 4] = MathUtils.lerp(region.v, region.v2, .5f - v / (2 * zoom))
    }
}

private const val SEGMENTS = 48

internal open class Round(picture: String?, fallback: Drawable?, size: Float = 50f, off: Boolean = false,
                          private val withRing: Boolean = false, zoom: Float = 1f) : Group() {
    init {
        isTransform = false
        touchable = Touchable.childrenOnly
        val side = HudStyle.points(size)
        setSize(side, side)
        val inset = side * if (withRing) .135f else .06f
        val region = picture?.let(InterfaceArt::region)
        val pictured = region != null
        val backing = Image(ImageGetter.getCircleDrawable()).apply {
            color = Color.valueOf("#191713")
            setBounds(inset, inset, side - inset * 2, side - inset * 2)
        }
        addActor(backing)
        if (pictured || fallback != null) {
            val pictureInset = if (pictured) inset else inset + side * .12f
            addActor(Image(if (region != null) CircularImage(region, zoom.coerceAtLeast(1f)) else fallback, Scaling.stretch).apply {
                setBounds(pictureInset, pictureInset, side - pictureInset * 2, side - pictureInset * 2)
                if (off) color = Color.valueOf("#777777")
            })
        }
        InterfaceArt.icon(if (withRing) "pieces/ring" else "pieces/rim")?.let { rim ->
            val margin = side * .022f
            addActor(Image(rim).apply {
                setBounds(-margin, -margin, side + margin * 2, side + margin * 2)
                if (off) color = Color.valueOf("#8c8c8c")
            })
        }
    }
}

internal class Ring(picture: String?, fallback: Drawable?, size: Float = 82f, part: Float = 1f,
                    tone: Tone = Tone.Blue, zoom: Float = 1f) : Round(picture, fallback, size, withRing = true, zoom = zoom) {
    enum class Tone(val light: String, val dark: String) {
        Blue("#8fd3fa", "#3f9fd6"), Violet("#d3adff", "#9660cf"), Green("#a9dc7c", "#5fae3c"),
        Amber("#f0bb62", "#cf8527"), Gold("#ffe08a", "#d9a93a"), Red("#ef8a72", "#b8402f"), Pale("#f4f0e4", "#b9b3a3"),
    }

    private val fill = RingFill(tone, part)
    init {
        fill.setSize(width, height)
        addActor(fill)
    }

    fun setProgress(progress: Float) {
        fill.part = progress
    }

    private class RingFill(tone: Tone, var part: Float) : Actor() {
        private val light = Color.valueOf(tone.light)
        private val dark = Color.valueOf(tone.dark)
        private val colorBuffer = Color()
        private val region = ImageGetter.getWhiteDotDrawable().region
        private val vertices = FloatArray(SEGMENTS * 20)

        init { touchable = Touchable.disabled }

        override fun draw(batch: Batch, parentAlpha: Float) {
            val progress = part.takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: 0f
            val count = ceil(progress * SEGMENTS).toInt()
            if (count == 0) return
            val half = width / 2f
            val inner = width * (39.3f / 104f)
            val outer = width * (46.6f / 104f)
            val centerX = x + half
            val centerY = y + half
            for (i in 0 until count) {
                val start = i.toFloat() / SEGMENTS
                val end = ((i + 1f) / SEGMENTS).coerceAtMost(progress)
                val a = (0.25f - start) * MathUtils.PI2
                val b = (0.25f - end) * MathUtils.PI2
                val shade = colorBuffer.set(light).lerp(dark, end).apply { this.a = parentAlpha }.toFloatBits()
                vertex(i * 20, centerX, centerY, inner, a, shade)
                vertex(i * 20 + 5, centerX, centerY, outer, a, shade)
                vertex(i * 20 + 10, centerX, centerY, outer, b, shade)
                vertex(i * 20 + 15, centerX, centerY, inner, b, shade)
            }
            batch.draw(region.texture, vertices, 0, count * 20)
        }

        private fun vertex(index: Int, x: Float, y: Float, radius: Float, angle: Float, tint: Float) {
            vertices[index] = x + MathUtils.cos(angle) * radius
            vertices[index + 1] = y + MathUtils.sin(angle) * radius
            vertices[index + 2] = tint
            vertices[index + 3] = region.u
            vertices[index + 4] = region.v
        }
    }
}
