# Vanilla admiral AI (`com.fs.starfarer.combat.ai.admiral`)

Extracted 2026-10-19 because the measured baseline — no controller at all — beat every
configuration of `TaskForceAI` by a factor of ~22 (exchange ratio 5.95 vs 0.11–0.27). The
question this answers is *what the vanilla admiral actually does*, so the doctrine controller can
stop competing with it and start augmenting it.

## Where it is, and how to regenerate

The admiral package is one of the few in `starfarer_obf.jar` that kept its real class names. It is
NOT in `src/starfarer.api/` — only `ThreatCombatStrategyAI` and `DwellerCombatStrategyAI` ship
there, which is why the Threat AI was the only readable reference for so long.

Decompiled output lives **outside this repo** at `<game root>/decompiled-admiral/` (game code; not
redistributable, do not copy into the mod). To regenerate:

```sh
# 1. The obfuscator emits class names longer than the filesystem's filename limit, so never
#    `unzip` the whole jar - repack only the admiral package in memory.
python3 - <<'PY'
import zipfile
z = zipfile.ZipFile('starfarer_obf.jar')
keep = [n for n in z.namelist() if n.startswith('com/fs/starfarer/combat/ai/admiral/')]
out = zipfile.ZipFile('admiral.jar','w')
for n in keep: out.writestr(n, z.read(n))
out.close()
PY

# 2. IntelliJ's bundled Fernflower. Needs the JetBrains runtime - it is compiled for class file
#    version 69 (Java 25), so the game's Azul JDK 17 cannot load it.
/usr/share/idea/jbr/bin/java \
  -cp /usr/share/idea/plugins/java-decompiler/lib/java-decompiler.jar \
  org.jetbrains.java.decompiler.main.decompiler.ConsoleDecompiler -dgs=1 admiral.jar outdir
```

Method and field names are obfuscated to unicode lookalikes (`Ô00000`, `õO0000`, `ÕÒ0000`) and
some classes are named after Java keywords (`new.java`, `return.java`, `class`), which Fernflower
mangles into things like `class_super`. The mapping below was recovered by reading call sites.

## Structure

`AdmiralAI implements AdmiralAIPlugin` picks one strategy by `FleetGoal`:

| condition | strategy |
|---|---|
| our goal is ESCAPE | `E` |
| enemy goal is ESCAPE | `O0OO` |
| otherwise (normal battle) | **`new extends BaseBattleStrategy`** |

`new` is constructed with `Math.random() > 0.25F` — a **random 75/25 aggression flag**, fixed for
the battle. `BaseBattleStrategy`'s constructor adds more per-battle randomness: a 50/50 coin flip,
and timers at 20–40s, 30–60s, 30–60s and 300–400s.

Three `IntervalTracker`s each fire a different pass, all randomised ±25% around
`strategy.o00000()` = **5.0 seconds** (so 3.75–6.25s):

| tracker | calls | in `new` |
|---|---|---|
| 1 | `strategy.new()` | the main pass |
| 2 | `strategy.class()` | **empty - does nothing** |
| 3 | `strategy.Ó00000()` | strength-ratio pass |

`setNoOrders(true)` gates **only** those three passes and `preCombat`. The per-frame
`strategy.o00000(amount)` always runs, and deployment is advanced every frame through the `G`
helper - which is why ships kept deploying in waves in every test even with orders suppressed.

## Name mapping (recovered)

| obfuscated | meaning |
|---|---|
| `õO0000()` | **"there are no battle objectives"** (note the inversion) |
| `õ00000()` | rally point: map-centre X, **our own map edge** Y - not fleet centre of mass |
| `while()` | "we have a station to defend" (`getBiggestStation() != null`) |
| `ÖO0000()` | `getCommandPointsLeft()` |
| `ÔO0000()` | `orderFullRetreat()` (guarded by `isPreventFullRetreat`) |
| `o00000(boolean)` | `orderSearchAndDestroy()` + `setFullAssault(arg)` |
| `class(float)` | the assault-timer pass |
| `Ó00000(float)` | the retreat-evaluation pass |
| `Ô00000(float)` | the escort-assignment pass |
| `this.Object` | countdown to the search-and-destroy decision |

## What it actually does in an objective-less equal-points battle

This is our exact SIM test condition: no objectives, no stations, normal `FleetGoal`. Most of the
admiral's logic is gated off, and what remains is very small.

1. **Deploy**, every frame, via `G`.
2. `class(1.0F)`: because `õO0000()` is true (no objectives), `this.Object` is reset once to
   **40–60 seconds** rather than its initial 300–400. When it expires:
   ```java
   orderSearchAndDestroy();
   setFullAssault(ourDeployedStrength >= theirDeployedStrength * 2.0F + margin);
   ```
3. `Ó00000(0.5F)`: retreat evaluation only, gated on a 30–60s warmup. Pulls out when
   `ourTotalStrength <= theirDeployedStrength * 1.5F` and the fleet can actually escape (checks CR
   against the critical-malfunction threshold and the enemy's best top speed).
4. `Ô00000(0.67F)`: the **only** per-ship order pass. Gated on `getCommandPointsLeft() > 0` and on
   `theirDeployedStrength > ourDeployedStrength * 0.67F`, or a flat 5% random roll per pass. Issues
   `LIGHT_ESCORT` / `DESTROYER_ESCORT` tying frigates, destroyers and fighter wings to capitals and
   cruisers, capped by count.
5. Once `isOrderedSND()` is set, the main pass's whole body is skipped - the admiral stops.

Everything else in `BaseBattleStrategy` - `ASSAULT`, `DEFEND`, `PATROL`, `CAPTURE`, `CONTROL`,
`HARASS`, `ENGAGE`, `AVOID`, `INTERCEPT`, `CARRIER_GROUP`, `RALLY_TASK_FORCE`, `CIVILIAN_CRAFT` -
is reachable only from the objective blocks or the station-defence path. In a SIM mirror **none of
it fires**.

The measured baseline agrees exactly: every hull recorded `NONE` for all 448 ticks. Zero per-ship
assignments all battle. `orderSearchAndDestroy` is a task-manager mode, not an assignment, so it
never appears as an order on a hull.

## Consequences for the doctrine controller

- **Cadence.** The admiral re-decides every ~5s with three staggered, randomised trackers.
  `TaskForceAI` ticks at ~1s, so it issues orders roughly 5x as often.
- **Command points are load-bearing.** The admiral's only per-ship order pass is gated on having
  command points left, which caps how much it can micromanage. `TaskForceAI.java:720` grants itself
  `1_000_000_000`, removing that cap entirely.
- **It does almost nothing on purpose.** In this matchup the winning policy is deploy, wait 40–60s,
  flip search-and-destroy, add a couple of escorts, and otherwise leave the ship AI alone. Hull
  survival in the baseline (0.40–1.00 final hull) against every controller run (0.03–0.19) is the
  cost of overriding per-hull autonomy with forcibly-obeyed position orders.
- **`CARRIER_GROUP` exists** as a task type (`BaseBattleStrategy:499`) and the vanilla admiral never
  reaches it in these conditions. It has not been tested by this project and is the most obvious
  unexplored lever for carrier doctrine.
- The admiral deliberately randomises aggression 75/25 and four timers per battle, so **single-run
  comparisons against it are noisy by construction**. Baseline needs repeating before 5.95 is
  treated as the yardstick.
