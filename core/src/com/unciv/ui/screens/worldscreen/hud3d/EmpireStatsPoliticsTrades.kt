package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Scaling
import com.unciv.Constants
import com.unciv.GUI
import com.unciv.UncivGame
import com.unciv.logic.civilization.Civilization
import com.unciv.logic.civilization.NotificationCategory
import com.unciv.logic.civilization.NotificationIcon
import com.unciv.logic.civilization.diplomacy.DiplomacyFlags
import com.unciv.logic.civilization.diplomacy.DiplomaticStatus
import com.unciv.logic.civilization.diplomacy.RelationshipLevel
import com.unciv.logic.trade.TradeEvaluation
import com.unciv.logic.trade.TradeLogic
import com.unciv.logic.trade.TradeOffer
import com.unciv.logic.trade.TradeOfferType
import com.unciv.logic.trade.TradeRequest
import com.unciv.models.UncivSound
import com.unciv.models.ruleset.Policy.PolicyBranchType
import com.unciv.models.ruleset.tile.ResourceType
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.stats.Stat
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.components.fonts.Fonts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.civilopediascreen.CivilopediaCategories
import com.unciv.ui.screens.diplomacyscreen.DiplomacyScreen
import com.unciv.ui.screens.overviewscreen.EmpireOverviewCategories
import com.unciv.ui.screens.overviewscreen.WonderInfo
import com.unciv.ui.screens.pickerscreens.PolicyPickerScreen
import com.unciv.ui.screens.pickerscreens.TechPickerScreen
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
// 1. STATISTICS
// ─────────────────────────────────────────────────────────────────────────────

internal class StatisticsEmpirePage(private val ctx: EmpirePageContext) : EmpirePage {
    override val title = "Statistics"
    override val desk = Material.BrownLeather

    private enum class StatTab(val key: String, val label: String, val icon: YieldIcon, val stat: Stat?) {
        Gold("gold", "Gold", YieldIcon.Gold, Stat.Gold),
        Science("science", "Science", YieldIcon.Science, Stat.Science),
        Culture("culture", "Culture", YieldIcon.Culture, Stat.Culture),
        Faith("faith", "Faith", YieldIcon.Faith, Stat.Faith),
        Happiness("happiness", "Happiness", YieldIcon.Happiness, null),
    }

    private data class BreakdownEntry(
        val sourceKey: String,
        val label: String,
        val amount: Int,
        val detail: String? = null,
        val onClick: (() -> Unit)? = null,
    )

    private data class StatSnapshot(
        val tab: StatTab,
        val brings: List<BreakdownEntry>,
        val costs: List<BreakdownEntry>,
        val net: Int,
    )

    private val root = Table()
    private var selectedTab: StatTab = StatTab.Gold
    private var scalesActor: StatsScalesActor? = null

    override fun build(): Actor {
        ctx.overviewScreen.game.settings.addCompletedTutorialTask("See your stats breakdown")
        rebuild()
        return root
    }

    override fun select(selection: String) {
        val target = visibleTabs().firstOrNull {
            it.key.equals(selection, ignoreCase = true) || it.label.equals(selection, ignoreCase = true)
        } ?: return
        if (target != selectedTab) {
            selectedTab = target
            rebuild()
        }
    }

    override fun refresh() {
        rebuild()
    }

    private fun visibleTabs(): List<StatTab> =
        if (ctx.gameInfo.isReligionEnabled()) StatTab.entries else StatTab.entries.filter { it != StatTab.Faith }

    private fun rebuild() {
        root.clearChildren()
        val tabs = visibleTabs()
        if (selectedTab !in tabs) selectedTab = StatTab.Gold

        val snapshots = tabs.associateWith { buildSnapshot(it) }
        val active = snapshots[selectedTab] ?: buildSnapshot(StatTab.Gold)

        val narrow = ctx.overviewScreen.stage.width < ctx.p(1360f)
        val leftWidth = ctx.p(if (narrow) 86f else 98f)
        val rightWidth = ctx.p(if (narrow) 295f else 334f)
        val gap = ctx.p(if (narrow) 12f else 18f)

        root.add(buildLeftRail(tabs, snapshots)).width(leftWidth).growY().top().pad(ctx.p(10f), ctx.p(8f), ctx.p(10f), gap)
        val centerWrap = Table().apply {
            add(buildCenterColumn(active)).grow().minSize(0f).row()
            if (ctx.ruleset.modOptions.hasUnique(UniqueType.ConvertGoldToScience)) {
                add(buildGoldToScienceBoard()).growX().padTop(ctx.p(10f)).row()
            }
        }
        root.add(centerWrap).grow().minSize(0f).padRight(gap)
        root.add(buildGoldenAgeBoard()).width(rightWidth).growY().top().pad(ctx.p(14f), 0f, ctx.p(14f), ctx.p(8f))
    }

    private fun buildSnapshot(tab: StatTab): StatSnapshot {
        val brings = ArrayList<BreakdownEntry>()
        val costs = ArrayList<BreakdownEntry>()
        val net: Int
        if (tab.stat != null) {
            val statMap = ctx.civ.stats.getStatMapForNextTurn()
            var total = 0f
            for ((source, stats) in statMap) {
                val raw = stats[tab.stat]
                total += raw
                val rounded = raw.roundToInt()
                if (rounded == 0) continue
                val cleanLabel = source.tr(hideIcons = true, hideStats = true)
                val entry = BreakdownEntry(
                    sourceKey = source,
                    label = cleanLabel,
                    amount = abs(rounded),
                    detail = detailForSource(source, tab),
                    onClick = navigationForSource(source),
                )
                if (rounded > 0) brings.add(entry) else costs.add(entry)
            }
            net = total.roundToInt()
        } else {
            val breakdown = ctx.civ.stats.getHappinessBreakdown()
            for ((source, raw) in breakdown) {
                val rounded = raw.roundToInt()
                if (rounded == 0) continue
                val cleanLabel = source.tr(hideIcons = true, hideStats = true)
                val entry = BreakdownEntry(
                    sourceKey = source,
                    label = cleanLabel,
                    amount = abs(rounded),
                    detail = detailForSource(source, tab),
                    onClick = navigationForSource(source),
                )
                if (rounded > 0) brings.add(entry) else costs.add(entry)
            }
            net = breakdown.values.sum().roundToInt()
        }
        brings.sortByDescending { it.amount }
        costs.sortByDescending { it.amount }
        return StatSnapshot(tab, brings, costs, net)
    }

    private fun detailForSource(source: String, tab: StatTab): String? = when (source) {
        "Trade" -> {
            val parts = ctx.civ.diplomacy.values.mapNotNull { dm ->
                val gpt = dm.goldPerTurn()
                if (gpt == 0) null else "${dm.otherCiv.civName.tr(hideIcons = true, hideStats = true)}: ${signedMinus(gpt)}"
            }
            parts.takeIf { it.isNotEmpty() }?.joinToString("\n")
        }
        "Luxury resources" -> {
            val luxNames = ctx.civ.getCivResourceSupply()
                .map { it.resource }
                .filter { it.resourceType == ResourceType.Luxury }
                .distinct()
                .map { it.name.tr(hideIcons = true, hideStats = true) }
            luxNames.takeIf { it.isNotEmpty() }?.joinToString(", ")
        }
        "Unit upkeep" -> {
            val count = ctx.civ.units.getCivUnitsSize()
            "[count] units".fillPlaceholders(count.toString()).tr()
        }
        "Natural Wonders" -> {
            val nw = ctx.civ.naturalWonders.map { it.tr(hideIcons = true, hideStats = true) }
            nw.takeIf { it.isNotEmpty() }?.joinToString(", ")
        }
        else -> null
    }

    private fun navigationForSource(source: String): (() -> Unit)? = when (source) {
        "Cities", "Population", "Number of cities", "Buildings", "Tile yields", "Specialists",
        "Occupied cities", "Puppeted cities", "City connections" -> {
            { ctx.openCategory(EmpireOverviewCategories.Cities, "") }
        }
        "Unit upkeep" -> {
            { ctx.openCategory(EmpireOverviewCategories.Units, "") }
        }
        "Trade" -> {
            { ctx.openCategory(EmpireOverviewCategories.Trades, "") }
        }
        "Luxury resources", "City-State Luxuries", "Traded Luxuries" -> {
            { ctx.openCategory(EmpireOverviewCategories.Resources, "") }
        }
        "Wonders", "Natural Wonders" -> {
            { ctx.openCategory(EmpireOverviewCategories.Wonders, "") }
        }
        "Policies" -> {
            val world = ctx.worldScreen
            if (world != null) {
                { ctx.overviewScreen.game.pushScreen { PolicyPickerScreen(ctx.civ, world.canChangeState) } }
            } else null
        }
        "Religion" -> {
            if (ctx.gameInfo.isReligionEnabled()) {
                { ctx.openCategory(EmpireOverviewCategories.Religion, "") }
            } else null
        }
        else -> null
    }

