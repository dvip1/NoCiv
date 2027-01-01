package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Scaling
import com.unciv.Constants
import com.unciv.UncivGame
import com.unciv.logic.battle.BattleConstants
import com.unciv.logic.city.City
import com.unciv.logic.civilization.Civilization
import com.unciv.logic.civilization.Notification
import com.unciv.logic.civilization.NotificationIcon
import com.unciv.logic.map.tile.Tile
import com.unciv.logic.trade.TradeOfferType
import com.unciv.models.UncivSound
import com.unciv.models.ruleset.Building
import com.unciv.models.ruleset.Building.BuildingType
import com.unciv.models.ruleset.RejectionReasonType
import com.unciv.models.ruleset.tile.ResourceType
import com.unciv.models.ruleset.tile.Terrain
import com.unciv.models.ruleset.tile.TileResource
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.stats.Stat
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.components.YearTextUtil
import com.unciv.ui.components.fonts.Fonts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onRightClick
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.cityscreen.CityScreen
import com.unciv.ui.screens.civilopediascreen.CivilopediaCategories
import com.unciv.ui.screens.diplomacyscreen.DiplomacyScreen
import com.unciv.ui.screens.pickerscreens.TechPickerScreen
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

// ============================================================================
// Shared visual tokens & helpers for Wonders, Resources, and News empire pages
// ============================================================================

private val BOOK_INK = Color.valueOf("#2c2115")
private val BOOK_QUIET = Color.valueOf("#66513a")
private val BOOK_RULE = Color.valueOf("#75582f66")
private val BOOK_HOVER = Color.valueOf("#7a562322")
private val BOOK_CORNER = Color.valueOf("#6a4c22")

private val DIVIDER_GOLD = Color.valueOf("#a99a7c99")
private val DIVIDER_SHADOW = Color.valueOf("#00000088")

private val DIM_IMAGE_TINT = Color.valueOf("#a8aba8")
private val DIM_VEIL_TINT = Color.valueOf("#0d121440")
private val DIM_FRAME_TINT = Color.valueOf("#b5ae9c")
private val CARD_BACKING = Color.valueOf("#18201b")
private val FRAME_SHADOW = Color.valueOf("#0000007a")
private val FRAME_HOVER_TINT = Color.valueOf("#fff7e2")

private val MYSTERY_RIM = Color.valueOf("#8d826b")
private val MYSTERY_EDGE = Color.valueOf("#090b0e")
private val MYSTERY_FILL = Color.valueOf("#222624")
private val MYSTERY_TEXT = Color.valueOf("#b8b3a5")

private val SHELF_SHADOW_TOP = Color.valueOf("#00000078")
private val SHELF_SHADOW_BOT = Color.valueOf("#00000028")
private val RELIEF_DIM_TINT = Color.valueOf("#7f8380")

private val STRIPPED_GLYPHS = setOf(
    Fonts.turn, Fonts.strength, Fonts.rangedStrength, Fonts.movement, Fonts.health,
    Fonts.production, Fonts.gold, Fonts.food, Fonts.science, Fonts.culture,
    Fonts.happiness, Fonts.faith, Fonts.greatArtist, Fonts.greatEngineer,
    Fonts.greatGeneral, Fonts.greatMerchant, Fonts.greatScientist, Fonts.death,
    Fonts.automate, Fonts.pencil, Fonts.clock, Fonts.star, Fonts.status,
)

private fun cleanGlyphs(text: String): String = buildString(text.length) {
    for (ch in text) {
        if (ch in STRIPPED_GLYPHS || ch in '\uE000'..'\uF8FF') continue
        append(ch)
    }
}.replace(Regex("""\s{2,}"""), " ").trim()

/** Clean translated text with zero Unciv font icons (for [HoverCard], which escapes `[` itself). */
private fun trPlain(raw: String): String = cleanGlyphs(raw.tr(hideIcons = true, hideStats = true))

private fun trFillPlain(template: String, vararg args: String): String =
    cleanGlyphs(template.fillPlaceholders(*args).tr(hideIcons = true, hideStats = true))

/** Clean translated text ready for markup-enabled Jost labels (zero Unciv font icons). */
private fun cleanLabelText(text: String): String = cleanGlyphs(text).replace("[", "[[")

private fun trClean(raw: String): String = cleanLabelText(raw.tr(hideIcons = true, hideStats = true))

private fun trFill(template: String, vararg args: String): String =
    cleanLabelText(template.fillPlaceholders(*args).tr(hideIcons = true, hideStats = true))

private fun plainNumber(value: Int): String = if (value < 0) "−${abs(value)}" else value.toString()

private fun signedCount(value: Int): String = when {
    value > 0 -> "+$value"
    value < 0 -> "−${abs(value)}"
    else -> "0"
}

private fun turnsPhrase(turns: Int): String = when {
    turns <= 1 -> trClean("1 turn")
    else -> trFill("[turns] turns", turns.toString())
}

private fun openCityScreen(ctx: EmpirePageContext, city: City, select: Building? = null) {
    ctx.overviewScreen.game.pushScreen {
        CityScreen(ctx.viewingPlayer.gameView.getCityView(city), initSelectedConstruction = select)
    }
}

private fun openDiplomacyScreen(ctx: EmpirePageContext, otherCiv: Civilization, wantTrade: Boolean) {
    val showTrade = wantTrade && !otherCiv.isCityState && !ctx.civ.isCityState && !ctx.civ.isAtWarWith(otherCiv)
    val foreign = ctx.viewingPlayer.gameView.getForeignCivView(otherCiv)
    ctx.overviewScreen.game.pushScreen {
        DiplomacyScreen(ctx.viewingPlayer, foreign, showTrade = showTrade)
    }
}

private fun jumpToTile(tile: Tile) {
    val worldScreen = UncivGame.Current.resetToWorldScreen()
    worldScreen.mapHolder.setCenterPosition(tile.position)
}

/** Clamps a brass [Nameplate] cleanly to [minWidthPx]..[maxWidthPx] without overflowing long names. */
private fun fitNameplate(plate: Nameplate, minWidthPx: Float, maxWidthPx: Float): Float {
    plate.pack()
    val desired = plate.prefWidth + HudStyle.points(14f)
    val finalW = desired.coerceIn(minWidthPx, maxWidthPx)
    if (desired > maxWidthPx) {
        val label = plate.children.filterIsInstance<Label>().firstOrNull()
        if (label != null) {
            label.setEllipsis(true)
            plate.getCell(label)?.minWidth(0f)?.growX()
            val innerMax = (maxWidthPx - HudStyle.points(34f)).coerceAtLeast(HudStyle.points(40f))
            if (label.prefWidth > innerMax) {
                val ratio = (innerMax / label.prefWidth).coerceAtLeast(0.84f)
                label.setFontScale(label.fontScaleX * ratio)
            }
            plate.invalidate()
        }
    }
    return finalW
}

private fun goldDivider(): Table = Table().apply {
    top()
    add(Image(ImageGetter.getWhiteDotDrawable()).apply { color = DIVIDER_GOLD })
        .width(HudStyle.points(2f)).growY().minHeight(HudStyle.points(610f))
    add(Image(ImageGetter.getWhiteDotDrawable()).apply { color = DIVIDER_SHADOW })
        .width(HudStyle.points(1f)).growY().minHeight(HudStyle.points(610f))
}

private fun mysteryDisc(sizePts: Float): Group = Group().apply {
    isTransform = false
    touchable = Touchable.disabled
    val side = HudStyle.points(sizePts)
    setSize(side, side)
    val circle = ImageGetter.getCircleDrawable()
    addActor(Image(circle).apply {
        color = MYSTERY_RIM
        setBounds(0f, 0f, side, side)
    })
    val rim = HudStyle.points(2.5f)
    addActor(Image(circle).apply {
        color = MYSTERY_EDGE
        setBounds(rim, rim, side - rim * 2f, side - rim * 2f)
    })
    val inner = rim + HudStyle.points(1.5f)
    addActor(Image(circle).apply {
        color = MYSTERY_FILL
        setBounds(inner, inner, side - inner * 2f, side - inner * 2f)
    })
    val mark = HudStyle.label("?", sizePts * 0.48f, MYSTERY_TEXT, medium = true, translate = false).apply {
        setAlignment(Align.center)
        setBounds(0f, 0f, side, side)
    }
    addActor(mark)
}

private fun ownerBadge(civ: Civilization, sizePts: Float): Actor =
    if (civ.isCityState) Thing.create(Thing.Kind.CityState, civ.cityStateType.name, sizePts)
    else Nation(civ.nation, sizePts)

private fun attachFrameHover(target: Actor, frame: Image, baseTint: Color) {
    target.addListener(object : InputListener() {
        override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
            if (pointer == -1) frame.color = FRAME_HOVER_TINT
        }
        override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
            if (pointer == -1 && (toActor == null || !toActor.isDescendantOf(target))) {
                frame.color = baseTint
            }
        }
    })
}

private fun attachRowHover(row: Table, hoverBg: Drawable) {
    row.addListener(object : InputListener() {
        override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
            if (pointer == -1) row.background = hoverBg
        }
        override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
            if (pointer == -1 && (toActor == null || !toActor.isDescendantOf(row))) {
                row.background = null
            }
        }
    })
}

// ============================================================================
// 1. WONDERS PAGE (prototype/screens/empire/wonders.js)
// ============================================================================

internal class WondersEmpirePage(private val ctx: EmpirePageContext) : EmpirePage {
    override val title = "Wonders"
    override val desk = Material.GreenLeather

    private data class OwnedWonder(val wonder: Building, val city: City)
    private data class BuildingWonder(
        val wonder: Building,
        val city: City,
        val progress: Float,
        val turnsLeft: Int?,
        val queuedOnly: Boolean,
    )
    private data class FreeWonder(
        val wonder: Building,
        val buildableCity: City?,
        val buildTurns: Int?,
        val missingTech: String?,
        val techPlanned: Boolean,
        val techTurnsAway: String?,
        val otherReason: String?,
    )
    private data class LostWonder(
        val wonder: Building,
        val owner: Civilization,
        val city: City,
        val knowsOwner: Boolean,
        val cityExplored: Boolean,
    )
    private data class NaturalWonderItem(
        val name: String,
        val terrain: Terrain?,
        val tile: Tile,
        val ownedByUs: Boolean,
        val knownOwner: Civilization?,
        val nearestCity: City?,
    )

    private val root = Table()
    private var wallScroll: Across? = null
    private var selectedBuildableIndex = 0
    private var activeRoomIndex = 0
    private var isLateMode = false

    private val yours = ArrayList<OwnedWonder>()
    private val beingBuilt = ArrayList<BuildingWonder>()
    private val buildableNow = ArrayList<FreeWonder>()
    private val needsTechOrReq = ArrayList<FreeWonder>()
    private val lost = ArrayList<LostWonder>()
    private val naturals = ArrayList<NaturalWonderItem>()

    private val roomEntries = ArrayList<Pair<String, Actor>>()
    private val wonderCards = HashMap<String, Actor>()

    override fun build(): Actor {
        collectData()
        populateRoot()
        return root
    }

    override fun refresh() {
        collectData()
        populateRoot()
    }

    override fun side(): Actor? {
        if (!isLateMode || roomEntries.size <= 1) return null
        val labels = roomEntries.map { it.first }
        val clamped = activeRoomIndex.coerceIn(0, labels.lastIndex)
        activeRoomIndex = clamped
        return Keys(labels, clamped) { idx ->
            activeRoomIndex = idx
            jumpToRoom(idx)
        }
    }

    override fun select(selection: String) {
        if (selection.isEmpty()) return
        if (!isLateMode) {
            val idx = buildableNow.indexOfFirst { it.wonder.name == selection }
            if (idx >= 0 && idx != selectedBuildableIndex) {
                selectedBuildableIndex = idx
                populateRoot()
                return
            }
        }
        val target = wonderCards[selection] ?: return
        scrollToActor(target)
    }

    private fun jumpToRoom(index: Int) {
        val roomActor = roomEntries.getOrNull(index)?.second ?: return
        scrollToActor(roomActor)
    }

    private fun scrollToActor(target: Actor) {
        val scroll = wallScroll ?: return
        scroll.validate()
        var x = target.x
        var p = target.parent
        while (p != null && p !== scroll.actor) {
            x += p.x
            p = p.parent
        }
        scroll.scrollX = (x - ctx.p(34f)).coerceIn(0f, scroll.maxX)
    }

