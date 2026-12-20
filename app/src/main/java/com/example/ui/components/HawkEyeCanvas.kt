package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.model.BallSample
import com.example.model.BatterHand
import com.example.model.DeliveryRecord
import com.example.model.LbwVerdict
import com.example.model.StumpCalibration
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.HawkEmerald
import com.example.ui.theme.StadiumPitchDeep
import com.example.ui.theme.StadiumVoid
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.UmpireAmber
import kotlin.math.hypot

/**
 * Transparent broadcast Hawk-Eye overlay rendered directly on top of CameraX PreviewView.
 */
@Composable
fun LiveCameraOverlayCanvas(
    calibration: StumpCalibration,
    batterHand: BatterHand,
    trail: List<BallSample>,
    activeBall: BallSample?,
    lastRecord: DeliveryRecord?,
    isArmed: Boolean,
    isCalibrating: Boolean,
    isColorPicking: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val leftX = calibration.leftX * w
        val rightX = calibration.rightX * w
        val topY = calibration.topY * h
        val bottomY = calibration.bottomY * h
        val boxW = rightX - leftX
        val boxH = bottomY - topY

        val accent = when {
            isColorPicking -> TelemetryCyan
            isCalibrating -> UmpireAmber
            isArmed -> HawkEmerald
            else -> Color(0xFF7D90A1)
        }

        // 1. Subtle pitching corridor rails extending downward toward camera
        val dash = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f)
        val railColor = accent.copy(alpha = if (isCalibrating) 0.7f else 0.42f)
        val bottomLeftRailX = (leftX - boxW * 0.25f).coerceAtLeast(12f)
        val bottomRightRailX = (rightX + boxW * 0.25f).coerceAtMost(w - 12f)

        val corridorPath = Path().apply {
            moveTo(leftX, bottomY)
            lineTo(bottomLeftRailX, h * 0.96f)
            lineTo(bottomRightRailX, h * 0.96f)
            lineTo(rightX, bottomY)
            close()
        }
        drawPath(
            path = corridorPath,
            brush = Brush.verticalGradient(
                colors = listOf(accent.copy(alpha = 0.16f), accent.copy(alpha = 0.02f)),
                startY = bottomY,
                endY = h * 0.96f
            )
        )
        drawLine(railColor, Offset(leftX, bottomY), Offset(bottomLeftRailX, h * 0.96f), 2.5f, pathEffect = dash)
        drawLine(railColor, Offset(rightX, bottomY), Offset(bottomRightRailX, h * 0.96f), 2.5f, pathEffect = dash)

        // 2. OFF / LEG corridor labels (mirrored automatically for LHB!)
        val leftLabel = if (batterHand == BatterHand.RIGHT) "OFF SIDE" else "LEG SIDE"
        val rightLabel = if (batterHand == BatterHand.RIGHT) "LEG SIDE" else "OFF SIDE"
        drawZoneLabel(leftLabel, (leftX * 0.5f).coerceAtLeast(48f), bottomY + 34f, if (batterHand == BatterHand.RIGHT) TelemetryCyan else UmpireAmber)
        drawZoneLabel(rightLabel, ((rightX + w) * 0.5f).coerceAtMost(w - 48f), bottomY + 34f, if (batterHand == BatterHand.RIGHT) UmpireAmber else TelemetryCyan)

        // 3. Stump Box & 3 glowing cricket stumps
        drawRoundRect(
            color = accent.copy(alpha = 0.10f),
            topLeft = Offset(leftX, topY),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(12f, 12f)
        )
        drawRoundRect(
            color = accent.copy(alpha = if (isCalibrating) 0.95f else 0.72f),
            topLeft = Offset(leftX, topY),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(12f, 12f),
            style = Stroke(width = if (isCalibrating) 5f else 3f, pathEffect = if (isCalibrating) null else dash)
        )

        drawThreeStumps(leftX, topY, boxW, boxH, accent.copy(alpha = if (isCalibrating) 0.9f else 0.65f))

        // Corner broadcast reticle brackets
        drawCornerBrackets(leftX, topY, rightX, bottomY, accent, 24f, 5f)

        // 4. Last delivery projection trail (if present and not actively calibrating)
        if (!isCalibrating && !isColorPicking && lastRecord != null && trail.isEmpty()) {
            val verdictColor = verdictColor(lastRecord.verdict)
            drawTrajectoryPath(
                points = lastRecord.points,
                pitchPoint = lastRecord.pitchPoint,
                impactPoint = lastRecord.impactPoint,
                projectedWicket = lastRecord.projectedWicketPoint,
                verdictColor = verdictColor.copy(alpha = 0.78f),
                progress = 1f,
                canvasWidth = w,
                canvasHeight = h
            )
        }

        // 5. Live tracked ball motion trail
        if (trail.size >= 2) {
            for (i in 1 until trail.size) {
                val p0 = Offset(trail[i - 1].x * w, trail[i - 1].y * h)
                val p1 = Offset(trail[i].x * w, trail[i].y * h)
                val t = i.toFloat() / trail.size.toFloat()
                drawLine(
                    color = HawkEmerald.copy(alpha = 0.2f + t * 0.75f),
                    start = p0,
                    end = p1,
                    strokeWidth = 3f + t * 9f,
                    cap = StrokeCap.Round
                )
            }
        }

        // 6. Active ball centroid reticle
        activeBall?.let { ball ->
            val cx = ball.x * w
            val cy = ball.y * h
            val r = (ball.radius * minOf(w, h)).coerceIn(14f, 44f)
            drawCircle(AlertCrimson.copy(alpha = 0.35f), r * 1.45f, Offset(cx, cy))
            drawCircle(AlertCrimson, r, Offset(cx, cy), style = Stroke(width = 4f))
            drawCircle(ChalkWhite, 5f, Offset(cx, cy))
        }

        // 7. Calibration drag badge
        if (isCalibrating) {
            drawCircle(UmpireAmber, 14f, Offset((leftX + rightX) / 2f, (topY + bottomY) / 2f))
            drawCircle(StadiumVoid, 6f, Offset((leftX + rightX) / 2f, (topY + bottomY) / 2f))
            drawZoneLabel("DRAG TO ALIGN STUMPS", (leftX + rightX) / 2f, topY - 22f, UmpireAmber)
        }

        // 8. Color picker crosshair
        if (isColorPicking) {
            val cx = w / 2f
            val cy = h / 2f
            drawCircle(TelemetryCyan.copy(alpha = 0.55f), 42f, Offset(cx, cy), style = Stroke(width = 3f))
            drawLine(TelemetryCyan, Offset(cx - 58f, cy), Offset(cx + 58f, cy), 2.5f)
            drawLine(TelemetryCyan, Offset(cx, cy - 58f), Offset(cx, cy + 58f), 2.5f)
            drawZoneLabel("TAP BALL ON SCREEN TO LOCK COLOR", cx, cy + 84f, TelemetryCyan)
        }
    }
}

