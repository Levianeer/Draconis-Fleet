# TaskForceAI rewrite plan (post-admiral-extraction)

Written 2026-10-19, after `docs/architecture/admiral-ai.md` established what the vanilla admiral
actually does. Read that first. `docs/architecture/carrier-doctrine.md` holds the full iteration
history and the measurements cited here.

## The one sentence version

Every measurement says the vanilla admiral wins this matchup by doing almost nothing, and that each
layer we add makes things worse. So the controller stops being a replacement for the admiral and
becomes a single additive intervention on top of it: concentrate the air group, and nothing else.

## Measurements this plan is built on

| config | exchange ratio | final hull levels |
|---|---|---|
| **no controller (vanilla admiral)** | **5.95 (WIN)** | 0.40 - 1.00 |
| TaskForce, free hulls, no pullback | 0.27 | 0.03 - 0.19 |
| TaskForce, stationed | 0.19 | ~0.01 - 0.19 |
| TaskForce, free hulls, pullback live | 0.17 | 0.03 - 0.19 |
| TaskForce, stationed | 0.11 | 0.02 - 0.19 |

All n=1 or n=2. The admiral randomises a 75/25 aggression flag and four timers per battle, so
**the baseline must be re-run (n>=3) before 5.95 is treated as the yardstick.** That is step 0.

Mechanisms identified, each measured rather than reasoned:

1. `RALLY_CIVILIAN` is forcibly obeyed, so a hull holding one cannot back off to vent or disengage
   on its own judgement. Every controller run had hulls at 0.97-1.00 flux and near-zero hull; the
   baseline had the same flux but 0.40-1.00 hull. We were overriding per-hull self-preservation.
2. We tick at ~1s. The admiral re-decides every 3.75-6.25s across three staggered trackers, one of
   which is empty.
3. `TaskForceAI:720` grants itself 1e9 command points. The admiral's only per-ship order pass is
   gated on `getCommandPointsLeft() > 0`. That cap is load-bearing and we deleted it.
4. `setShipTarget` does not steer wings: 19/15/32/18% across four runs against a ~20% chance floor.
   Only a STRIKE assignment **on the carrier** steers them (53%).
5. The press deadlocked on requiring an already-damaged target (fixed, `pickStrikeTarget`).
6. `XLII_ESW_SuiteStats` injected a roaming DEFEND for the AI side only, contaminating every
   measurement taken before 256eebf (fixed at source).

## Feasibility, checked against the API

| lever | available? |
|---|---|
| `orderSearchAndDestroy()` fleet-wide | yes - and documented as "cancels all assignments. New assignments can still be created" |
| `orderSearchAndDestroy(member, useCommandPoint)` | yes - **per-hull**, and not a position order |
| `setFullAssault(boolean)` / `isFullAssault()` | yes |
| `getCommandPointsLeft()` / `getCommandPointsStat()` | yes |
| `orderFullRetreat()` / `setPreventFullRetreat()` | yes |
| STRIKE on a carrier | yes (the only working wing-steering mechanism) |
| **`CARRIER_GROUP`** | **NO** - engine-internal `CombatTask.CombatTaskType` only, absent from the public `CombatAssignmentType`. An earlier note called this the most promising unexplored lever; that was wrong. |
| `computeDeployedStrength()` / `computeReserveStrength()` | **NO** - not on `CombatFleetManagerAPI`. The admiral's `>= 2x` test can only be approximated from DP sums and `Misc.getShipWeight`. |
| `isOrderedSND()` | NO - internal only. `isFullAssault()` is the nearest readable proxy. |

Also note the public escort names differ from the internal ones: API `MEDIUM_ESCORT`/`HEAVY_ESCORT`
correspond to internal `DESTROYER_ESCORT`/`FULL_ESCORT`.

## The central reversal

**Stop calling `setNoOrders(true)`.**

This reverses an explicit early decision ("Agreed on recommendation for setNoOrders(true) too"),
which was made before we knew the admiral outperforms us 22:1. It needs sign-off because it is the
hinge of the whole plan.

Two facts make augmentation viable rather than merely preferable:

- With the admiral running and search-and-destroy set, **carriers hold no assignment at all** - the
  baseline per-ship record is `NONE` for all 448 ticks. So a STRIKE assignment on a carrier
  displaces nothing. The cost we measured for STRIKE (carriers abandoning position) was measured
  against a stationed baseline that will no longer exist.
- Measured carrier drift under STRIKE (1168) was *no worse* than under a station order (1290), so
  the hull movement STRIKE induces is modest.

## Target architecture

Three layers, in strict order of how much they have earned their place.

