package com.tanush.bouncer.ui.screens.news

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tanush.bouncer.R
import com.tanush.bouncer.models.NewsArticleData
import com.tanush.bouncer.ui.components.v2.BouncerTopBarV2
import com.tanush.bouncer.ui.components.v2.CARD_GAP
import com.tanush.bouncer.ui.components.v2.CARD_INSET
import com.tanush.bouncer.ui.components.v2.DelayedSkeleton
import com.tanush.bouncer.ui.components.v2.EmptyStateV2
import com.tanush.bouncer.ui.components.v2.NewsImage
import com.tanush.bouncer.ui.components.v2.ShimmerBox
import com.tanush.bouncer.ui.components.v2.cardPart
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import com.tanush.bouncer.utils.openLink
import com.tanush.bouncer.utils.shareText
import com.tanush.bouncer.viewmodels.NewsViewModel

/**
 * One article, as one card: its photograph and credit, the headline, what kind of story it is and who
 * published it when, then the text in one reading style. The bar names the series or match it is about.
 */
@Composable
fun NewsDetailScreenV2(
    viewModel: NewsViewModel,
    onBack: () -> Unit,
) {
    val article by viewModel.selectedArticle.collectAsStateWithLifecycle()
    val articleBody by viewModel.articleBody.collectAsStateWithLifecycle()
    val isLoadingArticle by viewModel.isLoadingArticle.collectAsStateWithLifecycle()
    val articleBodyError by viewModel.articleBodyError.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            BouncerTopBarV2(
                title = article?.context?.takeIf { it.isNotBlank() } ?: stringResource(R.string.news_news),
                showBack = true,
                onBack = {
                    viewModel.clearSelectedArticle()
                    onBack()
                },
                actions = { article?.let { ArticleActions(it) } },
            )
        },
        containerColor = BouncerThemeV2.colors.background,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(top = CARD_GAP, bottom = 32.dp),
        ) {
            val shown = article
            if (shown == null) {
                item(key = "no_article") {
                    EmptyStateV2(
                        icon = Icons.Outlined.Newspaper,
                        title = stringResource(R.string.news_article_unavailable),
                        subtitle = stringResource(R.string.news_this_story_may_have_expired_head),
                    )
                }
                return@LazyColumn
            }
            articleHeader(shown)
            articleBody(
                body = ArticleBodyState(articleBody, isLoadingArticle, articleBodyError),
                onRetry = viewModel::retryArticleBody,
            )
            item(key = "end") { Spacer(Modifier.cardPart(first = false, last = true).height(CARD_FOOT)) }
        }
    }
}

/** Share the story, or open it where it was published. The link existed and nothing offered it. */
@Composable
private fun ArticleActions(article: NewsArticleData) {
    val context = LocalContext.current
    IconButton(onClick = { context.shareArticle(article) }) {
        Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.news_share))
    }
    IconButton(onClick = { context.openLink(article.articleUrl) }) {
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = stringResource(R.string.news_open_original))
    }
}

private fun Context.shareArticle(article: NewsArticleData) =
    shareText("${article.headline}\n${article.articleUrl}", subject = article.headline)

private fun LazyListScope.articleHeader(article: NewsArticleData) {
    val hasPhoto = article.imageUrl != null
    if (hasPhoto) {
        item(key = "hero_image") { ArticlePhoto(article, Modifier.cardPart(first = true, last = false)) }
    }
    item(key = "headline") { ArticleHeadline(article, Modifier.cardPart(first = !hasPhoto, last = false)) }
    if (article.intro.isNotBlank()) {
        item(key = "intro") { Paragraph(article.intro, FontWeight.Bold) }
    }
}

@Composable
private fun ArticlePhoto(article: NewsArticleData, modifier: Modifier) {
    Column(modifier) {
        NewsImage(
            url = article.imageUrlAt(HERO_PX_WIDTH, HERO_PX_HEIGHT),
            modifier = Modifier.fillMaxWidth().aspectRatio(HERO_ASPECT),
            shape = RectangleShape,
        )
        val credit = listOfNotNull(article.imageCaption, article.imageCredit).filter { it.isNotBlank() }.joinToString(", ")
        if (credit.isNotEmpty()) {
            Text(
                text = credit,
                style = BouncerThemeV2.typography.labelMedium,
                color = BouncerThemeV2.colors.textSecondary,
                modifier = Modifier.padding(start = CARD_INSET, end = CARD_INSET, top = 8.dp),
            )
        }
    }
}

@Composable
private fun ArticleHeadline(article: NewsArticleData, modifier: Modifier) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    Column(modifier.padding(start = CARD_INSET, end = CARD_INSET, top = 14.dp, bottom = 8.dp)) {
        Text(
            text = article.headline,
            style = typography.headlineMedium,
            color = colors.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        // distinct: a story with no time gives its source as its age.
        val about = listOf(article.storyType, article.source, newsAgeText(article)).filter { it.isNotBlank() }.distinct()
        if (about.isNotEmpty()) {
            Text(
                text = about.joinToString(", "),
                style = typography.bodySmall,
                color = colors.textSecondary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** The text of the story, in whichever state it is in. */
private class ArticleBodyState(val paragraphs: List<String>, val isLoading: Boolean, val error: String?)

private fun LazyListScope.articleBody(body: ArticleBodyState, onRetry: () -> Unit) {
    if (body.isLoading) {
        item(key = "body_shimmer") {
            DelayedSkeleton(isLoading = true) {
                Column(Modifier.cardPart(first = false, last = false).padding(horizontal = CARD_INSET)) {
                    repeat(BODY_SKELETON_LINES) {
                        ShimmerBox(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            height = 16.dp,
                        )
                    }
                }
            }
        }
    }

    // Body failed to load — honest error with retry, not fake body text
    if (body.error != null && !body.isLoading && body.paragraphs.isEmpty()) {
        item(key = "body_error") {
            EmptyStateV2(
                icon = Icons.Outlined.Newspaper,
                title = stringResource(R.string.news_couldn_t_load_the_full_story),
                subtitle = body.error,
                onRetry = onRetry,
                modifier = Modifier.cardPart(first = false, last = false),
            )
        }
    }

    // Keyed on position. Keyed on the text, an article that repeats a paragraph ("Brief
    // scores", a pull quote) threw "Key … was already used" and took the screen down.
    itemsIndexed(body.paragraphs, key = { index, _ -> "para_$index" }) { _, paragraph -> Paragraph(paragraph) }
}

/** One paragraph. The standfirst and the body share a size; the standfirst is a weight heavier. */
@Composable
private fun Paragraph(text: String, weight: FontWeight? = null) {
    Text(
        text = text,
        style = BouncerThemeV2.typography.bodyLarge,
        fontWeight = weight,
        color = BouncerThemeV2.colors.onSurface,
        modifier = Modifier.cardPart(first = false, last = false).padding(horizontal = CARD_INSET, vertical = 8.dp),
    )
}

private const val BODY_SKELETON_LINES = 5

/** The empty foot of the card. Any shorter than the corner radius and the corners are drawn tighter. */
private val CARD_FOOT = 22.dp
