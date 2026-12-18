# Adaptive admiral (planning, pre-design)

Started 2026-10-20 as the replacement for TaskForceAI / CarrierDoctrineAI. **Nothing is designed
yet** - this file records the agreed requirements, what has been measured, and the decisions still
open. Read `admiral-ai.md` and `carrier-doctrine-rewrite.md` first; the lesson carried over from
them is that overriding per-hull autonomy with position orders loses to doing nothing (baseline
n=4: 75% wins, median exchange ~1.7).

## Requirements (agreed with the author)

- **Goal:** the FortySecond admiral should *appear* to learn over a fight and get more efficient the
  longer it runs. A mix of scripted ramp and real adaptation, leaning to appearance.
- **Scope:** FortySecond only, and only player-vs-FortySecond battles (the only ones with an
  admiral worth having; allied edge cases ignored). Per fight only - no campaign memory.
- **General admiral**, not carrier-only, but built around how FortySecond fleets are composed.
- **No stat changes**, per-ship or fleet-wide. Behaviour levers only.
- **No player-facing feedback** (no floating text, no messages). It has to read as learning purely
  from behaviour.
- **The two behaviours a player should notice:** it focuses the player's flagship once it works out
  that's the threat, and it pulls damaged ships before the player can finish them.
- **Inputs, initially:** enemy ships, officer skills, the player flagship. Player skills later.
- **AIFlags (`ShipwideAIFlags`) only if really needed** - the author has had trouble with them.
  Threat's use of them is a design choice (Threat are fearless), not evidence the personality
  override fails.

## The agreed shape

**Matchup model, player treated as just another officer.** For each (our hull, enemy hull) pair,
estimate who wins from DPS by damage type against the other's shields/armour, flux, and officer
skills. A small hand table covers the skills that matter most; observed damage corrects the rest.
**The learning is the model's error shrinking** - at deploy it guesses from loadouts, then live
damage pulls the estimates toward reality.

**Lever: slide each hull's personality timid <-> reckless** via
`ship.getShipAI().getConfig().personalityOverride`, absolute range (players cannot see AI
personality). The vanilla admiral runs untouched underneath. `orderRetreat(member, false, ...)` is
the last step below timid.

Personality per the wiki: timid will not engage; cautious/steady/aggressive weigh target plus nearby
threats; reckless weighs only the target. Carrier assault/escort roll is 5/95 timid to 95/5 reckless.

Damage observation: follow DetailedCombatResults (Nick XR, `mods/DetailedCombatResults`) - a
`DamageListener` per hull, `reportDamageApplied(Object source, target, ApplyDamageResultAPI)`,
source resolved from the projectile/beam, shield/armour/hull/EMP split, continuous (`isDps`) kept
apart from projectile damage. Credit it in code if adapted.

## Probe results (`PersonalityProbe`, setting `draconisPersonalityProbe`)

Half the FortySecond hulls reckless, half timid, swapping every phase; no controller. n=1 per
version, so trust directions, not magnitudes.

**v1, 20s phases, 125s battle.** `resets=0`, `noConfig=0`: the override is read live and nothing
overwrites it. Raw distances looked inverted (7/8 hulls closer while timid) because of lag -
position carries the previous phase's movement. Opening rate showed the real effect:

| | 0-5s | 5-10s | 10-15s | 15-20s |
|---|---|---|---|---|
| reckless, units/s | +13 | -32 | -26 | -51 |
| timid, units/s | -21 | -10 | +15 | +7 |

