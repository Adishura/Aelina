<h1 align="center">Aelina RC XXXIV · Vanessa</h1>

<p align="center"><i>16 December 2026</i></p>

<p align="center">
  <a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md#rc-xxxiv--vanessa">RC XXXIV</a> ·
  <a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md">Full changelog</a> ·
  <a href="https://github.com/Leonidas-Adi/Aelina">Repository</a>
</p>

## Release Summary

| Release | Title | Focus |
|:--|:--|:--|
| RC XXXIV | Vanessa | Evie, the phone app, released with Aelina; automatic microphone; protocols from GitHub |
| RC XXXIII | Nucleus | New Core logo in the header and as the app icon |
| RC XXXII | Claritas | Higher-contrast light mode |

## RC XXXIV · Vanessa

**Added**
- Cloud protocols, from the experimental branch: Aelina reads her protocols from `protocols.json` on GitHub (the `protocols` branch of this repo), so a protocol added on a phone reaches the panel with no APK. They are marked CLOUD on the Protocols screen, kept on the panel for use offline, and changed on GitHub.
- Always up to date: Aelina syncs at start-up, quietly every 10 minutes while she runs, and when you come back to her (from a simulation, say). "Update protocols" still syncs at once and says the result.
- A protocol needs only a code name and a link. Add `"name"` (the simulation's full name) and, with no reply of its own, Aelina says "Opening Phyto Morphix, sir."
- Automatic microphone: with Microphone on Auto (the new default), Aelina listens through Evie as soon as Evie connects and says "Evie connected, sir. I'm listening through Evie." When Evie leaves she switches back to the panel's own microphone ("Evie disconnected"), so she is never deaf. Panel only keeps the panel's microphone always. The MIC readout shows EVIE · LINKED or PANEL.
- One remote at a time: Evie or Veronica (the gauntlet), whichever connects first, on the same Wi-Fi or the panel's hotspot. Aelina greets each by name ("Veronica connected, sir") and the MIC readout shows EVIE · LINKED or VERONICA · LINKED. If the other tries to join, Aelina says "Evie is already connected, sir. Disconnect Evie to use Veronica." and ignores it; Evie shows BUSY and waits, then connects by itself once the first one leaves.
- Evie (E.V.I.E., External Voice Input Endpoint), the phone app that was Stacy: the phone becomes Aelina's wireless mic and remote over Wi-Fi. Now built and released with Aelina from the same code, with the same version, as `Evie.apk` next to `Aelina.apk`.
- Evie speaks with Aelina's voice, Jenny, fully offline. On start: a greeting by time of day (a "Working late" line after 9 pm), the phone's power level, then "Initiating and establishing connection". She says when the connection is established or lost, and warns at 20 and 10 percent battery.
- Evie never speaks while the panel listens: a line playing then is cut, and the rest wait, so her voice never reaches the panel.
- POWER readout in Evie's core: the battery live, with CHARGING. Noise suppression moves to the caption.
- Evie's Voice settings (the sliders button): how she addresses you (sir, ma'am or a name), Quiet mode (screen only, for exams) and Only through earphones.
- The voice (Jenny model, sherpa-onnx engine, Speech and VoiceFx) is shared by both apps. Evie is about 70 MB with it.
- Evie's colour is purple: its core rings, logo and icon are purple and turn white while the panel listens, where Aelina's gold turns ice blue. In light mode the white is a pale silver, so the rings stay visible on paper.
- Evie has Aelina's design: the Core logo header, light and dark mode on the held moon, a held power button that stops Evie and closes her, and the holographic core. Tap the core to listen, hold it to converse, STOP to end. The core turns ice blue while the panel listens; the corner readouts show the panel, state, mic and noise suppression.

**Changed**
- Minor refinements in phonetics: Aelina and Evie say "Evie" as "Eeeviee"; the spelling is unchanged.
- The design (palette, theme, Core logo, holographic core, header buttons) and the Wi-Fi link to the phone are shared code that both apps compile, so they always look alike and always understand each other.
- The Core screen no longer shows protocol names: no protocol chips on the phone, and the side panel on the smart panel shows only the protocol count. Every protocol still runs when said, and all of them stay listed on the Protocols screen.
- The protocol editor's "Show on Core screen" switch and the HIDE tag are gone, since nothing is shown there now. Old backups with hidden protocols still import.

## Files

| File | Contents |
|:--|:--|
| `Aelina.apk` | For the smart panel. Android 8.0 or later, 64-bit ARM. Installs over earlier RCs, keeping protocols, memory and the model |
| `Evie.apk` | For the phone: Aelina's wireless mic and remote. Android 8.0 or later, 64-bit ARM. Same Wi-Fi as the panel |
| `SHA256SUMS.txt` · `SHA1SUMS.txt` | Checksums |

<p align="center"><sub><a href="https://github.com/Leonidas-Adi/Aelina/blob/main/CHANGELOG.md">Changelog</a> · <a href="https://github.com/Leonidas-Adi/Aelina">GitHub</a></sub></p>
