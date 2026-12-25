package com.tanush.bouncer.ui.screens.news

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tanush.bouncer.R
import com.tanush.bouncer.models.NewsArticleData
import com.tanush.bouncer.ui.components.v2.BouncerCard
import com.tanush.bouncer.ui.components.v2.BouncerTopBarV2
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.DelayedSkeleton
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.NewsImage
import com.tanush.bouncer.ui.components.v2.NewsRowSkeleton
import com.tanush.bouncer.ui.components.v2.NewsRowV2
import com.tanush.bouncer.ui.components.v2.PullRefreshWrapperV2
import com.tanush.bouncer.ui.components.v2.ShimmerBox
import com.tanush.bouncer.ui.components.v2.cardItems
import com.tanush.bouncer.ui.components.v2.cardPart
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.viewmodels.NewsViewModel
import com.tanush.bouncer.viewmodels.StaleHeadlines

/**
 * The News tab: the lead story as a card of its own, then every other story as a row of one card.
 */
@Composable
fun NewsScreenV2(
    viewModel: NewsViewModel,
    onArticleClick: (NewsArticleData) -> Unit,
    onSearchClick: (() -> Unit)? = null,
) {
    val articles by viewModel.articles.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val staleHeadlines by viewModel.staleHeadlines.collectAsStateWithLifecycle()

    val colors = BouncerThemeV2.colors

    // Refresh failed while headlines are on screen: keep the stale list, say so.
    val snackbarHostState = remember { SnackbarHostState() }
    val refreshFailed = stringResource(R.string.news_refresh_failed)
    LaunchedEffect(error) {
        if (error != null && articles.isNotEmpty()) {
            snackbarHostState.showSnackbar(refreshFailed)
        }
    }

    Scaffold(
        topBar = { NewsTopBar(onSearchClick) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = colors.background,
    ) { innerPadding ->
        PullRefreshWrapperV2(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refreshNews() },
            modifier = Modifier.padding(innerPadding),
        ) {
            val emptySubtitle = stringResource(R.string.news_pull_down_to_refresh_and_try)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = CARD_GAP, bottom = BOTTOM_BAR_CLEARANCE),
            ) {
                newsItems(
                    state = NewsListState(articles, isLoading, error, staleHeadlines),
                    emptySubtitle = emptySubtitle,
                    onArticleClick = onArticleClick,
                    onRetry = { viewModel.refreshNews() },
                )
            }
        }
    }
}

@Composable
private fun NewsTopBar(onSearchClick: (() -> Unit)?) {
    BouncerTopBarV2(
        title = stringResource(R.string.news_news),
        actions = {
            if (onSearchClick != null) {
                IconButton(onClick = onSearchClick) {
                    Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.cd_search))
                }
            }
        },
    )
}

/** Everything the news list renders from, as one value. */
private class NewsListState(
    val articles: List<NewsArticleData>,
    val isLoading: Boolean,
    val error: String?,
    val staleHeadlines: StaleHeadlines?,
)

private fun LazyListScope.newsItems(
    state: NewsListState,
    emptySubtitle: String,
    onArticleClick: (NewsArticleData) -> Unit,
    onRetry: () -> Unit,
) {
    val articles = state.articles

    // Loading
    if (state.isLoading && articles.isEmpty()) {
        // News-shaped and still. These were match-row skeletons, so first paint jumped.
        item(key = "skeleton") {
            DelayedSkeleton(isLoading = true) { NewsSkeleton() }
        }
        return
    }

    // Empty or error state.
    //
    // The message comes straight from the ViewModel, which builds it from the HTTP status. This
    // used to re-derive it by substring-matching the message for "403" and "429" — codes the
    // repository had already collapsed into one fixed string, so every failure rendered as
    // "Something went wrong". Retry is offered in BOTH branches: an empty tab with no way out was
    // this bug's most visible symptom.
    if (articles.isEmpty()) {
        emptyNewsItem(state.error != null, emptySubtitle, onRetry)
        return
    }

    // Headlines are the server's cache because the live source was unreachable. Say how old they
    // are — presenting them as current is the failure this replaces.
    state.staleHeadlines?.let { stale ->
        item(key = "stale_banner") { StaleHeadlinesBanner(ageMs = stale.ageMs) }
    }

    articleItems(articles, onArticleClick)
}

