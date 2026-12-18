# Draconis Fleet — Handoff

Closed out: 2026-12-17, at commit `3c8325c` (Fix storyline bugs, ordering gates, and prose across Acts 1-5)

## Where we stopped
- **Storyline Audit & Fixes — Phases 1–4 (`3c8325c`, compiled with 0 `javac` errors & `csv_tool.py validate` OK, NOT yet in-game playtested):**
  - Fixed all critical softlocks/leaks across `rules.csv` and Java (gate logs exit, Fafnir bypass/mutual exclusion, Stellar Mirror raid reopen & market restore, `XLII_BuySP` cap, Waste Not hook market lock/deciv, Longsight Watchdog grace period & dialog-busy guards, Kori strike resume, raid reward idempotency, Bastion pre-finale restore).
  - Enforced strict 5-act ordering (`Waste Not` → `Shapes of Old`), Korrin hard gate signposting, Stellar Mirror / external Ring-Port lockouts, Burn the Machine aborting Stellar Mirror, August `markGone()` on Spare, and Office Takeover locking out Monroe's trade.
  - Updated quest trackers, fixed Korrin Talk menu/companion bugs, set `Waste Not` observation to 0 cores + Extended Mode payouts, deleted dead rules and `XLII_StoreCurrentDay` / `XLII_CalculateShipCost`.
  - Rewrote Longsight Watchdog dialogs into lowercase `/` verse voice, reconciled Waste Not / Kori post-raid / Michal continuity, gated post-endgame Korrin topics, scrubbed placeholders and `"XLII"` prose leaks, and completed the ~35-item typo sweep.
- **Docs & Agent Rules Migration:** migrated `CLAUDE.md` → `AGENTS.md`, moved system/story/lore/balance docs into tracked `docs/` (excluded from release zips via `.github/workflows/blacklist.txt`), and added `.claude/skills/closeout/SKILL.md`.

## Next up
- **Rebuild `jars/Draconis.jar` in IntelliJ IDEA** (commit separately as `Update Draconis.jar` on `beta`) before in-game testing `3c8325c`.
- **Storyline Phase 5 (`docs/ROADMAP.md`) — Office Takeover Crisis Balance & Epilogue Pass:** fix `XLII_LongsightCrisisManager` unreachable `PLAYER_WINS` condition, tune bastion cadence/pressure math, finish `XLII_LongsightBastionIntel` copy, and add the crisis resolution epilogue.
- Remaining 0.8.0 tasks: finish station sprites and expand Second-in-Command Signals skill tree (`docs/ROADMAP.md`).

## Loose threads
- `jars/Draconis.jar` has not been rebuilt yet since `3c8325c` (user rebuilds via IntelliJ IDEA).
- Phases 1–4 storyline fixes have been verified with `javac` (0 errors) and `csv_tool.py validate` (1078 unique data rows), but have not yet been playtested in Starsector.

## Open bugs worth knowing
- `XLII_LongsightCrisisManager` `PLAYER_WINS` is mathematically unreachable when `marketCount > 0` because destroying all bastions does not clear crisis pressure (`docs/ROADMAP.md`, Storyline Phase 5).
