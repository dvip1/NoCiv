package com.unciv.ui.screens.diplomacyscreen

import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.Constants
import com.unciv.UncivGame
import com.unciv.logic.civilization.Civilization
import com.unciv.logic.civilization.diplomacy.RelationshipLevel
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.components.input.onClick
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.basescreen.BaseScreen

/**
 * This is meant to be used for any kind of civ introduction - [DiplomacyScreen],
 * [AlertPopup][com.unciv.ui.worldscreen.AlertPopup] [types][com.unciv.logic.civilization.AlertType] WarDeclaration, FirstContact etc.
 *
 * @param civInfo The civilization to display
 * @param hello Optional additional message
 */
class LeaderIntroTable (
    civInfo: Civilization,
    hello: String = ""
): Table(BaseScreen.skin) {
    /**
     * Build either a Table(icon, leaderName <br> hello) or
     * a Table(Portrait, Table(leaderName, icon <br> hello))
     *
     * City states in vanilla have leaderName=="" - but don't test CS, test leaderName to allow modding CS to have portraits
     */
    init {
        defaults().align(Align.center)
        val nation = civInfo.nation
        val leaderPortraitFile = "LeaderIcons/" + nation.leaderName
        val leaderLabel = civInfo.getLeaderDisplayName().toLabel(fontSize = Constants.headingFontSize, hideIcons = true)
        val nationIndicator = ImageGetter.getNationPortrait(nation, 24f)
        if (nation.leaderName.isNotEmpty() && ImageGetter.imageExists(leaderPortraitFile)) {
            val nameTable = Table()
            nameTable.add(leaderLabel)
            nameTable.add(nationIndicator).pad(0f, 10f, 5f, 0f).row()
            if (hello.isNotEmpty())
                nameTable.add(hello.toLabel()).colspan(2)
            add(ImageGetter.getImage(portraitForMood(civInfo, leaderPortraitFile))).size(100f)
                .padRight(10f)
            add(nameTable)
        } else {
            add(nationIndicator).pad(0f, 0f, 5f, 10f)
            add(leaderLabel).row()
            if (hello.isNotEmpty())
                add(hello.toLabel()).colspan(2)
        }

        onClick {
            UncivGame.Current.screen?.openCivilopedia(civInfo.nation.makeLink())
        }
    }

    /**
     * A portrait can have faces for moods, named like "[portrait] - Angry".
     * One is only used if it comes with the portrait itself, so that a mod's portrait keeps its own face.
     */
    private fun portraitForMood(civInfo: Civilization, portrait: String): String {
        val mood = mood(civInfo) ?: return portrait
        val moodPortrait = "$portrait - $mood"
        val texture = ImageGetter.getDrawableOrNull(moodPortrait)?.region?.texture
        return if (texture === ImageGetter.getDrawable(portrait).region.texture) moodPortrait else portrait
    }

    /** What an AI leader feels about the current player, which the diplomacy screen tells anyway */
    private fun mood(civInfo: Civilization): String? {
        if (civInfo.isDefeated()) return "Sad"
        val viewingCiv = civInfo.gameInfo.getCurrentPlayerCivilization()
        if (civInfo == viewingCiv || civInfo.isHuman() || !civInfo.knows(viewingCiv)) return null
        if (civInfo.isAtWarWith(viewingCiv)) return "Angry"
        return when (civInfo.getDiplomacyManager(viewingCiv)!!.relationshipLevel()) {
            RelationshipLevel.Unforgivable -> "Disdainful"
            RelationshipLevel.Enemy -> "Stern"
            RelationshipLevel.Competitor -> "Doubtful"
            RelationshipLevel.Afraid -> "Concerned"
            RelationshipLevel.Friend, RelationshipLevel.Ally -> "Pleased"
            RelationshipLevel.Neutral, RelationshipLevel.Favorable -> null
        }
    }
}
