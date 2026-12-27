package com.unciv.renderer3d.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.GL30
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.badlogic.gdx.graphics.glutils.GLFrameBuffer
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Frustum
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import com.unciv.models.metadata.GameSettings
import com.unciv.renderer3d.map.ClimateGrid
import com.unciv.renderer3d.map.HexGeometry
import com.unciv.renderer3d.map.RenderMap
import com.unciv.renderer3d.terrain.ChunkData
import com.unciv.renderer3d.map.OverlayGrid
import com.unciv.renderer3d.terrain.ChunkMesher
import com.unciv.renderer3d.terrain.PropType
import com.unciv.renderer3d.terrain.TerrainField
import com.unciv.renderer3d.units.Atmosphere
import com.unciv.renderer3d.units.BattleEffects
import com.unciv.renderer3d.units.UnitLayer
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * All that a quality changes.
 * @property shadowMaps 2 have a sharper one for what is close
 * @property detail Up to which distance there are detailed models and small things, 1 being the usual
 * @property resolution Of the map, relative to the window's width and height. The interface always has all pixels.
 * @property simpleShaders Fewer texture reads for the ground and for the edges of shadows
 */
class QualitySettings(
    val shadowMapSize: Int = 2048, val multisampling: Int = 4, val shadowMaps: Int = 2, val detail: Float = 1f,
    val resolution: Float = 1f, val simpleShaders: Boolean = false
) {
    /** For [ShaderLibrary.switches] */
    val switches = setOfNotNull("ONE_SHADOW_MAP".takeIf { shadowMaps == 1 }, "SIMPLE".takeIf { simpleShaders })

    fun with(shadowMapSize: Int, multisampling: Int) = QualitySettings(shadowMapSize, multisampling, shadowMaps, detail, resolution, simpleShaders)

    companion object {
        val presets = linkedMapOf(
            "low" to QualitySettings(1024, 0, shadowMaps = 1, detail = 0.5f, resolution = 0.6f, simpleShaders = true),
            "medium" to QualitySettings(2048, 2, detail = 0.75f, resolution = 0.75f),
            "high" to QualitySettings(2048, 4),
            "ultra" to QualitySettings(4096, 4),
        )

        fun of(setting: GameSettings.MapQuality3D) = presets.getValue(setting.name.lowercase())
    }
}

/**
 * Draws a [RenderMap] into the current backbuffer or a given framebuffer. Requires an OpenGL 3.3 capable context with [Gdx.gl30].
 *
 * Holds no reference to any screen, so it can outlive the WorldScreen instances Unciv creates each turn.
 */
class MapRenderer3D(private val shaders: ShaderLibrary, quality: QualitySettings = QualitySettings()) : Disposable {
    /** May be changed at any time */
    var quality = quality
        set(value) {
            if (value === field) return
            field = value
            disposeTargets()
            cascades.dispose()
            disposeShadowProps()
            staleShadows.clear()
            cascades = StableCascades(value.shadowMapSize, value.shadowMaps)
            frame = 0
        }
    var look = LookPreset()
    val camera = StrategyCamera()
    private val effects = EffectLayer()
    /** For profiling */
    val effectCount get() = effects.count
    val units = UnitLayer(BattleEffects(effects))
    val atmosphere = Atmosphere(effects)
    /** Whether something is moving that will come to rest */
    val isAnimating get() = units.isAnimating || effects.isActive || staleShadows.isNotEmpty()
    /** Map plane center of the highlighted hex */
    var selected: Pair<Float, Float>? = null

    var drawnTriangles = 0L
        private set

    enum class Pass { Shadows, Units, Props, Ground, Copy, Water, Effects, Final }
    /** Hears which part of the picture is drawn next, and `null` after the last. Only for measuring. */
    var onPass: ((Pass?) -> Unit)? = null

    /** The mesh's indices hold [triangles] for the fine level, followed by [coarseTriangles] */
    private class Part(val mesh: Mesh, val triangles: Int, val coarseTriangles: Int = 0)
    private class Chunk(val terrain: Part, val water: Part?, val props: Map<PropType, FloatArray>, val decals: List<Part>, val center: Vector3, val halfSize: Vector3) {
        private var cleared = props
        private var borders = OverlayGrid.EMPTY.borders