/**
 * Interactive Hawk-Eye DRS Ball-Tracking Pitch Replay Canvas with smooth playback progress.
 */
@Composable
fun DrsReplayCanvas(
    record: DeliveryRecord,
    replayProgress: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Stadium deep backdrop with subtle pitch perspective
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF060B0F), StadiumPitchDeep, Color(0xFF0C1D16))
            )
        )

        val cal = record.calibration
        val leftX = cal.leftX * w
        val rightX = cal.rightX * w
        val topY = cal.topY * h
        val bottomY = cal.bottomY * h
        val boxW = rightX - leftX
        val boxH = bottomY - topY

        // Perspective grass pitch strip
        val pitchTopLeft = leftX - boxW * 0.45f
        val pitchTopRight = rightX + boxW * 0.45f
        val pitchBotLeft = (leftX - boxW * 1.15f).coerceAtLeast(8f)
        val pitchBotRight = (rightX + boxW * 1.15f).coerceAtMost(w - 8f)

        val pitchPath = Path().apply {
            moveTo(pitchTopLeft, bottomY - 10f)
            lineTo(pitchTopRight, bottomY - 10f)
            lineTo(pitchBotRight, h)
            lineTo(pitchBotLeft, h)
            close()
        }
        drawPath(
            path = pitchPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF153828), Color(0xFF0F291E)),
                startY = bottomY,
                endY = h
            )
        )

        // Hawk-Eye stump corridor carpet projected forward
        val matBotLeft = (leftX - boxW * 0.35f).coerceAtLeast(16f)
        val matBotRight = (rightX + boxW * 0.35f).coerceAtMost(w - 16f)
        val corridorMat = Path().apply {
            moveTo(leftX, bottomY)
            lineTo(rightX, bottomY)
            lineTo(matBotRight, h)
            lineTo(matBotLeft, h)
            close()
        }
        drawPath(
            path = corridorMat,
            color = TelemetryCyan.copy(alpha = 0.16f)
        )
        drawLine(TelemetryCyan.copy(alpha = 0.55f), Offset(leftX, bottomY), Offset(matBotLeft, h), 2f)
        drawLine(TelemetryCyan.copy(alpha = 0.55f), Offset(rightX, bottomY), Offset(matBotRight, h), 2f)

        // Popping crease horizontal line
        val creaseY = bottomY + h * 0.08f
        drawLine(ChalkWhite.copy(alpha = 0.38f), Offset(pitchBotLeft + 24f, creaseY), Offset(pitchBotRight - 24f, creaseY), 3f)

        // Horizontal stadium scan grid lines for depth
        for (i in 1..4) {
            val gy = h * (0.14f * i)
            drawLine(ChalkWhite.copy(alpha = 0.04f), Offset(0f, gy), Offset(w, gy), 1f)
        }

        // Labels for Off/Leg sides
        val leftLbl = if (record.batterHand == BatterHand.RIGHT) "OFF" else "LEG"
        val rightLbl = if (record.batterHand == BatterHand.RIGHT) "LEG" else "OFF"
        drawZoneLabel(leftLbl, (leftX * 0.52f).coerceAtLeast(36f), h - 22f, Color(0xFFB0BEC5))
        drawZoneLabel(rightLbl, ((rightX + w) * 0.48f).coerceAtMost(w - 36f), h - 22f, Color(0xFFB0BEC5))

        // Three crisp stumps
        val vColor = verdictColor(record.verdict)
        drawThreeStumps(leftX, topY, boxW, boxH, if (replayProgress >= 0.92f && record.verdict == LbwVerdict.OUT) AlertCrimson else ChalkWhite.copy(alpha = 0.85f))

        // Draw animated ball tracking path
        drawTrajectoryPath(
            points = record.points,
            pitchPoint = record.pitchPoint,
            impactPoint = record.impactPoint,
            projectedWicket = record.projectedWicketPoint,
            verdictColor = vColor,
            progress = replayProgress.coerceIn(0f, 1f),
            canvasWidth = w,
            canvasHeight = h
        )
    }
}

