@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.unciv.renderer3d.dev

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.unciv.UncivGame
import com.unciv.logic.civilization.NotificationCategory
import com.unciv.logic.civilization.NotificationIcon
import com.unciv.renderer3d.dev.GameHarness.capture
import com.unciv.renderer3d.dev.GameHarness.check
import com.unciv.renderer3d.dev.GameHarness.click
import com.unciv.renderer3d.dev.GameHarness.closePopups
import com.unciv.renderer3d.dev.GameHarness.map
import com.unciv.renderer3d.dev.GameHarness.nextTurn
import com.unciv.renderer3d.dev.GameHarness.onGL
import com.unciv.renderer3d.dev.GameHarness.settle
import com.unciv.renderer3d.dev.GameHarness.waitFor
import com.unciv.renderer3d.dev.GameHarness.world
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.diplomacyscreen.DiplomacyScreen
import com.unciv.ui.screens.overviewscreen.EmpireOverviewScreen
import com.unciv.ui.screens.pickerscreens.PolicyPickerScreen
import com.unciv.ui.screens.pickerscreens.TechPickerScreen
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.hud3d.Goals3D
import com.unciv.ui.screens.worldscreen.hud3d.Launcher3D
import com.unciv.ui.screens.worldscreen.mainmenu.WorldScreenMenuPopup
import kotlin.reflect.KClass

/** The arrangement of the game screen in an early game, and whether its buttons open what they should. Part of [GameHarness]. */
internal object LayoutCheck {
    fun play(sizes: List<String>) {
        val civ = world.viewingCiv
        onGL {
            val settler = civ.units.getCivUnits().first { it.name == "Settler" }
            val tile = settler.getTile()
            settler.destroy()
            civ.addCity(tile.position)
            val second = tile.getTilesInDistance(6).filter { it.isLand && !it.isImpassible() && it.aerialDistanceTo(tile) in 4..5 && it.getOwner() == null }
                .maxByOrNull { t -> t.neighbors.count { it.isLand } }
            if (second != null) civ.addCity(second.position)
            for (tech in listOf("Agriculture", "Pottery", "Animal Husbandry", "Mining", "Archery", "Bronze Working", "The Wheel"))
                if (!civ.tech.isResearched(tech)) civ.tech.addTechnology(tech, false)
            for (other in civ.gameInfo.civilizations) if (other !== civ && !other.isBarbarian && !other.isSpectator && !civ.knows(other))
                civ.diplomacyFunctions.makeCivilizationsMeet(other)
            civ.tech.techsToResearch.clear()
            civ.tech.techsToResearch.add("Writing")
            civ.addGold(-civ.gold + 311)
            civ.policies.addCulture(30)
            civ.policies.adopt(civ.gameInfo.ruleset.policies["Tradition"]!!)
            for ((i, city) in civ.cities.withIndex()) {
                city.population.setPopulation(5 - 2 * i)
                for (b in listOf("Monument", "Colosseum", "Circus")) city.cityConstructions.addBuilding(b)
                city.cityConstructions.addToQueue(if (i == 0) "Granary" else "Worker")
                city.expansion.let { e -> for (t in city.getCenterTile().getTilesInDistance(2)) if (t.getOwner() == null && (t.position.x + t.position.y) % 3 != 0) e.takeOwnership(t) }
                city.reassignPopulation()
            }
            civ.goldenAges.storedHappiness = 205
            civ.units.placeUnitNearTile(tile.position, "Worker")
            civ.units.placeUnitNearTile(tile.position, "Archer")!!.promotions.XP = 40
            for (t in tile.getTilesInDistance(9)) t.setExplored(civ, true)
            world.shouldUpdate = true
        }
        Thread.sleep(800)
        nextTurn(closePopups = false)
        closePopups()
        UncivGame.Current.settings.showTutorials = true
        for (size in sizes) {
            val (width, height) = size.split('x').map { it.toInt() }
            onGL { Gdx.graphics.setWindowedMode(width, height) }
            Thread.sleep(1200)
            waitFor("resized screen") { UncivGame.Current.screen is WorldScreen }
            onGL {
                UncivGame.Current.isTutorialTaskCollapsed = true
                UncivGame.Current.settings.tutorialTasksCompleted.clear()
                val me = world.viewingCiv
                me.addNotification("An enemy [Archer] has attacked our [Warrior]", NotificationCategory.War, "Archer", NotificationIcon.War, "UnitIcons/Warrior")
                me.addNotification("[Monument] has been built in [Rome]", NotificationCategory.Production, "BuildingIcons/Monument", NotificationIcon.Construction)
                map.setCenterPosition(me.getCapital()!!.location.toHexCoord(), immediately = true, selectUnit = false)
                world.bottomUnitTable.selectUnit()
                world.shouldUpdate = true
            }
            settle(size)
            closePopups()
            capture("$size-idle")
            onGL {
                val unit = world.viewingCiv.units.getCivUnits().first { it.name == "Archer" }
                world.bottomUnitTable.selectUnit(world.selectedGameView.getMapUnitView(unit))
                world.shouldUpdate = true
            }
            Thread.sleep(500)
            capture("$size-unit")
            clickEverything(size)
        }
    }

