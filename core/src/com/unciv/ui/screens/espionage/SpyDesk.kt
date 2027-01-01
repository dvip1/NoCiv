package com.unciv.ui.screens.espionage

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.Scaling
import com.unciv.GUI
import com.unciv.logic.city.City
import com.unciv.models.Spy
import com.unciv.models.SpyAction
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.translations.tr
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onRightClick
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.popups.ConfirmPopup
import com.unciv.ui.screens.worldscreen.hud3d.Heading
import com.unciv.ui.screens.worldscreen.hud3d.HoverCard
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle
import com.unciv.ui.screens.worldscreen.hud3d.InterfaceArt
import com.unciv.ui.screens.worldscreen.hud3d.Key
import com.unciv.ui.screens.worldscreen.hud3d.KeyTone
import com.unciv.ui.screens.worldscreen.hud3d.Material
import com.unciv.ui.screens.worldscreen.hud3d.Nation
import com.unciv.ui.screens.worldscreen.hud3d.Screen
import com.unciv.ui.screens.worldscreen.hud3d.Scroll
import com.unciv.ui.screens.worldscreen.hud3d.Thing
import com.unciv.ui.screens.worldscreen.hud3d.TopStrip
import com.unciv.ui.screens.worldscreen.hud3d.Well
import com.unciv.ui.screens.worldscreen.hud3d.hoverCard
import com.unciv.ui.screens.worldscreen.hud3d.keyFace
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarResources
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarStats

/** Spies are letters on the desk. The list opposite holds the cities the player already knows. */
internal class SpyDesk(
    private val screen: EspionageScreen,
    private val knownCities: () -> Sequence<City>,
    private val onSpyOnMap: (Spy) -> Unit,
    private val onClose: () -> Unit,
) : Disposable {
    private val civ = screen.civInfo
    private val world = screen.worldScreen
    private val manager = civ.espionageManager
    private val empty = manager.spyList.isEmpty()
    private val deskPicture = if (empty) InterfaceArt.openPicture("empire/desk.jpg") else null
    private val letterPicture = if (!empty) InterfaceArt.openPicture("empire/letter.png") else null
    private val staff = Table().top()
    private val targets = Table().top()
    private val commands = Table()
    private val rosterScroll = Scroll(staff)
    private val targetsScroll = Scroll(targets)
    private var selectedSpy = manager.spyList.firstOrNull { it.isAlive() } ?: manager.spyList.firstOrNull()
    private var selectedCity = selectedSpy?.let { spy ->
        knownCities().filter { canSend(spy, it) }.minByOrNull {
            when {
                it.civ == civ -> 2
                it.civ.isCityState -> 1
                else -> 0
            }
        }
    }

    val actor = Screen("Spies", if (empty) Material.Leather else Material.Walnut, strip = TopStrip(
        world, WorldScreenTopBarStats(world.topBar), WorldScreenTopBarResources(world.topBar),
    ).apply { update(world.selectedCiv) }, onClose = onClose).apply {
        contents.add(if (empty) emptyDesk() else workingDesk()).grow().minSize(0f)
        setFillParent(true)
        name = "spy-desk"
    }

    private fun emptyDesk() = object : WidgetGroup() {
        private val background = deskPicture?.let { texture ->
            Table().apply {
                clip = true
                touchable = Touchable.disabled
                add(Image(texture).apply { setScaling(Scaling.fill) }).grow().minSize(0f)
            }
        }
        private val words = Table().apply {
            val firstEra = civ.gameInfo.ruleset.eras.values.sortedBy { it.eraNumber }.firstOrNull {
                it.hasUnique(UniqueType.OneTimeGlobalSpiesWhenEnteringEra)
            }
            val introduction = when (firstEra?.name) {
                null -> "No spies recruited"
                "Renaissance era" -> "Your first spy comes when any empire reaches the Renaissance."
                else -> "Your first spy comes when any empire reaches the [${firstEra.name}]."
            }
            add(HudStyle.label(introduction.tr(hideIcons = true), 30f, HudStyle.woodText, medium = true, translate = false)
                .apply { wrap = true })
                .growX().height(p(84f)).row()
            add().height(p(23f)).row()
            listOf(
                Triple(Thing.Kind.Tech, "Education", "Steals technologies"),
                Triple(Thing.Kind.CityState, "Cultured", "Wins city-states"),
                Triple(Thing.Kind.Building, "Constabulary", "Catches foreign spies"),
            ).forEach { (kind, icon, description) ->
                val feature = Table().apply {
                    add(Thing.create(kind, icon, 66f)).size(p(66f)).padRight(p(20f))
                    add(HudStyle.label(description, 21f, HudStyle.woodText, medium = true).apply { wrap = true }).growX()
                }
                add(feature).growX().height(p(86f)).row()
            }
        }

        init {
            if (background != null) addActor(background)
            addActor(words)
        }

        override fun layout() {
            background?.setBounds(0f, 0f, width, height)
            words.setBounds(width * (968f / 1550f), (height - p(669f)).coerceAtLeast(0f), width * (540f / 1550f), p(365f))
        }

    }

    private fun workingDesk() = object : WidgetGroup() {
        private val well = Well().apply {
            pad(p(2f))
            add(targetsScroll).grow().minSize(0f)
        }

        init {
            addActor(rosterScroll)
            addActor(well)
            addActor(commands)
            fill()
        }

        override fun layout() {
            val rightX = width * (662f / 1550f)
            val rightWidth = width * (876f / 1550f)
            rosterScroll.setBounds(width * (18f / 1550f), p(16f), width * (616f / 1550f), height - p(34f))
            well.setBounds(rightX, p(101f), rightWidth, height - p(119f))
            commands.setBounds(rightX, p(21f), rightWidth, p(54f))
        }
    }

    private fun fill() {
        val rosterPosition = rosterScroll.scrollY
        val citiesPosition = targetsScroll.scrollY
        staff.clearChildren()
        for ((index, spy) in manager.spyList.withIndex()) {
            val row = letterRow(spy).apply { name = "spy-letter-$index" }
            staff.add(row).height(p(170f)).growX().minWidth(0f)
                .padBottom(if (index == manager.spyList.lastIndex) 0f else p(17f)).row()
        }
        targets.clearChildren()
        val cities = knownCities().toList()
        addGroup("Steal technologies", cities.filter { it.civ != civ && !it.civ.isCityState })
        addGroup("Win a city-state", cities.filter { it.civ != civ && it.civ.isCityState })
        addGroup("Guard your cities", cities.filter { it.civ == civ })
        fillCommands()
        rosterScroll.validate()
        targetsScroll.validate()
        rosterScroll.scrollY = rosterPosition
        targetsScroll.scrollY = citiesPosition
    }

    private fun letterRow(spy: Spy) = Table().apply {
        val selected = selectedSpy === spy
        val primary = if (selected) HudStyle.boneText else HudStyle.woodText
        val secondary = if (selected) Color.valueOf("#685f4d") else HudStyle.woodQuiet
        if (selected) background = keyFace(KeyTone.Bone)
        pad(0f, p(16f), 0f, p(23f))

        val envelope = object : WidgetGroup() {
            private val image = letter()
            private val mark = spy.getCityOrNull()?.let { badge(it, 42f) }

            init {
                touchable = Touchable.disabled
                addActor(image)
                if (mark != null) addActor(mark)
            }

            override fun layout() {
                val letterHeight = (width * 142f / 216f).coerceAtMost(height)
                image.setBounds(0f, (height - letterHeight) / 2f, width, letterHeight)
                image.setOrigin(Align.center)
                if (selected) image.rotation = 2.5f
                mark?.setBounds(width - p(51f), (height + letterHeight) / 2f - p(51f), p(42f), p(42f))
            }
        }
        val names = Table().apply {
            val title = clippedLabel(spy.name, 25f, primary, medium = true)
            add(title).growX().minWidth(0f).left()
            add(rank(spy, selected)).right().row()
            val action = when (spy.action) {
                SpyAction.None -> "Waits for you"
                SpyAction.Moving -> "On the way"
                SpyAction.StealingTech -> "Steals a technology"
                SpyAction.RiggingElections -> "Rigs the election"
                SpyAction.CounterIntelligence -> "Catches foreign spies"
                else -> spy.action.displayString
            }
            val actColor = if (spy.action != SpyAction.None) primary else if (selected) Color.valueOf("#1d5078") else HudStyle.science
            add(HudStyle.label(action, 18f, actColor).apply { setEllipsis(true) })
                .colspan(2).growX().minWidth(0f).padTop(p(4f)).row()
            val location = spy.getCityOrNull()
            val here = when {
                location == null -> "In the hideout"
                spy.action == SpyAction.Moving -> "To [${location.name}]"
                else -> "In [${location.name}]"
            }
            add(clippedLabel(here.tr(hideIcons = true), 16f, secondary))
                .colspan(2).growX().minWidth(0f).padTop(p(2f)).row()
            val turns = spy.turnsRemainingForAction
            if (spy.action.showTurns && turns > 0) {
                add(HudStyle.label(turnsWords(turns), 16f, primary))
                    .colspan(2).left().padTop(p(9f)).row()
            }
        }
        val letterWidth = p(216f).coerceAtMost(screen.stage.width * .135f)
        add(envelope).size(letterWidth, p(142f)).padRight(p(28f))
        add(names).growX().minWidth(0f)
        touchable = Touchable.enabled
        onActivation {
            if (spy !== selectedSpy) {
                selectedSpy = spy
                selectedCity = null
                fill()
            }
        }
        onRightClick { if (moveProblem(spy) == null) onSpyOnMap(spy) }
    }

    private fun rank(spy: Spy, selected: Boolean) = Table().apply {
        val n = spy.getEffectiveRank()
        val colors = if (selected) RankPale else RankWood
        val color = colors[(n - 1).coerceIn(0, colors.lastIndex)]
        repeat(n.coerceAtMost(3)) {
            val icon = Image(InterfaceArt.icon("flat/other/Star") ?: ImageGetter.getDrawable("OtherIcons/Star"))
            icon.color = color
            add(icon).size(p(20f)).padLeft(p(4f))
        }
        if (n > 3) add(HudStyle.label(n.tr(), 16f, color, translate = false)).padLeft(p(4f))
        hoverCard(this) {
            val max = civ.gameInfo.ruleset.modOptions.constants.maxSpyRank
            HoverCard.of("Rank [$n] of [$max]. A higher rank works faster and is caught less often".tr())
        }
        touchable = Touchable.enabled
    }

    private fun addGroup(title: String, cities: List<City>) {
        if (cities.isEmpty()) return
        targets.add(Heading(title)).growX().height(p(27f)).row()
        for (city in cities) targets.add(target(city)).growX().minWidth(0f).height(p(54f)).row()
    }

    private fun target(city: City) = Table().apply {
        val selected = selectedCity == city
        val spy = selectedSpy
        val occupant = manager.getSpyAssignedToCity(city)
        val color = if (selected) HudStyle.boneText else HudStyle.text
        if (selected) background = keyFace(KeyTone.Bone)
        pad(0f, p(12f), 0f, p(14f))
        add(badge(city, 40f)).size(p(40f)).padRight(p(14f))
        add(clippedLabel(city.name.tr(hideIcons = true), 18f, color, medium = true)).growX().minWidth(0f)

        if (occupant != null) {
            add(letter()).size(p(44f), p(29f)).padRight(p(10f))
            add(HudStyle.label(occupant.name, 16f, color, translate = false).apply { setEllipsis(true) })
                .maxWidth(p(164f))
        }

        name = "spy-target-${city.name}"
        touchable = Touchable.enabled
        onActivation {
            if (spy == null || !(canSend(spy, city) || occupant === spy)) return@onActivation
            selectedCity = city
            fill()
        }
        onRightClick {
            onClose()
            world.mapHolder.setCenterPosition(city.location.toHexCoord())
        }
        if (occupant != null && occupant !== spy) {
            hoverCard(this) { HoverCard.of("[${occupant.name}] is already there".tr()) }
        }
    }

    private fun fillCommands() {
        commands.clearChildren()
        val spy = selectedSpy ?: return
        val city = selectedCity
        val moveProblem = moveProblem(spy)
        val recallReason = moveProblem ?: if (spy.getCityOrNull() == null) "[${spy.name}] is in the hideout" else null
        val recall = Key("Call [${spy.name}] back".tr(hideIcons = true), KeyTone.Dark, reason = recallReason, translate = false) {
            if (moveProblem(spy) == null && spy.getCityOrNull() != null) move(spy, null)
        }.apply {
            name = "spy-recall"
            label.setEllipsis(true)
            labelCell.minWidth(0f)
        }
        commands.add(recall).size(p(250f).coerceAtMost(screen.stage.width * .15625f), p(54f))
        commands.add().growX()
        val canCoup = city != null && city == spy.getCityOrNull() && spy.canDoCoup()
        val command = if (canCoup) {
            val cancel = spy.action == SpyAction.Coup
            Key(if (cancel) "Cancel" else "Stage Coup", large = true, reason = moveProblem) {
                if (moveProblem(spy) != null || !spy.canDoCoup()) return@Key
                if (cancel) {
                    spy.setAction(SpyAction.CounterIntelligence, 10)
                    fill()
                } else {
                    val chance = (spy.getCoupChanceOfSuccess(false) * 100f).toInt()
                    ConfirmPopup(screen, "Do you want to stage a coup in [${city.civ.civName}] with a [$chance]% chance of success?",
                        "Stage Coup") {
                        if (moveProblem(spy) == null && spy.getCityOrNull() == city && spy.canDoCoup()) {
                            spy.setAction(SpyAction.Coup, 1)
                            fill()
                        }
                    }.open()
                }
            }.apply { name = "spy-coup" }
        } else {
            val reason = moveProblem ?: when {
                city == null -> "Choose a city first"
                spy.getCityOrNull() == city -> "[${spy.name}] is already there"
                !canSend(spy, city) -> "Choose a city first"
                else -> null
            }
            val caption = if (city == null) "Send [${spy.name}]" else "Send [${spy.name}] to [${city.name}]"
            Key(caption.tr(hideIcons = true), large = true, reason = reason, translate = false) {
                if (city == null || !canSend(spy, city)) return@Key
                if (spy.wouldRiskBreakingSpyPromise(city))
                    EspionageScreen.confirmMoveBreakingPromise(screen, city.civ.civName) {
                        if (canSend(spy, city)) move(spy, city)
                    }
                else move(spy, city)
            }.apply {
                name = "spy-send"
                label.setEllipsis(true)
                labelCell.minWidth(0f)
            }
        }
        commands.add(command).size(p(400f).coerceAtMost(screen.stage.width * .25f), p(54f))
    }

    private fun clippedLabel(words: String, size: Float, color: Color, medium: Boolean = false) =
        HudStyle.label(words, size, color, medium = medium, translate = false).apply {
            setEllipsis(true)
            touchable = Touchable.enabled
            hoverCard(this) { if (prefWidth > width) HoverCard.of(words) else null }
        }

    private fun move(spy: Spy, city: City?) {
        spy.moveTo(city)
        selectedCity = null
        fill()
    }

    private fun moveProblem(spy: Spy): String? = when {
        !world.canChangeState -> GUI.getChangeStateProblem() ?: GUI.notYourTurn
        !spy.isAlive() -> "This spy is dead"
        civ.isDefeated() -> "Your civilization has been defeated"
        else -> null
    }

    private fun canSend(spy: Spy, city: City): Boolean =
        moveProblem(spy) == null && city != spy.getCityOrNull() && spy.canMoveTo(city)

    private fun badge(city: City, size: Float): Actor {
        val type = city.civ.nation.cityStateType
        return if (type != null) Thing.create(Thing.Kind.CityState, type, size)
            else Nation(city.civ.nation, size)
    }

    private fun letter(): Image =
        (letterPicture?.let { Image(it) } ?: ImageGetter.getImage("OtherIcons/Hideout")).apply {
            setScaling(Scaling.stretch)
            touchable = Touchable.disabled
        }

    override fun dispose() {
        deskPicture?.dispose()
        letterPicture?.dispose()
    }

    private companion object {
        val RankPale = listOf("#8a4f1e", "#6d757c", "#93690f").map(Color::valueOf)
        val RankWood = listOf("#b9793f", "#c9ced2", "#f0c552").map(Color::valueOf)
        fun p(points: Float) = HudStyle.points(points)
        fun turnsWords(turns: Int) = if (turns == 1) "1 turn" else "[$turns] turns"
    }
}
