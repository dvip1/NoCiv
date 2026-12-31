package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.logic.city.GreatPersonPointsBreakdown
import com.unciv.logic.civilization.Notification
import com.unciv.logic.civilization.NotificationCategory
import com.unciv.logic.civilization.diplomacy.DiplomacyFlags
import com.unciv.UncivGame
import com.unciv.models.translations.tr
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onRightClick
import com.unciv.ui.screens.cityscreen.CityScreen
import com.unciv.ui.screens.cityscreen.GreatPersonPointsBreakdownPopup
import com.unciv.ui.screens.diplomacyscreen.DiplomacyScreen
import com.unciv.ui.screens.espionage.EspionageScreen
import com.unciv.ui.screens.overviewscreen.EmpireOverviewCategories
import com.unciv.ui.screens.pickerscreens.PolicyPickerScreen
import com.unciv.ui.screens.pickerscreens.TechPickerScreen
import com.unciv.ui.screens.victoryscreen.VictoryScreen
import com.unciv.ui.screens.worldscreen.NotificationsScroll
import com.unciv.ui.screens.worldscreen.UndoHandler.Companion.canUndo
import com.unciv.ui.screens.worldscreen.UndoHandler.Companion.restoreUndoCheckpoint
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.view.ForeignCivView

internal class MapShortcuts(private val world: WorldScreen) : Table() {
    private val board = Board(Align.bottomRight)
    private val tracker = WorldTracker(world)
    var showTracker: Boolean = true

    init {
        left().top()
        add(board).width(p(408f)).height(p(54f)).left().row()
        add(tracker).width(p(342f)).left().padLeft(p(4f)).padTop(p(3f))
        board.pad(0f, p(7f), 0f, p(15f))
        fun addDisc(icon: String, title: String, fallback: String, binding: KeyboardBinding? = null, action: () -> Unit) {
            val control = Disc(icon, 49f, fallback, title, binding, action)
            control.name = icon
            board.add(control).size(p(49f)).padRight(p(7f))
        }
        addDisc("science-sky", "Research", "StatIcons/Science", KeyboardBinding.TechnologyTree) {
            world.game.pushScreen { TechPickerScreen(world.selectedCiv) }
        }
        addDisc("policies-violet", "Policies", "OtherIcons/Policies", KeyboardBinding.SocialPolicies) {
            world.game.pushScreen { PolicyPickerScreen(world.selectedCiv, world.canChangeState) }
        }
        addDisc("faith-slate", "Religion", "StatIcons/Faith") { world.openEmpireOverview(EmpireOverviewCategories.Religion) }
        addDisc("castle-blue", "Cities", "OtherIcons/Cities") { world.openEmpireOverview(EmpireOverviewCategories.Cities) }
        addDisc("units-grey", "Units", "OtherIcons/Shield") { world.openEmpireOverview(EmpireOverviewCategories.Units) }
        addDisc("chart-brown", "Statistics", "OtherIcons/Politics") { world.openEmpireOverview(EmpireOverviewCategories.Stats) }
        addDisc("bell-blue", "News from earlier turns", "OtherIcons/Notifications") {
            world.openEmpireOverview(EmpireOverviewCategories.Notifications)
        }
    }

    fun update() {
        if (showTracker) tracker.update() else tracker.isVisible = false
        val trackerCell = getCell(tracker)
        if (tracker.isVisible) trackerCell.height(tracker.prefHeight)
        else trackerCell.height(0f)
        pack()
    }
}

/** The other shelf, known nations, and the stack of three recent notices. */
internal class MapSide(private val world: WorldScreen) : Group() {
    private val shelf = Board(Align.bottomLeft)
    private val empires = Table()
    private val news = Table()
    private val newsRail = Image(prototypePatch("scroll") ?: PanelShape.Inset.create()).apply {
        touchable = Touchable.disabled
    }
    private val more = Board(Align.bottomRight)
    private val moreButton: Disc
    private var showingMore = false
    private var selectedCivs: List<String> = emptyList()
    private var selectedNotices: List<Notification> = emptyList()
    private var showNews = true
    var suppressNews = false
        set(value) {
            field = value
            news.isVisible = showNews && !showingMore && !value
            newsRail.isVisible = news.isVisible
        }

