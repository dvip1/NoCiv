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

/** The other shelf, known nations, and the stack of recent notices (folded rail or expanded TurnNews walnut board). */
internal class MapSide(private val world: WorldScreen) : Group() {
    private val shelf = Board(Align.bottomLeft)
    private val empires = Table()
    private val news = Table()
    private val newsRail = Image(prototypePatch("scroll") ?: PanelShape.Inset.create()).apply {
        touchable = Touchable.disabled
    }
    private val turnNewsBoard = Board(Align.topLeft, Align.bottomLeft).apply {
        name = "turn-news-board"
        touchable = Touchable.enabled
        isVisible = false
    }
    private val more = Board(Align.bottomRight)
    private val moreButton: Disc
    private var showingMore = false
    private var newsExpanded = false
    private var chosenNoticeIndex = -1
    private val readNotices = HashSet<String>()
    private var selectedCivs: List<String> = emptyList()
    private var selectedNotices: List<Notification> = emptyList()
    private var allTurnNotices: List<Notification> = emptyList()
    private var showNews = true
    var suppressNews = false
        set(value) {
            field = value
            updateNewsVisibility()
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
            if (showingMore) {
                newsExpanded = false
                fillMore()
            }
            arrange()
        }.apply { name = "map-more" }
        shelf.add(moreButton).size(p(44f))
        addActor(shelf)
        addActor(empires)
        addActor(newsRail)
        addActor(news)
        addActor(turnNewsBoard)
        addActor(more)
        keyShortcuts.add(KeyboardBinding.Diplomacy) { openDiplomacy() }
        keyShortcuts.add(KeyboardBinding.Undo) { if (world.canUndo()) world.restoreUndoCheckpoint() }
        keyShortcuts.add(KeyboardBinding.Espionage) { if (world.gameInfo.isEspionageEnabled()) openSpies() }
    }

    private fun updateNewsVisibility() {
        val allowed = showNews && !showingMore && !suppressNews && !world.isNextTurnUpdateRunning() && world.isPlayersTurn
        news.isVisible = allowed && !newsExpanded
        newsRail.isVisible = allowed && !newsExpanded
        turnNewsBoard.isVisible = allowed && newsExpanded && allTurnNotices.isNotEmpty()
    }

    fun setNewsExpanded(expanded: Boolean) {
        newsExpanded = expanded && allTurnNotices.isNotEmpty()
        if (newsExpanded) {
            showingMore = false
            fillTurnNews()
        }
        arrange()
    }

    fun dismissNews(): Boolean {
        if (!newsExpanded) return false
        newsExpanded = false
        arrange()
        return true
    }

    fun arrange() {
        val width = world.stage.width
        val height = world.stage.height
        setSize(width, height)
        shelf.setBounds(width - p(278f), height - p(86f), p(286f), p(53f))
        empires.pack()
        empires.setPosition(width - p(300f), height - p(68f), Align.right)
        updateNewsVisibility()
        news.pack()
        news.setPosition(width - p(27f), height - p(101f), Align.topRight)
        newsRail.setBounds(width - p(26f), height - p(154f) - p(60f) * selectedNotices.size,
            p(9f), p(62f) + p(60f) * selectedNotices.size)
        if (turnNewsBoard.isVisible) {
            turnNewsBoard.pack()
            turnNewsBoard.setSize(p(286f), turnNewsBoard.prefHeight)
            turnNewsBoard.setPosition(width - p(8f), height - p(90f), Align.topRight)
        }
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
        val ordered = if (showRecent) notices.asReversed().sortedBy {
            when (it.category) {
                NotificationCategory.War -> 0
                NotificationCategory.Trade, NotificationCategory.Diplomacy -> 1
                NotificationCategory.Cities, NotificationCategory.Production -> 2
                else -> 3
            }
        } else emptyList()
        val extra = world.notificationsScroll.oneTimeNotification
        world.notificationsScroll.oneTimeNotification = null
        val fullList = if (extra != null) listOf(extra) + ordered.filter { it != extra } else ordered
        val shown = fullList.take(3)
        showNews = shown.isNotEmpty() || notices.isNotEmpty()
        if (fullList != allTurnNotices || shown != selectedNotices || !news.hasChildren()) {
            allTurnNotices = fullList
            selectedNotices = shown
            if (chosenNoticeIndex >= fullList.size) chosenNoticeIndex = -1
            fillNews(shown)
            if (newsExpanded) fillTurnNews()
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

    private fun noticeIcon(notification: Notification, size: Float): Actor {
        val ruleset = world.gameInfo.ruleset
        for (iconName in notification.icons) {
            ruleset.nations[iconName]?.let { return Nation(it, size) }
            ruleset.units[iconName]?.let { return Thing.create(Thing.Kind.Unit, it.name, size) }
            ruleset.buildings[iconName]?.let { return Thing.create(Thing.Kind.Building, it.name, size) }
            ruleset.technologies[iconName]?.let { return Thing.create(Thing.Kind.Tech, it.name, size) }
            ruleset.tileImprovements[iconName]?.let { return Thing.create(Thing.Kind.Improvement, it.name, size) }
        }
        val discIcon = when (notification.category) {
            NotificationCategory.War -> "archer-red"
            NotificationCategory.Trade, NotificationCategory.Diplomacy -> "talk-blue"
            NotificationCategory.Production, NotificationCategory.Cities -> "castle-blue"
            else -> "bell-blue"
        }
        return Disc(discIcon, size, "OtherIcons/Notifications")
    }

    private fun splitNoticeLines(raw: String): Pair<String, String> {
        val clean = raw.tr(hideIcons = true).trim()
        val sepIndex = listOf(" - ", ": ", "! ", ". ", ", ")
            .map { clean.indexOf(it) }
            .filter { it in 10..34 }
            .minOrNull()
        if (sepIndex != null) {
            val head = clean.substring(0, sepIndex).trim().trimEnd(',', ':', '-')
            val tail = clean.substring(sepIndex).trimStart(' ', '-', ':', ',', '!', '.')
            if (head.isNotEmpty() && tail.isNotEmpty()) return head to tail
        }
        return clean to ""
    }

    private fun fillTurnNews() {
        turnNewsBoard.clearChildren()
        turnNewsBoard.pad(p(6f), p(8f), p(6f), p(8f))
        val items = allTurnNotices
        val visibleRows = items.size.coerceIn(1, 5)
        val rowsTable = Table().apply { top().left() }
        val boneBg = materialPatch(Material.Bone, "inlay") ?: PanelShape.ButtonSelected.create()
        val hoverBg = com.unciv.ui.images.ImageGetter.getWhiteDotDrawable().tint(com.badlogic.gdx.graphics.Color.valueOf("#ffffff22"))

        for ((index, notification) in items.withIndex()) {
            val isWar = notification.category == NotificationCategory.War
            val isChosen = index == chosenNoticeIndex
            val isRead = notification.text in readNotices && !isChosen
            val (head, tail) = splitNoticeLines(notification.text)

            val rowBtn = com.badlogic.gdx.scenes.scene2d.ui.Button(com.badlogic.gdx.scenes.scene2d.ui.Button.ButtonStyle()).apply {
                name = "turn-news-row-$index"
                touchable = Touchable.enabled
                if (isChosen) background = boneBg
            }
            val line = Table().apply { left() }
            val textCol = Table().apply {
                left()
                clip = true
            }
            val headColor = when {
                isChosen && isWar -> com.badlogic.gdx.graphics.Color.valueOf("#8f2622")
                isChosen -> HudStyle.boneText
                isWar -> com.badlogic.gdx.graphics.Color.valueOf("#ffb3a3")
                else -> HudStyle.text
            }
            val subColor = if (isChosen) com.badlogic.gdx.graphics.Color.valueOf("#5c4f38") else com.badlogic.gdx.graphics.Color.valueOf("#a9b3ba")
            val headLabel = HudStyle.label(head, 16f, headColor, medium = true, translate = false).apply {
                if (tail.isEmpty()) {
                    wrap = true
                    setAlignment(Align.left)
                } else {
                    setEllipsis(true)
                }
            }
            textCol.add(headLabel).growX().minWidth(0f).left().row()
            if (tail.isNotEmpty()) {
                textCol.add(HudStyle.label(tail, 14.2f, subColor, translate = false).apply {
                    setEllipsis(true)
                }).growX().minWidth(0f).left().padTop(p(2f))
            }
            if (isRead) textCol.color.a = 0.65f

            line.add(textCol).growX().minWidth(0f).padLeft(p(12f)).padRight(p(6f))
            val icon = noticeIcon(notification, 46f).apply { touchable = Touchable.disabled }
            line.add(icon).size(p(46f)).padRight(p(6f))
            rowBtn.add(line).grow().row()
            if (index < items.lastIndex) {
                rowBtn.add(com.unciv.ui.images.ImageGetter.getDot(com.badlogic.gdx.graphics.Color.valueOf("#8f816355")))
                    .growX().height(p(1f)).padLeft(p(14f)).padRight(p(58f))
            }
            if (!isChosen) {
                rowBtn.addListener(object : com.badlogic.gdx.scenes.scene2d.InputListener() {
                    override fun enter(event: com.badlogic.gdx.scenes.scene2d.InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                        if (pointer == -1) rowBtn.background = hoverBg
                    }
                    override fun exit(event: com.badlogic.gdx.scenes.scene2d.InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                        if (pointer == -1) rowBtn.background = null
                    }
                })
            }
            rowBtn.onActivation {
                chosenNoticeIndex = index
                readNotices.add(notification.text)
                notification.execute(world)
                fillTurnNews()
                world.shouldUpdate = true
            }
            hover(rowBtn, notification.text.tr(hideIcons = true))
            rowsTable.add(rowBtn).width(p(270f)).height(p(60f)).row()
        }

        val wellH = p(visibleRows * 60f)
        val well = Well().apply {
            pad(0f)
            if (items.size > 5) add(Scroll(rowsTable)).grow() else add(rowsTable).grow()
        }
        turnNewsBoard.add(well).width(p(270f)).height(wellH).row()

        val footer = Table().apply {
            val foldBtn = Table().apply {
                name = "news-fold"
                touchable = Touchable.enabled
                repeat(3) {
                    add(com.unciv.ui.images.ImageGetter.getDot(HudStyle.woodQuiet))
                        .size(p(16f), p(2f)).padBottom(if (it == 2) 0f else p(4f)).row()
                }
                onActivation { setNewsExpanded(false) }
                hover(this, "Show only the pictures")
            }
            add(foldBtn).size(p(24f), p(24f)).padLeft(p(8f))
            val allLabel = HudStyle.label("All news".tr().uppercase(), 14.5f, com.badlogic.gdx.graphics.Color.valueOf("#e6d3ad"), medium = true, translate = false).apply {
                setAlignment(Align.center)
                touchable = Touchable.enabled
                onActivation { world.openEmpireOverview(EmpireOverviewCategories.Notifications) }
            }
            add(allLabel).growX().center()
            val allDisc = Disc("more-blue", 38f, "OtherIcons/Notifications", "All news") {
                world.openEmpireOverview(EmpireOverviewCategories.Notifications)
            }.apply { name = "news-all" }
            add(allDisc).size(p(38f)).padRight(p(4f))
        }
        turnNewsBoard.add(footer).width(p(270f)).height(p(42f)).padTop(p(2f))
    }

    private fun fillNews(notifications: List<Notification>) {
        news.clear()
        for ((index, notification) in notifications.withIndex()) {
            val label = notification.text.tr(hideIcons = true)
            val icon = noticeIcon(notification, 50f).apply {
                name = "map-news-$index"
                touchable = Touchable.enabled
                onActivation {
                    readNotices.add(notification.text)
                    notification.execute(world)
                    world.shouldUpdate = true
                }
                hover(this, label)
            }
            if (index == notifications.lastIndex) {
                val note = Note(label, translate = false)
                note.label.setEllipsis(true)
                val labelWidth = (note.label.prefWidth + p(14f)).coerceAtMost(p(266f))
                hover(note, label)
                news.add(note).width(labelWidth).height(p(31f)).right().padRight(p(6f))
            } else news.add()
            news.add(icon).size(p(50f)).padBottom(p(10f)).row()
        }
        news.add()
        val hasNotices = allTurnNotices.isNotEmpty()
        news.add(Disc("more-blue", 50f, "OtherIcons/Notifications", if (hasNotices) "Read the news" else "All news") {
            if (hasNotices) setNewsExpanded(true)
            else world.openEmpireOverview(EmpireOverviewCategories.Notifications)
        }.apply { name = "map-all-news" }).size(p(50f))
    }

    private data class Shortcut(val icon: String, val category: EmpireOverviewCategories, val title: String, val fallback: String)
}

private fun p(value: Float) = HudStyle.points(value)