        /** The same object as long as borders stay the same */
        fun getProps(grid: OverlayGrid): Map<PropType, FloatArray> {
            if (grid.borders != borders) {
                borders = grid.borders
                cleared = PropLayer.clearBorders(props, grid)
            }
            return cleared
        }
    }

    private val chunks = ArrayList<Chunk>()
    private var wrapWidth = 0f
    private val textures = SceneTextures()
    val overlays = OverlayRenderer()
    private var cascades = StableCascades(quality.shadowMapSize, quality.shadowMaps)
    private val screenTriangle = Mesh(true, 3, 0, VertexAttribute(Usage.Position, 3, ShaderProgram.POSITION_ATTRIBUTE))
        .apply { setVertices(FloatArray(9)) }
    /** With several samples for each pixel. Without antialiasing the same as [resolved]. */
    private var scene: FrameBuffer? = null
    private var resolved: FrameBuffer? = null
    private var waterLayer: FrameBuffer? = null
    private var frame = 0
    /** Those to draw again, the one that has waited longest first */
    private val staleShadows = LinkedHashSet<DepthShadowLight>()
    private val lastShadowCenter = Vector3(Float.MAX_VALUE, 0f, 0f)
    private val coarse get() = StrategyCamera.distance(camera.zoom) > COARSE_TERRAIN * quality.detail

    private val toSun = Vector3()
    private val sunColor = Color()
    private val shadowMatrices = FloatArray(32)
    private var time = 0f

    init {
        checkNotNull(Gdx.gl30) { "3D rendering needs an OpenGL 3 context" }
    }

    /** Which of [chunks] were added for each key, see [putChunk] */
    private val keyedChunks = HashMap<Any, List<Chunk>>()

    /** Starts over with an empty map, to be filled by [putChunk] */
    fun reset(wrapColumns: Int) {
        clearChunks()
        wrapWidth = wrapColumns * HexGeometry.COLUMN_WIDTH
        effects.clear()
    }

    /** Uploads chunks, replacing what was there for the same [key] */
    fun putChunk(key: Any, parts: List<ChunkData>) {
        val uploaded = parts.map { upload(it) }
        removeChunk(key)
        keyedChunks[key] = uploaded
        chunks += uploaded
    }

    fun removeChunk(key: Any) {
        val removed = keyedChunks.remove(key) ?: return
        chunks.removeAll(removed)
        removed.forEach { dispose(it) }
    }

    fun setMap(map: RenderMap) {
        reset(map.wrapColumns)
        setClimate(map)
        val mesher = ChunkMesher(map)
        for (hexes in mesher.chunks().values) chunks += upload(mesher.build(hexes))
        for (data in mesher.buildParchment()) chunks += upload(data)
    }

