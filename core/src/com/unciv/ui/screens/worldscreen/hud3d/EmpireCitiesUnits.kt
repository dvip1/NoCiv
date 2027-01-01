package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.actions.Actions
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Scaling
import com.unciv.Constants
import com.unciv.GUI
import com.unciv.logic.battle.CityCombatant
import com.unciv.logic.city.City
import com.unciv.logic.city.CityFlags
import com.unciv.logic.map.HexMath
import com.unciv.logic.map.mapunit.MapUnit
import com.unciv.logic.map.mapunit.PossibleUpgrade
import com.unciv.logic.map.mapunit.UpgradeAvailability
import com.unciv.logic.map.mapunit.actions.UnitActionProblems
import com.unciv.models.UncivSound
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
import com.unciv.ui.components.input.onClick
import com.unciv.ui.components.input.onClickSuppressive
import com.unciv.ui.components.tilegroups.citybutton.CityTable
import com.unciv.ui.components.tilegroups.citybutton.DefenceTable
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.cityscreen.CityScreen
import com.unciv.ui.screens.pickerscreens.PromotionPickerScreen
import com.unciv.ui.screens.worldscreen.unit.actions.UiUnitActionType
import com.unciv.view.CityView
import com.unciv.view.isGrowing
import com.unciv.view.isStarving
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// ──────────────────────────────────────────────────────────────────────────────
// Cities page (`prototype/screens/empire/cities.js`)
// ──────────────────────────────────────────────────────────────────────────────

internal class CitiesEmpirePage(private val ctx: EmpirePageContext) : EmpirePage {
    override val title = "Cities"
    override val desk = Material.Leather

    private val root = Table().apply { top() }
    private var sortStat: Stat? = null
    private var scrollPane: Scroll? = null
    private val cityActors = HashMap<String, Actor>()
    /** Procedural terrain landscapes owned by this page (disposed in [dispose]). */
    private val generatedPictures = HashMap<String, Texture>()

    override fun side(): Actor {
        val cities = ctx.civ.cities
        if (cities.isEmpty()) return ctx.sideText("No cities".tr(hideIcons = true, hideStats = true))
        val cityWord = if (cities.size == 1) "1 city".tr(hideIcons = true, hideStats = true)
            else "[${cities.size}] cities".tr(hideIcons = true, hideStats = true)
        val citizens = cities.sumOf { it.population.population }
        val citizenWord = if (citizens == 1) "[1] citizen".tr(hideIcons = true, hideStats = true)
            else "[$citizens] citizens".tr(hideIcons = true, hideStats = true)
        return ctx.sideText("$cityWord, $citizenWord")
    }

    override fun build(): Actor {
        rebuildList()
        return root
    }

    override fun refresh() {
        pruneGeneratedTextures()
        rebuildList()
    }

    override fun select(selection: String) {
        val target = cityActors[selection] ?: return
        val scroll = scrollPane ?: return
        scroll.layout()
        scroll.scrollTo(target.x, target.y, target.width, target.height, false, true)
    }

    override fun dispose() {
        for (texture in generatedPictures.values) texture.dispose()
        generatedPictures.clear()
    }

    private fun pruneGeneratedTextures() {
        val liveIds = ctx.civ.cities.map { it.id }.toHashSet()
        val stale = generatedPictures.keys - liveIds
        for (id in stale) generatedPictures.remove(id)?.dispose()
    }

    private fun rebuildList() {
        val previousScrollY = scrollPane?.scrollY ?: 0f
        root.clearChildren()
        cityActors.clear()

        val cities = ctx.civ.cities
        if (cities.isEmpty()) {
            scrollPane = null
            val emptyBoard = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
                pad(ctx.p(28f), ctx.p(36f), ctx.p(28f), ctx.p(36f))
                add(HudStyle.label(
                    "No cities yet. Found one with a Settler.".tr(hideIcons = true, hideStats = true),
                    20f, HudStyle.woodText, translate = false
                )).center()
            }
            root.add(emptyBoard).expand().center()
            return
        }

        val ordered = sortStat?.let { stat ->
            cities.sortedWith(compareByDescending<City> { cityStatValue(it, stat) }.thenBy { it.name })
        } ?: cities

        val stageWidthPt = ctx.overviewScreen.stage.width / HudStyle.points(1f)
        val narrow = stageWidthPt < 1380f
        val compact = cities.size > 3
        val cardH = when {
            cities.size <= 2 -> 344f
            cities.size == 3 -> 236f
            else -> 212f
        }
        val outerPad = if (narrow) 12f else 18f
        val gap = if (compact) 16f else 18f

        val list = Table().apply {
            top()
            pad(ctx.p(outerPad), ctx.p(outerPad), ctx.p(outerPad), ctx.p(outerPad))
        }

        for ((index, city) in ordered.withIndex()) {
            val row = buildCityCard(city, cardH, compact, narrow)
            cityActors[city.name] = row
            cityActors[city.id] = row
            val cell = list.add(row).growX().height(ctx.p(cardH))
            if (index < ordered.lastIndex) cell.padBottom(ctx.p(gap))
            cell.row()
        }

