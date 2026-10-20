package com.ambientintent.olymp.ui.explore.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.pico.spatial.core.ecs.Entity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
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
