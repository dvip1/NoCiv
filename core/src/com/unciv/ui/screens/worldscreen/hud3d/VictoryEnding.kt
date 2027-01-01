package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.Scaling
import com.unciv.logic.VictoryData
import com.unciv.logic.civilization.Civilization
import com.unciv.models.ruleset.Victory
import com.unciv.models.translations.tr
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.victoryscreen.RankingType
import com.unciv.ui.screens.victoryscreen.VictoryScreen
import com.unciv.ui.screens.worldscreen.WorldScreen
import kotlin.math.hypot
import kotlin.math.roundToInt

internal class VictoryEnding(
    world: WorldScreen,
    private val viewer: Civilization,
    result: VictoryData?,
    details: () -> Unit,
    mainMenu: () -> Unit,
    newGame: () -> Unit,
    continueGame: () -> Unit
) : Table(), Disposable {
    private val pictures = Pictures()
    private val info = world.gameInfo
    private val winner = result?.winningCivObject
    private val won = winner == viewer
    private val turn = result?.victoryTurn ?: info.turns
    private val chartBox = Table()
    private val legend = Table()
    private val currentTurn = HudStyle.label("", 14.5f, HudStyle.quiet, translate = false)
    private val stats = listOf(RankingType.Score, RankingType.Technologies, RankingType.Territory)
    private val empires = info.civilizations.filter {
        it.isMajorCiv && (it == viewer || viewer.isSpectator || viewer.knows(it) || it == winner) &&
            VictoryScreen.canViewCivStats(info, viewer, it)
    }

    init {
        setFillParent(true)
        add(victoryStrip(world, viewer)).growX().height(p(33f)).row()
        val ending = Stack()
        val picture = pictures[if (won) "victory/won.jpg" else "victory/lost.jpg"]
        if (picture != null) ending.add(Table().apply {
            clip()
            add(Image(TextureRegionDrawable(picture), Scaling.fill)).grow()
        })
        ending.add(object : Group() {
            private val message = endingMessage(result)
            private val story = storyBoard(details, mainMenu, newGame, continueGame)
            init {
                isTransform = false
                addActor(message)
                addActor(story)
            }
            override fun sizeChanged() {
                val width = width
                val height = height
                val side = if (won) .826f else .35f
                val messageWidth = minOf(width * .38f, p(610f))
                message.setBounds(side * width - messageWidth / 2f, height * .43f, messageWidth, height * .55f)
                story.setBounds(width * .025f, height * .0284f, width * .95f, height * .325f)
            }
        })
        add(ending).grow()
        updateChart(RankingType.Score)
    }

    private fun endingMessage(result: VictoryData?) = Table().apply {
        top()
        val medallion = Stack()
        if (won) pictures["victory/wreath.png"]?.let { medallion.add(Image(TextureRegionDrawable(it), Scaling.fit)) }
        winner?.let {
            medallion.add(Table().apply {
                val size = p(if (won) 138f else 120f)
                add(Nation(it.nation, if (won) 138f else 120f)).size(size)
            })
        }
        val emblemSize = if (won) 290f else 160f
        if (winner != null) add(medallion).size(p(emblemSize)).padTop(p(14f)).row()
        val title = if (won) "Victory" else "Defeat"
        add(HudStyle.label(title, 58f, HudStyle.woodText, medium = true)).row()
        val victory = result?.victoryType?.let { info.ruleset.victories[it] } ?: Victory()
        val caption = when {
            won -> "You have won a [${result!!.victoryType}] Victory!"
            winner != null -> "[${winner.civName}] has won a [${result!!.victoryType}] Victory!"
            else -> victory.defeatString
        }
        val account = when {
            won -> caption.tr(hideIcons = true) + "\n" + victory.victoryString.tr(hideIcons = true)
            winner != null -> caption.tr(hideIcons = true) + "\n" + victory.defeatString.tr(hideIcons = true)
            else -> caption.tr(hideIcons = true)
        }
        add(HudStyle.label(account, 20f, HudStyle.woodText, translate = false).apply {
            wrap = true
            setAlignment(Align.center)
        }).growX().pad(p(8f), p(17f), 0f, p(17f))
    }

    private fun storyBoard(details: () -> Unit, main: () -> Unit, new: () -> Unit, more: () -> Unit) =
        Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
            pad(p(11f), p(20f), p(13f), p(25f))
            val controls = Table().apply {
                add(Keys(listOf("Score", "Technologies", "Land"), 0) { updateChart(stats[it]) }).left()
                add(HudStyle.label("Your story, [$turn] turns".tr().uppercase(), 15f, HudStyle.woodQuiet, translate = false)
                    .apply { setAlignment(Align.right) }).growX().right().padRight(p(16f))
                add(Disc("more-blue", 30f, "OtherIcons/MenuIcon", "Victory details", action = details)).size(p(30f))
            }
            add(controls).growX().colspan(2).height(p(40f)).row()
            val well = Well().apply {
                pad(p(8f), p(20f), p(8f), p(12f))
                add(chartBox).grow().minSize(0f)
                add(Table().apply {
                    add(Scroll(legend)).grow().minSize(0f).row()
                    add(currentTurn).right().height(p(20f))
                }).width(p(206f)).growY().padLeft(p(22f))
            }
            add(well).grow().minSize(0f)
            val buttons = Table().apply {
                defaults().width(p(246f)).height(p(53f)).padBottom(p(11f))
                add(Key("Main menu", KeyTone.Dark, large = true, action = main)).row()
                add(Key("New game", KeyTone.Dark, large = true, action = new)).row()
                add(Key("One more turn", large = true, action = more).apply {
                    name = "victory-one-more"
                    keyShortcuts.add(KeyCharAndCode.BACK, action = more)
                }).row()
            }
            add(buttons).padLeft(p(26f)).top()
        }

    private data class Series(val civ: Civilization, val tint: Color, val points: Map<Int, Int>)

    private fun updateChart(stat: RankingType) {
        val series = empires.map { civ ->
            val history = civ.statsHistory.filterKeys { it <= turn }.mapNotNull { (t, v) -> v[stat]?.let { t to it } }
                .toMap().toSortedMap()
            if (!civ.isDefeated() && turn == info.turns) history[turn] = civ.getStatForRanking(stat)
            Series(civ, Nation.enamelColor(civ.nation).cpy().lerp(HudStyle.woodText, .39f), history)
        }.filter { it.points.isNotEmpty() }
        val sorted = series.sortedByDescending { it.points.values.last() }
        val values = linkedMapOf<Series, Label>()
        legend.clearChildren()
        for (line in sorted) {
            legend.add(ImageGetter.getDot(line.tint)).size(p(20f), p(3f)).padRight(p(8f))
            legend.add(Nation(line.civ.nation, 23f)).size(p(23f)).padRight(p(6f))
            legend.add(HudStyle.label(if (line.civ == viewer) "You" else line.civ.civName, 14.5f).apply {
                setEllipsis(true)
            }).width(p(94f)).left()
            val label = HudStyle.label("", 14.5f, medium = true, translate = false)
            values[line] = label
            legend.add(label).growX().right().height(p(27f)).row()
        }
        fun setTurn(t: Int) {
            currentTurn.setText("Turn [$t]".tr(hideIcons = true))
            for ((line, label) in values)
                label.setText(line.points.entries.lastOrNull { it.key <= t }?.value?.tr() ?: "–")
        }
        chartBox.clearChildren()
        chartBox.add(StoryGraph(series, turn, ::setTurn)).grow().minSize(0f)
        setTurn(turn)
    }

    private inner class StoryGraph(
        private val series: List<Series>,
        private val endTurn: Int,
        changed: (Int) -> Unit,
    ) : Actor() {
        private val tex = ImageGetter.getWhiteDotDrawable().region
        private val coordinates = FloatArray(20)
        private val grid = Color.valueOf("#8f816344").toFloatBits()
        private val ranges = series.flatMap { it.points.values }
        private val minimum = minOf(0, ranges.minOrNull() ?: 0)
        private val span = ((ranges.maxOrNull() ?: 0) - minimum).coerceAtLeast(1)
        private var cursor: Float? = null

        init {
            touchable = Touchable.enabled
            addListener(object : InputListener() {
                override fun mouseMoved(event: InputEvent, x: Float, y: Float): Boolean {
                    cursor = x.coerceIn(0f, width)
                    changed((endTurn * x / width.coerceAtLeast(1f)).roundToInt().coerceIn(0, endTurn))
                    return true
                }
                override fun exit(event: InputEvent, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                    cursor = null
                    changed(endTurn)
                }
            })
        }

        override fun draw(batch: Batch, parentAlpha: Float) {
            val last = endTurn.coerceAtLeast(1)
            for (fraction in 0..4) {
                val dx = x + width * fraction / 4
                line(batch, dx, y, dx, top, p(1f), grid)
            }
            fun plot(points: Map<Int, Int>, thickness: Float, ink: Float) {
                var px = Float.NaN
                var py = Float.NaN
                for ((turn, count) in points) {
                    val dx = x + width * turn / last
                    val dy = y + height * .94f * (count - minimum) / span
                    if (px.isFinite()) line(batch, px, py, dx, dy, thickness, ink)
                    else if (points.size == 1) line(batch, dx - p(4f), dy, dx, dy, thickness, ink)
                    px = dx
                    py = dy
                }
            }
            for (entry in series)
                if (entry.civ != viewer) plot(entry.points, p(2.6f), entry.tint.toFloatBits())
            series.firstOrNull { it.civ == viewer }?.let {
                plot(it.points, p(6f), HudStyle.woodText.toFloatBits())
                plot(it.points, p(2.8f), it.tint.toFloatBits())
            }
            cursor?.let { line(batch, x + it, y, x + it, top, p(1f), HudStyle.woodText.toFloatBits()) }
        }

        private fun line(batch: Batch, x1: Float, y1: Float, x2: Float, y2: Float, width: Float, tint: Float) {
            val len = hypot(x2 - x1, y2 - y1)
            if (len == 0f) return
            val nx = (y1 - y2) * width / (len * 2f)
            val ny = (x2 - x1) * width / (len * 2f)
            vertex(0, x1 + nx, y1 + ny, tint)
            vertex(5, x1 - nx, y1 - ny, tint)
            vertex(10, x2 - nx, y2 - ny, tint)
            vertex(15, x2 + nx, y2 + ny, tint)
            batch.draw(tex.texture, coordinates, 0, coordinates.size)
        }

        private fun vertex(i: Int, x: Float, y: Float, tint: Float) {
            coordinates[i] = x
            coordinates[i + 1] = y
            coordinates[i + 2] = tint
            coordinates[i + 3] = tex.u
            coordinates[i + 4] = tex.v
        }
    }

    override fun dispose() = pictures.dispose()
    private fun p(n: Float) = HudStyle.points(n)
}
