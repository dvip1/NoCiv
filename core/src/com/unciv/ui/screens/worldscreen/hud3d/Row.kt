package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.ui.Button
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.unciv.ui.components.extensions.setBlockedReason
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter

internal class Row(title: String, detail: String? = null, picture: Actor? = null, right: Actor? = null,
                   selected: Boolean = false, last: Boolean = false, reason: String? = null, action: (() -> Unit)? = null) :
    Button(ButtonStyle()) {
    init {
        val body = Table()
        val size = HudStyle.points(46f)
        if (picture != null) body.add(picture).size(size).padRight(HudStyle.points(8f))
        val words = Table()
        val heading = HudStyle.label(title, 18f, if (reason == null) HudStyle.text else HudStyle.off, medium = true)
        heading.setEllipsis(true)
        words.add(heading).growX().left().row()
        if (detail != null) words.add(HudStyle.label(detail, 14.5f, if (reason == null) HudStyle.quiet else HudStyle.off)
            .apply { setEllipsis(true) }).growX().left()
        body.add(words).growX()
        if (right != null) body.add(right).padLeft(HudStyle.points(8f))
        add(body).growX().height(HudStyle.points(49f)).pad(0f, HudStyle.points(3f), 0f, HudStyle.points(10f)).row()
        if (!last) add(ImageGetter.getDot(Color.valueOf("#8f816366"))).growX().height(HudStyle.points(1f)).padLeft(size)
        if (selected) background = materialPatch(Material.BlueEnamel, "inlay")
        if (reason != null) {
            isDisabled = true
            setBlockedReason(reason)
        }
        if (action != null) onActivation(action)
    }
}
