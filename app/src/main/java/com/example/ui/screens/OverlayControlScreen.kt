package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.FormatUtils
import com.example.data.model.SignalVerdict
import com.example.overlay.ChartOverlayService
import com.example.overlay.OverlayStateHolder
import com.example.overlay.ScreenChartAnalyzer
import com.example.overlay.ScreenScanResult
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldContainer
import com.example.ui.theme.BearRed
import com.example.ui.theme.BearRedContainer
import com.example.ui.theme.BullGreen
import com.example.ui.theme.BullGreenContainer
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun OverlayControlScreen(
    onOpenLiveChart: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val overlayState by OverlayStateHolder.state.collectAsStateWithLifecycle()

    var hasOverlayPerm by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var pendingCaptureAfterNotif by remember { mutableStateOf(false) }

    // Refresh overlay permission whenever user comes back from Android Settings
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasOverlayPerm = Settings.canDrawOverlays(context)
    }

    val overlayPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        hasOverlayPerm = Settings.canDrawOverlays(context)
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            ChartOverlayService.startOverlay(
                context = context,
                resultCode = result.resultCode,
                resultData = result.data
            )
            OverlayStateHolder.setStatusMessage("ফ্লোটিং বাবল চালু হয়েছে! এখন Quotex অ্যাপ খুলুন।")
        } else {
            OverlayStateHolder.setStatusMessage("স্ক্রিন ক্যাপচার অনুমতি বাতিল করা হয়েছে।")
        }
    }

    fun launchScreenCapturePrompt() {
        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        if (pendingCaptureAfterNotif) {
            pendingCaptureAfterNotif = false
            launchScreenCapturePrompt()
        }
    }

    fun requestStartOverlay() {
        if (!Settings.canDrawOverlays(context)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            overlayPermLauncher.launch(intent)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingCaptureAfterNotif = true
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        launchScreenCapturePrompt()
    }

    // Zero-permission Photo Picker so user can test chart screenshot scanning immediately
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            OverlayStateHolder.setScanning(true)
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }.getOrNull()
                }
                if (decoded != null) {
                    val (res, preview) = withContext(Dispatchers.Default) {
                        ScreenChartAnalyzer.analyzeBitmap(decoded, sourceLabel = "স্ক্রিনশট টেস্ট")
                    }
                    if (decoded !== preview) decoded.recycle()
                    OverlayStateHolder.recordScanResult(res, preview)
                } else {
                    OverlayStateHolder.setScanning(false)
                    OverlayStateHolder.setStatusMessage("ছবি পড়া যায়নি। অন্য চার্ট স্ক্রিনশট চেষ্টা করুন।")
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Hero Header Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianSurface,
                border = BorderStroke(
                    1.dp,
                    if (overlayState.isServiceRunning) BullGreen.copy(alpha = 0.55f) else ObsidianBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF10202C), ObsidianSurface, Color(0xFF151C2B))
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_app_logo_1798200907840),
                                contentDescription = "QChart Live Logo",
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "হিডেন ফ্লোটিং স্ক্যানার",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = TextPrimary
                                    )
                                }
                                Text(
                                    text = "Quotex-এর উপরে ছোট লোগো বাবল হিসেবে থাকবে।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (overlayState.isServiceRunning) BullGreenContainer else ObsidianSurfaceHigh,
                                border = BorderStroke(
                                    1.dp,
                                    if (overlayState.isServiceRunning) BullGreen.copy(alpha = 0.6f) else ObsidianBorder
                                )
                            ) {
                                Text(
                                    text = if (overlayState.isServiceRunning) "● চালু" else "বন্ধ",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (overlayState.isServiceRunning) BullGreen else TextMuted,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // 3-Step Visual Guide
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            GuideStep("১", "নিচে থেকে 'অন্য অ্যাপের উপরে দেখানোর অনুমতি' চালু করুন।")
                            GuideStep("২", "'ফ্লোটিং বাবল চালু করুন' চাপলে উপরে ছোট QChart লোগো আসবে।")
                            GuideStep("৩", "Play Store-এর Quotex খুলে লোগোয় চাপ দিয়ে START চাপুন — স্ক্রিন স্ক্যান হয়ে আপ/ডাউন দেখাবে।")
                        }
                    }
                }
            }
        }

        // Status Feedback Message
        overlayState.statusMessage?.let { msg ->
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ElectricBlueContainer,
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // 2. Permission & Launch Controls
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Overlay permission row
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasOverlayPerm) BullGreenContainer else AmberGoldContainer,
                        border = BorderStroke(
                            1.dp,
                            if (hasOverlayPerm) BullGreen.copy(alpha = 0.4f) else AmberGold.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (hasOverlayPerm) Icons.Filled.CheckCircle else Icons.Filled.Layers,
                                contentDescription = null,
                                tint = if (hasOverlayPerm) BullGreen else AmberGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "অন্য অ্যাপের উপরে দেখানোর অনুমতি",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (hasOverlayPerm) "চালু আছে — ফ্লোটিং বাবল প্রস্তুত" else "প্রথমে এই অনুমতিটি দিন",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (hasOverlayPerm) BullGreen else AmberGold
                                )
                            }
                            if (!hasOverlayPerm) {
                                OutlinedButton(
                                    onClick = {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        overlayPermLauncher.launch(intent)
                                    },
                                    border = BorderStroke(1.dp, AmberGold),
                                    modifier = Modifier.testTag("grant_overlay_perm_button")
                                ) {
                                    Text("দিন", color = AmberGold)
                                }
                            }
                        }
                    }

                    // Main START / STOP Overlay buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { requestStartOverlay() },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BullGreen,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("start_floating_overlay_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (overlayState.isServiceRunning) "পুনরায় চালু করুন" else "ফ্লোটিং বাবল চালু করুন",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        if (overlayState.isServiceRunning) {
                            Button(
                                onClick = { ChartOverlayService.stopOverlay(context) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BearRedContainer,
                                    contentColor = BearRed
                                ),
                                border = BorderStroke(1.dp, BearRed.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("stop_floating_overlay_button")
                            ) {
                                Icon(Icons.Filled.Stop, contentDescription = "বন্ধ করুন", modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("বন্ধ")
                            }
                        }
                    }

                    // Test using screenshot (Zero-permission Photo Picker)
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_screenshot_button")
                    ) {
                        Icon(
                            Icons.Filled.ImageSearch,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "গ্যালারি থেকে চার্ট স্ক্রিনশট দিয়ে টেস্ট করুন",
                            color = ElectricCyan,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // 3. Last Scan Result Card
        overlayState.lastResult?.let { result ->
            item {
                ScanResultCard(result = result, previewBitmap = overlayState.lastPreviewBitmap)
            }
        }

        // 4. Floating Bubble Customization (Hidden / Opacity & Size)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "লোগো বাবল সেটিংস (হিডেন লুক)",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("স্বচ্ছতা (Opacity)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text(
                            "${(overlayState.bubbleAlpha * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                    Slider(
                        value = overlayState.bubbleAlpha,
                        onValueChange = { OverlayStateHolder.setBubbleAlpha(it) },
                        valueRange = 0.35f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricBlue,
                            inactiveTrackColor = ObsidianSurfaceHigh
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("লোগো সাইজ", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Text(
                            "${overlayState.bubbleSizeDp} dp",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                    Slider(
                        value = overlayState.bubbleSizeDp.toFloat(),
                        onValueChange = { OverlayStateHolder.setBubbleSizeDp(it.toInt()) },
                        valueRange = 44f..68f,
                        colors = SliderDefaults.colors(
                            thumbColor = ElectricCyan,
                            activeTrackColor = ElectricBlue,
                            inactiveTrackColor = ObsidianSurfaceHigh
                        )
                    )
                }
            }
        }

        // 5. Recent Scan History
        if (overlayState.scanHistory.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "সাম্প্রতিক স্ক্যান (${overlayState.scanHistory.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    IconButton(onClick = { OverlayStateHolder.clearHistory() }) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "ইতিহাস মুছুন",
                            tint = BearRed
                        )
                    }
                }
            }
            items(overlayState.scanHistory, key = { it.id }) { item ->
                val accent = when {
                    !item.chartDetected -> AmberGold
                    item.verdict == SignalVerdict.STRONG_UP || item.verdict == SignalVerdict.UP -> BullGreen
                    item.verdict == SignalVerdict.STRONG_DOWN || item.verdict == SignalVerdict.DOWN -> BearRed
                    else -> AmberGold
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, ObsidianBorder.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (item.chartDetected) item.verdict.labelBn else "চার্ট শনাক্ত হয়নি",
                                style = MaterialTheme.typography.titleSmall,
                                color = accent
                            )
                            Text(
                                text = "${item.sourceLabel} • ${FormatUtils.formatTimeSec(item.scannedAtMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        if (item.chartDetected) {
                            Text(
                                text = "${item.confidencePercent}%",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                    }
                }
            }
        }

        // 6. Quick link to standalone Live Chart Terminal
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "স্ক্রিন স্ক্যানারে সবুজ/লাল ক্যান্ডেল চাপ ও ট্রেন্ড স্লোপ দেখে সম্ভাবনা হিসাব করা হয় — এটি ১০০% নিশ্চিত নয়।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onOpenLiveChart,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("অ্যাপের নিজস্ব লাইভ চার্ট টার্মিনাল দেখুন", color = TextPrimary)
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun GuideStep(number: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(ElectricBlueContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = ElectricCyan
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ScanResultCard(
    result: ScreenScanResult,
    previewBitmap: android.graphics.Bitmap?
) {
    val accent = when {
        !result.chartDetected -> AmberGold
        result.verdict == SignalVerdict.STRONG_UP || result.verdict == SignalVerdict.UP -> BullGreen
        result.verdict == SignalVerdict.STRONG_DOWN || result.verdict == SignalVerdict.DOWN -> BearRed
        else -> AmberGold
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (result.chartDetected) result.verdict.labelBn else "চার্ট শনাক্ত হয়নি",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = accent
                    )
                    Text(
                        text = "${result.trendLabelBn} • ${FormatUtils.formatTimeSec(result.scannedAtMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                if (result.chartDetected) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${result.confidencePercent}%",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (previewBitmap != null && !previewBitmap.isRecycled) {
                Spacer(Modifier.height(10.dp))
                Image(
                    bitmap = previewBitmap.asImageBitmap(),
                    contentDescription = "স্ক্যান করা চার্ট প্রিভিউ",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }

            if (result.chartDetected) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(ObsidianSurfaceHigh),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val gW = result.recentGreenPercent.coerceAtLeast(1).toFloat()
                    val rW = result.recentRedPercent.coerceAtLeast(1).toFloat()
                    Box(Modifier.weight(gW).fillMaxSize().background(BullGreen))
                    Box(Modifier.weight(rW).fillMaxSize().background(BearRed))
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "সাম্প্রতিক সবুজ চাপ: ${result.recentGreenPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = BullGreen
                    )
                    Text(
                        "লাল চাপ: ${result.recentRedPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = BearRed
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = result.momentumNoteBn,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
            )
        }
    }
}
