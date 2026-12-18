# FortySecond combat AI: post-mortem of attempts 1 and 2 (2026-10-31)

The whole `combat/carrierdoctrine` package was removed on 2026-10-31 at the author's request, to
start a third and final attempt from a clean slate. None of it ever shipped in a release (it all
landed after v0.7.9). This file records every issue the first two attempts ran into, so attempt 3
does not repeat them. The detailed working notes are in `docs/architecture/archive/`
(`carrier-doctrine.md`, `carrier-doctrine-rewrite.md`, `adaptive-admiral.md`); the vanilla
reference notes that stay valid are `admiral-ai.md` (vanilla `AdmiralAI`) and `ship-ai.md`
(vanilla `BasicShipAI`). Everything is recoverable from git: the last commit with the system in it
is `488ed27`.

## The one finding that matters

**Across both attempts, no controller beat vanilla on a fair comparison.** Every scheme improved
on its predecessor while staying worse than issuing no orders at all. The one apparent success
(the personality slide, attempt 2 step 3) was measured against a baseline that was not a clean
control, and the final matched-mission A/B on 2026-10-31 had vanilla ahead:

| | admiral on | vanilla (orders off) |
|---|---|---|
| Even | 4.01 / 2.40 / 2.22 (mean 2.88), 0 deaths | 3.64 / 5.10 / 3.77 (mean 4.17), 0 deaths |
| Hard | 1.63 / 3.26 / 2.06 (mean 2.32), 11 deaths | 2.29 / 1.82 / 2.48 (mean 2.20), 6 deaths |
| pooled | 2.60, 11 deaths, battles longer | 3.18, 6 deaths |

