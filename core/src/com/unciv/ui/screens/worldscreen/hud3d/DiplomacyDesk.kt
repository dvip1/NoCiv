package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.TextureRegion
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
import com.badlogic.gdx.utils.Scaling
import com.unciv.Constants
import com.unciv.UncivGame
import com.unciv.logic.civilization.AlertType
import com.unciv.logic.civilization.Civilization
import com.unciv.logic.civilization.PopupAlert
import com.unciv.logic.civilization.diplomacy.CityStateFunctions
import com.unciv.logic.civilization.diplomacy.Demand
import com.unciv.logic.civilization.diplomacy.DiplomacyFlags
import com.unciv.logic.civilization.diplomacy.DiplomacyManager
import com.unciv.logic.civilization.diplomacy.DiplomacyTurnManager
import com.unciv.logic.civilization.diplomacy.DiplomaticModifiers
import com.unciv.logic.civilization.diplomacy.DiplomaticStatus
import com.unciv.logic.civilization.diplomacy.RelationshipLevel
import com.unciv.logic.map.mapunit.actions.UnitActionProblems
import com.unciv.logic.trade.Trade
import com.unciv.logic.trade.TradeFairDealAssistant.FairDealStatus
import com.unciv.logic.trade.TradeLogic
import com.unciv.logic.trade.TradeOffer
import com.unciv.logic.trade.TradeOfferType
import com.unciv.models.UncivSound
import com.unciv.models.ruleset.tile.ResourceType
import com.unciv.models.ruleset.unique.GameContext
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.audio.MusicMood
import com.unciv.ui.audio.MusicTrackChooserFlags
import com.unciv.ui.components.extensions.surroundWithCircle
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.popups.AskNumberPopup
import com.unciv.ui.popups.ConfirmPopup
import com.unciv.ui.screens.diplomacyscreen.DiplomacyScreen
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarResources
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarStats
import com.unciv.view.TradeView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Full desktop Diplomacy and Trade desk for [DiplomacyScreen], matching
 * prototype/screens/diplomacy.js and prototype/screens/trade.js.
 */
