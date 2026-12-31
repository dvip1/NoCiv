package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.unciv.models.UncivSound
import com.unciv.models.translations.tr
import com.unciv.ui.components.extensions.getCloseButton
import com.unciv.ui.components.extensions.setBlockedReason
import com.unciv.ui.components.fonts.Fonts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter

internal enum class KeyTone(val asset: String, val fallback: PanelShape) {
    Blue("key-blue", PanelShape.Prominent), Dark("key-dark", PanelShape.Button),
    Green("key-green", PanelShape.ButtonPositive), Red("key-red", PanelShape.ButtonNegative),
    Violet("key-violet", PanelShape.Prominent), Bone("key-bone", PanelShape.ButtonSelected),
}

internal fun keyFace(tone: KeyTone) = (prototypePatch(tone.asset) ?: tone.fallback.create()).apply { setMinSize(0f, 0f) }

internal class Key(words: String, tone: KeyTone = KeyTone.Blue, large: Boolean = false, icon: YieldIcon? = null,
                   reason: String? = null, tip: String? = null, translate: Boolean = true, action: () -> Unit) :
    TextButton(if (translate) words.tr() else words, style(tone)) {

    init {
        val horizontal = HudStyle.points(if (large) 24f else 12f)
        pad(0f, horizontal, 0f, horizontal)
        label.setFontScale(HudStyle.textSize(if (large) 22f else 17.5f) / Fonts.ORIGINAL_FONT_SIZE)
        if (icon != null) {
            val size = HudStyle.points(if (large) 26f else 22f)
            clearChildren()
            add(Good(icon)).size(size).padRight(HudStyle.points(9f))
            add(label)
        }
        defaults().minHeight(HudStyle.points(if (large) 46f else 34f))
        labelCell?.minHeight(HudStyle.points(if (large) 46f else 34f))
        if (reason != null) {
            isDisabled = true
            style = TextButtonStyle(style).apply {
                up = disabled
                over = disabled
                down = disabled
                fontColor = HudStyle.off
                overFontColor = HudStyle.off
                disabledFontColor = HudStyle.off
            }
            label.color = HudStyle.off
        }
        onActivation(UncivSound.Paper) { if (reason == null) action() }
        if (reason != null) setBlockedReason(reason) else hover(this, tip)
    }

    companion object {
        private fun style(tone: KeyTone) = TextButtonStyle().apply {
            up = keyFace(tone)
            over = keyFace(tone).tint(Color.valueOf("#fff7ed")).apply { this.minHeight = 0f; this.minWidth = 0f }
            down = keyFace(tone).tint(Color.valueOf("#d6cbbb")).apply { this.minHeight = 0f; this.minWidth = 0f }
            disabled = keyFace(KeyTone.Dark).apply { this.minHeight = 0f; this.minWidth = 0f }
            font = HudStyle.font(medium = true)
            fontColor = if (tone == KeyTone.Bone) HudStyle.boneText else HudStyle.text
            overFontColor = if (tone == KeyTone.Bone) HudStyle.boneText else Color.WHITE
            disabledFontColor = HudStyle.off
        }
    }
}

internal fun closeKey(action: () -> Unit) = Stack().apply {
    add(Image(ImageGetter.getCircleDrawable()).apply { color = Color.valueOf("#a08d63") })
    add(Table().apply {
        val button = getCloseButton(HudStyle.points(26f), HudStyle.points(14f),
            Color.valueOf("#7c2620"), HudStyle.woodText, action)
        add(button).grow().pad(HudStyle.points(1.25f))
    })
}

internal class Keys(options: List<String>, selected: Int, stretch: Boolean = false, onChange: (Int) -> Unit) : Table() {
    private val keys = options.mapIndexed { index, words ->
        val button = Key(words, KeyTone.Dark) { select(index); onChange(index) }
        button.pad(0f, HudStyle.points(if (stretch) 8f else 20f), 0f, HudStyle.points(if (stretch) 8f else 20f))
        val cell = add(button).height(HudStyle.points(36f)).padRight(HudStyle.points(-3f))
        if (stretch) cell.growX().uniformX()
        button
    }

    init {
        left()
        select(selected)
    }

    private fun select(selected: Int) {
        for ((index, button) in keys.withIndex()) button.style = if (index == selected) {
            val chosen = keyFace(KeyTone.Bone)
            TextButton.TextButtonStyle(button.style).apply {
                up = chosen
                down = chosen
                over = chosen
                fontColor = HudStyle.boneText
                overFontColor = HudStyle.boneText
            }
        } else {
            val dark = keyFace(KeyTone.Dark)
            TextButton.TextButtonStyle(button.style).apply {
                up = dark
                down = dark
                over = dark
                fontColor = HudStyle.text
                overFontColor = Color.WHITE
            }
        }
    }
}
