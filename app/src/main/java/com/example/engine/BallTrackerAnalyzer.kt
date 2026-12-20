package com.example.engine

import android.graphics.Color
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.model.BallColorPreset
import com.example.model.BallSample
import com.example.model.LbwSettings
import com.example.model.LiveTrackingSnapshot
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Fast on-device CameraX frame analyzer that detects a moving cricket ball using
 * downsampled YUV_420_888 luma frame-differencing + HSV color segmentation.
 * Runs in <10ms per frame with zero external native dependencies.
 */
class BallTrackerAnalyzer(
    private val settingsProvider: () -> LbwSettings,
    private val isArmedProvider: () -> Boolean,
    private val onTrackingUpdate: (LiveTrackingSnapshot) -> Unit,
    private val onDeliveryCandidate: (List<BallSample>) -> Unit,
    private val onColorSampled: (Float) -> Unit
) : ImageAnalysis.Analyzer {

    private val gridW = 120
    private val gridH = 90
    private var prevLuma: IntArray? = null

    private val trail = ArrayDeque<BallSample>(40)
    private var lastBallSeenMs = 0L
    private var cooldownUntilMs = 0L
    private var fpsCounter = 0
    private var lastFpsTimestampMs = System.currentTimeMillis()
    private var currentFps = 0
    private val hsvTemp = FloatArray(3)

    @Volatile
    private var pendingSampleRequest: Pair<Float, Float>? = null

    fun requestColorSample(nx: Float, ny: Float) {
        pendingSampleRequest = nx.coerceIn(0f, 1f) to ny.coerceIn(0f, 1f)
    }

    fun resetTracking() {
        trail.clear()
        prevLuma = null
    }

    override fun analyze(image: ImageProxy) {
        try {
            val nowMs = System.currentTimeMillis()
            fpsCounter++
            if (nowMs - lastFpsTimestampMs >= 1000L) {
                currentFps = fpsCounter
                fpsCounter = 0
                lastFpsTimestampMs = nowMs
            }

            val settings = settingsProvider()
            val yPlane = image.planes[0]
            val uPlane = image.planes[1]
            val vPlane = image.planes[2]

            val yBuffer = yPlane.buffer
            val uBuffer = uPlane.buffer
            val vBuffer = vPlane.buffer

            val width = image.width
            val height = image.height
            val yRowStride = yPlane.rowStride
            val yPixelStride = yPlane.pixelStride
            val uRowStride = uPlane.rowStride
            val uPixelStride = uPlane.pixelStride
            val vRowStride = vPlane.rowStride
            val vPixelStride = vPlane.pixelStride
            val rotation = image.imageInfo.rotationDegrees

            // Handle live tap-to-calibrate ball color sampling
            pendingSampleRequest?.let { (tapNx, tapNy) ->
                pendingSampleRequest = null
                val (rawX, rawY) = displayToSensor(tapNx, tapNy, rotation, settings.useFrontCamera)
                val sx = (rawX * (width - 1)).toInt().coerceIn(0, width - 1)
                val sy = (rawY * (height - 1)).toInt().coerceIn(0, height - 1)
                val yVal = yBuffer.get(sy * yRowStride + sx * yPixelStride).toInt() and 0xFF
                val uvX = sx / 2
                val uvY = sy / 2
                val uVal = (uBuffer.get(uvY * uRowStride + uvX * uPixelStride).toInt() and 0xFF) - 128
                val vVal = (vBuffer.get(uvY * vRowStride + uvX * vPixelStride).toInt() and 0xFF) - 128
                yuvToHsv(yVal, uVal, vVal, hsvTemp)
                onColorSampled(hsvTemp[0])
            }

            if (!isArmedProvider()) {
                if (trail.isNotEmpty()) trail.clear()
                prevLuma = null
                onTrackingUpdate(
                    LiveTrackingSnapshot(
                        fps = currentFps,
                        statusText = "PAUSED",
                        cooldownRemainingSec = 0
                    )
                )
                return
            }

            val totalCells = gridW * gridH
            val currentLuma = IntArray(totalCells)
            val prev = prevLuma

            val preset = settings.ballColorPreset
            val targetHue = settings.customHue ?: preset.targetHue
            val hueTol = if (settings.customHue != null) settings.hueTolerance else preset.hueTolerance
            val minSat = if (settings.customHue != null) 0.25f else preset.minSaturation
            val minVal = if (settings.customHue != null) 0.20f else preset.minValue
            val motionThreshold = settings.motionThreshold.coerceIn(10, 75)

            var totalMatches = 0
            val cellSumX = IntArray(8 * 6)
            val cellSumY = IntArray(8 * 6)
            val cellCount = IntArray(8 * 6)

            for (gy in 0 until gridH) {
                val sy = (gy * height) / gridH
                val uvY = sy / 2
                val yRowOff = sy * yRowStride
                val uRowOff = uvY * uRowStride
                val vRowOff = uvY * vRowStride

                for (gx in 0 until gridW) {
                    val sx = (gx * width) / gridW
                    val idx = gy * gridW + gx
                    val yVal = yBuffer.get(yRowOff + sx * yPixelStride).toInt() and 0xFF
                    currentLuma[idx] = yVal

                    if (prev == null) continue
                    val delta = abs(yVal - prev[idx])
                    if (delta < motionThreshold) continue

                    val colorMatched = when {
                        preset == BallColorPreset.ANY_FAST_MOTION && settings.customHue == null -> true
                        preset == BallColorPreset.WHITE_BALL && settings.customHue == null -> {
                            val uvX = sx / 2
                            val uVal = (uBuffer.get(uRowOff + uvX * uPixelStride).toInt() and 0xFF) - 128
                            val vVal = (vBuffer.get(vRowOff + uvX * vPixelStride).toInt() and 0xFF) - 128
                            yuvToHsv(yVal, uVal, vVal, hsvTemp)
                            hsvTemp[2] >= minVal && hsvTemp[1] <= 0.30f
                        }
                        else -> {
                            val uvX = sx / 2
                            val uVal = (uBuffer.get(uRowOff + uvX * uPixelStride).toInt() and 0xFF) - 128
                            val vVal = (vBuffer.get(vRowOff + uvX * vPixelStride).toInt() and 0xFF) - 128
                            yuvToHsv(yVal, uVal, vVal, hsvTemp)
                            val hDist = LbwRuleEngine.hueDistance(hsvTemp[0], targetHue)
                            hDist <= hueTol && hsvTemp[1] >= minSat && hsvTemp[2] >= minVal
                        }
                    }

                    if (colorMatched) {
                        totalMatches++
                        val bx = (gx * 8) / gridW
                        val by = (gy * 6) / gridH
                        val bucket = by * 8 + bx
                        cellSumX[bucket] += gx
                        cellSumY[bucket] += gy
                        cellCount[bucket]++
                    }
                }
            }

            prevLuma = currentLuma

            val cooldownRemainingMs = (cooldownUntilMs - nowMs).coerceAtLeast(0L)
            val cooldownSec = ((cooldownRemainingMs + 999L) / 1000L).toInt()

            // Find strongest local bucket to isolate the ball from scattered room noise
            var bestBucket = -1
            var bestCount = 0
            for (b in cellCount.indices) {
                if (cellCount[b] > bestCount) {
                    bestCount = cellCount[b]
                    bestBucket = b
                }
            }

            // Reject whole-frame shake / auto-exposure jumps / person walking across screen
            val frameNotFlooded = totalMatches < (totalCells / 6)
            var activeSample: BallSample? = null
            if (frameNotFlooded && bestBucket >= 0 && bestCount >= settings.minBallPixels && bestCount <= 180) {
                val avgGx = cellSumX[bestBucket].toFloat() / bestCount
                val avgGy = cellSumY[bestBucket].toFloat() / bestCount
                val rawNx = avgGx / gridW.toFloat()
                val rawNy = avgGy / gridH.toFloat()
                val (dispX, dispY) = sensorToDisplay(rawNx, rawNy, rotation, settings.useFrontCamera)
                val radiusNorm = (sqrt(bestCount.toFloat() / totalCells) * 2.4f).coerceIn(0.015f, 0.08f)

                val candidate = BallSample(dispX, dispY, radiusNorm, nowMs)
                val prevSample = trail.lastOrNull()
                val jumpOk = prevSample == null || hypot(dispX - prevSample.x, dispY - prevSample.y) < 0.45f

                if (jumpOk) {
                    activeSample = candidate
                    trail.addLast(candidate)
                    while (trail.size > 36) trail.removeFirst()
                    lastBallSeenMs = nowMs

                    // Check if delivery enters/hits the batter's leg & stump zone
                    if (cooldownRemainingMs <= 0L && trail.size >= 4) {
                        val cal = settings.calibration
                        val inCorridor = dispX in (cal.leftX - 0.18f)..(cal.rightX + 0.18f) &&
                            dispY in (cal.topY - 0.12f)..(cal.bottomY + 0.14f)
                        val enoughTravel = hypot(
                            candidate.x - trail.first().x,
                            candidate.y - trail.first().y
                        ) >= 0.09f

                        if (inCorridor && enoughTravel) {
                            val snapshotPoints = trail.toList()
                            cooldownUntilMs = nowMs + settings.cooldownSeconds * 1000L
                            trail.clear()
                            onDeliveryCandidate(snapshotPoints)
                        }
                    }
                }
            }

            // Clear stale trail if ball hasn't been seen for >650ms
            if (trail.isNotEmpty() && nowMs - lastBallSeenMs > 650L) {
                trail.clear()
            }

            val status = when {
                cooldownSec > 0 -> "COOLDOWN ${cooldownSec}s"
                activeSample != null -> "TRACKING"
                else -> "ARMED"
            }

            onTrackingUpdate(
                LiveTrackingSnapshot(
                    fps = currentFps,
                    activeBall = activeSample,
                    trail = trail.toList(),
                    matchedPixels = totalMatches,
                    statusText = status,
                    cooldownRemainingSec = cooldownSec
                )
            )
        } finally {
            image.close()
        }
    }

    private fun yuvToHsv(y: Int, u: Int, v: Int, outHsv: FloatArray) {
        val r = (y + (1.370705f * v)).toInt().coerceIn(0, 255)
        val g = (y - (0.337633f * u) - (0.698001f * v)).toInt().coerceIn(0, 255)
        val b = (y + (1.732446f * u)).toInt().coerceIn(0, 255)
        Color.RGBToHSV(r, g, b, outHsv)
    }

    private fun sensorToDisplay(nx: Float, ny: Float, rotation: Int, mirror: Boolean): Pair<Float, Float> {
        val (rx, ry) = when (rotation) {
            90 -> (1f - ny) to nx
            180 -> (1f - nx) to (1f - ny)
            270 -> ny to (1f - nx)
            else -> nx to ny
        }
        return if (mirror) (1f - rx) to ry else rx to ry
    }

    private fun displayToSensor(dx: Float, dy: Float, rotation: Int, mirror: Boolean): Pair<Float, Float> {
        val mx = if (mirror) 1f - dx else dx
        return when (rotation) {
            90 -> dy to (1f - mx)
            180 -> (1f - mx) to (1f - dy)
            270 -> (1f - dy) to mx
            else -> mx to dy
        }
    }
}