internal class DiplomacyDesk(
    private val screen: DiplomacyScreen,
    initialCiv: Civilization?,
    initialTrade: Trade?,
    showTrade: Boolean,
) : Table(), Disposable {

    private enum class Mode { Nobody, Major, CityState, WarConfirm, Trade }
    private enum class Overlay { None, Demands, Denounce, Tribute, GiftImprovement }

    private val viewingCiv: Civilization = screen.viewingCiv
    private val ruleset = viewingCiv.gameInfo.ruleset
    private val worldScreen = UncivGame.Current.worldScreen

    private val topStrip: TopStrip? = worldScreen?.let {
        TopStrip(it, WorldScreenTopBarStats(it.topBar), WorldScreenTopBarResources(it.topBar)).apply {
            update(viewingCiv)
        }
    }

    private var mode: Mode = Mode.Nobody
    private var selectedCiv: Civilization? = null
    private var overlay: Overlay = Overlay.None
    private var customSpeech: Pair<String, String>? = null // civID -> custom leader quote after war/denounce

    // Trade session state
    private var activeTradeView: TradeView? = null
    private var fairSnapshot: Trade? = null
    private var noFairDealFound: Boolean = false

    // Owned textures disposed on switch or screen close
    private val pictures = Pictures()
    private var scales: ScalesWidget? = null

    // UI references
    private var cityStateGauge: DiplomacyGauge? = null

    private fun p(points: Float) = HudStyle.points(points)
    private fun yTop(containerH: Float, topPts: Float, heightPts: Float = 0f) =
        containerH - p(topPts + heightPts)

    init {
        setFillParent(true)
        val known = viewingCiv.diplomacyFunctions.getKnownCivsSorted()
        val chosen = initialCiv ?: known.firstOrNull()
        if (chosen == null) {
            mode = Mode.Nobody
            selectedCiv = null
        } else if (showTrade && !chosen.isCityState) {
            selectedCiv = chosen
            openTradeSession(chosen, initialTrade, loadPending = initialTrade == null)
        } else {
            selectedCiv = chosen
            mode = if (chosen.isCityState) Mode.CityState else Mode.Major
            playSelectionAudio(chosen)
        }

        screen.globalShortcuts.add(KeyCharAndCode.ESC) { handleBack() }
        screen.globalShortcuts.add(KeyCharAndCode.BACK) { handleBack() }

        rebuild()
    }

    private fun handleBack() {
        when {
            overlay != Overlay.None -> {
                overlay = Overlay.None
                rebuild()
            }
            mode == Mode.WarConfirm -> {
                val civ = selectedCiv
                mode = if (civ?.isCityState == true) Mode.CityState else Mode.Major
                rebuild()
            }
            mode == Mode.Trade -> {
                val civ = selectedCiv
                if (civ != null) {
                    activeTradeView = null
                    fairSnapshot = null
                    noFairDealFound = false
                    mode = Mode.Major
                    rebuild()
                } else {
                    screen.game.popScreen()
                }
            }
            else -> screen.game.popScreen()
        }
    }

    private fun playSelectionAudio(otherCiv: Civilization) {
        UncivGame.Current.musicController.chooseTrack(
            otherCiv.civName,
            MusicMood.peaceOrWar(viewingCiv.isAtWarWith(otherCiv)),
            MusicTrackChooserFlags.setSelectNation,
        )
        if (!otherCiv.isCityState) {
            val otherDiplo = otherCiv.getDiplomacyManager(viewingCiv)
            val voice = if (otherDiplo != null && otherDiplo.isRelationshipLevelLE(RelationshipLevel.Enemy))
                "${otherCiv.civName}.hateHello"
            else "${otherCiv.civName}.neutralHello"
            UncivGame.Current.musicController.playVoice(voice)
        }
    }

    private fun selectCiv(civ: Civilization) {
        if (selectedCiv == civ && mode != Mode.Trade && mode != Mode.WarConfirm && overlay == Overlay.None) return
        selectedCiv = civ
        overlay = Overlay.None
        if (customSpeech?.first != civ.civID) customSpeech = null
        activeTradeView = null
        fairSnapshot = null
        noFairDealFound = false
        mode = if (civ.isCityState) Mode.CityState else Mode.Major
        playSelectionAudio(civ)
        rebuild()
    }

    private fun openTradeSession(otherCiv: Civilization, initialTrade: Trade? = null, loadPending: Boolean = true, stagePeace: Boolean = false, stageResearchAgreement: Boolean = false) {
        val foreignView = screen.viewingCivView.gameView.getForeignCivView(otherCiv)
        val tv = screen.viewingCivView.getTradeView(foreignView)
        if (initialTrade != null) {
            tv.setStagedTrade(initialTrade)
        } else if (loadPending) {
            tv.tryLoadOurPendingOffer()
        }
        if (stagePeace) {
            val peace = TradeOffer(Constants.peaceTreaty, TradeOfferType.Treaty, speed = viewingCiv.gameInfo.speed)
            if (tv.ourStagedOffers().none { it.name == Constants.peaceTreaty }) tv.ourStagedOffers().add(peace)
            if (tv.theirStagedOffers().none { it.name == Constants.peaceTreaty }) tv.theirStagedOffers().add(peace.copy())
        }
        if (stageResearchAgreement) {
            val ra = tv.ourAvailableOffers().firstOrNull { it.name == Constants.researchAgreement }
            if (ra != null && tv.ourStagedOffers().none { it.name == Constants.researchAgreement }) {
                tv.ourStagedOffers().add(ra.copy())
                tv.theirStagedOffers().add(ra.copy())
            }
        }
        selectedCiv = otherCiv
        activeTradeView = tv
        fairSnapshot = null
        noFairDealFound = false
        overlay = Overlay.None
        mode = Mode.Trade
    }

    private var shownBefore: Any? = null

    /** A click changes one thing: lists stay where they were scrolled to, and pictures are not loaded again */
    private fun rebuild() {
        val shown = Triple(selectedCiv?.civID, mode, overlay)
        val positions = if (shown == shownBefore) getScrolls().map { it.scrollY } else emptyList()
        shownBefore = shown
        pictures.startOver()
        scales = null
        cityStateGauge = null
        clearChildren()
        build()
        pictures.disposeUnused()
        if (positions.isEmpty()) return
        validate()
        for ((scroll, position) in getScrolls().zip(positions)) {
            scroll.validate()
            scroll.scrollY = position
            scroll.updateVisualScroll()
        }
    }

    private fun getScrolls(): List<Scroll> {
        fun find(actor: Actor): List<Scroll> = when (actor) {
            is Scroll -> listOf(actor)
            is Group -> actor.children.flatMap { find(it) }
            else -> emptyList()
        }
        return find(this)
    }

    private fun build() {
        topStrip?.update(viewingCiv)

        val civ = selectedCiv
        val screenTitle = if (mode == Mode.Trade && civ != null) {
            "Trade with [civ]".fillPlaceholders(civ.civName.tr(hideIcons = true)).tr(hideIcons = true)
        } else {
            "Diplomacy".tr(hideIcons = true)
        }
        val onCloseAction: () -> Unit = {
            if (mode == Mode.Trade && civ != null) {
                activeTradeView = null
                fairSnapshot = null
                noFairDealFound = false
                mode = Mode.Major
                rebuild()
            } else {
                screen.game.popScreen()
            }
        }

        val desk = Screen(screenTitle, Material.BrownLeather, strip = topStrip, onClose = onCloseAction)
        desk.contents.pad(0f)
        desk.contents.clip = true

        val containerW = (screen.stage.width - p(48f)).coerceAtLeast(p(1200f))
        val containerH = (screen.stage.height - p(33f + 56f + 3f + 42f)).coerceAtLeast(p(640f))
        val layer = Group().apply {
            isTransform = false
            setSize(containerW, containerH)
        }
        val wPts = containerW / p(1f)

        when (mode) {
            Mode.Nobody -> buildNobody(layer, wPts, containerH)
            Mode.Major -> if (civ != null) buildCourtFrame(layer, civ, wPts, containerH) { rx, rw ->
                buildMajorContent(layer, civ, rx, rw, containerH)
            }
            Mode.CityState -> if (civ != null) buildCourtFrame(layer, civ, wPts, containerH) { rx, rw ->
                buildCityStateContent(layer, civ, rx, rw, containerH)
            }
            Mode.WarConfirm -> if (civ != null) buildCourtFrame(layer, civ, wPts, containerH) { rx, rw ->
                buildWarConfirmContent(layer, civ, rx, rw, containerH)
            }
            Mode.Trade -> if (civ != null && activeTradeView != null) {
                buildTradeContent(layer, civ, activeTradeView!!, wPts, containerH)
            }
        }

        desk.contents.add(layer).grow()
        add(desk).grow()
    }

    // -------------------------------------------------------------------------
    // Nobody met
    // -------------------------------------------------------------------------

    private fun buildNobody(layer: Group, wPts: Float, containerH: Float) {
        val cx = wPts / 2f
        val pole = pictures["diplomacy/pole.png"]
        if (pole != null) {
            val cropH = (pole.height * (210f / 600f)).roundToInt().coerceIn(1, pole.height)
            val region = TextureRegion(pole, 0, 0, pole.width, cropH)
            layer.addActor(Image(TextureRegionDrawable(region), Scaling.stretch).apply {
                touchable = Touchable.disabled
                setBounds(p(cx - 170f), yTop(containerH, 0f, 210f), p(340f), p(210f))
            })
        }

        layer.addActor(
            HudStyle.label("You haven't met anyone yet", 38f, Color.valueOf("#f3ead6")).apply {
                setAlignment(Align.center)
                setBounds(0f, yTop(containerH, 322f, 52f), p(wPts), p(52f))
            }
        )
        layer.addActor(
            HudStyle.label(
                "Empires and city-states hang their banners here once your units have seen them.",
                19f,
                HudStyle.quiet,
            ).apply {
                setAlignment(Align.center)
                wrap = true
                setBounds(p(cx - 460f), yTop(containerH, 384f, 44f), p(920f), p(44f))
            }
        )
        val scout = viewingCiv.units.getCivUnits().firstOrNull { it.baseUnit.name.equals("Scout", ignoreCase = true) }
            ?: viewingCiv.units.getCivUnits().firstOrNull { it.isIdle() }
            ?: viewingCiv.units.getCivUnits().firstOrNull()
        val btn = Key(
            "Find my scout",
            KeyTone.Blue,
            large = true,
            reason = if (scout == null) "No units on the map" else null,
        ) {
            val ws = UncivGame.Current.resetToWorldScreen()
            if (scout != null) {
                ws.mapHolder.setCenterPosition(scout.currentTile.position, selectUnit = true)
            }
        }.apply {
            setBounds(p(cx - 110f), yTop(containerH, 452f, 46f), p(220f), p(46f))
        }
        layer.addActor(btn)
    }

    // -------------------------------------------------------------------------
    // Shared Diplomacy Court Frame (Left Known Rail + Hanging Banner + Nameplate)
    // -------------------------------------------------------------------------

    private fun buildCourtFrame(
        layer: Group,
        civ: Civilization,
        wPts: Float,
        containerH: Float,
        content: (rx: Float, rw: Float) -> Unit,
    ) {
        // Smooth warm court glow behind banner
        val glow = CourtGlow().apply {
            setBounds(p(300f - 520f), yTop(containerH, 250f - 560f, 1120f), p(1040f), p(1120f))
        }
        layer.addActor(glow)

        // Banner
        val banner = BannerView(civ, 600f, pictures).apply {
            setPosition(p(126f), yTop(containerH, 0f, 600f))
        }
        layer.addActor(banner)

        // Left Known Civs Rail
        val knownBoard = buildKnownRail(civ, containerH)
        knownBoard.setBounds(0f, 0f, p(92f), containerH)
        layer.addActor(knownBoard)

        // Brass Nameplate below banner
        val leaderOrName = if (!civ.isCityState && civ.nation.leaderName.isNotEmpty()) {
            civ.nation.leaderName.tr(hideIcons = true)
        } else {
            civ.civName.tr(hideIcons = true)
        }
        val plate = Nameplate(leaderOrName).apply {
            setBounds(p(166f), yTop(containerH, 622f, 46f), p(260f), p(46f))
        }
        layer.addActor(plate)

        if (!civ.isCityState) {
            layer.addActor(
                HudStyle.label(civ.civName.tr(hideIcons = true), 18f, HudStyle.woodQuiet, translate = false).apply {
                    setAlignment(Align.center)
                    setBounds(p(126f), yTop(containerH, 680f, 28f), p(340f), p(28f))
                }
            )
        }

        val rx = 500f
        val rw = (wPts - rx - 26f).coerceAtLeast(680f)
        content(rx, rw)
    }

    private fun buildKnownRail(active: Civilization, containerH: Float): Board {
        val allKnown = viewingCiv.diplomacyFunctions.getKnownCivsSorted().toList()
        val majors = allKnown.filter { !it.isCityState }
        val cityStates = allKnown.filter { it.isCityState }

        val railContent = Table().apply {
            top().center()
            padTop(p(17f))
            padBottom(p(17f))
        }

        fun addBadgeRow(other: Civilization) {
            val isSelected = other == active
            val isCs = other.isCityState
            val badgeSize = if (isCs) 50f else 58f
            val rowH = 82f
            val cellGroup = Group().apply {
                isTransform = false
                setSize(p(92f), p(rowH))
            }
            if (isSelected) {
                cellGroup.addActor(Well(Material.Bone).apply {
                    setBounds(p(5f), p((rowH - 74f) / 2f), p(87f), p(74f))
                    touchable = Touchable.disabled
                })
            }
            val badge = EmpireBadge(other, viewingCiv, badgeSize, showMood = true).apply {
                setPosition(p((92f - badgeSize) / 2f), p((rowH - badgeSize) / 2f))
                touchable = Touchable.enabled
                name = "diplo-civ-${other.civName}"
                onActivation(UncivSound.Paper) { selectCiv(other) }
                val tip = buildString {
                    append(other.civName.tr(hideIcons = true))
                    if (isCs) append(", ").append(other.cityStateType.name.tr()).append(" ").append("city-state".tr())
                    append(", ").append(if (viewingCiv.isAtWarWith(other)) "at war with you".tr() else "at peace".tr())
                }
                hover(this, tip)
            }
            cellGroup.addActor(badge)
            railContent.add(cellGroup).size(p(92f), p(rowH)).row()
        }

        for (major in majors) addBadgeRow(major)
        if (majors.isNotEmpty() && cityStates.isNotEmpty()) {
            railContent.add(ImageGetter.getDot(Color.valueOf("#8f8163aa")))
                .width(p(64f)).height(p(1.5f)).pad(p(6f), 0f, p(8f), 0f).row()
        }
        for (cs in cityStates) addBadgeRow(cs)

        val topAligned = Table().apply {
            top()
            pad(0f)
            add(railContent).top().growX().row()
            add().minHeight((containerH - railContent.prefHeight).coerceAtLeast(0f)).row()
        }
        val scroll = Scroll(topAligned).apply {
            setFadeScrollBars(true)
            setScrollingDisabled(true, false)
        }
        return Board().apply {
            pad(0f)
            add(scroll).grow().height(containerH)
        }
    }

    // -------------------------------------------------------------------------
    // Major Civilization View
    // -------------------------------------------------------------------------

    private fun buildMajorContent(layer: Group, otherCiv: Civilization, rx: Float, rw: Float, containerH: Float) {
        val otherDiplo = otherCiv.getDiplomacyManager(viewingCiv)!!
        val ourDiplo = viewingCiv.getDiplomacyManager(otherCiv)!!
        val atWar = viewingCiv.isAtWarWith(otherCiv)

        // Leader speech
        val rawSpeech = when {
            customSpeech?.first == otherCiv.civID -> customSpeech!!.second
            atWar || otherDiplo.isRelationshipLevelLE(RelationshipLevel.Enemy) -> otherCiv.nation.hateHello
            else -> otherCiv.nation.neutralHello
        }.ifEmpty { "Hello." }.tr(hideIcons = true)

        val speechSize = if (rawSpeech.length > 60) 30f else 38f
        val speechBox = Table().apply {
            left()
            setBounds(p(rx), yTop(containerH, 44f, 116f), p(rw), p(116f))
            add(
                HudStyle.label("“$rawSpeech”", speechSize, Color.valueOf("#f3ead6"), translate = false).apply {
                    wrap = true
                    setAlignment(Align.left)
                }
            ).width(p(rw)).left()
        }
        layer.addActor(speechBox)

        // Feelings & Between You Walnut Board (1026 × 456)
        val boardH = 456f
        val board = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
            pad(0f)
            setBounds(p(rx), yTop(containerH, 180f, boardH), p(rw), p(boardH))
        }
        val bGroup = Group().apply {
            isTransform = false
            setSize(p(rw), p(boardH))
        }
        val seamX = (rw - 348f).coerceAtLeast(480f)
        val gaugeW = (seamX - 70f).coerceAtLeast(420f)

        val isHumanVsHuman = otherCiv.isHuman() && viewingCiv.isHuman()
        val opinion = if (isHumanVsHuman) 0 else otherDiplo.opinionOfOtherCiv().roundToInt()
        val relLevel = otherDiplo.relationshipLevel()
        val statusWord = when {
            isHumanVsHuman -> when {
                otherDiplo.diplomaticStatus == DiplomaticStatus.DefensivePact -> Constants.defensivePact.tr()
                otherDiplo.hasFlag(DiplomacyFlags.DeclarationOfFriendship) -> RelationshipLevel.Friend.name.tr()
                atWar -> RelationshipLevel.Enemy.name.tr()
                else -> RelationshipLevel.Neutral.name.tr()
            }
            atWar && opinion > -80 -> RelationshipLevel.Enemy.name.tr()
            else -> relLevel.name.tr()
        }

        bGroup.addActor(
            HudStyle.label(statusWord, 28f, HudStyle.woodText, medium = true, translate = false).apply {
                setBounds(p(30f), yTop(p(boardH), 22f, 36f), p(360f), p(36f))
            }
        )
        if (!isHumanVsHuman) {
            bGroup.addActor(
                HudStyle.label(
                    signedMinus(opinion),
                    28f,
                    if (opinion < 0) HudStyle.bad else if (opinion > 0) HudStyle.good else HudStyle.text,
                    medium = true,
                    translate = false,
                ).apply {
                    setAlignment(Align.right)
                    setBounds(p(seamX - 118f), yTop(p(boardH), 22f, 36f), p(88f), p(36f))
                }
            )

            val gauge = DiplomacyGauge(
                value = opinion.toFloat(),
                minVal = -100f,
                maxVal = 100f,
                marks = listOf(
                    GaugeMark(-80f, RelationshipLevel.Unforgivable.name.tr(), tick = false),
                    GaugeMark(-40f, RelationshipLevel.Enemy.name.tr(), tick = true),
                    GaugeMark(0f, RelationshipLevel.Neutral.name.tr(), tick = false),
                    GaugeMark(40f, RelationshipLevel.Friend.name.tr(), tick = true),
                    GaugeMark(80f, RelationshipLevel.Ally.name.tr(), tick = true),
                ),
                widthPts = gaugeW,
            ).apply {
                setPosition(p(34f), yTop(p(boardH), 74f, 38f))
            }
            bGroup.addActor(gauge)

            // Modifiers list
            val modTable = Table().apply { top().left() }
            val modifiers = otherDiplo.diplomaticModifiers.entries
                .sortedByDescending { abs(it.value) }
                .filterNot {
                    it.key == DiplomaticModifiers.AttackedProtectedMinor.name &&
                        otherDiplo.hasModifier(DiplomaticModifiers.DestroyedProtectedMinor)
                }

            val listW = seamX - 60f
            for ((index, entry) in modifiers.withIndex()) {
                val mod = DiplomaticModifiers.safeValueOf(entry.key) ?: continue
                val rounded = entry.value.roundToInt()
                if (rounded == 0) continue

                val perTurn = DiplomacyTurnManager.getModifierPerTurnDelta(otherDiplo, mod)
                val hundredths = (perTurn * 100f).roundToInt()
                val deltaSuffix = if (hundredths != 0) {
                    val sign = if (hundredths > 0) "+" else "−"
                    val absH = abs(hundredths)
                    val whole = absH / 100
                    val frac = absH % 100
                    val fmt = when {
                        frac == 0 -> "$sign$whole"
                        frac % 10 == 0 -> "$sign$whole.${frac / 10}"
                        else -> "$sign$whole.${if (frac < 10) "0$frac" else "$frac"}"
                    }
                    " ($fmt/turn)"
                } else ""

                val rowTable = Table().apply { left() }
                val badge = Table().apply {
                    background = prototypePatch(if (rounded > 0) "key-green" else "key-red") ?: PanelShape.Note.create()
                    add(
                        HudStyle.label(signedMinus(rounded), 20f, HudStyle.text, medium = true, translate = false).apply {
                            setAlignment(Align.center)
                        }
                    ).grow()
                }
                rowTable.add(badge).size(p(64f), p(40f)).padRight(p(16f))
                val text = mod.text.tr(hideIcons = true) + deltaSuffix
                rowTable.add(
                    HudStyle.label(text, 18f, HudStyle.text, translate = false).apply {
                        wrap = true
                        setAlignment(Align.left)
                    }
                ).width(p(listW - 88f)).left()

                modTable.add(rowTable).width(p(listW)).minHeight(p(52f)).pad(p(1f), 0f, p(1f), 0f).left().row()
                if (index < modifiers.lastIndex) {
                    modTable.add(ImageGetter.getDot(Color.valueOf("#8f816366")))
                        .width(p(listW - 80f)).height(p(1f)).padLeft(p(80f)).left().row()
                }
            }
            if (modifiers.isEmpty()) {
                modTable.add(HudStyle.label("No modifiers yet.", 16f, HudStyle.quiet)).left().padTop(p(8f))
            }

            val modScrollH = if (atWar) 256f else 286f
            val modScroll = Scroll(modTable).apply {
                setFadeScrollBars(true)
                setBounds(p(30f), yTop(p(boardH), 140f, modScrollH), p(listW + 8f), p(modScrollH))
            }
            bGroup.addActor(modScroll)

            if (atWar) {
                bGroup.addActor(
                    HudStyle.label("At war they stay an enemy, whatever the number.", 14.5f, HudStyle.quiet).apply {
                        setBounds(p(32f), p(20f), p(listW), p(22f))
                    }
                )
            }
        }

        // Vertical brass seamline
        bGroup.addActor(ImageGetter.getDot(Color.valueOf("#8f8163aa")).apply {
            setBounds(p(seamX), p(24f), p(2f), p(boardH - 48f))
        })

        // Right column: BETWEEN YOU
        val colX = seamX + 30f
        val colW = rw - colX - 18f
        bGroup.addActor(
            HudStyle.label("Between you".tr().uppercase(), 14f, HudStyle.woodQuiet, medium = true, translate = false).apply {
                setBounds(p(colX), yTop(p(boardH), 29f, 20f), p(colW), p(20f))
            }
        )

        val betweenItems = collectBetweenItems(otherCiv, ourDiplo, otherDiplo)
        val betweenTable = Table().apply { top().left() }
        if (betweenItems.isEmpty()) {
            betweenTable.add(
                HudStyle.label("Peace. Nothing is agreed yet.", 16f, HudStyle.quiet).apply { wrap = true }
            ).width(p(colW)).left().padTop(p(6f))
        } else {
            for (item in betweenItems) {
                val r = Table().apply { left() }
                r.add(item.icon).size(p(50f)).padRight(p(14f))
                val words = Table().apply { left() }
                words.add(
                    HudStyle.label(item.title, 18f, HudStyle.text, medium = true, translate = false).apply {
                        wrap = true
                    }
                ).width(p(colW - 68f)).left().row()
                if (item.subtitle.isNotEmpty()) {
                    words.add(
                        HudStyle.label(item.subtitle, 14.5f, HudStyle.quiet, translate = false).apply {
                            wrap = true
                        }
                    ).width(p(colW - 68f)).left().padTop(p(2f))
                }
                r.add(words).left()
                betweenTable.add(r).width(p(colW)).minHeight(p(66f)).padBottom(p(4f)).left().row()
            }
        }
        val capitalVisible = otherCiv.getCapital() != null && viewingCiv.hasExplored(otherCiv.getCapital()!!.getCenterTile())
        val betweenH = if (capitalVisible) 310f else 372f
        bGroup.addActor(
            Scroll(betweenTable).apply {
                setFadeScrollBars(true)
                setBounds(p(colX - 4f), yTop(p(boardH), 60f, betweenH), p(colW + 4f), p(betweenH))
            }
        )

        if (capitalVisible) {
            val capitalName = otherCiv.getCapital()!!.name.tr(hideIcons = true)
            val showBtn = Table().apply {
                left()
                touchable = Touchable.enabled
                add(Disc("world-blue", 48f, "OtherIcons/World")).size(p(48f)).padRight(p(14f))
                add(HudStyle.label("Show on the map", 18f, HudStyle.text, medium = true))
                onActivation(UncivSound.Paper) {
                    val ws = UncivGame.Current.resetToWorldScreen()
                    ws.mapHolder.setCenterPosition(otherCiv.getCapital()!!.location.toHexCoord(), selectUnit = false)
                }
                hover(this, "Go to $capitalName")
                setBounds(p(colX - 2f), p(20f), p(colW), p(50f))
            }
            bGroup.addActor(showBtn)
        }

        board.addActor(bGroup)
        layer.addActor(board)

        // Bottom Action Row
        buildMajorActionRow(layer, otherCiv, ourDiplo, otherDiplo, rx, rw, containerH)
    }

    private data class BetweenEntry(val icon: Actor, val title: String, val subtitle: String)

    private fun collectBetweenItems(otherCiv: Civilization, ourDiplo: DiplomacyManager, otherDiplo: DiplomacyManager): List<BetweenEntry> {
        val out = ArrayList<BetweenEntry>()
        val atWar = viewingCiv.isAtWarWith(otherCiv)

        if (atWar) {
            val sub = if (otherDiplo.hasFlag(DiplomacyFlags.DeclaredWar)) {
                val left = otherDiplo.getFlag(DiplomacyFlags.DeclaredWar)
                "Peace can be negotiated in [$left] turns".tr()
            } else "At war".tr()
            out.add(BetweenEntry(OwnThing("blade", 50f), "War".tr(), sub))
        }

        if (ourDiplo.hasFlag(DiplomacyFlags.DeclarationOfFriendship)) {
            val left = ourDiplo.getFlag(DiplomacyFlags.DeclarationOfFriendship)
            out.add(
                BetweenEntry(
                    OwnThing("treaty", 50f),
                    "Declaration of friendship".tr(),
                    "[turns] turns left".fillPlaceholders(left.toString()).tr(),
                )
            )
        }
        if (ourDiplo.diplomaticStatus == DiplomaticStatus.DefensivePact) {
            val left = ourDiplo.getFlag(DiplomacyFlags.DefensivePact)
            out.add(
                BetweenEntry(
                    OwnThing("treaty", 50f),
                    Constants.defensivePact.tr(),
                    if (left > 0) "[turns] turns left".fillPlaceholders(left.toString()).tr() else "",
                )
            )
        }
        if (ourDiplo.hasFlag(DiplomacyFlags.ResearchAgreement)) {
            val left = ourDiplo.getFlag(DiplomacyFlags.ResearchAgreement)
            out.add(
                BetweenEntry(
                    OwnThing("treaty", 50f),
                    Constants.researchAgreement.tr(),
                    "[turns] turns left".fillPlaceholders(left.toString()).tr(),
                )
            )
        }
        if (ourDiplo.hasOpenBorders) {
            out.add(BetweenEntry(OwnThing("treaty", 50f), Constants.openBorders.tr(), ""))
        }

        // Active trades
        for (trade in ourDiplo.trades) {
            val ourItems = trade.ourOffers.filter { it.name != Constants.peaceTreaty && it.name != Constants.researchAgreement }
            val theirItems = trade.theirOffers.filter { it.name != Constants.peaceTreaty && it.name != Constants.researchAgreement }
            if (ourItems.isEmpty() && theirItems.isEmpty()) continue
            val duration = (ourItems + theirItems).maxOfOrNull { it.duration } ?: 0
            val turnSuffix = if (duration > 0) "[turns] turns left".fillPlaceholders(duration.toString()).tr() else ""

            val primary = theirItems.firstOrNull() ?: ourItems.first()
            val icon = tradeRowIcon(primary, ruleset, 50f)
            val title = if (theirItems.isNotEmpty() && ourItems.isEmpty()) {
                "They give you [items]".fillPlaceholders(theirItems.joinToString(", ") { formatDealItem(it) }).tr(hideIcons = true)
            } else if (ourItems.isNotEmpty()) {
                "You give [items]".fillPlaceholders(ourItems.joinToString(", ") { formatDealItem(it) }).tr(hideIcons = true)
            } else continue
            val subtitle = buildString {
                if (ourItems.isNotEmpty() && theirItems.isNotEmpty()) {
                    append("For ").append(theirItems.joinToString(", ") { formatDealItem(it) })
                    if (turnSuffix.isNotEmpty()) append(", ").append(turnSuffix)
                } else {
                    append(turnSuffix)
                }
            }
            out.add(BetweenEntry(icon, title, subtitle))
        }

        // Shared wars with known civilizations
        for (third in viewingCiv.getKnownCivs()) {
            if (third == otherCiv || third.isDefeated()) continue
            if (!atWar && viewingCiv.isAtWarWith(third) && otherCiv.isAtWarWith(third)) {
                out.add(
                    BetweenEntry(
                        EmpireBadge(third, viewingCiv, 46f),
                        "At war with [${third.civName}]".tr(hideIcons = true),
                        "Fights on your side".tr(),
                    )
                )
            }
        }

        // Active promises
        for (demand in Demand.entries) {
            if (otherDiplo.hasFlag(demand.agreedToDemand)) {
                val left = otherDiplo.getFlag(demand.agreedToDemand)
                out.add(BetweenEntry(OwnThing("treaty", 50f), demand.wePromisedText.fillPlaceholders(left.toString()).tr(), ""))
            }
            if (ourDiplo.hasFlag(demand.agreedToDemand)) {
                val left = ourDiplo.getFlag(demand.agreedToDemand)
                out.add(BetweenEntry(OwnThing("treaty", 50f), demand.theyPromisedText.fillPlaceholders(left.toString()).tr(), ""))
            }
        }
        return out
    }

    private fun formatDealItem(offer: TradeOffer): String = when (offer.type) {
        TradeOfferType.Gold -> "${offer.amount} ${"gold".tr(hideIcons = true)}"
        TradeOfferType.Gold_Per_Turn -> "${offer.amount} ${"gold each turn".tr(hideIcons = true)}"
        TradeOfferType.Luxury_Resource, TradeOfferType.Strategic_Resource -> "${offer.amount} ${offer.name.tr(hideIcons = true)}"
        else -> offerDisplayTitle(offer)
    }

    /** Places [leftKey] at the left and [rightKeys] at the right of `[rx, rx + rw]` without ever overlapping. */
    private fun placeActionRow(layer: Group, leftKey: Key?, rightKeys: List<Key>, rx: Float, rw: Float, btnY: Float) {
        val allKeys = listOfNotNull(leftKey) + rightKeys
        if (allKeys.isEmpty()) return
        val maxW = p(rw)
        val stdGap = p(10f)
        val wideGap = p(14f)

        fun totalWidth(gap: Float, primaryGap: Float): Float {
            var total = 0f
            if (leftKey != null) total += leftKey.prefWidth + gap
            for ((index, key) in rightKeys.withIndex()) {
                total += key.prefWidth
                if (index < rightKeys.lastIndex) {
                    total += if (index == rightKeys.lastIndex - 1 && rightKeys.size > 1) primaryGap else gap
                }
            }
            return total
        }

        var gap = stdGap
        var primaryGap = wideGap
        if (totalWidth(gap, primaryGap) > maxW) {
            gap = p(6f)
            primaryGap = p(8f)
            for (key in allKeys) {
                key.pad(0f, p(10f), 0f, p(10f))
                key.invalidate()
            }
        }
        val needed = totalWidth(gap, primaryGap)
        if (needed > maxW) {
            val scale = (maxW / needed).coerceIn(0.74f, 1f)
            for (key in allKeys) {
                key.pad(0f, p(7f), 0f, p(7f))
                key.label.setFontScale(key.label.fontScaleX * scale)
                key.invalidate()
            }
        }

        val row = Table().apply {
            setBounds(p(rx), btnY, maxW, p(46f))
        }
        if (leftKey != null) {
            val leftW = leftKey.prefWidth.coerceAtLeast(if (totalWidth(gap, primaryGap) <= maxW) p(156f) else 0f)
            row.add(leftKey).minWidth(leftW).height(p(46f)).left()
        }
        row.add().growX().minWidth(gap)
        for ((index, key) in rightKeys.withIndex()) {
            val cell = row.add(key).height(p(46f))
            if (index < rightKeys.lastIndex) {
                val padR = if (index == rightKeys.lastIndex - 1 && rightKeys.size > 1) primaryGap else gap
                cell.padRight(padR)
            }
        }
        layer.addActor(row)
    }

    private fun buildMajorActionRow(
        layer: Group,
        otherCiv: Civilization,
        ourDiplo: DiplomacyManager,
        otherDiplo: DiplomacyManager,
        rx: Float,
        rw: Float,
        containerH: Float,
    ) {
        val atWar = viewingCiv.isAtWarWith(otherCiv)
        val canChangeDiplomacy = !ruleset.modOptions.hasUnique(UniqueType.DiplomaticRelationshipsCannotChange)
        val notTurnReason = if (screen.isNotPlayersTurn()) screen.getChangeStateProblem() else null
        val btnY = yTop(containerH, 668f, 46f)
        val rightEdge = rx + rw

        // Declare war (leftmost red key)
        val warBtn: Key? = if (!atWar && canChangeDiplomacy) {
            val peaceTurns = ourDiplo.turnsToPeaceTreaty()
            val warReason = notTurnReason
                ?: if (peaceTurns > 0) "The peace treaty lasts for another [$peaceTurns] turns".tr() else null
            Key("Declare war", KeyTone.Red, large = true, reason = warReason) {
                overlay = Overlay.None
                mode = Mode.WarConfirm
                rebuild()
            }.apply {
                name = "diplo-declare-war"
            }
        } else null

        // Middle dark keys + primary blue button on the far right
        val rightKeys = ArrayList<Key>()
        val isFriend = ourDiplo.hasFlag(DiplomacyFlags.DeclarationOfFriendship)

        if (!atWar && !isFriend) {
            val pendingDof = otherCiv.popupAlerts.any { it.type == AlertType.DeclarationOfFriendship && it.value == viewingCiv.civID }
            val dofReason = notTurnReason ?: if (pendingDof) "Waiting for their answer".tr() else null
            rightKeys.add(Key("Offer friendship", KeyTone.Dark, reason = dofReason) {
                otherCiv.popupAlerts.add(PopupAlert(AlertType.DeclarationOfFriendship, viewingCiv.civID))
                rebuild()
            }.apply {
                if (dofReason == null) {
                    val dur = viewingCiv.gameInfo.speed.dealDuration
                    hover(this, "Declaration of friendship, [$dur] turns. They answer on their turn".tr())
                }
            })
        }

        if (!atWar) {
            val canRa = viewingCiv.diplomacyFunctions.canSignResearchAgreementWith(otherCiv)
            val raCost = viewingCiv.diplomacyFunctions.getResearchAgreementCost(otherCiv)
            val raReason = notTurnReason ?: when {
                ourDiplo.hasFlag(DiplomacyFlags.ResearchAgreement) -> "Research agreement already active".tr()
                !isFriend -> "Needs a declaration of friendship".tr()
                !viewingCiv.diplomacyFunctions.canSignResearchAgreement() -> "Both of you have to know [tech] first".fillPlaceholders("Education".tr()).tr()
                !viewingCiv.diplomacyFunctions.canSignResearchAgreementNoCostWith(otherCiv) -> "Both of you have to know [tech] first".fillPlaceholders("Education".tr()).tr()
                !canRa -> "Not enough gold ($raCost)".tr()
                else -> null
            }
            rightKeys.add(Key("Research agreement", KeyTone.Dark, reason = raReason) {
                openTradeSession(otherCiv, loadPending = false, stageResearchAgreement = true)
                rebuild()
            })
        }

        if (!atWar && !isFriend) {
            val denounced = ourDiplo.hasFlag(DiplomacyFlags.Denunciation)
            val denReason = notTurnReason ?: if (denounced) {
                val left = ourDiplo.getFlag(DiplomacyFlags.Denunciation)
                "You have denounced them. It lasts [turns] turns".fillPlaceholders(left.toString()).tr()
            } else null
            rightKeys.add(Key("Denounce", KeyTone.Dark, reason = denReason) {
                overlay = if (overlay == Overlay.Denounce) Overlay.None else Overlay.Denounce
                rebuild()
            })
        }

        rightKeys.add(Key("Demands", KeyTone.Dark, reason = notTurnReason) {
            overlay = if (overlay == Overlay.Demands) Overlay.None else Overlay.Demands
            rebuild()
        })

        val primaryW = if (atWar) 230f else 170f
        if (atWar) {
            if (canChangeDiplomacy) {
                val lockTurns = if (otherDiplo.hasFlag(DiplomacyFlags.DeclaredWar)) otherDiplo.getFlag(DiplomacyFlags.DeclaredWar) else 0
                val peaceReason = notTurnReason
                    ?: if (lockTurns > 0) "War was declared recently - peace can be negotiated in [$lockTurns] turns".tr() else null
                rightKeys.add(Key("Negotiate Peace", KeyTone.Blue, large = true, reason = peaceReason) {
                    openTradeSession(otherCiv, loadPending = false, stagePeace = true)
                    rebuild()
                }.apply {
                    name = "diplo-negotiate-peace"
                })
            }
        } else {
            rightKeys.add(Key("Trade", KeyTone.Blue, large = true, reason = notTurnReason) {
                openTradeSession(otherCiv)
                rebuild()
            }.apply {
                name = "diplo-trade"
                pad(0f, p(46f), 0f, p(46f))
            })
        }

        placeActionRow(layer, warBtn, rightKeys, rx, rw, btnY)

        val darkEndX = rightEdge - primaryW - 14f

        // Inline Overlays (Demands / Denounce)
        if (overlay == Overlay.Demands) {
            val applicable = Demand.entries.filter { it.show(viewingCiv) }
            val boxW = 420f
            val boxH = (24f + max(1, applicable.size) * 61f).coerceAtMost(320f)
            val board = Board().apply {
                pad(p(12f))
                setBounds(p(darkEndX - boxW), yTop(containerH, 654f - boxH, boxH), p(boxW), p(boxH))
            }
            if (applicable.isEmpty()) {
                board.add(HudStyle.label("No demands available.", 16f, HudStyle.quiet)).pad(p(12f))
            } else {
                for ((i, demand) in applicable.withIndex()) {
                    val reason = when {
                        ourDiplo.hasFlag(demand.agreedToDemand) -> "They have already promised this".tr()
                        otherCiv.popupAlerts.any { it.type == demand.demandAlert && it.value == viewingCiv.civID } ->
                            "Waiting for their answer".tr()
                        else -> null
                    }
                    val btn = Key("“${demand.demandText.tr(hideIcons = true)}”", KeyTone.Dark, reason = reason) {
                        otherCiv.popupAlerts.add(PopupAlert(demand.demandAlert, viewingCiv.civID))
                        overlay = Overlay.None
                        rebuild()
                    }
                    btn.label.setAlignment(Align.left)
                    board.add(btn).width(p(boxW - 28f)).height(p(50f))
                        .padBottom(if (i < applicable.lastIndex) p(9f) else 0f).row()
                }
            }
            layer.addActor(board)
        } else if (overlay == Overlay.Denounce) {
            val boxW = 400f
            val boxH = 148f
            val board = Board().apply {
                pad(p(16f))
                setBounds(p((darkEndX - boxW).coerceAtLeast(rx)), yTop(containerH, 506f, boxH), p(boxW), p(boxH))
            }
            board.add(
                HudStyle.label("Denounce [${otherCiv.civName}]?".tr(hideIcons = true), 20f, HudStyle.woodText, medium = true, translate = false)
            ).left().colspan(2).padBottom(p(6f)).row()
            board.add(
                HudStyle.label("For [turns] turns. They will like you less.".fillPlaceholders("30").tr(), 16f, HudStyle.text, translate = false)
            ).left().colspan(2).padBottom(p(16f)).row()
            board.add(Key("Not now", KeyTone.Dark) {
                overlay = Overlay.None
                rebuild()
            }).width(p(174f)).height(p(40f)).padRight(p(14f))
            board.add(Key("Denounce", KeyTone.Blue) {
                ourDiplo.denounce()
                customSpeech = otherCiv.civID to otherCiv.nation.denounced.ifEmpty { "We will remember this." }
                UncivGame.Current.musicController.playVoice("${otherCiv.nation.name}.denounced")
                overlay = Overlay.None
                rebuild()
            }).width(p(174f)).height(p(40f))
            layer.addActor(board)
        }
    }

    // -------------------------------------------------------------------------
    // War Declaration Confirmation View (diplomacy-war.jpg)
    // -------------------------------------------------------------------------

    private fun buildWarConfirmContent(layer: Group, otherCiv: Civilization, rx: Float, rw: Float, containerH: Float) {
        val ourDiplo = viewingCiv.getDiplomacyManager(otherCiv)!!
        val otherDiplo = otherCiv.getDiplomacyManager(viewingCiv)!!

        val heading = Table().apply {
            left()
            setBounds(p(rx), yTop(containerH, 44f, 116f), p(rw), p(116f))
            add(
                HudStyle.label(
                    "Declare war on [${otherCiv.civName}]?".tr(hideIcons = true),
                    38f,
                    Color.valueOf("#f3ead6"),
                    translate = false,
                )
            ).left()
        }
        layer.addActor(heading)

        val boardH = 456f
        val board = Board().apply {
            pad(0f)
            setBounds(p(rx), yTop(containerH, 180f, boardH), p(rw), p(boardH))
        }
        val well = Well(Material.RedLeather).apply {
            pad(0f)
            setBounds(p(14f), p(14f), p(rw - 28f), p(boardH - 28f))
        }
        val wellGroup = Group().apply {
            isTransform = false
            setSize(p(rw - 28f), p(boardH - 28f))
        }

        // Sword blade on the right
        val bladeTex = pictures["diplomacy/blade.png"]
        if (bladeTex != null) {
            wellGroup.addActor(Image(TextureRegionDrawable(TextureRegion(bladeTex)), Scaling.stretch).apply {
                touchable = Touchable.disabled
                setBounds(p(rw - 28f - 440f - 26f), yTop(p(boardH - 28f), 49f, 330f), p(440f), p(330f))
            })
        }

        val consequences = collectWarConsequences(otherCiv, ourDiplo, otherDiplo)
        val rowH = min(82f, 404f / max(1, consequences.size))
        val listTable = Table().apply {
            top().left()
            padTop(p(((428f - rowH * consequences.size) / 2f).coerceAtLeast(10f)))
            padLeft(p(34f))
        }
        val textW = (rw - 28f - 450f - 110f).coerceAtLeast(280f)
        for (item in consequences) {
            val r = Table().apply { left() }
            r.add(item.badge).size(p(64f), p(56f)).center().padRight(p(18f))
            val words = Table().apply { left() }
            words.add(
                HudStyle.label(item.title, 20f, HudStyle.text, medium = true, translate = false).apply {
                    wrap = true
                }
            ).width(p(textW)).left().row()
            if (item.subtitle.isNotEmpty()) {
                words.add(
                    HudStyle.label(item.subtitle, 16f, Color.valueOf("#d6bdb4"), translate = false).apply {
                        wrap = true
                    }
                ).width(p(textW)).left().padTop(p(2f))
            }
            r.add(words).left()
            listTable.add(r).minHeight(p(rowH)).left().row()
        }
        listTable.setBounds(0f, 0f, p(rw - 28f), p(boardH - 28f))
        wellGroup.addActor(listTable)
        well.addActor(wellGroup)
        board.addActor(well)
        layer.addActor(board)

        val btnY = yTop(containerH, 668f, 46f)
        layer.addActor(Key("Not now", KeyTone.Dark, large = true) {
            mode = if (otherCiv.isCityState) Mode.CityState else Mode.Major
            rebuild()
        }.apply {
            setBounds(p(rx), btnY, p(240f), p(46f))
        })

        layer.addActor(Key("Declare war", KeyTone.Red, large = true) {
            ourDiplo.declareWar()
            if (!otherCiv.isCityState) {
                customSpeech = otherCiv.civID to otherCiv.nation.attacked.ifEmpty { "So be it." }
            }
            val music = UncivGame.Current.musicController
            music.chooseTrack(otherCiv.civName, MusicMood.War, MusicTrackChooserFlags.setSpecific)
            if (!otherCiv.isCityState) music.playVoice("${otherCiv.civName}.attacked")
            mode = if (otherCiv.isCityState) Mode.CityState else Mode.Major
            rebuild()
        }.apply {
            name = "diplo-confirm-war"
            setBounds(p(rx + rw - 240f), btnY, p(240f), p(46f))
        })
    }

    private data class WarConsequence(val badge: Actor, val title: String, val subtitle: String)

    private fun redNumberBadge(n: Int): Actor = Table().apply {
        add(Table().apply {
            background = prototypePatch("key-red") ?: PanelShape.Note.create()
            add(HudStyle.label(signedMinus(n), 20f, HudStyle.text, medium = true, translate = false).apply {
                setAlignment(Align.center)
            }).grow()
        }).size(p(62f), p(40f))
    }

    private fun nameIfKnown(civ: Civilization) =
        (if (civ == viewingCiv || viewingCiv.knows(civ)) civ.civName else "Unknown civilization").tr(hideIcons = true)

    private fun collectWarConsequences(
        otherCiv: Civilization,
        ourDiplo: DiplomacyManager,
        otherDiplo: DiplomacyManager,
    ): List<WarConsequence> {
        val out = ArrayList<WarConsequence>()
        val name = otherCiv.civName.tr(hideIcons = true)

        if (otherCiv.isCityState) {
            val ally = otherCiv.allyCiv
            if (ally != null && ally != viewingCiv) {
                val allyName = if (viewingCiv.knows(ally)) ally.civName.tr(hideIcons = true) else "An unknown civilization".tr()
                val badge = if (viewingCiv.knows(ally)) EmpireBadge(ally, viewingCiv, 54f) else OwnThing("treaty", 54f)
                out.add(WarConsequence(badge, "[civ] is its ally".fillPlaceholders(allyName).tr(hideIcons = true, hideStats = true), "It will not like this".tr()))
            }
            for (protector in otherCiv.cityStateFunctions.getProtectorCivs()) if (protector != viewingCiv && protector != ally) {
                val badge = if (viewingCiv.knows(protector)) EmpireBadge(protector, viewingCiv, 54f) else OwnThing("treaty", 54f)
                out.add(WarConsequence(badge, "[civ] protects it".fillPlaceholders(nameIfKnown(protector)).tr(hideIcons = true, hideStats = true), "It will not like this".tr()))
            }
            out.add(WarConsequence(redNumberBadge(-60), "Your influence falls to −60".tr(), "However much it is now".tr()))
        } else {
            // Defensive pact allies joining them (respecting fog of war)
            val dpAllies = otherCiv.diplomacy.values
                .filter { it.otherCiv != viewingCiv && it.diplomaticStatus == DiplomaticStatus.DefensivePact && !it.otherCiv.isAtWarWith(viewingCiv) }
                .map { it.otherCiv }
            for (ally in dpAllies) {
                val knows = viewingCiv.knows(ally)
                val allyName = if (knows) ally.civName.tr(hideIcons = true) else "An unknown civilization".tr()
                val badge = if (knows) EmpireBadge(ally, viewingCiv, 54f) else OwnThing("treaty", 54f)
                out.add(
                    WarConsequence(
                        badge,
                        "[civ] will join them in the war".fillPlaceholders(allyName).tr(hideIcons = true),
                        "It is the ally of [civ]".fillPlaceholders(name).tr(hideIcons = true),
                    )
                )
            }
            // Known city-states allied with them
            val csAllies = viewingCiv.getKnownCivs().filter { it.isCityState && it.allyCiv == otherCiv && !it.isAtWarWith(viewingCiv) }
            for (cs in csAllies.take(2)) {
                out.add(
                    WarConsequence(
                        EmpireBadge(cs, viewingCiv, 54f),
                        "[civ] will join them in the war".fillPlaceholders(cs.civName.tr(hideIcons = true)).tr(hideIcons = true),
                        "It is the ally of [civ]".fillPlaceholders(name).tr(hideIcons = true),
                    )
                )
            }
            if (otherDiplo.hasFlag(DiplomacyFlags.AgreedToNotAttackUs)) {
                out.add(
                    WarConsequence(
                        redNumberBadge(-40),
                        "This will break your promise to not attack them.".tr(),
                        "Other leaders will view this unfavorably.".tr(),
                    )
                )
            }
            if (ourDiplo.hasFlag(DiplomacyFlags.DeclarationOfFriendship)) {
                out.add(
                    WarConsequence(
                        redNumberBadge(-40),
                        "You break your declaration of friendship".tr(),
                        "−40 with [civ], −20 with everybody else you know".fillPlaceholders(name).tr(hideIcons = true),
                    )
                )
            }
            // Active trades that will cancel
            val activeTrade = ourDiplo.trades.firstOrNull { it.ourOffers.isNotEmpty() || it.theirOffers.isNotEmpty() }
            if (activeTrade != null) {
                val sample = activeTrade.theirOffers.firstOrNull() ?: activeTrade.ourOffers.first()
                val detail = if (activeTrade.theirOffers.isNotEmpty())
                    "[civ] stops giving you [items]".fillPlaceholders(name, activeTrade.theirOffers.joinToString(", ") { formatDealItem(it) }).tr(hideIcons = true)
                else "You stop giving [items]".fillPlaceholders(activeTrade.ourOffers.joinToString(", ") { formatDealItem(it) }).tr(hideIcons = true)
                out.add(WarConsequence(tradeRowIcon(sample, ruleset, 54f), "Your trade ends".tr(), detail))
            }
            // Our defensive pacts with third parties that will cancel
            for (dm in viewingCiv.diplomacy.values) {
                if (dm.otherCiv != otherCiv && dm.diplomaticStatus == DiplomaticStatus.DefensivePact && dm.otherCiv !in dpAllies) {
                    out.add(
                        WarConsequence(
                            EmpireBadge(dm.otherCiv, viewingCiv, 54f),
                            "This will cancel your defensive pact with [${dm.otherCiv.civName}]".tr(hideIcons = true),
                            "",
                        )
                    )
                }
            }
            out.add(
                WarConsequence(
                    redNumberBadge(-20),
                    "[civ] won't forget it".fillPlaceholders(name).tr(hideIcons = true),
                    "And the years of peace no longer count".tr(hideIcons = true),
                )
            )
        }

        val peaceTurns = ruleset.modOptions.constants.minimumWarDuration
        out.add(
            WarConsequence(
                OwnThing("blade", 54f),
                "[turns] turns of war at least".fillPlaceholders(peaceTurns.toString()).tr(),
                "Before that nobody talks about peace".tr(),
            )
        )
        return out
    }

    // -------------------------------------------------------------------------
    // City-State View (diplomacy-citystate.jpg)
    // -------------------------------------------------------------------------

    private fun buildCityStateContent(layer: Group, otherCiv: Civilization, rx: Float, rw: Float, containerH: Float) {
        val otherDiplo = otherCiv.getDiplomacyManager(viewingCiv)!!
        val ourDiplo = viewingCiv.getDiplomacyManager(otherCiv)!!
        val atWar = viewingCiv.isAtWarWith(otherCiv)
        otherCiv.cityStateFunctions.updateAllyCivForCityState()

        val influence = otherDiplo.getInfluence().roundToInt()
        val ally = otherCiv.allyCiv
        val isAlly = !atWar && ally == viewingCiv
        val isFriend = !atWar && !isAlly && influence >= 30
        val pledged = otherDiplo.diplomaticStatus == DiplomaticStatus.Protector

        // Header: "[Type] city-state" + personality / ally / protectors subtitle
        layer.addActor(
            HudStyle.label(
                "[type] city-state".fillPlaceholders(otherCiv.cityStateType.name.tr()).tr(),
                38f,
                Color.valueOf("#f3ead6"),
                translate = false,
            ).apply {
                setBounds(p(rx), yTop(containerH, 52f, 48f), p(rw), p(48f))
            }
        )
        val allyText = when {
            ally == null -> "Nobody's ally".tr(hideIcons = true)
            ally == viewingCiv -> "Ally of [civ]".fillPlaceholders(viewingCiv.civName.tr(hideIcons = true)).tr(hideIcons = true)
            viewingCiv.knows(ally) -> "Ally of [civ]".fillPlaceholders(ally.civName.tr(hideIcons = true)).tr(hideIcons = true)
            else -> "Ally of [civ]".fillPlaceholders("Unknown civilization".tr(hideIcons = true)).tr(hideIcons = true)
        }
        val subtitle = buildString {
            append("[personality] by nature.".fillPlaceholders(otherCiv.cityStatePersonality.name.tr()).tr())
            append(" ").append(allyText)
            if (pledged) append(". ").append("Under your protection".tr())
            val protectors = otherCiv.cityStateFunctions.getProtectorCivs().filter { it != viewingCiv }
            if (protectors.isNotEmpty()) append(". ").append("Protected by".tr()).append(": ").append(protectors.joinToString(", ") { nameIfKnown(it) })
        }
        layer.addActor(
            HudStyle.label(subtitle, 18f, HudStyle.woodQuiet, translate = false).apply {
                setEllipsis(true)
                setBounds(p(rx + 2f), yTop(containerH, 108f, 28f), p(rw - 4f), p(28f))
            }
        )

        // Main Walnut Board (1026 × 456)
        val boardH = 456f
        val board = Board().apply {
            pad(0f)
            setBounds(p(rx), yTop(containerH, 180f, boardH), p(rw), p(boardH))
        }
        val bGroup = Group().apply {
            isTransform = false
            setSize(p(rw), p(boardH))
        }
        val seamX = (rw - 348f).coerceAtLeast(480f)
        val gaugeW = (seamX - 70f).coerceAtLeast(420f)

        val statusWord = when {
            atWar -> "At war".tr()
            isAlly -> "Ally".tr()
            isFriend -> "Friend".tr()
            else -> "Neutral".tr()
        }
        val needText = when {
            atWar -> ""
            influence < 30 -> "[amount] more to be its friend".fillPlaceholders((30 - influence).toString()).tr()
            isAlly -> {
                val turns = otherDiplo.getTurnsToRelationshipChange()
                if (turns > 0) "Relationship changes in another [$turns] turns".tr() else ""
            }
            ally != null -> {
                val allyInf = otherCiv.getDiplomacyManager(ally)!!.getInfluence().roundToInt()
                val allyName = if (viewingCiv.knows(ally)) ally.civName.tr(hideIcons = true) else "Unknown civilization".tr()
                "[civ] has [amount]: you need more than that".fillPlaceholders(allyName, allyInf.toString()).tr(hideIcons = true, hideStats = true)
            }
            else -> "[amount] more to be its ally".fillPlaceholders((60 - influence).coerceAtLeast(1).toString()).tr()
        }

        val statusLabel = HudStyle.label(statusWord, 28f, HudStyle.woodText, medium = true, translate = false).apply {
            pack()
            setPosition(p(30f), yTop(p(boardH), 20f, 34f))
        }
        bGroup.addActor(statusLabel)
        if (needText.isNotEmpty()) {
            val needX = max(145f, statusLabel.width / p(1f) + 46f)
            bGroup.addActor(
                HudStyle.label(needText, 15.5f, HudStyle.quiet, translate = false).apply {
                    setEllipsis(true)
                    setBounds(p(needX), yTop(p(boardH), 29f, 24f), p(seamX - needX - 115f), p(24f))
                }
            )
        }
        bGroup.addActor(
            HudStyle.label(
                if (influence < 0) signedMinus(influence) else influence.toString(),
                28f,
                if (influence < 0) HudStyle.bad else HudStyle.text,
                medium = true,
                translate = false,
            ).apply {
                setAlignment(Align.right)
                setBounds(p(seamX - 118f), yTop(p(boardH), 20f, 34f), p(88f), p(34f))
            }
        )

        val minG = if (influence < 0) -60f else 0f
        val maxG = if (influence < 0) 60f else max(90f, (influence + 25).toFloat())
        val gauge = DiplomacyGauge(
            value = influence.toFloat(),
            minVal = minG,
            maxVal = maxG,
            marks = listOf(
                GaugeMark(0f, "0", tick = false),
                GaugeMark(30f, "30, ${"friend".tr()}", tick = true, active = isFriend),
                GaugeMark(60f, "60, ${"ally".tr()}", tick = true, active = isAlly),
            ),
            widthPts = gaugeW,
        ).apply {
            setPosition(p(34f), yTop(p(boardH), 68f, 38f))
        }
        cityStateGauge = gauge
        bGroup.addActor(gauge)

        // AS A FRIEND & AS YOUR ALLY bonus columns
        val colHalfW = ((seamX - 50f) / 2f).coerceAtLeast(220f)
        bGroup.addActor(
            buildCsBonusColumn(
                "As a friend",
                otherCiv,
                RelationshipLevel.Friend,
                active = isFriend,
                includeResources = false,
                widthPts = colHalfW,
            ).apply {
                setBounds(p(30f), yTop(p(boardH), 126f, 118f), p(colHalfW), p(118f))
            }
        )
        bGroup.addActor(
            buildCsBonusColumn(
                "As your ally",
                otherCiv,
                RelationshipLevel.Ally,
                active = isAlly,
                includeResources = true,
                widthPts = colHalfW,
            ).apply {
                setBounds(p(30f + colHalfW + 14f), yTop(p(boardH), 126f, 118f), p(colHalfW), p(118f))
            }
        )

        // Vertical seamline (top half only, above GIVE IT GOLD well)
        bGroup.addActor(ImageGetter.getDot(Color.valueOf("#8f8163aa")).apply {
            setBounds(p(seamX), yTop(p(boardH), 22f, 216f), p(2f), p(216f))
        })

        // Right top column: IT ASKS FOR (quests + war quests + Show on the map)
        val qx = seamX + 30f
        val qw = rw - qx - 18f
        bGroup.addActor(
            HudStyle.label("It asks for".tr().uppercase(), 14f, HudStyle.woodQuiet, medium = true, translate = false).apply {
                setBounds(p(qx), yTop(p(boardH), 27f, 20f), p(qw), p(20f))
            }
        )
        val questSection = buildCsQuestsSection(otherCiv, qw)
        questSection.setBounds(p(qx), yTop(p(boardH), 54f, 186f), p(qw), p(186f))
        bGroup.addActor(questSection)

        // Bottom recessed Well: GIVE IT GOLD
        val wellW = rw - 28f
        val wellH = 192f
        val giftWell = Well(Material.Leather, plain = true).apply {
            pad(0f)
            setBounds(p(14f), p(14f), p(wellW), p(wellH))
        }
        val gGroup = Group().apply {
            isTransform = false
            setSize(p(wellW), p(wellH))
        }
        gGroup.addActor(
            HudStyle.label("Give it gold".tr().uppercase(), 14f, HudStyle.woodQuiet, medium = true, translate = false).apply {
                setBounds(p(18f), yTop(p(wellH), 14f, 20f), p(260f), p(20f))
            }
        )
        val decay = otherDiplo.getCityStateInfluenceDegrade()
        val decayText = if (decay <= 0f) {
            "Influence is steady".tr()
        } else {
            val formatted = if (decay == decay.toInt().toFloat()) decay.toInt().toString() else "%.1f".format(decay)
            "Influence falls by [amount] each turn".fillPlaceholders(formatted).tr()
        }
        gGroup.addActor(
            HudStyle.label(decayText, 14.5f, HudStyle.quiet, translate = false).apply {
                setAlignment(Align.right)
                setBounds(p(wellW - 340f), yTop(p(wellH), 14f, 20f), p(322f), p(20f))
            }
        )

        val giftAmounts = listOf(250, 500, 1000)
        val coinHeights = listOf(84f, 104f, 114f)
        val coinLefts = listOf(24f, 12f, 4f)
        val colSpan = (wellW - 36f - 44f) / 3f
        val notTurnReason = if (screen.isNotPlayersTurn()) screen.getChangeStateProblem() else null

        for ((i, amount) in giftAmounts.withIndex()) {
            val gain = otherCiv.cityStateFunctions.influenceGainedByGift(viewingCiv, amount)
            val reason = notTurnReason
                ?: if (atWar) otherCiv.cityStateFunctions.getWarProblem()
                else if (viewingCiv.gold < amount) UnitActionProblems.notEnough(amount, "Gold", viewingCiv.gold)
                else null
            val gx = 18f + i * (colSpan + 22f)
            val slot = Group().apply {
                isTransform = false
                setBounds(p(gx), yTop(p(wellH), 30f, 148f), p(colSpan), p(148f))
            }

            val coinDrawable = InterfaceArt.icon("diplomacy/coins${i + 1}")
            if (coinDrawable != null) {
                val aspect = coinDrawable.minWidth / coinDrawable.minHeight.coerceAtLeast(1f)
                val ch = coinHeights[i]
                val cw = ch * aspect
                slot.addActor(Image(coinDrawable, Scaling.fit).apply {
                    touchable = Touchable.disabled
                    if (reason != null) color = Color(0.55f, 0.55f, 0.55f, 0.85f)
                    setBounds(p(coinLefts[i]), p(30f), p(cw), p(ch))
                })
            }

            slot.addActor(
                HudStyle.label(
                    "+[amount] influence".fillPlaceholders(gain.toString()).tr(),
                    19f,
                    if (reason != null) HudStyle.off else HudStyle.good,
                    medium = true,
                    translate = false,
                ).apply {
                    setBounds(p(colSpan * 0.52f), yTop(p(148f), 46f, 26f), p(colSpan * 0.46f), p(26f))
                }
            )

            val btn = Key(
                amount.toString(),
                KeyTone.Blue,
                icon = YieldIcon.Gold,
                reason = reason,
            ) {
                otherCiv.cityStateFunctions.receiveGoldGift(viewingCiv, amount)
                rebuild()
            }.apply {
                setBounds(0f, 0f, p(colSpan), p(42f))
                if (reason == null) {
                    addListener(object : InputListener() {
                        override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                            cityStateGauge?.previewValue = (influence + gain).toFloat()
                        }
                        override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                            cityStateGauge?.previewValue = null
                        }
                    })
                }
            }
            slot.addActor(btn)
            gGroup.addActor(slot)
        }
        giftWell.addActor(gGroup)
        bGroup.addActor(giftWell)

        board.addActor(bGroup)
        layer.addActor(board)

        // Bottom City-State Action Row
        buildCityStateActionRow(layer, otherCiv, ourDiplo, otherDiplo, rx, rw, containerH)
    }

    private fun buildCsBonusColumn(
        title: String,
        otherCiv: Civilization,
        level: RelationshipLevel,
        active: Boolean,
        includeResources: Boolean,
        widthPts: Float,
    ): Table {
        val box = Table().apply { top().left() }
        box.add(
            HudStyle.label(
                title.tr().uppercase(),
                14f,
                if (active) HudStyle.good else HudStyle.woodQuiet,
                medium = true,
                translate = false,
            )
        ).left().padBottom(p(8f)).row()

        val gameContext = GameContext(viewingCiv)
        val bonuses = CityStateFunctions.getCityStateBonuses(otherCiv.cityStateType, level)
            .filterNot { it.isHiddenToUsers() }
            .filter { it.conditionalsApply(gameContext) }
            .toList()
        val lines = tidyEffects(bonuses.map { it.getDisplayText().tr(hideIcons = true) })
        val displayLine = lines.firstOrNull().orEmpty()

        if (displayLine.isNotEmpty()) {
            val row = Table().apply { left() }
            val isMilitaristic = otherCiv.cityStateType.name == "Militaristic"
            val iconActor: Actor = when (otherCiv.cityStateType.name) {
                "Religious" -> Good(YieldIcon.Faith, 28f)
                "Cultured" -> Good(YieldIcon.Culture, 28f)
                "Maritime" -> Good(YieldIcon.Food, 28f)
                "Mercantile" -> Good(YieldIcon.Happiness, 28f)
                "Militaristic" -> Thing.create(Thing.Kind.Unit, otherCiv.cityStateUniqueUnit ?: "Warrior", 36f)
                else -> Thing.create(Thing.Kind.CityState, otherCiv.cityStateType.name, 32f)
            }
            val iconSz = if (isMilitaristic) 36f else 28f
            row.add(iconActor).size(p(iconSz)).padRight(p(10f))
            row.add(
                HudStyle.label(displayLine, 17f, HudStyle.text, medium = true, translate = false).apply {
                    wrap = true
                }
            ).width(p(widthPts - iconSz - 16f)).left()
            box.add(row).left().padBottom(p(6f)).row()
            for (line in lines.drop(1)) box.add(HudStyle.label(line, 15f, HudStyle.text, translate = false).apply { setEllipsis(true) }.also(::hoverIfCut))
                .width(p(widthPts - 16f)).left().padBottom(p(4f)).row()
        }

        if (includeResources) {
            val resources = otherCiv.cityStateFunctions.getCityStateResourcesForAlly()
                .filter { it.resource.resourceType != ResourceType.Bonus }
            if (resources.isNotEmpty()) {
                val resRow = Table().apply { left() }
                for (supply in resources) {
                    val resName = supply.resource.name
                    val chip = Table().apply {
                        left()
                        touchable = Touchable.enabled
                        add(Thing.create(Thing.Kind.Resource, resName, 34f)).size(p(34f)).padRight(p(8f))
                        val labelText = when (resources.size) {
                            1 -> "Its [resource]".fillPlaceholders(resName.tr(hideIcons = true).lowercase()).tr()
                            2 -> "${resName.tr(hideIcons = true)} (${supply.amount})"
                            else -> supply.amount.tr() // The name is there on pointing at it
                        }
                        add(HudStyle.label(labelText, 15.5f, HudStyle.text, translate = false))
                        onActivation { screen.openCivilopedia(supply.resource.makeLink()) }
                        hover(this, resName.tr(hideIcons = true))
                    }
                    resRow.add(chip).padRight(p(12f))
                }
                box.add(resRow).left()
            }
        }
        return box
    }

    private fun buildCsQuestsSection(otherCiv: Civilization, widthPts: Float): Table {
        val list = Table().apply { top().left() }
        val quests = otherCiv.questManager.getAssignedQuestsFor(viewingCiv).toList()
        val warTargets = otherCiv.getKnownCivs().filter { otherCiv.questManager.isWarWithMajorActive(it) && viewingCiv != it }.toList()

        for (target in warTargets) {
            val knows = viewingCiv.knows(target)
            val targetName = if (knows) target.civName.tr(hideIcons = true) else "Unknown civilization".tr()
            val header = Table().apply { left() }
            if (knows) header.add(EmpireBadge(target, viewingCiv, 42f)).size(p(42f)).padRight(p(12f))
            else header.add(OwnThing("blade", 42f)).size(p(42f)).padRight(p(12f))
            header.add(
                HudStyle.label("War against [$targetName]".tr(hideIcons = true), 18f, HudStyle.text, medium = true, translate = false).apply {
                    wrap = true
                }
            ).width(p(widthPts - 58f)).left()
            list.add(header).left().padBottom(p(8f)).row()

            val needed = otherCiv.questManager.unitsToKill(target).coerceAtLeast(1)
            val killed = otherCiv.questManager.unitsKilledSoFar(target, viewingCiv)
            val desc = "We need you to help us defend against [$targetName]. Killing [$needed] of their military units would slow their offensive.".tr(hideIcons = true)
            list.add(
                HudStyle.label(desc, 14.5f, HudStyle.text, translate = false).apply { wrap = true }
            ).width(p(widthPts - 6f)).left().padBottom(p(8f)).row()

            val progRow = Table().apply { left() }
            progRow.add(Bar(killed.toFloat() / needed.toFloat(), Ring.Tone.Amber))
                .width(p((widthPts - 88f).coerceAtLeast(120f))).height(p(10f)).padRight(p(12f))
            progRow.add(
                HudStyle.label("[amount] of [total]".fillPlaceholders(killed.toString(), needed.toString()).tr(), 15f, HudStyle.text, medium = true, translate = false)
            )
            list.add(progRow).left().padBottom(p(12f)).row()
        }

        for (assigned in quests) {
            val q = assigned.quest
            val title = if (q.influence > 0) "${q.name.tr(hideIcons = true)} (+${q.influence.toInt()})" else q.name.tr(hideIcons = true)
            val block = Table().apply {
                left()
                touchable = Touchable.enabled
                add(HudStyle.label(title, 17f, HudStyle.woodText, medium = true, translate = false).apply { wrap = true })
                    .width(p(widthPts - 8f)).left().row()
                add(HudStyle.label(assigned.getDescription().tr(hideIcons = true), 14.5f, HudStyle.text, translate = false).apply { wrap = true })
                    .width(p(widthPts - 8f)).left().padTop(p(3f)).row()
                if (q.duration > 0) {
                    add(HudStyle.label("[${assigned.getRemainingTurns()}] turns remaining".tr(), 13.5f, HudStyle.quiet, translate = false))
                        .left().padTop(p(2f)).row()
                }
                if (q.isGlobal()) {
                    val score = assigned.assignerCiv.questManager.getScoreStringForGlobalQuest(assigned)
                    if (score.isNotEmpty()) {
                        add(HudStyle.label(score.tr(hideIcons = true), 13.5f, HudStyle.gold, translate = false).apply { wrap = true })
                            .width(p(widthPts - 8f)).left().padTop(p(2f)).row()
                    }
                }
                onActivation { assigned.onClickAction() }
            }
            list.add(block).left().padBottom(p(10f)).row()
        }

        if (warTargets.isEmpty() && quests.isEmpty()) {
            list.add(HudStyle.label("Nothing at the moment.", 16f, HudStyle.quiet)).left().padTop(p(6f)).row()
        }

        val wrapper = Table().apply { top().left() }
        val hasCapital = otherCiv.getCapital() != null && viewingCiv.hasExplored(otherCiv.getCapital()!!.getCenterTile())
        wrapper.add(Scroll(list).apply { setFadeScrollBars(true) }).grow().row()
        if (hasCapital) {
            val show = Table().apply {
                left()
                touchable = Touchable.enabled
                add(Disc("world-blue", 34f, "OtherIcons/World")).size(p(34f)).padRight(p(10f))
                add(HudStyle.label("Show on the map", 15.5f, HudStyle.text, medium = true))
                onActivation(UncivSound.Paper) {
                    val ws = UncivGame.Current.resetToWorldScreen()
                    ws.mapHolder.setCenterPosition(otherCiv.getCapital()!!.location.toHexCoord(), selectUnit = false)
                }
            }
            wrapper.add(show).left().padTop(p(6f))
        }
        return wrapper
    }

    private fun improvableResourceTiles(otherCiv: Civilization) = otherCiv.cities.flatMap { it.getTiles() }.filter {
        val resource = it.tileResource
        otherCiv.canSeeResource(resource) &&
            resource.resourceType != ResourceType.Bonus &&
            (it.improvement == null || !resource.isImprovedBy(it.improvement!!))
    }

    private fun buildCityStateActionRow(
        layer: Group,
        otherCiv: Civilization,
        ourDiplo: DiplomacyManager,
        otherDiplo: DiplomacyManager,
        rx: Float,
        rw: Float,
        containerH: Float,
    ) {
        val atWar = viewingCiv.isAtWarWith(otherCiv)
        val canChangeDiplomacy = !ruleset.modOptions.hasUnique(UniqueType.DiplomaticRelationshipsCannotChange)
        val notTurnReason = if (screen.isNotPlayersTurn()) screen.getChangeStateProblem() else null
        val btnY = yTop(containerH, 668f, 46f)
        val rightEdge = rx + rw

        val warBtn: Key? = if (!atWar && canChangeDiplomacy) {
            val peaceTurns = ourDiplo.turnsToPeaceTreaty()
            val warReason = notTurnReason
                ?: if (peaceTurns > 0) "The peace treaty lasts for another [$peaceTurns] turns".tr() else null
            Key("Declare war", KeyTone.Red, large = true, reason = warReason) {
                overlay = Overlay.None
                mode = Mode.WarConfirm
                rebuild()
            }.apply {
                name = "diplo-declare-war"
            }
        } else null

        val rightKeys = ArrayList<Key>()

        // Optional: Diplomatic Marriage (Austria unique)
        if (viewingCiv.hasUnique(UniqueType.CityStateCanBeBoughtForGold)) {
            val cost = otherCiv.cityStateFunctions.getDiplomaticMarriageCost()
            val reason = notTurnReason
                ?: if (!otherCiv.cityStateFunctions.canBeMarriedBy(viewingCiv))
                    otherCiv.cityStateFunctions.getMarriageProblem(viewingCiv)
                else null
            rightKeys.add(Key(
                "Diplomatic marriage ([amount] gold)".fillPlaceholders(cost.toString()).tr(),
                KeyTone.Dark,
                large = true,
                reason = reason,
            ) {
                val newCities = otherCiv.cities
                otherCiv.cityStateFunctions.diplomaticMarriage(viewingCiv)
                UncivGame.Current.popScreen()
                for (city in newCities) viewingCiv.popupAlerts.add(PopupAlert(AlertType.DiplomaticMarriage, city.id))
            })
        }

        // Optional: Gift Improvement
        val improvable = improvableResourceTiles(otherCiv)
        val improvements = ruleset.tileImprovements.filter { it.value.turnsToBuild != -1 }.values
        val hasImprovable = improvable.any { tile ->
            improvements.any { imp -> tile.tileResource!!.isImprovedBy(imp.name) && tile.improvementFunctions.canBuildImprovement(imp, otherCiv.state) }
        }
        if (hasImprovable && !atWar) {
            val impReason = notTurnReason
                ?: if (otherDiplo.getInfluence() < 60) otherCiv.cityStateFunctions.notEnoughInfluence(60, viewingCiv) else null
            rightKeys.add(Key("Gift improvement", KeyTone.Dark, large = true, reason = impReason) {
                overlay = if (overlay == Overlay.GiftImprovement) Overlay.None else Overlay.GiftImprovement
                rebuild()
            })
        }

        // Demand tribute
        val tributeGold = otherCiv.cityStateFunctions.goldGainedByTribute()
        val tributeMods = otherCiv.cityStateFunctions.getTributeModifiers(viewingCiv, requireWholeList = true)
        val goldWillingness = tributeMods.values.sum()
        val tributeReason = notTurnReason
            ?: if (atWar) otherCiv.cityStateFunctions.getWarProblem() else null
        rightKeys.add(Key(
            "Demand [amount] gold".fillPlaceholders(tributeGold.toString()).tr(),
            KeyTone.Dark,
            large = true,
            reason = tributeReason,
        ) {
            overlay = if (overlay == Overlay.Tribute) Overlay.None else Overlay.Tribute
            rebuild()
        })

        // Rightmost: Negotiate peace (if at war) or Pledge to protect / Revoke protection
        if (atWar) {
            if (canChangeDiplomacy) {
                val ally = otherCiv.allyCiv
                val atWarWithAlly = ally != null && viewingCiv.knows(ally) && ally.isAtWarWith(viewingCiv)
                val lockTurns = if (ourDiplo.hasFlag(DiplomacyFlags.DeclaredWar)) ourDiplo.getFlag(DiplomacyFlags.DeclaredWar) else 0
                val peaceReason = notTurnReason
                    ?: if (atWarWithAlly) "Make peace with their ally [${ally.civName}] first".tr(hideIcons = true)
                    else if (lockTurns > 0) "War was declared recently - peace can be negotiated in [$lockTurns] turns".tr(hideIcons = true)
                    else null
                rightKeys.add(Key("Negotiate Peace", KeyTone.Blue, large = true, reason = peaceReason) {
                    ConfirmPopup(screen, "Peace with [${otherCiv.civName}]?", "Negotiate Peace", true) {
                        val tradeLogic = TradeLogic(viewingCiv, otherCiv)
                        val treaty = TradeOffer(Constants.peaceTreaty, TradeOfferType.Treaty, speed = viewingCiv.gameInfo.speed)
                        tradeLogic.currentTrade.ourOffers.add(treaty)
                        tradeLogic.currentTrade.theirOffers.add(treaty.copy())
                        tradeLogic.acceptTrade()
                        rebuild()
                    }.open()
                })
            }
        } else {
            val pledged = otherDiplo.diplomaticStatus == DiplomaticStatus.Protector
            if (!pledged) {
                val pledgeReason = notTurnReason
                    ?: if (!otherCiv.cityStateFunctions.otherCivCanPledgeProtection(viewingCiv))
                        otherCiv.cityStateFunctions.getPledgeProtectionProblem(viewingCiv)
                    else null
                rightKeys.add(Key("Pledge to protect", KeyTone.Dark, large = true, reason = pledgeReason) {
                    ConfirmPopup(screen, "Declare Protection of [${otherCiv.civName}]?", "Pledge to protect", true) {
                        otherCiv.cityStateFunctions.addProtectorCiv(viewingCiv)
                        rebuild()
                    }.open()
                }.apply {
                    if (pledgeReason == null) {
                        hover(this, "Who attacks it, angers you. Your influence rests at 10 instead of 0")
                    }
                })
            } else {
                val revokeReason = notTurnReason
                    ?: if (!otherCiv.cityStateFunctions.otherCivCanWithdrawProtection(viewingCiv))
                        otherCiv.cityStateFunctions.getWithdrawProtectionProblem(viewingCiv)
                    else null
                rightKeys.add(Key("Revoke Protection", KeyTone.Dark, large = true, reason = revokeReason) {
                    ConfirmPopup(screen, "Revoke protection for [${otherCiv.civName}]?", "Revoke Protection") {
                        otherCiv.cityStateFunctions.removeProtectorCiv(viewingCiv)
                        rebuild()
                    }.open()
                })
            }
        }

        placeActionRow(layer, warBtn, rightKeys, rx, rw, btnY)

        // Overlays: Tribute & Gift Improvement
        if (overlay == Overlay.Tribute) {
            val boxW = 460f
            val boxH = 340f
            val board = Board().apply {
                pad(p(16f))
                setBounds(p(rightEdge - boxW), yTop(containerH, 654f - boxH, boxH), p(boxW), p(boxH))
            }
            board.add(HudStyle.label("Tribute Willingness", 20f, HudStyle.woodText, medium = true)).left().padBottom(p(8f)).row()
            val modTable = Table().apply { top().left() }
            for ((k, v) in tributeMods) {
                val c = if (v >= 0) HudStyle.good else HudStyle.bad
                modTable.add(HudStyle.label(k.tr(hideIcons = true), 15f, c, translate = false)).growX().left().padRight(p(12f))
                modTable.add(HudStyle.label(signedMinus(v), 15f, c, medium = true, translate = false)).right().row()
            }
            board.add(Scroll(modTable)).growX().height(p(130f)).padBottom(p(10f)).row()
            board.add(
                Key("Take [$tributeGold] gold (-15 Influence)".tr(), KeyTone.Blue,
                    reason = if (goldWillingness < 0) "Their willingness needs to be at least [0], but it is [$goldWillingness]".tr() else null) {
                    otherCiv.cityStateFunctions.tributeGold(viewingCiv)
                    overlay = Overlay.None
                    rebuild()
                }
            ).growX().height(p(42f)).padBottom(p(8f)).row()

            val workerWill = otherCiv.cityStateFunctions.getTributeWillingness(viewingCiv, demandingWorker = true)
            val workerReason = if (workerWill < 0) "Their willingness needs to be at least [0], but it is [$workerWill]".tr() else null
            board.add(
                Key("Take worker (-50 Influence)".tr(), KeyTone.Dark, reason = workerReason) {
                    otherCiv.cityStateFunctions.tributeWorker(viewingCiv)
                    overlay = Overlay.None
                    rebuild()
                }
            ).growX().height(p(42f))
            layer.addActor(board)
        } else if (overlay == Overlay.GiftImprovement) {
            val boxW = 440f
            val boxH = 260f
            val board = Board().apply {
                pad(p(16f))
                setBounds(p(rightEdge - boxW), yTop(containerH, 654f - boxH, boxH), p(boxW), p(boxH))
            }
            board.add(HudStyle.label("Gift Improvement", 20f, HudStyle.woodText, medium = true)).left().padBottom(p(10f)).row()
            val list = Table().apply { top().left() }
            for (tile in improvable) {
                for (imp in improvements) {
                    if (tile.tileResource!!.isImprovedBy(imp.name) && tile.improvementFunctions.canBuildImprovement(imp, otherCiv.state)) {
                        val reason = if (viewingCiv.gold < 200) UnitActionProblems.notEnough(200, "Gold", viewingCiv.gold) else null
                        list.add(
                            Key("Build [${imp.name}] on [${tile.tileResource!!.name}] (200 Gold)".tr(hideIcons = true), KeyTone.Dark, reason = reason) {
                                viewingCiv.addGold(-200)
                                tile.stopWorkingOnImprovement()
                                tile.setImprovement(imp, otherCiv)
                                otherCiv.cache.updateCivResources()
                                overlay = Overlay.None
                                rebuild()
                            }
                        ).growX().height(p(42f)).padBottom(p(8f)).row()
                    }
                }
            }
            board.add(Scroll(list)).grow()
            layer.addActor(board)
        }
    }

    // -------------------------------------------------------------------------
    // Active Trade Desk (trade.jpg)
    // -------------------------------------------------------------------------

    private fun buildTradeContent(
        layer: Group,
        otherCiv: Civilization,
        tradeView: TradeView,
        wPts: Float,
        containerH: Float,
    ) {
        val cx = wPts / 2f
        val containerHPts = containerH / p(1f)
        val ourStaged = tradeView.ourStagedOffers()
        val theirStaged = tradeView.theirStagedOffers()
        val ourAvail = tradeView.ourAvailableOffers()
        val theirAvail = tradeView.theirAvailableOffers()
        val theirForeign = screen.viewingCivView.gameView.getForeignCivView(otherCiv)

        // Left & right walnut Has boards, sized cleanly for 16:9 and narrower 16:10 windows
        val hasW = if (wPts < 1480f) 236f else 254f
        val sideMargin = 16f
        val offerBtnW = hasW.coerceAtMost(238f)
        val offerBtnH = 54f
        val offerBtnYTop = min(692f, containerHPts - offerBtnH - 12f)
        val maxHasListH = min(560f, (offerBtnYTop - 16f - 82f - 16f).coerceAtLeast(220f))

        val leftHas = buildHasBoard(
            civ = viewingCiv,
            otherCiv = otherCiv,
            available = ourAvail,
            staged = ourStaged,
            counterAvailable = theirAvail,
            isOurs = true,
            tradeView = tradeView,
            boardW = hasW,
            maxListH = maxHasListH,
        )
        leftHas.setBounds(p(sideMargin), yTop(containerH, 16f, leftHas.prefHeight / p(1f)), p(hasW), leftHas.prefHeight)
        layer.addActor(leftHas)

        val rightHas = buildHasBoard(
            civ = otherCiv,
            otherCiv = viewingCiv,
            available = theirAvail,
            staged = theirStaged,
            counterAvailable = ourAvail,
            isOurs = false,
            tradeView = tradeView,
            boardW = hasW,
            maxListH = maxHasListH,
        )
        rightHas.setBounds(p(wPts - sideMargin - hasW), yTop(containerH, 16f, rightHas.prefHeight / p(1f)), p(hasW), rightHas.prefHeight)
        layer.addActor(rightHas)

        // Middle corridor between left and right Has boards
        val corridorLeft = sideMargin + hasW + 14f
        val corridorRight = wPts - sideMargin - hasW - 14f
        val middleW = (corridorRight - corridorLeft).coerceAtLeast(520f)
        val scalesFit = (middleW / 950f).coerceIn(0.62f, 1f)

        // Scales in center
        val (lean, statusText, isFairText) = computeTradeLeanAndStatus(otherCiv, tradeView)
        val scales = ScalesWidget(
            ruleset = ruleset,
            pictures = pictures,
            scaleFactor = scalesFit,
            onTakeOurs = { offer -> removeStagedOffer(offer, ourStaged, theirStaged, tradeView) },
            onTakeTheirs = { offer -> removeStagedOffer(offer, theirStaged, ourStaged, tradeView) },
        ).apply {
            setPosition(p(cx), yTop(containerH, 104f))
            setOffers(ourStaged, theirStaged, lean)
        }
        this.scales = scales
        layer.addActor(scales)

        // YOU GIVE / YOU GET lists under pans, guaranteed inside the middle corridor
        val centerW = if (middleW < 880f) 204f else 240f
        val givesW = min(352f, ((middleW - centerW - 24f) / 2f).coerceAtLeast(180f))
        val givesTop = 450f - (1f - scalesFit) * 48f
        val givesH = min(262f, (containerHPts - givesTop - 36f).coerceAtLeast(140f))
        val ourGivesX = if (scalesFit >= 0.99f) (cx - 476f).coerceAtLeast(corridorLeft) else corridorLeft
        val theirGivesX = if (scalesFit >= 0.99f) (cx + 124f).coerceAtMost(corridorRight - givesW) else (corridorRight - givesW)

        val ourResources = viewingCiv.getCivResourcesByName()
        val ourGives = buildTradeGivesList(
            heading = "You give",
            staged = ourStaged,
            available = ourAvail,
            counterStaged = theirStaged,
            isOurs = true,
            ourResources = ourResources,
            tradeView = tradeView,
            givesW = givesW,
            maxListH = givesH,
        )
        ourGives.setBounds(p(ourGivesX), yTop(containerH, givesTop, givesH + 28f), p(givesW), p(givesH + 28f))
        layer.addActor(ourGives)

        val theirGives = buildTradeGivesList(
            heading = "You get",
            staged = theirStaged,
            available = theirAvail,
            counterStaged = ourStaged,
            isOurs = false,
            ourResources = ourResources,
            tradeView = tradeView,
            givesW = givesW,
            maxListH = givesH,
        )
        theirGives.setBounds(p(theirGivesX), yTop(containerH, givesTop, givesH + 28f), p(givesW), p(givesH + 28f))
        layer.addActor(theirGives)

        // Center status text + Suggest fair deal button
        val statusTop = min(566f, containerHPts - 140f)
        val statusLabel = HudStyle.label(
            statusText,
            18f,
            if (isFairText) HudStyle.good else HudStyle.text,
            medium = true,
            translate = false,
        ).apply {
            setAlignment(Align.center)
            wrap = true
            setBounds(p(cx - centerW / 2f), yTop(containerH, statusTop, 54f), p(centerW), p(54f))
        }
        layer.addActor(statusLabel)

        val isEmpty = ourStaged.isEmpty() && theirStaged.isEmpty()
        val notTurnReason = if (screen.isNotPlayersTurn()) screen.getChangeStateProblem() else null
        val emptyReason = if (isEmpty) "Add something to the trade first".tr() else null

        if (tradeView.canSuggestFairDeal()) {
            // Exact label "Suggest fair deal" is asserted by TurnCheck.kt
            val fairBtn = Key("Suggest fair deal", KeyTone.Dark, reason = notTurnReason ?: emptyReason) {
                val res = tradeView.suggestFairDeal()
                when (res.status) {
                    FairDealStatus.Suggested -> {
                        fairSnapshot = snapshotTrade(tradeView)
                        noFairDealFound = false
                        tradeView.tryRetractOffer()
                    }
                    FairDealStatus.AlreadyBalanced -> {
                        fairSnapshot = snapshotTrade(tradeView)
                        noFairDealFound = false
                    }
                    FairDealStatus.NoFairDealFound -> {
                        noFairDealFound = true
                    }
                    FairDealStatus.Unavailable -> Unit
                }
                rebuild()
            }.apply {
                name = "trade-suggest-fair"
                setBounds(p(cx - centerW / 2f), yTop(containerH, statusTop + 64f, 44f), p(centerW), p(44f))
            }
            layer.addActor(fairBtn)
        }

        // Bottom-right Offer trade / Retract offer button
        val isPending = tradeView.hasPendingOfferFromUs()
        val offerBtnText = if (isPending) "Retract offer" else "Offer trade"
        val offerBtn = Key(offerBtnText, KeyTone.Blue, large = true, reason = notTurnReason ?: if (!isPending) emptyReason else null) {
            if (tradeView.hasPendingOfferFromUs()) {
                tradeView.tryRetractOffer()
            } else {
                // Preserve TradeTable.kt's Research Agreement gold top-up
                if (ourStaged.any { it.name == Constants.researchAgreement }) {
                    val researchCost = screen.viewingCivView.getResearchAgreementCost(theirForeign)
                    val ourGold = ourStaged.firstOrNull { it.type == TradeOfferType.Gold }?.amount ?: 0
                    val theirGold = theirStaged.firstOrNull { it.type == TradeOfferType.Gold }?.amount ?: 0
                    val newOurGold = viewingCiv.gold + theirGold - researchCost
                    val newTheirGold = theirForeign.gold + ourGold - researchCost
                    if (newOurGold < 0) {
                        theirAvail.firstOrNull { it.type == TradeOfferType.Gold }?.let {
                            theirStaged.add(it.copy(amount = -newOurGold))
                        }
                    }
                    if (newTheirGold < 0) {
                        ourAvail.firstOrNull { it.type == TradeOfferType.Gold }?.let {
                            ourStaged.add(it.copy(amount = -newTheirGold))
                        }
                    }
                }
                tradeView.tryProposeStagedTrade()
            }
            rebuild()
        }.apply {
            name = "trade-offer-button"
            setBounds(p(wPts - sideMargin - offerBtnW), yTop(containerH, offerBtnYTop, offerBtnH), p(offerBtnW), p(offerBtnH))
        }
        layer.addActor(offerBtn)
    }

    private fun buildHasBoard(
        civ: Civilization,
        otherCiv: Civilization,
        available: com.unciv.logic.trade.TradeOffersList,
        staged: com.unciv.logic.trade.TradeOffersList,
        counterAvailable: com.unciv.logic.trade.TradeOffersList,
        isOurs: Boolean,
        tradeView: TradeView,
        boardW: Float,
        maxListH: Float,
    ): Board {
        val ourForeign = screen.viewingCivView
        val theirForeign = screen.viewingCivView.gameView.getForeignCivView(if (isOurs) otherCiv else civ)

        val ordered = available
            .filter { it.name != Constants.peaceTreaty }
            .sortedWith(
                compareBy<TradeOffer>(
                    { tradeOfferPriority(it.type) },
                    { if (it.type == TradeOfferType.City) it.getOfferText() else it.name.tr(hideIcons = true, hideStats = true) },
                )
            )

        val listTable = Table().apply { top().left() }
        for ((index, availOffer) in ordered.withIndex()) {
            val stagedAmount = staged.firstOrNull { it.type == availOffer.type && it.name == availOffer.name }?.amount ?: 0
            val remaining = (availOffer.amount - stagedAmount).coerceAtLeast(0)
            val isRa = availOffer.name == Constants.researchAgreement
            val raDisabled = isRa && (viewingCiv.gold + otherCiv.gold <= ourForeign.getResearchAgreementCost(theirForeign) * 2)
            val allOnScales = remaining < 1 || !availOffer.isTradable()
            val disabled = allOnScales || raDisabled

            val secondText = when {
                raDisabled -> "Not enough gold".tr()
                allOnScales && stagedAmount > 0 -> "All on the scales".tr()
                allOnScales -> "Nothing to give".tr()
                availOffer.type == TradeOfferType.Gold -> remaining.toString()
                availOffer.type == TradeOfferType.Gold_Per_Turn -> "[amount] to give".fillPlaceholders(remaining.toString()).tr()
                availOffer.type == TradeOfferType.WarDeclaration ->
                    "[civ] joins in".fillPlaceholders(civ.civName.tr(hideIcons = true, hideStats = true)).tr(hideIcons = true, hideStats = true)
                availOffer.type == TradeOfferType.PeaceProposal -> "Peace".tr()
                availOffer.type == TradeOfferType.Treaty || availOffer.type == TradeOfferType.Agreement || availOffer.type == TradeOfferType.Embassy -> {
                    if (availOffer.duration > 0) "For [turns] turns".fillPlaceholders(availOffer.duration.toString()).tr() else "At once".tr()
                }
                availOffer.type == TradeOfferType.City -> "City".tr()
                availOffer.type == TradeOfferType.Technology -> "Technology".tr()
                else -> "[amount] to give".fillPlaceholders(remaining.toString()).tr()
            }

            val icon = tradeRowIcon(availOffer, ruleset, 44f, off = disabled)
            val rowBtn = Button(Button.ButtonStyle()).apply {
                val body = Table().apply { left() }
                body.add(icon).size(p(44f)).padRight(p(9f))
                val words = Table().apply { left() }
                words.add(
                    HudStyle.label(
                        offerDisplayTitle(availOffer),
                        16f,
                        if (disabled) HudStyle.off else HudStyle.text,
                        medium = true,
                        translate = false,
                    ).apply { setEllipsis(true) }
                ).growX().minWidth(0f).left().row()
                words.add(
                    HudStyle.label(
                        secondText,
                        13.5f,
                        if (disabled) HudStyle.off else HudStyle.quiet,
                        translate = false,
                    ).apply { setEllipsis(true) }
                ).growX().minWidth(0f).left()
                body.add(words).growX().minWidth(0f)
                add(body).growX().height(p(54f)).pad(0f, p(6f), 0f, p(6f)).row()
                if (index < ordered.lastIndex) {
                    add(ImageGetter.getDot(Color.valueOf("#8f816366"))).growX().height(p(1f)).padLeft(p(54f))
                }
                if (!disabled) {
                    onActivation(UncivSound.Paper) {
                        val step = when (availOffer.type) {
                            TradeOfferType.Gold -> min(50, remaining)
                            TradeOfferType.Treaty -> remaining
                            else -> min(1, remaining)
                        }
                        if (step > 0) {
                            val addCopy = availOffer.copy(amount = step)
                            staged.add(addCopy)
                            if (availOffer.type == TradeOfferType.Treaty) {
                                val counter = if (isOurs) tradeView.theirStagedOffers() else tradeView.ourStagedOffers()
                                counter.add(addCopy.copy())
                            }
                            onTradeModified(tradeView)
                        }
                    }
                } else {
                    isDisabled = true
                }
                // Show a hover card only when there is extra information beyond the visible row title
                val extraLines = ArrayList<String>()
                if (availOffer.duration > 0) extraLines.add("For [turns] turns".fillPlaceholders(availOffer.duration.toString()).tr())
                if (!isOurs && availOffer.type == TradeOfferType.Luxury_Resource && (viewingCiv.getCivResourcesByName()[availOffer.name] ?: 0) <= 0) {
                    extraLines.add("You have none: +4 happiness".tr())
                } else if (availOffer.type == TradeOfferType.Luxury_Resource && counterAvailable.none { it.name == availOffer.name && it.amount > 0 }) {
                    extraLines.add("Unique luxury".tr())
                }
                if (availOffer.type == TradeOfferType.WarDeclaration) {
                    extraLines.add("It starts with the deal, and nobody can take it back.".tr())
                }
                if (extraLines.isNotEmpty()) {
                    val tip = (listOf(offerDisplayTitle(availOffer)) + extraLines).joinToString("\n")
                    hover(this, tip, if (isOurs) HoverSide.Right else HoverSide.Left)
                }
            }
            listTable.add(rowBtn).width(p(boardW - 22f)).row()
        }

        val fullListH = max(56f, ordered.size * 55f)
        val listH = min(maxListH, fullListH)
        val boardH = 82f + listH

        return Board().apply {
            pad(0f)
            val header = Table().apply {
                left()
                add(EmpireBadge(civ, viewingCiv, 46f)).size(p(46f)).padRight(p(10f))
                add(
                    HudStyle.label(civ.civName.tr(hideIcons = true, hideStats = true), 19.5f, HudStyle.woodText, medium = true, translate = false).apply {
                        setEllipsis(true)
                    }
                ).growX().minWidth(0f).left()
            }
            add(header).growX().height(p(62f)).pad(p(6f), p(12f), 0f, p(12f)).row()
            val scroll = Scroll(listTable).apply {
                setFadeScrollBars(fullListH <= maxListH)
                setOverscroll(false, false)
            }
            add(scroll).width(p(boardW - 18f)).height(p(listH)).pad(0f, p(9f), p(12f), p(9f))
            setSize(p(boardW), p(boardH))
        }
    }

    private fun tradeOfferPriority(type: TradeOfferType): Int = when (type) {
        TradeOfferType.Gold -> 0
        TradeOfferType.Gold_Per_Turn -> 1
        TradeOfferType.Strategic_Resource -> 2
        TradeOfferType.Luxury_Resource -> 3
        TradeOfferType.Stockpiled_Resource -> 4
        TradeOfferType.Treaty -> 5
        TradeOfferType.Agreement -> 6
        TradeOfferType.Embassy -> 7
        TradeOfferType.WarDeclaration -> 8
        TradeOfferType.PeaceProposal -> 9
        TradeOfferType.Introduction -> 10
        TradeOfferType.Technology -> 11
        TradeOfferType.City -> 12
    }

    private fun buildTradeGivesList(
        heading: String,
        staged: com.unciv.logic.trade.TradeOffersList,
        available: com.unciv.logic.trade.TradeOffersList,
        counterStaged: com.unciv.logic.trade.TradeOffersList,
        isOurs: Boolean,
        ourResources: Map<String, Int>,
        tradeView: TradeView,
        givesW: Float,
        maxListH: Float,
    ): Table {
        val box = Table().apply { top().left() }
        box.add(
            HudStyle.label(heading.tr().uppercase(), 14f, HudStyle.woodQuiet, medium = true, translate = false)
        ).left().pad(0f, p(14f), p(7f), p(14f)).row()
        box.add(ImageGetter.getDot(Color.valueOf("#8f816388"))).growX().height(p(1f)).pad(0f, p(14f), p(2f), p(14f)).row()

        val rowW = (givesW - 16f).coerceAtLeast(160f)
        val sliderW = (rowW - 84f - 32f).coerceAtLeast(96f)
        val listTable = Table().apply { top().left() }
        if (staged.isEmpty()) {
            listTable.add(HudStyle.label("Nothing yet", 16f, HudStyle.quiet)).left().pad(p(12f), p(14f), 0f, 0f).row()
        } else {
            for ((index, offer) in staged.withIndex()) {
                val isMoney = offer.type == TradeOfferType.Gold || offer.type == TradeOfferType.Gold_Per_Turn
                val maxAvail = available.firstOrNull { it.type == offer.type && it.name == offer.name }?.amount ?: offer.amount

                if (isMoney && maxAvail > 0) {
                    val step = if (offer.type == TradeOfferType.Gold) 10 else 1
                    val pack = Table().apply { left() }
                    val topRow = Table().apply { left() }
                    val amtText = if (offer.type == TradeOfferType.Gold) {
                        "[amount] gold".fillPlaceholders(offer.amount.toString()).tr()
                    } else {
                        "[amount] gold each turn".fillPlaceholders(offer.amount.toString()).tr()
                    }
                    val amtLabel = HudStyle.label(amtText, 17.5f, HudStyle.gold, medium = true, translate = false).apply {
                        setEllipsis(true)
                        touchable = Touchable.enabled
                        onActivation {
                            AskNumberPopup(
                                screen.stage,
                                label = "Enter the amount of gold",
                                icon = ImageGetter.getStatIcon("Gold").surroundWithCircle(80f),
                                defaultValue = offer.amount,
                                amountButtons = if (offer.type == TradeOfferType.Gold) listOf(50, 500) else listOf(5, 15),
                                bounds = IntRange(0, maxAvail),
                                actionOnOk = { v -> setStagedGold(offer, v, staged, tradeView) },
                            ).open()
                        }
                    }
                    topRow.add(amtLabel).growX().minWidth(0f).left()
                    topRow.add(
                        HudStyle.label("of [amount]".fillPlaceholders(maxAvail.toString()).tr(), 14.5f, HudStyle.quiet, translate = false)
                    ).padRight(p(10f))
                    topRow.add(removeXButton { removeStagedOffer(offer, staged, counterStaged, tradeView) }).size(p(28f))
                    pack.add(topRow).growX().padBottom(p(6f)).row()

                    val sliderRow = Table().apply { left() }
                    val minusBtn = Key("−", KeyTone.Dark) {
                        setStagedGold(offer, (offer.amount - step).coerceAtLeast(1), staged, tradeView)
                    }.apply { pad(0f) }
                    val slider = RailControls.slider(
                        value = offer.amount.toFloat().coerceIn(1f, maxAvail.toFloat()),
                        min = 1f,
                        max = max(1, maxAvail).toFloat(),
                        step = 1f,
                    ) { newVal ->
                        val v = newVal.roundToInt().coerceIn(1, maxAvail)
                        if (v != offer.amount) {
                            offer.amount = v
                            amtLabel.setText(
                                if (offer.type == TradeOfferType.Gold) "[amount] gold".fillPlaceholders(v.toString()).tr()
                                else "[amount] gold each turn".fillPlaceholders(v.toString()).tr()
                            )
                            noFairDealFound = false
                            tradeView.tryRetractOffer()
                            updateScalesLeanOnly(tradeView)
                        }
                    }
                    // The button, the status and what is left are made anew once the slider is let go
                    val amountBefore = offer.amount
                    slider.addListener(object : InputListener() {
                        override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) = true
                        override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                            if (offer.amount != amountBefore) Gdx.app.postRunnable { if (stage != null && mode == Mode.Trade) rebuild() }
                        }
                    })
                    val plusBtn = Key("+", KeyTone.Dark) {
                        setStagedGold(offer, (offer.amount + step).coerceAtMost(maxAvail), staged, tradeView)
                    }.apply { pad(0f) }
                    sliderRow.add(minusBtn).size(p(34f), p(30f)).padRight(p(8f))
                    sliderRow.add(slider).width(p(sliderW)).height(p(28f)).padRight(p(8f))
                    sliderRow.add(plusBtn).size(p(34f), p(30f))
                    pack.add(sliderRow).growX()

                    listTable.add(pack).width(p(rowW)).height(p(86f)).pad(0f, p(8f), 0f, p(8f)).row()
                } else {
                    val pack = Table().apply { left() }
                    val words = Table().apply { left() }
                    words.add(
                        HudStyle.label(offerDisplayTitle(offer), 17.5f, HudStyle.text, medium = true, translate = false).apply {
                            setEllipsis(true)
                        }
                    ).growX().minWidth(0f).left().row()
                    val sub = buildStagedSubtitle(offer, isOurs, ourResources)
                    if (sub.isNotEmpty()) {
                        words.add(
                            HudStyle.label(sub, 14.5f, HudStyle.quiet, translate = false).apply {
                                setEllipsis(true)
                            }
                        ).growX().minWidth(0f).left().padTop(p(1f))
                    }
                    pack.add(words).growX().minWidth(0f).left()
                    if (offer.name != Constants.peaceTreaty) {
                        pack.add(removeXButton { removeStagedOffer(offer, staged, counterStaged, tradeView) }).size(p(28f)).padLeft(p(6f))
                    }
                    listTable.add(pack).width(p(rowW)).height(p(56f)).pad(0f, p(8f), 0f, p(8f)).row()
                }

                if (index < staged.lastIndex) {
                    listTable.add(ImageGetter.getDot(Color.valueOf("#8f816366")))
                        .width(p(rowW - 12f)).height(p(1f)).pad(0f, p(14f), 0f, p(14f)).row()
                }
            }
        }
        box.add(Scroll(listTable).apply { setFadeScrollBars(true) }).growX().height(p(maxListH))
        return box
    }

    private fun removeXButton(onRemove: () -> Unit): Button = Button(Button.ButtonStyle()).apply {
        add(HudStyle.label("✕", 18f, HudStyle.quiet, translate = false))
        onActivation(UncivSound.Paper) { onRemove() }
    }

    private fun buildStagedSubtitle(offer: TradeOffer, isOurs: Boolean, ourResources: Map<String, Int>): String {
        val parts = ArrayList<String>()
        when (offer.type) {
            TradeOfferType.Luxury_Resource, TradeOfferType.Strategic_Resource -> {
                if (offer.duration > 0) parts.add("[amount], for [turns] turns".fillPlaceholders(offer.amount.toString(), offer.duration.toString()).tr())
                else parts.add("${offer.amount}")
            }
            TradeOfferType.Treaty -> {
                if (offer.name == Constants.peaceTreaty) parts.add("[turns] turns for certain".fillPlaceholders(max(1, offer.duration).toString()).tr())
                else if (offer.duration > 0) parts.add("For [turns] turns".fillPlaceholders(offer.duration.toString()).tr())
            }
            else -> if (offer.duration > 0) parts.add("For [turns] turns".fillPlaceholders(offer.duration.toString()).tr()) else parts.add("At once".tr())
        }
        if (isOurs && (offer.type == TradeOfferType.Luxury_Resource || offer.type == TradeOfferType.Strategic_Resource)) {
            val have = ourResources[offer.name] ?: 0
            val left = have - offer.amount
            parts.add(
                when {
                    left > 0 -> "You keep [amount]".fillPlaceholders(left.toString()).tr()
                    offer.type == TradeOfferType.Luxury_Resource -> "You keep none: −4 happiness".tr()
                    else -> "You keep none".tr()
                }
            )
        } else if (!isOurs && offer.type == TradeOfferType.Luxury_Resource) {
            if ((ourResources[offer.name] ?: 0) <= 0) parts.add("You have none: +4 happiness".tr())
        }
        return parts.joinToString(". ")
    }

    private fun setStagedGold(offer: TradeOffer, amount: Int, staged: com.unciv.logic.trade.TradeOffersList, tradeView: TradeView) {
        if (amount <= 0) staged.remove(offer) else offer.amount = amount
        onTradeModified(tradeView)
    }

    private fun removeStagedOffer(
        offer: TradeOffer,
        staged: com.unciv.logic.trade.TradeOffersList,
        counterStaged: com.unciv.logic.trade.TradeOffersList,
        tradeView: TradeView,
    ) {
        if (offer.name == Constants.peaceTreaty) return
        staged.remove(offer)
        if (offer.type == TradeOfferType.Treaty) {
            counterStaged.removeAll { it.type == offer.type && it.name == offer.name }
        }
        onTradeModified(tradeView)
    }

    private fun onTradeModified(tradeView: TradeView) {
        noFairDealFound = false
        tradeView.tryRetractOffer()
        rebuild()
    }

    private fun updateScalesLeanOnly(tradeView: TradeView) {
        val civ = selectedCiv ?: return
        val (lean, _, _) = computeTradeLeanAndStatus(civ, tradeView)
        scales?.setOffers(tradeView.ourStagedOffers(), tradeView.theirStagedOffers(), lean)
    }

    private fun snapshotTrade(tradeView: TradeView): Trade = Trade().apply {
        ourOffers.addAll(tradeView.ourStagedOffers().map { it.copy() })
        theirOffers.addAll(tradeView.theirStagedOffers().map { it.copy() })
    }

    private fun nonMoneyMatches(a: List<TradeOffer>, b: List<TradeOffer>): Boolean {
        val aClean = a.filter { it.type != TradeOfferType.Gold && it.type != TradeOfferType.Gold_Per_Turn }
            .associate { (it.type to it.name) to it.amount }
        val bClean = b.filter { it.type != TradeOfferType.Gold && it.type != TradeOfferType.Gold_Per_Turn }
            .associate { (it.type to it.name) to it.amount }
        return aClean == bClean
    }

    private fun moneyEquivalent(offers: List<TradeOffer>): Float {
        val dur = viewingCiv.gameInfo.speed.dealDuration.toFloat().coerceAtLeast(1f)
        var total = 0f
        for (o in offers) {
            if (o.type == TradeOfferType.Gold) total += o.amount
            else if (o.type == TradeOfferType.Gold_Per_Turn) total += o.amount * dur * 0.8f
        }
        return total
    }

    private fun computeTradeLeanAndStatus(otherCiv: Civilization, tradeView: TradeView): Triple<Float?, String, Boolean> {
        val ours = tradeView.ourStagedOffers()
        val theirs = tradeView.theirStagedOffers()
        val realOurs = ours.filter { it.name != Constants.peaceTreaty }
        val realTheirs = theirs.filter { it.name != Constants.peaceTreaty }
        val isWar = viewingCiv.isAtWarWith(otherCiv)
        val empty = realOurs.isEmpty() && realTheirs.isEmpty() && !isWar

        val snap = fairSnapshot
        val sameAsFair = snap != null && nonMoneyMatches(ours, snap.ourOffers) && nonMoneyMatches(theirs, snap.theirOffers)
        val off = if (sameAsFair) {
            val curNet = moneyEquivalent(ours) - moneyEquivalent(theirs)
            val snapNet = moneyEquivalent(snap.ourOffers) - moneyEquivalent(snap.theirOffers)
            curNet - snapNet
        } else null

        val lean: Float? = when {
            empty -> 0f
            realOurs.isEmpty() && realTheirs.isNotEmpty() -> 7f
            realOurs.isNotEmpty() && realTheirs.isEmpty() -> -7f
            off != null -> -(off / 22f).coerceIn(-7f, 7f)
            else -> null
        }

        val them = otherCiv.civName.tr(hideIcons = true)
        val isPending = tradeView.hasPendingOfferFromUs()
        val text = when {
            isPending -> "${"Offered".tr(hideIcons = true)}\n${"[civ] decides on its turn".fillPlaceholders(them).tr(hideIcons = true)}"
            noFairDealFound -> "No fair deal can be found with these things".tr(hideIcons = true)
            empty -> "Nothing lies on the scales yet".tr(hideIcons = true)
            lean == -7f && off == null -> "A gift: you get nothing for it".tr(hideIcons = true)
            lean == 7f && off == null -> "You give nothing for it".tr(hideIcons = true)
            off != null -> when {
                abs(off) < 8f -> "A fair deal".tr(hideIcons = true)
                off > 0f -> "You give more than is fair".tr(hideIcons = true)
                else -> "You give less than is fair".tr(hideIcons = true)
            }
            else -> "[civ] decides on its turn".fillPlaceholders(them).tr(hideIcons = true)
        }
        val highlightFair = off != null && abs(off) < 8f && !isPending && !noFairDealFound
        return Triple(lean, text, highlightFair)
    }

    override fun dispose() {
        pictures.dispose()
    }
}
