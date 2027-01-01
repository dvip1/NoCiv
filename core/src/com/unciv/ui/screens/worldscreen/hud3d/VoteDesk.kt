package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.logic.civilization.Civilization
import com.unciv.models.translations.tr
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onDoubleClick
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.worldscreen.WorldScreen

/** A secret ballot shows public alliances only. Completed results use the same votes as the original report. */
internal class VoteDesk(
    private val world: WorldScreen?,
    private val viewer: Civilization,
    private val results: Map<String, String?>? = null,
    private val outcome: String? = null,
    private val showDetails: (() -> Unit)? = null,
    private val onClose: () -> Unit,
    private val cast: (String?) -> Unit,
) : Table() {
    private val gameInfo = viewer.gameInfo
    private val choices = viewer.diplomacyFunctions.getKnownCivsSorted(false).toList()
    private val buildingAndOwner = viewer.victoryManager.getUNBuildingAndOwnerNames()
    private val rows = Table()
    private val controls = Table()
    private val viewingResults = results != null
    private var selected: Civilization? = null
    private val rowScroll = Scroll(rows)

    init {
        setFillParent(true)
        val title = if (viewingResults) "Diplomatic voting results" else "Who shall lead the world?"
        val extra = showDetails?.let { Disc("more-blue", 32f, "OtherIcons/MenuIcon", "Voting details", action = it) }
        val desk = Screen(title, Material.GreenLeather, side = extra, strip = world?.let { victoryStrip(it, viewer) }, onClose = onClose)
        val divider = ImageGetter.getWhiteDot().apply { color = Color.valueOf("#c0a770") }
        desk.contents.add(rowScroll).minSize(0f).grow().pad(p(18f), p(22f), p(20f), p(14f))
        desk.contents.add(divider).width(p(5f)).fillY().pad(p(18f), 0f, p(20f), 0f)
        desk.contents.add(goal()).width(p(346f)).growY()
        desk.contents.row()
        desk.contents.add(controls).growX().colspan(3).height(p(104f)).pad(p(5f), p(34f), p(6f), p(25f))
        add(desk).grow()
        rebuild()
    }

    private fun goal() = Table().apply {
        top()
        add(Thing.create(Thing.Kind.Victory, "Diplomatic", 168f)).size(p(168f)).padTop(p(113f)).row()
        if (viewingResults || !viewer.shouldHideCivCount()) {
            val count = gameInfo.civilizations.count { !it.isBarbarian && !it.isSpectator && !it.isDefeated() } +
                if (buildingAndOwner.second != null) 1 else 0
            val needed = viewer.victoryManager.votesNeededForDiplomaticVictory()
            add(HudStyle.label("[$needed] of [$count] votes", 30f, medium = true)).padTop(p(25f)).row()
            add(HudStyle.label("make a world leader", 18f, HudStyle.woodQuiet)).padTop(p(5f)).row()
        }
    }

    private fun rebuild() {
        val scroll = rowScroll.scrollY
        rows.clearChildren()
        rows.top().left()
        val eligible = if (viewingResults) {
            gameInfo.getCivsSorted(civToSortFirst = viewer).filter { it.isMajorCiv && (it == viewer || viewer.knows(it) ||
                viewer.isSpectator || results.orEmpty().containsValue(it.civID)) }.toList()
        } else listOf(viewer) + choices
        val publicAllies = viewer.diplomacyFunctions.getKnownCivsSorted().filter { it.isCityState && it.allyCiv != null }
        val published = results.orEmpty()
        for (empire in eligible) {
            val stones = if (viewingResults) published.keys.asSequence()
                .filter { published[it] == empire.civID }
                .mapNotNull(gameInfo::getCivilizationOrNull)
                .flatMap { vote -> List(if (vote.civID == buildingAndOwner.second) 2 else 1) { vote }.asSequence() }.toList()
            else publicAllies.filter { it.allyCiv == empire }.toList()
            val own = if (!viewingResults && selected == empire) List(if (viewer.civID == buildingAndOwner.second) 2 else 1) { viewer }
                else emptyList()
            rows.add(voter(empire, stones + own)).height(p(112f)).growX().row()
        }
        if (viewingResults) {
            val abstained = published.filterValues { it == null }.keys.mapNotNull(gameInfo::getCivilizationOrNull)
                .filter { it == viewer || viewer.knows(it) || viewer.isSpectator }
            if (abstained.isNotEmpty()) rows.add(text("Abstained".tr() + " · " + abstained.joinToString(", ") { it.civName.tr(hideIcons = true) },
                16f, true)).growX().height(p(42f)).row()
        }
        rowScroll.layout()
        rowScroll.scrollY = scroll
        rebuildControls()
    }

    private fun voter(empire: Civilization, votes: List<Civilization>) = Table().apply {
        name = "vote-civ-${empire.civName}"
        left()
        val chosen = empire == selected
        val selectable = !viewingResults && empire != viewer
        if (chosen) background = materialPatch(Material.GreenEnamel, "inlay")
        add(Nation(empire.nation, 72f)).size(p(72f)).padRight(p(18f)).padLeft(p(6f))
        val count = if (votes.size == 1) "[1] vote" else "[${votes.size}] votes"
        add(Table().apply {
            left()
            add(text((if (empire == viewer) "You" else empire.civName).tr(hideIcons = true), 23f)).growX().row()
            add(text(count.tr(), 16.5f, true)).growX()
        }).width(p(195f))
        val track = Table().apply {
            background = ImageGetter.getWhiteDotDrawable().tint(Color.valueOf("#8f816355"))
            setSize(p(1100f), p(2f))
        }
        val stones = Table().apply {
            left()
            for (voter in votes) {
                val name = voter.civName
                val icon: Actor = if (voter.isCityState) {
                    Thing.create(Thing.Kind.CityState, voter.cityStateType.name, 63f)
                } else Nation(voter.nation, 63f)
                add(Table().apply {
                    add(icon).size(p(63f)).row()
                    add(text(name.tr(hideIcons = true), 14.5f, true, Align.center)).width(p(89f)).height(p(30f))
                }).width(p(92f))
            }
        }
        val band = com.badlogic.gdx.scenes.scene2d.ui.Stack().apply {
            add(Table().apply { add(track).growX().height(p(2f)).padBottom(p(23f)) })
            add(Across(stones))
            if (votes.isEmpty()) touchable = Touchable.disabled
        }
        add(band).grow().minSize(0f).padLeft(p(9f))
        if (selectable) {
            touchable = Touchable.enabled
            val pick: () -> Unit = {
                selected = empire.takeUnless { empire == selected }
                rebuild()
            }
            onActivation(action = pick)
            if (votes.isNotEmpty()) band.onActivation(action = pick)
            onDoubleClick { cast(empire.civID) }
        }
    }

    private fun rebuildControls() {
        controls.clearChildren()
        val (building, owner) = buildingAndOwner
        val builder = gameInfo.getCivilizationOrNull(owner ?: "")
        val publicBuilder = builder?.takeIf { it == viewer || viewer.knows(it) || viewer.isSpectator }
        val explanation = if (viewingResults) outcome.orEmpty().tr(hideIcons = true)
        else buildString {
            append("City-states vote for their ally. Empires vote in secret.".tr())
            if (publicBuilder != null && building != null) {
                append('\n')
                append("[${publicBuilder.civName}] built [$building], so its vote counts twice.".tr(hideIcons = true))
            }
        }
        controls.add(text(explanation, 17f, true)).grow().minWidth(0f).padRight(p(22f))
        if (viewingResults) {
            controls.add(Key("Continue", large = true, action = { cast(null) }).apply {
                keyShortcuts.add(KeyCharAndCode.SPACE) { cast(null) }
            }).width(p(166f)).height(p(48f))
        } else {
            controls.add(Key("Vote for nobody", KeyTone.Dark, large = true) { cast(null) }
                .apply { name = "vote-abstain" }).height(p(48f)).padRight(p(15f))
            val choice = selected
            val label = choice?.let { "Vote for [${it.civName}]".tr(hideIcons = true) } ?: "Vote".tr()
            controls.add(Key(label,
                large = true, reason = if (choice == null) "Choose an empire first" else null, translate = false) {
                choice?.let { cast(it.civID) }
            }.apply { name = "vote-confirm" }).minWidth(p(106f)).height(p(48f))
        }
    }

    private fun text(words: String, size: Float, quiet: Boolean = false, align: Int = Align.left) =
        HudStyle.label(words, size, if (quiet) HudStyle.woodQuiet else HudStyle.text, medium = !quiet, translate = false)
            .apply { wrap = true; setAlignment(align) }

    private fun p(value: Float) = HudStyle.points(value)
}
