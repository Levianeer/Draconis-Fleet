# Carrier Doctrine System

## Two controllers live side by side

`data/config/settings.json` key `draconisAdmiralAI` picks which one runs:

| value | controller | state |
|---|---|---|
| `true` (default) | `DraconisAdmiralAI` | the adaptive admiral - see `docs/architecture/adaptive-admiral.md` |
| `false` | `CarrierDoctrineAI` | the legacy controller, M1-M18, unchanged |

`CarrierDoctrinePlugin` branches on that key. Both implement `DoctrineController` so the plugin need
not know which it holds; that interface exists only while both are live.

**`TaskForceAI` was deleted on 2026-10-21**, along with `TaskForceDebugOverlay`, the
`draconisCarrierDoctrineTaskForce` key and the two probes. Its gate (in reduced form) and its deck
wave discipline were ported into `DraconisAdmiralAI`; `TaskForceBattleLog` survives as the
outcome-only recorder for every controller. The `## TaskForceAI` section below is history: it
records iterations 5-21 and the measurements that led to the rewrite plan, and the dead ends in it
should not be retried.

Everything below "## Legacy controller (CarrierDoctrineAI)" describes the **legacy** controller. It
is kept because it records a long list of dead ends that should not be retried.

Only two keys live in `settings.json`, both earning it the same way `draconisCarrierDoctrineDebugMessages`
does - a player or bug reporter can flip them without a recompile: `draconisCarrierDoctrineTaskForce`
and `draconisCarrierDoctrineTrace`. Three dev bisection switches were briefly added there and
removed; `settings.json` is player-facing and ships in releases, and every other knob in this
package is already a `public static` field.

---

## TaskForceAI

**Role:** the XLII Battlegroup fights as a concentrated task force - a forward line that holds as a
body, carriers held back behind it, screen keeping the decks alive.

### Why it exists

The legacy controller lost mirror matches against its own fleet running default ship AI with no
admiral orders. `TaskForceAI` replaced it. Then four successive hand-built ordering schemes *also*
finished worse than issuing no orders, which is the finding that matters most here.

### Measured history

| iteration | mechanism | matches | result |
|---|---|---|---|
| legacy `CarrierDoctrineAI` | formation geometry, deck cycling, withdrawal | user's testing | loses to no-orders baseline |
| 1 | shared `ENGAGE` + `HARASS` on a distant target | 0/5 | 0 DP vs 183-220 DP |
| 2 | (issued no orders at all - measured by trace) | 1-1 | **parity; the baseline is ~50%** |
| 3 | `setForceCarrierTarget` on decks, 86% of ticks | 0/1 | 129/240 vs 223/240 |
| 4 | `DO_NOT_PURSUE` fleet-wide | 0/1 | 0/240 vs **237/237** |
| 5 | Threat port | - | unverified; first run's probe was invalid |

**Every engine-semantics assumption made while designing iterations 1-4 turned out false:**

| assumption | outcome |
|---|---|
| `ENGAGE` = several hulls converge and focus | fired 0 times in ~1800 measured ticks under an in-range filter |
| `HARASS` = engage while keeping distance | rushes hulls at a distant target; cause of 0/5 |
| `setForceCarrierTarget` directs wings only | moves the hull; cause of the iteration-3 rout |
| `DO_NOT_PURSUE` = don't chase a fleeing enemy | suppresses closing at all; fleet went passive, 237/237 |

One retracted claim, recorded so it is not re-derived: iteration 1 was initially blamed on
own-side targeting, because focus targets were `SIM `-prefixed and that prefix was assumed to mark
the doctrine's own side. Iteration 2's trace printed `own=0` for all 705 target ticks, proving the
targets were correctly hostile all along. The `SIM ` prefix marks owner 0 in this test setup. The
actual cause was the `HARASS` layer. The owner-authoritative rewrite that followed
(`isHostileTarget`, `hostileMemberFor`) is defensible hardening but fixed no bug.

### Iteration 5: stop designing, port Threat

Prompted by the observation that the concept is not in doubt - the base game ships
`ThreatCombatStrategyAI`, using the same `CombatTaskManagerAPI` available here, and Threat is the
hardest faction in the game. The concept was never the problem; the actuation was.

Re-reading Threat in full surfaced three structural facts, **every one of which iterations 1-4
violated**:

1. **Combat units receive no per-ship order.** `mainDefend1`/`mainDefend2` are created with
   `createAssignment(DEFEND, waypoint, false)` and `giveAssignment` is never called for them. The
   engine distributes hulls onto them, prompted by `taskManager.reassign()`. Pinning named hulls to
   a named distant target is what produced the staggered, piecemeal arrival against this fleet's
   40-160 speed spread (Juza to Thuban - over 6000 units the lead frigate arrives ~113s before the
   trailing capital).
2. **Per-ship orders are leashes only.** `giveMovementOrder` creates an assignment only when a ship
   has strayed past `maxDist` and removes it once back inside `minDist`; its own local variable is
   named `needToLeash`. Orders pull ships back, never send them forward. It also guards on
   assignment type before removing, so it never destroys a shared DEFEND a ship was distributed onto.
3. **There is no target selection anywhere.** Threat never picks an enemy ship. The ~150 lines of
   target scoring previously here were issued zero times across ~1800 ticks - the wrong concept, not
   a bug - and are deleted.

Threat also uses `setAssignmentWeight(info, 0f)` on escorts, pairs them with `TIMID_ESCORT` +
`ESCORT_RANGE_MODIFIER`, and reserves `DO_NOT_BACK_OFF`/`DO_NOT_VENT`/`IGNORES_ORDERS` for a
transient 2-second aggro mode fired only when enemies reach its anchor - never as a standing buff.
Iteration 4 applied a flag fleet-wide and permanently; that difference is the whole lesson.

**What this controller now is:** the forward DEFEND line is Threat's geometry unchanged (two
waypoints `LINE_STANDOFF` short of the enemy centre of mass, `LINE_SPREAD` either side, collapsing
onto the anchor with aggro flags when the enemy arrives, capped when the anchor is threatened).
Objectives are claimed all at once for `CAPTURE_ALL_SECONDS` then pruned by Threat's own
`wantsToControl`. The anchor is a fixed point on our own side at `ANCHOR_MAP_FRACTION` of map
height - never our own fleet's centre of mass, which is what made an earlier version settle at 1.67x
its intended standoff.

**The carrier adaptation is deliberately tiny and uses only those idioms:** carriers are *leashed*
to a point `CARRIER_SETBACK` behind the forward line, so the standoff is a side effect of a leash
rather than computed geometry, and a carrier already somewhere sensible is left alone. The leash
point derives only from the fixed anchor and the enemy centre of mass, so it cannot compound. The
screen escorts the carriers with Threat's escort idiom.

### The invariant

**Never issue an order that requires a hull to travel toward something.**

| order | moves a hull toward the enemy? | verdict |
|---|---|---|
| shared `DEFEND` waypoint, *unassigned* | engine distributes; fleet moves as a body | Threat's mechanism; iteration 5's core |
| `RALLY_CARRIER` leash | inward, only past `maxDist` | safe; this is the carrier standoff |
| `LIGHT_ESCORT` (weight 0) | inward, toward our carriers | safe, adds cohesion |
| `CAPTURE`, unassigned | engine distributes | safe |
| `RETREAT` | away | safe |
| `ENGAGE`/`HARASS` on a distant target | **yes** | measured cause of 0/5 |
| `setForceCarrierTarget` | **yes** - measured | removed |
| `DO_NOT_PURSUE`, standing | stops closing entirely | measured 0/240 vs 237/237 |

This is also why issuing nothing beats a bad order: default search-and-destroy has each ship engage
whatever is *nearest*, which incidentally holds the fleet in mutual support.

### Iteration 5 first run: the test was invalid, not the architecture

`onDefend=0` on all 257 ticks - the stop condition set in advance. Before acting on it:

- Aggro was **false for 203 of 257 ticks**, with **both** DEFEND waypoints created, from the opening
  onward (6 carriers, 1 screen, 3 line hulls, enemy 7000 away). The assignments existed and were
  correctly placed.
- `leashed` flipped 1-0-1 repeatedly.

**The probe was wrong.** `mainDefend1/2.getAssignedMembers()` reads empty by design: Threat's own
`cleanUpEmptyAssignments` exempts exactly CONTROL, CAPTURE and DEFEND from its empty-members sweep -
precisely the three types it never calls `giveAssignment` for - which only makes sense if that list
is expected to be empty while ships still follow. Ground truth is per-ship
`taskManager.getAssignmentFor(ship)`.

Acting on the bad probe would have meant abandoning a possibly-working architecture on the strength
of a field that is empty whether or not it works. Two fixes, both to instrumentation and
housekeeping rather than to the design:

1. The trace now reports `assigned={TYPE=count,...}`, a per-ship census of what our hulls are
   actually assigned to.
2. `cleanUpEmptyAssignments` no longer sweeps our own tracked per-ship assignments (carrier leash,
   escorts). The same quirk was deleting a leash at the end of the tick that created it - which is
   what the flipping `leashed` column was showing.

### Iteration 5 second run: the architecture works; the result is a stalemate

With the corrected probe: **`assigned={DEFEND=6}`** from t=22 onward. The engine does distribute
hulls onto assignments it was never given, so Threat's foundation works here and the earlier
`onDefend=0` was purely a bad instrument.

What the run then showed:

| observation | reading |
|---|---|
| `DEFEND=6` stable from t=22 | cohesion works - the fleet holds as a body |
| `carriers=6`, `withdrawn=0` at t=78 | **zero losses in 78 seconds** - first iteration that did not bleed |
| `enemyDist` 7000-7500, flat throughout | neither side closes; nothing happens |
| `line=0 screen=0 carriers=6` | the entire fleet is `XLII_CARRIER`-tagged |
| oscillation `DEFEND=6` <-> `RALLY_CARRIER=2,DEFEND=4` | the leash and the line fighting over the same hulls |

Two causes, which are really one problem - **nothing in the fleet is holding a front except the
carriers, and the line was placed too far back to fight:**

1. **The carrier setback is meaningless when the carriers are the whole fleet.** Leashing them back
   while the shared DEFEND pulls them forward just fights itself. Fixed: the leash now applies only
   when `line` or `screen` is non-empty; otherwise the carriers *are* the line and are left to the
   DEFEND assignment, with any existing leash released (without touching assignments of other types,
   so the shared DEFEND survives).
2. **`LINE_STANDOFF` 2000 is Threat's value and Threat is defending an installation.** The enemy
   *must* come to Threat's fabricators, so holding back costs it nothing. A mobile carrier group has
   nothing the enemy needs, so if it holds, the battle never starts. This fleet's guns are also
   mostly 450-1000 range - only Alwaid's two Naginatas reach 2000 - so parked 2000 off the enemy
   centre of mass it cannot meaningfully shoot even when the enemy is present. Halved to **1000** to
   put the body of the fleet into contact, leaving each ship's own AI to back off to its preferred
   range from there. Cohesion is this controller's job; range discipline is the ship AI's.

This is the structural mismatch between Threat's scenario and ours, and it is worth remembering
before porting anything else from it: **Threat's architecture assumes a fixed objective the enemy is
obliged to attack.** Every piece of its geometry is calibrated around that. A fleet with no such
objective has to close under its own initiative, and a faithful port will sit still instead.

### Iteration 5b result: the fleet engages, and the carriers are the ones dying

Reported as "better but rather poor still". The trace says exactly what happened:

| t | carriers | line |
|---|---|---|
| 6 | 5 | 3 |
| 26 | 4 | 3 |
| 52 | 3 | 3 |
| 77 | **1** | **3** |

**Every carrier was destroyed; not one battleline hull was**, with `withdrawn=0` throughout, so none
of them retreated - they died. `enemyDist` stayed ~7000, and `stationed`/`leashed` read 0 for most of
the run.

The census explains it: **`assigned={DEFEND=7}` with `carriers=4` among those seven.** The engine was
drafting the carriers onto the forward line, sending them to 1000 off the enemy centre of mass, and
the reactive leash only acts *after* a carrier has already strayed - so it caught at most one at a
time.

This is the Threat mismatch in its sharpest form. **Threat's protected units are non-combat**
(fabricators, hives), so the engine will not distribute them onto a DEFEND assignment at all and a
leash is sufficient. Our carriers are prime combat hulls, so they are always in the distribution
pool and a reactive leash loses the tug-of-war every time.

Fixed by giving carriers a **standing** `RALLY_CARRIER` station order rather than a leash, which
keeps them out of the pool entirely. This is safe from the feedback loop that made an earlier version
of this class settle at 1.67x its intended standoff, because the station derives only from the fixed
anchor and the enemy's centre of mass, never from the carriers' own positions.

The station distance is now derived rather than guessed: **every combat wing in this mod has 4000
range** (`data/hulls/wing_data.csv`), so carriers hold `CARRIER_STATION_WING_FRACTION` (0.8) of their
own longest live wing reach back from the enemy - ~3200 units, full wing reach with margin and
outside essentially every gun. The *longest* live wing is used rather than the shortest because
SUPPORT wings are 2000 and would otherwise drag the whole group's station inside gun range.

### Iteration 5c result: the station order works, then a conditional throws the battle

Reported as "did well at the start but ended up losing massively after a lot of bad choices", 133-0,
with a specific observation: a battleline hull "a postal code away" fighting 1v2 against ships worth
more than it.

```
 t=146   carriers=6  line=2  stationed=6   DEFEND=2,RALLY_CARRIER=6
 t=215   carriers=5  line=1  stationed=5   NONE=1,RALLY_CARRIER=5
 t=237   carriers=5  line=0  stationed=0   DEFEND=5      <-- line dies
 t=380   carriers=1
```

**The station order works.** `RALLY_CARRIER=6` held, and carriers took zero losses for 165 seconds -
the longest this controller has ever kept its carriers alive. Check 1 and 3 from the previous section
both passed (`station=3200` throughout).

Then two defects, both diagnosable from the census alone:

**1. `hasSeparateLine` threw the battle.** The conditional added in 5b for the all-carrier
composition also fires *mid-battle* when the line is attrited. The instant `line=0`, `stationed`
dropped 5 -> 0 and the census flipped `RALLY_CARRIER=5` -> `DEFEND=5`: a stable, surviving carrier
group was released onto the forward line at 1000 units and killed one at a time. **Deleted.** If the
line is dead, a carrier group should keep fighting at wing range, not close - carriers now always
hold station. This also removes the branch rather than adding another, and an all-carrier fleet
simply fights entirely at wing range, which is the doctrinally correct answer to that composition.

**2. Hulls were being left with no assignment at all** - `NONE` on 12% of ticks, max 2 at once, and
at t=215 the single surviving line hull was the unassigned one. A hull with no assignment falls
through to the engine's default search-and-destroy and is free to roam the entire map, which is
exactly the reported 1v2 across the map. The distribution Threat relies on does not always cover
everyone. `coverUnassigned` now gives any uncovered line or screen hull the nearer DEFEND waypoint -
still a shared position order to where our own fleet already is, not a chase after a named enemy, so
it does not reopen the failure mode that lost iterations 1 and 3.

**Pattern worth naming:** every regression since the Threat port has come from a *conditional* that
changes behaviour mid-battle, not from the ported mechanics. `hasSeparateLine` is the second (the
first was the aggro branch firing permanently because its distance premise did not hold). Prefer
unconditional behaviour here; this controller has no way to validate a branch that only fires in
late-battle states.

### Iteration 5d result: both fixes held; the two-position structure is wrong for this faction

Aborted early, no DP result. Both of 5c's fixes are confirmed working from the trace:
`NONE` appears **0 times** (was 12% of ticks), `stationed` held at 5 for the whole run and never
dropped to 0, `station=3200` stable, and the one carrier that fell below 25% hull withdrew as
designed.

What the log then shows is more basic:

```
t=4..74   carriers=5  line=1   RALLY_CARRIER=5, DEFEND=1
```

**`line=1`.** The forward DEFEND line, 1000 units off the enemy centre of mass, was manned by exactly
one ship while five carriers sat safely at 3200. A single battleline hull was being sent to fight the
enemy fleet alone, every tick, by design - the generalised form of the playtest report about a hull
"a postal code away" fighting 1v2.

**Threat's two-position geometry assumes a large combat body plus a few protected non-combat units.
This faction is the inverse:** FortySecond fleets run 5:1 or 6:2 carriers to line, and the faction's
own doctrine is `carriers:3 warships:2`. There is no line to man. The shape was ported without
checking that the composition it assumes exists here.

Fixed by making the line's position derive from the carrier station rather than having a distance of
its own: `LINE_STANDOFF_FRACTION` (0.65) of the station distance, so at `station=3200` the line sits
~2080 off the enemy centre of mass and the carriers 3200 - a shallow screen ~1100 ahead of the air
group rather than a lone hull out on its own. Both numbers now scale off the same measured quantity
(wing reach), and no flat distance remains in the formation.

**Also defused a latent landmine of the same kind**, before it cost a match. `aggro` was still keyed
on `lineDist < LINE_AGGRO_DISTANCE`. Threat triggers aggro on distance because its anchor *is* the
thing being defended, so "enemy near the anchor" and "enemy close" are the same event; for a mobile
fleet they are not. An earlier run had that branch latched on for an entire battle at a perfectly
ordinary 3600-unit separation, collapsing the line onto a far-rear anchor and setting
`IGNORES_ORDERS` on every hull every tick. It is now keyed on `anchorThreat >= ANCHOR_THREAT_WEIGHT` -
enemy weight actually reaching our rear - which measured 0 for almost all of every normal engagement,
the correct frequency for a mode meaning "they are in our rear, abandon formation". `lineDist` also
gained a floor so the waypoints can never end up behind our own fleet.

**This makes three regressions from the same cause**, which is now the most reliable rule this system
has produced: *a Threat value or branch whose premise is "we are defending a fixed installation the
enemy must attack" does not transfer to a mobile carrier group.* Check that premise before porting
anything else from it - distances, aggro triggers, and the line/protected-unit split have each failed
on it.

### Iteration 5e result: ahead at the halfway mark

Reported as far closer to the intent: **240 vs 176 halfway through the fight**, with the doctrine
side ahead. It turned on two things - the air group making "poor carrier picks" and failing to stack
on targets while the opposing side concentrated its fire on the same ships, plus some unlucky hits.
Formation and cohesion are no longer the problem.

### Iteration 6: air group concentration, at the wing level

The controller had **no target selection of any kind** - Threat has none, so the port had none, and
every wing has been choosing independently ever since. That is exactly the reported failure.

The mechanism is the one thing on the "untried" list from the iteration-3 post-mortem.
`setForceCarrierTarget` was measured to move the carrier hull, and every hull-level target order
tried here lost its matches - but **wings are separate deployed members with their own assignment
concept**, so a `STRIKE` given to a launched wing *leader* never touches the carrier, whose slot
stays occupied by its station order. The legacy controller established this the hard way: it
originally gave STRIKE to the carrier, watched carriers abandon standoff and close to melee, and
fixed it by addressing the wing leaders instead (`CarrierDoctrineAI.giveStrikeAssignment`).

This satisfies the movement invariant exactly - it moves wings, not hulls - which is the property
`setForceCarrierTarget` was wrongly assumed to have.

