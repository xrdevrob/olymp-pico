package com.ambientintent.olymp.ui.explore.components

import android.content.res.AssetManager
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Vector2
import com.pico.spatial.core.math.Vector3
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

// The zoomed disc: rings from the centre to the rim, each with the same number of segments; a sixth
// of the vertices while the zoom moves, since each upload (on the main thread) costs time in proportion.
private const val RINGS = 60
private const val SEGMENTS = 180
internal const val MOVING_RINGS = 24
internal const val MOVING_SEGMENTS = 72
// The rim wall's strata texture (tools/strata.py): one repeat across, and its height from the base.
private const val STRATA_WIDTH_M = 0.12f
private const val STRATA_HEIGHT_M = 0.30f
// Relief height (model metres, above the window's lowest point) the zoomed terrain may reach, so a
// steep mountain enlarged stays inside the volume; the 1x terrains reach about 0.1-0.2 m.
private const val MAX_RELIEF_M = 0.3f
// Finite-difference step for normals (model metres, in the zoomed disc).
private const val NORMAL_STEP_M = 0.002f

/**
 * A landscape's terrain height on a regular grid over its texture square (tools/build_models.py
 * `write_heights`): model metres, sampled bilinearly at model (x, z).
 */
internal class TerrainHeights(private val grid: Int, val diameter: Float, private val zSign: Float, private val heights: FloatArray) {
    /** The landscape's lowest point (its base above the bottom face). */
    val lowest: Float = heights.min()

    /** Height (model metres) at model (x, z), the landscape centred on x/z. */
    fun at(x: Float, z: Float): Float {
        val u = (x / diameter + 0.5f).coerceIn(0f, 1f) * (grid - 1)
        val v = (z / zSign / diameter + 0.5f).coerceIn(0f, 1f) * (grid - 1)
        val c = floor(u).toInt().coerceAtMost(grid - 2)
        val r = floor(v).toInt().coerceAtMost(grid - 2)
        val fu = u - c
        val fv = v - r
        val i = r * grid + c
        val top = heights[i] * (1 - fu) + heights[i + 1] * fu
        val bottom = heights[i + grid] * (1 - fu) + heights[i + grid + 1] * fu
        return top * (1 - fv) + bottom * fv
    }

    /** Texture coordinate of model (x, z): the texture covers the disc's bounding square. */
    fun uv(x: Float, z: Float) = Vector2(x / diameter + 0.5f, z / zSign / diameter + 0.5f)

    companion object {
        private const val MAGIC = "OLHT"

        fun load(assets: AssetManager, path: String): TerrainHeights? = runCatching {
            val bytes = assets.open(path).use { it.readBytes() }
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val magic = ByteArray(4).also { buffer.get(it) }
            require(String(magic) == MAGIC)
            val grid = buffer.int
            val yMax = buffer.float
            val diameter = buffer.float
            val zSign = buffer.float
            val heights = FloatArray(grid * grid) { (buffer.short.toInt() and 0xFFFF) / 65535f * yMax }
            TerrainHeights(grid, diameter, zSign, heights)
        }.getOrNull()
    }
}

/**
 * How the diorama shows a zoomed part of its landscape: model point (x, z) moves to ((x - cx) * k,
 * (z - cz) * k) in the same disc, and its height to base + (h - floor) * kh, where [floor] is the
 * lowest point in view and [kh] grows with the zoom up to [MAX_RELIEF_M] of relief. At zoom 1 this is
 * the landscape as built.
 */
internal data class ZoomView(val k: Float, val cx: Float, val cz: Float, val floor: Float, val kh: Float, val base: Float) {
    fun position(heights: TerrainHeights, x: Float, z: Float): Vector3 =
        Vector3((x - cx) * k, base + (heights.at(x, z) - floor) * kh, (z - cz) * k)

    /** Whether model (x, z) is inside the disc of [radius] (model metres) once zoomed. */
    fun inside(x: Float, z: Float, radius: Float) = hypot((x - cx) * k, (z - cz) * k) <= radius