Exchange ratio = damage dealt / damage taken, fighters counted (the author's yardstick).

Vanilla's admiral wins these matchups by doing very little on purpose: deploy, wait, let ships fight
on their own judgement. Any attempt 3 has to start by asking what it can add on top of that, not
what it can replace.

## What was built, in order

1. **Legacy `CarrierDoctrineAI` (M1-M18).** Role tags (carrier / battleline / picket / screen) on
   the FortySecond skins, formation geometry, deck-load strike/recover cycling, CAP ladder, station
   defence, withdrawal and rotation, target scoring. Lost to its own fleet running vanilla with no
   orders; record about 1 win in 7.
2. **`TaskForceAI` (iterations 1-21).** Replaced the legacy controller with hand-built order schemes,
   then a Threat-style port, an air group massed on one target, recall layers and a detachment press.
   Best recorded: 1 win in 4, median exchange 0.28, against a vanilla baseline of 3 wins in 4 and
   median ~1.7. Deleted 2026-10-21.
3. **`DraconisAdmiralAI` (the adaptive admiral).** A matchup model (predicted DPS vs shields/armour,
   corrected by observed damage) driving a per-hull personality slide (timid to reckless through
   `ShipAIConfig.personalityOverride`), with the vanilla admiral running underneath. Then added, one
   at a time: the opening plan (STRIKE/DEFEND posture for the first 40 s), fleet cohesion (ported
   from AI Tweaks), self-preservation (outnumbered hulls go timid and fall back), phase recall, the
   battle line, and opening exploitation. Lost to vanilla in the final A/B.

## Engine semantics that were assumed wrong

Each of these was designed around, then turned out false when measured. Check any new lever the
same way before building on it.

| assumption | what actually happens |
|---|---|
| `ENGAGE` makes several hulls converge and focus | fired 0 times in ~1800 measured ticks |
| `HARASS` engages while keeping distance | rushes hulls at a distant target; cause of a 0/5 series |
| `setForceCarrierTarget` steers wings only | it also moved the hull (iteration 3 rout) |
| `DO_NOT_PURSUE` stops chasing a fleeing enemy | suppresses closing entirely; fleet went passive, 237/237 lost |
| `setShipTarget` on a carrier steers its wings | 19-32% on target against a ~20% chance floor |
| A STRIKE assignment on the carrier steers wings | ~35%, not the 53% one small run suggested |
| A held force target is a safe way to direct wings | it bypasses vanilla's regroup (35%), slow-replacement hold, carrier defence and range check, and ignores `setForceCarrierPullBackTime`; replacements trickle in alone (+84% damage to our fighters) |
| `RALLY_*` orders are suggestions | `RALLY_CIVILIAN` (and the rally family) is forcibly obeyed: a hull holding one cannot back off to vent, so ours sat at 0.97-1.00 flux and near-zero hull |
| `setTargetOverride` redirects a ship at once | only read in `pickManeuver()`, every 2-5 s; an assignment's maneuver still wins |
| `removeAssignment` takes effect in the same frame | it does not; every cohesion order ran at ~50% duty for weeks (1 s on, 1 s off) |
| Command points don't matter | vanilla's per-ship order pass is gated on them; granting ourselves 1e9 broke it (later passing `useCommandPoint = false` everywhere was fine) |
| Regrouping wings buys replacement rate back | re-forming spends replacement rate per fighter; it only buys concentration |
| Ship systems / hullmods are side-effect free for the AI | `XLII_ESW_SuiteStats` injected a roaming DEFEND for the AI side only, contaminating every measurement before `256eebf` |
| Absence of incoming damage means a hull is safe | hulls not yet hit read as safe and went aggressive at first contact; caused routs |
| Vanilla ships disengage when losing | there is no hull-based disengage, `BACK_OFF` is flux-only after 4-10 s, ships never retreat on their own |

## Mechanisms tried and what they did

| mechanism | outcome |
|---|---|
| formation geometry, deck cycling, withdrawal (legacy) | lost to vanilla |
| shared ENGAGE + HARASS on a distant target | 0/5 |
| force carrier target on decks | rout; later, gated bursts helped cautious carriers only, hurt aggressive ones; dropped |
| fleet-wide DO_NOT_PURSUE | passive fleet, wiped |
| position orders via RALLY | pinned hulls at full flux; overrode self-preservation |
| air group massed on one target | first target grind-downs, but steering % did not predict the result (54% -> 0.13, 33% -> 2.50) |
| per-deck regroup / wave discipline | band with an unreachable exit; median at baseline level; removed |
| personality slide alone | looked like 5W/1L/1I, median 5.67 vs baseline 0.17 - but the baseline was not a clean control (see below) |
| opening plan STRIKE/DEFEND | opening ratio measures posture, not quality; in the final A/B the Even STRIKE opening traded worse than vanilla's |
| fleet cohesion (AI Tweaks port) | ran at half strength for weeks (removeAssignment bug); reinforced flanker drift |
| self-preservation (outnumbered -> timid, fall back) | helped in Even, hurt in Hard until a fleet guard was added; part of the admiral that lost the final A/B |
| phase recall | never A/B tested; author considered it fine |
| battle line | rarely formed (0.3-1.7 hulls slotted, ~0 in slot); in practice sent idle hulls ahead alone; pooled 2.17 vs 2.44, 16 vs 12 deaths; removed |
| opening exploitation (`setTargetOverride` onto overloaded/venting enemies) | no change in targeting (hulls already on the opening ~85% of the time); removed |
| reckless only behind an opening | no hull ever died while reckless; reckless ~1.3x aggressive hazard at 30 s |

## Measurement and process issues

These cost more time than any single design mistake.

- **The baseline was never stable.** The vanilla admiral randomises a 75/25 aggression flag and four
  timers per battle. Baselines swung 0.08-5.95 on their own. Several "wins" were compared with
  baselines from a different session or a different enemy.
- **SIM could not replay an opponent.** Opponent strength swamped every A/B in the simulator. The
  author changed Remnant difficulty and slipped in harder matchups mid-series, which made earlier
  runs incomparable.
- **SIM reserve bug.** 17 hulls routinely stayed in reserve in SIM, so fleets never fought in full.
- **Battle size was misjudged.** The game splits battle size between the sides in proportion to fleet
  DP, and the vanilla maximum is 400 (`maxBattleSize`), not 500 as first assumed. At 200 DP vs 212/296
  a ship always stayed in reserve (a capital in Hard). Fixed by rescaling both fleets to fit 400.
- **n = 3 per arm cannot resolve small effects.** Single runs ranged 1.3-3.9 in the same arm; at
  n = 3 only differences of roughly 20-30% or more show up. Most attempt-2 levers were within noise.
- **The opening 30 s looked decisive, then stopped being a usable yardstick** once the opening plan
  changed what the opening did.
- **Instrumentation bugs produced false findings**: own-side targeting blamed on a `SIM ` name prefix
  (wrong); `fate` reporting withdrawals as destroyed; a NaN from one weapon poisoning the fleet model;
  infinite-DPS weapons; the air group built from the previous frame's gate state (`ourCraft=0`
  lock); fighters counted as stragglers; a log attribution bug where a run's start line landed in the
  previous battle because the setting was read before the battle header.
