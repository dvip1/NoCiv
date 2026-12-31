package com.unciv.ui.screens.worldscreen.minimap

import com.unciv.ui.screens.worldscreen.hud3d.HudLayout3D
import com.unciv.ui.screens.worldscreen.hud3d.Hud3D
import com.unciv.ui.screens.worldscreen.hud3d.Board
import com.unciv.ui.screens.worldscreen.hud3d.Disc
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle
import com.unciv.ui.screens.worldscreen.hud3d.InterfaceArt
import com.unciv.ui.screens.worldscreen.hud3d.Material
import com.unciv.ui.screens.worldscreen.hud3d.Screen
import com.unciv.ui.screens.worldscreen.hud3d.materialSurface
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.DragListener
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.unciv.GUI
import com.unciv.UncivGame
import com.unciv.logic.civilization.Civilization
import com.unciv.ui.components.InputDisabling
import com.unciv.ui.components.extensions.addInTable
import com.unciv.ui.components.input.onActivation
import com.unciv.ui.components.input.onClick
import com.unciv.ui.components.input.onRightClick
import com.unciv.ui.components.widgets.ScalingTableWrapper
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.basescreen.BaseScreen
import com.unciv.ui.screens.worldscreen.worldmap.WorldMapHolder
import com.unciv.utils.Concurrency
import kotlin.math.roundToInt

class MinimapHolder(val mapHolder: WorldMapHolder) : Table(), Disposable {
    private val worldScreen = mapHolder.worldScreen
    private var minimapSize = Int.MIN_VALUE
    private var maximized = false
    private var lastCutoutSetting = false
    private val shelfArt = lazy { InterfaceArt.openPicture("pieces/minimap.png") }
    private val paper = lazy { InterfaceArt.openPicture("pieces/map-paper.jpg") }
    private var worldMap: Screen? = null
    private var returnToSmallMap: (() -> Unit)? = null
    private val mapOptions = Board()
    private var optionsOpen = false
    private var optionsState: List<Boolean> = emptyList()
    lateinit var minimap: Minimap

    /** Button, next to the minimap, to toggle the unit movement map overlay. */
    val movementsImageButton = MapOverlayToggleButton(
        "TileIcons/MapOverlayToggleMovement",
        getter = { UncivGame.Current.settings.showUnitMovements },
        setter = { UncivGame.Current.settings.showUnitMovements = it }
    )
    /** Button, next to the minimap, to toggle the tile yield map overlay. */
    val yieldImageButton = MapOverlayToggleButton(
        "TileIcons/MapOverlayToggleYields",
        // This is a use in the UI that has little to do with the stat… These buttons have more in common with each other than they do with other uses of getStatIcon().
        getter = { UncivGame.Current.settings.showTileYields },
        setter = { UncivGame.Current.settings.showTileYields = it }
    )
    /** Button, next to the minimap, to toggle the worked tiles map overlay. */
    val populationImageButton = MapOverlayToggleButton(
        "TileIcons/MapOverlayToggleWorkedTiles",
        getter = { UncivGame.Current.settings.showWorkedTiles },
        setter = { UncivGame.Current.settings.showWorkedTiles = it }
    )
    /** Button, next to the minimap, to toggle the resource icons map overlay. */
    val resourceImageButton = MapOverlayToggleButton(
        "TileIcons/MapOverlayToggleResources",
        getter = { UncivGame.Current.settings.run { showResourcesAndImprovements && (showResourceOverlay3D || mapHolder.projection3D == null) } },
        setter = {
            val settings = UncivGame.Current.settings
            // In 3D, there still are small icons without the overlay
            if (mapHolder.projection3D == null) settings.showResourcesAndImprovements = it
            else {
                settings.showResourceOverlay3D = it
                if (it) settings.showResourcesAndImprovements = true
            }
        }
    )
    /** Button, next to the minimap, to toggle the pixel improvements map overlay. */
    val improvementsImageButton = MapOverlayToggleButton(
        "TileIcons/MapOverlayToggleImprovements",
        getter = { UncivGame.Current.settings.showPixelImprovements },
        setter = { UncivGame.Current.settings.showPixelImprovements = it }
    )
    val buttons = listOf(
        movementsImageButton,
        yieldImageButton,
        populationImageButton,
        resourceImageButton,
        improvementsImageButton
    )

