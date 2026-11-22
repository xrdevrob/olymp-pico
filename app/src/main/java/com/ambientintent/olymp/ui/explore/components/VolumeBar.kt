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

/**
 * Every bar's width (the carousel's and the hike tabs'), so the glass keeps its size from one view to
 * the next; inside the volume's default 960 dp, which cuts anything wider. In a compact volume, the
 * compact width.
 */
internal const val BAR_DP = 920f
internal const val BAR_COMPACT_DP = 760f
