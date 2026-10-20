package com.ambientintent.olymp.content

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.foundation.content.Resizability
import com.pico.spatial.ui.foundation.content.SpatialModelView
import com.pico.spatial.ui.foundation.content.Source
import com.pico.spatial.ui.foundation.layout.zOffset
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// SPIKE (temporary): five models on a ring to validate the carousel technique.
@Composable
fun HomeVolume() {
    val ids = listOf("matterhorn-hoernliweg", "eiger-trail", "pilatus-tomlishorn", "rigi-kulm-kaltbad", "saentis-tierwis")
    var front by remember { mutableIntStateOf(0) }
    val angle by animateFloatAsState(
        targetValue = -front * (360f / 5f),
        animationSpec = tween(600),
        label = "carousel",
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        repeat(5) { i ->
            val a = Math.toRadians((angle + i * 72f).toDouble())
            val x = sin(a).toFloat()
            val z = cos(a).toFloat() // 1 = front
            SpatialModelView(
                Source.assets("models/${ids[i]}-puck.glb"),
                modifier = Modifier
                    .offset { IntOffset((x * 300.dp.toPx()).roundToInt(), 0) }
                    .zOffset { z * 300.dp.toPx() }
                    .alpha(0.25f + 0.75f * (z + 1f) / 2f)
                    .size(220.dp)
                    .clickable { front = i },
                resizability = Resizability.FitInside,
            )
        }
    }
}
