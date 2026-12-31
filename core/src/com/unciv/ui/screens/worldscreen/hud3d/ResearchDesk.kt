package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.GUI
import com.unciv.UncivGame
import com.unciv.logic.civilization.Civilization
import com.unciv.models.UncivSound
import com.unciv.models.ruleset.Building.BuildingType
import com.unciv.models.ruleset.tech.Technology
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.audio.SoundPlayer
import com.unciv.ui.components.extensions.toStringSigned
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onClick
import com.unciv.ui.components.input.onDoubleClick
import com.unciv.ui.components.input.onRightClick
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.objectdescriptions.TechnologyDescriptions
import com.unciv.ui.popups.AskTextPopup
import com.unciv.ui.screens.pickerscreens.TechPickerScreen
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarResources
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarStats
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Prototype desktop Research desk for [TechPickerScreen], matching prototype/screens/research.js
 * and prototype/pictures/research.jpg & research-path.jpg.
 */
internal class ResearchDesk(
    private val pickerScreen: TechPickerScreen,
    private val civ: Civilization,
    initialCenter: Technology? = null,
    private val onSelectionChanged: (Technology?) -> Unit = {},
) : Table() {
    private companion object {
        const val TILE_W = 204f
        const val TILE_H = 60f
        const val DX = 253f
        const val DY = 69.5f
        const val X0 = 34f
        const val Y0 = 42f
        const val ERA_H = 30f

        val WIRE_DIM = Color.valueOf("#6b5d42")
        val WIRE_LIT = Color.valueOf("#c9b283")
        val WIRE_PATH = Color.valueOf("#ffd98a")
        val LATER_TEXT = Color.valueOf("#8b959d")
        val LATER_ICON = Color.valueOf("#6d7a82")
        val LATER_TIME = Color.valueOf("#758088")
        val OPEN_ICON = Color.valueOf("#c3d3de")
        val ERA_TEXT = Color.valueOf("#e6dcc4")
        val DIVIDER_TOP = Color.valueOf("#8f8163")
        val DIVIDER_BOTTOM = Color.valueOf("#8f816322")
        val LATER_TILE_TINT = Color.valueOf("#c4c6ca")
    }

    private enum class TechState { Known, Now, Open, Later }
    private data class UnlockItem(val kind: Thing.Kind, val name: String, val tag: String? = null)

    private val ruleset = civ.gameInfo.ruleset
    private val civTech = civ.tech
    private val freeTechPick = civTech.freeTechs != 0
    private val allTechs = ruleset.technologies.values.filter { it.column != null }
    private val iconsIndex = TechnologyDescriptions.buildTechIconsIndex(ruleset, civ)
    private val unlocksByTech: Map<String, List<UnlockItem>> = allTechs.associate { it.name to computeUnlocks(it) }
    private val turnsByTech: Map<String, String> = allTechs.associate { it.name to civTech.turnsToTech(it.name) }

    // Non-mutating preview goal when opened on a future tech (e.g. research-path or notification)
    private var previewGoal: Technology? = initialCenter?.takeIf {
        !freeTechPick && !civTech.isResearched(it.name) && !civTech.canBeResearched(it.name)
    }
    private var freeTechChoice: Technology? = initialCenter?.takeIf { freeTechPick && civTech.canBeResearched(it.name) }
    private var hoveredTech: Technology? = initialCenter
    private var searchQuery: String = ""

    private val maxCol = allTechs.maxOfOrNull { it.column!!.columnNumber } ?: 0
    private val maxRow = max(10, allTechs.maxOfOrNull { it.row } ?: 10)
    private val treePtsW = X0 + (maxCol + 1) * DX + 28f
    private val treePtsH = max(742f, Y0 + (maxRow - 1) * DY + TILE_H + 14f)

    private val treeGroup = Group().apply {
        isTransform = false
        setSize(p(treePtsW), p(treePtsH))
    }
    private val wires = BrassWires().apply { setSize(p(treePtsW), p(treePtsH)) }
    private val tilesLayer = Group().apply {
        isTransform = false
        setSize(p(treePtsW), p(treePtsH))
    }
    private val tileActors = HashMap<String, Group>()
    private val scrollPane: Across
    private val choiceBarHolder = Table()

    private fun p(points: Float) = HudStyle.points(points)

    init {
        setFillParent(true)
        val world = UncivGame.Current.worldScreen
        val strip = world?.let {
            TopStrip(it, WorldScreenTopBarStats(it.topBar), WorldScreenTopBarResources(it.topBar)).apply {
                update(civ)
            }
        }
        val sciRate = civ.stats.statsForNextTurn.science.roundToInt().toStringSigned()
        val side = Amount(
            YieldIcon.Science,
            "[amount] each turn".fillPlaceholders(sciRate).tr(),
            size = 22f,
        )

        val initialScroll = computeInitialScroll(initialCenter)
        scrollPane = Across(treeGroup, initialScroll).apply {
            setScrollingDisabled(false, maxRow <= 10)
            setScrollbarsOnTop(false)
        }

        val title = if (freeTechPick) "Choose a free technology" else "Research"
        val desk = Screen(title, Material.Leather, side = side, strip = strip, onClose = ::closeScreen)
        desk.contents.pad(0f)
        desk.contents.add(scrollPane).grow().minSize(0f).row()
        if (freeTechPick) {
            desk.contents.add(choiceBarHolder).growX().height(p(84f)).pad(p(10f), p(14f), p(12f), p(14f))
        }
        add(desk).grow()

        buildStaticEraHeader()
        treeGroup.addActor(wires)
        treeGroup.addActor(tilesLayer)
        rebuildTree()
        if (freeTechPick) rebuildFreeTechBar()

        setupShortcuts()
    }

    private fun computeInitialScroll(focus: Technology?): Float {
        if (focus != null) {
            val path = if (previewGoal != null) civTech.getRequiredTechsToDestination(focus) else emptyList()
            val targetCol = if (path.size > 1) {
                val minStepCol = path.minOf { it.column?.columnNumber ?: 0 }
                val goalCol = focus.column?.columnNumber ?: 0
                // Frame the path so its start is visible on the left and the goal sits cleanly on screen
                max(0f, minOf(minStepCol - 0.6f, goalCol - 2.2f))
            } else {
                max(0f, (focus.column?.columnNumber ?: 0) - 2f)
            }
            return targetCol * DX
        }
        val current = civTech.currentTechnology()
            ?: allTechs.firstOrNull { civTech.canBeResearched(it.name) }
        val col = current?.column?.columnNumber ?: 0
        return if (col <= 2) 0f else (col - 1.5f) * DX
    }

    private fun setupShortcuts() {
        pickerScreen.globalShortcuts.add(KeyCharAndCode.BACK) { handleEscape() }
        pickerScreen.globalShortcuts.add(KeyCharAndCode.ESC) { handleEscape() }
        pickerScreen.globalShortcuts.add(KeyboardBinding.Civilopedia) {
            val tech = hoveredTech ?: freeTechChoice ?: civTech.currentTechnology()
            if (tech != null) pickerScreen.openCivilopedia(tech.makeLink())
        }
        pickerScreen.globalShortcuts.add(KeyCharAndCode('/')) { openSearch() }
        pickerScreen.globalShortcuts.add(KeyCharAndCode.ctrl('f')) { openSearch() }
    }

    private fun handleEscape() {
        if (searchQuery.isNotEmpty()) {
            searchQuery = ""
            applySearchDimming()
            return
        }
        if (previewGoal != null) {
            previewGoal = null
            onSelectionChanged(null)
            rebuildTree()
            return
        }
        closeScreen()
    }

    private fun closeScreen() {
        pickerScreen.game.popScreen()
    }

    private fun openSearch() {
        AskTextPopup(
            pickerScreen,
            label = "Search technologies",
            defaultText = searchQuery,
            validate = { true },
            actionOnOk = { query ->
                searchQuery = query.trim().lowercase()
                applySearchDimming()
                if (searchQuery.isNotEmpty()) {
                    val match = allTechs
                        .sortedWith(compareBy({ it.column!!.columnNumber }, { it.row }))
                        .firstOrNull { matchesSearch(it, searchQuery) }
                    if (match != null) scrollToTech(match)
                }
            },
        ).open(force = true)
    }

    private fun matchesSearch(tech: Technology, query: String): Boolean {
        if (tech.name.lowercase().contains(query) || tech.name.tr(hideIcons = true).lowercase().contains(query)) return true
        for (u in unlocksByTech[tech.name].orEmpty()) {
            if (u.name.lowercase().contains(query) || u.name.tr(hideIcons = true).lowercase().contains(query)) return true
        }
        return false
    }

    private fun applySearchDimming() {
        for ((name, tile) in tileActors) {
            val tech = ruleset.technologies[name] ?: continue
            tile.color.a = if (searchQuery.isEmpty() || matchesSearch(tech, searchQuery)) 1f else 0.25f
        }
    }

    private fun scrollToTech(tech: Technology) {
        val col = tech.column?.columnNumber ?: return
        val targetX = p(max(0f, (col - 1.5f) * DX))
        scrollPane.scrollX = targetX.coerceIn(0f, scrollPane.maxX)
        scrollPane.updateVisualScroll()
    }

    private fun buildStaticEraHeader() {
        val eraColumns = LinkedHashMap<String, MutableList<Int>>()
        for (era in ruleset.eras.values.sortedBy { it.eraNumber }) {
            val cols = allTechs.filter { it.era() == era.name }.map { it.column!!.columnNumber }.distinct().sorted()
            if (cols.isNotEmpty()) eraColumns[era.name] = cols.toMutableList()
        }
        var index = 0
        for ((eraName, cols) in eraColumns) {
            val from = cols.first()
            val to = cols.last()
            val leftPts = if (index == 0) 0f else X0 + from * DX - 28f
            val widthPts = (to + 1 - from) * DX + (if (index == 0) 6f else 0f)
            val header = Table().apply {
                background = prototypePatch("strip", 0f) ?: PanelShape.Header.create()
                setBounds(p(leftPts), p(treePtsH - ERA_H), p(widthPts), p(ERA_H))
                val label = HudStyle.label(
                    eraName.tr(hideIcons = true).uppercase(),
                    14.5f,
                    ERA_TEXT,
                    medium = true,
                    translate = false,
                ).apply { setAlignment(Align.center) }
                add(label).grow()
            }
            treeGroup.addActor(header)

            if (index > 0) {
                val divider = VerticalFadeLine(DIVIDER_TOP, DIVIDER_BOTTOM).apply {
                    setBounds(p(X0 + from * DX - 29f), 0f, p(2f), p(treePtsH - ERA_H))
                }
                treeGroup.addActor(divider)
            }
            index++
        }
    }

    private fun activeSteps(): List<String> {
        if (freeTechPick) return emptyList()
        previewGoal?.let { goal ->
            val path = civTech.getRequiredTechsToDestination(goal).map { it.name }
            if (path.isNotEmpty()) return path
        }
        return if (civTech.techsToResearch.size > 1) civTech.techsToResearch else emptyList()
    }

    private fun stateOf(tech: Technology): TechState {
        if (civTech.isResearched(tech.name) && !tech.isContinuallyResearchable()) return TechState.Known
        if (!freeTechPick && civTech.currentTechnologyName() == tech.name) return TechState.Now
        if (civTech.canBeResearched(tech.name)) return TechState.Open
        return TechState.Later
    }

    private fun tilePosPts(tech: Technology): Pair<Float, Float> {
        val col = tech.column!!.columnNumber
        val xPts = X0 + col * DX
        val yTopPts = Y0 + (tech.row - 1) * DY
        return xPts to (treePtsH - yTopPts - TILE_H)
    }

    private fun rebuildTree() {
        val steps = activeSteps()
        val stepIndex = steps.withIndex().associate { (i, name) -> name to (i + 1) }

        // 1. Rebuild connecting brass wires in a single draw-call actor
        wires.clearWires()
        val states = allTechs.associate { it.name to stateOf(it) }
        for (tech in allTechs) {
            val (bxPts, byPts) = tilePosPts(tech)
            val x2 = p(bxPts + 2f)
            val y2 = p(byPts + TILE_H / 2f)
            val tState = states[tech.name] ?: TechState.Later
            val onPath = tech.name in stepIndex

            for (prereqName in tech.prerequisites) {
                val prereq = ruleset.technologies[prereqName] ?: continue
                if (prereq.column == null) continue
                val (axPts, ayPts) = tilePosPts(prereq)
                val x1 = p(axPts + TILE_W - 4f)
                val y1 = p(ayPts + TILE_H / 2f)
                val pState = states[prereqName] ?: TechState.Later
                val lit = pState == TechState.Known && tState != TechState.Later
                val wireColor = when {
                    onPath -> WIRE_PATH
                    lit -> WIRE_LIT
                    else -> WIRE_DIM
                }
                val wireWidth = p(if (onPath) 3.4f else 2.4f)
                val priority = when {
                    onPath -> 2
                    lit -> 1
                    else -> 0
                }
                wires.addHorizontalElbow(x1, y1, x2, y2, midX = x2 - p(24f), maxRadius = p(9f), width = wireWidth, color = wireColor, priority = priority)
            }
        }
        wires.finishSorting()

        // 2. Rebuild tech tiles
        tilesLayer.clearChildren()
        tileActors.clear()
        for (tech in allTechs) {
            val state = states[tech.name] ?: TechState.Later
            val step = if (steps.size > 1) stepIndex[tech.name] else null
            val tile = buildTechTile(tech, state, step)
            val (xPts, yPts) = tilePosPts(tech)
            tile.setPosition(p(xPts), p(yPts))
            tilesLayer.addActor(tile)
            tileActors[tech.name] = tile
        }
        applySearchDimming()
    }

    private fun buildTechTile(tech: Technology, state: TechState, step: Int?): Group {
        val isFreeSelected = freeTechPick && freeTechChoice?.name == tech.name
        val highlighted = state == TechState.Now || step != null || isFreeSelected
        val dimmed = state == TechState.Later && step == null

        val tile = Group().apply {
            isTransform = false
            touchable = Touchable.enabled
            setSize(p(TILE_W), p(TILE_H))
            name = "tech-${tech.name}"
        }

        val faceDrawable = when {
            state == TechState.Known -> keyFace(KeyTone.Bone)
            highlighted -> keyFace(KeyTone.Blue)
            dimmed -> keyFace(KeyTone.Dark).tint(LATER_TILE_TINT)
            else -> keyFace(KeyTone.Dark)
        }
        val bg = Image(faceDrawable).apply {
            setBounds(0f, 0f, p(TILE_W), p(TILE_H))
            touchable = Touchable.disabled
        }
        tile.addActor(bg)

        // Subtle hover highlight matching CSS .tech:hover
        tile.addListener(object : InputListener() {
            override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                if (pointer == -1) {
                    hoveredTech = tech
                    bg.color = Color.valueOf("#fff7e8")
                }
            }
            override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                if (pointer == -1) bg.color = Color.WHITE
            }
        })

        // Circular 62pt tech artwork overlapping left edge
        val art = Thing.create(Thing.Kind.Tech, tech.name, size = 62f, off = dimmed).apply {
            touchable = Touchable.disabled
            setPosition(p(24f - 31f), p(TILE_H / 2f - 31f))
        }
        tile.addActor(art)

        // Tech name
        val titleColor = when {
            state == TechState.Known -> HudStyle.boneText
            dimmed -> LATER_TEXT
            else -> HudStyle.text
        }
        val titleText = tech.name.tr(hideIcons = true)
        val titleRightMargin = when {
            step != null -> 22f
            state == TechState.Known -> 12f
            else -> 10f
        }
        val titleLabel = HudStyle.label(titleText, if (state == TechState.Known) 16f else 16.5f, titleColor, medium = true, translate = false).apply {
            touchable = Touchable.disabled
            setEllipsis(true)
            setAlignment(Align.left)
            if (state == TechState.Known) {
                setBounds(p(59f), 0f, p(TILE_W - 59f - titleRightMargin), p(TILE_H))
            } else {
                setBounds(p(59f), p(31f), p(TILE_W - 59f - titleRightMargin), p(23f))
            }
        }
        tile.addActor(titleLabel)

        if (state != TechState.Known) {
            // Unlock flat icons (up to 3; if >3 show 2 + ellipsis dots)
            val gives = unlocksByTech[tech.name].orEmpty()
            val iconColor = if (dimmed) LATER_ICON else OPEN_ICON
            if (gives.isNotEmpty()) {
                val row = Table().apply {
                    left()
                    touchable = Touchable.disabled
                    setBounds(p(59f), p(7f), p(96f), p(22f))
                }
                val shown = if (gives.size > 3) gives.take(2) else gives
                for ((idx, item) in shown.withIndex()) {
                    row.add(Thing.flat(item.kind, item.name, 20f, iconColor))
                        .size(p(20f))
                        .padRight(if (idx < shown.lastIndex || gives.size > 3) p(9f) else 0f)
                }
                if (gives.size > 3) {
                    row.add(HudStyle.label("···", 16f, iconColor, medium = true, translate = false))
                        .padBottom(p(2f))
                }
                tile.addActor(row)
            }

            // Timer + turns bottom-right
            val timeColor = when {
                highlighted -> HudStyle.science
                dimmed -> LATER_TIME
                else -> HudStyle.quiet
            }
            val turnsText = turnsByTech[tech.name] ?: ""
            val timeRow = Table().apply {
                right()
                touchable = Touchable.disabled
                setBounds(p(TILE_W - 64f), p(6f), p(55f), p(22f))
                add(Thing.flat(Thing.Kind.Other, "Timer", 15f, timeColor)).size(p(15f)).padRight(p(4f))
                add(HudStyle.label(turnsText, 14.5f, timeColor, medium = true, translate = false))
            }
            tile.addActor(timeRow)
        }

        // Gold step medal at top-right corner when part of a multi-step path
        if (step != null) {
            tile.addActor(stepMedal(step).apply {
                setPosition(p(TILE_W - 14f), p(TILE_H - 13f))
            })
        }

        // Tooltip with unlocks & effects
        hover(tile, buildTechTooltip(tech, state))

        // Interactions
        tile.onClick { onTechClicked(tech, state, queue = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT)) }
        tile.onRightClick {
            if (state == TechState.Known) pickerScreen.openCivilopedia(tech.makeLink())
            else if (!freeTechPick) onTechClicked(tech, state, queue = true)
        }
        tile.onDoubleClick(UncivSound.Paper) {
            if (!freeTechPick && state != TechState.Known) closeScreen()
        }

        return tile
    }

    private fun onTechClicked(tech: Technology, state: TechState, queue: Boolean) {
        hoveredTech = tech
        onSelectionChanged(tech)

        if (freeTechPick) {
            freeTechChoice = tech
            rebuildTree()
            rebuildFreeTechBar()
            return
        }

        if (civ.gameInfo.gameParameters.godMode && !civTech.isResearched(tech.name) && previewGoal == tech) {
            civTech.addTechnology(tech.name)
            previewGoal = null
            rebuildTree()
            return
        }

        if (state == TechState.Known) return
        if (GUI.getChangeStateProblem() != null) return

        val path = civTech.getRequiredTechsToDestination(tech)
        if (path.isEmpty()) return

        if (queue) {
            for (stepTech in path) {
                if (stepTech.name !in civTech.techsToResearch) civTech.techsToResearch.add(stepTech.name)
            }
        } else {
            civTech.techsToResearch = ArrayList(path.map { it.name })
        }
        previewGoal = null
        civTech.updateResearchProgress()
        pickerScreen.game.settings.addCompletedTutorialTask("Pick technology")
        UncivGame.Current.worldScreen?.shouldUpdate = true
        SoundPlayer.play(UncivSound.Paper)
        rebuildTree()
    }

    private fun rebuildFreeTechBar() {
        choiceBarHolder.clearChildren()
        val chosen = freeTechChoice
        val canPick = chosen != null && civTech.canBeResearched(chosen.name) && GUI.getChangeStateProblem() == null
        val reason = when {
            GUI.getChangeStateProblem() != null -> GUI.getChangeStateProblem()
            chosen == null -> "Choose a technology first"
            civTech.isResearched(chosen.name) -> "Already researched"
            !civTech.canBeResearched(chosen.name) -> {
                val missing = chosen.prerequisites.firstOrNull { !civTech.isResearched(it) }
                if (missing != null) "Research [$missing] first" else "Not available"
            }
            else -> null
        }
        val details = chosen?.let {
            val unlocks = unlocksByTech[it.name].orEmpty().take(3).joinToString(" · ") { u -> u.name.tr(hideIcons = true) }
            listOfNotNull(unlocks.takeIf { s -> s.isNotEmpty() })
        }.orEmpty()
        val picture = chosen?.let { Thing.create(Thing.Kind.Tech, it.name, 66f) }
        val bar = ChoiceBar(
            empty = "Choose a free technology",
            button = "Choose",
            why = reason,
            title = chosen?.name?.tr(hideIcons = true),
            details = details,
            picture = picture,
            tone = KeyTone.Blue,
            buttonName = "research-free-confirm",
        ) {
            val target = chosen ?: return@ChoiceBar
            if (!canPick) return@ChoiceBar
            civTech.getFreeTechnology(target.name)
            civTech.updateResearchProgress()
            pickerScreen.game.settings.addCompletedTutorialTask("Pick technology")
            UncivGame.Current.worldScreen?.shouldUpdate = true
            closeScreen()
        }
        choiceBarHolder.add(bar).grow()
    }

    private fun stepMedal(number: Int): Stack {
        val diameter = p(26f)
        return Stack().apply {
            touchable = Touchable.disabled
            setSize(diameter, diameter)
            add(Image(ImageGetter.getCircleDrawable()).apply { color = Color.valueOf("#0a0b0d") })
            add(Table().apply {
                pad(p(1.5f))
                add(Image(ImageGetter.getCircleDrawable()).apply { color = Color.valueOf("#d8ac47") }).grow()
            })
            add(Table().apply {
                pad(p(2.5f))
                add(Image(ImageGetter.getCircleDrawable()).apply { color = Color.valueOf("#f3d47d") }).grow()
            })
            add(HudStyle.label(number.toString(), 14.5f, Color.valueOf("#2b2010"), medium = true, translate = false).apply {
                setAlignment(Align.center)
            })
        }
    }

    private fun computeUnlocks(tech: Technology): List<UnlockItem> {
        val list = ArrayList<UnlockItem>()
        for (unit in iconsIndex.enabledUnitsByTech[tech.name].orEmpty()) {
            list.add(UnlockItem(Thing.Kind.Unit, unit.name))
        }
        val buildings = iconsIndex.enabledBuildingsByTech[tech.name].orEmpty()
        for (b in buildings.filter { it.type == BuildingType.Building }) {
            list.add(UnlockItem(Thing.Kind.Building, b.name))
        }
        for (b in buildings.filter { it.type != BuildingType.Building }) {
            list.add(UnlockItem(Thing.Kind.Building, b.name, "Wonder"))
        }
        for (imp in iconsIndex.improvementsByTechRequired[tech.name].orEmpty()) {
            list.add(UnlockItem(Thing.Kind.Improvement, imp.name))
        }
        for (res in iconsIndex.resourcesByRevealedTech[tech.name].orEmpty()) {
            list.add(UnlockItem(Thing.Kind.Resource, res.name, "becomes visible"))
        }
        return list
    }

    private fun buildTechTooltip(tech: Technology, state: TechState): String {
        val out = StringBuilder()
        out.append(tech.name.tr(hideIcons = true))
        val path = if (state == TechState.Later) civTech.getRequiredTechsToDestination(tech) else emptyList()
        val status = when {
            state == TechState.Known -> "You know this".tr()
            state == TechState.Now -> {
                val t = turnsByTech[tech.name] ?: "1"
                if (t == "1") "1 turn left".tr() else "[turns] turns left".fillPlaceholders(t).tr()
            }
            path.size > 1 -> {
                val totalTurns = civTech.turnsToTechs(path.map { it.name })
                "[count] technologies, [turns] turns".fillPlaceholders(path.size.toString(), totalTurns).tr()
            }
            else -> {
                val t = turnsByTech[tech.name] ?: "1"
                if (t == "1") "1 turn".tr() else "[turns] turns".fillPlaceholders(t).tr()
            }
        }
        out.append('\n').append(status)
        val desc = tech.getDescription(civ).tr(hideIcons = true).trim()
        if (desc.isNotEmpty()) out.append("\n\n").append(desc)
        return out.toString()
    }

    /** A 2pt vertical brass divider fading smoothly toward the bottom of the desk. */
    private class VerticalFadeLine(private val top: Color, private val bottom: Color) : Actor() {
        private val region = ImageGetter.getWhiteDotDrawable().region
        private val quad = FloatArray(20)

        init {
            touchable = Touchable.disabled
        }

        override fun draw(batch: Batch, parentAlpha: Float) {
            val topBits = Color(top.r, top.g, top.b, top.a * parentAlpha).toFloatBits()
            val botBits = Color(bottom.r, bottom.g, bottom.b, bottom.a * parentAlpha).toFloatBits()
            val u = region.u
            val v = region.v
            quad[0] = x; quad[1] = y; quad[2] = botBits; quad[3] = u; quad[4] = v
            quad[5] = x + width; quad[6] = y; quad[7] = botBits; quad[8] = u; quad[9] = v
            quad[10] = x + width; quad[11] = y + height; quad[12] = topBits; quad[13] = u; quad[14] = v
            quad[15] = x; quad[16] = y + height; quad[17] = topBits; quad[18] = u; quad[19] = v
            batch.draw(region.texture, quad, 0, quad.size)
        }
    }
}
