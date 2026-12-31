package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Button
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.Scaling
import com.unciv.Constants
import com.unciv.GUI
import com.unciv.UncivGame
import com.unciv.models.UncivSound
import com.unciv.models.metadata.GameSettings
import com.unciv.models.metadata.GameSettings.AutomaticPromotions
import com.unciv.models.metadata.GameSettings.MapQuality3D
import com.unciv.models.metadata.GameSettings.ScreenSize
import com.unciv.models.metadata.LocaleCode
import com.unciv.models.tilesets.TileSetCache
import com.unciv.models.translations.CompletionPercentage
import com.unciv.models.translations.fillPlaceholders
import com.unciv.models.translations.tr
import com.unciv.ui.audio.MusicTrackChooserFlags
import com.unciv.ui.audio.SoundPlayer
import com.unciv.ui.components.fonts.DiacriticSupport
import com.unciv.ui.components.input.KeyCharAndCode
import com.unciv.ui.components.input.KeyboardBinding
import com.unciv.ui.components.input.keyShortcuts
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.popups.options.OptionsPopup
import com.unciv.ui.popups.options.OptionsPopupPages
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.utils.Display
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Full-screen walnut Options desk matching prototype/screens/options.js and options pages,
 * and prototype/pictures/options*.jpg.
 */
