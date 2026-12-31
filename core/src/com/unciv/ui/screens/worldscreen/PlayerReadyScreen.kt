package com.unciv.ui.screens.worldscreen

import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.unciv.Constants
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle
import com.unciv.ui.screens.worldscreen.hud3d.PlayerReadyDesk

class PlayerReadyScreen(worldScreen: WorldScreen) : BaseScreen() {
    private var prototypeDesk: PlayerReadyDesk? = null

    init {
        if (HudStyle.active) {
            val desk = PlayerReadyDesk(stage.width, stage.height, worldScreen) {
                game.replaceCurrentScreen { worldScreen }
            }
            prototypeDesk = desk
            stage.addActor(desk)
        } else {
            val table = Table()
            table.touchable = Touchable.enabled
            val curCiv = worldScreen.selectedGameView.civView
            table.background = skinStrings.getUiBackground(
                "PlayerReadyScreen/Background",
                tintColor = curCiv.getOuterColor()
            )

            table.add("[${curCiv.civName}] ready?".toLabel(curCiv.getInnerColor(), Constants.headingFontSize))

            table.onActivation {
                game.replaceCurrentScreen{ worldScreen }
            }
            // Doing this separately instead of passing the binding to onActivation avoids the tooltip
            table.keyShortcuts.add(KeyboardBinding.NextTurnAlternate)
            table.setFillParent(true)
            stage.addActor(table)
        }
    }

    override fun dispose() {
        prototypeDesk?.dispose()
        prototypeDesk = null
        super.dispose()
    }
}