Scoring is a compact version of the legacy's, keeping only what playtesting validated: carrier-first
scaled by the target's remaining air group (an enemy carrier already stripped of wings is otherwise a
perfect decoy), flux windows, cripples worth finishing, hull size - and the size scaling on the
opportunity bonuses, which is the one piece of the legacy targeting with a *measured* winrate gain
(flat bonuses let a crippled frigate outscore a crippled capital, turning two cheap screening
frigates into a sponge for the whole air group). `STRIKE_SWITCH_MARGIN` keeps the group on a target
until something clearly better appears, so it finishes kills instead of re-aiming every tick.
Candidates are restricted to within the air group's own wing reach of the carrier group's centre.

### Iteration 6 result: the air group engaged; the carriers were still eaten

Watched live. The new mechanism worked on its own terms - `striking 0 -> 12` at t=4, twelve wing
leaders on the shared STRIKE immediately - and `stationed` held for the whole match, so the wing
assignment does **not** leak onto the carrier hull. That was the regression check and it passed.

The result:

```
t=58   carriers 4 -> 3
t=71   carriers 3 -> 2
t=78   carriers 2 -> 1
t=100  carriers 1 -> 0     line=2 throughout, never scratched
```

**All four carriers destroyed in 42 seconds while both line hulls took no losses at all.** The
carriers died *at* their station - not drifting, not drafted forward. Three defects, all measured:

1. **The formation gave the carriers no point-defence cover.** `LINE_STANDOFF_FRACTION` 0.65 put the
   line 2080 out and the carriers 3200 - **1120 apart, against flak with 450-700 range**. Two
   isolated groups. In a carrier mirror, where the enemy's wings also reach 4000, a cluster of
   stationary unescorted carriers is the ideal bomber target and a tanky line 1100 units forward is
   irrelevant to protecting it. Replaced with `LINE_SCREEN_SEPARATION` (500, absolute), so the line
   screens inside the carriers' own PD envelope whatever the station distance works out to.
2. **Escorts were mathematically impossible.** The budget was `screen.size() / 2`, which is **zero**
   for any fleet deploying one screen hull - and that lone screen hull died first, alone. Four
   carriers went the entire match unescorted. The pool is now screen first then line hulls, with a
   floor of one escort whenever the pool is non-empty. For this faction's composition - tanky
   battleline, fragile decks - shielding the carriers is often the better use of a line hull.
3. **Tianlong's two flight decks never joined the air group.** It is a `CAPITAL_SHIP` tagged
   `XLII_BATTLELINE`, and the air group was drawn from the `XLII_CARRIER` *tag* rather than from the
   presence of a flight deck - visible in the log as `GATE PASSED: carriers=0 ... line=2` still
   passing the deck-fraction gate, because a line hull was carrying the decks. Now any hull with
   bays contributes wings; the role tag still decides only which hulls hold the rear station.

**The separating principle, now explicit in the code:** a role tag decides where a *hull* stands;
the presence of a flight deck decides whose *wings* fight. Conflating the two has now caused two
separate defects (this one, and the earlier `setForceCarrierTarget` confusion).

### Iteration 7 result: all three fixes landed; attrition ~2.5x slower; the anchor is a wall

Watched live. Every check passed:

| check | result |
|---|---|
| `decks=7` vs `carriers=6` | Tianlong's two bays joined the air group for the first time |
| `escorts=1` with `screen=0` | escort drawn from the line pool - arithmetically impossible before |
| `stationed` | held for the entire match, never 0 |
| `striking 0 -> 18` at t=29 | air group committed, up from 12 (Tianlong's decks) |
| aggro | fired only at the very end, `anchorThreat=21`, when the enemy genuinely reached our rear |

Carrier attrition, normalised: **26s per carrier, against 10.5s in the previous run** - roughly 2.5x
slower. First loss at t=92 where the previous match was already wiped out by t=100.

The fleet still lost, and the remaining cause is visible in the final ticks: `station=3200` held
constant while `enemyDist` fell to **1976**. The carriers were pinned against the anchor and the
enemy walked onto them.

**The anchor was a hard wall.** The station is an offset along the anchor-to-enemy axis and was
clamped at zero (`Math.max(0f, enemyDist - station)`), so once the enemy closed inside the station
distance the carriers physically could not fall back. The anchor exists to keep the geometry stable -
a fixed reference rather than our own moving centre of mass, which is what made an earlier version
settle at 1.67x its intended standoff - but it should not also be a backstop.

Two changes, which are one fix:

1. `ANCHOR_FALLBACK_FRACTION` (0.12 of map height) lets the formation give ground **behind** the
   anchor. The reference point stays fixed; the fleet no longer does.
2. The line is now derived from the carrier position (`carrierAlong + LINE_SCREEN_SEPARATION`)
   rather than computed independently from the enemy. The screening separation therefore holds at
   every distance, instead of only while neither clamp was binding - previously `lineDist` was
   floored at 1000 from the anchor while the carriers sat at 122, which silently inverted the
   intended ordering.

`LINE_CAPPED_DISTANCE` was removed as unreachable: it capped the line when the anchor was
threatened, which is now exactly the condition that triggers aggro and collapses the line anyway.

Also fixed a defect introduced with the escort change and caught live: `updateEscorts` bailed out on
an empty pool *before* its cleanup loop, so when the last escort-capable hull died its assignment was
never torn down - visible as `escorts=1` persisting past `line=0`.

### Iteration 8 result: every check passes; attrition ordering finally correct

Watched live over 160 ticks, on the first fleet with a real line to screen with
(`carriers=4 screen=1 line=3`, `decks=6`).

| check | result |
|---|---|
| separation (`station - lineDist`) | **exactly 500 on all 160 ticks** - never inverted, never drifted |
| `station` | constant 3200 |
| `stationed==0` while carriers alive | **0 ticks** |
| `escorts==0` while any screen/line hull alive | **0 ticks** |
| stale escort (`escorts>0` with no pool) | **0 ticks** - the live-caught cleanup bug is fixed |
| `escorts` | 2 with a 4-hull pool, stepping to 1 as the pool shrank - scaling, not flooring |

**Attrition ordering is correct for the first time:**

```
t=60   carriers 4 -> 3
t=79   screen   1 -> 0
t=86   line     3 -> 2
t=133  line     2 -> 1
t=156  carriers 3 -> 2
```

Two carriers, one screen and two line hulls over 160 seconds - losses distributed across the fleet
instead of the carriers being picked off while the line sat untouched, which was the signature of
every previous run.

**The air group concentration is working and measurable.** `SIM With Noble Cause`
(`CAPITAL_SHIP`) was ground from hull **1.00 to 0.16** by sustained wing concentration on a single
target. That is the first direct evidence of the iteration-6 mechanism doing what it was built for,
rather than merely engaging.

**Still unverified: the anchor fallback.** `enemyDist` bottomed out at 4530 and never crossed the
3200 station distance, so `ANCHOR_FALLBACK_FRACTION` never engaged and the wall fix is untested. The
run also ended with the fleet still fighting (`carriers=2 line=1`, target at 16% hull), so there is
no DP result for it either.

### How to test iteration 8 further

The regression checks above are all passing, so the remaining questions are about cases this run did
not reach:

1. **Get `enemyDist` below 3200.** That is the only way to exercise the anchor fallback. Watch for
   `>>> fallback floor binding` - it should appear *late* if at all, and `station` should hold 3200
   until it does rather than freezing early as it did in iteration 7.
2. **Play a match to completion** for a DP number. Every result since iteration 5 has been a
   diagnosis of a mechanism rather than a measured outcome, which was correct while mechanisms were
   broken but is no longer the binding constraint.
3. Carrier attrition rate against this run's ~80s/carrier.

### Per-battle recording (`TaskForceBattleLog`)

`draconisCarrierDoctrineBattleLog` (default true) writes two files per battle to the game's
**common folder** via `SettingsAPI.writeTextFileToCommon`:

- `draconis_tf_battle_<timestamp>.csv` - every tick, one row. For deep dives; rarely read.
- `draconis_tf_battle_<timestamp>_summary.txt` - **~30 lines: read this.** DP start/end for both
  sides and the exchange, geometry ranges, max wings committed, a violation counter per invariant,
  the attrition timeline with DP at each loss, and what each strike target was ground down to.

**Must go through `SettingsAPI`, not `java.io`.** The first version used `FileWriter` and was refused
at class-load time with `java.lang.SecurityException: File access and reflection are not allowed to
scripts` - Starsector sandboxes direct file access for mod scripts. The asymmetry in `SettingsAPI`
(a read helper for the common folder) was a signal that should have been read as one; the write
counterpart does exist, as `writeTextFileToCommon` at `SettingsAPI.java:409`.

The whole CSV is rewritten on each flush because that API takes a complete file rather than
appending, and rows are accumulated in a `StringBuilder` - a few tens of KB for a long battle.

**The summary is rewritten every 10 ticks, not once at the end.** A playtest is routinely paused or
abandoned mid-battle; an end-only summary would have been missing for most of this system's history.

**DP** comes from `FleetMemberAPI.getDeploymentPointsCost()`, summed over each side's reserves plus
its surviving deployed hulls - the same figure the battle result screen reports, so results no longer
have to be reported by hand.

### Iteration 9 result: strike reach fixed, target churn found

**Files land as `saves/common/draconis_tf_battle_<ts>_summary.txt.data`** - `writeTextFileToCommon`
appends `.data` to the name given. Worth knowing before hunting for them.

The majority-reach filter landed completely (0 of 231 ticks out of reach) and was not what was
costing the battle. The real defect was **target churn**: seven targets in 231 ticks, three of which
took no damage at all (hull 1.00 -> 1.00) because wings were re-aimed before arriving.

Cause: the commitment timer was removed in an early iteration on the reasoning that
`STRIKE_SWITCH_MARGIN` superseded it. Wrong - `STRIKE_OVERLOAD_BONUS` (700) dwarfs
`STRIKE_SIZE_WEIGHT` (300) and enemy ships overload constantly, so a fresh flux window always
outscored a target already ground to 0.70. `STRIKE_COMMIT_SECONDS` (15) now holds a target before
the margin is consulted, unless it dies or leaves majority reach.

### Iteration 10 result: the drift question is settled, and it has one cause with the PD losses

```
composition    carriers=8 screen=0 line=1 decks=9
DP  ours       665 -> 623      DP enemy 671 -> 651
target changes 5 (held 186 ticks total)      <- churn fixed
carrier drift  max 2199, mean 1677 (station is 3200 out)
line drift     max 18460, mean 4009
strayed        28
```

**Churn is fixed** - 5 changes over 191 ticks, and only one of three targets took no damage.

**Carrier drift mean 1677 against a 3200 station settles the question posed last iteration: the
station order does not hold carriers in position.** Assignment state and actual position are
unrelated here, which is the third time that distinction has mattered (`setForceCarrierTarget`,
`getAssignedMembers`, now `stationed`). *Measure position, never infer it from an order.*

Playtest alongside it: wings sent at "enemies far behind several enemies with LOTS of PD, meaning
they lost tons of fighters and once they were ground down it cascaded into a loss."

**These are one cause, not two.** A carrier follows its own wings, so a strike target deep in the
enemy formation drags the decks forward (the drift) *and* grinds the air group through massed point
defence on the way (the fighter losses). The scoring asked how valuable a target was and never how
defended it was, or how deep.

Two subtractive terms added to `scoreStrikeCandidate`:

- **Density penalty** - enemy weight within `STRIKE_DENSITY_RADIUS` (1200) of the candidate, via the
  same `Misc.countEnemyWeightInArcAroundLocation` helper Threat uses, at
  `STRIKE_DENSITY_PENALTY_PER_WEIGHT` (25) each. The legacy controller considered a *bonus* for
  massing into the enemy's densest concentration and removed it, noting the sign was arguable both
  ways; there is now evidence for the sign.
- **Proximity preference** (`STRIKE_PROXIMITY_WEIGHT` 350) measured from the nearest deck, favouring
  the near edge of the enemy formation over anything behind it.

**`STRIKE_DENSITY_PENALTY_MAX` (500) caps the penalty** so it cannot outweigh
`STRIKE_CARRIER_BONUS`. Uncapped, a dense formation pushes an enemy carrier below a lightly-defended
edge destroyer, quietly undoing carrier-first targeting - the defining strength, which
`docs/BALANCE.md` says to constrain through limitations rather than nerf. At 500 a carrier at
moderate density still wins (1000-300 = 700 vs ~500) while the deepest screened targets are refused.

**Open and deliberately not acted on:** `line drift max 18460` is larger than the map's useful span
and `strayed` fired only 28 times against a mean drift of 4009, so the leash is either not evaluating
that hull or the metric is contaminated - most likely by a withdrawing hull running for the map edge,
since `handleWithdrawals` retreats below 25% hull and `bucket` excludes withdrawing ships from the
very list the metric is computed over. Worth confirming before trusting `line drift` as a number.

### Interaction with `XLII_WarpInScript` (iteration 11)

Every Draconis hull arrives through `src/levianeer/draconis/data/scripts/XLII_WarpInScript.java`,
which **holds it off-map at `(0, +/-20000)`** (`DISTANCE = 20000`) for 15-22s, up to 45s, then warps
it in - either behind its own line (`WARP_OFFSET` 1200) or, at `FLANK_CHANCE` 0.50 for the fleet's
fastest capital, **`FLANK_RANGE` (4000) beyond the enemy's edge to flank**.

This had two consequences for the controller, neither of which was visible until drift was measured:

1. **The measured `line drift` of 18460 was a hull parked off-map awaiting arrival**, not one
   wandering. (A guess that it was a withdrawing hull running for the map edge was wrong.) Worse,
   for the first 15-45s the controller was issuing station orders to ships 20000 units away and
   folding their positions into the formation geometry.
2. **The formation leash would have destroyed the flanking manoeuvre.** A flanker arriving 4000
   beyond the enemy's edge is far outside `FORMATION_LEASH` (1500), so it would be recalled the
   moment it arrived - undoing the script's own intent.

Fixes:

- `isOffMap` excludes any hull beyond the map bounds plus `OFF_MAP_MARGIN` from every bucket, so
  held hulls are neither ordered, counted, nor measured. Expect composition counts in the summary to
  now *ramp up* over the first minute as hulls arrive, which is the honest picture.
- `FORMATION_GRACE_SECONDS` (30) stops the leash recalling a hull that has only just appeared
  on-map. Flankers get to do their job; a hull that wanders off later is still recalled.
- The map is **origin-centred** - every other piece of geometry here assumes it, matching Threat's
  placement of fixed points at `(0, mapHeight * f)`. An enemy-centre-of-mass fallback of
  `(mapWidth/2, mapHeight/2)` was pointing at a map *corner* and is now the origin.

**General lesson, now third of its kind:** this controller shares a fleet with other Draconis scripts
that move hulls on their own initiative. Before treating an odd position measurement as a controller
defect, check whether another script put the hull there deliberately.

### `RALLY_CIVILIAN` is the only order that forcibly moves a ship (iteration 12)

Author-supplied, and it resolves the drift measurement directly: **`RALLY_CIVILIAN` is the single
assignment type that forcibly moves a ship - obeyed unconditionally regardless of hull type or
situation.** As a player it is the only "absolutely go here, no questions" command. Every other
position order is advisory and the ship AI may decline it.

Threat knows this: its `giveMovementOrder` uses `RALLY_CIVILIAN` for every position order it issues,
both to create and to type-check (`ThreatCombatStrategyAI.java:424,435`).

**This controller substituted other types when the leash idiom was ported** - `RALLY_CARRIER` for the
carrier station, `RALLY_TASK_FORCE` for the formation leash - on the reasoning that those read as the
semantically appropriate types. That substitution discarded the only property that made the idiom
work, and is the likely direct cause of the measured carrier drift of **mean 1677 against a 3200
station**: `stationed` read full on every tick while the carriers wandered half way to the enemy,
because the order could be ignored. Both are now `RALLY_CIVILIAN`.

**Pattern, now the fourth instance:** each time a Threat idiom was ported with a substitution that
"read better", the substitution dropped the property that made it work - the unassigned shared DEFEND
(replaced with per-hull `giveAssignment`), the leash direction, the aggro trigger's premise, and now
the order type. **Port Threat's idioms verbatim first; justify every deviation against a measurement,
not against what reads correctly.**

**Watch for:** `RALLY_CIVILIAN` is a staging order, so an unconditionally-parked carrier may also
decline to fire, which would be the iteration-5b stalemate returning through a new door. The exposure
is limited - at a 3200 station only Alwaid's two 2000-range Naginatas reach anything anyway, and a
carrier's wings operate independently of its hull's assignment - but if `DP enemy` stops falling
while carrier drift goes to near zero, that is the trade and `CARRIER_STATION_TYPE` is the dial.

### Iteration 12 result, and the recall layer (iteration 13)

```
DP  ours   669 -> 581      DP enemy 671 -> 598
DP exchange: we lost 88, they lost 73        <- 1.2:1; both prior runs were ~2:1 against
carrier drift  max 2656, mean 1267 (was 1677)
strayed        149 (was 28)
```

**Best DP exchange measured.** `RALLY_CIVILIAN` improved drift (1677 -> 1267) but did not finish it,
and `strayed` rose sharply - matching a playtest report of a non-carrier cruiser running off late and
costing a large share of the losses.

**The residual drift may not be disobedience.** Drift was measured against the freshly computed ideal
station, but the waypoint is only recreated once the ideal has moved more than `WAYPOINT_DRIFT`
(1000) - so a carrier obeying perfectly can sit that far from the ideal, and a mean of 1267 against a
lag budget of 1000 is exactly that shape. The metric now reports **`carrier drift` against the live
waypoint** (obedience) and **`waypoint lag`** (waypoint versus ideal) separately, because the two
have different fixes and were previously indistinguishable.

**`strayed` at 149 of 221 ticks is an oscillation, not 149 separate strays.** The recall pulled the
hull to inside `FORMATION_RELEASE` (900), released it, and it ran off again. `RECALL_DWELL_SECONDS`
(12) now holds a recalled hull long enough to actually rejoin before being let go.

### The recall layer

Author-proposed: *"ship vs ship numbers to help with local superiority, and a flux war helper that
pulls back ships when they are taking more flux than they are dealing to their local enemies -
because a big thing is just taking back fights."*

Both are the right shape for this controller, for a structural reason: **they are reasons to pull a
hull back, and inward movement is the one order direction that has never cost a match here.** Every
loss in this system's history came from an order that sent a hull *toward* something. They are also
the "micro per-ship control is the exception if and only if it is required" case from the original
design goals.

So they are implemented as additional **triggers on the recall that already existed** rather than a
new layer - one mechanism, three reasons to fire, in `recallReason`:

| trigger | test |
|---|---|
| overextended | distance from the line exceeds `FORMATION_LEASH` |
| outnumbered locally | enemy weight within `LOCAL_RADIUS` exceeds friendly weight by `LOCAL_SUPERIORITY_RATIO` (1.3) |
| losing flux war | own flux exceeds the mean flux of local enemies by `FLUX_WAR_MARGIN` (0.25), once above `FLUX_WAR_MIN_FLUX` (0.45) |

Local friendly weight includes the hull itself and uses `Misc.getShipWeight`, the same measure Threat
uses for its own threat checks - so the comparison is "us here versus them here", not one hull
against everything. The flux test needs a minimum own-flux so an early low-flux skirmish does not
read as losing.

### Iteration 14: wings were never recalled to re-form

```
DP  ours   668 -> 640      DP enemy 671 -> 671
DP exchange: we lost 28, they lost ZERO
carrier drift  max 2062, mean 1071 from the live waypoint
waypoint lag   max 989
STRIKE TARGETS: 3 of 5 took essentially no damage (0.74->0.74, 0.85->0.85, 1.00->1.00)
```

Author-reported: *"fighters are being given a target and never recalled... you send out your full
fighter suite, some die, some don't, but from then on they get reinforced by a trickle of fighters
one by one, instead of recalling back to the carrier"*.

Correct, and the measured signature is unmistakable: 18 wings committed, three of five targets taking
no damage, and **28 DP lost against zero dealt**. A wing holding a standing STRIKE assignment never
returns to re-form, so the air group launches once, attrites, and thereafter dribbles replacements
into the target singly. **A trickle delivers no mass, and mass is the entire point of a bomber wave.**

It also resolves the drift question from the previous iteration in the unhelpful direction - `carrier
drift` is 1071 measured against the **live waypoint** while `waypoint lag` is only 989, so the drift
is real rather than metric lag. The cause is the same one: a carrier follows its own perpetually
committed wings.

**All deck management was dropped during the Threat port**, because the legacy controller's version
permanently grounded a standby rotation group. That specific bug was the problem; the concept was
sound and removing it wholesale was an over-correction. `updateDeckReadiness` restores it per deck,
hysteretically on that deck's own replacement rate (`DECK_REGROUP_FRR_LOW` 0.40 ->
`DECK_REGROUP_FRR_HIGH` 0.75), with a band wide enough that a healthy deck never grounds. Only
committed decks' wing leaders receive the shared STRIKE assignment; a regrouping deck is pulled back
so its wings land and re-form.

