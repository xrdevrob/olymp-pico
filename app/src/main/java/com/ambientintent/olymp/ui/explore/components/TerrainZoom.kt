package com.ambientintent.olymp.ui.explore.components

import android.content.res.AssetManager
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Vector2
import com.pico.spatial.core.math.Vector3
import java.nio.ByteBuffer
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

// The zoomed disc: rings from the centre to the rim, each with the same number of segments, in SECTORS
// sectors once the zoom rests, and far fewer, in one piece, while it moves. Each sector is a draw call
// whenever the disc shows (zoomed, or at 1x under a shading sun); with uploads off the main thread,
// three are enough to keep a dropped rebuild's last call short (about 3.7k vertices each).
internal const val SECTORS = 3
// Frames a freshly uploaded layer waits before it is shown (its meshes reach the screen after its transform).
private const val SWAP_FRAMES = 3
// The 24 directions ZoomView.of samples the window's relief along, worked out once.
private val SAMPLE_COS = FloatArray(24) { cos(it * 2 * PI.toFloat() / 24) }
private val SAMPLE_SIN = FloatArray(24) { sin(it * 2 * PI.toFloat() / 24) }
internal const val RINGS = 90
internal const val SEGMENTS = 270
internal const val MOVING_RINGS = 18
internal const val MOVING_SEGMENTS = 54
// The rim wall's strata texture (tools/strata.py): one repeat across, and its height from the base.
private const val STRATA_WIDTH_M = 0.12f
private const val STRATA_HEIGHT_M = 0.30f
// Relief height (model metres, above the window's lowest point) the zoomed terrain may reach, so a
// steep mountain enlarged stays inside the volume; the 1x terrains reach about 0.1-0.2 m.
private const val MAX_RELIEF_M = 0.3f
// Finite-difference step for normals (model metres, in the zoomed disc).
private const val NORMAL_STEP_M = 0.002f
// How far, as a share of the plate, the rim may pass it while a layer is stretched to the view: the
// plate fills 98% of the volume, and past the volume's face the system cuts the terrain away.
internal const val MAX_RIM_SCALE = 1.018f
// A moving layer is built this much smaller than the plate, so it can be stretched about 5% (rather
// than MAX_RIM_SCALE's 1.8%) before its rim reaches the plate's edge and it has to hold until the next
// rebuild. With the layer aimed at the spring's predicted view, holds fell from about half the frames
// of a scripted zoom in the emulator to an eighth (249 to 66 of about 500); while the zoom moves the
// terrain's rim sits up to 3% inside the plate, and the full layer at rest fills it again.
internal const val MOVING_INSET = 0.97f
// A moving layer is built for the zoom expected this many rebuild cycles ahead: it shows one cycle
// after it was asked for and stays up for another, so this is the middle of its time on screen.
private const val LEAD_CYCLES = 1.5f
// Most a moving layer may lead the view by (natural log of the zoom ratio).
private const val MAX_LEAD = 0.25f

/**
 * A landscape's terrain height on a regular grid over its texture square (tools/build_models.py
 * `write_heights`): model metres, sampled bilinearly at model (x, z).
 */
internal class TerrainHeights(private val grid: Int, val diameter: Float, private val zSign: Float, private val heights: FloatArray) {
    /** The landscape's lowest point (its base above the bottom face). */
    val lowest: Float = heights.min()

    /**
     * Height (model metres) at model (x, z), the landscape centred on x/z: Catmull-Rom between the grid
     * points (it passes through them), so the zoomed disc's surface and its normals are smooth across
     * cells instead of creasing along them as bilinear did; pins, the hiker and the weather read the
     * same surface.
     */
    fun at(x: Float, z: Float): Float {
        val u = (x / diameter + 0.5f).coerceIn(0f, 1f) * (grid - 1)
        val v = (z / zSign / diameter + 0.5f).coerceIn(0f, 1f) * (grid - 1)
        val c = floor(u).toInt().coerceAtMost(grid - 2)
        val r = floor(v).toInt().coerceAtMost(grid - 2)
        val fu = u - c
        val fv = v - r
        return catmullRom(row(r - 1, c, fu), row(r, c, fu), row(r + 1, c, fu), row(r + 2, c, fu), fv)
    }

