# Signals aptitude (Second-in-Command integration, design only)

Started 2026-10-26. A Draconis-flavoured executive officer (XO) aptitude for the optional
Second-in-Command mod (`second_in_command`, Lukas04). **Nothing is built yet.** This file records the
agreed design, the numbers behind it, and what is still open.

**Status:** steps 1-6 of the implementation plan are built and compile (2026-10-26). They are **not
yet tested in game** (step 7). Code is in `src/levianeer/draconis/data/scripts/skills/signals/`:

- `AptitudeSignals`
- `SignalsSkill`, the base class: tooltip helpers, registration with the manager, and the
  `affectsEnemy` / `applyAdvantage` hooks
- `SignalsCombatManager`
- one class per skill, holding its `*_PER_ADVANTAGE` constants and its stat changes

Aptitude id `XLII_signals`, skill ids `XLII_signals_<name>`, icons (final art by the author; the origin is `signals_doctrine.png`) in
`graphics/secondInCommand/XLII_signals/`, and the colour `140, 160, 255` (final; kept over the faction's muted steel blues `95,115,140` / `50,60,80`). "Draconis" for
recruitment and NPC weighting means `XLII_draconis`, `XLII_fortysecond` and
`XLII_intelligence_office`.

SiC integration guide: https://github.com/Lukas22041/SecondInCommand/wiki/Integrating-Second%E2%80%90in%E2%80%90Command-in-to-your-mod
SiC source: `../SecondInCommand/src/second_in_command/` (Kotlin; base classes are Java).

## Requirements (agreed with the author)

- **Generic but Draconis-flavoured.** It works with any fleet; there are no Draconis-hull or
  Draconis-hullmod checks.
- **Procedurally generated XO, rare, weighted to Draconis markets.** It is recruited as a merc from
  a Draconis comm directory. **Not quest-related.**
- **Name: "Signals".** This matches SiC's single-word aptitude style (Tactical, Warfare,
  Starfaring...). The overlap with Korrin's `XLII_signals_discipline` skill is accepted.
- **No category.** It stacks freely with SiC's Technical (Countermeasures) and Automation
  (Electronic Warfare), whose skills add ECM rating.
- **The tree grants no ECM rating and touches no ECCM.** Its bonuses come from ECM the player sources
  elsewhere (see below). The one exception is a capstone that raises the *cap*, not the rating.
- **Balanced at the cap, as a near-static buff.** At A = 10 each skill should be a bit better than
  its closest SiC or vanilla comparable.
- **One status line** in combat.
- **Placeholder icons.** The author makes the final art.

## The core mechanic: A

**A is the ECM penalty our side inflicts on the enemy**, using vanilla's formula unchanged. It is
the number on vanilla's status line: *"ECM rating: X% / -A% enemy weapon range"*. Players already
read this line, so the input display costs nothing.

From `ElectronicWarfareScript.java` (`src/starfarer.api/.../impl/campaign/skills/`):

```
T   = sum of ELECTRONIC_WARFARE_FLAT on deployed non-fighter, non-station-module ships
      + 5 per SENSOR_JAMMER objective held
max = 10 + max over fleet commanders of ELECTRONIC_WARFARE_MAX
A   = round( (int)min(T, max) * T / (T + E) )      (E = enemy's T; the ratio term is skipped if E = 0)
```

Vanilla does not expose A, so we recompute it by copying `getTotalAndMaximum`. Skills read A per
side: debuffs on the enemy use the A of the side owning the Signals officer.

### ECM sources (all outside this tree)

| Source | Rating |
|---|---|
| ECM Package hullmod (`ecm`) | 1 / 2 / 3 / 4 by hull size, costing 6 / 12 / 18 / 24 OP (so 1 rating per 6 OP) |
| Sensor Jammer objective | +5 each |
| Built-in ECM | Omen, `XLII_thuban` |
| Elite Gunnery Implants (officer) | +4 frigate / +2 destroyer / +1 larger, piloted ship only |
| SiC Countermeasures (Technical) | +1 per deployed ship |
| SiC Electronic Warfare (Automation) | +1.5 per deployed ship |
| Korrin's Signals Discipline | x2 friendly rating, x0.5 enemy rating |

