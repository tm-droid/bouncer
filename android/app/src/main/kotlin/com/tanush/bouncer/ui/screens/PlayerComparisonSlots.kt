package com.tanush.bouncer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tanush.bouncer.R
import com.tanush.bouncer.models.PlayerProfile
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.PersonAvatar
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.viewmodels.ComparisonSlot

/** The two players on the black header, each over the column its figures take below. Tap one to change it. */
@Composable
internal fun ComparisonSlots(
    slots: List<ComparisonSlot>,
    /** 1 or 2 for the one being searched for. */
    active: Int,
    onTap: (Int) -> Unit,
    onClear: (Int) -> Unit,
    onRetry: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(start = CARD_GAP, end = CARD_GAP, bottom = 18.dp), verticalAlignment = Alignment.Top) {
        slots.forEachIndexed { index, slot ->
            val number = index + 1
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(BouncerThemeV2.shapes.medium)
                    .clickable(role = Role.Button) { onTap(number) }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (slot) {
                    is ComparisonSlot.Loading -> {
                        PersonAvatar(name = slot.stub.name, imageUrl = slot.stub.imageUrl, size = PHOTO)
                        SlotName(slot.stub.name, quiet = true)
                        SlotDetail(stringResource(R.string.people_compare_loading))
                    }
                    is ComparisonSlot.Loaded -> LoadedSlot(slot.profile) { onClear(number) }
                    is ComparisonSlot.Failed -> FailedSlot(slot.stub) { onRetry(number) }
                    ComparisonSlot.Empty -> EmptySlot(number, isActive = active == number)
                }
            }
        }
    }
}

@Composable
private fun LoadedSlot(player: PlayerProfile, onClear: () -> Unit) {
    Box {
        PersonAvatar(name = player.name, imageUrl = player.imageUrl, size = PHOTO, id = player.id.ifBlank { null })
        // 48dp touch target overflowing the 24dp layout slot.
        IconButton(
            onClick = onClear,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 22.dp, y = (-4).dp).size(24.dp).requiredSize(48.dp),
        ) {
            Icon(
                Icons.Default.Close,
                contentDescription = stringResource(R.string.compare_clear_player, player.name),
                modifier = Modifier.size(18.dp),
                tint = BouncerThemeV2.colors.textSecondary,
            )
        }
    }
    SlotName(player.name)
    if (player.country.isNotBlank()) SlotDetail(player.country)
}

/** The lookup failed: say so and offer a retry. It used to show the name over "Tap to search". */
@Composable
private fun FailedSlot(player: PlayerProfile, onRetry: () -> Unit) {
    PersonAvatar(name = player.name, imageUrl = player.imageUrl, size = PHOTO, id = player.id.ifBlank { null })
    SlotName(player.name)
    SlotDetail(stringResource(R.string.compare_stats_unavailable))
    TextButton(onClick = onRetry) {
        Text(
            stringResource(R.string.action_retry),
            style = BouncerThemeV2.typography.labelLarge,
            color = BouncerThemeV2.colors.primaryText,
        )
    }
}

@Composable
private fun EmptySlot(number: Int, isActive: Boolean) {
    val colors = BouncerThemeV2.colors
    Box(Modifier.size(PHOTO).background(colors.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
        Icon(Icons.Default.Add, contentDescription = null, tint = if (isActive) colors.gold else colors.onSurface)
    }
    SlotName(
        stringResource(if (number == 1) R.string.people_compare_first else R.string.people_compare_second),
        quiet = !isActive,
    )
}

@Composable
private fun SlotName(text: String, quiet: Boolean = false) {
    val colors = BouncerThemeV2.colors
    Text(
        text = text,
        style = BouncerThemeV2.typography.titleSmall,
        fontWeight = if (quiet) FontWeight.Normal else FontWeight.ExtraBold,
        color = if (quiet) colors.textSecondary else colors.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun SlotDetail(text: String) {
    Text(
        text = text,
        style = BouncerThemeV2.typography.bodySmall,
        color = BouncerThemeV2.colors.textSecondary,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

private val PHOTO = 72.dp
