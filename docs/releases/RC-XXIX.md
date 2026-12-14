<h1 align="center">Aelina RC XXIX · Lux</h1>

<p align="center"><i>14 December 2026</i></p>

<p align="center">
  <a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md#rc-xxix--lux">RC XXIX</a> ·
  <a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md">Full changelog</a> ·
  <a href="https://github.com/Leonidas-Adi/Aelina">Repository</a>
</p>

## Release Summary

| Release | Title | Focus |
|:--|:--|:--|
| RC XXIX | Lux | Light mode, hold-to-power-off, voice starts sooner, out-of-memory fix |
| RC XXVIII | Purus | Model settings in its own window, dead code removed, leaner build |
| RC XXVII | Bina | FAST and SMART model slots, answer time, GPU switch and reason |

## RC XXIX · Lux

**Added**
- Light mode: hold the moon at the top right; it turns into a sun. Hold the sun for dark mode again.
- Power button: hold it to close Aelina safely. Both act only when held; a tap just says so.

**Changed**
- The voice starts on the opening clause of an answer, sooner than before.
- Deep think moves off the header; it stays on the Ask screen and in Settings.

**Fixed**
- Out of memory on phones with both models loaded: the second model now loads only if memory allows.
- A short last sentence of an answer is now spoken, not only shown.

## Files

| File | Contents |
|:--|:--|
| `Aelina.apk` | Android 8.0 or later, 64-bit ARM. Installs over earlier RCs, keeping protocols, memory and the model |
| `SHA256SUMS.txt` · `SHA1SUMS.txt` | Checksums |

<p align="center"><sub><a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md">Changelog</a> · <a href="https://github.com/Leonidas-Adi/Aelina">GitHub</a></sub></p>