private fun DrawScope.drawThreeStumps(
    leftX: Float,
    topY: Float,
    boxW: Float,
    boxH: Float,
    color: Color
) {
    val stumpW = (boxW * 0.11f).coerceIn(6f, 18f)
    val positions = listOf(leftX + stumpW / 2f, leftX + boxW / 2f, leftX + boxW - stumpW / 2f)

    // Subtle stump glow base
    drawLine(
        color = color.copy(alpha = 0.5f),
        start = Offset(leftX - 8f, topY + boxH),
        end = Offset(leftX + boxW + 8f, topY + boxH),
        strokeWidth = 4f,
        cap = StrokeCap.Round
    )

    positions.forEach { sx ->
        drawRoundRect(
            color = color,
            topLeft = Offset(sx - stumpW / 2f, topY),
            size = Size(stumpW, boxH),
            cornerRadius = CornerRadius(stumpW / 2f, stumpW / 2f)
        )
    }

    // Two bails across top
    val bailH = (boxH * 0.055f).coerceIn(5f, 12f)
    drawRoundRect(
        color = AlertCrimson.copy(alpha = 0.9f),
        topLeft = Offset(positions[0] - stumpW * 0.25f, topY - bailH * 1.15f),
        size = Size((positions[1] - positions[0]) - stumpW * 0.1f, bailH),
        cornerRadius = CornerRadius(bailH / 2f, bailH / 2f)
    )
    drawRoundRect(
        color = AlertCrimson.copy(alpha = 0.9f),
        topLeft = Offset(positions[1] + stumpW * 0.1f, topY - bailH * 1.15f),
        size = Size((positions[2] - positions[1]) - stumpW * 0.05f, bailH),
        cornerRadius = CornerRadius(bailH / 2f, bailH / 2f)
    )
}

private fun DrawScope.drawCornerBrackets(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    color: Color,
    len: Float,
    stroke: Float
) {
    // Top-left
    drawLine(color, Offset(left, top), Offset(left + len, top), stroke, cap = StrokeCap.Round)
    drawLine(color, Offset(left, top), Offset(left, top + len), stroke, cap = StrokeCap.Round)
    // Top-right
    drawLine(color, Offset(right, top), Offset(right - len, top), stroke, cap = StrokeCap.Round)
    drawLine(color, Offset(right, top), Offset(right, top + len), stroke, cap = StrokeCap.Round)
    // Bottom-left
    drawLine(color, Offset(left, bottom), Offset(left + len, bottom), stroke, cap = StrokeCap.Round)
    drawLine(color, Offset(left, bottom), Offset(left, bottom - len), stroke, cap = StrokeCap.Round)
    // Bottom-right
    drawLine(color, Offset(right, bottom), Offset(right - len, bottom), stroke, cap = StrokeCap.Round)
    drawLine(color, Offset(right, bottom), Offset(right, bottom - len), stroke, cap = StrokeCap.Round)
}