    private fun rebuildIfStale(civInfo: Civilization) {
        // For Spectator should not restrict minimap
        val civ: Civilization? = civInfo.takeUnless { worldScreen.selectedGameView.spectatorMode }
        val newMinimapSize = worldScreen.game.settings.minimapSize
        val cutoutSetting = worldScreen.game.settings.androidCutout
        if (newMinimapSize == minimapSize && civ?.exploredRegion?.shouldUpdateMinimap() != true && cutoutSetting == lastCutoutSetting) return
        lastCutoutSetting = cutoutSetting
        minimapSize = newMinimapSize
        maximized = false
        rebuild(civ)
    }

    private fun rebuild(civInfo: Civilization?) {
        this.clear()
        if (worldScreen.usesPrototypeHud) {
            rebuildShelf(civInfo)
            return
        }
        minimap = Minimap(mapHolder, minimapSize, civInfo)
        val wrappedMinimap = getWrappedMinimap()
        if (Hud3D.isActive) add(getToggleIconRow(wrappedMinimap.width)).left().padBottom(5f).row()
        else add(getToggleIcons(wrappedMinimap.height)).bottom().padRight(5f)

        val stack = Stack()
        stack.add(wrappedMinimap)
        stack.addInTable(getCornerHandleIcon()).size(20f).pad(8f).top().align(if (Hud3D.isActive) Align.topRight else Align.topLeft)
        val alignment = if (Hud3D.isActive) Align.bottomRight else if (worldScreen.game.settings.androidCutout) Align.topRight else Align.bottomRight
        stack.addInTable(getMaximizeToggleButton(civInfo, alignment)).size(40f).align(alignment) // more click area
        add(stack).bottom()

        pack()
        if (stage != null && !Hud3D.isActive) x = stage.width - width

        addListener(ResizeDragListener(civInfo))
    }

    private fun rebuildShelf(civInfo: Civilization?) {
        val sizeScale = (1f + (minimapSize - 6) * .035f).coerceAtLeast(.35f)
        val mapWidth = p(308f) * sizeScale
        val mapHeight = p(150f) * sizeScale
        val frameHeight = mapHeight + p(64f)
        val frameWidth = mapWidth + p(28f)
        minimap = Minimap(mapHolder, minimapSize, civInfo, Vector2(mapWidth, mapHeight))

        val shelf = Stack()
        shelf.add(Table().apply {
            val ground = Table().apply {
                background = parchment()
                add(minimap).size(mapWidth, mapHeight)
                onRightClick { openWorldMap() }
            }
            add(ground).bottom().left().pad(p(54f), p(9f), p(10f), p(19f))
        })
        shelfArt.value?.let { texture ->
            shelf.add(Image(TextureRegionDrawable(TextureRegion(texture))).apply { touchable = Touchable.disabled })
        }
        shelf.add(Table().apply {
            top().left().pad(p(9f), p(12f), 0f, 0f)
            add(Disc("options-blue", 36f, "OtherIcons/Settings", "What the map shows") {
                if (optionsOpen) closeMapOptions()
                else {
                    optionsOpen = true
                    stage.addActor(mapOptions)
                    updateOptions(force = true)
                    mapOptions.toFront()
                }
            }.apply { name = "map-options" }).size(p(36f)).padRight(p(10f))
            add(Disc("world-blue", 36f, "OtherIcons/World", "World map") { openWorldMap() }
                .apply { name = "map-world" }).size(p(36f)).padRight(p(10f))
            add(Disc("flat-blue", 36f, "OtherIcons/Map", "Flat map, without 3D") {
                worldScreen.game.settings.worldMap3D = false
                Concurrency.run("Use flat map") { worldScreen.game.reloadWorldscreen() }
            }).size(p(36f))
            add().growX()
            row()
            add().colspan(4).grow()
        })
        shelf.add(Table().apply {
            add(getCornerHandleIcon()).size(p(20f)).top().right().pad(p(52f), 0f, 0f, p(21f))
                .expand().top().right()
        })
        add(shelf).size(frameWidth, frameHeight)
        pack()
        val drag = listeners.filterIsInstance<ResizeDragListener>().firstOrNull()
        if (drag != null) removeListener(drag)
        addListener(ResizeDragListener(civInfo))
    }

    internal fun closeMapOptions(): Boolean {
        if (!optionsOpen) return false
        optionsOpen = false
        mapOptions.remove()
        return true
    }

