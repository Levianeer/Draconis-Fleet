# Vanilla ship AI (what `BasicShipAI` actually does)

Extracted 2026-10-31 for the per-ship pivot (see the end of `adaptive-admiral.md`). Read-only
research; nothing here is built.

## Extraction

Same method as `admiral-ai.md`, but the whole `com/fs/starfarer/combat/ai/` tree minus `admiral/`
(194 classes -> 124 files). Repack in memory, decompile with Fernflower, then extract with names
over 200 characters shortened (the obfuscator emits ~260-character class names). In this sandbox
the JetBrains runtime is at `/run/host/usr/share/idea/jbr/bin/java` and the decompiler at
`/run/host/usr/share/idea/plugins/java-decompiler/lib/java-decompiler.jar`. Output goes to the
session scratchpad only - game code, not for the repo. Names are obfuscated; the roles below were
recovered from call sites.

| file | role |
|---|---|
| `BasicShipAI` | maneuver choice: target, engagement range, escort, back off, strafe |
| `A` | flux manager: venting, `BACK_OFF` on sustained high flux, `SAFE_VENT` |
| `L` | shield manager (and venting for phase ships only) |
| `O0OO` | threat evaluator (`threatEvalAI` / `getEval()`): danger level, biggest threat, threat range |
| `E` | carrier fighter controller (see `adaptive-admiral.md`, force-target section) |
| `while` | static helpers: personality lookup (honours `personalityOverride`), order-type checks |
| `movement/maneuvers/*` | the maneuvers themselves (`StrafeTargetManeuverV2`, `RetreatManeuver`, ...) |

## Engagement range - the core of "aggression timing" (`BasicShipAI` ~960-1110)

Each evaluation picks a desired range to its target, then a strafe/approach maneuver at that range.

- **Commit mode** (`var23` = full assault, or holding an INTERCEPT order, or a STRIKE order on a
  non-carrier, or **reckless**): closes in to about 0.7 x attack range and **skips the danger
  checks** that would otherwise make it keep its distance. Aggressive also closes in.
- **Harass mode** (cautious or timid, against a target its own size or bigger): holds at the
  **enemy's threat range + 50-200**, darting in only when the target faces away. This is the
  "hangs at max range" behaviour, by design.
- Steady, cautious and timid with longer-ranged weapons prefer their longest range.
- **Openings**: closes to short range only when **its own current target** is overloaded or
  venting **with more than 5s left**, or when its own flux is below 0.7 and it has more flux
  available than the target or the target is above 0.8 flux. Shorter overloads are ignored, and an
  opening on any other ship is never seen.
- **Flux back-off**: own flux above 0.7 and (less flux available than the target, or a smaller
  hull) and the target not overloaded -> strafe at the desired range.
- Danger (`getEval()`) or enemies behind -> keep current distance (`var64`), except in commit mode.
- `BACK_OFF` flag -> back away to the desired range (`var155`).

## Self-preservation

- **No hull-based disengage.** `hullLevel < 0.25` is computed (`var34`, line 994) and never used.
  Nothing in maneuver choice reacts to hull loss directly.
- **`BACK_OFF` comes from flux only**: the flux manager (`A`, ~line 395) sets it once flux has
  been above 0.7 for a random 4-10s and hard flux is above 0.5. The shield manager (`L`) sets it
  briefly in a few shield situations; `oOoO` when hard flux is high against a bigger target.
- **Ships never retreat on their own.** `isRetreating` only comes from orders (the admiral's
  `orderRetreat`, full retreat). The ship AI's only way out of a losing fight is backing off to
  threat range - which it does late (flux-gated, 4-10s delay) and never for hull.
- **Venting** (`A`): vents when its estimate of time safe from danger exceeds vent time, no PD or
  essential weapon needs the flux, and the system is not mid-use. Sets `SAFE_VENT`, and
  `DO_NOT_BACK_OFF` for short vents. Honours `DO_NOT_VENT`.

## Targeting - "doesn't focus together"

Per ship and local: order target if any, otherwise the nearest/best target in its own range by
helper scoring. **`setTargetOverride` is honoured** (lines 814-920: a valid override becomes a
forced target), and **cleared after every evaluation** (line 929), so it must be re-sent each
time. It is a public API method (`ShipAIPlugin.setTargetOverride`). Solar Tail's escorts used it.
**It is only read inside `pickManeuver()`**, which runs when the current maneuver's timer expires
(`setManeuver(m, d)`, d mostly 2-5s, +-0.5s jitter), so an override waits up to that long. Public
`cancelCurrentManeuver()` calls `pickManeuver()` at once. An assignment maneuver (`var99.new`) still
wins: the override sets the target, then the assignment's maneuver is used.

