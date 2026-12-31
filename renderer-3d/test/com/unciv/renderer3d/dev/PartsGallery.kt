@file:Suppress("INVISIBLE_MEMBER", "INVISIBLE_REFERENCE")

package com.unciv.renderer3d.dev

import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup
import com.badlogic.gdx.utils.Align
import com.unciv.logic.civilization.Civilization
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.worldscreen.hud3d.Across
import com.unciv.ui.screens.worldscreen.hud3d.Amount
import com.unciv.ui.screens.worldscreen.hud3d.Bar
import com.unciv.ui.screens.worldscreen.hud3d.Board
import com.unciv.ui.screens.worldscreen.hud3d.ChoiceBar
import com.unciv.ui.screens.worldscreen.hud3d.Disc
import com.unciv.ui.screens.worldscreen.hud3d.Good
import com.unciv.ui.screens.worldscreen.hud3d.Heading
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle.points
import com.unciv.ui.screens.worldscreen.hud3d.Key
import com.unciv.ui.screens.worldscreen.hud3d.KeyTone
import com.unciv.ui.screens.worldscreen.hud3d.Keys
import com.unciv.ui.screens.worldscreen.hud3d.Lever
import com.unciv.ui.screens.worldscreen.hud3d.Material
import com.unciv.ui.screens.worldscreen.hud3d.Medal
import com.unciv.ui.screens.worldscreen.hud3d.Nameplate
import com.unciv.ui.screens.worldscreen.hud3d.Nation
import com.unciv.ui.screens.worldscreen.hud3d.Note
import com.unciv.ui.screens.worldscreen.hud3d.Picture
import com.unciv.ui.screens.worldscreen.hud3d.RailControls
import com.unciv.ui.screens.worldscreen.hud3d.Ring
import com.unciv.ui.screens.worldscreen.hud3d.Round
import com.unciv.ui.screens.worldscreen.hud3d.Row
import com.unciv.ui.screens.worldscreen.hud3d.Screen
import com.unciv.ui.screens.worldscreen.hud3d.Scroll
import com.unciv.ui.screens.worldscreen.hud3d.Symbol
import com.unciv.ui.screens.worldscreen.hud3d.Thing
import com.unciv.ui.screens.worldscreen.hud3d.Well
import com.unciv.ui.screens.worldscreen.hud3d.YieldIcon
import com.unciv.ui.screens.worldscreen.hud3d.closeKey
import com.unciv.ui.screens.worldscreen.hud3d.materialSurface
import kotlin.math.roundToInt

/** The parts reference rendered with the same Scene2D actors the game uses. */
internal class PartsGallery(civ: Civilization) : BaseScreen() {
    private val cityPreview = Picture("maps/city.jpg")
    var activated = 0
        private set
    var toggled = false
        private set
    var sliderPosition = 60f
        private set
    val canvas = object : WidgetGroup() {
        override fun getPrefWidth() = points(1584f)
        override fun getPrefHeight() = points(1700f)
    }

    init {
        val page = Table().apply {
            background = materialSurface(Material.GreenLeather, 380f, 308f)
            add(Scroll(canvas)).grow()
            setFillParent(true)
        }
        stage.addActor(page)
        val x = 30f
        val y = 547f
        val z = 1063f

        caption("Board", "ui/board.js", x, 19f)
        place(Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight), x, 54f, 300f, 90f)
        copy("Walnut with a brass edge: the ground of every panel. Screws where a corner is empty.", x, 150f, 470f)

        caption("Well", "ui/board.js", y, 19f)
        for ((index, material) in Material.entries.filter { it != Material.Walnut }.withIndex())
            place(Well(material), y + index % 5 * 98f, 54f + index / 5 * 64f, 84f, 50f)
        copy("Let into a board. Leather for information, enamel for what matters, bone for what is on.", y, 172f, 470f)

        caption("Note, Nameplate, Heading", "ui/board.js", z, 19f)
        val city = civ.getCapital()!!
        place(Note("[${city.name}] has grown to [${city.population.population}]"), z, 60f, 202f, 32f)
        place(Nameplate("THE GREAT LIBRARY"), z + 218f, 54f, 220f, 44f)
        place(Heading("Buildings", expanded = true), z, 112f, 260f, 30f)

        caption("Picture", "ui/board.js", x, 239f)
        place(cityPreview, x, 273f, 260f, 130f)
        copy("For paintings and views.", x, 409f)

