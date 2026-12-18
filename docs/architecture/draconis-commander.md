# Draconis Commander: build doc for the third combat AI (agreed 2026-10-31; current plan in section 11)

The third and final attempt at a Draconis combat AI. Unlike attempts 1 and 2, which steered vanilla
from the outside and lost to it, this is a **deliberate total conversion of the admiral and the
ship-level decision making for Draconis fleets**, designed as an RTS-style AI: a commander that forms
task forces, and task forces that move as one, read the threat zones around them, pick fights they
win and refuse fights they lose.

Read first: `combat-ai-postmortem.md` (every issue from attempts 1 and 2), `admiral-ai.md` (what the
vanilla admiral does), `ship-ai.md` (what vanilla `BasicShipAI` does). The archived working notes
are in `archive/`.

Inspiration: a demo of an unreleased system by another modder, built for all AI fleets, showing
large gains. Nothing from it is available; what it showed is used as a behaviour spec only:
- 1-3 task forces that stick together like glue;
- each group keeps a weapons-range envelope around itself and its allies, and uses it to avoid
  threats and to engage efficiently;
- groups dynamically avoid enemies they cannot beat and drag enemies away to divide and conquer the
  ones they can.

## 1. Goal and bar

**Goal:** a technically challenging faction that beats non-meta fleets consistently. "RTS
commander" describes the design, not the result.

**Bar, checked only at milestones** (revised 2026-10-31, see Phase 0: the FortySecond's loadouts
already win most even fights, so even fights cannot measure the AI):
1. **Mirror: >= 70% wins** for the commander against the identical FortySecond fleet under vanilla AI.
2. **Outnumbered: >= 70% wins** against Hegemony and Remnant fleets scaled up until vanilla
   FortySecond wins only ~2 of 5.
Exchange (damage dealt / damage taken, fighters counted) and DP lost are recorded alongside as
supporting measures, not as the bar.

## 2. Hard rules

1. **Draconis fleets only.** A ship is controlled only if the fleet it came from belongs to a
   Draconis faction (section 3).
2. **Never touch player ships, ever.** Not from the player's fleet, not the ship the player is
   flying, not by order, not by reserving deployment space. Enforced by a single guard function
   that every entry point goes through, not by convention. This holds in allied battles too.
3. **Own every decision we take, including its safeguards.** Attempts 1 and 2 failed by taking one
   decision away from vanilla while vanilla kept making the others (rally orders pinned ships at
   full flux because they could no longer back off; the force target bypassed vanilla's wing
   regroup and carrier defence). Whatever this system takes over, it also takes over the safety
   logic that went with it, deliberately and in our own code.
4. **Win rate only at milestones; functional checks in between** (section 7). Small differences
   cannot be resolved over a handful of battles, so no parameter-level A/B. The system either works
   or needs restructuring.
5. **Verify every engine lever with a probe before designing on it.** Fourteen engine behaviours
   were assumed wrong in attempts 1-2 (post-mortem table).

## 3. Scope

**Narrowed to the FortySecond (author, 2026-10-31):** every other Draconis fleet is meant to be worse,
so development and testing cover only the FortySecond. The wider "all Draconis fleets" scope below is
kept as the original decision; whether the commander is ever extended beyond the FortySecond is open.

- **In:** every battle containing a Draconis fleet, on the AI side or allied with the player.
- **Draconis factions:** `XLII_draconis`, `XLII_fortysecond` and `XLII_intelligence_office` (AIO
  fleets count, author 2026-10-31).
- **Identification:** `ship.getFleetMember().getFleetData().getFleet().getFaction()`. Missions have
  no campaign fleet behind their members, so the test missions need an explicit marker (e.g. the
  mission id) instead.
- **Out, for now:** battle objectives (capture points), station battles (attacking or defending),
  non-Draconis fleets. Objectives and stations come only after the core is done **and** proven.

## 4. Ownership split

| ours | stays vanilla |
|---|---|
| deployment (who, when, where, in which group) | weapon aiming and firing (autofire groups) |
| retreat (who, when) | shields |
| task forces and their jobs | ship systems |
| movement, positioning, facing | each fighter's flight and firing |
| target choice and focus | |
| when to commit and when to break off | |
| flux management decisions: venting, backing off | |
| fighter wings: what they attack, launch, recall, regroup, escort | |

**Allied non-Draconis AI ships** that share a side with a Draconis fleet (no player present) are
**sidelined: kept in reserve until no Draconis ships are left**, then deployed and fought under a plain
vanilla-style fallback (author, 2026-10-31). A side has one admiral, so ours must still handle them;
sidelining keeps them out of the task forces' way. Accepted cost: a mixed fleet fights below its full
strength while Draconis ships remain. In battles with the player, allies deploy separately from the
player; how exactly is a Phase 1 probe.

## 5. Architecture

Five layers, top to bottom. Expensive work (zones, clustering, matchups) runs a few times a
second, not every frame (performance, section 8).

### 5.1 World model (shared, rebuilt ~2-5x per second)
- **Threat zone per enemy ship:** the area its weapons cover (longest range per facing arc is
  enough to start), how hard it hits there (DPS by damage type), its speed, flux state.
- **Our own envelope per task force:** the union of its ships' weapon coverage, i.e. the
  weapons-range area around the group and its allies.
- **Enemy clusters:** groups of enemy ships close enough to support each other.
- **Local strength:** for any point or cluster, our strength vs theirs counting only ships whose
  zones reach it. Strength compares like for like (DPS vs effective HP, speed), not fleet DP.

### 5.2 Commander (strategic)
- **Deployment:** chooses which ships deploy, in which task force, where and facing which way.
  Task forces deploy together so they form from the first second.
- **Task forces:** forms 1-3 groups from deployed ships, re-forms after losses or reinforcements.
- **Jobs per group:** engage a cluster, screen, bait and drag, fall back and regroup, retreat.
- **Divide and conquer:** finds an enemy cluster we beat locally, isolates it (bait, drag, or
  position so its support cannot reach), and keeps groups out of fights they lose.
- **Retreat:** decides who withdraws and when; the whole fleet if the battle is lost.

### 5.3 Task force (operational)
- **Cohesion:** ships hold together tightly; the group moves at a pace its slowest ship can keep.
- **Envelope keeping:** the group positions so enemies it wants to fight are inside its envelope
  and enemies it wants to avoid stay outside theirs.
- **Focus target:** one priority target (or a short ordered list) for the group.
- **Kite and drag:** pulls a chasing enemy away from its support while staying just out of its
  reach; relies on Draconis speed.
- **Commit and break off:** commits when local strength favours it, breaks off when it turns.

### 5.4 Ship (tactical, inside the group's plan)
- Positioning relative to nearby threat zones and its slot in the group.
- Facing, so the right weapons bear.
- Flux decisions: when to vent, when to back off, when to drop out of the line to recover - these
  are ours now, because we own movement.
- Takes its target from the group's focus unless it is in danger.

