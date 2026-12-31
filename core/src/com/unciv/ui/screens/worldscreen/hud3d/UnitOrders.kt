package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Button
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.GUI
import com.unciv.models.UncivSound
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.translations.tr
import com.unciv.ui.components.extensions.setBlockedReason
import com.unciv.ui.components.input.KeyboardBindings
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.pickerscreens.ImprovementPickerScreen
import com.unciv.ui.screens.pickerscreens.PromotionPickerScreen
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.unit.actions.UiUnitAction
import com.unciv.ui.screens.worldscreen.unit.actions.UiUnitActionType
import com.unciv.ui.screens.worldscreen.unit.actions.UiUnitActions
import com.unciv.ui.screens.worldscreen.unit.actions.UnitActionsTable
import com.unciv.view.MapUnitView
import com.unciv.view.isCivilian
import kotlin.math.min

/** Prototype row of round steel order discs above [UnitPanel], with overflow behind a More walnut board. */
internal class UnitOrders(private val world: WorldScreen) {
    private var moreBoard: Board? = null
    private var moreUnitId: Int = -1
    private var moreButton: Button? = null
    private var lastActionsTable: UnitActionsTable? = null

    fun dismissMore(): Boolean {
        val board = moreBoard ?: return false
        board.remove()
        moreBoard = null
        moreUnitId = -1
        updateMoreIcon()
        return true
    }

    fun repositionMore() {
        val board = moreBoard ?: return
        val actions = lastActionsTable ?: return
        val right = (world.bottomUnitTable.x + world.bottomUnitTable.width)
            .coerceAtMost(world.stage.width - p(10f))
        val bottom = (actions.y + actions.height + p(10f))
            .coerceAtMost(world.topBar.y - board.height - p(10f))
            .coerceAtLeast(p(10f))
        board.setPosition(right, bottom, Align.bottomRight)
        board.toFront()
    }

    fun update(
        unit: MapUnitView?,
        actionsTable: UnitActionsTable,
        activate: (UiUnitAction, MapUnitView) -> Unit,
        addUpgradeMenu: (Button, MapUnitView, UiUnitAction) -> Unit,
        blockedText: (UiUnitAction) -> String?,
    ) {
        lastActionsTable = actionsTable
        actionsTable.clear()
        actionsTable.keyShortcuts.clear()

        if (unit == null || !world.canChangeState || world.bottomUnitTable.selectedUnits.size > 1) {
            dismissMore()
            actionsTable.pack()
            return
        }
        if (moreUnitId != unit.id) dismissMore()

        val allActions = UiUnitActions.getUnitActions(unit)
            .sortedWith(compareBy({ UiUnitActions.getActionDefaultPage(unit, it.uiType) }, { -it.useFrequency }))
            .toList()
        if (allActions.isEmpty()) {
            dismissMore()
            actionsTable.pack()
            return
        }

        val page0 = allActions.filter { UiUnitActions.getActionDefaultPage(unit, it.uiType) == 0 }
        val pageRest = allActions.filter { UiUnitActions.getActionDefaultPage(unit, it.uiType) > 0 }
        val orderedPage0 = orderPrimary(page0)

        val primary: List<UiUnitAction>
        val overflow: List<UiUnitAction>
        if (orderedPage0.size <= 4) {
            primary = orderedPage0
            overflow = emptyList()
        } else {
            val skip = orderedPage0.firstOrNull { it.uiType == UiUnitActionType.Skip }
            primary = if (skip != null && orderedPage0.indexOf(skip) >= 4) {
                orderedPage0.take(3) + skip
            } else {
                orderedPage0.take(4)
            }
            overflow = orderedPage0.filterNot { it in primary }
        }
        val moreActions = overflow + pageRest

        // Keep keyboard bindings active for every action moved into the More menu.
        for (unitAction in moreActions) {
            if (unitAction.action == null) continue
            actionsTable.keyShortcuts.add(unitAction.uiType.binding) {
                dismissMore()
                activate(unitAction, unit)
            }
        }

        val row = Table()
        for ((index, unitAction) in primary.withIndex()) {
            val disc = makeActionDisc(unit, unitAction, activate, blockedText)
            addUpgradeMenu(disc, unit, unitAction)
            disc.name = "unit-action-${unitAction.uiType.name}"
            row.add(disc).size(p(44f)).padLeft(if (index == 0) 0f else p(6f))
        }

        val extras = buildMoreExtras(unit)
        if (moreActions.isNotEmpty() || extras.isNotEmpty()) {
            val more = makeMoreDisc(unit, moreActions, extras, activate, addUpgradeMenu, blockedText)
            more.name = "unit-orders-more"
            moreButton = more
            row.add(more).size(p(44f)).padLeft(if (primary.isEmpty()) 0f else p(6f))
        } else {
            moreButton = null
            dismissMore()
        }

        actionsTable.add(row).left()
        actionsTable.pack()
        if (moreBoard != null) {
            rebuildMoreBoard(unit, moreActions, extras, activate, addUpgradeMenu, blockedText)
        }
    }

