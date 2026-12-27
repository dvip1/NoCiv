package com.unciv.renderer3d.render

import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes.Usage
import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.JsonValue
import com.unciv.renderer3d.terrain.ChunkMesher
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/** Vertices are position 3, normal 3, uv 2, packed square root of linear rgb + wind sway */
class PropGeometry(val vertices: FloatArray, val indices: ShortArray) {
    fun toMesh(): Mesh = Mesh(true, vertices.size / FLOATS, indices.size, VertexAttribute(Usage.Generic, 3, "a_position"), VertexAttribute(Usage.Generic, 3, "a_normal"),
        VertexAttribute(Usage.Generic, 2, "a_uv"), VertexAttribute(Usage.Generic, 4, GL20.GL_UNSIGNED_BYTE, true, "a_color")).also {
        it.setVertices(vertices)
        it.setIndices(indices)
    }

    companion object {
        const val FLOATS = 9
    }
}

/**
 * Reads the static meshes of our own .glb files into plain arrays, as instanced drawing needs its own vertex layout.
 * Not a general glTF reader: expects one indexed primitive with normals, uvs and colors per mesh.
 */
object ModelLibrary {
    private val files = HashMap<String, Map<String, PropGeometry>>()

    /** A model made by hand has a file of its own, such as units/swordsman.glb, and comes before the generated one in units.glb
     *  @return `null` if there is no such level of detail */
    fun get(file: String, model: String, lod: Int): PropGeometry? =
        load("$file/$model").ifEmpty { load(file) }["${model}_lod$lod"]

    /** @return Nothing if there is no such file */
    private fun load(file: String) = files.getOrPut(file) {
        javaClass.getResourceAsStream("/models3d/$file.glb")?.use { parse(it.readBytes()) }.orEmpty()
    }

    fun parse(bytes: ByteArray): Map<String, PropGeometry> {
        val data = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        require(data.getInt(0) == 0x46546C67) { "Not a binary glTF file" }
        val jsonLength = data.getInt(12)
        val json = JsonReader().parse(String(bytes, 20, jsonLength, Charsets.UTF_8))
        val binary = 20 + jsonLength + 8
        return json.get("nodes").filter { it.has("mesh") }.associate { node ->
            node.getString("name") to read(json, json.get("meshes").get(node.getInt("mesh")).get("primitives").get(0), data, binary)
        }
    }

    private fun read(json: JsonValue, primitive: JsonValue, data: ByteBuffer, binary: Int): PropGeometry {
        fun accessor(index: Int, components: Int): FloatArray {
            val accessor = json.get("accessors").get(index)
            val view = json.get("bufferViews").get(accessor.getInt("bufferView"))
            val type = accessor.getInt("componentType")
            val size = when (type) { 5126, 5125 -> 4; 5123 -> 2; else -> 1 }
            val stored = when (accessor.getString("type")) { "SCALAR" -> 1; "VEC2" -> 2; "VEC3" -> 3; else -> 4 }
            val stride = view.getInt("byteStride", size * stored)
            val start = binary + view.getInt("byteOffset", 0) + accessor.getInt("byteOffset", 0)
            val normalized = accessor.getBoolean("normalized", false)
            return FloatArray(accessor.getInt("count") * components) {
                val at = start + it / components * stride + it % components * size
                when (type) {
                    5126 -> data.getFloat(at)
                    5125 -> data.getInt(at).toFloat()
                    5123 -> (data.getShort(at).toInt() and 0xFFFF).let { v -> if (normalized) v / 65535f else v.toFloat() }
                    else -> (data.get(at).toInt() and 0xFF).let { v -> if (normalized) v / 255f else v.toFloat() }
                }
            }
        }
        val attributes = primitive.get("attributes")
        val positions = accessor(attributes.getInt("POSITION"), 3)
        val normals = accessor(attributes.getInt("NORMAL"), 3)
        val uvs = accessor(attributes.getInt("TEXCOORD_0"), 2)
        val colors = accessor(attributes.getInt("COLOR_0"), 4)
        val count = positions.size / 3
        require(count <= 65536) { "Too many vertices for 16 bit indices" }
        val vertices = FloatArray(count * PropGeometry.FLOATS)
        for (i in 0 until count) {
            val o = i * PropGeometry.FLOATS
            positions.copyInto(vertices, o, i * 3, i * 3 + 3)
            normals.copyInto(vertices, o + 3, i * 3, i * 3 + 3)
            uvs.copyInto(vertices, o + 6, i * 2, i * 2 + 2)
            // Square roots keep precision in dark colors
            vertices[o + 8] = ChunkMesher.pack(sqrt(colors[i * 4]), sqrt(colors[i * 4 + 1]), sqrt(colors[i * 4 + 2]), colors[i * 4 + 3])
        }
        val indices = accessor(primitive.getInt("indices"), 1)
        return PropGeometry(vertices, ShortArray(indices.size) { indices[it].toInt().toShort() })
    }
}