New summary field `deck regroup` reports max decks regrouping at once and total deck-ticks, so
"decks sitting in the bay" - the legacy failure mode - is visible rather than inferred.

**Fifth instance of the same error class:** a Threat idiom or legacy mechanism was removed or
substituted wholesale because one part of it was broken, discarding a property that mattered. The
unassigned DEFEND, the leash direction, the aggro premise, the order type, and now deck cycling.

### Iteration 15: the regroup fix worked, and the standoff became the constraint

```
DP exchange: we lost 73, they lost 56        (enemy losses were ZERO the run before)
STRIKE TARGETS: 0.26, 0.16, 0.12, 0.67, 0.65 - only 1 of 6 took no damage
deck regroup: max 2 at once, 130 of ~1005 deck-ticks (13%) - healthy cycling, not grounding
```

**Deck cycling is confirmed fixed.** Enemy losses went from zero to 56 DP, three targets were ground
past 0.26, and the regroup rate is low enough that the legacy grounding failure has not returned.

Author-reported: *"the start of the fight was decisive, with some solid trades, but the inflexibility
of the taskforce led to it being picked apart... they could not extend to confirm any kills in
exchange, which swung the battle back."*

**Visible directly in the target list: three enemies ground to 0.26, 0.16 and 0.12 hull, and none of
them died.** The formation held a fixed 3200 standoff regardless of how the engagement was going, so
damage was never converted into kills - and damage that does not kill is returned to the enemy when
the hull vents, repairs or withdraws.

**The "never move toward anything" invariant had become the binding constraint on winning.** It was
adopted after four consecutive routs and was correct then, for a specific reason that no longer
holds: *a forward order had no counterweight*. It does now. The recall layer pulls a hull back the
moment it is locally outnumbered or losing the flux exchange, so a push can be made safe by
construction.

`updatePush` closes the whole formation to `PUSH_STATION_FRACTION` (0.6) of its normal standoff when
both hold:

- local weight advantage above `PUSH_SUPERIORITY_RATIO` (1.4), and
- a hostile in wing reach at or below `PUSH_TARGET_HULL` (0.4) - something actually worth finishing.

`PUSH_DWELL_SECONDS` (10) stops it closing and backing off on alternate ticks.

**Two properties make this different from the iteration 1-4 forward orders**, and both should be
preserved if this is ever revised: the *whole formation* moves together - the standoff shrinks and
the shared DEFEND and the carrier station move with it - rather than individual hulls being sent at a
named target, which was the exact mechanism of those routs; and the recall layer underneath it
reverses any part of the push that turns out badly, per hull.

Summary field `pressing` reports how many ticks were spent closing, so an advance that never fires -
or never stops - is visible.

**Still open:** `strayed` 137 with `line drift` mean 4299 on a single line hull. The recall fires
almost continuously without bringing it home, which does not fit `RALLY_CIVILIAN` being
unconditional. The likeliest explanation is that this is the `XLII_WarpInScript` flanker sitting at
its 4000-unit flank station, but that is unconfirmed - and "order issued" has already proved a poor
proxy for "position achieved" three separate times here, so it needs measuring rather than assuming.

### Iteration 16: the push never fired, and the blob is a liability

```
DP exchange: we lost 203, they lost 90   (2.3:1; was 1.3:1)
pressing     0 of 261 ticks              <- never fired once
deck regroup max 4 decks at once, 330 of ~1566 deck-ticks (21%)
STRIKE TARGETS: lowest hull any enemy reached was 0.52
```

**The push gate had two independent bugs, each sufficient to make it unreachable:**

1. `PUSH_TARGET_HULL` was 0.4 while the lowest hull the air group achieved was **0.52** - the gate
   demanded an outcome that cannot be produced *without* pushing. Circular. Now 0.65, deliberately
   above what the wings manage alone, so the press is what converts damage into a kill.
2. The weight comparison was **fleet-wide**, summing every on-map hull per side, then demanding
   1.4x. In a mirror match that ratio is ~1.0 and the gate could never open whatever else was true.
   Now measured locally around each wounded candidate at 1.15 - the question is whether we can win
   the fight *at that spot*.

**Regroup had over-corrected:** 4 of 6 decks grounded at once is no more mass than the trickle it
replaced. `DECK_REGROUP_MAX_FRACTION` (0.5) caps simultaneous regroups so the cycle staggers and a
wave stays in the air while individual decks rebuild.

### The group itself is a weakness

Author's structural read, and the most useful observation in several iterations: *"the group is
actually a weakness too, because the enemy is free to surround the task force and decide the fights,
while the old CarrierDoctrine picked a line to fight along and allowed for some well timed trades
when the opportunity arose."*

`LINE_SPREAD` was a flat 1000 - a 2000-wide front regardless of fleet size, which for six hulls is a
cluster, not a line. A compact blob at a fixed standoff concedes the choice of every engagement:
the enemy picks the terms, works the flanks, and the formation has no front to trade along. Now
`LINE_SPREAD_BASE` (900) + `LINE_SPREAD_PER_HULL` (350) x hulls available, so the front scales with
the fleet and presents flanks that have to be worked around.

**This is a genuine tension in the design, worth stating rather than resolving by default.** Cohesion
is what stopped the iteration 1-4 routs, and every loss then came from hulls fighting alone. But
cohesion taken to its limit is a single blob that cannot threaten anything and cannot decline a
fight. The legacy controller sat at the other end - it picked a line and traded, and it also lost
hulls piecemeal. The target is somewhere between, and `LINE_SPREAD_PER_HULL` is the dial.

Outstanding per the author, in priority order: fighter target picks, fight selection, and finishing
targets off. The push addresses the third directly; the density and proximity terms address the
first; fight selection is the recall layer plus the line width, and is the least directly measured
of the three.

### Iteration 17: the blob was the carrier group, not the line

Author, immediately on testing the widened line: *"the line seems to not affect carriers, which are
the bulk of the fleet."*

Correct, and it made the previous iteration's line-widening nearly inert. The forward DEFEND line
with its new spread covers only line and screen hulls - and these fleets run **4-8 carriers to 0-1
line hulls**. Meanwhile every carrier shared **one** station waypoint, so the bulk of the task force
stacked on a single point. *That* stack was the blob the enemy was free to surround, and widening
the forward line never touched it.

`holdCarrierStation` now distributes carriers across a rear line, **one station each**, at
`CARRIER_SPREAD_BASE` (600) + `CARRIER_SPREAD_PER_HULL` (450) x carriers. Per-carrier orders are the
design goals' "micro per-ship control is the exception if and only if it is required" case, and it is
required here because this is where the fleet actually is.

Two implementation details worth keeping:

- **Slots are assigned from carriers sorted by fleet member id**, not list index. Sorting by index
  means one death reshuffles every remaining carrier's station; by stable id a death only compacts
  slots by one, a move small enough that `WAYPOINT_DRIFT` hysteresis usually absorbs it.
- **Drift is now measured per carrier against its own station**, not against a shared point, or the
  metric would report the spread itself as drift.

**General lesson:** a formation change is only as good as its coverage. Check which hulls a geometry
change actually reaches before interpreting its result - the previous iteration's widened front
applied to roughly one hull in seven.

### Iteration 18: three fixes, two of them to my own instrumentation and gates

```
DP exchange: we lost 101, they lost 62   (1.6:1)
pressing      0 of 201 ticks             <- STILL never fired
waypoint lag  max 3141                   <- was 992
STRIKE TARGETS: 0.13, 0.05, 0.03 reached
```

**The push gate was circular a third time.** Targets reached 0.03 hull so the wounded test passed;
the weight test did not. It called `localFriendlyWeight(enemyShip)`, counting *our* hulls within
`LOCAL_RADIUS` of the target - and at a 3200 standoff nothing of ours is ever that close, so the gate
demanded being where the push was supposed to take us. Now `fleetWeight()` (our whole on-map
strength) against the enemy weight *local to the target*: can we mass more there than they hold
there.

**Three unreachable gates in one mechanism** (hull threshold below achievable damage, fleet-wide
ratio in a mirror, proximity that the push itself provides). The common error is writing a
precondition that the mechanism's own effect is needed to satisfy. **Check every new gate by asking
what state must already exist for it to open, and whether this controller can reach that state
without the mechanism.**

**Carrier spacing was badly overshot.** A half-width formulation (`600 + 450 x carriers`) gives these
gaps between *adjacent* carriers:

| carriers | old gap | new gap |
|---|---|---|
| 2 | **3000** | 650 |
| 4 | **1600** | 650 |
| 6 | 1320 | 650 |

Two carriers were stationed 3000 apart. Reported as "a carrier on the end of the line with zero
support fighting 1vMany against capitals" - a string of isolated hulls, not a line. `CARRIER_SPACING`
(650) now sets the gap between neighbours directly, so the front still grows with the fleet while
neighbours stay inside each other's point-defence envelope. Same reasoning that set
`LINE_SCREEN_SEPARATION` to 500; it simply was not applied here.

**`waypoint lag 3141` was the metric measuring the intended spread**, comparing each carrier's
waypoint to the line *centre* - which is now deliberately far from most slots. This exact risk was
noted when per-carrier stations were added and then written incorrectly anyway. It now compares each
waypoint to that carrier's own freshly computed slot.

**Express a formation constraint as the property that matters.** The three geometry numbers that
have survived - `LINE_SCREEN_SEPARATION`, `CARRIER_SPACING`, the wing-reach-derived station - are all
phrased as the thing being guaranteed (stay inside PD range, stay inside wing reach). Every
half-width or flat-distance formulation here has had to be replaced.

### Iteration 19: the press must be a detachment, not a fleet-wide advance

```
pressing     42 of 101 ticks     <- fires at last, after three gate fixes
station      1920..3200          <- the push shortening the standoff
DP exchange: we lost 28, they lost ZERO
```

The press finally fires and is **worse than not pressing at all**.

Author's diagnosis: *"it pushed the entire battle line forward, meaning a bunch of weaker faster
ships ran head first into death even in place where they were already losing. It did not actually
have ships exploit a gap, it just moved forward suicidally."*

**The global advance was a deliberate design choice and it was wrong.** It moved the whole formation
on the reasoning that moving as a body is what distinguished this from the iteration 1-4 routs. But a
global advance pushes hulls forward *including where they are already losing*, which converts
"exploit a weak point" into "advance everywhere".

**What made per-hull advances lethal in iterations 1-4 was the absence of a counterweight, not the
per-hull part.** The recall layer is that counterweight now - a committed hull that finds itself
outnumbered or losing the flux exchange is pulled straight back. That is what makes a detachment
viable where it was not before.

`updatePush` now picks a wounded enemy and commits **the smallest, nearest detachment that can win
there**:

1. candidate must be at or below `PUSH_TARGET_HULL` and inside wing reach;
2. required weight is the enemy weight local to that candidate x `PUSH_SUPERIORITY_RATIO`;
3. our carriers are taken nearest-first, inside `PUSH_COMMIT_RADIUS` (5000), until that weight is
   met - so a press never drags in hulls that cannot arrive in time to matter;
4. committed carriers station off the target at `PUSH_STATION_FRACTION` of the normal standoff;
   everyone else holds the line.

Also fixed: `fallback floor binding` counted 42 "violations" exactly equal to the 42 pressing ticks,
because it tests `station < 3000` and the press shortens the station by design. It no longer counts
while pressing.

**Recurring shape worth noting:** three times now a mechanism has been built fleet-wide when the
useful version was local - the force ratio, the push gate, and now the push itself. For a doctrine
whose whole problem is *which fight to take*, the default should be local.

### Iteration 20: first favourable exchange, and the press had no counterweight

```
DP ours   672 -> 658   (lost 14)
DP enemy  672 -> 598   (lost 74)
exchange: 5.3:1 IN OUR FAVOUR          (previous best was 1.2:1 against)
pressing  37 of 111 ticks with a detachment committed
SIM In Amber Clad  0.90 -> 0.00        first confirmed kill in any summary
```

**First win-shaped result in the project.** One carrier lost in 112s, and the detachment press
converted ground-down damage into an actual kill - the thing that had been missing since the air
group started working. Caveats: the battle was short and unfinished, so this is a favourable
exchange rather than a won battle.

`carrier drift` rose to mean 2107 and that is **expected and benign**: a committed carrier's station
jumps to the target area, so the metric includes transit to a newly assigned push station. Drift
during a press is travel, not disobedience - do not read it as a regression.

**The press's safety argument was false, and the author found the hole.** Reported: *"a weird case
where a losing front decided to push forward instead of retreat."*

The press was justified on the grounds that "the recall layer pulls back any hull that gets it
wrong". But `updateFormationLeash(line, screen)` **never covered carriers** - and these fleets are 7
carriers to 1 line hull, so the counterweight did not exist for the hulls actually being committed.
`updatePush` then selected whichever carriers were *nearest* the target with no check on whether they
were already losing where they stood.

Two fixes, both routing the press through the recall conditions it claimed to rely on:

- A carrier with a live `recallReason` (overextended, locally outnumbered, losing the flux war) is
  **not available to commit**.
- `pushGroup` is pruned **every tick including during the dwell**, so a hull that starts losing
  mid-press is released rather than held in by the hysteresis.

**Lesson: when a mechanism is justified by another mechanism's existence, verify the coverage.** The
claim "the recall makes this safe" was written three iterations before anyone checked that the recall
applied to the hulls in question. It did not, and the two mechanisms shared no code path at all.

### Iteration 21: the detachment press holds up over a full battle

```
duration  668s (661 ticks)        longest recorded by 2.5x
DP ours   669 -> 596   (lost 73)
DP enemy  674 -> 434   (lost 240) -- over a third of their fleet
exchange  3.3:1 in our favour
pressing  347 of 661 ticks
ALL VIOLATION COUNTERS ZERO, including strayed from formation
STRIKE TARGETS: 0.80, 0.27, 0.10, 0.01, 0.03, 0.26
```

Aggregated across every recorded battle, the DP exchange ratio (their losses / ours):

| battle | dur | ratio |
|---|---|---|
| 111645 | 234 | 0.47 |
| 112529 | 191 | 0.48 |
| 114328 | 220 | 0.83 |
| 115319 | 163 | 0.00 |
| 120121 | 200 | 0.77 |
| 120854 | 265 | 0.44 |
| 122713 | 203 | 0.61 |
| 123713 | 100 | 0.00 |
| **124425** | 112 | **5.29** |
| **124931** | **668** | **3.29** |

**The two battles with the committed-detachment press are the two best by a factor of four**, and
every one of the nine before it was at or below 0.83. That is a step change rather than variance,
and the 668s battle shows it holds across a sustained engagement rather than a promising opening.

The aggregate is worth recomputing after each run - the summaries accumulate, so
`saves/common/draconis_tf_battle_*_summary.txt.data` parsed for the two DP lines gives the whole
trend for a few tokens. **One battle is not a winrate**; the author's target is 60-70%, which needs
repeat runs at this configuration before any of it is called settled.

`carrier drift` is now reported **split by press state** - mean while holding versus mean while
pressing. A committed carrier's station jumps to the target area, so drift during a press is transit
to a newly assigned waypoint rather than disobedience, and a single combined figure made the press
working look like a regression (it rose from 1067 to 2107 to 1955 across the three press iterations
while the exchange ratio went from 0.61 to 5.29).

### Where this stands

The mechanisms that measurably earned their place, in the order they were found to matter:

| mechanism | evidence |
|---|---|
| unassigned shared `DEFEND`, engine-distributed | the only configuration that ever reached parity |
| `RALLY_CIVILIAN` for every position order | the only type that is actually obeyed |
| per-deck regroup cycling | enemy losses 0 -> 56 DP in one change |
| air group massed on one target via wing-leader `STRIKE` | first sustained target grind-downs |
| density + proximity penalties on target choice | stopped feeding wings into massed PD |
| recall on overextension / local inferiority / flux war | author-proposed; the counterweight the press needs |
| committed-detachment press | 0.61 -> 5.29 and 3.29 exchange |

Open, in rough priority: repeatability at this configuration; one target per battle still taking no
damage at all; `strike reach` residue (19 of 528); and fight selection, which remains the least
directly instrumented of the author's three original concerns.

### The air group was never attacking its target (per-frame reapply)

Confirmed visually by the author with the overlay: **wings were not attacking the ringed target.**
The summary had already said so without it being read correctly - a target held for 162 of 168 strike
ticks that went `1.00 -> 1.00`, four of five targets taking no damage, and enemy DP unchanged at
237 across 185 seconds while ours fell 235 -> 45.

**Cause: `TaskForceAI` did no per-frame work at all.** Everything sat behind the ~1s tick gate, so
the shared STRIKE was issued once a second and silently replaced in between.

The legacy controller had already found and documented this, with three precedents - worth quoting
because it is the kind of engine behaviour that is invisible from the API:

> the strike cycles only ever run once per ~1s AI tick, so `strikeAssignment` only got (re)applied
> that often too - too coarse. Diable Avionics' own `DALastLineOpeningEscortPlugin` re-verifies its
> assignment against the ship's *actual* current one and reapplies whenever something else has
> silently replaced it; UAF's `uaf_linkedHangar` hullmod refreshes its own `CARRIER_FIGHTER_TARGET`
> flag every single frame.

`reapplyStrikeOrders()` now runs every frame ahead of the tick gate, re-giving the shared STRIKE to
any launched wing leader that no longer holds it. Leaders are **recomputed from the committed decks
each frame** rather than cached, because wings are destroyed and relaunched continuously and a list
captured on the tick is stale within the second.

