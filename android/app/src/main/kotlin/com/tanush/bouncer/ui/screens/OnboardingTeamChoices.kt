package com.tanush.bouncer.ui.screens

/** What a finished onboarding changes in the favourites. */
internal data class FavouriteChanges(val removed: List<String>, val added: List<String>)

/** Only the difference: favourites nobody touched keep their place in the user's order. */
internal fun favouriteChanges(before: Set<String>, chosen: Set<String>): FavouriteChanges =
    FavouriteChanges(removed = (before - chosen).toList(), added = (chosen - before).toList())

/** [chosen] after a tap on [team]. A full list takes no more, and can always be shortened. */
internal fun toggleTeam(chosen: Set<String>, team: String, max: Int): Set<String> = when {
    team in chosen -> chosen - team
    chosen.size < max -> chosen + team
    else -> chosen
}

/** The chips before anything is searched: the reader's own sides outside [popular], then [popular]. */
internal fun pickerTeams(popular: List<String>, picked: Collection<String>): List<String> =
    (picked - popular.toSet()).distinct() + popular
