package com.tanush.bouncer.ui.components

import android.content.Context
import com.tanush.bouncer.ui.theme.v2.BouncerThemeV2
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.os.Build
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import com.tanush.bouncer.R
import com.tanush.bouncer.models.CricketMatch
import com.tanush.bouncer.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt
import io.sentry.Sentry
import com.tanush.bouncer.ui.theme.GoldPrimary
import com.tanush.bouncer.ui.theme.GoldLight

/**
 * EliteShareCard - Premium Social Media Share Image Generator
 * 
 * Creates broadcast-quality match summary images for sharing:
 * - High-resolution output (1080x1920 or 1200x630)
 * - Premium gold/dark aesthetic matching app theme
 * - Win probability graph visualization
 * - Key player highlights
 * - Bouncer branding
 */

/**
 * Data class for share card content
 */
data class ShareCardData(
    val team1Name: String,
    val team2Name: String,
    val team1Score: String,
    val team2Score: String?,
    val matchStatus: String,
    val matchType: String,
    val venue: String? = null,
    // Null when the server supplied no probability — the share card then omits the bar rather
    // than printing a fabricated 50/50.
    val winProbability: Float? = null,
    /** The share of a draw, in a match that can be drawn: neither side's. */
    val drawProbability: Float = 0f,
    val keyPlayer: String? = null,
    val keyPlayerStat: String? = null,
    val isLive: Boolean = false,
    /** Full team names: printed when they fit, and the key for the teams' colours. */
    val team1FullName: String? = null,
    val team2FullName: String? = null,
)

/**
 * Share card format options
 */
enum class ShareCardFormat(val width: Int, val height: Int) {
    INSTAGRAM_STORY(1080, 1920),
    INSTAGRAM_POST(1080, 1080),
    TWITTER_CARD(1200, 630),
    WHATSAPP_STATUS(1080, 1920)
}

/** Whole percentages for the bar's slices, adding up to 100. */
internal data class ShareSplit(val team1: Int, val draw: Int, val team2: Int)

/** Null with no number to show. The draw is its own share: it was printed as the second side's chance. */
internal fun shareSplit(team1: Float?, draw: Float): ShareSplit? {
    if (team1 == null) return null
    val drawPercent = (draw.coerceIn(0f, 1f) * WHOLE).roundToInt()
    val first = (team1.coerceIn(0f, 1f) * WHOLE).roundToInt().coerceAtMost(WHOLE - drawPercent)
    return ShareSplit(first, drawPercent, WHOLE - drawPercent - first)
}

private const val WHOLE = 100

/**
 * Generates a bitmap image of the share card
 */
object ShareCardGenerator {
    
