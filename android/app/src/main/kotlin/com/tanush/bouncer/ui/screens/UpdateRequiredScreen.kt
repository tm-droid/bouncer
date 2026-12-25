package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.ui.components.v2.AppMark
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

/**
 * Shown instead of the whole app when this build has been retired (`AppUpdateGate`). It has one
 * action, because there is nothing else this build can still do correctly.
 */
@Composable
fun UpdateRequiredScreen(onUpdate: () -> Unit, modifier: Modifier = Modifier) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    Box(
        modifier = modifier.fillMaxSize().background(colors.background).systemBarsPadding().padding(CARD_GAP),
        contentAlignment = Alignment.Center,
    ) {
        BouncerCard(Modifier.fillMaxWidth()) {
            Column(
                // Scrolls, because at the largest font on a small phone the button would be off the screen.
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = CARD_INSET, end = CARD_INSET, top = 28.dp, bottom = CARD_INSET),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AppMark(size = 72.dp)
                Text(
                    text = stringResource(R.string.update_required_title),
                    style = typography.headlineMedium,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 20.dp).semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.update_required_body),
                    style = typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp, bottom = 24.dp),
                )
                // The only thing to do on this screen, so a full-width filled button rather than a link.
                Button(
                    onClick = onUpdate,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = BouncerThemeV2.shapes.medium,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                ) {
                    Text(text = stringResource(R.string.update_required_action), style = typography.labelLarge)
                }
            }
        }
    }
}