## Levers this gives a per-ship layer

| failure | vanilla cause | candidate lever |
|---|---|---|
| stays when losing | no hull-based disengage; back-off is flux-only and delayed | set `BACK_OFF` ourselves from hull loss / losing race; personality to timid faster |
| backs off too late | 4-10s flux delay; hull ignored | same, triggered early from observed time-to-death |
| misses openings | only its own target, only overloads with >5s left | `setTargetOverride` onto an overloaded/venting enemy in range; brief commit (aggressive/reckless) |
| pushes at bad times | reckless and INTERCEPT/STRIKE orders skip the danger checks | keep hulls off reckless unless the opening is real (the slide's gate); avoid commit orders |
| hangs at max range | cautious/timid harass mode holds at enemy threat range | personality: steady or aggressive when winning; harass only when losing |
| doesn't focus together | targets chosen per ship, locally | shared `setTargetOverride` on the target that is breaking |

Unverified: where `DO_NOT_BACK_OFF` is read. It is set by the flux and shield managers but no
reader turned up in `combat/ai`.

## Failure measures (step 2, 2026-10-31)

`ShipBehaviourLog` (constructed by `DraconisAdmiralAI`, observation only) logs one
`DraconisAdmiral,ship,...` row per of our hulls per second - hull, flux, hard flux, overloaded or
venting, vanilla's `BACK_OFF` flag, gun range (longest non-missile), its target (`MANEUVER_TARGET`,
else ship target) with distance/flux/hull/overload, nearest enemy distance, enemies and allies within
2000, and the nearest overloaded-or-venting enemy inside gun range - plus a `shipDeath` line. All
distances edge to edge. Header line `DraconisAdmiral,shipHeader`.

Measures are computed offline by an analysis script (session scratchpad, `failures.py`) so the
thresholds can be tuned without a rebuild. Definitions, 5s lookback:

| failure | measure |
|---|---|
| stays when losing | losing second = hull fell >= 2% over 5s; *staying* = nearest-enemy distance not up by > 100 and no `BACK_OFF`. Share of losing seconds; per death, staying seconds in its last 30s |
| backs off late | hull level at the first `BACK_OFF` after the hull started taking damage; per death, first `BACK_OFF` hull or "never" |
| misses openings | seconds with an overloaded/venting enemy inside gun range; share where that enemy is the hull's target |
| pushes at bad times | seconds closing (nearest enemy down > 100 over 5s) with flux > 0.7 or more enemies than allies within 2000, while not overloaded |
| hangs at max range | target seconds at 0.85-1.10x gun range with own flux < 0.4 (not using its capacity) |
| doesn't focus together | per second with 2+ hulls targeting, share of them on the most-shared target |

Baseline should run with `draconisAdmiralActs` false, so the slide does not change personalities and
the rows show vanilla ship AI alone.

## Baseline (step 3, 2026-10-31): vanilla ship AI, `draconisAdmiralActs` false, 3 SIM battles

10 hulls a battle, 16 deaths, exchange ratios 1.60 / 1.89 / 1.85 (fighters counted).

| failure | b1 | b2 | b3 | read |
|---|---|---|---|---|
| stays when losing (share of losing seconds) | 45% | 47% | 46% | real; concentrated in outnumbered small hulls |
| backs off late (median hull at first `BACK_OFF`) | 0.93 | 0.68 | 0.86 | not as stated: it starts early but does not keep it up |
| misses openings (openings not targeted) | 29% | 34% | 61% | real; 100-140 opening-seconds a battle |
| pushes at bad times (share of closing seconds) | 14% | 16% | 21% | moderate |
| hangs at max range (share of target seconds) | 10% | 11% | 10% | minor under this definition |
| focus (share on most-shared target) | 0.60 | 0.65 | 0.63 | unclear - measured fleet-wide, not per local fight |

Deaths: 5 frigates, 6 destroyers, 4 cruisers, 1 capital; several inside the first 50s. **5 of 16
deaths were outnumbered for >= 10 of their last 30s** (3 destroyers, 2 frigates), and those spent
only 0-5s with `BACK_OFF` - two never raised it all battle. Across all deaths `BACK_OFF` was on 0-7
of the final 30s: vanilla backs off early but in short bursts that do not save the hull.

