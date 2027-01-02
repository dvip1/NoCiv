package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.ui.components.extensions.setBlockedReason
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter

internal class Medal(words: String, picture: Actor, size: Float, lines: List<String> = emptyList(),
                     held: Boolean = false, reason: String? = null, maxWidth: Float = 0f, action: () -> Unit) : Table() {
    init {
        val hollow = Stack()
        if (held) {
            hollow.add(Image(ImageGetter.getCircleDrawable()).apply { color = Color.valueOf("#05070a") })
            hollow.add(Table().apply {
                add(Image(ImageGetter.getCircleDrawable()).apply { color = Color.valueOf("#e6c36a") })
                    .grow().pad(HudStyle.points(1.5f))
            })
            hollow.add(Table().apply {
                add(Image(ImageGetter.getCircleDrawable()).apply { color = Color.valueOf("#0d0b0a") })
                    .grow().pad(HudStyle.points(4.5f))
            })
        } else {
            hollow.add(Image(InterfaceArt.icon("pieces/rim-pale") ?: ImageGetter.getCircleDrawable()).apply {
                color = Color.valueOf("#5d5038")
            })
            hollow.add(Table().apply {
                add(Image(ImageGetter.getCircleDrawable()).apply { color = Color.valueOf("#0d0b0a") })
                    .grow().pad(HudStyle.points(3f))
            })
        }
        hollow.add(Table().apply { add(picture).size(HudStyle.points(size)) })
        add(hollow).size(HudStyle.points(size + 10f)).row()
        val color = when { reason != null -> HudStyle.off; held -> HudStyle.gold; else -> HudStyle.text }
        val textColor = when { reason != null -> HudStyle.off; else -> Color.valueOf("#d5dadd") }
        add(HudStyle.label(words, 18f, color, medium = true, translate = false).apply {
            setAlignment(Align.center)
            wrap = true
        }).growX().minWidth(0f).padTop(HudStyle.points(10f)).row()
        for (line in lines) {
            val lineSize = if (line.length > 32) 14.5f else 15.5f
            add(wordsLine(line, lineSize, textColor, Align.center, iconSize = 16f, maxWidth = maxWidth))
                .growX().minWidth(0f).padTop(HudStyle.points(2f)).row()
        }
        if (reason != null) setBlockedReason(reason)
        onActivation(action)
    }
}
