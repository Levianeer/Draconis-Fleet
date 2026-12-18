# Hull Mod S-Mod & Tiered-Description Conventions

Recipe discovered while adding Story Point (S-mod) support to `XLII_SlapER`
(`src/levianeer/draconis/data/scripts/hullmods/XLII_SlapER.java`) and its combat plugin
`XLII_MistCloudsPlugin`. Use this whenever a hull mod needs an S-mod bonus, or a description that
scales by hull size — don't invent custom tooltip paragraphs for either; the base game has a
dedicated mechanism for both and players recognize the native look.

Reference reading in the decompiled API (paths relative to the Starsector game root):
- `src/starfarer.api/com/fs/starfarer/api/combat/BaseHullMod.java` — default S-mod plumbing.
- `src/starfarer.api/com/fs/starfarer/api/combat/HullModEffect.java` — the full interface contract.
- `src/starfarer.api/com/fs/starfarer/api/combat/ShipVariantAPI.java` — `getSMods()` /
  `getSModdedBuiltIns()`.
- `data/hullmods/hull_mods.csv` — vanilla's `ShieldShunt`/`shield_shunt` row and `Nav Relay`/
  `nav_relay` row are the canonical worked examples for the two conventions below.

## Checking whether a hull mod is S-modded

`BaseHullMod` already provides this — don't hand-roll it inside the hull mod's own effect class:

```java
public boolean isSMod(ShipAPI ship) {
    if (ship == null || ship.getVariant() == null || spec == null) return false;
    return ship.getVariant().getSMods().contains(spec.getId()) ||
            ship.getVariant().getSModdedBuiltIns().contains(spec.getId());
}
```

There's also an `isSMod(MutableShipStatsAPI stats)` overload for use inside
`applyEffectsBeforeShipCreation`, where a live `ShipAPI` isn't available yet.

**If the check needs to happen somewhere other than the hull mod's own `HullModEffect` instance**
(e.g. a separate `EveryFrameCombatPlugin` that doesn't have `spec` and isn't a `BaseHullMod`),
inline the same two-set check against the known hull mod ID string instead of trying to fetch the
hull mod's effect instance cross-class:

```java
private static boolean isSlapErSMod(ShipVariantAPI variant) {
    return variant.getSMods().contains(SLAP_ER_HULLMOD_ID) ||
            variant.getSModdedBuiltIns().contains(SLAP_ER_HULLMOD_ID);
}
```

`getSMods()` catches a mod the player S-modded onto the ship in the refit screen;
`getSModdedBuiltIns()` catches one that came S-modded already built into the hull. Check both,
always — missing either one is the most common bug here.

## Describing the S-mod bonus (tooltip)

Vanilla renders the "further improved by a story point" tooltip section as a **separate subsystem**
from the hull mod's normal description — it's driven by its own CSV column and method pair, and
fires independently of `shouldAddDescriptionToTooltip()` (so even a hull mod that fully custom-
builds its normal description via `addPostDescriptionSection`, like `XLII_SlapER` does, still gets
the native S-mod box for free).

1. **Fill in the `sModDesc` column** in `hull_mods.csv` (it's blank by default — easy to miss).
   Use `%s` placeholders exactly like the `desc`/`short` columns. Vanilla example
   (`shield_shunt` row): `"Increases the ship's armor by an additional %s."`
2. **Override `getSModDescriptionParam(int index, HullSize hullSize)`** in the hull mod's Java
   class to supply the values for those placeholders, one per index, `null` to stop. Vanilla
   example (`ShieldShunt.java`):
   ```java
   public String getSModDescriptionParam(int index, HullSize hullSize) {
       if (index == 0) return "" + (int) SMOD_ARMOR_BONUS + "%";
       return null;
   }
   ```
3. **Don't override `hasSModEffect()`** — `BaseHullMod`'s default already returns `true` as soon as
   `sModDesc` is non-empty (and doesn't start with `#`, which is the opt-out convention for a mod
   that has the column filled but shouldn't show the section). Only override it if you need to
   suppress the section conditionally.

Draconis worked example (`XLII_slap_er` row's `sModDesc`):
`"Adds an additional %s missile to the barrage, and increases each mist cloud's hull point pool by %s."`
paired with `XLII_SlapER.getSModDescriptionParam()` returning
`XLII_MistCloudConstants.SMOD_MISSILE_BONUS` / `SMOD_POOL_HP_BONUS`.

**Gotcha:** the CSV has a trailing empty column after `sModDesc` for `sprite` and a final blank
column — when hand-editing a row, count columns against the header (`name,id,tier,rarity,
tech/manufacturer,tags,uiTags,base value,unlocked,hidden,hiddenEverywhere,cost_frigate,cost_dest,
cost_cruiser,cost_capital,script,desc,short,sModDesc,sprite,`) rather than assuming the field is
last. Verify with a quick CSV-aware parse (not a naive comma split) after editing, since several
earlier columns (`tags`) are themselves comma-separated inside quotes.

## Describing a value that scales by hull size

When one sentence needs to show a frigate/destroyer/cruiser/capital-scaled number (which is also
the canonical hull-size order used by the `cost_frigate,cost_dest,cost_cruiser,cost_capital` OP
columns), vanilla's convention is a single slash-separated list, not four separate clauses:

> `"...by %s/%s/%s/%s, depending on [this ship's] hull size."`

Vanilla examples: `nav_relay` (`"increases nav rating of your fleet by %s/%s/%s/%s, depending on
this ship's hull size."`), `additional_berthing` (`"...by %s/%s/%s/%s, depending on hull size, or
by %s, whichever is higher."`). Draconis worked example (`XLII_SlapER`'s own
`addPostDescriptionSection`): `"Each deployed ship equipped with this hull mod adds %s/%s/%s/%s
missiles, depending on hull size, to a finite supply..."` with params `"1", "2", "3", "4"`.

Don't write out "X for frigates, Y for destroyers, Z for cruisers, W for capitals" — that's not
what the base game does and reads as un-idiomatic once you've seen the slash convention.