    private fun collectData() {
        yours.clear()
        beingBuilt.clear()
        buildableNow.clear()
        needsTechOrReq.clear()
        lost.clear()
        naturals.clear()

        val civ = ctx.civ
        val ruleset = ctx.ruleset
        val collator = UncivGame.Current.settings.getCollatorFromLocale()
        val isSpectator = civ.isSpectator

        val builtCities = HashMap<String, City>()
        for (city in ctx.gameInfo.getCities()) {
            for (b in city.cityConstructions.getBuiltBuildings()) {
                if (b.type == BuildingType.Wonder) builtCities[b.name] = city
            }
        }

        val inProgressByWonder = HashMap<String, Pair<City, Boolean>>()
        for (city in civ.cities) {
            val current = city.cityConstructions.currentConstructionName()
            if (current.isNotEmpty() && ruleset.buildings[current]?.type == BuildingType.Wonder) {
                inProgressByWonder[current] = city to false
            }
            for (queued in city.cityConstructions.constructionQueue) {
                if (queued !in inProgressByWonder && ruleset.buildings[queued]?.type == BuildingType.Wonder) {
                    inProgressByWonder[queued] = city to true
                }
            }
        }

        val allWonders = ruleset.buildings.values
            .filter { it.type == BuildingType.Wonder && !it.isHiddenFromCivilopedia(ctx.gameInfo) }
            .sortedWith(
                compareBy<Building> { it.era(ruleset)?.eraNumber ?: 100 }
                    .thenBy { ruleset.technologies[it.requiredTech]?.column?.columnNumber ?: 100 }
                    .thenBy(collator) { it.name.tr(hideIcons = true) }
            )

        val currentEra = civ.getEraNumber()
        val candidateCities = civ.cities.filterNot { it.isPuppet }
        val hiddenUnbuildableTypes = setOf(
            RejectionReasonType.Obsoleted,
            RejectionReasonType.DisabledBySetting,
            RejectionReasonType.WonderDisabledEra,
            RejectionReasonType.UniqueToOtherNation,
            RejectionReasonType.ReplacedByOurUnique,
            RejectionReasonType.HiddenWithoutVictory,
            RejectionReasonType.Unbuildable,
            RejectionReasonType.ShouldNotBeDisplayed,
            RejectionReasonType.CannotBeBuilt,
        )

        val futureEraBackup = ArrayList<FreeWonder>()

        for (wonder in allWonders) {
            val builtCity = builtCities[wonder.name]
            if (builtCity != null) {
                if (builtCity.civ == civ) {
                    yours.add(OwnedWonder(wonder, builtCity))
                } else {
                    val knowsOwner = isSpectator || civ.knows(builtCity.civ)
                    val cityExplored = isSpectator || civ.hasExplored(builtCity.getCenterTile())
                    lost.add(LostWonder(wonder, builtCity.civ, builtCity, knowsOwner, cityExplored))
                }
                continue
            }

            val constructing = inProgressByWonder[wonder.name]
            if (constructing != null) {
                val (city, queuedOnly) = constructing
                val cost = wonder.getProductionCost(civ, city).coerceAtLeast(1)
                val workDone = city.cityConstructions.getWorkDone(wonder.name)
                val progress = (workDone.toFloat() / cost).coerceIn(0f, 1f)
                val prod = city.cityConstructions.productionForConstruction(wonder.name)
                val turnsLeft = if (prod > 0) city.cityConstructions.turnsToConstruction(wonder.name) else null
                beingBuilt.add(BuildingWonder(wonder, city, progress, turnsLeft, queuedOnly))
                continue
            }

            // Unique to another civ and not built -> do not clutter player's buildable/free lists
            if (wonder.uniqueTo != null && !civ.matchesFilter(wonder.uniqueTo!!, civ.state)) continue

            // Check if any non-puppet city can build it right now
            val buildableCities = candidateCities.filter { wonder.isBuildable(it.cityConstructions) }
            if (buildableCities.isNotEmpty()) {
                val fastest = buildableCities.minWith(
                    compareBy<City> {
                        val prod = it.cityConstructions.productionForConstruction(wonder.name)
                        if (prod > 0) it.cityConstructions.turnsToConstruction(wonder.name) else Int.MAX_VALUE
                    }.thenByDescending { it.isCapital() }
                        .thenByDescending { it.cityConstructions.productionForConstruction(wonder.name) }
                )
                val prod = fastest.cityConstructions.productionForConstruction(wonder.name)
                val turns = if (prod > 0) fastest.cityConstructions.turnsToConstruction(wonder.name) else null
                buildableNow.add(FreeWonder(wonder, fastest, turns, null, false, null, null))
                continue
            }

            // Not currently buildable: inspect why
            val missingTech = wonder.requiredTechs().firstOrNull { !civ.tech.isResearched(it) }
            if (candidateCities.isNotEmpty()) {
                val allPermanentlyBlocked = candidateCities.all { city ->
                    wonder.getRejectionReasons(city.cityConstructions).any { it.type in hiddenUnbuildableTypes }
                }
                if (allPermanentlyBlocked) continue
            } else {
                if (wonder.uniqueObjects.any { it.type == UniqueType.ObsoleteWith && civ.tech.isResearched(it.params[0]) }) continue
            }

            val techPlanned = missingTech != null && ctx.viewingPlayer.isPlannedToBeResearched(missingTech)
            val techTurns = if (missingTech != null && techPlanned) {
                ctx.viewingPlayer.turnsToTechWithPrerequisites(missingTech).takeIf { it.any(Char::isDigit) }
            } else null

            val otherReason = if (missingTech == null) {
                summarizeWonderRequirement(wonder, candidateCities)
            } else null

            val entry = FreeWonder(wonder, null, null, missingTech, techPlanned, techTurns, otherReason)
            val wonderEra = wonder.era(ruleset)?.eraNumber
            if (wonderEra == null || wonderEra <= currentEra + 1) {
                needsTechOrReq.add(entry)
            } else {
                futureEraBackup.add(entry)
            }
        }

        if (needsTechOrReq.isEmpty() && buildableNow.isEmpty() && futureEraBackup.isNotEmpty()) {
            needsTechOrReq.addAll(futureEraBackup.take(12))
        }

        buildableNow.sortWith(
            compareBy<FreeWonder> { it.buildTurns ?: Int.MAX_VALUE }
                .thenBy { it.wonder.era(ruleset)?.eraNumber ?: 100 }
                .thenBy(collator) { it.wonder.name.tr(hideIcons = true) }
        )

        needsTechOrReq.sortWith(
            compareByDescending<FreeWonder> { it.techPlanned }
                .thenBy { it.wonder.era(ruleset)?.eraNumber ?: 100 }
                .thenBy {
                    it.missingTech?.let { t -> ruleset.technologies[t]?.column?.columnNumber } ?: 100
                }
                .thenBy {
                    it.missingTech?.let { t -> ruleset.technologies[t]?.row } ?: 100
                }
                .thenBy(collator) { it.wonder.name.tr(hideIcons = true) }
        )

        // Discovered Natural Wonders (strict fog of war)
        val discoveredNaturals = ctx.gameInfo.tileMap.values
            .filter { it.isNaturalWonder() }
            .associateBy { it.naturalWonder!! }
        for ((nwName, tile) in discoveredNaturals.entries.sortedWith(compareBy(collator) { it.key.tr(hideIcons = true) })) {
            val owner = tile.getOwner()
            val discovered = owner == civ || nwName in civ.naturalWonders || isSpectator
            if (!discovered) continue
            val knownOwner = owner?.takeIf { it == civ || civ.knows(it) || isSpectator }
            val nearestCity = ctx.gameInfo.getCities()
                .filter {
                    it.getCenterTile().aerialDistanceTo(tile) <= 5 &&
                        (it.civ == civ || civ.knows(it.civ) || isSpectator) &&
                        (isSpectator || civ.hasExplored(it.getCenterTile()))
                }
                .minByOrNull { it.getCenterTile().aerialDistanceTo(tile) }
            naturals.add(
                NaturalWonderItem(
                    name = nwName,
                    terrain = ruleset.terrains[nwName],
                    tile = tile,
                    ownedByUs = owner == civ,
                    knownOwner = knownOwner,
                    nearestCity = nearestCity,
                )
            )
        }

        isLateMode = !(yours.isEmpty() && beingBuilt.isEmpty() && lost.size <= 1)
    }

    private fun summarizeWonderRequirement(wonder: Building, cities: List<City>): String {
        val sampleCity = cities.firstOrNull { it.isCapital() } ?: cities.firstOrNull()
        val reason = sampleCity?.let { city ->
            wonder.getRejectionReasons(city.cityConstructions)
                .firstOrNull { it.type != RejectionReasonType.RequiresTech }
        }
        return when (reason?.type) {
            RejectionReasonType.RequiresPolicy, RejectionReasonType.MorePolicyBranches -> trClean("Needs a policy")
            RejectionReasonType.MustBeOnTile, RejectionReasonType.MustBeNextToTile, RejectionReasonType.MustOwnTile,
            RejectionReasonType.WaterUnitsInCoastalCities -> {
                val cleaned = tidyEffects(listOf(reason.errorMessage)).firstOrNull()
                if (!cleaned.isNullOrBlank() && cleaned.length <= 38) cleanLabelText(cleaned)
                else trClean("Needs specific terrain")
            }
            RejectionReasonType.RequiresBuildingInThisCity, RejectionReasonType.RequiresBuildingInAllCities,
            RejectionReasonType.RequiresBuildingInSomeCity, RejectionReasonType.RequiresBuildingInSomeCities -> {
                val reqB = wonder.requiredBuilding
                if (reqB != null) trFill("Needs [requirement]", reqB) else trClean("Needs a building")
            }
            RejectionReasonType.ConsumesResources, RejectionReasonType.RequiresNearbyResource ->
                trClean("Needs a resource")
            RejectionReasonType.PopulationRequirement -> trClean("Needs more citizens")
            else -> {
                val cleaned = reason?.errorMessage?.let { tidyEffects(listOf(it)).firstOrNull() }
                if (!cleaned.isNullOrBlank() && cleaned.length <= 42) cleanLabelText(cleaned)
                else trClean("Requirements not met")
            }
        }
    }

    private fun populateRoot() {
        root.clearChildren()
        roomEntries.clear()
        wonderCards.clear()
        wallScroll = null

        val wall = if (isLateMode) buildLateWall() else buildEarlyWall()
        val scroll = Across(wall)
        wallScroll = scroll
        root.add(scroll).grow().minSize(0f)
    }

    // ---- Early Mode (matches empire-wonders.jpg) ----------------------------

    private fun buildEarlyWall(): Table = Table().apply {
        left().top()
        pad(ctx.p(10f), ctx.p(32f), ctx.p(14f), ctx.p(32f))

        // Left hero room: "You can build it now"
        val heroRoom = Table().apply {
            top().left()
            val headingText = if (buildableNow.isNotEmpty()) trClean("You can build it now")
            else trClean("No wonder can be built yet")
            add(HudStyle.label(headingText, 22f, HudStyle.woodText, medium = true, translate = false))
                .left().padBottom(ctx.p(16f)).row()

            if (buildableNow.isNotEmpty()) {
                val idx = selectedBuildableIndex.coerceIn(0, buildableNow.lastIndex)
                selectedBuildableIndex = idx
                val chosen = buildableNow[idx]
                val wonder = chosen.wonder
                val city = chosen.buildableCity!!
                val heroW = 572f
                val heroH = 414f

                val subtitle = if (chosen.buildTurns != null) {
                    if (chosen.buildTurns == 1) trFill("1 turn in [city]", city.name)
                    else trFill("[turns] turns in [city]", chosen.buildTurns.toString(), city.name)
                } else {
                    trFill("In [city]", city.name)
                }

                val heroPainting = buildFramedPainting(
                    wonderName = wonder.name,
                    artPath = resolveWonderArt(wonder.name),
                    widthPts = heroW,
                    heightPts = heroH,
                    dimmed = false,
                    withNameplate = true,
                    owner = null,
                    unknownOwner = false,
                    isNatural = false,
                    clickable = true,
                ).apply {
                    name = "empire-wonder-${wonder.name}"
                    touchable = Touchable.enabled
                    onActivation(UncivSound.Paper) { openCityScreen(ctx, city, wonder) }
                    onRightClick(UncivSound.Click) { ctx.overviewScreen.openCivilopedia(wonder.makeLink()) }
                    hoverCard(this, HoverSide.Right) { buildWonderHoverCard(wonder, subtitle) }
                }
                wonderCards[wonder.name] = heroPainting

                add(heroPainting).center().row()
                add(HudStyle.label(subtitle, 16f, HudStyle.woodQuiet, translate = false))
                    .center().padTop(ctx.p(6f)).padBottom(ctx.p(16f)).row()

                val effects = wonderEffectLines(wonder)
                val openBtn = Key(
                    words = trFill("Open [city]", city.name),
                    tone = KeyTone.Blue,
                    large = true,
                    translate = false,
                ) { openCityScreen(ctx, city, wonder) }.apply {
                    name = "empire-wonder-open-city"
                }
                openBtn.pack()
                val btnW = openBtn.prefWidth.coerceAtLeast(ctx.p(186f)).coerceAtMost(ctx.p(236f))
                val effectsMaxW = (ctx.p(heroW) - btnW - ctx.p(20f)).coerceAtLeast(ctx.p(260f))
                val footer = Table().apply {
                    val leftEffects = Table().apply {
                        left().top()
                        for ((i, line) in effects.take(3).withIndex()) {
                            val rowActor = if (line.length <= 34) {
                                wordsLine(line, 16.5f, HudStyle.woodText, Align.left, iconSize = 17f)
                            } else {
                                HudStyle.label(line, 16f, HudStyle.woodText, translate = false).apply {
                                    wrap = true
                                    setAlignment(Align.left)
                                }
                            }
                            add(rowActor).left().width(effectsMaxW)
                                .padBottom(if (i < 2) ctx.p(4f) else 0f).row()
                        }
                    }
                    add(leftEffects).width(effectsMaxW).left().top().padRight(ctx.p(20f))
                    add(openBtn).right().top().width(btnW).height(ctx.p(48f))
                }
                add(footer).width(ctx.p(heroW)).left().row()

                if (buildableNow.size > 1) {
                    val switcher = Table().apply {
                        left()
                        for ((bIdx, item) in buildableNow.take(5).withIndex()) {
                            val selected = bIdx == idx
                            val btn = Key(
                                words = trClean(item.wonder.name),
                                tone = if (selected) KeyTone.Bone else KeyTone.Dark,
                                translate = false,
                            ) {
                                selectedBuildableIndex = bIdx
                                populateRoot()
                            }
                            add(btn).height(ctx.p(34f)).padRight(ctx.p(6f))
                        }
                    }
                    add(switcher).left().padTop(ctx.p(12f)).row()
                }
            } else {
                val emptyFrame = buildEmptyHeroCard()
                add(emptyFrame).size(ctx.p(540f), ctx.p(360f)).left().row()
            }
        }
        add(heroRoom).top().left().padRight(ctx.p(36f))

        // Right room: "They need a technology first"
        if (needsTechOrReq.isNotEmpty()) {
            add(goldDivider()).growY().top().padRight(ctx.p(36f))
            val upcomingRoom = Table().apply {
                top().left()
                add(HudStyle.label(trClean("They need a technology first"), 22f, HudStyle.woodText, medium = true, translate = false))
                    .left().padBottom(ctx.p(16f)).row()
                val cards = needsTechOrReq.map { item -> buildUpcomingWonderCard(item, 246f, 180f) }
                add(buildColumnGrid(cards, rows = 2, colGapPts = 32f, rowGapPts = 22f)).left()
            }
            add(upcomingRoom).top().left()
        }

        // Preserve single lost wonder if present in Early mode
        if (lost.isNotEmpty()) {
            add(goldDivider()).growY().top().padLeft(ctx.p(36f)).padRight(ctx.p(36f))
            val lostRoom = Table().apply {
                top().left()
                add(HudStyle.label(trClean("Lost to others"), 22f, HudStyle.woodText, medium = true, translate = false))
                    .left().padBottom(ctx.p(16f)).row()
                val cards = lost.map { item -> buildLostWonderCard(item, 224f, 162f) }
                add(buildColumnGrid(cards, rows = 2, colGapPts = 28f, rowGapPts = 22f)).left()
            }
            add(lostRoom).top().left()
        }

        // Preserve discovered Natural Wonders in Early mode
        if (naturals.isNotEmpty()) {
            add(goldDivider()).growY().top().padLeft(ctx.p(36f)).padRight(ctx.p(36f))
            val nwRoom = Table().apply {
                top().left()
                add(HudStyle.label(trClean("Natural wonders"), 22f, HudStyle.woodText, medium = true, translate = false))
                    .left().padBottom(ctx.p(16f)).row()
                val cards = naturals.map { item -> buildNaturalWonderCard(item, 224f, 162f) }
                add(buildColumnGrid(cards, rows = 2, colGapPts = 28f, rowGapPts = 22f)).left()
            }
            add(nwRoom).top().left()
        }
    }

