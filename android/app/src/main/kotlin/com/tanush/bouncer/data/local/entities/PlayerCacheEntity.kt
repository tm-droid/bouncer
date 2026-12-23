package com.tanush.bouncer.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "player_cache")
data class PlayerCacheEntity(
    @PrimaryKey val playerId: String,
    val name: String,
    val country: String,
    val role: String,
    val teamName: String,
    val statsJson: String,
    val lastUpdated: Long = System.currentTimeMillis(),
    /**
     * The whole scraped `PlayerProfile` as JSON: recent form, birth date, styles, bio and teams, which
     * no other column holds. Null for a row from the shared Appwrite table, which carries stats only,
     * and for one written before schema v16.
     */
    val profileJson: String? = null,
)