        val scroll = Scroll(list)
        scrollPane = scroll
        root.add(scroll).grow().minSize(0f)
        if (previousScrollY > 0f) {
            scroll.layout()
            scroll.scrollY = previousScrollY.coerceIn(0f, scroll.maxY)
            scroll.updateVisualScroll()
        }
    }

    private fun buildCityCard(city: City, cardH: Float, compact: Boolean, narrow: Boolean): Board {
        val cityView = ctx.viewingPlayer.gameView.getCityView(city)
        val picW = when {
            narrow -> 340f
            compact -> 430f
            else -> 584f
        }
        val picH = cardH - 32f
        val yieldColW = if (narrow) 72f else 88f
        val rightW = if (narrow) 246f else 326f

        val board = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
            name = "empire-city-${city.name}"
            pad(ctx.p(16f))
            touchable = Touchable.enabled
        }

        // Left: framed picture + sculpted City Plaque
        board.add(buildCityPicture(city, cityView, picW, picH, compact)).size(ctx.p(picW), ctx.p(picH)).left()

        // Middle: city status/founded note + 6 sortable yields
        val middle = Table().apply {
            left().center()
            add(buildCityNoteRow(city)).left().padLeft(ctx.p(10f)).padBottom(ctx.p(if (compact) 8f else 12f)).row()
            add(buildYieldsRow(city, cityView, yieldColW, narrow)).left()
        }
        board.add(middle).growX().minWidth(0f).left()
            .padLeft(ctx.p(if (narrow) 12f else 22f))
            .padRight(ctx.p(if (narrow) 10f else 16f))

        // Right: active production ring or idle CTA
        board.add(buildWorkSlot(city, cityView, compact, narrow)).width(ctx.p(rightW)).growY().center()

        board.onClick(UncivSound.Paper) { openCity(city) }
        hoverCard(board, HoverSide.Below) { citySummaryCard(city, cityView) }
        return board
    }

    private fun buildCityPicture(city: City, cityView: CityView, widthPt: Float, heightPt: Float, compact: Boolean): Stack {
        val safeName = city.name.takeIf { '/' !in it && '\\' !in it && ".." !in it }
        val texture = safeName?.let { ctx.pictures["empire/$it.jpg"] }
            ?: generatedPictures.getOrPut(city.id) { paintCityLandscape(city) }

        val frame = Stack().apply {
            touchable = Touchable.disabled
            setSize(ctx.p(widthPt), ctx.p(heightPt))
        }
        frame.add(Table().apply {
            clip = true
            add(Image(TextureRegionDrawable(TextureRegion(texture)), Scaling.fill)).grow().pad(ctx.p(2f))
        })
        frame.add(Image(prototypePatch("picture") ?: PanelShape.BannerEdge.create()))

        // Sculpted City Plaque (DefenceTable + CityTable matching CityLabel in empire-cities.jpg)
        val plaqueHolder = Table().apply {
            touchable = Touchable.disabled
            top().padTop(ctx.p(if (compact) 10f else 18f))
            if (GUI.isWorldLoaded()) {
                add(DefenceTable(cityView, ctx.civ)).center().row()
                add(CityTable(cityView, forPopup = true)).center().row()
            } else {
                add(buildFallbackPlaque(city, cityView)).center().row()
            }
            val maxHp = cityView.getMaxHealth().coerceAtLeast(1)
            if (city.health < maxHp) {
                val frac = city.health.toFloat() / maxHp
                val tone = when {
                    frac > 0.6f -> Ring.Tone.Green
                    frac > 0.3f -> Ring.Tone.Amber
                    else -> Ring.Tone.Red
                }
                add(Bar(frac, tone)).width(ctx.p(154f)).height(ctx.p(8f)).padTop(ctx.p(5f))
            }
        }
        frame.add(plaqueHolder)
        return frame
    }

    private fun buildFallbackPlaque(city: City, cityView: CityView): Table {
        val enamel = Nation.enamelColor(ctx.civ.nation)
        val bg = ImageGetter.getWhiteDotDrawable().tint(enamel)
        return Table().apply {
            background = bg
            pad(ctx.p(4f), ctx.p(12f), ctx.p(4f), ctx.p(12f))
            add(HudStyle.label(city.population.population.tr(), 16f, HudStyle.text, medium = true, translate = false))
                .padRight(ctx.p(8f))
            if (city.isCapital()) {
                add(ImageGetter.getImage("OtherIcons/Capital")).size(ctx.p(14f)).padRight(ctx.p(4f))
            }
            val nameLabel = HudStyle.label(city.name.tr(hideIcons = true, hideStats = true), 16f, HudStyle.text, medium = true, translate = false).apply {
                setEllipsis(true)
            }
            add(nameLabel).maxWidth(ctx.p(140f)).padRight(ctx.p(8f))
            add(HudStyle.label(cityView.getDefendingStrength().tr(), 14.5f, HudStyle.woodQuiet, translate = false))
        }
    }

    private fun buildCityNoteRow(city: City): Table {
        val row = Table().apply { left() }
        val (noteText, noteColor) = when {
            city.isBeingRazed -> "Being razed".tr(hideIcons = true, hideStats = true) to HudStyle.bad
            city.isInResistance() -> "In resistance ([${city.getFlag(CityFlags.Resistance)}] turns)".tr(hideIcons = true, hideStats = true) to HudStyle.bad
            city.isPuppet -> "Puppet".tr(hideIcons = true, hideStats = true) to HudStyle.woodQuiet
            city.isCapital() -> "Your capital".tr(hideIcons = true, hideStats = true) to HudStyle.woodText
            city.turnAcquired > 0 && city.foundingCivObject != null && city.foundingCivObject != ctx.civ ->
                "Captured on turn [${city.turnAcquired}]".tr(hideIcons = true, hideStats = true) to HudStyle.woodText
            city.turnAcquired > 0 ->
                "Founded on turn [${city.turnAcquired}]".tr(hideIcons = true, hideStats = true) to HudStyle.woodText
            else ->
                "Strength [${CityCombatant(city).getDefendingStrength()}]".tr(hideIcons = true, hideStats = true) to HudStyle.woodText
        }
        val mainLabel = HudStyle.label(noteText, 18f, noteColor, translate = false).apply {
            setEllipsis(true)
            hoverIfCut(this)
        }
        row.add(mainLabel).left()

        if (city.isWeLoveTheKingDayActive()) {
            val turns = city.getFlag(CityFlags.WeLoveTheKing)
            val wltk = HudStyle.label(
                "We Love The King Day: [$turns] turns".tr(hideIcons = true, hideStats = true),
                15f, HudStyle.gold, translate = false
            )
            row.add(wltk).left().padLeft(ctx.p(18f))
        } else if (city.demandedResource.isNotEmpty()) {
            val resource = city.demandedResource
            val demand = Table().apply {
                touchable = Touchable.enabled
                pad(ctx.p(2f), ctx.p(6f), ctx.p(2f), ctx.p(6f))
                add(Thing.flat(Thing.Kind.Resource, resource, 18f, HudStyle.gold)).size(ctx.p(18f)).padRight(ctx.p(6f))
                add(HudStyle.label(
                    "Demanding [$resource]".tr(hideIcons = true, hideStats = true),
                    15f, HudStyle.woodQuiet, translate = false
                ))
                onClickSuppressive(UncivSound.Paper) {
                    ctx.showOneTimeNotification(ctx.gameInfo.getExploredResourcesNotification(ctx.civ, resource))
                }
                hover(this, "Show [$resource] on the map".tr(hideIcons = true, hideStats = true))
            }
            row.add(demand).left().padLeft(ctx.p(14f))
        }
        return row
    }

    private fun buildYieldsRow(city: City, cityView: CityView, colWidthPt: Float, narrow: Boolean): Table {
        val row = Table().apply { left() }
        val stats = buildList {
            add(Stat.Food)
            add(Stat.Production)
            add(Stat.Science)
            add(Stat.Gold)
            add(Stat.Culture)
            if (ctx.gameInfo.isReligionEnabled()) add(Stat.Faith)
        }
        val iconSize = if (narrow) 28f else 34f
        val textSize = if (narrow) 21f else 25f
        val hoverTint = ImageGetter.getWhiteDotDrawable().tint(Color.valueOf("#ffffff1a"))

        for (stat in stats) {
            val isSorted = sortStat == stat
            val value = cityStatValue(city, stat)
            val formatted = formatCityStat(stat, value)
            val valueColor = when {
                isSorted && value < 0 -> Color.valueOf("#8c281c")
                isSorted -> HudStyle.boneText
                value < 0 -> HudStyle.bad
                else -> HudStyle.woodText
            }
            val icon = YieldIcon.valueOf(stat.name)

            val backing = Image(if (isSorted) keyFace(KeyTone.Bone) else null).apply {
                touchable = Touchable.disabled
            }
            val content = Table().apply {
                touchable = Touchable.disabled
                center()
                add(Good(icon, iconSize)).size(ctx.p(iconSize)).padRight(ctx.p(if (narrow) 5f else 8f))
                add(HudStyle.label(formatted, textSize, valueColor, medium = true, translate = false))
            }

            val cellActor = Stack().apply {
                name = "empire-city-sort-${stat.name.lowercase()}"
                touchable = Touchable.enabled
                add(backing)
                add(content)
                if (!isSorted) {
                    addListener(object : InputListener() {
                        override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                            if (pointer == -1) backing.drawable = hoverTint
                        }
                        override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                            if (pointer == -1) backing.drawable = null
                        }
                    })
                }
                onClickSuppressive(UncivSound.Paper) {
                    sortStat = if (sortStat == stat) null else stat
                    rebuildList()
                }
                hoverCard(this) { cityYieldBreakdownCard(cityView, stat, formatted) }
            }
            row.add(cellActor).width(ctx.p(colWidthPt)).height(ctx.p(56f)).padRight(ctx.p(2f))
        }
        return row
    }

    private fun buildWorkSlot(city: City, cityView: CityView, compact: Boolean, narrow: Boolean): Table {
        val currentName = city.cityConstructions.currentConstructionName()
        val current: IConstruction? = if (currentName.isEmpty()) null else city.cityConstructions.getConstruction(currentName)
        val isIdle = current == null || current == PerpetualConstruction.Idle

        if (isIdle) {
            return Table().apply {
                center()
                add(HudStyle.label(
                    "Nothing is being built".tr(hideIcons = true, hideStats = true),
                    if (narrow) 18f else 20f, HudStyle.production, medium = true, translate = false
                )).center().row()
                val btn = Key("Choose production", KeyTone.Blue, large = !compact && !narrow) {
                    openCity(city)
                }.apply {
                    name = "empire-city-choose-${city.name}"
                    // Prevent tap from also bubbling to the parent city board (avoids duplicate click sound).
                    addListener(object : InputListener() {
                        override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
                            event?.stop()
                            return false
                        }
                    })
                }
                add(btn).center().padTop(ctx.p(12f))
            }
        }

        val ringSize = if (compact || narrow) 98f else 118f
        val nonPerp = current as? INonPerpetualConstruction
        val progress: Float
        val tone: Ring.Tone
        val turnsText: String
        val picture: String?
        val fallback = if (nonPerp != null) {
            val done = city.cityConstructions.getWorkDone(current.name)
            val cost = nonPerp.getProductionCost(ctx.civ, city).coerceAtLeast(1)
            progress = (done.toFloat() / cost).coerceIn(0f, 1f)
            tone = if (current is BaseUnit) Ring.Tone.Blue else Ring.Tone.Amber
            val turns = city.cityConstructions.turnsToConstruction(current.name)
            turnsText = when {
                turns > 999 -> Fonts.infinity.toString()
                turns == 1 -> "1 turn left".tr(hideIcons = true, hideStats = true)
                else -> "[$turns] turns left".tr(hideIcons = true, hideStats = true)
            }
            val kind = if (current is BaseUnit) Thing.Kind.Unit else Thing.Kind.Building
            picture = Thing.painting(kind, current.name)
            Thing.relief(kind, current.name) ?: ImageGetter.getDrawable(kind.icon(current.name))
        } else {
            progress = 1f
            tone = Ring.Tone.Gold
            turnsText = Fonts.infinity.toString()
            picture = null
            val statPath = "StatIcons/${current.name}"
            if (ImageGetter.imageExists(statPath)) ImageGetter.getDrawable(statPath)
            else Thing.relief(Thing.Kind.Other, "Timer") ?: ImageGetter.getDrawable("OtherIcons/Stop")
        }

        return Table().apply {
            left().center()
            touchable = Touchable.enabled
            add(Ring(picture, fallback, ringSize, progress, tone)).size(ctx.p(ringSize)).padRight(ctx.p(if (narrow) 12f else 18f))
            val words = Table().apply {
                left()
                val titleLabel = HudStyle.label(
                    current.name.tr(hideIcons = true, hideStats = true),
                    if (narrow) 19f else 22f, HudStyle.woodText, medium = true, translate = false
                ).apply {
                    setEllipsis(true)
                    hoverIfCut(this)
                }
                add(titleLabel).growX().minWidth(0f).left().row()
                add(HudStyle.label(turnsText, if (narrow) 15.5f else 17.5f, HudStyle.production, translate = false))
                    .left().padTop(ctx.p(4f))
            }
            add(words).growX().minWidth(0f).left()
            hoverCard(this, HoverSide.Left) { constructionCard(cityView, current, emptyList()) }
        }
    }

    private fun citySummaryCard(city: City, cityView: CityView): HoverCard {
        val pop = city.population.population
        val citizenWord = if (pop == 1) "[1] citizen".tr(hideIcons = true, hideStats = true)
            else "[$pop] citizens".tr(hideIcons = true, hideStats = true)
        val card = HoverCard(city.name.tr(hideIcons = true, hideStats = true), citizenWord)

        val growthNote = when {
            cityView.isInResistance() ->
                "In resistance ([${cityView.getFlag(CityFlags.Resistance)}] turns)".tr(hideIcons = true, hideStats = true) to true
            cityView.isStarving() -> {
                val turns = cityView.getNumTurnsToStarvation() ?: 1
                (if (turns == 1) "Starves in 1 turn" else "Starves in [$turns] turns").tr(hideIcons = true, hideStats = true) to true
            }
            cityView.isGrowing() -> {
                val turns = cityView.getNumTurnsToNewPopulation() ?: 1
                (if (turns == 1) "Grows in 1 turn" else "Grows in [$turns] turns").tr(hideIcons = true, hideStats = true) to false
            }
            else -> "Stops growing".tr(hideIcons = true, hideStats = true) to false
        }
        card.note(growthNote.first, isBad = growthNote.second)

        card.fact(Symbol("shield", 20f, "StatIcons/Strength"), "Strength".tr(hideIcons = true, hideStats = true),
            cityView.getDefendingStrength().tr())
        card.fact(Good(YieldIcon.Heart, 20f), "Health".tr(hideIcons = true, hideStats = true),
            "${city.health.tr()} / ${cityView.getMaxHealth().tr()}")

        val happiness = city.cityStats.happinessList.values.sum().roundToInt()
        card.fact(Good(YieldIcon.Happiness, 20f), "Happiness".tr(hideIcons = true, hideStats = true),
            happiness.toStringSigned(), if (happiness < 0) HudStyle.bad else HudStyle.happiness)

        city.getGarrison()?.let { garrison ->
            card.fact(Symbol("warrior", 20f, "StatIcons/Strength"), "Garrisoned unit".tr(hideIcons = true, hideStats = true),
                garrison.displayName().tr(hideIcons = true, hideStats = true))
        }

        if (ctx.gameInfo.isReligionEnabled()) {
            city.religion.getMajorityReligion()?.let { religion ->
                card.fact(Thing.flat(Thing.Kind.Religion, religion.getIconName(), 20f),
                    "Religion".tr(hideIcons = true, hideStats = true),
                    religion.getReligionDisplayName().tr(hideIcons = true, hideStats = true))
            }
        }

        if (city.isWeLoveTheKingDayActive()) {
            val turns = city.getFlag(CityFlags.WeLoveTheKing)
            card.words("We Love The King Day: [$turns] turns".tr(hideIcons = true, hideStats = true))
        } else if (city.demandedResource.isNotEmpty()) {
            card.words("Demanding [${city.demandedResource}]".tr(hideIcons = true, hideStats = true))
        }
        return card
    }

    private fun cityYieldBreakdownCard(cityView: CityView, stat: Stat, total: String): HoverCard {
        val heading = when (stat) {
            Stat.Food -> "Food left over each turn"
            Stat.Production -> "Production each turn"
            Stat.Science -> "Science each turn"
            Stat.Gold -> "Gold each turn"
            Stat.Culture -> "Culture each turn"
            Stat.Faith -> "Faith each turn"
            Stat.Happiness -> "Happiness"
        }.tr(hideIcons = true, hideStats = true)
        val card = HoverCard(heading, total)
        for ((source, stats) in cityView.getFinalStatList()) {
            if (abs(stats[stat]) >= 0.05f) {
                card.fact(null, source.tr(hideIcons = true, hideStats = true), signed(stats[stat]))
            }
        }
        return card
    }

    private fun cityStatValue(city: City, stat: Stat): Int =
        if (stat == Stat.Food) city.foodForNextTurn()
        else city.cityStats.currentCityStats[stat].roundToInt()

    private fun formatCityStat(stat: Stat, value: Int): String = when {
        value < 0 -> "−${(-value).tr()}"
        stat == Stat.Food && value > 0 -> "+${value.tr()}"
        else -> value.tr()
    }

    private fun openCity(city: City) {
        if (ctx.overviewScreen.game.screen !== ctx.overviewScreen) return
        val cityView = ctx.viewingPlayer.gameView.getCityView(city)
        ctx.overviewScreen.game.pushScreen { CityScreen(cityView) }
    }

    /**
     * Paints a warm, zoomed cartographic portrait around [city] for cities that do not have
     * a pre-rendered scene image. Strictly respects fog of war (`hasExplored` / `isSpectator`).
     */
    private fun paintCityLandscape(city: City): Texture {
        val widthPx = 260
        val heightPx = 150
        val pixmap = Pixmap(widthPx, heightPx, Pixmap.Format.RGBA8888)

        fun grainAt(px: Int, py: Int): Float {
            val s = sin(px * 0.27 + py * 0.41) * 43758.5453
            return ((s - floor(s)).toFloat() - 0.5f) * 14f
        }

        // Warm aged parchment base
        for (py in 0 until heightPx) {
            val v = py.toFloat() / heightPx
            for (px in 0 until widthPx) {
                val u = px.toFloat() / widthPx
                val vig = 1f - 0.30f * ((u - 0.5f) * (u - 0.5f) + (v - 0.5f) * (v - 0.5f)) * 4f
                val g = grainAt(px, py)
                val r = ((118f + g) * vig).roundToInt().coerceIn(0, 255)
                val gr = ((108f + g * 0.9f) * vig).roundToInt().coerceIn(0, 255)
                val b = ((88f + g * 0.7f) * vig).roundToInt().coerceIn(0, 255)
                pixmap.drawPixel(px, py, (r shl 24) or (gr shl 16) or (b shl 8) or 0xFF)
            }
        }

        val center = city.getCenterTile()
        val centerWorld = HexMath.hex2WorldCoords(center.position)
        val scale = widthPx / 7.2f
        val hexR = scale * 0.63f
        val cx = widthPx / 2f
        val cy = heightPx * 0.54f
        val civ = ctx.civ

        data class HexCell(
            val sx: Float,
            val sy: Float,
            val explored: Boolean,
            val rgb: IntArray,
            val forest: Boolean,
            val mountain: Boolean,
            val river: Boolean,
            val isThisCity: Boolean,
            val borderColor: Color?,
        )

        val cells = ArrayList<HexCell>()
        center.forEachTileInDistance(4) { tile ->
            val world = HexMath.hex2WorldCoords(tile.position)
            val sx = (world.x - centerWorld.x) * scale * 0.58f + cx
            val sy = cy - (world.y - centerWorld.y) * scale * 0.58f
            if (sx < -hexR * 2 || sx > widthPx + hexR * 2 || sy < -hexR * 2 || sy > heightPx + hexR * 2) return@forEachTileInDistance

            val explored = civ.isSpectator || civ.hasExplored(tile)
            if (!explored) {
                cells.add(HexCell(sx, sy, false, intArrayOf(114, 104, 86), false, false, false, false, null))
                return@forEachTileInDistance
            }

            val base = tile.baseTerrain
            val rgb = when (base) {
                "Ocean" -> intArrayOf(38, 63, 82)
                "Coast", "Lakes" -> intArrayOf(64, 98, 114)
                "Snow" -> intArrayOf(196, 200, 194)
                "Tundra" -> intArrayOf(124, 132, 116)
                "Desert" -> intArrayOf(178, 160, 116)
                "Plains" -> intArrayOf(144, 138, 92)
                "Grassland" -> intArrayOf(102, 126, 74)
                else -> {
                    val c = tile.getBaseTerrain().getColor()
                    intArrayOf(
                        (c.r * 165f + 35f).roundToInt(),
                        (c.g * 165f + 35f).roundToInt(),
                        (c.b * 155f + 28f).roundToInt()
                    )
                }
            }
            val forest = tile.terrainFeatures.any { it.contains("Forest") || it.contains("Jungle") }
            val mountain = base == "Mountain" || (tile.isImpassible() && base.contains("Mountain"))
            if (tile.isHill()) {
                rgb[0] = (rgb[0] * 0.90f + 14f).roundToInt()
                rgb[1] = (rgb[1] * 0.88f + 12f).roundToInt()
                rgb[2] = (rgb[2] * 0.84f + 10f).roundToInt()
            }
            if (forest) {
                rgb[0] = (rgb[0] * 0.74f + 10f).roundToInt()
                rgb[1] = (rgb[1] * 0.84f + 12f).roundToInt()
                rgb[2] = (rgb[2] * 0.70f + 8f).roundToInt()
            }
            val owner = tile.getOwner()
            val border = if (owner != null && (civ.isSpectator || owner == civ || civ.knows(owner))) {
                Nation.enamelColor(owner.nation)
            } else null

            cells.add(HexCell(sx, sy, true, rgb, forest, mountain, tile.isAdjacentToRiver(), tile == center, border))
        }

        cells.sortBy { it.sy }
        val innerR = hexR * 0.8660254f

        for (t in cells) {
            val x0 = max(0, (t.sx - hexR - 1).toInt())
            val x1 = min(widthPx - 1, (t.sx + hexR + 1).toInt())
            val y0 = max(0, (t.sy - hexR - 1).toInt())
            val y1 = min(heightPx - 1, (t.sy + hexR + 1).toInt())
            for (py in y0..y1) {
                val dy = abs(py - t.sy)
                if (dy > hexR) continue
                val v = py.toFloat() / heightPx
                for (px in x0..x1) {
                    val dx = abs(px - t.sx)
                    val hDist = max(dx, dx * 0.5f + dy * 0.8660254f)
                    if (hDist > innerR) continue
                    val edgeFactor = hDist / innerR
                    val u = px.toFloat() / widthPx
                    val vig = 1f - 0.28f * ((u - 0.5f) * (u - 0.5f) + (v - 0.5f) * (v - 0.5f)) * 4f
                    val shade = (1f + ((t.sy - py) / hexR) * 0.09f + ((t.sx - px) / hexR) * 0.05f) * vig
                    val g = grainAt(px, py)
                    var r = (t.rgb[0] + g) * shade
                    var gr = (t.rgb[1] + g * 0.9f) * shade
                    var b = (t.rgb[2] + g * 0.75f) * shade

                    if (t.explored && t.borderColor != null) {
                        if (edgeFactor > 0.86f) {
                            r = r * 0.35f + 220f * 0.45f + t.borderColor.r * 255f * 0.20f
                            gr = gr * 0.35f + 190f * 0.45f + t.borderColor.g * 255f * 0.20f
                            b = b * 0.35f + 110f * 0.45f + t.borderColor.b * 255f * 0.20f
                        } else {
                            r = r * 0.92f + t.borderColor.r * 255f * 0.08f
                            gr = gr * 0.92f + t.borderColor.g * 255f * 0.08f
                            b = b * 0.92f + t.borderColor.b * 255f * 0.08f
                        }
                    }
                    if (edgeFactor > 0.94f) {
                        val dim = if (t.explored) 0.74f else 0.88f
                        r *= dim; gr *= dim; b *= dim
                    }
                    pixmap.drawPixel(
                        px, py,
                        (r.roundToInt().coerceIn(0, 255) shl 24) or
                            (gr.roundToInt().coerceIn(0, 255) shl 16) or
                            (b.roundToInt().coerceIn(0, 255) shl 8) or 0xFF
                    )
                }
            }

            if (!t.explored) continue

            if (t.river) {
                pixmap.setColor(0.28f, 0.44f, 0.52f, 0.75f)
                pixmap.drawLine(
                    (t.sx - innerR * 0.6f).roundToInt(), (t.sy + innerR * 0.35f).roundToInt(),
                    (t.sx + innerR * 0.55f).roundToInt(), (t.sy - innerR * 0.45f).roundToInt()
                )
            }

            if (t.forest && !t.isThisCity) {
                val tr = max(2, (hexR * 0.19f).roundToInt())
                val offsets = arrayOf(-0.34f to -0.14f, 0.28f to -0.22f, -0.06f to 0.24f, 0.30f to 0.16f)
                for ((ox, oy) in offsets) {
                    val tx = (t.sx + ox * hexR).roundToInt()
                    val ty = (t.sy + oy * hexR).roundToInt()
                    pixmap.setColor(0.14f, 0.24f, 0.11f, 0.85f)
                    pixmap.fillCircle(tx, ty + 1, tr)
                    pixmap.setColor(0.24f, 0.36f, 0.17f, 0.90f)
                    pixmap.fillCircle(tx - 1, ty - 1, max(1, (tr * 0.78f).roundToInt()))
                }
            }

            if (t.mountain) {
                val mw = (hexR * 0.44f).roundToInt()
                val mh = (hexR * 0.54f).roundToInt()
                val bx = t.sx.roundToInt()
                val by = (t.sy + hexR * 0.22f).roundToInt()
                pixmap.setColor(0.36f, 0.34f, 0.30f, 1f)
                pixmap.fillTriangle(bx - mw, by, bx, by - mh, bx + mw, by)
                pixmap.setColor(0.55f, 0.53f, 0.48f, 1f)
                pixmap.fillTriangle(bx - mw, by, bx, by - mh, bx, by)
                pixmap.setColor(0.80f, 0.78f, 0.74f, 1f)
                pixmap.fillTriangle(bx - mw / 3, by - (mh * 2) / 3, bx, by - mh, bx + mw / 3, by - (mh * 2) / 3)
            }

            if (t.isThisCity) {
                drawMiniatureSettlement(pixmap, t.sx.roundToInt(), t.sy.roundToInt(), hexR, city.population.population)
            }
        }

        val texture = Texture(pixmap, true).apply {
            setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear)
        }
        pixmap.dispose()
        return texture
    }

    private fun drawMiniatureSettlement(pixmap: Pixmap, cx: Int, cy: Int, hexR: Float, population: Int) {
        val houses = population.coerceIn(2, 9)
        val spread = hexR * 0.52f
        val spots = arrayOf(
            0f to 0f, -0.58f to 0.28f, 0.56f to 0.24f, -0.46f to -0.34f, 0.48f to -0.30f,
            -0.86f to -0.02f, 0.84f to -0.04f, 0.04f to 0.54f, -0.06f to -0.56f
        )
        for (i in houses - 1 downTo 0) {
            val (ox, oy) = spots[i]
            val hx = (cx + ox * spread).roundToInt()
            val hy = (cy + oy * spread * 0.75f).roundToInt()
            val w = if (i == 0) max(7, (hexR * 0.28f).roundToInt()) else max(5, (hexR * 0.20f).roundToInt())
            val h = if (i == 0) max(6, (hexR * 0.22f).roundToInt()) else max(4, (hexR * 0.16f).roundToInt())
            // Shadow
            pixmap.setColor(0.10f, 0.08f, 0.06f, 0.65f)
            pixmap.fillRectangle(hx - w / 2 + 2, hy - h / 2 + 2, w, h)
            // Warm clay wall
            pixmap.setColor(0.76f, 0.67f, 0.54f, 1f)
            pixmap.fillRectangle(hx - w / 2, hy - h / 2, w, h)
            // Terracotta roof
            pixmap.setColor(0.68f, 0.34f, 0.21f, 1f)
            pixmap.fillTriangle(hx - w / 2 - 1, hy - h / 2, hx, hy - h / 2 - max(3, h / 2), hx + w / 2 + 1, hy - h / 2)
        }
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// Units page (`prototype/screens/empire/units.js`)
// ──────────────────────────────────────────────────────────────────────────────

internal class UnitsEmpirePage(private val ctx: EmpirePageContext) : EmpirePage {
    override val title = "Units"
    override val desk = Material.Leather

    private val root = Table().apply { top() }
    private var railsScroll: Scroll? = null
    private val unitActors = HashMap<Int, Actor>()

    override fun side(): Actor {
        val units = ctx.civ.units.getCivUnits().toList()
        if (units.isEmpty()) return ctx.sideText("No units".tr(hideIcons = true, hideStats = true))
        val totalWord = if (units.size == 1) "1 unit".tr(hideIcons = true, hideStats = true)
            else "[${units.size}] units".tr(hideIcons = true, hideStats = true)
        val waiting = units.count { it.due && it.isIdle() }
        if (waiting == 0) return ctx.sideText(totalWord)
        val waitWord = if (waiting == 1) "1 needs orders".tr(hideIcons = true, hideStats = true)
            else "[$waiting] need orders".tr(hideIcons = true, hideStats = true)
        return ctx.sideText("$totalWord, $waitWord")
    }

    override fun build(): Actor {
        rebuild()
        return root
    }

    override fun refresh() {
        rebuild()
    }

    override fun select(selection: String) {
        val id = selection.toIntOrNull() ?: return
        val actor = unitActors[id] ?: return
        val scroll = railsScroll ?: return
        scroll.layout()
        // Map actor position inside the scrolled rails table
        val container = scroll.actor
        var x = actor.x
        var y = actor.y
        var p = actor.parent
        while (p != null && p !== container) {
            x += p.x
            y += p.y
            p = p.parent
        }
        scroll.scrollTo(x, y, actor.width, actor.height, false, true)
        actor.clearActions()
        actor.color.a = 1f
        actor.addAction(Actions.repeat(3, Actions.sequence(Actions.alpha(0.35f, 0.16f), Actions.alpha(1f, 0.16f))))
    }

    private fun rebuild() {
        val previousScrollY = railsScroll?.scrollY ?: 0f
        root.clearChildren()
        unitActors.clear()

        val allUnits = ctx.civ.units.getCivUnits().toList()
        val stageWidthPt = ctx.overviewScreen.stage.width / HudStyle.points(1f)
        val narrow = stageWidthPt < 1380f
        val availW = (stageWidthPt - 84f).coerceAtLeast(800f)

        val upgradeEntries = gatherUpgrades(allUnits)
        val twoUpgradeRows = upgradeEntries.size > 2
        val bottomBoardH = if (twoUpgradeRows) 196f else 172f

        // Upper area: units hanging on brass rails inside a vertical Scroll
        if (allUnits.isEmpty()) {
            railsScroll = null
            val emptyBoard = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
                pad(ctx.p(24f), ctx.p(34f), ctx.p(24f), ctx.p(34f))
                add(HudStyle.label(
                    "No units yet. Train one in a city.".tr(hideIcons = true, hideStats = true),
                    20f, HudStyle.woodText, translate = false
                )).center()
            }
            root.add(emptyBoard).expand().center().row()
        } else {
            val railsTable = buildRailsContent(allUnits, availW)
            val scroll = Scroll(railsTable)
            railsScroll = scroll
            root.add(scroll).grow().minSize(0f).row()
            if (previousScrollY > 0f) {
                scroll.layout()
                scroll.scrollY = previousScrollY.coerceIn(0f, scroll.maxY)
                scroll.updateVisualScroll()
            }
        }

        // Fixed bottom walnut Board: Supply peg gauge (left) + Upgrades rail (right)
        val bottomBoard = buildBottomBoard(allUnits, upgradeEntries, twoUpgradeRows, narrow)
        root.add(bottomBoard).growX().height(ctx.p(bottomBoardH))
            .pad(ctx.p(8f), ctx.p(16f), ctx.p(10f), ctx.p(16f))
    }

    private data class RailChunk(val title: String?, val units: List<MapUnit>)
    private data class RailRow(val chunks: List<RailChunk>)

    private fun buildRailsContent(allUnits: List<MapUnit>, availW: Float): Table {
        val groups = groupUnits(allUnits)
        val useRelief = allUnits.size > 8 || allUnits.any { Thing.painting(Thing.Kind.Unit, it.name) == null }

        val portraitSize: Float
        val groupGap: Float
        val cellW: Float
        val cordH: Float
        val wordsH: Float

        if (!useRelief) {
            portraitSize = if (allUnits.size <= 5 && availW >= 1300f) 106f else 92f
            groupGap = 18f
            val idealCell = if (allUnits.size <= 5) 276f else 206f
            cellW = min(
                idealCell,
                ((availW - (groups.size - 1) * groupGap) / allUnits.size.coerceAtLeast(1)).coerceAtLeast(172f)
            )
            cordH = if (portraitSize >= 100f) 42f else 28f
            wordsH = 98f
        } else {
            portraitSize = if (availW >= 1300f) 90f else 78f
            groupGap = 22f
            cellW = if (availW >= 1300f) 182f else 166f
            cordH = 22f
            wordsH = 74f
        }

        val rows = packRailRows(groups, availW, cellW, groupGap)
        val rowH = 27f + cordH + portraitSize + 14f + wordsH + 10f
        val singleRowSpacious = rows.size == 1 && !useRelief

        return Table().apply {
            top()
            pad(
                ctx.p(if (singleRowSpacious) 78f else 18f),
                ctx.p(16f),
                ctx.p(12f),
                ctx.p(16f)
            )
            for ((index, railRow) in rows.withIndex()) {
                val rowGroup = buildRailRowActor(railRow, availW, rowH, cellW, groupGap, portraitSize, cordH, wordsH, useRelief)
                val cell = add(rowGroup).size(ctx.p(availW), ctx.p(rowH)).center()
                if (index < rows.lastIndex) cell.padBottom(ctx.p(12f))
                cell.row()
            }
        }
    }

    private fun groupUnits(units: List<MapUnit>): List<Pair<String, List<MapUnit>>> {
        fun isScout(u: MapUnit) = u.baseUnit.unitType.equals("Scout", ignoreCase = true) ||
            u.baseUnit.name.equals("Scout", ignoreCase = true)

        val unitComparator = compareBy<MapUnit>(
            { !(it.due && it.isIdle()) },
            { !it.promotions.canBePromoted() },
            { -max(it.baseUnit.strength, it.baseUnit.rangedStrength) },
            { it.displayName() },
            { it.id }
        )

        val scouts = units.filter { it.isMilitary() && isScout(it) }.sortedWith(unitComparator)
        val shipsAndPlanes = units.filter { it.isMilitary() && (it.baseUnit.isWaterUnit || it.baseUnit.isAirUnit()) }.sortedWith(unitComparator)
        val soldiers = units.filter { it.isMilitary() && !isScout(it) && !it.baseUnit.isWaterUnit && !it.baseUnit.isAirUnit() }.sortedWith(unitComparator)
        val civilians = units.filter { !it.isMilitary() }.sortedWith(unitComparator)

        val civilianTitle = if (civilians.any { it.isGreatPerson() } || civilians.any { !it.name.equals("Worker", ignoreCase = true) })
            "Workers and great people" else "Workers"

        return buildList {
            if (soldiers.isNotEmpty()) add("Soldiers" to soldiers)
            if (scouts.isNotEmpty()) add("Scouts" to scouts)
            if (shipsAndPlanes.isNotEmpty()) add("Ships and planes" to shipsAndPlanes)
            if (civilians.isNotEmpty()) add(civilianTitle to civilians)
        }
    }

    private fun packRailRows(
        groups: List<Pair<String, List<MapUnit>>>,
        availW: Float,
        cellW: Float,
        groupGap: Float
    ): List<RailRow> {
        val maxCols = max(1, floor(availW / cellW).toInt())
        val rows = ArrayList<RailRow>()
        var current = ArrayList<RailChunk>()
        var usedW = 0f

        for ((title, list) in groups) {
            val slices = list.chunked(maxCols)
            for ((sliceIdx, slice) in slices.withIndex()) {
                val chunk = RailChunk(if (sliceIdx == 0) title else null, slice)
                val chunkW = slice.size * cellW
                val needed = if (current.isEmpty()) chunkW else groupGap + chunkW
                if (current.isNotEmpty() && usedW + needed > availW + 1f) {
                    rows.add(RailRow(current))
                    current = ArrayList()
                    usedW = 0f
                }
                if (current.isNotEmpty()) usedW += groupGap
                current.add(chunk)
                usedW += chunkW
            }
        }
        if (current.isNotEmpty()) rows.add(RailRow(current))
        return rows
    }

    private fun buildRailRowActor(
        railRow: RailRow,
        availW: Float,
        rowH: Float,
        cellW: Float,
        groupGap: Float,
        portraitSize: Float,
        cordH: Float,
        wordsH: Float,
        useRelief: Boolean
    ): Group {
        val rowPxW = ctx.p(availW)
        val rowPxH = ctx.p(rowH)
        val group = Group().apply {
            isTransform = false
            setSize(rowPxW, rowPxH)
        }

        val railY = rowPxH - ctx.p(27f)
        val railH = ctx.p(12f)
        val rail = BrassRail().apply { setBounds(0f, railY, rowPxW, railH) }
        group.addActor(rail)

        // Precompute starting x of each chunk so nameplates know how much width they have before the next plate
        val chunkStarts = FloatArray(railRow.chunks.size)
        var cursorPt = 12f
        for (i in railRow.chunks.indices) {
            chunkStarts[i] = cursorPt
            cursorPt += railRow.chunks[i].units.size * cellW + groupGap
        }

        val portraitTopY = railY - ctx.p(cordH)
        val portraitBottomY = portraitTopY - ctx.p(portraitSize)

        // Units + cords (behind nameplates, below the rail)
        for ((chunkIdx, chunk) in railRow.chunks.withIndex()) {
            val basePt = chunkStarts[chunkIdx]
            for ((uIdx, unit) in chunk.units.withIndex()) {
                val cellX = ctx.p(basePt + uIdx * cellW)
                val centerX = cellX + ctx.p(cellW / 2f)

                // Thin vertical brass cord connecting the rail to the circular unit token
                val cordW = ctx.p(3.5f)
                val cordBottom = portraitTopY - ctx.p(4f)
                val cordTop = railY + ctx.p(4f)
                val cord = BrassCord().apply {
                    setBounds(centerX - cordW / 2f, cordBottom, cordW, (cordTop - cordBottom).coerceAtLeast(0f))
                }
                group.addActor(cord)

                val token = buildUnitToken(unit, cellW, portraitSize, portraitTopY, portraitBottomY, wordsH, useRelief)
                token.setPosition(cellX, 0f)
                group.addActor(token)
                unitActors[unit.id] = token
            }
        }

        // Brass engraved Nameplates mounted ON TOP of the rail
        val nameplateY = rowPxH - ctx.p(40f)
        val nameplateH = ctx.p(38f)
        var prevPlateRight = 0f
        for ((chunkIdx, chunk) in railRow.chunks.withIndex()) {
            val heading = chunk.title ?: continue
            val startPt = chunkStarts[chunkIdx]
            val plate = Nameplate(heading).apply { touchable = Touchable.disabled }
            plate.pack()
            val maxRightPt = if (chunkIdx + 1 < railRow.chunks.size) chunkStarts[chunkIdx + 1] - 10f else availW - 4f
            val naturalW = max(plate.prefWidth + ctx.p(14f), ctx.p(92f))
            val desiredW = naturalW.coerceAtMost(ctx.p((maxRightPt - startPt).coerceAtLeast(92f)))
            var plateX = ctx.p(startPt)
            if (chunkIdx == railRow.chunks.lastIndex && plateX + naturalW > rowPxW - ctx.p(4f)) {
                val shiftedX = (rowPxW - naturalW - ctx.p(4f)).coerceAtLeast(prevPlateRight + ctx.p(8f))
                val availWFinal = (rowPxW - shiftedX - ctx.p(4f)).coerceAtLeast(ctx.p(100f))
                plate.setBounds(shiftedX, nameplateY, naturalW.coerceAtMost(availWFinal), nameplateH)
                prevPlateRight = shiftedX + naturalW.coerceAtMost(availWFinal)
            } else {
                plate.setBounds(plateX, nameplateY, desiredW, nameplateH)
                prevPlateRight = plateX + desiredW
            }
            group.addActor(plate)
        }

        return group
    }

    private fun buildUnitToken(
        unit: MapUnit,
        cellW: Float,
        portraitSize: Float,
        portraitTopY: Float,
        portraitBottomY: Float,
        wordsH: Float,
        useRelief: Boolean
    ): Group {
        val cellPxW = ctx.p(cellW)
        val portraitPx = ctx.p(portraitSize)
        val waits = unit.due && unit.isIdle()
        val canPromote = unit.promotions.canBePromoted()
        val wounded = unit.health < 100

        val holder = Group().apply {
            name = "empire-unit-${unit.name}-${unit.id}"
            isTransform = false
            touchable = Touchable.enabled
            setSize(cellPxW, portraitTopY + ctx.p(10f))
        }

        val portraitX = (cellPxW - portraitPx) / 2f

        // Subtle warm highlight halo shown on pointer hover
        val hoverHalo = Image(ImageGetter.getCircleDrawable()).apply {
            color = Color.valueOf("#f2e3bc2a")
            isVisible = false
            touchable = Touchable.disabled
            val pad = ctx.p(4f)
            setBounds(portraitX - pad, portraitBottomY - pad, portraitPx + pad * 2f, portraitPx + pad * 2f)
        }
        holder.addActor(hoverHalo)

        val portrait: Actor = if (useRelief) {
            Thing.reliefActor(Thing.Kind.Unit, unit.name, portraitSize)
        } else {
            val painting = Thing.painting(Thing.Kind.Unit, unit.name)
            val fallback = ImageGetter.getDrawable(Thing.Kind.Unit.icon(unit.name))
            Round(painting, fallback, portraitSize)
        }.apply {
            touchable = Touchable.disabled
            setBounds(portraitX, portraitBottomY, portraitPx, portraitPx)
        }
        holder.addActor(portrait)

        // Waiting / needs orders blue alert disc at top-right
        if (waits) {
            val badgeSize = ctx.p(if (useRelief) 30f else 34f)
            val alertDrawable = InterfaceArt.icon("discs/alert-blue") ?: ImageGetter.getDrawable("OtherIcons/ExclamationMark")
            val alert = Image(alertDrawable, Scaling.fit).apply {
                touchable = Touchable.disabled
                setBounds(
                    portraitX + portraitPx * 0.70f,
                    portraitTopY - badgeSize * 0.76f,
                    badgeSize,
                    badgeSize
                )
            }
            holder.addActor(alert)
        }

        // Promotion ready star badge at top-left (clickable directly to PromotionPickerScreen)
        if (canPromote) {
            val promoSize = ctx.p(24f)
            val promoBadge = Stack().apply {
                touchable = Touchable.enabled
                setBounds(portraitX - ctx.p(2f), portraitTopY - promoSize * 0.80f, promoSize, promoSize)
                add(Image(ImageGetter.getCircleDrawable()).apply { color = Color.valueOf("#b09a6c") })
                add(Table().apply {
                    add(Image(ImageGetter.getCircleDrawable()).apply { color = Color.valueOf("#1b2128") })
                        .grow().pad(ctx.p(1.5f))
                })
                add(Table().apply {
                    add(Image(ImageGetter.getDrawable("OtherIcons/Star"), Scaling.fit).apply {
                        color = HudStyle.gold
                    }).size(promoSize * 0.65f)
                })
                onClickSuppressive(UncivSound.Paper) { openPromotions(unit) }
                hover(this, "Ready for a promotion".tr(hideIcons = true, hideStats = true))
            }
            holder.addActor(promoBadge)
        }

        // Health bar right below token when wounded
        if (wounded) {
            val barW = portraitPx * 0.72f
            val barH = ctx.p(9f)
            val tone = when {
                unit.health > 60 -> Ring.Tone.Green
                unit.health > 30 -> Ring.Tone.Amber
                else -> Ring.Tone.Red
            }
            val bar = Bar(unit.health / 100f, tone).apply {
                setBounds((cellPxW - barW) / 2f, portraitBottomY - ctx.p(11f), barW, barH)
            }
            holder.addActor(bar)
        }

        // Text block below portrait: name, status, location, and early-game strength/moves
        val statusInfo = describeUnitStatus(unit, waits, canPromote)
        val locationText = describeUnitLocation(unit)
        val wordsTop = portraitBottomY - ctx.p(if (wounded) 14f else 8f)
        val wordsPxH = ctx.p(wordsH)
        val wordsTable = Table().apply {
            top()
            touchable = Touchable.disabled
            setBounds(ctx.p(4f), (wordsTop - wordsPxH).coerceAtLeast(0f), cellPxW - ctx.p(8f), wordsPxH)

            val nameLabel = HudStyle.label(
                unit.displayName().tr(hideIcons = true, hideStats = true),
                if (useRelief) 15.5f else 18f, HudStyle.woodText, medium = true, translate = false
            ).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }
            add(nameLabel).growX().minWidth(0f).center().row()

            val statusLabel = HudStyle.label(
                statusInfo.first,
                if (useRelief) 14.5f else 15.5f,
                statusInfo.second,
                medium = waits,
                translate = false
            ).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }
            add(statusLabel).growX().minWidth(0f).center().padTop(ctx.p(1f)).row()

            if (locationText.isNotEmpty()) {
                val whereLabel = HudStyle.label(locationText, 14.5f, HudStyle.woodQuiet, translate = false).apply {
                    setAlignment(Align.center)
                    setEllipsis(true)
                }
                add(whereLabel).growX().minWidth(0f).center().padTop(ctx.p(1f)).row()
            }

            if (!useRelief) {
                val statsRow = Table().apply { center() }
                val combatStrength = max(unit.baseUnit.strength, unit.baseUnit.rangedStrength)
                if (combatStrength > 0) {
                    val iconName = if (unit.baseUnit.rangedStrength > unit.baseUnit.strength) "archer" else "shield"
                    val fallback = if (unit.baseUnit.rangedStrength > unit.baseUnit.strength) "StatIcons/RangedStrength" else "StatIcons/Strength"
                    statsRow.add(Symbol(iconName, 16f, fallback)).size(ctx.p(16f)).padRight(ctx.p(5f))
                    statsRow.add(HudStyle.label(combatStrength.tr(), 16f, HudStyle.woodText, translate = false))
                        .padRight(ctx.p(14f))
                }
                statsRow.add(Symbol("steps", 16f, "StatIcons/Movement")).size(ctx.p(16f)).padRight(ctx.p(5f))
                statsRow.add(HudStyle.label(unit.getMovementString().replace("/", " / "), 16f, HudStyle.woodText, translate = false))
                add(statsRow).center().padTop(ctx.p(6f))
            }
        }
        holder.addActor(wordsTable)

        holder.addListener(object : InputListener() {
            override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                if (pointer == -1) hoverHalo.isVisible = true
            }
            override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                if (pointer == -1) hoverHalo.isVisible = false
            }
        })
        holder.onClick(UncivSound.Paper) { jumpToUnit(unit) }
        hoverCard(holder, HoverSide.Right) { unitHoverCard(unit, locationText, statusInfo.first) }
        return holder
    }

    private fun describeUnitStatus(unit: MapUnit, waits: Boolean, canPromote: Boolean): Pair<String, Color> {
        if (waits) return "Needs orders".tr(hideIcons = true, hideStats = true) to HudStyle.science
        if (unit.isFortifyingUntilHealed() || unit.isSleepingUntilHealed()) {
            val heal = unit.getHealAmountForCurrentTile()
            if (heal > 0 && unit.health < 100) {
                val turns = ceil((100 - unit.health).toDouble() / heal).toInt().coerceAtLeast(1)
                val text = if (turns == 1) "Heals, 1 turn" else "Heals, [$turns] turns"
                return text.tr(hideIcons = true, hideStats = true) to HudStyle.woodText
            }
            return "Healing".tr(hideIcons = true, hideStats = true) to HudStyle.woodText
        }
        if (unit.isFortified()) return "Fortified".tr(hideIcons = true, hideStats = true) to HudStyle.woodText
        if (unit.isGuarding()) return "Guards".tr(hideIcons = true, hideStats = true) to HudStyle.woodText
        if (unit.isExploring()) return "Explores".tr(hideIcons = true, hideStats = true) to HudStyle.woodText
        if (unit.isSleeping()) {
            val text = if (unit.baseUnit.isAirUnit() && unit.canIntercept()) "Ready to intercept" else "Asleep"
            return text.tr(hideIcons = true, hideStats = true) to HudStyle.woodText
        }
        if (unit.isAutomatingRoadConnection()) return "Connecting roads".tr(hideIcons = true, hideStats = true) to HudStyle.woodText
        if (unit.isAutomated()) return "Automated".tr(hideIcons = true, hideStats = true) to HudStyle.woodText
        if (unit.isMoving()) return "Moving".tr(hideIcons = true, hideStats = true) to HudStyle.woodText

        val tile = unit.getTile()
        val imprInProgress = tile.improvementInProgress
        val imprObj = tile.getTileImprovementInProgress()
        if (imprInProgress != null && imprObj != null && unit.canBuildImprovement(imprObj)) {
            val turns = tile.turnsToImprovement
            val text = when {
                imprInProgress == Constants.repair && turns > 0 -> "Repairs, [$turns] turns"
                imprInProgress == Constants.repair -> "Repairs"
                turns == 1 -> "Builds [$imprInProgress], 1 turn"
                turns > 1 -> "Builds [$imprInProgress], [$turns] turns"
                else -> "Builds [$imprInProgress]"
            }
            return text.tr(hideIcons = true, hideStats = true) to HudStyle.woodText
        }
        if (unit.baseUnit.isAirUnit() && unit.canIntercept())
            return "Ready to intercept".tr(hideIcons = true, hideStats = true) to HudStyle.woodText
        if (unit.isSetUpForSiege()) return "Set up".tr(hideIcons = true, hideStats = true) to HudStyle.woodText
        if (canPromote) return "Ready to promote".tr(hideIcons = true, hideStats = true) to HudStyle.gold
        if (!unit.hasMovement()) return "Done for this turn".tr(hideIcons = true, hideStats = true) to HudStyle.woodQuiet
        return "Waiting".tr(hideIcons = true, hideStats = true) to HudStyle.woodQuiet
    }

    /** Fog-of-war-safe description of where [unit] stands, referencing only own cities and known civs. */
    private fun describeUnitLocation(unit: MapUnit): String {
        val tile = unit.currentTile
        if (tile.isCityCenter() && tile.getCity()?.civ == ctx.civ) {
            return "In [${tile.getCity()!!.name}]".tr(hideIcons = true, hideStats = true)
        }
        val nearest = ctx.civ.cities.minByOrNull { it.getCenterTile().aerialDistanceTo(tile) }
        if (nearest != null) {
            val dist = nearest.getCenterTile().aerialDistanceTo(tile)
            if (tile.isWater && dist <= 4) return "Off [${nearest.name}]".tr(hideIcons = true, hideStats = true)
            if (dist <= 2) return "Near [${nearest.name}]".tr(hideIcons = true, hideStats = true)
            if (dist <= 8) {
                val from = HexMath.hex2WorldCoords(nearest.getCenterTile().position)
                val to = HexMath.hex2WorldCoords(tile.position)
                val dx = to.x - from.x
                val dy = to.y - from.y
                val dir = if (abs(dy) >= abs(dx)) {
                    if (dy >= 0f) "North of [${nearest.name}]" else "South of [${nearest.name}]"
                } else {
                    if (dx >= 0f) "East of [${nearest.name}]" else "West of [${nearest.name}]"
                }
                return dir.tr(hideIcons = true, hideStats = true)
            }
        }
        val owner = tile.getOwner()
        if (owner != null && owner != ctx.civ && (ctx.civ.isSpectator || ctx.civ.knows(owner))) {
            return "In [${owner.civName}] territory".tr(hideIcons = true, hideStats = true)
        }
        if (tile.isWater) return "At sea".tr(hideIcons = true, hideStats = true)
        if (nearest != null) return "Far from home".tr(hideIcons = true, hideStats = true)
        return tile.baseTerrain.tr(hideIcons = true, hideStats = true)
    }

    private fun unitHoverCard(unit: MapUnit, locationText: String, statusText: String): HoverCard {
        val card = HoverCard(unit.displayName().tr(hideIcons = true, hideStats = true))
        val note = listOf(statusText, locationText).filter { it.isNotEmpty() }.joinToString(" • ")
        if (note.isNotEmpty()) card.note(note)

        if (unit.baseUnit.strength > 0) {
            card.fact(Symbol("shield", 20f, "StatIcons/Strength"), "Strength".tr(hideIcons = true, hideStats = true),
                unit.baseUnit.strength.tr())
        }
        if (unit.baseUnit.rangedStrength > 0) {
            card.fact(Symbol("archer", 20f, "StatIcons/RangedStrength"), "Ranged strength".tr(hideIcons = true, hideStats = true),
                "${unit.baseUnit.rangedStrength.tr()} (${unit.getRange().tr()})")
        }
        card.fact(Symbol("steps", 20f, "StatIcons/Movement"), "Moves left".tr(hideIcons = true, hideStats = true),
            unit.getMovementString().replace("/", " / "))
        card.fact(Good(YieldIcon.Heart, 20f), "Health".tr(hideIcons = true, hideStats = true),
            "${unit.health.tr()} / 100",
            if (unit.health <= 30) HudStyle.bad else if (unit.health < 100) HudStyle.production else HudStyle.text)

        if (!unit.isCivilian()) {
            card.fact(null, "XP".tr(hideIcons = true, hideStats = true),
                "${unit.promotions.XP.tr()} / ${unit.promotions.xpForNextPromotion().tr()}")
        }

        val promos = unit.promotions.getPromotions(sorted = true)
            .filterNot { it.hasUnique(UniqueType.NotShownOnWorldScreen) }
            .map { it.name.tr(hideIcons = true, hideStats = true) }
            .toList()
        if (promos.isNotEmpty()) card.words(promos.joinToString(", "))
        if (unit.promotions.canBePromoted()) card.words("Ready for a promotion".tr(hideIcons = true, hideStats = true))

        val upgrade = unit.upgrade.getUpgradesOfKind(isSpecial = false).firstOrNull()
        if (upgrade != null) {
            val targetName = upgrade.upgradedUnit.name
            when (upgrade.availability) {
                UpgradeAvailability.Available -> {
                    card.words("Can become [$targetName] for [${upgrade.goldCostOfUpgrade}] gold".tr(hideIcons = true, hideStats = true))
                    UnitActionProblems.getUpgradeProblem(unit, upgrade)?.let {
                        card.words(it.tr(hideIcons = true, hideStats = true), isBad = true)
                    }
                }
                UpgradeAvailability.AvailableExceptResources,
                UpgradeAvailability.AvailableOnlyForFreeUpgrades -> {
                    val reason = futureUpgradeReason(unit, upgrade)
                    if (reason != null) {
                        card.words("${"Can become [$targetName] later".tr(hideIcons = true, hideStats = true)}. $reason")
                    }
                }
                UpgradeAvailability.Unavailable -> {}
            }
        }
        return card
    }

    // ── Bottom Supply & Upgrades walnut Board ──

    private data class UpgradeEntry(
        val unit: MapUnit,
        val upgrade: PossibleUpgrade,
        val actionable: Boolean,
        val reason: String?,
        val canPerformNow: Boolean,
    )

    private fun gatherUpgrades(units: List<MapUnit>): List<UpgradeEntry> {
        val canChangeState = ctx.civ.isCurrentPlayer() && GUI.isAllowedChangeState()
        val ready = ArrayList<UpgradeEntry>()
        val later = ArrayList<UpgradeEntry>()
        val seenLater = HashSet<Pair<String, String>>()

        for (unit in units) {
            val upgrades = unit.upgrade.getUpgradesOfKind(isSpecial = false)
            for (upgrade in upgrades) {
                when (upgrade.availability) {
                    UpgradeAvailability.Available -> {
                        val canPerform = canChangeState && unit.upgrade.canPerformUpgrade(upgrade, isFree = false)
                        val problem = when {
                            canPerform -> null
                            !canChangeState -> "Not your turn".tr(hideIcons = true, hideStats = true)
                            else -> UnitActionProblems.getUpgradeProblem(unit, upgrade)?.tr(hideIcons = true, hideStats = true)
                                ?: "Not available to you".tr(hideIcons = true, hideStats = true)
                        }
                        ready.add(UpgradeEntry(unit, upgrade, actionable = true, reason = problem, canPerformNow = canPerform))
                    }
                    UpgradeAvailability.AvailableExceptResources,
                    UpgradeAvailability.AvailableOnlyForFreeUpgrades -> {
                        val key = unit.name to upgrade.upgradedUnit.name
                        if (key in seenLater) continue
                        val reason = futureUpgradeReason(unit, upgrade) ?: continue
                        seenLater.add(key)
                        later.add(UpgradeEntry(unit, upgrade, actionable = false, reason = reason, canPerformNow = false))
                    }
                    UpgradeAvailability.Unavailable -> {}
                }
            }
        }

        // Actionable ready upgrades first, then blocked available upgrades, then upcoming locked upgrades
        val sortedReady = ready.sortedWith(
            compareBy<UpgradeEntry>({ !it.canPerformNow }, { it.upgrade.goldCostOfUpgrade }, { it.upgrade.upgradedUnit.name })
        )
        return sortedReady + later.take(6)
    }

    private fun futureUpgradeReason(unit: MapUnit, upgrade: PossibleUpgrade): String? {
        val missingTech = upgrade.upgradedUnit.requiredTechs().firstOrNull { !ctx.civ.tech.isResearched(it) }
        val available = ctx.civ.getCivResourcesByName()
        val missingRes = upgrade.newResourceRequirements.entries.firstOrNull { (res, amt) -> (available[res] ?: 0) < amt }
        return when {
            missingTech != null && missingRes != null ->
                "Needs [$missingTech] and [${missingRes.key}]".tr(hideIcons = true, hideStats = true)
            missingTech != null ->
                "Needs [$missingTech]".tr(hideIcons = true, hideStats = true)
            missingRes != null ->
                "Needs [${missingRes.value}] [${missingRes.key}]".tr(hideIcons = true, hideStats = true)
            upgrade.availability == UpgradeAvailability.AvailableExceptResources ->
                UnitActionProblems.getUpgradeProblem(unit, upgrade)?.tr(hideIcons = true, hideStats = true)
            else -> null
        }
    }

    private fun buildBottomBoard(
        allUnits: List<MapUnit>,
        upgrades: List<UpgradeEntry>,
        twoRows: Boolean,
        narrow: Boolean
    ): Board {
        val board = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
            pad(ctx.p(16f), ctx.p(24f), ctx.p(14f), ctx.p(22f))
        }

        val upkeep = -(ctx.viewingPlayer.getStatMapForNextTurn()["Unit upkeep"]?.gold ?: 0f).roundToInt().coerceAtMost(0)
        val supplyW = if (narrow) 360f else 486f
        board.add(buildSupplyPanel(upkeep, supplyW, narrow)).width(ctx.p(supplyW)).growY().top().left()

        // Engraved vertical brass divider
        val divider = Table().apply {
            add(ImageGetter.getDot(Color.valueOf("#968666aa"))).width(ctx.p(1.5f)).growY()
            add(ImageGetter.getDot(Color.valueOf("#00000099"))).width(ctx.p(1f)).growY()
        }
        board.add(divider).growY().pad(ctx.p(2f), ctx.p(20f), ctx.p(2f), ctx.p(22f))

        board.add(buildUpgradesPanel(allUnits, upgrades, twoRows, upkeep)).grow().minSize(0f).top().left()
        return board
    }

    private fun buildSupplyPanel(upkeep: Int, widthPt: Float, narrow: Boolean): Table {
        val stats = ctx.civ.stats
        val used = ctx.civ.units.getCivUnitsSize()
        val supply = stats.getUnitSupply()
        val deficit = stats.getUnitSupplyDeficit()
        val penalty = stats.getUnitSupplyProductionPenalty().toInt()
        val base = stats.getBaseUnitSupply()
        val fromCities = stats.getUnitSupplyFromCities()
        val fromPop = stats.getUnitSupplyFromPop()
        val numCities = ctx.civ.cities.size
        val numPop = ctx.civ.cities.sumOf { it.population.population }

        return Table().apply {
            top().left()
            touchable = Touchable.enabled
            add(HudStyle.label("Supply".tr(hideIcons = true, hideStats = true).uppercase(), 14.5f, HudStyle.woodQuiet, medium = true, translate = false))
                .left().row()

            val mainRow = Table().apply { left() }
            val countText = "[$used] of [$supply] units".tr(hideIcons = true, hideStats = true)
            val countBlock = Table().apply {
                left()
                add(HudStyle.label(countText, if (narrow) 21f else 24f, if (deficit > 0) HudStyle.bad else HudStyle.woodText, medium = true, translate = false))
                    .left().row()
                if (deficit > 0) {
                    add(HudStyle.label("[$penalty]% production".tr(hideIcons = true, hideStats = true), 15f, HudStyle.bad, medium = true, translate = false))
                        .left().padTop(ctx.p(2f))
                }
            }
            mainRow.add(countBlock).left().padRight(ctx.p(if (narrow) 14f else 20f))

            val pegW = (widthPt - if (narrow) 168f else 188f).coerceAtLeast(130f)
            val totalPegSlots = max(supply, min(used, supply + 8))
            val pegCols = max(1, floor((pegW + 5.5f) / 20f).toInt())
            if (supply > 0 && totalPegSlots <= pegCols * 3) {
                val pegRows = ceil(totalPegSlots.toFloat() / pegCols).toInt().coerceIn(1, 3)
                val pegH = pegRows * 14.5f + (pegRows - 1) * 5.5f + 6f
                mainRow.add(SupplyPegsActor(used, supply)).size(ctx.p(pegW), ctx.p(pegH)).left()
            } else {
                val progress = if (supply > 0) (used.toFloat() / supply).coerceIn(0f, 1f) else if (used > 0) 1f else 0f
                val tone = if (deficit > 0) Ring.Tone.Red else Ring.Tone.Pale
                mainRow.add(Bar(progress, tone)).growX().height(ctx.p(14f)).left()
            }
            add(mainRow).growX().left().padTop(ctx.p(10f)).row()

            add().growY().row()

            // Breakdown line: At the start 5   2 cities 4   7 citizens 3
            val breakdown = Table().apply { left() }
            val partGap = if (narrow) 12f else 20f
            fun addPart(label: String, value: Int, padRightPt: Float = partGap) {
                breakdown.add(HudStyle.label(label.tr(hideIcons = true, hideStats = true), 15f, HudStyle.woodQuiet, translate = false))
                    .padRight(ctx.p(5f))
                breakdown.add(HudStyle.label(value.tr(), 15f, HudStyle.woodText, medium = true, translate = false))
                    .padRight(ctx.p(padRightPt))
            }
            addPart("At the start", base)
            addPart(if (numCities == 1) "1 city" else "[$numCities] cities", fromCities)
            addPart(if (numPop == 1) "[1] citizen" else "[$numPop] citizens", fromPop, padRightPt = 0f)
            add(breakdown).left().padTop(ctx.p(8f))

            hoverCard(this, HoverSide.Below) {
                HoverCard("Supply".tr(hideIcons = true, hideStats = true), "$used / $supply").apply {
                    fact(null, "Base Supply".tr(hideIcons = true, hideStats = true), base.tr())
                    fact(null, "Cities".tr(hideIcons = true, hideStats = true), fromCities.tr())
                    fact(null, "Population".tr(hideIcons = true, hideStats = true), fromPop.tr())
                    fact(null, "Total Supply".tr(hideIcons = true, hideStats = true), supply.tr())
                    fact(null, "In Use".tr(hideIcons = true, hideStats = true), used.tr())
                    if (upkeep > 0) {
                        fact(Good(YieldIcon.Gold, 20f), "Unit upkeep".tr(hideIcons = true, hideStats = true),
                            "−${upkeep.tr()}", HudStyle.gold)
                    }
                    if (deficit > 0) {
                        fact(null, "Supply Deficit".tr(hideIcons = true, hideStats = true), deficit.tr(), HudStyle.bad)
                        fact(null, "Production Penalty".tr(hideIcons = true, hideStats = true), "$penalty%", HudStyle.bad)
                        words(
                            "Increase your supply or reduce the amount of units to remove the production penalty"
                                .tr(hideIcons = true, hideStats = true),
                            isBad = true
                        )
                    }
                }
            }
        }
    }

    private fun buildUpgradesPanel(
        allUnits: List<MapUnit>,
        upgrades: List<UpgradeEntry>,
        twoRows: Boolean,
        upkeep: Int
    ): Table {
        val panel = Table().apply { top().left() }
        panel.add(HudStyle.label("Upgrades".tr(hideIcons = true, hideStats = true).uppercase(), 14.5f, HudStyle.woodQuiet, medium = true, translate = false))
            .left().padBottom(ctx.p(if (twoRows) 8f else 14f)).row()

        if (upgrades.isEmpty()) {
            panel.add(HudStyle.label(
                "No units ready to upgrade".tr(hideIcons = true, hideStats = true),
                17f, HudStyle.woodQuiet, translate = false
            )).left().padTop(ctx.p(8f)).row()
            if (upkeep > 0) {
                panel.add(HudStyle.label(
                    "Upkeep: [$upkeep] gold each turn".tr(hideIcons = true, hideStats = true),
                    15.5f, HudStyle.woodQuiet, translate = false
                )).left().padTop(ctx.p(8f))
            }
            return panel
        }

        val useReliefIcons = allUnits.size > 8 || upgrades.any { Thing.painting(Thing.Kind.Unit, it.upgrade.upgradedUnit.name) == null }
        val grid = Table().apply { top().left() }

        if (!twoRows) {
            for ((index, entry) in upgrades.withIndex()) {
                val cell = grid.add(buildUpgradeCard(entry, compact = false, useRelief = useReliefIcons))
                    .width(ctx.p(380f)).height(ctx.p(84f)).left()
                if (index < upgrades.lastIndex) cell.padRight(ctx.p(24f))
            }
        } else {
            // Two rows across (matching empire-units-late.jpg), horizontally scrollable if many units can upgrade
            val cols = ceil(upgrades.size / 2.0).toInt().coerceAtLeast(2)
            for (rowIdx in 0 until 2) {
                for (colIdx in 0 until cols) {
                    val idx = rowIdx * cols + colIdx
                    val entry = upgrades.getOrNull(idx)
                    if (entry != null) {
                        val cell = grid.add(buildUpgradeCard(entry, compact = true, useRelief = useReliefIcons))
                            .width(ctx.p(292f)).height(ctx.p(64f)).left()
                        if (colIdx < cols - 1) cell.padRight(ctx.p(16f))
                        if (rowIdx == 0) cell.padBottom(ctx.p(8f))
                    } else {
                        grid.add().width(ctx.p(292f)).height(ctx.p(64f))
                    }
                }
                if (rowIdx == 0) grid.row()
            }
        }

        panel.add(Across(grid)).grow().minSize(0f).left()
        return panel
    }

    private fun buildUpgradeCard(entry: UpgradeEntry, compact: Boolean, useRelief: Boolean): Table {
        val target = entry.upgrade.upgradedUnit
        val iconSize = if (compact) 52f else 66f
        val off = !entry.actionable

        return Table().apply {
            left()
            touchable = Touchable.enabled
            val icon = if (useRelief) {
                Thing.reliefActor(Thing.Kind.Unit, target.name, iconSize, off = off)
            } else {
                Thing.create(Thing.Kind.Unit, target.name, iconSize, off = off)
            }.apply { touchable = Touchable.disabled }
            add(icon).size(ctx.p(iconSize)).padRight(ctx.p(12f))

            val words = Table().apply {
                left()
                val titleLabel = HudStyle.label(
                    target.name.tr(hideIcons = true, hideStats = true),
                    if (compact) 16f else 18f,
                    if (off) HudStyle.woodQuiet else HudStyle.woodText,
                    medium = true,
                    translate = false
                ).apply { setEllipsis(true) }
                add(titleLabel).growX().minWidth(0f).left().row()

                val subtitle = if (entry.actionable) {
                    entry.unit.displayName().tr(hideIcons = true, hideStats = true)
                } else {
                    entry.reason.orEmpty()
                }
                val subLabel = HudStyle.label(subtitle, 14.5f, HudStyle.woodQuiet, translate = false).apply {
                    setEllipsis(true)
                }
                add(subLabel).growX().minWidth(0f).left().padTop(ctx.p(1f))
            }
            add(words).growX().minWidth(0f).left().padRight(ctx.p(8f))

            if (entry.actionable) {
                val costText = entry.upgrade.goldCostOfUpgrade.tr()
                val key = Key(
                    words = costText,
                    tone = KeyTone.Blue,
                    icon = YieldIcon.Gold,
                    reason = entry.reason,
                    translate = false
                ) {
                    performUpgrade(entry.unit, entry.upgrade)
                }.apply {
                    name = "empire-unit-upgrade-${entry.unit.id}"
                }
                add(key).height(ctx.p(36f)).right()
            }

            hoverCard(this, HoverSide.Below) { upgradeHoverCard(entry) }
        }
    }

    private fun upgradeHoverCard(entry: UpgradeEntry): HoverCard {
        val oldUnit = entry.unit.baseUnit
        val newUnit = entry.upgrade.upgradedUnit
        val card = HoverCard(newUnit.name.tr(hideIcons = true, hideStats = true))
        val fromText = "${entry.unit.displayName().tr(hideIcons = true, hideStats = true)} • ${describeUnitLocation(entry.unit)}"
        card.note(fromText)

        if (newUnit.strength != 0 || oldUnit.strength != 0) {
            card.fact(Symbol("shield", 20f, "StatIcons/Strength"), "Strength".tr(hideIcons = true, hideStats = true),
                "${oldUnit.strength.tr()} → ${newUnit.strength.tr()}")
        }
        if (newUnit.rangedStrength != 0 || oldUnit.rangedStrength != 0) {
            card.fact(Symbol("archer", 20f, "StatIcons/RangedStrength"), "Ranged strength".tr(hideIcons = true, hideStats = true),
                "${oldUnit.rangedStrength.tr()} → ${newUnit.rangedStrength.tr()}")
        }
        if (newUnit.movement != oldUnit.movement) {
            card.fact(Symbol("steps", 20f, "StatIcons/Movement"), "Movement".tr(hideIcons = true, hideStats = true),
                "${oldUnit.movement.tr()} → ${newUnit.movement.tr()}")
        }
        if (entry.actionable) {
            card.fact(Good(YieldIcon.Gold, 20f), "Cost".tr(hideIcons = true, hideStats = true),
                entry.upgrade.goldCostOfUpgrade.tr(), HudStyle.gold)
        }
        for ((res, amount) in entry.upgrade.newResourceRequirements) {
            if (amount > 0) {
                card.fact(Thing.flat(Thing.Kind.Resource, res, 20f), res.tr(hideIcons = true, hideStats = true), amount.tr())
            }
        }
        if (entry.reason != null) card.words(entry.reason, isBad = entry.actionable)
        return card
    }

    private fun performUpgrade(unit: MapUnit, upgrade: PossibleUpgrade) {
        if (!ctx.civ.isCurrentPlayer() || !GUI.isAllowedChangeState()) return
        val unitView = ctx.viewingPlayer.gameView.getMapUnitView(unit)
        if (unitView.tryUpgradeTo(upgrade.upgradedUnit)) {
            SoundPlayer.play(UiUnitActionType.Upgrade.uncivSound)
            ctx.worldScreen?.shouldUpdate = true
            refresh()
            ctx.rebuildHeader()
        }
    }

    private fun jumpToUnit(unit: MapUnit) {
        if (!GUI.isWorldLoaded()) return
        val unitView = ctx.viewingPlayer.gameView.getMapUnitView(unit)
        GUI.resetToWorldScreen()
        GUI.getMap().setCenterPosition(unit.currentTile.position, forceSelectUnit = unitView)
    }

    private fun openPromotions(unit: MapUnit) {
        if (ctx.overviewScreen.game.screen !== ctx.overviewScreen) return
        val unitView = ctx.viewingPlayer.gameView.getMapUnitView(unit)
        ctx.overviewScreen.game.pushScreen {
            PromotionPickerScreen(unitView) {
                refresh()
                ctx.rebuildHeader()
            }
        }
    }
}

