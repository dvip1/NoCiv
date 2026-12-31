package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.files.FileHandle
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
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.ui.TextField
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.Scaling
import com.unciv.GUI
import com.unciv.UncivGame
import com.unciv.logic.GameInfo
import com.unciv.logic.GameInfoPreview
import com.unciv.logic.files.UncivFiles
import com.unciv.models.UncivSound
import com.unciv.models.ruleset.RulesetCache
import com.unciv.models.ruleset.nation.Nation as RulesetNation
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.components.YearTextUtil
import com.unciv.ui.components.extensions.UncivDateFormat.formatDate
import com.unciv.ui.components.fonts.Fonts
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.popups.AskTextPopup
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.newgamescreen.NewGameScreen
import com.unciv.utils.Concurrency
import com.unciv.utils.launchOnGLThread
import java.util.Date

/**
 * Full-screen walnut shelf Load & Save desk matching prototype/screens/saves.js
 * and prototype/pictures/saves.jpg, saves-empty.jpg, saves-save.jpg.
 */
internal class SavesDesk(
    private val screen: BaseScreen,
    private val savingGame: GameInfo?,
    private val onLoadFile: (FileHandle) -> Unit,
    private val onSaveFile: (FileHandle) -> Unit,
    private val onDeleteFile: (FileHandle) -> Boolean,
    private val onLoadClipboard: () -> Unit,
    private val onLoadCustomLocation: () -> Unit,
    private val onCopyToClipboard: (FileHandle?) -> Unit,
    private val onSaveCustomLocation: (String) -> Unit,
    private val onSelectionSync: (FileHandle?) -> Unit = {},
) : Table(), Disposable {

    private data class SaveMeta(
        val nation: RulesetNation?,
        val civName: String,
        val turn: Int,
        val yearText: String,
        val cities: Int,
        val difficulty: String,
        val speed: String,
        val savedWhen: String,
        val gameId: String = "",
    )

    private enum class AskState { None, Delete, Overwrite }

    private val isSaving = savingGame != null
    private val game = screen.game
    private val pictures = Pictures()
    private var liveMapTexture: Texture? = null

    private var showAutosaves = if (isSaving) false else UncivGame.Current.settings.showAutosaves
    private var searchFilter = ""
    private var files: List<FileHandle> = emptyList()
    private var selectedFile: FileHandle? = null
    private var saveNameText: String = savingGame?.let {
        "[${it.currentPlayer}] - [${it.turns}] turns".tr(hideIcons = true)
    } ?: ""

    private val metaCache = HashMap<String, SaveMeta>()
    private var askState = AskState.None
    private var moreOpen = false
    private var statusMessage = ""
    private var errorText = ""

    private var activeNameField: TextField? = null

    private fun p(points: Float) = HudStyle.points(points)
    private fun yTop(containerH: Float, topPts: Float, heightPts: Float = 0f) =
        containerH - p(topPts + heightPts)

    init {
        setFillParent(true)
        if (savingGame != null) {
            liveMapTexture = WorldPainter.paintLiveMap(
                savingGame,
                savingGame.getCurrentPlayerCivilization(),
                832,
                468,
            )
        } else if (GUI.isWorldLoaded()) {
            val ws = GUI.getWorldScreen()
            liveMapTexture = WorldPainter.paintLiveMap(ws.gameInfo, ws.viewingCiv, 832, 468)
        }

        screen.globalShortcuts.add(KeyCharAndCode.ESC) {
            when {
                moreOpen || askState != AskState.None -> {
                    moreOpen = false
                    askState = AskState.None
                    rebuild()
                }
                else -> game.popScreen()
            }
        }
        screen.globalShortcuts.add(KeyCharAndCode.BACK) { game.popScreen() }

        refreshFiles(keepSelection = false)
    }

    fun showError(message: String) {
        errorText = message
        rebuild()
    }

    fun showStatus(message: String) {
        statusMessage = message
        rebuild()
    }

    fun refreshFiles(keepSelection: Boolean = true) {
        val loaded = game.files.getSaves(showAutosaves)
            .sortedByDescending { it.lastModified() }
            .filter { searchFilter.isBlank() || it.name().contains(searchFilter, ignoreCase = true) }
            .toList()
        files = loaded
        if (!keepSelection || selectedFile == null || files.none { it.path() == selectedFile?.path() }) {
            selectedFile = if (isSaving) null else files.firstOrNull()
        }
        onSelectionSync(selectedFile)
        loadMetadataAsync(files.take(24))
        rebuild()
    }

    private fun loadMetadataAsync(list: List<FileHandle>) {
        val missing = list.filter { it.path() !in metaCache }
        if (missing.isEmpty()) return
        // Read the visible top shelf synchronously so the screen opens populated without flicker or rebuild races.
        for (file in missing.take(6)) {
            readMeta(file)?.let { metaCache[file.path()] = it }
        }
        val remaining = missing.drop(6)
        if (remaining.isEmpty()) return
        Concurrency.run("SavesDeskMeta") {
            val loaded = remaining.mapNotNull { file -> readMeta(file)?.let { file.path() to it } }
            if (loaded.isNotEmpty()) {
                launchOnGLThread {
                    for ((path, meta) in loaded) metaCache[path] = meta
                    if (stage != null) rebuild()
                }
            }
        }
    }

    private fun readMeta(file: FileHandle): SaveMeta? = try {
        val preview: GameInfoPreview = game.files.loadGamePreviewFromFile(file)
        val player = preview.civilizations.firstOrNull { it.isPlayerCivilization() }
        val ruleset = try {
            RulesetCache.getComplexRuleset(preview.gameParameters)
        } catch (_: Throwable) {
            RulesetCache.getVanillaRuleset()
        }
        val nation = player?.let { ruleset.nations[it.civName] }
        val savedDate = friendlyDate(file.lastModified())
        SaveMeta(
            nation = nation,
            civName = player?.civName ?: preview.currentPlayer,
            turn = preview.turns,
            yearText = "",
            cities = -1,
            difficulty = preview.difficulty,
            speed = preview.gameParameters.speed,
            savedWhen = savedDate,
            gameId = preview.gameId,
        )
    } catch (_: Throwable) {
        null
    }

    private fun friendlyDate(millis: Long): String {
        val now = java.util.Calendar.getInstance()
        val then = java.util.Calendar.getInstance().apply { timeInMillis = millis }
        val hhmm = String.format(java.util.Locale.US, "%02d:%02d", then.get(java.util.Calendar.HOUR_OF_DAY), then.get(java.util.Calendar.MINUTE))
        val sameYear = now.get(java.util.Calendar.YEAR) == then.get(java.util.Calendar.YEAR)
        val dayDiff = now.get(java.util.Calendar.DAY_OF_YEAR) - then.get(java.util.Calendar.DAY_OF_YEAR)
        return when {
            sameYear && dayDiff == 0 -> "${"Today".tr()}, $hhmm"
            sameYear && dayDiff == 1 -> "${"Yesterday".tr()}, $hhmm"
            else -> java.text.SimpleDateFormat("d MMMM", java.util.Locale.getDefault()).format(Date(millis))
        }
    }

    private fun playingMeta(): SaveMeta? {
        val gi = savingGame ?: return null
        val civ = gi.getCurrentPlayerCivilization()
        val year = YearTextUtil.toYearText(gi.getYear(), civ.isLongCountDisplay()).tr(hideIcons = true)
        return SaveMeta(
            nation = civ.nation,
            civName = civ.civName,
            turn = gi.turns,
            yearText = year,
            cities = civ.cities.size,
            difficulty = gi.difficulty,
            speed = gi.gameParameters.speed,
            savedWhen = "Now".tr(),
            gameId = gi.gameId,
        )
    }

    private fun rebuild() {
        clearChildren()
        activeNameField = null

        val isEmptyLoad = !isSaving && files.isEmpty() && !showAutosaves && searchFilter.isBlank()
        val title = when {
            isEmptyLoad -> "Saved games"
            isSaving -> "Save game"
            else -> "Load game"
        }

        val desk = Screen(title, Material.Walnut, strip = null, onClose = { game.popScreen() })
        desk.contents.pad(0f)
        desk.contents.clip = true

        val containerW = (screen.stage.width - p(48f)).coerceAtLeast(p(1200f))
        val containerH = (screen.stage.height - p(56f + 3f + 42f)).coerceAtLeast(p(660f))
        val wPts = containerW / p(1f)
        val layer = Group().apply {
            isTransform = false
            setSize(containerW, containerH)
        }

        // Subtle vertical depth shadow on walnut wall
        layer.addActor(BottomGradient(bottomColor = Color(0f, 0f, 0f, 0.35f), heightFraction = 0.42f).apply {
            setBounds(0f, 0f, containerW, containerH)
        })

        val shelfTex = pictures["outside/shelf.png"]
        fun addShelf(topPts: Float) {
            if (shelfTex != null) {
                layer.addActor(Image(TextureRegionDrawable(TextureRegion(shelfTex)), Scaling.stretch).apply {
                    touchable = Touchable.disabled
                    setBounds(0f, yTop(containerH, topPts, 44f), containerW, p(44f))
                })
            }
        }

        val rightX = (wPts - 628f).coerceAtLeast(900f)
        val rightW = (wPts - rightX - 40f).coerceAtLeast(480f)
        val largeW = (rightX - 92f).coerceAtMost(832f).coerceAtLeast(580f)
        val largeH = (largeW * 468f / 832f).coerceAtMost(468f)
        val shelf1Top = 510f
        val shelf2Top = 728f

        if (isEmptyLoad) {
            layer.addActor(buildLargeFrame(null, null, largeW, largeH).apply {
                setPosition(p(44f), yTop(containerH, shelf1Top - largeH + 2f, largeH))
            })
            layer.addActor(Nameplate(" ").apply {
                setBounds(p(rightX), yTop(containerH, 52f, 74f), p(rightW), p(74f))
            })
            layer.addActor(HudStyle.label("No saved games yet", 24f, HudStyle.woodText, medium = true).apply {
                setBounds(p(rightX), yTop(containerH, 182f, 34f), p(rightW), p(34f))
            })
            layer.addActor(HudStyle.label("Save a game and it appears here.", 17f, HudStyle.woodQuiet).apply {
                setBounds(p(rightX), yTop(containerH, 224f, 26f), p(rightW), p(26f))
            })
            layer.addActor(Key("New game", KeyTone.Blue, large = true) {
                game.pushScreen { NewGameScreen() }
            }.apply {
                setBounds(p(rightX + rightW - 180f), yTop(containerH, 424f, 46f), p(180f), p(46f))
            })
            addShelf(shelf1Top)
            addShelf(shelf2Top)
            if (game.files.getSaves(true).any()) {
                addDrawer(layer, wPts, containerH)
            }
            desk.contents.add(layer).grow()
            add(desk).grow()
            return
        }

        val activeMeta = if (isSaving) playingMeta() else selectedFile?.let { metaCache[it.path()] }
        val activeFile = selectedFile

        // Upper framed picture sitting on shelf 1
        layer.addActor(buildLargeFrame(activeFile, activeMeta, largeW, largeH).apply {
            setPosition(p(44f), yTop(containerH, shelf1Top - largeH + 2f, largeH))
        })
        addShelf(shelf1Top)

        // Brass Nameplate (static on Load, editable engraved TextField on Save)
        if (isSaving) {
            val plate = buildEditableNameplate(rightW).apply {
                setBounds(p(rightX), yTop(containerH, 52f, 74f), p(rightW), p(74f))
            }
            layer.addActor(plate)
        } else {
            val displayName = activeFile?.name() ?: " "
            val plate = buildLargeNameplate(displayName).apply {
                setBounds(p(rightX), yTop(containerH, 52f, 74f), p(rightW), p(74f))
            }
            layer.addActor(plate)
        }

        // About block
        if (activeMeta != null) {
            layer.addActor(buildAbout(activeMeta, rightW).apply {
                setBounds(p(rightX), yTop(containerH, 172f, 124f), p(rightW), p(124f))
            })
        } else if (activeFile != null) {
            layer.addActor(HudStyle.label("Loading...", 18f, HudStyle.woodQuiet).apply {
                setBounds(p(rightX), yTop(containerH, 184f, 28f), p(rightW), p(28f))
            })
        } else if (!isSaving && showAutosaves && files.isEmpty()) {
            layer.addActor(HudStyle.label("No autosaves yet.", 20f, HudStyle.woodQuiet).apply {
                setBounds(p(rightX), yTop(containerH, 184f, 32f), p(rightW), p(32f))
            })
        }

        if (errorText.isNotEmpty()) {
            layer.addActor(HudStyle.label(errorText, 15.5f, HudStyle.bad, translate = false).apply {
                wrap = true
                setBounds(p(rightX), yTop(containerH, 316f, 60f), p(rightW), p(60f))
            })
        } else if (statusMessage.isNotEmpty()) {
            layer.addActor(HudStyle.label(statusMessage, 16f, HudStyle.woodQuiet, translate = false).apply {
                setBounds(p(rightX), yTop(containerH, 360f, 26f), p(rightW), p(26f))
            })
        }

        // Right-side action area OR inline Delete / Overwrite confirmation
        val existingOverwrite = if (isSaving) files.firstOrNull { it.name() == saveNameText.trim() } else null
        when (askState) {
            AskState.Delete -> if (activeFile != null) {
                layer.addActor(
                    buildInlineAsk(
                        "Delete “[name]”? It can't be brought back.".fillPlaceholders(activeFile.name()).tr(hideIcons = true),
                        yes = "Delete",
                        no = "Keep it",
                        onYes = {
                            onDeleteFile(activeFile)
                            askState = AskState.None
                            refreshFiles(keepSelection = false)
                        },
                        onNo = {
                            askState = AskState.None
                            rebuild()
                        },
                        widthPts = rightW,
                    ).apply { setBounds(p(rightX), yTop(containerH, 340f, 130f), p(rightW), p(130f)) }
                )
            }
            AskState.Overwrite -> if (existingOverwrite != null) {
                val whenStr = metaCache[existingOverwrite.path()]?.savedWhen ?: Date(existingOverwrite.lastModified()).formatDate()
                layer.addActor(
                    buildInlineAsk(
                        "Replace the game from [date]?".fillPlaceholders(whenStr).tr(hideIcons = true),
                        yes = "Replace",
                        no = "Keep it",
                        onYes = {
                            askState = AskState.None
                            onSaveFile(game.files.getSave(saveNameText.trim()))
                        },
                        onNo = {
                            askState = AskState.None
                            rebuild()
                        },
                        widthPts = rightW,
                    ).apply { setBounds(p(rightX), yTop(containerH, 340f, 130f), p(rightW), p(130f)) }
                )
            }
            AskState.None -> {
                val actionRow = Table().apply {
                    left()
                    setBounds(p(rightX), yTop(containerH, 424f, 48f), p(rightW), p(48f))
                }
                val moreDisc = Disc("more-steel", 42f, "OtherIcons/Options") {
                    moreOpen = !moreOpen
                    rebuild()
                }
                actionRow.add(moreDisc).size(p(42f)).padRight(p(12f))

                if (!isSaving && activeFile != null && !showAutosaves) {
                    val delBtn = Key("Delete", KeyTone.Dark) {
                        moreOpen = false
                        askState = AskState.Delete
                        rebuild()
                    }
                    actionRow.add(delBtn).height(p(42f)).padRight(p(12f))
                }

                if (searchFilter.isNotBlank()) {
                    val clearBtn = Key("All saves", KeyTone.Dark) {
                        searchFilter = ""
                        refreshFiles(keepSelection = false)
                    }
                    actionRow.add(clearBtn).height(p(42f)).padRight(p(12f))
                }

                actionRow.add().growX()

                if (isSaving) {
                    val trimmed = saveNameText.trim()
                    val reason = when {
                        trimmed.isEmpty() -> "It needs a name first".tr()
                        !UncivFiles.isValidFileName(trimmed) -> "The name can't start or end with a space".tr()
                        else -> null
                    }
                    val saveBtnText = if (existingOverwrite != null) "Save over it" else "Save game"
                    val saveBtn = Key(saveBtnText, KeyTone.Blue, large = true, reason = reason) {
                        submitSave()
                    }.apply { name = "saves-primary-action" }
                    actionRow.add(saveBtn).height(p(46f))
                } else {
                    val loadReason = if (activeFile == null) "Select a saved game first".tr() else null
                    val loadBtn = Key("Load game", KeyTone.Blue, large = true, reason = loadReason) {
                        activeFile?.let(onLoadFile)
                    }.apply { name = "saves-primary-action" }
                    actionRow.add(loadBtn).height(p(46f))
                }
                layer.addActor(actionRow)
            }
        }

        // Lower shelf with saved game thumbnails & brass shelfplates
        val shelfAreaW = if (isSaving) wPts - 72f else (wPts - 310f).coerceAtLeast(800f)
        val shelfStrip = buildLowerShelfStrip(shelfAreaW)
        shelfStrip.setBounds(p(36f), yTop(containerH, 576f, 196f), p(shelfAreaW), p(196f))

        addShelf(shelf2Top)
        layer.addActor(shelfStrip)

        // Autosaves drawer (bottom right, Load mode)
        if (!isSaving) {
            addDrawer(layer, wPts, containerH)
        }

        // Floating More walnut board
        if (moreOpen) {
            val items = if (isSaving) {
                listOf(
                    "Save to another folder" to { moreOpen = false; onSaveCustomLocation(saveNameText.trim()) },
                    "Copy this game" to { moreOpen = false; onCopyToClipboard(null); statusMessage = "Copied.".tr(); rebuild() },
                )
            } else {
                buildList {
                    add("Load from another folder" to { moreOpen = false; onLoadCustomLocation() })
                    add("Load copied data" to { moreOpen = false; onLoadClipboard() })
                    if (activeFile != null) {
                        add("Copy this saved game" to { moreOpen = false; onCopyToClipboard(activeFile); statusMessage = "Copied.".tr(); rebuild() })
                    }
                    add("Search saves" to {
                        moreOpen = false
                        AskTextPopup(screen, label = "Search saves", defaultText = searchFilter, validate = { true }) { q ->
                            searchFilter = q.trim()
                            refreshFiles(keepSelection = false)
                        }.open(force = true)
                    })
                }
            }
            val boxH = items.size * 40f + 20f
            val moreBoard = Board().apply {
                pad(p(10f), p(6f), p(10f), p(6f))
                setBounds(p(rightX), yTop(containerH, 412f - boxH, boxH), p(286f), p(boxH))
            }
            for ((labelText, act) in items) {
                val btn = Button(Button.ButtonStyle()).apply {
                    left()
                    val lbl = HudStyle.label(labelText, 16.5f, HudStyle.woodText, medium = true)
                    add(lbl).growX().left().pad(0f, p(12f), 0f, p(12f))
                    onActivation(UncivSound.Paper) { act() }
                    addListener(object : InputListener() {
                        override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                            lbl.color = Color.WHITE
                        }
                        override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                            lbl.color = HudStyle.woodText
                        }
                    })
                }
                moreBoard.add(btn).growX().height(p(38f)).row()
            }
            layer.addActor(moreBoard)
        }

        desk.contents.add(layer).grow()
        add(desk).grow()

        if (isSaving && askState == AskState.None) {
            activeNameField?.let { screen.stage.keyboardFocus = it }
        }
    }

    private fun submitSave() {
        val trimmed = saveNameText.trim()
        if (trimmed.isEmpty() || !UncivFiles.isValidFileName(trimmed)) return
        val target = game.files.getSave(trimmed)
        if (target.exists()) {
            askState = AskState.Overwrite
            rebuild()
        } else {
            onSaveFile(target)
        }
    }

    private var nameplateFont: com.badlogic.gdx.graphics.g2d.BitmapFont? = null

    private fun getNameplateFont(): com.badlogic.gdx.graphics.g2d.BitmapFont {
        nameplateFont?.let { return it }
        val file = com.badlogic.gdx.Gdx.files.internal("interface/font/Jost-Medium.ttf")
        val targetSize = (UncivGame.Current.settings.getFontSize() * 1.15f).toInt().coerceAtLeast(24)
        val created = if (file.exists()) {
            Fonts.fontImplementation.createInterfaceFont(file, targetSize)?.getBitmapFont()
        } else null
        if (created != null) {
            nameplateFont = created
            return created
        }
        return HudStyle.font(medium = true)
    }

    private fun buildLargeNameplate(words: String): Table = Table().apply {
        background = prototypePatch("nameplate") ?: PanelShape.Paper.create()
        pad(0f)
        val screw = InterfaceArt.icon("pieces/screw")
        if (screw != null) add(Image(screw)).size(p(11f)).padLeft(p(14f))
        add(
            HudStyle.label(words.tr(hideIcons = true), 30f, HudStyle.boneText, medium = true, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }
        ).growX().minWidth(0f).center().pad(0f, p(12f), 0f, p(12f))
        if (screw != null) add(Image(screw)).size(p(11f)).padRight(p(14f))
    }

    private fun buildEditableNameplate(widthPts: Float): Table = Table().apply {
        background = prototypePatch("nameplate") ?: PanelShape.Paper.create()
        pad(0f)
        val screw = InterfaceArt.icon("pieces/screw")
        if (screw != null) add(Image(screw)).size(p(11f)).padLeft(p(14f))

        val baseStyle = BaseScreen.skin.get(TextField.TextFieldStyle::class.java)
        val style = TextField.TextFieldStyle(baseStyle).apply {
            font = getNameplateFont()
            fontColor = HudStyle.boneText
            focusedFontColor = HudStyle.boneText
            background = null
            focusedBackground = null
            disabledBackground = null
            cursor = ImageGetter.getWhiteDotDrawable().tint(HudStyle.boneText).apply { minWidth = p(2.5f) }
            selection = ImageGetter.getWhiteDotDrawable().tint(Color(0.25f, 0.20f, 0.14f, 0.28f))
        }
        val field = TextField(saveNameText, style).apply {
            alignment = Align.center
            messageText = "Saved game name".tr()
            textFieldFilter = UncivFiles.fileNameTextFieldFilter()
            setTextFieldListener { tf, c ->
                saveNameText = tf.text
                if (c == '\r' || c == '\n') submitSave()
            }
            cursorPosition = text.length
        }
        activeNameField = field
        add(field).growX().height(p(52f)).pad(0f, p(12f), 0f, p(12f))
        if (screw != null) add(Image(screw)).size(p(11f)).padRight(p(14f))
    }

    private fun buildLargeFrame(file: FileHandle?, meta: SaveMeta?, widthPts: Float, heightPts: Float): Stack {
        val stack = Stack().apply { setSize(p(widthPts), p(heightPts)) }
        val inner = Table().apply { clip() }

        val matchesLiveWorld = isSaving || (liveMapTexture != null && meta != null && GUI.isWorldLoaded() && GUI.getWorldScreen().gameInfo.gameId == meta.gameId)
        val mapDrawable = if (matchesLiveWorld && liveMapTexture != null) {
            TextureRegionDrawable(TextureRegion(liveMapTexture!!))
        } else null

        if (mapDrawable != null) {
            inner.add(Image(mapDrawable, Scaling.fill)).grow().pad(p(2f))
            stack.add(inner)
        } else {
            val leather = materialSurface(Material.BrownLeather)
            if (leather != null) inner.add(Image(leather)).grow().pad(p(2f))
            else inner.add(Image(ImageGetter.getWhiteDotDrawable()).apply { color = Color.valueOf("#201812") }).grow().pad(p(2f))
            stack.add(inner)

            if (meta?.nation != null) {
                val badgeCenter = Table().apply {
                    center()
                    add(Nation(meta.nation, 148f)).size(p(148f)).row()
                    add(HudStyle.label(meta.civName.tr(hideIcons = true), 26f, HudStyle.woodQuiet, medium = true, translate = false))
                        .padTop(p(14f))
                }
                stack.add(badgeCenter)
            }
        }
        stack.add(Image(prototypePatch("picture") ?: PanelShape.BannerEdge.create()).apply {
            touchable = Touchable.disabled
        })
        return stack
    }

    private fun buildAbout(meta: SaveMeta, widthPts: Float): Group {
        val g = Group().apply {
            isTransform = false
            setSize(p(widthPts), p(124f))
        }
        if (meta.nation != null) {
            g.addActor(Nation(meta.nation, 112f).apply {
                setPosition(0f, p(6f))
            })
        }
        g.addActor(
            HudStyle.label("Turn [turn]".fillPlaceholders(meta.turn.toString()).tr(hideIcons = true), 34f, HudStyle.woodText, medium = true, translate = false).apply {
                setBounds(p(138f), p(124f - 46f), p(widthPts - 290f), p(40f))
            }
        )
        val line2 = buildList {
            if (meta.yearText.isNotEmpty()) add(meta.yearText)
            if (meta.cities >= 0) add(if (meta.cities == 1) "1 city".tr() else "[amount] cities".fillPlaceholders(meta.cities.toString()).tr())
            if (isEmpty()) add(meta.civName.tr(hideIcons = true))
        }.joinToString(", ")
        g.addActor(
            HudStyle.label(line2, 19f, HudStyle.woodText, translate = false).apply {
                setEllipsis(true)
                setBounds(p(138f), p(124f - 76f), p(widthPts - 144f), p(26f))
            }
        )
        val line3 = "${meta.difficulty.tr(hideIcons = true)}, ${meta.speed.tr(hideIcons = true)} ${"speed".tr()}"
        g.addActor(
            HudStyle.label(line3, 16.5f, HudStyle.woodQuiet, translate = false).apply {
                setEllipsis(true)
                setBounds(p(138f), p(124f - 102f), p(widthPts - 144f), p(24f))
            }
        )
        g.addActor(
            HudStyle.label(meta.savedWhen, 16.5f, HudStyle.woodQuiet, translate = false).apply {
                setAlignment(Align.right)
                setBounds(p(widthPts - 210f), p(124f - 40f), p(210f), p(24f))
            }
        )
        return g
    }

    private fun buildInlineAsk(
        words: String,
        yes: String,
        no: String,
        onYes: () -> Unit,
        onNo: () -> Unit,
        widthPts: Float,
    ): Table = Table().apply {
        top().left()
        add(HudStyle.label(words, 19f, HudStyle.woodText, medium = true, translate = false).apply { wrap = true })
            .width(p(widthPts)).left().colspan(2).padBottom(p(20f)).row()
        add(Key(yes, KeyTone.Red, large = true, action = onYes)).height(p(46f)).padRight(p(12f)).left()
        add(Key(no, KeyTone.Dark, large = true, action = onNo)).height(p(46f)).left()
        add().growX()
    }

    private fun buildLowerShelfStrip(areaWidthPts: Float): Scroll {
        val heights = intArrayOf(106, 100, 108, 98, 104, 101)
        val pitch = 204f
        val row = Table().apply { left().bottom() }

        for ((index, file) in files.withIndex()) {
            val selected = selectedFile?.path() == file.path()
            val meta = metaCache[file.path()]
            val h = heights[index % heights.size].toFloat()
            val w = (h * 16f / 9f).toInt().toFloat()

            val slot = Group().apply {
                isTransform = false
                setSize(p(pitch), p(192f))
            }

            // Thumbnail standing on shelf edge
            val liftY = if (selected) 56f else 46f
            val thumb = Stack().apply {
                setBounds(p((pitch - w) / 2f), p(liftY), p(w), p(h))
                touchable = Touchable.enabled
                val inner = Table().apply { clip() }
                val matchesLive = liveMapTexture != null && meta != null && GUI.isWorldLoaded() &&
                    GUI.getWorldScreen().gameInfo.gameId == meta.gameId
                if (matchesLive && liveMapTexture != null) {
                    inner.add(Image(TextureRegionDrawable(TextureRegion(liveMapTexture!!)), Scaling.fill)).grow().pad(p(1.5f))
                } else {
                    val leather = materialSurface(Material.BrownLeather)
                    if (leather != null) inner.add(Image(leather)).grow().pad(p(1.5f))
                    else inner.add(Image(ImageGetter.getWhiteDotDrawable()).apply { color = Color.valueOf("#241c15") }).grow().pad(p(1.5f))
                }
                add(inner)
                add(Image(prototypePatch("picture") ?: PanelShape.BannerEdge.create()).apply {
                    touchable = Touchable.disabled
                })
                if (!selected) color = Color(0.84f, 0.84f, 0.84f, 1f)
                onActivation(UncivSound.Paper) { selectSlot(file) }
                if (meta != null) hover(this, "${meta.savedWhen} · Turn ${meta.turn}")
            }
            slot.addActor(thumb)

            if (meta?.nation != null) {
                slot.addActor(Nation(meta.nation, 34f).apply {
                    touchable = Touchable.disabled
                    setPosition(p((pitch - w) / 2f + w - 26f), p(liftY - 4f))
                })
            }

            // Brass shelfplate TextButton with exact filename (for PrototypeLook clickText & readability)
            val plateStyle = TextButton.TextButtonStyle().apply {
                val np = prototypePatch("nameplate") ?: PanelShape.Paper.create()
                up = np
                over = np
                down = np
                font = HudStyle.font(medium = true)
                fontColor = HudStyle.boneText
                overFontColor = HudStyle.boneText
            }
            val plateBtn = TextButton(file.name(), plateStyle).apply {
                label.setFontScale(HudStyle.textSize(14.5f) / Fonts.ORIGINAL_FONT_SIZE)
                label.setEllipsis(true)
                label.setAlignment(Align.center)
                pad(0f, p(16f), 0f, p(16f))
                setBounds(p(12f), p(5f), p(180f), p(33f))
                onActivation(UncivSound.Paper) { selectSlot(file) }
            }
            slot.addActor(plateBtn)
            row.add(slot).size(p(pitch), p(192f))
        }

        return Scroll(row, horizontal = true).apply {
            setFadeScrollBars(true)
            setScrollingDisabled(false, true)
            setSize(p(areaWidthPts), p(196f))
        }
    }

    private fun selectSlot(file: FileHandle) {
        selectedFile = file
        askState = AskState.None
        moreOpen = false
        errorText = ""
        if (isSaving) saveNameText = file.name()
        onSelectionSync(file)
        rebuild()
    }

    private fun addDrawer(layer: Group, wPts: Float, containerH: Float) {
        val drawerTex = pictures["outside/drawer.png"]
        val drawerGroup = Group().apply {
            isTransform = false
            touchable = Touchable.enabled
            val lift = if (showAutosaves) 7f else 0f
            setBounds(p(wPts - 268f), yTop(containerH, 636f + lift, 76f), p(236f), p(76f))
            if (drawerTex != null) {
                addActor(Image(TextureRegionDrawable(TextureRegion(drawerTex)), Scaling.stretch).apply {
                    touchable = Touchable.disabled
                    setBounds(0f, 0f, p(236f), p(76f))
                })
            }
            addActor(
                HudStyle.label(if (showAutosaves) "Your saves" else "Autosaves", 16.5f, HudStyle.boneText, medium = true).apply {
                    setAlignment(Align.center)
                    touchable = Touchable.disabled
                    setBounds(0f, p(76f - 16f - 24f), p(236f), p(24f))
                }
            )
            onActivation(UncivSound.Paper) {
                showAutosaves = !showAutosaves
                UncivGame.Current.settings.showAutosaves = showAutosaves
                askState = AskState.None
                moreOpen = false
                refreshFiles(keepSelection = false)
            }
            hover(this, if (showAutosaves) "Your own saves" else "The game saves by itself every turn")
        }
        layer.addActor(drawerGroup)
    }

    override fun dispose() {
        pictures.dispose()
        liveMapTexture?.dispose()
        liveMapTexture = null
        nameplateFont?.dispose()
        nameplateFont = null
    }
}
