# Minecraft Drops Randomizer

A Spigot/Paper plugin for Minecraft **1.21.x** that randomizes block and mob drops across the whole server. Every vanilla drop slot gets its own randomized target — so gravel's `gravel` drop and gravel's `flint` drop become two different randomized items. Players can form teams to share their discovery state, bookmark items as goals, and the plugin shows a step-by-step path from what they're looking at (or holding) to a bookmarked goal using real drops they've observed and recipes they've crafted.

## Features

- Server-wide randomized loot for every breakable block and every mob with vanilla drops.
- Multi-slot mappings: each vanilla drop type on a source gets its own randomized target.
- Vanilla quantity preserved (Fortune / Silk Touch / Looting scale as normal).
- Per-team discovery: breaking a block unlocks knowledge of its mapping for everyone on your team.
- Bookmark any item as a goal with `/bookmark`; a sidebar scoreboard shows the shortest path from the focused source to that goal.
- **Reachability guarantee**: critical progression items (`IRON_INGOT`, `FLINT`, `BUCKET`, `FLINT_AND_STEEL`, `DIAMOND`, `BLAZE_ROD`, `BLAZE_POWDER`, `ENDER_PEARL`, `ENDER_EYE`) never land on Nether/End-only sources, so the End is always reachable from a fresh overworld start.
- Craft edges in the progression graph unlock only when a player on the team has actually used that recipe.
- Action bar for the held item, boss bar for the crosshair target — both visible simultaneously.

## Installation

### From a JAR

1. Download the latest `randomizer-plugin-*.jar` from the [releases](https://github.com/Nixotica/minecraft-drops-randomizer/releases) page (or build from source, below).
2. Drop the JAR into your server's `plugins/` directory.
3. Start the server once to let Paper load the plugin and generate `plugins/Randomizer/config.yml`.
4. In-game as an op, run:
   ```
   /randomizer new
   /randomizer start
   ```
5. Done — every block and mob you break from now on drops randomized items.

Requirements:
- **Paper** (recommended) or any Spigot-family server, **1.21.x**.
- **Java 21**.

### Build from source

Two options; both produce `target/randomizer-plugin-*.jar`.

**With the Nix flake** (reproducible toolchain, also gives you a local test server):
```bash
git clone https://github.com/Nixotica/minecraft-drops-randomizer.git
cd minecraft-drops-randomizer
nix develop         # drops you into a shell with JDK 21 + Maven
mvn package         # build the plugin
# or:
nix run .#server    # builds, downloads Paper 1.21.4, launches a local test server on :25565
```

**With a system JDK 21 + Maven**:
```bash
git clone https://github.com/Nixotica/minecraft-drops-randomizer.git
cd minecraft-drops-randomizer
mvn package
```

## Commands

### Admin
| Command | Description |
| --- | --- |
| `/randomizer start` | Enable randomization. Generates mappings on first run. |
| `/randomizer stop` | Disable randomization; drops revert to vanilla immediately. |
| `/randomizer new` | Regenerate all mappings and clear discoveries + craft history. |
| `/randomizer status` | Show active state and edge counts. |

### Teams
| Command | Description |
| --- | --- |
| `/randomizer team create <name>` | Create a new team (alphanumeric / `-` / `_`, 1–32 chars). |
| `/randomizer team invite <player>` | Invite a player to your team. |
| `/randomizer team accept <name>` | Accept a pending invite. |
| `/randomizer team leave` | Leave your team. |
| `/randomizer team list` | List all teams. |

Players without a team get their own private discovery bucket automatically.

### Bookmarks
| Command | Description |
| --- | --- |
| `/bookmark` | Toggle-bookmark whatever is in your main hand. |
| `/bookmark list` | Show your current bookmarks. |
| `/bookmark clear` | Remove all bookmarks. |

When a bookmark is reachable from your currently-focused source (held or looked-at), the sidebar scoreboard shows the step-by-step path, tagged `[Drop]` / `[Craft]`.

## How it works

- Randomization keys on `(source, vanilla-drop-type)`. First time a specific pair is observed, the plugin claims the next target from a shuffled queue.
- Progression items sit at the front of the queue; restricted (Nether/End/hard mob) sources never consume progression items. See `progression-targets` and `progression-restricted-{blocks,entities}` in `config.yml` to customize.
- Craft edges in the path graph are per-recipe and per-team — a recipe unlocks as a traversable edge only after someone on the team actually uses it (workbench, inventory crafting, or any furnace family).

## Configuration

All settings live in `plugins/Randomizer/config.yml` and hot-reload on server restart. Notable keys:

- `action-bar-interval-ticks` — how often the UI refreshes (default: 5 ticks).
- `lookup-range` — crosshair ray-trace distance in blocks (default: 6).
- `progression-targets` — items that must remain reachable from common sources.
- `progression-restricted-blocks` / `progression-restricted-entities` — sources that never receive progression targets.
- `excluded-target-materials` — materials that never become a randomized target.

## Data files

The plugin writes four YAML files under `plugins/Randomizer/`:

- `mappings.yml` — the two target queues, cursors, and assigned `(source, drop) → target` edges.
- `discoveries.yml` — per-team set of observed drop triples.
- `bookmarks.yml` — per-player bookmark lists.
- `crafts.yml` — per-team recipe-usage set for graph traversal.
- `teams.yml` — team membership.
- `state.yml` — whether randomization is currently active.

`/randomizer new` regenerates `mappings.yml` and clears `discoveries.yml` + `crafts.yml`.
