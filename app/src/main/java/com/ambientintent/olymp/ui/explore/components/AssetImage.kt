package com.ambientintent.olymp.ui.explore.components

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A picture from the app's assets, decoded off the main thread (null while loading, or if missing). */
@Composable
internal fun rememberAssetImage(asset: String?, sampleSize: Int = 1): State<ImageBitmap?> {
    val context = LocalContext.current
    return produceState<ImageBitmap?>(null, asset, sampleSize) {
        value = asset?.let {
            withContext(Dispatchers.IO) {
                val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                runCatching { context.assets.open(it).use { s -> BitmapFactory.decodeStream(s, null, options)?.asImageBitmap() } }.getOrNull()
            }
        }
    }
}
