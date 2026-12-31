package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Button
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.Constants
import com.unciv.logic.map.mapunit.actions.UnitActionProblems
import com.unciv.logic.map.tile.ImprovementBuildingProblem
import com.unciv.models.UncivSound
import com.unciv.models.ruleset.tech.Technology
import com.unciv.models.ruleset.tile.TileImprovement
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.stats.Stats
import com.unciv.models.translations.tr
import com.unciv.ui.components.SmallButtonStyle
import com.unciv.ui.components.UncivTooltip.Companion.addTooltip
import com.unciv.ui.components.extensions.addSeparator
import com.unciv.ui.components.extensions.setFontSize
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.extensions.toTextButton
import com.unciv.ui.components.fonts.Fonts
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.KeyShortcutDispatcher
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onClick
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.pickerscreens.ImprovementPickerScreen
import com.unciv.ui.screens.pickerscreens.TechPickerScreen
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.view.MapUnitView
import com.unciv.view.TileView
import com.unciv.view.hasMovement
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Contextual side drawer for constructing tile improvements right beside the 3D map.
 * Reuses [ImprovementPickerScreen.canReport] and prominently surfaces one-click clear-and-build
 * alongside live tile yield diffs, maintenance, and research shortcuts.
 */
class ImprovementDrawer(
    worldScreen: WorldScreen,
    private val tile: TileView,
    private val unit: MapUnitView,
    private val onAccept: () -> Unit
) : ContextualDrawer(worldScreen, if (worldScreen.usesPrototypeHud) "Build" else "Construct improvement", preferredWidth = 420f) {

    private val ruleset = tile.getRuleset()
    private val civ = unit.civ()
    private val lastTerrainName = tile.getAllTerrains().last().name
    private val canRemoveLastTerrain = (Constants.remove + lastTerrainName) in ruleset.tileImprovements
    private val maxErasForward = ruleset.modOptions.constants.maxImprovementTechErasForward.takeUnless { it < 0 } ?: Int.MAX_VALUE
    private var prototypeRowCount = 1

    init {
        rebuild()
        if (!usesPrototype) {
            val fullPickerBtn = "Full picker".toTextButton(SmallButtonStyle()).apply {
                onClick {
                    closeDrawer()
                    worldScreen.game.pushScreen { ImprovementPickerScreen(tile, unit, onAccept) }
                }
            }
            setFooterButtons(left = listOf(fullPickerBtn))
        }
    }

    override fun prototypePreferredHeightPoints(): Float = 52f + max(1, prototypeRowCount) * 62f

    override fun isStillValid(): Boolean =
        worldScreen.canChangeState &&
            !unit.hasDisappeared() &&
            unit.civ() == worldScreen.selectedGameView.civView &&
            unit.getTile() == tile &&
            unit.hasMovement() &&
            !tile.isMarkedForCreatesOneImprovement()

    private fun accept(improvement: TileImprovement?, secondImprovement: TileImprovement? = null) {
        if (improvement == null || !isStillValid()) {
            closeDrawer()
            return
        }
        if (improvement.name == Constants.cancelImprovementOrder) {
            unit.tryStopWorkingOnImprovement()
        } else {
            // Always call tryStartWorkingOnImprovement when queueing a secondImprovement even if the first is in progress
            if (secondImprovement != null || improvement.name != tile.improvementInProgress) {
                unit.tryStartWorkingOnImprovement(improvement, secondImprovement)
            }
            unit.tryResetAction()
            onAccept()
        }
        closeDrawer()
    }

    private fun research(tech: Technology) {
        if (!worldScreen.canChangeState || !civ.tryResearch(tech.name)) return
        worldScreen.game.settings.addCompletedTutorialTask("Pick technology")
        worldScreen.shouldUpdate = true
        rebuild()
    }

    private fun plainLabel(alreadyTranslated: String, color: Color, fontSize: Int): Label =
        Label(alreadyTranslated, BaseScreen.skin).apply {
            this.color = color
            setFontSize(fontSize)
        }

    private fun collectCandidates(): List<Pair<TileImprovement, DrawerProblemReport>> {
        val candidates = ArrayList<Pair<TileImprovement, DrawerProblemReport>>()
        for (improvement in ruleset.tileImprovements.values) {
            if (improvement.turnsToBuild == -1 && improvement.name != Constants.cancelImprovementOrder) continue
            if (improvement.name == tile.improvement) continue
            if (!unit.canBuildImprovement(improvement)) continue
            val report = analyzeProblems(improvement) ?: continue
            candidates.add(improvement to report)
        }

        // Whatever needs several more technologies doesn't matter now, the full picker has it all
        fun isFarAway(report: DrawerProblemReport): Boolean {
            val tech = report.researchableTech?.name ?: return false
            return !civ.isPlannedToBeResearched(tech) && civ.getPathToTech(tech).size > 1
        }
        if (candidates.any { !isFarAway(it.second) })
            candidates.removeAll { isFarAway(it.second) }

        // Order: directly buildable first, then one-click clear-and-build, then researchable/blocked
        candidates.sortBy { (_, report) ->
            when {
                report.isEmpty() -> 0
                report.isQueueable() -> 1
                else -> 2
            }
        }
        return candidates
    }

    private fun rebuild() {
        val candidates = collectCandidates()
        if (usesPrototype) {
            rebuildPrototype(candidates)
            return
        }

        bodyTable.clearChildren()

        // Current tile header & live yields
        val currentStats = tile.getShownTileStats(civ)
        val tileSummary = Table()
        val terrainText = tile.getAllTerrains().joinToString(" / ") { it.name.tr() }
        tileSummary.add(plainLabel(terrainText, Hud3D.ivory, 14)).left().expandX()
        tileSummary.add(buildStatsTable(currentStats)).right()
        bodyTable.add(tileSummary).growX().padBottom(6f).row()
        bodyTable.addSeparator(Hud3D.line, height = 1f).padBottom(6f)

        for ((improvement, report) in candidates) {
            addImprovementRow(improvement, report)
        }
    }

    private fun rebuildPrototype(candidates: List<Pair<TileImprovement, DrawerProblemReport>>) {
        prototypeContent.clearChildren()
        prototypeRowCount = max(1, candidates.size)
        val rows = Table().apply { top().left() }

        if (candidates.isEmpty()) {
            rows.add(HudStyle.label("Nothing can be built on this tile right now", 15f, HudStyle.quiet).apply {
                wrap = true
                setAlignment(Align.center)
            }).width(p(268f)).pad(p(16f), p(10f), p(16f), p(10f)).row()
        } else {
            for ((index, pair) in candidates.withIndex()) {
                val (improvement, report) = pair
                rows.add(buildPrototypeRow(improvement, report, last = index == candidates.lastIndex))
                    .width(p(288f)).height(p(62f)).row()
            }
        }

        val well = Well().apply {
            pad(p(2f), 0f, p(2f), 0f)
            if (candidates.size > 6) add(Scroll(rows)).grow() else add(rows).grow()
        }
        prototypeContent.add(well).grow()
        positionOnStage()
    }

    private fun buildPrototypeRow(improvement: TileImprovement, report: DrawerProblemReport, last: Boolean): Button {
        val isCurrent = tile.improvementInProgress == improvement.name
        val canBuild = report.isEmpty() || report.isQueueable()
        val locked = !canBuild && !isCurrent
        val canAct = isStillValid() && !tile.isMarkedForCreatesOneImprovement()

        val baseTurns = if (isCurrent) tile.turnsToImprovement else unit.getTurnsToBuild(improvement)
        val removalTurns = if (report.isQueueable()) {
            val removal = report.removalImprovement!!
            if (tile.improvementInProgress == removal.name) tile.turnsToImprovement else unit.getTurnsToBuild(removal)
        } else 0
        val totalTurns = baseTurns + removalTurns

        val diffStats = tile.getStatDiffForAlternative(setImprovement = improvement)
        diffStats.add(tile.getImprovementMaintenance(improvement, civ))
        val resource = tile.getViewableResource(civ)

        val hoverBg = ImageGetter.getWhiteDotDrawable().tint(Color.valueOf("#255b8a66"))
        val boneBg = materialPatch(Material.Bone, "inlay") ?: PanelShape.ButtonSelected.create()

        val button = Button(Button.ButtonStyle()).apply {
            name = "build-row-${improvement.name}"
            if (isCurrent) background = boneBg
            touchable = Touchable.enabled
        }

        val line = Table().apply { left() }
        val picture = Thing.create(Thing.Kind.Improvement, improvement.name, 50f, off = locked)
        line.add(picture).size(p(50f)).padLeft(p(5f)).padRight(p(8f))

        val words = Table().apply {
            left()
            clip = true
        }
        val nameColor = when {
            isCurrent -> HudStyle.boneText
            locked -> HudStyle.off
            else -> HudStyle.text
        }
        words.add(HudStyle.label(improvement.name.tr(hideIcons = true), 17f, nameColor, medium = true, translate = false).apply {
            setEllipsis(true)
        }).growX().minWidth(0f).left().row()

        val secondActor: Actor = when {
            locked && report.researchableTech != null -> {
                val techName = report.researchableTech!!.name.tr(hideIcons = true)
                val lineText = if (civ.isPlannedToBeResearched(report.researchableTech!!.name))
                    "Researching [$techName]".tr(hideIcons = true)
                else "Learn [$techName] first".tr(hideIcons = true)
                HudStyle.label(lineText, 14.5f, Color.valueOf("#a6b0b8"), translate = false).apply { setEllipsis(true) }
            }
            locked -> {
                val reason = report.reasons.firstOrNull()?.tr(hideIcons = true) ?: ""
                HudStyle.label(reason, 14.5f, Color.valueOf("#a6b0b8"), translate = false).apply { setEllipsis(true) }
            }
            else -> buildPrototypeChange(diffStats, resource?.takeIf { it.isImprovedBy(improvement.name) }?.name,
                improvement, onBone = isCurrent)
        }
        words.add(secondActor).growX().minWidth(0f).left().padTop(p(2f))
        line.add(words).growX().minWidth(0f)

        if (totalTurns > 0) {
            val turnsLabel = if (totalTurns == 1) "1 turn".tr() else "[$totalTurns] turns".tr()
            val turnsColor = when {
                isCurrent -> Color.valueOf("#5c4f38")
                locked -> Color.valueOf("#9ba6ae")
                else -> Color.valueOf("#c2cbd2")
            }
            line.add(HudStyle.label(turnsLabel, 14.5f, turnsColor, translate = false)).padLeft(p(6f)).padRight(p(10f))
        }

        button.add(line).grow().row()
        if (!last) {
            button.add(ImageGetter.getDot(Color.valueOf("#8f816399"))).growX().height(p(1f)).padLeft(p(58f))
        }

        val clickable = isCurrent || (canBuild && canAct) || report.researchableTech != null
        if (clickable && !isCurrent) {
            button.addListener(object : InputListener() {
                override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                    if (pointer == -1) button.background = hoverBg
                }
                override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                    if (pointer == -1) button.background = null
                }
            })
        }

        when {
            isCurrent -> button.onActivation(UncivSound.Paper) { closeDrawer() }
            report.isEmpty() && canAct -> {
                button.onActivation(UncivSound.Paper) { accept(improvement) }
                val shortcutKey = ImprovementPickerScreen.getShortcutKey(improvement, tile, unit)
                if (shortcutKey != null) {
                    button.keyShortcuts.add(KeyShortcutDispatcher.KeyShortcut(KeyboardBinding.None, KeyCharAndCode(shortcutKey), priority = 2))
                }
            }
            report.isQueueable() && canAct -> {
                val removal = report.removalImprovement!!
                button.onActivation(UncivSound.Paper) { accept(removal, improvement) }
            }
            report.researchableTech != null -> {
                val tech = report.researchableTech!!
                button.onActivation(UncivSound.Paper) {
                    closeDrawer()
                    worldScreen.game.pushScreen { TechPickerScreen(worldScreen.viewingCiv, tech) }
                }
            }
        }

        hover(button, buildPrototypeTooltip(improvement, report, diffStats, removalTurns, resource?.takeIf { it.isImprovedBy(improvement.name) }?.name))
        return button
    }

    private fun buildPrototypeChange(stats: Stats, providesResource: String?, improvement: TileImprovement, onBone: Boolean): Table {
        val row = Table().apply { left() }
        val goodColor = if (onBone) Color.valueOf("#2e5f1f") else HudStyle.good
        val badColor = if (onBone) Color.valueOf("#8c2d20") else HudStyle.bad
        for ((stat, value) in stats) {
            val rounded = (value * 10).roundToInt() / 10f
            if (rounded == 0f) continue
            val icon = YieldIcon.entries.firstOrNull { it.name == stat.name } ?: continue
            val text = (if (rounded < 0f) "−" else "+") + formatAmount(abs(rounded))
            row.add(Good(icon, 16f)).size(p(16f)).padRight(p(4f))
            row.add(HudStyle.label(text, 15f, if (rounded < 0f) badColor else goodColor, medium = true, translate = false))
                .padRight(p(11f))
        }
        if (!row.hasChildren()) {
            val fallback = when {
                providesResource != null -> "Provides [$providesResource]".tr()
                improvement.name == Constants.cancelImprovementOrder -> "Stops current work".tr()
                improvement.name == Constants.repair -> "Repairs pillaged tile".tr()
                else -> ""
            }
            if (fallback.isNotEmpty()) {
                val color = if (onBone) Color.valueOf("#5c4f38") else HudStyle.quiet
                row.add(HudStyle.label(fallback, 14.5f, color, translate = false).apply { setEllipsis(true) }).left()
            }
        }
        return row
    }

    private fun buildPrototypeTooltip(
        improvement: TileImprovement,
        report: DrawerProblemReport,
        diffStats: Stats,
        removalTurns: Int,
        providesResource: String?,
    ): String = buildString {
        append(improvement.name.tr(hideIcons = true))
        val shortcut = if (report.isEmpty()) ImprovementPickerScreen.getShortcutKey(improvement, tile, unit) else null
        if (shortcut != null) append(" (${shortcut.uppercaseChar()})")
        val statNotes = diffStats.mapNotNull { (stat, value) ->
            val rounded = (value * 10).roundToInt() / 10f
            if (rounded == 0f) null
            else "${if (rounded < 0f) "−" else "+"}${formatAmount(abs(rounded))} ${stat.name.tr()}"
        }
        if (statNotes.isNotEmpty()) append("\n").append(statNotes.joinToString(", "))
        if (providesResource != null) append("\n").append("Provides [$providesResource]".tr())
        if (report.isQueueable()) {
            append("\n").append("Clears [$lastTerrainName] first ([$removalTurns] turns)".tr())
        }
        val currentImprovement = tile.improvement
        if (currentImprovement != null && !improvement.isRoad() && !improvement.name.startsWith(Constants.remove)
            && improvement.name != Constants.cancelImprovementOrder) {
            append("\n").append("Replaces [$currentImprovement]".tr())
        }
        if (ImprovementPickerScreen.isOutOfWorkRange(improvement, tile, diffStats)) {
            append("\n").append("Not in city work range".tr())
        }
        if (!report.isEmpty() && !report.isQueueable()) {
            for (reason in report.reasons) append("\n").append(reason.tr())
        }
    }

    private fun formatAmount(value: Float): String {
        val whole = value.roundToInt()
        return if (abs(value - whole) < 0.05f) whole.tr() else value.tr()
    }

    private fun p(points: Float) = HudStyle.points(points)

    private fun addImprovementRow(improvement: TileImprovement, report: DrawerProblemReport) {
        val rowTable = Table().apply { pad(4f, 2f, 4f, 2f) }
        rowTable.add(ImageGetter.getImprovementPortrait(improvement.name, 28f)).size(28f).padRight(8f).top()

        val infoTable = Table().apply { left() }
        val baseTurns = if (tile.improvementInProgress == improvement.name) tile.turnsToImprovement
        else unit.getTurnsToBuild(improvement)
        val totalTurns = if (report.isQueueable()) {
            val removal = report.removalImprovement!!
            val removalTurns = if (tile.improvementInProgress == removal.name) tile.turnsToImprovement
            else unit.getTurnsToBuild(removal)
            removalTurns + baseTurns
        } else baseTurns

        val titleText = buildString {
            append(improvement.name.tr(true))
            if (totalTurns > 0) append(" - $totalTurns${Fonts.turn}")
        }
        infoTable.add(plainLabel(
            titleText,
            if (tile.improvementInProgress == improvement.name) Color.GREEN else Hud3D.ivory,
            15
        )).left().row()

        val diffStats = tile.getStatDiffForAlternative(setImprovement = improvement)
        diffStats.add(tile.getImprovementMaintenance(improvement, civ))
        val subLine = Table().apply { left() }
        subLine.add(buildStatsTable(diffStats)).left()
        val resource = tile.getViewableResource(civ)
        if (resource != null && resource.isImprovedBy(improvement.name)) {
            subLine.add("Provides [${resource.name}]".toLabel(Hud3D.gold, 12)).padLeft(6f)
        }
        infoTable.add(subLine).left().row()

        fun addHint(alreadyTranslated: String) {
            infoTable.add(plainLabel(alreadyTranslated, MenuFrame.secondaryText, 12).apply {
                wrap = true
                setAlignment(Align.left)
            }).growX().left().row()
        }
        val currentImprovement = tile.improvement
        if (currentImprovement != null && !improvement.isRoad() && !improvement.name.startsWith(Constants.remove)
                && improvement.name != Constants.cancelImprovementOrder)
            addHint("Replaces [$currentImprovement]".tr())
        if (ImprovementPickerScreen.isOutOfWorkRange(improvement, tile, diffStats))
            addHint("Not in city work range".tr())

        val researchableTech = report.researchableTech
        val offersResearch = researchableTech != null && worldScreen.canChangeState && !tile.isMarkedForCreatesOneImprovement()
            && (civ.isPlannedToBeResearched(researchableTech.name) || civ.canResearch(researchableTech.name))

        if (report.isQueueable()) {
            infoTable.add("${Constants.remove}[${lastTerrainName}] first".toLabel(MenuFrame.secondaryText, 12)).left().row()
        } else if (!report.isEmpty()) {
            // The button below says so already
            val reasons = if (offersResearch) report.reasons - "Research [${researchableTech.name}] first" else report.reasons
            if (reasons.isNotEmpty()) addHint(reasons.joinToString(", ") { it.tr() })
        }

        // Action bar placed neatly inside the info column so narrow 1000x600 drawers never clip right-hand buttons
        val actionBar = Table().apply { left() }
        val tileMarkedNow = tile.isMarkedForCreatesOneImprovement()
        val canAct = isStillValid()
        when {
            tile.improvementInProgress == improvement.name -> {
                actionBar.add("Current construction".toLabel(Color.GREEN, 12)).left()
            }
            tileMarkedNow -> Unit
            report.isEmpty() && canAct -> {
                val buildBtn = "Pick now!".toTextButton(SmallButtonStyle()).apply {
                    onActivation { accept(improvement) }
                    val shortcutKey = ImprovementPickerScreen.getShortcutKey(improvement, tile, unit)
                    if (shortcutKey != null) {
                        // Before the unit's own actions, or "M" would automate the worker instead of building a mine
                        keyShortcuts.add(KeyShortcutDispatcher.KeyShortcut(KeyboardBinding.None, KeyCharAndCode(shortcutKey), priority = 2))
                        addTooltip(KeyCharAndCode(shortcutKey))
                    }
                }
                actionBar.add(buildBtn).left()
            }
            report.isQueueable() && canAct -> {
                val removal = report.removalImprovement!!
                val clearAndBuildBtn = "Clear & build".toTextButton(SmallButtonStyle()).apply {
                    color = Color(0.75f, 1f, 0.75f, 1f)
                    onActivation { accept(removal, improvement) }
                }
                actionBar.add(clearAndBuildBtn).left()
            }
            report.researchableTech != null -> {
                val tech = report.researchableTech!!
                if (civ.isPlannedToBeResearched(tech.name)) {
                    val turns = civ.turnsToTechWithPrerequisites(tech.name)
                    actionBar.add("Researching [${tech.name}]: [$turns] turns".toLabel(Hud3D.gold, 12)).left()
                } else if (worldScreen.canChangeState && civ.canResearch(tech.name)) {
                    val techTurns = civ.turnsToTechWithPrerequisites(tech.name)
                    val techBtn = plainTextButton("Research [${tech.name}]".tr() + " - $techTurns${Fonts.turn}").apply {
                        onActivation(UncivSound.Paper) { research(tech) }
                    }
                    actionBar.add(techBtn).left()
                }
            }
        }
        if (actionBar.hasChildren()) infoTable.add(actionBar).left().padTop(4f).row()

        rowTable.add(infoTable).expandX().fillX().left()
        bodyTable.add(rowTable).growX().row()
        bodyTable.addSeparator(Hud3D.line, height = 1f).pad(2f, 0f, 2f, 0f)
    }

    private fun plainTextButton(alreadyTranslated: String): com.badlogic.gdx.scenes.scene2d.ui.TextButton =
        com.badlogic.gdx.scenes.scene2d.ui.TextButton(alreadyTranslated, SmallButtonStyle())

    private fun buildStatsTable(stats: Stats): Table {
        val t = Table()
        for ((key, value) in stats) {
            val rounded = (value * 10).roundToInt() * 0.1f
            if (rounded == 0f) continue
            t.add(ImageGetter.getStatIcon(key.name)).size(16f).padRight(2f)
            val prefix = if (rounded > 0) "+" else ""
            val lbl = plainLabel("$prefix${rounded.tr()}", if (rounded < 0) Color.CORAL else Color.WHITE, 13)
            t.add(lbl).padRight(6f)
        }
        return t
    }

    private class DrawerProblemReport {
        var removalImprovement: TileImprovement? = null
        var canRemoveNow: Boolean = false
        var researchableTech: Technology? = null
        val reasons = ArrayList<String>()
        fun isEmpty() = reasons.isEmpty() && removalImprovement == null
        fun isQueueable() = removalImprovement != null && canRemoveNow && reasons.isEmpty()
    }

    private fun analyzeProblems(improvement: TileImprovement, mayRemoveLastTerrain: Boolean = canRemoveLastTerrain): DrawerProblemReport? {
        val report = DrawerProblemReport()
        var problems = tile.getImprovementBuildingProblems(improvement, unit)
        var suggestRemoval = false
        if (!ImprovementPickerScreen.canReport(problems) && mayRemoveLastTerrain) {
            problems = tile.getImprovementBuildingProblems(improvement, unit, pretendLastTerrainRemoved = true)
            if (!ImprovementPickerScreen.canReport(problems)) return null
            suggestRemoval = true
        }
        if (!ImprovementPickerScreen.canReport(problems)) return null

        if (suggestRemoval) {
            val removalName = Constants.remove + lastTerrainName
            val removal = ruleset.tileImprovements[removalName]
            if (removal != null) {
                report.removalImprovement = removal
                val removalProblems = analyzeProblems(removal, mayRemoveLastTerrain = false)
                report.canRemoveNow = removalProblems?.isEmpty() == true && unit.canBuildImprovement(removal)
                if (!report.canRemoveNow) {
                    if (removalProblems != null && removalProblems.reasons.isNotEmpty()) {
                        report.reasons.addAll(removalProblems.reasons)
                        if (report.researchableTech == null) report.researchableTech = removalProblems.researchableTech
                    } else {
                        report.reasons.add("${Constants.remove}[${lastTerrainName}] first")
                    }
                }
            }
        }

        if (ImprovementBuildingProblem.MissingTech in problems) {
            val maxEraNumber = if (maxErasForward == Int.MAX_VALUE) Int.MAX_VALUE else civ.getEra().eraNumber
            for (tech in improvement.requiredTechnologies(ruleset)) {
                val techEra = tech?.era(ruleset) ?: continue
                if (civ.isResearched(tech.name)) continue
                if (techEra.eraNumber > maxEraNumber) return null
                report.reasons.add("Research [${tech.name}] first")
                if (report.researchableTech == null) report.researchableTech = tech
            }
        }
        if (ImprovementBuildingProblem.OutsideBorders in problems)
            report.reasons.add(UnitActionProblems.insideEmpire)
        if (ImprovementBuildingProblem.NotJustOutsideBorders in problems)
            report.reasons.add("Have this tile close to your borders")
        if (ImprovementBuildingProblem.MissingResources in problems) {
            for (unique in improvement.getMatchingUniques(UniqueType.ConsumesResources)) {
                val res = unique.params[1]
                if (civ.getResourceAmount(res) < unique.params[0].toInt())
                    report.reasons.add("Acquire more [$res]")
            }
            for ((res, amount) in unit.getStockpiledResourceRequirements(improvement)) {
                if (civ.getResourceAmount(res) < amount)
                    report.reasons.add("Acquire more [$res]")
            }
        }

        return report
    }
}
