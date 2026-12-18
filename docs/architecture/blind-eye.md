# Blind Eye

A rules.csv-driven questline in which Fleet Admiral August uses the player as an off-book asset to seize Ring-Port station before the AIO can intervene. All acts (0–3, 5) are implemented. Act 4 (AIO thread) is cut.

**Blind Eye ends at Act 5 (the Kori debrief).** `BlindEyeQuestMission`'s `Stage` enum stops at
`Stage.COMPLETED`, reached the instant `$XLII_blindEyeComplete` is set. Everything past that point -
the Office referral, Monroe's vetting, the nanoforge exchange, the sector tour, Longsight's own
contact, and the Burn the Machine ending - is now tracked by three *separate*, sequential missions
rather than one: `OfficeReferralMission` ("Chain of Custody"), `ShapesOfOldMission` ("Shapes of
Old"), and `LongsightQuestMission` ("The Uplink"). The first of those,
`OfficeReferralMission`, is created independently via `BeginMission OfficeReferralMission` from the
same "is there anything else" beat that used to just set `$XLII_officeReferralPending` with no
tracker of its own. See `docs/architecture/longsight.md` for all of that. The original
Blind-Eye/Sigma-Longsight split was the roadmap's own step 1 from `ENDING_ROADMAP.md`, done as a
UI/architecture change with the underlying rules.csv gates left untouched; the later three-way split
(step 3d) followed the same principle - nothing in this file's Office Referral section below moved
or changed, only which mission object watches for it.

Prerequisite: `$global.XLII_logConversationComplete = true` (Fafnir Gate log conversation completed).

`BlindEyeQuestMission` can start in two places: from gate log fragment 4 (`XLII_gateLog4`), or earlier from "Listen in" on the Gate Rumor bar vignette (`XLII_bar_gaterumor_listen`). Starting from the rumor puts the mission in `Stage.FIND_GATE`, with a marker on `XLII_fafnir_gate`. It moves on to `EXPLORE_GATE` once `$global.XLII_gateLogRead` is set. A second `BeginMission` call does nothing, because `setGlobalReference` fails when the mission already exists.

---

## Quest Flow

| Act | Entry trigger | Java involved | Gate flag set |
|-----|--------------|---------------|---------------|
| 0 — Prerequisites | Fafnir Gate log conversation | — | `$global.XLII_logConversationComplete` |
| 1 — The Note | `MarketPostDock` at any Draconis market | — | `$global.XLII_blindEyeNoteReceived` |
| 2 — Elias Korrin | `MarketPostDock` at Ring-Port (transponder off) + `OpenCDE` on Elias | `XLII_RevealEliasKorrin`, `XLII_Characters` | `$global.XLII_blindEyeMissionActive` |
| 3 — Assault | `pickInteractionDialogPlugin` at pirate Ring-Port | `XLII_RingPortAssault`, `XLII_CampaignPlugin` | `$global.XLII_ringPortTaken` |
| 4 — AIO thread | **CUT** — deferred post-launch | — | (`$global.XLII_blindEyeDeclined` preserved as dormant hook) |
| 5 — Debrief | August conversation after Ring-Port taken | — | `$global.XLII_blindEyeComplete` |

---

## Act 1 — The Note

**Rules (no Java):**

| Rule ID | Trigger | Key conditions | Effect |
|---------|---------|----------------|--------|
| `XLII_blind_eye_note_start` | `MarketPostDock` | Draconis faction, `logConversationComplete`, `!blindEyeNoteReceived` | Fires scene text; opens option `blind_eye_look` |
| `XLII_blind_eye_note_look` | `DialogOptionSelected` | `$option == blind_eye_look` | Adds note text; opens option `blind_eye_pocket` |
| `XLII_blind_eye_note_pocket` | `DialogOptionSelected` | `$option == blind_eye_pocket` | Sets `$global.XLII_blindEyeNoteReceived = true`; fires `PopulateOptions` to return to market menu |

---

## Act 2 — Ring-Port / Elias Korrin

### Transponder gate

| Rule ID | Trigger | Key conditions | Effect |
|---------|---------|----------------|--------|
| `XLII_ring_port_transponder_gate` | `MarketPostDock` | `blindEyeNoteReceived`, `!transponderVerified`, `XLII_IsAtRingPort`, `XLII_IsTransponderOff` | Runs `XLII_RevealEliasKorrin`; sets `$global.XLII_transponderVerified = true` |

`XLII_RevealEliasKorrin` is a rule command (`src/.../rulecmd/XLII_RevealEliasKorrin.java`) that calls `XLII_Characters.revealEliasKorrin()`, making Elias visible in the Ring-Port comm directory. This is the only correct way to show him — do not write to the comm directory directly.

### Elias Korrin character (`XLII_Characters.java`)

`createEliasKorrin()` — called once at mod init:
- ID: `XLII_elias_korrin`, Rank: `AGENT`, Post: `POST_AGENT`, Faction: Draconis
- **Initially hidden** in Ring-Port's comm directory until `$global.XLII_transponderVerified`
- Tagged `$XLII_elias_heir_apparent = true` internally (character note for future use)

`updateCharacterPlacements()` — called on game load and after market ownership changes:
- Ring-Port pirate-controlled: Elias visible only if `transponderVerified`
- Ring-Port Draconis-owned: Elias always visible
- Uses `ImportantPeopleAPI` to persist the character across ownership changes

### Michal — not a live character (stale in an earlier version of this doc)

**This doc previously described a full `XLII_Characters.java` character for Michal** (`createMichal()`,
`revealMichal()`, a comm-directory presence, an `XLII_michal` tag) plus a dedicated "Elias-mentions-
Michal intercept" rule set and a standalone "Michal contact dialog" in rules.csv. **None of that
exists in the current codebase** — confirmed by grepping `src/` (zero matches for "michal", any
casing) and `data/campaign/rules.csv` (Michal appears only as a name inside Korrin's own dialogue
text, never as a comm-directory contact or a `PersonAPI` character). He was cut down from a
standalone NPC to purely a character moment for Korrin — too many characters for what the beat
needed. See "Michal's fate" under Act 3 below for how he's actually handled now.

### Elias briefing dialog chain

| Rule ID | Trigger | Key conditions | Effect |
|---------|---------|----------------|--------|
| `XLII_elias_init` | `OpenCDE` | tag `XLII_elias_korrin`, `!blindEyeMissionActive`, `!blindEyeDeclined`, `!ringPortTaken` | Runs `ShowPersonVisual`; fires `XLII_EliasIntro` |
| `XLII_elias_intro_continue` | `XLII_EliasIntro` | — | Intro scene; option `elias_continue` |
| `XLII_elias_briefing` | `DialogOptionSelected` | `$option == elias_continue` | Briefing text; fires `XLII_EliasOptions` |
| `XLII_elias_opt_why` | `XLII_EliasOptions` | `!elias_askedWhy` | Adds option 1 |
| `XLII_elias_opt_occupants` | `XLII_EliasOptions` | `!elias_askedOccupants` | Adds option 2 |
| `XLII_elias_opt_accept` | `XLII_EliasOptions` | — | Always present: option 3 |
| `XLII_elias_opt_decline` | `XLII_EliasOptions` | — | Always present: option 4 |
| `XLII_elias_why` | `DialogOptionSelected` | `$option == elias_why` | Sets `elias_askedWhy = true`; re-fires `XLII_EliasOptions` |
| `XLII_elias_occupants` | `DialogOptionSelected` | `$option == elias_occupants` | Sets `elias_askedOccupants = true`; re-fires `XLII_EliasOptions` |
| `XLII_elias_accept` | `DialogOptionSelected` | `$option == elias_accept` | Sets `$global.XLII_blindEyeMissionActive = true`; `EndConversation` |
| `XLII_elias_decline` | `DialogOptionSelected` | `$option == elias_decline` | Sets `$global.XLII_blindEyeDeclined = true`; `EndConversation` |

### Return and active-mission states

| Rule ID | Trigger | Key conditions | Effect |
|---------|---------|----------------|--------|
| `XLII_elias_return` | `OpenCDE` | tag `XLII_elias_korrin`, `blindEyeDeclined`, `!blindEyeMissionActive`, `!ringPortTaken` | Re-offers mission; `elias_return_accept` sets mission active and clears declined flag |

*(Note: `XLII_elias_active` and `XLII_EliasActiveOptions` were removed as unreachable dead code — once `$XLII_blindEyeMissionActive` is set, `XLII_CampaignPlugin` intercepts every Ring-Port dock directly into `XLII_RingPortAssault`. The dev skip buttons live on `XLII_EliasOptions` before accepting.)*

---

## Act 3 — Taking Ring-Port

### Plugin dispatch (`XLII_CampaignPlugin.java`)

`pickInteractionDialogPlugin()` at Ring-Port checks:
- `market.getFactionId() == PIRATES`
- `$global.XLII_blindEyeMissionActive == true`
- `$global.XLII_ringPortTaken != true`

If all true: returns `new XLII_RingPortAssault()` at `MOD_SPECIFIC` priority.

### `XLII_RingPortAssault.java` (`src/.../events/XLII_RingPortAssault.java`)

The plugin uses a two-phase state enum: `BRIEFING` and `POST_ASSAULT` (confirmed against the current
source — this doc previously named the second phase `MICHAL_CHOICE`, which does not exist).

| Method | Purpose |
|--------|---------|
| `init()` | Routes on `state`; if `BRIEFING` shows pre-assault options; if `POST_ASSAULT` shows the current beat via `showBeat(currentBeat)` |
| `launchAssault()` | Creates defender fleet (200 CP, `patrol-large`); opens `FleetInteractionDialogPluginImpl` |
| `createDefenderFleet()` | First Fleet Remnant pirates fleet |
| `showPostAssaultDialog()` | Sets `state = POST_ASSAULT`; spawns a transient `EveryFrameScript` that re-opens the same plugin instance deferred by one frame |
| `showBeat0()`–`showBeat5()` / `showBeatDetail()` | The five sequential RISKY/SAFE/Story-Point decision beats (Breach, First Resistance, Civilians, Command Center, Last Stand) that make up the assault's aftermath narrative. Each beat's difficulty is modified by prior choices (`computeModifierForBeat()`, `getBeatContextLines()`) so the five reads as one accumulating consequence chain, not five independent screens. No Michal-specific beat exists. |
| `completeVictory()` | Takes no arguments (this doc previously said `completeVictory(boolean michalSurvived)` — stale). Calls `transferMarketDirect()`; sets `$global.XLII_ringPortTaken = true`; **unsets `$global.XLII_blindEyeMissionActive`**; dismisses dialog |
| `transferMarketDirect()` | Full market transfer to Draconis faction; clears pirate personnel; creates admin, station commander, portmaster; restores Elias as visible contact; if Nexerelin present, calls `captureMarket()` for diplomacy hooks |

### Michal's fate

There is no in-mission spare-or-kill choice. Michal is Korrin's fellow Ring-Port records clerk,
referenced only in dialogue — his fate is resolved retroactively, well after this Act, through two
separate rules.csv threads, both keyed off the Blind Eye assault's own casualty tier
(`$global.XLII_raidCostly`, set from the fraction of marines lost across the five beats — see
"Marine cost" in the Player-Facing Requirements Audit below):

- An immediate beat, gated on `$global.XLII_michalSurvived`, fires the first time Korrin is spoken to
  after Ring-Port falls. **That flag is never set `true` anywhere in the codebase** (grepped both
  `src/` and `rules.csv` — it appears only as a read condition), so in practice the `!michalSurvived`
  branch always fires: Korrin tells the player plainly that Michal isn't on the post-capture intake
  manifest, framed as an ambiguous, unresolved cost he owns without excusing ("I set the timing on
  that operation. I didn't set what happened at his desk. That part was you.").
- Much later, an optional Korrin companion Talk-menu thread ("Use the clearance. Find out what
  happened to Michal," gated on `WELCOMING` rep) lets the player commission a trace, resolving on
  `$global.XLII_raidCostly`: destroyed with the rest of the administrative archive (costly raid) or
  quietly transferred out eleven days before the assault and alive in Hegemony paperwork (clean
  raid).

`notifyLeave()` in the FID delegate calls `showPostAssaultDialog()` (not `completeVictory()` directly). This deferred re-open is necessary because the FID dialog must fully close before a new plugin can take focus.

`$global.XLII_blindEyeMissionActive` is unset inside `completeVictory()`, not by rules.csv. This gates the switch from "active mission" to "victory" dialog without a rules collision.

**Bug fix (author request): `launchAssault()`'s `FIDConfig` now sets `noLeaveOptionOnFirstEngagement = true`** (same fix as `XLII_KoriStrike.launchBattlegroupFight()` - see `docs/architecture/longsight.md`'s "The fleet fight" section for the full mechanism). Without it, the pre-battle screen offered both a plain "Disengage"/"Attempt to disengage" and a Story-Point-cost "Disengage by executing a series of special maneuvers," either of which let the player skip the whole scripted assault with zero combat, confirmed by reading the decompiled `FleetInteractionDialogPluginImpl.java` directly. Confirmed safe to force here specifically because a loss still has a way back in: `notifyLeave()`'s losing branch (despawns the defender fleet, logs) never clears `$XLII_blindEyeMissionActive`, so `pickInteractionDialogPlugin()`'s own re-intercept (above) reopens a fresh `XLII_RingPortAssault` at `BRIEFING` the next time the player docks at Ring-Port - no standing menu option needed, unlike Kori's `XLII_kori_opt_battlegroup_retry`, because the retry mechanism here is the docking intercept itself.

### Post-victory Elias dialog

| Rule ID | Trigger | Key conditions | Effect |
|---------|---------|----------------|--------|
| `XLII_elias_victory` | `OpenCDE` | tag `XLII_elias_korrin`, `ringPortTaken`, `!blindEyeVictoryAcked` | Victory epilogue; options lead to `$global.XLII_blindEyeVictoryAcked = true` |
| `XLII_elias_contact` | `OpenCDE` | tag `XLII_elias_korrin`, `ringPortTaken`, `blindEyeVictoryAcked` | Permanent contact state; minimal interaction |

### Dev Testing (added this session, author request)

The FID fight plus its five-beat post-assault dialogue chain was the single biggest time sink in
testing this arc - every wording pass on the beats meant re-fighting First Fleet's defenders first.
Two new dev buttons work around this at two different granularities:

| Rule ID (option) | Label | Effect |
|---|---|---|
| `XLII_elias_dev_opt_skip_fight` / `_n_skip_fight` | `>> (dev) skip fight` | Calls `XLII_RingPortAssault.devSkipToPostAssault()` - skips only the FID combat, opens straight on Beat 0. The five beats, their dialogue, and `finalizeRaid()`/`completeVictory()` at the end are all untouched - for iterating on the beat writing itself. |
| `XLII_elias_dev_opt_instant_victory` / `_n_instant_victory` | `>> (dev) instant victory` | Calls `XLII_RingPortAssault.devSkipToVictory()` - skips the fight *and* all five beats, applying `completeVictory()`'s end state directly. For testing anything downstream (this debrief, August's, the nanoforge quest) without touching this arc's own content. |

**Each option is wired onto two different triggers, both `$global.isDevMode`-gated, so there is a
route in with zero prerequisites and a route in for anyone already mid-quest:**

| Trigger | Row ids | Reachable when |
|---|---|---|
| `XLII_EliasOptions` | `XLII_elias_dev_opt_skip_fight_early` / `_instant_victory_early` | On *every* contact with Elias before accepting or declining - `XLII_elias_init` carries no "already seen" flag, so this Q&A screen re-fires on every dock/comm until the player commits one way or the other. No marines, no prior clicks. **This is the real fix - see the bug below.** |
| `XLII_EliasActiveOptions` | `XLII_elias_dev_opt_skip_fight` / `_instant_victory` | Only once `$global.XLII_blindEyeMissionActive` is set, i.e. after accepting and clicking "Launch the assault" for real at least once. Kept as a convenience for a save that's already past that point - not the primary entry. |

Both pairs reuse the *same* option ids (`elias_dev_skip_fight`/`elias_dev_instant_victory`) and
therefore the *same* two `DialogOptionSelected` handler rows (`XLII_elias_dev_n_skip_fight`/
`_n_instant_victory`) - `DialogOptionSelected` doesn't care which menu raised the option, so adding
the second entry point needed no new handler, just two more option-adding rows.

**Bug found by the author testing this (real, not hypothetical): the `XLII_EliasActiveOptions`
placement doesn't actually skip the assault - it requires having (mostly) done it already.**
`$global.XLII_blindEyeMissionActive` is only ever set inside `XLII_BeginAssault.execute()`, which
fires *from* `XLII_elias_confirm_launch` - i.e. the player has to hold 500 marines
(`XLII_HasMarinesForAssault`), accept via `XLII_EliasOptions`, and click "Launch the assault" for
real before `_active` (and its dev buttons) becomes reachable at all. `XLII_BeginAssault` does open
`XLII_RingPortAssault` at `BRIEFING` rather than straight into combat, so a player *can* click
"Leave" there without fighting and the flag stays set - but "gather 500 marines, accept, confirm,
launch, then back out" is not a shortcut past the assault, it's most of the assault's own setup.
Fixed by adding the `XLII_EliasOptions` placement above, which has none of those prerequisites.
**First placed in Korrin's Companion Talk menu (`XLII_KorrinTalkOptions`) before either of the
`XLII_elias_*` placements - also wrong, found by the same round of author testing.** That menu is
only reachable from the intel screen once Korrin is aboard as a companion
(`ABOARD_OFFICER`/`ABOARD_RESERVE` - see `docs/architecture/korrin-companion.md`'s state table), which
is always *after* Ring-Port is taken and Korrin has been recruited through it - a "skip the fight
that takes Ring-Port" button is already moot by then. Both wrong placements were removed outright
(via the new `csv_tool.py remove-row` command, added this session for exactly this) rather than left
in place alongside the fix.

Both are plain static methods on `XLII_RingPortAssault` (`devSkipToPostAssault()`/
`devSkipToVictory()`), each re-checking `Global.getSettings().isDevMode()` itself as a second gate,
invoked via two one-line rulecmd classes (`XLII_DevSkipRingPortFight`/`XLII_DevSkipRingPortVictory`,
`campaign/rulecmd/`, unchanged by the relocation above) that just `dialog.dismiss()` then call the
static method - the same shape as every other custom command in this mod.

**Not idempotent, by design - acceptable for a dev-only tool.** Neither method gates on
`!$global.XLII_ringPortTaken`. Running either through to completion re-runs
`transferMarketDirect()`, which creates a fresh admin/commander/portmaster NPC set and adds them to
the comm directory every time - fine for a one-off dev click, but repeated use on the same save will
accumulate duplicate NPCs. If that ever becomes a real problem, the fix is a guard at the top of
`completeVictory()` itself (`if (mem.getBoolean(MEM_TAKEN)) return;`), not in the dev rulecmd, since
the FID-loss retry path doesn't have this problem and shouldn't be touched to fix a testing-only
concern.

---

## Act 4 — Cut

Entire AIO confrontation thread deferred post-launch. `$global.XLII_blindEyeDeclined` is preserved as a dormant hook for a future "Athebynian route" — do not repurpose it.

---

## Act 4b — External Capture Resolution

Handles the case where Ring-Port changes hands outside the scripted assault (player raid, Nexerelin invasion, third-party capture). Detected by `XLII_IsRingPortTakenExternally` rule command: market faction ≠ pirates AND `$XLII_ringPortTaken` is false.

Two paths based on whether the quest had started (note received):

### Pre-quest (`!$global.XLII_blindEyeNoteReceived`)

August commends the player. Pays 500,000 credits (50,000 in Extended Mode). The entire downstream questline (nanoforge, Longsight) is cut off.

| Rule ID | Trigger | Key conditions | Effect |
|---------|---------|----------------|--------|
| `XLII_admiral_ext_prequest_opt` | `XLII_AdmiralMainMenu` | tag `XLII_fleet_admiral_emil`, `IsRingPortTakenExternally`, `!blindEyeNoteReceived`, `!blindEyeComplete` | Injects option `ring_port_ext_prequest` |
| `XLII_admiral_ext_prequest_init` | `DialogOptionSelected` | `$option == ring_port_ext_prequest` | August acknowledges; fires `XLII_AugustExtPrequestContent` |
| `XLII_august_ext_prequest_body` | `XLII_AugustExtPrequestContent` | — | Options: `ring_port_ext_helped` (claim credit) or `ring_port_ext_info` (neutral) |
| `XLII_august_ext_prequest_helped` | `DialogOptionSelected` | `$option == ring_port_ext_helped` | August commends; fires `XLII_AugustExtPrequestReward` |
| `XLII_august_ext_prequest_info` | `DialogOptionSelected` | `$option == ring_port_ext_info` | August acknowledges; fires `XLII_AugustExtPrequestReward` |
| `XLII_august_ext_prequest_reward` | `XLII_AugustExtPrequestReward` | — | `FireBest XLII_AugustExtPrequestPayout`; sets resolution flags; `BeginMission BlindEyeQuestMission`; returns to main menu |
| `XLII_august_ext_prequest_payout` | `XLII_AugustExtPrequestPayout` | — | `XLII_DeliverExternalReward 500000` |
| `XLII_august_ext_prequest_payout_ext` | `XLII_AugustExtPrequestPayout` | `$global.extendedMode` | `XLII_DeliverExternalReward 50000` |

### Mid-quest (`$global.XLII_blindEyeNoteReceived`)

August is displeased — the operation's value was in controlling the transition, not just the outcome. Pays 500,000 credits (150,000 in Extended Mode). Downstream questline cut off.

| Rule ID | Trigger | Key conditions | Effect |
|---------|---------|----------------|--------|
| `XLII_admiral_ext_midquest_opt` | `XLII_AdmiralMainMenu` | tag `XLII_fleet_admiral_emil`, `IsRingPortTakenExternally`, `blindEyeNoteReceived`, `!blindEyeComplete` | Injects option `ring_port_ext_midquest` |
| `XLII_admiral_ext_midquest_init` | `DialogOptionSelected` | `$option == ring_port_ext_midquest` | August's controlled displeasure; fires `XLII_AugustExtMidquestContent` |
| `XLII_august_ext_midquest_body` | `XLII_AugustExtMidquestContent` | — | Reduced payment text; option `ring_port_ext_mid_ack` |
| `XLII_august_ext_midquest_close` | `DialogOptionSelected` | `$option == ring_port_ext_mid_ack` | `FireBest XLII_AugustExtMidquestPayout`; sets resolution flags + unsets `blindEyeMissionActive`; `BeginMission BlindEyeQuestMission`; returns to main menu |
| `XLII_august_ext_midquest_payout` | `XLII_AugustExtMidquestPayout` | — | `XLII_DeliverExternalReward 500000` |
| `XLII_august_ext_midquest_payout_ext` | `XLII_AugustExtMidquestPayout` | `$global.extendedMode` | `XLII_DeliverExternalReward 150000` |

### Flags set by both paths

- `$XLII_ringPortTaken = true` — prevents assault intercept, satisfies downstream gates
- `$XLII_ringPortTakenExternally = true` — gates nanoforge quest off, advances `BlindEyeQuestMission` to COMPLETED
- `$XLII_blindEyeVictoryAcked = true` — skips Elias victory dialog
- `$XLII_blindEyeComplete = true` — marks Ring-Port debrief done
- `$XLII_blindEyeMissionActive = false` — (mid-quest only) cleans up active mission state

### Two bugs found and fixed (both reward rules)

**The intel entry never showed completed - root cause: it often didn't exist.** In the pre-quest
path specifically, none of `XLII_admiral_ext_prequest_opt`'s conditions require the player to have
ever read the Fafnir Gate logs or triggered `BeginMission BlindEyeQuestMission` - a player can raid
Ring-Port and talk to August about it having never engaged the Blind Eye chain at all. Setting
`$XLII_ringPortTakenExternally` etc. in that case just writes to sector memory with no
`BlindEyeQuestMission` instance around to react to it - a mission's declarative stage
transitions (`setStageOnCustomCondition`, formerly `setStageOnGlobalFlag` - see
`docs/architecture/intel.md` for why that changed) are a no-op if the mission was never created.
Fixed by adding `BeginMission
BlindEyeQuestMission` to both reward scripts, positioned **after** the flag-setting lines. If no
tracker exists yet, `create()` -> `determineStartingStage()` sees `ringPortTakenExternally` already
true and bootstraps straight to `Stage.COMPLETED`, which `accept()`'s initial `setCurrentStage` call
immediately resolves as a success stage - intel entry appears and completes in the same beat. If a
tracker already exists (mid-quest, or a pre-quest player who happened to read the logs earlier
without progressing), `setGlobalReference("$XLII_blindEye_missionRef")` returns false,
`create()` aborts cleanly per `BaseHubMission.createAndAbortIfFailed`, and `BeginMission` is a safe
no-op - the existing tracker completes via its own already-registered `checkStageChangesAndTriggers`
cycle instead.

**Paid twice.** Root cause not fully pinned down against the engine's own (obfuscated) rule
dispatch - `FireAll`/`FireBest` are both documented in this codebase (see the rules-csv skill's
`doesCommandAddOptions()` note, and `XLII_Korrin`'s own history) as capable of running a script
expression twice under some option-collection paths, and each reward is invoked through a
`FireAll`/`FireBest` chain from the player's dialogue choice. Rather than chase the exact
call path further, `XLII_DeliverExternalReward` now guards the actual credit transfer with a
one-shot sector-memory flag (`$XLII_externalRewardPaid`), checked and set atomically at the top of
`execute()` - a second invocation, however it happens, is now a logged no-op. This is the
appropriate fix regardless of mechanism: a one-time reward must never double-pay.

---

## Act 5 — August Debrief

Player returns to Fleet Admiral August after Ring-Port is taken. The debrief surfaces as an option in August's normal main-menu dialog (`XLII_AdmiralMainMenu`).

Entry conditions: `$global.XLII_ringPortTaken = true`, `!$global.XLII_blindEyeComplete`.

| Rule ID | Trigger | Key conditions | Effect |
|---------|---------|----------------|--------|
| `XLII_admiral_debrief_opt` | `XLII_AdmiralMainMenu` | tag `XLII_fleet_admiral_emil`, `ringPortTaken`, `!blindEyeComplete` | Injects option `ring_port_debrief` into August's menu |
| `XLII_admiral_debrief_init` | `DialogOptionSelected` | `$option == ring_port_debrief`, tag `XLII_fleet_admiral_emil` | Opening August text; fires `XLII_AugustDebriefBranch` |
| `XLII_august_debrief_intro` | `XLII_AugustDebriefBranch` | — | August on Korrin's performance; options: `debrief_ack` (close) or `debrief_elias` (press on Elias) |
| `XLII_august_debrief_ack` | `DialogOptionSelected` | `$option == debrief_ack`, tag `XLII_fleet_admiral_emil` | Sets `$global.XLII_blindEyeComplete = true`; re-fires `XLII_AdmiralMainMenu` |
| `XLII_august_debrief_elias` | `DialogOptionSelected` | `$option == debrief_elias`, tag `XLII_fleet_admiral_emil` | August on Elias; fires `XLII_AugustDebriefElias` |
| `XLII_august_debrief_elias_text` | `XLII_AugustDebriefElias` | — | Final August line; option `debrief_elias_close` |
| `XLII_august_debrief_elias_close` | `DialogOptionSelected` | `$option == debrief_elias_close`, tag `XLII_fleet_admiral_emil` | Sets `$global.XLII_blindEyeComplete = true`; re-fires `XLII_AdmiralMainMenu` |

`$global.XLII_michalSurvived` is **never referenced** in the debrief — and, per "Michal's fate" above,
is never set `true` anywhere at all, so there's nothing live to branch on. August's silence on Michal
in the debrief still reads as intentional in effect; just note it's not omitting a real toggle-able
outcome, since none exists at this point in the flow. Do not add a branch referencing it.

---

## Office Referral — Director Monroe

Not one of the numbered acts above (those cover the Ring-Port capture arc only) - this sits later,
inserted between August's Cooperative-rep nanoforge offer and the offer itself. August no longer
hands the nanoforge assignment over directly - he defers to the Alliance Intelligence Office, which
insists on vetting anyone about to be read into Longsight-adjacent material. An Office fleet
intercepts the player, hands over Ladon's coordinates, and stands the bastion's defenses down; the
player then travels there under their own power and speaks with Director Haspel Monroe before
August will actually offer the job.

Entry conditions: same as the old direct-offer path - `$tag:XLII_fleet_admiral_emil`,
`XLII_CheckAdmiralRep`, `$option == XLII_nanoforge_discuss`.

| Rule ID | Trigger | Key conditions | Effect |
|---------|---------|----------------|--------|
| `XLII_nanoforge_discuss_eligible` | `DialogOptionSelected` | `$option == XLII_nanoforge_discuss`, `XLII_CheckAdmiralRep`, `!nanoforgeQuestOffered` (unchanged gate) | August defers to the Office instead of offering the job; sets `$global.XLII_officeReferralPending = true` and fires `XLII_BeginOfficeContact` (previously set `nanoforgeQuestOffered` directly) |
| `XLII_admiral_main_nanoforge_discuss_opt` | `XLII_AdmiralMainMenu` | ...existing conditions + `!officeReferralPending` + `XLII_CheckDaysSince XLII_nanoforgeDiscussGateDay 7` (added this session) | "There's another matter I'd like to raise" - now hidden once the referral has been made, so it can't re-fire; also can't appear until a week after every other prerequisite is already true, giving the trust-arc scenes (`main-story-endings.md`'s "0b") pacing room. The day-counter self-starts via `XLII_CheckDaysSince`'s own lazy-store behavior (see `.claude/skills/rules-csv` custom-command notes) - no separate `XLII_StoreCurrentDay` call needed. |
| `XLII_admiral_main_office_followup_opt` | `XLII_AdmiralMainMenu` | `blindEyeComplete`, `!ringPortTakenExternally`, `officeVettingComplete`, `!nanoforgeQuestOffered` | Injects "I've spoken with the Office" once Monroe's dialogue has closed |
| `XLII_office_followup_offer` | `DialogOptionSelected` | `$option == XLII_office_followup`, `officeVettingComplete`, `!nanoforgeQuestOffered` | August actually offers the nanoforge job (the original offer text, moved here); sets `$global.XLII_nanoforgeQuestOffered = true` |

### The intercept (`XLII_OfficeContactMonitor.java` / rules.csv `# Office Contact Intercept`)

Same shape as `XLII_FafnirSystemMonitor` (tagged fleet, re-issued `INTERCEPT` assignment each tick,
`XLII_CampaignPlugin` catches the resulting interaction) but spawns its own small fleet
(`FleetTypes.INVESTIGATORS`, `INTELLIGENCE_OFFICE` faction) near the player rather than
commandeering an existing patrol - the Office has no roaming fleets in normal space to borrow from.
The fleet is forced non-hostile (`MemFlags.MEMORY_KEY_MAKE_NON_HOSTILE`) regardless of faction
standing, so AIO-crisis rep swings elsewhere in the mod can't accidentally make it unapproachable.

**Leashed to the player, not left to search.** A plain re-issued `INTERCEPT` against a fleet that has
lost contact just makes it path toward the target's last known position and search from there - fine
for an ordinary patrol, not acceptable for a one-shot story courier that has to land. Each check tick,
if the fleet has drifted more than `MAX_LEASH_DISTANCE` (1500 su) from the player, it's repositioned
back to `SPAWN_DISTANCE` (1000 su) on a fresh random bearing before the `INTERCEPT` assignment is
reissued - `repositionNearPlayer()`, shared with the initial spawn placement in `spawnContactFleet()`.
Tightened from an original 6000/3000 su (author report: the fleet was "often" losing the player
outright) - that wide a leash let a slow escort keep losing ground to a fast player fleet faster than
the periodic re-leash check (`checkInterval`, also tightened from 5s to 2s) could close it again.

**Despawn plays a real Transverse Jump instead of vanishing outright.** `onContactFired()` used to
call `fleet.despawn()` directly; it now arms the vanilla `Abilities.TRANSVERSE_JUMP`
(`FractureJumpAbility`, id `fracture_jump`) on the fleet and activates it - the same
`addAbility`/`getAbility(id).activate()` pattern vanilla's own `RemnantThemeGenerator` uses to arm
`Abilities.TRANSPONDER` on a non-player Remnant fleet, confirmed this isn't player-only. A transient
`EveryFrameScript` then polls `AbilityPlugin.isInProgress()` and despawns the fleet once the jump has
played out (or after a 15-second safety timeout, in case the ability can't activate for some other
reason - pure leak prevention, not expected to trigger in practice since `FractureJumpAbility.isUsable()`
allows any AI-mode fleet regardless of fuel).

`XLII_BeginOfficeContact` (a `BaseCommandPlugin`) registers the monitor immediately, mid-session,
the same way `XLII_NanoforgeExchange.give` registers `XLII_LongsightWatchdog` - so the player
doesn't have to reload before the intercept can fire. `XLII_ModPlugin.onGameLoad()` re-registers it
on subsequent loads via `XLII_OfficeContactMonitor.shouldRegister()`.

The dialog itself is now rules.csv-only (`XLII_OfficeContactScene` / `XLII_office_contact_ok_sel`,
"# Office Contact Intercept" in the "Longsight Quest" section). **Shows the intercepting fleet's own
commander** via a bare `ShowPersonVisual` (falls back to `fleet.getCommander()` for a
`CampaignFleetAPI` interaction target, per the decompiled `ShowPersonVisual.java` rulecmd source) -
same mechanism `XLII_FafnirBFIntercept`/`XLII_FafnirTJIntercept` already use. **Correction to this
doc's own prior claim**: this section used to describe the scene as deliberately anonymous/
no-portrait, "matching" those two Fafnir intercepts - they were never actually anonymous (both carry
a bare `ShowPersonVisual` in their own rows), so the claim was simply wrong; fixed by adding the same
command here instead of leaving the mismatch in place. Was `XLII_OfficeContactDialog.java` (deleted);
`pickInteractionDialogPlugin()` now returns `RuleBasedInteractionDialogPluginImpl("XLII_OfficeContactScene")`
for the tagged fleet instead. On the single "Understood" option:
- sets `$XLII_officeContactDone = true` (stops the monitor, advances the intel text)
- sets `XLII_OfficeSystem.ACCESS_GRANTED_FLAG = true` - the **real** flag, for real, stands the
  bastion's garrison down for good
- calls `XLII_CompleteOfficeContact` (new rulecmd), which despawns the contact fleet
  (`XLII_OfficeContactMonitor.onContactFired`) - the one piece that still needs Java, since
  `fleet.despawn()` has no rules.csv equivalent
- `DismissDialog`, not `EndConversation` - standalone bare scene, no parent menu

### Monroe's dialogue (rules.csv `# Monroe Vetting`)

**Correction to this doc's own prior claim**: this section used to describe `XLII_MonroeVettingDialog.java`
as still hand-rolled Java. That class no longer exists - it was already ported to rules.csv (found
stale while documenting the Office Contact port above; there is no other record of when the Monroe
port itself happened). Dispatched the same way as before: `XLII_CampaignPlugin.pickInteractionDialogPlugin()`
returns `RuleBasedInteractionDialogPluginImpl("XLII_MonroeVetting")` when the interaction target's id
equals `XLII_OfficeSystem.BASTION_ID`.

Basic tree, now `# Monroe Vetting` in rules.csv: `XLII_MonroeVetting` (the dialog's fixed initial
trigger) now leads with an Ancker escort scene ahead of Monroe herself - added this session, see
"Ancker's Escort" below - before reaching `XLII_monroe_vetting_begin`, which carries Monroe's actual
opening statement and fires `XLII_MonroeQAMenu`, a Pattern-8 persistent-menu Q&A loop
(`XLII_monroe_qa_why_opt` / `XLII_monroe_qa_place_opt`, each gated `!$monroeAsked*` and prunable in
any order, `XLII_monroe_qa_proceed_opt` always present) that always leaves `Say what you came to say`
to advance. `XLII_monroe_proceed_sel` shows her verdict and a single `Understood` close;
`XLII_monroe_close_sel` sets `$global.XLII_officeVettingComplete = true`, then (as of this session)
routes through Ancker's own exit beat before the dialog actually dismisses.

### Ancker's Escort (added this session)

The courier fleet transmission stays exactly as documented above (anonymous, no portrait, purely
logistics) - what's new sits entirely inside the `XLII_MonroeVetting` dialog itself, ahead of
Monroe's original opening. Daniel Ancker (already introduced separately, if the player got the
`XLII_AIOOperativeBarEvent` bar event at Ring-Port after the assault - a probabilistic event, not a
guarantee) meets the player at Ladon and walks them the rest of the way in, replacing the original
"two marines with no faction markings" framing with a character the player may already know.

Two branches on `$global.XLII_aio_operative_revealed`: `XLII_monroe_vetting_open` (met - sets session `$anckerWasMet = true 0`) and `XLII_monroe_vetting_open_unmet` (unmet - sets `$anckerWasMet = false 0` and `$global.XLII_aio_operative_revealed = true`). `XLII_ancker_escort_opt_role_met` and `_unmet` branch on `$anckerWasMet` so unmet players actually see `"Ask what he does for the Office"`. Both open with a non-character arrival paragraph (identical text in both branches) describing the transit into Ladon's bastion itself - checkpoints, sensor cycling, a docking nobody scheduled - establishing the Office's paranoia through the environment rather than dialogue.

**Reworked this session** so that arrival paragraph is a genuinely portrait-less beat, not just
narration ahead of Ancker's own line in the same block: both rows call `ShowDefaultVisual` (the
bastion's own interaction image, not a person) and end in a plain `Continue`
(`ancker_escort_arrival_met` / `ancker_escort_arrival_unmet`) into a new pair of rows
(`XLII_ancker_escort_greeting_met` / `_unmet`) that swap to Ancker's portrait and deliver his actual
greeting. The player reads the approach alone before any character appears on screen.

Both greeting rows lead into a small Q&A (`XLII_AnckerEscortOptions`: why he's the one who came /
what's under Kori / keep walking) that never confirms or denies what's under Kori. **Reworked this
session** to match the Monroe Q&A pattern below it in the same dialog: answering "why he's the one
who came" or "what's under Kori" sets a session-only `!$anckerAskedRole`/`!$anckerAskedKori` flag and
re-fires `XLII_AnckerEscortOptions` instead of forcing a `Continue` click, so the option vanishes but
the player can still ask the other one before moving on. "Keep walking" (`XLII_ancker_a_escort_silent`,
option id `ancker_escort_move_on` - renamed this session from "Say nothing, keep walking" /
`ancker_escort_silent`, which read as contradictory once reachable after already asking one or both
questions) is the always-present, unflagged "move on" pick, exactly like Monroe's own
`monroeProceed` - picking it (or having asked both questions) leads into the shared continuation
beat and a portrait-swap handoff (`XLII_ancker_escort_handoff`, no text of its own per the
execution-order rule) into `XLII_monroe_vetting_begin`.

On the way out, `XLII_ancker_escort_exit` gives him one foreboding line, then a plain `Continue`
(`ancker_escort_exit_continue`) into a new row, `XLII_ancker_escort_exit_continue` (added this
session, split out the same way as the arrival beat), which calls `ShowDefaultVisual` and delivers a
second, non-character paragraph describing the docking-ring escort visibly multiplying on the way
out - a wordless show of force, not a threat spoken aloud - before the real `DismissDialog`. Ancker's
own line was planted deliberately, since he's the one who delivers Longsight's recovered epitaph
transcript later in Burn the Machine (see `docs/architecture/longsight.md` and
`ENDING_ROADMAP.md` step 3d).

**Historical lesson, still relevant to any *other* hand-rolled `InteractionDialogPlugin` in this
mod** (`XLII_RingPortAssault`, `XLII_KoriStrike`, and any future one built the same way):
`optionSelected()` must call `dialog.addOptionSelectedText(optionData)` itself (guarded by
`if (text != null)`) if it wants the player's chosen option echoed into the transcript.
`RuleBasedInteractionDialogPluginImpl` calls this internally, so rules.csv content - including this
scene, now - gets it for free; raw `InteractionDialogPlugin` implementations do not, and the engine
has no other auto-echo path (confirmed against `RuleBasedInteractionDialogPluginImpl` source: the
one place it would print the text directly is commented out - `addOptionSelectedText` is the real
mechanism). Found and fixed in the old `XLII_MonroeVettingDialog` after the first version shipped
without it: every click silently advanced state with no visible trace of what was "said," reading
as one unbroken monologue. `XLII_RingPortAssault.optionSelected()` is the confirmed-working
reference for the exact pattern: `if (text != null) { dialog.addOptionSelectedText(optionData); }`
as the first line of the method.

Dispatch is gated on `$XLII_officeReferralPending && !$XLII_officeVettingComplete` only - it does not
itself check `XLII_OfficeSystem.ACCESS_GRANTED_FLAG`, but in practice the bastion stays genuinely
hostile (and therefore unreachable without a fight) until `XLII_office_contact_ok_sel` flips that
flag for real, so the two are no longer decoupled in effect the way they were in the first pass.

### Navigation

`MEET_THE_DIRECTOR` and `RETURN_FROM_DIRECTOR` are two separate `Stage` values specifically so the
map marker can move: **these now live on `OfficeReferralMission`** (see
`docs/architecture/longsight.md` - the Blind Eye split moved everything from the Office referral
onward into a tracker of its own, and a later split gave the referral/vetting/nanoforge stretch
specifically its own tracker separate from the ending), whose `addStageMarkers()` registers Ladon's
bastion as "important" for `MEET_THE_DIRECTOR` and August for `RETURN_FROM_DIRECTOR` /
`DELIVER_NANOFORGE`. (`CONFRONT_AUGUST` / `KORI_STRIKE` / `BASTION` markers now belong to
`LongsightQuestMission`, created much later in the questline - see "Quest Flow" in
`docs/architecture/longsight.md`.)
`setStageOnCustomCondition(Stage.RETURN_FROM_DIRECTOR, new GlobalBooleanChecker("$XLII_officeVettingComplete"))`
advances the stage - and therefore swaps the marker - the instant Monroe's dialogue closes, with no
custom `updateStageFixups()` code needed. The bastion sits in a `THEME_HIDDEN` system, but an important
marker still points to it like any other quest location, the same way vanilla story missions guide
players to remote undiscovered systems. The bastion marker is present for the whole
`MEET_THE_DIRECTOR` stage (from the moment August defers, not just after the courier's
transmission); this is a minor narrative looseness, not a bug - see
`addNextStepText`/`addDescriptionForNonEndStage`'s `MEET_THE_DIRECTOR` (two-way: awaiting contact /
contacted, travel there) and `RETURN_FROM_DIRECTOR` (report to August) cases, keyed on
`XLII_OfficeContactMonitor.CONTACT_DONE_FLAG`.

---

## Memory Flags

| Flag | Scope | Set by | Meaning |
|------|-------|--------|---------|
| `$global.XLII_logConversationComplete` | global | Fafnir gate rules.csv | Prerequisite gate |
| `$global.XLII_blindEyeNoteReceived` | global | `XLII_blind_eye_note_pocket` | Act 1 complete |
| `$global.XLII_transponderVerified` | global | `XLII_ring_port_transponder_gate` | Elias revealed at Ring-Port |
| `$global.XLII_elias_askedWhy` | global | `XLII_elias_why` | Optional briefing question |
| `$global.XLII_elias_askedOccupants` | global | `XLII_elias_occupants` | Optional briefing question |
| `$global.XLII_blindEyeMissionActive` | global | `XLII_elias_accept` / `XLII_elias_return_accept`; **unset** by `XLII_RingPortAssault.completeVictory()` | Assault plugin gate |
| `$global.XLII_blindEyeDeclined` | global | `XLII_elias_decline`; cleared on return-accept | Dormant Athebynian-route hook |
| `$global.XLII_ringPortTaken` | global | `XLII_RingPortAssault.completeVictory()` or external debrief rules | Act 3 complete; assault plugin will not re-fire |
| `$global.XLII_ringPortTakenExternally` | global | External debrief rules (`XLII_august_ext_prequest_reward` / `XLII_august_ext_midquest_close`) | Ring-Port taken outside scripted assault; gates off nanoforge quest and advances `BlindEyeQuestMission` to COMPLETED |
| `$global.XLII_michalSurvived` | global | **Never set anywhere in the codebase** (read-only condition in two rules.csv rows) | Dead flag — the `!michalSurvived` branch of Korrin's post-Ring-Port beat always fires. See "Michal's fate" under Act 3. Michal's real fate is tracked instead by `$global.XLII_raidCostly` via the later companion trace thread. |
| `$global.XLII_blindEyeVictoryAcked` | global | `XLII_elias_victory_close` / `XLII_elias_victory_ack_close` | Victory dialog acknowledged |
| `$global.XLII_blindEyeComplete` | global | `XLII_august_debrief_ack` / `XLII_august_debrief_elias_close` / external debrief rules | Quest fully closed |
| `$global.XLII_officeReferralPending` | global | `XLII_nanoforge_discuss_eligible` | August has deferred the nanoforge job to the Office; hides the discuss option, gates the bastion dialogue intercept, keeps `XLII_OfficeContactMonitor` registered |
| `$global.XLII_officeContactDone` (`XLII_OfficeContactMonitor.CONTACT_DONE_FLAG`) | global | `XLII_office_contact_ok_sel` | The courier fleet delivered Ladon's coordinates; stops the contact monitor, advances intel text |
| `$global.XLII_officeAccessGranted` (`XLII_OfficeSystem.ACCESS_GRANTED_FLAG`) | global | `XLII_office_contact_ok_sel` | The real hostility-gate flag; standing this down for real is what makes the bastion reachable without a fight |
| `$global.XLII_officeVettingComplete` | global | `XLII_monroe_close_sel` (rules.csv) | Monroe's dialogue is done; unlocks the August follow-up that actually offers the nanoforge job |

---

## Key Java Classes

| Class | Package | Role |
|-------|---------|------|
| `XLII_RingPortAssault` | `campaign/events/` | Act 3 assault `InteractionDialogPlugin`; handles combat, the five post-assault decision beats, victory, market transfer |
| `XLII_Characters` | `campaign/characters/` | Creates and places Elias Korrin; manages comm-directory visibility. Does not include Michal — see "Michal — not a live character" above |
| `XLII_RevealEliasKorrin` | `campaign/rulecmd/` | Rule command; calls `XLII_Characters.revealEliasKorrin()` |
| `XLII_CampaignPlugin` | `campaign/` | `pickInteractionDialogPlugin()` hook that dispatches `XLII_RingPortAssault` |
| `XLII_IsRingPortTakenExternally` | `campaign/rulecmd/` | Condition command; true when Ring-Port is no longer pirate-controlled and `$XLII_ringPortTaken` is false |
| `XLII_DeliverExternalReward` | `campaign/rulecmd/` | Delivers fixed credit reward (500K) for external capture resolution |
| `BlindEyeQuestMission` | `campaign/intel/blind_eye/` | Quest tracker intel; stage descriptions and per-stage map markers. Ends at `Stage.COMPLETED` (the Kori debrief) - see `docs/architecture/longsight.md`'s `OfficeReferralMission` for everything immediately after |
| `XLII_OfficeContactMonitor` | `campaign/intel/blind_eye/` | `EveryFrameScript`; spawns and re-tasks the Office intercept fleet, mirroring `XLII_FafnirSystemMonitor` |
| `XLII_BeginOfficeContact` | `campaign/rulecmd/` | Rule command; registers `XLII_OfficeContactMonitor` mid-session (same pattern as `XLII_NanoforgeExchange.give` registering `XLII_LongsightWatchdog`) |
| `XLII_CompleteOfficeContact` | `campaign/rulecmd/` | Rule command; despawns the contact fleet (`XLII_OfficeContactMonitor.onContactFired`) - called from `XLII_office_contact_ok_sel` in rules.csv, the only piece of the old `XLII_OfficeContactDialog` that still needed Java |
| `XLII_StoreCurrentDay` | `campaign/rulecmd/` | Infrastructure for time-gated checks (available but not yet used by Blind Eye) |
| `XLII_CheckDaysSince` | `campaign/rulecmd/` | Infrastructure for time-gated checks (available but not yet used by Blind Eye) |
| `XLII_DevSkipRingPortFight` | `campaign/rulecmd/` | Dev-only; calls `XLII_RingPortAssault.devSkipToPostAssault()` - see "Dev Testing" above |
| `XLII_DevSkipRingPortVictory` | `campaign/rulecmd/` | Dev-only; calls `XLII_RingPortAssault.devSkipToVictory()` - see "Dev Testing" above |

---

## Gotchas

- `XLII_blindEyeMissionActive` is unset inside `completeVictory()`, not by any rules.csv action. This is load-bearing: `XLII_elias_victory` does not check for it, so clearing it in Java is what gates the switch from "active mission" to "victory" dialog without a rules collision.
- Do not write Elias into the comm directory directly. Always go through the corresponding rule command (`XLII_RevealEliasKorrin`) or `updateCharacterPlacements()`. The visibility state must stay in sync with the memory flags and market ownership. Michal has no comm-directory presence to manage — see "Michal — not a live character" above.
- The assault plugin guard requires the market to still be pirate-controlled (`Factions.PIRATES`). If market ownership changes via another code path before the player launches the assault, the plugin will silently not fire.
- `$global.XLII_blindEyeDeclined` is intentionally dormant. It is preserved for a future "Athebynian route" expansion. Do not repurpose it or treat its presence as an error state.
- Nexerelin is detected at runtime inside `transferMarketDirect()`. If present, `captureMarket()` is called for diplomacy hooks. If absent, the transfer proceeds via direct market API calls. Both paths must leave Elias's comm-directory entry in a valid state.
- Always gate new rules on **existing** flags guaranteed to be set on saves already in the relevant state. Gating on a newly-invented flag will silently fail on existing saves because the flag will be absent. Use `transponderVerified` (or another established flag) rather than introducing a fresh flag as the sole gate.
- The post-assault five-beat dialogue uses a deferred re-open: `notifyLeave()` on the FID delegate calls `showPostAssaultDialog()`, which spawns a transient `EveryFrameScript` that re-opens the same plugin instance one frame later. This is necessary because the FID dialog must fully close before a new plugin can take focus.
- `$global.XLII_michalSurvived` is a dead flag — never set anywhere — and does not appear in the Act 5 debrief. Michal's actual fate lives in Korrin's own dialogue instead (see "Michal's fate" under Act 3). Do not add a debrief branch referencing `michalSurvived`.
- External capture (`$XLII_ringPortTakenExternally`) cuts off the **entire downstream questline** — nanoforge quest and Longsight are inaccessible. The nanoforge dialog options in `XLII_AdmiralMainMenu` are gated on `!$global.XLII_ringPortTakenExternally`.
- `XLII_PersonEliasKorrin.updatePlacement()` handles three ownership states: Draconis (visible), pirate (sync from transponder flag), and third-party/player (hidden). The third branch prevents Elias from appearing at a non-Draconis Ring-Port after external capture.

---

## Player-Facing Requirements Audit

Every gate the player must satisfy, traced from rules.csv and the rule commands. Verified against
the current working tree - not the design intent.

### Requirement chain

| Stage | Hard requirement | Enforced by |
|---|---|---|
| *(quest created)* | Read all four Fafnir Gate log fragments | `XLII_gateLog4` -> `BeginMission BlindEyeQuestMission` |
| *(implied)* | Fafnir access - the Gate is inside the system | Fafnir access system |
| `EXPLORE_GATE` | **Draconis commission** + August personal rep >= **0.25** (Welcoming) | `admiralPickGreeting`, `XLII_admiral_main_gatelog_pre_opt` |
| `RECEIVE_NOTE` | Dock at any Draconis market + August personal rep >= **0.50** (Friendly) | `XLII_blind_eye_note_start` |
| `SPEAK_WITH_KORRIN` | Dock at Ring-Port with **transponder off** | `XLII_ring_port_transponder_gate` |
| `PREPARE_FOR_RAID` | **500 marines** in the player fleet, then comm Korrin and launch | `XLII_HasMarinesForAssault`, `XLII_BeginAssault` |
| `ASSAULT_RING_PORT` | Win the station battle, then resolve five decision beats | `XLII_RingPortAssault` |
| `DEBRIEF_KORRIN` | Optional. Comm Korrin at Ring-Port | `XLII_elias_victory` |
| `RETURN_TO_AUGUST` | **Draconis commission** + comm August at Kori | `XLII_admiral_debrief_opt` |
| `ASK_ANOTHER_MATTER` | **Draconis commission** + August personal rep >= **0.75** (Cooperative) | `XLII_nanoforge_discuss_eligible` |
| `MEET_THE_DIRECTOR` | Reach the Office intercept fleet, then travel to Ladon's bastion and speak with Director Monroe | `XLII_office_contact_ok_sel` -> `XLII_monroe_close_sel` (both rules.csv) |
| `RETURN_FROM_DIRECTOR` | Report back to Fleet Admiral August at Kori | `XLII_office_followup_offer` |
| `FIND_NANOFORGE` | Pristine Nanoforge in cargo | `XLII_NanoforgeExchange check` |
| `DELIVER_NANOFORGE` | Comm August | `XLII_nanoforge_deliver_success` |

`RepLevel` bands for reference: Welcoming 0.24-0.49, Friendly 0.49-0.74, Cooperative 0.74-1.0.

### The commission gate

`XLII_admiral_init_greeting` (`OpenCDE` on August) runs `FireBest admiralPickGreeting`. Only two
rules answer that trigger: `XLII_admiral_init_commissioned` (one condition,
`XLII_HasDraconisCommission`) and `XLII_admiral_init_not_commissioned` (no conditions). Without a
commission the zero-condition rule wins and `XLII_AdmiralMainMenu` is never reached.

**Rewritten across two sessions:** neither branch is voiced by August himself anymore - both go
through an unnamed duty officer screening his comms first. `XLII_admiral_init_not_commissioned`
has the aide reject the contact and cut the link outright; `XLII_admiral_init_commissioned` has the
aide confirm clearance and patch the player through, ending in a `Continue` into
`XLII_admiral_init_commissionedTrader` - the first row where August actually speaks for himself.
The aide is a gate for everyone, commissioned/high-rep included, not a consolation screen for
players without one. Matches August's established isolation, not new lore.

**Portrait mechanics (added this session):** `XLII_admiral_init_greeting`'s own script used to end
in a bare `ShowPersonVisual`, which always shows `dialog.getInteractionTarget().getActivePerson()` -
August himself - regardless of which `admiralPickGreeting` branch actually fired, so the aide's
lines displayed his face. Switched to `ShowDefaultVisual` (shows Kori's own market/planet image, not
a person, per the decompiled `ShowDefaultVisual.execute()`) so neither aide branch shows a portrait;
`XLII_admiral_init_commissionedTrader` now calls `ShowPersonVisual` itself, right where August's
own greeting text begins.

**Stuck-portrait bug found and fixed (this session):** `XLII_admiral_dismiss` (the shared
`$option == dismiss` handler for every "End the transmission" in this dialog) called bare
`EndConversation`, which only calls `setActivePerson(null)` + `notifyActivePersonChanged()` - it
does **not** reset the visual panel itself (confirmed against the decompiled
`EndConversation.execute()`: the explicit `new ShowDefaultVisual().execute(...)` call only runs when
`withContinue` is false, i.e. the `NO_CONTINUE` param is passed). With the implicit default
(`withContinue = true`), whatever portrait was last shown stayed on screen after returning to the
parent market/planet menu - reported as August's (or the aide's) portrait bleeding into the planet
menu after dismissing. Fixed by changing the script to `ShowDefaultVisual` followed by
`EndConversation NO_CONTINUE`, matching vanilla's own idiom for a comm dismissed with nothing
further to show (base game `rules.csv`'s `greetingNoComms` row does the same pairing). `NO_CONTINUE`
does not skip the `MarketPostOpen`/`PopulateOptions` fallback dispatch that follows (only
`DO_NOT_FIRE` does that, per the same source) - it's a strictly additive fix, safe for both the
aide-rejection dismiss and the normal end-of-conversation dismiss from the main admiral menu.

**A Draconis commission is therefore a hard requirement for four stages** - `EXPLORE_GATE`,
`RETURN_TO_AUGUST`, `ASK_ANOTHER_MATTER` and `DELIVER_NANOFORGE`. Nothing in the intel says so.

### How August's personal standing actually moves

`XLII_CheckAdmiralRep` reads `PersonAPI.getRelToPlayer().getRel()` for `XLII_fleet_admiral_emil` -
**personal** reputation, unrelated to Draconis faction standing.

The only live source is `XLII_BuyShip.adjustAdmiralReputation()`: buying from August's off-books
list grants `abs(repCost) * 4`.

| Purchase | Faction rep | August personal rep |
|---|---|---|
| Fighter wing | -0.01 | +0.04 |
| Frigate | -0.02 | +0.08 |
| Destroyer | -0.03 | +0.12 |
| Cruiser | -0.04 | +0.16 |
| Capital | -0.05 | +0.20 |

Cruisers and capitals only appear in the store at August rep >= 0.25 (`XLII_AdmiralStore.CRUISER_GATE_REP`),
so the first quarter has to be bought with light hulls.

Faction reputation, contract work and AI core donations do **not** move it. `AdjustRepPerson` appears
exactly once in rules.csv, in `XLII_gate_logs_deflect_leave`, which is unreachable (see below).

### Marine cost

`MINIMUM_MARINES = 500` is a floor to launch, not the cost. The five beats deduct per choice:

| Beat | Risky | Safe | Story point |
|---|---|---|---|
| 1 Breach | 75-90 | 10-20 | 5-10 |
| 2 | 55-70 | 20-30 | 5-10 |
| 3 | 45-60 | 30-45 | 5-10 |
| 4 | 20-30 | 40-60 | 10-15 |
| 5 Inner sanctum | 15-25 | 20-40 | 0-3 |
| **Total** | **210-275** | **120-195** | **25-48 (+5 SP)** |

Debrief tier is set from the fraction lost relative to the 500-marine baseline (`min(startingMarines, 500)`): `$XLII_raidPrecise` under 20%, `$XLII_raidCostly` over 50%. `XLII_DeliverRaidReward` guards against double payout with `$XLII_raidRewardPaid`.

*(Update: Dead rules `XLII_gate_logs_deflect_leave`/`_press` and `XLII_elias_active`/`XLII_EliasActiveOptions` have been removed. `BlindEyeQuestMission` now clearly signposts recruiting Korrin as required for Acts 3–5, and Stellar Mirror hostility/Rift collapse locks out Blind Eye.)*

### `updateInteractionDataImpl` never runs

`BaseHubMission.updateInteractionData` is only reached through the `updateData` rules action
(`Call $<missionRef> updateData`). No Blind Eye rule references `$XLII_blindEye_missionRef`, so
`updateInteractionDataImpl()` is dead for this mission - the `FIND_NANOFORGE -> DELIVER_NANOFORGE`
and external-capture transitions that used to live there never fired.

They now live in `updateStageFixups()`, called from `advanceImpl()`, which runs on the mission's own
tracker. `updateInteractionDataImpl()` still delegates to the same method in case a rule ever does
call `updateData`.

Stage connections are one-shot - `checkStageChangesAndTriggers` removes each `StageConnection` after
it fires unless `stageTransitionsRepeatable` is set - so a manual `setCurrentStage` in `advanceImpl`
cannot be undone by a consumed flag transition.

### Gaps

1. **Commission requirement is never stated.** Blocks four stages. The intel reads as a rep problem,
   so a player without a commission has no way to diagnose the block.
2. **Rep source is undiscoverable.** The intel says "Requires Friendly standing" without naming
   *whose* standing or how to raise it. A player grinding Draconis faction rep makes no progress.
3. ~~**`DEBRIEF_KORRIN` dead-ends the guidance.**~~ **Fixed.** `XLII_admiral_debrief_opt` needs only
   `$XLII_ringPortTaken`, but the intel would not advance to `RETURN_TO_AUGUST` until
   `$XLII_blindEyeVictoryAcked`, so a player who skipped Korrin sat on "Speak with Korrin (optional)"
   with the marker stuck on Ring-Port. `updateStageFixups()` now advances the stage once the player
   leaves Ring-Port's vicinity, and August is marked for `DEBRIEF_KORRIN` as well.
4. **The 500-marine floor is not in the intel.** "Gather sufficient marines" is the only hint; the
   number appears solely in Korrin's refusal line.
5. **The transponder gate fails silently.** `MarketPostDock` with the transponder on produces no
   text and no feedback. The player must undock, toggle, redock.
6. **Two of three rep thresholds are unnamed.** `RECEIVE_NOTE` names "Friendly";
   `EXPLORE_GATE` (Welcoming) and `ASK_ANOTHER_MATTER` (Cooperative) say only "not yet ready".
7. **External capture silently ends the line.** `$XLII_ringPortTakenExternally` cuts the nanoforge and
   Longsight content permanently; the intel jumps to `COMPLETED` with no explanation.
8. **Dead rules.** `XLII_gate_logs_deflect_leave` and `XLII_gate_logs_deflect_press` handle options
   (`gate_logs_deflect_leave`, `gate_logs_press`) that no rule offers, and `$global.XLII_gateLogDeflected`
   is never read as a condition. Left in place - flagged, not removed.
