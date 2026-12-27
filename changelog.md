Version 0.7.92 (Save-compatible with 0.7.9)

BUG FIXES:
- Fixed owning 2 or more colonies (or Nexerelin outposts) silently adding maximum monthly Colony Crisis points (+60) even with no AI cores installed.
  - The Draconis colony crisis factor now contributes its actual AI core progress (0 with no cores installed) instead of a fixed 100.
  - Commissioned players and Nexerelin allies no longer accrue Draconis Colony Crisis progress or trigger the AIO assessment.

Version 0.7.91 (Save-compatible with 0.7.9)

BUG FIXES:
- Fixed a crash when Draconis fleets were given AI cores after the game had been saved in the same session.
  - Saving clears the officer list on fleets with no officers, and the monthly AI core sweep then crashed on them.
- Fixed a battle crash when another mod puts a null key into the combat engine's custom data.
  - Affected the mist cloud plugin and the SLAP-ER missile AI.
- Fixed the DDA colony crisis being triggerable with zero AI cores installed. Thanks to Camellia895 for the fix.
  - The Alliance Intelligence Office can no longer be selected by the hostile activity system without at least one
    AI core in a player industry or administrator, and with zero cores installed the assessment holds its value
    instead of advancing.

Version 0.7.9 (Save-compatible with 0.7.8)

NEW CONTENT:
- NEW: Errakis-class Mk.II - sillier than ever :)
- NEW: Stellar Array interactions - the three arrays orbiting Fafnir can now be surveyed.
  - A separate survey at each array, in any order, each turning up a different piece of what they are.
- NEW: Fafnir Approach Beacon - a warning beacon sits in hyperspace on the core-ward edge of the Rift.
  - Carries an Alliance interdiction loop over the original pre-Collapse hazard signal.
  - Appears in existing saves on load.
- NEW: First entry into the Rift now opens a short scene pointing at the Tri-Tachyon and Ring-Port
  channels that sell the Fafnir approach. Fires once, and only if you don't already have a way in.

BALANCE CHANGES:
- Rebalanced Tiangou:
  - Removed Arquebus missiles.
- Rebalanced Tianbang:
  - Removed 1/2 Billhook missiles.
- Rebalanced Alrakis-class:
  - DP 32 -> 28.
  - OP 175 -> 185.
  - Hull 9000 -> 10000.
  - Armor 850 -> 900.
  - Min Crew 225 -> 200.
  - Cost 135000 -> 120000.
- Rebalanced Errakis-class:
  - 2 x Medium Missile Mounts -> 2x Small Missile Mounts.
  - Max flux 6300 -> 7000.
  - Flux dissipation 380 -> 450.
  - Shield arc 160 -> 180.
  - Shield efficiency 1.3 -> 1.2.
  - DP 14 -> 11.
- Rebalanced Juni-class:
  - Breach Jammer:
    - Range increased 1800 -> 2000.
    - Self-damage taken 25% -> 10%.
    - Enemy damage taken 25% -> 35%.
- Pulsar Jammer: no longer costs flux per second while active.
- Rebalanced Misericorde Chaingun:
  - Damage/shot 80 -> 120.
  - Damage type Energy -> Fragmentation.
  - Impact 25 -> 5.
  - OP cost 22 -> 25.
  - Flux/shot 35 -> 30.
  - Spool up time 1.75 -> 2 seconds.
  - Spool down time 1.75 -> 1 second.
  - Now has a lower base accuracy.
  - Gets more accurate as it spools up.
- Rebalanced Razor Flak Cannon:
  - Damage 20 -> 18.
  - Flux 10 -> 4.
  - Range 600 -> 700.
  - Ammo/sec 200 -> 100.
  - Reload size 20 -> 40.
- Montante Autocannon:
  - Flux 275 -> 205 (I forgor).
- Flamberge Mass Driver: now an energy weapon, and fits hybrid mounts.
- Rebalanced the shield-piercing EMP on the Shashka Mass Driver and Scimitar-class Torpedo:
  - EMP damage on a pierce: flat 500 -> 150% of the weapon's base damage.
  - Pierce chance now tracks the target's hard flux level directly, and respects shield-pierce modifiers.
- Rebalanced Hankyu-class Torpedo (all variants):
  - Blast radius 350 -> 175.
  - Full-damage core radius 150 -> 75.
- Draconis Intelligence Office fleets are far heavier than before:
  - Officer quality 3 -> 7.
  - Ship quality 2 -> 5.
  - Fleet size 1 -> 5.

MINOR IMPROVEMENTS:
- Improved FX of the Hankyu, Halberd and Scimitar Torpedos.
- Added FX to the Swordbreaker.
- Fixed some Lore inconsistencies.
- Draconis capital ships now hold their warp-in until the rest of their fleet has deployed, and arrive behind their own line instead of alongside the enemy.
- A small number of Draconis capital ships now warp in wide of the enemy formation and close from the flank.
- The three Fafnir stellar mirrors are now named Stellar Array Alpha, Bravo and Charlie instead of sharing one name.
- Shaowei-class now shows up more often in Draconis medium combat fleet slots (0.1 -> 0.25).
- Blind Eye and the Fafnir access contracts now put a location marker on the sector map for the
  current objective.

BUG FIXES:
- Fixed Draconis capital ships warping in on top of other ships or stations, destroying them or themselves.
  - Arrival points are now checked for clearance against every hull on the field, stations included, and rechecked at the moment of arrival.
- Fixed capital ships being targetable and damageable while held off the map waiting to warp in.
- Fixed Ghost Echo copies sometimes remaining as completely invisible ships that could still be targeted and damaged.
- Fixed Ghost Echo copies of Draconis capital ships vanishing off the map for the first seconds of their existence.
- Fixed Ghost Echo copies fading out four times faster than intended.
- Fixed destroyed Ghost Echo copies being offered as recoverable salvage after the battle.

Version 0.7.8 (Save-compatible with 0.7.7)

BALANCE CHANGES:
- Shaowei: added built-in Phase Field hullmod.
- Rebalanced Shaowei:
  - FP 22 -> 16.
  - Armor rating 400 -> 600.
  - Max flux 8000 -> 7500.
  - Max speed 140 -> 105.
  - Acceleration 90 -> 85.
  - Deceleration 90 -> 60.
  - Max turn rate 50 -> 40.
  - Turn acceleration 60 -> 40.
  - Phase upkeep 0.05 -> 0.04.
  - Base value 100000 -> 90000.
  - Peak CR time 300 -> 360.
  - DP (deploy) 35 -> 20.
  - DP (maintenance) 35 -> 20.
- Rebalanced Jufeng-class:
  - Shield arc 10 -> 30.
- Rebalanced Sunsetter-class
  - Hull 30000 -> 20000.
  - Armor 1500 -> 1000.
- Rebalanced Shangshu Strike Bomber:
  - Number 2 -> 3.
  - Refit 25 -> 20.
- Rebalanced Cestus Gun Launcher
  - Damage 300 -> 350.
  - EMP damage 500 -> 350.
  - Ammo 40 -> 80.
- Rebalanced Hankyu-class Torpedo (all variants):
  - Damage 3000 -> 2000.
- Rebalanced Hankyu-class Torpedo (ship & pod variants):
  - Proj hitpoints 750 -> 350.
- Rebalanced Hankyu-class Torpedo Pod:
  - Burst delay 0.1 -> 0.3.
- Rebalanced Scimitar-class Torpedo:
  - Hits on shields now arc.
- Rebalanced Razor Flak Cannon:
  - Damage 25 -> 20.
  - OP 8 -> 9.
  - Flux 2 -> 10.
  - Added charges:
    - Ammo 400.
    - Ammo/sec 200.
    - Reload size 20.
- Montante Autocannon:
  - Damage 325 -> 245.
  - Chargedown 1 -> 0.75
- Particle Burst Lance:
  - Damage/sec 1250 -> 850.
  - OP 9 -> 11.
- Rebalanced Shashka Mass Driver:
  - Hits on shields now arc.
  - Type ENERGY -> HYBRID.
  - Damage 1000 -> 1400.
  - Range 700 -> 900.
  - Chargeup 3 -> 2.
  - Turn rate 14 -> 18.
- Rebalanced Flamberge Mass Driver:
  - Hits on shields now arc.
  - Range 900 -> 1200.
  - Flux 5000 -> 4000.

MINOR IMPROVEMENTS:
- Moved Fafnir system, hopefully a little out of the way of everything.
  - It's kind of hard to find empty space, in space...
- DRACON threat score's war factor now scales with diminishing returns per hostile faction, instead of a flat amount each.
  - Should stop heavily-modded faction lists from permanently pinning DRACON at DEAD LIGHT.
- Moved Shashka Mass Driver and Flamberge Mass Driver tooltip text.

Version 0.7.7 (Save-compatible with 0.7.6)
NEW CONTENT:
- NEW: Shashka Mass Driver - medium energy strike weapon.

BALANCE CHANGES:
- Rebalanced Draconis Hull:
  - CR loss after Peak performance 25% -> 50%.

- Rebalanced Pojun:
  - Max flux 8000 -> 7000.
- Rebalanced Rastaban:
  - Shield type: Front -> Omni.
- Rebalanced Jufeng:
  - Armor rating 750 -> 600.
    - Armor Modules:
      - Armor rating 1500 -> 750.
      - Hhull 10000 -> 7500.
- Rebalanced Juni:
  - Armor rating 900 -> 700.
  - Max speed 85 -> 90.
  - Shield type: Front -> Omni.
- Rebalanced Nushi:
  - Armor rating 1000 -> 750.
  - Max speed 85 -> 90.
- Rebalanced Nushi Mk.II:
  - Armor rating 1000 -> 750.
  - Max speed 85 -> 90.
- Rebalanced Alrakis:
  - Armor rating 1100 -> 850.
  - Flux dissipation: 625 -> 575.
  - Max speed 65 -> 70.
- Rebalanced Dziban:
  - Armor rating 1100 -> 850.
  - Max speed 60 -> 65.
- Rebalanced Altais:
  - Flux dissipation 1200 -> 1000.
  - Armor rating 1000 -> 750.
  - Max flux 20000 -> 17000.
  - Max speed 60 -> 70.
  - Shield type: Front -> Omni.
- Rebalanced Tianlong:
  - Armor rating 1000 -> 750.
  - Max speed 75 -> 85.
- Rebalanced Tianlong Mk.II:
  - Armor rating 1000 -> 750.
  - Max speed 75 -> 85.
- Rebalanced Jufeng:
  - Armor rating 1000 -> 750.
  - Max speed 55 -> 60.
- Rebalanced Kuma:
  - Armor rating 1000 -> 750.
  - Max flux 22000 -> 18000.
  - Max speed 45 -> 50.
- Rebalanced Alwaid:
  - Armor rating 950 -> 700.
  - Max speed 45 -> 55.
- Rebalanced War Emergency Power (Thorne, Tianbang, Shangshu, Tiangou):
  - Removed shield/armor/hull/EMP damage reduction while active; the system now only affects speed and time dilation.
- Rebalanced Juza:
  - Armor rating 1100 -> 850.
  - Max speed 35 -> 40.
  - Shield type: Front -> Omni.
  - 2x medium mounts: Ballistic -> Hybrid.
- Rebalanced Tiangou:
  - Max flux 2500 -> 700.
  - Flux dissipation 250 -> 220.
  - FP 20 -> 9.
  - DP 30 -> 21.
  - Refit time 30 -> 24.
- Rebalanced Claymore Railgun (Fighter):
  - Flux/shot 850 -> 400.
  - Chargedown 4.75 -> 5.75.
  - Damage 500 -> 1000.
