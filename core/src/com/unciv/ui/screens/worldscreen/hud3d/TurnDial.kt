package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.unciv.models.ruleset.nation.Nation as RulesetNation
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.overviewscreen.EmpireOverviewCategories
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.status.NextTurnAction
import com.unciv.ui.screens.worldscreen.status.NextTurnMenu
import kotlin.math.max

/** The look of the turn control; NextTurnButton still owns activation and keyboard shortcuts. */
internal class TurnDial(private val world: WorldScreen) : Table(), Disposable {
    private val textures = mutableMapOf<String, Texture?>()
    private val heading = Note("", blue = true, translate = false)
    private val face = Image()
    private val waitingOverlay = WaitingGlass()
    private var lastFace: String? = null
    private var waitingActive = false
    private var waitingFraction = 0f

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
        val dialStack = Stack().apply {
            add(face)
            add(waitingOverlay)
        }
        add(dialStack).size(p(196f))
        age.add(Good(YieldIcon.Sun, 19f)).size(p(19f)).padRight(p(9f))
        age.add(ageText)
        waitingOverlay.isVisible = false
    }

    fun updateWaitingProgress(progress: Int, maxProgress: Int) {
        waitingFraction = if (maxProgress > 0) (progress.toFloat() / maxProgress.toFloat()).coerceIn(0f, 1f) else 0f
        if (waitingActive) refreshWaitingDisplay()
    }

    fun update(action: NextTurnAction) {
        val isWaiting = action == NextTurnAction.Working || action == NextTurnAction.Waiting || world.isNextTurnUpdateRunning()
        waitingActive = isWaiting
        waitingOverlay.isVisible = isWaiting

        val ages = world.selectedCiv.goldenAges
        val golden = ages.isGoldenAge()
        val dial = when {
            isWaiting -> "next"
            action == NextTurnAction.PickConstruction -> "build"
            action == NextTurnAction.NextTurn -> "next"
            else -> "alert"
        }
        val art = (if (golden) "gold-" else "") + dial
        if (art != lastFace) {
            val texture = if (textures.containsKey(art)) textures[art] else InterfaceArt.openPicture("clock/$art.png").also { textures[art] = it }
            face.drawable = if (texture == null) ImageGetter.getDrawable(action.icon ?: "OtherIcons/Turn") else TextureRegionDrawable(TextureRegion(texture))
            lastFace = art
        }

        if (isWaiting) {
            refreshWaitingDisplay()
        } else {
            waitingFraction = 0f
            val display = when (action) {
                NextTurnAction.PickConstruction -> "Choose production"
                NextTurnAction.NextUnit -> "Unit needs orders"
                else -> action.getText(world)
            }
            heading.label.setText(display.tr().uppercase())
            hover(heading, display)
        }

        val ageLabel = if (golden) "Golden age, [${ages.turnsLeftForCurrentGoldenAge}] turns".tr()
            else "${ages.storedHappiness.tr()} / ${ages.happinessRequiredForNextGoldenAge().tr()}"
        ageText.setText(ageLabel)
        age.setSize(p(if (golden) 192f else 132f).coerceAtLeast(age.prefWidth + p(12f)), p(30f))
        pending.isVisible = !isWaiting && action.kind != NextTurnAction.Kind.System && NextTurnAction.getPendingDecisions(world).any { it != action }
    }

    private fun refreshWaitingDisplay() {
        val civView = world.selectedGameView.civView
        // Respect fog of war strictly: only known alive major civs get their own emblem; everyone else is grouped as "Everybody else".
        val knownMajors: List<RulesetNation?> = civView.getKnownCivs()
            .filter { it != civView && it.isMajorCiv() && !it.isDefeated() }
            .map { it.getNation() }
        val slots: List<RulesetNation?> = knownMajors + listOf(null)
        val slotIndex = (waitingFraction * slots.size).toInt().coerceIn(0, slots.lastIndex)
        val currentNation = slots[slotIndex]

        val say = if (currentNation != null) {
            "[civ] moves".fillPlaceholders(currentNation.name.tr(hideIcons = true)).tr(hideIcons = true)
        } else {
            "The others move".tr(hideIcons = true)
        }
        heading.label.setText(say.uppercase())
        hover(heading, say)
        waitingOverlay.update(slots, slotIndex, waitingFraction)
    }

    private fun p(value: Float) = HudStyle.points(value)

    override fun dispose() {
        for (texture in textures.values) texture?.dispose()
        textures.clear()
    }

    /**
     * Waiting glass inset drawn inside the circular brass dial while AI / other civs take their turns,
     * matching Waiting in prototype/screens/turn.js and prototype/pictures/turn-wait.jpg.
     */
    private class WaitingGlass : WidgetGroup() {
        private val glass = Image(ImageGetter.getCircleDrawable()).apply {
            color = Color.valueOf("#122230")
            touchable = Touchable.disabled
        }
        private val glassShade = Image(ImageGetter.getCircleDrawable()).apply {
            color = Color.valueOf("#0a141d")
            touchable = Touchable.disabled
        }
        private val ring = SegmentedArc()
        private val emblemHolder = Table().apply { touchable = Touchable.disabled }
        private var lastKey: String = ""

        init {
            isTransform = false
            touchable = Touchable.enabled
            addActor(glassShade)
            addActor(glass)
            addActor(ring)
            addActor(emblemHolder)
        }

        override fun layout() {
            super.layout()
            val cx = width / 2f
            val cy = height / 2f
            val glassSize = HudStyle.points(130f)
            glassShade.setBounds(cx - glassSize / 2f, cy - glassSize / 2f, glassSize, glassSize)
            val innerSize = HudStyle.points(122f)
            glass.setBounds(cx - innerSize / 2f, cy - innerSize / 2f, innerSize, innerSize)
            ring.setBounds(0f, 0f, width, height)
            emblemHolder.setBounds(0f, 0f, width, height)
        }

        fun update(slots: List<RulesetNation?>, currentIndex: Int, fraction: Float) {
            ring.segmentCount = max(1, slots.size)
            ring.activeIndex = currentIndex
            ring.overallFraction = fraction

            val currentNation = slots.getOrNull(currentIndex)
            val key = "${currentNation?.name ?: "other"}:$currentIndex:${slots.size}"
            if (key != lastKey) {
                lastKey = key
                emblemHolder.clearChildren()
                val emblem: Actor = if (currentNation != null) {
                    Nation(currentNation, 78f)
                } else {
                    Disc("more-blue", 78f, "OtherIcons/Turn")
                }
                emblemHolder.add(emblem).size(HudStyle.points(78f)).center()
                val tip = slots.mapIndexed { i, n ->
                    val label = n?.name?.tr(hideIcons = true) ?: "Everybody else".tr()
                    val status = when {
                        i < currentIndex -> " — ${"done".tr()}"
                        i == currentIndex -> " — ${"moves".tr()}"
                        else -> ""
                    }
                    label + status
                }.joinToString("\n")
                hover(this, tip)
            }
        }
    }

    private class SegmentedArc : Actor() {
        var segmentCount: Int = 4
        var activeIndex: Int = 0
        var overallFraction: Float = 0f

        private val trackColor = Color(0f, 0f, 0f, 0.6f)
        private val fillColor = Color.valueOf("#d9c491")
        private val region = ImageGetter.getWhiteDotDrawable().region
        private val quad = FloatArray(20)

        init {
            touchable = Touchable.disabled
        }

        override fun draw(batch: Batch, parentAlpha: Float) {
            val n = max(1, segmentCount)
            val cx = x + width / 2f
            val cy = y + height / 2f
            val radius = HudStyle.points(57f)
            val halfThick = HudStyle.points(2.5f)
            val gap = 0.09f
            val slice = MathUtils.PI2 / n
            val trackBits = Color(trackColor.r, trackColor.g, trackColor.b, trackColor.a * parentAlpha).toFloatBits()
            val fillBits = Color(fillColor.r, fillColor.g, fillColor.b, fillColor.a * parentAlpha).toFloatBits()

            for (i in 0 until n) {
                // Clockwise from 12 o'clock (MathUtils.PI / 2f in Scene2D Y-up)
                val startA = MathUtils.PI * 0.5f - i * slice - gap
                val endA = MathUtils.PI * 0.5f - (i + 1) * slice + gap
                if (startA <= endA) continue
                drawArc(batch, cx, cy, radius, halfThick, startA, endA, trackBits)
                when {
                    i < activeIndex -> drawArc(batch, cx, cy, radius, halfThick, startA, endA, fillBits)
                    i == activeIndex -> {
                        val segFrac = ((overallFraction * n) - i).coerceIn(0.35f, 1f)
                        val midA = MathUtils.lerp(startA, endA, segFrac)
                        drawArc(batch, cx, cy, radius, halfThick, startA, midA, fillBits)
                    }
                }
            }
        }

        private fun drawArc(batch: Batch, cx: Float, cy: Float, r: Float, hw: Float, a0: Float, a1: Float, bits: Float) {
            val steps = 12
            val inner = r - hw
            val outer = r + hw
            val u = region.u
            val v = region.v
            for (s in 0 until steps) {
                val t0 = MathUtils.lerp(a0, a1, s.toFloat() / steps)
                val t1 = MathUtils.lerp(a0, a1, (s + 1f) / steps)
                val c0 = MathUtils.cos(t0); val s0 = MathUtils.sin(t0)
                val c1 = MathUtils.cos(t1); val s1 = MathUtils.sin(t1)
                quad[0] = cx + c0 * inner; quad[1] = cy + s0 * inner; quad[2] = bits; quad[3] = u; quad[4] = v
                quad[5] = cx + c0 * outer; quad[6] = cy + s0 * outer; quad[7] = bits; quad[8] = u; quad[9] = v
                quad[10] = cx + c1 * outer; quad[11] = cy + s1 * outer; quad[12] = bits; quad[13] = u; quad[14] = v
                quad[15] = cx + c1 * inner; quad[16] = cy + s1 * inner; quad[17] = bits; quad[18] = u; quad[19] = v
                batch.draw(region.texture, quad, 0, quad.size)
            }
        }
    }
}