### Layer 0 - the admiral, untouched
Do not suppress it. It deploys (it already does so every frame regardless of `noOrders`), evaluates
retreat with checks we cannot replicate from the API, sets search-and-destroy after 40-60s in an
objective-less battle, and issues a couple of escorts. All of that is better than what we built.

### Layer 1 - air group concentration (the entire value proposition)
The one thing vanilla provably cannot do: mass every wing on one target and hold it until that
target dies.

- One strike target at a time, chosen by `scoreStrikeCandidate` (keep it; it is sound).
- **Hold until dead, hulked, or out of wing reach.** Current `STRIKE_SWITCH_MARGIN = 1.25` is far
  too permissive: 10-14 target changes per battle, and three to six targets per battle finishing at
  1.00 hull. Diluted damage is why 2440 wing-ticks produced 6 enemy DP in one run.
- STRIKE goes on the **carrier**, reapplied every frame (the legacy `reapplyActiveStrikeOrders`
  precedent, already ported and still correct).
- **Respect command points.** Pass `useCommandPoint = false` and tolerate refusals; never modify
  `getCommandPointsStat()`. If the grant is needed at all, it must be a small fixed budget, never 1e9.
- Decision cadence ~5s with +/-25% randomisation, matching the admiral. Keep the per-frame reapply
  separate from the decision tick - that distinction is already correct in the current code.

### Layer 2 - exception-only, and only if Layer 1 measures well
Nothing here is justified yet. Candidates, in order:
- Per-hull `orderSearchAndDestroy(member, false)` to *free* a hull the admiral has tied into an
  escort that is no longer useful. This is the opposite of pinning and costs no position order.
- A single hull-level retreat for a hull below some threshold. Note the baseline already preserved
  hulls at 0.40-1.00 without any such layer, so this may be pure overhead. Do not add it on
  intuition; add it only if the per-ship record shows avoidable losses.

## What gets deleted

From `TaskForceAI` (currently 2012 lines; target ~300):

- the `DEFEND` line (`updateDefendLine`, `holdWaypoint`, `mainDefend1/2`, `coverUnassigned`,
  `assignToNearerWaypoint`)
- carrier stations (`updateCarriers`, `holdCarrierStation`, `carrierStations`, `idealSlot`,
  `carrierStationDistance`, `CARRIER_SPACING`, `CARRIER_STATION_*`, `LINE_*`, `ANCHOR_*`)
- the formation leash and the stress pullback (`updateFormationLeash`, `updateStressPullback`,
  `strayed`, `recallDwell`, `FORMATION_*`, `RECALL_*`, `CARRIER_STRESS_SETBACK`)
- escorts (`updateEscorts`, `escortAssignments`) - the admiral does this, gated on command points
- the press detachment (`updatePush`, `pushGroup`, `pushTarget`, `PUSH_*`) - its only remaining job
  was to gate the strike, which Layer 1 now does unconditionally
- objectives (`updateObjectives`, `wantsToControl`, `CAPTURE_ALL_SECONDS`) - the admiral does this,
  and our SIM tests have none anyway
- the anchor/axis/perp geometry and `getAnchor`, `getEnemyCenterOfMass` except what scoring needs
- the `freeHulls` toggle, which becomes the only behaviour
- the 1e9 command point grant

Keep: `pickStrikeTarget`, `scoreStrikeCandidate`, `reapplyStrikeOrders`, `wingReach`,
`decksInReach`, `nearestDeckDistance`, `updateDeckReadiness` (wave regrouping is carrier-specific
and cheap), the gate (`findGateFailure`), `TaskForceBattleLog`, `TaskForceDebugOverlay`.

`updateDeckReadiness` is the one survivor worth re-justifying: it pulls a deck's wings back to
re-form a wave rather than trickling them in, which directly addresses the "reinforced by a trickle
of fighters 1 by 1" report. It is not a position order and does not touch the assignment slot.

## What legacy CarrierDoctrineAI stays for

Unchanged, as the fallback behind `draconisCarrierDoctrineTaskForce` and as a reference for:
- the carrier-STRIKE-steers-wings finding and the per-frame reapply precedent (citing Diable
  Avionics' `DALastLineOpeningEscortPlugin` and UAF's `uaf_linkedHangar`)
- the M1-M18 record of what was tried and what failed

It is not a model for the new architecture - it is also a replacement-style controller, and its
recorded result was 1 win / 6 losses.

## Order of work

1. **Re-baseline, n>=3.** `draconisCarrierDoctrineEnabled: false`. Establishes the yardstick and its
   variance. Nothing else is meaningful until this exists.
2. Drop `setNoOrders(true)`; delete the list above; implement Layer 1. Measure n>=3.
3. Only if step 2 beats the baseline median, consider Layer 2 - one candidate at a time, n>=3 each.

