package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LbwPreferences
import com.example.engine.AlarmController
import com.example.engine.LbwRuleEngine
import com.example.engine.TestScenario
import com.example.model.AlarmSoundMode
import com.example.model.BallColorPreset
import com.example.model.BallSample
import com.example.model.BatterHand
import com.example.model.DeliveryRecord
import com.example.model.HistoryFilter
import com.example.model.LbwSettings
import com.example.model.LbwTab
import com.example.model.LbwVerdict
import com.example.model.LiveTrackingSnapshot
import com.example.model.StumpCalibration
import com.example.model.UiLanguage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LbwUiState(
    val settings: LbwSettings = LbwSettings(),
    val currentTab: LbwTab = LbwTab.LIVE,
    val isArmed: Boolean = true,
    val isCalibrating: Boolean = false,
    val isColorPicking: Boolean = false,
    val isAlarmRinging: Boolean = false,
    val activeAlarmTitle: String = "",
    val activeAlarmRecord: DeliveryRecord? = null,
    val activeReviewRecord: DeliveryRecord? = null,
    val reviewStage: Int = 0,
    val showReviewOverlay: Boolean = false,
    val isManualTorchOn: Boolean = false,
    val liveTracking: LiveTrackingSnapshot = LiveTrackingSnapshot(),
    val deliveries: List<DeliveryRecord> = emptyList(),
    val selectedDeliveryId: String? = null,
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
    val lastDetectedOverlayRecord: DeliveryRecord? = null,
    val statusBannerMessage: String? = null
)

class LbwViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = LbwPreferences(application.applicationContext)

    private val _torchStrobeCallback = MutableStateFlow(false)
    val torchStrobeOn: StateFlow<Boolean> = _torchStrobeCallback.asStateFlow()

    private val alarmController = AlarmController(
        context = application.applicationContext,
        onTorchStrobe = { on -> _torchStrobeCallback.value = on }
    )

    private val _uiState = MutableStateFlow(
        LbwUiState(settings = prefs.load())
    )
    val uiState: StateFlow<LbwUiState> = _uiState.asStateFlow()

    private var ballCounter = 0
    private var demoScenarioIndex = 0
    private var reviewJob: Job? = null

    fun currentSettings(): LbwSettings = _uiState.value.settings
    fun isArmedNow(): Boolean = _uiState.value.isArmed &&
        !_uiState.value.isCalibrating &&
        !_uiState.value.isColorPicking &&
        !_uiState.value.showReviewOverlay

    fun selectTab(tab: LbwTab) {
        _uiState.update { it.copy(currentTab = tab, isCalibrating = false, isColorPicking = false) }
    }

    fun toggleArmed() {
        _uiState.update {
            val next = !it.isArmed
            it.copy(
                isArmed = next,
                isCalibrating = false,
                isColorPicking = false,
                statusBannerMessage = if (next) "Camera Armed — Ball watching active" else "Tracking Paused"
            )
        }
        clearBannerSoon()
    }

    fun toggleCalibrating() {
        _uiState.update {
            it.copy(
                isCalibrating = !it.isCalibrating,
                isColorPicking = false
            )
        }
    }

    fun toggleColorPicking() {
        _uiState.update {
            it.copy(
                isColorPicking = !it.isColorPicking,
                isCalibrating = false
            )
        }
    }

    fun toggleManualTorch() {
        _uiState.update { it.copy(isManualTorchOn = !it.isManualTorchOn) }
    }

    fun toggleCameraLens() {
        updateSettings { it.copy(useFrontCamera = !it.useFrontCamera) }
    }

    fun toggleBatterHand() {
        updateSettings {
            val next = if (it.batterHand == BatterHand.RIGHT) BatterHand.LEFT else BatterHand.RIGHT
            it.copy(batterHand = next)
        }
    }

    fun toggleShotOffered() {
        updateSettings { it.copy(shotOffered = !it.shotOffered) }
    }

    fun selectBallPreset(preset: BallColorPreset) {
        updateSettings {
            it.copy(ballColorPreset = preset, customHue = null)
        }
        showBanner("Ball target: ${preset.displayName}")
    }

    fun onCustomHueSampled(hue: Float) {
        updateSettings {
            it.copy(customHue = hue)
        }
        _uiState.update { it.copy(isColorPicking = false) }
        showBanner("Locked ball color (Hue ${hue.toInt()}°)")
    }

    fun updateCalibration(transform: (StumpCalibration) -> StumpCalibration) {
        updateSettings {
            val next = transform(it.calibration)
            it.copy(
                calibration = StumpCalibration(
                    centerX = next.centerX.coerceIn(0.18f, 0.82f),
                    bottomY = next.bottomY.coerceIn(0.35f, 0.90f),
                    width = next.width.coerceIn(0.12f, 0.50f),
                    height = next.height.coerceIn(0.14f, 0.52f)
                )
            )
        }
    }

    fun resetCalibration() {
        updateSettings { it.copy(calibration = StumpCalibration()) }
        showBanner("Stump box reset to center")
    }

    fun updateHueTolerance(value: Float) = updateSettings { it.copy(hueTolerance = value) }
    fun updateMotionThreshold(value: Int) = updateSettings { it.copy(motionThreshold = value) }
    fun updateMinBallPixels(value: Int) = updateSettings { it.copy(minBallPixels = value) }
    fun updateUmpiresMargin(value: Float) = updateSettings { it.copy(umpiresCallMargin = value) }
    fun updateCooldownSeconds(value: Int) = updateSettings { it.copy(cooldownSeconds = value) }
    fun updateAlarmSoundMode(mode: AlarmSoundMode) = updateSettings { it.copy(alarmSoundMode = mode) }
    fun updateAlarmDuration(sec: Int) = updateSettings { it.copy(alarmDurationSeconds = sec) }
    fun updateAlarmOnUmpiresCall(enabled: Boolean) = updateSettings { it.copy(alarmOnUmpiresCall = enabled) }
    fun updateAppealBeepOnSuspectedBall(enabled: Boolean) = updateSettings { it.copy(appealBeepOnSuspectedBall = enabled) }
    fun updateVibrateEnabled(enabled: Boolean) = updateSettings { it.copy(vibrateEnabled = enabled) }
    fun updateFlashStrobeEnabled(enabled: Boolean) = updateSettings { it.copy(flashStrobeEnabled = enabled) }
    fun updateVoiceEnabled(enabled: Boolean) = updateSettings { it.copy(voiceAnnouncementEnabled = enabled) }
    fun updateLanguage(lang: UiLanguage) = updateSettings { it.copy(language = lang) }

    fun setHistoryFilter(filter: HistoryFilter) {
        _uiState.update { it.copy(historyFilter = filter) }
    }

    fun selectDelivery(id: String) {
        _uiState.update { it.copy(selectedDeliveryId = id) }
    }

    fun clearHistory() {
        ballCounter = 0
        _uiState.update {
            it.copy(
                deliveries = emptyList(),
                selectedDeliveryId = null,
                lastDetectedOverlayRecord = null
            )
        }
        showBanner("Session history cleared")
    }

    fun onLiveTrackingUpdate(snapshot: LiveTrackingSnapshot) {
        _uiState.update { it.copy(liveTracking = snapshot) }
    }

    fun onCameraDeliveryCandidate(points: List<BallSample>) {
        viewModelScope.launch {
            val nextBall = ++ballCounter
            val settings = _uiState.value.settings
            val record = LbwRuleEngine.evaluateDelivery(
                ballNumber = nextBall,
                rawPoints = points,
                settings = settings,
                isTestSimulation = false
            )
            registerDelivery(record, triggerAlarm = true)
        }
    }

    fun runTestScenario(scenario: TestScenario) {
        val nextBall = ++ballCounter
        val settings = _uiState.value.settings
        val record = LbwRuleEngine.runTestScenario(
            scenario = scenario,
            ballNumber = nextBall,
            settings = settings
        )
        registerDelivery(record, triggerAlarm = true)
    }

    fun triggerQuickLiveCheckDemo() {
        val scenarios = LbwRuleEngine.getTestScenarios(_uiState.value.settings.batterHand)
        val scenario = scenarios[demoScenarioIndex % scenarios.size]
        demoScenarioIndex++
        runTestScenario(scenario)
    }

    private fun registerDelivery(record: DeliveryRecord, triggerAlarm: Boolean) {
        reviewJob?.cancel()
        val settings = _uiState.value.settings

        _uiState.update { state ->
            state.copy(
                deliveries = listOf(record) + state.deliveries.take(49),
                selectedDeliveryId = record.id,
                lastDetectedOverlayRecord = record,
                activeReviewRecord = record,
                reviewStage = 0,
                showReviewOverlay = true,
                isAlarmRinging = false,
                activeAlarmTitle = "",
                activeAlarmRecord = null,
                statusBannerMessage = "APPEAL! Checking LBW..."
            )
        }

        if (triggerAlarm && settings.appealBeepOnSuspectedBall) {
            alarmController.playAppealAlert(settings)
        }

        reviewJob = viewModelScope.launch {
            delay(460L)
            _uiState.update { it.copy(reviewStage = 1) }
            if (triggerAlarm) alarmController.playStepTick(1)

            delay(480L)
            _uiState.update { it.copy(reviewStage = 2) }
            if (triggerAlarm) alarmController.playStepTick(2)

            delay(520L)
            _uiState.update { it.copy(reviewStage = 3) }
            if (triggerAlarm) alarmController.playStepTick(3)

            delay(380L)
            val currentSettings = _uiState.value.settings
            val shouldRing = triggerAlarm && (
                record.verdict == LbwVerdict.OUT ||
                    (record.verdict == LbwVerdict.UMPIRES_CALL && currentSettings.alarmOnUmpiresCall)
                )

            _uiState.update { state ->
                state.copy(
                    reviewStage = 4,
                    isAlarmRinging = shouldRing,
                    activeAlarmTitle = if (shouldRing) record.verdict.en else "",
                    activeAlarmRecord = if (shouldRing) record else null,
                    statusBannerMessage = "${record.verdict.en} • ${record.wicketResult.en}"
                )
            }

            if (triggerAlarm) {
                val speakSummary = when (record.verdict) {
                    LbwVerdict.OUT -> "Out! L B W! ${record.reasonEn}"
                    LbwVerdict.UMPIRES_CALL -> "Umpire's Call. ${record.reasonEn}"
                    LbwVerdict.NOT_OUT -> "Not Out. ${record.reasonEn}"
                }
                alarmController.triggerVerdictAlarm(
                    verdict = record.verdict,
                    settings = currentSettings,
                    speakSummary = speakSummary,
                    onFinished = {
                        _uiState.update {
                            if (it.activeAlarmRecord?.id == record.id) {
                                it.copy(isAlarmRinging = false)
                            } else {
                                it
                            }
                        }
                    }
                )
            }
            clearBannerSoon()
        }
    }

    fun triggerTestAlarm() {
        reviewJob?.cancel()
        _uiState.update {
            it.copy(
                showReviewOverlay = false,
                activeReviewRecord = null,
                isAlarmRinging = true,
                activeAlarmTitle = "ALARM TEST — OUT!",
                activeAlarmRecord = null
            )
        }
        alarmController.startTestAlarm(
            settings = _uiState.value.settings,
            onFinished = {
                _uiState.update { it.copy(isAlarmRinging = false) }
            }
        )
    }

    fun stopAlarm() {
        alarmController.stopAlarm()
        _uiState.update {
            it.copy(
                isAlarmRinging = false,
                activeAlarmRecord = null
            )
        }
    }

    fun dismissReviewOverlay() {
        reviewJob?.cancel()
        alarmController.stopAlarm()
        _uiState.update {
            it.copy(
                showReviewOverlay = false,
                activeReviewRecord = null,
                isAlarmRinging = false,
                activeAlarmRecord = null,
                reviewStage = 0
            )
        }
    }

    fun openDrsFromAlarm() {
        val recId = _uiState.value.activeReviewRecord?.id ?: _uiState.value.activeAlarmRecord?.id
        dismissReviewOverlay()
        _uiState.update {
            it.copy(
                currentTab = LbwTab.DRS,
                selectedDeliveryId = recId ?: it.selectedDeliveryId
            )
        }
    }

    private fun updateSettings(transform: (LbwSettings) -> LbwSettings) {
        val next = transform(_uiState.value.settings)
        prefs.save(next)
        _uiState.update { it.copy(settings = next) }
    }

    private fun showBanner(message: String) {
        _uiState.update { it.copy(statusBannerMessage = message) }
        clearBannerSoon()
    }

    private fun clearBannerSoon() {
        val snapshotMsg = _uiState.value.statusBannerMessage
        viewModelScope.launch {
            delay(3200L)
            _uiState.update {
                if (it.statusBannerMessage == snapshotMsg) it.copy(statusBannerMessage = null) else it
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        alarmController.release()
    }
}
