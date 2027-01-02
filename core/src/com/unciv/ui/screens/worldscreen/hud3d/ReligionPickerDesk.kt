package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.GUI
import com.unciv.UncivGame
import com.unciv.logic.civilization.Civilization
import com.unciv.models.ruleset.Belief
import com.unciv.models.ruleset.BeliefType
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onRightClick
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarResources
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarStats

internal fun religionStrip(civ: Civilization): TopStrip? = UncivGame.Current.worldScreen?.let { world ->
    TopStrip(world, WorldScreenTopBarStats(world.topBar), WorldScreenTopBarResources(world.topBar)).apply { update(civ) }
}

// Shorter wording from the religion prototype, filled from the actual unique's parameters.
private val beliefPhrases = listOf(
    Regex("""\[(\+\d+ Faith)] from \[Tundra] tiles without \[Forest] \[in this city]""") to
        "[yield] from every Tundra without forest",
    Regex("""\[All] Units adjacent to this city heal \[\+(\d+)] HP per turn when healing""") to
        "Units beside your cities heal [amount] more each turn",
    Regex("""\[\+(\d+)]% growth \[in this city]""") to "Cities grow [amount]% faster",
    Regex("""\[\+(\d+)]% Strength for cities <when attacking>""") to "Cities shoot [amount]% harder",
    Regex("""\[(\+\d+ Science)] from each Trade Route""") to "[yield] for each trade route",
    Regex("""\[(\+\d+ Happiness)] \[in cities following this religion] <in cities with at least \[(\d+)] \[Population]>""") to
        "[yield] in cities with [citizens] citizens or more",
    Regex("""\[(\+\d+ Gold)] from every \[(\d+)] global followers \[in all cities]""") to
        "[yield] for every [count] followers",
)

internal fun beliefWords(belief: Belief): List<String> {
    val effects = belief.uniqueObjects.filterNot { it.isHiddenToUsers() }.map { it.getDisplayText() }.toMutableList()
    // These two rules may be written separately but only collapse if they grant the same bonus.
    val ancientPattern = Regex("""\[(\+\d+)]% Production when constructing \[Ancient era] wonders \[in cities following this religion]""")
    val ancient = effects.indexOfFirst(ancientPattern::matches)
    if (ancient >= 0) {
        val classical = effects.indexOf(effects[ancient].replace("Ancient era", "Classical era"))
        if (classical >= 0) {
            val amount = ancientPattern.matchEntire(effects[ancient])!!.groupValues[1]
            effects[ancient] = "[amount]% Production for Ancient and Classical wonders".fillPlaceholders(amount)
            effects.removeAt(classical)
        }
    }
    return tidyEffects(effects.map { raw ->
        beliefPhrases.firstNotNullOfOrNull { (pattern, phrase) ->
            val values = pattern.matchEntire(raw)?.groupValues?.drop(1) ?: return@firstNotNullOfOrNull null
            phrase.fillPlaceholders(*values.toTypedArray())
        } ?: raw
    })
}

internal fun beliefPortrait(belief: Belief, size: Float, off: Boolean = false): Actor {
    val kind = Thing.Kind.Belief
    val picture = Thing.painting(kind, belief.name)
    val fallback = sequenceOf(kind.icon(belief.name), "ReligionIcons/${belief.name}", "ReligionIcons/${belief.type.name}")
        .firstOrNull(ImageGetter::imageExists)
        ?.let(ImageGetter::getDrawable)
        ?: ImageGetter.getDrawable("ReligionIcons/Beliefs")
    return Round(picture, fallback, size, off)
}

internal fun religionSign(name: String, size: Float, off: Boolean = false): Actor {
    val icon = Thing.Kind.Religion.icon(name)
    val relief = Thing.relief(Thing.Kind.Religion, name)
    if (relief != null) return Thing.reliefActor(Thing.Kind.Religion, name, size, off)
    val fallback = if (ImageGetter.imageExists(icon)) ImageGetter.getDrawable(icon)
        else InterfaceArt.icon("relief/other/Question")
    return Round(null, fallback, size, off)
}