    private fun buildEmptyHeroCard(): Table = Well(Material.GreenLeather).apply {
        pad(ctx.p(28f))
        center()
        val msg = if (ctx.civ.cities.isEmpty()) {
            trClean("Found a city first to build a wonder.")
        } else {
            trClean("Research a technology to unlock your first wonder.")
        }
        add(HudStyle.label(msg, 19f, HudStyle.woodText, medium = true, translate = false).apply {
            wrap = true
            setAlignment(Align.center)
        }).width(ctx.p(440f)).center().padBottom(ctx.p(22f)).row()

        if (ctx.civ.cities.isNotEmpty()) {
            add(Key(trClean("Research"), KeyTone.Blue, large = true, translate = false) {
                ctx.overviewScreen.game.pushScreen { TechPickerScreen(ctx.civ) }
            }).height(ctx.p(48f)).minWidth(ctx.p(180f))
        }
    }

    // ---- Late Mode (matches empire-wonders-late.jpg) ------------------------

    private fun buildLateWall(): Table = Table().apply {
        left().top()
        pad(ctx.p(10f), ctx.p(32f), ctx.p(14f), ctx.p(32f))

        fun addRoom(keyTemplate: String, count: Int, heading: String, content: Actor) {
            if (roomEntries.isNotEmpty()) {
                add(goldDivider()).growY().top().padLeft(ctx.p(36f)).padRight(ctx.p(36f))
            }
            val roomBox = Table().apply {
                top().left()
                add(HudStyle.label(trClean(heading), 22f, HudStyle.woodText, medium = true, translate = false))
                    .left().padBottom(ctx.p(16f)).row()
                add(content).left().top()
            }
            roomEntries.add(keyTemplate.fillPlaceholders(count.toString()) to roomBox)
            add(roomBox).top().left()
        }

        if (yours.isNotEmpty()) {
            val cards = yours.map { buildOwnedWonderCard(it) }
            addRoom("Yours, [count]", yours.size, "Yours", buildColumnGrid(cards, rows = 2, colGapPts = 36f, rowGapPts = 22f))
        }

        if (beingBuilt.isNotEmpty()) {
            val cards = beingBuilt.map { buildInProgressWonderCard(it) }
            addRoom("Being built, [count]", beingBuilt.size, "Being built", buildColumnGrid(cards, rows = 2, colGapPts = 32f, rowGapPts = 22f))
        }

        val allFree = buildableNow + needsTechOrReq
        if (allFree.isNotEmpty()) {
            val cards = allFree.map { item ->
                if (item.buildableCity != null) buildFreeBuildableCard(item)
                else buildUpcomingWonderCard(item, 228f, 166f)
            }
            addRoom("Still free, [count]", allFree.size, "Still free", buildColumnGrid(cards, rows = 2, colGapPts = 32f, rowGapPts = 22f))
        }

        if (lost.isNotEmpty()) {
            val cards = lost.map { buildLostWonderCard(it, 196f, 140f) }
            addRoom("Lost, [count]", lost.size, "Lost to others", buildColumnGrid(cards, rows = 3, colGapPts = 26f, rowGapPts = 14f))
        }

        if (naturals.isNotEmpty()) {
            val cards = naturals.map { buildNaturalWonderCard(it, 224f, 162f) }
            addRoom("Natural, [count]", naturals.size, "Natural wonders", buildColumnGrid(cards, rows = 2, colGapPts = 28f, rowGapPts = 22f))
        }
    }

