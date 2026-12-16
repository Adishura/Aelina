<h1 align="center">Aelina Cloud Protocols</h1>

<p align="center">
  <a href="#setup">Setup</a> ·
  <a href="#file-format">File format</a> ·
  <a href="#how-it-behaves">How it behaves</a>
</p>

Protocols kept in a `protocols.json` file on GitHub, edited from a phone, synced by Aelina on the panel.

## Setup

The file lives on the `protocols` branch of this repo: [protocols.json](https://github.com/Leonidas-Adi/Aelina/blob/protocols/protocols.json). Edit it there from a phone; that branch never starts an app build.

Aelina uses it by default. To use another file, enter it in Protocols, Settings, Cloud protocols: `owner/repo` (its `protocols.json` on `main`), a GitHub repo link, or a direct link to any JSON file. The repo must be public.

## File format

| Field | Required | Meaning |
|:--|:--|:--|
| `say` | Yes | What you say, e.g. `Engage Sunshine` |
| `open` | No | Link to open |
| `name` | No | The simulation's full name. With no `reply`, Aelina says "Opening <name>, sir." |
| `reply` | No | What Aelina says. `{you}` becomes how it addresses you |
| `category` | No | Filter on the Protocols screen |
| `sayings` | No | Other ways the phrase is heard, e.g. `["engage sun shine"]` |
| `pronounce` | No | How Aelina pronounces the name |

## How it behaves

| Situation | Result |
|:--|:--|
| Start-up | Syncs quietly, start-up step six |
| While Aelina runs | Checks quietly every 10 minutes, and when you return to her from a simulation |
| "Update protocols" or "Sync protocols" | Syncs and says the result |
| No internet, file missing or broken | Keeps the last saved copy, notes why in Settings |
| Same phrase on GitHub and on the panel | GitHub wins; the panel's copy is kept and returns if the GitHub one is removed |
| Line removed on GitHub | Gone from the panel after the next sync |
| Editing on the panel | Cloud protocols are read-only, marked CLOUD |
| Backup export | Panel protocols only; cloud ones stay on GitHub |
| Edit visible on the panel | Up to about 5 minutes after saving on GitHub |
