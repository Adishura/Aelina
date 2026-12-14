# Vambrace Mk I

[Parts](#parts) · [Wiring](#wiring) · [Buttons](#buttons) · [Flashing](#flashing) · [Pairing](#pairing) · [Notes](#notes)

Firmware for the Aelina Vambrace Mk I, a wrist controller built on an ESP32-C3 SuperMini. It pairs with the panel as a Bluetooth keyboard named **Aelina Vambrace** and sends one key per button. Aelina's Vambrace buttons service turns the keys into actions, even when Aelina is closed. The OLED shows the link, the battery and the last button.

Status: written for the parts below; not yet tested on real hardware.

## Parts

| Part | Notes |
|---|---|
| ESP32-C3 SuperMini | Bluetooth 5 (LE) |
| 0.96" OLED, SSD1306, I2C | 4 pins: GND, VCC, SCL, SDA |
| 3 tactile push buttons | Wired to ground; internal pull-ups, no resistors |
| 400 mAh Li-Po, 3.7 V | With a JST lead |
| TP4056 USB-C charger | The version with protection (DW01, 6 pins: B+, B-, OUT+, OUT-) |
| Slide switch | Power on and off |
| 2 x 100k resistors | Battery level divider (optional) |

## Wiring

| From | To |
|---|---|
| Li-Po + | TP4056 B+ |
| Li-Po - | TP4056 B- |
| TP4056 OUT+ | Slide switch, then SuperMini **5V** |
| TP4056 OUT- | SuperMini **GND** |
| OLED VCC | SuperMini **3V3** |
| OLED GND | SuperMini **GND** |
| OLED SDA | **GPIO 8** |
| OLED SCL | **GPIO 9** |
| Button 1 (Open) | **GPIO 0** and GND |
| Button 2 (Listen) | **GPIO 1** and GND |
| Button 3 (Stop) | **GPIO 3** and GND |
| Switch output (battery side) | 100k to **GPIO 4**, then 100k from GPIO 4 to GND |

The buttons must stay on GPIO 0 to 5: only those pins can wake the ESP32-C3 from sleep. Taking the battery reading after the switch means the divider draws nothing when the Vambrace is off. Without the divider the screen shows `BAT --`; everything else works.

## Buttons

| Button | Key | Aelina does |
|---|---|---|
| 1 | F9 | Opens Aelina |
| 2, tap | F10 | Opens Aelina and listens |
| 2, hold 0.8 s | F12 | Conversation mode on or off |
| 3 | F11 | Stops whatever Aelina is doing |

After 5 minutes without a press the Vambrace sleeps. Any button wakes it, and that button's key is sent as soon as the panel reconnects (within 15 seconds).

## Flashing

1. Install the Arduino IDE.
2. File > Preferences > Additional boards manager URLs: `https://raw.githubusercontent.com/espressif/arduino-esp32/gh-pages/package_esp32_index.json`
3. Tools > Board > Boards Manager: install **esp32** by Espressif (3.x).
4. Tools > Manage Libraries: install **NimBLE-Arduino** (2.x) and **U8g2**.
5. Open `vambrace_mk1.ino`.
6. Tools > Board: **ESP32C3 Dev Module**. Tools > USB CDC On Boot: **Enabled**.
7. Switch the Vambrace off, plug the SuperMini into the computer by USB-C, choose its port, and press Upload.
8. If the upload does not start: hold BOOT, tap RESET, release BOOT, and upload again.

## Pairing

1. Switch the Vambrace on. The screen shows `SEARCHING`.
2. On the panel: Settings > Bluetooth > pair **Aelina Vambrace**.
3. In Aelina: Protocols > SETTINGS > Hardware > Vambrace buttons: switch the service on.
4. The screen shows `LINKED`. Press button 1: Aelina opens.

## Notes

| Topic | Detail |
|---|---|
| Battery reading | Estimated from the measured voltage; it is shown on the OLED and in the panel's Bluetooth settings |
| Charging | Through the TP4056 USB-C port, with the switch on or off |
| Flashing | Always switch the Vambrace off before plugging USB into the SuperMini |
| Mic | The INMP441 wrist mic is a later stage; it will stream over Wi-Fi like Stacy |
