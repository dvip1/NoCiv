package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.Scaling
import com.unciv.UncivGame
import com.unciv.logic.civilization.Civilization
import com.unciv.models.ruleset.RulesetCache
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.components.YearTextUtil
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.worldscreen.WorldScreen

/** Vertical dark gradient scrim for reading light text over artwork. */
internal class BottomGradient(
    private val topColor: Color = Color(0.027f, 0.043f, 0.031f, 0f),
    private val bottomColor: Color = Color(0.027f, 0.043f, 0.031f, 0.96f),
    private val heightFraction: Float = 0.64f,
) : Actor() {
    init {
        touchable = Touchable.disabled
    }

    override fun draw(batch: Batch, parentAlpha: Float) {
        val packed = batch.packedColor
        val tex = gradientTexture()
        batch.setColor(bottomColor.r, bottomColor.g, bottomColor.b, bottomColor.a * parentAlpha)
        batch.draw(tex, x, y, width, height * heightFraction)
        batch.packedColor = packed
    }

    companion object {
        private var cached: com.badlogic.gdx.graphics.Texture? = null

        private fun gradientTexture(): com.badlogic.gdx.graphics.Texture {
            cached?.let { return it }
            val h = 128
            val pm = com.badlogic.gdx.graphics.Pixmap(1, h, com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888)
            for (py in 0 until h) {
                // Pixmap y=0 is top (alpha 0), y=h-1 is bottom (alpha 1)
                val t = py.toFloat() / (h - 1)
                val ease = Math.pow(t.toDouble(), 1.35).toFloat()
                val a = (ease * 255f).toInt().coerceIn(0, 255)
                pm.drawPixel(0, py, (0xFF shl 24) or (0xFF shl 16) or (0xFF shl 8) or a)
            }
            val tex = com.badlogic.gdx.graphics.Texture(pm).apply {
                setFilter(com.badlogic.gdx.graphics.Texture.TextureFilter.Linear, com.badlogic.gdx.graphics.Texture.TextureFilter.Linear)
            }
            pm.dispose()
            cached = tex
            return tex
        }
    }
}

/**
 * Full-screen loading desk matching prototype/screens/loading.js and prototype/pictures/loading.jpg.
 */
internal class LoadingDesk(
    private val stageWidth: Float,
    private val stageHeight: Float,
    previousScreen: BaseScreen?,
) : Group(), Disposable {
    private val pictures = Pictures()
    private val progressBar: Bar
    private var elapsed = 0f

    private fun p(points: Float) = HudStyle.points(points)

    init {
        isTransform = false
        setSize(stageWidth, stageHeight)

        pictures["start/near.jpg"]?.let { tex ->
            addActor(Image(TextureRegionDrawable(TextureRegion(tex)), Scaling.fill).apply {
                touchable = Touchable.disabled
                setBounds(0f, 0f, stageWidth, stageHeight)
            })
        }

        addActor(BottomGradient().apply {
            setBounds(0f, 0f, stageWidth, stageHeight)
        })

        val world = (previousScreen as? WorldScreen) ?: UncivGame.Current.worldScreen
        val ruleset = world?.gameInfo?.ruleset ?: RulesetCache.getVanillaRuleset()
        val quotedTech = ruleset.technologies["Masonry"]?.takeIf { it.quote.isNotBlank() }
            ?: ruleset.technologies.values.firstOrNull { it.quote.isNotBlank() }
        val (quoteBody, quoteAuthor) = splitQuote(quotedTech?.quote?.tr(hideIcons = true).orEmpty())

        val cx = stageWidth / 2f
        val quoteW = (stageWidth - p(320f)).coerceAtLeast(p(700f))
        if (quoteBody.isNotEmpty()) {
            val quoteTable = Table().apply {
                bottom()
                touchable = Touchable.disabled
                add(
                    HudStyle.label("“$quoteBody”", 29f, HudStyle.woodText, translate = false).apply {
                        wrap = true
                        setAlignment(Align.center)
                    }
                ).width(quoteW).row()
                if (quoteAuthor.isNotEmpty()) {
                    add(
                        HudStyle.label(quoteAuthor, 18f, HudStyle.woodQuiet, translate = false).apply {
                            setAlignment(Align.center)
                        }
                    ).padTop(p(12f))
                }
                pack()
                setBounds(cx - quoteW / 2f, p(128f), quoteW, prefHeight.coerceAtLeast(p(90f)))
            }
            addActor(quoteTable)
        }

        progressBar = Bar(0.62f, Ring.Tone.Amber).apply {
            setBounds(cx - p(200f), p(900f - 822f - 10f), p(400f), p(10f))
        }
        addActor(progressBar)

        val subtitle = if (world != null) {
            val civName = world.viewingCiv.civName.tr(hideIcons = true)
            val turn = world.gameInfo.turns
            "[civ], turn [turn]".fillPlaceholders(civName, turn.toString()).tr(hideIcons = true)
        } else {
            "Loading...".tr()
        }
        addActor(
            HudStyle.label(subtitle, 14.5f, HudStyle.woodQuiet, translate = false).apply {
                setAlignment(Align.center)
                setBounds(0f, p(900f - 842f - 22f), stageWidth, p(24f))
            }
        )
    }

    override fun act(delta: Float) {
        super.act(delta)
        elapsed += delta
        // Smoothly advance the amber progress bar while loading runs.
        progressBar.progress = (0.35f + 0.55f * (elapsed / 2.2f).coerceIn(0f, 1f)).coerceAtMost(0.92f)
    }

    private fun splitQuote(raw: String): Pair<String, String> {
        if (raw.isBlank()) return "" to ""
        val idx = raw.lastIndexOf(" - ")
        if (idx < 0) return raw.trim('\'', '"', ' ') to ""
        val body = raw.substring(0, idx).trim().trim('\'', '"', '“', '”')
        val author = raw.substring(idx + 3).trim()
        return body to author
    }

    override fun dispose() {
        pictures.dispose()
    }
}

