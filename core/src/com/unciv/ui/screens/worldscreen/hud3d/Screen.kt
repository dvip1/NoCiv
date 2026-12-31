package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.models.translations.tr

/** A walnut frame with a desk surface and a centered title. Pass the in-game strip above it when applicable. */
internal class Screen(title: String, desk: Material = Material.Leather, keys: Actor? = null,
                      side: Actor? = null, strip: Actor? = null, onClose: () -> Unit) : Table() {
    val contents = Table()

    init {
        background = materialPatch(Material.Walnut, "edge") ?: PanelShape.Panel.create()
        pad(0f)
        if (strip != null) add(strip).height(HudStyle.points(33f)).growX().row()
        add(deskTitle(title, keys, side, onClose)).height(HudStyle.points(56f)).growX().row()
        val inner = Table().apply {
            background = materialPatch(desk, "screen") ?: PanelShape.Inset.create()
            pad(0f)
            add(contents).grow().pad(HudStyle.points(21f))
        }
        add(inner).grow().pad(0f, HudStyle.points(3f), HudStyle.points(3f), HudStyle.points(3f))
    }
}

internal fun deskTitle(title: String, keys: Actor? = null, side: Actor? = null, onClose: () -> Unit): Stack =
    Stack().apply {
        add(Table().apply {
            val label = HudStyle.label(title.tr(hideIcons = true), 25f, HudStyle.woodText, medium = true, translate = false)
            label.setAlignment(Align.center)
            label.setEllipsis(true)
            add(label).growX().center().pad(HudStyle.points(6f), HudStyle.points(180f), 0f, HudStyle.points(180f))
        })
        add(Table().apply {
            if (keys != null) add(keys).padLeft(HudStyle.points(26f)).padTop(HudStyle.points(4f))
            add().growX()
            if (side != null) add(side).padRight(HudStyle.points(18f)).padTop(HudStyle.points(4f))
            add(closeKey(onClose)).size(HudStyle.points(28f)).padRight(HudStyle.points(20f)).padTop(HudStyle.points(4f))
        })
    }