**This invalidates the air group's entire measurement history.** Every figure for strike
effectiveness - the grind-downs, the target scoring, the density and proximity terms, the commit
timer, the majority-reach filter - was measured while the assignment was being applied for roughly
one frame in sixty. Those mechanisms are not disproven; they were never actually tested.

**Also fixed: the phantom survivor.** `ourField` stalled at exactly 1 in every TaskForce battle,
returning INCONCLUSIVE and making the A/B impossible. Cause: our own 25%-hull withdrawal warps hulls
out and the engine keeps reporting them alive and inside the map, so `ship.isRetreating()` was the
missing predicate - and it matches the author's own definition of a result ("all ships being
destroyed or retreated/warped out").

**And a standing correction on side identity.** In a mirror match the `SIM ` prefix carries *no*
information about which side a hull is on: both fleets are FortySecond, both draw from the same
`DRACONIS` name list, and both are simulator-spawned, so `SIM Bellicose` (ours) and
`SIM The Damascus Road` (theirs) are both legitimately SIM-prefixed. Side identity was inferred from
that prefix twice in this project and reversed both times. Owners are now printed as numbers on
survivors and strike targets. **Never infer side from a ship name here.**

### The air group works: STRIKE belongs on the carrier, not the wing leader

Confirmed on the overlay by the author - wings attack the ringed target - and the result is the best
in the project:

```
DP ours   peak 238 -> 210   (lost 28)
DP enemy  peak 233 ->  60   (lost 173)
exchange  6.18:1 in our favour       duration 447s
on field  ours 6, theirs 1
wings on target  1376 of 3242 wing-ticks (42%)
```

**Two notes in the legacy controller contradict each other, and the earlier one is the true one.**
The pre-M13 note says wings "are actually steered by giving *the carrier* a shared STRIKE
assignment". M13 then moved that assignment to the launched wing leaders to stop carriers charging,
asserting "the wings still get steered exactly as before" - and that assertion is false. Ported
faithfully, including a per-frame reapply, wings provably did not attack the assigned target
(confirmed twice on the overlay; the summary had already said so with a target held 162 of 168 ticks
going `1.00 -> 1.00`).

**A hull holds one assignment, so a carrier cannot have both STRIKE and its station.** That conflict
is why M13 moved the order in the first place. It is resolved by tying the strike to the press: a
committed detachment already means "go finish that target", so a single STRIKE on the carrier
delivers the hull movement the press wants *and* the wing steering, gated by the press's superiority
test and reversible per hull by the recall. Carriers outside the press keep their `RALLY_CIVILIAN`
station and their wings fight locally under vanilla carrier AI - the measured-parity baseline.

Consequently the strike no longer needs its own target selection, commit timer, switch margin or
relaxed fallback: the press is the only target choice, and `PUSH_DWELL_SECONDS` is the hysteresis.
Those four were removed and `scoreStrikeCandidate` moved into the press's candidate ranking, which
had been taking the first qualifying hull in engine order with no scoring at all.

**The air group's entire prior measurement history is void.** Every figure for strike effectiveness -
grind-downs, target scoring, density and proximity terms, commit timer, majority-reach filter - was
recorded while wings were never actually steered. None of it was disproven; none of it was tested.

**Side identity is now settled by measurement, not inference.** Survivors print `own=1` and the
header prints the controller's owner, both reading 1. In a mirror match the `SIM ` prefix carries no
side information - both fleets are FortySecond, same `DRACONIS` name list, both simulator-spawned -
and it was inferred from that prefix twice here and reversed both times.

**`ship.isRetreating()`** is what fixed the phantom survivor that made every TaskForce battle
INCONCLUSIVE: our 25%-hull withdrawal warps hulls out while the engine keeps reporting them alive and
in-bounds.

Two metric artifacts fixed alongside: `lastDecksInReach` was set by the deleted `updateStrikeTarget`
and sat at 0, so the summary claimed "137 of 137 strike ticks had a target reachable by a minority of
decks" when the press requires majority reach to commit at all; and a pressing carrier's stale ideal
slot inflated `waypoint lag`, which should describe station-holding carriers only.

### Fighter target quality and healthy hulls abandoning each other

Two author-reported problems from the first run with a working air group, both traced to code.

**"Chosen fighter targets are terrible - often prefer targets away from the group, not a threat, or
just out of range."** Since the strike is tied to the press, the wings go wherever `updatePush`
points, and `updatePush` only required a candidate be wounded and within **wing reach of a majority
of decks** - up to 4000 units. Nothing required it to be near our fleet or to be threatening it, and
the proximity term at 350 was noise against the 1000-point carrier bonus. Three changes, one cause:

- A **hard limit**: a press target must be within `PUSH_TARGET_RANGE_FRACTION` (0.6) of wing reach
  of the *formation centre* - 2400 units, not 4000. Wing reach describes what the wings can touch,
  not what the task force should commit to.
- `STRIKE_PROXIMITY_WEIGHT` 350 -> **700**, and measured from the formation centre rather than the
  nearest deck, so one forward-drifted carrier cannot make a distant target look close. Inside the
  permitted band the term now ranges 280-700 and genuinely competes.
- `PUSH_TARGET_HULL` 0.65 -> **0.9**. A badly wounded hull is very often one that is *disengaging*,
  so a wounded-only pool actively selects non-threats - and it starves the wings, since the engine
  couples wing steering to hull commitment. Cripples are still strongly preferred by
  `STRIKE_CRIPPLE_BONUS`; the scoring now decides rather than the gate. **This is the air group's
  duty-cycle dial.**

**"Healthy low flux ships retreat with them instead of help... capitals will run when at full hull
and no flux."** This was `recallReason`'s outnumbered test, which was pure arithmetic about the
neighbourhood: enemies massing on one of our hulls raises local enemy weight for *every* friendly
near it, so our ships recalled exactly when a neighbour needed support, regardless of their own
condition.

- The trigger now requires the hull itself to be in difficulty - `RECALL_STRESS_HULL` (0.75) or
  `RECALL_STRESS_FLUX` (0.35). A hull at full health with cold capacitors has no business withdrawing.
- `localSuperiorityRatioFor` scales the threshold by hull size, per the author's own distinction that
  the old behaviour "is fine with cruisers and smaller": frigate 1.82x, destroyer 2.08x, cruiser
  2.34x, capital **2.60x**, against a flat 1.30x before. A capital holding a line against several
  lighter hulls is doing its job, not losing.

### Per-ship instrumentation, and the recall layer is structurally inert

A playtest report named one ship - *"pay close attention to the actions of Musashi, I think this is a
standout of the poor teamwork"* - and **the data could not answer it**. Every field in the summary
was fleet-aggregate. Individual-ship conduct had now been reported twice (a cruiser that ran off, and
this) against an instrument that cannot see a single hull.

The summary now carries a `PER-SHIP` section: for each of our hulls, the orders it actually held in
ticks, its mean and max distance from the fleet's own centroid, its worst hull and flux, and its
fate. Distance is measured from the fleet centroid rather than from a waypoint deliberately - the
question is "did it stay with the group", and in this controller obeying an order and being with the
group have diverged repeatedly.

**`recalls: overextended 0, outnumbered 0, flux war 0` is not the recall layer working quietly - it
is an empty pool.** `updateFormationLeash(line, screen)` only ever covered line and screen hulls,
and these fleets run `carriers=7 screen=0 line=1`, with that single line hull dying at t=126. So the
layer the press's safety argument rests on has been structurally inert for a carrier fleet all along.
This is the *same* gap that was found and fixed for the press two iterations earlier (a carrier with
a live recall reason is excluded from a press, and released if it acquires one mid-press) - fixed
there, never fixed here.

Carriers do get the tactical half via that press exclusion, but no counter records it, so the recall
numbers understate the layer's activity for exactly the hulls that make up the fleet.

Other readings from the same battle: `wings on target` 42% -> **65%**, so the target-quality fix
landed; `strike reach 0 of 122` confirms the majority-reach metric is no longer stale; and the
exchange was still 0.39 with carriers 7 -> 3, so better wing steering alone did not carry the battle.

### Carriers had no disengage at all

The per-ship record answered the question on its first run. Worst hull and flux per hull, losing
battle:

```
0.02/0.96   0.19/0.98   0.03/0.99   0.16/0.99   0.01/0.99   0.89/0.99   0.00/0.99
```

**Every hull fights to ~0.99 flux and near-zero hull.** Nothing disengages. `recalls 1/0/1` across
346 ticks - the flux-war trigger exists for exactly this and fired once - because
`updateFormationLeash(line, screen)` has never covered carriers, and these fleets run 4-7 carriers to
0-1 line or screen hulls. The withdrawal at `WITHDRAW_HULL_FRACTION` (0.25) does fire, visible as
`RETREAT`/`RETREATING` in the record, but hulls reach 0.01-0.02 before escaping, so it is a last rite
rather than a save.

**A carrier cannot be "recalled to the line"** - its station is already the rearmost position, and it
is in trouble because the enemy came to it. So `CARRIER_STRESS_SETBACK` (1400) moves a stressed
carrier's own station further back along the engagement axis, which is the one order it obeys
unconditionally. Trigger is the existing `tacticalRecallReason` (locally outnumbered, or losing the
flux exchange), so it should fire well before the 0.25 withdrawal. New summary field
`carriers backing off` counts it.

**First real verdict:** one of these battles recorded `outcome=LOSS`, so `ship.isRetreating()` did fix
the phantom survivor that made every prior TaskForce battle INCONCLUSIVE. The legacy A/B is unblocked.

Also visible and not yet addressed: `SIM Everest` ended at **0.89 hull, 0.99 flux** with orders held
on only 78 of 346 ticks - a near-undamaged hull that contributed little and was mostly unassigned.
That is a different failure from the flux-locked majority and worth a separate look.

**Instrument bug fixed in the same pass:** `trackShips` did not exclude off-map hulls, so ships held
by `XLII_WarpInScript` - whose stats it freezes - reported `flux Infinity` (level divided by a zeroed
capacity) and ~15250 distance from the fleet, from the holding point at `(0, +/-20000)`.
`countFieldAndDP` filtered those; the new tracker did not.

### Process note on editing this file

Three separate corruptions in this session came from `str.index()`/slice edits matching text that
appears more than once: the system doc was destroyed and rebuilt from a persisted tool output, 20
methods were deleted from `TaskForceAI` and reconstructed by hand, and a 100-line block was
duplicated in `TaskForceBattleLog`. **Use anchored unique replacements, or brace-matched removal by
method name, and assert uniqueness before editing.** `TaskForceBattleLog.tick()` also now takes 34
parameters and that call has been broken three times - worth collapsing into a state object.

### Files

| file | role |
|---|---|
| `TaskForceAI.java` | the controller, ~730 lines (legacy: 2784) |
| `TaskForceDebugOverlay.java` | world-space overlay |
| `DoctrineController.java` | the two-line interface the plugin drives |
| `CarrierDoctrinePlugin.java` | branches on `draconisCarrierDoctrineTaskForce` |

The gate's hullmod constants and majority check are duplicated from `CarrierDoctrineAI` on purpose
rather than extracted - the legacy class is the safety fallback and should not be edited while it
holds that job. The duplication ends when it is deleted.

### Debugging

- `draconisCarrierDoctrineDebugMessages` - on-screen transitions and the overlay.
- `draconisCarrierDoctrineTrace` - one `XLII_TF` line per second to `starsector.log`.
- Overlay: role rings (carrier cyan, screen yellow, line orange), the two DEFEND waypoints as red
  rings joined by a line (yellow in aggro), the carrier setback point as a cyan ring, the fixed
  anchor as a white cross, escorts green, carrier leashes violet. Everything reads the issued order
  or the live value on the ship, never re-derived intent.

**A standing lesson from this system's history:** judge a mechanism by whether the trace shows it
*engaged*, before judging whether it helped. Three mechanisms here were assessed on battle outcome
while the trace later showed they had barely fired at all (`ENGAGE`: 0% of ticks; wing targeting:
13.7%), and one architecture was nearly abandoned on a probe that was empty by design.

### Not built

The aggression layer beyond Threat's own transient aggro mode. Standing behavioural buffs measured
as the worst configuration tried (iteration 4). Anything here would be behavioural rather than
numeric - no CR, flux, armour or damage - so that "does not visibly cheat" still holds.

---

## Legacy controller (CarrierDoctrineAI)

## Overview

AI-fleet-only "carrier doctrine" controller for the FortySecond Battlegroup (the Draconis
Defence Alliance's carrier-centric sub-faction), aiming for the *feel* of WWII US Navy carrier
task force doctrine, not a literal port of it. Exclusive to AI-controlled fleets - it never
runs for the player's own side, by design.

Structurally mirrors vanilla's `ThreatCombatStrategyAI` (one instance per battle, ticked at
~1s, actuates through `CombatTaskManagerAPI`, bypasses the normal admiral AI via
`setNoOrders(true)` while active) - see `docs/architecture/threat-faction-ai.md` for that
reference. The gating logic is this doctrine's own, not shared with Threat.

## Files

| File | Role |
|---|---|
| `src/levianeer/draconis/data/scripts/combat/carrierdoctrine/CarrierDoctrineAI.java` | The brain - one instance per battle, owner 1 only |
| `src/levianeer/draconis/data/scripts/combat/carrierdoctrine/CarrierDoctrinePlugin.java` | Trivial `BaseEveryFrameCombatPlugin` wrapper, installed once |
| `src/levianeer/draconis/data/scripts/combat/carrierdoctrine/CarrierDoctrineTags.java` | Hull tag constants (`XLII_CARRIER`/`SCREEN`/`BATTLELINE`/`PICKET`) |
| `src/levianeer/draconis/data/scripts/combat/carrierdoctrine/CarrierDuty.java` | `STRIKE`/`CAP` enum |
| `src/levianeer/draconis/data/scripts/hullmods/XLII_FortySecond.java` | Pre-existing FortySecond hullmod; bootstraps the doctrine via `applyEffectsAfterShipAddedToCombatEngine`, delegating to `CarrierDoctrinePluginResolver` - no separate bootstrap hullmod |
| `src/levianeer/draconis/data/scripts/combat/carrierdoctrine/CarrierDoctrinePluginResolver.java` | Non-destructive override point - see "External override hook" below |
| `src/levianeer/draconis/data/scripts/combat/carrierdoctrine/CarrierDoctrineDebugOverlay.java` | World-space visual debug overlay - see "Debug tooling" below |

Role tags live on the 8 FortySecond **skin** files (`data/hulls/skins/XLII_*_fortysecond.skin`),
**not** `ship_data.csv`. A skin's own `"tags"` array fully *replaces* the base hull's tags
rather than inheriting them (confirmed empirically: 0 of 64 vanilla skins show any tag overlap
with their base hull, and no `removeTags` field exists) - tagging the base hull would never
reach a deployed FortySecond-skinned ship.

## Current role tag assignment

| Tag | Skins |
|---|---|
| `XLII_CARRIER` | Shaobi, Alrakis, Alwaid (XLII) |
| `XLII_SCREEN` | Errakis, Eltanin (XLII) |
| `XLII_BATTLELINE` | Juza, Tianlong (XLII) |
| `XLII_PICKET` | Alruba (XLII) |

## Gating (two independent checks, re-evaluated every ~1s tick)

1. **Hard size gate**: the largest deployed `XLII_CARRIER`-tagged ship's hull size must be ≥
   the largest hull size among *all* deployed non-fighter ships on that side. A bigger
   non-carrier ship present - including one that reinforces mid-battle - means this isn't a
   carrier-led force; the whole controller deactivates and hands control back to the admiral AI.
2. **FortySecond majority gate** (`findFortySecondGateFailure`): FortySecond doesn't need every
   deployed ship to be FortySecond - it "assumes command" of a fleet mixing it with regular
   Draconis Alliance or Alliance Intelligence Office ships (neither has a distinct hullmod of
   its own, both are just `XLII_draconishull`) as long as FortySecond is the fleet-point
   majority (`FORTYSECOND_MAJORITY_FRACTION`, default 0.5 - a strict majority). A ship carrying
   *neither* `XLII_fortysecond` nor `XLII_draconishull` - truly unrelated to Draconis - still
   fails the gate outright regardless of FP totals, same strict idiom vanilla
   `ThreatCombatStrategyAI` uses for its own hullmod check. Chosen over a campaign-layer faction
   lookup (`CampaignFleetAPI.getFaction()`) because it's combat-API-only - works in missions/the
   simulator too, not just real campaign battles - and simpler. Non-FortySecond ships swept up
   this way get no doctrine-assigned role (FortySecond tags only exist on the 8 FortySecond
   skins) - they fall back to search-and-destroy (the API's documented default for an
   unassigned member with no admiral orders), fighting outside doctrine's coordination rather
   than idling.

`deactivate()` resets *everything* (assignments, duty maps, strike/CAP-ladder timers) so a
fleet that drops out and later re-qualifies starts clean rather than resuming stale state.

## M1 - Role tagging & formation geometry

- Screen/battleline/picket tags are honored only within a soft per-ship size band relative to
  the carrier (screen strictly smaller than the carrier; battleline within one size class of
  it; picket frigate-class or smaller) - a mistagged ship for the current carrier just falls
  through to default AI, it doesn't abort the whole controller.
- Formation geometry is always a ratio of something the battle already measures, never a fixed
  distance: carrier standoff = 1.35× the enemy's longest non-missile weapon range; screen ring
  = 0.65× the *shortest*-ranged screen ship's own PD range (sizing off the longest would leave
  short-ranged escorts outside the bubble); battleline held 60% of the way from the carrier
  group to the enemy's center of mass; picket on a flank.
- Role-starved fallback: with no dedicated battleline ship deployed at all (e.g. 1 Alwaid + 5
  Errakis), the screen bucket takes over the battleline's forward position instead of its usual
  ring, since a ship can only hold one `CombatTaskManagerAPI` assignment at a time - there's no
  "ring AND hold the line" on the same ship.

## M2 - Deck-load strike/recover

- `assignCarrierDuties`: resolves each carrier's wing-based capability (`BOMBER`→STRIKE,
  `INTERCEPTOR`→CAP, `FIGHTER`→both/flex, `SUPPORT`/`ASSAULT` ignored) into one duty per cycle.
  For genuinely dual-capable carriers, decided by counting dedicated BOMBER vs INTERCEPTOR
  wings (flex FIGHTER wings excluded from the count) and picking whichever role dominates. A
  genuine tie in that count (including 0-0, a FIGHTER-flex-only carrier) falls back to hull
  size: CRUISER-or-bigger leans STRIKE, DESTROYER-or-smaller leans CAP - keeps the biggest,
  most valuable strike wings concentrated on the biggest hulls rather than split on a coin-flip.
  **Bug fixed during testing**: a naive "can it strike at all → STRIKE" tie-break was tried
  first and was wrong - almost every FortySecond carrier variant carries at least one flex
  FIGHTER wing, so that rule sent nearly everything to STRIKE regardless of actual loadout
  (e.g. `XLII_alrakis_Escort`: 2 interceptors + 1 fighter + 0 bombers was still defaulting to
  STRIKE). The dominant-role-count fix gives standing CAP coverage from correctly-classified
  Escort-type carriers instead of relying entirely on reactive promotion.
  **Second bug fixed during testing**: `updateCapLadder`'s promotion picked whichever eligible
  carrier happened to be first in deployment-order iteration - no size preference at all. That
  could just as easily grab the biggest carrier (most strike wings) for CAP duty as a small
  one, making a coordinated strike look "uncoordinated" once its heaviest hitter got peeled off
  to orbit on defense. Now picks the *smallest* eligible carrier to promote, sacrificing the
  least valuable striker instead of an arbitrary one.