    private fun upload(data: ChunkData): Chunk {
        val low = Vector3(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE)
        val high = Vector3(-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
        for (i in data.terrainVertices.indices step ChunkMesher.TERRAIN_FLOATS) {
            val x = data.terrainVertices[i]
            val y = data.terrainVertices[i + 1]
            val z = data.terrainVertices[i + 2]
            low.set(min(low.x, x), min(low.y, y), min(low.z, z))
            high.set(max(high.x, x), max(high.y, y), max(high.z, z))
        }
        high.y = max(high.y, TerrainField.WATER_LEVEL)
        if (data.props.isNotEmpty()) high.y += if (data.props.keys.any { it.isWonder }) TALLEST_WONDER else TALLEST_PROP
        fun bytes(name: String) = VertexAttribute(Usage.Generic, 4, GL20.GL_UNSIGNED_BYTE, true, name)
        fun floats(count: Int, name: String) = VertexAttribute(Usage.Generic, count, name)
        fun mesh(vertices: FloatArray, indices: ShortArray, vararg attributes: VertexAttribute): Mesh {
            val floatsPerVertex = attributes.sumOf { it.sizeInBytes } / 4
            return Mesh(true, vertices.size / floatsPerVertex, indices.size, *attributes).apply {
                setVertices(vertices)
                setIndices(indices)
            }
        }

        val terrain = mesh(data.terrainVertices, data.terrainIndices + data.coarseTerrainIndices,
            floats(3, "a_position"), floats(3, "a_normal"), bytes("a_biomes"), bytes("a_features"), bytes("a_state"), floats(1, "a_river"))
        val water = if (data.waterIndices.isEmpty()) null
            else mesh(data.waterVertices, data.waterIndices + data.coarseWaterIndices, floats(2, "a_position"), floats(1, "a_depth"), floats(1, "a_river"), bytes("a_state"), bytes("a_flow"))
        val decals = data.decals.map { (isFogged, geometry) ->
            val mesh = geometry.toMesh()
            mesh.enableInstancedRendering(true, 1, floats(4, "i_position"), floats(4, "i_look"))
            mesh.setInstanceData(floatArrayOf(0f, 0f, 0f, 1f, 1f, 0f, 0.5f, if (isFogged) 1f else 0f))
            Part(mesh, geometry.indices.size / 3)
        }
        return Chunk(
            Part(terrain, data.terrainIndices.size / 3, coarseTriangles = data.coarseTerrainIndices.size / 3),
            water?.let { Part(it, data.waterIndices.size / 3, coarseTriangles = data.coarseWaterIndices.size / 3) }, data.props.filterValues { it.isNotEmpty() }, decals,
            Vector3(low).add(high).scl(0.5f), Vector3(high).sub(low).scl(0.5f)
        )
    }

    /** @param idleDelta The same for water, clouds, birds and chimneys */
    fun update(delta: Float, idleDelta: Float = delta) {
        time += idleDelta
        effects.update(delta, idleDelta)
        camera.update(delta)
    }

    /** Whether something of the size of a unit at a point of the map plane may be in the picture, or cast its shadow into it */
    fun isInSight(x: Float, y: Float) = camera.frustum.sphereInFrustum(x, 0.4f, -y, 2.5f)

    fun render(target: FrameBuffer?, width: Int, height: Int) {
        if (width <= 0 || height <= 0) return // Minimized
        drawnTriangles = 0
        shaders.switches = quality.switches
        prepareTargets(width, height)
        updateLight()
        updateClearings()
        val parts = chooseShadows()
        frame++
        cascades.update(camera, Vector3(toSun).scl(-1f), parts)
        onPass?.invoke(Pass.Shadows)
        renderShadows(parts)

        onPass?.invoke(Pass.Units)
        val scene = scene!!
        scene.begin()
        Gdx.gl.glClearColor(0.5f, 0.4f, 0.26f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glDisable(GL20.GL_BLEND)
        renderOpaque()
        scene.end()
        onPass?.invoke(Pass.Copy)
        if (scene !== resolved) resolve(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        // Water refracts what has been drawn so far, so it needs a target of its own. It compares depths by itself.
        onPass?.invoke(Pass.Water)
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        waterLayer!!.begin()
        Gdx.gl.glClearColor(0f, 0f, 0f, 0f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        renderWater()
        onPass?.invoke(Pass.Effects)
        if (effects.isVisible) {
            val effect = shaders.get("effect")
            bindScene(effect)
            effect.sampler("u_sceneDepth", 4) { resolved!!.textureAttachments[1].bind(it) }
            effect.setUniformf("u_planes", camera.near, camera.far)
            effects.draw(effect, camera)
        }
        waterLayer!!.end()

        onPass?.invoke(Pass.Final)
        if (target != null) target.begin() else Gdx.gl.glViewport(0, 0, Gdx.graphics.backBufferWidth, Gdx.graphics.backBufferHeight)
        val post = shaders.get("post")
        post.bind()
        resolved!!.colorBufferTexture.bind(0)
        post.setUniformi("u_scene", 0)
        waterLayer!!.colorBufferTexture.bind(1)
        post.setUniformi("u_water", 1)
        post.setUniformf("u_exposure", look.exposure)
        screenTriangle.render(post, GL20.GL_TRIANGLES, 0, 3)
        target?.end()
        onPass?.invoke(null)
        // Leave the state Scene2D batches expect
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0)
    }

    /** One shadow map per frame at most: the other keeps the matrix it was drawn with, so it stays correct where it reaches */
    private fun chooseShadows(): List<DepthShadowLight> {
        val all = cascades.all
        val moved = lastShadowCenter.dst(camera.position) / camera.position.y
        lastShadowCenter.set(camera.position)
        if (moved > 0.3f || frame == 0) {
            staleShadows.clear()
            return all
        }
        if (moved > 0.04f || units.hasMovedShadows) staleShadows += all
        // A single one would otherwise be drawn in every frame
        val next = if (all.size > 1 || frame % 2 == 0) staleShadows.firstOrNull() else null
        // While only the wind blows, less than that will do
        val light = next ?: (if (frame % 2 == 0) all.getOrNull(frame / 2 % 2) else null) ?: return emptyList()
        staleShadows -= light
        return listOf(light)
    }

    private fun resolve(bits: Int) {
        val gl = Gdx.gl30
        gl.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, scene!!.framebufferHandle)
        gl.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, resolved!!.framebufferHandle)
        gl.glBlitFramebuffer(0, 0, scene!!.width, scene!!.height, 0, 0, scene!!.width, scene!!.height, bits, GL20.GL_NEAREST)
        GLFrameBuffer.unbind()
    }

    private fun prepareTargets(fullWidth: Int, fullHeight: Int) {
        val width = ceil(fullWidth * quality.resolution).toInt()
        val height = ceil(fullHeight * quality.resolution).toInt()
        if (scene?.width == width && scene?.height == height) return
        disposeTargets()
        camera.viewportWidth = fullWidth.toFloat()
        camera.viewportHeight = fullHeight.toFloat()
        camera.update(0f)
        resolved = GLFrameBuffer.FrameBufferBuilder(width, height)
            .addFloatAttachment(GL30.GL_R11F_G11F_B10F, GL20.GL_RGB, GL20.GL_FLOAT, false)
            .addDepthTextureAttachment(GL30.GL_DEPTH_COMPONENT24, GL20.GL_UNSIGNED_INT).build()
        waterLayer = GLFrameBuffer.FrameBufferBuilder(width, height)
            .addFloatAttachment(GL30.GL_RGBA16F, GL20.GL_RGBA, GL20.GL_FLOAT, false).build()
        waterLayer!!.colorBufferTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) // It may get enlarged
        scene = if (quality.multisampling > 1) GLFrameBuffer.FrameBufferBuilder(width, height, quality.multisampling)
                .addColorRenderBuffer(GL30.GL_R11F_G11F_B10F).addDepthRenderBuffer(GL30.GL_DEPTH_COMPONENT24).build()
            else resolved
        resolved!!.colorBufferTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        resolved!!.textureAttachments[1].setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
    }

