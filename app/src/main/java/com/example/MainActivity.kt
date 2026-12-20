package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.LbwTab
import com.example.ui.LbwViewModel
import com.example.ui.components.AlarmAlertOverlay
import com.example.ui.components.LiveDrsReviewOverlay
import com.example.ui.screens.DrsReplayScreen
import com.example.ui.screens.LiveCameraScreen
import com.example.ui.screens.SetupScreen
import com.example.ui.theme.ChalkMuted
import com.example.ui.theme.HawkEmerald
import com.example.ui.theme.LbwHawkTheme
import com.example.ui.theme.StadiumSurface
import com.example.ui.theme.StadiumVoid

class MainActivity : ComponentActivity() {
    private val viewModel: LbwViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(StadiumVoid.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(StadiumSurface.toArgb())
        )
        setContent {
            LbwHawkTheme {
                LbwHawkApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun LbwHawkApp(viewModel: LbwViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val torchStrobeOn by viewModel.torchStrobeOn.collectAsStateWithLifecycle()

    // Support system back navigation from secondary tabs back to Live camera
    BackHandler(enabled = state.currentTab != LbwTab.LIVE && !state.isAlarmRinging && !state.showReviewOverlay) {
        viewModel.selectTab(LbwTab.LIVE)
    }

    // Back press dismisses active DRS Review overlay or silences ringing alarm
    BackHandler(enabled = state.showReviewOverlay || state.isAlarmRinging) {
        if (state.showReviewOverlay) {
            viewModel.dismissReviewOverlay()
        } else {
            viewModel.stopAlarm()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = StadiumVoid,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                NavigationBar(
                    containerColor = StadiumSurface,
                    contentColor = Color.White,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    NavigationBarItem(
                        selected = state.currentTab == LbwTab.LIVE,
                        onClick = { viewModel.selectTab(LbwTab.LIVE) },
                        icon = {
                            Icon(
                                imageVector = if (state.currentTab == LbwTab.LIVE) Icons.Filled.Videocam else Icons.Outlined.Videocam,
                                contentDescription = stringResource(id = R.string.tab_live)
                            )
                        },
                        label = {
                            Text(stringResource(id = R.string.tab_live), style = MaterialTheme.typography.labelLarge)
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = StadiumVoid,
                            selectedTextColor = HawkEmerald,
                            indicatorColor = HawkEmerald,
                            unselectedIconColor = ChalkMuted,
                            unselectedTextColor = ChalkMuted
                        ),
                        modifier = Modifier.testTag("nav_tab_live")
                    )

                    NavigationBarItem(
                        selected = state.currentTab == LbwTab.DRS,
                        onClick = { viewModel.selectTab(LbwTab.DRS) },
                        icon = {
                            Icon(
                                imageVector = if (state.currentTab == LbwTab.DRS) Icons.Filled.TrackChanges else Icons.Outlined.TrackChanges,
                                contentDescription = stringResource(id = R.string.tab_drs)
                            )
                        },
                        label = {
                            Text(stringResource(id = R.string.tab_drs), style = MaterialTheme.typography.labelLarge)
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = StadiumVoid,
                            selectedTextColor = HawkEmerald,
                            indicatorColor = HawkEmerald,
                            unselectedIconColor = ChalkMuted,
                            unselectedTextColor = ChalkMuted
                        ),
                        modifier = Modifier.testTag("nav_tab_drs")
                    )

                    NavigationBarItem(
                        selected = state.currentTab == LbwTab.SETUP,
                        onClick = { viewModel.selectTab(LbwTab.SETUP) },
                        icon = {
                            Icon(
                                imageVector = if (state.currentTab == LbwTab.SETUP) Icons.Filled.Tune else Icons.Outlined.Tune,
                                contentDescription = stringResource(id = R.string.tab_setup)
                            )
                        },
                        label = {
                            Text(stringResource(id = R.string.tab_setup), style = MaterialTheme.typography.labelLarge)
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = StadiumVoid,
                            selectedTextColor = HawkEmerald,
                            indicatorColor = HawkEmerald,
                            unselectedIconColor = ChalkMuted,
                            unselectedTextColor = ChalkMuted
                        ),
                        modifier = Modifier.testTag("nav_tab_setup")
                    )
                }
            }
        ) { innerPadding ->
            when (state.currentTab) {
                LbwTab.LIVE -> LiveCameraScreen(
                    state = state,
                    torchStrobeOn = torchStrobeOn,
                    viewModel = viewModel,
                    onOpenDrs = { viewModel.selectTab(LbwTab.DRS) },
                    modifier = Modifier.padding(innerPadding)
                )
                LbwTab.DRS -> DrsReplayScreen(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier.padding(innerPadding)
                )
                LbwTab.SETUP -> SetupScreen(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }

        // Step-by-step live TV DRS Review overlay (Appeal -> Pitching -> Impact -> Wickets -> Verdict & Reason)
        AnimatedVisibility(
            visible = state.showReviewOverlay && state.activeReviewRecord != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            state.activeReviewRecord?.let { reviewRecord ->
                LiveDrsReviewOverlay(
                    record = reviewRecord,
                    stage = state.reviewStage,
                    isAlarmRinging = state.isAlarmRinging,
                    language = state.settings.language,
                    onStopAlarm = { viewModel.stopAlarm() },
                    onDismissToLive = { viewModel.dismissReviewOverlay() },
                    onOpenFullDrs = { viewModel.openDrsFromAlarm() }
                )
            }
        }

        // Manual speaker test alarm overlay
        AnimatedVisibility(
            visible = state.isAlarmRinging && !state.showReviewOverlay,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            AlarmAlertOverlay(
                title = state.activeAlarmTitle,
                record = state.activeAlarmRecord,
                onStopAlarm = { viewModel.stopAlarm() },
                onViewDrs = { viewModel.openDrsFromAlarm() }
            )
        }
    }
}
