<p align="center">
  <img src="assets/banner.png" alt="Aelina" width="100%">
</p>

<h1 align="center">Aelina</h1>

<p align="center"><b>Adaptive Entity for Learning, Intelligence and Neural Assistance</b><br><i>An offline voice assistant for the classroom smart panel</i></p>

<p align="center"><b><a href="https://github.com/Leonidas-Adi/Aelina/releases/latest">Download the latest release</a></b></p>

<p align="center">
  <a href="#about">About</a> ·
  <a href="#how-it-works">How it works</a> ·
  <a href="#screenshots">Screenshots</a> ·
  <a href="#features">Features</a> ·
  <a href="#controls">Controls</a> ·
  <a href="#knowledge-core-setup">Knowledge core</a> ·
  <a href="#evie">Evie</a> ·
  <a href="#gauntlet-mk-ii">Gauntlet</a> ·
  <a href="#technology">Technology</a> ·
  <a href="#credits">Credits</a> ·
  <a href="#releases">Releases</a> ·
  <a href="#license">License</a>
</p>

<p align="center"><i>Project dedicated to Lord Vishnu</i></p>

---

## About

Aelina is an offline voice assistant for the classroom smart panel. Say a phrase and she opens a teaching simulation, answers in her own voice, or both. Ask a question and a small AI model on the panel answers in a few spoken sentences. No internet, no account, no cloud.

## How it works

Aelina has three parts. Only Aelina is needed; Evie and Veronica are optional remotes, used **one at a time**.

| | Aelina | Evie | Veronica |
|:--|:--|:--|:--|
| What it is | App on the smart panel | App on your phone | Gauntlet on your wrist |
| Its job | The brain: hears, opens, answers, speaks | Wireless mic and remote | Wireless mic and buttons |
| Connects by | — | Panel hotspot (Wi-Fi) | Panel hotspot (Wi-Fi) |
| Needed | Yes | Optional | Optional |

<p align="center"><img src="assets/how_it_works.webp" alt="How the signal travels from Veronica or Evie to Aelina" width="100%"><br><sub><b>How the signal travels</b> · from your voice to the panel</sub></p>

1. Turn on the **panel's hotspot**.
2. Switch on **Evie or Veronica**. It joins and finds Aelina by itself.
3. Aelina says **"Evie connected, sir"** (or Veronica) and listens through it.
4. Speak: the simulation opens and Aelina replies. If the remote leaves, she goes back to the panel's own mic.

**One at a time:** the first remote keeps control. If the other tries to join, Aelina says "Evie is already connected, sir" and Evie shows **BUSY**, so two mics never talk over each other.

## Screenshots

<p align="center"><img src="assets/concept/aelina.webp" alt="Aelina on the smart panel" width="100%"><br><sub><b>AELINA MRC-I</b> · on the smart panel (concept art)</sub></p>

<p align="center"><img src="assets/concept/evie.webp" alt="Evie on a phone" width="40%"><br><sub><b>EVIE MRC-I</b> · on the phone (concept art)</sub></p>

<table>
  <tr>
    <td width="50%"><img src="assets/screenshots/panel/core.webp" alt="Aelina on the smart panel"><br><sub><b>1 · Aelina</b> · standing by: tap to listen, hold to converse</sub></td>
    <td width="50%"><img src="assets/screenshots/panel/listening.webp" alt="Aelina listening"><br><sub><b>2 · Aelina listening</b> · turns ice blue</sub></td>
  </tr>
</table>

<table>
  <tr>
    <td width="50%"><img src="assets/screenshots/evie/linked.webp" alt="Evie linked to the panel"><br><sub><b>3 · Evie</b> · linked to the panel</sub></td>
    <td width="50%"><img src="assets/screenshots/evie/listening.webp" alt="Evie while Aelina listens"><br><sub><b>4 · Evie listening</b> · turns white, sending your voice</sub></td>
  </tr>
</table>

## Features

