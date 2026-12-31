package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Button
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.Scaling
import com.unciv.Constants
import com.unciv.UncivGame
import com.unciv.logic.city.CityFlags
import com.unciv.logic.civilization.AlertType
import com.unciv.logic.civilization.diplomacy.Demand
import com.unciv.logic.civilization.diplomacy.DiplomaticStatus
import com.unciv.logic.civilization.diplomacy.RelationshipLevel
import com.unciv.logic.map.HexCoord
import com.unciv.logic.map.mapunit.MapUnit
import com.unciv.models.UncivSound
import com.unciv.models.ruleset.Building
import com.unciv.models.ruleset.Building.BuildingType
import com.unciv.models.ruleset.tech.Technology
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.stats.Stat
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.audio.MusicMood
import com.unciv.ui.audio.MusicTrackChooserFlags
import com.unciv.ui.audio.SoundPlayer
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.objectdescriptions.TechnologyDescriptions
import com.unciv.ui.screens.pickerscreens.TechPickerScreen
import com.unciv.ui.screens.victoryscreen.VictoryScreen
import com.unciv.ui.screens.worldscreen.RenderEvent
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.view.CityView
import com.unciv.view.ForeignCivView
import com.unciv.view.PopupAlertView
import java.util.EnumSet

/**
 * Walnut event board matching prototype/screens/event.js and prototype/pictures/event*.jpg.
 * Handles every [AlertType], loads its large painting one by one, and disposes it when closed.
 */
