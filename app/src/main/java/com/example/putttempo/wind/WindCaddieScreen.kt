package com.example.putttempo.wind

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun WindCaddieScreen(
    settings: WindCaddieSettings,
    cachedWeather: WeatherSnapshot?,
    compassTracker: CompassTracker,
    locationProvider: WatchLocationProvider,
    hasLocationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    onSettingsChanged: (WindCaddieSettings) -> Unit,
    onWeatherUpdated: (WeatherSnapshot) -> Unit,
    onDetentHaptic: () -> Unit,
    onSwitchToPutt: () -> Unit
) {
    var weather by remember(cachedWeather) { mutableStateOf(cachedWeather) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var liveHeadingDeg by remember { mutableFloatStateOf(0f) }
    var lockedHeadingDeg by remember { mutableStateOf<Float?>(null) }
    var rotaryAccumPx by remember { mutableFloatStateOf(0f) }

    val focusRequester = remember { FocusRequester() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val effectiveBearingDeg = (lockedHeadingDeg ?: liveHeadingDeg).toDouble()

    fun refreshWeather(forceFreshLocation: Boolean) {
        if (!hasLocationPermission) {
            onRequestLocationPermission()
            return
        }
        if (isLoading) return
        scope.launch {
            isLoading = true
            errorMessage = null
            val location = locationProvider.getBestLocation(forceFresh = forceFreshLocation)
            if (location == null) {
                errorMessage = "NO GPS FIX"
                isLoading = false
                return@launch
            }
            val result = OpenMeteoClient.fetchCurrentWeather(location.latitude, location.longitude)
            result.onSuccess { snapshot ->
                weather = snapshot
                onWeatherUpdated(snapshot)
                errorMessage = null
            }.onFailure {
                errorMessage = "NO SIGNAL"
            }
            isLoading = false
        }
    }

    fun stepTargetYards(deltaSteps: Int, haptic: Boolean = false) {
        val nextYards = (settings.targetYards + deltaSteps * WindCalculator.STEP_YARDS)
            .coerceIn(WindCalculator.MIN_TARGET_YARDS, WindCalculator.MAX_TARGET_YARDS)
        if (nextYards != settings.targetYards) {
            if (haptic) onDetentHaptic()
            onSettingsChanged(settings.copy(targetYards = nextYards))
        }
    }

    // Grab rotary focus immediately when entering the screen
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    // Auto-fetch weather on entry or once permission is granted (if missing or > 10 min old)
    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission) {
            val current = weather
            val isStale = current == null ||
                (System.currentTimeMillis() - current.fetchedAtMillis) > 10L * 60L * 1000L
            if (isStale) {
                refreshWeather(forceFreshLocation = false)
            }
        }
    }

    // Run compass only while resumed and unlocked
    DisposableEffect(lifecycleOwner, lockedHeadingDeg) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (lockedHeadingDeg == null && compassTracker.isAvailable) {
                        compassTracker.start { liveHeadingDeg = it }
                    }
                }
                Lifecycle.Event.ON_PAUSE -> compassTracker.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        if (lockedHeadingDeg == null && compassTracker.isAvailable &&
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        ) {
            compassTracker.start { liveHeadingDeg = it }
        } else {
            compassTracker.stop()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            compassTracker.stop()
        }
    }

    val playsLike = remember(weather, settings.targetYards, effectiveBearingDeg) {
        weather?.let {
            WindCalculator.calculate(
                targetYards = settings.targetYards,
                shotBearingDeg = effectiveBearingDeg,
                weather = it
            )
        }
    }

    val accentColor = when (playsLike?.category) {
        WindEffectCategory.HURTING -> Color(0xFFF87171) // Red: Hurting
        WindEffectCategory.HELPING -> Color(0xFF22C55E) // Green: Helping
        WindEffectCategory.CROSS -> Color(0xFF38BDF8)   // Cyan: Crosswind
        WindEffectCategory.CALM -> Color(0xFF94A3B8)    // Slate: Calm
        null -> Color(0xFF262626)
    }

    val distUnitLabel = if (settings.unit == DistanceUnit.IMPERIAL) "YDS" else "M"
    val windUnitLabel = if (settings.unit == DistanceUnit.IMPERIAL) "mph" else "km/h"
    val tempUnitLabel = if (settings.unit == DistanceUnit.IMPERIAL) "°F" else "°C"
    val elevUnitLabel = if (settings.unit == DistanceUnit.IMPERIAL) "ft" else "m"

    MaterialTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onRotaryScrollEvent { event ->
                    rotaryAccumPx += event.verticalScrollPixels
                    val detentPx = 48f
                    if (abs(rotaryAccumPx) >= detentPx) {
                        val step = if (rotaryAccumPx > 0f) 1 else -1
                        rotaryAccumPx = 0f
                        stepTargetYards(step, haptic = true)
                    }
                    true
                }
                .focusRequester(focusRequester)
                .focusable(),
            contentAlignment = Alignment.Center
        ) {
            // Perimeter compass ring + directional wind pointer
            WindRingCanvas(
                ringColor = accentColor,
                windArrowDeg = playsLike?.windArrowDeg,
                showWindPointer = playsLike != null && playsLike.category != WindEffectCategory.CALM
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top quick bar: switch to PuttTempo, toggle YDS/M, manual refresh
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    WindPill(label = "PUTT", active = false, onClick = onSwitchToPutt)
                    WindPill(
                        label = distUnitLabel,
                        active = true,
                        onClick = {
                            val nextUnit = if (settings.unit == DistanceUnit.IMPERIAL) {
                                DistanceUnit.METRIC
                            } else {
                                DistanceUnit.IMPERIAL
                            }
                            onSettingsChanged(settings.copy(unit = nextUnit))
                        }
                    )
                    WindPill(
                        label = if (isLoading) "..." else "↻",
                        active = !isLoading,
                        onClick = { refreshWeather(forceFreshLocation = true) }
                    )
                }

                // Center content
                when {
                    !hasLocationPermission -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "GPS NEEDED\nFOR LIVE WIND",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFD4D4D8),
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onRequestLocationPermission,
                                colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF16A34A)),
                                modifier = Modifier
                                    .height(34.dp)
                                    .width(96.dp)
                            ) {
                                Text(text = "ALLOW", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    playsLike != null && weather != null -> {
                        val w = weather!!
                        val windVal = WindCalculator.formatWindSpeed(w.windSpeedMph, settings.unit)
                        val gustVal = WindCalculator.formatWindSpeed(w.windGustMph, settings.unit)
                        val targetDisplay = WindCalculator.formatDistance(playsLike.targetYards, settings.unit)
                        val playsLikeDisplay = WindCalculator.formatDistance(playsLike.playsLikeYards, settings.unit)
                        val deltaDisplay = playsLikeDisplay - targetDisplay
                        val aimDisplay = WindCalculator.formatDistance(abs(playsLike.aimOffsetYards), settings.unit)

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            // Wind speed + gusts + directional arrow
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (playsLike.category != WindEffectCategory.CALM) {
                                    WindArrowIcon(
                                        angleDeg = playsLike.windArrowDeg,
                                        color = accentColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                val gustSuffix = if (gustVal > windVal + 2) " G$gustVal" else ""
                                Text(
                                    text = "$windVal $windUnitLabel$gustSuffix",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            Text(
                                text = playsLike.windLabel,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor
                            )

                            // Target distance adjuster (crown or +/-)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WindStepButton("-") { stepTargetYards(-1) }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$targetDisplay ${distUnitLabel.lowercase()}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFE4E4E7)
                                    )
                                    Text(
                                        text = "TARGET • CROWN",
                                        fontSize = 7.sp,
                                        color = Color(0xFF71717A)
                                    )
                                }
                                WindStepButton("+") { stepTargetYards(1) }
                            }

                            // Hero: Plays Like yardage + delta
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "PLAYS",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFA1A1AA),
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                                Text(
                                    text = "$playsLikeDisplay",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                val deltaPrefix = if (deltaDisplay > 0) "+" else ""
                                Text(
                                    text = "$deltaPrefix$deltaDisplay",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }

                            // Lateral aim cue
                            val aimText = when {
                                aimDisplay == 0 -> "AIM STRAIGHT"
                                playsLike.aimOffsetYards > 0 -> "AIM $aimDisplay $distUnitLabel RIGHT"
                                else -> "AIM $aimDisplay $distUnitLabel LEFT"
                            }
                            Text(
                                text = aimText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (aimDisplay == 0) Color(0xFF9CA3AF) else Color(0xFFFDE047)
                            )
                        }
                    }

                    isLoading -> {
                        Text(
                            text = "FETCHING WIND...",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF38BDF8)
                        )
                    }

                    else -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = errorMessage ?: "TAP TO LOAD WIND",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFF87171)
                            )
                            Button(
                                onClick = { refreshWeather(forceFreshLocation = true) },
                                colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFF2563EB)),
                                modifier = Modifier
                                    .height(32.dp)
                                    .width(88.dp)
                            ) {
                                Text(text = "RETRY", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Bottom: Lock Bearing button + weather conditions footer
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val isLocked = lockedHeadingDeg != null
                    val cardinal = WindCalculator.cardinalDirection(effectiveBearingDeg)
                    val bearingInt = effectiveBearingDeg.toInt() % 360
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isLocked) Color(0xFF92400E) else Color(0xFF1F2937))
                            .clickable {
                                onDetentHaptic()
                                lockedHeadingDeg = if (isLocked) null else liveHeadingDeg
                            }
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isLocked) "LOCKED · $cardinal $bearingInt°" else "LOCK AIM · $cardinal",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isLocked) Color(0xFFFDE68A) else Color(0xFFE5E7EB)
                        )
                    }

                    if (weather != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        val w = weather!!
                        val tempDisplay = WindCalculator.formatTemperature(w.temperatureF, settings.unit)
                        val elevDisplay = WindCalculator.formatElevation(w.elevationMeters, settings.unit)
                        val ageMinutes = ((System.currentTimeMillis() - w.fetchedAtMillis) / 60_000L).coerceAtLeast(0L)
                        val ageLabel = if (ageMinutes == 0L) "now" else "${ageMinutes}m"
                        val statusSuffix = if (errorMessage != null) " · offline" else ""
                        Text(
                            text = "$tempDisplay$tempUnitLabel · $elevDisplay$elevUnitLabel · $ageLabel$statusSuffix",
                            fontSize = 8.sp,
                            color = Color(0xFF71717A)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WindRingCanvas(
    ringColor: Color,
    windArrowDeg: Float?,
    showWindPointer: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val strokePx = 4.dp.toPx()
        val radius = (size.minDimension - strokePx) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        // Base perimeter ring
        drawCircle(
            color = ringColor.copy(alpha = 0.55f),
            radius = radius,
            center = center,
            style = Stroke(width = strokePx)
        )

        // Small white 12 o'clock target pip (pin direction)
        drawLine(
            color = Color.White,
            start = Offset(center.x, strokePx * 0.4f),
            end = Offset(center.x, strokePx * 2.2f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Perimeter wind-origin triangle pointing inward along the wind flow
        if (showWindPointer && windArrowDeg != null) {
            val windFromRelativeDeg = (windArrowDeg + 180f) % 360f
            rotate(degrees = windFromRelativeDeg, pivot = center) {
                val tipY = strokePx * 2.8f
                val baseY = strokePx * 0.2f
                val halfBase = 5.dp.toPx()
                val path = Path().apply {
                    moveTo(center.x, tipY)
                    lineTo(center.x - halfBase, baseY)
                    lineTo(center.x + halfBase, baseY)
                    close()
                }
                drawPath(path = path, color = ringColor)
            }
        }
    }
}

@Composable
private fun WindArrowIcon(
    angleDeg: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        rotate(degrees = angleDeg, pivot = Offset(cx, cy)) {
            // Arrow pointing UP (0° = tailwind toward 12 o'clock)
            val path = Path().apply {
                moveTo(cx, size.height * 0.10f)
                lineTo(size.width * 0.82f, size.height * 0.85f)
                lineTo(cx, size.height * 0.66f)
                lineTo(size.width * 0.18f, size.height * 0.85f)
                close()
            }
            drawPath(path = path, color = color)
        }
    }
}

@Composable
private fun WindStepButton(symbol: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(Color(0xFF27272A))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = symbol, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
}

@Composable
private fun WindPill(label: String, active: Boolean, onClick: () -> Unit) {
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
            color = if (active) Color(0xFF93C5FD) else Color(0xFFA1A1AA)
        )
    }
}
