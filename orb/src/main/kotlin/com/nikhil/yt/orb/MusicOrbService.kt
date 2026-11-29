package com.nikhil.yt.orb

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ComponentName
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.nikhil.yt.MainActivity
import com.nikhil.yt.playback.MusicService

class MusicOrbService : Service() {
    private lateinit var windowManager: WindowManager
    private var orbView: View? = null
    private var expandedView: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var seekBar: SeekBar? = null
    private var titleView: TextView? = null
    private var artistView: TextView? = null
    private var playView: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var downX = 0f
    private var downY = 0f
    private var startX = 0
    private var startY = 0
    private var moved = false

    private val progressUpdate = object : Runnable {
        override fun run() {
            refreshPlayer()
            handler.postDelayed(this, 1000)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) = refreshPlayer()
        override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) = refreshPlayer()
        override fun onPlaybackStateChanged(playbackState: Int) = refreshPlayer()
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        startForegroundCompat()
        connectToPlayer()
        if (Settings.canDrawOverlays(this)) showOrb()
        handler.post(progressUpdate)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (orbView == null && expandedView == null) showOrb()
        return START_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Music orb controls",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Keeps the floating music controls available."
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun startForegroundCompat() {
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Music orb is active")
            .setContentText("Floating playback controls are ready")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun connectToPlayer() {
        val token = SessionToken(this, ComponentName(this, MusicService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    controller = future.get().also { it.addListener(playerListener) }
                    refreshPlayer()
                }
            },
            ContextCompat.getMainExecutor(this),
        )
    }

    private fun showOrb() {
        if (!Settings.canDrawOverlays(this) || orbView != null) return
        val size = dp(66)
        params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(18)
            y = dp(220)
        }
        val orb = TextView(this).apply {
            text = "♫"
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF786BFA.toInt(), 0xFF171B32.toInt(), 0xFF24B8B0.toInt()),
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(dp(2), 0x99FFFFFF.toInt())
            }
            elevation = dp(12).toFloat()
        }
        attachDragHandler(orb)
        orbView = orb
        windowManager.addView(orb, params)
    }

    private fun attachDragHandler(view: View) {
        view.setOnTouchListener { _, event ->
            val layout = params ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = layout.x
                    startY = layout.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (kotlin.math.abs(dx) + kotlin.math.abs(dy) > dp(5)) moved = true
                    layout.x = startX + dx
                    layout.y = startY + dy
                    runCatching { windowManager.updateViewLayout(view, layout) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) toggleExpanded()
                    true
                }
                else -> true
            }
        }
    }

    private fun toggleExpanded() {
        if (expandedView != null) {
            removeExpanded()
            showOrb()
        } else {
            removeOrb()
            showExpanded()
        }
    }

    private fun showExpanded() {
        if (!Settings.canDrawOverlays(this) || expandedView != null) return
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(0xF0181B29.toInt())
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), 0x667F86B5)
            }
            elevation = dp(16).toFloat()
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        titleView = TextView(this).apply { text = "Nothing playing"; textSize = 15f; setTextColor(0xFFFFFFFF.toInt()); setTypeface(null, Typeface.BOLD) }
        artistView = TextView(this).apply { text = "Open Velune to start music"; textSize = 12f; setTextColor(0xFFB7BBD0.toInt()) }
        labels.addView(titleView)
        labels.addView(artistView)
        val close = textButton("×") { toggleExpanded() }
        header.addView(labels)
        header.addView(close)
        card.addView(header)

        seekBar = SeekBar(this).apply {
            max = 1000
            progress = 0
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {}
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {
                    val duration = controller?.duration ?: 0L
                    if (duration > 0) controller?.seekTo(duration * (bar?.progress ?: 0) / 1000)
                }
            })
        }
        card.addView(seekBar, LinearLayout.LayoutParams(-1, dp(32)))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        controls.addView(textButton("|◀") { controller?.seekToPreviousMediaItem() })
        playView = textButton("▶") {
            controller?.let { if (it.isPlaying) it.pause() else it.play() }
            refreshPlayer()
        }
        controls.addView(playView)
        controls.addView(textButton("▶|") { controller?.seekToNextMediaItem() })
        controls.addView(textButton("OPEN") {
            startActivity(Intent(this@MusicOrbService, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        })
        card.addView(controls)
        val expandedParams = WindowManager.LayoutParams(
            dp(300),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = params?.x ?: dp(18)
            y = params?.y ?: dp(220)
        }
        expandedView = card
        params = expandedParams
        attachDragHandler(card)
        windowManager.addView(card, expandedParams)
        refreshPlayer()
    }

    private fun textButton(label: String, action: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(dp(9), dp(8), dp(9), dp(8))
            setOnClickListener { action() }
        }

    private fun refreshPlayer() {
        val player = controller ?: return
        titleView?.text = player.mediaMetadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Nothing playing"
        artistView?.text = player.mediaMetadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Velune Music"
        playView?.text = if (player.isPlaying) "Ⅱ" else "▶"
        val duration = player.duration
        if (duration > 0 && duration != androidx.media3.common.C.TIME_UNSET) {
            seekBar?.progress = (player.currentPosition * 1000 / duration).toInt().coerceIn(0, 1000)
        } else {
            seekBar?.progress = 0
        }
    }

    private fun removeOrb() {
        orbView?.let { runCatching { windowManager.removeView(it) } }
        orbView = null
    }

    private fun removeExpanded() {
        expandedView?.let { runCatching { windowManager.removeView(it) } }
        expandedView = null
        seekBar = null
        titleView = null
        artistView = null
        playView = null
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacks(progressUpdate)
        removeOrb()
        removeExpanded()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "music_orb_controls"
        private const val NOTIFICATION_ID = 9127
    }
}