internal class EventBoard(
    private val worldScreen: WorldScreen,
    private val alert: PopupAlertView,
    private val onClose: () -> Unit,
) : Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight), Disposable {

    private data class BringItem(val actor: Actor, val name: String, val words: String)
    private data class PickOption(
        val id: String,
        val title: String,
        val words: String,
        val actor: Actor,
        val buttonLabel: String,
        val tone: KeyTone = KeyTone.Blue,
        val tip: String? = null,
        val onConfirm: () -> Unit,
    )

    private val gameView get() = worldScreen.selectedGameView
    private val civView get() = gameView.civView
    private val civ get() = civView.getCiv()
    private val ruleset get() = civView.ruleset
    private val music get() = UncivGame.Current.musicController

    private var paintingTexture: Texture? = null
    private var selectedPick: PickOption? = null
    private var selectedNextTech: Technology? = null
    private val picksHolder = Table()
    private val buttonHolder = Table()
    private var valid = true

    val shouldOpen: Boolean get() = valid

    private fun p(points: Float) = HudStyle.points(points)

    init {
        pad(p(14f), p(14f), p(18f), p(14f))
        touchable = Touchable.enabled
        name = "event-board-${alert.type.name}"

        val built = buildSpec()
        if (built == null) {
            valid = false
        } else {
            assemble(built)
        }
    }

    private data class EventSpec(
        val kind: String,
        val title: String,
        val artPath: String,
        val wonderImageName: String? = null,
        val quote: Pair<String, String>? = null,
        val facts: String? = null,
        val brings: List<BringItem> = emptyList(),
        /** What it brings too, without pictures */
        val also: List<String> = emptyList(),
        val nextTechs: List<Technology> = emptyList(),
        val choices: List<PickOption> = emptyList(),
        val customActor: Actor? = null,
        val primaryButton: Triple<String, KeyTone, () -> Unit>? = null,
        val secondaryButton: Triple<String, KeyTone, () -> Unit>? = null,
    )

    private fun getCiv(civName: String): ForeignCivView? = gameView.getForeignCivView(civName)
    private fun getCity(cityId: String): CityView? = civView.cities().firstOrNull { it.id == cityId }

    private fun splitQuote(raw: String): Pair<String, String> {
        val clean = raw.tr(hideIcons = true).trim()
        val match = Regex("""^['"“](.+?)['"”]\s*[-–—]\s*(.+)$""", RegexOption.DOT_MATCHES_ALL).matchEntire(clean)
        if (match != null) return match.groupValues[1].trim() to match.groupValues[2].trim()
        val dash = clean.lastIndexOf(" - ")
        if (dash > 12) return clean.substring(0, dash).trim().trim('\'', '"') to clean.substring(dash + 3).trim()
        return clean.trim('\'', '"') to ""
    }

    private fun activateAction(actionName: String) {
        civView.activateAlertAction(alert.name, actionName)
    }

    private fun buildSpec(): EventSpec? = when (alert.type) {
        AlertType.TechResearched -> buildTechResearched()
        AlertType.WonderBuilt -> buildWonderBuilt()
        AlertType.CityConquered -> buildCityConquered("You have captured".tr())
        AlertType.CityTraded -> buildCityConquered("City received".tr())
        AlertType.DiplomaticMarriage -> buildCityConquered("Diplomatic marriage".tr())
        AlertType.RecapturedCivilian -> buildRecapturedCivilian()
        AlertType.DeclarationOfFriendship -> buildDeclarationOfFriendship()
        AlertType.FirstContact -> buildFirstContact()
        AlertType.WarDeclaration -> buildWarDeclaration()
        AlertType.Denounced -> buildDenouncement()
        AlertType.BorderConflict -> buildSimpleDiplomatic(
            "Border conflict".tr(),
            "Remove your troops in our border immediately!".tr(),
            "moments/captured.jpg",
        )
        AlertType.TilesStolen -> buildSimpleDiplomatic(
            "Territory claimed".tr(),
            "Those lands were not yours to take. This has not gone unnoticed.".tr(),
            "moments/nile.jpg",
        )
        AlertType.DemandToStopSettlingCitiesNear -> buildDemand(Demand.DoNotSettleNearUs)
        AlertType.CitySettledNearOtherCivDespiteOurPromise -> buildDemandViolation(Demand.DoNotSettleNearUs)
        AlertType.DemandToStopSpreadingReligion -> buildDemand(Demand.DoNotSpreadReligion)
        AlertType.ReligionSpreadDespiteOurPromise -> buildDemandViolation(Demand.DoNotSpreadReligion)
        AlertType.DemandToStopSpyingOnUs -> buildDemand(Demand.DontSpyOnUs)
        AlertType.SpyingOnUsDespiteOurPromise -> buildDemandViolation(Demand.DontSpyOnUs)
        AlertType.DemandToNotAttackUs -> buildDemand(Demand.DoNotAttackUs)
        AlertType.AttackedUsDespitePromise -> buildDemandViolation(Demand.DoNotAttackUs)
        AlertType.AcceptingDemand -> buildDemandResponse(accepted = true)
        AlertType.RejectingDemand -> buildDemandResponse(accepted = false)
        AlertType.BulliedProtectedMinor, AlertType.AttackedProtectedMinor, AlertType.AttackedAllyMinor -> buildMinorIncident()
        AlertType.Defeated -> buildDefeated()
        AlertType.GoldenAge -> buildGoldenAge()
        AlertType.StartIntro -> buildStartIntro()
        AlertType.GameHasBeenWon -> buildGameWon()
        AlertType.Event -> buildModEvent()
    }

    private fun buildTechResearched(): EventSpec {
        val tech = ruleset.technologies[alert.value]!!
        music.chooseTrack(tech.name, MusicMood.Researched, MusicTrackChooserFlags.setSpecific)

        val index = TechnologyDescriptions.buildTechIconsIndex(ruleset, civ)
        val brings = ArrayList<BringItem>()
        for (unit in index.enabledUnitsByTech[tech.name].orEmpty()) {
            val words = when {
                unit.rangedStrength > 0 -> "Strength [strength]".fillPlaceholders(unit.rangedStrength.tr()).tr()
                unit.strength > 0 -> "Strength [strength]".fillPlaceholders(unit.strength.tr()).tr()
                else -> unit.unitType.tr(hideIcons = true)
            }
            brings.add(BringItem(Thing.create(Thing.Kind.Unit, unit.name, 62f), unit.name.tr(hideIcons = true), words))
        }
        for (b in index.enabledBuildingsByTech[tech.name].orEmpty()) {
            val words = if (b.type == BuildingType.Wonder) "Wonder".tr()
            else tidyEffects(b.uniqueObjects.filterNot { it.isHiddenToUsers() }.map { it.getDisplayText() }).firstOrNull()
                ?: b.getShortDescription().tr(hideIcons = true).lineSequence().firstOrNull().orEmpty()
            brings.add(BringItem(Thing.create(Thing.Kind.Building, b.name, 62f), b.name.tr(hideIcons = true), words))
        }
        for (imp in index.improvementsByTechRequired[tech.name].orEmpty()) {
            brings.add(BringItem(Thing.create(Thing.Kind.Improvement, imp.name, 62f), imp.name.tr(hideIcons = true), "Workers can do it now".tr()))
        }
        for (res in index.resourcesByRevealedTech[tech.name].orEmpty()) {
            brings.add(BringItem(Thing.create(Thing.Kind.Resource, res.name, 62f), res.name.tr(hideIcons = true), "Becomes visible".tr()))
        }

        // Who has planned ahead isn't asked again
        val nextTechs = if (civ.tech.techsToResearch.isNotEmpty()) emptyList() else ruleset.technologies.values
            .filter { civ.tech.canBeResearched(it.name) && it.name != tech.name }
            .sortedWith(compareBy({ it.column?.columnNumber ?: 99 }, { it.row }))
            .take(4)

        val art = if ((ruleset.eras[tech.era()]?.eraNumber ?: 0) >= 1) "moments/classical.jpg" else "moments/bronze.jpg"
        return EventSpec(
            kind = "You have learned".tr(),
            title = tech.name.tr(hideIcons = true),
            artPath = art,
            quote = tech.quote.takeIf { it.isNotBlank() }?.let(::splitQuote),
            facts = tidyEffects(TechnologyDescriptions.getEffects(tech, civ)).take(4).joinToString("\n"),
            brings = brings.take(4),
            also = brings.drop(4).map { it.name },
            nextTechs = nextTechs,
            primaryButton = Triple("Continue".tr(), KeyTone.Blue) {
                activateAction(alert.actionNames.firstOrNull() ?: Constants.close)
                onClose()
            },
        )
    }

    private fun buildWonderBuilt(): EventSpec {
        val wonder = ruleset.buildings[alert.value]!!
        music.chooseTrack(wonder.name, MusicMood.Wonder, MusicTrackChooserFlags.setSpecific)
        val builtCity = civ.cities.firstOrNull { it.cityConstructions.isBuilt(wonder.name) }?.name
        val kind = if (builtCity != null) "[city] has built".fillPlaceholders(builtCity.tr(hideIcons = true)).tr() else "Wonder built".tr()

        val brings = ArrayList<BringItem>()
        for (u in wonder.uniqueObjects.filterNot { it.isHiddenToUsers() }) {
            when {
                u.type == UniqueType.OneTimeFreeTech -> brings.add(
                    BringItem(Round("painted/other/Science", ImageGetter.getDrawable("StatIcons/Science"), 62f),
                        "A technology".tr(), "Free, you choose it".tr())
                )
                u.params.isNotEmpty() && u.text.contains("free", ignoreCase = true) && ruleset.buildings.containsKey(u.params[0]) -> {
                    val bName = u.params[0]
                    val where = builtCity?.let { "Free, in [city]".fillPlaceholders(it.tr(hideIcons = true)).tr() } ?: "Free".tr()
                    brings.add(BringItem(Thing.create(Thing.Kind.Building, bName, 62f), bName.tr(hideIcons = true), where))
                }
                else -> {
                    if (brings.size < 3) {
                        val line = tidyEffects(listOf(u.getDisplayText())).firstOrNull()
                        if (!line.isNullOrBlank()) {
                            brings.add(BringItem(Thing.create(Thing.Kind.Building, wonder.name, 62f), line, ""))
                        }
                    }
                }
            }
        }
        val statSummary = tidyEffects(Stat.entries.mapNotNull { stat ->
            val v = wonder[stat].toInt()
            if (v != 0) "+$v ${stat.name}" else null
        })
        if (statSummary.isNotEmpty() && brings.size < 3) {
            brings.add(
                BringItem(
                    Round("painted/other/Culture", ImageGetter.getDrawable("StatIcons/Culture"), 62f),
                    statSummary.first(),
                    statSummary.drop(1).joinToString(", "),
                )
            )
        }

        val hasFreeTech = civ.tech.freeTechs > 0
        val defaultAction = alert.actionNames.firstOrNull() ?: Constants.close
        val button = if (hasFreeTech) {
            Triple("Choose a technology".tr(), KeyTone.Blue) {
                activateAction(defaultAction)
                onClose()
                worldScreen.game.pushScreen { TechPickerScreen(civ) }
            }
        } else {
            Triple("Continue".tr(), KeyTone.Blue) {
                activateAction(defaultAction)
                onClose()
            }
        }

        return EventSpec(
            kind = kind,
            title = wonder.name.tr(hideIcons = true),
            artPath = "moments/library.jpg",
            wonderImageName = wonder.name.takeIf { it != "The Great Library" && ImageGetter.wonderImageExists(it) },
            quote = wonder.quote.takeIf { it.isNotBlank() }?.let(::splitQuote),
            brings = brings.take(3),
            primaryButton = button,
        )
    }

    private fun buildCityConquered(kindLabel: String): EventSpec? {
        val city = getCity(alert.value) ?: return null
        val cityName = city.name.tr(hideIcons = true)
        val pop = city.getPopulationCount()
        val resist = if (city.isInResistance()) city.getFlag(CityFlags.Resistance) else 0
        val facts = buildString {
            append("[count] citizens live here.".fillPlaceholders(pop.tr()).tr())
            if (resist == 1) append(" ").append("They resist for 1 turn.".tr())
            else if (resist > 1) append(" ").append("They resist for [turns] turns.".fillPlaceholders(resist.tr()).tr())
            if (!civView.isOneCityChallenger() && !city.canBeDestroyed(justCaptured = true))
                append("\n").append("Original capitals and holy cities cannot be razed.".tr())
        }

        val mayAnnex = !civView.hasUnique(UniqueType.MayNotAnnexCities)
        val choices = ArrayList<PickOption>()
        for (actionName in alert.actionNames) {
            val lower = actionName.lowercase()
            when {
                lower.contains("puppet") -> choices.add(
                    PickOption(
                        id = actionName,
                        title = "Puppet".tr(),
                        words = (if (mayAnnex) "It decides itself what it builds. You can annex it later." else "It decides itself what it builds.").tr(),
                        actor = Round("moments/puppet", ImageGetter.getDrawable("OtherIcons/Puppet"), 100f),
                        buttonLabel = "Make it a puppet".tr(),
                        tone = KeyTone.Blue,
                        tip = "Puppeted cities do not increase your tech or policy cost.".tr() + "\n" +
                            "Puppeted cities also generate 25% less Science and Culture.".tr(),
                        onConfirm = { activateAction(actionName); onClose() },
                    )
                )
                lower.contains("annex") -> choices.add(
                    PickOption(
                        id = actionName,
                        title = "Annex".tr(),
                        words = "You decide. It is twice as unhappy until it has a courthouse.".tr(),
                        actor = Round("moments/annex", ImageGetter.getDrawable("OtherIcons/Cities"), 100f),
                        buttonLabel = "Annex [city]".fillPlaceholders(cityName).tr(),
                        tone = KeyTone.Blue,
                        onConfirm = { activateAction(actionName); onClose() },
                    )
                )
                lower.contains("raze") -> choices.add(
                    PickOption(
                        id = actionName,
                        title = "Raze".tr(),
                        words = "It burns down, one citizen each turn, until nothing is left.".tr(),
                        actor = Round("moments/raze", ImageGetter.getDrawable("OtherIcons/Fire"), 100f),
                        buttonLabel = "Raze [city]".fillPlaceholders(cityName).tr(),
                        tone = KeyTone.Red,
                        tip = (if (mayAnnex) "Razing the city annexes it, and starts burning the city to the ground."
                            else "Razing the city puppets it, and starts burning the city to the ground.").tr(),
                        onConfirm = { activateAction(actionName); onClose() },
                    )
                )
                lower.contains("liberate") -> {
                    val founder = city.getFoundingCiv()
                    val actor = if (founder != null) Nation(founder.getNation(), 100f)
                    else Round("moments/annex", ImageGetter.getDrawable("OtherIcons/Cities"), 100f)
                    val founderName = founder?.civName?.tr(hideIcons = true)
                    val desc = if (founderName != null) "Returns it to [$founderName].".tr(hideIcons = true)
                    else "Returns it to its original owner.".tr()
                    choices.add(
                        PickOption(
                            id = actionName,
                            title = "Liberate".tr(),
                            words = desc,
                            actor = actor,
                            buttonLabel = "Liberate [city]".fillPlaceholders(cityName).tr(),
                            tone = KeyTone.Blue,
                            tip = "Liberating a city returns it to its original owner, giving you a massive relationship boost with them!".tr(),
                            onConfirm = { activateAction(actionName); onClose() },
                        )
                    )
                }
                else -> choices.add(
                    PickOption(
                        id = actionName,
                        title = actionName.tr(hideIcons = true),
                        words = "",
                        actor = Round("moments/annex", ImageGetter.getDrawable("OtherIcons/Cities"), 100f),
                        buttonLabel = actionName.tr(hideIcons = true),
                        tone = KeyTone.Blue,
                        onConfirm = { activateAction(actionName); onClose() },
                    )
                )
            }
        }

        return EventSpec(
            kind = kindLabel,
            title = cityName,
            artPath = "moments/captured.jpg",
            facts = facts,
            choices = choices,
        )
    }

    private fun buildRecapturedCivilian(): EventSpec? {
        val pos = HexCoord.fromString(alert.value)
        val tileView = gameView.tileMapView.getTile(pos) ?: return null
        val captured = tileView.civilianUnit ?: return null
        val originalOwner = captured.getOriginalOwningCiv() ?: return null
        if (originalOwner.isDefeated()) return null

        val unitName = captured.name.tr(hideIcons = true)
        val ownerName = originalOwner.civName.tr(hideIcons = true)
        val choices = alert.actionNames.mapIndexed { idx, actionName ->
            val isReturn = idx == 0 || actionName.contains("return", ignoreCase = true) || actionName.contains(originalOwner.civName, ignoreCase = true)
            PickOption(
                id = actionName,
                title = actionName.tr(hideIcons = true),
                words = if (isReturn) "They will be grateful if we return it to them.".tr()
                else "It works for you from now on.".tr(),
                actor = Nation(if (isReturn) originalOwner.getNation() else civView.getNation(), 100f),
                buttonLabel = actionName.tr(hideIcons = true),
                tone = KeyTone.Blue,
                onConfirm = { activateAction(actionName); onClose() },
            )
        }
        return EventSpec(
            kind = "Freed from barbarians".tr(),
            title = "$ownerName $unitName",
            artPath = "moments/nile.jpg",
            facts = "The [$unitName] we liberated originally belonged to [$ownerName]. They will be grateful if we return it to them.".tr(hideIcons = true),
            choices = choices,
        )
    }

    private fun buildDeclarationOfFriendship(): EventSpec? {
        val other = getCiv(alert.value) ?: return null
        if (other.isDefeated() || other.getDiplomacyManagerWith(civView)?.diplomaticStatus == DiplomaticStatus.War) return null
        music.playVoice("${other.getNation().name}.declaringFriendship")
        val msg = other.getNation().declaringFriendship.ifEmpty { "My friend, shall we declare our friendship to the world?" }
        return buildDiplomaticChoice(
            other = other,
            kind = "Declaration of friendship".tr(),
            quote = msg.tr(hideIcons = true) to other.getNation().leaderName.tr(hideIcons = true),
            art = "moments/nile.jpg",
        )
    }

    private fun buildDemand(demand: Demand): EventSpec? {
        val other = getCiv(alert.value) ?: return null
        if (other.isDefeated()) return null
        return buildDiplomaticChoice(
            other = other,
            kind = other.getNation().leaderName.tr(hideIcons = true),
            quote = demand.demandText.tr(hideIcons = true) to other.civName.tr(hideIcons = true),
            art = "moments/nile.jpg",
        )
    }

    private fun buildDiplomaticChoice(
        other: ForeignCivView,
        kind: String,
        quote: Pair<String, String>,
        art: String,
    ): EventSpec {
        val actions = alert.actionNames
        if (actions.size <= 1) {
            val actionName = actions.firstOrNull() ?: Constants.close
            return EventSpec(
                kind = kind,
                title = other.civName.tr(hideIcons = true),
                artPath = art,
                quote = quote,
                primaryButton = Triple(actionName.tr(hideIcons = true), KeyTone.Blue) {
                    activateAction(actionName)
                    onClose()
                },
            )
        }
        val choices = actions.mapIndexed { idx, actionName ->
            val positive = idx == 0
            PickOption(
                id = actionName,
                title = actionName.tr(hideIcons = true),
                words = "",
                actor = Nation(if (positive) other.getNation() else civView.getNation(), 100f),
                buttonLabel = actionName.tr(hideIcons = true),
                tone = if (positive) KeyTone.Blue else KeyTone.Dark,
                onConfirm = { activateAction(actionName); onClose() },
            )
        }
        return EventSpec(
            kind = kind,
            title = other.civName.tr(hideIcons = true),
            artPath = art,
            quote = quote,
            choices = choices,
        )
    }

    private fun buildFirstContact(): EventSpec? {
        val other = getCiv(alert.value) ?: return null
        val nation = other.getNation()
        music.chooseTrack(other.civName, MusicMood.themeOrPeace, MusicTrackChooserFlags.setSpecific)
        music.playVoice("${other.civName}.introduction")
        val body = if (other.isCityState) "We have encountered the City-State of [${nation.name}]!".tr(hideIcons = true)
        else nation.introduction.tr(hideIcons = true)
        val actionName = alert.actionNames.firstOrNull() ?: Constants.close
        return EventSpec(
            kind = if (other.isCityState) "City-State".tr() else nation.leaderName.tr(hideIcons = true),
            title = nation.name.tr(hideIcons = true),
            artPath = "moments/nile.jpg",
            quote = body to if (other.isCityState) "" else nation.name.tr(hideIcons = true),
            primaryButton = Triple(actionName.tr(hideIcons = true), KeyTone.Blue) {
                activateAction(actionName)
                onClose()
            },
        )
    }

    private fun buildWarDeclaration(): EventSpec? {
        val other = getCiv(alert.value) ?: return null
        if (other.isDefeated()) return null
        music.chooseTrack(other.civName, MusicMood.War, MusicTrackChooserFlags.setSpecific)
        music.playVoice("${other.civName}.declaringWar")
        val msg = other.getNation().declaringWar.ifEmpty { "So be it. War is upon us." }
        val actionName = alert.actionNames.firstOrNull() ?: Constants.close
        return EventSpec(
            kind = "Declaration of war".tr(),
            title = other.civName.tr(hideIcons = true),
            artPath = "moments/captured.jpg",
            quote = msg.tr(hideIcons = true) to other.getNation().leaderName.tr(hideIcons = true),
            primaryButton = Triple(actionName.tr(hideIcons = true), KeyTone.Red) {
                activateAction(actionName)
                onClose()
            },
        )
    }

    private fun buildDenouncement(): EventSpec? {
        val other = getCiv(alert.value) ?: return null
        if (other.isDefeated()) return null
        val dm = other.getDiplomacyManagerWith(civView)
        val msg = if (dm?.isRelationshipLevelGE(RelationshipLevel.Competitor) == true) {
            music.playVoice("${other.getNation().name}.neutralDenouncing")
            other.getNation().neutralDenouncing.ifEmpty { "You have violated our bond of trust. This is intolerable!" }
        } else {
            music.playVoice("${other.getNation().name}.hateDenouncing")
            other.getNation().hateDenouncing.ifEmpty { "You are a scourge upon this earth. I denounce you!" }
        }
        val actionName = alert.actionNames.firstOrNull() ?: Constants.close
        return EventSpec(
            kind = "Denouncement".tr(),
            title = other.civName.tr(hideIcons = true),
            artPath = "moments/captured.jpg",
            quote = msg.tr(hideIcons = true) to other.getNation().leaderName.tr(hideIcons = true),
            primaryButton = Triple(actionName.tr(hideIcons = true), KeyTone.Blue) {
                activateAction(actionName)
                onClose()
            },
        )
    }

    private fun buildSimpleDiplomatic(kind: String, message: String, art: String): EventSpec? {
        val other = getCiv(alert.value) ?: return null
        if (other.isDefeated()) return null
        return buildDiplomaticChoice(other, kind, message to other.getNation().leaderName.tr(hideIcons = true), art)
    }

    private fun buildDemandViolation(demand: Demand): EventSpec? {
        val other = getCiv(alert.value) ?: return null
        if (other.isDefeated()) return null
        return buildDiplomaticChoice(
            other,
            other.getNation().leaderName.tr(hideIcons = true),
            demand.violationNoticedText.tr(hideIcons = true) to other.civName.tr(hideIcons = true),
            "moments/captured.jpg",
        )
    }

    private fun buildDemandResponse(accepted: Boolean): EventSpec? {
        val other = getCiv(alert.value) ?: return null
        if (other.isDefeated()) return null
        val msg = if (accepted) {
            music.playVoice("${other.civName}.acceptingDemand")
            other.getNation().acceptingDemand.ifEmpty { "We will comply, but our consent is given grudgingly." }
        } else {
            val dm = other.getDiplomacyManagerWith(civView)
            if (dm?.isRelationshipLevelGE(RelationshipLevel.Competitor) == true) {
                music.playVoice("${other.getNation().name}.neutralRejectingDemand")
                other.getNation().neutralRejectingDemand.ifEmpty { "Your demands are in poor taste. We shall decide this matter on our own." }
            } else {
                music.playVoice("${other.getNation().name}.hateRejectingDemand")
                other.getNation().hateRejectingDemand.ifEmpty { "Did you really expect us to bend to such brazen demands?" }
            }
        }
        val actionName = alert.actionNames.firstOrNull() ?: Constants.close
        return EventSpec(
            kind = if (accepted) "Accepting demand".tr() else "Rejecting demand".tr(),
            title = other.civName.tr(hideIcons = true),
            artPath = "moments/nile.jpg",
            quote = msg.tr(hideIcons = true) to other.getNation().leaderName.tr(hideIcons = true),
            primaryButton = Triple(actionName.tr(hideIcons = true), KeyTone.Blue) {
                activateAction(actionName)
                onClose()
            },
        )
    }

    private fun buildMinorIncident(): EventSpec? {
        val parts = alert.value.split('@')
        if (parts.size < 2) return null
        val aggressor = getCiv(parts[0]) ?: return null
        if (aggressor.isDefeated()) return null
        val minor = getCiv(parts[1]) ?: return null
        val nice = aggressor.getDiplomacyManagerWith(civView)?.isRelationshipLevelGE(RelationshipLevel.Neutral) == true
        val msg = when {
            alert.type == AlertType.BulliedProtectedMinor && nice ->
                "I've been informed that my armies have taken tribute from [${minor.civName}], a city-state under your protection."
            alert.type == AlertType.BulliedProtectedMinor ->
                "We asked [${minor.civName}] for a tribute recently and they gave in."
            nice ->
                "It's come to my attention that I may have attacked [${minor.civName}]."
            else ->
                "I thought you might like to know that I've launched an invasion of [${minor.civName}]."
        }
        return buildDiplomaticChoice(
            aggressor,
            minor.civName.tr(hideIcons = true),
            msg.tr(hideIcons = true) to aggressor.getNation().leaderName.tr(hideIcons = true),
            "moments/captured.jpg",
        )
    }

    private fun buildDefeated(): EventSpec? {
        val other = getCiv(alert.value) ?: return null
        music.chooseTrack(other.civName, MusicMood.Defeat, EnumSet.of(MusicTrackChooserFlags.SuffixMustMatch))
        music.playVoice("${other.civName}.defeated")
        val actionName = alert.actionNames.firstOrNull() ?: Constants.close
        return EventSpec(
            kind = "Defeated".tr(),
            title = other.civName.tr(hideIcons = true),
            artPath = "moments/captured.jpg",
            quote = other.getNation().defeated.tr(hideIcons = true) to other.getNation().leaderName.tr(hideIcons = true),
            primaryButton = Triple(actionName.tr(hideIcons = true), KeyTone.Blue) {
                activateAction(actionName)
                onClose()
            },
        )
    }

    private fun buildGoldenAge(): EventSpec {
        music.chooseTrack(civView.civName, MusicMood.Golden, MusicTrackChooserFlags.setSpecific)
        val actionName = alert.actionNames.firstOrNull() ?: Constants.close
        return EventSpec(
            kind = civView.civName.tr(hideIcons = true),
            title = "Golden Age".tr(),
            artPath = "moments/classical.jpg",
            facts = "Your citizens have been happy with your rule for so long that the empire enters a Golden Age!".tr(),
            primaryButton = Triple(actionName.tr(hideIcons = true), KeyTone.Blue) {
                activateAction(actionName)
                onClose()
            },
        )
    }

    private fun buildStartIntro(): EventSpec {
        val nation = civView.getNation()
        music.chooseTrack(nation.name, MusicMood.themeOrPeace, MusicTrackChooserFlags.setSpecific)
        music.playVoice("${nation.name}.startIntroPart1")
        val actionName = alert.actionNames.firstOrNull() ?: Constants.close
        val text = listOf(nation.startIntroPart1, nation.startIntroPart2)
            .filter { it.isNotBlank() }.joinToString("\n\n") { it.tr(hideIcons = true) }
        return EventSpec(
            kind = nation.leaderName.tr(hideIcons = true),
            title = nation.name.tr(hideIcons = true),
            artPath = "moments/classical.jpg",
            facts = text,
            primaryButton = Triple(actionName.tr(hideIcons = true), KeyTone.Blue) {
                activateAction(actionName)
                onClose()
            },
        )
    }

    private fun buildGameWon(): EventSpec? {
        val victory = gameView.getVictoryData() ?: return null
        val closeName = alert.actionNames.firstOrNull { it == Constants.close } ?: Constants.close
        return EventSpec(
            kind = victory.victoryType.tr(hideIcons = true),
            title = victory.winningCivObject.civName.tr(hideIcons = true),
            artPath = "moments/classical.jpg",
            facts = "[${victory.winningCivObject.civName}] has won a [${victory.victoryType}] Victory!".tr(hideIcons = true),
            primaryButton = Triple("Victory status".tr(), KeyTone.Blue) {
                onClose()
                worldScreen.game.pushScreen { VictoryScreen(worldScreen) }
            },
            secondaryButton = Triple(closeName.tr(hideIcons = true), KeyTone.Dark) {
                activateAction(closeName)
                onClose()
            },
        )
    }

    private fun buildModEvent(): EventSpec? {
        val split = alert.value.split(Constants.stringSplitCharacter)
        val eventName = split[0]
        var unit: MapUnit? = null
        for (i in 1 until split.size) {
            if (split[i].startsWith("unitId=")) {
                val id = split[i].substringAfter("unitId=").toIntOrNull()
                if (id != null) unit = civ.units.getUnitById(id)
            }
        }
        val event = ruleset.events[eventName] ?: return null
        val render = RenderEvent(event, worldScreen, unit) { onClose() }
        if (!render.isValid) return null
        return EventSpec(
            kind = "Event".tr(),
            title = event.name.tr(hideIcons = true),
            artPath = "moments/ruins.jpg",
            customActor = render,
        )
    }

    private fun assemble(spec: EventSpec) {
        val boardW = 868f
        val innerW = boardW - 28f
        val hasNext = spec.nextTechs.isNotEmpty()
        val picH = if (hasNext) 288f else 356f

        // 1. Painting + overlapping brass Nameplate
        val heroStack = Group().apply {
            isTransform = false
            setSize(p(innerW), p(picH + 34f))
        }
        val pictureActor = createFramedPicture(spec.artPath, spec.wonderImageName)
        pictureActor.setBounds(0f, p(34f), p(innerW), p(picH))
        heroStack.addActor(pictureActor)

        val nameplate = createEventNameplate(spec.kind, spec.title)
        nameplate.pack()
        val plateW = nameplate.prefWidth.coerceIn(p(360f), p(innerW - 40f))
        val plateH = nameplate.prefHeight.coerceAtLeast(p(64f))
        nameplate.setBounds((p(innerW) - plateW) / 2f, p(2f), plateW, plateH)
        heroStack.addActor(nameplate)

        add(heroStack).size(p(innerW), p(picH + 34f)).padBottom(p(14f)).row()

        // 2. Quote or Facts
        if (spec.quote != null) {
            val (body, author) = spec.quote
            add(HudStyle.label(body, 17f, Color.valueOf("#e9dfc8"), translate = false).apply {
                wrap = true
                setAlignment(Align.center)
            }).width(p(innerW - 108f)).center().row()
            if (author.isNotBlank()) {
                add(HudStyle.label(author, 15.5f, Color.valueOf("#b8a988"), translate = false).apply {
                    setAlignment(Align.center)
                }).padTop(p(3f)).center().row()
            }
        }
        if (!spec.facts.isNullOrBlank()) {
            add(HudStyle.label(spec.facts, 17f, Color.valueOf("#e9dfc8"), translate = false).apply {
                wrap = true
                setAlignment(Align.center)
            }).width(p(innerW - 108f)).center().padTop(if (spec.quote != null) p(8f) else 0f).row()
        }

        // 3. What it brings row
        if (spec.brings.isNotEmpty()) {
            val bringsRow = Table().apply { center() }
            val colW = (innerW / spec.brings.size).coerceAtMost(204f)
            for (item in spec.brings) {
                val cell = Table().apply {
                    top()
                    add(item.actor).size(p(62f)).padBottom(p(8f)).row()
                    add(HudStyle.label(item.name, 17f, HudStyle.text, medium = true, translate = false).apply {
                        wrap = true
                        setAlignment(Align.center)
                    }).width(p(colW - 12f)).center().row()
                    if (item.words.isNotBlank()) {
                        add(HudStyle.label(item.words, 14.5f, Color.valueOf("#c9bda2"), translate = false).apply {
                            wrap = true
                            setAlignment(Align.center)
                        }).width(p(colW - 12f)).center().padTop(p(2f))
                    }
                }
                bringsRow.add(cell).width(p(colW)).top().pad(0f, p(6f), 0f, p(6f))
            }
            add(bringsRow).padTop(p(16f)).center().row()
            if (spec.also.isNotEmpty())
                add(HudStyle.label("Also: [${spec.also.joinToString(", ")}]".tr(hideIcons = true), 15.5f, Color.valueOf("#c9bda2"), translate = false).apply {
                    wrap = true
                    setAlignment(Align.center)
                }).width(p(innerW - 108f)).center().padTop(p(10f)).row()
        }

        // 4. Tech "What next?" quick-pick row OR multi-choice medals OR custom RenderEvent
        when {
            spec.nextTechs.isNotEmpty() -> {
                add(HudStyle.label("What next?", 20f, Color.valueOf("#e6dcc4"), medium = true))
                    .padTop(p(14f)).center().row()
                add(picksHolder).padTop(p(10f)).center().row()
                add(buttonHolder).padTop(p(14f)).center().row()
                rebuildNextTechPicks(spec.nextTechs)
            }
            spec.choices.isNotEmpty() -> {
                add(picksHolder).padTop(p(18f)).center().row()
                add(buttonHolder).padTop(p(18f)).center().row()
                rebuildChoiceMedals(spec.choices)
            }
            spec.customActor != null -> {
                add(spec.customActor).growX().padTop(p(12f)).row()
            }
            spec.primaryButton != null -> {
                val buttons = Table()
                spec.secondaryButton?.let { (label, tone, action) ->
                    buttons.add(Key(label, tone, large = true, action = action))
                        .minWidth(p(200f)).height(p(48f)).padRight(p(14f))
                }
                val (label, tone, action) = spec.primaryButton
                buttons.add(Key(label, tone, large = true, action = action).apply { name = "event-primary" })
                    .minWidth(p(300f)).height(p(50f))
                add(buttons).padTop(p(18f)).center().row()
            }
        }
    }

    private fun rebuildNextTechPicks(nextTechs: List<Technology>) {
        picksHolder.clearChildren()
        buttonHolder.clearChildren()

        val colW = (820f / nextTechs.size).coerceAtMost(200f)
        for (tech in nextTechs) {
            val isSelected = selectedNextTech?.name == tech.name
            val turns = civ.tech.turnsToTech(tech.name)
            val turnsLabel = if (turns == "1") "1 turn".tr() else "[turns] turns".fillPlaceholders(turns).tr()
            val medal = buildMedalPick(
                title = tech.name.tr(hideIcons = true),
                words = turnsLabel,
                actor = Thing.create(Thing.Kind.Tech, tech.name, 66f),
                sizePts = 66f,
                selected = isSelected,
                widthPts = colW,
                actorName = "event-next-${tech.name}",
            ) {
                selectedNextTech = if (isSelected) null else tech
                SoundPlayer.play(UncivSound.Click)
                rebuildNextTechPicks(nextTechs)
            }
            picksHolder.add(medal).width(p(colW)).top().pad(0f, p(6f), 0f, p(6f))
        }

        val chosen = selectedNextTech
        val defaultAction = alert.actionNames.firstOrNull() ?: Constants.close
        val btn = if (chosen != null) {
            Key("Research [${chosen.name.tr(hideIcons = true)}]", KeyTone.Blue, large = true) {
                civ.tech.techsToResearch = arrayListOf(chosen.name)
                civ.tech.updateResearchProgress()
                activateAction(defaultAction)
                worldScreen.shouldUpdate = true
                onClose()
            }
        } else {
            Key("Decide later", KeyTone.Dark, large = true) {
                activateAction(defaultAction)
                onClose()
            }
        }.apply { name = "event-primary" }
        buttonHolder.add(btn).minWidth(p(300f)).height(p(50f))
    }

    private fun rebuildChoiceMedals(choices: List<PickOption>) {
        picksHolder.clearChildren()
        buttonHolder.clearChildren()

        val colW = (820f / choices.size).coerceAtMost(260f)
        for (option in choices) {
            val isSelected = selectedPick?.id == option.id
            val medal = buildMedalPick(
                title = option.title,
                words = option.words,
                actor = option.actor,
                sizePts = 100f,
                selected = isSelected,
                widthPts = colW,
                actorName = "event-choice-${option.id}",
                tip = option.tip,
            ) {
                selectedPick = if (isSelected) null else option
                SoundPlayer.play(UncivSound.Click)
                rebuildChoiceMedals(choices)
            }
            picksHolder.add(medal).width(p(colW)).top().pad(0f, p(7f), 0f, p(7f))
        }

        val pick = selectedPick
        val btn = if (pick != null) {
            Key(pick.buttonLabel, pick.tone, large = true) { pick.onConfirm() }
        } else {
            Key("Choose first", KeyTone.Dark, large = true, reason = "Choose one of them. It can't be changed later") {}
        }.apply { name = "event-primary" }
        buttonHolder.add(btn).minWidth(p(300f)).height(p(50f))
    }

    private fun buildMedalPick(
        title: String,
        words: String,
        actor: Actor,
        sizePts: Float,
        selected: Boolean,
        widthPts: Float,
        actorName: String,
        tip: String? = null,
        onClickAction: () -> Unit,
    ): Button {
        val side = p(sizePts)
        val coin = Group().apply {
            isTransform = false
            touchable = Touchable.disabled
            setSize(side, side)
            if (selected) {
                val expand = p(5.5f)
                val ringSize = side + expand * 2f
                val circle = ImageGetter.getCircleDrawable()
                addActor(Image(circle).apply {
                    color = Color.BLACK
                    setBounds(-expand - p(1.5f), -expand - p(1.5f), ringSize + p(3f), ringSize + p(3f))
                })
                addActor(Image(circle).apply {
                    color = Color.valueOf("#efe5cb")
                    setBounds(-expand, -expand, ringSize, ringSize)
                })
            }
            actor.touchable = Touchable.disabled
            actor.setBounds(0f, 0f, side, side)
            addActor(actor)
        }

        val titleActor: Actor = if (selected) {
            Table().apply {
                background = keyFace(KeyTone.Bone)
                pad(p(2f), p(12f), p(2f), p(12f))
                val label = HudStyle.label(title, 19f, HudStyle.boneText, medium = true, translate = false)
                label.setAlignment(Align.center)
                add(label).wrapped(p(widthPts - 24f))
            }
        } else {
            HudStyle.label(title, 19f, HudStyle.woodText, medium = true, translate = false).apply {
                wrap = true
                setAlignment(Align.center)
            }
        }

        return Button(Button.ButtonStyle()).apply {
            name = actorName
            touchable = Touchable.enabled
            top()
            add(coin).size(side).padBottom(p(9f)).row()
            val titleCell = add(titleActor).center().padBottom(p(4f))
            if (!selected) titleCell.width(p(widthPts - 8f))
            row()
            if (words.isNotBlank()) {
                add(HudStyle.label(words, 14.5f, Color.valueOf("#d3c7ad"), translate = false).apply {
                    wrap = true
                    setAlignment(Align.center)
                }).width(p(widthPts - 14f)).center()
            }
            hover(this, tip)
            onActivation(UncivSound.Click, onClickAction)
        }
    }

    private fun createFramedPicture(artPath: String, wonderImageName: String?): Stack {
        val drawable = if (wonderImageName != null && ImageGetter.wonderImageExists(wonderImageName)) {
            ImageGetter.getDrawable("WonderImages/$wonderImageName")
        } else {
            paintingTexture = InterfaceArt.openPicture(artPath)
            paintingTexture?.let { TextureRegionDrawable(TextureRegion(it)) } ?: ImageGetter.getDrawable("OtherIcons/World")
        }
        return Stack().apply {
            touchable = Touchable.disabled
            add(Table().apply {
                clip = true
                add(Image(drawable, Scaling.fill)).grow().pad(p(2f))
            })
            add(Image(prototypePatch("picture") ?: PanelShape.BannerEdge.create()))
        }
    }

    private fun createEventNameplate(kind: String, title: String): Table = Table().apply {
        background = prototypePatch("nameplate") ?: PanelShape.Paper.create()
        pad(p(8f), p(28f), p(9f), p(28f))
        val screw = InterfaceArt.icon("pieces/screw")
        if (screw != null) add(Image(screw)).size(p(9f)).padRight(p(14f))
        val center = Table().apply {
            if (kind.isNotBlank()) {
                add(HudStyle.label(kind, 15f, Color.valueOf("#3d311f"), medium = true, translate = false).apply {
                    setAlignment(Align.center)
                }).center().padBottom(p(2f)).row()
            }
            add(HudStyle.label(title, 27f, HudStyle.boneText, medium = true, translate = false).apply {
                setAlignment(Align.center)
            }).center()
        }
        add(center).growX().center()
        if (screw != null) add(Image(screw)).size(p(9f)).padLeft(p(14f))
    }

    override fun dispose() {
        paintingTexture?.dispose()
        paintingTexture = null
    }
}