Not counted: the Howler and Headache ECM suites do not use ECM rating.

### What A looks like in practice

- **Enemy ECM is usually 0.** None of the 447 vanilla variants or the 124 Draconis variants fit
  `ecm`. Against these fleets A = min(T, 10). Reaching the cap takes about 60 OP of packages across
  the deployed fleet, or two jammers.
- **Contested fights** (Remnants, Tri-Tachyon, many modded factions) hit steep diminishing returns,
  and A never quite reaches the cap. At cap 10:

```
E\T    4   8  10  12  16  20  24  32  40
0      4   8  10  10  10  10  10  10  10
3      2   6   8   8   8   9   9   9   9
5      2   5   7   7   8   8   8   9   9
8      1   4   6   6   7   7   8   8   8
12     1   3   5   5   6   6   7   7   8
16     1   3   4   4   5   6   6   7   7
```

- **Jammers only appear in larger battles.** A battle has objectives only when the smaller fleet is
  over 100 DP (`maxNoObjectiveBattleSize`). There are then 3 or 4 objectives, drawn from a pool
  with at most 2 Sensor Jammers (`BattleCreationPluginImpl.java:87-130, 538+`).
- **Korrin plus a Signals XO** keeps A near the cap even in contested fights. This is accepted:
  Korrin is unique, and A is the whole point of the tree. As a result, **no Signals skill may touch
  ECM rating or `eccmChance`**, so the two don't stack further.

## Skill tree

Layout follows SiC's Automated: an origin, 6 core skills (`canChooseMultiple = true`, 0 required,
sound `combat2`), 2 advanced skills (`canChooseMultiple = true`, 2 required, `combat3`), then the
capstones (`canChooseMultiple = false`, 4 required, `combat4`). A maxed XO has the origin, 4 picks
from core and advanced, and 1 capstone. The advanced tier was added after validation: Target
Painting moved up from core and was buffed (+A% to +1.5A% missile damage), and Crosslink is new.

Each formula is a multiple of A chosen so the value at the cap is a whole percent (tooltips quote the cap). **Since 2026-10-31 every core and advanced line sits slightly above its closest vanilla or SiC comparable at A = 10**, so a fleet at max ECM gets more from the tree than from those sources; lines already above (Ghost Contacts maneuverability, Target Painting damage) and Crosslink (no comparable) were left alone. The author then kept the origin at +5% (matching Iron Sight, with missiles as its edge) and Ghost Contacts speed at +15% (matching Hunting Grounds, but fleet-wide), and made Hardened Emitters hull-size tiered so smaller ships get more. Capstones were not touched. Effects are
pitched so that none comes out below 10% at the cap, because smaller changes can't be felt
(`docs/BALANCE.md` §3).

