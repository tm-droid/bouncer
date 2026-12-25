package com.tanush.bouncer.ui.components.v2

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImagePainter
import coil.imageLoader
import coil.memory.MemoryCache

/**
 * Whether the image at [url] is drawn yet, starting true when it is already decoded in memory. It
 * always started false, so every row scrolled back into view composed its monogram, measured it, and
 * threw it away a frame later.
 */
@Composable
internal fun rememberImageLoaded(url: String?): MutableState<Boolean> {
    val loader = LocalContext.current.imageLoader
    return remember(url) {
        mutableStateOf(!url.isNullOrBlank() && loader.memoryCache?.get(MemoryCache.Key(url)) != null)
    }
}

/** Loading says nothing new: a crest found in memory passes through it on the way to Success. */
internal fun loadedAfter(state: AsyncImagePainter.State, loaded: Boolean): Boolean = when (state) {
    is AsyncImagePainter.State.Success -> true
    is AsyncImagePainter.State.Error -> false
    else -> loaded
}
