package com.tanush.bouncer.ui.screens.matchdetail.v2

import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import io.sentry.ScopeCallback
import io.sentry.Sentry
import io.sentry.protocol.Feedback
import io.sentry.protocol.SentryId

/**
 * The match whose commentary lines can be reported. Null where nothing can be reported (a
 * Cricsheet or archive feed, which no model wrote); the line menu then has no Report item.
 */
internal val LocalCommentaryReportMatchId = staticCompositionLocalOf<String?> { null }

/**
 * "Report this line": a Sentry user-feedback event carrying the match id and the line's text.
 *
 * No name and no contact address go with it, and no new backend: it is the same Sentry project
 * the app already reports to. With diagnostics off Sentry is never started and every call is a
 * no-op that returns the empty id, so [report] says false and the reader is told it did not go.
 */
internal object CommentaryLineReporter {
    const val FEEDBACK_KIND = "commentary_line"
    private const val MAX_LINE_CHARS = 2000

    /** The feedback message: which match, and the line exactly as the reader saw it. */
    fun message(matchId: String, line: String): String =
        "Reported commentary line, match $matchId: ${line.trim().take(MAX_LINE_CHARS)}"

    /** True only when Sentry took the report. */
    fun report(matchId: String, line: String): Boolean {
        if (!Sentry.isEnabled()) return false
        val id = Sentry.feedback().capture(
            Feedback(message(matchId, line)),
            null,
            ScopeCallback { scope ->
                scope.setTag("feedback_kind", FEEDBACK_KIND)
                scope.setTag("match_id", matchId)
            },
        )
        return id != SentryId.EMPTY_ID
    }
}

/** The menu item under a long-pressed line. Absent where [LocalCommentaryReportMatchId] is null. */
@Composable
internal fun ReportLineMenuItem(line: String, onDismiss: () -> Unit) {
    val matchId = LocalCommentaryReportMatchId.current ?: return
    val context = LocalContext.current
    DropdownMenuItem(
        text = { Text(stringResource(R.string.commentary_action_report)) },
        onClick = {
            val sent = CommentaryLineReporter.report(matchId, line)
            val confirmation = if (sent) R.string.commentary_report_sent else R.string.commentary_report_not_sent
            Toast.makeText(context, confirmation, Toast.LENGTH_SHORT).show()
            onDismiss()
        },
    )
}

/**
 * The disclosure over the table's commentary. The device does not read which rows a model wrote
 * (the `ai_generated` column is not fetched), and since 2026-09-27 almost every new delivery line
 * is model-written, so the section is labelled rather than each line.
 */
@Composable
internal fun CommentaryAiNote(modifier: Modifier = Modifier) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val spacing = BouncerThemeV2.spacing
    val shape = BouncerThemeV2.shapes.extraSmall
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .border(1.dp, colors.border, shape)
                .padding(horizontal = spacing.xs),
        ) {
            Text(
                text = stringResource(R.string.commentary_ai_badge),
                style = typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colors.textSecondary,
            )
        }
        Spacer(Modifier.width(spacing.sm))
        Text(
            text = stringResource(R.string.commentary_ai_disclosure),
            style = typography.labelMedium,
            color = colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}
