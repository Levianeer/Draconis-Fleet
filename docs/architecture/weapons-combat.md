# Weapons & Combat Systems

## Automat Cannon & Ammo Selector

**Status: Unfinished**

Large built-in `XLII_automat` turret controlled by the `XLII_ammo_selector` ship system.

### Ammo Selector Modes (`XLII_AmmoSelectorStats`, `scripts/shipsystems/`)

Cycles three modes on activation:

| Mode | RoF | Effect |
|---|---|---|
| KINETIC | +30% | +25% projectile speed |
| HE | −20% | EMP damage + shield pierce chance |
| FRAG | −10% | Splits into 8 submunitions with proximity/timed fuze |

### Weapon Effect (`XLII_AutomatWeaponEffect`, `scripts/weapons/`)

Reads the active mode from stats on fire:
- **HE**: Sets damage type, detonates with EMP arcs on hit, detonates at max range for misses
- **FRAG**: Sets damage type, splits projectiles into submunitions on impact

## Beam weapon_data.csv Fields

Beams (`"specClass":"beam"`) interpret several `weapon_data.csv` columns differently than normal weapons, and two columns do nothing at all for them:

- **chargeup**: TIME for the beam to ramp from zero to full charge. Visibly fades in, dealing 33% DPS and generating 33% flux/sec during this phase. If the `.wpn` has `"beamFireOnlyOnFullCharge":true`, the beam deals no damage (but still costs flux) until charge-up finishes.
- **chargedown**: TIME to fade from full charge to zero. Same 33%/33% partial dealing as chargeup, in reverse.
- **burst size**: TIME spent firing at full charge (100% DPS/flux). Leave blank for a sustained beam that fires as long as the trigger is held.
- **burst delay**: TIME the weapon cools down after a burst, counted from the end of chargedown.
- **Avoid sub-frame chargeup/chargedown values** (e.g. `0.005`s, under one frame at 60fps) — they're prone to frame-timestep rounding jitter right at the two transitions that matter most for a crisp-feeling beam. Leave them blank (`0`) instead, even for a "very short burst" weapon; use `burst size` for the short full-charge window instead.
- **`autocharge` / `interruptibleBurst` are `ProjectileWeaponSpecAPI`-only fields** (`BeamWeaponSpecAPI` has no such methods) — setting them in a beam's `.wpn` is silently ignored. For a beam that needs to *feel* like a rapid multi-pulse burst, layer a custom `BeamEffectPlugin` (set via `"beamEffect"` in the `.wpn`) that pulses the beam's width/sound/particles on its own short `IntervalUtil` timer during `beam.getBrightness()>=1`, rather than trying to force the underlying CSV timings to be extremely tiny. See `XLII_ParticleLanceBurstEffect` (`scripts/weapons/`) for Draconis's version of this pattern, modeled on Diable Avionics's `Diableavionics_fastBurstsEffect`.

## Missile AIs

Location: `scripts/ai/`

Custom `MissileAIPlugin` implementations for each missile type. Registered in `XLII_ModPlugin.pickMissileAI()` by weapon ID.