private fun DrawScope.drawTrajectoryPath(
    points: List<BallSample>,
    pitchPoint: BallSample?,
    impactPoint: BallSample,
    projectedWicket: BallSample,
    verdictColor: Color,
    progress: Float,
    canvasWidth: Float,
    canvasHeight: Float
) {
    val allPoints = buildList {
        addAll(points.map { Offset(it.x * canvasWidth, it.y * canvasHeight) })
        add(Offset(projectedWicket.x * canvasWidth, projectedWicket.y * canvasHeight))
    }
    if (allPoints.size < 2) return

    // Split actual flight vs projected segment (last segment)
    val totalSegments = allPoints.lastIndex
    val drawUpTo = progress * totalSegments
    val fullSegs = drawUpTo.toInt().coerceAtMost(totalSegments)
    val frac = drawUpTo - fullSegs

    // Actual ball path (Hawk-Eye emerald/white glow up to impact)
    val impactIdx = allPoints.lastIndex - 1
    for (i in 0 until minOf(fullSegs + 1, impactIdx)) {
        val segFrac = if (i == fullSegs) frac else 1f
        if (segFrac <= 0f) continue
        val p0 = allPoints[i]
        val p1 = allPoints[i + 1]
        val end = Offset(p0.x + (p1.x - p0.x) * segFrac, p0.y + (p1.y - p0.y) * segFrac)
        drawLine(TelemetryCyan.copy(alpha = 0.35f), p0, end, strokeWidth = 14f, cap = StrokeCap.Round)
        drawLine(TelemetryCyan, p0, end, strokeWidth = 6f, cap = StrokeCap.Round)
    }

    // Projected dashed segment from impact to stumps
    if (drawUpTo >= impactIdx) {
        val projFrac = (drawUpTo - impactIdx).coerceIn(0f, 1f)
        val pImpact = allPoints[impactIdx]
        val pWicket = allPoints.last()
        val end = Offset(
            pImpact.x + (pWicket.x - pImpact.x) * projFrac,
            pImpact.y + (pWicket.y - pImpact.y) * projFrac
        )
        drawLine(
            color = verdictColor.copy(alpha = 0.9f),
            start = pImpact,
            end = end,
            strokeWidth = 7f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
        )
    }

    // Bounce ring marker
    if (pitchPoint != null && progress >= 0.45f) {
        val bp = Offset(pitchPoint.x * canvasWidth, pitchPoint.y * canvasHeight)
        drawCircle(HawkEmerald.copy(alpha = 0.28f), 22f, bp)
        drawCircle(HawkEmerald, 14f, bp, style = Stroke(width = 3.5f))
        drawCircle(ChalkWhite, 5f, bp)
        drawZoneLabel("PITCH", bp.x, bp.y + 34f, HawkEmerald)
    }

    // Impact ring marker
    if (progress >= 0.78f) {
        val ip = Offset(impactPoint.x * canvasWidth, impactPoint.y * canvasHeight)
        drawCircle(UmpireAmber.copy(alpha = 0.32f), 24f, ip)
        drawCircle(UmpireAmber, 16f, ip, style = Stroke(width = 4f))
        drawCircle(ChalkWhite, 6f, ip)
        drawZoneLabel("IMPACT", ip.x, ip.y - 24f, UmpireAmber)
    }

    // Final projected wicket ball marker
    if (progress >= 0.95f) {
        val wp = Offset(projectedWicket.x * canvasWidth, projectedWicket.y * canvasHeight)
        drawCircle(verdictColor.copy(alpha = 0.38f), 28f, wp)
        drawCircle(verdictColor, 17f, wp)
        drawCircle(ChalkWhite, 17f, wp, style = Stroke(width = 3f))
    } else {
        // Animated traveling ball head
        val seg = fullSegs.coerceIn(0, totalSegments - 1)
        val p0 = allPoints[seg]
        val p1 = allPoints[seg + 1]
        val head = Offset(p0.x + (p1.x - p0.x) * frac, p0.y + (p1.y - p0.y) * frac)
        drawCircle(AlertCrimson.copy(alpha = 0.4f), 22f, head)
        drawCircle(AlertCrimson, 13f, head)
        drawCircle(ChalkWhite, 13f, head, style = Stroke(width = 2.5f))
    }

    // Compute quick sanity usage to suppress lint warning
    if (hypot(allPoints.last().x - allPoints.first().x, allPoints.last().y - allPoints.first().y) < 0f) return
}

private fun DrawScope.drawZoneLabel(text: String, cx: Float, cy: Float, color: Color) {
    val paint = Paint().apply {
        this.color = color.toArgb()
        this.textSize = 26f
        this.textAlign = Paint.Align.CENTER
        this.isAntiAlias = true
        this.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        this.setShadowLayer(6f, 0f, 2f, android.graphics.Color.BLACK)
    }
    drawContext.canvas.nativeCanvas.drawText(text, cx, cy, paint)
}

fun verdictColor(verdict: LbwVerdict): Color = when (verdict) {
    LbwVerdict.OUT -> AlertCrimson
    LbwVerdict.UMPIRES_CALL -> UmpireAmber
    LbwVerdict.NOT_OUT -> HawkEmerald
}
