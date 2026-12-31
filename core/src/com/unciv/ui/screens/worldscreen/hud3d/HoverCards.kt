package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.scenes.scene2d.Actor
import com.unciv.models.ruleset.Building
import com.unciv.models.ruleset.IConstruction
import com.unciv.models.ruleset.INonPerpetualConstruction
import com.unciv.models.ruleset.unique.IHasUniques
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.ruleset.unit.BaseUnit
import com.unciv.models.stats.Stat
import com.unciv.models.translations.tr
import com.unciv.ui.components.extensions.toStringSigned
import com.unciv.ui.objectdescriptions.uniquesToDescription
import com.unciv.view.CityView
import com.unciv.view.MapUnitView
import com.unciv.view.isCivilian
import kotlin.math.abs
import kotlin.math.roundToInt

/** More would be a page of the Civilopedia, which is a right click away */
private const val MOST_WORDS = 4

/** What these say is a number of the card already, or matters to the rules only */
private val notWorthWords = setOf(
    UniqueType.ConsumesResources, UniqueType.CostsResources, UniqueType.RuinsUpgrade, UniqueType.Unbuildable
)

/** What is good to know before building something in a city.
 *  @param problems Why it can't be built or bought, translated */
internal fun constructionCard(city: CityView, construction: IConstruction, problems: List<String>): HoverCard {
    val card = HoverCard(construction.name.tr(hideIcons = true))
    if (construction is INonPerpetualConstruction)
        card.fact(Good(YieldIcon.Production), "Cost".tr(), city.getConstructionProductionCost(construction).tr())
    val words = ArrayList<String>()
    when (construction) {
        is BaseUnit -> {
            card.unitFacts(construction)
            words.addEffects(construction, construction.replacementTextForUniques)
            words.addAll(construction.promotions.map { it.tr(hideIcons = true) })
        }
        is Building -> {
            for ((stat, amount) in city.getBuildingStats(construction)) card.fact(stat, signed(amount))
            for ((stat, percent) in city.getBuildingStatPercentageBonuses(construction))
                if (percent != 0f) card.fact(stat, "${percent.roundToInt().toStringSigned()}%")
            if (construction.maintenance != 0 && !city.hasFreeBuilding(construction))
                card.fact(Good(YieldIcon.Gold), "Maintenance".tr(), (-construction.maintenance).tr())
            if (construction.cityStrength != 0.0) card.fact(symbol("shield"), "City strength".tr(), signed(construction.cityStrength.toFloat()))
            if (construction.cityHealth != 0) card.fact(Good(YieldIcon.Heart), "City health".tr(), construction.cityHealth.toStringSigned())
            for ((specialist, amount) in construction.newSpecialists())
                words += "${amount.toStringSigned()} ${"[$specialist] slots".tr(hideIcons = true)}"
            for ((person, points) in construction.greatPersonPoints)
                words += "${points.toStringSigned()} ${"[$person] points".tr(hideIcons = true)}"
            words.addEffects(construction, construction.replacementTextForUniques)
        }
        else -> {}
    }
    if (construction is INonPerpetualConstruction)
        for (needs in listOf(city.getResourceRequirementsPerTurn(construction), city.getStockpiledResourceRequirements(construction)))
            for ((resource, amount) in needs) card.fact(Thing.flat(Thing.Kind.Resource, resource, 20f), resource.tr(hideIcons = true), amount.tr())
    card.someWords(words)
    for (problem in problems.distinct()) card.words(problem, isBad = true)
    return card
}

/** @return `null` if a glance at the panel says it all */
internal fun unitCard(unit: MapUnitView): HoverCard? {
    val promotions = unit.getPromotions().filterNot { it.hasUnique(UniqueType.NotShownOnWorldScreen) }.map { it.name.tr(hideIcons = true) }.toList()
    if (unit.isCivilian() && promotions.isEmpty()) return null
    val card = HoverCard(unit.displayName().tr(hideIcons = true))
    if (!unit.isCivilian()) card.unitFacts(unit.getBaseUnit(), withMovement = false)
        .fact(Actor(), "XP".tr(), "${unit.xp.tr()} / ${unit.xpForNextPromotion().tr()}")
    if (promotions.isNotEmpty()) card.words(promotions.joinToString(", "))
    return card
}

private fun HoverCard.unitFacts(unit: BaseUnit, withMovement: Boolean = true) = apply {
    if (unit.strength != 0) fact(symbol("warrior"), "Strength".tr(), unit.strength.tr())
    if (unit.rangedStrength != 0) {
        fact(symbol("archer"), "Ranged strength".tr(), unit.rangedStrength.tr())
        fact(Actor(), "Range".tr(), unit.range.tr())
    }
    if (withMovement && unit.movement != 0) fact(symbol("steps"), "Movement".tr(), unit.movement.tr())
}

private fun symbol(name: String) = Symbol(name, 20f, when (name) {
    "warrior" -> "StatIcons/Strength"
    "archer" -> "StatIcons/RangedStrength"
    "steps" -> "StatIcons/Movement"
    else -> "OtherIcons/Shield"
})

/** @param instead What a mod wants to be read in place of its rules */
private fun MutableList<String>.addEffects(source: IHasUniques, instead: String) {
    if (instead.isNotEmpty()) add(instead.tr(hideIcons = true))
    else source.uniquesToDescription(this) { type in notWorthWords }
}

internal fun HoverCard.someWords(words: List<String>, most: Int = MOST_WORDS) = apply {
    for (line in words.filter { it.isNotBlank() }.take(most)) words(line)
}

/** Where the [stat] of a city comes from */
internal fun cityStatCard(city: CityView, stat: Stat, total: String): HoverCard {
    val card = HoverCard(stat.name.tr(hideIcons = true), total)
    for ((source, stats) in city.getFinalStatList()) {
        if (abs(stats[stat]) >= 0.05f) card.fact(null, source.tr(hideIcons = true), signed(stats[stat]))
    }
    return card
}

internal fun signed(amount: Float): String {
    val whole = amount.roundToInt()
    return if (abs(amount - whole) < 0.05f) whole.toStringSigned() else "%+.1f".format(amount)
}