    /**
     * Creates a high-resolution share card bitmap
     */
    fun generateShareBitmap(
        data: ShareCardData,
        format: ShareCardFormat = ShareCardFormat.INSTAGRAM_STORY,
        /** The app's face (IBM Plex Sans Bold); the platform default bold when not supplied. */
        typeface: Typeface? = null,
    ): Bitmap {
        val width = format.width
        val height = format.height
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val bold = typeface ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.typeface = bold
        paint.textAlign = Paint.Align.CENTER

        // Background: the app's dark ground, flat. The gold frame went — gold marks what can be tapped.
        paint.color = SHARE_BACKGROUND
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

        val centerX = width / 2f
        val name1 = data.team1FullName?.takeIf { it.length <= MAX_NAME_CHARS } ?: data.team1Name
        val name2 = data.team2FullName?.takeIf { it.length <= MAX_NAME_CHARS } ?: data.team2Name
        val key1 = data.team1FullName ?: data.team1Name
        val key2 = data.team2FullName ?: data.team2Name
        // The score block is centred in the canvas rather than starting at the top, which left the
        // lower half of a story card empty above the wordmark.
        var currentY = height * TOP_FRACTION

        paint.color = SHARE_MUTED
        paint.textSize = 36f
        canvas.drawText(data.matchType, centerX, currentY, paint)
        currentY += 70f
        if (data.isLive) {
            paint.color = SHARE_LIVE
            paint.textSize = 32f
            // The dot and the word are centred as one.
            val half = (LIVE_DOT_SPACE + paint.measureText("LIVE")) / 2
            canvas.drawCircle(centerX - half + 10f, currentY - 12f, 10f, paint)
            canvas.drawText("LIVE", centerX + LIVE_DOT_SPACE / 2, currentY, paint)
            currentY += 60f
        }
        currentY += 80f

        currentY = drawSide(canvas, paint, name1, data.team1Score, inkFor(key1), centerX, currentY)
        paint.color = SHARE_MUTED
        paint.textSize = 40f
        canvas.drawText("v", centerX, currentY, paint)
        currentY += 90f
        currentY = drawSide(canvas, paint, name2, data.team2Score ?: "–", inkFor(key2), centerX, currentY)

        paint.color = SHARE_TEXT_SECONDARY
        paint.textSize = 40f
        currentY += drawStatus(canvas, paint, data.matchStatus, width, currentY - STATUS_LIFT) + STATUS_GAP

        // Win probability — omitted entirely when the server supplied no probability.
        shareSplit(data.winProbability, data.drawProbability)?.let { split ->
            drawProbability(canvas, paint, split, data, width, currentY)
        }

        // The wordmark: the one place gold is not an affordance.
        paint.color = SHARE_GOLD
        paint.textSize = 48f
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = bold
        canvas.drawText("Bouncer", centerX, height - 80f, paint)

        return bitmap
    }

    /** A side: its name in its colour (white for a side the registry does not know), then the score. */
    private fun drawSide(canvas: Canvas, paint: Paint, name: String, score: String, ink: Int, x: Float, y: Float): Float {
        paint.color = ink
        paint.textSize = 52f
        canvas.drawText(name, x, y, paint)
        paint.color = SHARE_TEXT
        paint.textSize = 104f
        canvas.drawText(score, x, y + 120f, paint)
        return y + 210f
    }

    private fun inkFor(team: String): Int =
        if (TeamColorRegistry.isKnown(team)) TeamColorRegistry.forTeam(team).ink.toArgb() else SHARE_TEXT

