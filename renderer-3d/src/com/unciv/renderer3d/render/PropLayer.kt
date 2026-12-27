package com.unciv.renderer3d.render

import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.utils.Disposable
import com.unciv.renderer3d.terrain.ChunkMesher
import com.unciv.renderer3d.terrain.PropType

/**
 * The props of all chunks in one view, which is the camera's or that of a shadow map. All of a type are drawn at once,
 * as a call for each chunk would cost more than its few trees. They are collected anew only when other chunks come into view.
 */
class PropLayer : Disposable {
    private class Batch(val mesh: Mesh, val triangles: Int, val capacity: Int) { var count = 0 }

    private val batches = HashMap<Pair<PropType, Boolean>, Batch>()
    /** What [batches] hold: props of each chunk, how far it is shifted, and the level of detail */
    private var chunks: List<Map<PropType, FloatArray>> = emptyList()
    private var offsets: List<Float> = emptyList()
    private var isSimple = false
    private var buffer = FloatArray(0)

    /** @param offsets How far each of the [chunks] is shifted along x, as the map may wrap around */
    fun set(chunks: List<Map<PropType, FloatArray>>, offsets: List<Float>, isSimple: Boolean) {
        val isSame = isSimple == this.isSimple && offsets == this.offsets && chunks.size == this.chunks.size && chunks.indices.all { chunks[it] === this.chunks[it] }
        if (isSame) return
        this.chunks = chunks
        this.offsets = offsets
        this.isSimple = isSimple
        batches.values.forEach { it.count = 0 }
        for (type in chunks.flatMapTo(LinkedHashSet()) { it.keys }) collect(type)
    }

    private fun collect(type: PropType) {
        val size = chunks.sumOf { it[type]?.size ?: 0 }
        if (size == 0) return
        if (buffer.size < size) buffer = FloatArray(size * 3 / 2)
        var at = 0
        for ((i, chunk) in chunks.withIndex()) {
            val instances = chunk[type] ?: continue
            instances.copyInto(buffer, at)
            for (x in at until at + instances.size step ChunkMesher.INSTANCE_FLOATS) buffer[x] += offsets[i]
            at += instances.size
        }
        val count = size / ChunkMesher.INSTANCE_FLOATS
        val key = type to isSimple
        var batch = batches[key]
        if (batch == null || batch.capacity < count) {
            batch?.mesh?.dispose()
            batch = createBatch(type, count * 3 / 2)
            batches[key] = batch
        }
        batch.mesh.setInstanceData(buffer, 0, size)
        batch.count = count
    }

    private fun createBatch(type: PropType, capacity: Int): Batch {
        val geometry = (if (isSimple) ModelLibrary.get(type.file, type.model, 1) else null) ?: ModelLibrary.get(type.file, type.model, 0)!!
        val mesh = geometry.toMesh()
        mesh.enableInstancedRendering(false, capacity, VertexAttribute(Usage.Generic, 4, "i_position"), VertexAttribute(Usage.Generic, 4, "i_look"))
        return Batch(mesh, geometry.indices.size / 3, capacity)
    }

    /** @return triangles drawn */
    fun draw(shader: ShaderProgram, small: Boolean, clearingCount: Int): Long {
        var triangles = 0L
        shader.setUniformf("u_offset", 0f, 0f, 0f)
        for ((key, batch) in batches) {
            val type = key.first
            if (batch.count == 0 || type.small && !small) continue
            shader.setUniformi("u_clearings", if (type.yields) clearingCount else -1)
            batch.mesh.render(shader, GL20.GL_TRIANGLES)
            triangles += batch.triangles.toLong() * batch.count
        }
        return triangles
    }

    override fun dispose() {
        batches.values.forEach { it.mesh.dispose() }
        batches.clear()
        chunks = emptyList()
    }
}
