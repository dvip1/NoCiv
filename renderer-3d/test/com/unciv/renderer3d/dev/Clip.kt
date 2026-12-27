@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.unciv.renderer3d.dev

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.unciv.UncivGame
import com.unciv.logic.battle.Battle
import com.unciv.logic.battle.MapUnitCombatant
import com.unciv.logic.civilization.Civilization
import com.unciv.logic.files.UncivFiles
import com.unciv.logic.map.mapunit.MapUnit
import com.unciv.logic.map.tile.Tile
import com.unciv.models.UncivSound
import com.unciv.models.metadata.GameSettings.MapQuality3D
import com.unciv.renderer3d.dev.GameHarness.capture
import com.unciv.renderer3d.dev.GameHarness.closePopups
import com.unciv.renderer3d.dev.GameHarness.map
import com.unciv.renderer3d.dev.GameHarness.onGL
import com.unciv.renderer3d.dev.GameHarness.settle
import com.unciv.renderer3d.dev.GameHarness.world
import com.unciv.renderer3d.map.HexGeometry
import com.unciv.ui.audio.SoundPlayer
import com.unciv.ui.screens.cityscreen.CityScreen
import com.unciv.ui.screens.pickerscreens.TechPickerScreen
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.bottombar.BattleTableHelpers.battleAnimationDeferred
import com.unciv.ui.screens.worldscreen.worldmap.WorldMapRenderer3D
import com.unciv.utils.DebugUtils
import java.io.File
import kotlin.random.Random

/** Films the scenes for showing the game to others, see docs/CLIP.md. The scenes are set up, but everything in them is the game itself. */
internal object Clip {
    private val random = Random(3)

    /** What the camera looks at in map plane coordinates, and from where */
    private class View(val x: Float, val y: Float, val zoom: Float, val yaw: Float)

    fun play(options: Map<String, String>) {
        onGL {
            Gdx.graphics.setUndecorated(true)
            Gdx.graphics.setWindowedMode(1920, 1080)
            UncivGame.Current.settings.worldMap3DQuality = MapQuality3D.Ultra
        }
        Thread.sleep(1000)
        val scenes = options.getValue("clip").split(',')
        onGL { Film.listen() }
        if ("interface" in scenes) useInterface(options.getValue("save"))
        if (scenes.all { it == "interface" }) return
        LateGame.prepare(options)
        onGL { hideInterface() }
        if ("old" in scenes) battle("old", findField(listOf("Persia", "France", "Aztecs", "China", "Egypt")), oldArmies, 5.2f,
            { t, x, y -> View(x + mix(-1.0f, 1.0f, t), y + 0.2f, mix(1f, 0.86f, t), mix(-0.5f, 0.3f, t)) })
        if ("modern" in scenes) battle("modern", findField(listOf("Rome", "Greece", "Germany")), modernArmies, 6.2f,
            { t, x, y -> View(x + mix(1.3f, -1.0f, t), y, mix(0.97f, 0.8f, t), mix(0.45f, -0.4f, t)) })
        if ("sea" in scenes) battle("sea", findSea(), fleets, 5f,
            { t, x, y -> View(x + mix(-1.0f, 0.8f, t), y - 0.2f, mix(0.9f, 0.78f, t), mix(0.4f, -0.3f, t)) })
        if ("flight" in scenes) flight()
    }

    /** From above a city to where one sees half the world */
    private fun flight() {
        val center = onGL { world.gameInfo.tileMap.values.filter { it.isCityCenter() }.maxByOrNull { tile -> tile.getTilesInDistance(6).sumOf { (if (it.isCityCenter()) 6 else 0) + (if (it.isWater) 0 else 1) + (if (it.getTilesInDistance(1).any { it.isWater }) 1 else 0).toInt() } }!! }
        val x = HexGeometry.centerX(center.position)
        val y = HexGeometry.centerY(center.position)
        fun view(t: Float) = smooth(t).let { View(x + mix(-5f, 2f, t), y + mix(-3f, 1f, t), mix(0.9f, 0.02f, it), mix(-0.6f, 0f, it)) }
        onGL { look(view(1f)) }
        settle("flight")
        onGL { look(view(0f)); world.shouldUpdate = true }
        settle("flight")
        onGL(timeoutSeconds = 600) { Film("flight").shoot(5f) { t -> look(view(t / 5f)) } }
    }

    private fun smooth(t: Float) = t * t * (3 - 2 * t)

    private fun mix(from: Float, to: Float, t: Float) = from + (to - from) * t