Measurement limits: "losing" is hull-based, so the armour phase - when leaving would still work -
is not counted; focus is fleet-wide. Both can be refined in the script without a re-run.

## Per-ship layer, first lever: self-preservation for outnumbered small hulls (implemented, untested)

Author chose this first (2026-10-31). `SelfPreservation`, run by `DraconisAdmiralAI` on Draconis
hulls while the gate is open:
- frigates and destroyers only; every 0.5s, DP within 2000 (edge to edge): the hull plus allies vs
  enemies. **Starts** when our DP there is below theirs (ratio < 1.0); **lifts** at >= 1.5 or no
  enemy within 2000.
- while holding, re-sends vanilla's own `BACK_OFF` flag (1s duration) every frame - the behaviour
  vanilla's flux manager triggers, sustained instead of in bursts. BasicShipAI honours `BACK_OFF`
  even in commit mode (line ~1233 sets the back-away branch after the commit check clears it).
- `draconisAdmiralBackOff` (default true), also needs `draconisAdmiralActs`; false = observe-only,
  episodes still logged.
- Logs `DraconisAdmiral,backOff,t,ship,id,size,phase=start|end,mode,ratio,hull,seconds`; fleet line
  `backOff=N` (holding now). The ship rows' `backOff` column now includes ours.
- A/B: `draconisAdmiralActs` on for both arms, ~3 battles with this on and ~3 off. Judge on small-hull
  deaths (baseline: 11 of 16 deaths were small hulls, 5 of them outnumbered >= 10 of their last 30s),
  stays-when-losing share, and the fighter-counted exchange ratio. The rest of the admiral (slide,
  opening, cohesion, line) runs in both arms.

### Self-preservation A/B (3 on, 2 off - the 6th run is not in either log): BACK_OFF is not escape

| | battles | exchange (fighters) | deaths | small-hull deaths | outnumbered small deaths | episodes, median length |
|---|---|---|---|---|---|---|
| on | 3 | 0.42, 3.08, 0.89 | 10, 1, 8 | 8 | 3 | 25-36/battle, 3-4s |
| off | 2 | 1.94, 1.92 | 5, 2 | 4 | 1 | 7-10/battle, 10-24s (observed) |

n is too small to read the exchange (one "on" run lost the whole fleet). The mechanism is clear:
- **5 of the 8 small hulls that died with it on had `BACK_OFF` for 16-29 of their last 30s.**
  Vanilla's `BACK_OFF` strafes at the desired range (about the enemy's threat range), so a hull
  held on it kites at the edge of enemy reach and still dies. It keeps distance; it does not leave.
- **It flickered**: backing off carried the hull past the 2000 radius, "no enemy near" released
  it, it drifted back and re-triggered - median episode 3-4s acting vs 10-24s observed.
- Cruisers and capitals also died outnumbered (17-31 of last 30s) and are outside this layer.

Proposed v2 (not built): outnumbered -> slide set to timid at once (bypassing dwell, as the
emergency does), so cohesion's fallback rallies it to our main body; minimum hold ~8s plus the
ratio exit; possibly all hull sizes. Drop the `BACK_OFF` hold.

### Self-preservation v2 (author: all hull sizes, 2026-10-31) - implemented, untested

`SelfPreservation` now only decides; the `BACK_OFF` hold is gone. Any Draconis hull (gate open) is
**outnumbered** when its local DP ratio (itself + allies vs enemies within 2000, edge to edge) drops
below 1.0; the episode ends at >= 1.5 or no enemy near, **but not before 8s**. While held (and
acting), `DraconisAdmiralAI` sets the slide to **timid immediately** (`PersonalitySlide.set`) every
frame and at each decision, excusing it from the opening posture as the emergency does. Timid hulls
are classified pulled-back, so cohesion's fallback rallies one that is outside our main body to a
point behind it. A held hull already inside the main body just goes timid.
- Setting renamed `draconisAdmiralSelfPreservation` (was `draconisAdmiralBackOff`, never released);
  needs `draconisAdmiralActs`. Off = observe-only, episodes still logged.
- Log tag renamed `DraconisAdmiral,selfPreservation,...` (same fields); fleet line field renamed
  `outnumbered=N` (episodes in progress).