- `runStrikeCycle`: STRIKE-duty carriers hold Regroup (`setPullBackFighters(true)`) until every
  one's `getSharedFighterReplacementRate()` clears 85%, then launch together at one shared
  target (`pickStrikeTarget` - enemy carriers first via vanilla `ShipTypeHints.CARRIER`, then
  highest flux level, then biggest hull). Recalls to Regroup once the *minimum* FRR among them
  drops below 55%. Re-applies `setShipTarget` every tick while launched, since vanilla carrier
  AI can re-pick its own target on its own.

## M3 - CAP ladder & fighter sweep

- `updateCapLadder`: if enemy BOMBER wings within their own `FighterWingAPI.getRange()` of the
  carrier group outnumber current CAP coverage (natural + promoted), pulls one dual-capable
  STRIKE-duty carrier onto CAP. Each promotion/release decision holds for 15s before being
  reconsidered (hysteresis on a binary decision, not a threshold band).
- `updateCapEscort`: every CAP-duty carrier targets whichever of *our own* carriers has the
  most enemy fighter presence of **any** role nearby - deliberately broader than the
  bomber-specific promotion trigger, since escort response shouldn't be limited to only
  incoming strikes. `setShipTarget` on a friendly ship is what makes its wings escort it.
- Fighter sweep: STRIKE-duty carriers split into "sweep" (no bomber wing at all,
  flex-FIGHTER-only) and "main" (≥1 bomber wing) - since a carrier launches all its wings
  atomically (`setPullBackFighters` is per-ship, not per-wing), the split is which *carriers*
  go in which wave, not which wings on one carrier. Sweep carriers launch immediately on
  deck-load-ready; main-wave carriers hold 4s longer. Falls back to launching everyone together
  if there's nothing to stage (all-bomber or all-fighter-only composition).

## Debug tooling

`CarrierDoctrineAI.debugMessagesEnabled` (settings.json key
`draconisCarrierDoctrineDebugMessages`, default `false`) gates two things:

- Throttled on-screen combat messages for every state transition (gate ACTIVE/INACTIVE, STRIKE
  LAUNCHED/SWEEP/MAIN WAVE/RECALLED, ROTATION STARTED/SWAP/PAUSED, CAP PROMOTION/RELEASED).
  `starsector.log` additionally gets throttled `log.info` lines for gate-failure reasons (naming
  the specific offending ship for the hullmod check) and the current carrier→duty assignment map,
  independent of the on-screen messages and always on regardless of the flag.
- **`CarrierDoctrineDebugOverlay`**, a world-space `BaseCombatLayeredRenderingPlugin` attached
  once per battle by `CarrierDoctrinePlugin` alongside the AI itself. Draws, every frame:
  - A colored ring under each ship for its doctrine role (carrier=cyan, screen=yellow,
    battleline=orange, picket=magenta), read from `lastCarriers`/`lastScreen`/`lastBattleline`/
    `lastPickets` (role-bucket snapshots `advance()` keeps purely for this - role isn't otherwise
    persisted anywhere since every other consumer only needs it within the same tick).
  - A triangle (STRIKE) or square (CAP) above each carrier for its current `CarrierDuty`.
  - A white line (+ diamond marker on the target) from every currently-striking carrier to the
    strike wave's actual target - reads `activeStrikeStrikers`/`activeStrikeTarget` (ground
    truth, see M10) rather than re-deriving intent from `carrierDuty`/`strikeTarget`/
    `rotationTarget`, so it shows who's *really* being ordered to strike right now.
  - A line from every CAP-duty carrier to whatever `ship.getShipTarget()` actually currently is -
    green if that's a friendly ship (escorting, the expected case), orange if it's an enemy
    (harassing/intercepting, or worth a second look - could be a stale STRIKE target that never
    got cleared when that carrier was pulled onto CAP duty). Also ground truth, read directly off
    the ship rather than re-derived.

  The whole point of reading ground truth instead of intent on both lines: a carrier whose actual
  behavior has drifted from what the doctrine meant it to do shows up as a visibly wrong line
  instead of being silently masked by "well the AI *meant* to send it there." This is exactly how
  the M10 bugs below were found and confirmed fixed.

## M4 - Mission flag & station defense

- Mission flag (COVER vs DESTROY), keyed off
  `CombatFleetManagerAPI.isDefendingStation()`.
  - COVER: battleline never advances past carrier-standoff + one enemy-gun-range from the
    carrier group ("protected zone"), unless released (enemy surface ships already inside the
    zone, or the enemy has no carriers left - "TF 34 release" rule). Carrier strikes restricted
    to targets inside the protected zone.
  - DESTROY: battleline advances unrestricted, carriers follow at standoff. "Leyte rule": in
    the role-starved screen-covers-battleline fallback (see M1), never send *every* escort
    forward - hold one back to guard the carriers, since DESTROY has no restriction otherwise
    stopping the carrier group from being left with zero protection.
  - This is also where the station-battle gap gets solved - nothing before M4 ever decides "go
    attack *this* objective," only relative position.
  - **Formation anchor** (`getFormationAnchor`): when defending a friendly station, the
    station's position - not the carriers' own moving average - becomes the anchor for
    everything (standoff axis, protected zone, CAP-ladder threat detection, strike-target
    restriction). A station is a fixed, stable point worth protecting in its own right, not
    just one more data point to blend into `centerOf`. Falls back to the carrier average if no
    friendly station is deployed. Stations and their modules (`isStationModule()`) are also
    excluded from the hard size gate's `fleetApex` check - a defended station being
    hull-size-huge must not disqualify Shaobi/Alrakis-led doctrine just because it isn't
    Alwaid-sized.
  - **Bugs found and fixed during testing, worth remembering**:
    - `getEnemyLongestNonMissileRange()` originally included enemy stations, whose weapon
      range is a siege-objective balance number (often a large fraction of the map), not a
      mobile threat - this was sending carrier standoff to absurd distances. Excluding
      `isStation()` wasn't enough by itself: big stations deploy as a main hub *plus separate
      weapon modules* (`isStationModule()`), and the modules are usually where the actual
      long-range guns live. Both are now excluded.
    - `carrierLoc`/`battlelineLoc` were originally derived from the carriers' own current
      position (`carrierCenter`), which is a feedback loop - each tick's order was computed
      from where the *previous* order had already moved the carrier. Solving the resulting
      recurrence showed a stable fixed point at ~1.67x the configured standoff, not the
      standoff itself. Fixed by anchoring `carrierLoc` directly off `enemyCenter`/the formation
      anchor (never off the carrier's own position), then deriving `battlelineLoc` from that
      stable point.

## M5 - Endurance/withdrawal & continuous-flow rotation

- **`handleWithdrawals`**: any deployed non-fighter ship on our side - every role, not just
  carriers - gets ordered to retreat (`taskManager.orderRetreat`) once it's either a hull
  cripple (`getHullLevel() < CRIPPLE_HULL_FRACTION`, 0.45) or PPT-exhausted (CR drained to
  `PPT_EXHAUSTED_CR_FRACTION`, 0.65, of its own max). Both thresholds were bumped up from an
  initial 0.3/0.5 after testing - withdraw earlier rather than waiting until a ship is nearly
  dead. PPT exhaustion is detected without a direct PPT-seconds accessor: CR only drains once
  peak performance time has actually run out, so "CR drained to a fraction of its own
  `getMaxCombatReadiness()`" is the practical "out of fuel" proxy. Either condition pairs the
  retreat with a `LIGHT_ESCORT` assignment from the nearest other healthy ship (same idiom as
  vanilla/Threat's own escort assignments), and is tracked in `withdrawingShips` so the order is
  only issued once per ship. Stations are excluded via `canBeGivenRetreatOrders()` - they can't
  retreat at all.
  **Retreat is ordered as `direct=true`**: every Draconis/FortySecond hull carries
  `XLII_SystemHullModBase.WarpDriveScript`, whose only activation condition is
  `ship.isDirectRetreat()` - a direct retreat order is exactly what flips that flag. Ordering a
  plain (non-direct) retreat, as the first implementation did, left withdrawing ships sailing
  for the map edge instead of actually Transverse Jumping out like every other Draconis retreat.
- **CAP handoff**: `updateCapLadder` now measures CAP coverage *before* checking the hysteresis
  hold, and resets the hold to zero the instant coverage drops versus the last tick (a CAP
  carrier just died, retreated via the above, or had its promotion invalidated) - the hold
  exists to stop flip-flopping in a stable situation, not to delay reacting to an actual loss of
  coverage for up to `CAP_LADDER_HOLD_SECONDS`.
- **Continuous-flow rotation** (`runRotatingMainWave`): once there are 2+ bomber-carrying
  ("main") STRIKE carriers, the old synchronized single-group cycle (M2) is replaced by two
  alternating groups - while one is out on a strike, the other is already rebuilding FRR in
  Regroup, and they swap the instant the active group needs to recall and the standby group is
  ready, rather than the whole main-carrier set pulsing on/off together with a gap where nothing
  is striking. Sweep carriers aren't split into the rotation; they launch alongside whichever
  group is currently active, since their soak-PD role is relevant any time a strike is out at
  all. With 0-1 main carriers there's nothing to alternate between, so the original M2
  single-group cycle still applies directly - this is also exactly the doc's "one carrier: run
  strike/rebuild cycles" case. Switching between the two modes (e.g. a main carrier dies,
  dropping from 2 to 1) resets whichever mode's state isn't currently active, so there's no
  stale launched/target state left over when the carrier count crosses back and forth across 2.
  **Interpretation note**: the design doc's own phrasing for two carriers was "alternate strike
  and CAP," but forcing a bomber-heavy carrier into CAP duty makes little sense given duty is
  decided by loadout dominance (M2) - a bomber carrier doesn't have the interceptors to do CAP
  well. Implemented instead as alternating strike/rebuild between bomber-carrying STRIKE
  carriers specifically, which fits the existing architecture and still delivers the actual
  goal (continuous strikes instead of synchronized pulsing) without fighting the duty model.

## Code review pass (post-M5)

A full-system `/code-review` pass surfaced 10 confirmed findings, all fixed:

- **Critical**: `findFortySecondGateFailure` didn't exclude stations/modules the way the size
  gate does - a defended friendly station always failed the FortySecond-hullmod check (it isn't
  FortySecond-skinned), meaning the entire M4 station-defense path was unreachable dead code
  until this was fixed. Same exclusion now applied there.
- The command-point grant (`modifyFlat("CarrierDoctrineAI", 1e9)`) was unconditional in the
  constructor - which runs the instant *any* `XLII_fortysecond` ship enters combat on either
  side, gate or no gate - and was never removed. A player flying a single FortySecond ship into
  an ordinary fight against an unrelated vanilla enemy would permanently CP-inflate that enemy's
  admiral AI for the whole battle. Moved the grant into `activateIfNeeded()` (only once the gate
  actually passes) and added the matching `unmodifyFlat` in `deactivate()`.
- `deactivate()`'s fighter/target handback loop iterated `carrierDuty.keySet()`, which
  `assignCarrierDuties` only populates for carriers with a non-empty capability - a carrier that
  lost its last useful wing would silently drop out of that map and stay pulled-back forever,
  surviving even a later `deactivate()`. Now iterates `carrierCapability.keySet()` instead (every
  processed carrier ends up there, empty capability or not), and also clears `setShipTarget`
  (previously only `setPullBackFighters` was reset).
- The "no deployed members" early return in `advance()` skipped `deactivate()`, unlike every
  other failing-gate exit path - fixed.
- No `isAlly()` filtering anywhere, unlike `ThreatCombatStrategyAI`'s own precedent of filtering
  every member by `isAlly() == allyMode`. Added once, at the point `deployed` is first fetched in
  `advance()` (cascades into every derived bucket/method automatically), plus at
  `getFriendlyStation()`'s separate `getDeployedCopyDFM()` call.
- The withdrawal `LIGHT_ESCORT` `AssignmentInfo` created in `handleWithdrawals` was a local
  variable, unlike the four formation-assignment fields `deactivate()` explicitly tracks and
  removes. Added `withdrawalEscortAssignments` to close the gap.
- `wing.getSpec()` null-checks were inconsistent - present in `countEnemyFighterWingsNear`,
  absent in `updateCarrierCapability`/`assignCarrierDuties`/`hasBomberWing`. Added for
  consistency.
- `DEBUG_MESSAGES` defaulted `true` with a comment saying to strip it "once M1 is confirmed" -
  stale now that M1-M5 are all implemented and the flag covers far more than the original gate
  flip/flop. Flipped the default to `false`; `starsector.log` diagnostics are unaffected either
  way and always run.
- The four-field strike-state reset (`strikeLaunched`/`mainWaveReleased`/`sweepTimer`/
  `strikeTarget`) was copy-pasted at four separate call sites. Extracted into
  `resetSingleGroupStrikeState()`.

## M6 - Correctness-adjacent doctrine fixes

Both came out of a doctrine-vs-implementation drift review, not simulator testing - gaps
against the original design doc that also happen to be real effectiveness risks, not just
authenticity nitpicks.

- **Battleline fighter-range cap** (`getOwnFighterEngagementRange`): the doc requires
  "line-to-enemy distance stays under about half of fighter engagement range," so the carriers'
  own strikes can still reach over the line. `battlelineLoc` was purely
  `BATTLELINE_ADVANCE_FRACTION` (0.6) of the carrier-to-enemy gap, with no check against actual
  fighter range - risking the line pushing far enough that a strike couldn't reach the target,
  silently wasting everything M2/M3/M5 built. Fixed: compute the minimum wing range (not
  average - conservatively, every strike wing needs to be able to reach) across every
  STRIKE-duty carrier's wings (same `FighterWingAPI.getRange()` pattern already used for enemy
  wings in `countEnemyFighterWingsNear`), and clamp `battlelineLoc`'s distance from `carrierLoc`
  to half of that. Falls back to no cap if there's nothing on STRIKE duty with an actual wing
  (e.g. an all-CAP fleet).
- **Target-priority concentration** (`isEngagedByBattleline`): `pickStrikeTarget` was missing
  the doc's third tier, "capitals already engaged by our line." Added a scoring bonus (+75,
  between the hull-size and flux-level factors in magnitude) for enemy ships within one of our
  battleline ships' own weapon range - a proxy for "already engaged," since there's no reliable
  way to query a ship's current live target. `getShipLongestNonMissileRange` was extracted from
  `getEnemyLongestNonMissileRange`'s loop body to share with this. Required threading
  `battleline` down through `runStrikeCycle`/`runRotatingMainWave`/`pickStrikeTarget`, none of
  which previously received that bucket.

## Amendment (post-M6) - FortySecond majority gate

Requested directly, not part of the M6/M7/M8 drift-review plan: the exclusivity gate was too
strict for a real scenario - FortySecond mixing with regular Draconis Alliance or Alliance
Intelligence Office ships in the same fleet. `findFortySecondGateFailure` no longer requires
every deployed ship to carry `XLII_fortysecond` - it now tallies fleet-point cost by hullmod
(FortySecond vs the shared `XLII_draconishull`, since neither regular Draconis nor Intel Office
has a distinct hullmod of its own) and "assumes command" of the whole fleet as long as
FortySecond exceeds `FORTYSECOND_MAJORITY_FRACTION` (default 0.5, a strict majority) of the
combined total. A ship carrying *neither* hullmod - genuinely unrelated to Draconis - still
fails the gate outright regardless of FP totals, preserving the original protection against
leaking onto an unrelated fleet.

Explicit design call (confirmed, not assumed): non-FortySecond ships swept into an "assumed
command" mixed fleet get no doctrine-assigned role at all, by choice - the `XLII_CARRIER`/
`SCREEN`/`BATTLELINE`/`PICKET` tags only exist on the 8 FortySecond skins, so a plain Draconis/
Intel-Office ship falls through every role bucket untouched. With the admiral suppressed and no
`CombatTaskManagerAPI` assignment, it defaults to search-and-destroy (the API's documented
behavior for an unassigned member) - it still fights, just outside doctrine's coordination.
Left this way deliberately for now rather than extending role tags to non-FortySecond hulls.

## M7 - Doctrine refinements

- **Picket ratio-fix** (`getPicketFlankDistance`): `PICKET_FLANK_OFFSET` was a flat 2000-unit
  constant, not a ratio of anything the battle measures - contradicted the design principle set
  back in M1 itself. Fixed: pickets now sit at `PICKET_FLANK_RANGE_MULT` (0.75) of our own
  STRIKE-duty wings' fighter engagement range (`getOwnFighterEngagementRange`, reused from M6),
  matching the doc's "near the edge of fighter range" framing for pickets specifically. Falls
  back to the same ratio of carrier standoff when there's nothing on STRIKE duty to measure a
  fighter range from at all (e.g. an all-CAP fleet).
- **Late-war sweep-gating** (`isMainWaveReadyToRelease`/`isTargetContested`): the fighter sweep
  (`SWEEP_DELAY_SECONDS`) was purely a timing offset - main (bomber) carriers released a flat
  few seconds after the sweep regardless of whether the target was actually still defended.
  Real late-war task forces held the main wave until the *target* had lost local air cover, not
  just "N seconds after the sweep went out." Fixed: once the base delay elapses, the main wave
  only releases if the target isn't still contested (any enemy fighter wing within its own
  commit range of the target, reusing `countEnemyFighterWingsNear` pointed at the target instead
  of the carrier group) - extending the hold up to `SWEEP_MAX_CONTESTED_EXTENSION_SECONDS` (6s)
  past the base delay before releasing anyway regardless, so a target that never clears can't
  hold the main wave forever.
  **Bug found and fixed in the same pass**: `runRotatingMainWave` (M5's continuous-flow
  rotation) never had sweep-staging at all - sweep carriers and the active main group always
  launched together with no delay, silently losing the fighter-sweep advantage the moment 2+
  main carriers triggered rotation mode. Added `armSweepStaging`, called on both the rotation's
  first launch and every subsequent swap, so each wave gets its own sweep-ahead treatment
  regardless of which cycle mode is running.

## M8 - Flavor/polish

(M8 originally also included carrier evasion - a group-level standoff boost when a carrier was
under direct threat. Removed entirely post-M12; see "Removed: carrier evasion (M8 + M12)" below.)

- **Picket unpredictability** (`updatePicketUnpredictability`): adapted
  `ThreatCombatStrategyAI`'s own Search & Destroy randomization for Skirmish-tagged units,
  applied to Pickets - on an average ~105-135s cycle (`PICKET_SND_BASE_SECONDS` +
  `PICKET_SND_TIMER_SECONDS` jittered), each picket independently has `PICKET_SND_FRACTION`
  (50%) odds to go rogue for 45-75s via `AIFlags.IGNORES_ORDERS` set directly on the ship.
  Deliberately does *not* touch the shared picket `DEFEND` assignment at all (unlike Threat's
  own `cancelOrders` call before setting the flag) - removing a shared `AssignmentInfo` through
  one member's lookup risks cancelling it for every picket sharing it, not just the one going
  rogue. `IGNORES_ORDERS` alone sidesteps that since it's a per-ship AI override independent of
  the assignment's bookkeeping. Pure timer, not threat-reactive, matching Threat's own "some
  units just go feral" flavor rather than anything tactical.

