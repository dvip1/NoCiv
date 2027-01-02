package com.unciv.ui.screens.worldscreen.bottombar

import com.unciv.ui.screens.worldscreen.hud3d.HudLayout3D
import com.unciv.ui.screens.worldscreen.hud3d.Hud3D
import com.unciv.ui.screens.worldscreen.hud3d.Amount
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle
import com.unciv.ui.screens.worldscreen.hud3d.Thing
import com.unciv.ui.screens.worldscreen.hud3d.YieldIcon
import com.unciv.ui.screens.worldscreen.hud3d.prototypePatch
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.DragListener
import com.badlogic.gdx.utils.Align
import com.unciv.Constants
import com.unciv.GUI
import com.unciv.logic.map.tile.ImprovementBuildingProblem
import com.unciv.logic.map.tile.RoadStatus
import com.unciv.models.metadata.GameSettings
import com.unciv.models.ruleset.tile.ResourceType
import com.unciv.models.ruleset.tile.TileResource
import com.unciv.models.translations.tr
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.extensions.toStringSigned
import com.unciv.ui.components.fonts.Fonts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.widgets.BasicTileInfo
import com.unciv.ui.popups.Popup
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.utils.DebugUtils
import com.unciv.view.CivView
import com.unciv.view.TileView
import kotlin.math.roundToInt

