package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.unciv.models.translations.tr
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.overviewscreen.EmpireOverviewCategories
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.status.NextTurnAction
import com.unciv.ui.screens.worldscreen.status.NextTurnMenu

/** The look of the turn control; NextTurnButton still owns activation and keyboard shortcuts. */
internal class TurnDial(private val world: WorldScreen) : Table(), Disposable {
    private val textures = mutableMapOf<String, Texture?>()
    private val heading = Note("", blue = true, translate = false)
    private val face = Image()
    private var lastFace: String? = null

    val age = Table().apply {
        val note = prototypePatch("key-dark") ?: PanelShape.Note.create()
        background = note
        setSize(p(132f), p(30f))
        touchable = Touchable.enabled
        onActivation { world.openEmpireOverview(EmpireOverviewCategories.Stats) }
        hover(this, "Happiness saved for the next golden age")
    }
    private val ageText = HudStyle.label("", 15f, translate = false)
    val pending = Disc("alert-blue", 38f, "OtherIcons/ExclamationMark", "Pending decisions") {
        NextTurnMenu(world.stage, world.nextTurnButton, world)
    }.apply { name = "pending-decisions" }

    init {
        heading.label.setAlignment(Align.center)
        heading.label.setEllipsis(true)
        heading.label.setFontScale(HudStyle.textSize(14.5f) / com.unciv.ui.components.fonts.Fonts.ORIGINAL_FONT_SIZE)
        add(heading).width(p(180f)).height(p(36f)).row()
        add(face).size(p(196f))
        age.add(Good(YieldIcon.Sun, 19f)).size(p(19f)).padRight(p(9f))
        age.add(ageText)
    }

    fun update(action: NextTurnAction) {
        val display = when (action) {
            NextTurnAction.PickConstruction -> "Choose production"
            NextTurnAction.NextUnit -> "Unit needs orders"
            else -> action.getText(world)
        }
        heading.label.setText(display.tr().uppercase())
        hover(heading, display)
        val ages = world.selectedCiv.goldenAges
        val golden = ages.isGoldenAge()
        val dial = when (action) {
            NextTurnAction.PickConstruction -> "build"
            NextTurnAction.NextTurn -> "next"
            else -> "alert"
        }
        val art = (if (golden) "gold-" else "") + dial
        if (art != lastFace) {
            val texture = if (textures.containsKey(art)) textures[art] else InterfaceArt.openPicture("clock/$art.png").also { textures[art] = it }
            face.drawable = if (texture == null) ImageGetter.getDrawable(action.icon ?: "OtherIcons/Turn") else TextureRegionDrawable(TextureRegion(texture))
            lastFace = art
        }
        val ageLabel = if (golden) "Golden age, [${ages.turnsLeftForCurrentGoldenAge}] turns".tr()
            else "${ages.storedHappiness.tr()} / ${ages.happinessRequiredForNextGoldenAge().tr()}"
        ageText.setText(ageLabel)
        age.setSize(p(if (golden) 192f else 132f).coerceAtLeast(age.prefWidth + p(12f)), p(30f))
        pending.isVisible = action.kind != NextTurnAction.Kind.System && NextTurnAction.getPendingDecisions(world).any { it != action }
    }

    private fun p(value: Float) = HudStyle.points(value)

    override fun dispose() {
        for (texture in textures.values) texture?.dispose()
        textures.clear()
    }
}
