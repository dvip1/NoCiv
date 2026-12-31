package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Scaling
import com.unciv.models.UncivSound
import com.unciv.models.translations.tr
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onLongPress
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.savescreens.LoadGameScreen
import com.unciv.ui.screens.victoryscreen.VictoryScreen
import com.unciv.ui.screens.worldscreen.WorldScreen
import com.unciv.ui.screens.worldscreen.mainmenu.WorldScreenMusicPopup

/**
 * In-game walnut menu board matching prototype/screens/menu.js and prototype/pictures/menu.jpg.
 */
internal class GameMenuBoard(
    private val worldScreen: WorldScreen,
    private val expertMode: Boolean,
    private val onClose: () -> Unit,
) : Board(Align.topLeft, Align.bottomLeft, Align.bottomRight) {

    private fun p(points: Float) = HudStyle.points(points)

    init {
        pad(0f)
        val boardW = p(500f)
        val boardH = p(494f)
        setSize(boardW, boardH)

        val content = Group().apply {
            isTransform = false
            setSize(boardW, boardH)
        }
        fun yTop(topPts: Float, heightPts: Float = 0f) = boardH - p(topPts + heightPts)

        val gameInfo = worldScreen.gameInfo
        val civ = worldScreen.viewingCiv
        val showSave = !gameInfo.gameParameters.isOnlineMultiplayer

        // Close key top-right
        content.addActor(closeKey { onClose() }.apply {
            setBounds(boardW - p(16f + 28f), yTop(16f, 28f), p(28f), p(28f))
        })

        // Whose game header
        content.addActor(Nation(civ.nation, 78f).apply {
            setPosition(p(72f - 39f), yTop(66f - 39f, 78f))
        })
        content.addActor(
            HudStyle.label(civ.civName.tr(hideIcons = true), 29f, HudStyle.woodText, medium = true, translate = false).apply {
                setEllipsis(true)
                setBounds(p(126f), yTop(31f, 36f), p(318f), p(36f))
            }
        )
        val details = listOf(
            "Turn [${gameInfo.turns}]".tr(hideIcons = true),
            gameInfo.difficulty.tr(hideIcons = true),
            gameInfo.gameParameters.speed.tr(hideIcons = true),
        ).joinToString(", ")
        content.addActor(
            HudStyle.label(details, 16.5f, HudStyle.woodQuiet, translate = false).apply {
                setEllipsis(true)
                setBounds(p(126f), yTop(70f, 24f), p(318f), p(24f))
            }
        )

        // Primary blue Resume button
        val resumeBtn = Key("Resume", KeyTone.Blue, large = true) { onClose() }.apply {
            setBounds(p(26f), yTop(128f, 64f), p(448f), p(64f))
            keyShortcuts.add(KeyCharAndCode.ESC) { onClose() }
            keyShortcuts.add(KeyCharAndCode.BACK) { onClose() }
        }
        content.addActor(resumeBtn)

        // Main row: Save game & Load game reliefs
        val mainRow = Table().apply {
            setBounds(p(34f), yTop(216f, 74f), p(440f), p(74f))
        }
        if (showSave) {
            mainRow.add(
                reliefWay(
                    "Save game",
                    "relief/other/Score",
                    "OtherIcons/Save",
                    70f,
                    beside = true,
                    binding = KeyboardBinding.SaveGame,
                    tip = "Ctrl S",
                ) {
                    onClose()
                    worldScreen.openSaveGameScreen()
                }
            ).expandX().left()
        }
        mainRow.add(
            reliefWay(
                "Load game",
                "relief/own/drawer",
                "OtherIcons/Load",
                70f,
                beside = true,
                binding = KeyboardBinding.LoadGame,
                tip = "Ctrl L",
            ) {
                onClose()
                worldScreen.game.pushScreen { LoadGameScreen() }
            }
        ).expandX().left()
        content.addActor(mainRow)

        // Second row: Options, Civilopedia, Victory reliefs
        val lookRow = Table().apply {
            setBounds(p(26f), yTop(318f, 92f), p(448f), p(92f))
        }
        val optionsWay = reliefWay(
            "Options",
            "relief/other/Options",
            "OtherIcons/Options",
            56f,
            beside = false,
            binding = KeyboardBinding.Options,
            tip = "Ctrl O",
        ) {
            onClose()
            worldScreen.openOptionsPopup()
        }
        optionsWay.onLongPress {
            onClose()
            worldScreen.openOptionsPopup(withDebug = true)
        }
        lookRow.add(optionsWay).width(p(136f)).expandX()

        lookRow.add(
            reliefWay(
                "Civilopedia",
                "relief/building/The Great Library",
                "OtherIcons/Question",
                56f,
                beside = false,
                binding = KeyboardBinding.Civilopedia,
                tip = "F1",
            ) {
                onClose()
                worldScreen.openCivilopedia()
            }
        ).width(p(136f)).expandX()

        lookRow.add(
            reliefWay(
                "Victory",
                "relief/own/wreath",
                "OtherIcons/Star",
                56f,
                beside = false,
                binding = KeyboardBinding.VictoryScreen,
                tip = "F8",
            ) {
                onClose()
                worldScreen.game.pushScreen { VictoryScreen(worldScreen) }
            }
        ).width(p(136f)).expandX()
        content.addActor(lookRow)

        // Brass wire
        content.addActor(ImageGetter.getDot(Color.valueOf("#8f816399")).apply {
            setBounds(p(40f), p(62f), p(420f), p(1.5f))
        })

        // Bottom quiet words: New game, Main menu, Quit (+ optional Music/Console if expertMode)
        val leaveRow = Table().apply {
            center()
            setBounds(p(20f), p(16f), p(460f), p(34f))
        }
        val leaveGap = if (expertMode) p(22f) else p(42f)
        leaveRow.add(quietWord("New game", KeyboardBinding.NewGame, "Ctrl N") {
            onClose()
            worldScreen.openNewGameScreen()
        }).padRight(leaveGap)
        leaveRow.add(quietWord("Main menu") {
            onClose()
            worldScreen.game.goToMainMenu()
        }).padRight(leaveGap)
        if (expertMode && showSave) {
            leaveRow.add(quietWord("Console", KeyboardBinding.DeveloperConsole) {
                onClose()
                worldScreen.openDeveloperConsole()
            }).padRight(leaveGap)
        }
        if (worldScreen.game.musicController.isMusicAvailable() && expertMode) {
            leaveRow.add(quietWord("Music", KeyboardBinding.MusicPlayer) {
                onClose()
                WorldScreenMusicPopup(worldScreen).open(force = true)
            }).padRight(leaveGap)
        }
        leaveRow.add(quietWord("Quit", tip = "Ctrl Q") {
            onClose()
            Gdx.app.exit()
        })
        content.addActor(leaveRow)

        addActor(content)
    }

    private fun reliefWay(
        name: String,
        artPath: String,
        fallback: String,
        size: Float,
        beside: Boolean,
        binding: KeyboardBinding = KeyboardBinding.None,
        tip: String? = null,
        action: () -> Unit,
    ): Table {
        val drawable = InterfaceArt.icon(artPath) ?: ImageGetter.getDrawable(fallback)
        val icon = Image(drawable, Scaling.fit)
        val label = HudStyle.label(name, if (beside) 20f else 17f, HudStyle.woodText, medium = beside)
        val row = Table().apply {
            touchable = Touchable.enabled
            if (beside) {
                left()
                add(icon).size(p(size)).padRight(p(14f))
                add(label).left()
            } else {
                center()
                add(icon).size(p(size)).padBottom(p(7f)).row()
                add(label).center()
            }
            if (binding == KeyboardBinding.None) onActivation(UncivSound.Paper) { action() }
            else onActivation(UncivSound.Paper, binding) { action() }
            addListener(object : InputListener() {
                override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                    label.color = Color.WHITE
                    icon.color = Color.valueOf("#fff7e2")
                }
                override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                    label.color = HudStyle.woodText
                    icon.color = Color.WHITE
                }
            })
        }
        if (tip != null) hover(row, tip)
        return row
    }

    private fun quietWord(
        name: String,
        binding: KeyboardBinding = KeyboardBinding.None,
        tip: String? = null,
        action: () -> Unit,
    ): Actor {
        val label = HudStyle.label(name, 17f, HudStyle.woodQuiet).apply {
            touchable = Touchable.enabled
            if (binding == KeyboardBinding.None) onActivation(UncivSound.Paper) { action() }
            else onActivation(UncivSound.Paper, binding) { action() }
            addListener(object : InputListener() {
                override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                    color = Color.WHITE
                }
                override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                    color = HudStyle.woodQuiet
                }
            })
        }
        if (tip != null) hover(label, tip)
        return label
    }
}