    /** Row [r] (clamped to the grid) interpolated across columns c-1..c+2 at [fu]. */
    private fun row(r: Int, c: Int, fu: Float): Float {
        val base = r.coerceIn(0, grid - 1) * grid
        val last = grid - 1
        return catmullRom(
            heights[base + (c - 1).coerceIn(0, last)],
            heights[base + c],
            heights[base + c + 1],
            heights[base + (c + 2).coerceIn(0, last)],
            fu,
        )
    }

    private fun catmullRom(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
        val t2 = t * t
        return p1 + 0.5f * t * (p2 - p0) + t2 * (p0 - 2.5f * p1 + 2f * p2 - 0.5f * p3) + t2 * t * (1.5f * (p1 - p2) + 0.5f * (p3 - p0))
    }

    /** Texture coordinate of model (x, z): the texture covers the disc's bounding square. */
    fun uv(x: Float, z: Float) = Vector2(x / diameter + 0.5f, z / zSign / diameter + 0.5f)

    companion object {
        private const val MAGIC = "OLHT"

        fun load(assets: AssetManager, path: String): TerrainHeights? = runCatching {
            parse(assets.open(path).use { it.readBytes() })
        }.getOrNull()

        /** Reads the `write_heights` format (little-endian: magic, grid, yMax, diameter, zSign, grid² u16). */
        fun parse(bytes: ByteArray): TerrainHeights {
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            val magic = ByteArray(4).also { buffer.get(it) }
            require(String(magic) == MAGIC)
            val grid = buffer.int
            val yMax = buffer.float
            val diameter = buffer.float
            val zSign = buffer.float
            val heights = FloatArray(grid * grid) { (buffer.short.toInt() and 0xFFFF) / 65535f * yMax }
            return TerrainHeights(grid, diameter, zSign, heights)
        }
    }
}

/**
 * How the diorama shows a zoomed part of its landscape: model point (x, z) moves to ((x - cx) * k,
 * (z - cz) * k) in the same disc, and its height to base + (h - floor) * kh, where [floor] is the
 * lowest point in view and [kh] grows with the zoom up to [MAX_RELIEF_M] of relief. At zoom 1 this is
 * the landscape as built.
 */
internal data class ZoomView(val k: Float, val cx: Float, val cz: Float, val floor: Float, val kh: Float, val base: Float) {
    fun position(heights: TerrainHeights, x: Float, z: Float): Vector3 = positionOver(x, z, heights.at(x, z))

    /** [position] of model (x, z) whose terrain height is [ground] (`heights.at(x, z)`, looked up once by the caller). */
    fun positionOver(x: Float, z: Float, ground: Float): Vector3 =
        Vector3((x - cx) * k, base + (ground - floor) * kh, (z - cz) * k)

    /** The y of [position], without making a vector (the weather samples it hundreds of times a frame). */
    fun heightAt(heights: TerrainHeights, x: Float, z: Float): Float = base + (heights.at(x, z) - floor) * kh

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
                val h = heights.at(x0 + r * ring / 8 * SAMPLE_COS[seg], z0 + r * ring / 8 * SAMPLE_SIN[seg])
                if (h < lo) lo = h
                if (h > hi) hi = h
            }
            val kh = minOf(k, MAX_RELIEF_M / maxOf(hi - lo, 1e-4f))
            return ZoomView(k, x0, z0, lo, kh, base)
        }
    }
}