## External override hook (for a separate tuning/testing mod)

`XLII_FortySecond.applyEffectsAfterShipAddedToCombatEngine` no longer instantiates
`CarrierDoctrinePlugin` directly - it calls `CarrierDoctrinePluginResolver.installIfNeeded(engine)`.
This exists purely to let a separate, experimental companion mod (built for macro-AI
tuning/testing - not part of this repo) swap in its own plugin for a battle without ever
touching this codebase, so the real doctrine stays the only thing that ships to players who
don't have that companion mod installed.

Resolution order, every battle (guarded by a static `lastResolvedEngine != engine` check, since
`applyEffectsAfterShipAddedToCombatEngine` fires once per ship, not once per battle):
1. Checks whether a mod with id `CarrierDoctrinePluginResolver.OVERRIDE_MOD_ID`
   (`"XLII_carrierDoctrineHarness"`) is enabled via `isModEnabled` - the same mod-presence
   pattern already used for optional Nexerelin integration.
2. If enabled, reflectively instantiates
   `CarrierDoctrinePluginResolver.OVERRIDE_PLUGIN_CLASS`
   (`"levianeer.draconis.harness.ExperimentalCarrierDoctrinePlugin"`) via a public no-arg
   constructor and checks it's actually a `BaseEveryFrameCombatPlugin`.
3. Falls back to the real `CarrierDoctrinePlugin` if the companion mod isn't enabled, the class
   isn't found, the constructor doesn't exist, the instance is the wrong type, or literally
   anything else goes wrong (`catch (Throwable t)`, deliberately broad - a broken or missing
   harness mod must never be able to take the real doctrine down for anyone else).

A companion mod using this hook must declare Draconis-Fleet as a dependency in its own
`mod_info.json` (so this class and `CarrierDoctrinePlugin` are already loaded) and ship a class
at exactly that name/package implementing the contract above. Nothing else in Draconis-Fleet
needs to change to add further override points later - this is the only one that currently
exists.

## M9 - Review-driven doctrine upgrades

Seven changes from an external tactical review, all landed together since they interact (the
local force ratio in particular feeds two separate decisions):

- **Flux-window strikes**: `pickStrikeTarget` now scores `isVenting()` targets
  (`VENTING_TARGET_BONUS`) alongside the existing `isOverloaded()` bonus (bumped to
  `OVERLOADED_TARGET_BONUS`). More importantly, both `runStrikeCycle` and `runRotatingMainWave`
  now pick their *candidate* target before checking deck-load readiness, and launch at a lower
  bar (`VULNERABLE_LAUNCH_FRR_THRESHOLD`, ~70%) if that candidate is already overloaded or
  venting (`isVulnerableTarget`/`resolveLaunchThreshold`) - a wave timed to arrive on a flux-locked
  target is far deadlier than one timed purely off our own FRR clock, and players vent/overload
  on a schedule that's worth exploiting.
- **Objectives**: `updateObjectiveCapture` gives pickets not currently needed for flank duty a
  `CAPTURE` assignment on the nearest uncaptured `BattleObjectiveAPI` (nav buoy/sensor
  array/comm relay), nearest-picket-to-nearest-objective pairing, one picket per objective.
  Released back to flank duty once the objective is ours or the picket dies. `updateFormation`
  excludes these pickets from the flank DEFEND assignment (via `objectiveCaptureAssignments`)
  so it doesn't silently override the CAPTURE order every tick. With `setNoOrders(true)`
  suppressing the admiral and nothing else in the doctrine ever touching objectives, this was
  previously ceding every nav/comm/sensor point - free CP, speed, and ECM - for the whole battle.
- **Local force ratio**: `computeLocalForceRatio` sums DP x CR x hull x flux-headroom
  (`computeShipForceScore`) over our battleline+screen vs. enemy ships within
  `LOCAL_FORCE_RADIUS_MULT` x enemy gun range of where the line currently sits - radius centered
  on `lastBattlelineLoc` (last tick's final position, not the one about to be computed), the same
  anti-feedback-loop idiom the M4 bug note already established for `carrierLoc`/`battlelineLoc`.
  `resolveBattlelineAdvanceFraction` maps the ratio onto the battleline's advance fraction,
  piecewise-linear through (fallback threshold, `BATTLELINE_ADVANCE_FRACTION_FALLBACK` 0.35),
  (1.0, the baseline `BATTLELINE_ADVANCE_FRACTION` 0.6), (push threshold,
  `BATTLELINE_ADVANCE_FRACTION_PUSH` 0.75) - replacing the fixed geometry point that previously
  held regardless of whether the line was winning or losing there.
- **Finish cripples**: `pickStrikeTarget` adds `CRIPPLE_TARGET_BONUS` for enemies below
  `CRIPPLE_TARGET_HULL_FRACTION` (0.4) hull, and `RETREATING_TARGET_BONUS` via
  `isEnemyRetreating` - checks the candidate's own-side `CombatTaskManagerAPI` (both the ally and
  non-ally task manager, since targeting here doesn't otherwise filter by allied sub-fleet) for a
  `RETREAT` assignment. A kill that sticks hurts the player across the whole campaign, not just
  the current fight.
- **Player flagship**: `pickStrikeTarget` adds `PLAYER_FLAGSHIP_TARGET_BONUS` when the candidate
  is `engine.getPlayerShip()`. Scoped to targeting weight only, not a separate "is the flagship
  overextended" detector - the existing scoring (carrier/engaged/flux/cripple bonuses) already
  produces real pressure on an exposed flagship without adding a speculative heuristic for
  "overextended" that the review didn't actually specify how to measure.
- **Predictability**: `deckLoadThresholdInstance`/`recoveryThresholdInstance`/
  `vulnerableLaunchThresholdInstance`/`offCycleLaunchThresholdInstance`/`sweepDelaySecondsInstance`
  are each the corresponding public static baseline jittered by `THRESHOLD_JITTER_FRACTION`
  (+-10%) once in the constructor - set per battle instance, not per tick, so the baseline stays
  the single source of truth for balance tuning while actual play never sees the exact same
  number twice. The single-group strike cycle additionally rerolls `offCycleThisWave`
  (`OFF_CYCLE_STRIKE_CHANCE`, ~12%) every time `resetSingleGroupStrikeState` fires - a chance to
  launch anyway at `offCycleLaunchThresholdInstance`, independent of target vulnerability, so the
  cycle doesn't always wait for either the FRR clock or a flux window. Deliberately *not* applied
  to the 2+-carrier rotation path (M5) - rotation already varies via the jitter plus its own swap
  timing, and a second randomized trigger there risks fighting the rotation handoff logic for
  little added benefit. Sweep timing (`armSweepStaging` and the inline sweep-launch assignment in
  `runStrikeCycle`) gets its own extra +-15% per-wave variance on top of the per-battle jitter, so
  it isn't even consistent within one fight.
- **Conditional withdrawal**: `resolveCrippleThreshold` scales `CRIPPLE_HULL_FRACTION` by
  `WITHDRAWAL_WINNING_HULL_MULT` (0.6, retreat later) or `WITHDRAWAL_LOSING_HULL_MULT` (1.25,
  retreat earlier) off the same local force ratio - `handleWithdrawals` no longer pulls a
  hull-cripple out of a fight the local force ratio says we're actually winning, which was
  previously handing the player a free break regardless of how the fight was actually going.
  PPT exhaustion is untouched by this - it's a hard fuel-out condition, not a tactical call the
  local fight's state should override.

## M10 - Strike-targeting bugs found via live playtest + the debug overlay

M9 had never been run outside the simulator; a real playtest surfaced four separate targeting
bugs the simulator never would have caught, found and confirmed fixed using the new debug
overlay (see "Debug tooling" above) to watch the actual target line against what the doctrine
intended.

- **Rotation never re-targeted on swap**: `runRotatingMainWave`'s SWAP branch alternated
  active/standby groups but never called `pickStrikeTarget` again - `rotationTarget` only
  changed on death/lost-awareness, never just because a new group launched. Once a fleet grew to
  2+ main carriers and rotation started alternating, the target froze for the rest of the battle
  and the M9 vulnerability bonuses (flux-locked/crippled/retreating) never got another wave to
  act on. Fixed: re-pick on every swap, same as the single-group cycle already does on every
  relaunch.
- **Player flagship bonus dominated targeting**: playtest-reported as "always the player."
  Diagnosed per `docs/BALANCE.md`'s "isolate the term, overshoot, dial back" methodology -
  `PLAYER_FLAGSHIP_TARGET_BONUS` zeroed (was 120) to confirm whether it was the deciding factor
  or whether `pickStrikeTarget`'s shared scoring (flux level, battleline-engagement range,
  hull size - all of which a human-piloted flagship tends to score high on anyway) favored the
  player regardless. Confirmed: zeroing it fixed the symptom. Restored at **half the original
  value (60, was 120)** once the rest of M10's targeting bugs (rotation re-targeting,
  reachability, assignment consistency) were fixed and confirmed by playtest - gives the fleet
  some player pressure again while leaving real headroom for the vulnerability-based scoring
  (flux-locked/crippled/retreating) to actually win out over the player when something else is
  genuinely more exploitable, rather than the player winning by default the way 120 did. Not yet
  independently playtested at 60 - if "always the player" comes back, dial down further rather
  than re-zeroing blind.
- **Wings ignored the carrier's own target** (`ship.setShipTarget()` only aims a carrier's own
  guns, not its wings): confirmed via a leftover debug trace in vanilla's own
  `ShipwideAIFlags.setFlag` singling out `AIFlags.CARRIER_FIGHTER_TARGET`, and via UAF's
  `uaf_linkedHangar` hullmod (refreshes that exact flag from `parent.getShipTarget()` every
  frame) and Diable Avionics' `DALastLineOpeningEscortPlugin` (verifies+reapplies its own
  assignment against the ship's *actual* current one). Setting the flag directly (plus clearing
  fighters' own `IN_ATTACK_RUN`/`POST_ATTACK_RUN`) was tried first and still wasn't reliable - a
  wing wouldn't switch off its first live target. The fix that actually held: every *other* role
  in this class already points its ships via a shared `CombatTaskManagerAPI` assignment
  (screen/battleline/picket/withdrawal escort) - strike targeting was the one place that never
  did, despite `CombatAssignmentType.STRIKE` existing in the vanilla enum for exactly this.
  `giveStrikeAssignment` now gives every currently-launched carrier a shared STRIKE assignment
  against the chosen enemy (via `findDeployedMember` to resolve the `DeployedFleetMemberAPI` both
  sides need), recreating it the moment the target changes and tearing it down once nothing's
  striking. Wired into both `runStrikeCycle` (`strikeAssignment` field) and
  `runRotatingMainWave` (`rotationAssignment` field), with cleanup at every reset point
  (`resetSingleGroupStrikeState`, the rotation↔single-group handoff both directions,
  `deactivate()`).
- **Carriers kept chasing an unreachable target**: nothing checked whether a locked-on
  `strikeTarget`/`rotationTarget` had simply flown out of the wings' actual reach - easy for a
  retreating target to do, which `RETREATING_TARGET_BONUS` deliberately favors. With few enemies
  left, re-picking just handed back the same unreachable ship since nothing else was competing,
  so the carriers kept re-issuing a STRIKE assignment against something they could never catch
  instead of recalling to wait. Fixed in two parts (needed together): `isWithinStrikeRange`
  added as a re-pick trigger alongside the existing dead/unaware checks, **and** `pickStrikeTarget`
  itself now excludes out-of-range candidates from scoring (it takes the striker list as a
  parameter now) - without the second part, re-picking would just
  return the same unreachable ship whenever it was the only one scored.
- **A single straggler could hijack the whole group's target** (found via a second round of
  playtest after the above): `isWithinStrikeRange`'s first implementation checked distance
  against *each individual* striker's own location, returning true if any single one was close
  enough. Since the group shares one STRIKE assignment, one out-of-position carrier being
  coincidentally close to an otherwise-unreachable enemy was enough to validate it as a
  candidate in `pickStrikeTarget` - locking the whole group onto a target only that one straggler
  could actually hit, which looked like "one out-of-range ship picking a target stopped the rest
  of the group from agreeing."
  **First fix attempt was itself broken**: checked distance from `formationAnchor` instead of
  per-ship - sound in principle (the group's own collective reference point, already used
  elsewhere in this class for "treat the carrier group as one entity" reasoning), but
  `getFormationAnchor` deliberately substitutes a defended friendly station's location for the
  carrier average, which is the right anchor for *zone*/doctrinal-positioning logic but can be
  nowhere near where the carriers - and therefore their wings - actually launch from. Broke
  targeting universally in COVER mode regardless of formation cohesion (playtest-reported:
  targeting stopped working entirely, even with a normal cohesive fleet and no straggler).
  **Actual fix**: `isWithinStrikeRange` now computes `strikers`' own live centroid internally
  rather than taking any externally-supplied anchor - self-contained, correct regardless of
  mode, and still solves the straggler problem since one outlier's position is diluted into an
  average rather than elevated to a sole deciding vote (or, for a single-ship group, correctly
  *is* the deciding vote, since there's no one else to disagree with). This also simplified the
  signatures back down - `formationAnchor` threading through `runRotatingMainWave`/
  `pickStrikeTarget`/`isWithinStrikeRange` was added then removed again in the same fix.
- **Targeting consistency**: the single-group/rotation cycles only ever run once per ~1s AI
  `tick`, so the STRIKE assignment above was only (re)applied that often - too coarse, per the
  UAF/Diable precedent above (every-frame flag refresh; half-second verify-and-reapply
  respectively). Split into a slow "decide" path (unchanged ~1s cadence - target picking,
  launch/recall thresholds) and a new fast "enforce" path: `runStrikeCycle`/`runRotatingMainWave`
  cache the currently-active strikers/target/assignment into `activeStrikeStrikers`/
  `activeStrikeTarget`/`activeStrikeAssignment` every tick, and `reapplyActiveStrikeOrders` -
  called ungated, every single engine frame, before the `tick.intervalElapsed()` check - re-
  applies `ship.setShipTarget()` and checks each striker's *actual* current assignment via
  `taskManager.getAssignmentFor(ship)` rather than trusting the cached reference never gets
  silently replaced, only re-giving it on an actual mismatch (same check Diable's own plugin
  does, logged there as "was replaced by X; reapplying").

## Removed: carrier evasion (M8 + M12)

M8 originally included carrier evasion: a group-level standoff boost (`CARRIER_EVASION_STANDOFF_MULT`,
1.5x) when a carrier was judged under direct threat, gated by `updateCarrierEvasion` and holding
for `CARRIER_EVASION_HOLD_SECONDS` (10s) past the last trigger. M12 (requested directly) extended
that same trigger with a second signal - fast, actually-closing enemy surface ships
(`findFastClosingEnemiesNear`), not just enemy fighter-wing counts - on the reasoning that a
frigate/destroyer rush got no reaction at all otherwise. A `CarrierDoctrineDebugOverlay` ring
(color-coded by which of the two triggers was live) was added specifically to make the mechanism's
behavior visible for tuning.

Both halves went through multiple playtest/fix rounds:
- The fighter-wing trigger was found permanently engaged (reusing `countEnemyFighterWingsNear`'s
  wing-commit-range radius, which is correct for CAP escort's own purpose but far too generous
  for "is a wing actually near the carrier right now") - fixed with a dedicated proximity-only
  check.
- The fast-mover trigger was found to initially over-trigger (catching the enemy's ordinary
  advance toward the battleline, since the carrier sits on the same axis behind it), then after a
  breach-distance fix, under-trigger instead (a flat-unit margin that collapsed to near-zero
  exactly when the battleline pulled back during a real push) - fixed with a proportional margin,
  a looser closing-angle check, and a request to weight the speed bar by hull size (bigger hulls
  need less raw speed to count as a "rush").

**Scrapped entirely after that tuning pass**: playtest verdict was that neither trigger added
meaningful benefit and the standoff boost actively hurt formation cohesion (pulling carriers,
and therefore the screen ring around them, out of position) for no real payoff. Rather than
continuing to retune, both the original M8 evasion mechanism and the M12 extension were removed
- no group-level standoff boost exists anymore; `carrierStandoff` is always just
`getCarrierStandoffDistance(enemyRange)`. The debug overlay rings/lines for this were removed
too. Revisit only if a future playtest surfaces a concrete cohesion/survivability problem this
was meant to solve - the long diagnostic trail above (both bugs, their fixes, and the final
"doesn't help" verdict) is worth reading first so a reattempt doesn't repeat the same dead ends.

## M13 - Carrier aggression + screen/battleline timidity (playtest-reported)

Two reports from the same playtest session: carriers charging in to melee range and abandoning
standoff, while the screen/battleline looked permanently timid - hanging back near the carriers
instead of advancing. Both traced to real bugs, not tuning dials.

- **Carriers overriding their own standoff hold**: M10's `giveStrikeAssignment` gave the shared
  `STRIKE` `CombatTaskManagerAPI` assignment to the carriers in `strikers` themselves, since
  that's the mechanism confirmed (via M10 playtest) to actually steer their wings. But `STRIKE`
  is a combat-ship tactical assignment - handing it to the carrier *hull* also commands the hull
  itself to close distance on the target, fighting `updateFormation`'s `RALLY_CARRIER` standoff
  hold on the same ship. The two assignments aren't reapplied at the same cadence:
  `reapplyActiveStrikeOrders` reasserts `STRIKE` every single engine frame (by design, see M10's
  "Targeting consistency"), while `RALLY_CARRIER` only gets reasserted once per ~1s `tick` in
  `updateFormation`. `STRIKE` wins almost every frame, so a carrier with an active strike spent
  nearly all its time under a close-the-distance order instead of holding standoff - exactly the
  "carriers abandon standoff and close to melee" symptom.
  `CombatTaskManagerAPI.getAssignmentFor`'s own javadoc notes a wing's assignment can be queried
  via *any* fighter in it - wings carry their own assignment concept, independent of their
  parent carrier's. Fix: `giveStrikeAssignment`/`reapplyActiveStrikeOrders` now resolve each
  carrier's currently-launched wing leaders (`getLaunchedWingLeaders` - a wing still in its bay
  has no leader ship deployed yet, so it's excluded for free) and give the shared `STRIKE`
  assignment to *those*, never to the carrier's own `DeployedFleetMemberAPI`. The carrier hull's
  assignment slot is now solely `RALLY_CARRIER`'s to hold; `ship.setShipTarget()` on the carrier
  (gun-aim only, per M10) is unaffected. Wing targeting itself is unchanged - still steered via a
  shared `CombatTaskManagerAPI` assignment, just handed to the right deployed entity.
- **Local force ratio undercounting our own strength**: `computeLocalForceRatio` (M9) summed
  only battleline+screen for "our" score, excluding carriers entirely. Every doctrine-eligible
  fleet has a large share of its own FP tied up in carriers by definition - the hard size gate
  requires them to be the fleet's biggest ships - so this systematically understated our local
  strength and pushed the ratio toward `FALLING BACK` far more readily than the fleet's actual
  strength warranted. `resolveBattlelineAdvanceFraction` then held the line near
  `BATTLELINE_ADVANCE_FRACTION_FALLBACK` (0.35, close to the carriers) far more often than it
  should have - the "screen/battleline look permanently timid" symptom. Fix: carriers now count
  toward "our" score at `CARRIER_FORCE_SCORE_WEIGHT` (0.5) rather than 0 or full weight - a
  standoff carrier's real front-line combat contribution (mostly PD) is genuine but well below a
  dedicated battleline/screen ship's, so this corrects the systematic undercount without
  swinging the ratio the other way into treating carriers as full combatants. `advance()` also
  now excludes withdrawal-related ships from `carriers` before this calc, matching the
  battleline/screen treatment already in place (bug-fix #4) - a carrier mid-Transverse-Jump
  retreat shouldn't count toward our local strength either.

Neither fix has an independent live-playtest confirmation yet (build-clean only, per this
session) - re-check both symptoms in a real fight before considering M13 closed.

## M14 - CAP ladder, CAP escort, mixed-fleet force ratio

Three fixes. Two are on the CAP side, both cases where a mechanism was reasoning about a fleet
composition the mod's own data never produces, or was capped far below what it was written to
do; the third stops a mixed fleet undercounting its own strength. Found by tracing `assignCarrierDuties`/`updateCapLadder` against
`data/hulls/wing_data.csv` and the `data/variants/fortysecond/` variants rather than by
playtest. A third change (bucketing untagged hulls by size) was implemented alongside these and
then reverted - see "Rejected" below before considering anything in that direction.

**Context that drove all of this - the wing data:** all seven FortySecond wings are `BOMBER` or
`FIGHTER`, every one at range 4000. There is no `INTERCEPTOR`, `SUPPORT` or `ASSAULT` wing
anywhere in the mod. Consequences worth keeping in mind before touching this area again:

- In `assignCarrierDuties`, `interceptors` is **permanently 0**, so the documented
  bomber-vs-interceptor vote collapses to "has a bomber -> STRIKE". Its javadoc rationale
  ("a CAP-heavy loadout, e.g. 1 FIGHTER + 2 INTERCEPTOR, zero bombers") describes a variant that
  cannot exist. Traced against the real variants, `FortySecond_shaobi_Elite` (destroyer,
  fighter-only, so a 0-0 tie resolved by hull size) is the **only** carrier in the mod that ever
  flies CAP by default. Left as-is - it's correct for the data that exists and would become live
  again the moment an interceptor wing is added - but it is effectively dead code today.
- Because every wing is range 4000, `getOwnFighterEngagementRange` always returns 4000 and M6's
  battleline cap is always 2000, and M7's `PICKET_FLANK_RANGE_MULT` "ratio, never a flat
  constant" refactor evaluates to a flat 3000. Both are latent rather than wrong.
- `getOwnFighterEngagementRange` and `isWithinStrikeRange` take the `min` over `getAllWings()`
  with **no role filter**. Harmless while every wing is 4000; the day a short-range or support
  wing is added it will silently clamp both the battleline cap and strike reachability. Not
  fixed here - noted so it isn't re-diagnosed from scratch later.
- No Draconis or FortySecond hull declares a `hints` array at all, so
  `pickStrikeTarget`'s `getHints().contains(ShipTypeHints.CARRIER)` bonus (the dominant +1000
  scoring term) never fires on a Draconis/FortySecond carrier - only on vanilla/other-mod ones.

### The CAP ladder was capped at two carriers, and compared wings against carriers

Two independent defects in one comparison:

- **Unit mismatch**: `enemyBomberWings > capCount` compared `countEnemyBomberWingsNear` (a count
  of enemy *wings*) against a count of our CAP-duty *carriers*. One CAP carrier flying three
  fighter wings scored as "1" against three incoming bomber wings, so the ladder over-promoted
  and converted strikers it didn't need to. Both sides now count wings, via the new
  `countCapWings` (INTERCEPTOR + FIGHTER, the same roles `updateCarrierCapability` credits toward
  CAP; `isDestroyed()` wings excluded, matching `countLiveWings`' treatment of a wing merely away
  on a sortie). `lastCapCount` became `lastCapWingCount` to follow the changed meaning - it now
  also catches a CAP carrier *losing wings* as a coverage drop, not just losing the carrier.
- **Hard ceiling of one promotion**: `capPromotion` was a single `ShipAPI` and the promote branch
  required it to be `null`, so the ladder promoted at most one carrier for the entire battle -
  total CAP coverage capped at two carriers (one by default duty, one promoted) whether the enemy
  fielded two bomber wings or twelve. Combined with the wing-data finding above (exactly one
  variant takes CAP by default), that was the practical ceiling on all CAP in the mod. Now a
  `Set<ShipAPI> capPromotions`, still promoting one carrier per `CAP_LADDER_HOLD_SECONDS` window
  so the ladder climbs gradually instead of converting every striker at once.

Release is likewise one carrier per hold window, largest first - the reverse of the promotion
preference, so the heaviest striker is handed back to strike duty first - rather than dropping
every promotion the moment coverage goes one wing into surplus.

### CAP escort stacked the entire CAP force on one carrier

`updateCapEscort` picked a single `mostThreatened` carrier and pointed *every* CAP carrier's
wings at it, so with three carriers each under fighter attack two got no CAP at all while the
third was covered several times over. It also began its search at `mostThreatenedCount = -1`,
which meant that with no air threat anywhere (every carrier at 0) the winner was simply whichever
carrier came first in deployment order, and the whole CAP force escorted it for no reason.

Now assigns one CAP carrier at a time by lowest prospective-coverage-to-threat ratio, counting
each assignment as it's made, so the most threatened carrier is covered first and further CAP
spills onto the next-most-threatened. Uses `(cover + 1) / (threat + 1)` rather than
`pickCarrierForScreenEscort`'s `cover / (threat + 1)`: with no coverage assigned yet that
helper's ratio is 0 for every carrier regardless of threat and can't discriminate on the first
pick. That's fine where it lives - screen escorts trickle in one per tick and hold their
assignment persistently - but wrong here, where every CAP carrier is re-picked from scratch each
tick and the first pick is the one that matters most. Kept as a separate inline calculation
rather than changing the screen-escort helper, which is correct for its own use.

### Mixed fleets no longer undercount their own strength

`computeLocalForceRatio` summed only the battleline/screen/carrier buckets for "our" score. The
FP-majority gate admits a fleet up to `FORTYSECOND_MAJORITY_FRACTION` non-FortySecond and role
tags exist only on the FortySecond skins, so a mixed fleet could have nearly half its fleet
points invisible to its own force-ratio math - the same class of systematic self-undercount M13
fixed for carriers, pushing the ratio toward `FALLING BACK` and holding the line near
`BATTLELINE_ADVANCE_FRACTION_FALLBACK` regardless of the fleet's real strength.

`advance()` now also collects an `unassigned` list - anything carrying no role tag, plus a
tagged ship that failed its role's size band - and passes it to `computeLocalForceRatio`. It is
read at exactly four places: declared, collected in the bucket loop's final `else`,
`excludeWithdrawalRelated`'d alongside the other buckets (bug-fix #4: a ship mid-Transverse-Jump
retreat must not count at full strength), and summed into `ourScore`. Nothing else reads it.

