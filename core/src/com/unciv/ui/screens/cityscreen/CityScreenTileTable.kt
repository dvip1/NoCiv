package com.unciv.ui.screens.cityscreen

import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.utils.Align
import com.unciv.models.stats.Stat
import com.unciv.ui.audio.SoundPlayer
import com.unciv.ui.components.extensions.disable
import com.unciv.ui.components.extensions.enableUnless
import com.unciv.ui.components.extensions.isEnabled
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.extensions.toTextButton
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onClick
import com.unciv.ui.components.widgets.BasicTileInfo
import com.unciv.ui.popups.AnimatedMenuPopup
import com.unciv.ui.popups.AnimatedMenuPopup.Companion.addContextMenu
import com.unciv.ui.popups.ToastPopup
import com.unciv.view.CityView
import com.unciv.view.ForeignCityView
import com.unciv.view.TileView

class CityScreenTileTable(
    private val cityScreen: CityScreen,
    override val cityView: CityView = cityScreen.cityView
) : BasicTileInfo(
    cityScreen, cityView.viewingCiv(),
    cityView,
    cityScreen.isSpying,
    "CityScreen/CityScreenTileTable/InnerTable", 2f, "CityScreen/CityScreenTileTable/Background"
) {
    // For pick-up by UiElementDocsWriter
    // skinStrings.getUiBackground("CityScreen/CityScreenTileTable/InnerTable")
    // skinStrings.getUiBackground("CityScreen/CityScreenTileTable/Background")

    override fun Table.addAdditionalContent(tileView: TileView) {
        if (cityView.canBuyTile(tileView))
            addBuyTileButton(tileView)

        addClickableCityReference(tileView.owningCity(), "Owned")
        addClickableCityReference(tileView.getWorkingCity(), "Worked")

        if (cityView.isWorked(tileView)) {
            if (tileView.isLocked())
                addLockOrUnlockButton(tileView, "Unlock", CityView::tryUnlockTile)
            else
                addLockOrUnlockButton(tileView, "Lock", CityView::tryLockTile)
        }

        if (tileView.isCityCenter()) {
            val otherCityView = tileView.owningCity()?.tryGetCityView()
            if (otherCityView != null && otherCityView != cityView)
                add("Move to city".toTextButton().onClick { jumpToCity(otherCityView) })
        }
    }

    private fun Table.addBuyTileButton(tileView: TileView) {
        val goldCostOfTile = cityView.getGoldCostOfTile(tileView)
        val buyTileButton = "Buy for [$goldCostOfTile] gold".toTextButton()
        buyTileButton.onActivation(binding = KeyboardBinding.BuyTile) {
            buyTileButton.disable()
            cityScreen.askToBuyTile(tileView)
        }
        buyTileButton.addContextMenu { TileBuyMenu(buyTileButton) }
        buyTileButton.enableUnless(when {
            !cityScreen.canChangeState -> cityScreen.getProblemWithChanges()
            !cityView.viewingCiv().hasStatToBuy(Stat.Gold, goldCostOfTile) ->
                "Needs [$goldCostOfTile] [Gold], you have [${cityView.viewingCiv().gold}]"
            else -> null
        })
        add(buyTileButton).padTop(5f).row()
        if (cityScreen.canChangeState && TileRings(cityView).getTiles(cityView.getWorkRange()).size >= 2) {
            val buyRingButton = "Buy multiple tiles...".toTextButton()
            buyRingButton.onClick { TileBuyMenu(buyRingButton) }
            add(buyRingButton).padTop(4f).row()
        }
    }

    private fun Table.addLockOrUnlockButton(tileView: TileView, label: String, action: CityView.(TileView) -> Boolean) {
        val lockButton = label.toTextButton()
        lockButton.onClick {
            cityView.action(tileView)
            update(tileView)
            cityScreen.updateAsync()
        }
        if (!cityScreen.canChangeState) lockButton.enableUnless(cityScreen.getProblemWithChanges())
        add(lockButton).padTop(5f).row()
    }

    private fun Table.addClickableCityReference(otherCity: ForeignCityView?, ref: String) {
        if (otherCity == null) return
        val label = "$ref by [${otherCity.name}]".toLabel()
        add(label).row()
        val otherCityView = otherCity.tryGetCityView() ?: return
        if (otherCityView == cityView) return
        label.onClick { jumpToCity(otherCityView) }
    }

    private fun jumpToCity(otherCityView: CityView) {
        cityScreen.game.replaceCurrentScreen { CityScreen(otherCityView) }
    }

    private inner class TileBuyMenu(buyTileButton: TextButton) : AnimatedMenuPopup(stage, buyTileButton) {
        override fun createContentTable(): Table? {
            val rings = TileRings(cityView)
            val choices = rings.getChoices()
            if (choices.isEmpty()) return null
            return super.createContentTable()!!.apply {
                add("Currently you have [${cityView.viewingCiv().gold}] [Gold].".toLabel(alignment = Align.center)).growX().row()
                for ((ring, tiles, cost) in choices) {
                    val text = "Buy [$tiles] tiles in ring [$ring] for [$cost][${Stat.Gold.character}]"
                    val button = getButton(text, KeyboardBinding.None) { buyRing(rings, ring, tiles) }
                    button.isDisabled = !cityScreen.canChangeState || cost > cityView.viewingCiv().gold
                    add(button).row()
                }
            }
        }

        private fun buyRing(rings: TileRings, ring: Int, tiles: Int) {
            val bought = rings.buy(ring)
            SoundPlayer.playRepeated(Stat.Gold.purchaseSound, bought.coerceIn(1, 3))
            val newScreen = CityScreen(cityView)
            cityScreen.game.replaceCurrentScreen { newScreen } // update doesn't redo the tiles
            if (bought < tiles) ToastPopup("Bought [$bought] of [$tiles] tiles", newScreen)
        }
    }
}