/**
 * The diorama's zoomed landscape: the disc's surface and its strata wall, built from [heights] for a
 * [ZoomView] and drawn with the landscape model's own materials (its map and its strata), so it looks
 * like the model, enlarged and cut at the disc's edge.
 *
 * Three things make it smooth:
 * - Every frame, the layer shown is moved and scaled as a whole from the view it was built for to the
 *   view shown now ([ZoomView.toward]), so the zoom moves on every frame; rebuilds only sharpen it and
 *   true its rim. While the zoom moves, rebuilds aim at where it is heading ([ZoomView.ahead]), so a
 *   layer is about the right size while it is up; and its rim is never stretched past the plate
 *   ([ZoomShift.keptInside]).
 * - A replaced mesh reaches the screen a frame or two after its transform does, so new meshes are
 *   uploaded into a hidden layer and shown [SWAP_FRAMES] frames later: two coarse one-piece layers take
 *   turns while the zoom moves, and a full layer of [SECTORS] sectors is used once it rests.
 * - Building and uploading are slow (a coarse layer about 30 ms to build and 10 ms a call to upload in
 *   the emulator, a full one 300-450 ms and 19 calls), so both happen off the main thread: the
 *   geometry is built on [Dispatchers.Default] ([zoomedMeshes], pure) and written into the hidden
 *   layer's meshes on [Dispatchers.IO] ([rebuildOffMain]). `MeshResource.replaceWithMeshModel` hands its work to the
 *   SDK's own scheduling thread and blocks the caller until it is done, from any thread, as
 *   `createWithMeshModel` does in [prepare]; on the main thread that wait was the map loop's cost.
 *   The main thread only enables, disables and moves layers (entity and component calls).
 * - A rebuild the view has moved on from is dropped: [MeshUploads] stops it before its next mesh, and
 *   its result is never shown. A layer is not rebuilt while a dropped rebuild still writes into it.
 */
internal class ZoomedLandscape(private val heights: TerrainHeights, private val radius: Float) {
    private val bounds = BoundingBox(Vector3(-radius, -0.05f, -radius), Vector3(radius, MAX_RELIEF_M + heights.lowest + 0.05f, radius))
    val entity = Entity()

    private class Part(val entity: Entity) {
        var mesh: MeshResource? = null
    }

    private inner class Layer(sectors: Int, val coarse: Boolean) {
        /** Radius the layer's geometry is built to (see [MOVING_INSET]). */
        val builtRadius = if (coarse) radius * MOVING_INSET else radius
        val group = Entity().also {
            entity.addChild(it)
            it.enabled = false
        }
        val transform: TransformComponent? = group.components[TransformComponent::class.java]
        val surface = List(sectors) { Part(Entity().also { e -> group.addChild(e) }) }
        val wall = Part(Entity().also { e -> group.addChild(e) })
        val parts get() = surface + wall
        var view: ZoomView? = null
        var sun: Vector3? = null
        /** A rebuild (current or dropped) is writing this layer's meshes off the main thread. */
        var busy = false

        /** The view this layer was last stretched to; a frame that changes neither writes nothing. */
        private var followed: ZoomView? = null
        private var followedBuilt: ZoomView? = null

        fun follow(to: ZoomView) {
            val built = view ?: return
            if (to == followed && built == followedBuilt) return
            followed = to
            followedBuilt = built
            val t = built.toward(to).keptInside(radius, geometry = builtRadius)
            transform?.setScaleVector(Vector3(t.sx, t.sy, t.sx))
            transform?.setPosition(Vector3(t.tx, t.ty, t.tz))
        }
    }

    private val coarse = listOf(Layer(1, coarse = true), Layer(1, coarse = true))
    private val full = Layer(SECTORS, coarse = false)
    private val layers = coarse + full

    /** The layer on screen, if any; the one uploaded and waiting to be shown, and the frame its upload finished. */
    private var shown: Layer? = null
    private var pending: Layer? = null
    private var uploadedAt = 0
    private var frame = 0
    /** The rebuild under way (built and uploaded off the main thread) and the layer it writes. */
    private var job: Job? = null
    private var jobLayer: Layer? = null
    private val uploads = MeshUploads()

    /** The zoom's change per frame (smoothed natural log) and the frames a coarse rebuild takes to appear. */
    private var lastK = 0f
    private var zoomRate = 0f
    private var cycleFrames = 8f
    private var frameSecs = 1f / 60f
    private var askedAt = 0

    /** Takes the map and strata materials from [model] (the landscape GLB: terrain, then side). */
    private var surfaceMaterial: Material? = null
    private var wallMaterial: Material? = null

    fun useMaterialsOf(model: Entity) {
        val materials = modelMaterials(model)
        surfaceMaterial = materials.getOrNull(0)
        wallMaterial = materials.getOrNull(1)
        layers.forEach { layer -> layer.parts.forEach { attach(layer, it) } }
    }

    private fun attach(layer: Layer, part: Part) {
        val mesh = part.mesh ?: return
        val material = (if (part === layer.wall) wallMaterial else surfaceMaterial) ?: return
        part.entity.components.set(ModelComponent(mesh, material))
    }