- Rebalanced Tianbang:
  - Max flux 2000 -> 700.
  - FP 18 -> 9.
  - DP 23 -> 22.
- Rebalanced Thorne:
  - Removed shield.
  - Max flux 2000 -> 550.
  - Flux dissipation 200 -> 130.
  - Armor rating 125 -> 90.
  - Max speed 500 -> 380.
  - FP 12 -> 9.
- Rebalanced Shangshu (Strategic Bomber):
  - Max flux 1000 -> 700.
  - FP 12 -> 9.
  - DP 24 -> 21.
- Rebalanced Aldibain:
  - Max flux 1000 -> 500.
- Rebalanced Eldsich:
  - Hitpoints 350 -> 440.
  - Armor rating 25 -> 60.
- Rebalanced Tianyi:
  - Now carries a built-in Blackout Jammer.
  - No longer rapidly reforms or attacks at an angle.
- Rebalanced Grumium (Bomber):
  - Turn acceleration 60 -> 95.
- Rebalanced Grumium (Fighter):
  - Turn acceleration 60 -> 200.
- Renamed Flamberge Coilgun -> Flamberge Mass Driver.
- Rebalanced Flamberge Mass Driver:
  - Chargedown 6 -> 9.
- Rebalanced Micro Bardiche Launcher:
  - Ammo 100 -> 50.
  - Burst Delay: 0.3 -> 0.4.
  - Chargedown 4 -> 5.
  - Projectile speed 400 -> 325, launch speed 200 -> 400.
  - Flight time 16 -> 12.
- Rebalanced Bardiche MRM Launcher:
  - Ammo 400 -> 200.
  - Flight time 16 -> 12.
  - Projectile speed 400 -> 325, launch speed 200 -> 400.
  - Chargedown 5 -> 6.
  - Burst Delay: 0.2 -> 0.3
- Rebalanced Bardiche MLRS Launcher:
  - Ammo 600 -> 300.
  - Chargedown 6 -> 9.
  - Flight time 16 -> 12.
  - Burst Delay: 0.1 -> 0.2.
  - Projectile speed 400 -> 325.
- Rebalanced Naginata MLRS Launcher:
  - Damage 2500 -> 1500.
  - Impact 125 -> 75.
  - Chargedown 25 -> 20.
  - Burst Delay: 0.5 -> 0.35.
  - Flight time 18 -> 14.
  - Projectile speed 350 -> 400.
  - Projectile hitpoints 350 -> 600.
- Rebalanced Kestros Autocannon:
  - Damage 40 -> 30.
  - Flux/shot 20 -> 15.
- Rebalanced Razor Flak Cannon:
  - Turn rate 400 -> 90.
- Rebalanced Estoc Flak Cannon:
  - Turn rate 150 -> 160.
- Rebalanced Rapier Autocannon:
  - Damage 160 -> 150.
  - Turn rate 60 -> 16.
- Rebalanced Culverin Coilgun:
  - Turn rate 20 -> 9.
- Rebalanced Cestus Gun Launcher:
  - Flight time 750 -> 500.
  - Turn rate 20 -> 12.
- Rebalanced Halberd-class Torpedo (all variants):
  - Damage 5000 -> 4000.
  - Halberd-class Torpedo Pod: Tracking 16 -> 14.
- Rebalanced Hankyu-class Torpedo (all variants):
  - Damage 4000 -> 3000.
- Rebalanced Errakis:
  - FP 11 -> 12.
  - DP 12 -> 14.
  - Max speed 75 -> 70.
  - Acceleration 60 -> 55.
  - Shield efficiency 1.2 -> 1.3.
  - Shield arc 140 -> 160.
- Rebalanced Pojun
  - Max speed 100 -> 90.
  - 2x medium hardpoint mounts: Composite -> Ballistic.
  - 2x medium turret mounts: Ballistic -> Hybrid.
  - Rebalanced Apostate Jammer:
    - Reworked from an instant hijack into a dwell-based timer for each missiles.
    - Duration 0.5 -> 3, cooldown 6 -> 12.
    - Detection radius 1000 -> 1500 su.
    - Enemy missiles must now stay continuously within the detection radius for a short duration before converting; leaving the radius at any point resets their progress.
    - Added a target-lock marker on tracked missiles and an expanding/shrinking ring to show when the system's is about to start/end.
- Rebalanced Estoc Flak Cannon:
  - Min spread 0 -> 2.
  - Spread/shot 5 -> 6.
  - Spread decay/sec 5 -> 6.
- Rebalanced Flux Reactive Armor:
  - Now converts hull damage into Hard Flux instead of Soft Flux.
  - No longer disabled while the ship is overloaded.
  - Now converts 50% hull damage into 50% flux. Insead of 50% -> 25%.
- Rebalanced Shaowei:
  - Max flux 6000 -> 8000.
- Rebalanced Yunu:
  - Max flux 16000 -> 14000.
  - Flux dissipation 800 -> 600.
- Rebalanced Dziban:
  - Flux dissipation 900 -> 700.
- Rebalanced Tianlong:
  - Armor rating 1250 -> 1000.
  - Max flux 26000 -> 20000.
  - Flux dissipation 1350 -> 800.
- Rebalanced Tianlong Mk.II:
  - Armor rating 1250 -> 1000.
  - Max flux 26000 -> 20000.
  - Flux dissipation 1350 -> 800.
- Rebalanced Kuma:
  - Max flux 28000 -> 22000.
  - Flux dissipation 1100 -> 880.
- Rebalanced Alwaid:
  - Armor rating 1200 -> 950.
  - Max flux 25000 -> 20000.
  - Flux dissipation 1500 -> 950.
- Rebalanced Alwaid Prototype:
  - Armor rating 1250 -> 950.
  - Max flux 30000 -> 20000.
  - Flux dissipation 1200 -> 950.
- Rebalanced Emergency Repairs:
  - Charges 3 -> 2.
  - Cooldown 12 -> 16.
  
MINOR IMPROVEMENTS:
- Removed redundant preamble from the Hankyu's and Daikyu's descriptions.
- Improved the retreat Tranverse Jump FX.
- Transverse Jump charge-up no longer penalises turn acceleration.
- Renamed the Draconis XLII faction to the Draconis XLII Battlegroup.
- Updated the Draconis Intelligence Office's faction logo and crest.

BUG FIXES:
- Fixed Flux Reactive Armor rounding down damage into sub 0 damage, making it effectively immortal to low hit-strength weapons.
- Fixed Transverse Jump not refunding the Direct Retreat command point it consumes, effectively double-charging command points for retreating ships.
- Fixed missiles hijacked by the Apostate Jammer or Fortysecond's ECM Suite sometimes getting stuck harmlessly still aiming at their original target instead of being disabled, when their guidance couldn't be redirected (Gorgon/Gazer/Dragon/Hydra etc).

Version 0.7.6 (Save-compatible with 0.7.5)
BALANCE CHANGES:
- Juni: OP 130 -> 140.
  - Breach Jammer: Range 1500 -> 1800.
- Misericorde: Damage 70 -> 80.
- Kestros Autocannon: EMP 40 -> 0.
- Tianbang: Hitpoints 500 -> 600.
- Tianbang: Armor rating 100 -> 150.
- Tianbang: Max flux 2000 -> 1000.
- Tianbang: Flux dissipation 200 -> 100.
- Tiangou: Max flux: 3500 -> 2500.
- Tiangou: Flux dissipation: 350 -> 250.
- Tiangou: Hitpoints: 500 -> 600.
- Thorne: Range: 6000 -> 4000.
- Thorne: Max flux: 2500 -> 2000.
- Thorne: Flux dissipation: 250 -> 200.

MINOR IMPROVEMENTS:
- The Colony Crisis can no longer trigger if commisioned.
- Increased the Shadow Fleets spawn rate.
- Improved the AI's use of the Breach Jammer, Blackout Jammer, Apostate Jammer ship systems.
- Improved the Throne's sprite a little.

BUG FIXES:
- Shadow Fleets already spawned no longer progress the Crisis if commisioned.
- Fixed the Fafnir TT Courier, Fafnir Ring-Port, AIO operative reveal, and AIO payment negotiation bar contacts sometimes failing to show up even when their conditions were met.
  - These now reliably appear on your next bar visit once eligible, instead of depending on a random roll.
- Fixed the Fafnir TT Courier and Ring-Port arrival acknowledgements sometimes never appearing at Kori/Ring-Port, permanently stalling those deliveries.
  - This happened if you reached Fafnir without resolving the jump point credentials check (e.g. bypassing it) while still holding valid credentials. Existing saves stuck in this state will resolve it automatically the next time you dock at Kori/Ring-Port.

Version 0.7.5 (Save-compatible with 0.7.4)
BUG FIXES:
- Fixed crash related to the Jufeng's armor plates having the wrong file dir.

Version 0.7.4 (Save-compatible with 0.7.3)
NEW CONTENT:
- NEW: Jufeng-class Battlecruiser - a coilgun-focused capital built around a single Flamberge Coilgun.
  - Carries 4x built-in Gundao MLRS Launchers, the Flamberge Coilgun and two applique armor modules.
  - Shunt Drive ship system - a forward speed/acceleration surge.
  - Heavily inspired by Navarchy of Tania's Black Hawk!
- NEW: Pojun-class Heavy Destroyer - a successor to the Rastaban.
  - Built-in flux-reactive armor and the Apostate Jammer system.
  - Apostate Jammer (Signal Hijack) ship system - converts all enemy missiles within 1000 su to the player's control.
- NEW: Flamberge Coilgun - large energy strike weapon; charges up a beam, then detonates on impact.
- NEW: Gundao MLRS Launcher - large fragmentation suppression missile launcher, built into the Jufeng.

BALANCE CHANGES:
- Kuma: shield efficiency 1.2 -> 0.9, armor rating 45 -> 50, DP (deploy) & DP (maintenance) 45 -> 50, base value 450,000 -> 500,000.
- Tianlong / Tianlong Mk.II: base value 500,000 -> 450,000.
- Altais: base value 400,000 -> 325,000.
- Hankyu-class Torpedo (all variants): ammo/reload 1000 -> 750.
- Removed the req_military production tag from Errakis, Giausar, Shaobi, Shaowei, Eltanin, Juni, Nushi Mk.II, Alrakis, and Yunu - now buildable without a military market.
- Reworked Fafnir brute-force jump point entry:
  - SP cost 5 -> 3.
  - Reputation penalty is now applied immediately at transit instead of via a 3-day grace-period hostility timer (removed).
  - Transverse Jump reputation penalty floor -0.5 -> -0.25.

MINOR IMPROVEMENTS:
- Bardiche-family missiles no longer use a custom swarm AI; they now fly with standard missile guidance.
- Bardiche missile trail now has a subtle glow.
- Corrected Culverin flavor text (rail -> coil tolerances).

Version 0.7.3 (Save-compatible with 0.7.2)
BUG FIXES:
- Fixed a bug with not being able to withdraw from Fafnir's Jump Points.
  - (For real this time :sob:)

Version 0.7.2 (Save-compatible with 0.7.1)
MINOR IMPROVEMENTS:
- Reduced SP cost to enter Fafnir for the first time. 10 -> 5.
- Fixed some odd ship variants.

BUG FIXES:
- Fixed a bug with not being able to withdraw from Fafnir's Jump Points.

Version 0.7.1 (Save-compatible with 0.7.0)
MINOR IMPROVEMENTS:
- Made the AI Core raids a little less common, and added some variation to their targets.

Version 0.7.0
- WARNING: Breaking change - NOT compatible with saves from 0.6.12 or earlier.
  - Internal restructuring: Colony crisis system.
  - Corrected Yunu hull ID: XLII_eltanin_mk2 -> XLII_yunu.
  - Removed Tyl Drone Fighter.
  - Reworked the Fafnir system.

