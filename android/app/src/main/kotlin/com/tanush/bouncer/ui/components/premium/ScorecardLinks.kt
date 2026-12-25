package com.tanush.bouncer.ui.components.premium

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.network.CricBuzzUrls
import com.tanush.bouncer.network.PlayerImageRegistry
import com.tanush.bouncer.network.PlayerImages
import com.tanush.bouncer.ui.navigation.BouncerScreen
import com.tanush.bouncer.ui.navigation.LocalOpenRoute

/**
 * Opens the player's profile, where something can navigate (the match overlay provides it). The
 * Cricbuzz id from the row's profile link goes with the name, so two players sharing a name open
 * the right one.
 */
@Composable
internal fun Modifier.playerLink(name: String, profileUrl: String): Modifier {
    val open = LocalOpenRoute.current ?: return this
    if (name.isBlank()) return this
    val label = stringResource(R.string.cd_open_player, name)
    val plain = PlayerImageRegistry.withoutRoleTags(name)
    val id = CricBuzzUrls.profileIdOf(profileUrl) ?: PlayerImages.playerId(plain)
    return clickable(onClickLabel = label) {
        open(BouncerScreen.PlayerDetail.createRoute(plain, id))
    }
}
