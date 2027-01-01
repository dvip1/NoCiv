package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color

import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.GUI
import com.unciv.logic.city.GreatPersonPointsBreakdown
import com.unciv.logic.civilization.Civilization
import com.unciv.logic.civilization.managers.GreatPersonManager
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.ruleset.unit.BaseUnit
import com.unciv.models.stats.Stat
import com.unciv.models.translations.tr
import com.unciv.ui.components.extensions.setBlockedReason
import com.unciv.ui.components.extensions.toStringSigned
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onDoubleClick
import com.unciv.ui.components.input.onRightClick
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarResources
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarStats
import kotlin.math.ceil
import kotlin.math.roundToInt

private fun p(points: Float) = HudStyle.points(points)

/** Ruleset abilities are shared by the progress desk and the free-person tray. */
private class PeopleCatalog(private val civ: Civilization) {
    private val artOrder = listOf("Great Scientist", "Great Engineer", "Great Merchant", "Great Artist",
        "Great General", "Great Admiral", "Great Prophet")

    enum class Group(val heading: String) {
        Specialists("Specialists and wonders"), Combat("Fighting"), Faith("Faith")
    }

    data class Deed(val kind: Thing.Kind, val image: String, val heading: String, val detail: String)

    private fun artName(unit: BaseUnit) = unit.replaces?.takeIf { it in artOrder } ?: unit.name
    fun group(unit: BaseUnit): Group = when {
        unit == civ.religionManager.getGreatProphetEquivalent() -> Group.Faith
        unit.uniqueObjects.any { it.type == UniqueType.GreatPersonFromCombat } -> Group.Combat
        else -> Group.Specialists
    }

    fun units() = civ.greatPeople.getGreatPeople().sortedWith(compareBy(
        { group(it) }, { artOrder.indexOf(artName(it)).takeIf { rank -> rank >= 0 } ?: artOrder.size }, { it.name }
    ))

    fun picture(unit: BaseUnit): String? = Thing.painting(Thing.Kind.Unit, unit.name)
        ?: Thing.painting(Thing.Kind.Unit, artName(unit))

    fun round(unit: BaseUnit, size: Float, off: Boolean = false) =
        Round(picture(unit), ImageGetter.getDrawable(Thing.Kind.Unit.icon(unit.name)), size, off)

    fun ring(unit: BaseUnit, size: Float, have: Int, need: Int?) = Ring(
        picture(unit), ImageGetter.getDrawable(Thing.Kind.Unit.icon(unit.name)), size,
        if (need != null && need > 0) have.toFloat() / need else 0f,
        when (artName(unit)) {
            "Great Engineer" -> Ring.Tone.Amber
            "Great Merchant" -> Ring.Tone.Gold
            "Great Artist" -> Ring.Tone.Violet
            else -> when (group(unit)) {
                Group.Faith -> Ring.Tone.Pale
                Group.Combat -> Ring.Tone.Red
                Group.Specialists -> Ring.Tone.Blue
            }
        }
    )

