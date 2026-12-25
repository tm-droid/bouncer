package com.tanush.bouncer.ui.components.v2

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.screens.dayLabel
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

/**
 * One line for content plus a failure, on the page above the first card: "You're offline. Showing scores
 * saved at 4:12 pm." and Retry. No fill and no colour: the failure is stated in words, and red and gold keep
 * their jobs.
 */
@Composable
fun StaleDataBanner(
    kind: FailureKind,
    savedAtMs: Long?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val offline = kind == FailureKind.Offline
    val title = stringResource(if (offline) R.string.state_offline_saved_title else R.string.state_server_title)
    val cause = when {
        offline && savedAtMs != null ->
            stringResource(R.string.state_offline_saved_cause, savedAtLabel(context, savedAtMs))
        offline -> stringResource(R.string.state_offline_cause)
        else -> stringResource(R.string.state_server_cause)
    }
    NoticeBanner(stringResource(R.string.state_notice, title, cause), onRetry, modifier)
}

/** [StaleDataBanner]'s line with its own words, for a page that is not scores. */
@Composable
fun NoticeBanner(text: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(start = CARD_GAP + CARD_INSET, end = CARD_GAP),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BouncerThemeV2.spacing.sm),
    ) {
        Text(text, modifier = Modifier.weight(1f), style = typography.bodySmall, color = colors.onBackground)
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.action_retry), style = typography.labelLarge, color = colors.primaryText)
        }
    }
}

/**
 * The first row of a list, for a banner or line that comes and goes. Always there, a hairline high when
 * [content] draws nothing: a list keeps its first visible row in place, so one added above it when a
 * refresh failed was off the top of the screen and never seen.
 */
fun LazyListScope.noticeItem(content: @Composable () -> Unit) {
    item(key = "notice", contentType = "notice") {
        Box(Modifier.fillMaxWidth().heightIn(min = 1.dp)) { content() }
    }
}

/**
 * "Saved at 4:12 pm. Updating…" above a list from an earlier visit while the new one loads. One quiet
 * line with no action: nothing has failed, and it goes when the fetched list arrives.
 */
@Composable
fun SavedListLine(savedAtMs: Long, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.state_saved_updating, savedAtLabel(LocalContext.current, savedAtMs)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = CARD_GAP + CARD_INSET, vertical = BouncerThemeV2.spacing.sm),
        style = BouncerThemeV2.typography.bodySmall,
        color = BouncerThemeV2.colors.textSecondary,
    )
}

/** "at 4:12 pm", "yesterday at 9:40 pm" or "on Sat 18 Oct at 9:40 pm": the time alone only means today. */
private fun savedAtLabel(context: Context, savedAtMs: Long): String {
    val time = DateFormat.getTimeFormat(context).format(Date(savedAtMs))
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochMilli(savedAtMs).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when (day) {
        today -> context.getString(R.string.state_saved_today, time)
        today.minusDays(1) -> context.getString(R.string.state_saved_yesterday, time)
        else -> context.getString(R.string.state_saved_on, dayLabel(day, today), time)
    }
}
