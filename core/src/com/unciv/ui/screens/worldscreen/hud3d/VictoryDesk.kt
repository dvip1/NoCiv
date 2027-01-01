package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.logic.civilization.Civilization
import com.unciv.models.ruleset.Milestone
import com.unciv.models.ruleset.MilestoneType
import com.unciv.models.ruleset.Victory
import com.unciv.models.translations.tr
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.victoryscreen.RankingType
import com.unciv.ui.screens.victoryscreen.VictoryScreen
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarResources
import com.unciv.ui.screens.worldscreen.topbar.WorldScreenTopBarStats

internal fun victoryStrip(world: WorldScreen, civ: Civilization) =
    TopStrip(world, WorldScreenTopBarStats(world.topBar), WorldScreenTopBarResources(world.topBar)).apply { update(civ) }

/** Progress uses the enabled ruleset victories. Other empires follow the existing rankings visibility rule. */
internal class VictoryDesk(
    private val world: WorldScreen,
    startOnLanes: Boolean,
    private val milestoneAction: (Milestone, String?) -> (() -> Unit)?,
    private val onDetails: () -> Unit,
    onClose: () -> Unit
) : Table() {
    private val civ = world.selectedGameView.civView.getCiv()
    private val info = world.gameInfo
    private val victories = civ.victoryManager.getVictoriesShownInVictoryScreen().sortedBy {
        val order = if (startOnLanes) listOf("Scientific", "Domination", "Cultural", "Diplomatic", "Time")
            else listOf("Scientific", "Cultural", "Domination", "Diplomatic", "Time")
        order.indexOf(it.name).takeUnless { index -> index < 0 } ?: order.size
    }
    private val empires = info.civilizations.filter {
        it.isMajorCiv && (it == civ || civ.isSpectator || civ.knows(it)) &&
            VictoryScreen.canViewCivStats(info, civ, it)
    }
    private val lanes = startOnLanes
    private val page = Table()
    private var selected = victories.firstOrNull { it.name == "Scientific" } ?: victories.firstOrNull()

    init {
        setFillParent(true)
        val description = Table().apply {
            add(HudStyle.label("One of these is enough", color = HudStyle.woodQuiet)).padRight(p(14f))
            add(Disc("more-blue", 32f, "OtherIcons/MenuIcon", "Victory details", action = onDetails)
                .apply { name = "victory-details" }).size(p(32f))
        }
        val desk = Screen("Victory", if (lanes) Material.Walnut else Material.BrownLeather,
            side = description, strip = victoryStrip(world, civ), onClose = onClose)
        desk.contents.add(page).minSize(0f).grow()
        add(desk).grow()
        rebuild()
    }

    private fun rebuild() {
        page.clearChildren()
        val victory = selected ?: run {
            page.add(HudStyle.label("No victory conditions are enabled for this empire.", 23f, HudStyle.woodText))
            return
        }
        if (lanes) buildLanes(victory) else buildWays(victory)
    }

    private fun buildWays(victory: Victory) {
        val ruler = Table()
        val width = (1520f / victories.size).coerceIn(235f, 306f)
        for (way in victories) {
            val choice = Table().apply {
                name = "victory-way-${way.name}"
                top()
                add(emblem(way, 136f, way == victory)).size(p(140f)).row()
                add(words(title(way), 23f)).growX().padTop(p(16f)).row()
                add(words(way.victoryScreenHeader.tr(hideIcons = true), 16.5f, quiet = true))
                    .width(p(width - 24f)).padTop(p(4f))
                touchable = Touchable.enabled
                onActivation { selected = way; rebuild() }
            }
            ruler.add(choice).width(p(width)).height(p(250f)).padTop(p(14f))
        }
        page.add(Across(ruler)).growX().height(p(298f)).row()
        divider(page)
        val track = Stack()
        track.add(Table().apply {
            add(Bar(0f)).width(p(1100f)).height(p(8f)).padBottom(p(120f))
        })
        track.add(Table().apply {
            val steps = stepsFor(victory, false)
            for (step in steps) add(stepMarker(step, 96f)).width(p((1420f / steps.size).coerceIn(174f, 330f))).top()
        })
        page.add(Across(track)).growX().growY().minHeight(p(200f)).padTop(p(25f)).row()
        divider(page)
        page.add(summary(victory)).growX().height(p(120f)).pad(0f, p(20f), 0f, p(20f))
    }

    private fun buildLanes(victory: Victory) {
        val list = Table().apply { top() }
        for (way in victories) {
            val open = way == victory
            val lane = if (open) Well(Material.BlueEnamel) else Table()
            lane.name = "victory-lane-${way.name}"
            lane.pad(p(10f), p(22f), p(10f), p(25f))
            val people = progress(way)
            val leader = people.firstOrNull()
            val caption = Table().apply {
                left().top()
                add(words(title(way), if (open) 34f else 21f, false, Align.left)).growX().row()
                if (open) add(words(way.victoryScreenHeader.tr(hideIcons = true), 18f, false, Align.left)).growX().row()
                if (leader != null) {
                    add(Table().apply {
                        add(Nation(leader.civ.nation, if (open) 34f else 47f)).size(p(if (open) 34f else 47f)).padRight(p(10f))
                        add(words(progressName(way, leader), 16f, quiet = true, align = Align.left)).growX()
                    }).growX().padTop(p(7f)).row()
                }
                if (open) {
                    add().growY().row()
                    add(nextKey(way)).left().padTop(p(12f))
                }
            }
            lane.add(caption).width(p(450f)).growY().top()
            val diagram = Table().apply {
                add(course(way, people)).growX().height(p(if (open) 94f else 70f)).row()
                if (open) {
                    val markers = Table()
                    val steps = stepsFor(way, true)
                    for (step in steps) markers.add(stepMarker(step, 58f)).width(p((810f / steps.size).coerceIn(105f, 182f))).top()
                    add(Across(markers)).grow().minSize(0f)
                }
            }
            lane.add(diagram).grow().minWidth(0f)
            if (!open) {
                lane.touchable = Touchable.enabled
                lane.onActivation { selected = way; rebuild() }
            }
            list.add(lane).growX().height(p(if (open) 262f else 104f)).padBottom(p(13f)).row()
            if (!open) divider(list)
        }
        page.add(Scroll(list)).grow().minSize(0f)
    }

    private fun course(way: Victory, competitors: List<Progress>): Group = object : Group() {
        private val rail = Bar(competitors.firstOrNull { it.civ == civ }?.fraction ?: 0f, Ring.Tone.Pale)
        private val finish = emblem(way, 73f, false)
        private val pegs = way.milestoneObjects.dropLast(1).map {
            Image(ImageGetter.getCircleDrawable()).apply {
                color = Color.valueOf("#a99974")
                touchable = Touchable.enabled
                hover(this, it.uniqueDescription)
            }
        }
        private val tokens = competitors.take(16).map {
            Nation(it.civ.nation, 40f).apply {
                touchable = Touchable.enabled
                hover(this, progressName(way, it))
            }
        }
        init {
            isTransform = false
            addActor(rail)
            pegs.forEach(::addActor)
            tokens.forEach(::addActor)
            addActor(finish)
        }
        override fun sizeChanged() {
            val start = width * .16f
            val end = width - p(90f)
            val range = (end - start).coerceAtLeast(0f)
            rail.setBounds(start, height / 2 - p(5f), range, p(10f))
            finish.setPosition(end, height / 2, Align.center)
            for ((index, peg) in pegs.withIndex()) {
                peg.setSize(p(14f), p(14f))
                peg.setPosition(start + range * (index + 1) / (pegs.size + 1), height / 2, Align.center)
            }
            val placed = mutableListOf<Float>()
            for ((index, token) in tokens.withIndex()) {
                val x = start + range * competitors[index].fraction
                val nearby = placed.count { kotlin.math.abs(it - x) < p(43f) }
                placed.add(x)
                val y = when {
                    nearby == 0 -> height / 2
                    nearby % 2 == 1 -> height / 2 + p(21f)
                    else -> height / 2 - p(21f)
                }
                token.setPosition((x - p(43f) * ((nearby + 1) / 3)).coerceAtLeast(p(21f)), y, Align.center)
            }
        }
    }

    private fun summary(way: Victory) = Table().apply {
        val metric = when (way.name) {
            "Scientific" -> RankingType.Technologies
            "Domination" -> RankingType.Force
            "Cultural" -> RankingType.Culture
            else -> RankingType.Score
        }
        val rivals = Table().apply {
            add(HudStyle.label(metric.label.tr(hideIcons = true).uppercase(), 15f, HudStyle.woodQuiet, translate = false)).padRight(p(25f))
            for (empire in empires.sortedByDescending { it.getStatForRanking(metric) }) {
                add(Nation(empire.nation, 58f)).size(p(58f)).padLeft(p(21f))
                add(words(empire.getStatForRanking(metric).tr(), 24f)).padLeft(p(12f))
            }
        }
        add(Across(rivals)).height(p(93f)).growX().minWidth(0f)
        add(nextKey(way)).width(p(225f)).height(p(48f)).padLeft(p(24f))
    }

    private fun nextKey(way: Victory): Key {
        val milestone = civ.victoryManager.getNextMilestone(way)
        val open = milestone?.let { milestoneAction(it, null) }
        val text = when (way.name) {
            "Scientific" -> if (lanes) civ.getCapital()?.let { "Go to [${it.name}]" } ?: "Research" else "Research"
            "Cultural" -> "Policies"
            "Domination" -> if (lanes) "Your soldiers" else "Who is at war"
            "Diplomatic" -> if (lanes) "Your spies" else "City-states"
            "Time" -> if (lanes) "Your wonders" else "Statistics"
            else -> when (milestone?.type) {
                MilestoneType.AddedSSPartsInCapital -> "Research"
                MilestoneType.CompletePolicyBranches -> "Policies"
                MilestoneType.CaptureAllCapitals, MilestoneType.DestroyAllPlayers, MilestoneType.WinDiplomaticVote -> "Politics"
                MilestoneType.WorldReligion -> "Religion"
                else -> "Victory details"
            }
        }
        return Key(text, if (lanes) KeyTone.Dark else KeyTone.Blue, large = !lanes) { (open ?: onDetails)() }
            .apply { name = "victory-next" }
    }

    private data class Step(val kind: Thing.Kind, val subject: String, val caption: String, val status: String, val done: Boolean, val open: (() -> Unit)? = null)

    private fun stepsFor(way: Victory, expanded: Boolean): List<Step> = buildList {
        for (milestone in way.milestoneObjects) {
            if (milestone.type == null) continue
            val first = milestone.params.firstOrNull().orEmpty()
            val completed = milestone.hasBeenCompletedBy(civ)
            val action = milestoneAction(milestone, null)
            when (milestone.type) {
                MilestoneType.BuiltBuilding, MilestoneType.BuildingBuiltGlobally -> {
                    val tech = info.ruleset.buildings[first]?.requiredTech
                    if (tech != null && !expanded) {
                        val researched = civ.tech.isResearched(tech)
                        add(Step(Thing.Kind.Tech, tech, tech.tr(hideIcons = true),
                            if (researched) "Done!".tr() else "Research".tr(), researched, action))
                    }
                    add(Step(Thing.Kind.Building, first, first.tr(hideIcons = true),
                        if (completed) "Done!".tr() else "Build [$first]".tr(hideIcons = true), completed, action))
                }
                MilestoneType.AddedSSPartsInCapital -> {
                    val parts = civ.victoryManager.currentsSpaceshipParts
                    if (expanded) {
                        val seen = mutableMapOf<String, Int>()
                        for (name in way.requiredSpaceshipParts) {
                            val count = seen.getOrDefault(name, 0) + 1
                            seen[name] = count
                            val done = count <= parts[name]
                            add(Step(Thing.Kind.Unit, name, name.tr(hideIcons = true),
                                if (done) "Done!".tr() else "", done, milestoneAction(milestone, name)))
                        }
                    } else {
                        val name = way.requiredSpaceshipParts.firstOrNull() ?: way.name
                        add(Step(Thing.Kind.Unit, name, "[${way.requiredSpaceshipParts.size}] spaceship parts".tr(),
                            "[${parts.sumValues()}] of [${way.requiredSpaceshipParts.size}]".tr(), completed, action))
                    }
                }
                else -> add(Step(Thing.Kind.Victory, way.name, milestone.uniqueDescription.tr(hideIcons = true),
                    if (completed) "Done!".tr() else milestone.getVictoryScreenButtonHeaderText(false, civ).tr(hideIcons = true)
                        .takeUnless { it == milestone.uniqueDescription.tr(hideIcons = true) }.orEmpty(), completed, action))
            }
        }
        if (isEmpty() || way.name == "Scientific" && !expanded)
            add(Step(Thing.Kind.Victory, way.name, "[${way.name}] Victory".tr(hideIcons = true), "",
                civ.victoryManager.getNextMilestone(way) == null))
    }

    private fun stepMarker(step: Step, size: Float) = Table().apply {
        val portrait = Thing.create(step.kind, step.subject, size, off = lanes && !step.done && step.open == null)
        add(portrait).size(p(size)).row()
        add(words(step.caption, if (lanes) 15.5f else 18.5f)).growX().pad(p(6f), p(4f), 0f, p(4f)).row()
        add(words(step.status, if (lanes) 15f else 16f, quiet = true)).growX().pad(p(2f), p(5f), 0f, p(5f))
        step.open?.let { touchable = Touchable.enabled; onActivation(it) }
    }

    private data class Progress(val civ: Civilization, val completed: Int, val fraction: Float)

    private fun progress(way: Victory) = empires.filter { !it.isDefeated() && way in it.victoryManager.getAvailableVictories() }
        .map { empire ->
            val completed = empire.victoryManager.amountMilestonesCompleted(way)
            val size = way.milestoneObjects.size.coerceAtLeast(1)
            val next = empire.victoryManager.getNextMilestone(way)
            val partial = when (next?.type) {
                MilestoneType.AddedSSPartsInCapital -> empire.victoryManager.currentsSpaceshipParts.sumValues().toFloat() /
                    way.requiredSpaceshipParts.size.coerceAtLeast(1)
                MilestoneType.CompletePolicyBranches -> empire.getCompletedPolicyBranchesCount().toFloat() /
                    (next.params.firstOrNull()?.toIntOrNull() ?: 1).coerceAtLeast(1)
                MilestoneType.ScoreAfterTimeOut -> info.turns.toFloat() / info.gameParameters.maxTurns.coerceAtLeast(1)
                else -> 0f
            }
            Progress(empire, completed, ((completed + partial) / size).coerceIn(0f, 1f))
        }.sortedWith(compareByDescending<Progress> { it.fraction }.thenByDescending { it.civ == civ })

    private fun progressName(way: Victory, result: Progress): String {
        val next = result.civ.victoryManager.getNextMilestone(way)
        val status = next?.takeIf { it.type != null }?.getVictoryScreenButtonHeaderText(false, result.civ) ?: "Done!"
        val name = if (result.civ == civ) "You" else result.civ.civName
        return "${name.tr(hideIcons = true)} · ${status.tr(hideIcons = true)}"
    }

    private fun title(way: Victory) = when (way.name) {
        "Scientific" -> "Science"
        "Cultural" -> "Culture"
        "Diplomatic" -> "Diplomacy"
        else -> way.name
    }.tr(hideIcons = true, hideStats = true)

    private fun emblem(way: Victory, size: Float, selected: Boolean): Actor {
        if (!selected) return Thing.create(Thing.Kind.Victory, way.name, size, off = !lanes)
        return Stack().apply {
            add(Image(ImageGetter.getCircleDrawable()).apply { color = HudStyle.woodText })
            add(Table().apply { add(Thing.create(Thing.Kind.Victory, way.name, size - 5f)).size(p(size - 5f)).grow().pad(p(3f)) })
        }
    }

    private fun divider(table: Table) {
        table.add(ImageGetter.getDot(Color.valueOf("#8f816377"))).growX().height(p(2f)).pad(0f, p(12f), 0f, p(12f)).row()
    }
}

private fun p(points: Float) = HudStyle.points(points)
private fun words(text: String, size: Float, quiet: Boolean = false, align: Int = Align.center) =
    HudStyle.label(text, size, if (quiet) HudStyle.woodQuiet else HudStyle.text, medium = !quiet, translate = false).apply {
        wrap = true
        setAlignment(align)
    }
