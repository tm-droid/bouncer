package com.tanush.bouncer.ui.screens.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.PlayerProfile
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.CardTitle
import com.tanush.bouncer.ui.components.v2.RowArrow
import com.tanush.bouncer.ui.components.v2.StatRowV2
import com.tanush.bouncer.ui.components.v2.cardPart
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import java.time.LocalDate

/** One section of a player page as a card of its own. */
internal fun LazyListScope.sectionCard(key: String, content: @Composable ColumnScope.() -> Unit) {
    item(key = key) { Column(Modifier.cardPart(first = true, last = true), content = content) }
}

/** A row of a card that opens another page. */
@Composable
internal fun CardLink(text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = CARD_INSET, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = BouncerThemeV2.typography.titleSmall,
            color = BouncerThemeV2.colors.onSurface,
            modifier = Modifier.weight(1f),
        )
        RowArrow()
    }
}

/** Born, how they bat and bowl, who for, and then the profile's own words when it has any. */
internal fun LazyListScope.playerAboutItems(profile: PlayerProfile) {
    val facts = listOf(
        R.string.player_born to bornLine(profile.dateOfBirth, LocalDate.now()),
        R.string.people_bats to profile.battingStyle,
        R.string.people_bowls to profile.bowlingStyle,
        R.string.people_played_for to profile.teams.joinToString(", "),
    ).filter { (_, value) -> value.isNotBlank() }
    val bio = profile.bio.trim()
    if (facts.isEmpty() && bio.isEmpty()) return
    sectionCard(key = "about") {
        CardTitle(stringResource(R.string.player_about))
        facts.forEachIndexed { index, (label, value) ->
            StatRowV2(label = stringResource(label), value = value, showDivider = index < facts.lastIndex)
        }
        if (bio.isNotEmpty()) {
            if (facts.isNotEmpty()) CardHairline()
            Text(
                text = bio,
                style = BouncerThemeV2.typography.bodyLarge,
                color = BouncerThemeV2.colors.onSurface,
                modifier = Modifier.padding(
                    start = CARD_INSET,
                    end = CARD_INSET,
                    top = if (facts.isEmpty()) 0.dp else 14.dp,
                    bottom = CARD_INSET,
                ),
            )
        }
    }
}