    private fun buildColumnGrid(cards: List<Actor>, rows: Int, colGapPts: Float, rowGapPts: Float): Table = Table().apply {
        left().top()
        val cols = ceil(cards.size.toDouble() / rows).toInt().coerceAtLeast(1)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val idx = c * rows + r
                val cell = if (idx < cards.size) add(cards[idx]).top().left() else add()
                if (c < cols - 1) cell.padRight(ctx.p(colGapPts))
                if (r < rows - 1) cell.padBottom(ctx.p(rowGapPts))
            }
            row()
        }
    }

    // ---- Individual Wonder Cards --------------------------------------------

    private fun buildOwnedWonderCard(item: OwnedWonder): Table {
        val w = 272f
        val h = 198f
        val subtitle = cleanLabelText(item.city.name)
        val painting = buildFramedPainting(
            wonderName = item.wonder.name,
            artPath = resolveWonderArt(item.wonder.name),
            widthPts = w,
            heightPts = h,
            dimmed = false,
            withNameplate = true,
            owner = null,
            unknownOwner = false,
            isNatural = false,
            clickable = true,
        )
        return Table().apply {
            name = "empire-wonder-${item.wonder.name}"
            top()
            add(painting).center().row()
            add(HudStyle.label(subtitle, 15f, HudStyle.woodQuiet, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }).width(ctx.p(w + 12f)).padTop(ctx.p(4f))
            touchable = Touchable.enabled
            onActivation(UncivSound.Paper) { openCityScreen(ctx, item.city) }
            onRightClick(UncivSound.Click) { ctx.overviewScreen.openCivilopedia(item.wonder.makeLink()) }
            hoverCard(this, HoverSide.Right) {
                buildWonderHoverCard(item.wonder, trFill("Built in [city]", item.city.name))
            }
        }.also { wonderCards[item.wonder.name] = it }
    }

    private fun buildInProgressWonderCard(item: BuildingWonder): Table {
        val w = 228f
        val h = 166f
        val subtitle = when {
            item.queuedOnly -> trFill("Queued in [city]", item.city.name)
            item.turnsLeft != null -> "${cleanLabelText(item.city.name)} · ${turnsPhrase(item.turnsLeft)}"
            else -> cleanLabelText(item.city.name)
        }
        val painting = buildFramedPainting(
            wonderName = item.wonder.name,
            artPath = resolveWonderArt(item.wonder.name),
            widthPts = w,
            heightPts = h,
            dimmed = item.queuedOnly,
            withNameplate = false,
            owner = null,
            unknownOwner = false,
            isNatural = false,
            clickable = true,
        )
        return Table().apply {
            name = "empire-wonder-${item.wonder.name}"
            top()
            add(painting).center().row()
            add(Bar(item.progress, Ring.Tone.Amber))
                .width(ctx.p(w - 28f)).height(ctx.p(10f)).padTop(ctx.p(8f)).row()
            add(HudStyle.label(trClean(item.wonder.name), 16.5f, HudStyle.woodText, medium = true, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }).width(ctx.p(w + 16f)).padTop(ctx.p(5f)).row()
            add(HudStyle.label(subtitle, 14.5f, HudStyle.woodQuiet, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }).width(ctx.p(w + 16f)).padTop(ctx.p(2f))
            touchable = Touchable.enabled
            onActivation(UncivSound.Paper) { openCityScreen(ctx, item.city, item.wonder) }
            onRightClick(UncivSound.Click) { ctx.overviewScreen.openCivilopedia(item.wonder.makeLink()) }
            hoverCard(this, HoverSide.Right) { buildWonderHoverCard(item.wonder, subtitle) }
        }.also { wonderCards[item.wonder.name] = it }
    }

    private fun buildFreeBuildableCard(item: FreeWonder): Table {
        val w = 228f
        val h = 166f
        val city = item.buildableCity!!
        val subtitle = if (item.buildTurns != null) {
            if (item.buildTurns == 1) trFill("1 turn in [city]", city.name)
            else trFill("[turns] turns in [city]", item.buildTurns.toString(), city.name)
        } else {
            trFill("Can build in [city]", city.name)
        }
        val painting = buildFramedPainting(
            wonderName = item.wonder.name,
            artPath = resolveWonderArt(item.wonder.name),
            widthPts = w,
            heightPts = h,
            dimmed = false,
            withNameplate = false,
            owner = null,
            unknownOwner = false,
            isNatural = false,
            clickable = true,
        )
        return Table().apply {
            name = "empire-wonder-${item.wonder.name}"
            top()
            add(painting).center().row()
            add(HudStyle.label(trClean(item.wonder.name), 16.5f, HudStyle.woodText, medium = true, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }).width(ctx.p(w + 16f)).padTop(ctx.p(7f)).row()
            add(HudStyle.label(subtitle, 14.5f, HudStyle.good, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }).width(ctx.p(w + 16f)).padTop(ctx.p(2f))
            touchable = Touchable.enabled
            onActivation(UncivSound.Paper) { openCityScreen(ctx, city, item.wonder) }
            onRightClick(UncivSound.Click) { ctx.overviewScreen.openCivilopedia(item.wonder.makeLink()) }
            hoverCard(this, HoverSide.Right) {
                buildWonderHoverCard(item.wonder, subtitle, actionHint = trFill("Open [city]", city.name))
            }
        }.also { wonderCards[item.wonder.name] = it }
    }

    private fun buildUpcomingWonderCard(item: FreeWonder, w: Float, h: Float): Table {
        val subtitle = when {
            item.missingTech != null && item.techTurnsAway != null ->
                trFill("Needs [tech], [turns] turns away", item.missingTech, item.techTurnsAway)
            item.missingTech != null ->
                trFill("Needs [requirement]", item.missingTech)
            !item.otherReason.isNullOrBlank() -> item.otherReason
            else -> trClean("Not buildable yet")
        }
        val painting = buildFramedPainting(
            wonderName = item.wonder.name,
            artPath = resolveWonderArt(item.wonder.name),
            widthPts = w,
            heightPts = h,
            dimmed = true,
            withNameplate = false,
            owner = null,
            unknownOwner = false,
            isNatural = false,
            clickable = true,
        )
        return Table().apply {
            name = "empire-wonder-${item.wonder.name}"
            top()
            add(painting).center().row()
            add(HudStyle.label(trClean(item.wonder.name), 16.5f, HudStyle.woodText, medium = true, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }).width(ctx.p(w + 16f)).padTop(ctx.p(7f)).row()
            add(HudStyle.label(subtitle, 14.5f, HudStyle.woodQuiet, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }).width(ctx.p(w + 16f)).padTop(ctx.p(2f))
            touchable = Touchable.enabled
            onActivation(UncivSound.Click) { ctx.overviewScreen.openCivilopedia(item.wonder.makeLink()) }
            if (item.missingTech != null) {
                onRightClick(UncivSound.Click) {
                    val tech = ctx.ruleset.technologies[item.missingTech]
                    ctx.overviewScreen.game.pushScreen { TechPickerScreen(ctx.civ, tech) }
                }
            }
            hoverCard(this, HoverSide.Right) { buildWonderHoverCard(item.wonder, subtitle) }
        }.also { wonderCards[item.wonder.name] = it }
    }

    private fun buildLostWonderCard(item: LostWonder, w: Float, h: Float): Table {
        // Strict Fog of War: never reveal unmet civ name or unexplored city
        val subtitle = when {
            item.knowsOwner && item.cityExplored ->
                "${trClean(item.owner.civName)} · ${cleanLabelText(item.city.name)}"
            item.knowsOwner -> trClean(item.owner.civName)
            else -> trClean("Somebody you haven't met")
        }
        val painting = buildFramedPainting(
            wonderName = item.wonder.name,
            artPath = resolveWonderArt(item.wonder.name),
            widthPts = w,
            heightPts = h,
            dimmed = true,
            withNameplate = false,
            owner = if (item.knowsOwner) item.owner else null,
            unknownOwner = !item.knowsOwner,
            isNatural = false,
            clickable = true,
        )
        return Table().apply {
            name = "empire-wonder-${item.wonder.name}"
            top()
            add(painting).center().row()
            add(HudStyle.label(trClean(item.wonder.name), 15.5f, HudStyle.woodText, medium = true, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }).width(ctx.p(w + 16f)).padTop(ctx.p(5f)).row()
            add(HudStyle.label(subtitle, 14.5f, HudStyle.woodQuiet, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }).width(ctx.p(w + 16f)).padTop(ctx.p(1f))
            touchable = Touchable.enabled
            onActivation(UncivSound.Click) { ctx.overviewScreen.openCivilopedia(item.wonder.makeLink()) }
            if (item.cityExplored) {
                onRightClick(UncivSound.Click) { jumpToTile(item.city.getCenterTile()) }
            }
            hoverCard(this, HoverSide.Right) { buildWonderHoverCard(item.wonder, subtitle) }
        }.also { wonderCards[item.wonder.name] = it }
    }

    private fun buildNaturalWonderCard(item: NaturalWonderItem, w: Float, h: Float): Table {
        val yieldsText = naturalWonderYieldSummary(item.terrain)
        val locationText = when {
            item.ownedByUs && item.nearestCity != null -> trFill("Yours · near [city]", item.nearestCity.name)
            item.ownedByUs -> trClean("In your borders")
            item.knownOwner != null -> trClean(item.knownOwner.civName)
            item.nearestCity != null -> trFill("Near [city]", item.nearestCity.name)
            else -> trClean("Discovered")
        }
        val subtitle = if (yieldsText.isNotEmpty()) yieldsText else locationText
        val painting = buildFramedPainting(
            wonderName = item.name,
            artPath = null,
            widthPts = w,
            heightPts = h,
            dimmed = false,
            withNameplate = false,
            owner = item.knownOwner?.takeIf { !item.ownedByUs },
            unknownOwner = false,
            isNatural = true,
            clickable = true,
        )
        return Table().apply {
            name = "empire-wonder-${item.name}"
            top()
            add(painting).center().row()
            add(HudStyle.label(trClean(item.name), 16.5f, HudStyle.woodText, medium = true, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }).width(ctx.p(w + 16f)).padTop(ctx.p(7f)).row()
            add(HudStyle.label(subtitle, 14.5f, HudStyle.woodQuiet, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }).width(ctx.p(w + 16f)).padTop(ctx.p(2f))
            touchable = Touchable.enabled
            onActivation(UncivSound.Click) { jumpToTile(item.tile) }
            onRightClick(UncivSound.Click) { ctx.overviewScreen.openCivilopedia("Terrain/${item.name}") }
            hoverCard(this, HoverSide.Right) { buildNaturalWonderHoverCard(item, locationText) }
        }.also { wonderCards[item.name] = it }
    }

    // ---- Framed Painting Widget ---------------------------------------------

    private fun resolveWonderArt(wonderName: String): String? {
        if (wonderName == "The Great Library" && Gdx.files.internal("interface/moments/library.jpg").exists()) {
            return "moments/library.jpg"
        }
        val path = "empire/$wonderName.jpg"
        return if (Gdx.files.internal("interface/$path").exists()) path else null
    }

    private fun buildFramedPainting(
        wonderName: String,
        artPath: String?,
        widthPts: Float,
        heightPts: Float,
        dimmed: Boolean,
        withNameplate: Boolean,
        owner: Civilization?,
        unknownOwner: Boolean,
        isNatural: Boolean,
        clickable: Boolean,
    ): Group {
        val wPx = ctx.p(widthPts)
        val hPx = ctx.p(heightPts)
        val plateOverhangPx = if (withNameplate) ctx.p(20f) else 0f
        val badgeOverhangPx = if (owner != null || unknownOwner) ctx.p(10f) else 0f
        val shadowPx = ctx.p(6f)

        val group = Group().apply {
            isTransform = false
            setSize(wPx + badgeOverhangPx, hPx + plateOverhangPx + badgeOverhangPx)
        }

        // Drop shadow under frame
        group.addActor(Image(ImageGetter.getWhiteDotDrawable()).apply {
            color = FRAME_SHADOW
            touchable = Touchable.disabled
            setBounds(ctx.p(3f), plateOverhangPx - shadowPx, wPx, hPx)
        })

        // Framed painting stack
        val texture = artPath?.let { ctx.pictures[it] }
        val customWonderSplash = if (texture == null && !isNatural && ImageGetter.wonderImageExists(wonderName)) {
            ImageGetter.getDrawable("WonderImages/$wonderName")
        } else null

        val inner = Table().apply {
            clip = true
            touchable = Touchable.disabled
            if (texture != null || customWonderSplash != null) {
                val drawable = texture?.let { TextureRegionDrawable(TextureRegion(it)) } ?: customWonderSplash!!
                val artStack = Stack().apply {
                    add(Image(drawable, Scaling.fill).apply {
                        if (dimmed) color = DIM_IMAGE_TINT
                    })
                    if (dimmed) {
                        add(Image(ImageGetter.getWhiteDotDrawable()).apply { color = DIM_VEIL_TINT })
                    }
                }
                add(artStack).grow().minSize(0f).pad(ctx.p(2f))
            } else {
                // Modded wonder or Natural Wonder fallback card
                val fallbackStack = Stack().apply {
                    add(Image(ImageGetter.getWhiteDotDrawable()).apply { color = CARD_BACKING })
                    val iconSizePts = min(widthPts, heightPts) * 0.56f
                    val iconActor: Actor = if (isNatural) {
                        CivilopediaCategories.Terrain.getImage?.invoke(wonderName, ctx.p(iconSizePts))
                            ?: Thing.create(Thing.Kind.Other, "Star", iconSizePts, off = dimmed)
                    } else {
                        Thing.create(Thing.Kind.Building, wonderName, iconSizePts, off = dimmed)
                    }
                    add(Table().apply {
                        center()
                        add(iconActor).size(ctx.p(iconSizePts))
                    })
                }
                add(fallbackStack).grow().minSize(0f).pad(ctx.p(2f))
            }
        }

        val baseFrameTint = if (dimmed) DIM_FRAME_TINT else Color.WHITE
        val frameImage = Image(prototypePatch("picture") ?: PanelShape.BannerEdge.create()).apply {
            color = baseFrameTint
            touchable = Touchable.disabled
        }

        val frameStack = Stack().apply {
            setBounds(0f, plateOverhangPx, wPx, hPx)
            add(inner)
            add(frameImage)
        }
        group.addActor(frameStack)

        if (clickable) attachFrameHover(group, frameImage, baseFrameTint)

        if (withNameplate) {
            val plate = Nameplate(wonderName).apply { touchable = Touchable.disabled }
            val minPlateW = ctx.p(min(154f, widthPts - 36f))
            val maxPlateW = (wPx - ctx.p(22f)).coerceAtLeast(minPlateW)
            val plateW = fitNameplate(plate, minPlateW, maxPlateW)
            val plateH = ctx.p(36f)
            plate.setBounds((wPx - plateW) / 2f, 0f, plateW, plateH)
            group.addActor(plate)
        }

        if (owner != null || unknownOwner) {
            val badgePts = 40f
            val badgePx = ctx.p(badgePts)
            val badge: Actor = if (owner != null) Nation(owner.nation, badgePts) else mysteryDisc(badgePts)
            badge.touchable = Touchable.disabled
            badge.setBounds(wPx + badgeOverhangPx - badgePx, plateOverhangPx + hPx + badgeOverhangPx - badgePx, badgePx, badgePx)
            group.addActor(badge)
        }

        return group
    }

    // ---- Wonder Effects & Hover Cards ---------------------------------------

    private fun wonderEffectLines(wonder: Building): List<String> {
        val lines = ArrayList<String>()
        val stats = wonder.cloneStats()
        val statOrder = listOf(Stat.Happiness, Stat.Culture, Stat.Science, Stat.Gold, Stat.Faith, Stat.Food, Stat.Production)
        for (stat in statOrder) {
            val v = stats[stat].roundToInt()
            if (v != 0) lines.add("${signedCount(v)} ${stat.name}")
        }
        val rawUniques = wonder.uniqueObjects
            .filterNot { it.isHiddenToUsers() }
            .map { it.getDisplayText() }
        lines.addAll(tidyEffects(rawUniques))
        return lines
    }

    private fun buildWonderHoverCard(wonder: Building, statusLine: String, actionHint: String? = null): HoverCard {
        val card = HoverCard(trPlain(wonder.name))
        if (statusLine.isNotBlank()) card.note(statusLine.replace("[[", "["))
        val effects = wonderEffectLines(wonder)
        for (line in effects.take(5)) {
            card.words(cleanGlyphs(line))
        }
        val cost = wonder.getProductionCost(ctx.civ, ctx.civ.getCapital())
        if (cost > 0) {
            card.line()
            card.fact(Good(YieldIcon.Production), trPlain("Production"), cost.toString(), HudStyle.production)
        }
        if (!actionHint.isNullOrBlank()) {
            card.note(actionHint.replace("[[", "["))
        }
        return card
    }

    private fun naturalWonderYieldSummary(terrain: Terrain?): String {
        if (terrain == null) return ""
        val parts = ArrayList<String>()
        for (stat in Stat.entries) {
            val v = terrain[stat].roundToInt()
            if (v != 0) parts.add("${signedCount(v)} ${trClean(stat.name)}")
        }
        return parts.take(3).joinToString(", ")
    }

    private fun buildNaturalWonderHoverCard(item: NaturalWonderItem, locationText: String): HoverCard {
        val card = HoverCard(trPlain(item.name))
        card.note(locationText.replace("[[", "["))
        val terrain = item.terrain
        if (terrain != null) {
            for (stat in Stat.entries) {
                val v = terrain[stat].roundToInt()
                if (v != 0) card.fact(stat, signedCount(v))
            }
            val uniques = tidyEffects(terrain.uniqueObjects.filterNot { it.isHiddenToUsers() }.map { it.getDisplayText() })
            for (line in uniques.take(4)) card.words(cleanGlyphs(line))
        }
        return card
    }
}

// ============================================================================
// 2. RESOURCES PAGE (prototype/screens/empire/resources.js)
// ============================================================================

internal class ResourcesEmpirePage(private val ctx: EmpirePageContext) : EmpirePage {
    override val title = "Resources"
    override val desk = Material.Walnut

    private data class OwnedResource(
        val resource: TileResource,
        val net: Int,
        val isStockpiled: Boolean,
        val stockpileAmount: Int,
        val perTurnNet: Int,
        val fromLand: Int,
        val imports: List<Pair<Civilization, Int>>,
        val exports: List<Pair<Civilization, Int>>,
        val cityStateImports: List<Pair<Civilization, Int>>,
        val unitUses: List<Pair<String, Int>>,
        val buildingUses: List<Pair<String, Int>>,
        val otherOrigins: List<Pair<String, Int>>,
        val unimprovedCount: Int,
        val wltkDemanding: List<String>,
        val wltkCelebrating: List<String>,
        val isObsolete: Boolean,
    ) {
        val primaryPartner: Civilization?
            get() = exports.firstOrNull()?.first
                ?: imports.firstOrNull()?.first
                ?: cityStateImports.firstOrNull()?.first

        val isDeficit: Boolean
            get() = if (isStockpiled) stockpileAmount < 0 || (stockpileAmount == 0 && perTurnNet < 0) else net < 0
    }

    private data class MissingResource(
        val resource: TileResource,
        val bestOwner: Civilization?,
        val allOwners: List<Civilization>,
        val wltkDemanding: List<String>,
    )

    private val root = Table()
    private val ownedStrategic = ArrayList<OwnedResource>()
    private val ownedLuxuries = ArrayList<OwnedResource>()
    private val missing = ArrayList<MissingResource>()

    private var happinessPerLuxury = 4
    private var totalLuxHappiness = 0
    private var activeLuxuryCount = 0

    override fun build(): Actor {
        collectData()
        populateRoot()
        return root
    }

    override fun refresh() {
        collectData()
        populateRoot()
    }

    override fun side(): Actor {
        if (activeLuxuryCount <= 0 && totalLuxHappiness <= 0) {
            return ctx.sideText("No luxuries yet", translate = true)
        }
        val words = if (activeLuxuryCount == 1) {
            trFill("+[happiness] from 1 luxury", totalLuxHappiness.toString())
        } else {
            trFill("+[happiness] from [count] luxuries", totalLuxHappiness.toString(), activeLuxuryCount.toString())
        }
        return Table().apply {
            add(Good(YieldIcon.Happiness, 22f)).size(ctx.p(22f)).padRight(ctx.p(7f))
            add(HudStyle.label(words, 17f, HudStyle.happiness, medium = true, translate = false))
        }
    }