internal fun religionHollow(fills: Boolean = false): Actor = Stack().apply {
    val circle = ImageGetter.getCircleDrawable()
    add(Image(circle).apply { color = Color.valueOf(if (fills) "#e3d8bc" else "#5d5038") })
    add(Table().apply {
        add(Image(circle).apply { color = Color.valueOf("#0d0b0a") })
            .grow().pad(p(if (fills) 2.5f else 1.5f))
    })
}

private fun p(size: Float) = HudStyle.points(size)

private data class TrayPiece(
    val label: String,
    val picture: Actor,
    val words: List<String>,
    val held: Boolean,
    val unavailable: String?,
    val actorName: String,
    val details: (() -> Unit)? = null,
    val pick: () -> Unit
)

private fun tray(pieces: List<TrayPiece>, height: Float, pieceSize: Float, columnsWide: Float): Across {
    val perRow = (pieces.size + 1) / 2
    val table = Table().apply { top() }
    val rowHeight = (height - if (perRow * columnsWide <= 1552f) 10f else 26f) / 2f
    val padX = 11f
    val textWidth = p((columnsWide - padX * 2f).coerceAtLeast(140f))
    for (row in listOf(pieces.take(perRow), pieces.drop(perRow))) {
        if (row.isEmpty()) continue
        val rowTable = Table()
        for (piece in row) {
            val medal = Medal(piece.label, piece.picture, pieceSize, piece.words.take(2),
                piece.held, piece.unavailable, maxWidth = textWidth, action = piece.pick).apply {
                name = piece.actorName
                top()
                pad(0f, p(padX), 0f, p(padX))
                if (piece.details != null) onRightClick(action = piece.details)
                if (piece.unavailable == null && piece.words.size > 2) {
                    hover(this, piece.words.joinToString("\n"))
                }
            }
            rowTable.add(medal).width(p(columnsWide)).height(p(rowHeight)).top()
        }
        table.add(rowTable).padTop(p(14f)).padBottom(p(-14f)).row()
    }
    return Across(table)
}

/** Pantheon medals in a two-row tray, with the held belief awaiting confirmation. */
internal class PantheonDesk(
    private val screen: BaseScreen,
    civ: Civilization,
    private val beliefs: List<Belief>,
    private val unavailable: (Belief) -> String?,
    private val isFree: Boolean,
    private val confirm: (Belief) -> Unit,
) : Table() {
    private var selected: Belief? = null
    private val desk: Screen
    private var scroll: Across? = null

    init {
        val manager = civ.religionManager
        val faith = manager.storedFaith.tr()
        val price = manager.faithForPantheon().tr()
        val words = if (isFree) "Free".tr() else "[$faith], it costs [$price]".tr()
        desk = Screen("Choose a pantheon", Material.BrownLeather, side = Amount(YieldIcon.Faith, words, 22f),
            strip = religionStrip(civ)) { screen.game.popScreen() }
        add(desk).grow()
        setFillParent(true)
        rebuild()
    }

    private fun rebuild() {
        val position = scroll?.scrollX ?: 0f
        val belief = selected
        scroll = tray(beliefs.map { choice ->
            val reason = unavailable(choice)
            TrayPiece(choice.name.tr(hideIcons = true), beliefPortrait(choice, 160f, reason != null),
                beliefWords(choice), choice == belief, reason, "religion-pantheon-belief-${choice.name}",
                details = { screen.openCivilopedia(choice.makeLink()) }) {
                selected = if (choice == belief) null else choice
                rebuild()
            }
        }, 660f, 160f, 310f)
        desk.contents.clearChildren()
        desk.contents.add(scroll).grow().minSize(0f).row()
        desk.contents.add(ChoiceBar("One belief for all your cities", "Follow",
            if (belief == null) "Choose a belief first" else if (!GUI.isMyTurn()) GUI.notYourTurn else null,
            belief?.name?.tr(hideIcons = true), belief?.let(::beliefWords).orEmpty(),
            belief?.let { beliefPortrait(it, 66f) },
            tone = KeyTone.Blue, buttonName = "religion-pantheon-follow") {
            selected?.let(confirm)
        }).growX().height(p(84f)).pad(p(8f), p(14f), p(9f), p(14f))
        validate()
        scroll?.apply {
            validate()
            scrollX = position
            updateVisualScroll()
        }
    }
}

