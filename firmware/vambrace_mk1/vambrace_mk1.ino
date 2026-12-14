/*
 * Aelina Vambrace Mk I - wrist controller firmware
 * Board: ESP32-C3 SuperMini
 *
 * The Vambrace pairs with the panel as a Bluetooth keyboard named "Aelina Vambrace" and sends one
 * key per button. Aelina's "Vambrace buttons" accessibility service (Settings > Hardware) turns
 * the keys into actions, even when Aelina is closed:
 *
 *   Button 1  F9   open Aelina
 *   Button 2  F10  open Aelina and listen      (hold 0.8 s: F12, conversation mode on/off)
 *   Button 3  F11  stop whatever Aelina is doing
 *
 * The OLED shows the connection, the battery and the last button. The battery level is measured
 * through a 100k/100k divider and also reported to the panel over the standard Bluetooth battery
 * service, so Android shows it in its Bluetooth settings. Without the divider it shows "--".
 *
 * After 5 minutes without a press the Vambrace sleeps (OLED off, Bluetooth off). Any button
 * wakes it; the key of the button that woke it is sent as soon as the panel reconnects.
 *
 * Libraries (Arduino IDE > Library Manager):
 *   NimBLE-Arduino 2.x  (h2zero)
 *   U8g2               (olikraus)
 * Board package: esp32 by Espressif, 3.x. Board: "ESP32C3 Dev Module", USB CDC On Boot: Enabled.
 */

#include <Arduino.h>
#include <Wire.h>
#include <U8g2lib.h>
#include <NimBLEDevice.h>
#include <NimBLEHIDDevice.h>
#include "esp_sleep.h"
#include "driver/gpio.h"

// ----------------------------------------------------------------- pins (see README.md)
// Buttons must be on GPIO 0-5: only those can wake the ESP32-C3 from deep sleep.
const uint8_t PIN_B1 = 0;   // open Aelina
const uint8_t PIN_B2 = 1;   // listen / hold: conversation
const uint8_t PIN_B3 = 3;   // stop
const uint8_t PIN_BAT = 4;  // battery divider midpoint (ADC)
const uint8_t PIN_SDA = 8;
const uint8_t PIN_SCL = 9;

// ----------------------------------------------------------------- settings
const char *NAME = "Aelina Vambrace";
const uint32_t SLEEP_AFTER_MS = 5UL * 60UL * 1000UL;
const uint32_t HOLD_MS = 800;        // button 2 held this long sends F12
const uint32_t DEBOUNCE_MS = 25;
const uint32_t WAKE_KEY_WINDOW_MS = 15000;  // how long a wake press waits for the panel

// HID usage IDs for the keys Aelina listens for.
const uint8_t KEY_F9 = 0x42, KEY_F10 = 0x43, KEY_F11 = 0x44, KEY_F12 = 0x45;

// A standard boot keyboard report map (report ID 1): modifiers, reserved byte, six keys.
static const uint8_t REPORT_MAP[] = {
  0x05, 0x01, 0x09, 0x06, 0xA1, 0x01, 0x85, 0x01,
  0x05, 0x07, 0x19, 0xE0, 0x29, 0xE7, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95, 0x08, 0x81, 0x02,
  0x95, 0x01, 0x75, 0x08, 0x81, 0x01,
  0x95, 0x06, 0x75, 0x08, 0x15, 0x00, 0x25, 0x65, 0x05, 0x07, 0x19, 0x00, 0x29, 0x65, 0x81, 0x00,
  0xC0
};

U8G2_SSD1306_128X64_NONAME_F_HW_I2C oled(U8G2_R0, U8X8_PIN_NONE);
NimBLEHIDDevice *hid = nullptr;
NimBLECharacteristic *input = nullptr;
volatile bool connected = false;

uint32_t lastActivity = 0;
const char *lastLabel = "READY";
uint32_t lastLabelAt = 0;
uint8_t pendingKey = 0;        // key from the button that woke the Vambrace
uint32_t pendingSince = 0;
int batteryPct = -1;           // -1: no divider wired
int batteryMv = 0;