    companion object {
        val Unzoomed = ZoomView(1f, 0f, 0f, 0f, 1f, 0f)

        /**
         * The view at zoom [k] centred on model ([cx], [cz]) (kept so the window stays inside the
         * disc of [radius]); [base] is the height of the landscape's lowest point as built.
         */
        fun of(heights: TerrainHeights, k: Float, cx: Float, cz: Float, radius: Float, base: Float): ZoomView {
            if (k <= 1f) return Unzoomed
            val reach = radius * (1f - 1f / k)
            val d = hypot(cx, cz)
            val (x0, z0) = if (d > reach && d > 0f) Pair(cx / d * reach, cz / d * reach) else Pair(cx, cz)
            // Lowest and highest points in view, on a coarse polar sample of the window.
            var lo = Float.MAX_VALUE
            var hi = -Float.MAX_VALUE
            val r = radius / k
            for (ring in 0..8) for (seg in 0 until 24) {
                val a = seg * 2 * PI.toFloat() / 24
                val h = heights.at(x0 + r * ring / 8 * cos(a), z0 + r * ring / 8 * sin(a))
                if (h < lo) lo = h
                if (h > hi) hi = h
            }
            val kh = minOf(k, MAX_RELIEF_M / maxOf(hi - lo, 1e-4f))
            return ZoomView(k, x0, z0, lo, kh, base)
        }
    }
}

/**
 * The diorama's zoomed landscape: the disc's surface and its strata wall, rebuilt from [heights] for a
 * [ZoomView] and drawn with the landscape model's own materials (its map and its strata), so it looks
 * like the model, enlarged and cut at the disc's edge.
 */
internal class ZoomedLandscape(private val heights: TerrainHeights, private val radius: Float) {
    private val bounds = BoundingBox(Vector3(-radius, 0f, -radius), Vector3(radius, MAX_RELIEF_M + heights.lowest + 0.05f, radius))
    val entity = Entity()
    private val surface = Entity()
    private val wall = Entity()
    private var surfaceMesh: MeshResource? = null
    private var wallMesh: MeshResource? = null

    init {
        entity.addChild(surface)
        entity.addChild(wall)
    }

    /** Takes the map and strata materials from [model] (the landscape GLB: terrain, then side). */
    private var surfaceMaterial: Material? = null
    private var wallMaterial: Material? = null

    fun useMaterialsOf(model: Entity) {
        val materials = modelMaterials(model)
        surfaceMaterial = materials.getOrNull(0)?.also { m -> surfaceMesh?.let { surface.components.set(ModelComponent(it, m)) } }
        wallMaterial = materials.getOrNull(1)?.also { m -> wallMesh?.let { wall.components.set(ModelComponent(it, m)) } }
    }

