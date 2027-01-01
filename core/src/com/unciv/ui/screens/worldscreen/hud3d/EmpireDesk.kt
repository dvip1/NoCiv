package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Disposable
import com.unciv.GUI
import com.unciv.logic.civilization.Civilization
import com.unciv.logic.civilization.Notification
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.overviewscreen.EmpireOverviewCategories
import com.unciv.ui.screens.overviewscreen.EmpireOverviewCategories.EmpireOverviewTabState
import com.unciv.ui.screens.overviewscreen.EmpireOverviewScreen
import com.unciv.ui.screens.overviewscreen.InternationalProjectsOverviewTab
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarResources
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarStats
import com.unciv.view.CivView

/**
 * Shared contract for each of the eight prototype empire overview pages.
 * Implementations live in disjoint files under `hud3d/` and plug into [EmpireDesk].
 */
internal interface EmpirePage : Disposable {
    val title: String
    val desk: Material
    fun side(): Actor? = null
    fun build(): Actor
    fun select(selection: String) {}
    fun refresh() {}
    override fun dispose() {}
}

internal class EmpirePageContext(
    val overviewScreen: EmpireOverviewScreen,
    val viewingPlayer: CivView,
    val worldScreen: WorldScreen?,
    val pictures: Pictures,
    val openCategory: (EmpireOverviewCategories, String) -> Unit,
    val rebuildHeader: () -> Unit,
) {
    val civ: Civilization get() = viewingPlayer.getCiv()
    val gameInfo get() = civ.gameInfo
    val ruleset get() = civ.gameInfo.ruleset
    fun p(points: Float) = HudStyle.points(points)
    fun showOneTimeNotification(notification: Notification?) = overviewScreen.showOneTimeNotification(notification)
    fun sideText(words: String, translate: Boolean = false): Label =
        HudStyle.label(words, 17f, HudStyle.woodQuiet, translate = translate)
}

/**
 * Prototype framed desk for `EmpireOverviewScreen` (`prototype/screens/empire.js`).
 * Shows the eight round page discs in the walnut header bar, preserves Religion via
 * [ReligionOverviewDesk] and International Projects when active, and owns the shared [Pictures] cache.
 */
