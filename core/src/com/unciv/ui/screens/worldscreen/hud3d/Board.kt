package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.NinePatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.Scaling
import com.unciv.models.translations.tr
import com.unciv.ui.images.ImageGetter
import kotlin.math.abs
import kotlin.math.max

internal enum class Material(val file: String, val tileWidth: Float = 460f, val tileHeight: Float = 260f) {
    Walnut("wood", 1600f, 900f),
    Leather("leather"), GreenLeather("leather-green"), VioletLeather("leather-violet"),
    RedLeather("leather-red"), BrownLeather("leather-brown"),
    BlueEnamel("enamel-blue"), VioletEnamel("enamel-violet"), RedEnamel("enamel-red"), GreenEnamel("enamel-green"),
    Bone("bone", 380f, 308f);
}

/** A prototype border image with its original slice sizes and overhang. */
internal open class PrototypePatch(patch: NinePatch, overhang: Float = 2f) : NinePatchDrawable(patch) {
    private val edge = HudStyle.points(overhang)

    override fun draw(batch: Batch, x: Float, y: Float, width: Float, height: Float) =
        draw(batch, x, y, 0f, 0f, width, height, 1f, 1f, 0f)

    override fun draw(batch: Batch, x: Float, y: Float, originX: Float, originY: Float,
                      width: Float, height: Float, scaleX: Float, scaleY: Float, rotation: Float) {
        super.draw(batch, x - edge, y - edge, originX + edge, originY + edge, width + 2 * edge, height + 2 * edge,
            scaleX, scaleY, rotation)
    }
}

internal class MaterialPatch(
    material: Material,
    frame: NinePatch,
    texture: Texture,
    private val seam: NinePatch? = null
) : PrototypePatch(frame) {
    private val region = TextureRegion(texture)
    private val tileWidth = HudStyle.points(material.tileWidth)
    private val tileHeight = HudStyle.points(material.tileHeight)
    private val walnut = material == Material.Walnut

    override fun draw(batch: Batch, x: Float, y: Float, originX: Float, originY: Float,
                      width: Float, height: Float, scaleX: Float, scaleY: Float, rotation: Float) {
        val inset = HudStyle.points(2f)
        val insideWidth = (width - 2 * inset).coerceAtLeast(0f)
        val insideHeight = (height - 2 * inset).coerceAtLeast(0f)
        val u = if (walnut) abs(x * 1.3f + y * .7f) % max(1f, tileWidth - width) / tileWidth else 0f
        val v = if (walnut) abs(y * 1.1f + x * .4f) % max(1f, tileHeight - height) / tileHeight else 0f
        region.setRegion(u, v, u + insideWidth / tileWidth, v + insideHeight / tileHeight)
        batch.draw(region, x + inset, y + inset, originX - inset, originY - inset,
            insideWidth, insideHeight, scaleX, scaleY, rotation)
        if (seam != null && width >= HudStyle.points(170f) && height >= HudStyle.points(76f)) {
            val seamInset = HudStyle.points(4f)
            val packed = batch.packedColor
            val color = batch.color
            batch.setColor(color.r, color.g, color.b, color.a * .62f)
            seam.draw(batch, x + seamInset, y + seamInset, originX - seamInset, originY - seamInset,
                width - 2 * seamInset, height - 2 * seamInset, scaleX, scaleY, rotation)
            batch.packedColor = packed
        }
        super.draw(batch, x, y, originX, originY, width, height, scaleX, scaleY, rotation)
    }
}

internal fun materialPatch(material: Material, edge: String, stitched: Boolean = false): NinePatchDrawable? {
    val texture = InterfaceArt.surface(material.file) ?: return null
    val patch = InterfaceArt.patch(edge) ?: return null
    return MaterialPatch(material, patch, texture, if (stitched) InterfaceArt.patch("seam") else null)
}

internal fun prototypePatch(name: String, overhang: Float = 2f) = InterfaceArt.patch(name)?.let { PrototypePatch(it, overhang) }

