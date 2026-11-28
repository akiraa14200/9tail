/*
 * 9tail online music playback service.
 *
 * Playback resolution adapted from Velune by Nikhil Vishwakarma:
 * https://github.com/nikhilvishwakarma00/Velune
 * Velune is licensed under GPL-3.0. Preserve this notice in redistributions.
 * 9tail modifications: multi-client stream resolution, signature/throttle
 * deciphering, and matching media request headers.
 *
 * Online streaming only. No offline downloads or audio export.
 */
package app.ninetail.browser.music

import android.content.Intent
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import okhttp3.OkHttpClient
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request as OkRequest
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager
import java.net.Proxy
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class NineTailMusicService : MediaSessionService() {
    private lateinit var player: ExoPlayer
    private var session: MediaSession? = null
    private val resolver = Executors.newSingleThreadExecutor()
    private val streamHttp by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request()
                val client = request.url.queryParameter("c").orEmpty()
                val builder = request.newBuilder()
                // Preserve the explicitly selected User-Agent on player API calls.
                // Only stream URLs carry the c= client marker used for media headers.
                if (client.isNotBlank()) builder.header("User-Agent", userAgentFor(client))
                when (client.uppercase()) {
                    "WEB_REMIX", "WEB", "WEB_CREATOR" -> {
                        builder.header("Origin", MUSIC_ORIGIN)
                        builder.header("Referer", "$MUSIC_ORIGIN/")
                    }
                    "TVHTML5", "TVHTML5_SIMPLY_EMBEDDED_PLAYER" -> {
                        builder.header("Origin", "https://www.youtube.com")
                        builder.header("Referer", "https://www.youtube.com/tv")
                    }
                }
                chain.proceed(builder.build())
            }.build()
    }
    private val queue = mutableListOf<JSONObject>()
    private var queueIndex = 0
    @Volatile private var requestToken = 0

    override fun onCreate() {
        super.onCreate()
        initializeNewPipe()
        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(OkHttpDataSource.Factory(streamHttp))
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .build().apply {
                setHandleAudioBecomingNoisy(true)
                repeatMode = Player.REPEAT_MODE_OFF
            }
        session = MediaSession.Builder(this, player).build()
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                android.util.Log.e(TAG, "Media3 playback failed: code=${error.errorCodeName}", error)
            }
            override fun onPlaybackStateChanged(playbackState: Int) {
                android.util.Log.i(TAG, "Playback state changed: $playbackState")
            }
        })
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_PLAY_QUEUE -> {
                val parsed = runCatching { org.json.JSONArray(intent.getStringExtra(EXTRA_QUEUE) ?: "[]") }
                    .getOrDefault(org.json.JSONArray())
                synchronized(queue) {
                    queue.clear()
                    for (i in 0 until parsed.length()) parsed.optJSONObject(i)?.let(queue::add)
                    queueIndex = intent.getIntExtra(EXTRA_INDEX, 0).coerceIn(0, (queue.size - 1).coerceAtLeast(0))
                }
                playCurrent()
            }
            ACTION_NEXT -> synchronized(queue) {
                if (queueIndex + 1 < queue.size) { queueIndex++; playCurrent() }
            }
            ACTION_PREVIOUS -> synchronized(queue) {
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
        val item = synchronized(queue) { queue.getOrNull(queueIndex)?.let { JSONObject(it.toString()) } } ?: return
        val videoId = item.optString("id")
        if (videoId.isBlank()) return
        val token = ++requestToken
        player.pause()
        resolver.execute {
            try {
                val resolved = resolveAudio(videoId)
                val metadata = MediaMetadata.Builder()
                    .setTitle(item.optString("title", "Unknown track"))
                    .setArtist(item.optString("artist", ""))
                    .setArtworkUri(item.optString("thumbnail").takeIf { it.startsWith("https://") }?.let(Uri::parse))
                    .build()
                android.os.Handler(mainLooper).post {
                    if (token != requestToken) return@post
                    val media = MediaItem.Builder()
                        .setMediaId(videoId)
                        .setUri(resolved.url)
                        .setMediaMetadata(metadata)
                        .build()
                    player.setMediaItem(media)
                    player.prepare()
                    player.playWhenReady = true
                    player.play()
                    android.util.Log.i(TAG, "Resolved audio for $videoId using ${resolved.client}")
                }
            } catch (error: Exception) {
                android.util.Log.e(TAG, "Unable to resolve playable stream for $videoId", error)
                android.os.Handler(mainLooper).post {
                    if (token == requestToken) {
                        if (::player.isInitialized) {
                            player.pause()
                            player.clearMediaItems()
                        }
                        android.widget.Toast.makeText(
                            this,
                            "Couldn't play this track: ${error.message ?: "stream unavailable"}",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    private data class ResolvedStream(val url: String, val client: String)

    /*
     * Mirrors Velune's YTPlayerUtils flow: request player data, examine multiple
     * client responses, select a real audio format, resolve ciphered signatures
     * and n-parameter throttling before handing the URL to Media3.
     */
    private fun resolveAudio(videoId: String): ResolvedStream {
        val signatureTimestamp = runCatching {
            YoutubeJavaScriptPlayerManager.getSignatureTimestamp(videoId)
        }.getOrNull()
        val clients = listOf(
            Client("WEB_REMIX", "1.20260114.01.00", "67", WEB_UA, true),
            Client("IOS", "19.29.1", "5", IOS_UA, false),
            Client("ANDROID_MUSIC", "7.27.52", "21", ANDROID_MUSIC_UA, true),
            Client("ANDROID", "21.10.38", "3", ANDROID_UA, true),
            Client("TVHTML5_SIMPLY_EMBEDDED_PLAYER", "2.0", "85", TV_UA, false)
        )
        var lastError: Throwable? = null
        for (client in clients) {
            try {
                val body = JSONObject()
                    .put("context", JSONObject().put("client", JSONObject()
                        .put("clientName", client.name)
                        .put("clientVersion", client.version)
                        .put("hl", "en")
                        .put("gl", "IN")))
                    .put("videoId", videoId)
                if (client.signatureTimestamp && signatureTimestamp != null) {
                    body.put("playbackContext", JSONObject().put(
                        "contentPlaybackContext",
                        JSONObject().put("signatureTimestamp", signatureTimestamp)
                    ))
                }
                val request = OkRequest.Builder()
                    .url("$MUSIC_ORIGIN/youtubei/v1/player?prettyPrint=false")
                    .post(body.toString().toRequestBody(JSON_TYPE))
                    .header("X-YouTube-Client-Name", client.id)
                    .header("X-YouTube-Client-Version", client.version)
                    .header("Origin", MUSIC_ORIGIN)
                    .header("Referer", "$MUSIC_ORIGIN/")
                    .header("User-Agent", client.userAgent)
                    .build()
                val response = streamHttp.newCall(request).execute()
                val json = response.use {
                    val raw = it.body?.string().orEmpty()
                    if (!it.isSuccessful) error("Player API HTTP ${it.code}: ${raw.take(180)}")
                    JSONObject(raw)
                }
                val status = json.optJSONObject("playabilityStatus")
                if (status?.optString("status") != "OK") {
                    error(status?.optString("reason")?.takeIf(String::isNotBlank) ?: "Track is not playable for ${client.name}")
                }
                val formats = json.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats")
                    ?: error("No audio formats from ${client.name}")
                val candidates = mutableListOf<Pair<Int, String>>()
                for (i in 0 until formats.length()) {
                    val format = formats.optJSONObject(i) ?: continue
                    if (!format.optString("mimeType").startsWith("audio/")) continue
                    val resolvedUrl = resolveFormatUrl(format, videoId) ?: continue
                    candidates += format.optInt("bitrate", 0) to resolvedUrl
                }
                val chosen = candidates.maxByOrNull { it.first }
                    ?: error("No decipherable audio format from ${client.name}")
                validateStream(chosen.second, client.userAgent)
                return ResolvedStream(chosen.second, client.name)
            } catch (error: Exception) {
                lastError = error
                android.util.Log.w(TAG, "Stream client ${client.name} failed: ${error.message}")
            }
        }
        throw IllegalStateException(lastError?.message ?: "All supported stream clients failed", lastError)
    }

    private fun resolveFormatUrl(format: JSONObject, videoId: String): String? {
        val direct = format.optString("url").takeIf { it.isNotBlank() && it != "null" }
        val rawUrl = if (direct != null) direct else {
            val cipher = format.optString("signatureCipher").ifBlank { format.optString("cipher") }
            if (cipher.isBlank()) return null
            val cipherUri = Uri.parse("https://placeholder.invalid/?$cipher")
            val sourceUrl = cipherUri.getQueryParameter("url") ?: return null
            val signature = cipherUri.getQueryParameter("s") ?: return null
            val signatureKey = cipherUri.getQueryParameter("sp").orEmpty().ifBlank { "signature" }
            val decoded = YoutubeJavaScriptPlayerManager.deobfuscateSignature(videoId, signature)
            Uri.parse(sourceUrl).buildUpon().appendQueryParameter(signatureKey, decoded).build().toString()
        }
        return runCatching {
            YoutubeJavaScriptPlayerManager.getUrlWithThrottlingParameterDeobfuscated(videoId, rawUrl)
        }.getOrElse {
            android.util.Log.w(TAG, "n-parameter decipher failed; trying signature-resolved URL", it)
            rawUrl
        }
    }

    private fun validateStream(url: String, userAgent: String) {
        val request = OkRequest.Builder().url(url).get()
            .header("User-Agent", userAgent)
            .header("Range", "bytes=0-0")
            .apply {
                val client = Uri.parse(url).getQueryParameter("c").orEmpty()
                if (client.equals("WEB_REMIX", true) || client.equals("WEB", true)) {
                    header("Origin", MUSIC_ORIGIN)
                    header("Referer", "$MUSIC_ORIGIN/")
                }
            }.build()
        streamHttp.newCall(request).execute().use {
            if (it.code !in 200..399 && it.code != 416) error("Stream URL validation HTTP ${it.code}")
        }
    }

    private fun initializeNewPipe() {
        if (newPipeInitialized) return
        synchronized(NineTailMusicService::class.java) {
            if (newPipeInitialized) return
            NewPipe.init(object : Downloader() {
                private val client = OkHttpClient.Builder()
                    .retryOnConnectionFailure(true)
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .build()
                override fun execute(request: Request): Response {
                    val builder = OkRequest.Builder().url(request.url()).method(
                        request.httpMethod(),
                        request.dataToSend()?.toRequestBody()
                    )
                    request.headers().forEach { (name, values) ->
                        builder.removeHeader(name)
                        values.forEach { value -> builder.addHeader(name, value) }
                    }
                    if (request.headers().keys.none { it.equals("User-Agent", true) }) {
                        builder.header("User-Agent", WEB_UA)
                    }
                    client.newCall(builder.build()).execute().use { response ->
                        if (response.code == 429) throw java.io.IOException("YouTube requested a temporary retry")
                        val responseBody = response.body?.string().orEmpty()
                        return Response(
                            response.code, response.message,
                            response.headers.toMultimap(), responseBody,
                            response.request.url.toString()
                        )
                    }
                }
            })
            newPipeInitialized = true
        }
    }

    private fun userAgentFor(client: String): String = when (client.uppercase()) {
        "WEB_REMIX", "WEB", "WEB_CREATOR" -> WEB_UA
        "IOS", "IOS_MUSIC" -> IOS_UA
        "ANDROID_MUSIC" -> ANDROID_MUSIC_UA
        "ANDROID" -> ANDROID_UA
        "TVHTML5", "TVHTML5_SIMPLY_EMBEDDED_PLAYER" -> TV_UA
        else -> WEB_UA
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.isPlaying) stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        requestToken++
        session?.release()
        session = null
        if (::player.isInitialized) player.release()
        resolver.shutdownNow()
        super.onDestroy()
    }

    private data class Client(
        val name: String, val version: String, val id: String,
        val userAgent: String, val signatureTimestamp: Boolean
    )

    companion object {
        const val ACTION_PLAY_QUEUE = "app.ninetail.music.PLAY_QUEUE"
        const val ACTION_NEXT = "app.ninetail.music.NEXT"
        const val ACTION_PREVIOUS = "app.ninetail.music.PREVIOUS"
        const val ACTION_TOGGLE = "app.ninetail.music.TOGGLE"
        const val ACTION_STOP = "app.ninetail.music.STOP"
        const val EXTRA_QUEUE = "queue_json"
        const val EXTRA_INDEX = "queue_index"
        private const val TAG = "NineTailMusic"
        private const val MUSIC_ORIGIN = "https://music.youtube.com"
        private const val WEB_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"
        private const val IOS_UA = "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)"
        private const val ANDROID_MUSIC_UA = "com.google.android.apps.youtube.music/7.27.52 (Linux; U; Android 15; en_US; Pixel 9 Pro; Build/AP4A.250205.002; Cronet/132.0.6834.79) gzip"
        private const val ANDROID_UA = "com.google.android.youtube/21.10.38 (Linux; U; Android 15; en_US; Pixel 9 Pro; Build/AP4A.250205.002; Cronet/132.0.6834.79) gzip"
        private const val TV_UA = "Mozilla/5.0 (PlayStation; PlayStation 4/12.02) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/15.4 Safari/605.1.15"
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
        @Volatile private var newPipeInitialized = false
    }
}
