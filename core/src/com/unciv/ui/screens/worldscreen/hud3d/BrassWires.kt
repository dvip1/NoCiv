package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.unciv.ui.images.ImageGetter
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sign

/**
 * Draws smooth rounded-corner brass prerequisite wires in a single SpriteBatch pass
 * (with subtle 2pt drop shadows), shared by the Research tree and Policy branch trees.
 */
internal class BrassWires : Actor() {
    data class Wire(val points: FloatArray, val width: Float, val color: Color, val priority: Int = 0)

    private val wires = ArrayList<Wire>()
    private val shadowColor = Color(0f, 0f, 0f, 0.58f)
    private val region = ImageGetter.getWhiteDotDrawable().region
    private val quad = FloatArray(20)

    init {
        touchable = Touchable.disabled
    }

    fun clearWires() {
        wires.clear()
    }

    fun addStraight(x1: Float, y1: Float, x2: Float, y2: Float, width: Float, color: Color, priority: Int = 0) {
        wires.add(Wire(floatArrayOf(x1, y1, x2, y2), width, color, priority))
    }

    /** Horizontal-first elbow wire used by the Research tree: H -> Q -> V -> Q -> H. */
    fun addHorizontalElbow(
        x1: Float, y1: Float, x2: Float, y2: Float,
        midX: Float, maxRadius: Float, width: Float, color: Color, priority: Int = 0,
    ) {
        if (kotlin.math.abs(y2 - y1) < 0.5f) {
            addStraight(x1, y1, x2, y2, width, color, priority)
            return
        }
        val r = min(maxRadius, kotlin.math.abs(y2 - y1) / 2f)
        val s = sign(y2 - y1)
        val pts = ArrayList<Float>(32)
        fun pt(px: Float, py: Float) { pts.add(px); pts.add(py) }
        pt(x1, y1)
        pt(midX - r, y1)
        addQuadArc(pts, midX - r, y1, midX, y1, midX, y1 + s * r)
        pt(midX, y2 - s * r)
        addQuadArc(pts, midX, y2 - s * r, midX, y2, midX + r, y2)
        pt(x2, y2)
        wires.add(Wire(pts.toFloatArray(), width, color, priority))
    }

    /** Vertical-first elbow wire used by Policy branches: V -> Q -> H -> Q -> V. */
    fun addVerticalElbow(
        x1: Float, y1: Float, x2: Float, y2: Float,
        midY: Float, maxRadius: Float, width: Float, color: Color, priority: Int = 0,
    ) {
        if (kotlin.math.abs(x2 - x1) < 0.5f) {
            addStraight(x1, y1, x2, y2, width, color, priority)
            return
        }
        val r = min(maxRadius, min(kotlin.math.abs(x2 - x1) / 2f, min(kotlin.math.abs(midY - y1), kotlin.math.abs(y2 - midY))))
        val sx = sign(x2 - x1)
        val sy = sign(y2 - y1)
        val pts = ArrayList<Float>(32)
        fun pt(px: Float, py: Float) { pts.add(px); pts.add(py) }
        pt(x1, y1)
        pt(x1, midY - sy * r)
        addQuadArc(pts, x1, midY - sy * r, x1, midY, x1 + sx * r, midY)
        pt(x2 - sx * r, midY)
        addQuadArc(pts, x2 - sx * r, midY, x2, midY, x2, midY + sy * r)
        pt(x2, y2)
        wires.add(Wire(pts.toFloatArray(), width, color, priority))
    }

    fun finishSorting() {
        wires.sortBy { it.priority }
    }

    private fun addQuadArc(out: MutableList<Float>, x0: Float, y0: Float, cx: Float, cy: Float, x1: Float, y1: Float) {
        val steps = 5
        for (i in 1..steps) {
            val t = i.toFloat() / steps
            val omt = 1f - t
            out.add(omt * omt * x0 + 2f * omt * t * cx + t * t * x1)
            out.add(omt * omt * y0 + 2f * omt * t * cy + t * t * y1)
        }
    }

    override fun draw(batch: Batch, parentAlpha: Float) {
        if (wires.isEmpty()) return
        val ox = x
        val oy = y
        val shadowShift = HudStyle.points(2f)
        val shadowPacked = Color(shadowColor.r, shadowColor.g, shadowColor.b, shadowColor.a * parentAlpha).toFloatBits()

        for (wire in wires) {
            val hw = wire.width * 0.5f
            drawPolyline(batch, wire.points, ox, oy - shadowShift, hw, shadowPacked)
            val tint = Color(wire.color.r, wire.color.g, wire.color.b, wire.color.a * parentAlpha).toFloatBits()
            drawPolyline(batch, wire.points, ox, oy, hw, tint)
        }
    }

    private fun drawPolyline(batch: Batch, pts: FloatArray, ox: Float, oy: Float, hw: Float, packedColor: Float) {
        val count = pts.size / 2
        if (count < 2) return
        val u = region.u
        val v = region.v
        for (i in 0 until count - 1) {
            val ax = ox + pts[i * 2]
            val ay = oy + pts[i * 2 + 1]
            val bx = ox + pts[(i + 1) * 2]
            val by = oy + pts[(i + 1) * 2 + 1]
            val dx = bx - ax
            val dy = by - ay
            val len = hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (len < 0.01f) continue
            val nx = -dy / len * hw
            val ny = dx / len * hw
            // Slight overlap at segment joints avoids hairline cracks along curved arcs
            val ex = dx / len * (hw * 0.45f)
            val ey = dy / len * (hw * 0.45f)
            val sax = if (i == 0) ax else ax - ex
            val say = if (i == 0) ay else ay - ey
            val sbx = if (i == count - 2) bx else bx + ex
            val sby = if (i == count - 2) by else by + ey
            setVertex(0, sax + nx, say + ny, packedColor, u, v)
            setVertex(1, sax - nx, say - ny, packedColor, u, v)
            setVertex(2, sbx - nx, sby - ny, packedColor, u, v)
            setVertex(3, sbx + nx, sby + ny, packedColor, u, v)
            batch.draw(region.texture, quad, 0, quad.size)
        }
    }

    private fun setVertex(index: Int, vx: Float, vy: Float, tint: Float, u: Float, v: Float) {
        val o = index * 5
        quad[o] = vx
        quad[o + 1] = vy
        quad[o + 2] = tint
        quad[o + 3] = u
        quad[o + 4] = v
    }
}