    private fun updateOptions(force: Boolean = false) {
        if (!optionsOpen) return
        val overlays = listOf(yieldImageButton, populationImageButton, resourceImageButton, improvementsImageButton, movementsImageButton)
        val state = overlays.map { it.isOn }
        if (force || optionsState != state) {
            optionsState = state
            mapOptions.clearChildren()
            mapOptions.pad(p(8f))
            for ((index, entry) in listOf("yields" to "Yields", "worked" to "Citizens", "res" to "Resources",
                "impr" to "Improvements", "moves" to "Movement").withIndex()) {
                val (icon, text) = entry
                val on = state[index]
                val row = Table().apply {
                    name = "map-toggle-$icon"
                    add(Disc("show-$icon-${if (on) "on" else "off"}", 34f, "OtherIcons/Settings")).size(p(34f)).padRight(p(12f))
                    add(HudStyle.label(text, 16.5f, if (on) HudStyle.woodText else HudStyle.off, medium = true)).growX()
                    touchable = Touchable.enabled
                    onActivation { overlays[index].toggle() }
                }
                mapOptions.add(row).height(p(39.2f)).growX().row()
            }
            mapOptions.setSize(p(176f), p(212f))
        }
        mapOptions.setPosition(x + p(8f), y + height + p(8f))
    }

    internal fun openWorldMap() {
        if (!worldScreen.usesPrototypeHud || worldMap != null) return
        closeMapOptions()
        val civ = if (worldScreen.selectedGameView.spectatorMode) null else worldScreen.selectedGameView.civView.getCiv()
        val stageWidth = worldScreen.stage.width
        val height = worldScreen.stage.height - p(33f)
        val previousListener = mapHolder.onViewportChangedListener
        val full = Minimap(mapHolder, minimapSize, civ, Vector2(stageWidth - p(68f), height - p(113f)), showNames = true)
        val fullListener = mapHolder.onViewportChangedListener
        val desk = Screen("World map", Material.Bone, onClose = { closeWorldMap() }).apply {
            contents.background = parchment()
            contents.add(full).grow()
            touchable = Touchable.enabled
            setBounds(0f, 0f, stageWidth, height)
            name = "world-map"
        }
        worldMap = desk
        returnToSmallMap = {
            if (mapHolder.onViewportChangedListener == fullListener)
                mapHolder.onViewportChangedListener = previousListener
            mapHolder.onViewportChanged()
        }
        full.onClick { closeWorldMap() }
        full.update(civ ?: worldScreen.viewingCiv)
        mapHolder.onViewportChanged()
        worldScreen.stage.addActor(desk)
    }

    internal fun closeWorldMap(): Boolean {
        val desk = worldMap ?: return false
        desk.remove()
        worldMap = null
        returnToSmallMap?.invoke()
        returnToSmallMap = null
        return true
    }

    private fun parchment() = paper.value?.let {
        TextureRegionDrawable(TextureRegion(it)).tint(Color.valueOf("#c0af93")).apply { setMinSize(0f, 0f) }
    } ?: materialSurface(Material.Bone)

    override fun dispose() {
        if (shelfArt.isInitialized()) shelfArt.value?.dispose()
        if (paper.isInitialized()) paper.value?.dispose()
    }

    private fun p(value: Float) = HudStyle.points(value)

    private fun rebuildAndUpdateMap(civInfo: Civilization?) {
        rebuild(civInfo) // re-create views
        civInfo?.let { minimap.update(it) } // update map
        minimap.mapHolder.onViewportChanged() // update scroll position
    }

    private fun getMaximizeToggleButton(civInfo: Civilization?, alignment: Int): Actor {

        // when maximized, collapse map when a location was clicked
        if (maximized) {
            minimap.onClick { maximized = false }
        }

        val toggle = fun() {
            maximized = !maximized
            minimapSize = if (maximized && stage!=null) {
                minimap.getClosestMinimapSize(getMaximumSize(), touchInside = true)
            } else {
                worldScreen.game.settings.minimapSize
            }
            rebuildAndUpdateMap(civInfo)
            if (Hud3D.isActive && maximized) toFront()
        }

        val table = Table()
        if (shouldShowMapButtons()) {
            // table provides larger click area. we want the resize icon to be small to not cover the map
            val name = if (maximized) "Reduce" else "Increase"
            val image = ImageGetter.getImage("OtherIcons/$name")
            table.add(image).expand().size(20f).pad(8f).align(alignment)
            table.touchable = Touchable.enabled
            table.onActivation(toggle)
        } else {
            // map is really small: use whole MinimapHolder as click area to maximize map
            table.isVisible = false
            minimap.touchable = Touchable.disabled
            touchable = Touchable.enabled
            onActivation(toggle)
        }
        return table
    }