    private var closed = false

    /**
     * Releases every mesh (call once the entities using them are destroyed): a MeshResource holds its
     * vertex buffers until it is closed, and each hike's disc has 23 of them.
     */
    fun close() {
        if (closed) return
        closed = true
        job?.cancel()
        job = null
        jobLayer = null
        pending = null
        val meshes = layers.flatMap { layer -> layer.parts.mapNotNull { part -> part.mesh.also { part.mesh = null } } }
        // An upload still running off the main thread finishes its one call; the meshes go after it.
        uploads.close { meshes.forEach { runCatching { it.close() } } }
    }

    /** Every mesh exists (see [prepare]); until then nothing is built. */
    val prepared get() = layers.all { layer -> layer.parts.all { it.mesh != null } }

    /** A layer is on screen in the model's place. */
    val showing get() = shown != null

    /**
     * Creates every mesh, as a placeholder, so later builds only replace them (quick). Creating a mesh
     * waits for the scene to update; on the main thread, which runs that update, it stalled up to a
     * second each, so they are created all at once on background threads and attached on the main one.
     */
    suspend fun prepare() {
        if (closed) return
        val placeholder = MeshModel(
            listOf(Vector3(0f, 0f, 0f), Vector3(0.0001f, 0f, 0f), Vector3(0f, 0f, 0.0001f)),
            listOf(0, 1, 2),
            listOf(Vector3(0f, 1f, 0f), Vector3(0f, 1f, 0f), Vector3(0f, 1f, 0f)),
            null,
            listOf(Vector2(0f, 0f), Vector2(0f, 0f), Vector2(0f, 0f)),
        )
        val all = layers.flatMap { layer -> layer.parts.map { layer to it } }.filter { it.second.mesh == null }
        val t0 = System.nanoTime()
        val created = coroutineScope {
            all.mapIndexed { i, _ ->
                async(Dispatchers.IO) { runCatching { MeshResource.createWithMeshModel(placeholder, bounds, "zoomed-landscape-$i") }.getOrNull() }
            }.awaitAll()
        }
        created.forEachIndexed { i, mesh ->
            val (layer, part) = all[i]
            // Closed while they were being created (the hike was left): release them at once.
            if (closed) {
                mesh?.close()
                return@forEachIndexed
            }
            part.mesh = mesh ?: return@forEachIndexed
            attach(layer, part)
        }
        if (PerfMeter.enabled) perfLog("prepared ${created.count { it != null }} meshes in ${(System.nanoTime() - t0) / 1_000_000}ms")
    }

