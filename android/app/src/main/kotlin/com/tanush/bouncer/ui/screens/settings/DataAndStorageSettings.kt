package com.tanush.bouncer.ui.screens.settings

import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.tanush.bouncer.Diagnostics
import com.tanush.bouncer.R
import com.tanush.bouncer.data.MatchesResponseCache
import com.tanush.bouncer.services.MatchCacheService
import com.tanush.bouncer.ui.components.v2.SettingsItemV2
import com.tanush.bouncer.ui.components.v2.SettingsTrailing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the app fetches, keeps and sends, and starting over: rarely needed, so behind one row. */
@Composable
internal fun DataAndStorageItem(onRedoSetup: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val title = stringResource(R.string.more_data_and_storage)
    SettingsItemV2(title = title, trailing = SettingsTrailing.Navigation, onClick = { open = true })
    if (!open) return
    SettingsSheet(title, onDismiss = { open = false }) {
        RefreshIntervalItem()
        DiagnosticsItem()
        ClearCacheItem()
        RedoSetupItem(onRedo = {
            open = false
            onRedoSetup()
        })
    }
}

@Composable
private fun RedoSetupItem(onRedo: () -> Unit) {
    var confirming by remember { mutableStateOf(false) }
    SettingsItemV2(
        title = stringResource(R.string.settings_redo_setup),
        subtitle = stringResource(R.string.settings_re_run_the_onboarding_flow_to),
        trailing = SettingsTrailing.Navigation,
        showDivider = false,
        onClick = { confirming = true },
    )
    if (!confirming) return
    AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text(stringResource(R.string.settings_redo_setup)) },
        text = { Text(stringResource(R.string.settings_redo_setup_confirm)) },
        confirmButton = {
            TextButton(onClick = {
                confirming = false
                onRedo()
            }) { Text(stringResource(R.string.settings_redo_setup_action)) }
        },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun DiagnosticsItem() {
    val context = LocalContext.current
    var share by remember { mutableStateOf(Diagnostics.isEnabled(context)) }
    SettingsItemV2(
        title = stringResource(R.string.settings_share_diagnostics),
        subtitle = stringResource(R.string.settings_share_diagnostics_detail),
        trailing = SettingsTrailing.Toggle(share),
        // What setEnabled reports, not what was asked for: a choice that could not be saved as
        // "on" stays off, and the switch must say so.
        onClick = { share = Diagnostics.setEnabled(context, !share) },
    )
}

@Composable
private fun ClearCacheItem() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirming by remember { mutableStateOf(false) }
    SettingsItemV2(
        title = stringResource(R.string.settings_clear_app_cache),
        subtitle = stringResource(R.string.settings_remove_cached_match_data),
        trailing = SettingsTrailing.Navigation,
        onClick = { confirming = true },
    )
    if (!confirming) return
    AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text(stringResource(R.string.settings_clear_cache)) },
        text = { Text(stringResource(R.string.settings_this_will_remove_all_cached_match)) },
        confirmButton = {
            TextButton(
                onClick = {
                    confirming = false
                    scope.launch {
                        withContext(Dispatchers.IO) { context.cacheDir.deleteRecursively() }
                        MatchCacheService.clearCache()
                        // The raw match-list response cache too, or stale fixtures stay for its TTL.
                        MatchesResponseCache.shared.clear()
                        Toast.makeText(context, R.string.settings_cache_cleared, Toast.LENGTH_SHORT).show()
                    }
                },
            ) { Text(stringResource(R.string.settings_clear)) }
        },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.common_cancel)) } },
    )
}
