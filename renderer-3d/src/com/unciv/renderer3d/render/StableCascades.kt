package com.unciv.renderer3d.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.GL30
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.badlogic.gdx.graphics.glutils.GLFrameBuffer
import com.badlogic.gdx.math.Vector3
import net.mgsx.gltf.scene3d.lights.DirectionalShadowLight
import net.mgsx.gltf.scene3d.scene.CascadeShadowMap
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow

/** Has a depth texture with hardware comparison instead of the packed color of gdx-gltf */
class DepthShadowLight(size: Int) : DirectionalShadowLight(size, size) {
    override fun createFrameBuffer(width: Int, height: Int): FrameBuffer {
        val buffer = GLFrameBuffer.FrameBufferBuilder(width, height)
            // Never drawn to, but libGDX can't do without. So at least a small one.
            .addColorTextureAttachment(GL30.GL_R8, GL30.GL_RED, GL20.GL_UNSIGNED_BYTE)
            .addDepthTextureAttachment(GL30.GL_DEPTH_COMPONENT24, GL20.GL_UNSIGNED_INT)
            .build()
        buffer.textureAttachments[1].bind()
        Gdx.gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL30.GL_TEXTURE_COMPARE_MODE, GL30.GL_COMPARE_REF_TO_TEXTURE)
        Gdx.gl.glTexParameteri(GL20.GL_TEXTURE_2D, GL30.GL_TEXTURE_COMPARE_FUNC, GL20.GL_LEQUAL)
        buffer.textureAttachments[1].setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        return buffer
    }

    val depthTexture: Texture get() = fbo.textureAttachments[1]
    val texelSize get() = cam.viewportWidth / fbo.width

    fun fit(center: Vector3, radius: Float, casterDistance: Float) {
        setCenter(center)
        setViewport(2 * radius, 2 * radius, 0f, 2 * (radius + casterDistance))
        validate()
    }
}

/**
 * gdx-gltf's cascades follow the exact view frustum, so shadow texels slide over the ground whenever the camera moves.
 * These have sizes quantized to steps and centers snapped to whole texels instead.
 */
class StableCascades(size: Int, count: Int) : CascadeShadowMap(1) {
    /** All that is in sight */
    val far = DepthShadowLight(size)
    /** Only the closer part, thus with sharper shadows. The same as [far] if there is just one. */
    val near = if (count == 1) far else DepthShadowLight(size)
    val all = listOf(near, far).distinct()
    private val corners = Array(8) { Vector3() }
    private val center = Vector3()
    private val right = Vector3()
    private val up = Vector3()

    init {
        lights.add(near)
    }

    /** [sunDirection] points away from the sun */
    fun update(camera: Camera, sunDirection: Vector3, parts: List<DepthShadowLight> = all) {
        for (light in parts) {
            light.direction.set(sunDirection).nor()
            light.camera.up.set(0f, 0f, -1f)
        }
        for (light in parts) fit(light, camera, 0f, if (light === far) 1f else NEAR_PART)
    }

    private fun fit(light: DepthShadowLight, camera: Camera, from: Float, to: Float) {
        val points = camera.frustum.planePoints
        center.setZero()
        for (i in 0 until 4) {
            corners[i].set(points[i]).lerp(points[i + 4], from)
            corners[i + 4].set(points[i]).lerp(points[i + 4], to)
        }
        corners.forEach { center.add(it) }
        center.scl(1 / 8f)
        val exact = corners.maxOf { it.dst(center) }
        val step = 1.12
        val radius = step.pow(ceil(ln(exact.toDouble()) / ln(step))).toFloat()

        right.set(light.direction).crs(0f, 0f, -1f).nor()
        up.set(right).crs(light.direction).nor()
        val texel = 2 * radius / light.frameBuffer.width
        fun snap(axis: Vector3) {
            val position = center.dot(axis)
            center.mulAdd(axis, floor(position / texel) * texel - position)
        }
        snap(right)
        snap(up)
        light.fit(center, radius, CASTER_DISTANCE)
    }

    override fun dispose() {
        super.dispose() // disposes near
        if (far !== near) far.dispose()
    }

    private companion object {
        const val NEAR_PART = 0.42f
        const val CASTER_DISTANCE = 4f
    }
}
