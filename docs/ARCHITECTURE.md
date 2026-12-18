# Draconis Fleet — Architecture

Last updated: 2026-12-17 (Migrated to Forebase docs layout; completed storyline audit Phases 1–4 across `rules.csv`, companion CSVs, and campaign quests)

How the mod is put together. This file holds the shared tables, entry point lifecycle, package map, and one-line index of every system; each system's detail lives in its area doc under `docs/architecture/`. When a system lands or changes shape, update its area doc and its line here.

## Entry Point Lifecycle

`src/levianeer/draconis/XLII_ModPlugin.java` extends `BaseModPlugin`:

- `onApplicationLoad()` — reads settings toggles via `DraconisSettings`, detects optional mods (Nexerelin, LunaLib, Second-in-Command), registers LunaLib refit button when enabled.
- `onNewGame()` — runs world generation (`XLII_WorldGen`: Fafnir system, Office system, faction relations) unless Nexerelin random sector is active.
- `onGameLoad()` — cleans up stale script instances (`cleanupOldScripts()`), repairs save-migration state (`XLII_MirrorAssault.ensureRaidMarkets()`, `XLII_OfficeSystem.ensureBastionBeforeFinale()`), and registers campaign scripts and listeners.

**Critical patterns:**
- Always remove prior script instances in `onGameLoad()` before re-adding to prevent duplicate listeners across save reloads.
- Every intel class must follow the `addScript` + `endImmediately` expiry pattern (`docs/architecture/intel.md`) or timers will silently leak.
- Commenting standards live in `docs/architecture/comment-rules.md` (WHY not WHAT; no process history).

## Folders & Package Structure

| Path | Holds |
| --- | --- |
| `src/levianeer/draconis/XLII_ModPlugin.java` | Mod lifecycle, script cleanup/registration, LunaLib integration |
| `src/levianeer/draconis/DraconisSettings.java` | Settings facade (LunaLib first, `data/config/settings.json` fallback) |
| `src/levianeer/draconis/data/campaign/XLII_CampaignPlugin.java` | Campaign interaction hooks (Fafnir gate, Waste Not, Monroe exchange, Office/Longsight) |
| `src/levianeer/draconis/data/campaign/characters/` | Named character facades (`XLII_Characters`, August, Korrin, Ancker, Monroe) |
| `src/levianeer/draconis/data/campaign/companion/` | Korrin companion officer, topic queue, comment script, talk menu, contact intel |
| `src/levianeer/draconis/data/campaign/econ/` | `XLII_HighCommand` QRF fleet manager and market conditions (`DRACON`, `Longsight Optimization`) |
| `src/levianeer/draconis/data/campaign/events/` | Bar events (Fafnir access, AIO payment), assaults (`RingPortAssault`, `KoriStrike`, `MirrorAssault`), `SectorTourListener` |
| `src/levianeer/draconis/data/campaign/fleet/` | AI core fleet scaling |
| `src/levianeer/draconis/data/campaign/ids/` | Faction (`Factions.java`), fleet type (`FleetTypes.java`), and ID constants |
| `src/levianeer/draconis/data/campaign/intel/` | Quest & event intel (`fafnir/`, `blind_eye/`, `waste_not/`, `longsight/`, `longsight/crisis/`, `stellar_mirror/`, `aicore/`, `events/crisis/`, `specialforces/`) |
| `src/levianeer/draconis/data/campaign/rulecmd/` | `rules.csv` command plugins (`XLII_*`) |
| `src/levianeer/draconis/data/campaign/terrain/` | `XLII_RiftTerrainPlugin` (Fafnir hyperspace Rift terrain) |
| `src/levianeer/draconis/data/scripts/` | Combat & world scripts: `ai/`, `hullmods/`, `shipsystems/`, `skills/`, `weapons/`, `world/` |
| `data/campaign/rules.csv` | Main dialog script table (validate with `tools/py/csv_tool.py validate`) |
| `data/config/` | `settings.json`, `LunaSettings.csv`, `LunaSettingsConfig.json`, `korrin_topics.csv`, `korrin_idle_lines.csv`, Nexerelin faction config |
| `data/world/factions/` | `XLII_draconis.faction`, `XLII_fortysecond.faction`, `XLII_intelligence_office.faction`, `default_ship_roles.json` |
| `jars/Draconis.jar` | Compiled mod artifact built via IntelliJ IDEA |
| `tools/` | Local dev scripts (`py/csv_tool.py`, `py/fleet_roster.py`, `py/ship_balance_suite.py`, `java/KorrinTopicDrawCheck.java`) — gitignored |

## Systems Index

Read the relevant area doc before modifying a system.

