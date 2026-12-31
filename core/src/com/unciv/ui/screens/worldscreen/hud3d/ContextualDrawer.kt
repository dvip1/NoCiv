package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.ui.components.extensions.addSeparator
import com.unciv.ui.components.extensions.getCloseButton
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.components.widgets.AutoScrollPane
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.worldscreen.WorldScreen
import kotlin.math.min

/**
 * Reusable docked side drawer following [Hud3D] / [MenuFrame] visual rules for map-bound contextual
 * pickers (worker improvements, unit promotions). In prototype mode it renders as a walnut board
 * directly above [UnitPanel]; otherwise it keeps the legacy side drawer and falls back to full
 * screens in 2D and narrow or upright windows via [isSupported].
 */
open class ContextualDrawer(
    protected val worldScreen: WorldScreen,
    title: String,
    private val preferredWidth: Float = 380f
) : Table(BaseScreen.skin) {

    protected val usesPrototype = worldScreen.usesPrototypeHud
    protected val bodyTable = Table(BaseScreen.skin).apply { top().left() }
    protected val footerTable = Table(BaseScreen.skin)
    protected val prototypeContent = Table().apply { top().left() }
    private val prototypeHeaderTitle = if (usesPrototype) {
        HudStyle.label(title, 19f, HudStyle.woodText, medium = true).apply { setAlignment(Align.center) }
    } else null
    private val prototypeBoard = if (usesPrototype) Board(Align.topLeft).apply { pad(0f) } else null
    private val bodyScroll = AutoScrollPane(bodyTable).apply {
        setScrollingDisabled(true, false)
        setOverscroll(false, false)
    }

    init {
        touchable = Touchable.enabled
        pad(0f)
        if (usesPrototype && prototypeBoard != null) {
            val header = Group().apply { isTransform = false }
            val titleLabel = prototypeHeaderTitle!!
            titleLabel.setBounds(HudStyle.points(36f), 0f, HudStyle.points(232f), HudStyle.points(32f))
            header.addActor(titleLabel)
            val close = closeKey { closeDrawer() }.apply {
                name = "drawer-close"
                setBounds(HudStyle.points(304f - 8f - 26f), HudStyle.points(4f), HudStyle.points(26f), HudStyle.points(26f))
            }
            // WorldScreen.backButtonAndESCHandler handles ESC in one place so BACK never fires twice
            clearBackShortcuts(close)
            header.addActor(close)

            prototypeBoard.add(header).width(HudStyle.points(304f)).height(HudStyle.points(34f)).padTop(HudStyle.points(4f)).row()
            prototypeBoard.add(prototypeContent).grow().pad(HudStyle.points(2f), HudStyle.points(8f), HudStyle.points(8f), HudStyle.points(8f))
            add(prototypeBoard).grow()
        } else {
            background = PanelShape.Panel.create()

            val header = Table()
            header.add(title.toLabel(Hud3D.brightGold, 20)).expandX().left().padLeft(10f)
            val closeBtn = getCloseButton(26f, 12f, Color.CLEAR) {
                closeDrawer()
            }
            closeBtn.keyShortcuts.clear()
            header.add(closeBtn).right()
            add(header).growX().pad(8f, 10f, 6f, 8f).row()
            addSeparator(Hud3D.line, height = 1f).pad(0f)

            add(bodyScroll).grow().minSize(0f).pad(6f, 10f, 6f, 10f).row()
            addSeparator(Hud3D.line, height = 1f).pad(0f)
            add(footerTable).growX().pad(8f, 10f, 8f, 10f)
        }
    }

    protected fun setPrototypeTitle(title: String) {
        prototypeHeaderTitle?.setText(title)
    }

    /** Preferred height in prototype points (before clamping to available screen height). */
    protected open fun prototypePreferredHeightPoints(): Float = 260f

    fun setFooterButtons(left: List<Actor> = emptyList(), right: List<Actor> = emptyList()) {
        if (usesPrototype) return
        footerTable.clearChildren()
        for (actor in left) footerTable.add(actor).height(34f).padRight(8f)
        footerTable.add().growX()
        for (actor in right) footerTable.add(actor).height(34f).padLeft(8f)
    }

    /** Override in subclasses to auto-close when underlying unit/tile/turn state is no longer valid. */
    open fun isStillValid(): Boolean = worldScreen.canChangeState

    fun positionOnStage() {
        if (usesPrototype) {
            val drawerWidth = HudStyle.points(304f)
            val unitPanel = worldScreen.bottomUnitTable
            val xPos = (if (unitPanel.isVisible && unitPanel.width > 0f) unitPanel.x
            else worldScreen.stage.width - HudStyle.points(226f) - drawerWidth)
                .coerceIn(HudStyle.points(8f), worldScreen.stage.width - drawerWidth - HudStyle.points(8f))
            val bottomY = if (unitPanel.isVisible && unitPanel.height > 0f)
                unitPanel.y + unitPanel.height + HudStyle.points(60f)
            else HudStyle.points(214f)
            val topLimit = worldScreen.topBar.y - HudStyle.points(74f)
            val maxHeight = (topLimit - bottomY).coerceAtLeast(HudStyle.points(150f))
            val desired = HudStyle.points(prototypePreferredHeightPoints()).coerceAtMost(maxHeight)
            setSize(drawerWidth, desired)
            setPosition(xPos, bottomY, Align.bottomLeft)
            invalidateHierarchy()
            return
        }

        val drawerWidth = min(preferredWidth, worldScreen.stage.width * 0.40f).coerceAtLeast(320f)
        val topY = worldScreen.topBar.y - HudLayout3D.GAP
        val unitActionsTop = if (worldScreen.unitActionsTable.isVisible && worldScreen.unitActionsTable.hasChildren())
            worldScreen.unitActionsTable.y + worldScreen.unitActionsTable.height + HudLayout3D.GAP
        else 0f
        val battleTop = if (worldScreen.battleTable.isVisible && worldScreen.battleTable.x + worldScreen.battleTable.width > worldScreen.stage.width - drawerWidth - HudLayout3D.GAP)
            worldScreen.battleTable.y + worldScreen.battleTable.height + HudLayout3D.GAP
        else 0f
        val bottomClearance = maxOf(
            worldScreen.statusButtons.y + worldScreen.statusButtons.height + HudLayout3D.GAP,
            worldScreen.bottomUnitTable.y + worldScreen.bottomUnitTable.height + HudLayout3D.GAP,
            unitActionsTop,
            battleTop,
            HudLayout3D.GAP
        )
        val availableHeight = (topY - bottomClearance).coerceAtLeast(180f)
        setSize(drawerWidth, availableHeight)
        setPosition(worldScreen.stage.width - HudLayout3D.GAP, topY, Align.topRight)
        invalidateHierarchy()
    }

    fun closeDrawer() {
        worldScreen.closeContextualDrawer()
        worldScreen.shouldUpdate = true
    }

    private fun clearBackShortcuts(actor: Actor) {
        actor.keyShortcuts.clear()
        if (actor is Group) for (child in actor.children) clearBackShortcuts(child)
    }

    companion object {
        /** Docked contextual drawers activate only in 3D on landscape windows wide enough to keep the map visible. */
        fun isSupported(worldScreen: WorldScreen): Boolean =
            MenuFrame.isFor(worldScreen)
    }
}