NEW CONTENT:
- NEW: Portait artwork for each of the major characters.
- NEW: Montante Autocannon - large kinetic autocannon (Uses old Fragarach sprite)
- NEW: Naginata MLRS Launcher - large guided torpedo salvo launcher.
  - Fires a burst of 3 guided torpedoes.
- REWORK: Colony crisis, replacing the old crisis system.
  - Threat score advances monthly based on AI core usage and DDA relations.
  - Four phases: WATCHING (0-34) -> ACTIVE_MEASURES (35-64) -> LIABILITY (65-99) -> INVASION (100).
  - Colony debuffs (accessibility and stability penalties) begin at WATCHING.
  - Industry disruptions begin at tracker >= 25, scaling in severity toward 100.
  - Shadow fleets spawn and scale during ACTIVE_MEASURES and above.
  - At tracker = 100 a punitive expedition is dispatched; defeating it resets the tracker.
    - Beating three strikes in a row completes the crisis and grants an armaments export bonus.
      - Reward is WIP. Not really sure what to give at this stage.
  - A deal is available from an Office intelligence agent at player colony bars.
    - This will suppress the crisis, as long as you pay the monthly 'tithe'.
    - Additionally, being commisioned also supresses the crisis.
- NEW: Sigma Octantis skill - Can now clone enemy ships.
  - "We call this a difficulty tweak."
- NEW: Blind Eye questline - Short questline. (SUPER WIP - content subject to change.)
    - Unlocks after reading the Fafnir Gate logs and discussing them with Fleet Admiral August.
    - An AIO agent makes contact at Ring-Port and briefs you on a covert assault mission.
    - Assault Ring-Port with marines to capture it for August's loyalist faction ahead of the AIO.
- NEW: Alrakis-class Carrier - a cruiser-class battlecarrier.
- NEW: Yinde-class Cruiser - an adanced highly mobile cruiser.
- NEW: AIO Operative - a post-Blind Eye contact available at Ring-Port bar who can exchange credits for story points.
  - Story point cost scale with purchase count per cycle, resetting each year.
- NEW: Prototype Draconis ships - 7 new hulls. (WIP - not yet player-obtainable.)
  - (Thuban, Rastaban, Giausar, Eltanin, Zhushi, Altais, Alwaid)
  - Old sprites from the original mod concept, by popular demand.
- NEW: Nuclear escalation - Draconis and the Forty Second upgrade to Daikyu weapons if the player fields 'nuclear arms'.
    - Uses an opt-in system. Use nukes, they use nukes too!
      - So it doesn't mess with the base game sandbox.
  - NEW: Daikyu-class Torpedo Pod - medium nuclear torpedo launcher.
  - NEW: Daikyu-class Torpedo Launcher - large nuclear torpedo launcher.
- NEW: Tianbang-class Multirole Fighter - another multirole fighter
  - NEW: Billhook-class Torpedo - a compact, unguided small-slot anti-fighter missile.
  NEW: Tiangou-class Multirole Fighter - ANOTHER multirole fighter, but spicier.
  - NEW: Claymore-class Railgun - a compact, railgun.
- NEW: All Draconis Capital Ships now Transverse Jump into battle.
  - Huge credit to the SEEKER mod, wouldn't even know where to begin making this without it as a reference.
- NEW: Shangshu-class Bomber - a new DDA bomber wing.
  - Carries the Scimitar-class Torpedo (high EMP vs shields) and a Guided version of the Annihilator Pod.
- NEW: Tianlong Mk.II Battlecruiser - silly variant.
- NEW: Misericorde Chaingun - a large ballistic, energy weapon.

BALANCE CHANGES:
- Trebuchet Cannon:
  - Chargeup 0 -> 0.5s (to support new laser sight FX).
  - Flux/shot 625 -> 650.
  - Burst delay 0.2 -> 0.5s.
  - Base value 5000 -> 3200.
- Twin Spear Cannon:
  - Range 1000 -> 900.
  - Damage 400 -> 475.
  - EMP damage 500 -> 475.
  - OP 26 -> 26.
  - Chargeup 0 -> 0.25.
  - Chargedown 3 -> 0.25.
  - And more...
    - Overall a large change to function.
    - Should fit into a more clear role.
- Estoc Flak Cannon:
  - Damage 20 -> 25.
  - Projectile speed 1100 -> 990.
  - Projectile hitpoints 10 -> 20.
- Razor Flak Cannon:
  - Range 450 -> 600.
  - Damage 20 -> 25.
  - Projectile speed 1100 -> 1250.
- Cestus Gun Launcher:
  - OP 13 -> 10.
- Culverin Coilgun:
  - OP 13 -> 11.
- Longsword Autocannon:
  - Damage 440 -> 400.
  - Flux/shot 700 -> 400.
- Mangonel Gun Launcher:
  - Range 900 -> 700.
  - Damage 1200 -> 600.
  - EMP damage 350 -> 100.
  - Flux/shot 1200 -> 750.
  - Turn rate 12 -> 18.
  - Added ammo/reload: 5 shots.
- Mk.II Durendal Cannon:
  - Range 1000 -> 900.
- Fragarach Railgun:
  - Damage 900 -> 1000.
  - EMP damage 900 -> 1000.
  - Flux/shot 1250 -> 1700.
  - Chargeup 0 -> 1s.
  - Chargedown 4 -> 3s.
- Halberd-class Torpedo:
  - Chargedown 20 -> 15.
  - Flight time 9 -> 12.
  - Removed DANGEROUS flag.
- Halberd-class Torpedo Pod:
  - Chargedown 10 -> 15.
  - Flight time 9 -> 16.
  - Removed DANGEROUS flag.
- Falchion-class Torpedo:
  - Damage 2000 -> 750.
- Pulsar Jammer System:
  - Cooldown 24 -> 18.
- Flux Cycler System (Nushi):
  - Reworked: Now is a 'damage absorption/buff' system.
- Time Dash System (Asuia):
  - Charge rate 0.1 -> 0.075.
  - Charge-up 0.25 -> 0.5s.
  - Charge-down 0.25 -> 0.5s.
  - Cooldown 6 -> 0. (Only based on charges now)
- Time Slip System (Sunsetter):
  - Now drains 1 flux/sec while active.
  - Added 0.25 f/u (base cap) cost per use.
  - Charge-up 0.25 -> 4s; active duration 5.5 -> 7s; charge-down 0.25 -> 2s; cooldown 15 -> 12s.
- Nushi:
  - Hitpoints 6500 -> 8000.
  - Armor rating 800 -> 1000.
  - Flux dissipation 650 -> 675.
  - Max speed 75 -> 85.
  - Acceleration 80 -> 75.
  - Deceleration 60 -> 55.
  - Shield type FRONT -> OMNI (arc 360 -> 240).
  - Shield efficiency 1.1 -> 1.0.
  - DP 30 -> 22.
- Nushi Mk.II:
  - System changed: Plasma Jets -> Emergency Repairs.
  - Hitpoints 6000 -> 8000.
  - Armor rating 750 -> 1000.
  - Flux dissipation 550 -> 525.
  - Acceleration 80 -> 75.
  - Deceleration 60 -> 55.
  - Mass 1750 -> 1800.
  - Shield type FRONT -> OMNI (arc 360 -> 240).
  - Shield efficiency 1.0 -> 1.1.
  - DP 25 -> 20.
- Kuma:
  - System changed: Fortress Shield -> Emergency Repairs.
  - FP 30 -> 32.
  - Ordnance points 270 -> 255.
  - Deceleration 12 -> 10.
  - Max turn rate 6 -> 4.
  - Shield arc 240 -> 300.
  - Shield efficiency 1.4 -> 1.2.
  - DP 40 -> 45.
  - Added built-in Advanced Targeting Core.
- Yinde:
  - FP 16 -> 18.
  - DP 25 -> 26.
- Yunu:
  - Armor rating 850 -> 750.
- Juza:
  - Armor rating 1000 -> 1100.
  - DP 35 -> 28.
- Altais:
  - DP 40 -> 35.
- Dziban:
  - FP 22 -> 20.
- Tianlong:
  - System changed: Combat Burn -> Capacitance Core.
  - FP 24 -> 28.
  - Max flux 21000 -> 26000.
  - Flux dissipation 1000 -> 1350.
  - Max speed 65 -> 75.
  - Acceleration 30 -> 35.
  - Deceleration 35 -> 45.
  - Max turn rate 11 -> 16.
  - Shield efficiency 1.1 -> 1.0.
  - DP 45 -> 40.
- Alwaid:
  - Max flux 30000 -> 25000.
  - Flux dissipation 1200 -> 1500.
- Sunsetter:
  - Max turn rate 40 -> 15.
  - Turn acceleration 35 -> 20.
  - Base value 1000000 -> 500000.
- Sigma Octantis (AI core officer):
  - Automated Ships deployment point multiplier 4x -> 1x.
- XLII Fleet no longer partially inherits the full DDA ship blueprint pool; uses its own curated set.
- Incomprehensible Horrors: hull restoration per activation 20% -> 10%.
- Commissioned Crews - Alliance Trained Crews (hullmod): replaced CR loss reduction and ECCM bonus with flat -10% detection range.
- REWORK: Asuia.
  - Flux capacity 14000 -> 16000.
  - Flux dissipation 700 -> 600.
  - Ordnance points 105 -> 125.
  - Shield type FRONT (260°) -> OMNI (270°).
  - Shield upkeep 0.4 -> 0.5.
  - Weapon layout overhauled: Durendal Mk.II replaced by built-in Koncerz Cannon; slots repositioned and types revised.
- Phase Teleporter System:
  - AI burst movement potential 750 -> 350.
- Tianyi (EW Fighter):
  - Flux dissipation 50 -> 100.
  - Reclassified from ECM Fighter to EW Fighter.
  - Tier 3 -> 2.
- Arquebus SRM Launcher:
  - Damage type Kinetic -> Energy.
  - EMP damage 250 -> 125.
  - Added anti-fighter and alternating fire mode.
- Missile Control Matrix:
  - Missile HP 1.5x -> 2x.
- Draconis Wing Hull (hullmod) replaced by War Emergency Power ship system on all fighter wings.
  - Was a passive time-dilation hullmod; now an active thruster-overdrive system.
  - NEW: built-in fighter Overclock Core hullmod grants PD flare immunity, best-possible target leading, and bonus damage vs. missiles and fighters.
- Sigma Octantis confrontation:
  - Automated clone deploy cost multiplier 1x -> 2x.
- Kestros Autocannon (fighter):
  - Reworked as a point-defense burst weapon.
  - Damage 25 -> 40. EMP damage 25 -> 40. Flux/shot 10 -> 20.
  - Projectile speed 1200 -> 1250.
  - Added PD and anti-fighter roles.
- Halberd-class Torpedo (Fighter):
  - Damage 5000 -> 6000.
  - Changed from guided to unguided.
- Particle Burst Lance:
  - Damage/sec 1000 -> 1250.
  - OP 13 -> 9.
  - Flux/sec 1000 -> 850.
  - Removed missile-pierce capability.
- Aldibain:
  - Reclassified from Heavy Fighter to Multirole Fighter.
  - Gained War Emergency Power ship system.
- Thorne:
  - Reclassified from Heavy Interceptor to Interceptor.
  - Gained War Emergency Power ship system.
  - FP 12 -> 14. Wing count 1 -> 2.
- Eldsich:
  - Flux dissipation 50 -> 100.
  - FP 8 -> 12.
  - DP 20 -> 16.
- Nodus (Strike Drone):
  - FP 6 -> 8.
