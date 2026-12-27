# PuttTempo — Native Wear OS Putting Metronome

A standalone Wear OS 3+ (API 30+) putting metronome built with Kotlin and Jetpack Compose for Wear OS. Runs low-latency wrist haptics and synthesized zero-asset PCM audio directly on your watch—no phone or earbuds required.

## Features

- **Exact `puttronome` Presets**:
  - 9 BPM presets: `82, 86, 90, 95, 100, 106, 113, 120, 129` (22 down to 14 frames at 30 fps)
  - 5 backswing-to-through ratios: `2.0, 2.1, 2.2, 2.3, 2.4`
- **Two Practice Modes**:
  - `STROKE`: 3-beat cue sequence (Start → Top → Impact) + 2.0s reset pause
  - `RHYTHM`: continuous looping cadence
- **Feedback Modes**: `VIB` (haptics only), `SND` (synthesized 660 / 880 / 1320 Hz sine tones), or `BOTH`
- **Rotating Crown / Bezel Control**:
  - Spin the watch crown or bezel to step through BPM presets with tactile detent ticks
  - Tap the Ratio readout (`2.0:1`) to aim the crown at Ratio; tap BPM to switch back
- **Wear OS Tile**:
  - Swipe to the **PuttTempo** Tile on the putting green to see your saved preset and tap **START** for one-tap launch + immediate metronome start
- **Accelerometer Stroke Detection (`SNS`)**:
  - Orientation-independent 3-axis linear acceleration analyzer (works on either wrist, left- or right-handed)
  - Hold still at address until `STROKE READY` appears, make your stroke, and read your actual ratio and BPM (`LAST 2.0:1 (90)`) color-coded against your target ratio
- **Wind & Plays-Like Caddie Glance (`WIND`)**:
  - Tap the **WIND** pill from PuttTempo to switch to the live compass + weather caddie
  - Pulls local wind speed, gusts, direction, temperature, and elevation from **Open-Meteo** (free, no API key required) using watch GPS, with offline caching of the last reading
  - Point your wrist down the fairway for a live relative wind arrow (`HURT L→R`, `HELPING`, `CROSS R→L`), spin the crown to dial your target yardage, and read instant **Plays Like** distance + **Lateral Aim** offset
  - Tap **LOCK AIM** to freeze your target bearing so you can lower your wrist and read it cleanly; toggle between Imperial (`YDS / mph / °F / ft`) and Metric (`M / km/h / °C / m`) in-app
- **On-Green Ergonomics**: High-contrast dark UI, color-coded beat ring (Cyan = Start, Amber = Transition, Green = Impact), automatic preference saving, and wake-lock while active

## Project Structure

- `app/src/main/java/com/example/putttempo/MainActivity.kt` — Wear OS Compose UI, PuttTempo ↔ Wind Caddie navigation, crown input, wake-lock, sensor lifecycle, Tile auto-start
- `app/src/main/java/com/example/putttempo/TempoEngine.kt` — Drift-free metronome scheduler, synthesized PCM `AudioTrack` tones, differentiated haptics
- `app/src/main/java/com/example/putttempo/TempoModels.kt` — Presets, enums, and pure timing math
- `app/src/main/java/com/example/putttempo/TempoPreferences.kt` — SharedPreferences persistence (tempo, wind settings, cached weather) + Wear OS Tile update trigger
- `app/src/main/java/com/example/putttempo/sensor/StrokeAnalyzer.kt` — Orientation-independent putting stroke state machine
- `app/src/main/java/com/example/putttempo/sensor/StrokeDetector.kt` — Android `SensorManager` wrapper (`TYPE_LINEAR_ACCELERATION` with `TYPE_ACCELEROMETER` fallback)
- `app/src/main/java/com/example/putttempo/tile/PuttTempoTileService.kt` — Wear OS Tile with one-tap auto-start
- `app/src/main/java/com/example/putttempo/wind/WindModels.kt` & `WindCalculator.kt` — Golf wind vector, Plays-Like distance (wind + temp + altitude), and lateral drift math
- `app/src/main/java/com/example/putttempo/wind/OpenMeteoClient.kt` — Zero-dependency Open-Meteo weather & elevation client
- `app/src/main/java/com/example/putttempo/wind/CompassTracker.kt` & `WatchLocationProvider.kt` — Tilt-compensated watch compass and `LocationManager` GPS provider
- `app/src/main/java/com/example/putttempo/wind/WindCaddieScreen.kt` — Wear OS Compose Wind & Plays-Like Caddie UI
- `app/src/test/java/com/example/putttempo/` — Unit tests for timing math, stroke detection, wind ballistics, and Open-Meteo parsing

## Building & Installing on Your Watch

### Option 1: Cloud Build via GitHub Actions (No Android Studio Required)

1. Push to `main` on GitHub.
2. The workflow in `.github/workflows/build-apk.yml` automatically runs unit tests, compiles `PuttTempo.apk`, and publishes it to the **latest** GitHub Release.
3. Download directly (or from Central Depot) using:
   ```text
   https://github.com/johnnypburke-jpg/putttempo/releases/download/latest/PuttTempo.apk
   ```
   *(You can also trigger a build anytime from **Actions → Build PuttTempo Wear OS APK → Run workflow**. Note: Option 1 builds the APK in the cloud, but you still sideload it to your watch via Wireless ADB or Wear Installer.)*

### Permissions, Signing & Battery Notes

- **Permissions:** Location (optional, only for Wind Caddie GPS weather), Vibration (haptics), and Wake Lock (keeps tempo ticking while practicing).
- **Signing:** Debug-signed for personal sideloading (`adb install -r PuttTempo.apk` updates in place without wiping presets).
- **Battery:** Metronome and Wind Caddie release sensors and wake-locks immediately when stopped or backgrounded.

### Option 2: Local Build in Android Studio

1. Open this folder in **Android Studio** (Ladybug or newer with JDK 17 and Android SDK API 35).
2. Let Gradle sync and run `./gradlew testDebugUnitTest` (or run tests from Android Studio) to verify the unit tests.
3. On your watch:
   - Go to **Settings → About watch → Versions** and tap **Build number** 7 times to enable Developer Options.
   - Go to **Settings → Developer options** and enable **ADB debugging** and **Wireless debugging**.
   - Tap **Wireless debugging → Pair new device** to get the IP, port, and 6-digit pairing code.
4. Pair and connect via ADB:
   ```bash
   adb pair <WATCH_IP>:<PAIR_PORT>
   adb connect <WATCH_IP>:<DEBUG_PORT>
   ```
5. Select your watch in Android Studio and click **Run** (or run `adb install PuttTempo.apk`).
6. On your watch, add the **PuttTempo** Tile via the Tiles carousel for one-swipe launching on the putting green.
