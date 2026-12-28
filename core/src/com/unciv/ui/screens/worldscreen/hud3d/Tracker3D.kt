package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Button
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.UncivGame
import com.unciv.models.UncivSound
import com.unciv.models.translations.tr
import com.unciv.ui.components.UncivTooltip.Companion.addTooltip
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.extensions.toStringSigned
import com.unciv.ui.components.fonts.Fonts
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onClick
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.diplomacyscreen.DiplomacyScreen
import com.unciv.ui.screens.espionage.EspionageScreen
import com.unciv.ui.screens.overviewscreen.EmpireOverviewCategories
import com.unciv.ui.screens.pickerscreens.PolicyPickerScreen
import com.unciv.ui.screens.pickerscreens.TechPickerScreen
import com.unciv.ui.screens.worldscreen.WorldScreen
import kotlin.math.ceil

/** One button for each of the large screens, below the left end of the top bar */
internal class Launcher3D(private val worldScreen: WorldScreen) : Table() {
    fun update() {
        clear()
        val view = worldScreen.selectedGameView.civView
        val game = worldScreen.game
        if (view.cities().isNotEmpty())
            add("Technologies", Image(GlyphIcons.getFromDisc("StatIcons/Science")), null) { game.pushScreen { TechPickerScreen(view.getCiv()) } }
        if (view.hasAdoptedPolicies() || view.canAdoptPolicy())
            add("Policies", ImageGetter.getImage("OtherIcons/Policies"), KeyboardBinding.SocialPolicies, view.canAdoptPolicy()) {
                game.pushScreen { PolicyPickerScreen(worldScreen.selectedCiv, worldScreen.canChangeState) }
            }
        if (!view.isDefeated() && !view.isSpectator() && view.getKnownCivs().any { it != view && !it.isBarbarian() })
            add("Diplomacy", ImageGetter.getImage("OtherIcons/DiplomacyW"), KeyboardBinding.Diplomacy) { game.pushScreen { DiplomacyScreen(worldScreen.selectedGameView.civView) } }
        if (worldScreen.gameInfo.isEspionageEnabled() && worldScreen.selectedCiv.espionageManager.spyList.isNotEmpty())
            add("Espionage", ImageGetter.getImage("OtherIcons/Espionage"), KeyboardBinding.Espionage) {
                if (worldScreen.bottomUnitTable.selectedSpy != null) worldScreen.bottomUnitTable.selectSpy(null)
                game.pushScreen { EspionageScreen(worldScreen.selectedCiv, worldScreen) }
            }
        add("Overview", ImageGetter.getImage("OtherIcons/Cities"), KeyboardBinding.EmpireOverview) { worldScreen.openEmpireOverview() }
        if (worldScreen.tutorialTaskTable.isCollapsed3D())
            add("Tutorials", ImageGetter.getImage("OtherIcons/HiddenTutorialTask"), null) {
                UncivGame.Current.isTutorialTaskCollapsed = false
                worldScreen.shouldUpdate = true
            }
        pack()
    }

    private fun add(name: String, icon: Image, binding: KeyboardBinding?, isWaiting: Boolean = false, action: () -> Unit) {
        val button = Button(BaseScreen.skin)
        if (isWaiting) {
            Hud3D.markSelected(button, true)
            icon.color = Hud3D.brightGold
        } else icon.color = Hud3D.ivory
        button.add(icon).size(23f).pad(4.5f)
        if (binding != null) button.onActivation(UncivSound.Paper, binding) { action() } else button.onActivation(UncivSound.Paper) { action() }
        button.addTooltip(name, 24f, always = true, targetAlign = Align.bottom, tipAlign = Align.top, hideIcons = true)
        add(button).size(38f).padRight(5f)
    }
}

/** What the civilization is working towards, below its current research: the next policy, the next golden age */
internal class Goals3D(private val worldScreen: WorldScreen) : Table() {
    fun update(contentWidth: Float) {
        clear()
        val civ = worldScreen.selectedCiv
        if (civ.cities.isEmpty()) return pack()

        if (worldScreen.gameInfo.ruleset.policyBranches.isNotEmpty()) {
            val needed = civ.policies.getCultureNeededForNextPolicy()
            val stored = civ.policies.storedCulture
            val perTurn = civ.stats.statsForNextTurn.culture
            val canAdopt = civ.policies.canAdoptPolicy()
            row("StatIcons/Culture", if (canAdopt) "Pick a policy" else "Next policy", when {
                canAdopt -> ""
                perTurn <= 0f -> Fonts.infinity.toString()
                else -> ceil((needed - stored) / perTurn).toInt().coerceAtLeast(1).tr() + Fonts.turn
            }, stored / needed.toFloat(), policyColor, contentWidth, canAdopt, {
                "${"Next policy".tr()}: ${stored.tr()}/${needed.tr()}\n${"Culture".tr()}: ${perTurn.toInt().toStringSigned()}"
            }) { worldScreen.game.pushScreen { PolicyPickerScreen(worldScreen.selectedCiv, worldScreen.canChangeState) } }
        }

        val ages = civ.goldenAges
        val needed = ages.happinessRequiredForNextGoldenAge()
        val happiness = civ.getHappiness()
        val isGolden = ages.isGoldenAge()
        row("StatIcons/Happiness", "Golden Age", when {
            isGolden -> ages.turnsLeftForCurrentGoldenAge.tr() + Fonts.turn
            happiness <= 0 -> Fonts.infinity.toString()
            else -> ceil((needed - ages.storedHappiness) / happiness.toFloat()).toInt().coerceAtLeast(1).tr() + Fonts.turn
        }, if (isGolden) 1f else ages.storedHappiness / needed.toFloat(), Hud3D.brightGold, contentWidth, isGolden, {
            "${"Golden Age".tr()}: ${ages.storedHappiness.tr()}/${needed.tr()}\n${"Happiness".tr()}: ${happiness.toStringSigned()}"
        }) { worldScreen.openEmpireOverview(EmpireOverviewCategories.Stats) }
        pack()
    }

    private fun row(icon: String, name: String, turns: String, progress: Float, color: Color, width: Float, isImportant: Boolean, tooltip: () -> String, action: () -> Unit) {
        val row = Table()
        row.touchable = Touchable.enabled
        row.add(ImageGetter.getImage(icon)).size(20f).padLeft(17f).padRight(ICON_COLUMN - 37f)
        val right = Table()
        right.add(name.tr(hideIcons = true).toLabel(if (isImportant) Hud3D.brightGold else Hud3D.ivory, 14)).left().expandX()
        right.add(turns.toLabel(Hud3D.ivory, 14)).right().row()
        val barWidth = width - ICON_COLUMN
        right.add(ImageGetter.ProgressBar(barWidth, 3f, false).setBackground(track).setProgress(color, progress.coerceIn(0f, 1f))).size(barWidth, 3f).colspan(2)
        row.add(right).width(barWidth)
        row.onClick(UncivSound.Paper) { action() }
        row.addTooltip(" ", 24f, always = true, targetAlign = Align.bottomRight, tipAlign = Align.topLeft, hideIcons = true, dynamicTextProvider = tooltip)
        add(row).padTop(7f).row()
    }

    private companion object {
        /** Lines the names up with that of the current research */
        const val ICON_COLUMN = 69f
        val policyColor: Color = Color.valueOf("#b388e8")
        val track: Color = Color.valueOf("#0b131dff")
    }
}
