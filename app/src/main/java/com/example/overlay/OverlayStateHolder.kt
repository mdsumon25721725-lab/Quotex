package com.example.overlay

import android.graphics.Bitmap
import com.example.data.model.SignalVerdict
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ScreenScanResult(
    val id: Long = System.currentTimeMillis(),
    val chartDetected: Boolean,
    val verdict: SignalVerdict,
    val confidencePercent: Int,
    val greenRatioPercent: Int,
    val redRatioPercent: Int,
    val recentGreenPercent: Int,
    val recentRedPercent: Int,
    val trendSlopeScore: Float, // -1f (falling) .. +1f (rising)
    val trendLabelBn: String,
    val momentumNoteBn: String,
    val sourceLabel: String, // "স্ক্রিন স্ক্যান" or "স্ক্রিনশট টেস্ট"
    val candleColumnsDetected: Int,
    val scannedAtMs: Long = System.currentTimeMillis()
)

data class OverlayUiState(
    val isServiceRunning: Boolean = false,
    val isCaptureReady: Boolean = false,
    val isScanning: Boolean = false,
    val bubbleAlpha: Float = 0.88f,
    val bubbleSizeDp: Int = 52,
    val lastResult: ScreenScanResult? = null,
    val lastPreviewBitmap: Bitmap? = null,
    val scanHistory: List<ScreenScanResult> = emptyList(),
    val statusMessage: String? = null
)

object OverlayStateHolder {
    private val _state = MutableStateFlow(OverlayUiState())
    val state: StateFlow<OverlayUiState> = _state.asStateFlow()

    fun setServiceRunning(running: Boolean, captureReady: Boolean) {
        _state.update {
            it.copy(
                isServiceRunning = running,
                isCaptureReady = captureReady,
                isScanning = if (!running) false else it.isScanning
            )
        }
    }

    fun setScanning(scanning: Boolean) {
        _state.update { it.copy(isScanning = scanning) }
    }

    fun setBubbleAlpha(alpha: Float) {
        _state.update { it.copy(bubbleAlpha = alpha.coerceIn(0.35f, 1.0f)) }
    }

    fun setBubbleSizeDp(sizeDp: Int) {
        _state.update { it.copy(bubbleSizeDp = sizeDp.coerceIn(44, 68)) }
    }

    fun setStatusMessage(message: String?) {
        _state.update { it.copy(statusMessage = message) }
    }

    fun recordScanResult(result: ScreenScanResult, previewBitmap: Bitmap? = null) {
        _state.update { prev ->
            prev.copy(
                lastResult = result,
                lastPreviewBitmap = previewBitmap ?: prev.lastPreviewBitmap,
                scanHistory = (listOf(result) + prev.scanHistory).take(12),
                isScanning = false,
                statusMessage = null
            )
        }
    }

    fun clearHistory() {
        _state.update { it.copy(scanHistory = emptyList(), lastResult = null, lastPreviewBitmap = null) }
    }
}
