package com.tanush.bouncer.ui.screens.player

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import com.tanush.bouncer.data.history.HistoryClient
import com.tanush.bouncer.data.history.HistoryNameRow
import com.tanush.bouncer.models.PlayerProfile
import com.tanush.bouncer.network.CricBuzzUrls
import com.tanush.bouncer.services.PlayerCacheWorker
import com.tanush.bouncer.utils.CareerJoin
import com.tanush.bouncer.utils.PlayerNameMatch
import com.tanush.bouncer.utils.shareText
import io.sentry.Sentry
import kotlinx.coroutines.CancellationException

/** Shares the player's name and, when a numeric Cricbuzz id is known, the profile link. */
internal fun Context.sharePlayer(profile: PlayerProfile?, playerName: String, cricbuzzId: String?) {
    val name = profile?.name ?: playerName
    val id = (cricbuzzId ?: profile?.id)?.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
    val text = if (id == null) name else "$name\n${CricBuzzUrls.BASE}/profiles/$id"
    shareText(text, subject = name)
}

/** Opens the Cricsheet career of [row] under [name]; null when there is no safe join or no handler. */
internal fun careerLinkFor(
    row: HistoryNameRow?,
    open: ((id: String, name: String) -> Unit)?,
    name: String,
): (() -> Unit)? = row?.let { r -> open?.let { o -> { o(r.id, name) } } }

/**
 * Room, then the shared Appwrite table, then Cricbuzz — the order `PlayerCacheWorker` already uses.
 * This screen used to scrape unconditionally and read neither cache, so it disagreed with search
 * (which answers from Room) about the same player and spent a page load on every open of a profile
 * some other device had already scraped.
 *
 * [onSaved] runs at once with the device's own copy when that is past its week, so a player seen before
 * opens without a wait. [onLoaded] runs as soon as a current profile exists, and again when a scrape
 * fills in a copy that held only stats. A scrape is stored here rather than left to a worker that would
 * search and scrape the same player again. A cache failure must not fail the screen that already has
 * its profile.
 */
internal suspend fun loadPlayerProfile(
    context: Context,
    playerName: String,
    cricbuzzId: String?,
    onSaved: (PlayerProfile) -> Unit,
    onLoaded: (PlayerProfile) -> Unit,
) {
    val scraped = PlayerCacheWorker.loadProfile(
        context, playerName, cricbuzzId, onSaved = onSaved, onLoaded = onLoaded,
    ) ?: return
    try {
        PlayerCacheWorker.storeProfile(
            context,
            PlayerCacheWorker.cacheKeyFor(playerName, cricbuzzId),
            scraped,
            teamName = scraped.country,
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Sentry.captureException(e)
    }
}

/**
 * The player's Cricsheet record, only on a certain join (surname, first initial, side). A miss, an
 * ambiguous name or a failed load leaves it null and the page without the link.
 */
@Composable
internal fun careerRowFor(profile: PlayerProfile?): HistoryNameRow? = produceState<HistoryNameRow?>(null, profile) {
    value = null
    val loaded = profile ?: return@produceState
    val letter = PlayerNameMatch.letters(loaded.name).firstOrNull() ?: return@produceState
    val names = HistoryClient.names(letter) ?: return@produceState
    value = CareerJoin.link(loaded.name, loaded.country.ifBlank { loaded.teams.firstOrNull().orEmpty() }, names, loaded.id)
}.value
