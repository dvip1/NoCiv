package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Button
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Scaling
import com.unciv.models.UncivSound
import com.unciv.models.ruleset.nation.Nation as RulesetNation
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter

internal class Disc(name: String, size: Float = 44f, fallback: String, tip: String? = null,
                    binding: KeyboardBinding? = null, action: (() -> Unit)? = null) : Button(ButtonStyle()) {
    init {
        val drawable = InterfaceArt.icon("discs/$name")
        if (drawable == null) {
            style = ButtonStyle(PanelShape.Button.create(), PanelShape.ButtonPressed.create(), null)
            add(ImageGetter.getImage(fallback)).size(HudStyle.points(size * .6f)).expand()
        } else {
            val over = drawable.tint(Color.valueOf("#f4f0e3"))
            val down = drawable.tint(Color.valueOf("#cfc5b2"))
            style = ButtonStyle(drawable, down, null).apply { this.over = over }
            // A Scene2D background otherwise insists on the texture's pixel size.
            for (state in listOf(style.up, style.down, style.over)) {
                state.minWidth = HudStyle.points(size)
                state.minHeight = HudStyle.points(size)
            }
        }
        setSize(HudStyle.points(size), HudStyle.points(size))
        if (action != null) {
            if (binding == null) onActivation(UncivSound.Paper) { action() }
            else onActivation(UncivSound.Paper, binding) { action() }
        } else if (tip == null) touchable = Touchable.disabled
        hover(this, tip)
    }
}

internal class Symbol(name: String, size: Float = 24f, fallback: String, tint: Color = Color.valueOf("#dfe6ea")) :
    Image(InterfaceArt.icon("symbols/$name") ?: ImageGetter.getDrawable(fallback), Scaling.fit) {
    private val sidePts = size
    init {
        setSize(HudStyle.points(sidePts), HudStyle.points(sidePts))
        color = tint
    }
    override fun getPrefWidth() = HudStyle.points(sidePts)
    override fun getPrefHeight() = HudStyle.points(sidePts)
}

internal enum class YieldIcon(val path: String, val fallback: String, val text: Color) {
    Food("food", "StatIcons/Food", HudStyle.food),
    Production("production", "StatIcons/Production", HudStyle.production),
    Gold("gold", "StatIcons/Gold", HudStyle.gold),
    Science("science", "StatIcons/Science", HudStyle.science),
    Culture("culture", "StatIcons/Culture", HudStyle.culture),
    Faith("faith", "StatIcons/Faith", HudStyle.faith),
    Happiness("happiness", "StatIcons/Happiness", HudStyle.happiness),
    Heart("heart", "StatIcons/Health", HudStyle.bad),
    Sun("sun", "StatIcons/Happiness", HudStyle.gold),
}

internal class Good(yield: YieldIcon, size: Float = 20f) :
    Image(InterfaceArt.icon("goods/${yield.path}") ?: ImageGetter.getDrawable(yield.fallback), Scaling.fit) {
    private val sidePts = size
    init {
        setSize(HudStyle.points(sidePts), HudStyle.points(sidePts))
        touchable = Touchable.disabled
    }
    override fun getPrefWidth() = HudStyle.points(sidePts)
    override fun getPrefHeight() = HudStyle.points(sidePts)
}

internal class Amount(val kind: YieldIcon, words: String = "", size: Float = 20f, plain: Boolean = false) : Table() {
    val label = HudStyle.label(words, 16f, if (plain) HudStyle.text else kind.text, medium = true, translate = false)

    init {
        add(Good(kind, size)).size(HudStyle.points(size))
        add(label).left().padLeft(HudStyle.points(6f))
    }
}

/** A nation's own colors and insignia, with an optional relationship lamp. */
internal class Nation(nation: RulesetNation, size: Float = 52f, mood: Mood? = null) : Group() {
    enum class Mood(val shade: String) { Friend("#8fd46a"), War("#e8745c"), Neutral("#cfd4d8") }

