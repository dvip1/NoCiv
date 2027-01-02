@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.unciv.renderer3d.dev

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.ui.TextField
import com.unciv.UncivGame
import com.unciv.logic.GameInfo
import com.unciv.logic.GameStarter
import com.unciv.logic.VictoryData
import com.unciv.logic.civilization.AlertType
import com.unciv.logic.civilization.Civilization
import com.unciv.logic.civilization.LocationAction
import com.unciv.logic.civilization.Notification
import com.unciv.logic.civilization.NotificationCategory
import com.unciv.logic.civilization.NotificationIcon
import com.unciv.logic.civilization.PlayerType
import com.unciv.logic.civilization.PopupAlert
import com.unciv.logic.map.MapShape
import com.unciv.logic.map.MapSize
import com.unciv.logic.map.mapunit.MapUnit
import com.unciv.logic.map.tile.Tile
import com.unciv.logic.trade.Trade
import com.unciv.logic.trade.TradeOffer
import com.unciv.logic.trade.TradeOfferType
import com.unciv.logic.trade.TradeRequest
import com.unciv.models.Counter
import com.unciv.models.Religion
import com.unciv.models.SpyAction
import com.unciv.models.metadata.GameParameters
import com.unciv.models.metadata.GameSetupInfo
import com.unciv.models.metadata.Player
import com.unciv.models.ruleset.BeliefType
import com.unciv.models.translations.tr
import com.unciv.renderer3d.map.HexGeometry
import com.unciv.renderer3d.dev.GameHarness.capture
import com.unciv.renderer3d.dev.GameHarness.closePopups
import com.unciv.renderer3d.dev.GameHarness.load
import com.unciv.renderer3d.dev.GameHarness.map
import com.unciv.renderer3d.dev.GameHarness.onGL
import com.unciv.renderer3d.dev.GameHarness.settle
import com.unciv.renderer3d.dev.GameHarness.waitFor
import com.unciv.renderer3d.dev.GameHarness.world
import com.unciv.ui.components.widgets.ExpanderTab
import com.unciv.ui.popups.options.OptionsPopup
import com.unciv.ui.popups.options.OptionsPopupPages
import com.unciv.ui.crashhandling.CrashScreen
import com.unciv.ui.screens.LoadingScreen
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.cityscreen.CityScreen
import com.unciv.ui.screens.civilopediascreen.CivilopediaScreen
import com.unciv.ui.screens.civilopediascreen.CivilopediaSearchPopup
import com.unciv.ui.screens.diplomacyscreen.DiplomacyScreen
import com.unciv.ui.screens.espionage.EspionageScreen
import com.unciv.ui.screens.mainmenuscreen.MainMenuScreen
import com.unciv.ui.screens.modmanager.ModManagementScreen
import com.unciv.ui.screens.newgamescreen.NewGameScreen
import com.unciv.ui.screens.overviewscreen.EmpireOverviewCategories
import com.unciv.ui.screens.overviewscreen.EmpireOverviewScreen
import com.unciv.ui.screens.pickerscreens.DiplomaticVotePickerScreen
import com.unciv.ui.screens.pickerscreens.GreatPersonPickerScreen
import com.unciv.ui.screens.pickerscreens.PantheonPickerScreen
import com.unciv.ui.screens.pickerscreens.PolicyPickerScreen
import com.unciv.ui.screens.pickerscreens.ReligiousBeliefsPickerScreen
import com.unciv.ui.screens.pickerscreens.TechPickerScreen
import com.unciv.ui.screens.savescreens.LoadGameScreen
import com.unciv.ui.screens.savescreens.SaveGameScreen
import com.unciv.ui.screens.victoryscreen.VictoryScreen
import com.unciv.ui.screens.worldscreen.AlertPopup
import com.unciv.ui.screens.worldscreen.PlayerReadyScreen
import com.unciv.ui.screens.worldscreen.TradePopup
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.hud3d.CityHud
import com.unciv.ui.screens.worldscreen.hud3d.HoverCard
import com.unciv.ui.screens.worldscreen.hud3d.GreatPeopleProgressScreen
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle.points
import com.unciv.ui.screens.worldscreen.mainmenu.WorldScreenMenuPopup
import com.unciv.ui.screens.worldscreen.status.NextTurnAction
import com.unciv.ui.screens.worldscreen.unit.actions.UiOnlyUnitActions
import com.unciv.view.PopupAlertView
import java.io.File

/** Prototype picture names backed by the actual game and a disposable fixture. */
internal class PrototypeLook(private val options: Map<String, String>) {
    private val game get() = UncivGame.Current
    private val civ get() = world.viewingCiv
    private val view get() = world.selectedGameView
    private val screen get() = game.screen!!
    private val capital get() = civ.getCapital()!!
    private val cityTile get() = capital.getCenterTile()
    private val routes = linkedMapOf<String, () -> Unit>()
    private val unavailable = linkedMapOf(
        "event-era" to "The game has no separate new-era popup",
        "event-ruins" to "The game reports ruins through notifications",
    )
    private var loaded = false

    companion object {
        fun play(names: String, options: Map<String, String>) = PrototypeLook(options).run(names)
    }

    private fun run(names: String) {
        registerRoutes()
        val requested = if (names == "true") routes.keys + unavailable.keys else names.split(',').map(String::trim).toSet()
        val unknown = requested - routes.keys - unavailable.keys
        require(unknown.isEmpty()) { "Unknown --look picture names: ${unknown.joinToString()}" }
        val missing = unavailable.filterKeys { it in requested }.map { (name, reason) -> "$name: $reason" }.toMutableList()
        for (note in missing) println("HARNESS look unavailable: $note")
        for ((name, takePicture) in routes) {
            if (name !in requested) continue
            try {
                takePicture()
            } catch (ex: Exception) {
                val failure = "$name: ${(ex.cause?.message ?: ex.message)?.lineSequence()?.first()}"
                missing.add(failure)
                GameHarness.check("look: $failure", false)
                ex.printStackTrace()
                if (onGL { screen is CrashScreen }) break
                if (loaded) restoreWorld()
            }
        }
        File(GameHarness.out, "look-missing.txt").writeText(missing.joinToString("\n", postfix = if (missing.isEmpty()) "" else "\n"))
    }

    private fun route(name: String, action: () -> Unit) {
        check(routes.put(name, action) == null) { "Duplicate picture name: $name" }
    }

    private fun registerRoutes() {
        route("title-first") { shot("title-first") }
        route("units") {
            load(makeGame())
            waitFor("first turn") { screen is WorldScreen }
            closePopups()
            settle("first turn")
            select(unit("Settler"))
            shot("units")
        }
        route("diplomacy-nobody") {
            if (game.screen !is WorldScreen) load(makeGame())
            closePopups()
            show("diplomacy-nobody") { DiplomacyScreen(view.civView) }
        }
        registerMap()
        registerCity()
        registerBooks()
        registerMenus()
        registerEmpire()
        registerDiplomacy()
        registerEvents()
        registerPointing()
        route("parts") {
            prepare()
            onGL { game.pushScreen { PartsGallery(civ) } }
            waitFor("parts gallery") { screen is PartsGallery || screen is CrashScreen }
            val gallery = onGL { screen as PartsGallery }
            shot("parts")
            clickText("Trade")
            check(onGL { gallery.activated == 1 }) { "The Trade key did not activate" }
            val blocked = onGL {
                stageActors().filterIsInstance<TextButton>().first { it.text.toString() == "Buy".tr() && it.isDisabled }
            }
            clickActor(blocked)
            check(onGL { gallery.activated == 1 }) { "The disabled Buy key activated" }
            clickAt(gallery.canvas, 52f, 523f)
            check(onGL { gallery.toggled }) { "The lever did not change" }
            clickAt(gallery.canvas, 330f, 522f)
            check(onGL { gallery.sliderPosition > 60f }) { "The slider did not change" }
            restoreWorld()
        }
        route("turn-wait") {
            prepare()
            onGL { world.nextTurn() }
            capture("turn-wait", numbered = false)
            waitFor("turn finished") { game.worldScreen?.isPlayersTurn == true }
        }
    }

