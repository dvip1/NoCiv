package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Button
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Scaling
import com.unciv.logic.civilization.Civilization
import com.unciv.models.ruleset.tile.ResourceType
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.stats.Stat
import com.unciv.models.translations.tr
import com.unciv.ui.components.MayaCalendar
import com.unciv.ui.components.YearTextUtil
import com.unciv.ui.components.extensions.toStringSigned
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onRightClick
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.overviewscreen.EmpireOverviewCategories
import com.unciv.ui.screens.pickerscreens.PolicyPickerScreen
import com.unciv.ui.screens.pickerscreens.TechPickerScreen
import com.unciv.ui.screens.victoryscreen.VictoryScreen
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.mainmenu.WorldScreenMenuPopup
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarResources
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarStats
import kotlin.math.roundToInt

internal class TopStrip(
    private val world: WorldScreen,
    stats: WorldScreenTopBarStats,
    private val resources: WorldScreenTopBarResources,
) : Table() {
    private val science = Amount(YieldIcon.Science, size = 22f)
    private val culture = Amount(YieldIcon.Culture, size = 22f)
    private val faith = Amount(YieldIcon.Faith, size = 22f)
    private val gold = Amount(YieldIcon.Gold, size = 22f)
    private val happiness = Amount(YieldIcon.Happiness, size = 22f)
    private val strategic = Table()
    private val turns = HudStyle.label("", 15.5f, Color.valueOf("#d8d3c2"), translate = false)
    private val year = HudStyle.label("", 15.5f, HudStyle.quiet, translate = false)
    private val supply = Symbol("shield", 22f, "OtherIcons/ExclamationMark", HudStyle.bad)
    private val supplyCell: com.badlogic.gdx.scenes.scene2d.ui.Cell<Symbol?>

    init {
        touchable = Touchable.childrenOnly
        background = ImageGetter.getWhiteDotDrawable().tint(Color.BLACK)
        val row = Table()
        val gap = HudStyle.points(20f)
        fun stat(amount: Amount, tip: () -> String, action: () -> Unit) {
            amount.touchable = Touchable.enabled
            amount.name = "strip-${amount.kind}"
            amount.onActivation(action)
            hoverCard(amount) { HoverCard.of(tip()) }
            row.add(amount).padRight(gap)
        }
        stat(science, { stats.formatStatBreakdown(Stat.Science) }) { world.game.pushScreen { TechPickerScreen(world.selectedCiv) } }
        if (world.gameInfo.ruleset.policyBranches.isNotEmpty())
            stat(culture, { stats.formatStatBreakdown(Stat.Culture) }) {
                world.game.pushScreen { PolicyPickerScreen(world.selectedCiv, world.canChangeState) }
            }
        if (world.gameInfo.isReligionEnabled()) stat(faith, { stats.formatStatBreakdown(Stat.Faith) }) {
            world.openEmpireOverview(EmpireOverviewCategories.Religion)
        }
        stat(gold, { stats.formatStatBreakdown(Stat.Gold) }) { world.openEmpireOverview(EmpireOverviewCategories.Stats) }
        stat(happiness, stats::formatHappinessBreakdown) { world.openEmpireOverview(EmpireOverviewCategories.Stats) }
        row.add(strategic)
        row.add().growX().minWidth(0f)
        supply.onActivation { world.openEmpireOverview(EmpireOverviewCategories.Units) }
        hoverCard(supply) {
            HoverCard("Supply Deficit".tr(), world.selectedCiv.stats.getUnitSupplyDeficit().tr())
                .words("Increase your supply or reduce the amount of units to remove the production penalty".tr())
        }
        supplyCell = row.add<Symbol?>(null)
        val calendar = Table().apply {
            add(turns).padRight(gap)
            add(year)
            touchable = Touchable.enabled
            onActivation {
                if (world.selectedCiv.isLongCountDisplay())
                    MayaCalendar.openPopup(world.game.screen ?: world, world.selectedCiv, world.gameInfo.getYear()) { openVictory() }
                else openVictory()
            }
            hover(this, "Victory status")
        }
        row.add(calendar).padRight(gap)
        val help = Button(Button.ButtonStyle()).apply {
            add(HudStyle.label("?", 20f, medium = true, translate = false))
            onActivation { world.openCivilopedia() }
            hover(this, "Civilopedia")
        }
        row.add(help).width(HudStyle.points(16f)).padRight(gap)
        val menu = Button(Button.ButtonStyle()).apply {
            val lines = Table()
            repeat(3) { lines.add(ImageGetter.getDot(HudStyle.text)).size(HudStyle.points(22f), HudStyle.points(2f))
                .padBottom(if (it == 2) 0f else HudStyle.points(4f)).row() }
            add(lines)
            onActivation(binding = KeyboardBinding.Menu) { openMenu() }
            onRightClick { openMenu(true) }
            name = "map-menu"
        }
        row.add(menu).width(HudStyle.points(22f)).height(HudStyle.points(28f))
        add(row).grow().pad(0f, HudStyle.points(10f), 0f, HudStyle.points(14f)).row()
        add(ImageGetter.getDot(Color.valueOf("#8f8163"))).height(HudStyle.points(2f)).growX()
    }

    fun update(civ: Civilization) {
        val next = civ.stats.statsForNextTurn
        fun rate(amount: Float) = amount.roundToInt().toStringSigned()
        science.label.setText(rate(next.science))
        culture.label.setText(rate(next.culture))
        faith.label.setText("${civ.religionManager.storedFaith.tr()} (${rate(next.faith)})")
        gold.label.setText("${civ.gold.tr()} (${rate(next.gold)})")
        happiness.label.setText(civ.getHappiness().tr())
        happiness.label.style.fontColor = if (civ.getHappiness() < 0) HudStyle.bad else HudStyle.happiness
        updateStrategic(civ)
        turns.setText("Turn [${world.gameInfo.turns}] / [${world.gameInfo.gameParameters.maxTurns}]".tr())
        year.setText(YearTextUtil.toYearText(world.gameInfo.getYear(), civ.isLongCountDisplay()))
        if (civ.stats.getUnitSupplyDeficit() > 0) supplyCell.setActor(supply).size(HudStyle.points(22f)).padRight(HudStyle.points(10f))
        else supplyCell.clearActor()
    }

    /** Only what the empire has or owes: an empty place would say nothing */
    private fun updateStrategic(civ: Civilization) {
        strategic.clearChildren()
        val amounts = civ.getCivResourcesByName()
        for (resource in world.gameInfo.ruleset.tileResources.values) {
            val amount = amounts[resource.name] ?: 0
            if (amount == 0 || resource.resourceType != ResourceType.Strategic || resource.isCityWide
                || resource.hasUnique(UniqueType.NotShownOnWorldScreen, civ.state)) continue
            val perTurn = if (!resource.isStockpiled) 0
                else civ.getCivResourceSupply().firstOrNull { it.resource == resource }?.amount ?: 0
            val picture = Thing.relief(Thing.Kind.Resource, resource.name) ?: ImageGetter.getDrawable(Thing.Kind.Resource.icon(resource.name))
            strategic.add(Table().apply {
                name = "strip-${resource.name}"
                add(Image(picture, Scaling.fit)).size(HudStyle.points(22f)).padRight(HudStyle.points(6f))
                add(HudStyle.label(amount.tr() + if (perTurn == 0) "" else " (${perTurn.toStringSigned()})", 16f,
                    if (amount < 0) HudStyle.bad else HudStyle.text, medium = true, translate = false))
                touchable = Touchable.enabled
                onActivation { world.openEmpireOverview(EmpireOverviewCategories.Resources) }
                hoverCard(this) { HoverCard.of(resources.formatResourceBreakdown(resource)) }
            }).padRight(HudStyle.points(20f))
        }
    }

    /** It belongs to the map. This strip is part of other screens too, where nobody would see it. */
    private fun openMenu(expertMode: Boolean = false) {
        if (world.game.screen !== world) world.game.resetToWorldScreen()
        WorldScreenMenuPopup(world, expertMode)
    }

    private fun openVictory() {
        world.game.pushScreen { VictoryScreen(world) }
    }
}
