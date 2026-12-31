package com.unciv.ui.components.tilegroups

import com.badlogic.gdx.graphics.Color
import com.unciv.UncivGame
import com.unciv.view.CivView
import com.unciv.view.TileView
import com.unciv.ui.images.ImageGetter
import com.unciv.ui.components.extensions.darken
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.unciv.ui.screens.worldscreen.hud3d.HudStyle
import com.unciv.ui.screens.worldscreen.hud3d.InterfaceArt


class WorldTileGroup(tileView: TileView, tileSetStrings: TileSetStrings, isLandscape3D: Boolean = false)
    : TileGroup(tileView, tileSetStrings, isLandscape3D = isLandscape3D) {

    override fun update(viewingCiv: CivView?) {
        super.update(viewingCiv)

        updateWorkedIcon(viewingCiv!!)
    }

    private fun updateWorkedIcon(viewingCiv: CivView) {

        layerMisc.removeWorkedIcon()

        val shouldShowWorkedIcon = UncivGame.Current.settings.showWorkedTiles   // Overlay enabled;
                && isViewable(viewingCiv)                                       // We see tile;
                && tileView.owningCity()?.isOwnedByViewer() == true                // Tile belongs to us;
                && tileView.isWorked()                                          // Tile is worked;

        if (!shouldShowWorkedIcon)
            return

        val prototype = isLandscape3D && HudStyle.active
        val medallion = if (prototype && !tileView.isLocked()) InterfaceArt.icon("discs/worked-blue") else null
        val icon = when {
            medallion != null -> Image(medallion)
            tileView.isLocked() -> ImageGetter.getImage("TileIcons/Locked").apply { color = Color.WHITE.darken(0.5f) }
            tileView.isWorked() && tileView.providesYield() -> ImageGetter.getImage("TileIcons/Worked").apply { color = Color.WHITE.darken(0.5f) }
            else -> null
        }

        if (icon != null) {
            val size = if (prototype) 14f else 20f
            icon.setSize(size, size)
            // Position absolutely: tile origin (x,y) + tile-local centre + rightward offset
            icon.x = x + (width - size) / 2 + 20f
            icon.y = y + (height - size) / 2
            layerMisc.addWorkedIcon(icon)
        }
    }
}