| Feature | What it does | How to use |
|:--|:--|:--|
| Core | Greets you by the time of day, then listens | Tap the core, or press Space, Enter or a headset button |
| Protocols | Up to 50 phrases: each replies, opens a link, or both | Protocols → + NEW |
| Protocols from GitHub | Add a code name and link to [`protocols.json`](https://github.com/Leonidas-Adi/Aelina/blob/protocols/protocols.json) from your phone; Aelina picks it up within 10 minutes and keeps it offline | Edit on GitHub, or say "update protocols". [Format](docs/cloud/README.md) |
| Conversation mode | The mic stays on for follow-up questions and protocols | Hold the core; say "goodbye" to end |
| Ask | Answers any question offline, on screen and aloud | Ask → type, or say "Question" |
| Knowledge core | The offline AI model behind Ask: FAST (quick) or SMART (better, with deep think) | Ask → Model settings ([setup](#knowledge-core-setup)) |
| Speak | Reads aloud anything you type | Speak → type → SPEAK |
| Teach my voice | Learns how you say a phrase, so made-up names are understood | In a protocol → Teach my voice |
| Noise gate | Ignores classroom chatter quieter than your voice | Protocols → SETTINGS → Noise gate |
| Remote mic | Listens through Evie or Veronica when one connects, and back to the panel when it leaves | Microphone: Auto (default) |
| Delete | Removes one protocol, or all of them; each can be deleted for good or kept as a note Aelina still uses to answer. GitHub protocols are deleted on GitHub | Tap a protocol → Delete, or Protocols → SETTINGS → Clear all protocols |
| Backup | Saves protocols, notes and settings to one file, for a reinstall or a colleague | Protocols → SETTINGS → Data |
| Light and dark mode | Paper-like light, or gold-on-black | Hold the moon (or sun) |
| Address | Aelina calls you sir, ma'am or any name | Protocols → SETTINGS → Aelina calls me |

## Controls

| Control | Function |
|:--|:--|
| Tap the core | Aelina says "Yes, sir?" and listens |
| Hold the core | Conversation mode on or off |
| "Goodbye" · "Stop" | Ends conversation mode (also after 3 minutes of silence) |
| Space · Enter · F1 · headset button | Same as tapping the core |
| F9 · F10 · F11 · F12 (gauntlet) | Open Aelina · listen · stop everything · conversation mode |
| "Aelina, …" | Optional: say the name before a protocol |
| "Question" | Aelina says "Go ahead" and listens for any question |
| Evie: tap · hold · STOP | Same as tapping · holding the core · stop |
| RUN | Runs a protocol without speaking it |
| Hold the moon · sun | Light · dark mode |
| Hold the power button | Stops everything and closes Aelina |
| Back | Returns to the Core screen |

## Knowledge core setup

Optional: protocols and simulations work without it. The AI model is too large for the APK, so you add it once from a file.

| Slot | Model | Use |
|:--|:--|:--|
| SMART | [`gemma-4-E2B-it.litertlm`](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm) (2.5 GB) | Better answers and deep think; the default |
| FAST | A small `.litertlm` model from [litert-community](https://huggingface.co/litert-community), such as Gemma 3 1B | Quicker, simpler answers |

1. Download the model and copy it to the panel.
2. Aelina → Ask → Model settings → **LOAD** next to the slot, and pick the file (about 20 seconds). You can then delete the downloaded copy.

It needs a 64-bit ARM device with about 2 GB of free memory per model, and uses the GPU where it can. A small model can be confidently wrong: treat answers as quick explanations, not a reference.

## Evie

**E.V.I.E. · External Voice Input Endpoint.** Aelina's phone app: your phone becomes her wireless mic and remote. Same design as Aelina in purple, same voice, fully offline.

| Step | What to do |
|:--|:--|
| 1 | Install `Evie.apk` from the release on your phone, open it and allow the microphone |
| 2 | Connect the phone to the panel's hotspot (or the same Wi-Fi). Evie shows LINKED and Aelina says "Evie connected" |
| 3 | Tap the core to listen, hold it to converse, STOP to end. The core turns white while Aelina listens |

| Evie says | When |
|:--|:--|
| "Good morning, sir. Power level is 82 percent. Initiating and establishing connection, sir." | On start |
| "Connection established, sir. Aelina is online." | The panel is found |
| "Connection lost, sir." | The panel is gone for 5 seconds |
| "Aelina is connected to Veronica, sir. I'll wait until Veronica disconnects." | Another remote is in use (Evie shows BUSY) |
| "Power at 20 percent, sir." | Low battery (and again at 10 percent) |

Evie works with the screen off, never speaks while Aelina listens, and has a Quiet mode for exams (sliders button).

## Gauntlet Mk II

<p align="center">
  <img src="assets/concept/veronica_mrc1.webp" alt="VERONICA MRC-I gauntlet worn on the forearm" width="100%"><br>
  <sub><b>VERONICA MRC-I</b> · Conceptual render · hypothetical concept generated image for hands-on Aelina experience</sub>
</p>

**Veronica** is the gauntlet: Aelina's controls on your wrist.

- **Today (Mk II):** three buttons, connected by Bluetooth like a wireless keyboard. Open Aelina, make her listen or stop her with one press. Your voice still goes through the panel's mic or Evie.
- **Next (shown above):** a built-in mic on the panel's hotspot, just like Evie. Aelina is already ready for it; the firmware follows once the parts are in.

<p align="center"><a href="assets/gauntlet_wiring.png"><img src="assets/gauntlet_wiring.png" alt="Gauntlet wiring sketch" width="70%"></a><br><sub><b>Wiring sketch (Mk II)</b> · tap to open full size · print copy in <a href="docs/gauntlet">docs/gauntlet</a></sub></p>

| Button | Where | GPIO (to GND) | Key | Action |
|:--|:--|:--|:--|:--|
| Launch | Palm, below the index finger base | 26 | F9 | Opens Aelina from any app (hold 0.5 s) |
| Listen | Forearm deck, glowing ring | 27 | F10 · F12 | Press: opens Aelina and listens. Hold 1 s: conversation mode on or off |
| Stop | Centre of the palm, recessed | 25 | F11 | Stops speech, listening or an answer at once |
| Power | Forearm deck | — | — | Push on, push off; cuts the battery to the regulator |

**Setup, once**

1. **Load the code:** open [`AelinaGauntlet.ino`](tools/gauntlet/AelinaGauntlet/AelinaGauntlet.ino) in the Arduino IDE and upload it to the ESP32 (library "ESP32 BLE Keyboard" by T-vK, board package esp32 2.0.17).
2. **Pair it:** in the panel's Bluetooth settings, pair "Aelina Gauntlet".
3. **Turn it on in Aelina:** Protocols → SETTINGS → Gauntlet → **Aelina Gauntlet**. The buttons now work even when Aelina is closed.

<details>
<summary><b>Parts and wiring notes</b></summary>

| Part | Role |
|:--|:--|
| ESP32 dev board (WROOM-32, 38 pin) | Bluetooth keyboard; reads the three buttons |
| 3 buttons + 1 push-on, push-off switch | Launch and Stop on the palm, Listen and Power on the deck |
| 0.96" OLED, SSD1306 (I²C: SDA GPIO 21, SCL GPIO 22) | Status display (wired; status firmware not written yet) |
| Li-Po 3.7 V, 1000 mAh | Power for a teaching day |
| TP4056 module with battery protection | USB-C charging |
| 3.3 V low-dropout regulator, 500 mA or more (AP2112K-3.3 or ME6211) | Powers the ESP32 from the Li-Po |
| Clip-on wireless mic with USB receiver | Carries the voice to the panel; separate from the ESP32 |

- Never wire the Li-Po straight to the ESP32: a full cell is 4.2 V and the ESP32 is rated to 3.6 V. Battery → TP4056 → switch → regulator → 3V3.
- Switch the gauntlet off before plugging USB into the ESP32 to flash it.
- Buttons use the ESP32's internal pull-ups, so no resistors are needed.
- The link is one-way (gauntlet to panel). Lighting the gauntlet while Aelina listens would need a return link; not built yet.

</details>

## Technology

Kotlin · Jetpack Compose · Material 3 · Vosk (commands) · sherpa-onnx with Kroko streaming English (questions) and the Piper voice "Jenny (Dioco)" (speaking) · LiteRT-LM with Gemma 4 E2B (knowledge) · R8 · GitHub Actions

<details>
<summary><b>Project files</b></summary>

| File | Contents |
|:--|:--|
| `Assistant.kt` | Listening, greetings, running protocols, Speak and Ask logic |
| `Brain.kt` | Knowledge core: installs, loads and asks the offline language model |
| `AskScreen.kt` | Ask screen and knowledge core panel |
| `Matcher.kt` | Sound-alike matching of what was heard to a protocol |
| `shared/src/com/adishura/voice/Speech.kt` | On-device voice: sentence-by-sentence generation, caching and playback |
| `shared/src/com/adishura/voice/VoiceFx.kt` | The light AI voice effect: faint robotic layer, deeper double, shimmer, echo, compression, tone |
| `Protocols.kt` | Protocols and settings, saved on the device |
| `Hud.kt` | Core screen, header, holographic core and boot sequence |
| `Screens.kt` | Speak and Protocols screens |
| `tools/fetch_models.sh` | Downloads and checks the speech models (kept out of git) |
| `app/src/test/` | Matching, knowledge core, voice effect and screenshot tests |
| `evie/` | Evie, the phone app: microphone service, Wi-Fi link to the panel, screen |
| `shared/src/` | Shared by both apps: the design (`Design.kt`), the phone link (`Link.kt`) and the voice (`Speech.kt`, `VoiceFx.kt`) |

</details>

<details>
<summary><b>Building</b></summary>

You need Java 17 and the Android SDK (API 35).

```bash
./tools/fetch_models.sh
./gradlew testDebugUnitTest lintRelease assembleRelease
```

The speech models (about 120 MB) are downloaded and checked by SHA-256, not stored in git. GitHub Actions builds every push into a private **Latest build** draft. To publish a release, open **Actions → Build → Run workflow**, type the release (for example `RC-XXII`) and run it: GitHub signs both APKs (`Aelina.apk`, `Evie.apk`) and publishes them with the checksums, the title from the changelog and the notes from `docs/releases/`. Pushing an `RC-*` tag still works too. Release builds are signed with the key in **Settings → Secrets and variables → Actions** (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).

</details>

## Credits

| Contributor | Role |
|:--|:--|
| Aditya Sai Prasad, M.Sc. Agri Entomology (ASRB NET) | Concept and Science |
| Anuradha | Constant support and motivation |
| @niyush_04 | Special thanks |
| @ZabukaZuzu | Special thanks |
| Dr. Rahul Saini | Medical support |
| Claude Opus 5.5 | Development |
| OpenAI 5 Astra | Debugging |
| DeepSeek R1 · Kimi (Moonshot AI) | Scientific validation |
| Canva AI | Gauntlet concept render |

<details>
<summary><b>Models and libraries</b></summary>

| Component | Licence |
|:--|:--|
| Vosk and the small Indian-English model | Apache 2.0 |
| [Kroko](https://huggingface.co/Banafo/Kroko-ASR) streaming English model, by Banafo | CC BY-SA 4.0 |
| sherpa-onnx | Apache 2.0 |
| ONNX Runtime | MIT |
| espeak-ng (pronunciation, inside sherpa-onnx) | GPL 3.0 |
| Piper voice "Jenny (Dioco)" | Jenny dataset terms: free incl. commercial use, credit as "Jenny (Dioco)" |
| LiteRT-LM | Apache 2.0 |
| Gemma 4 E2B (installed separately by the user) | Apache 2.0 |
| Jetpack Compose, AndroidX | Apache 2.0 |

The voice is processed into Aelina's own sound on the device; it is not a copy of any real person's voice.

</details>

## Releases

Latest: **[RC XXXIV · Vanessa](CHANGELOG.md#rc-xxxiv--vanessa)**, 16 Dec 2026. Full notes are in the [changelog](CHANGELOG.md).

<details>
<summary><b>All releases</b></summary>

| Release | Title | Date |
|:--|:--|:--|
| [RC XXXIV](CHANGELOG.md#rc-xxxiv--vanessa) | Vanessa | 16 Dec 2026 |
| [RC XXXIII](CHANGELOG.md#rc-xxxiii--nucleus) | Nucleus | 15 Dec 2026 |
| [RC XXXII](CHANGELOG.md#rc-xxxii--claritas) | Claritas | 15 Dec 2026 |
| [RC XXXI](CHANGELOG.md#rc-xxxi--phineus) | Phineus | 15 Dec 2026 |
| [RC XXX](CHANGELOG.md#rc-xxx--velum) | Velum | 15 Dec 2026 |
| [RC XXIX](CHANGELOG.md#rc-xxix--lux) | Lux | 14 Dec 2026 |
| [RC XXVIII](CHANGELOG.md#rc-xxviii--purus) | Purus | 14 Dec 2026 |
| [RC XXVII](CHANGELOG.md#rc-xxvii--bina) | Bina | 14 Dec 2026 |
| [RC XXVI](CHANGELOG.md#rc-xxvi--celeritas) | Celeritas | 14 Dec 2026 |
| [RC XXV](CHANGELOG.md#rc-xxv--memoria) | Memoria | 14 Dec 2026 |
| [RC XXIV](CHANGELOG.md#rc-xxiv--auris) | Auris | 13 Dec 2026 |
| [RC XXIII](CHANGELOG.md#rc-xxiii--spatium) | Spatium | 13 Dec 2026 |
| [RC XXII](CHANGELOG.md#rc-xxii--colloquium) | Colloquium | 13 Dec 2026 |
| [RC XXI](CHANGELOG.md#rc-xxi--manus) | Manus | 12 Dec 2026 |
| [RC XX](CHANGELOG.md#rc-xx--nomen-verum) | Nomen Verum | 12 Dec 2026 |
| [RC XIX](CHANGELOG.md#rc-xix--ordo) | Ordo | 12 Dec 2026 |
| [RC XVIII](CHANGELOG.md#rc-xviii--minima) | Minima | 12 Dec 2026 |
| [RC XVII](CHANGELOG.md#rc-xvii--brevis) | Brevis | 12 Dec 2026 |
| [RC XVI](CHANGELOG.md#rc-xvi--nomen) | Nomen | 12 Dec 2026 |
| [RC XV](CHANGELOG.md#rc-xv--subtilis) | Subtilis | 12 Dec 2026 |
| [RC XIV](CHANGELOG.md#rc-xiv--glacies) | Glacies | 12 Dec 2026 |
| [RC XIII](CHANGELOG.md#rc-xiii--purgatio) | Purgatio | 12 Dec 2026 |
| [RC XII](CHANGELOG.md#rc-xii--aelina) | Aelina | 12 Dec 2026 |
| [RC XI](CHANGELOG.md#rc-xi--celeritas) | Celeritas | 12 Dec 2026 |
| [RC X](CHANGELOG.md#rc-x--fundamentum) | Fundamentum | 12 Dec 2026 |
| [RC IX](CHANGELOG.md#rc-ix--vox-humana) | Vox Humana | 12 Dec 2026 |
| [RC VIII](CHANGELOG.md#rc-viii--stabilis) | Stabilis | 12 Dec 2026 |
| [RC VII](CHANGELOG.md#rc-vii--sapientia) | Sapientia | 12 Dec 2026 |
| [RC VI](CHANGELOG.md#rc-vi--tabula) | Tabula | 12 Dec 2026 |
| [RC V](CHANGELOG.md#rc-v--fresh) | Fresh | 12 Dec 2026 |
| [RC IV](CHANGELOG.md#rc-iv--nexus) | Nexus | 12 Dec 2026 |
| [RC III](CHANGELOG.md#rc-iii--timbre) | Timbre | 12 Dec 2026 |
| [RC II](CHANGELOG.md#rc-ii--herald) | Herald | 12 Dec 2026 |
| [RC I](CHANGELOG.md#rc-i--ignition) | Ignition | 12 Dec 2026 |

</details>

## License

Aelina is free and open source under the **GNU General Public License v3.0** (see [LICENSE](LICENSE)), because it includes espeak-ng.

<p align="center">
  <sub><a href="https://github.com/Leonidas-Adi/Aelina">GitHub</a></sub>
</p>
