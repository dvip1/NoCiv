package com.unciv.ui.components.tilegroups.citybutton

import com.unciv.ui.screens.worldscreen.hud3d.Hud3D
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle
import com.unciv.ui.screens.worldscreen.hud3d.Nation
import com.unciv.ui.screens.worldscreen.hud3d.Thing
import com.unciv.ui.screens.worldscreen.hud3d.hover
import com.unciv.Constants
import com.unciv.view.getCivInnerColor
import com.unciv.view.getCurrentConstruction
import com.unciv.view.getNationOuterColor
import com.unciv.view.isCityState
import com.unciv.view.isGrowing
import com.unciv.view.isStarving
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.utils.Align
import com.unciv.GUI
import com.unciv.models.ruleset.INonPerpetualConstruction
import com.unciv.models.ruleset.PerpetualConstruction
import com.unciv.models.translations.tr
import com.unciv.ui.components.extensions.darken
import com.unciv.ui.components.extensions.toGroup
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.fonts.Fonts
import com.unciv.ui.components.widgets.BorderedTable
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.images.padTopDescent
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.view.CityView
import com.unciv.view.ForeignCityView

/**
 *  This is the main "button" inside [CityButton], the one with a rounded edge look,
 *  excluding the air units / defence badges above and influence / status indicators below.
 *
 *  It's the only touchable component of `CityButton`.
 *
 *  Components (* only if you're allowed to see - you're owner, spectator, debug flag):
 *  - population number
 *  - pop growth bar (vertical)*
 *  - capital indicator icon
 *  - name
 *  - religion icon (unless [forPopup] is `true`)
 *  - construction turns to completion* ('∞' for perpetual constructions, "-" for idle)
 *  - construction progress bar* (showing 0% for perpetual constructions)
 *  - construction icon* (perpetual ones show empty space instead)
 *  - nation or city-state icon (unless yours)
 */
