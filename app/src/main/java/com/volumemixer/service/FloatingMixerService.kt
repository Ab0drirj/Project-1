package com.volumemixer.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.*
import android.widget.ImageButton
import androidx.core.app.NotificationCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.volumemixer.R
import com.volumemixer.model.ActiveApp
import com.volumemixer.ui.AppVolumeAdapter
import com.volumemixer.ui.MainActivity
import com.volumemixer.utils.AudioMonitor
import com.volumemixer.utils.VolumeController

class FloatingMixerService : Service() {

    private lateinit var windowManager: WindowManager
    private var floatingView: View? = null
    private lateinit var audioMonitor: AudioMonitor
    private lateinit var volumeController: VolumeController
    private lateinit var adapter: AppVolumeAdapter

    // Layout params for the draggable floating window
    private val layoutParams by lazy {
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 160
        }
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    override fun onCreate() {
        super.onCreate()
        windowManager    = getSystemService(WINDOW_SERVICE) as WindowManager
        audioMonitor     = AudioMonitor(this)
        volumeController = VolumeController(this)
        startForegroundWithNotification()
        inflateFloatingPanel()
        startAudioMonitoring()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SHOW -> floatingView?.visibility = View.VISIBLE
            ACTION_HIDE -> floatingView?.visibility = View.GONE
            ACTION_STOP -> stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        audioMonitor.stopMonitoring()
        floatingView?.let { windowManager.removeView(it) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ── Floating Panel ────────────────────────────────────────────────────────

    private fun inflateFloatingPanel() {
        floatingView = LayoutInflater.from(this).inflate(R.layout.floating_mixer_panel, null)

        // RecyclerView
        val recycler = floatingView!!.findViewById<RecyclerView>(R.id.rvApps)
        adapter = AppVolumeAdapter(
            onVolumeChanged = { app, percent -> applyVolume(app, percent) },
            onMuteToggled   = { app, muted   -> applyMute(app, muted) }
        )
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        // Close / minimise button
        floatingView!!.findViewById<ImageButton>(R.id.btnClose)
            .setOnClickListener { floatingView?.visibility = View.GONE }

        // Drag support
        makeDraggable(floatingView!!)

        windowManager.addView(floatingView, layoutParams)
    }

    private fun startAudioMonitoring() {
        audioMonitor.startMonitoring { apps ->
            // Post to main thread (callback is already on main handler but be safe)
            floatingView?.post {
                adapter.submitList(apps.toList())
                updateEmptyState(apps)
            }
        }
    }

    private fun applyVolume(app: ActiveApp, percent: Int) {
        app.volumePercent = percent
        volumeController.setVolume(app.streamType, percent)
    }

    private fun applyMute(app: ActiveApp, muted: Boolean) {
        app.isMuted = muted
        volumeController.setMute(app.streamType, muted)
    }

    private fun updateEmptyState(apps: List<ActiveApp>) {
        val emptyView = floatingView?.findViewById<View>(R.id.tvEmpty)
        val recycler  = floatingView?.findViewById<View>(R.id.rvApps)
        if (apps.isEmpty()) {
            emptyView?.visibility = View.VISIBLE
            recycler?.visibility  = View.GONE
        } else {
            emptyView?.visibility = View.GONE
            recycler?.visibility  = View.VISIBLE
        }
    }

    // ── Drag support ──────────────────────────────────────────────────────────

    private fun makeDraggable(view: View) {
        var initialX = 0; var initialY = 0
        var touchX = 0f;  var touchY = 0f

        view.findViewById<View>(R.id.dragHandle).setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = layoutParams.x; initialY = layoutParams.y
                    touchX = event.rawX;       touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    layoutParams.x = initialX + (touchX - event.rawX).toInt()
                    layoutParams.y = initialY + (event.rawY - touchY).toInt()
                    windowManager.updateViewLayout(view, layoutParams)
                    true
                }
                else -> false
            }
        }
    }

    // ── Foreground Notification ───────────────────────────────────────────────

    private fun startForegroundWithNotification() {
        val channelId = "volume_mixer_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "Volume Mixer", NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Controls the floating volume mixer panel" }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        val showIntent  = PendingIntent.getService(this, 0,
            Intent(this, FloatingMixerService::class.java).setAction(ACTION_SHOW),
            PendingIntent.FLAG_IMMUTABLE)
        val stopIntent  = PendingIntent.getService(this, 1,
            Intent(this, FloatingMixerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE)
        val openIntent  = PendingIntent.getActivity(this, 2,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Volume Mixer Active")
            .setContentText("Tap to open the mixer panel")
            .setSmallIcon(R.drawable.ic_mixer_notification)
            .setContentIntent(showIntent)
            .addAction(0, "Open Panel", showIntent)
            .addAction(0, "Stop", stopIntent)
            .setOngoing(true)
            .build()

        startForeground(NOTIFICATION_ID, notification)
    }

    companion object {
        const val ACTION_SHOW = "ACTION_SHOW"
        const val ACTION_HIDE = "ACTION_HIDE"
        const val ACTION_STOP = "ACTION_STOP"
        const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, FloatingMixerService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                context.startForegroundService(intent)
            else
                context.startService(intent)
        }
    }
}