    private fun hideInterface() {
        WorldScreen::class.java.getDeclaredMethod("toggleUI").apply { isAccessible = true }.invoke(world)
    }

    private fun look(view: View) {
        val projection = map.projection3D!!
        val range = projection.getScaleRange(world.stage.height)
        map.zoom(range.start * Math.pow((range.endInclusive / range.start).toDouble(), view.zoom.toDouble()).toFloat())
        val scroll = projection.getScrollPosition(Vector2(view.x, view.y))
        map.scrollTo(scroll.x, scroll.y, immediately = true)
        projection.rotateBy(view.yaw - WorldMapRenderer3D.targetYaw)
    }

    //region Battles

    private class Armies(val melee: List<String>, val ranged: List<String>)
    private val oldArmies = Armies(listOf("Swordsman", "War Elephant", "Spearman", "Horseman", "Longswordsman", "Knight", "Pikeman"), listOf("Archer", "Catapult", "Crossbowman", "Archer", "Trebuchet"))
    private val modernArmies = Armies(listOf("Tank", "Infantry", "Mechanized Infantry", "Modern Armor", "Infantry"), listOf("Artillery", "Rocket Artillery", "Machine Gun", "Artillery"))
    private val fleets = Armies(listOf("Destroyer", "Frigate", "Battleship", "Ironclad"), listOf("Battleship", "Missile Cruiser", "Destroyer", "Submarine"))

    /** Open sea, with land and a city behind it */
    private fun findSea(): Tile = onGL {
        world.gameInfo.tileMap.values.filter { it.isWater && it.getTilesInDistance(2).all { near -> near.isWater && !near.isImpassible() } }.maxByOrNull { tile ->
            tile.getTilesInDistance(5).filter { it.position.x + it.position.y > tile.position.x + tile.position.y }.sumOf { (if (it.isCityCenter()) 15 else 0) + (if (it.isLand) 1 else 0).toInt() }
        }!!
    }

    private val fields = ArrayList<Tile>()

    /** Open land for two armies, next to a city of one of [nations] */
    private fun findField(nations: List<String>): Tile = onGL {
        fun rate(tile: Tile): Int {
            val near = tile.getTilesInDistance(3).toList()
            val cities = tile.getTilesInDistance(5).filter { it.isCityCenter() }.toList()
            if (fields.any { it.aerialDistanceTo(tile) < 10 } || near.any { it.isCityCenter() } || cities.none { it.getCity()!!.civ.civName in nations }) return -1000
            return near.sumOf { (if (it.isLand && !it.isImpassible()) 4 else -8) + (if ("Forest" in it.terrainFeatures || "Jungle" in it.terrainFeatures) -9 else 0) + (if (it.isHill()) -1 else 0) + (if (it.baseTerrain == "Grassland") 2 else 0) } +
                // In the background, which is north
                cities.count { it.position.x + it.position.y > tile.position.x + tile.position.y } * 10 + tile.getTilesInDistance(6).count { it.isWater } / 4
        }
        world.gameInfo.tileMap.values.maxByOrNull { rate(it) }!!.also { fields += it; println("HARNESS field at ${it.position}, rated ${rate(it)}, ${it.getOwner()?.civName}") }
    }

    private fun battle(name: String, field: Tile, armies: Armies, seconds: Float, camera: (Float, Float, Float) -> View) {
        val x = HexGeometry.centerX(field.position)
        val y = HexGeometry.centerY(field.position)
        val soldiers = ArrayList<MapUnit>()
        onGL {
            val major = world.gameInfo.civilizations.filter { it.isMajorCiv }
            val own = field.getTilesInDistance(6).firstNotNullOf { it.getOwner() }
            val enemy = major.filter { it != own }.maxByOrNull { distance(it, own) }!!
            println("HARNESS $name: ${own.civName} against ${enemy.civName}")
            for (tile in field.getTilesInDistance(4)) for (unit in tile.getUnits().toList()) unit.destroy()
            var melee = 0
            var ranged = 0
            for (tile in field.getTilesInDistance(4).sortedBy { it.position.y - it.position.x }) {
                if (tile.isLand != field.isLand || tile.isImpassible() || tile.isCityCenter()) continue
                val away = HexGeometry.centerY(tile.position) - y
                // Lines of two tiles on both sides
                val row = kotlin.math.abs(if (away >= 0) away + 0.01f else away)
                if (row > 3.6f) continue
                val unit = (if (away < 0) own else enemy).let { civ ->
                    val names = if (row < 1.8f) armies.melee else armies.ranged
                    civ.units.placeUnitNearTile(tile.position, names[(if (row < 1.8f) melee++ else ranged++) % names.size])
                } ?: continue
                unit.health = random.nextInt(70, 101)
                soldiers += unit
            }
            if (!own.isAtWarWith(enemy)) own.getDiplomacyManager(enemy)!!.declareWar()
            world.viewingCiv.popupAlerts.clear()
            map.selectedTile = null
            world.bottomUnitTable.selectUnit()
            world.shouldUpdate = true
            look(camera(0f, x, y))
        }
        settle(name)
        closePopups()
        onGL { hideInterface(); hideInterface() } // Popups and updates may have brought parts of it back
        capture("$name-start")
        var next = 0.1f
        // Those the camera sees best begin, and may go on once their last attack is over
        val ready = HashMap<MapUnit, Float>()
        for (soldier in soldiers) ready[soldier] = soldier.getTile().aerialDistanceTo(field) * 0.35f + random.nextFloat()
        onGL(timeoutSeconds = 600) {
            Film(name).shoot(seconds) { t ->
                look(camera(t / seconds, x, y))
                if (t < next || t > seconds - 0.3f) return@shoot
                next = t + 0.09f + random.nextFloat() * 0.1f
                attackOnce(ready, t, field)
            }
        }
        capture("$name-end")
    }

