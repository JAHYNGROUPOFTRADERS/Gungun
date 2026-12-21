package com.gungun.music.domain.shuffle

import kotlin.math.roundToInt
import kotlin.random.Random

class SmartShuffleEngine(
    private val random: Random = Random.Default
) {
    fun generateQueue(
        tracks: List<ShuffleTrack>,
        mode: ShuffleMode,
        currentTrackId: String? = null,
        nowMs: Long = System.currentTimeMillis(),
        config: ShuffleConfig = ShuffleConfig()
    ): List<ShuffleTrack> {
        if (tracks.isEmpty()) return emptyList()

        val uniqueTracks = deduplicate(tracks)
        val currentTrack = currentTrackId?.let { id -> uniqueTracks.firstOrNull { it.id == id } }
        val remaining = if (currentTrack == null) {
            uniqueTracks.toMutableList()
        } else {
            uniqueTracks.filter { it.id != currentTrack.id }.toMutableList()
        }

        val queue = ArrayList<ShuffleTrack>(uniqueTracks.size)
        if (currentTrack != null) queue.add(currentTrack)

        when (mode) {
            ShuffleMode.PURE -> queue.addAll(fisherYatesShuffle(remaining))
            ShuffleMode.SMART -> appendSmart(queue, remaining, nowMs, config)
            ShuffleMode.DISCOVERY -> appendDiscovery(queue, remaining, nowMs, config)
        }
        return queue
    }

    // Keep the first track for each ID.
    private fun deduplicate(tracks: List<ShuffleTrack>): List<ShuffleTrack> {
        val seen = HashSet<String>(tracks.size)
        val unique = ArrayList<ShuffleTrack>(tracks.size)
        for (track in tracks) {
            if (seen.add(track.id)) unique.add(track)
        }
        return unique
    }

    // True Fisher-Yates shuffle on a private mutable copy.
    private fun fisherYatesShuffle(source: MutableList<ShuffleTrack>): List<ShuffleTrack> {
        if (source.size < 2) return source
        for (i in source.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val swap = source[i]
            source[i] = source[j]
            source[j] = swap
        }
        return source
    }

    private fun appendSmart(
        queue: MutableList<ShuffleTrack>,
        remaining: MutableList<ShuffleTrack>,
        nowMs: Long,
        config: ShuffleConfig
    ) {
        val artistCounts = mutableMapOf<String, Int>()
        for (track in queue) incrementArtist(artistCounts, track.artist)
        var previous = queue.lastOrNull()

        while (remaining.isNotEmpty()) {
            val candidates = artistFeasibleIndices(remaining, remaining.indices.toList(), previous, config)
            val weights = DoubleArray(candidates.size) { i ->
                smartWeight(remaining[candidates[i]], previous, artistCounts, nowMs, config)
            }
            val pickedIndex = candidates[weightedPick(weights)]
            val picked = remaining.removeAt(pickedIndex)
            queue.add(picked)
            incrementArtist(artistCounts, picked.artist)
            previous = picked
        }
    }

    private fun appendDiscovery(
        queue: MutableList<ShuffleTrack>,
        remaining: MutableList<ShuffleTrack>,
        nowMs: Long,
        config: ShuffleConfig
    ) {
        val artistCounts = mutableMapOf<String, Int>()
        for (track in queue) incrementArtist(artistCounts, track.artist)
        var previous = queue.lastOrNull()

        val ratio = config.discoveryFamiliarityRatio.coerceIn(0.0, 1.0)
        val familiarCount = remaining.count { isFamiliar(it) }
        var familiarQuota = (remaining.size * ratio).roundToInt().coerceIn(0, familiarCount)

        while (remaining.isNotEmpty()) {
            val eligible = artistFeasibleIndices(remaining, remaining.indices.toList(), previous, config)
            val discoveryEligible = eligible.filter { !isFamiliar(remaining[it]) }
            val familiarEligible = eligible.filter { isFamiliar(remaining[it]) }

            val chooseFamiliar = when {
                familiarQuota <= 0 -> false
                discoveryEligible.isEmpty() -> true
                familiarEligible.isEmpty() -> false
                else -> random.nextDouble() < familiarQuota.toDouble() / remaining.size.toDouble()
            }

            var pool = if (chooseFamiliar) familiarEligible else discoveryEligible
            if (pool.isEmpty()) {
                pool = if (chooseFamiliar) discoveryEligible else familiarEligible
            }

            val weights = DoubleArray(pool.size) { i ->
                val track = remaining[pool[i]]
                discoveryWeight(track, isFamiliar(track), previous, artistCounts, nowMs, config)
            }
            val pickedIndex = pool[weightedPick(weights)]
            val picked = remaining.removeAt(pickedIndex)
            queue.add(picked)
            if (isFamiliar(picked) && familiarQuota > 0) familiarQuota--
            incrementArtist(artistCounts, picked.artist)
            previous = picked
        }
    }

    // Prefer a different artist now, and keep the rest arrangeable without repeats.
    private fun artistFeasibleIndices(
        remaining: List<ShuffleTrack>,
        indices: List<Int>,
        previous: ShuffleTrack?,
        config: ShuffleConfig
    ): List<Int> {
        if (config.artistSpacingWeight.coerceIn(0.0, 1.0) <= 0.0) return indices

        val immediatelyAllowed = if (previous == null) {
            indices
        } else {
            val differentArtist = indices.filter { remaining[it].artist != previous.artist }
            if (differentArtist.isNotEmpty()) differentArtist else indices
        }

        val counts = mutableMapOf<String, Int>()
        for (track in remaining) counts[track.artist] = (counts[track.artist] ?: 0) + 1

        var maxArtist: String? = null
        var maxCount = 0
        var secondMaxCount = 0
        for ((artist, count) in counts) {
            if (count > maxCount) {
                secondMaxCount = maxCount
                maxCount = count
                maxArtist = artist
            } else if (count > secondMaxCount) {
                secondMaxCount = count
            }
        }

        val afterPickSize = remaining.size - 1
        val sameArtistLimit = afterPickSize / 2
        val otherArtistLimit = (afterPickSize + 1) / 2
        val feasible = immediatelyAllowed.filter { index ->
            val artist = remaining[index].artist
            val countForArtist = counts[artist] ?: 0
            val maxOtherCount = if (artist == maxArtist) secondMaxCount else maxCount
            countForArtist - 1 <= sameArtistLimit && maxOtherCount <= otherArtistLimit
        }
        return if (feasible.isNotEmpty()) feasible else immediatelyAllowed
    }

    private fun smartWeight(
        track: ShuffleTrack,
        previous: ShuffleTrack?,
        artistCounts: Map<String, Int>,
        nowMs: Long,
        config: ShuffleConfig
    ): Double {
        var weight = 1.0
        weight *= recentPlayPenalty(track.lastPlayedAtMs, nowMs, config.avoidRecentHours)
        weight *= favoriteFactor(track, config.favoriteBoostWeight)
        weight *= skipPenaltyFactor(track, config.skipPenaltyWeight)
        weight *= artistFactor(track, previous, artistCounts, config.artistSpacingWeight)
        weight *= albumRepeatFactor(track, previous)
        return weight.coerceAtLeast(MIN_WEIGHT)
    }

    private fun discoveryWeight(
        track: ShuffleTrack,
        familiar: Boolean,
        previous: ShuffleTrack?,
        artistCounts: Map<String, Int>,
        nowMs: Long,
        config: ShuffleConfig
    ): Double {
        var weight = if (familiar) {
            favoriteFactor(track, config.favoriteBoostWeight) *
                recentPlayPenalty(track.lastPlayedAtMs, nowMs, config.avoidRecentHours)
        } else {
            val plays = track.playCount.coerceAtLeast(0).toDouble()
            (1.0 / ((1.0 + plays) * (1.0 + plays))) *
                discoveryRecencyFactor(track.lastPlayedAtMs, nowMs, config.avoidRecentHours)
        }
        weight *= skipPenaltyFactor(track, config.skipPenaltyWeight)
        weight *= artistFactor(track, previous, artistCounts, config.artistSpacingWeight)
        weight *= albumRepeatFactor(track, previous)
        return weight.coerceAtLeast(MIN_WEIGHT)
    }

    private fun isFamiliar(track: ShuffleTrack): Boolean =
        track.isFavorite || track.playCount.coerceAtLeast(0) >= FAMILIAR_PLAY_COUNT

    private fun recentPlayPenalty(lastPlayedAtMs: Long?, nowMs: Long, avoidRecentHours: Int): Double {
        if (lastPlayedAtMs == null) return 1.0
        val avoidHours = avoidRecentHours.coerceAtLeast(0)
        if (avoidHours == 0 || lastPlayedAtMs >= nowMs) {
            return if (lastPlayedAtMs >= nowMs) 0.05 else 1.0
        }
        val windowMs = avoidHours.toLong() * HOUR_MS
        if (lastPlayedAtMs <= nowMs - windowMs) return 1.0
        val elapsedMs = nowMs - lastPlayedAtMs
        val progress = elapsedMs.toDouble() / windowMs.toDouble()
        return 0.05 + 0.45 * progress // 0.05 near now, 0.5 near the window edge
    }

    private fun discoveryRecencyFactor(
        lastPlayedAtMs: Long?,
        nowMs: Long,
        avoidRecentHours: Int
    ): Double {
        if (lastPlayedAtMs == null) return 3.0
        if (lastPlayedAtMs >= nowMs) return 0.2
        val windowMs = avoidRecentHours.coerceAtLeast(0).toLong() * HOUR_MS
        if (windowMs > 0L && lastPlayedAtMs > nowMs - windowMs) {
            val progress = (nowMs - lastPlayedAtMs).toDouble() / windowMs.toDouble()
            return 0.2 + 0.6 * progress // 0.2..0.8 for recent plays
        }
        val boundaryMs = if (windowMs > 0L) nowMs - windowMs else nowMs
        if (lastPlayedAtMs <= boundaryMs - WEEK_MS) return 2.0
        val oldProgress = (boundaryMs - lastPlayedAtMs).toDouble() / WEEK_MS.toDouble()
        return 1.0 + oldProgress // 1.0..2.0 for old plays
    }

    private fun favoriteFactor(track: ShuffleTrack, favoriteBoostWeight: Double): Double =
        if (track.isFavorite) 1.0 + favoriteBoostWeight.coerceIn(0.0, 1.0) else 1.0

    private fun skipPenaltyFactor(track: ShuffleTrack, skipPenaltyWeight: Double): Double {
        val skips = track.skipCount.coerceAtLeast(0)
        if (skips == 0) return 1.0
        val plays = track.playCount.coerceAtLeast(0)
        val skipRatio = skips.toDouble() / (plays.toDouble() + skips.toDouble() + 1.0)
        return 1.0 - skipPenaltyWeight.coerceIn(0.0, 1.0) * skipRatio
    }

    private fun artistFactor(
        track: ShuffleTrack,
        previous: ShuffleTrack?,
        artistCounts: Map<String, Int>,
        artistSpacingWeight: Double
    ): Double {
        val spacing = artistSpacingWeight.coerceIn(0.0, 1.0)
        if (spacing == 0.0) return 1.0
        if (previous != null && previous.artist == track.artist) {
            val base = 1.0 - spacing
            return (base * base + 0.01 * spacing).coerceAtLeast(0.01)
        }
        val alreadyUsed = (artistCounts[track.artist] ?: 0) > 0
        return if (alreadyUsed) (1.0 - 0.6 * spacing).coerceAtLeast(0.01) else 1.0
    }

    private fun albumRepeatFactor(track: ShuffleTrack, previous: ShuffleTrack?): Double =
        if (previous != null && previous.album == track.album) ALBUM_REPEAT_FACTOR else 1.0

    private fun incrementArtist(artistCounts: MutableMap<String, Int>, artist: String) {
        artistCounts[artist] = (artistCounts[artist] ?: 0) + 1
    }

    private fun weightedPick(weights: DoubleArray): Int {
        var total = 0.0
        for (weight in weights) total += weight
        var target = random.nextDouble() * total
        for (i in weights.indices) {
            target -= weights[i]
            if (target < 0.0) return i
        }
        return weights.lastIndex
    }

    private companion object {
        const val HOUR_MS = 3_600_000L
        const val WEEK_MS = 7L * 24L * HOUR_MS
        const val FAMILIAR_PLAY_COUNT = 3
        const val MIN_WEIGHT = 0.0011 // Always above the required 0.001 floor.
        const val ALBUM_REPEAT_FACTOR = 0.85
    }
}
