# Review: "Divisions: Command and Control" (4chan mod, v1.0.4b, reviewed 2026-11-04)

Source: `mods/Divisions-Command-and-Control-Mod-for-Starsector-main/` (author defarius777, **MIT licence**:
code may be reused with the copyright and licence notice kept). About 51k lines of Java in 31 classes,
roughly half of it UI (campaign division editor, deployment screen, Tab-map overlays, battle music).
The combat core is `DivisionCommanderAI` (4k), `OtcAI` (2.5k), `OtcBattlePlanner` (1.6k) and
`BattlefieldFirepowerEvaluator` (3.8k). The repo is written for AI coding agents (README part 2), and
much of it reads as machine-generated.

## 1. The win-rate claims are from a simulator, not the game

`SOCIAL_MEDIA_POST.md` claims 71/80 wins (88.8%) against vanilla at 300 v 300 DP, and 20/20 for
"Positive Control".

**These come from `test/divisionai/sim/OrganizationTournamentRunner` on `SimArena`,** a headless 2D
arena with its own "vanilla-AI flag interpreter" (`SimArena.stepPhysics`):
- **Movement:** ships steer straight at `CAMP_LOCATION`, `ESCORT_OTHER_SHIP` or `MANEUVER_TARGET`.
- **Threat:** "repulsion" inside 0.82x an enemy's engage range (1.05x with `BACK_OFF`).
- **Flux:** builds by a flat rate while inside any enemy's range.
- **The "vanilla" side:** sim ships with the C2 stack skipped (`vanillaOnlySide`).

**What the sim leaves out:** real `BasicShipAI`, shields, armour, weapon arcs, missiles and fighters.

**Verdict:** the numbers show the C2 logic beats a toy model of vanilla. They say nothing about
real battles. The changelog and repo show no in-game benchmark. Treat the mod as a source of ideas and
levers, not as proof.

## 2. Levers: flags, not the task manager (verified against our decompile)

The mod never touches the admiral or task-manager assignments. It steers every ship through
`ShipwideAIFlags` with a 0.85 s TTL (`FLAG_TTL`), refreshed every 0.2 s. Checked in the decompiled
`combat/ai` (scratchpad `ai/allai/out`):

| flag | vanilla reads it in | effect |
|---|---|---|
| `ESCORT_OTHER_SHIP` (custom = Ship) | order module `int.if()`, **before** task-manager orders | `EscortTargetManeuverV3` within 2000, else move to the ship. A per-ship escort with no task and no CP. |
| `CAMP_LOCATION` (custom = Vector2f) | order module `int.if()`, **before** task-manager orders | move-to-point maneuver `U` (3 s). **A per-ship position order with no task and no CP**: the precise placement lever P1's rally lacked. |
| `MANEUVER_TARGET` (custom = Ship) | `BasicShipAI`, `while`, strafe/escort maneuvers, fighters; **also written** by `StrafeTargetManeuverV2` and `U` each frame | readable as **the AI's current maneuver target**, which is the read-out P2 lacked (`getShipTarget()` is not it). |
| `BACK_OFF` | `BasicShipAI`, flux and shield managers, strafe, escort and retreat maneuvers | back away to desired range (in `ship-ai.md`). |
| `DO_NOT_PURSUE` | `BasicShipAI` (line 1276), strafe maneuver | stops chasing a retreating target. |
| `HARASS_MOVE_IN` | `BasicShipAI` (1070-1079), strafe maneuver | harass mode's dart in. Setting it nudges a ship to close. |
| `DO_NOT_BACK_OFF` | flux manager, shield manager, systems, strafe maneuver | suppresses backing off. |
| `MOVEMENT_DEST` | written by the order module itself from the task's location | not a reliable input (vanilla overwrites it). |

**Targeting:**
- the AI target: `MANEUVER_TARGET` flag + `ship.setShipTarget(focus)` (skipped for the player ship) +
  `BasicShipAI.setTargetOverride` within 2200;
- carriers: `setForceCarrierTarget` + `CARRIER_FIGHTER_TARGET`.

`setShipTarget` is the autofire lever we left unprobed after P2. They set it together with the override.

## 3. Ideas worth taking