### 5.5 Wings (carriers, Phase 4)
- Decides what wings attack, when they launch, when they recall, when they regroup, whom they escort.
- **Safeguards we own** (vanilla's, rebuilt deliberately): regroup when wings are depleted; launch
  only once a wave has re-formed; recall to defend a threatened carrier; respect wing range.
- Each fighter still flies and fires under vanilla's fighter AI.

## 6. Engine facts and levers

### Carried over (measured in attempts 1-2; details in the post-mortem and vanilla notes)
- Vanilla ships have no hull-based disengage; `BACK_OFF` is flux-only after 4-10 s; they never
  retreat on their own; cautious/timid ships hang at threat range.
- `RALLY_*` orders are forcibly obeyed. `removeAssignment` does not take effect the same frame.
- `setTargetOverride` is only read in vanilla's `pickManeuver()` (every 2-5 s).
- A held force carrier target bypasses vanilla's regroup (35%), slow-replacement hold, carrier
  defence and range check, and ignores `setForceCarrierPullBackTime`.
- Re-forming wings spends replacement rate per fighter.
- Battle size is split between sides in proportion to fleet DP; vanilla max is 400.
- The vanilla admiral randomises aggression and timers per battle, so its results swing widely.
- `XLII_WarpInScript` flank arrivals are limited to reinforcements deploying at t >= 30 s;
  `XLII_ESW_SuiteStats` once injected AI-side orders - check own-mod scripts for interference.

### API calls to build on (exist in the API; behaviour unverified until probed)
| need | call |
|---|---|
| replace a side's admiral | `CombatFleetManagerAPI.setAdmiralAI(AdmiralAIPlugin)`; plugin has `preCombat()`, `advance()`, `setDelegate()` |
| lighter deployment hook | `AdmiralPluginDelegate.allowedToDeploy(chosenSoFar, member)`, `doAdditionalInitialDeployment()` |
| deploy a chosen ship at a chosen spot | `CombatFleetManagerAPI.spawnFleetMember(member, location, facing, initialBurnDur)`, `getReservesCopy()` |
| retreat a ship | `ShipAPI.setRetreating(retreating, direct)` |
| install our ship AI | `ModPlugin.pickShipAI(member, ship)` or `ShipAPI.setShipAI(ShipAIPlugin)` |
| keep vanilla for weapons/shields/systems | `SettingsAPI.createDefaultShipAI(ship, config)` as a delegate inside our plugin |
| drive movement | `ShipAPI.giveCommand(ShipCommand, param, group)` with `ACCELERATE`, `ACCELERATE_BACKWARDS`, `DECELERATE`, `TURN_LEFT/RIGHT`, `STRAFE_LEFT/RIGHT`, `VENT_FLUX` |
| stop vanilla's movement for a frame | `ShipAPI.blockCommandForOneFrame(ShipCommand)` |
| set a ship's target | `ShipAPI.setShipTarget(ShipAPI)` |
| wings | `ShipAPI.getAllWings()`, `getLaunchBaysCopy()`, `setPullBackFighters()`; `FighterWingAPI.getWingMembers()`, `getRange()`, `orderReturn(fighter)`, `stopReturning(fighter)`, `getSpec().getNumFighters()` |
| player guard | `CombatEngineAPI.getPlayerShip()`, `ShipAPI.getFleetMember()`, `isAlly()`, `getOriginalOwner()` |

### The Draconis warp mechanics - a key lever (author, 2026-10-31; needs testing)

Draconis ships have two warp mechanics of their own that vanilla's AI never uses deliberately. Both
are potential commander tools, and how far they can be driven is a Phase 1 question.

- **Warp-in** (`XLII_WarpInScript`, attached to every Draconis capital by `XLII_SystemHullModBase`):
  on the AI side a capital is held off-map (frozen, collision off) for 15-22 s and until 3 of its own
  non-capitals are on the map (45 s fallback), then telegraphs for 9 s and arrives 1200 behind its own
  line. A reinforcement deployed at t >= 30 s may instead arrive 4000 beyond the enemy formation's left
  or right edge, outside weapons range, weighted to the fastest capital (50% for the fastest). The
  Alwaid skips the hold. Player-side capitals warp in at once at their deploy point.
  **As a lever:** the commander picks *where and when* capitals arrive - anchor a task force where
  it is forming, land a fast capital on the flank of an isolated cluster to cut it off from support,
  or hold one back as a strategic reserve to drop where a fight is being won or lost. The 9 s
  telegraph is visible to the enemy, so arrivals are a commitment.
- **Transverse Jump** (`WarpDriveScript` in `XLII_SystemHullModBase`): a Draconis ship given a Direct
  Retreat order charges for 5/6/7/9 s (frigate to capital), then jumps out from where it is, counts
  as retreated, and takes a CR penalty; it cannot be aborted once started.
  **As a lever:** retreat without crossing the map - the commander can pull a ship that is about to
  die out of the fight from anywhere, which vanilla ships never do on their own. The charge time and
  the CR cost make the timing decision real: too early wastes the ship, too late loses it mid-charge.

**Both are in scope** (author, 2026-10-31). **The warp-in may be changed** to give the commander
control: the author is happy for it to become a controllable reinforcement tool, so the commander can
dynamically reinforce task forces by warping ships in where and when a group needs them, instead of
the fixed rally-behind-the-line / random-flank rule. The visual and audio effects (hold, telegraph,
arrival burst, shockwave) stay. The Transverse Jump is driven from the commander as it is (exposing a
jump trigger), since its charge time and CR cost already carry the balance.

Rework of the warp-in, to settle in Phase 1 after probe 7:
- The commander, not the script, chooses each arrival point and time; the script becomes the
  executor (hold, telegraph, arrive) of a commander request.
- Arrival targets a task force: join a group that is forming, reinforce one that is losing, or land
  on a flank to cut off an isolated enemy cluster.
- Ships can wait in the off-map hold as a reserve until the commander calls them.
- **All hull sizes on the AI side** (author, 2026-10-31): controllable warp-in extends from capitals
  to every Draconis hull in a commander-controlled fleet, so the commander can move whole task forces
  in by warp. Intended as a signature fighting style for the faction.
  - Today the listener is attached only to capitals (`XLII_SystemHullModBase.applyEffectsAfterShipCreation`),
    and the hold waits for 3 own non-capitals on the map (`MIN_ESCORTS`) - that rule assumes
    non-capitals deploy normally and has to be replaced once everything can warp.
  - Scope stays tied to the commander: Draconis hulls in non-Draconis AI fleets keep the current
    capital-only behaviour, and **player-side Draconis ships keep the current immediate warp-in,
    untouched** (hard rule 2).
  - The 9 s telegraph is the enemy's counterplay; keep it for every arrival unless testing shows a
    reason to change it.
- Open: limits on arrivals (minimum distance from enemies, cooldown between arrivals, how many ships
  per arrival), and per-size telegraph time.

### Probes needed before designing on them (Phase 1)
1. **Split control:** our `ShipAIPlugin` delegating to `createDefaultShipAI` for weapons, shields and
   systems while we issue movement commands and block vanilla's. Does vanilla's delegate still aim,
   fire and shield correctly when it is not the one moving the ship? Does it fight our commands?
2. **Steering:** can a ship be driven to a point and facing reliably with raw commands (turn rate,
   strafing, inertia), and at what cost per frame?
3. **Admiral replacement:** with `setAdmiralAI`, do we get full control of AI-side deployment and
   retreat, and does anything else the vanilla admiral did silently stop (e.g. something the engine
   expects it to do)?
4. **Allied deployment:** in a battle allied with the player, who deploys the allied Draconis ships,
   and can we control it without touching the player's deployment?
5. **Wings:** if we control launch/recall/target, do carriers still launch and replace fighters
   normally? Which vanilla carrier logic still runs (see the force-target findings)?
6. **Fighter AI:** are fighters handed to `pickShipAI` too? Must not accidentally take them over
   (or must, if Phase 4 needs it).
7. **Warp-in control:** does the warp-in work with ships deployed by our admiral via
   `spawnFleetMember`, and what in `XLII_WarpInScript` has to change to take arrival point and time
   from the commander and to hold ships off-map as a reserve? (The script may be reworked.)
8. **Transverse Jump trigger:** can the commander start a jump directly (rather than by a Direct
   Retreat order, which may cost a command point), and how does it interact with `setRetreating`?

Each probe is a small, removable test with a log line, answered yes or no.

## 7. Testing approach

**Two kinds of check, never mixed:**
- **Functional checks while building:** does the behaviour happen at all? Groups stay together; a
  group backs out of a losing fight; a group drags an enemy away; deployment forms the intended
  groups. Checked in the logs or by watching. True or false, never statistics, never used to decide
  what stays.
- **Win-rate check only at milestones:** the whole system against the opponent set, ~5-10 runs per
  opponent. Pass = >= 70% wins and clearly ahead of vanilla-controlled Draconis. Near 50% = it does
  not work: restructure, do not tune. Nothing in between is investigated parameter by parameter.

**Test harness (rebuilt first, Phase 0):**
- **Missions** with fixed fleets, the Draconis side as the AI, the opponent on autopilot, plain map,
  no objectives, both fleets fitting battle size 400. Recover the old setup from commit `488ed27`
  (`data/missions/xlii_test_*`, `TestMissionFleets`, `TestRunLedger`).
- **Opponent set (author, 2026-10-31):** **Hegemony**, **Remnant**, and a **mirror match** (the same
  Draconis fleet under vanilla AI). Most other factions are weak examples to test against; Tri-Tachyon
  is out (functionally the same doctrine as Remnant, and weaker). More may be added only if genuinely
  strong; non-meta builds from the factions' own doctrines, equal DP.
  The mirror match also measures bar 2 directly. Exact compositions decided in Phase 0.
- **Draconis test fleet:** the FortySecond only (author, 2026-10-31).
- **Run ledger:** the mission alternates the arm (system on / vanilla) automatically, records
  finished runs, shows progress in the briefing. Log each run's arm on its end line.
- **Logs:** a whole-battle exchange line with fighters counted; deaths; per-task-force state (members,
  job, cohesion spread, envelope, target); commander decisions (deploy, form, job changes, retreat).

## 8. Risks

- **Steering is hard.** Raw commands must handle turn rates, inertia, strafing, collisions with
  friends and asteroids, and missile dodging that vanilla does for free. Probe 2 decides whether
  this is viable; if not, the fallback is to steer through vanilla's movement (waypoints) instead.
- **Performance.** Runs in every Draconis battle in the campaign. Set a per-frame budget in Phase 1;
  zones, clustering and matchups on a timer, not per frame.
- **Mixed-side battles.** One admiral per side; allies need a fallback; the player side must stay
  untouched.
- **Special hulls.** Phase ships, multi-module ships, stations, drones. Start by leaving anything
  unusual to vanilla and logging it.
- **Losing vanilla's quiet competence.** Vanilla's admiral and ship AI do many small things right
  (dodging, venting timing, not suiciding). Owning a decision means owning its quality.
- **Scope creep.** Five layers is a lot. Each phase must pass before the next starts.

## 9. Phases

**Phases 2 and 3 are re-planned in section 11** (2026-11-01). Phases 0-1 are done; Phase 4 and later are unchanged.

| phase | build | pass test |
|---|---|---|
| **0** | Test harness: missions against the opponent set, run ledger, logs. Measure vanilla-controlled Draconis against every opponent. | Harness works end to end; vanilla baseline recorded per opponent. |
| **1** | Probes 1-6 (section 6). Per-frame budget. Player guard function with a test. | Each probe answered yes or no; architecture adjusted to the answers before Phase 2. |
| **2** | World model + one task force (all deployed Draconis ships) moving and fighting as a unit: cohesion, envelope keeping, focus target, commit/break off, ship layer. Vanilla still deploys. | Functional: the group stays together, keeps its envelope, focuses, backs out of a losing fight. |
| **3** | Commander: deployment, 1-3 task forces, jobs, divide and conquer (bait, drag, isolate, avoid), controllable warp-in reinforcement, retreat via Transverse Jump. | **First win-rate check** against the opponent set. |
| **4** | Wing layer with owned safeguards; faction actions: coordinated missile volleys into a target's weak moment, point-defence coverage as part of group cohesion. | **Second win-rate check.** |
| later | Battle objectives, stations, `XLII_intelligence_office` if in scope. | Only after Phase 4 passes. |

## 10. Open items

- Exact opponent fleet compositions and the Draconis test fleet(s) (Phase 0); whether any further
  opponents are strong enough to add.
- Retreat policy at fleet level (when is a battle lost?), now with the Transverse Jump as the means.
- How far the warp mechanics can be driven (probes 7-8).

Settled 2026-10-31: AIO fleets count; opponents are Hegemony, Remnant and the mirror match (no
Tri-Tachyon); allied non-Draconis ships are sidelined until no Draconis ships remain; both warp
mechanics are in scope and the warp-in may be reworked into a commander-controlled reinforcement,
for every hull size on the AI side.

## 11. Current plan: build the system as a whole (re-plan 2026-11-01, awaiting author review)

Supersedes the Phase 2 re-plan "build on the floor" (the floor + one addition rule) and the Phase 2 and
3 rows of section 9. It returns to hard rule 4 and section 7 (functional checks while building, win
rate only at milestones), which the one-addition rule had drifted away from.

### 11.1 What the last two days established

- **Vanilla flies a single ship better than we do.** Every steering version (slots, arcs, leash,
  intents) lost to the floor. The floor (deploy everything, no orders) won the mirror 5/5, so
  vanilla's admiral was the weak part, not vanilla's ship AI.
- **Vanilla's assignment system is a usable lever for groups.** Escort orders held groups together
  (spread 400-1000) with no order churn and no interference from vanilla (task forces v1). Orders are
  free once the side has command points. One task per target.
- **Single parts tested alone show nothing or do harm.** The per-ship jump-out (v1-v3) never won more
  battles. Its only value was DP saved in battles already lost: a fleet-level decision. Task forces
  alone were invisible (v1). A target planner with no "hold" job split the fleet in front of the enemy
  (v2).
- **So the parts have to be built together and judged together,** each checked for behaviour while
  building and the whole checked for wins at the milestone.

### 11.2 Principles

1. **Vanilla flies and fights every ship. We decide where each group is, what it is doing, whom it
   focuses, and when the fleet leaves.** Levers are assignments (escort, intercept, waypoint jobs),
   `setTargetOverride`, and the Transverse Jump. No per-frame steering. "We own movement" in section 4
   now means owning where ships go, not each frame of how. Hard rule 3 still applies: where an order
   pins a ship (for example a forcibly obeyed rally), we own the safeguard that order removes.
2. **Build a thin version of every part in the slice, wired together.** Each part is crude at first.
   Each has true/false behaviour checks read from the labels and logs (11.5). No per-part A/B, and
   nothing is removed for failing to win on its own.
3. **Win rate only at the milestone (M1)**, for the whole slice against the floor.
4. **At M1, near the floor means restructure, not tune.**
5. **Probe a lever before designing on it** (hard rule 5).

### 11.3 The slice

**A. Battle picture** (shared, rebuilt every 1-2 s):
- enemy clusters (ships within ~2000 of each other, chained);
- the **main body** = the strongest cluster;
- **strays** = other clusters far enough from the main body that it cannot support them in time
  (distance > the main body's weapon reach + margin);
- for each enemy ship: strength (DP × hull level for now, known to be crude) and reach (longest weapon
  range);
- for each of our groups: local balance = our strength near it vs the enemy strength near it.

**B. Commander plan.** One fleet stance, re-planned every ~5 s. A decision stands for a minimum time
unless the situation flips.
- **Concentrate** (default): every group attacks the main body together.
- **Pick off:** a stray that is safe to catch gets the smallest group that outweighs it 1.5x. This is
  allowed only if every other group can **hold**, not fight, meanwhile. The group rejoins when the stray
  dies or the window closes.
- **Withdraw:** the battle is lost, so the fleet jumps out (part E).

**C. Group jobs** (the lead carries the job; the others escort the lead, which is proven):
- **Attack (cluster):** the lead intercepts the cluster's core ship.
- **Hold:** the group stays just outside the main body's reach, between it and our other groups, and
  does not commit. Lever to probe (P1).
- **Regroup:** a group outmatched where it stands (local balance below ~0.8) falls back onto the nearest
  other group; its lead escorts that lead, using v1's support plumbing. This is "defend an ally left
  undefended" in reverse: no group fights alone against more than it can take.

**D. Focus inside a group:** members get `setTargetOverride` on the group's target when it is in reach,
re-sent every evaluation. Otherwise they fight as vanilla. Lever to probe (P2).

**E. Fleet withdraw:** when our total strength is under ~0.5x the enemy's and no group has a local
balance of 1 or better for ~10 s, every ship is ordered out with the Transverse Jump. It never fires
while we are ahead. v2's data: lost battles cost 64 DP with jumps against 133 without.

**F. Visibility** (debug, test missions only): per-ship labels showing group, job and target, and the
fleet stance shown over the flagship when it changes. A `stance` log line and the existing
`group`/`tf`/`plan` lines.

**Deferred, not in the slice:**
- kiting;
- commander-controlled warp-in (the natural first add after M1: warp a held group onto a stray or a
  flank);
- wings;
- smarter deployment (beyond deploying group by group);
- allied sidelining;
- objectives and stations;
- the campaign aftermath of jumped ships.

### 11.4 Steps

1. **Probes** (one or two watched runs each, logs only):
   - **P1, hold lever:** which assignment keeps a group near a point without dragging it into fights
     or pinning it at full flux: a `RALLY_TASK_FORCE`, `DEFEND` or `ENGAGE` waypoint? Measure distance
     from the point, flux, and whether the group gets sidetracked.
   - **P2, focus lever:** do escorting ships honour `setTargetOverride`? (The order module suggests the
     override sets the target and the escort maneuver keeps the movement.) Measure the share of members
     whose target is the group's target.
   - **P3, intercept travel:** does a lead on `INTERCEPT` beyond 2700 fly through other enemies? If it
     does, travel by a waypoint job and switch to intercept within range.
2. **Battle picture and labels, with no change to orders.** Check that main body and strays match what
   the author sees on screen.
3. **Plan, jobs, focus and withdraw wired together.** Behaviour checks in 11.5.
4. **M1:** commander vs floor, 5 runs per arm in Hegemony, Remnant and the mirror. Pass: at least 4/5
   in both outnumbered missions (the 70% bar) and the mirror at 4/5 or better. Near the floor (about
   2/5 Hegemony-Remnant average) means restructure.

### 11.5 Behaviour checks for step 3 (true/false, from labels and logs)

- The main body is tracked, and strays are flagged only when actually far from it.
- Pick off fires only when every other group is holding, never when they are left fighting the main
  body.
- A pick-off group rejoins once its stray is dead or the window closes.
- Holding groups stay outside the main body's reach.
- In attack, most members' targets are inside the target cluster.
- An outmatched group regroups onto another group instead of dying alone.
- Withdraw fires only in clearly lost battles, and saves DP there.
- No thrash: `reissued` stays near 0, and the stance changes at most about once per 10 s.

### 11.6 Code carried forward

- **Keep:** group forming, group-by-group deployment, escort plumbing, lead replacement, command
  points, labels (task forces v1 and v2).
- **Replace:** the v2 target planner (weakest cluster first, a free group each) with parts A and B.
- **v1/v2 are uncommitted;** the author decides whether to commit them before step 1.
- **Removed earlier:** `JumpOut` (recoverable at `c5162b9`). Part E is fleet-level, not per ship.

## Phase 0 progress

### Test harness rebuilt (2026-10-31, built, untested in game)

Package `combat/testharness`:
- `TestMissions`: every fleet defined once; `define(api, missionId, Opponent)` sets up
  both sides (Draconis = AI side, owner 1, names `DDA ...`; opponent = player side on autopilot,
  names `Opp ...`), the briefing, a plain 14000 map, and adds `TestBattleLog` via `api.addPlugin`.
  No officers on either side.
- `TestBattleLog` (EveryFrameCombatPlugin): a `DamageListener` on every ship including fighters;
  exchange = armour + hull damage (not shields), fighters counted, credited by the target's side.
  Logs `DraconisTest,deploy,...,draconisReserve,opponentReserve` at t=10 (non-zero = battle size
  too small) and `DraconisTest,result,experiment,mission,arm,winner,t,dealt,taken,ratio,hullDealt,
  hullTaken,draconisDpLost,opponentDpLost,draconisRetreated,opponentRetreated` when
  `engine.isCombatOver()`. Resets in `init` in case a restarted mission reuses the instance.
- `TestRunLedger`: one line per finished run in `saves/common/draconis_commander_tests.csv.data`
  (`experiment,mission,arm,winner,seconds,dealt,taken,draconisDpLost,opponentDpLost`), so results are
  read from one file, not parsed from logs. Briefing shows runs n/5 and Draconis wins. Phase 0:
  `EXPERIMENT = baseline-v1`, single arm `vanilla`; arm alternation is added with the commander.

Missions (all in `mission_list.csv`; remove before a release if they should stay dev-only). FortySecond
only (author, 2026-10-31); a regular Draconis line fleet and equal-DP Hegemony/Remnant missions were
built and cut the same day.

**Why not equal DP (author, 2026-10-31):** the FortySecond's optimised loadouts already win most even
fights under vanilla AI, so the 70% bar would be met before the commander exists. Two kinds of test
instead:
1. **Mirror** - the same fleet on both sides cancels the loadout advantage; vanilla vs vanilla is
   ~50% by construction. Primary test of whether the AI is better: commander >= 70% of mirrors.
2. **Outnumbered** - Hegemony and Remnant scaled up by an odds multiplier until vanilla FortySecond
   wins only ~2 of 5; then the commander must reach >= 70%. Fits the design: divide and conquer
   matters most when outnumbered.

| mission | FortySecond | opponent |
|---|---|---|
| `xlii_test_mirror` | 133 | same FortySecond, vanilla (1x) |
| `xlii_test_hegemony` | 133 | Hegemony XIV, `Opponent.HEGEMONY.odds` x 133 (starts 1.5x = 196) |
| `xlii_test_remnant` | 133 | Remnant, `Opponent.REMNANT.odds` x 133 (starts 1.5x = 199) |

FortySecond = Alwaid, Juza, Shaobi, Errakis, Alruba, 2x Thuban (133 DP, kept small so odds up to 2x fit
battle size 400: 133 + 264 = 397). Opponent lists are ordered core-first; `TestMissions.add` takes
ships in order while they fit `odds x 133`. Achieved DP per step: Hegemony 163 / 196 / 230 / 264,
Remnant 166 / 199 / 232 / 264 at 1.25 / 1.5 / 1.75 / 2x. The ledger keys runs by `missionId@odds`
so runs at different odds never mix; the taglines show actual DP and odds.

**Calibration procedure:** 5 vanilla runs at the current odds. Vanilla wins 4-5 -> raise odds a step
(0.25); 0-1 -> lower a step; 2-3 -> settled. Change `odds` in `TestMissions.Opponent`, rebuild.

Known asymmetry in the mirror: AI-side Draconis capitals hold off-map and warp in late, player-side
ones warp in at once (`XLII_WarpInScript`), so the mirror is not perfectly even under vanilla. The
baseline measures how much that matters.

Baseline to run: mirror 5 runs; Hegemony and Remnant calibrated as above (5 runs per odds step), ~15-25 runs in total.

## Reference: the anon "fleet organization and AI" mod (4chan /vst/ thread 2509458, 27-31 Oct 2026)

Unreleased, vibe-coded (author mentions a "beta core", i.e. an LLM). Probably the demo that prompted
attempt 3. Ideas only; every number below is the author's or their LLM's claim, **unverified**.
Raw thread JSON and screenshots: session scratchpad `thread/` (not kept).

**Architecture - the opposite split to ours:** "The basic ship AI remains untouched, but the command
and control layer has gotten pretty complex." Fleet AI ("officer in tactical control") -> divisions ->
vanilla `BasicShipAI`, a hierarchical decision tree driven by a customizable doctrine, fleet
organization and officer personality. Applies to NPC fleets too.

**Divisions** (fleet organization screen, campaign-side): named divisions of up to 10 ships typed by
role (Battle, Battleship, Line Cruiser, Strike Cruiser, Missile Cruiser, Carrier/Light Carrier,
Destroyer, Missile Destroyer, Frigate, Missile Frigate, Phase); a flagship per division whose officer
personality colours it; a position (Center, Van); a standoff band (e.g. 550u / 1650u, 475u / 1350u
for phase); a doctrine pair (e.g. "Standoff Engagement -> Standoff Engagement", "Scouting ->
Envelopment"); auto-assign. Deployment dialog deploys by division ("Select (73 DP)").

**Domains projected by every ship and division:**
- **Time** - freedom of movement / ability to displace space or firepower; base: weighted avg speed.
- **Space** - zone of spatial control; base: weighted effective HP.
- **Firepower** - combined fire sectors and damage, with potential arcs given Time; base: alpha,
  burst and sustained DPS. Overlay: outer = sustained DoT, mid/core = 5 s DoT / alpha, dashed = PD.
- **Convergence** - all three meshed; only for a fleet whose flagship has an alpha core.
- Goal of the whole AI: drive the enemy's Time, Space and Firepower to 0.

**Behaviours shown** (division status labels with a progress %): FLANK, CHASE, PRESS HOME, ENGAGE,
HOLD OBJ, DECK STRIKE, FORM & FIX, RECON, SCOUTING, ENVELOPMENT; formations REV ARC, ECH LEFT,
ABREAST, WEDGE. Divisions "try to stick together and support each other", run **time-on-target
attacks** on lone ships or whole groups with several divisions coordinating (gun, missile and
strike-craft), e.g. "Battle Div 2 fixes; 1 strike division on time-on-target". Detects tactical
situations such as "U-CORDON CROSSFIRE (72%)" on a ship caught between enemy groups.

**Carriers - "void strike":** one or more carrier divisions mass their strike craft into a strike
entity that is planned, launched, marshaled, then executed, attacking in depth per doctrine; very
strong with torpedo bombers.

**Modelling details from their LLM's answer:** each airborne wing has its own small aura at its lead
fighter; the carrier's aura includes its wings' strength pointed toward the fighters; carrier-side
reach = 72% of wing range, clamped 1100-2400u; wing strength by wing type and fighters alive, not
range. Phase cloak = ~270 deg of protection against crossfire; staying power = 1.25x remaining flux;
overloaded/venting ships count as zero; separate phase division type; no special case for a ship
currently cloaked. Ship systems (mine strike, entropy amplifier) not modelled; stations initially
projected no Space.

**Their reading of vanilla** (LLM summary of decompiled code - check against `ship-ai.md`):
`BattleGroupAI.followOrders()` is empty; `BasicShipAI` target acquisition within a hard 2200u radius
(4400u on SEARCH_AND_DESTROY) with a size-weighted centroid of local enemies and a dot-product cone
test for an "exposed" enemy at the edge; no cross-ship state (`ally.getShipTarget()` never read,
focus fire is accidental); flocking scans collisionRadius*2 + 2000u for ships and 5000u for
missiles; a fleet-centre leash (>1000u) in `N.java`; the task manager reassigns every 0.5-1 s by
`hullTypeAffinity` and `travelTime / 60s`, with no notion of lines, flanks or where a fight is being
won.

**Relevance to the commander:**
- Supports our world model (5.1): their Time/Space/Firepower is a threat-zone model with speed, HP
  and fire arcs, close to ours; their Firepower layering (sustained vs alpha vs PD) is worth copying.
- Time-on-target and coordinated missile/strike-craft waves match our Phase 4 missile volleys; the
  void-strike sequence (plan, launch, marshal, execute) is a concrete shape for our wing layer.
- Divisions with a standoff band and a doctrine pair are a concrete shape for task-force jobs.
- **Key difference:** they leave `BasicShipAI` untouched and steer from above; attempts 1-2 did that
  and lost to vanilla, which is why we own ship-level movement. **Reconsidered after reading the
  thread and kept (author, 2026-10-31): we own movement, the plan stands.** Their results are unmeasured
  ("hard to test just by playing"; they planned a harness with dummy battles, heatmaps, telemetry).
- **Checked against our decompile (2026-10-31):** confirmed - target candidates are enemies within
  2200u (4400u in the search-and-destroy case) with a size-weighted centroid (`ai/while.java:1567`),
  and `BattleGroupAI.followOrders()` is empty (`ai/BattleGroupAI.java:67`). Not yet checked: that no
  ship ever reads an ally's target, the flocking radii, the 1000u fleet-centre leash. Together these
  explain why vanilla ships die alone in large fights: nothing above the ship coordinates them.

### Baseline results, first pass (2026-10-31, vanilla AI on both sides, all deployed in full)

| mission | FortySecond wins | exchange (dealt/taken) | FortySecond DP lost |
|---|---|---|---|
| Hegemony at even DP (interim build, before odds) | 5/5 | 8.5-13.4 | 0 every run |
| Hegemony 1.5x | 2/5 - **settled** | 1.36 / 8.89 / 2.60 / 1.52 / 4.03 | 12-174 |
| Remnant 1.5x | 4/5 - too easy, **raised to 1.75x** | 1.94 / 4.67 / 0.60 / 3.04 / 2.74 | 54-118 |
| Mirror | **1/5** | 5.33 / 0.62 / 0.37 / 0.46 / 0.43 | 0-179 |

- Even DP confirms the ceiling: vanilla FortySecond wins every even fight without losing a ship.
- **The mirror is not even: the AI side (vanilla admiral) won 1 of 5.** Not the warp-in (the only
  capital, the Alwaid, warps in immediately on both sides). Likely cause: the AI side runs vanilla's
  `AdmiralAI` (orders and its retreat rule; 1-3 AI-side ships retreated per battle), while the
  autopilot side gets no fleet orders at all. Consistent with attempt 1 (the legacy controller lost to
  its own fleet with no orders). Not proven; a mirror with the AI side's admiral set to no orders would
  confirm it. Accepted as the mirror baseline (author decision pending): the commander faces the
  stronger, no-orders vanilla, and the 70% bar stands.
- Vanilla's admiral retreat + Transverse Jump decided some losses: one Hegemony "loss" had the
  FortySecond at 86 DP lost vs Hegemony's 210, then 4 ships jumped out. Retreat policy matters.

### Remnant at 1.75x (2026-10-31): 0/5 - too hard; set to 1.625x

Exchange 0.78 / 1.25 / 1.68 / 1.47 / 1.47, all losses, all deployed in full. 1.5x was 4/5, so the
step is too coarse for Remnant; **odds now 1.625x** (215 DP). Calibration steps are now 0.125 near the
cliff.

**Logging bug found and fixed:** `TestBattleLog.lostDp` summed `getDisabledCopy()` and
`getDestroyedCopy()`, and a ship can be in both, so DP lost was double-counted (one run showed 266 for a
133-DP fleet; two mirror runs 155 and 179). Now counted once per member id. **DP-lost values recorded
before this fix are unreliable**; wins and exchange are unaffected.

### Phase 0 complete (2026-10-31): baseline set

Remnant at 1.625x (215 DP, run key `@1.63`): 2/5, settled. All deployed in full. DP lost now stays
within each fleet's size, so the double-count fix works.

**Baseline the commander must beat (vanilla FortySecond, 133 DP, no officers, battle size 400):**

| mission | odds | vanilla FortySecond wins | commander bar |
|---|---|---|---|
| `xlii_test_mirror` | 1x | 1/5 (vs the no-orders autopilot side) | >= 70% |
| `xlii_test_hegemony` | 1.5x (196 DP) | 2/5 | >= 70% |
| `xlii_test_remnant` | 1.625x (215 DP) | 2/5 | >= 70% |

Phase 0's pass test is met: the harness works end to end and the vanilla baseline is recorded per
opponent. Next: Phase 1 probes.

## Phase 1 progress

### Command blocking, read from the engine (decompiled `combat/entities/Ship`, 2026-10-31)

Settles half of probe 1 without a run:
- `giveCommand` queues a command; `blockCommandForOneFrame(cmd)` adds its type to a per-frame
  blocked set. When the ship processes its queue, **every queued command of a blocked type is
  removed - ours included** (only an engine-internal flag exempts a command; `giveCommand(ShipCommand,
  ..)` never sets it). The blocked set is cleared after each frame.
- Duplicate command types collapse to one. `DECELERATE` and `ACCELERATE_BACKWARDS` exclude each
  other (first queued wins). With no thrust command and speed above max, the ship decelerates itself.
- **So "block everything, then issue ours" cannot work.** The method is: let vanilla's AI advance
  (weapons, shields, systems, and its own movement), then **block only the movement commands we do
  not want and issue the ones we do**; vanilla's duplicates of ours collapse harmlessly. Opposite
  turns/strafes must be blocked explicitly, or both would be queued.

### Probe 1-2 built (split control + steering, 2026-10-31, untested in game)

**First run crashed (2026-10-31): vanilla's ship AI cannot be wrapped.** `BasicShipAI.advance` starts
with `if (ship.getAI() == this || ship.getAI() is a ShipAIWrapper whose getAI() == this)` and throws
"is being controlled by an AI that is assigned to something else" otherwise (decompiled
`BasicShipAI.java:269`). A `ShipAIPlugin` of ours that delegates to `createDefaultShipAI` is therefore
impossible. **Rebuilt:** vanilla's AI stays installed as the ship's AI; `ProbeSteering` (not a
`ShipAIPlugin`) is advanced every frame by `ControlProbe` and only blocks/issues movement commands.
Blocks are read when the ship processes its queue, so plugin order costs at most a frame. The
`lostSeconds` check was dropped (nothing replaces the AI now). Text below describes the first build;
the steering itself is unchanged.

Package `combat/probe` (removable once answered), mission `xlii_probe_control` (mirror fleets; the
ledger records it under its own key):
- `ProbeShipAI implements ShipAIPlugin`: delegate = `createDefaultShipAI(ship, new ShipAIConfig())`,
  advanced first every frame; then steering, which blocks the unwanted movement commands and issues
  the wanted ones. Rotation: turn towards the wanted facing, braking when the stopping angle
  (w^2 / 2 x turn deceleration) reaches the remaining angle; 3 deg tolerance. Translation: arrive
  behaviour, wanted speed = min(max speed, sqrt(2 x deceleration x (dist - 150))), velocity error
  split into ship-frame forward/lateral with a 15 u/s deadband; DECELERATE when no thrust is wanted.
  Steering is skipped while retreating. Assumes TURN_LEFT = counter-clockwise = facing increases
  (a wrong sign shows as facing error growing).
- `ControlProbe`: wraps every owner-1 ship on first sight; line abreast 2500 ahead of our starting
  centre, perpendicular to the axis towards the enemy; held 40 s, then shifted every 20 s through
  {lateral, forward} = (0,0), (2000,0), (2000,-1500), (-2000,-1500), (-2000,0), repeating; facing =
  nearest enemy. Per-second rows `DraconisProbe,row,...`; at combat end per-ship
  `DraconisProbe,summary,side,ship,firing,shieldUnderFire,arriveMedian,arrived,missed,holdErr,
  facingErr,lostSeconds,usPerFrame` and per-side `DraconisProbe,sideSummary,side,firing,shieldUnderFire`.
  firing = share of seconds with a non-missile weapon firing while an enemy is inside gun range;
  shieldUnderFire = share of seconds hit with the shield up (shielded hulls only). The opposing side
  (identical hulls, plain vanilla) gives the reference values.

Pass (yes/no): firing and shieldUnderFire close to the vanilla side's; ships arrive and hold
(arriveMedian well under 20 s, holdErr a few hundred units, facingErr small); lostSeconds 0;
usPerFrame small.

### Probe 1-2 result (5 runs, 2026-10-31): split control works; steering works, big ships are slow

Per-side summaries (share of in-range seconds firing / share of hit seconds with shield up):

| run | probe side firing | vanilla side firing | probe shield | vanilla shield |
|---|---|---|---|---|
| 1 | 0.60 | 0.70 | 0.74 | 0.67 |
| 2 | 0.72 | 0.68 | 0.72 | 0.72 |
| 3 | 0.76 | 0.81 | 0.80 | 0.70 |
| 4 | 0.65 | 0.79 | 0.75 | 0.84 |
| 5 | 0.67 | 0.76 | 0.80 | 0.82 |
| pooled | ~0.69 | ~0.74 | ~0.76 | ~0.76 |

- **Probe 1 (split control): yes.** With our steering on, vanilla still fires (slightly less, plausibly
  because we hold a rigid line and face the nearest enemy rather than vanilla's choice) and shields
  exactly as often as the identical vanilla-flown hulls.
- **Probe 2 (steering): yes, functionally.** Facing error 2-8 deg for most hulls (Alwaid 3-20), so
  TURN_LEFT = counter-clockwise is right. Frigates/destroyers/Shaobi reach points in 10-17 s and hold
  within ~300-600. Juza and Alwaid almost never reach a point inside a 20 s phase (holdErr 1500-1900):
  the schedule asks for shifts of 2000-4000 units sideways/backwards while facing the enemy, i.e. on
  strafe/reverse thrust. While far from the point, average speed was only 13-49% of each ship's peak
  observed speed (peaks include system boosts), so this is mostly physics, not a steering fault; not
  separated further (max speed was not logged). **Design lesson: moving a big ship sideways or
  backwards while keeping its guns on the enemy is slow; the commander's planning must use realistic
  transit times per hull and heading.**
- **Cost: 0.1-0.6 us per ship per frame** - negligible.
- No crashes in 5 runs. The probe side lost all 5 (exchange 0.25-1.40) - expected for a rigid line
  moved on a fixed schedule; outcome was never the question.
- Probe 6 (fighters handed to `pickShipAI`) is moot: we no longer replace any ship AI.

### Probes 3, 7, 8 built (admiral + deployment, commanded warp-in, Transverse Jump; 2026-10-31, untested)

Findings while building (decompiled `CombatFleetManager`): `setAdmiralAI` just replaces a field, and
`CombatFleetManager.advance` calls `admiral.advance(amount)` every frame - nothing else in the engine
reads it, so vanilla's per-frame deployment (`AdmiralAI` -> `G` helper, see `admiral-ai.md`) stops when
it is replaced. Where vanilla's admiral is created and whether the opening wave is already deployed
before a combat plugin's first frame is not yet known - the probe logs it. The Transverse Jump triggers
on `ship.isDirectRetreat()` (`XLII_SystemHullModBase.WarpDriveScript`) and refunds 1 command point on
completion; the API offers `CombatTaskManagerAPI.orderRetreat(member, useCommandPointIfNeeded, direct)`
and `ShipAPI.setRetreating(retreating, direct)`.

**`XLII_WarpInScript` change (production, behaviour unchanged unless used):** commanded mode -
`holdForCommand()` sends the ship to the off-map hold and makes it skip the immediate warp-in and its own
choice of arrival; `commandArrival(point, facing)` starts the normal 9 s telegraph to that point and sets
the arrival facing; `isHolding()`. The script can be attached to any hull (`ship.addListener`).

`CommandProbe` (mission `xlii_probe_command`, mirror fleets): on the first frame logs deployed/reserves/
CP/the vanilla admiral's class, then installs `ProbeAdmiral` (no orders; deploys any reserves along our
edge with `spawnFleetMember`). t=20: Alwaid + both Thubans `holdForCommand` (Thubans get the script
attached). t=40: Alwaid commanded 1500 behind our centre, Thubans 2500 to either side of the enemy
centre, facing it; expected arrival t~49. t=80: one ship `orderRetreat(member, false, true)`, another
`setRetreating(true, true)`. Logs `DraconisProbe3,start|deploy|hold|command|arrived|retreat|gone|state|end`;
`state` every 5 s has `assigned` (ships with a task-manager assignment - should stay 0 without vanilla's
admiral), `retreating`, `fullRetreat`, `cp`, `admiralCalls`, `admiralIsOurs`.

### Probes 3, 7, 8 result (5 runs, 2026-10-31): all three work

- **Probe 3 (admiral replacement, deployment): yes, fully.** At the plugin's first frame (t=0.00)
  **nothing was deployed yet** (deployed 0, reserves 7, vanilla `AdmiralAI` installed). After
  `setAdmiralAI(ours)`, our admiral deployed all 7 at t=0.0 at the chosen points and facing with
  `spawnFleetMember`; 0 in reserve at t=10. So the commander owns the opening deployment too.
  `assigned` stayed 0 all battle except 1 for a moment right after the retreat order (the order's own
  assignment); no vanilla retreats, never full retreat. `admiralIsOurs` true throughout.
- **Probe 7 (commanded warp-in): yes.** `holdForCommand` at t=20 pulled the Alwaid and both Thubans
  (script attached to non-capitals) off the map; `commandArrival` at t=40 brought them in at
  t=49.1-49.7 (expected 49.0, the 9 s telegraph), position error mostly 24-31 units (162-369 when
  `findClearArrival` moved the point off another hull); all alive and fighting after arrival, the
  Thubans on the enemy's flanks.
- **Probe 8 (Transverse Jump trigger): yes, both ways, no command point spent.**
  `orderRetreat(member, false, true)` and `setRetreating(true, true)` both gave retreating=true,
  direct=true with CP unchanged (5 -> 5); the jump completed after the charge time (Juza ~8 s,
  Alwaid ~10 s) and the ship left play.
  - **Bug to fix when the commander uses jumps:** `WarpDriveScript.onWarpComplete` refunds 1 CP
    unconditionally (5 -> 6 -> 7 here), so a jump the commander triggers without spending a CP
    hands the side a free CP. Refund only when one was actually spent.
  - Jumped ships do not appear in `getRetreatedCopy()` (retreatedTotal 0) and are not counted as
    lost; worth checking how they are treated after a campaign battle before relying on it.
- Outcome: the probe side lost all 5 (it gave away two ships at t=80), irrelevant here.

Remaining probes: 4 (allied deployment - needs a campaign battle with a Draconis ally) and 5 (wing
control - carriers).

### Probe 5 built (wing control, 2026-10-31, untested)

From decompiled `ai/E` (vanilla carrier logic): it changes the pull-back state **only by issuing the
toggle command `PULL_BACK_FIGHTERS`**, and honours a force target only while
`getForceCarrierTargetTime() > 0` (then it sets `CARRIER_FIGHTER_TARGET` and skips its own regroup,
carrier-defence and range logic). So: block `PULL_BACK_FIGHTERS` every frame, set the state with
`setPullBackFighters`, and refresh `setForceCarrierTarget` + `setForceCarrierTargetTime(1)` every frame.

`WingProbe` (mission `xlii_probe_wings`, mirror fleets, AI-side carriers = Alwaid and Shaobi): 0-30 s
vanilla; 30-50 recall; 50-70 strike the enemy Alwaid; 70-90 the enemy Juza; 90-110 force target on our
own Juza (escort?); then release. Per carrier per phase `DraconisWing,summary,carrier,phase,samples,
pullMismatch,outShare,meanDist,nearShare,damageOnTarget,damageElsewhere` (outShare = fighters out and not
returning/landing over wing members; nearShare = in-play fighters within 1000 of the target's edge;
damage = fighter-sourced hull+armour+shield damage). Rows `DraconisWing,row,...` per second.

### Probe 5 result (3 runs, 2026-10-31): wing control works, with two surprises

Damage by our fighters during each forced phase (on the forced target / elsewhere):

| run | Alwaid strikeA | Alwaid strikeB | Shaobi strikeA | Shaobi strikeB |
|---|---|---|---|---|
| 1 | 16940 / 61 | 10113 / 480 | 1201 / 88 | 1017 / 229 |
| 2 | 2885 / 26 | 3146 / 80 | 0 / 3483 | 1592 / 1224 |
| 3 | 8024 / 113 | 1707 / 0 | 1365 / 2128 | 1068 / 786 |

- **Pull-back control: the state holds** (`pullMismatch` 0 in every owned phase) once
  `PULL_BACK_FIGHTERS` is blocked. **Surprise 1: pull-back does not dock the wings.** `outShare`
  stayed 1.00 through every recall phase, while fighter damage fell to 0-120: pulled-back fighters
  disengage and stay out near the carrier rather than landing. Docking to rearm/repair goes through
  the returning logic (`FighterWingAPI.orderReturn(fighter)`), which the probe did not use.
- **Force target: yes.** The Alwaid's wings put 95-99% of their damage on the forced target and
  switched cleanly at t=70. The Shaobi's are weaker and mixed (40-90%; in one run 0 on target with the
  wings ~3000 away and fighting elsewhere) - per-wing behaviour (interceptors, range) matters.
- **Surprise 2: a friendly force target does not make an escort.** Wings set on our own Juza gathered
  near it (nearShare 0.5-0.8, mean 500-1100) and went passive (13-737 damage elsewhere). An escort that
  actually protects will have to force-target the enemies threatening the escorted ship.
- No crashes. Every owned phase leaves vanilla's regroup/carrier-defence/range logic off (force target
  set) - those safeguards are ours to build in the wing layer, as planned.

**Phase 1 status:** probes 1, 2, 3, 5, 7, 8 answered; 6 moot; 4 (allied deployment, needs a campaign
battle with a Draconis ally) deferred until the commander handles allied battles.

## Phase 2 progress

### Phase 2 design as built (2026-10-31)

Package `combat/commander`, run only by the dev missions `xlii_dev_mirror` and `xlii_dev_hegemony`
(commander on the AI side, owner 1; the ledger records these runs under arm `commander`). Not installed
in campaign battles until Phase 3.

- `CommanderAdmiral` replaces the side's admiral on the first frame (nothing is deployed yet, probe 3)
  and deploys every reserve at once in a line along our edge facing the enemy. No orders, no retreat.
  Phase 3 replaces this with real deployment.
- `WorldModel` (rebuilt every 0.5 s; on-map, live, non-fighter, non-module ships of both sides): per
  ship sustained DPS (missiles x0.25 for limited ammo, disabled weapons skipped), effective HP = hull
  + armour rating x4 + shield buffer ((max - current flux) / flux per damage; 0 when overloaded or
  venting), zone = longest non-missile range + collision radius, max speed. Enemy clusters by
  single link at 2000 units. Local strength ratio = (sum DPS x sum EHP) ours / theirs (Lanchester
  square law: 7 identical vs 6 = 1.36).
- `TaskForce` (decides every 0.5 s): all controlled ships. For each enemy cluster, support = every
  enemy that can reach it (within its own zone + 1500 of the cluster centre); ratio = ours vs support;
  score = ratio / (1 + distance/6000). Modes, with hysteresis:
  HOLD (not threatened, no fight >= 1.2: stay in formation facing the enemy) ->
  ADVANCE (best ratio >= 1.2: line abreast towards the cluster, leader point moves at most 3 s of the
  slowest member's speed ahead of the centroid) -> ENGAGE (within standoff: each ship on an arc around
  the focus target at 0.85 x its own gun range, facing it; ships over 0.7 flux step 800 further out
  until under 0.35) -> BREAK (engaged ratio < 0.75, or threatened with ratio < 0.9: line abreast 2500
  away from the threat; ships face their nearest enemy if it is inside their gun range, else face the
  way they move; at least 8 s). Threatened with ratio >= 0.9 -> ENGAGE (an even fight is accepted
  when it comes to us). Focus = the cluster member with the highest DPS / EHP, kept unless another
  scores 1.5x or it dies.
- `ShipControl` per ship, every frame: the steering from the probe (block unwanted movement commands,
  issue wanted ones); venting is ours - `VENT_FLUX` is blocked unless the ship is over 0.4 flux and no
  enemy can reach it (enemy zone + 300); focus pushed with `setShipTarget` and
  `getShipAI().setTargetOverride`.
- Guard: only ships with owner == the commander's side, not fighters, not stations/modules, never the
  player ship.
- Logs `DraconisCommander,mode|focus|fleet|summary`. Functional checks in the summary: seconds per
  mode; mean spread (distance to centroid); share of member-seconds isolated (no ally within 1500 edge
  to edge); share of our damage on the focus target while engaged; breaks, and whether the nearest
  enemy was further away 10 s after each break began.

### Phase 2 first run (dev mirror, 1 run, 2026-10-31): ships turned their backs; ratios broken

Author: "all ships after engagement face backwards and die". Lost 133 DP to 6; 175 of 398 s in BREAK.
Three faults, all fixed (untested):
1. **Infinite DPS.** `XLII_flarelauncher` (system flare launcher) reports infinite sustained DPS (zero
   refire cycle; known from attempt 2, left as data by author decision). One such weapon made a
   side's power infinite: inf vs inf = NaN, and once that ship died finite vs inf = 0.00, which tripped
   breaks ("engaged ratio 0.00"). `WorldModel.dps` now skips non-finite values; a NaN ratio counts as 1.
2. **Facing while breaking off.** A ship faced its travel direction unless an enemy was inside its
   own gun range, so it turned its back on enemies that out-ranged it. Now it faces its nearest enemy
   while either could reach the other + 500, and turns away only when nothing can hit it.
3. **Focus too deep.** Focus was the best DPS/EHP in the cluster regardless of position - the enemy
   Shaobi at the back - so the arc formed around it inside the enemy group (focusShare 0.00). Score is
   now divided by (1 + distance beyond our mean gun range / 1500).

### Phase 2 second run (dev mirror, 1 run): no more turning away, but flux-locked and toothless

Dealt 18,656 / taken 94,958 (0.20); lost all 133 DP for 6. In the first 15 s of ENGAGE (t=102-117) we lost
3 ships and the enemy none; ships over 0.7 flux rose 0 -> 3 -> 6 and **vents stayed 0 all battle**;
focusShare 0.05. Two of our own rules:
1. **Venting blocked unless nothing can reach the ship** - in a mirror every enemy has our reach, so it
   never happened; our ships sat flux-locked while vanilla's vented. **Venting returned to vanilla**
   (no longer blocked); ours still adds a vent when the ship is safe. Owning venting needs a rule that
   beats vanilla's first.
2. **Focus forced on every ship** even out of range, so groups that fire at the ship's own target sat
   idle. Now pushed only to ships within gun range + 200 of it (LazyLib edge distance).
Fleet line gained `meanFlux`, `firing` (ships with any weapon firing) and `venting`.

### Phase 2 third run (dev mirror, 1 run): venting fixed, still losing; leash added

Dealt 36,314 / taken 109,254 (0.33), all 133 DP lost for 17. Venting now happens (meanFlux 0.2-0.6), 3-6
ships firing - weapons and flux are no longer the problem. The model rated the fight 2-3x in our favour
throughout while we lost steadily, so something costs far more than the model sees. Most likely: we
took **all** movement and facing in ENGAGE, which removes vanilla's close-range competence - turning
shields and guns to whatever is hitting the ship (other enemies wrap around our arc), dodging, backing
off, bringing broadsides to bear.

**Change (stated to the author as a shift in how much the ship layer takes): leash in ENGAGE.** The
commander still decides where every ship fights (its arc slot); within 700 of it vanilla moves and turns
the ship freely; beyond, our steering pulls it back (translation only), taking facing too beyond 2.5x
the leash. HOLD, ADVANCE and BREAK stay fully ours. `ShipControl.freeRadius` / `controlFacing`.
Also fixed: dead ships stayed in `recovering`.

### Phase 2 fourth run (leash) and the restructure (author decision, 2026-10-31)

Leash run: dealt 47,189 / taken 111,545 (0.42), 133 DP lost for 11 - best so far (0.13 -> 0.20 -> 0.33 ->
0.42) but still a clear loss. 94 s holding at the start, 164 s in BREAK (3 ships lost in 4 s at t=118 as
the rigid line reversed under fire), 86 s fighting. Author: "just having the ships waiting to die does not
help... they do not manoeuvre, position or do much of anything outside of their line." Diagnosis: the
design was built on formation slots and treated contact as something to hold or flee; restructure, not
tune. Supporting point: in the baseline mirror, vanilla ships with **no orders** beat vanilla's admiral
4 of 5 - the individual ship AI is the strongest piece, so the commander should give ships intent.

**Restructured tactical layer (built, untested):**
- `TaskForce` modes are now **ATTACK** and **REGROUP** only (HOLD/ADVANCE/ENGAGE/BREAK removed). ATTACK
  the best local fight at ratio >= 0.9 (initiative: no waiting); keep it down to 0.75; switch only for a
  score 1.3x better. Otherwise REGROUP. The **anchor** moves at most the slowest member's speed per
  second: ATTACK - towards a point on our side of the target cluster at the group's standoff (mean of
  members' preferred gap: halfway between their reach and ours when we out-range them by >= 250, else
  0.85 x our range); REGROUP - 1500 away from the enemy centroid.
