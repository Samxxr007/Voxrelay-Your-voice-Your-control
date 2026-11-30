# VoxRelay

**Your voice. Your control.**

VoxRelay is a local-first, native Android application built with Kotlin and Jetpack Compose for controlling an ESP32-based relay and buzzer automation system over Bluetooth Classic (SPP).

---

## Overview

- **Brand:** VoxRelay (`voxrelay.`)
- **Package:** `com.voxrelay.app`
- **Version:** `1.0.0`
- **Architecture:** MVVM + Repository Pattern + Hilt DI + StateFlow
- **Connectivity:** Native Android Bluetooth Classic RFCOMM (`SPP UUID: 00001101-0000-1000-8000-00805F9B34FB`)
- **Voice:** Android `SpeechRecognizer` (prefers on-device recognition, default `en-IN`) + deterministic local parser + Android `TextToSpeech`
- **Persistence:** Room Database (activity history) + DataStore Preferences (user settings)

---

## Technology Stack

- **Language:** Kotlin 2.0.21
- **UI:** Jetpack Compose (BOM 2024.11.00) + Material 3 + Navigation Compose
- **DI:** Hilt 2.52 + KSP 2.0.21-1.0.28
- **Local Storage:** Room 2.6.1, DataStore Preferences 1.1.1
- **Build System:** Gradle 8.9 (Kotlin DSL), AGP 8.7.3, JVM Target 17
- **Android SDK:** Min SDK 26, Compile SDK 35, Target SDK 35

---

## Application Architecture

```
app/src/main/java/com/voxrelay/app/
  MainActivity.kt
  VoxRelayApplication.kt
  core/
    bluetooth/
      BluetoothController.kt          # System BluetoothAdapter & paired devices
      BluetoothConnectionManager.kt   # Single RFCOMM socket, serialized commands, reader loop
      BluetoothPermissions.kt         # API 31+ & legacy runtime permission checks
      BluetoothProtocol.kt            # SPP UUID, command encoding, response parsing
    voice/
      SpeechRecognitionManager.kt     # On-device & fallback SpeechRecognizer with session IDs
      VoiceCommandParser.kt           # Deterministic local parser with negation rejection
      TextToSpeechManager.kt          # Spoken acknowledgements with feedback prevention
    model/                            # Sealed state models (ConnectionState, ApplianceState, VoiceState)
  data/
    local/                            # Room Database, DAO, ActivityEntity
    preferences/                      # DataStore settings
    repository/                       # BluetoothRepository (with explicit Demo Mode), ActivityRepository, SettingsRepository
  di/
    AppModule.kt                      # Hilt bindings for Room
  ui/
    theme/                            # Dark & Light palettes, Manrope + Inter typography, 12-14dp shapes
    components/                       # ApplianceCard, VoiceButton, ConnectionIndicator, ActivityRow
    screens/                          # Setup, Home, Voice, Devices, Activity, Settings, Diagnostics
    navigation/                       # AppNavigation
  viewmodel/                          # Home, Devices, Voice, Activity, Settings ViewModels
```

---

## Hardware Requirements & ESP32 GPIO Configuration

- **Microcontroller:** DOIT ESP32 DevKit V1 (internal Bluetooth Classic)
- **Relay Module:** Single-channel 5V relay module on **GPIO 23**
- **Buzzer:** Two-pin buzzer on **GPIO 22**
- **Load:** Electrical light bulb
- **Firmware:** Arduino framework (PlatformIO), baud rate `115200`
- **Advertised Bluetooth Name:** `SmartHome360` (also supports `VoxRelay`)

> **Important:** Firmware acknowledgements (`Light ON`, `Light OFF`) confirm that the ESP32 processed the command and set GPIO 23. They do not independently verify physical AC/DC load switching.

---

## Existing Bluetooth Command Protocol

See [BLUETOOTH_PROTOCOL.md](BLUETOOTH_PROTOCOL.md) for the complete specification.

Every outgoing command is UTF-8 encoded and terminated with `\n`:

| Command | Purpose | Expected Firmware Response |
|---|---|---|
| `on` | Turn relay ON | `Light ON` |
| `off` | Turn relay OFF | `Light OFF` |
| `status` | Query commanded relay state | `Light ON` or `Light OFF` |
| `buzzer` | Test buzzer | `Buzzer Test Completed` |
| `beep` | Test buzzer | `Buzzer Test Completed` |

---

## Android Setup & Build Instructions

### Prerequisites
- JDK 17 (configured in `gradle.properties` via `org.gradle.java.home`)
- Android SDK Platform 35 & Build Tools 35.0.0

### Build Commands (Windows)

```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

Debug APK output path:
```
app/build/outputs/apk/debug/app-debug.apk
```

### Installing the APK on a Physical Device

```powershell
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Bluetooth Pairing Instructions

1. Power on the ESP32 running the `SmartHome360` firmware.
2. On your Android phone, open **Settings → Bluetooth** and pair with **SmartHome360**.
3. Close any competing serial terminal apps (such as *Serial Bluetooth Terminal*) so the RFCOMM channel is free.
4. Open **VoxRelay**, grant Bluetooth permissions, and tap **SmartHome360** on the **Setup** or **Devices** screen.
5. VoxRelay automatically sends `status` upon connecting to synchronize the UI.

---

## Voice Recognition Setup & Offline Limitations

- Default language: **English (India)** (`en-IN`), with `en-US` and `en-GB` options in **Settings → Voice**.
- On Android 12 (API 31) and newer, VoxRelay checks `SpeechRecognizer.isOnDeviceRecognitionAvailable()` and prefers `createOnDeviceSpeechRecognizer()`.
- **Offline limitation:** If the device does not have the offline speech pack installed for the selected language, VoxRelay displays an actionable prompt to install it in system Voice Input settings or explicitly opt in to network-based recognition.
- **Manual Bluetooth control** works 100% offline with zero internet dependency.

---

## Troubleshooting

- **Connection refused / occupied:** Close *Serial Bluetooth Terminal* or any other app connected to `SmartHome360`, then retry.
- **Controller did not respond:** Ensure the ESP32 is powered and within Bluetooth range (~10m). Check the **Diagnostics** screen for raw logs and acknowledgement latency.
- **Offline speech model unavailable:** Install the offline language pack in Android **Settings → System → Languages & input → On-device recognition**, or enable **Allow network fallback** in VoxRelay Settings.

---

## Testing & Known Limitations

- See [TESTING_REPORT.md](TESTING_REPORT.md) for automated test results and physical hardware test checklists.
- Physical Bluetooth Classic SPP cannot be emulated in the Android Emulator; end-to-end hardware verification must be performed on a physical Android phone paired with the ESP32.
- The foreground **Auto-Off Timer** only runs while VoxRelay remains open in the foreground and is not intended as a safety-critical cutoff.
