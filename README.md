<h1 align="center">Aelina Cloud Protocols</h1>

<p align="center">
  <a href="protocols.json">protocols.json</a> ·
  <a href="https://github.com/Leonidas-Adi/Aelina/blob/main/docs/cloud/README.md">File format</a> ·
  <a href="https://github.com/Leonidas-Adi/Aelina">Aelina</a>
</p>

Edit `protocols.json` on this branch. Aelina picks up changes by herself within 10 minutes, or at once when you say "update protocols", and remembers them on the panel, offline too.

## Add a simulation

Copy one block, change the three lines, and keep a comma between blocks:

```json
{
  "say": "Code name",
  "name": "Simulation name",
  "open": "https://simulation-link/"
}
```

Aelina then answers "Code name" with "Opening Simulation name, sir." and opens the link.

## Protocols

| Say | Opens |
|:--|:--|
| Snappy | Prometheus Synotrix, joint simulator |
| Groot | Phyto Morphix, plant anatomy in 3D |
