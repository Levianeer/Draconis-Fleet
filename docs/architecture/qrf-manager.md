# QRF Manager System

## Overview

The Quick Reaction Force (QRF) system gives the Draconis Defence Alliance an active military presence rather than a passive garrison. Instead of fleets sitting in static orbit indefinitely, the QRF manager dynamically assigns orders based on real-time threat intelligence, DRACON alert level, and fleet health — turning `XLII_HighCommand`'s spawned fleets into a responsive combined-arms force.

## Files

| File | Role |
|---|---|
| `src/levianeer/draconis/data/campaign/econ/XLII_HighCommand.java` | Spawns QRF fleets via `RouteManager`; handles `returningPatrolValue` on fleet return |
| `src/levianeer/draconis/data/campaign/fleet/DraconisQRFManager.java` | Global `EveryFrameScript`; owns all assignment logic |

Registered in `XLII_ModPlugin.onGameLoad()` with the standard defensive-cleanup pattern (removes old instance before adding new one).

---

## Fleet Lifecycle

```
XLII_HighCommand.advance()
  → RouteManager.addRoute()                 spawns route every N days (scaled by DRACON level)

XLII_HighCommand.spawnFleet()
  → FleetFactoryV3.createFleet()            800 FP, FortySecond ships, DDA faction
  → fleet.getAI().addAssignment(ORBIT_AGGRESSIVE, 1d)   initial 1-day hold

DraconisQRFManager (every ~0.4 days)
  → processMarket()                         evaluates threats, assigns states

... fleet in service for up to 75 days or until damaged below 80% FP ...

QRFState.REFIT → GO_TO_LOCATION_AND_DESPAWN
  → XLII_HighCommand.reportFleetDespawnedToListener(REACHED_DESTINATION)
  → returningPatrolValue += fraction        accelerates next spawn
```

**Why RouteManager instead of manual spawning:** RouteManager handles fleet despawn lifecycle automatically. `shouldRepeat()` returns false, so each route is single-use. `spawnFP` in `PatrolFleetData` records the original fleet points at spawn for health-fraction calculations.

---

## State Machine

| State | Assignment | Trigger condition |
|---|---|---|
| `REFIT` | `GO_TO_LOCATION_AND_DESPAWN` → market | FP < 80% of spawn FP, OR fleet age ≥ 75 days |
| `DEFEND` | `ORBIT_AGGRESSIVE` → market | Any `MEMORY_KEY_RAIDER` fleet in system |
| `INTERCEPT` | `INTERCEPT` (30d) → fallback `ORBIT_AGGRESSIVE` | Assigned threat AND threat is in direct sensor range |
| `APPROACH` | `GO_TO_LOCATION` (30d) → fallback `ORBIT_AGGRESSIVE` | Assigned threat AND threat is outside direct sensor range |
| `PATROL` | `PATROL_SYSTEM` | No threat, DRACON level ≤ 2 |
| `IDLE` | `ORBIT_AGGRESSIVE` → spread across DDA/FortySecond planets | No threat, DRACON level > 2 |

Priority order (top wins): `REFIT > DEFEND > INTERCEPT/APPROACH > PATROL > IDLE`

**Why REFIT is highest priority:** A fleet below 80% FP contributes meaningfully less in combat. Sending it home immediately rather than piling it onto a defense keeps it from being destroyed outright, and restores it faster via the `returningPatrolValue` respawn acceleration.

**Why INTERCEPT vs APPROACH:** Base-game `INTERCEPT` requires the target to be within the assigning fleet's own sensor range — it does not pathfind toward unseen entities. `APPROACH` uses `GO_TO_LOCATION` to beeline toward the last known position. The next tick, once close enough, it transitions to `INTERCEPT`. This is checked per-fleet via `threat.isVisibleToSensorsOf(qrf)`.

---

## DATALINK — Shared Threat Awareness

Threats are tracked in `knownThreats: Map<String, ThreatEntry>` (fleet ID → entry).

**Detection:** Every tick, the manager builds a list of all DDA/FortySecond fleets in the system ("friendly sensor network"). A hostile fleet is added to `knownThreats` only if at least one friendly can detect it (`target.isVisibleToSensorsOf(friendly)`). This means threats spotted by any allied fleet are shared across all QRF fleets — DATALINK.

