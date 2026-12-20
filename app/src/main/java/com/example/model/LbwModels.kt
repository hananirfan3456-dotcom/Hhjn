package com.example.model

import androidx.compose.ui.graphics.Color
import java.util.UUID

enum class LbwTab {
    LIVE, DRS, SETUP
}

enum class BatterHand(val shortLabel: String, val fullLabel: String, val urduLabel: String) {
    RIGHT("RHB", "Right-Hand Batter", "Right-Hander"),
    LEFT("LHB", "Left-Hand Batter", "Left-Hander")
}

enum class UiLanguage(val label: String) {
    BOTH("EN + UR"),
    ENGLISH("English"),
    ROMAN_URDU("Roman Urdu")
}

enum class BallColorPreset(
    val displayName: String,
    val urduName: String,
    val swatch: Color,
    val targetHue: Float,
    val hueTolerance: Float,
    val minSaturation: Float,
    val minValue: Float,
    val wrapRedHue: Boolean = false
) {
    RED_TAPE(
        displayName = "Red / Tape",
        urduName = "Laal Ball",
        swatch = Color(0xFFFF2A42),
        targetHue = 0f,
        hueTolerance = 18f,
        minSaturation = 0.38f,
        minValue = 0.25f,
        wrapRedHue = true
    ),
    TENNIS_YELLOW(
        displayName = "Tennis Green",
        urduName = "Peeli Tennis",
        swatch = Color(0xFFC6FF00),
        targetHue = 68f,
        hueTolerance = 26f,
        minSaturation = 0.30f,
        minValue = 0.32f
    ),
    BLUE_BALL(
        displayName = "Blue Ball",
        urduName = "Neeli Ball",
        swatch = Color(0xFF29B6F6),
        targetHue = 205f,
        hueTolerance = 26f,
        minSaturation = 0.32f,
        minValue = 0.26f
    ),
    WHITE_BALL(
        displayName = "White Ball",
        urduName = "Safed Ball",
        swatch = Color(0xFFF5F7FA),
        targetHue = 0f,
        hueTolerance = 180f,
        minSaturation = 0.0f,
        minValue = 0.72f
    ),
    ANY_FAST_MOTION(
        displayName = "Any Color",
        urduName = "Koi Bhi Rang",
        swatch = Color(0xFF00E676),
        targetHue = 0f,
        hueTolerance = 180f,
        minSaturation = 0.0f,
        minValue = 0.12f
    )
}

enum class AlarmSoundMode(val displayName: String, val urduName: String) {
    SIREN("Stadium Siren", "Tez Siren"),
    HORN("Umpire Horn", "Umpire Horn"),
    PULSE("Rapid Beep", "Tez Beep")
}

enum class PitchingZone(val en: String, val ur: String) {
    IN_LINE("IN LINE", "SEEDHI (IN LINE)"),
    OUTSIDE_OFF("OUTSIDE OFF", "OFF KE BAHAR"),
    OUTSIDE_LEG("OUTSIDE LEG", "LEG KE BAHAR"),
    FULL_TOSS("FULL TOSS", "BINA TAPPA")
}

enum class ImpactZone(val en: String, val ur: String) {
    IN_LINE("IN LINE", "STUMPS KE SAMNE"),
    OUTSIDE_OFF("OUTSIDE OFF", "OFF KE BAHAR"),
    OUTSIDE_LEG("OUTSIDE LEG", "LEG KE BAHAR")
}

enum class WicketResult(val en: String, val ur: String) {
    HITTING("HITTING", "STUMP KO LAG RAHI HAI"),
    UMPIRES_CALL("UMPIRE'S CALL", "KINARA / UMPIRE CALL"),
    MISSING_LEG("MISSING LEG", "LEG SE BAHAR"),
    MISSING_OFF("MISSING OFF", "OFF SE BAHAR"),
    MISSING_OVER("GOING OVER", "UPAR SE JA RAHI HAI")
}

enum class LbwVerdict(val en: String, val ur: String) {
    OUT("OUT! LBW", "OUT! LBW HAI"),
    UMPIRES_CALL("UMPIRE'S CALL", "UMPIRE'S CALL"),
    NOT_OUT("NOT OUT", "NOT OUT")
}

data class StumpCalibration(
    val centerX: Float = 0.50f,
    val bottomY: Float = 0.78f,
    val width: Float = 0.24f,
    val height: Float = 0.30f
) {
    val leftX: Float get() = (centerX - width / 2f).coerceIn(0.05f, 0.90f)
    val rightX: Float get() = (centerX + width / 2f).coerceIn(0.10f, 0.95f)
    val topY: Float get() = (bottomY - height).coerceIn(0.08f, 0.85f)
}

data class BallSample(
    val x: Float,
    val y: Float,
    val radius: Float = 0.025f,
    val timestampMs: Long = 0L
)

data class DeliveryRecord(
    val id: String = UUID.randomUUID().toString(),
    val ballNumber: Int,
    val timestampMs: Long = System.currentTimeMillis(),
    val batterHand: BatterHand,
    val shotOffered: Boolean,
    val isTestSimulation: Boolean = false,
    val scenarioLabel: String? = null,
    val points: List<BallSample>,
    val pitchPoint: BallSample?,
    val impactPoint: BallSample,
    val projectedWicketPoint: BallSample,
    val calibration: StumpCalibration,
    val pitchingZone: PitchingZone,
    val impactZone: ImpactZone,
    val wicketResult: WicketResult,
    val verdict: LbwVerdict,
    val reasonEn: String,
    val reasonUr: String,
    val speedEstimateKmh: Int = 0
)

data class LbwSettings(
    val batterHand: BatterHand = BatterHand.RIGHT,
    val shotOffered: Boolean = true,
    val ballColorPreset: BallColorPreset = BallColorPreset.RED_TAPE,
    val customHue: Float? = null,
    val hueTolerance: Float = 20f,
    val motionThreshold: Int = 26,
    val minBallPixels: Int = 4,
    val umpiresCallMargin: Float = 0.14f,
    val cooldownSeconds: Int = 3,
    val alarmSoundMode: AlarmSoundMode = AlarmSoundMode.SIREN,
    val alarmDurationSeconds: Int = 5,
    val alarmOnUmpiresCall: Boolean = false,
    val appealBeepOnSuspectedBall: Boolean = true,
    val vibrateEnabled: Boolean = true,
    val flashStrobeEnabled: Boolean = true,
    val voiceAnnouncementEnabled: Boolean = true,
    val useFrontCamera: Boolean = false,
    val language: UiLanguage = UiLanguage.BOTH,
    val calibration: StumpCalibration = StumpCalibration()
)

data class LiveTrackingSnapshot(
    val fps: Int = 0,
    val activeBall: BallSample? = null,
    val trail: List<BallSample> = emptyList(),
    val matchedPixels: Int = 0,
    val statusText: String = "ARMED",
    val cooldownRemainingSec: Int = 0
)

enum class HistoryFilter(val label: String) {
    ALL("All"),
    OUT("OUT"),
    UMPIRES_CALL("Umpire"),
    NOT_OUT("Not Out")
}