| Slot | Skill | Formula | At A = 10 | Closest comparable |
|---|---|---|---|---|
| Origin | **Signals Doctrine** | +A/2% weapon range, all weapons including missiles | +5% | Iron Sight: +5% non-missile range, always on |
| Core | **Ghost Contacts** | +1.5A% top speed, +2A% maneuverability | +15% / +20% | Hunting Grounds: +15% / +10%, frigates and destroyers only |
| Core | **Hardened Emitters** | Shield damage taken by hull size: -2.5A% frigates, -2A% destroyers, -1.5A% cruisers, -A% capitals (stations and other sizes use the capital value) | -25% / -20% / -15% / -10% | Field Modulation: -15% shield damage, per officered ship; Optimised Shields: -25% upkeep, +5% hard-flux dissipation |
| Core | **Fire-Control Spoofing** | Enemy: -3A% weapon turn rate, -2.5A% projectile speed, +2.5A% weapon recoil (per-shot and max) | -30% / -25% / +25% | Trapped Prey: +20% enemy recoil, conditional; Iron Sight +25% turn rate; Stabilised Targeting +20% projectile speed |
| Core | **Seeker Blinding** | Enemy missiles: -2.5A% speed, -3.5A% maneuverability | -25% / -35% | Surefire Impact (+20% speed, +30% maneuverability), mirrored |
| Core | **Interlock** | +3.5A% damage against missiles and fighters, +3A% weapon turn rate (all weapons; no stat targets PD weapons specifically) | +35% / +30% | Mobile Defenses: +30% against fighters and missiles (fighters only); Iron Sight +25% turn rate |
| Core | **Comms Disruption** | Enemy: +3.5A% system cooldown, -3.5A% charge regeneration, -3A% objective capture speed (`SHIP_OBJECTIVE_CAP_RATE_MULT`) | +/-35% / -30% | System Proficiency: -33% own cooldown; vanilla Electronic Warfare: x5 own capture rate |
| Advanced | **Target Painting** | +1.5A% missile damage; +3.5A% missile speed, maneuverability and HP | +15% / +35% | Surefire Impact: +10 / +20 / +30 / +30 |
| Advanced | **Crosslink** | +A% damage to cruisers, +2A% damage to capital ships (lowered from 1.5A / 2.5A as a precaution) | +10% / +20% | - |
| Capstone | **Overclocked Arrays** | +5 to the owning fleet's ECM cap (raised from +3) | A up to 15 (every A skill +50%) | Limit Breaker / Doctrine Tactics: raise the aptitude's own ceiling |
| Capstone | **Full Spectrum** | +1.5A% damage dealt by ballistic, energy and missile weapons (was a flat +10% only while A was at the cap) | +15% | Officer Training: +10% range and +10% damage resistance on officered ships |

### The capstone choice

Both were buffed after comparing with SiC's capstones (Officer Training, Leader of the Pack,
Distribution Tactics, Limit Breaker), which give large or multiple bonuses. The first versions
(+3 cap; flat +10% damage only at the cap) were too thin.

- **Overclocked Arrays** rewards **heavy ECM investment**: it only helps once the fleet's rating
  exceeds 10. It applies to the owning fleet only, so an NPC Signals officer can raise its own
  fleet's cap. Example: T = 24 against E = 3 gives A = 9 at cap 10, but A = 13 at cap 15.
- **Full Spectrum** rewards **any** ECM: it scales like every other skill, so it no longer
  switches off when the enemy fields some ECM. It is the safe pick for fleets that can't push
  their rating past 10.

The two capstones are exclusive, so Full Spectrum's cap is always 10.

### Tuning watch-list

- **Target Painting** sits close to Surefire Impact (Warfare), and the two stack. Moving it to
  the advanced tier at +15% missile damage was meant to make it clearly the stronger of the two.
- **Crosslink** with Full Spectrum is +38% against capitals at cap (1.20 x 1.15, the two are
  separate stats). Started at 15%/25% and was lowered pre-emptively; raise it back if it can't be felt.
- **Comms Disruption** went from 2A to 3.5A in the 2026-10-31 pass. At Overclocked Arrays' A = 15 that's -52.5% enemy regen; watch it.
- **Recoil and capture speed** (added 2026-10-31 for the 0.8.0 TODO). The TODO asked for an
  enemy *autofire accuracy* debuff, but `Ship.getAimAccuracy()` is `2 - clamp(autofireAimAccuracy, 0, 1)`
  with the stat's base at 0, so a debuff there only strips skill bonuses (Gunnery Implants etc.)
  and does nothing to a plain ship. Recoil was used instead; it also hits player-aimed fire.
  Capture speed is 3A because it only matters in battles with objectives (smaller fleet over 100 DP),
  and it is small next to vanilla Electronic Warfare's x5.
- **Capstone balance.** Overclocked Arrays (+50% on everything, but needs rating 15) against Full
  Spectrum (+15% damage at rating 10). Watch which one players and NPCs end up with.
- **Origin range includes missiles.** This mirrors vanilla ECM and is the origin's edge over Iron
  Sight.

## Rejected along the way (and why)

- **A as the raw rating difference** (ours minus theirs): it doesn't match the number players see.
  Vanilla's inflicted penalty is free to display and already familiar.
- **Origin doubles the ECM Package bonus**, optionally with +5 cap for both sides: it made A cheap
  to max (30 OP). Raising the enemy's cap also meant editing an enemy `PersonAPI` mid-combat.
