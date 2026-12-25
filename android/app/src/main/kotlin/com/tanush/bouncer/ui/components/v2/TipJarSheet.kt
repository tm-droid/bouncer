package com.tanush.bouncer.ui.components.v2

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tanush.bouncer.R
import com.tanush.bouncer.data.billing.TipJar
import com.tanush.bouncer.data.billing.TipJarState
import com.tanush.bouncer.data.billing.TipTier
import com.tanush.bouncer.data.billing.TipUnavailableReason
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.viewmodels.TipJarViewModel

/**
 * "Support Bouncer": an optional tip, opened from the More tab. The Play connection lives only
 * while the sheet is shown. Prices are Play's own strings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TipJarSheet(onDismiss: () -> Unit, viewModel: TipJarViewModel = viewModel()) {
    val colors = BouncerThemeV2.colors
    val tipJar = viewModel.tipJar
    val state by tipJar.state.collectAsStateWithLifecycle()
    DisposableEffect(tipJar) {
        tipJar.open()
        onDispose { tipJar.close() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        contentColor = colors.onSurface,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            CardTitle(stringResource(R.string.tip_jar_row_title))
            TipJarBody(state, tipJar)
        }
    }
}

@Composable
private fun TipJarBody(state: TipJarState, tipJar: TipJar) {
    when (state) {
        TipJarState.Loading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is TipJarState.Unavailable -> {
            Note(unavailableText(state.reason))
            if (state.reason == TipUnavailableReason.NOT_CONNECTED) SheetAction(stringResource(R.string.tip_jar_retry), tipJar::reload)
        }
        is TipJarState.Ready -> {
            Note(stringResource(R.string.tip_jar_intro))
            if (state.pending) Note(stringResource(R.string.tip_jar_pending))
            TierRows(state.tiers, enabled = true, tipJar)
        }
        is TipJarState.Purchasing -> {
            Note(stringResource(R.string.tip_jar_intro))
            TierRows(state.tiers, enabled = false, tipJar)
        }
        is TipJarState.Thanks -> {
            Note(stringResource(R.string.tip_jar_thanks))
            SheetAction(stringResource(R.string.tip_jar_again), tipJar::tipAgain)
        }
        is TipJarState.Error -> {
            Note(stringResource(R.string.tip_jar_error))
            SheetAction(stringResource(R.string.tip_jar_retry), tipJar::reload)
        }
    }
}

@Composable
private fun unavailableText(reason: TipUnavailableReason) = stringResource(
    when (reason) {
        TipUnavailableReason.NOT_SUPPORTED -> R.string.tip_jar_not_supported
        TipUnavailableReason.NO_PRODUCTS -> R.string.tip_jar_no_products
        TipUnavailableReason.NOT_CONNECTED -> R.string.tip_jar_not_connected
    },
)

@Composable
private fun Note(text: String) {
    Text(
        text = text,
        style = BouncerThemeV2.typography.bodySmall,
        color = BouncerThemeV2.colors.textSecondary,
        modifier = Modifier.padding(start = CARD_INSET, end = CARD_INSET, bottom = 8.dp),
    )
}

@Composable
private fun SheetAction(text: String, onClick: () -> Unit) {
    // Its own padding brings the word in line with the note above.
    TextButton(onClick = onClick, modifier = Modifier.padding(horizontal = CARD_INSET - 12.dp).heightIn(min = 48.dp)) {
        Text(text, style = BouncerThemeV2.typography.labelLarge, color = BouncerThemeV2.colors.primaryText)
    }
}

/** A row a tip, its price where a settings row has its value. Not [enabled] while Play is taking one. */
@Composable
private fun TierRows(tiers: List<TipTier>, enabled: Boolean, tipJar: TipJar) {
    val activity = LocalContext.current.findActivity()
    tiers.forEachIndexed { index, tier ->
        SettingsItemV2(
            title = stringResource(tierLabel(tier.productId)),
            trailing = SettingsTrailing.Action(tier.price),
            enabled = enabled && activity != null,
            showDivider = index < tiers.lastIndex,
            onClick = { activity?.let { tipJar.tip(it, tier.productId) } },
        )
    }
}

private fun tierLabel(productId: String) = when (productId) {
    "tip_small" -> R.string.tip_jar_small
    "tip_medium" -> R.string.tip_jar_medium
    else -> R.string.tip_jar_large
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
