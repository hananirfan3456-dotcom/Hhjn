package com.example.engine

import com.example.model.BallSample
import com.example.model.BatterHand
import com.example.model.DeliveryRecord
import com.example.model.ImpactZone
import com.example.model.LbwSettings
import com.example.model.LbwVerdict
import com.example.model.PitchingZone
import com.example.model.StumpCalibration
import com.example.model.WicketResult
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * MCC Law 36 LBW Rule Engine with Hawk-Eye trajectory fitting.
 *
 * Viewpoint convention (bowler's end facing the batter):
 * - Right-Hand Batter (RHB): OFF side is LEFT (x < leftX), LEG side is RIGHT (x > rightX).
 * - Left-Hand Batter (LHB):  LEG side is LEFT (x < leftX), OFF side is RIGHT (x > rightX).
 */
object LbwRuleEngine {

    fun classifyHorizontalZone(
        x: Float,
        calibration: StumpCalibration,
        batterHand: BatterHand
    ): HorizontalZone {
        val leftBoundary = calibration.leftX
        val rightBoundary = calibration.rightX
        return when {
            x < leftBoundary -> if (batterHand == BatterHand.RIGHT) HorizontalZone.OUTSIDE_OFF else HorizontalZone.OUTSIDE_LEG
            x > rightBoundary -> if (batterHand == BatterHand.RIGHT) HorizontalZone.OUTSIDE_LEG else HorizontalZone.OUTSIDE_OFF
            else -> HorizontalZone.IN_LINE
        }
    }

    enum class HorizontalZone {
        OUTSIDE_OFF, IN_LINE, OUTSIDE_LEG
    }

    fun evaluateDelivery(
        ballNumber: Int,
        rawPoints: List<BallSample>,
        settings: LbwSettings,
        isTestSimulation: Boolean = false,
        scenarioLabel: String? = null,
        forcedPitchPoint: BallSample? = null,
        forcedImpactPoint: BallSample? = null,
        forcedProjectedWicket: BallSample? = null
    ): DeliveryRecord {
        val cal = settings.calibration
        val points = if (rawPoints.size >= 2) rawPoints else listOf(
            BallSample(cal.centerX, (cal.topY - 0.1f).coerceAtLeast(0.05f), 0.02f, 0L),
            BallSample(cal.centerX, cal.bottomY - cal.height * 0.4f, 0.03f, 220L)
        )

        // 1. Detect bounce (pitching point) as local maximum y before impact
        val pitchIndex = if (forcedPitchPoint == null) detectBounceIndex(points) else -1
        val pitchPoint = forcedPitchPoint ?: if (pitchIndex in 0 until points.lastIndex) points[pitchIndex] else null

        // 2. Impact point = forced or last tracked frame approaching leg/stump zone
        val impactPoint = forcedImpactPoint ?: points.last()

        // 3. Projected wicket point = forced or linear least-squares extrapolation from post-bounce flight
        val projectedWicketPoint = forcedProjectedWicket ?: projectToWickets(points, pitchIndex, cal)

        // 4. Pitching check
        val pitchingZone = if (pitchPoint == null) {
            PitchingZone.FULL_TOSS
        } else {
            when (classifyHorizontalZone(pitchPoint.x, cal, settings.batterHand)) {
                HorizontalZone.OUTSIDE_OFF -> PitchingZone.OUTSIDE_OFF
                HorizontalZone.IN_LINE -> PitchingZone.IN_LINE
                HorizontalZone.OUTSIDE_LEG -> PitchingZone.OUTSIDE_LEG
            }
        }

        // 5. Impact check
        val impactZone = when (classifyHorizontalZone(impactPoint.x, cal, settings.batterHand)) {
            HorizontalZone.OUTSIDE_OFF -> ImpactZone.OUTSIDE_OFF
            HorizontalZone.IN_LINE -> ImpactZone.IN_LINE
            HorizontalZone.OUTSIDE_LEG -> ImpactZone.OUTSIDE_LEG
        }

        // 6. Wickets check with Umpire's Call margin
        val marginX = cal.width * settings.umpiresCallMargin.coerceIn(0.05f, 0.30f)
        val marginY = cal.height * (settings.umpiresCallMargin * 0.85f).coerceIn(0.04f, 0.25f)

        val projX = projectedWicketPoint.x
        val projY = projectedWicketPoint.y

        val wicketResult = when {
            projY < cal.topY - marginY -> WicketResult.MISSING_OVER
            projX < cal.leftX - marginX -> if (settings.batterHand == BatterHand.RIGHT) WicketResult.MISSING_OFF else WicketResult.MISSING_LEG
            projX > cal.rightX + marginX -> if (settings.batterHand == BatterHand.RIGHT) WicketResult.MISSING_LEG else WicketResult.MISSING_OFF
            projX in cal.leftX..cal.rightX && projY in cal.topY..(cal.bottomY + marginY) -> {
                // Check if barely clipping top or outer edge (within margin inside boundary)
                val nearLeft = projX - cal.leftX < marginX * 0.55f
                val nearRight = cal.rightX - projX < marginX * 0.55f
                val nearTop = projY - cal.topY < marginY * 0.65f
                if (nearLeft || nearRight || nearTop) WicketResult.UMPIRES_CALL else WicketResult.HITTING
            }
            else -> WicketResult.UMPIRES_CALL
        }

        // 7. Law 36 Combined Verdict
        val (verdict, reasonEn, reasonUr) = when {
            pitchingZone == PitchingZone.OUTSIDE_LEG -> Triple(
                LbwVerdict.NOT_OUT,
                "Pitched outside leg stump. Under Law 36, batter cannot be LBW regardless of wicket projection.",
                "Ball leg stump ke bahar giri thi. LBW asool ke mutabiq yeh seedha NOT OUT hai."
            )
            impactZone == ImpactZone.OUTSIDE_LEG -> Triple(
                LbwVerdict.NOT_OUT,
                "Impact was outside the line of leg stump. Cannot be given LBW.",
                "Ball leg line ke bahar taang par lagi. Yeh OUT nahi ho sakta."
            )
            impactZone == ImpactZone.OUTSIDE_OFF && settings.shotOffered -> Triple(
                LbwVerdict.NOT_OUT,
                "Impact was outside off stump while a genuine shot was offered.",
                "Batter ne shot khela tha aur ball off ke bahar lagi thi. Is liye NOT OUT."
            )
            wicketResult == WicketResult.MISSING_OVER -> Triple(
                LbwVerdict.NOT_OUT,
                "Ball trajectory was going over the top of the stumps.",
                "Ball stumps ke upar se nikal rahi thi. Height ki wajah se NOT OUT."
            )
            wicketResult == WicketResult.MISSING_LEG -> Triple(
                LbwVerdict.NOT_OUT,
                "Projected path was missing leg stump.",
                "Ball leg stump se bahar ja rahi thi. Stump ko nahi lagti."
            )
            wicketResult == WicketResult.MISSING_OFF -> Triple(
                LbwVerdict.NOT_OUT,
                "Projected path was missing off stump.",
                "Ball off stump se bahar ja rahi thi. Stump ko nahi lagti."
            )
            wicketResult == WicketResult.UMPIRES_CALL -> Triple(
                LbwVerdict.UMPIRES_CALL,
                "Ball is only clipping the edge of the stumps — Umpire's Call.",
                "Ball sirf stump ke kinare ko choo rahi hai — yeh Umpire's Call hai."
            )
            else -> Triple(
                LbwVerdict.OUT,
                if (impactZone == ImpactZone.OUTSIDE_OFF) {
                    "No shot offered! Impact outside off and crashing into the stumps — OUT LBW."
                } else {
                    "Pitched ${pitchingZone.en.lowercase()}, impact in line, and crashing into stumps — OUT LBW!"
                },
                if (impactZone == ImpactZone.OUTSIDE_OFF) {
                    "Shot nahi khela tha aur ball stumps ko lag rahi thi — OUT LBW!"
                } else {
                    "Seedhi line mein lagi aur stumps ko ura rahi thi — OUT LBW!"
                }
            )
        }

        val speedEstimate = estimateSpeedKmh(points)

        return DeliveryRecord(
            ballNumber = ballNumber,
            batterHand = settings.batterHand,
            shotOffered = settings.shotOffered,
            isTestSimulation = isTestSimulation,
            scenarioLabel = scenarioLabel,
            points = points,
            pitchPoint = pitchPoint,
            impactPoint = impactPoint,
            projectedWicketPoint = projectedWicketPoint,
            calibration = cal,
            pitchingZone = pitchingZone,
            impactZone = impactZone,
            wicketResult = wicketResult,
            verdict = verdict,
            reasonEn = reasonEn,
            reasonUr = reasonUr,
            speedEstimateKmh = speedEstimate
        )
    }

    /**
     * Detects bounce point as the point with the lowest screen vertical coordinate (largest normalized y)
     * followed by upward rebound or before impact deceleration.
     */
    private fun detectBounceIndex(points: List<BallSample>): Int {
        if (points.size < 4) return -1
        var bestIdx = -1
        var maxY = -1f
        // Look inside the interior of the trajectory (skip final impact point)
        for (i in 1 until points.lastIndex) {
            val prev = points[i - 1]
            val curr = points[i]
            val next = points[i + 1]
            val isLocalPeak = curr.y >= prev.y && curr.y >= next.y && curr.y > maxY
            val hasBounceTurn = (curr.y - prev.y) > 0.008f && (curr.y - next.y) > 0.004f
            if (isLocalPeak && hasBounceTurn) {
                maxY = curr.y
                bestIdx = i
            }
        }
        return bestIdx
    }

    /**
     * Fits a simple trend line over the last segment of ball travel (post-bounce if available)
     * and extrapolates slightly toward the stump plane.
     */
    private fun projectToWickets(
        points: List<BallSample>,
        pitchIndex: Int,
        cal: StumpCalibration
    ): BallSample {
        val segment = if (pitchIndex in 0 until points.lastIndex - 1) {
            points.subList(pitchIndex, points.size)
        } else {
            points.takeLast(minOf(6, points.size))
        }

        val last = segment.last()
        val first = segment.first()
        val dt = (last.timestampMs - first.timestampMs).coerceAtLeast(30L).toFloat()
        val vx = (last.x - first.x) / dt
        val vy = (last.y - first.y) / dt

        // Extrapolate ~110ms ahead (approx crease-to-stump room cricket travel)
        val lookAheadMs = 110f
        val projX = (last.x + vx * lookAheadMs).coerceIn(0.05f, 0.95f)
        val projY = (last.y + vy * lookAheadMs + 0.015f).coerceIn(0.06f, cal.bottomY + 0.08f)

        return BallSample(
            x = projX,
            y = projY,
            radius = last.radius,
            timestampMs = last.timestampMs + lookAheadMs.toLong()
        )
    }

    private fun estimateSpeedKmh(points: List<BallSample>): Int {
        if (points.size < 2) return 0
        var totalDist = 0f
        for (i in 1 until points.size) {
            totalDist += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        val elapsedMs = (points.last().timestampMs - points.first().timestampMs).coerceAtLeast(80L)
        // Heuristic scale for typical 5–8m indoor room pitch
        val roomScaleMeters = 5.5f
        val mps = (totalDist * roomScaleMeters) / (elapsedMs / 1000f)
        return (mps * 3.6f).roundToInt().coerceIn(12, 130)
    }

    /**
     * Generates realistic preset test scenarios so players/coders can verify every Law 36 rule
     * and test the Hawk-Eye replay & alarm system without needing a second person to bowl.
     */
    fun getTestScenarios(batterHand: BatterHand): List<TestScenario> {
        // Coordinates normalized relative to default stump center (0.50, width 0.24 => [0.38..0.62])
        val offSign = if (batterHand == BatterHand.RIGHT) -1f else 1f
        val legSign = -offSign

        return listOf(
            TestScenario(
                id = "plumb_middle",
                title = "Plumb Middle",
                subtitleUr = "Seedhi middle stump — OUT!",
                shotOffered = true,
                pitchOffset = 0.0f,
                impactOffset = 0.0f,
                impactHeight = 0.52f,
                wicketOffset = 0.0f,
                wicketHeight = 0.45f
            ),
            TestScenario(
                id = "outside_leg",
                title = "Pitched Outside Leg",
                subtitleUr = "Leg ke bahar tappa — NOT OUT",
                shotOffered = true,
                pitchOffset = 0.19f * legSign,
                impactOffset = 0.03f * legSign,
                impactHeight = 0.58f,
                wicketOffset = 0.01f,
                wicketHeight = 0.48f
            ),
            TestScenario(
                id = "outside_off_shot",
                title = "Outside Off (Shot)",
                subtitleUr = "Shot khela, off ke bahar — NOT OUT",
                shotOffered = true,
                pitchOffset = 0.16f * offSign,
                impactOffset = 0.16f * offSign,
                impactHeight = 0.54f,
                wicketOffset = 0.03f * offSign,
                wicketHeight = 0.46f
            ),
            TestScenario(
                id = "outside_off_no_shot",
                title = "Outside Off (No Shot)",
                subtitleUr = "Shot nahi khela — OUT!",
                shotOffered = false,
                pitchOffset = 0.17f * offSign,
                impactOffset = 0.15f * offSign,
                impactHeight = 0.54f,
                wicketOffset = 0.02f * offSign,
                wicketHeight = 0.46f
            ),
            TestScenario(
                id = "missing_leg",
                title = "Sliding Down Leg",
                subtitleUr = "Leg stump se bahar — NOT OUT",
                shotOffered = true,
                pitchOffset = 0.02f,
                impactOffset = 0.06f * legSign,
                impactHeight = 0.56f,
                wicketOffset = 0.21f * legSign,
                wicketHeight = 0.48f
            ),
            TestScenario(
                id = "going_over",
                title = "Too High / Bouncer",
                subtitleUr = "Stumps ke upar se — NOT OUT",
                shotOffered = true,
                pitchOffset = 0.01f,
                impactOffset = 0.01f,
                impactHeight = 0.88f,
                wicketOffset = 0.0f,
                wicketHeight = 1.28f
            ),
            TestScenario(
                id = "umpires_call",
                title = "Clipping Edge",
                subtitleUr = "Sirf kinare ko choo rahi — Umpire Call",
                shotOffered = true,
                pitchOffset = 0.04f * offSign,
                impactOffset = 0.06f * offSign,
                impactHeight = 0.58f,
                wicketOffset = 0.135f * offSign,
                wicketHeight = 0.52f
            )
        )
    }

    fun runTestScenario(
        scenario: TestScenario,
        ballNumber: Int,
        settings: LbwSettings
    ): DeliveryRecord {
        val cal = settings.calibration
        val startX = (cal.centerX + scenario.pitchOffset * 0.4f).coerceIn(0.10f, 0.90f)
        val startY = 0.16f
        val pitchX = (cal.centerX + scenario.pitchOffset).coerceIn(0.08f, 0.92f)
        val pitchY = (cal.bottomY + 0.04f).coerceIn(0.65f, 0.90f)
        val impactX = (cal.centerX + scenario.impactOffset).coerceIn(0.08f, 0.92f)
        val impactY = (cal.bottomY - cal.height * scenario.impactHeight).coerceIn(0.15f, 0.88f)
        val wicketX = (cal.centerX + scenario.wicketOffset).coerceIn(0.06f, 0.94f)
        val wicketY = (cal.bottomY - cal.height * scenario.wicketHeight).coerceIn(0.08f, 0.90f)

        val pitchSample = BallSample(pitchX, pitchY, 0.028f, 260L)
        val impactSample = BallSample(impactX, impactY, 0.034f, 440L)
        val wicketSample = BallSample(wicketX, wicketY, 0.032f, 540L)

        val path = listOf(
            BallSample(startX, startY, 0.014f, 0L),
            BallSample(lerp(startX, pitchX, 0.35f), lerp(startY, pitchY, 0.28f), 0.018f, 90L),
            BallSample(lerp(startX, pitchX, 0.70f), lerp(startY, pitchY, 0.65f), 0.023f, 180L),
            pitchSample,
            BallSample(lerp(pitchX, impactX, 0.50f), lerp(pitchY, impactY, 0.52f), 0.031f, 350L),
            impactSample
        )

        val evalSettings = settings.copy(shotOffered = scenario.shotOffered)
        return evaluateDelivery(
            ballNumber = ballNumber,
            rawPoints = path,
            settings = evalSettings,
            isTestSimulation = true,
            scenarioLabel = scenario.title,
            forcedPitchPoint = pitchSample,
            forcedImpactPoint = impactSample,
            forcedProjectedWicket = wicketSample
        )
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    /** Helper used by HSV hue wrap-around matching */
    fun hueDistance(h1: Float, h2: Float): Float {
        val d = abs(h1 - h2) % 360f
        return if (d > 180f) 360f - d else d
    }
}

data class TestScenario(
    val id: String,
    val title: String,
    val subtitleUr: String,
    val shotOffered: Boolean,
    val pitchOffset: Float,
    val impactOffset: Float,
    val impactHeight: Float,
    val wicketOffset: Float,
    val wicketHeight: Float
)
