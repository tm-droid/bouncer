package com.tanush.bouncer.ui.components.v2

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** A ball and its two seams, for the Matches tab. Material's own set has a bat, not a ball. */
val CricketBallIcon: ImageVector by lazy(LazyThreadSafetyMode.NONE) {
    ImageVector.Builder("CricketBall", 24.dp, 24.dp, 24f, 24f).apply {
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(12f, 3f)
            arcToRelative(9f, 9f, 0f, true, true, 0f, 18f)
            arcToRelative(9f, 9f, 0f, true, true, 0f, -18f)
            close()
            moveTo(9f, 4f)
            curveToRelative(2.4f, 5f, 2.4f, 11f, 0f, 16f)
            moveTo(15f, 4f)
            curveToRelative(-2.4f, 5f, -2.4f, 11f, 0f, 16f)
        }
    }.build()
}
