package com.example.putttempo

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import com.example.putttempo.sensor.DetectorState
import com.example.putttempo.sensor.StrokeDetector
import com.example.putttempo.sensor.StrokeMeasurement
import com.example.putttempo.wind.CompassTracker
import com.example.putttempo.wind.WatchLocationProvider
import com.example.putttempo.wind.WindCaddieScreen
import java.util.Locale
import kotlin.math.abs

private enum class RotaryTarget { BPM, RATIO }
private enum class AppScreen { PUTT, WIND }

class MainActivity : ComponentActivity() {

    private lateinit var engine: TempoEngine
    private lateinit var prefs: TempoPreferences
    private lateinit var strokeDetector: StrokeDetector
    private lateinit var compassTracker: CompassTracker
    private lateinit var locationProvider: WatchLocationProvider

    // Incremented whenever a Tile launch requests auto-start
    private var autoStartSignal by mutableIntStateOf(0)
    private var activeScreen by mutableStateOf(AppScreen.PUTT)
    private var hasLocationPermission by mutableStateOf(false)

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasLocationPermission = locationProvider.hasLocationPermission()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        engine = TempoEngine(this)
        prefs = TempoPreferences(this)
        strokeDetector = StrokeDetector(this)
        compassTracker = CompassTracker(this)
        locationProvider = WatchLocationProvider(this)
        hasLocationPermission = locationProvider.hasLocationPermission()

        if (intent?.getBooleanExtra(EXTRA_AUTO_START, false) == true) {
            activeScreen = AppScreen.PUTT
            autoStartSignal++
        }

