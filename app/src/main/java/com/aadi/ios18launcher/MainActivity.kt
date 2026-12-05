package com.aadi.ios18launcher

import android.app.ActivityOptions
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.WindowInsetsController
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var appsViewPager: ViewPager2
    private lateinit var dotsContainer: LinearLayout
    private lateinit var dockContainer: LinearLayout
    private lateinit var searchOverlay: LinearLayout
    private lateinit var setupOverlay: FrameLayout
    private lateinit var etSearchApps: EditText
    private lateinit var rvSearchResults: RecyclerView
    private lateinit var tvWidgetDay: TextView
    private lateinit var tvWidgetTime: TextView
    private lateinit var tvWidgetDate: TextView
    private lateinit var tvBatteryPercent: TextView

    private var allApps: List<AppInfo> = emptyList()
    private lateinit var searchAdapter: AppGridAdapter

    private val timeBatteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            updateClockAndBattery()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        configureSystemBars()
        bindViews()
        setupListeners()
        loadInstalledApps()
        updateClockAndBattery()
        startDynamicIslandIfAllowed()
    }

    private fun configureSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            window.insetsController?.setSystemBarsAppearance(
                0,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
            )
        }
    }

    private fun bindViews() {
        appsViewPager = findViewById(R.id.appsViewPager)
        dotsContainer = findViewById(R.id.dotsContainer)
        dockContainer = findViewById(R.id.dockContainer)
        searchOverlay = findViewById(R.id.searchOverlay)
        setupOverlay = findViewById(R.id.setupOverlay)
        etSearchApps = findViewById(R.id.etSearchApps)
        rvSearchResults = findViewById(R.id.rvSearchResults)
        tvWidgetDay = findViewById(R.id.tvWidgetDay)
        tvWidgetTime = findViewById(R.id.tvWidgetTime)
        tvWidgetDate = findViewById(R.id.tvWidgetDate)
        tvBatteryPercent = findViewById(R.id.tvBatteryPercent)

        rvSearchResults.layoutManager = GridLayoutManager(this, 4)
        searchAdapter = AppGridAdapter(emptyList(), true) { app, view ->
            searchOverlay.visibility = View.GONE
            launchAppWithIOSAnimation(app, view)
        }
        rvSearchResults.adapter = searchAdapter
    }

    private fun setupListeners() {
        findViewById<View>(R.id.statusWidget).setOnClickListener {
            setupOverlay.visibility = View.VISIBLE
        }

        findViewById<View>(R.id.btnSearchPill).setOnClickListener {
            searchOverlay.visibility = View.VISIBLE
            etSearchApps.setText("")
            searchAdapter.updateApps(allApps)
            etSearchApps.requestFocus()
        }

        findViewById<View>(R.id.btnCloseSearch).setOnClickListener {
            searchOverlay.visibility = View.GONE
        }

        etSearchApps.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s?.toString()?.trim().orEmpty()
                val filtered = if (query.isEmpty()) allApps else {
                    allApps.filter { it.label.contains(query, ignoreCase = true) }
                }
                searchAdapter.updateApps(filtered)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        findViewById<View>(R.id.btnSetDefaultHome).setOnClickListener {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        }

        findViewById<View>(R.id.btnEnableOverlay).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                startDynamicIslandIfAllowed()
                Toast.makeText(this, "Dynamic Island is already active!", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<View>(R.id.btnEnableNotifications).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        findViewById<View>(R.id.btnApplyWallpaper).setOnClickListener {
            applyIOS18Wallpaper()
        }

        findViewById<View>(R.id.btnTestMessage).setOnClickListener {
            triggerIslandDemo("WhatsApp", "New iOS 18 Dynamic Message!", "NOW")
        }

        findViewById<View>(R.id.btnTestHotspot).setOnClickListener {
            triggerIslandDemo("Personal Hotspot", "1 Device Connected", "LIVE")
        }

        findViewById<View>(R.id.btnTestCharging).setOnClickListener {
            triggerIslandDemo("Charging", "iOS 18 Fast Charge", "88%")
        }

        findViewById<View>(R.id.btnCloseSetup).setOnClickListener {
            setupOverlay.visibility = View.GONE
        }
    }

    private fun triggerIslandDemo(title: String, subtitle: String, badge: String) {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Please enable Dynamic Island Overlay first", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(this, DynamicIslandService::class.java).apply {
            action = DynamicIslandService.ACTION_SHOW_EVENT
            putExtra(DynamicIslandService.EXTRA_TITLE, title)
            putExtra(DynamicIslandService.EXTRA_SUBTITLE, subtitle)
            putExtra(DynamicIslandService.EXTRA_BADGE, badge)
        }
        ContextCompat.startForegroundService(this, intent)
    }

    private fun startDynamicIslandIfAllowed() {
        if (Settings.canDrawOverlays(this)) {
            val intent = Intent(this, DynamicIslandService::class.java)
            ContextCompat.startForegroundService(this, intent)
        }
    }

    private fun loadInstalledApps() {
        val pm = packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
        allApps = resolveInfos
            .filter { it.activityInfo.packageName != packageName }
            .map { info ->
                AppInfo(
                    label = info.loadLabel(pm).toString(),
                    packageName = info.activityInfo.packageName,
                    icon = info.loadIcon(pm)
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }

        setupDock(allApps)

        val pages = if (allApps.isEmpty()) listOf(emptyList()) else allApps.chunked(16)
        appsViewPager.adapter = AppsPagerAdapter(pages) { app, view ->
            launchAppWithIOSAnimation(app, view)
        }
        setupDots(pages.size)
        appsViewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updateDots(position)
            }
        })
    }

    private fun setupDock(apps: List<AppInfo>) {
        dockContainer.removeAllViews()
        val preferredKeywords = listOf("dialer", "phone", "messaging", "whatsapp", "chrome", "browser", "camera")
        val dockApps = mutableListOf<AppInfo>()

        for (keyword in preferredKeywords) {
            if (dockApps.size >= 4) break
            val match = apps.firstOrNull { app ->
                (app.packageName.contains(keyword, true) || app.label.contains(keyword, true)) &&
                    dockApps.none { it.packageName == app.packageName }
            }
            if (match != null) dockApps.add(match)
        }
        for (app in apps) {
            if (dockApps.size >= 4) break
            if (dockApps.none { it.packageName == app.packageName }) {
                dockApps.add(app)
            }
        }

        val inflater = LayoutInflater.from(this)
        for (app in dockApps) {
            val itemView = inflater.inflate(R.layout.item_app_icon, dockContainer, false)
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            itemView.layoutParams = lp
            itemView.findViewById<ImageView>(R.id.ivAppIcon).setImageDrawable(app.icon)
            itemView.findViewById<TextView>(R.id.tvAppLabel).visibility = View.GONE
            itemView.setOnClickListener { view ->
                launchAppWithIOSAnimation(app, view)
            }
            dockContainer.addView(itemView)
        }
    }

    private fun setupDots(count: Int) {
        dotsContainer.removeAllViews()
        val dp = resources.displayMetrics.density
        for (i in 0 until count) {
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams((7 * dp).toInt(), (7 * dp).toInt()).apply {
                    marginStart = (4 * dp).toInt()
                    marginEnd = (4 * dp).toInt()
                }
                setBackgroundResource(if (i == 0) R.drawable.dot_active else R.drawable.dot_inactive)
            }
            dotsContainer.addView(dot)
        }
    }

    private fun updateDots(selected: Int) {
        for (i in 0 until dotsContainer.childCount) {
            dotsContainer.getChildAt(i)
                .setBackgroundResource(if (i == selected) R.drawable.dot_active else R.drawable.dot_inactive)
        }
    }

    private fun launchAppWithIOSAnimation(app: AppInfo, sourceView: View) {
        val launchIntent = packageManager.getLaunchIntentForPackage(app.packageName) ?: return
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val options = ActivityOptions.makeCustomAnimation(
            this,
            R.anim.ios_app_open_enter,
            R.anim.ios_app_open_exit
        )
        startActivity(launchIntent, options.toBundle())
    }

    private fun applyIOS18Wallpaper() {
        try {
            val drawable = ContextCompat.getDrawable(this, R.drawable.ios18_wallpaper) ?: return
            val bitmap = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            val wm = WallpaperManager.getInstance(this)
            wm.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
            Toast.makeText(this, "iOS 18 Wallpaper applied to Home & Lock Screen!", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Could not set wallpaper: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateClockAndBattery() {
        val now = Date()
        tvWidgetDay.text = SimpleDateFormat("EEEE", Locale.getDefault()).format(now).uppercase(Locale.getDefault())
        tvWidgetTime.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        tvWidgetDate.text = SimpleDateFormat("MMM d", Locale.getDefault()).format(now)

        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        tvBatteryPercent.text = "$pct%"
    }

    override fun onResume() {
        super.onResume()
        updateClockAndBattery()
        startDynamicIslandIfAllowed()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        ContextCompat.registerReceiver(this, timeBatteryReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onPause() {
        super.onPause()
        try {
            unregisterReceiver(timeBatteryReceiver)
        } catch (_: Exception) {
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            searchOverlay.visibility == View.VISIBLE -> searchOverlay.visibility = View.GONE
            setupOverlay.visibility == View.VISIBLE -> setupOverlay.visibility = View.GONE
            appsViewPager.currentItem != 0 -> appsViewPager.currentItem = 0
        }
    }
}