- A/B as before: acts on, ~3 on vs ~3 off; small- and large-hull deaths, outnumbered deaths,
  stays-when-losing share, episode lengths, fighter-counted exchange.

### Self-preservation v2 A/B (2 on, 2 off) - strong direction, but confounded with the line

**Correction (2026-10-31): the "off" battles ran with `draconisAdmiralActs` off** - the whole
admiral was observing (slide, opening, cohesion, line and self-preservation all inactive), not just
self-preservation. So this compares the full admiral against vanilla ship AI, and says nothing about
self-preservation on its own.

| | battle | exchange (fighters) | hullRatio | deaths | deaths outnumbered >= 10 of last 30s | episodes, median |
|---|---|---|---|---|---|---|
| on (+line) | 6 | 2.45 | 3.15 | 0 | 0 | 16, 10s |
| on (+line) | 7 | 1.52 | 2.02 | 3 | 0 | 15, 9s |
| off (no line) | 8 | 1.14 | 1.01 | 9 | 2 (two capitals, 17s and 31s) + a cruiser at 31s | 15, 15s (observed) |
| off (no line) | 9 | 1.00 | 1.14 | 6 | 2 cruisers (10s each) | 26, 10s (observed) |

- Deaths 3 vs 15; no "on" death was outnumbered for 10+ of its last 30s, against 5 in "off".
- The 8s hold works: acting episodes 9-10s median (v1: 3-4s).
- **Interaction**: with self-preservation acting, the line finally formed - members present on 250
  of 308 ticks in battle 6 (mean 3.7 hulls, 2+ on 191 ticks), 151 of 313 in battle 7. Hulls pulled
  out of fights become unengaged and get line slots. Few were actually in slot (8-14% within 500).
  Line orders 25/19 and fallbacks 15/11 in "on"; none of either in "off".
- n=2 per arm, different opponents each battle. Needs a clean A/B with the line setting equal in
  both arms before attributing anything to self-preservation alone.

### Runs after the commit (battles 10-12): all orders on, self-preservation on, line on

Exchange 0.68 (455s), 2.17 (193s), 0.55 (517s). With battles 6-7 that is 5 runs of the full admiral
in this configuration (2.45, 1.52, 0.68, 2.17, 0.55; median 1.52). Vanilla runs (`draconisAdmiralActs`
off) so far: 1.60, 1.89, 1.85, 1.14, 1.00 (median 1.60). Different opponents per run, so this is not
a matched comparison - but the full admiral does not clearly beat vanilla on the fighter-counted
exchange. Still missing: any run with orders on and self-preservation off, and any with orders on
and the line off.

### Clean self-preservation A/B (orders on, line on): 5 on vs 2 off - no benefit shown

User ran 3 "off" battles; only 2 are in the log (a 34-minute gap with no admiral output between
battles 12 and 13).

| | runs | exchange (fighters) | median | deaths | deaths outnumbered >= 10 of last 30s | stays-when-losing |
|---|---|---|---|---|---|---|
| on | 5 (b6, b7, b10-12) | 2.45, 1.52, 0.68, 2.17, 0.55 | 1.52 | 0, 3, 10, 3, 10 | 13 | 38-62% (~48%) |
| off | 2 (b13-14) | 1.79, 1.65 | 1.72 | 3, 3 | 1 | 44-48% (~46%) |

- It does not reduce the failure it targets (stays-when-losing ~48% vs ~46%).
- Two "on" runs were wipes (10 deaths, 455-517s); in b12, 8 of 10 died outnumbered 17-29 of their
  last 30s. When the whole fleet is losing, timid + fall back to the main body has nowhere to go.
- **Opponent variance dominates**: the "on" spread alone (0.55-2.45) exceeds any between-arm
  difference. Every comparison from here needs the **same opponent fleet in both arms** (matched
  pairs), or results stay unreadable - this applies to the full-admiral-vs-vanilla numbers too.

## Matched test missions (2026-10-31)

SIM cannot replay the same opponent, so A/B runs now use fixed-fleet missions:
`data/missions/xlii_test_even`, `xlii_test_hard`, `xlii_test_swarm` (listed in `mission_list.csv`).
The FortySecond fleet is the **enemy side (owner 1, where the admiral runs)** and identical in all
three, defined once in `TestMissionFleets.setUp` (jar): Alwaid, Tianlong, Alrakis, Juza, Eltanin,
Shaobi, Errakis, Alruba, Thuban - 218 DP, 3 carriers. The opponent is the player side, flown on
autopilot, with the vanilla admiral (`initFleet(..., true)` on both sides). Plain 14000 map, no
objectives or terrain. Fixed ship names, so runs line up in the logs. Opponents: even (Hegemony-style
mix, 212 DP), hard (capital-heavy, 296 DP), swarm (23 frigates/destroyers around a Fury, 184 DP).
Mission scripts were compile-checked with `javac` against `starfarer.api.jar` + `jars/Draconis.jar`.

