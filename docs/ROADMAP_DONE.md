# Draconis Fleet — Completed Roadmap

Archived finished tasks moved out of `docs/ROADMAP.md`. Read only when a pointer sends you here.

---

## Version 0.8.0 (Completed Items)

### Storyline Audit & Fixes (Phases 1–4, `3c8325c`, 2026-12-17)
- [x] **Phase 1 — Critical Bugs, Softlocks & Leaks:** fixed `XLII_gateOpenLogs` dead-end leave option, Fafnir bypass flag unset & path mutual exclusion, Stellar Mirror raid dialog deferred reopen & market restore, `XLII_BuySP` permanent cycle cap, `Waste Not` hook market lock timing & deciv cleanup, `XLII_LongsightWatchdog` grace-period & dialog-busy guards, `XLII_KoriStrike` resume recovery, `XLII_DeliverRaidReward` idempotency, and `XLII_OfficeSystem.ensureBastionBeforeFinale()`.
- [x] **Phase 2 — Strict 5-Act Ordering, Permanent Lockouts & Companion Gates:** enforced sequential `Waste Not` → `Shapes of Old` gating, Korrin hard gate signposting on Acts 1–2, `Stellar Mirror` permanent lockout of `Blind Eye` and active Draconis quests, `Burn the Machine` aborting `StellarMirrorQuestMission`, `XLII_PersonEmilAugust.markGone()` on Spare as well as Execute, Office Takeover locking out Monroe's organ-for-core trade, Ancker/Korrin gone-forever placement guards, and unmutable leave popups.
- [x] **Phase 3 — Trackers, Companion Mechanics & Dead Code Removal:** updated `ShapesOfOldMission` and `LongsightQuestMission` trackers, fixed Korrin Talk menu live-prune/first-command/`returnToStation`, fixed AIO bar/hostile-activity guards, set `Waste Not` observation to 0 AuxCog Cores with Extended Mode credit scaling, fixed `XLII_BuyShip` rep formatting and `XLII_RingPortAssault` casualty baseline, deleted dead `XLII_StoreCurrentDay` and `XLII_CalculateShipCost`, and removed dead `rules.csv` rows.
- [x] **Phase 4 — Prose Rewrites, Continuity Gates & Copy-Edit Sweep:** rewrote `XLII_LongsightWarning` and `XLII_LongsightConfrontation` into Longsight's lowercase `/` verse voice, reconciled Waste Not / Kori post-raid / Michal continuity, gated post-endgame Korrin casual topics, scrubbed placeholders and `"XLII"` prose leaks, aligned `korrin_topics.csv` barks, and fixed 30+ typos across `rules.csv`, `korrin_idle_lines.csv`, and Java.

### Pre-Audit 0.8.0 Checklist (Migrated from `TODO.md`)
- [x] Optional LunaLib refit button to convert regular Draconis hulls (excluding FortySecond `.skin` variants) to/from Automated at any Draconis market, gating AuxCog Core hullmod text on LunaLib presence.
- [x] August's store `"Is there anything special you could offer?"` plays once, followed by a shorter generic response.
- [x] Korrin Companion intel toggle to mute campaign alerts/barks without disabling features.
- [x] August's `"About Korrin"` post-Ring-Port dialogue gated behind actually having Korrin recruited.
- [x] Waste Not installation assault no longer affects AIO faction reputation.
- [x] Post-Pristine Nanoforge follow-up scene with August revealing his ambitions vs. Monroe's.
- [x] Unique intel images per quest instead of a shared icon.
- [x] Reworked Waste Not Observe vs. Attack choices into dialogue without requiring transponder-off approach; added pre-commit picket fleet preview and confirmation.
- [x] Added post-Waste Not dialogue chain with August (accuse vs. request cores, routing core requests to Monroe).