## Acceptance criterion, stated in advance

`TaskForceAI` must beat the **baseline median** exchange ratio, not merely improve on its own past
numbers. Every historical configuration improved on some earlier configuration while remaining far
worse than doing nothing; comparing against our own past is how that went unnoticed for so long.

If Layer 1 cannot beat the baseline, the correct outcome is that the controller ships disabled by
default and the mod is straightforwardly better for it. That is a real result, not a failure - the
FortySecond fleet gets dramatically stronger either way.

---

## Status

**Step 2 implemented** (2026-10-19). `setNoOrders(true)` dropped with sign-off; Layer 0 + Layer 1
are in. `TaskForceAI` went 2012 -> 673 lines, `TaskForceBattleLog` 580 -> 490,
`TaskForceDebugOverlay` 225 -> 150. Build clean.

Deleted as planned: the DEFEND line, carrier stations, formation leash, stress pullback, escorts,
press detachment, objectives, anchor/axis geometry, `clearTasks()`, `setNoOrders(true)`, the 1e9
command point grant, and the `freeHulls` / `Trace` settings keys. Legacy `CarrierDoctrineAI` is
untouched apart from its one-line `implements DoctrineController`.

Two deviations from the plan, both deliberate:

- The plan said ~300 lines. The result is 673, of which roughly half is the justification comments
  carrying the measurements forward. Code volume is close to the target.
- `TaskForceBattleLog.tick()` was cut from 35 parameters to 18 rather than left alone. Most of its
  parameters described deleted mechanisms, and passing zeros would have printed `station 0..0` and
  `separation 0..0` as if they had been measured. This also discharges the long-owed signature
  refactor.

Still open, unchanged: **step 1 has not been done.** The baseline is still n=1. The next runs should
re-baseline with `draconisCarrierDoctrineEnabled: false` (already set) before `TaskForceAI` is
measured against it.

## Baseline, n=2

| run | outcome | ratio | our DP lost | enemy DP lost |
|---|---|---|---|---|
| 213636 | WIN | 5.95 | 40 | 238 |
| 222344 | **LOSS** | **0.49** | 235 (wiped) | 115 |

The variance warning was not theoretical. One win, one total loss, from the same no-controller
configuration - consistent with the admiral's 75/25 random aggression flag and four randomised
timers. **The "22x" framing taken from the single first run is not supportable.**

What survives the correction: the worse of the two baselines (0.49) still beats the best
`TaskForceAI` configuration ever recorded (0.27). Baseline > controller on both samples, but the
honest margin is ~1.8x against the weaker baseline, not 22x. n>=3 is still needed, and the spread
means the median may move a lot.

### Instrumentation bug found in this run