- Per-ship intent (`ShipControl`, evaluated every frame from live positions, priority order):
  out of contact (nearest enemy beyond max(either range) + 1500) -> SLOT (full control, line abreast
  through the anchor facing the target); too close to the nearest threat -> BACK_OFF (backpedal facing
  it; minimum gap = threat range + 100 when we out-range it by >= 250 = kiting, threat range + 300 while
  recovering flux >= 0.7 until <= 0.35, else none); farther than 2000 from the anchor -> REGROUP (pull
  back, facing the target; takes facing only beyond 1.5x); farther from the focus than 0.95 x our range
  (kiting: range - 50) -> CLOSE_IN (takes facing only beyond +1500); otherwise **FREE** - vanilla flies it.
- Venting: vanilla's own, plus ours when nothing can reach the ship. Focus pushed only within gun
  range + 200.
- Logs: fleet line counts ships per action (free/slot/backOff/regroup/closeIn) and the anchor gap;
  summary gives attack/regroup seconds and the share of ship-seconds per action, plus spread,
  isolation and focus share (now over the whole battle).

### Restructured layer tested (mirror + Hegemony, 1 run each), then stripped down (2026-10-31)

| mission | commander exchange | DP lost ours/theirs | vanilla FortySecond baseline |
|---|---|---|---|
| mirror | 0.48 | 133 / 43 | exchange median 0.46, 1/5 wins |
| Hegemony 1.5x | 0.97 | 133 / 42 | exchange median 2.60, 2/5 wins |