class ServerEvents : public NimBLEServerCallbacks {
  void onConnect(NimBLEServer *, NimBLEConnInfo &) override { connected = true; }
  void onDisconnect(NimBLEServer *, NimBLEConnInfo &, int) override {
    connected = false;
    NimBLEDevice::startAdvertising();
  }
};

// ----------------------------------------------------------------- battery

// Li-Po open-circuit voltage to charge, roughly. Good enough for a status display.
int percentFor(int mv) {
  static const int table[][2] = {{4200, 100}, {4100, 90}, {4000, 80}, {3900, 65}, {3800, 50},
                                 {3700, 30}, {3600, 15}, {3500, 5}, {3300, 0}};
  if (mv >= table[0][0]) return 100;
  for (int i = 1; i < 9; i++) {
    if (mv >= table[i][0]) {
      int v0 = table[i][0], v1 = table[i - 1][0], p0 = table[i][1], p1 = table[i - 1][1];
      return p0 + (mv - v0) * (p1 - p0) / (v1 - v0);
    }
  }
  return 0;
}

void readBattery() {
  uint32_t sum = 0;
  for (int i = 0; i < 8; i++) sum += analogReadMilliVolts(PIN_BAT);
  int mv = (int)(sum / 8) * 2;  // the divider halves the battery voltage
  if (mv < 2500) { batteryPct = -1; batteryMv = 0; return; }  // nothing wired
  batteryMv = mv;
  batteryPct = percentFor(mv);
  if (hid) hid->setBatteryLevel((uint8_t)batteryPct, connected);
}

// ----------------------------------------------------------------- keys

void sendKey(uint8_t key, const char *label) {
  lastActivity = millis();
  lastLabel = label;
  lastLabelAt = millis();
  if (!connected || !input) return;
  uint8_t down[8] = {0, 0, key, 0, 0, 0, 0, 0};
  uint8_t up[8] = {0};
  input->setValue(down, sizeof(down));
  input->notify();
  delay(12);
  input->setValue(up, sizeof(up));
  input->notify();
}

struct Button {
  uint8_t pin;
  bool down = false;
  bool held = false;
  uint32_t changedAt = 0;
  uint32_t pressedAt = 0;
};
Button b1{PIN_B1}, b2{PIN_B2}, b3{PIN_B3};

// Returns true once per debounced change, with the new state in b.down.
bool changed(Button &b) {
  bool now = digitalRead(b.pin) == LOW;
  if (now == b.down || millis() - b.changedAt < DEBOUNCE_MS) return false;
  b.down = now;
  b.changedAt = millis();
  return true;
}

void pollButtons() {
  if (changed(b1) && b1.down) sendKey(KEY_F9, "OPEN");
  if (changed(b3) && b3.down) sendKey(KEY_F11, "STOP");
  // Button 2: a short press listens on release; a hold sends conversation once.
  if (changed(b2)) {
    if (b2.down) { b2.pressedAt = millis(); b2.held = false; lastActivity = millis(); }
    else if (!b2.held) sendKey(KEY_F10, "LISTEN");
  }
  if (b2.down && !b2.held && millis() - b2.pressedAt >= HOLD_MS) {
    b2.held = true;
    sendKey(KEY_F12, "CONVERSE");
  }
}

// ----------------------------------------------------------------- display

void draw() {
  oled.clearBuffer();
  oled.setFont(u8g2_font_6x12_tr);
  oled.drawStr(0, 10, "AELINA  VAMBRACE");
  oled.drawHLine(0, 14, 128);

  oled.setFont(u8g2_font_7x14B_tr);
  bool blink = (millis() / 500) % 2;
  oled.drawStr(0, 32, connected ? "LINKED" : (blink ? "SEARCHING" : ""));

  oled.setFont(u8g2_font_6x12_tr);
  char bat[24];
  if (batteryPct < 0) snprintf(bat, sizeof(bat), "BAT --");
  else snprintf(bat, sizeof(bat), "BAT %d%%  %d.%02dV", batteryPct, batteryMv / 1000, (batteryMv % 1000) / 10);
  oled.drawStr(0, 48, bat);

  // The last button shows for 3 seconds.
  if (millis() - lastLabelAt < 3000) {
    char last[24];
    snprintf(last, sizeof(last), "> %s%s", lastLabel, connected ? "" : " (offline)");
    oled.drawStr(0, 62, last);
  }
  oled.sendBuffer();
}

