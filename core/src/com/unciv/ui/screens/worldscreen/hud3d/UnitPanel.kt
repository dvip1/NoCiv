package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.translations.tr
import com.unciv.ui.components.extensions.isShiftKeyPressed
import com.unciv.ui.components.extensions.surroundWithCircle
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.fonts.Fonts
import com.unciv.ui.components.input.onClickSuppressive
import com.unciv.ui.components.input.onRightClick
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.popups.Popup
import com.unciv.ui.screens.cityscreen.CityScreen
import com.unciv.ui.screens.pickerscreens.CityRenamePopup
import com.unciv.ui.screens.pickerscreens.PromotionPickerScreen
import com.unciv.ui.screens.pickerscreens.UnitRenamePopup
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.unit.IdleUnitButton
import com.unciv.view.ForeignCityView
import com.unciv.view.MapUnitView
import com.unciv.view.SpyView
import com.unciv.view.TileView
import com.unciv.view.isCivilian
import com.unciv.view.location
import kotlin.math.roundToInt

/** The selected unit, group, city or spy lives beside the turn dial. Orders use their own row above it. */
internal class UnitPanel(
    private val world: WorldScreen,
    private val previous: IdleUnitButton,
    private val next: IdleUnitButton,
    private val deselect: (MapUnitView) -> Unit,
) : Table() {
    private val content = Group().apply { isTransform = false }
    private val board = Board(Align.topRight, Align.bottomRight).apply {
        pad(0f)
        touchable = Touchable.enabled
        addActor(content)
    }

    init {
        add(board).size(p(304f), p(148f))
    }

    fun update(units: List<MapUnitView>, idleUnitsAvailable: Boolean) {
        content.clearChildren()
        board.clearListeners()
        if (units.size == 1) single(units.single(), idleUnitsAvailable) else group(units)
    }

    fun updateCity(city: ForeignCityView) {
        content.clearChildren()
        board.clearListeners()
        board.onClickSuppressive {
            world.mapHolder.setCenterPosition(city.location, immediately = false, selectUnit = false)
        }
        val x = 112f
        val cityName = city.name.tr(hideIcons = true)
        val name = HudStyle.label(cityName, 19f, HudStyle.woodText, medium = true, translate = false).apply {
            setEllipsis(true)
            setAlignment(Align.center)
            touchable = Touchable.enabled
            onClickSuppressive {
                if (!world.canChangeState) return@onClickSuppressive
                val cityView = city.tryGetCityView() ?: return@onClickSuppressive
                CityRenamePopup(world, cityView) { world.shouldUpdate = true }
            }
            hover(this, cityName)
        }
        place(name, x + 6f, 5f, 174f, 29f)

        val ring = Ring(
            Thing.painting(Thing.Kind.Improvement, "City center"),
            ImageGetter.getDrawable("NationIcons/${city.owningCiv().getNation().name}"),
            102f,
            city.getHealth().toFloat() / city.getMaxHealth().coerceAtLeast(1),
            Ring.Tone.Green
        ).apply {
            touchable = Touchable.enabled
            onClickSuppressive {
                val cityView = city.tryGetCityView()
                if (cityView != null) world.game.pushScreen { CityScreen(cityView) }
                else world.mapHolder.setCenterPosition(city.location, immediately = false, selectUnit = false)
            }
            hover(this, if (city.tryGetCityView() != null) "Open city" else cityName)
        }
        place(ring, 5f, 25f, 102f, 102f)

        place(statWell(Symbol("shield", 19f, "StatIcons/Strength"), city.getDefendingStrength().tr(),
            "Strength") { world.mapHolder.setCenterPosition(city.location, immediately = false, selectUnit = false) },
            x, 35f, 88f, 34f)
        place(statWell(Symbol("archer", 19f, "StatIcons/RangedStrength"), city.getAttackingStrength().tr(),
            "Bombard strength") { world.mapHolder.setCenterPosition(city.location, immediately = false, selectUnit = false) },
            x + 94f, 35f, 88f, 34f)

        val tile = city.getCenterTile()
        val land = Well().apply {
            pad(p(6f), p(11f), p(5f), p(9f))
            val subtitle = if (city.getHealth() < city.getMaxHealth())
                "${city.getHealth().tr()} / ${city.getMaxHealth().tr()}"
            else describeTile(tile)
            add(HudStyle.label(subtitle, 16f, medium = true, translate = false).apply { setEllipsis(true) })
                .growX().left().row()
            val yields = tileYields(tile)
            if (yields.hasChildren()) add(Across(yields)).growX().height(p(24f)).left()
            touchable = Touchable.enabled
            onClickSuppressive {
                val cityView = city.tryGetCityView()
                if (cityView != null) world.game.pushScreen { CityScreen(cityView) }
                else world.mapHolder.setCenterPosition(city.location, immediately = false, selectUnit = false)
            }
            hover(this, if (city.tryGetCityView() != null) "Open city" else subtitle)
        }
        place(land, x, 76f, 182f, 62f)
    }

    fun updateSpy(spy: SpyView) {
        content.clearChildren()
        board.clearListeners()
        spy.getCityViewOrNull()?.location?.let { pos ->
            board.onClickSuppressive { world.mapHolder.setCenterPosition(pos, immediately = false, selectUnit = false) }
        }
        val x = 112f
        val spyName = spy.name.tr(hideIcons = true)
        val name = HudStyle.label(spyName, 19f, HudStyle.woodText, medium = true, translate = false).apply {
            setEllipsis(true)
            setAlignment(Align.center)
        }
        place(name, x + 6f, 5f, 174f, 29f)

        val portrait = Thing.create(Thing.Kind.Other, "Spy_White", 102f, tip = spyName)
        place(portrait, 5f, 25f, 102f, 102f)

        val rank = spy.getEffectiveRank()
        val starColor = when (rank) {
            1 -> Color.BROWN
            2 -> Color.LIGHT_GRAY
            3 -> Color.GOLD
            else -> ImageGetter.CHARCOAL
        }
        val starsWell = Well().apply {
            pad(0f)
            repeat(rank.coerceAtLeast(1)) {
                add(Image(ImageGetter.getDrawable("OtherIcons/Star")).apply { color = starColor })
                    .size(p(19f)).pad(p(2f))
            }
        }
        place(starsWell, x, 35f, 182f, 34f)

        val city = spy.getCityViewOrNull()
        val locationWell = Well().apply {
            pad(p(8f), p(11f), p(6f), p(9f))
            val placeText = city?.name?.tr(hideIcons = true) ?: "Hideout".tr()
            add(HudStyle.label(placeText, 16f, medium = true, translate = false).apply { setEllipsis(true) })
                .growX().left().row()
            val detail = if (city != null) city.owningCiv().civName.tr(hideIcons = true) else "Spy".tr()
            add(HudStyle.label(detail, 14.5f, HudStyle.quiet, translate = false).apply { setEllipsis(true) })
                .growX().left()
        }
        place(locationWell, x, 76f, 182f, 62f)
    }

    private fun single(unit: MapUnitView, idleUnitsAvailable: Boolean) {
        board.onClickSuppressive { focus(unit) }
        val x = 112f
        val unitName = unit.displayName().tr(hideIcons = true)
        val name = HudStyle.label(unitName, 19f, HudStyle.woodText, medium = true, translate = false).apply {
            setEllipsis(true)
            setAlignment(Align.center)
            touchable = Touchable.enabled
            onClickSuppressive {
                if (world.canChangeState) UnitRenamePopup(world, unit) {
                    world.shouldUpdate = true
                }
            }
            hover(this, unitName)
        }
        place(name, x + 26f, 5f, 130f, 29f)
        if (idleUnitsAvailable) {
            previous.enable()
            next.enable()
        } else {
            previous.disable()
            next.disable()
        }
        place(previous, x + 4f, 6f, 22f, 26f)
        place(next, x + 156f, 6f, 22f, 26f)

        val ring = unitPortrait(unit, 102f).apply {
            touchable = Touchable.enabled
            onClickSuppressive { world.openCivilopedia(unit.getBaseUnit().makeLink()) }
            onRightClick { focus(unit) }
            hover(this, unitSummaryTooltip(unit))
        }
        place(ring, 5f, 25f, 102f, 102f)

        val moves = unit.getMovementString().replace("/", " / ")
        place(statWell(Symbol("steps", 20f, "StatIcons/Movement"), moves,
            "Movement left this turn") { openUnitDetails(unit) }, x, 35f, 88f, 34f)
        place(statWell(Good(YieldIcon.Heart), unit.unitHealth.tr(),
            "Health") { openUnitDetails(unit) }, x + 94f, 35f, 88f, 34f)

        val tile = unit.getTile()
        val terrain = describeTile(tile)
        val land = Well().apply {
            pad(p(7f), p(11f), p(5f), p(8f))
            val title = HudStyle.label(terrain, 16f, medium = true, translate = false).apply { setEllipsis(true) }
            add(title).growX().minWidth(0f).left().row()
            val yields = tileYields(tile)
            add(Across(yields)).growX().height(p(24f)).left().padTop(p(2f))
            touchable = Touchable.enabled
            onClickSuppressive { openUnitDetails(unit) }
            hover(this, terrain)
        }
        place(land, x, 76f, 182f, 62f)
    }

    private fun group(units: List<MapUnitView>) {
        val title = HudStyle.label("[${units.size}] units", 19f, HudStyle.woodText, medium = true)
        title.setAlignment(Align.center)
        place(title, 0f, 5f, 304f, 29f)
        val roster = Table().apply { left() }
        for (unit in units) {
            val ring = unitPortrait(unit, 74f).apply {
                name = "group-unit-${unit.name}"
                touchable = Touchable.enabled
                onClickSuppressive {
                    if (Gdx.input.isShiftKeyPressed()) deselect(unit)
                    else {
                        world.bottomUnitTable.selectUnit(unit)
                        focus(unit)
                    }
                }
                onRightClick { focus(unit) }
                hover(this, "Only the [${unit.displayName().tr(hideIcons = true)}]".tr(hideIcons = true))
            }
            val moveParts = unit.getMovementString().split('/')
            val moveLabel = if (moveParts.size == 2)
                "[${moveParts[0]}] of [${moveParts[1]}] moves".tr(hideIcons = true)
            else unit.getMovementString()
            val entry = Table().apply {
                add(ring).size(p(70f)).row()
                add(HudStyle.label(moveLabel, 13.5f, translate = false).apply {
                    setAlignment(Align.center)
                    setEllipsis(true)
                }).width(p(86f)).minWidth(0f).height(p(20f)).padTop(p(2f)).padBottom(p(2f))
            }
            roster.add(entry).width(p(92f)).height(p(98f)).pad(0f, p(2f), 0f, p(2f))
        }
        val well = Well().apply {
            pad(p(2f), p(4f), p(2f), p(4f))
            if (units.size > 3) add(Across(roster)).grow() else add(roster).grow()
        }
        place(well, 8f, 36f, 288f, 104f)
    }

    private fun describeTile(tile: TileView): String {
        val civ = world.selectedGameView.civView
        val parts = mutableListOf(tile.baseTerrain.tr(hideIcons = true))
        val resource = tile.getViewableResource(civ)
        when {
            resource != null -> parts.add(resource.name.tr(hideIcons = true))
            tile.terrainFeatures.isNotEmpty() -> parts.addAll(tile.terrainFeatures.map { it.tr(hideIcons = true) })
            tile.isAdjacentToRiver() -> parts.add("River".tr())
        }
        return parts.joinToString(", ")
    }

    private fun tileYields(tile: TileView) = Table().apply {
        left()
        for ((stat, amount) in tile.getShownTileStats(world.selectedGameView.civView)) {
            val whole = amount.roundToInt()
            if (whole == 0) continue
            val icon = YieldIcon.entries.firstOrNull { it.name == stat.name } ?: continue
            add(Amount(icon, whole.tr(), 18f, plain = true)).padRight(p(11f))
        }
    }

    private fun unitSummaryTooltip(unit: MapUnitView): String = buildString {
        append(unit.displayName().tr(hideIcons = true))
        val base = unit.getBaseUnit()
        if (!unit.isCivilian()) {
            append("\n").append("Strength".tr()).append(": ").append(base.strength.tr())
            if (base.rangedStrength > 0) append("   ").append("Ranged strength".tr()).append(": ").append(base.rangedStrength.tr())
            if (base.isRanged()) append("   ").append("Range".tr()).append(": ").append(unit.getRange().tr())
            append("\n").append("XP".tr()).append(": ").append(unit.xp.tr()).append(" / ").append(unit.xpForNextPromotion().tr())
        }
        val promos = unit.getPromotions().filterNot { it.hasUnique(UniqueType.NotShownOnWorldScreen) }.toList()
        if (promos.isNotEmpty()) {
            append("\n").append(promos.joinToString(", ") { it.name.tr(hideIcons = true) })
        }
    }

    private fun openUnitDetails(unit: MapUnitView) {
        val base = unit.getBaseUnit()
        val popup = Popup(world)
        val header = Table().apply {
            add(unitPortrait(unit, 68f)).size(p(68f)).padRight(p(12f))
            val info = Table().apply { left() }
            info.add(HudStyle.label(unit.displayName().tr(hideIcons = true), 20f, HudStyle.woodText, medium = true, translate = false)).left().row()
            val lines = mutableListOf("${"Movement".tr()}: ${unit.getMovementString()}", "${"Health".tr()}: ${unit.unitHealth.tr()}")
            if (!unit.isCivilian()) lines.add("${"Strength".tr()}: ${base.strength.tr()}")
            if (base.rangedStrength > 0) lines.add("${"Ranged strength".tr()}: ${base.rangedStrength.tr()}")
            if (base.isRanged()) lines.add("${"Range".tr()}: ${unit.getRange().tr()}")
            if (unit.getInterceptionRange() > 0) lines.add("${"Interception range".tr()}: ${unit.getInterceptionRange().tr()}")
            if (base.religiousStrength > 0) lines.add("${"Religious strength".tr()}: ${(base.religiousStrength - unit.religiousStrengthLost).tr()}")
            info.add(HudStyle.label(lines.joinToString("  •  "), 15f, HudStyle.quiet, translate = false).apply { wrap = true })
                .width(p(320f)).left()
            add(info).left()
        }
        popup.add(header).left().padBottom(p(8f)).row()

        if (!unit.isCivilian()) {
            val xpRow = Table().apply { left() }
            xpRow.add(HudStyle.label("${"XP".tr()}: ${unit.xp.tr()} / ${unit.xpForNextPromotion().tr()}", 16f, medium = true, translate = false)).padRight(p(14f))
            xpRow.add(Key("Promotion tree", KeyTone.Dark) {
                popup.close()
                world.game.pushScreen { PromotionPickerScreen(unit) }
            }).height(p(34f))
            popup.add(xpRow).left().padBottom(p(8f)).row()
        }

        val promos = unit.getPromotions().filterNot { it.hasUnique(UniqueType.NotShownOnWorldScreen) }.toList()
        val statuses = unit.getStatusMap().values.filterNot { it.uniques.any { u -> u.type == UniqueType.NotShownOnWorldScreen } }
        if (promos.isNotEmpty() || statuses.isNotEmpty()) {
            val badges = Well().apply {
                pad(p(8f))
                defaults().padRight(p(8f))
                for (promotion in promos) {
                    add(Thing.create(Thing.Kind.Promotion, promotion.name, 38f, tip = "${promotion.name.tr(true)}\n${promotion.getDescription(emptyList()).tr()}"))
                        .size(p(38f))
                }
                for (status in statuses) {
                    val group = ImageGetter.getPromotionPortrait(status.name)
                    val turnsLeft = "${status.turnsLeft}${Fonts.turn}".toLabel(fontSize = 8)
                        .surroundWithCircle(15f, color = ImageGetter.CHARCOAL)
                    group.addActor(turnsLeft)
                    turnsLeft.setPosition(group.width, 0f, Align.bottomRight)
                    hover(group, status.name.tr(true))
                    add(group).size(p(38f))
                }
            }
            popup.add(badges).growX().padBottom(p(8f)).row()
        }

        val buttons = Table().apply { defaults().padRight(p(8f)) }
        if (world.canChangeState) {
            buttons.add(Key("Rename", KeyTone.Dark) {
                popup.close()
                UnitRenamePopup(world, unit) { world.shouldUpdate = true }
            }).height(p(34f))
        }
        buttons.add(Key("Civilopedia", KeyTone.Dark) {
            popup.close()
            world.openCivilopedia(base.makeLink())
        }).height(p(34f))
        popup.add(buttons).left().row()
        popup.addCloseButton()
        popup.open()
    }

    private fun focus(unit: MapUnitView) {
        world.mapHolder.setCenterPosition(unit.getTile().position(), immediately = false, selectUnit = false)
        world.shouldUpdate = true
    }

    private fun statWell(icon: Actor, value: String, description: String, action: () -> Unit) = Well().apply {
        pad(0f)
        add(icon).size(p(20f)).padRight(p(8f))
        add(HudStyle.label(value, 17f, medium = true, translate = false))
        touchable = Touchable.enabled
        onClickSuppressive(action = action)
        hover(this, description)
    }

    private fun place(actor: Actor, x: Float, y: Float, width: Float, height: Float) {
        content.addActor(actor)
        actor.setBounds(p(x), p(148f - y - height), p(width), p(height))
    }

    private fun p(points: Float) = HudStyle.points(points)
}

internal fun unitPortrait(unit: MapUnitView, size: Float, tone: Ring.Tone = Ring.Tone.Green): Ring {
    val kind = Thing.Kind.Unit
    return Ring(Thing.painting(kind, unit.name), ImageGetter.getDrawable(kind.icon(unit.name)),
        size, unit.unitHealth / 100f, tone)
}