    /**
     * One frame (main thread): shows an uploaded layer once its meshes have had time to arrive, moves
     * the layer shown to [view], and starts a rebuild, built and uploaded off the main thread, when the
     * layer shown is not right for it (another view or sun, or coarse once [settled]). [wantDisc] false
     * puts the disc away. Returns whether a layer is on screen.
     */
    fun update(
        scope: CoroutineScope, view: ZoomView, settled: Boolean, sun: Vector3?, wantDisc: Boolean, perf: PerfMeter,
        frameDt: Float = 1f / 60f, ahead: ((Float) -> ZoomView)? = null,
    ): Boolean {
        frame++
        if (lastK > 0f) zoomRate = 0.7f * zoomRate + 0.3f * ln(view.k / lastK)
        lastK = view.k
        frameSecs = 0.9f * frameSecs + 0.1f * frameDt
        if (!wantDisc) {
            if (shown != null || pending != null || job != null) {
                layers.forEach { it.group.enabled = false; it.view = null }
                shown = null
                pending = null
                drop()
            }
            return false
        }
        // The zoom moved on: a full rebuild still under way would hold up the coarse layers it needs.
        if (!settled && (pending?.coarse == false || jobLayer?.coarse == false)) {
            if (pending?.coarse == false) pending = null
            drop()
        }
        pending?.let { layer ->
            if (frame - uploadedAt >= SWAP_FRAMES) {
                layer.follow(view)
                layer.group.enabled = true
                if (layer.coarse) cycleFrames = 0.8f * cycleFrames + 0.2f * (frame - askedAt)
                shown?.takeIf { it !== layer }?.group?.enabled = false
                shown = layer
                pending = null
            }
        }
        shown?.follow(view)

        val current = shown
        val needs = current == null || current.view?.differsFrom(view) != false ||
            (settled && current.coarse) || !sameSun(current.sun, sun)
        if (!needs || !prepared || job != null || pending != null) return shown != null
        val layer = if (settled) full else coarse.first { it !== shown }
        // A dropped rebuild is still finishing its one upload call into this layer.
        if (layer.busy) return shown != null
        // Aimed at the view expected in the middle of the layer's time on screen: told by the caller's
        // spring when it can (exact from the first frame of a zoom, centre included), else by the zoom's
        // recent rate.
        val target = when {
            settled -> view
            ahead != null -> ahead(cycleFrames * LEAD_CYCLES * frameSecs).limitedTo(view, heights, radius)
            else -> view.ahead(heights, radius, zoomRate * cycleFrames * LEAD_CYCLES)
        }
        askedAt = frame
        val gen = uploads.generation
        val writers = layer.parts.map { part ->
            part.mesh?.let { mesh -> { model: MeshModel -> runCatching { mesh.replaceWithMeshModel(model, bounds) }; Unit } }
        }
        val (rings, segments) = if (layer.coarse) MOVING_RINGS to MOVING_SEGMENTS else RINGS to SEGMENTS
        layer.busy = true
        jobLayer = layer
        job = scope.launch {
            try {
                val times = rebuildOffMain(uploads, gen, writers) { zoomedMeshes(heights, layer.builtRadius, target, rings, segments, layer.surface.size, sun) }
                    ?: return@launch
                // Off the main thread, so not in the map loop's tick: logged apart.
                perf.add(if (layer.coarse) "buildCoarse" else "build", times.buildNs)
                perf.add(if (layer.coarse) "uploadCoarse" else "upload", times.uploadNs)
                if (!uploads.isCurrent(gen)) return@launch
                layer.view = target
                layer.sun = sun
                pending = layer
                uploadedAt = frame
            } finally {
                layer.busy = false
                // Still the rebuild wanted (a dropped one was already let go by [drop]).
                if (uploads.generation == gen) {
                    job = null
                    jobLayer = null
                }
            }
        }
        return shown != null
    }

    /** Lets the rebuild under way go: it stops before its next mesh, and its layer is not shown. */
    private fun drop() {
        uploads.invalidate()
        job?.cancel()
        job = null
        jobLayer = null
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

        private fun sameSun(a: Vector3?, b: Vector3?) =
            (a == null) == (b == null) && (a == null || b == null || abs(a.x - b.x) + abs(a.y - b.y) + abs(a.z - b.z) <= 1e-5f)
    }
}

/**
 * The meshes of a zoomed layer for [view]: [sectors] surface sectors (rings from the centre to the
 * rim, [segments] around, split evenly), then the rim wall; shaded by the sun at [toSun] if given.
 * Pure (reads [heights] only), so it runs off the main thread.
 */
internal fun zoomedMeshes(heights: TerrainHeights, radius: Float, view: ZoomView, rings: Int, segments: Int, sectors: Int, toSun: Vector3?): List<MeshModel> {
    val shade = toSun?.let { sun ->
        SunShade(sun, { px, pz -> view.position(heights, view.cx + px / view.k, view.cz + pz / view.k).y }, MAX_RELIEF_M + heights.lowest, radius)
    }
    val perSector = segments / sectors
    val out = ArrayList<MeshModel>(sectors + 1)
    for (sector in 0 until sectors) {
        val first = sector * perSector
        val columns = perSector + 1 // its own copy of the seam with the next sector
        val n = rings * columns + 1
        val positions = ArrayList<Vector3>(n)
        val normals = ArrayList<Vector3>(n)
        val uvs = ArrayList<Vector2>(n)
        val colors = shade?.let { ArrayList<com.pico.spatial.core.math.Color4>(n) }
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
            for (c in 0 until columns) {
                val a = (first + c) * 2 * PI.toFloat() / segments
                add(r * cos(a), r * sin(a))
            }
        }
        out += MeshModel(positions, sectorIndices(rings, perSector), normals, null, uvs, null, colors)
    }
    out += wallModel(heights, radius, view, segments)
    return out
}

