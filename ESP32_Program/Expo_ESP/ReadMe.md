# ESP32 Expo Firmware — Motors on the Accord Perfboard

This sketch drives the bench motors on the soldered Accord perfboard: a stepper
for the lock and a DC motor for the "engine". It keeps the Accord build's Pi
link (GPIO UART) and HC-SR04 pins; the stepper uses the old relay outputs.

## Flow

1. Someone walks up to the sensor: the ESP32 sends `START_AUTH UNLOCK` and the Pi runs a face scan.
2. Authorized: the stepper unlocks.
3. 5 s later the ESP32 sends one `START_AUTH IGNITION` on its own, even if the person has stepped out of sensor range. The Pi turns the camera back on for a second face scan.
4. Authorized: the DC motor runs for 10 s, then stops on its own.

During those 10 s the ESP32 reports `STATE 1 UNLOCKED ON`, so the phone app's Status page shows **Ignition on**. It shows **Ignition off** again once the motor stops.

## Wiring

| ESP32 | Connection |
|---|---|
| GPIO16 | Pi GPIO14 / TXD (pin 8) — Serial2 RX |
| GPIO17 | Pi GPIO15 / RXD (pin 10) — Serial2 TX |
| GND | Pi GND (pin 6) |
| GPIO26 | ULN2003 IN1 |
| GPIO27 | ULN2003 IN2 |
| GPIO32 | ULN2003 IN3 |
| GPIO33 | ULN2003 IN4 |
| GPIO12 | L298N IN1 (new wire) |
| GPIO21 | HC-SR04 TRIG |
| GPIO34 | HC-SR04 ECHO through the divider (ECHO → 1k → GPIO34, GPIO34 → 2k → GND) |

| L298N | Connection |
|---|---|
| ENA | Tied to the L298N 5V pin (jumper cap, or a wire across the two ENA header pins) = always enabled, full speed. Do not leave it floating |
| IN1 | ESP32 GPIO12 |
| IN2 | GND (the motor only ever spins one way) |
| OUT1 / OUT2 | DC motor |
| +12V / GND | Motor supply; its GND also goes to the ESP32 GND |

With IN2 held at GND, IN1 alone switches the motor: HIGH is on, LOW is off.

GPIO12 is an ESP32 boot strapping pin: if it is HIGH at power-up the ESP32
will not boot. The L298N IN1 input does not pull it up, so this is fine as
wired; just never tie IN1 to 5V while the ESP32 is starting.

If the stepper only buzzes instead of turning, the ULN2003 inputs are in a
different order. Swap the pins in the `AccelStepper` line of the sketch.

## Behaviour

| Event | Result |
|---|---|
| Car locked, person closer than 20 cm for 3 readings | `START_AUTH UNLOCK <id>` |
| Unlock authorized | Stepper unlocks; 5 s later one `START_AUTH IGNITION <id>` |
| Ignition authorized | DC motor on for 10 s (`ENGINE_RUN_MS`) |
| Car unlocked, engine off, person walks up | `START_AUTH IGNITION <id>` |
| Not authorized, or no reply in 30 s | No new scan until the person leaves (30 cm or farther) or 10 s pass |
| `SECURE` or `LOCK` from the Pi | Motor off; stepper locks |
| `STOP` from the Pi | Motor off; any pending scan cancelled |

The lock position is saved in flash (`carlock`) and restored at boot without
moving. On the very first boot nothing is saved yet, so the sketch assumes
unlocked. Lock it once (type `lock` on USB, or press Lock in the app) before
the first walk-up.

### Lock positions (angles measured counter-clockwise from east)

| State | Shaft position |
|---|---|
| Locked | 180° (pointing west) |
| Unlocked | 90° (pointing north): unlock turns 90° clockwise, lock turns back counter-clockwise |

The travel is `LOCK_STEPS = 1024` (a quarter turn). If unlock turns the wrong
way, flip `CLOCKWISE` in the sketch.

To line the shaft up with the physical lock without changing the lock state,
type `jog <steps>` on USB (4096 steps = one turn, 512 = 45°; negative turns the
other way). When the jog finishes, that spot becomes the position for the
current state (Locked or Unlocked).

The serial protocol is the same request-ID protocol as the motor bench firmware
(see [../ReadMe.md](../ReadMe.md#serial-protocol)). Authentication replies are
only accepted from the Pi link.

## Pi setup

Ignition must be enabled. Locking stays disabled, so the Pi never locks on its
own; the phone's Lock button sends `SECURE`, which locks the stepper.

```bash
ESP32_SERIAL_PORT=/dev/ttyAMA0 ESP32_IGNITION_ENABLED=1 ESP32_LOCK_ENABLED=0 \
  .venv/bin/python bass_wireless.py --mode pi
```

In the phone app, set **Settings → Ignition auto-stop** to **10** seconds and
save. The Pi then sends `STOP` after 10 s and clears its own "engine running"
state, ready for the next ignition scan. The ESP32's own 10 s timer is a
backup in case the Pi link drops.

## USB Serial Monitor (bench testing)

115200 baud, Newline. Every line sent to the Pi is also echoed here.

| Command | Action |
|---|---|
| `lock` / `unlock` | Move the stepper |
| `on` / `off` | DC motor on (stops by itself after 10 s) / off |
| `status` | Print `STATE 1 <LOCK> <ON/OFF>` |
| `jog <steps>` | Calibrate: turn the stepper without changing lock state (USB only) |

## Build and flash

Flash over USB, then unplug USB and run with the UART link to the Pi. Use only
one power source at a time.

```bash
arduino-cli compile --profile expo ESP32_Program/Expo_ESP
arduino-cli upload --profile expo -p /dev/ttyUSB0 ESP32_Program/Expo_ESP
```