- Grumium (base hull):
  - Hitpoints 1500 -> 2000.
  - Armor rating 150 -> 200.
  - Flux dissipation 250 -> 100.
- Grumium (Heavy Fighter, XLII variant):
  - Flux dissipation 250 -> 100.
  - FP 12 -> 10.
  - Bomber wing: DP 16 -> 12. Wing count 2 -> 3.
  - Fighter wing: DP 18 -> 14. Wing count 1 -> 2.
- Shaobi:
  - Removed COMBAT tag (now pure CARRIER).

MINOR IMPROVEMENTS:
- Completely overhauled Fragarach sprite, changed weapon function.
  - New Montante Autocannon will use the old sprite.
- Hopefully, improved the visual clarity of the AoE ship systems (Breach Jammer, Pulsar Jammer & Blackout Jammer).
- Trebuchet Cannon now uses it's own weapon effect script instead of the Culverin's.
- Added some more FXs to the Trebuchet Cannon, now has a cute little aiming laser.
- Reworked the FXs for the Pulsar Jammer.
  - "Your elemental power is GREEN."
  - Tell me if this is too annoying, I'll tone it down.
- Shadow fleet frequency reduced:
  - Max concurrent patrols 12 -> 9.
  - Spawn frequency multiplier 50 -> 45.
    - Additionally, restricted to while the colony crisis is active.
- Title screen ship pool expanded to include all standard ship classes.
- Changed Itoron planet cloud texture.
- Kori now has ambient radio chatter SFX.
- Sunsetter bounty now accessible at lower DDA rep (1.0 -> 0.5) and player level (15 -> 10).
- Sunsetter bounty now grants a small reputation reward and reduced preset fleet (4 Asuia ships -> 2).
- DDA Nexerelin colony expedition frequency reduced.
- Special forces and vengeance fleet size multipliers increased (1.5x -> 2.0x each).
- Diplomacy stance updated: increased Tri-Tachyon friendliness; added Hegemony wariness.
- Nodus reclassified as Bomber (was Fighter).
- DDA fleet compositions updated: fleets are now generally larger and more numerous.
- Kori radio chatter volume increased.
- Adjusted AI scaler speed to match Extended Mode's intent game "length".
  - Basically the AI core quality on Draconis ships will get better faster.
- Updated Thorne's sprite.

BUG FIXES:
- Fixed Tianlong (XLII) variant not applying correctly.
- Fixed SLAP-ER torpedo incorrectly applying Mist Cloud on-hit effect.
- Fixed AI core theft not detecting AI core personas installed as market administrators.
  - Real AI core admins were never stolen (this was a workaround while I figured out how to safely remove AI admins).
- Fixed Draconis Remnant raid fleets generating AI cores when not actively on an expedition.

Version 0.6.12 (Save-compatible with 0.6.11)
BUG FIXES:
- Fixed rules.csv stuff.

Version 0.6.11 (Save-compatible with 0.6.10)
BUG FIXES:
- Fixed a bug where DraconisAICoreFleetInflater wouldn't spawn Octantis.
  - No rest for the wicked. =w=

Version 0.6.10 (Save-compatible with 0.6.8)
MINOR IMPROVEMENTS:
- Add Throne to some of the variants.

BUG FIXES:
- Fixed crash relating to the bad path in XLII_thorne.ship.

Version 0.6.8 (Save-compatible with 0.6.7)
NEW CONTENT:
- NEW: Thorne-class Heavy Interceptor - a shielded single-craft wing.
- NEW: Tianlong (XLII) - Forty-Second Battlegroup skin for the Tianlong battlecruiser.
  - Replaces Autoflare Dispenser with Howler ECM Suite.
- Tianlong (XLII) is now purchasable from Fleet Admiral Emil's ship shop.

BALANCE CHANGES:
- Arquebus SRM Launcher:
  - Damage 50 -> 125.
  - Added 250 EMP damage.
  - Projectile speed 200 -> 500.
  - Launch speed 150 -> 500.
- Nodus (Strike Drone):
  - Shield arc 200 -> 210.
- Eldsich (Bomber):
  - Shield arc 200 -> 210.
- Tianyi (ECM Fighter):
  - Shield arc 200 -> 210
  - Base value 9000 -> 7500.
- Marginal Allocation:
  - Malfunction aura range 2000 -> 2500.

MINOR IMPROVEMENTS:
- Reworked Sigma Octantis hostile-rep system:
  - Added early warning transmission at -0.25 Draconis rep. Sigma Octantis will contact the player to note that their standing is approaching a low threshold.
  - Added 30-day grace period after the warning fires, giving the player time to course-correct before the core departure is locked in.
  - Watchdog now operates in two phases: Phase 1 monitors reputation; Phase 2 (after going hostile) monitors fleet presence only.
- Rewrote Sigma Octantis combat chatter - new tone with shorter, more ominous lines. Reduced talkativeness from 0.6 to 0.4.
- Marginal Allocation forced overloads now display a purple visual effect and "System Disruption!" text.
- Kestros projectile visual enhancement (wider projectile, brighter glow).

BUG FIXES:
- Fixed Marginal Allocation projecting multiple malfunction auras on ships with modules.
  - Was spawning one aura per module; now correctly emits a single aura from the root ship.
- Fixed Sigma Octantis watchdog being registered on fresh games before the nanoforge quest was complete.
  - Could cause unnecessary background script overhead?.
- Fixed Alsafi (Cargo) variant not being used in small trade fleet compositions.
  - Was incorrectly using the tanker Alsafi instead.
- Fixed Sigma Octantis combat chatter not triggering.
  - Character was missing from character_factions.csv and officer name matching was misconfigured.

Version 0.6.7 (Save-compatible with 0.6.6)
BUG FIXES:
- Fixed XLII Battlegroup at Kori spawning with really low FP.
- Fixed small ordering issue in rules.csv.

Version 0.6.6 (Save-compatible with 0.6.5)
NEW CONTENT:
- NEW: Sigma Octantis - A unique AI Core officer with a dedicated questline.
  - Quest: earn sufficient standing with the Draconis Alliance to unlock a special dialogue
    option with Fleet Admiral Emil. He'll ask you to procure a Pristine Nanoforge for the
    Alliance. Deliver one and receive the Sigma Octantis Uplink as your reward.
  - Unique skill: Marginal Allocation.
  - Failure state: if your reputation with the Draconis Alliance drops to hostile or below
    while Sigma Octantis is in your possession, it will confront you and permanently sever the
    connection - the core is removed from your fleet, cargo, and all market storage and cannot
    be recovered. (Console command it back if you want to keep it, this check is only made once).
- NEW: Tianlong-class Battlecruiser - A fast battlecruiser with three large mounts in superfiring configuration.
- NEW: Trebuchet Cannon - Large triple-barrel energy weapon.
- NEW: Alsafi-class Cargo Freighter - A dedicated freighter variant of the Alsafi.
  - Higher cargo capacity (400) than the base Alsafi.
  - Much lower fuel capacity (80) - trades range for hauling power.

BALANCE CHANGES:
- General fleet-wide balance pass; most ships received adjustments to flux, armor, and shields.
- Reclassified Alsafi as a dedicated Tanker:
  - Reduced cargo: 200 -> 20.
  - Increased fuel: 400 -> 800.
  - Buffed max flux: 1750 -> 3600.
  - Buffed flux dissipation: 105 -> 215.
  - Increased OP: 65 -> 75.
  - Increased CR to deploy: 15 -> 20.
  - Increased DP: 4 -> 5.
  - Reduced base value: 25,000 -> 20,000.
- Rebalanced Aldhibah-class Frigate:
  - Reduced flux dissipation: 280 -> 275.
  - Reduced OP: 55 -> 50.
  - Reduced max burn: 10 -> 9.
- Rebalanced Alruba-class Gunship:
  - Reduced armor: 500 -> 300.
  - Reduced max flux: 4500 -> 3750.
  - Reduced flux dissipation: 360 -> 300.
  - Improved shield efficiency: 1.2 -> 1.0.
- Rebalanced Alruba Mk.II-class Gunship:
  - Increased FP: 8 -> 9.
  - Reduced armor: 500 -> 300.
  - Reduced max flux: 4700 -> 3750.
  - Reduced flux dissipation: 380 -> 300.
  - Improved shield efficiency: 1.1 -> 1.0.
- Rebalanced Thuban-class Corvette:
  - Reduced max flux: 5300 -> 4000.
  - Reduced flux dissipation: 425 -> 320.
  - Improved shield efficiency: 1.2 -> 1.1.
  - Reduced max burn: 11 -> 10.
- Rebalanced Errakis-class Missile Destroyer:
  - Changed ship system: Maneuvering Jets -> Fast Missile Racks.
  - Increased OP: 90 -> 95.
  - Increased max speed: 70 -> 75.
- Rebalanced Giausar-class Destroyer:
  - Reduced max flux: 9000 -> 4500.
  - Reduced flux dissipation: 540 -> 270.
  - Reduced OP: 85 -> 60.
- Rebalanced Rastaban-class Light Destroyer:
  - Reduced max flux: 8700 -> 7000.
  - Reduced flux dissipation: 525 -> 425.
  - Reduced OP: 90 -> 80.
  - Improved shield efficiency: 1.3 -> 1.2.
- Rebalanced Shaobi-class Light Carrier:
  - Increased hitpoints: 3000 -> 3500.
  - Increased armor: 300 -> 330.
  - Reduced max flux: 8000 -> 5000.
  - Reduced flux dissipation: 480 -> 300.
  - Reduced OP: 105 -> 90.
  - Improved shield efficiency: 1.3 -> 1.2.
- Rebalanced Shaowei-class Phase Destroyer:
  - Increased hitpoints: 3500 -> 4500.
  - Increased max flux: 5500 -> 6000.
  - Reduced flux dissipation: 600 -> 500.
  - Reduced OP: 95 -> 80.
- Rebalanced Eltanin-class Light Cruiser:
  - Increased flux dissipation: 400 -> 500.
  - Reduced OP: 140 -> 125.
  - Reduced max burn: 9 -> 8.
- Rebalanced Juni-class Cruiser:
  - Reduced armor: 1000 -> 900.
  - Increased max flux: 12000 -> 14000.
  - Reduced flux dissipation: 700 -> 650.
  - Reduced OP: 155 -> 130.
  - Increased acceleration: 35 -> 40.
  - Increased deceleration: 25 -> 30.
  - Reduced max burn: 8 -> 7.
- Rebalanced Juza-class Heavy Cruiser:
  - Reduced FP: 24 -> 22.
  - Reduced hitpoints: 14000 -> 10000.
  - Reduced max flux: 15000 -> 14500.
  - Increased flux dissipation: 550 -> 725.
  - Reduced OP: 175 -> 160.
  - Reduced fuel/ly: 5 -> 4.
  - Reduced max burn: 8 -> 7.
  - Improved shield efficiency: 1.4 -> 1.2.
- Rebalanced Nushi-class Cruiser:
  - Downgraded one large ballistic turret to medium.
  - Reduced FP: 22 -> 18.
  - Reduced DP: 34 -> 30.
  - Increased hitpoints: 5000 -> 6500.
  - Increased armor: 750 -> 800.
  - Increased max flux: 10000 -> 12000.
  - Reduced OP: 135 -> 120.
  - Reduced max speed: 90 -> 75.
  - Reduced acceleration: 100 -> 80.
  - Reduced deceleration: 80 -> 60.
  - Reduced max turn rate: 30 -> 25.
  - Reduced turn acceleration: 60 -> 35.
  - Reduced max burn: 9 -> 8.
  - Reduced shield efficiency: 0.8 -> 1.1.