        setContent {
            var windSettings by remember { mutableStateOf(prefs.loadWindSettings()) }
            var cachedWeather by remember { mutableStateOf(prefs.loadCachedWeather()) }

            when (activeScreen) {
                AppScreen.PUTT -> {
                    PuttTempoApp(
                        engine = engine,
                        prefs = prefs,
                        strokeDetector = strokeDetector,
                        autoStartSignal = autoStartSignal,
                        onKeepScreenOn = { keepOn ->
                            if (keepOn) {
                                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            } else {
                                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            }
                        },
                        onOpenWindCaddie = {
                            hasLocationPermission = locationProvider.hasLocationPermission()
                            activeScreen = AppScreen.WIND
                        }
                    )
                }

                AppScreen.WIND -> {
                    WindCaddieScreen(
                        settings = windSettings,
                        cachedWeather = cachedWeather,
                        compassTracker = compassTracker,
                        locationProvider = locationProvider,
                        hasLocationPermission = hasLocationPermission,
                        onRequestLocationPermission = {
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        },
                        onSettingsChanged = { updated ->
                            windSettings = updated
                            prefs.saveWindSettings(updated)
                        },
                        onWeatherUpdated = { snapshot ->
                            cachedWeather = snapshot
                            prefs.saveCachedWeather(snapshot)
                        },
                        onDetentHaptic = { engine.vibrateDetent() },
                        onSwitchToPutt = { activeScreen = AppScreen.PUTT }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::locationProvider.isInitialized) {
            hasLocationPermission = locationProvider.hasLocationPermission()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_AUTO_START, false)) {
            activeScreen = AppScreen.PUTT
            autoStartSignal++
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        strokeDetector.stop()
        compassTracker.stop()
        engine.release()
    }

    companion object {
        const val EXTRA_AUTO_START = "com.example.putttempo.EXTRA_AUTO_START"
    }
}

@Composable
private fun PuttTempoApp(
    engine: TempoEngine,
    prefs: TempoPreferences,
    strokeDetector: StrokeDetector,
    autoStartSignal: Int,
    onKeepScreenOn: (Boolean) -> Unit,
    onOpenWindCaddie: () -> Unit
) {
    var settings by remember { mutableStateOf(prefs.load()) }
    var isRunning by remember { mutableStateOf(false) }
    var beatPhase by remember { mutableStateOf(BeatPhase.IDLE) }
    var rotaryTarget by remember { mutableStateOf(RotaryTarget.BPM) }
    var rotaryAccumPx by remember { mutableFloatStateOf(0f) }

    var detectorState by remember { mutableStateOf(DetectorState.IDLE) }
    var lastStroke by remember { mutableStateOf<StrokeMeasurement?>(null) }

    val focusRequester = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current

    fun updateSettings(newSettings: TempoSettings) {
        settings = newSettings
        prefs.save(newSettings)
        if (isRunning) {
            engine.start(
                bpm = newSettings.bpm,
                ratio = newSettings.ratio,
                mode = newSettings.mode,
                feedback = newSettings.feedback
            ) { beatPhase = it }
        }
    }

    fun stepBpm(delta: Int, haptic: Boolean = true) {
        val nextIdx = (settings.bpmIndex + delta).coerceIn(0, BPM_PRESETS.lastIndex)
        if (nextIdx != settings.bpmIndex) {
            if (haptic) engine.vibrateDetent()
            updateSettings(settings.copy(bpmIndex = nextIdx))
        }
    }

    fun stepRatio(delta: Int, haptic: Boolean = true) {
        val nextIdx = (settings.ratioIndex + delta).coerceIn(0, RATIO_PRESETS.lastIndex)
        if (nextIdx != settings.ratioIndex) {
            if (haptic) engine.vibrateDetent()
            updateSettings(settings.copy(ratioIndex = nextIdx))
        }
    }

    fun cycleRatio() {
        val nextIdx = (settings.ratioIndex + 1) % RATIO_PRESETS.size
        engine.vibrateDetent()
        updateSettings(settings.copy(ratioIndex = nextIdx))
    }

    // Request focus initially and whenever rotary target changes so crown/bezel always responds
    LaunchedEffect(rotaryTarget) {
        focusRequester.requestFocus()
    }

    // Handle one-tap auto-start from the Wear OS Tile
    LaunchedEffect(autoStartSignal) {
        if (autoStartSignal > 0 && !isRunning) {
            isRunning = true
            engine.start(
                bpm = settings.bpm,
                ratio = settings.ratio,
                mode = settings.mode,
                feedback = settings.feedback
            ) { beatPhase = it }
        }
    }

    // Keep screen awake while metronome is running
    LaunchedEffect(isRunning) {
        onKeepScreenOn(isRunning)
    }

    // Manage accelerometer stroke detector lifecycle
    DisposableEffect(lifecycleOwner, settings.strokeDetectionEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (settings.strokeDetectionEnabled && strokeDetector.isAvailable) {
                        strokeDetector.start(
                            onStateChanged = { detectorState = it },
                            onStrokeDetected = { lastStroke = it }
                        )
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    strokeDetector.stop()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        if (settings.strokeDetectionEnabled && strokeDetector.isAvailable &&
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            strokeDetector.start(
                onStateChanged = { detectorState = it },
                onStrokeDetected = { lastStroke = it }
            )
        } else {
            strokeDetector.stop()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            strokeDetector.stop()
        }
    }

    val ringColor = when (beatPhase) {
        BeatPhase.START -> Color(0xFF38BDF8)  // Cyan: Start Backswing
        BeatPhase.TOP -> Color(0xFFFBBF24)    // Amber: Transition
        BeatPhase.IMPACT -> Color(0xFF22C55E) // Green: Impact
        BeatPhase.IDLE -> Color(0xFF262626)
    }

    MaterialTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .border(width = 5.dp, color = ringColor, shape = CircleShape)
                .onRotaryScrollEvent { event ->
                    rotaryAccumPx += event.verticalScrollPixels
                    val detentPx = 48f
                    if (abs(rotaryAccumPx) >= detentPx) {
                        val step = if (rotaryAccumPx > 0f) 1 else -1
                        rotaryAccumPx = 0f
                        when (rotaryTarget) {
                            RotaryTarget.BPM -> stepBpm(step, haptic = true)
                            RotaryTarget.RATIO -> stepRatio(step, haptic = true)
                        }
                    }
                    true
                }
                .focusRequester(focusRequester)
                .focusable()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // Top: Mode, Feedback & Sensor quick toggles
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PillToggle(
                        label = if (settings.mode == PracticeMode.STROKE) "STROKE" else "RHYTHM",
                        onClick = {
                            val next = if (settings.mode == PracticeMode.STROKE) {
                                PracticeMode.RHYTHM
                            } else {
                                PracticeMode.STROKE
                            }
                            updateSettings(settings.copy(mode = next))
                        }
                    )
                    PillToggle(
                        label = when (settings.feedback) {
                            FeedbackMode.HAPTIC -> "VIB"
                            FeedbackMode.AUDIO -> "SND"
                            FeedbackMode.BOTH -> "BOTH"
                        },
                        onClick = {
                            val next = when (settings.feedback) {
                                FeedbackMode.HAPTIC -> FeedbackMode.AUDIO
                                FeedbackMode.AUDIO -> FeedbackMode.BOTH
                                FeedbackMode.BOTH -> FeedbackMode.HAPTIC
                            }
                            updateSettings(settings.copy(feedback = next))
                        }
                    )
                    if (strokeDetector.isAvailable) {
                        PillToggle(
                            label = if (settings.strokeDetectionEnabled) "SNS" else "OFF",
                            active = settings.strokeDetectionEnabled,
                            onClick = {
                                val nextEnabled = !settings.strokeDetectionEnabled
                                if (!nextEnabled) lastStroke = null
                                updateSettings(settings.copy(strokeDetectionEnabled = nextEnabled))
                            }
                        )
                    }
                    PillToggle(
                        label = "WIND",
                        active = true,
                        onClick = {
                            if (isRunning) {
                                engine.stop()
                                isRunning = false
                                beatPhase = BeatPhase.IDLE
                                onKeepScreenOn(false)
                            }
                            onOpenWindCaddie()
                        }
                    )
                }

                // Middle: BPM Control (tap center to aim crown at BPM)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StepButton(
                        symbol = "-",
                        enabled = settings.bpmIndex > 0,
                        sizeDp = 36
                    ) {
                        rotaryTarget = RotaryTarget.BPM
                        stepBpm(-1)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                rotaryTarget = RotaryTarget.BPM
                                rotaryAccumPx = 0f
                                engine.vibrateDetent()
                            }
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "${settings.bpm}",
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (rotaryTarget == RotaryTarget.BPM) Color.White else Color(0xFFD4D4D8)
                        )
                        Text(
                            text = if (rotaryTarget == RotaryTarget.BPM) "BPM • CROWN" else "BPM",
                            fontSize = 8.sp,
                            color = if (rotaryTarget == RotaryTarget.BPM) Color(0xFF38BDF8) else Color(0xFF9CA3AF)
                        )
                    }
                    StepButton(
                        symbol = "+",
                        enabled = settings.bpmIndex < BPM_PRESETS.lastIndex,
                        sizeDp = 36
                    ) {
                        rotaryTarget = RotaryTarget.BPM
                        stepBpm(1)
                    }
                }

                // Ratio Control (tap -/+, tap center to aim crown or cycle ratio)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StepButton(
                        symbol = "-",
                        enabled = settings.ratioIndex > 0,
                        sizeDp = 34
                    ) {
                        rotaryTarget = RotaryTarget.RATIO
                        stepRatio(-1)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (rotaryTarget == RotaryTarget.RATIO) Color(0xFF0C4A6E) else Color(0xFF18181B)
                            )
                            .border(
                                width = 1.dp,
                                color = if (rotaryTarget == RotaryTarget.RATIO) Color(0xFF38BDF8) else Color(0xFF3F3F46),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                if (rotaryTarget == RotaryTarget.RATIO) {
                                    cycleRatio()
                                } else {
                                    rotaryTarget = RotaryTarget.RATIO
                                    rotaryAccumPx = 0f
                                    engine.vibrateDetent()
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${settings.ratio}:1",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (rotaryTarget == RotaryTarget.RATIO) Color(0xFF38BDF8) else Color(0xFFE5E7EB)
                        )
                    }
                    StepButton(
                        symbol = "+",
                        enabled = settings.ratioIndex < RATIO_PRESETS.lastIndex,
                        sizeDp = 34
                    ) {
                        rotaryTarget = RotaryTarget.RATIO
                        stepRatio(1)
                    }
                }

                // Live Accelerometer Stroke Readout
                if (settings.strokeDetectionEnabled && strokeDetector.isAvailable) {
                    StrokeReadout(
                        lastStroke = lastStroke,
                        targetRatio = settings.ratio,
                        detectorState = detectorState
                    )
                }

                // Start / Stop Button
                Button(
                    onClick = {
                        if (isRunning) {
                            engine.stop()
                            isRunning = false
                            beatPhase = BeatPhase.IDLE
                        } else {
                            prefs.save(settings)
                            isRunning = true
                            engine.start(
                                bpm = settings.bpm,
                                ratio = settings.ratio,
                                mode = settings.mode,
                                feedback = settings.feedback
                            ) { beatPhase = it }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        backgroundColor = if (isRunning) Color(0xFFDC2626) else Color(0xFF16A34A)
                    ),
                    modifier = Modifier
                        .height(34.dp)
                        .width(88.dp)
                ) {
                    Text(
                        text = if (isRunning) "STOP" else "START",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun StrokeReadout(
    lastStroke: StrokeMeasurement?,
    targetRatio: Double,
    detectorState: DetectorState
) {
    if (lastStroke != null) {
        val diff = abs(lastStroke.measuredRatio - targetRatio)
        val readoutColor = when {
            diff <= 0.15 -> Color(0xFF22C55E) // On target
            diff <= 0.30 -> Color(0xFFFBBF24) // Close
            else -> Color(0xFFF87171)         // Off target
        }
        val formattedRatio = String.format(Locale.US, "%.1f:1", lastStroke.measuredRatio)
        Text(
            text = "LAST $formattedRatio (${lastStroke.measuredBpm})",
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = readoutColor
        )
    } else {
        val (statusText, statusColor) = when (detectorState) {
            DetectorState.ARMED -> "STROKE READY" to Color(0xFF22C55E)
            DetectorState.BACKSWING, DetectorState.THROUGH_SWING -> "TRACKING..." to Color(0xFF38BDF8)
            DetectorState.COOLDOWN -> "RESETTING..." to Color(0xFF9CA3AF)
            DetectorState.IDLE -> "HOLD STILL" to Color(0xFF71717A)
        }
        Text(
            text = statusText,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            color = statusColor
        )
    }
}

@Composable
private fun StepButton(
    symbol: String,
    enabled: Boolean = true,
    sizeDp: Int = 34,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (enabled) Color(0xFF27272A) else Color(0xFF18181B))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) Color.White else Color(0xFF52525B)
        )
    }
}

@Composable
private fun PillToggle(label: String, active: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) Color(0xFF1F2937) else Color(0xFF18181B))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) Color(0xFF93C5FD) else Color(0xFF71717A)
        )
    }
}