    private fun makeGame(): GameInfo {
        val parameters = GameParameters().apply {
            players = arrayListOf(Player("America", PlayerType.Human))
            players.addAll(listOf("Japan", "Egypt", "Greece", "France").map { Player(it) })
            espionageEnabled = true
            numberOfCityStates = 4
        }
        return GameStarter.startNewGame(GameSetupInfo(parameters).apply {
            mapParameters.mapSize = MapSize(options["radius"]?.toInt() ?: if ("stress" in options) 22 else 15)
            mapParameters.shape = MapShape.hexagonal
            mapParameters.seed = options["seed"]?.toLong() ?: 7
        }).apply {
            gameParameters.victoryTypes.addAll(ruleset.selectableVictories().map { it.name })
        }
    }

    private fun prepare() {
        if (loaded) return
        val gameInfo = makeGame()
        val america = gameInfo.getCivilization("America")
        for (rival in gameInfo.civilizations.filter { it.isMajorCiv }) rival.statsHistory.recordRankingStats(rival)
        val settler = america.units.getCivUnits().first { it.name == "Settler" }
        val originalStart = settler.getTile()
        val start = originalStart.getTilesInDistance(5).filter { it.isLand && !it.isImpassible() }
            .maxBy { tile -> tile.getTilesInDistance(3).count { it.isLand && !it.isImpassible() } }
        gameInfo.turns = 29
        settler.destroy()
        val washington = america.addCity(start.position)
        for (tile in start.getTilesAtDistance(2).filter { it.isLand && !it.isImpassible() && it.getOwner() == null }.take(4))
            washington.expansion.takeOwnership(tile)
        washington.population.setPopulation(6)
        washington.cityConstructions.addToQueue("Monument")
        val newYorkTile = start.getTilesAtDistance(5)
            .filter { it.isLand && !it.isImpassible() && it.getOwner() == null }
            .maxBy { HexGeometry.centerY(it.position) }
        america.addCity(newYorkTile.position).population.setPopulation(3)
        for (tech in listOf("Pottery", "Animal Husbandry", "Archery", "Mining")) america.tech.addTechnology(tech, false)
        america.tech.techsToResearch.clear()
        america.tech.techsToResearch.add("Bronze Working")
        america.tech.addScience(america.tech.costOfTech("Bronze Working") / 2)
        america.addGold(300)
        washington.cityConstructions.addBuilding("Shrine")
        america.policies.addCulture(america.policies.getCultureNeededForNextPolicy())
        america.policies.adopt(gameInfo.ruleset.policies.getValue("Tradition"))
        america.policies.addCulture(america.policies.getCultureNeededForNextPolicy() / 2)

        val others = gameInfo.civilizations.filter { it !== america && !it.isBarbarian && !it.isSpectator }
        for (other in others) {
            val settler = other.units.getCivUnits().firstOrNull { it.name == "Settler" } ?: continue
            val tile = settler.getTile()
            settler.destroy()
            other.addCity(tile.position)
            if (other.isMajorCiv || other == others.firstOrNull { it.isCityState })
                america.diplomacyFunctions.makeCivilizationsMeet(other)
        }
        val egypt = gameInfo.getCivilization("Egypt")
        egypt.addGold(100)
        america.getDiplomacyManager(egypt)!!.signDeclarationOfFriendship()
        val greece = gameInfo.getCivilization("Greece")
        america.getDiplomacyManager(greece)!!.declareWar()
        val workerTile = start.getTilesAtDistance(4)
            .filter { it.isLand && !it.isImpassible() && it.civilianUnit == null }
            .minBy { HexGeometry.centerY(it.position) + kotlin.math.abs(HexGeometry.centerX(it.position) - HexGeometry.centerX(start.position) - 1.5f) }
        america.units.placeUnitNearTile(workerTile.position, "Worker")
        america.units.placeUnitNearTile(newYorkTile.position, "Archer")!!.promotions.XP = 40
        val warrior = america.units.getCivUnits().first { it.name == "Warrior" }
        val warriorTile = start.neighbors.filter { it.isLand && !it.isImpassible() && it.militaryUnit == null }
            .minBy { HexGeometry.centerX(it.position) + HexGeometry.centerY(it.position) }
        warrior.removeFromTile()
        warrior.putInTile(warriorTile)
        val enemyTile = warrior.getTile().neighbors.filter { it.isLand && !it.isImpassible() && it.militaryUnit == null && !it.isCityCenter() }
            .minBy { HexGeometry.centerX(it.position) }
        greece.units.placeUnitNearTile(enemyTile.position, "Archer")
        val borderTile = start.getTilesAtDistance(2).filter { it.isLand && !it.isImpassible() && it.militaryUnit == null }
            .maxBy { HexGeometry.centerX(it.position) }
        greece.units.placeUnitNearTile(borderTile.position, "Archer")
        for (tile in start.getTilesInDistance(5)) tile.setExplored(america, true)
        america.cache.updateViewableTiles()
        america.popupAlerts.clear()
        america.notifications.clear()
        washington.cityStats.update()
        if ("stress" in options) addStress(america)
        load(gameInfo)
        waitFor("prototype world") { screen is WorldScreen }
        loaded = true
        closePopups()
        frameMap()
        settle("prototype world")
    }

    private fun frameMap() = onGL {
        val workerTile = unit("Worker").getTile()
        map.setCenterPosition(workerTile.position, immediately = true, selectUnit = false)
        map.projection3D?.let { projection ->
            map.zoom(2.15f)
            val x = HexGeometry.centerX(workerTile.position) * .55f + HexGeometry.centerX(cityTile.position) * .45f
            val y = HexGeometry.centerY(workerTile.position) * .55f + HexGeometry.centerY(cityTile.position) * .45f
            val scroll = projection.getScrollPosition(Vector2(x, y))
            map.scrollTo(scroll.x, scroll.y, immediately = true)
        }
        world.bottomUnitTable.selectUnit()
        val inspected = workerTile.neighbors.filter { it.isLand && it.isExplored(civ) }.maxByOrNull { it.terrainFeatures.size } ?: workerTile
        map.selectedTile = view.getTile(inspected)
        world.shouldUpdate = true
    }

    private fun addStress(america: Civilization) {
        val tiles = america.gameInfo.tileMap.values.filter { it.isLand && !it.isImpassible() }
        while (america.cities.size < 15) {
            val tile = tiles.first { candidate ->
                candidate.getOwner() == null && america.gameInfo.getCities().none { it.getCenterTile().aerialDistanceTo(candidate) < 4 }
            }
            america.addCity(tile.position)
        }
        america.getCapital()!!.name = "The Long-Named Settlement Beyond the Northern Mountains"
        repeat(40) { index ->
            val city = america.cities[index % america.cities.size]
            america.addNotification("[${city.name}] has grown to [${city.population.population}]",
                LocationAction(city.location), NotificationCategory.Cities, NotificationIcon.City)
        }
    }

    private fun unit(name: String): MapUnit = civ.units.getCivUnits().first { it.name == name }
    private fun enemyNearWarrior(): Tile = unit("Warrior").getTile().neighbors.first { it.militaryUnit?.civ?.civName == "Greece" }

    private fun select(unit: MapUnit, append: Boolean = false) = onGL {
        if (!append) map.setCenterPosition(unit.getTile().position, immediately = true, selectUnit = false)
        world.bottomUnitTable.selectUnit(view.getMapUnitView(unit), append)
        world.shouldUpdate = true
    }

    private fun shot(name: String) {
        Thread.sleep(120)
        capture(name, numbered = false)
        println("HARNESS look $name")
    }