    private fun collectData() {
        ownedStrategic.clear()
        ownedLuxuries.clear()
        missing.clear()

        val civ = ctx.civ
        val ruleset = ctx.ruleset
        val collator = UncivGame.Current.settings.getCollatorFromLocale()

        // Real per-luxury happiness & total luxury happiness from game stats
        var perLux = 4 + civ.getDifficulty().extraHappinessPerLuxury.roundToInt()
        civ.forEachMatchingUnique(UniqueType.BonusHappinessFromLuxury) { unique ->
            perLux += unique.params[0].toInt()
        }
        happinessPerLuxury = perLux.coerceAtLeast(0)

        val happinessBreakdown = civ.stats.getHappinessBreakdown()
        totalLuxHappiness = (
            (happinessBreakdown["Luxury resources"] ?: 0f) +
                (happinessBreakdown["City-State Luxuries"] ?: 0f) +
                (happinessBreakdown["Traded Luxuries"] ?: 0f)
            ).roundToInt()
        activeLuxuryCount = civ.getCivResourceSupply().asSequence()
            .filter { it.resource.resourceType == ResourceType.Luxury && it.amount > 0 }
            .count { res ->
                res.resource.getMatchingUniques(UniqueType.ObsoleteWith)
                    .none { u -> civ.tech.isResearched(u.params[0]) }
            }

        val detailed = civ.detailedCivResources

        // Active trade imports/exports per resource from known diplomacy managers
        val importsByRes = HashMap<String, MutableMap<Civilization, Int>>()
        val exportsByRes = HashMap<String, MutableMap<Civilization, Int>>()
        for (dm in civ.diplomacy.values) {
            val other = dm.otherCiv
            for (trade in dm.trades) {
                for (offer in trade.theirOffers) {
                    if (offer.type == TradeOfferType.Strategic_Resource || offer.type == TradeOfferType.Luxury_Resource) {
                        val map = importsByRes.getOrPut(offer.name) { LinkedHashMap() }
                        map[other] = (map[other] ?: 0) + offer.amount
                    }
                }
                for (offer in trade.ourOffers) {
                    if (offer.type == TradeOfferType.Strategic_Resource || offer.type == TradeOfferType.Luxury_Resource) {
                        val map = exportsByRes.getOrPut(offer.name) { LinkedHashMap() }
                        map[other] = (map[other] ?: 0) + offer.amount
                    }
                }
            }
        }

        // City-state ally provided resources
        val csImportsByRes = HashMap<String, MutableMap<Civilization, Int>>()
        if (!civ.isCityState) {
            var csBonus = 1f
            civ.forEachMatchingUnique(UniqueType.CityStateResources) { unique ->
                csBonus += unique.params[0].toFloat() / 100f
            }
            for (ally in civ.getKnownCivs().filter { it.isCityState && it.allyCiv == civ }) {
                for (supply in ally.cityStateFunctions.getCityStateResourcesForAlly()) {
                    if (supply.resource.hasUnique(UniqueType.CannotBeTraded, ally.state)) continue
                    val amt = (supply.amount * csBonus).toInt()
                    if (amt <= 0) continue
                    val map = csImportsByRes.getOrPut(supply.resource.name) { LinkedHashMap() }
                    map[ally] = (map[ally] ?: 0) + amt
                }
            }
        }

        // Unit consumption per resource
        val unitUsesByRes = HashMap<String, MutableMap<String, Int>>()
        for (unit in civ.units.getCivUnits()) {
            for ((resName, amt) in unit.getResourceRequirementsPerTurn()) {
                if (amt <= 0) continue
                val map = unitUsesByRes.getOrPut(resName) { LinkedHashMap() }
                map[unit.name] = (map[unit.name] ?: 0) + amt
            }
        }

        // Building consumption per resource
        val buildingUsesByRes = HashMap<String, MutableMap<String, Int>>()
        val wltkDemandingByRes = HashMap<String, MutableList<String>>()
        val wltkCelebratingByRes = HashMap<String, MutableList<String>>()
        val unimprovedByRes = HashMap<String, Int>()

        fun countUnimproved(city: City) {
            for (tile in city.getTiles()) {
                val res = tile.tileResource ?: continue
                if (res.resourceType == ResourceType.Bonus) continue
                if (civ.canSeeResource(res) && !tile.providesResources(civ)) {
                    unimprovedByRes[res.name] = (unimprovedByRes[res.name] ?: 0) + 1
                }
            }
        }

        for (city in civ.cities) {
            val freeBuildings = civ.civConstructions.getFreeBuildingNames(city)
            for (b in city.cityConstructions.getBuiltBuildings()) {
                if (b.name in freeBuildings) continue
                for ((resName, amt) in b.getResourceRequirementsPerTurn(city.state)) {
                    if (amt <= 0) continue
                    val map = buildingUsesByRes.getOrPut(resName) { LinkedHashMap() }
                    map[b.name] = (map[b.name] ?: 0) + amt
                }
            }
            if (city.demandedResource.isNotEmpty()) {
                if (city.isWeLoveTheKingDayActive()) {
                    wltkCelebratingByRes.getOrPut(city.demandedResource) { ArrayList() }.add(city.name)
                } else {
                    wltkDemandingByRes.getOrPut(city.demandedResource) { ArrayList() }.add(city.name)
                }
            }
            countUnimproved(city)
        }
        for (ally in civ.getKnownCivs().filter { it.isCityState && it.allyCiv == civ }) {
            for (city in ally.cities) countUnimproved(city)
        }

        // Known foreign resource holders (STRICT FOG OF WAR: only known alive civs/CS and their tradable/ally supplies)
        val knownMajorCivs = civ.getKnownCivs().filter { it.isMajorCiv && it.isAlive() }.toList()
        val knownCityStates = civ.getKnownCivs().filter { it.isCityState && it.isAlive() }.toList()

        val majorTradableByCiv = knownMajorCivs.associateWith { other ->
            other.getPerTurnResourcesWithOriginsForTrade()
                .filter { it.origin == Constants.tradable && it.amount > 0 }
                .associate { it.resource.name to it.amount }
        }
        val csSupplyByCiv = knownCityStates.associateWith { cs ->
            cs.cityStateFunctions.getCityStateResourcesForAlly()
                .filter { it.amount > 0 && !it.resource.hasUnique(UniqueType.CannotBeTraded, cs.state) }
                .associate { it.resource.name to it.amount }
        }

        val visibleResources = ruleset.tileResources.values
            .filter {
                (it.resourceType == ResourceType.Strategic || it.resourceType == ResourceType.Luxury) &&
                    !it.hasUnique(UniqueType.NotShownOnWorldScreen, civ.state) &&
                    !it.isCityWide &&
                    civ.canSeeResource(it)
            }
            .sortedWith(
                compareBy<TileResource> { it.resourceType }
                    .thenBy(collator) { it.name.tr(hideIcons = true) }
            )

        val knownOriginNames = setOf("Tiles", "Improvements", "Trade", Constants.cityStates, "Units", "Buildings")

        for (res in visibleResources) {
            val entries = detailed.filter { it.resource == res }
            val perTurnNet = entries.sumOf { it.amount }
            val stockpileAmt = if (res.isStockpiled) civ.resourceStockpiles[res.name] else 0
            val net = if (res.isStockpiled) stockpileAmt else perTurnNet
            val hasActivity = entries.isNotEmpty() || net != 0

            if (hasActivity) {
                val fromLand = entries
                    .filter { it.origin == "Tiles" || it.origin == "Improvements" || (it.origin == "Buildings" && it.amount > 0) }
                    .sumOf { it.amount }
                val otherOrigins = entries
                    .filter { it.origin !in knownOriginNames && it.amount != 0 }
                    .map { it.origin to it.amount }
                val isObsolete = res.getMatchingUniques(UniqueType.ObsoleteWith)
                    .any { civ.tech.isResearched(it.params[0]) }

                val owned = OwnedResource(
                    resource = res,
                    net = net,
                    isStockpiled = res.isStockpiled,
                    stockpileAmount = stockpileAmt,
                    perTurnNet = perTurnNet,
                    fromLand = fromLand,
                    imports = importsByRes[res.name]?.entries?.map { it.key to it.value }.orEmpty(),
                    exports = exportsByRes[res.name]?.entries?.map { it.key to it.value }.orEmpty(),
                    cityStateImports = csImportsByRes[res.name]?.entries?.map { it.key to it.value }.orEmpty(),
                    unitUses = unitUsesByRes[res.name]?.entries?.map { it.key to it.value }.orEmpty(),
                    buildingUses = buildingUsesByRes[res.name]?.entries?.map { it.key to it.value }.orEmpty(),
                    otherOrigins = otherOrigins,
                    unimprovedCount = unimprovedByRes[res.name] ?: 0,
                    wltkDemanding = wltkDemandingByRes[res.name].orEmpty(),
                    wltkCelebrating = wltkCelebratingByRes[res.name].orEmpty(),
                    isObsolete = isObsolete,
                )
                if (res.resourceType == ResourceType.Strategic) ownedStrategic.add(owned)
                else ownedLuxuries.add(owned)
            } else {
                // Resource we have 0 of — check which KNOWN civs or city-states have it
                val holders = ArrayList<Pair<Civilization, Int>>()
                for (other in knownMajorCivs) {
                    val amt = majorTradableByCiv[other]?.get(res.name) ?: 0
                    if (amt > 0) holders.add(other to amt)
                }
                for (cs in knownCityStates) {
                    val amt = csSupplyByCiv[cs]?.get(res.name) ?: 0
                    if (amt > 0) holders.add(cs to amt)
                }

                // Skip unreachable CityStateOnlyResource (e.g. Jewelry/Porcelain) unless a known CS actually has it
                if (holders.isEmpty() && res.hasUnique(UniqueType.CityStateOnlyResource)) continue

                val sortedHolders = holders.sortedWith(
                    compareBy<Pair<Civilization, Int>> { civ.isAtWarWith(it.first) }
                        .thenBy { it.first.isCityState }
                        .thenByDescending { it.second > 1 }
                        .thenByDescending { it.second }
                        .thenBy(collator) { it.first.civName.tr(hideIcons = true) }
                ).map { it.first }

                missing.add(
                    MissingResource(
                        resource = res,
                        bestOwner = sortedHolders.firstOrNull(),
                        allOwners = sortedHolders,
                        wltkDemanding = wltkDemandingByRes[res.name].orEmpty(),
                    )
                )
            }
        }

        // Order missing: WLTK demanded first, then known holders (major before CS), then unknowns by name
        missing.sortWith(
            compareByDescending<MissingResource> { it.wltkDemanding.isNotEmpty() }
                .thenBy { it.bestOwner == null }
                .thenBy { it.bestOwner?.isCityState ?: true }
                .thenBy { it.resource.resourceType != ResourceType.Luxury }
                .thenBy(collator) { it.resource.name.tr(hideIcons = true) }
        )
    }

    private fun populateRoot() {
        root.clearChildren()
        val isEarly = ownedStrategic.size + ownedLuxuries.size <= 3
        val content = if (isEarly) buildEarlyLayout() else buildLateLayout()
        root.add(Scroll(content)).grow().minSize(0f)
    }

    // ---- Early View (matches empire-resources.jpg) --------------------------

    private fun buildEarlyLayout(): Table = Table().apply {
        top().left()
        padTop(ctx.p(18f)).padBottom(ctx.p(16f))

        val allOwned = ownedStrategic + ownedLuxuries
        if (allOwned.isEmpty()) {
            add(buildEmptyWoodShelf(trClean("No strategic or luxury resources yet. Improve tiles in your territory, trade, or ally a city-state.")))
                .growX().minWidth(0f).padTop(ctx.p(44f)).row()
        } else {
            val slotW = 480f
            val plateW = 206f
            val items = allOwned.map { buildEarlyOwnedItem(it, slotW) }
            add(
                buildWoodShelf(
                    items = items,
                    plateNames = allOwned.map { it.resource.name },
                    slotWidthPts = slotW,
                    plateWidthPts = plateW,
                    leftPadPts = 44f,
                )
            ).growX().minWidth(0f).padTop(ctx.p(40f)).row()
        }

        val knownMissing = missing.filter { it.bestOwner != null }
        if (knownMissing.isNotEmpty()) {
            add(HudStyle.label(trClean("Others have these").uppercase(), 14.5f, HudStyle.woodQuiet, medium = true, translate = false))
                .left().padLeft(ctx.p(46f)).padTop(ctx.p(38f)).padBottom(ctx.p(20f)).row()
            val slotW = 480f
            val plateW = 158f
            val items = knownMissing.map { buildEarlyMissingItem(it, slotW) }
            add(
                buildWoodShelf(
                    items = items,
                    plateNames = knownMissing.map { it.resource.name },
                    slotWidthPts = slotW,
                    plateWidthPts = plateW,
                    leftPadPts = 44f,
                )
            ).growX().minWidth(0f).row()
        } else {
            val emptyMissing = if (ctx.civ.getKnownCivs().none()) {
                trClean("Meet other empires and city-states to see what resources they can trade.")
            } else {
                trClean("No known empire has other resources to trade yet.")
            }
            add(HudStyle.label(emptyMissing, 16f, HudStyle.woodQuiet, translate = false).apply { wrap = true })
                .left().growX().minWidth(0f).pad(ctx.p(42f), ctx.p(46f), 0f, ctx.p(46f)).row()
        }
    }

    private fun buildEarlyOwnedItem(item: OwnedResource, slotWidthPts: Float): Table {
        val reliefPts = 196f
        val isLux = item.resource.resourceType == ResourceType.Luxury
        val iconGroup = buildReliefWithBadge(item.resource.name, reliefPts, dimmed = false, badgeCiv = item.primaryPartner, badgePts = 52f)

        val primarySub = when {
            isLux && item.isObsolete -> trClean("Obsolete")
            isLux && item.net > 0 -> trFill("+[happiness] happiness", happinessPerLuxury.toString())
            isLux -> trClean("None left for you")
            item.isDeficit -> trClean("Units that need it are weaker")
            item.unitUses.isNotEmpty() || item.buildingUses.isNotEmpty() -> summarizeConsumers(item)
            else -> trClean("Nothing uses them yet")
        }

        val tradeNote = when {
            item.exports.isNotEmpty() -> {
                val (partner, amt) = item.exports.first()
                if (amt == 1) trFill("1 more goes to [nation]", partner.civName)
                else trFill("[amount] more go to [nation]", amt.toString(), partner.civName)
            }
            item.imports.isNotEmpty() -> {
                val (partner, amt) = item.imports.first()
                trFill("[amount] from [nation]", amt.toString(), partner.civName)
            }
            item.cityStateImports.isNotEmpty() -> {
                val (cs, amt) = item.cityStateImports.first()
                trFill("[amount] from [nation]", amt.toString(), cs.civName)
            }
            else -> null
        }

        val textCol = Table().apply {
            left()
            add(HudStyle.label(plainNumber(item.net), 72f, if (item.isDeficit) HudStyle.bad else HudStyle.woodText, medium = true, translate = false))
                .left().padBottom(ctx.p(6f)).row()
            add(HudStyle.label(primarySub, 18f, if (item.isDeficit) HudStyle.bad else HudStyle.woodText, translate = false).apply {
                wrap = true
            }).width(ctx.p(slotWidthPts - reliefPts - 34f)).left().row()
            if (tradeNote != null) {
                add(HudStyle.label(tradeNote, 16f, HudStyle.woodQuiet, translate = false).apply {
                    wrap = true
                }).width(ctx.p(slotWidthPts - reliefPts - 34f)).left().padTop(ctx.p(3f))
            }
        }

        return Table().apply {
            name = "empire-resource-${item.resource.name}"
            left().bottom()
            add(iconGroup).bottom().padRight(ctx.p(16f))
            add(textCol).left().center().growX().minWidth(0f)
            touchable = Touchable.enabled
            onActivation(UncivSound.Click) { onOwnedResourceClick(item) }
            onRightClick(UncivSound.Click) { ctx.overviewScreen.openCivilopedia(item.resource.makeLink()) }
            hoverCard(this, HoverSide.Right) { buildOwnedHoverCard(item) }
        }
    }