- **A separate Signals scale** (ship rating capped at 10 plus jammers, full value at 20): it forced
  jammers, but small battles have no objectives, so most fights would run at 50%.
- **Burn-Through** (halving the enemy ECM penalty on our ships), first as a core skill and then as
  the origin: it would stack with Korrin's skill, which is already very strong.
- **Persistent Jamming** (A counts as at least 5): replaced by the Overclocked Arrays / Full
  Spectrum pair.
- **Other core candidates not taken:** Spoofed Telemetry (enemy fighter replacement rate), Phase
  Interference (enemy phase upkeep), Fire-Control Uplink (own ballistic projectile speed and recoil).

## How SiC works (what we build against)

- **Data files:**
  - `data/config/secondInCommand/SCAptitudes.csv`, with columns
    `id,name,categories,spawnWeight,color,tags,order,plugin`
  - `SCSkills.csv`, with columns `id,name,iconPath,npcSpawnWeight,plugin`
  - an `executive_officer_<aptitudeId>` post in `data/world/factions/default_ranks.json`
- **`SCBaseAptitudePlugin`:** `getOriginSkillId`, `createSections` (using `SCAptitudeSection`),
  `getNPCFleetSpawnWeight(data, fleet)`, `getMarketSpawnweight(market)`,
  `getCryopodSpawnWeight(system)`, and `addCodexDescription`.
- **`SCBaseSkillPlugin`:** works like a hullmod and is a singleton, so it **must not hold state**.
  Its hooks are:
  - `applyEffectsBefore/AfterShipCreation`
  - `applyEffectsToFighterSpawnedByShip`
  - `advanceInCombat`
  - campaign `advance`
  - `onActivation` / `onDeactivation`
- **`SCData`** is per fleet (player and NPC alike). Key members are `isPlayer`, `isSkillActive(id)`,
  `getOfficerForAptitude(id)`, `getActiveOfficers()`, and `commander`. Outside skill plugins, get
  it with `SCUtils.getFleetData(fleet)` or `SCUtils.getPlayerData()`.
- **Combat status:** SiC has no shared framework (we use one line from `SignalsCombatManager`). Each skill calls
  `engine.maintainStatusForPlayerShip(key, icon, title, text, isDebuff)` itself, gated on
  `ship == engine.playerShip`, using vanilla `graphics/icons/hullsys/*` icons (see
  `StrikeTacticsScript.kt`, `TogetherAsOne.kt`). Engine-wide logic is registered as a plugin in
  `settings.json` (`"SCCombatHandler"`).
- **XP:** levels 1-5 at 100k / 200k / 500k / 1.5M / 2.5M, one skill pick per level.
- **Optional dependency:** SiC only reads our CSVs when it is loaded, and nothing outside the
  plugin classes references SiC. No `isModEnabled` guard is needed unless we add code that runs
  without SiC.

## Implementation plan (steps 1-6 done, 7 pending)

1. Add `SecondInCommand.jar` as an IntelliJ library (`.idea/libraries/`), alongside LunaLib and
   the others. **Done.**
2. Add the CSV rows, the `default_ranks.json` post and placeholder icons. **Done.**
3. Write `AptitudeSignals` (Java) with the section layout above. **Done**, including the skill
   classes with tooltips.
4. **Done:** `SignalsCombatManager`, one per combat engine (`getOrCreate`, stored in engine custom
   data and added with `engine.addPlugin`). It is not registered in `settings.json`.
   - **Registration.** `SignalsSkill.applyEffectsAfterShipCreation` registers the ship and skill,
     but only in `GameState.COMBAT`. The ship's owner is read on the next frame rather than at
     registration, in case it isn't final yet. Once a side has a skill, it keeps it for the rest of
     the battle.
   - **Updates, every 0.5s.** The manager recomputes both sides' A and maximum with vanilla's
     formula, then calls `applyAdvantage` on every non-fighter, non-hulk ship:
     - Own-side skills use the owning side's A.
     - Debuffs (`affectsEnemy()`) use the owner's A after each target ship's ECCM, copied from
       `ElectronicWarfareScript.applyPenalty`. So the ECCM Package resists Signals debuffs exactly
       as it resists the range penalty.
     - Modifiers are re-applied every update, including at 0, so they fall off as A drops.
   - **Status line,** maintained every frame: title "Signals", text "X% ECM advantage", with
     "(max)" at the cap. Vanilla's EW icon. Shown only if the player's side has a Signals skill.