internal class OptionsDesk(
    private val screen: BaseScreen,
    private val popup: OptionsPopup,
    initialPage: OptionsPopupPages,
    private val onClose: () -> Unit,
    private val onOpenAllSettings: () -> Unit,
) : Table(), Disposable {

    enum class Tab { Display, Sound, Game, Keys, Language }

    private val game = screen.game
    private val settings = game.settings
    private val defaults = GameSettings()
    private val pictures = Pictures()

    private var activeTab: Tab = mapPage(initialPage)
    private var showMore = false
    private var focusedId: String? = null
    private var keysGroup = "map"
    private var ctrlHeld = false
    private var waitingBinding: KeySlot? = null
    private var hoveredKeySlot: KeySlot? = null
    private var hoveredLanguage: String? = null
    private var currentTrackName: String = ""

    private var meaningTitleLabel: com.badlogic.gdx.scenes.scene2d.ui.Label? = null
    private var meaningBodyLabel: com.badlogic.gdx.scenes.scene2d.ui.Label? = null
    private var previewHolder: Group? = null
    private var langTitleLabel: com.badlogic.gdx.scenes.scene2d.ui.Label? = null
    private var langSubLabel: com.badlogic.gdx.scenes.scene2d.ui.Label? = null

    private fun p(points: Float) = HudStyle.points(points)
    private fun yTop(containerH: Float, topPts: Float, heightPts: Float = 0f) =
        containerH - p(topPts + heightPts)

    init {
        setFillParent(true)
        game.musicController.onChange { info ->
            currentTrackName = info.toString()
        }

        keyShortcuts.add(KeyCharAndCode.ESC) {
            when {
                waitingBinding != null -> {
                    waitingBinding = null
                    rebuild()
                }
                showMore -> {
                    showMore = false
                    focusedId = null
                    rebuild()
                }
                ctrlHeld -> {
                    ctrlHeld = false
                    rebuild()
                }
                else -> finishAndClose()
            }
        }
        keyShortcuts.add(KeyCharAndCode.BACK) { finishAndClose() }

        // Key-capture listener when rebinding a keyboard key
        addListener(object : InputListener() {
            override fun keyDown(event: InputEvent?, keycode: Int): Boolean {
                val target = waitingBinding ?: return false
                if (keycode == Input.Keys.CONTROL_LEFT || keycode == Input.Keys.CONTROL_RIGHT ||
                    keycode == Input.Keys.SHIFT_LEFT || keycode == Input.Keys.SHIFT_RIGHT ||
                    keycode == Input.Keys.ALT_LEFT || keycode == Input.Keys.ALT_RIGHT
                ) return true
                if (keycode == Input.Keys.ESCAPE) {
                    waitingBinding = null
                    rebuild()
                    return true
                }
                val newKey = if (ctrlHeld) KeyCharAndCode.ctrlFromCode(keycode) else KeyCharAndCode(keycode)
                settings.keyBindings[target.binding] = newKey
                settings.save()
                waitingBinding = null
                rebuild()
                return true
            }
        })

        rebuild()
    }

    private fun mapPage(page: OptionsPopupPages): Tab = when (page) {
        OptionsPopupPages.Display, OptionsPopupPages.Interface -> Tab.Display
        OptionsPopupPages.Sound -> Tab.Sound
        OptionsPopupPages.Gameplay, OptionsPopupPages.Automation -> Tab.Game
        OptionsPopupPages.Keys -> Tab.Keys
        OptionsPopupPages.Language -> Tab.Language
        else -> Tab.Display
    }

    private fun finishAndClose() {
        settings.save()
        onClose()
    }

    private fun rebuild() {
        clearChildren()
        meaningTitleLabel = null
        meaningBodyLabel = null

        val tabs = Keys(
            listOf("Display", "Sound", "Game", "Keys", "Language"),
            selected = activeTab.ordinal,
        ) { idx ->
            activeTab = Tab.entries[idx]
            showMore = false
            focusedId = null
            waitingBinding = null
            ctrlHeld = false
            hoveredKeySlot = null
            hoveredLanguage = null
            rebuild()
        }

        val desk = Screen("Options", Material.Walnut, keys = tabs, strip = null, onClose = ::finishAndClose)
        desk.contents.pad(0f)
        desk.contents.clip = true

        val containerW = (screen.stage.width - p(48f)).coerceAtLeast(p(1200f))
        val containerH = (screen.stage.height - p(56f + 3f + 42f)).coerceAtLeast(p(660f))
        val wPts = containerW / p(1f)
        val layer = Group().apply {
            isTransform = false
            setSize(containerW, containerH)
        }

        when (activeTab) {
            Tab.Display -> buildDisplayPage(layer, wPts, containerH)
            Tab.Sound -> buildSoundPage(layer, wPts, containerH)
            Tab.Game -> buildGamePage(layer, wPts, containerH)
            Tab.Keys -> buildKeysPage(layer, wPts, containerH)
            Tab.Language -> buildLanguagePage(layer, wPts, containerH)
        }

        desk.contents.add(layer).grow()
        add(desk).grow()
    }

    // -------------------------------------------------------------------------
    // Shared Option Metadata & Meaning Block
    // -------------------------------------------------------------------------

    companion object {
        private data class OptionMeta(val title: String, val desc: String)

        private val optionMeta = mapOf(
            "animate" to OptionMeta("Animate the map", "Moving water, smoke, birds and units that do not stand still."),
            "quality" to OptionMeta("Quality", "Shadows, water, edges and everything that grows. Choose a lower one if the map does not move smoothly."),
            "size" to OptionMeta("Size of everything", "Larger is easier to read, smaller leaves more room for the map."),
            "text" to OptionMeta("Size of text", "Makes only the text larger or smaller."),
            "window" to OptionMeta("Window", "Whether the game fills the whole screen or runs in a window."),
            "yields" to OptionMeta("Yields", "Shows the food, production and gold of each tile."),
            "worked" to OptionMeta("Citizens", "Marks tiles your citizens work on."),
            "res" to OptionMeta("Resources", "Shows icons for resources and improvements."),
            "icons" to OptionMeta("Unit icons", "Lower it to see more of the map behind the icons of units."),
            "fastFights" to OptionMeta("Fast fights", "Shortens attacks, for long wars."),
            "minimap" to OptionMeta("Minimap", "The small map in the corner. Drag its corner to resize it."),
            "improvementIcons" to OptionMeta("Icons of improvements", "Also for those that can be seen as models."),
            "zoomButtons" to OptionMeta("Zoom buttons", "For playing without a mouse wheel."),
            "continuous" to OptionMeta("Continuous rendering", "Draws new pictures all the time, even while nothing moves. Smoother, but the graphics card gets warmer."),
            "alternative" to OptionMeta("Alternative rendering", "Another way to draw the interface. On some devices it is faster."),
            "pixel" to OptionMeta("Improvements on the flat map", "Draws farms, mines and other improvements. When off, only icons show them."),
            "tiles" to OptionMeta("Pictures of the flat map", "The 3D map and small tile pictures use some of them too."),
            "figures" to OptionMeta("Units on the flat map", "Without pictures, units are only shown as icons."),

            "music" to OptionMeta("Music", "At 0, no music is played."),
            "effects" to OptionMeta("Effects", "Clicks, movement and fights."),
            "cities" to OptionMeta("Cities", "What can be heard while looking at a city."),
            "voices" to OptionMeta("Leader voices", "What leaders say when you meet them. Needs a mod with voices."),
            "pause" to OptionMeta("Pause between tracks", "Seconds of silence after each piece of music."),

            "idle" to OptionMeta("Check for idle units", "Units that still need orders are pointed out before the turn can end."),
            "cycle" to OptionMeta("Go to the next unit", "Selects the next idle unit as soon as the current one has nothing left to do."),
            "confirm" to OptionMeta("Ask before next turn", "Prevents ending a turn by accident."),
            "single" to OptionMeta("Move with a single click", "A unit moves at once when you choose a tile it can reach this turn. When off, you confirm the move with a button."),
            "sites" to OptionMeta("Good places for cities", "Marks them while a Settler is selected."),
            "roads" to OptionMeta("Workers build roads", "Automated workers connect your cities. When off, they only build roads you order."),
            "autosave" to OptionMeta("Turns between autosaves", "How often the game is saved by itself."),
            "hold" to OptionMeta("Move by holding the mouse", "Holding the mouse button on a tile sends the selected unit there."),
            "near" to OptionMeta("Nearest idle unit first", "The next unit is the closest one, so the view moves around less."),
            "arrows" to OptionMeta("Movement arrows", "Arrows show where units have moved and where they are going."),
            "circles" to OptionMeta("Circles for movement", "Marks the tiles a unit can reach with circles instead of coloring them."),
            "production" to OptionMeta("Cities choose production", "Cities choose what to build next when they have nothing left to do."),
            "specialists" to OptionMeta("New cities use specialists", "New cities decide by themselves which citizens work as specialists."),
            "bombard" to OptionMeta("Cities shoot by themselves", "At the end of the turn, cities that have not attacked shoot at an enemy in range."),
            "replace" to OptionMeta("Workers replace improvements", "Automated workers may tear down an improvement to build a better one."),
            "forests" to OptionMeta("Workers keep forests", "Keeps forests, jungles and marshes."),
            "start" to OptionMeta("Automated units move first", "They move before you do. When off, they move when you end your turn."),
            "upgrade" to OptionMeta("Automated units upgrade", "They spend your gold on upgrades."),
            "trade" to OptionMeta("Trade offers by amount", "Lists what there is most of first. When off, offers are sorted by name."),
            "tutorials" to OptionMeta("Tutorials", "Explains things when they come up for the first time, and lists tasks to try."),
            "promotions" to OptionMeta("Choose promotions", "Which units pick their promotions without asking you."),

            "edge" to OptionMeta("Move the map at the edges", "The map moves when the mouse touches the edge of the screen."),
            "pan" to OptionMeta("Speed of the map", "How fast keys and the edges of the screen move the map."),
            "zoom" to OptionMeta("How far to zoom out", "How much of the world can be seen at once. Far out, large maps need a fast computer."),
            "long" to OptionMeta("Long press", "After how many seconds holding counts as a long press."),
            "double" to OptionMeta("Double click", "Two clicks within this time are a double click."),
        )
    }

    private fun focusOption(id: String) {
        focusedId = id
        val meta = optionMeta[id] ?: return
        meaningTitleLabel?.setText(meta.title.tr(hideIcons = true))
        meaningBodyLabel?.setText(meta.desc.tr(hideIcons = true))
    }

    private fun attachFocusHover(actor: Actor, id: String) {
        actor.addListener(object : InputListener() {
            override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                focusOption(id)
            }
        })
    }

    private fun addMeaning(layer: Group, defaultId: String, rightX: Float, rightW: Float, topPts: Float, containerH: Float) {
        val id = focusedId ?: defaultId
        val meta = optionMeta[id] ?: OptionMeta("", "")
        val title = HudStyle.label(meta.title, 25f, HudStyle.woodText, medium = true).apply {
            setBounds(p(rightX + 8f), yTop(containerH, topPts, 34f), p(rightW - 16f), p(34f))
        }
        val body = HudStyle.label(meta.desc, 18f, HudStyle.woodQuiet).apply {
            wrap = true
            setAlignment(Align.topLeft)
            setBounds(p(rightX + 8f), yTop(containerH, topPts + 40f, 120f), p(rightW - 16f), p(120f))
        }
        meaningTitleLabel = title
        meaningBodyLabel = body
        layer.addActor(title)
        layer.addActor(body)
    }

    private fun addLowButtons(
        layer: Group,
        wPts: Float,
        containerH: Float,
        changed: Boolean,
        onReset: () -> Unit,
        hasMore: Boolean = false,
        showAllSettings: Boolean = false,
    ) {
        val row = Table().apply { right() }
        if (showAllSettings) {
            row.add(Key("All settings", KeyTone.Dark) { onOpenAllSettings() }).height(p(40f)).padRight(p(12f))
        }
        row.add(
            Key("Reset", KeyTone.Dark, reason = if (!changed) "Nothing here has been changed".tr() else null) {
                onReset()
                settings.save()
                rebuild()
            }
        ).height(p(40f)).padRight(if (hasMore) p(12f) else 0f)
        if (hasMore) {
            row.add(Key(if (showMore) "The main ones" else "More", KeyTone.Dark) {
                showMore = !showMore
                focusedId = null
                rebuild()
            }).height(p(40f))
        }
        row.pack()
        row.setPosition(p(wPts - 36f) - row.width, yTop(containerH, 720f, 40f))
        layer.addActor(row)
    }

    private fun groove(boardH: Float, topPts: Float, widthPts: Float): Image =
        ImageGetter.getDot(Color.valueOf("#9c8353aa")).apply {
            touchable = Touchable.disabled
            setBounds(p(30f), p(boardH - topPts - 2.5f), p(widthPts - 60f), p(2.5f))
        }

    private fun switchControl(
        id: String,
        cxPts: Float,
        topPts: Float,
        boardH: Float,
        on: Boolean,
        large: Boolean = false,
        wPts: Float = 158f,
        onChange: (Boolean) -> Unit,
    ): Table {
        val meta = optionMeta[id]!!
        val batW = if (large) 98f else 69f
        val batH = if (large) 141f else 99f
        val tbl = Table().apply {
            top().center()
            touchable = Touchable.enabled
            val img = Image(
                InterfaceArt.icon(if (on) "outside/toggle-on" else "outside/toggle-off") ?: ImageGetter.getWhiteDotDrawable(),
                Scaling.fit,
            )
            add(img).size(p(batW), p(batH)).padBottom(p(5f)).row()
            add(
                HudStyle.label(meta.title, if (large) 18.5f else 15.5f, if (on) HudStyle.woodText else HudStyle.woodQuiet, medium = true).apply {
                    wrap = true
                    setAlignment(Align.center)
                }
            ).width(p(wPts))
            onActivation(UncivSound.Paper) {
                focusedId = id
                onChange(!on)
                settings.save()
                rebuild()
            }
            attachFocusHover(this, id)
            setBounds(p(cxPts - wPts / 2f), p(boardH - topPts - (batH + 46f)), p(wPts), p(batH + 46f))
        }
        return tbl
    }

    private fun railControl(
        id: String,
        xPts: Float,
        topPts: Float,
        wPts: Float,
        boardH: Float,
        value: Float,
        minVal: Float,
        maxVal: Float,
        step: Float = 1f,
        stops: List<String>? = null,
        say: ((Float) -> String)? = null,
        onChange: (Float) -> Unit,
    ): Group {
        val meta = optionMeta[id]!!
        val hPts = if (stops != null) 78f else 58f
        val g = Group().apply {
            isTransform = false
            setBounds(p(xPts), p(boardH - topPts - hPts), p(wPts), p(hPts))
        }
        attachFocusHover(g, id)
        g.addActor(HudStyle.label(meta.title, 16.5f, HudStyle.woodText, medium = true).apply {
            setBounds(0f, p(hPts - 22f), p(wPts * 0.72f), p(22f))
        })
        val valueLabel = if (say != null) {
            HudStyle.label(say(value), 16.5f, HudStyle.woodText, medium = true, translate = false).apply {
                setAlignment(Align.right)
                setBounds(p(wPts * 0.65f), p(hPts - 22f), p(wPts * 0.35f), p(22f))
            }.also { g.addActor(it) }
        } else null

        val slider = RailControls.slider(value, minVal, maxVal, step, stops?.size ?: 0) { v ->
            focusedId = id
            valueLabel?.setText(say?.invoke(v) ?: "")
            onChange(v)
            settings.save()
        }.apply {
            setBounds(0f, p(if (stops != null) 22f else 4f), p(wPts), p(28f))
        }
        g.addActor(slider)

        if (stops != null && stops.size > 1) {
            val activeIdx = value.roundToInt().coerceIn(0, stops.lastIndex)
            for ((i, word) in stops.withIndex()) {
                val lbl = HudStyle.label(word, 14f, if (i == activeIdx) HudStyle.woodText else HudStyle.woodQuiet, medium = i == activeIdx)
                lbl.pack()
                val cx = p(wPts) * i / (stops.size - 1)
                val lx = (cx - lbl.width / 2f).coerceIn(0f, (p(wPts) - lbl.width).coerceAtLeast(0f))
                lbl.setPosition(lx, 0f)
                g.addActor(lbl)
            }
        }
        return g
    }

    private fun choiceControl(
        id: String,
        xPts: Float,
        topPts: Float,
        boardH: Float,
        labels: List<String>,
        selectedIndex: Int,
        onChange: (Int) -> Unit,
    ): Group {
        val meta = optionMeta[id]!!
        val g = Group().apply {
            isTransform = false
            setBounds(p(xPts), p(boardH - topPts - 68f), p(560f), p(68f))
        }
        attachFocusHover(g, id)
        g.addActor(HudStyle.label(meta.title, 16.5f, HudStyle.woodText, medium = true).apply {
            setBounds(0f, p(46f), p(540f), p(22f))
        })
        val keys = Keys(labels, selected = selectedIndex.coerceIn(0, max(0, labels.lastIndex))) { idx ->
            focusedId = id
            onChange(idx)
            settings.save()
            rebuild()
        }.apply { setPosition(0f, 0f) }
        g.addActor(keys)
        return g
    }

    private fun framedPreview(path: String, rightX: Float, rightW: Float, topPts: Float, containerH: Float, overlay: Actor? = null): Stack {
        val hPts = (rightW * 437f / 776f).coerceAtMost(437f)
        val stack = Stack().apply {
            setBounds(p(rightX), yTop(containerH, topPts, hPts), p(rightW), p(hPts))
        }
        val inner = Table().apply { clip() }
        val tex = pictures[path]
        val drawable = tex?.let { TextureRegionDrawable(TextureRegion(it)) } ?: ImageGetter.getDrawable("OtherIcons/World")
        inner.add(Image(drawable, Scaling.fill)).grow().pad(p(2f))
        stack.add(inner)
        if (overlay != null) stack.add(overlay)
        stack.add(Image(prototypePatch("picture") ?: PanelShape.BannerEdge.create()).apply {
            touchable = Touchable.disabled
        })
        return stack
    }

    // -------------------------------------------------------------------------
    // Tab 1: Display (options.jpg)
    // -------------------------------------------------------------------------

    private fun buildDisplayPage(layer: Group, wPts: Float, containerH: Float) {
        val boardW = 684f
        val boardH = 734f
        val board = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
            pad(0f)
            setBounds(p(36f), yTop(containerH, 32f, boardH), p(boardW), p(boardH))
        }
        val bg = Group().apply { isTransform = false; setSize(p(boardW), p(boardH)) }

        if (!showMore) {
            bg.addActor(switchControl("animate", 142f, 36f, boardH, settings.animateWorldMap3D, large = true, wPts = 180f) {
                settings.animateWorldMap3D = it
                GUI.setUpdateWorldOnNextRender()
            })
            val qualities = MapQuality3D.entries
            bg.addActor(
                railControl(
                    "quality", 320f, 74f, 304f, boardH,
                    value = qualities.indexOf(settings.worldMap3DQuality).toFloat(),
                    minVal = 0f, maxVal = qualities.lastIndex.toFloat(),
                    stops = qualities.map { it.name },
                ) { v ->
                    settings.worldMap3DQuality = qualities[v.roundToInt().coerceIn(0, qualities.lastIndex)]
                    settings.mustChooseMapQuality3D = false
                    rebuild()
                }
            )
            bg.addActor(groove(boardH, 246f, boardW))

            // Prototype size order: Tiny (smallest UI = FullHD) .. Huge (largest UI = Tiny)
            val uiSizes = listOf(
                ScreenSize.FullHD, ScreenSize.Huge, ScreenSize.Large,
                ScreenSize.Medium, ScreenSize.Small, ScreenSize.Tiny,
            )
            val sizeLabels = listOf("Tiny", "Small", "Medium", "Large", "Larger", "Huge")
            val curSizeIdx = uiSizes.indexOf(settings.screenSize).let { if (it < 0) 2 else it }
            bg.addActor(
                railControl(
                    "size", 56f, 284f, 568f, boardH,
                    value = curSizeIdx.toFloat(),
                    minVal = 0f, maxVal = uiSizes.lastIndex.toFloat(),
                    stops = sizeLabels,
                ) { v ->
                    val chosen = uiSizes[v.roundToInt().coerceIn(0, uiSizes.lastIndex)]
                    if (chosen != settings.screenSize) {
                        settings.screenSize = chosen
                        settings.save()
                        popup.reloadWorldAndOptions()
                    }
                }
            )
            bg.addActor(
                railControl(
                    "text", 56f, 420f, 568f, boardH,
                    value = (settings.fontSizeMultiplier * 100f).roundToInt().toFloat(),
                    minVal = 70f, maxVal = 150f, step = 5f,
                    say = { "${it.roundToInt()} %" },
                ) { v ->
                    settings.fontSizeMultiplier = (v / 100f).coerceIn(0.7f, 1.5f)
                }
            )
            bg.addActor(groove(boardH, 534f, boardW))

            val preferredOrder = listOf("Fullscreen", "Windowed", "Borderless")
            val modes = Display.getScreenModes().values.sortedBy { m ->
                val idx = preferredOrder.indexOfFirst { it.equals(m.toString(), ignoreCase = true) }
                if (idx < 0) 99 else idx
            }
            val curModeIdx = modes.indexOfFirst { it.getId() == settings.screenMode }.coerceAtLeast(0)
            if (modes.isNotEmpty()) {
                bg.addActor(choiceControl("window", 56f, 586f, boardH, modes.map { it.toString() }, curModeIdx) { idx ->
                    val m = modes[idx]
                    settings.screenMode = m.getId()
                    settings.refreshWindowSize()
                    Display.setScreenMode(m.getId(), settings)
                })
            }
        } else {
            // More Display page: 3 show discs + Unit icons rail + levers + tileset/unitset
            fun signDisc(id: String, iconName: String, cxPts: Float, on: Boolean, setter: (Boolean) -> Unit): Table {
                val meta = optionMeta[id]!!
                return Table().apply {
                    top().center()
                    touchable = Touchable.enabled
                    val discName = if (on) "show-$iconName-on" else "show-$iconName-off"
                    add(Disc(discName, 72f, "OtherIcons/World")).size(p(72f)).padBottom(p(8f)).row()
                    add(HudStyle.label(meta.title, 15.5f, if (on) HudStyle.woodText else HudStyle.woodQuiet, medium = true))
                    onActivation(UncivSound.Paper) {
                        focusedId = id
                        setter(!on)
                        settings.save()
                        GUI.setUpdateWorldOnNextRender()
                        rebuild()
                    }
                    attachFocusHover(this, id)
                    setBounds(p(cxPts - 55f), p(boardH - 38f - 104f), p(110f), p(104f))
                }
            }
            bg.addActor(signDisc("yields", "yields", 88f, settings.showTileYields) { settings.showTileYields = it })
            bg.addActor(signDisc("worked", "worked", 206f, settings.showWorkedTiles) { settings.showWorkedTiles = it })
            bg.addActor(signDisc("res", "res", 324f, settings.showResourcesAndImprovements) { settings.showResourcesAndImprovements = it })
            bg.addActor(
                railControl(
                    "icons", 420f, 52f, 204f, boardH,
                    value = (settings.unitIconOpacity * 10f).roundToInt().toFloat(),
                    minVal = 0f, maxVal = 10f, step = 1f,
                    say = { "${it.roundToInt() * 10} %" },
                ) { v ->
                    settings.unitIconOpacity = (v / 10f).coerceIn(0f, 1f)
                    GUI.setUpdateWorldOnNextRender()
                }
            )
            bg.addActor(groove(boardH, 178f, boardW))
            bg.addActor(switchControl("fastFights", 93f, 202f, boardH, settings.fastCombat3D) { settings.fastCombat3D = it })
            bg.addActor(switchControl("minimap", 258f, 202f, boardH, settings.showMinimap) { settings.showMinimap = it; GUI.setUpdateWorldOnNextRender() })
            bg.addActor(switchControl("improvementIcons", 423f, 202f, boardH, settings.showImprovementIcons3D) { settings.showImprovementIcons3D = it; GUI.setUpdateWorldOnNextRender() })
            bg.addActor(switchControl("zoomButtons", 588f, 202f, boardH, settings.showZoomButtons) { settings.showZoomButtons = it; GUI.setUpdateWorldOnNextRender() })
            bg.addActor(groove(boardH, 372f, boardW))
            bg.addActor(switchControl("continuous", 125f, 394f, boardH, settings.continuousRendering, wPts = 190f) {
                settings.continuousRendering = it
                Gdx.graphics.isContinuousRendering = it
            })
            bg.addActor(switchControl("alternative", 341f, 394f, boardH, settings.isAlternativeRenderingEnabled(), wPts = 190f) {
                settings.alternativeRendering = it
                popup.reloadWorldAndOptions()
            })
            bg.addActor(switchControl("pixel", 557f, 394f, boardH, settings.showPixelImprovements, wPts = 190f) {
                settings.showPixelImprovements = it
                GUI.setUpdateWorldOnNextRender()
            })
            bg.addActor(groove(boardH, 564f, boardW))
            val tileSets = ImageGetter.getAvailableTilesets().toList().take(3)
            if (tileSets.isNotEmpty()) {
                bg.addActor(choiceControl("tiles", 48f, 600f, boardH, tileSets, tileSets.indexOf(settings.tileSet).coerceAtLeast(0)) { idx ->
                    settings.tileSet = tileSets[idx]
                    TileSetCache.assembleTileSetConfigs(ImageGetter.ruleset.mods)
                    popup.reloadWorldAndOptions()
                })
            }
            val unitSets = listOf("None") + ImageGetter.getAvailableUnitsets().toList().take(2)
            val curUnitIdx = if (settings.unitSet == null) 0 else unitSets.indexOf(settings.unitSet).coerceAtLeast(0)
            bg.addActor(choiceControl("figures", 410f, 600f, boardH, unitSets, curUnitIdx) { idx ->
                settings.unitSet = if (idx == 0) null else unitSets[idx]
                TileSetCache.assembleTileSetConfigs(ImageGetter.ruleset.mods)
                popup.reloadWorldAndOptions()
            })
        }

        board.addActor(bg)
        layer.addActor(board)

        val rx = 744f
        val rw = (wPts - rx - 32f).coerceAtLeast(420f)
        layer.addActor(framedPreview("outside/views/america.jpg", rx, rw, 32f, containerH))
        addMeaning(layer, if (showMore) "yields" else "animate", rx, rw, 496f, containerH)

        val changed = settings.animateWorldMap3D != defaults.animateWorldMap3D ||
            settings.worldMap3DQuality != defaults.worldMap3DQuality ||
            settings.fontSizeMultiplier != defaults.fontSizeMultiplier ||
            settings.showTileYields != defaults.showTileYields ||
            settings.showWorkedTiles != defaults.showWorkedTiles ||
            settings.showResourcesAndImprovements != defaults.showResourcesAndImprovements ||
            settings.fastCombat3D != defaults.fastCombat3D ||
            settings.showMinimap != defaults.showMinimap
        addLowButtons(layer, wPts, containerH, changed, onReset = {
            settings.animateWorldMap3D = defaults.animateWorldMap3D
            settings.worldMap3DQuality = defaults.worldMap3DQuality
            settings.fontSizeMultiplier = defaults.fontSizeMultiplier
            settings.showTileYields = defaults.showTileYields
            settings.showWorkedTiles = defaults.showWorkedTiles
            settings.showResourcesAndImprovements = defaults.showResourcesAndImprovements
            settings.unitIconOpacity = defaults.unitIconOpacity
            settings.fastCombat3D = defaults.fastCombat3D
            settings.showMinimap = defaults.showMinimap
            settings.showImprovementIcons3D = defaults.showImprovementIcons3D
            settings.showZoomButtons = defaults.showZoomButtons
            settings.continuousRendering = defaults.continuousRendering
            settings.showPixelImprovements = defaults.showPixelImprovements
            GUI.setUpdateWorldOnNextRender()
        }, hasMore = true, showAllSettings = showMore)
    }

    // -------------------------------------------------------------------------
    // Tab 2: Sound (options-sound.jpg) — Brass Rotary Dials!
    // -------------------------------------------------------------------------

    private inner class RotaryDial(
        private val id: String,
        private val sizePts: Float,
        initialValue: Float, // 0..1
        private val off: Boolean = false,
        private val onChange: (Float) -> Unit,
        private val onRelease: (() -> Unit)? = null,
    ) : Group() {
        private var value: Float = if (off) 0f else initialValue.coerceIn(0f, 1f)
        private val dialTex = pictures["outside/dial.png"]
        private val knobTex = pictures["outside/knob.png"]
        private val dot = ImageGetter.getWhiteDotDrawable()
        private val lightArc = Color.valueOf("#8fd3fa")
        private val darkArc = Color.valueOf("#3f9fd6")
        private val trackDark = Color.valueOf("#05080c")
        private val markColor = Color.valueOf("#f0e6cf")
        private val vertices = FloatArray(64 * 20)
        private val colorBuf = Color()

        init {
            isTransform = false
            val s = p(sizePts)
            setSize(s, s + p(30f))
            touchable = Touchable.enabled
            attachFocusHover(this, id)

            val meta = optionMeta[id]!!
            addActor(
                HudStyle.label(meta.title, if (sizePts > 240f) 21f else 18f, if (off) HudStyle.woodQuiet else HudStyle.woodText, medium = true).apply {
                    setAlignment(Align.center)
                    setBounds(-p(24f), 0f, s + p(48f), p(26f))
                }
            )

            if (!off) {
                addListener(object : InputListener() {
                    private fun updateFromPointer(px: Float, py: Float) {
                        val cx = s / 2f
                        val cy = p(30f) + s / 2f
                        // Angle clockwise from 12 o'clock (-135..+135 deg)
                        val deg = atan2((px - cx).toDouble(), (py - cy).toDouble()).toFloat() * MathUtils.radiansToDegrees
                        val clamped = deg.coerceIn(-135f, 135f)
                        value = ((clamped + 135f) / 270f).coerceIn(0f, 1f)
                        focusedId = id
                        focusOption(id)
                        onChange(value)
                    }

                    override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
                        updateFromPointer(x, y)
                        return true
                    }

                    override fun touchDragged(event: InputEvent?, x: Float, y: Float, pointer: Int) {
                        updateFromPointer(x, y)
                    }

                    override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                        settings.save()
                        onRelease?.invoke()
                    }

                    override fun scrolled(event: InputEvent?, x: Float, y: Float, amountX: Float, amountY: Float): Boolean {
                        value = (value - amountY * 0.05f).coerceIn(0f, 1f)
                        focusedId = id
                        focusOption(id)
                        onChange(value)
                        settings.save()
                        return true
                    }
                })
            }
        }

        override fun draw(batch: Batch, parentAlpha: Float) {
            val s = p(sizePts)
            val dialX = x
            val dialY = y + p(30f)
            val cx = dialX + s / 2f
            val cy = dialY + s / 2f
            val packed = batch.packedColor
            val dim = if (off) 0.55f else 1f

            // Outer tick dial plate
            dialTex?.let { tex ->
                batch.setColor(dim, dim, dim, parentAlpha)
                batch.draw(tex, dialX, dialY, s, s)
            }

            // Lit blue 270° arc ring (from -135° clockwise to +135° from top)
            val segments = 54
            val innerR = s * 0.278f
            val outerR = s * 0.316f
            val litCount = ceil(value * segments).toInt()
            val dotRegion = dot.region
            for (i in 0 until segments) {
                val a0 = (225f - i * (270f / segments)) * MathUtils.degreesToRadians
                val a1 = (225f - (i + 1) * (270f / segments)) * MathUtils.degreesToRadians
                val c = if (i < litCount) {
                    colorBuf.set(darkArc).lerp(lightArc, i.toFloat() / max(1, segments - 1))
                } else trackDark
                val cFloat = Color.toFloatBits(c.r * dim, c.g * dim, c.b * dim, parentAlpha)
                val o = i * 20
                val c0 = cos(a0); val s0 = sin(a0)
                val c1 = cos(a1); val s1 = sin(a1)
                vertices[o] = cx + c0 * innerR; vertices[o + 1] = cy + s0 * innerR; vertices[o + 2] = cFloat; vertices[o + 3] = dotRegion.u; vertices[o + 4] = dotRegion.v
                vertices[o + 5] = cx + c0 * outerR; vertices[o + 6] = cy + s0 * outerR; vertices[o + 7] = cFloat; vertices[o + 8] = dotRegion.u2; vertices[o + 9] = dotRegion.v
                vertices[o + 10] = cx + c1 * outerR; vertices[o + 11] = cy + s1 * outerR; vertices[o + 12] = cFloat; vertices[o + 13] = dotRegion.u2; vertices[o + 14] = dotRegion.v2
                vertices[o + 15] = cx + c1 * innerR; vertices[o + 16] = cy + s1 * innerR; vertices[o + 17] = cFloat; vertices[o + 18] = dotRegion.u; vertices[o + 19] = dotRegion.v2
            }
            batch.setColor(Color.WHITE)
            batch.draw(dotRegion.texture, vertices, 0, segments * 20)

            // Brass knob body
            knobTex?.let { tex ->
                val ks = s * 0.50f
                batch.setColor(dim, dim, dim, parentAlpha)
                batch.draw(tex, cx - ks / 2f, cy - ks / 2f, ks, ks)
            }

            // Rotating ivory pointer mark on knob
            val angleDeg = value * 270f - 135f // clockwise from top
            val mw = p(5f)
            val mh = s * 0.12f
            batch.setColor(markColor.r * dim, markColor.g * dim, markColor.b * dim, parentAlpha)
            batch.draw(
                dot.region,
                cx - mw / 2f,
                cy + s * 0.10f,
                mw / 2f,
                -s * 0.10f,
                mw,
                mh,
                1f,
                1f,
                -angleDeg,
            )

            batch.packedColor = packed
            super.draw(batch, parentAlpha)
        }
    }

    private fun buildSoundPage(layer: Group, wPts: Float, containerH: Float) {
        val boardW = 684f
        val boardH = 734f
        val board = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
            pad(0f)
            setBounds(p(36f), yTop(containerH, 32f, boardH), p(boardW), p(boardH))
        }
        val bg = Group().apply { isTransform = false; setSize(p(boardW), p(boardH)) }
        val music = game.musicController
        val hasVoices = music.isVoicesAvailable()

        bg.addActor(
            RotaryDial("music", 292f, settings.musicVolume, onChange = { v ->
                settings.musicVolume = v
                music.setVolume(v)
            }).apply { setPosition(p(214f - 146f), p(boardH - 194f - 146f - 30f)) }
        )
        bg.addActor(
            RotaryDial("effects", 188f, settings.soundEffectsVolume, onChange = { v ->
                settings.soundEffectsVolume = v
            }, onRelease = {
                SoundPlayer.play(UncivSound.Click)
            }).apply { setPosition(p(526f - 94f), p(boardH - 138f - 94f - 30f)) }
        )
        bg.addActor(
            RotaryDial("cities", 188f, settings.citySoundsVolume, onChange = { v ->
                settings.citySoundsVolume = v
            }).apply { setPosition(p(526f - 94f), p(boardH - 386f - 94f - 30f)) }
        )
        bg.addActor(
            RotaryDial("voices", 104f, settings.voicesVolume, off = !hasVoices, onChange = { v ->
                settings.voicesVolume = v
            }).apply { setPosition(p(214f - 52f), p(boardH - 446f - 52f - 30f)) }
        )

        bg.addActor(groove(boardH, 552f, boardW))
        bg.addActor(
            railControl(
                "pause", 56f, 604f, 568f, boardH,
                value = settings.pauseBetweenTracks.toFloat(),
                minVal = 0f, maxVal = 60f, step = 1f,
                say = { "${it.roundToInt()} ${"seconds".tr()}" },
            ) { v ->
                settings.pauseBetweenTracks = v.roundToInt()
            }
        )
        board.addActor(bg)
        layer.addActor(board)

        val rx = 744f
        val rw = (wPts - rx - 32f).coerceAtLeast(420f)
        val previewImg = when (focusedId) {
            "effects" -> "outside/views/soldiers.jpg"
            "cities" -> "outside/views/greece.jpg"
            else -> "moments/nile.jpg"
        }
        layer.addActor(framedPreview(previewImg, rx, rw, 32f, containerH))

        // Overlapping track Nameplate + Pause/Play & Next Track reliefs
        val trackRow = Table().apply { center() }
        val playing = music.isPlaying()
        val trackText = when {
            !music.isMusicAvailable() -> "No music".tr()
            !playing -> "Paused".tr()
            currentTrackName.isNotBlank() -> currentTrackName
            else -> "Playing".tr()
        }
        val trackPlate = Table().apply {
            background = prototypePatch("nameplate") ?: PanelShape.Paper.create()
            pad(0f)
            val screw = InterfaceArt.icon("pieces/screw")
            if (screw != null) add(Image(screw)).size(p(9f)).padLeft(p(10f))
            add(HudStyle.label(trackText, 20f, HudStyle.boneText, medium = true, translate = false).apply {
                setAlignment(Align.center)
                setEllipsis(true)
            }).growX().minWidth(0f).pad(0f, p(8f), 0f, p(8f))
            if (screw != null) add(Image(screw)).size(p(9f)).padRight(p(10f))
        }
        trackRow.add(trackPlate).size(p(348f), p(50f)).padRight(p(10f))
        val pauseIcon = InterfaceArt.icon(if (playing || !music.isMusicAvailable()) "relief/other/Pause" else "relief/other/ForwardArrow")
            ?: ImageGetter.getDrawable("OtherIcons/Pause")
        val pauseBtn = Image(pauseIcon, Scaling.fit).apply {
            touchable = Touchable.enabled
            onActivation(UncivSound.Paper) {
                if (music.isPlaying()) music.pause() else music.resume()
                rebuild()
            }
            hover(this, if (playing) "Pause" else "Go on")
        }
        val nextIcon = InterfaceArt.icon("relief/other/ForwardArrow") ?: ImageGetter.getDrawable("OtherIcons/ForwardArrow")
        val nextBtn = Image(nextIcon, Scaling.fit).apply {
            touchable = Touchable.enabled
            onActivation(UncivSound.Paper) {
                music.chooseTrack(flags = MusicTrackChooserFlags.none)
                rebuild()
            }
            hover(this, "Next piece")
        }
        trackRow.add(pauseBtn).size(p(50f)).padRight(p(10f))
        trackRow.add(nextBtn).size(p(50f))
        trackRow.pack()
        trackRow.setPosition(p(rx + rw / 2f) - trackRow.width / 2f, yTop(containerH, 436f, 52f))
        layer.addActor(trackRow)

        addMeaning(layer, "music", rx, rw, 528f, containerH)
        val changed = settings.musicVolume != defaults.musicVolume ||
            settings.soundEffectsVolume != defaults.soundEffectsVolume ||
            settings.citySoundsVolume != defaults.citySoundsVolume ||
            settings.voicesVolume != defaults.voicesVolume ||
            settings.pauseBetweenTracks != defaults.pauseBetweenTracks
        addLowButtons(layer, wPts, containerH, changed, onReset = {
            settings.musicVolume = defaults.musicVolume
            settings.soundEffectsVolume = defaults.soundEffectsVolume
            settings.citySoundsVolume = defaults.citySoundsVolume
            settings.voicesVolume = defaults.voicesVolume
            settings.pauseBetweenTracks = defaults.pauseBetweenTracks
            music.setVolume(settings.musicVolume)
        })
    }

    // -------------------------------------------------------------------------
    // Tab 3: Game (options-game.jpg)
    // -------------------------------------------------------------------------

    private fun buildGamePage(layer: Group, wPts: Float, containerH: Float) {
        val boardW = 684f
        val boardH = 734f
        val board = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
            pad(0f)
            setBounds(p(36f), yTop(containerH, 32f, boardH), p(boardW), p(boardH))
        }
        val bg = Group().apply { isTransform = false; setSize(p(boardW), p(boardH)) }

        val autoTurns = listOf(1, 2, 5, 10, 20, 50, 100)
        if (!showMore) {
            bg.addActor(switchControl("idle", 125f, 40f, boardH, settings.checkForDueUnits, large = true, wPts = 196f) { settings.checkForDueUnits = it; GUI.setUpdateWorldOnNextRender() })
            bg.addActor(switchControl("cycle", 341f, 40f, boardH, settings.autoUnitCycle, large = true, wPts = 196f) { settings.autoUnitCycle = it })
            bg.addActor(switchControl("confirm", 557f, 40f, boardH, settings.confirmNextTurn, large = true, wPts = 196f) { settings.confirmNextTurn = it })
            bg.addActor(groove(boardH, 262f, boardW))
            bg.addActor(switchControl("single", 125f, 290f, boardH, settings.singleTapMove, large = true, wPts = 148f) { settings.singleTapMove = it })
            bg.addActor(switchControl("sites", 341f, 290f, boardH, settings.showSettlersSuggestedCityLocations, large = true, wPts = 196f) { settings.showSettlersSuggestedCityLocations = it; GUI.setUpdateWorldOnNextRender() })
            bg.addActor(switchControl("roads", 557f, 290f, boardH, settings.autoBuildingRoads, large = true, wPts = 196f) { settings.autoBuildingRoads = it })
            bg.addActor(groove(boardH, 512f, boardW))
            val curAutoIdx = autoTurns.indexOfFirst { it >= settings.turnsBetweenAutosaves }.let { if (it < 0) autoTurns.lastIndex else it }
            bg.addActor(
                railControl(
                    "autosave", 56f, 562f, 568f, boardH,
                    value = curAutoIdx.toFloat(),
                    minVal = 0f, maxVal = autoTurns.lastIndex.toFloat(),
                    stops = autoTurns.map { it.toString() },
                ) { v ->
                    settings.turnsBetweenAutosaves = autoTurns[v.roundToInt().coerceIn(0, autoTurns.lastIndex)]
                    rebuild()
                }
            )
        } else {
            val rows: List<List<Triple<String, Boolean, (Boolean) -> Unit>>> = listOf(
                listOf(
                    Triple("hold", settings.longTapMove) { settings.longTapMove = it },
                    Triple("near", settings.alternateUnitCycleOrder) { settings.alternateUnitCycleOrder = it },
                    Triple("arrows", settings.showUnitMovements) { settings.showUnitMovements = it; GUI.setUpdateWorldOnNextRender() },
                    Triple("circles", settings.useCirclesToIndicateMovableTiles) { settings.useCirclesToIndicateMovableTiles = it; GUI.setUpdateWorldOnNextRender() },
                ),
                listOf(
                    Triple("production", settings.autoAssignCityProduction) { settings.autoAssignCityProduction = it },
                    Triple("specialists", settings.autoAssignSpecialistsInNewCities) { settings.autoAssignSpecialistsInNewCities = it },
                    Triple("bombard", settings.citiesAutoBombardAtEndOfTurn) { settings.citiesAutoBombardAtEndOfTurn = it },
                    Triple("replace", settings.automatedWorkersReplaceImprovements) { settings.automatedWorkersReplaceImprovements = it },
                ),
                listOf(
                    Triple("forests", settings.stopAutomatedWorkersRemoveVegetation) { settings.stopAutomatedWorkersRemoveVegetation = it },
                    Triple("start", settings.automatedUnitsMoveOnTurnStart) { settings.automatedUnitsMoveOnTurnStart = it },
                    Triple("upgrade", settings.automatedUnitsCanUpgrade) { settings.automatedUnitsCanUpgrade = it },
                    Triple("trade", settings.orderTradeOffersByAmount) { settings.orderTradeOffersByAmount = it },
                ),
            )
            for ((k, list) in rows.withIndex()) {
                for ((i, item) in list.withIndex()) {
                    bg.addActor(switchControl(item.first, 93f + i * 165f, 28f + k * 182f, boardH, item.second, onChange = item.third))
                }
                bg.addActor(groove(boardH, 196f + k * 182f, boardW))
            }
            bg.addActor(switchControl("tutorials", 93f, 576f, boardH, settings.showTutorials) { settings.showTutorials = it })
            val promoChoices = listOf(AutomaticPromotions.ForAllUnits, AutomaticPromotions.ForAutomatedUnits, AutomaticPromotions.Off)
            val promoIdx = promoChoices.indexOf(settings.automaticPromotions).coerceAtLeast(2)
            bg.addActor(choiceControl("promotions", 216f, 608f, boardH, listOf("For all units", "For automated units", "Off"), promoIdx) { idx ->
                settings.automaticPromotions = promoChoices[idx]
            })
        }
        board.addActor(bg)
        layer.addActor(board)

        val rx = 744f
        val rw = (wPts - rx - 32f).coerceAtLeast(420f)
        val previewH = (rw * 437f / 776f).coerceAtMost(437f)
        val gameOverlay = Group().apply {
            isTransform = false
            touchable = Touchable.disabled
            setSize(p(rw), p(previewH))
            if (settings.checkForDueUnits) {
                val badge = Table().apply {
                    background = keyFace(KeyTone.Blue)
                    add(HudStyle.label("UNIT NEEDS ORDERS", 13.5f, HudStyle.text, medium = true)).pad(p(4f), p(12f), p(5f), p(12f))
                    pack()
                }
                badge.setPosition(p(rw) - badge.width - p(18f), p(134f))
                addActor(badge)
                val dialTex = pictures["clock/alert.png"]
                if (dialTex != null) {
                    addActor(Image(TextureRegionDrawable(TextureRegion(dialTex)), Scaling.fit).apply {
                        setBounds(p(rw - 144f), p(12f), p(126f), p(126f))
                    })
                }
            }
        }
        layer.addActor(framedPreview("outside/views/america.jpg", rx, rw, 32f, containerH, overlay = gameOverlay))
        addMeaning(layer, if (showMore) "hold" else "idle", rx, rw, 496f, containerH)

        val changed = settings.checkForDueUnits != defaults.checkForDueUnits ||
            settings.autoUnitCycle != defaults.autoUnitCycle ||
            settings.confirmNextTurn != defaults.confirmNextTurn ||
            settings.singleTapMove != defaults.singleTapMove ||
            settings.showSettlersSuggestedCityLocations != defaults.showSettlersSuggestedCityLocations ||
            settings.autoBuildingRoads != defaults.autoBuildingRoads ||
            settings.turnsBetweenAutosaves != defaults.turnsBetweenAutosaves
        addLowButtons(layer, wPts, containerH, changed, onReset = {
            settings.checkForDueUnits = defaults.checkForDueUnits
            settings.autoUnitCycle = defaults.autoUnitCycle
            settings.confirmNextTurn = defaults.confirmNextTurn
            settings.singleTapMove = defaults.singleTapMove
            settings.showSettlersSuggestedCityLocations = defaults.showSettlersSuggestedCityLocations
            settings.autoBuildingRoads = defaults.autoBuildingRoads
            settings.turnsBetweenAutosaves = defaults.turnsBetweenAutosaves
            settings.longTapMove = defaults.longTapMove
            settings.alternateUnitCycleOrder = defaults.alternateUnitCycleOrder
            settings.showUnitMovements = defaults.showUnitMovements
            settings.useCirclesToIndicateMovableTiles = defaults.useCirclesToIndicateMovableTiles
            settings.autoAssignCityProduction = defaults.autoAssignCityProduction
            settings.autoAssignSpecialistsInNewCities = defaults.autoAssignSpecialistsInNewCities
            settings.citiesAutoBombardAtEndOfTurn = defaults.citiesAutoBombardAtEndOfTurn
            settings.automatedWorkersReplaceImprovements = defaults.automatedWorkersReplaceImprovements
            settings.stopAutomatedWorkersRemoveVegetation = defaults.stopAutomatedWorkersRemoveVegetation
            settings.automatedUnitsMoveOnTurnStart = defaults.automatedUnitsMoveOnTurnStart
            settings.automatedUnitsCanUpgrade = defaults.automatedUnitsCanUpgrade
            settings.orderTradeOffersByAmount = defaults.orderTradeOffersByAmount
            settings.showTutorials = defaults.showTutorials
            settings.automaticPromotions = defaults.automaticPromotions
        }, hasMore = true, showAllSettings = showMore)
    }

    // -------------------------------------------------------------------------
    // Tab 4: Keys & Mouse (options-keys.jpg)
    // -------------------------------------------------------------------------

    private data class KeySlot(val binding: KeyboardBinding, val shortWord: String)
    private data class KeyCap(val label: String, val wUnits: Float, val xUnits: Float, val yRow: Int, val isSide: Boolean = false)

    private fun buildKeyCaps(): List<KeyCap> {
        val out = ArrayList<KeyCap>()
        val rows: List<List<Pair<String?, Float>>> = listOf(
            listOf("Esc" to 1f, null to 1f, "F1" to 1f, "F2" to 1f, "F3" to 1f, "F4" to 1f, "F5" to 1f, "F6" to 1f, "F7" to 1f, "F8" to 1f, "F9" to 1f, "F10" to 1f, "F11" to 1f, "F12" to 1f),
            listOf("`" to 1f, "1" to 1f, "2" to 1f, "3" to 1f, "4" to 1f, "5" to 1f, "6" to 1f, "7" to 1f, "8" to 1f, "9" to 1f, "0" to 1f, "-" to 1f, "=" to 1f, "Bksp" to 2f),
            listOf("Tab" to 1.5f, "Q" to 1f, "W" to 1f, "E" to 1f, "R" to 1f, "T" to 1f, "Y" to 1f, "U" to 1f, "I" to 1f, "O" to 1f, "P" to 1f, "[" to 1f, "]" to 1f, "\\" to 1.5f),
            listOf("Caps" to 1.8f, "A" to 1f, "S" to 1f, "D" to 1f, "F" to 1f, "G" to 1f, "H" to 1f, "J" to 1f, "K" to 1f, "L" to 1f, ";" to 1f, "'" to 1f, "Enter" to 2.2f),
            listOf("Shift" to 2.4f, "Z" to 1f, "X" to 1f, "C" to 1f, "V" to 1f, "B" to 1f, "N" to 1f, "M" to 1f, "," to 1f, "." to 1f, "/" to 1f, "Shift" to 2.6f),
            listOf("Ctrl" to 1.6f, "Alt" to 1.4f, "Space" to 8f, "Alt" to 1.4f, "Ctrl" to 2.6f),
        )
        for ((y, row) in rows.withIndex()) {
            var x = 0f
            for ((name, w) in row) {
                if (name == null) { x += w; continue }
                val fGap = if (y == 0 && x > 5f) (if (x > 9f) 1f else 0.5f) else 0f
                out.add(KeyCap(name, w, x + fGap, y))
                x += w
            }
        }
        val side = listOf(
            Triple("Home", 0f, 1), Triple("PgUp", 1f, 1),
            Triple("Del", 0f, 2), Triple("PgDn", 1f, 2),
            Triple("↑", 1f, 4), Triple("←", 0f, 5), Triple("↓", 1f, 5), Triple("→", 2f, 5),
        )
        for ((name, sx, sy) in side) out.add(KeyCap(name, 1f, sx, sy, isSide = true))
        return out
    }

    private fun keyCapNameOf(k: KeyCharAndCode): Pair<Boolean, String> {
        val isCtrl = k.code == Input.Keys.UNKNOWN && k.char.code in 1..26
        val base = when {
            isCtrl -> ('A' + (k.char.code - 1)).toString()
            k == KeyCharAndCode.ESC || k == KeyCharAndCode.BACK -> "Esc"
            k == KeyCharAndCode.SPACE -> "Space"
            k == KeyCharAndCode.RETURN -> "Enter"
            k == KeyCharAndCode.TAB -> "Tab"
            k == KeyCharAndCode.DEL -> "Del"
            k.code == Input.Keys.BACKSPACE -> "Bksp"
            k.code == Input.Keys.UP -> "↑"
            k.code == Input.Keys.DOWN -> "↓"
            k.code == Input.Keys.LEFT -> "←"
            k.code == Input.Keys.RIGHT -> "→"
            k.code == Input.Keys.HOME -> "Home"
            k.code == Input.Keys.PAGE_UP -> "PgUp"
            k.code == Input.Keys.PAGE_DOWN -> "PgDn"
            k.code in Input.Keys.F1..Input.Keys.F12 -> "F${k.code - Input.Keys.F1 + 1}"
            k.char != Char.MIN_VALUE -> k.char.uppercaseChar().toString()
            k.code != Input.Keys.UNKNOWN -> Input.Keys.toString(k.code)
            else -> ""
        }
        return isCtrl to base
    }

    private fun slotsForGroup(group: String): List<KeySlot> {
        val categories = when (group) {
            "units" -> setOf(KeyboardBinding.Category.UnitActions)
            "city" -> setOf(KeyboardBinding.Category.CityScreen)
            else -> setOf(
                KeyboardBinding.Category.WorldScreen,
                KeyboardBinding.Category.MapPanning,
                KeyboardBinding.Category.None,
            )
        }
        val shortWords = mapOf(
            KeyboardBinding.Civilopedia to "Pedia",
            KeyboardBinding.EmpireOverviewTrades to "Trades",
            KeyboardBinding.EmpireOverviewUnits to "Units",
            KeyboardBinding.EmpireOverviewPolitics to "Politics",
            KeyboardBinding.SocialPolicies to "Policies",
            KeyboardBinding.TechnologyTree to "Research",
            KeyboardBinding.EmpireOverviewNotifications to "News",
            KeyboardBinding.VictoryScreen to "Victory",
            KeyboardBinding.EmpireOverviewStats to "Statistics",
            KeyboardBinding.EmpireOverviewResources to "Resources",
            KeyboardBinding.QuickSave to "Quick save",
            KeyboardBinding.QuickLoad to "Quick load",
            KeyboardBinding.PanUp to "Up",
            KeyboardBinding.PanLeft to "Left",
            KeyboardBinding.PanDown to "Down",
            KeyboardBinding.PanRight to "Right",
            KeyboardBinding.PanUpAlternate to "Up",
            KeyboardBinding.PanLeftAlternate to "Left",
            KeyboardBinding.PanDownAlternate to "Down",
            KeyboardBinding.PanRightAlternate to "Right",
            KeyboardBinding.Menu to "Menu",
            KeyboardBinding.NextTurn to "Next turn",
            KeyboardBinding.NextTurnAlternate to "Next turn",
            KeyboardBinding.EmpireOverview to "Empire",
            KeyboardBinding.PrevIdleButton to "Back",
            KeyboardBinding.NextIdleButton to "Next",
            KeyboardBinding.Cycle to "Cycle",
            KeyboardBinding.RotateMapLeft to "Turn left",
            KeyboardBinding.RotateMapRight to "Turn right",
            KeyboardBinding.ResetMapRotation to "North up",
            KeyboardBinding.ViewCapitalCity to "Capital",
            KeyboardBinding.DeselectOrQuit to "Back",
            KeyboardBinding.SaveGame to "Save",
            KeyboardBinding.LoadGame to "Load",
            KeyboardBinding.Options to "Options",
            KeyboardBinding.ToggleResourceDisplay to "Resources",
            KeyboardBinding.ToggleYieldDisplay to "Yields",
            KeyboardBinding.ToggleUI to "Interface",
            KeyboardBinding.Undo to "Undo",
            KeyboardBinding.NewGame to "New game",
            KeyboardBinding.QuitGame to "Quit",
            KeyboardBinding.MusicPlayer to "Music",
            KeyboardBinding.AutoPlay to "AutoPlay",
        )
        return KeyboardBinding.entries
            .filter { !it.hidden && it.category in categories && it != KeyboardBinding.DeveloperConsole }
            .map { binding ->
                val shortWord = shortWords[binding]?.tr(hideIcons = true)
                    ?: binding.label.tr(hideIcons = true)
                        .replace("Overview", "").replace("Screen", "").replace("button", "")
                        .trim().take(12)
                KeySlot(binding, shortWord)
            }
    }

    private fun buildKeysPage(layer: Group, wPts: Float, containerH: Float) {
        val subNames = listOf("map" to "Map", "units" to "Units", "city" to "City", "mouse" to "Mouse")
        val subIdx = subNames.indexOfFirst { it.first == keysGroup }.coerceAtLeast(0)
        val subTabs = Keys(subNames.map { it.second }, selected = subIdx) { idx ->
            keysGroup = subNames[idx].first
            ctrlHeld = false
            waitingBinding = null
            hoveredKeySlot = null
            focusedId = null
            rebuild()
        }.apply {
            setPosition(p(if (keysGroup == "mouse") 36f else 24f), yTop(containerH, 16f, 38f))
        }
        layer.addActor(subTabs)

        if (keysGroup == "mouse") {
            val boardW = 684f
            val boardH = 682f
            val board = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
                pad(0f)
                setBounds(p(36f), yTop(containerH, 84f, boardH), p(boardW), p(boardH))
            }
            val bg = Group().apply { isTransform = false; setSize(p(boardW), p(boardH)) }
            bg.addActor(switchControl("edge", 150f, 36f, boardH, settings.mapAutoScroll, large = true, wPts = 230f) {
                settings.mapAutoScroll = it
                if (GUI.isWorldLoaded()) GUI.getMap().isAutoScrollEnabled = it
            })
            bg.addActor(railControl("pan", 324f, 86f, 300f, boardH, settings.mapPanningSpeed, 1f, 25f, 1f, say = { it.roundToInt().toString() }) {
                settings.mapPanningSpeed = it
                if (GUI.isWorldLoaded()) GUI.getMap().mapPanningSpeed = it
            })
            bg.addActor(groove(boardH, 248f, boardW))
            bg.addActor(railControl("zoom", 56f, 288f, 568f, boardH, settings.maxWorldZoomOut - 2f, 0f, 4f, 1f, stops = listOf("2", "3", "4", "5", "6")) {
                settings.maxWorldZoomOut = it + 2f
                if (GUI.isWorldLoaded()) GUI.getMap().reloadMaxZoom()
                rebuild()
            })
            bg.addActor(groove(boardH, 398f, boardW))
            bg.addActor(railControl("long", 56f, 440f, 568f, boardH, (settings.longPressDelay * 10f).roundToInt().toFloat(), 2f, 40f, 1f, say = { "%.1f %s".format(it / 10f, "seconds".tr()) }) {
                settings.longPressDelay = it / 10f
            })
            bg.addActor(railControl("double", 56f, 550f, 568f, boardH, (settings.multiTapInterval * 100f).roundToInt().toFloat(), 15f, 100f, 5f, say = { "%.2f %s".format(it / 100f, "seconds".tr()) }) {
                settings.multiTapInterval = it / 100f
            })
            board.addActor(bg)
            layer.addActor(board)

            val rx = 744f
            val rw = (wPts - rx - 32f).coerceAtLeast(420f)
            layer.addActor(framedPreview("outside/views/america.jpg", rx, rw, 84f, containerH))
            addMeaning(layer, "edge", rx, rw, 546f, containerH)
            val changed = settings.mapAutoScroll != defaults.mapAutoScroll ||
                settings.mapPanningSpeed != defaults.mapPanningSpeed ||
                settings.maxWorldZoomOut != defaults.maxWorldZoomOut ||
                settings.longPressDelay != defaults.longPressDelay ||
                settings.multiTapInterval != defaults.multiTapInterval
            addLowButtons(layer, wPts, containerH, changed, onReset = {
                settings.mapAutoScroll = defaults.mapAutoScroll
                settings.mapPanningSpeed = defaults.mapPanningSpeed
                settings.maxWorldZoomOut = defaults.maxWorldZoomOut
                settings.longPressDelay = defaults.longPressDelay
                settings.multiTapInterval = defaults.multiTapInterval
            })
            return
        }

        // Physical Keyboard Board (1508 × 528)
        val slots = slotsForGroup(keysGroup)
        val byCap = HashMap<String, KeySlot>()
        var hasCtrlBindings = false
        for (slot in slots) {
            val bound = settings.keyBindings[slot.binding]
            val (isCtrl, capName) = keyCapNameOf(bound)
            if (isCtrl) hasCtrlBindings = true
            if (isCtrl == ctrlHeld && capName.isNotEmpty() && capName !in byCap) {
                byCap[capName] = slot
            }
        }

        val kbW = (wPts - 44f).coerceAtMost(1508f)
        val kbH = 528f
        val unit = ((kbW - 50f) / 18.25f).coerceAtMost(81f)
        val kbBoard = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
            pad(0f)
            setBounds(p((wPts - kbW) / 2f), yTop(containerH, 84f, kbH), p(kbW), p(kbH))
        }
        val kg = Group().apply { isTransform = false; setSize(p(kbW), p(kbH)) }

        for (cap in buildKeyCaps()) {
            val isCtrlKey = cap.label == "Ctrl"
            val slot = if (isCtrlKey) null else byCap[cap.label]
            val isPale = slot != null || (isCtrlKey && ctrlHeld)
            val isWait = slot != null && waitingBinding?.binding == slot.binding

            val cxPts = 16f + if (cap.isSide) 15f * unit + 20f + cap.xUnits * unit else cap.xUnits * unit
            val cyTop = 16f + cap.yRow * unit + (if (cap.yRow > 0) 14f else 0f)
            val cwPts = cap.wUnits * unit - 7f
            val chPts = unit - 7f

            val keyCap = Table().apply {
                background = keyFace(if (isPale) KeyTone.Bone else KeyTone.Dark)
                top().left()
                pad(p(7f), p(10f), p(7f), p(8f))
                val keyColor = when {
                    isPale -> HudStyle.boneText
                    isCtrlKey -> Color.valueOf("#dfe6ea")
                    else -> Color.valueOf("#7f8a92")
                }
                add(HudStyle.label(cap.label, 15.5f, keyColor, medium = isPale, translate = false)).left().row()
                if (slot != null) {
                    add().expandY().row()
                    add(
                        HudStyle.label(slot.shortWord, 12f, Color.valueOf("#4a3d2a"), medium = true, translate = false).apply {
                            wrap = true
                        }
                    ).width(p((cwPts - 14f).coerceAtLeast(38f))).left().bottom()
                }
                if (isWait) color = Color.valueOf("#ffd98a")
                touchable = if (slot != null || isCtrlKey) Touchable.enabled else Touchable.disabled
                setBounds(p(cxPts), p(kbH - cyTop - chPts), p(cwPts), p(chPts))

                if (isCtrlKey) {
                    onActivation(UncivSound.Paper) {
                        ctrlHeld = !ctrlHeld
                        waitingBinding = null
                        rebuild()
                    }
                } else if (slot != null) {
                    onActivation(UncivSound.Paper) {
                        waitingBinding = if (isWait) null else slot
                        rebuild()
                    }
                    addListener(object : InputListener() {
                        override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                            hoveredKeySlot = slot
                        }
                        override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                            if (hoveredKeySlot === slot) hoveredKeySlot = null
                        }
                    })
                }
            }
            kg.addActor(keyCap)
        }
        kbBoard.addActor(kg)
        layer.addActor(kbBoard)

        val shownSlot = waitingBinding ?: hoveredKeySlot
        if (shownSlot != null) {
            val actionName = shownSlot.binding.label.tr(hideIcons = true)
            val plateText = if (waitingBinding != null) {
                "$actionName: ${"press the new key".tr()}"
            } else {
                val (isC, capN) = keyCapNameOf(settings.keyBindings[shownSlot.binding])
                "${if (isC) "Ctrl + " else ""}$capN: $actionName"
            }
            layer.addActor(Nameplate(plateText).apply {
                setBounds(p((wPts - 600f) / 2f), yTop(containerH, 648f, 54f), p(600f), p(54f))
            })
        } else {
            val hint = when {
                ctrlHeld -> "Click Ctrl again for the other keys"
                hasCtrlBindings -> "Click Ctrl for more"
                else -> ""
            }
            if (hint.isNotEmpty()) {
                layer.addActor(HudStyle.label(hint, 17f, HudStyle.woodQuiet).apply {
                    setAlignment(Align.center)
                    setBounds(0f, yTop(containerH, 660f, 26f), p(wPts), p(26f))
                })
            }
        }

        val anyChanged = slots.any { settings.keyBindings[it.binding] != it.binding.defaultKey }
        addLowButtons(layer, wPts, containerH, anyChanged, onReset = {
            for (slot in slots) settings.keyBindings[slot.binding] = slot.binding.defaultKey
            waitingBinding = null
        })
    }

    // -------------------------------------------------------------------------
    // Tab 5: Language (options-language.jpg)
    // -------------------------------------------------------------------------

    private fun buildLanguagePage(layer: Group, wPts: Float, containerH: Float) {
        val diacriticSupport = DiacriticSupport(enabled = true, CharRange.EMPTY, "", "", "")
        val completionMap = game.translations.percentCompleteOfLanguages
        val languages = (completionMap.keys + Constants.english).distinct().sortedBy { it.replace('_', ' ') }
        val chosen = settings.language
        val previewLang = hoveredLanguage ?: chosen

        val boardW = 684f
        val boardH = 734f
        val board = Board(Align.topLeft, Align.topRight, Align.bottomLeft, Align.bottomRight).apply {
            pad(p(20f), p(14f), p(20f), p(14f))
            setBounds(p(36f), yTop(containerH, 32f, boardH), p(boardW), p(boardH))
        }

        // 3-column language grid matching prototype/pictures/options-language.jpg
        val grid = Table().apply { top().left() }
        val cols = 3
        val perCol = ceil(languages.size / cols.toFloat()).toInt().coerceAtLeast(1)
        val colW = (boardW - 44f) / cols
        for (r in 0 until perCol) {
            for (c in 0 until cols) {
                val idx = c * perCol + r
                if (idx >= languages.size) {
                    grid.add().width(p(colW))
                    continue
                }
                val lang = languages[idx]
                val isSelected = lang == chosen
                val rawEndonym = LocaleCode.find(lang)?.endonym?.takeIf { it.isNotBlank() } ?: lang.replace('_', ' ')
                val display = diacriticSupport.remapDiacritics(rawEndonym)
                val rowCell = Table().apply {
                    touchable = Touchable.enabled
                    center().left()
                    if (isSelected) background = keyFace(KeyTone.Bone)
                    val lbl = HudStyle.label(display, 18f, if (isSelected) HudStyle.boneText else HudStyle.woodText, medium = isSelected, translate = false).apply {
                        setEllipsis(true)
                    }
                    add(lbl).growX().minWidth(0f).left().center().pad(p(2f), p(10f), 0f, p(10f))
                    onActivation(UncivSound.Paper) {
                        if (lang != settings.language) {
                            settings.language = lang
                            settings.updateLocaleFromLanguage()
                            game.translations.tryReadTranslationForCurrentLanguage()
                            settings.save()
                            popup.reloadWorldAndOptions()
                        }
                    }
                    addListener(object : InputListener() {
                        override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                            if (!isSelected) lbl.color = Color.WHITE
                            if (hoveredLanguage != lang) {
                                hoveredLanguage = lang
                                updateLanguagePreview(lang, previewHolder, langTitleLabel, langSubLabel, diacriticSupport)
                            }
                        }
                        override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                            if (!isSelected) lbl.color = HudStyle.woodText
                        }
                    })
                }
                grid.add(rowCell).width(p(colW - 10f)).height(p(38f)).padRight(p(10f)).padBottom(p(2f))
            }
            grid.row()
        }
        board.add(Scroll(grid).apply { setFadeScrollBars(true) }).grow()
        layer.addActor(board)

        val rx = 744f
        val rw = (wPts - rx - 32f).coerceAtLeast(420f)
        val previewH = (rw * 437f / 776f).coerceAtMost(437f)
        val previewOverlay = Group().apply {
            isTransform = false
            touchable = Touchable.disabled
            setSize(p(rw), p(previewH))
        }
        previewHolder = previewOverlay
        layer.addActor(framedPreview("outside/views/america.jpg", rx, rw, 32f, containerH, overlay = previewOverlay))

        val titleLbl = HudStyle.label("", 30f, HudStyle.woodText, medium = true, translate = false).apply {
            setBounds(p(rx + 8f), yTop(containerH, 496f, 40f), p(rw - 16f), p(40f))
        }
        val subLbl = HudStyle.label("", 18f, HudStyle.woodQuiet, translate = false).apply {
            wrap = true
            setBounds(p(rx + 8f), yTop(containerH, 542f, 64f), p(rw - 16f), p(64f))
        }
        langTitleLabel = titleLbl
        langSubLabel = subLbl
        layer.addActor(titleLbl)
        layer.addActor(subLbl)

        updateLanguagePreview(previewLang, previewOverlay, titleLbl, subLbl, diacriticSupport)
    }

    private fun updateLanguagePreview(
        lang: String,
        overlay: Group?,
        titleLbl: com.badlogic.gdx.scenes.scene2d.ui.Label?,
        subLbl: com.badlogic.gdx.scenes.scene2d.ui.Label?,
        diacriticSupport: DiacriticSupport,
    ) {
        if (overlay == null) return
        overlay.clearChildren()
        val w = overlay.width
        val h = overlay.height
        fun t(key: String): String = key.tr(lang, hideIcons = true)

        fun snugNote(text: String, blue: Boolean = false) = Table().apply {
            background = keyFace(if (blue) KeyTone.Blue else KeyTone.Dark)
            add(HudStyle.label(text, 17f, HudStyle.text, medium = true, translate = false))
                .pad(p(5f), p(12f), p(6f), p(12f))
            pack()
        }

        val researchNote = snugNote(t("Research")).apply {
            setPosition(p(22f), h - p(26f) - height)
        }
        overlay.addActor(researchNote)

        // Sculpted board-game city plaque matching prototype/pictures/options-language.jpg
        val cityPlaque = Table().apply {
            top().center()
            val defPill = Table().apply {
                background = keyFace(KeyTone.Dark)
                add(HudStyle.label("13", 12f, HudStyle.text, medium = true, translate = false)).pad(p(1f), p(8f), p(2f), p(8f))
            }
            add(defPill).padBottom(p(-4f)).row()
            val bar = Table().apply {
                background = prototypePatch("enamel-blue") ?: keyFace(KeyTone.Blue)
                val popCircle = Stack().apply {
                    add(Image(ImageGetter.getCircleDrawable()).apply { color = Color.valueOf("#a99a7c") })
                    add(Image(ImageGetter.getCircleDrawable()).apply { color = Color.valueOf("#24396b") })
                    add(HudStyle.label("6", 15f, Color.WHITE, medium = true, translate = false).apply { setAlignment(Align.center) })
                }
                add(popCircle).size(p(26f)).padLeft(p(4f)).padRight(p(6f))
                add(HudStyle.label("★ ${t("Washington")}", 15.5f, Color.WHITE, medium = true, translate = false)).padRight(p(8f))
                add(HudStyle.label("4", 12.5f, HudStyle.good, medium = true, translate = false)).padRight(p(8f))
                pad(p(2f), p(4f), p(3f), p(4f))
            }
            add(bar)
            pack()
            setPosition((w - width) / 2f, h - p(18f) - height)
        }
        overlay.addActor(cityPlaque)

        val terrainNote = snugNote("${t("Grassland")}, ${t("Forest")}").apply {
            setPosition(p(22f), p(24f))
        }
        overlay.addActor(terrainNote)

        val btnCol = Table().apply {
            right().bottom()
            add(Key(t("Choose production"), KeyTone.Blue, translate = false) {}).height(p(38f)).padBottom(p(10f)).right().row()
            add(Key(t("Next turn"), KeyTone.Blue, large = true, translate = false) {}).height(p(44f)).right()
            pack()
            setPosition(w - width - p(22f), p(22f))
        }
        overlay.addActor(btnCol)

        val exonym = lang.replace('_', ' ')
        val endonym = LocaleCode.find(lang)?.endonym?.takeIf { it.isNotBlank() }?.let { diacriticSupport.remapDiacritics(it) } ?: exonym
        titleLbl?.setText(endonym)

        val pct = if (lang == Constants.english) 100 else (game.translations.percentCompleteOfLanguages[lang]?.toWholeInt() ?: 100)
        val parts = ArrayList<String>()
        if (exonym != endonym) parts.add(exonym)
        if (pct < 95) parts.add("[pct] % is translated, the rest is in English.".fillPlaceholders(pct.toString()).tr(hideIcons = true))
        subLbl?.setText(parts.joinToString(". "))
    }

    override fun dispose() {
        pictures.dispose()
    }
}