        caption("Button", "ui/button.js", y, 239f)
        place(Key("Trade") { activated++ }, y, 273f, 82f, 38f)
        place(Key("Buy", icon = YieldIcon.Gold) { activated++ }, y + 97f, 273f, 100f, 38f)
        place(Key("Not now", KeyTone.Dark) { activated++ }, y + 212f, 273f, 105f, 38f)
        place(Key("Declare war", KeyTone.Red) { activated++ }, y + 332f, 273f, 129f, 38f)
        place(Key("Accept", KeyTone.Green) { activated++ }, y, 329f, 94f, 38f)
        place(Key("Buy", reason = "Not enough gold") { activated++ }, y + 109f, 329f, 68f, 38f)
        place(Key("Start the game", large = true) { activated++ }, y + 192f, 325f, 194f, 46f)
        place(closeKey { game.popScreen() }, y + 398f, 335f, 28f, 28f)
        copy("Blue is normal, dark is the second choice, red is for what can’t be undone. What can’t be pressed says why when you point at it.", y, 378f, 470f)

        caption("Keys", "ui/button.js", z, 239f)
        place(Keys(listOf("Units", "Buildings", "Wonders"), 1) { activated++ }, z, 273f, 292f, 38f)
        copy("Tabs and choices. The chosen key is pale, as everything that is on.", z, 317f, 470f)

        caption("Lever, Slider, Bar", "ui/control.js", x, 454f)
        place(Lever(true) { toggled = !it }, x, 490f, 46f, 64f)
        place(Lever(false) {}, x + 60f, 490f, 46f, 64f)
        val bar = Bar(sliderPosition / 100f, Ring.Tone.Green)
        place(RailControls.slider(sliderPosition) { sliderPosition = it; bar.progress = it / 100f }, x + 120f, 508f, 220f, 28f)
        place(RailControls.slider(3f, max = 5f, marks = 6) {}, x, 571f, 220f, 28f)
        place(bar, x + 235f, 580f, 160f, 10f)
        place(Bar(.4f, Ring.Tone.Amber), x, 612f, 160f, 10f)
        copy("For the options. Never a tick box, never an input field.", x, 628f)

        caption("Disc", "ui/disc.js", y, 454f)
        val discs = listOf(
            "science-sky", "policies-violet", "faith-slate", "castle-blue", "units-grey", "chart-brown", "bell-blue", "politics-blue",
            "archer-red", "build-steel", "alert-blue", "more-blue",
        )
        for ((index, name) in discs.withIndex())
            place(Disc(name, 48f, "OtherIcons/Question", name) { activated++ }, y + index % 8 * 62f, 486f + index / 8 * 62f, 48f, 48f)
        for ((index, name) in listOf("yields", "worked", "res", "impr", "moves").withIndex()) {
            val left = if (index < 2) y + 248f + index * 100f else y + (index - 2) * 100f
            val top = if (index < 2) 555f else 613f
            place(Disc("show-$name-on", 36f, "OtherIcons/Question"), left, top, 36f, 36f)
            place(Disc("show-$name-off", 36f, "OtherIcons/Question"), left + 50f, top, 36f, 36f)
        }
        copy("Round with a relief: something to press. Pale is on or at work, dark is off or free.", y, 653f, 470f)

        caption("Good, Amount", "ui/disc.js", z, 454f)
        for ((index, icon) in YieldIcon.entries.withIndex())
            place(Good(icon, 30f), z + index * 44f, 487f, 30f, 30f)
        place(Amount(YieldIcon.Gold, civ.gold.toString()), z, 530f, 54f, 22f)
        place(Amount(YieldIcon.Culture, "+${civ.stats.statsForNextTurn.culture.roundToInt()}"), z + 70f, 530f, 66f, 22f)
        copy("What a city brings. The same sign everywhere.", z, 557f, 470f)

        caption("Nation", "ui/disc.js", x, 719f)
        val known = listOf(civ) + listOf("Japan", "Egypt", "Greece", "France").map { civ.gameInfo.getCivilization(it) }
        for ((index, nation) in known.withIndex()) {
            val mood = when {
                nation == civ -> null
                civ.isAtWarWith(nation) -> Nation.Mood.War
                nation.civName == "Egypt" -> Nation.Mood.Friend
                else -> Nation.Mood.Neutral
            }
            place(Nation(nation.nation, 52f, mood), x + index * 66f, 753f, 52f, 52f)
        }
        copy("Whose it is: flat, in the empire’s colours.", x, 812f, 470f)

        caption("Thing", "ui/thing.js", y, 719f)
        val things = listOf(
            Thing.Kind.Tech to "Bronze Working", Thing.Kind.Tech to "Writing", Thing.Kind.Tech to "Radio",
            Thing.Kind.Building to "Monument", Thing.Kind.Building to "Library", Thing.Kind.Building to "Big Ben",
            Thing.Kind.Unit to "Archer", Thing.Kind.Unit to "Tank", Thing.Kind.Policy to "Legalism",
            Thing.Kind.Branch to "Tradition", Thing.Kind.Promotion to "Medic", Thing.Kind.Resource to "Horses",
            Thing.Kind.Resource to "Wine", Thing.Kind.Improvement to "Farm", Thing.Kind.Religion to "Buddhism",
            Thing.Kind.CityState to "Maritime", Thing.Kind.Belief to "Pilgrimage", Thing.Kind.Victory to "Cultural",
        )
        for ((index, entry) in things.withIndex()) {
            val (kind, name) = entry
            place(Thing.create(kind, name, 52f, tip = name), y + index % 7 * 66f, 753f + index / 7 * 66f, 52f, 52f)
        }
        copy("A picture for anything in the game, painted where there is one, otherwise the game’s icon as a relief.", y, 944f, 470f)

