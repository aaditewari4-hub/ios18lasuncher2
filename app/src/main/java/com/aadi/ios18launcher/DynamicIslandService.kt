package com.aadi.ios18launcher

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat

class DynamicIslandService : Service() {

    companion object {
        const val ACTION_SHOW_EVENT = "com.aadi.ios18launcher.SHOW_ISLAND_EVENT"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SUBTITLE = "extra_subtitle"
        const val EXTRA_PACKAGE = "extra_package"
        const val EXTRA_BADGE = "extra_badge"
        private const val CHANNEL_ID = "ios18_dynamic_island_channel"
    }

    private var windowManager: WindowManager? = null
    private var islandView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isExpanded = false
    private var activePackage: String? = null
    private val handler = Handler(Looper.getMainLooper())
    private val collapseRunnable = Runnable { collapseIsland() }

    private val eventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_SHOW_EVENT -> {
                    val title = intent.getStringExtra(EXTRA_TITLE) ?: "iOS 18"
                    val subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: ""
                    val pkg = intent.getStringExtra(EXTRA_PACKAGE)
                    val badge = intent.getStringExtra(EXTRA_BADGE) ?: ""
                    expandIsland(title, subtitle, pkg, badge)
                }
                Intent.ACTION_POWER_CONNECTED -> {
                    val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                    val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    expandIsland("Charging", "iOS 18 Fast Charge Active", null, "$pct%")
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        if (Settings.canDrawOverlays(this)) {
            setupIslandOverlay()
        }
        val filter = IntentFilter().apply {
            addAction(ACTION_SHOW_EVENT)
            addAction(Intent.ACTION_POWER_CONNECTED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(eventReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(eventReceiver, filter)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (islandView == null && Settings.canDrawOverlays(this)) {
            setupIslandOverlay()
        }
        if (intent?.action == ACTION_SHOW_EVENT) {
            val title = intent.getStringExtra(EXTRA_TITLE) ?: "iOS 18"
            val subtitle = intent.getStringExtra(EXTRA_SUBTITLE) ?: ""
            val pkg = intent.getStringExtra(EXTRA_PACKAGE)
            val badge = intent.getStringExtra(EXTRA_BADGE) ?: ""
            expandIsland(title, subtitle, pkg, badge)
        }
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Dynamic Island Service",
            NotificationManager.IMPORTANCE_LOW
        )
        manager.createNotificationChannel(channel)
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("iOS 18 Dynamic Island Active")
            .setContentText("Showing live notifications and status")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
        startForeground(1018, notification)
    }

    private fun setupIslandOverlay() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        islandView = LayoutInflater.from(this).inflate(R.layout.view_dynamic_island, null)

        val dp = resources.displayMetrics.density
        layoutParams = WindowManager.LayoutParams(
            (126 * dp).toInt(),
            (34 * dp).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (8 * dp).toInt()
        }

        islandView?.setOnClickListener {
            if (isExpanded) {
                activePackage?.let { pkg ->
                    packageManager.getLaunchIntentForPackage(pkg)?.let { launch ->
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(launch)
                    }
                }
                collapseIsland()
            } else {
                val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                expandIsland("iOS 18 Dynamic Island", "Tap notifications to open", null, "$pct%")
            }
        }

        windowManager?.addView(islandView, layoutParams)
    }

    private fun expandIsland(title: String, subtitle: String, pkg: String?, badge: String) {
        val view = islandView ?: return
        val params = layoutParams ?: return
        activePackage = pkg
        isExpanded = true

        val tvTitle = view.findViewById<TextView>(R.id.tvIslandTitle)
        val tvSubtitle = view.findViewById<TextView>(R.id.tvIslandSubtitle)
        val tvBadge = view.findViewById<TextView>(R.id.tvIslandBadge)
        val ivIcon = view.findViewById<ImageView>(R.id.ivIslandIcon)
        val textBox = view.findViewById<LinearLayout>(R.id.islandTextContainer)

        tvTitle.text = title
        tvSubtitle.text = subtitle
        tvSubtitle.visibility = if (subtitle.isBlank()) View.GONE else View.VISIBLE
        textBox.visibility = View.VISIBLE

        if (badge.isNotBlank()) {
            tvBadge.text = badge
            tvBadge.visibility = View.VISIBLE
        } else {
            tvBadge.visibility = View.GONE
        }

        if (!pkg.isNullOrBlank()) {
            try {
                ivIcon.setImageDrawable(packageManager.getApplicationIcon(pkg))
                ivIcon.visibility = View.VISIBLE
            } catch (_: Exception) {
                ivIcon.visibility = View.GONE
            }
        } else {
            ivIcon.visibility = View.GONE
        }

        val dp = resources.displayMetrics.density
        val targetW = (320 * dp).toInt()
        val targetH = (64 * dp).toInt()
        animatePillSize(params.width, targetW, params.height, targetH)

        handler.removeCallbacks(collapseRunnable)
        handler.postDelayed(collapseRunnable, 4500)
    }

    private fun collapseIsland() {
        val view = islandView ?: return
        val params = layoutParams ?: return
        isExpanded = false
        activePackage = null

        view.findViewById<LinearLayout>(R.id.islandTextContainer).visibility = View.GONE
        view.findViewById<ImageView>(R.id.ivIslandIcon).visibility = View.GONE
        view.findViewById<TextView>(R.id.tvIslandBadge).visibility = View.GONE

        val dp = resources.displayMetrics.density
        animatePillSize(params.width, (126 * dp).toInt(), params.height, (34 * dp).toInt())
    }

    private fun animatePillSize(fromW: Int, toW: Int, fromH: Int, toH: Int) {
        val view = islandView ?: return
        val params = layoutParams ?: return
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320
            interpolator = OvershootInterpolator(0.8f)
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                params.width = (fromW + (toW - fromW) * f).toInt()
                params.height = (fromH + (toH - fromH) * f).toInt()
                try {
                    windowManager?.updateViewLayout(view, params)
                } catch (_: Exception) {
                }
            }
            start()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(collapseRunnable)
        try {
            unregisterReceiver(eventReceiver)
        } catch (_: Exception) {
        }
        try {
            islandView?.let { windowManager?.removeView(it) }
        } catch (_: Exception) {
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