- **Stale builds.** IntelliJ does not see edits made from the shell; a normal build then reports
  success without recompiling. Use a full rebuild after shell edits, and check the jar's class list.
- **Manual A/B bookkeeping was error-prone.** Runs went missing or were played on the wrong mission.
  The test-run ledger (below) fixed this.
- **Layers were stacked before the base was proven.** The project's own rule - each layer must beat
  the configuration below it, n >= 3, or be dropped - was stated early and kept being bent.
- **Mod interactions were not isolated.** `XLII_WarpInScript` flank arrivals (now limited to
  reinforcements deploying at t >= 30 s) and `XLII_ESW_SuiteStats` both changed what the AI did.

## Test infrastructure worth rebuilding

Removed with the system (it depended on it), but it worked and made testing far easier.

- **Test missions** (`data/missions/xlii_test_even|hard|swarm`, `TestMissionFleets`, commit `4809ca9`):
  the FortySecond fleet as the AI side (owner 1), the opponent as the player side on autopilot, plain
  14000 map, no objectives. Final sizes that fit battle size 400: FortySecond 155 DP (Alwaid,
  Alrakis, Juza, Shaobi, Errakis, Alruba, Thuban - one of each size, 3 carriers); Even 163 (Onslaught,
  Dominator, Eagle, Heron, Falcon, Sunder, Hammerhead, Wolf, Brawler, Vigilance, Lasher, Centurion);
  Hard 230 (Conquest, Onslaught, Legion, Dominator, Eagle, Mora, Medusa, 2 Hammerhead, Tempest, Wolf);
  Swarm 146. No phase ships in any of them, so phase behaviour cannot be tested there.
- **Test-run ledger** (`TestRunLedger`): in a test mission (`engine.getMissionId()` starts
  `xlii_test_`), the setting under test is forced per run to whichever arm has fewer finished runs;
  a run is recorded to `saves/common/draconis_admiral_tests.csv.data` when `engine.isCombatOver()`;
  the briefing shows progress and the next arm. Autopilot and restarting stay manual (no API for
  either). Log the run's arm on its **end** line, inside the right battle.
- **Logs worth having again**: a whole-battle exchange line with fighters counted; a per-ship
  per-second behaviour row (hull, flux, target, distances, local enemy/ally counts, openings);
  deaths with the last 30 s. Analysis scripts lived in the session scratchpad (`failures.py`,
  `override_check.py`), not the repo.

## Rules for attempt 3, distilled

1. Measure vanilla first, in the fixed missions, n >= 3 per mission, and treat it as the bar.
2. Verify every engine lever in isolation with a probe before designing on it.
3. Never override per-ship self-preservation (no forced position orders through a fight).
4. ~~Add one thing at a time; keep it only if it beats the configuration below it on matched runs.~~
   Replaced (author, 2026-10-31): functional checks while building, win-rate checks only at
   milestones - see `draconis-commander.md` section 7.
5. Count fighters in the exchange; judge on exchange and deaths, not wins.
6. Keep the test harness (missions + ledger + logs) as the first thing rebuilt.

## What the removal touched

- Deleted `src/levianeer/draconis/data/scripts/combat/carrierdoctrine/` (20 files, ~6,250 lines).
- `XLII_FortySecond`: removed the `applyEffectsAfterShipAddedToCombatEngine` bootstrap.
- `settings.json` / `LunaSettings.csv`: removed the 9 `draconisCarrierDoctrine*` / `draconisAdmiral*`
  keys and the "Combat AI Debug" header.
- FortySecond skins: removed the role tags `XLII_CARRIER`, `XLII_BATTLELINE`, `XLII_PICKET`,
  `XLII_SCREEN` (added for the system, not in v0.7.9).
- Deleted the three test missions and their `mission_list.csv` rows.
- `changelog.txt` (0.8.0, unreleased): removed the adaptive admiral line.
- Left alone: `XLII_WarpInScript`'s reinforcement-only flank rule, and the Falconet fuse and
  infinite-DPS weapon fixes, which are independent of the AI.
