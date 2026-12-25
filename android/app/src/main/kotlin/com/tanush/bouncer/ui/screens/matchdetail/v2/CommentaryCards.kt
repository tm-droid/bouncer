package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/** The way to the commentary from Summary. */
@Composable
internal fun CommentaryLinkCard(onOpen: () -> Unit) {
    BouncerCard { LineRow(title = stringResource(R.string.live_all_commentary), detail = "", onClick = onOpen) }
}

/** Why there is no commentary yet, in place of the feed. */
@Composable
internal fun CommentaryPausedCard(text: String) {
    BouncerCard(Modifier.padding(horizontal = CARD_GAP).fillMaxWidth()) {
        Text(
            text = text,
            style = BouncerThemeV2.typography.bodyMedium,
            color = BouncerThemeV2.colors.textSecondary,
            modifier = Modifier.padding(CARD_INSET),
        )
    }
}
