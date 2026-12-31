package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.utils.Align
import com.unciv.models.ruleset.tile.ResourceType
import com.unciv.models.stats.Stat
import com.unciv.models.stats.Stats
import com.unciv.models.translations.tr
import com.unciv.ui.images.ImageGetter
import kotlin.math.ceil
import kotlin.math.max

/**
 *  Signs that lie on the land of the 3D map: what a tile yields, its resource and its improvement.
 *
 *  Their shadow on the ground is part of the picture, see `prototype/make/ground.py`, so all sizes here are of the sign without it.
 *  They come from one atlas and have no transform of their own, thus all of them can be drawn in one go.
 *  [WorldMapProjection3D][com.unciv.ui.screens.worldscreen.worldmap.WorldMapProjection3D] flattens them like the ground.
 */
internal object GroundSign {
    /** Part of the picture that is the sign */
    private const val SIGN = 0.8f
    /** The sign is that much above the middle of the picture */
    private const val RISE = 0.016f
    /** For land that was explored but isn't seen at the moment */
    private val unseen = Color(0.6f, 0.62f, 0.64f, 1f)

    val available get() = HudStyle.active && InterfaceArt.region("ground/food") != null

    fun resource(name: String, size: Float, amount: Int): Actor {
        val tone = when (ImageGetter.ruleset.tileResources[name]?.resourceType) {
            ResourceType.Bonus -> "green"
            ResourceType.Strategic -> "steel"
            else -> "amber"
        }
        val sign = medallion("resource/$name", tone, "ResourceIcons/$name", size)
        if (amount > 0) sign.addActor(number(amount.tr(), size * .5f).apply { setPosition(sign.width, 0f, Align.bottomRight) })
        return sign
    }

    fun improvement(name: String, size: Float, isPillaged: Boolean): Actor {
        val sign = medallion("improvement/$name", "grey", "ImprovementIcons/$name", size)
        if (isPillaged) sign.addActor(ImageGetter.getImage("ImprovementIcons/Pillaged").apply {
            setSize(size * .6f, size * .6f)
            setPosition(sign.width, 0f, Align.bottomRight)
        })
        return sign
    }

    /** The bright rim of a resource that its owner can use */
    fun connected(size: Float): Actor = Pieces(size).apply { picture("connected", 0f, 0f, size) }

    /** @param limit so many of the same lie next to each other, more are shown as a number */
    fun yields(stats: Stats, size: Float = 12.5f, limit: Int = 4): Group {
        val signs = ArrayList<Pair<Stat, Int>>()
        for ((stat, amount) in stats) {
            val count = amount.toInt()
            if (count in 1..limit) repeat(count) { signs += stat to 1 } else if (count > 0) signs += stat to count
        }
        val group = Pieces(0f)
        val rows = if (signs.size <= 5) listOf(signs) else signs.chunked(ceil(signs.size / 2f).toInt())
        var y = (rows.size - 1) * size * .92f
        var widest = 0f
        val filled = rows.map { row ->
            val actors = ArrayList<Actor>()
            var x = 0f
            for ((stat, count) in row) {
                actors += group.picture(stat.name.lowercase(), x, y, size) ?: continue
                x += size * .92f
                if (count == 1) continue
                val number = number(count.tr(), size * .92f).apply { setPosition(x - size * .08f, y + size / 2, Align.left) }
                group.addActor(number)
                actors += number
                x += number.width
            }
            y -= size * .92f
            widest = max(widest, x)
            actors to x
        }
        for ((actors, width) in filled) for (actor in actors) actor.moveBy((widest - width) / 2, 0f)
        group.setSize(widest, rows.size * size * .92f)
        return group
    }

    fun setSeen(sign: Actor, isSeen: Boolean) {
        val color = if (isSeen) Color.WHITE else unseen
        if (sign is Pieces) for (child in sign.children) if (child is Image) child.color = color
    }

    private fun medallion(own: String, tone: String, icon: String, size: Float) = Pieces(size).apply {
        if (picture(own, 0f, 0f, size) != null) return@apply
        // Added by a mod
        picture("blank-$tone", 0f, 0f, size)
        if (ImageGetter.imageExists(icon)) addActor(ImageGetter.getImage(icon).apply {
            setBounds(size * .24f, size * .24f, size * .52f, size * .52f)
        })
    }

    private fun number(text: String, size: Float): Group = Pieces(0f).apply {
        val labels = listOf(Color(0f, 0f, 0f, .85f), HudStyle.text).map {
            HudStyle.label(text, size / HudStyle.points(1f), it, medium = true, translate = false).apply {
                setAlignment(Align.center)
                pack()
            }
        }
        for ((label: Label, shift) in labels.zip(listOf(.5f, 0f))) {
            label.setPosition(shift, -shift)
            addActor(label)
        }
        setSize(labels[0].width, labels[0].height)
    }

    /** Without a transform, which would end the batch each time */
    private class Pieces(size: Float) : Group() {
        init {
            isTransform = false
            touchable = Touchable.disabled
            setSize(size, size)
        }

        fun picture(name: String, x: Float, y: Float, size: Float): Image? {
            val drawable = InterfaceArt.icon("ground/$name") ?: return null
            val full = size / SIGN
            val image = Image(drawable)
            image.setBounds(x - (full - size) / 2, y - (full - size) / 2 - RISE * full, full, full)
            addActor(image)
            return image
        }
    }
}