// ──────────────────────────────────────────────────────────────────────────────
// Lightweight tactile actors for the Units desk (brass rail, cords, supply pegs)
// ──────────────────────────────────────────────────────────────────────────────

private class BrassRail : Actor() {
    private val dot = ImageGetter.getWhiteDotDrawable()
    private val circle = ImageGetter.getCircleDrawable()
    private val shadow = Color.valueOf("#00000080")
    private val dark = Color.valueOf("#5c4a2b")
    private val mid = Color.valueOf("#a48c5c")
    private val light = Color.valueOf("#e2cf9f")

    init { touchable = Touchable.disabled }

    override fun draw(batch: Batch, parentAlpha: Float) {
        val packed = batch.packedColor
        val cap = height
        val bodyX = x + cap * 0.5f
        val bodyW = (width - cap).coerceAtLeast(0f)

        // Drop shadow below the rail
        batch.setColor(shadow.r, shadow.g, shadow.b, shadow.a * parentAlpha)
        dot.draw(batch, bodyX, y - HudStyle.points(3.5f), bodyW, height * 0.55f)
        circle.draw(batch, x, y - HudStyle.points(3f), cap, cap)
        circle.draw(batch, x + width - cap, y - HudStyle.points(3f), cap, cap)

        // Rounded bronze/brass ends
        batch.setColor(mid.r, mid.g, mid.b, parentAlpha)
        circle.draw(batch, x, y, cap, cap)
        circle.draw(batch, x + width - cap, y, cap, cap)

        // Turned brass cylinder shading (bottom dark -> mid -> top highlight)
        batch.setColor(dark.r, dark.g, dark.b, parentAlpha)
        dot.draw(batch, bodyX, y, bodyW, height * 0.36f)
        batch.setColor(mid.r, mid.g, mid.b, parentAlpha)
        dot.draw(batch, bodyX, y + height * 0.34f, bodyW, height * 0.38f)
        batch.setColor(light.r, light.g, light.b, parentAlpha)
        dot.draw(batch, bodyX, y + height * 0.68f, bodyW, height * 0.32f)

        batch.packedColor = packed
    }
}