    private fun buildEarlyMissingItem(item: MissingResource, slotWidthPts: Float): Table {
        val reliefPts = 146f
        val owner = item.bestOwner!!
        val relief = Thing.reliefActor(Thing.Kind.Resource, item.resource.name, reliefPts, off = true).apply {
            if (this is Image) color = RELIEF_DIM_TINT
        }

        val subLine = when {
            item.wltkDemanding.isNotEmpty() -> trFill("Wanted by [city]", item.wltkDemanding.first())
            owner.isCityState -> trClean("Yours as its ally")
            item.resource.resourceType == ResourceType.Luxury ->
                trFill("+[happiness] happiness for you", happinessPerLuxury.toString())
            else -> trClean("Strategic resource")
        }

        val info = Table().apply {
            left()
            add(ownerBadge(owner, 52f)).size(ctx.p(52f)).padRight(ctx.p(14f))
            add(Table().apply {
                left()
                add(HudStyle.label(trFill("[nation] has it", owner.civName), 18f, HudStyle.woodText, translate = false).apply {
                    wrap = true
                }).width(ctx.p(slotWidthPts - reliefPts - 94f)).left().row()
                add(HudStyle.label(subLine, 15.5f, if (item.wltkDemanding.isNotEmpty()) HudStyle.gold else HudStyle.woodQuiet, translate = false).apply {
                    wrap = true
                }).width(ctx.p(slotWidthPts - reliefPts - 94f)).left().padTop(ctx.p(2f))
            }).left()
        }

        return Table().apply {
            name = "empire-resource-${item.resource.name}"
            left().bottom()
            add(relief).size(ctx.p(reliefPts)).bottom().padRight(ctx.p(16f))
            add(info).left().center().growX().minWidth(0f)
            touchable = Touchable.enabled
            onActivation(UncivSound.Paper) { openDiplomacyScreen(ctx, owner, wantTrade = true) }
            onRightClick(UncivSound.Click) { ctx.overviewScreen.openCivilopedia(item.resource.makeLink()) }
            hoverCard(this, HoverSide.Right) { buildMissingHoverCard(item) }
        }
    }

    // ---- Late View (matches empire-resources-late.jpg) ----------------------

    private fun buildLateLayout(): Table = Table().apply {
        top().left()
        padTop(ctx.p(10f)).padBottom(ctx.p(16f))

        // 1. Strategic shelf
        if (ownedStrategic.isNotEmpty()) {
            add(HudStyle.label(trClean("Strategic").uppercase(), 14.5f, HudStyle.woodQuiet, medium = true, translate = false))
                .left().padLeft(ctx.p(34f)).padBottom(ctx.p(6f)).row()
            val slotW = 246f
            val plateW = 128f
            val items = ownedStrategic.map { buildLateStrategicItem(it, slotW) }
            add(
                buildWoodShelf(
                    items = items,
                    plateNames = ownedStrategic.map { it.resource.name },
                    slotWidthPts = slotW,
                    plateWidthPts = plateW,
                    leftPadPts = 32f,
                )
            ).growX().minWidth(0f).padBottom(ctx.p(18f)).row()
        }

        // 2. Luxuries shelf
        if (ownedLuxuries.isNotEmpty()) {
            add(HudStyle.label(trClean("Luxuries").uppercase(), 14.5f, HudStyle.woodQuiet, medium = true, translate = false))
                .left().padLeft(ctx.p(34f)).padBottom(ctx.p(6f)).row()
            val compactLux = ownedLuxuries.size >= 9
            val reliefPts = if (compactLux) 96f else 114f
            val slotW = if (compactLux) 148f else 174f
            val plateW = if (compactLux) 132f else 148f
            val items = ownedLuxuries.map { buildLateLuxuryItem(it, reliefPts) }
            add(
                buildWoodShelf(
                    items = items,
                    plateNames = ownedLuxuries.map { it.resource.name },
                    slotWidthPts = slotW,
                    plateWidthPts = plateW,
                    leftPadPts = 32f,
                )
            ).growX().minWidth(0f).padBottom(ctx.p(24f)).row()
        }

        // 3. Missing row (no shelf — directly on walnut desk)
        if (missing.isNotEmpty()) {
            add(HudStyle.label(trClean("You have none of these").uppercase(), 14.5f, HudStyle.woodQuiet, medium = true, translate = false))
                .left().padLeft(ctx.p(34f)).padBottom(ctx.p(16f)).row()
            val rowTable = Table().apply {
                left().top()
                padLeft(ctx.p(32f)).padRight(ctx.p(32f))
                for (item in missing) {
                    add(buildLateMissingItem(item)).width(ctx.p(144f)).top().padRight(ctx.p(12f))
                }
            }
            add(Across(rowTable)).growX().minWidth(0f).height(ctx.p(154f)).row()
        }
    }

    private fun buildLateStrategicItem(item: OwnedResource, slotWidthPts: Float): Table {
        val reliefPts = 118f
        val iconGroup = buildReliefWithBadge(item.resource.name, reliefPts, dimmed = false, badgeCiv = item.primaryPartner, badgePts = 34f)
        val detail = when {
            item.isDeficit -> trClean("Units that need it are weaker")
            item.unitUses.isNotEmpty() || item.buildingUses.isNotEmpty() -> summarizeConsumers(item)
            item.exports.isNotEmpty() -> {
                val (partner, amt) = item.exports.first()
                trFill("[amount] to [nation]", amt.toString(), partner.civName)
            }
            else -> ""
        }
        val textCol = Table().apply {
            left()
            add(HudStyle.label(plainNumber(item.net), 46f, if (item.isDeficit) HudStyle.bad else HudStyle.woodText, medium = true, translate = false))
                .left().row()
            if (detail.isNotEmpty()) {
                add(HudStyle.label(detail, 14.5f, if (item.isDeficit) HudStyle.bad else HudStyle.woodQuiet, translate = false).apply {
                    wrap = true
                }).width(ctx.p(slotWidthPts - reliefPts - 24f)).left().padTop(ctx.p(2f))
            }
        }
        return Table().apply {
            name = "empire-resource-${item.resource.name}"
            left().bottom()
            add(iconGroup).bottom().padRight(ctx.p(10f))
            add(textCol).left().center().growX().minWidth(0f)
            touchable = Touchable.enabled
            onActivation(UncivSound.Click) { onOwnedResourceClick(item) }
            onRightClick(UncivSound.Click) { ctx.overviewScreen.openCivilopedia(item.resource.makeLink()) }
            hoverCard(this, HoverSide.Right) { buildOwnedHoverCard(item) }
        }
    }

    private fun buildLateLuxuryItem(item: OwnedResource, reliefPts: Float): Table {
        val iconGroup = buildReliefWithBadge(item.resource.name, reliefPts, dimmed = item.net <= 0, badgeCiv = item.primaryPartner, badgePts = 30f)
        val countColor = when {
            item.net < 0 -> HudStyle.bad
            item.net == 0 -> HudStyle.woodQuiet
            else -> HudStyle.woodText
        }
        return Table().apply {
            name = "empire-resource-${item.resource.name}"
            left().bottom()
            add(iconGroup).bottom().padRight(ctx.p(8f))
            add(HudStyle.label(plainNumber(item.net), 32f, countColor, medium = true, translate = false))
                .left().center().padRight(ctx.p(6f))
            touchable = Touchable.enabled
            onActivation(UncivSound.Click) { onOwnedResourceClick(item) }
            onRightClick(UncivSound.Click) { ctx.overviewScreen.openCivilopedia(item.resource.makeLink()) }
            hoverCard(this, HoverSide.Right) { buildOwnedHoverCard(item) }
        }
    }

    private fun buildLateMissingItem(item: MissingResource): Table {
        val reliefPts = 78f
        val iconGroup = buildReliefWithBadge(item.resource.name, reliefPts, dimmed = true, badgeCiv = item.bestOwner, badgePts = 34f)
        return Table().apply {
            name = "empire-resource-${item.resource.name}"
            top()
            add(iconGroup).center().row()
            add(HudStyle.label(trClean(item.resource.name), 15f, HudStyle.woodQuiet, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }).width(ctx.p(136f)).padTop(ctx.p(8f)).row()
            if (item.wltkDemanding.isNotEmpty()) {
                add(HudStyle.label(trClean("Wanted"), 14.5f, HudStyle.gold, translate = false))
                    .center().padTop(ctx.p(1f))
            }
            touchable = Touchable.enabled
            onActivation(UncivSound.Paper) {
                val owner = item.bestOwner
                if (owner != null) {
                    openDiplomacyScreen(ctx, owner, wantTrade = true)
                } else {
                    val notif = ctx.gameInfo.getExploredResourcesNotification(ctx.civ, item.resource)
                    if (notif != null) ctx.showOneTimeNotification(notif)
                    else ctx.overviewScreen.openCivilopedia(item.resource.makeLink())
                }
            }
            onRightClick(UncivSound.Click) { ctx.overviewScreen.openCivilopedia(item.resource.makeLink()) }
            hoverCard(this, HoverSide.Right) { buildMissingHoverCard(item) }
        }
    }

    // ---- Wood Shelf & Relief Helpers ----------------------------------------

    private fun buildReliefWithBadge(
        resourceName: String,
        sizePts: Float,
        dimmed: Boolean,
        badgeCiv: Civilization?,
        badgePts: Float,
    ): Group {
        val sidePx = ctx.p(sizePts)
        val extraPx = if (badgeCiv != null) ctx.p(8f) else 0f
        return Group().apply {
            isTransform = false
            setSize(sidePx + extraPx, sidePx + extraPx)
            val relief = Thing.reliefActor(Thing.Kind.Resource, resourceName, sizePts, off = dimmed).apply {
                if (dimmed && this is Image) color = RELIEF_DIM_TINT
                setBounds(0f, 0f, sidePx, sidePx)
                touchable = Touchable.disabled
            }
            addActor(relief)
            if (badgeCiv != null) {
                val badgePx = ctx.p(badgePts)
                val badge = ownerBadge(badgeCiv, badgePts).apply {
                    touchable = Touchable.disabled
                    setBounds(sidePx + extraPx - badgePx, sidePx + extraPx - badgePx, badgePx, badgePx)
                }
                addActor(badge)
            }
        }
    }

    private fun buildWoodShelf(
        items: List<Actor>,
        plateNames: List<String>,
        slotWidthPts: Float,
        plateWidthPts: Float,
        leftPadPts: Float,
    ): Actor {
        val shelfTex = ctx.pictures["outside/shelf.png"]
        val shelfDrawable: Drawable = shelfTex?.let { TextureRegionDrawable(TextureRegion(it)) }
            ?: (materialPatch(Material.Walnut, "edge") ?: PanelShape.Panel.create())

        val slotPx = ctx.p(slotWidthPts)
        val padPx = ctx.p(leftPadPts)

        val shelfTable = Table().apply {
            left().bottom()
            // Row 1: standing reliefs + counts resting on shelf top
            val itemsRow = Table().apply {
                left().bottom()
                padLeft(padPx).padRight(padPx)
                for (actor in items) {
                    add(actor).width(slotPx).bottom().left()
                }
            }
            add(itemsRow).growX().left().bottom().row()

            // Row 2: wood plank spanning full width + aligned brass Nameplates on its front face
            val platesRow = Table().apply {
                align(Align.left)
                padLeft(padPx).padRight(padPx)
                for (resName in plateNames) {
                    val plate = Nameplate(resName).apply { touchable = Touchable.disabled }
                    val finalPlateW = fitNameplate(plate, ctx.p(min(plateWidthPts, slotWidthPts - 24f)), ctx.p(slotWidthPts - 16f))
                    val plateSlot = Table().apply {
                        align(Align.left)
                        add(plate).width(finalPlateW).height(ctx.p(32f)).left()
                    }
                    add(plateSlot).width(slotPx).left()
                }
            }
            val plankStack = Stack().apply {
                add(Image(shelfDrawable, Scaling.stretch).apply { touchable = Touchable.disabled })
                add(platesRow)
            }
            add(plankStack).growX().height(ctx.p(44f)).row()

            // Row 3: subtle drop shadow below shelf
            add(Image(ImageGetter.getWhiteDotDrawable()).apply {
                color = SHELF_SHADOW_TOP
                touchable = Touchable.disabled
            }).growX().height(ctx.p(4f)).row()
            add(Image(ImageGetter.getWhiteDotDrawable()).apply {
                color = SHELF_SHADOW_BOT
                touchable = Touchable.disabled
            }).growX().height(ctx.p(5f))
        }

        return Across(shelfTable)
    }

    private fun buildEmptyWoodShelf(message: String): Table {
        val shelfTex = ctx.pictures["outside/shelf.png"]
        val shelfDrawable: Drawable = shelfTex?.let { TextureRegionDrawable(TextureRegion(it)) }
            ?: (materialPatch(Material.Walnut, "edge") ?: PanelShape.Panel.create())
        return Table().apply {
            add(HudStyle.label(message, 18f, HudStyle.woodQuiet, translate = false).apply {
                wrap = true
                setAlignment(Align.center)
            }).growX().minWidth(0f).pad(ctx.p(28f), ctx.p(48f), ctx.p(28f), ctx.p(48f)).row()
            add(Image(shelfDrawable, Scaling.stretch)).growX().height(ctx.p(44f)).row()
            add(Image(ImageGetter.getWhiteDotDrawable()).apply { color = SHELF_SHADOW_TOP }).growX().height(ctx.p(4f)).row()
            add(Image(ImageGetter.getWhiteDotDrawable()).apply { color = SHELF_SHADOW_BOT }).growX().height(ctx.p(5f))
        }
    }

    private fun summarizeConsumers(item: OwnedResource): String {
        val all = (item.unitUses + item.buildingUses)
            .sortedByDescending { it.second }
            .take(2)
            .map { "${it.second} ${trClean(it.first)}" }
        return all.joinToString(", ")
    }

