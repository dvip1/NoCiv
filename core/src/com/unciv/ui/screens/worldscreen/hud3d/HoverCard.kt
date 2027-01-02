package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.actions.Actions
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.models.stats.Stat
import com.unciv.models.translations.tr
import com.unciv.ui.components.UncivTooltip
import com.unciv.ui.components.UncivTooltip.Companion.replaceTooltip
import com.unciv.ui.components.fonts.FontRulesetIcons
import com.unciv.ui.components.fonts.Fonts
import com.unciv.ui.images.ImageGetter

internal enum class HoverSide { Below, Left, Right }

/** What appears when you point at [actor]: its name, or a card with more if there are several lines.
 *  Only for what can't be seen already. */
internal fun hover(actor: Actor, words: String?, side: HoverSide = HoverSide.Below) {
    if (!words.isNullOrBlank()) hoverCard(actor, side) { HoverCard.of(words) }
}

/** @param card made each time somebody points at [actor], `null` if there is nothing to say */
internal fun hoverCard(actor: Actor, side: HoverSide = HoverSide.Below, card: () -> HoverCard?) =
    actor.replaceTooltip(HoverTip(actor, side, card))

/** The whole text of a [label] which is too long for its place. Nothing if it fits. */
internal fun hoverIfCut(label: Label) = hoverCard(label) {
    if (label.prefWidth <= label.width + 1f) null else HoverCard.of(label.text.toString())
}

/**
 *  A short name, or a card with more, like `ui/hover.js` of the prototype.
 *
 *  Its width is fixed and long texts wrap, so it never covers more than a corner of the screen.
 */
internal class HoverCard(title: String, value: String = "") : Table() {
    private val titleLabel = HudStyle.label(clean(title), 18f, medium = true, translate = false)
    private var isEmpty = true

    init {
        touchable = Touchable.disabled
        background = prototypePatch("key-dark") ?: PanelShape.Note.create()
        left().top()
        pad(p(12f), p(13f), p(9f), p(13f))
        if (value.isEmpty()) {
            titleLabel.wrap = true
            add(titleLabel).width(p(WIDTH)).left().row()
        } else add(Table().apply {
            add(titleLabel).growX().left()
            add(HudStyle.label(clean(value), 18f, medium = true, translate = false)).right()
        }).width(p(WIDTH)).left().row()
    }

    /** A quiet line directly below the title */
    fun note(words: String, isBad: Boolean = false) = apply {
        text(words, 14.5f, if (isBad) HudStyle.bad else HudStyle.quiet, 0f)
    }

    fun line() = apply {
        val wire = ImageGetter.getDot(Color.valueOf("#8f816399"))
        add(wire).height(p(1.5f)).growX().padTop(p(6f)).padBottom(p(5f)).row()
    }

    fun fact(icon: Actor?, name: String, value: String = "", color: Color = HudStyle.text) =
        row(icon, name, HudStyle.quiet, value, color)

    /** Something with a name of its own. @param tag What it is, if that needs saying */
    fun thing(icon: Actor, name: String, tag: String = "") = row(icon, name, HudStyle.text, tag, HudStyle.woodQuiet)

    private fun row(icon: Actor?, name: String, nameColor: Color, value: String, color: Color) = apply {
        begin()
        val row = Table()
        if (icon != null) row.add(icon).size(p(20f)).padRight(p(9f))
        row.add(HudStyle.label(clean(name), 16f, nameColor, translate = false).apply { setEllipsis(true) })
            .left().growX().minWidth(0f)
        if (value.isNotEmpty()) row.add(HudStyle.label(clean(value), 16f, color, medium = true, translate = false)).right().padLeft(p(10f))
        add(row).width(p(WIDTH)).height(p(26f)).left().row()
    }

    fun fact(stat: Stat, value: String) = YieldIcon.valueOf(stat.name).let { fact(Good(it), stat.name.tr(hideIcons = true), value, it.text) }

    fun caption(words: String) = apply {
        begin()
        add(HudStyle.label(clean(words).uppercase(), 14.5f, HudStyle.woodQuiet, medium = true, translate = false)).left().padTop(p(6f)).row()
    }

    fun words(words: String, isBad: Boolean = false) = apply {
        begin()
        text(words, 16f, if (isBad) HudStyle.bad else HudStyle.text, 4f)
    }

    private fun begin() {
        if (isEmpty) line()
        isEmpty = false
    }

    private fun text(words: String, size: Float, color: Color, above: Float) {
        val label = HudStyle.label(clean(words), size, color, translate = false)
        label.wrap = true
        add(label).width(p(WIDTH)).left().padTop(p(above)).row()
    }

    /** A title alone needs no more room than its words */
    private fun shrink() = apply {
        pad(p(7f), p(11f), p(5f), p(11f))
        background?.minWidth = 0f
        background?.minHeight = 0f
        titleLabel.style = Label.LabelStyle(HudStyle.font(), HudStyle.text)
        titleLabel.setFontScale(HudStyle.textSize(16f) / Fonts.ORIGINAL_FONT_SIZE)
        titleLabel.wrap = false
        val width = titleLabel.prefWidth
        if (width > p(MOST)) titleLabel.wrap = true
        getCell(titleLabel).width(width.coerceAtMost(p(MOST)))
        invalidateHierarchy()
    }

