package com.ambientintent.olymp.ui.explore.components

import android.util.Log
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.event.SceneEvents
import com.pico.spatial.core.lifecycle.Cancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

/** Longest wait for a scene update before stepping anyway (updates stop while the view is hidden). */
private const val HIDDEN_FALLBACK_MS = 50L
/** Step at least this often when scene updates come slower than a display (90 Hz). */
private const val DISPLAY_STEP_MS = 11L
/** Scene updates closer together than this (in seconds, smoothed) are taken to be the display's frames. */
private const val DISPLAY_RATE_S = 0.018f

/**
 * The frames that step a 3D motion loop: [next] returns on the view's next scene update
 * (SceneEvents.Update, on the main thread), so motion is stepped once per rendered frame, in step with
 * the display, instead of on a 16 ms timer that beats against a 72 or 90 Hz display and judders. If
 * scene updates come slower than a display refreshes (about 20 a second in the emulator), it also
 * steps every [DISPLAY_STEP_MS], so no displayed frame shows stale motion; motion is computed from the
 * time elapsed, so the extra steps cost only time. While the view is hidden, it steps every
 * [HIDDEN_FALLBACK_MS].
 */
internal class ViewFrames {
    private val frames = Channel<Unit>(Channel.CONFLATED)
    private var subscription: Cancellable? = null
    private var lastUpdateNs = 0L
    /** Smoothed time between scene updates, seconds. */
    private var interval = 1f

    fun attach(content: SpatialViewContent) {
        subscription?.cancel()
        subscription = content.subscribe(SceneEvents.Update::class.java) {
            val now = System.nanoTime()
            if (lastUpdateNs != 0L) interval = 0.9f * interval + 0.1f * ((now - lastUpdateNs) / 1e9f).coerceAtMost(1f)
            lastUpdateNs = now
            frames.trySend(Unit)
        }
    }

    suspend fun next() {
        val hidden = System.nanoTime() - lastUpdateNs > HIDDEN_FALLBACK_MS * 2_000_000L
        val wait = when {
            hidden -> HIDDEN_FALLBACK_MS
            interval < DISPLAY_RATE_S -> HIDDEN_FALLBACK_MS
            else -> DISPLAY_STEP_MS
        }
        withTimeoutOrNull(wait) { frames.receive() }
    }

    fun close() {
        subscription?.cancel()
        subscription = null
    }
}

/** Debug file the perf lines are also written to (logcat's ring buffer and adb streams drop them). */
@Volatile internal var perfFile: java.io.File? = null

/** Logs [line] to `OlympPerf` and appends it to [perfFile]. */
internal fun perfLog(line: String) {
    Log.i(PerfMeter.TAG, line)
    val file = perfFile ?: return
    synchronized(PerfMeter) { runCatching { file.appendText("${android.os.SystemClock.uptimeMillis()} $line\n") } }
}

/**
 * Remembers the last value a per-frame loop applied: [changed] is true (and remembers [value]) only
 * when it differs from the last one, so a loop can skip writing transforms that would not change.
 */
internal class ChangeGate<T> {
    private var last: Any? = Unset

    fun changed(value: T): Boolean {
        if (last == value) return false
        last = value
        return true
    }

    /** The next [changed] is true whatever its value. */
    fun reset() {
        last = Unset
    }

    private object Unset
}

/**
 * Debug measurement of a motion loop (launch script `perf-log`): every two seconds, logs to
 * `OlympPerf` how many frames it stepped and how long its main-thread work took (mean and worst),
 * and any named work timed with [time] (such as terrain rebuilds).
 */
internal class PerfMeter(private val name: String) {
    private var windowStart = 0L
    private var frames = 0
    private var totalNs = 0L
    private var worstNs = 0L
    private val named = HashMap<String, LongArray>() // count, total ns, worst ns

    // Inline, so a frame's timed blocks allocate no capturing lambdas (several a frame across the map).
    inline fun <T> frame(block: () -> T): T {
        if (!enabled) return block()
        val t0 = System.nanoTime()
        val r = block()
        record(System.nanoTime() - t0)
        return r
    }

    fun record(ns: Long) {
        val now = System.nanoTime()
        if (windowStart == 0L) windowStart = now
        frames++
        totalNs += ns
        worstNs = maxOf(worstNs, ns)
        if (now - windowStart >= 2_000_000_000L) {
            val secs = (now - windowStart) / 1e9
            val extra = named.entries.joinToString(" ") { (k, v) -> "$k=${v[0]}x mean ${"%.1f".format(v[1] / 1e6 / maxOf(v[0], 1))}ms worst ${"%.1f".format(v[2] / 1e6)}ms" }
            perfLog("$name fps=${"%.1f".format(frames / secs)} tick mean ${"%.2f".format(totalNs / 1e6 / frames)}ms worst ${"%.2f".format(worstNs / 1e6)}ms $extra")
            windowStart = now
            frames = 0
            totalNs = 0
            worstNs = 0
            named.clear()
        }
    }

