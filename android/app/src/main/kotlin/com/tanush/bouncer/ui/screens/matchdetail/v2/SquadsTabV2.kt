package com.tanush.bouncer.ui.screens.matchdetail.v2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.R
import com.tanush.bouncer.data.remote.MatchContextStore
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.models.ImpactSubEvent
import com.tanush.bouncer.models.MatchContext
import com.tanush.bouncer.network.MatchSquads
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CardHairline
import com.tanush.bouncer.ui.components.v2.CardText
import com.tanush.bouncer.ui.components.v2.LineRow
import com.tanush.bouncer.ui.components.v2.StatRowV2
import com.tanush.bouncer.ui.components.v2.TitledCard
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * Who is playing: the elevens (or the squads before the toss), any impact substitute brought on, who is on
 * debut, and Cricinfo's team news as written. A player opens their profile.
 */
@Composable
fun SquadsTabV2(
    match: CricketMatch,
    squads: MatchSquads?,
    impactSubs: List<ImpactSubEvent>,
    teamNews: String?,
) {
    val spacing = BouncerThemeV2.spacing
    // Cricinfo's debutants, from the match's context file (also read by Info, and cached).
    val context by produceState<MatchContext?>(initialValue = null, match.id) {
        value = MatchContextStore.get(match.id, finished = match.isCompleted)
    }
    // Names alone. The page's team for a debutant is the player's COUNTRY ("AUS" for a Victoria
    // player in a Sheffield Shield match), not the side they are playing for.
    val debutants = context?.cricinfo?.debutants.orEmpty().map { it.name }.filter { it.isNotBlank() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(CARD_GAP),
        verticalArrangement = Arrangement.spacedBy(CARD_GAP),
    ) {
        teamSheetItems(match, squads)
        impactSubItems(impactSubs)
        if (debutants.isNotEmpty()) {
            item(key = "debutants") {
                BouncerCard {
                    StatRowV2(
                        label = stringResource(R.string.squads_on_debut),
                        value = debutants.joinToString(", "),
                        showDivider = false,
                    )
                }
            }
        }
        teamNews?.takeIf { it.isNotBlank() }?.let { news ->
            item(key = "team_news") {
                TitledCard(stringResource(R.string.squads_team_news)) {
                    CardText(news)
                }
            }
        }
        item(key = "bottom") { Spacer(Modifier.height(spacing.xxl)) }
    }
}

private fun LazyListScope.impactSubItems(impactSubs: List<ImpactSubEvent>) {
    if (impactSubs.isEmpty()) return
    item(key = "impact_subs") {
        TitledCard(stringResource(R.string.squads_impact_subs)) {
            impactSubs.forEachIndexed { index, sub ->
                if (index > 0) CardHairline()
                ImpactSubRow(sub)
            }
        }
    }
}

@Composable
private fun ImpactSubRow(sub: ImpactSubEvent) {
    val over = sub.over.takeIf { it.isNotBlank() }?.let { stringResource(R.string.squads_impact_sub_over, it) }
    LineRow(
        title = stringResource(R.string.squads_impact_sub_line, sub.playerIn, sub.playerOut),
        detail = listOf(sub.team, over).filter { !it.isNullOrBlank() }.joinToString(", "),
    )
}
