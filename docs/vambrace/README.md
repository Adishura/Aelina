<h1 align="center">Vambrace Mk I</h1>

<p align="center"><i>Wrist remote and mic for Aelina</i></p>

<p align="center">
  <a href="#layout">Layout</a> ·
  <a href="#parts">Parts</a> ·
  <a href="#wiring">Wiring</a> ·
  <a href="#screen">Screen</a> ·
  <a href="#image-prompt">Image prompt</a> ·
  <a href="../../README.md">Aelina</a>
</p>

---

## Layout

<p align="center"><img src="layout.svg" alt="Vambrace Mk I layout: top view of the wrist pod and side view of its layers" width="70%"></p>

A small pod, about 45 × 45 × 15 mm, on a velcro strap. A 0.96" OLED on top shows whether Aelina is online; three buttons below it work like Stacy's LISTEN, CONVERSE and STOP. An INMP441 mic behind a small hole at the top edge streams the teacher's voice to the panel over Wi-Fi, the same way [Stacy](https://github.com/Leonidas-Adi/Aelina/tree/stacy) does. Inside, from the top: OLED, ESP32-C3 SuperMini with the mic, TP4056 charger and power switch, and a flat Li-Po.

Design only: no firmware yet. Aelina RC XXIV or later already accepts the same audio and buttons over Wi-Fi (Protocols → SETTINGS → Microphone → Phone).

## Parts

| Part | Role | Approx. cost |
|:--|:--|:--|
| ESP32-C3 SuperMini (soldered headers) | Wi-Fi link to the panel; reads the buttons and mic | ₹250 |
| INMP441 I²S microphone | Voice, close to the collar side of the wrist | ₹200 |
| 0.96" OLED, SSD1306, 4-pin I²C | Status: online, listening, offline | ₹150–200 (estimate) |
| 3 tactile push buttons | Listen, Talk (conversation mode), Stop | ₹20 |
| Li-Po 3.7 V, about 400 mAh, flat | Roughly 3–4 hours of use (estimate) | ₹150–250 (estimate) |
| TP4056 module with battery protection, USB-C | Charging | ₹20 |
| Slide switch | Power on or off | ₹10 |
| Velcro strap, 3D-printed pod, wires | Enclosure | ₹50–100 |
| **Total** | | **about ₹850–900** |

## Wiring

| Part | ESP32-C3 SuperMini |
|:--|:--|
| OLED | SDA → GPIO 0 · SCL → GPIO 1 · VCC → 3V3 · GND → GND |
| INMP441 | SCK → GPIO 4 · WS → GPIO 5 · SD → GPIO 6 · L/R → GND · VDD → 3V3 · GND → GND |
| Listen button | GPIO 3 → button → GND |
| Talk button | GPIO 7 → button → GND |
| Stop button | GPIO 10 → button → GND |
| Power | Li-Po → TP4056 (B+ / B−) → OUT+ → switch → 5V pin · OUT− → GND |

- Leave GPIO 2, 8, 9, 20 and 21 free: the board uses them for start-up and USB.
- Power the OLED and mic from 3V3 only, never 5 V.
- Buttons use the C3's internal pull-ups, so no resistors are needed.
- Switch the band off before plugging USB into the C3 to flash it.
- Some SuperMini boards have weak Wi-Fi; a slightly lower transmit power usually fixes it.

## Screen

| Shows | When |
|:--|:--|
| VAMBRACE · ONLINE | The panel's announcement is heard on the Wi-Fi |
| LISTENING | Aelina is listening; the mic is streaming |
| OFFLINE | The panel has not been heard for a few seconds |

## Image prompt

For a realistic picture of the parts, paste this into an image generator:

> Photorealistic flat-lay product photo of the parts for "Vambrace Mk I", a DIY wrist controller, on a dark wooden desk: an ESP32-C3 SuperMini board, a 0.96 inch OLED display showing "VAMBRACE · ONLINE" in white, an INMP441 microphone module, three small tactile push buttons, a 400 mAh Li-Po battery, a TP4056 USB-C charger board, a tiny slide switch, and a black velcro wrist strap. Soft studio lighting, sharp focus, shallow depth of field, top-down view, realistic textures and solder joints, 4K.

<p align="center"><sub><a href="../../README.md">Aelina</a> · <a href="https://github.com/Leonidas-Adi/Aelina/tree/stacy">Stacy</a></sub></p>
