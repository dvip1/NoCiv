package com.unciv.ui.screens.worldscreen.unit

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.ui.components.extensions.pad
import com.unciv.ui.components.extensions.setBlockedReason
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.worldscreen.worldmap.WorldMapHolder
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle
import com.unciv.ui.screens.worldscreen.hud3d.hover
import com.unciv.view.MapUnitView

class IdleUnitButton (
    private val unitTable: UnitTable,
    private val tileMapHolder: WorldMapHolder,
    val previous: Boolean,
    keyShortcutBind: KeyboardBinding,
    compact: Boolean = false,
) : Table() {

    val image = ImageGetter.getImage("OtherIcons/BackArrow")

    private val compactButton = compact
    private val face = if (compact) ImageGetter.getImage("OtherIcons/BackArrow").apply {
        val size = HudStyle.points(12f)
        setSize(size, size)
        if (!previous) {
            setOrigin(Align.center)
            rotateBy(180f)
        }
        color = HudStyle.woodQuiet
    } else image

    init {
        val imageSize = 25f
        if(!previous) {
            image.setSize(imageSize, imageSize)
            image.setOrigin(Align.center)
            image.rotateBy(180f)
        }
        touchable = Touchable.enabled
        if (compact) {
            val size = HudStyle.points(12f)
            add(face).size(size).center()
            hover(this, if (previous) "The unit before" else "The next unit")
        } else add(image).size(imageSize).pad(10f,20f)
        enable()
        keyShortcuts.add(keyShortcutBind)
        onActivation (binding = keyShortcutBind) {

            val idleUnits = unitTable.worldScreen.selectedGameView.civView.getUnits().filter { it.isIdle() }
            if (idleUnits.isEmpty()) return@onActivation

            val selectedUnit = unitTable.selectedUnit
            val unitToSelect: MapUnitView
            if (selectedUnit == null || !idleUnits.contains(selectedUnit))
                unitToSelect = idleUnits.first()
            else {
                var index = idleUnits.indexOf(selectedUnit)
                if (previous) index-- else index++
                index += idleUnits.size
                index %= idleUnits.size // for looping
                unitToSelect = idleUnits[index]
            }

            tileMapHolder.setCenterPosition(unitToSelect.getTile().position())
            unitTable.selectUnit(unitToSelect)
            unitTable.worldScreen.shouldUpdate = true
        }
    }

    fun enable() {
        face.color = if (compactButton) HudStyle.woodQuiet else Color.WHITE
        setBlockedReason(null)
    }

    fun disable() {
        face.color = if (compactButton) HudStyle.off else Color.GRAY
        setBlockedReason("No unit is waiting for orders")
    }
}
