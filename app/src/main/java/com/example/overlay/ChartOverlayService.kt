package com.example.overlay

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Outline
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.FormatUtils
import com.example.data.model.SignalVerdict
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

class ChartOverlayService : Service() {

    companion object {
        private const val TAG = "ChartOverlayService"
        private const val CHANNEL_ID = "qchart_overlay_channel"
        private const val NOTIF_ID = 7001

        const val ACTION_START = "com.example.action.START_OVERLAY"
        const val ACTION_STOP = "com.example.action.STOP_OVERLAY"
        const val ACTION_SCAN_NOW = "com.example.action.SCAN_NOW"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        fun startOverlay(
            context: Context,
            resultCode: Int? = null,
            resultData: Intent? = null
        ) {
            val intent = Intent(context, ChartOverlayService::class.java).apply {
                action = ACTION_START
                if (resultCode != null && resultData != null) {
                    putExtra(EXTRA_RESULT_CODE, resultCode)
                    putExtra(EXTRA_RESULT_DATA, resultData)
                }
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopOverlay(context: Context) {
            val intent = Intent(context, ChartOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private lateinit var windowManager: WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var rootContainer: FrameLayout? = null
    private var bubbleView: FrameLayout? = null
    private var bubbleDotView: View? = null
    private var expandedPanel: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var isExpanded = false

    // Expanded panel dynamic views
    private var verdictText: TextView? = null
    private var confidenceText: TextView? = null
    private var detailText: TextView? = null
    private var greenBarView: View? = null
    private var redBarView: View? = null
    private var ratioLabelText: TextView? = null
    private var scanBtnText: TextView? = null
    private var scanSpinner: ProgressBar? = null
    private var timestampText: TextView? = null

    // MediaProjection capture resources
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var screenW = 1080
    private var screenH = 2400
    private var screenDpi = 420
    private var isScanInProgress = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        readDisplayMetrics()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SCAN_NOW -> {
                triggerScreenScan()
                return START_STICKY
            }
        }

        // Start foreground service WITH mediaProjection type BEFORE getting MediaProjection (Android 14+)
        val notif = buildNotification()
        val hasProjectionExtra = intent?.hasExtra(EXTRA_RESULT_CODE) == true && intent.hasExtra(EXTRA_RESULT_DATA)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && hasProjectionExtra) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            }
            startForeground(NOTIF_ID, notif, fgsType)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        if (!Settings.canDrawOverlays(this)) {
            OverlayStateHolder.setStatusMessage("প্রথমে 'অন্য অ্যাপের উপরে দেখান' অনুমতি চালু করুন।")
            stopSelf()
            return START_NOT_STICKY
        }

        if (hasProjectionExtra) {
            val resultCode = intent!!.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(EXTRA_RESULT_DATA)
            }
            if (resultCode == Activity.RESULT_OK && data != null) {
                initMediaProjection(resultCode, data)
            }
        }

        if (rootContainer == null) {
            buildOverlayViews()
            observeOverlaySettings()
        }

        OverlayStateHolder.setServiceRunning(
            running = true,
            captureReady = mediaProjection != null
        )
        return START_STICKY
    }

