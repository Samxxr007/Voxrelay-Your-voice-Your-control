# VoxRelay Testing Report

## 1. Automated Unit Tests (`./gradlew.bat testDebugUnitTest`)

**Status:** PASSED (15/15 tests, 0 failures, 0 skipped)

| Suite | Tests | Passed | Failed | Scope |
|---|---|---|---|---|
| `VoiceCommandParserTest` | 7 | 7 | 0 | Text normalization, ON/OFF/STATUS/BUZZER phrase mapping, negation rejection, ambiguous command rejection |
| `BluetoothProtocolTest` | 4 | 4 | 0 | UTF-8 `\n` encoding, exact trimmed response parsing, command-to-ack validation, preferred device name matching |
| `BluetoothConnectionManagerTest` | 4 | 4 | 0 | Initial state, disconnected command handling, unsupported command rejection, permission denial handling |

## 2. Static Analysis & Build (`./gradlew.bat lintDebug assembleDebug`)

**Status:** PASSED
- `lintDebug`: Completed with 0 errors.
- `assembleDebug`: Generated `app/build/outputs/apk/debug/app-debug.apk` (18,812,108 bytes).

## 3. Emulator Verification (`Resizable_Experimental` AVD, Android 17)

**Status:** PARTIAL
- **Completed:**
  - Installed `app-debug.apk` via `adb install -r`.
  - Verified native SplashScreen (`ic_splash_logo` stylized V + waveform on `#111714`).
  - Verified Setup screen (`Connect your controller.`) and Home dashboard (`Home.`, `Main light`, `Tap to speak`, `Quick Actions`, `Recent Activity`, bottom navigation).
  - Caught and fixed a `NavHost` recomposition issue on first-launch completion.
- **Failed / Framework Limitation:**
  - `connectedDebugAndroidTest` (`VoxRelayComponentsUiTest`, 4 Compose UI tests) failed on the `Resizable_Experimental` Android 17 preview AVD with `NoSuchMethodException: android.hardware.input.InputManager.getInstance []` inside Espresso 3.6.1's `Espresso.onIdle()`. This is an Espresso-on-Android-17-preview incompatibility rather than an application defect.

## 4. Physical Device & Hardware Tests (Requires User Participation)

Because the Android Emulator cannot emulate Bluetooth Classic SPP or physical ESP32 hardware, the following tests are **not yet performed** and must be verified on a physical Android phone paired with `SmartHome360`:

- [ ] Pair physical Android phone with `SmartHome360` and connect via VoxRelay.
- [ ] Verify automatic `status` synchronization immediately after connection.
- [ ] Verify `on` command (`on\n`) returns `Light ON` and updates UI from pending to `ON`.
- [ ] Verify `off` command (`off\n`) returns `Light OFF` and updates UI from pending to `OFF`.
- [ ] Verify `buzzer` command (`buzzer\n`) returns `Buzzer Test Completed` and triggers physical buzzer on GPIO 22.
- [ ] Independently observe physical light bulb switching on Relay 01 (GPIO 23).
- [ ] Test unexpected Bluetooth disconnection (power off ESP32) and verify stale state + reconnection behavior.
- [ ] Test `en-IN` on-device voice recognition with microphone permission granted and denied.
- [ ] Test manual Bluetooth control with Wi-Fi / mobile data disabled (offline).
- [ ] Test screen rotation, dark/light theme switching, and activity persistence across app restarts.
