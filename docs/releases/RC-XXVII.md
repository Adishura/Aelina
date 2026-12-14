<h1 align="center">Aelina RC XXVII · Bina</h1>

<p align="center"><i>14 December 2026</i></p>

<p align="center">
  <a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md#rc-xxvii--bina">RC XXVII</a> ·
  <a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md">Full changelog</a> ·
  <a href="https://github.com/Leonidas-Adi/Aelina">Repository</a>
</p>

## Release Summary

| Release | Title | Focus |
|:--|:--|:--|
| RC XXVII | Bina | FAST and SMART model slots, answer time, GPU switch and reason |
| RC XXVI | Celeritas | Knowledge core on the GPU, "One moment" during deep think, DEPTH slider |
| RC XXV | Memoria | Memory on request, data and storage, faster hearing, live captions, Vambrace Mk I firmware |

## RC XXVII · Bina

**Added**
- FAST | SMART switch at the top of the Ask screen, with two model slots: FAST (a small, quick model such as Gemma 3 1B) and SMART (Gemma 4 E2B). Your current model stays in SMART. Both stay loaded where the panel has the memory, so switching is instant.
- Each answer shows how long the first words took, on which model and processor, e.g. "3.1 s · SMART · GPU".
- Model settings: LOAD, REPLACE and REMOVE per slot; GPU ON / OFF (on retries the GPU); and the reason, if the GPU could not run the model.

**Changed**
- Deep think and DEPTH show only with SMART.
- RUNS ON shows just GPU or CPU.

## Setup

| Step | Action |
|:--|:--|
| 1 | Download a small `.litertlm` model such as Gemma 3 1B from litert-community on huggingface.co and copy it to the panel |
| 2 | Ask → Model settings → LOAD next to FAST, and pick it |
| 3 | Switch between FAST and SMART at the top of the Ask screen |

## Files

| File | Contents |
|:--|:--|
| `Aelina.apk` | Android 8.0 or later, 64-bit ARM. Installs over earlier RCs, keeping protocols, memory and the model |
| `SHA256SUMS.txt` · `SHA1SUMS.txt` | Checksums |

<p align="center"><sub><a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md">Changelog</a> · <a href="https://github.com/Leonidas-Adi/Aelina">GitHub</a></sub></p>
