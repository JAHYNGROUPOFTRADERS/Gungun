package com.gungun.music.domain.shuffle

typealias ShuffleMode = com.gungun.music.domain.model.ShuffleMode

data class ShuffleTrack(
    val id: String,
    val artist: String,
    val album: String,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val isFavorite: Boolean = false,
    val lastPlayedAtMs: Long? = null
)

data class ShuffleConfig(
    val avoidRecentHours: Int = 24,
    val artistSpacingWeight: Double = 0.7, // 0.0 to 1.0
    val favoriteBoostWeight: Double = 0.4, // 0.0 to 1.0
    val skipPenaltyWeight: Double = 0.6, // 0.0 to 1.0
    val discoveryFamiliarityRatio: Double = 0.25 // familiar share in DISCOVERY
)