internal fun materialSurface(material: Material, repeatWidth: Float = material.tileWidth, repeatHeight: Float = material.tileHeight) =
    InterfaceArt.surface(material.file)?.let { texture ->
        object : BaseDrawable() {
            private val region = TextureRegion(texture)
            override fun draw(batch: Batch, x: Float, y: Float, width: Float, height: Float) {
                region.setRegion(0f, 0f, width / HudStyle.points(repeatWidth), height / HudStyle.points(repeatHeight))
                batch.draw(region, x, y, width, height)
            }
        }
    }

internal open class Board(vararg screws: Int) : Table() {
    private val fasteners = screws.map { corner ->
        corner to Image(InterfaceArt.icon("pieces/screw") ?: ImageGetter.getCircleDrawable()).apply { touchable = Touchable.disabled }
    }

    init {
        background = materialPatch(Material.Walnut, "edge") ?: PanelShape.Panel.create()
        for ((_, screw) in fasteners) addActor(screw)
    }

    override fun layout() {
        super.layout()
        val size = HudStyle.points(10f)
        val inset = HudStyle.points(5f)
        for ((corner, screw) in fasteners) {
            val x = if (Align.isLeft(corner)) inset else width - size - inset
            val y = if (Align.isBottom(corner)) inset else height - size - inset
            screw.setBounds(x, y, size, size)
        }
    }
}

internal class Well(kind: Material = Material.Leather, plain: Boolean = false) : Table() {
    init {
        background = materialPatch(kind, "inlay", kind.name.endsWith("Leather") && !plain) ?: PanelShape.Inset.create()
    }
}

internal class Note(words: String, blue: Boolean = false, translate: Boolean = true) : Table() {
    val label = HudStyle.label(words, translate = translate)

    init {
        background = prototypePatch(if (blue) "key-blue" else "key-dark") ?: PanelShape.Note.create()
        pad(0f)
        add(label).growX().minWidth(0f).pad(0f, HudStyle.points(7f), 0f, HudStyle.points(7f))
    }
}

internal class Nameplate(words: String) : Table() {
    init {
        background = prototypePatch("nameplate")?.apply { setMinSize(0f, 0f) } ?: PanelShape.Paper.create()
        pad(HudStyle.points(4f), HudStyle.points(8f), HudStyle.points(4f), HudStyle.points(8f))
        val screw = InterfaceArt.icon("pieces/screw")
        if (screw != null) add(Image(screw)).size(HudStyle.points(9f)).padLeft(HudStyle.points(3f)).padRight(HudStyle.points(6f))
        add(HudStyle.label(words.tr(hideIcons = true, hideStats = true), 17f, HudStyle.boneText, medium = true, translate = false).apply {
            setAlignment(Align.center)
            setEllipsis(true)
        }).growX().minWidth(0f).center()
        if (screw != null) add(Image(screw)).size(HudStyle.points(9f)).padLeft(HudStyle.points(6f)).padRight(HudStyle.points(3f))
    }
}

internal class Heading(words: String, expanded: Boolean? = null) : Table() {
    init {
        background = prototypePatch("strip", 0f) ?: PanelShape.Header.create()
        if (expanded != null) add(HudStyle.label(if (expanded) "−" else "+", 18f, HudStyle.woodQuiet, translate = false)).padRight(HudStyle.points(10f))
        add(HudStyle.label(words.tr().uppercase(), 14.5f, HudStyle.woodText, medium = true, translate = false)).growX()
        pad(0f, HudStyle.points(12f), 0f, HudStyle.points(12f))
    }
}

internal class Picture(file: String) : Stack(), Disposable {
    private val texture = InterfaceArt.openPicture(file)

    init {
        val view = texture?.let { TextureRegionDrawable(TextureRegion(it)) } ?: ImageGetter.getDrawable("OtherIcons/World")
        add(Table().apply {
            clip()
            add(Image(view, Scaling.fill)).grow().pad(HudStyle.points(2f))
        })
        add(Image(prototypePatch("picture") ?: PanelShape.BannerEdge.create()))
        touchable = Touchable.disabled
    }

    override fun dispose() {
        texture?.dispose()
    }
}
