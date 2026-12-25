package com.tanush.bouncer.ui.components.v2

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2

private val THUMBNAIL_WIDTH = 88.dp
private val THUMBNAIL_HEIGHT = 72.dp
private val IMAGE_CORNER = 14.dp

/**
 * A photograph on a neutral ground, cropped to its box.
 *
 * The ground is the placeholder and the failure state: a photo that is still loading, or never
 * arrives, leaves a block of the right size instead of a hole. The images used to be drawn with
 * no ground and, in the list, no crop, so a wide photo letterboxed inside its square.
 */
@Composable
fun NewsImage(
    url: String?,
    modifier: Modifier = Modifier,
    /** Square for a photo that runs to its card's or the screen's own edges. */
    shape: Shape = RoundedCornerShape(IMAGE_CORNER),
) {
    Box(modifier = modifier.clip(shape).background(BouncerThemeV2.colors.surfaceVariant)) {
        if (url != null) {
            AsyncImage(
                model = url,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/**
 * One story in the news list: the headline and its [age], with the photograph on the right.
 *
 * A row, not a card: the stories share one, and the caller draws it and the hairlines between them.
 */
@Composable
fun NewsRowV2(
    headline: String,
    age: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = BouncerThemeV2.colors
    val typography = BouncerThemeV2.typography
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = CARD_INSET, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = headline,
                style = typography.titleSmall,
                color = colors.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (age.isNotBlank()) {
                Text(
                    text = age,
                    style = typography.labelMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
        if (imageUrl != null) NewsImage(imageUrl, Modifier.size(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT))
    }
}

/** A still block in the shape of [NewsRowV2], shown while the first headlines load. */
@Composable
fun NewsRowSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = CARD_INSET, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ShimmerBox(modifier = Modifier.fillMaxWidth(), height = 14.dp)
            ShimmerBox(modifier = Modifier.fillMaxWidth(0.7f), height = 14.dp)
            ShimmerBox(modifier = Modifier.fillMaxWidth(0.35f), height = 10.dp)
        }
        NewsImage(url = null, modifier = Modifier.size(THUMBNAIL_WIDTH, THUMBNAIL_HEIGHT))
    }
}
