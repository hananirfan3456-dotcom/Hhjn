package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AlarmSoundMode
import com.example.model.BallColorPreset
import com.example.model.UiLanguage
import com.example.ui.LbwUiState
import com.example.ui.LbwViewModel
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ChalkMuted
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.HawkEmerald
import com.example.ui.theme.StadiumOutline
import com.example.ui.theme.StadiumSurface
import com.example.ui.theme.StadiumVoid
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.UmpireAmber
import kotlin.math.roundToInt

@Composable
fun SetupScreen(
    state: LbwUiState,
    viewModel: LbwViewModel,
    modifier: Modifier = Modifier
) {
    val s = state.settings
    val isUr = s.language == UiLanguage.ROMAN_URDU

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(StadiumVoid)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "SETUP & ALARM",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ChalkWhite
                )
                Text(
                    text = if (isUr) "Kamre ka tripod setup, alarm sound aur ball tuning" else "Room placement guide, tracker tuning & alarm options",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkMuted
                )
            }
        }

        // Visual Room Setup Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = StadiumSurface,
                border = BorderStroke(1.dp, HawkEmerald.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_pitch_camera_hero_1797754281193),
                            contentDescription = "Indoor cricket camera placement diagram",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, StadiumVoid.copy(alpha = 0.8f))))
                        )
                        Text(
                            text = if (isUr) "KAMRE MEIN KAISE RAKHEIN" else "HOW TO POSITION YOUR PHONE",
                            style = MaterialTheme.typography.labelLarge,
                            color = HawkEmerald,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SetupStepRow("1", if (isUr) "Phone ko bowler ke peeche ya sidha stumps ke samne 1–2 ft oonchai par rakhein." else "Place phone behind bowler facing the stumps, around knee/waist height.")
                        SetupStepRow("2", if (isUr) "Live screen par ALIGN dabakar box ko teen stumps par set karein." else "Tap ALIGN on Live Camera to fit the 3-stump overlay over your wickets.")
                        SetupStepRow("3", if (isUr) "Apni ball ka rang chunein (Laal/Peeli/Safed) ya Tap Pick se ball par click karein." else "Pick your ball color preset or use Tap Pick to lock onto the ball directly.")
                    }
                }
            }
        }

        // Language Toggle Card
        item {
            SectionCard(
                icon = Icons.Filled.Translate,
                title = "LANGUAGE / ZABAAN",
                accent = TelemetryCyan
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UiLanguage.entries.forEach { lang ->
                        val selected = s.language == lang
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) TelemetryCyan.copy(alpha = 0.22f) else StadiumVoid.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, if (selected) TelemetryCyan else StadiumOutline),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { viewModel.updateLanguage(lang) }
                                .testTag("lang_${lang.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = lang.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) TelemetryCyan else ChalkWhite
                                )
                            }
                        }
                    }
                }
            }
        }

        // Alarm Settings Card
        item {
            SectionCard(
                icon = Icons.Filled.NotificationsActive,
                title = if (isUr) "OUT ALARM SETTING" else "INSTANT OUT ALARM",
                accent = AlertCrimson
            ) {
                Text(
                    text = if (isUr) "Alarm ki aawaz chunein:" else "Alarm sound profile:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AlarmSoundMode.entries.forEach { mode ->
                        val selected = s.alarmSoundMode == mode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) AlertCrimson.copy(alpha = 0.24f) else StadiumVoid.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, if (selected) AlertCrimson else StadiumOutline),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { viewModel.updateAlarmSoundMode(mode) }
                                .testTag("alarm_mode_${mode.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Text(
                                    text = if (isUr) mode.urduName else mode.displayName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) AlertCrimson else ChalkWhite,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                LabeledSlider(
                    label = if (isUr) "Alarm waqt" else "Alarm duration",
                    valueText = "${s.alarmDurationSeconds}s",
                    value = s.alarmDurationSeconds.toFloat(),
                    range = 2f..10f,
                    accent = AlertCrimson,
                    onChange = { viewModel.updateAlarmDuration(it.roundToInt()) }
                )

                LabeledSwitch(
                    title = if (isUr) "Har shak wali ball par alert" else "Appeal beep on suspected ball",
                    subtitle = if (isUr) "Ball taang ke qareeb lage to foran beep + live DRS check" else "Alert instantly when review starts, before OUT/NOT OUT",
                    checked = s.appealBeepOnSuspectedBall,
                    onCheckedChange = { viewModel.updateAppealBeepOnSuspectedBall(it) }
                )
                LabeledSwitch(
                    title = if (isUr) "Umpire's Call par bhi bajao" else "Ring on Umpire's Call",
                    subtitle = if (isUr) "Kinare wali ball par chhota alarm" else "Short alert when clipping stump edge",
                    checked = s.alarmOnUmpiresCall,
                    onCheckedChange = { viewModel.updateAlarmOnUmpiresCall(it) }
                )
                LabeledSwitch(
                    title = if (isUr) "Vibration" else "Vibrate on OUT",
                    subtitle = if (isUr) "Tez phone vibration" else "Strong repeating pulse alert",
                    checked = s.vibrateEnabled,
                    onCheckedChange = { viewModel.updateVibrateEnabled(it) }
                )
                LabeledSwitch(
                    title = if (isUr) "Flash Light Strobe" else "Flashlight Strobe",
                    subtitle = if (isUr) "OUT par camera flash chamkegi" else "Blink rear torch while ringing",
                    checked = s.flashStrobeEnabled,
                    onCheckedChange = { viewModel.updateFlashStrobeEnabled(it) }
                )
                LabeledSwitch(
                    title = if (isUr) "Aawaz se Faisla (TTS)" else "Voice Callout (TTS)",
                    subtitle = if (isUr) "\"Out! LBW!\" bol kar bataye" else "Speak OUT / Not Out aloud",
                    checked = s.voiceAnnouncementEnabled,
                    onCheckedChange = { viewModel.updateVoiceEnabled(it) }
                )

                Button(
                    onClick = { viewModel.triggerTestAlarm() },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson, contentColor = ChalkWhite),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("setup_test_alarm_button")
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = "Test alarm", modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isUr) "ABHI ALARM TEST KAREIN" else "TEST ALARM NOW",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Camera Ball Tracking Tuning Card
        item {
            SectionCard(
                icon = Icons.Filled.Tune,
                title = if (isUr) "BALL TRACKER TUNING" else "CAMERA TRACKER TUNING",
                accent = HawkEmerald
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BallColorPreset.entries.forEach { preset ->
                        val selected = s.customHue == null && s.ballColorPreset == preset
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = if (selected) preset.swatch.copy(alpha = 0.22f) else StadiumVoid.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, if (selected) preset.swatch else StadiumOutline),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { viewModel.selectBallPreset(preset) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(11.dp)
                                        .background(preset.swatch, CircleShape)
                                        .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                )
                                Text(preset.displayName, style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
                            }
                        }
                    }
                }

                LabeledSlider(
                    label = if (isUr) "Motion sensitivity" else "Motion threshold (lower = more sensitive)",
                    valueText = "${s.motionThreshold}",
                    value = s.motionThreshold.toFloat(),
                    range = 12f..60f,
                    accent = HawkEmerald,
                    onChange = { viewModel.updateMotionThreshold(it.roundToInt()) }
                )

                LabeledSlider(
                    label = if (isUr) "Color range" else "Hue tolerance",
                    valueText = "±${s.hueTolerance.toInt()}°",
                    value = s.hueTolerance,
                    range = 8f..45f,
                    accent = TelemetryCyan,
                    onChange = { viewModel.updateHueTolerance(it) }
                )

                LabeledSlider(
                    label = if (isUr) "Minimum ball size" else "Min ball size (noise filter)",
                    valueText = "${s.minBallPixels} px",
                    value = s.minBallPixels.toFloat(),
                    range = 2f..14f,
                    accent = HawkEmerald,
                    onChange = { viewModel.updateMinBallPixels(it.roundToInt()) }
                )

                LabeledSlider(
                    label = if (isUr) "Umpire Call margin" else "Umpire's Call edge margin",
                    valueText = "${(s.umpiresCallMargin * 100).roundToInt()}%",
                    value = s.umpiresCallMargin,
                    range = 0.06f..0.28f,
                    accent = UmpireAmber,
                    onChange = { viewModel.updateUmpiresMargin(it) }
                )

                LabeledSlider(
                    label = if (isUr) "Agli ball ka gap" else "Cooldown between balls",
                    valueText = "${s.cooldownSeconds}s",
                    value = s.cooldownSeconds.toFloat(),
                    range = 2f..8f,
                    accent = HawkEmerald,
                    onChange = { viewModel.updateCooldownSeconds(it.roundToInt()) }
                )
            }
        }

        // MCC Law 36 Quick Reference Card
        item {
            SectionCard(
                icon = Icons.Filled.Gavel,
                title = if (isUr) "LBW KE ASOOL (LAW 36)" else "LBW RULES QUICK GUIDE",
                accent = UmpireAmber
            ) {
                RuleExplainerItem(
                    tag = "1. PITCHING",
                    color = HawkEmerald,
                    text = if (isUr) {
                        "Ball agar LEG stump ke bahar giri to hamesha NOT OUT hai — chahe stumps par lag rahi ho."
                    } else {
                        "Pitched outside leg stump is ALWAYS Not Out, even if hitting middle stump."
                    }
                )
                RuleExplainerItem(
                    tag = "2. IMPACT",
                    color = UmpireAmber,
                    text = if (isUr) {
                        "Taang par stumps ke samne lagna zaroori hai. Off ke bahar sirf tab OUT jab batter ne SHOT na khela ho."
                    } else {
                        "Must hit pad in line with stumps, OR outside off only if NO shot was offered."
                    }
                )
                RuleExplainerItem(
                    tag = "3. WICKETS",
                    color = AlertCrimson,
                    text = if (isUr) {
                        "Ball ka projected rasta 3 stumps ke andar lage aur height upar na ho to OUT — foran alarm bajega!"
                    } else {
                        "Projected path must hit inside the 3-stump zone (below bails). Edge clips = Umpire's Call."
                    }
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    icon: ImageVector,
    title: String,
    accent: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StadiumSurface,
        border = BorderStroke(1.dp, StadiumOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(accent.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = ChalkWhite
                )
            }
            content()
        }
    }
}

@Composable
private fun SetupStepRow(num: String, text: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .background(HawkEmerald.copy(alpha = 0.2f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(num, style = MaterialTheme.typography.labelMedium, color = HawkEmerald, fontWeight = FontWeight.Bold)
        }
        Text(text, style = MaterialTheme.typography.bodyMedium, color = ChalkWhite.copy(alpha = 0.9f))
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    onChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
        )
    }
}

@Composable
private fun LabeledSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = ChalkWhite)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = ChalkMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = StadiumVoid,
                checkedTrackColor = HawkEmerald
            )
        )
    }
}

@Composable
private fun RuleExplainerItem(tag: String, color: Color, text: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = color.copy(alpha = 0.16f)
        ) {
            Text(
                text = tag,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkMuted,
            modifier = Modifier.weight(1f)
        )
    }
}
