# On-Hit Explosion FX Methodology

Recipe developed while reworking `XLII_LargeTorpOnHitEffect`, `XLII_EMPBlastOnHitEffect`, and
`XLII_NukeOnHitEffect`. Use this whenever asked to build or improve an `OnHitEffectPlugin`
explosion — it's the current house style for "big lingering blast" visuals.

Canonical examples, cleanest to most elaborate:
- `XLII_LargeTorpOnHitEffect` — the base recipe, fire-orange.
- `XLII_EMPBlastOnHitEffect` — same recipe re-themed blue, plus the Flamberge/Shashka arc mechanic.
- `XLII_NukeOnHitEffect` — same recipe re-themed pink/magenta, scaled ~2x, layered onto an
  existing detailed-explosion/lens-flare/ripple setup instead of replacing it.

## The layered blast recipe

Five `MagicRender.battlespace(...)` calls, all sharing **one random rotation angle** rolled once
per hit (`float angle = 360f * (float) Math.random();`) so every layer reads as one coherent
blast instead of independently-spinning pieces:

1. **Soft growing blob** — the initial flash. `XLII_explosion` sprite, small initial size, large
   positive growth, short duration (~0.25s total). Translucent (alpha ~140).
2. **Denser, contracting core** — a second, brighter blob with *negative* growth (it shrinks).
   This is what the LargeTorp rework was missing before it was pointed out: without a
   contracting layer, every element just grows, which reads as flat/uniform. Timing ~0.1/0.2/0.5s.
3. **Fast shockwave ring** — vanilla `graphics/fx/explosion_ring0.png` (a real ring shape, not a
   recolored blob — sprite *variety*, not just recoloring, is what sells the layering). Large
   growth, very short duration (~0.25s), additive blend, low alpha (~90) so it stays subtle.
4. **Afterglow** — the piece that gives the blast its lingering "hang time". See below.
5. **Lingering haze** — vanilla `graphics/fx/explosion3.png` (dark, non-additive). Slow growth,
   long fade (~2-3s total) so smoke drifts after the fireball has died.

```java
float angle = 360f * (float) Math.random();
MagicRender.battlespace(spr, point, new Vector2f(), new Vector2f(72, 72), new Vector2f(600, 600),
        angle, 0, COLOR_FRINGE, false, 0, 0.1f, 0.15f);          // soft growing blob
MagicRender.battlespace(spr, point, new Vector2f(), new Vector2f(96, 96), new Vector2f(-80, -80),
        angle, 0, COLOR_MID, false, 0.1f, 0.2f, 0.5f);           // contracting core
MagicRender.battlespace(ring, point, new Vector2f(), new Vector2f(120, 120), new Vector2f(1600, 1600),
        angle, 0, COLOR_RING, true, 0, 0.05f, 0.2f);             // shockwave ring
MagicRender.battlespace(spr, point, new Vector2f(), new Vector2f(200, 200), new Vector2f(60, 60),
        angle, 0, COLOR_AFTERGLOW, true, 0.15f, 0.6f, 1.8f);     // afterglow
MagicRender.battlespace(smoke, point, new Vector2f(), new Vector2f(130, 130), new Vector2f(90, 90),
        angle, 5, COLOR_SMOKE, false, 0.3f, 1.2f, 2.2f);         // lingering haze
```

### Why the afterglow layer is necessary (the "anime blast" problem)

`MagicRender.battlespace`'s `growth` parameter is a **constant px/sec rate applied over the
sprite's entire lifetime** (`fadein + full + fadeout`) — there is no way to "grow fast, then hold
size" within a single call; growth is linear for the whole duration. So simply stretching
`fadeout` on the flash blobs to make them last longer would balloon them to absurd sizes instead
of making them hang in place.

The fix: a dedicated **afterglow** layer that spawns already near the flash blobs' peak size, with
a small/gentle growth rate, and a long `full`+`fadeout`. It appears right as the flash blobs are
fading, sits roughly still, and dims slowly — giving the blast ~2-2.5s of visible lingering
presence instead of a ~0.25-0.4s flash-and-gone.

### Sizing heuristic

Scale the whole recipe off the weapon's actual blast radius, not gut feel. Nuke's blast radius is
2x the torpedo's (350 vs 175), so its layer sizes/growth are literally the torpedo's numbers x2.
When told to shrink/grow "the effect" by a percentage, scale every spatial value (sizes, growth,
particle radii/speeds) by that factor — leave timings (fadein/full/fadeout) alone unless asked,
since those control pacing, not footprint.

