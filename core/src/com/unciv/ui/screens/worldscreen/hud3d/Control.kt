package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox
import com.badlogic.gdx.scenes.scene2d.ui.Slider
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.unciv.ui.components.input.onChange
import com.unciv.ui.components.widgets.AutoScrollPane
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.basescreen.BaseScreen

/** Retains keyboard and checked-state behavior of Scene2D while using the lever artwork. */
internal class Lever(on: Boolean, action: (Boolean) -> Unit) : CheckBox("", style(46f, 70f)) {
    init {
        label.remove()
        isChecked = on
        onChange { action(isChecked) }
    }

    companion object {
        private fun style(width: Float, height: Float) =
            CheckBoxStyle(BaseScreen.skin.get(CheckBoxStyle::class.java)).apply { setArtwork(this, width, height) }

        fun setArtwork(style: CheckBoxStyle, width: Float, height: Float, responsive: Boolean = false) {
            fun face(on: Boolean, fallback: Drawable?, tint: Color? = null): Drawable? {
                val image = InterfaceArt.icon("outside/toggle-${if (on) "on" else "off"}") ?: return fallback
                val state: Drawable = if (tint == null) image else image.tint(tint)
                state.minWidth = HudStyle.points(width)
                state.minHeight = HudStyle.points(height)
                return if (responsive && fallback != null) WindowDrawable(fallback, state) else state
            }
            style.checkboxOn = face(true, style.checkboxOn)
            style.checkboxOff = face(false, style.checkboxOff)
            style.checkboxOver = face(false, style.checkboxOver, Color.valueOf("#fff9ed"))
            style.checkboxOnOver = face(true, style.checkboxOnOver, Color.valueOf("#fff9ed"))
            style.checkboxOnDisabled = face(true, style.checkboxOnDisabled, HudStyle.off)
            style.checkboxOffDisabled = face(false, style.checkboxOffDisabled, HudStyle.off)
        }
    }
}

/** The look can change with window size while legacy widgets still hold a shared skin style. */
internal class WindowDrawable(private val original: Drawable, private val material: Drawable) : BaseDrawable(original) {
    private val current get() = if (HudStyle.active) material else original
    override fun getMinWidth() = current.minWidth
    override fun getMinHeight() = current.minHeight
    override fun draw(batch: Batch, x: Float, y: Float, width: Float, height: Float) = current.draw(batch, x, y, width, height)
}

internal object RailControls {
    fun slider(value: Float, min: Float = 0f, max: Float = 100f, step: Float = 1f, marks: Int = 0, changed: (Float) -> Unit): Slider {
        val style = materialSlider(BaseScreen.skin.get("default-horizontal", Slider.SliderStyle::class.java))
        return SliderWithMarks(min, max, step, style, marks).apply {
            this.value = value
            onChange { changed(this.value) }
        }
    }

    private class SliderWithMarks(min: Float, max: Float, step: Float, style: Slider.SliderStyle, private val marks: Int) :
        Slider(min, max, step, false, style) {
        private val mark = ImageGetter.getWhiteDotDrawable().tint(Color.valueOf("#8f8163"))
        private val activeFill = style.knobBefore

        override fun draw(batch: Batch, parentAlpha: Float) {
            val knobHalf = (style.knob?.minWidth ?: 0f) * 0.5f
            val travel = (width - knobHalf * 2f).coerceAtLeast(1f)
            if (marks > 1) for (index in 0 until marks)
                mark.draw(batch, x + knobHalf + travel * index / (marks - 1), y, HudStyle.points(1.5f), HudStyle.points(7f))
            style.knobBefore = if (visualPercent <= 0.001f) null else activeFill
            super.draw(batch, parentAlpha)
        }
    }

    fun materialSlider(from: Slider.SliderStyle, responsive: Boolean = false) = Slider.SliderStyle(from).apply {
        fun select(old: Drawable?, material: Drawable?): Drawable? {
            if (material == null) return old
            return if (responsive && old != null) WindowDrawable(old, material) else material
        }
        background = select(background, prototypePatch("rail")?.apply { setMinSize(0f, HudStyle.points(10f)) })
        knobBefore = select(knobBefore, InterfaceArt.icon("pieces/fill")?.apply { setMinSize(0f, HudStyle.points(5.4f)) })
        val handle = InterfaceArt.icon("pieces/knob")?.apply { setMinSize(HudStyle.points(28f), HudStyle.points(28f)) }
        knob = select(knob, handle)
        knobOver = select(knobOver, handle)
        knobDown = select(knobDown, handle)
    }
}

internal class Bar(var progress: Float, tone: Ring.Tone = Ring.Tone.Blue) : Actor() {
    private val rail = prototypePatch("rail") ?: PanelShape.Inset.create()
    private val fill = ImageGetter.getWhiteDotDrawable()
    private val tint = Color.valueOf(tone.light)
    private val shade = Color.valueOf(tone.dark)

    init { touchable = Touchable.disabled }

    override fun draw(batch: Batch, parentAlpha: Float) {
        val packed = batch.packedColor
        batch.setColor(1f, 1f, 1f, parentAlpha)
        rail.draw(batch, x, y, width, height)
        val inset = HudStyle.points(2.5f)
        val fillWidth = (width - inset * 2).coerceAtLeast(0f) * progress.coerceIn(0f, 1f)
        if (fillWidth > 0f) {
            val fillHeight = (height - inset * 2).coerceAtLeast(0f)
            batch.setColor(shade.r, shade.g, shade.b, parentAlpha)
            fill.draw(batch, x + inset, y + inset, fillWidth, fillHeight)
            batch.setColor(tint.r, tint.g, tint.b, parentAlpha)
            fill.draw(batch, x + inset, y + inset + fillHeight * .55f, fillWidth, fillHeight * .45f)
        }
        batch.packedColor = packed
    }
}

internal open class Scroll(contents: Actor, horizontal: Boolean = false) : AutoScrollPane(contents, rodStyle(horizontal)) {
    init {
        setScrollingDisabled(!horizontal, horizontal)
        setOverscroll(false, false)
        setFadeScrollBars(false)
        setScrollBarPositions(true, true)
        if (horizontal) {
            // Support both horizontal trackpad swipes and standard vertical mouse wheels on horizontal trays.
            addListener(object : InputListener() {
                override fun scrolled(event: InputEvent?, x: Float, y: Float, amountX: Float, amountY: Float): Boolean {
                    if (maxX <= 0.5f) return false
                    val delta = if (amountX != 0f) amountX else amountY
                    if (delta == 0f) return false
                    scrollX = (scrollX + delta * HudStyle.points(72f)).coerceIn(0f, maxX)
                    return true
                }
            })
        }
    }

    private companion object {
        fun rodStyle(horizontal: Boolean) = ScrollPaneStyle().apply {
            val extent = HudStyle.points(9f)
            val thumb = InterfaceArt.icon("pieces/slide")
            val track = prototypePatch(if (horizontal) "rail" else "scroll")
            if (horizontal) {
                hScroll = track?.apply { setMinSize(0f, extent) }
                hScrollKnob = thumb?.apply { setMinSize(extent, extent) }
            } else {
                vScroll = track?.apply { setMinSize(extent, 0f) }
                vScrollKnob = thumb?.apply { setMinSize(extent, extent) }
            }
        }
    }
}

internal class Across(contents: Actor, position: Float = 0f) : Scroll(contents, horizontal = true) {
    private var initialPosition: Float? = HudStyle.points(position)

    override fun layout() {
        super.layout()
        val position = initialPosition ?: return
        initialPosition = null
        scrollX = position
        updateVisualScroll()
    }
}