    private fun getMaximumSize() =
        if (!Hud3D.isActive) Vector2(stage.width, stage.height)
        // Leaves the top bar and our own buttons and edges visible
        else Vector2(stage.width - 5 * HudLayout3D.GAP, worldScreen.topBar.y - buttons.first().height - 5 * HudLayout3D.GAP)

    private fun getCornerHandleIcon(): Image {
        return ImageGetter.getImage("OtherIcons/Corner").apply {
            touchable = Touchable.disabled
            isVisible = !maximized && shouldShowMapButtons()
            if (!Hud3D.isActive) return@apply
            // The minimap is on the other side
            setOrigin(10f, 10f)
            setScale(-1f, 1f)
        }
    }

    private fun shouldShowMapButtons() = minimapSize > 0 &&
        (minimap.width > 100f || minimap.height > 100f)

    private fun getWrappedMinimap(): Table {
        val internalMinimapWrapper = Table()
        internalMinimapWrapper.add(minimap)

        internalMinimapWrapper.background = BaseScreen.skinStrings.getUiBackground(
            "WorldScreen/Minimap/Background",
            tintColor = Color.GRAY
        )
        internalMinimapWrapper.pack()

        val externalMinimapWrapper = Table()
        externalMinimapWrapper.add(internalMinimapWrapper).pad(if (Hud3D.isActive) 3f else 5f)
        externalMinimapWrapper.background = BaseScreen.skinStrings.getUiBackground(
            "WorldScreen/Minimap/Border",
            tintColor = Color.WHITE
        )
        externalMinimapWrapper.pack()

        return externalMinimapWrapper
    }

    /** @return Layout table for the little green map overlay toggle buttons, show to the left of the minimap. */
    private fun getToggleIcons(minimapHeight: Float): Group {
        val toggleIconTable = ScalingTableWrapper()

        val availableForPadding = minimapHeight - buttons.sumOf { it.height.toDouble() }.toFloat()
        val paddingBetweenElements = (availableForPadding/3).coerceIn(0f, 5f)

        toggleIconTable.defaults().space(paddingBetweenElements)

        for (button in buttons) {
            toggleIconTable.add(button).row()
        }

        toggleIconTable.scaleToHeight(minimapHeight)
        return toggleIconTable
    }

    private fun getToggleIconRow(minimapWidth: Float) = ScalingTableWrapper().apply {
        for (button in buttons) add(button).padRight(6f)
        scaleToWidth(minimapWidth)
    }

    fun update(civInfo: Civilization) {
        rebuildIfStale(civInfo)
        isVisible = UncivGame.Current.settings.showMinimap
        if (isVisible) {
            minimap.update(civInfo)
            for (button in buttons) button.update()
            if (worldScreen.usesPrototypeHud) updateOptions()
        } else closeMapOptions()
    }

    // For debugging purposes
    override fun draw(batch: Batch?, parentAlpha: Float) = super.draw(batch, parentAlpha)
    override fun hit(x: Float, y: Float, touchable: Boolean): Actor? = super.hit(x, y, touchable)
    override fun act(delta: Float){} // No actions

    inner class ResizeDragListener(val civInfo: Civilization?): DragListener() {
        private var dragged = false
        override fun touchDragged(event: InputEvent, x: Float, y: Float, pointer: Int) {
            super.touchDragged(event, x, y, pointer)
            if (!isDragging || maximized)
                return
            dragged = true
            val targetSize = Vector2(if (Hud3D.isActive) event.stageX else stage.width - event.stageX, event.stageY)
            val newMinimapSize = if (worldScreen.usesPrototypeHud)
                (6 + ((targetSize.x / p(336f) - 1f) / .035f).roundToInt()).coerceIn(0, 25)
            else minimap.getClosestMinimapSize(targetSize)
            if (newMinimapSize == minimapSize) return
            
            minimapSize = newMinimapSize
            Concurrency.runOnGLThread {
                // Can take a while, avoid ANR if it takes too long
                rebuildAndUpdateMap(civInfo)
            }
        }
        override fun touchUp(event: InputEvent, x: Float, y: Float, pointer: Int, button: Int) {
            super.touchUp(event, x, y, pointer, button)
            if (dragged) {
                worldScreen.game.settings.minimapSize = minimapSize
                GUI.setUpdateWorldOnNextRender() // full update
            }
        }
    }
}
