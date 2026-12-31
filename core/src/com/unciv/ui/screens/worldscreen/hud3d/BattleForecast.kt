package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.translations.tr
import com.unciv.ui.components.extensions.toStringSigned
import com.unciv.ui.components.fonts.Fonts
import com.unciv.ui.images.ImageGetter
import com.unciv.view.CityCombatantView
import com.unciv.view.CombatantView
import com.unciv.view.MapUnitCombatantView
import kotlin.math.max
import kotlin.math.roundToInt

/** Prototype walnut combat forecast board, shown instead of [UnitPanel] while aiming an attack. */
internal class BattleForecast : Table() {
    companion object {
        const val WIDTH_POINTS = 800f
        const val HEIGHT_POINTS = 214f
    }

    private val content = Group().apply { isTransform = false }
    private val board = Board(Align.topLeft, Align.bottomLeft, Align.bottomRight).apply {
        pad(0f)
        touchable = Touchable.enabled
        addActor(content)
    }

    init {
        add(board).size(p(WIDTH_POINTS), p(HEIGHT_POINTS))
    }

    data class FighterSummary(
        val combatant: CombatantView,
        val strength: Int,
        val rangedStrength: Boolean,
        val modifiers: List<Pair<String, Int>>,
        val currentHealth: Int,
        val maxHealth: Int,
        val minRemaining: Int,
        val maxRemaining: Int,
        val outcomeLine: String,
    )

    fun showBattle(
        attacker: FighterSummary,
        defender: FighterSummary,
        headline: String,
        note: String?,
        buttonText: String,
        disabledReason: String?,
        onAttack: () -> Unit,
        onClose: () -> Unit,
    ) {
        content.clearChildren()
        addFighter(attacker, flip = false)
        addFighter(defender, flip = true)

        if (headline.isNotBlank()) {
            val heading = HudStyle.label(headline, 23f, HudStyle.woodText, medium = true, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }
            place(heading, 294f, 50f, 212f, 34f)
        }

        val attackButton = Key(buttonText, KeyTone.Red, large = true, reason = disabledReason) { onAttack() }.apply {
            name = "battle-attack"
            label.setFontScale(HudStyle.textSize(22f) / Fonts.ORIGINAL_FONT_SIZE)
        }
        place(attackButton, 315f, 112f, 170f, 54f)

        if (!note.isNullOrBlank()) {
            val noteLabel = HudStyle.label(note, 13.5f, HudStyle.woodQuiet, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }
            place(noteLabel, 290f, 174f, 220f, 24f)
            hover(noteLabel, note)
        }

        addCloseCorner(onClose)
    }

    fun showAirSweep(
        attacker: FighterSummary,
        disabledReason: String?,
        onAttack: () -> Unit,
        onClose: () -> Unit,
    ) {
        content.clearChildren()
        addFighter(attacker, flip = false)

        val unknownRing = Ring(null, ImageGetter.getDrawable("OtherIcons/Question"), 108f, 1f, Ring.Tone.Red)
        place(unknownRing, 510f + 170f, 16f, 108f, 108f)
        val unknownName = HudStyle.label("???", 19f, HudStyle.woodText, medium = true, translate = false).apply {
            setAlignment(Align.right)
        }
        place(unknownName, 510f + 4f, 18f, 152f, 28f)
        val unknownStrength = HudStyle.label("???", 40f, HudStyle.text, medium = true, translate = false).apply {
            setAlignment(Align.right)
        }
        place(unknownStrength, 510f + 4f, 48f, 152f, 44f)
        place(LifeBar(100, 100, 100, 100, flip = true), 510f + 20f, 140f, 250f, 15f)

        val button = Key("Air Sweep", KeyTone.Red, large = true, reason = disabledReason) { onAttack() }.apply {
            name = "battle-attack"
            label.setFontScale(HudStyle.textSize(20f) / Fonts.ORIGINAL_FONT_SIZE)
        }
        place(button, 315f, 112f, 170f, 54f)
        addCloseCorner(onClose)
    }