**These appear in the player's Missions menu.** Remove them from `mission_list.csv` before a release
if they should stay dev-only.

Self-preservation re-test protocol: orders on, line on; each mission once with
`draconisAdmiralSelfPreservation` on and once off (hard: off first), compared within each pair.

### Matched self-preservation A/B (missions, 3 on / 3 off each; orders on, line on) - helps even fights, hurts hard ones

| mission | self-pres | exchange (fighters) | median | deaths | our hulls outnumbered (mean share) |
|---|---|---|---|---|---|
| Even | on (b18-20) | 2.93, 3.21, 4.15 | 3.21 | 2 | 7-14% |
| Even | off (b15-17) | 2.79, 1.85, 2.25 | 2.25 | 7 | 22-25% |
| Hard | on (b21, b22, b27) | 1.33, 1.70, 1.53 | 1.53 | 16 | 10-55% |
| Hard | off (b23, b24, b26) | 1.68, 2.20, 2.13 | 2.13 | 14 | 35-46% |

Swarm: one off run (6.41), not repeated - author judges it a wash.

- **Even: every "on" run beat every "off" run**; deaths 2 vs 7; the outnumbered share roughly halves
  - hulls are pulled out before a local fight turns. Losing-seconds 15 vs 161.
- **Hard: two of three "on" runs below all three "off" runs**, the third about tied. In a hard fight
  35-55% of the fleet is outnumbered at once, so acting on it takes a large part of the fleet out of
  the fight with no safe main body to fall back to. b21: 55% mean, >= half the fleet outnumbered at
  85 of 130 decisions, 682s, 9 deaths.
- Stays-when-losing is uninformative here (almost no losing seconds in the Even "on" runs).
- Conclusion: right for a hull losing a *local* fight while the fleet holds; wrong when the *fleet*
  is outmatched. Candidate fix: a fleet-level guard (skip when our deployed DP < theirs, or when more
  than ~1/3 of our hulls are outnumbered at once).

### Fleet guard added (author decision, 2026-10-31) - implemented, untested

`SelfPreservation` stands down while **>= 1/3 of our steered hulls are in an episode at once**,
resuming below 1/4 (the same `holding` count as the fleet line's `outnumbered=N`, which is what the
35-55% Hard / 7-25% Even shares above were measured on). When it trips, every hull it was holding is
**put straight back to steady** (`takeReleased` -> `slide.set(BASELINE)`); otherwise they would climb
at the slide's 15s-per-step pace and sit out the fight anyway. Normal episode ends are unchanged.
Logs `DraconisAdmiral,selfPreservationGuard,t,state=on|off,mode,outnumbered,hulls,share`; fleet line
gained `guard=on|off`. Episodes keep being tracked while guarded, so the hold resumes when it lifts.

Test: the existing "off" runs (Even b15-17, Hard b23/24/26) stay valid as the control, since the
missions are fixed. New runs needed: Even x3 and Hard x3 with self-preservation on.

### Fleet guard A/B (missions, 3 Even + 3 Hard, guard build, self-preservation on) - keeps the Even gain, removes the Hard loss

| mission | version | exchange (fighters) | median | deaths | guarded decisions |
|---|---|---|---|---|---|
| Even | off | 2.79, 1.85, 2.25 | 2.25 | 7 | - |
| Even | on, no guard | 2.93, 3.21, 4.15 | 3.21 | 2 | - |
| Even | on, guard | 1.93, 3.03, 3.59 | 3.03 | 3 | 8/55, 6/37, 0/55 |
| Hard | off | 1.68, 2.20, 2.13 | 2.13 | 14 | - |
| Hard | on, no guard | 1.33, 1.70, 1.53 | 1.53 | 16 | - |
| Hard | on, guard | 2.02, 2.33, 1.68 | 2.02 | 12 | 48/69, 53/92, 87/144 |

