package com.tanush.bouncer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImagePainter
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.tanush.bouncer.data.local.entities.HighlightEntity
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

@Composable
fun HighlightClipCard(
    highlight: HighlightEntity,
    onClick: (HighlightEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = BouncerThemeV2.colors
    val errorLogged = remember { mutableStateOf(false) }

    BouncerCard(modifier.fillMaxWidth().clickable { onClick(highlight) }) {
        SubcomposeAsyncImage(
            model = highlight.imgUrl,
            contentDescription = highlight.title,
            modifier = Modifier.fillMaxWidth().aspectRatio(VIDEO_RATIO),
            contentScale = ContentScale.Crop,
        ) {
            when (val state = painter.state) {
                is AsyncImagePainter.State.Error -> {
                    LaunchedEffect(highlight.imgUrl) {
                        if (!errorLogged.value && isReportableThumbnailFailure(state.result.throwable)) {
                            errorLogged.value = true
                            io.sentry.Sentry.captureMessage(
                                "Highlight image URL failed: ${highlight.imgUrl}",
                                io.sentry.SentryLevel.WARNING
                            )
                        }
                    }
                    Box(
                        modifier = Modifier.fillMaxSize().background(colors.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.VideoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = colors.textSecondary,
                        )
                    }
                }
                else -> SubcomposeAsyncImageContent()
            }
        }
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            // Two lines kept for the title, so the clips in one row end level.
            Text(
                text = highlight.title,
                style = BouncerThemeV2.typography.bodyMedium,
                color = colors.onSurface,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = highlight.channel,
                style = BouncerThemeV2.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private const val VIDEO_RATIO = 16f / 9f

/**
 * Offline, and a thumbnail its host has taken down (a 404 on `i.ytimg.com`), are both expected: the
 * card shows its placeholder and nothing in the app can bring the image back (ANDROID-5Q). Anything
 * else, such as a body Coil could not decode, is a fault worth a report.
 */
internal fun isReportableThumbnailFailure(t: Throwable): Boolean =
    t !is java.io.IOException && t !is coil.network.HttpException
