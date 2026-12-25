package com.tanush.bouncer.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.NotificationPermission
import com.tanush.bouncer.utils.PreferencesHelper
import kotlinx.coroutines.launch

/**
 * First-run setup, and "Redo setup" from More. It opens on what is already chosen, so a redo can
 * drop a team as well as add one.
 *
 * [onComplete] gets the newly chosen competition key, or null when it is as it was. Home restores
 * its filters once per ViewModel, so on a redo the caller has to hand it the new one.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreenV2(onComplete: (newCategory: String?) -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val pagerState = rememberPagerState(pageCount = { OnboardingStep.entries.size })
    val step = OnboardingStep.entries[pagerState.currentPage]
    val focusManager = LocalFocusManager.current
    // Swiped away from with the keyboard up, the team page left every page after it without a button.
    LaunchedEffect(pagerState.currentPage) { focusManager.clearFocus() }
    val goTo: (Int) -> Unit = { page -> scope.launch { pagerState.animateScrollToPage(page) } }

    val teamsBefore = rememberSaveable { FavouriteTeamsManager.favourites.value.toSet() }
    val categoryBefore = rememberSaveable {
        PreferencesHelper.getString(context, PreferencesHelper.KEY_PREFERRED_CATEGORY, CATEGORY_ALL)
    }
    var selectedTeams by rememberSaveable { mutableStateOf(teamsBefore) }
    var selectedCategory by rememberSaveable { mutableStateOf(categoryBefore) }
    val toLastPage = { goTo(OnboardingStep.READY.ordinal) }
    val allowNotifications = rememberAllowNotifications(onAsked = toLastPage)

    // System Back steps back through the pages; it used to leave the app from any of them.
    val previousPage = previousOnboardingPage(pagerState.currentPage)
    BackHandler(enabled = previousPage != null) { goTo(previousPage ?: 0) }

    // Skipping changes no preference: it used to save the picks so far, and "All" over a category
    // chosen earlier.
    val leave: (String?) -> Unit = { newCategory ->
        PreferencesHelper.setBoolean(context, PreferencesHelper.KEY_ONBOARDING_COMPLETE, true)
        onComplete(newCategory)
    }
    val finish = {
        saveTeams(favouriteChanges(teamsBefore, selectedTeams))
        val newCategory = selectedCategory.takeIf { it != categoryBefore }
        newCategory?.let { PreferencesHelper.setString(context, PreferencesHelper.KEY_PREFERRED_CATEGORY, it) }
        leave(newCategory)
    }

    // Only the field and what it finds while a team is typed, or the matches get a strip between the two.
    val typing = WindowInsets.isImeVisible
    val picks = OnboardingPicks(selectedTeams, selectedCategory)
    Column(Modifier.fillMaxSize().background(BouncerThemeV2.colors.background)) {
        OnboardingHeader(step, picks, brief = typing, onSkip = { leave(null) })
        Column(
            Modifier
                .weight(1f)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)),
        ) {
            OnboardingPager(
                pagerState = pagerState,
                picks = picks,
                onTeamsChanged = { selectedTeams = it },
                onCategoryChanged = { selectedCategory = it },
                modifier = Modifier.weight(1f),
            )
            if (!typing) {
                OnboardingFooter(
                    step = step,
                    onNext = { goTo(pagerState.currentPage + 1) },
                    onAllow = allowNotifications,
                    onNotNow = toLastPage,
                    onFinish = finish,
                )
            }
        }
    }
}

/** Removals first, so a full list has room for what replaces them. */
private fun saveTeams(changes: FavouriteChanges) {
    changes.removed.forEach(FavouriteTeamsManager::remove)
    changes.added.forEach { FavouriteTeamsManager.add(it) }
}

/** Asks for the notification permission where there is one, then [onAsked] whatever the answer. */
@Composable
private fun rememberAllowNotifications(onAsked: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* granted or denied — proceed either way */ }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            NotificationPermission.markRequested(context)
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        onAsked()
    }
}

/**
 * The four pages. Swipeable both ways, like Back: a first-run user who wants to change a pick after
 * seeing the permission page can go back to it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OnboardingPager(
    pagerState: PagerState,
    picks: OnboardingPicks,
    onTeamsChanged: (Set<String>) -> Unit,
    onCategoryChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    HorizontalPager(state = pagerState, modifier = modifier) { page ->
        when (OnboardingStep.entries[page]) {
            OnboardingStep.WELCOME -> WelcomePage()
            OnboardingStep.YOUR_CRICKET -> YourCricketPage(picks.teams, onTeamsChanged, picks.category, onCategoryChanged)
            OnboardingStep.ALERTS -> NotificationsPage()
            OnboardingStep.READY -> CompletePage(picks.teams)
        }
    }
}