5. **Done:** Overclocked Arrays modifies `data.getCommander()`'s `ELECTRONIC_WARFARE_MAX` in
   `onActivation` / `onDeactivation`. Still to check in game that SiC's `clearCommanderSkills`
   doesn't clear the modifier on NPC fleets. From the source it only lowers blacklisted skill
   levels.
6. **Done:** recruitment weights as named constants in `AptitudeSignals`. The first values (x4 and
   1.5) were too rare to notice in play, so they were raised:
   - spawn weight 0.25, multiplied by 12 at Draconis markets (3.0), 0 at other markets and in
     cryopods
   - NPC fleets roll it at 3.0 for Draconis and 0.25 for everyone else
   - FortySecond and AIO fleets always get it, via `guaranteePick` (below)

   These odds come from simulating SiC's pickers with its default settings (Normal comm rarity, no
   4th NPC slot). Competitors are about 11.8 market weight from the base aptitudes, and about 7.5
   NPC weight on a typical Draconis fleet.
   - **Markets.** SiC re-rolls every market's XOs only at month end
     (`ExecutiveOfficerCommAdder`): 85% of markets get one, and 55% of those get a second.
     - x12 gives about 25% per Draconis market per month, and about 69% that one of the 4 has it.
     - The old x4 gave about 10% and 35%.
   - **Fleets.** Most fleets roll 1 aptitude (about 1 skill per 22 FP; `NPCOfficerGenerator`).
     - 3.0 gives about 28% at 40 FP, 35% at 80 FP, 55% at 150 FP and 65% at 250 FP.
     - The old 1.5 gave about 17%, 21%, 36% and 44%.
   - **Guaranteed fleets.** `SCBaseAptitudePlugin.guaranteePick(fleet)` returning true makes
     `NPCOfficerGenerator` take the aptitude before the weighted roll, using one of the fleet's
     aptitude slots. Every generated fleet gets at least 1 skill, so every FortySecond and AIO fleet
     has a Signals XO (stations included) unless the player turns off `sc_canNPCsSpawnWithSkills`.
     Signals has no category, so it excludes no other aptitudes from the fleet's other slots.
     Weights were tried first (9 and 250) and dropped: tripling a weight doesn't triple the rate.
   - **Gotcha: SiC rolls at first inflation, not at spawn.** `NPCFleetInflater` creates SCData
     lazily (player nearby or interaction), so `guaranteePick` sees the fleet's faction at that
     point. `XLII_HighCommand` detachments are built as FortySecond, then `setFaction` to the
     market's (Draconis), so they're identified by `XLII_HighCommand.DETACHMENT_KEY` in fleet
     memory instead. The constant lives in HighCommand because that class must load without SiC.
   - Confirmed in game: FortySecond detachments and AIO fleets both get Signals.
   - **Markets need a month end.** `ExecutiveOfficerCommAdder` only places XOs on
     `reportEconomyMonthEnd`, so a fresh save has no comm-directory XOs anywhere until the first
     month rolls over. To test without waiting, run its month end from the console (Console
     Commands `runcode`):
     `for (Object l : Global.getSector().getListenerManager().getListeners(second_in_command.scripts.ExecutiveOfficerCommAdder.class)) ((second_in_command.scripts.ExecutiveOfficerCommAdder) l).reportEconomyMonthEnd();`
