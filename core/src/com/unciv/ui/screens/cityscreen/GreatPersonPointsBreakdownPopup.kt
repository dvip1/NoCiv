package com.unciv.ui.screens.cityscreen

import com.badlogic.gdx.scenes.scene2d.Touchable
import com.unciv.logic.city.GreatPersonPointsBreakdown
import com.unciv.models.translations.tr
import com.unciv.ui.components.extensions.toStringSigned
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.popups.Popup
import com.unciv.ui.screens.civilopediascreen.FormattedLine
import com.unciv.ui.screens.civilopediascreen.MarkupRenderer
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle
import com.unciv.ui.screens.worldscreen.hud3d.Well
import com.unciv.ui.screens.worldscreen.hud3d.hover
import com.unciv.ui.screens.worldscreen.hud3d.wordsLine

class GreatPersonPointsBreakdownPopup(
    cityScreen: CityScreen,
    gppBreakdown: GreatPersonPointsBreakdown,
    greatPerson: String?,
) : Popup(cityScreen) {
    init {
        val title = greatPerson ?: "Great person points"
        val seen = ArrayList<FormattedLine>()

        fun append(entry: GreatPersonPointsBreakdown.Entry, isPercentage: Boolean) {
            val text = if (greatPerson == null) entry.toString(isPercentage)
            else entry.counter[greatPerson].takeIf { it != 0 }?.let { entry.toString(isPercentage, it) } ?: return
            seen += FormattedLine(text, entry.pediaLink.orEmpty())
        }

        for (entry in gppBreakdown.basePoints) append(entry, false)
        for (entry in gppBreakdown.percentBonuses) append(entry, true)

        if (HudStyle.active) {
            val heading = HudStyle.label("${title.tr(hideIcons = true)} (${cityScreen.cityView.name})",
                22f, HudStyle.woodText, medium = true, translate = false).apply { wrap = true }
            add(heading).width(HudStyle.points(420f)).padBottom(HudStyle.points(12f)).row()
            val well = Well().apply {
                pad(HudStyle.points(14f))
                for (line in seen) {
                    val link = line.link
                    val row = wordsLine(line.text.tr(hideIcons = true), 16f)
                    if (link.isNotEmpty()) {
                        row.touchable = Touchable.enabled
                        hover(row, "Civilopedia")
                        row.onActivation { cityScreen.openCivilopedia(link) }
                    }
                    add(row).growX().padBottom(HudStyle.points(7f)).row()
                }
            }
            add(well).width(HudStyle.points(420f)).row()
        } else {
            val header = FormattedLine("«GOLD»{$title}«» ({${cityScreen.cityView.name}})", header = 2, centered = true)
            add(MarkupRenderer.render(listOf(header, FormattedLine(separator = true)) + seen) {
                cityScreen.openCivilopedia(it)
            })
        }

        addCloseButton()
        open(true)
    }

    private fun GreatPersonPointsBreakdown.Entry.toString(isPercentage: Boolean) =
        "{$source}: " +
        when {
            isAllGP -> (counter.values.firstOrNull() ?: 0).toStringSigned() + (if (isPercentage) "%" else "")
            isPercentage -> counter.entries.joinToString { it.value.toStringSigned() + "% {${it.key}}" }
            else -> counter.entries.joinToString { it.value.toStringSigned() + " {${it.key}}" }
        }

    private fun GreatPersonPointsBreakdown.Entry.toString(isPercentage: Boolean, amount: Int) =
        "{$source}: " +
            amount.toStringSigned() +
            (if (isPercentage) "%" else "")
}