    private fun distance(one: Civilization, other: Civilization): Float {
        val a = one.nation.getOuterColor(); val b = other.nation.getOuterColor()
        return kotlin.math.abs(a.r - b.r) + kotlin.math.abs(a.g - b.g) + kotlin.math.abs(a.b - b.b)
    }

    private fun attackOnce(ready: MutableMap<MapUnit, Float>, time: Float, field: Tile) {
        ready.keys.removeAll { it.isDestroyed }
        for (attacker in ready.keys.filter { ready.getValue(it) <= time }.sortedBy { ready[it] }) {
            val reach = if (attacker.baseUnit.isRanged()) 3 else 1
            val defender = ready.keys.filter { it.civ != attacker.civ && it.getTile().aerialDistanceTo(attacker.getTile()) <= reach }
                .minByOrNull { it.getTile().aerialDistanceTo(field) * 10 + random.nextInt(25) } ?: continue
            ready[attacker] = time + 2.1f + random.nextFloat()
            ready[defender] = maxOf(ready.getValue(defender), time + 1f)
            val view = world.selectedGameView
            val attackerView = view.getMapUnitView(attacker).asCombatant()
            val defenderView = view.getMapUnitView(defender).asCombatant()
            if (!SoundPlayer.play(UncivSound(attacker.name))) SoundPlayer.play(attackerView.getAttackSound())
            attacker.currentMovement = 2f
            map.projection3D!!.prepareAttack()
            val damage = Battle.attack(MapUnitCombatant(attacker), MapUnitCombatant(defender))
            world.battleAnimationDeferred(attackerView, damage.defenderDealt, defenderView, damage.attackerDealt)
            world.shouldUpdate = true
            return
        }
    }

    //endregion

    //region Interface

    /** Where the mouse goes, as seconds, and pixels from the top left. It clicks at [clicks], with the button for each. */
    private class Pointer(private val path: List<Triple<Float, Float, Float>>, private val clicks: List<Pair<Float, Int>>) {
        private var pressed = -1
        private var next = 0
        private var pressedAt = 0f

        fun at(time: Float): Pair<Float, Float> {
            val i = path.indexOfLast { it.first <= time }.coerceAtLeast(0)
            val (from, x, y) = path[i]
            val (to, toX, toY) = path.getOrNull(i + 1) ?: return x to y
            val t = smooth(((time - from) / (to - from)).coerceIn(0f, 1f))
            return mix(x, toX, t) to mix(y, toY, t)
        }

        fun use(time: Float) {
            val (x, y) = at(time)
            val input = Gdx.input.inputProcessor
            if (pressed >= 0 && time > pressedAt + 0.07f) { input.touchUp(x.toInt(), y.toInt(), 0, pressed); pressed = -1 }
            if (next < clicks.size && time >= clicks[next].first) {
                pressed = clicks[next++].second
                pressedAt = time
                input.touchDown(x.toInt(), y.toInt(), 0, pressed)
            }
        }
    }

    private fun film(name: String, seconds: Float, pointer: Pointer, script: (Float) -> Unit = {}) {
        onGL(timeoutSeconds = 600) {
            val film = Film(name)
            film.shoot(seconds) { t ->
                film.pointer = pointer.at(t)
                pointer.use(t)
                script(t)
            }
        }
        capture("$name-end")
    }