**This is scoring only.** These ships get no role, no `CombatTaskManagerAPI` assignment and no
order, exactly as before - they stay on default search-and-destroy. Counting a hull and
commanding it are independent, which is why this survived while the bucketing proposal below
did not.

Counted at full weight, not `CARRIER_FORCE_SCORE_WEIGHT`: carriers are discounted because they
deliberately hold standoff and contribute little front-line fire, which doesn't apply to a
search-and-destroy ship closing on the enemy. Being uncoordinated changes how well such a ship
fights, not whether it's there. If a mixed fleet turns out to push too readily on the back of
this, that's the point to give it a weight of its own. Stations/modules are excluded by the
caller, matching every other gate/bucket site - a defended friendly station is a fixed objective
and its FP would dwarf the entire mobile fleet's.

### Rejected: bucketing untagged hulls by size

**Proposed, implemented, and reverted before playtest on the faction author's call. Do not
retry without asking first.** Recorded here with its reasoning so the same case isn't rebuilt
from scratch by someone reading only the code.

The observation: the FP-majority gate (post-M6 amendment) admits a fleet up to
`FORTYSECOND_MAJORITY_FRACTION` non-FortySecond, and role tags only exist on the FortySecond
skins - so a plain Draconis Alliance / Alliance Intelligence Office ship in such a fleet matches
no role bucket, gets no `CombatTaskManagerAPI` assignment, and (since `activateIfNeeded` has
already called `setNoOrders(true)`) no admiral orders either, falling through to uncoordinated
search-and-destroy. Such ships are also absent from `computeLocalForceRatio`, which sums only
the battleline/screen/carrier buckets.

The attempted fix added `hasAnyRoleTag`/`bucketUntaggedBySize`, bucketing untagged hulls by
size using the tagged roles' own bands, with any bay-carrying hull held to screen so a carrier
couldn't be ordered onto the forward line.

**Why it was rejected: untagged is a deliberate design line, not an oversight.** A hull without
a role tag is one the FortySecond Battlegroup doesn't field, and the doctrine should not reach
for it. The specific hulls that motivated the bay-check carve-out don't survive contact with the
faction's actual fleet composition either - `XLII_kuma` is a very rare colony ship and
`XLII_alwaid_proto` is bounty-only; neither appears in a FortySecond comp at all. Treat
`findFortySecondGateFailure`'s javadoc ("such a ship defaults to search-and-destroy... it still
fights, just outside doctrine's coordination") as the intended behavior it says it is.

The force-ratio half of the same observation **was** kept, as the separable thing it is - see
"Mixed fleets no longer undercount their own strength" below. Counting a hull and commanding it
are independent; the rejection above is about commanding it.

### Not fixed (deliberately)

Raised in the same review pass, left alone as tuning rather than bug-class work - revisit with
`docs/BALANCE.md`'s overshoot-and-isolate method and a playtest. The first three were taken up
in M15 below; what remains open is:

- ~~`PPT_EXHAUSTED_CR_FRACTION` retreats a still-capable ship at 65% of max CR *and* pulls its
  nearest screen ship off the line as escort - two ships lost to one endurance trigger.~~
  **Both halves resolved.** The escort half in M17 (skipped while losing locally); the CR half in
  M18, where it turned out to be a bug rather than a tuning problem - the check had no PPT test
  and used the wrong baseline, retreating ships on deployment. The 0.65 value was never the
  issue and is unchanged.

### Verification status

All three fixes are build-clean with no new IDE warnings, and **playtested with no issues
found**. The specific regression risk going in was `updateCapLadder` - it can now promote several
carriers where it previously promoted one, so the fear was a carrier-heavy enemy driving the
ladder into converting the whole strike group to CAP and leaving nothing striking. That did not
happen. `CAP_LADDER_HOLD_SECONDS` remains the dial if it is ever seen climbing too eagerly.

Worth knowing what that playtest does and doesn't establish, so nobody later reads it as more
than it is: it's a clean *absence-of-regression* result. Both CAP fixes only exercise against an
enemy actually fielding bomber wings near the carrier group, and the force-ratio fix only
exercises in a fleet that's genuinely mixed FortySecond/Draconis - neither condition was
confirmed present during the session. Turning on `draconisCarrierDoctrineDebugMessages` and
watching for `CAP PROMOTION` lines (which now report both wing counts, e.g. `enemy bomber
wings=4 vs CAP wings=2`) is the cheap way to get positive confirmation that the ladder fires at
all, if a future session wants more than absence of breakage.

## M15 - Strike cadence and target-scoring scale

The two tuning items M14 deliberately deferred, taken up as a balance pass under
`docs/BALANCE.md`. Both are **feel** changes, unlike M14's bug-class fixes - neither is a
correctness fix and both need playtest validation rather than a clean build.

### Strike cadence: the deck gate reads bomber decks only

`runStrikeCycle` measured `minFrr` over every STRIKE-duty carrier - `sweepCarriers` **plus**
`mainCarriers`. The strike a cycle exists to deliver is the bomber wave; a fighter-only sweep
carrier's job is to soak PD/CAP ahead of it, and it rides along whenever a strike is out at all.
Including sweep decks in that gate meant one spent fighter deck could delay the launch and, via
the recall check, outright abort a bomber strike whose own decks were full.

The decisive argument for the fix was that `runRotatingMainWave` **already** gates on its bomber
carriers alone (`minFrr(active)`, drawn from `mainCarriers`) - the single-group path was the
inconsistent one, so `gateCarriers` makes the two agree rather than inventing a new rule.

The reverse coupling is kept deliberately: with no bomber carrier ready there is nothing for a
sweep to clear the way for, so a sweep still waits on the bombers it escorts, and a sweep-only
group still gates on its own decks (`gateCarriers` falls back to `sweepCarriers`).
`strikeCarriers` still feeds `pickStrikeTarget`/`isWithinStrikeRange` - reachability should
account for everyone who will actually fly.

