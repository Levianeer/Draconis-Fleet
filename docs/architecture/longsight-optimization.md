# Longsight Optimization Condition

Location: `econ/conditions/longsight/`

Market condition representing Longsight quietly optimizing Draconis colonies once it's back
online. Mirrors the DRACON system's ownership-sync shape (see `docs/architecture/dracon-condition.md`)
but has its own gate and its own (much simpler) effect.

- `LongsightOptimizationCondition` - marker `BaseMarketConditionPlugin`. No stat effects; flavor
  tooltip only. All real behavior lives in the monitor below.
- `LongsightOptimizationMonitor` - `EveryFrameScript`, registered unconditionally in
  `XLII_ModPlugin.onGameLoad()` (independent of Nexerelin and of DRACON).

**Gate**: `$XLII_nanoforgeQuestComplete` - set by the same rules.csv row that fires
`XLII_NanoforgeExchange install` (`XLII_nanoforge_deliver_success`, see
`docs/architecture/longsight.md`'s Quest Flow table). This is the Pristine Nanoforge actually being
installed on Kori's Orbital Works, not the later uplink grant - the condition activates on
delivery, well before any Cave/Commit ending is decided.

**Ownership sync** (`syncConditions()`, daily): every non-hidden market gets the condition if
`nanoforgeInstalled && DRACONIS.equals(market.getFactionId())`, loses it otherwise - identical
add/remove shape to `DraconisSteelCurtainMonitor`.

**Periodic effect** (`runMonthlyOptimization()`, every `OPTIMIZATION_INTERVAL_DAYS` = 14 days):
collects every market currently carrying the condition, shuffles it, and takes the first
`round(count * OPTIMIZATION_SHARE)` (`OPTIMIZATION_SHARE` = 0.25, minimum 1 if any are eligible) -
**a random 25% of markets, one improvement each**, not 25% of the sector's industries. On each
picked market, calls `Industry.setImproved(true)` on one random industry where
`canImprove() && !isImproved()` - the same flag the vanilla story-point "Improve Industry" UI
option sets, just applied here for free/automatically rather than through the player spending a
point. No settings.json toggle or config class - both constants live directly on the monitor,
matching `DraconisSteelCurtainMonitor`'s level of complexity rather than DRACON's (this system has
nothing like DRACON's five-factor score to justify a `*Config` singleton).

Markets naturally stop being picked once every industry they have is either already improved or
can't be improved at all (`Population and Infrastructure`, etc.) - `canImprove()`/`isImproved()`
already encode that, no extra bookkeeping needed.

**No player-facing message** (author request) - improvements happen silently; only a `log.info`
per improved industry, no `MessageIntel`/campaign UI notification. A player notices only by
checking a colony's industries.

**Data registration**: `data/campaign/market_conditions.csv`, id `draconis_longsight_optimization`,
name "Optimization Singularity", icon `graphics/icons/reports/overhead.png` (vanilla asset, no new
art added).

**Not yet tuned/playtested**: the 25%/14-day numbers are starting values from the author's spec,
not balanced against how many industries a typical Draconis market has or how quickly the
sector-wide pool of improvable industries would exhaust in a real playthrough.