### Storyline, Quests & Companion
| System | Area doc | Summary |
| --- | --- | --- |
| Storyline Overview | `docs/STORY.md` | Canonical 5-act arc (`Fafnir Access` → `Blind Eye` → `Chain of Custody` → `Waste Not` → `Shapes of Old` → `Uplink to God`), 4 endings, Stellar Mirror, and permanent lockouts |
| Fafnir Access | `docs/architecture/fafnir-access.md` | Hyperspace Rift gate, TT/Ring-Port/Brute Force/Commission access paths, unauthorized-entry intercepts |
| Blind Eye | `docs/architecture/blind-eye.md` | Act 1 Ring-Port infiltration/assault (`XLII_RingPortAssault`), external-capture & Stellar Mirror lockouts, Korrin signposting |
| Longsight Questline | `docs/architecture/longsight.md` | Acts 2–5 (`OfficeReferralMission`, `WasteNotMission`, `ShapesOfOldMission`, `LongsightQuestMission`), Watchdog grace period, Longsight Uplink |
| Uplink to God Endgame | `docs/architecture/uplink-to-god-endgame-redesign.md` | `XLII_KoriStrike` raid/Chamber/Battlegroup/August verdict flow, Burn the Machine epilogue, Office Takeover crisis (`XLII_LongsightCrisisManager`, `XLII_LongsightBastionIntel`) |
| Korrin Companion | `docs/architecture/korrin-companion.md` | Recruitable follower officer, Talk menu deck/redraw, `korrin_topics.csv` queue, forced leave triggers, mute toggle, contact intel |
| Lore Reference | `docs/lore/rag.md` | Faction history, Fafnir/Rift/Office/Forty-Second worldbuilding reference |

### Campaign Economy, Crises & Fleet AI
| System | Area doc | Summary |
| --- | --- | --- |
| Intel Expiry Pattern | `docs/architecture/intel.md` | Mandatory `addScript` + `endImmediately` pattern for all timed intel plugins |
| AIO Crisis | `docs/architecture/aio-crisis.md` | Colony crisis tracker (`DraconisAIOTracker`), AIO payment deal bar event, punitive expeditions, `DraconisArmamentsBonus` |
| AI Core Raids (Nexerelin) | `docs/architecture/ai-core-raids.md` | Nexerelin-gated AI core theft/raids, remnant expeditions, diplomacy strain |
| DRACON Condition | `docs/architecture/dracon-condition.md` | Readiness market condition (replaces Steel Curtain Monitor when Nexerelin is absent) |
| Longsight Optimization | `docs/architecture/longsight-optimization.md` | Monthly industry-improvement market condition rewarded for the Pristine Nanoforge |
| QRF Manager | `docs/architecture/qrf-manager.md` | `XLII_HighCommand` defensive quick-reaction fleet dispatch |

### Combat, Hullmods, Weapons & Skills
| System | Area doc | Summary |
| --- | --- | --- |
| Weapons & Combat | `docs/architecture/weapons-combat.md` | Custom weapon scripts, ship systems (`Salvo Bank`, `Strike Jammer`), combat mechanics |
| On-Hit Explosion FX | `docs/architecture/onhit-fx.md` | Layered blast and EMP arc weapon on-hit visual effects |
| Hullmod S-Mods | `docs/architecture/hullmod-smods.md` | S-mod bonuses and hull-size-tiered hullmod descriptions |
| Signals Aptitude | `docs/architecture/signals-aptitude.md` | Second-in-Command XO skill tree built around ECM and electronic warfare |

### Combat AI Reference & Tooling
| System | Area doc | Summary |
| --- | --- | --- |
| Comment Rules | `docs/architecture/comment-rules.md` | Hard keep/delete checklist for Java comments |
| Fleet Roster Poster | `docs/architecture/fleet-roster-poster.md` | `tools/py/fleet_roster.py` poster generator |
| Vanilla Admiral AI | `docs/architecture/admiral-ai.md` | Decompiled base-game `AdmiralAI` behavior and extraction notes |
| Vanilla Ship AI | `docs/architecture/ship-ai.md` | Decompiled `BasicShipAI` range, backing off, venting, and targeting behavior |
| Threat Faction AI | `docs/architecture/threat-faction-ai.md` | Reference notes on vanilla Threat combat AI behavior |
| Divisions Mod Review | `docs/architecture/divisions-mod-review.md` | Architectural reference notes from Divisions mod analysis |
| Draconis Commander (Removed) | `docs/architecture/draconis-commander.md` | Postmortem of third combat AI attempt (removed 2026-11-09; last code at `f695fed`) |
| FortySecond Combat AI Postmortem | `docs/architecture/combat-ai-postmortem.md` | Postmortem of attempts 1 & 2 (`docs/architecture/archive/` holds detailed working notes) |
