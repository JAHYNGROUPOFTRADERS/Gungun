package com.gungun.music.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.gungun.music.MainActivity
import java.util.concurrent.ConcurrentHashMap

class GungunPlaybackService : MediaSessionService() {

    companion object {
        private const val CHROME_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        private val streamHeaders = ConcurrentHashMap<String, Map<String, String>>()

        fun putStreamHeaders(url: String, headers: Map<String, String>) {
            // Keep map bounded so memory stays lean across long listening sessions
            if (streamHeaders.size > 64) {
                streamHeaders.clear()
            }
            val normalized = LinkedHashMap<String, String>()
            headers.forEach { (k, v) ->
                if (k.isNotBlank() && v.isNotBlank()) {
                    normalized[k] = v
                }
            }
            val lowerUrl = url.lowercase()
            if (lowerUrl.contains("googlevideo.com") || lowerUrl.contains("youtube.com")) {
                if (normalized.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                    normalized["User-Agent"] = CHROME_USER_AGENT
                }
                if (normalized.keys.none { it.equals("Origin", ignoreCase = true) }) {
                    normalized["Origin"] = "https://music.youtube.com"
                }
                if (normalized.keys.none { it.equals("Referer", ignoreCase = true) }) {
                    normalized["Referer"] = "https://music.youtube.com/"
                }
                if (normalized.keys.none { it.equals("Accept", ignoreCase = true) }) {
                    normalized["Accept"] = "*/*"
                }
            }
            if (normalized.isNotEmpty()) {
                streamHeaders[url] = normalized
            }
        }
    }

    private var mediaSession: MediaSession? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        // Browser-compatible UA + per-stream headers so YouTube/CDN sources don't reject with HTTP 403
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(CHROME_USER_AGENT)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(20_000)
            .setAllowCrossProtocolRedirects(true)

        val baseDataSourceFactory = DefaultDataSource.Factory(this, httpDataSourceFactory)
        val resolvingDataSourceFactory = ResolvingDataSource.Factory(baseDataSourceFactory) { dataSpec: DataSpec ->
            val uriStr = dataSpec.uri.toString()
            val headers = streamHeaders[uriStr]
            if (!headers.isNullOrEmpty()) {
                dataSpec.withRequestHeaders(headers)
            } else if (uriStr.contains("googlevideo.com", ignoreCase = true)) {
                dataSpec.withRequestHeaders(
                    mapOf(
                        "User-Agent" to CHROME_USER_AGENT,
                        "Origin" to "https://music.youtube.com",
                        "Referer" to "https://music.youtube.com/",
                        "Accept" to "*/*"
                    )
                )
            } else {
                dataSpec
            }
        }
        val mediaSourceFactory = DefaultMediaSourceFactory(resolvingDataSourceFactory)

        // Start playback after ~600ms of audio buffer instead of ExoPlayer's 2.5s default
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 50_000,
                /* bufferForPlaybackMs = */ 600,
                /* bufferForPlaybackAfterRebufferMs = */ 1_500
            )
            .build()

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