    companion object {
        // The enamel colors of the five insignia supplied by the prototype.
        val enamel = mapOf("America" to "#26367c", "Japan" to "#9c2a26", "Egypt" to "#8a7a1f",
            "Greece" to "#4577ad", "France" to "#33449e").mapValues { Color.valueOf(it.value) }

        private val enamelBase = Color.valueOf("#1f2226")
        private val antiqueIvory = Color.valueOf("#efe8d8")
        private val antiqueInk = Color.valueOf("#1b1713")

        private fun luminance(c: Color) = 0.2126f * c.r + 0.7152f * c.g + 0.0722f * c.b

        /** Antique muted enamel fill so raw ruleset RGBs sit naturally on walnut and green leather. */
        fun enamelColor(nation: RulesetNation): Color {
            enamel[nation.name]?.let { return it }
            val raw = nation.getOuterColor().cpy()
            val avg = (raw.r + raw.g + raw.b) / 3f
            // Desaturate harsh neon fills by ~26% and gently temper peak brightness
            raw.r = raw.r * 0.74f + avg * 0.26f
            raw.g = raw.g * 0.74f + avg * 0.26f
            raw.b = raw.b * 0.74f + avg * 0.26f
            raw.lerp(enamelBase, 0.22f)
            return raw
        }

        /** Readable emblem tint against the muted enamel medallion. */
        fun emblemColor(nation: RulesetNation, bg: Color): Color {
            if (nation.name in enamel) return antiqueIvory
            val raw = nation.getInnerColor().cpy()
            val avg = (raw.r + raw.g + raw.b) / 3f
            raw.r = raw.r * 0.80f + avg * 0.20f
            raw.g = raw.g * 0.80f + avg * 0.20f
            raw.b = raw.b * 0.80f + avg * 0.20f
            val bgLum = luminance(bg)
            val fgLum = luminance(raw)
            if (kotlin.math.abs(bgLum - fgLum) < 0.34f) {
                return if (bgLum < 0.45f) antiqueIvory else antiqueInk
            }
            return raw
        }
    }

    init {
        isTransform = false
        val side = HudStyle.points(size)
        setSize(side, side)
        val circle = ImageGetter.getCircleDrawable()
        addActor(Image(circle).apply {
            color = Color.valueOf("#a99a7c")
            setBounds(0f, 0f, side, side)
        })
        val rimInset = HudStyle.points(if (size > 60f) 3f else 2.5f)
        addActor(Image(circle).apply {
            color = Color.valueOf("#05080c")
            setBounds(rimInset, rimInset, side - rimInset * 2, side - rimInset * 2)
        })
        val enamelInset = rimInset + HudStyle.points(1.5f)
        val fillCol = enamelColor(nation)
        val background = Image(circle).apply {
            setBounds(enamelInset, enamelInset, side - enamelInset * 2, side - enamelInset * 2)
            color = fillCol
        }
        val badge = InterfaceArt.icon("nations/${nation.name.lowercase()}")
        val icon = badge ?: ImageGetter.getDrawable("NationIcons/${nation.name}".takeIf { ImageGetter.imageExists(it) } ?: "NationIcons/CityState")
        val insignia = Image(icon, Scaling.fit).apply {
            setBounds(side * .17f, side * .17f, side * .66f, side * .66f)
            if (badge == null) color = emblemColor(nation, fillCol)
        }
        addActor(background)
        addActor(insignia)
        if (mood != null) {
            val lamp = HudStyle.points(14f)
            addActor(Image(circle).apply {
                color = Color.valueOf("#877654")
                setBounds(HudStyle.points(1f), 0f, lamp, lamp)
            })
            addActor(Image(circle).apply {
                color = Color.valueOf(mood.shade)
                val edge = HudStyle.points(1.5f)
                setBounds(HudStyle.points(1f) + edge, edge, lamp - edge * 2, lamp - edge * 2)
            })
        }
    }
}