    private fun updateLight() {
        val azimuth = look.sunAzimuth * PI.toFloat() / 180
        val elevation = look.sunElevation * PI.toFloat() / 180
        toSun.set(sin(azimuth) * cos(elevation), sin(elevation), -cos(azimuth) * cos(elevation))
        sunColor.set(look.sunRed, look.sunGreen, look.sunBlue, 1f)
    }

    private fun ShaderProgram.has(name: String) = fetchUniformLocation(name, false) >= 0
    private fun ShaderProgram.put(name: String, value: Float) { if (has(name)) setUniformf(name, value) }
    private fun ShaderProgram.sampler(name: String, unit: Int, bind: (Int) -> Unit) {
        if (!has(name)) return
        bind(unit)
        setUniformi(name, unit)
    }
    private fun ShaderProgram.put(name: String, x: Float, y: Float, z: Float) { if (has(name)) setUniformf(name, x, y, z) }

    private fun bindScene(shader: ShaderProgram) {
        shader.bind()
        shader.setUniformMatrix("u_viewProjection", camera.combined)
        shader.put("u_sunDirection", toSun.x, toSun.y, toSun.z)
        val sun = look.sunStrength
        shader.put("u_sunColor", sunColor.r * sun, sunColor.g * sun, sunColor.b * sun)
        val ambient = look.ambientStrength
        shader.put("u_skyColor", 0.50f * ambient, 0.58f * ambient, 0.68f * ambient)
        shader.put("u_groundColor", 0.27f * ambient, 0.24f * ambient, 0.19f * ambient)
        shader.put("u_cameraPosition", camera.position.x, camera.position.y, camera.position.z)
        shader.put("u_saturation", look.saturation)
        if (shader.has("u_haze")) shader.setUniformf("u_haze", look.hazeRed, look.hazeGreen, look.hazeBlue, look.hazeDensity)
        shader.put("u_hazeStart", look.hazeStart)
        cascades.near.projViewTrans.`val`.copyInto(shadowMatrices, 0)
        cascades.far.projViewTrans.`val`.copyInto(shadowMatrices, 16)
        if (shader.has("u_shadowMatrix[0]") || shader.has("u_shadowMatrix")) shader.setUniformMatrix4fv("u_shadowMatrix", shadowMatrices, 0, 32)
        if (shader.has("u_shadowTexel")) shader.setUniformf("u_shadowTexel", cascades.near.texelSize, cascades.far.texelSize)
        shader.put("u_shadowStrength", look.shadowStrength)
        shader.put("u_shadowBias", look.shadowBias)
        shader.put("u_time", time)
        shader.put("u_clouds", time * 0.0011f, time * 0.0007f, look.cloudShadows)
        shader.put("u_wind", look.wind)
        shader.put("u_detail", 1 - TerrainField.smoothstep(0.45f, 1f, camera.zoom))
        shader.sampler("u_noise", 0) { textures.noise.bind(it) }
        shader.sampler("u_shadowNear", 1) { cascades.near.depthTexture.bind(it) }
        shader.sampler("u_shadowFar", 2) { cascades.far.depthTexture.bind(it) }
        shader.sampler("u_groundDetail", 3) { textures.groundDetail.bind(it) }
        shader.sampler("u_groundRelief", 4) { textures.groundRelief.bind(it) }
        shader.sampler("u_props", 3) { textures.props.bind(it) }
        overlays.bind(shader, 5)
        climate.let { grid ->
            if (grid != null) shader.sampler("u_climate", 6) { climateTexture!!.bind(it) } else shader.sampler("u_climate", 6) { textures.black.bind(it) }
            if (shader.has("u_climateArea")) shader.setUniformf("u_climateArea", grid?.x ?: 0f, grid?.y ?: 0f, 1 / (grid?.width ?: 1f), 1 / (grid?.height ?: 1f))
        }
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0)
    }

    private var climate: ClimateGrid? = null
    private var climateTexture: Texture? = null
    private var climateHash = 0

    /** For light and haze by region */
    fun setClimate(map: RenderMap) {
        val hash = ClimateGrid.hash(map)
        if (hash == climateHash) return
        climateHash = hash
        climateTexture?.dispose()
        climateTexture = null
        val grid = ClimateGrid.of(map)
        climate = grid
        if (grid == null) return
        val pixmap = Pixmap(grid.columns, grid.rows, Pixmap.Format.RGBA8888)
        pixmap.pixels.put(grid.pixels)
        pixmap.pixels.position(0)
        climateTexture = Texture(pixmap).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            setWrap(if (grid.wraps) Texture.TextureWrap.Repeat else Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge)
        }
        pixmap.dispose()
    }

    /** Calls [action] for each copy of each chunk in sight, and how far it is shifted */
    private inline fun forVisible(frustum: Frustum, action: (Chunk, Float) -> Unit) {
        val copies = if (wrapWidth > 0) 2 else 0
        for (copy in -copies..copies) {
            val offset = copy * wrapWidth
            for (chunk in chunks) {
                val c = chunk.center
                val h = chunk.halfSize
                if (frustum.boundsInFrustum(c.x + offset, c.y, c.z, h.x, h.y, h.z)) action(chunk, offset)
            }
        }
    }

    private inline fun drawVisible(frustum: Frustum, shader: ShaderProgram, draw: (Chunk) -> Unit) {
        var last = Float.NaN
        forVisible(frustum) { chunk, offset ->
            if (offset != last) shader.setUniformf("u_offset", offset, 0f, 0f)
            last = offset
            draw(chunk)
        }
    }

    private val clearings = FloatArray(MAX_CLEARINGS * 2)
    private var clearingCount = 0

    private val props = PropLayer()
    private val shadowProps = HashMap<DepthShadowLight, PropLayer>()

    private fun disposeShadowProps() {
        shadowProps.values.forEach { it.dispose() }
        shadowProps.clear()
    }

    /** Chooses the units nearest to the center of the view. From far away nobody would notice. */
    private fun updateClearings() {
        clearingCount = 0
        if (StrategyCamera.distance(camera.zoom) > COARSE_TERRAIN) return
        val positions = units.positions
        // Those in front hide more than those behind
        val length = max(0.01f, sqrt(camera.direction.x * camera.direction.x + camera.direction.z * camera.direction.z))
        val towardsX = -camera.direction.x / length * 0.07f
        val towardsZ = -camera.direction.z / length * 0.07f
        val nearest = (0 until positions.size / 2).sortedBy {
            val dx = positions[it * 2] - camera.targetX
            val dy = positions[it * 2 + 1] - camera.targetY
            dx * dx + dy * dy
        }
        for (i in nearest.take(MAX_CLEARINGS)) {
            clearings[clearingCount * 2] = positions[i * 2] + towardsX
            clearings[clearingCount++ * 2 + 1] = -positions[i * 2 + 1] + towardsZ
        }
    }

    private fun putClearings(shader: ShaderProgram) {
        if (clearingCount > 0) shader.setUniform2fv("u_clearing", clearings, 0, clearingCount * 2)
    }

    /** The level of detail depends on zoom, not on each chunk's distance: it then never differs within one picture */
    private fun drawProps(layer: PropLayer, frustum: Frustum, shader: ShaderProgram, simpleBeyond: Float, small: Boolean) {
        val props = ArrayList<Map<PropType, FloatArray>>()
        val offsets = ArrayList<Float>()
        forVisible(frustum) { chunk, offset ->
            if (chunk.props.isNotEmpty()) { props += chunk.getProps(overlays.grid); offsets += offset }
        }
        layer.set(props, offsets, isSimple = StrategyCamera.distance(camera.zoom) > simpleBeyond * quality.detail)
        drawnTriangles += layer.draw(shader, small, clearingCount)
    }

    private fun draw(part: Part, shader: ShaderProgram) {
        val useCoarse = part.coarseTriangles > 0 && coarse
        val triangles = if (useCoarse) part.coarseTriangles else part.triangles
        part.mesh.render(shader, GL20.GL_TRIANGLES, if (useCoarse) part.triangles * 3 else 0, triangles * 3)
        drawnTriangles += triangles
    }

    private fun renderShadows(parts: List<DepthShadowLight>) {
        val terrain = shaders.get("terrain.vert", "depth.frag")
        val prop = shaders.get("prop.vert", "depth_prop.frag")
        for (light in parts) {
            light.begin()
            Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
            Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
            Gdx.gl.glDepthMask(true)
            Gdx.gl.glDisable(GL20.GL_BLEND)
            Gdx.gl.glEnable(GL20.GL_POLYGON_OFFSET_FILL)
            Gdx.gl.glPolygonOffset(1.5f, 2f)
            Gdx.gl.glColorMask(false, false, false, false)
            val shadowCamera = light.camera
            terrain.bind()
            terrain.setUniformMatrix("u_viewProjection", shadowCamera.combined)
            drawVisible(shadowCamera.frustum, terrain) { draw(it.terrain, terrain) }
            prop.bind()
            prop.setUniformMatrix("u_viewProjection", shadowCamera.combined)
            prop.put("u_time", time)
            prop.put("u_wind", look.wind)
            putClearings(prop)
            prop.sampler("u_props", 3) { textures.props.bind(it) }
            drawProps(shadowProps.getOrPut(light) { PropLayer() }, shadowCamera.frustum, prop, SHADOW_DETAIL, light !== cascades.far && !coarse)
            val unit = shaders.get("unit.vert", "depth_prop.frag")
            unit.bind()
            unit.setUniformMatrix("u_viewProjection", shadowCamera.combined)
            unit.sampler("u_props", 3) { textures.props.bind(it) }
            units.draw(unit)
            Gdx.gl.glDisable(GL20.GL_POLYGON_OFFSET_FILL)
            Gdx.gl.glColorMask(true, true, true, true)
            light.end()
        }
    }

    private fun renderOpaque() {
        val unit = shaders.get("unit.vert", "prop.frag")
        bindScene(unit)
        // Markings are for the ground, and would change the colors of nations
        if (unit.has("u_overlayGrid")) unit.setUniformi("u_overlayGrid", 0, 0, 0, 0)
        unit.put("u_multisampled", if (quality.multisampling > 1) 1f else 0f)
        units.draw(unit)
        drawnTriangles += units.triangles

        onPass?.invoke(Pass.Props)
        // Before the ground, as they hide a lot of its more expensive pixels
        val prop = shaders.get("prop")
        bindScene(prop)
        prop.put("u_multisampled", if (quality.multisampling > 1) 1f else 0f)
        putClearings(prop)
        // Soft leaf edges without sorting
        if (quality.multisampling > 1) Gdx.gl.glEnable(GL20.GL_SAMPLE_ALPHA_TO_COVERAGE)
        drawProps(props, camera.frustum, prop, PROP_DETAIL, StrategyCamera.distance(camera.zoom) < SMALL_PROPS * quality.detail)
        // Slightly closer than the ground they lie on, which has a different triangulation
        Gdx.gl.glEnable(GL20.GL_POLYGON_OFFSET_FILL)
        Gdx.gl.glPolygonOffset(-3f, -12f)
        prop.setUniformi("u_clearings", -1)
        drawVisible(camera.frustum, prop) { chunk -> chunk.decals.forEach { draw(it, prop) } }
        Gdx.gl.glDisable(GL20.GL_POLYGON_OFFSET_FILL)
        Gdx.gl.glDisable(GL20.GL_SAMPLE_ALPHA_TO_COVERAGE)

        onPass?.invoke(Pass.Ground)
        val terrain = shaders.get("terrain")
        bindScene(terrain)
        terrain.put("u_roughness", look.groundRoughness)
        terrain.put("u_gridOpacity", look.gridOpacity)
        val selected = selected
        terrain.put("u_selected", selected?.first ?: 0f, selected?.second ?: 0f, if (selected == null) 0f else 0.9f)
        drawVisible(camera.frustum, terrain) { draw(it.terrain, terrain) }
        overlays.renderArrows(shaders.get("arrow"), camera.combined, wrapWidth, quality.multisampling > 1)
    }

    private fun renderWater() {
        val water = shaders.get("water")
        bindScene(water)
        water.put("u_time", time * look.waterSpeed)
        water.put("u_shallowColor", look.waterRed, look.waterGreen, look.waterBlue)
        val deep = 1 - look.waterDepthDarkening
        water.put("u_deepColor", look.waterRed * deep, look.waterGreen * deep * 1.1f, look.waterBlue * deep * 1.55f)
        water.put("u_foam", look.foam)
        water.put("u_waves", look.waves)
        water.put("u_clarity", look.waterClarity)
        water.put("u_reflection", look.waterReflection)
        water.sampler("u_scene", 3) { resolved!!.colorBufferTexture.bind(it) }
        water.sampler("u_sceneDepth", 4) { resolved!!.textureAttachments[1].bind(it) }
        if (water.has("u_planes")) water.setUniformf("u_planes", camera.near, camera.far)
        drawVisible(camera.frustum, water) { chunk -> chunk.water?.let { draw(it, water) } }
    }

    /** Position of a map plane point within the near shadow map in texels, for verifying shadow stability */
    fun shadowTexelPosition(x: Float, y: Float): Vector3 {
        cascades.update(camera, Vector3(toSun).scl(-1f))
        val size = quality.shadowMapSize / 2f
        return Vector3(x, 0f, -y).prj(cascades.near.camera.combined).scl(size, size, 1f)
    }

    private fun dispose(chunk: Chunk) {
        chunk.terrain.mesh.dispose()
        chunk.water?.mesh?.dispose()
        chunk.decals.forEach { it.mesh.dispose() }
    }

    private fun clearChunks() {
        chunks.forEach { dispose(it) }
        chunks.clear()
        keyedChunks.clear()
    }

    private fun disposeTargets() {
        if (scene !== resolved) scene?.dispose()
        resolved?.dispose()
        waterLayer?.dispose()
        scene = null
        resolved = null
        waterLayer = null
    }

    override fun dispose() {
        clearChunks()
        disposeTargets()
        props.dispose()
        disposeShadowProps()
        units.dispose()
        effects.dispose()
        cascades.dispose()
        climateTexture?.dispose()
        textures.dispose()
        overlays.dispose()
        screenTriangle.dispose()
    }

    private companion object {
        /** As in prop.vert */
        const val MAX_CLEARINGS = 32
        const val TALLEST_PROP = 0.6f
        const val TALLEST_WONDER = 1.2f
        /** Camera distances from which props use simpler models */
        const val PROP_DETAIL = 17f
        const val SHADOW_DETAIL = 0f
        const val COARSE_TERRAIN = 20f
        const val SMALL_PROPS = 30f
    }
}