Framework note: this is a *cadence* change ("the MOST flexible flow knob; most feel-problems are
cadence problems") and the least-ripple one available. Massed-strike concentration *within* a
wave - the defining strength synchronized launch exists to produce - is untouched; only the
cross-wave coupling, which has no doctrinal justification, is removed. Expected effect is a
higher sortie rate in any group mixing a fighter-only carrier with a bomber carrier, e.g.
`FortySecond_alrakis_Strike` (3 x FIGHTER) alongside `FortySecond_alwaid_Strike` (2 x FIGHTER +
3 x BOMBER).

### Target scoring: the vulnerability terms were unreachable

`pickStrikeTarget`'s vulnerability terms could never affect the outcome while any intact enemy
carrier was reachable. A healthy carrier scores 1000; every non-carrier term stacked to its
theoretical maximum came to **885** (75 engaged + 50 capital hull size + 100 flux level + 220
overload + 180 cripple + 150 retreating + 60 player + 50 primary group). So all of M9's
flux-window, finish-cripples and retreating-target work only ever decided anything in
carrier-less fights - a mechanism reasoning about a situation it was structurally locked out of,
the same shape of problem as M14's dead bomber-vs-interceptor vote.

Raised `OVERLOADED_TARGET_BONUS` 220 -> 700, `VENTING_TARGET_BONUS` 150 -> 450,
`CRIPPLE_TARGET_BONUS` 180 -> 400, `RETREATING_TARGET_BONUS` 150 -> 400.

**Raised rather than lowering the carrier term, on purpose.** `docs/BALANCE.md`: carrier-first
targeting is this doctrine's defining strength, "an element cannot be too good at its role", and
the fix for a dominant term is to make its neighbours genuinely strong ("if everything is
overpowered, nothing is") - never to nerf the strength, which it lists as an anti-pattern.
Lowering 1000 was considered and rejected for exactly that reason; it would also have stopped
enemy carriers being reliably hunted, which is the doctrine's whole identity. `RETREATING` went
up with its siblings because a kill that sticks is the same class of opportunity as a flux
window and would have been inert beside them otherwise.

Expected effect: an intact carrier still outscores a *single* vulnerability signal (overloaded
cruiser = 700 + 100 flux + 40 hull = 840, vs 1000) but loses to a target that is both flux-locked
and crippled (1240), and to a carrier already down to ~84% of its wings (`1000 x potential <
840`). Relative priority among non-carrier targets also shifts noticeably toward flux windows.
**If this still doesn't read in play, the overshoot test is `OVERLOADED_TARGET_BONUS` ~1100** -
enough for overload alone to beat a full-strength carrier - to confirm the causal chain, then
dial back to the smallest value that works rather than leaving it there.

Launch-threshold behaviour is unaffected: `isVulnerableTarget` is a boolean
(`isOverloadedOrVenting()`) and doesn't read these values. This changes target *selection* only.

### Removed: PRIMARY_GROUP_TARGET_BONUS

At +50 against a ~1000-point carrier term this was far below the threshold at which a change is
perceptible at all (`docs/BALANCE.md`: "you cannot reliably perceive <~10% tweaks"), so it was
paying for a term that did nothing. Its *sign* was also arguable in both directions: steering
bomber waves into the enemy's densest point defense masses damage where the battle is being
decided, and gets wings killed. Rather than pick a side of that and scale it up, the term was
removed. `isEngagedByBattleline` (75) still represents concentration of fire with a sharper,
position-based signal.

`primaryEnemyGroupShips` and `pickPrimaryEnemyGroup` are **kept on purpose** and are not
leftover dead code: `CarrierDoctrineDebugOverlay` reads the field for its enemy-main-body
highlight, and `segmentEnemyFleet` runs for `computeLocalForceRatio` regardless, so selecting
the primary group out of groups already computed is nearly free.

### Verification status

Both changes are build-clean with no new IDE warnings. The target-scoring half is
**playtest-confirmed as part of M15+M16 together** - see "M16 > Verification status", which is
the correct unit to read, since M16's target-value scaling is what makes this raise safe and the
pair was tested together with a measured winrate improvement against ordinary mixed fleets. The
cadence half had no issues reported alongside it but was not isolated, so it is confirmed only in
the weaker "nothing broke" sense.

What was watched for at the time, kept for reference:

- **Cadence**: does a mixed sweep/bomber group visibly sortie more often? `STRIKE SWEEP
  LAUNCHED` / `STRIKE RECALLED` lines under `draconisCarrierDoctrineDebugMessages` are the
  cheapest signal - recalls should no longer fire while the bomber carrier's own deck is full.
- **Targeting**: do strikes ever pick something other than an intact enemy carrier? Against an
  enemy with one healthy carrier the answer should still usually be no - the change only moves
  the line at which something else wins. The debug overlay's target line is the direct read.
  Per `docs/BALANCE.md`, don't react to the first fight; give it a few, and remember emotional
  reactions are valid data while proposed fixes usually aren't.

## M16 - Target-value scaling (counter to capital spam)

Prompted by analysing one specific player composition: **capital spam** - 3-5 capitals screened
by a couple of very evasive frigates. Worth reading the analysis even if the fix is short,
because the composition stresses three separate parts of the doctrine and only the first is
addressed here.

### The exploit: the frigates are a bomber sponge

`pickStrikeTarget`'s four vulnerability bonuses (overload/venting/cripple/retreating) were
**flat** - the same signal on a frigate scored exactly as much as on a capital. The only size
term in that method is `hullSize.ordinal() * 10`, a +20-vs-+50 nudge on a ~1000-point scale, so
target selection was effectively blind to what a kill was worth.

Capital spam exploits that precisely, because three things line up:

1. **No enemy carrier** means the 1000-point carrier term - the anchor every other term was
   implicitly scaled against - never fires at all.
2. **Capitals almost never read as crippled.** `CRIPPLE_TARGET_HULL_FRACTION` is 0.4 of hull, and
   a capital's hull pool means getting there takes enormous work.
3. **The frigates are the only things that ever read as crippled or retreating**, so they collect
   the two largest remaining bonuses.

Result: a crippled, retreating frigate scored **870** against a crippled capital's **565**, and
soaked the entire bomber wave. Note the mechanism is *not* that bombers can't catch frigates -
our bombers run 180-350 speed (`nodus` 350, `shangshu` 225) against frigates at 95-160, so they
catch them fine. It's that heavy anti-capital ordnance mostly **misses** an agile target, so the
wave is spent for almost no damage and then has to rearm. Two cheap frigates could hold the air
group indefinitely while the capitals ground down the line.

M15's ~3x raise of those same four bonuses widened this gap considerably (pre-M15 it was 390 vs
345 - still inverted, but close enough that flux and hull size could break the tie). The M15
direction was right; this is the change that makes it safe.

### The fix

`getTargetValueMultiplier` scales those four bonuses by hull size as a fraction of capital:
frigate-or-smaller **0.4**, destroyer **0.6**, cruiser **0.8**, capital **1.0**. Expressed as a
ratio off `HullSize`'s own ordinals rather than four hand-picked constants, matching this class's
"always a ratio of something the battle already measures" principle. Clamped at the frigate value
on the low end so a DEFAULT-sized hull (a module, or anything unexpected) is deprioritized rather
than having its bonuses zeroed outright - the same defensive-clamp idiom as
`getCarrierStrikePotential`'s 0.15 floor.

**Fleet points were considered as the value metric and rejected.** A 60-FP capital would be 12x a
5-FP frigate, which would swamp every other term in the method and would also make the scale
depend on other mods' FP conventions. `computeShipForceScore` does use FP, but there it feeds a
self-normalizing *ratio*, not an absolute multiplier - different numerical behaviour entirely.

Applied to **only** those four bonuses:

- **Carrier term excluded** - carrier priority is strategic, not a function of hull value (a
  destroyer-hulled carrier is still a flight deck), and scaling it would partly undo bug-fix #6's
  decoy fix.
- **`PLAYER_FLAGSHIP_TARGET_BONUS` excluded** - that pressure is about who is flying the ship, not
  what size it is.
- **Flux level (<=100), battleline engagement (75), hull size (<=50) left alone** - too small to be
  part of the inversion.

`TARGET_VALUE_SCALING` defaults to 1 and **can be zeroed to reproduce M15 behaviour exactly**, so
this term can be isolated the way M10 isolated `PLAYER_FLAGSHIP_TARGET_BONUS`.

### Verified numerically

Capital scores are completely unchanged (multiplier 1.0) - this is purely a de-prioritisation of
small targets, not a nerf to the intended ones:

| Candidate | M15 | M16 |
|---|---|---|
| ovl+crippled capital | 1325 | **1325** |
| ovl+crippled cruiser | 1315 | 1095 |
| overloaded capital | 925 | **925** |
| crippled capital | 565 | **565** |
| ovl+crippled frigate | 1220 | 560 |
| crippled+retreating frigate | 870 | 390 |
| healthy capital | 165 | **165** |
| intact enemy carrier | 1040 | **1040** |

Capital-spam target order is now ovl+crippled capital > ovl+crippled cruiser > overloaded capital
> crippled capital > frigates - bombers go for the heavies and the frigates are last.

### Still open against capital spam (not addressed here)

The other two halves of the capital-spam analysis were left alone deliberately - raised here so
they aren't re-derived from scratch:

- **The force ratio reads capital spam as "we're losing" and turtles.** `computeForceScore` is
  fleet-point weighted, so 3-5 capitals dominate it outright: the ratio drops under
  `LOCAL_RATIO_FALLBACK_THRESHOLD` immediately (~0.33 in a representative 4-capital fight),
  `resolveBattlelineAdvanceFraction` pins the line at `BATTLELINE_ADVANCE_FRACTION_FALLBACK`
  (0.35, hugging the carriers), and `WITHDRAWAL_LOSING_HULL_MULT` (1.25) raises the
  cripple-retreat bar to ~56% hull for the whole fight - each retreat also pulling a screen
  escort off the line via `pickWithdrawalEscort`, so two ships leave per trigger.
  **This was originally written up here as a self-reinforcing spiral. That was wrong - see
  "Investigated and rejected: the withdrawal spiral" below before acting on it.** What remained
  was a plain tuning question (is 56%-plus-an-escort the behaviour you want against a much
  stronger enemy?), and **the withdrawal half of it was answered in M17** - threshold multiplier
  to 1.0, escort skipped while losing. The *line-position* half is still untouched and is
  deliberately left alone: a line falling back to hug the carriers is protecting them, and a
  formation giving ground against slow capitals is kiting, which is what carrier doctrine wants.
  M13 fixed timidity by correcting an undercount, not by overriding the fallback. Holding the
  line forward while a strike is airborne would be a deliberate aggression choice, not a bug fix.
  **Explicitly warned off:** anything keyed on enemy *speed* ("carriers kite battleships"). That is
  the exact shape of the M8/M12 carrier-evasion work that was built, tuned over several rounds and
  scrapped for hurting formation cohesion - read "Removed: carrier evasion" first.
- **The grind.** Capital fights run long, so `PPT_EXHAUSTED_CR_FRACTION` fires across the fleet
  late and costs two ships per trigger (the withdrawing ship plus its escort). Already on the
  not-fixed list from M14's review; capital spam is the composition where it bites hardest.

A **minimum target value for the bomber wave** (never commit the main wave to a frigate at all;
leave small craft to the sweep carriers and CAP) was also discussed and deferred as partly
redundant if this scaling works. **The scaling worked** - see "Verification status" below - so
this is now considered unnecessary rather than merely deferred. Don't build it without fresh
evidence that bombers are still being drawn onto screening frigates; it would also be a harder
limitation to walk back than a multiplier, since it removes targets from scoring outright.

### Investigated and rejected: the withdrawal spiral

**A fix for this was designed, implemented, simulated, found to be a no-op, and reverted before
commit.** Recorded so the same chain of reasoning isn't followed again.

The hypothesis: `computeLocalForceRatio` is measured *after* `excludeWithdrawalRelated` strips
withdrawing ships and their escorts (correctly, per bug-fix #4 - a ship mid-Transverse-Jump isn't
fighting). Every withdrawal therefore removes two ships from our own score, lowering the ratio,
which keeps `resolveCrippleThreshold` pinned at `WITHDRAWAL_LOSING_HULL_MULT`, which pulls the
next ship out earlier - a mechanism whose trigger is degraded by its own firing. The proposed fix
was a second *structural* ratio over the pre-exclusion buckets, fed to `handleWithdrawals` while
`updateFormation` kept the live one.

**It changes no decision, for two independent reasons:**

1. `resolveCrippleThreshold` is a clamped three-level step function (`>= PUSH` -> 0.27,
   `<= FALLBACK` -> 0.5625, else 0.45). Below 0.85 there is no gradient to escalate along - the
   threshold is *already* at its maximum, so lowering the ratio further does nothing. Against
   capital spam the ratio starts at ~0.33, so the fight begins already pinned.
2. The ratio's decline is dominated by **hull damage**, not by withdrawal exclusion -
   `computeShipForceScore` multiplies by `getHullLevel()`, so our score falls as ships take
   damage whether or not anyone withdraws. The exclusion is a second-order term.

For the structural ratio to matter it would have to land *above* 0.85 while the live ratio lands
below - i.e. the exclusions alone would have to account for crossing the step. By the time any
ship is hurt enough to withdraw, damage has dragged both ratios well under. Simulated across a
capital-spam matchup, a near-even matchup, and a focused-fire case engineered specifically to
favour the hypothesis (one ship damaged early while the ratio was still ~0.90): in all three the
same ships withdrew on the same rounds, with and without the fix.

If a withdrawal cascade is ever actually observed, the thing to examine is the **step function's
shape** - a continuous response below `LOCAL_RATIO_FALLBACK_THRESHOLD` would create the gradient
this hypothesis assumed already existed - not the choice of which ratio feeds it.

### Verification status

Build-clean with no new IDE warnings, scoring outcomes verified numerically (table above), and
**playtest-confirmed - with a measured winrate improvement against ordinary mixed fleets**, not
just against the capital-spam composition it was designed for. Reported as "a better, more
realistic setup in general."

That generalisation is the important part of the result and is worth understanding rather than
filing as luck: the flat-bonus flaw was never specific to capital spam. In *any* fight, a
crippled or retreating frigate or destroyer outscored a far more valuable target carrying the
same signal, so bomber waves were being drawn onto cheap screening ships everywhere. Capital spam
was simply the composition that made it legible, because removing enemy carriers from the picture
also removed the 1000-point term that had been masking the inversion. Fixing the scale fixed the
general case too.

This also resolves the one regression risk flagged going in - that frigate/destroyer targets are
now de-prioritised in *every* fight, not only against this composition. It came back better than
neutral, so the 0.4 floor is evidently not starving legitimate small-ship targets.

Note this validates **M15 and M16 together**, which is the correct unit: M16 is what makes M15's
~3x raise safe, and they were tested as a pair. `TARGET_VALUE_SCALING = 0` still reproduces M15
alone if the term ever needs isolating again.

## M17 - What losing costs

Two withdrawal changes, prompted by the capital-spam analysis in M16. **Neither is a defect
fix** - the self-reinforcing "withdrawal spiral" that originally motivated looking here was
investigated and found not to exist (see "M16 > Investigated and rejected: the withdrawal
spiral"). These are deliberate tuning choices about what being outmatched should cost, made with
that correction already in hand.

### `WITHDRAWAL_LOSING_HULL_MULT` 1.25 -> 1.0

At 1.25 the cripple-retreat bar sat at ~56% hull for the *entire duration* of any fight against
a materially stronger enemy. The problem is what "stronger" covers: `computeForceScore` is
fleet-point weighted, so every capital-heavy composition clears that bar from the first tick - a
4-capital enemy puts the ratio around 0.33, nowhere near `LOCAL_RATIO_FALLBACK_THRESHOLD` (0.85).
The escalated threshold was therefore not the exceptional case it reads as in the source; it was
the *standing* threshold in exactly the fights where keeping hulls on the line matters most.

At 1.0 a ship fights to the same `CRIPPLE_HULL_FRACTION` it would in an even fight:

| ratio | old (1.25) | M17 (1.0) |
|---|---|---|
| 1.30 (winning) | 27.0% | 27.0% |
| 1.00 (even) | 45.0% | 45.0% |
| 0.85 (losing) | 56.2% | **45.0%** |
| 0.33 (capital spam) | 56.2% | **45.0%** |

The constant is kept rather than the branch deleted, so the dial can be raised again without a
code change - same reasoning as every other tunable in this class.
`WITHDRAWAL_WINNING_HULL_MULT` (0.6) is untouched: retreating *later* while winning is still
right, and that was never the complaint.

### Skip the withdrawal escort while losing locally

`pickWithdrawalEscort` costs a second ship off the line for every one withdrawing, so a
withdrawal has always been a two-ship transaction. `escortAffordable` gates it on
`localForceRatio > LOCAL_RATIO_FALLBACK_THRESHOLD` - deliberately the same condition
`resolveCrippleThreshold` already uses, so no new threshold enters the class.

It reads counterintuitively (abandon the cripple exactly when the fight is worst), which is why
the source spells it out: one ship leaving beats two, because the escort's protection is worth
less than its absence from a line that is already outmatched. The alternative is paying double
for every withdrawal in precisely the fights where line ships are scarcest.

The skip is logged distinctly from "no eligible escort found" - when diagnosing a withdrawal in
`starsector.log`, which of those two happened is the useful detail, and the old code could only
express the second.

### Measured

Two facts need no simulation: the threshold moves **56.2% -> 45.0%** at any ratio at or below
the fallback threshold, and a withdrawal costs **one ship instead of two** while losing.

For the combined effect, simulated over 300 seeds with damage spread across the line at ratio
0.33, measuring total hull absorbed before the line dissolves:

| configuration | hull absorbed |
|---|---|
| old (1.25, escort on) | 3.41 |
| multiplier alone (1.0, escort on) | 4.26 (+25%) |
| escort alone (1.25, escort off) | 3.77 (+11%) |
| **M17 (both)** | **4.67 (+37%)** |

Both terms contribute and are roughly additive. Worth noting a first attempt at this measurement
used *focused* fire on the front three ships and showed the multiplier doing nothing at all -
an artifact, since ships behind the front never took damage and could only leave by being
conscripted as escorts. Spread damage is the honest model here; if this is ever re-measured,
don't use focused fire.

### Verification status

Build-clean, no new IDE warnings, **not playtested**. The risk is the opposite failure mode from
the one this fixes: ships now fight 11 points of hull longer *and* retreat without an escort, so
what to watch for is hulls being lost that previously got out. `WITHDRAWAL_LOSING_HULL_MULT`
back to 1.25 reverts half of it independently; the escort gate is the other half.

Note the escort gate reads the *live* ratio, which falls as ships take damage - so a long fight
can cross from "escort affordable" to not, mid-battle. That is intended (stop spending escorts as
the fight deteriorates) and is not the spiral M16 rejected: `resolveCrippleThreshold` is a
clamped step function, so nothing escalates from it.

## M18 - PPT exhaustion was retreating ships on deployment

Opened as the last tuning item on the list ("is 65% of max CR too eager?") and turned out to be
a **bug**, not a tuning question. The 0.65 value is unchanged.

### The defect

The trigger read:

```java
float maxCR = ship.getMutableStats().getMaxCombatReadiness().getModifiedValue();
boolean pptExhausted = maxCR > 0f && ship.getCurrentCR() < maxCR * PPT_EXHAUSTED_CR_FRACTION;
```

with a source comment asserting that falling below that fraction was *"only possible after peak
performance time has actually run out"*. **That assertion was false, and there was no PPT test in
the condition at all.**

A ship's CR on deployment is `getCRAtDeployment()`, which sits below its stat ceiling for reasons
that have nothing to do with PPT - most commonly a fleet short on supplies, which is exactly the
state an attrition-worn AI fleet is in. Any ship deploying under 65% CR therefore satisfied this
check on its *first tick* and was ordered to retreat the instant it entered the battle, before
PPT had begun counting down. Until M17 each such retreat also conscripted an escort, so a
low-supply fleet could shed ships in pairs from the opening seconds of an engagement.

**Why this was easy to miss:** the d-mod case is already correct. D-mods lower the stat ceiling
too, so current and max fall together and the comparison self-corrects. Only a *supply-driven* CR
deficit separates the two, which is why the check looks right on a fresh ship and on a
beaten-up-but-supplied one.

### The fix

```java
boolean pptExhausted = ship.losesCRDuringCombat()
        && ship.getPeakTimeRemaining() <= 0f
        && crAtDeployment > 0f
        && ship.getCurrentCR() < crAtDeployment * PPT_EXHAUSTED_CR_FRACTION;
```

- `getPeakTimeRemaining()` is a direct PPT accessor that the old comment claimed did not exist
  ("without needing a direct PPT-seconds accessor"). It does. The proxy was never necessary.
- Baseline is `getCRAtDeployment()`, so the fraction means what it always claimed to: how much of
  the readiness this ship started the fight with has since burned away.
- `losesCRDuringCombat()` is checked because for a hull that never loses CR in combat the trigger
  cannot legitimately fire, and shouldn't be reachable by another route either.
- A zero or unknown deployment CR fails the comparison rather than passing it, so the degenerate
  case errs toward keeping the ship in the fight.

`PPT_EXHAUSTED_CR_FRACTION` stays at **0.65**. Against the corrected baseline it now means "lost
35% of the CR you deployed with, after PPT ran out" - a real out-of-fuel condition, not a number
worth retuning inside the same change. If it later proves too eager it is an ordinary dial.

### Verified by truth table

| scenario | old | M18 |
|---|---|---|
| well-supplied, PPT remaining | no | no |
| well-supplied, PPT spent, CR decayed | fires | **fires** |
| low-supply deploy, PPT remaining | fires | **no** <- the bug |
| low supply, PPT spent, real decay | fires | **fires** |
| PPT spent, negligible decay (0.59 of 0.60) | fires | **no** |
| very low deploy, PPT remaining | fires | **no** |
| d-modded (ceiling also reduced), PPT remaining | no | no |
| hull that never loses CR | fires | **no** |

Both legitimate cases still fire; four spurious ones stop.

### Verification status

Build-clean, no new IDE warnings, truth-table verified, **not playtested**. The symptom to look
for in confirmation is negative - ships should no longer be seen retreating in the opening
seconds of an engagement. `draconisCarrierDoctrineDebugMessages` prints
`WITHDRAWING <name> (PPT exhausted)`; seeing that line early in a fight was the bug, and it
should now only appear well after a ship's peak time has run out.

## Status

M1 through M10 are all implemented, confirmed building clean, and - as of M10 - confirmed
working via live playtest (not just the simulator) using the debug overlay to verify actual wing
behavior against intended targeting. Carrier evasion (M8's original half and its M12 extension)
was implemented, tuned across several rounds, and then removed entirely - see "Removed" above.
The external override hook above is unaffected by any of this. Outstanding:
`PLAYER_FLAGSHIP_TARGET_BONUS` is back at 60 (half its original 120, see M10) but not yet
independently playtested at that value - confirm it doesn't reproduce the original "always the
player" complaint before considering it tuned. M13 (carrier-aggression fix, local-force-ratio
carrier weighting) is build-clean but not yet playtest-confirmed - see "M13" above. M14 (CAP
ladder multi-promotion + wing-based coverage counting, CAP escort distribution, mixed-fleet
force-ratio undercount) is build-clean and playtested with no issues found - see "M14" above,
including the caveat in its own "Verification status" on what that playtest establishes, its
rejected untagged-hull proposal, and the note that `assignCarrierDuties`' bomber-vs-interceptor
vote is dead code against the mod's current wing data. M15 (strike cadence gated on bomber decks
only; vulnerability target-scoring raised ~3x; `PRIMARY_GROUP_TARGET_BONUS` removed) is
build-clean, and its target-scoring half is playtest-confirmed as part of the M15+M16 pair
below; its cadence half is confirmed only in the weaker "nothing broke" sense, never isolated.
M16 (target-value scaling on the strike vulnerability bonuses, prompted by capital-spam analysis)
is build-clean, numerically verified, and **playtest-confirmed with a measured winrate
improvement against ordinary mixed fleets** - not just against the capital-spam composition it
was designed for, because the flat-bonus inversion it fixed was never specific to that comp. M15
and M16 are the correct unit to read together: M16 is what makes M15's ~3x raise safe. See
"M16 > Verification status".

M17 (`WITHDRAWAL_LOSING_HULL_MULT` to 1.0; withdrawal escort skipped while losing locally) is
build-clean, measured in simulation, and **not playtested** - watch for the opposite failure
mode, hulls lost that previously got out. Before going near withdrawal again, read "M16 >
Investigated and rejected: the withdrawal spiral": a structural-ratio fix for it was built and
**reverted before commit** as a verified no-op, because the spiral does not exist.

M18 (PPT-exhaustion retreating ships on deployment) is build-clean, truth-table verified, and
**not playtested**; confirmation is a negative - ships should no longer retreat in the opening
seconds of an engagement.

The whole M14 review-pass list is now closed. The one item deliberately left alone is the
*line-position* half of the capital-spam turtling, which is defensible kiting rather than a
defect - see "M16 > Still open against capital spam", including the explicit warning there
against any speed-keyed trigger.

## Parked, not committed - revisit only if asked

Era presets (1942 chaotic vs 1944-45 concentrated) as faction/officer flavor.