    private fun onOwnedResourceClick(item: OwnedResource) {
        val notif = ctx.gameInfo.getExploredResourcesNotification(ctx.civ, item.resource)
        if (notif != null) {
            ctx.showOneTimeNotification(notif)
            return
        }
        val partner = item.primaryPartner
        if (partner != null) {
            openDiplomacyScreen(ctx, partner, wantTrade = !partner.isCityState)
        } else {
            ctx.overviewScreen.openCivilopedia(item.resource.makeLink())
        }
    }

    private fun buildOwnedHoverCard(item: OwnedResource): HoverCard {
        val card = HoverCard(trPlain(item.resource.name))
        if (item.fromLand != 0 || (item.imports.isEmpty() && item.cityStateImports.isEmpty())) {
            card.fact(null, trPlain("From your land"), signedCount(item.fromLand))
        }
        for ((partner, amt) in item.imports) {
            card.fact(Nation(partner.nation, 20f), trFillPlain("From [nation]", partner.civName), "+$amt", HudStyle.good)
        }
        for ((cs, amt) in item.cityStateImports) {
            card.fact(ownerBadge(cs, 20f), trFillPlain("From [nation]", cs.civName), "+$amt", HudStyle.good)
        }
        for ((partner, amt) in item.exports) {
            card.fact(Nation(partner.nation, 20f), trFillPlain("To [nation]", partner.civName), "−$amt", HudStyle.woodQuiet)
        }
        for ((unitName, amt) in item.unitUses) {
            card.fact(null, trPlain(unitName), "−$amt", HudStyle.woodQuiet)
        }
        for ((buildingName, amt) in item.buildingUses) {
            card.fact(null, trPlain(buildingName), "−$amt", HudStyle.woodQuiet)
        }
        for ((origin, amt) in item.otherOrigins) {
            card.fact(null, trPlain(origin), signedCount(amt))
        }
        card.line()
        card.fact(
            null,
            trPlain(if (item.isStockpiled) "Stockpiled" else "Left"),
            plainNumber(item.net),
            if (item.isDeficit) HudStyle.bad else HudStyle.text
        )
        if (item.isStockpiled) {
            card.fact(null, trPlain("Per turn"), signedCount(item.perTurnNet))
        }
        if (item.unimprovedCount > 0) {
            card.fact(null, trPlain("Unimproved"), item.unimprovedCount.toString(), HudStyle.woodQuiet)
        }
        if (item.resource.resourceType == ResourceType.Luxury) {
            val luxLine = when {
                item.isObsolete -> trPlain("This luxury is obsolete.")
                item.net > 1 -> trFillPlain(
                    "+[happiness] happiness. You need only one: [surplus] to trade.",
                    happinessPerLuxury.toString(),
                    (item.net - 1).toString()
                )
                item.net == 1 -> trFillPlain("+[happiness] happiness. More of it brings nothing.", happinessPerLuxury.toString())
                else -> trPlain("You have none left for yourself.")
            }
            card.words(luxLine)
        }
        if (item.isDeficit && item.resource.resourceType == ResourceType.Strategic) {
            val malus = abs(BattleConstants.MISSING_RESOURCES_MALUS)
            card.words(trFillPlain("Units that need [resource] fight [percent]% weaker.", item.resource.name, malus.toString()), isBad = true)
        }
        if (item.wltkDemanding.isNotEmpty()) {
            val cities = item.wltkDemanding.take(3).joinToString(", ") { cleanGlyphs(it) }
            card.words(trFillPlain("Wanted for We Love The King Day: [cities]", cities))
        }
        if (item.wltkCelebrating.isNotEmpty()) {
            val cities = item.wltkCelebrating.take(3).joinToString(", ") { cleanGlyphs(it) }
            card.words(trFillPlain("We Love The King Day in: [cities]", cities))
        }
        return card
    }

    private fun buildMissingHoverCard(item: MissingResource): HoverCard {
        val card = HoverCard(trPlain(item.resource.name))
        if (item.allOwners.isEmpty()) {
            card.words(trPlain("You have not seen anybody who has it"))
        } else {
            for (owner in item.allOwners.take(5)) {
                val tag = if (owner.isCityState) trPlain("Ally bonus") else trPlain("Trade")
                card.thing(ownerBadge(owner, 20f), trPlain(owner.civName), tag)
            }
        }
        if (item.resource.resourceType == ResourceType.Luxury) {
            card.words(trFillPlain("+[happiness] happiness for you", happinessPerLuxury.toString()))
        }
        if (item.wltkDemanding.isNotEmpty()) {
            val cities = item.wltkDemanding.take(3).joinToString(", ") { cleanGlyphs(it) }
            card.words(trFillPlain("Wanted for We Love The King Day: [cities]", cities))
        }
        return card
    }
}

// ============================================================================
// 3. NEWS PAGE (prototype/screens/empire/news.js)
// ============================================================================

internal class NewsEmpirePage(private val ctx: EmpirePageContext) : EmpirePage {
    override val title = "News"
    override val desk = Material.Walnut

    private data class IndexedEntry(
        val globalIndex: Int,
        val notification: Notification,
        val text: String,
    )

    private data class TurnSection(
        val turn: Int,
        val yearText: String,
        val entries: List<IndexedEntry>,
        val continued: Boolean = false,
        val largeHero: Boolean = false,
        val totalInTurn: Int = entries.size,
    )

    private data class BookLeaf(
        val sections: List<TurnSection>,
        val emptyMessage: String? = null,
    )

    private val root = Table()
    private val leaves = ArrayList<BookLeaf>()
    private var spreadIndex = 0
    private val hoverRowDrawable by lazy { ImageGetter.getWhiteDotDrawable().tint(BOOK_HOVER) }

    override fun build(): Actor {
        collectLeaves()
        populateRoot()
        return root
    }

    override fun refresh() {
        collectLeaves()
        populateRoot()
    }

    private fun yearForTurn(turn: Int): String {
        val turnOffset = turn - ctx.gameInfo.turns
        return cleanLabelText(
            YearTextUtil.toYearText(
                ctx.gameInfo.getYear(turnOffset),
                ctx.civ.isLongCountDisplay()
            )
        )
    }

    private fun collectLeaves() {
        leaves.clear()

        val turnsData = ArrayList<Pair<Int, List<Notification>>>()
        val currentTurn = ctx.gameInfo.turns
        if (ctx.civ.notifications.isNotEmpty()) {
            turnsData.add(currentTurn to ctx.civ.notifications.toList())
        }
        for (logEntry in ctx.civ.notificationsLog.asReversed()) {
            if (logEntry.notifications.isEmpty()) continue
            if (logEntry.turn == currentTurn && turnsData.isNotEmpty()) continue
            turnsData.add(logEntry.turn to logEntry.notifications.toList())
        }

        if (turnsData.isEmpty()) {
            leaves.add(
                BookLeaf(
                    sections = listOf(TurnSection(currentTurn, yearForTurn(currentTurn), emptyList(), largeHero = true)),
                    emptyMessage = trClean("Quiet turn — no news yet.")
                )
            )
            leaves.add(
                BookLeaf(
                    sections = emptyList(),
                    emptyMessage = trClean("Earlier turns will be recorded here.")
                )
            )
            spreadIndex = 0
            return
        }

        // Convert to indexed entries with clean Jost-safe translated text
        var globalIdx = 0
        val indexedTurns = turnsData.map { (turn, list) ->
            val entries = list.map { notif ->
                val clean = trClean(notif.text).ifBlank { trClean(notif.category.name) }
                IndexedEntry(globalIdx++, notif, clean)
            }
            Triple(turn, yearForTurn(turn), entries)
        }

        // First turn (current turn, or latest logged turn if current is quiet)
        val (firstTurn, firstYear, firstEntries) = indexedTurns.first()
        val useHeroLeft = firstEntries.size <= 4 && firstEntries.all { it.text.length <= 135 }
        if (useHeroLeft) {
            leaves.add(BookLeaf(listOf(TurnSection(firstTurn, firstYear, firstEntries, largeHero = true))))
        } else {
            // Spill many current-turn entries (e.g. 40 notifications in --stress!) smoothly across leaves
            packTurnAcrossLeaves(firstTurn, firstYear, firstEntries)
        }

        // Earlier turns packed sequentially across right/subsequent leaves
        val earlierTurns = indexedTurns.drop(1)
        if (earlierTurns.isNotEmpty()) {
            var currentSections = ArrayList<TurnSection>()
            var usedBudget = 0f
            val leafBudget = 525f

            fun flushLeaf() {
                if (currentSections.isNotEmpty()) {
                    leaves.add(BookLeaf(currentSections))
                    currentSections = ArrayList()
                    usedBudget = 0f
                }
            }

            for ((turn, year, entries) in earlierTurns) {
                var offset = 0
                var continued = false
                while (offset < entries.size) {
                    val headerCost = 44f
                    val firstItemCost = estimateCompactHeight(entries[offset])
                    if (usedBudget > 0f && usedBudget + headerCost + firstItemCost > leafBudget) {
                        flushLeaf()
                    }
                    val chunk = ArrayList<IndexedEntry>()
                    var chunkCost = headerCost
                    while (offset < entries.size) {
                        val cost = estimateCompactHeight(entries[offset])
                        if (chunk.isNotEmpty() && usedBudget + chunkCost + cost > leafBudget) break
                        chunk.add(entries[offset])
                        chunkCost += cost
                        offset++
                    }
                    currentSections.add(TurnSection(turn, year, chunk, continued = continued, totalInTurn = entries.size))
                    usedBudget += chunkCost + 14f
                    continued = true
                    if (offset < entries.size) flushLeaf()
                }
            }
            flushLeaf()
        }

        if (leaves.size == 1) {
            leaves.add(BookLeaf(emptyList(), emptyMessage = trClean("No earlier turns yet.")))
        }

        val maxSpread = ((leaves.size - 1) / 2).coerceAtLeast(0)
        spreadIndex = spreadIndex.coerceIn(0, maxSpread)
    }

    private fun packTurnAcrossLeaves(turn: Int, year: String, entries: List<IndexedEntry>) {
        val leafBudget = 525f
        var offset = 0
        var continued = false
        while (offset < entries.size) {
            val headerCost = if (!continued) 56f else 46f
            var used = headerCost
            val chunk = ArrayList<IndexedEntry>()
            while (offset < entries.size) {
                val cost = estimateCompactHeight(entries[offset])
                if (chunk.isNotEmpty() && used + cost > leafBudget) break
                chunk.add(entries[offset])
                used += cost
                offset++
            }
            leaves.add(
                BookLeaf(
                    listOf(
                        TurnSection(
                            turn = turn,
                            yearText = year,
                            entries = chunk,
                            continued = continued,
                            largeHero = false,
                            totalInTurn = entries.size,
                        )
                    )
                )
            )
            continued = true
        }
    }

    private fun estimateCompactHeight(entry: IndexedEntry): Float {
        val lines = ceil((entry.text.length.coerceAtLeast(1)) / 46.0).toInt().coerceAtLeast(1)
        return 42f + (lines - 1) * 21f + 12f
    }

    private fun populateRoot() {
        root.clearChildren()
        root.pad(ctx.p(6f), ctx.p(20f), ctx.p(6f), ctx.p(20f))

        val totalPages = leaves.size
        val spreadCount = ceil(totalPages / 2.0).toInt().coerceAtLeast(1)
        val clampedSpread = spreadIndex.coerceIn(0, spreadCount - 1)
        spreadIndex = clampedSpread

        val leftLeafIdx = clampedSpread * 2
        val rightLeafIdx = clampedSpread * 2 + 1
        val leftLeaf = leaves.getOrNull(leftLeafIdx)
        val rightLeaf = leaves.getOrNull(rightLeafIdx)

        val hasPrev = clampedSpread > 0
        val hasNext = rightLeafIdx + 1 < totalPages

        val paperTex = ctx.pictures["empire/paper.png"]
        // Trim the inner deckled edge along the center spine so the two leaves meet seamlessly in the gutter.
        val leftPaper: Drawable = paperTex?.let {
            TextureRegionDrawable(TextureRegion(it, 0, 0, (it.width * 0.965f).toInt(), it.height))
        } ?: PanelShape.Paper.create()
        val rightPaper: Drawable = paperTex?.let {
            TextureRegionDrawable(TextureRegion(it, 0, 0, (it.width * 0.965f).toInt(), it.height).apply { flip(true, false) })
        } ?: PanelShape.Paper.create()

        val bookCover = Table().apply {
            background = materialPatch(Material.RedLeather, "edge")
                ?: materialSurface(Material.RedLeather, 380f, 308f)
                ?: PanelShape.Panel.create()
            pad(ctx.p(13f))
            add(buildLeafActor(leftLeaf, leftPaper, isLeft = true, pageNumber = leftLeafIdx + 1, totalPages = totalPages, showNav = hasPrev))
                .grow().uniformX().minSize(0f)
            add(buildLeafActor(rightLeaf, rightPaper, isLeft = false, pageNumber = if (rightLeaf != null) rightLeafIdx + 1 else null, totalPages = totalPages, showNav = hasNext))
                .grow().uniformX().minSize(0f)
        }

        // Subtle outer drop shadow under the leather cover
        val bookFrame = Stack().apply {
            add(Table().apply {
                pad(ctx.p(8f), ctx.p(4f), 0f, 0f)
                add(Image(ImageGetter.getWhiteDotDrawable()).apply {
                    color = Color.valueOf("#00000078")
                    touchable = Touchable.disabled
                }).grow()
            })
            add(Table().apply {
                pad(0f, 0f, ctx.p(6f), ctx.p(4f))
                add(bookCover).grow().minSize(0f)
            })
        }

        root.add(bookFrame).grow().minSize(0f)
    }