**v2, 40s phases, 428s battle.** Wings measured by position: share of out-bound fighters nearer an
enemy hull than a friendly one (the carrier's `getShipTarget()` turned out not to reflect the
assault/escort roll - v1's metric was wrong).

- **Personality steers wing commitment.** All 5 carriers: reckless 0.10-0.42, timid 0.00-0.11.
  Peaks 10-15s after going reckless; decays to ~0 by 25s after going timid. It controls *how many*
  fighters commit, not *what* they attack.
- **Timid disengages but does not escape.** Opens at +15 to +52 units/s for ~20s, then decays to 0
  and goes negative by the phase end. Every hull sat 200-1350 units further out while timid. The
  three hulls that died while timid were already low when they switched.

**Probe 3 (`InterceptProbe`), first run - invalid, not negative.** Two battles (capital flagship,
then frigate; both LOSS, ratios 0.13 / 0.38). `held=0%` in every phase, so the order was never seen
on any hull and distance/aiming numbers are noise. Two candidate causes, not yet separated: `held`
compared `AssignmentInfo` by identity (a per-call wrapper would always fail that), or the order
truly did not take (members resolved via `getDeployedFleetMember` rather than the legacy STRIKE's
`getDeployedCopyDFM`). Also: excluding carriers left 1-3 hulls per phase. Re-run (3b) compares by
type + target, resolves members through the deployed list, logs `createAssignment` results, and
includes carriers flagged per row. **`INTERCEPT` is the right type** - it is the in-game "Eliminate";
the admiral's own fleet-wide search & destroy issues it on the biggest enemy station and logs
`"eliminate"` (`BaseBattleStrategy:572-574`). It uses internal `addTask(task, true, false)` and lets
the task manager staff it, never per-ship giving; the two flags are unreachable from the API. A
third bug found there: that same `orderSearchAndDestroy()` cancels all assignments at 40-60s, and
the probe kept handing out the cancelled one. 3b looked the live assignment up each frame via
`getAssignmentInfoForTarget` and recreated it, counting `recreations` per phase - which fixed it. Note the battle log runs outcome-only for probes, so its per-ship
`NONE` is always printed and says nothing about assignments.

**Probe 3b (`InterceptProbe`), n=4 - mechanism confirmed.** Capital flagship each run; contact
lasted 485 / 121 / 198 / 163s. Read for methodology only; outcomes are not the point at this stage.

| run | ORDERED held | FREE held | held dist | not-held dist | held aim | not-held aim | held flux (>=0.9) |
|---|---|---|---|---|---|---|---|
| 1 | 100% | 51% | 2846 | 4087 | 42% | 22% | 0.11 (1%) |
| 2 | 100% | 46% | 2646 | 6577 | 19% | 0% | 0.30 (8%) |
| 3 | 100% | 76% | 3691 | 8606 | 8% | 0% | 0.28 (2%) |
| 4 | 100% | 65% | 2831 | **2625** | 14% | 0% | 0.41 (6%) |

1. **The order holds, every run, 100%** - provided it is recreated whenever
   `getAssignmentInfoForTarget` comes back null. `recreations=1-2` per 40s phase, because the
   admiral's `orderSearchAndDestroy()` keeps cancelling it. Per-hull `giveAssignment` identity
   checks are the wrong test; compare by type + target.
2. **The task manager staffs the task itself, 46-76%** of never-ordered hulls, all four runs.
   `createAssignment` alone may be the whole mechanism; per-hull giving may be redundant. Untested.
   It also means ORDERED vs FREE is not a clean A/B - only held vs not-held is readable.
3. **It does not pin.** Held flux 0.11-0.41, 1-8% of samples at >=0.9, and not-held flux is no
   better (0.31, 0.49, 0.29). Against every position-order run's 0.97-1.00 flux, this is the
   advisory behaviour the design needs.
4. **It pulls, in 3 of 4 runs** (1200-4900 units closer). Run 4 reversed it by 200 units on an
   n=92 not-held sample, so treat the magnitude as unmeasured and the direction as likely.
5. **Aim rate is a function of hull class, not of the order.** Non-carrier hulls aim at the target
   71% of samples; carriers 8-32%. Runs 2-4 deployed **zero non-carrier hulls** (FortySecond is
   carriers 3 / warships 2), so their 8-19% figures are carrier figures. For a carrier fleet
   INTERCEPT mostly repositions; it does not make the hull shoot. b3b's "non-carrier not-held 96%"
   was n=23 - noise.
6. **Target choice dominates, and this is the matchup model's job.** The player flagship was
   reduced to 0.03 / 0.05 / 0.00 / 0.30 every run. But the *second* target, picked by "largest
   enemy hull" after the flagship died, barely moved: 1.00->0.83 in 88s, 0.98->0.96 in 118s. A
   working order aimed at the wrong target does nothing - the same futility seen in the TaskForce
   STRIKE work, now with the order mechanism ruled out as the cause.
7. Probe bug, unfixed: a hull with zero flux capacity gives `meanFlux=Infinity` (excluded above).

**Consequences:**

1. **~5-10s response lag.** Reacting to a hull being finished is too late; the model must predict
   ~10-15s ahead ("dead in 12s at observed DPS"), not trigger on a hull threshold.
2. **Timid is an early pull; `orderRetreat` covers the late case.**
3. **Oscillation is expensive.** v2 lost 240 DP for 17 (ratio 0.07). The forced flipping causes
   that, so it says nothing about the lever, but it means a minimum dwell per personality is
   required.
4. In v2, 17 of 25 hulls stayed in reserve all battle. The author attributes this to SIM reserve
   deployment being buggy, not to the probe. The admiral's full-retreat check
   (`ourTotal <= theirDeployed * 1.5`) is still a real risk once ships are pulled - watch for it in
   campaign tests.
5. Probe bug, not fixed: `meanFlux=Infinity` in phase 0, presumably a hull with zero flux capacity.

## Decisions (agreed 2026-10-20)

FortySecond doctrine for context: carriers 3 / warships 2, shipSize 5 (capital-heavy), officer
quality 7, aggression 3 (steady), carrier commander skills (`carrier_group`, `fighter_uplink`).

1. **Matchup model - the core of the whole system.** This is where it beats vanilla: exploiting the
   situation, which the base AI is bad at. Pairwise matchups feed **local pressure**: for each of
   our hulls, sum predicted DPS from every enemy that can reach it inside the prediction window ->
   *time-to-death* (shield/armour/hull durability over that DPS). The same in reverse gives our
   *time-to-kill*. Their ratio drives the slide: winning locally -> reckless, losing -> timid,
   short time-to-death -> retreat. Fighter damage is credited to its carrier, using wing reach as
   range. **Fighter replacement rate is a resource here** (confirmed, carefully): a carrier with
   falling replacement rate slides timid to rebuild and recommits at full wings into a favourable
   matchup - but cruiser and capital carriers are strong hulls in their own right and may not need
   their fighters to win a 1v1, so wing state must not drag a winning hull timid on its own.
2. **Cadence and dwell.** Decide every 5s ±25%. Prediction window scales with hull size, ~10s
   frigate to ~20s capital (capitals disengage slowly). One step per change, minimum 15s dwell;
   an imminent-death hull skips the dwell straight to timid/retreat. Start at steady (faction
   aggression 3).
3. **"Learns over time" comes largely for free.** Recorded DPS and survivability sharpen the
   matchup estimates, so engagement choices get visibly smarter as the fight goes on. Measure:
   prediction error first minute vs last; share of fleet damage on the flagship and number of
   pulled hulls that survive, early vs late; exchange ratio and hull survival vs the baseline,
   n>=3. Ships only if it beats the baseline median.
4. **Targeting.** Holding a carrier STRIKE is **rejected**: the carrier trickles fighters out one at
   a time to die, wasting replacement rate. STRIKE stays as **short bursts only**, driven by a
   tracked fighter-survival signal: wings going unchallenged -> commit harder; wings being
   destroyed fast -> very reserved, bursting only onto isolated, overloaded or defenceless targets. Hull-level focus on the flagship needs a separate lever; candidate is a soft
   `INTERCEPT`/`ENGAGE` assignment on it for hulls that out-match it, untested (probe 3).
5. **Test setups.** Keep the frigate harness for baseline comparison. Add a flagship harness: a
   cruiser/capital flagship with a strong officer, AI-flown. n>=3 per configuration on each.

## Files

- `src/.../combat/carrierdoctrine/PersonalityProbe.java` - throwaway; delete once design starts.
- Branch in `CarrierDoctrinePlugin` (`probeEnabled()`), and the `draconisPersonalityProbe` key in
  `data/config/settings.json` (default false).
- `InterceptProbe.java` (probe 3, setting `draconisInterceptProbe`) - same; tests whether a soft
  INTERCEPT on the flagship pulls non-carrier hulls onto it without pinning them.
- Analysis script used for v2 was a scratchpad file, not kept in the repo.

## Matchup model design -> `DraconisAdmiralAI` (2026-10-20)

The levers are settled (personality slide, INTERCEPT focus, STRIKE bursts). This is the part that
decides *what* to point them at. Written against the API; constants flagged `[verify]` are from
memory and must be checked against the game before they are trusted in code.

### Skills need almost no table

`ship.getMutableStats()` on a live `ShipAPI` already has officer skills, commander skills and
hullmods applied: `getArmorDamageTakenMult`, `getKineticShieldDamageTakenMult`,
`getBallisticWeaponDamageMult`, `getFluxDissipation`, `getMaxSpeed` and the rest of that family.
So decision 3's "small skill table" is **mostly unnecessary** - reading mutable stats gives
post-skill numbers for free, for both sides, and covers modded skills we have never heard of. Only
skills with no stat footprint would need hand-coding, and none is known to be needed yet.

### Two profiles per ship

**Offensive**, from each non-decorative `WeaponAPI.getDerivedStats()`:
- DPS bucketed by `DamageType`, kept separate (never summed into one number) because the
  shield/armour multipliers differ per bucket.
- **Flux-limited**: cap the sum at what `getFluxDissipation` sustains; compare `getDps()` against
  `getSustainedDps()`. A 2000-DPS loadout with 100 flux dissipation does not deal 2000 DPS.
- Range bands, so "DPS available at 2000 units" is answerable.
- Carriers: wing DPS scaled by live replacement rate, with wing reach as its range.

**Defensive**: hull, armour (`getArmorGrid().getArmorRating()`), shield capacity
(`getFluxCapacity() / getFluxPerPointOfDamage()`), dissipation as shield regen, `getShieldAPI()
.getType()` for NONE/FRONT/OMNI/PHASE, and speed.

### Verified constants - all read at runtime, none hardcoded

**Damage-type multipliers: read them off `DamageType`, never copy them.**
`getShieldMult()` / `getArmorMult()` / `getHullMult()` are public, and the enum also has *setters*,
so another mod can change them at runtime. The shipped values (`DamageType.java`): KINETIC
2.0/0.5/1.0, HIGH_EXPLOSIVE 0.5/2.0/1.0, FRAGMENTATION 0.25/0.25/1.0, ENERGY and OTHER 1/1/1.

**Armour reduction** = `hitStrength / (hitStrength + armour)`, applied to the damage, confirmed on
the wiki. Two engine constants live in the *game's* `data/config/settings.json`, so read them with
`Global.getSettings().getFloat(...)`:
- `maxArmorDamageReduction` = 0.85, so at least 15% of a hit always lands (0.90 with Polarized
  Armor, which is a per-ship skill effect - check the target's stats, do not assume 0.85).
- `minArmorFraction` = 0.05: effective armour never drops below 5% of maximum even fully stripped.

This curve is why per-shot damage matters and not only DPS: a low-damage-per-shot weapon is
heavily reduced against a capital's armour. That is the real mechanism behind TaskForce's futility
release ("fighters cannot crack this hull"), and the model gets it for free by carrying
`getDamagePerShot()` alongside DPS.

**Durability: use vanilla's own normalisation, not an invented one.**
`BattleAutoresolverPluginImpl:764-778` computes exactly the term this model needs:

```
hullStr   = hullBonus(hitpoints) + armorBonus(armorRating) * 10
shieldStr = fluxCapacity + fluxDissipation * 10            // 0 if ShieldType.NONE
            * 1 / max(0.1, baseShieldFluxPerDamageAbsorbed
                           * shieldAbsorptionMult * shieldDamageTakenMult)
shieldRatio = shieldStr / (shieldStr + hullStr)             // 0.5 for stations
```

All of it comes off `MutableShipStatsAPI`, so officer and hullmod effects are already included.
`shieldRatio` is a ready-made answer to "is this target shield-tanky or armour-tanky", which is what
decides whether kinetics or HE matter in a given matchup.

### Reach gate

A matchup only counts if A can actually engage B inside the prediction window: A's best weapon range
plus closing speed, against B's speed if B wants distance. This is what the futility release was
patching over in TaskForceAI - a fast hull fighters cannot catch. Carriers reuse the existing
`wingReach` / `decksInReach` / `nearestDeckDistance` helpers.

### Observation correction - this is the learning

Per-ship DPS correction, from a `DamageListener` per hull (follow DCR's structure):
- Track predicted vs actual cumulative damage per (attacker, target) pair.
- `correction = clamp(actual / predicted, 0.25, 4.0)`, smoothed (EMA) so one burst cannot swing it.
- Separate corrections for our output and theirs.
- **Confidence** scales with observed damage volume: low confidence leans on the static estimate,
  high confidence leans on observation.

Early in a fight the model runs on loadout guesses and will misjudge; late it runs on what actually
happened. Nothing is scripted - the ramp *is* the error shrinking, which is what decision 3 called
"largely for free".

### Local pressure, not duels

For each of our hulls S, over enemies E that pass the reach gate:
- `threat(S) = sum dps(E->S) * correction(E)` -> `TTD(S) = durability(S) / threat(S)`
- `TTK(S) = durability(bestTarget) / dps(S->bestTarget)`, our allies in reach contributing too
- `advantage(S) = TTD(S) / TTK(S)`

A hull that loses 1v1 but wins 3v1 reads correctly, which is the whole point of decision 1.
Durability is weighted by the *attacker's* damage mix - a shield-heavy hull facing kinetics is not
the same hull facing HE.

### Outputs

| signal | lever |
|---|---|
| `advantage` high | slide toward aggressive/reckless |
| `advantage` low | slide toward cautious/timid |
| `TTD` shorter than the window | `orderRetreat`, skipping the dwell |
| best `value killed / TTK` among reachable enemies | `INTERCEPT` target |
| wings full + short wing TTK + good fighter survival | `STRIKE` burst, then release |

Personality must be set from the **predicted** state one window ahead, not the current one: the
measured response lag is 5-10s, so reacting to a hull that is already dying is too late.

Carrier caveat from decision 1: a cruiser or capital carrier winning on its own guns must not be
dragged timid by depleted wings alone. Wing state feeds the *carrier's* contribution, not the hull's
own advantage.

### Risks

1. **Oscillation.** Probe v2 showed what flip-flopping costs. Dwell minimum plus hysteresis on the
   thresholds (slide up at a higher bar than it slides back down) is mandatory, not optional.
2. **Retreat feeding the admiral's full retreat.** It pulls out at
   `ourTotalStrength <= theirDeployedStrength * 1.5`; every hull we retreat lowers that. Watch it,
   and consider a cap on simultaneous retreats.
3. **Cost.** Pairwise over ~25 hulls a side is ~600 pairs; profiles must be cached and only the
   cheap terms (distance, flux, hull) recomputed per tick.
4. **Carriers barely shoot their INTERCEPT target** (8-32% aim). For a carrier-heavy fleet,
   INTERCEPT is mostly repositioning; killing things is the wings' job, via STRIKE.

### Build order

1. **Profiles + damage-type maths, logged only, no orders. IMPLEMENTED 2026-10-20.**
   `DraconisAdmiralAI` (setting `draconisAdmiralAI`, takes precedence over the TaskForce switch
   while both exist), `ShipProfile`, `ProfileCache`, `MatchupModel`, `DamageObserver`. Logs
   `DraconisAdmiral,row` per hull per ~5s decision: predicted vs observed in/out DPS, time to
   death, time to kill, advantage, threat and target counts, shield ratio, chosen target.
   Open approximations, each deliberate: wing DPS scaled by replacement rate at read time;
   beams' per-shot figure understates their armour penetration; observed *incoming* damage is a
   fleet-wide upper bound because per-pair tracking is deferred; the flux ceiling ignores shield
   draw and venting. Verify predictions against observed damage in a real battle.
2. **Observation supplies the absolute numbers, still no orders. IMPLEMENTED 2026-10-20.**
   `DamageObserver` now keeps a smoothed per-pair DPS (EMA, 15s time constant - raw 5s windows are
   far too spiky to trigger on, a bomber run lands in one and nothing in the next) and exposes
   `rateInto(victim, attackers)` / `rateFrom(attacker, victims)`. `DraconisAdmiralAI` logs, per
   hull: observed incoming and outgoing DPS, **observed** time-to-death
   (`durability / incoming`), observed time-to-kill on its focus, the predicted pair for contrast,
   a `predictedOutRank`, and a confidence. Plus a `DraconisAdmiral,target` line per enemy per
   decision with its durability, the DPS our fleet is landing on it, and the resulting real TTK.

   **Confidence** ramps 0 to 1 over 20s of contact, counted per hull from when it first had either
   a threat or a reachable target. Below 1 the observed seconds are not yet worth acting on - which
   is the mechanism that should make the admiral look hesitant early and decisive later, with
   nothing scripted.

   Success criterion for this step is no longer "the prediction error shrinks" (step 1 settled that
   the prediction scale is unusable). It is: **observed TTD and TTK are plausible and stable enough
   to trigger on, and confidence ramps over a sensible span.** -1 in either column means no damage
   has been observed on that pair yet, which is information, not an error.
3. **Personality slide, the first step that issues anything. IMPLEMENTED 2026-10-20.**
   `PersonalitySlide` holds per-hull step, dwell and the write to `personalityOverride`;
   `DraconisAdmiralAI.desiredStep` scores where a hull should sit. Gated on
   `draconisAdmiralActs` so observation-only remains available for A/B without a rebuild.

   Scoring, observation first:
   - Both `ttdObserved` and `ttkObserved` available -> the **race**, `ttd / ttk`. >=1.3 aggressive,
     >=2.6 reckless, <=0.8 cautious, <=0.4 timid. Asymmetric thresholds are the hysteresis.
   - Not meaningfully threatened but has a reachable target -> aggressive.
   - `ttdObserved < 25s` caps at cautious whatever the race says; `> 90s` floors at steady.
   - **Confidence < 1 clamps to +/-1 step of steady.** Hesitant early and decisive later, out of
     data availability rather than a scripted ramp.
   - A carrier under 0.4 replacement rate is **capped** at steady, not pushed down - decision 1's
     caveat, since a cruiser or capital carrier can still be winning on its own guns.
   - `ttdHull < 12s` is the emergency: straight to timid, dwell ignored.

   One step per change, 15s minimum dwell, baseline steady (faction aggression 3). No
   `orderRetreat` yet - one lever at a time, so a measured change can be attributed. A
   `DraconisAdmiral,fleet` line per decision carries the step spread and `resets`, which must stay
   0 or the override is being cleared by something else.
4. `INTERCEPT` target from the model. Measure.
5. `STRIKE` bursts and the fighter-survival signal. Measure.

Steps 1-2 produce the "does it learn" evidence; 3-5 are the behaviour, each measured alone.

## Replacement, not a third controller (author decision 2026-10-20)

**`DraconisAdmiralAI` takes `TaskForceAI`'s slot and `TaskForceAI` goes.** Legacy
`CarrierDoctrineAI` stays: it is on par with TaskForce on results and carries more features worth
keeping. So the settings switch keeps meaning "new vs legacy", never three ways.

Wiring as it stands: `XLII_FortySecond` (built-in hullmod) -> `CarrierDoctrinePluginResolver`
(reflection override hook for a harness mod, leave alone) -> `CarrierDoctrinePlugin`, which picks a
`DoctrineController` on `draconisCarrierDoctrineTaskForce`. Rename that key's *meaning* only; the
id can stay so existing settings files keep working, or be renamed with the old one honoured.

### Salvage from `TaskForceAI` before deleting it

| keep | why |
|---|---|
| `findGateFailure` | FortySecond FP majority + carrier-centric gate. Already correct, already measured. Needed verbatim. |
| `updateDeckReadiness` + `regrouping` | Wave discipline: holds a depleted deck's wings so they re-form instead of trickling in. Hysteretic on `getSharedFighterReplacementRate`, touches no assignment slot. Directly relevant to the fighter-survival signal in decision 4. |
| `ownFighterReach`, `getEnemyLongestNonMissileRange` | The reach gate needs both. Note the first returns the *minimum* wing range across carriers. |
| `wingReach` / `decksInReach` / `nearestDeckDistance` | Reach gate for carriers. |
| `pickStrikeTarget`, `scoreStrikeCandidate` | Starting point for target value, though the matchup model replaces the scoring itself. Keep the futility release and speed penalty as *measurements*, not as code - the model subsumes both. |
| `TaskForceBattleLog`, `TaskForceDebugOverlay` | The instrumentation every finding in this file rests on. Carry forward and rename. |
| `localForceRatio` | Superseded by local pressure, but read it first - it is the same idea done cheaply. |
| `message`, `isOffMap`, `centerOf`, `shipsOf`, `toShips` | Small, already right. |

Delete with the class: the formation layer (`updateFormation`, `holdPosition`, `drop`, `countOn`,
`resolveBattlelineAdvanceFraction`, the bucket/anchor geometry) and the carrier/line/picket
assignment fields. That layer is the measured-worse approach and must not survive the move.

`DoctrineController`'s javadoc says "exists only while both implementations are live" - still true,
just with a different pair.

### Step 1 first run - the output prediction does not work (n=1, 303s, 6 hulls, all carriers)

| measure | result | reading |
|---|---|---|
| predicted / observed output, per 5s window | median **26x**, p10 3.4, p90 496 | over-predicts by orders of magnitude |
| correlation of the two (log space) | **r = 0.21** | essentially unrelated, so no single factor fixes it |
| predicted / observed incoming | median 3.4x | closer, but measured against a fleet-wide upper bound |
| time-to-kill | median **0.9s**, min 0.3 | unusable as seconds |
| time-to-death | median 25.7s, range 2-646 | plausible |
| threat / target counts | 0-11, well spread | reach gate behaving |
| `advantage` | **NaN on 168 of 289** engaged rows | inf/inf bug, fixed |

**What this means.** The structure is sound - the reach gate discriminates, time-to-death is
believable, the cost is fine - but **paper DPS is not a predictor of damage actually dealt**, least
of all for carriers. A wing in transit deals nothing and then a bomber run deals a burst, so output
in any given 5s window is near-unrelated to the loadout's DPS. r=0.21 is the important number: a
calibration constant cannot rescue a prediction that does not correlate.

It also kills the plan's `clamp(actual/predicted, 0.25, 4.0)` correction: the observed error spans
3x to 500x, far outside that range.

**Two mistakes in the validation itself**, both fixed before concluding anything further:
1. Predicted output was computed against the *chosen* target while observed output counted damage
   to *everything*. Now predicted sums over every reachable enemy.
2. Observed incoming was a fleet-wide total, not per-victim. `DamageObserver` now keys by
   `attacker>victim`, which was the deferred approximation that turned out to be load-bearing.
   A per-30s `DraconisAdmiral,cumulative` line now reports whole-battle predicted vs observed,
   because cumulative totals are the right granularity for judging the model.

**The fork this sets up.** If cumulative prediction also fails to correlate, predicted DPS cannot be
the model's basis, and the design should inverts: **observation primary, loadout only as a prior for
the opening ~30s.** That is arguably closer to the brief anyway - the admiral would be learning the
matchups rather than calculating them - but it is a real change to the agreed shape and needs
sign-off.

### Step 1 second run - one weapon's NaN poisoned the fleet; cumulative ranking looks usable

`predictedOut=NaN` on every cumulative line. Cause: a weapon reporting a non-finite
`getDamagePerShot()` / `getSustainedDps()`, which makes the armour curve compute
`Infinity / Infinity` = NaN, and one NaN then propagates through every sum on both sides. 284 of 383
rows were affected. Guarded in `ShipProfile.finite()` (zeroes the stat, warns once per weapon id so
the culprit is named) and in `MatchupModel` (non-finite hit strength = full penetration).

From the 99 surviving rows, 4 hulls:

| measure | result |
|---|---|
| per-window predicted/observed | median 42.5, log-r **0.20** - unchanged, per-window is noise |
| cumulative per-hull ratio | 7.8 / 51.4 / 61.3 / 63.3 (fleet 48.1) |
| cross-hull correlation of cumulative totals | **r = 0.90** |

**Suggestive, not established** (n=4 hulls, and r is carried largely by the biggest hull being
biggest in both). But it separates the two failures cleanly: the model cannot say *when* damage
happens, and its absolute scale is ~48x out, yet it may rank *which hull does more damage*
correctly. That is option B - prediction as a ranking, never as seconds - with observation
supplying the scale.

Needs a clean run with the guard in place before the fork is decided.

### Step 1 third run - FORK RESOLVED: the model ranks well and estimates badly (8 hulls, 167s, clean)

No NaN rows. Both culprits named by the new warning: **`XLII_flarelauncher` and
`XLII_halberd_fighter` report `getSustainedDps() = Infinity`** - both have `chargeup 0`,
`chargedown 0`, `burst size 1`, and no refire delay, the flare launcher with `ammo/sec 0` and the
fighter weapon with `ammo 1`. Worth fixing in `weapon_data.csv` independently of this system; the
refit screen's DPS readout is presumably also affected.

| | result |
|---|---|
| predicted rank vs observed rank, 8 hulls | **1->1, 2->3, 3->2, 4->4, 5->6, 6->5, 7->7, 8->8** - every hull within one place |
| cross-hull correlation, cumulative | r = 0.74 raw, **0.87 log** |
| absolute output scale | fleet **184x** over, per-hull 69x to 668x |
| absolute incoming scale (now per-victim) | **7x to 99x** over, median ~17x |

**The model is a good ranker and a useless estimator.** Ordering within one place across eight
hulls is strong; the absolute numbers are out by one to three orders of magnitude, and the spread
between hulls (10x) means no single calibration fixes them.

**This biases `advantage` in a specific direction**, which matters: our output is over-predicted
~184x while incoming threat is over-predicted only ~17x, so `TTD / TTK` systematically reads
"we are winning". The first run's 120 rows at `advantage >= 1` against 1 row below was that bias,
not optimism about the fleet.

### Agreed architecture: prediction ranks, observation scales

1. **Prediction is used for ordering only** - which target is worth hitting, which of our hulls is
   strongest or weakest, `advantage` as a percentile within the current battle rather than a ratio
   of two mis-scaled seconds.
2. **Observation supplies every absolute number.** Real time-to-death is
   `durability / observed incoming DPS`, which needs no prediction and is available within seconds
   of contact. Real time-to-kill on a target is its durability over the damage our fleet is
   actually landing on it. Both come straight from `DamageObserver`'s per-pair totals.
3. **That is the learning curve, honestly.** At first contact there is no observation, so the
   admiral has ranks only and behaves conservatively. As damage accumulates it gains real seconds
   and starts timing its commitments. Nothing is scripted and nothing is faked.

Consequence for the brief: "pull damaged ships before the player finishes them" keys on **observed**
incoming DPS, not a predicted time-to-death. It therefore works from the first exchange rather than
from a loadout guess, and gets sharper as the fight goes on - which is the behaviour the author
asked for.

### Step 2 first run - confidence works, observed seconds need two fixes (7 hulls, 289s)

| check | result | verdict |
|---|---|---|
| confidence reaches 1 | t = 21, 21, 21, 31, 35, 50s per hull | **working as designed** |
| observed TTD plausible | median 163s, but p90 2381s and **max 350,935s** | absurd tails |
| observed TTK plausible | median 279s, **max 4.3M** | same |
| observed TTD stable | median **40%** change between decisions (predicted: 10%) | too jumpy to trigger on |
| target ordering | TTK 86s -> hull 0.18; 419 -> 0.30; 1422 -> 0.60; 1617 -> 0.82; no damage -> 1.00 | **ordering is sound** |

**The tails have one cause**: an EMA decaying towards zero sits in the denominator, so a hull nobody
is shooting reports a five-figure time-to-death. Fixed with a threat horizon - anything that could
not kill the hull inside 300s now reads -1, "not under meaningful threat", which is a usable answer
where 350,000 is not.

**The noise is the real problem.** 40% swings every 5s, four times noisier than the prediction it
replaced. Smoothing harder would just add lag. So a second, better signal was added rather than
tuning the first: **hull-loss time-to-death**, `hullLevel / observed hull-loss rate`. Hull level only
ever falls, so it can be averaged over 20s without losing responsiveness, and "before the player can
finish them" is literally a statement about hull trajectory. It reads -1 until a hull starts losing
hull, which is correct - armour soaks first. Both are now logged side by side (`ttdObserved` vs
`ttdHull`) so the next run can show which is stable enough to act on.

**Cold start confirmed**: the one enemy that died had `ttkObserved = -1` at first sighting and died
101s later. There is no observation at first contact, which is what confidence exists to express.

Note `median` is a poor statistic for a burst process - one enemy fell to 0.07 hull on a median
observed 1 DPS, because the damage that killed it landed in the last few windows. Target scoring
should read a recent peak, not a median.

### Step 2 second run, at 1x game speed - both signals are needed, for different jobs (9 hulls, 289s)

Earlier runs were at 2-6x game speed. The tick maths is all in game-time so the two are broadly
comparable, but high speed means fewer samples per game-second and measurably more noise.
**Measurement runs should be 1x from now on.**

| | available | median | min | stability (median change per decision) |
|---|---|---|---|---|
| `ttdObserved` (durability / incoming DPS) | **58%** of rows | 96.7s | 12.3s | 0.36 |
| `ttdHull` (hull level / hull-loss rate) | 20% of rows | 133.8s | **2.4s** | 0.29 |
| `ttdPredicted` (for contrast) | ~100% | - | - | 0.15 |
| `ttkObserved` | 41% | 52.3s | 21.1s | - |

No absurd tails anywhere (max 294.5s), so the threat horizon fixed that by construction.

**The decisive finding is the minimums.** Per hull, `ttdHull` bottoms out at 2.4-8.7s while
`ttdObserved` bottoms out at 12-61s. The personality lever needs 5-10s to take effect, so a warning
with 2.4s left **cannot be acted on**. `ttdHull` only fires once a hull is already being eaten -
it is a confirmation, not a warning. It is also available on only a fifth of rows, because armour
soaks first.

**So both are kept, with different jobs:**
- **`ttdObserved` is the early warning** that drives the slide: available on 58% of rows, 12-60s of
  runway, noisy at 36% - which is what the dwell and hysteresis in decision 2 exist to absorb.
- **`ttdHull` is the emergency override**: when it reads under ~10s the hull is dying now, so skip
  the dwell and retreat, exactly the exception decision 2 already allows for.

Neither replaces the other, and the earlier framing of this as "which one to trigger on" was the
wrong question.

### Step 3 first run - the slide works, outcome is the best yet (n=1, 1x, 8 hulls, 217s)

**WIN, exchange ratio 39.17.** 25 of 26 hulls survived, the enemy's 235 deployed DP was wiped to 0,
eight hulls still on the field. Against a baseline of 75% wins and a ~1.7 median this is far outside
anything recorded, but **n=1 and the baseline itself swung 0.49 to 5.95**, so it is not yet a result.
TaskForceAI's best ever was 2.50 in one run of four.

Mechanism checks:

| check | result |
|---|---|
| `resets` | **0** all battle - nothing clears the override |
| dwell holding | min change gap **15s**, median 29s, across the 7 uniquely-named hulls |
| emergency path | never fired - consistent with 25/26 hulls surviving |
| step spread | mostly STEADY/AGGRESSIVE; CAUTIOUS 3 rows, TIMID and RECKLESS **never applied** |
| desired == applied | 85% (the rest is one-step-per-change plus dwell lag) |

**An analysis trap, not a code bug:** two hulls were both named `SIM Redoubtable`, and grouping the
log by name reported "27 changes, min gap 0s" for them - two hulls' sequences interleaved. The code
keys by identity and was always correct. **The row log now carries `ship.getId()`**, because this is
the third time this project has been bitten by duplicate SIM names.

**A real design flaw, fixed:** 39% of step changes coincided with `ttdObserved` crossing the -1
threat-horizon sentinel, making the choice bistable at the boundary - a trickle of damage flipped a
hull from AGGRESSIVE back to STEADY and out again. The "unthreatened and has a target" branch now
requires the quiet to have lasted `QUIET_SECONDS = 10f`, which is hysteresis on the sentinel itself,
consistent with the rest of the design.

**Asymmetric dwell (author decision, implemented).** TIMID and RECKLESS were desired 5 and 12 times
but never reached: one step per change plus a 15s dwell means 30s of *sustained* desire to travel
two steps. Now `DWELL_DOWN = 6s` and `DWELL_UP = 15s` - cheap to pull back, expensive to commit.
Steady to timid takes 12s instead of 30s, and oscillation stays bounded because returning upward
always costs the full dwell, so a hull cannot flip-flop faster than once per 15s in the direction
that gets hulls killed. RECKLESS remains hard to reach by design: it needs 30s of sustained
advantage, which is the commitment it represents.

### Step 3 with asymmetric dwell - n=3 acting, 3 wins (1x)

| run | outcome | ratio | our DP | enemy DP | hulls |
|---|---|---|---|---|---|
| 221422 | WIN | **39.17** | 237 -> 231 | 235 -> **0** | 26 -> 25 |
| 222328 | WIN | **16.93** | 237 -> 223 | 237 -> **0** | 25 -> 24 |
| 222743 | WIN | **3.20** | 235 -> 161 | 237 -> **0** | 23 -> 21 |

Three wins from three, the enemy wiped to 0 DP every time, and 1-2 hulls lost per battle. Median
ratio **16.93** against the baseline's ~1.7, and 3/3 against its 75%. The two observation-only runs
earlier in the same session lost at 0.18 and 0.08.

Mechanism, both new runs:

| check | result |
|---|---|
| `resets` | **0** |
| UP move gaps | min **15s**, median 18-19s - full dwell always paid |
| DOWN move gaps | min 6s (rA), min 4s (rB) - the 4s is the one emergency, which ignores dwell by design |
| TIMID applied | **17 rows** (never, before the change) |
| CAUTIOUS / RECKLESS applied | 31 / 10 rows - both ends now reachable |
| emergency path | fired once, on `SIM All Under Heaven` |
| who went cautious | hulls at `ttdObserved` 22-61s, the most endangered at 22s with `ttdHull` 34s |

The asymmetric dwell did exactly what it was meant to: both ends of the slide are reachable, UP
still costs the full 15s, and nothing oscillates.

**Caveats, stated plainly.** n=3. The baseline swings 0.49-5.95 on its own. The two
observation-only losses are far worse than the formal n=4 baseline's 75% winrate, so this session's
conditions are not the same as the one that baseline was measured in - they are not a clean control.
Every run still has 17 hulls stuck in reserve (the SIM bug), and durations vary 217-643s.
**A fresh baseline under current conditions is the honest comparison and has not been run.**

### Fresh baseline under current conditions, then the comparison

`draconisAdmiralActs: false`, three installs - one was a 9s abort, so **n=2 usable**. Verified a
real control: every fleet line read `STEADY=6` with no slide activity.

| config | run | outcome | ratio | hulls |
|---|---|---|---|---|
| baseline | 224212 | LOSS | 0.15 | 24 -> 17 (all deployed lost) |
| baseline | 224623 | WIN | 5.71 | 25 -> 23 |
| baseline (step 2 runs, same code minus the slide) | 215459 | LOSS | 0.18 | 24 -> 17 |
| baseline (same) | 220027 | LOSS | 0.08 | 27 -> 17 |
| **acting** | 222743 | **WIN** | **3.20** | 23 -> 21 |
| **acting** | 222328 | **WIN** | **16.93** | 25 -> 24 |
| **acting** | 221422 | **WIN** | **39.17** | 26 -> 25 |

**Observation-only: 1 win from 4, median ratio 0.165. Acting: 3 wins from 3, median 16.93.**
Taking only the two deliberate baseline runs it is still 1/2 and a median of 2.93 against 3/3 and
16.93. The enemy was wiped to 0 DP in all three acting runs and in one of four baselines.

**The acceptance criterion from `carrier-doctrine-rewrite.md` is met on every reading of the data**:
"beat the baseline median exchange ratio" and ">70% winrate". This is the first configuration in
the project's history to do so - TaskForceAI's best was 1 win in 4 with a 0.28 median, and the
legacy controller's record was 1 win in 7.

Still true: n=3 against n=2-4, and the baseline's own variance is wide. More runs would tighten it.
But the direction is no longer in question, and the margin is roughly two orders of magnitude on
the median rather than the ~1.8x that separated earlier configurations.

### What this means for steps 4 and 5

The slide alone clears the bar. `INTERCEPT` focus and `STRIKE` bursts are **not justified yet** -
each would have to beat *this*, not the baseline, and the project's whole history is of layers that
improved on their predecessor while remaining worse than doing less. They should be attempted one
at a time, n>=3, and dropped if they do not beat the slide-only median.

Remaining work, in order:
1. More runs of slide-only to tighten n, including a campaign battle rather than only SIM.
2. Delete `TaskForceAI` and collapse the settings switch to new-vs-legacy, per the replacement
   decision. Salvage list is in this file.
3. Only then consider step 4.

### TaskForceAI deleted (2026-10-21)

Done per the replacement decision. Two author decisions taken at the point of porting:

- **Gate: FortySecond FP majority only, non-Draconis hulls skipped.** TaskForce switched itself off
  unless FortySecond held the majority, every hull was Draconis-family, and >=25% of FP was on
  flight decks. The admiral is general, so the carrier-centric requirement is gone, and an allied
  non-Draconis hull no longer disables everything - it is simply never steered. Hulls with either
  `XLII_fortysecond` or `XLII_draconishull` are steered. When the gate closes, every steered hull
  is released: `PersonalitySlide.release` clears the override to null (back to its own officer,
  not to steady) and any regrouping deck has `setPullBackFighters(false)`.
- **Switch: `draconisAdmiralAI`** - true is the admiral, false is legacy.
  `draconisCarrierDoctrineTaskForce` is removed.

Ported into `DraconisAdmiralAI`: the majority check (`updateGate`, logged on change) and
`updateDeckReadiness` verbatim in behaviour (FRR 0.40 / 0.75 hysteresis, at most half the decks at
once), now run on the admiral's own ~5s decision tick and restricted to steered carriers. The fleet
log line gained `gate=` and `regrouping=`.

Deleted: `TaskForceAI`, `TaskForceDebugOverlay`, `PersonalityProbe`, `InterceptProbe`, and the
`draconisPersonalityProbe` / `draconisInterceptProbe` keys. The probe results stay in this file.

`TaskForceBattleLog` lost everything only `TaskForceAI` fed it: the full `tick(...)`, the
`minimal` flag (every remaining caller passed true), the formation fields, the always-empty
attrition block and the header-only CSV. The RESULT line keeps `ctrl outcome dur ourDP enemyDP
ratio ourHulls enemyHulls ourField enemyField survivors` and drops `onStation onLine onPicket
carriersWereLine standoff lineDist cp comp` - those printed zeros on every admiral run, which read
as measurements. No `.csv.data` file is written any more. The class keeps its name and the
`draconis_tf_battle_` prefix so existing records and scripts still match; renaming it is a
cosmetic follow-up, not done.

### Replacement-rate floor raised to 50% (author decision, 2026-10-21)

`DECK_REGROUP_FRR_LOW` 0.40 -> 0.50: a deck starts pulling its wings back to re-form at 50%
replacement rate, still releasing at 0.75. `CARRIER_REBUILD_FRR` (the slide's cap at steady for a
rebuilding carrier) now **references** `DECK_REGROUP_FRR_LOW` instead of repeating the number, so
the two cannot drift apart again - between 0.40 and 0.50 they briefly disagreed, which would have
let the slide push a carrier forward while its own wings were held back. Still a cap, not a push
down, so a cruiser or capital carrier winning on its guns is not dragged timid. Untested in battle.

### Per-deck regroup logging (2026-10-21)

First run with the 50% floor (INCONCLUSIVE, ratio 5.29, gate OPEN 158/158 FP, `resets=0`, all five
steps used) showed `regrouping=2-3` from t~110s to the end - for that fleet, the half-the-decks cap -
but the fleet line only gives a count, so whether half the air group sat out for 150s straight or
cycled through could not be told. Now each deck logs
`DraconisAdmiral,regroup,t,ship,id,phase,replacementRate,seconds,reason`: a `start` (reason
`depleted`) and an `end` with the seconds spent and why - `recovered` (back past 0.75), `released`
(no longer steered, e.g. the gate closed) or `lost` (dead or hulked). A `start` with no matching
`end` was still regrouping when the log stopped.

Separately found in that run's log, not part of this system: `XLII_falconet_charge.proj` has a
`PROXIMITY_FUSE` behaviorSpec with no `"range"`, and vanilla `ProximityFuseAI` threw
`JSONException: JSONObject["range"] not found` 132 times in one battle. Introduced in the
"Reworked Falconet" commit; left for the author to pick a value.

### First regroup-logged run - the 0.50 / 0.75 band is a trap (LOSS 0.13, n=1)

| deck | start | FRR at start | end | FRR at end | held for | reason |
|---|---|---|---|---|---|---|
| Dark Was the Night | t=103 | 0.49 | t=342 | 0.67 | **239s** | lost |
| Tharsis | t=116 | 0.47 | - | - | **~335s+** | lost, after t=450 (unlogged, see below) |
| Swift Justice | t=127 | 0.49 | t=397 | 0.60 | **270s** | lost |

**No deck ever recovered.** All three entered at 0.47-0.49, just under the new floor, and died still
holding their wings back. While pulled back, replacement rate climbed only ~0.02-0.08 per minute,
so the 0.75 release was several minutes away at best. From t~133 to t~313, three decks sat out
continuously, `regrouping=3`, and because `CARRIER_REBUILD_FRR` now equals the floor, those same
carriers were also capped at steady. Half the air group and its hulls were benched for the middle
of the fight.

**It cannot be blamed for the loss on its own**: n=1, and the enemy peaked at 45 hulls against our
25 for the same ~235 DP - a different, swarm-heavy composition from every earlier run. But the
trap is a real mechanism fault independent of the outcome: the band has an exit nobody can reach.

The release condition is the mistake, not the floor. Replacement rate is a slow-regenerating
resource; "the wave has re-formed" is about fighters being back in the wing, which is what the
feature was for. `FighterWingSpecAPI.getNumFighters()` gives the full complement to check against.

Logging gap fixed: a deck that dies as the last hull on the field logged no `end`, because the
decision tick returns early once our side is empty and skipped the regroup bookkeeping.

### Regroup release reworked (author decision, 2026-10-21)

- **Release** when every live wing is back to its full complement (`reformed`,
  `wing.getWingMembers().size() >= wing.getSpec().getNumFighters()`, destroyed wings ignored), or
  after `DECK_REGROUP_MAX_SECONDS = 45` (`timeout`). `DECK_REGROUP_FRR_HIGH = 0.75` is removed.
- **Cooldown** `DECK_REGROUP_COOLDOWN_SECONDS = 45` after a release, added alongside and flagged to
  the author: replacement rate is usually still under the 0.50 floor at release, so without it a
  deck is pulled straight back on the next decision and the re-formed wave never fights.
- **Steady cap tied to the regroup**, not to replacement rate: `regrouping.containsKey(ship)`.
  `CARRIER_REBUILD_FRR` is removed. A released deck can press again even while its rate is low.

**Unverified, check first on the next run:** whether fighters that have landed in the bay still
count in `getWingMembers()`. If they do not, a pulled-back wing reads as short and `reformed` can
never fire - every regroup would end `timeout`, which the reason column will show directly.

### Wave discipline removed - reverted to the winning setup (author decision, 2026-10-21)

Run with the reworked release: the mechanism worked (`reformed` fired once, Cascadia 19s at FRR
1.00, so bay-docked fighters *do* count as wing members; three `timeout`s at 47-50s; no re-entry
inside the cooldown). But replacement rate **fell** while pulled back - Punic 0.48 -> 0.30,
Bellicose 0.35 -> 0.30 - because re-forming a wing spends replacement rate on each fighter it
replaces. So a regroup can only buy concentration, never replacement rate back, which is also why
the original FRR-0.75 release was unreachable. Outcome LOSS 0.14.

| admiral config | runs |
|---|---|
| slide only, carrier steady cap at FRR < 0.40 | **WIN 39.17, WIN 16.93, WIN 3.20** |
| + wave discipline (any release rule), floor 0.50 | INCONCLUSIVE 5.29, LOSS 0.13, LOSS 0.14 |
| baseline, observe-only | LOSS 0.15, WIN 5.71, LOSS 0.18, LOSS 0.08 |

Nothing else about the admiral's behaviour differed between the first two rows (gate open
throughout, all hulls FortySecond, battle-log changes are not behavioural). n is small and enemy
composition varied, so this is a correlation, but it is the project's recurring pattern - a
reasonable-looking layer that lowers the result - and wave discipline was never measured as a
benefit, not even under TaskForce.

**Reverted to exactly the winning decision logic**: `desiredStep` is byte-identical to commit
11cb1d3, `CARRIER_REBUILD_FRR` is back to 0.4 on replacement rate, and nothing in the admiral calls
`setPullBackFighters`. Kept from the TaskForce-deletion work, since they are inert for an
all-FortySecond fleet: the majority gate, Draconis-only steering, and `PersonalitySlide.release`.
The removed regroup code is not in any commit; `updateDeckReadiness` survives in 11cb1d3's
`TaskForceAI.java` and this file describes the rest.

**Next: 2-3 runs at 1x.** Wins returning confirms wave discipline as the cause and it stays out.
If they do not, the first three wins were partly luck, which also needs knowing.

### Slide-only re-measured after the revert (n=4 more, 1x)

All four confirmed as the reverted build (no `regrouping=` column), gate open, `resets=0`.

| admiral config | runs | wins | median ratio |
|---|---|---|---|
| slide only, first set | WIN 39.17, WIN 16.93, WIN 3.20 | 3/3 | 16.93 |
| slide only, after revert | WIN 3.87, LOSS 0.05, WIN 5.67, INCONCLUSIVE 5.74 | 2/4 + 1 near-win | 4.77 |
| + wave discipline | INCONCLUSIVE 5.29, LOSS 0.13, LOSS 0.14 | 0/3 | 0.14 |
| baseline, observe-only | LOSS 0.15, WIN 5.71, LOSS 0.18, LOSS 0.08 | 1/4 | 0.17 |

**Slide only over all seven: 5 wins, 1 loss, 1 inconclusive (enemy 240 -> 45 DP when stopped),
median 5.67** against the baseline's 0.17 and 1/4. The first set's 39 and 17 were the lucky end;
~4-6 is the realistic central result. Wave discipline's median sits at baseline level, so it stays
out.

**The loss shows a first-contact over-commit.** 7 of 8 hulls were AGGRESSIVE by t=31; hulls then
died steadily (8 -> 1 by t=192) while enemies only went 8 -> 6-7. TIMID never applied, the emergency
fired 4 times, too late. Cause: a hull not yet hit has no observed incoming damage, so after 10s of
"quiet" it reads as "safe with a target" and goes aggressive - **absence of data was being treated
as safety**. The winning runs did the same charge (9/9 AGGRESSIVE at t=27 in the 39.17 run), so this
is one high-variance behaviour, not a separate failure mode: it wins big when the opening exchange
favours us and is a rout when it does not.

### Committed, then the first-contact fix (2026-10-21)

Commit `c974775` "Remove TaskForceAI and the doctrine probes" - the slide-only state measured above,
with the TaskForce deletion. Author's format, no co-author trailer (author instruction: none on
this repo's commits).

**Diagnosis confirmed before fixing.** In the 0.05 loss all 8 hulls first went aggressive through
the "unthreatened, has a target" branch, at t=17-31, confidence 0.22-0.87, with `ttdObserved` and
`ttkObserved` both -1 - no damage seen in either direction. Not the race branch.

**Fix:** that branch now also requires `confidence >= 1f` (20s of contact). Before that, a hull
with no observations stays at steady from this branch. The race branch is untouched: it needs real
observed damage both ways, so it is evidence, not absence of it. Uncommitted; measure n>=3 against
slide-only's median 5.67 and 5/7.

### The opening 30 seconds decide the battle (author observation, confirmed across 15 runs)

Author: "the big win/loss condition came down to whose fighters got good first picks at the start
of the match". Tested by taking, per battle, our observed damage dealt over damage taken
(`obsOutgoingDps` / `obsIncomingDps` summed over our hulls, fighters credited to carriers both as
attacker and victim) in windows after first contact:

| | good result (WIN, or INCONCLUSIVE ratio > 1), n=8 | bad result (LOSS, or ratio <= 1), n=7 |
|---|---|---|
| median dealt/taken, first **30s** | **1.42** | **0.70** |
| median, first 60s | 0.91 | 0.88 |
| median, first 90s | 1.03 | 0.95 |

A split at ~1.07 on the 30s ratio sorts **13 of 15** battles correctly. By 60s the two groups are
indistinguishable. Since carriers stand off at contact, the first 30s is overwhelmingly the
fighter exchange - exactly what the author saw. The one clear counter-example is 185848: the worst
opening recorded (0.16) and still a WIN at 3.87, under slide-only.

**What this means:**
1. **The SIM mirror test mostly measures a coin flip at t~10-40s.** The slide cannot act on it: it
   needs 5-10s to take effect and confidence ramps over 20s, so by the time it is decisive the
   opening is already settled. Small-n win/loss comparisons between configs are dominated by this.
2. **The first-contact fix made the opening worse, not better** - 0 for 3 (LOSS 0.31, INCONCLUSIVE
   0.00 with 187 DP lost for none, LOSS 0.15), openings 0.66 / 0.53 / 1.05. Plausible mechanism:
   holding carriers at steady during the opening sets their wings' assault/escort split to 50/50
   (wiki), where the aggressive carriers in the slide-only runs were sending ~90% to assault at
   exactly the moment that decides the battle.
3. **The lever that matters is the opening air engagement**, i.e. what the first wave targets.
   That is step 5 territory (STRIKE bursts on a model-chosen target), now with a much clearer
   justification than when it was planned.
4. **Measurement should condition on the opening.** Log the 30s opening ratio per battle, and judge
   a config by how it does *given* its opening, not by raw win counts.

### First-contact fix reverted; opening logged; what a good first pick is (2026-10-21)

Fix reverted with `git checkout` - the file is back to `c974775`. New log line, once per battle at
the first decision 30s or more after contact (contact = first decision with any of our hulls
under a threat):
`DraconisAdmiral,opening,contactAt=..,seconds=30,ratio=..,dealt=..,taken=..` - the same
computation as the 15-battle analysis, so new runs line up with it.

**Author, on what a good first pick looked like - two kinds:**
- **(A) Offensive: taking out a cruiser or capital ship** in the opening.
- **(B) Defensive: wings close enough to fend off the enemy's fighters and bombers.**

Both map onto levers already measured:
- (A) = carriers aggressive/reckless (wiki: 90-95% of wings to assault; probe v2: wing assault
  fraction 0.10-0.42 reckless) plus a carrier `STRIKE` on the chosen hull (~35% of wing-ticks
  steered, TaskForce measurement). Target choice can use the matchup prediction, which ranks well.
- (B) = carriers cautious/timid (wiki: 90-95% to escort; probe v2: wing assault fraction 0.00-0.11
  timid, i.e. the wings stay home). No new lever needed.

**The constraint that shapes the design:** the opening is decided at t~10-40s and the personality
lever needs 5-10s, so the choice has to be made **before contact**, during the approach. There is
no observation yet, so it must come from prediction - which is exactly where prediction is allowed,
as an ordering: is there a cruiser/capital our opening wave can reach and kill, and how much strike
craft does the enemy bring against us.

### Opening plan (step 5 in revised form) - implemented, untested (2026-10-21)

Author decisions: **one posture for the whole air group**, chosen from strike-craft numbers -
**enemy craft >= ours: DEFEND** (wings stay with their host carriers so carrier PD helps),
**fewer: STRIKE**. **Hands back to the slide after the opening.**

`OpeningPlan`, wired into `DraconisAdmiralAI`:
- **Craft count**: full complement from the loadout (`getFittedWings` -> `getFighterWingSpec` ->
  `getNumFighters`), since unlaunched wings are not ships yet. Ours = steered Draconis carriers.
  Theirs = every **deployed** enemy hull, spotted or not (`enemiesDeployed`, a new list beside the
  awareness-filtered `theirs`) - the same composition the deployment screen shows. Reserves excluded.
- **DEFEND** = carriers `CAUTIOUS` (~90% escort). **STRIKE** = carriers `AGGRESSIVE` (~90% assault;
  not reckless, so the carrier hull keeps its own judgement) plus a carrier `STRIKE` on the enemy
  cruiser/capital with the lowest predicted time-to-kill from all our carriers together - an
  ordering only. Retargets if the target dies inside the opening.
- **Timing**: re-chosen every decision on approach, locked at contact, held until
  `HOLD_SECONDS = 40` after contact, then the STRIKE is removed and carriers return to the slide.
- **Applied immediately** via the new `PersonalitySlide.set`, bypassing dwell and the one-step rule;
  otherwise the first step would not be allowed until t~15s, after contact. Dwell restarts from it.
- **Emergency outranks posture**: a carrier hitting `ttdHull < 12s` is excused for the rest of the
  opening and goes timid as before. Non-carrier hulls stay on the slide throughout.
- STRIKE re-checked **every frame**, looked up live with `getAssignmentInfoForTarget` and recreated
  if the admiral's search-and-destroy cancelled it - both lessons from probe 3.
- Logs: `DraconisAdmiral,posture,t=..,posture=..,ourCraft=..,enemyCraft=..,target=..,state=`
  on change (planning / locked / ended), and the `opening` line now ends with the posture,
  craft counts, target and `strikeHolders` - the most hulls seen holding the STRIKE.

**Watch for**: `strikeHolders` above the carrier count would mean the task manager is pulling
non-carrier hulls onto the target as well, the way INTERCEPT spread in probe 3. Not necessarily
bad - but it is a lever this design did not intend to pull.

### Opening plan, first series (n=4, 1x) - mechanism works, threshold was too sharp

| posture | craft ours vs theirs | opening ratio | result |
|---|---|---|---|
| DEFEND | 58 vs 60 | 3.26 | WIN 17.00 |
| STRIKE | 56 vs 54 | 0.23 | LOSS 0.00 (no kills) |
| DEFEND | 58 vs 66 | 0.32 | LOSS 0.07 |
| DEFEND | 53 vs 63 | 0.57 | WIN 1.79 |

Mechanism verified: every carrier held CAUTIOUS (DEFEND) or AGGRESSIVE (STRIKE) from contact for the
full 40s, then ended on schedule; non-carriers stayed on the slide; the emergency excused two
carriers to TIMID. **The STRIKE did not spread**: `strikeHolders=8` against 8 carriers.

The problem was the decision rule. Craft counts were within 3-20% in every battle, the norm for
these near-mirror SIM fights, and the one STRIKE fired on a 2-craft margin - effectively parity -
for the worst opening of the four. That matches the author's own reasoning: at parity, committing
~90% of wings to a capital strips the carriers of escorts against an equal air group. DEFEND's
three openings (3.26 / 0.32 / 0.57) are not distinguishable from slide-only's median 1.08 at n=3.

**`STRIKE_MARGIN = 1.25` (author decision)**: STRIKE only when ours >= 1.25 x theirs, else DEFEND.
No enemy craft at all still strikes. In mirror SIM this will almost always mean DEFEND, which gives
DEFEND a clean test; STRIKE needs its own SIM setup where the enemy genuinely brings fewer carriers.

### Opening plan with the margin (n=4 more) - and why the opening ratio stops being the yardstick

| posture | craft ours vs theirs | opening | result |
|---|---|---|---|
| DEFEND | 46 vs 75 | 0.24 | WIN 5.30 |
| DEFEND | 62 vs 62 | 1.16 | LOSS 0.18 |
| STRIKE | 55 vs 24 | 0.89 | WIN 3.40 |
| STRIKE | 51 vs 24 | 1.28 | LOSS 0.16 |

The margin worked: both STRIKEs fired on a real ~2x advantage, held by 5-6 carriers. But **all four
land on the wrong side of the 1.07 opening split**, after 16 of 19 before. Under the plan the
opening ratio measures the *posture*, not the quality of the opening - DEFEND keeps wings home, so
early damage dealt is low by design. The 46 v 75 carrier fight (badly outnumbered in the air, 0.24
opening, won 5.30) is the clearest case. **The opening ratio cannot judge the opening plan.**

Outcomes so far: slide-only 5W/1L/1I, median 5.67 (n=7); with the plan 4W/4L, median ~1.0 (n=8);
baseline 1/4, 0.17. Not comparable as it stands - the plan's runs include hard carrier-v-carrier
matchups the author slipped in, and slide-only runs never logged their craft counts.

**Fix for the comparison (author decision):**
- `draconisAdmiralOpening` (default true): false puts `OpeningPlan` in **observe-only** mode - it
  still counts craft, chooses a posture and target and logs them (`mode=observing`), but changes
  nothing: no posture, no STRIKE, nothing removed at the end.
- The plan now runs whenever the gate is open, **whether or not the admiral is acting**, using
  `airGroup` (our Draconis carriers) rather than steered carriers. Every battle - plan on, plan off,
  or baseline - now records its matchup in the `posture` and `opening` lines.
- Next: matched pairs, the same matchup with the plan on and off, 2-3 each, for a carrier-v-carrier
  fight and for a gun-heavy enemy. The plan stays only if it beats slide-only on matched fights.

### Falconet proximity fuse fixed (commit 2eab6ba)

`XLII_falconet_charge.proj` now has `"range":50` in its `PROXIMITY_FUSE` behaviorSpec. Value taken
from vanilla `fragbomb_proj.proj`, an exact analogue: same `BOMB_WITH_SLOW` missile type and the
same fuse explosion (radius 100, core 75). Every `PROXIMITY_FUSE` proj in the mod now has a range.
Untested in game: the 132-per-battle `JSONObject["range"] not found` errors should be gone.

### Infinite-DPS weapons resolved (commit e2784eb)

`XLII_halberd_fighter` (the Eldsich's torpedo) had `chargeup 0`, `chargedown 0`, burst 1, no burst
delay - a zero-second refire cycle, so `getSustainedDps()` = 4000 / 0 = Infinity. Every vanilla
one-shot fighter missile (`atropos_single`, `hammer_single`, `sabot_fighter`,
`terminator_missile`) uses chargeup 0 / **chargedown 1** / burst 1 / ammo 1; chargedown set to 1 to
match. No gameplay change (ammo 1, no reload: one torpedo per sortie either way). Effect: its DPS
is finite, so `ShipProfile.finite()` no longer zeroes it and the matchup model now counts the
Eldsich torpedo wing's damage instead of treating it as nothing.

`XLII_flarelauncher` reports Infinity for the same reason and is left as is, by author decision: it
is a system flare launcher, not a damage weapon, so the guard zeroing it is the correct result.

## Direction change: fleet cohesion from AI Tweaks (author decision, 2026-10-22)

**Abandoned**: a real retreat order for damaged ships, and flagship focus. (The slide's existing
cautious/timid and emergency behaviour stays; nothing new is built for either.) In their place the
author wants to adopt AI Tweaks' "Fleet Cohesion AI" (Genir, `mods/AITweaks`, v2.2.10) - a
proven multiplier in someone else's mod, and close to the battleline idea.

**Licence**: the Unlicense (public domain). Free to adapt; credit Genir in code anyway, per the
comment rules. Decompiled from `jars/aitweaks-core.jar` with IntelliJ's Fernflower into the
session scratchpad, not into the repo.

### What it actually does (from the code, not the README)

It is **target cohesion, not formation-keeping**. Two classes:

- **`FleetSegmentation`** (every 0.25-0.33s) clusters the *enemy* fleet: ships within **2000 units**
  of each other join a group (single linkage), but a frigate cannot bridge two groups. The largest
  group by DP is the **primary group**. **Valid groups** are those containing a capital, or with at
  least a quarter of the primary group's DP.
- **`FleetCohesionAI`** (every 0.75-1.0s), for each of our ships that is a **destroyer, cruiser or
  capital with weapons**, not a frigate or `aitweaks_skirmisher`, not an ally, running vanilla
  `BasicShipAI`, and holding **no assignment**:
  - reads what it is attacking (vanilla AI's current maneuver target);
  - target in the primary group -> leave it alone;
  - target in any valid group and close (within max(map size / 8, 2 x own max range, target's max
    range)) -> leave it alone;
  - otherwise it is chasing a straggler -> **`RALLY_TASK_FORCE` waypoint on the nearest visible
    primary-group enemy**.
  - Every tick it first **removes all its own waypoints and assignments**, then re-evaluates. So no
    order lives longer than ~1s, and it never touches an order it did not create.
- Off during full retreat (either side), full assault, or while any `AVOID` order exists.

### Three things that matter for porting it

1. **It is player-side only and off in the simulator** - `if (side != 1)` and
   `if (!engine.isSimulation())`. Its proven record is campaign battles, player fleet. A port runs it
   for our side (owner 1), and must run in SIM, because that is where everything here is tested.
2. **The attack target comes from obfuscated internals** (`BasicShipAI.getCurrentManeuver()`, reached
   through AI Tweaks' ASM remapping). Public equivalent: `getAIFlags().getCustom(AIFlags.MANEUVER_TARGET)`,
   which AI Tweaks itself uses as a fallback and vanilla ship systems read
   (`AcausalDisruptorStats:104`, `DroneStrikeStats:259`, `EntropyAmplifierStats:159`).
3. **It is a move order, and this project measured move orders as harmful** - but in a different
   shape. TaskForce held ships at fixed stations, continuously, which pinned them at full flux. This
   only fires when a big ship is chasing something outside the enemy's main body, points it *at* the
   main body, and lifts the order within a second. Different enough to be worth trying; it still has
   to be measured.

### Open questions for the port

- **Carriers.** FortySecond is mostly cruiser- and capital-carriers, which all count as "big". A
  carrier standing off whose target is a straggler would get a waypoint *on* the enemy main body,
  i.e. into gun range. AI Tweaks never had to consider a carrier-heavy AI fleet.
- **The slide.** A hull the slide has pulled to cautious or timid because it is losing could be
  handed a rally order towards the enemy main body. The two would fight each other.

### Fleet cohesion ported - `FleetCohesion` (implemented, untested, 2026-10-22)

Author decisions: **carriers included** (AI Tweaks' rule exactly: any destroyer, cruiser or capital
with weapons), and **hulls the slide has at cautious or timid are skipped**. That also keeps
cohesion off carriers during the opening without a special case: DEFEND carriers are cautious, and
STRIKE carriers already hold an order.

- Ported faithfully: 2000-unit single-linkage segmentation with the frigate-bridging rule, primary =
  largest DP group, valid = capital or >= 25% of primary DP; membership checks include small ships,
  the destination is the nearest *visible big* primary-group ship (distance to its edge);
  close-enough = max(map size / 8, 2 x own max weapon range, target max weapon range); every
  0.75-1.0s it removes its own orders (matched by value: rally type and waypoint location) and
  waypoints, then re-evaluates; off during full retreat (either side), full assault, or any AVOID.
- Deliberate differences: runs for owner 1 and in SIM; attack target from the public
  `AIFlags.MANEUVER_TARGET`; candidates pre-filtered by the admiral (Draconis, gate open, slide
  step >= steady). Segmentation runs on cohesion's own ~1s tick rather than AI Tweaks' separate
  0.25-0.33s, since cohesion is its only consumer here. Max range uses the longest non-decorative
  weapon range rather than AI Tweaks' slot-offset engagement range.
- `draconisAdmiralCohesion` (default true): false = **observe-only**, logs every redirect it would
  make without issuing it. Requires `draconisAdmiralActs` as well.
- Logs `DraconisAdmiral,cohesion,t=..,ship=..,id=..,phase=start|end,mode=..,from=<target it was
  chasing>,to=<main-body ship>,seconds=..` per redirect, and `cohesion=N` (currently redirected) in
  the fleet line.

**Unverified, check first:** that `MANEUVER_TARGET` is actually populated for our hulls. If it is
not, `attackTarget` returns null and cohesion silently never fires - the `cohesion` lines, or their
absence, will show it in the first run.

### Faster down-slide for small hulls, and a 1-vs-many ceiling (implemented, untested, 2026-10-22)

Author, from testing: destroyers and frigates, and to a lesser extent cruisers, need to be
preemptive; and ships should back out of fights against too many combatants, or a small ship alone
against a bigger one. **Clarified: smaller hulls must not start more timid, only slide to it
faster** - so the thresholds that decide to pull back are unchanged and identical for every size.

**Down-slide speed by hull size** (`PersonalitySlide.dwellFor` / `stepsDown`). Up is unchanged for
everyone: 15s dwell, one step.

| hull | dwell before a downward step | steps per downward move | steady -> timid |
|---|---|---|---|
| capital | 6s (as before) | 1 | ~20s |
| cruiser | 0 | 1 | ~10s |
| destroyer, frigate | 0 | 2 | ~5s (one decision) |

The ~5s decision cadence is the floor, so a zero dwell means "every decision".

**1-vs-many ceiling** (`MatchupModel` `Pressure.outmatch`, `DraconisAdmiralAI.outmatchCeiling`).
`outmatch` = (this hull's DP + DP of every ally able to reach one of its threats) / (DP of every
enemy able to reach it), reach being the model's existing reach gate. One number covers both cases
the author named: three frigates on a lone destroyer, and a frigate alone against a cruiser - DP
rather than ship count is what makes the second one register. Ceiling, same for all hull sizes:
< 1.0 at most steady, < 0.6 at most cautious, < 0.35 timid. Only ever lowers. Applied **after** the
low-confidence clamp, because it reads DP, which is known before contact, not observed damage - so
it can act preemptively. New last column `outmatch` in the row log (capped at 99).

Side effects to know: a hull the ceiling holds at cautious or timid also drops out of cohesion
(steady-or-above rule). During the opening, carriers are set by the posture, not by this ceiling,
for the 40s hold.

### Pulled-back hulls fall back to our main body (implemented, untested, 2026-10-22)

Author, testing against non-Draconis fleets (closer to real play; "works well enough"): hulls at
cautious/timid drifting out of cohesion seem to die more than they are saved. The logs could not
confirm or refute it - 3 runs, hulls spent only 6% of decisions at cautious/timid, and no position
was logged - but the mechanism is plausible: a timid hull backs away from enemies with nothing
pulling it towards friends, ends up alone, and is picked off.

Fix, in `FleetCohesion`: pulled-back hulls still never get the enemy-facing redirect, but one that
is **not in our own main body** gets a rally to a point **behind our main body's centre**:
- our side is clustered with the same 2000-unit segmentation; our main body = largest group by DP;
- direction = enemy DP-weighted centroid (all deployed enemies, so it cannot flip between two
  similar enemy groups) -> our main body's DP-weighted centroid; point = 1000 units past our centre
  along it (half the grouping range, so inside the fleet's footprint);
- centres under 1000 apart (fleets mixed, no reliable front) -> our plain centre, no offset;
- clamped 1000 inside the map edges;
- refreshed and cleaned up every ~1s like the redirect; lifts as soon as the hull is back in the
  group, so the exact point mostly decides which side it rejoins from;
- **frigates included** (AI Tweaks excludes them from its redirect), since small hulls slide to
  timid fastest and are the most exposed alone.

A hull already in the main body, or the last one standing (its own group), is left alone. Same
`draconisAdmiralCohesion` switch. Logs: the `cohesion` line gained `kind=redirect|fallback`; the
fleet line gained `fallback=N`; the row log gained a last column `fleetDistance` - distance to the
nearest main-body member, 0 for a member, -1 if none - so drift can now be measured.

### First fallback runs (n=2, Remnants at raised difficulty) - a cohesion bug, and drift was not the main killer

Author raised Remnant difficulty to match high-end campaign fleets; outcomes are not comparable with
anything earlier. Fallback-build runs: LOSS 0.23, WIN 1.65.

**Bug, present since the cohesion commit 092bdc4: every cohesion order lasted exactly 1s and
alternated on/off.** All 472 logged orders (356 redirects before the fallback build, 87 after, 29
fallbacks) ended after 1s, e.g. start t=18, end 19, start 20, end 21. `removeAssignment` does not
take effect within the frame, so straight after clearing our own order `getAssignmentFor` still
reported it, the hull read as busy, and it was only re-issued the tick after. Net effect: every
order at ~50% duty. **Every cohesion result so far, including the author's "works well enough",
was on this half-strength version.** Fixed: `clearIssued` records the hulls it freed, and
`isFree` treats them as free that tick.

**Drift, measured for the first time with `fleetDistance`:** of the hulls that died, most died
*inside* our main body (`fleetDistance` 0 at their last row) while cautious or timid - 6 of 7 in the
LOSS. Only four hulls ever drifted while pulled back (mean 950-3200 units, one reaching 11,300); all
four got fallback orders, and three of them died - but with fallback at half strength, so it never
got a fair test. So in these two runs drifting off was not the main way pulled-back hulls were lost;
dying while still with the fleet was. n=2, against a much harder enemy, so this is a pointer only.

### Deaths by step, and reckless gated behind an opening (2026-10-22)

Author's concern: ships reach reckless too easily and die there. Across 28 acting runs, 233 hulls,
130 lost:
- **No hull died while reckless** (0 of 130). Reckless was 1.4% of decisions; 39 hulls ever reached it.
- "Last step before death" is misleading: the emergency puts dying hulls on timid by construction
  (timid = 48% of deaths). The step held 30s before death tracks time share almost exactly
  (steady 45% vs 48%, aggressive 37% vs 39%) - no step is over-represented at the start of a
  fatal decline.
- Hazard, excluding decisions where the emergency had already fired:

| step now | decisions | dies <= 30s | dies <= 60s |
|---|---|---|---|
| timid | 72 | 36.1% | 45.8% |
| cautious | 801 | 13.9% | 21.6% |
| steady | 3569 | 9.6% | 19.2% |
| aggressive | 2778 | 9.5% | 17.6% |
| reckless | 102 | 12.7% | 19.6% |

  Timid/cautious are high because hulls are put there *because* they are losing. Reckless is
  ~1.3x aggressive at 30s despite only being reached while winning - a lean, ~13 deaths.

**Change (author approved):** reckless used to follow from the race reaching 2.6 alone. Now a hull
goes reckless only when the race is winning (>= 1.3, damage observed both ways) **and** an opening
exists - its target is overloaded or venting (`isOverloadedOrVenting`), or it is alone and
outmatched (exactly one enemy can reach our hull, and our `outmatch` >= 2) - **and** our hull is
>= 50%. Otherwise the race tops out at aggressive. A hull not being hit at all (no race) is
capped at aggressive even when the gate is open - a conservative reading, flagged to the author.
- No dwell entering or leaving reckless (`PersonalitySlide.dwellFor`): an overload lasts seconds,
  and leaving means the opening closed. Side effect: with the gate open, a steady hull moves to
  aggressive without the 15s up-dwell, then to reckless at the next decision.
- The later ceilings still apply (urgent TTD, confidence clamp, carrier rebuild cap, outmatch),
  so reckless still needs full confidence.
- Row log: new last column `recklessGate` = `overload` / `alone` / `-`.

### Drift investigation and two bugs (2026-10-23)

Match: INCONCLUSIVE, our 240 -> 111 DP, enemy 237 -> 237 (none killed), 178s. Author saw "weird
drifting" and, separately, the opening line reported `ourCraft=0` though there were strike craft.

**Bug 1, fixed - the opening plan could lock with no carriers.** `airGroup` was built at the start
of each frame from the gate's *previous* state, so on the decision where the gate first opened it
was empty. Every earlier battle showed `ourCraft=0` on the first posture line and the real count a
decision later (t=6 -> t=11); harmless while contact came later. Here gate-open, contact and lock all
landed on the same decision (t=9), so the posture locked at 0 and never fired. `rebuildAirGroup()` now
also runs straight after `updateGate()`. (Counting itself is sound: vanilla keeps a separate
`getNonBuiltInWings()`, so `getFittedWings()` includes built-in wings.)

**Bug 2, fixed - fighters counted as stragglers.** Five redirects logged `from=null`: the hull's
`MANEUVER_TARGET` was an enemy fighter or drone (no name, never in the segmentation), so a hull
dogfighting strike craft read as chasing something outside the main body and was sent at the enemy
for 2-3s, mostly at contact (t=9-17). `attackTarget` now ignores fighters and drones.

**Confirmed: the 1s-alternation fix works** - redirects now last 1-23s, median 3s.

**The drift itself.** The worst case was a capital (`Bastion of Mercy`) placed on the flank by
`XLII_WarpInScript`'s designed flank arrival (4000 beyond the enemy edge, weighted to the fastest
capital) - it arrived at t~28 4261 units from our main body and stayed 3300-6500 away all battle.
Cohesion reinforced it: the redirect targets the enemy main-body ship nearest *the hull*, which
for a flanker is the enemy on its own side, so every redirect kept it on the far side. It was at
steady/aggressive and not outmatched until t~115, so the fallback (cautious/timid only) never
applied; it survived. A second hull that drifted 2200-4000 off from t~61 died.

Open decision for the author: (b) redirect hulls outside our main body to the enemy ship nearest
*our* main body (pulls separated hulls back towards friends, but cancels the flank arrival's
purpose), or (c) exempt warp-in flankers from cohesion for a while after arrival, with (b) for
everyone else.

### Flank arrivals limited to reinforcements (author decision, 2026-10-23)

`XLII_WarpInScript`: a capital may only roll to flank if it **deployed** at or after
`FLANK_MIN_DEPLOY_TIME = 30` seconds of battle time (`engine.getTotalElapsedTime(false)` captured on
its first frame, which is its deployment - the listener is attached in
`XLII_SystemHullModBase.applyEffectsAfterShipCreation`). Judged by deployment rather than warp
time on purpose: a first-wave capital waits out its 15-22s hold and its escorts, so it can warp at
t~30-45s and would otherwise still flank. The first wave now always rallies behind its own line;
reinforcements can flank as before.

Testing note: SIM reserves rarely deploy (the long-standing SIM reserve bug), so flank arrivals may
now almost never appear in SIM. The cohesion question (b)/(c) above only matters for reinforcement
flankers from here on.

## Ideas from Project Solar Tail (plan agreed 2026-10-28, nothing built yet)

Source: `mods/Solar Tail Release` (TIDAL, RoaringWriter). One bounty fleet with its own AI; no
licence file, so take ideas only, no code, and credit them in comments. What it really does:
escorts keep vanilla AI and get an every-frame overlay (`setShipTarget`, `setTargetOverride`,
`MANEUVER_TARGET` flags, `DO_NOT_BACK_OFF`, carrier force-target and pull-back); the leader wraps
`createDefaultShipAI` and adds raw `giveCommand` moves (the position-order pattern measured as
losing here). Its escort movement code (anchors, slots, strafing) is never run. Much of its
strength is stat changes (Alpha officers, forced CR, armour-reduction debuff), out of scope here.

Four ideas adopted, built and measured one at a time:

0. **Probe `setForceCarrierTarget` first** (`ForceTargetProbe`, setting `draconisForceTargetProbe`,
   default false). `ShipAPI.java:670-675`; never used in this mod; behaviour inside obfuscated code
   unknown. 40s phases, half the carriers force-targeted on the largest enemy hull, refreshed with a
   ~1.15s timer. Measure: wing-on-target share by position (bar: STRIKE's ~35% vs ~20% chance);
   cautious vs aggressive; clears by anything else (read back every frame, across the 40-60s
   search-and-destroy reset); whether the carrier hull moves; whether `setForceCarrierPullBackTime`
   recalls wings. Wings do not follow -> items 1 and 2 dropped.
1. **Phase recall.** A steered carrier whose *ordered* target (author decision: ordered target only)
   is phased gets `setForceCarrierPullBackTime(~1s)`, refreshed while cloaked, so release is
   automatic. Kept short on purpose: holding wings back (wave discipline) went 0/3. Today the only
   ordered target is the opening STRIKE's, so this is active only during the opening until bursts
   exist. Fleet line gets `phaseRecall`.
2. **Opening STRIKE via force target.** `OpeningPlan.reapply` uses per-carrier `setForceCarrierTarget`
   instead of the STRIKE assignment; `end()` clears it. Setting `draconisAdmiralForceTarget`
   (false = current assignment path, for A/B). `strikeHolders` replaced by wing-on-target share.
   Success: opening ratio no worse at n>=3, wing share above ~35%.
3. **Capped strike group.** Carriers ranked for the strike target (replacement rate, hull, flux,
   distance; excused skipped); only the top N get the force target, the rest stay cautious and
   escort. N is a fixed cap, since the model's absolute scale is unusable. Author decision: **the
   1.25 craft margin still decides whether to strike at all**; the cap only limits who joins.
4. **Hold against heavy targets unless open** - **log-only first** (author decision). Would cap at
   steady a hull smaller than its cruiser/capital focus when our DP within ~2000 of that target is
   low, unless the target is overloaded/venting, >= 84% flux or <= 38% hull. Overlaps the outmatch
   ceiling (support around *our* hull, not the target) and resembles wave discipline, so the row log
   gets a `holdGate` column and it acts only if runs show it would have saved hulls.

Each new switch goes in `settings.json` and `LunaSettings.csv` (Debug tab, same default).

### Step 0 implemented, untested (2026-10-28)

`ForceTargetProbe.java`, wired in `CarrierDoctrinePlugin` ahead of every other branch (runs instead
of the admiral, vanilla admiral underneath). Carriers only; non-carrier hulls untouched.
- 40s phases; carrier halves A/B alternate forced/free. All carriers cautious for phases 0-1,
  aggressive for 2-3, repeating. Target = largest enemy hull (class, then FP), re-picked on death.
- Forced carriers re-sent target + 1.15s timer every frame; each frame first reads the value back:
  `resets` (changed by something else, also logged per event with time), `decayed` (timer read below
  what we wrote, i.e. the engine counts it down), `vanillaSet` (a free carrier found with a force
  target we never gave).
- Seconds 30-35 of each phase: forced half also gets `setForceCarrierPullBackTime(1)`.
  `preReturning` (25-30s) vs `pulseReturning` (30-35s); `resetsInPulse` shows whether the recall
  clears the force target.
- Summary stats use 10-30s of each phase (wing response lag). `onTarget` = out-bound fighters whose
  nearest enemy hull is the target; `fighterTarget` = fighters whose `getShipTarget()` is the target;
  `assault` = nearer an enemy than a friend; `carrierDist` = whether the carrier hull itself closes.

### Step 0 first run (6 SIM battles, 11,237 carrier-samples) - the lever works

Pooled over the settled window (10-30s of each phase), fighters weighted, 5 endgame phases dropped
(one enemy left, so every fighter is "on target" whichever group it is in):

| | fighterTarget | onTarget (nearest) | assault | carrierDist |
|---|---|---|---|---|
| forced, aggressive | 57% | 39% | 48% | 4070 |
| free, aggressive | 29% | 27% | 10% | 4006 |
| forced, cautious | 48% | 20% | 33% | 4624 |
| free, cautious | 14% | 13% | 12% | 5002 |

- **Wings follow it**, in every one of the 6 battles: fighters holding the target as their ship
  target 2-3.5x the free group, share out on the attack (`assault`) 3-4x. The nearest-enemy
  `onTarget` lift is smaller (fighters en route are nearer other enemies). Compare STRIKE's ~35%.
- **Works on a cautious carrier**: 48% vs 14%. It overrides the personality's escort weighting for
  the wings, though less fully than when aggressive.
- **Sticks**: `resets=0` across all 6 battles, the 40-60s search-and-destroy included;
  `vanillaSet=0`, so vanilla never writes it. **The engine counts the timer down** (`decayed`
  ~ every write), so it must be re-sent; a 1.15s timer re-sent each frame holds.
- **The carrier hull does not move toward the target** (carrierDist within noise). Wings only.
- **Cost, unmeasured but visible**: forced carriers averaged 2.9 fighters out against 4.3 for free
  ones - committed wings appear to die faster. That is the replacement-rate cost decision 4 warned of.
- **Pull-back pulse inconclusive**: `FighterWingAPI.isReturning` read false on every sample, so the
  returning metric was dead. Forced fighters out fell 2.87 -> 2.51 during the pulse and did not
  recover; `resetsInPulse=0`, so the recall does not clear the force target.

**Benchmark change (author, 2026-10-28): judge by damage dealt over damage taken, not wins.**
Ships should only take favourable fights. Probe v2 (built, untested) adds per-group dealt/taken
(carrier + wings via `DamageObserver`, phase, settled-window and running battle totals), fighters
lost, and replaces the dead returning metric with a home share (fighters within 800 of their
carrier, 25-30s vs pulse 30-35s). The battle totals print at each phase change, so the last partial
phase is not in them.

### Whole-battle exchange line (2026-10-28)

`DraconisAdmiral,exchange,t=..,dealt=..,taken=..,ratio=..,mode=acting|observing`, once per decision
(~5s), running. **The last one in a battle is the battle's result** - the benchmark from here on.
Our whole side against theirs (not only Draconis hulls), from `DamageObserver`'s cumulative pair
totals over every hull ever deployed, so dead ships keep counting; wings credited to their carriers.
Unlike the `opening` ratio (summed smoothed rates, ratio-only), dealt and taken are real damage.
Not printed while `ForceTargetProbe` runs, since the probe replaces the admiral; the probe has its
own per-group and battle totals. `draconisAdmiralActs=false` prints the same line, so baseline and
acting runs compare directly.

### Step 0, probe v2 (3 SIM battles, 7 carriers each, 319-679s) - force target trades well

Damage dealt / taken per carrier, carrier and wings together, whole phases:

| | ratio | dealt/s | taken/s | fighters lost/min |
|---|---|---|---|---|
| forced, cautious | **3.03** | 311 | 103 | 10.6 |
| free, cautious | 1.46 | 228 | 156 | 7.8 |
| forced, aggressive | 2.04 | 405 | 198 | 12.0 |
| free, aggressive | 1.57 | 362 | 231 | 7.8 |
| **forced, all** | **2.43** | 353 | 146 | 11.3 |
| **free, all** | **1.52** | 288 | 189 | 7.8 |

- Forced beats free in **every battle, both personalities, and every 2-minute stretch** (0-120s
  5.10 vs 4.43, 120-240 2.26 vs 1.42, 240-360 1.98 vs 1.36, 360-480 1.71 vs 1.18). It deals more
  *and* the carrier takes less.
- **Forced + cautious is the best cell in all 3 battles** (3.92 vs 1.50, 2.82 vs 0.81, 2.71 vs
  2.16): the hull holds back while the wings commit.
- Cost: **~45% more fighters lost** (11.3 vs 7.8/min). **Measurement gap: "taken" does not include
  damage to our fighters.** `DamageObserver` only listens on hulls (`all` and the probe both skip
  fighters), so damage *to* any fighter is never recorded - on either side. Fighter losses are the
  only record of the wing cost. The admiral's `exchange` line has the same gap.
- Steering replicated: fighterTarget 58% vs 10% cautious, 49% vs 29% aggressive.
- **`setForceCarrierPullBackTime` does nothing measurable while a force target is held.** Home share
  (fighters within 800 of their carrier) for the forced half: 0.26 before the pulse, 0.25 during,
  0.30 after - the free half drifted up the same amount over the same seconds. `resets=0` overall.
  So phase recall (plan item 1) should clear the force target and use `setPullBackFighters`, which
  the legacy controller already relies on, rather than the timed recall.

### Fighter damage now counted in the reporting totals (author decision, 2026-10-28)

`DamageObserver` keeps damage *to* fighters in a separate `wingTotal`, keyed attacker > the
fighter's carrier, read only through `dealtWithWings`. It never enters `pairTotal`/`pairRate`, so
the slide's time-to-death and every other decision input stay hull-only (counting wing losses there
would read a carrier losing fighters as dying and slide it timid). The admiral and the probe now
`watch` fighters too. Before this, the victim-fighter branch in `Recorder` was dead code: no fighter
ever had a listener.
- `exchange` line: `ratio` includes fighters (the benchmark); `hullRatio` is the old hull-only
  figure, for comparison with runs logged before 2026-10-28.
- Probe rows gained `hullTaken,hullDealt`; `dealt`/`taken` now include fighters; summaries gained
  `battleHullRatio`. Probe v2's 2.43 vs 1.52 was hull-only and needs re-checking on this build.

### Step 0, probe v3 with fighter damage counted (3 SIM battles, 6-8 carriers, 299-368s) - near break-even

Per carrier-second, whole phases:

| | ratio (with fighters) | hullRatio | hull dealt | hull taken | our fighters took | fighters lost/min |
|---|---|---|---|---|---|---|
| forced, all | **0.70** | 1.44 | 278 | 194 | 202 | 9.8 |
| free, all | **0.65** | 0.90 | 245 | 272 | 110 | 6.4 |
| forced, cautious | 0.81 | 2.07 | 253 | 122 | 191 | 8.9 |
| free, cautious | 0.74 | 1.19 | 239 | 201 | 123 | 7.5 |
| forced, aggressive | 0.61 | 1.04 | 319 | 305 | 219 | 11.2 |
| free, aggressive | 0.56 | 0.69 | 253 | 367 | 91 | 4.9 |

- **The hull-only result replicates** (1.44 vs 0.90, same ~1.6x as v2's 2.43 vs 1.52), on harder
  opponents (free hull ratio 0.90 here vs 1.52 in v2).
- **Counting fighter damage, the edge nearly vanishes: 0.70 vs 0.65 (+8%).** Battle 2 cautious
  reversed (0.72 vs 0.91). The force target mostly *moves* damage: carrier hull taken -29%, damage
  to our fighters +84%, total taken about equal (396 vs 381/s); dealt +13%.
- So v2's gain was largely the wings soaking fire the carriers would otherwise take. Whether that
  is good depends on how fighter HP is valued against hull HP: fighters come back through
  replacement (until the rate drains); hull damage does not. A raw HP sum counts them equally.
- **First 120s (the opening, where plan item 2 would use it): forced slightly worse on the raw
  ratio** (cautious 0.88 vs 0.93, aggressive 0.63 vs 0.70), much better on hull (6.75 vs 2.74).
  After 120s forced is better on both.
- Damage to enemy fighters was ~0 in all three battles (SIM opponents had almost no strike craft),
  so "dealt" is effectively hull damage.
- Still `resets=0`, `vanillaSet=0`.
- Limitation: both halves share a battle, so one half's wings can draw fire off the other.

### Decision after v3 (author, 2026-10-29): wings are the cheaper HP - build on it, gated on FRR

The force target is treated as a lever that spends replaceable fighters to protect carrier hulls.
Items 2-3 go ahead, judged on **both** `ratio` (fighters counted) and `hullRatio`, and **only
carriers with a high fighter replacement rate are force-targeted** - the item 3 ranking already
weighs FRR; item 2 needs the same floor. The floor value is open: the slide's existing
`CARRIER_REBUILD_FRR = 0.4` is the only measured anchor, and the opening (first 120s) is where
forced looked worst on the fighter-counted ratio, so it needs checking there specifically.
Phase recall (item 1) uses `setPullBackFighters`, not the timed recall (v2).

### Plan item 1, phase recall - implemented, untested (2026-10-29)

`OpeningPlan.phaseRecall(airGroup, elapsed)`, every frame from `DraconisAdmiralAI.advance`. While
the opening is active in STRIKE posture and the STRIKE target `isPhased()`, every non-excused air
group carrier gets `setPullBackFighters(true)`; released the frame it unphases, when the opening
ends, or for a carrier that is excused or leaves the air group. Only carriers it recalled are ever
released (nothing else in the admiral uses the flag; only the legacy controller does).
- Setting `draconisAdmiralPhaseRecall` (default true): false = observe-only, logs episodes without
  recalling. Also requires `draconisAdmiralActs` and `draconisAdmiralOpening`.
- Logs: `DraconisAdmiral,phaseRecall,t=..,target=..,phase=start|end,mode=..,carriers=..,seconds=..`
  per episode; fleet line `phaseRecall=N` (carriers held now); opening line ends
  `phaseRecalls=..,phaseRecallSeconds=..`.
- No release delay. AI phase ships cloak in short bursts, so wings may be turned around repeatedly;
  episode count and lengths in the log will show whether a hold-over is needed.
- **Rarely fires as things stand**: needs STRIKE posture (our craft >= 1.25x theirs), a phase
  cruiser/capital as the lowest-TTK target, inside the 40s after contact. Testing needs a
  deliberately phase-heavy enemy with few strike craft.

### Phase recall's first test ran the probe instead (2026-10-29)

LunaLib still had `draconisForceTargetProbe` on (Luna's saved value overrides settings.json), so
the one battle run installed the probe and the admiral never ran: no phase recall data. It did add a
4th v3 probe battle (6 carriers, 313s), and it went against the force target on the fighter-counted
ratio: **forced 0.93 vs free 2.73** (hull-only 25 vs 21, both inflated by little hull damage taken).
Pooled over all 4 v3 battles: **forced 0.74 vs free 0.74 - a tie**; hull-only 1.72 vs 1.08; first
120s **forced 0.63 vs free 0.93**. That weakens the case for plan item 2 (force target in the
opening) further, even under the "wings are cheaper" reading.

### Phase recall first run (n=1, STRIKE 60 craft vs 0) - fires, but mostly on blinks

11 recalls in the 44s hold; the 9 that ended in the log lasted 0.4, 0.4, 0.4, 0.4, 0.5, 0.9, 1.6,
2.5, 6.1s. AI phase ships blink to dodge single shots, so wings were turned around every ~3s. The
first target (El Corso) still went 1.00 -> 0.07 hull between t=21 and 36, damage landing between
cloaks; the second (Mog Ruitas) took ~0 for 20s of the hold. Exchange 0.76 (fighters counted),
hullRatio 1.99. No control run.

**Change (author approved): 1.5s onset delay** (`RECALL_ONSET_SECONDS`). Wings are recalled only
once the target has stayed cloaked 1.5s; on this run that keeps 3 of 9 cloaks. The `phaseRecall`
line now logs every cloak with `seconds=..,recalled=0|1` (whether it lasted long enough to recall);
the opening line has `phaseCloaks`, `phaseRecalls` (recalls actually made), `phaseRecallSeconds`
(time wings were held). Observe-only mode logs the same, so on/off runs line up.

**Next: A/B**, same phase-heavy setup, ~2 battles with `draconisAdmiralPhaseRecall` on and ~2 off,
judged on the fighter-counted `exchange` ratio at the end of the opening hold (contact + 40s).

### How the engine uses the force target - it bypasses vanilla's wing safeguards (2026-10-29)

Decompiled `com/fs/starfarer/combat/ai/E` from `starfarer_obf.jar` (the per-carrier fighter
controller; `ai/L` and `entities/Ship` are the only other classes that touch the field), into the
session scratchpad only - game code, not for the repo. Fernflower needs the JetBrains runtime,
which in this sandbox is at `/run/host/usr/share/idea/jbr/bin/java` (and the decompiler under
`/run/host/usr/share/idea/plugins/java-decompiler/lib/`), not the `/usr/share/idea` path
`admiral-ai.md` gives.

Every 0.5-1s, a carrier whose wings are not all escort-only does, in order:
1. pull-back timer > 0 **and no force target** -> pull wings back. (Why the v2 pulse did nothing.)
2. force target held and alive -> `CARRIER_FIGHTER_TARGET` = it, wings launched if pulled back,
   **and the rest is skipped**.
3. otherwise the normal logic, which includes:
   - **regroup**: weighted wings present (bombers x2, interceptors x0.5, support excluded) <= 35%
     of complement -> pull back (unless a bomber is mid attack run);
   - **hold while slow**: pulled back with replacement rate < 0.7 -> stay back, up to 10s;
   - **defend the carrier**: carrier overloaded/venting, low hull, or flux > 0.9 -> wings recalled
     onto the carrier's threat;
   - **range and visibility**: a fighter target beyond wing range or not visible is dropped;
   - STRIKE/INTERCEPT assignment handling.

So a held force target launches every replacement fighter the moment it is ready, straight at the
target, alone - the trickle the author observed - with no regroup, no defence of the carrier and no
range limit. That accounts for v3's +84% damage to our fighters.

**Implication:** the force target can only be used as a burst that is released so vanilla's logic
resumes. Proposed gate (not built): start only with wings near full, replacement rate >= 0.7 and the
target inside wing range; release at <= ~35% wings present, carrier overloaded/venting/low hull/
high flux, or target out of range. Matches decision 4 and the FRR gate decision.

### Probe v4: force target as a gated burst - built, untested (2026-10-29)

`ForceTargetProbe` rewritten. The forced half now holds the force target only in bursts:
- **start**: weighted wing strength >= 0.8 (engine weighting: bombers x2, interceptors x0.5,
  support in complement only, no-range wings excluded), replacement rate >= 0.7, target within the
  carrier's longest wing range (edge distance), carrier not in trouble;
- **stop**: strength <= 0.35 (`depleted`), carrier overloaded/venting, flux > 0.9 or hitpoints <
  150 x hull-size ordinal (`trouble` - the engine's own recall conditions), or target out of range
  (`range`). Releasing clears the force target, so vanilla's regroup/defend logic resumes.
- Pull-back pulse removed (the engine ignores the timer while a force target is held); settled
  window now 10-40s.
- Logs: `DraconisForceProbe,burst,state=start|stop,why=..` per transition; rows gained
  `bursting,strength,replacement,inRange,trouble`; summaries gained `burstShare` (share of the
  forced half's samples spent bursting), `burstStarts`, `stopDepleted/Trouble/Range`.
- Same yardstick: `ratio` (fighter damage counted) and `battleHullRatio`, FORCED (gated) vs FREE.
  Compare against v3's ungated 0.74 vs 0.74.

### Probe v4 results (4 SIM battles, 5-9 carriers, 182-315s) - gate fixes the cost; helps only cautious carriers

| | ratio (fighters) | hullRatio | dealt/s | our fighters took/s | lost/min | bursting |
|---|---|---|---|---|---|---|
| gated, cautious | **1.73** | 4.75 | 359 | 136 | 9.8 | 24% |
| free, cautious | 1.22 | 1.95 | 316 | 111 | 10.1 | - |
| gated, aggressive | **1.10** | 1.65 | 341 | 123 | 9.1 | 19% |
| free, aggressive | 1.88 | 2.34 | 596 | 90 | 8.9 | - |
| gated, all | 1.42 | 2.80 | 352 | 131 | 9.5 | 22% |
| free, all | 1.52 | 2.15 | 429 | 102 | 9.6 | - |

- **The gate removed the trickle cost**: damage to our fighters 131 vs 102/s (ungated v3: 202 vs
  110), fighter losses equal. 51 bursts; 41 ended `depleted`, 5 `range`, 5 `trouble`.
- **Cautious: gated better in 3 of 4 battles** (pooled 1.73 vs 1.22). The burst adds wing offence
  a cautious carrier otherwise keeps home, with the hull still held back.
- **Aggressive: gated worse in 4 of 4** (1.10 vs 1.88). Free aggressive carriers dealt 596/s vs
  341: vanilla's own fighter targeting beats forcing onto the largest hull.
- Overall a slight loss on the fighter ratio, a gain on hull. 0-120s: 1.47 vs 1.55.
- Not bursting because (overlapping): strength < 0.8 55% of gated samples, out of wing range 40%,
  replacement < 0.7 21%, trouble 4%.
- Caveat: the probe's target is always the largest enemy hull; the admiral would use the lowest
  predicted TTK cruiser/capital, so target choice is untested.
- Implication: the opening's STRIKE posture (carriers aggressive + STRIKE assignment) is exactly
  the combination where forcing did worst; DEFEND's cautious carriers are where it did best.

### Decision after v4 (author, 2026-10-31): force target dropped

Vanilla's own fighter targeting is good enough. Plan items 2 (opening STRIKE via force target) and
3 (capped strike group) are dropped. What stays from the Solar Tail work: phase recall (item 1, with
the 1.5s onset, left as is), the fighter-counted exchange benchmark, and the record above of how the
engine's carrier AI treats a force target. Item 4 (hold gate, log-only) is next if pursued.
`ForceTargetProbe` and `draconisForceTargetProbe` are now obsolete.

### ForceTargetProbe removed (2026-10-31)

Class, `CarrierDoctrinePlugin` branch and `draconisForceTargetProbe` setting deleted.

## Battle line (author request, 2026-10-31) - tested, no benefit, removed

**Removed in `6665613`** after the line-v1 mission A/B (results in `ship-ai.md`, test-run ledger section): pooled exchange 2.17 on vs 2.44 off, 16 vs 12 deaths, and the line rarely formed. `FleetCohesion` is back to its pre-line code; the setting, `DraconisAdmiral,line` log, fleet `line=` field and row `slotDistance` column are gone. The notes below are the record.

Author wants the scattered groupings fixed with a battle line like the legacy controller's, which
they saw as the most successful formation: ships stayed together, a clear front, better results.
**Recorded data disagrees on results** (legacy 1 win in 7, and listed as losing to no orders), and
position orders held through a fight pinned hulls at 0.97-1.00 flux in TaskForce - so the line is
built to shape the approach and regroup only, and is measured against the current admiral.
Legacy's "battleline" was in fact one `RALLY_TASK_FORCE` point 60% of the way from the carrier
standoff to the enemy centre, carriers on `RALLY_CARRIER`, screen `LIGHT_ESCORT` rings, pickets
`DEFEND` on a flank - not a line.

Author decisions: **approach + regroup** (the order lifts once a hull is engaged); **everyone in one
line**, carriers included. Cautious/timid hulls stay out (fallback as before).

Built inside `FleetCohesion` as a third order kind (`line`), not a new controller. Every ~1s:
- forward hulls (slide >= steady), any size, free of other orders, are split into **engaged** (an
  enemy hull within max(1000, 1.2 x longest weapon range), edge to edge) and **line**;
- line hulls get a `RALLY_TASK_FORCE` slot; engaged hulls get the existing redirect logic;
  pulled-back hulls the existing fallback;
- geometry (`lineSlots`): axis from the line hulls' DP-weighted centre to the enemy main body's;
  line centre 800 ahead of our centre (so it advances as a unit and never stalls at a standoff);
  line abreast perpendicular to the axis, hulls kept in their current left-right order, slot width =
  hull diameter + 400; clamped inside the map; no line when the centres are under 1000 apart.
- `draconisAdmiralLine` (default true): false = exact pre-line behaviour (all forward hulls via the
  redirect) while still computing and logging slots, for A/B.
- Logs: `DraconisAdmiral,line,t=..,mode=..,members=..,engaged=..,inSlot=..(within 500),
  meanSlotDist=..,maxSlotDist=..` per tick; cohesion start/end lines with `kind=line`; fleet line
  `line=N`; row log gained last column `slotDistance` (-1 = no slot).
- **Test**: ~3 battles line on vs ~3 off. Success = lower scatter (mean `fleetDistance`, slot
  distance) with no loss on the fighter-counted `exchange` ratio. Risk: carriers close to gun range
  with the line until engaged or pulled back by the slide.

### Battle line A/B (3 off, 3 on; one "on" run aborted at 11s) - invalid, the line never formed

Across the five full battles the line had **at most one member at any tick** (2+ members only in
the aborted run); `inSlot` was 0 throughout and slot distance a flat 800 (a one-hull "line" is
always 800 ahead of itself). It issued 1-2 line orders per acting battle. Three causes, all in how
SIM battles start:
1. **No approach phase.** Contact comes at t~9-15s, about when the FortySecond gate opens and
   cohesion first runs, so every hull is engaged on the first tick it could be lined up.
2. **The opening STRIKE holds the carriers** (most of the fleet) for 40s after contact, and the
   line skips hulls holding another order.
3. **"Engaged" is wide**: 1.2 x longest weapon range, missiles included, against every deployed
   enemy - so in a SIM fight nearly every hull reads engaged nearly all battle, and regrouping
   never triggers.
Exchange numbers (off 1.47/1.52/1.44, on 0.53/2.40) therefore say nothing about the line.

## Pivot under consideration: per-ship AI (author, 2026-10-31)

Author's view: the biggest fault is the individual ship AI, which is bad at **self-preservation**
and **timing aggression**. Consistent with the record: every fleet-level order layer measured worse
than none; the one clear win (the slide) changes how a ship fights, not where it goes; most deaths
happened inside the main body. But the slide is coarse - ~5s decisions, five steps, 5-10s to show.

Failures the author sees most:
- self-preservation: **stays when losing** (keeps trading while hull drops / outnumbered);
  **backs off too late or too slowly** (only once crippled, or turns its back).
- aggression: **misses openings** (target overloaded/venting/low hull); **pushes at bad times**
  (own flux high, into several enemies); **hangs at max range** trading inefficiently; **doesn't
  focus together** on the target that is breaking.

Note: two of these reopen earlier decisions - a real retreat for damaged ships and flagship/target
focus were abandoned on 2026-10-22 in favour of fleet cohesion. The battle line is parked (see its
invalid A/B above).

Proposed first steps (not started): read the decompiled vanilla ship AI for what makes it back off,
vent, commit and pick targets, and which flags/personality values it honours; and define each
failure as something measurable in the logs, so a per-ship layer can be judged against them.
