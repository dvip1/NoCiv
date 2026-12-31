package com.unciv.ui.components.tilegroups

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Group
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.utils.Align
import com.unciv.UncivGame
import com.unciv.models.stats.Stat
import com.unciv.models.translations.tr
import com.unciv.ui.components.extensions.addToCenter
import com.unciv.ui.components.extensions.darken
import com.unciv.ui.components.extensions.setFontColor
import com.unciv.ui.components.extensions.toGroup
import com.unciv.ui.components.extensions.toLabel
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.screens.worldscreen.hud3d.Good
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle
import com.unciv.ui.screens.worldscreen.hud3d.InterfaceArt
import com.unciv.ui.screens.worldscreen.hud3d.YieldIcon
import com.unciv.ui.screens.worldscreen.hud3d.prototypePatch
import com.unciv.view.CityView
import com.unciv.view.CivView
import com.unciv.view.TileView

enum class CityTileState {
    NONE,
    WORKABLE,
    PURCHASABLE,
    BLOCKADED
}

class CityTileGroup(val cityView: CityView, tileView: TileView, tileSetStrings: TileSetStrings, private val nightMode: Boolean, private val isSpying: Boolean = false,
                    isLandscape3D: Boolean = false) : TileGroup(tileView, tileSetStrings, isLandscape3D = isLandscape3D) {

    var tileState = CityTileState.NONE
    internal var prototypeBuyLandMode: Boolean = false
    internal var prototypeSelectedTile: TileView? = null
    internal var prototypeNextCultureTile: TileView? = null
    internal var prototypeCultureTurns: Int = 0

    private val usesPrototypeStyle get() = isLandscape3D && HudStyle.active

    override fun update(viewingCiv: CivView?) {
        super.update(cityView.viewingCiv())

        tileState = CityTileState.NONE

        layerMisc.removeWorkedIcon()
        var icon: Actor? = null

        val setDimmed = if (nightMode) fun(factor: Float) {
                layerTerrain.dim(0.25f * factor)
            } else fun(factor: Float) {
                layerTerrain.dim(0.5f * factor)
            }
        val setUndimmed = if (nightMode) fun() {
                layerTerrain.dim(0.5f)
            } else fun() {}

        when {

            // Does not belong to us
            tileView.owningCity()?.owningCiv() != cityView.owningCiv() -> {
                setDimmed(0.6f)
                layerYield.setYieldVisible(UncivGame.Current.settings.showTileYields)
                layerYield.dimYields(true)

                // Can be purchased in principle? Add icon.
                if (cityView.canBuyTile(tileView)) {
                    val price = cityView.getGoldCostOfTile(tileView)
                    val affordable = cityView.owningCivView.hasStatToBuy(Stat.Gold, price)
                    if (affordable) tileState = CityTileState.PURCHASABLE

                    if (usesPrototypeStyle) {
                        if (prototypeBuyLandMode) {
                            icon = makePrototypePriceBadge(
                                price = price,
                                affordable = affordable,
                                selected = tileView == prototypeSelectedTile,
                                cultureTurns = if (tileView == prototypeNextCultureTile) prototypeCultureTurns else 0
                            )
                        }
                    } else {
                        // Smaller in 3D, but not by scaling it: a group with a transform would not be drawn on its tile there
                        val label = price.tr().toLabel(fontSize = 9, alignment = Align.center)
                        val image = ImageGetter.getImage("TileIcons/Buy")
                        icon = image.toGroup(if (isLandscape3D) 18f else 26f).apply { isTransform = false }
                        icon.addToCenter(label)
                        label.y -= if (isLandscape3D) 12f else 15f

                        // Can be purchased now?
                        if (!affordable) {
                            image.color = Color.WHITE.darken(0.5f)
                            label.setFontColor(Color.RED)
                        }
                    }
                }
            }

            // Out of city range
            !cityView.isInRange(tileView) -> {
                setDimmed(1f)
                layerYield.dimYields(true)
            }

            // Worked by another city
            tileView.isWorked() && tileView.getWorkingCity() != cityView -> {
                setDimmed(1f)
                layerYield.dimYields(true)
            }

            // City Center
            tileView.isCityCenter() -> {
                icon = ImageGetter.getImage("TileIcons/CityCenter")
                // Night mode does not apply to the city tile itself
                layerYield.dimYields(false)
            }

            // Does not provide yields
            tileView.getShownTileStats(cityView.viewingCiv(), cityView).isEmpty() -> {
                // Do nothing except night-mode dimming
                setUndimmed()
            }

            // Blockaded
            tileView.isBlockaded() -> {
                icon = ImageGetter.getImage("TileIcons/Blockaded")
                tileState = CityTileState.BLOCKADED
                setUndimmed()
                layerYield.dimYields(true)
            }

            // Locked
            tileView.isLocked() -> {
                icon = if (usesPrototypeStyle) makePrototypeCitizenDisc(worked = true, locked = true)
                else ImageGetter.getImage("TileIcons/Locked")
                tileState = CityTileState.WORKABLE
                setUndimmed()
                layerYield.dimYields(false)
            }

            // Worked
            tileView.isWorked() -> {
                icon = if (usesPrototypeStyle) makePrototypeCitizenDisc(worked = true, locked = false)
                else ImageGetter.getImage("TileIcons/Worked")
                tileState = CityTileState.WORKABLE
                setUndimmed()
                layerYield.dimYields(false)
            }

            // Provides yield without worker assigned (isWorked already tested above)
            tileView.providesYield() -> {
                // defaults are OK
                setUndimmed()
            }

            // Not-worked
            else -> {
                icon = if (usesPrototypeStyle) makePrototypeCitizenDisc(worked = false, locked = false)
                else ImageGetter.getImage("TileIcons/NotWorked")
                tileState = CityTileState.WORKABLE
                setUndimmed()
                layerYield.dimYields(true)
            }
        }

        // In 3D the city can be seen, and icons are drawn larger already
        if (isLandscape3D && tileView.isCityCenter()) icon = null

        if (icon != null) {
            if (!isLandscape3D) icon.setSize(26f, 26f)
            else if (!usesPrototypeStyle && (tileState == CityTileState.WORKABLE || tileState == CityTileState.BLOCKADED)) icon.setSize(16f, 16f)
            else if (usesPrototypeStyle && tileState == CityTileState.BLOCKADED) icon.setSize(18f, 18f)
            // Position absolutely: tile origin (x,y) + tile-local offset
            val yAnchor = if (usesPrototypeStyle && prototypeBuyLandMode && tileState != CityTileState.WORKABLE) 0.56f else 0.78f
            icon.setPosition(x + width / 2 - icon.width / 2, y + height * yAnchor - icon.height / 2)
            layerMisc.addWorkedIcon(icon)
        }

        // No unit flags inside CityScreen; show the prototype city plaque on the city center
        layerUnitFlag.isVisible = false
        layerCityButton.isVisible = usesPrototypeStyle && tileView.isCityCenter()

        // Pixel art, roads, improvements are dimmed inside CityScreen
        if (isSpying) layerUnitArt.isVisible = false
        else if (!isLandscape3D) layerUnitArt.dim()
        if (!isLandscape3D) layerFeatures.dim()
        layerImprovement.dimImprovement(true)
    }

    private fun makePrototypeCitizenDisc(worked: Boolean, locked: Boolean): Actor {
        val discSize = if (worked) 21f else 17f
        val region = InterfaceArt.icon(if (worked) "discs/tile-on" else "discs/tile-off")
            ?: return ImageGetter.getImage(if (locked) "TileIcons/Locked" else if (worked) "TileIcons/Worked" else "TileIcons/NotWorked").apply {
                setSize(discSize, discSize)
            }
        val group = Group().apply {
            isTransform = false
            setSize(discSize, discSize)
        }
        group.addActor(Image(region).apply { setBounds(0f, 0f, discSize, discSize) })
        if (locked) {
            InterfaceArt.icon("city/lock")?.let { lock ->
                group.addActor(Image(lock).apply { setBounds(discSize * 0.58f, -discSize * 0.08f, 11f, 11f) })
            }
        }
        return group
    }

    private fun makePrototypePriceBadge(price: Int, affordable: Boolean, selected: Boolean, cultureTurns: Int): Actor {
        val container = Table().apply { isTransform = false }
        if (cultureTurns > 0) {
            val culturePill = Table().apply {
                isTransform = false
                background = prototypePatch("key-violet")?.apply { setMinSize(0f, 0f) }
                pad(1f, 5f, 1f, 5f)
                add(Good(YieldIcon.Culture, 11f)).size(11f).padRight(2f)
                val label = if (cultureTurns == 1) "1 turn".tr() else "[$cultureTurns] turns".tr()
                add(HudStyle.label(label, 10f, HudStyle.culture, medium = true, translate = false))
            }
            container.add(culturePill).padBottom(2f).row()
        }
        val pill = Table().apply {
            isTransform = false
            background = prototypePatch(if (selected) "key-bone" else "key-dark")?.apply { setMinSize(0f, 0f) }
            pad(1.5f, 6f, 1.5f, 5f)
            val coin = Good(YieldIcon.Gold, 13f).apply {
                if (!affordable) color = Color.valueOf("#7d7868")
            }
            add(coin).size(13f).padRight(3f)
            val textColor = when {
                selected -> Color.valueOf("#3a2a08")
                affordable -> HudStyle.gold
                else -> Color.valueOf("#8d8570")
            }
            add(HudStyle.label(price.tr(), 11.5f, textColor, medium = true, translate = false))
        }
        container.add(pill)
        container.pack()
        return container
    }
}