    private fun restoreWorld() {
        onGL {
            if (screen !== world) game.popScreen()
            world.closeContextualDrawer()
        }
        waitFor("prototype world") { screen === world }
        closePopups()
    }

    private fun show(name: String, checkControls: () -> Unit = {}, newScreen: () -> BaseScreen) {
        val previous = onGL {
            val previous = screen
            game.pushScreen(getScreen = newScreen)
            previous
        }
        waitFor("screen for $name", 15) { screen !== previous }
        check(onGL { screen !is CrashScreen }) { "The screen for $name failed to open" }
        val opened = onGL { screen }
        try {
            shot(name)
            checkControls()
        } finally {
            onGL { if (screen === opened) game.popScreen() }
            waitFor("previous screen") { screen === previous }
        }
    }

    private fun screenRoute(name: String, newScreen: () -> BaseScreen) = route(name) {
        prepare()
        show(name, newScreen = newScreen)
    }

    private fun stageActors(): Sequence<Actor> {
        fun children(actor: Actor): Sequence<Actor> = sequence {
            if (!actor.isVisible) return@sequence
            yield(actor)
            if (actor is Group) for (child in actor.children) yieldAll(children(child))
        }
        return children(screen.stage.root)
    }

    private fun clickText(text: String) {
        clickActor(onGL { stageActors().first { it is TextButton && it.text.toString() == text.tr() } })
    }

    private fun clickNamed(name: String) {
        clickActor(onGL { stageActors().first { it.name == name } })
    }

    private fun firstNamed(prefix: String): Actor? =
        onGL { stageActors().firstOrNull { it.name?.startsWith(prefix) == true } }

    private fun clickVisible(actor: Actor) {
        onGL { actor.scrollIntoView() }
        clickActor(actor)
    }

    private fun clickActor(actor: Actor, x: Float = actor.width / 2, y: Float = actor.height / 2) {
        val target = onGL {
            actor.stage.stageToScreenCoordinates(actor.localToStageCoordinates(Vector2(x, y)))
        }
        GameHarness.click(target.x, target.y)
    }

    /** Rests the mouse on something. The card beside it has to stay small, whatever it says. */
    private fun pointAt(picture: String, name: String) {
        val at = onGL {
            val actor = stageActors().firstOrNull { it.name == name } ?: error("There is no $name to point at")
            actor.scrollIntoView()
            actor
        }.let { actor ->
            Thread.sleep(150)
            onGL { actor.stage.stageToScreenCoordinates(actor.localToStageCoordinates(Vector2(actor.width / 2, actor.height / 2))) }
        }
        onGL { Gdx.input.inputProcessor.mouseMoved(1, 1) }
        Thread.sleep(100)
        onGL { Gdx.input.inputProcessor.mouseMoved(at.x.toInt(), at.y.toInt()) }
        Thread.sleep(400)
        shot(picture)
        onGL {
            val cards = stageActors().filterIsInstance<HoverCard>().toList()
            GameHarness.check("$picture shows one card", cards.size == 1)
            val card: Actor = cards.firstOrNull() ?: return@onGL
            val corner = card.localToStageCoordinates(Vector2())
            val stage = card.stage
            GameHarness.check("$picture stays small and on the screen: ${card.width.toInt()} x ${card.height.toInt()} of ${stage.width.toInt()} x ${stage.height.toInt()}",
                card.width < stage.width / 3 && card.height < stage.height * .6f && corner.x >= 0f && corner.y >= 0f
                    && corner.x + card.width <= stage.width && corner.y + card.height <= stage.height)
        }
        onGL { Gdx.input.inputProcessor.mouseMoved(1, 1) }
    }

    private fun clickAt(actor: Actor, fromLeft: Float, fromTop: Float) =
        clickActor(actor, points(fromLeft), actor.height - points(fromTop))

    private fun addNews() {
        if ("stress" in options) return
        onGL {
            civ.notifications.clear()
            civ.addNotification("[${capital.name}] has grown to [${capital.population.population}]",
                LocationAction(cityTile.position), NotificationCategory.Cities, NotificationIcon.City)
            val enemy = enemyNearWarrior()
            check(enemy.isVisible(civ))
            civ.addNotification("An enemy [Archer] was spotted near [${capital.name}]",
                LocationAction(enemy.position), NotificationCategory.War, "UnitIcons/Archer")
            civ.addNotification("We have signed a Declaration of Friendship with [Egypt]!",
                NotificationCategory.Diplomacy, NotificationIcon.Diplomacy, "Egypt")
            world.shouldUpdate = true
        }
    }

