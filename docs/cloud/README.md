<h1 align="center">Aelina Cloud Protocols</h1>

<p align="center">
  <a href="#setup">Setup</a> ·
  <a href="#file-format">File format</a> ·
  <a href="#how-it-behaves">How it behaves</a>
</p>

Experimental branch. Protocols kept in a `protocols.json` file on GitHub, edited from a phone, synced by Aelina on the panel.

## Setup

1. Create a public repo, `Leonidas-Adi/Aelina-Protocols`.
2. Add `protocols.json` to its `main` branch. Start from [protocols.json](protocols.json).
3. On the panel: Protocols, Settings, Cloud protocols. The repo is filled in already; change it to use another.

## File format

| Field | Required | Meaning |
|:--|:--|:--|
| `say` | Yes | What you say, e.g. `Engage Sunshine` |
| `open` | No | Link to open |
| `reply` | No | What Aelina says. `{you}` becomes how it addresses you |
| `category` | No | Filter on the Protocols screen |
| `hidden` | No | `true`: works when said, not shown on the Core screen |
| `sayings` | No | Other ways the phrase is heard, e.g. `["engage sun shine"]` |
| `pronounce` | No | How Aelina pronounces the name |

## How it behaves

| Situation | Result |
|:--|:--|
| Start-up | Syncs quietly, start-up step six |
| "Update protocols" or "Sync protocols" | Syncs and says the result |
| No internet, file missing or broken | Keeps the last saved copy, notes why in Settings |
| Same phrase on GitHub and on the panel | GitHub wins; the panel's copy is kept and returns if the GitHub one is removed |
| Line removed on GitHub | Gone from the panel after the next sync |
| Editing on the panel | Cloud protocols are read-only, marked CLOUD |
| Backup export | Panel protocols only; cloud ones stay on GitHub |
| Edit visible on the panel | Up to about 5 minutes after saving on GitHub |