    private fun orderPrimary(actions: List<UiUnitAction>): List<UiUnitAction> {
        fun rank(type: UiUnitActionType): Int = when (type) {
            UiUnitActionType.Promote -> 0
            UiUnitActionType.FoundCity -> 1
            UiUnitActionType.ConstructImprovement -> 2
            UiUnitActionType.Repair -> 3
            UiUnitActionType.Upgrade -> 4
            UiUnitActionType.Fortify, UiUnitActionType.FortifyUntilHealed, UiUnitActionType.Guard -> 20
            UiUnitActionType.Automate -> 25
            UiUnitActionType.Explore -> 30
            UiUnitActionType.Sleep, UiUnitActionType.SleepUntilHealed -> 35
            UiUnitActionType.Skip -> 90
            else -> 15
        }
        return actions.sortedWith(compareBy({ rank(it.uiType) }, { -it.useFrequency }))
    }

    private fun makeActionDisc(
        unit: MapUnitView,
        unitAction: UiUnitAction,
        activate: (UiUnitAction, MapUnitView) -> Unit,
        blockedText: (UiUnitAction) -> String?,
    ): Button {
        val isBuildOpen = unitAction.uiType == UiUnitActionType.ConstructImprovement &&
            world.activeContextualDrawer is ImprovementDrawer
        val isPromoteOpen = unitAction.uiType == UiUnitActionType.Promote &&
            world.activeContextualDrawer is PromotionDrawer
        val activeDrawer = isBuildOpen || isPromoteOpen

        val regionName = when {
            isBuildOpen -> "discs/show-impr-on"
            else -> discAssetFor(unitAction.uiType)
        }
        val drawable = regionName?.let(InterfaceArt::icon)
        val disabled = unitAction.action == null && !activeDrawer

        val button = if (drawable != null) {
            val size = p(44f)
            val up = if (disabled) drawable.tint(Color.valueOf("#7d7f82")) else drawable
            val over = if (disabled) up else drawable.tint(Color.valueOf("#f5f0e2"))
            val down = if (disabled) up else drawable.tint(Color.valueOf("#cfc5b2"))
            Button(Button.ButtonStyle(up, down, null).apply {
                this.over = over
                this.disabled = up
                for (state in listOf(up, down, over)) {
                    state.minWidth = size
                    state.minHeight = size
                }
            }).apply { setSize(size, size) }
        } else {
            makeFallbackSteelDisc(unitAction, active = unitAction.isCurrentAction || activeDrawer, disabled = disabled)
        }

        val binding = unitAction.uiType.binding
        if (disabled) {
            button.isDisabled = true
            button.touchable = Touchable.enabled
            val reason = blockedText(unitAction)
            if (reason != null) button.setBlockedReason(reason) else hover(button, unitAction.title.tr())
        } else {
            button.onActivation(unitAction.uncivSound, binding) {
                dismissMore()
                if (activeDrawer) {
                    world.closeContextualDrawer()
                    world.shouldUpdate = true
                } else {
                    activate(unitAction, unit)
                }
            }
            val key = KeyboardBindings[binding].toString().tr()
            val title = unitAction.title.tr()
            val tip = if (key.isEmpty() || !GUI.keyboardAvailable) title else "$title ($key)"
            hover(button, tip)
        }
        return button
    }