`shipRecords` was keyed by **ship name**, and the simulator does not give ships unique names - two
hulls of the same class arrive as the same `SIM <name>`. Sister ships merged into one record and
their tick counts added, producing `NONE:734` in a 446-tick battle. Now keyed by ship identity.
**Every per-ship record taken before this fix may have conflated two hulls**, which affects the
"one untouched hull contributing nothing" observation repeatedly noted (Everest, Seattle,
Armageddon's Edge) - that may have been two hulls' data in one row.

Also fixed: `fate` defaulted to `alive` and nothing ever overwrote it for a destroyed hull, because
a destroyed ship stops appearing in `engine.getShips()` so the tracking loop can never observe its
death. Run 222344 printed seven `alive` hulls beside `survivors none`. Fate is now resolved at write
time from `isAlive()`/`isHulk()`.

## Baseline yardstick, n=4 (established)

| run | outcome | ratio | our DP lost | enemy DP lost |
|---|---|---|---|---|
| 213636 | WIN | 5.95 | 40 | 238 |
| 222344 | LOSS | 0.49 | 235 (wiped) | 115 |
| 223346 | **WIN** | **perfect** | **0** | 237 (enemy wiped) |
| 223740 | WIN | 1.72 | 132 | 227 |

**3 wins / 1 loss = 75% winrate.** Exchange ratio median ~1.7 counting only the three defined
values, ~3.8 if the flawless run is ranked highest. Worst observed baseline (0.49, the one loss)
still beats the best `TaskForceAI` configuration ever recorded (0.27), and no controller run has
ever produced a WIN.

### This resets the target

The stated design goal was ">70% winrate, floor 60%". **The baseline already delivers 75% by doing
nothing.** So the bar for `TaskForceAI` is not "reach 70%" - it is "beat 75% and a ~1.7 median
exchange ratio". Any version that cannot is strictly worse than shipping the controller disabled.

### Hull survival, the clearest single contrast

Run 223346, all ten hulls alive at the end: 0.76, 0.66, 0.88, 0.70, 0.54, 0.68, 0.40, 0.56, 0.84,
0.69 final hull. Every `TaskForceAI` run: 0.03 - 0.19. The admiral's hulls finish fights intact
because nothing forces them to hold a position while overloaded.

### Test harness (corrected)

An earlier version of this section called the opposing side "player-controlled" and treated human
play as a major confound. That was wrong. The author picks **a single frigate as their flagship,
specifically to minimise their own effect on the result, and then hands it to the AI.** So both
sides are AI-driven: ours by the vanilla admiral (or this controller), theirs by the vanilla admiral
plus one AI-flown frigate.

That makes the yardstick much stronger than it was described as being. The 12x spread between
baseline run 1 (5.95) and run 2 (0.49) is not human variability - it is the admiral's own
randomisation (a 75/25 aggression flag plus four randomised timers, see admiral-ai.md), which is
exactly the reason n>=3 was required.

### Fixed in this pass

A flawless win printed `ratio=-1.00` from the old divide-by-zero sentinel - reading as an error, and
averaging as a negative, so the single best possible result would have dragged a test series median
downward. `ratio` is now text: a number, `perfect` (nothing lost, something killed), or `n/a`. Any
series parser keying on `ratio=` must handle those two words.

## TaskForceAI, n=4 (Layer 0 + Layer 1)

| run | outcome | ratio | wings on target |
|---|---|---|---|
| 225352 | INCONCLUSIVE | 0.13 | 54% |
| 225533 | INCONCLUSIVE | 0.24 | 38% |
| 225800 | **WIN** | **2.50** | 33% |
| 230119 | INCONCLUSIVE | 0.32 | 22% |

Median 0.28, one win in four, against a baseline of 75% wins and ~1.7 median. Still clearly worse
than no controller - but the first WIN this project has ever recorded, and the enemy fleet was wiped
(240 -> 0) in it.

Settled by these runs:

- **Command points are a non-issue.** `refused=0` in all four and `cp=5..9` throughout: we are never
  declined, and the admiral's escort pass is never starved. The decision to stop granting 1e9 and to
  pass `useCommandPoint = false` everywhere is validated.
- **Wing steering is ~35%, not 53%.** 704 of 2010 wing-ticks on target. The 53% figure came from a
  single run of 78 wing-ticks and was optimistic. Carrier-STRIKE steers wings partially, against a
  ~20% chance floor.
- **Steering does not predict the result.** 54% -> ratio 0.13; 33% -> ratio 2.50. The best battle had
  nearly the worst steering. This undercuts the premise behind Layer 1 and is the most important
  open problem: concentration may not be the lever.

### The frigate problem

In seven of the eight battles where the opposing side's lone non-`SIM` hull became the strike target,
it finished at **exactly** the hull it started with (1.00 -> 1.00). It is an AI-flown **frigate**.

First explanation was "a well-flown shielded hull fighters cannot crack" - wrong, and corrected: the
hull is AI-flown and a frigate is the lightest thing on the field. The actual cause is that strike
craft chasing something faster than they are never complete an attack run, compounded by
`STRIKE_PROXIMITY_WEIGHT = 700` outweighing `STRIKE_SIZE_WEIGHT = 300` by more than two to one, so
the nearest hull won the whole air group almost regardless of what it was.

Three changes, all keyed on observed behaviour rather than on who is flying what:

1. **Futility release** - hold a target, but drop it and bench it for 45s if 20s pass without taking
   5% hull off it. Reported as `futile=N`. Covers anything fighters cannot crack, not just frigates.
2. `STRIKE_PROXIMITY_WEIGHT` 700 -> 250, so proximity is a tiebreaker between worthwhile targets
   rather than a reason to pick one.
3. **Speed penalty** (`STRIKE_SPEED_PENALTY = 1200`) scaled by how much faster the target is than the
   air group's slowest live wing.

### Two more instrumentation fixes

- `fate` reported withdrawals as `destroyed`: a retreating hull leaves the engine, after which
  `isAlive()` reads false, and liveness was checked before the last observed state. One run reported
  nine destroyed hulls in a battle that lost eight of twenty-six, including hulls last seen at 0.84
  hull. Last observed state now wins.
- **The 5s decision cadence silently cut the recorder's resolution fivefold** - a 280s battle logged
  55 samples where a baseline battle logged 450, so "orders held in N ticks" and "idle N of M ticks"
  were no longer comparable between controller and baseline records. The recorder now samples on its
  own ~1s interval; decision rate and measurement rate are independent concerns.