internal class EmpireDesk(
    private val overviewScreen: EmpireOverviewScreen,
    private val viewingPlayer: CivView,
    initialCategory: EmpireOverviewCategories,
    initialSelection: String = "",
) : Table(), Disposable {

    private data class PageTab(
        val category: EmpireOverviewCategories,
        val disc: String,
        val fallback: String,
        val tip: String,
    )

    private val mainTabs = listOf(
        PageTab(EmpireOverviewCategories.Cities, "castle-blue", "OtherIcons/Cities", "Cities"),
        PageTab(EmpireOverviewCategories.Units, "units-grey", "OtherIcons/Shield", "Units"),
        PageTab(EmpireOverviewCategories.Stats, "chart-brown", "StatIcons/Gold", "Statistics"),
        PageTab(EmpireOverviewCategories.Politics, "politics-blue", "OtherIcons/Politics", "Politics"),
        PageTab(EmpireOverviewCategories.Trades, "trade-blue", "StatIcons/Acquire", "Trades"),
        PageTab(EmpireOverviewCategories.Wonders, "wonders-blue", "OtherIcons/Wonders", "Wonders"),
        PageTab(EmpireOverviewCategories.Resources, "resources-blue", "StatIcons/Happiness", "Resources"),
        PageTab(EmpireOverviewCategories.Notifications, "bell-blue", "OtherIcons/Notifications", "News from earlier turns"),
    )

    private val pictures = Pictures()
    private val worldScreen: WorldScreen? = GUI.getWorldScreenIfActive()
    private var activeCategory: EmpireOverviewCategories = initialCategory
    private var activePage: EmpirePage? = null
    private var religionDesk: ReligionOverviewDesk? = null
    private var pendingSelection: String = initialSelection
    private val context = EmpirePageContext(
        overviewScreen = overviewScreen,
        viewingPlayer = viewingPlayer,
        worldScreen = worldScreen,
        pictures = pictures,
        openCategory = { cat, sel -> showCategory(cat, sel) },
        rebuildHeader = { rebuildCurrentHeader() },
    )
    private var currentScreen: Screen? = null
    private var currentBody: Actor? = null

    init {
        setFillParent(true)
        keyShortcuts.add(KeyCharAndCode.BACK) { overviewScreen.game.popScreen() }
        overviewScreen.globalShortcuts.add(KeyboardBinding.Civilopedia) { overviewScreen.openCivilopedia() }
        for (cat in EmpireOverviewCategories.entries) {
            if (cat.testState(viewingPlayer) == EmpireOverviewTabState.Hidden) continue
            keyShortcuts.add(cat.shortcutKey) {
                if (cat != activeCategory) showCategory(cat, "")
            }
        }
        showCategory(initialCategory, initialSelection)
    }

    fun showCategory(category: EmpireOverviewCategories, selection: String = "") {
        activePage?.dispose()
        activePage = null
        religionDesk = null
        currentScreen = null
        currentBody = null
        clearChildren()

        activeCategory = category
        pendingSelection = selection
        overviewScreen.persistState.last = category

        if (category == EmpireOverviewCategories.Religion) {
            val saved = (overviewScreen.persistState[EmpireOverviewCategories.Religion]
                as? com.unciv.ui.screens.overviewscreen.ReligionOverviewTab.ReligionTabPersistableData)
            val desk = ReligionOverviewDesk(overviewScreen, viewingPlayer, selection.ifEmpty { saved?.selectedReligion }) {
                saved?.selectedReligion = it
            }
            religionDesk = desk
            add(desk).grow()
            if (selection.isNotEmpty()) desk.selectReligion(selection)
            return
        }

        val page = createPage(category)
        activePage = page
        val body = page.build()
        currentBody = body
        mountScreen(page, body)
        if (selection.isNotEmpty()) page.select(selection)
    }

    private fun mountScreen(page: EmpirePage, body: Actor) {
        clearChildren()
        val strip = worldScreen?.let { world ->
            TopStrip(world, WorldScreenTopBarStats(world.topBar), WorldScreenTopBarResources(world.topBar))
                .apply { update(viewingPlayer.getCiv()) }
        }
        val screen = Screen(
            title = page.title,
            desk = page.desk,
            keys = buildPageDiscs(),
            side = page.side(),
            strip = strip,
            onClose = { overviewScreen.game.popScreen() }
        )
        screen.contents.add(body).grow().minSize(0f)
        currentScreen = screen
        add(screen).grow()
    }

    private fun rebuildCurrentHeader() {
        val page = activePage ?: return
        val body = currentBody ?: return
        mountScreen(page, body)
    }

    fun selectInCurrent(selection: String) {
        if (selection.isEmpty()) return
        religionDesk?.let { it.selectReligion(selection); return }
        activePage?.select(selection)
    }

    fun onResume() {
        if (activeCategory == EmpireOverviewCategories.Religion) {
            showCategory(EmpireOverviewCategories.Religion, pendingSelection)
            return
        }
        val page = activePage ?: return
        page.refresh()
        rebuildCurrentHeader()
    }

    private fun buildPageDiscs(): Table = Table().apply {
        left()
        val gap = HudStyle.points(9f)
        val discSize = 42f
        val haloTotal = HudStyle.points(discSize + 8f)
        val haloOuter = HudStyle.points(discSize + 10f)
        val discPx = HudStyle.points(discSize)

        for ((index, tab) in mainTabs.withIndex()) {
            val isHere = tab.category == activeCategory
            val disc = Disc(
                name = tab.disc,
                size = discSize,
                fallback = tab.fallback,
                tip = tab.tip,
                action = if (isHere) null else { { showCategory(tab.category, "") } }
            ).apply {
                name = "empire-tab-${tab.category.name.lowercase()}"
                if (isHere) touchable = Touchable.disabled
            }
            val slot: Actor = if (isHere) {
                Stack().apply {
                    add(Image(ImageGetter.getCircleDrawable()).apply {
                        color = Color.valueOf("#05070a")
                        touchable = Touchable.disabled
                    })
                    add(Table().apply {
                        add(Image(ImageGetter.getCircleDrawable()).apply {
                            color = Color.valueOf("#ece1c8")
                            touchable = Touchable.disabled
                        }).size(haloTotal)
                    })
                    add(Table().apply {
                        add(Image(ImageGetter.getCircleDrawable()).apply {
                            color = Color.valueOf("#05070a")
                            touchable = Touchable.disabled
                        }).size(discPx + HudStyle.points(2f))
                    })
                    add(Table().apply { add(disc).size(discPx) })
                }
            } else disc

            val cellSize = if (isHere) haloOuter else discPx
            val cell = add(slot).size(cellSize)
            if (index > 0) cell.padLeft(if (isHere) gap - HudStyle.points(4f) else gap)
        }

        // Preserve access to International Projects when a game/ruleset enables them.
        if (EmpireOverviewCategories.Projects.testState(viewingPlayer) != EmpireOverviewTabState.Hidden) {
            val isHere = activeCategory == EmpireOverviewCategories.Projects
            val projectsDisc = Disc(
                name = "more-blue",
                size = discSize,
                fallback = "OtherIcons/InternationalProjects",
                tip = "International Projects",
                action = if (isHere) null else { { showCategory(EmpireOverviewCategories.Projects, "") } }
            ).apply { name = "empire-tab-projects" }
            add(projectsDisc).size(discPx).padLeft(gap)
        }
    }

    private fun createPage(category: EmpireOverviewCategories): EmpirePage = when (category) {
        EmpireOverviewCategories.Cities -> CitiesEmpirePage(context)
        EmpireOverviewCategories.Units -> UnitsEmpirePage(context)
        EmpireOverviewCategories.Stats -> StatisticsEmpirePage(context)
        EmpireOverviewCategories.Politics -> PoliticsEmpirePage(context)
        EmpireOverviewCategories.Trades -> TradesEmpirePage(context)
        EmpireOverviewCategories.Wonders -> WondersEmpirePage(context)
        EmpireOverviewCategories.Resources -> ResourcesEmpirePage(context)
        EmpireOverviewCategories.Notifications -> NewsEmpirePage(context)
        EmpireOverviewCategories.Projects -> ProjectsFallbackEmpirePage(context)
        EmpireOverviewCategories.Religion -> CitiesEmpirePage(context) // handled above
    }

    override fun dispose() {
        activePage?.dispose()
        activePage = null
        pictures.dispose()
    }
}

private class ProjectsFallbackEmpirePage(private val ctx: EmpirePageContext) : EmpirePage {
    override val title = "International Projects"
    override val desk = Material.Walnut
    override fun build(): Actor {
        val tab = InternationalProjectsOverviewTab(ctx.viewingPlayer, ctx.overviewScreen)
        return Scroll(Table().apply {
            top()
            add(tab.getFixedContent()).growX().padBottom(ctx.p(10f)).row()
            add(tab).growX()
        })
    }
}
