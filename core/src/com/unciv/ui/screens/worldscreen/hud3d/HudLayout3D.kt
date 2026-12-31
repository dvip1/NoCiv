package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.utils.Align
import com.unciv.models.metadata.GameSettings
import com.unciv.ui.screens.worldscreen.WorldScreen
import kotlin.math.max

/**
 *  Arranges the widgets of the [WorldScreen] while [Hud3D] is active:
 *
 *  - Top: one slim bar. Numbers at the left, turn, help and menu at the right.
 *    Below its left end the buttons for other screens ([Launcher3D]), then research and goals ([Goals3D]). Below its right end notifications.
 *  - Bottom left: minimap, with information about the selected tile above it.
 *  - Bottom right: the next turn button. To its left, or above it if there is little room, the selected unit and what it can do.
 *  - Bottom center, in between: battle forecast.
 */
internal class HudLayout3D(private val worldScreen: WorldScreen) {
    companion object {
        /** Between widgets, and to the edges of the screen */
        const val GAP = 8f
    }

    private val stage = worldScreen.stage

    private fun Actor.rightEnd() = if (isVisible) x + width + GAP else GAP
    private fun Actor.topEnd() = if (isVisible) y + height + GAP else GAP

    /** Depends on the final size of all widgets */
    fun arrange(): Unit = with(worldScreen) {
        placeMinimapAndTileInfo()

        val margin = if (usesPrototypeHud) 0f else GAP
        statusButtons.setPosition(stage.width - margin, margin, Align.bottomRight)
        val leftEnd = max(minimapWrapper.rightEnd(), if (isTileInfoBesideMinimap()) bottomTileInfoTable.rightEnd() else 0f)

        if (usesPrototypeHud) {
            arrangePrototype(leftEnd)
            return@with
        }

        val besideStatus = statusButtons.x - GAP
        val isStacked = besideStatus - max(bottomUnitTable.width, unitActionsTable.width) < leftEnd
        val unitRight = if (isStacked) stage.width - GAP else besideStatus
        bottomUnitTable.setPosition(unitRight, if (isStacked) statusButtons.topEnd() else GAP, Align.bottomRight)
        unitActionsTable.setPosition(unitRight, max(bottomUnitTable.topEnd(), if (isStacked) statusButtons.topEnd() else 0f), Align.bottomRight)

        placeBattleTable(leftEnd)
        zoomControllerForHud.setPosition(leftEnd, GAP, Align.bottomLeft)
    }

    private fun arrangePrototype(leftEnd: Float) = with(worldScreen) {
        val bottom = HudStyle.points(6f)
        val showBattle = battleTable.isVisible
        if (showBattle) {
            bottomUnitTable.isVisible = false
            unitActionsTable.isVisible = false
            unitActionsTable.dismissMore()
            val rightLimit = statusButtons.x - HudStyle.points(24f)
            val free = rightLimit - leftEnd
            if (free >= battleTable.width) {
                val targetX = HudStyle.points(466f).coerceIn(leftEnd, rightLimit - battleTable.width)
                battleTable.setPosition(targetX, bottom)
            } else {
                val centeredX = ((stage.width - battleTable.width) / 2f).coerceAtLeast(HudStyle.points(6f))
                battleTable.setPosition(centeredX, max(minimapWrapper.topEnd(), bottom))
            }
        } else {
            val besideDial = minOf(statusButtons.x - HudStyle.points(24f), stage.width - HudStyle.points(226f))
            val isStacked = besideDial - bottomUnitTable.width < leftEnd
            val unitRight = if (isStacked) stage.width - HudStyle.points(6f) else besideDial
            val unitBottom = if (isStacked) statusButtons.topEnd() else bottom
            bottomUnitTable.setPosition(unitRight, unitBottom, Align.bottomRight)
            unitActionsTable.isVisible = bottomUnitTable.isVisible && unitActionsTable.hasChildren()
            if (unitActionsTable.isVisible) {
                val actionsX = bottomUnitTable.x + HudStyle.points(30f)
                val actionsY = bottomUnitTable.y + bottomUnitTable.height + HudStyle.points(6f)
                unitActionsTable.setPosition(actionsX, actionsY)
                unitActionsTable.repositionMore()
            }
        }
        zoomControllerForHud.setPosition(leftEnd, GAP, Align.bottomLeft)
    }

    private fun isTileInfoBesideMinimap() = with(worldScreen.bottomTileInfoTable) {
        isVisible && showMinimap && position == GameSettings.WidgetPosition.Bottom
    }

    fun placeMinimapAndTileInfo() = with(worldScreen) {
        if (usesPrototypeHud) {
            minimapWrapper.setPosition(0f, 0f)
            bottomTileInfoTable.setPosition(HudStyle.points(6f), if (minimapWrapper.isVisible) minimapWrapper.height + HudStyle.points(8f) else GAP)
            return@with
        }
        minimapWrapper.setPosition(GAP, GAP)
        if (isTileInfoBesideMinimap()) bottomTileInfoTable.setPosition(minimapWrapper.rightEnd(), GAP)
        else bottomTileInfoTable.setPosition(GAP, minimapWrapper.topEnd())
    }

    /** In the middle of the free room, or above the widgets on the right */
    private fun placeBattleTable(leftEnd: Float) {
        with(worldScreen) {
            if (!battleTable.isVisible) return
            val rightWidgets = listOf(bottomUnitTable, unitActionsTable, statusButtons).filter { it.isVisible && it.width > 0f }
            val rightEnd = rightWidgets.filter { it.y < battleTable.height + GAP }.minOfOrNull { it.x - GAP } ?: stage.width
            val free = rightEnd - leftEnd
            if (free >= battleTable.width) {
                battleTable.setPosition(leftEnd + (free - battleTable.width) / 2, GAP)
                return
            }
            // The middle of the screen usually shows the units about to fight
            val y = rightWidgets.maxOfOrNull { it.topEnd() } ?: GAP
            battleTable.setPosition(stage.width - GAP, y.coerceAtMost(max(GAP, topBar.y - battleTable.height - GAP)), Align.bottomRight)
        }
    }

    fun getCoveredNotificationsTop() = stage.height - worldScreen.topBar.y

    fun getCoveredNotificationsBottom() = with(worldScreen) {
        var bottom = max(statusButtons.topEnd(), max(bottomUnitTable.topEnd(), if (unitActionsTable.hasChildren()) unitActionsTable.topEnd() else 0f))
        if (battleTable.isVisible && battleTable.x + battleTable.width > stage.width * 0.65f)
            bottom = max(bottom, battleTable.topEnd())
        bottom
    }
}