/** Shared founding and enhancement desk, including extra belief slots from a ruleset. */
internal class FoundReligionDesk(
    private val screen: BaseScreen,
    private val civ: Civilization,
    private val hasSignPicker: Boolean,
    private val signs: List<String>,
    private val knownBeliefs: List<Belief>,
    private val slots: List<Slot>,
    private val listBeliefs: (BeliefType) -> List<Belief>,
    private val unavailable: (Int, Belief) -> String?,
    private val currentSign: () -> String?,
    private val currentName: () -> String?,
    private val setSign: (String?) -> Unit,
    private val chooseBelief: (Int, Belief?) -> Unit,
    private val rename: (() -> Unit) -> Unit,
    private val confirm: () -> Unit
) : Table() {
    data class Slot(val type: BeliefType, val belief: () -> Belief?)

    private val desk = Screen(if (hasSignPicker) "Found a religion" else "Enhance religion",
        Material.BrownLeather, strip = religionStrip(civ)) { screen.game.popScreen() }
    private var active = if (hasSignPicker) -1 else 0
    private var previousTray = active
    private var scroll: Across? = null

    init {
        add(desk).grow()
        setFillParent(true)
        rebuild()
    }

    private fun currentTitle() = if (active < 0) "Its sign"
        else slots.getOrNull(active)?.let { slotTitle(it.type) }.orEmpty()

    private fun slotTitle(type: BeliefType) = when (type) {
        BeliefType.Pantheon -> "Your pantheon"
        BeliefType.Founder -> "What it gives you"
        BeliefType.Follower -> "What it gives its cities"
        BeliefType.Enhancer -> "For spreading it"
        else -> "Choose any belief!"
    }

    private fun moveTo(slot: Int) {
        active = slot
        rebuild()
    }

    private fun advanceIfNeeded() {
        val next = slots.indices.firstOrNull { slots[it].belief() == null } ?: return
        if (active < 0 || slots[active].belief() != null) active = next
    }

    private fun rebuild() {
        val position = if (active == previousTray) scroll?.scrollX ?: 0f else 0f
        previousTray = active
        val pieces = if (active < 0) signs.map { sign ->
            val reason = if (sign in civ.gameInfo.religions) "This religion has already been founded" else null
            TrayPiece(sign.tr(hideIcons = true), religionSign(sign, 146f, reason != null),
                emptyList(), sign == currentSign(), reason, "religion-sign-$sign") {
                setSign(sign.takeUnless { it == currentSign() })
                if (currentSign() != null) advanceIfNeeded()
                rebuild()
            }
        } else slots.getOrNull(active)?.let { slot ->
            listBeliefs(slot.type).map { belief ->
                val pickedSlot = active
                val reason = unavailable(pickedSlot, belief)
                TrayPiece(belief.name.tr(hideIcons = true), beliefPortrait(belief, 104f, reason != null),
                    beliefWords(belief), belief == slot.belief(), reason, "religion-belief-${belief.name}",
                    details = { screen.openCivilopedia(belief.makeLink()) }) {
                    chooseBelief(pickedSlot, belief.takeUnless { it == slot.belief() })
                    advanceIfNeeded()
                    rebuild()
                }
            }
        }.orEmpty()
        scroll = tray(pieces, 466f, if (active < 0) 146f else 104f, if (active < 0) 246f else 276f)
        desk.contents.clearChildren()
        val heading = Heading(currentTitle()).apply {
            clearChildren()
            val title = HudStyle.label(currentTitle().tr().uppercase(), 14.5f, HudStyle.woodText, medium = true, translate = false)
            title.setAlignment(Align.center)
            add(title).grow()
        }
        desk.contents.add(heading).growX().height(p(26f)).row()
        desk.contents.add(scroll).grow().minSize(0f).row()
        desk.contents.add(altar()).growX().height(p(244f)).pad(p(10f), p(14f), p(9f), p(14f))
        validate()
        scroll?.apply {
            validate()
            scrollX = position
            updateVisualScroll()
        }
    }

    private fun altar(): Table = Board(Align.topLeft, Align.bottomLeft).apply {
        pad(0f, p(18f), p(16f), p(18f))
        val sign = currentSign()
        val title = currentName()?.takeIf { it.isNotBlank() } ?: sign
        val fixed = knownBeliefs.map { belief ->
            spot(slotTitle(belief.type), belief, false, null)
        }
        val editable = slots.mapIndexed { index, slot ->
            spot(slotTitle(slot.type), slot.belief(), active == index) { moveTo(index) }.apply {
                name = "religion-belief-slot-$index"
            }
        }
        val beliefSpots = Table().apply {
            left()
            for (spot in fixed + editable) add(spot).width(p(220f)).height(p(220f)).top()
        }

        add(Table().apply {
            val signHolder = Stack().apply {
                add(religionHollow(active < 0))
                if (sign != null) add(Table().apply { add(religionSign(sign, 146f)).size(p(146f)) })
                if (hasSignPicker) onActivation { moveTo(-1) }
                name = "religion-sign-slot"
            }
            add(signHolder).size(p(158f)).padTop(p(34f)).top()
            val namePlate = Table().apply {
                add(HudStyle.label("Its name".tr().uppercase(), 14.5f, HudStyle.woodText,
                    medium = true, translate = false)).padBottom(p(10f)).row()
                add(Nameplate(title.orEmpty())).width(p(218f)).height(p(48f)).row()
                if (hasSignPicker && sign != null) {
                    add(Key("Another name", KeyTone.Dark) { rename(::rebuild) }.apply { name = "religion-rename" })
                        .width(p(218f)).height(p(34f)).padTop(p(12f)).row()
                }
            }
            add(namePlate).padLeft(p(20f)).padTop(p(46f)).top().width(p(218f))
        }).top().width(p(408f)).padRight(p(12f))

        add(Across(beliefSpots)).grow().minSize(0f).top()

        val reason = when {
            !GUI.isMyTurn() -> GUI.notYourTurn
            sign == null -> "Choose its sign first"
            slots.any { it.belief() == null } -> "Choose all beliefs first"
            else -> null
        }
        val buttonText = when {
            !hasSignPicker -> "Enhance [${title.orEmpty()}]"
            title == null -> "Found the religion"
            else -> "Found [$title]"
        }
        val action = Key(buttonText, KeyTone.Blue, large = true, reason = reason, action = confirm).apply {
            name = "religion-found-confirm"
            label.setEllipsis(true)
        }
        add(action).width(p(226f)).height(p(48f)).bottom().right().padLeft(p(12f)).padBottom(p(4f))
    }

    private fun spot(title: String, belief: Belief?, activeSlot: Boolean, action: (() -> Unit)?): Table = Table().apply {
        top()
        add(HudStyle.label(title.tr().uppercase(), 14f, HudStyle.woodText, medium = true, translate = false))
            .padTop(p(14f)).padBottom(p(8f)).row()
        val hollow = Stack().apply {
            add(religionHollow(activeSlot))
            if (belief != null) add(Table().apply {
                add(beliefPortrait(belief, 88f)).size(p(88f))
            })
        }
        add(hollow).size(p(98f)).row()
        if (belief != null) {
            val label = HudStyle.label(belief.name, 17f, HudStyle.woodText, medium = true).apply {
                setEllipsis(true)
                setAlignment(Align.center)
            }
            add(label).width(p(208f)).padTop(p(6f)).row()
            val lines = beliefWords(belief)
            add(wordsLine(lines.firstOrNull().orEmpty(), 14.5f, HudStyle.woodQuiet, Align.center, iconSize = 15f, maxWidth = p(204f)))
                .width(p(208f)).padTop(p(3f))
            hover(this, lines.joinToString("\n"))
            onRightClick { screen.openCivilopedia(belief.makeLink()) }
        }
        if (action != null) onActivation(action)
    }
}
