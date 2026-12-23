package com.tanush.bouncer.models

import kotlinx.serialization.Serializable
import androidx.compose.runtime.Immutable

@Serializable
@Immutable
data class WinProbabilityPoint(
    val over: Float,
    val team1Probability: Float,
    val team2Probability: Float,
    val keyEvent: String? = null,
    /** What moved this reading, largest first. Empty when the model read no context. */
    val factors: List<WinProbFactor> = emptyList(),
    /** Which innings the reading is from and the over within it; [over] runs on across the match. */
    val innings: Int? = null,
    val inningsOver: Float? = null,
)
