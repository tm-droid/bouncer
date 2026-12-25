package com.tanush.bouncer.ui.screens.matchdetail.v2

import android.content.Intent
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import com.tanush.bouncer.R

@Composable
internal fun CommentaryLineMenu(expanded: Boolean, shareText: String, onDismiss: () -> Unit) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.commentary_action_copy)) },
            onClick = {
                clipboardManager.setText(AnnotatedString(shareText))
                onDismiss()
            },
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.commentary_action_share)) },
            onClick = {
                context.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        },
                        null,
                    )
                )
                onDismiss()
            },
        )
    }
}