Mirror now plays like vanilla's admiral (both lose to no-orders vanilla); Hegemony clearly worse than
vanilla. Cohesion works (spread 540-780, ~0 isolated). Our steering was active ~2/3 of ship-seconds
(free 25-33%; slot 15-32%, backOff 18-21%, closeIn 21-27%). Focus share only 4-14%, so close-in dragged
ships towards a target the group was not fighting. Mode flipped ATTACK/REGROUP constantly (regroup about
half of each battle). Read: every intervention costs more than it gains, as in attempts 1-2; only the
protective ones look worth keeping.

**Strip-down (built, untested):** `ShipControl` keeps SLOT (out of contact), BACK_OFF (kite / recover)
and REGROUP (cohesion); CLOSE_IN and focus pushing (`setShipTarget`, `setTargetOverride`) removed, so
vanilla chooses targets. `TaskForce` has no focus; the fought cluster is tracked by one member ship.
ATTACK at ratio >= 1.0, kept down to 0.6, at least 10 s per mode.

**Floor check (`xlii_dev_floor`, arm `floor`):** `Commander(side, shipControl=false)` - only the
deploy-everything admiral (no orders, no retreats), ships fly vanilla. In the mirror this should play
like no-orders vanilla (~even). If it does not, deployment or admiral replacement costs us before any
tactics run. `TestMissions.define(api, id, opponent, arm)` takes the arm.

