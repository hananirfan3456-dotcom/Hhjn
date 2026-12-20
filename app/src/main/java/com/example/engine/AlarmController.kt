package com.example.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import com.example.model.AlarmSoundMode
import com.example.model.LbwSettings
import com.example.model.LbwVerdict
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/**
 * Instant OUT alarm engine generating loud synthesized stadium siren/horn/pulse audio,
 * haptic waveform vibration, optional torch strobe callback, and on-device voice callout.
 */
class AlarmController(
    private val context: Context,
    private val onTorchStrobe: (Boolean) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var alarmJob: Job? = null
    private var strobeJob: Job? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.ENGLISH
                    ttsReady = true
                }
            }
        } catch (_: Throwable) {
            ttsReady = false
        }
    }

    /**
     * Plays immediately when the camera suspects a ball hit near the leg/pad ("bowl pr shak"),
     * alerting players before the 3-step Pitching -> Impact -> Wickets reveal completes.
     */
    fun playAppealAlert(settings: LbwSettings) {
        if (settings.vibrateEnabled) {
            vibrateOnce(180L)
        }
        scope.launch {
            try {
                val toneGen = ToneGenerator(AudioManager.STREAM_ALARM, 95)
                toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, 160)
                delay(180L)
                toneGen.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 210)
                delay(240L)
                toneGen.release()
            } catch (_: Throwable) {
            }
        }
    }

    /** Crisp broadcast tick sound played as each DRS check (Pitching / Impact / Wickets) locks in. */
    fun playStepTick(stepIndex: Int) {
        scope.launch {
            try {
                val toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 70)
                val tone = if (stepIndex == 3) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_BEEP
                toneGen.startTone(tone, 80)
                delay(110L)
                toneGen.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun playNotOutChime() {
        scope.launch {
            try {
                val toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
                toneGen.startTone(ToneGenerator.TONE_PROP_ACK, 150)
                delay(190L)
                toneGen.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun triggerVerdictAlarm(
        verdict: LbwVerdict,
        settings: LbwSettings,
        speakSummary: String? = null,
        onFinished: () -> Unit
    ) {
        when (verdict) {
            LbwVerdict.OUT -> startAlarm(
                settings,
                speakText = speakSummary ?: "Out! L B W!",
                onFinished = onFinished
            )
            LbwVerdict.UMPIRES_CALL -> {
                if (settings.alarmOnUmpiresCall) {
                    startAlarm(
                        settings.copy(alarmDurationSeconds = minOf(2, settings.alarmDurationSeconds)),
                        speakText = speakSummary ?: "Umpire's Call",
                        onFinished = onFinished
                    )
                } else {
                    playQuickChime()
                    if (settings.voiceAnnouncementEnabled) speak(speakSummary ?: "Umpire's Call")
                }
            }
            LbwVerdict.NOT_OUT -> {
                playNotOutChime()
                if (settings.voiceAnnouncementEnabled) speak(speakSummary ?: "Not Out")
            }
        }
    }

    fun startTestAlarm(settings: LbwSettings, onFinished: () -> Unit) {
        startAlarm(settings, speakText = "Out! L B W alarm test!", onFinished = onFinished)
    }

    fun startAlarm(settings: LbwSettings, speakText: String? = null, onFinished: () -> Unit) {
        stopAlarm()

        if (settings.voiceAnnouncementEnabled && speakText != null) {
            speak(speakText)
        }

        if (settings.vibrateEnabled) {
            startVibration(settings.alarmDurationSeconds)
        }

        if (settings.flashStrobeEnabled) {
            strobeJob = scope.launch {
                val endAt = System.currentTimeMillis() + settings.alarmDurationSeconds * 1000L
                var on = true
                while (isActive && System.currentTimeMillis() < endAt) {
                    onTorchStrobe(on)
                    on = !on
                    delay(180L)
                }
                onTorchStrobe(false)
            }
        }

        alarmJob = scope.launch {
            val durationMs = (settings.alarmDurationSeconds.coerceIn(2, 10)) * 1000L
            try {
                playSynthesizedAlarm(settings.alarmSoundMode, durationMs)
            } catch (_: Throwable) {
                playToneFallback(durationMs)
            } finally {
                stopVibration()
                onTorchStrobe(false)
                onFinished()
            }
        }
    }

    fun stopAlarm() {
        alarmJob?.cancel()
        alarmJob = null
        strobeJob?.cancel()
        strobeJob = null
        stopVibration()
        onTorchStrobe(false)
    }

    private fun playSynthesizedAlarm(mode: AlarmSoundMode, durationMs: Long) {
        val sampleRate = 22050
        val totalSamples = ((durationMs / 1000.0) * sampleRate).toInt()
        val chunkSize = 1024
        val buffer = ShortArray(chunkSize)

        val audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(chunkSize * 4)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        audioTrack.play()
        try {
            var written = 0
            var phase = 0.0
            while (written < totalSamples && alarmJob?.isActive == true) {
                val count = minOf(chunkSize, totalSamples - written)
                for (i in 0 until count) {
                    val sampleIdx = written + i
                    val tSec = sampleIdx.toDouble() / sampleRate
                    val (freq, amp) = when (mode) {
                        AlarmSoundMode.SIREN -> {
                            // Urgent stadium alternating siren (680Hz <-> 1280Hz)
                            val sweep = 0.5 + 0.5 * sin(2.0 * PI * 2.8 * tSec)
                            (680.0 + 600.0 * sweep) to 0.85
                        }
                        AlarmSoundMode.HORN -> {
                            // Deep urgent umpire air-horn buzz
                            val cycle = tSec % 0.65
                            if (cycle < 0.48) 440.0 to 0.88 else 0.0 to 0.0
                        }
                        AlarmSoundMode.PULSE -> {
                            // Rapid double-beep alert
                            val cycle = tSec % 0.36
                            if (cycle < 0.16) 1180.0 to 0.82 else 0.0 to 0.0
                        }
                    }
                    phase += (2.0 * PI * freq) / sampleRate
                    val wave = if (mode == AlarmSoundMode.HORN) {
                        // Slightly clipped harmonic wave for unmistakable horn bite
                        (sin(phase) + 0.45 * sin(2.0 * phase) + 0.25 * sin(3.0 * phase)) / 1.7
                    } else {
                        sin(phase)
                    }
                    buffer[i] = (wave * amp * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                audioTrack.write(buffer, 0, count)
                written += count
            }
        } finally {
            try {
                audioTrack.stop()
            } catch (_: Throwable) {
            }
            audioTrack.release()
        }
    }

    private suspend fun playToneFallback(durationMs: Long) {
        val toneGen = ToneGenerator(AudioManager.STREAM_ALARM, 100)
        try {
            val endAt = System.currentTimeMillis() + durationMs
            while (System.currentTimeMillis() < endAt && alarmJob?.isActive == true) {
                toneGen.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 280)
                delay(320L)
            }
        } finally {
            toneGen.release()
        }
    }

    private fun playQuickChime() {
        scope.launch {
            try {
                val toneGen = ToneGenerator(AudioManager.STREAM_MUSIC, 75)
                toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, 180)
                delay(220L)
                toneGen.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun speak(text: String) {
        if (ttsReady) {
            try {
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "lbw_verdict")
            } catch (_: Throwable) {
            }
        }
    }

    private fun getVibrator(): Vibrator? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                mgr?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun startVibration(durationSec: Int) {
        val vibrator = getVibrator() ?: return
        if (!vibrator.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val pattern = longArrayOf(0, 350, 140, 350, 140)
                val effect = VibrationEffect.createWaveform(pattern, 0)
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationSec * 1000L)
            }
        } catch (_: Throwable) {
        }
    }

    private fun vibrateOnce(durationMs: Long) {
        val vibrator = getVibrator() ?: return
        if (!vibrator.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (_: Throwable) {
        }
    }

    private fun stopVibration() {
        try {
            getVibrator()?.cancel()
        } catch (_: Throwable) {
        }
    }

    fun release() {
        stopAlarm()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Throwable) {
        }
    }
}
