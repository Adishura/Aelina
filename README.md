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

Aelina is an offline voice assistant for Android smart panels and phones. Say a phrase and she answers in her own voice, opens a teaching simulation, or both. Ask a question and a small language model on the panel answers in two or three spoken sentences. No internet, no account and no cloud service.

She greets you by the time of day, understands made-up names through sound-alike matching and a "Teach my voice" button, and reads aloud anything you type in a calm British voice. You can control her from anywhere in the room with your phone ([Evie](#evie)) or a wrist gauntlet ([Veronica](#gauntlet-mk-ii)).

## How it works

Aelina comes in three parts. Only the first one is needed, and you use **one remote at a time**: Evie or Veronica.

| | Aelina | Evie | Veronica |
|:--|:--|:--|:--|
| What it is | App on the smart panel | App on your phone | Gauntlet on your wrist |
| Its job | The brain: hears, opens, answers, speaks | Your wireless mic and remote | Your wireless mic and buttons, on the wrist |
| Talks to Aelina by | — | Wi-Fi (panel hotspot) | Wi-Fi (panel hotspot) |
| Needed | Yes | Optional | Optional |

<p align="center"><img src="assets/how_it_works.webp" alt="How the signal travels from Veronica and Evie to Aelina" width="100%"><br><sub><b>How the signal travels</b> · from your hand and your voice to the panel</sub></p>

**In plain words**

- **Aelina** does all the thinking. She runs on the panel, offline: she hears you, opens your simulations, answers questions and speaks in her own voice.
- **Evie** carries your **voice**. Clip a wired mic near your collar and Aelina hears you clearly from anywhere in the room, even over a noisy class.
- **Veronica** does the same from your **wrist**: a mic and buttons on a gauntlet, so your phone stays in your pocket.

**How they connect**

1. Turn on the **panel's hotspot**.
2. Switch on **Evie or Veronica**. It joins the hotspot and finds Aelina by itself.
3. Aelina says **"Evie connected, sir"** or **"Veronica connected, sir"** and listens through it instead of her own mic.
4. If it leaves, Aelina says so and goes back to the panel's mic.

**One at a time:** the first remote to connect keeps control. If the other one tries to join, Aelina says "Evie is already connected, sir" and ignores it, and Evie shows **BUSY**. This keeps two mics from talking over each other. Nothing leaves the classroom.

```
Panel hotspot → Evie or Veronica connects → you speak → simulation opens, Aelina replies
```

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

Everything Aelina can do, in one table: what it does and where to find it.

| Feature | What it does | How to use |
|:--|:--|:--|
| Core | Greets you by the time of day, then listens for one protocol | Tap the core, or press Space, Enter or a headset button |
| Protocols | Up to 50 phrases. Each one replies (VOX), opens a link (ACT), or replies then opens (A+V) | Protocols → + NEW: "When I say", a reply, a link |
| Conversation mode | The mic stays on: ask follow-up questions and say protocols freely, without tapping each time | Hold the core; hold again, tap it, or say "goodbye" to end |
| Speak | Says anything you type; keeps your last 6 lines for one-tap repeats | Speak → type → SPEAK |
| Teach my voice | Learns how you pronounce a phrase, so made-up names are understood | In a protocol, tap Teach my voice and say the phrase |
| Launch lines | Three spoken lines for opening a link, picked at random, never the same twice in a row | Automatic for ACT protocols |
| Ask | Answers any question offline from the knowledge core, shown on screen and read aloud | Ask → type a question → ASK, or tap the core and say "Question" |
| Knowledge core | Offline language model (Gemma 4 E2B recommended), loaded from a file once, switchable on and off | Ask → LOAD MODEL FILE (see Knowledge core setup) |
| Noise gate | Ignores speech quieter than a level you choose, so classroom chatter isn't taken as a command or question. VOICE and ROOM meters under the core show where your voice and the room sit against the gate | Protocols → SETTINGS → Noise gate: Off · Low · Medium · High |
| FAST · SMART | Two model slots: FAST (a small model such as Gemma 3 1B, quicker) and SMART (Gemma 4 E2B, better answers, deep think). Both stay loaded when the device has memory to spare after the first, so switching is instant; otherwise switching loads the other. Each answer shows its time to first words, e.g. "3.1 s · SMART · GPU" | Ask → FAST or SMART; slots in Model settings |
| Protocols from GitHub | Add a code name and a simulation link to [`protocols.json`](https://github.com/Leonidas-Adi/Aelina/blob/protocols/protocols.json) from your phone; Aelina picks it up by herself within 10 minutes (or at once: say "update protocols") and remembers it, offline too. Marked CLOUD on the Protocols screen | Edit `protocols.json` on the `protocols` branch, in Octavia or on GitHub. [Format](docs/cloud/README.md) |
| Backup | Export protocols, knowledge notes and address to one file; Import adds them back (same phrase updated, nothing lost). For a reinstall, a new panel or a colleague | Protocols → SETTINGS → Data → Export · Import |
| Light and dark mode | Warm ink on paper for bright classrooms, or the gold-on-black HUD. Remembered across restarts | Hold the moon (or sun) at the top right |
| Deep think | The knowledge core reasons before answering: more careful, a few seconds slower. Aelina says "One moment" at once; the DEPTH slider sets how long she may reason (128 tokens, quicker, to 256, more careful) | Ask → DEEP THINK ON, then DEPTH |
| Remove or clear | Remove one protocol or clear them all. Each can be deleted for good or saved to the knowledge core, where Aelina still uses it to answer questions | Tap a protocol → Delete, or Protocols → SETTINGS → Clear all protocols |
| Phone mic | [Evie](#evie), Aelina's small phone app, makes an Android phone with an earphone or clip-on mic her wireless mic and remote over Wi-Fi. Your voice is close to the mic, the room is far, so chatter drops away | Phone: install and open `Evie.apk`. Aelina switches to Evie's mic by herself (Microphone: Auto) |
| Address | Aelina calls you sir, ma'am or any name; `{you}` in a reply becomes that name | Protocols → SETTINGS → Aelina calls me |

**Highlights:** fully offline · own voice, no cloud · sound-alike matching · wake word "Aelina" · works with a Bluetooth remote or ESP32 keyboard

## Controls

Every tap, hold, key and spoken word that controls Aelina.

| Control | Function |
|:--|:--|
| Tap the core | Aelina answers "Yes, sir?" and listens |
| Hold the core | Conversation mode on or off |
| "Goodbye" · "Stop" | Ends conversation mode (it also ends after 3 minutes of silence) |
| Space · Enter · F1 · headset button | Same as tapping the core (on the Core screen) |
| F9 · F10 · F11 · F12 (Veronica) | Open Aelina · open and listen · stop everything · conversation mode (anywhere, with the gauntlet switched on) |
| "Aelina, …" | Optional: say the name before a protocol |
| "Question" | Aelina says "Go ahead" and listens for any question (knowledge core needed) |
| Evie: tap · hold the core, STOP | Same as tapping the core · holding the core · the gauntlet's stop key |
| RUN | Runs a protocol without speaking it |
| Hear reply · Test | Preview a protocol while editing it |
| Hold the moon · sun | Switches to light · dark mode (a tap only says so) |
| Hold the power button | Stops everything and closes Aelina safely (a tap only says so) |
| Back | Returns to the Core screen |

## Knowledge core setup

Aelina can answer any question offline using a small AI model that you add once. This part is optional: protocols and simulations work without it.

The language models are too large for the APK, so they are loaded once per device from a file (no sign-in needed). Aelina has two slots, chosen with FAST | SMART at the top of the Ask screen:

| Slot | Model | Use |
|:--|:--|:--|
| SMART | [`gemma-4-E2B-it.litertlm`](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm) (2.5 GB) | Better answers and deep think; the default |
| FAST | A small `.litertlm` model from [litert-community](https://huggingface.co/litert-community), such as Gemma 3 1B | Quicker answers for quick facts; weaker on "why" questions |

1. Download the model and copy it to the device.
2. Open Aelina → Ask → Model settings → LOAD next to the slot, and pick the file. Aelina copies it in and loads it (about 20 seconds). The downloaded copy can then be deleted.

The knowledge core runs on the GPU where the device can, and on the CPU otherwise; Model settings shows which, and why if the GPU could not run it. It needs a 64-bit ARM processor and about 2 GB of free memory per model; the second model stays loaded only if memory is left over after the first, so switching is instant on devices with room to spare. A small model can state a wrong fact confidently: treat answers as quick explanations, not a reference.

## Evie

**E.V.I.E. · External Voice Input Endpoint.** Aelina's phone app: the phone becomes her wireless mic and remote. It is built and released with Aelina, carries the same version and the same design (dark and light mode, the Core logo, the holographic core) in purple. She speaks with Aelina's own voice, Jenny, fully offline.

| Step | Where | What to do |
|:--|:--|:--|
| 1 | Phone | Install `Evie.apk` from the release, open Evie and allow the microphone |
| 2 | Panel | Nothing to set: with Microphone on Auto (the default), Aelina switches to Evie's mic when Evie connects and back to her own when Evie leaves |
| 3 | Both | Same Wi-Fi, or the panel on the phone's hotspot. Evie shows LINKED, the panel's MIC readout EVIE · LINKED, and Aelina says "Evie connected" |
| 4 | Phone | Tap the core to listen, hold it to converse, STOP to end. The purple core turns white while Aelina listens |

| Evie says | When |
|:--|:--|
| "Good morning, sir. Power level is 82 percent. Initiating and establishing connection, sir." | On start (afternoon, evening, or "Working late" after 9 pm) |
| "Connection established, sir. Aelina is online." | The panel is found |
| "Connection lost, sir." | No word from the panel for 5 seconds |
| "Power at 20 percent, sir." · "Power at 10 percent, sir. Please charge me soon." | Once each, until the phone charges |

Evie never speaks while the panel listens, so her voice is never sent to it. The POWER readout in the core shows the battery live. The sliders button opens Voice settings: how Evie addresses you (sir, ma'am or a name), Quiet mode (no voice, for exams) and Only through earphones.

The phone's screen can be off; Evie keeps working until you stop her (a notification has a Stop button). Hold the moon for light mode and the power button to stop Evie and close her. Nothing leaves the local network.

## Gauntlet Mk II

<p align="center">
  <img src="assets/concept/veronica_mrc1.webp" alt="VERONICA MRC-I gauntlet worn on the forearm" width="100%"><br>
  <sub><b>VERONICA MRC-I</b> · Conceptual render · hypothetical concept generated image for hands-on Aelina experience</sub>
</p>

**Veronica** is the gauntlet: buttons on your wrist that control Aelina from anywhere in the room.

**What it is:** a wrist controller with three buttons, worn on the forearm. It connects to the panel by Bluetooth, the way a wireless keyboard does, so you can open Aelina, make her listen or stop her with one press.

**What it is not (yet):** a microphone. Your voice still reaches Aelina through the panel's mic or through [Evie](#evie).

**Next version:** the render above shows Veronica on the panel's hotspot with a built-in mic, like Evie. Aelina is already ready for her: she greets Veronica by name and keeps to one remote at a time. Veronica's Wi-Fi firmware comes once the parts are in. The wiring sketch below is the build guide for today's three-button Bluetooth version.

<p align="center"><a href="assets/gauntlet_wiring.png"><img src="assets/gauntlet_wiring.png" alt="Gauntlet wiring sketch" width="70%"></a><br><sub><b>Wiring sketch</b> · tap to open full size</sub></p>

A full-size copy for printing is in [`docs/gauntlet`](docs/gauntlet).

| Button | Where | GPIO (to GND) | Key | Action |
|:--|:--|:--|:--|:--|
| Launch | Palm, below the index finger base | 26 | F9 | Opens Aelina from any app (hold 0.5 s) |
| Listen | Forearm deck, glowing ring | 27 | F10 · F12 | Press: opens Aelina and listens. Hold 1 s: conversation mode on or off |
| Stop | Centre of the palm, recessed | 25 | F11 | Stops speech, listening or an answer at once |
| Power | Forearm deck | — | — | Push on, push off; cuts the battery to the regulator |

**Setup, once**

1. **Load the code onto the ESP32:** open [`AelinaGauntlet.ino`](tools/gauntlet/AelinaGauntlet/AelinaGauntlet.ino) in the Arduino IDE and upload it (needs the library "ESP32 BLE Keyboard" by T-vK and the board package esp32 2.0.17).
2. **Pair it:** on the panel, open Bluetooth settings and pair "Aelina Gauntlet", like any Bluetooth keyboard.
3. **Switch it on in Aelina:** Protocols → SETTINGS → Gauntlet → **Aelina Gauntlet** on. Now the buttons work even when Aelina is closed. Aelina only reads the gauntlet's four keys, never the screen or other typing.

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
