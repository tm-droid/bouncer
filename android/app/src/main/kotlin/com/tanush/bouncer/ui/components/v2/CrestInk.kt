package com.tanush.bouncer.ui.components.v2

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import com.tanush.bouncer.managers.LogoInk
import com.tanush.bouncer.managers.TeamLogoManager
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.ui.theme.v2.Ink

/**
 * The reversal for the crest at [url] when it would vanish on this theme's plate: a single-ink crest
 * redrawn in `onSurface`, keeping its own shape and cut-outs (`SrcIn`). England's navy crest is white
 * on the dark plate, New Zealand's white fern black on the light one, and Scotland's is one colour on
 * both ([LogoInk.Both]); every other crest is untouched.
 */
@Composable
fun rememberCrestTint(url: String?, onLightPlate: Boolean = false): ColorFilter? {
    val colors = BouncerThemeV2.colors
    val ink = TeamLogoManager.logoInk(url)
    // On the light plate a crest is drawn as it is in light mode, whichever mode the app is in.
    val dark = colors.isDark && !onLightPlate
    val redrawn = if (onLightPlate) Ink else colors.onSurface
    return remember(ink, dark, redrawn) {
        val vanishes = ink == LogoInk.Both || (ink != null && (ink == LogoInk.Light) == !dark)
        if (vanishes) ColorFilter.tint(redrawn, BlendMode.SrcIn) else null
    }
}

/** The near-white disc a crest sits on wherever the ground is black: crests are drawn for paper. */
internal val CrestPlate = Color(0xFFF1F1F3)

/**
 * Crests of several colours whose darkest part is lost on a dark card, so reversing them is no help:
 * Australia's green animals, Perth's lettering. In dark mode these keep the plate even in a list.
 */
internal fun needsPlateOnDark(teamName: String): Boolean =
    teamName.trim().lowercase().let { name -> LOST_ON_DARK.any(name::startsWith) }

private val LOST_ON_DARK = listOf("australia", "perth scorchers")
