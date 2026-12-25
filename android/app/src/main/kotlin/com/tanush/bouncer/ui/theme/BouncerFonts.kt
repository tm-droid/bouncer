package com.tanush.bouncer.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.tanush.bouncer.R

/**
 * The app typeface: Nunito, bundled in `res/font` (SIL OFL, licence in `assets/licenses/nunito-OFL.txt`).
 * One variable file from google/fonts, unmodified; every supported Android version reads its weights.
 *
 * Bundled rather than downloaded: a downloadable font falls back to Roboto silently whenever the
 * provider is slow or absent.
 *
 * Its strokes are light for their number, so ordinary text is cut at 500. Two weights carry the
 * hierarchy, so a semibold asked for anywhere is the same bold. Digits are proportional by default:
 * a figure that changes in place needs a style with `tnum`.
 *
 * Kept in a separate file to prevent circular class initialization between
 * BouncerTypographyTokens and BouncerTypographyKt top-level declarations.
 */
val BouncerFontFamily = FontFamily(
    cut(FontWeight.Light, TEXT),
    cut(FontWeight.Normal, TEXT),
    cut(FontWeight.Medium, MEDIUM),
    cut(FontWeight.SemiBold, BOLD),
    cut(FontWeight.Bold, BOLD),
    cut(FontWeight.ExtraBold, BOLD),
)

@OptIn(ExperimentalTextApi::class)
private fun cut(asked: FontWeight, drawn: Int) =
    Font(R.font.nunito, asked, variationSettings = FontVariation.Settings(FontVariation.weight(drawn)))

private const val TEXT = 500
private const val MEDIUM = 600
private const val BOLD = 800