// ----------------------------------------------------------------- sleep

void goToSleep() {
  oled.setPowerSave(1);
  NimBLEDevice::deinit(true);
  // Internal pull-ups keep the buttons high while asleep; a press pulls a pin low and wakes it.
  const uint64_t mask = (1ULL << PIN_B1) | (1ULL << PIN_B2) | (1ULL << PIN_B3);
  for (uint8_t p : {PIN_B1, PIN_B2, PIN_B3}) {
    gpio_pullup_en((gpio_num_t)p);
    gpio_pulldown_dis((gpio_num_t)p);
  }
  // Wait until every button is released, so the same press doesn't wake it at once.
  while (digitalRead(PIN_B1) == LOW || digitalRead(PIN_B2) == LOW || digitalRead(PIN_B3) == LOW) delay(10);
  esp_deep_sleep_enable_gpio_wakeup(mask, ESP_GPIO_WAKEUP_GPIO_LOW);
  esp_deep_sleep_start();
}

// ----------------------------------------------------------------- setup and loop

void setupBluetooth() {
  NimBLEDevice::init(NAME);
  // Bond with the panel (Just Works pairing), so it reconnects by itself after sleep.
  NimBLEDevice::setSecurityAuth(true, false, true);
  NimBLEServer *server = NimBLEDevice::createServer();
  server->setCallbacks(new ServerEvents());

  hid = new NimBLEHIDDevice(server);
  input = hid->getInputReport(1);
  hid->setManufacturer("Adishura");
  hid->setPnp(0x02, 0x303A, 0x4001, 0x0100);  // USB-IF vendor source, Espressif vendor ID
  hid->setHidInfo(0x00, 0x02);                 // no country code, normally connectable
  hid->setReportMap((uint8_t *)REPORT_MAP, sizeof(REPORT_MAP));
  hid->startServices();

  NimBLEAdvertising *adv = NimBLEDevice::getAdvertising();
  adv->setAppearance(0x03C1);  // keyboard
  adv->setName(NAME);
  adv->addServiceUUID(hid->getHidService()->getUUID());
  adv->start();
}

void setup() {
  for (uint8_t p : {PIN_B1, PIN_B2, PIN_B3}) pinMode(p, INPUT_PULLUP);
  analogReadResolution(12);
  analogSetPinAttenuation(PIN_BAT, ADC_11db);

  // Woken by a button: remember its key to send once the panel is back.
  if (esp_sleep_get_wakeup_cause() == ESP_SLEEP_WAKEUP_GPIO) {
    uint64_t woke = esp_sleep_get_gpio_wakeup_status();
    if (woke & (1ULL << PIN_B1)) pendingKey = KEY_F9;
    else if (woke & (1ULL << PIN_B2)) pendingKey = KEY_F10;
    else if (woke & (1ULL << PIN_B3)) pendingKey = KEY_F11;
    pendingSince = millis();
    // The waking press is still down: don't count it again.
    b1.down = digitalRead(PIN_B1) == LOW;
    b2.down = digitalRead(PIN_B2) == LOW;
    b2.held = true;
    b3.down = digitalRead(PIN_B3) == LOW;
  }

  Wire.begin(PIN_SDA, PIN_SCL);
  oled.begin();
  oled.setContrast(160);
  setupBluetooth();
  readBattery();
  lastActivity = millis();
}

void loop() {
  static uint32_t lastDraw = 0, lastBattery = 0;

  pollButtons();

  if (pendingKey && connected) {
    delay(400);  // give the panel a moment to finish reconnecting
    uint8_t k = pendingKey;
    pendingKey = 0;
    sendKey(k, k == KEY_F9 ? "OPEN" : k == KEY_F10 ? "LISTEN" : "STOP");
  } else if (pendingKey && millis() - pendingSince > WAKE_KEY_WINDOW_MS) {
    pendingKey = 0;  // the panel never came back; drop the press rather than send it late
  }

  if (millis() - lastBattery > 30000) { readBattery(); lastBattery = millis(); }
  if (millis() - lastDraw > 100) { draw(); lastDraw = millis(); }
  if (millis() - lastActivity > SLEEP_AFTER_MS) goToSleep();
  delay(5);
}