private class BrassCord : Actor() {
    private val dot = ImageGetter.getWhiteDotDrawable()
    private val light = Color.valueOf("#d9c391")
    private val shade = Color.valueOf("#6b5836")
    private val shadow = Color.valueOf("#00000088")

    init { touchable = Touchable.disabled }

    override fun draw(batch: Batch, parentAlpha: Float) {
        val packed = batch.packedColor
        val wire = width * 0.66f
        batch.setColor(shadow.r, shadow.g, shadow.b, shadow.a * parentAlpha)
        dot.draw(batch, x + wire, y, width - wire, height)
        batch.setColor(light.r, light.g, light.b, parentAlpha)
        dot.draw(batch, x, y, wire * 0.55f, height)
        batch.setColor(shade.r, shade.g, shade.b, parentAlpha)
        dot.draw(batch, x + wire * 0.55f, y, wire * 0.45f, height)
        batch.packedColor = packed
    }
}

private class SupplyPegsActor(private val used: Int, private val supply: Int) : Actor() {
    private val circle = ImageGetter.getCircleDrawable()
    private val socketRim = Color.valueOf("#6a5c41")
    private val socketHole = Color.valueOf("#0b0f14")
    private val socketInner = Color.valueOf("#1d242b")
    private val pegEdge = Color.valueOf("#080b0ecc")
    private val pegMid = Color.valueOf("#cdbf9f")
    private val pegBright = Color.valueOf("#fff8e6")
    private val deficitEdge = Color.valueOf("#3d120c")
    private val deficitMid = Color.valueOf("#d95f4d")
    private val deficitBright = Color.valueOf("#f5a496")

