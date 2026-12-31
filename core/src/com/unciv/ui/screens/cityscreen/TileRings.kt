package com.unciv.ui.screens.cityscreen

import com.unciv.utils.Log
import com.unciv.view.CityView
import com.unciv.view.TileView
import yairm210.purity.annotations.LocalState
import yairm210.purity.annotations.Readonly

/** Buying all free tiles up to some distance from a city at once */
internal class TileRings(private val cityView: CityView) {
    data class Choice(val ring: Int, val tiles: Int, val cost: Int)

    /** Only what buys more than one tile, and more than the ring before */
    @Readonly
    fun getChoices(): List<Choice> {
        val rings = (0..cityView.getWorkRange()).map { getTiles(it) } // The first are nearly always empty
        if (rings.last().size < 2) return emptyList()
        return rings.indices.filter { rings[it].isNotEmpty() && (it == 0 || rings[it].size != rings[it - 1].size) }
            .map { Choice(it, rings[it].size, getCost(rings[it])) }
    }

    /** Unowned explored tiles within [ring] that this city can buy, in a valid buying order:
     *  those buyable now first, then those reachable only through tiles earlier in the list. */
    @Readonly
    fun getTiles(ring: Int): Collection<TileView> {
        val candidates = cityView.getCenterTile().getExploredTilesInDistance(ring)
            .filter { it.getOwner() == null }.toSet() // flood-fillable area
        @LocalState
        val result = candidates.filterTo(LinkedHashSet()) { cityView.canBuyTile(it) } // part that can be bought immediately
        @LocalState
        val queue = ArrayDeque(result)
        while (true) {
            val tile = queue.removeFirstOrNull() ?: break
            for (neighbor in tile.getNeighbors())
                if (neighbor in candidates && result.add(neighbor)) queue.add(neighbor)
        }
        return result
    }

    @Readonly
    private fun getCost(tiles: Collection<TileView>): Int {
        var extra = 0
        var total = 0
        val center = cityView.getCenterTile()
        for (tile in tiles) {
            total += cityView.getGoldCostOfTile(tile, extra)
            if (center.aerialDistanceTo(tile) > 1) extra++  // ring-1 purchases don't raise tilesClaimed()
        }
        return total
    }

    /** @return How many tiles were bought */
    fun buy(ring: Int): Int {
        val tiles = getTiles(ring)
        var bought = 0
        try {
            for (tile in tiles) {
                if (!cityView.tryBuyTile(tile)) break
                bought++
            }
        } catch (ex: Exception) { // Can't catch NotEnoughGoldToBuyTileException directly: declared inside method and thus invisible
            if (ex::class.simpleName != "NotEnoughGoldToBuyTileException") throw ex
            Log.debug("Could not buy all tiles as promised: %s of %s, rest gold = %s", bought, tiles.map { it.position() }, cityView.viewingCiv().gold)
        }
        return bought
    }
}