    fun deeds(unit: BaseUnit): List<Deed> {
        val result = ArrayList<Deed>()
        val uniques = unit.uniqueObjects
        fun from(type: UniqueType, kind: Thing.Kind, picture: String, heading: String, detail: String? = null) {
            val unique = uniques.firstOrNull { it.type == type } ?: return
            result.add(Deed(kind, picture, heading, detail ?: tidyEffects(listOf(unique.text)).joinToString()))
        }
        val improvementName = uniques.firstOrNull { it.type == UniqueType.ConstructImprovementInstantly }?.params?.firstOrNull()
        val improvement = civ.gameInfo.ruleset.tileImprovements[improvementName]
        if (improvement != null) {
            val yields = Stat.entries.mapNotNull { stat ->
                improvement[stat].takeIf { it != 0f }?.let { "${it.roundToInt().toStringSigned()} ${stat.name}" }
            }
            val buildWords = if (improvement.name.firstOrNull()?.lowercaseChar()?.let { it in "aeiou" } == true)
                "Builds an [${improvement.name}]" else "Builds a [${improvement.name}]"
            result += Deed(Thing.Kind.Improvement, improvement.name, buildWords,
                if (yields.isEmpty()) tidyEffects(improvement.uniques).take(2).joinToString(", ")
                else "[__YIELDS__] on one tile".tr(hideIcons = true, hideStats = true).replace("__YIELDS__", yields.joinToString(", ")))
        }
        val science = civ.tech.getScienceFromGreatScientist()
        from(UniqueType.CanHurryResearch, Thing.Kind.Tech, "Scientific Theory", "Hurries research",
            if (science > 0) science.toStringSigned() + " Science" else "As much science as your last 8 turns".tr())
        from(UniqueType.CanSpeedupConstruction, Thing.Kind.Building, "Workshop", "Speeds up a building or wonder")
        if (result.none { it.image == "Workshop" })
            from(UniqueType.CanSpeedupWonderConstruction, Thing.Kind.Building, "Workshop", "Speeds up a building or wonder")
        from(UniqueType.CanTradeWithCityStateForGoldAndInfluence, Thing.Kind.Building, "Market", "Trades with a city-state")
        val goldenAge = uniques.firstOrNull { it.type == UniqueType.OneTimeEnterGoldenAgeTurns }?.params
            ?.firstOrNull()?.toIntOrNull()?.let(civ.goldenAges::calculateGoldenAgeLength)
        from(UniqueType.OneTimeEnterGoldenAgeTurns, Thing.Kind.Other, "Star", "Starts a golden age",
            goldenAge?.let { "For [${it.tr()}] turns".tr() })
        val admiral = artName(unit) == "Great Admiral"
        from(UniqueType.StrengthBonusInRadius, if (admiral) Thing.Kind.Unit else Thing.Kind.Branch,
            if (admiral) "Trireme" else "Honor", if (admiral) "Leads your ships" else "Leads your soldiers")
        from(UniqueType.MayParadrop, Thing.Kind.Tech, "Sailing", "Sails to another city")
        val religionActions = uniques.filter { it.type in setOf(UniqueType.MayFoundReligion,
            UniqueType.CanSpreadReligion, UniqueType.RemoveOtherReligions) }
        if (religionActions.isNotEmpty()) {
            val spreads = religionActions.firstOrNull { it.type == UniqueType.CanSpreadReligion }
                ?.getModifiers(UniqueType.UnitActionLimitedTimes)?.firstOrNull()?.params?.firstOrNull()
            val text = if (spreads != null && religionActions.any { it.type == UniqueType.RemoveOtherReligions })
                "Spreads it [$spreads] times, and removes the others".tr(hideIcons = true)
            else tidyEffects(religionActions.map { it.text }).joinToString(", ")
            result += Deed(Thing.Kind.Religion, "Religion", "Founds or spreads your religion", text)
        }
        // Mods can grant entirely different actions. Their full rules text also stays accessible in the Civilopedia.
        if (result.isEmpty()) result += Deed(Thing.Kind.Unit, unit.name, unit.name, unit.getShortDescription().tr(hideIcons = true))
        return result
    }
}

internal class GreatPeopleProgressScreen(world: WorldScreen, civ: Civilization) : BaseScreen() {
    init {
        stage.addActor(PeopleProgressDesk(world, civ, ::openCivilopedia) { game.popScreen() })
    }
}

private fun strip(world: WorldScreen, civ: Civilization) =
    TopStrip(world, WorldScreenTopBarStats(world.topBar), WorldScreenTopBarResources(world.topBar)).apply { update(civ) }