    companion object {
        /** In points, without the edges */
        const val WIDTH = 270f
        private const val MOST = 340f

        private val fact = Regex("""([^:]{1,40}): ([+\-−±]?\d[^:]{0,24})""")
        private val statSymbols = with(Fonts) {
            setOf(production, gold, food, science, culture, happiness, faith, greatArtist, greatEngineer, greatGeneral, greatMerchant, greatScientist)
        }

        private fun p(value: Float) = HudStyle.points(value)

        /** The small icons which translations put before names are meant for other letters and colors */
        fun clean(text: String) = buildString {
            for ((index, char) in text.withIndex()) {
                if (char in statSymbols && text.drop(index + 1).trimStart().firstOrNull()?.isLetter() == true) continue
                if (FontRulesetIcons.isRulesetIcon(char)) continue
                if (char == Fonts.turn) append(' ').append("turns".tr()) else append(char)
            }
        }.trim().replace("[", "[[") // Or it would be read as a color

        /** @param text Any language, the first line is the title. Lines like `Trade: +3` become a table. */
        fun of(text: String): HoverCard {
            val lines = text.tr(hideIcons = true).trim().lines().map { it.trim() }
            val rest = lines.drop(1).dropWhile { it.isEmpty() }
            if (rest.isEmpty()) return HoverCard(lines.first()).shrink()
            val total = fact.matchEntire(lines.first())
            val card = if (total == null) HoverCard(lines.first()) else HoverCard(total.groupValues[1], total.groupValues[2])
            // One line and then a gap: it belongs to the title
            val hasNote = lines[1].isNotEmpty() && lines.getOrNull(2)?.isEmpty() == true
            if (hasNote) card.note(lines[1])
            for (line in if (hasNote) lines.drop(2) else rest) {
                val match = fact.matchEntire(line)
                when {
                    line.isEmpty() -> {}
                    match != null -> card.fact(null, match.groupValues[1], match.groupValues[2])
                    line.length > 2 && (line.endsWith(':') || line == line.uppercase()) -> card.caption(line.removeSuffix(":"))
                    else -> card.words(line)
                }
            }
            return card
        }
    }
}

/** Shows a [HoverCard] beside [target], never over it. There is only one at a time, and it goes when its target does. */
internal class HoverTip(
    private val target: Actor,
    private val side: HoverSide,
    private val getCard: () -> HoverCard?
) : UncivTooltip<Table>(target, Table(), animate = false) {
    private var shown: Actor? = null

    override fun show(immediate: Boolean) {
        val stage = target.stage ?: return
        // What is inside of us knows better
        if (current?.let { it !== this && it.shown != null && it.target.isDescendantOf(target) } == true) return
        current?.hide(true)
        val card = getCard() ?: return
        card.pack()
        val holder = object : Table() {
            override fun act(delta: Float) {
                super.act(delta)
                if (target.stage == null || !target.ascendantsVisible()) hide(true)
            }
            override fun draw(batch: Batch, parentAlpha: Float) {
                toFront()
                super.draw(batch, parentAlpha)
            }
        }
        holder.touchable = Touchable.disabled
        holder.add(card)
        holder.pack()
        place(holder)
        stage.addActor(holder)
        if (!immediate) {
            // Nothing flickers when the mouse only passes by
            holder.color.a = 0f
            holder.addAction(Actions.sequence(Actions.delay(DELAY), Actions.fadeIn(0.08f)))
        }
        shown = holder
        current = this
        state = TipState.Shown
    }

    private fun place(card: Actor) {
        val stage = target.stage
        val low = target.localToStageCoordinates(Vector2(0f, 0f))
        val high = target.localToStageCoordinates(Vector2(target.width, target.height))
        val gap = HudStyle.points(9f)
        val fitsLeft = low.x - gap - card.width >= EDGE
        val fitsRight = high.x + gap + card.width <= stage.width - EDGE
        var x = (low.x + high.x - card.width) / 2
        var y = low.y - gap - card.height
        when {
            side != HoverSide.Below && (fitsLeft || fitsRight) -> {
                x = if (fitsLeft && (side == HoverSide.Left || !fitsRight)) low.x - gap - card.width else high.x + gap
                y = high.y + gap - card.height
            }
            // In the lower part of the screen the hand comes from below
            high.y + gap + card.height <= stage.height - EDGE && (y < EDGE || low.y < stage.height * .4f) -> y = high.y + gap
        }
        card.setPosition(
            x.coerceAtMost(stage.width - card.width - EDGE).coerceAtLeast(EDGE),
            y.coerceAtMost(stage.height - card.height - EDGE).coerceAtLeast(EDGE)
        )
    }

    override fun hide(immediate: Boolean) {
        shown?.remove()
        shown = null
        state = TipState.Hidden
        if (current === this) current = null
    }

    override fun exit(event: InputEvent, x: Float, y: Float, pointer: Int, toActor: Actor?) {
        super.exit(event, x, y, pointer, toActor)
        if (state != TipState.Hidden) return
        // Back from something inside of another one, which gets no event of its own
        var around = target.parent
        while (around != null) {
            if (toActor != null && toActor.isDescendantOf(around))
                around.listeners.firstOrNull { it is HoverTip }?.let { return (it as HoverTip).show() }
            around = around.parent
        }
    }

    override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
        // It would cover what the click opens
        hide(true)
        return super.touchDown(event, x, y, pointer, button)
    }

    companion object {
        private const val DELAY = 0.18f
        private const val EDGE = 5f
        private var current: HoverTip? = null
    }
}
