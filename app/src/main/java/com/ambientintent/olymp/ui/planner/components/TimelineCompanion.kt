package com.ambientintent.olymp.ui.planner.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ambientintent.olymp.R
import com.ambientintent.olymp.domain.model.HistoryImage
import com.ambientintent.olymp.domain.model.StoryChapter
import com.ambientintent.olymp.ui.explore.components.text
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.SegmentControl
import com.pico.spatial.ui.design.SegmentItem
import com.pico.spatial.ui.design.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val IMAGE_MAX_HEIGHT_DP = 560

/**
 * The timeline's companion window: the event under the scrubber as a picture, large, with its
 * caption and credit; where there is a photo of the same view today, Then and Now switch between them.
 */
@Composable
internal fun TimelineCompanion(chapter: StoryChapter, modifier: Modifier = Modifier) {
    var showNow by rememberSaveable(chapter.title.en) { mutableStateOf(false) }
    val picture = if (showNow) chapter.now ?: chapter.image else chapter.image
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(chapter.time.text(), style = PicoTheme.typography.titleMedium, color = PicoTheme.colorScheme.labelSecondary)
        Text(chapter.title.text(), style = PicoTheme.typography.headlineSmall, color = PicoTheme.colorScheme.labelPrimary)
        if (chapter.image != null && chapter.now != null) {
            SegmentControl(modifier = Modifier.width(240.dp)) {
                SegmentItem(selected = !showNow, onClick = { showNow = false }, title = { Text(stringResource(R.string.timeline_then)) })
                SegmentItem(selected = showNow, onClick = { showNow = true }, title = { Text(stringResource(R.string.timeline_now)) })
            }
        }
        if (picture != null) {
            Picture(picture)
        } else {
            Text(chapter.body.text(), style = PicoTheme.typography.bodyLarge, color = PicoTheme.colorScheme.labelSecondary)
        }
    }
}

@Composable
private fun Picture(picture: HistoryImage) {
    val context = LocalContext.current
    // Decoded off the main thread: the pictures are up to 1,600 px across.
    val bitmap by produceState<ImageBitmap?>(null, picture.asset) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open(picture.asset).use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().heightIn(max = IMAGE_MAX_HEIGHT_DP.dp), contentAlignment = Alignment.Center) {
            bitmap?.let {
                Image(
                    bitmap = it,
                    contentDescription = picture.caption.text(),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)),
                )
            }
        }
        Text(picture.caption.text(), style = PicoTheme.typography.bodyMedium, color = PicoTheme.colorScheme.labelPrimary)
        Text(
            stringResource(R.string.timeline_picture_credit, picture.author, picture.license),
            style = PicoTheme.typography.labelSmall,
            color = PicoTheme.colorScheme.labelTertiary,
            modifier = Modifier.padding(bottom = 24.dp),
        )
    }
}