    /**
     * The status centred over as many lines as it needs, and the height it took. A single drawText
     * ran "Day 3: 2nd Session - Australia lead by 207 runs" off both edges of the card.
     */
    private fun drawStatus(canvas: Canvas, paint: Paint, status: String, width: Int, top: Float): Int {
        // Its own paint, left aligned: a layout places its own lines, and a centred paint shifts them again.
        val textPaint = TextPaint(paint).apply { textAlign = Paint.Align.LEFT }
        val textWidth = (width * BAR_FRACTION).toInt()
        val layout = StaticLayout.Builder.obtain(status, 0, status.length, textPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(STATUS_MAX_LINES)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        canvas.withTranslation((width - textWidth) / 2f, top) { layout.draw(this) }
        return layout.height
    }

    /** Team colours on the bar only when both sides are known; two neutrals otherwise. */
    private fun drawProbability(canvas: Canvas, paint: Paint, split: ShareSplit, data: ShareCardData, width: Int, top: Float) {
        val key1 = data.team1FullName ?: data.team1Name
        val key2 = data.team2FullName ?: data.team2Name
        val bothKnown = TeamColorRegistry.isKnown(key1) && TeamColorRegistry.isKnown(key2)
        val left = width * (1 - BAR_FRACTION) / 2
        val right = left + width * BAR_FRACTION
        val firstEnd = left + (right - left) * split.team1 / PERCENT
        val secondStart = right - (right - left) * split.team2 / PERCENT
        val bar = RectF(left, top, right, top + BAR_HEIGHT)
        // One rounded outline with square slices inside it, so a thin slice keeps its true width.
        val outline = Path().apply { addRoundRect(bar, BAR_HEIGHT / 2, BAR_HEIGHT / 2, Path.Direction.CW) }
        canvas.withClip(outline) {
            paint.color = SHARE_DRAW
            drawRect(bar, paint)
            paint.color = if (bothKnown) TeamColorRegistry.forTeam(key1).primary.toArgb() else SHARE_TEXT
            drawRect(left, top, firstEnd, bar.bottom, paint)
            paint.color = if (bothKnown) TeamColorRegistry.forTeam(key2).primary.toArgb() else SHARE_MUTED
            drawRect(secondStart, top, right, bar.bottom, paint)
        }

        val labelY = bar.bottom + BAR_LABEL_DROP
        paint.color = SHARE_TEXT_SECONDARY
        paint.textSize = 32f
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText("${data.team1Name} ${split.team1}%", left, labelY, paint)
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText("${split.team2}% ${data.team2Name}", right, labelY, paint)
        paint.textAlign = Paint.Align.CENTER
        if (split.draw > 0) canvas.drawText("Draw ${split.draw}%", width / 2f, labelY, paint)
    }

    private const val SHARE_BACKGROUND = 0xFF0C1015.toInt()
    private const val SHARE_TEXT = 0xFFFFFFFF.toInt()
    private const val SHARE_TEXT_SECONDARY = 0xFF94A3B8.toInt()
    private const val SHARE_MUTED = 0xFF64748B.toInt()
    private const val SHARE_LIVE = 0xFFEF4444.toInt()
    private const val SHARE_GOLD = 0xFFE0B74F.toInt()
    private const val MAX_NAME_CHARS = 22
    private const val TOP_FRACTION = 0.22f
    private const val BAR_FRACTION = 0.8f
    private const val PERCENT = 100f
    private const val BAR_HEIGHT = 24f
    private const val BAR_LABEL_DROP = 44f
    private const val SHARE_DRAW = 0xFF334155.toInt()
    private const val STATUS_MAX_LINES = 3
    // From the old baseline to the top of the first line, and the space below the last.
    private const val STATUS_LIFT = 20f
    private const val STATUS_GAP = 70f
    /** The live dot and the gap after it. */
    private const val LIVE_DOT_SPACE = 34f
    
    fun generatePlayerInningsCard(
        playerName: String,
        teamName: String,
        runs: String,
        balls: String,
        fours: String,
        sixes: String,
        strikeRate: String,
        dismissal: String,
        matchTitle: String,
        format: ShareCardFormat = ShareCardFormat.INSTAGRAM_POST
    ): Bitmap {
        val width = format.width
        val height = format.height
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Background
        paint.shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            intArrayOf(0xFF050505.toInt(), 0xFF141414.toInt(), 0xFF050505.toInt()),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null

        // Gold top bar
        paint.color = 0xFFFFD700.toInt()
        canvas.drawRect(0f, 0f, width.toFloat(), 8f, paint)

        // Gold border
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4f
        canvas.drawRoundRect(RectF(12f, 12f, width - 12f, height - 12f), 32f, 32f, paint)
        paint.style = Paint.Style.FILL

        val centerX = width / 2f
        var y = 120f

        // Team name
        paint.color = 0xFF94A3B8.toInt()
        paint.textSize = 36f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(teamName.uppercase(), centerX, y, paint)
        y += 80f

        // Player name
        paint.color = 0xFFFFFFFF.toInt()
        paint.textSize = if (playerName.length > 18) 56f else 72f
        canvas.drawText(playerName, centerX, y, paint)
        y += 40f

        // Divider
        paint.color = 0xFF333333.toInt()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        canvas.drawLine(width * 0.15f, y, width * 0.85f, y, paint)
        paint.style = Paint.Style.FILL
        y += 100f

        // Runs (large)
        paint.color = 0xFFFFD700.toInt()
        paint.textSize = 160f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText(runs, centerX, y, paint)
        y += 20f

        // Balls
        paint.color = 0xFF94A3B8.toInt()
        paint.textSize = 40f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("($balls balls)", centerX, y, paint)
        y += 80f

        // Stats row: 4s | 6s | SR
        val statSpacing = width / 4f
        val statLabels = listOf("4s", "6s", "SR")
        val statValues = listOf(fours, sixes, strikeRate)
        statValues.forEachIndexed { i, value ->
            val x = statSpacing * (i + 1)
            paint.color = 0xFFFFD700.toInt()
            paint.textSize = 60f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(value, x, y, paint)
            paint.color = 0xFF64748B.toInt()
            paint.textSize = 28f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            canvas.drawText(statLabels[i], x, y + 40f, paint)
        }
        y += 120f

        // Dismissal
        if (dismissal.isNotBlank()) {
            paint.color = 0xFF64748B.toInt()
            paint.textSize = 30f
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            val dismissalText = dismissal.take(55)
            canvas.drawText(dismissalText, centerX, y, paint)
            y += 50f
        }

        // Match title
        paint.color = 0xFF475569.toInt()
        paint.textSize = 26f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText(matchTitle.take(50), centerX, y, paint)

        // Bouncer branding
        paint.color = 0xFFFFD700.toInt()
        paint.textSize = 36f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("BOUNCER", centerX, height - 60f, paint)

        return bitmap
    }

    /**
     * Saves bitmap to cache and returns shareable URI
     */
    suspend fun saveBitmapForSharing(
        context: Context,
        bitmap: Bitmap,
        fileName: String = "bouncer_match_${System.currentTimeMillis()}.png"
    ): Uri? = withContext(Dispatchers.IO) {
        // One capture: the nested try reported every failure twice.
        try {
            val cacheDir = File(context.cacheDir, "share_images")
            if (!cacheDir.exists()) {
                cacheDir.mkdirs()
            }

            val file = File(cacheDir, fileName)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }

            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        } catch (e: Exception) {
            Sentry.captureException(e)
            null
        }
    }
    
