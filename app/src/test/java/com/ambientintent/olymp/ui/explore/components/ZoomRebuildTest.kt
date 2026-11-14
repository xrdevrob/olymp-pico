package com.ambientintent.olymp.ui.explore.components

import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.math.Vector2
import com.pico.spatial.core.math.Vector3
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The zoomed relief's rebuild, moved off the main thread: the pure build gives what the main-thread
 * build gave, it runs off the calling thread, and a rebuild the view moved on from is dropped.
 */
class ZoomRebuildTest {
    private val heights = TerrainHeights.parse(File("src/main/assets/models/matterhorn-hoernliweg-heights.bin").readBytes())
    private val radius = 0.25f
    private val sun = Vector3(0.4f, 0.8f, -0.3f).let { val l = sqrt(it.x * it.x + it.y * it.y + it.z * it.z); Vector3(it.x / l, it.y / l, it.z / l) }
    private val views = listOf(
        ZoomView.Unzoomed,
        ZoomView.of(heights, 1.7f, 0.01f, -0.02f, radius, heights.lowest),
        ZoomView.of(heights, 3f, -0.05f, 0.03f, radius, heights.lowest),
    )

    private fun assertSameMeshes(expected: List<MeshModel>, actual: List<MeshModel>) {
        assertEquals(expected.size, actual.size)
        expected.zip(actual).forEachIndexed { i, (a, b) ->
            assertEquals("positions $i", a.positions, b.positions)
            assertEquals("indices $i", a.triangleIndices, b.triangleIndices)
            assertEquals("normals $i", a.normals, b.normals)
            assertEquals("uvs $i", a.uv0, b.uv0)
            assertEquals("colors $i", a.colors, b.colors)
            assertNull(b.tangents)
            assertNull(b.uv1)
        }
    }

    @Test
    fun `the off-main build gives the meshes the main-thread build gave`() {
        val legacy = Legacy(heights, radius)
        for (view in views) for (toSun in listOf(null, sun)) {
            assertSameMeshes(legacy.build(1, view, MOVING_RINGS, MOVING_SEGMENTS, toSun), zoomedMeshes(heights, radius, view, MOVING_RINGS, MOVING_SEGMENTS, 1, toSun))
            assertSameMeshes(legacy.build(SECTORS, view, RINGS, SEGMENTS, toSun), zoomedMeshes(heights, radius, view, RINGS, SEGMENTS, SECTORS, toSun))
        }
    }

    @Test
    fun `a full layer is its sectors and then the wall`() {
        val meshes = zoomedMeshes(heights, radius, views[2], RINGS, SEGMENTS, SECTORS, null)
        assertEquals(SECTORS + 1, meshes.size)
        val perSector = SEGMENTS / SECTORS
        meshes.dropLast(1).forEach { assertEquals(RINGS * (perSector + 1) + 1, it.positions.size) }
        assertEquals(2 * SEGMENTS + 2, meshes.last().positions.size)
        // The wall's top is the surface's rim: the outermost ring of the first sector starts at angle 0.
        assertEquals(meshes.first().positions[1 + (RINGS - 1) * (perSector + 1)], meshes.last().positions[0])
    }

    @Test
    fun `the build and the uploads run off the calling thread`() = runBlocking {
        val caller = Thread.currentThread()
        var builtOn: Thread? = null
        val writtenOn = java.util.Collections.synchronizedList(ArrayList<Thread>())
        val uploads = MeshUploads()
        val writers = List(SECTORS + 1) { { _: MeshModel -> writtenOn += Thread.currentThread(); Unit } }
        val times = rebuildOffMain(uploads, uploads.generation, writers) {
            builtOn = Thread.currentThread()
            zoomedMeshes(heights, radius, views[1], RINGS, SEGMENTS, SECTORS, sun)
        }
        assertNotNull(times)
        assertNotEquals(caller, builtOn)
        assertEquals(SECTORS + 1, writtenOn.size)
        assertTrue(writtenOn.none { it == caller })
    }

    @Test
    fun `an upload of a stale generation does not run`() {
        val uploads = MeshUploads()
        val gen = uploads.generation
        uploads.invalidate()
        var ran = false
        assertFalse(uploads.put(gen) { ran = true })
        assertFalse(ran)
        assertTrue(uploads.put(uploads.generation) { ran = true })
        assertTrue(ran)
    }

    @Test
    fun `a rebuild dropped while it builds writes nothing`() = runBlocking {
        val uploads = MeshUploads()
        val gen = uploads.generation
        val writes = AtomicInteger()
        val times = rebuildOffMain(uploads, gen, List(3) { { _: Int -> writes.incrementAndGet(); Unit } }) {
            uploads.invalidate() // the view moved on while this was built
            listOf(1, 2, 3)
        }
        assertNull(times)
        assertEquals(0, writes.get())
    }

