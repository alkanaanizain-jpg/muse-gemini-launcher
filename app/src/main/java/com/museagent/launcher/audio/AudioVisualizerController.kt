package com.museagent.launcher.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

/**
 * Measures device audio output intensity via Android Visualizer (session 0) so the character's
 * mouth animates in sync with spoken audio and stops cleanly during silence.
 * Includes a smooth speaking envelope fallback when TTS or external voice is active on devices
 * whose OEM audio routing limits session-0 capture.
 */
class AudioVisualizerController(private val context: Context) {

    private var visualizer: Visualizer? = null
    private var syntheticJob: Job? = null

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _isVisualizerActive = MutableStateFlow(false)
    val isVisualizerActive: StateFlow<Boolean> = _isVisualizerActive.asStateFlow()

    @Volatile
    private var lastRealAudioTimestampMs: Long = 0L

    @Volatile
    private var ttsSpeaking: Boolean = false

    fun start() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted || visualizer != null) return

        try {
            val v = Visualizer(0).apply {
                captureSize = Visualizer.getCaptureSizeRange()[1].coerceAtMost(512)
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (waveform == null || waveform.isEmpty()) return
                            val level = computeNormalizedRms(waveform)
                            if (level > 0.03f) {
                                lastRealAudioTimestampMs = System.currentTimeMillis()
                                _amplitude.value = level
                            } else if (!ttsSpeaking) {
                                _amplitude.value = 0f
                            }
                        }

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            // Waveform capture drives mouth sync directly
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    true,
                    false
                )
                enabled = true
            }
            visualizer = v
            _isVisualizerActive.value = true
        } catch (_: Exception) {
            _isVisualizerActive.value = false
            release()
        }
    }

    fun setTtsSpeaking(speaking: Boolean, scope: CoroutineScope) {
        ttsSpeaking = speaking
        syntheticJob?.cancel()
        if (!speaking) {
            if (System.currentTimeMillis() - lastRealAudioTimestampMs > 250L) {
                _amplitude.value = 0f
            }
            return
        }
        syntheticJob = scope.launch(Dispatchers.Default) {
            var phase = 0.0
            while (isActive && ttsSpeaking) {
                val realActive = (System.currentTimeMillis() - lastRealAudioTimestampMs) < 180L
                if (!realActive) {
                    val pulse = (0.35f + 0.45f * abs(sin(phase)).toFloat()).coerceIn(0f, 1f)
                    _amplitude.value = pulse
                    phase += 0.55
                }
                delay(45L)
            }
            if (!ttsSpeaking) {
                _amplitude.value = 0f
            }
        }
    }

    fun release() {
        syntheticJob?.cancel()
        syntheticJob = null
        runCatching {
            visualizer?.enabled = false
            visualizer?.release()
        }
        visualizer = null
        _isVisualizerActive.value = false
        _amplitude.value = 0f
    }

    companion object {
        internal fun computeNormalizedRms(unsignedPcmBytes: ByteArray): Float {
            if (unsignedPcmBytes.isEmpty()) return 0f
            var sumSq = 0.0
            for (b in unsignedPcmBytes) {
                val centered = (b.toInt() and 0xFF) - 128
                sumSq += centered * centered
            }
            val rms = kotlin.math.sqrt(sumSq / unsignedPcmBytes.size)
            // Silence noise floor ~2.0, loud speech ~45.0+
            val normalized = ((rms - 2.0) / 42.0).toFloat()
            return normalized.coerceIn(0f, 1f)
        }
    }
}