internal class CityTable(
    city: ForeignCityView,
    forPopup: Boolean = false
) : BorderedTable(
    path = "WorldScreen/CityButton/IconTable",
    defaultBgShape = BaseScreen.skinStrings.roundedEdgeRectangleMidShape,
    defaultBgBorder = BaseScreen.skinStrings.roundedEdgeRectangleMidBorderShape
) {
    private val ribbon = HudStyle.active
    private val barHeight get() = if (ribbon) HudStyle.points(18f) else if (Hud3D.isActive) 22f else 30f
    private val labelColor = if (ribbon && city.owningCiv().getNation().name in Nation.enamel) HudStyle.text else city.getCivInnerColor()

    init {
        isTransform = false
        touchable = Touchable.enabled
        pad(0f, 4f, 0f, 4f) // outer pad left and right

        val selectedCiv = GUI.getSelectedPlayer()
        when {
            city.isOwnedByViewer() -> {
                borderOnTop = true
                borderSize = if (Hud3D.isActive) 2.5f else 4f
                bgBorderColor = Color.valueOf("#E9E9AC")
            }
            city.isAtWarWith(selectedCiv) -> {
                borderSize = if (Hud3D.isActive) 2.5f else 4f
                bgBorderColor = Color.valueOf("#E63200")
            }
            else -> {
                borderSize = 2f
                bgBorderColor = ImageGetter.CHARCOAL
            }
        }
        bgColor = city.getNationOuterColor().cpy().apply { a = 0.9f }
        if (ribbon) {
            bgColor = Nation.enamelColor(city.owningCiv().getNation()).cpy()
            bgBorderColor = Color.valueOf("#b09a6c")
            borderOnTop = true
            borderSize = HudStyle.points(3.5f)
        }

        val detailedCityView = city.tryGetCityView()

        addCityPopNumber(city)

        if (detailedCityView != null)
            addCityGrowthBar(detailedCityView)

        addCityText(city, forPopup)

        if (detailedCityView != null)
            addCityConstruction(detailedCityView)

        if (!city.isOwnedByViewer())
            addCivIcon(city)
    }

    private fun addCityPopNumber(city: ForeignCityView) {
        val text = city.getPopulationCount().tr()
        val popLabel = if (ribbon) HudStyle.label(text, 15f, labelColor, medium = true, translate = false).apply { setAlignment(Align.center) }
            else text.toLabel(fontColor = labelColor, fontSize = if (Hud3D.isActive) 16 else 18, alignment = Align.center)
        add(popLabel).minWidth(if (ribbon) HudStyle.points(18f) else 26f)
    }

    private fun addCityGrowthBar(city: CityView) {
        val table = Table()
        fun calcGrowthPercentage(food: Int) = (food.toFloat() / city.getFoodToNextPopulation()).coerceIn(0f, 1f)
        val isGrowing = city.isGrowing()
        val isStarving = city.isStarving()

        val growthPercentage = calcGrowthPercentage(city.getFoodStored())
        val growthBar = ImageGetter.getProgressBarVertical(
            4f, barHeight,
            if (isStarving) 1.0f else growthPercentage,
            if (isStarving) Color.RED else CityButton.ColorGrowth,
            ImageGetter.CHARCOAL, 1f
        )
        growthBar.color.a = 0.8f
        if (isGrowing) {
            val nextTurnPercentage = calcGrowthPercentage(city.foodForNextTurn() + city.getFoodStored())
            growthBar.setSemiProgress(CityButton.ColorGrowth.cpy().darken(0.4f), nextTurnPercentage, 1f)
        }

        val turnLabelText = when {
            isGrowing -> {
                val turnsToGrowth = city.getNumTurnsToNewPopulation()
                if (turnsToGrowth != null && turnsToGrowth < 100) turnsToGrowth.tr() else Fonts.infinity.toString()
            }
            isStarving -> {
                val turnsToStarvation = city.getNumTurnsToStarvation()
                if (turnsToStarvation != null && turnsToStarvation < 100) turnsToStarvation.tr() else Fonts.infinity.toString()
            }
            else -> "-"
        }
        val turnLabel = if (ribbon) HudStyle.label(turnLabelText, 13f, HudStyle.food, translate = false)
            else turnLabelText.toLabel(fontColor = labelColor, fontSize = 13)

        table.add(growthBar).padRight(2f)
        table.add(turnLabel).expandY().bottom()
        add(table).minWidth(6f).padLeft(2f)
    }

    private fun addCityText(city: ForeignCityView, forPopup: Boolean) {
        val textColor = labelColor
        val table = Table().apply { isTransform = false }

        if (city.isCapital()) {
            val capitalIcon = when {
                city.isCityState() -> ImageGetter.getNationIcon("CityState")
                    .apply { color = textColor }
                else -> ImageGetter.getImage("OtherIcons/Capital")
            }
            table.add(capitalIcon).size(if (ribbon) HudStyle.points(13f) else 20f).padRight(if (ribbon) 3f else 5f)
        }

        val cityName = if (ribbon) HudStyle.label(city.name.tr(hideIcons = true), 14.5f, textColor, medium = true, translate = false)
            .apply { setAlignment(Align.center); setEllipsis(true) }
        else city.name.toLabel(fontColor = textColor, fontSize = if (Hud3D.isActive) 16 else Constants.defaultFontSize, alignment = Align.center, hideIcons = true)
        val nameCell = table.add(cityName).growY().center()
        if (ribbon) nameCell.width(cityName.prefWidth.coerceIn(HudStyle.points(55f), HudStyle.points(124f)))
        else nameCell.padTopDescent()

        if (!forPopup) {
            val cityReligion = city.getMajorityReligion()
            if (cityReligion != null) {
                val religionImage = ImageGetter.getReligionIcon(cityReligion.getIconName()).apply {
                    color = textColor }.toGroup(20f)
                table.add(religionImage).size(20f).padLeft(5f)
            }
        }

        table.pack()
        add(table)
            .minHeight(if (ribbon) HudStyle.points(22f) else if (Hud3D.isActive) 27f else 34f)
            .padLeft(if (ribbon) HudStyle.points(4f) else 10f)
            .padRight(if (ribbon) HudStyle.points(4f) else 10f)
            .expandY().center()
    }

    private fun addCityConstruction(city: CityView) {
        val textColor = labelColor

        val cityConstructions = city.constructions
        val currentName = cityConstructions.currentConstructionName() // Once: a second read could see a different queue
        val cityCurrentConstruction = cityConstructions.getConstruction(currentName)

        val progressTable = Table()

        // There's two different "idle" states: No entry in the queue and PerpetualConstruction.idle queued.
        // getCurrentConstruction does not distinuish these, only currentConstructionName does. And we want the icon to only show in the second case.
        var nextTurnPercentage = 0f
        var percentage = 0f
        val icon = if (currentName.isEmpty()) {
            if (ribbon) com.unciv.ui.screens.worldscreen.hud3d.Disc("alert-blue", 26f, "OtherIcons/ExclamationMark") else null
        } else if (ribbon && cityCurrentConstruction is INonPerpetualConstruction) {
            val kind = if (cityCurrentConstruction is com.unciv.models.ruleset.unit.BaseUnit) Thing.Kind.Unit else Thing.Kind.Building
            Thing.create(kind, cityCurrentConstruction.name, 26f)
        } else ImageGetter.getConstructionPortrait(cityCurrentConstruction.name, if (Hud3D.isActive) 21f else 24f)
        val turns = when (cityCurrentConstruction) {
            PerpetualConstruction.Idle -> {
                "-"
            }
            is PerpetualConstruction -> {
                Fonts.infinity.toString()
            }
            else -> {
                cityCurrentConstruction as INonPerpetualConstruction
                val turnsToConstruction = cityConstructions.turnsToConstruction(cityCurrentConstruction.name)
                val workDone = cityConstructions.getWorkDone(cityCurrentConstruction.name).toFloat()
                val cost = city.getConstructionProductionCost(cityCurrentConstruction)
                fun getPercentage(done: Float) = (done / cost).coerceIn(0f, 1f)
                nextTurnPercentage = getPercentage(workDone + city.getCurrentCityStats().production)
                percentage = getPercentage(workDone)
                if (turnsToConstruction < 100) turnsToConstruction.tr() else "-"
            }
        }

        val productionBar = ImageGetter.getProgressBarVertical(4f, barHeight, percentage,
            CityButton.ColorConstruction, ImageGetter.CHARCOAL, 1f)
        productionBar.setSemiProgress(CityButton.ColorConstruction.cpy().darken(0.4f), nextTurnPercentage, 1f)
        productionBar.color.a = 0.8f

        val remaining: Label = if (ribbon) HudStyle.label(turns, 13f, HudStyle.production, translate = false) else turns.toLabel(textColor, 13)
        progressTable.add(remaining).expandY().bottom()
        progressTable.add(productionBar).padLeft(2f)

        add(progressTable).minWidth(6f).padRight(2f)
        if (ribbon && icon != null) add(icon).size(HudStyle.points(26f))
        else add(icon).minWidth(if (ribbon) HudStyle.points(18f) else 26f)
    }

    private fun addCivIcon(city: ForeignCityView) {
        val icon = when {
            city.owningCiv().getNation().isMajorCiv -> ImageGetter.getNationIcon(city.owningCiv().getNation().name)
            else -> ImageGetter.getImage("CityStateIcons/" + city.getCityStateTypeName())
        }
        icon.color = city.getCivInnerColor()

        add(icon.toGroup(20f)).minWidth(26f)
    }
}
