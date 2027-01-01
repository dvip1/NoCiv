package com.unciv.ui.screens.pickerscreens

import com.unciv.logic.civilization.Civilization
import com.unciv.logic.map.mapunit.actions.UnitActionProblems
import com.unciv.models.ruleset.Belief
import com.unciv.models.ruleset.BeliefType
import com.unciv.models.ruleset.unique.GameContext
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.UncivSound
import com.unciv.models.translations.tr
import com.unciv.ui.audio.SoundPlayer
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle
import com.unciv.ui.screens.worldscreen.hud3d.PantheonDesk

class PantheonPickerScreen(
    choosingCiv: Civilization
) : ReligionPickerScreenCommon(choosingCiv) {
    private var selectedPantheon: Belief? = null
    private val selection = Selection()

    init {
        if (HudStyle.active) {
            pickerPane.remove()
            stage.addActor(PantheonDesk(this, choosingCiv, ruleset.beliefs.values.filter { it.type == BeliefType.Pantheon },
                unavailable = ::beliefProblem, isFree = choosingCiv.religionManager.usingFreeBeliefs()) { choice ->
                SoundPlayer.play(UncivSound.Choir)
                val manager = choosingCiv.religionManager
                manager.chooseBeliefs(listOf(choice), useFreeBeliefs = manager.usingFreeBeliefs())
                game.popScreen()
            })
        } else buildLegacy()
    }

    private fun buildLegacy() {
        topTable.defaults().pad(10f).fillX()

        for (belief in ruleset.beliefs.values) {
            if (belief.type != BeliefType.Pantheon) continue
            val beliefButton = getBeliefButton(belief, withTypeLabel = false)
            val reason = beliefProblem(belief)
            if (reason == null) {
                beliefButton.onClickSelect(selection, belief) {
                    selectedPantheon = belief
                    pick("Follow [${belief.name}]".tr())
                }
            } else {
                beliefButton.disable(redDisableColor, UnitActionProblems.notAvailableToYou)
            }
            topTable.add(beliefButton).row()
        }

        setOKAction("Choose a pantheon") {
            chooseBeliefs(listOf(selectedPantheon!!), useFreeBeliefs = usingFreeBeliefs())
        }
    }
    private fun beliefProblem(belief: Belief): String? {
        val religion = choosingCiv.religionManager.getReligionWithBelief(belief)
        if (religion != null) {
            val founder = religion.foundingCiv
            if (founder == choosingCiv || choosingCiv.knows(founder))
                return "[${founder.civName}] has it"
            return "Another religion already has this belief"
        }
        return if (beliefIsAllowed(belief, choosingCiv)) null else UnitActionProblems.notAvailableToYou
    }

    fun beliefIsAllowed(belief: Belief, choosingCiv: Civilization): Boolean {
        if (belief.getMatchingUniques(UniqueType.OnlyAvailable, GameContext.IgnoreConditionals)
                .any { !it.conditionalsApply(choosingCiv.state) })
            return false
        if (belief.getMatchingUniques(UniqueType.Unavailable, choosingCiv.state).any())
            return false
        return true
    }
}
