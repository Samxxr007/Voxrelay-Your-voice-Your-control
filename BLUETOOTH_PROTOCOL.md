# VoxRelay Bluetooth Protocol Specification

## Transport

- **Protocol:** Bluetooth Classic SPP (RFCOMM)
- **Service UUID:** `00001101-0000-1000-8000-00805F9B34FB`
- **Preferred Device Names:** `SmartHome360`, `VoxRelay`
- **Encoding:** UTF-8 plain text, newline-delimited (`\n`)

## Outgoing Commands

| Command | Purpose |
|---|---|
| `on` | Command ESP32 GPIO 23 relay ON |
| `off` | Command ESP32 GPIO 23 relay OFF |
| `status` | Request current commanded relay state |
| `buzzer` | Trigger buzzer test on GPIO 22 |
| `beep` | Trigger buzzer test on GPIO 22 |
| `turn on the light` | Alternate ON command |
| `turn off the light` | Alternate OFF command |

## Firmware Responses (Exact Trimmed Match)

| Firmware Response | Interpretation |
|---|---|
| `Welcome to SmartHome360` | Initial greeting banner on RFCOMM connect |
| `Light ON` | Relay GPIO 23 commanded ON |
| `Light OFF` | Relay GPIO 23 commanded OFF |
| `Buzzer Test Completed` | Buzzer GPIO 22 test finished |
| `Invalid Command` | Unrecognized command rejected by firmware |

## Concurrency & Timeout Handling

- Because the existing ESP32 firmware does not include request/correlation IDs, `BluetoothConnectionManager` serializes outgoing writes with a `Mutex` and permits **only one outstanding command awaiting acknowledgement at a time**.
- Each command is assigned a monotonic token and waits up to `5000ms` for its matching acknowledgement.
- If a response arrives after a timeout, it is safely ignored for the expired request (never completing a newer request) and logged in Diagnostics.
- Upon RFCOMM connection, VoxRelay automatically sends `status` to synchronize `ApplianceState`.
