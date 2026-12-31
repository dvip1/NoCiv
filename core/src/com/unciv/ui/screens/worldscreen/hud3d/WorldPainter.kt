package com.unciv.ui.screens.worldscreen.hud3d

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.unciv.logic.GameInfo
import com.unciv.logic.civilization.Civilization
import com.unciv.logic.map.MapType
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Deterministic hex-relief painter ported directly from prototype/screens/newgame/world-painter.js,
 * plus an explored-map snapshot painter for saved games (strictly respecting fog of war).
 */
internal object WorldPainter {
    private const val S3 = 1.7320508f
    private val NEXT = arrayOf(
        intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1),
        intArrayOf(0, -1), intArrayOf(1, -1), intArrayOf(-1, 1),
    )

    private val OCEAN = floatArrayOf(32f, 58f, 78f)
    private val COAST = floatArrayOf(66f, 106f, 112f)
    private val ICE = floatArrayOf(196f, 208f, 212f)
    private val GRASS = floatArrayOf(92f, 112f, 54f)
    private val PLAINS = floatArrayOf(146f, 130f, 82f)
    private val DESERT = floatArrayOf(186f, 160f, 110f)
    private val TUNDRA = floatArrayOf(126f, 120f, 98f)
    private val SNOW = floatArrayOf(214f, 218f, 220f)
    private val UNKNOWN = floatArrayOf(70f, 76f, 80f)
    private val THICKET = floatArrayOf(70f, 90f, 44f)

    private val MOUNTAINS = floatArrayOf(0.004f, 0.03f, 0.07f, 0.11f, 0.17f)
    private val HILLS = floatArrayOf(0.03f, 0.10f, 0.20f, 0.30f, 0.42f)

    private val hashTable = FloatArray(65536) { i ->
        val s = sin(i * 127.1 + 311.7) * 43758.5453
        (s - floor(s)).toFloat()
    }

    private fun rand(i: Int, j: Int): Float = hashTable[(i and 255) or ((j and 255) shl 8)]

    private fun noise(x: Float, y: Float): Float {
        val i = floor(x).toInt()
        val j = floor(y).toInt()
        val a = x - i
        val b = y - j
        val u = a * a * (3f - 2f * a)
        val v = b * b * (3f - 2f * b)
        val n0 = rand(i, j) * (1f - u) + rand(i + 1, j) * u
        val n1 = rand(i, j + 1) * (1f - u) + rand(i + 1, j + 1) * u
        return n0 * (1f - v) + n1 * v
    }

    private fun soft(xIn: Float, yIn: Float, octaves: Int = 4): Float {
        var x = xIn
        var y = yIn
        var s = 0f
        var a = 0.5f
        for (o in 0 until octaves) {
            s += a * noise(x + o * 17.3f, y + o * 9.1f)
            x *= 2.03f
            y *= 2.03f
            a *= 0.5f
        }
        return s / (1f - 0.5f.pow(octaves))
    }

    internal data class MapKindSpec(
        val mapType: String,
        val displayName: String,
        val landFraction: Float,
        val warmthOffset: Float,
        val description: String,
        val heightFn: (u: Float, v: Float, n: (Float, Int) -> Float) -> Float,
    )

    private fun far(u: Float, v: Float, x: Float, y: Float) = hypot(u - x, v - y)

    const val RANDOM_MAP_TYPE = "Random"

    val kinds: List<MapKindSpec> = listOf(
        MapKindSpec(RANDOM_MAP_TYPE, "Random", 0f, 0f, "One of the others. You find out when you play.") { _, _, _ -> 0f },
        MapKindSpec(MapType.pangaea, "Pangaea", 0.42f, 0f, "One large land for everybody. You meet early, and fight early.") { u, v, n ->
            0.55f * n(1.5f, 1) + 0.30f * n(4.2f, 18) - far(u * 0.92f, v * 1.06f, 0f, 0f)
        },
        MapKindSpec(MapType.smallContinents, "Small Continents", 0.36f, 0f, "Several lands, some shared, some your own.") { u, v, n ->
            n(2.3f, 2) - 0.35f * far(u, v, 0f, 0f).pow(4)
        },
        MapKindSpec(MapType.perlin, "Perlin", 0.50f, 0f, "Land and water as chance wants it.") { _, _, n -> n(3.2f, 3) },
        MapKindSpec(MapType.fractal, "Fractal", 0.42f, 0f, "Long, winding lands with many straits.") { _, _, n ->
            -abs(n(1.6f, 4)) * 2f + 0.35f * n(6f, 5)
        },
        MapKindSpec(MapType.continentAndIslands, "Continent and Islands", 0.36f, 0f, "A large land in the west, islands in the east.") { u, v, n ->
            max(0.75f - far(u, v, -0.36f, 0f) * 1.35f + 0.35f * n(2f, 6), n(5.5f, 7) * 0.9f - 0.28f + if (u > 0.2f) 0.18f else -0.4f)
        },
        MapKindSpec(MapType.archipelago, "Archipelago", 0.27f, 0f, "Many small islands. Ships decide everything.") { _, _, n -> n(5.2f, 8) },
        MapKindSpec(MapType.twoContinents, "Two Continents", 0.42f, 0f, "Half of the others live across the ocean.") { u, v, n ->
            0.45f * n(2f, 9) - min(far(u * 1.25f, v * 0.7f, -0.6f, 0f), far(u * 1.25f, v * 0.7f, 0.6f, 0f))
        },
        MapKindSpec(MapType.threeContinents, "Three Continents", 0.38f, 0f, "Three lands, and an ocean between them.") { u, v, n ->
            0.35f * n(2.2f, 10) - min(min(far(u, v, -0.5f, -0.36f), far(u, v, 0.5f, -0.36f)), far(u, v, 0f, 0.55f))
        },
        MapKindSpec(MapType.innerSea, "Inner Sea", 0.62f, 0f, "All live around one sea.") { u, v, n ->
            far(u, v, 0f, 0f) + 0.4f * n(2f, 11)
        },
        MapKindSpec(MapType.lakes, "Lakes", 0.78f, 0f, "Land everywhere, with lakes in it.") { _, _, n -> n(3.6f, 12) },
        MapKindSpec(MapType.fourCorners, "Four Corners", 0.44f, 0f, "Four lands, one in each corner.") { u, v, n ->
            min(abs(u + 0.10f * n(2f, 13)), abs(v * 1.1f + 0.10f * n(2f, 14))) + 0.12f * n(3f, 15)
        },
        MapKindSpec(MapType.spiral, "Spiral", 0.42f, 0f, "One long land that winds around itself.") { u, v, n ->
            cos(atan2(v, u) - far(u, v, 0f, 0f) * 8.5f) + 0.5f * n(2.6f, 16) - if (far(u, v, 0f, 0f) < 0.1f) -1f else 0f
        },
        MapKindSpec(MapType.boreal, "Boreal", 0.70f, -0.34f, "Cold forests and snow, little farmland.") { _, _, n -> n(2.6f, 17) },
    )

    fun specFor(mapType: String): MapKindSpec =
        kinds.firstOrNull { it.mapType == mapType || it.displayName == mapType } ?: kinds[1]

    private class HexTile(val u: Float, val v: Float, val q: Int, val r: Int, val score: Float) {
        var land = false
        var rough = 0f
        var wet = 0f
        var warm = 0f
        var high = 0
        var wood = false
        var rgb = UNKNOWN
    }

    private fun hexAt(x: Float, y: Float, out: IntArray) {
        val fq = x / 1.5f
        val fr = y / S3 - fq / 2f
        val z = (-fq - fr).roundToInt()
        var q = fq.roundToInt()
        var r = fr.roundToInt()
        val dq = abs(q - fq)
        val dr = abs(r - fr)
        val dz = abs(z + fq + fr)
        if (dq > dr && dq > dz) q = -r - z
        else if (dr > dz) r = -q - z
        out[0] = q
        out[1] = r
    }

    private fun nearestTree(x: Float, y: Float, size: Float, out: FloatArray) {
        val gx = floor((x + 9000f) / size).toInt()
        val gy = floor((y + 9000f) / size).toInt()
        var best = 9f
        var sx = 0f
        var sy = 0f
        for (i in -1..1) {
            for (j in -1..1) {
                val ox = (gx + i + 0.5f + 0.7f * (rand(gx + i, gy + j) - 0.5f)) * size - 9000f
                val oy = (gy + j + 0.5f + 0.7f * (rand(gy + j, gx + i) - 0.5f)) * size - 9000f
                val far = hypot(x - ox, y - oy) / size
                if (far < best) {
                    best = far
                    sx = x - ox
                    sy = y - oy
                }
            }
        }
        out[0] = best
        out[1] = sx
        out[2] = sy
    }

    /** Paints a prototype relief world onto a new [Texture]. Caller owns and must dispose it. */
    fun paintExample(
        spec: MapKindSpec,
        radius: Int,
        sea: Int = 2,
        age: Int = 2,
        warmth: Int = 2,
        seed: Int = 4,
        widthPx: Int,
        heightPx: Int,
        plain: Boolean = false,
        highlight: Boolean = false,
    ): Texture {
        val r = radius.coerceIn(5, 22)
        val nSize = 2 * r + 1
        val grid = arrayOfNulls<HexTile>(nSize * nSize)
        val tiles = ArrayList<HexTile>()
        fun inside(q: Int, rCoord: Int) = abs(q) <= r && abs(rCoord) <= r && abs(q + rCoord) <= r
        fun id(q: Int, rCoord: Int) = (q + r) * nSize + rCoord + r
        fun tileAt(q: Int, rCoord: Int) = if (inside(q, rCoord)) grid[id(q, rCoord)] else null
        val unknown = spec.mapType == RANDOM_MAP_TYPE

        fun sampleNoise(u: Float, v: Float, scale: Float, which: Int): Float =
            (soft(u * scale + which * 13.7f + seed * 31.3f + 90f, v * scale + which * 7.9f + seed * 17.1f + 90f) - 0.5f) * 2.6f

        for (q in -r..r) {
            for (rc in -r..r) {
                if (!inside(q, rc)) continue
                val u = q.toFloat() / r
                val v = (rc + q / 2f) / r
                val score = spec.heightFn(u, v) { sc, wh -> sampleNoise(u, v, sc, wh) } -
                    0.5f * max(0f, hypot(u, v) - 0.92f)
                val t = HexTile(u, v, q, rc, score)
                grid[id(q, rc)] = t
                tiles.add(t)
            }
        }

        fun threshold(list: List<HexTile>, selector: (HexTile) -> Float, part: Float): Float {
            if (list.isEmpty()) return 1e9f
            val sorted = list.map(selector).sortedDescending()
            val idx = min(sorted.lastIndex, max(0, floor(sorted.size * part).toInt()))
            return sorted[idx]
        }

        val landFrac = (spec.landFraction - (sea - 2) * 0.10f).coerceIn(0.08f, 0.95f)
        val waterLevel = threshold(tiles, { it.score }, landFrac)
        for (t in tiles) {
            t.land = !unknown && t.score > waterLevel
            t.rough = 1f - abs(sampleNoise(t.u, t.v, 2.6f, 30)) + 0.35f * sampleNoise(t.u, t.v, 7f, 31)
            t.wet = sampleNoise(t.u, t.v, 3.4f, 32)
            t.warm = 1.06f - 1.25f * abs(t.v).pow(1.25f) + 0.16f * sampleNoise(t.u, t.v, 3f, 33) +
                spec.warmthOffset + (warmth - 2) * 0.2f
        }

        val landTiles = tiles.filter { it.land }
        val peak = threshold(landTiles, { it.rough }, MOUNTAINS[age.coerceIn(0, 4)])
        val hill = threshold(landTiles, { it.rough }, HILLS[age.coerceIn(0, 4)])
        val frozen = (if (spec.warmthOffset != 0f) -0.1f else -0.3f) + (if (warmth < 2) 0.12f else 0f)

        for (t in tiles) {
            val nearLand = NEXT.any { (a, b) -> tileAt(t.q + a, t.r + b)?.land == true }
            t.rgb = when {
                unknown -> UNKNOWN
                !t.land -> when {
                    t.warm < frozen -> ICE
                    nearLand -> COAST
                    else -> OCEAN
                }
                t.warm < 0.02f -> SNOW
                t.warm < 0.2f -> TUNDRA
                t.warm > 0.62f && t.wet < -0.24f -> DESERT
                t.wet < -0.02f -> PLAINS
                else -> GRASS
            }
            t.high = if (!t.land) 0 else if (t.rough >= peak) 2 else if (t.rough >= hill) 1 else 0
            t.wood = t.land && t.high < 2 && t.rgb !== DESERT && t.rgb !== SNOW &&
                sampleNoise(t.u, t.v, 4f, 34) + t.wet * 0.4f > 0.24f
            if (plain) {
                if (t.high == 2) t.high = 1
                if (t.wood) t.rgb = THICKET
                t.wood = false
            }
        }

        val deep = max(3, (heightPx * 0.02f).roundToInt())
        val s = min(widthPx.toFloat() / (3f * r + 2f), (heightPx - deep - 2f) / (S3 * (2f * r + 1f)))
        val cx = widthPx / 2f
        val cy = (heightPx - deep) / 2f
        val topPixels = IntArray(widthPx * heightPx)
        val qr = IntArray(2)
        val treeOut = FloatArray(3)
        val k = max(1f, widthPx / 180f)

        for (py in 0 until heightPx) {
            for (px in 0 until widthPx) {
                val x = (px - cx) / s
                val y = (py - cy) / s
                hexAt(x, y, qr)
                val t = tileAt(qr[0], qr[1]) ?: continue
                val lx = x - 1.5f * qr[0]
                val ly = y - S3 * (qr[1] + qr[0] / 2f)
                val slope = lx + ly
                val e = max(abs(ly), max(abs(ly * 0.5f + lx * 0.866f), abs(ly * 0.5f - lx * 0.866f))) / 0.866f
                var light = 0.9f + 0.24f * (noise(px * 0.5f / k + 3f, py * 0.5f / k) - 0.5f) +
                    0.25f * (soft(x * 0.7f + 5f, y * 0.7f, 2) - 0.5f)
                var cr = t.rgb[0]
                var cg = t.rgb[1]
                var cb = t.rgb[2]

                if (t.high > 0) {
                    val m = t.high == 2
                    val f = if (m) 1.5f else 0.9f
                    val fall = max(0f, 1f - e * e * 0.9f)
                    val z1 = soft(x * f + 50f, y * f + 50f, 3)
                    val z2 = soft(x * f + 50.16f, y * f + 50.16f, 3)
                    light += (z1 - z2) * (if (m) 3.9f else 2.6f) * fall -
                        slope * (if (m) 0.42f else 0.26f) * (if (e < 0.9f) 1f else 0.4f)
                    if (m) {
                        if (z1 * fall > 0.50f) {
                            cr = 214f; cg = 214f; cb = 214f
                        } else {
                            cr = 122f; cg = 114f; cb = 104f
                        }
                    } else {
                        cr = cr * 0.9f + 12f
                        cg = cg * 0.88f + 12f
                        cb = cb * 0.9f + 10f
                    }
                }
                if (t.wood && e < 0.93f) {
                    nearestTree(x, y, 0.5f, treeOut)
                    if (treeOut[0] < 0.56f) {
                        if (t.warm < 0.34f) {
                            cr = 46f; cg = 72f; cb = 50f
                        } else {
                            cr = 64f; cg = 86f; cb = 36f
                        }
                        light = 1.05f - (treeOut[1] + treeOut[2]) * 1.5f / 0.5f
                    } else {
                        light *= 0.7f
                    }
                }
                if (e > 0.90f) {
                    val dark = (e - 0.90f) * 10f
                    light *= 1f - 0.42f * dark
                    light -= slope * 0.10f * (1f - dark)
                } else if (e > 0.80f) {
                    light -= slope * 0.07f
                }

                val ri = (cr * light).roundToInt().coerceIn(0, 255)
                val gi = (cg * light).roundToInt().coerceIn(0, 255)
                val bi = (cb * light).roundToInt().coerceIn(0, 255)
                topPixels[py * widthPx + px] = (ri shl 24) or (gi shl 16) or (bi shl 8) or 0xFF
            }
        }

        val pixmap = Pixmap(widthPx, heightPx, Pixmap.Format.RGBA8888)
        // Wooden beveled base underneath the relief
        for (py in 0 until heightPx) {
            for (px in 0 until widthPx) {
                val top = topPixels[py * widthPx + px]
                if (top != 0) {
                    pixmap.drawPixel(px, py, top)
                } else {
                    var under = false
                    for (d in 1..deep) {
                        val sy = py - d
                        if (sy >= 0 && topPixels[sy * widthPx + px] != 0) {
                            under = true
                            break
                        }
                    }
                    if (under) {
                        val grad = px.toFloat() / max(1, widthPx - 1)
                        val wr = (90f + (42f - 90f) * grad).roundToInt()
                        val wg = (60f + (26f - 60f) * grad).roundToInt()
                        val wb = (37f + (15f - 37f) * grad).roundToInt()
                        pixmap.drawPixel(px, py, (wr shl 24) or (wg shl 16) or (wb shl 8) or 0xFF)
                    }
                }
            }
        }

        if (highlight) {
            // Crisp pale-ivory hexagonal selection outline around the thumbnail
            val borderW = max(2.5f, widthPx * 0.026f)
            val outlineR = (widthPx * 0.485f).coerceAtMost(heightPx * 0.44f)
            val ocy = heightPx * 0.50f
            val ocx = widthPx * 0.50f
            val innerO = outlineR * 0.8660254f
            for (py in 0 until heightPx) {
                val dy = abs(py - ocy)
                if (dy > outlineR + borderW) continue
                for (px in 0 until widthPx) {
                    val dx = abs(px - ocx)
                    val hDist = max(dx, dx * 0.5f + dy * 0.8660254f)
                    if (hDist in (innerO - borderW)..(innerO + 0.8f)) {
                        pixmap.drawPixel(px, py, (0xF2 shl 24) or (0xE9 shl 16) or (0xD2 shl 8) or 0xFF)
                    }
                }
            }
        }

        val texture = Texture(pixmap, true).apply {
            setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear)
        }
        pixmap.dispose()
        return texture
    }

    /**
     * Paints a calm cartographic hex preview of the currently active [gameInfo] around [viewingCiv]'s capital.
     * Fills the entire frame with softly shaded bevelled hexes and warm cartographic parchment fog for unexplored
     * tiles (strictly respecting fog of war).
     */
    fun paintLiveMap(gameInfo: GameInfo, viewingCiv: Civilization, widthPx: Int, heightPx: Int): Texture {
        val pixmap = Pixmap(widthPx, heightPx, Pixmap.Format.RGBA8888)
        // Rich dark-walnut/aged-parchment cartographic field
        for (py in 0 until heightPx) {
            for (px in 0 until widthPx) {
                val u = px.toFloat() / max(1, widthPx)
                val v = py.toFloat() / max(1, heightPx)
                val grain = (soft(u * 20f + 3f, v * 15f + 7f) - 0.5f) * 16f
                val vig = 1f - 0.28f * ((u - 0.5f) * (u - 0.5f) + (v - 0.5f) * (v - 0.5f)) * 4f
                val r = ((126f + grain) * vig).roundToInt().coerceIn(0, 255)
                val g = ((116f + grain * 0.9f) * vig).roundToInt().coerceIn(0, 255)
                val b = ((95f + grain * 0.7f) * vig).roundToInt().coerceIn(0, 255)
                pixmap.drawPixel(px, py, (r shl 24) or (g shl 16) or (b shl 8) or 0xFF)
            }
        }

        val centerTile = viewingCiv.getCapital()?.getCenterTile()
            ?: viewingCiv.units.getCivUnits().firstOrNull()?.currentTile
            ?: gameInfo.tileMap.values.firstOrNull()

        if (centerTile != null) {
            // Zoom closely into explored territory so explored tiles fill the landscape frame
            val scale = widthPx / 8.8f
            val hexR = scale * 0.61f
            val cx = widthPx / 2f
            val cy = heightPx / 2f
            val centerPos = centerTile.position

            data class ScreenTile(
                val sx: Float,
                val sy: Float,
                val explored: Boolean,
                val baseRgb: IntArray,
                val forest: Boolean,
                val mountain: Boolean,
                val hill: Boolean,
                val city: Boolean,
                val borderColor: Color?,
            )

            val tilesToDraw = ArrayList<ScreenTile>()
            for (tile in gameInfo.tileMap.values) {
                val dx = tile.position.x - centerPos.x
                val dy = tile.position.y - centerPos.y
                val wx = (dx - dy) * 0.8660254f * scale + cx
                val wy = heightPx - ((dx + dy) * 0.5f * scale + cy)
                if (wx < -hexR * 2 || wx > widthPx + hexR * 2 || wy < -hexR * 2 || wy > heightPx + hexR * 2) continue

                val explored = viewingCiv.hasExplored(tile)
                if (!explored) {
                    tilesToDraw.add(ScreenTile(wx, wy, false, intArrayOf(118, 108, 88), false, false, false, false, null))
                    continue
                }

                val baseName = tile.baseTerrain
                val rgb = when {
                    baseName == "Ocean" -> intArrayOf(38, 63, 82)
                    baseName == "Coast" || baseName == "Lakes" -> intArrayOf(64, 98, 114)
                    baseName == "Snow" -> intArrayOf(194, 198, 192)
                    baseName == "Tundra" -> intArrayOf(120, 130, 114)
                    baseName == "Desert" -> intArrayOf(176, 160, 118)
                    baseName == "Plains" -> intArrayOf(138, 142, 92)
                    baseName == "Grassland" -> intArrayOf(102, 126, 74)
                    else -> {
                        val c = tile.getBaseTerrain().getColor()
                        intArrayOf((c.r * 165f + 35f).roundToInt(), (c.g * 165f + 35f).roundToInt(), (c.b * 155f + 28f).roundToInt())
                    }
                }
                val isForest = tile.terrainFeatures.any { it.contains("Forest") || it.contains("Jungle") }
                val isMountain = tile.baseTerrain == "Mountain" || tile.isImpassible() && baseName.contains("Mountain")
                val isHill = tile.isHill()
                if (isHill) {
                    rgb[0] = (rgb[0] * 0.90f + 14f).roundToInt()
                    rgb[1] = (rgb[1] * 0.88f + 12f).roundToInt()
                    rgb[2] = (rgb[2] * 0.84f + 10f).roundToInt()
                }
                if (isForest) {
                    rgb[0] = (rgb[0] * 0.72f + 10f).roundToInt()
                    rgb[1] = (rgb[1] * 0.82f + 12f).roundToInt()
                    rgb[2] = (rgb[2] * 0.68f + 8f).roundToInt()
                }
                val owner = tile.getOwner()
                val borderCol = if (owner != null && (viewingCiv.isSpectator || owner == viewingCiv || viewingCiv.knows(owner))) {
                    Nation.enamelColor(owner.nation)
                } else null
                tilesToDraw.add(ScreenTile(wx, wy, true, rgb, isForest, isMountain, isHill, tile.isCityCenter(), borderCol))
            }

            tilesToDraw.sortBy { it.sy }

            for (t in tilesToDraw) {
                val x0 = max(0, (t.sx - hexR - 2).toInt())
                val x1 = min(widthPx - 1, (t.sx + hexR + 2).toInt())
                val y0 = max(0, (t.sy - hexR - 2).toInt())
                val y1 = min(heightPx - 1, (t.sy + hexR + 2).toInt())
                val innerR = hexR * 0.8660254f
                for (py in y0..y1) {
                    val dy = abs(py - t.sy)
                    if (dy > hexR) continue
                    for (px in x0..x1) {
                        val dx = abs(px - t.sx)
                        val hDist = max(dx, dx * 0.5f + dy * 0.8660254f)
                        if (hDist > innerR) continue
                        val edgeFactor = hDist / innerR
                        val grain = (soft(px * 0.08f, py * 0.08f) - 0.5f) * 18f
                        var r = t.baseRgb[0] + grain
                        var g = t.baseRgb[1] + grain * 0.9f
                        var b = t.baseRgb[2] + grain * 0.75f

                        val u = px.toFloat() / max(1, widthPx)
                        val v = py.toFloat() / max(1, heightPx)
                        val vig = 1f - 0.24f * ((u - 0.5f) * (u - 0.5f) + (v - 0.5f) * (v - 0.5f)) * 4f
                        val shade = (1f + ((t.sy - py) / hexR) * 0.09f + ((t.sx - px) / hexR) * 0.05f) * vig
                        r *= shade; g *= shade; b *= shade

                        if (t.explored && t.borderColor != null) {
                            if (edgeFactor > 0.87f) {
                                r = r * 0.30f + 225f * 0.50f + t.borderColor.r * 255f * 0.20f
                                g = g * 0.30f + 195f * 0.50f + t.borderColor.g * 255f * 0.20f
                                b = b * 0.30f + 110f * 0.50f + t.borderColor.b * 255f * 0.20f
                            } else {
                                r = r * 0.90f + t.borderColor.r * 255f * 0.10f
                                g = g * 0.90f + t.borderColor.g * 255f * 0.10f
                                b = b * 0.90f + t.borderColor.b * 255f * 0.10f
                            }
                        }
                        if (edgeFactor > 0.94f) {
                            val dim = if (t.explored) 0.72f else 0.88f
                            r *= dim; g *= dim; b *= dim
                        }
                        pixmap.drawPixel(
                            px,
                            py,
                            (r.roundToInt().coerceIn(0, 255) shl 24) or
                                (g.roundToInt().coerceIn(0, 255) shl 16) or
                                (b.roundToInt().coerceIn(0, 255) shl 8) or 0xFF,
                        )
                    }
                }

                if (!t.explored) continue

                if (t.forest) {
                    val tr = max(2, (hexR * 0.18f).roundToInt())
                    val offsets = arrayOf(-0.36f to -0.14f, 0.26f to -0.24f, -0.08f to 0.26f, 0.32f to 0.14f, 0.02f to -0.02f)
                    for ((ox, oy) in offsets) {
                        val tx = (t.sx + ox * hexR).roundToInt()
                        val ty = (t.sy + oy * hexR).roundToInt()
                        pixmap.setColor(0.14f, 0.24f, 0.11f, 0.85f)
                        pixmap.fillCircle(tx, ty + 1, tr)
                        pixmap.setColor(0.24f, 0.36f, 0.17f, 0.9f)
                        pixmap.fillCircle(tx - 1, ty - 1, max(1, (tr * 0.78f).roundToInt()))
                    }
                }

                if (t.mountain) {
                    val mw = (hexR * 0.44f).roundToInt()
                    val mh = (hexR * 0.54f).roundToInt()
                    val bx = t.sx.roundToInt()
                    val by = (t.sy + hexR * 0.22f).roundToInt()
                    pixmap.setColor(0.36f, 0.34f, 0.30f, 1f)
                    pixmap.fillTriangle(bx - mw, by, bx, by - mh, bx + mw, by)
                    pixmap.setColor(0.55f, 0.53f, 0.48f, 1f)
                    pixmap.fillTriangle(bx - mw, by, bx, by - mh, bx, by)
                    pixmap.setColor(0.78f, 0.76f, 0.72f, 1f)
                    pixmap.fillTriangle(bx - mw / 3, by - (mh * 2) / 3, bx, by - mh, bx + mw / 3, by - (mh * 2) / 3)
                }

                if (t.city) {
                    val cr = max(4, (hexR * 0.38f).roundToInt())
                    pixmap.setColor(0.16f, 0.13f, 0.10f, 1f)
                    pixmap.fillCircle(t.sx.roundToInt(), t.sy.roundToInt(), cr + 2)
                    pixmap.setColor(0.84f, 0.75f, 0.56f, 1f)
                    pixmap.fillCircle(t.sx.roundToInt(), t.sy.roundToInt(), cr)
                    pixmap.setColor(0.62f, 0.34f, 0.22f, 1f)
                    pixmap.fillCircle(t.sx.roundToInt(), t.sy.roundToInt(), max(2, cr - 2))
                }
            }
        }

        val texture = Texture(pixmap, true).apply {
            setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear)
        }
        pixmap.dispose()
        return texture
    }
}