class TileInfoTable(
    private val worldScreen: WorldScreen,
    override var civView: CivView = worldScreen.selectedGameView.civView
) : BasicTileInfo(
    worldScreen,
    civView,
    null,
    false,
    "WorldScreen/TileInfoTable", 1f, "WorldScreen/TileInfoTableBorder"
) {
    // For pick-up by UiElementDocsWriter
    // skinStrings.getUiBackground("WorldScreen/TileInfoTable")
    // skinStrings.getUiBackground("WorldScreen/TileInfoTableBorder")

    var position by worldScreen.game.settings::tileInfoPosition
    val showMinimap by worldScreen.game.settings::showMinimap
    private var inspectedTile: TileView? = null

    init {
        touchable = Touchable.enabled
        if (!Hud3D.isActive) addListener(MoveDragListener())
        if (worldScreen.usesPrototypeHud) {
            background = prototypePatch("key-dark")?.apply { setMinSize(0f, 0f) } ?: background
            pad(0f)
            onActivation { inspectedTile?.let(::openDetails) }
        }
    }

    override fun shouldBeVisible(tileView: TileView) = DebugUtils.VISIBLE_MAP || civView.hasExplored(tileView)

    override fun fillTileInfo(table: Table, tileView: TileView) {
        if (!worldScreen.usesPrototypeHud) return super.fillTileInfo(table, tileView)
        inspectedTile = tileView
        val p = HudStyle::points
        val maxW = p(300f)

        val terrainParts = buildList {
            add(tileView.baseTerrain.tr(hideIcons = true, hideStats = true))
            for (feature in tileView.terrainFeatures) add(feature.tr(hideIcons = true, hideStats = true))
            tileView.naturalWonder?.let { add(it.tr(hideIcons = true, hideStats = true)) }
        }
        val titleLabel = HudStyle.label(terrainParts.joinToString(", "), 16.5f, HudStyle.text, translate = false, medium = true).apply {
            setEllipsis(true)
        }

        val resource = tileView.getViewableResource(civView)
        val shownImp = tileView.getShownImprovement()
        val impPillaged = tileView.isShownImprovementPillaged()
        val resourceImproved = resource != null && shownImp != null && resource.isImprovedBy(shownImp)

        val conditionParts = ArrayList<String>()
        var hasBadCondition = false
        if (shownImp != null && !resourceImproved) {
            val impText = shownImp.tr(hideIcons = true, hideStats = true)
            if (impPillaged) {
                conditionParts.add("$impText (${"Pillaged!".tr()})")
                hasBadCondition = true
            } else conditionParts.add(impText)
        }
        if (tileView.isShownVisible() && tileView.improvementInProgress != null) {
            val impName = tileView.improvementInProgress!!.tr(hideIcons = true, hideStats = true)
            val progress = if (tileView.turnsToImprovement > 0) "$impName (${tileView.turnsToImprovement}${Fonts.turn})"
                else "$impName (${"Under construction".tr()})"
            conditionParts.add(progress)
        }
        val roadStatus = tileView.getShownRoadStatus()
        if (roadStatus != RoadStatus.None && !tileView.isCityCenter()) {
            val roadName = roadStatus.name.tr(hideIcons = true, hideStats = true)
            if (tileView.isShownRoadPillaged()) {
                conditionParts.add("$roadName (${"Pillaged!".tr()})")
                hasBadCondition = true
            } else conditionParts.add(roadName)
        }
        if (tileView.isLand && tileView.isAdjacentTo(Constants.freshWater)) {
            conditionParts.add(Constants.freshWater.tr(hideIcons = true, hideStats = true))
        }
        val defense = tileView.getShownDefensiveBonus()
        if (defense != 0f) {
            val pct = (defense * 100f).roundToInt().toStringSigned() + "%"
            conditionParts.add("$pct ${"Defense".tr(hideIcons = true, hideStats = true)}")
        }
        if (tileView.isImpassible()) conditionParts.add(Constants.impassable.tr(hideIcons = true, hideStats = true))

        val resourceRow = resource?.let { res ->
            val resTitle = if (res.resourceType == ResourceType.Strategic)
                "${res.name.tr(hideIcons = true, hideStats = true)} (${tileView.resourceAmount})"
            else res.name.tr(hideIcons = true, hideStats = true)
            val status = when {
                resourceImproved && impPillaged -> "${shownImp.tr(hideIcons = true, hideStats = true)} (${"Pillaged!".tr()})" to HudStyle.bad
                resourceImproved -> shownImp.tr(hideIcons = true, hideStats = true) to HudStyle.good
                else -> {
                    val reqTech = requiredTechForResource(tileView, civView, res)
                    when {
                        reqTech != null -> "Requires [$reqTech]".tr(hideIcons = true, hideStats = true) to HudStyle.bad
                        res.getImprovements().isNotEmpty() -> "Unimproved".tr(hideIcons = true, hideStats = true) to HudStyle.quiet
                        else -> null
                    }
                }
            }
            Table().apply {
                left()
                add(Thing.create(Thing.Kind.Resource, res.name, 20f)).size(p(20f)).padRight(p(6f))
                add(HudStyle.label(resTitle, 15f, HudStyle.gold, medium = true, translate = false))
                if (status != null) {
                    add(HudStyle.label(" · ${status.first}", 14f, status.second, translate = false).apply { setEllipsis(true) })
                        .growX().minWidth(0f).left()
                }
            }
        }

        val conditionLabel = if (conditionParts.isNotEmpty()) {
            HudStyle.label(
                conditionParts.joinToString(" · "),
                14f,
                if (hasBadCondition) HudStyle.bad else HudStyle.quiet,
                translate = false,
            ).apply { setEllipsis(true) }
        } else null

        val yieldsRow = Table().apply {
            left()
            for ((stat, amount) in tileView.getShownTileStats(civView)) {
                val whole = amount.roundToInt()
                if (whole == 0) continue
                val icon = YieldIcon.entries.firstOrNull { it.name == stat.name } ?: continue
                add(Amount(icon, whole.tr(), 18f, plain = true)).padRight(p(11f))
            }
        }

        val desiredWidth = maxOf(
            titleLabel.prefWidth,
            resourceRow?.prefWidth ?: 0f,
            conditionLabel?.prefWidth ?: 0f,
            yieldsRow.prefWidth,
        ).let { (it + p(8f)).coerceIn(p(168f), maxW) }

        table.defaults().space(0f)
        table.add(titleLabel).width(desiredWidth).left().row()
        if (resourceRow != null) table.add(resourceRow).width(desiredWidth).left().padTop(p(3f)).row()
        if (conditionLabel != null) table.add(conditionLabel).width(desiredWidth).left().padTop(p(2f)).row()
        if (yieldsRow.hasChildren()) table.add(yieldsRow).left().padTop(p(3f))
    }

    private fun requiredTechForResource(tileView: TileView, civView: CivView, resource: TileResource): String? {
        val improvements = resource.getImprovements().mapNotNull { tileView.getRuleset().tileImprovements[it] }
        if (improvements.isEmpty()) return null
        if (!tileView.isShownVisible()) {
            val shownImp = tileView.getShownImprovement()
            if (improvements.any { it.name == shownImp }) return null
            if (improvements.any { it.techRequired == null || civView.isResearched(it.techRequired!!) }) return null
            return improvements
                .mapNotNull { civView.technologyByName(it.techRequired) }
                .filterNot { civView.isResearched(it.name) }
                .minByOrNull { it.cost }?.name
        }
        if (improvements.any { civView.canBuildImprovementOn(it, tileView) }) return null
        val researchable = improvements.filter { imp ->
            civView.getImprovementBuildingProblems(imp, tileView)
                .filterNot { it == ImprovementBuildingProblem.OutsideBorders }
                .run { any() && all { it == ImprovementBuildingProblem.MissingTech } }
        }
        return researchable
            .mapNotNull { civView.technologyByName(it.techRequired) }
            .filterNot { civView.isResearched(it.name) }
            .minByOrNull { it.cost }?.name
    }

    private fun openDetails(tileView: TileView) {
        val popup = Popup(worldScreen)
        val details = object : BasicTileInfo(worldScreen, civView, null, false,
            "WorldScreen/TileInfoTable", 0f, "WorldScreen/TileInfoTable") {
            override fun Table.addAdditionalContent(tileView: TileView) = appendDetails(this, tileView)
        }
        details.update(tileView)
        popup.add(details).row()
        popup.addCloseButton()
        popup.open()
    }

    override fun Table.addAdditionalContent(tileView: TileView) = appendDetails(this, tileView)

    private fun appendDetails(table: Table, tileView: TileView) = with(table) {
        val selectedUnit = worldScreen.bottomUnitTable.selectedUnit
        // Unified viewer-safe movement preview via MovementCost(..., viewerSafe = true): matches real rules without leaking invisible units or fogged state
        if (selectedUnit != null && tileView.isShownVisible() && selectedUnit.getTile() != tileView && selectedUnit.getTile().aerialDistanceTo(tileView) == 1) {
            val costText = if (!selectedUnit.canViewerSafeEnterAdjacent(tileView)) {
                "Impassable for [${selectedUnit.name}]".tr()
            } else {
                val cost = selectedUnit.getViewerSafeMovementCostTo(tileView)
                if (cost >= 100f) {
                    "${"Movement cost".tr()}: ${"All remaining movement".tr()}"
                } else {
                    val tenths = (cost * 10f).roundToInt()
                    val formatted = if (tenths % 10 == 0) (tenths / 10).toString() else "${tenths / 10}.${tenths % 10}"
                    "${"Movement cost".tr()}: $formatted${Fonts.movement}"
                }
            }
            add(costText.toLabel(fontSize = 15, hideIcons = true)).colspan(2).padTop(3f).row()
        }
        if (DebugUtils.VISIBLE_MAP)
            add(tileView.position().toPrettyString().toLabel()).colspan(2).pad(5f)
        if (DebugUtils.SHOW_TILE_IMAGE_LOCATIONS){
            val imagesString = "Images: " + worldScreen.mapHolder.tileGroups[tileView]!!.layerTerrain.tileBaseImages.joinToString{"\n"+it.name}
            add(imagesString.toLabel())
        }
    }

    internal fun setPosition() {
        if (Hud3D.isActive) return HudLayout3D(worldScreen).placeMinimapAndTileInfo()
        val x: Float
        val y: Float
        val isBottom = position == GameSettings.WidgetPosition.Bottom
        if (showMinimap) {
            x = stage.width - (if (isBottom) worldScreen.minimapWrapper.width + 5f else 0f)
            y = if (isBottom) 0f else worldScreen.minimapWrapper.height + 5f
        } else {
            x = stage.width
            y = 0f
        }
        setPosition(x, y, Align.bottomRight)
    }

    internal fun getCoveredNotificationsBottom() = when {
        position == GameSettings.WidgetPosition.Right -> height + y
        showMinimap -> worldScreen.minimapWrapper.height
        else -> height
    }

    override fun draw(batch: Batch?, parentAlpha: Float) = super.draw(batch, parentAlpha)

    private inner class MoveDragListener : DragListener() {
        private var dragged = false
        override fun touchDragged(event: InputEvent, x: Float, y: Float, pointer: Int) {
            super.touchDragged(event, x, y, pointer)
            if (!isDragging) return
            dragged = true
            this@TileInfoTable.setPosition(event.stageX, event.stageY, Align.center)
        }
        override fun touchUp(event: InputEvent, x: Float, y: Float, pointer: Int, button: Int) {
            if (dragged) event.stop()
            super.touchUp(event, x, y, pointer, button)
            if (dragged) {
                position = if (event.stageY > stage.width - event.stageX) GameSettings.WidgetPosition.Right
                    else GameSettings.WidgetPosition.Bottom
                setPosition()
                worldScreen.shouldUpdate = true  // full update so the notification scroll can adapt
            }
        }
    }
}
