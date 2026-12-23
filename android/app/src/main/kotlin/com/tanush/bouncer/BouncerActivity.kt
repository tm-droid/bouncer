package com.tanush.bouncer

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.tanush.bouncer.liveactivity.LiveUpdateNotifier
import com.tanush.bouncer.managers.FavouriteTeamsManager
import com.tanush.bouncer.managers.FixtureFollowUps
import com.tanush.bouncer.managers.MatchSubscriptionManager
import com.tanush.bouncer.services.LiveUpdateService
import com.tanush.bouncer.managers.toFollowFixture
import com.tanush.bouncer.services.AppUpdateGate
import com.tanush.bouncer.viewmodels.LiveActivityViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Main entry point for the Bouncer cricket app.
 *
 * Uses Jetpack Compose with Material 3, edge-to-edge display, and a
 * bottom-navigation–driven single-Activity architecture.
 */
class BouncerActivity : ComponentActivity() {
    private val externalDeepLinkUri = mutableStateOf<String?>(null)
    private val updateGate = AppUpdateGate(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Leaves with the first frame. It used to be held for at least 300 ms, which only delayed
        // launches whose first frame was ready sooner.
        installSplashScreen()
        super.onCreate(savedInstanceState)

        io.sentry.Sentry.addBreadcrumb(
            io.sentry.Breadcrumb().apply {
                category = "app.lifecycle"
                message = "BouncerActivity.onCreate"
                level = io.sentry.SentryLevel.INFO
            }
        )

        enableEdgeToEdge()

        LiveUpdateNotifier(applicationContext).ensureChannel()
        // Foreground-service starts are refused from the background, so a subscription made while
        // the app was closed only becomes a Live Update here.
        MatchSubscriptionManager.resumeLiveUpdates(this)
        // No notification permission request here. It used to fire the bare system dialog on every
        // cold start for anyone without the permission, the user who said no in onboarding
        // included. It is asked in context instead: onboarding, the bell, a reminder
        // (`rememberNotificationAccess`), with a rationale before any second ask.
        followFavouriteFixtures()
        // Only on a fresh launch. A recreation (theme, font scale, locale) hands back the same
        // intent, and reading it again reopened a match the reader had already closed.
        if (savedInstanceState == null) externalDeepLinkUri.value = intent?.dataString
        updateGate.check()

        setContent {
            val updateRequired by updateGate.required.collectAsStateWithLifecycle()
            com.tanush.bouncer.ui.BouncerRoot(
                updateRequired = updateRequired,
                onUpdateClick = updateGate::update,
                externalDeepLinkUri = externalDeepLinkUri.value,
                // Cleared once handled, so the next alert for the same match — the same URI — is
                // a new value and opens it again.
                onDeepLinkConsumed = { externalDeepLinkUri.value = null },
            )
        }
    }

    override fun onStart() {
        super.onStart()
        LiveUpdateService.retryRefused(this)
    }

    override fun onResume() {
        super.onResume()
        updateGate.resumeIfInProgress()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        externalDeepLinkUri.value = intent.dataString
    }

    /**
     * Every current match list the screens load is checked for a favourite team's matches (followed for
     * alerts) and for reminders waiting on a start time, and the favourites are re-checked when
     * they change, which is what undoes a removed team's follows. The view model is the one the
     * screens use: same owner, same default key.
     */
    private fun followFavouriteFixtures() {
        val matches = ViewModelProvider(this)[LiveActivityViewModel::class.java]
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Not allMatches: that also holds lists saved hours ago, shown while new ones load.
                combine(matches.currentLists, FavouriteTeamsManager.favourites) { list, _ -> list }
                    .collectLatest { list ->
                        withContext(Dispatchers.IO) {
                            FixtureFollowUps.onFixtures(applicationContext, list.map { it.toFollowFixture() })
                        }
                    }
            }
        }
    }
}
