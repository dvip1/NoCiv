package com.unciv.ui.components.tilegroups

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.scenes.scene2d.ui.HorizontalGroup
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.models.stats.Stats
import com.unciv.models.translations.tr
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.components.NonTransformGroup
import com.unciv.ui.components.extensions.addToCenter
import com.unciv.ui.components.extensions.surroundWithCircle
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.screens.worldscreen.hud3d.Good
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle
import com.unciv.ui.screens.worldscreen.hud3d.YieldIcon
import com.unciv.ui.screens.worldscreen.hud3d.prototypePatch

class YieldGroup(private val usePlaques: Boolean = false) : HorizontalGroup() {
    private var currentStats = Stats()

    fun setStats(stats: Stats) {
        if (currentStats.equals(stats)) return // don't need to update - this is a memory and time saver!
        currentStats = stats
        clearChildren()
        if (usePlaques) {
            val plaque = Table().apply {
                isTransform = false
                background = prototypePatch("key-dark")?.apply { setMinSize(0f, 0f) }
                pad(1f, 3f, 1f, 3f)
            }
            for ((stat, amount) in stats) {
                val count = amount.toInt()
                if (count <= 0) continue
                val symbol = YieldIcon.valueOf(stat.name)
                if (count <= 4) repeat(count) { plaque.add(Good(symbol, 12f)).size(12f) }
                else {
                    plaque.add(Good(symbol, 12f)).size(12f)
                    plaque.add(HudStyle.label(count.tr(), 11f, translate = false)).padRight(2f)
                }
            }
            if (plaque.hasChildren()) addActor(plaque)
        } else for ((stat, amount) in stats) {
            if (amount > 0f)  // Defense against upstream bugs - negatives would show as "lots"
                addActor(getStatIconsTable(stat.name, amount.toInt()))
        }
        pack()
        setOrigin(Align.center)
    }

    private fun getIcon(statName: String) =
            ImageGetter.getStatIcon(statName).surroundWithCircle(12f, circleImageLocation = "StatIcons/Circle")
                    .apply { circle.color = ImageGetter.CHARCOAL; circle.color.a = 0.5f }

    private fun getStatIconsTable(statName: String, number: Int): Table {
        val table = Table()
        when (number) {
            1 -> table.add(getIcon(statName))
            2 -> {
                table.add(getIcon(statName)).row()
                table.add(getIcon(statName))
            }
            3 -> {
                table.add(getIcon(statName)).colspan(2).row()
                table.add(getIcon(statName))
                table.add(getIcon(statName))
            }
            4 -> {
                table.add(getIcon(statName))
                table.add(getIcon(statName)).row()
                table.add(getIcon(statName))
                table.add(getIcon(statName))
            }
            else -> {

                val group = NonTransformGroup().apply { setSize(22f, 22f) } // With a transform it would not be drawn on its tile in 3D
                val largeImage = ImageGetter.getStatIcon(statName).surroundWithCircle(22f)
                    .apply { circle.color = ImageGetter.CHARCOAL;circle.color.a = 0.5f }
                group.addToCenter(largeImage)

                if (number > 5) {
                    val text = if (number < 10) number.tr() else "*"
                    val label = text.toLabel(
                        fontSize = 8,
                        fontColor = Color.WHITE,
                        alignment = Align.center
                    )
                    val amountGroup = label.surroundWithCircle(10f, true, ImageGetter.CHARCOAL)
                    label.y -= 0.5f
                    amountGroup.x = group.width - amountGroup.width * 3 / 4
                    amountGroup.y = -amountGroup.height / 4
                    group.addActor(amountGroup)
                }

                table.add(group)
            }
        }
        table.pack()
        return table
    }

    override fun draw(batch: Batch?, parentAlpha: Float) = super.draw(batch, parentAlpha)
    override fun act(delta: Float) = super.act(delta)
}