    private fun registerMap() {
        route("map") {
            prepare()
            frameMap()
            addNews()
            shot("map")
        }
        route("map-unit") {
            prepare()
            select(unit("Worker"))
            shot("map-unit")
            if (onGL { world.usesPrototypeHud }) {
                clickNamed("unit-orders-more")
                check(onGL { stageActors().any { it.name == "unit-orders-more-board" } }) { "More orders board did not open" }
                onGL {
                    Gdx.input.inputProcessor.keyDown(com.badlogic.gdx.Input.Keys.ESCAPE)
                    Gdx.input.inputProcessor.keyUp(com.badlogic.gdx.Input.Keys.ESCAPE)
                }
                check(onGL { stageActors().none { it.name == "unit-orders-more-board" } }) { "Escape did not close More orders" }
            }
        }
        route("map-next") {
            prepare()
            frameMap()
            withEndTurn { shot("map-next") }
        }
        route("map-golden") {
            prepare()
            frameMap()
            onGL { civ.goldenAges.enterGoldenAge(); world.shouldUpdate = true }
            closePopups()
            try {
                withEndTurn { shot("map-golden") }
            } finally {
                onGL { civ.goldenAges.turnsLeftForCurrentGoldenAge = 0; world.shouldUpdate = true }
            }
        }
        route("map-options") {
            prepare()
            frameMap()
            addNews()
            val settings = game.settings
            onGL { settings.showTileYields = true; settings.showWorkedTiles = true; world.shouldUpdate = true }
            if (onGL { world.usesPrototypeHud }) clickNamed("map-options")
            shot("map-options")
            onGL {
                world.minimapWrapper.closeMapOptions()
                settings.showTileYields = false
                settings.showWorkedTiles = false
                world.shouldUpdate = true
            }
        }
        route("map-world") {
            prepare()
            if (onGL { world.usesPrototypeHud }) {
                clickNamed("map-world")
                check(onGL { stageActors().any { it.name == "world-map" } })
                shot("map-world")
                onGL { world.minimapWrapper.closeWorldMap() }
                return@route
            }
            val minimap = world.minimapWrapper
            val corner = onGL { world.stage.stageToScreenCoordinates(Vector2(minimap.x + minimap.width - 17, minimap.y + 17)) }
            GameHarness.click(corner.x, corner.y)
            shot("map-world")
            val expanded = onGL { world.stage.stageToScreenCoordinates(Vector2(minimap.x + minimap.width - 17, minimap.y + 17)) }
            GameHarness.click(expanded.x, expanded.y)
        }
        route("map-more") {
            prepare()
            frameMap()
            addNews()
            clickNamed("map-more")
            shot("map-more")
            clickNamed("map-more")
        }
        route("units-fortified") {
            prepare()
            val warrior = unit("Warrior")
            val before = onGL { warrior.action.also { warrior.action = "Fortify"; world.shouldUpdate = true } }
            select(warrior)
            shot("units-fortified")
            onGL { warrior.action = before; world.shouldUpdate = true }
        }
        route("units-move") {
            prepare()
            val worker = unit("Worker")
            select(worker)
            val destination = onGL { worker.getTile().neighbors.first { worker.movement.canMoveTo(it) } }
            GameHarness.click(destination)
            shot("units-move")
            onGL { map.removeUnitActionOverlay() }
        }
        route("units-attack") {
            prepare()
            select(unit("Warrior"))
            GameHarness.click(onGL { enemyNearWarrior() })
            check(onGL { world.battleTable.isVisible }) { "No battle forecast after selecting the enemy" }
            if (onGL { world.usesPrototypeHud }) {
                check(onGL { !world.bottomUnitTable.isVisible }) { "Unit panel should hide while battle forecast is open" }
            }
            shot("units-attack")
            if (onGL { world.usesPrototypeHud }) {
                onGL {
                    Gdx.input.inputProcessor.keyDown(com.badlogic.gdx.Input.Keys.ESCAPE)
                    Gdx.input.inputProcessor.keyUp(com.badlogic.gdx.Input.Keys.ESCAPE)
                }
                waitFor("battle closed") { !world.battleTable.isVisible }
                check(onGL { world.bottomUnitTable.isVisible }) { "Unit panel did not return after closing battle forecast" }
            }
        }
        route("units-build") {
            prepare()
            val worker = unit("Worker")
            val originalTile = onGL { worker.getTile() }
            val buildTile = onGL {
                fun ok(tile: Tile) = !tile.isCityCenter() && tile.isLand && !tile.isImpassible() &&
                    tile.civilianUnit == null && tile.militaryUnit == null
                capital.getTiles().firstOrNull { ok(it) && "Forest" in it.terrainFeatures }
                    ?: capital.getTiles().firstOrNull { ok(it) && it.terrainFeatures.isEmpty() }
                    ?: capital.getTiles().firstOrNull { ok(it) }
                    ?: originalTile
            }
            onGL {
                if (buildTile !== originalTile) {
                    worker.removeFromTile()
                    worker.putInTile(buildTile)
                }
            }
            try {
                select(worker)
                if (onGL { world.usesPrototypeHud }) {
                    clickNamed("unit-action-ConstructImprovement")
                    check(onGL { world.activeContextualDrawer != null }) { "Build drawer did not open" }
                    shot("units-build")
                    clickNamed("unit-action-ConstructImprovement")
                    check(onGL { world.activeContextualDrawer == null }) { "Build disc did not toggle drawer closed" }
                } else {
                    onGL { UiOnlyUnitActions.getUnitActions(world.bottomUnitTable.selectedUnit!!).first { it.title.startsWith("Construct improvement") }.action!!.invoke() }
                    shot("units-build")
                }
            } finally {
                onGL {
                    if (worker.getTile() !== originalTile) {
                        worker.removeFromTile()
                        worker.putInTile(originalTile)
                    }
                }
                restoreWorld()
            }
        }
        route("units-promote") {
            prepare()
            select(unit("Archer"))
            if (onGL { world.usesPrototypeHud }) {
                clickNamed("unit-action-Promote")
                check(onGL { world.activeContextualDrawer != null }) { "Promotion drawer did not open" }
                val confirmBefore = onGL { stageActors().filterIsInstance<TextButton>().first { it.name == "promotion-confirm" } }
                check(onGL { confirmBefore.isDisabled }) { "Promote button should start disabled before choosing a promotion" }
                shot("units-promote")
                val row = onGL { stageActors().first { it.name?.startsWith("promotion-row-") == true } }
                clickActor(row)
                val confirmAfter = onGL { stageActors().filterIsInstance<TextButton>().first { it.name == "promotion-confirm" } }
                check(onGL { !confirmAfter.isDisabled }) { "Promote button did not enable after selecting a promotion" }
                onGL {
                    Gdx.input.inputProcessor.keyDown(com.badlogic.gdx.Input.Keys.ESCAPE)
                    Gdx.input.inputProcessor.keyUp(com.badlogic.gdx.Input.Keys.ESCAPE)
                }
                check(onGL { world.activeContextualDrawer == null }) { "Escape did not close Promotion drawer" }
            } else {
                onGL { UiOnlyUnitActions.getUnitActions(world.bottomUnitTable.selectedUnit!!).first { it.title.startsWith("Promote") }.action!!.invoke() }
                shot("units-promote")
            }
            restoreWorld()
        }
        route("units-group") {
            prepare()
            select(unit("Warrior"))
            select(unit("Archer"), append = true)
            select(unit("Worker"), append = true)
            shot("units-group")
            if (onGL { world.usesPrototypeHud }) {
                clickNamed("group-unit-Archer")
                check(onGL { world.bottomUnitTable.selectedUnits.size == 1 && world.bottomUnitTable.selectedUnit?.name == "Archer" }) {
                    "Clicking a unit in GroupPanel did not select only that unit"
                }
            }
            onGL { world.bottomUnitTable.selectUnit(); world.shouldUpdate = true }
        }
        route("turn") {
            prepare()
            addNews()
            if (onGL { world.usesPrototypeHud }) {
                clickNamed("map-all-news")
                check(onGL { stageActors().any { it.name == "turn-news-board" && it.isVisible } }) {
                    "Clicking folded news button did not expand TurnNews walnut board"
                }
                shot("turn")
                clickNamed("news-fold")
                check(onGL { stageActors().none { it.name == "turn-news-board" && it.isVisible } }) {
                    "Clicking fold toggle did not collapse TurnNews walnut board"
                }
            } else {
                shot("turn")
            }
        }
    }

    private fun withEndTurn(action: () -> Unit) {
        val idleCities = onGL { civ.cities.filter { it.cityConstructions.currentConstructionName().isEmpty() } }
        val settings = game.settings
        val checkUnits = settings.checkForDueUnits
        onGL {
            for (city in idleCities) city.cityConstructions.addToQueue("Worker")
            settings.checkForDueUnits = false
            world.bottomUnitTable.selectUnit()
            world.shouldUpdate = true
        }
        try {
            check(onGL { NextTurnAction.getPrimaryAction(world) == NextTurnAction.NextTurn }) { "A decision is still pending" }
            action()
        } finally {
            onGL {
                for (city in idleCities) city.cityConstructions.removeAll()
                settings.checkForDueUnits = checkUnits
                world.shouldUpdate = true
            }
        }
    }