    private fun makeFallbackSteelDisc(unitAction: UiUnitAction, active: Boolean, disabled: Boolean): Button {
        val size = p(44f)
        val button = Button(Button.ButtonStyle()).apply {
            setSize(size, size)
            isTransform = false
        }
        val circle = Image(ImageGetter.getCircleDrawable()).apply {
            color = when {
                disabled -> Color.valueOf("#1b2128")
                active -> Color.valueOf("#e4dfd0")
                else -> Color.valueOf("#1c2b3c")
            }
            val inset = size * 0.06f
            setBounds(inset, inset, size - inset * 2, size - inset * 2)
            touchable = Touchable.disabled
        }
        button.addActor(circle)

        val icon = unitAction.getIcon(size * 0.56f)
        val iconHolder = Group().apply {
            val side = size * 0.56f
            setSize(side, side)
            if (icon is Group) icon.isTransform = true
            icon.setOrigin(0f, 0f)
            icon.setPosition(0f, 0f)
            if (icon.width > 0f) icon.setScale(side / icon.width)
            if (disabled) icon.color.a = 0.42f
            addActor(icon)
            setPosition((size - side) / 2f, (size - side) / 2f)
            touchable = Touchable.disabled
        }
        button.addActor(iconHolder)

        val rim = InterfaceArt.icon(if (active) "pieces/rim-pale" else "pieces/rim")
        if (rim != null) {
            button.addActor(Image(rim).apply {
                val margin = size * 0.02f
                setBounds(-margin, -margin, size + margin * 2, size + margin * 2)
                if (disabled) color = Color.valueOf("#8c8c8c")
                touchable = Touchable.disabled
            })
        }
        return button
    }

    private fun makeMoreDisc(
        unit: MapUnitView,
        moreActions: List<UiUnitAction>,
        extras: List<Pair<String, () -> Unit>>,
        activate: (UiUnitAction, MapUnitView) -> Unit,
        addUpgradeMenu: (Button, MapUnitView, UiUnitAction) -> Unit,
        blockedText: (UiUnitAction) -> String?,
    ): Button {
        val size = p(44f)
        val button = Button(moreDiscStyle(moreBoard != null)).apply { setSize(size, size) }
        button.onActivation(UncivSound.Paper) {
            if (moreBoard != null) {
                dismissMore()
            } else {
                world.closeContextualDrawer()
                moreUnitId = unit.id
                rebuildMoreBoard(unit, moreActions, extras, activate, addUpgradeMenu, blockedText)
                updateMoreIcon()
            }
        }
        hover(button, "More orders")
        return button
    }

    private fun updateMoreIcon() {
        moreButton?.style = moreDiscStyle(moreBoard != null)
    }

    private fun moreDiscStyle(open: Boolean): Button.ButtonStyle {
        val size = p(44f)
        val drawable = InterfaceArt.icon(if (open) "discs/more-on" else "discs/more-steel")
            ?: return Button.ButtonStyle(PanelShape.Button.create(), PanelShape.ButtonPressed.create(), null)
        val over = drawable.tint(Color.valueOf("#f5f0e2"))
        val down = drawable.tint(Color.valueOf("#cfc5b2"))
        return Button.ButtonStyle(drawable, down, null).apply {
            this.over = over
            for (state in listOf(drawable, down, over)) {
                state.minWidth = size
                state.minHeight = size
            }
        }
    }

    private fun buildMoreExtras(unit: MapUnitView): List<Pair<String, () -> Unit>> {
        val list = mutableListOf<Pair<String, () -> Unit>>()
        if (unit.hasUnique(UniqueType.BuildImprovements) && !unit.getTile().isCityCenter()) {
            list.add("All improvements" to {
                val tile = unit.getTile()
                val onAccept: () -> Unit = {
                    if (GUI.getSettings().autoUnitCycle) world.switchToNextUnit()
                }
                world.game.pushScreen { ImprovementPickerScreen(tile, unit, onAccept) }
            })
        }
        if (!unit.isCivilian()) {
            list.add("Promotion tree" to {
                world.game.pushScreen { PromotionPickerScreen(unit) }
            })
        }
        list.add("Look it up in the Civilopedia" to {
            world.openCivilopedia(unit.getBaseUnit().makeLink())
        })
        return list
    }