        caption("Flat, Symbol", "ui/thing.js, ui/disc.js", z, 719f)
        val signs = listOf(Thing.Kind.Unit to "Spearman", Thing.Kind.Building to "Barracks", Thing.Kind.Building to "Statue of Zeus",
            Thing.Kind.Improvement to "Farm", Thing.Kind.Resource to "Iron")
        for ((index, entry) in signs.withIndex())
            place(Thing.flat(entry.first, entry.second, 30f), z + index * 44f, 752f, 30f, 30f)
        place(Symbol("steps", 30f, "StatIcons/Movement"), z + 220f, 752f, 30f, 30f)
        copy("Signs in one colour. Only for what something unlocks.", z, 791f, 470f)

        caption("Ring, Round", "ui/ring.js", x, 1002f)
        val building = civ.gameInfo.ruleset.buildings.getValue("Monument")
        val buildProgress = city.cityConstructions.getWorkDone(building.name).toFloat() / building.getProductionCost(civ, city)
        place(Ring("pictures/monument", null, 96f, buildProgress, Ring.Tone.Amber), x, 1033f, 96f, 96f)
        place(Ring("pictures/worker", null, 96f, 1f, Ring.Tone.Green), x + 110f, 1033f, 96f, 96f)
        val policyProgress = civ.policies.storedCulture.toFloat() / civ.policies.getCultureNeededForNextPolicy()
        place(Ring("discs/policies-violet", null, 80f, policyProgress, Ring.Tone.Violet, 1.22f), x + 220f, 1041f, 80f, 80f)
        place(Round("pictures/archer", null, 60f), x + 314f, 1051f, 60f, 60f)
        place(Round("pictures/archer", null, 60f, off = true), x + 388f, 1051f, 60f, 60f)

        caption("Row", "ui/row.js", y, 1002f)
        for ((index, name) in listOf("Granary", "Shrine", "Temple of Artemis").withIndex())
            place(Row(name, picture = Thing.create(Thing.Kind.Building, name, 46f), selected = index == 1, last = index == 2,
                reason = if (index == 2) "Requires [Archery]" else null), y, 1033f + 50f * index, 300f, 50f)

        caption("Medal", "ui/medal.js", z, 1002f)
        place(Medal("Shinto", Thing.create(Thing.Kind.Religion, "Shinto", 90f), 90f) { activated++ }, z, 1033f, 220f, 160f)
        place(Medal("Buddhism", Thing.create(Thing.Kind.Religion, "Buddhism", 90f), 90f, held = true) { activated++ },
            z + 230f, 1033f, 220f, 160f)

        caption("Choice bar", "ui/choice.js", x, 1211f)
        place(ChoiceBar("One can be adopted", "Adopt", "Choose a policy first") { activated++ }, x, 1243f, 480f, 84f)
        caption("Across", "ui/control.js", y, 1211f)
        val wide = Table().apply {
            for ((kind, name) in things) add(Thing.create(kind, name, 52f, tip = name)).size(points(52f)).padRight(points(14f))
        }
        place(Across(wide), y, 1243f, 480f, 70f)
        place(Screen("Research", Material.Leather, onClose = { game.popScreen() }),
            z, 1243f, 480f, 260f)
    }

    private fun place(actor: Actor, left: Float, top: Float, width: Float, height: Float) {
        actor.setBounds(points(left), canvas.prefHeight - points(top + height), points(width), points(height))
        canvas.addActor(actor)
    }

    private fun caption(title: String, file: String, x: Float, y: Float) {
        val titleRow = Table().apply {
            add(HudStyle.label(title, 18f, medium = true, translate = false)).padRight(points(10f))
            add(HudStyle.label(file, 14.5f, HudStyle.woodQuiet, translate = false))
            add().growX()
        }
        place(titleRow, x, y, 490f, 24f)
    }

    private fun copy(text: String, x: Float, y: Float, width: Float = 490f) {
        val label = HudStyle.label(text, 14.5f, HudStyle.woodQuiet, translate = false).apply {
            wrap = true
            setAlignment(Align.topLeft)
        }
        place(label, x, y + 5f, width, 43f)
    }

    override fun dispose() {
        cityPreview.dispose()
        super.dispose()
    }
}
