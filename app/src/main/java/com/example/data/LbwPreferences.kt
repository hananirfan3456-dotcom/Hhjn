package com.example.data

import android.content.Context
import com.example.model.AlarmSoundMode
import com.example.model.BallColorPreset
import com.example.model.BatterHand
import com.example.model.LbwSettings
import com.example.model.StumpCalibration
import com.example.model.UiLanguage

class LbwPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("lbw_hawk_prefs", Context.MODE_PRIVATE)

    fun load(): LbwSettings {
        val batterHand = runCatching {
            BatterHand.valueOf(prefs.getString(KEY_BATTER_HAND, BatterHand.RIGHT.name) ?: BatterHand.RIGHT.name)
        }.getOrDefault(BatterHand.RIGHT)

        val preset = runCatching {
            BallColorPreset.valueOf(
                prefs.getString(KEY_BALL_PRESET, BallColorPreset.RED_TAPE.name) ?: BallColorPreset.RED_TAPE.name
            )
        }.getOrDefault(BallColorPreset.RED_TAPE)

        val alarmMode = runCatching {
            AlarmSoundMode.valueOf(
                prefs.getString(KEY_ALARM_MODE, AlarmSoundMode.SIREN.name) ?: AlarmSoundMode.SIREN.name
            )
        }.getOrDefault(AlarmSoundMode.SIREN)

        val language = runCatching {
            UiLanguage.valueOf(prefs.getString(KEY_LANGUAGE, UiLanguage.BOTH.name) ?: UiLanguage.BOTH.name)
        }.getOrDefault(UiLanguage.BOTH)

        val hasCustomHue = prefs.getBoolean(KEY_HAS_CUSTOM_HUE, false)
        val customHue = if (hasCustomHue) prefs.getFloat(KEY_CUSTOM_HUE, 0f) else null

        val cal = StumpCalibration(
            centerX = prefs.getFloat(KEY_CAL_CENTER_X, 0.50f),
            bottomY = prefs.getFloat(KEY_CAL_BOTTOM_Y, 0.78f),
            width = prefs.getFloat(KEY_CAL_WIDTH, 0.24f),
            height = prefs.getFloat(KEY_CAL_HEIGHT, 0.30f)
        )

        return LbwSettings(
            batterHand = batterHand,
            shotOffered = prefs.getBoolean(KEY_SHOT_OFFERED, true),
            ballColorPreset = preset,
            customHue = customHue,
            hueTolerance = prefs.getFloat(KEY_HUE_TOL, 20f),
            motionThreshold = prefs.getInt(KEY_MOTION_THRESHOLD, 26),
            minBallPixels = prefs.getInt(KEY_MIN_PIXELS, 4),
            umpiresCallMargin = prefs.getFloat(KEY_UMPIRES_MARGIN, 0.14f),
            cooldownSeconds = prefs.getInt(KEY_COOLDOWN_SEC, 3),
            alarmSoundMode = alarmMode,
            alarmDurationSeconds = prefs.getInt(KEY_ALARM_DURATION, 5),
            alarmOnUmpiresCall = prefs.getBoolean(KEY_ALARM_UMPIRES, false),
            appealBeepOnSuspectedBall = prefs.getBoolean(KEY_APPEAL_BEEP, true),
            vibrateEnabled = prefs.getBoolean(KEY_VIBRATE, true),
            flashStrobeEnabled = prefs.getBoolean(KEY_FLASH_STROBE, true),
            voiceAnnouncementEnabled = prefs.getBoolean(KEY_VOICE, true),
            useFrontCamera = prefs.getBoolean(KEY_FRONT_CAM, false),
            language = language,
            calibration = cal
        )
    }

    fun save(settings: LbwSettings) {
        prefs.edit()
            .putString(KEY_BATTER_HAND, settings.batterHand.name)
            .putBoolean(KEY_SHOT_OFFERED, settings.shotOffered)
            .putString(KEY_BALL_PRESET, settings.ballColorPreset.name)
            .putBoolean(KEY_HAS_CUSTOM_HUE, settings.customHue != null)
            .putFloat(KEY_CUSTOM_HUE, settings.customHue ?: 0f)
            .putFloat(KEY_HUE_TOL, settings.hueTolerance)
            .putInt(KEY_MOTION_THRESHOLD, settings.motionThreshold)
            .putInt(KEY_MIN_PIXELS, settings.minBallPixels)
            .putFloat(KEY_UMPIRES_MARGIN, settings.umpiresCallMargin)
            .putInt(KEY_COOLDOWN_SEC, settings.cooldownSeconds)
            .putString(KEY_ALARM_MODE, settings.alarmSoundMode.name)
            .putInt(KEY_ALARM_DURATION, settings.alarmDurationSeconds)
            .putBoolean(KEY_ALARM_UMPIRES, settings.alarmOnUmpiresCall)
            .putBoolean(KEY_APPEAL_BEEP, settings.appealBeepOnSuspectedBall)
            .putBoolean(KEY_VIBRATE, settings.vibrateEnabled)
            .putBoolean(KEY_FLASH_STROBE, settings.flashStrobeEnabled)
            .putBoolean(KEY_VOICE, settings.voiceAnnouncementEnabled)
            .putBoolean(KEY_FRONT_CAM, settings.useFrontCamera)
            .putString(KEY_LANGUAGE, settings.language.name)
            .putFloat(KEY_CAL_CENTER_X, settings.calibration.centerX)
            .putFloat(KEY_CAL_BOTTOM_Y, settings.calibration.bottomY)
            .putFloat(KEY_CAL_WIDTH, settings.calibration.width)
            .putFloat(KEY_CAL_HEIGHT, settings.calibration.height)
            .apply()
    }

    companion object {
        private const val KEY_BATTER_HAND = "batter_hand"
        private const val KEY_SHOT_OFFERED = "shot_offered"
        private const val KEY_BALL_PRESET = "ball_preset"
        private const val KEY_HAS_CUSTOM_HUE = "has_custom_hue"
        private const val KEY_CUSTOM_HUE = "custom_hue"
        private const val KEY_HUE_TOL = "hue_tol"
        private const val KEY_MOTION_THRESHOLD = "motion_threshold"
        private const val KEY_MIN_PIXELS = "min_pixels"
        private const val KEY_UMPIRES_MARGIN = "umpires_margin"
        private const val KEY_COOLDOWN_SEC = "cooldown_sec"
        private const val KEY_ALARM_MODE = "alarm_mode"
        private const val KEY_ALARM_DURATION = "alarm_duration"
        private const val KEY_ALARM_UMPIRES = "alarm_umpires"
        private const val KEY_APPEAL_BEEP = "appeal_beep"
        private const val KEY_VIBRATE = "vibrate"
        private const val KEY_FLASH_STROBE = "flash_strobe"
        private const val KEY_VOICE = "voice"
        private const val KEY_FRONT_CAM = "front_cam"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_CAL_CENTER_X = "cal_center_x"
        private const val KEY_CAL_BOTTOM_Y = "cal_bottom_y"
        private const val KEY_CAL_WIDTH = "cal_width"
        private const val KEY_CAL_HEIGHT = "cal_height"
    }
}