/**
 * A sector's triangles (local to the sector, so the same for every sector and every rebuild of a
 * shape): made once per shape and shared, rather than ~65k boxed indices and ~11k small lists a build.
 */
private val indexCache = java.util.concurrent.ConcurrentHashMap<Long, List<Int>>()

internal fun sectorIndices(rings: Int, perSector: Int): List<Int> = indexCache.getOrPut((rings.toLong() shl 32) or perSector.toLong()) {
    val columns = perSector + 1
    fun at(ring: Int, c: Int) = 1 + (ring - 1) * columns + c
    val indices = IntArray(3 * perSector + 6 * (rings - 1) * perSector)
    var i = 0
    for (c in 0 until perSector) {
        indices[i++] = 0; indices[i++] = at(1, c + 1); indices[i++] = at(1, c)
    }
    for (ring in 1 until rings) for (c in 0 until perSector) {
        val a = at(ring, c)
        val b = at(ring, c + 1)
        val cc = at(ring + 1, c)
        val d = at(ring + 1, c + 1)
        indices[i++] = a; indices[i++] = b; indices[i++] = cc
        indices[i++] = b; indices[i++] = d; indices[i++] = cc
    }
    indices.asList()
}

/** The wall from the disc's rim down to the base plate, strata mapped in metres like the model's. */
private fun wallModel(heights: TerrainHeights, radius: Float, view: ZoomView, segments: Int): MeshModel {
    val circumference = 2 * PI.toFloat() * radius
    val repeats = maxOf(1, Math.round(circumference / STRATA_WIDTH_M))
    val positions = ArrayList<Vector3>(2 * segments + 2)
    val normals = ArrayList<Vector3>(2 * segments + 2)
    val uvs = ArrayList<Vector2>(2 * segments + 2)
    for (i in 0..segments) {
        val a = i * 2 * PI.toFloat() / segments
        val c = cos(a)
        val sn = sin(a)
        val top = view.position(heights, view.cx + radius * c / view.k, view.cz + radius * sn / view.k)
        val outward = Vector3(c, 0f, sn)
        val u = i.toFloat() / segments * repeats
        positions += top
        positions += Vector3(top.x, 0f, top.z)
        normals += outward
        normals += outward
        uvs += Vector2(u, 1 - minOf(top.y, STRATA_HEIGHT_M) / STRATA_HEIGHT_M)
        uvs += Vector2(u, 1f)
    }
    val indices = ArrayList<Int>(6 * segments)
    for (i in 0 until segments) {
        val t0 = 2 * i
        indices += listOf(t0, t0 + 2, t0 + 1, t0 + 2, t0 + 3, t0 + 1)
    }
    return MeshModel(positions, indices, normals, null, uvs)
}

/** Time a rebuild spent building and uploading, off the main thread. */
internal class RebuildTimes(val buildNs: Long, val uploadNs: Long)

/**
 * A rebuild off the main thread: [build] on [buildOn], then each model handed to its writer (the
 * mesh it replaces; null if that mesh is missing) on [uploadOn], one after another, so a dropped
 * rebuild ([MeshUploads.invalidate]) stops before its next mesh rather than queueing all of them on
 * the SDK's single scheduling thread ahead of the rebuild that replaced it. Null if it was dropped or
 * a mesh is missing.
 */
internal suspend fun <M> rebuildOffMain(
    uploads: MeshUploads,
    gen: Int,
    writers: List<((M) -> Unit)?>,
    buildOn: CoroutineContext = Dispatchers.Default,
    uploadOn: CoroutineContext = Dispatchers.IO,
    build: () -> List<M>,
): RebuildTimes? {
    val t0 = System.nanoTime()
    val models = withContext(buildOn) { build() }
    val t1 = System.nanoTime()
    if (!uploads.isCurrent(gen) || writers.size != models.size) return null
    val written = withContext(uploadOn) {
        writers.zip(models).all { (write, model) -> write != null && uploads.put(gen) { write(model) } }
    }
    return if (written) RebuildTimes(t1 - t0, System.nanoTime() - t1) else null
}