**Persistence:** Once a threat is in `knownThreats`, it stays there even when no friendly has eyes on it. `ticksUnseen` increments each tick the threat isn't detected; at 25 ticks (~10 days) the entry is evicted. This lets QRF fleets navigate to the last known position even after the spotting fleet dies or retreats.

**Eviction rules (immediate):**
- Threat left the system (`getContainingLocation() != loc`)
- Threat is despawning

**Why hostility is checked against both factions:** DDA (`XLII_draconis`) and the FortySecond (`XLII_fortysecond`) share the same enemies, but `isHostileTo()` is faction-specific. Checking only one could miss threats that are hostile to one but not the other due to edge cases.

---

## Threat Distribution (Team-Up)

When multiple threats exist and no raider is present, fleets are distributed greedily by strength:

```
threats: sorted descending by lastKnownStrength
qrfFleets: sorted descending by effectiveStrength

for each threat:
    covered = 0
    for each unassigned qrf fleet (strongest first):
        assign fleet to this threat
        covered += qrf.effectiveStrength
        if covered >= threat.lastKnownStrength: break
```

**Effect:** A single threat larger than any one QRF fleet pulls in multiple fleets until the combined strength covers it. Multiple moderate threats split the QRF proportionally. If total QRF strength < total threat strength, every fleet gets assigned to threats (strongest threats first).

Fleets not assigned to any threat fall through to `PATROL` or `IDLE`.

---

## Idle Spread

When fleets have no threat to respond to, they spread across DDA/FortySecond market planets in the system rather than stacking on the home market. `getOrbitCandidates()` builds a list: home market first, then other DDA/FortySecond markets in the same system. `findUnoccupiedOrbit()` assigns each fleet the first candidate not already occupied this tick, falling back to the home market if all candidates are taken.

**Why spread:** Avoids the visual absurdity of five capital ships orbiting the same planet, and provides light patrol coverage across the system.

---

## Assignment Cache & Stuck-Fleet Recovery

`lastAssignment: Map<Long, AssignmentRecord>` tracks what each fleet was last issued, keyed by route timestamp (a stable long unique per route). An assignment is only re-issued when the desired `AssignmentRecord(state, targetId)` differs from the cached one.

**Why cache:** Prevents spamming `clearAssignments()` + re-issue every 0.4 days when nothing changed. `INTERCEPT`/`APPROACH` in particular should not be interrupted mid-pursuit.

**Stuck-fleet recovery:** A `forceRefreshInterval` (4–6 days) periodically clears `lastAssignment` entirely, forcing full re-evaluation. This corrects fleets whose actual in-game assignment drifted from the cached state (e.g., after combat clears assignments).

---

## Fleet Count Scaling

`XLII_HighCommand.advance()` controls how many QRF fleets exist:
```java
int maxHeavy = 6 - getDraconLevel();
```
DRACON 1 → 5 fleets, DRACON 2 → 4, DRACON 3 → 3, DRACON 4 → 2, DRACON 5 → 1.

The QRF manager has no knowledge of this cap — it operates on whatever active fleets RouteManager reports.

---

## Tunable Constants

All in `DraconisQRFManager.java`:

| Constant | Value | Meaning |
|---|---|---|
| `THREAT_TTL_TICKS` | 25 | Ticks before unseen threat is forgotten (~10 days) |
| `REFIT_FP_THRESHOLD` | 0.8f | Fleet returns home when below 80% of spawn FP |
| `REFIT_CYCLE_DAYS` | 75f | Fleet returns home after 75 days regardless of health |
| `checkInterval` | 0.3–0.5 days | How often assignments are re-evaluated |
| `forceRefreshInterval` | 4–6 days | How often the assignment cache is hard-cleared |

Route lifetime (35–45 days) is set in `XLII_HighCommand.advance()` as the `RouteSegment` duration. The 75-day refit cycle deliberately exceeds this: RouteManager will force-despawn the fleet before the cycle fires if the fleet is still on an unfinished route. The cycle mainly catches fleets that somehow persist longer than expected.