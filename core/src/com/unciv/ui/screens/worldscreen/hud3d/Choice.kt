package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.models.translations.tr
import com.unciv.ui.components.fonts.Fonts

/**
 * The walnut bar at the bottom of a screen where an irreversible choice is confirmed:
 * optional left progress widget, chosen item's picture + title + effect lines (or empty message),
 * and the single action button on the right.
 */
internal class ChoiceBar(
    empty: String,
    button: String,
    why: String?,
    title: String? = null,
    details: List<String> = emptyList(),
    picture: Actor? = null,
    tone: KeyTone = KeyTone.Violet,
    left: Actor? = null,
    leftWidth: Float = 0f,
    buttonName: String? = null,
    onChoose: () -> Unit,
) : Table() {
    val actionButton: Key

    init {
        background = materialPatch(Material.Walnut, "edge") ?: PanelShape.Panel.create()
        pad(0f, HudStyle.points(18f), 0f, HudStyle.points(18f))

        if (left != null) {
            val cell = add(left).left().fillY()
            if (leftWidth > 0f) cell.width(HudStyle.points(leftWidth))
        }

        if (title == null) {
            val emptyLabel = HudStyle.label(empty, 18f, HudStyle.woodQuiet).apply {
                setAlignment(Align.center)
                wrap = true
            }
            add(emptyLabel).growX().minWidth(0f).padLeft(HudStyle.points(8f)).padRight(HudStyle.points(18f))
        } else {
            if (picture != null) {
                add(picture).size(HudStyle.points(66f)).padLeft(HudStyle.points(4f)).padRight(HudStyle.points(16f))
            }
            val titleLabel = HudStyle.label(title, 22f, HudStyle.woodText, medium = true, translate = false).apply {
                wrap = true
                setAlignment(Align.left)
            }
            add(titleLabel).width(HudStyle.points(205f)).padRight(HudStyle.points(12f))
            val effectsTable = Table().apply {
                left()
                for ((i, line) in details.take(3).withIndex()) {
                    add(wordsLine(line, 15.5f, HudStyle.text, Align.left))
                        .growX().minWidth(0f).left()
                        .padBottom(if (i < details.take(3).lastIndex) HudStyle.points(2f) else 0f)
                        .row()
                }
            }
            add(effectsTable).growX().minWidth(0f).padRight(HudStyle.points(18f))
        }

        actionButton = Key(button, tone, large = true, reason = why, action = onChoose).apply {
            if (buttonName != null) name = buttonName
        }
        add(actionButton).width(HudStyle.points(226f)).height(HudStyle.points(48f)).right()
    }
}

private val YIELD_REGEX = Regex("""([+−-]\d+%?)\s+(Food|Production|Gold|Science|Culture|Faith|Happiness)\b""")

private fun yieldIconFor(word: String): YieldIcon? = when (word) {
    "Food" -> YieldIcon.Food
    "Production" -> YieldIcon.Production
    "Gold" -> YieldIcon.Gold
    "Science" -> YieldIcon.Science
    "Culture" -> YieldIcon.Culture
    "Faith" -> YieldIcon.Faith
    "Happiness" -> YieldIcon.Happiness
    else -> null
}

/**
 * Renders a short rule sentence with inline yield icons where `+N Yield` appears,
 * falling back to a normal wrapping label when the line is long or has no inline yield tokens.
 */
internal fun wordsLine(
    raw: String,
    size: Float = 15.5f,
    color: Color = HudStyle.text,
    align: Int = Align.left,
    iconSize: Float = 17f,
): Actor {
    val matches = YIELD_REGEX.findAll(raw).toList()
    if (matches.isEmpty() || raw.length > 78) {
        return HudStyle.label(raw, size, color, translate = false).apply {
            wrap = true
            setAlignment(align)
        }
    }
    val row = Table()
    if (Align.isCenterHorizontal(align)) row.center() else row.left()
    var cursor = 0
    for (m in matches) {
        if (m.range.first > cursor) {
            val prefix = raw.substring(cursor, m.range.first)
            row.add(HudStyle.label(prefix, size, color, translate = false))
        }
        val num = m.groupValues[1].replace('-', '−')
        val yieldWord = m.groupValues[2]
        val icon = yieldIconFor(yieldWord)
        row.add(HudStyle.label(num, size, color, medium = true, translate = false))
        if (icon != null) {
            row.add(Good(icon, iconSize)).size(HudStyle.points(iconSize))
                .padLeft(HudStyle.points(3f)).padRight(HudStyle.points(2f))
        } else {
            row.add(HudStyle.label(" $yieldWord", size, color, translate = false))
        }
        cursor = m.range.last + 1
    }
    if (cursor < raw.length) {
        val tail = raw.substring(cursor)
        row.add(HudStyle.label(tail, size, color, translate = false))
    }
    return row
}

private val STRIPPED_FONT_ICONS = setOf(
    Fonts.turn, Fonts.strength, Fonts.rangedStrength, Fonts.movement, Fonts.health,
    Fonts.production, Fonts.gold, Fonts.food, Fonts.science, Fonts.culture,
    Fonts.happiness, Fonts.faith, Fonts.greatArtist, Fonts.greatEngineer,
    Fonts.greatGeneral, Fonts.greatMerchant, Fonts.greatScientist, Fonts.death,
    Fonts.automate, Fonts.pencil, Fonts.clock, Fonts.star, Fonts.status,
)

/** Cleans raw ruleset unique text into concise player-facing effect lines matching prototype/ui/choice.js. */
internal fun tidyEffects(rawLines: List<String>, leaderName: String? = null): List<String> {
    val out = ArrayList<String>()
    for (raw in rawLines) {
        if (raw.contains("global alert", ignoreCase = true) || raw.contains("weight to", ignoreCase = true)) continue
        var text = raw.tr(hideIcons = true)
            .filterNot { it in STRIPPED_FONT_ICONS || it in '\uE000'..'\uF8FF' }
            .replace("{", "").replace("}", "")
            .replace("a Aqueduct", "an Aqueduct")
            .replace(Regex("""(^|\s)-(\d)"""), "$1−$2")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
        if (leaderName != null) text = text.replace("leaderName", leaderName)
        if (text.isEmpty()) continue
        val everyMatch = Regex("""^(.* from every )(.*)$""").matchEntire(text)
        if (everyMatch != null) {
            val prefix = everyMatch.groupValues[1]
            val target = everyMatch.groupValues[2]
            val idx = out.indexOfFirst { it.startsWith(prefix) }
            if (idx >= 0) {
                out[idx] = out[idx].replace(" and ", ", ") + " and " + target
                continue
            }
        }
        out.add(text)
    }
    return out
}
