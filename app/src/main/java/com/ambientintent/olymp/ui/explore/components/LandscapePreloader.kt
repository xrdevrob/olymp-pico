package com.ambientintent.olymp.ui.explore.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.pico.spatial.core.ecs.Entity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

/**
 * Keeps one landscape model loaded ahead of time (the carousel's front mountain), so
 * Explore can start its transition immediately instead of waiting for the GLB to load.
 */
internal class LandscapePreloader(private val scope: CoroutineScope) {
    private var asset: String? = null
    private var pending: Deferred<Entity>? = null

    fun prefetch(asset: String) {
        if (asset == this.asset) return
        discard()
        this.asset = asset
        pending = scope.async { load(asset) }
    }

    /** The preloaded entity for [asset] if it is the one prefetched, otherwise a fresh load. Ownership passes to the caller. */
    suspend fun take(asset: String): Entity {
        val ready = pending?.takeIf { asset == this.asset }
        this.asset = null
        pending = null
        return ready?.await() ?: load(asset)
    }

    fun discard() {
        val stale = pending
        asset = null
        pending = null
        stale?.let { scope.async { runCatching { it.await().destroy(true) } } }
    }

    private suspend fun load(asset: String) = Entity.loadSuspend(uriString = "asset://$asset")
}

@Composable
internal fun rememberLandscapePreloader(): LandscapePreloader {
    val scope = rememberCoroutineScope()
    val preloader = remember(scope) { LandscapePreloader(scope) }
    DisposableEffect(preloader) { onDispose { preloader.discard() } }
    return preloader
}

/**
 * Models every hike's scene and every carousel share (weather, sun and moon, the hiker, story dots,
 * the stage ring and pedestals): loaded once per process and kept off-scene as templates, which
 * users clone. Each hike's scene used to load its own ~30 of them, one after another, every time the
 * carousel settled on a mountain, queued behind the carousel's own loads; the map could not rise
 * until they were done.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal object SharedModels {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val models = HashMap<String, Deferred<Entity?>>()
    private var weather: Deferred<WeatherTemplates?>? = null
    private var sky: Deferred<SkyTemplates?>? = null

    /** The template for [asset] (never added to a scene: clone it), loading it the first time. */
    fun template(asset: String): Deferred<Entity?> = models.getOrPut(asset) {
        scope.async { runCatching { Entity.loadSuspend(uriString = "asset://$asset") }.getOrNull() }
    }.let { loaded ->
        // A failed load is tried again next time.
        if (loaded.isCompleted && loaded.getCompleted() == null) models.remove(asset).let { template(asset) } else loaded
    }

    /** Starts loading every one of [assets] at once: loads run side by side, not one after another. */
    fun warm(vararg assets: String) {
        assets.forEach { template(it) }
    }

    /** A new copy of [asset]'s template, for a scene to own. */
    suspend fun copy(asset: String): Entity? = template(asset).await()?.clone(Entity.CloneOptions())

    /** The weather's templates: WeatherLayer only clones them, so every hike shares one set. */
    suspend fun weather(): WeatherTemplates? = (weather ?: scope.async { WeatherTemplates.load() }.also { weather = it }).await()
        ?: null.also { weather = null }

    /** A fresh set of sun, glow, moon and path dots for one SkyLayer, which adopts them as its children. */
    suspend fun sky(): SkyTemplates? {
        val t = (sky ?: scope.async { SkyTemplates.load() }.also { sky = it }).await() ?: return null.also { sky = null }
        fun copy(e: Entity) = e.clone(Entity.CloneOptions())
        return SkyTemplates(copy(t.sun) ?: return null, copy(t.glow) ?: return null, copy(t.moon) ?: return null, copy(t.pathDot) ?: return null, copy(t.moonPathDot) ?: return null)
    }
}