private fun LazyListScope.emptyNewsItem(hasError: Boolean, emptySubtitle: String, onRetry: () -> Unit) {
    item(key = "empty") {
        EmptyStateV2(
            title = stringResource(if (hasError) R.string.state_news_title else R.string.news_none_yet),
            subtitle = if (hasError) stringResource(R.string.state_news_cause) else emptySubtitle,
            icon = if (hasError) Icons.Outlined.CloudOff else Icons.Outlined.Newspaper,
            onRetry = onRetry,
        )
    }
}

private fun LazyListScope.articleItems(articles: List<NewsArticleData>, onArticleClick: (NewsArticleData) -> Unit) {
    val lead = articles.first()
    item(key = "lead_${lead.id}") { LeadStory(article = lead, onClick = { onArticleClick(lead) }) }
    cardItems(articles.drop(1), key = { _, article -> "article_${article.id}" }, titleKey = "article") { _, article ->
        NewsRowV2(
            headline = article.headline,
            age = newsAgeText(article),
            imageUrl = article.imageUrlAt(THUMBNAIL_W_PX, THUMBNAIL_H_PX),
            onClick = { onArticleClick(article) },
        )
    }
}

/**
 * States plainly that the headlines below are the server's cache, and how old it is.
 *
 * [ageMs] is null when the server served a cache it could not date. That case still gets a banner —
 * "stale, age unknown" is honest; silently rendering it as current is what left five-day-old
 * headlines looking live.
 */
@Composable
private fun StaleHeadlinesBanner(ageMs: Long?) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    val age = ageMs?.let(::newsAgeOf)?.takeIf { it.unit != NewsAgeUnit.Now }
    BouncerCard(modifier = Modifier.fillMaxWidth().padding(start = CARD_GAP, end = CARD_GAP, bottom = CARD_GAP)) {
        Column(modifier = Modifier.padding(horizontal = CARD_INSET, vertical = 12.dp)) {
            Text(
                text = age?.let { stringResource(R.string.news_saved_from, newsAgeText(it)) } ?: stringResource(R.string.news_saved),
                style = typography.titleSmall,
                color = colors.onSurface,
            )
            Text(
                text = stringResource(R.string.news_the_live_news_source_is_unavailable),
                style = typography.bodySmall,
                color = colors.textSecondary,
            )
        }
    }
}

/** The first story: its photograph to the card's own edges, then the headline and when it was written. */
@Composable
private fun LeadStory(article: NewsArticleData, onClick: () -> Unit) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    Column(
        modifier = Modifier
            .cardPart(first = true, last = true)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        if (article.imageUrl != null) {
            NewsImage(
                url = article.imageUrlAt(HERO_PX_WIDTH, HERO_PX_HEIGHT),
                modifier = Modifier.fillMaxWidth().aspectRatio(HERO_ASPECT),
                shape = RectangleShape,
            )
        }
        Column(modifier = Modifier.padding(start = CARD_INSET, end = CARD_INSET, top = 14.dp, bottom = 16.dp)) {
            Text(
                text = article.headline,
                style = typography.headlineMedium,
                color = colors.onSurface,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            val age = newsAgeText(article)
            if (age.isNotBlank()) {
                Text(age, style = typography.labelMedium, color = colors.textSecondary, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

/** The lead story and the rows under it, before either has arrived. */
@Composable
private fun NewsSkeleton() {
    Column(Modifier.padding(horizontal = CARD_GAP), verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
        BouncerCard {
            NewsImage(url = null, modifier = Modifier.fillMaxWidth().aspectRatio(HERO_ASPECT), shape = RectangleShape)
            Column(Modifier.padding(CARD_INSET), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 20.dp)
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.6f), height = 20.dp)
            }
        }
        BouncerCard { repeat(SKELETON_ROWS) { NewsRowSkeleton() } }
    }
}

// An 88dp thumbnail at 4x density. The stored URL asks for 2048x1152.
private const val THUMBNAIL_W_PX = 352
private const val THUMBNAIL_H_PX = 288
internal const val HERO_PX_WIDTH = 1080
internal const val HERO_PX_HEIGHT = 608
internal const val HERO_ASPECT = 16f / 9f
private const val SKELETON_ROWS = 5
private val BOTTOM_BAR_CLEARANCE = 80.dp
