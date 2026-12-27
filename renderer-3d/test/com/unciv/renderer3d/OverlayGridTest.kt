package com.unciv.renderer3d

import com.badlogic.gdx.graphics.Color
import com.unciv.logic.map.HexCoord
import com.unciv.renderer3d.map.Biome
import com.unciv.renderer3d.map.HexGeometry
import com.unciv.renderer3d.map.OverlayGrid
import com.unciv.renderer3d.map.RenderMap
import com.unciv.renderer3d.map.RenderTile
import com.unciv.renderer3d.map.normalizeWrapped
import com.unciv.renderer3d.render.PropLayer
import com.unciv.renderer3d.terrain.PropType
import com.unciv.ui.screens.worldscreen.worldmap.TileOverlay3D
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayGridTest {
    private class Map(override val explored: Set<HexCoord>, override val wrapColumns: Int = 0) : RenderMap {
        override fun get(hexX: Int, hexY: Int) = RenderTile(Biome.Grass).takeIf { normalizeWrapped(hexX, hexY, wrapColumns) in explored }
    }

    private fun hex(x: Int, y: Int) = HexCoord.of(x, y)
    private val center = hex(0, 0)
    private val ring = (0 until 6).map { hex(HexGeometry.neighborX[it], HexGeometry.neighborY[it]) }
    private fun OverlayGrid.areaEdges(hex: HexCoord) = alpha(hex.x, hex.y, 2)
    private fun OverlayGrid.borderEdges(hex: HexCoord) = alpha(hex.x, hex.y, 0) and OverlayGrid.EDGES
    private fun OverlayGrid.isArea(hex: HexCoord) = alpha(hex.x, hex.y, 0) and OverlayGrid.AREA != 0
    private fun border(hex: HexCoord) = TileOverlay3D(hex, 5, Color.RED, Color.GOLD)

    @Test
    fun `borders of unexplored tiles are not passed on`() {
        val map = Map(setOf(center))
        val grid = OverlayGrid.of(listOf(border(center), border(ring[0])), map)
        assertEquals(5, grid.borderEdges(center))
        assertEquals(0, grid.alpha(ring[0].x, ring[0].y, 0))
        // Not even in the size of the texture
        assertArrayEquals(OverlayGrid.of(listOf(border(center)), map).pixels, grid.pixels)
        assertSame(OverlayGrid.EMPTY, OverlayGrid.of(listOf(border(ring[0])), map))
        // Highlights are, but come without the border
        val highlighted = OverlayGrid.of(listOf(border(ring[0]).copy(areaColor = Color.WHITE)), map)
        assertEquals(0, highlighted.borderEdges(ring[0]))
        assertTrue(highlighted.isArea(ring[0]))
        assertArrayEquals(OverlayGrid.of(listOf(TileOverlay3D(ring[0], areaColor = Color.WHITE)), map).pixels, highlighted.pixels)
    }

    @Test
    fun `areas are outlined as a whole`() {
        val grid = OverlayGrid.of((ring + center).map { TileOverlay3D(it, areaColor = Color.WHITE) }, Map(emptySet()))
        assertTrue(grid.isArea(center))
        assertEquals(0, grid.areaEdges(center))
        for (hex in ring) assertEquals(3, Integer.bitCount(grid.areaEdges(hex)))
        // The bits are those of HexGeometry's neighbors: outwards, and towards both sides of it
        for (i in 0 until 6) assertTrue(grid.areaEdges(ring[i]) and (1 shl i) != 0)
    }

    @Test
    fun `the unit does not leave a hole in its range`() {
        val range = ring.map { TileOverlay3D(it, areaColor = Color.WHITE) }
        val withHole = OverlayGrid.of(range, Map(emptySet()))
        for (hex in ring) assertEquals(4, Integer.bitCount(withHole.areaEdges(hex)))
        val grid = OverlayGrid.of(range + TileOverlay3D(center, joinsArea = true), Map(emptySet()))
        assertTrue(grid.isArea(center))
        assertEquals(0, grid.areaEdges(center))
        for (hex in ring) assertEquals(3, Integer.bitCount(grid.areaEdges(hex)))
        // Without a range there is nothing to join
        assertEquals(0, OverlayGrid.of(listOf(TileOverlay3D(center, joinsArea = true)), Map(emptySet())).alpha(0, 0, 0))
    }

    @Test
    fun `different kinds of areas are told apart`() {
        val grid = OverlayGrid.of(listOf(TileOverlay3D(center, areaColor = Color.WHITE), TileOverlay3D(ring[2], areaColor = Color.RED)), Map(emptySet()))
        assertEquals(63, grid.areaEdges(center))
        assertEquals(63, grid.areaEdges(ring[2]))
    }

    @Test
    fun `areas continue across the seam`() {
        val wrap = 10
        val east = HexGeometry.fromColumnRow(4, 0)
        // Both beyond the edge and as the tile that really is there
        val beyond = hex(east.x + HexGeometry.neighborX[0], east.y + HexGeometry.neighborY[0])
        assertEquals(5, HexGeometry.column(beyond.x, beyond.y))
        val west = normalizeWrapped(beyond.x, beyond.y, wrap)
        assertEquals(-5, HexGeometry.column(west.x, west.y))
        for (other in listOf(beyond, west)) {
            val grid = OverlayGrid.of(listOf(east, other).map { TileOverlay3D(it, 1, Color.RED, Color.GOLD, Color.WHITE) }, Map(setOf(east, west), wrap))
            assertEquals(63 - 1, grid.areaEdges(east))
            assertEquals(63 - 8, grid.areaEdges(west))
            assertEquals(1, grid.borderEdges(west))
            assertEquals(wrap, grid.columns)
        }
    }

    @Test
    fun `markers are kept with their strength`() {
        val grid = OverlayGrid.of(listOf(TileOverlay3D(center, markerColor = Color(1f, 0f, 0f, 0.5f)), TileOverlay3D(ring[0], markerColor = Color(1f, 1f, 1f, 0.3f))), Map(emptySet()))
        assertEquals(OverlayGrid.MARKER, grid.alpha(0, 0, 0))
        assertEquals(77, grid.alpha(0, 0, 3))
        assertEquals("Only an outline", 1, grid.alpha(ring[0].x, ring[0].y, 3))
        assertEquals(0, grid.alpha(ring[3].x, ring[3].y, 3))
    }

    @Test
    fun `the distance to a border is the same from both sides`() {
        val edge = 0 // Towards ring[0]
        val grid = OverlayGrid.of(listOf(border(center).copy(borderEdges = 1 shl edge)), Map(ring.toSet() + center))
        val x = HexGeometry.centerX(ring[0]) / 2
        val y = HexGeometry.centerY(ring[0]) / 2
        assertEquals(0f, grid.borderDistance(x, y), 0.001f)
        // 0.1 inwards and outwards
        val step = 0.2f / HexGeometry.SQRT3
        assertEquals(0.1f, grid.borderDistance(x * (1 - step), y * (1 - step)), 0.001f)
        assertEquals(0.1f, grid.borderDistance(x * (1 + step), y * (1 + step)), 0.001f)
        // Neither in the middle of the tile nor at an edge without
        assertEquals(OverlayGrid.FAR, grid.borderDistance(0f, 0f), 0f)
        assertEquals(OverlayGrid.FAR, grid.borderDistance(-x, -y), 0f)
        assertEquals(OverlayGrid.FAR, OverlayGrid.EMPTY.borderDistance(x, y), 0f)
    }

    @Test
    fun `only trees make room for borders`() {
        val grid = OverlayGrid.of(listOf(border(center).copy(borderEdges = 1)), Map(setOf(center)))
        val x = HexGeometry.centerX(ring[0]) / 2
        val y = HexGeometry.centerY(ring[0]) / 2
        fun instance(x: Float, y: Float) = floatArrayOf(x, 0f, -y, 2f, 1f, 0f, 0.5f, 0f)
        val props = mapOf(PropType.Conifer0 to instance(x, y) + instance(0f, 0f), PropType.House0 to instance(x, y))
        val cleared = PropLayer.clearBorders(props, grid)
        assertArrayEquals(instance(0f, 0f), cleared.getValue(PropType.Conifer0), 0f)
        assertSame(props.getValue(PropType.House0), cleared.getValue(PropType.House0))
        assertSame(props, PropLayer.clearBorders(props, OverlayGrid.EMPTY))
    }

    @Test
    fun `highlights don't count as a change of borders`() {
        val map = Map(ring.toSet() + center)
        val borders = OverlayGrid.of(listOf(border(center)), map)
        val highlighted = OverlayGrid.of(listOf(border(center).copy(areaColor = Color.WHITE), TileOverlay3D(ring[2], markerColor = Color.RED)), map)
        assertEquals(borders.borders, highlighted.borders)
        assertTrue(borders.borders != OverlayGrid.of(listOf(border(ring[1])), map).borders)
    }
}
