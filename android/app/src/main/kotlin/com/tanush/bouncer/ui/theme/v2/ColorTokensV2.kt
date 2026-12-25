package com.tanush.bouncer.ui.theme.v2

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Complete light + dark color palettes for Bouncer V2.
 * Black, white and gold. White cards on a pale grey page (or charcoal on black), text in two inks, and a
 * black match header in both modes ([OnBlack]) where the score is gold. Gold is Bouncer's own colour: the
 * name, the score being added to, the bat, a six, and the line under the selected tab. What you can tap is
 * drawn in the text colour ([BouncerColorsV2.primary]).
 *
 * Contrast is a hard requirement, not a preference: every foreground/background pair defined here
 * is asserted against WCAG in `LightModeContrastTest`.
 */

// ─── Raw palette ──────────────────────────────────────────

// Gold accent
val Gold300 = Color(0xFFF0C65A)

/** Gold as a fill: a six, a progress bar, the line under the selected tab. Always under [Ink]. */
val GoldFill = Color(0xFFEDBB3A)

/** Gold as a mark or a large word on a light surface: the wordmark, the bat, a chart line. 3:1 and over. */
val GoldMark = Color(0xFFA87400)

/**
 * Foreground-safe gold. 5.34:1 on [White] and 5.12:1 on [Gray50] — AA for body text.
 *
 * The bright gold of the app icon is unreadable as ink on a light surface; light mode uses this
 * wherever gold is text.
 */
val GoldText = Color(0xFF8A6516)

/** Near-black: light mode's text and accent, and the text on every bright fill. */
val Ink = Color(0xFF17171A)

// Neutrals — light. The page is a cool grey so that white cards stand on it without a border.
val White = Color(0xFFFFFFFF)
val Gray50 = Color(0xFFEFF0F2)
val Gray100 = Color(0xFFEDEEF1)
val Gray200 = Color(0xFFE6E7EA)
val Gray300 = Color(0xFFD2D4D9)
val Gray400 = Color(0xFF9FA1A8)
val Gray500 = Color(0xFF63656D)
val Gray600 = Color(0xFF5F6168)
val Gray900 = Ink

// Neutrals — dark
val DarkBg = Color(0xFF0A0A0B)
val DarkSurface = Color(0xFF18181A)
val DarkSurfaceVariant = Color(0xFF2A2A2E)
val DarkBorder = Color(0xFF404045)
val DarkTextPrimary = Color(0xFFF5F5F6)
val DarkTextSecondary = Color(0xFFB7B8BD)

// Semantic
val LiveRed = Color(0xFFD7152A)
val LiveRedDark = Color(0xFFFF5C68)
val WinGreen = Color(0xFF16A34A)
val WinGreenDark = Color(0xFF4CC588)
val WinGreenText = Color(0xFF12753F)
val ScheduledGray = Color(0xFF9CA3AF)

// Extras
val DividerLight = Color(0xFFF0F0F0)
val ScrimDark = Color(0x99000000)

/**
 * Semantic colors for cricket events (wicket, boundaries, extras, match lifecycle).
 * Single source of truth — screens must use these instead of hex literals so
 * light/dark variants stay consistent everywhere an event is rendered.
 */
@Immutable
data class CricketEventColors(
    val wicket: Color,
    val four: Color,
    val six: Color,
    val wide: Color,
    val noBall: Color,
    val maiden: Color,
    val milestone: Color,
    val matchStart: Color,
    val matchEnd: Color,
    val dotBall: Color,
    val onEvent: Color,
)

/**
 * Light-mode event colours. These are drawn as filled pills with [onEvent] text on top, so each is
 * chosen for contrast against white text rather than against the page — the mid-tone Tailwind-600
 * step rather than the -500 step the dark palette can afford.
 */
val LightCricketEventColors = CricketEventColors(
    wicket = LiveRed,
    four = WinGreenText,
    six = GoldText,
    wide = Color(0xFFB45309),
    noBall = Color(0xFFC2410C),
    maiden = Color(0xFF0F766E),
    milestone = GoldText,
    matchStart = Color(0xFF1D4ED8),
    matchEnd = Color(0xFF64748B),
    dotBall = Gray500,
    onEvent = White,
)

val DarkCricketEventColors = CricketEventColors(
    wicket = LiveRedDark,
    four = Color(0xFF2FA566),
    six = Gold300,
    wide = Color(0xFFFBBF24),
    noBall = Color(0xFFFB923C),
    maiden = Color(0xFF2DD4BF),
    milestone = Gold300,
    matchStart = Color(0xFF60A5FA),
    matchEnd = Color(0xFF64748B),
    dotBall = Gray500,
    onEvent = White,
)