## Damage spec vs. visual spec split

Every one of these weapons keeps **two** `DamagingExplosionSpec`s: one that deals the real damage
(`create...ExplosionSpec`) and one purely for the detailed-explosion flash graphic
(`createCachedVisualExplosionSpec`, `setUseDetailedExplosion(true)`).

**Gotcha:** `DamagingExplosionSpec.showGraphic` defaults to `true`. If the damage spec doesn't
call `spec.setShowGraphic(false)`, it renders its own default (non-detailed) explosion graphic
*in addition to* the visual spec and the layered blast above — a redundant, unaccounted-for extra
flash that's easy to mistake for a separate bug. Always set it explicitly on the damage-only spec.

## EMP arc mechanic (Flamberge/Shashka pattern)

For weapons that should show crackling EMP arcs on hit, reuse this exact pattern rather than
inventing a new pierce-chance formula:

```java
boolean piercedShield = false;
if (shieldHit) {
    float pierceChance = ship.getHardFluxLevel() - 0.1f;
    pierceChance *= ship.getMutableStats().getDynamic().getValue(Stats.SHIELD_PIERCED_MULT);
    pierceChance *= 3f;
    piercedShield = (float) Math.random() < pierceChance;
}
if (!shieldHit || piercedShield) {
    int arcCount = MathUtils.getRandomNumberInRange(EMP_ARC_MIN, EMP_ARC_MAX); // 3-5
    for (int i = 0; i < arcCount; i++) {
        engine.spawnEmpArcPierceShields(source, point, target, target, DamageType.ENERGY,
                0f, (empDamage * EMP_DAMAGE_FRACTION) / arcCount, 100000f,
                "tachyon_lance_emp_impact", EMP_ARC_THICKNESS + (float) Math.random() * 5.2f,
                ARC_FRINGE, ARC_CORE);
    }
}
```

Arcs fire on a direct hull hit, or probabilistically on a shield hit that "pierces." Full opacity
colors are fine here — this is the intended visible arc effect, not something to hide.

**Do not** use `MagicLensFlare.createSharpFlare` with long length (~300px+) as a stand-in for
arcs — sharp lens flares are long thin streaks and read as arc-like lightning at a glance, which
caused real confusion during the EMPBlast rework (a "mystery arc" turned out to just be lens
flares). If a weapon wants both flares and arcs, keep flare length shorter and arcs visually
distinct (different color temperature, thickness).

If you need EMP damage delivery (`spawnEmpArc`/`spawnEmpArcPierceShields`) *without* any visual —
e.g. suppressing an old overtuned arc effect while keeping its damage/system-targeting behavior —
pass a fully transparent color (`new Color(0, 0, 0, 0)`) rather than deleting the call. The
`empDamAmount` parameter is the actual damage/system-targeting mechanism (which weapon/engine gets
zapped); swapping in a different direct-damage call risks changing that targeting behavior.

## Debugging checklist: "there's an extra/oversized effect I can't find in the script"

Things that have turned out to be the hidden culprit, in order of how often they come up:

1. **The `.proj` file's own `behaviorSpec.explosionSpec`** (for `PROXIMITY_FUSE` missiles). This
   is the engine's native warhead detonation, rendered automatically and totally independent of
   the `onHitEffect` Java class — its `radius`/`coreRadius` drives both the visual blast size *and*
   the actual splash-damage falloff. Always check the weapon's `.proj` file, not just the script.
2. **`DamagingExplosionSpec.showGraphic` defaulting true** on a damage-only spec (see above).
3. **Long `MagicLensFlare` streaks** being mistaken for arcs (see above).
4. **A decorative/cosmetic layer added earlier in the same rework** that got recolored to match
   the palette and is now indistinguishable from "the original" effect being complained about —
   check what you added this session before assuming it's something external.

## Sprite assets in use

| Sprite | Source | Role |
|---|---|---|
| `fx`/`XLII_explosion` | mod | flash blobs, afterglow — reused at different sizes/colors/growth |
| `graphics/fx/explosion_ring0.png` | vanilla | shockwave ring |
| `graphics/fx/explosion3.png` | vanilla | smoke/haze |

Load vanilla sprites by direct path: `Global.getSettings().getSprite("graphics/fx/explosion3.png")`.