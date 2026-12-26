package com.gungun.music.domain.shuffle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SmartShuffleEngineTest {

    private val nowMs = 1_700_000_000_000L
    private val hourMs = 3_600_000L

    private fun track(
        id: String,
        artist: String = "Artist $id",
        album: String = "Album $id",
        playCount: Int = 0,
        skipCount: Int = 0,
        isFavorite: Boolean = false,
        lastPlayedAtMs: Long? = null
    ) = ShuffleTrack(
        id = id,
        artist = artist,
        album = album,
        playCount = playCount,
        skipCount = skipCount,
        isFavorite = isFavorite,
        lastPlayedAtMs = lastPlayedAtMs
    )

    @Test
    fun emptyListAndSingleTrackAreHandledSafely() {
        val empty = emptyList<ShuffleTrack>()
        for (mode in ShuffleMode.entries) {
            assertTrue(SmartShuffleEngine(Random(1)).generateQueue(empty, mode, nowMs = nowMs).isEmpty())
        }

        val single = track("only")
        for (mode in ShuffleMode.entries) {
            val queue = SmartShuffleEngine(Random(1)).generateQueue(listOf(single), mode, nowMs = nowMs)
            assertEquals(listOf(single), queue)
        }
    }

    @Test
    fun currentTrackIsKeptAtIndexZeroInEveryMode() {
        val tracks = (1..8).map { track("t$it", "Artist $it", "Album $it") }
        val expectedIds = tracks.map { it.id }.toSet()

        for (mode in ShuffleMode.entries) {
            for (seed in 1..20) {
                val queue = SmartShuffleEngine(Random(seed)).generateQueue(
                    tracks = tracks,
                    mode = mode,
                    currentTrackId = "t5",
                    nowMs = nowMs
                )
                assertEquals("t5", queue.first().id)
                assertEquals(tracks.size, queue.size)
                assertEquals(expectedIds, queue.map { it.id }.toSet())
            }
        }
    }

    @Test
    fun pureModeReturnsPermutationWithoutMutatingInput() {
        val tracks = (1..12).map { track("p$it", "Artist ${it % 4}", "Album ${it % 3}") }
        val snapshot = tracks.toList()

        val queue = SmartShuffleEngine(Random(1234)).generateQueue(
            tracks = tracks,
            mode = ShuffleMode.PURE,
            nowMs = nowMs
        )

        assertEquals(snapshot, tracks)
        assertEquals(tracks.size, queue.size)
        assertEquals(tracks.map { it.id }.toSet(), queue.map { it.id }.toSet())
        assertEquals(tracks.size, queue.map { it.id }.distinct().size)
    }

    @Test
    fun smartModeAvoidsBackToBackSameArtistWhenAlternativesExist() {
        val tracks = listOf(
            track("a1", "Artist A", "Album 1"),
            track("a2", "Artist A", "Album 2"),
            track("a3", "Artist A", "Album 3"),
            track("b1", "Artist B", "Album 1"),
            track("b2", "Artist B", "Album 2"),
            track("c1", "Artist C", "Album 1"),
            track("c2", "Artist C", "Album 2"),
            track("d1", "Artist D", "Album 1")
        )

        for (seed in 1..50) {
            val queue = SmartShuffleEngine(Random(seed)).generateQueue(
                tracks = tracks,
                mode = ShuffleMode.SMART,
                nowMs = nowMs
            )
            for (i in 1 until queue.size) {
                assertNotEquals(
                    "Back-to-back artist at seed $seed index $i",
                    queue[i - 1].artist,
                    queue[i].artist
                )
            }
        }
    }

    @Test
    fun smartModeDownRanksSkippedAndRecentlyPlayedTracksAcrossSeeds() {
        val oldPlayTimeMs = 30L * 24L * hourMs
        val neutral = (1..5).map { i ->
            track(
                id = "neutral$i",
                artist = "Neutral Artist $i",
                album = "Neutral Album $i",
                playCount = 1,
                lastPlayedAtMs = nowMs - oldPlayTimeMs
            )
        }
        val skipped = track(
            id = "skipped",
            artist = "Skipped Artist",
            album = "Skipped Album",
            playCount = 1,
            skipCount = 20,
            lastPlayedAtMs = nowMs - oldPlayTimeMs
        )
        val recent = track(
            id = "recent",
            artist = "Recent Artist",
            album = "Recent Album",
            playCount = 5,
            lastPlayedAtMs = nowMs - hourMs
        )
        val tracks = neutral + skipped + recent
        val seeds = 1..200

        val neutralAverage = averagePosition(tracks, ShuffleMode.SMART, neutral.map { it.id }.toSet(), seeds)
        val skippedAverage = averagePosition(tracks, ShuffleMode.SMART, setOf(skipped.id), seeds)
        val recentAverage = averagePosition(tracks, ShuffleMode.SMART, setOf(recent.id), seeds)

        assertTrue(
            "Skipped track should average later: $skippedAverage vs $neutralAverage",
            skippedAverage > neutralAverage + 0.25
        )
        assertTrue(
            "Recent track should average later: $recentAverage vs $neutralAverage",
            recentAverage > neutralAverage + 0.5
        )
    }

    @Test
    fun smartModeBoostsFavoriteTracksOnAverage() {
        val favorites = (1..3).map { i ->
            track(id = "fav$i", artist = "Fav Artist $i", album = "Fav Album $i", isFavorite = true)
        }
        val regulars = (1..3).map { i ->
            track(id = "reg$i", artist = "Reg Artist $i", album = "Reg Album $i")
        }
        val tracks = favorites + regulars
        val seeds = 1..200

        val favoriteAverage = averagePosition(tracks, ShuffleMode.SMART, favorites.map { it.id }.toSet(), seeds)
        val regularAverage = averagePosition(tracks, ShuffleMode.SMART, regulars.map { it.id }.toSet(), seeds)

        assertTrue(
            "Favorites should average earlier: $favoriteAverage vs $regularAverage",
            favoriteAverage < regularAverage - 0.2
        )
    }

    @Test
    fun discoveryModeSurfacesUnplayedAndLowPlayTracksBeforeHeavyRotations() {
        val unplayed = (1..3).map { i ->
            track(
                id = "new$i",
                artist = "New Artist $i",
                album = "New Album $i",
                playCount = 0,
                lastPlayedAtMs = null
            )
        }
        val lowPlay = (1..2).map { i ->
            track(
                id = "low$i",
                artist = "Low Artist $i",
                album = "Low Album $i",
                playCount = 1,
                lastPlayedAtMs = nowMs - 10L * 24L * hourMs
            )
        }
        val heavy = (1..3).map { i ->
            track(
                id = "heavy$i",
                artist = "Heavy Artist $i",
                album = "Heavy Album $i",
                playCount = 50,
                lastPlayedAtMs = nowMs - 2L * 24L * hourMs
            )
        }
        val tracks = unplayed + lowPlay + heavy
        val seeds = 1..200

        val unplayedAverage = averagePosition(tracks, ShuffleMode.DISCOVERY, unplayed.map { it.id }.toSet(), seeds)
        val lowPlayAverage = averagePosition(tracks, ShuffleMode.DISCOVERY, lowPlay.map { it.id }.toSet(), seeds)
        val heavyAverage = averagePosition(tracks, ShuffleMode.DISCOVERY, heavy.map { it.id }.toSet(), seeds)

        assertTrue(
            "Unplayed tracks should average earlier: $unplayedAverage vs $heavyAverage",
            unplayedAverage < heavyAverage - 1.0
        )
        assertTrue(
            "Low-play tracks should average earlier: $lowPlayAverage vs $heavyAverage",
            lowPlayAverage < heavyAverage
        )
    }

    @Test
    fun duplicateIdsAreDeduplicatedKeepingFirstOccurrence() {
        val first = track("dup", "First Artist", "First Album", playCount = 1)
        val duplicate = track("dup", "Second Artist", "Second Album", playCount = 99, isFavorite = true)
        val other = track("other", "Other Artist", "Other Album")
        val input = listOf(first, other, duplicate, first)

        for (mode in ShuffleMode.entries) {
            val queue = SmartShuffleEngine(Random(77)).generateQueue(input, mode, nowMs = nowMs)
            assertEquals(2, queue.size)
            assertEquals(2, queue.map { it.id }.distinct().size)
            assertTrue(queue.any { it.id == "dup" && it.artist == "First Artist" && it.album == "First Album" })
            assertFalse(queue.any { it.album == "Second Album" })
        }

        val anchored = SmartShuffleEngine(Random(77)).generateQueue(
            tracks = input,
            mode = ShuffleMode.SMART,
            currentTrackId = "dup",
            nowMs = nowMs
        )
        assertEquals("dup", anchored.first().id)
        assertEquals("First Artist", anchored.first().artist)
        assertEquals(2, anchored.size)
    }

    private fun averagePosition(
        tracks: List<ShuffleTrack>,
        mode: ShuffleMode,
        ids: Set<String>,
        seeds: IntRange
    ): Double {
        var positionSum = 0
        var occurrences = 0
        for (seed in seeds) {
            val queue = SmartShuffleEngine(Random(seed)).generateQueue(
                tracks = tracks,
                mode = mode,
                nowMs = nowMs
            )
            assertEquals(tracks.size, queue.size)
            for ((index, track) in queue.withIndex()) {
                if (track.id in ids) {
                    positionSum += index
                    occurrences++
                }
            }
        }
        assertTrue(occurrences > 0)
        return positionSum.toDouble() / occurrences.toDouble()
    }
}