### Floor check and strip-down results (2026-10-31) - the floor wins the mirror 5/5

| arm | mission | runs | wins | exchange |
|---|---|---|---|---|
| **floor** (our deploy-all admiral, no orders/retreats, ships pure vanilla) | mirror | 5 | **5** | 9.93 / 5.09 / 3.66 / 2.29 / 5.48 (DP lost 0-29 vs 67-127) |
| stripped commander | mirror | 2 | 1 | 0.45 / 1.91 |
| stripped commander | Hegemony 1.5x | 2 | 1 | 2.26 / 0.77 |
| vanilla (vanilla admiral) - Phase 0 | mirror | 5 | 1 | median 0.46 |
| vanilla (vanilla admiral) - Phase 0 | Hegemony 1.5x | 5 | 2 | median 2.60 |

- **The floor crushes the mirror: 5 of 5, median exchange 5.1, losing 0-29 DP.** So the AI side's mirror
  deficit (1/5 under vanilla) came entirely from **vanilla's admiral** - its orders and retreats - and
  replacing it with "deploy everything, no orders, no retreats" turns the same ships into clear winners.
  It even beats the no-orders opponent rather than drawing (deployment all at once in a line, or
  something on the autopilot side; not separated). Consistent with attempt 1 ("lost to its own fleet with
  no orders").
- **The stripped commander still subtracts value:** mirror 1 of 2 (0.45, 1.91) against the floor's 5 of 5.
  Vanilla flew our ships freely 57% of ship-seconds now (formation 18-24%, back-off 8-13%, regroup
  11-12%); every remaining intervention is a candidate cost. Mode flapping is gone (attack 349-384 s).
- **Consequence for the plan:** the floor is the real baseline the commander must beat, and in the mirror
  it may already clear the 70% bar on its own. The Hegemony and Remnant odds were calibrated against
  vanilla's admiral, so the floor needs measuring there too before the commander can be judged.

## Phase 2 re-plan (2026-10-31): build on the floor (superseded by section 11)

**Why:** the floor (our deploy-everything admiral, no orders, no retreats, ships pure vanilla) won the
mirror 5/5 with a median exchange of 5.1; every commander version so far subtracted from it. So the
commander is rebuilt as **the floor plus additions**, and each addition must beat the floor clearly or
it is removed.

**Mission cleanup:** probe missions and `combat/probe` deleted (Phase 1 answered; results above); dev
missions deleted. Three missions remain - `xlii_test_mirror`, `xlii_test_hegemony`, `xlii_test_remnant` -
and each picks its own arm: `TestRunLedger.ARMS` lists the arms, each run gets the one with the fewest
finished runs (first on a tie), the briefing shows per-arm runs/wins and the next arm. Experiment
`phase2-v1`. Arms: `floor` = `Commander(1, false)`, `commander` = `Commander(1, true)`, `vanilla` = no
plugin (Phase 0, not run any more).

**Steps:**
1. **Floor calibration.** `ARMS = {floor}`. 5 runs each of Hegemony (1.5x) and Remnant (1.625x); step the
   odds (0.25, or 0.125 near a cliff) until the floor wins ~2 of 5. If the floor still wins at 2x (the
   most that fits battle size 400 with a 133-DP FortySecond), shrink the FortySecond fleet to make room.
   The mirror is saturated (floor 5/5) and becomes a regression check: the commander must not drop
   below ~4 of 5 there.
2. **Additions, one at a time.** `ARMS = {floor, commander}`, new experiment name per addition, 5 runs
   per arm in each outnumbered mission (mirror as a regression check). Keep an addition only if it is
   clearly better than the floor - roughly 2+ more wins of 5, or a clearly better exchange in both
   missions; otherwise remove it. Candidate order, most expected value first:
   1. **Pull dying ships out** with the Transverse Jump (saves DP; fix the CP refund bug first).
   2. **Kiting** - only for ships that clearly out-range their threat.
   3. **Warp-in reserve** - hold chosen ships in the off-map hold and warp them onto the flank of a
      fight that is under way.
   4. **Task forces** - 2-3 groups, divide and conquer.
   Wings (old Phase 4) and objectives stay later.
3. The current ship layer (formation, cohesion regroup, flux back-off, kiting in `ShipControl`;
   `TaskForce` ATTACK/REGROUP) stays in the package for now and is cut down to the addition under test
   when step 2 starts: the commander arm must be exactly floor + that one addition.

### Floor calibration done; addition 1 (jump-out) built (2026-11-01, untested)

Floor at the existing odds (experiment `phase2-v1`, 5 runs each, all deployed in full):

| mission | odds | floor wins | floor exchange | vanilla's admiral (Phase 0) |
|---|---|---|---|---|
| Hegemony | 1.5x | 3/5 | 1.57 / 6.83 / 6.49 / 1.18 / 6.43 | 2/5 |
| Remnant | 1.625x | 1/5 | 0.79 / 1.12 / 1.39 / 5.50 / 1.57 | 2/5 |

In the outnumbered fights the floor plays about like vanilla: removing vanilla's admiral matters in the
even mirror (5/5 vs 1/5), not when the fleet is simply outgunned. **Both odds settled as they are**
(author): both leave plenty of room below 70%, and Remnant's cliff sits between 1.5x (vanilla 4/5) and
1.625x, so lowering it risks the wrong side.

**Addition 1 - jump-out (`JumpOut`):** a Draconis ship (has `WarpDriveScript`) at hull <= 0.4 whose hull
loss over the last 5 s (sampled every 0.5 s) predicts death within 2x its jump charge time (5/6/7/9 s
frigate to capital) is ordered out with `orderRetreat(member, false, true)`. Logs `DraconisCommander,jump`
per order and `jumpSummary` at battle end (ordered, out, savedDp, diedCharging, lowHullLostWithoutJump -
low-hull ships that died without being ordered). Jumped ships count as neither lost nor retreated in
`TestBattleLog`, so DP lost already reflects the saving.
- **CP refund fix:** `WarpDriveScript.NO_CP_REFUND_KEY` - the commander sets it on ships it orders out;
  `onWarpComplete` skips the refund for them. Player-ordered jumps unchanged.
- **Commander cut to floor + this one addition:** `TaskForce`, `ShipControl` and `WorldModel` deleted (in
  git history at `62e4dd6`; kiting and task forces will rebuild what they need). `Commander(side, additions)`
  - false = floor, true = floor + jump-out.
- Test: experiment `jumpout-v1`, `ARMS = {floor, commander}`, Hegemony and Remnant, 5 runs per arm; mirror
  optional as a regression check. Keep if clearly better than the floor: ~2+ more wins of 5, or a clearly
  better exchange in both missions. DP lost is the effect most expected.

### Jump-out result (`jumpout-v1`, 20 runs, 2026-11-01): keep - more wins, half the DP lost

| mission | arm | wins | exchange | DP lost (mean) |
|---|---|---|---|---|
| Hegemony 1.5x | floor | 4/5 | 2.63 / 15.6 / 6.79 / 1.32 / 2.51 | 59 / 6 / 29 / 133 / 73 (60) |
| Hegemony 1.5x | commander | 4/5 | 0.78 / 3.67 / 7.18 / 4.13 / 4.08 | 67 / 20 / 23 / 43 / 18 (34) |
| Remnant 1.625x | floor | 0/5 | 0.71 / 1.42 / 1.04 / 1.36 / 0.96 | 133 every run (133) |
| Remnant 1.625x | commander | 2/5 | 0.80 / 3.58 / 1.00 / 3.11 / 0.81 | 43 / 29 / 133 / 29 / 73 (61) |

- Overall 6/10 wins vs 4/10, and **DP lost roughly halved** (mean 48 vs 97). Meets the keep rule (Remnant +2
  wins; DP lost clearly lower in both). All 20 deployed in full.
- **But the jump mostly fires too late:** 44 ordered, only 11 got out, **33 died charging (75%)**. Many
  orders came with predicted time to death 0.2-2 s - less than the 5-9 s charge, so doomed on order. The
  hull <= 0.4 gate plus a 5 s loss window reacts after the burst that kills the ship has started.
  `lowHullLostWithoutJump` was 0 in every run, so nothing is missed - it is the timing.
- Obvious next fix (v2): order earlier - higher hull gate, shorter loss window, and a prediction that
  counts armour/flux, so the order lands while the ship can still survive the charge.

### Jump-out v2 built (2026-11-01, untested)

Order earlier: hull gate 0.6 (was 0.4); danger measured on **hull + remaining armour** (sum of the armour
grid cells), so the armour-stripping phase counts before hull falls; loss window 3 s sampled every 0.25 s
(was 5 s / 0.5 s); predicted time to lose both <= 2.5x charge time (was 2x on hull alone), **3.5x** when the
ship is overloaded or at >= 0.95 flux (shield about to fail). `jump` log line gained `armour` and
`exposed`. Experiment `jumpout-v2`, same A/B (floor vs commander, Hegemony and Remnant, 5 per arm).
Success: clearly more of the ordered ships get out than v1's 11 of 44, and the gain over the floor holds
or grows.

### Jump-out v2 result (`jumpout-v2`, 20 runs, 2026-11-01): earlier trigger did not fix it

| mission | arm | wins | exchange | DP lost (mean) |
|---|---|---|---|---|
| Hegemony 1.5x | floor | 4/5 | 1.10 / 9.48 / 3.06 / 12.45 / 6.33 | 133 / 18 / 43 / 6 / 12 (42) |
| Hegemony 1.5x | commander | 3/5 | 1.75 / 4.65 / 2.89 / 2.05 / 3.52 | 29 / 29 / 37 / 32 / 42 (34) |
| Remnant 1.625x | floor | 1/5 | 1.48 / 9.13 / 1.32 / 0.97 / 1.27 | 73 / 18 / 133 / 133 / 133 (98) |
| Remnant 1.625x | commander | 1/5 | 2.99 / 2.24 / 0.63 / 1.75 / 0.85 | 29 / 43 / 127 / 92 / 62 (71) |

- **Jumps:** 61 ordered, 18 out (30%), 43 died charging. v1 was 11/44 (25%), so not clearly better.
  Thubans are ordered at predicted 2-4 s against a 5 s charge. They go from 0.6 hull to dead faster than
  any window can catch. Larger ships ordered at 8-15 s predicted still die. The charge cuts speed by up
  to 80% and blocks movement, so the ship takes more fire than the prediction assumed. No death times
  are logged, so this is inferred.
- **Wins:** 4/10 vs floor 5/10. Pooled v1+v2: commander 10/20, floor 9/20, so no win-rate gain.
- **DP lost splits by outcome.** In wins the commander loses more (mean 34 vs floor 19), because ships
  that vanilla would have nursed home die charging. In losses it loses far less (mean 64 vs 133).
  It works as insurance, not as a way to win.
- **It abandons fights it is winning.** Both Hegemony commander losses ended with only 29-32 DP lost and
  exchange 1.75 / 2.05. Every ship hit the gate in turn and jumped, which left the field empty.
- **Verdict:** this is not tuning. Ordering a stationary 5-9 s charge while under fire is the flaw.
  Proposed restructure, awaiting author: disengage first (non-direct retreat, vanilla flies the ship
  away), then start the jump once the ship has taken no damage for a short spell. Log time of death for
  ordered ships so the charging-vs-retreating split is measured, not inferred.

### Jump-out v3 built (2026-11-01, untested): disengage, then jump

Same trigger as v2. The order is now a plain retreat, `orderRetreat(member, false, false)`, which vanilla
flies away from the enemy. Once the ship has taken no hull or armour damage for 1.5 s,
`setRetreating(true, true)` starts the Transverse Jump. A ship that reaches the edge first simply
retreats.

New log lines:
- `DraconisCommander,disengage` per order, with a `direct` flag that should read false;
- `jump` when the charge starts, giving `afterDisengage` seconds;
- `lost` per ordered ship that dies, giving its phase (`disengaging` or `charging`), `sinceOrder` and
  `sinceJump`.

`jumpSummary` adds `jumped`, `diedDisengaging` and `diedCharging`. Experiment `jumpout-v3`, same A/B.

**Author's guardrail:** do not chase the jump-out's numbers. It is one piece of a system that has to work
overall. Task forces (for example, defending allies left undefended) build on top of it. Whatever v3
shows, decide and move on to the next addition.

### Jump-out v3 result (`jumpout-v3`, 20 runs, 2026-11-01): much worse. Per-ship jump-out dropped

| mission | arm | wins | DP lost (mean) |
|---|---|---|---|
| Hegemony 1.5x | floor | 5/5 | 11 / 73 / 59 / 59 / 73 (55) |
| Hegemony 1.5x | commander | 1/5 | 78 / 122 / 103 / 133 / 23 (92) |
| Remnant 1.625x | floor | 2/5 | 133 / 32 / 133 / 73 / 133 (101) |
| Remnant 1.625x | commander | 0/5 | 103 / 73 / 103 / 133 / 97 (102) |

- **Ships:** 63 ordered, 11 out, **49 died disengaging** and only 3 died charging. Most died 0.2-1 s
  after the plain retreat order, including ships whose loss rate predicted 5-10 s left. Under a vanilla
  retreat the ship turns its back and runs, so it stops tanking and fighting. That is worse than
  charging in place (v2 got 30% out with the same trigger).
- **Overall:** commander 1/10 against floor 7/10. Clearly worse.
- **The thread across v1-v3:** pulling single ships out mid-fight never won more battles. The only real
  value was v2's DP saved in battles that were lost anyway (64 vs 133). That makes it a fleet-level
  call, "this battle is lost, everyone jumps", which belongs with the commander's retreat policy (5.2),
  not with a per-ship trigger.
- **Decision (per the guardrail, no v4):** remove `JumpOut` from the commander and go back to the floor.
  Keep `NO_CP_REFUND_KEY` in `XLII_SystemHullModBase`, since fleet retreat will need it. Next is
  **task forces**, because the later pieces (defending allies left undefended, the flank warp-in,
  kiting) build on groups. The first build is judged on whether groups form and behave sensibly
  overall, not on win rate.

### Task forces v1 built (2026-11-01, untested): groups through vanilla assignments

**Author decision:** we decide where each group goes and what it does, and vanilla flies the ships.
Groups are moved only through the engine's assignment system; there is no per-ship steering. Every
steering version lost to the floor.

**How vanilla acts on assignments** (decompiled `combat/ai/int`, the order-response module of
`BasicShipAI`, plus `combat/tasks/CombatTaskManager`; decompiled into the scratchpad):
- **Escort** (`LIGHT/MEDIUM/HEAVY_ESCORT`, all the same maneuver): within 2000 of the escorted ship,
  `EscortTargetManeuverV3` stays with it and fights. Farther out, the ship moves to it.
- **`RALLY_TASK_FORCE`, `DEFEND`, `ASSAULT` and similar point jobs:** move to the point and get
  sidetracked into fights when threatened or near. `DEFEND` on a ship keeps 1000 plus radii from it.
- **One task per target:** `addTask` removes any task already on that target, so creating a new task on
  a ship replaces its old one. Ships whose orders point at the old task keep a stale order.
- **`createAssignment` spends a command point** (via `addTask` to `spendCP`) unless the comm channel is
  open. `giveAssignment(..., false)` is free.
- `getAssignmentFor(ship).getTarget()` is the order's target object (the `DeployedFleetMemberAPI`),
  so it can be compared by identity.

**Built:**
- **`TaskForces` (new):**
  - **Forming groups:** up to 3 groups, one per cruiser or capital, largest first (FortySecond test
    fleet: Alwaid and Juza). Other ships join the group with the lowest DP, largest ships first.
  - **Deployment:** the admiral deploys group by group along the line, with one empty slot between
    groups, so each group starts together.
  - **Every 1 s, cohesion:** each group's non-lead ships get `MEDIUM_ESCORT` on the lead. The task is
    created once per lead, then reused.
  - **Every 1 s, jobs:**
    - **engage:** the lead is on search and destroy, as in the floor;
    - **support:** when another group's nearby enemy strength (DP × hull level within 3000 of its lead)
      is more than its own strength, and this group's nearby threat is under 25% of its own, the lead
      escorts the troubled lead and its escorts follow it. Support ends when the helped group's threat
      falls to 70% of its own strength or its lead is gone.
  - **Lead replacement:** if a lead dies, the next biggest ship in the group takes over and the escorts
    re-point to it.
- **`Commander`:** the commander arm now gets `TaskForces` instead of `JumpOut`, which is deleted
  (recoverable at `c5162b9`). The side gets +1000 command points so creating assignments never fails.
- **Logs:**
  - `DraconisCommander,group` at formation;
  - `tf` every 5 s per group: lead, job, ships, own, threat, spread (mean distance of members from the
    lead) and reissued (orders re-given; should stay near 0 once formed);
  - `job` when a job changes, with the reason;
  - `lead` when a lead changes.
- Experiment `taskforce-v1`, same arms.

**Judged on whether it works as a system, not on win rate:**
- groups form;
- spread stays tight;
- reissued stays near 0;
- support fires when one group is outnumbered and the other is idle, and ends when it should;
- the mirror stays at 4/5 or better.

Plan: a couple of watched runs first and read the logs, then the A/B.

### Task forces v1 watched run (1 commander run, Hegemony, 2026-11-01): plumbing works, no decisions to see

- **The plumbing works:**
  - groups formed: TF1 Alwaid + Thuban, TF2 Juza + Shaobi + Errakis + Alruba + Thuban 2;
  - escorts held 400-1000 from their lead all battle;
  - `reissued` was 0 after the first second, so there was no order churn and nothing in vanilla
    overrode our assignments;
  - won, exchange 3.62 (one run, so it says nothing about win rate).
- **The author could not see a difference, and the logs show why.** The `support` job never fired.
  Both groups were engaged with the same enemy blob all battle (threat at or above own strength
  throughout), so neither was ever "free". With both leads on search and destroy they went for the
  same nearest enemies: one fleet, as in the floor. v1 added structure but no decisions.

### Task forces v2 built (2026-11-01, untested): the commander picks targets, and labels show it

- **Enemy clusters:** enemy ships within 2000 of each other, chained. Strength = DP × hull level; the
  core is the strongest ship.
- **Targets, re-planned every 5 s** (or at once when a group's target dies):
  - clusters are taken weakest first;
  - each cluster gets the nearest free group, plus more groups until ours outweigh it 1.5x;
  - groups left over join the first target.

  So one group picks off a weak cluster while another takes the next, and a strong cluster draws
  everything.
- **Lead order:** `INTERCEPT` on the target cluster's core ship. Per the decompiled order module, beyond
  2700 the lead moves straight to the target; inside 2700 the target is forced and the ship fights
  normally. Escorts keep escorting the lead. `support` is removed, because concentrating on a strong
  cluster replaces it.
- **Visible in game:** every 2 s, floating text over each ship in its group's colour: "TF1" on escorts,
  "TF1 > Onslaught" (the lead's target hull) on the lead.
- **Logs:** `plan` when targets change (each cluster's core, ship count, strength, and which groups were
  sent with what total); `tf` every 5 s gains `target` and `targetDistance`.
- Experiment `taskforce-v2`.
- **Risk to watch:** beyond 2700 the lead beelines and is not sidetracked, so it could fly through
  other enemies on the way.

### Task forces v2 watched run (1 commander run, Hegemony, 2026-11-01): the planner split the fleet in front of the enemy

- **Result:** lost, exchange 0.55, opponent DP lost 5. The floor run lost too (1.70).
- **The labels showed, but the author could not tell anything was happening.** Their note: "this is a
  feature that needs a lot of other moving parts working at the same time for it to work."
- **The planner did harm.** At t=36 it sent TF2 (Juza + 4) after a lone Wolf (5 DP) and left TF1
  (Alwaid + Thuban, 66) on the main blob (12 ships, 190). It did the same at t=46 and t=71. Taking the
  weakest cluster first, with a free group for every cluster, splits the fleet whenever one enemy frigate
  strays. There is no notion of "a group that is not attacking must not be left alone against the main
  body".
- **The lesson matches the author's:** groups only pay off together with other parts: a hold/screen
  job, picking off strays only when it is safe, focus inside a group, and fleet-level retreat. Testing
  task forces alone as "floor + one addition" cannot show their value, and that one-addition rule is
  what drove the jump-out loop too.

## Section 11 progress

### Step 1 probes built (2026-11-01, untested)

Task forces v1/v2 committed first (`12df20b` + jar `259c804`).

Mission `xlii_probe_levers`: Hegemony fleets at 1.5x. `LeverProbe` (in `combat/commander`, temporary)
flies the Draconis side with the commander's admiral and +1000 command points. It is recorded in the
ledger under arm `probe`, which never counts towards the A/B arms. The hold variant cycles each
finished probe run (RALLY_TASK_FORCE, then DEFEND, then ENGAGE) and is shown in the briefing.

**Groups:**
- **A:** Juza leads Shaobi, Errakis, Alruba and Thuban 2, the others escorting the lead.
- **B:** Alwaid with one Thuban escorting.

**P1, hold (group A, t < 150):** Juza holds a waypoint 3000 ahead of our line and 2000 to the left.
- Log `DraconisProbe,hold` every 2 s: lead and mean distance from the point, max flux, members with an
  enemy within 1500, the lead's order type, and the nearest enemy to the point.
- **Answer wanted:** does the group stay near the point once enemies arrive, or get dragged off? Does
  it sit at full flux, as in the attempt-1/2 rally finding?

**P2, focus (group A, t >= 150):** Juza intercepts the nearest enemy. The other members get
`setTargetOverride` on that enemy in 20 s windows, on then off.
- Log `DraconisProbe,focus`: onTarget/members, members within 2500 of the target, and whether the lead
  is on target.
- **Answer wanted:** is onTarget clearly higher with the override on than off?

**P3, intercept travel (group B, from the start):** Alwaid intercepts the strongest enemy.
- Log `DraconisProbe,intercept` every 2 s until within 2700: distance, other enemies within 1500, hull,
  flux, its current ship target and order. Then `interceptArrived` with hull and flux.
- **Answer wanted:** does it pass through other enemies, and at what hull cost?

Labels over the leads show each group's current probe job.

### Step 1 probe results, first pass (3 runs, 2026-11-01)

**P1, hold: answered. Use `RALLY_TASK_FORCE`.**
- **Both RALLY_TASK_FORCE and DEFEND hold a waypoint.** The lead reached it by t of about 40. Once
  enemies arrived (from t of about 65-80), the group fought at the point without being dragged off: lead
  within 700-1700 and group mean within 800-1700 for the rest of the 150 s window.
- **Neither pins the ships.** Flux rose and fell with the fighting (RALLY peaked at 0.80, DEFEND at 0.99),
  so the attempt-1/2 "pinned at full flux" finding does not repeat. There, every ship had the order; here
  only the lead has it and the others escort.
- DEFEND lost 2 of 5 while holding and RALLY lost none. That is one run each, so it is no evidence;
  RALLY is picked as the default.
- **ENGAGE on a waypoint is invalid:** `createAssignment(ENGAGE, waypoint)` throws "Invalid engage target
  Waypoint Alpha" and crashed the game (run 3). ENGAGE needs an enemy target.
- **What hold does not do:** keep the group out of reach. A fixed point gets overrun and the group fights
  there. Staying outside reach means moving the point each re-plan, which is part C's logic, not the lever.

**P3, intercept travel: answered. Safe to use.** In both runs Alwaid flew about 9000 to the Legion with
no other enemy within 1500 until the last 3000. It arrived at full hull (flux 0.06 and 0.39), and vanilla
picked up targets of opportunity (Wolves) on the way. The feared beeline through other enemies did not
happen in this layout, because the core sits inside its own cluster and the cluster's edge is reached
first.

**P2, focus: not answered, because the read-out was wrong.** `onTarget` was 0 in every window, with the
override on and off, including for the escorts. In the decompiled `BasicShipAI`, `setTargetOverride` does
force the AI's internal target, even with an escort maneuver active (`forceTarget = true; target =
targetOverride` in `pickManeuver`). But the AI never calls `ship.setShipTarget`, so `getShipTarget()`
does not show the AI's target. Re-probe built:
- damage dealt by group A's non-lead members, on the target vs anywhere else, per 15 s window, override
  on and off (`DraconisProbe,focusWindow` with `share`);
- target = the biggest enemy within 3000 of the lead (not the nearest, which picked a darting Wolf);
- attack from t = 90 (was 150), so more windows run while members are still alive;
- P1 fixed to RALLY_TASK_FORCE; the ENGAGE variant removed.

### Step 1 probe results, second pass (3 runs, 2026-11-01): P2 focus does not work. Part D dropped from the slice

| run | override on: share of members' damage on target | override off |
|---|---|---|
| 1 (target a Lasher, then the Legion) | none / 0.00 / 0.00 / 0.00 | none / none / 0.00 / none |
| 2 (Legion) | 0.61 / 0.00 / 0.00 / 0.00 / 0.00 | 0.00 / 0.00 / 0.00 / 0.00 / 0.00 |
| 3 (Legion) | 1.00 (342 damage) / 0.13 / 0.00 | 0.61 / 0.00 / 0.00 |

- **No lift from the override.** The two windows with real damage on target were one "on" (0.61) and one
  "off" (0.61), both in the first window after the attack started. That was simply when the target was
  the nearest thing.
- **Likely reason:** the AI's target drives maneuvering, but autofire weapons pick their own targets. An
  escort stays by its lead and shoots whatever is in arc.
- **Decision (no probe loop):** focus inside a group (part D) is dropped from the slice. Groups already
  fight the same cluster because they escort their lead. A possible later lever is `ship.setShipTarget`,
  which autofire may prefer; it is unprobed and is not part of the slice.
- **Probe removed:** `LeverProbe`, `xlii_probe_levers`, `TestMissions.defineProbe` and
  `TestRunLedger.runs` deleted. The probe was never committed.
- **All probe runs lost badly** (exchange about 0.5). Expected: the probe spends a third of the fleet
  holding a point and sends the capital off alone.

### Step 2 built (2026-11-01, untested): battle picture and labels, no change to orders

- **`BattlePicture` (new, part A):**
  - enemy clusters (within 2000, chained), each with strength (DP × hull), core (strongest ship),
    weighted centre, and reach (longest non-missile weapon range);
  - **main body** = the strongest cluster;
  - **stray** = another cluster whose closest ship is more than main reach + 1000 from every main-body ship.
- **`TaskForces` stripped back to groups plus picture:**
  - the v2 target planner is gone, and leads are on search and destroy as in the floor;
  - each group gets a local balance: our strength within 3000 of the lead over the enemy's.
- **Labels every 2 s:**
  - "MAIN BODY (n)" in red over the main body's core;
  - "STRAY" in orange over every stray ship;
  - our leads show "TF1 1.4x" (their balance, or "clear"), and escorts show "TF1".
- **Logs:**
  - `DraconisCommander,picture` every 5 s: cluster count; main core, ship count, strength and reach; every
    other cluster tagged stray or near, with its gap to the main body;
  - `tf` gains `balance`.
- Experiment `slice-step2`. A watched check, not an A/B.
- **Check (author, watching):** does "MAIN BODY" sit on what is obviously the enemy's main fleet, and are
  the ships marked STRAY genuinely off on their own? Are the TF balance numbers believable: above 1 when
  a group is clearly winning its local fight, below 1 when it is swarmed?

### Step 2 runs (4 Hegemony runs, 2 per arm, 2026-11-01): what the logs show

The arms split 1-1 each; that means nothing, as a watched check.

- **The enemy is one cluster for the opening 80-130 s.** Hegemony advances as a single blob (13 ships,
  reach about 1650). After that, picture lines show 1 cluster 40-50% of the time, 2 clusters 30-40%, and
  3-4 rarely.
- **Strays are few and small:** single frigates and destroyers (Hammerhead, Lasher, Brawler, Wolf), a
  Falcon pair, and the **Condor**, a carrier hanging back, which is the most frequent stray in run 2.
  "Pick off" will rarely fire in this matchup. Concentrate and hold carry the opening.
- **Flaw 1, a stray behind the main body is not catchable.** The Condor is flagged stray by its gap
  (more than main reach + 1000), but it sits behind the main body, so reaching it means crossing the
  main body's guns. A stray must also be reachable from the group without passing within main reach.
- **Flaw 2, the main body's label flickers.** The core flips between Legion and Onslaught (similar
  DP × hull) every few seconds, so "MAIN BODY" jumps between ships. It is cosmetic now, but the plan will
  need a stable main body: keep the previous main unless another cluster is clearly stronger.
- **Balance numbers move sensibly:** 0.5x-2.1x, falling when a group loses ships (TF2 1.6x to 0.5x after
  losses at t of about 250) and rising as the enemy dies.
- **Awaiting the author's visual check** (does it match the screen?) before step 3.

### Step 2 accepted; step 3 built with the visual debugger (2026-11-01, untested)

The author watched step 2 and judged it "looked fine". Two flaws to fix, then step 3. The author's note:
the legacy system's best tool was an advanced visual debugger (threat ranges, task grouping, role, job
drawn on screen), not text. Built as `CommanderOverlay`.

**Picture fixes (`BattlePicture`):**
- **Stable main body:** the cluster overlapping most with the last main body stays main while it has at
  least 0.75x the strongest cluster's strength. The core stays the same ship while it has at least 0.75x
  its cluster's strongest.
- **`catchable(stray, from)`:** the straight line from the group to the stray's nearest ship must stay
  further than main reach from every main-body ship. This rules out the Condor-behind-the-main-body case.
- Clusters gain `radius`, used for hold points and the overlay rings.

**Step 3 (`TaskForces`): parts B, C and E wired together. Part D was dropped after P2.**
- **Stance, planned every 5 s, held at least 10 s:**
  - **concentrate** (default): every group attacks the main body;
  - **pick off:** a stray that some group outweighs 1.5x and that is catchable from it. The smallest
    group that qualifies goes (ties go to the nearest). Needs at least 2 live groups, and every other
    group holds. Ends at once on: picker gone, stray dead, stray rejoined main, a main-body ship within
    main reach − 500 of the picker, or 45 s;
  - **withdraw:** our strength is under 0.5x theirs and no group has had a balance of 1 or better for
    10 s. Final. Every ship gets a direct retreat (the Transverse Jump), once each, marked with
    `NO_CP_REFUND_KEY`.
- **Jobs (the lead carries the job, the others escort the lead):**
  - **attack:** `INTERCEPT` on the cluster's core;
  - **hold:** `RALLY_TASK_FORCE` on a waypoint at main centre + (radius + reach + 800) towards the lead.
    The waypoint is re-created only when the wanted point moves more than 500, and the old assignment is
    removed;
  - **regroup:** when the group's balance is below 0.8 (ends at 1.0) and another group is live, the lead
    escorts the nearest other lead. Mutual regroup is prevented. Two outmatched groups therefore merge,
    which is concentration.
- **Logs:**
  - `DraconisCommander,stance` on change, with the reason;
  - `job` on change, with balance and the group fallen back onto;
  - `picture` every 5 s, now with the stance;
  - `tf` every 5 s, with job, balance, spread, mainGap (lead's distance to the nearest main-body ship)
    and reissued.

**`CommanderOverlay` (new, a layered rendering plugin added by `Commander` for the commander arm only):**
- each enemy ship's threat circle (longest non-missile range), faint red;
- cluster rings: crimson for the main body, orange for strays, grey for the rest;
- our ships ringed in group colour (thicker on the lead), each escort faintly linked to its lead;
- lead job lines: white line plus diamond to the attacked core, a line plus square to the hold point,
  or a green line to the lead it regroups onto;
- floating text: "TF1 ATTACK Legion 1.4x" on leads, and the stance in white over the biggest ship.

Experiment `slice-step3`.

**Step 3 behaviour checks:** see 11.5.

### Step 3 runs (4 Hegemony runs, 2 per arm, 2026-11-01): the design shows; the decisions are weak

- **Results:** floor won both runs (8.12, 4.32). Commander lost both (1.44, 1.20). In run 2 the
  opponent lost only 14 DP in 398 s, so our fleet barely fought.
- **The author's verdict:** "despite performance we are actually onto something … visually the basics
  of an intelligent design are very much showing."
- **What the logs show went wrong:**
  - **Attack used `INTERCEPT`, which is vanilla's commit mode.** Per `ship-ai.md`, a ship holding an
    INTERCEPT order closes to about 0.7x attack range and skips the danger checks. Every attacking lead
    charged in, which is the opposite of what we want, and likely the main cost.
  - **Pick off chased frigates with the capital group:** a Wolf for 45 s twice (timeout, then again),
    and a Lasher. No speed check, so the picker can never catch a faster stray.
  - **Regroup flaps around 0.8:** the Alwaid group went ATTACK to REGROUP to ATTACK several times.
  - **Withdraw was too eager.** Run 2 withdrew at 23 DP lost with exchange 1.2. DP × hull counted the
    damaged Alwaid as 17. Run 1 withdrew at 72 lost, which was fair.
- **The author's design direction** (shapes the next re-plan):
  1. **Groups have no reasoning:** they group up and shoot the same things, but do not work together.
  2. **Spacing should be a core of the design.** Vanilla ships happily sit inside the range of entire
     fleets. Ours should only take fights they out-range entirely or outnumber, and otherwise stay out
     of reach: "Dark Souls PvP, spacing is everything".
  3. **Advanced tactics are open design space.** For example, a frigate-heavy group leads a capital
     away and the admiral warps a capital in behind it, out of view, for a surprise attack.

## 12. Revision draft: spacing, roles, tactics (2026-11-01, awaiting author review)

Builds on section 11 (vanilla flies; we decide; built as a whole; win rate at milestones) and
replaces its part C ("group jobs") with two new cores.

### 12.1 Core 1, engagement discipline per ship ("spacing")

Every ship, every second, decides which fights it may take:
- **out-ranges the threat:** fight at its own range, outside the enemy's;
- **outnumbers it locally** (our strength in reach over theirs, above a margin): commit;
- **neither:** stay outside every enemy threat circle it cannot beat.

**Levers, all vanilla's ship AI** (from `ship-ai.md`, not yet probed live):
- `ship.getShipAI().getConfig().personalityOverride`, then `cancelCurrentManeuver()`:
  - **cautious or timid** is vanilla's harass mode: it holds at the **enemy's threat range + 50-200**,
    which is exactly "just outside their reach";
  - **steady** prefers its own longest range;
  - **aggressive or reckless** commits.
- `AIFlags.BACK_OFF` to back away to its desired range.
- **Never `INTERCEPT`** for routine attacks (commit mode, see above). The group's target travels by
  waypoint jobs or by the lead's own choice, and the target override only nudges.

The overlay gains each ship's engagement state as its ring colour (out-ranging, committed, staying out)
and highlights the enemy threat circles it is respecting.

### 12.2 Core 2, groups with roles and reasons

- **Groups formed by role** from hull size and speed:
  - **line:** capitals and cruisers plus slow escorts. Anchors and fights at range edges;
  - **skirmish:** fast frigates and destroyers. Bait, screen, and pick off strays they can actually
    catch (speed check).
- **The commander picks each group's job for a stated, logged reason:**
  - the line holds at the edge of the main body's reach and takes only the fights core 1 allows;
  - skirmishers bait a chaser away from its support, towards the line or the edge;
  - skirmishers pick off catchable strays;
  - skirmishers screen the line's flank.
- **Concentration** (both groups on one target) is a decision with a reason, not the default.

### 12.3 Core 3, tactics (after cores 1 and 2 behave)

Combinations built from the jobs plus the commanded warp-in (`XLII_WarpInScript.holdForCommand` /
`commandArrival`, from probe 7, already in the mod):
- **bait and ambush:** skirmishers drag a chaser away, and a held capital warps in behind it, out of
  view range;
- **flank arrival** onto a fight already under way;
- **hammer and anvil:** the line pins, a group hits from the side.

### 12.4 Carried over and fixes

**Kept:**
- the battle picture (stable main body, catchable strays);
- the overlay and labels;
- group forming and escort plumbing;
- the stance (concentrate, pick off, withdraw).

**Fixes:**
- a speed check for any chase;
- regroup hysteresis (wider gap, minimum time);
- withdraw on a measure that does not punish damaged-but-alive ships (for example DP alive plus a
  losing exchange), so it fires only in clearly lost battles.

### 12.5 Steps

1. **Probe P4, spacing levers, one or two watched runs:** live `personalityOverride` switching
   (cautious/steady/aggressive) per ship. Measure distance to the nearest enemy vs that enemy's threat
   range, and whether `BACK_OFF` set by us makes a ship withdraw to range.
2. **Build core 1** on all ships, with the step 3 fixes and the overlay engagement rings. Check visually:
   ships stop sitting inside fleets' range.
3. **Build core 2:** roles and jobs with reasons.
4. **M1** (win rate, whole system vs floor).
5. **Core 3:** tactics, starting with bait and ambush.

## Section 12 progress

### P4 spacing probe built (2026-11-01, untested)

The author approved section 12. Step 3 was committed first (`d6c52b5` + jar `9aa0b54`).

**Mission `xlii_probe_spacing`:**
- Hegemony fleets at 1.5x; `SpacingProbe` (temporary) flies the Draconis side.
- The commander's admiral deploys everything; there are no groups and no orders.
- `TestMissions.defineProbe(api, id, opponent, plugin)` is restored in a generic form. Ledger arm `probe`.

**What it does:**
- From t=40, every ship gets the same setting, cycling every 20 s through: vanilla (no override),
  cautious, timid, aggressive, and backoff.
- **backoff** = steady, plus our `BACK_OFF` flag whenever the ship is inside the threat circle of a
  nearest enemy that out-ranges it.
- The cycle starts at a random mode, logged in `spacingStart`.
- Each change sets `personalityOverride` and calls `cancelCurrentManeuver()`.
- Floating text shows the current mode over every ship.

**Per window, `DraconisProbe,spacing`:**
- meanMargin: distance to the nearest enemy, minus our radius, minus that enemy's longest non-missile
  range (negative means inside it);
- insideShare: share of samples inside at least one enemy circle;
- meanCircles;
- armour plus hull dealt and taken, and the ratio.

**Answer wanted:** do cautious/timid clearly raise the margin and lower insideShare compared with
vanilla, and aggressive lower it? Does backoff push ships out? What does each cost or gain in exchange?

### Divisions mod reviewed (2026-11-04): see `divisions-mod-review.md`

The 4chan mod was released (MIT). Findings:
- **Its win-rate claims (about 89% vs vanilla) come from its own toy 2D simulator, not the game.**
- **Its levers are real and better than ours.** Verified in our decompile:
  - `CAMP_LOCATION` and `ESCORT_OTHER_SHIP` flags are read by vanilla's order module **before**
    task-manager orders. That gives per-ship placement and escort with no tasks and no CP;
  - `MANEUVER_TARGET` is written by vanilla's maneuvers, so it reads out the AI's real target;
  - its per-ship standoff band (`BACK_OFF` + `DO_NOT_PURSUE` + `CAMP_LOCATION` slot inside 0.82x
    standoff, `HARASS_MOVE_IN` outside it) is a concrete recipe for core 1 (spacing).
- **Proposed:** fold these flags into P4 before it is run.

### P4 gains a flag-steered standoff mode (2026-11-04, untested)

The five Divisions ideas were added to `TODO.md` (author request).

`SpacingProbe` now has 6 modes (a 120 s cycle); the new one is **standoff**. It sets no personality
override. Every 0.25 s each ship gets flags with a 0.85 s TTL, so they lapse soon after the window ends:
- **Reference:** the nearest enemy.
- **Standoff distance:** own reach, or max(own reach, 1.06x the enemy's reach) when the enemy out-ranges
  us or we are outmatched (our strength within 2500 / theirs below 0.95). Plus our collision radius.
- **Closer than 0.82x standoff** (0.92x outmatched): `BACK_OFF` + `DO_NOT_PURSUE` + `CAMP_LOCATION` on
  the slot straight back from the enemy at standoff distance, and clear `HARASS_MOVE_IN` /
  `DO_NOT_BACK_OFF`.
- **Within 1.08x:** `DO_NOT_PURSUE`.
- **Beyond, not outmatched, flux under 0.35:** `HARASS_MOVE_IN`.
- **Outmatched frigates and destroyers:** always `DO_NOT_PURSUE`.

The `spacing` log line gains `backingShare` and `nudgedShare`. The source is credited in the class
javadoc (MIT, reimplemented, not copied).

**Risk to watch:** `CAMP_LOCATION` makes the move-to-point maneuver `U` the ship's maneuver, so a
backing ship may turn its back to fly to the slot. Watch whether standoff ships keep their guns on the
enemy.

### P4 spacing probe result (5 runs, 2026-11-04): timid wins clearly; flag standoff v1 does not

Two runs were on the 5-mode build and three on the 6-mode build with standoff. Results are pooled per
mode over 20 s windows with at least 3 of our ships alive:

| mode | windows | mean margin outside nearest enemy's reach | share inside any enemy circle | dealt | taken | exchange |
|---|---|---|---|---|---|---|
| timid | 17 | 828 | **0.11** | 361k | 29k | **12.3** |
| cautious | 15 | 624 | 0.18 | 276k | 48k | 5.7 |
| aggressive | 16 | 640 | 0.23 | 262k | 54k | 4.9 |
| backoff (steady + our `BACK_OFF`) | 16 | 485 | 0.23 | 272k | 111k | 2.5 |
| standoff (flags) | 9 | 518 | 0.25 | 140k | 34k | 4.1 |
| vanilla | 16 | 482 | 0.28 | 334k | 55k | 6.0 |

- **Live `personalityOverride` works, and timid is the standout.** Timid ships spend under half as much
  time inside enemy range as vanilla (0.11 vs 0.28) and trade twice as well (12.3 vs 6.0), while dealing
  as much damage as any mode. That matches `ship-ai.md`: harass mode holds at the enemy's threat range
  + 50-200 and darts in when the target faces away. It is the spacing behaviour the author described,
  built into vanilla. Cautious comes second.
- **Our `BACK_OFF` alone is the worst trade** (2.5): forced backing off costs damage taken.
- **Flag standoff v1 is no better than vanilla on spacing** (0.25) and trades worse (4.1). Ships were
  backing off 17% of the time and nudged in 30%. The `HARASS_MOVE_IN` nudge probably pulls them back
  into range. 9 windows only.
- **Aggressive is barely closer than vanilla**, so the personalities mostly differ in how far out they
  hold, not in how deep they push.
- **Caveats:** windows are not independent (damage partly follows the previous window's positions), and
  battle phase varies. But timid's gap is large and consistent with vanilla's code; this is not a small
  difference.
- **Direction:** core 1 builds on personality as the base lever: timid by default, switched to a
  committing personality only when a ship out-ranges its threat or clearly outnumbers it locally. The
  standoff flags are set aside (the nudge was probably counter-productive); `DO_NOT_PURSUE` stays
  available for outmatched frigates.

### Core 1 built with the step 3 fixes (2026-11-04, untested)

**`Spacing` (new, core 1):** every second, each of our ships gets a live `personalityOverride` followed
by `cancelCurrentManeuver()`:
- **keep out = timid:** the default;
- **out-range = steady:** within 500 of some enemy's reach, and out-ranging every such enemy by at
  least 100;
- **commit = aggressive:** an enemy is within 2500, and our strength there is at least 1.5x theirs
  (it stays committed down to 1.2x).

Further rules:
- A mode is held at least 5 s, except dropping to keep out, which happens at once.
- Outmatched frigates and destroyers (local balance below 0.95) get `DO_NOT_PURSUE`.
- Spacing is skipped once the stance is withdraw.

**`TaskForces` fixes:**
- **Attack no longer uses `INTERCEPT`** (vanilla's commit mode). The lead rallies (`RALLY_TASK_FORCE`)
  on a point at its own reach from the cluster's edge. Within 800 of it, the rally is dropped and the
  lead fights freely; beyond 2500 it rallies again. Hold uses the same machinery (`movePoint` /
  `moveWaypoint`).
- **Pick off needs speed:** the picker's slowest ship must be at least as fast as the stray's fastest.
- **Regroup hysteresis:** in below 0.7, out above 1.1, at least 15 s in regroup, and a 10 s cooldown
  before regrouping again.
- **Withdraw** needs all of: our deployed DP below 0.5x theirs, our DP lost above theirs, and 15 s with
  no group at a balance of 1 or better. It uses DP, not DP x hull, so damaged ships still count.

**Overlay and logs:**
- Each ship gets an inner ring for its spacing mode: grey keep out, cyan out-range, orange commit.
- The attack rally point is drawn as a square while the lead is still moving, and lead labels say
  "(moving)" until free.
- New log line `DraconisCommander,spacing` every 5 s: ship counts per mode, and mode changes since the
  last line.

Experiment `core1-v1`. The spacing probe is kept for now.

**Watched check:**
- ships keep out of enemy circles unless out-ranging (cyan) or committing (orange);
- leads no longer charge;
- no regroup flapping;
- no withdraw in battles still being won;
- pick off only goes after strays the picker can catch.

### core1-v1 runs (4 Hegemony runs, 2 per arm, 2026-11-04): spacing never got to keep out

- **Results:** floor won both runs (4.64, 22.18). Commander won one (2.22, 73 v 87 DP lost) and lost
  one (1.12; withdrew at t=378 with our DP 41 vs their 164 and 92 lost vs 13, which was a fair withdraw).
- **Spacing was mostly commit.** From first contact (t of about 32-40), 5-6 of 7 ships went aggressive
  and stayed there most of the battle. The commit check compared our strength vs enemies within a flat
  2500. At contact only Hegemony's forward ships are that close, with the main body just beyond, so the
  fleet fought aggressive (the probe's 4.9 mode) instead of timid (12.3). Not a test of core 1 at all.
- **Attack rally churn:** `reissued` hit 10 per 5 s most of the battle, and leads stayed "(moving)".
  The lead was freed only within 800 of its attack point, which it rarely reached while fighting, so
  the rally kept dragging it and was re-given.
- **Regroup:** respected the 15 s minimum, but still cycled every 20-40 s in run 2. Acceptable for now.
- **Pick off:** went after strays it could catch (an Onslaught, a Legion, a Condor), with no frigate
  chases.

### core1-v2 built (2026-11-04, untested): behaviour fixes, not tuning

- **Commit measure** = our strength within 1500 of the ship over the strength of every enemy that reaches
  it or would within 1500 more. Commit at 2.0x or better (ends below 1.5x), and only when actually
  threatened. Frigates' `DO_NOT_PURSUE` also requires a threat.
- **Attack:** the lead is freed at its attack point or once in contact (an enemy within its reach + 500).
  It rallies again only beyond 2500 and out of contact (more than 1500 outside its reach).
- Experiment `core1-v2`.
- **Check:** most ships in keep out (grey) during the main fight, commit (orange) only in clear
  overmatches, and `reissued` near 0.

### core1-v2 run (1 commander run, 2026-11-04) and core 2 groups by role (built, untested)

**core1-v2:**
- **Result:** the commander lost (1.25 exchange over 867 s; opponent lost 24 DP, we lost all 133). The
  floor won (5.04).
- **Spacing now behaves as designed:** on average 2.8 ships in keep out, 0.1 in out-range and 1.5 in
  commit.
- **`reissued` still 5-10 per 5 s.** Not chased (author: "don't endlessly tinker here").

**The author's diagnosis:** the biggest problem is the what and how of each group. DP-balanced forming
gave capital + 1 frigate against everything else, so the fragile fast ships were tied to a slow cruiser
and the capital was unprotected.

**Core 2 v1 (section 12.2):**
- **Groups formed by role:**
  - **line:** capitals, cruisers and carriers, led by the biggest. Test fleet: Alwaid, Juza, Shaobi.
  - **skirmish:** the other frigates and destroyers, led by the biggest of them. Test fleet: Errakis,
    Alruba, 2 Thubans.

  The line deploys first. Late arrivals join their role's group. `MAX_GROUPS` and the DP balancing are
  gone.
- **New job, screen,** the skirmish group's default: its lead escorts the line's lead, and its own ships
  escort it. So the fast ships cover the capital, and the cruiser and carrier escort the capital in the
  line group.
- **Unchanged:** the skirmish group still picks off catchable strays (and with the speed check it is the
  only group that can catch frigates), regroup still overrides, and during a pick off the line holds.
- **Labels:** "TF2 SKIRMISH SCREEN>TF1". Overlay: a line in the group's colour from the skirmish lead to
  the line lead.
- Experiment `core2-v1`.

### core2-v1 run (1 short commander run, 2026-11-04) and core2-v2 (built, untested)

**What the author saw:** the skirmishers just escorted the main group and did nothing; the line group
endlessly retreated.

**What the logs show:** all 7 ships stayed in keep out (timid) the whole battle and never committed.
The whole fleet is roughly 1:1.5 against Hegemony, so the 2x commit test never passes. A fleet that is
timid everywhere backs away from an advancing line forever.

**The probe's lesson was misread.** Timid won 20 s windows inside a battle whose positions the other
modes had set; it is not a whole-battle posture. Screen as the skirmish default meant the escort maneuver
and nothing else.

**core2-v2: two structural changes, no tuning:**
- **Spacing base mode by role:**
  - the line's base is **hold** (steady, its own longest range);
  - the skirmish group's base is **keep out** (timid harass);
  - any ship drops to keep out when threatened and outmatched locally (support/incoming below 0.8, back
    above 1.0);
  - any ship commits when threatened at 2x or better;
  - the out-range mode is folded into hold.
- **Skirmish default job is now flank:** attack the main body from the side. The point is perpendicular
  to the line lead's approach, on the skirmish lead's side, at main radius + skirmish lead reach. It uses
  the attack machinery (rally until in contact or at the point, then free). The main body faces the line,
  and the timid skirmishers dart in when targets face away, which is vanilla harass by design.
- **Screen** only while the line is outmatched (line balance below 1.0, until 1.3).
- Overlay: flank is drawn like attack. Spacing log fields are keepOut / hold / commit.
- Experiment `core2-v2`.

### core2-v3 (2026-11-04, built, untested): escorts released to fight

**Author, watching core2-v2:** the non-lead ships "endlessly sit behind their leader doing nothing while
only 1 or 2 ships fight". Vanilla's escort maneuver keeps an escort by its charge instead of fighting.

**Fix:** escort is now for travelling together only.
- A non-lead ship is **released** (escort order cleared, search and destroy) once an enemy is within its
  reach + 500. It then fights under its spacing mode: steady in the line, timid in skirmish, commit at 2x.
- It goes **back on escort** when out of contact (nearest enemy more than 1500 outside its reach) or more
  than 3000 from its lead.

Experiment `core2-v3`.

### core2-v4 (2026-11-04, built, untested): frigates fight at their range and take openings

**Author, on core2-v3:** "much better", but frigates still do nothing.

**Cause:** the skirmish base was timid, and timid holds outside the *enemy's* reach. Hegemony
out-ranges our frigates, so they stayed outside their own reach too.

**How Divisions handles frigates** (asked by the author):
- no personality changes; frigates fight at vanilla's normal range inside a standoff band;
- each division gets a focus ship via `MANEUVER_TARGET` + `setShipTarget` + target override;
- they commit (`HARASS_MOVE_IN` + `DO_NOT_BACK_OFF`, and pursue at very low flux) only when the target is
  cornered, weak, overloaded, venting or above about 0.78 flux, and their own flux is low;
- lone or outmatched frigates get `DO_NOT_PURSUE` and back off.

**Built, after that:**
- **Base mode for every ship is now hold** (steady). Keep out stays as the outmatched fallback, commit at
  2x as before.
- **Openings (skirmishers only):** the nearest enemy within 2000 that is overloaded, venting, at 0.75+
  flux or below 0.4 hull, while own flux is under 0.5 and local balance is at least 0.6. The skirmisher
  commits (aggressive) and gets that enemy through `MANEUVER_TARGET` + `setShipTarget` +
  `setTargetOverride`, re-checked every second, until the opening closes. An opening skips the 5 s mode
  hold, and the outmatched `DO_NOT_PURSUE` is suspended while taking one.
- **Overlay:** an orange line from a skirmisher to the enemy it is taking an opening on.
- **Spacing log** gains `openingsNow` and `openingsTaken`.
- Credited in the `Spacing` javadoc (MIT, reimplemented).
- Experiment `core2-v4`.

### core2-v5 (2026-11-04, built, untested): capitals never chase frigates

**Author, after 2 core2-v4 runs** (the last not finished): "capital ships should never, under no
circumstances chase frigates". A close match became a loss when the Alwaid chased a Wolf to the other
side of the map. With that fixed, the author is ready to move on.

**Fix:**
- **`Spacing.noFrigateChase`:** a capital whose `MANEUVER_TARGET` (the AI's live target) is a frigate gets
  `DO_NOT_PURSUE`. Once the frigate is outside the capital's reach, the capital is retargeted onto the
  nearest non-frigate enemy (`MANEUVER_TARGET` + `setShipTarget` + target override).
- **`TaskForces.enemyGap`** ignores frigates for capitals, so a capital is never "in contact" with a
  frigate. A capital lead chasing one falls out of contact and, beyond 2500 from its attack point,
  rallies back. A capital escort goes back on escort.
- Experiment `core2-v5`.

**Next, per 12.5:** core 2 is in place, so M1 (the win-rate milestone, whole system vs floor) is next.

### Committed; probe removed; M1 started (2026-11-04)

- **Commits:** `f695fed` "Commander spacing and role-based task forces" + jar `196e732`. This covers core 1
  (`Spacing`), core 2 (roles, flank, screen, escort release), the step 3 fixes and the frigate-chase rule.
- **Probe removed:** `SpacingProbe` and `xlii_probe_spacing` deleted (never committed).
  `TestMissions.defineProbe` reverted.
- **Left alone:** `TODO.md` (author's file, edited at their request) and `FORUM_SUBJECT.bbcode` stay
  uncommitted.

**M1, experiment `m1`:**
- **Runs:** floor vs commander, 5 per arm in each of Hegemony 1.5x, Remnant 1.625x and the mirror (30
  runs).
- **Pass:** at least 4/5 in both outnumbered missions and the mirror at 4/5 or better.
- **Near the floor** (about 2/5 Hegemony-Remnant average) means restructure, not tune.

### The five Divisions ideas built together (2026-11-09, built, untested)

M1 was never run on `f695fed`. The author asked for most of the TODO list to be built in one go
instead of testing each addition, so all five Divisions ideas went in together and M1 (still experiment
`m1`, no rows in the ledger yet) now measures the whole system including them.

- **Directional threat (idea 4), `BattlePicture`:** each enemy ship has a rose: longest non-missile range
  in 24 sectors relative to its facing, each weapon's slot arc widened by the hull's turn in 1 s (at
  most 90 degrees). `reachToward(enemy, point)` reads it. Range only, no damage per sector. The overlay
  draws the rose in place of the threat circle.
- **Stand off (idea 1), `Spacing`:** a new mode, timid. A threatened ship that out-ranges every enemy
  threatening it by 100 holds just outside their reach and gets `DO_NOT_PURSUE`. Commit (2x balance)
  still comes first. Lone frigates and destroyers now get `DO_NOT_PURSUE` too, not just outmatched ones.
  **Not taken:** the `CAMP_LOCATION` slots and the `HARASS_MOVE_IN` nudge, which traded worse than
  vanilla in P4.
- **Flux rotation (idea 2), `Spacing`:** a new mode, rotate (timid + `BACK_OFF` + `DO_NOT_PURSUE`): at
  0.7 flux under threat, with one of ours under 0.5 flux within 1500, until flux is under 0.4. Inside an
  enemy's directional reach a ship under 0.88 flux gets `DO_NOT_VENT`.
- **Priority order with relief (idea 3), `TaskForces.assignJobs`:** regroup, stance order (pick off),
  relieve, screen, role default. Every job change logs `reason=`. **Relieve:** a group with balance of 1
  or more and mean flux under 0.58 attacks the cluster pressing another group whose balance is under 0.7
  (until 1.1), if that lead is within 6000.
- **Routing (idea 5), `BattlePicture.route`:** a group's rally point becomes a waypoint 1.15x wide of
  the main body's radius + reach + 300 when the straight path would cut deeper into that circle than
  the destination lies. `Group.goal` is the job's point, `movePoint` the next leg.
- **Log changes:** the `spacing` line gains `standOff`, `rotate` and `noVent`; `job` lines gain `reason`.
- **Overlay:** threat roses; yellow inner ring for stand off, violet for rotate; green line to a relieved
  lead; a routed waypoint is joined to its goal.

**Risks to watch:**
- **Stand off may look like the core2-v1 retreat:** if the line out-ranges the whole Hegemony front, it
  goes timid and backs away while firing. If the line gives ground all battle, limit stand off to
  skirmishers or drop it.
- **`DO_NOT_VENT` plus rotate:** a ship with no fresh neighbour does not rotate and cannot vent in range
  below 0.88 flux. Watch for ships stuck at high flux.
- **Unverified:** slot arcs for hardpoints and whether `getSlot().getAngle()` is hull-relative as assumed
  (the roses in the overlay will show it at once).

### M1 Hegemony (10 runs, 2026-11-09): commander 3/5, floor 4/5

All 5 commander runs were on the build with the five Divisions ideas (one earlier old-build run in the
log was not recorded in the ledger).

| arm | wins | DP lost per run | DP killed per run |
|---|---|---|---|
| floor | 4/5 | 0, 103, 18, 133 (loss), 29 | 176, 97, 142, 74, 162 |
| commander | 3/5 | 23, 59, 59 (loss), 73, 56 (loss) | 171, 142, 47, 77, 19 |

- **Below the 4/5 bar, not separable from the floor at 5 runs.** The commander's wins cost more DP than
  the floor's (mean 52 vs 38), and one took 1047 s.
- **Both losses ended in withdraw** (t=415 at 74 v 149 DP with 59 lost v 47 killed; t=343 at 77 v 168 with
  56 lost v 19 killed). Both were already down to 2-3 ships, so withdraw saved about 75 DP each time
  and did not cause the loss.
- **Mode shares (ship-seconds):** hold 0.46-0.58, keep out 0.19-0.23, commit 0.04-0.16, rotate 0.06-0.16,
  stand off 0.03-0.07, no-vent 0.11-0.16. Stand off is rare, so the feared retreat did not happen, and it
  can have had little effect either way.
- **Relief fires 2-6 times a run**, always the line relieving the skirmishers, mostly for 5-30 s.
- **Pick off wastes the line's time:** 10 of 17 pick offs ended on the 45 s timeout (mostly the
  skirmishers after a Wolf), and the line holds out of range for all of it: 50-235 s per run (235 of 512 s
  in run 2).
- **In both losses the skirmishers screened for 180-210 s** (line balance under 1), and neither loss had
  the line regroup or pull back: it stayed on attack at 0.6-0.9x.
- **Still open:** `reissued` 10-20 per 5 s; the worst (19.9) and 55 openings in the second loss.

Nothing changed after these runs: Remnant and the mirror run on the same build.

## Removed (2026-11-09, author decision): zero gains

After M1 Hegemony (commander 3/5, floor 4/5) the author ordered the whole system removed and the combat
code returned to its v0.7.9 state. Remnant and the mirror were not run.

- **Removed:** `combat/commander/`, `combat/testharness/`, the three `xlii_test_*` missions and their
  `mission_list.csv` rows, the commander hooks in `XLII_WarpInScript` (`holdForCommand`,
  `commandArrival`, `isHolding`) and `NO_CP_REFUND_KEY` in `XLII_SystemHullModBase`, and the Divisions
  entry in `TODO.md`.
- **Kept:** unrelated post-0.7.9 warp-in changes (first wave never flanks, the Alwaid's immediate warp-in).
- **Recoverable:** the last committed commander is `f695fed`. The five-Divisions-ideas build was never
  committed and was discarded at the author's choice; this log describes it.
- **Across every experiment the vanilla floor matched or beat each commander variant on win rate.** The
  only measured gains were DP saved by fleet withdraw in battles already lost, and timid spacing in the P4
  probe windows, which did not carry over to whole battles.
