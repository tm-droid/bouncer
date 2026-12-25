package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tanush.bouncer.network.PlayerImageRegistry
import com.tanush.bouncer.network.PlayerImages
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * A person's photo on a circular plate, or their initials when there is none or it fails to load.
 * Replaces the generic person glyph every player row used, which made a list of players a column of
 * identical silhouettes. With no [imageUrl] the photo is whatever [PlayerImages] learned for the
 * Cricbuzz [id] or the [name], so a scorecard row shows the face its squad carried. Decorative for
 * TalkBack: every caller shows the name beside it, which would otherwise be read twice.
 */
@Composable
fun PersonAvatar(
    name: String,
    modifier: Modifier = Modifier,
    imageUrl: String? = null,
    size: Dp = 40.dp,
    id: String? = null,
) {
    val colors = BouncerThemeV2.colors
    val imageUrl = imageUrl?.takeIf { it.isNotBlank() }?.let(PlayerImageRegistry::onImageHost) ?: PlayerImages.url(id, name)
    var loaded by rememberImageLoaded(imageUrl)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.surfaceVariant)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        if (!loaded) Monogram(text = personInitials(name), size = size, color = colors.textSecondary)
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onState = { loaded = loadedAfter(it, loaded) },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (loaded) 1f else 0f),
            )
        }
    }
}

/** "Virat Kohli" -> "VK", "Rashid Khan Arman" -> "RA", "Shakib" -> "S". */
internal fun personInitials(name: String): String {
    val words = PlayerImageRegistry.withoutRoleTags(name).split(Regex("\\s+")).filter { w -> w.firstOrNull()?.isLetter() == true }
    return when {
        words.isEmpty() -> ""
        words.size == 1 -> words[0].take(1).uppercase()
        else -> "${words.first().first()}${words.last().first()}".uppercase()
    }
}
