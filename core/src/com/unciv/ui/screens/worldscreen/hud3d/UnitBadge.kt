package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.unciv.ui.images.ImageGetter

/** The five sides from ui/unit.js, drawn in the same batch as the round friendly flags. */
internal class EnemyBadge : TextureRegionDrawable(ImageGetter.getWhiteDotDrawable().region) {
    private val faces = FloatArray(5 * 20)
    private val xs = floatArrayOf(.5f, 1f, .82f, .18f, 0f)
    private val ys = floatArrayOf(1f, .62f, 0f, 0f, .62f)

    override fun draw(batch: Batch, x: Float, y: Float, width: Float, height: Float) {
        val centerX = x + width / 2f
        val centerY = y + height / 2f
        val tint = batch.packedColor
        for (side in xs.indices) {
            val next = (side + 1) % xs.size
            vertex(side * 20, centerX, centerY, tint)
            vertex(side * 20 + 5, x + xs[side] * width, y + ys[side] * height, tint)
            vertex(side * 20 + 10, x + xs[next] * width, y + ys[next] * height, tint)
            vertex(side * 20 + 15, centerX, centerY, tint)
        }
        batch.draw(region.texture, faces, 0, faces.size)
    }

    private fun vertex(offset: Int, x: Float, y: Float, tint: Float) {
        faces[offset] = x
        faces[offset + 1] = y
        faces[offset + 2] = tint
        faces[offset + 3] = region.u
        faces[offset + 4] = region.v
    }
}