    init { touchable = Touchable.disabled }

    override fun draw(batch: Batch, parentAlpha: Float) {
        val totalSlots = max(supply, min(used, supply + 8))
        if (totalSlots <= 0) return

        val pegSize = HudStyle.points(14.5f)
        val gap = HudStyle.points(5.5f)
        val step = pegSize + gap
        val cols = max(1, floor((width + gap) / step).toInt())
        val rows = ceil(totalSlots.toFloat() / cols).toInt()
        val totalH = rows * pegSize + (rows - 1) * gap
        val topY = y + height - ((height - totalH) * 0.5f).coerceAtLeast(0f)

        val packed = batch.packedColor
        val rim = HudStyle.points(1.2f)

        for (i in 0 until totalSlots) {
            val col = i % cols
            val row = i / cols
            val px = x + col * step
            val py = topY - (row + 1) * pegSize - row * gap
            if (py < y - pegSize * 0.25f) break

            when {
                i >= supply -> {
                    // Deficit peg (over supply limit)
                    batch.setColor(deficitEdge.r, deficitEdge.g, deficitEdge.b, parentAlpha)
                    circle.draw(batch, px, py, pegSize, pegSize)
                    batch.setColor(deficitMid.r, deficitMid.g, deficitMid.b, parentAlpha)
                    circle.draw(batch, px + rim, py + rim, pegSize - rim * 2f, pegSize - rim * 2f)
                    batch.setColor(deficitBright.r, deficitBright.g, deficitBright.b, 0.85f * parentAlpha)
                    circle.draw(batch, px + pegSize * 0.22f, py + pegSize * 0.44f, pegSize * 0.42f, pegSize * 0.36f)
                }
                i < used -> {
                    // Occupied ivory bone peg
                    batch.setColor(pegEdge.r, pegEdge.g, pegEdge.b, pegEdge.a * parentAlpha)
                    circle.draw(batch, px, py - HudStyle.points(1f), pegSize, pegSize)
                    batch.setColor(pegMid.r, pegMid.g, pegMid.b, parentAlpha)
                    circle.draw(batch, px + rim * 0.6f, py + rim * 0.6f, pegSize - rim * 1.2f, pegSize - rim * 1.2f)
                    batch.setColor(pegBright.r, pegBright.g, pegBright.b, 0.92f * parentAlpha)
                    circle.draw(batch, px + pegSize * 0.16f, py + pegSize * 0.36f, pegSize * 0.56f, pegSize * 0.48f)
                }
                else -> {
                    // Empty recessed peg socket
                    batch.setColor(socketRim.r, socketRim.g, socketRim.b, parentAlpha)
                    circle.draw(batch, px, py, pegSize, pegSize)
                    batch.setColor(socketHole.r, socketHole.g, socketHole.b, parentAlpha)
                    circle.draw(batch, px + rim, py + rim, pegSize - rim * 2f, pegSize - rim * 2f)
                    batch.setColor(socketInner.r, socketInner.g, socketInner.b, 0.7f * parentAlpha)
                    circle.draw(batch, px + rim * 1.8f, py + rim * 1.2f, pegSize - rim * 3.6f, (pegSize - rim * 2.4f) * 0.55f)
                }
            }
        }
        batch.packedColor = packed
    }
}
