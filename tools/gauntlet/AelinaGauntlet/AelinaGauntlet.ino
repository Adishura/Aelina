// Aelina Gauntlet: ESP32 (WROOM-32) as a Bluetooth keyboard with three buttons.
//
//   LAUNCH (GPIO 26) -> F9  : opens Aelina on the panel (palm, hold 0.5 s)
//   LISTEN (GPIO 27) -> F10 : opens Aelina and starts listening (forearm deck)
//   STOP   (GPIO 25) -> F11 : stops whatever Aelina is doing (centre of palm)
//
// Each button goes between its GPIO and GND (internal pull-ups, no resistors needed).
// Launch must be held for half a second, so a brush of the palm does not open Aelina.
// Power comes through a push-on, push-off switch between the TP4056 and the regulator.
// The on-board LED (GPIO 2) is on while connected to the panel and blinks on each press.
//
// Library: "ESP32 BLE Keyboard" by T-vK (Arduino Library Manager or GitHub).
// Board package: esp32 by Espressif, version 2.0.17 (the library does not build on 3.x yet).
// On the panel: pair "Aelina Gauntlet" in Bluetooth settings, then switch on
// Settings -> Accessibility -> Aelina Gauntlet so the keys work even when Aelina is closed.

#include <BleKeyboard.h>

BleKeyboard kb("Aelina Gauntlet", "Adishura", 100);

struct Button {
  uint8_t pin;
  uint8_t key;
  unsigned long holdMs;      // how long the button must be held before the key is sent
  bool wasDown;
  bool sent;
  unsigned long lastChange;
};

Button buttons[] = {
  {26, KEY_F9,  500, false, false, 0},   // launch: hold 0.5 s
  {27, KEY_F10, 0,   false, false, 0},   // listen
  {25, KEY_F11, 0,   false, false, 0},   // stop
};

const uint8_t LED = 2;
const unsigned long DEBOUNCE_MS = 40;

void setup() {
  for (auto &b : buttons) pinMode(b.pin, INPUT_PULLUP);
  pinMode(LED, OUTPUT);
  kb.begin();
}

void loop() {
  bool connected = kb.isConnected();
  digitalWrite(LED, connected ? HIGH : LOW);

  unsigned long now = millis();
  for (auto &b : buttons) {
    bool down = digitalRead(b.pin) == LOW;
    if (down != b.wasDown && now - b.lastChange > DEBOUNCE_MS) {
      b.lastChange = now;   // pressed or released: for a press, this is when the hold starts
      b.wasDown = down;
      b.sent = false;
    }
    if (b.wasDown && !b.sent && connected && now - b.lastChange >= b.holdMs) {
      b.sent = true;        // one key per press, however long it is held
      kb.write(b.key);
      digitalWrite(LED, LOW);   // short blink to confirm the press
      delay(60);
      digitalWrite(LED, HIGH);
    }
  }
  delay(5);
}
