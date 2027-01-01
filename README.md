# NOVA Performance Engine

Paper 1.21.11 plugin (Java 21) for a single FFA PvP arena.

**Status:** the core logic is unit tested. The plugin has not yet been compiled against the real Paper API or run on a server. Treat the first build and first start as tests. No performance gain has been measured.

## What it does, and what it leaves alone

| Area | NOVA | Why |
|---|---|---|
| Spent arrows | Removes stuck, unpickable arrows | No combat effect |
| Dropped items | Opt-in removal of listed materials | Merging is already done by Paper |
| Arena chunks | Optional chunk tickets | Avoids reloads between fights |
| View/simulation distance | Opt-in lowering under load | Visible to players, so off by default |
| Combat | Counts hits and launches only | Changing it risks hit registration and knockback |
| Other plugins' tasks | Lists pending task counts | A plugin cannot safely alter them |
| Deep profiling | Use the bundled `/spark profiler` | No need to rebuild it |

The main server tick runs mostly on one thread, so 3 vCPU does not mean three times the tick budget. No plugin can guarantee 20 TPS.

Overlap to know about: Paper's `creative-arrow-despawn-rate` (paper-world config) can also shorten the life of unpickable arrows. NOVA adds a shorter age under load and a removal count. If Paper's setting is enough for you, set `arrows.cleanup: false`.

## Build

- Locally (JDK 21 and Gradle): `gradle build`. The JAR appears in `build/libs/`.
- GitHub: push this folder as a repository, open Actions, run **build**, download the artifact.

## Install

1. Back up the server.
2. Upload the JAR to `plugins/` and restart (do not use `/reload`).
3. Run `/nova status`.
4. For the arena, set `arena.world` and corners in `plugins/NovaPerformance/config.yml`, set `keep-loaded: true`, then `/nova reload`.

## Commands and permissions (all default to op; `nova.admin` grants all)

| Command | Permission | Effect |
|---|---|---|
| `/nova` | none | Help |
| `/nova status` | `nova.status` | TPS, MSPT, memory, counts, warnings |
| `/nova diagnose` | `nova.diagnose` | Status plus entity types and task counts |
| `/nova profile [10-600]` | `nova.profile` | Timed recording, saved as CSV |
| `/nova optimize` | `nova.optimize` | Runs cleanup rules now |
| `/nova reload` | `nova.reload` | Reloads config |

## Paper settings worth checking

Change one at a time and measure: `view-distance` and `simulation-distance` in `server.properties`; `merge-radius` and `entity-activation-range` in `spigot.yml`; arrow despawn rate in `spigot.yml`. In a dedicated arena world, turn mob spawning off with the game rule.

## First-run checks

1. The server starts with no NOVA errors.
2. Shoot an Infinity arrow into a wall: it disappears after about 20 to 25 s. A normal arrow and a thrown trident stay.
3. Bow, melee, knockback and potions behave as before.
4. With item cleanup on, a renamed or enchanted item is never removed.
5. `/nova reload` restores distances and re-applies arena tickets.

## Benchmarking

Compare three setups: **A** no NOVA, **B** NOVA with `arrows.cleanup: false` and `adaptive.enabled: false`, **C** NOVA configured as you want it. A to B is the plugin's overhead; B to C is the effect of the optimizations.

Use the same map, kits and Paper version. Restart before each run, warm up 5 minutes, then record 10 minutes. Repeat each run 3 times.

| Scenario | Players | Load |
|---|---|---|
| Melee | 10, 15, 20 | Everyone fighting |
| Projectiles | 10, 15, 20 | Bows with Infinity, snowballs |
| Items | 20 | Repeated deaths with full kits |
| Rounds | 20 | Repeated fight and respawn cycles |
| Soak | 10+ | 3 hours or more |

Record in every setup with `/spark profiler start --timeout 600`, plus `/spark health` for TPS, MSPT, CPU and memory. That measures A, B and C the same way. In B and C, `/nova profile 600` also gives average, p95 and p99 MSPT and a CSV.