    init {
        isTransform = false
        touchable = Touchable.childrenOnly
        shelf.pad(0f, p(20f), 0f, p(10f))
        for ((icon, category, title, fallback) in listOf(
            Shortcut("politics-blue", EmpireOverviewCategories.Politics, "Politics", "OtherIcons/Politics"),
            Shortcut("trade-blue", EmpireOverviewCategories.Trades, "Trades", "StatIcons/Acquire"),
            Shortcut("wonders-blue", EmpireOverviewCategories.Wonders, "Wonders", "OtherIcons/Wonders"),
            Shortcut("resources-blue", EmpireOverviewCategories.Resources, "Resources", "OtherIcons/Resources"),
        )) {
            val button = Disc(icon, 44f, fallback, title) { world.openEmpireOverview(category) }
            button.name = icon
            shelf.add(button).size(p(44f)).padRight(p(8f))
        }
        moreButton = Disc("more-blue", 44f, "OtherIcons/MenuIcon", "More") {
            showingMore = !showingMore
            if (showingMore) fillMore()
            arrange()
        }.apply { name = "map-more" }
        shelf.add(moreButton).size(p(44f))
        addActor(shelf)
        addActor(empires)
        addActor(newsRail)
        addActor(news)
        addActor(more)
        keyShortcuts.add(KeyboardBinding.Diplomacy) { openDiplomacy() }
        keyShortcuts.add(KeyboardBinding.Undo) { if (world.canUndo()) world.restoreUndoCheckpoint() }
        keyShortcuts.add(KeyboardBinding.Espionage) { if (world.gameInfo.isEspionageEnabled()) openSpies() }
    }

    fun arrange() {
        val width = world.stage.width
        val height = world.stage.height
        setSize(width, height)
        shelf.setBounds(width - p(278f), height - p(86f), p(286f), p(53f))
        empires.pack()
        empires.setPosition(width - p(300f), height - p(68f), Align.right)
        news.isVisible = showNews && !showingMore && !suppressNews
        news.pack()
        news.setPosition(width - p(27f), height - p(101f), Align.topRight)
        newsRail.isVisible = news.isVisible
        newsRail.setBounds(width - p(26f), height - p(154f) - p(60f) * selectedNotices.size,
            p(9f), p(62f) + p(60f) * selectedNotices.size)
        more.isVisible = showingMore
        if (showingMore) {
            more.setSize(p(214f), more.prefHeight)
            more.setPosition(width - p(8f), height - p(94f), Align.topRight)
        }
    }

    fun dismissMore(): Boolean {
        if (!showingMore) return false
        showingMore = false
        arrange()
        return true
    }

    fun update() {
        val civView = world.selectedGameView.civView
        val known = civView.getKnownCivs().filter { it != civView && !it.isBarbarian() }
        val visible = known.filter(ForeignCivView::isMajorCiv).take(4)
        val moods = visible.map { other ->
            when {
                civView.isAtWarWith(other) -> Nation.Mood.War
                civView.getDiplomacyManagerWith(other)?.hasFlag(DiplomacyFlags.DeclarationOfFriendship) == true -> Nation.Mood.Friend
                else -> Nation.Mood.Neutral
            }
        }
        val fingerprint = listOf(civView.getNation().name, known.size.toString()) + visible.zip(moods).map { it.first.getNation().name + it.second }
        if (fingerprint != selectedCivs) {
            selectedCivs = fingerprint
            empires.clear()
            for ((index, civ) in visible.withIndex()) {
                val badge = Nation(civ.getNation(), 52f, moods[index])
                badge.name = "map-nation-${civ.getNation().name}"
                badge.onActivation { openDiplomacy(civ) }
                hover(badge, civ.getNation().name)
                empires.add(badge).size(p(52f)).padRight(p(8f))
            }
            if (known.count(ForeignCivView::isMajorCiv) > visible.size || visible.isEmpty() && known.isNotEmpty())
                empires.add(Disc("more-blue", 38f, "OtherIcons/DiplomacyW", "Diplomacy") { openDiplomacy() }).size(p(38f)).padRight(p(8f))
            val own = Nation(civView.getNation(), 68f).apply {
                name = "map-own-nation"
                onActivation(binding = KeyboardBinding.EmpireOverview) { world.openEmpireOverview(EmpireOverviewCategories.Stats) }
                onRightClick { world.openCivilopedia(civView.getNation().makeLink()) }
                hover(this, civView.getNation().name)
            }
            empires.add(own).size(p(68f)).padLeft(p(13f))
        }

        val settings = world.game.settings
        val showRecent = settings.notificationScroll != NotificationsScroll.UserSetting.Hidden.name &&
            settings.notificationScroll != NotificationsScroll.UserSetting.Disabled.name
        val notices = world.viewingCiv.notifications
        val recent = if (showRecent) notices.takeLast(3).asReversed() else emptyList()
        val extra = world.notificationsScroll.oneTimeNotification
        world.notificationsScroll.oneTimeNotification = null
        val shown = if (extra != null) (listOf(extra) + recent.filter { it != extra }).take(3) else recent
        showNews = shown.isNotEmpty() || notices.isNotEmpty()
        if (shown != selectedNotices || !news.hasChildren()) {
            selectedNotices = shown
            fillNews(shown)
        }
        if (showingMore) fillMore()
        arrange()
    }