1. **The per-ship standoff band** (`applyStandoffEngageFlags`), a concrete recipe for our core 1
   (spacing). Each ship has a slot position (division formation) and a standoff distance:
   - **closer than 0.82x standoff** (0.92x if outmatched): `BACK_OFF` + `DO_NOT_PURSUE` +
     `CAMP_LOCATION` on its slot, and clear `HARASS_MOVE_IN` / `DO_NOT_BACK_OFF`;
   - **inside the band:** `DO_NOT_PURSUE`, and re-camp only if far off its slot;
   - **beyond the band but within the engage horizon:** `HARASS_MOVE_IN` if flux is under 0.35;
   - **far out:** camp on its slot;
   - **lone or outmatched frigates and destroyers:** always `DO_NOT_PURSUE`;
   - **"outmatched in EHP"** pushes the standoff out to about 1.06x the enemy division's average range.
2. **Zone and flux discipline** (`applyZoneVentingAndRankReliefFlags`):
   - `DO_NOT_VENT` in engagement or kill zones while flux is under 0.88; vent only in safe zones;
   - in a kill zone at flux 0.5 or more: `BACK_OFF` + `DO_NOT_PURSUE`, clear camp;
   - **double-line relief:** high-flux ships rotate to a rear slot while fresh ships hold the front.
3. **Division intent ladder** (`selectDivisionIntent`), checked in this order:
   1. withdraw or vent rotation;
   2. player objective;
   3. fleet (OTC) order;
   4. objective seizure;
   5. reserve hold;
   6. **relieve an endangered friendly division** (own flux under 0.58, not itself endangered, close
      enough);
   7. cohesion close-up, only out of contact;
   8. mission (carrier or combat);
   9. fallback screen, flank or advance.

   Each intent is committed with a logged reason, and hysteresis guards the thresholds.
4. **Fleet level (OTC):**
   - battle phases: approach, general engagement, coordinated strike, reinforce the line, general
     chase, fighting retirement;
   - a designated **main effort** and **mobile reserve**;
   - fleet-wide formations (line abreast, centre and wings, refused flank);
   - setpieces (doubling or flanking, time-on-target strikes, reserve and chase).
5. **Out-of-contact wide-arc routing** (`computeOutOfContactRoutePoint`): a straggler or flanker routes
   around the enemy line instead of through it. In real vanilla, a camp point straight through enemies
   would be fought through, so this matters more in-game than in their sim.
6. **Firepower roses:**
   - 24-sector directional weapon range and damage per ship, padded by turret slew and hull turn rate;
   - zeroed in sectors where the ship is overloaded or venting;
   - crossfire (L/U cordon) detection.

   A richer threat model than our circle per ship (longest range), and the basis for "fight what you
   out-range" by direction.
7. **Visual overlays:**
   - water-droplet division hulls;
   - the Time overlay (how far a division can move in 12 s);
   - Space (zones of control, seams);
   - Firepower (roses).

   These matched the author's wish for a richer visual debugger.

## 4. What it does not answer

- **Real effect:** there is no in-game evidence. The flag levers are real (verified above), but how
  vanilla responds over a whole battle is unmeasured. Example: `CAMP_LOCATION` makes `U` the maneuver
  and so suppresses vanilla's strafe/kite while camping.
- **Draconis warps:** no use of retreat or warp mechanics. Not relevant there.
- **Scale:** about 40 enums and 4 command styles. Far more surface than our slice needs.

## 5. Implications for our plan (section 12)

- **P4 should add the flag levers** next to personality and `BACK_OFF`: `CAMP_LOCATION` standoff slots,
  `DO_NOT_PURSUE`, `HARASS_MOVE_IN`. Their standoff band is the first concrete design for core 1 to probe.
- **P2 can be re-read cheaply:** `MANEUVER_TARGET` tells us the AI's real target, and `setShipTarget` is
  the untested autofire lever.
- **`ESCORT_OTHER_SHIP` and `CAMP_LOCATION` could replace our task-manager escorts and waypoints:**
  per ship, no tasks, no CP, no one-task-per-target conflicts. They are read before assignments, so they
  also override anything the task manager says.
- **Take ideas, not code:** reimplement in our own structure. If a function is ever copied, keep the MIT
  notice and credit it per `docs/architecture/comment-rules.md`.
