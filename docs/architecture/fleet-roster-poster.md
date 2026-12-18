# Fleet Roster Poster Generator

`tools/py/fleet_roster.py` renders a forum-ready PNG of the whole Draconis roster
straight from the mod's own data files, so it can be regenerated after any balance
pass instead of hand-edited in an image editor. Run it with:

```
python3 tools/py/fleet_roster.py [-o OUTPUT.png] [--scale 1.0] [--width 2600]
```

Default output is `graphics/fleet_roster.png`.

Requires Pillow (`python3 -c "import PIL"` to check) and network access only once,
to fetch the bundled font (already vendored under `tools/py/fonts/rajdhani/` — see
below, no network needed at run time).

## Data sources (all read live, nothing hardcoded)

- **`data/hulls/ship_data.csv`** — `parse_ship_data()` groups ships by the csv's own
  `#SECTION` markers (`#FRIGATES`, `#DESTROYERS`, ..., `#REDACTED`, `#PROTOTYPE`), so
  the poster's grouping always matches however the csv is currently organized. Pulls
  `name`, `id`, `designation` per row.
- **`data/hulls/<id>.ship`** — `load_hull()` gets `spriteName`, `width`/`height`,
  `center`, and `weaponSlots` per hull. Ships are drawn at **true relative scale** —
  one poster pixel per in-game sprite pixel — using these dimensions directly.
- **`data/variants/**/*.variant`** — indexed once at startup (`VARIANT_INDEX`) to
  resolve a modular ship's `"modules"` slot→module-variant mapping.
- **`data/world/factions/XLII_draconis.faction`** — the entire color palette
  (`BG_COLOR`, `STEEL`, `ACCENT`, and derived `GRID_COLOR`/`RULE_COLOR`/etc.) is read
  from this file's `darkUIColor`/`baseUIColor`/`brightUIColor` fields at import time.
  **If the faction's colors ever change, the poster re-skins itself automatically —
  don't hardcode colors here.**
- **`graphics/factions/draconis.png`** — the title-block logo. It's baked onto a
  solid navy square (no real alpha), so `chroma_key()` drops pixels close to
  `BG_COLOR` to transparent before compositing it onto the poster.

### Lenient JSON parsing gotcha

Several of these files aren't strict JSON: `.ship`/`.faction` files can have `#`
comments (full-line or trailing) and trailing commas before `}`/`]`, which
Starsector's own parser tolerates but Python's `json` module doesn't. Always load
them through `load_json_lenient()` (strips both) rather than `json.loads()` directly
— this bit both `XLII_module_jufeng_armor_left.ship` (a `# n points total.` comment
inside the `bounds` array) and `XLII_draconis.faction` (trailing commas + inline
`#` comments throughout).

## Layout model

- **Chains**: within a section, a ship named `"X Mk.II"` auto-chains to its
  unsuffixed `"X"` sibling (and further `"X Mk.III"` etc.), scoped per-section so it
  never falsely pairs same-named-but-different-role hulls (e.g. the two "Alsafi"
  rows — Tanker and Freighter — never chain, since neither has a Mk suffix).
- **Branching**: a chain's members aren't drawn in a flat row — each one after the
  first is offset vertically off the chain's baseline (`chain_offsets()`, an
  alternating fan: `[0, -unit, +unit, -2*unit, ...]`), connected by a right-angle
  "circuit trace" elbow line (`draw_elbow_connector`) with a chevron arrowhead. The
  offset unit is `STAGGER_FRACTION * base_sprite_height`, so the branch angle looks
  consistent whether it's a frigate's or a capital's Mk.II.
- **Row/section height accounting is baseline-relative**: every chain reports how
  far it extends `above` and `below` its own baseline; a row's height is the max
  `above`/`below` across its chains, and **all chains in a row share that row's
  baseline** so labels line up even when one chain branches and another doesn't. If
  you touch this math, the one bug that already bit this (see git history) was using
  `max()` instead of `min()` when finding how far a chain extends *above* baseline —
  `above` must be the most-negative (topmost) point, not the least-negative one, or
  a staggered Mk.II's corner-bracket undersizes itself and the sprite clips out the
  top.
- **Header clearance**: `HEADER_RULE_TO_CONTENT` exists specifically so a branching
  Mk.II (whose sprite top can land exactly at the row's allocated top with zero
  natural cushion) never visually crowds the section header above it. Don't shrink
  this without re-checking a section whose first chain has a Mk upgrade.
- Sections wrap to a new row only when they overflow `--width`; widen `--width`
  rather than fight wrapping if a section won't fit on one line.

## Config knobs (top of the file)

| Constant | Purpose |
|---|---|
| `SECTIONS` | Which csv `#HEADER` blocks appear, and their display titles, top to bottom. |
| `EXPERIMENTAL_SECTIONS` | csv headers merged into one `"Experimental"` section at the bottom (currently just `REDACTED`; add `"PROTOTYPE"` back in for the Proto-Draconis test-beds). |
| `EXCLUDE_IDS` | Ship ids left out of the roster regardless of section (currently Asuia, Shaowei). |
| `INCLUDE_MODULAR_SHIPS` | Gates whether `STATION_MODULE` hulls (Jufeng, Sunsetter) render at all — see below. |
| `MODULE_NUDGE` | Per-module manual position correction, see below. |

## Module compositing (`STATION_MODULE` hulls — Jufeng, Sunsetter)

`build_ship_sprite()` composites a modular ship's armor/weapon modules onto its base
hull by reading the base `.ship`'s `STATION_MODULE` weapon slots (`locations`,
`angle`) and the matching module's own `.ship` (`center`, `spriteName`), rotating
each module about its own `center` and placing that point at the slot's resolved
pixel position. Modules draw like turrets — always on top of the hull, ordered by
`renderOrderMod`.

**Coordinate convention**, derived (not documented anywhere in the engine API
stubs) from cross-checking engine-slot positions (always negative X = aft) and a
hull's `bounds` polygon aspect ratio against its own `width`/`height`:
`weaponSlot["locations"]` is `(forward, right)` in ship-space, 1 unit = 1 sprite
pixel. Since hull sprites are stored nose-up, this maps to pixels via
`ship_space_to_pixels()`: forward → `-pixel_y`, right → `-pixel_x` (see that
function's docstring before touching the sign — it was wrong once already and
produced mirrored left/right modules).

**Known-unresolved limitation**: a `.ship` file's `center` field is the hull's
general ship-space origin, not necessarily a module's true *attachment edge* — for
an elongated module like Jufeng's blade arms, that's the geometric middle of a
324px-tall sprite, not the end that actually plugs into the hull. Auto-placement
using `center` alone was confirmed wrong by in-game comparison (mirrored sides,
then — after fixing that — wrong forward/aft offset in inconsistent directions
between Jufeng and Sunsetter's own modules, ruling out a single formula fix).
`MODULE_NUDGE` is the escape hatch: a per-module-variant-id `(forward, right)`
ship-space correction added to the slot's own `locations` before placement. Sunsetter's
four modules were tuned this way and look correct; Jufeng's never converged (tried
-40 through -200, still wrong) which is why `INCLUDE_MODULAR_SHIPS = False` — flip
it once/if Jufeng's nudge is solved.

## Fonts & attribution

`tools/py/fonts/rajdhani/` bundles Rajdhani (Bold/SemiBold/Medium/Regular, OFL
licensed — `OFL.txt` in the same folder) from Google Fonts, so the poster doesn't
depend on whatever fonts happen to be installed on the machine that runs it. Don't
point `FONT_DIR` at a system font path.