    private fun openDiplomacy(other: ForeignCivView? = null) {
        world.game.pushScreen { DiplomacyScreen(world.selectedGameView.civView, other) }
    }

    private fun openSpies() {
        if (world.bottomUnitTable.selectedSpy != null) world.bottomUnitTable.selectSpy(null)
        world.game.pushScreen { EspionageScreen(world.selectedCiv, world) }
    }

    private fun fillMore() {
        more.clearChildren()
        more.pad(p(6f), p(8f), p(6f), p(8f))
        fun link(words: String, icon: Actor, action: () -> Unit) {
            val row = Table().apply {
                name = "map-more-$words"
                add(icon).size(p(40f)).padRight(p(13f))
                add(HudStyle.label(words, 17f, HudStyle.woodText, medium = true)).growX().left()
                touchable = Touchable.enabled
                onActivation { dismissMore(); action() }
            }
            more.add(row).height(p(50f)).growX().row()
        }
        link("Victory", Thing.create(Thing.Kind.Victory, "Victory", 40f)) { world.game.pushScreen { VictoryScreen(world) } }
        link("Great people", Thing.create(Thing.Kind.Unit, "Great Artist", 40f)) {
            val capital = world.selectedCiv.getCapital() ?: return@link
            val view = world.selectedGameView.getCityView(capital)
            world.game.pushScreen(onScreenCreated = { city ->
                GreatPersonPointsBreakdownPopup(city, GreatPersonPointsBreakdown(capital), null)
            }) { CityScreen(view) }
        }
        if (world.gameInfo.isEspionageEnabled()) link("Spies", Thing.create(Thing.Kind.Other, "Spy_White", 40f), ::openSpies)
        link("World map", Thing.create(Thing.Kind.Tech, "Globalization", 40f)) { world.minimapWrapper.openWorldMap() }
        if (world.canUndo()) link("Undo", Disc("undo-blue", 40f, "OtherIcons/Undo")) {
            world.restoreUndoCheckpoint()
        }
        if (world.tutorialTaskTable.isCollapsed3D()) link("Tutorials", Disc("tutorial-blue", 40f, "OtherIcons/HiddenTutorialTask")) {
            UncivGame.Current.isTutorialTaskCollapsed = false
            world.shouldUpdate = true
        }
        if (world.viewingCiv.isSpectator) link("Fog of War", Disc("fog-blue", 40f, "UnitPromotionIcons/Scouting")) {
            world.fogOfWar = !world.fogOfWar
            world.shouldUpdate = true
        }
    }

    private fun fillNews(notifications: List<Notification>) {
        news.clear()
        for ((index, notification) in notifications.withIndex()) {
            val icon = when (notification.category) {
                NotificationCategory.War -> "archer-red"
                NotificationCategory.Trade, NotificationCategory.Diplomacy -> "talk-blue"
                NotificationCategory.Production, NotificationCategory.Cities -> "castle-blue"
                else -> "bell-blue"
            }
            val label = notification.text.tr(hideIcons = true)
            val control = Disc(icon, 50f, "OtherIcons/Notifications", label) {
                notification.execute(world)
                world.shouldUpdate = true
            }.apply { name = "map-news-$index" }
            if (index == notifications.lastIndex) {
                val note = Note(label, translate = false)
                note.label.setEllipsis(true)
                val labelWidth = (note.label.prefWidth + p(14f)).coerceAtMost(p(266f))
                hover(note, label)
                news.add(note).width(labelWidth).height(p(31f)).right().padRight(p(6f))
            } else news.add()
            news.add(control).size(p(50f)).padBottom(p(10f)).row()
        }
        news.add()
        news.add(Disc("more-blue", 50f, "OtherIcons/Notifications", "All news") {
            world.openEmpireOverview(EmpireOverviewCategories.Notifications)
        }.apply { name = "map-all-news" }).size(p(50f))
    }

    private data class Shortcut(val icon: String, val category: EmpireOverviewCategories, val title: String, val fallback: String)
}

private fun p(value: Float) = HudStyle.points(value)