    fun showNuke(
        attacker: CombatantView,
        targets: List<CombatantView>,
        disabledReason: String?,
        onAttack: () -> Unit,
        onClose: () -> Unit,
    ) {
        content.clearChildren()
        val ring = combatantRing(attacker, 108f, Ring.Tone.Green)
        place(ring, 12f, 16f, 108f, 108f)
        val unitLabel = HudStyle.label(attacker.getCombatantName().tr(hideIcons = true), 19f, HudStyle.woodText, medium = true, translate = false).apply {
            setEllipsis(true)
        }
        place(unitLabel, 134f, 22f, 152f, 28f)
        val civ = HudStyle.label(attacker.getCivInfo().civName.tr(hideIcons = true), 15f, HudStyle.woodQuiet, translate = false).apply {
            setEllipsis(true)
        }
        place(civ, 134f, 54f, 152f, 24f)

        val button = Key("NUKE", KeyTone.Red, large = true, reason = disabledReason) { onAttack() }.apply {
            this.name = "battle-attack"
            label.setFontScale(HudStyle.textSize(22f) / Fonts.ORIGINAL_FONT_SIZE)
        }
        place(button, 315f, 112f, 170f, 54f)

        val list = Table().apply { top().left() }
        if (targets.isEmpty()) {
            list.add(HudStyle.label("No units in blast radius", 15f, HudStyle.quiet)).left().pad(p(8f))
        } else {
            for (target in targets) {
                val entry = "${target.getCivInfo().civName.tr(hideIcons = true)} — ${target.getCombatantName().tr(hideIcons = true)}"
                list.add(HudStyle.label(entry, 14.5f, HudStyle.text, translate = false).apply { setEllipsis(true) })
                    .width(p(244f)).left().pad(p(3f), p(6f), p(3f), p(6f)).row()
            }
        }
        val well = Well().apply {
            pad(p(4f))
            add(Scroll(list)).grow()
        }
        place(well, 514f, 18f, 268f, 178f)
        addCloseCorner(onClose)
    }

    private fun addFighter(fighter: FighterSummary, flip: Boolean) {
        val baseX = if (flip) 510f else 0f
        val align = if (flip) Align.right else Align.left
        val textX = if (flip) baseX + 4f else baseX + 134f
        val ringX = if (flip) baseX + 170f else baseX + 12f

        val ring = combatantRing(fighter.combatant, 108f, if (flip) Ring.Tone.Red else Ring.Tone.Green)
        place(ring, ringX, 16f, 108f, 108f)

        val nameLabel = HudStyle.label(fighter.combatant.getCombatantName().tr(hideIcons = true), 19f,
            HudStyle.woodText, medium = true, translate = false).apply {
            setAlignment(align)
            setEllipsis(true)
        }
        place(nameLabel, textX, 18f, 152f, 28f)
        hover(nameLabel, "${fighter.combatant.getCivInfo().civName.tr(hideIcons = true)} — ${fighter.combatant.getCombatantName().tr(hideIcons = true)}")

        val powerLabel = HudStyle.label(fighter.strength.tr(), 40f, HudStyle.text, medium = true, translate = false).apply {
            setAlignment(align)
        }
        place(powerLabel, textX, 46f, 152f, 46f)
        hoverCard(powerLabel) { strengthCard(fighter) }

        if (fighter.modifiers.isNotEmpty()) {
            val formatted = fighter.modifiers.map { (key, value) -> formatModifier(key, value) }
            val shown = if (formatted.size <= 2) formatted else listOf(formatted[0], "${formatted[1]} …")
            val modLabel = HudStyle.label(shown.joinToString("\n"), 14.5f, HudStyle.woodQuiet, translate = false).apply {
                setAlignment(if (flip) Align.topRight else Align.topLeft)
                setEllipsis(true)
            }
            place(modLabel, textX, 96f, 152f, 40f)
            hoverCard(modLabel) { strengthCard(fighter) }
        }

        val lifeBar = LifeBar(fighter.maxHealth, fighter.currentHealth, fighter.minRemaining, fighter.maxRemaining, flip)
        place(lifeBar, baseX + 20f, 140f, 250f, 15f)

        if (fighter.outcomeLine.isNotBlank()) {
            val outcome = HudStyle.label(fighter.outcomeLine, 16f, HudStyle.text, medium = true, translate = false).apply {
                setAlignment(align)
                setEllipsis(true)
            }
            place(outcome, baseX + 20f, 166f, 250f, 28f)
        }
    }

