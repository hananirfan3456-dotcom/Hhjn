package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.DeliveryRecord
import com.example.model.ImpactZone
import com.example.model.LbwVerdict
import com.example.model.PitchingZone
import com.example.model.UiLanguage
import com.example.model.WicketResult
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.AlertCrimsonDeep
import com.example.ui.theme.ChalkMuted
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.HawkEmerald
import com.example.ui.theme.StadiumOutline
import com.example.ui.theme.StadiumSurface
import com.example.ui.theme.StadiumVoid
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.UmpireAmber

/**
 * Full TV-Broadcast style real-time DRS Review Overlay triggered immediately when a ball
 * hits near the leg/pad. Sequentially checks:
 *  Stage 0 -> Appeal Alert / Ball Tracking
 *  Stage 1 -> PITCHING locked
 *  Stage 2 -> IMPACT locked
 *  Stage 3 -> WICKETS locked
 *  Stage 4 -> Final OUT / NOT OUT / UMPIRE'S CALL verdict + clear EN/Urdu reason!
 */
@Composable
fun LiveDrsReviewOverlay(
    record: DeliveryRecord,
    stage: Int,
    isAlarmRinging: Boolean,
    language: UiLanguage,
    onStopAlarm: () -> Unit,
    onDismissToLive: () -> Unit,
    onOpenFullDrs: () -> Unit
) {
    val replayProgress = remember(record.id) { Animatable(0f) }
    LaunchedEffect(record.id) {
        replayProgress.snapTo(0f)
        replayProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1550, easing = FastOutSlowInEasing)
        )
    }

    val isUr = language == UiLanguage.ROMAN_URDU
    val verdictRevealed = stage >= 4
    val vColor = verdictColor(record.verdict)

    val infinite = rememberInfiniteTransition(label = "drs_overlay_pulse")
    val strobeBg by infinite.animateColor(
        initialValue = when {
            verdictRevealed && record.verdict == LbwVerdict.OUT && isAlarmRinging -> AlertCrimson.copy(alpha = 0.72f)
            verdictRevealed && record.verdict == LbwVerdict.OUT -> AlertCrimsonDeep.copy(alpha = 0.65f)
            verdictRevealed && record.verdict == LbwVerdict.NOT_OUT -> StadiumVoid.copy(alpha = 0.86f)
            verdictRevealed && record.verdict == LbwVerdict.UMPIRES_CALL -> UmpireAmber.copy(alpha = 0.42f)
            else -> StadiumVoid.copy(alpha = 0.84f)
        },
        targetValue = when {
            verdictRevealed && record.verdict == LbwVerdict.OUT && isAlarmRinging -> AlertCrimsonDeep.copy(alpha = 0.84f)
            else -> StadiumVoid.copy(alpha = 0.86f)
        },
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 340, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drs_bg_pulse"
    )

    val borderAccent = when {
        !verdictRevealed -> TelemetryCyan
        else -> vColor
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(strobeBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = StadiumVoid.copy(alpha = 0.95f),
            border = BorderStroke(if (verdictRevealed) 2.5.dp else 1.5.dp, borderAccent),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Pill: APPEAL! CHECKING LBW -> REVIEW COMPLETE
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = borderAccent.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, borderAccent.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (verdictRevealed) Icons.Filled.TrackChanges else Icons.Filled.NotificationsActive,
                                contentDescription = "DRS Review Status",
                                tint = borderAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = when {
                                    !verdictRevealed && isUr -> "APPEAL! LBW CHECK HO RAHA HAI"
                                    !verdictRevealed -> "APPEAL! CHECKING LBW..."
                                    record.isTestSimulation -> "DEMO REVIEW • BALL #${record.ballNumber}"
                                    else -> "LIVE REVIEW • BALL #${record.ballNumber}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = ChalkWhite
                            )
                        }
                    }

                    Text(
                        text = record.batterHand.shortLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ChalkMuted
                    )
                }

                // Live Animated Hawk-Eye Ball Tracking View
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .clip(RoundedCornerShape(16.dp))
                ) {
                    DrsReplayCanvas(
                        record = record,
                        replayProgress = replayProgress.value
                    )
                    if (record.speedEstimateKmh > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = StadiumVoid.copy(alpha = 0.80f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "${record.speedEstimateKmh} km/h",
                                style = MaterialTheme.typography.labelSmall,
                                color = TelemetryCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Sequential 3-Step TV DRS Checklist: Pitching -> Impact -> Wickets
                val pitchFailed = record.pitchingZone == PitchingZone.OUTSIDE_LEG
                val impactFailed = record.impactZone == ImpactZone.OUTSIDE_LEG ||
                    (record.impactZone == ImpactZone.OUTSIDE_OFF && record.shotOffered)
                val wicketColor = when (record.wicketResult) {
                    WicketResult.HITTING -> AlertCrimson
                    WicketResult.UMPIRES_CALL -> UmpireAmber
                    else -> HawkEmerald
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DrsStepRow(
                        stepNum = "1",
                        label = if (isUr) "PITCHING (TAPPA)" else "PITCHING",
                        resolved = stage >= 1,
                        active = stage == 0,
                        valueText = if (isUr) record.pitchingZone.ur else record.pitchingZone.en,
                        accent = if (pitchFailed) HawkEmerald else AlertCrimson,
                        statusIconType = if (pitchFailed) StepStatusIcon.SAFE else StepStatusIcon.OUT_RISK
                    )
                    DrsStepRow(
                        stepNum = "2",
                        label = if (isUr) "IMPACT (TAANG)" else "IMPACT",
                        resolved = stage >= 2,
                        active = stage == 1,
                        valueText = if (isUr) record.impactZone.ur else record.impactZone.en,
                        accent = if (impactFailed) HawkEmerald else AlertCrimson,
                        statusIconType = if (impactFailed) StepStatusIcon.SAFE else StepStatusIcon.OUT_RISK
                    )
                    DrsStepRow(
                        stepNum = "3",
                        label = if (isUr) "WICKETS (STUMP)" else "WICKETS",
                        resolved = stage >= 3,
                        active = stage == 2,
                        valueText = if (isUr) record.wicketResult.ur else record.wicketResult.en,
                        accent = wicketColor,
                        statusIconType = when (record.wicketResult) {
                            WicketResult.HITTING -> StepStatusIcon.OUT_RISK
                            WicketResult.UMPIRES_CALL -> StepStatusIcon.UMPIRE
                            else -> StepStatusIcon.SAFE
                        }
                    )
                }

                // Final Verdict Stamp + Clear Reason Box
                AnimatedVisibility(
                    visible = verdictRevealed,
                    enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.88f, animationSpec = tween(260))
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = vColor.copy(alpha = 0.16f),
                        border = BorderStroke(2.dp, vColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isUr) record.verdict.ur else record.verdict.en,
                                style = MaterialTheme.typography.displayMedium,
                                color = vColor,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("drs_final_verdict_text")
                            )
                            Text(
                                text = if (isUr) "WAJAH (REASON):" else "DECISION REASON:",
                                style = MaterialTheme.typography.labelSmall,
                                color = ChalkMuted
                            )
                            Text(
                                text = when (language) {
                                    UiLanguage.ENGLISH -> record.reasonEn
                                    UiLanguage.ROMAN_URDU -> record.reasonUr
                                    UiLanguage.BOTH -> "${record.reasonUr}\n${record.reasonEn}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChalkWhite,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("drs_verdict_reason_text")
                            )
                        }
                    }
                }

                // Action Buttons
                if (isAlarmRinging) {
                    Button(
                        onClick = onStopAlarm,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ChalkWhite,
                            contentColor = StadiumVoid
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("stop_alarm_button")
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = "Stop alarm", modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("STOP ALARM", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDismissToLive,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (verdictRevealed) HawkEmerald else StadiumSurface,
                            contentColor = if (verdictRevealed) StadiumVoid else ChalkWhite
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.25f)
                            .height(50.dp)
                            .testTag("dismiss_review_next_ball_button")
                    ) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Next ball live camera", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isUr) "AGLI BALL" else "NEXT BALL",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenFullDrs,
                        border = BorderStroke(1.dp, ChalkWhite.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ChalkWhite),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("view_drs_from_alarm_button")
                    ) {
                        Icon(Icons.Filled.TrackChanges, contentDescription = "Open DRS Replay", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("FULL DRS", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

private enum class StepStatusIcon { SAFE, OUT_RISK, UMPIRE }

@Composable
private fun DrsStepRow(
    stepNum: String,
    label: String,
    resolved: Boolean,
    active: Boolean,
    valueText: String,
    accent: Color,
    statusIconType: StepStatusIcon
) {
    val rowBg = when {
        resolved -> accent.copy(alpha = 0.14f)
        active -> TelemetryCyan.copy(alpha = 0.12f)
        else -> StadiumSurface.copy(alpha = 0.65f)
    }
    val rowBorder = when {
        resolved -> accent.copy(alpha = 0.78f)
        active -> TelemetryCyan.copy(alpha = 0.75f)
        else -> StadiumOutline
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = rowBg,
        border = BorderStroke(if (resolved || active) 1.5.dp else 1.dp, rowBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(
                            color = if (resolved) accent.copy(alpha = 0.25f) else StadiumVoid,
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stepNum,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (resolved) accent else ChalkMuted,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = ChalkWhite
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when {
                    resolved -> {
                        Text(
                            text = valueText,
                            style = MaterialTheme.typography.labelMedium,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = when (statusIconType) {
                                StepStatusIcon.SAFE -> Icons.Filled.CheckCircle
                                StepStatusIcon.OUT_RISK -> Icons.Filled.Cancel
                                StepStatusIcon.UMPIRE -> Icons.Filled.Warning
                            },
                            contentDescription = valueText,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    active -> {
                        Text(
                            text = "CHECKING...",
                            style = MaterialTheme.typography.labelSmall,
                            color = TelemetryCyan
                        )
                        CircularProgressIndicator(
                            color = TelemetryCyan,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Filled.HourglassTop,
                            contentDescription = "Pending check",
                            tint = ChalkMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Simple high-visibility full-screen alert for manual Speaker Alarm Tests.
 */
@Composable
fun AlarmAlertOverlay(
    title: String,
    record: DeliveryRecord?,
    onStopAlarm: () -> Unit,
    onViewDrs: () -> Unit
) {
    val infinite = rememberInfiniteTransition(label = "alarm_flash")
    val flashColor by infinite.animateColor(
        initialValue = AlertCrimson.copy(alpha = 0.88f),
        targetValue = AlertCrimsonDeep.copy(alpha = 0.94f),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 320, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flash_bg"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(flashColor)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = StadiumVoid.copy(alpha = 0.92f),
            border = BorderStroke(3.dp, ChalkWhite.copy(alpha = 0.85f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(AlertCrimson.copy(alpha = 0.22f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = "LBW Alarm Active",
                        tint = AlertCrimson,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.displayMedium,
                    color = ChalkWhite,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = record?.reasonUr ?: "LBW alarm test baj raha hai — band karne ke liye neeche dabayein",
                    style = MaterialTheme.typography.bodyLarge,
                    color = ChalkWhite.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onStopAlarm,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ChalkWhite,
                        contentColor = StadiumVoid
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .testTag("stop_alarm_button")
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = "Stop alarm", modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "STOP ALARM",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (record != null) {
                    OutlinedButton(
                        onClick = onViewDrs,
                        border = BorderStroke(1.5.dp, ChalkWhite.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ChalkWhite),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("view_drs_from_alarm_button")
                    ) {
                        Icon(Icons.Filled.TrackChanges, contentDescription = "Open DRS Replay", modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("VIEW DRS REPLAY", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
