# `ThreatCombatStrategyAI` (vanilla reference)

**This is not a Draconis Fleet system.** It's a deep-dive on one class from the base-game
"Threat" faction (Abyss swarm enemy, faction id `threat`):
`com.fs.starfarer.api.impl.combat.threat.ThreatCombatStrategyAI`
(`src/starfarer.api/.../impl/combat/threat/ThreatCombatStrategyAI.java`, decompiled
vanilla source — not part of this mod's own `src/`). Kept for reference in case anything
in this mod ever needs to detect, mimic, or interoperate with Threat fleets.

## What it is

A battle-level strategy AI, one instance per side (`owner` 0 or 1), that stands in for the
normal admiral/task-assignment AI. It is instantiated and ticked by a trivial wrapper,
`ThreatCombatStrategyForBothSidesPlugin`, which is self-installed into the combat engine
the first time any ship carrying the hidden `ThreatHullmod` hull mod is added
(`ThreatHullmod.applyEffectsAfterShipAddedToCombatEngine`):

```java
playerSide = new ThreatCombatStrategyAI(0);
enemySide  = new ThreatCombatStrategyAI(1);
// every frame, while in combat:
playerSide.advance(amount);
enemySide.advance(amount);
```

Its own class javadoc states the design intent directly: *"Doesn't care about command
points etc, just functions in a different way. May use command points/tasks/etc to
accomplish its goals, just as an implementation detail, but conceptually it's
fundamentally different from how human-type fleets work."* It still rides on the vanilla
`CombatTaskManagerAPI` (DEFEND/CAPTURE/CONTROL/LIGHT_ESCORT/RALLY_CIVILIAN assignments) as
its actuation mechanism, but the decision logic above that is entirely bespoke.

## Role identification (tag-driven, not type-driven)

All per-ship role checks are static helpers at the bottom of the class, and they're pure
hull-tag lookups — nothing here checks class/variant identity:

```java
isCombatUnit(ship)   -> ship.getHullSpec().hasTag(Tags.THREAT_COMBAT)
isOverseer(ship)     -> ship.getHullSpec().hasTag(Tags.THREAT_OVERSEER)
isHive(ship)         -> ship.getHullSpec().hasTag(Tags.THREAT_HIVE)
isFabricator(ship)   -> ship.getHullSpec().hasTag(Tags.THREAT_FABRICATOR)
```

(`Tags.THREAT_SKIRMISH` is also referenced directly inline for the SND mechanic, not as a
helper.) Any hull with the right tag plus `ThreatHullmod` would be picked up by this logic
automatically — it's not hardcoded to specific ship ids.

## Construction / abort conditions

```java
public ThreatCombatStrategyAI(int owner) {
    engine = Global.getCombatEngine();
    this.owner = owner;
    playerSide = owner == 0;
    allyMode = playerSide;
    fleetManager = engine.getFleetManager(owner);
    taskManager = fleetManager.getTaskManager(allyMode);
    taskManager.getCommandPointsStat().modifyFlat("ThreatCombatStrategyAI", 1000000000);

    enemyFleetManager = engine.getFleetManager(owner == 0 ? 1 : 0);

    if (fleetManager.getGoal() == FleetGoal.ESCAPE || enemyFleetManager.getGoal() == FleetGoal.ESCAPE) {
        abort = true;
    }
    ...
}
```

- Grants its task manager **+1,000,000,000 command points** flat — this AI is never
  resource-gated the way a human-style fleet's assignment budget is.
- Sets `abort = true` immediately (and never runs again, since `advance()` returns
  instantly once `abort` is true) if **either side's** fleet goal is `ESCAPE`. A Threat
  side that's fleeing, or fighting a fleeing enemy, doesn't get this AI's behavior at all.
- A second abort check happens every tick (see below): if any deployed, non-fighter ship
  on this AI's side lacks `ThreatHullmod`, the AI permanently aborts. This is what keeps it
  from ever running for/against a fleet that merely happens to be *fighting* Threat but
  isn't Threat itself.

## Main loop (`advance`, gated to ~once/second)

```java
protected IntervalUtil everySecond = new IntervalUtil(0.8f, 1.2f);
```

Everything below runs only when `everySecond.intervalElapsed()` — i.e. a randomized
0.8–1.2s cadence, not every frame. Per tick, in order:

### 1. Side-purity check + initial orders

```java
List<DeployedFleetMemberAPI> deployed = fleetManager.getDeployedCopyDFM();
if (deployed.isEmpty()) return;

boolean someMatching = false;
for (DeployedFleetMemberAPI member : deployed) {
    if (!member.isFighterWing() && member.getShip() != null &&
            member.isAlly() == allyMode &&
            !member.getShip().getVariant().hasHullMod(HullMods.THREAT_HULLMOD)) {
        abort = true;
        return;
    } else if (... member.isAlly() == allyMode) {
        someMatching = true;
    }
}
if (!someMatching) return;
```

Then, exactly once (`gaveInitialOrders` latch):

```java
protected void giveInitialOrders() {
    if (fleetManager.getAdmiralAI() != null) {
        taskManager.clearTasks();
        fleetManager.getAdmiralAI().setNoOrders(true);
    }
    captureAllTimeRemaining = 80f;
    for (BattleObjectiveAPI curr : engine.getObjectives()) {
        taskManager.createAssignment(CombatAssignmentType.CAPTURE, curr, false);
    }
}
```

Wipes any pre-existing tasks, **disables the normal `AdmiralAIPlugin`** for this side
(`setNoOrders(true)` — this is the actual mechanism by which ThreatCombatStrategyAI
*replaces* rather than supplements the standard admiral), and orders every battle
objective captured for the first 80 seconds of the fight, unconditionally.

### 2. Geometry: fabricator anchor, enemy axis, hive location

```java
float sign = 1f;
if (owner == 0) sign = -1;
Vector2f enemyCom = getEnemyCenterOfMass();
Vector2f fabricatorLoc = new Vector2f(0, 0 + mh * 0.33f * sign);
Vector2f axis = Misc.getUnitVector(fabricatorLoc, enemyCom);
Vector2f perp = new Vector2f(axis.y, -axis.x);
float distToEnemyCom = Misc.getDistance(fabricatorLoc, enemyCom);

float hiveOffset = distToEnemyCom - 6000f;
if (Math.abs(hiveOffset) < 2000f) hiveOffset = Math.signum(hiveOffset) * 2000f;
if (hiveOffset > 2000) hiveOffset = 2000f;
Vector2f hiveLoc = Vector2f.add(axis.scale(hiveOffset), fabricatorLoc, ...);
```

- **`fabricatorLoc`** is a *fixed point on the map*, not tied to any actual Fabricator
  ship's position — it's `(0, ±mapHeight*0.33)`, with the sign flipped between owner 0 and
  owner 1 so each side's anchor sits on "their" half of the map. Everything else in the
  method is computed relative to this point and the vector from it toward the enemy's
  center of mass (`axis`).
- **`getEnemyCenterOfMass()`** averages the location of every deployed enemy non-fighter
  ship this side is currently aware of (`engine.isAwareOf`), unweighted by ship size
  ("maybe feels better than scaling weight by ship size etc" — in-source comment).
- **`hiveLoc`** sits along the same axis, offset from the fabricator anchor by a distance
  clamped so it's never closer than 2000 su or farther than 2000 su beyond
  `distToEnemyCom - 6000` — i.e. it tracks how far away the enemy is, but only within a
  narrow band, keeping Hives a consistent-ish distance from the front without drifting
  arbitrarily far.

### 3. Defend-distance state machine

```java
float enemyWeightNearFabricatorLoc = Misc.countEnemyWeightInArcAroundLocation(
        owner, fabricatorLoc, 0f, 360f, 3000f, null, true, true);

int fabricators = 0, hives = 0;
for (DeployedFleetMemberAPI member : fleetManager.getDeployedCopyDFM()) {
    ShipAPI ship = member.getShip();
    if (ship == null || ship.getAI() == null) continue;
    if (isFabricator(ship)) fabricators++;
    if (isHive(ship)) hives++;
}

float defDist = distToEnemyCom - 2000f;
if (enemyWeightNearFabricatorLoc >= 3f) defDist = Math.min(defDist, 3000f);
```

Then three mutually exclusive cases, keyed off `defDist` and whether any
Fabricators/Hives are still alive and deployed:

**Case A — no Fabricators or Hives left deployed:** drop both `mainDefend1`/`mainDefend2`
assignments entirely. With nothing left to protect, this AI stops issuing its own
positional orders (combat units presumably fall back on whatever default behavior the
disabled admiral AI / base `ShipAIPlugin` still provides).

**Case B — `defDist < 2000` (enemy is right on top of the anchor): aggro/turtle mode.**

```java
if (mainDefend1 == null) {
    AssignmentTargetAPI wp = taskManager.createWaypoint2(fabricatorLoc, allyMode);
    mainDefend1 = taskManager.createAssignment(CombatAssignmentType.DEFEND, wp, false);
}
for (DeployedFleetMemberAPI member : fleetManager.getDeployedCopyDFM()) {
    ShipAPI ship = member.getShip();
    if (isCombatUnit(ship) && ship.getAI() instanceof ShipAIPlugin) {
        ship.getAIFlags().setFlag(AIFlags.DO_NOT_BACK_OFF, 2f);
        ship.getAIFlags().setFlag(AIFlags.DO_NOT_VENT, 2f);
        ship.getAIFlags().setFlag(AIFlags.IGNORES_ORDERS, 2f);
    }
}
```

Collapses to a single `DEFEND` waypoint sitting directly on the fabricator anchor (the
second waypoint, `mainDefend2`, is torn down if it exists). Every `THREAT_COMBAT`-tagged
ship gets three `ShipwideAIFlags` refreshed for 2 seconds **every tick this case is
active** (so effectively continuously, as long as it keeps re-triggering): `DO_NOT_BACK_OFF`,
`DO_NOT_VENT`, `IGNORES_ORDERS`. In plain terms — once the enemy gets within ~2000 su of
the anchor, every combat ship stops retreating, stops venting flux defensively, and
ignores its task assignment, i.e. it's told to just fight to the death in place rather than
maneuver. (The source has a dead/commented-out line for a combat UI message — "Threat
aggro mode engaged!" — confirming this is indeed treated internally as a distinct
aggro-mode toggle, just without the player-facing message enabled.)

**Case C — `defDist >= 2000`: flanking/pincer formation.**

```java
Vector2f defLoc = axis.scale(defDist).add(fabricatorLoc);
Vector2f defLoc1 = perp.scale(1000f).add(defLoc);   // one flank
Vector2f defLoc2 = perp.scale(-1000f).add(defLoc);  // other flank
```

Maintains **two** `DEFEND` waypoints, 2000 su apart, straddling a point `defDist` out from
the anchor along the axis toward the enemy — i.e. a defensive line perpendicular to the
attack direction, standing off in front of the anchor rather than right on it. Each
waypoint is only torn down and recreated if it's drifted more than 1000 su from its
current target position (hysteresis to avoid thrashing the assignment every tick).

### 4. Objective re-evaluation (after the 80s capture-all window)

```java
if (captureAllTimeRemaining <= 0f) {
    float axisAngle = Misc.getAngleInDegrees(axis);
    for (AssignmentInfo info : taskManager.getAllAssignments()) {
        if (info.getType() == CombatAssignmentType.CAPTURE || info.getType() == CombatAssignmentType.CONTROL) {
            if ((fabricators == 0 && hives == 0) ||
                    !wantsToControl(fabricatorLoc, axisAngle, distToEnemyCom, info.getTarget().getLocation())) {
                taskManager.removeAssignment(info);
            } else {
                withCaptures.add(info.getTarget());
            }
        }
    }
    if (fabricators > 0 || hives > 0) {
        for (BattleObjectiveAPI curr : engine.getObjectives()) {
            if (!withCaptures.contains(curr) && wantsToControl(fabricatorLoc, axisAngle, distToEnemyCom, curr.getLocation())) {
                taskManager.createAssignment(CombatAssignmentType.CAPTURE, curr, false);
            }
        }
    }
}

protected boolean wantsToControl(Vector2f fabricatorLoc, float axisAngle, float distToEnemyCom, Vector2f objectiveLoc) {
    float dist = Misc.getDistance(fabricatorLoc, objectiveLoc);
    float angle = Misc.getAngleInDegrees(fabricatorLoc, objectiveLoc);
    float angleDiff = Misc.getAngleDiff(axisAngle, angle);
    float enemyWeight = Misc.countEnemyWeightInArcAroundLocation(owner, objectiveLoc, 0f, 360f, 3000f, null, true, true);
    if (enemyWeight <= 0f && angleDiff > 30f) return true;
    return dist < 5000 || (dist < distToEnemyCom && angleDiff < 45f);
}
```

Once the opening scramble-for-everything window ends, it stops blanket-capturing and
switches to a targeted rule: drop every objective immediately if there are no
Fabricators/Hives left at all (nothing worth defending, so don't bother capturing
anything either); otherwise keep/take an objective if **either** it's undefended and well
off the attack axis (opportunistic, low-risk grab — `angleDiff > 30°` and zero enemy
weight nearby), **or** it's simply close (`< 5000` su from the anchor), **or** it's both
closer than the enemy itself and roughly on-axis (`angleDiff < 45°`, i.e. "between us and
them" rather than off to some irrelevant side).

### 5. Per-ship movement orders

Run every tick for every deployed, non-under-construction ship (ships tagged
`ThreatShipConstructionScript.SHIP_UNDER_CONSTRUCTION` — i.e. still being fabricated — are
skipped entirely):

```java
float enemyCheckRange = isHive(ship) ? 1000f : 3000f;
float enemyWeight = Misc.countEnemyWeightInArcAroundLocation(owner, ship.getLocation(), 0f, 360f, enemyCheckRange, null, true, true);
float shipWeight = Misc.getShipWeight(ship, true);
boolean enemiesNear = enemyWeight >= shipWeight * 0.5f;
```

`enemiesNear` is a **per-ship, relative** threat read — not a fixed trigger range, but
"is there at least half my own weight in enemies within range" — recomputed fresh for
every ship every tick.

- **Fabricator**: `giveMovementOrder(fabricatorLoc, min=0/1000, max=1000/2000)` — loiter
  within 1000 su of the anchor normally; if `enemiesNear`, stand off to 1000–2000 su
  instead of closer (back away a bit, but never ordered to flee outright).
- **Hive**: if `enemiesNear`, `cancelOrders(member, withSearchAndDestroy=true)` — drops its
  current assignment and is given a `SEARCH_AND_DESTROY` order, i.e. **fights back once
  cornered** rather than continuing to try to relocate. Otherwise,
  `giveMovementOrder(hiveLoc, min=1000, max=1500)`.
- **Overseer**: picks the single most "important" other deployed, not-yet-escorted unit to
  babysit, via a manual weighted nearest-neighbor search (not the `WeightedRandomPicker`
  utility — just an inline `extraDistScore` added to physical distance so that "important"
  targets effectively look closer):
  ```
  cruiser combat unit        -> +0
  destroyer combat unit      -> +100,000
  frigate combat unit        -> +500,000 (enemies near) / +1,000,000 (safe)
  hive                       -> +100,000 (enemies near) / +10,000,000 (safe)
  anything else              -> skipped (not a candidate)
  ```
  i.e. **Hives are the top escort priority when safe** (10,000,000 — effectively "always
  prefer a hive if one exists and isn't already escorted"), but when enemies are nearby,
  frigates actually outrank hives (500,000 vs 100,000) — read as: in a safe lull, cluster
  Overseers around the precious Hives; once a fight is actually happening nearby, divert
  to supporting the fragile frigates instead. Once picked, sets `TIMID_ESCORT` and
  `ESCORT_RANGE_MODIFIER` (both refreshed for 2s) on the Overseer and issues a
  `LIGHT_ESCORT` assignment via the local `escort()` helper, which explicitly zeroes the
  assignment's weight (`setAssignmentWeight(info, 0f)`) so it doesn't compete with/distort
  the task manager's normal assignment-balancing logic.
- **Everything else** (plain `THREAT_COMBAT` units): no per-ship override here at all —
  they're left on whatever `DEFEND`/`CAPTURE` assignment the state machine above set up for
  the whole fleet.

`escorted` (a `LinkedHashSet<DeployedFleetMemberAPI>`) is built up within this same
per-tick loop pass but is **never actually added to** — it's read (`escorted.contains`)
but nothing calls `.add()` on it, so in practice every Overseer re-evaluates against the
full candidate pool every tick rather than respecting other Overseers' picks within the
same tick. (Worth knowing if you're ever cross-referencing this against mod behavior that
assumes Overseers divide up escort duty — they don't dedupe within a tick as the variable
name implies.)

### 6. Cleanup

```java
public void cleanUpEmptyAssignments() {
    taskManager.reassign();
    for (AssignmentInfo curr : taskManager.getAllAssignments()) {
        if (curr.getType() == CONTROL || curr.getType() == CAPTURE || curr.getType() == DEFEND) continue;
        if (curr.getAssignedMembers().isEmpty()) remove.add(curr);
    }
    ...
    taskManager.clearEmptyWaypoints();
}
```

Runs every tick after the per-ship pass. Only prunes `LIGHT_ESCORT`/`RALLY_CIVILIAN`-type
assignments that have lost all assigned members — the three core assignment types
(CONTROL/CAPTURE/DEFEND) are left alone even if briefly unassigned, since those are the
ones the state machine above owns and re-derives on its own schedule.

## Independent "Search & Destroy" randomization (`manageSND`)

Runs on its **own** timer, decoupled from the `everySecond` 1 Hz tick and from the
capture-all window:

```java
public static float SND_BASE = 60f;
public static float SND_TIMER = 60f;
public static float SND_FRACTION = 0.5f;

protected void resetSNDTimer() {
    untilSNDOnSkirmishUnits = SND_TIMER * (0.75f + (float) Math.random() * 0.5f);
    untilSNDOnSkirmishUnits += SND_BASE;
}

protected void manageSND(float amount) {
    untilSNDOnSkirmishUnits -= amount;
    if (captureAllTimeRemaining > 0) return;
    if (untilSNDOnSkirmishUnits <= 0) {
        for (DeployedFleetMemberAPI member : fleetManager.getDeployedCopyDFM()) {
            ShipAPI ship = member.getShip();
            if (ship.hasTag(ThreatShipConstructionScript.SHIP_UNDER_CONSTRUCTION)) continue;
            if (!ship.getHullSpec().hasTag(Tags.THREAT_SKIRMISH)) continue;
            if ((float) Math.random() > SND_FRACTION) continue;
            cancelOrders(member, false);
            ship.getAIFlags().setFlag(AIFlags.IGNORES_ORDERS, SND_BASE * (0.75f + (float) Math.random() * 0.5f));
        }
        resetSNDTimer();
    }
}
```

- Fires on an average ~90-second cycle (`SND_BASE(60) + SND_TIMER(60)*0.75..1.25` ⇒
  **105–135s** actual range per the formula, re-randomized every time it fires), but is
  suppressed entirely during the opening 80s capture-all window.
- When it fires, **each** ship tagged `Tags.THREAT_SKIRMISH` independently has a 50%
  (`SND_FRACTION`) chance to be pulled off its current assignment (`cancelOrders(member,
  withSearchAndDestroy=false)` — note: *without* issuing an explicit search-and-destroy
  order here, unlike the Hive case above) and have `AIFlags.IGNORES_ORDERS` set for
  45–75s (`SND_BASE * 0.75..1.25`).
- Net effect: periodically, roughly half of the fast/skirmish-role Threat ships go
  "off-leash" for a minute-plus at a time, ignoring the fleet's formation/defend logic and
  presumably falling back to default aggressive `ShipAIPlugin` targeting on their own.
  This is a scripted randomization, not a response to any battlefield state — it fires on
  a timer regardless of how the fight is going.

## Task-manager helper methods

Small utilities used throughout the above, worth knowing if tracing assignment behavior:

- **`cancelOrders(member, withSearchAndDestroy)`** — removes whatever assignment the ship
  currently has; optionally (`true`) replaces it with `taskManager.orderSearchAndDestroy`.
- **`escort(member, target)`** — idempotent: no-ops if the member already has a
  `LIGHT_ESCORT` assignment pointed at the same target; otherwise creates one and zeroes
  its weight before assigning.
- **`giveMovementOrder(member, loc, minDist, maxDist)`** — only creates/replaces a
  `RALLY_CIVILIAN` waypoint assignment if the ship isn't already within `[minDist, maxDist]`
  of `loc` under its current order; drops a stale `RALLY_CIVILIAN` order outright if the
  ship has already closed to under `minDist` on its own.
- **`getEnemyCenterOfMass()`** — see geometry section above; unweighted average position
  of deployed, aware-of, non-fighter enemy ships.

## Summary

`ThreatCombatStrategyAI` is not a reactive combat-skill AI — it's a **fixed-geometry
positional controller**. It doesn't chase the enemy fleet's shape; it defines one anchor
point per side (a static map coordinate, *not* an actual Fabricator's position) and
expresses nearly all of its behavior as distance/angle relationships to that single point
and the axis toward the enemy's center of mass: a defend line that either flattens into a
turtle-at-the-anchor mode or widens into a flanking line depending on enemy proximity, an
opportunistic objective-capture rule keyed off the same axis/distance math, Overseers
escort-prioritizing Hives-over-frigates-until-threatened, and a separate, timer-driven
(not threat-driven) randomizer that periodically frees Skirmish units from formation
discipline. Command-point-unlimited and admiral-AI-disabling by design, per its own
class-level javadoc.