    private fun strengthCard(fighter: FighterSummary): HoverCard? {
        if (fighter.modifiers.isEmpty()) return null
        val card = HoverCard((if (fighter.rangedStrength) "Ranged strength" else "Strength").tr(), fighter.strength.tr())
        for ((source, percent) in fighter.modifiers)
            card.fact(null, describeModifier(source), "${percent.toStringSigned()}%", if (percent < 0) HudStyle.bad else HudStyle.good)
        return card
    }

    private fun describeModifier(key: String) =
        if (key.startsWith("vs ")) "vs [${key.drop(3)}]".tr(hideIcons = true) else key.tr(hideIcons = true)

    private fun formatModifier(key: String, value: Int): String {
        return "${value.toStringSigned()}% ${describeModifier(key)}"
    }

    private fun combatantRing(combatant: CombatantView, size: Float, tone: Ring.Tone): Ring {
        val healthPart = combatant.getHealth().toFloat() / combatant.getMaxHealth().coerceAtLeast(1)
        return when (combatant) {
            is MapUnitCombatantView -> {
                val unitName = combatant.getUnitView().name
                Ring(Thing.painting(Thing.Kind.Unit, unitName),
                    ImageGetter.getDrawable("UnitIcons/$unitName"), size, healthPart, tone)
            }
            is CityCombatantView -> {
                val nationName = combatant.getCivInfo().getNation().name
                Ring(Thing.painting(Thing.Kind.Improvement, "City center"),
                    ImageGetter.getDrawable("NationIcons/$nationName"), size, healthPart, tone)
            }
        }
    }

    private fun addCloseCorner(onClose: () -> Unit) {
        val close = closeKey(onClose).apply { name = "battle-close" }
        place(close, WIDTH_POINTS - 28f + 9f, -9f, 28f, 28f)
    }

    private fun place(actor: Actor, x: Float, y: Float, width: Float, height: Float) {
        content.addActor(actor)
        actor.setBounds(p(x), p(HEIGHT_POINTS - y - height), p(width), p(height))
    }

    private fun p(points: Float) = HudStyle.points(points)

