package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.Scaling
import com.unciv.AppInfo
import com.unciv.GUI
import com.unciv.UncivGame
import com.unciv.models.UncivSound
import com.unciv.models.ruleset.RulesetCache
import com.unciv.models.ruleset.nation.Nation as RulesetNation
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.components.YearTextUtil
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onLongPress
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.mainmenuscreen.MainMenuScreen
import com.unciv.ui.screens.mapeditorscreen.MapEditorScreen
import com.unciv.ui.screens.modmanager.ModManagementScreen
import com.unciv.ui.screens.multiplayerscreens.MultiplayerScreen
import com.unciv.ui.screens.newgamescreen.NewGameScreen
import com.unciv.ui.screens.savescreens.LoadGameScreen
import com.unciv.utils.Concurrency
import com.unciv.utils.launchOnGLThread

/**
 * Full-screen desktop main menu matching prototype/screens/title.js and prototype/pictures/title.jpg & title-first.jpg.
 */
internal class MainMenuDesk(
    private val screen: MainMenuScreen,
    private val onContinue: () -> Unit,
    private val onFirstGame: () -> Unit,
    private val onShowAbout: () -> Unit,
) : Group(), Disposable {
    private val pictures = Pictures()
    private var previewTexture: com.badlogic.gdx.graphics.Texture? = null
    private val game = screen.game
    private val isFirst = !GUI.isWorldLoaded() && !game.files.autosaves.autosaveExists()

    private fun p(points: Float) = HudStyle.points(points)

    init {
        isTransform = false
        val stageW = screen.stage.width
        val stageH = screen.stage.height
        setSize(stageW, stageH)

        // Captain's desk background
        pictures["start/desk.jpg"]?.let { desk ->
            addActor(Image(TextureRegionDrawable(TextureRegion(desk)), Scaling.fill).apply {
                touchable = Touchable.disabled
                setBounds(0f, 0f, stageW, stageH)
            })
        }

        // Left walnut board (x=48, y=100, w=392, h=700)
        val boardW = p(392f)
        val boardH = p(700f)
        val boardY = ((stageH - boardH) / 2f).coerceAtLeast(p(16f))
        val board = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
            pad(0f)
            setBounds(p(48f), boardY, boardW, boardH)
        }
        val content = Group().apply {
            isTransform = false
            setSize(boardW, boardH)
        }
        fun yTop(topPts: Float, heightPts: Float = 0f) = boardH - p(topPts + heightPts)

        // Cast-brass "NoCiv" title
        pictures["start/name.png"]?.let { nameTex ->
            content.addActor(Image(TextureRegionDrawable(TextureRegion(nameTex)), Scaling.stretch).apply {
                touchable = Touchable.disabled
                setBounds(p(14f), yTop(4f, 133f), p(364f), p(133f))
            })
        } ?: content.addActor(
            HudStyle.label(AppInfo.name, 52f, HudStyle.gold, medium = true, translate = false).apply {
                setAlignment(Align.center)
                setBounds(p(14f), yTop(36f, 64f), p(364f), p(64f))
            }
        )

        // Primary framed picture + Continue / Play a first game button
        val mainAction: () -> Unit = if (isFirst) onFirstGame else onContinue
        val mainBlock = buildMainBlock(mainAction).apply {
            setBounds(p(22f), yTop(140f, 284f), p(348f), p(284f))
        }
        content.addActor(mainBlock)

        // Secondary dark keys: New game (+ Load game when not first)
        val newBtn = Key(
            "New game",
            KeyTone.Dark,
            action = { game.pushScreen { NewGameScreen() } },
        ).apply {
            keyShortcuts.add(KeyboardBinding.StartNewGame)
            setBounds(p(22f), yTop(440f, 52f), p(if (isFirst) 348f else 168f), p(52f))
            hover(this, "N")
        }
        content.addActor(newBtn)

        if (!isFirst) {
            val loadBtn = Key(
                "Load game",
                KeyTone.Dark,
                action = { game.pushScreen { LoadGameScreen() } },
            ).apply {
                keyShortcuts.add(KeyboardBinding.MainMenuLoad)
                setBounds(p(202f), yTop(440f, 52f), p(168f), p(52f))
                hover(this, "L")
            }
            content.addActor(loadBtn)
        }

        // Brass wire
        content.addActor(ImageGetter.getDot(Color.valueOf("#8f816399")).apply {
            setBounds(p(34f), yTop(524f, 1.5f), p(324f), p(1.5f))
        })

        // Quiet 2-column links
        val quietTable = Table().apply {
            top().left()
            setBounds(p(34f), yTop(540f, 120f), p(324f), p(120f))
        }
        val links = buildList {
            add(QuietLink("Civilopedia", KeyboardBinding.Civilopedia, "F1") { screen.openCivilopedia() })
            add(QuietLink("Map editor", KeyboardBinding.MapEditor, "Draw a map of your own") { game.pushScreen { MapEditorScreen() } })
            add(QuietLink("Options", KeyboardBinding.MainMenuOptions, "O", onLongPress = { screen.openOptionsPopup(withDebug = true) }) {
                screen.openOptionsPopup()
            })
            add(QuietLink("Mods", KeyboardBinding.ModManager, "D") { game.pushScreen { ModManagementScreen() } })
            if (game.supportsOnlineMultiplayer) {
                add(QuietLink("Multiplayer", KeyboardBinding.Multiplayer) { game.pushScreen { MultiplayerScreen() } })
            }
            add(QuietLink("Quit", KeyboardBinding.None) { game.popScreen() })
        }
        for ((index, link) in links.withIndex()) {
            val actor = quietLinkActor(link)
            val cell = quietTable.add(actor).width(p(162f)).height(p(38f)).left()
            if (index % 2 == 1) cell.row()
        }
        content.addActor(quietTable)

        // Version footer
        val ver = HudStyle.label(
            "Version [version]".fillPlaceholders(AppInfo.version).tr(hideIcons = true),
            14.5f,
            Color.valueOf("#b9a581"),
            translate = false,
        ).apply {
            touchable = Touchable.enabled
            setBounds(p(34f), p(16f), p(324f), p(22f))
            onActivation(UncivSound.Paper) { onShowAbout() }
        }
        content.addActor(ver)

        board.addActor(content)
        addActor(board)

        screen.globalShortcuts.add(KeyCharAndCode.RETURN) { mainAction() }
    }

    private data class QuietLink(
        val name: String,
        val binding: KeyboardBinding,
        val tip: String? = null,
        val onLongPress: (() -> Unit)? = null,
        val action: () -> Unit,
    )

    private fun quietLinkActor(link: QuietLink): Actor {
        val label = HudStyle.label(link.name, 17f, HudStyle.woodQuiet).apply {
            touchable = Touchable.enabled
            if (link.binding == KeyboardBinding.None) onActivation(UncivSound.Paper) { link.action() }
            else onActivation(UncivSound.Paper, link.binding) { link.action() }
            link.onLongPress?.let { lp -> onLongPress { lp() } }
            addListener(object : InputListener() {
                override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                    color = Color.WHITE
                }
                override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                    color = HudStyle.woodQuiet
                }
            })
        }
        if (link.tip != null) hover(label, link.tip)
        return label
    }

    private fun buildMainBlock(action: () -> Unit): Group {
        val g = Group().apply {
            isTransform = false
            setSize(p(348f), p(284f))
        }
        val picH = p(208f)
        val picW = p(348f)

        val pictureBox = Stack().apply {
            setBounds(0f, p(284f - 208f), picW, picH)
            touchable = Touchable.enabled
            onActivation(UncivSound.Paper) { action() }
        }

        val imageLayer = Table().apply { clip() }
        val photoDrawable = if (isFirst) {
            pictures["moments/first.jpg"]?.let { tex ->
                // Zoom 190% centered around (34%, 22%) matching prototype/screens/title.js
                val cropW = (tex.width / 1.9f).toInt().coerceAtLeast(1)
                val cropH = (cropW * 208f / 348f).toInt().coerceIn(1, tex.height)
                val cropX = ((tex.width - cropW) * 0.34f).toInt().coerceIn(0, tex.width - cropW)
                val cropY = ((tex.height - cropH) * 0.22f).toInt().coerceIn(0, tex.height - cropH)
                TextureRegionDrawable(TextureRegion(tex, cropX, cropY, cropW, cropH))
            }
        } else {
            val world = if (GUI.isWorldLoaded()) GUI.getWorldScreen() else null
            if (world != null) {
                previewTexture = WorldPainter.paintLiveMap(world.gameInfo, world.viewingCiv, 348, 208)
                previewTexture?.let { TextureRegionDrawable(TextureRegion(it)) }
            } else {
                pictures["outside/views/america.jpg"]?.let { TextureRegionDrawable(TextureRegion(it)) }
            }
        } ?: ImageGetter.getDrawable("OtherIcons/World")
        imageLayer.add(Image(photoDrawable, Scaling.fill)).grow().pad(p(2f))
        pictureBox.add(imageLayer)

        // Bottom dark scrim inside frame
        pictureBox.add(BottomGradient(bottomColor = Color(0f, 0f, 0f, 0.90f), heightFraction = 0.72f))

        // Overlay text inside picture
        val overlay = Group().apply {
            isTransform = false
            touchable = Touchable.disabled
            setSize(picW, picH)
        }
        if (isFirst) {
            overlay.addActor(
                HudStyle.label("Starts at once, on an easy level.", 16.5f, HudStyle.text).apply {
                    wrap = true
                    setBounds(p(18f), p(13f), p(312f), p(26f))
                }
            )
        } else {
            val badgeHolder = Group().apply {
                isTransform = false
                setBounds(p(15f), p(15f), p(62f), p(62f))
            }
            val civNameLabel = HudStyle.label("", 24f, HudStyle.woodText, medium = true, translate = false).apply {
                setEllipsis(true)
                setBounds(p(90f), p(44f), p(242f), p(30f))
            }
            val detailLabel = HudStyle.label("", 16.5f, HudStyle.text, translate = false).apply {
                setEllipsis(true)
                setBounds(p(90f), p(18f), p(242f), p(24f))
            }
            overlay.addActor(badgeHolder)
            overlay.addActor(civNameLabel)
            overlay.addActor(detailLabel)

            fun showDetails(nation: RulesetNation?, civName: String, turn: Int, yearText: String?) {
                badgeHolder.clearChildren()
                if (nation != null) badgeHolder.addActor(Nation(nation, 62f))
                civNameLabel.setText(civName.tr(hideIcons = true))
                val line = if (!yearText.isNullOrBlank()) {
                    "Turn [turn], [year]".fillPlaceholders(turn.toString(), yearText).tr(hideIcons = true)
                } else {
                    "Turn [turn]".fillPlaceholders(turn.toString()).tr(hideIcons = true)
                }
                detailLabel.setText(line)
            }

            if (GUI.isWorldLoaded()) {
                val ws = GUI.getWorldScreen()
                val civ = ws.viewingCiv
                val year = YearTextUtil.toYearText(ws.gameInfo.getYear(), civ.isLongCountDisplay()).tr(hideIcons = true)
                showDetails(civ.nation, civ.civName, ws.gameInfo.turns, year)
            } else {
                Concurrency.run("MainMenuResumePreview") {
                    val preview = try {
                        game.files.autosaves.loadAutosavePreview()
                    } catch (_: Throwable) {
                        return@run
                    }
                    val playerCiv = preview.civilizations.firstOrNull { it.isPlayerCivilization() } ?: return@run
                    val ruleset = try {
                        RulesetCache.getComplexRuleset(preview.gameParameters)
                    } catch (_: Throwable) {
                        RulesetCache.getVanillaRuleset()
                    }
                    val nation = ruleset.nations[playerCiv.civName]
                    launchOnGLThread {
                        showDetails(nation, playerCiv.civName, preview.turns, null)
                    }
                }
            }
        }
        pictureBox.add(overlay)
        pictureBox.add(Image(prototypePatch("picture") ?: PanelShape.BannerEdge.create()).apply {
            touchable = Touchable.disabled
        })
        g.addActor(pictureBox)

        val btn = Key(
            if (isFirst) "Play a first game" else "Continue",
            KeyTone.Blue,
            large = true,
            action = action,
        ).apply {
            name = if (isFirst) "title-first-game" else "title-continue"
            setBounds(0f, 0f, p(348f), p(62f))
        }
        g.addActor(btn)
        return g
    }

    override fun dispose() {
        pictures.dispose()
        previewTexture?.dispose()
        previewTexture = null
    }
}
