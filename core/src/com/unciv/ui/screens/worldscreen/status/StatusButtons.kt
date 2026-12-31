package com.unciv.ui.screens.worldscreen.status

import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Disposable
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle

class StatusButtons(
    val nextTurnButton: NextTurnButton
) : Table(), Disposable {
    var autoPlayStatusButton: AutoPlayStatusButton? = null
    var multiplayerStatusButton: MultiplayerStatusButton? = null
    var smallUnitButton: SmallUnitButton? = null
    private val padXSpace = 10f
    private val padYSpace = 5f
    
    init {
        add(nextTurnButton)
    }
    
    fun update(verticalWrap: Boolean) {
        clear()
        if(verticalWrap) {
            add(nextTurnButton)
            smallUnitButton?.let {
                row()
                add(it).padTop(padYSpace).right()
            }
            autoPlayStatusButton?.let {
                row()
                add(it).padTop(padYSpace).right()
            }
            multiplayerStatusButton?.let {
                row()
                add(it).padTop(padYSpace).right()
            }
        } else {
            multiplayerStatusButton?.let { add(it).padRight(padXSpace).top() }
            autoPlayStatusButton?.let { add(it).padRight(padXSpace).top() }
            smallUnitButton?.let { add(it).padRight(padXSpace).top() }
            add(nextTurnButton)
        }
        pack()
    }

    /** The next turn button at the bottom, everything else in a row above it */
    fun updateStacked() {
        clear()
        val others = listOfNotNull(multiplayerStatusButton, autoPlayStatusButton, smallUnitButton)
        if (others.isNotEmpty()) add(Table().apply {
            for (button in others) add(button).padLeft(padYSpace)
        }).padBottom(padYSpace).right().row()
        add(nextTurnButton).right()
        pack()
        val dial = nextTurnButton.dial
        if (dial != null) {
            addActor(dial.age)
            dial.age.setPosition(width - (nextTurnButton.width + dial.age.width) / 2f, HudStyle.points(2f))
            addActor(dial.pending)
            dial.pending.setPosition(width - nextTurnButton.width - HudStyle.points(18f), HudStyle.points(142f))
        }
    }

    override fun dispose() {
        nextTurnButton.dispose()
        autoPlayStatusButton?.dispose()
        multiplayerStatusButton?.dispose()
    }
}