    private fun registerCity() {
        screenRoute("city") { CityScreen(view.getCityView(capital)) }
        route("city-newyork") {
            prepare()
            val ny = civ.cities[1]
            onGL { map.setCenterPosition(ny.location, immediately = true, selectUnit = false) }
            show("city-newyork") { CityScreen(view.getCityView(ny)) }
        }
        route("city-buy") {
            prepare()
            val previous = onGL { screen.also { game.pushScreen { CityScreen(view.getCityView(capital), civ.gameInfo.ruleset.buildings.getValue("Monument")) } } }
            waitFor("city-buy", 15) { screen is CityScreen || screen is CrashScreen }
            try {
                if (onGL { (screen as? CityScreen)?.usesPrototypeHud == true }) clickNamed("city-toggle-buy")
                shot("city-buy")
            } finally {
                onGL { game.popScreen() }
                waitFor("previous screen") { screen === previous }
            }
        }
        route("city-land") {
            prepare()
            onGL { map.setCenterPosition(cityTile.position, immediately = true, selectUnit = false) }
            val city = view.getCityView(capital)
            val tile = cityTile.getTilesAtDistance(2).map { view.getTile(it) }.first { city.canBuyTile(it) }
            show("city-land") { CityScreen(city, initSelectedTile = tile) }
        }
        route("city-queue") {
            prepare()
            onGL { for (item in listOf("Worker", "Granary", "Shrine", "Warrior")) capital.cityConstructions.addToQueue(item) }
            val previous = onGL { screen.also { game.pushScreen { CityScreen(view.getCityView(capital)) } } }
            waitFor("city-queue", 15) { screen is CityScreen || screen is CrashScreen }
            try {
                if (onGL { (screen as? CityScreen)?.usesPrototypeHud == true }) clickNamed("city-queue-toggle")
                shot("city-queue")
            } finally {
                onGL { game.popScreen() }
                waitFor("previous screen") { screen === previous }
                onGL { capital.cityConstructions.removeAll(); capital.cityConstructions.addToQueue("Monument") }
            }
        }
        route("city-tile") {
            prepare()
            onGL { for (item in listOf("Worker", "Granary")) capital.cityConstructions.addToQueue(item) }
            val previous = onGL { screen.also { game.pushScreen { CityScreen(view.getCityView(capital)) } } }
            waitFor("city-tile", 15) { screen is CityScreen || screen is CrashScreen }
            try {
                val hud = onGL { (screen as? CityScreen)?.prototypeHud } ?: return@route
                val tile = onGL { capital.workedTiles.first() }
                onGL { hud.onTileClicked(view.getTile(civ.gameInfo.tileMap[tile])) }
                shot("city-tile")
                clickNamed("city-tile-lock")
                check(onGL { tile in capital.lockedTiles }) { "The citizen wasn't locked" }
                fun press(key: Int) { onGL { Gdx.input.inputProcessor.keyDown(key); Gdx.input.inputProcessor.keyUp(key) }; Thread.sleep(200) }
                press(Input.Keys.C)
                check(onGL { hud.mode == CityHud.Mode.Specialists }) { "The key for the citizens did nothing" }
                press(Input.Keys.B)
                check(onGL { hud.mode == CityHud.Mode.Buy }) { "The key for buying did nothing" }
                press(Input.Keys.B)
                val first = onGL { capital.cityConstructions.constructionQueue.first() }
                clickNamed("city-remove-current")
                check(onGL { capital.cityConstructions.constructionQueue.first() != first }) { "$first wasn't removed" }
            } finally {
                onGL { game.popScreen() }
                waitFor("previous screen") { screen === previous }
                onGL { capital.lockedTiles.clear(); capital.cityConstructions.removeAll(); capital.cityConstructions.addToQueue("Monument") }
            }
        }
        route("city-specialists") {
            prepare()
            onGL {
                for (b in listOf("University", "Market", "Workshop")) capital.cityConstructions.addBuilding(b)
                capital.population.specialistAllocations.add("Scientist", 1)
                capital.cityStats.update()
            }
            val previous = onGL {
                screen.also {
                    game.pushScreen {
                        CityScreen(view.getCityView(capital)).also {
                            it.stage.actors.filterIsInstance<Group>().forEach { group -> openSpecialists(group) }
                        }
                    }
                }
            }
            waitFor("city-specialists", 15) { screen is CityScreen || screen is CrashScreen }
            try {
                if (onGL { (screen as? CityScreen)?.usesPrototypeHud == true }) {
                    clickNamed("city-mode-specialists")
                    shot("city-specialists")
                    clickNamed("city-standing-University")
                    check(onGL { stageActors().any { it.name == "city-one-building" } }) { "Building detail board did not open" }
                    clickNamed("city-focus-science")
                } else {
                    shot("city-specialists")
                }
            } finally {
                onGL { game.popScreen() }
                waitFor("previous screen") { screen === previous }
            }
        }
    }

    /** What appears beside the mouse */
    private fun registerPointing() {
        fun onScreen(name: String, newScreen: () -> BaseScreen, action: () -> Unit) = route(name) {
            prepare()
            val previous = onGL { screen.also { game.pushScreen(getScreen = newScreen) } }
            waitFor(name, 15) { screen !== previous }
            Thread.sleep(200)
            try {
                action()
            } finally {
                onGL { game.popScreen() }
                waitFor("previous screen") { screen === previous }
            }
        }
        route("point-map") {
            prepare()
            for (name in listOf("strip-Gold", "strip-Happiness", "golden-age")) pointAt("point-$name", name)
            select(unit("Warrior"))
            Thread.sleep(200)
            pointAt("point-unit", "unit-portrait")
        }
        onScreen("point-city", { CityScreen(view.getCityView(capital)) }) {
            for (name in listOf("Scout", "Settler", "Archer", "Granary", "Temple of Artemis")) pointAt("point-city-$name", "city-choice-$name")
            pointAt("point-city-food", "city-yield-Food")
        }
        onScreen("point-research", { TechPickerScreen(civ) }) {
            for (name in listOf("Horseback Riding", "Philosophy", "Pottery", "Railroads", "Future Tech")) pointAt("point-research-$name", "tech-$name")
        }
        onScreen("point-policies", { PolicyPickerScreen(civ, true) }) {
            for (name in listOf("Legalism", "Aristocracy")) pointAt("point-policies-$name", "policy-$name")
        }
    }

    private fun openSpecialists(actor: Actor) {
        if (actor is ExpanderTab && actor.title == "{Specialists}:") actor.isOpen = true
        if (actor is Group) for (child in actor.children) openSpecialists(child)
    }

    private fun registerBooks() {
        route("research") {
            prepare()
            val prevQueue = onGL { ArrayList(civ.tech.techsToResearch) }
            val previous = onGL { screen.also { game.pushScreen { TechPickerScreen(civ) } } }
            waitFor("research", 15) { screen is TechPickerScreen || screen is CrashScreen }
            try {
                shot("research")
                if (onGL { (screen as? TechPickerScreen)?.usesPrototypeHud == true }) {
                    clickNamed("tech-Writing")
                    check(onGL { civ.tech.currentTechnologyName() == "Writing" }) { "Clicking open tech did not select Writing" }
                }
            } finally {
                onGL {
                    civ.tech.techsToResearch = prevQueue
                    game.popScreen()
                }
                waitFor("previous screen") { screen === previous }
            }
        }
        screenRoute("research-path") { TechPickerScreen(civ, civ.gameInfo.ruleset.technologies.getValue("Education")) }
        screenRoute("policies") { PolicyPickerScreen(civ, true) }
        route("policies-ready") {
            prepare()
            val before = civ.policies.storedCulture
            onGL { civ.policies.addCulture(civ.policies.getCultureNeededForNextPolicy()) }
            val previous = onGL { screen.also { game.pushScreen { PolicyPickerScreen(civ, true) } } }
            waitFor("policies-ready", 15) { screen is PolicyPickerScreen || screen is CrashScreen }
            try {
                shot("policies-ready")
                if (onGL { (screen as? PolicyPickerScreen)?.usesPrototypeHud == true }) {
                    clickNamed("policy-Legalism")
                    val adoptBtn = onGL { stageActors().filterIsInstance<TextButton>().first { it.name == "policy-adopt" } }
                    check(onGL { !adoptBtn.isDisabled }) { "Adopt button did not enable after picking Legalism" }
                }
            } finally {
                onGL {
                    civ.policies.storedCulture = before
                    game.popScreen()
                }
                waitFor("previous screen") { screen === previous }
            }
        }
        route("policies-later") {
            prepare()
            researchTo("Renaissance era")
            val previous = onGL { screen.also { game.pushScreen { PolicyPickerScreen(civ, true) } } }
            waitFor("policies-later", 15) { screen is PolicyPickerScreen || screen is CrashScreen }
            try {
                shot("policies-later")
                if (onGL { (screen as? PolicyPickerScreen)?.usesPrototypeHud == true }) {
                    val quiet = onGL { stageActors().first { it.name?.startsWith("policy-quiet-") == true } }
                    clickActor(quiet)
                    check(onGL { stageActors().any { it.name?.startsWith("policy-overlay-") == true } }) {
                        "Clicking a quiet policy branch did not open its overlay board"
                    }
                    onGL {
                        Gdx.input.inputProcessor.keyDown(com.badlogic.gdx.Input.Keys.ESCAPE)
                        Gdx.input.inputProcessor.keyUp(com.badlogic.gdx.Input.Keys.ESCAPE)
                    }
                    check(onGL { stageActors().none { it.name?.startsWith("policy-overlay-") == true } }) {
                        "Escape did not close quiet branch overlay"
                    }
                }
            } finally {
                onGL { game.popScreen() }
                waitFor("previous screen") { screen === previous }
            }
        }
        for ((name, link) in listOf("civilopedia" to "Unit/Swordsman", "civilopedia-tech" to "Technology/Iron Working", "civilopedia-search" to "Unit/Horseman")) route(name) {
            prepare()
            onGL { world.openCivilopedia(link) }
            if (name == "civilopedia-search") {
                onGL { CivilopediaSearchPopup(screen as CivilopediaScreen) {}.open(force = true) }
                onGL { stageActors().filterIsInstance<TextField>().first().text = "horse" }
                clickText("Search!")
                waitFor("Civilopedia results") { stageActors().any { it is Label && "Horseman" in it.text.toString() } }
            }
            shot(name)
            restoreWorld()
        }
        screenRoute("mods") { ModManagementScreen() }
    }

