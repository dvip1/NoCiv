package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.scenes.scene2d.ui.Cell
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.unciv.UncivGame
import com.unciv.models.translations.tr
import com.unciv.ui.components.fonts.Fonts

/** Prototype tokens and the only conversion between its points and Scene2D units. */
internal object HudStyle {
    val text = Color.valueOf("#e9ecee")
    val quiet = Color.valueOf("#a7b0b6")
    val off = Color.valueOf("#79828a")
    val woodText = Color.valueOf("#f3e8d4")
    val woodQuiet = Color.valueOf("#d9c7a3")
    val boneText = Color.valueOf("#2b2218")
    val bad = Color.valueOf("#e08a7d")
    val good = Color.valueOf("#a9d67f")
    val science = Color.valueOf("#8fd0ee")
    val culture = Color.valueOf("#c9a4ee")
    val faith = Color.valueOf("#eef0f2")
    val gold = Color.valueOf("#f2ce69")
    val happiness = Color.valueOf("#f3b65a")
    val food = Color.valueOf("#c4ea9c")
    val production = Color.valueOf("#efc27c")

    fun isFor(width: Int, height: Int) = Hud3D.isActive && width >= 1280 && height >= 720 && width * 3 >= height * 4
    val active get() = isFor(Gdx.graphics.width, Gdx.graphics.height) && InterfaceArt.available

    // Large's stage is 800 units tall at 16:9. Keeping this factor constant preserves the UI-scale preference.
    fun points(amount: Float) = amount * (800f / 900f)

    fun textSize(amount: Float): Float {
        val smallWindow = Gdx.graphics.width <= 1280 || Gdx.graphics.height <= 720
        return points(if (smallWindow) when (amount) { 14.5f -> 15.8f; 16f -> 17f; 18f -> 18.6f; else -> amount } else amount)
    }

    private val fonts = mutableMapOf<Pair<Boolean, Int>, BitmapFont?>()

    fun font(medium: Boolean = false): BitmapFont {
        val settings = UncivGame.Current.settings
        val family = settings.fontFamilyData
        if (!active || family.invariantName != Fonts.DEFAULT_FONT_FAMILY || family.filePath != null) return Fonts.font
        val size = settings.getFontSize()
        return fonts.getOrPut(medium to size) {
            val weight = if (medium) "Medium" else "Regular"
            val file = Gdx.files.internal("interface/font/Jost-$weight.ttf")
            if (!file.exists()) null else Fonts.fontImplementation.createInterfaceFont(file, size)?.getBitmapFont()?.apply {
                data.markupEnabled = true
            }
        } ?: Fonts.font
    }

    fun label(text: String, size: Float = 16f, color: Color = this.text, medium: Boolean = false, translate: Boolean = true): Label =
        Label(if (translate) text.tr() else text, Label.LabelStyle(font(medium), color)).apply {
            setFontScale(textSize(size) / Fonts.ORIGINAL_FONT_SIZE)
        }

    internal fun disposeFonts() {
        for (font in fonts.values) font?.dispose()
        fonts.clear()
    }
}

/** As wide as the words of the label, but no wider than [most], from there on in several lines.
 *  With `maxWidth` alone it would be a column of single letters, as a label that wraps wants no width at all. */
internal fun Cell<Label>.wrapped(most: Float): Cell<Label> {
    val label = actor
    label.wrap = false
    val width = label.prefWidth + 1f
    label.wrap = true
    return width(width.coerceAtMost(most))
}
