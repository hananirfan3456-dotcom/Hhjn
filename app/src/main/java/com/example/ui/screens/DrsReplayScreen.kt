package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsCricket
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.LbwRuleEngine
import com.example.model.DeliveryRecord
import com.example.model.HistoryFilter
import com.example.model.ImpactZone
import com.example.model.LbwVerdict
import com.example.model.PitchingZone
import com.example.model.UiLanguage
import com.example.model.WicketResult
import com.example.ui.LbwUiState
import com.example.ui.LbwViewModel
import com.example.ui.components.DrsReplayCanvas
import com.example.ui.components.verdictColor
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ChalkMuted
import com.example.ui.theme.ChalkSubtle
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.HawkEmerald
import com.example.ui.theme.StadiumOutline
import com.example.ui.theme.StadiumSurface
import com.example.ui.theme.StadiumSurfaceElevated
import com.example.ui.theme.StadiumVoid
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.UmpireAmber
import kotlinx.coroutines.launch

@Composable
fun DrsReplayScreen(
    state: LbwUiState,
    viewModel: LbwViewModel,
    modifier: Modifier = Modifier
) {
    val activeRecord = state.deliveries.find { it.id == state.selectedDeliveryId }
        ?: state.deliveries.firstOrNull()

    val replayProgress = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(activeRecord?.id) {
        if (activeRecord != null) {
            replayProgress.snapTo(0f)
            replayProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1350, easing = FastOutSlowInEasing)
            )
        }
    }

    val filteredDeliveries = remember(state.deliveries, state.historyFilter) {
        when (state.historyFilter) {
            HistoryFilter.ALL -> state.deliveries
            HistoryFilter.OUT -> state.deliveries.filter { it.verdict == LbwVerdict.OUT }
            HistoryFilter.UMPIRES_CALL -> state.deliveries.filter { it.verdict == LbwVerdict.UMPIRES_CALL }
            HistoryFilter.NOT_OUT -> state.deliveries.filter { it.verdict == LbwVerdict.NOT_OUT }
        }
    }

    val testScenarios = remember(state.settings.batterHand) {
        LbwRuleEngine.getTestScenarios(state.settings.batterHand)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(StadiumVoid)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "DRS BALL TRACKING",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ChalkWhite
                    )
                    Text(
                        text = if (state.settings.language == UiLanguage.ROMAN_URDU) {
                            "Law 36 pitch, impact aur stump replay"
                        } else {
                            "Hawk-Eye projection & Law 36 breakdown"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkMuted
                    )
                }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = StadiumSurfaceElevated,
                    border = BorderStroke(1.dp, StadiumOutline)
                ) {
                    Text(
                        text = "${state.deliveries.size} BALLS",
                        style = MaterialTheme.typography.labelMedium,
                        color = HawkEmerald,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Hawk-Eye Replay Stage
        item {
            if (activeRecord != null) {
                HawkEyeStageCard(
                    record = activeRecord,
                    progress = replayProgress.value,
                    language = state.settings.language,
                    onReplay = {
                        scope.launch {
                            replayProgress.snapTo(0f)
                            replayProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 1350, easing = FastOutSlowInEasing)
                            )
                        }
                    }
                )
            } else {
                EmptyDrsStageCard(
                    language = state.settings.language,
                    onTryPlumb = { viewModel.runTestScenario(testScenarios.first()) }
                )
            }
        }

        // 3 Criterion Rule Breakdown Cards
        if (activeRecord != null) {
            item {
                val lang = state.settings.language
                val pitchAccent = when (activeRecord.pitchingZone) {
                    PitchingZone.OUTSIDE_LEG -> HawkEmerald
                    else -> AlertCrimson
                }
                val impactAccent = when {
                    activeRecord.impactZone == ImpactZone.OUTSIDE_LEG -> HawkEmerald
                    activeRecord.impactZone == ImpactZone.OUTSIDE_OFF && activeRecord.shotOffered -> HawkEmerald
                    else -> AlertCrimson
                }
                val wicketAccent = when (activeRecord.wicketResult) {
                    WicketResult.HITTING -> AlertCrimson
                    WicketResult.UMPIRES_CALL -> UmpireAmber
                    else -> HawkEmerald
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RuleStatusCard(
                        title = "PITCHING",
                        value = if (lang == UiLanguage.ROMAN_URDU) activeRecord.pitchingZone.ur else activeRecord.pitchingZone.en,
                        accent = pitchAccent,
                        modifier = Modifier.weight(1f)
                    )
                    RuleStatusCard(
                        title = "IMPACT",
                        value = if (lang == UiLanguage.ROMAN_URDU) activeRecord.impactZone.ur else activeRecord.impactZone.en,
                        accent = impactAccent,
                        modifier = Modifier.weight(1f)
                    )
                    RuleStatusCard(
                        title = "WICKETS",
                        value = if (lang == UiLanguage.ROMAN_URDU) activeRecord.wicketResult.ur else activeRecord.wicketResult.en,
                        accent = wicketAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Interactive Law 36 Test Bench (clearly badged TEST MODE)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = StadiumSurface,
                border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Science,
                                contentDescription = "Test mode scenarios",
                                tint = TelemetryCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "TEST BENCH SCENARIOS",
                                style = MaterialTheme.typography.titleLarge,
                                color = ChalkWhite
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = TelemetryCyan.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "PRACTICE / TEST",
                                style = MaterialTheme.typography.labelSmall,
                                color = TelemetryCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = if (state.settings.language == UiLanguage.ROMAN_URDU) {
                            "Bina bowler ke har LBW asool aur alarm ko check karne ke liye neeche click karein:"
                        } else {
                            "Tap any delivery preset to verify Law 36 rules, Hawk-Eye path & the OUT alarm:"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkMuted
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        testScenarios.forEach { scenario ->
                            val isOutPreset = scenario.id == "plumb_middle" || scenario.id == "outside_off_no_shot"
                            val accent = when {
                                isOutPreset -> AlertCrimson
                                scenario.id == "umpires_call" -> UmpireAmber
                                else -> HawkEmerald
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = StadiumVoid.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .width(156.dp)
                                    .clickable { viewModel.runTestScenario(scenario) }
                                    .testTag("test_scenario_${scenario.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .background(accent, CircleShape)
                                        )
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "Run test scenario",
                                            tint = accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = scenario.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ChalkWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = scenario.subtitleUr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChalkMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Session History Header + Filter Chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SESSION HISTORY",
                    style = MaterialTheme.typography.titleLarge,
                    color = ChalkWhite
                )
                if (state.deliveries.isNotEmpty()) {
                    IconButton(
                        onClick = { viewModel.clearHistory() },
                        modifier = Modifier.testTag("clear_history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Clear session history",
                            tint = ChalkMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = state.historyFilter == filter,
                        onClick = { viewModel.setHistoryFilter(filter) },
                        label = { Text(filter.label, style = MaterialTheme.typography.labelLarge) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HawkEmerald.copy(alpha = 0.22f),
                            selectedLabelColor = HawkEmerald,
                            containerColor = StadiumSurface,
                            labelColor = ChalkMuted
                        ),
                        modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (filteredDeliveries.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StadiumSurface,
                    border = BorderStroke(1.dp, StadiumOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (state.deliveries.isEmpty()) {
                            "No deliveries recorded yet. Bowl a ball on Live Camera or tap a Test Bench scenario above."
                        } else {
                            "No deliveries match the selected filter."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = ChalkMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(filteredDeliveries, key = { it.id }) { record ->
                val isSelected = record.id == activeRecord?.id
                DeliveryHistoryRow(
                    record = record,
                    isSelected = isSelected,
                    onClick = { viewModel.selectDelivery(record.id) }
                )
            }
        }
    }
}

@Composable
private fun HawkEyeStageCard(
    record: DeliveryRecord,
    progress: Float,
    language: UiLanguage,
    onReplay: () -> Unit
) {
    val vColor = verdictColor(record.verdict)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = StadiumSurface,
        border = BorderStroke(1.5.dp, vColor.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            ) {
                DrsReplayCanvas(record = record, replayProgress = progress)

                // Top-left Ball badge
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = StadiumVoid.copy(alpha = 0.80f),
                        border = BorderStroke(1.dp, StadiumOutline)
                    ) {
                        Text(
                            text = if (record.isTestSimulation) "BALL #${record.ballNumber} • TEST" else "BALL #${record.ballNumber} • LIVE",
                            style = MaterialTheme.typography.labelMedium,
                            color = ChalkWhite,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (record.speedEstimateKmh > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = StadiumVoid.copy(alpha = 0.80f),
                            border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Speed, contentDescription = "Speed", tint = TelemetryCyan, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "${record.speedEstimateKmh} km/h",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TelemetryCyan
                                )
                            }
                        }
                    }
                }

                // Replay button
                Surface(
                    shape = CircleShape,
                    color = StadiumVoid.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, HawkEmerald.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    IconButton(
                        onClick = onReplay,
                        modifier = Modifier.testTag("replay_drs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Replay,
                            contentDescription = "Replay Hawk-Eye trajectory",
                            tint = HawkEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Verdict Banner below pitch canvas
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(vColor.copy(alpha = 0.14f))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (language == UiLanguage.ROMAN_URDU) record.verdict.ur else record.verdict.en,
                        style = MaterialTheme.typography.headlineLarge,
                        color = vColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${record.batterHand.shortLabel} • ${if (record.shotOffered) "SHOT" else "NO SHOT"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChalkMuted
                    )
                }
                Text(
                    text = when (language) {
                        UiLanguage.ENGLISH -> record.reasonEn
                        UiLanguage.ROMAN_URDU -> record.reasonUr
                        UiLanguage.BOTH -> "${record.reasonEn}\n${record.reasonUr}"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkWhite.copy(alpha = 0.90f)
                )
            }
        }
    }
}

@Composable
private fun EmptyDrsStageCard(
    language: UiLanguage,
    onTryPlumb: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = StadiumSurface,
        border = BorderStroke(1.dp, StadiumOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(HawkEmerald.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.SportsCricket,
                    contentDescription = "No delivery yet",
                    tint = HawkEmerald,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "HAWK-EYE READY",
                style = MaterialTheme.typography.headlineMedium,
                color = ChalkWhite
            )
            Text(
                text = if (language == UiLanguage.ROMAN_URDU) {
                    "Abhi tak koi ball record nahi hui. Demo ke liye neeche Test button dabayein."
                } else {
                    "Track a ball on the Live Camera or launch a sample LBW check right now."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkMuted,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onTryPlumb,
                colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson, contentColor = ChalkWhite),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_drs_try_plumb_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Simulate Plumb LBW", modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("RUN PLUMB LBW TEST", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun RuleStatusCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = ChalkMuted
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = ChalkWhite,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeliveryHistoryRow(
    record: DeliveryRecord,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val accent = verdictColor(record.verdict)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) accent.copy(alpha = 0.14f) else StadiumSurface,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) accent else StadiumOutline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("history_row_${record.ballNumber}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(accent.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "#${record.ballNumber}",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column {
                    Text(
                        text = record.scenarioLabel ?: "Live Camera Ball",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChalkWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "P: ${record.pitchingZone.en} • I: ${record.impactZone.en} • W: ${record.wicketResult.en}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkSubtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accent.copy(alpha = 0.20f)
            ) {
                Text(
                    text = record.verdict.en.replace("! LBW", ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