    private fun researchTo(era: String) {
        for (tech in civ.gameInfo.ruleset.technologies.values) {
            if (tech.era() == era) {
                if (!civ.tech.isResearched(tech.name)) civ.tech.addTechnology(tech.name, false)
                break
            }
            if (!civ.tech.isResearched(tech.name)) civ.tech.addTechnology(tech.name, false)
        }
        civ.popupAlerts.clear()
    }

    private fun registerMenus() {
        route("menu") {
            prepare()
            onGL { WorldScreenMenuPopup(world).open(force = true) }
            shot("menu")
            closePopups()
        }
        for ((name, page) in mapOf(
            "options" to OptionsPopupPages.Display, "options-sound" to OptionsPopupPages.Sound,
            "options-game" to OptionsPopupPages.Gameplay, "options-keys" to OptionsPopupPages.Keys,
            "options-language" to OptionsPopupPages.Language
        )) route(name) {
            prepare()
            onGL { OptionsPopup(world, page).open(force = true) }
            shot(name)
            closePopups()
        }
        screenRoute("saves-empty") { LoadGameScreen() }
        route("saves") {
            prepare()
            val name = "New York founded"
            onGL { game.files.saveGame(world.gameInfo, name) }
            onGL { game.pushScreen { LoadGameScreen() } }
            waitFor("save list") { stageActors().any { it is TextButton && it.text.toString() == name } }
            clickText(name)
            shot("saves")
            restoreWorld()
        }
        screenRoute("saves-save") { SaveGameScreen(world.gameInfo) }
        screenRoute("title") { MainMenuScreen() }
        screenRoute("newgame") { NewGameScreen(GameSetupInfo(world.gameInfo)) }
        for ((picture, words) in listOf("newgame-world" to "Map Options", "newgame-rules" to "Game Options")) route(picture) {
            prepare()
            onGL { game.pushScreen { NewGameScreen(GameSetupInfo(world.gameInfo)) } }
            if (onGL { (screen as? NewGameScreen)?.usesPrototypeHud == true }) {
                clickNamed(if (picture == "newgame-world") "newgame-tab-world" else "newgame-tab-rules")
            } else {
                onGL {
                    val heading = stageActors().filterIsInstance<Label>().first { it.text.toString().equals(words.tr(), ignoreCase = true) }
                    heading.scrollIntoView()
                }
            }
            shot(picture)
            restoreWorld()
        }
        route("loading") {
            prepare()
            onGL { game.pushScreen { LoadingScreen(world) } }
            Thread.sleep(1200)
            shot("loading")
            restoreWorld()
        }
        screenRoute("loading-ready") { PlayerReadyScreen(world) }
    }

    private fun Actor.scrollIntoView() {
        val pane = generateSequence(parent) { it.parent }.filterIsInstance<ScrollPane>().firstOrNull() ?: return
        val position = localToAscendantCoordinates(pane.actor, Vector2())
        pane.scrollTo(position.x, position.y, width, height)
        pane.updateVisualScroll()
    }

    private fun seedReligion(founder: Civilization, sign: String, index: Int) {
        val holyCity = founder.cities.firstOrNull() ?: return
        val religion = Religion(sign, world.gameInfo, founder, world.gameInfo.turns)
        val beliefs = listOf(BeliefType.Pantheon, BeliefType.Founder, BeliefType.Follower).mapNotNull { type ->
            world.gameInfo.ruleset.beliefs.values.filter { it.type == type }.getOrNull(index)
        }
        religion.addBeliefs(beliefs)
        world.gameInfo.religions[sign] = religion
        founder.religionManager.religion = religion
        holyCity.religion.religionThisIsTheHolyCityOf = sign
        holyCity.religion.addPressure(sign, holyCity.population.population * 500)
        val tile = holyCity.getCenterTile()
        tile.setExplored(civ, true)
        civ.viewableTiles = civ.viewableTiles + tile
    }

