package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import com.tanush.bouncer.managers.TeamLogoManager
import com.tanush.bouncer.ui.theme.TeamColorRegistry
import com.tanush.bouncer.ui.theme.rememberTeamColors
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * A team's crest on a neutral circular plate, or its code when there is no crest.
 *
 * Six screens each had their own copy of this, and only two had a fallback: a team the logo map did
 * not know was a blank hole in the row. The crest is fitted, not cropped — Cricbuzz serves 4:3 flags
 * and shield crests, and a circle crop cut the edges off both.
 *
 * [bare] is for a crest beside its team's name on a card: no plate and no inset, because at that size
 * they left the crest itself too small to know. The team code keeps its plate, which is what makes a
 * column of crests and codes line up.
 *
 * A side with no crest has its code in its own colour on a soft tint of it, when the registry knows one.
 *
 * A crest that is a coloured rectangle fills the disc with its own colour, and a flag is cut round ([CrestGrounds]).
 *
 * [plated] puts it on the near-white [CrestPlate] disc in both modes: the badges of the black header.
 *
 * [ring] draws a 2dp ring in the team's colour, only for a side the registry knows.
 */
@Composable
fun TeamCrest(
    teamName: String,
    modifier: Modifier = Modifier,
    logoUrl: String? = null,
    size: Dp = 24.dp,
    ring: Boolean = false,
    acronym: String? = null,
    bare: Boolean = false,
    plated: Boolean = false,
) {
    val url = rememberCrestUrl(teamName, logoUrl, size)
    var loaded by rememberImageLoaded(url)
    var ground by remember(url) { mutableStateOf(CrestGrounds.of(url)) }
    val lightPlate = plated || bare && needsLightPlate(teamName, ground)
    val monogram = rememberMonogramPlate(teamName)
    val look = crestLook(teamName, ground, discOf(ground, bare, lightPlate), size)
    Box(
        modifier = modifier
            .size(size)
            .crestDisc(if (loaded) look.disc else monogram.fill)
            .crestRing(ringColorOf(teamName, ring)),
        contentAlignment = Alignment.Center,
    ) {
        if (!loaded) Monogram(crestMonogram(acronym ?: acronymOf(teamName), teamName), size, monogram.ink)
        if (url == null) return@Box
        CrestImage(url, teamName, look, lightPlate, shown = loaded) {
            if (it is AsyncImagePainter.State.Success) ground = CrestGrounds.learn(url, it.result.drawable)
            loaded = loadedAfter(it, loaded)
        }
    }
}

/** What shows round the picture (nothing for a bare crest, else a disc) and how the picture sits in it. */
private class CrestLook(val disc: Color?, val scale: ContentScale, val picture: Modifier = Modifier)

private fun crestLook(teamName: String, ground: CrestGround?, disc: Color?, size: Dp): CrestLook {
    val inset = if (disc == null) 0.dp else size * CREST_INSET
    return when {
        ground is CrestGround.Coloured -> CrestLook(disc, ContentScale.Fit)
        ground != CrestGround.Edgeless -> CrestLook(disc, ContentScale.Fit, Modifier.padding(inset))
        isCountrySide(teamName) -> CrestLook(disc ?: CrestPlate, ContentScale.Crop)
        // A logo that fills its picture: the whole of it, with its corners softened.
        else -> CrestLook(
            disc, ContentScale.Fit,
            Modifier.padding(inset).aspectRatio(CREST_ASPECT_W / CREST_ASPECT_H.toFloat()).clip(RoundedCornerShape(LOGO_CORNER)),
        )
    }
}

/** A crest drawn for white paper, or on it, is lost or a white box on a dark card. */
@Composable
private fun needsLightPlate(teamName: String, ground: CrestGround?): Boolean =
    BouncerThemeV2.isDark && (needsPlateOnDark(teamName) || ground == CrestGround.White)

private fun Modifier.crestDisc(color: Color?): Modifier = if (color != null) clip(CircleShape).background(color) else this

@Composable
private fun rememberCrestUrl(teamName: String, logoUrl: String?, size: Dp): String? {
    val px = with(LocalDensity.current) { size.roundToPx() }
    return remember(teamName, logoUrl, px) {
        TeamLogoManager.getBestLogoUrl(teamName.ifBlank { null }, logoUrl, px, px * CREST_ASPECT_H / CREST_ASPECT_W)
    }
}

@Composable
private fun discOf(ground: CrestGround?, bare: Boolean, lightPlate: Boolean): Color? = when {
    ground is CrestGround.Coloured -> ground.color
    lightPlate -> CrestPlate
    bare -> null
    else -> BouncerThemeV2.colors.surfaceVariant
}

private fun Modifier.crestRing(color: Color?): Modifier = if (color != null) border(RING_WIDTH, color, CircleShape) else this

/** Drawn from the first frame but unseen until [shown], while the code stands in. */
@Composable
private fun CrestImage(
    url: String,
    teamName: String,
    look: CrestLook,
    lightPlate: Boolean,
    shown: Boolean,
    onState: (AsyncImagePainter.State) -> Unit,
) {
    val context = LocalContext.current
    // A hardware bitmap's pixels cannot be read, and CrestGrounds reads some.
    val request = remember(url) { ImageRequest.Builder(context).data(url).allowHardware(false).build() }
    AsyncImage(
        model = request,
        contentDescription = teamName,
        contentScale = look.scale,
        colorFilter = rememberCrestTint(url, lightPlate),
        onState = onState,
        modifier = look.picture.fillMaxSize().alpha(if (shown) 1f else 0f),
    )
}

@Composable
private fun ringColorOf(teamName: String, ring: Boolean): Color? =
    if (ring && TeamColorRegistry.isKnown(teamName)) rememberTeamColors(teamName).primary else null

private val RING_WIDTH = 2.dp
private const val CREST_INSET = 0.12f
private const val LOGO_CORNER = 18
private const val CREST_ASPECT_W = 4
private const val CREST_ASPECT_H = 3
