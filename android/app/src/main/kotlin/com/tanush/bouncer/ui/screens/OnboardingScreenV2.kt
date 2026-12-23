package com.tanush.bouncer.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.NotificationPermission
import com.tanush.bouncer.utils.PreferencesHelper
import kotlinx.coroutines.launch

private const val PAGE_COUNT = 4
private const val PAGE_WELCOME = 0
private const val PAGE_YOUR_CRICKET = 1
private const val PAGE_NOTIFICATIONS = 2
private const val PAGE_COMPLETE = 3

/**
 * First-run setup, and "Redo setup" from More. It opens on what is already chosen, so a redo can
 * drop a team as well as add one.
 *
 * [onComplete] gets the newly chosen competition key, or null when it is as it was. Home restores
 * its filters once per ViewModel, so on a redo the caller has to hand it the new one.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreenV2(onComplete: (newCategory: String?) -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val pagerState = rememberPagerState(pageCount = { PAGE_COUNT })
    val goTo: (Int) -> Unit = { page -> scope.launch { pagerState.animateScrollToPage(page) } }

    val teamsBefore = rememberSaveable { FavouriteTeamsManager.favourites.value.toSet() }
    val categoryBefore = rememberSaveable {
        PreferencesHelper.getString(context, PreferencesHelper.KEY_PREFERRED_CATEGORY, CATEGORY_ALL)
    }
    var selectedTeams by rememberSaveable { mutableStateOf(teamsBefore) }
    var selectedCategory by rememberSaveable { mutableStateOf(categoryBefore) }
    val allowNotifications = rememberAllowNotifications(onAsked = { goTo(PAGE_COMPLETE) })

    // System Back steps back through the pages; it used to leave the app from any of them.
    val previousPage = previousOnboardingPage(pagerState.currentPage)
    BackHandler(enabled = previousPage != null) { goTo(previousPage ?: PAGE_WELCOME) }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BouncerThemeV2.colors.background)
            // Edge to edge, the screen drew under the system bars: Skip sat inside the status bar
            // (y 79-132 of a 128px bar on the test emulator), where the system takes the touch, so
            // a tap on it did nothing. The keyboard is part of the safe area too.
            .safeDrawingPadding()
            .padding(BouncerThemeV2.spacing.lg),
    ) {
        SkipRow(visible = pagerState.currentPage != PAGE_COUNT - 1, onSkip = { leave(null) })
        OnboardingPager(
            pagerState = pagerState,
            selectedTeams = selectedTeams,
            onTeamsChanged = { selectedTeams = it },
            selectedCategory = selectedCategory,
            onCategoryChanged = { selectedCategory = it },
            onAllowNotifications = allowNotifications,
            onSkipNotifications = { goTo(PAGE_COMPLETE) },
            modifier = Modifier.weight(1f),
        )
        // Out of the way while a team is typed, or the matches get a strip between it and the field.
        if (!WindowInsets.isImeVisible) {
            OnboardingFooter(
                currentPage = pagerState.currentPage,
                onNext = { goTo(pagerState.currentPage + 1) },
                onFinish = finish,
            )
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

@Composable
private fun SkipRow(visible: Boolean, onSkip: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        if (visible) {
            TextButton(onClick = onSkip) {
                Text(stringResource(R.string.action_skip), color = BouncerThemeV2.colors.textSecondary)
            }
        }
    }
}

/** The page dots, and Next (Get started on the last page). The notifications page has its own buttons. */
@Composable
private fun OnboardingFooter(currentPage: Int, onNext: () -> Unit, onFinish: () -> Unit) {
    val isLastPage = currentPage == PAGE_COUNT - 1
    PageIndicator(current = currentPage, count = PAGE_COUNT)
    if (currentPage != PAGE_NOTIFICATIONS) {
        PrimaryOnboardingButton(
            text = stringResource(if (isLastPage) R.string.onboarding_get_started else R.string.action_next),
            onClick = if (isLastPage) onFinish else onNext,
        )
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
    selectedTeams: Set<String>,
    onTeamsChanged: (Set<String>) -> Unit,
    selectedCategory: String,
    onCategoryChanged: (String) -> Unit,
    onAllowNotifications: () -> Unit,
    onSkipNotifications: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HorizontalPager(state = pagerState, modifier = modifier) { page ->
        when (page) {
            PAGE_WELCOME -> WelcomePage()
            PAGE_YOUR_CRICKET -> YourCricketPage(selectedTeams, onTeamsChanged, selectedCategory, onCategoryChanged)
            PAGE_NOTIFICATIONS -> NotificationsPage(selectedTeams.size, onAllowNotifications, onSkipNotifications)
            PAGE_COMPLETE -> CompletePage(teamCount = selectedTeams.size, category = selectedCategory)
        }
    }
}

/** "Page 2 of 4" to a screen reader; the dots alone said nothing. */
@Composable
private fun PageIndicator(current: Int, count: Int) {
    val colors = BouncerThemeV2.colors
    val description = stringResource(R.string.onboarding_page_indicator, current + 1, count)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = BouncerThemeV2.spacing.lg)
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.Center,
    ) {
        repeat(count) { i ->
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(if (i == current) 10.dp else 8.dp)
                    .clip(CircleShape)
                    .background(if (i == current) colors.primary else colors.surfaceVariant),
            )
        }
    }
}

/** A minimum height, not a fixed one: a fixed 48dp clipped the label at large font sizes. */
@Composable
internal fun PrimaryOnboardingButton(text: String, onClick: () -> Unit) {
    val colors = BouncerThemeV2.colors
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
        ),
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