private class PeopleProgressDesk(
    world: WorldScreen,
    private val civ: Civilization,
    private val civilopedia: (String) -> Unit,
    onClose: () -> Unit,
) : Table() {
    private data class Source(
        val name: String, val points: Int, val detail: String,
        val imageKind: Thing.Kind = Thing.Kind.Building, val image: String? = null,
    )
    private data class Person(
        val unit: BaseUnit, val group: PeopleCatalog.Group, val have: Int, val need: Int?, val rate: Int,
        val sources: List<Source>
    ) {
        val turns: Int? get() = if (group != PeopleCatalog.Group.Specialists || need == null || rate <= 0) null
            else ceil((need - have).coerceAtLeast(0).toDouble() / rate).toInt()
    }

    private val catalog = PeopleCatalog(civ)
    private val manager = civ.greatPeople
    private val startingCombatGoal = GreatPersonManager().pointsForNextGreatGeneral
    private val snapshot = manager.clone().apply { civInfo = civ }
    private val breakdowns = civ.cities.associateWith { GreatPersonPointsBreakdown(it) }
    private val people = catalog.units().map(::person)
    private var selected = people.minByOrNull { it.turns ?: Int.MAX_VALUE }
        ?.takeIf { it.turns != null }
        ?: people.firstOrNull { it.group == PeopleCatalog.Group.Faith && civ.religionManager.canGenerateProphet(true) }
        ?: people.firstOrNull()
    private val desk = Screen("Great people", Material.GreenLeather, strip = strip(world, civ), onClose = onClose)
    private val featured = Table()
    private val roster = Table()
    private var rosterScroll: Across? = null

    init {
        setFillParent(true)
        keyShortcuts.add(KeyCharAndCode.BACK, action = onClose)
        keyShortcuts.add(KeyboardBinding.Civilopedia) { selected?.let { civilopedia(it.unit.makeLink()) } }
        add(desk).grow()
        desk.contents.add(featured).growX().height(p(336f)).row()
        desk.contents.add(roster).grow().minWidth(0f)
        refresh()
    }

    private fun person(unit: BaseUnit): Person {
        val group = catalog.group(unit)
        val name = unit.name
        val religion = civ.religionManager
        return when (group) {
            PeopleCatalog.Group.Specialists -> {
                val sources = breakdowns.mapNotNull { (city, breakdown) ->
                    val points = breakdown.sum()[name]
                    if (points == 0) return@mapNotNull null
                    val details = (breakdown.basePoints + breakdown.percentBonuses)
                        .filter { it.counter[name] != 0 }.joinToString(", ") { it.source.tr(hideIcons = true) }
                    Source(city.name, points, details)
                }.sortedByDescending { it.points }
                Person(unit, group, manager.greatPersonPointsCounter[name], snapshot.getPointsRequiredForGreatPerson(name),
                    sources.sumOf { it.points }, sources)
            }
            PeopleCatalog.Group.Combat -> Person(unit, group, manager.greatGeneralPointsCounter[name],
                manager.pointsForNextGreatGeneralCounter[name].takeIf { it > 0 } ?: startingCombatGoal, 0, emptyList())
            PeopleCatalog.Group.Faith -> Person(unit, group, religion.storedFaith, religion.faithForNextGreatProphet(),
                civ.stats.statsForNextTurn.faith.roundToInt(), emptyList())
        }
    }

    private fun refresh() {
        val scrollOffset = (rosterScroll?.scrollX ?: 0f) / p(1f)
        featured.clearChildren()
        roster.clearChildren()
        val person = selected ?: run {
            featured.add(HudStyle.label("Unavailable", 20f, HudStyle.woodQuiet)).grow()
            return
        }
        val board = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
            pad(p(20f))
            add(catalog.ring(person.unit, 262f, person.have, person.need)).size(p(262f)).padLeft(p(12f)).padRight(p(31f))
            add(featuredWords(person)).width(p(330f)).minWidth(0f).fillY().padRight(p(12f))
            add(deeds(person)).grow().minWidth(0f)
            val sources = if (person.sources.isNotEmpty()) person.sources else suggestedSources(person)
            if (sources.isNotEmpty()) {
                add(sourceWell(sources, person.sources.isNotEmpty())).width(p(if (person.sources.isEmpty()) 418f else 382f))
                    .minWidth(0f).fillY().padLeft(p(13f))
            }
        }
        featured.add(board).growX().height(p(322f)).minWidth(0f).padLeft(p(14f)).padRight(p(14f)).bottom()

        val groups = Table().apply { top().left() }
        // Keep the original seven-column proportions. Rulesets with more people can scroll the extra medallions.
        for ((group, members) in people.groupBy { it.group }) {
            val body = Table().apply { top().left() }
            if (groups.hasChildren()) groups.add(ImageGetter.getDot(Color.valueOf("#8f816355")))
                .width(p(1f)).height(p(355f)).top()
            val heading = Table().apply {
                background = prototypePatch("strip")
                val caption = tidyEffects(listOf(group.heading)).singleOrNull() ?: group.heading
                add(HudStyle.label(caption.uppercase(), 15f, HudStyle.woodText,
                    medium = true, translate = false)).pad(0f, p(5f), 0f, p(5f)).growX().actor.setAlignment(Align.center)
            }
            val column = p((1552f - 2f) / 7f)
            body.add(heading).colspan(members.size).growX().height(p(27f)).row()
            for (member in members) body.add(personColumn(member)).width(column).height(p(310f)).padTop(p(19f))
            groups.add(body).top()
        }
        val scroll = Across(groups, scrollOffset)
        rosterScroll = scroll
        roster.add(scroll).grow().minWidth(0f).padTop(p(19f))
    }

    private fun featuredWords(person: Person) = Table().apply {
        top().left().padTop(p(52f))
        val name = HudStyle.label(person.unit.name.tr(hideIcons = true), 32f, HudStyle.woodText, medium = true, translate = false)
            .apply { wrap = true; this.name = "people-featured-name" }
        add(name).growX().left().row()
        person.turns?.let {
            add(HudStyle.label(if (it == 1) "1 turn".tr() else "[${it.tr()}] turns".tr(),
                46f, medium = true, translate = false)).growX().left().padTop(p(4f)).row()
        }
        add(HudStyle.label(pointsText(person, true), 19f, translate = false))
            .left().padTop(p(if (person.turns == null) 18f else 8f)).row()
        val gain = if (person.rate != 0) eachTurn(person.rate) else person.unit.uniqueObjects
            .firstOrNull { it.type == UniqueType.GreatPersonFromCombat }?.text?.tr(hideIcons = true)
        if (gain != null) add(HudStyle.label(gain, 17f, HudStyle.woodQuiet, translate = false).apply { wrap = true })
            .growX().left().padTop(p(5f)).row()
        onActivation { civilopedia(person.unit.makeLink()) }
        hover(this, "Civilopedia")
    }

    private fun personColumn(person: Person) = Table().apply {
        top()
        add(catalog.ring(person.unit, 184f, person.have, person.need)).size(p(184f)).padTop(p(22f)).row()
        add(HudStyle.label(person.unit.name.tr(hideIcons = true), 19f,
            if (person == selected) HudStyle.gold else HudStyle.text, medium = true, translate = false).apply {
            wrap = true
            setAlignment(Align.center)
        }).growX().pad(p(13f), p(9f), 0f, p(9f)).row()
        add(HudStyle.label(pointsText(person, false), 17f, translate = false)).padTop(p(5f)).row()
        if (person.rate != 0) add(HudStyle.label(eachTurn(person.rate), 15.5f, HudStyle.quiet, translate = false)).padTop(p(4f))
        name = "people-progress-${person.unit.name}"
        onActivation { selected = person; refresh() }
        onRightClick { civilopedia(person.unit.makeLink()) }
    }

    private fun deeds(person: Person) = Well().apply {
        pad(p(14f), p(20f), p(14f), p(20f))
        val rows = Table().apply { defaults().growX() }
        for (deed in catalog.deeds(person.unit)) rows.add(deedRow(deed, 92f, false)).minHeight(p(110f)).padBottom(p(10f)).row()
        add(Scroll(rows)).grow().minSize(0f)
    }

    private fun sourceWell(sources: List<Source>, current: Boolean) = Well().apply {
        pad(p(16f), p(18f), p(16f), p(18f)).top()
        add(HudStyle.label((if (current) "Where it comes from" else "What brings one").tr().uppercase(),
            15f, HudStyle.woodQuiet, medium = true, translate = false)).growX().left().padBottom(p(7f)).row()
        val rows = Table().apply { top() }
        for (source in sources) {
            val words = Table().apply {
                add(HudStyle.label(source.name.tr(hideIcons = true), 18f, translate = false).apply { setEllipsis(true) })
                    .growX().left()
                val amount = source.points.takeIf { it != 0 }?.toStringSigned().orEmpty()
                add(HudStyle.label(amount, 17f, medium = true, translate = false)).right().row()
                add(wordsLine(source.detail, 15.5f, HudStyle.quiet)).growX().minWidth(0f).colspan(2).left()
            }
            val row = Table()
            source.image?.let { name ->
                row.add(Thing.create(source.imageKind, name, 65f)).size(p(65f)).padRight(p(14f))
                if (source.imageKind == Thing.Kind.Building)
                    row.onActivation { civ.gameInfo.ruleset.buildings[name]?.let { civilopedia(it.makeLink()) } }
            }
            row.add(words).growX()
            rows.add(row).growX().padBottom(p(12f)).row()
        }
        add(Scroll(rows)).grow().minSize(0f)
    }

    private fun suggestedSources(person: Person): List<Source> {
        val rules = civ.gameInfo.ruleset
        val capital = civ.cities.firstOrNull { it.isCapital() } ?: return emptyList()
        if (person.group == PeopleCatalog.Group.Combat) return emptyList()
        val name = person.unit.name
        val pantheon = person.group == PeopleCatalog.Group.Faith && civ.religionManager.religion == null
        val buildings = rules.buildings.values.asSequence()
            .filter { it.uniqueTo == null || it.uniqueTo == civ.civName }
            .filter { civ.getEquivalentBuilding(it.name).name == it.name }
            .mapNotNull { building ->
                val points = if (person.group == PeopleCatalog.Group.Faith) building[Stat.Faith].roundToInt()
                    else building.greatPersonPoints[name]
                if (points <= 0) return@mapNotNull null
                val tech = building.requiredTech
                val status = when {
                    civ.cities.any { it.cityConstructions.isBuilt(building.name) } -> "Built".tr()
                    tech != null && !civ.tech.isResearched(tech) -> "Requires [${tech}]".tr(hideIcons = true)
                    building.isBuildable(capital.cityConstructions) -> "[${capital.name}] can build it now".tr(hideIcons = true)
                    else -> return@mapNotNull null
                }
                Source(building.name, points, status, image = building.name)
            }.take(if (pantheon) 2 else 3).toList()
        if (!pantheon) return buildings
        val price = civ.religionManager.faithForPantheon()
        return buildings + Source("Pantheon", 0, "Costs [${price.tr()}] faith".tr(), Thing.Kind.Religion, "Pantheon")
    }

    private fun pointsText(person: Person, includeUnit: Boolean): String {
        val have = person.have.tr()
        val need = person.need?.tr() ?: return "[$have] points".tr()
        return when {
            person.group == PeopleCatalog.Group.Faith -> "[$have] of [$need] faith".tr()
            includeUnit -> "[$have] of [$need] points".tr()
            else -> "[$have] of [$need]".tr()
        }
    }

    private fun eachTurn(amount: Int) = "[${amount.toStringSigned()}] each turn".tr()
}