    private fun buildLeafActor(
        leaf: BookLeaf?,
        paperDrawable: Drawable,
        isLeft: Boolean,
        pageNumber: Int?,
        totalPages: Int,
        showNav: Boolean,
    ): Stack = Stack().apply {
        add(Image(paperDrawable, Scaling.stretch).apply { touchable = Touchable.disabled })
        add(SpineShadowActor(onRightEdge = isLeft))

        val outerPad = ctx.p(44f)
        val spinePad = ctx.p(54f)
        val leftPad = if (isLeft) outerPad else spinePad
        val rightPad = if (isLeft) spinePad else outerPad

        val bodyContent = Table().apply {
            top().left()
            if (leaf == null) {
                add().grow()
            } else {
                for ((idx, section) in leaf.sections.withIndex()) {
                    add(buildTurnSection(section)).growX().minWidth(0f).left()
                        .padTop(if (idx > 0) ctx.p(14f) else 0f).row()
                }
                if (leaf.emptyMessage != null) {
                    add(HudStyle.label(leaf.emptyMessage, 18f, BOOK_QUIET, translate = false).apply {
                        wrap = true
                    }).growX().minWidth(0f).left().padTop(ctx.p(28f)).row()
                }
            }
        }

        val bodyScroll = com.unciv.ui.components.widgets.AutoScrollPane(bodyContent, ScrollPane.ScrollPaneStyle()).apply {
            setScrollingDisabled(true, false)
            setOverscroll(false, false)
            setFadeScrollBars(true)
        }

        val footer = Table().apply {
            left()
            if (isLeft) {
                if (showNav) {
                    val prev = buildCornerLink("◀ ${trClean("Later")}", "empire-news-prev") {
                        spreadIndex = (spreadIndex - 1).coerceAtLeast(0)
                        populateRoot()
                    }
                    add(prev).left()
                }
                add().growX()
                if (totalPages > 2 && pageNumber != null) {
                    add(HudStyle.label(
                        trFill("Page [page] of [total]", pageNumber.toString(), totalPages.toString()),
                        14.5f, BOOK_QUIET, translate = false
                    )).right()
                }
            } else {
                if (totalPages > 2 && pageNumber != null) {
                    add(HudStyle.label(
                        trFill("Page [page] of [total]", pageNumber.toString(), totalPages.toString()),
                        14.5f, BOOK_QUIET, translate = false
                    )).left()
                }
                add().growX()
                if (showNav) {
                    val next = buildCornerLink("${trClean("Earlier")} ▶", "empire-news-next") {
                        spreadIndex++
                        populateRoot()
                    }
                    add(next).right()
                }
            }
        }

        val leafLayout = Table().apply {
            top().left()
            pad(ctx.p(34f), leftPad, ctx.p(20f), rightPad)
            add(bodyScroll).grow().minSize(0f).row()
            add(footer).growX().height(ctx.p(28f)).padTop(ctx.p(6f))
        }
        add(leafLayout)
    }

    private fun buildCornerLink(text: String, widgetName: String, action: () -> Unit): Table = Table().apply {
        name = widgetName
        val label = HudStyle.label(text, 17f, BOOK_CORNER, medium = true, translate = false)
        add(label).pad(ctx.p(2f), ctx.p(6f), ctx.p(2f), ctx.p(6f))
        touchable = Touchable.enabled
        addListener(object : InputListener() {
            override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                if (pointer == -1) label.color = BOOK_INK
            }
            override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                if (pointer == -1 && (toActor == null || !toActor.isDescendantOf(this@apply))) {
                    label.color = BOOK_CORNER
                }
            }
        })
        onActivation(UncivSound.Paper) { action() }
    }

    private fun buildTurnSection(section: TurnSection): Table = Table().apply {
        top().left()
        val isHero = section.largeHero
        val turnTitle = if (section.continued) {
            trFill("Turn [turn] (continued)", section.turn.toString())
        } else {
            trFill("Turn [turn]", section.turn.toString())
        }

        val headerRow = Table().apply {
            left().bottom()
            add(HudStyle.label(turnTitle, if (isHero) 34f else if (!section.continued && section.totalInTurn > 4) 24f else 19f, BOOK_INK, medium = true, translate = false))
                .left().bottom().padRight(ctx.p(12f))
            add(HudStyle.label(section.yearText, if (isHero) 19f else 15.5f, BOOK_QUIET, translate = false))
                .left().bottom().padBottom(ctx.p(if (isHero) 4f else 1f))
            if (!section.continued && section.totalInTurn > 4) {
                add().growX()
                add(HudStyle.label(
                    trFill("[count] entries", section.totalInTurn.toString()),
                    14.5f, BOOK_QUIET, translate = false
                )).right().bottom().padBottom(ctx.p(1f))
            }
        }
        add(headerRow).growX().left().padBottom(ctx.p(if (isHero) 10f else 5f)).row()
        add(Image(ImageGetter.getWhiteDotDrawable()).apply {
            color = BOOK_RULE
            touchable = Touchable.disabled
        }).growX().height(ctx.p(1.5f)).padBottom(ctx.p(if (isHero) 12f else 6f)).row()

        for (entry in section.entries) {
            add(buildEntryRow(entry, isHero)).growX().minWidth(0f).left()
                .padBottom(ctx.p(if (isHero) 10f else 4f)).row()
        }
    }

    private fun buildEntryRow(entry: IndexedEntry, largeHero: Boolean): Table {
        val iconPts = if (largeHero) 82f else 44f
        val textSize = if (largeHero) 21f else 16.5f
        val gapPts = if (largeHero) 22f else 14f
        val vPadPts = if (largeHero) 12f else 6f
        val clickable = entry.notification.actions.isNotEmpty()

        return Table().apply {
            name = "empire-news-item-${entry.globalIndex}"
            left()
            pad(ctx.p(vPadPts), ctx.p(8f), ctx.p(vPadPts), ctx.p(8f))
            add(buildNotificationSign(entry.notification, iconPts))
                .size(ctx.p(iconPts)).left().padRight(ctx.p(gapPts))

            val textCol = Table().apply {
                left()
                add(HudStyle.label(entry.text, textSize, BOOK_INK, medium = largeHero, translate = false).apply {
                    wrap = true
                    setAlignment(Align.left)
                }).growX().minWidth(0f).left().row()
                if (largeHero && entry.notification.category != Notification.NotificationCategory.General) {
                    add(HudStyle.label(trClean(entry.notification.category.name), 15.5f, BOOK_QUIET, translate = false))
                        .left().padTop(ctx.p(4f))
                }
            }
            add(textCol).growX().minWidth(0f).left()

            if (clickable) {
                touchable = Touchable.enabled
                attachRowHover(this, hoverRowDrawable)
                onActivation(UncivSound.Paper) { ctx.showOneTimeNotification(entry.notification) }
            }
        }
    }

    private fun buildNotificationSign(notification: Notification, sizePts: Float): Actor {
        val icons = notification.icons
        if (icons.isEmpty()) {
            return Thing.create(Thing.Kind.Other, "Cities", sizePts)
        }

        val ruleset = ctx.ruleset
        fun resolveNation(icon: String) = ruleset.nations[icon]
            ?: icon.removePrefix("NationIcons/").takeIf { icon.startsWith("NationIcons/") }?.let { ruleset.nations[it] }

        // If two icons are present and one is a nation while another is a subject (unit/building/tech/resource),
        // render the subject large and the nation as a small corner badge (like empire-news.jpg).
        var primaryIcon = icons.last()
        var badgeNation: com.unciv.models.ruleset.nation.Nation? = null
        if (icons.size >= 2) {
            val genericIcons = setOf(NotificationIcon.Diplomacy, NotificationIcon.Trade, NotificationIcon.War, "OtherIcons/Diplomacy")
            val nonNation = icons.lastOrNull { resolveNation(it) == null }
            val nationHit = icons.firstOrNull { resolveNation(it) != null }?.let(::resolveNation)
            if (nonNation != null && nationHit != null) {
                if (nonNation in genericIcons) {
                    // For diplomacy/trade notices, show the empire medallion large (like empire-news.jpg).
                    return Nation(nationHit, sizePts)
                }
                primaryIcon = nonNation
                badgeNation = nationHit
            }
        }

        val mainActor = buildSingleIcon(primaryIcon, sizePts)
        if (badgeNation == null) return mainActor

        val sidePx = ctx.p(sizePts)
        val badgePts = (sizePts * 0.44f).coerceAtLeast(22f)
        val badgePx = ctx.p(badgePts)
        return Group().apply {
            isTransform = false
            touchable = Touchable.disabled
            setSize(sidePx, sidePx)
            mainActor.setBounds(0f, 0f, sidePx, sidePx)
            addActor(mainActor)
            val badge = Nation(badgeNation, badgePts).apply {
                touchable = Touchable.disabled
                setBounds(sidePx - badgePx + ctx.p(3f), -ctx.p(2f), badgePx, badgePx)
            }
            addActor(badge)
        }
    }

    private fun buildSingleIcon(icon: String, sizePts: Float): Actor {
        val ruleset = ctx.ruleset
        ruleset.nations[icon]?.let { return Nation(it, sizePts) }
        ruleset.technologies[icon]?.let { return Thing.create(Thing.Kind.Tech, icon, sizePts) }
        ruleset.units[icon]?.let { return Thing.create(Thing.Kind.Unit, icon, sizePts) }
        ruleset.buildings[icon]?.let { return Thing.create(Thing.Kind.Building, icon, sizePts) }
        ruleset.tileResources[icon]?.let { return Thing.create(Thing.Kind.Resource, icon, sizePts) }
        ruleset.unitPromotions[icon]?.let { return Thing.create(Thing.Kind.Promotion, icon, sizePts) }

        val slash = icon.indexOf('/')
        if (slash > 0) {
            val folder = icon.substring(0, slash)
            val item = icon.substring(slash + 1)
            when (folder) {
                "NationIcons" -> ruleset.nations[item]?.let { return Nation(it, sizePts) }
                "BuildingIcons" -> return Thing.create(Thing.Kind.Building, item, sizePts)
                "UnitIcons" -> return Thing.create(Thing.Kind.Unit, item, sizePts)
                "TechIcons" -> return Thing.create(Thing.Kind.Tech, item, sizePts)
                "ResourceIcons" -> return Thing.create(Thing.Kind.Resource, item, sizePts)
                "ImprovementIcons" -> return Thing.create(Thing.Kind.Improvement, item, sizePts)
                "PolicyIcons" -> return Thing.create(Thing.Kind.Policy, item, sizePts)
                "PolicyBranchIcons" -> return Thing.create(Thing.Kind.Branch, item, sizePts)
                "ReligionIcons" -> return Thing.create(Thing.Kind.Religion, item, sizePts)
                "CityStateIcons" -> return Thing.create(Thing.Kind.CityState, item, sizePts)
                "OtherIcons" -> {
                    InterfaceArt.icon("relief/other/$item")?.let { relief ->
                        return Image(relief, Scaling.fit).apply { setSize(ctx.p(sizePts), ctx.p(sizePts)) }
                    }
                    if (ImageGetter.imageExists(icon)) {
                        return buildRimmedFallbackIcon(icon, sizePts)
                    }
                }
                "StatIcons" -> {
                    val yieldGood = when (item) {
                        "Food" -> "goods/food"
                        "Production" -> "goods/production"
                        "Gold" -> "goods/gold"
                        "Science" -> "goods/science"
                        "Culture" -> "goods/culture"
                        "Faith" -> "goods/faith"
                        "Happiness" -> "goods/happiness"
                        else -> null
                    }
                    val drawable = yieldGood?.let { InterfaceArt.icon(it) }
                        ?: icon.takeIf { ImageGetter.imageExists(it) }?.let { ImageGetter.getDrawable(it) }
                    if (drawable != null) return Round(null, drawable, sizePts)
                }
            }
        }

        if (ImageGetter.imageExists(icon)) {
            return buildRimmedFallbackIcon(icon, sizePts)
        }
        return NotificationIcon.getImageForDarkBackground(icon, ruleset, ctx.p(sizePts))
    }

    private fun buildRimmedFallbackIcon(icon: String, sizePts: Float): Actor {
        val sidePx = ctx.p(sizePts)
        val inner = NotificationIcon.getImageForDarkBackground(icon, ctx.ruleset, sidePx * 0.90f).apply {
            touchable = Touchable.disabled
        }
        return Group().apply {
            isTransform = false
            touchable = Touchable.disabled
            setSize(sidePx, sidePx)
            val offset = (sidePx - inner.width) / 2f
            inner.setPosition(offset, (sidePx - inner.height) / 2f)
            addActor(inner)
            InterfaceArt.icon("pieces/rim")?.let { rim ->
                val margin = sidePx * 0.022f
                addActor(Image(rim).apply {
                    touchable = Touchable.disabled
                    setBounds(-margin, -margin, sidePx + margin * 2f, sidePx + margin * 2f)
                })
            }
        }
    }

    /** Draws the soft dark-sepia gutter crease along the center spine of the open book. */
    private class SpineShadowActor(private val onRightEdge: Boolean) : Actor() {
        private val dot = ImageGetter.getWhiteDotDrawable()
        private val tint = Color.valueOf("#3a210c")

        init {
            touchable = Touchable.disabled
        }

        override fun draw(batch: Batch, parentAlpha: Float) {
            val packed = batch.packedColor
            val span = (width * 0.16f).coerceAtMost(HudStyle.points(96f))
            val steps = 14
            val stepW = span / steps
            for (i in 0 until steps) {
                val t = 1f - i.toFloat() / steps
                val alpha = (t * t * t) * 0.56f * parentAlpha
                batch.setColor(tint.r, tint.g, tint.b, alpha)
                val sx = if (onRightEdge) x + width - (i + 1) * stepW else x + i * stepW
                dot.draw(batch, sx, y + HudStyle.points(4f), stepW + 0.5f, (height - HudStyle.points(8f)).coerceAtLeast(0f))
            }
            batch.packedColor = packed
        }
    }
}
