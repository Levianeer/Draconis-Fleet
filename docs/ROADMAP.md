# Draconis Fleet — Roadmap

Last updated: 2026-12-27 (Locked in design & 5-chunk plan for Storyline Director's Cut & Korrin Writing Pass)

Finished 0.8.0 items and Storyline Audit Phases 1–4 are archived in `docs/ROADMAP_DONE.md`.

---

## Active Milestone · Version 0.8.0 Release

*Gate: all 0.8.0 storyline, Office Takeover crisis, art, and Second-in-Command tasks complete, `Draconis.jar` rebuilt cleanly in IntelliJ, and full end-to-end playtest passed before merging `beta` into `main`.*

- [ ] **Storyline Director's Cut & Korrin Writing Pass (Before Phase 5):**
  - **Chunk 1 — Early Lore & Longsight Detour (`rules.csv`):** rework `XLII_bar_gaterumor_listen` (ghost administrative posting code `"Ladon"` + `"feelings"` typo), align `XLII_gateOpenLogs` to the actual `XLII_gateLog1`–`4` fragments, tighten `XLII_longsight_to_august_answer_sel` (~35–40% shorter; murkier without being coy about established canon), fix `"causalities"` in `XLII_august_debrief_beat3risky`, and change `"face resolves"` → `"feed resolves"` in `XLII_longsight_to_august_arrive_sel` / `XLII_interception_open`.
  - **Chunk 2 — Monroe Finale & Epilogue (`rules.csv` + `XLII_BurnTheMachineEpilogue.java`):** dial back `XLII_monroe_finale_*` into Monroe's cold, institutional voice, and update Monroe's exit in `XLII_BurnTheMachineEpilogue` (commands the opening defense, reads the turn early, slips out on a fast courier before the bastion breaks).
  - **Chunk 3 — Ancker Rift Intercept, Ladon Sunsetter & Independent `To Eclipse the Sun`:** remove `showEscapeReveal` / `showAnckerTaunt` from `XLII_KoriStrike.java` so Kori Strike ends dead on August's Execute/Spare verdict; add a `CurrentLocationChangedListener` firing a pure-dialogue intercept on Fafnir → Hyperspace exit (dying Rift wake, teasing a Sunsetter Battleship, setting `$XLII_anckerInterceptDone`); deploy a dedicated non-dropping/unboardable Sunsetter `.variant` in Ladon's Burn the Machine defense (`XLII_OfficeGarrisonManager.java`); rework `bountySunsetter` in `magicBounty_data.json` into an Independent venture gated strictly on `$XLII_anckerInterceptDone` (canonizing two Sunsetters).
  - **Chunk 4 — August 100-Rep One-Off Unencrypted Chat:** keep August's standing comm portrait `XLII_unknown` permanently (`XLII_PersonEmilAugust.java`), add temporary `reveal`/`mask` portrait rulecmd (plus reveal his face during in-person flagship boarding in `XLII_KoriStrike.java`), add exact `1.0f` Korrin rep check, and implement the one-off unencrypted chat (repeat-greeting replacer + `"You wanted to speak with me?"` menu option → Face-to-Face ask/decline + longer Dual-100 August+Korrin branch covering why he left Korrin on your bridge and succession → diegetic narrowing Q1→Q2→Q3 aimed unconsciously at himself → pencil-tap micro-tell & immediate disconnect).
  - **Chunk 5 — Elias Korrin Writing Pass (`rules.csv`):** rewrite all 21 level-1 gift transitions across the 7 gifts, resolve hanging-question `Understood` dead-ends (favoring short payoff exchanges where intended + natural closers on the rest), and aggressively remove repeated stage-direction tics (`He does not/doesn't`, `A beat/pause`, `turns it over`, `sets ... down`, `He is already`, `Flat,`).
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
