# Spartan 30

A native Android app (Kotlin, Jetpack Compose, Material 3) that guides you through a 30-minute,
zero-equipment bodyweight workout with Canvas-drawn exercise animations and a drift-free interval
timer. Strictly black and red, Spartan 300 style. Fully offline: no network, no login, no SDKs.

## Build

Requirements: JDK 17 and the Android SDK (platform 35).

```bash
./gradlew testDebugUnitTest assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Sideload it with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Every push also builds on GitHub Actions (`.github/workflows/android.yml`), which runs the unit
tests, uploads the APK as an artifact, and publishes it as a `debug-<branch>` pre-release.

## What's inside

| Area | Where |
| --- | --- |
| Workout plan (hard-coded 30:00 default) and timeline flattening | `data/Workout.kt` |
| Drift-free timer (`SystemClock.elapsedRealtime()`), pause/skip/previous/+15s | `timer/IntervalEngine.kt` |
| Session state, cues, history logging (`StateFlow` in a `ViewModel`) | `workout/WorkoutViewModel.kt` |
| Beeps (`ToneGenerator`), `TextToSpeech`, vibration | `cues/CuePlayer.kt` |
| DataStore Preferences: settings + history | `data/SpartanRepository.kt`, `data/History.kt` |
| Articulated stick-figure animator, box-breathing guide | `anim/ExerciseAnimator.kt`, `anim/PoseModel.kt` |
| Keyframes for 31 animations (generated) | `anim/AnimationLibrary.kt` from `tools/gen_poses.py` |
| Screens: splash, home, workout, summary, history, quick timer | `ui/screens/` |
| Foldable support (Galaxy Z Fold cover/inner screen, book + tabletop postures) | `ui/FoldSupport.kt`, `ui/screens/WorkoutScreen.kt` |

### Editing animations

Poses are authored as joint angles in `tools/gen_poses.py`. Re-run it to regenerate the Kotlin
keyframes and a contact sheet for visual QA:

```bash
python3 tools/gen_poses.py --sheet /tmp/poses.png
```

### Foldables

The activity handles size changes itself (`configChanges`) and all session state lives in an
activity-scoped `ViewModel` driven by a monotonic clock, so folding or unfolding a Galaxy Z Fold
mid-workout never resets or skews the timer. The workout screen stacks on narrow screens (cover
screen), goes side by side on wide screens (inner screen), splits at the hinge in book posture,
and puts visuals above / controls below the hinge in tabletop posture.

## Fonts

Bebas Neue and Oswald, both under the SIL Open Font License (see `licenses/`).