    private fun buildLeftRail(tabs: List<StatTab>, snapshots: Map<StatTab, StatSnapshot>): Table = Table().apply {
        top().center()
        val hoverWash = ImageGetter.getWhiteDotDrawable().tint(Color.valueOf("#ffffff14"))
        for ((index, tab) in tabs.withIndex()) {
            val snap = snapshots[tab]!!
            val active = tab == selectedTab
            val boneFace = keyFace(KeyTone.Bone)

            val valueText = if (tab == StatTab.Happiness && snap.net >= 0) "${snap.net}" else signedMinus(snap.net)
            val valueColor = when {
                snap.net < 0 -> if (active) Color.valueOf("#962d20") else HudStyle.bad
                active -> HudStyle.boneText
                else -> HudStyle.text
            }

            val valLabel = HudStyle.label(valueText, 21f, valueColor, medium = true, translate = false).apply {
                setAlignment(Align.center)
            }

            val tabTable = Table().apply {
                name = "empire-stat-${tab.key}"
                touchable = Touchable.enabled
                background = if (active) boneFace else null
                pad(ctx.p(12f), ctx.p(6f), ctx.p(12f), ctx.p(6f))
                add(Good(tab.icon, 42f)).size(ctx.p(42f)).center().padBottom(ctx.p(6f)).row()
                add(valLabel).center()
                hover(this, tab.label.tr(hideIcons = true, hideStats = true))

                if (!active) {
                    addListener(object : InputListener() {
                        override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                            background = hoverWash
                            valLabel.color = if (snap.net < 0) HudStyle.bad else Color.WHITE
                        }
                        override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                            background = null
                            valLabel.color = valueColor
                        }
                    })
                    onActivation(UncivSound.Paper) {
                        selectedTab = tab
                        rebuild()
                    }
                }
            }
            add(tabTable).growX().height(ctx.p(106f)).padBottom(if (index == tabs.lastIndex) 0f else ctx.p(14f)).row()
        }
    }

    private fun buildGoldToScienceBoard(): Board = Board(
        Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight
    ).apply {
        pad(ctx.p(14f), ctx.p(16f), ctx.p(14f), ctx.p(16f))
        val pct = (ctx.viewingPlayer.getGoldPercentConvertedToScience() * 100f).roundToInt()
        val header = Table().apply {
            add(HudStyle.label("Convert gold to science".tr(hideIcons = true), 15f, HudStyle.woodQuiet, medium = true, translate = false))
                .left().growX().minWidth(0f)
            add(HudStyle.label("$pct%", 16f, HudStyle.woodText, medium = true, translate = false))
                .right().padLeft(ctx.p(6f))
        }
        add(header).growX().padBottom(ctx.p(10f)).row()

        val canChange = ctx.worldScreen?.canChangeState ?: false
        val slider = RailControls.slider(
            value = pct.toFloat(),
            min = 0f,
            max = 100f,
            step = 10f,
            marks = 11,
        ) { newVal ->
            if (!canChange) return@slider
            ctx.viewingPlayer.trySetGoldPercentConvertedToScience(newVal / 100f)
            ctx.viewingPlayer.tryUpdateAllCityStats()
            ctx.civ.updateStatsForNextTurn()
            ctx.worldScreen.shouldUpdate = true
            rebuild()
            ctx.rebuildHeader()
        }
        slider.isDisabled = !canChange
        if (!canChange) hover(slider, GUI.getChangeStateProblem() ?: GUI.notYourTurn)
        add(slider).growX().height(ctx.p(30f))
    }

    private fun buildCenterColumn(snap: StatSnapshot): Table = Table().apply {
        top()
        val scales = scalesActor ?: StatsScalesActor(ctx.pictures).also { scalesActor = it }
        scales.setData(snap.brings, snap.costs)

        add(scales).grow().minHeight(ctx.p(280f)).maxHeight(ctx.p(448f)).padBottom(ctx.p(8f)).row()

        val emptyCostText = when (snap.tab) {
            StatTab.Science -> "Nothing costs science"
            StatTab.Culture -> "Nothing costs culture"
            StatTab.Faith -> "Nothing costs faith"
            else -> "Nothing"
        }

        val bottomRow = Table().apply {
            top()
            add(buildBreakdownList("Comes in", snap.brings, positive = true, emptyText = "Nothing"))
                .grow().uniformX().minWidth(0f).padRight(ctx.p(12f))
            add(buildNetSummary(snap))
                .width(ctx.p(236f)).top().padTop(ctx.p(8f)).padRight(ctx.p(12f))
            add(buildBreakdownList("Goes out", snap.costs, positive = false, emptyText = emptyCostText))
                .grow().uniformX().minWidth(0f)
        }
        add(bottomRow).growX().height(ctx.p(274f)).minHeight(ctx.p(190f))
    }

    private fun buildBreakdownList(
        heading: String,
        entries: List<BreakdownEntry>,
        positive: Boolean,
        emptyText: String,
    ): Table = Table().apply {
        top().left()
        add(HudStyle.label(heading.tr().uppercase(), 14.5f, HudStyle.woodQuiet, medium = true, translate = false))
            .left().padBottom(ctx.p(6f)).row()
        add(ImageGetter.getDot(Color.valueOf("#8f816388"))).growX().height(ctx.p(1.5f)).padBottom(ctx.p(6f)).row()

        if (entries.isEmpty()) {
            add(HudStyle.label(emptyText.tr(), 16f, HudStyle.quiet, translate = false))
                .left().padTop(ctx.p(6f)).row()
            return@apply
        }

        val rows = Table().apply { top().left() }
        val valueColor = if (positive) Color.valueOf("#f4ecd8") else HudStyle.bad
        for (entry in entries) {
            val signedText = if (positive) "+${entry.amount}" else "−${entry.amount}"
            val nameLabel = HudStyle.label(entry.label, 18f, HudStyle.text, translate = false).apply {
                setEllipsis(true)
            }
            val valLabel = HudStyle.label(signedText, 19.5f, valueColor, medium = true, translate = false)

            val rowTable = Table().apply {
                add(nameLabel).left().growX().minWidth(0f).padRight(ctx.p(10f))
                add(valLabel).right()
                val click = entry.onClick
                if (click != null) {
                    touchable = Touchable.enabled
                    addListener(object : InputListener() {
                        override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                            nameLabel.color = Color.WHITE
                        }
                        override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                            nameLabel.color = HudStyle.text
                        }
                    })
                    onActivation(UncivSound.Paper) { click() }
                }
            }
            if (!entry.detail.isNullOrBlank()) {
                rowTable.touchable = Touchable.enabled
                hoverCard(rowTable) {
                    HoverCard(entry.label, signedText).words(entry.detail)
                }
            } else {
                hoverIfCut(nameLabel)
            }
            rows.add(rowTable).growX().minWidth(0f).height(ctx.p(34f)).row()
        }
        val scroll = Scroll(rows).apply { setFadeScrollBars(true) }
        add(scroll).grow().minSize(0f)
    }

    private fun buildNetSummary(snap: StatSnapshot): Table = Table().apply {
        top()
        val netText = if (snap.tab == StatTab.Happiness && snap.net >= 0) "${snap.net}" else signedMinus(snap.net)
        val netColor = if (snap.net < 0) HudStyle.bad else Color.valueOf("#f4ecd8")

        val hero = Table().apply {
            add(Good(snap.tab.icon, 44f)).size(ctx.p(44f)).padRight(ctx.p(12f))
            add(HudStyle.label(netText, 48f, netColor, medium = true, translate = false))
        }
        add(hero).center().row()

        val subtitle = when {
            snap.tab == StatTab.Happiness && snap.net < 0 -> "unhappy".tr()
            snap.tab == StatTab.Happiness -> "more than you need".tr()
            else -> "each turn".tr()
        }
        add(HudStyle.label(subtitle, 17.5f, HudStyle.text, translate = false))
            .center().padTop(ctx.p(6f)).row()

        val extraLine: String? = when (snap.tab) {
            StatTab.Gold -> "[amount] in the treasury".fillPlaceholders(ctx.civ.gold.toString()).tr()
            StatTab.Science -> ctx.civ.tech.currentTechnologyName()?.let { tech ->
                "goes into [tech]".fillPlaceholders(tech.tr(hideIcons = true, hideStats = true)).tr()
            }
            StatTab.Culture -> "[have] of [need] for the next policy".fillPlaceholders(
                ctx.civ.policies.storedCulture.toString(),
                ctx.civ.policies.getCultureNeededForNextPolicy().toString(),
            ).tr()
            StatTab.Faith -> "[amount] saved".fillPlaceholders(ctx.civ.religionManager.storedFaith.toString()).tr()
            StatTab.Happiness -> null
        }
        if (extraLine != null) {
            val extraLabel = HudStyle.label(extraLine, 15.5f, HudStyle.quiet, translate = false).apply {
                setAlignment(Align.center)
                wrap = true
            }
            val clickExtra: (() -> Unit)? = when (snap.tab) {
                StatTab.Science -> {
                    { ctx.overviewScreen.game.pushScreen { TechPickerScreen(ctx.civ) } }
                }
                StatTab.Culture -> ctx.worldScreen?.let { world ->
                    { ctx.overviewScreen.game.pushScreen { PolicyPickerScreen(ctx.civ, world.canChangeState) } }
                }
                else -> null
            }
            if (clickExtra != null) {
                extraLabel.touchable = Touchable.enabled
                extraLabel.onActivation(UncivSound.Paper) { clickExtra() }
            }
            add(extraLabel).growX().minWidth(0f).center().padTop(ctx.p(8f)).row()
        }
    }

    private fun buildGoldenAgeBoard(): Board = Board(
        Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight
    ).apply {
        top()
        pad(ctx.p(22f), ctx.p(20f), ctx.p(18f), ctx.p(20f))

        val ga = ctx.civ.goldenAges
        val isGa = ga.isGoldenAge()
        val have = ga.storedHappiness
        val need = ga.happinessRequiredForNextGoldenAge().coerceAtLeast(1)
        val happiness = ctx.civ.getHappiness()
        val gaLength = ga.calculateGoldenAgeLength(10).coerceAtLeast(1)

        val heading = if (isGa) "Golden age" else "Next golden age"
        add(HudStyle.label(heading.tr().uppercase(), 14.5f, HudStyle.woodQuiet, medium = true, translate = false))
            .center().padBottom(ctx.p(14f)).row()

        val progress = if (isGa) {
            (ga.turnsLeftForCurrentGoldenAge.toFloat() / gaLength).coerceIn(0f, 1f)
        } else {
            (have.toFloat() / need).coerceIn(0f, 1f)
        }
        val sunDrawable = InterfaceArt.icon("goods/sun") ?: ImageGetter.getDrawable("StatIcons/Happiness")
        val ring = Ring(null, sunDrawable, size = 176f, part = progress, tone = Ring.Tone.Gold)
        add(ring).size(ctx.p(176f)).center().padBottom(ctx.p(16f)).row()

        val mainText: String
        val subText: String
        val subColor: Color
        when {
            isGa -> {
                val left = ga.turnsLeftForCurrentGoldenAge
                mainText = if (left == 1) "1 turn left".tr() else "[turns] turns left".fillPlaceholders(left.toString()).tr()
                subText = "Active now".tr()
                subColor = HudStyle.gold
            }
            happiness > 0 -> {
                val remaining = (need - have).coerceAtLeast(0)
                val turns = ceil(remaining.toDouble() / happiness).toInt().coerceAtLeast(1)
                mainText = if (turns == 1) "1 turn".tr() else "[turns] turns".fillPlaceholders(turns.toString()).tr()
                subText = "if you stay as happy".tr()
                subColor = HudStyle.woodQuiet
            }
            else -> {
                mainText = "Paused".tr()
                subText = if (happiness < 0) "unhappy".tr() else "no spare happiness".tr()
                subColor = if (happiness < 0) HudStyle.bad else HudStyle.woodQuiet
            }
        }

        add(HudStyle.label(mainText, 30f, HudStyle.woodText, medium = true, translate = false)).center().row()
        add(HudStyle.label(subText, 15.5f, subColor, translate = false)).center().padTop(ctx.p(3f)).row()

        if (!isGa) {
            add(
                HudStyle.label(
                    "[have] of [need] saved".fillPlaceholders(have.toString(), need.toString()).tr(),
                    17f,
                    HudStyle.woodText,
                    translate = false,
                )
            ).center().padTop(ctx.p(20f)).row()

            val rateColor = when {
                happiness > 0 -> HudStyle.happiness
                happiness < 0 -> HudStyle.bad
                else -> HudStyle.woodQuiet
            }
            add(
                HudStyle.label(
                    "[amount] each turn".fillPlaceholders(signedMinus(happiness)).tr(),
                    17f,
                    rateColor,
                    medium = true,
                    translate = false,
                )
            ).center().padTop(ctx.p(3f)).row()
        }

        add(ImageGetter.getDot(Color.valueOf("#8f816377"))).growX().height(ctx.p(1.5f))
            .pad(ctx.p(18f), 0f, ctx.p(14f), 0f).row()

        add(
            HudStyle.label(
                "It lasts [turns] turns".fillPlaceholders(gaLength.toString()).tr(),
                15f,
                HudStyle.woodQuiet,
                translate = false,
            )
        ).center().row()

        val effectLabel = HudStyle.label(
            "20% more production, and 1 more gold from land that brings gold".tr(),
            15.5f,
            HudStyle.woodText,
            translate = false,
        ).apply {
            setAlignment(Align.center)
            wrap = true
        }
        add(effectLabel).growX().minWidth(0f).center().padTop(ctx.p(6f)).row()

        add().growY().row()

        // Bottom empire summary preserving Score breakdown, Next policy, and Unhappiness conditional effects
        add(ImageGetter.getDot(Color.valueOf("#8f816377"))).growX().height(ctx.p(1.5f))
            .pad(ctx.p(12f), 0f, ctx.p(10f), 0f).row()

        val scoreBreakdown = ctx.viewingPlayer.calculateScoreBreakdown()
        val totalScore = scoreBreakdown.values.sum().roundToInt()
        val scoreRow = Table().apply {
            touchable = Touchable.enabled
            add(HudStyle.label("Score".tr(hideIcons = true), 15.5f, HudStyle.woodQuiet, translate = false)).left().growX()
            add(HudStyle.label(totalScore.toString(), 16.5f, HudStyle.woodText, medium = true, translate = false)).right()
        }
        hoverCard(scoreRow, HoverSide.Left) {
            val card = HoverCard("Score".tr(hideIcons = true), totalScore.toString())
            for ((k, v) in scoreBreakdown) {
                val r = v.roundToInt()
                if (r != 0) card.fact(null, k.tr(hideIcons = true, hideStats = true), r.toString())
            }
            card
        }
        add(scoreRow).growX().padBottom(ctx.p(6f)).row()

        val storedCulture = ctx.civ.policies.storedCulture
        val neededCulture = ctx.civ.policies.getCultureNeededForNextPolicy()
        val culturePerTurn = ctx.civ.stats.statsForNextTurn.culture.roundToInt()
        val policyValue = when {
            ctx.civ.policies.canAdoptPolicy() -> "Ready".tr()
            culturePerTurn > 0 -> {
                val turns = ceil((neededCulture - storedCulture).coerceAtLeast(1).toDouble() / culturePerTurn).toInt()
                if (turns == 1) "1 turn".tr() else "[turns] turns".fillPlaceholders(turns.toString()).tr()
            }
            else -> "—"
        }
        val policyRow = Table().apply {
            touchable = Touchable.enabled
            add(HudStyle.label("Next policy".tr(hideIcons = true), 15.5f, HudStyle.woodQuiet, translate = false)).left().growX()
            add(HudStyle.label(policyValue, 16.5f, HudStyle.culture, medium = true, translate = false)).right()
            val world = ctx.worldScreen
            if (world != null) {
                onActivation(UncivSound.Paper) {
                    ctx.overviewScreen.game.pushScreen { PolicyPickerScreen(ctx.civ, world.canChangeState) }
                }
            }
        }
        hoverCard(policyRow, HoverSide.Left) {
            HoverCard("Next policy".tr(hideIcons = true), policyValue)
                .words("[have] of [need] culture".fillPlaceholders(storedCulture.toString(), neededCulture.toString()).tr())
        }
        add(policyRow).growX().row()

        val unhappinessUniques = sequenceOf(
            UniqueType.ConditionalWhenAboveAmountStatResource,
            UniqueType.ConditionalWhenBetweenStatResource,
            UniqueType.ConditionalWhenBelowAmountStatResource,
        ).flatMap { conditionalType ->
            ctx.viewingPlayer.getMatchingUniques(conditionalType)
                .filter { it.params.last() == "Happiness" }
                .sortedBy { it.type }
        }.filterNot { it.isHiddenToUsers() }.toList()

        if (unhappinessUniques.isNotEmpty()) {
            val unhappyRow = Table().apply {
                touchable = Touchable.enabled
                add(HudStyle.label("Unhappiness effects".tr(), 14.5f, if (happiness < 0) HudStyle.bad else HudStyle.woodQuiet, translate = false))
                    .left().growX()
                add(HudStyle.label("${unhappinessUniques.size}", 14.5f, if (happiness < 0) HudStyle.bad else HudStyle.woodQuiet, medium = true, translate = false))
                    .right()
            }
            hoverCard(unhappyRow, HoverSide.Left) {
                val card = HoverCard("Unhappiness effects".tr())
                for (u in unhappinessUniques) card.words(u.text.tr(hideIcons = true, hideStats = true), isBad = happiness < 0)
                card
            }
            add(unhappyRow).growX().padTop(ctx.p(6f)).row()
        }
    }

    /**
     * Tactile brass balance scales showing brass weights on the left pan ("Comes in")
     * and iron weights on the right pan ("Goes out"). Smoothly tilts to the heavier side
     * and scales proportionally so zero parts clip on narrower viewports.
     */
    private class StatsScalesActor(pictures: Pictures) : WidgetGroup() {
        private companion object {
            const val DESIGN_W = 930f
            const val DESIGN_H = 448f
            const val CX = 465f
            const val PIVOT_Y = 386f
        }

        private val standTex: Texture? = pictures["diplomacy/scales-stand.png"]
        private val beamTex: Texture? = pictures["diplomacy/scales-beam.png"]
        private val panTex: Texture? = pictures["diplomacy/scales-pan.png"]
        private val brassTex: Texture? = pictures["empire/weight-brass.png"]
        private val ironTex: Texture? = pictures["empire/weight-iron.png"]

        private val standImg = standTex?.let { Image(TextureRegionDrawable(TextureRegion(it)), Scaling.stretch).apply { touchable = Touchable.disabled } }
        private val beamImg = beamTex?.let { Image(TextureRegionDrawable(TextureRegion(it)), Scaling.stretch).apply { touchable = Touchable.disabled } }
        private val leftPanGroup = Group().apply { isTransform = false }
        private val rightPanGroup = Group().apply { isTransform = false }
        private val leftPanImg = panTex?.let { Image(TextureRegionDrawable(TextureRegion(it)), Scaling.stretch).apply { touchable = Touchable.disabled } }
        private val rightPanImg = panTex?.let { Image(TextureRegionDrawable(TextureRegion(it)), Scaling.stretch).apply { touchable = Touchable.disabled } }
        private val leftWeights = Group().apply { isTransform = false }
        private val rightWeights = Group().apply { isTransform = false }

        private var bringsData: List<BreakdownEntry> = emptyList()
        private var costsData: List<BreakdownEntry> = emptyList()
        private var targetLean: Float = 0f
        private var currentLean: Float = 0f
        private var initializedLean = false
        private var lastScale = 1f
        private var originOffsetX = 0f
        private var originOffsetY = 0f

        init {
            isTransform = false
            touchable = Touchable.childrenOnly
            standImg?.let { addActor(it) }
            leftPanImg?.let { leftPanGroup.addActor(it) }
            leftPanGroup.addActor(leftWeights)
            addActor(leftPanGroup)
            rightPanImg?.let { rightPanGroup.addActor(it) }
            rightPanGroup.addActor(rightWeights)
            addActor(rightPanGroup)
            beamImg?.let { addActor(it) }
        }

        override fun getPrefWidth() = HudStyle.points(DESIGN_W)
        override fun getPrefHeight() = HudStyle.points(DESIGN_H)
        override fun getMinWidth() = HudStyle.points(480f)
        override fun getMinHeight() = HudStyle.points(260f)

        fun setData(brings: List<BreakdownEntry>, costs: List<BreakdownEntry>) {
            bringsData = brings
            costsData = costs
            val a = brings.sumOf { it.amount }
            val b = costs.sumOf { it.amount }
            targetLean = if (a + b == 0) 0f else ((b - a).toFloat() / max(1, a + b) * 7f).coerceIn(-7f, 7f)
            if (!initializedLean) {
                currentLean = targetLean
                initializedLean = true
            }
            rebuildWeights()
            applyGeometry()
        }

        override fun layout() {
            val pw = HudStyle.points(DESIGN_W)
            val ph = HudStyle.points(DESIGN_H)
            val s = min(1f, min(width / pw.coerceAtLeast(1f), height / ph.coerceAtLeast(1f))).coerceAtLeast(0.45f)
            val scaleChanged = abs(s - lastScale) > 0.005f
            lastScale = s
            originOffsetX = (width - pw * s) / 2f
            originOffsetY = (height - ph * s) / 2f
            if (scaleChanged) rebuildWeights()
            applyGeometry()
        }

        override fun act(delta: Float) {
            super.act(delta)
            if (abs(targetLean - currentLean) > 0.01f) {
                currentLean += (targetLean - currentLean) * (delta * 7f).coerceAtMost(1f)
                applyGeometry()
            }
        }

        private fun u(pts: Float) = HudStyle.points(pts) * lastScale

        private fun applyGeometry() {
            val ox = originOffsetX
            val oy = originOffsetY
            val cx = ox + u(CX)
            val py = oy + u(PIVOT_Y)

            // Stand (226 x 436pt, exact 260:500 aspect) sits cleanly inside DESIGN_H
            standImg?.setBounds(cx - u(113f), py - u(380f), u(226f), u(436f))

            // Beam (680 x 190pt) pivots at (340, 150) in Y-up
            beamImg?.apply {
                setSize(u(680f), u(190f))
                setOrigin(u(340f), u(150f))
                setPosition(cx - u(340f), py - u(150f))
                rotation = -currentLean
            }

            val panW = u(330f)
            val panH = u(320f)
            leftPanGroup.setSize(panW, panH)
            leftPanImg?.setBounds(0f, 0f, panW, panH)
            leftWeights.setBounds(0f, 0f, panW, panH)

            rightPanGroup.setSize(panW, panH)
            rightPanImg?.setBounds(0f, 0f, panW, panH)
            rightWeights.setBounds(0f, 0f, panW, panH)

            val rad = currentLean * MathUtils.degreesToRadians
            val dx = u(300f * cos(rad))
            val dy = u(300f * sin(rad))
            leftPanGroup.setPosition(cx - u(165f) - dx, py - u(306f) + dy)
            rightPanGroup.setPosition(cx - u(165f) + dx, py - u(306f) - dy)
        }

        private fun rebuildWeights() {
            populatePan(leftWeights, bringsData, isBrass = true)
            populatePan(rightWeights, costsData, isBrass = false)
        }

        private fun populatePan(container: Group, entries: List<BreakdownEntry>, isBrass: Boolean) {
            container.clearChildren()
            if (entries.isEmpty()) return

            // Show up to 6 clearest weights on the pan; aggregate any tiny tail into one "Other" weight
            val displayed: List<BreakdownEntry> = if (entries.size <= 6) entries else {
                val tail = entries.drop(5)
                val otherDetail = tail.joinToString("\n") { "${it.label}: ${if (isBrass) "+" else "−"}${it.amount}" }
                entries.take(5) + BreakdownEntry(
                    sourceKey = "Other",
                    label = "Other".tr(),
                    amount = tail.sumOf { it.amount },
                    detail = otherDetail,
                )
            }

            val rawWidths = displayed.map { 128f * cbrt(it.amount.coerceAtLeast(1).toDouble() / 9.0).toFloat() }
            val sumRaw = rawWidths.sum().coerceAtLeast(1f)
            val maxRaw = rawWidths.maxOrNull() ?: 1f
            val k = min(1f, min(262f / sumRaw, 148f / maxRaw))
            val scaledWidths = rawWidths.map { (it * k).coerceAtLeast(36f) }
            val totalW = scaledWidths.sum()
            val finalFit = if (totalW > 266f) 266f / totalW else 1f
            val finalWidths = scaledWidths.map { it * finalFit }

            val tex = if (isBrass) brassTex else ironTex
            val textColor = if (isBrass) Color.valueOf("#fff3d2") else Color.valueOf("#e9edf0")
            val shadowColor = if (isBrass) Color.valueOf("#1c1003") else Color.valueOf("#000000")

            var cursorX = 165f - finalWidths.sum() / 2f
            for ((index, entry) in displayed.withIndex()) {
                val wPts = finalWidths[index]
                val hPts = wPts * (150f / 130f)
                val bottomPts = (22f - 26f * (wPts / 130f) + 10f * (index % 2)).coerceAtLeast(12f)
                val xPts = cursorX
                cursorX += wPts

                val weightGroup = Group().apply {
                    isTransform = false
                    setBounds(u(xPts), u(bottomPts), u(wPts), u(hPts))
                    touchable = Touchable.enabled
                }

                val baseImgColor = Color(0.93f, 0.93f, 0.93f, 1f)
                val weightImg = if (tex != null) {
                    Image(TextureRegionDrawable(TextureRegion(tex)), Scaling.stretch).apply {
                        touchable = Touchable.disabled
                        color = baseImgColor
                        setBounds(0f, 0f, weightGroup.width, weightGroup.height)
                    }
                } else {
                    Image(ImageGetter.getCircleDrawable()).apply {
                        touchable = Touchable.disabled
                        color = if (isBrass) Color.valueOf("#9e7d3c") else Color.valueOf("#3a424a")
                        setBounds(0f, 0f, weightGroup.width, weightGroup.height)
                    }
                }
                weightGroup.addActor(weightImg)

                val numText = entry.amount.toString()
                val digitFit = when {
                    numText.length >= 4 -> 0.56f
                    numText.length == 3 -> 0.72f
                    numText.length == 2 -> 0.88f
                    else -> 1f
                }
                val fontPts = max(14f, wPts * 0.29f * digitFit) * lastScale
                val shadow = Label(numText, Label.LabelStyle(HudStyle.font(medium = true), shadowColor)).apply {
                    touchable = Touchable.disabled
                    setFontScale(HudStyle.textSize(fontPts) / Fonts.ORIGINAL_FONT_SIZE)
                    setAlignment(Align.center)
                }
                val front = Label(numText, Label.LabelStyle(HudStyle.font(medium = true), textColor)).apply {
                    touchable = Touchable.disabled
                    setFontScale(HudStyle.textSize(fontPts) / Fonts.ORIGINAL_FONT_SIZE)
                    setAlignment(Align.center)
                }
                val labelY = weightGroup.height * 0.14f
                val labelH = weightGroup.height * 0.34f
                shadow.setBounds(0f, labelY - HudStyle.points(1.2f), weightGroup.width, labelH)
                front.setBounds(0f, labelY, weightGroup.width, labelH)
                weightGroup.addActor(shadow)
                weightGroup.addActor(front)

                val signedText = if (isBrass) "+${entry.amount}" else "−${entry.amount}"
                hoverCard(weightGroup) {
                    val card = HoverCard(entry.label, signedText)
                    if (!entry.detail.isNullOrBlank()) card.words(entry.detail)
                    card
                }
                val click = entry.onClick
                if (click != null) {
                    weightGroup.onActivation(UncivSound.Paper) { click() }
                }
                if (tex != null) {
                    weightGroup.addListener(object : InputListener() {
                        override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                            weightImg.color = Color.WHITE
                        }
                        override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                            weightImg.color = baseImgColor
                        }
                    })
                }
                container.addActor(weightGroup)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 2. POLITICS
// ─────────────────────────────────────────────────────────────────────────────

internal class PoliticsEmpirePage(private val ctx: EmpirePageContext) : EmpirePage {
    override val title = "Politics"
    override val desk = Material.BrownLeather

    private enum class WireKind(val label: String, val colorHex: String, val priority: Int) {
        War("At war", "#cf5b47", 3),
        Denounced("Denounced", "#d69b49", 2),
        Friend("Friends", "#7eb35d", 1),
    }

    private data class WireEdge(
        val a: Civilization,
        val b: Civilization,
        val kind: WireKind,
    )

    private data class RelationRow(
        val other: Civilization,
        val badgeText: String,
        val badgeColor: Color,
        val detail: String,
        val sortOrder: Int,
    )

    private val root = Table()
    private val rightHolder = Table()
    private var selectedCiv: Civilization = ctx.civ
    private var ringFilter: Int = 0 // 0 = All (when <=12) or Empires (when >12), 1 = City-states, 2 = All
    private var filterInitialized = false
    private var pinnedWireFilter: WireKind? = null
    private var hoverWireFilter: WireKind? = null
    private var hoveredCiv: Civilization? = null
    private var arena: PoliticsArena? = null

    override fun build(): Actor {
        initDefaultSelection()
        rebuild()
        return root
    }

    override fun select(selection: String) {
        val target = visibleKnownAll().firstOrNull {
            it.civName.equals(selection, ignoreCase = true) || it.civID.equals(selection, ignoreCase = true)
        } ?: return
        selectedCiv = target
        arena?.updateHighlight(hoveredCiv, selectedCiv, hoverWireFilter ?: pinnedWireFilter)
        rebuildRightBoard()
    }

    override fun refresh() {
        val visible = visibleKnownAll()
        if (selectedCiv !in visible) initDefaultSelection()
        rebuild()
    }

    private fun knownMajorCivs(): List<Civilization> =
        ctx.civ.diplomacyFunctions.getKnownCivsSorted(includeCityStates = false, includeDefeated = false)
            .filter { !it.isBarbarian && !it.isSpectator && !it.isDefeated() }
            .toList()

    private fun knownCityStates(): List<Civilization> =
        ctx.civ.diplomacyFunctions.getKnownCivsSorted(includeCityStates = true, includeDefeated = false)
            .filter { it.isCityState && !it.isDefeated() }
            .toList()

    private fun visibleKnownAll(): List<Civilization> = buildList {
        if (!ctx.civ.isSpectator && !ctx.civ.isDefeated()) add(ctx.civ)
        addAll(knownMajorCivs())
        addAll(knownCityStates())
    }

    private fun initDefaultSelection() {
        selectedCiv = if (!ctx.civ.isSpectator && !ctx.civ.isDefeated()) ctx.civ
        else knownMajorCivs().firstOrNull() ?: knownCityStates().firstOrNull() ?: ctx.civ
    }

    private fun rebuild() {
        root.clearChildren()
        val majors = knownMajorCivs()
        val cityStates = knownCityStates()
        val others = majors + cityStates

        if (others.isEmpty()) {
            val emptyBox = Table().apply {
                add(HudStyle.label("You have not met any other empires yet.".tr(), 24f, HudStyle.woodText, medium = true, translate = false))
                    .center().padBottom(ctx.p(10f)).row()
                add(HudStyle.label("Empires and city-states appear here once your units have seen them.".tr(), 17f, HudStyle.quiet, translate = false))
                    .center()
            }
            root.add(emptyBox).grow().center()
            return
        }

        val totalKnown = (if (ctx.civ.isSpectator) 0 else 1) + others.size
        val needsFilter = totalKnown > 12 && majors.isNotEmpty() && cityStates.isNotEmpty()
        if (!filterInitialized) {
            filterInitialized = true
            ringFilter = if (needsFilter) 1 else 0 // 0=All, 1=Empires, 2=City-states
        }
        if (!needsFilter) ringFilter = 0

        val ringCivs = buildList {
            if (!ctx.civ.isSpectator && !ctx.civ.isDefeated()) add(ctx.civ)
            when (ringFilter) {
                1 -> addAll(majors)
                2 -> addAll(cityStates)
                else -> {
                    addAll(majors)
                    addAll(cityStates)
                }
            }
        }

        val edges = computeWires(ringCivs)
        val arenaWidget = PoliticsArena(
            ringCivs = ringCivs,
            edges = edges,
            playerCiv = ctx.civ,
            onHoverCiv = { hovered ->
                hoveredCiv = hovered
                arena?.updateHighlight(hoveredCiv, selectedCiv, hoverWireFilter ?: pinnedWireFilter)
            },
            onSelectCiv = { picked ->
                selectedCiv = picked
                arena?.updateHighlight(hoveredCiv, selectedCiv, hoverWireFilter ?: pinnedWireFilter)
                rebuildRightBoard()
            },
        )
        arena = arenaWidget
        arenaWidget.updateHighlight(hoveredCiv, selectedCiv, hoverWireFilter ?: pinnedWireFilter)

        val leftStack = Stack().apply {
            add(arenaWidget)
            add(buildLegendAndFilterOverlay(needsFilter))
        }

        val rightWidth = ctx.p(if (ctx.overviewScreen.stage.width < ctx.p(1360f)) 360f else 438f)
        rebuildRightBoard()

        root.add(leftStack).grow().minSize(0f).padRight(ctx.p(14f))
        root.add(rightHolder).width(rightWidth).minHeight(ctx.p(360f)).maxHeight(ctx.p(700f)).top().pad(ctx.p(18f), 0f, ctx.p(18f), ctx.p(10f))
    }

    private fun buildLegendAndFilterOverlay(showRingFilter: Boolean): Table = Table().apply {
        top().left()
        touchable = Touchable.childrenOnly

        val legendCol = Table().apply {
            top().left()
            for (kind in WireKind.entries) {
                val barColor = Color.valueOf(kind.colorHex)
                val bar = Image(ImageGetter.getWhiteDotDrawable()).apply { color = barColor }
                val label = HudStyle.label(kind.label.tr(), 16.5f, HudStyle.text, medium = (pinnedWireFilter == kind), translate = false)

                val row = Table().apply {
                    touchable = Touchable.enabled
                    pad(ctx.p(4f), ctx.p(6f), ctx.p(4f), ctx.p(10f))
                    add(bar).size(ctx.p(42f), ctx.p(6f)).padRight(ctx.p(11f))
                    add(label).left()
                    addListener(object : InputListener() {
                        override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                            hoverWireFilter = kind
                            label.color = Color.WHITE
                            arena?.updateHighlight(hoveredCiv, selectedCiv, hoverWireFilter ?: pinnedWireFilter)
                        }
                        override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                            if (hoverWireFilter == kind) hoverWireFilter = null
                            label.color = if (pinnedWireFilter == kind) Color.WHITE else HudStyle.text
                            arena?.updateHighlight(hoveredCiv, selectedCiv, hoverWireFilter ?: pinnedWireFilter)
                        }
                    })
                    onActivation(UncivSound.Paper) {
                        pinnedWireFilter = if (pinnedWireFilter == kind) null else kind
                        rebuild()
                    }
                }
                if (pinnedWireFilter == kind) {
                    row.background = keyFace(KeyTone.Dark)
                    label.color = Color.WHITE
                }
                add(row).left().padBottom(ctx.p(6f)).row()
            }
        }

        add(legendCol).top().left().pad(ctx.p(6f), ctx.p(6f), 0f, 0f)
        add().growX()
        if (showRingFilter) {
            val keys = Keys(listOf("All", "Empires", "City-states"), ringFilter) { idx ->
                if (ringFilter != idx) {
                    ringFilter = idx
                    rebuild()
                }
            }
            add(keys).top().right().pad(ctx.p(6f), 0f, 0f, ctx.p(6f))
        }
    }

    /** Fog-of-war safe: only inspects pairs (a, b) where viewer knows both AND a knows b. */
    private fun computeWires(ringCivs: List<Civilization>): List<WireEdge> {
        val out = ArrayList<WireEdge>()
        for (i in ringCivs.indices) {
            val a = ringCivs[i]
            if (a != ctx.civ && !ctx.civ.knows(a)) continue
            for (j in i + 1 until ringCivs.size) {
                val b = ringCivs[j]
                if (b != ctx.civ && !ctx.civ.knows(b)) continue
                if (!a.knows(b)) continue
                val kind = wireKindBetween(a, b) ?: continue
                out.add(WireEdge(a, b, kind))
            }
        }
        out.sortBy { it.kind.priority }
        return out
    }

    private fun wireKindBetween(a: Civilization, b: Civilization): WireKind? {
        if (a.isAtWarWith(b)) return WireKind.War
        val dmAB = a.getDiplomacyManager(b) ?: return null
        val dmBA = b.getDiplomacyManager(a) ?: return null
        if (dmAB.hasFlag(DiplomacyFlags.Denunciation) || dmBA.hasFlag(DiplomacyFlags.Denunciation)) {
            return WireKind.Denounced
        }
        if ((a.isCityState && a.allyCiv == b) || (b.isCityState && b.allyCiv == a)) {
            return WireKind.Friend
        }
        if (dmAB.diplomaticStatus == DiplomaticStatus.DefensivePact ||
            dmAB.hasFlag(DiplomacyFlags.DeclarationOfFriendship) ||
            dmBA.hasFlag(DiplomacyFlags.DeclarationOfFriendship)
        ) {
            return WireKind.Friend
        }
        return null
    }

    private fun rebuildRightBoard() {
        rightHolder.clearChildren()
        val sel = selectedCiv
        val board = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
            top().left()
            pad(ctx.p(22f), ctx.p(24f), ctx.p(20f), ctx.p(24f))
        }

        // Header: medallion + name + leader/city-state type + era/score/attitude
        val header = Table().apply {
            left()
            add(whoBadge(sel, 76f)).size(ctx.p(76f)).padRight(ctx.p(16f))
            val info = Table().apply {
                left()
                val titleText = sel.civName.tr(hideIcons = true, hideStats = true)
                add(HudStyle.label(titleText, 25f, HudStyle.woodText, medium = true, translate = false).apply {
                    setEllipsis(true)
                }).left().growX().minWidth(0f).row()

                val subtitle = if (sel.isCityState) {
                    "[type] city-state".fillPlaceholders(sel.cityStateType.name.tr(hideIcons = true)).tr()
                } else {
                    sel.nation.leaderName.tr(hideIcons = true, hideStats = true)
                }
                add(HudStyle.label(subtitle, 16f, HudStyle.woodQuiet, translate = false).apply {
                    setEllipsis(true)
                }).left().growX().minWidth(0f).padTop(ctx.p(2f)).row()

                val metaParts = ArrayList<String>()
                if (sel.isMajorCiv) {
                    metaParts.add(sel.tech.era.name.tr(hideIcons = true))
                    metaParts.add("${"Score".tr(hideIcons = true)}: ${sel.calculateTotalScore().roundToInt()}")
                }
                val attitude = if (sel != ctx.civ && ctx.civ.knows(sel)) attitudeSummaryTowardUs(sel) else null
                val metaLine = Table().apply {
                    left()
                    if (attitude != null) {
                        add(HudStyle.label(attitude.first, 14.5f, attitude.second, medium = true, translate = false))
                            .padRight(ctx.p(8f))
                    }
                    if (metaParts.isNotEmpty()) {
                        add(HudStyle.label(metaParts.joinToString(" · "), 14.5f, HudStyle.woodQuiet, translate = false).apply {
                            setEllipsis(true)
                        }).left().growX().minWidth(0f)
                    }
                }
                add(metaLine).left().growX().minWidth(0f).padTop(ctx.p(4f))
            }
            add(info).left().growX().minWidth(0f)
        }
        board.add(header).growX().padBottom(ctx.p(14f)).row()
        board.add(ImageGetter.getDot(Color.valueOf("#8f816377"))).growX().height(ctx.p(1.5f)).padBottom(ctx.p(10f)).row()

        // Scrollable relations + peace + fog-of-war-safe policies & wonders
        val scrollBody = Table().apply { top().left() }

        val knownPeers = visibleKnownAll().filter { other ->
            other != sel && sel.knows(other) && (other == ctx.civ || ctx.civ.knows(other))
        }
        val activeRows = ArrayList<RelationRow>()
        val calmPeers = ArrayList<Civilization>()
        for (other in knownPeers) {
            val row = buildRelationRow(sel, other)
            if (row != null) activeRows.add(row) else calmPeers.add(other)
        }
        activeRows.sortWith(compareBy<RelationRow> { it.sortOrder }.thenBy { it.other.civName })

        if (activeRows.isEmpty()) {
            val calmMsg = if (knownPeers.isEmpty()) "No known diplomatic ties" else "At peace with everyone they know"
            scrollBody.add(HudStyle.label(calmMsg.tr(), 16f, HudStyle.woodQuiet, translate = false))
                .left().pad(ctx.p(6f), 0f, ctx.p(10f), 0f).row()
        } else {
            for (rel in activeRows) {
                val otherName = if (rel.other == ctx.civ) "You".tr() else rel.other.civName.tr(hideIcons = true, hideStats = true)
                val nameLabel = HudStyle.label(otherName, 17.5f, HudStyle.woodText, medium = true, translate = false).apply {
                    setEllipsis(true)
                }
                val rowTable = Table().apply {
                    touchable = Touchable.enabled
                    left()
                    pad(ctx.p(6f), 0f, ctx.p(6f), 0f)
                    add(whoBadge(rel.other, 42f)).size(ctx.p(42f)).padRight(ctx.p(12f))
                    val mid = Table().apply {
                        left()
                        add(nameLabel).left().growX().minWidth(0f).row()
                        if (rel.detail.isNotEmpty()) {
                            add(HudStyle.label(rel.detail, 14.5f, HudStyle.woodQuiet, translate = false).apply {
                                setEllipsis(true)
                            }).left().growX().minWidth(0f).padTop(ctx.p(1f))
                        }
                    }
                    add(mid).left().growX().minWidth(0f).padRight(ctx.p(8f))
                    add(HudStyle.label(rel.badgeText, 15.5f, rel.badgeColor, medium = true, translate = false)).right()

                    addListener(object : InputListener() {
                        override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                            nameLabel.color = Color.WHITE
                        }
                        override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                            nameLabel.color = HudStyle.woodText
                        }
                    })
                    onActivation(UncivSound.Paper) {
                        selectedCiv = rel.other
                        arena?.updateHighlight(hoveredCiv, selectedCiv, hoverWireFilter ?: pinnedWireFilter)
                        rebuildRightBoard()
                    }
                }
                scrollBody.add(rowTable).growX().minWidth(0f).row()
            }
        }

        if (calmPeers.isNotEmpty()) {
            scrollBody.add(ImageGetter.getDot(Color.valueOf("#8f816366"))).growX().height(ctx.p(1.5f))
                .pad(ctx.p(10f), 0f, ctx.p(10f), 0f).row()

            val peaceHeader = HudStyle.label("Peace with".tr(), 15.5f, HudStyle.woodQuiet, translate = false)
            scrollBody.add(peaceHeader).left().padBottom(ctx.p(8f)).row()

            val badgesGrid = Table().apply { left() }
            val perRow = 6
            for ((idx, peer) in calmPeers.withIndex()) {
                val peerName = if (peer == ctx.civ) "You".tr() else peer.civName.tr(hideIcons = true, hideStats = true)
                val badge = whoBadge(peer, 40f).apply {
                    touchable = Touchable.enabled
                    onActivation(UncivSound.Paper) {
                        selectedCiv = peer
                        arena?.updateHighlight(hoveredCiv, selectedCiv, hoverWireFilter ?: pinnedWireFilter)
                        rebuildRightBoard()
                    }
                }
                hover(badge, peerName)
                badgesGrid.add(badge).size(ctx.p(40f)).padRight(ctx.p(8f)).padBottom(ctx.p(8f))
                if ((idx + 1) % perRow == 0) badgesGrid.row()
            }
            scrollBody.add(badgesGrid).left().growX().row()
        }

        // Fog-of-war-safe public info from GlobalPoliticsOverviewTable: adopted policy branches & known wonders
        val policySummary = adoptedPoliciesSummary(sel)
        val knownWonders = knownWondersOf(sel)
        val voteTurns = ctx.civ.getTurnsTillNextDiplomaticVote()
        if (policySummary.isNotEmpty() || knownWonders.isNotEmpty() || voteTurns != null) {
            scrollBody.add(ImageGetter.getDot(Color.valueOf("#8f816366"))).growX().height(ctx.p(1.5f))
                .pad(ctx.p(10f), 0f, ctx.p(10f), 0f).row()
            scrollBody.add(HudStyle.label("Policies & wonders".tr().uppercase(), 14f, HudStyle.woodQuiet, medium = true, translate = false))
                .left().padBottom(ctx.p(6f)).row()

            if (policySummary.isNotEmpty()) {
                val lbl = HudStyle.label(
                    "${"Policies".tr(hideIcons = true)}: ${policySummary.joinToString(", ")}",
                    15f,
                    HudStyle.woodText,
                    translate = false,
                ).apply { wrap = true }
                scrollBody.add(lbl).growX().minWidth(0f).left().padBottom(ctx.p(5f)).row()
            }

            if (knownWonders.isNotEmpty()) {
                val shown = knownWonders.take(4)
                val wondersRow = Table().apply {
                    left()
                    add(HudStyle.label("${"Wonders".tr(hideIcons = true)}:", 15f, HudStyle.woodQuiet, translate = false))
                        .left().padRight(ctx.p(6f)).top()
                    val namesCol = Table().apply { left() }
                    for (w in shown) {
                        val wName = w.name.tr(hideIcons = true, hideStats = true)
                        val wLbl = HudStyle.label(wName, 15f, HudStyle.woodText, translate = false).apply {
                            setEllipsis(true)
                        }
                        val loc = w.location
                        if (loc != null && loc.isVisible(ctx.civ)) {
                            wLbl.touchable = Touchable.enabled
                            wLbl.onActivation(UncivSound.Paper) {
                                val worldScreen = UncivGame.Current.resetToWorldScreen()
                                worldScreen.mapHolder.setCenterPosition(loc.position)
                            }
                        }
                        namesCol.add(wLbl).left().growX().minWidth(0f).row()
                    }
                    if (knownWonders.size > 4) {
                        val more = HudStyle.label("+${knownWonders.size - 4} …", 14.5f, HudStyle.woodQuiet, translate = false).apply {
                            touchable = Touchable.enabled
                        }
                        hoverCard(more, HoverSide.Left) {
                            val card = HoverCard("Wonders".tr(hideIcons = true))
                            for (w in knownWonders) card.words(w.name.tr(hideIcons = true, hideStats = true))
                            card
                        }
                        namesCol.add(more).left().row()
                    }
                    add(namesCol).left().growX().minWidth(0f)
                }
                scrollBody.add(wondersRow).growX().minWidth(0f).left().padBottom(ctx.p(5f)).row()
            }

            if (voteTurns != null) {
                scrollBody.add(
                    HudStyle.label(
                        "Diplomatic vote in [turns] turns".fillPlaceholders(voteTurns.toString()).tr(),
                        15f,
                        HudStyle.gold,
                        translate = false,
                    )
                ).left().padTop(ctx.p(2f)).row()
            }
        }

        val scroll = Scroll(scrollBody).apply { setFadeScrollBars(true) }
        board.add(scroll).grow().minSize(0f).row()

        if (sel != ctx.civ && !ctx.civ.isSpectator && !sel.isDefeated()) {
            val talkText = "Talk to [civ]".fillPlaceholders(sel.civName.tr(hideIcons = true, hideStats = true)).tr(hideIcons = true)
            val talkBtn = Key(talkText, KeyTone.Blue, large = true, translate = false) {
                ctx.overviewScreen.game.pushScreen {
                    DiplomacyScreen(ctx.viewingPlayer, ctx.viewingPlayer.gameView.getForeignCivView(sel))
                }
            }.apply {
                name = "empire-politics-talk"
            }
            board.add(talkBtn).growX().height(ctx.p(46f)).padTop(ctx.p(14f))
        }

        rightHolder.add(board).grow().minSize(0f)
    }

    private fun attitudeSummaryTowardUs(other: Civilization): Pair<String, Color> {
        if (ctx.civ.isAtWarWith(other)) return "At war".tr() to Color.valueOf("#e06452")
        val dm = other.getDiplomacyManager(ctx.civ) ?: return "Neutral".tr() to HudStyle.woodQuiet
        val ourDm = ctx.civ.getDiplomacyManager(other)
        if (other.isCityState && other.allyCiv == ctx.civ) return "Ally".tr() to Color.valueOf("#7ec466")
        if (dm.diplomaticStatus == DiplomaticStatus.DefensivePact) return Constants.defensivePact.tr() to HudStyle.science
        if (dm.hasFlag(DiplomacyFlags.Denunciation) || ourDm?.hasFlag(DiplomacyFlags.Denunciation) == true) {
            return "Denounced".tr() to Color.valueOf("#e8a849")
        }
        if (dm.hasFlag(DiplomacyFlags.DeclarationOfFriendship)) return "Friends".tr() to Color.valueOf("#7ec466")
        val level = dm.relationshipLevel()
        val col = when (level) {
            RelationshipLevel.Ally, RelationshipLevel.Friend, RelationshipLevel.Favorable -> Color.valueOf("#7ec466")
            RelationshipLevel.Enemy, RelationshipLevel.Unforgivable -> Color.valueOf("#e06452")
            RelationshipLevel.Afraid -> Color.valueOf("#e8a849")
            else -> HudStyle.woodQuiet
        }
        return level.name.tr() to col
    }

    private fun buildRelationRow(sel: Civilization, other: Civilization): RelationRow? {
        val dm = sel.getDiplomacyManager(other) ?: return null
        val otherDm = other.getDiplomacyManager(sel) ?: return null

        if (sel.isAtWarWith(other)) {
            val peaceTurns = dm.turnsToPeaceTreaty()
            val detail = if (peaceTurns > 0) {
                "Peace can be negotiated in [turns] turns".fillPlaceholders(peaceTurns.toString()).tr()
            } else ""
            return RelationRow(other, "At war".tr(), Color.valueOf("#e06452"), detail, 0)
        }

        val extras = ArrayList<String>()
        if (dm.hasFlag(DiplomacyFlags.ResearchAgreement)) {
            val left = dm.getFlag(DiplomacyFlags.ResearchAgreement)
            extras.add("${Constants.researchAgreement.tr()} (${"[turns] turns left".fillPlaceholders(left.toString()).tr()})")
        }
        if (dm.hasOpenBorders || otherDm.hasOpenBorders) {
            extras.add(Constants.openBorders.tr())
        }

        if (dm.hasFlag(DiplomacyFlags.Denunciation) || otherDm.hasFlag(DiplomacyFlags.Denunciation)) {
            val turns = max(dm.getFlag(DiplomacyFlags.Denunciation), otherDm.getFlag(DiplomacyFlags.Denunciation))
            val detail = if (turns > 0) "Denounced, [turns] turns left".fillPlaceholders(turns.toString()).tr() else ""
            return RelationRow(other, "Denounced".tr(), Color.valueOf("#e8a849"), detail, 1)
        }

        if ((sel.isCityState && sel.allyCiv == other) || (other.isCityState && other.allyCiv == sel)) {
            val major = if (sel.isCityState) other else sel
            val majorName = if (major == ctx.civ) "You".tr() else major.civName.tr(hideIcons = true, hideStats = true)
            val detail = "[civ] is its ally".fillPlaceholders(majorName).tr(hideIcons = true)
            return RelationRow(other, "Ally".tr(), Color.valueOf("#7ec466"), detail, 2)
        }

        if (dm.diplomaticStatus == DiplomaticStatus.DefensivePact) {
            val left = dm.getFlag(DiplomacyFlags.DefensivePact)
            val parts = ArrayList<String>()
            if (left > 0) parts.add("[turns] turns left".fillPlaceholders(left.toString()).tr())
            parts.addAll(extras)
            return RelationRow(other, Constants.defensivePact.tr(), HudStyle.science, parts.joinToString(" · "), 3)
        }

        if (dm.hasFlag(DiplomacyFlags.DeclarationOfFriendship) || otherDm.hasFlag(DiplomacyFlags.DeclarationOfFriendship)) {
            val left = max(dm.getFlag(DiplomacyFlags.DeclarationOfFriendship), otherDm.getFlag(DiplomacyFlags.DeclarationOfFriendship))
            val parts = ArrayList<String>()
            if (left > 0) parts.add("Declaration of friendship, [turns] turns left".fillPlaceholders(left.toString()).tr())
            parts.addAll(extras)
            return RelationRow(other, "Friends".tr(), Color.valueOf("#7ec466"), parts.joinToString(" · "), 4)
        }

        if (dm.hasFlag(DiplomacyFlags.ResearchAgreement)) {
            val left = dm.getFlag(DiplomacyFlags.ResearchAgreement)
            val detail = if (left > 0) "[turns] turns left".fillPlaceholders(left.toString()).tr() else ""
            return RelationRow(other, Constants.researchAgreement.tr(), HudStyle.science, detail, 5)
        }

        if (dm.hasOpenBorders || otherDm.hasOpenBorders) {
            return RelationRow(other, Constants.openBorders.tr(), HudStyle.woodQuiet, "", 6)
        }

        return null
    }

    private fun adoptedPoliciesSummary(civ: Civilization): List<String> {
        if (!civ.isMajorCiv) return emptyList()
        val out = ArrayList<String>()
        for (branch in civ.policies.branches) {
            if (civ.policies.isAdopted(branch.name)) {
                val count = 1 + branch.policies.count {
                    it.policyBranchType != PolicyBranchType.BranchComplete && civ.policies.isAdopted(it.name)
                }
                out.add("${branch.name.tr(hideIcons = true)} $count")
            }
        }
        return out
    }

    private fun knownWondersOf(civ: Civilization): List<WonderInfo.WonderInfo> {
        if (!civ.isMajorCiv) return emptyList()
        return WonderInfo().collectInfo(ctx.civ).filter { w ->
            w.category == CivilopediaCategories.Wonder &&
                w.civ == civ &&
                (civ == ctx.civ || w.status == WonderInfo.WonderStatus.Owned || w.status == WonderInfo.WonderStatus.Known)
        }
    }

    private fun whoBadge(civ: Civilization, size: Float): Actor =
        if (civ.isCityState) Thing.create(Thing.Kind.CityState, civ.cityStateType.name, size)
        else Nation(civ.nation, size)

    /**
     * Elliptical diplomatic seating diagram with anti-aliased multi-layer wires and clickable nation medallions.
     */
    private class PoliticsArena(
        private val ringCivs: List<Civilization>,
        private val edges: List<WireEdge>,
        private val playerCiv: Civilization,
        private val onHoverCiv: (Civilization?) -> Unit,
        private val onSelectCiv: (Civilization) -> Unit,
    ) : WidgetGroup() {

        private val bgHit = Actor().apply {
            touchable = Touchable.enabled
            onActivation(UncivSound.Paper) {
                if (!playerCiv.isSpectator && !playerCiv.isDefeated()) onSelectCiv(playerCiv)
            }
        }
        private val wiresActor = PoliticsWiresActor()
        private val seats = LinkedHashMap<Civilization, SeatNode>()
        private val centers = HashMap<Civilization, Pair<Float, Float>>()

        private var curHover: Civilization? = null
        private var curSelected: Civilization = playerCiv
        private var curFilter: WireKind? = null

        init {
            isTransform = false
            touchable = Touchable.childrenOnly
            addActor(bgHit)
            addActor(wiresActor)

            val densityScale = if (ringCivs.size <= 8) 1f else (8f / ringCivs.size).coerceIn(0.60f, 1f)
            for (civ in ringCivs) {
                val baseSize = when {
                    civ == playerCiv -> 104f
                    civ.isMajorCiv -> 90f
                    else -> 66f
                } * densityScale
                val node = SeatNode(civ, civ == playerCiv, baseSize, onHoverCiv, onSelectCiv)
                seats[civ] = node
                addActor(node)
            }
        }

        fun updateHighlight(hoverCiv: Civilization?, selectedCiv: Civilization, filter: WireKind?) {
            curHover = hoverCiv
            curSelected = selectedCiv
            curFilter = filter
            val focus = hoverCiv ?: selectedCiv
            val wiredWithFocus = HashSet<Civilization>()
            for (edge in edges) {
                val matchesFilter = filter == null || edge.kind == filter
                if (!matchesFilter) continue
                if (edge.a == focus) wiredWithFocus.add(edge.b)
                if (edge.b == focus) wiredWithFocus.add(edge.a)
            }
            for ((civ, node) in seats) {
                node.setChosen(civ == selectedCiv)
                val dim = when {
                    hoverCiv != null -> civ != hoverCiv && civ !in wiredWithFocus
                    filter != null -> edges.none { it.kind == filter && (it.a == civ || it.b == civ) }
                    else -> false
                }
                node.setDimmed(dim)
            }
            wiresActor.updateState(centers, edges, focus, filter)
        }

        override fun layout() {
            bgHit.setBounds(0f, 0f, width, height)
            wiresActor.setBounds(0f, 0f, width, height)

            val n = ringCivs.size
            if (n == 0) return
            val cx = width * 0.50f
            val cy = height * 0.49f
            val rx = min(width * 0.36f, HudStyle.points(348f))
            val ry = min(height * 0.34f, HudStyle.points(262f))

            centers.clear()
            for ((index, civ) in ringCivs.withIndex()) {
                // Y-up: -PI/2 is 6 o'clock (player at bottom), decreasing angle goes clockwise (left -> top -> right)
                val angle = -PI / 2.0 - index * (2.0 * PI / n)
                val sx = cx + rx * cos(angle).toFloat()
                val sy = cy + ry * sin(angle).toFloat()
                centers[civ] = sx to sy

                val node = seats[civ] ?: continue
                node.placeAt(sx, sy, labelAbove = sin(angle) > 0.15)
            }
            wiresActor.updateState(centers, edges, curHover ?: curSelected, curFilter)
        }

        private class SeatNode(
            val civ: Civilization,
            isPlayer: Boolean,
            sizePts: Float,
            onHover: (Civilization?) -> Unit,
            onSelect: (Civilization) -> Unit,
        ) : Group() {
            private val side = HudStyle.points(sizePts)
            private val haloOuter: Image
            private val haloRing: Image
            private val badge: Actor
            private val caption: Label

            init {
                isTransform = false
                name = "empire-politics-${civ.civName}"
                setSize(side, side)
                touchable = Touchable.enabled

                val circle = ImageGetter.getCircleDrawable()
                val ringExpand = HudStyle.points(5f)
                val outerExpand = HudStyle.points(7f)
                haloOuter = Image(circle).apply {
                    color = Color.valueOf("#05070a")
                    touchable = Touchable.disabled
                    setBounds(-outerExpand, -outerExpand, side + outerExpand * 2f, side + outerExpand * 2f)
                    isVisible = false
                }
                haloRing = Image(circle).apply {
                    color = Color.valueOf("#ece1c8")
                    touchable = Touchable.disabled
                    setBounds(-ringExpand, -ringExpand, side + ringExpand * 2f, side + ringExpand * 2f)
                    isVisible = false
                }
                addActor(haloOuter)
                addActor(haloRing)

                badge = if (civ.isCityState) {
                    Thing.create(Thing.Kind.CityState, civ.cityStateType.name, sizePts)
                } else {
                    Nation(civ.nation, sizePts)
                }.apply {
                    touchable = Touchable.disabled
                    setBounds(0f, 0f, side, side)
                }
                addActor(badge)

                val captionText = if (isPlayer) "You".tr() else civ.civName.tr(hideIcons = true, hideStats = true)
                caption = HudStyle.label(captionText, if (civ.isMajorCiv) 18.5f else 16.5f, HudStyle.text, medium = true, translate = false).apply {
                    touchable = Touchable.disabled
                    setAlignment(Align.center)
                    setEllipsis(true)
                    pack()
                    width = width.coerceAtMost(HudStyle.points(148f))
                }
                addActor(caption)

                addListener(object : InputListener() {
                    override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                        onHover(civ)
                    }
                    override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                        onHover(null)
                    }
                })
                onActivation(UncivSound.Paper) { onSelect(civ) }
            }

            fun placeAt(centerX: Float, centerY: Float, labelAbove: Boolean) {
                setPosition(centerX - side / 2f, centerY - side / 2f)
                val lx = (side - caption.width) / 2f
                val ly = if (labelAbove) side + HudStyle.points(8f) else -caption.height - HudStyle.points(8f)
                caption.setPosition(lx, ly)
            }

            fun setChosen(chosen: Boolean) {
                haloOuter.isVisible = chosen
                haloRing.isVisible = chosen
            }

            fun setDimmed(dimmed: Boolean) {
                badge.color.a = if (dimmed) 0.42f else 1f
                caption.color = if (dimmed) Color(0.62f, 0.64f, 0.66f, 0.68f) else HudStyle.text
            }
        }

        private class PoliticsWiresActor : Actor() {
            private val region = ImageGetter.getWhiteDotDrawable().region
            private val quad = FloatArray(20)
            private val casingColor = Color.valueOf("#140d06")
            private val shadowColor = Color(0f, 0f, 0f, 0.55f)
            private val sheenColor = Color(1f, 1f, 1f, 0.22f)
            private val tmpColor = Color()
            private val kindColors = WireKind.entries.associateWith { Color.valueOf(it.colorHex) }

            private var centers: Map<Civilization, Pair<Float, Float>> = emptyMap()
            private var edges: List<WireEdge> = emptyList()
            private var focusCiv: Civilization? = null
            private var filterKind: WireKind? = null

            init {
                touchable = Touchable.disabled
            }

            fun updateState(
                newCenters: Map<Civilization, Pair<Float, Float>>,
                newEdges: List<WireEdge>,
                focus: Civilization?,
                filter: WireKind?,
            ) {
                centers = newCenters
                edges = newEdges
                focusCiv = focus
                filterKind = filter
            }

            override fun draw(batch: Batch, parentAlpha: Float) {
                if (edges.isEmpty()) return
                val ox = x
                val oy = y
                val shadowDrop = HudStyle.points(3f)

                for (edge in edges) {
                    val p1 = centers[edge.a] ?: continue
                    val p2 = centers[edge.b] ?: continue
                    val matchesFilter = filterKind == null || edge.kind == filterKind
                    val touchesFocus = focusCiv == null || edge.a == focusCiv || edge.b == focusCiv
                    val active = matchesFilter && touchesFocus
                    val alpha = when {
                        active -> 1f
                        !matchesFilter -> 0.08f
                        else -> 0.22f
                    } * parentAlpha

                    val baseW = HudStyle.points(if (active) 5.5f else 3.8f)
                    val casingW = baseW + HudStyle.points(2.6f)
                    val x1 = ox + p1.first
                    val y1 = oy + p1.second
                    val x2 = ox + p2.first
                    val y2 = oy + p2.second

                    drawSegment(batch, x1, y1 - shadowDrop, x2, y2 - shadowDrop, casingW * 0.5f, shadowColor, alpha * 0.65f)
                    drawSegment(batch, x1, y1, x2, y2, casingW * 0.5f, casingColor, alpha)
                    drawSegment(batch, x1, y1, x2, y2, baseW * 0.5f, kindColors[edge.kind]!!, alpha)
                    drawSegment(batch, x1, y1, x2, y2, HudStyle.points(0.8f), sheenColor, alpha)
                }
            }

            private fun drawSegment(
                batch: Batch,
                x1: Float, y1: Float,
                x2: Float, y2: Float,
                hw: Float,
                color: Color,
                alpha: Float,
            ) {
                val dx = x2 - x1
                val dy = y2 - y1
                val len = hypot(dx.toDouble(), dy.toDouble()).toFloat()
                if (len < 0.5f) return
                val nx = -dy / len * hw
                val ny = dx / len * hw
                val packed = tmpColor.set(color.r, color.g, color.b, color.a * alpha).toFloatBits()
                val u = region.u
                val v = region.v
                setVertex(0, x1 + nx, y1 + ny, packed, u, v)
                setVertex(1, x1 - nx, y1 - ny, packed, u, v)
                setVertex(2, x2 - nx, y2 - ny, packed, u, v)
                setVertex(3, x2 + nx, y2 + ny, packed, u, v)
                batch.draw(region.texture, quad, 0, quad.size)
            }

            private fun setVertex(index: Int, vx: Float, vy: Float, tint: Float, u: Float, v: Float) {
                val o = index * 5
                quad[o] = vx
                quad[o + 1] = vy
                quad[o + 2] = tint
                quad[o + 3] = u
                quad[o + 4] = v
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 3. TRADES
// ─────────────────────────────────────────────────────────────────────────────

internal class TradesEmpirePage(private val ctx: EmpirePageContext) : EmpirePage {
    override val title = "Trades"
    override val desk = Material.Walnut

    private enum class DealKind { IncomingOffer, OutgoingRequest, Running }

    private data class DealEntry(
        val kind: DealKind,
        val partner: Civilization,
        val youGet: List<TradeOffer>,
        val youGive: List<TradeOffer>,
        val turnsLeft: Int = 0,
        val totalTurns: Int = 30,
        val incomingRequest: TradeRequest? = null,
        val outgoingRequest: TradeRequest? = null,
    )

    private val ink = Color.valueOf("#2c2115")
    private val inkHead = Color.valueOf("#75582f")
    private val inkQuiet = Color.valueOf("#6a5434")
    private val inkWire = Color.valueOf("#75582f66")

    private val root = Table()

    override fun side(): Actor? {
        val netGpt = ctx.civ.diplomacy.values.sumOf { it.goldPerTurn() }
        val activeCount = ctx.civ.diplomacy.values.sumOf { dm ->
            dm.trades.count { it.ourOffers.isNotEmpty() || it.theirOffers.isNotEmpty() }
        }
        return when {
            netGpt != 0 -> Amount(
                YieldIcon.Gold,
                "[amount] each turn from trades".fillPlaceholders(signedMinus(netGpt)).tr(),
                22f,
            ).apply {
                if (netGpt < 0) label.color = HudStyle.bad
            }
            activeCount > 0 -> ctx.sideText(
                if (activeCount == 1) "1 active deal".tr()
                else "[count] active deals".fillPlaceholders(activeCount.toString()).tr()
            )
            else -> null
        }
    }

    override fun build(): Actor {
        rebuild()
        return root
    }

    override fun refresh() {
        rebuild()
    }

    private fun collectDeals(): Pair<List<DealEntry>, List<DealEntry>> {
        val pending = ArrayList<DealEntry>()
        val evaluator = TradeEvaluation()

        // 1. Incoming offers waiting for our answer
        for (req in ctx.civ.tradeRequests.toList()) {
            val partner = ctx.gameInfo.getCivilizationOrNull(req.requestingCiv) ?: continue
            if (partner.isDefeated() || !ctx.civ.knows(partner)) continue
            if (!evaluator.isTradeValid(req.trade, ctx.civ, partner)) continue
            pending.add(
                DealEntry(
                    kind = DealKind.IncomingOffer,
                    partner = partner,
                    youGet = req.trade.theirOffers.toList(),
                    youGive = req.trade.ourOffers.toList(),
                    incomingRequest = req,
                )
            )
        }

        // 2. Outgoing requests waiting for their answer (in turn evaluation order, matching TradesOverviewTab)
        val civs = ctx.gameInfo.civilizations
        val ourIndex = civs.indexOf(ctx.civ)
        val outgoingDiplomacies = ctx.civ.diplomacy.values
            .filter { dm ->
                !dm.otherCiv.isDefeated() &&
                    dm.otherCiv.tradeRequests.any { it.requestingCiv == ctx.civ.civID }
            }
            .sortedBy { dm ->
                if (ourIndex < 0) 0 else (civs.indexOf(dm.otherCiv) - ourIndex).mod(civs.size)
            }
        for (dm in outgoingDiplomacies) {
            for (req in dm.otherCiv.tradeRequests.filter { it.requestingCiv == ctx.civ.civID }) {
                val reversed = req.trade.reverse()
                pending.add(
                    DealEntry(
                        kind = DealKind.OutgoingRequest,
                        partner = dm.otherCiv,
                        youGet = reversed.theirOffers.toList(),
                        youGive = reversed.ourOffers.toList(),
                        outgoingRequest = req,
                    )
                )
            }
        }

        // 3. Running deals (soonest-expiring first)
        val running = ArrayList<DealEntry>()
        val speed = ctx.gameInfo.speed
        for (dm in ctx.civ.diplomacy.values) {
            if (dm.otherCiv.isDefeated()) continue
            for (trade in dm.trades) {
                if (trade.ourOffers.isEmpty() && trade.theirOffers.isEmpty()) continue
                val allOffers = trade.ourOffers + trade.theirOffers
                val turnsLeft = allOffers.maxOfOrNull { it.duration }?.coerceAtLeast(0) ?: 0
                val isOnlyPeace = trade.isPeaceTreaty() && allOffers.all { it.name == Constants.peaceTreaty }
                val baseDuration = if (isOnlyPeace) speed.peaceDealDuration else speed.dealDuration
                val totalTurns = max(baseDuration, turnsLeft).coerceAtLeast(1)
                running.add(
                    DealEntry(
                        kind = DealKind.Running,
                        partner = dm.otherCiv,
                        youGet = trade.theirOffers.toList(),
                        youGive = trade.ourOffers.toList(),
                        turnsLeft = turnsLeft,
                        totalTurns = totalTurns,
                    )
                )
            }
        }
        running.sortBy { it.turnsLeft }
        return pending to running
    }

    private fun rebuild() {
        root.clearChildren()
        val (pending, running) = collectDeals()
        val totalDeals = pending.size + running.size

        if (totalDeals == 0) {
            root.add(buildEmptyState()).grow().center()
            return
        }

        val ourResources = ctx.civ.getCivResourcesByName()
        if (totalDeals <= 2) {
            root.add(buildSpaciousLayout(pending, running, ourResources)).grow().minSize(0f)
        } else {
            root.add(buildCompactLayout(pending, running, ourResources)).grow().minSize(0f)
        }
    }

    private fun buildEmptyState(): Table = Table().apply {
        val board = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
            pad(ctx.p(32f), ctx.p(40f), ctx.p(32f), ctx.p(40f))
            add(HudStyle.label("No active trades or offers".tr(), 24f, HudStyle.woodText, medium = true, translate = false))
                .center().padBottom(ctx.p(10f)).row()

            val hasKnownMajor = ctx.civ.diplomacyFunctions.getKnownCivsSorted(includeCityStates = false).any()
            val desc = if (hasKnownMajor) {
                "Talk to another empire to trade resources, gold, or treaties."
            } else {
                "Meet another empire first to make deals and treaties."
            }
            add(HudStyle.label(desc.tr(), 17f, HudStyle.woodQuiet, translate = false))
                .center().padBottom(if (hasKnownMajor && !ctx.civ.isSpectator) ctx.p(22f) else 0f).row()

            if (hasKnownMajor && !ctx.civ.isSpectator) {
                val btn = Key("Open Diplomacy", KeyTone.Blue, large = true) {
                    ctx.overviewScreen.game.pushScreen { DiplomacyScreen(ctx.viewingPlayer) }
                }
                add(btn).height(ctx.p(46f)).center()
            }
        }
        add(board).center()
    }

    /** Spacious 1–2 deal layout with partner cloth banners hanging behind large parchment sheets. */
    private fun buildSpaciousLayout(
        pending: List<DealEntry>,
        running: List<DealEntry>,
        ourResources: Map<String, Int>,
    ): Actor {
        val narrow = ctx.overviewScreen.stage.width < ctx.p(1400f)
        val bannerHeightPts = if (narrow) 400f else 480f
        val sheetWidthPts = if (narrow) 416f else 470f
        val sheetHeightPts = if (narrow) 600f else 634f
        val bannerPeekPts = if (narrow) 130f else 198f
        val slotWidthPts = bannerPeekPts + sheetWidthPts

        val rowTable = Table().apply {
            center().top()
            padTop(ctx.p(4f))
        }

        var dealIndex = 0
        fun addSection(headingText: String, deals: List<DealEntry>, padLeftPts: Float) {
            if (deals.isEmpty()) return
            val section = Table().apply { top().left() }
            val heading = HudStyle.label(headingText.tr().uppercase(), 15.5f, HudStyle.woodQuiet, medium = true, translate = false)
            section.add(heading).left().padLeft(ctx.p(bannerPeekPts + 22f)).padBottom(ctx.p(14f)).row()

            val cardsRow = Table().apply { top().left() }
            for ((i, deal) in deals.withIndex()) {
                val idx = dealIndex++
                val slot = Group().apply {
                    isTransform = false
                    setSize(ctx.p(slotWidthPts), ctx.p(sheetHeightPts))
                }
                val banner = BannerView(deal.partner, bannerHeightPts, ctx.pictures).apply {
                    setPosition(0f, ctx.p(sheetHeightPts - bannerHeightPts - 8f))
                }
                val sheet = buildParchmentSheet(deal, idx, large = true, ourResources = ourResources).apply {
                    setBounds(ctx.p(bannerPeekPts), 0f, ctx.p(sheetWidthPts), ctx.p(sheetHeightPts))
                }
                slot.addActor(banner)
                slot.addActor(sheet)
                cardsRow.add(slot).size(ctx.p(slotWidthPts), ctx.p(sheetHeightPts))
                    .padLeft(if (i == 0) 0f else ctx.p(24f))
            }
            section.add(cardsRow)
            rowTable.add(section).top().padLeft(ctx.p(padLeftPts))
        }

        val waitHeading = if (pending.all { it.kind == DealKind.IncomingOffer }) {
            "Waiting for your answer"
        } else {
            "Waiting for an answer"
        }
        addSection(waitHeading, pending, 0f)
        addSection("Running", running, if (pending.isNotEmpty()) (if (narrow) 22f else 40f) else 0f)

        return Scroll(rowTable, horizontal = true).apply {
            setFadeScrollBars(true)
        }
    }

    /** Multi-deal parchment gallery matching empire-trades-late.jpg, horizontally scrollable for large empires. */
    private fun buildCompactLayout(
        pending: List<DealEntry>,
        running: List<DealEntry>,
        ourResources: Map<String, Int>,
    ): Actor {
        val sheetW = ctx.p(290f)
        val sheetH = ctx.p(636f)
        val cardGap = ctx.p(14f)

        val track = Table().apply {
            left().top()
            pad(ctx.p(4f), ctx.p(8f), ctx.p(8f), ctx.p(8f))
        }

        var dealIndex = 0
        if (pending.isNotEmpty()) {
            val waitHeading = if (pending.all { it.kind == DealKind.IncomingOffer }) {
                "Waiting for your answer"
            } else {
                "Waiting for an answer"
            }
            val pendingSec = Table().apply { top().left() }
            pendingSec.add(HudStyle.label(waitHeading.tr().uppercase(), 15.5f, HudStyle.woodQuiet, medium = true, translate = false))
                .left().padLeft(ctx.p(8f)).padBottom(ctx.p(14f)).row()
            val row = Table().apply { top().left() }
            for ((i, deal) in pending.withIndex()) {
                val sheet = buildParchmentSheet(deal, dealIndex++, large = false, ourResources = ourResources)
                row.add(sheet).size(sheetW, sheetH).padRight(if (i == pending.lastIndex) 0f else cardGap)
            }
            pendingSec.add(row)
            track.add(pendingSec).top()
        }

        if (pending.isNotEmpty() && running.isNotEmpty()) {
            val divider = Table().apply {
                add(ImageGetter.getDot(Color.valueOf("#a99a7cbb"))).width(ctx.p(2f)).growY()
                add(ImageGetter.getDot(Color.valueOf("#00000099"))).width(ctx.p(1f)).growY()
            }
            track.add(divider).fillY().minHeight(sheetH).pad(ctx.p(6f), ctx.p(20f), ctx.p(6f), ctx.p(20f))
        }

        if (running.isNotEmpty()) {
            val runSec = Table().apply { top().left() }
            runSec.add(HudStyle.label("Running".tr().uppercase(), 15.5f, HudStyle.woodQuiet, medium = true, translate = false))
                .left().padLeft(ctx.p(8f)).padBottom(ctx.p(14f)).row()
            val row = Table().apply { top().left() }
            for ((i, deal) in running.withIndex()) {
                val sheet = buildParchmentSheet(deal, dealIndex++, large = false, ourResources = ourResources)
                row.add(sheet).size(sheetW, sheetH).padRight(if (i == running.lastIndex) 0f else cardGap)
            }
            runSec.add(row)
            track.add(runSec).top()
        }

        return Scroll(track, horizontal = true).apply {
            setFadeScrollBars(true)
        }
    }

    private fun buildParchmentSheet(
        deal: DealEntry,
        index: Int,
        large: Boolean,
        ourResources: Map<String, Int>,
    ): Table {
        val paperTex = ctx.pictures["empire/paper.png"]
        val sheetBg = paperTex?.let { PaperSheetDrawable(TextureRegion(it)) } ?: PanelShape.Paper.create()
        val sidePad = ctx.p(if (large) 42f else 24f)
        val topPad = ctx.p(if (large) 34f else 26f)
        val bottomPad = ctx.p(if (large) 40f else 30f)

        val sheet = Table().apply {
            name = "empire-trade-$index"
            background = sheetBg
            top().left()
            pad(topPad, sidePad, bottomPad, sidePad)
        }

        val partnerName = deal.partner.civName.tr(hideIcons = true, hideStats = true)
        val badgeSize = if (large) 78f else 62f
        val header = Table().apply {
            left()
            add(Nation(deal.partner.nation, badgeSize)).size(ctx.p(badgeSize)).padRight(ctx.p(if (large) 16f else 12f))
            add(HudStyle.label(partnerName, if (large) 29f else 23f, ink, medium = true, translate = false).apply {
                setEllipsis(true)
            }).left().growX().minWidth(0f)
        }
        sheet.add(header).growX().padBottom(ctx.p(if (large) 22f else 16f)).row()

        // Middle scrollable offers list (prevents overflow when deals contain 4+ items)
        val offersBody = Table().apply { top().left() }
        offersBody.add(buildOfferSection("You get", deal.youGet, isOurs = false, deal.kind, large, ourResources))
            .growX().padBottom(ctx.p(if (large) 22f else 16f)).row()
        offersBody.add(buildOfferSection("You give", deal.youGive, isOurs = true, deal.kind, large, ourResources))
            .growX().row()

        val offersScroll = Scroll(offersBody).apply { setFadeScrollBars(true) }
        sheet.add(offersScroll).grow().minSize(0f).padBottom(ctx.p(14f)).row()

        // Footer actions or remaining-turns bar
        val canChange = ctx.worldScreen?.canChangeState ?: false
        val changeBlockReason = if (canChange) null else (GUI.getChangeStateProblem() ?: GUI.notYourTurn)

        when (deal.kind) {
            DealKind.Running -> {
                val turnsText = when {
                    deal.turnsLeft <= 0 -> "Ongoing".tr()
                    deal.turnsLeft == 1 -> "1 turn left".tr()
                    else -> "[turns] turns left".fillPlaceholders(deal.turnsLeft.toString()).tr()
                }
                val footer = Table().apply {
                    left()
                    add(HudStyle.label(turnsText, if (large) 25f else 21f, ink, medium = true, translate = false))
                        .left().padBottom(ctx.p(10f)).row()
                    val fraction = (deal.turnsLeft.toFloat() / deal.totalTurns.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val tone = if (deal.turnsLeft in 1..7) Ring.Tone.Amber else Ring.Tone.Blue
                    add(Bar(fraction, tone)).growX().height(ctx.p(11f))
                }
                sheet.add(footer).growX()

                if (!ctx.civ.isSpectator) {
                    val openPartner = {
                        ctx.overviewScreen.game.pushScreen {
                            DiplomacyScreen(ctx.viewingPlayer, ctx.viewingPlayer.gameView.getForeignCivView(deal.partner))
                        }
                    }
                    sheet.touchable = Touchable.enabled
                    sheet.onActivation(UncivSound.Paper) { openPartner() }
                    offersBody.touchable = Touchable.enabled
                    offersBody.onActivation(UncivSound.Paper) { openPartner() }
                    hover(header, "Open diplomacy with [civ]".fillPlaceholders(partnerName).tr(hideIcons = true))
                }
            }

            DealKind.IncomingOffer -> {
                val req = deal.incomingRequest!!
                val goldNeeded = deal.youGive.filter { it.type == TradeOfferType.Gold }.sumOf { it.amount }
                val isValid = TradeEvaluation().isTradeValid(req.trade, ctx.civ, deal.partner)
                val acceptReason = when {
                    changeBlockReason != null -> changeBlockReason
                    ctx.civ.gold < goldNeeded -> "Not enough gold"
                    !isValid -> "This offer is no longer valid"
                    else -> null
                }

                if (large) {
                    val actions = Table().apply {
                        val acceptBtn = Key("Accept", KeyTone.Green, large = true, reason = acceptReason) {
                            acceptIncoming(req, deal.partner)
                        }
                        val changeBtn = Key("Change", KeyTone.Dark, large = true, reason = changeBlockReason) {
                            changeIncoming(req, deal.partner)
                        }
                        val refuseBtn = Key("Refuse", KeyTone.Dark, large = true, reason = changeBlockReason) {
                            refuseIncoming(req, deal.partner)
                        }
                        add(acceptBtn).growX().height(ctx.p(46f)).padRight(ctx.p(8f))
                        add(changeBtn).height(ctx.p(46f)).padRight(ctx.p(8f))
                        add(refuseBtn).height(ctx.p(46f))
                    }
                    sheet.add(actions).growX()
                } else {
                    val actions = Table().apply {
                        val topRow = Table().apply {
                            val acceptBtn = Key("Accept", KeyTone.Green, large = false, reason = acceptReason) {
                                acceptIncoming(req, deal.partner)
                            }
                            val refuseBtn = Key("Refuse", KeyTone.Dark, large = false, reason = changeBlockReason) {
                                refuseIncoming(req, deal.partner)
                            }
                            add(acceptBtn).growX().uniformX().height(ctx.p(36f)).padRight(ctx.p(8f))
                            add(refuseBtn).growX().uniformX().height(ctx.p(36f))
                        }
                        add(topRow).growX().padBottom(ctx.p(6f)).row()
                        val changeBtn = Key("Change", KeyTone.Dark, large = false, reason = changeBlockReason) {
                            changeIncoming(req, deal.partner)
                        }
                        add(changeBtn).growX().height(ctx.p(34f))
                    }
                    sheet.add(actions).growX()
                }
            }

            DealKind.OutgoingRequest -> {
                val req = deal.outgoingRequest!!
                val footer = Table().apply {
                    left()
                    val note = "[civ] answers in its turn".fillPlaceholders(partnerName).tr(hideIcons = true)
                    add(HudStyle.label(note, 16f, inkQuiet, translate = false).apply {
                        wrap = true
                    }).growX().minWidth(0f).left().padBottom(ctx.p(10f)).row()
                    val cancelBtn = Key("Take back", KeyTone.Dark, large = large, reason = changeBlockReason) {
                        cancelOutgoing(req, deal.partner)
                    }
                    add(cancelBtn).growX().height(ctx.p(if (large) 44f else 36f))
                }
                sheet.add(footer).growX()
            }
        }

        return sheet
    }

    private fun buildOfferSection(
        heading: String,
        offers: List<TradeOffer>,
        isOurs: Boolean,
        kind: DealKind,
        large: Boolean,
        ourResources: Map<String, Int>,
    ): Table = Table().apply {
        top().left()
        add(HudStyle.label(heading.tr().uppercase(), 14f, inkHead, medium = true, translate = false))
            .left().padBottom(ctx.p(4f)).row()
        add(ImageGetter.getDot(inkWire)).growX().height(ctx.p(1.5f)).padBottom(ctx.p(8f)).row()

        if (offers.isEmpty()) {
            add(HudStyle.label("Nothing".tr(), if (large) 18f else 16f, inkQuiet, translate = false))
                .left().padTop(ctx.p(4f)).row()
            return@apply
        }

        val iconSize = if (large) 58f else 46f
        for (offer in offers) {
            val row = Table().apply {
                left()
                val icon = sheetOfferIcon(offer, iconSize)
                add(icon).size(ctx.p(iconSize)).padRight(ctx.p(if (large) 14f else 10f))

                val title = formatSheetOfferTitle(offer)
                val sub = formatSheetOfferSubtitle(offer, isOurs, kind, ourResources)
                val textCol = Table().apply {
                    left()
                    add(HudStyle.label(title, if (large) 20.5f else 17.5f, ink, medium = true, translate = false).apply {
                        setEllipsis(true)
                    }).left().growX().minWidth(0f).row()
                    if (sub.isNotEmpty()) {
                        add(HudStyle.label(sub, if (large) 15f else 14.5f, inkQuiet, translate = false).apply {
                            wrap = true
                        }).left().growX().minWidth(0f).padTop(ctx.p(1f))
                    }
                }
                add(textCol).left().growX().minWidth(0f)
            }
            add(row).growX().minWidth(0f).minHeight(ctx.p(if (large) 64f else 52f)).padBottom(ctx.p(6f)).row()
        }
    }

    private fun sheetOfferIcon(offer: TradeOffer, size: Float): Actor = when (offer.type) {
        TradeOfferType.Gold, TradeOfferType.Gold_Per_Turn -> Table().apply {
            add(Good(YieldIcon.Gold, size - 6f)).size(ctx.p(size - 6f)).center()
        }
        TradeOfferType.Luxury_Resource, TradeOfferType.Strategic_Resource, TradeOfferType.Stockpiled_Resource ->
            Thing.create(Thing.Kind.Resource, offer.name, size)
        TradeOfferType.WarDeclaration -> OwnThing("blade", size)
        TradeOfferType.Technology -> Thing.create(Thing.Kind.Tech, offer.name, size)
        TradeOfferType.City -> Round("moments/town", ImageGetter.getDrawable("OtherIcons/Cities"), size)
        else -> OwnThing("treaty", size)
    }

    private fun formatSheetOfferTitle(offer: TradeOffer): String = when (offer.type) {
        TradeOfferType.Gold -> "[amount] gold".fillPlaceholders(offer.amount.toString()).tr()
        TradeOfferType.Gold_Per_Turn -> "[amount] gold each turn".fillPlaceholders(offer.amount.toString()).tr()
        TradeOfferType.Luxury_Resource, TradeOfferType.Strategic_Resource, TradeOfferType.Stockpiled_Resource -> {
            val clean = offer.name.tr(hideIcons = true, hideStats = true)
            if (offer.amount > 1) "${offer.amount} $clean" else clean
        }
        else -> offerDisplayTitle(offer)
    }

    private fun formatSheetOfferSubtitle(
        offer: TradeOffer,
        isOurs: Boolean,
        kind: DealKind,
        ourResources: Map<String, Int>,
    ): String {
        if (offer.name == Constants.researchAgreement && offer.amount > 0) {
            return "[amount] gold".fillPlaceholders(offer.amount.toString()).tr()
        }
        if (kind != DealKind.Running && offer.type == TradeOfferType.Luxury_Resource) {
            val have = ourResources[offer.name] ?: 0
            if (!isOurs && have <= 0) return "You have none: +4 happiness".tr()
            if (isOurs && have - offer.amount <= 0) return "You keep none: −4 happiness".tr()
        }
        return ""
    }

    private fun acceptIncoming(req: TradeRequest, partner: Civilization) {
        if (ctx.worldScreen?.canChangeState != true) return
        if (!TradeEvaluation().isTradeValid(req.trade, ctx.civ, partner)) {
            ctx.civ.tradeRequests.remove(req)
            rebuild()
            ctx.rebuildHeader()
            return
        }
        val tradeLogic = TradeLogic(ctx.civ, partner)
        tradeLogic.currentTrade.set(req.trade)
        tradeLogic.acceptTrade()
        ctx.civ.tradeRequests.remove(req)
        partner.addNotification(
            "[${ctx.civ.civName}] has accepted your trade request",
            NotificationCategory.Trade,
            ctx.civ.civName,
            NotificationIcon.Trade,
        )
        ctx.civ.updateStatsForNextTurn()
        ctx.worldScreen.shouldUpdate = true
        rebuild()
        ctx.rebuildHeader()
    }

    private fun refuseIncoming(req: TradeRequest, partner: Civilization) {
        if (ctx.worldScreen?.canChangeState != true) return
        req.decline(ctx.civ)
        ctx.civ.tradeRequests.remove(req)
        partner.addNotification(
            "[${ctx.civ.civName}] has denied your trade request",
            NotificationCategory.Trade,
            ctx.civ.civName,
            NotificationIcon.Trade,
        )
        ctx.worldScreen.shouldUpdate = true
        rebuild()
        ctx.rebuildHeader()
    }

    private fun changeIncoming(req: TradeRequest, partner: Civilization) {
        if (ctx.worldScreen?.canChangeState != true) return
        ctx.civ.tradeRequests.remove(req)
        ctx.worldScreen.shouldUpdate = true
        ctx.overviewScreen.game.pushScreen {
            DiplomacyScreen(
                ctx.viewingPlayer,
                ctx.viewingPlayer.gameView.getForeignCivView(partner),
                req.trade,
            )
        }
    }

    private fun cancelOutgoing(req: TradeRequest, partner: Civilization) {
        if (ctx.worldScreen?.canChangeState != true) return
        partner.tradeRequests.remove(req)
        ctx.civ.cache.updateCivResources()
        ctx.civ.updateStatsForNextTurn()
        ctx.worldScreen.shouldUpdate = true
        rebuild()
        ctx.rebuildHeader()
    }

    /** Renders the deckled parchment image with a matching soft drop shadow behind it. */
    private class PaperSheetDrawable(private val region: TextureRegion) : BaseDrawable() {
        override fun draw(batch: Batch, x: Float, y: Float, width: Float, height: Float) {
            val packed = batch.packedColor
            val c = batch.color
            val sx = HudStyle.points(5f)
            val sy = HudStyle.points(8f)
            batch.setColor(0f, 0f, 0f, c.a * 0.45f)
            batch.draw(region, x + sx, y - sy, width, height)
            batch.packedColor = packed
            batch.draw(region, x, y, width, height)
        }
    }
}