- Rebalanced Nushi Mk.II-class Cruiser:
  - Reduced FP: 20 -> 16.
  - Reduced DP: 28 -> 25.
  - Increased hitpoints: 4800 -> 6000.
  - Increased armor: 650 -> 750.
  - Increased max flux: 11000 -> 12000.
  - Reduced flux dissipation: 700 -> 550.
  - Reduced OP: 145 -> 120.
  - Reduced max speed: 90 -> 85.
  - Reduced acceleration: 110 -> 80.
  - Reduced deceleration: 90 -> 60.
  - Reduced max turn rate: 40 -> 25.
  - Reduced turn acceleration: 80 -> 35.
  - Increased mass: 1600 -> 1750.
  - Reduced max burn: 10 -> 8.
  - Reduced shield efficiency: 0.7 -> 1.0.
- Rebalanced Yunu-class Combat Freighter:
  - Increased armor: 750 -> 850.
  - Reduced max flux: 20000 -> 16000.
  - Reduced flux dissipation: 1000 -> 800.
  - Reduced OP: 190 -> 160.
  - Reduced max burn: 9 -> 7.
  - Reduced shield efficiency: 1.0 -> 1.4.
- Rebalanced Altais-class Battlecruiser:
  - Reduced FP: 26 -> 22.
  - Reduced max burn: 8 -> 7.
  - Reduced shield efficiency: 1.0 -> 1.1.
- Rebalanced Alwaid-class Battlecarrier:
  - Reduced FP: 36 -> 34.
  - Reduced armor: 1500 -> 1200.
  - Reduced max flux: 46500 -> 30000.
  - Reduced flux dissipation: 1850 -> 1200.
  - Reduced OP: 350 -> 320.
  - Reduced max burn: 7 -> 6.
- Rebalanced Dziban-class Battlecruiser:
  - Reduced FP: 24 -> 22.
  - Reduced armor: 1200 -> 1100.
  - Reduced flux dissipation: 1100 -> 900.
  - Reduced max burn: 8 -> 7.
- Rebalanced Kuma-class Battleship:
  - Reduced FP: 32 -> 30.
  - Reduced base value: 500,000 -> 450,000.
  - Reduced armor: 1200 -> 1000.
  - Increased max flux: 22500 -> 28000.
  - Reduced flux dissipation: 1600 -> 1100.
  - Increased OP: 265 -> 270.
  - Reduced max burn: 7 -> 6.
  - Reduced shield efficiency: 1.2 -> 1.4.
- Rebalanced Asuia-class Cruiser:
  - Reduced max flux: 16000 -> 14000.
  - Reduced flux dissipation: 800 -> 700.
  - Reduced OP: 140 -> 105.
  - Reduced max burn: 9 -> 8.
- Rebalanced Grumium Heavy Bomber:
  - Reduced op cost: 18 -> 16.
- Rebalanced Grumium Heavy Fighter:
  - Removed Ammofeed ship system.
  - Changed wing formation: BOX -> V.
  - Reduced op cost: 20 -> 18.
- Rebalanced Mangonel Gun Launcher:
  - Reduced flux/shot: 1500 -> 1200.
- Rebalanced Twin Spear Cannon:
  - Reduced chargedown: 4 -> 3.
- Rebalanced Longsword Autocannon:
  - Decreased Rarity: 0.5 -> 0.7.
  - Reduced impact: 75 -> 50.
  - Reduced ammo: 9 -> 6.
  - Improved reload rate: 0.35 -> 0.5 ammo/sec.
- Rebalanced Fragarach Railgun:
  - Increased OP cost: 28 -> 30.
  - Increased base value: 3,200 -> 4,200.
  - Changed primary role tag: Anti Armor -> General.
- Rebalanced Micro Bardiche Launcher:
  - Increased range: 1000 -> 1500.
- Rebalanced Bardiche MLRS Launcher:
  - Reduced range: 2000 -> 1500.
- Rebalanced Phase Torpedo Array (system weapon):
  - Reduced damage: 2000 -> 1000.
- Rebalanced Kestros Autocannon (fighter):
  - Reduced range: 700 -> 600.
  - Reduced flux/shot: 15 -> 10.
  - Improved fire rate (chargedown: 0.125 -> 0.1).
- Adjusted Jammer Suite ship system timing:
  - Breach Jammer: Increased charge up/down: 0.1 -> 0.5.
  - Pulsar Jammer: Added charge up/down: 0.5.
  - Blackout Jammer: Added charge up/down: 0.1.

FACTION CHANGES:
- Increased combat freighter spawn probability in fleet compositions: 1.25 -> 1.5.
- Updated fleet role assignments:
  - Alsafi now properly assigned to tanker role.
  - Alsafi (Cargo) now assigned to freighter role.
  - Yunu removed from freighter role; kept as primary combat freighter.

MINOR IMPROVEMENTS:
- Changed Jormungandr so it stays opposite Vorium.
- Improved Missile Barrage ship system status string formatting.
- Updated Alsafi sprite to distinguish tanker variant.
- Renamed "Auto Flare Launcher" hullmod to "Autoflare Dispenser".
  - Increased detection range: 800 -> 900.
  - Increased cooldown: 8 -> 12 sec.
  - Updated hullmod icon.
- Reworked Plasma Jets ship system timing:
  - Faster activation (charge up: 1 -> 0.5).
  - Doubled active duration: 3 -> 6.
  - Faster deactivation (charge down: 3 -> 0.5).
  - Reduced cooldown: 6 -> 5.
- Improved Evasion Protocol flare countermeasures:
  - Increased effect range: 300 -> 400.
  - Increased effect chance: 0.3 -> 0.4.
  - Reduced flare visual size.
- Adjusted weapon sound effects (Fragarach pitch, Longsword volume).
- Kestros Autocannon now uses a dedicated projectile and custom fire sound.
- Updated Durendal Cannon muzzle flash visuals.
- Refactored jammer suite ring visual effects for improved performance.
- Reworked SLAP-ER mist cloud parameters (reduced radius and lifetime).

Version 0.6.5 (Save-compatible with 0.6.4)
NEW CONTENT:
- NEW: Nushi Mk.II Cruiser - A supply-constrained variant of the Nushi.
  - Swaps the two large mounts for medium mounts and the Flux Cycler for Plasma Jets.
  - Faster and more agile than the original; more of a glass cannon.
  - Plasma Jets ship system - Extreme top speed and maneuverability boost.
- NEW: Culverin Coilgun - Medium ballistic weapon with HE and EMP damage.

BALANCE CHANGES:
- Rebalanced Giausar Destroyer:
  - Added built-in hangar + assault drone wing.
  - Changed ship system: Assault Drones -> Reserve Wing.
  - Added built-in Defensive Targeting Array hullmod.
- Rebalanced Assault Drone:
  - Changed built-in hullmod: Point Defense AI -> Terminator Core.
- Rebalanced Nushi Cruiser:
  - Reduced max speed: 95 -> 90.
  - Increased DP: 32 -> 34.
- Rebalanced Juza Heavy Cruiser:
  - Increased FP: 18 -> 24.
  - Increased DP: 32 -> 35.
- Rebalanced Kuma Battleship:
  - Decreased min crew: 700 -> 300.
  - Increased max crew: 1500 -> 2500.
  - Mainly to increase its usefulness as a colony ship.

FACTION CHANGES:
- Increased Draconis AI core purchase value multiplier: 3x -> 4x.
- Renamed fleet types for clarity:
  - "Shadow Picket" -> "Shadow Convoy".
  - "Resupply Convoy" -> "Supply Convoy".
- Added proper liner role ship assignments to default ship roles.
- Reduced Juni Support weight in fleet compositions: 1.0 -> 0.5.
- Added Nushi Mk.II variants to default ship roles.

MINOR IMPROVEMENTS:
- Reworked the Evasion Protocol ship system.
  - Now fires a burst of flares instead of one per system weapon slot.
  - AI-controlled ships will now attempt to ram enemies in their forward arc while active.
  - Ship mass is temporarily increased during activation to aid ramming physics.
- Refactored the AI core management system to use a centralized stockpile.
  - Stolen, recovered, and donated cores that can't be immediately installed now
    persist to the stockpile and are retried daily.
  - Diplomatic strain from theft is now applied even when no installation slots are free.
- Reordered AI core placement priority: Commerce now ranks above Megaport.
- Added a proper tracker for total cores seized.
  - This will probably get a proper usage later on.
- Adjusted DRACON settings to be a bit less crazy. Hopefully.

BUG FIXES:
- Fixed colony expeditions failing because of a poorly set default_ship_roles.
- Fixed significant performance issue causing freezes and slowdowns after founding a colony.
  - The colony crisis system was logging at INFO level inside methods called every frame for
    every star system, causing thousands of log writes per second in heavily modded games.
  - Fixed double market scan in the crisis magnitude calculation - was scanning all markets
    twice per system per call instead of once.
  - Removed a periodic diagnostic loop that iterated all star systems every 10 seconds.

Version 0.6.4 (Save-compatible with 0.6.3)
BUG FIXES:
- Actually fixed The Rift this time, honest!

Version 0.6.3 (Save-compatible with 0.6.2)
MINOR IMPROVEMENTS:
- Add some SFX to the Rift.
- Cleaned up some scripts.

BUG FIXES:
- General bugfixing.
- Fixed The Rift not properly applying to non-player fleets.

Version 0.6.2 (Save-compatible with 0.6.1)
MINOR IMPROVEMENTS:
- Cleaned up some scripts.

BUG FIXES:
- General bugfixing.
- Fixed a ConcurrentModificationException crash with XLII_SystemBurnOnHitEffect.
- Fixed some mistakes in descriptions.csv.

Version 0.6.1 (Save-compatible with 0.6.0)
NEW CONTENT:
- NEW: DRACON threat system - Should give Draconis some campaign level staying power now.
  - Effectively replaces the old Steel Curtain system for Nexerelin users.
- NEW: Nushi-class Cruiser - Three large mounts!? A silly little guy.

BALANCE CHANGES:
- Rebalanced Eltanin-class Light Cruiser:
  - Added Headache ECM Suite hullmod.
- Rebalanced Juza-class Heavy Cruiser:
  - Increased OP: 30 -> 32.
- Rebalanced Twin Spear Cannon:
  - Reduced OP: 28 -> 26.
- Rebalanced Fragarach Railgun:
  - Increased Damage: 800 -> 900.
  - Added EMP Damage: 900.
  - Increased Flux/shot: 1200 -> 1250.
  - Increased chargedown: 3 -> 4.
- Rebalanced Longsword Autocannon:
  - Reduced Range: 1200 -> 1000.
  - Reduced Chargedown: 2 -> 1.5.
  - Redueced Burst Delay: 0.5 -> 0.25.
- Rebalanced Razor Flak Cannon:
  - Reduced Flux/shot: 4 -> 2.

SOUND CHANGES:
- Swapped Longsword and Fragarach fire sounds.

MINOR IMPROVEMENTS:
- Improved some of the variants.
- Improved the FX for the Fragarach Railgun.
- Added check to see if Draconis controls Kori
  - If not, the Admiral is removed from the Market, he returns if Draconis recaptures it.
- Updated the AIO/XLII Battlegroup Flag. Nihil nisi ultio.

BUG FIXES:
- Fixed bug where XLII_durendal_mkii_fire referenced _03.ogg twice and skipped _02
- Fixed some mistakes in rules.csv.

Version 0.6.0
NEW CONTENT:
- NEW: Expanded the Fafnir system, new planets, some background lore too! Free story point at Fafnir's (now) broken Gate.
- NEW: Grumium-class Fighter Bomber - Sturdy bomber wing with guided bombs.
- NEW: Yunu-class Cruiser - Multirole Transport/Support ship.
  - NEW: Missile Barrage ship system - Rapid-fire missile launch system with stat bonuses.