    private fun readDisplayMetrics() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            screenW = bounds.width().coerceAtLeast(360)
            screenH = bounds.height().coerceAtLeast(640)
            screenDpi = resources.displayMetrics.densityDpi
        } else {
            val dm: DisplayMetrics = resources.displayMetrics
            screenW = dm.widthPixels.coerceAtLeast(360)
            screenH = dm.heightPixels.coerceAtLeast(640)
            screenDpi = dm.densityDpi
        }
        // Keep virtual display scaled moderately for fast analysis & low RAM
        if (screenW > 720) {
            val ratio = 720f / screenW.toFloat()
            screenW = 720
            screenH = (screenH * ratio).toInt().coerceAtLeast(640)
        }
    }

    private fun initMediaProjection(resultCode: Int, data: Intent) {
        try {
            releaseProjection()
            val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val proj = mgr.getMediaProjection(resultCode, data) ?: return
            // Register callback BEFORE createVirtualDisplay (required on Android 14+)
            proj.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    Log.i(TAG, "MediaProjection stopped by system")
                    releaseProjection()
                    OverlayStateHolder.setServiceRunning(running = rootContainer != null, captureReady = false)
                }
            }, mainHandler)

            val reader = ImageReader.newInstance(screenW, screenH, PixelFormat.RGBA_8888, 2)
            val display = proj.createVirtualDisplay(
                "QChartLiveCapture",
                screenW,
                screenH,
                screenDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                mainHandler
            )

            mediaProjection = proj
            imageReader = reader
            virtualDisplay = display
            OverlayStateHolder.setServiceRunning(running = true, captureReady = true)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MediaProjection", e)
            OverlayStateHolder.setStatusMessage("স্ক্রিন ক্যাপচার শুরু করা যায়নি: ${e.message}")
            OverlayStateHolder.setServiceRunning(running = rootContainer != null, captureReady = false)
        }
    }

    private fun releaseProjection() {
        try { virtualDisplay?.release() } catch (_: Exception) {}
        virtualDisplay = null
        try { imageReader?.close() } catch (_: Exception) {}
        imageReader = null
        try { mediaProjection?.stop() } catch (_: Exception) {}
        mediaProjection = null
    }

    private fun observeOverlaySettings() {
        serviceScope.launch {
            OverlayStateHolder.state.collectLatest { st ->
                bubbleView?.alpha = st.bubbleAlpha
                val sizePx = dp(st.bubbleSizeDp)
                bubbleView?.let { bv ->
                    val lp = bv.layoutParams
                    if (lp != null && (lp.width != sizePx || lp.height != sizePx)) {
                        lp.width = sizePx
                        lp.height = sizePx
                        bv.layoutParams = lp
                    }
                }
                st.lastResult?.let { updatePanelFromResult(it) }
            }
        }
    }

    private fun buildOverlayViews() {
        val root = FrameLayout(this)

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - dp(76)
            y = dp(92)
        }
        params = layoutParams

        // 1. Minimized Floating Logo Bubble (starts hidden/small at top!)
        val bubble = createMinimizedBubble()
        bubbleView = bubble

        // 2. Expanded Analyzer Panel
        val panel = createExpandedPanel()
        panel.visibility = View.GONE
        expandedPanel = panel

        root.addView(bubble)
        root.addView(panel)
        rootContainer = root

        attachDragAndTap(bubble)
        attachHeaderDrag(panel)

        try {
            windowManager.addView(root, layoutParams)
        } catch (e: Exception) {
            Log.e(TAG, "addView failed", e)
            OverlayStateHolder.setStatusMessage("ফ্লোটিং বাবল দেখানো যায়নি।")
            stopSelf()
        }
    }

    private fun createMinimizedBubble(): FrameLayout {
        val sizePx = dp(OverlayStateHolder.state.value.bubbleSizeDp)
        val container = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(sizePx, sizePx)
            elevation = dp(8).toFloat()
            alpha = OverlayStateHolder.state.value.bubbleAlpha
        }

        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#12161F"))
            setStroke(dp(2), Color.parseColor("#38BDF8"))
        }
        container.background = bg

        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_app_logo_1798200907840)
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ).apply {
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            clipToOutline = true
        }
        container.addView(logo)

        val dot = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(12), dp(12)).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                setMargins(0, 0, dp(2), dp(2))
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#00D084"))
                setStroke(dp(2), Color.parseColor("#0E121B"))
            }
        }
        bubbleDotView = dot
        container.addView(dot)
        return container
    }

    private fun createExpandedPanel(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(dp(242), FrameLayout.LayoutParams.WRAP_CONTENT)
            setPadding(dp(12), dp(10), dp(12), dp(12))
            elevation = dp(10).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(16).toFloat()
                setColor(Color.parseColor("#F0141B29"))
                setStroke(dp(1), Color.parseColor("#2A344A"))
            }
        }

        // Header Row (Logo + Title + Minimize + Close)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val miniLogo = ImageView(this).apply {
            setImageResource(R.drawable.ic_app_logo_1798200907840)
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            clipToOutline = true
        }
        val titleTv = TextView(this).apply {
            text = " QChart Live"
            setTextColor(Color.parseColor("#F1F5F9"))
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val minBtn = createHeaderChip("−", "#1E2637", "#94A3B8") { toggleExpanded(false) }
        val closeBtn = createHeaderChip("✕", "#331820", "#FF4757") { stopSelf() }

        header.addView(miniLogo)
        header.addView(titleTv)
        header.addView(minBtn)
        header.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(6), 1) })
        header.addView(closeBtn)
        panel.addView(header)

        // Divider spacing
        panel.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(8)) })

        // Result Card
        val resultCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#0E121B"))
                setStroke(dp(1), Color.parseColor("#2A344A"))
            }
        }

        val vText = TextView(this).apply {
            text = "◆ স্ক্যানের জন্য প্রস্তুত"
            setTextColor(Color.parseColor("#38BDF8"))
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        val cText = TextView(this).apply {
            text = "Quotex চার্ট খুলে START চাপুন"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
            gravity = Gravity.CENTER
        }

        // Green vs Red Buy/Sell Pressure Bar
        val barRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(6)
            ).apply { topMargin = dp(8) }
        }
        val gBar = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            setBackgroundColor(Color.parseColor("#00D084"))
        }
        val rBar = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            setBackgroundColor(Color.parseColor("#FF4757"))
        }
        barRow.addView(gBar)
        barRow.addView(rBar)

        val ratioTv = TextView(this).apply {
            text = "সবুজ 50%  •  লাল 50%"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 10f
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }
        val dText = TextView(this).apply {
            text = "বিশ্লেষণ ১০০% নিশ্চিত নয় — ডেমোতে অনুশীলন করুন।"
            setTextColor(Color.parseColor("#64748B"))
            textSize = 10f
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }
        val tsText = TextView(this).apply {
            text = ""
            setTextColor(Color.parseColor("#64748B"))
            textSize = 9f
            gravity = Gravity.CENTER
        }

        resultCard.addView(vText)
        resultCard.addView(cText)
        resultCard.addView(barRow)
        resultCard.addView(ratioTv)
        resultCard.addView(dText)
        resultCard.addView(tsText)
        panel.addView(resultCard)

        verdictText = vText
        confidenceText = cText
        greenBarView = gBar
        redBarView = rBar
        ratioLabelText = ratioTv
        detailText = dText
        timestampText = tsText

        panel.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, dp(8)) })

        // Big Glowing START / SCAN button
        val startBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#00D084"))
            }
            setOnClickListener { triggerScreenScan() }
        }
        val spinner = ProgressBar(this).apply {
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply { rightMargin = dp(6) }
        }
        val btnText = TextView(this).apply {
            text = "START • স্ক্যান করুন"
            setTextColor(Color.parseColor("#0E121B"))
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
        }
        startBtn.addView(spinner)
        startBtn.addView(btnText)
        panel.addView(startBtn)

        scanSpinner = spinner
        scanBtnText = btnText

        return panel
    }

    private fun createHeaderChip(label: String, bgHex: String, fgHex: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 14f
            setTextColor(Color.parseColor(fgHex))
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(28))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor(bgHex))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun toggleExpanded(expand: Boolean) {
        isExpanded = expand
        bubbleView?.visibility = if (expand) View.GONE else View.VISIBLE
        expandedPanel?.visibility = if (expand) View.VISIBLE else View.GONE
        val lp = params ?: return
        val maxX = (resources.displayMetrics.widthPixels - dp(if (expand) 252 else 64)).coerceAtLeast(0)
        lp.x = lp.x.coerceIn(dp(6), maxX)
        try {
            windowManager.updateViewLayout(rootContainer, lp)
        } catch (_: Exception) {}
    }

    private fun attachDragAndTap(view: View) {
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        view.setOnTouchListener { _, event ->
            val lp = params ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = lp.x
                    initY = lp.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) moved = true
                    lp.x = initX + dx
                    lp.y = (initY + dy).coerceAtLeast(dp(24))
                    try { windowManager.updateViewLayout(rootContainer, lp) } catch (_: Exception) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        toggleExpanded(true)
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun attachHeaderDrag(panel: View) {
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        panel.setOnTouchListener { _, event ->
            val lp = params ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = lp.x
                    initY = lp.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = initX + (event.rawX - touchX).toInt()
                    lp.y = (initY + (event.rawY - touchY).toInt()).coerceAtLeast(dp(24))
                    try { windowManager.updateViewLayout(rootContainer, lp) } catch (_: Exception) {}
                    true
                }
                else -> false
            }
        }
    }

    private fun triggerScreenScan() {
        if (isScanInProgress) return
        val reader = imageReader
        if (mediaProjection == null || reader == null) {
            verdictText?.text = "অনুমতি প্রয়োজন"
            verdictText?.setTextColor(Color.parseColor("#F59E0B"))
            confidenceText?.text = "মূল অ্যাপ খুলে 'ফ্লোটিং বাবল চালু করুন' চাপুন"
            val openApp = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(openApp)
            return
        }

        isScanInProgress = true
        OverlayStateHolder.setScanning(true)
        scanSpinner?.visibility = View.VISIBLE
        scanBtnText?.text = "স্ক্যান হচ্ছে…"

        // Briefly hide our own overlay so it doesn't obscure the Quotex chart underneath
        rootContainer?.visibility = View.INVISIBLE
        mainHandler.postDelayed({
            captureAndAnalyzeFrame(reader)
        }, 180L)
    }

    private fun captureAndAnalyzeFrame(reader: ImageReader) {
        var bitmap: Bitmap? = null
        try {
            val image = reader.acquireLatestImage()
            if (image != null) {
                try {
                    val planes = image.planes
                    val buffer = planes[0].buffer
                    val pixelStride = planes[0].pixelStride
                    val rowStride = planes[0].rowStride
                    val rowPadding = rowStride - pixelStride * image.width
                    val paddedBitmap = Bitmap.createBitmap(
                        image.width + rowPadding / pixelStride,
                        image.height,
                        Bitmap.Config.ARGB_8888
                    )
                    paddedBitmap.copyPixelsFromBuffer(buffer)
                    bitmap = Bitmap.createBitmap(paddedBitmap, 0, 0, image.width, image.height)
                    if (paddedBitmap !== bitmap) paddedBitmap.recycle()
                } finally {
                    image.close()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Screen capture frame failed", e)
        }

        // Immediately restore our floating panel!
        rootContainer?.visibility = View.VISIBLE

        val captured = bitmap
        if (captured == null) {
            isScanInProgress = false
            OverlayStateHolder.setScanning(false)
            scanSpinner?.visibility = View.GONE
            scanBtnText?.text = "START • স্ক্যান করুন"
            verdictText?.text = "ফ্রেম পাওয়া যায়নি"
            verdictText?.setTextColor(Color.parseColor("#F59E0B"))
            confidenceText?.text = "আবার START চাপুন"
            return
        }

        serviceScope.launch {
            val (result, preview) = withContext(Dispatchers.Default) {
                ScreenChartAnalyzer.analyzeBitmap(captured, sourceLabel = "লাইভ স্ক্রিন স্ক্যান")
            }
            if (captured !== preview) captured.recycle()
            OverlayStateHolder.recordScanResult(result, preview)
            updatePanelFromResult(result)
            isScanInProgress = false
            scanSpinner?.visibility = View.GONE
            scanBtnText?.text = "START • আবার স্ক্যান"
        }
    }

    private fun updatePanelFromResult(result: ScreenScanResult) {
        val hex = when {
            !result.chartDetected -> "#F59E0B"
            result.verdict == SignalVerdict.STRONG_UP || result.verdict == SignalVerdict.UP -> "#00D084"
            result.verdict == SignalVerdict.STRONG_DOWN || result.verdict == SignalVerdict.DOWN -> "#FF4757"
            else -> "#F59E0B"
        }
        val colorInt = Color.parseColor(hex)

        verdictText?.text = if (result.chartDetected) {
            "${result.verdict.shortBn}  ${result.confidencePercent}%"
        } else {
            "চার্ট শনাক্ত হয়নি"
        }
        verdictText?.setTextColor(colorInt)

        confidenceText?.text = if (result.chartDetected) result.trendLabelBn else "কোটেক্স চার্ট স্ক্রিনে রাখুন"
        detailText?.text = result.momentumNoteBn
        timestampText?.text = "শেষ স্ক্যান: ${FormatUtils.formatTimeSec(result.scannedAtMs)}"

        val gWeight = result.recentGreenPercent.coerceAtLeast(5).toFloat()
        val rWeight = result.recentRedPercent.coerceAtLeast(5).toFloat()
        greenBarView?.layoutParams = (greenBarView?.layoutParams as? LinearLayout.LayoutParams)?.apply {
            weight = gWeight
        }
        redBarView?.layoutParams = (redBarView?.layoutParams as? LinearLayout.LayoutParams)?.apply {
            weight = rWeight
        }
        ratioLabelText?.text = "সবুজ ${result.recentGreenPercent}%  •  লাল ${result.recentRedPercent}%"

        // Update minimized bubble status dot + ring color
        (bubbleDotView?.background as? GradientDrawable)?.setColor(colorInt)
        (bubbleView?.background as? GradientDrawable)?.setStroke(dp(2), colorInt)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_notif_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ChartOverlayService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_chart)
            .setContentTitle(getString(R.string.overlay_notif_title))
            .setContentText(getString(R.string.overlay_notif_text))
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.overlay_stop), stopIntent)
            .build()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        releaseProjection()
        rootContainer?.let {
            try { windowManager.removeView(it) } catch (_: Exception) {}
        }
        rootContainer = null
        OverlayStateHolder.setServiceRunning(running = false, captureReady = false)
    }
}
