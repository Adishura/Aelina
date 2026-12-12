// Aelina Gauntlet: ESP32 (WROOM-32) as a Bluetooth keyboard with three buttons.
//
//   LAUNCH (GPIO 26) -> F9  : opens Aelina on the panel
//   LISTEN (GPIO 27) -> F10 : opens Aelina and starts listening
//   STOP   (GPIO 25) -> F11 : stops whatever Aelina is doing
//
// Each button goes between its GPIO and GND (internal pull-ups, no resistors needed).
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
  bool wasDown;
  unsigned long lastChange;
};

Button buttons[] = {
  {26, KEY_F9,  false, 0},   // launch
  {27, KEY_F10, false, 0},   // listen
  {25, KEY_F11, false, 0},   // stop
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
      b.lastChange = now;
      b.wasDown = down;
      if (down && connected) {
        kb.write(b.key);
        digitalWrite(LED, LOW);   // short blink to confirm the press
        delay(60);
        digitalWrite(LED, HIGH);
      }
    }
  }
  delay(5);
}