- NEW: Phase Torpedo Array ship system - Deploys guided phase torpedoes for the Shaowei.
- NEW: The Rift terrain - Custom hyperspace anomaly surrounding Fafnir system with enhanced particle storms.
- OLD: Aldhibah-class Frigate:
  - NEW: Added Improved Systems hullmod - Increases ship system charges and reduces cooldown.
- NEW: Shaowei animated wing decoratives - Dynamic wing elements for visual effects.
- NEW: Cestus Gun Launcher - Medium energy gun launcher with heavy EMP.
- NEW: Sovnya Burst Lance - Large energy beam weapon for kinetic damage.
- NEW: Loading tips lore - Just some lore fluff (Check \data\strings\tips.json to remove).
- NEW: Proper weapon covers - Visual improvements for weapon mounts.
- NEW: The XLII Battlegroup has been given a unique mechanic, something, something 'Mist Eaters'.

SYSTEM CHANGES:
- Enhanced some effects with GraphicsLib integration.
- New hull related sounds with new effects.

CAMPAIGN CHANGES:
- Added 'The Rift' custom terrain to Fafnir system with unique visuals and some campaign effects.
- Reworked the Fafnir star system, now the player has room to take some uninhabited planets through force or commission.
- Removed unneeded campaign channels configuration (channels.json deleted).
- Streamlined world generation (removed static economy.json and starmap.json in favor of class-based generation).

EXERELIN INTEGRATION:
- Updated Draconis faction configuration for better strategic behavior. AGAIN. I cannot be stopped.
- Enhanced AI core donation and theft systems.

BALANCE CHANGES:
- Rebalanced Aldibain Fighter:
  - Reduced Hitpoints: 750 -> 500.
  - Reduced Armor: 250 -> 100.
  - Increased Max Flux: 750 -> 1000.
  - Reduced Max Speed: 275 -> 235.
  - Reduced Acceleration: 500 -> 350.
  - Reduced Deceleration: 450 -> 350.
  - Reduced Max Turn Rate: 150 -> 120.
  - Reduced Turn Acceleration: 360 -> 300.
  - Increased Shield Arc: 120 -> 160.
- Rebalanced Eldsich Fighter:
  - Reduced Hitpoints: 450 -> 350.
  - Reduced Armor: 75 -> 25.
  - Increased Max Flux: 350 -> 500.
  - Changed Shield Type: OMNI -> FRONT.
  - Increased Shield Arc: 120 -> 200.
- Rebalanced Tianyi Fighter:
  - Reduced Hitpoints: 600 -> 350.
  - Reduced Armor: 100 -> 75.
  - Changed Shield Type: OMNI -> FRONT.
  - Increased Shield Arc: 120 -> 200.
- Rebalanced Nodus Fighter:
  - Reduced Shield Arc: 240 -> 200.
- Rebalanced Alruba-class Frigate:
  - Increased Max Flux: 3000 -> 4500.
  - Increased Flux Dissipation: 250 -> 360.
  - Increased Shield Efficiency: 0.8 -> 1.2.
  - Reduced Max Crew: 35 -> 30.
  - Increased Fuel: 25 -> 35.
  - Increased CR to Deploy: 10 -> 15.
- Rebalanced Alruba Mk.II-class Frigate:
  - Increased Max Flux: 3000 -> 4700.
  - Increased Flux Dissipation: 250 -> 380.
  - Increased Shield Efficiency: 0.7 -> 1.1.
  - Increased Fuel: 25 -> 40.
  - Increased CR to Deploy: 10 -> 15.
  - Increased Base Value: 14000 -> 15000.
- Rebalanced Thuban-class Corvette:
  - Increased Max Flux: 3500 -> 5300.
  - Increased Flux Dissipation: 200 -> 425.
  - Increased Shield Efficiency: 0.8 -> 1.2.
  - Increased Fuel: 20 -> 35.
  - Increased CR to Deploy: 10 -> 15.
  - Increased Base Value: 18000 -> 20000.
- Rebalanced Aldhibah-class Frigate:
  - Increased Max Flux: 2250 -> 3500.
  - Increased Flux Dissipation: 150 -> 280.
  - Increased Shield Efficiency: 0.7 -> 1.1.
  - Increased Max Crew: 30 -> 35.
  - Increased Fuel: 20 -> 40.
  - Reduced CR to Deploy: 20 -> 15.
  - Increased Base Value: 12000 -> 14000.
- Rebalanced Giausar-class Destroyer:
  - Increased Max Flux: 6000 -> 9000.
  - Increased Flux Dissipation: 250 -> 540.
  - Increased Shield Efficiency: 0.8 -> 1.2.
  - Reduced CR to Deploy: 20 -> 15.
- Rebalanced Errakis-class Destroyer:
  - Increased Max Flux: 4200 -> 6300.
  - Increased Flux Dissipation: 200 -> 380.
  - Increased Shield Efficiency: 0.8 -> 1.2.
  - Increased Peak CR: 240 -> 300.
- Rebalanced Rastaban-class Destroyer:
  - Increased Max Flux: 6000 -> 8700.
  - Increased Flux Dissipation: 400 -> 525.
  - Increased Shield Efficiency: 0.9 -> 1.3.
  - Reduced CR to Deploy: 20 -> 15.
- Rebalanced Shaobi-class Light Carrier:
  - Changed Ship System: Reserve Wing -> Flare Launcher. Reserve Wing is just too silly.
  - Reduced FP: 13 -> 12.
  - Reduced DP: 15 -> 14.
  - Increased Max Flux: 6000 -> 8000.
  - Increased Flux Dissipation: 400 -> 480.
  - Increased Shield Efficiency: 0.9 -> 1.3.
  - Increased Peak CR: 240 -> 300.
- Rebalanced Alsafi-class Freighter:
  - Reduced Flux Dissipation: 110 -> 105.
  - Increased Min Crew: 10 -> 20.
  - Increased Max Crew: 20 -> 40.
  - Reduced CR to Deploy: 20 -> 15.
- Rebalanced Shaowei-class Phase Destroyer:
  - Changed Ship System: Temporal Dash -> Phase Torpedo Array.
  - Reduced FP: 26 -> 22.
  - Reduced Hitpoints: 4000 -> 3500.
  - Reduced Armor: 700 -> 400.
  - Increased Flux Dissipation: 450 -> 600.
  - Increased Ordnance Points: 90 -> 95.
  - Increased Max Speed: 120 -> 140.
  - Increased Deceleration: 80 -> 90.
  - Reduced Max Turn Rate: 60 -> 50.
  - Reduced Turn Acceleration: 70 -> 60.
  - Reduced Min Crew: 50 -> 35.
  - Reduced Max Crew: 100 -> 75.
  - Reduced CR %/Day: 10 -> 5.
  - Increased Peak CR: 240 -> 300.
- Rebalanced Eltanin-class Light Cruiser:
  - Increased DP: 16 -> 18.
  - Increased CR to Deploy: 12 -> 15.
- Rebalanced Juni-class Cruiser:
  - Reduced FP: 15 -> 14.
  - Reduced Max Flux: 14000 -> 12000.
  - Increased Max Speed: 80 -> 85.
  - Increased Mass: 1100 -> 1200.
  - Reduced Shield Efficiency: 1.2 -> 1.0.
  - Increased Cargo: 125 -> 200.
  - Increased Fuel: 100 -> 250.
  - Increased CR to Deploy: 12 -> 15.
- Rebalanced Juza-class Heavy Cruiser:
  - Reduced OP: 35 -> 30.
  - Reduced FP: 25 -> 18.
  - Reduced Max Crew: 300 -> 250.
  - Reduced Cargo: 180 -> 150.
  - Increased Fuel: 150 -> 200.
  - Increased CR to Deploy: 12 -> 15.
  - Increased Peak CR: 320 -> 420.
- Rebalanced Kuma-class Battleship:
  - Changed Ship System: Safety Overrides -> Fortress Shield.
- Rebalanced Alwaid-class Battlecarrier:
  - Increased Max Flux: 30000 -> 46500.
  - Increased Flux Dissipation: 1200 -> 1850.
  - Increased Shield Efficiency: 0.9 -> 1.4.
  - Reduced CR %/Day: 4 -> 3.
- Rebalanced Asuia-class Cruiser:
  - Changed Ship System: Flare Launcher -> Temporal Dash.
  - Increased Max Flux: 10000 -> 16000.
  - Increased Flux Dissipation: 600 -> 800.
  - Increased Shield Efficiency: 0.6 -> 1.0.
  - Reduced CR %/Day: 5 -> 4.
- Rebalanced Sunsetter-class Battleship:
  - Reduced CR %/Day: 5 -> 3.
- Rebalanced Estoc Flak Cannon:
  - Increased Magizine size: 30 -> 60.
  - Increased Range: 350 -> 450.
  - Reduced Damage: 25 -> 20.
  - Increased Impact: 0 -> 1.
  - Reduced Turn Rate: 500 -> 150.
  - Improved Chargedown: 0.06 -> 0.04.
- Rebalanced Razor Flak Cannon:
  - Increased Impact: 0 -> 1.
- Rebalanced Longsword Autocannon:
  - Changed Tier: 2 -> 3.
  - Added Rarity: 0.5.
  - Increased Base Value: 1800 -> 2600.
  - Reduced Damage: 530 -> 440.
  - Increased Impact: 15 -> 75.
  - Increased Ammo: 6 -> 9.
  - Added Reload Mechanics: 0.35 ammo/sec, reload size 2.
  - Increased Chargedown: 1.5 -> 2.
  - Added Burst Fire: 2 shots per burst, 0.5s delay.
  - Increased Flux Cost: 400 -> 700.
- Rebalanced Mangonel Gun Launcher:
  - Increased Rarity: 0.8 -> 0.5.
- Rebalanced Twin Spear Cannon:
  - Increased Rarity: 0.9 -> 0.8.
- Rebalanced Fragarach Railgun:
  - Increased Turn Rate: 4 -> 6.
  - Increased Rarity: 0.6 -> 0.5.
- Rebalanced Particle Burst Lance:
  - Increased Rarity: 0.9 -> 0.8.
- Rebalanced Swordbreaker SRM Launcher:
  - Reduced Range: 1200 -> 1000.
  - Reduced Damage: 300 -> 250.
  - Removed EMP Damage: 300 -> 0.
  - Reduced Ammo: 90 -> 40.
  - Reduced Flight Time: 7 -> 6.
- Rebalanced Micro Bardiche MRM Launcher:
  - Reduced EMP Damage: 500 -> 250.
  - Increased Burst Delay: 0.25 -> 0.3.
  - Increased Flight Time: 6 -> 16.
- Rebalanced Bardiche MRM Launcher:
  - Reduced EMP Damage: 500 -> 250.
  - Increased Burst Size: 5 -> 8.
  - Increased Chargedown: 3 -> 5.
  - Increased Flight Time: 6 -> 16.
- Rebalanced all Halberd Torpedo variants:
  - Increased Damage: 4000 -> 5000.
- Rebalanced Bardiche MRM Launcher (built-in):
  - Reduced EMP Damage: 500 -> 250.
  - Added Burst Delay: 0.2s.
  - Increased Chargedown: 3 -> 4.
  - Increased Flight Time: 6 -> 16.
- Rebalanced Arquebus SRM Launcher:
  - Reduced Range: 1000 -> 800.
  - Reduced Damage: 100 -> 50.
  - Removed Impact: 5 -> 0.
  - Increased Chargedown: 3 -> 5.
  - Increased Launch Speed: 50 -> 150.
  - Increased Flight Time: 5 -> 6.
