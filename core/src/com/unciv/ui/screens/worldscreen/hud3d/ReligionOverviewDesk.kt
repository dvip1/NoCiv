package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.Constants
import com.unciv.models.Religion
import com.unciv.models.ruleset.Belief
import com.unciv.models.ruleset.BeliefType
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.popups.Popup
import com.unciv.ui.screens.overviewscreen.EmpireOverviewScreen
import com.unciv.view.CivView
import kotlin.math.roundToInt

internal class ReligionOverviewDesk(
    private val screen: EmpireOverviewScreen,
    viewingPlayer: CivView,
    selectedReligion: String?,
    private val onSelect: (String) -> Unit,
) : Table() {
    private val civ = viewingPlayer.getCiv()
    private val manager = civ.religionManager
    private val religions = civ.gameInfo.civilizations.mapNotNull { it.religionManager.religion }
        .sortedBy { it.foundingTurn }
    private var selected = religions.firstOrNull { it.name == selectedReligion }
        ?: manager.religion?.let { own -> religions.firstOrNull { it.name == own.name } }
        ?: religions.firstOrNull()
    // Per-city information is never inferred from the public, world-wide totals.
    private val visibleCities = civ.gameInfo.getCities().filter { city ->
        city.civ == civ || civ.isSpectator || city.getCenterTile().isVisible(civ)
    }.toList()
    private val desk: Screen

    init {
        setFillParent(true)
        val side = if (manager.canGenerateProphet(ignoreFaithAmount = true)) {
            Amount(YieldIcon.Faith, "Great Prophet at [${manager.faithForNextGreatProphet().plus(1).tr()}]".tr(), 22f)
        } else Amount(YieldIcon.Faith, manager.storedFaith.tr(), 22f)
        side.name = "religion-overview-details"
        side.onActivation(::showStatus)
        val faithRate = civ.stats.statsForNextTurn.faith.roundToInt()
        hover(side, "You have [${manager.storedFaith.tr()}], and [${faithRate.tr()}] more each turn".tr())
        desk = Screen("The religions of the world", Material.BrownLeather, side = side, strip = religionStrip(civ)) {
            screen.game.popScreen()
        }
        add(desk).grow()
        rebuild()
    }

    fun selectReligion(name: String) {
        val religion = religions.firstOrNull { it.name == name } ?: return
        selected = religion
        onSelect(name)
        rebuild()
    }

    private fun rebuild() {
        val active = selected
        desk.contents.clearChildren()
        if (active == null) {
            desk.contents.add(Board().apply {
                add(HudStyle.label("No religion has been founded", 22f, HudStyle.woodText))
                    .pad(p(24f))
            }).expand()
            return
        }

        desk.contents.add(shares()).growX().height(p(76f)).pad(p(14f), p(14f), p(12f), p(14f)).row()
        val pages = Table()
        pages.add(open(active)).grow().minSize(0f)
        val other = religions.filter { it != active }
        if (other.isNotEmpty()) {
            val rail = Table().apply {
                top()
                for (religion in other) {
                    add(small(religion)).growX().height(p(318f)).padBottom(p(14f)).row()
                }
            }
            pages.add(Scroll(rail)).width(p(558f)).growY().minHeight(0f).padLeft(p(14f))
        }
        desk.contents.add(pages).grow().minSize(0f).pad(0f, p(14f), p(9f), p(14f))
    }

    private fun shares(): Table = Board().apply {
        pad(p(9f))
        val shownPopulation = visibleCities.sumOf { it.population.population }
        if (shownPopulation == 0) {
            add(HudStyle.label("No visible cities", 18f, HudStyle.woodQuiet)).growX()
            return@apply
        }
        val faithTotals = religions.map { religion -> religion to visibleCities.sumOf { it.religion.getFollowersOf(religion.name) } }
            .filter { (_, followers) -> followers > 0 }
        val unaffiliated = (shownPopulation - faithTotals.sumOf { it.second }).coerceAtLeast(0)
        val divisions = faithTotals +
            if (unaffiliated > 0) listOf(null to unaffiliated) else emptyList()
        val distribution = Table()
        val available = (1506f - (divisions.size - 1) * 6f).coerceAtLeast(0f)
        val shares = divisions.map { (_, followers) -> available * followers / shownPopulation }
        val minimum = if (divisions.size <= 12) 36f else 18f
        val total = shares.sumOf { it.coerceAtLeast(minimum).toDouble() }.toFloat()
        for ((index, pair) in divisions.withIndex()) {
            val (religion, followers) = pair
            val width = shares[index].coerceAtLeast(minimum) * available / total
            val percent = (100f * followers / shownPopulation).roundToInt().tr()
            val well = Well(material(religion), plain = true).apply {
                pad(0f, p(6f), 0f, p(6f))
                if (religion != null) {
                    if (width >= 90f) add(religionSign(religion.getIconName(), 42f)).size(p(42f)).padRight(p(10f))
                    onActivation { selectReligion(religion.name) }
                }
                if (width >= 34f) add(HudStyle.label("$percent%", 20f, medium = true, translate = false))
                val religionName = religion?.getReligionDisplayName() ?: "No religion"
                hover(this, "[${religionName.tr(hideIcons = true)}]: [${followers.tr()}] of [${shownPopulation.tr()}] people in visible cities".tr())
            }
            distribution.add(well).width(p(width)).growY()
            if (index != divisions.lastIndex) distribution.add().width(p(6f))
        }
        add(distribution).grow().minSize(0f)
    }

    private fun open(religion: Religion): Board = Board().apply {
        pad(p(9f))
        add(heading(religion, expanded = true)).growX().height(p(142f)).row()

        val beliefs = Table().apply {
            top()
            for (belief in religion.getAllBeliefsOrdered()) {
                add(beliefRow(belief)).growX().minWidth(0f).height(p(83f)).row()
            }
        }
        add(Scroll(beliefs)).grow().minSize(0f).pad(p(10f), p(16f), p(0f), p(16f)).row()

        val grouped = visibleCities.filter { it.religion.getMajorityReligion()?.name == religion.name }.groupingBy { it.civ }.eachCount()
        if (grouped.isNotEmpty()) {
            val groups = Table().apply { left() }
            for ((owner, count) in grouped) {
                groups.add(Nation(owner.nation, 32f)).size(p(32f)).padRight(p(8f))
                groups.add(HudStyle.label(if (owner == civ) "Your cities" else owner.civName, 17f))
                groups.add(HudStyle.label(count.tr(), 17f, medium = true, translate = false)).pad(p(0f), p(7f), p(0f), p(28f))
            }
            add(ImageGetter.getDot(Hud3D.line)).growX().height(p(1f)).pad(p(0f), p(16f), p(2f), p(16f)).row()
            add(Across(groups)).growX().height(p(52f)).pad(p(0f), p(16f), p(0f), p(16f))
        }
    }

    private fun small(religion: Religion): Board = Board().apply {
        name = "religion-overview-${religion.name}"
        pad(p(9f))
        top()
        add(heading(religion, expanded = false)).growX().height(p(112f)).row()
        val beliefs = religion.getAllBeliefsOrdered().toList()
        val rail = Table().apply {
            top()
            for (index in 0 until maxOf(5, beliefs.size)) {
                val belief = beliefs.getOrNull(index)
                val spot = Table().apply {
                    top()
                    val sign = if (belief == null) religionHollow() else beliefPortrait(belief, 76f)
                    add(sign).size(p(76f)).row()
                    if (belief != null) {
                        val title = HudStyle.label(belief.name, 15.5f, medium = true)
                        title.setAlignment(Align.center)
                        title.wrap = true
                        add(title).width(p(98f)).padTop(p(8f))
                        hover(this, beliefWords(belief).joinToString("\n"))
                    }
                }
                add(spot).width(p(106f)).top()
            }
        }
        add(Across(rail)).grow().minSize(0f).padTop(p(22f))
        onActivation { selectReligion(religion.name) }
    }

    private fun heading(religion: Religion, expanded: Boolean): Table = Well(material(religion), plain = true).apply {
        val size = if (expanded) 118f else 90f
        pad(0f, p(16f), 0f, p(18f))
        add(religionSign(religion.getIconName(), size)).size(p(size)).padRight(p(if (expanded) 18f else 12f))
        add(Table().apply {
            left()
            val title = HudStyle.label(religion.getReligionDisplayName().tr(hideIcons = true),
                if (expanded) 33f else 24f, medium = true, translate = false)
            title.setEllipsis(true)
            hoverIfCut(title)
            add(title).growX().minWidth(0f).left().row()
            val owner = religion.foundingCiv
            add(Table().apply {
                left()
                if (owner == civ || civ.knows(owner) || civ.isSpectator) {
                    val badgeSize = if (expanded) 42f else 34f
                    add(Nation(owner.nation, badgeSize)).size(p(badgeSize)).padRight(p(10f))
                }
                val founder = when {
                    owner == civ -> "Yours"
                    civ.knows(owner) || civ.isSpectator -> owner.civName
                    else -> Constants.unknownNationName
                }
                add(Table().apply {
                    add(HudStyle.label(founder.tr(hideIcons = true, hideStats = true), 17f, translate = false).apply {
                        setEllipsis(true); hoverIfCut(this)
                    }).growX().minWidth(0f).left().row()
                    if (expanded && religion.isMajorReligion()) {
                        val holyCity = owner.religionManager.getHolyCity()
                        if (holyCity != null) {
                            val city = if (civ.hasExplored(holyCity.getCenterTile()) || civ.isSpectator)
                                "Holy city [${holyCity.name}]".tr(hideIcons = true) else "You have not seen its holy city".tr()
                            add(HudStyle.label(city, 14.5f, translate = false).apply {
                                setEllipsis(true); hoverIfCut(this)
                            }).growX().minWidth(0f).left()
                        }
                    }
                }).growX().minWidth(0f)
            }).growX().minWidth(0f).left().padTop(p(7f))
        }).growX().minWidth(0f).padRight(p(8f))

        val religionManager = religion.foundingCiv.religionManager
        add(Table().apply {
            val cities = religionManager.numberOfCitiesFollowingThisReligion()
            val people = religionManager.numberOfFollowersFollowingThisReligion("in all cities")
            if (expanded) {
                add(total(cities, if (cities == 1) "city" else "cities")).padRight(p(38f))
                add(total(people, if (people == 1) "follower" else "followers")).padRight(p(12f))
            } else {
                add(HudStyle.label(if (cities == 1) "1 city".tr() else "[$cities] cities".tr(), 17f, translate = false)).right().row()
                add(HudStyle.label(if (people == 1) "1 follower".tr() else "[$people] followers".tr(), 17f, translate = false)).right()
            }
        }).right()
    }

    private fun total(number: Int, title: String) = Table().apply {
        add(HudStyle.label(number.tr(), 40f, medium = true, translate = false)).row()
        add(HudStyle.label(title, 17f))
    }

    private fun beliefRow(belief: Belief) = Table().apply {
        add(beliefPortrait(belief, 70f)).size(p(70f)).padRight(p(18f))
        val lines = beliefWords(belief)
        add(Table().apply {
            left()
            val title = HudStyle.label(belief.name, 18f, HudStyle.woodText, medium = true).apply {
                setEllipsis(true)
                hoverIfCut(this)
            }
            add(title).growX().left().row()
            add(wordsLine(lines.firstOrNull().orEmpty(), 17f, HudStyle.woodQuiet))
                .growX().minWidth(0f).left().padTop(p(3f))
        }).growX().minWidth(0f)
        val type = when (belief.type) {
            BeliefType.Pantheon -> "Its pantheon"
            BeliefType.Founder -> "For its founder"
            BeliefType.Follower -> "For its cities"
            BeliefType.Enhancer -> "For spreading it"
            else -> belief.type.name
        }
        add(HudStyle.label(type, 15.5f, HudStyle.woodQuiet)).padLeft(p(8f)).right()
        onActivation { screen.openCivilopedia(belief.makeLink()) }
        if (lines.size > 1) hover(this, lines.joinToString("\n"))
    }

    private fun showStatus() {
        Popup(screen).apply {
            val remaining = if (civ.shouldHideCivCount()) "?" else manager.remainingFoundableReligions().tr()
            add(HudStyle.label("Religions to be founded: [$remaining]", 21f, medium = true)).pad(p(10f)).row()
            if (!civ.shouldHideCivCount()) {
                for ((caption, count) in manager.remainingFoundableReligionsBreakdown()) {
                    add(HudStyle.label("${caption.tr()}  ${count.tr()}", 16f, translate = false)).left().pad(p(4f)).row()
                }
            }
            if (manager.canGenerateProphet(ignoreFaithAmount = true)) {
                val caption = "Minimal Faith required for\nthe next [great prophet equivalent]:"
                    .fillPlaceholders(manager.getGreatProphetEquivalent()!!.name).tr()
                add(HudStyle.label("$caption  ${manager.faithForNextGreatProphet().plus(1).tr()}", 16f, translate = false))
                    .left().pad(p(4f)).row()
            }
            add(HudStyle.label("Religious status:".tr() + " " + manager.religionState.name.tr(),
                16f, translate = false)).left().pad(p(4f)).row()
            addCloseButton()
            open()
        }
    }

    private fun material(religion: Religion?): Material = when (religion?.getIconName()) {
        "Shinto" -> Material.RedEnamel
        "Islam" -> Material.GreenEnamel
        "Christianity" -> Material.BlueEnamel
        null -> Material.Leather
        else -> listOf(Material.BlueEnamel, Material.RedEnamel, Material.GreenEnamel, Material.VioletEnamel)[
            religions.indexOf(religion).coerceAtLeast(0) % 4]
    }

    private fun p(size: Float) = HudStyle.points(size)
}
