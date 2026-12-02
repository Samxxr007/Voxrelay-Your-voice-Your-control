<div align="center">

<h1>voxrelay.</h1>

<h3>Your voice. Your control.</h3>

<p>A native Android companion for voice-controlled embedded automation.<br/>Speak a command, connect directly to your ESP32, and control your space.</p>

[![Download APK](https://img.shields.io/badge/Download-Android_APK-C5F36B?style=for-the-badge&logo=android&logoColor=111714)](https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control/releases/latest) [![GitHub release](https://img.shields.io/github/v/release/Samxxr007/Voxrelay-Your-voice-Your-control?style=for-the-badge&color=202822)](https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control/releases)

[![Android verification](https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control/actions/workflows/android.yml) ![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white) ![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white) ![Bluetooth Classic](https://img.shields.io/badge/Bluetooth-Classic_SPP-1769E0?logo=bluetooth&logoColor=white)

[Overview](#overview) · [Get started](#get-started) · [Architecture](#system-architecture) · [Build from source](#build-from-source) · [Troubleshooting](#troubleshooting)

</div>

---

## Overview

**VoxRelay** bridges mobile software and embedded electronics through a direct Bluetooth connection. Built with Kotlin and Jetpack Compose, it turns an ESP32 relay-and-buzzer prototype into a dedicated Android control experience — without requiring an account, cloud backend, or Wi-Fi for manual appliance control.

The project brings together native Android development, speech recognition, real-time serial communication and embedded automation in a single local-first platform. A deterministic voice command parser translates supported phrases into a small, predictable firmware protocol.

> **Current release: v1.0.2 — Voice Compatibility Update.** The latest version introduces a genuine system speech recognition fallback, microphone testing without hardware activation, and improved support for offline language models. [View release notes](https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control/releases/tag/v1.0.2).

## What you can do

| Capability | Experience |
| :--- | :--- |
| **Manual control** | Switch the connected light on or off and request the controller state. |
| **Voice commands** | Speak supported commands using Android speech recognition and local command interpretation. |
| **Direct Bluetooth** | Connect to a paired ESP32 using Bluetooth Classic RFCOMM, with acknowledgement handling and bounded reconnection attempts. |
| **Audio feedback** | Test the hardware buzzer and optionally hear spoken command confirmations. |
| **Microphone test** | Check speech transcription independently of Bluetooth hardware; no appliance command is sent. |
| **Activity history** | Review locally stored command outcomes and export activity as CSV. |
| **Auto-off timer** | Schedule an OFF command while the app and connection remain available. |
| **Diagnostics** | Inspect serial messages, acknowledgement latency and connection errors. |
| **Demo mode** | Explore the interface with an explicitly labelled simulated controller. |

## Designed to feel native

VoxRelay uses a restrained industrial design system: graphite surfaces, a lime accent, Manrope headings and Inter body typography. Both dark and light themes are available, with system-theme support.

| Home | Voice | Devices |
| :--- | :--- | :--- |
| Relay control, status and quick actions | Live speech feedback and command interpretation | Pairing, controller selection and connection state |
| **Activity** | **Settings** | **Diagnostics** |
| Command history and CSV export | Speech, appearance and connectivity preferences | Raw protocol logs and troubleshooting |

See the [design system](DESIGN_SYSTEM.md) for typography, spacing, colour tokens and component guidelines.

## Get started

### 1. Install the Android app

Download `app-debug.apk` from the [latest GitHub release](https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control/releases/latest). VoxRelay requires Android 8.0 (API 26) or later and a phone supporting Bluetooth Classic.

Open the downloaded APK and allow installation from the relevant source if Android prompts you. These are debug-signed builds distributed through GitHub, not Google Play releases. If an existing installation uses a different signing certificate, export your activity history before uninstalling it; uninstalling clears local app data.

### 2. Connect your controller

1. Power the ESP32 running compatible firmware and pair with `SmartHome360` in Android Bluetooth settings.
2. Close any competing serial terminal app or disconnect another phone from the controller.
3. Open VoxRelay and grant the requested Nearby Devices permissions (or equivalent permissions for your Android version).
4. Select the controller in **Devices** or the initial setup screen.
5. Connect and allow the app to synchronize the commanded relay state.

### 3. Control your space

Use the manual toggle first. Then tap the microphone, grant microphone permission and try one of these phrases:

| Say this | Expected action |
| :--- | :--- |
| “Turn on the light” | Command relay ON |
| “Switch off the bulb” | Command relay OFF |
| “Is the light on?” | Request controller state |
| “Test the buzzer” | Trigger buzzer test |

The app also accepts additional supported variations. Ambiguous, negated or unrecognized instructions are rejected rather than guessed.

## Hardware configuration

| Component | Configuration |
| :--- | :--- |
| Microcontroller | DOIT ESP32 DevKit V1 with Bluetooth Classic |
| Relay control | GPIO 23 (D23), compatible relay driver/module |
| Buzzer control | GPIO 22 (D22), suitable driver and rated power supply |
| Load | Light bulb or other appropriately rated test load |
| Bluetooth device | `SmartHome360` (preferred names also include `VoxRelay`) |
| Firmware environment | Arduino framework / PlatformIO |
| USB serial monitor | 115200 baud |

> [!IMPORTANT]
> This repository contains the Android application. A separately programmed ESP32 running compatible firmware is required for real hardware operation. Verify relay polarity, GPIO compatibility and buzzer electrical ratings before connection.

> [!WARNING]
> Keep mains power disconnected during breadboard and USB testing. Use a properly rated, enclosed and isolated switching assembly for AC loads under qualified supervision. A firmware acknowledgement reports the commanded state; it does not independently prove that a physical bulb has switched. The app timer and Bluetooth connection are not safety interlocks.

## System architecture

<p align="center">
  <img src="docs/assets/system-architecture.svg" alt="VoxRelay system architecture: Android voice and manual controls, Bluetooth Classic SPP, ESP32, relay and buzzer" width="960"/>
</p>

Voice and manual inputs converge in the Android command manager. Commands travel over Bluetooth Classic SPP to the ESP32; acknowledgements update the app's state and activity history.

[View full-size architecture diagram](docs/assets/system-architecture.svg)

### Bluetooth protocol

Communication uses RFCOMM with the standard SPP service UUID `00001101-0000-1000-8000-00805F9B34FB`. Commands are UTF-8 plain text, terminated with a newline (`\n`).

| Command | Expected firmware response |
| :--- | :--- |
| `on` | `Light ON` |
| `off` | `Light OFF` |
| `status` | `Light ON` or `Light OFF` |
| `buzzer` / `beep` | `Buzzer Test Completed` |
| Unsupported command | `Invalid Command` |

Only one command may await acknowledgement at a time. If a command times out, the connection is invalidated to avoid confusing a delayed response with a subsequent request. The app requests `status` when establishing a new connection.

See the full [protocol specification](BLUETOOTH_PROTOCOL.md) for supported messages.

## Voice recognition and privacy

VoxRelay prefers on-device speech recognition with **English (India)** (`en-IN`) as its default. English (US) and English (UK) are selectable in Settings.

- On Android 12 and newer, the app checks for a compatible on-device recognizer.
- On supported Android 13+ devices, it can check recognition support and request language model downloads.
- If offline recognition is unavailable, the user can explicitly opt into the system recognition service, which may use an internet connection.
- Use **Test microphone** to check transcription without issuing a hardware command.
- Manual Bluetooth commands work without internet. Offline speech recognition depends on the installed speech service and language models.

Command history and preferences are stored locally. No VoxRelay account or cloud backend is required. If system speech recognition is enabled, speech processing is subject to the selected provider’s behaviour and privacy policies.

## Technology stack

| Layer | Technology |
| :--- | :--- |
| Language | Kotlin 2.0.21 |
| User interface | Jetpack Compose, Material 3, Navigation Compose |
| Architecture | MVVM, Repository pattern, Hilt, Coroutines and StateFlow |
| Connectivity | Android Bluetooth Classic RFCOMM |
| Speech | Android SpeechRecognizer and TextToSpeech |
| Persistence | Room 2.6.1 and DataStore 1.1.1 |
| Build | Gradle 8.9, AGP 8.7.3, JDK 17 |
| Android SDK | Min 26 · Compile 35 · Target 35 |
| CI/CD | GitHub Actions |

### Project structure

```text
app/src/main/java/com/voxrelay/app/
├── core/
│   ├── bluetooth/     # RFCOMM transport, permissions and protocol
│   ├── voice/         # Speech recognition, parser and TTS
│   └── model/         # Connection, appliance and voice states
├── data/
│   ├── local/         # Room database and activity records
│   ├── preferences/   # DataStore settings
│   └── repository/    # Hardware, demo and persistence coordination
├── di/                # Hilt dependency injection
├── ui/
│   ├── components/    # Reusable UI components
│   ├── navigation/    # Navigation graph
│   ├── screens/       # Application screens
│   └── theme/         # VoxRelay design tokens
└── viewmodel/         # Presentation logic and observable state
```

## Build from source

Install JDK 17 and Android Studio with Android SDK Platform 35 and Build Tools 35.0.0. Set `JAVA_HOME` to your JDK 17 installation and configure the Android SDK through Android Studio or `local.properties`. The project uses the Gradle wrapper; a standalone Gradle installation is unnecessary.

```bash
git clone https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control.git
cd Voxrelay-Your-voice-Your-control
```

**Windows (PowerShell)**

```powershell
.\gradlew.bat --version
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug
```

**Linux / macOS**

```bash
bash gradlew --version
bash gradlew testDebugUnitTest lintDebug assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

Install on a physical Android device with USB debugging enabled:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Application ID: `com.voxrelay.app` (`com.voxrelay.app.debug` for debug builds).

## Troubleshooting

| Problem | What to check |
| :--- | :--- |
| Controller does not appear | Pair the ESP32 in system Bluetooth settings and refresh the Devices screen. |
| Connection refused or occupied | Disconnect other phones or serial terminal applications, then retry. |
| Controller did not respond | Check ESP32 power and firmware. Reconnect and inspect Diagnostics. |
| Voice works on one phone but not another | Run Test microphone; check permissions, speech provider and selected language. |
| Offline model unavailable | Request the model download if supported, try another installed language, or opt into system recognition. |
| Microphone unavailable | Grant microphone permission, enable system microphone access and close competing recording apps. |
| APK cannot update existing installation | Check signing compatibility; export history before uninstalling the older build if necessary. |

## Verification and release history

GitHub Actions runs unit tests, Android lint and APK compilation before creating a new versioned release. See [the latest v1.0.2 successful build](https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control/actions/runs/46866272952).

| Release | Highlights |
| :--- | :--- |
| [v1.0.2](https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control/releases/tag/v1.0.2) | Speech compatibility, real system fallback, microphone test and language-model support. |
| [v1.0.1](https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control/releases/tag/v1.0.1) | Bluetooth session isolation, timeout handling, portable builds and CI/CD. |
| [v1.0.0](https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control/releases/tag/v1.0.0) | Initial native Android application with manual and voice controls. |

**Verification limits:** Passing automated checks does not certify physical hardware or speech recognition across all phones. End-to-end Bluetooth and appliance operation require physical device testing. Instrumented UI tests previously encountered an Android preview emulator compatibility issue; refer to the [testing report](TESTING_REPORT.md) for its original baseline results. The auto-off timer is not a guaranteed background or safety-critical cutoff.

## Documentation and feedback

| Resource | Purpose |
| :--- | :--- |
| [Design system](DESIGN_SYSTEM.md) | Colours, type and layout guidelines |
| [Bluetooth protocol](BLUETOOTH_PROTOCOL.md) | Commands, responses and transport |
| [Testing report](TESTING_REPORT.md) | Baseline testing and hardware verification checklist |
| [GitHub Issues](https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control/issues) | Bug reports and feature suggestions |

When reporting a voice or Bluetooth issue, include your Android version, phone model, VoxRelay version and the relevant diagnostic error. Avoid posting device identifiers or personal speech transcripts publicly.

Bundled Manrope and Inter font licences are available in [licenses/](licenses/). A separate application source-code licence has not yet been specified in this repository.

---

<div align="center">

**VoxRelay** · Native Android × Embedded Systems

*Your voice. Your control.*

[Releases](https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control/releases) · [Report an issue](https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control/issues) · [Build status](https://github.com/Samxxr007/Voxrelay-Your-voice-Your-control/actions)

</div>