- Rebalanced Falchion-class Torpedo:
  - Reduced Range: 1500 -> 1200.
  - Reduced Missile HP: 500 -> 250.

TECHNICAL IMPROVEMENTS:
- Added GraphicsLib dependency.
- Consolidated XLII_RetreatDrive into unified XLII_DraconisHull hullmod.
- Reorganized hullmod package structure - moved status scripts to hullmods package.
- Reorganized mod plugin structure for better maintainability.
- Enhanced world generation system with custom terrain plugin architecture.
- Added custom terrain plugin system for The Rift.
- Improved AI core acquisition system logging.
- Updated MagicLib trail data integration.
- Refined settings.json configuration options.

MINOR IMPROVEMENTS:
- Added hull system icon for Phase Torpedo Array.
- Added hull system icon for Missile Barrage (venting flux visual).
- Updated graphics for the Fragarach, Bardiche and Halberd weapons.
- Enhanced character faction assignments for combat chatter.
- Improved character dialogue and personality variations.
- Updated missile graphics with glow layers (phase torpedoes, pike missiles).
- Improved weapon sound effects (Cestus autocannon, Longsword autocannon).
- Enhanced faction default ship roles.
- Code cleanup and optimization across multiple Java classes.

BUG FIXES:
- Fixed an AI Expedition related crash.
- Fixed AI Core theft intel notification not expiring.
- Fixed poorly implemented AdvancedGunneryControl mod support.

LICENSE:
- Added and specified licensing.

REMOVALS:
- REMOVED: Javelin MLRS weapon - replaced by Pike MRM system.
- REMOVED: Unused Sabre torpedo (standalone weapon) - integrated into ship system weapons.

Version 0.5.8 (Save-compatible with 0.5.7)
BUG FIXES:
- Forgot to add the updated default_ship_roles.json.
- Changed some of the military market tags.

Version 0.5.7 (Save-compatible with 0.5.6)
NEW CONTENT:
- NEW: Aldhibah-class Frigate - Fast attack frigate based off of the Wolf-class.
- NEW: Longsword Autocannon - Large ballistic weapon for sustained anti-shield firepower.

BALANCE CHANGES:
- Evasion Protocol ship system no longer lowers shields when active.
- Rebalanced Juni:
  - Increased Shield Efficiency: 1.4 -> 1.2.
- Rebalanced Thuban:
  - Reduced Cost: 20000 -> 18000.
- Rebalanced Alruba MK.I:
  - Reduced DP: 8 -> 6.
- Rebalanced Particle Burst Lance:
  - Reduced flux/s: 1250 -> 1000.
- Rebalanced Estoc Flak Cannon:
  - Reduced OP cost: 5 -> 4.
- Rebalanced all Bardiche MRM variants:
  - Increased EMP damage: 250 -> 500 (all variants).
  - Micro Bardiche: Reduced OP cost: 5 -> 4, increased max ammo: 50 -> 100.
  - Bardiche: Reduced OP cost: 10 -> 8, increased max ammo: 200 -> 400.

NEXERELIN CHANGES:
- Reworked diplomacy stuff:
  - Most major factions now start at a negative relationship.
- Increased colony expansion rate.
- Buffed ground combat effectiveness:
  - Added +25% attack multiplier.
  - Added +25% defense multiplier.
- Special forces adjustments:
  - Reduced special forces size multiplier: 4 -> 2. Was a little silly.
  - Implemented custom Roman numeral naming system for special forces fleets.

PROGRESSIVE DIFFICULTY ADJUSTMENTS:
- Accelerated AI core scaling timeline for faster mid/late-game progression:
  - Mid-game transition: cycle 226 -> 216 (5-10 cycles instead of 5-20).
  - Late-game start: cycle 226 -> 216.
  - Late-game peak: cycle 256 -> 236 (30 cycles instead of 50).
  - End-game start: cycle 256 -> 236.
  - Maximum saturation: cycle 306 -> 256 (50 cycles total instead of 100).
- Recheck interval for AI core assignment shortened: 120 days -> 60 days.
  - Note: Settings adjustable in data/config/settings.json.

MINOR IMPROVEMENTS:
- Updated the old MagicLib Bounty descriptions, finally.
- Updated ship variants across the fleet to fit OP changes.
- Reworked of Breach Jammer AI, should be MUCH better now.

Version 0.5.6 (Save-compatible with 0.5.5)
BUG FIXES:
- Forgot to add the DO_NOT_AIM tag for the Javelin.

Version 0.5.5 (Save-compatible with 0.5.4)
BUG FIXES:
- Removed some random values that were in ship_data.csv.

BALANCE CHANGES:
- Rebalanced Javelin MLRS:
  - Changed mauravbility to make it usable on rear facing mounts.
  - Added proper fading when reaching weapon range.
- Changed how XLII ships are costed:
  - REP cost is now 1/2/3/4 based on hull size.
  - Credit cost is still 2* the original hull.

Version 0.5.4 (Save-compatible with 0.5.3)
BUG FIXES:
- Fixed issue with Admiral August not selling the rights ships, stingy bastard.

BALANCE CHANGES:
- Rebalanced Aldibain:
  - Reduced OP cost: 14 -> 9.
- Rebalanced Tianyi:
    - Reduced OP cost: 16 -> 14.
- Rebalanced Arquebus SRM Launcher.
  - Reduced range: 1500 -> 1000.
  - Reduced burst size: 2 -> 1.

MINOR IMPROVEMENTS:
- Add FXs to the Fragarch Railgun.
- Changed .variant files.

Version 0.5.3 (Save-compatible with 0.5.2)
BALANCE CHANGES:
- Rebalanced Dziban:
  - Changed vanilla Lidar ship system to custom one.
    - Reduces max speed and acceleration/deceleration when used.
  - Max speed increased: 50 -> 60.
  - Acceleration increased: 20 -> 25.
  - Deceleration increased: 15 -> 20.
  - Max turn rate reduced: 12 -> 11.
  - Turn acceleration reduced: 12 -> 11.

MINOR IMPROVEMENTS:
 - Updated some hardpoint weapon sprites to better fit their mounts.
 - Added unique engine SFXs.

Version 0.5.2 (Save-compatible with 0.5.1)
NEW CONTENT:
- NEW: Dziban-class Battlecruiser - Long-range fire support battlecruiser.

BALANCE CHANGES:
- Rebalanced Kuma-class Battleship for greater weapon loadout flexibility:
  - Large turrets no longer have built-in Fragarach railguns (changed from BUILT_IN to HYBRID mounts).
  - Small wing turrets changed from HYBRID to BALLISTIC type.
  - Rear hardpoint changed from UNIVERSAL to MISSILE type.
  - Max flux reduced: 25000 -> 22500.
  - Flux dissipation reduced: 2250 -> 1600.
  - Shield arc increased: 180 -> 240.
  - Shield efficiency increased: 1.4 -> 1.2.
  - Max speed reduced: 50 -> 45.
  - Acceleration increased: 5 -> 12.
  - Deceleration increased: 10 -> 12.
  - Turn acceleration increased: 4 -> 6.
- Giausar-class OP reduced: 18 -> 10.
- Shaobi-class now classified as combat carrier (added COMBAT tag).
- Eltanin-class OP increased: 14 -> 16.
- Altais-class ordnance points increased: 280 -> 305.
- Rebalanced Twin Spear Cannon for reduced alpha strike capability (now fits more as a disabler):
  - Damage per shot reduced: 650 -> 400.
  - EMP damage per shot increased: 250 -> 500.
  - Turn rate reduced: 10 -> 9.
  - OP increased: 26 -> 28.
  - Flux cost increased: 550 -> 700.
  - Min Spread increased: 1 -> 2.
  - Max Spread increased: 5 -> 8.
- Fragarach Railgun OP increased: 28 -> 30.
- Mangonel Gun Launcher turn rate increased: 9 -> 12.
- Swordbreaker SRM Launcher missile health increased: 1 -> 25.
- Bardiche MRM Launcher (all variants) missile health increased: 50 -> 100.
- Halberd-class Torpedo ammo reduced: 3 -> 2, OP reduced: 12 -> 8.
- Halberd-class Torpedo Pod ammo increased: 4 -> 6, OP reduced: 14 -> 12.
- Arquebus SRM Launcher flight time increased: 3.75 -> 5.
- Falchion-class Torpedo missile health reduced: 1000 -> 500.
- ECM Suite (Tianyi-class Fighter) range reduced: 500 -> 250 to prevent excessive area denial.

ADVANCED GUNNERY CONTROL IMPROVEMENTS:
- Significantly expanded weapon AI tag support for better integration with Advanced Gunnery Control mod.

MINOR IMPROVEMENTS:
- Added more ships to the mission High Orbit.
- Added Dziban-class to title screen rotation.
- Updated fleet composition tables to include new battlecruiser.

Version 0.5.1 (Save-compatible with 0.5.0)
BUG FIXES:
- Fixed AI Core Fleet Scaling system not properly assigning cores to spawned fleets.
  - PREVIOUS BUG: System only processed fleets when standing down at bases, but fleets despawned in that state.
  - FIX: Removed standing down requirement - fleets now receive cores immediately when spawned (any assignment).
  - Added periodic recheck system (configurable interval, default: 120 days) to handle:
    - Coverage percentage increases as game progresses (30% -> 70% -> 100%).
    - Replacing AI cores lost in combat.
    - Filling new empty officer slots.
- Fixed AI Core distribution using incorrect cycle thresholds.
  - PREVIOUS BUG: Thresholds assumed relative cycles (0-100), but Starsector campaigns start at cycle ~206.
  - This caused fleets to immediately receive endgame AI cores (Alpha/Beta) instead of early-game Gamma cores.
  - FIX: Updated cycle thresholds to absolute values (206-306) to properly track campaign progression.
  - Settings.json updated with clear documentation of absolute cycle numbers.
- Fixed AI Core Theft intel incorrectly reporting self-theft after successful colony capture.
  - PREVIOUS BUG: When Draconis captured a colony, theft system would still trigger and create intel saying "Draconis stole from Draconis".
    - Trust Nobody Not Even Yourself...
  - FIX: Added faction ownership check - theft is now skipped if target market is already Draconis-owned.

Version 0.5.0
BUG FIXES:
- Reorganised the AI Raids/Colony Crisis, should be less of a mess.
- Fixed critical infinite loop bug in AI Core Donation system.
  - PREVIOUS BUG: Cores of the same tier would displace each other infinitely, causing 20+ second freezes and only admin positions receiving cores.
  - REDESIGNED: Core installation now processes by strict tier order (Alpha -> Beta -> Gamma).
  - Each tier has three phases: admin positions (Alpha only), empty industry slots, then upgrades of lower-tier cores.
  - Added proper upgrade validation using canUpgradeCore() - same-tier "upgrades" are now prevented.
  - Removed displaced core re-queuing logic - displaced cores are consumed by the upgrade (realistic behavior).
  - Improved upgrade weighting from 80% to 95% to make higher-tier cores more competitive when displacing lower-tier cores.
- Fixed Colony Crisis event not ending properly when defeated.
- Added condition to AI Core raids, the Fleet must actually survive to steal AI Cores.

NEW CONTENT:
- NEW: Alsafi-class Destroyer - Civilian-grade transport destroyer.
- NEW: Alruba Mk.II-class Frigate - Advanced upgrade of the original Alruba.
- NEW: "High Orbit" Mission - Engage Hegemony forces at Kori Station.
- NEW: Combat Chatter Support - Voice lines for Draconis crews.
  - Three personalities: Loyalist, Officer, and Veteran.
