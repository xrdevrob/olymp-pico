package com.ambientintent.olymp.ui.explore.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.pico.spatial.ui.design.CircularProgressIndicator
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.geometry.DpOffset3D
import com.pico.spatial.ui.foundation.geometry.NormalizedPoint3D
import com.pico.spatial.ui.foundation.window.Augment
import com.pico.spatial.ui.foundation.window.AugmentContentAlignment
import kotlinx.coroutines.delay

// A landscape that is ready this soon (a staged one, or a fast headset) shows no message at all.
private const val LOADING_GRACE_MS = 700L

/**
 * Feedback while the volume's models are still loading (the carousel's mountains at launch, or an
 * explored hike's landscape): a small glass note with a spinner, just above the base plate where they
 * will appear. It shows only after a moment, so a landscape that is already staged never flashes it,
 * and goes as soon as the models are ready. [label] says what is loading.
 */
@Composable
internal fun LandscapeLoading(loading: Boolean, label: Int = R.string.landscape_loading) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(loading) {
        if (loading) {
            delay(LOADING_GRACE_MS)
            shown = true
        } else {
            shown = false
        }
    }
    if (!shown) return
    Augment(
        anchor = NormalizedPoint3D.Bottom,
        alignment = AugmentContentAlignment.BottomCenter,
        offset = DpOffset3D(0.dp, (-48).dp, 0.dp),
        cornerRadius = 32.dp,
        enableMaterialBackground = true,
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp))
            Text(
                stringResource(label),
                style = PicoTheme.typography.labelLarge,
                color = PicoTheme.colorScheme.labelPrimary,
                maxLines = 1,
            )
        }
    }
}
