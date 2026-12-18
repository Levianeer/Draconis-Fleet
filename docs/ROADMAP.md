# Draconis Fleet — Roadmap

Last updated: 2026-12-17 (Migrated from `TODO.md`; archived completed 0.8.0 checklist items and Storyline Audit Phases 1–4 into `docs/ROADMAP_DONE.md`)

Finished 0.8.0 items and Storyline Audit Phases 1–4 are archived in `docs/ROADMAP_DONE.md`.

---

## Active Milestone · Version 0.8.0 Release

*Gate: all 0.8.0 storyline, Office Takeover crisis, art, and Second-in-Command tasks complete, `Draconis.jar` rebuilt cleanly in IntelliJ, and full end-to-end playtest passed before merging `beta` into `main`.*

- [ ] **Office Takeover Crisis Balance & Epilogue Pass (Storyline Phase 5):**
  - Fix `XLII_LongsightCrisisManager` victory math (`PLAYER_WINS` is currently unreachable because destroying all bastions does not drop pressure to `<= 0` when `marketCount * 2 > 0`).
  - Balance bastion spawn cadence, strength escalation, and victory/defeat thresholds.
  - Replace remaining placeholder copy in `XLII_LongsightBastionIntel` and add a proper Office Takeover conclusion/epilogue scene on player victory or defeat.
- [ ] **Finish Station Sprites:** complete remaining custom station sprite assets for 0.8.0.
- [ ] **Expand Second-in-Command Signals Skill Tree (`docs/architecture/signals-aptitude.md`):**
  - Rework 1–2 skills to add a debuff slowing enemy objective capture speed and a debuff reducing enemy autofire accuracy.
- [ ] **Rebuild `jars/Draconis.jar` & Final 0.8.0 Playtest:**
  - Rebuild artifact in IntelliJ IDEA (`Update Draconis.jar` commit on `beta`).
  - Playtest full 5-act storyline (`Fafnir Access` → `Blind Eye` → `Chain of Custody` → `Waste Not` → `Shapes of Old` → `Uplink to God` across all 4 endings + `Stellar Mirror` lockout), Korrin companion topics/mute/departure, and Extended Mode pricing.
