package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.models.translations.tr
import com.unciv.ui.components.extensions.toStringSigned
import com.unciv.ui.components.fonts.Fonts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.pickerscreens.PolicyPickerScreen
import com.unciv.ui.screens.pickerscreens.TechPickerScreen
import com.unciv.ui.screens.worldscreen.WorldScreen
import kotlin.math.ceil
import kotlin.math.roundToInt

internal class WorldTracker(private val world: WorldScreen) : Table() {
    private var expanded = true

    init {
        background = materialPatch(Material.Walnut, "edge") ?: PanelShape.Panel.create()
        pad(0f)
        top()
    }

    fun update() {
        clearChildren()
        if (world.selectedGameView.civView.cities().isEmpty()) {
            isVisible = false
            return
        }
        isVisible = true
        add(Table().apply {
            val lines = Table()
            repeat(3) {
                lines.add(ImageGetter.getDot(HudStyle.woodQuiet)).size(p(16f), p(2f)).padBottom(p(3f)).row()
            }
            lines.touchable = Touchable.enabled
            lines.onActivation { expanded = !expanded; world.shouldUpdate = true }
            hover(lines, "World tracker")
            add(lines).size(p(22f), p(27f)).padLeft(p(10f))
            add(HudStyle.label("World tracker".tr().uppercase(), 14.5f, HudStyle.woodText, medium = true, translate = false)
                .apply { setAlignment(Align.center) }).growX()
            add().width(p(32f))
        }).width(p(342f)).height(p(32f)).row()
        if (!expanded) return

        val civ = world.selectedCiv
        val civView = world.selectedGameView.civView
        val currentTech = civView.currentTechnologyName()
        val tech = civ.tech
        if (currentTech != null) {
            val cost = tech.costOfTech(currentTech)
            val progress = if (cost > 0) tech.researchOfTech(currentTech).toFloat() / cost else 0f
            val title = HudStyle.label(currentTech.tr(hideIcons = true), 18f, medium = true, translate = false).apply { setEllipsis(true) }
            val ring = Ring(Thing.painting(Thing.Kind.Tech, currentTech),
                ImageGetter.getDrawable(Thing.Kind.Tech.icon(currentTech)), 84f, progress, zoom = 1.04f)
            val unlocks = Table()
            val rules = world.gameInfo.ruleset
            val enables = sequence {
                yieldAll(rules.units.values.asSequence().filter { it.requiredTech == currentTech && (it.uniqueTo == null || it.uniqueTo == civ.civName) }
                    .map { Thing.Kind.Unit to it.name })
                yieldAll(rules.buildings.values.asSequence().filter { it.requiredTech == currentTech && (it.uniqueTo == null || it.uniqueTo == civ.civName) }
                    .map { Thing.Kind.Building to it.name })
                yieldAll(rules.tileImprovements.values.asSequence().filter { it.techRequired == currentTech && (it.uniqueTo == null || it.uniqueTo == civ.civName) }
                    .map { Thing.Kind.Improvement to it.name })
                yieldAll(rules.tileResources.values.asSequence().filter { it.revealedBy == currentTech }
                    .map { Thing.Kind.Resource to it.name })
            }
            for ((kind, name) in enables.take(5)) {
                val sign = Thing.flat(kind, name, 27f, ColorScienceUnlocks)
                hover(sign, name)
                unlocks.add(sign).size(p(27f)).padRight(p(16f))
            }
            add(row(Material.BlueEnamel, ring, title, HudStyle.label(turns(civView.turnsToTech(currentTech)), 16f, HudStyle.science, translate = false), unlocks) {
                world.game.pushScreen { TechPickerScreen(civ) }
            }).width(p(326f)).height(p(84f)).padBottom(p(6f)).row()
        } else if (civView.canResearchTech()) {
            add(row(Material.BlueEnamel, Round("discs/science-sky", null, 72f),
                HudStyle.label("Pick a tech", 18f, medium = true), null, Table()) {
                world.game.pushScreen { TechPickerScreen(civ) }
            }).width(p(326f)).height(p(84f)).padBottom(p(6f)).row()
        }

        if (world.gameInfo.ruleset.policyBranches.isNotEmpty()) {
            val stored = civ.policies.storedCulture
            val needed = civ.policies.getCultureNeededForNextPolicy()
            val perTurn = civ.stats.statsForNextTurn.culture
            val turns = when {
                civ.policies.canAdoptPolicy() -> "Now".tr()
                perTurn <= 0f -> Fonts.infinity.toString()
                else -> turns(ceil((needed - stored) / perTurn).toInt().coerceAtLeast(1).toString())
            }
            val culture = Table().apply {
                add(Amount(YieldIcon.Culture, "${stored.tr()} / ${needed.tr()}", 22f, plain = true)).padRight(p(12f))
                add(HudStyle.label(perTurn.roundToInt().toStringSigned(), 16f, HudStyle.culture, translate = false))
            }
            val ring = Ring("discs/policies-violet", null, 84f, if (needed > 0) stored / needed.toFloat() else 1f,
                Ring.Tone.Violet, 1.22f)
            add(row(Material.VioletEnamel, ring, HudStyle.label("Next policy", 18f, medium = true),
                HudStyle.label(turns, 16f, HudStyle.culture, translate = false), culture) {
                world.game.pushScreen { PolicyPickerScreen(civ, world.canChangeState) }
            }).width(p(326f)).height(p(80f)).padBottom(p(8f)).row()
        }
    }

    private fun row(material: Material, picture: Round, title: Label, turns: Label?, details: Table, action: () -> Unit) =
        Well(material).apply {
            pad(0f, p(8f), 0f, p(12f))
            add(picture).size(picture.width, picture.height).padRight(p(4f))
            add(Table().apply {
                add(title).growX().minWidth(0f).left()
                if (turns != null) add(turns).right().padLeft(p(8f))
                row()
                add(details).colspan(2).left().padTop(p(8f))
            }).growX().minWidth(0f)
            touchable = Touchable.enabled
            onActivation(action)
        }

    private fun turns(value: String) = when (value.trim()) {
        "0" -> "Now".tr()
        "1" -> "1 turn".tr()
        else -> if (value.any { it.isDigit() }) "[$value] turns".tr() else value
    }

    private companion object {
        fun p(value: Float) = HudStyle.points(value)
        val ColorScienceUnlocks = com.badlogic.gdx.graphics.Color.valueOf("#b9cfe0")
    }
}