/**
 * Hotseat hand-over screen matching prototype/screens/loading.js (HandOver) and prototype/pictures/loading-ready.jpg.
 * Covers the whole screen in green leather so nothing of the map is visible until the next player is ready.
 */
internal class PlayerReadyDesk(
    private val stageWidth: Float,
    private val stageHeight: Float,
    private val worldScreen: WorldScreen,
    private val onReady: () -> Unit,
) : Group(), Disposable {
    private val civ: Civilization = worldScreen.selectedGameView.civView.getCiv()
    private val pictures = Pictures()
    private val banner = BannerView(civ, 780f, pictures)

    private fun p(points: Float) = HudStyle.points(points)
    private fun yTop(topPts: Float, heightPts: Float = 0f) = stageHeight - p(topPts + heightPts)

    init {
        isTransform = false
        setSize(stageWidth, stageHeight)
        touchable = Touchable.enabled

        val surface = materialSurface(Material.GreenLeather)
        if (surface != null) {
            addActor(Image(surface).apply {
                touchable = Touchable.disabled
                setBounds(0f, 0f, stageWidth, stageHeight)
            })
        } else {
            addActor(Image(ImageGetter.getWhiteDotDrawable()).apply {
                color = Color.valueOf("#14221a")
                touchable = Touchable.disabled
                setBounds(0f, 0f, stageWidth, stageHeight)
            })
        }

        // Subtle warm glow behind the hanging banner
        addActor(CourtGlow().apply {
            setBounds(p(500f - 480f), yTop(450f - 480f, 960f), p(960f), p(960f))
        })

        val offsetX = (stageWidth - p(1600f)) / 2f
        banner.setPosition(offsetX + p(330f), yTop(60f, 780f))
        addActor(banner)

        val rightX = offsetX + p(880f)
        val rightW = p(640f)
        addActor(
            HudStyle.label(civ.civName.tr(hideIcons = true), 76f, HudStyle.woodText, medium = true, translate = false).apply {
                setBounds(rightX, yTop(292f, 82f), rightW, p(82f))
            }
        )
        addActor(
            HudStyle.label("Your turn", 34f, HudStyle.woodQuiet).apply {
                setBounds(rightX, yTop(292f + 92f, 44f), rightW, p(44f))
            }
        )

        val readyBtn = Key("I'm ready", KeyTone.Blue, large = true) { onReady() }.apply {
            name = "player-ready-button"
            setBounds(rightX, yTop(292f + 176f, 66f), p(320f), p(66f))
        }
        addActor(readyBtn)

        val turn = worldScreen.gameInfo.turns
        val year = YearTextUtil.toYearText(worldScreen.gameInfo.getYear(), civ.isLongCountDisplay()).tr(hideIcons = true)
        addActor(
            HudStyle.label(
                "Turn [turn], [year]".fillPlaceholders(turn.toString(), year).tr(hideIcons = true),
                17f,
                HudStyle.quiet,
                translate = false,
            ).apply {
                setBounds(rightX, yTop(292f + 262f, 26f), rightW, p(26f))
            }
        )

        onActivation { onReady() }
        keyShortcuts.add(KeyboardBinding.NextTurnAlternate) { onReady() }
        keyShortcuts.add(KeyCharAndCode.RETURN) { onReady() }
        keyShortcuts.add(KeyCharAndCode.SPACE) { onReady() }
    }

    override fun dispose() {
        pictures.dispose()
    }
}