    private class LifeBar(
        private val maxHealth: Int,
        private val now: Int,
        private val minLeft: Int,
        private val maxLeft: Int,
        private val flip: Boolean,
    ) : Actor() {
        private val dot = ImageGetter.getWhiteDotDrawable()
        private val outer = Color.valueOf("#000000")
        private val brass = Color.valueOf("#a08d63")
        private val track = Color.valueOf("#0a0d10")
        private val safeLight = Color.valueOf("#93cf5d")
        private val safeDark = Color.valueOf("#4f8c2c")
        private val riskLight = Color.valueOf("#f0b45a")
        private val riskDark = Color.valueOf("#b3701c")
        private val lostLight = Color.valueOf("#a04434")
        private val lostDark = Color.valueOf("#5e1d14")

        init { touchable = Touchable.disabled }

        override fun draw(batch: Batch, parentAlpha: Float) {
            val packed = batch.packedColor
            val edge1 = HudStyle.points(1f)
            val edge2 = HudStyle.points(2.5f)

            drawRect(batch, x - edge1, y - edge1, width + edge1 * 2, height + edge1 * 2, outer, parentAlpha)
            drawRect(batch, x, y, width, height, brass, parentAlpha)
            val innerX = x + edge2
            val innerY = y + edge2
            val innerW = (width - edge2 * 2).coerceAtLeast(0f)
            val innerH = (height - edge2 * 2).coerceAtLeast(0f)
            drawRect(batch, innerX, innerY, innerW, innerH, track, parentAlpha)

            val scale = maxHealth.coerceAtLeast(1).toFloat()
            val safeW = innerW * (minLeft.coerceIn(0, maxHealth) / scale)
            val riskW = innerW * ((maxLeft - minLeft).coerceIn(0, maxHealth) / scale)
            val lostW = innerW * ((now - maxLeft).coerceIn(0, maxHealth) / scale)

            if (!flip) {
                var cursor = innerX
                drawSegment(batch, cursor, innerY, safeW, innerH, safeDark, safeLight, parentAlpha)
                cursor += safeW
                drawSegment(batch, cursor, innerY, riskW, innerH, riskDark, riskLight, parentAlpha)
                cursor += riskW
                drawSegment(batch, cursor, innerY, lostW, innerH, lostDark, lostLight, parentAlpha)
            } else {
                var cursor = innerX + innerW
                cursor -= safeW
                drawSegment(batch, cursor, innerY, safeW, innerH, safeDark, safeLight, parentAlpha)
                cursor -= riskW
                drawSegment(batch, cursor, innerY, riskW, innerH, riskDark, riskLight, parentAlpha)
                cursor -= lostW
                drawSegment(batch, cursor, innerY, lostW, innerH, lostDark, lostLight, parentAlpha)
            }

            batch.packedColor = packed
        }

        private fun drawRect(batch: Batch, x: Float, y: Float, w: Float, h: Float, color: Color, alpha: Float) {
            if (w <= 0f || h <= 0f) return
            batch.setColor(color.r, color.g, color.b, color.a * alpha)
            dot.draw(batch, x, y, w, h)
        }

        private fun drawSegment(batch: Batch, x: Float, y: Float, w: Float, h: Float, dark: Color, light: Color, alpha: Float) {
            if (w <= 0f || h <= 0f) return
            drawRect(batch, x, y, w, h, dark, alpha)
            drawRect(batch, x, y + h * 0.48f, w, h * 0.52f, light, alpha)
        }
    }
}

internal fun battleOutcomeHeadline(
    attacker: CombatantView,
    defender: CombatantView,
    inReach: Boolean,
    defenderIsCivilian: Boolean,
    minRemainingAttacker: Int,
    maxRemainingAttacker: Int,
    minRemainingDefender: Int,
    maxRemainingDefender: Int,
): String {
    if (!attacker.isRanged() && defenderIsCivilian) {
        return if (defender is MapUnitCombatantView && defender.hasUnique(UniqueType.Uncapturable)) "Destroy".tr() else "Capture".tr()
    }
    if (!attacker.isRanged() && defender.isCity() && defender.isDefeated()) return "Occupy".tr()
    if (!inReach) return ""
    if (maxRemainingDefender <= 0) return "You win".tr()
    if (minRemainingDefender <= 0) return "You may win".tr()
    if (maxRemainingAttacker <= 0) return "You lose".tr()
    if (minRemainingAttacker <= 0) return "You may lose".tr()
    val avgToDefender = defender.getHealth() - (minRemainingDefender + maxRemainingDefender) / 2.0
    val avgToAttacker = attacker.getHealth() - (minRemainingAttacker + maxRemainingAttacker) / 2.0
    return when {
        avgToDefender > avgToAttacker + 0.5 -> "You hit harder".tr()
        avgToAttacker > avgToDefender + 0.5 -> "They hit harder".tr()
        else -> "Even fight".tr()
    }
}

internal fun healthLossLine(
    forDefender: Boolean,
    currentHealth: Int,
    minRemaining: Int,
    maxRemaining: Int,
): String {
    if (maxRemaining <= 0) return if (forDefender) "It dies".tr() else "You die".tr()
    val minLoss = max(0, currentHealth - maxRemaining)
    val maxLoss = max(0, currentHealth - minRemaining)
    if (minLoss == 0 && maxLoss == 0) return "No damage".tr()
    return if (minLoss == maxLoss) {
        if (forDefender) "It loses [$minLoss] health".tr() else "You lose [$minLoss] health".tr()
    } else {
        if (forDefender) "It loses [$minLoss] to [$maxLoss] health".tr() else "You lose [$minLoss] to [$maxLoss] health".tr()
    }
}