    @Test
    fun `a rebuild dropped while it uploads stops before its next mesh`() = runBlocking {
        val uploads = MeshUploads()
        val gen = uploads.generation
        val writes = AtomicInteger()
        val firstStarted = CountDownLatch(1)
        val dropped = CountDownLatch(1)
        val one = java.util.concurrent.Executors.newSingleThreadExecutor()
        val result = async(Dispatchers.Default) {
            rebuildOffMain(uploads, gen, List(5) { { _: Int -> writes.incrementAndGet(); firstStarted.countDown(); dropped.await(5, TimeUnit.SECONDS); Unit } }, uploadOn = one.asCoroutineDispatcher()) { listOf(1, 2, 3, 4, 5) }
        }
        assertTrue(firstStarted.await(5, TimeUnit.SECONDS))
        uploads.invalidate()
        dropped.countDown()
        assertNull(result.await())
        assertEquals(1, writes.get())
        one.shutdown()
    }

    @Test
    fun `closing waits for the upload under way and releases once`() {
        val uploads = MeshUploads()
        val gen = uploads.generation
        val inside = CountDownLatch(1)
        val finish = CountDownLatch(1)
        val released = AtomicInteger()
        var releasedDuringWrite = -1
        val writer = Thread {
            uploads.put(gen) {
                inside.countDown()
                finish.await(5, TimeUnit.SECONDS)
                releasedDuringWrite = released.get()
            }
        }.apply { start() }
        assertTrue(inside.await(5, TimeUnit.SECONDS))
        uploads.close { released.incrementAndGet() } // returns at once, without waiting for the write
        assertEquals(0, released.get())
        finish.countDown()
        writer.join(5000)
        assertEquals(0, releasedDuringWrite)
        assertEquals(1, released.get())
        // Nothing uploads after closing, and a second close releases nothing more.
        assertFalse(uploads.put(uploads.generation) { error("uploaded after close") })
        uploads.close { released.incrementAndGet() }
        assertEquals(1, released.get())
    }

    @Test
    fun `closing with nothing under way releases at once`() {
        val uploads = MeshUploads()
        val released = AtomicInteger()
        uploads.close { released.incrementAndGet() }
        assertEquals(1, released.get())
        assertFalse(uploads.isCurrent(uploads.generation))
    }

    /**
     * Not a check: times, on the JVM, a zoom step's work that moved off the main thread (building a
     * coarse and a full layer) against what stays on it (the view for the step and the layer's shift).
     * Printed to the test's standard output (build/test-results).
     */
    @Test
    fun `time a zoom step on and off the main thread`() {
        val view = views[1]
        val target = ZoomView.of(heights, 1.75f, 0.012f, -0.018f, radius, heights.lowest)
        fun median(runs: Int, block: () -> Unit): Double {
            repeat(runs) { block() } // warm up
            return (0 until runs).map { val t0 = System.nanoTime(); block(); (System.nanoTime() - t0) / 1e6 }.sorted()[runs / 2]
        }
        var sink = 0f
        val coarse = median(30) { sink += zoomedMeshes(heights, radius, target, MOVING_RINGS, MOVING_SEGMENTS, 1, sun).size }
        val full = median(10) { sink += zoomedMeshes(heights, radius, target, RINGS, SEGMENTS, SECTORS, sun).size }
        val onMain = median(2000) {
            val v = ZoomView.of(heights, 1.7f + sink * 0f, 0.01f, -0.02f, radius, heights.lowest)
            val ahead = v.ahead(heights, radius, 0.05f)
            val shift = ahead.toward(v).keptInside(radius)
            sink += shift.sx + if (v.differsFrom(view)) 1f else 0f
        }
        println("zoom step on the JVM: coarse build ${"%.2f".format(coarse)} ms, full build ${"%.2f".format(full)} ms (off main); view + ahead + shift ${"%.4f".format(onMain)} ms (on main)")
        assertTrue(sink.isFinite())
    }

    /** The build as it was on the main thread's side of ZoomedLandscape before this change (1462c10), kept to compare. */
    private class Legacy(private val heights: TerrainHeights, private val radius: Float) {
        private val MAX_RELIEF_M = 0.3f
        private val NORMAL_STEP_M = 0.002f
        private val STRATA_WIDTH_M = 0.12f
        private val STRATA_HEIGHT_M = 0.30f

    fun build(sectors: Int, view: ZoomView, rings: Int, segments: Int, toSun: Vector3?): List<MeshModel> {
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
            fun at(ring: Int, c: Int) = 1 + (ring - 1) * columns + c
            val indices = ArrayList<Int>(6 * rings * perSector)
            for (c in 0 until perSector) indices += listOf(0, at(1, c + 1), at(1, c))
            for (ring in 1 until rings) for (c in 0 until perSector) {
                val a = at(ring, c)
                val b = at(ring, c + 1)
                val cc = at(ring + 1, c)
                val d = at(ring + 1, c + 1)
                indices += listOf(a, b, cc, b, d, cc)
            }
            out += MeshModel(positions, indices, normals, null, uvs, null, colors)
        }
        out += wallModel(view, segments)
        return out
    }

    /** The wall from the disc's rim down to the base plate, strata mapped in metres like the model's. */
    private fun wallModel(view: ZoomView, segments: Int): MeshModel {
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

    }
}
