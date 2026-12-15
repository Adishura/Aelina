<h1 align="center">Aelina RC XXXI · Integritas</h1>

<p align="center"><i>15 December 2026</i></p>

<p align="center">
  <a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md#rc-xxxi--integritas">RC XXXI</a> ·
  <a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md">Full changelog</a> ·
  <a href="https://github.com/Leonidas-Adi/Aelina">Repository</a>
</p>

## Release Summary

| Release | Title | Focus |
|:--|:--|:--|
| RC XXXI | Integritas | Start-up always completes, no double model in memory, review fixes |
| RC XXX | Velum | "Systems are now fully operational" at start-up; hidden protocols |
| RC XXIX | Lux | Light mode, hold-to-power-off, voice starts sooner, out-of-memory fix |

## RC XXXI · Integritas

**Fixed**
- Tapping the core during the greeting no longer leaves start-up unfinished: the start-up bar always completes.
- Switching models or GPU / CPU never holds two models in memory at once.
- A model skipped for lack of memory no longer shows as ONLINE.

**Build**
- Leaner code: no run-time null checks compiled in; R8 full mode stated explicitly.

Includes [RC XXX · Velum](https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md#rc-xxx--velum) (hidden protocols, "Systems are now fully operational") and [RC XXIX · Lux](https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md#rc-xxix--lux) (light mode, power button, sooner voice, out-of-memory fix).

## Files

| File | Contents |
|:--|:--|
| `Aelina.apk` | Android 8.0 or later, 64-bit ARM. Installs over earlier RCs, keeping protocols, memory and the model |
| `SHA256SUMS.txt` · `SHA1SUMS.txt` | Checksums |

<p align="center"><sub><a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md">Changelog</a> · <a href="https://github.com/Leonidas-Adi/Aelina">GitHub</a></sub></p>