    /**
     * Launches share intent with the generated image
     */
    fun shareImage(context: Context, imageUri: Uri, text: String? = null): Boolean = try {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            text?.let { putExtra(Intent.EXTRA_TEXT, it) }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.common_share)))
        true
    } catch (e: Exception) {
        // Reported, not rethrown: the caller runs in a composition scope, where a rethrow is a
        // crash, and its spinner was left on.
        Sentry.captureException(e)
        false
    }

    /**
     * Saves and shares [bitmap], telling the user when it could not. A failed share used to do
     * nothing at all: the button stopped spinning and no sheet appeared.
     */
    suspend fun shareBitmap(context: Context, bitmap: Bitmap, text: String? = null) {
        val shared = saveBitmapForSharing(context, bitmap)?.let { shareImage(context, it, text) } == true
        if (!shared) {
            android.widget.Toast.makeText(
                context, com.tanush.bouncer.R.string.share_failed, android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }
}

/**
 * Composable wrapper for easy share card generation
 */
@Composable
fun ShareCardButton(
    match: CricketMatch,
    winProbability: Float,
    modifier: Modifier = Modifier
) {
    val colors = BouncerDesignSystem.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isGenerating by remember { mutableStateOf(false) }
    
    val team1 = match.teams.getOrNull(0)
    val team2 = match.teams.getOrNull(1)
    
    Button(
        onClick = {
            isGenerating = true
            scope.launch {
                val data = ShareCardData(
                    team1Name = team1?.acronym?.ifEmpty { team1.name.take(3) } ?: "Team 1",
                    team2Name = team2?.acronym?.ifEmpty { team2.name.take(3) } ?: "Team 2",
                    team1Score = team1?.score ?: "-",
                    team2Score = team2?.score,
                    matchStatus = match.status,
                    matchType = match.matchType,
                    venue = match.venue,
                    winProbability = winProbability,
                    isLive = match.isLive
                )
                
                val bitmap = ShareCardGenerator.generateShareBitmap(data)
                ShareCardGenerator.shareBitmap(context, bitmap)
                isGenerating = false
            }
        },
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.goldPrimary
        ),
        enabled = !isGenerating
    ) {
        if (isGenerating) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = colors.backgroundBase,
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = Icons.Default.Share,
                contentDescription = stringResource(R.string.common_share),
                tint = colors.backgroundBase,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (isGenerating) "GENERATING..." else "SHARE",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = colors.backgroundBase
        )
    }
}