    private fun registerEmpire() {
        for ((name, prefix, page) in listOf(Triple("victory", "victory-way-", 0), Triple("victory-late", "victory-lane-", 1))) route(name) {
            prepare()
            show(name, checkControls = {
                firstNamed(prefix)?.let { item ->
                    val other = onGL { stageActors().firstOrNull { it.name?.startsWith(prefix) == true && it != item } } ?: item
                    clickVisible(other)
                    clickNamed("victory-details")
                    check(onGL { stageActors().none { it.name == "victory-details" } })
                }
            }) { VictoryScreen(world, page) }
        }
        val empirePages = listOf(
            "cities" to EmpireOverviewCategories.Cities, "units" to EmpireOverviewCategories.Units,
            "statistics" to EmpireOverviewCategories.Stats, "politics" to EmpireOverviewCategories.Politics,
            "trades" to EmpireOverviewCategories.Trades, "wonders" to EmpireOverviewCategories.Wonders,
            "resources" to EmpireOverviewCategories.Resources, "news" to EmpireOverviewCategories.Notifications
        )
        for ((name, category) in empirePages) {
            route("empire-$name") {
                prepare()
                if (name == "news") {
                    addNews()
                    if ("stress" !in options) onGL {
                        if (civ.notificationsLog.isEmpty()) {
                            civ.notificationsLog.add(Civilization.NotificationsLog(world.gameInfo.turns - 2).apply {
                                notifications.add(Notification(
                                    "[${capital.name}] has finished building [Monument]",
                                    arrayOf(NotificationIcon.Construction),
                                    listOf(LocationAction(cityTile.position)),
                                    NotificationCategory.Production
                                ))
                            })
                            civ.notificationsLog.add(Civilization.NotificationsLog(world.gameInfo.turns - 1).apply {
                                notifications.add(Notification(
                                    "We have discovered [Animal Husbandry]!",
                                    arrayOf(NotificationIcon.Science),
                                    null,
                                    NotificationCategory.General
                                ))
                            })
                        }
                    }
                }
                if (name == "trades") onGL {
                    seedTrade()
                    val japan = world.gameInfo.getCivilization("Japan")
                    civ.getDiplomacyManager(japan.civID)?.let { diplo ->
                        if (diplo.trades.isEmpty()) {
                            diplo.trades.add(Trade().apply {
                                theirOffers.add(TradeOffer("Gold per turn", TradeOfferType.Gold_Per_Turn, 3, 12))
                                ourOffers.add(TradeOffer("Open Borders", TradeOfferType.Agreement, 1, 12))
                            })
                        }
                    }
                }
                if (name == "resources") onGL { seedResources(late = false) }
                show("empire-$name", checkControls = {
                    when (name) {
                        "cities" -> firstNamed("empire-city-sort-production")?.let(::clickVisible)
                        "statistics" -> firstNamed("empire-stat-science")?.let(::clickVisible)
                        "politics" -> firstNamed("empire-politics-Egypt")?.let(::clickVisible)
                    }
                }) { EmpireOverviewScreen(view.civView, category) }
                if (name == "trades") onGL {
                    civ.tradeRequests.clear()
                    civ.getDiplomacyManager("Japan")?.trades?.clear()
                }
            }
        }
        for ((name, category) in empirePages.filter { it.first in setOf("units", "trades", "wonders", "resources") }) {
            screenRoute("empire-$name-late") {
                researchTo("Industrial era")
                when (name) {
                    "units" -> for (unit in listOf("Rifleman", "Cavalry", "Cannon", "Musketman", "Knight"))
                        civ.units.placeUnitNearTile(cityTile.position, unit)
                    "wonders" -> {
                        for (wonder in listOf("The Great Library", "Stonehenge", "The Pyramids"))
                            capital.cityConstructions.addBuilding(wonder)
                        val egyptCity = world.gameInfo.getCivilization("Egypt").cities.firstOrNull()
                        if (egyptCity != null && "Hanging Gardens" in world.gameInfo.ruleset.buildings)
                            egyptCity.cityConstructions.addBuilding("Hanging Gardens")
                        if ("Chichen Itza" in world.gameInfo.ruleset.buildings)
                            capital.cityConstructions.addToQueue(capital.cityConstructions.getConstruction("Chichen Itza"), addToTop = true)
                    }
                    "trades" -> {
                        seedTrade()
                        for ((partnerName, turnsLeft, goldAmt) in listOf(
                            Triple("Egypt", 14, 4), Triple("France", 5, 6), Triple("Japan", 22, 3)
                        )) {
                            val partner = world.gameInfo.getCivilization(partnerName)
                            val diplo = civ.getDiplomacyManager(partner.civID) ?: continue
                            if (diplo.trades.isEmpty()) {
                                diplo.trades.add(Trade().apply {
                                    theirOffers.add(TradeOffer("Gold per turn", TradeOfferType.Gold_Per_Turn, goldAmt, turnsLeft))
                                    ourOffers.add(TradeOffer("Open Borders", TradeOfferType.Agreement, 1, turnsLeft))
                                })
                            }
                        }
                    }
                    "resources" -> seedResources(late = true)
                }
                EmpireOverviewScreen(view.civView, category)
            }
        }
        route("religion") {
            prepare()
            onGL { civ.religionManager.storedFaith = civ.religionManager.faithForPantheon() }
            show("religion", checkControls = {
                firstNamed("religion-pantheon-belief-")?.let {
                    clickVisible(it)
                    check(onGL { stageActors().filterIsInstance<TextButton>().any { it.name == "religion-pantheon-follow" && !it.isDisabled } })
                }
            }) { PantheonPickerScreen(civ) }
        }
        route("religion-found") {
            prepare()
            show("religion-found", checkControls = {
                firstNamed("religion-sign-Hinduism")?.let(::clickVisible) ?: firstNamed("religion-sign-")?.let(::clickVisible)
                shot("religion-found-founder")
                val confirmButton = onGL {
                    stageActors().filterIsInstance<TextButton>().firstOrNull { it.name == "religion-found-confirm" }
                }
                check(confirmButton != null && confirmButton.text.toString() != "Found the religion") {
                    "Religion name did not populate after choosing a sign: ${confirmButton?.text}"
                }
                firstNamed("religion-belief-Ceremonial Burial")?.let(::clickVisible) ?: firstNamed("religion-belief-")?.let(::clickVisible)
                firstNamed("religion-belief-Asceticism")?.let(::clickVisible) ?: firstNamed("religion-belief-")?.let(::clickVisible)
                shot("religion-found-follower")
                check(onGL { stageActors().filterIsInstance<TextButton>().any { it.name == "religion-found-confirm" && !it.isDisabled } }) {
                    "Found religion button stayed disabled after choosing sign and beliefs"
                }
            }) {
                if (civ.religionManager.religion == null) {
                    val belief = civ.gameInfo.ruleset.beliefs.values.first { it.type == BeliefType.Pantheon }
                    civ.religionManager.storedFaith = civ.religionManager.faithForPantheon().coerceAtLeast(1)
                    civ.religionManager.chooseBeliefs(listOf(belief))
                }
                val japan = world.gameInfo.getCivilization("Japan")
                if ("Shinto" in world.gameInfo.ruleset.religions) seedReligion(japan, "Shinto", 1)
                val beliefs = Counter<BeliefType>()
                beliefs.add(BeliefType.Founder, 1)
                beliefs.add(BeliefType.Follower, 1)
                ReligiousBeliefsPickerScreen(civ, beliefs, pickIconAndName = true)
            }
        }
        screenRoute("religion-world") {
            val signs = listOf("Christianity", "Shinto", "Islam")
            val founders = listOf(civ, world.gameInfo.getCivilization("Japan"), world.gameInfo.getCivilization("Egypt"))
            for ((index, pair) in founders.zip(signs).withIndex()) {
                val (founder, sign) = pair
                if (sign in world.gameInfo.ruleset.religions) seedReligion(founder, sign, index)
            }
            EmpireOverviewScreen(view.civView, EmpireOverviewCategories.Religion)
        }
        screenRoute("spies") { EspionageScreen(civ, world) }
        for (name in listOf("people", "people-late")) route(name) {
            prepare()
            show(name, checkControls = {
                firstNamed("people-progress-")?.let(::clickVisible)
            }) {
                if (name == "people-late") {
                    researchTo("Industrial era")
                    for (wonder in listOf("The Great Library", "Porcelain Tower"))
                        if (wonder in world.gameInfo.ruleset.buildings) capital.cityConstructions.addBuilding(wonder)
                    civ.greatPeople.addGreatPersonPoints(capital.getGreatPersonPoints())
                }
                GreatPeopleProgressScreen(world, civ)
            }
        }
        route("people-choose") {
            prepare()
            val previous = onGL { civ.greatPeople.freeGreatPeople }
            try {
                onGL { civ.greatPeople.freeGreatPeople = 1 }
                show("people-choose", checkControls = {
                    firstNamed("people-pick-")?.let {
                        clickVisible(it)
                        check(onGL { stageActors().filterIsInstance<TextButton>().any { it.name == "people-confirm" && !it.isDisabled } })
                    }
                    // Clear before popping so WorldScreen.resume() does not immediately reopen the picker.
                    onGL { civ.greatPeople.freeGreatPeople = previous }
                }) { GreatPersonPickerScreen(world, civ) }
            } finally {
                onGL { civ.greatPeople.freeGreatPeople = previous }
            }
        }
        route("spies-late") {
            prepare()
            val idleSpy = onGL {
                researchTo("Renaissance era")
                while (civ.espionageManager.spyList.size < 4) civ.espionageManager.addSpy()
                val spies = civ.espionageManager.spyList.take(4)
                for (known in civ.getKnownCivs())
                    known.cities.firstOrNull()?.getCenterTile()?.setExplored(civ, true)
                val egypt = world.gameInfo.getCivilization("Egypt")
                val rival = egypt.cities.firstOrNull()
                val cityState = world.gameInfo.civilizations.firstOrNull { it.isCityState && civ.knows(it) }?.cities?.firstOrNull()
                val assignments = listOf(rival to SpyAction.StealingTech, cityState to SpyAction.RiggingElections,
                    capital to SpyAction.CounterIntelligence)
                for ((index, entry) in assignments.withIndex()) {
                    val (city, action) = entry
                    if (city == null) continue
                    city.getCenterTile().setExplored(civ, true)
                    spies[index + 1].moveTo(city)
                    spies[index + 1].setAction(action)
                }
                civ.espionageManager.spyList.first { it.isIdle() }
            }
            show("spies-late", checkControls = {
                val city = civ.cities.first { it != capital && civ.espionageManager.getSpyAssignedToCity(it) == null }
                firstNamed("spy-target-${city.name}")?.let {
                    clickVisible(it)
                    clickNamed("spy-send")
                    check(onGL { idleSpy.action == SpyAction.Moving && idleSpy.getCityOrNull() == city })
                    clickNamed("spy-recall")
                    check(onGL { idleSpy.action == SpyAction.None && idleSpy.getCityOrNull() == null })
                }
            }) { EspionageScreen(civ, world) }
        }
        route("victory-vote") {
            prepare()
            val savedVotes = onGL { HashMap(world.gameInfo.diplomaticVictoryVotesCast) }
            try {
                show("victory-vote", checkControls = {
                    val confirm = firstNamed("vote-confirm") ?: return@show
                    val candidate = firstNamed("vote-civ-Egypt") ?: error("Known candidate is missing")
                    check((confirm as TextButton).isDisabled)
                    clickVisible(candidate)
                    check(!(firstNamed("vote-confirm") as TextButton).isDisabled)
                    clickNamed("vote-confirm")
                    waitFor("vote cast") { screen === world }
                    check(onGL { world.gameInfo.diplomaticVictoryVotesCast[civ.civID] == world.gameInfo.getCivilization("Egypt").civID })
                }) { DiplomaticVotePickerScreen(civ) }
            } finally {
                onGL {
                    world.gameInfo.diplomaticVictoryVotesCast.clear()
                    world.gameInfo.diplomaticVictoryVotesCast.putAll(savedVotes)
                }
            }
        }
        for ((name, winner) in listOf("victory-won" to "America", "victory-lost" to "Greece")) route(name) {
            prepare()
            onGL { world.gameInfo.victoryData = VictoryData(world.gameInfo.getCivilization(winner), "Scientific", world.gameInfo.turns) }
            try {
                show(name) { VictoryScreen(world, 2) }
            } finally {
                onGL { world.gameInfo.victoryData = null }
            }
        }
    }