7. **Validate in game** with the F3 LunaLib debug snippets: spawn the officer and grant XP, then
   check:
   - A and the status line match vanilla's
   - registration resolves to the correct side, both for the player and for an NPC Signals officer
   - the Overclocked Arrays cap shows in vanilla's line

   **Debug readout** (`draconisSignalsDebug`, Debug tab, default off). `SignalsCombatManager` then
   adds three status lines and logs each registration (`Signals: <ship> registered on side N`):
   - *sides*: each side's A/max and skill count, relative to the player
   - *your ship*: every Signals effect the manager applied to the player ship
   - *target* (R key): the same for the targeted ship, marked red when it's an enemy

   `+Name A` is a buff from the ship's own side and `-Name A` a debuff from the other side (A after
   ECCM). Correct sides means: own buffs and enemy debuffs on your ship; enemy buffs and your
   debuffs on an enemy target. An AIO or FortySecond fleet is a guaranteed Signals opponent.
   The manager only exists once some ship registers a Signals skill, so a battle with no Signals on
   either side shows nothing.

   - Confirmed: the advanced tier stays locked until 2 picks and counts toward the capstones' 4.

   **Results so far** (vs a FortySecond detachment, player without Signals):
   - Confirmed: all 7 enemy ships registered on side 1, none on side 0.
   - Confirmed: enemy A = 2/10, matching vanilla's "Enemy ECM rating 2%" line.
   - Confirmed: the player ship carried exactly the enemy's two debuffs (-Seeker Blinding 2,
     -Comms Disruption 2) and no buffs.
   - Fighters are skipped, as vanilla's `applyPenalty` skips `isFighterWing()`. The readout says so.
   - Confirmed: an enemy ship target (Tianlong) carried exactly its own side's three buffs
     (+Target Painting 2, +Ghost Contacts 2, +Signals Doctrine 2) and none of its debuffs.
   - Confirmed (player with Signals + Overclocked Arrays vs pirates): sides read you 5/13, enemy
     1/10. Vanilla showed "ECM rating 6%, -5% enemy weapon range" and "Enemy ECM rating 2%, -1%",
     i.e. round(min(6,13)*6/8) = 5 and round(min(2,10)*2/8) = 1, so A matches on both sides and the
     cap reads 13. Player ship carried only its own buffs; an enemy Hound carried -Seeker Blinding 5
     (no ECCM). The status line read "5% ECM advantage", correctly without "(max)".
   - Cosmetic: the readout lists Overclocked Arrays as "+Overclocked Arrays 5.0" although its
     applyAdvantage is a no-op (it works through the cap).
   - Checked in code, not in game: SiC's `clearCommanderSkills` can't remove the NPC cap. It only
     zeroes blacklisted vanilla skill levels (no stat modifiers), and runs once in `SCData.init`
     before `setOfficerInSlot` fires `onActivation`.
   - Kori Station registered with the detachment's exact 5 skills; unexplained, not harmful.
   - FortySecond reached only A = 2 (20% strength). See the ECM-supply item under Open.

## Codex text conventions

