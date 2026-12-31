package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.GUI
import com.unciv.UncivGame
import com.unciv.logic.civilization.Civilization
import com.unciv.models.UncivSound
import com.unciv.models.ruleset.Policy
import com.unciv.models.ruleset.Policy.PolicyBranchType
import com.unciv.models.ruleset.PolicyBranch
import com.unciv.models.ruleset.unique.GameContext
import com.unciv.models.ruleset.unique.UniqueType
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.audio.SoundPlayer
import com.unciv.ui.components.InputDisabling
import com.unciv.ui.components.extensions.toStringSigned
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.onClick
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.pickerscreens.PolicyPickerScreen
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarResources
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarStats
import com.unciv.utils.Concurrency
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Prototype desktop Policies desk for [PolicyPickerScreen], matching prototype/screens/policies.js
 * and prototype/pictures/policies.jpg, policies-ready.jpg & policies-later.jpg.
 */
internal class PoliciesDesk(
    private val pickerScreen: PolicyPickerScreen,
    private val civ: Civilization,
    private val canChangeState: Boolean,
    initialSelect: String? = null,
) : Table() {
    private companion object {
        const val DESK_W = 1552f
        const val DESK_H = 766f
        const val LARGE_H = 548f
        const val LARGE_GAP = 14f
        const val QUIET_Y = 574f
        const val QUIET_H = 84f
        const val BAR_Y = 670f
        const val BAR_H = 84f
        const val BAR_LEFT = 236f

        val WIRE_DIM = Color.valueOf("#85744f")
        val WIRE_LIT = Color.valueOf("#c9b283")
        val LATER_NAME = Color.valueOf("#a3a9b3")
        val QUIET_STATE = Color.valueOf("#a9a6b6")
        val SHUT_NAME = Color.valueOf("#c3c3cc")
        val FINISHER_TEXT = Color.valueOf("#cfd3d8")
        val CAPS_COLOR = Color.valueOf("#e6d3ad")
        val KNOWN_RIM_OUTER = Color.valueOf("#b8ab8e")
        val KNOWN_RIM_INNER = Color.valueOf("#f7eedb")
        val NOW_RIM_OUTER = Color.valueOf("#6937a8")
        val NOW_RIM_INNER = Color.valueOf("#b684ed")
        val QUIET_MEDALLION_RIM = Color.valueOf("#8c7d5e")
    }

    private enum class PolicyState { Known, Now, Open, Later }

    private val ruleset = civ.gameInfo.ruleset
    private val policies get() = civ.policies
    private val allBranches = ruleset.policyBranches.values.toList()

    var chosenPolicyName: String? = null
        private set
    private var openQuietBranch: PolicyBranch? = null
    private var hoveredPolicy: Policy? = null

    private val canvas = Group().apply { isTransform = false }
    private val topStrip: TopStrip?
    private val sideAmount: Amount

    private fun p(points: Float) = HudStyle.points(points)

    init {
        setFillParent(true)
        val world = UncivGame.Current.worldScreen
        topStrip = world?.let {
            TopStrip(it, WorldScreenTopBarStats(it.topBar), WorldScreenTopBarResources(it.topBar)).apply {
                update(civ)
            }
        }
        sideAmount = Amount(YieldIcon.Culture, culturePerTurnLabel(), size = 22f)

        val screen = Screen("Policies", Material.VioletLeather, side = sideAmount, strip = topStrip, onClose = ::closeScreen)
        screen.contents.pad(0f)
        screen.contents.add(canvas).grow()
        add(screen).grow()

        if (initialSelect != null) {
            val (large, quiet) = splitBranches()
            val quietMatch = quiet.firstOrNull { it.name == initialSelect }
            if (quietMatch != null) {
                openQuietBranch = quietMatch
            } else if (ruleset.policies.containsKey(initialSelect)) {
                chosenPolicyName = initialSelect
            } else if (large.any { it.name == initialSelect }) {
                chosenPolicyName = initialSelect
            }
        }

        setupShortcuts()
    }

    override fun layout() {
        super.layout()
        if (canvas.width > 1f && canvas.height > 1f && canvas.children.isEmpty) {
            rebuild()
        }
    }

    private fun setupShortcuts() {
        pickerScreen.globalShortcuts.add(KeyCharAndCode.BACK) { handleEscape() }
        pickerScreen.globalShortcuts.add(KeyCharAndCode.ESC) { handleEscape() }
        pickerScreen.globalShortcuts.add(KeyboardBinding.Civilopedia) {
            val policy = chosenPolicyName?.let { ruleset.policies[it] } ?: hoveredPolicy
            if (policy != null) pickerScreen.openCivilopedia(policy.makeLink())
        }
    }

    private fun handleEscape() {
        if (openQuietBranch != null || chosenPolicyName != null) {
            openQuietBranch = null
            chosenPolicyName = null
            rebuild()
            return
        }
        closeScreen()
    }

    private fun closeScreen() {
        pickerScreen.game.popScreen()
    }

    private fun culturePerTurn(): Int = civ.stats.statsForNextTurn.culture.roundToInt()

    private fun culturePerTurnLabel(): String =
        "[amount] each turn".fillPlaceholders(culturePerTurn().toStringSigned()).tr()

    private fun membersOf(branch: PolicyBranch): List<Policy> =
        branch.policies.filter { it.policyBranchType == PolicyBranchType.Member }

    private fun finisherOf(branch: PolicyBranch): Policy? =
        branch.policies.lastOrNull { it.policyBranchType == PolicyBranchType.BranchComplete }

    private fun adoptedCount(branch: PolicyBranch): Int =
        membersOf(branch).count { policies.isAdopted(it.name) }

    private fun isComplete(branch: PolicyBranch): Boolean {
        val members = membersOf(branch)
        return members.isNotEmpty() && adoptedCount(branch) == members.size
    }

    /** Returns a player-facing shut reason if the branch cannot be entered yet or is mutually excluded, else null. */
    private fun shutReason(branch: PolicyBranch): String? {
        if (policies.isAdopted(branch.name)) return null
        val branchEra = ruleset.eras[branch.era]
        if (branchEra != null && branchEra.eraNumber > civ.getEraNumber()) {
            return "From the [era]".fillPlaceholders(branch.era.tr(hideIcons = true)).tr()
        }
        for (unique in branch.getMatchingUniques(UniqueType.OnlyAvailable, GameContext.IgnoreConditionals)) {
            if (!unique.conditionalsApply(civ.state)) {
                val beforePolicy = unique.modifiers.firstOrNull { it.type == UniqueType.ConditionalBeforePolicyOrBelief }
                if (beforePolicy != null) {
                    return "Closed by [policy]".fillPlaceholders(displayName(beforePolicy.params[0])).tr()
                }
                return unique.getDisplayText().tr(hideIcons = true)
            }
        }
        if (branch.hasUnique(UniqueType.Unavailable, civ.state)) {
            val unavail = branch.getMatchingUniques(UniqueType.Unavailable, civ.state).firstOrNull()
            val afterPolicy = unavail?.modifiers?.firstOrNull { it.type == UniqueType.ConditionalAfterPolicyOrBelief }
            if (afterPolicy != null) {
                return "Closed by [policy]".fillPlaceholders(displayName(afterPolicy.params[0])).tr()
            }
            return "Unavailable".tr()
        }
        return null
    }

    private fun quietStateText(branch: PolicyBranch): String {
        val branchEra = ruleset.eras[branch.era]
        if (!policies.isAdopted(branch.name) && branchEra != null && branchEra.eraNumber > civ.getEraNumber()) {
            return branch.era.tr(hideIcons = true)
        }
        shutReason(branch)?.let { return it }
        val members = membersOf(branch)
        val count = adoptedCount(branch)
        if (members.isNotEmpty() && count == members.size) return "Complete".tr()
        if (policies.isAdopted(branch.name)) return "[have] of [total]".fillPlaceholders(count.toString(), members.size.toString()).tr()
        return "Not opened yet".tr()
    }

    private fun turnsUntilPolicy(): Int {
        if (policies.freePolicies > 0) return 0
        val missing = policies.getCultureNeededForNextPolicy() - policies.storedCulture
        if (missing <= 0) return 0
        val rate = culturePerTurn()
        return if (rate <= 0) -1 else ceil(missing.toDouble() / rate.toDouble()).toInt()
    }

    private fun whyCannotAdopt(policy: Policy, checkCulture: Boolean = true): String? {
        if (policies.isAdopted(policy.name)) return "You have it".tr()
        if (policy.policyBranchType == PolicyBranchType.BranchComplete) {
            return "Adopted once all policies of this branch are".tr()
        }
        val branch = policy.branch
        shutReason(branch)?.let { return it }
        val missing = policy.requires.orEmpty().firstOrNull { !policies.isAdopted(it) }
        if (missing != null) return "Adopt [$missing] first".fillPlaceholders(displayName(missing)).tr()
        if (!policies.isAdoptable(policy)) {
            return policies.getAdoptionProblem(policy)?.tr(hideIcons = true) ?: "Not available".tr()
        }
        if (checkCulture) {
            if (!canChangeState) return (GUI.getChangeStateProblem() ?: GUI.notYourTurn).tr(hideIcons = true)
            if (civ.isDefeated() || !civ.isCurrentPlayer()) return GUI.notYourTurn.tr(hideIcons = true)
            if (!policies.canAdoptPolicy()) {
                val turns = turnsUntilPolicy()
                return when {
                    turns == 1 -> "1 more turn".tr()
                    turns > 1 -> "[turns] more turns".fillPlaceholders(turns.toString()).tr()
                    else -> "Not enough culture".tr()
                }
            }
        }
        return null
    }

    private fun stateOf(policy: Policy): PolicyState = when {
        policies.isAdopted(policy.name) -> PolicyState.Known
        whyCannotAdopt(policy, checkCulture = false) != null -> PolicyState.Later
        whyCannotAdopt(policy, checkCulture = true) != null -> PolicyState.Open
        else -> PolicyState.Now
    }

    private fun splitBranches(): Pair<List<PolicyBranch>, List<PolicyBranch>> {
        val going = allBranches.filter { shutReason(it) == null && !isComplete(it) }
        val begun = going.filter { policies.isAdopted(it.name) }
        val unbegun = going.filter { !policies.isAdopted(it.name) }
        val chosen = (begun + unbegun).take(5).toSet()
        val large = if (chosen.isNotEmpty()) allBranches.filter { it in chosen } else allBranches.take(5)
        val quiet = allBranches.filter { it !in large }
        return large to quiet
    }

    private fun displayName(name: String): String {
        val fixed = if (name == "Philantropy") "Philanthropy" else name
        return fixed.tr(hideIcons = true)
    }

    private fun policyEffectLines(policy: Policy, omitLeaderTitle: Boolean = false): List<String> {
        val raw = policy.uniqueObjects.filterNot {
            it.isHiddenToUsers() ||
                it.type == UniqueType.OnlyAvailable ||
                it.type == UniqueType.Unavailable ||
                it.type == UniqueType.OneTimeGlobalAlert
        }.map { it.getDisplayText() }
        return tidyEffects(raw, civ.nation.leaderName.tr(hideIcons = true))
            .filterNot { omitLeaderTitle && (it.startsWith("Get the leader title", true) || it.startsWith("You are called", true)) }
    }

    fun rebuild() {
        canvas.clearChildren()
        topStrip?.update(civ)
        sideAmount.label.setText(culturePerTurnLabel())

        val availW = if (canvas.width > 1f) canvas.width / p(1f) else DESK_W
        val availH = if (canvas.height > 1f) canvas.height / p(1f) else DESK_H

        val (large, quiet) = splitBranches()
        val innerW = availW - 28f
        val barH = BAR_H
        val quietH = if (quiet.isEmpty()) 0f else QUIET_H
        val topPad = 14f
        val bottomPad = 12f
        val largeH = if (availH >= DESK_H - 2f) LARGE_H else (availH - topPad - bottomPad - barH - quietH - 24f).coerceIn(360f, LARGE_H)
        val quietTopPts = topPad + largeH + 12f
        val barTopPts = availH - bottomPad - barH

        fun yFromTop(topPts: Float, heightPts: Float) = p(availH - topPts - heightPts)

        // 1. Large branches
        val n = max(1, large.size)
        val branchW = min(499f, (innerW - (n - 1) * LARGE_GAP) / n)
        val startLeft = (availW - large.size * branchW - (large.size - 1) * LARGE_GAP) / 2f
        for ((i, branch) in large.withIndex()) {
            val bx = startLeft + i * (branchW + LARGE_GAP)
            val widget = buildBranchWidget(branch, branchW, largeH)
            widget.setPosition(p(bx), yFromTop(topPad, largeH))
            canvas.addActor(widget)
        }

        // 2. Quiet row (completed / shut / overflow branches)
        var quietStart = 14f
        var quietStep = 220f
        if (quiet.isNotEmpty()) {
            quietStep = min(260f, innerW / quiet.size)
            quietStart = (availW - quiet.size * quietStep) / 2f
            for ((i, branch) in quiet.withIndex()) {
                val qx = quietStart + i * quietStep
                val isOpen = openQuietBranch?.name == branch.name
                val item = buildQuietItem(branch, quietStep, isOpen) {
                    openQuietBranch = if (isOpen) null else branch
                    chosenPolicyName = null
                    rebuild()
                }
                item.setPosition(p(qx), yFromTop(quietTopPts, QUIET_H))
                canvas.addActor(item)
            }
        }

        // 3. Floating walnut overlay for an opened quiet branch
        val opened = openQuietBranch
        if (opened != null && quiet.any { it.name == opened.name }) {
            val seenIndex = quiet.indexOfFirst { it.name == opened.name }
            val scrim = Image(ImageGetter.getWhiteDotDrawable()).apply {
                color = Color(0.016f, 0.02f, 0.04f, 0.6f)
                setBounds(0f, yFromTop(quietTopPts - 4f, quietTopPts - 4f), p(availW), p(quietTopPts - 4f))
                onClick {
                    openQuietBranch = null
                    chosenPolicyName = null
                    rebuild()
                }
            }
            canvas.addActor(scrim)

            val overlayW = 517f
            val overlayH = min(568f, quietTopPts - 6f)
            val desiredX = quietStart + (seenIndex + 0.5f) * quietStep - overlayW / 2f
            val clampedX = desiredX.coerceIn(14f, max(14f, availW - 14f - overlayW))
            val board = Board().apply {
                name = "policy-overlay-${opened.name}"
                pad(0f)
                setBounds(p(clampedX), yFromTop(2f, overlayH), p(overlayW), p(overlayH))
                val innerBranch = buildBranchWidget(opened, overlayW - 18f, overlayH - 18f)
                innerBranch.setPosition(p(9f), p(9f))
                addActor(innerBranch)
            }
            canvas.addActor(board)
        }

        // 4. Bottom walnut ChoiceBar
        val choiceBar = buildChoiceBar(innerW, barH)
        choiceBar.setBounds(p(14f), yFromTop(barTopPts, barH), p(innerW), p(barH))
        canvas.addActor(choiceBar)
    }

    private fun buildBranchWidget(branch: PolicyBranch, wPts: Float, hPts: Float): Well {
        val opened = policies.isAdopted(branch.name)
        val well = Well(if (opened) Material.VioletEnamel else Material.VioletLeather, plain = true).apply {
            pad(0f)
            setSize(p(wPts), p(hPts))
            name = "policy-branch-${branch.name}"
        }
        val group = Group().apply {
            isTransform = false
            setSize(p(wPts), p(hPts))
        }
        well.addActor(group)

        val members = membersOf(branch)
        val wide = wPts > 400f
        val maxRow = max(2, members.maxOfOrNull { it.row } ?: 2)
        val threeOrMore = maxRow >= 3
        val maxCol = max(5, members.maxOfOrNull { it.column } ?: 5)
        val circleSize = if (wide) (if (threeOrMore) 70f else 78f) else 62f
        val dx = min(88f, (wPts - 12f) / (maxCol + 1f))
        val beamPts = if (wide) 112f else 98f
        val scaleY = hPts / LARGE_H

        fun colX(c: Int) = wPts / 2f + (c - (maxCol + 1f) / 2f) * dx
        fun rowTopY(r: Int): Float {
            val base = when {
                maxRow > 3 -> beamPts + 48f + (r - 1) * ((hPts - beamPts - (if (wide) 128f else 72f)) / (maxRow - 1))
                wide && threeOrMore -> 160f + (r - 1) * 123f
                wide -> 182f + (r - 1) * 158f
                threeOrMore -> 162f + (r - 1) * 132f
                else -> 172f + (r - 1) * 170f
            }
            return base * scaleY
        }

        // Clickable header band
        val headerSize = if (wide) 84f else 70f
        val headerBand = Table().apply {
            touchable = Touchable.enabled
            setBounds(0f, p(hPts - beamPts), p(wPts), p(beamPts))
            onClick { selectPolicy(branch) }
        }
        hover(headerBand, if (chosenPolicyName == branch.name) null else buildPolicyTooltip(branch, showFinisher = !wide))
        group.addActor(headerBand)

        val headerWords = Table().apply {
            left()
            touchable = Touchable.disabled
            setBounds(p(headerSize + 34f), p(hPts - beamPts + 4f), p(wPts - headerSize - 44f), p(beamPts - 4f))
            val branchChosen = chosenPolicyName == branch.name
            add(namedActor(displayName(branch.name), if (wide) 25f else 21f, HudStyle.woodText, branchChosen, medium = true))
                .left().padBottom(p(3f)).row()
            val status = shutReason(branch) ?: when {
                isComplete(branch) -> "Complete".tr()
                opened -> "[have] of [total]".fillPlaceholders(adoptedCount(branch).toString(), members.size.toString()).tr()
                else -> "Not opened yet".tr()
            }
            val statusColor = if (opened && shutReason(branch) == null) HudStyle.culture else HudStyle.quiet
            add(HudStyle.label(status, 16f, statusColor, translate = false).apply { setEllipsis(true) })
                .left().minWidth(0f)
        }
        group.addActor(headerWords)

        // Brass beam + prerequisite wires
        val wires = BrassWires().apply { setSize(p(wPts), p(hPts)) }
        val beamY = p(hPts - beamPts)
        wires.addStraight(p(18f), beamY, p(wPts - 18f), beamY, p(2.4f), if (opened) WIRE_LIT else WIRE_DIM, priority = if (opened) 1 else 0)

        val memberByName = members.associateBy { it.name }
        for (pol in members) {
            val px = p(colX(pol.column))
            val cyTop = rowTopY(pol.row)
            val topY = p(hPts - (cyTop - circleSize / 2f - 4f))
            val memberPrereqs = pol.requires.orEmpty().filter { it != branch.name && memberByName.containsKey(it) }
            if (memberPrereqs.isEmpty()) {
                wires.addStraight(px, beamY, px, topY, p(2.4f), if (opened) WIRE_LIT else WIRE_DIM, priority = if (opened) 1 else 0)
            } else {
                for (reqName in memberPrereqs) {
                    val req = memberByName[reqName] ?: continue
                    val ax = p(colX(req.column))
                    val reqTop = rowTopY(req.row)
                    val reqLabelLines = if (!wide && displayName(req.name).contains(' ')) 2 else 1
                    val footTop = reqTop + circleSize / 2f + 16f + 18.5f * reqLabelLines
                    val footY = p(hPts - footTop)
                    val midY = topY + p(13f)
                    val lit = policies.isAdopted(req.name)
                    wires.addVerticalElbow(
                        ax, footY, px, topY,
                        midY = midY, maxRadius = p(7f), width = p(2.4f),
                        color = if (lit) WIRE_LIT else WIRE_DIM,
                        priority = if (lit) 1 else 0,
                    )
                }
            }
        }
        wires.finishSorting()
        group.addActor(wires)

        // Branch header portrait
        val headerCircle = PolicyButton(branch, stateOf(branch), headerSize, showFinisher = !wide)
        headerCircle.setPosition(p(16f), p(hPts - beamPts / 2f - headerSize / 2f))
        group.addActor(headerCircle)

        // Member policy portraits + names
        val labelWidthPts = dx * 2f - 4f
        for (pol in members) {
            val state = stateOf(pol)
            val isChosen = chosenPolicyName == pol.name
            val cxPts = colX(pol.column)
            val cyTopPts = rowTopY(pol.row)

            val button = PolicyButton(pol, state, circleSize, showFinisher = false)
            button.setPosition(p(cxPts - circleSize / 2f), p(hPts - cyTopPts - circleSize / 2f))
            group.addActor(button)

            val rawName = displayName(pol.name)
            val formattedName = if (!wide) rawName.replaceFirst(' ', '\n') else rawName
            val nameColor = if (!isChosen && state == PolicyState.Later) LATER_NAME else HudStyle.text
            val singleWord = !formattedName.contains(' ') && !formattedName.contains('\n')
            val maxSafeHalf = min(cxPts - 4f, wPts - cxPts - 4f)
            val effectiveLabelWidth = min(labelWidthPts, maxSafeHalf * 2f).coerceAtLeast(64f)
            val baseFontSize = if (wide) 16.5f else 14.5f
            val labelHolder = Table().apply {
                touchable = Touchable.enabled
                top()
                val actor = namedActor(
                    formattedName, baseFontSize, nameColor, isChosen,
                    center = true, maxWidthPts = if (singleWord) 0f else effectiveLabelWidth,
                    fitWidthPts = if (singleWord) effectiveLabelWidth else 0f,
                )
                val cell = add(actor).top().center()
                if (!isChosen && !singleWord) cell.width(p(effectiveLabelWidth))
                setBounds(
                    p(cxPts - effectiveLabelWidth / 2f),
                    p(hPts - (cyTopPts + circleSize / 2f + 10f) - 46f),
                    p(effectiveLabelWidth),
                    p(46f),
                )
                onClick { selectPolicy(pol) }
            }
            group.addActor(labelHolder)
        }

        // Bottom finisher summary on wide branches — anchored to identical baseline across columns
        val finisher = finisherOf(branch)
        if (wide && finisher != null) {
            val finisherEffects = policyEffectLines(finisher, omitLeaderTitle = true)
            if (finisherEffects.isNotEmpty()) {
                val allBox = Table().apply {
                    touchable = Touchable.disabled
                    top()
                    add(HudStyle.label("With all five".tr().uppercase(), 14f, CAPS_COLOR, medium = true, translate = false))
                        .center().padBottom(p(4f)).row()
                    val summary = finisherEffects.joinToString(" · ")
                    add(wordsLine(summary, 14.5f, FINISHER_TEXT, Align.center, iconSize = 15f))
                        .growX().minWidth(0f).center()
                    setBounds(p(22f), p(8f), p(wPts - 44f), p(64f))
                }
                group.addActor(allBox)
            }
        }

        return well
    }

    private fun buildQuietItem(branch: PolicyBranch, widthPts: Float, isOpen: Boolean, onClickAction: () -> Unit): Table {
        val shut = shutReason(branch) != null
        val state = if (shut) PolicyState.Later else stateOf(branch)
        return Table().apply {
            name = "policy-quiet-${branch.name}"
            touchable = Touchable.enabled
            left()
            setSize(p(widthPts), p(QUIET_H))

            val circle = policyPortrait(branch, state, 62f, medallion = true)
            add(circle).size(p(62f)).padLeft(p(4f)).padRight(p(11f))

            val textCol = Table().apply {
                left()
                val titleColor = if (shut) SHUT_NAME else HudStyle.text
                add(namedActor(displayName(branch.name), 17.5f, titleColor, isOpen, medium = true)).left().row()
                add(HudStyle.label(quietStateText(branch), 14.5f, QUIET_STATE, translate = false).apply {
                    setEllipsis(true)
                }).left().growX().minWidth(0f).padTop(p(3f))
            }
            add(textCol).growX().minWidth(0f).left().padRight(p(10f))

            onClick { onClickAction() }
        }
    }

    private fun buildChoiceBar(widthPts: Float, heightPts: Float): ChoiceBar {
        val numFmt = NumberFormat.getIntegerInstance(Locale.US)
        val stored = policies.storedCulture
        val needed = policies.getCultureNeededForNextPolicy()
        val turns = turnsUntilPolicy()

        val leftWidget = Table().apply {
            left()
            val progressText = if (policies.freePolicies > 0) {
                "Free policy".tr()
            } else {
                "[have] of [need]".fillPlaceholders(numFmt.format(stored), numFmt.format(needed)).tr()
            }
            val amt = Amount(YieldIcon.Culture, progressText, size = 24f, plain = true).apply {
                label.setFontScale(HudStyle.textSize(18f) / com.unciv.ui.components.fonts.Fonts.ORIGINAL_FONT_SIZE)
            }
            add(amt).left().padLeft(p(6f)).padBottom(p(8f)).row()
            val progress = if (policies.freePolicies > 0) 1f else if (needed > 0) (stored.toFloat() / needed.toFloat()).coerceIn(0f, 1f) else 1f
            add(Bar(progress, Ring.Tone.Violet)).width(p(186f)).height(p(10f)).left().padLeft(p(6f))
        }

        val chosen = chosenPolicyName?.let { ruleset.policies[it] }
        val emptyMsg = when {
            policies.allPoliciesAdopted(checkEra = false) -> "All policies adopted".tr()
            policies.freePolicies > 0 -> "Choose a free policy".tr()
            policies.canAdoptPolicy() -> "Choose a policy".tr()
            turns == 1 -> "The next policy in 1 turn".tr()
            turns > 1 -> "The next policy in [turns] turns".fillPlaceholders(turns.toString()).tr()
            else -> "Not enough culture".tr()
        }
        val why = when {
            chosen != null -> whyCannotAdopt(chosen, checkCulture = true)
            !canChangeState -> (GUI.getChangeStateProblem() ?: GUI.notYourTurn).tr(hideIcons = true)
            policies.freePolicies > 0 || policies.canAdoptPolicy() -> "Choose a policy first".tr()
            else -> emptyMsg
        }
        val picture = chosen?.let { policyPortrait(it, PolicyState.Open, 66f) }
        val details = chosen?.let { policyEffectLines(it) }.orEmpty()

        return ChoiceBar(
            empty = emptyMsg,
            button = "Adopt",
            why = why,
            title = chosen?.let { displayName(it.name) },
            details = details,
            picture = picture,
            tone = KeyTone.Violet,
            left = leftWidget,
            leftWidth = BAR_LEFT - 18f,
            buttonName = "policy-adopt",
        ) {
            if (chosen != null) adoptChosen(chosen)
        }
    }

    private fun selectPolicy(policy: Policy) {
        hoveredPolicy = policy
        chosenPolicyName = if (chosenPolicyName == policy.name) null else policy.name
        SoundPlayer.play(UncivSound.Click)
        rebuild()
    }

    private fun adoptChosen(policy: Policy) {
        if (whyCannotAdopt(policy, checkCulture = true) != null) return
        SoundPlayer.play(UncivSound.Policy)
        Concurrency.run {
            InputDisabling.withInputDisabled {
                policies.adopt(policy)
            }
            Concurrency.runOnGLThread {
                UncivGame.Current.worldScreen?.shouldUpdate = true
                if (pickerScreen.game.screen !== pickerScreen) {
                    // Adopting opened another screen (e.g., Great Person picker or Victory)
                    return@runOnGLThread
                }
                chosenPolicyName = null
                val (large, _) = splitBranches()
                if (openQuietBranch != null && large.any { it.name == openQuietBranch?.name }) {
                    openQuietBranch = null
                }
                rebuild()
            }
        }
    }

    private fun namedActor(
        text: String,
        size: Float,
        color: Color,
        chosen: Boolean,
        medium: Boolean = false,
        center: Boolean = false,
        maxWidthPts: Float = 0f,
        fitWidthPts: Float = 0f,
    ): Actor {
        val labelColor = if (chosen) HudStyle.boneText else color
        val label = HudStyle.label(text, size, labelColor, medium = medium || chosen, translate = false).apply {
            setAlignment(if (center) Align.center else Align.left)
        }
        if (fitWidthPts > 0f && label.prefWidth > p(fitWidthPts)) {
            val ratio = (p(fitWidthPts) / label.prefWidth).coerceAtLeast(0.76f)
            label.setFontScale(label.fontScaleX * ratio, label.fontScaleY * ratio)
        }
        val maxW = if (maxWidthPts > 0f) p(maxWidthPts) else 0f
        if (!chosen) {
            if (maxW > 0f) {
                label.wrap = true
                label.width = maxW
            }
            return label
        }
        val naturalW = label.prefWidth
        val needsWrap = maxW > 0f && naturalW > maxW - p(16f)
        if (needsWrap) label.wrap = true
        return Table().apply {
            background = keyFace(KeyTone.Bone)
            pad(p(2f), p(8f), p(2f), p(8f))
            val cell = add(label)
            if (needsWrap) cell.width(maxW - p(16f))
        }
    }

    private fun policyPortrait(policy: Policy, state: PolicyState, sizePts: Float, medallion: Boolean = false): Group {
        val side = p(sizePts)
        val holder = Group().apply {
            isTransform = false
            touchable = Touchable.disabled
            setSize(side, side)
        }
        if (state == PolicyState.Known || state == PolicyState.Now) {
            val haloExpand = p(if (state == PolicyState.Known) 4f else 3.5f)
            val haloSize = side + haloExpand * 2f
            val circle = ImageGetter.getCircleDrawable()
            // Dark grounding shadow behind luminous rim
            holder.addActor(Image(circle).apply {
                color = Color(0f, 0f, 0f, 0.55f)
                setBounds(-haloExpand - p(1f), -haloExpand - p(2f), haloSize + p(2f), haloSize + p(2f))
            })
            // Metallic pale ivory or restrained violet enamel rim
            holder.addActor(Image(circle).apply {
                color = if (state == PolicyState.Known) KNOWN_RIM_OUTER else NOW_RIM_OUTER
                setBounds(-haloExpand, -haloExpand, haloSize, haloSize)
            })
            holder.addActor(Image(circle).apply {
                color = if (state == PolicyState.Known) KNOWN_RIM_INNER else NOW_RIM_INNER
                val inset = p(1.5f)
                setBounds(-haloExpand + inset, -haloExpand + inset, haloSize - inset * 2f, haloSize - inset * 2f)
            })
        } else if (medallion) {
            // Crisp dark brass medallion frame for bottom quiet-row icons so dark reliefs stay distinct
            val rimExpand = p(2.5f)
            val rimSize = side + rimExpand * 2f
            val circle = ImageGetter.getCircleDrawable()
            holder.addActor(Image(circle).apply {
                color = Color(0f, 0f, 0f, 0.65f)
                setBounds(-rimExpand - p(1f), -rimExpand - p(2f), rimSize + p(2f), rimSize + p(2f))
            })
            holder.addActor(Image(circle).apply {
                color = QUIET_MEDALLION_RIM
                setBounds(-rimExpand, -rimExpand, rimSize, rimSize)
            })
        }

        val picture = Thing.painting(Thing.Kind.Policy, policy.name)
        val fallbackPath = if (policy is PolicyBranch) Thing.Kind.Branch.icon(policy.name) else Thing.Kind.Policy.icon(policy.name)
        val fallback = when {
            ImageGetter.imageExists(fallbackPath) -> ImageGetter.getDrawable(fallbackPath)
            ImageGetter.imageExists(Thing.Kind.Policy.icon(policy.name)) -> ImageGetter.getDrawable(Thing.Kind.Policy.icon(policy.name))
            else -> InterfaceArt.icon("relief/other/Question")
        }
        holder.addActor(Round(picture, fallback, sizePts, off = state == PolicyState.Later))
        return holder
    }

    private fun buildPolicyTooltip(policy: Policy, showFinisher: Boolean): String {
        val out = StringBuilder()
        out.append(displayName(policy.name))
        whyCannotAdopt(policy, checkCulture = true)?.let {
            out.append('\n').append(it)
        }
        val lines = policyEffectLines(policy)
        if (lines.isNotEmpty()) {
            out.append('\n')
            for (line in lines) out.append("\n• ").append(line)
        }
        if (showFinisher && policy is PolicyBranch) {
            val finisher = finisherOf(policy)
            val finLines = finisher?.let { policyEffectLines(it, omitLeaderTitle = true) }.orEmpty()
            if (finLines.isNotEmpty()) {
                out.append("\n\n").append("With all five".tr().uppercase())
                for (line in finLines) out.append("\n• ").append(line)
            }
        }
        return out.toString()
    }

    /** Named PolicyButton for clarity and harness compatibility. */
    private inner class PolicyButton(
        val policy: Policy,
        state: PolicyState,
        sizePts: Float,
        showFinisher: Boolean,
    ) : Group() {
        init {
            isTransform = false
            touchable = Touchable.enabled
            val side = p(sizePts)
            setSize(side, side)
            name = "policy-${policy.name}"

            val portrait = policyPortrait(policy, state, sizePts)
            addActor(portrait)

            if (chosenPolicyName != policy.name) {
                hover(this, buildPolicyTooltip(policy, showFinisher))
            }

            addListener(object : InputListener() {
                override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                    if (pointer == -1) hoveredPolicy = policy
                }
            })

            onClick { selectPolicy(policy) }
        }
    }
}