@Immutable
data class BouncerColorsV2(
    /** True for [DarkColors]. Read it instead of comparing palette identity — a `.copy()` breaks that. */
    val isDark: Boolean,

    /** Gold as a mark: the wordmark, the bat beside whoever is at the crease, a chart line. */
    val batting: Color,
    /** Gold as a fill, for [Ink] to sit on: a six, a progress bar, the line under the selected tab. */
    val gold: Color,

    // Selection and action
    val primary: Color,
    val primaryDark: Color,
    val primaryContainer: Color,
    val onPrimary: Color,

    /** The ball that took a wicket: one red in both modes, dark enough for a white W. */
    val wicketBall: Color = LiveRed,

    /** A switch that is off, and anything else that must be seen without being read. */
    val track: Color,

    /** The accent as text: links, the selected tab, action labels. */
    val primaryText: Color,

    // Backgrounds & surfaces
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,

    // Text
    val onBackground: Color,
    val onSurface: Color,
    val textSecondary: Color,

    // Borders & dividers
    val border: Color,
    val divider: Color,
    /** Between rows inside one card, where [divider] would cut the card up. */
    val hairline: Color,

    // Semantic
    val live: Color,
    /** Play is held up: rain, bad light. Words only, and only then. */
    val delayed: Color,
    val win: Color,
    val scheduled: Color,
    val error: Color,

    // Top bar
    val topBar: Color,
    /** Title ink on [topBar]. */
    val onTopBar: Color,
    /** Secondary ink on [topBar] — navigation and action icons. */
    val onTopBarMuted: Color,

    // Scrim (overlay dimmer)
    val scrim: Color,

    /**
     * Opaque base for translucent "lift" overlays — glass highlights, hover states, inner strokes.
     * Callers apply their own alpha. White lifts a dark surface; on a light surface only a dark
     * wash reads, so this inverts with the theme instead of being a hardcoded `Color.White`.
     */
    val highlight: Color,

    // Misc
    val shimmer: Color,
    val shimmerHighlight: Color,

    // Cricket event semantics
    val cricket: CricketEventColors,
)

val LightColors = BouncerColorsV2(
    isDark = false,

    batting = GoldMark,
    gold = GoldFill,

    primary = Ink,
    primaryDark = Ink,
    primaryContainer = Gray200,
    onPrimary = White,
    track = Color(0xFF8E9098),
    primaryText = Ink,

    background = Gray50,
    surface = White,
    surfaceVariant = Gray100,

    onBackground = Gray900,
    onSurface = Gray900,
    textSecondary = Gray600,

    // Was Gray200/DividerLight. A #F0F0F0 divider on a #FAFAFA page is 1.09:1 — it did not render.
    border = Gray400,
    divider = Gray300,
    hairline = Color(0xFFE6E7EA),

    live = LiveRed,
    delayed = Color(0xFFB45309),
    win = WinGreenText,
    scheduled = ScheduledGray,
    error = LiveRed,

    // The page's own colour: a plain title bar is not a card.
    topBar = Gray50,
    onTopBar = Ink,
    onTopBarMuted = Gray600,

    scrim = ScrimDark,

    highlight = Gray900,

    shimmer = Gray200,
    shimmerHighlight = Gray100,

    cricket = LightCricketEventColors,
)

val DarkColors = BouncerColorsV2(
    isDark = true,

    batting = Gold300,
    gold = Gold300,

    primary = DarkTextPrimary,
    primaryDark = DarkTextPrimary,
    primaryContainer = DarkSurfaceVariant,
    onPrimary = Ink,
    track = Color(0xFF6B6C73),
    primaryText = DarkTextPrimary,

    background = DarkBg,
    surface = DarkSurface,
    surfaceVariant = DarkSurfaceVariant,

    onBackground = DarkTextPrimary,
    onSurface = DarkTextPrimary,
    textSecondary = DarkTextSecondary,

    border = DarkBorder,
    divider = DarkSurfaceVariant,
    hairline = Color(0xFF2D2D31),

    live = LiveRedDark,
    delayed = Color(0xFFF5B84B),
    win = WinGreenDark,
    scheduled = ScheduledGray,
    error = LiveRedDark,

    topBar = DarkBg,
    onTopBar = DarkTextPrimary,
    onTopBarMuted = DarkTextSecondary,

    scrim = ScrimDark,

    highlight = White,

    shimmer = DarkSurfaceVariant,
    shimmerHighlight = DarkBorder,

    cricket = DarkCricketEventColors,
)

/**
 * The black the match header, and Home's leading match, are drawn on in both modes. The dark palette, a
 * shade warmer and with its own hairline, so everything drawn on it follows without knowing. In dark mode
 * the header is the cards' own charcoal instead: two near-blacks on one screen read as a mistake.
 */
val BlackColors = DarkColors.copy(
    background = Color(0xFF151514),
    surface = Color(0xFF151514),
    surfaceVariant = Color(0xFF30302D),
    onBackground = White,
    onSurface = White,
    primary = White,
    primaryText = White,
    textSecondary = Color(0xFFB9B9B6),
    hairline = Color(0xFF33332F),
    divider = Color(0xFF33332F),
    topBar = Color(0xFF151514),
    onTopBar = White,
    onTopBarMuted = White,
)

val LocalBouncerColorsV2 = staticCompositionLocalOf { LightColors }