    /** In pixels from the top left */
    private fun Actor.onScreen(stage: Stage): Vector2 = stage.stageToScreenCoordinates(localToStageCoordinates(Vector2(width / 2, height / 2)))

    /** The first of [texts] that is in the picture */
    private fun find(texts: List<String>): Vector2 = onGL {
        val stage = UncivGame.Current.screen!!.stage
        val labels = ArrayList<Label>()
        fun collect(actor: Actor) {
            if (!actor.isVisible) return
            if (actor is Label) labels += actor
            if (actor is Group) actor.children.forEach { collect(it) }
        }
        collect(stage.root)
        texts.firstNotNullOfOrNull { text -> labels.filter { it.text.toString() == text }.map { it.onScreen(stage) }.firstOrNull { it.x in 40f..1850f && it.y in 120f..1000f } }
            ?: throw IllegalStateException("None of $texts in ${labels.map { it.text }}")
    }

    /** A move, a city and the technologies, in a game that was really played: made by `--whole-game` */
    private fun useInterface(save: String) {
        DebugUtils.VISIBLE_MAP = false
        GameHarness.load(UncivFiles.gameInfoFromString(File(save).readText()))
        closePopups()
        WholeGame.closeOpenedScreens()
        val civ = world.viewingCiv
        onGL { while (civ.notifications.size > 4) civ.notifications.removeAt(civ.notifications.size - 1); world.shouldUpdate = true }

        // A unit with much around it, and where it can go
        val (unit, goal) = onGL {
            civ.units.getCivUnits().filter { it.isMilitary() && it.baseUnit.isLandUnit && it.hasMovement() && !it.isEmbarked() }.mapNotNull { unit ->
                unit.movement.getDistanceToTiles().keys.filter { it.isLand && it.aerialDistanceTo(unit.getTile()) <= 3 && unit.movement.canMoveTo(it) && !it.isCityCenter() && it.position.x + it.position.y <= unit.getTile().position.x + unit.getTile().position.y }
                    .maxByOrNull { it.aerialDistanceTo(unit.getTile()) }?.let { unit to it }
            }.maxByOrNull { (unit, goal) -> goal.aerialDistanceTo(unit.getTile()) * 10 + unit.getTile().getTilesInDistance(3).sumOf { (if (it.improvement != null) 1 else 0) + (if (it.isCityCenter()) 8 else 0) + (if (it.militaryUnit != null) 3 else 0).toInt() } }!!
        }
        println("HARNESS ${unit.name} from ${unit.getTile().position} to ${goal.position}")
        fun plane(tile: Tile) = Vector2(HexGeometry.centerX(tile.position), HexGeometry.centerY(tile.position))
        val middle = plane(unit.getTile()).add(plane(goal)).scl(0.5f)
        val view = View(middle.x, middle.y, 0.66f, 0f)
        onGL { look(view) }
        settle("move")
        closePopups()
        onGL { look(view) }
        Thread.sleep(300)
        capture("move-start")
        val (from, to) = onGL { GameHarness.screenPosition(unit.getTile()) to GameHarness.screenPosition(goal) }
        film("move", 3.4f, Pointer(listOf(Triple(0f, 1180f, 760f), Triple(0.7f, from.x, from.y), Triple(1.0f, from.x, from.y), Triple(1.7f, to.x, to.y)), listOf(0.75f to 0, 1.95f to 1)))

        onGL { UncivGame.Current.pushScreen { CityScreen(world.selectedGameView.civView.cities().first()) } }
        Thread.sleep(500)
        settle("city")
        capture("city-start")
        val first = find(listOf("Cannon", "Lancer", "Musketman", "Worker"))
        val second = find(listOf("Stock Exchange", "Arsenal", "Military Academy", "Police Station"))
        film("city", 2.4f, Pointer(listOf(Triple(0f, 620f, 640f), Triple(0.6f, first.x + 60, first.y), Triple(0.95f, first.x + 60, first.y), Triple(1.5f, second.x + 60, second.y + 40)), listOf(0.7f to 0)))
        onGL { UncivGame.Current.popScreen() }

        onGL { UncivGame.Current.pushScreen { TechPickerScreen(civ) } }
        Thread.sleep(700)
        capture("tech-start")
        val tech = find(onGL { civ.gameInfo.ruleset.technologies.keys.filter { civ.tech.canBeResearched(it) } })
        film("tech", 2.2f, Pointer(listOf(Triple(0f, 1000f, 800f), Triple(0.8f, tech.x, tech.y)), listOf(0.95f to 0)))
        onGL { UncivGame.Current.popScreen() }
        Thread.sleep(300)
    }

    //endregion
}
