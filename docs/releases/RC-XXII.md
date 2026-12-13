<h1 align="center">Aelina RC XXII · Colloquium</h1>

<p align="center"><i>13 December 2026</i></p>

<p align="center">
  <a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md#rc-xxii--colloquium">RC XXII</a> ·
  <a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md">Full changelog</a> ·
  <a href="https://github.com/Leonidas-Adi/Aelina">Repository</a>
</p>

## Release Summary

| Release | Title | Focus |
|:--|:--|:--|
| RC XXII | Colloquium | Conversation mode, noise gate with voice and room meters, deep think, knowledge core keeps removed protocols, calmer layout |
| RC XXI | Manus | Aelina Gauntlet: F9 launch, F10 listen, F11 stop |
| RC XX | Nomen Verum | Says "Aelina" naturally (Ay-LEE-nuh) |
| RC XIX | Ordo | No overlap during start-up on phones |
| RC XVIII | Minima | Minimal, professional layout |
| RC XVII | Brevis | Speak history keeps the last 6 lines |
| RC XVI | Nomen | Shows the real model name; better phone layout |
| RC XV | Subtilis | Finer rings, slower motion, corner readouts |
| RC XIV | Glacies | Gold to ice blue while listening |

## RC XXII · Colloquium

**Added**
- Conversation mode: hold the core and the mic stays on. Aelina answers questions (follow-ups keep their context), runs protocols that are clearly said, and listens again after every reply. Hold the core again, tap it, say "goodbye" or "stop", or press the gauntlet's Stop key to end it; three minutes of silence ends it by itself.
- Gauntlet: hold Listen for a second to switch conversation mode on or off (the ESP32 sends F12 and blinks twice). A short press still sends F10.
- Noise gate (Protocols → Settings: Off, Low, Medium, High): speech quieter than the chosen level, such as chatter across the room, is ignored.
- Voice and room meters under the core while listening. VOICE fills with your speech, ROOM with the background, and a gold tick marks the noise gate. Voice past the tick lights ice blue; room noise past it turns amber, a sign to raise the gate.
- Deep think (Ask screen): the knowledge core reasons before it answers. More careful, about half a minute slower. Only the answer is spoken.
- Removing a protocol asks: save it to the knowledge core, or remove it for good.
- Clear all protocols (Protocols → Settings). Yes: begin fresh. No, or closing the box: move them to the knowledge core.
- Protocols kept in the knowledge core stay after Aelina is closed and are used as background when a question relates to them. View, restore or forget them at the end of the Protocols screen.

**Changed**
- Calmer layout: Protocols shows only the list, with + NEW and SETTINGS; name, noise gate, gauntlet and Clear all are in the Settings panel. The Core SYSTEMS list is down to four lines; example questions hide after the first question.
- The knowledge core holds 2048 tokens (was 1024), room for follow-up questions.
- STOP on the Speak and Ask screens also ends conversation mode.
- Code cleanup checked against R8's list of removed code; no compiler warnings.

**Gauntlet owners:** re-flash the ESP32 with `tools/gauntlet/AelinaGauntlet` to get the hold-for-conversation key.

## Files

| File | Contents |
|:--|:--|
| `Aelina.apk` | Android 8.0 or later, 64-bit ARM. Installs over RC XIII to RC XXI, keeping protocols and the model |
| `SHA256SUMS.txt` · `SHA1SUMS.txt` | Checksums |

<p align="center"><sub><a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md">Changelog</a> · <a href="https://github.com/Leonidas-Adi/Aelina">GitHub</a></sub></p>
