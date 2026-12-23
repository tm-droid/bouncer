package com.tanush.bouncer.ui.widgets

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.services.MatchCacheService
import com.tanush.bouncer.ui.loadThemeMode
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import io.sentry.Breadcrumb
import io.sentry.Sentry
import io.sentry.SentryLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Picks the match one placed Bouncer widget shows.
 *
 * Launched by the launcher when the widget is added, and again from its Reconfigure action. The
 * choice is stored per widget in [WidgetSelectionStore] and read by [BouncerGlanceWidget]; before
 * that, the choice was written and never read, and the list came from a key nothing wrote.
 *
 * The list is the app's own match cache (live first, then upcoming), and "automatic" keeps the
 * widget on a live match the user follows, or else the first live match.
 */
class WidgetConfigurationActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Set the result to CANCELED in case the user backs out
        setResult(RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            Sentry.addBreadcrumb(Breadcrumb().apply {
                category = "widget"
                message = "Widget configuration: Invalid widget ID"
                level = SentryLevel.WARNING
            })
            finish()
            return
        }

        Sentry.addBreadcrumb(Breadcrumb().apply {
            category = "widget"
            message = "Widget configuration started for widget $appWidgetId"
            level = SentryLevel.INFO
        })

        // targetSdk 36 draws under the system bars whether asked to or not; opting in here is what
        // makes the insets below report them.
        enableEdgeToEdge()
        // The app's own theme choice (light, dark or system). The legacy theme this used was dark
        // whatever the user had picked.
        val themeMode = loadThemeMode(this)
        val initialSelection = WidgetSelectionStore.selectedMatchId(this, appWidgetId)
        setContent {
            BouncerThemeV2(themeMode = themeMode) {
                WidgetConfigurationScreen(
                    initialSelection = initialSelection,
                    loadMatches = this@WidgetConfigurationActivity::loadPickerMatches,
                    onConfirm = this@WidgetConfigurationActivity::confirmSelection,
                )
            }
        }
    }

    private suspend fun loadPickerMatches(): List<CricketMatch> = withContext(Dispatchers.IO) {
        widgetPickerMatches(
            live = MatchCacheService.getMatches(MatchCacheService.LIVE)
                ?: MatchCacheService.getOfflineMatches(MatchCacheService.LIVE),
            upcoming = MatchCacheService.getMatches(MatchCacheService.UPCOMING)
                ?: MatchCacheService.getOfflineMatches(MatchCacheService.UPCOMING),
        )
    }

    /** Store the choice ([match] null is "automatic"), redraw the widget and hand it back. */
    private suspend fun confirmSelection(match: CricketMatch?) {
        if (match != null) {
            WidgetSelectionStore.select(this, appWidgetId, WidgetSnapshotSource.snapshotOf(match))
        } else {
            WidgetSelectionStore.clear(this, intArrayOf(appWidgetId))
        }
        try {
            val glanceId = GlanceAppWidgetManager(this).getGlanceIdBy(appWidgetId)
            BouncerGlanceWidget().update(this, glanceId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // The choice is stored either way and the next refresh draws it, so the widget is
            // still handed back rather than left stuck on the launcher's "can't add" path.
            Sentry.captureException(e)
        }
        // A live pinned match gets the batters and bowler from the full refresh.
        WidgetUpdateWorker.triggerImmediateUpdate(this)

        Sentry.addBreadcrumb(Breadcrumb().apply {
            category = "widget"
            message = "Widget $appWidgetId configured with match: ${match?.id ?: "automatic"}"
            level = SentryLevel.INFO
        })
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        finish()
    }
}

@Composable
private fun WidgetConfigurationScreen(
    initialSelection: String?,
    loadMatches: suspend () -> List<CricketMatch>,
    onConfirm: suspend (CricketMatch?) -> Unit,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val scope = rememberCoroutineScope()
    val matches by produceState<List<CricketMatch>?>(initialValue = null) { value = loadMatches() }
    var selectedId by rememberSaveable { mutableStateOf(initialSelection) }

    Box(
        modifier = Modifier.fillMaxSize().background(colors.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                // The header sat under the status bar and Confirm under the navigation bar.
                .safeDrawingPadding()
                .padding(16.dp),
        ) {
            Text(stringResource(R.string.widget_select_match), style = typography.titleLarge, color = colors.onSurface)
            Text(
                text = stringResource(R.string.widget_choose_which_match_to_display_on),
                style = typography.bodyMedium,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )
            MatchChoices(
                matches = matches,
                selectedId = selectedId,
                onSelect = { selectedId = it },
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { scope.launch { onConfirm(matches?.firstOrNull { it.id == selectedId }) } },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                shape = BouncerThemeV2.shapes.medium,
                // Only once the list has loaded, so what is confirmed is a choice the user could see.
                enabled = matches != null,
            ) {
                Text(stringResource(R.string.widget_confirm_selection), style = typography.titleSmall)
            }
        }
    }
}

@Composable
private fun MatchChoices(
    matches: List<CricketMatch>?,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (matches == null) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = BouncerThemeV2.colors.primary)
        }
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "automatic") {
            ChoiceRow(
                title = stringResource(R.string.widget_use_default),
                subtitle = stringResource(R.string.widget_automatic_subtitle),
                isLive = false,
                selected = selectedId == null || matches.none { it.id == selectedId },
                onSelect = { onSelect(null) },
            )
        }
        if (matches.isEmpty()) {
            item(key = "empty") { NoMatchesAvailable() }
        }
        items(matches, key = { it.id }) { match ->
            ChoiceRow(
                title = pickerTitle(match),
                subtitle = match.currentStatus.ifBlank { match.status },
                isLive = match.isLive,
                selected = match.id == selectedId,
                onSelect = { onSelect(match.id) },
            )
        }
    }
}

/** "IND 245/6 v AUS 198" — the sides, with a score where there is one. */
internal fun pickerTitle(match: CricketMatch): String =
    match.teams.take(2).joinToString(" v ") { team ->
        val name = team.acronym.ifBlank { team.name }
        if (team.score.isBlank()) name else "$name ${team.score}"
    }

@Composable
private fun ChoiceRow(title: String, subtitle: String, isLive: Boolean, selected: Boolean, onSelect: () -> Unit) {
    val colors = BouncerThemeV2.colors
    val shape = BouncerThemeV2.shapes.medium
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(colors.surface, shape)
            .border(1.dp, if (selected) colors.primary else colors.border, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLive) {
            Text(
                text = stringResource(R.string.tab_live),
                style = BouncerThemeV2.typography.labelSmall,
                color = colors.live,
                modifier = Modifier
                    .border(1.dp, colors.live, BouncerThemeV2.shapes.extraSmall)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = BouncerThemeV2.typography.titleSmall, color = colors.onSurface)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = BouncerThemeV2.typography.bodySmall, color = colors.textSecondary)
            }
        }
        if (selected) {
            Spacer(Modifier.width(12.dp))
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                // The row's selected state is already announced; the tick is decoration.
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun NoMatchesAvailable() {
    val colors = BouncerThemeV2.colors
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.widget_no_matches_available),
            style = BouncerThemeV2.typography.titleMedium,
            color = colors.onSurface,
        )
        Text(
            text = stringResource(R.string.widget_check_back_when_matches_are_scheduled),
            style = BouncerThemeV2.typography.bodyMedium,
            color = colors.textSecondary,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