    private fun rebuildMoreBoard(
        unit: MapUnitView,
        moreActions: List<UiUnitAction>,
        extras: List<Pair<String, () -> Unit>>,
        activate: (UiUnitAction, MapUnitView) -> Unit,
        addUpgradeMenu: (Button, MapUnitView, UiUnitAction) -> Unit,
        blockedText: (UiUnitAction) -> String?,
    ) {
        moreBoard?.remove()
        val list = Table().apply { top().left() }
        val rowHeight = p(35f)
        val rowWidth = p(216f)

        for (unitAction in moreActions) {
            val disabled = unitAction.action == null
            val rowButton = makeMoreRow(unitAction.title.tr(), disabled) {
                dismissMore()
                activate(unitAction, unit)
            }
            if (disabled) {
                val reason = blockedText(unitAction)
                if (reason != null) rowButton.setBlockedReason(reason)
            } else {
                val key = KeyboardBindings[unitAction.uiType.binding].toString().tr()
                if (key.isNotEmpty() && GUI.keyboardAvailable) hover(rowButton, "${unitAction.title.tr()} ($key)")
            }
            addUpgradeMenu(rowButton, unit, unitAction)
            rowButton.name = "unit-more-${unitAction.uiType.name}"
            list.add(rowButton).width(rowWidth).height(rowHeight).left().row()
        }

        for ((label, onClick) in extras) {
            val rowButton = makeMoreRow(label.tr(), disabled = false) {
                dismissMore()
                onClick()
            }
            rowButton.name = "unit-more-$label"
            list.add(rowButton).width(rowWidth).height(rowHeight).left().row()
        }

        val totalRows = moreActions.size + extras.size
        val contentHeight = min(totalRows, 8) * 35f
        val boardHeight = contentHeight + 12f
        val board = Board(Align.topLeft).apply {
            name = "unit-orders-more-board"
            touchable = Touchable.enabled
            pad(p(6f), p(14f), p(6f), p(14f))
            if (totalRows > 8) add(Scroll(list)).width(rowWidth).height(p(contentHeight))
            else add(list).width(rowWidth)
            setSize(p(244f), p(boardHeight))
        }
        world.stage.addActor(board)
        moreBoard = board
        repositionMore()
    }

    private fun makeMoreRow(text: String, disabled: Boolean, onClick: () -> Unit): Button {
        val label = HudStyle.label(text, 16f, if (disabled) HudStyle.off else HudStyle.woodText,
            medium = true, translate = false).apply {
            setEllipsis(true)
            setAlignment(Align.left)
        }
        return Button(Button.ButtonStyle()).apply {
            left()
            add(label).growX().left()
            isDisabled = disabled
            touchable = Touchable.enabled
            if (!disabled) {
                addListener(object : InputListener() {
                    override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                        if (pointer == -1) label.color = Color.WHITE
                    }
                    override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                        if (pointer == -1) label.color = HudStyle.woodText
                    }
                })
                onActivation(UncivSound.Paper) { onClick() }
            }
        }
    }

    private fun discAssetFor(type: UiUnitActionType): String? = when (type) {
        UiUnitActionType.ConstructImprovement -> "discs/build-steel"
        UiUnitActionType.Automate -> "discs/auto-steel"
        UiUnitActionType.Sleep, UiUnitActionType.SleepUntilHealed -> "discs/sleep-steel"
        UiUnitActionType.Skip -> "discs/skip-steel"
        UiUnitActionType.Explore -> "moments/explore-steel"
        UiUnitActionType.Fortify, UiUnitActionType.FortifyUntilHealed, UiUnitActionType.Guard -> "moments/fortify-steel"
        UiUnitActionType.FoundCity -> "moments/found-steel"
        UiUnitActionType.Promote -> "moments/promote-steel"
        UiUnitActionType.StopAutomation, UiUnitActionType.StopExploration,
        UiUnitActionType.StopMovement, UiUnitActionType.StopEscortFormation -> "discs/out-steel"
        else -> null
    }

    private fun p(points: Float) = HudStyle.points(points)
}
