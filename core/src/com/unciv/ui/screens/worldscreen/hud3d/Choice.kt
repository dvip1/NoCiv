package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align

internal class ChoiceBar(empty: String, button: String, why: String?, title: String? = null,
                         details: List<String> = emptyList(), picture: Actor? = null,
                         tone: KeyTone = KeyTone.Violet, onChoose: () -> Unit) : Table() {
    init {
        background = materialPatch(Material.Walnut, "edge") ?: PanelShape.Panel.create()
        pad(0f, HudStyle.points(20f), 0f, HudStyle.points(14f))
        if (title == null) {
            add(HudStyle.label(empty, 18f, HudStyle.woodQuiet).apply { setAlignment(Align.center) }).growX()
        } else {
            if (picture != null) add(picture).size(HudStyle.points(66f)).padRight(HudStyle.points(18f))
            add(HudStyle.label(title, 22f, HudStyle.woodText, medium = true).apply { wrap = true }).width(HudStyle.points(210f))
            add(Table().apply {
                for (line in details) add(HudStyle.label(line).apply { wrap = true }).growX().row()
            }).growX().padLeft(HudStyle.points(10f))
        }
        add(Key(button, tone, large = true, reason = why, action = onChoose)).width(HudStyle.points(226f))
    }
}
