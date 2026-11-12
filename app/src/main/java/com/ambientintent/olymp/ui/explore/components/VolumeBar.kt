package com.ambientintent.olymp.ui.explore.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import com.pico.spatial.ui.platform.ViewPoint

/**
 * Glass bar hanging just below the volume's front-bottom edge, so it never covers the base
 * plate, and following the wearer to whichever side of the volume they look from.
 */
@Composable
internal fun VolumeBar(content: @Composable () -> Unit) {
    Augment(
        anchor = NormalizedPoint3D.BottomFront,
        alignment = AugmentContentAlignment.TopCenter,
        followViewpoints = ViewPoint.All,
        cornerRadius = 32.dp,
        enableMaterialBackground = true,
        content = content,
    )
}

/** The hike bars' width (Trail, Weather), and every bar's in a compact volume. */
internal const val BAR_DP = 880f
internal const val BAR_COMPACT_DP = 760f