    private fun seedResources(late: Boolean) {
        val ruleset = world.gameInfo.ruleset
        fun improve(owner: Civilization, resources: List<Pair<String, Int>>) {
            val tiles = owner.cities.flatMap { it.getTiles() }.filter { !it.isCityCenter() && it.isLand && !it.isImpassible() }.toMutableList()
            for ((resName, amount) in resources) {
                val res = ruleset.tileResources[resName] ?: continue
                val tile = tiles.firstOrNull { it.resource == resName } ?: tiles.firstOrNull { it.resource == null } ?: continue
                tiles.remove(tile)
                tile.setTileResource(resName, updateCache = false)
                tile.resourceAmount = amount
                val imp = res.getImprovements().firstOrNull()
                if (imp != null) tile.improvement = imp
            }
            owner.cache.updateCivResources()
        }
        val egypt = world.gameInfo.getCivilization("Egypt")
        val japan = world.gameInfo.getCivilization("Japan")
        val france = world.gameInfo.getCivilization("France")
        if (!late) {
            improve(civ, listOf("Horses" to 4, "Copper" to 1, "Salt" to 1))
            improve(egypt, listOf("Ivory" to 2))
            improve(japan, listOf("Silk" to 2))
            improve(france, listOf("Wine" to 2))
        } else {
            improve(civ, listOf("Horses" to 4, "Iron" to 4, "Coal" to 3, "Oil" to 2, "Wine" to 2, "Furs" to 2, "Cotton" to 2, "Marble" to 1, "Copper" to 1, "Salt" to 2))
            improve(egypt, listOf("Incense" to 2, "Ivory" to 2))
            improve(japan, listOf("Dyes" to 2, "Silk" to 2))
            improve(france, listOf("Gems" to 2, "Spices" to 2))
        }
    }

    private fun seedTrade(): Trade {
        val egypt = civ.gameInfo.getCivilization("Egypt")
        val trade = Trade().apply {
            theirOffers.add(TradeOffer("Gold", TradeOfferType.Gold, 40, 0))
            ourOffers.add(TradeOffer("Gold per turn", TradeOfferType.Gold_Per_Turn, 2, civ.gameInfo.speed.dealDuration))
        }
        civ.tradeRequests.clear()
        civ.tradeRequests.add(TradeRequest(egypt.civID, trade))
        return trade
    }

    private fun registerDiplomacy() {
        route("diplomacy-egypt") {
            prepare()
            val previous = onGL { screen.also { game.pushScreen { DiplomacyScreen(view.civView, view.getForeignCivView("Egypt")) } } }
            waitFor("diplomacy-egypt", 15) { screen is DiplomacyScreen || screen is CrashScreen }
            try {
                shot("diplomacy-egypt")
                if (onGL { (screen as? DiplomacyScreen)?.usesPrototypeHud == true }) {
                    clickNamed("diplo-civ-Greece")
                    clickNamed("diplo-civ-Egypt")
                }
            } finally {
                onGL { game.popScreen() }
                waitFor("previous screen") { screen === previous }
            }
        }
        for (nation in listOf("Greece", "Japan"))
            screenRoute("diplomacy-${nation.lowercase()}") { DiplomacyScreen(view.civView, view.getForeignCivView(nation)) }
        screenRoute("diplomacy-citystate") { DiplomacyScreen(view.civView, view.civView.getKnownCivs().first { it.isCityState }) }
        route("diplomacy-war") {
            prepare()
            onGL { game.pushScreen { DiplomacyScreen(view.civView, view.getForeignCivView("Japan")) } }
            clickText("Declare war")
            shot("diplomacy-war")
            restoreWorld()
        }
        route("trade") {
            prepare()
            val trade = onGL { seedTrade().also { civ.tradeRequests.clear() } }
            val previous = onGL {
                screen.also {
                    game.pushScreen { DiplomacyScreen(view.civView, view.getForeignCivView("Egypt"), selectTrade = trade) }
                }
            }
            waitFor("trade", 15) { screen is DiplomacyScreen || screen is CrashScreen }
            try {
                shot("trade")
                if (onGL { (screen as? DiplomacyScreen)?.usesPrototypeHud == true }) {
                    clickNamed("trade-suggest-fair")
                }
            } finally {
                onGL { game.popScreen() }
                waitFor("previous screen") { screen === previous }
            }
        }
        route("trade-offer") {
            prepare()
            onGL { seedTrade(); TradePopup(world).open(force = true) }
            shot("trade-offer")
            onGL { civ.tradeRequests.clear() }
            closePopups()
        }
    }

    private fun registerEvents() {
        route("event") { captureAlert("event", AlertType.TechResearched) { "Bronze Working" } }
        route("event-many") { captureAlert("event-many", AlertType.TechResearched) { "Astronomy" } }
        route("event-wonder") { captureAlert("event-wonder", AlertType.WonderBuilt) { "The Great Library" } }
        route("event-captured") { captureAlert("event-captured", AlertType.CityConquered) { civ.cities[1].id } }
        route("event-choice") { captureAlert("event-choice", AlertType.DeclarationOfFriendship) { "France" } }
    }

    private fun captureAlert(name: String, type: AlertType, value: () -> String) {
        prepare()
        onGL {
            val alert = PopupAlert(type, value())
            civ.popupAlerts.add(alert)
            AlertPopup(world, PopupAlertView(alert, civ))
        }
        shot(name)
        if (onGL { world.usesPrototypeHud }) {
            check(onGL { stageActors().any { it.name == "event-primary" } }) { "$name can't be closed" }
            if (name == "event-captured") {
                val btnBefore = onGL { stageActors().filterIsInstance<TextButton>().first { it.name == "event-primary" } }
                check(onGL { btnBefore.isDisabled }) { "Captured city confirm button should start disabled before choosing a medal" }
                val medal = onGL { stageActors().first { it.name?.startsWith("event-choice-") == true } }
                clickActor(medal)
                val btnAfter = onGL { stageActors().filterIsInstance<TextButton>().first { it.name == "event-primary" } }
                check(onGL { !btnAfter.isDisabled }) { "Captured city confirm button did not enable after picking a medal" }
            }
        }
        closePopups()
    }
}