- NEW: Lore document "Draconis Lore.pdf" - Comprehensive background on the Draconis Alliance.
- NEW: Progressive difficulty scaling system - Draconis gains more and better AI Core officers as the game progresses to supplement their forces.

FACTION CHANGES:
- Renamed XLII Battlegroup sub-faction for clarity and lore consistency.
  - Updated all ship skins: alruba_FSDF -> alruba_fortysecond (and alwaid, errakis, juza, shaobi).
  - Renamed variants from FSDF to fortysecond naming convention.
  - Updated blueprint package: XLII_FSDF_package -> XLII_fortysecond_package.
  - All sprites and configuration files updated to match new naming.

BALANCE CHANGES:
- Rebalanced Altais-class Battlecruiser for improved flux management and doctrine alignment:
  - Hull mod: Expanded Missiles Racks -> Targeting Unit.
  - Flux vents increased: 39 -> 50.
  - Flux capacitors increased: 0 -> 4.
  - Large missile weapons: Halberd Pods (alternating) -> Bardiche (linked).
  - Medium missile weapons: Bardiche Singles (linked) -> Sabots (alternating).
  - Improved sustained combat capability with better flux stats.

- Missile Guidance Uplink -> Missile Control Matrix (comprehensive rework):
  - RENAMED: Missile Guidance Uplink is now Missile Control Matrix.
  - NEW: Slowly regenerates ammunition for large missile weapons.
    - Reload interval scales with weapon rate of fire and max ammo.
    - Formula ensures reload is always slower than fire rate.
    - Higher max ammo weapons reload individual missiles faster.
  - NEW: Increases missile health by +50%.
  - Updated icon to missile autofactory graphic.
  - Description emphasizes phased array targeting and autoforge fabrication.

- XLII Fleet hull mod significantly enhanced with passive missile defense:
  - NEW: Integrated electronic warfare suite provides area missile defense.
  - Defense range = (collision radius × 3) + hull size bonus.
    - Frigate: +200 range bonus
    - Destroyer: +150 range bonus
    - Cruiser: +50 range bonus
    - Capital: +0 range bonus (base range only)
  - Each hostile missile within range has 50% chance to be affected.
  - Effects: Either jam and disable missile OR convert to friendly control and retarget.
    - Jammed missiles: Disabled, damage set to 0, flamed out (blue particle effect).
    - Converted missiles: Ownership changed, retargeted at original firing ship, ECCM applied, extended flight time (green particle effect).
  - Only affects guided missiles for conversion; unguided missiles are always jammed.
  - Disabled when ship is overloaded, venting, phased, or retreating.
  - Missiles are processed once to avoid repeated dice rolls.
  - Description updated to reflect new defensive capabilities.

- Removed starting AI core from Kori's High Command facility.

MINOR IMPROVEMENTS:
- AI Core system code reorganization for better maintainability:
  - Moved AI core raid classes from intel/events/aicore/ to intel/aicore/raids/.
  - Improved package structure and separation of concerns.
  - Files moved: DraconisAICoreActivityCause, DraconisAICoreRaidFactor, DraconisAICoreRaidIntel, DraconisAICoreRaidManager.
- Mod plugin logging improvements:
  - Implemented proper Log4j Logger instead of direct Global.getLogger() calls.
  - Improved startup logging with clear mod initialization status.
  - Better error handling with try-catch blocks and fallback values.
- NEW: Configuration toggles for raid systems:
  - Added draconisEnableAICoreRaids setting (default: true).
  - Added draconisEnableRemnantRaids setting (default: true).
  - Settings loaded from settings.json with fallback on errors.
  - Status logged during mod initialization.

Version 0.4.3 (Save-compatible with 0.4.0)
- I may of missed some things... >.>
- Fixed multiple ConcurrentModificationException crashes in AI Core systems.
  - Added defensive collection copying when iterating over market industries.
  - Affects AI Core Theft, Remnant Raids, Donations, and Activity tracking systems.
  - Prevents crashes in multi-threaded campaign environment.

Version 0.4.2 (Save-compatible with 0.4.0)
- Fixed ConcurrentModificationException crash in AI Core Acquisition system during core redistribution.
  - Replaced for-each loop with index-based iteration to safely handle displaced cores.
  - Resolves crash when raiding markets with multiple AI cores.

Version 0.4.1 (Save-compatible with 0.4.0)
- Fixed ConcurrentModificationException crash in AI Core Donation system when displacing lower-tier cores.
  - Core installation now processes in rounds to safely handle displaced cores.
  - Added infinite loop protection with maximum round limit.

Version 0.4.0
- WARNING: Breaking change - NOT compatible with saves from 0.3.5 or earlier.
  - Complete internal restructuring: all IDs renamed from fsdf_ to XLII_ prefix.
  - All ships, weapons, systems, and variants have new identifiers.

NEW CONTENT:
- Added a new Character, the enigmatic Fleet Admiral Emil August!
- Added new sub-faction: XLII Battlegroup (Draconis Defence Special Forces).
  - Elite fleet compositions with carrier doctrine.
  - 5 new special forces ship skins: Alruba, Alwaid, Errakis, Juza, Shaobi (purchased from Emil August!)
  - XLII-exclusive variants for high-end fleet encounters.
- Added 3 faction music tracks for dynamic encounter atmosphere.
  - Unique themes for friendly, neutral, and hostile encounters.
  - Thanks to the brilliant work of Ed Harrison (with permissions)!
- Added support for Commissioned Crews.
- Added Halberd Pod weapon variant.

NEXERELIN INTEGRATION:
- NEW: AI Core Acquisition System - Draconis actively pursues AI cores.
  - Faction will identify and raid markets with valuable AI cores.
  - High Value Target scanner prioritizes core-rich markets.
  - Steel Curtain market condition marks high-security targets.
  - New intel events track AI core thefts and targeted raids.
  - Comprehensive raid monitoring with success/failure tracking.
  - Strict engagement requirements: combat proximity + minimum dwell time.
  - Diplomatic strain system based on stolen core value:
    - Alpha Core: -4.8 disposition
    - Beta Core: -3.2 disposition
    - Gamma Core: -2.0 disposition
  - Bidirectional diplomatic penalties (affects both factions).
- Enhanced strategic AI behavior and faction interactions.
- Improved patrol fleet spawning and hostile activity systems.

BALANCE CHANGES:
- Time Slip system rebalanced for faster cycling.
  - Flux cost: 4 -> 3.
  - Cooldown: 10s -> 6s.
  - Charges: 2 -> 1 (single powerful use).
  - Regen time: 10s -> 12s.
- Retreat Drive (Draconis warp mechanic) major improvements.
  - Now only triggers on Direct Retreat order (you now have the option for a regular retreat).
  - Faster charge times: Destroyer 8->7s, Cruiser 10->8s, Capital 12->9s.
  - Fixed bug with disabled ships warping despite being dead.
  - Added safety checks to prevent crashes during warp.

QUALITY OF LIFE:
- [REDACTED] hull mod description completely rewritten.
  - Clear mechanics explanation with exact percentages.
  - 20% hull restore, 25% per module, 35% cooldown reduction.
- Campaign rules added for ship purchasing and faction interactions.
- Expanded descriptions for ships, weapons, and systems.
- Complete README rewrite with new Fafnir Civil War lore.

TECHNICAL IMPROVEMENTS:
- Updated faction configuration and fleet doctrines.
- Improved sound balancing and audio system integration.
- Updated engine styles and visual effects.
- New icons for intel events, markets, and cargo items.
- Increased AI fleet variant diversity.
- Fixed ship system CSV references.
- Corrected sound and visual effect file paths.
- Fixed variant loadouts and fleet compositions.

Version 0.3.5
- Added new mechanics to the Sunsetter bounty fight.

Version 0.3.4
- NEW: Kuma-class capital ship.
- Added Breach Jammer ship system to the Juni-class.
- CHANGED: Several weapons now have DoT effect instead of armor stripping.
  - See Manongel Gun Launcher for example.
- Added more ship and weapon descriptions.
- Added/changed ship variants.
- Improved ship system AI behavior.
- Removed deprecated weapon effect scripts.
- Rebalanced built-in hullmods.
- Adjusted Sunsetter bounty fight.
- Updated faction configurations.

Version 0.3.3
- Updated Draconis faction configuration.
- Adjusted weapon and hull frequencies.
- Updated ship roles and market industry setup.
- Fixed sound references and CSV trail data for weapon effects.

Version 0.3.2
- CHANGED: Particle Burst Lance damage type from ENERGY to HIGH_EXPLOSIVE.

Version 0.3.1
- Rebalanced Rapier Autocannon and Particle Burst Lance.
- Updated ship variants accordingly.
- Finished incomplete names and descriptions.

Version 0.3.0
- NEW: Giausar-class Destroyer.
- NEW: Draconis warp retreat mechanic.
  - Ships now warp out instead of direct retreating.
- Improved several ship sprites.
- Updated projectile FX (.proj files).
- Reworked Twin Spear Cannon.
- Rebalanced Mangonel Gun Launcher (nerf).
- Rebalanced Eltanin-class Cruiser (nerf).
  - Changed large mount from Ballistic to Hybrid.
- Rebalanced Juza-class Cruiser.
- Added Bardiche missile AI.
- General weapon balance pass.
- Updated fleet doctrine.

Version 0.2.3
- NEW: Juza-class Heavy Cruiser.
- NEW: Juni-class Cruiser.
- Revised Bardiche missile role.
- Added 1 second cooldown to Evasion Protocol ship system.
- Rebalanced Estoc weapon.
  - Increased fire rate, reduced damage.
  - Updated weapon texture.
- Reduced Nodus engagement range.
- Improved audio balancing.
- Buffed Particle Burst Lance.
  - Changed weapon SFX.
- Reworked Emergency Power ship system.
  - Removed passive CR reduction.
  - Now consumes small amount of CR on activation.
  - Increased cooldown.
- Restored Asuia's built-in weapon.
  - Moved Asuia to bounty encounter.
- Reduced chaff/flare count (performance improvement).
- Reworked Errakis-class ship.
- Updated fleet doctrine.

Version 0.2.2
- Fixed ship variant configurations.

Version 0.2.1
- Added new Estoc SFX.
  - Reduced fire rate.
  - Increased reload time.
  - Improved accuracy.
- Updated MagicLib bounties (descriptions still needed).
- Added new Estoc flak sounds.
- Removed AI core spam from Kori and Vorium markets.
- Fixed Kori industry configuration.
- Fixed Halberd shield pierce mechanic.
- Removed extra engines from Asuia.

Version 0.2.0
- Added forums link to version file.
- NEW: Nodus fighter drone.
  - Includes built-in Arquebus SRM Launcher.
- NEW: Estoc flak cannon (small Razor Flak variant).
- Added missing Bardiche descriptions.
- Improved Phase Mine FX for Shaowei.
- Improved faction icon/banner.
- Updated Mk.II Durendal Cannon sprite.
- Improved Pulsar Jammer ship system.
  - AI now issues defend order when using system.
- Improved Emergency Power ship system.
  - Scales with hull size (less effective on larger ships).
  - Increased duration and cooldown.
  - Reduced charge-up and charge-down times.
- Buffed Alwaid Battlecarrier.
- Rebalanced Rapier Autocannon.
  - Ammo: 24 -> 6.
  - Range: 800 -> 900.
- Reduced fighter engagement ranges across the board.
- Fixed Razor Flak explosion FX.
- Fixed wing_data tagging issues.
- MAJOR: Reworked star system generation.
  - No longer uses .json for market definitions.
  - Fixes Fafnir system dual-faction ownership bug.
  - WARNING: Not backwards compatible with old saves.
- Improved engine FX.

Version 0.1.0
- Initial release.