- Hard back to par with off (means 2.01 vs 2.00), deaths 12 vs 14; guarded 50-70% of each Hard run.
- Even keeps most of the gain (median 3.03 vs 2.25 off, deaths 3 vs 7); slightly below no-guard
  3.21, and its weakest run (1.93) had the most guarded decisions - a possible small cost, n=3.
- **First ship-AI lever with a matched positive result.**
- Caveat: **missions do not deploy the same ships every run** - most runs field 8 of 9, and which
  cruiser/capital stays in reserve varies (battle-size limit, game's deployment choice). Same for
  both arms, so noise not bias. Trimming the test fleet to always fit would remove it.

### Test fleet trimmed to 200 DP (2026-10-31, superseded: now 155 DP, see the exploit section)

Inferred from which ships deployed against which opponent (fits every run, not confirmed from code):
the game splits the battle size between sides by fleet DP - our 218 DP got ~200 against Even and
~170 against Hard, consistent with a battle size of ~400. For full deployment both fleets together
must fit the battle size; Hard is 296 DP and the slider maximum was assumed 500 (wrong: it is 400), so the FortySecond fleet must
be <= 204. **Eltanin removed -> 200 DP** (2 capitals, 2 cruisers, 2 destroyers, 2 frigates, 3
carriers); battle size must be set to **500** (now in the mission briefing). Totals: Hard 496,
Even 412, Swarm 384. **Runs on the 218-DP fleet are not comparable with runs on this one** - future
A/Bs need fresh controls. All 8 do not deploy at the start - see the exploit section's deployment note.

## Second lever: exploit openings (v1 and v2 tested, no benefit, removed 2026-10-31)

**Removed** (never committed): `OpeningExploit`, the `draconisAdmiralExploit` setting and the fleet line's `exploit=N`. The notes below are kept as the record.

`OpeningExploit`, run every frame by `DraconisAdmiralAI` on Draconis hulls (gate open) at steady or
above and not held by self-preservation. A hull with flux <= 0.7 and not itself overloaded/venting
gets `getShipAI().setTargetOverride(enemy)` - re-sent every frame, since BasicShipAI clears it after
each evaluation - onto the nearest enemy inside its gun range (longest non-missile, edge to edge)
that is overloaded or venting with **>= 2s left** (vanilla only commits for its own target and only
with > 5s left). Released when the opening ends or the hull stops qualifying. Only lever in v1.
- `draconisAdmiralExploit` (label "Admiral Exploit Openings", default true; needs
  `draconisAdmiralActs`); off = observe-only. Named apart from the opening plan's
  `draconisAdmiralOpening` and its `DraconisAdmiral,opening` line.
- Logs `DraconisAdmiral,exploit,t,ship,id,phase=start|end,mode,target,targetId,remaining,dist,seconds`;
  fleet line `exploit=N`. `ShipBehaviourLog.gunRange`/`edge` made package-visible for reuse.
- Direct check: the "misses openings" measure (share of opening-seconds where the hull's
  `MANEUVER_TARGET` is the opening) should rise if the override takes.
- **v1 result (override only): no effect on targeting.** During exploit episodes the hull's logged
  target was the opening 68% of seconds acting (Even, 3 runs) and 68% observing (Even, 5 runs);
  "target taken" 69% vs 70%. Episodes run a median 2-3s, shorter than the 2-5s until the override is
  read. Even exchange 2.88/3.15/2.60 on vs 1.83/1.95/2.28/3.30/2.30 off, deaths 5 vs 10 - inside
  the off spread, and not attributable to a lever that did not change targets. Hard: 4 on
  (2.18/1.10/1.91/1.48), no off runs. Script: scratchpad `override_check.py`.
- **v2:** also `cancelCurrentManeuver()` when a hull starts on a new opening, so the override is read
  at once.
- **Deployment:** every one of these runs started with 7 of 8 (the 8th joined at t=48-335). The
  vanilla battle size slider max is 400 (`maxBattleSize`), not 500, and the split fits the shortfall:
  Even held a destroyer/cruiser, Hard a capital. **Missions rescaled** to fit 400: FortySecond
  155 DP (Tianlong dropped), Even 163, Hard 230, Swarm 146 - same ratios as before. Runs before this
  are not comparable.
- **v2 Even (battles 19-23 of the 17:41 log, all 7 deployed at start):** on 1.84/2.90/1.49 (deaths
  1/0/7), off 2.17/2.78 (2/1); aim during episodes 74% on vs 79% off. Hulls already aim at the
  opening ~85% of the time just before an episode starts, so target choice has little headroom; the
  vanilla gap is more likely that it won't close in on openings under 5s, which an override does not
  change.
- **v2 complete (2026-10-31): no benefit.** Even on 1.84/2.90/1.49 (mean 2.08, 8 deaths) vs off
  2.17/2.78/1.69 (2.21, 7); Hard on 1.81/1.25/1.90 (1.65, 11) vs off 2.07/1.80/1.31 (1.73, 15).
  Aim during episodes is lower acting (Even 74%, Hard 72%) than observing (79%, 81%), so the
  maneuver cancel may be disrupting more than it redirects. Within run-to-run spread on every
  measure except Hard deaths. The slide already goes reckless on an overloaded/venting target, which
  covers the commit side.

## Test-run ledger (2026-10-31)

`TestRunLedger`: in an `xlii_test_*` mission (`engine.getMissionId()`), the setting in
`TestRunLedger.SETTING` is forced per run - whichever arm has fewer finished runs in that mission, on
first - via `DraconisAdmiralAI.settingOn`. A run is recorded when `engine.isCombatOver()`
(`CarrierDoctrinePlugin` calls `recordIfOver` every frame) to `saves/common/draconis_admiral_tests.csv.data`
as `experiment,mission,arm`; quitting early records nothing. The briefing shows progress and the next
arm. Logs `DraconisAdmiral,testRun,phase=start|end,experiment,mission,arm,run|winner`. Rename
`EXPERIMENT` when the lever changes so old runs stop counting; change `SETTING` to test another
lever. `failures.py --summary` (no args reads every `starsector.log*`) prints runs per
experiment/mission/arm with ratios, deaths, aim share and MISSING counts. Seeded with exploit-v2
Even 3 on / 2 off from battles 19-23. Now set to `SETTING = draconisAdmiralLine`, `EXPERIMENT = line-v1` (the battle line alone, never tested).
- The start line is logged when the setting under test is first read, which for the line is before
  the battle's `shipHeader`; `failures.py` takes each run from its `phase=end` line instead.
- **line-v1 result (2026-10-31, self-preservation on throughout): no benefit.** Even on 1.46/2.62/1.62
  (mean 1.90, 7 deaths) vs off 1.91/2.98/2.67 (2.52, 3); Hard on 3.88/1.26/2.19 (2.44, 9) vs off
  2.35/1.91/2.79 (2.35, 9). Pooled on 2.17 / 16 deaths vs off 2.44 / 12. The line barely forms in
  these missions: 0.3-1.7 slotted hulls on average, ~0 in slot, while ~3 are already engaged - in
  practice it sends one or two unengaged hulls 800 ahead of the centroid.
- **Line removed (`6665613`).** Ledger now `SETTING = draconisAdmiralPhaseRecall`, `EXPERIMENT = phaseRecall-v1`. Phase recall's setting is not gated by `draconisAdmiralActs`. Author: phase recall is fine as it is, not tested (no phase ships in the missions anyway). Ledger then set to `SETTING = draconisAdmiralActs`, `EXPERIMENT = admiral-vs-vanilla-v1`: the whole admiral (self-preservation, opening plan, cohesion, slide) vs observe-only. Phase recall stays active in both arms but cannot trigger here.
- **admiral-vs-vanilla-v1 result (2026-10-31, battles 73-84): vanilla is better.** Even on
  4.01/2.40/2.22 (mean 2.88, 0 deaths) vs off 3.64/5.10/3.77 (4.17, 0); Hard on 1.63/3.26/2.06
  (2.32, 11 deaths) vs off 2.29/1.82/2.48 (2.20, 6). Pooled on 2.60 / 11 deaths vs off 3.18 / 6.
  Battles run longer with the admiral (Even 209/201/332 s vs 201/224/211; Hard 536/252/420 vs
  318/386/325). Opening 30 s: Even uses STRIKE on the Heron with 3 strike holders, ratio
  2.70/5.51/1.64 vs vanilla 4.95/116/perfect; Hard uses DEFEND, mixed (9.25/21.55/5.80 vs
  66.00/2.76/4.01). The opening is a small share of total damage, so most of the gap builds later.
  Even ran ~200 s with no deaths in either arm, much shorter than earlier Even runs that had the line
  on. Autopilot and restarting stay manual: the API has no autopilot
setter and no mission restart.