    /**
     * The surface and wall for [view], [rings] by [segments] (fewer while the zoom moves); pure, so it
     * can be computed off the main thread, then shown with [show].
     */
    fun meshes(view: ZoomView, rings: Int = RINGS, segments: Int = SEGMENTS, toSun: Vector3? = null): ZoomMeshes {
        val n = rings * segments + 1
        val positions = ArrayList<Vector3>(n)
        val normals = ArrayList<Vector3>(n)
        val uvs = ArrayList<Vector2>(n)
        // The sun's shade, as each vertex's colour (multiplying the map), when the sun is out.
        val colors = toSun?.let { ArrayList<com.pico.spatial.core.math.Color4>(n) }
        val shade = toSun?.let { sun ->
            val r = radius
            SunShade(sun, { px, pz -> view.position(heights, view.cx + px / view.k, view.cz + pz / view.k).y }, MAX_RELIEF_M + heights.lowest, r)
        }
        fun add(px: Float, pz: Float) {
            // Output (px, pz) shows model point c + p / k.
            val x = view.cx + px / view.k
            val z = view.cz + pz / view.k
            val p = view.position(heights, x, z)
            positions += p
            uvs += heights.uv(x, z)
            if (shade != null) colors?.add(SunShade.tint(shade.darkness(px, p.y, pz)))
            val e = NORMAL_STEP_M / view.k
            val dx = (heights.at(x + e, z) - heights.at(x - e, z)) * view.kh / (2 * NORMAL_STEP_M)
            val dz = (heights.at(x, z + e) - heights.at(x, z - e)) * view.kh / (2 * NORMAL_STEP_M)
            val len = sqrt(dx * dx + 1 + dz * dz)
            normals += Vector3(-dx / len, 1 / len, -dz / len)
        }
        add(0f, 0f)
        for (ring in 1..rings) {
            val r = radius * ring / rings
            for (seg in 0 until segments) {
                val a = seg * 2 * PI.toFloat() / segments
                add(r * cos(a), r * sin(a))
            }
        }
        val indices = ArrayList<Int>(6 * rings * segments)
        fun ringIndex(ring: Int, seg: Int) = 1 + (ring - 1) * segments + (seg % segments)
        for (seg in 0 until segments) indices += listOf(0, ringIndex(1, seg + 1), ringIndex(1, seg))
        for (ring in 1 until rings) for (seg in 0 until segments) {
            val a = ringIndex(ring, seg)
            val b = ringIndex(ring, seg + 1)
            val c = ringIndex(ring + 1, seg)
            val d = ringIndex(ring + 1, seg + 1)
            indices += listOf(a, b, c, b, d, c)
        }
        val surfaceModel = MeshModel(positions, indices, normals, null, uvs, null, colors)

        // The wall: from the rim down to the base plate, strata mapped in metres like the model's.
        val rim = (0..segments).map { positions[ringIndex(rings, it)] }
        val circumference = 2 * PI.toFloat() * radius
        val repeats = maxOf(1, Math.round(circumference / STRATA_WIDTH_M))
        val wallPositions = ArrayList<Vector3>(2 * rim.size)
        val wallNormals = ArrayList<Vector3>(2 * rim.size)
        val wallUvs = ArrayList<Vector2>(2 * rim.size)
        rim.forEachIndexed { i, top ->
            val out = Vector3(cos(i * 2 * PI.toFloat() / segments), 0f, sin(i * 2 * PI.toFloat() / segments))
            val u = i.toFloat() / segments * repeats
            wallPositions += top
            wallPositions += Vector3(top.x, 0f, top.z)
            wallNormals += out
            wallNormals += out
            wallUvs += Vector2(u, 1 - minOf(top.y, STRATA_HEIGHT_M) / STRATA_HEIGHT_M)
            wallUvs += Vector2(u, 1f)
        }
        val wallIndices = ArrayList<Int>(6 * segments)
        for (i in 0 until segments) {
            val t0 = 2 * i
            wallIndices += listOf(t0, t0 + 2, t0 + 1, t0 + 2, t0 + 3, t0 + 1)
        }
        return ZoomMeshes(surfaceModel, MeshModel(wallPositions, wallIndices, wallNormals, null, wallUvs))
    }

    /** Uploads [meshes] (the slow part: about 14 us a vertex in the emulator). */
    fun show(meshes: ZoomMeshes) {
        surfaceMesh = update(surface, surfaceMesh, meshes.surface, surfaceMaterial)
        wallMesh = update(wall, wallMesh, meshes.wall, wallMaterial)
    }

    private fun update(target: Entity, mesh: MeshResource?, model: MeshModel, material: Material?): MeshResource? {
        if (mesh != null && mesh.replaceWithMeshModel(model, bounds)) return mesh
        val created = runCatching { MeshResource.createWithMeshModel(model, bounds, "zoomed-landscape") }.getOrNull() ?: return mesh
        material?.let { target.components.set(ModelComponent(created, it)) }
        return created
    }

    companion object {
        /** The materials of the first model in [entity]'s tree, in primitive order. */
        fun modelMaterials(entity: Entity): List<Material> {
            entity.components[ModelComponent::class.java]?.materials?.let { array ->
                return (0 until array.size).map { array[it] }
            }
            entity.getChildren().forEach { child -> modelMaterials(child).takeIf { it.isNotEmpty() }?.let { return it } }
            return emptyList()
        }
    }
}

/** A zoomed landscape's surface and wall, ready to upload. */
internal class ZoomMeshes(val surface: MeshModel, val wall: MeshModel)

/** Whether two views differ enough to rebuild the zoomed landscape. */
internal fun ZoomView.differsFrom(other: ZoomView) =
    abs(k - other.k) > 0.002f || abs(cx - other.cx) > 0.0004f || abs(cz - other.cz) > 0.0004f
