package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Button
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.Scaling
import com.unciv.Constants
import com.unciv.UncivGame
import com.unciv.logic.civilization.PlayerType
import com.unciv.logic.map.MapGeneratedMainType
import com.unciv.logic.map.MapSize
import com.unciv.logic.map.MapType
import com.unciv.models.UncivSound
import com.unciv.models.metadata.BaseRuleset
import com.unciv.models.metadata.GameSetupInfo
import com.unciv.models.metadata.Player
import com.unciv.models.ruleset.Ruleset
import com.unciv.models.ruleset.RulesetCache
import com.unciv.models.ruleset.nation.Nation as RulesetNation
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.objectdescriptions.BaseUnitDescriptions
import com.unciv.ui.objectdescriptions.BuildingDescriptions
import com.unciv.ui.popups.ConfirmPopup
import com.unciv.ui.screens.newgamescreen.NewGameScreen
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Full-screen three-page New Game desk matching prototype/screens/newgame.js,
 * newgame/empire.js, newgame/world.js, newgame/rules.js, and prototype/pictures/newgame*.jpg.
 */
internal class NewGameDesk(
    private val screen: NewGameScreen,
    private val onStartGame: () -> Unit,
    private val onClose: () -> Unit,
    private val onResetDefaults: () -> Unit,
) : Table(), Disposable {

    enum class Page { Empire, World, Rules }

    private val setup: GameSetupInfo get() = screen.gameSetupInfo
    private val params get() = setup.gameParameters
    private val mapParams get() = setup.mapParameters
    private val ruleset: Ruleset get() = screen.ruleset

    private var activePage = Page.Empire
    private var moreWorldOpen = false
    private var moreRulesOpen = false
    private var editingOpponentIndex: Int? = null
    private var validationError = ""

    // Owned textures disposed on close/rebuild
    private val pictures = Pictures()
    private var randomMapSelected = mapParams.type !in MapType.allValues
    private var ownedLargeMapTex: Texture? = null
    private var ownedMiniMapTex: Texture? = null
    private val kindThumbTextures = HashMap<String, Texture>()
    private var previewSeed = (mapParams.seed % 997L).toInt().let { if (it <= 0) 4 else it }

    private fun p(points: Float) = HudStyle.points(points)
    private fun yTop(containerH: Float, topPts: Float, heightPts: Float = 0f) =
        containerH - p(topPts + heightPts)

    init {
        setFillParent(true)
        ensureHumanPlayer()

        screen.globalShortcuts.add(KeyCharAndCode.ESC) {
            when {
                moreWorldOpen || moreRulesOpen || editingOpponentIndex != null -> {
                    moreWorldOpen = false
                    moreRulesOpen = false
                    editingOpponentIndex = null
                    rebuild()
                }
                else -> onClose()
            }
        }
        screen.globalShortcuts.add(KeyCharAndCode.BACK) { onClose() }

        rebuild()
    }

    fun showPage(page: Page) {
        if (activePage == page && !moreWorldOpen && !moreRulesOpen && editingOpponentIndex == null) return
        activePage = page
        moreWorldOpen = false
        moreRulesOpen = false
        editingOpponentIndex = null
        rebuild()
    }

    fun showValidationMessage(message: String) {
        validationError = message
        rebuild()
    }

    private fun ensureHumanPlayer(): Player {
        val existing = params.players.firstOrNull { it.playerType == PlayerType.Human }
        if (existing != null) return existing
        val created = Player(Constants.random, PlayerType.Human)
        params.players.add(0, created)
        return created
    }

    private fun majorNations(): List<RulesetNation> =
        ruleset.nations.values
            .filter { it.isMajorCiv && it.name != Constants.spectator }
            .sortedBy { shortNationName(it.name) }

    private fun shortNationName(name: String) = name.removePrefix("The ")

    private fun disposeDynamicTextures() {
        ownedLargeMapTex?.dispose()
        ownedLargeMapTex = null
        ownedMiniMapTex?.dispose()
        ownedMiniMapTex = null
    }

    private fun thumbForKind(spec: WorldPainter.MapKindSpec, highlight: Boolean = false): Texture =
        kindThumbTextures.getOrPut("${spec.mapType}:$highlight") {
            WorldPainter.paintExample(spec, radius = 7, seed = 4, widthPx = 180, heightPx = 202, plain = true, highlight = highlight)
        }

    private fun rebuild() {
        disposeDynamicTextures()
        clearChildren()

        val pageKeys = Keys(
            listOf("Your empire", "The world", "Rules"),
            selected = activePage.ordinal,
        ) { idx ->
            showPage(Page.entries[idx])
        }
        // Tag keys for PrototypeLook navigation checks
        val keyNames = listOf("newgame-tab-empire", "newgame-tab-world", "newgame-tab-rules")
        for ((idx, cell) in pageKeys.cells.withIndex()) {
            if (idx < keyNames.size) cell.actor?.name = keyNames[idx]
        }

        val desk = Screen("New game", Material.GreenLeather, keys = pageKeys, strip = null, onClose = onClose)
        desk.contents.pad(0f)
        desk.contents.clip = true

        val containerW = (screen.stage.width - p(48f)).coerceAtLeast(p(1200f))
        val containerH = (screen.stage.height - p(56f + 3f + 42f)).coerceAtLeast(p(660f))
        val wPts = containerW / p(1f)
        val layer = Group().apply {
            isTransform = false
            setSize(containerW, containerH)
        }

        when (activePage) {
            Page.Empire -> buildEmpirePage(layer, wPts, containerH)
            Page.World -> buildWorldPage(layer, wPts, containerH)
            Page.Rules -> buildRulesPage(layer, wPts, containerH)
        }

        // Bottom persistent Start walnut board (h = 97pt)
        val startBar = buildStartBoard(wPts)
        startBar.setBounds(p(2f), p(2f), p(wPts - 4f), p(97f))
        layer.addActor(startBar)

        desk.contents.add(layer).grow()
        add(desk).grow()
    }

    // -------------------------------------------------------------------------
    // Circular Nation Sign (matches prototype/screens/newgame/signs.js)
    // -------------------------------------------------------------------------

    private fun nationSign(nationName: String, size: Float, selected: Boolean = false, onClick: (() -> Unit)? = null): Group {
        val g = Group().apply {
            isTransform = false
            val side = p(size)
            setSize(side, side)
            val circle = ImageGetter.getCircleDrawable()
            if (selected) {
                val halo = p(5.5f)
                addActor(Image(circle).apply {
                    color = Color.valueOf("#05070a")
                    setBounds(-halo - p(1.5f), -halo - p(1.5f), side + (halo + p(1.5f)) * 2f, side + (halo + p(1.5f)) * 2f)
                })
                addActor(Image(circle).apply {
                    color = Color.valueOf("#e4d9c1")
                    setBounds(-halo, -halo, side + halo * 2f, side + halo * 2f)
                })
            }
            addActor(Image(circle).apply {
                color = Color.valueOf("#05070a")
                setBounds(-p(1f), -p(1f), side + p(2f), side + p(2f))
            })
            addActor(Image(circle).apply {
                color = Color.valueOf("#9a8b6c")
                setBounds(0f, 0f, side, side)
            })
            val rim = p(if (size > 56f) 3f else 2.5f)
            addActor(Image(circle).apply {
                color = Color.valueOf("#05080c")
                setBounds(rim, rim, side - rim * 2f, side - rim * 2f)
            })
            val innerInset = rim + p(1.5f)
            val nation = ruleset.nations[nationName]
            val bgColor = if (nation != null) Nation.enamelColor(nation) else Color.valueOf("#3c4046")
            val inkColor = if (nation != null) Nation.emblemColor(nation, bgColor) else Color.valueOf("#e1ded4")
            addActor(Image(circle).apply {
                color = bgColor
                setBounds(innerInset, innerInset, side - innerInset * 2f, side - innerInset * 2f)
            })

            val flatIcon = InterfaceArt.icon("flat/nation/$nationName")
                ?: if (nation == null) InterfaceArt.icon("flat/nation/Random")
                else InterfaceArt.icon("nations/${nationName.lowercase()}")
                ?: ImageGetter.getDrawable("NationIcons/$nationName")
            val markInset = side * 0.20f
            addActor(Image(flatIcon, Scaling.fit).apply {
                if (InterfaceArt.region("flat/nation/$nationName") != null || nation == null || InterfaceArt.region("nations/${nationName.lowercase()}") == null) {
                    color = inkColor
                }
                setBounds(markInset, markInset, side - markInset * 2f, side - markInset * 2f)
            })
            if (onClick != null) {
                touchable = Touchable.enabled
                onActivation(UncivSound.Paper) { onClick() }
            } else {
                touchable = Touchable.disabled
            }
        }
        return g
    }

    // -------------------------------------------------------------------------
    // Page 1: Your Empire (newgame.jpg)
    // -------------------------------------------------------------------------

    private fun buildEmpirePage(layer: Group, wPts: Float, containerH: Float) {
        val human = ensureHumanPlayer()
        val chosenName = human.chosenCiv
        val chosenNation = ruleset.nations[chosenName]

        // Left 7-column scrollable grid of nation signs
        val grid = Table().apply { top().left() }
        val entries = listOf(Constants.random) + majorNations().map { it.name }
        val cols = 7
        for ((index, nationName) in entries.withIndex()) {
            val isOn = nationName == chosenName
            val cellBox = Table().apply {
                top().center()
                touchable = Touchable.enabled
                add(nationSign(nationName, 78f, selected = isOn) {
                    selectHumanNation(nationName)
                }).size(p(78f)).padTop(p(8f)).padBottom(p(9f)).row()
                val display = if (nationName == Constants.random) "Random".tr() else shortNationName(nationName).tr(hideIcons = true)
                add(
                    HudStyle.label(display, 15f, if (isOn) Color.WHITE else Color.valueOf("#cfd3c4"), medium = isOn, translate = false).apply {
                        setAlignment(Align.center)
                        setEllipsis(true)
                    }
                ).width(p(96f))
                onActivation(UncivSound.Paper) { selectHumanNation(nationName) }
            }
            val cell = grid.add(cellBox).size(p(101f), p(128f))
            if ((index + 1) % cols == 0) cell.row()
        }
        val gridScroll = Scroll(grid).apply {
            setFadeScrollBars(true)
            setBounds(p(20f), yTop(containerH, 16f, 672f), p(724f), p(672f))
        }
        layer.addActor(gridScroll)

        // Center hanging banner (x=752, y=14, h=664)
        val bannerX = ((wPts - 1552f) * 0.35f + 752f).coerceAtLeast(746f)
        val fakeBanner = buildNationBanner(chosenNation, 664f).apply {
            setPosition(p(bannerX), yTop(containerH, 14f, 664f))
        }
        layer.addActor(fakeBanner)

        // Right info column (x=1168, w=364)
        val rightX = (bannerX + 412f).coerceAtLeast(1130f)
        val rightW = (wPts - rightX - 24f).coerceAtLeast(280f)
        val infoTable = Table().apply {
            top().left()
            setBounds(p(rightX), yTop(containerH, 34f, 650f), p(rightW), p(650f))
        }

        val titleText = if (chosenNation == null) "Random".tr() else shortNationName(chosenNation.name).tr(hideIcons = true)
        infoTable.add(HudStyle.label(titleText, 44f, HudStyle.woodText, medium = true, translate = false)).left().row()

        val leaderText = chosenNation?.leaderName?.takeIf { it.isNotBlank() }?.tr(hideIcons = true) ?: "Whoever you get".tr()
        infoTable.add(HudStyle.label(leaderText, 20f, Color.valueOf("#cfd3c4"), translate = false)).left().padTop(p(6f)).row()

        if (chosenNation == null) {
            infoTable.add(HudStyle.label("You find out on the first turn.", 18f, Color.valueOf("#dcdccf")).apply { wrap = true })
                .width(p(rightW)).left().padTop(p(24f)).row()
        } else {
            infoTable.add(ImageGetter.getDot(Color.valueOf("#8f816399"))).width(p(rightW)).height(p(1.5f))
                .padTop(p(18f)).padBottom(p(15f)).row()

            // Unique ability
            val abilityTitle = chosenNation.uniqueName.ifEmpty { "Unique ability" }.tr(hideIcons = true).uppercase()
            infoTable.add(HudStyle.label(abilityTitle, 14.5f, HudStyle.woodQuiet, medium = true, translate = false)).left().row()

            val abilityLines = chosenNation.uniqueText.takeIf { it.isNotBlank() }?.let { listOf(it.tr(hideIcons = true)) }
                ?: chosenNation.uniques.filterNot { it.startsWith("Hidden") }.take(3).map { it.tr(hideIcons = true) }
            for (line in abilityLines) {
                infoTable.add(
                    HudStyle.label(line, 18.5f, HudStyle.text, translate = false).apply { wrap = true }
                ).width(p(rightW)).left().padTop(p(8f)).row()
            }

            // Unique units & buildings
            val uniqueUnits = ruleset.units.values.filter { it.uniqueTo == chosenNation.name }
            val uniqueBuildings = ruleset.buildings.values.filter { it.uniqueTo == chosenNation.name }
            val uniqueImprovements = ruleset.tileImprovements.values.filter { it.uniqueTo == chosenNation.name }

            if (uniqueUnits.isNotEmpty() || uniqueBuildings.isNotEmpty() || uniqueImprovements.isNotEmpty()) {
                infoTable.add(ImageGetter.getDot(Color.valueOf("#8f816399"))).width(p(rightW)).height(p(1.5f))
                    .padTop(p(20f)).padBottom(p(12f)).row()

                for (u in uniqueUnits.take(2)) {
                    val icon = uniqueThingIcon(Thing.Kind.Unit, u.name, 84f)
                    val summary = cleanShortDesc(BaseUnitDescriptions.getShortDescription(u))
                    val replaces = u.replaces?.let { "Instead of the [item]".fillPlaceholders(it.tr(hideIcons = true)).tr(hideIcons = true) } ?: ""
                    infoTable.add(uniqueItemRow(icon, u.name.tr(hideIcons = true), summary, replaces, rightW))
                        .width(p(rightW)).padBottom(p(10f)).left().row()
                }
                for (b in uniqueBuildings.take(2)) {
                    val icon = uniqueThingIcon(Thing.Kind.Building, b.name, 84f)
                    val summary = cleanShortDesc(BuildingDescriptions.getShortDescription(b))
                    val replaces = b.replaces?.let { "Instead of the [item]".fillPlaceholders(it.tr(hideIcons = true)).tr(hideIcons = true) } ?: ""
                    infoTable.add(uniqueItemRow(icon, b.name.tr(hideIcons = true), summary, replaces, rightW))
                        .width(p(rightW)).padBottom(p(10f)).left().row()
                }
                for (imp in uniqueImprovements.take(1)) {
                    val icon = uniqueThingIcon(Thing.Kind.Improvement, imp.name, 84f)
                    val summary = imp.uniques.firstOrNull()?.let { HoverCard.clean(it.tr(hideIcons = true)) } ?: ""
                    infoTable.add(uniqueItemRow(icon, imp.name.tr(hideIcons = true), summary, "", rightW))
                        .width(p(rightW)).padBottom(p(10f)).left().row()
                }
            }

            infoTable.add().expandY().row()

            // Leader greeting quote at bottom
            val hello = chosenNation.neutralHello.tr(hideIcons = true)
            if (hello.isNotBlank() && hello.length < 130) {
                infoTable.add(
                    HudStyle.label("“$hello”", 16.5f, Color.valueOf("#a9b5a4"), translate = false).apply { wrap = true }
                ).width(p(rightW)).left().padBottom(p(12f))
            }
        }
        layer.addActor(infoTable)
    }

    private fun buildNationBanner(nation: RulesetNation?, heightPts: Float): Group {
        val g = Group().apply {
            isTransform = false
            touchable = Touchable.disabled
            val w = p(heightPts * 340f / 600f)
            val h = p(heightPts)
            setSize(w, h)
            val slug = nation?.name?.lowercase()?.replace(' ', '-')
            val direct = slug?.let { pictures["diplomacy/banner-$it.png"] }
            val fallbackOverlay = direct == null && nation != null
            val tex = direct ?: pictures["diplomacy/banner-random.png"]
            if (tex != null) {
                addActor(Image(TextureRegionDrawable(TextureRegion(tex)), Scaling.stretch).apply {
                    setBounds(0f, 0f, w, h)
                })
            }
            if (fallbackOverlay) {
                val circle = ImageGetter.getCircleDrawable()
                val ovalW = w * 0.58f
                val ovalH = h * 0.39f
                val ovalX = (w - ovalW) / 2f
                val ovalY = h * 0.5425f - ovalH / 2f
                val rim = p(3f)
                val innerLine = p(5f)
                addActor(Image(circle).apply {
                    color = Color.valueOf("#0a0d12")
                    setBounds(ovalX - p(1.5f), ovalY - p(1.5f), ovalW + p(3f), ovalH + p(3f))
                })
                addActor(Image(circle).apply {
                    color = Color.valueOf("#a99a7c")
                    setBounds(ovalX, ovalY, ovalW, ovalH)
                })
                addActor(Image(circle).apply {
                    color = Color.valueOf("#0a0d12")
                    setBounds(ovalX + rim, ovalY + rim, ovalW - rim * 2f, ovalH - rim * 2f)
                })
                addActor(Image(circle).apply {
                    color = Nation.enamelColor(nation).cpy().mul(0.82f, 0.82f, 0.82f, 1f)
                    setBounds(ovalX + innerLine, ovalY + innerLine, ovalW - innerLine * 2f, ovalH - innerLine * 2f)
                })
                val emblemDrawable = InterfaceArt.icon("nations/${nation.name.lowercase()}")
                    ?: ImageGetter.getDrawable("NationIcons/${nation.name}")
                val iconSize = w * 0.36f
                addActor(Image(emblemDrawable, Scaling.fit).apply {
                    color = nation.getInnerColor()
                    setBounds((w - iconSize) / 2f, ovalY + (ovalH - iconSize) / 2f, iconSize, iconSize)
                })
            }
        }
        return g
    }

    private fun cleanShortDesc(raw: String): String {
        val cleaned = raw.lines().firstOrNull().orEmpty()
            .replace(com.unciv.ui.components.fonts.Fonts.strength.toString(), " strength")
            .replace(com.unciv.ui.components.fonts.Fonts.rangedStrength.toString(), " ranged")
            .replace(com.unciv.ui.components.fonts.Fonts.movement.toString(), " moves")
            .replace(Regex("\\b1 moves\\b"), "1 move")
            .replace(Regex("[\\uE000-\\uF8FF\\u2190-\\u21FF\\u2600-\\u27BF]"), "")
            .replace(Regex("\\s+,"), ",")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
        return HoverCard.clean(cleaned)
    }

    private fun uniqueThingIcon(kind: Thing.Kind, name: String, size: Float): Actor {
        val ownRelief = when (name) {
            "B17" -> InterfaceArt.icon("relief/own/b17")
            "Zero" -> InterfaceArt.icon("relief/own/zero")
            else -> null
        }
        if (ownRelief != null) {
            return Image(ownRelief, Scaling.fit).apply { setSize(p(size), p(size)) }
        }
        return Thing.create(kind, name, size)
    }

    private fun uniqueItemRow(icon: Actor, name: String, summary: String, replaces: String, widthPts: Float): Table = Table().apply {
        left()
        add(icon).size(p(84f)).padRight(p(16f))
        val words = Table().apply { left() }
        val textW = (widthPts - 104f).coerceAtLeast(140f)
        words.add(HudStyle.label(name, 20f, HudStyle.woodText, medium = true, translate = false).apply { wrap = true })
            .width(p(textW)).left().row()
        if (summary.isNotEmpty()) {
            words.add(HudStyle.label(summary, 15.5f, Color.valueOf("#e2e2d4"), translate = false).apply { wrap = true })
                .width(p(textW)).left().padTop(p(2f)).row()
        }
        if (replaces.isNotEmpty()) {
            words.add(HudStyle.label(replaces, 14f, Color.valueOf("#a3ad9e"), translate = false).apply { wrap = true })
                .width(p(textW)).left().padTop(p(2f))
        }
        add(words).left()
    }

    private fun selectHumanNation(nationName: String) {
        val human = ensureHumanPlayer()
        human.chosenCiv = nationName
        if (nationName != Constants.random) {
            for (other in params.players) {
                if (other !== human && other.chosenCiv == nationName) other.chosenCiv = Constants.random
            }
        }
        validationError = ""
        rebuild()
    }

    // -------------------------------------------------------------------------
    // Page 2: The World (newgame-world.jpg)
    // -------------------------------------------------------------------------

    private fun buildWorldPage(layer: Group, wPts: Float, containerH: Float) {
        val currentSpec = if (randomMapSelected) WorldPainter.specFor(WorldPainter.RANDOM_MAP_TYPE) else WorldPainter.specFor(mapParams.type)
        val sizeIndex = mapSizeIndex(mapParams.mapSize.name)
        val seaIdx = waterThresholdToStep(mapParams.waterThreshold)
        val ageIdx = elevationToStep(mapParams.elevationExponent)
        val warmthIdx = temperatureToStep(mapParams.temperatureintensity)

        // Left 3-column grid of map kinds
        val kindsGrid = Table().apply { top().left() }
        for ((index, spec) in WorldPainter.kinds.withIndex()) {
            val isOn = spec.mapType == currentSpec.mapType
            val tex = thumbForKind(spec, highlight = isOn)
            val box = Table().apply {
                top().center()
                touchable = Touchable.enabled
                val thumb = com.badlogic.gdx.scenes.scene2d.ui.Stack().apply {
                    add(Image(TextureRegionDrawable(TextureRegion(tex)), Scaling.fit).apply {
                        if (!isOn) color = Color(0.88f, 0.88f, 0.88f, 1f)
                    })
                    if (spec.mapType == WorldPainter.RANDOM_MAP_TYPE) {
                        add(HudStyle.label("?", 38f, Color.valueOf("#d8dfdc"), medium = true, translate = false).apply {
                            setAlignment(Align.center)
                        })
                    }
                }
                add(thumb).size(p(88f), p(99f)).padBottom(p(3f)).row()
                add(
                    HudStyle.label(
                        spec.displayName.tr(hideIcons = true, hideStats = true),
                        14f,
                        if (isOn) Color.WHITE else Color.valueOf("#cfd3c4"),
                        medium = isOn,
                        translate = false,
                    ).apply {
                        wrap = true
                        setAlignment(Align.center)
                    }
                ).width(p(122f))
                onActivation(UncivSound.Paper) {
                    if (spec.mapType == WorldPainter.RANDOM_MAP_TYPE) {
                        randomMapSelected = true
                        mapParams.type = MapType.allValues.random()
                    } else {
                        randomMapSelected = false
                        mapParams.type = spec.mapType
                    }
                    setup.mapFile = null
                    rebuild()
                }
                hover(this, spec.description)
            }
            val cell = kindsGrid.add(box).size(p(130f), p(128f))
            if ((index + 1) % 3 == 0) cell.row()
        }
        layer.addActor(
            Scroll(kindsGrid).apply {
                setFadeScrollBars(true)
                setBounds(p(14f), yTop(containerH, 16f, 672f), p(410f), p(672f))
            }
        )

        // Center large procedural relief map
        val heights = floatArrayOf(480f, 545f, 605f, 645f, 672f)
        val previewH = heights[sizeIndex.coerceIn(0, 4)]
        val previewW = previewH * 0.885f
        val sampleRadius = intArrayOf(10, 13, 16, 18, 20)[sizeIndex.coerceIn(0, 4)]
        val largeTex = WorldPainter.paintExample(
            spec = currentSpec,
            radius = sampleRadius,
            sea = seaIdx,
            age = ageIdx,
            warmth = warmthIdx,
            seed = previewSeed,
            widthPx = (previewW * 0.85f).roundToInt(),
            heightPx = (previewH * 0.85f).roundToInt(),
            plain = false,
        )
        ownedLargeMapTex = largeTex
        val mapCenterX = (wPts * 0.487f).coerceAtLeast(680f)
        layer.addActor(
            Image(TextureRegionDrawable(TextureRegion(largeTex)), Scaling.fit).apply {
                touchable = Touchable.disabled
                setBounds(p(mapCenterX - previewW / 2f), yTop(containerH, 352f - previewH / 2f, previewH), p(previewW), p(previewH))
            }
        )
        if (currentSpec.mapType == WorldPainter.RANDOM_MAP_TYPE) {
            layer.addActor(
                HudStyle.label("?", 120f, Color.valueOf("#c8d0cc"), medium = true, translate = false).apply {
                    touchable = Touchable.disabled
                    setAlignment(Align.center)
                    setBounds(p(mapCenterX - 90f), yTop(containerH, 352f - 70f, 140f), p(180f), p(140f))
                }
            )
        }

        // Right controls column (x=1116, w=410)
        val rx = (wPts - 436f).coerceAtLeast(1060f)
        val rw = (wPts - rx - 26f).coerceAtLeast(360f)
        layer.addActor(
            HudStyle.label(
                currentSpec.displayName.tr(hideIcons = true, hideStats = true),
                if (currentSpec.displayName.length > 16) 36f else 44f,
                HudStyle.woodText,
                medium = true,
                translate = false,
            ).apply {
                setBounds(p(rx), yTop(containerH, 34f, 50f), p(rw), p(50f))
            }
        )
        layer.addActor(
            HudStyle.label(currentSpec.description, 18f, Color.valueOf("#dcdccf")).apply {
                wrap = true
                setBounds(p(rx), yTop(containerH, 94f, 64f), p(rw), p(64f))
            }
        )

        val sizeKeys = Keys(listOf("Tiny", "Small", "Medium", "Large", "Huge"), selected = sizeIndex, stretch = true) { idx ->
            val target = listOf(MapSize.Tiny, MapSize.Small, MapSize.Medium, MapSize.Large, MapSize.Huge)[idx]
            mapParams.mapSize = target
            rebuild()
        }
        sizeKeys.setBounds(p(rx), yTop(containerH, 178f, 38f), p(rw), p(38f))
        layer.addActor(sizeKeys)

        val seaSteps = listOf("Dry", "Low", "Normal", "High", "Flooded")
        val ageSteps = listOf("Flat", "Gentle", "Normal", "Hilly", "Rugged")
        val warmthSteps = listOf("Icy", "Cold", "Mild", "Warm", "Hot")

        layer.addActor(worldSliderSetting("Sea", seaSteps, seaIdx, rw) { step ->
            mapParams.waterThreshold = stepToWaterThreshold(step)
            rebuild()
        }.apply { setPosition(p(rx), yTop(containerH, 250f, 68f)) })

        layer.addActor(worldSliderSetting("Mountains", ageSteps, ageIdx, rw) { step ->
            mapParams.elevationExponent = stepToElevation(step)
            rebuild()
        }.apply { setPosition(p(rx), yTop(containerH, 336f, 68f)) })

        layer.addActor(worldSliderSetting("Climate", warmthSteps, warmthIdx, rw) { step ->
            mapParams.temperatureintensity = stepToTemperature(step)
            rebuild()
        }.apply { setPosition(p(rx), yTop(containerH, 422f, 68f)) })

        val halfW = (rw - 12f) / 2f
        val exampleBtn = Key(
            "New example",
            KeyTone.Dark,
            reason = if (currentSpec.mapType == WorldPainter.RANDOM_MAP_TYPE) "Random shows no example".tr() else null,
        ) {
            previewSeed += 1
            mapParams.seed = System.currentTimeMillis()
            rebuild()
        }.apply { setBounds(p(rx), yTop(containerH, 522f, 44f), p(halfW), p(44f)) }
        layer.addActor(exampleBtn)

        val moreBtn = Key("More", KeyTone.Dark) {
            moreWorldOpen = !moreWorldOpen
            rebuild()
        }.apply { setBounds(p(rx + halfW + 12f), yTop(containerH, 522f, 44f), p(halfW), p(44f)) }
        layer.addActor(moreBtn)

        if (moreWorldOpen) {
            val boxW = 428f
            val boxH = 352f
            val moreBoard = Board(Align.topLeft, Align.bottomLeft, Align.bottomRight).apply {
                pad(0f)
                setBounds(p(wPts - boxW - 12f), yTop(containerH, 330f, boxH), p(boxW), p(boxH))
            }
            val mg = Group().apply {
                isTransform = false
                setSize(p(boxW), p(boxH))
            }
            mg.addActor(closeKey { moreWorldOpen = false; rebuild() }.apply {
                setBounds(p(boxW - 40f), p(boxH - 40f), p(28f), p(28f))
            })
            val toggles = listOf(
                Triple("Ancient ruins", !mapParams.noRuins) { v: Boolean -> mapParams.noRuins = !v },
                Triple("Natural wonders", !mapParams.noNaturalWonders) { v: Boolean -> mapParams.noNaturalWonders = !v },
                Triple("Sail around the world", mapParams.worldWrap) { v: Boolean -> mapParams.worldWrap = v },
            )
            for ((i, triple) in toggles.withIndex()) {
                val (label, on, setter) = triple
                val rowY = p(boxH - 56f - i * 56f - 48f)
                mg.addActor(HudStyle.label(label, 18f, HudStyle.woodText).apply {
                    setBounds(p(24f), rowY + p(12f), p(300f), p(26f))
                })
                mg.addActor(Lever(on) { v -> setter(v); rebuild() }.apply {
                    setBounds(p(boxW - 24f - 36f), rowY, p(36f), p(52f))
                })
            }
            mg.addActor(HudStyle.label("Resources", 18f, HudStyle.woodText).apply {
                setBounds(p(24f), p(boxH - 232f - 24f), p(300f), p(24f))
            })
            val richNames = listOf("Sparse", "Normal", "Abundant")
            val richIdx = when {
                mapParams.resourceRichness <= 0.06f -> 0
                mapParams.resourceRichness >= 0.16f -> 2
                else -> 1
            }
            val richKeys = Keys(richNames, selected = richIdx) { idx ->
                mapParams.resourceRichness = when (idx) {
                    0 -> 0.05f
                    2 -> 0.20f
                    else -> 0.10f
                }
                rebuild()
            }.apply { setBounds(p(24f), p(boxH - 264f - 38f), p(380f), p(38f)) }
            mg.addActor(richKeys)
            moreBoard.addActor(mg)
            layer.addActor(moreBoard)
        }
    }

    private fun worldSliderSetting(name: String, steps: List<String>, value: Int, widthPts: Float, onChange: (Int) -> Unit): Group {
        val g = Group().apply {
            isTransform = false
            setSize(p(widthPts), p(68f))
        }
        g.addActor(HudStyle.label(name, 18f, HudStyle.text, medium = true).apply {
            setBounds(0f, p(40f), p(widthPts * 0.6f), p(26f))
        })
        val nowLabel = HudStyle.label(steps[value.coerceIn(0, steps.lastIndex)], 18f, HudStyle.woodText, medium = true).apply {
            setAlignment(Align.right)
            setBounds(p(widthPts * 0.4f), p(40f), p(widthPts * 0.6f), p(26f))
        }
        g.addActor(nowLabel)
        val slider = RailControls.slider(
            value = value.toFloat(),
            min = 0f,
            max = (steps.size - 1).toFloat(),
            step = 1f,
            marks = steps.size,
        ) { v ->
            val idx = v.roundToInt().coerceIn(0, steps.lastIndex)
            if (idx != value) onChange(idx)
        }.apply { setBounds(p(8f), p(4f), p(widthPts - 16f), p(30f)) }
        g.addActor(slider)
        return g
    }

    // -------------------------------------------------------------------------
    // Page 3: Rules (newgame-rules.jpg)
    // -------------------------------------------------------------------------

    private fun buildRulesPage(layer: Group, wPts: Float, containerH: Float) {
        val diffList = ruleset.difficulties.keys.toList().ifEmpty { listOf("Prince") }
        val diffIdx = diffList.indexOf(params.difficulty).coerceAtLeast(0)

        // Left walnut Board (640 × 660)
        val boardW = 640f
        val boardH = 660f
        val leftBoard = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
            pad(0f)
            setBounds(p(22f), yTop(containerH, 20f, boardH), p(boardW), p(boardH))
        }
        val lg = Group().apply {
            isTransform = false
            setSize(p(boardW), p(boardH))
        }
        fun ly(topPts: Float, hPts: Float = 0f) = p(boardH - topPts - hPts)

        // Difficulty
        val diffName = diffList[diffIdx]
        lg.addActor(HudStyle.label(diffName, 44f, HudStyle.woodText, medium = true).apply {
            setBounds(p(32f), ly(30f, 48f), p(576f), p(48f))
        })
        lg.addActor(HudStyle.label(difficultySummary(diffName), 17.5f, HudStyle.woodQuiet).apply {
            wrap = true
            setBounds(p(32f), ly(84f, 34f), p(576f), p(34f))
        })
        lg.addActor(
            RailControls.slider(diffIdx.toFloat(), 0f, max(1, diffList.lastIndex).toFloat(), 1f, diffList.size) { v ->
                val idx = v.roundToInt().coerceIn(0, diffList.lastIndex)
                if (diffList[idx] != params.difficulty) {
                    params.difficulty = diffList[idx]
                    rebuild()
                }
            }.apply { setBounds(p(42f), ly(122f, 30f), p(556f), p(30f)) }
        )
        lg.addActor(HudStyle.label("Easy", 14.5f, HudStyle.woodQuiet).apply { setBounds(p(32f), ly(154f, 20f), p(120f), p(20f)) })
        lg.addActor(HudStyle.label("Hard", 14.5f, HudStyle.woodQuiet).apply {
            setAlignment(Align.right)
            setBounds(p(488f), ly(154f, 20f), p(120f), p(20f))
        })

        // Speed Keys
        val speeds = ruleset.speeds.keys.toList().ifEmpty { listOf("Quick", "Standard", "Epic", "Marathon") }
        val speedIdx = speeds.indexOf(params.speed).coerceAtLeast(0)
        lg.addActor(
            Keys(speeds, selected = speedIdx, stretch = true) { idx ->
                params.speed = speeds[idx]
                rebuild()
            }.apply { setBounds(p(32f), ly(214f, 38f), p(576f), p(38f)) }
        )
        val speedObj = ruleset.speeds[params.speed]
        val totalTurns = speedObj?.numTotalTurns() ?: 500
        lg.addActor(
            HudStyle.label(speedSummary(params.speed, totalTurns), 17.5f, HudStyle.woodQuiet, translate = false).apply {
                setBounds(p(32f), ly(264f, 26f), p(576f), p(26f))
            }
        )

        // You begin with (starting era)
        lg.addActor(ImageGetter.getDot(Color.valueOf("#8f816388")).apply {
            setBounds(p(32f), ly(324f, 1.5f), p(576f), p(1.5f))
        })
        lg.addActor(HudStyle.label("You begin with", 21f, HudStyle.woodText, medium = true).apply {
            setBounds(p(32f), ly(342f, 28f), p(260f), p(28f))
        })
        val eras = ruleset.eras.values.sortedBy { it.eraNumber }.map { it.name }
        val eraIdx = eras.indexOf(params.startingEra).coerceAtLeast(0)
        val eraStepper = Table().apply {
            right()
            setBounds(p(300f), ly(338f, 34f), p(308f), p(34f))
            val prevArrow = Button(Button.ButtonStyle()).apply {
                add(ImageGetter.getImage("OtherIcons/BackArrow").apply { color = HudStyle.woodQuiet }).size(p(14f))
                onActivation(UncivSound.Paper) {
                    params.startingEra = eras[(eraIdx - 1 + eras.size) % eras.size]
                    rebuild()
                }
            }
            val nextArrow = Button(Button.ButtonStyle()).apply {
                val img = ImageGetter.getImage("OtherIcons/BackArrow").apply {
                    color = HudStyle.woodQuiet
                    setOrigin(p(7f), p(7f))
                    rotation = 180f
                }
                add(img).size(p(14f))
                onActivation(UncivSound.Paper) {
                    params.startingEra = eras[(eraIdx + 1) % eras.size]
                    rebuild()
                }
            }
            add(prevArrow).size(p(28f))
            add(
                HudStyle.label(eras[eraIdx].tr(hideIcons = true), 19f, HudStyle.woodText, medium = true, translate = false).apply {
                    setAlignment(Align.center)
                }
            ).width(p(180f))
            add(nextArrow).size(p(28f))
        }
        lg.addActor(eraStepper)

        val eraObj = ruleset.eras[eras[eraIdx]]
        val startRow = Table().apply {
            left()
            setBounds(p(32f), ly(386f, 82f), p(576f), p(82f))
        }
        val settlers = eraObj?.startingSettlerCount ?: 1
        val workers = eraObj?.startingWorkerCount ?: 0
        val soldiers = eraObj?.startingMilitaryUnitCount ?: 1
        val soldierName = eraObj?.startingMilitaryUnit ?: "Warrior"
        val groups = listOf(settlers to "Settler", workers to "Worker", soldiers to soldierName).filter { it.first > 0 }
        val totalIcons = groups.sumOf { it.first }
        val iconSz = if (totalIcons > 8) 54f else if (totalIcons > 6) 62f else 76f
        for ((count, uName) in groups) {
            repeat(min(count, 5)) {
                startRow.add(Thing.create(Thing.Kind.Unit, uName, iconSz, tip = uName.tr(hideIcons = true)))
                    .size(p(iconSz)).padRight(p(if (totalIcons > 7) 4f else 10f))
            }
        }
        if (totalIcons < 4) {
            val summary = groups.joinToString(", ") { (n, u) -> "$n ${u.tr(hideIcons = true)}" }
            startRow.add(HudStyle.label(summary, 18f, HudStyle.text, translate = false)).padLeft(p(8f))
        }
        lg.addActor(startRow)

        // Barbarians
        lg.addActor(ImageGetter.getDot(Color.valueOf("#8f816388")).apply {
            setBounds(p(32f), ly(488f, 1.5f), p(576f), p(1.5f))
        })
        val barbState = when {
            params.noBarbarians -> 0
            params.ragingBarbarians -> 2
            else -> 1
        }
        lg.addActor(
            Thing.create(Thing.Kind.Improvement, "Barbarian encampment", 100f, off = barbState == 0).apply {
                setPosition(p(32f), ly(521f, 100f))
            }
        )
        lg.addActor(HudStyle.label("Barbarians".tr(hideIcons = true, hideStats = true), 21f, HudStyle.woodText, medium = true, translate = false).apply {
            setBounds(p(154f), ly(516f, 28f), p(200f), p(28f))
        })
        val barbDesc = when (barbState) {
            0 -> "Nobody waits in the dark."
            2 -> "Many camps, and they come often."
            else -> "Camps in empty land send raiders."
        }
        lg.addActor(HudStyle.label(barbDesc, 14.5f, HudStyle.woodQuiet).apply {
            setAlignment(Align.right)
            setBounds(p(320f), ly(521f, 22f), p(288f), p(22f))
        })
        lg.addActor(
            Keys(listOf("None", "Normal", "Raging"), selected = barbState, stretch = true) { idx ->
                params.noBarbarians = idx == 0
                params.ragingBarbarians = idx == 2
                rebuild()
            }.apply { setBounds(p(154f), ly(564f, 44f), p(454f), p(44f)) }
        )

        leftBoard.addActor(lg)
        layer.addActor(leftBoard)

        // Right green leather column (x=690)
        val rx = 690f
        val rw = (wPts - rx - 24f).coerceAtLeast(520f)

        // Who plays + subtle More rules button
        layer.addActor(HudStyle.label("Who plays", 22f, HudStyle.woodText, medium = true).apply {
            setBounds(p(rx), yTop(containerH, 24f, 30f), p(260f), p(30f))
        })
        layer.addActor(Key("More rules", KeyTone.Dark) {
            moreRulesOpen = !moreRulesOpen
            editingOpponentIndex = null
            rebuild()
        }.apply { setBounds(p(rx + rw - 138f), yTop(containerH, 20f, 34f), p(138f), p(34f)) })

        val human = ensureHumanPlayer()
        val others = params.players.filter { it !== human }
        val pSize = if (others.size < 7) 84f else if (others.size < 15) 62f else 46f
        val pGap = if (pSize > 78f) 18f else 10f
        val showNames = pSize > 58f

        val playersRow = Table().apply {
            top().left()
            setBounds(p(rx), yTop(containerH, 68f, 150f), p(rw), p(150f))
        }
        val maxPerRow = max(4, (rw / (pSize + pGap)).toInt())
        var col = 0
        fun addPlayerToken(actor: Actor) {
            val c = playersRow.add(actor).padRight(p(pGap)).padBottom(p(8f)).top()
            col++
            if (col >= maxPerRow) {
                c.row()
                col = 0
            }
        }
        addPlayerToken(Table().apply {
            top().center()
            add(nationSign(human.chosenCiv, pSize, selected = true) { showPage(Page.Empire) }).size(p(pSize)).row()
            if (showNames) {
                add(HudStyle.label("You", 15.5f, Color.WHITE, medium = true).apply { setAlignment(Align.center) })
                    .width(p(pSize + 8f)).padTop(p(6f))
            }
        })
        for ((idx, opp) in others.withIndex()) {
            val oppIdx = params.players.indexOf(opp)
            val isEditing = editingOpponentIndex == oppIdx
            val caption = if (opp.playerType == PlayerType.Human) {
                "Person ${2 + others.take(idx).count { it.playerType == PlayerType.Human }}"
            } else if (opp.chosenCiv == Constants.random) "Random".tr()
            else shortNationName(opp.chosenCiv).tr(hideIcons = true)

            addPlayerToken(Table().apply {
                top().center()
                touchable = Touchable.enabled
                add(nationSign(opp.chosenCiv, pSize, selected = isEditing) {
                    editingOpponentIndex = if (isEditing) null else oppIdx
                    moreRulesOpen = false
                    rebuild()
                }).size(p(pSize)).row()
                if (showNames) {
                    add(HudStyle.label(caption, 15.5f, Color.valueOf("#cfd3c4"), translate = false).apply { setEllipsis(true) })
                        .width(p(pSize + 8f)).padTop(p(6f))
                }
            })
        }
        val maxOpponents = max(1, majorNations().size - 1)
        if (others.size < maxOpponents) {
            addPlayerToken(Table().apply {
                top().center()
                val plusCircle = Group().apply {
                    isTransform = false
                    val s = p(pSize)
                    setSize(s, s)
                    val circle = ImageGetter.getCircleDrawable()
                    addActor(Image(circle).apply { color = Color.valueOf("#877654"); setBounds(0f, 0f, s, s) })
                    addActor(Image(circle).apply { color = Color.valueOf("#141a20"); setBounds(p(3f), p(3f), s - p(6f), s - p(6f)) })
                    val plusIcon = InterfaceArt.icon("flat/other/New") ?: ImageGetter.getDrawable("OtherIcons/New")
                    addActor(Image(plusIcon, Scaling.fit).apply {
                        color = Color.valueOf("#cfd6dc")
                        val inset = s * 0.30f
                        setBounds(inset, inset, s - inset * 2f, s - inset * 2f)
                    })
                    touchable = Touchable.enabled
                    onActivation(UncivSound.Paper) {
                        params.players.add(Player(Constants.random, PlayerType.AI))
                        rebuild()
                    }
                    hover(this, "One more")
                }
                add(plusCircle).size(p(pSize))
            })
        }
        layer.addActor(playersRow)

        // City-states slider (y=234)
        val maxCs = ruleset.nations.values.count { it.isCityState }.coerceAtLeast(1)
        val csCount = params.numberOfCityStates.coerceIn(0, maxCs)
        layer.addActor(
            Image(InterfaceArt.icon("relief/other/CityState") ?: ImageGetter.getDrawable("OtherIcons/CityState"), Scaling.fit).apply {
                setBounds(p(rx + 8f), yTop(containerH, 242f, 72f), p(72f), p(72f))
            }
        )
        val csWord = when (csCount) {
            0 -> "No city-states".tr()
            1 -> "1 city-state".tr()
            else -> "[amount] city-states".fillPlaceholders(csCount.toString()).tr()
        }
        layer.addActor(HudStyle.label(csWord, 20f, HudStyle.woodText, medium = true, translate = false).apply {
            setBounds(p(rx + 98f), yTop(containerH, 240f, 28f), p(320f), p(28f))
        })
        layer.addActor(
            RailControls.slider(csCount.toFloat(), 0f, maxCs.toFloat(), 1f) { v ->
                val n = v.roundToInt().coerceIn(0, maxCs)
                if (n != params.numberOfCityStates) {
                    params.numberOfCityStates = n
                    rebuild()
                }
            }.apply { setBounds(p(rx + 106f), yTop(containerH, 278f, 30f), p((rw - 120f).coerceAtMost(640f)), p(30f)) }
        )

        // How to win (y=360)
        layer.addActor(ImageGetter.getDot(Color.valueOf("#8f816388")).apply {
            setBounds(p(rx), yTop(containerH, 360f, 1.5f), p(rw), p(1.5f))
        })
        layer.addActor(HudStyle.label("How to win", 22f, HudStyle.woodText, medium = true).apply {
            setBounds(p(rx), yTop(containerH, 382f, 30f), p(300f), p(30f))
        })

        val victories = ruleset.selectableVictories().toList()
        val winRow = Table().apply {
            top().left()
            setBounds(p(rx), yTop(containerH, 434f, 240f), p(rw), p(240f))
        }
        val winColW = rw / max(1, victories.size)
        val iconWinSz = min(112f, winColW - 22f)
        for (v in victories) {
            val on = v.name in params.victoryTypes
            val isLastOn = on && params.victoryTypes.size <= 1
            val vCell = Table().apply {
                top().center()
                touchable = Touchable.enabled
                val relief = InterfaceArt.icon("relief/victory/${v.name}") ?: ImageGetter.getDrawable("VictoryIcons/${v.name}")
                add(Image(relief, Scaling.fit).apply {
                    if (!on) color = Color(0.42f, 0.44f, 0.46f, 0.72f)
                }).size(p(iconWinSz)).padBottom(p(8f)).row()
                add(HudStyle.label(v.name, 17f, if (on) Color.WHITE else Color.valueOf("#8f978d"), medium = true)).center().row()
                val how = victoryShortLine(v.name)
                if (how.isNotEmpty()) {
                    add(
                        HudStyle.label(how, 14.5f, if (on) Color.valueOf("#b4bcae") else HudStyle.off).apply {
                            wrap = true
                            setAlignment(Align.center)
                        }
                    ).width(p(winColW - 4f)).padTop(p(4f))
                }
                onActivation(UncivSound.Paper) {
                    if (isLastOn) return@onActivation
                    if (on) params.victoryTypes.remove(v.name) else params.victoryTypes.add(v.name)
                    rebuild()
                }
                hover(this, if (isLastOn) "One has to count" else if (on) "Counts. Click to leave it out" else "Does not count")
            }
            winRow.add(vCell).width(p(winColW)).top()
        }
        layer.addActor(winRow)

        // Floating OnePlayer board
        val editIdx = editingOpponentIndex
        if (editIdx != null && editIdx in params.players.indices) {
            val player = params.players[editIdx]
            val boxW = 640f
            val boxH = 336f
            val oneBoard = Board(Align.topLeft, Align.bottomLeft, Align.bottomRight).apply {
                pad(0f)
                setBounds(p(rx), yTop(containerH, 212f, boxH), p(boxW), p(boxH))
            }
            val og = Group().apply { isTransform = false; setSize(p(boxW), p(boxH)) }
            og.addActor(closeKey { editingOpponentIndex = null; rebuild() }.apply {
                setBounds(p(boxW - 40f), p(boxH - 40f), p(28f), p(28f))
            })
            val whoKeys = Keys(listOf("Computer", "Somebody here"), selected = if (player.playerType == PlayerType.Human) 1 else 0) { idx ->
                player.playerType = if (idx == 1) PlayerType.Human else PlayerType.AI
                rebuild()
            }.apply { setBounds(p(22f), p(boxH - 54f), p(310f), p(38f)) }
            og.addActor(whoKeys)

            val onlyOther = others.size <= 1
            og.addActor(
                Key("Remove", KeyTone.Dark, reason = if (onlyOther) "You need at least one other empire".tr() else null) {
                    params.players.removeAt(editIdx)
                    editingOpponentIndex = null
                    rebuild()
                }.apply { setBounds(p(352f), p(boxH - 53f), p(120f), p(36f)) }
            )

            val pickGrid = Table().apply { top().left() }
            val pickable = listOf(Constants.random) + majorNations().map { it.name }.filter { it != human.chosenCiv }
            for ((i, nName) in pickable.withIndex()) {
                val sign = nationSign(nName, 46f, selected = nName == player.chosenCiv) {
                    player.chosenCiv = nName
                    rebuild()
                }
                hover(sign, if (nName == Constants.random) "Random" else shortNationName(nName))
                val c = pickGrid.add(sign).size(p(46f)).pad(p(5f))
                if ((i + 1) % 10 == 0) c.row()
            }
            og.addActor(Scroll(pickGrid).apply {
                setFadeScrollBars(true)
                setBounds(p(18f), p(14f), p(boxW - 36f), p(boxH - 82f))
            })
            oneBoard.addActor(og)
            layer.addActor(oneBoard)
        }

        // Floating More rules board (preserves all extra GameOptionsTable settings)
        if (moreRulesOpen) {
            val boxW = 460f
            val boxH = 440f
            val mrBoard = Board(Align.topLeft, Align.bottomLeft, Align.bottomRight).apply {
                pad(p(16f))
                setBounds(p(rx + rw - boxW), yTop(containerH, 64f, boxH), p(boxW), p(boxH))
            }
            val head = Table().apply {
                add(HudStyle.label("More rules", 20f, HudStyle.woodText, medium = true)).growX().left()
                add(closeKey { moreRulesOpen = false; rebuild() }).size(p(26f))
            }
            mrBoard.add(head).growX().padBottom(p(10f)).row()

            val list = Table().apply { top().left() }
            fun addRuleSwitch(label: String, on: Boolean, setter: (Boolean) -> Unit) {
                val row = Table().apply {
                    add(HudStyle.label(label, 16.5f, HudStyle.woodText)).growX().left()
                    add(Lever(on) { setter(it); rebuild() }).size(p(34f), p(48f))
                }
                list.add(row).width(p(boxW - 44f)).padBottom(p(6f)).row()
            }
            addRuleSwitch("Enable espionage", params.espionageEnabled) { params.espionageEnabled = it }
            addRuleSwitch("One City Challenge", params.oneCityChallenge) { params.oneCityChallenge = it }
            addRuleSwitch("Disable start bias", params.noStartBias) { params.noStartBias = it }
            addRuleSwitch("Nuclear weapons", params.nuclearWeaponsEnabled) { params.nuclearWeaponsEnabled = it }

            // Base ruleset selector
            val baseRulesets = BaseRuleset.entries.map { it.fullName }
            val brIdx = baseRulesets.indexOf(params.baseRuleset).coerceAtLeast(0)
            list.add(HudStyle.label("Base ruleset", 15f, HudStyle.woodQuiet)).left().padTop(p(6f)).padBottom(p(4f)).row()
            list.add(Keys(baseRulesets.map { it.removePrefix("Civ V - ") }, selected = brIdx) { idx ->
                params.baseRuleset = baseRulesets[idx]
                screen.tryUpdateRuleset(updateUI = false)
                rebuild()
            }).left().padBottom(p(10f)).row()

            // Installed extension mods toggles
            val extMods = RulesetCache.getSortedBaseRulesets().let { bases ->
                RulesetCache.keys.filter { it !in bases && RulesetCache[it]?.modOptions?.isBaseRuleset == false }.sorted()
            }
            if (extMods.isNotEmpty()) {
                list.add(HudStyle.label("Mods", 15f, HudStyle.woodQuiet)).left().padTop(p(4f)).padBottom(p(4f)).row()
                for (mod in extMods) {
                    addRuleSwitch(mod, mod in params.mods) { on ->
                        if (on) params.mods.add(mod) else params.mods.remove(mod)
                        screen.tryUpdateRuleset(updateUI = false)
                    }
                }
            }

            mrBoard.add(Scroll(list)).grow().padBottom(p(10f)).row()
            mrBoard.add(Key("Reset to defaults", KeyTone.Dark) {
                ConfirmPopup(screen, "Are you sure you want to reset all game options to defaults?", "Reset to defaults") {
                    onResetDefaults()
                }.open(true)
            }).growX().height(p(38f))
            layer.addActor(mrBoard)
        }
    }

    // -------------------------------------------------------------------------
    // Bottom Persistent Start Board
    // -------------------------------------------------------------------------

    private fun buildStartBoard(wPts: Float): Board {
        val boardW = wPts - 4f
        val human = ensureHumanPlayer()
        val chosenNation = ruleset.nations[human.chosenCiv]
        val spec = WorldPainter.specFor(mapParams.type)
        val miniTex = WorldPainter.paintExample(spec, radius = 7, seed = 4, widthPx = 124, heightPx = 140, plain = true)
        ownedMiniMapTex = miniTex

        val g = Group().apply {
            isTransform = false
            setSize(p(boardW), p(97f))
        }

        fun summaryChip(xPts: Float, icon: Actor, iconW: Float, iconH: Float, title: String, sub: String, target: Page) {
            val row = Table().apply {
                left()
                touchable = Touchable.enabled
                add(icon).size(p(iconW), p(iconH)).padRight(p(14f))
                val words = Table().apply { left() }
                words.add(HudStyle.label(title, 19f, HudStyle.woodText, medium = true, translate = false).apply { setEllipsis(true) })
                    .width(p(220f)).left().row()
                words.add(HudStyle.label(sub, 15f, HudStyle.woodQuiet, translate = false).apply { setEllipsis(true) })
                    .width(p(220f)).left()
                add(words).left()
                onActivation(UncivSound.Paper) { showPage(target) }
                setBounds(p(xPts), 0f, p(310f), p(97f))
            }
            g.addActor(row)
        }

        summaryChip(
            24f,
            nationSign(human.chosenCiv, 62f),
            62f,
            62f,
            if (chosenNation == null) "Random".tr() else shortNationName(chosenNation.name).tr(hideIcons = true),
            chosenNation?.leaderName?.takeIf { it.isNotBlank() }?.tr(hideIcons = true) ?: "Whoever you get".tr(),
            Page.Empire,
        )
        val displaySize = listOf("Tiny", "Small", "Medium", "Large", "Huge")[mapSizeIndex(mapParams.mapSize.name)]
        summaryChip(
            350f,
            Image(TextureRegionDrawable(TextureRegion(miniTex)), Scaling.fit),
            62f,
            70f,
            spec.displayName.tr(hideIcons = true, hideStats = true),
            displaySize.tr(),
            Page.World,
        )
        summaryChip(
            700f,
            Thing.create(Thing.Kind.Tech, "Theology", 62f),
            62f,
            62f,
            params.difficulty.tr(hideIcons = true),
            "${params.speed.tr(hideIcons = true)}, ${params.players.size} ${"empires".tr()}",
            Page.Rules,
        )

        if (validationError.isNotEmpty()) {
            g.addActor(
                HudStyle.label(validationError, 15f, HudStyle.bad, translate = false).apply {
                    wrap = true
                    setAlignment(Align.right)
                    setBounds(p(boardW - 600f), p(18f), p(260f), p(62f))
                }
            )
        }

        val startBtn = Key("Start the game", KeyTone.Blue, large = true) { onStartGame() }.apply {
            name = "newgame-start"
            setBounds(p(boardW - 324f), p(17f), p(300f), p(63f))
        }
        g.addActor(startBtn)

        return Board().apply {
            pad(0f)
            addActor(g)
        }
    }

    private fun mapSizeIndex(name: String): Int = when (name) {
        MapSize.Tiny.name -> 0
        MapSize.Small.name -> 1
        MapSize.Medium.name -> 2
        MapSize.Large.name -> 3
        MapSize.Huge.name -> 4
        else -> 2
    }

    private fun waterThresholdToStep(v: Float): Int = when {
        v <= -0.15f -> 0
        v <= -0.05f -> 1
        v < 0.05f -> 2
        v < 0.15f -> 3
        else -> 4
    }

    private fun stepToWaterThreshold(step: Int): Float = when (step) {
        0 -> -0.2f
        1 -> -0.1f
        2 -> 0.0f
        3 -> 0.1f
        else -> 0.2f
    }

    private fun elevationToStep(v: Float): Int = when {
        v >= 0.88f -> 0
        v >= 0.76f -> 1
        v >= 0.64f -> 2
        v >= 0.54f -> 3
        else -> 4
    }

    private fun stepToElevation(step: Int): Float = when (step) {
        0 -> 0.92f
        1 -> 0.80f
        2 -> 0.70f
        3 -> 0.58f
        else -> 0.48f
    }

    private fun temperatureToStep(v: Float): Int = when {
        v <= 0.3f -> 0
        v <= 0.5f -> 1
        v <= 0.7f -> 2
        v <= 0.9f -> 3
        else -> 4
    }

    private fun stepToTemperature(step: Int): Float = when (step) {
        0 -> 0.2f
        1 -> 0.4f
        2 -> 0.6f
        3 -> 0.8f
        else -> 1.0f
    }

    private fun difficultySummary(diff: String): String = when (diff) {
        "Settler" -> "You learn the game. Everything costs you half, the others are slow."
        "Chieftain" -> "Good for a first game. You build a third cheaper."
        "Warlord" -> "You still have a small advantage."
        "Prince" -> "Fair: nobody gets anything extra."
        "King" -> "The others build 15% cheaper and start with one more soldier."
        "Emperor" -> "The others build 20% cheaper and start with a scout as well."
        "Immortal" -> "The others build a third cheaper and start with a worker."
        "Deity" -> "The others build at half the price and start with two cities."
        else -> diff
    }

    private fun speedSummary(speed: String, turns: Int): String = when (speed) {
        "Quick" -> "$turns ${"turns".tr()}. ${"Everything takes a third less.".tr()}"
        "Standard" -> "$turns ${"turns".tr()}. ${"As the game is meant.".tr()}"
        "Epic" -> "$turns ${"turns".tr()}. ${"Everything takes half as long again.".tr()}"
        "Marathon" -> "$turns ${"turns".tr()}. ${"Everything takes three times as long.".tr()}"
        else -> "$turns ${"turns".tr()}."
    }

    private fun victoryShortLine(name: String): String = when (name) {
        "Scientific" -> "Fly to the stars"
        "Cultural" -> "Finish five policy branches and the Utopia Project"
        "Domination" -> "Take every capital"
        "Diplomatic" -> "Be elected leader of the world"
        "Time" -> "Have the most points at the end"
        else -> ""
    }

    override fun dispose() {
        disposeDynamicTextures()
        pictures.dispose()
        for (tex in kindThumbTextures.values) tex.dispose()
        kindThumbTextures.clear()
    }
}
