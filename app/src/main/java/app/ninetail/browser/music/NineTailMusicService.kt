/*
 * 9tail music playback service.
 *
 * Adapted for 9tail from the Velune online music architecture.
 * Original upstream project: https://github.com/nikhilvishwakarma00/Velune
 * Upstream author: Nikhil Vishwakarma; GPL-3.0.
 * Modified for 9tail on 2026-11-28.
 *
 * Online streaming only. No offline downloads, cache, or audio export.
 */
package app.ninetail.browser.music

import android.content.Intent
import android.os.IBinder
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors

class NineTailMusicService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private var session: MediaSession? = null
    private val resolver = Executors.newSingleThreadExecutor()
    private var queue = JSONArray()
    private var queueIndex = 0

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this).build().apply {
            setHandleAudioBecomingNoisy(true)
            repeatMode = Player.REPEAT_MODE_OFF
        }
        session = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_PLAY_QUEUE -> {
                val raw = intent.getStringExtra(EXTRA_QUEUE)
                queue = try { JSONArray(raw ?: "[]") } catch (_: Exception) { JSONArray() }
                queueIndex = intent.getIntExtra(EXTRA_INDEX, 0).coerceIn(0, (queue.length() - 1).coerceAtLeast(0))
                playCurrent()
            }
            ACTION_NEXT -> {
                if (queueIndex + 1 < queue.length()) { queueIndex++; playCurrent() }
            }
            ACTION_PREVIOUS -> {
                if (queueIndex > 0) { queueIndex--; playCurrent() }
            }
            ACTION_TOGGLE -> if (::player.isInitialized) {
                if (player.isPlaying) player.pause() else player.play()
            }
            ACTION_STOP -> {
                if (::player.isInitialized) player.stop()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun playCurrent() {
        if (queue.length() == 0) return
        val item = queue.optJSONObject(queueIndex) ?: return
        val videoId = item.optString("id")
        if (videoId.isBlank()) return
        player.pause()
        resolver.execute {
            try {
                val streamUrl = resolveAudioUrl(videoId)
                val metadata = MediaMetadata.Builder()
                    .setTitle(item.optString("title", "Unknown track"))
                    .setArtist(item.optString("artist", ""))
                    .setArtworkUri(android.net.Uri.parse(item.optString("thumbnail", "")))
                    .build()
                runOnMain {
                    val media = MediaItem.Builder()
                        .setMediaId(videoId)
                        .setUri(streamUrl)
                        .setMediaMetadata(metadata)
                        .build()
                    player.setMediaItem(media)
                    player.prepare()
                    player.playWhenReady = true
                }
            } catch (error: Exception) {
                android.util.Log.e(TAG, "Unable to resolve an online stream for $videoId", error)
                runOnMain {
                    player.stop()
                    player.clearMediaItems()
                }
            }
        }
    }

    /*
     * Use the public WEB_REMIX player response and only accept formats carrying a
     * direct URL. Signature-cipher-only formats are deliberately not transformed.
     */
    private fun resolveAudioUrl(videoId: String): String {
        val endpoint = URL("https://music.youtube.com/youtubei/v1/player?prettyPrint=false")
        val connection = endpoint.openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 12000
            connection.readTimeout = 15000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("X-YouTube-Client-Name", "67")
            connection.setRequestProperty("X-YouTube-Client-Version", CLIENT_VERSION)
            connection.setRequestProperty("Origin", "https://music.youtube.com")
            connection.setRequestProperty("Referer", "https://music.youtube.com/")
            connection.setRequestProperty("User-Agent", USER_AGENT)
            val payload = JSONObject()
                .put("context", JSONObject().put("client", JSONObject()
                    .put("clientName", "WEB_REMIX")
                    .put("clientVersion", CLIENT_VERSION)
                    .put("hl", "en")
                    .put("gl", "IN")))
                .put("videoId", videoId)
                .toString().toByteArray(StandardCharsets.UTF_8)
            connection.outputStream.use { it.write(payload) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) error("Music stream request returned HTTP $code")
            val formats = JSONObject(response).optJSONObject("streamingData")
                ?.optJSONArray("adaptiveFormats") ?: error("No adaptive audio formats were returned")
            var bestUrl: String? = null
            var bestBitrate = -1
            for (i in 0 until formats.length()) {
                val format = formats.optJSONObject(i) ?: continue
                if (!format.optString("mimeType").startsWith("audio/")) continue
                val direct = format.optString("url")
                if (direct.isBlank() || direct == "null") continue
                val bitrate = format.optInt("bitrate", 0)
                if (bitrate > bestBitrate) { bestBitrate = bitrate; bestUrl = direct }
            }
            return bestUrl ?: error("No directly playable audio format is available for this track")
        } finally {
            connection.disconnect()
        }
    }

    private fun runOnMain(action: () -> Unit) {
        android.os.Handler(mainLooper).post(action)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.isPlaying) stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        session?.release()
        session = null
        if (::player.isInitialized) player.release()
        resolver.shutdownNow()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PLAY_QUEUE = "app.ninetail.music.PLAY_QUEUE"
        const val ACTION_NEXT = "app.ninetail.music.NEXT"
        const val ACTION_PREVIOUS = "app.ninetail.music.PREVIOUS"
        const val ACTION_TOGGLE = "app.ninetail.music.TOGGLE"
        const val ACTION_STOP = "app.ninetail.music.STOP"
        const val EXTRA_QUEUE = "queue_json"
        const val EXTRA_INDEX = "queue_index"
        private const val TAG = "NineTailMusic"
        private const val CLIENT_VERSION = "1.20260114.01.00"
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"
    }
}
