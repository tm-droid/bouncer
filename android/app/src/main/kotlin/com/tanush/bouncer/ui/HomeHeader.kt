package com.tanush.bouncer.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tanush.bouncer.R
import com.tanush.bouncer.managers.NotificationInboxManager
import com.tanush.bouncer.services.MatchCacheService
import com.tanush.bouncer.ui.components.v2.BouncerTopBarV2
import com.tanush.bouncer.ui.components.v2.TextTabBarV2
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.viewmodels.STATUS_ALL

/** Home's tabs, each with the ViewModel status whose list it shows: "For you" picks from all three. */
internal enum class HomeTab(val status: String, @param:StringRes val label: Int) {
    ForYou(STATUS_ALL, R.string.home_tab_for_you),
    Live(MatchCacheService.LIVE, R.string.tab_live),
    Upcoming(MatchCacheService.UPCOMING, R.string.home_status_upcoming),
    Results(MatchCacheService.RECENT, R.string.home_status_recent),
}

/** The app's name with search and the menu, over the tabs. */
@Composable
internal fun HomeHeader(
    tab: HomeTab,
    onTabSelected: (HomeTab) -> Unit,
    filters: HomeFilters,
    onFiltersChanged: (HomeFilters) -> Unit,
    onNotificationsClick: () -> Unit,
    onSearchClick: () -> Unit,
) {
    Column {
        BouncerTopBarV2(
            title = stringResource(R.string.home_title),
            showDivider = false,
            wordmark = true,
            actions = {
                IconButton(onClick = onSearchClick) {
                    Icon(
                        Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = BouncerThemeV2.colors.onSurface,
                    )
                }
                HomeMenu(filters, onFiltersChanged, onNotificationsClick)
            },
        )
        TextTabBarV2(
            tabs = HomeTab.entries.map { stringResource(it.label) },
            selectedIndex = tab.ordinal,
            onSelect = { onTabSelected(HomeTab.entries[it]) },
        )
    }
}

/** Alerts and the filters, behind one icon with a gold dot while an alert is unread. */
@Composable
private fun HomeMenu(filters: HomeFilters, onFiltersChanged: (HomeFilters) -> Unit, onNotificationsClick: () -> Unit) {
    val colors = BouncerThemeV2.colors
    val unread by NotificationInboxManager.unreadCount.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Box {
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = if (unread > 0) {
                        pluralStringResource(R.plurals.home_menu_unread, unread, unread)
                    } else {
                        stringResource(R.string.home_menu)
                    },
                    tint = colors.textSecondary,
                )
                if (unread > 0) UnreadDot(Modifier.align(Alignment.TopEnd))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = colors.surface) {
            DropdownMenuItem(
                text = {
                    Text(
                        if (unread > 0) stringResource(R.string.home_menu_alerts_new, unread) else stringResource(R.string.alerts_title),
                        color = colors.onSurface,
                    )
                },
                onClick = {
                    expanded = false
                    onNotificationsClick()
                },
            )
            HorizontalDivider(color = colors.divider)
            HomeFilterItems(filters) {
                expanded = false
                onFiltersChanged(it)
            }
        }
    }
}

@Composable
private fun UnreadDot(modifier: Modifier) {
    Box(modifier.size(7.dp).background(BouncerThemeV2.colors.gold, CircleShape))
}
