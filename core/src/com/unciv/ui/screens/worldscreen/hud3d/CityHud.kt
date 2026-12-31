package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Button
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.unciv.GUI
import com.unciv.logic.city.CityFlags
import com.unciv.logic.city.CityFocus
import com.unciv.models.UncivSound
import com.unciv.models.ruleset.Building
import com.unciv.models.ruleset.Building.BuildingType
import com.unciv.models.ruleset.IConstruction
import com.unciv.models.ruleset.INonPerpetualConstruction
import com.unciv.models.ruleset.PerpetualConstruction
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.ruleset.unit.BaseUnit
import com.unciv.models.stats.Stat
import com.unciv.models.translations.tr
import com.unciv.ui.audio.SoundPlayer
import com.unciv.ui.components.extensions.toStringSigned
import com.unciv.ui.components.fonts.Fonts
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onClick
import com.unciv.ui.components.input.onClickSuppressive
import com.unciv.ui.components.input.onRightClick
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.popups.AnimatedMenuPopup.Companion.addContextMenu
import com.unciv.ui.popups.CityScreenConstructionMenu
import com.unciv.ui.popups.ToastPopup
import com.unciv.ui.screens.cityscreen.BuyButtonFactory
import com.unciv.ui.screens.cityscreen.CityConstructionChoices
import com.unciv.ui.screens.cityscreen.CityScreen
import com.unciv.ui.screens.cityscreen.ConstructionButtonDTO
import com.unciv.ui.screens.cityscreen.ConstructionInfoCard
import com.unciv.ui.screens.cityscreen.DetailedStatsPopup
import com.unciv.ui.screens.cityscreen.GreatPersonPointsBreakdownPopup
import com.unciv.view.isGrowing
import com.unciv.view.isStarving
import com.unciv.ui.screens.pickerscreens.CityRenamePopup
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.minimap.Minimap
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarResources
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarStats
import com.unciv.view.TileView
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Prototype desktop HUD for [CityScreen], matching screens/city.js, hud/city-panel.js and hud/city-extra.js. */
internal class CityHud(
    private val cityScreen: CityScreen,
    private val world: WorldScreen,
) : Group(), Disposable {
    enum class Mode { Build, Buy, Queue, Specialists, Land }

    private val cityView get() = cityScreen.cityView
    private val constructions get() = cityView.constructions
    private val choices = CityConstructionChoices(cityScreen)
    private val buyFactory = BuyButtonFactory(cityScreen)

    var mode: Mode = Mode.Build
        private set
    var chosenLandTile: TileView? = null
        private set
    private var chosenBuilding: Building? = null
    private var moreOpen = false
    private var worldMap: Screen? = null
    private var worldMapListener: ((Float, Float, Rectangle) -> Unit)? = null
    private val collapsedCategories = HashMap<String, Boolean>()

    private val topStrip = TopStrip(world, WorldScreenTopBarStats(world.topBar), WorldScreenTopBarResources(world.topBar))
    private val shortcuts = MapShortcuts(world)
    private val minimapShelf = Table()
    private var minimapWidget: Minimap? = null
    private val panelGroup = Group().apply { isTransform = false }
    private val ordersGroup = Group().apply { isTransform = false }
    private val freeBadgeHolder = Group().apply { isTransform = false }
    private val moreHolder = Group().apply { isTransform = false }
    private val oneBuildingHolder = Group().apply { isTransform = false }

    private var shelfTexture: Texture? = null
    private var parchmentTexture: Texture? = null
    private var savedViewportListener: ((Float, Float, Rectangle) -> Unit)? = null
    private var listScrollY = 0f

    init {
        isTransform = false
        touchable = Touchable.childrenOnly
        val initialTile = cityScreen.selectedTile
        if (initialTile != null && cityView.canBuyTile(initialTile)) {
            mode = Mode.Land
            chosenLandTile = initialTile
        }

        addActor(minimapShelf)
        addActor(shortcuts)
        addActor(freeBadgeHolder)
        addActor(ordersGroup)
        addActor(moreHolder)
        addActor(oneBuildingHolder)
        addActor(panelGroup)
        addActor(topStrip)

        buildMinimap()
        keyShortcuts.add(KeyCharAndCode.BACK) { handleBack() }
        keyShortcuts.add(KeyboardBinding.ShowStats) { DetailedStatsPopup(cityScreen).open() }
    }

    fun setMode(newMode: Mode) {
        if (mode == newMode && newMode != Mode.Land) return
        mode = newMode
        moreOpen = false
        chosenBuilding = null
        listScrollY = 0f
        if (mode == Mode.Land && chosenLandTile == null) {
            chosenLandTile = cityView.chooseNewTileToOwn()?.takeIf { cityView.canBuyTile(it) }
                ?: findPurchasableTiles().firstOrNull()
        }
        cityScreen.updateSync()
    }

    fun onTileClicked(tile: TileView): Boolean {
        if (mode == Mode.Land && cityView.canBuyTile(tile)) {
            chosenLandTile = tile
            cityScreen.updateSync()
            return true
        }
        return false
    }

    fun handleBack() {
        if (closeWorldMap()) return
        if (moreOpen) {
            moreOpen = false
            update()
            return
        }
        if (chosenBuilding != null) {
            chosenBuilding = null
            update()
            return
        }
        if (mode != Mode.Build) {
            setMode(Mode.Build)
            return
        }
        cityScreen.exit()
    }

    fun cultureExpansionTurns(): Int {
        val culture = cityView.getCurrentCityStats().culture
        if (culture <= 0f || !cityView.hasChoosableTiles()) return 0
        val remaining = (cityView.getCultureToNextTile() - cityView.getCultureStored()).coerceAtLeast(1)
        return ceil(remaining / culture).toInt().coerceAtLeast(1)
    }

    fun update() {
        val stageW = cityScreen.stage.width
        val stageH = cityScreen.stage.height
        setSize(stageW, stageH)

        // Top strip
        topStrip.update(world.selectedCiv)
        topStrip.setBounds(0f, stageH - p(32f), stageW, p(32f))

        // Left shortcuts + tracker (hidden in Land and Specialists modes like prototype)
        shortcuts.showTracker = mode != Mode.Land && mode != Mode.Specialists
        shortcuts.update()
        shortcuts.setPosition(0f, stageH - p(32f), Align.topLeft)

        // Minimap shelf at bottom-left
        minimapWidget?.update(world.selectedCiv)
        minimapShelf.setPosition(0f, 0f)

        // Right city panel
        rebuildPanel(stageW, stageH)
        rebuildOrders(stageW)
        rebuildFreeBadge(stageW)
        rebuildMoreMenu(stageW, stageH)
        rebuildOneBuilding(stageW, stageH)
    }

    private fun buildMinimap() {
        minimapShelf.clear()
        val civ = if (world.selectedGameView.spectatorMode) null else world.selectedCiv
        val mapW = p(308f)
        val mapH = p(150f)
        val frameW = mapW + p(28f)
        val frameH = mapH + p(64f)

        savedViewportListener = world.mapHolder.onViewportChangedListener
        val minimap = Minimap(world.mapHolder, 6, civ, Vector2(mapW, mapH))
        minimap.update(world.selectedCiv)
        minimapWidget = minimap
        // Keep WorldScreen's viewport listener intact
        world.mapHolder.onViewportChangedListener = savedViewportListener

        shelfTexture = InterfaceArt.openPicture("pieces/minimap.png")
        parchmentTexture = InterfaceArt.openPicture("pieces/map-paper.jpg")

        val shelf = Stack()
        shelf.add(Table().apply {
            val ground = Table().apply {
                parchmentTexture?.let { background = TextureRegionDrawable(TextureRegion(it)) }
                add(minimap).size(mapW, mapH)
                onRightClick { openWorldMap() }
            }
            add(ground).bottom().left().pad(p(54f), p(9f), p(10f), p(19f))
        })
        shelfTexture?.let { tex ->
            shelf.add(Image(TextureRegionDrawable(TextureRegion(tex))).apply { touchable = Touchable.disabled })
        }
        shelf.add(Table().apply {
            top().left().pad(p(9f), p(12f), 0f, 0f)
            add(Disc("world-blue", 36f, "OtherIcons/World", "World map") { openWorldMap() }
                .apply { name = "city-world-map" }).size(p(36f))
            add().growX().row()
            add().colspan(2).grow()
        })
        minimapShelf.add(shelf).size(frameW, frameH)
        minimapShelf.pack()
    }

    private fun openWorldMap() {
        if (worldMap != null) return
        val civ = if (world.selectedGameView.spectatorMode) null else world.selectedCiv
        val stageW = cityScreen.stage.width
        val height = cityScreen.stage.height - p(33f)
        val prev = world.mapHolder.onViewportChangedListener
        val full = Minimap(world.mapHolder, 6, civ, Vector2(stageW - p(68f), height - p(113f)), showNames = true)
        full.update(world.selectedCiv)
        worldMapListener = prev
        world.mapHolder.onViewportChangedListener = prev
        val desk = Screen("World map", Material.Bone, onClose = { closeWorldMap() }).apply {
            parchmentTexture?.let { contents.background = TextureRegionDrawable(TextureRegion(it)) }
            contents.add(full).grow()
            touchable = Touchable.enabled
            setBounds(0f, 0f, stageW, height)
            name = "world-map"
        }
        worldMap = desk
        addActor(desk)
        desk.toFront()
    }

    private fun closeWorldMap(): Boolean {
        val desk = worldMap ?: return false
        desk.remove()
        worldMap = null
        worldMapListener?.let { world.mapHolder.onViewportChangedListener = it }
        worldMapListener = null
        return true
    }

    //region Right CityPanel

    private fun rebuildPanel(stageW: Float, stageH: Float) {
        panelGroup.clearChildren()
        val panelW = p(352f)
        val panelH = stageH - p(32f)
        val panelX = stageW - panelW
        panelGroup.setBounds(panelX, 0f, panelW, panelH)

        val current = currentRealConstruction()
        val queueTail = if (current != null) constructions.constructionQueue.drop(1) else emptyList()
        val footPoints = when {
            mode == Mode.Land -> 176f
            current == null -> 176f
            mode == Mode.Queue -> 206f + queueRowsHeightPoints(queueTail.size)
            mode == Mode.Specialists -> 176f
            else -> 206f
        }

        val topBoardH = p(182f)
        val footH = p(footPoints)
        val listTop = panelH - p(170f)
        val listH = if (mode == Mode.Land) p(100f) else (listTop - footH + p(12f)).coerceAtLeast(p(120f))

        // 1. Middle recessed dark list strip (behind top & bottom walnut boards)
        val listStrip = Table().apply {
            touchable = Touchable.enabled
            background = ImageGetter.getWhiteDotDrawable().tint(Color.valueOf("#0a121bf0"))
            pad(0f)
            // Left 4pt brass bevel edge
            add(ImageGetter.getDot(Color.valueOf("#8c7b55"))).width(p(4f)).growY()
            val inner = buildMiddleList()
            val scroll = Scroll(inner).apply {
                setScrollingDisabled(true, false)
                setOverscroll(false, false)
            }
            scroll.layout()
            scroll.scrollY = listScrollY.coerceIn(0f, scroll.maxY)
            scroll.updateVisualScroll()
            scroll.addListener(object : InputListener() {
                override fun scrolled(event: InputEvent?, x: Float, y: Float, amountX: Float, amountY: Float): Boolean {
                    listScrollY = scroll.scrollY
                    return false
                }
            })
            add(scroll).grow().pad(p(4f), 0f, p(14f), p(6f))
            clip = true
        }
        listStrip.setBounds(p(44f), listTop - listH, p(312f), listH)
        panelGroup.addActor(listStrip)

        // 2. Top walnut board
        val topBoard = buildTopBoard()
        topBoard.setBounds(0f, panelH - topBoardH + p(4f), p(360f), topBoardH)
        panelGroup.addActor(topBoard)

        // 3. Bottom walnut board
        val bottomBoard = if (mode == Mode.Land) buildBuyLandBoard() else buildConstructionBoard(current, queueTail, footPoints)
        bottomBoard.setBounds(0f, -p(4f), p(360f), footH + p(4f))
        panelGroup.addActor(bottomBoard)
    }

    private fun buildTopBoard(): Board {
        val board = Board().apply {
            pad(0f)
            touchable = Touchable.enabled
        }
        val content = Group().apply { isTransform = false }
        board.addActor(content)

        fun place(actor: Actor, x: Float, y: Float, w: Float, h: Float) {
            content.addActor(actor)
            actor.setBounds(p(x), p(182f - y - h), p(w), p(h))
        }

        val cityName = cityView.name.tr(hideIcons = true)
        val title = HudStyle.label(cityName, 20f, HudStyle.woodText, medium = true, translate = false).apply {
            setAlignment(Align.center)
            setEllipsis(true)
            touchable = Touchable.enabled
            onClickSuppressive {
                if (cityScreen.canChangeState) CityRenamePopup(cityScreen, cityView) { cityScreen.updateSync() }
            }
            hover(this, cityName)
        }
        place(title, 92f, 8f, 170f, 32f)

        val cities = cityScreen.viewableCities
        if (cities.size > 1) {
            val idx = cities.indexOfFirst { it == cityView }.coerceAtLeast(0)
            val prevCity = cities[(idx - 1 + cities.size) % cities.size]
            val nextCity = cities[(idx + 1) % cities.size]
            val prevBtn = Button(Button.ButtonStyle()).apply {
                name = "city-prev"
                val arrow = ImageGetter.getImage("OtherIcons/BackArrow").apply {
                    setSize(p(13f), p(13f))
                    color = HudStyle.woodQuiet
                }
                add(arrow).size(p(13f))
                onActivation(UncivSound.Paper) { cityScreen.page(-1) }
                hover(this, prevCity.name.tr(hideIcons = true))
            }
            val nextBtn = Button(Button.ButtonStyle()).apply {
                name = "city-next"
                val arrow = ImageGetter.getImage("OtherIcons/BackArrow").apply {
                    setSize(p(13f), p(13f))
                    setOrigin(Align.center)
                    rotateBy(180f)
                    color = HudStyle.woodQuiet
                }
                add(arrow).size(p(13f))
                onActivation(UncivSound.Paper) { cityScreen.page(1) }
                hover(this, nextCity.name.tr(hideIcons = true))
            }
            place(prevBtn, 62f, 10f, 28f, 28f)
            place(nextBtn, 262f, 10f, 28f, 28f)
        }

        val close = closeKey { cityScreen.exit() }.apply { name = "city-close" }
        clearBackShortcuts(close)
        place(close, 314f, 11f, 26f, 26f)

        // Population well
        val popWell = Well().apply {
            pad(0f)
            touchable = Touchable.enabled
            onActivation { DetailedStatsPopup(cityScreen).open() }
        }
        val popContent = Group().apply { isTransform = false }
        popWell.addActor(popContent)

        val foodHave = cityView.getFoodStored()
        val foodNeed = cityView.getFoodToNextPopulation().coerceAtLeast(1)
        val nation = cityView.owningCiv().getNation()
        val growthProgress = (foodHave.toFloat() / foodNeed).coerceIn(0f, 1f)
        val popRing = Stack().apply {
            add(Ring(null, null, 88f, growthProgress, Ring.Tone.Green))
            add(Table().apply { add(Nation(nation, 62f)).size(p(62f)) })
        }
        popRing.setBounds(p(2f), p(-2f), p(88f), p(88f))
        popContent.addActor(popRing)

        val popCount = cityView.getPopulationCount()
        val citizenWord = if (popCount == 1) "[1] citizen".tr() else "[$popCount] citizens".tr()
        val popLabel = HudStyle.label(citizenWord, 20f, HudStyle.text, medium = true, translate = false)
        popLabel.setBounds(p(102f), p(84f - 18f - 28f), p(222f), p(28f))
        popContent.addActor(popLabel)

        val (growthText, growthColor) = when {
            cityView.isInResistance() -> "In resistance ([${cityView.getFlag(CityFlags.Resistance)}] turns)".tr() to HudStyle.bad
            cityView.isStarving() -> {
                val turns = cityView.getNumTurnsToStarvation() ?: 1
                (if (turns == 1) "Starves in 1 turn".tr() else "Starves in [$turns] turns".tr()) to HudStyle.bad
            }
            cityView.getRuleset().units[constructions.currentConstructionName()]
                ?.hasUnique(UniqueType.ConvertFoodToProductionWhenConstructed) == true ->
                "Food converts to production".tr() to HudStyle.production
            cityView.isGrowing() -> {
                val turns = cityView.getNumTurnsToNewPopulation() ?: 1
                (if (turns == 1) "Grows in 1 turn".tr() else "Grows in [$turns] turns".tr()) to HudStyle.good
            }
            else -> "Stops growing".tr() to HudStyle.quiet
        }
        val growthLabel = HudStyle.label(growthText, 15.5f, growthColor, translate = false).apply { setEllipsis(true) }
        growthLabel.setBounds(p(102f), p(84f - 45f - 24f), p(222f), p(24f))
        popContent.addActor(growthLabel)

        val popTip = buildString {
            append("[$foodHave] of [$foodNeed] food for the next citizen".tr())
            if (cityView.isWeLoveTheKingDayActive())
                append("\n").append("We Love The King Day: [${cityView.getFlag(CityFlags.WeLoveTheKing)}] turns".tr())
            else if (cityView.demandedResource.isNotEmpty())
                append("\n").append("Demanding [${cityView.demandedResource}]".tr(hideIcons = true))
            append("\n").append("Click for detailed stats".tr())
        }
        hover(popWell, popTip)
        place(popWell, 10f, 46f, 334f, 84f)

        // 6-yield strip well
        val stats = cityView.getCurrentCityStats()
        val foodNet = cityView.foodForNextTurn()
        val yieldsWell = Well(plain = true).apply {
            pad(0f, p(6f), 0f, p(6f))
            touchable = Touchable.enabled
            onActivation { DetailedStatsPopup(cityScreen).open() }
        }
        val statEntries = buildList {
            add(Triple(YieldIcon.Food, foodNet.toStringSigned(), "Food left over each turn"))
            add(Triple(YieldIcon.Production, stats.production.roundToInt().tr(), "Production each turn"))
            add(Triple(YieldIcon.Science, stats.science.roundToInt().tr(), "Science each turn"))
            add(Triple(YieldIcon.Gold, stats.gold.roundToInt().tr(), "Gold each turn"))
            add(Triple(YieldIcon.Culture, stats.culture.roundToInt().tr(), "Culture each turn"))
            if (cityView.viewingCiv().isReligionEnabled())
                add(Triple(YieldIcon.Faith, stats.faith.roundToInt().tr(), "Faith each turn"))
        }
        for ((index, entry) in statEntries.withIndex()) {
            val (icon, text, tip) = entry
            if (index > 0) yieldsWell.add(ImageGetter.getDot(Color.valueOf("#6a5c4177"))).width(p(1f)).height(p(20f))
            val plain = icon == YieldIcon.Food || icon == YieldIcon.Production
            val amount = Amount(icon, text, 17f, plain = plain).apply {
                if (icon == YieldIcon.Food && foodNet < 0) label.style.fontColor = Color.valueOf("#ff9688")
                touchable = Touchable.enabled
                hover(this, tip)
            }
            yieldsWell.add(amount).expandX().center().height(p(32f))
        }
        place(yieldsWell, 10f, 136f, 334f, 34f)

        return board
    }

    private fun buildMiddleList(): Table = when (mode) {
        Mode.Land -> buildLandList()
        Mode.Specialists -> buildSpecialistsList()
        Mode.Build, Mode.Buy, Mode.Queue -> buildConstructionsList()
    }

    private fun buildConstructionsList(): Table {
        val list = Table().apply { top().left() }
        if (cityScreen.isSpying) {
            list.add(HudStyle.label("Spying on this city", 15f, HudStyle.quiet)).pad(p(14f)).left()
            return list
        }
        val buying = mode == Mode.Buy
        val gathered = choices.gather()
        val queue = constructions.constructionQueue
        val disabledNames = cityView.getDisabledConstructions()

        val categories = linkedMapOf(
            "Units" to ArrayList<ConstructionButtonDTO>(),
            "Buildings" to ArrayList<ConstructionButtonDTO>(),
            "Wonders" to ArrayList<ConstructionButtonDTO>(),
            "National Wonders" to ArrayList<ConstructionButtonDTO>(),
            "International Projects" to ArrayList<ConstructionButtonDTO>(),
            "Other" to ArrayList<ConstructionButtonDTO>(),
            "Disabled" to ArrayList<ConstructionButtonDTO>(),
        )
        for (dto in gathered) {
            val c = dto.construction
            val key = when {
                c.name in disabledNames -> "Disabled"
                c is BaseUnit -> "Units"
                c is Building -> when (c.type) {
                    BuildingType.Wonder -> "Wonders"
                    BuildingType.NationalWonder -> "National Wonders"
                    BuildingType.InternationalProject -> "International Projects"
                    else -> "Buildings"
                }
                else -> "Other"
            }
            categories[key]!!.add(dto)
        }

        val width = p(296f)
        for ((title, items) in categories) {
            if (items.isEmpty()) continue
            val isOpen = collapsedCategories[title] != true && (title != "Disabled" || collapsedCategories[title] == false)
            val heading = Heading(title, expanded = isOpen).apply {
                touchable = Touchable.enabled
                onActivation(UncivSound.Paper) {
                    collapsedCategories[title] = isOpen
                    update()
                }
            }
            list.add(heading).width(width).height(p(28f)).padTop(p(4f)).left().row()
            if (!isOpen) continue

            val sorted = items.sortedBy { dto ->
                if (buying) !canBuyAnyStat(dto.construction) else !isBuildableOrQueueable(dto, queue)
            }
            for ((index, dto) in sorted.withIndex()) {
                list.add(buildConstructionRow(dto, queue, buying, last = index == sorted.lastIndex))
                    .width(width).height(p(52f)).left().row()
            }
        }
        return list
    }

    private fun isBuildableOrQueueable(dto: ConstructionButtonDTO, queue: List<String>): Boolean {
        if (choices.canAddToQueue(dto.construction)) return true
        val building = dto.construction as? Building ?: return false
        return cityScreen.canCityBeChanged() && !constructions.getBuildingsToQueueBefore(building, queue).isNullOrEmpty()
    }

    private fun canBuyAnyStat(construction: IConstruction): Boolean {
        val nonPerp = construction as? INonPerpetualConstruction ?: return false
        return Stat.statsUsableToBuy.any { stat ->
            if (!cityView.canBePurchasedWithStat(nonPerp, stat)) return@any false
            val cost = constructions.getStatBuyCost(nonPerp, stat) ?: return@any false
            cityScreen.canChangeState && constructions.isConstructionPurchaseAllowed(nonPerp, stat, cost)
        }
    }

    private fun buildConstructionRow(dto: ConstructionButtonDTO, queue: List<String>, buying: Boolean, last: Boolean): Button {
        val c = dto.construction
        val canAdd = choices.canAddToQueue(c)
        val prereqs = if (!canAdd && c is Building && cityScreen.canCityBeChanged())
            constructions.getBuildingsToQueueBefore(c, queue).orEmpty()
        else emptyList()

        val buyStat: Stat?
        val buyCost: Int?
        val canAffordBuy: Boolean
        if (buying && c is INonPerpetualConstruction) {
            val goldShown = cityView.canBePurchasedWithStat(c, Stat.Gold)
            val faithShown = cityView.canBePurchasedWithStat(c, Stat.Faith)
            buyStat = when {
                goldShown -> Stat.Gold
                faithShown -> Stat.Faith
                else -> null
            }
            buyCost = buyStat?.let { constructions.getStatBuyCost(c, it) }
            val availableCurrency = buyStat?.let { cityView.getStatReserve(it) } ?: 0
            canAffordBuy = buyStat != null && buyCost != null && availableCurrency >= buyCost &&
                cityScreen.canChangeState && constructions.isConstructionPurchaseAllowed(c, buyStat, buyCost)
        } else {
            buyStat = null
            buyCost = null
            canAffordBuy = false
        }

        val off = if (buying) !canAffordBuy else (!canAdd && prereqs.isEmpty())
        val hoverBg = ImageGetter.getWhiteDotDrawable().tint(Color.valueOf("#255b8a66"))

        val row = Button(Button.ButtonStyle()).apply {
            name = "city-choice-${c.name}"
            touchable = Touchable.enabled
        }

        val line = Table().apply { left() }
        val kind = if (c is BaseUnit) Thing.Kind.Unit else if (c is Building) Thing.Kind.Building else Thing.Kind.Other
        val pic = if (c is PerpetualConstruction) {
            val iconDrawable = if (ImageGetter.imageExists("StatIcons/${c.name}")) ImageGetter.getDrawable("StatIcons/${c.name}")
            else Thing.relief(Thing.Kind.Other, "Timer") ?: ImageGetter.getDrawable("OtherIcons/Stop")
            Round(null, iconDrawable, 46f, off = off)
        } else Thing.create(kind, c.name, 46f, off = off)
        line.add(pic).size(p(46f)).padLeft(p(4f)).padRight(p(8f))

        val words = Table().apply {
            left()
            clip = true
        }
        words.add(HudStyle.label(c.name.tr(hideIcons = true), 17f, if (off) HudStyle.off else HudStyle.text,
            medium = true, translate = false).apply { setEllipsis(true) }).growX().minWidth(0f).left().row()

        val secondActor: Actor = if (buying) {
            when {
                buyStat != null && buyCost != null -> {
                    val icon = if (buyStat == Stat.Faith) YieldIcon.Faith else YieldIcon.Gold
                    val color = when {
                        !canAffordBuy -> HudStyle.bad
                        buyStat == Stat.Faith -> HudStyle.faith
                        else -> HudStyle.gold
                    }
                    Table().apply {
                        left()
                        add(Good(icon, 16f)).size(p(16f)).padRight(p(5f))
                        add(HudStyle.label(buyCost.tr(), 15f, color, medium = true, translate = false))
                    }
                }
                else -> HudStyle.label("Can only be built", 14.5f, Color.valueOf("#9aa5ad")).apply { setEllipsis(true) }
            }
        } else {
            val subText = when {
                off -> (dto.rejectionReason?.errorMessage?.tr(hideIcons = true)
                    ?: if (c.name in queue && c !is BaseUnit) "Already in the queue".tr()
                    else cityScreen.getProblemWithChanges()?.tr(hideIcons = true) ?: "The queue is full".tr())
                prereqs.isNotEmpty() -> "Together with [${prereqs.joinToString { it.name.tr(hideIcons = true) }}]".tr(hideIcons = true)
                c is PerpetualConstruction -> cityView.getProductionTooltip(c).trim()
                else -> {
                    val turns = constructions.turnsToConstruction(c.name)
                    if (turns > 999) "${Fonts.infinity}" else if (turns == 1) "1 turn".tr() else "[$turns] turns".tr()
                }
            }
            val subColor = when {
                off -> HudStyle.off
                prereqs.isNotEmpty() -> HudStyle.gold
                else -> HudStyle.quiet
            }
            HudStyle.label(subText, 14.5f, subColor, translate = false).apply { setEllipsis(true) }
        }
        words.add(secondActor).growX().minWidth(0f).left().padTop(p(1f))
        line.add(words).growX().minWidth(0f)

        // Optional right action: Faith alternate buy button in Buy mode, or '+' disc in Build/Queue mode
        if (buying && c is INonPerpetualConstruction && buyStat == Stat.Gold && cityView.canBePurchasedWithStat(c, Stat.Faith)) {
            val faithCost = constructions.getStatBuyCost(c, Stat.Faith)
            if (faithCost != null) {
                val faithOk = cityScreen.canChangeState && constructions.isConstructionPurchaseAllowed(c, Stat.Faith, faithCost)
                val faithBtn = Table().apply {
                    touchable = Touchable.enabled
                    pad(p(2f), p(6f), p(2f), p(6f))
                    add(Good(YieldIcon.Faith, 15f)).size(p(15f)).padRight(p(3f))
                    add(HudStyle.label(faithCost.tr(), 14f, if (faithOk) HudStyle.faith else Color.valueOf("#b8645a"), translate = false))
                    if (faithOk) onClickSuppressive { buyFactory.askToBuyConstruction(c, Stat.Faith) }
                }
                line.add(faithBtn).padRight(p(6f))
            }
        } else if (!buying && !off && currentRealConstruction() != null) {
            val plus = Disc("plus-blue", 26f, "OtherIcons/Plus").apply {
                touchable = Touchable.disabled
                isVisible = mode == Mode.Queue
            }
            line.add(plus).size(p(26f)).padLeft(p(4f)).padRight(p(8f))
            row.addListener(object : InputListener() {
                override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                    if (pointer == -1) {
                        row.background = hoverBg
                        plus.isVisible = true
                    }
                }
                override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                    if (pointer == -1) {
                        row.background = null
                        plus.isVisible = mode == Mode.Queue
                    }
                }
            })
        } else if (!off) {
            row.addListener(object : InputListener() {
                override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                    if (pointer == -1) row.background = hoverBg
                }
                override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                    if (pointer == -1) row.background = null
                }
            })
        }

        row.add(line).grow().row()
        if (!last) row.add(ImageGetter.getDot(Color.valueOf("#8f816366"))).growX().height(p(1f)).padLeft(p(54f))

        row.onClick(UncivSound.Silent) {
            if (buying) {
                if (canAffordBuy && c is INonPerpetualConstruction && buyStat != null) {
                    if (c is Building && c.hasCreateOneImprovementUnique()) {
                        cityScreen.startPickTileForCreatesOneImprovement(c, buyStat, true)
                    } else {
                        buyFactory.askToBuyConstruction(c, buyStat)
                    }
                }
            } else if (!off) {
                if (canAdd) {
                    choices.addToQueue(c)
                } else if (prereqs.isNotEmpty() && c is Building) {
                    if (c.hasCreateOneImprovementUnique()) {
                        cityScreen.startPickTileForCreatesOneImprovement(c, Stat.Gold, false)
                    } else if (cityView.tryAddToQueueWithRequirements(c)) {
                        SoundPlayer.play(choices.getSound(c))
                        cityView.tryReassignPopulation()
                    }
                }
                cityScreen.updateSync()
            }
        }
        if (cityScreen.canCityBeChanged()) {
            row.addContextMenu {
                CityScreenConstructionMenu(cityScreen.stage, row, cityView, c) {
                    cityView.tryReassignPopulation()
                    cityScreen.updateSync()
                }
            }
        }
        hover(row, buildConstructionTooltip(c, dto, buying, buyStat, buyCost, canAffordBuy))
        return row
    }

    private fun buildConstructionTooltip(
        c: IConstruction,
        dto: ConstructionButtonDTO,
        buying: Boolean,
        buyStat: Stat?,
        buyCost: Int?,
        canAffordBuy: Boolean,
    ): String = buildString {
        append(c.name.tr(hideIcons = true))
        if (c is INonPerpetualConstruction) {
            append("\n").append("Cost".tr()).append(": ").append(cityView.getConstructionProductionCost(c).tr())
        }
        val desc = ConstructionInfoCard.getDescription(cityView, c).trim()
        if (desc.isNotEmpty()) append("\n").append(desc.lineSequence().take(5).joinToString("\n"))
        if (buying) {
            if (buyStat == null) append("\n").append("Wonders can only be built, not bought.".tr())
            else if (!canAffordBuy && buyCost != null) {
                val have = cityView.getStatReserve(buyStat)
                append("\n").append("Needs [$buyCost] [${buyStat.name}], you have [$have]".tr())
            }
        } else if (dto.rejectionReason != null) {
            append("\n").append(dto.rejectionReason.errorMessage.tr(hideIcons = true))
        }
    }

    private fun buildSpecialistsList(): Table {
        val list = Table().apply { top().left() }
        val width = p(296f)

        // Citizen Focus block (7 round discs, matching city-specialists.jpg)
        val focusBlock = Table().apply {
            top().left()
            pad(p(10f), p(10f), p(8f), p(8f))
            add(HudStyle.label("Citizen focus".tr().uppercase(), 14f, HudStyle.woodQuiet, medium = true, translate = false))
                .left().padBottom(p(7f)).row()
            val discRow = Table().apply { left() }
            val currentFocus = cityView.getCityFocus()
            val aims = listOf(
                Triple(CityFocus.NoFocus, "default", "The city decides"),
                Triple(CityFocus.FoodFocus, "food", "Food"),
                Triple(CityFocus.ProductionFocus, "production", "Production"),
                Triple(CityFocus.ScienceFocus, "science", "Science"),
                Triple(CityFocus.GoldFocus, "gold", "Gold"),
                Triple(CityFocus.CultureFocus, "culture", "Culture"),
                Triple(CityFocus.FaithFocus, "faith", "Faith"),
            )
            for ((focus, iconKey, tip) in aims) {
                val on = focus == currentFocus
                val disc = Disc("focus-$iconKey-${if (on) "on" else "off"}", 35f, "StatIcons/${focus.name}", tip) {
                    if (cityScreen.canCityBeChanged()) {
                        cityView.trySetCityFocus(focus)
                        cityScreen.updateSync()
                    }
                }.apply { name = "city-focus-$iconKey" }
                discRow.add(disc).size(p(33f)).padRight(p(5f))
            }
            add(discRow).left().padLeft(p(4f))
        }
        list.add(focusBlock).width(width).left().row()

        // Built buildings grouped into Places for specialists, Buildings, Wonders
        val built = cityView.getBuiltBuildings().toList()
        val specialistBuildings = built.filter { it.type == BuildingType.Building && !it.newSpecialists().isEmpty() }.sortedBy { it.name }
        val otherBuildings = built.filter { it.type == BuildingType.Building && it.newSpecialists().isEmpty() }.sortedBy { it.name }
        val wonders = built.filter { it.type != BuildingType.Building }.sortedBy { it.name }

        val remainingAssigned = HashMap<String, Int>()
        for ((specName, count) in cityView.getNewSpecialists()) remainingAssigned[specName] = count

        fun addBuildingSection(title: String, buildings: List<Building>) {
            if (buildings.isEmpty()) return
            list.add(Heading(title)).width(width).height(p(28f)).padTop(p(4f)).left().row()
            for ((index, building) in buildings.withIndex()) {
                list.add(buildStandingRow(building, remainingAssigned, last = index == buildings.lastIndex))
                    .width(width).height(p(52f)).left().row()
            }
        }
        addBuildingSection("Places for specialists", specialistBuildings)
        addBuildingSection("Buildings", otherBuildings)
        addBuildingSection("Wonders", wonders)

        // Great People points breakdown (if any)
        val gpp = cityView.getGreatPersonPointsBreakdown()
        if (gpp.allNames.isNotEmpty()) {
            list.add(Heading("Great people")).width(width).height(p(28f)).padTop(p(4f)).left().row()
            val sums = gpp.sum()
            for ((index, gpName) in gpp.allNames.withIndex()) {
                val perTurn = sums[gpName]
                val have = cityView.viewingCiv().getGreatPersonPoints(gpName)
                val need = cityView.viewingCiv().getPointsRequiredForGreatPerson(gpName)
                val row = Button(Button.ButtonStyle()).apply {
                    touchable = Touchable.enabled
                    val line = Table().apply { left() }
                    line.add(Thing.create(Thing.Kind.Unit, gpName, 42f)).size(p(42f)).padLeft(p(6f)).padRight(p(8f))
                    val words = Table().apply { left(); clip = true }
                    words.add(HudStyle.label(gpName.tr(hideIcons = true), 16.5f, HudStyle.text, medium = true, translate = false).apply {
                        setEllipsis(true)
                    }).growX().minWidth(0f).left().row()
                    words.add(HudStyle.label("$have / $need (+$perTurn)", 14.5f, Color.valueOf("#b6c0c8"), translate = false)).left()
                    line.add(words).growX().minWidth(0f)
                    add(line).grow().row()
                    if (index < gpp.allNames.size - 1) add(ImageGetter.getDot(Color.valueOf("#8f816366"))).growX().height(p(1f)).padLeft(p(54f))
                    onActivation(UncivSound.Paper) { GreatPersonPointsBreakdownPopup(cityScreen, gpp, gpName) }
                }
                list.add(row).width(width).height(p(50f)).left().row()
            }
        }

        // Religion summary (if any followers)
        val followers = cityView.getNumberOfFollowers()
        if (followers.isNotEmpty() && cityView.viewingCiv().isReligionEnabled()) {
            list.add(Heading("Religion")).width(width).height(p(28f)).padTop(p(4f)).left().row()
            for ((religion, count) in followers) {
                val row = Table().apply {
                    pad(p(4f), p(10f), p(4f), p(10f))
                    add(Thing.create(Thing.Kind.Religion, religion, 30f)).size(p(30f)).padRight(p(8f))
                    add(HudStyle.label(religion.tr(hideIcons = true), 15.5f, HudStyle.text, translate = false).apply { setEllipsis(true) })
                        .growX().minWidth(0f).left()
                    add(HudStyle.label("[$count] followers".tr(), 14.5f, HudStyle.quiet, translate = false)).right()
                }
                list.add(row).width(width).height(p(38f)).left().row()
            }
        }

        return list
    }

    private fun buildStandingRow(building: Building, remainingAssigned: MutableMap<String, Int>, last: Boolean): Button {
        val selected = chosenBuilding?.name == building.name
        val hoverBg = ImageGetter.getWhiteDotDrawable().tint(Color.valueOf("#255b8a66"))
        val selectedBg = materialPatch(Material.BlueEnamel, "inlay") ?: hoverBg

        val row = Button(Button.ButtonStyle()).apply {
            name = "city-standing-${building.name}"
            if (selected) background = selectedBg
            touchable = Touchable.enabled
        }
        val line = Table().apply { left() }
        line.add(Thing.create(Thing.Kind.Building, building.name, 44f)).size(p(44f)).padLeft(p(5f)).padRight(p(8f))

        val words = Table().apply {
            left()
            clip = true
        }
        words.add(HudStyle.label(building.name.tr(hideIcons = true), 16.5f, HudStyle.text, medium = true, translate = false).apply {
            setEllipsis(true)
        }).growX().minWidth(0f).left().row()

        val brings = buildBuildingYieldsLine(building)
        words.add(brings).growX().minWidth(0f).left().padTop(p(2f))
        line.add(words).growX().minWidth(0f)

        // Specialist slot discs on the right
        val slots = building.newSpecialists()
        if (!slots.isEmpty()) {
            val places = Table().apply { right() }
            val free = cityView.getFreePopulation()
            for ((specName, count) in slots) {
                val assignedHere = min(count, remainingAssigned[specName] ?: 0)
                remainingAssigned[specName] = (remainingAssigned[specName] ?: 0) - assignedHere
                val specStats = cityView.getStatsOfSpecialist(specName)
                val statText = specStats.filter { abs(it.value) >= 0.05f }
                    .joinToString(", ") { "+${it.value.roundToInt()} ${it.key.name.tr()}" }
                for (i in 0 until count) {
                    val occupied = i < assignedHere
                    val tip = buildString {
                        append(specName.tr(hideIcons = true))
                        if (statText.isNotEmpty()) append("\n").append(statText)
                        if (!occupied) {
                            append("\n").append(if (free > 0) "Nobody works here.".tr()
                            else "All citizens have work. Take one off a tile first.".tr())
                        }
                    }
                    val disc = Disc(if (occupied) "tile-on" else "tile-off", 34f, "OtherIcons/Specialist", tip).apply {
                        name = "city-spec-${building.name}-$i"
                        onClickSuppressive {
                            if (!cityScreen.canCityBeChanged()) return@onClickSuppressive
                            if (occupied) {
                                cityView.tryUnassignSpecialist(specName)
                                cityScreen.updateSync()
                            } else if (free > 0) {
                                cityView.tryAssignSpecialist(specName)
                                cityScreen.updateSync()
                            } else {
                                ToastPopup("No unemployed citizens available", cityScreen)
                            }
                        }
                    }
                    places.add(disc).size(p(34f)).padLeft(p(4f))
                }
            }
            line.add(places).padRight(p(6f))
        }

        row.add(line).grow().row()
        if (!last) row.add(ImageGetter.getDot(Color.valueOf("#8f816366"))).growX().height(p(1f)).padLeft(p(54f))

        if (!selected) {
            row.addListener(object : InputListener() {
                override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                    if (pointer == -1) row.background = hoverBg
                }
                override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                    if (pointer == -1) row.background = null
                }
            })
        }
        row.onActivation(UncivSound.Paper) {
            chosenBuilding = if (selected) null else building
            update()
        }
        return row
    }

    private fun buildBuildingYieldsLine(building: Building): Table {
        val row = Table().apply { left() }
        val flat = cityView.getBuildingStats(building)
        val pct = cityView.getBuildingStatPercentageBonuses(building)
        for (stat in Stat.entries) {
            val f = flat[stat]
            val pVal = pct[stat]
            if (abs(f) < 0.05f && abs(pVal) < 0.05f) continue
            val icon = YieldIcon.entries.firstOrNull { it.name == stat.name } ?: continue
            val parts = mutableListOf<String>()
            if (abs(f) >= 0.05f) parts.add("+${f.roundToInt()}")
            if (abs(pVal) >= 0.05f) parts.add("+${pVal.roundToInt()}%")
            row.add(Good(icon, 15f)).size(p(15f)).padRight(p(3f))
            row.add(HudStyle.label(parts.joinToString(", "), 14f, HudStyle.text, translate = false)).padRight(p(8f))
        }
        if (building.maintenance > 0 && !cityScreen.hasFreeBuilding(building)) {
            row.add(Good(YieldIcon.Gold, 15f)).size(p(15f)).padRight(p(3f))
            row.add(HudStyle.label("−${building.maintenance}", 14f, Color.valueOf("#c98478"), translate = false))
        }
        if (!row.hasChildren()) {
            val note = if (building.cityStrength > 0) "+${building.cityStrength.toInt()} ${"Strength".tr()}"
            else if (cityScreen.hasFreeBuilding(building)) "Free".tr()
            else ""
            if (note.isNotEmpty()) row.add(HudStyle.label(note, 14f, HudStyle.quiet, translate = false).apply { setEllipsis(true) })
        }
        return row
    }

    private fun buildLandList(): Table {
        val list = Table().apply { top().left() }
        val width = p(296f)
        list.add(Heading("With culture")).width(width).height(p(28f)).padTop(p(4f)).left().row()

        val next = cityView.chooseNewTileToOwn()
        if (next == null) {
            list.add(HudStyle.label("No tile for culture expansion", 14.5f, HudStyle.quiet)).pad(p(10f)).left()
            return list
        }
        val turns = cultureExpansionTurns()
        val selected = chosenLandTile == next
        val row = Button(Button.ButtonStyle()).apply {
            name = "city-land-next"
            if (selected) background = materialPatch(Material.BlueEnamel, "inlay")
            touchable = Touchable.enabled
        }
        val line = Table().apply { left() }
        line.add(Round(terrainPicture(next), null, 46f)).size(p(46f)).padLeft(p(5f)).padRight(p(8f))
        val words = Table().apply { left(); clip = true }
        words.add(HudStyle.label(describeTile(next), 16.5f, HudStyle.text, medium = true, translate = false).apply {
            setEllipsis(true)
        }).growX().minWidth(0f).left().row()
        words.add(tileYieldsRow(next)).left().padTop(p(2f))
        line.add(words).growX().minWidth(0f)
        if (turns > 0) {
            val turnsText = if (turns == 1) "1 turn".tr() else "[$turns] turns".tr()
            line.add(HudStyle.label(turnsText, 15f, HudStyle.culture, medium = true, translate = false))
                .padLeft(p(6f)).padRight(p(10f))
        }
        row.add(line).grow()
        row.onActivation(UncivSound.Paper) {
            if (cityView.canBuyTile(next)) {
                chosenLandTile = next
                cityScreen.updateSync()
            }
        }
        hover(row, "[${cityView.getCultureStored()}] of [${cityView.getCultureToNextTile()}] culture".tr())
        list.add(row).width(width).height(p(56f)).left().row()
        return list
    }

    private fun buildConstructionBoard(current: IConstruction?, queueTail: List<String>, heightPoints: Float): Board {
        val board = Board().apply {
            pad(0f)
            touchable = Touchable.enabled
        }
        val content = Group().apply { isTransform = false }
        board.addActor(content)

        fun place(actor: Actor, x: Float, y: Float, w: Float, h: Float) {
            content.addActor(actor)
            actor.setBounds(p(x), p(heightPoints + 4f - y - h), p(w), p(h))
        }

        // Top Well: current construction or "Nothing is being built"
        val well = Well().apply { pad(0f) }
        val wellContent = Group().apply { isTransform = false }
        well.addActor(wellContent)

        if (current == null) {
            val ring = Stack().apply {
                add(Ring(null, null, 104f, 0f, Ring.Tone.Amber))
                add(Table().apply { add(Disc("alert-blue", 56f, "OtherIcons/ExclamationMark")).size(p(56f)) })
            }
            ring.setBounds(p(2f), p(-4f), p(104f), p(104f))
            wellContent.addActor(ring)
            val emptyLabel = HudStyle.label("Nothing is\nbeing built", 19f, HudStyle.production, medium = true)
            emptyLabel.setBounds(p(118f), p(96f - 22f - 52f), p(208f), p(52f))
            wellContent.addActor(emptyLabel)
        } else {
            val nonPerp = current as? INonPerpetualConstruction
            val done = if (nonPerp != null) constructions.getWorkDone(current.name) else 0
            val cost = if (nonPerp != null) cityView.getConstructionProductionCost(nonPerp).coerceAtLeast(1) else 1
            val progress = if (nonPerp != null) (done.toFloat() / cost).coerceIn(0f, 1f) else 1f
            val kind = if (current is BaseUnit) Thing.Kind.Unit else if (current is Building) Thing.Kind.Building else Thing.Kind.Other
            val picture = if (current is PerpetualConstruction) null else Thing.painting(kind, current.name)
            val fallback = if (current is PerpetualConstruction) {
                if (ImageGetter.imageExists("StatIcons/${current.name}")) ImageGetter.getDrawable("StatIcons/${current.name}")
                else Thing.relief(Thing.Kind.Other, "Timer") ?: ImageGetter.getDrawable("OtherIcons/Stop")
            } else Thing.relief(kind, current.name) ?: ImageGetter.getDrawable(kind.icon(current.name))

            val ring = Ring(picture, fallback, 104f, progress, Ring.Tone.Amber)
            ring.setBounds(p(2f), p(-4f), p(104f), p(104f))
            wellContent.addActor(ring)

            val nameLabel = HudStyle.label(current.name.tr(hideIcons = true), 20f, HudStyle.text, medium = true, translate = false).apply {
                setEllipsis(true)
            }
            nameLabel.setBounds(p(118f), p(96f - 11f - 28f), p(208f), p(28f))
            wellContent.addActor(nameLabel)

            val turnsLeft = if (nonPerp != null) constructions.turnsToConstruction(current.name) else -1
            val turnsText = when {
                nonPerp == null -> cityView.getProductionTooltip(current as PerpetualConstruction).trim()
                turnsLeft > 999 -> "${Fonts.infinity}"
                turnsLeft == 1 -> "1 turn left".tr()
                else -> "[$turnsLeft] turns left".tr()
            }
            val turnsLabel = HudStyle.label(turnsText, 16f, HudStyle.production, medium = true, translate = false).apply {
                setEllipsis(true)
            }
            turnsLabel.setBounds(p(118f), p(96f - 38f - 24f), p(208f), p(24f))
            wellContent.addActor(turnsLabel)

            if (nonPerp != null) {
                val prodLabel = HudStyle.label("[$done] of [$cost] production".tr(), 14.5f, HudStyle.quiet, translate = false).apply {
                    setEllipsis(true)
                }
                prodLabel.setBounds(p(118f), p(96f - 62f - 22f), p(208f), p(22f))
                wellContent.addActor(prodLabel)
            }
        }
        place(well, 10f, 12f, 334f, 96f)

        // Queue section (closed sockets in Build/Buy, expanded rows in Queue)
        val extraY: Float
        if (current != null && mode != Mode.Specialists) {
            if (mode == Mode.Queue) {
                val header = Table().apply {
                    touchable = Touchable.enabled
                    name = "city-queue-toggle"
                    add(HudStyle.label("Then".tr().uppercase(), 14.5f, HudStyle.woodQuiet, medium = true, translate = false)).left()
                    add().growX()
                    val count = constructions.constructionQueue.size
                    val maxQ = com.unciv.logic.city.CityConstructions.queueMaxSize
                    add(HudStyle.label("[$count] of [$maxQ]".tr(), 14.5f, HudStyle.woodQuiet, translate = false)).right()
                    onActivation(UncivSound.Paper) { setMode(Mode.Build) }
                }
                place(header, 14f, 112f, 326f, 30f)

                val qHeight = queueRowsHeightPoints(queueTail.size)
                val qTable = buildExpandedQueue(queueTail, current)
                place(qTable, 10f, 145f, 334f, qHeight)
                extraY = 30f + qHeight
            } else {
                val bar = buildClosedQueueBar(queueTail)
                place(bar, 14f, 112f, 326f, 30f)
                extraY = 30f
            }
        } else {
            extraY = 0f
        }

        // Bottom 2 buttons
        val btnY = 116f + extraY
        val buying = mode == Mode.Buy
        val leftBtn = if (buying) {
            Key("Build", KeyTone.Blue, icon = YieldIcon.Production) { setMode(Mode.Build) }
        } else {
            val buyReason = when {
                cityScreen.isSpying -> "This city belongs to somebody else"
                !cityScreen.canChangeState -> cityScreen.getProblemWithChanges()
                else -> null
            }
            Key("Buy", KeyTone.Blue, icon = YieldIcon.Gold, reason = buyReason) { setMode(Mode.Buy) }
        }.apply { name = "city-toggle-buy" }
        place(leftBtn, 10f, btnY, 162f, 36f)

        val backBtn = Key("Back to map", KeyTone.Blue) { cityScreen.exit() }.apply { name = "city-back-map" }
        place(backBtn, 182f, btnY, 162f, 36f)

        return board
    }

    private fun buildClosedQueueBar(queueTail: List<String>): Table {
        val bar = Table().apply {
            name = "city-queue-toggle"
            touchable = Touchable.enabled
            onActivation(UncivSound.Paper) { setMode(Mode.Queue) }
            val tip = if (queueTail.isEmpty()) "Nothing follows yet. Click something above, and it is built after this"
            else "Then: " + queueTail.joinToString(", ") { it.tr(hideIcons = true) }
            hover(this, tip)
        }
        bar.add(HudStyle.label("Then".tr().uppercase(), 14.5f, HudStyle.woodQuiet, medium = true, translate = false)).left()
        bar.add().growX()
        val shown = queueTail.take(if (queueTail.size > 6) 5 else 6)
        for (name in shown) {
            val c = constructions.getConstruction(name)
            val kind = if (c is BaseUnit) Thing.Kind.Unit else Thing.Kind.Building
            bar.add(Thing.create(kind, name, 30f)).size(p(30f)).padLeft(p(5f))
        }
        if (queueTail.size > 6) {
            bar.add(HudStyle.label("+${queueTail.size - 5}", 14.5f, HudStyle.woodText, medium = true, translate = false)).padLeft(p(6f))
        }
        if (queueTail.size < 6) {
            bar.add(makeSocket(plus = true)).size(p(28f)).padLeft(p(6f))
            repeat(max(0, 3 - queueTail.size - 1)) {
                bar.add(makeSocket(plus = false)).size(p(28f)).padLeft(p(6f))
            }
        }
        return bar
    }

    private fun makeSocket(plus: Boolean): Stack = Stack().apply {
        add(Image(ImageGetter.getCircleDrawable()).apply { color = Color.valueOf("#7d6d4b") })
        add(Table().apply {
            pad(p(1.5f))
            add(Image(ImageGetter.getCircleDrawable()).apply { color = Color.valueOf("#0c1014") }).grow()
        })
        if (plus) add(Table().apply {
            add(HudStyle.label("+", 17f, Color.valueOf("#c9b98f"), medium = true, translate = false)).center()
        })
    }

    private fun buildExpandedQueue(queueTail: List<String>, current: IConstruction): Actor {
        if (queueTail.isEmpty()) {
            return Table().apply {
                add(HudStyle.label("Nothing follows yet", 15f, HudStyle.quiet)).center()
            }
        }
        val list = Table().apply { top().left() }
        val fullQueue = constructions.constructionQueue
        var cumulative = if (current is INonPerpetualConstruction) constructions.turnsToConstruction(current.name, true, true) else Int.MAX_VALUE
        for ((offset, name) in queueTail.withIndex()) {
            val index = offset + 1
            val c = constructions.getConstruction(name)
            val ownTurns = if (c is PerpetualConstruction) Int.MAX_VALUE
            else constructions.turnsToConstruction(name, constructions.isFirstConstructionOfItsKind(fullQueue, index, name), false)
            if (cumulative != Int.MAX_VALUE && ownTurns != Int.MAX_VALUE) cumulative += ownTurns else cumulative = Int.MAX_VALUE

            val row = Table().apply {
                background = ImageGetter.getWhiteDotDrawable().tint(Color.valueOf("#0a121bcc"))
                pad(0f, p(4f), 0f, p(8f))
                touchable = Touchable.enabled
            }
            val kind = if (c is BaseUnit) Thing.Kind.Unit else Thing.Kind.Building
            row.add(Thing.create(kind, name, 38f)).size(p(38f)).padRight(p(8f))
            row.add(HudStyle.label(name.tr(hideIcons = true), 16f, HudStyle.text, medium = true, translate = false).apply {
                setEllipsis(true)
            }).growX().minWidth(0f).left()

            val turnsText = when {
                cumulative == Int.MAX_VALUE -> "${Fonts.infinity}"
                cumulative == 1 -> "1 turn".tr()
                else -> "[$cumulative] turns".tr()
            }
            row.add(HudStyle.label(turnsText, 14f, HudStyle.quiet, translate = false)).padRight(p(8f))

            if (cityScreen.canCityBeChanged()) {
                val upBtn = Button(Button.ButtonStyle()).apply {
                    val arrow = ImageGetter.getImage("OtherIcons/BackArrow").apply {
                        setSize(p(13f), p(13f))
                        setOrigin(Align.center)
                        rotateBy(-90f)
                        color = Color.valueOf("#d8c59e")
                    }
                    add(arrow).size(p(13f))
                    onClickSuppressive {
                        if (cityView.tryMoveEntry(index, index - 1)) {
                            SoundPlayer.play(UncivSound.Click)
                            cityView.tryReassignPopulation()
                            cityScreen.updateSync()
                        }
                    }
                    hover(this, "Move up")
                }
                row.add(upBtn).size(p(24f)).padRight(p(4f))

                val removeBtn = Disc("out-steel", 25f, "OtherIcons/Close", "Take it out") {
                    SoundPlayer.play(UncivSound.Click)
                    if (cityView.tryRemoveFromQueue(index, false)) cityView.tryReassignPopulation()
                    cityScreen.updateSync()
                }.apply { this.name = "city-queue-remove-$offset" }
                row.add(removeBtn).size(p(25f))
            }

            list.add(row).width(p(334f)).height(p(44f)).padBottom(p(2f)).row()
        }
        return if (queueTail.size > 5) Scroll(list) else list
    }

    private fun buildBuyLandBoard(): Board {
        val board = Board().apply {
            pad(0f)
            touchable = Touchable.enabled
        }
        val content = Group().apply { isTransform = false }
        board.addActor(content)

        fun place(actor: Actor, x: Float, y: Float, w: Float, h: Float) {
            content.addActor(actor)
            actor.setBounds(p(x), p(180f - y - h), p(w), p(h))
        }

        val tile = chosenLandTile?.takeIf { cityView.canBuyTile(it) }
        val gold = cityView.viewingCiv().gold
        val price = tile?.let { cityView.getGoldCostOfTile(it) } ?: 0

        val well = Well().apply { pad(0f) }
        val wellContent = Group().apply { isTransform = false }
        well.addActor(wellContent)

        if (tile == null) {
            val empty = HudStyle.label("No tile chosen", 16f, HudStyle.quiet).apply { setAlignment(Align.center) }
            empty.setBounds(0f, 0f, p(334f), p(96f))
            wellContent.addActor(empty)
        } else {
            val ring = Ring(terrainPicture(tile), null, 104f, 0f)
            ring.setBounds(p(2f), p(-4f), p(104f), p(104f))
            wellContent.addActor(ring)

            val nameLabel = HudStyle.label(describeTile(tile), 20f, HudStyle.text, medium = true, translate = false).apply {
                setEllipsis(true)
            }
            nameLabel.setBounds(p(118f), p(96f - 13f - 28f), p(208f), p(28f))
            wellContent.addActor(nameLabel)

            val yields = tileYieldsRow(tile)
            yields.setBounds(p(118f), p(96f - 41f - 24f), p(208f), p(24f))
            wellContent.addActor(yields)

            val balanceText = if (price > gold) "[${price - gold}] gold missing".tr() else "[${gold - price}] gold left after that".tr()
            val balanceColor = if (price > gold) HudStyle.bad else Color.valueOf("#b6c0c8")
            val balanceLabel = HudStyle.label(balanceText, 14.5f, balanceColor, translate = false).apply { setEllipsis(true) }
            balanceLabel.setBounds(p(118f), p(96f - 67f - 22f), p(208f), p(22f))
            wellContent.addActor(balanceLabel)
        }
        place(well, 10f, 12f, 334f, 96f)

        val buyReason = when {
            !cityScreen.canChangeState -> cityScreen.getProblemWithChanges()
            tile == null -> "Click a tile with a price first"
            price > gold -> "You have [$gold] gold, it costs [$price]"
            else -> null
        }
        val buyLabel = if (tile != null) "Buy for [$price]".tr() else "Buy".tr()
        val buyBtn = Key(buyLabel, KeyTone.Blue, icon = YieldIcon.Gold, reason = buyReason) {
            if (tile != null && cityView.tryBuyTile(tile)) {
                SoundPlayer.play(UncivSound.Coin)
                chosenLandTile = cityView.chooseNewTileToOwn()?.takeIf { cityView.canBuyTile(it) }
                    ?: findPurchasableTiles().firstOrNull()
                cityScreen.updateSync()
            }
        }.apply { name = "city-buy-land-confirm" }
        place(buyBtn, 10f, 116f, 162f, 36f)

        val backBtn = Key("Back to city", KeyTone.Blue) { setMode(Mode.Build) }.apply { name = "city-back-city" }
        place(backBtn, 182f, 116f, 162f, 36f)

        return board
    }

    //endregion
    //region Mode discs, FreeCitizens, More menu, OneBuilding

    private fun rebuildOrders(stageW: Float) {
        ordersGroup.clearChildren()
        val panelLeft = stageW - p(352f)
        val startX = panelLeft - p(194f)
        val y = p(12f)
        val discs = listOf(
            Triple("worked-blue", "Citizens on the land", Mode.Build),
            Triple(if (mode == Mode.Land) "land-on" else "land-blue", "Buy land", Mode.Land),
            Triple(if (mode == Mode.Specialists) "specialists-on" else "specialists-blue", "Specialists and buildings", Mode.Specialists),
        )
        for ((index, entry) in discs.withIndex()) {
            val (asset, tip, target) = entry
            val disc = Disc(asset, 44f, "OtherIcons/Cities", tip) { setMode(target) }.apply {
                name = "city-mode-${target.name.lowercase()}"
            }
            disc.setPosition(startX + index * p(50f), y)
            ordersGroup.addActor(disc)
        }
        val moreDisc = Disc(if (moreOpen) "more-on" else "more-blue", 44f, "OtherIcons/MenuIcon", if (moreOpen) null else "More") {
            moreOpen = !moreOpen
            chosenBuilding = null
            update()
        }.apply { name = "city-mode-more" }
        moreDisc.setPosition(startX + 3 * p(50f), y)
        ordersGroup.addActor(moreDisc)
    }

    private fun rebuildFreeBadge(stageW: Float) {
        freeBadgeHolder.clearChildren()
        val free = cityView.getFreePopulation()
        if (free <= 0) return
        val panelLeft = stageW - p(352f)
        val badge = Board().apply {
            pad(0f, p(10f), 0f, p(12f))
            touchable = Touchable.enabled
            val heads = Group().apply {
                isTransform = false
                val count = min(3, free)
                setSize(p(30f + (count - 1) * 17f), p(30f))
                for (i in 0 until count) {
                    InterfaceArt.icon("discs/tile-off")?.let { icon ->
                        addActor(Image(icon).apply { setBounds(p(i * 17f), 0f, p(30f), p(30f)) })
                    }
                }
            }
            add(heads).size(heads.width, p(30f)).padRight(p(8f))
            add(HudStyle.label("[$free] without work".tr(), 15.5f, HudStyle.text, medium = true, translate = false))
            onActivation(UncivSound.Paper) {
                if (cityScreen.canCityBeChanged()) {
                    cityView.tryReassignPopulation()
                    cityScreen.updateSync()
                }
            }
            hover(this, "A citizen without work makes 1 production. Click a dark head to send one there")
        }
        badge.setBounds(panelLeft - p(208f), p(60f), p(188f), p(40f))
        freeBadgeHolder.addActor(badge)
    }

    private fun rebuildMoreMenu(stageW: Float, stageH: Float) {
        moreHolder.clearChildren()
        if (!moreOpen) return
        val panelLeft = stageW - p(352f)
        val board = Board(Align.bottomRight).apply {
            name = "city-more-board"
            touchable = Touchable.enabled
            pad(p(6f), p(10f), p(6f), p(10f))
        }
        fun addRow(label: String, iconName: String, action: () -> Unit) {
            val row = Table().apply {
                touchable = Touchable.enabled
                add(Thing.create(Thing.Kind.Other, iconName, 36f)).size(p(36f)).padRight(p(10f))
                add(HudStyle.label(label, 16.5f, HudStyle.woodText, medium = true)).growX().left()
                onActivation(UncivSound.Paper) {
                    moreOpen = false
                    action()
                }
            }
            board.add(row).width(p(208f)).height(p(44f)).left().row()
        }
        addRow("Then build …", "Timer") { setMode(Mode.Queue) }
        if (cityScreen.canChangeState) {
            addRow("Rename the city", "Pencil") {
                CityRenamePopup(cityScreen, cityView) { cityScreen.updateSync() }
            }
        }
        addRow("Detailed stats", "Question") { DetailedStatsPopup(cityScreen).open() }
        if (cityScreen.canCityBeChanged()) {
            val avoidLabel = if (cityView.avoidGrowth) "Allow growth" else "Avoid growth"
            addRow(avoidLabel, "Question") {
                cityView.tryToggleAvoidGrowth()
                cityScreen.updateSync()
            }
            addRow("Reset citizens", "Timer") {
                cityView.tryReassignPopulation(resetLocked = true)
                cityScreen.updateSync()
            }
        }
        val canAnnex = !cityView.viewingCiv().hasUnique(UniqueType.MayNotAnnexCities)
        if (cityScreen.canChangeState) {
            when {
                cityView.isPuppet() && canAnnex -> addRow("Annex city", "Pencil") {
                    cityView.tryAnnexCity()
                    cityScreen.updateSync()
                }
                cityView.isBeingRazed() -> addRow("Stop razing city", "Pencil") {
                    cityView.trySetRazing(false)
                    cityScreen.updateSync()
                }
                cityView.canBeDestroyed() && canAnnex -> addRow("Raze city", "Pencil") {
                    cityView.trySetRazing(true)
                    cityScreen.updateSync()
                }
            }
        }
        board.pack()
        val bottom = if (cityView.getFreePopulation() > 0) p(110f) else p(62f)
        board.setPosition(panelLeft - p(14f), bottom.coerceAtMost(stageH - board.height - p(40f)), Align.bottomRight)
        moreHolder.addActor(board)
    }

    private var confirmSell = false

    private fun rebuildOneBuilding(stageW: Float, stageH: Float) {
        oneBuildingHolder.clearChildren()
        val building = chosenBuilding ?: run { confirmSell = false; return }
        val panelLeft = stageW - p(352f)
        val wonder = building.type != BuildingType.Building
        val sellGold = cityView.getGoldForSellingBuilding(building.name)
        val canSell = !wonder && sellGold > 0 && cityScreen.canCityBeChanged() && building.isSellable()
        val hPoints = if (confirmSell && canSell) 296f else 268f

        val board = Board(Align.bottomLeft).apply {
            name = "city-one-building"
            pad(0f)
            touchable = Touchable.enabled
        }
        val content = Group().apply { isTransform = false }
        board.addActor(content)

        fun place(actor: Actor, x: Float, y: Float, w: Float, h: Float) {
            content.addActor(actor)
            actor.setBounds(p(x), p(hPoints - y - h), p(w), p(h))
        }

        val close = closeKey { chosenBuilding = null; confirmSell = false; update() }
        clearBackShortcuts(close)
        place(close, 246f, 11f, 26f, 26f)

        place(Thing.create(Thing.Kind.Building, building.name, 88f), 14f, 18f, 88f, 88f)
        val title = HudStyle.label(building.name.tr(hideIcons = true), 19f, HudStyle.woodText, medium = true, translate = false).apply {
            wrap = true
        }
        place(title, 112f, 32f, 132f, 64f)

        val well = Well().apply {
            pad(p(9f), p(12f), p(9f), p(12f))
            top().left()
            val flat = cityView.getBuildingStats(building)
            val pct = cityView.getBuildingStatPercentageBonuses(building)
            for (stat in Stat.entries) {
                val f = flat[stat]
                val pv = pct[stat]
                val icon = YieldIcon.entries.firstOrNull { it.name == stat.name } ?: continue
                if (abs(f) >= 0.05f) {
                    add(Table().apply {
                        left()
                        add(Good(icon, 18f)).size(p(18f)).padRight(p(8f))
                        add(HudStyle.label("+${f.roundToInt()} ${"each turn".tr()}", 15f, HudStyle.text, translate = false))
                    }).left().padBottom(p(4f)).row()
                }
                if (abs(pv) >= 0.05f) {
                    add(Table().apply {
                        left()
                        add(Good(icon, 18f)).size(p(18f)).padRight(p(8f))
                        add(HudStyle.label("+${pv.roundToInt()}% ${"in this city".tr()}", 15f, HudStyle.text, translate = false))
                    }).left().padBottom(p(4f)).row()
                }
            }
            if (building.maintenance > 0 && !cityScreen.hasFreeBuilding(building)) {
                add(Table().apply {
                    left()
                    add(Good(YieldIcon.Gold, 18f)).size(p(18f)).padRight(p(8f))
                    add(HudStyle.label("−${building.maintenance} ${"each turn to keep it".tr()}", 15f, HudStyle.bad, translate = false))
                }).left().padBottom(p(4f)).row()
            }
            if (!hasChildren()) {
                val desc = ConstructionInfoCard.getDescription(cityView, building).lineSequence().take(3).joinToString("\n")
                add(HudStyle.label(desc, 14.5f, HudStyle.text, translate = false).apply { wrap = true }).width(p(236f)).left()
            }
        }
        place(well, 12f, 116f, 262f, if (!canSell) 138f else 92f)

        if (canSell) {
            if (confirmSell) {
                val warn = HudStyle.label("This can't be undone.", 15f, HudStyle.woodText).apply { setAlignment(Align.center) }
                place(warn, 14f, 214f, 258f, 26f)
                val sellBtn = Key("Sell for [$sellGold]", KeyTone.Red, icon = YieldIcon.Gold) {
                    cityView.trySellBuilding(building)
                    chosenBuilding = null
                    confirmSell = false
                    cityScreen.updateSync()
                }
                place(sellBtn, 12f, 246f, 150f, 36f)
                val keepBtn = Key("Keep it", KeyTone.Dark) {
                    confirmSell = false
                    update()
                }
                place(keepBtn, 170f, 246f, 104f, 36f)
            } else {
                val reason = if (cityView.hasSoldBuildingThisTurn()) "Only one building in a city can be sold each turn" else null
                val sellBtn = Key("Sell for [$sellGold] gold", KeyTone.Dark, icon = YieldIcon.Gold, reason = reason) {
                    confirmSell = true
                    update()
                }
                place(sellBtn, 12f, 218f, 262f, 36f)
            }
        }

        board.setBounds(panelLeft - p(262f), stageH - p(222f) - p(hPoints), p(292f), p(hPoints))
        oneBuildingHolder.addActor(board)
    }

    //endregion
    //region Helpers

    private fun currentRealConstruction(): IConstruction? {
        val name = constructions.currentConstructionName()
        if (name.isEmpty() || name == PerpetualConstruction.Idle.name && constructions.constructionQueue.size == 1) return null
        return constructions.getConstruction(name)
    }

    private fun queueRowsHeightPoints(count: Int): Float = max(1, min(5, count)) * 46f + 4f

    private fun findPurchasableTiles(): List<TileView> =
        cityView.getCenterTile().getExploredTilesInDistance(cityView.getExpandRange())
            .filter { cityView.canBuyTile(it) }
            .toList()

    private fun describeTile(tile: TileView): String {
        val civ = cityView.viewingCiv()
        val parts = mutableListOf(tile.baseTerrain.tr(hideIcons = true))
        val resource = tile.getViewableResource(civ)
        when {
            resource != null -> parts.add(resource.name.tr(hideIcons = true))
            tile.terrainFeatures.isNotEmpty() -> parts.addAll(tile.terrainFeatures.map { it.tr(hideIcons = true) })
            tile.isAdjacentToRiver() -> parts.add("River".tr())
        }
        return parts.joinToString(", ")
    }

    private fun terrainPicture(tile: TileView): String = when {
        tile.terrainFeatures.any { it.contains("Forest") || it.contains("Jungle") } ->
            if (tile.getViewableResource(cityView.viewingCiv()) != null) "city/land-deer" else "city/land-se"
        tile.terrainFeatures.any { it.contains("Hill") } || tile.baseTerrain == "Hill" -> "city/land-hill"
        tile.isAdjacentToRiver() -> "city/land-river"
        tile.baseTerrain == "Plains" -> "city/land-plains"
        else -> "city/land-ne"
    }

    private fun tileYieldsRow(tile: TileView) = Table().apply {
        left()
        for ((stat, amount) in tile.getShownTileStats(cityView.viewingCiv(), cityView)) {
            val whole = amount.roundToInt()
            if (whole == 0) continue
            val icon = YieldIcon.entries.firstOrNull { it.name == stat.name } ?: continue
            add(Amount(icon, whole.tr(), 17f, plain = true)).padRight(p(11f))
        }
    }

    private fun clearBackShortcuts(actor: Actor) {
        actor.keyShortcuts.clear()
        if (actor is Group) for (child in actor.children) clearBackShortcuts(child)
    }

    private fun p(points: Float) = HudStyle.points(points)

    override fun dispose() {
        closeWorldMap()
        savedViewportListener?.let { world.mapHolder.onViewportChangedListener = it }
        shelfTexture?.dispose()
        parchmentTexture?.dispose()
    }
}