/**
 * Generation guard for the zoomed landscape's off-main mesh uploads. The main thread [invalidate]s
 * when the view moves on; an upload thread [put]s each mesh only while its generation is current,
 * so a dropped rebuild stops before its next mesh. [close] releases the meshes at once if nothing is
 * uploading, or right after the last call under way, never during one (and never blocks the caller).
 */
internal class MeshUploads {
    private val lock = Any()
    @Volatile var generation = 0
        private set
    private var inFlight = 0
    private var closed = false
    private var release: (() -> Unit)? = null

    fun invalidate() = synchronized(lock) { generation++ }

    fun isCurrent(gen: Int) = synchronized(lock) { !closed && gen == generation }

    /** Runs [write] on the calling thread if [gen] is still current; returns whether it ran. */
    fun put(gen: Int, write: () -> Unit): Boolean {
        synchronized(lock) {
            if (closed || gen != generation) return false
            inFlight++
        }
        try {
            write()
        } finally {
            val then = synchronized(lock) {
                inFlight--
                if (inFlight == 0) release.also { release = null } else null
            }
            then?.invoke()
        }
        return true
    }

    /** No more uploads; [releaseAll] runs now if none is under way, else after the last one. */
    fun close(releaseAll: () -> Unit) {
        val now = synchronized(lock) {
            if (closed) return
            closed = true
            generation++
            if (inFlight == 0) true else { release = releaseAll; false }
        }
        if (now) releaseAll()
    }
}

/** Scale and offset (x and z alike, y apart) taking geometry shown for one view to another; see [ZoomView.toward]. */
internal data class ZoomShift(val sx: Float, val sy: Float, val tx: Float, val ty: Float, val tz: Float)

/**
 * The affine map from this view's geometry to [to]'s: a point shown at (x, y, z) for this view shows
 * model point (x / k + cx, (y - base) / kh + floor, z / k + cz), which [to] shows at
 * (x * sx + tx, y * sy + ty, z * sx + tz).
 */
internal fun ZoomView.toward(to: ZoomView): ZoomShift {
    val sx = to.k / k
    val sy = to.kh / kh
    return ZoomShift(sx, sy, (cx - to.cx) * to.k, to.base - sy * base + (floor - to.floor) * to.kh, (cz - to.cz) * to.k)
}

/**
 * This shift, or as much of it as keeps geometry built to [geometry] (by default the plate's [radius])
 * within [limit] of the plate: a layer stretched further would leave the plate and be cut away at the
 * volume's face, so it holds, whole and at its rim, until the next rebuild arrives.
 */
internal fun ZoomShift.keptInside(radius: Float, limit: Float = MAX_RIM_SCALE, geometry: Float = radius): ZoomShift {
    val spread = geometry * (sx - 1f) + hypot(tx, tz)
    val room = radius * limit - geometry
    if (spread <= room) return this
    val a = (room / spread).coerceAtLeast(0f)
    return ZoomShift(1f + a * (sx - 1f), 1f + a * (sy - 1f), a * tx, a * ty, a * tz)
}

/** The view at this centre with the zoom changed by [lead] (natural log of the ratio, within [MAX_LEAD]). */
internal fun ZoomView.ahead(heights: TerrainHeights, radius: Float, lead: Float): ZoomView {
    if (abs(lead) < 0.001f) return this
    return ZoomView.of(heights, k * exp(lead.coerceIn(-MAX_LEAD, MAX_LEAD)), cx, cz, radius, heights.lowest)
}

/** [this] view, its zoom kept within [MAX_LEAD] (natural log) of [from]'s. */
internal fun ZoomView.limitedTo(from: ZoomView, heights: TerrainHeights, radius: Float): ZoomView {
    if (from.k <= 1f || k <= 1f) return this
    val lead = ln(k / from.k)
    if (abs(lead) <= MAX_LEAD) return this
    return ZoomView.of(heights, from.k * exp(lead.coerceIn(-MAX_LEAD, MAX_LEAD)), cx, cz, radius, heights.lowest)
}

/** Whether two views differ enough to rebuild the zoomed landscape. */
internal fun ZoomView.differsFrom(other: ZoomView) =
    abs(k - other.k) > 0.002f || abs(cx - other.cx) > 0.0004f || abs(cz - other.cz) > 0.0004f