    private fun clickEverything(size: String) {
        if (onGL { world.usesPrototypeHud }) return clickPrototype(size)
        fun launcher() = onGL { find(world.stage.root) { it is Launcher3D }.single().let { (it as Group).children.toList() } }
        fun goals() = onGL { find(world.stage.root) { it is Goals3D }.single().let { (it as Group).children.toList() } }
        // First, as some of the screens complete tasks. Any completed task opens the card of the next one
        onGL { UncivGame.Current.isTutorialTaskCollapsed = true; world.shouldUpdate = true }
        Thread.sleep(400)
        click(launcher()[4])
        Thread.sleep(400)
        check("$size: the last button shows the task", onGL { world.tutorialTaskTable.isVisible } && launcher().size == 4)
        capture("$size-task")
        click(onGL { world.tutorialTaskTable })
        Thread.sleep(400)
        check("$size: a click turns the task into a button again", !onGL { world.tutorialTaskTable.isVisible } && launcher().size == 5)

        val expected = listOf(TechPickerScreen::class, PolicyPickerScreen::class, DiplomacyScreen::class, EmpireOverviewScreen::class)
        for ((i, screen) in expected.withIndex()) opens("$size: button ${i + 1} opens ${screen.simpleName}", screen) { click(launcher()[i]) }
        opens("$size: the next policy opens the policies", PolicyPickerScreen::class) { click(goals()[0]) }
        opens("$size: the golden age opens the overview", EmpireOverviewScreen::class) { click(goals()[1]) }

        onGL { world.stage.stageToScreenCoordinates(Vector2(world.stage.width - 24f, world.stage.height - 21f)) }.let { click(it.x, it.y) }
        check("$size: the menu is at the top right", onGL { world.stage.actors.any { it is WorldScreenMenuPopup } })
        closePopups()
    }

    private fun clickPrototype(size: String) {
        fun named(name: String) = onGL { find(world.stage.root) { it.name == name }.single() }
        for ((name, screen) in listOf(
            "science-sky" to TechPickerScreen::class,
            "policies-violet" to PolicyPickerScreen::class,
            "map-nation-Greece" to DiplomacyScreen::class,
            "map-own-nation" to EmpireOverviewScreen::class,
            "castle-blue" to EmpireOverviewScreen::class,
            "units-grey" to EmpireOverviewScreen::class,
            "chart-brown" to EmpireOverviewScreen::class,
            "bell-blue" to EmpireOverviewScreen::class,
            "politics-blue" to EmpireOverviewScreen::class,
            "trade-blue" to EmpireOverviewScreen::class,
            "wonders-blue" to EmpireOverviewScreen::class,
            "resources-blue" to EmpireOverviewScreen::class,
            "faith-slate" to EmpireOverviewScreen::class,
        )) opens("$size: $name opens ${screen.simpleName}", screen) { click(named(name)) }

        onGL { UncivGame.Current.isTutorialTaskCollapsed = true; world.shouldUpdate = true }
        Thread.sleep(350)
        click(named("map-more"))
        click(named("map-more-Tutorials"))
        check("$size: tutorials can still be opened", onGL { world.tutorialTaskTable.isVisible })
        capture("$size-task")
        click(onGL { world.tutorialTaskTable })
        check("$size: tutorials can be collapsed again", onGL { !world.tutorialTaskTable.isVisible })

        click(named("map-options"))
        val yieldsBefore = onGL { UncivGame.Current.settings.showTileYields }
        click(named("map-toggle-yields"))
        check("$size: the minimap shelf toggles yields", onGL { UncivGame.Current.settings.showTileYields != yieldsBefore })
        click(named("map-toggle-yields"))
        click(named("map-options"))

        click(named("map-world"))
        check("$size: the World map opens", onGL { find(world.stage.root) { it.name == "world-map" }.size == 1 })
        onGL { Gdx.input.inputProcessor.keyDown(Input.Keys.ESCAPE); Gdx.input.inputProcessor.keyUp(Input.Keys.ESCAPE) }
        check("$size: Escape closes the World map", onGL { find(world.stage.root) { it.name == "world-map" }.isEmpty() })

        click(named("map-menu"))
        check("$size: the menu is at the top right", onGL { world.stage.actors.any { it is WorldScreenMenuPopup } })
        closePopups()
    }

    private fun opens(what: String, screen: KClass<out BaseScreen>, action: () -> Unit) {
        action()
        Thread.sleep(500)
        check(what, onGL { screen.isInstance(UncivGame.Current.screen) })
        onGL { if (UncivGame.Current.screen !is WorldScreen) UncivGame.Current.popScreen() }
        waitFor("world screen") { UncivGame.Current.screen is WorldScreen }
        Thread.sleep(300)
    }

    private fun find(actor: Actor, condition: (Actor) -> Boolean): List<Actor> =
        (if (condition(actor)) listOf(actor) else emptyList()) + ((actor as? Group)?.children?.flatMap { find(it, condition) } ?: emptyList())
}