/** The cap on shown deeds keeps the tray compact; Civilopedia keeps all unit abilities reachable. */
internal class FreeGreatPeopleDesk(
    private val world: WorldScreen,
    private val civ: Civilization,
    private val close: () -> Unit,
    private val onChoose: (BaseUnit) -> Unit,
    private val civilopedia: (String) -> Unit,
) : Table() {
    private val catalog = PeopleCatalog(civ)
    private val content = Table()
    private val choice = Table()
    private val medals = LinkedHashMap<BaseUnit, Stack>()
    private var selected: BaseUnit? = null
    private var message: String? = null

    init {
        setFillParent(true)
        val desk = Screen("A free great person", Material.GreenLeather, strip = strip(world, civ)) { close() }
        add(desk).grow()
        desk.contents.add(content).grow().minWidth(0f)
        keyShortcuts.add(KeyCharAndCode.BACK) { close() }
        keyShortcuts.add(KeyboardBinding.Civilopedia) { selected?.let { civilopedia(it.makeLink()) } }
        refresh()
    }

    fun showError(words: String, reselect: Boolean) {
        if (reselect) selected = null
        message = words
        refresh()
    }

    private fun refresh() {
        content.clearChildren()
        medals.clear()
        val options = civ.greatPeople.getFreeGreatPersonOptions()
        val roster = Table().apply { top() }
        for (unit in catalog.units()) {
            val reason = unavailableReason(unit, options)
            val slot = Stack().apply {
                touchable = Touchable.enabled
                name = "people-pick-${unit.name}"
                medals[unit] = this
                if (reason != null) setBlockedReason(reason)
                else {
                    onActivation {
                        selected = unit.takeUnless { selected == it }
                        message = null
                        updateSelection()
                    }
                    onDoubleClick { choose(unit) }
                    onRightClick { civilopedia(unit.makeLink()) }
                }
            }
            val tile = Table().apply { top() }
            tile.add(slot).growX().height(p(235f)).padTop(p(10f)).row()
            for ((index, deed) in catalog.deeds(unit).take(2).withIndex()) tile.add(deedRow(deed, 64f, true))
                .growX().height(p(173f)).pad(if (index == 0) p(14f) else 0f, p(10f), 0f, p(10f)).row()
            roster.add(tile).width(p(1552f / 7f)).top()
        }
        content.add(Across(roster)).grow().minSize(0f).padTop(p(27f)).row()
        content.add(choice).growX().minWidth(0f).height(p(82f)).pad(p(4f), p(14f), p(12f), p(14f))
        updateSelection()
    }

    private fun unavailableReason(unit: BaseUnit?, options: Set<BaseUnit>) = when {
        options.isEmpty() -> "There is no free great person to choose right now"
        unit == null -> "Choose one first"
        unit !in options -> "Already chosen before - you get another one once you had each of them"
        else -> null
    }

    private fun choose(unit: BaseUnit) {
        if (!world.canChangeState) {
            showError(GUI.getChangeStateProblem() ?: GUI.notYourTurn, reselect = false)
            return
        }
        onChoose(unit)
    }

    private fun updateSelection() {
        val options = civ.greatPeople.getFreeGreatPersonOptions()
        for ((unit, slot) in medals) {
            val disabled = unavailableReason(unit, options)
            slot.clearChildren()
            slot.add(Table().apply {
                add(Medal(unit.name.tr(hideIcons = true), catalog.round(unit, 176f, disabled != null), 176f,
                    held = selected == unit, reason = disabled) {}.apply { touchable = Touchable.disabled })
                    .growX().top()
            }.apply { top(); touchable = Touchable.disabled })
        }
        val chosen = selected
        val bar = ChoiceBar(
            empty = message ?: "Choose a free great person", button = chosen?.let { "Choose [${it.name}]" } ?: "Choose",
            why = if (!world.canChangeState) GUI.getChangeStateProblem() else unavailableReason(chosen, options),
            title = chosen?.name?.tr(hideIcons = true),
            details = message?.let { listOf(it.tr()) } ?: chosen?.let { catalog.deeds(it).map { deed -> deed.heading.tr(hideIcons = true) } }.orEmpty(),
            picture = chosen?.let { catalog.round(it, 66f) },
            tone = KeyTone.Blue, buttonName = "people-confirm"
        ) { chosen?.let(::choose) }
        bar.actionButton.style.disabledFontColor = HudStyle.quiet
        choice.clearChildren()
        choice.add(bar).grow().minWidth(0f)
    }
}

private fun deedRow(deed: PeopleCatalog.Deed, size: Float, vertical: Boolean): Table {
    val alignment = if (vertical) Align.center else Align.left
    val words = Table().apply {
        val title = HudStyle.label(deed.heading.tr(hideIcons = true), if (vertical) 16f else 19f,
            medium = !vertical, translate = false).apply { wrap = true; setAlignment(alignment) }
        add(title).growX().minWidth(0f).row()
        add(wordsLine(deed.detail, 15.5f, HudStyle.quiet, alignment)).growX().minWidth(0f).padTop(p(3f))
    }
    val path = deed.kind.icon(deed.image)
    val fallback = Thing.relief(deed.kind, deed.image) ?: ImageGetter.getDrawable(path)
    val picture = Round(Thing.painting(deed.kind, deed.image), fallback, size)
    return Table().apply {
        top()
        add(picture).size(p(size)).padBottom(if (vertical) p(8f) else 0f).padRight(if (vertical) 0f else p(16f))
        if (vertical) row()
        add(words).growX().minWidth(0f)
        touchable = Touchable.disabled
    }
}
