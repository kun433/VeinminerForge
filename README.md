# Veinminer (Forge)

A Forge port of [MiraculixxT/Veinminer](https://github.com/MiraculixxT/Veinminer) that mines the whole vein at once: break one block and all connected blocks of the same type are mined too.

**This is an unofficial derivative work.** The original Veinminer is written in Kotlin and targets Fabric / NeoForge / Paper. This project is an independent Java re-implementation of the veinmining logic for Minecraft Forge, currently covering:

| Version | Forge | Build | Jar |
| --- | --- | --- | --- |
| Minecraft 1.16.4 / 1.16.5 | 35.x | JDK 8+ (`--release 8`) | `v1.16.4/build/libs/Veinminer-1.16.4-Forge-1.0.1.jar` |
| Minecraft 1.21 | 51.x | JDK 21+ (`--release 21`) | `v1.21.0/build/libs/Veinminer-1.21.0-Forge-1.0.1.jar` |

Server-side only. Install the jar into the server's `mods/` folder; no client mod is required.

## Features

- Break a block, the whole connected vein breaks with it (BFS over same-type neighbours, mirroring the upstream algorithm).
- Block groups (`/veinminer groups`) so e.g. `oak_log` + `oak_leaves` count as one vein for whole-tree mining.
- Everything configurable on the fly, stored as JSON under `config/Veinminer/` (`settings.json`, `blocks.json`, `groups.json`), same layout as the upstream mod.

## Commands

`/veinminer` (base command, shows version)

| Command | Permission | Description |
| --- | --- | --- |
| `/veinminer blocks add <block>` / `remove <block>` | op (level 3) | Manage the veinmine block list |
| `/veinminer toggle` | op (level 3) | Enable/disable veinmining globally |
| `/veinminer reload` | op (level 3) | Reload config from disk |
| `/veinminer settings <key> <value>` | op (level 3) | Tune `mustSneak`, `cooldown`, `delay`, `maxChain`, `needCorrectTool`, `searchRadius`, `permissionRestricted`, `mergeItemDrops` |
| `/veinminer groups` / `list` | op (level 3) | Show block groups |
| `/veinminer groups create <name> [block1] [block2]` | op (level 3) | Create a group |
| `/veinminer groups remove <name>` | op (level 3) | Delete a group |
| `/veinminer groups edit <name> add <block>` / `remove <block>` | op (level 3) | Edit group contents |

## Default settings (`config/Veinminer/settings.json`)

| Key | Default | Meaning |
| --- | --- | --- |
| `cooldown` | 20 ticks | Cooldown between veinmines per player |
| `mustSneak` | `false` | Require sneaking to trigger veinmining |
| `delay` | 1 tick | Delay between individual blocks being broken |
| `maxChain` | 100 | Maximum blocks broken per veinmine |
| `needCorrectTool` | `true` | Only veinmine when holding the correct tool |
| `searchRadius` | 1 | Neighbour scan radius |
| `permissionRestricted` | `false` | Require `veinminer.use` permission |
| `mergeItemDrops` | `false` | Merge item drops from one veinmine |

## Building

Each version directory is a standalone Gradle project:

```text
cd v1.16.4 && gradle build   # ForgeGradle 4, needs JDK 8-11 toolchain
cd v1.21.0 && gradle build   # ForgeGradle 6, needs JDK 21
```

`gradle.properties` files are machine-local (JDK path, proxy) and intentionally not committed — create your own if needed.

## License

This project is licensed under the **GNU Affero General Public License v3.0**, following the original work.

- Original Veinminer by [Miraculixx](https://github.com/MiraculixxT) and Max Bossing: <https://github.com/MiraculixxT/Veinminer> (AGPL 3.0)
- This Forge port is a derivative work and is therefore distributed under AGPL-3.0 as well. See [LICENSE](LICENSE).

If you modify this project and offer it as a network service (a Minecraft server counts), you must make the corresponding source available to the users of that service under AGPL-3.0.