    inline fun <T> time(label: String, block: () -> T): T {
        if (!enabled) return block()
        val t0 = System.nanoTime()
        val r = block()
        add(label, System.nanoTime() - t0)
        return r
    }

    /** Counts [ns] of named work, such as work timed off the main thread (call on the main thread). */
    fun add(label: String, ns: Long) {
        if (!enabled) return
        val v = named.getOrPut(label) { LongArray(3) }
        v[0]++
        v[1] += ns
        v[2] = maxOf(v[2], ns)
    }

    companion object {
        internal const val TAG = "OlympPerf"
        /** Set by the debug launch script `perf-log`. */
        @Volatile var enabled = false
    }
}

/**
 * Debug timing (launch script `perf-log`, tag `OlympPerf`): [mark] logs a named moment with the time
 * since the process started, and [watchMainThread] logs, every two seconds, how often the main
 * thread ran a frame callback and its longest gap, and each stall over [STALL_MS] at once, with the
 * last mark before it. Nothing runs unless `perf-log` is set.
 */
internal object PerfMarks {
    private const val STALL_MS = 50L
    private const val WINDOW_NS = 2_000_000_000L
    @Volatile private var lastMark = "start"
    private var watching = false
    /** Recompositions counted by [recomposed] in the current window (main thread only). */
    private val recompositions = LinkedHashMap<String, Int>()

    /** Counts a recomposition of [name] (call from a SideEffect); logged with the main-thread window. */
    fun recomposed(name: String) {
        if (!PerfMeter.enabled) return
        recompositions[name] = (recompositions[name] ?: 0) + 1
    }

    fun sinceStartMs() = android.os.SystemClock.uptimeMillis() - android.os.Process.getStartUptimeMillis()

    fun mark(label: String) {
        if (!PerfMeter.enabled) return
        lastMark = label
        perfLog("mark $label +${sinceStartMs()}ms")
    }

    fun watchMainThread() {
        if (!PerfMeter.enabled || watching) return
        watching = true
        // A heartbeat on the main looper (not Choreographer, which ticks about once a second in a
        // volume): how late each beat runs is how long the main thread was busy before it. Async, so
        // a view traversal's sync barrier (held until the volume's next vsync, up to a second) does
        // not hold it back while the thread is idle; coroutines on Dispatchers.Main are async too.
        val handler = android.os.Handler.createAsync(android.os.Looper.getMainLooper())
        val beatMs = 5L
        var due = 0L
        var windowStart = 0L
        var beats = 0
        var worst = 0L
        var stalls = 0
        var busy = 0L
        // While a beat is overdue, sample the main thread's stack every 100 ms (a poor man's profiler).
        Thread({
            val main = android.os.Looper.getMainLooper().thread
            while (true) {
                Thread.sleep(100)
                val overdue = android.os.SystemClock.uptimeMillis() - due
                if (due != 0L && overdue > 150) {
                    val frames = main.stackTrace.take(40).joinToString(" < ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
                    perfLog("sample +${overdue}ms: $frames")
                }
            }
        }, "olymp-perf-sampler").apply { isDaemon = true }.start()
        handler.post(object : Runnable {
            override fun run() {
                val now = android.os.SystemClock.uptimeMillis()
                if (due != 0L) {
                    val late = now - due
                    beats++
                    if (late > 0) busy += late
                    worst = maxOf(worst, late)
                    if (late >= STALL_MS) {
                        stalls++
                        perfLog("stall ${late}ms after '$lastMark' +${sinceStartMs()}ms")
                    }
                }
                if (windowStart == 0L) windowStart = now
                if (now - windowStart >= WINDOW_NS / 1_000_000) {
                    val counted = recompositions.entries.joinToString(" ") { (k, v) -> "$k=$v" }
                    recompositions.clear()
                    perfLog("main late ${busy * 100 / (now - windowStart)}% worst ${worst}ms stalls=$stalls recomposed: $counted")
                    windowStart = now
                    beats = 0
                    worst = 0
                    stalls = 0
                    busy = 0
                }
                due = now + beatMs
                handler.postDelayed(this, beatMs)
            }
        })
    }
}
