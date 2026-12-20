package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.engine.BallTrackerAnalyzer
import com.example.model.BallColorPreset
import com.example.model.BatterHand
import com.example.model.UiLanguage
import com.example.ui.LbwUiState
import com.example.ui.LbwViewModel
import com.example.ui.components.LiveCameraOverlayCanvas
import com.example.ui.components.verdictColor
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ChalkMuted
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.HawkEmerald
import com.example.ui.theme.StadiumOutline
import com.example.ui.theme.StadiumSurface
import com.example.ui.theme.StadiumVoid
import com.example.ui.theme.TelemetryCyan
import com.example.ui.theme.UmpireAmber
import java.util.concurrent.Executors

@Composable
fun LiveCameraScreen(
    state: LbwUiState,
    torchStrobeOn: Boolean,
    viewModel: LbwViewModel,
    onOpenDrs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    if (!hasCameraPermission) {
        CameraPermissionScreen(
            language = state.settings.language,
            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenDrsTestBench = onOpenDrs,
            modifier = modifier
        )
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var overlaySize by remember { mutableStateOf(IntSize(1, 1)) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    val analyzer = remember {
        BallTrackerAnalyzer(
            settingsProvider = { viewModel.currentSettings() },
            isArmedProvider = { viewModel.isArmedNow() },
            onTrackingUpdate = { snapshot -> viewModel.onLiveTrackingUpdate(snapshot) },
            onDeliveryCandidate = { pts -> viewModel.onCameraDeliveryCandidate(pts) },
            onColorSampled = { hue -> viewModel.onCustomHueSampled(hue) }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            } catch (_: Throwable) {
            }
            analysisExecutor.shutdown()
        }
    }

    // Apply torch state (manual toggle or alarm strobe)
    LaunchedEffect(boundCamera, state.isManualTorchOn, torchStrobeOn, state.settings.useFrontCamera) {
        val cam = boundCamera ?: return@LaunchedEffect
        if (!state.settings.useFrontCamera && cam.cameraInfo.hasFlashUnit()) {
            try {
                cam.cameraControl.enableTorch(state.isManualTorchOn || torchStrobeOn)
            } catch (_: Throwable) {
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StadiumVoid)
    ) {
        // Real CameraX Preview + ImageAnalysis
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = { previewView ->
                val useFront = state.settings.useFrontCamera
                val tag = if (useFront) "front" else "back"
                if (previewView.tag == tag) return@AndroidView
                previewView.tag = tag

                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                cameraProviderFuture.addListener({
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val resolutionSelector = ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    Size(640, 480),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                )
                            )
                            .build()

                        val imageAnalysis = ImageAnalysis.Builder()
                            .setResolutionSelector(resolutionSelector)
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                            .build()
                            .also {
                                it.setAnalyzer(analysisExecutor, analyzer)
                            }

                        val selector = if (useFront) {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        } else {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        }

                        analyzer.resetTracking()
                        cameraProvider.unbindAll()
                        boundCamera = cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            selector,
                            preview,
                            imageAnalysis
                        )
                    } catch (_: Throwable) {
                        boundCamera = null
                    }
                }, ContextCompat.getMainExecutor(context))
            }
        )

        // Subtle vignette gradients so HUD pills remain crystal clear in bright room lighting
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(StadiumVoid.copy(alpha = 0.72f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(260.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, StadiumVoid.copy(alpha = 0.88f))
                    )
                )
        )

        // Hawk-Eye Interactive Overlay
        val gestureModifier = Modifier
            .fillMaxSize()
            .onSizeChanged { overlaySize = it }
            .then(
                when {
                    state.isCalibrating -> Modifier.pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val w = overlaySize.width.coerceAtLeast(1).toFloat()
                            val h = overlaySize.height.coerceAtLeast(1).toFloat()
                            viewModel.updateCalibration { cal ->
                                cal.copy(
                                    centerX = cal.centerX + dragAmount.x / w,
                                    bottomY = cal.bottomY + dragAmount.y / h
                                )
                            }
                        }
                    }
                    state.isColorPicking -> Modifier.pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val w = overlaySize.width.coerceAtLeast(1).toFloat()
                            val h = overlaySize.height.coerceAtLeast(1).toFloat()
                            analyzer.requestColorSample(offset.x / w, offset.y / h)
                        }
                    }
                    else -> Modifier
                }
            )

        Box(modifier = gestureModifier) {
            LiveCameraOverlayCanvas(
                calibration = state.settings.calibration,
                batterHand = state.settings.batterHand,
                trail = state.liveTracking.trail,
                activeBall = state.liveTracking.activeBall,
                lastRecord = state.lastDetectedOverlayRecord,
                isArmed = state.isArmed,
                isCalibrating = state.isCalibrating,
                isColorPicking = state.isColorPicking
            )
        }

        // Top Broadcast Telemetry Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val statusColor = when {
                state.isColorPicking -> TelemetryCyan
                state.isCalibrating -> UmpireAmber
                state.liveTracking.cooldownRemainingSec > 0 -> UmpireAmber
                state.liveTracking.activeBall != null -> AlertCrimson
                state.isArmed -> HawkEmerald
                else -> ChalkMuted
            }
            val statusText = when {
                state.isColorPicking -> "PICK COLOR"
                state.isCalibrating -> "CALIBRATE"
                else -> state.liveTracking.statusText
            }

            Surface(
                shape = RoundedCornerShape(99.dp),
                color = StadiumVoid.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .background(statusColor, CircleShape)
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelLarge,
                        color = ChalkWhite
                    )
                    Text(
                        text = "${state.liveTracking.fps} FPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!state.settings.useFrontCamera) {
                    Surface(
                        shape = CircleShape,
                        color = StadiumVoid.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, StadiumOutline)
                    ) {
                        IconButton(
                            onClick = { viewModel.toggleManualTorch() },
                            modifier = Modifier.testTag("toggle_torch_button")
                        ) {
                            Icon(
                                imageVector = if (state.isManualTorchOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                                contentDescription = "Toggle flash light",
                                tint = if (state.isManualTorchOn) UmpireAmber else ChalkWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = StadiumVoid.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, StadiumOutline)
                ) {
                    IconButton(
                        onClick = { viewModel.toggleCameraLens() },
                        modifier = Modifier.testTag("switch_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cameraswitch,
                            contentDescription = "Switch camera lens",
                            tint = ChalkWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Transient detection toast pill
        AnimatedVisibility(
            visible = state.statusBannerMessage != null && !state.isCalibrating,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 66.dp, start = 16.dp, end = 16.dp)
        ) {
            val badgeAccent = state.lastDetectedOverlayRecord?.let { verdictColor(it.verdict) } ?: HawkEmerald
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StadiumVoid.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, badgeAccent.copy(alpha = 0.75f))
            ) {
                Text(
                    text = state.statusBannerMessage.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = ChalkWhite,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        // Bottom Control Deck OR Calibration Panel
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (state.isCalibrating) {
                CalibrationControlPanel(
                    width = state.settings.calibration.width,
                    height = state.settings.calibration.height,
                    onWidthChange = { w -> viewModel.updateCalibration { it.copy(width = w) } },
                    onHeightChange = { h -> viewModel.updateCalibration { it.copy(height = h) } },
                    onReset = { viewModel.resetCalibration() },
                    onDone = { viewModel.toggleCalibrating() }
                )
            } else {
                LiveControlDeck(
                    state = state,
                    viewModel = viewModel
                )
            }
        }
    }
}

@Composable
private fun LiveControlDeck(
    state: LbwUiState,
    viewModel: LbwViewModel
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = StadiumSurface.copy(alpha = 0.90f),
        border = BorderStroke(1.dp, StadiumOutline),
        tonalElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row 1: Ball color presets + live eyedropper color pick
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BallColorPreset.entries.forEach { preset ->
                    val selected = state.settings.customHue == null && state.settings.ballColorPreset == preset
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = if (selected) preset.swatch.copy(alpha = 0.22f) else StadiumVoid.copy(alpha = 0.55f),
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) preset.swatch else StadiumOutline),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { viewModel.selectBallPreset(preset) }
                            .testTag("ball_preset_${preset.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(preset.swatch, CircleShape)
                                    .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                            )
                            Text(
                                text = if (state.settings.language == UiLanguage.ROMAN_URDU) preset.urduName else preset.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = ChalkWhite
                            )
                        }
                    }
                }

                // Eyedropper tap-ball color lock
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (state.isColorPicking || state.settings.customHue != null) TelemetryCyan.copy(alpha = 0.22f) else StadiumVoid.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, if (state.isColorPicking || state.settings.customHue != null) TelemetryCyan else StadiumOutline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { viewModel.toggleColorPicking() }
                        .testTag("pick_ball_color_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Colorize,
                            contentDescription = "Tap ball to lock color",
                            tint = TelemetryCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (state.settings.customHue != null) "H${state.settings.customHue.toInt()}°" else "Tap Pick",
                            style = MaterialTheme.typography.labelMedium,
                            color = ChalkWhite
                        )
                    }
                }
            }

            // Row 2: Handedness, Shot Offered Law 36 toggle, and Calibrate Stumps
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickChipButton(
                    label = state.settings.batterHand.shortLabel,
                    sub = if (state.settings.batterHand == BatterHand.RIGHT) "OFF←|→LEG" else "LEG←|→OFF",
                    accent = TelemetryCyan,
                    active = true,
                    onClick = { viewModel.toggleBatterHand() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("batter_hand_toggle")
                )
                QuickChipButton(
                    label = if (state.settings.shotOffered) "SHOT: YES" else "NO SHOT",
                    sub = if (state.settings.shotOffered) "Off Safe" else "Off Out!",
                    accent = if (state.settings.shotOffered) HawkEmerald else UmpireAmber,
                    active = !state.settings.shotOffered,
                    onClick = { viewModel.toggleShotOffered() },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shot_offered_toggle")
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StadiumVoid.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, UmpireAmber.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { viewModel.toggleCalibrating() }
                        .testTag("calibrate_stumps_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CenterFocusStrong,
                            contentDescription = "Align stumps",
                            tint = UmpireAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "ALIGN",
                            style = MaterialTheme.typography.labelLarge,
                            color = ChalkWhite
                        )
                    }
                }
            }

            // Row 3: Primary ARM / PAUSE + DEMO DRS REVIEW + ALARM TEST
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.toggleArmed() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isArmed) HawkEmerald else UmpireAmber,
                        contentColor = StadiumVoid
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1.35f)
                        .height(50.dp)
                        .testTag("arm_pause_button")
                ) {
                    Icon(
                        imageVector = if (state.isArmed) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (state.isArmed) "Pause tracking" else "Arm tracking",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (state.isArmed) "ARMED" else "ARM",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = { viewModel.triggerQuickLiveCheckDemo() },
                    border = BorderStroke(1.5.dp, TelemetryCyan.copy(alpha = 0.85f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TelemetryCyan),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(50.dp)
                        .testTag("live_demo_drs_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.TrackChanges,
                        contentDescription = "Demo DRS check",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "DRS TEST",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AlertCrimson.copy(alpha = 0.16f),
                    border = BorderStroke(1.5.dp, AlertCrimson.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .size(width = 52.dp, height = 50.dp)
                        .clickable { viewModel.triggerTestAlarm() }
                        .testTag("live_test_alarm_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = "Test alarm",
                            tint = AlertCrimson,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalibrationControlPanel(
    width: Float,
    height: Float,
    onWidthChange: (Float) -> Unit,
    onHeightChange: (Float) -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = StadiumSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.5.dp, UmpireAmber),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ALIGN STUMPS BOX",
                    style = MaterialTheme.typography.titleLarge,
                    color = UmpireAmber
                )
                Text(
                    text = "Drag box on screen",
                    style = MaterialTheme.typography.labelMedium,
                    color = ChalkMuted
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Width", style = MaterialTheme.typography.labelMedium, color = ChalkWhite, modifier = Modifier.width(54.dp))
                Slider(
                    value = width,
                    onValueChange = onWidthChange,
                    valueRange = 0.12f..0.48f,
                    colors = SliderDefaults.colors(thumbColor = UmpireAmber, activeTrackColor = UmpireAmber),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Height", style = MaterialTheme.typography.labelMedium, color = ChalkWhite, modifier = Modifier.width(54.dp))
                Slider(
                    value = height,
                    onValueChange = onHeightChange,
                    valueRange = 0.14f..0.50f,
                    colors = SliderDefaults.colors(thumbColor = UmpireAmber, activeTrackColor = UmpireAmber),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onReset,
                    border = BorderStroke(1.dp, StadiumOutline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("reset_calibration_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Reset calibration", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("RESET", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onDone,
                    colors = ButtonDefaults.buttonColors(containerColor = HawkEmerald, contentColor = StadiumVoid),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("done_calibration_button")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = "Save alignment", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("DONE", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun QuickChipButton(
    label: String,
    sub: String,
    accent: Color,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (active) accent.copy(alpha = 0.18f) else StadiumVoid.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (active) 0.75f else 0.35f)),
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = ChalkWhite,
                maxLines = 1
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CameraPermissionScreen(
    language: UiLanguage,
    onRequestPermission: () -> Unit,
    onOpenDrsTestBench: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StadiumVoid)
            .windowInsetsPadding(WindowInsets.statusBars)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(1.dp, HawkEmerald.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_pitch_camera_hero_1797754281193),
                contentDescription = "Indoor cricket LBW camera tripod setup",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, StadiumVoid.copy(alpha = 0.75f))
                        )
                    )
            )
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = HawkEmerald.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, HawkEmerald),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(14.dp)
            ) {
                Text(
                    text = "ROOM CRICKET LBW ENGINE",
                    style = MaterialTheme.typography.labelMedium,
                    color = HawkEmerald,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        Text(
            text = stringResource(id = R.string.camera_permission_title),
            style = MaterialTheme.typography.headlineLarge,
            color = ChalkWhite,
            textAlign = TextAlign.Center
        )

        Text(
            text = when (language) {
                UiLanguage.ROMAN_URDU -> "Mobile camera ko stumps ke samne rakhein. Ball taang/pad par lagte hi app LBW asool check karega aur OUT par foran alarm bajega."
                UiLanguage.ENGLISH -> stringResource(id = R.string.camera_permission_desc)
                UiLanguage.BOTH -> "Allow camera to track ball bounce, leg impact & stumps in real time.\n\nKamre mein ball lagte hi Law 36 check hoga aur OUT par foran alarm bajega."
            },
            style = MaterialTheme.typography.bodyLarge,
            color = ChalkMuted,
            textAlign = TextAlign.Center
        )

        Button(
            onClick = onRequestPermission,
            colors = ButtonDefaults.buttonColors(containerColor = HawkEmerald, contentColor = StadiumVoid),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("grant_camera_permission_button")
        ) {
            Icon(Icons.Filled.Videocam, contentDescription = "Enable camera", modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(id = R.string.camera_permission_grant),
                style = MaterialTheme.typography.titleLarge
            )
        }

        OutlinedButton(
            onClick = onOpenDrsTestBench,
            border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.7f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = TelemetryCyan),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("open_drs_test_bench_button")
        ) {
            Icon(Icons.Filled.TrackChanges, contentDescription = "Open DRS Test Bench", modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "TRY DRS TEST BENCH FIRST",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
