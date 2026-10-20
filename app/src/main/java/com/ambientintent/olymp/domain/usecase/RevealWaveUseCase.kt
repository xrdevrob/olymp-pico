package com.ambientintent.olymp.domain.usecase

/**
 * Opacity of each reveal band of a place scene at reveal progress `t` (0..1).
 *
 * Bands are shells by distance from the scene's ground point (tools/splats/bands.py), inner
 * first. Each fades in over [softness] of the reveal, starting a little after the band inside
 * it, so the scene blooms outward from its base. Running `t` back to 0 dissolves it from the
 * outside in.
 */
class RevealWaveUseCase(private val softness: Float = 0.38f) {

    operator fun invoke(t: Float, band: Int, bands: Int): Float {
        if (bands <= 1) return t.coerceIn(0f, 1f)
        val start = band.toFloat() / (bands - 1) * (1f - softness)
        val x = ((t - start) / softness).coerceIn(0f, 1f)
        return x * x * (3f - 2f * x) // smoothstep: soft leading and trailing edges
    }
}
