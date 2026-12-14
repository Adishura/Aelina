<h1 align="center">Aelina RC XXVIII · Purus</h1>

<p align="center"><i>14 December 2026</i></p>

<p align="center">
  <a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md#rc-xxviii--purus">RC XXVIII</a> ·
  <a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md">Full changelog</a> ·
  <a href="https://github.com/Leonidas-Adi/Aelina">Repository</a>
</p>

## Release Summary

| Release | Title | Focus |
|:--|:--|:--|
| RC XXVIII | Purus | Model settings in its own window, dead code removed, leaner build, framed README screenshots |
| RC XXVII | Bina | FAST and SMART model slots, answer time, GPU switch and reason |
| RC XXVI | Celeritas | Knowledge core on the GPU, "One moment" during deep think, DEPTH slider |

## RC XXVIII · Purus

**Changed**
- Model settings opens in its own window: it no longer covers the question box on the panel or pushes it off a phone screen.
- One line per model slot, a GPU | CPU switch with where the model runs and why the GPU failed, if it did.
- Copying and loading progress, and faults, as one quiet line under the model status.

**Removed**
- Unused code and an unused library; duplicate switches and readouts on the Ask screen.

**Build**
- English-only resources and no debug logging in the release build.

## Files

| File | Contents |
|:--|:--|
| `Aelina.apk` | Android 8.0 or later, 64-bit ARM. Installs over earlier RCs, keeping protocols, memory and the model |
| `SHA256SUMS.txt` · `SHA1SUMS.txt` | Checksums |

<p align="center"><sub><a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md">Changelog</a> · <a href="https://github.com/Leonidas-Adi/Aelina">GitHub</a></sub></p>