`AptitudeSignals.addCodexDescription` follows SiC's aptitude format (one paragraph opening "<Name>
is a ... aptitude", highlighting the aptitude name) and the mod's nomenclature: "the Alliance" /
"Alliance worlds" rather than "Draconis", the faction display names ("XLII Battlegroup", "Alliance
Intelligence Office"), "ECM rating" and vanilla's "ECM Package". Highlights go on the name, the
scaling term ("ECM advantage") and values. The XLII Signal Corps is existing lore from the gate-log
questline (`rules.csv`, `XLII_gateLog1`).

Skill tooltips follow SiC's skill format: a main line entirely in highlight colour ("Scales with
the fleet's ECM advantage*, up to:"), `"   - "` sub-lines in text colour with only values
highlighted (sign included: pass `"+10%"` via `atCap("+", ...)`, never `"+%s"`), values quoted at the 10% maximum, and a gray `*` footnote modelled on SiC's
Electronic Warfare footnote ("up to a maximum of 10%. ... Does not apply to fighters."). Enemy
debuff skills add an ECCM sentence; Overclocked Arrays says effects pass their listed values
(up to 150%).

## Open

- Guaranteed Signals fleets (FortySecond, AIO) field almost no ECM: no variant fits an ECM
  Package. Recommended fix: ECM on some of their variants, rather than the tree granting rating.
  Investigation of faction-only S-modded variants:
  - **Selection.** `Faction.getBaseValidEntries` (obf) walks `default_ship_roles.json` entries,
    keeps those whose hull the faction knows, and for hulls listed in `variantOverrides` uses the
    override weight (variants missing from the map are skipped). Overrides only filter role
    entries; a variant must be in roles to spawn at all.
  - **Exclusivity.** FortySecond flies `_fortysecond` skin hulls only it knows, so role entries on
    those hulls are FortySecond-only for free. AIO flies the shared `XLII_ship_bp` hulls, so AIO
    role entries would also be picked by Draconis (and anyone else who knows the hulls).
  - **S-mods.** `DefaultFleetInflater` rebuilds every NPC ship via `CoreAutofitPlugin.doFit`, which
    re-adds the variant's `sMods` as normal hullmods and only builds in the most OP-expensive
    ones. Authored S-mods survive only if the variant has the tag `no_autofit_unless_player`
    (or `no_autofit`), which skips inflation for that ship: no d-mods, no weapon randomization,
    exact loadout.
  - `goalVariant` only decides whether the player sees it as an autofit goal; omit it.
  **Done**, generated by `tools/py/ew_variants.py` (dry run by default, `--write` to apply; safe to
  rerun, it replaces its own earlier output). `tools/py/variant_op.py` reports any variant whose OP
  doesn't add up. Rerun the generator after adding or changing a Draconis or FortySecond role variant.
  - S-mods: `ecm` always; `eccm` too if the hull has a large missile-capable mount or 2+ medium
    ones (MISSILE/COMPOSITE/SYNERGY/UNIVERSAL). Listed in `hullMods`, `permaMods` and `sMods` like
    vanilla's `legion_xiv_Automated`. Tag `no_autofit_unless_player`, no `goalVariant`.
  - AIO: 27 skins `data/hulls/skins/XLII_<hull>_aio.skin` (base tags minus `XLII_ship_bp` and
    `codex_unlockable`, plus `XLII_aio_bp`, `no_dealer`, `hide_in_codex`; name "<Hull> (AIO)").
    47 variants `data/variants/aio/AIO_<hull>_<Name>.variant`, one per Draconis role entry, added
    beside it in `default_ship_roles.json` at the same weight. `XLII_intelligence_office.faction`
    now knows/prioritises `XLII_aio_bp` (plus the base Alsafi civilians).
  - FortySecond: 9 variants `data/variants/fortysecond_exclusive/FortySecond_<hull>_Elite_ECM`,
    which *replace* the player-facing `FortySecond_*_Elite` entries in roles. The originals stay
    as goal variants for the player's autofit.
  - New Draconis role entries need an AIO twin (rerun the generator), or AIO won't field them.
  - `no_autofit_unless_player` also skips the inflater's `averageSMods` (both factions spawn with
    averageSMods 7, which autofit clamps to 3 S-mods). So every variant is topped up to 3 S-mods
    the way `CoreAutofitPlugin` picks them: its own eligible hullmods by OP cost for the hull size
    (skipping built-ins and `no_build_in`), then autofit's fallback list (Flux Distributor, Flux
    Coil, Reinforced Bulkheads / Hardened Subsystems, Blast Doors).
  - Built-in hullmods cost no OP, so the OP freed by converting a variant's own hullmods is spent
    like autofit's S-mod path: vents up to the hull-size max (10/20/30/50), then capacitors.
    OP accounting matched all 88 original variants at exactly 0 spare once it handled two
    quirks: skip built-in weapon slots and mods, and Heavy Ballistics Integration (`hbi`, -10 OP
    per large ballistic). Weapon size and mount type come from the `.wpn` files; the `type` column
    in `weapon_data.csv` is the damage type (the Mjolnir is a ballistic dealing energy damage).
    A few variants keep 1-5 spare OP because both vents and caps are maxed.
  - Needs a new save: faction ship knowledge is stored in the save.
  - Variant folders must be exactly one level under `data/variants/`: the loader doesn't recurse
    further (`fortysecond/exclusive/` crashed at startup with "Ship hull variant ... not found").

- How "enemy" debuffs should behave in battles with allied fleets on either side.
  `ElectronicWarfareScript` assumes sides 0 and 1, and so will we.
