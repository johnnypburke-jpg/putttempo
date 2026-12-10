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
- **On-Green Ergonomics**: High-contrast dark UI, color-coded beat ring (Cyan = Start, Amber = Transition, Green = Impact), automatic preference saving, and wake-lock while active

## Project Structure

- `app/src/main/java/com/example/putttempo/MainActivity.kt` — Wear OS Compose UI, crown input, wake-lock, sensor lifecycle, Tile auto-start
- `app/src/main/java/com/example/putttempo/TempoEngine.kt` — Drift-free metronome scheduler, synthesized PCM `AudioTrack` tones, differentiated haptics
- `app/src/main/java/com/example/putttempo/TempoModels.kt` — Presets, enums, and pure timing math
- `app/src/main/java/com/example/putttempo/TempoPreferences.kt` — SharedPreferences persistence + Wear OS Tile update trigger
- `app/src/main/java/com/example/putttempo/sensor/StrokeAnalyzer.kt` — Orientation-independent putting stroke state machine
- `app/src/main/java/com/example/putttempo/sensor/StrokeDetector.kt` — Android `SensorManager` wrapper (`TYPE_LINEAR_ACCELERATION` with `TYPE_ACCELEROMETER` fallback)
- `app/src/main/java/com/example/putttempo/tile/PuttTempoTileService.kt` — Wear OS Tile with one-tap auto-start
- `app/src/test/java/com/example/putttempo/` — Unit tests for timing math and stroke detection

## Building & Installing on Your Watch

### Option 1: Cloud Build via GitHub Actions (No Android Studio Required)

1. Push this repository to GitHub (`main` branch).
2. The workflow in `.github/workflows/build-apk.yml` automatically runs unit tests, compiles `PuttTempo.apk`, and publishes it to the **latest** GitHub Release.
3. Download directly (or link from your Golf Suite site) using:
   ```text
   https://github.com/<YOUR_USERNAME>/<YOUR_REPO>/releases/download/latest/PuttTempo.apk
   ```
   *(You can also trigger a build anytime from the **Actions → Build PuttTempo Wear OS APK → Run workflow** button.)*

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
