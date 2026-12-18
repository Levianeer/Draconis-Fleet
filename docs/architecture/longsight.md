# Longsight Quest / Burn the Machine

Everything past Blind Eye's end (the Ring-Port debrief) — the Office referral, Monroe's vetting,
the nanoforge exchange, the sector tour, Longsight's own warning, and the Burn the Machine ending.

**Status: the original endgame restructure (this doc's main content below) is implemented and
compiles, but was only lightly playtested at the time and not considered finished.** Several rounds
of live testing in that session found and fixed real bugs (a missing `clearOptions()`, a vanilla
`FireAll`/`PopulateOptions` dead end, a fleet spawned as pirates instead of its own real faction) -
see "Status / needs further polish" at the bottom of this doc.

**A further redesign of "The interception," "The fleet fight," and "Boarding the flagship" (below)
has since been built and shipped** - see `docs/architecture/uplink-to-god-endgame-redesign.md` for the
full design note (fixing zero-cost outs on both Cave and Commit, real stakes-telegraphing before
commit, and giving the losing branch a real, permanent, on-screen consequence instead of an infinite
retry loop). **The sections below have been updated to match** (moved Cave pre-raid, removed the
deleted battlegroup-retry menu, added the Office Takeover failure branch) - where they still
describe pre-redesign mechanics, that's called out explicitly in context rather than left silent.

**Terminology note (author-confirmed): these are four distinct terminal endings, not three.** Easy
to conflate since two of them are intentionally similarly-named:
- **Status Quo+** — refusing the uplink outright at Longsight's own first contact, walking away
  with nothing at stake. Resolves directly in `XLII_LongsightContactDialog`'s rules.csv chain, no
  raid ever declared. As of a later author decision, this now also grants the Longsight Uplink
  (`$XLII_longsightUplinkGranted`, reusing `XLII_NanoforgeExchange give_uplink`) rather than the
  older, now-legacy `$XLII_longsightUplinkRefused` - see `XLII_longsight_walkaway_close_sel`'s own
  notes in rules.csv.
- **Status Quo** — standing down at `XLII_KoriStrike`'s pre-raid August confrontation
  (`showAugustInterceptCave()`), after already declaring intent to raid. Grants the Longsight Uplink
  (`XLII_NanoforgeExchange.giveUplink()`) and registers `XLII_LongsightWatchdog` (a personal,
  item-holding consequence only), but does **not** register `XLII_LongsightCrisisManager`.
- **Burn the Machine (win)** — commits to the raid, wins the fleet fight. Real choice over August's
  fate, `XLII_BurnTheMachineEpilogue`.
- **Office Takeover** — commits to the raid, *loses* the fleet fight (`XLII_KoriStrike.
  finalizeFailure()`). August is killed by Longsight directly, Korrin may leave for good, Monroe
  takes over the Alliance's channel - and this is the **only** ending that registers
  `XLII_LongsightCrisisManager`'s sector-wide crisis. A number of older comments across this
  codebase (predating the endgame redesign moving the crisis trigger off Cave) called the Status
  Quo ending "Office Takeover" instead - corrected across the codebase this session; if you ever
  hit one that still says that, it means Status Quo, not this ending.

**Tracked by four sequential post-Blind-Eye missions, not one.** So that only one story-important
intel entry is ever active at a time:

- **`OfficeReferralMission`**, titled **"Chain of Custody"** — referral through nanoforge delivery.
- **`WasteNotMission`**, titled **"Waste Not"** — Walt Hollis's vanished-colony investigation into
  the AIO wetware site (`AuxCog Cores`); strictly precedes Shapes of Old and requires Korrin aboard.
- **`ShapesOfOldMission`**, titled **"Shapes of Old"** — the four-site sector tour (Remnants,
  Omega, Threat, Shrouded Dweller — only counted after Waste Not completes) and Elias's archive lead.
- **`LongsightQuestMission`**, titled **"Uplink to God"** — Longsight's warning, the raid, the
  interception, and the four endings (Status Quo+, Status Quo, Burn the Machine [Win], or Office
  Takeover [Loss / `Stage.FAILED`]).

Each hands off to the next via the same one-row pattern `BlindEyeQuestMission` →
`LongsightQuestMission` originally used: the row that sets the prior tracker's completion flag
also fires `BeginMission` for the next one. See "Quest Flow" below for the exact handoff rows.

All three are separate from `BlindEyeQuestMission` — see `docs/architecture/blind-eye.md` for the
Ring-Port capture arc this continues from, and `docs/architecture/intel.md` for the
`setStageOnCustomCondition` pattern all four trackers use.

---

## Quest Flow

| Tracker | Stage | Entry trigger | Java involved | Gate flag |
|---|---|---|---|---|
| `OfficeReferralMission` | MEET_THE_DIRECTOR | August's referral (`XLII_nanoforge_discuss_eligible`) | `XLII_OfficeContactMonitor` (`blind_eye` package) + rules.csv `# Office Contact Intercept` - see that doc | `$XLII_officeReferralPending` |
| `OfficeReferralMission` | RETURN_FROM_DIRECTOR | Monroe's vetting closes | rules.csv `# Monroe Vetting` | `$XLII_officeVettingComplete` |
| `OfficeReferralMission` | FIND_NANOFORGE / DELIVER_NANOFORGE | August actually offers the job | `XLII_NanoforgeExchange` | `$XLII_nanoforgeQuestOffered` |
| `OfficeReferralMission` → `WasteNotMission` | *(gap)* | Nanoforge delivered to Kori (`$XLII_nanoforgeQuestComplete`); player visits any non-hidden bar with **Korrin aboard** | `XLII_waste_not_bar_add` -> `XLII_waste_not_hook_accept` (`XLII_LockWasteNotHookMarket`) | `$XLII_wasteNotStarted` |
| `WasteNotMission` | SEARCH_SYSTEM / INSTALLATION / REPORT_BACK | Colony manifest -> AIO wetware installation (Observe [0 cores] / Assault Win [2–4 cores] / Assault Lose [0 cores]) -> Walt report-back | `WasteNotMission`, `XLII_CampaignPlugin`, `XLII_LaunchWasteNotInstallationFight`, `XLII_ResolveWasteNot*` | `$XLII_wasteNotComplete` |
| `WasteNotMission` → `ShapesOfOldMission` | *(handoff)* | Waste Not complete + Korrin aftermath acked (`$XLII_wasteNotAftermathAcked`) + 4-day delay -> `korrin_tour_nudge` | `KorrinObserver.pollWatches()` -> `XLII_korrin_a_tour_nudge_in`/`_why` | `BeginMission ShapesOfOldMission` |
| `ShapesOfOldMission` | TOUR | Four vanilla endgame/eldritch sites (Remnants/Omega/Threat/Shrouded Dweller) visited with Elias aboard **after `$XLII_wasteNotComplete`** | `XLII_SectorTourListener` (`$XLII_tour_<site>`) | `$XLII_tourStopsComplete` (0–4; one-shot capstone when all 4 `*_heard`) |
| `ShapesOfOldMission` | ARCHIVE | Elias offers his lead on the archive (`XLII_korrin_opt_archive_hint`, gated on `$XLII_wasteNotComplete` + all four `$XLII_tour_<site>_heard` set on answer rows) | rules.csv (`XLII_korrin_archive_hint_go` + `Call updateStage`) | `$XLII_koriInfiltrationOffered` |
| `ShapesOfOldMission` → `LongsightQuestMission` | *(handoff)* | Player docks at Kori with the lead in hand. **No menu visit to August anymore** - fires automatically via `MarketPostDock`. | `XLII_kori_longsight_warning_dock` (rules.csv) → `XLII_BeginLongsightContact` | `$XLII_koriInvestigationRaised` |
| `LongsightQuestMission` | LONGSIGHT_CONTACT | Longsight's warning (rules.csv, `# [UPLINK TO GOD] Longsight Contact`, entry trigger `XLII_longsight_contact_open`) fires the instant the player docks | `XLII_BeginLongsightContact` (in-place `dialog.setPlugin` swap) | *(mission creation itself, on `$XLII_koriInvestigationRaised`)* |
| `LongsightQuestMission` | *(terminal, no stage)* | Player walks away at the warning (Status Quo+, directly or via the August detour) | rules.csv (`XLII_longsight_walkaway_close_sel`) | `$XLII_longsightUplinkGranted` → `COMPLETED` |
| `LongsightQuestMission` | *(terminal, no stage)* | Player stands down at August's pre-raid confrontation (Status Quo) | `XLII_KoriStrike.showAugustInterceptCave()` | `$XLII_longsightUplinkGranted` → `COMPLETED` |
| `LongsightQuestMission` | KORI_STRIKE | Player continues past the warning (marks **Kori**, not August; `XLII_kori_opt_strike_resume` provides mid-sequence recovery if interrupted post-raid) | `XLII_longsight_korrin_continue_close_sel` → `XLII_BeginKoriStrike` | `$XLII_burnTheMachineDeclared` |
| `LongsightQuestMission` | BASTION | Kori strike concludes (Commit-and-**win**): August marked gone on both Execute & Spare, Ancker marked gone, Rift collapsed, any open `StellarMirrorQuestMission` aborted, Ladon hostile (`XLII_MonroeFinale` on first click) | `XLII_BastionDestructionMonitor` + `# [UPLINK TO GOD] Monroe Confrontation` | `XLII_KoriStrike.MEM_COMPLETE` (`$XLII_burnTheMachineComplete`) |
| `LongsightQuestMission` | FAILED | Commit-and-**lose** the fleet fight - permanent, no retry - **Office Takeover** ending (August killed & marked gone, Ancker marked gone, Korrin `GONE`, Ladon `ACCESS_GRANTED_FLAG` unset & Monroe trade locked out, crisis registered) | `XLII_KoriStrike.finalizeFailure()` | `XLII_KoriStrike.MEM_FAILED` (`$XLII_burnTheMachineFailed`) → `FAILED` |
| `LongsightQuestMission` | COMPLETED | Bastion destroyed (`XLII_BurnTheMachineEpilogue`), or `$XLII_longsightUplinkGranted` | `XLII_BurnTheMachineEpilogue` (win path) | `$XLII_burnTheMachineFinale` / `$XLII_longsightUplinkGranted` |

The Office referral → Monroe → nanoforge chain (`OfficeReferralMission`) is unaffected by any of
this session's restructure. See `docs/architecture/blind-eye.md`'s "Office Referral — Director
Monroe" section for that mechanism's full detail.

### Delivery/uplink split (pacing fix, unaffected by this session)

1. **Delivery** (`XLII_nanoforge_deliver_success`) - forge goes to Kori
   (`XLII_NanoforgeExchange install`), reward paid, `$XLII_nanoforgeQuestComplete` set. No core, no
   contact yet.
2. **Recontact** - reached exclusively through Elias (`XLII_korrin_c_tour_nudge`, then the sector
   tour, then his archive lead) rather than a standing August menu option.

### Dev Testing: skipping the sector tour (added this session, author request)

The four-site tour (finding and beating the Remnants/Omega/Threat/Shrouded Dweller with Elias
aboard) was flagged as the second biggest testing time sink alongside Ring-Port's assault (see
`docs/architecture/blind-eye.md`'s "Dev Testing"). `>> (dev) complete sector tour` in Korrin's dev menu
(rules.csv `# [KORRIN] Dev Testing`, `XLII_korrin_dev_opt_tour_complete`/`_n_tour_complete`) sets
`$global.XLII_tourStopsComplete = 4` directly and queues all four `korrin_tour_<faction>` topics via
`XLII_Korrin queue`, in one click, instead of requiring the actual four fights. Deliberately does
**not** set `XLII_SectorTourListener`'s own per-site `$global.XLII_tour_<faction>` flags - those keys
are Java-literal (`flagForSite()` bakes the string `"global."` directly into the stored key, with no
rules.csv-style scope-prefix stripping involved), not reproducible from a rules.csv script line, and
rules.csv itself never reads them anyway (confirmed by grep - only the counter is ever checked). The
one real consequence: if a player actually goes and fights one of the four sites for real after using
this button, `XLII_SectorTourListener.reportBattleOccurred()` won't see its per-site flag set and will
increment the counter past 4 - harmless for testing, but don't mix the dev shortcut and the real tour
on the same save if the exact stop count matters to what's being tested.

---

## The warning (rules.csv, `# [UPLINK TO GOD] Longsight Contact`) — the first branch point

**Ported to rules.csv in full, later session.** Originally a hand-rolled `XLII_LongsightContactDialog`
(`InteractionDialogPlugin`); every beat below now lives as a rules.csv row nested under
`# [UPLINK TO GOD] Quest` → `# [UPLINK TO GOD] Longsight Contact`, entry trigger
`XLII_longsight_contact_open`. `XLII_LongsightContactDialog` survives only as a constants holder for
`CONTACT_DONE_FLAG` (`$XLII_longsightContactDone`), the same pattern `XLII_KoriInfiltration` already
uses after its own raid was merged elsewhere - `LongsightQuestMission` still reads the flag by name.
The only piece that couldn't move: Longsight has no `PersonAPI` registered anywhere in the mod's data
files, so a new script command, `XLII_ShowLongsightVisual`, builds its synthetic portrait the same way
the old `init()` did (`Global.getFactory().createPerson()` + `setPortraitSprite` +
`dialog.getVisualPanel().showPersonInfo()`). Korrin's own portrait reuses the existing
`XLII_Korrin visual` command, unchanged.

**Fires automatically the moment the player docks at Kori with Elias's lead already in hand** - a
`MarketPostDock` row (`XLII_kori_longsight_warning_dock`, rules.csv, gated on `XLII_IsAtKori` +
`$global.XLII_koriInfiltrationOffered` + `!$global.XLII_longsightContactDone`, `score:50`) fires
`XLII_BeginLongsightContact`, which now does
`dialog.setPlugin(new RuleBasedInteractionDialogPluginImpl("XLII_longsight_contact_open"))` - a bare
rules.csv hand-off, the same shape `XLII_KoriStrike` already uses for its own interception - in place
of the old dismiss-then-reopen-on-player-fleet pattern. No menu click, no conversation with August
precedes this - Longsight reveals itself unprompted, already aware of why the player is here, framed
as a warning rather than a first meeting.

**This replaced the entire old comms chain with August**
(`XLII_admiral_main_longsight_signal_investigated_opt` → `XLII_longsight_signal_open` →
`XLII_longsight_signal_fire`) - all three rows are gone. `$global.XLII_koriInvestigationRaised` (still
what closes out `ShapesOfOldMission`) and `BeginMission LongsightQuestMission` now happen in the
same `MarketPostDock` row's script instead of a menu option.

**Structure**: opening statement (acknowledges the forge, warning register, `XLII_longsight_contact_open`)
→ a plain Continue break (`XLII_longsight_contact_continue_sel`, added later session so the opening
doesn't dump straight into the Q&A menu in the same breath) → two optional questions ("What are you" /
"What do you want", Pattern 8 shape - `XLII_longsight_qa_*` rows, same as Monroe Vetting's
`$monroeAskedWhy`/`$monroeAskedPlace`), each answered *smaller than the question* by design → a closing
verdict, always shown (`XLII_longsight_proceed_sel`) → **the fork**:

- **"Whatever you are, you must be destroyed"** (`XLII_longsight_continue_sel`, listed first on screen -
  the verdict row's options column adds this option before the refusal one) → Longsight's own short
  closing reply (not a second warning; an acknowledgment that the outcome was already accounted for),
  ending in its own "Continue" (`XLII_longsight_continue_reply_continue_sel`) → *then* Korrin's own
  entrance beat, his own portrait, his first line, its own "Continue"
  (`XLII_longsight_korrin_continue_close_sel`): sets `CONTACT_DONE_FLAG` and
  `$XLII_burnTheMachineDeclared`, then `DismissDialog`. Does **not** hand off into `XLII_KoriStrike`
  directly - Korrin only urges seizing the opportunity while it's open; the raid stays a separate,
  deliberate choice the player has to make afterward on the standing "Launch the strike on Kori" market
  option (`XLII_kori_opt_strike_launch`), already gated on this same flag.
- **"Fine, I will not pursue further"** (`XLII_longsight_walkaway_sel`, listed second) - Longsight's own
  short closing reply, ending in its own "Continue" (`XLII_longsight_walkaway_reply_continue_sel`) -
  **added per author request** so the player sees Longsight actually respond and that beat conclude
  before anyone else enters the scene, rather than cutting straight to Korrin - → *then* Korrin's own
  entrance beat (`XLII_longsight_walkaway_reply_continue_sel`, his own portrait, his first line, its own
  "Continue") → *then* the rest of his reaction (`XLII_longsight_korrin_walkaway_continue_sel`) →
  `XLII_longsight_walkaway_close_sel`: sets `CONTACT_DONE_FLAG` and, as of a later author decision,
  `$XLII_longsightUplinkGranted` (reusing `XLII_NanoforgeExchange give_uplink` - walking away now
  grants the uplink too, not just standing down pre-raid; see that row's own notes in rules.csv for
  the full rationale and the short Longsight line added so the item doesn't land as an unexplained
  cargo toast), `DismissDialog`. Longsight, never actually threatened, never escalates. Three
  sequential beats total, following this scene's own scene-change convention: each character
  entrance or exit gets its own Continue-terminated beat.
- **"Patch Fleet Admiral August into this channel"** (`XLII_longsight_to_august_sel`, listed third,
  **new this session, author request**) - a detour through Fleet Admiral August instead of answering
  Longsight directly. Longsight reacts to being routed around without explaining itself
  (`XLII_longsight_to_august_sel` - the "never explains itself" rule still holds here) → August joins
  as a second party, `ShowSecondPerson XLII_fleet_admiral_emil`, same device `XLII_interception_open`
  uses later for the same pairing (`XLII_longsight_to_august_arrive_sel`) → the player relays Elias's
  four sector-tour findings and asks what Longsight actually is relative to the Remnants/Omega/Threat/
  Shrouded Dweller (`XLII_longsight_to_august_findings_sel`) → August answers - his answer, not
  Longsight's, so the "never explains itself" rule stays intact for Longsight specifically - confirming
  Longsight's design was built from studying exactly those four, without confirming it IS any of them,
  and arguing *for* keeping it (`XLII_longsight_to_august_answer_sel`) → **a real second fork, two
  options**, both reconnecting into this scene's two existing end chains rather than duplicating
  either:
  - **"The math doesn't change what has to happen"** (`XLII_longsight_to_august_commit_sel`) - the
    player rejects August's case to his face anyway. `HideSecondPerson` (narrated in this row's own
    text as August being cut off - per Pattern 7, since August is only on screen because this detour
    brought him in) then reassigns `$option = longsightContinue` and `FireBest DialogOptionSelected`,
    landing on the existing `XLII_longsight_continue_sel` destroy chain unchanged - Korrin's shock
    reaction, `$global.XLII_burnTheMachineDeclared`, and everything after (the raid, the interception,
    Burn the Machine) all play out exactly as if the player had picked "Whatever you are, you must be
    destroyed" directly. No contradiction with August's own surprise at the interception later
    (`XLII_interception_open`'s "I suppose I was wrong about you") - he argued against this to the
    player's face here and was overruled, then still only finds out the raid itself happened later,
    same as the plain destroy path.
  - **"His math is good enough - stand down"** (`XLII_longsight_to_august_standdown_sel`, added
    alongside the commit row per author request so this detour has a genuine second outcome instead
    of only funneling into the destroy chain) - the player accepts August's case. Same
    `HideSecondPerson` + reassign + `FireBest` shape, but reassigns to `longsightWalkAway` instead,
    landing on the existing `XLII_longsight_walkaway_sel` chain unchanged (Longsight's closing reply,
    Korrin's entrance-and-reaction beats, `$global.XLII_longsightUplinkGranted` - Status Quo+). The
    `HideSecondPerson` here is narrated as the channel simply closing, not August being cut off -
    contrast with the commit row's framing, since this time the player isn't overriding him.

  Net effect: this detour is a genuine third route into the verdict, but not a third *ending* - it
  always resolves into one of the same two outcomes Continue/Walk Away reach directly. What it adds is
  that the player hears August's own case first and explicitly accepts or rejects it, rather than that
  judgment happening off-screen or not at all.

**Do not name Korrin directly in Longsight's own two closing options.** They used to read "Tell
Korrin it's fine" / "Agree with Korrin" - both implied a conversation with him that was never
actually on screen (he isn't present in Longsight's dialogue at all). Fixed by rewording the options
to address Longsight/the situation directly, and giving Korrin his own reaction afterward instead - a
dedicated entrance-and-reaction beat on **both** branches now (see "the fork" above), not just the
walk-away one.

**No longer branches on the archive infiltration's outcome tier.** The opening row used to vary its
line if the (then-standalone) infiltration came back `revealed`. Since the actual dig doesn't
happen until the raid, well after this scene fires, that outcome isn't known yet - the branch was
removed rather than left reading a flag that's always unset here. See "The raid" below for where
that outcome tier still matters.

The verdict row (`XLII_longsight_proceed_sel`) carries an additional beat - an offer to turn back -
inserted between the causal-anomaly hint and the closing line, before the fork into walk-away/continue.
See that row's own `text` cell in rules.csv for the exact wording.

**One typo fixed during the rules.csv port (author request):** Longsight's "what do you want" answer
used to read "statisfaction" - corrected to "satisfaction."

---

## The raid — unchanged mechanically, reframed narratively

Merged marine deployment using the base game's own `MarketCMD.raidNonMarket()` +
`AddRaidObjective` system - the mechanism itself predates this session's restructure and is
documented in full below ("The raid mechanism"). What changed this session is purely the framing
and the surrounding flow:

- **First Fleet's screening action is cut entirely, not reworded.** A real continuity catch: by
  the time the player reaches this point, Ring-Port (First Fleet's own base) has already been taken
  earlier in the campaign - they no longer have the capacity to mobilize a diversion. The briefing
  no longer claims one exists; the raid's justification is audacity and surprise alone (nobody
  expects a Draconis officer to move marines against the Navy's own home system, so nobody's braced
  for it).
- **`MINIMUM_MARINES = 300` stays dropped** (see "The raid mechanism" below for why the vanilla
  engine's own effectiveness check already covers this). **Reinstated as a UI-only courtesy gate,
  later session** - see the new `XLII_kori_opt_strike_launch_marine_gate` row below; the vanilla
  check still exists and still applies regardless, this only warns the player before they make the
  trip.
- **`XLII_burn_raid_setup`/`XLII_burn_raid_success` text no longer references August's own position
  as the raid's target** (he was never physically at Kori during this raid - see "The
  interception"/"Boarding the flagship" below for where he's actually confronted) **or First
  Fleet's screening action** (cut, see above). Reframed around CENTCOM HQ itself - the Alliance's
  own hardened seat of command (`industries.csv`'s `XLII_highcommand` entry) - as the single most
  defended position in Fafnir the player can attempt.
- **The standing re-entry option's gate flag changed.** `XLII_kori_opt_strike_launch` used to be
  gated on `!$global.XLII_burnTheMachineComplete`, which only flips at the very end of the whole
  sequence (after August's fate) - meaning the option stayed visible through the aftermath, the
  interception, the fleet fight, and the boarding beats, and clicking it again would start a
  redundant second raid. Now gated on a new flag, `$global.XLII_burnTheMachineRaidComplete`
  (`XLII_KoriStrike.MEM_RAID_COMPLETE`), set by `XLII_ResolveBurnRaid` the moment the raid itself
  resolves - well before `MEM_COMPLETE`.
- **The raid's own "Go back" option was found broken by live testing and fixed.** See "The raid
  mechanism"'s own gotcha below - `$raidGoBackTrigger` no longer uses the vanilla default.
- **`XLII_kori_opt_strike_launch_marine_gate` added (author request, later session): the standing
  "Launch the strike on Kori" option now greys itself out below the real marine requirement.**
  Prompted by investigating whether a player with plenty of marines could still fail this raid - they
  can't (see "The raid mechanism" below for why the objective itself always succeeds once assigned),
  but a player with *too few* marines hits a real wall first. Added a second row on the same
  `PopulateOptions` trigger (same context conditions as `XLII_kori_opt_strike_launch` plus
  `$player.marines < <threshold>`) that calls `SetEnabled burn_launch false` / `SetTooltip
  burn_launch "Requires at least <threshold> marines."` - confirmed safe to split the option-add and
  the disable across two separate rows on the same trigger by reading `FireAll.java` directly (it
  adds every matching rule's options in one pass, then runs every matching rule's script in a second
  pass, so firing order between the two rows doesn't matter). `$player.marines` is a real,
  engine-refreshed live token (`CoreCampaignPluginImpl.updatePlayerFacts()`), the same one vanilla's
  own rules.csv already uses (`$player.marines > 11` in the Jangala protest rows) - no custom rulecmd
  needed.
  **Threshold corrected from 400 to 6000 (author feedback, later session, from live testing) -
  the original 400 was derived from the wrong gate.** 400 assumed the binding constraint was
  `MarketCMD.raidNonMarket()`'s 5%-effectiveness floor (`VALUABLES_THRESHOLD`) that merely enables
  "Designate raid objectives" - that floor barely moves with `$raidDifficulty` (only needs
  `attackerStr` past `$raidDifficulty * 0.0526`) and was never the real constraint. Live testing
  found the raid actually needed "closer to 14000" marines at the old `$raidDifficulty=7000` - see
  "The raid mechanism" below for the real formula (`marines_required = (7/3) * $raidDifficulty`, via
  `RaidDangerLevel.EXTREME.marineTokens` and `getMarinesFor()`, not the 5%-floor math). 6000 matches
  the retuned `$raidDifficulty=2571` target exactly; recompute this threshold the same way
  (`(7/3) * $raidDifficulty`) if that value changes again.

### The raid mechanism (`MarketCMD`/`AddRaidObjective`, predates this session)

`XLII_KoriStrike.launchRaid()` hands off via
`dialog.setPlugin(new RuleBasedInteractionDialogPluginImpl("XLII_burn_raid_setup"))` to rules.csv,
which:
1. `XLII_burn_raid_setup` sets `$raidDifficulty`/`$raidGoBackTrigger`/`$raidContinueTrigger` (entity/
   LOCAL memory on Kori) and registers the single combined objective via
   `AddRaidObjective genericIcon "Burn the Machine" EXTREME 4000 XLII_burn_raid_success true` - no
   `GroundRaidObjectivePlugin` subclass needed. Shows the vanilla `mktRaidNonMarket:Continue` option.
2. `XLII_burn_raid_success` (the objective's own trigger) fires mid-flow once achieved - short,
   outcome-agnostic flavor text only.
3. `XLII_burn_raid_continue` (`$raidContinueTrigger`) fires once `MarketCMD`'s result flow is done,
   calling `XLII_ResolveBurnRaid`, which derives the outcome tier from `$raidMarinesLost` and reopens
   `XLII_KoriStrike` at `AFTERMATH`.

**`XLII_ResolveBurnRaid`'s outcome derivation** (`campaign/rulecmd/`): converts marine losses to a
loss ratio against the starting count, multiplies it by `ELIAS_PREPPED_RATIO_MULT` (0.7) if
`$XLII_koriInfiltrationOffered` was set (his prep still matters, just as a modifier now), then
buckets:

| Outcome | Loss ratio | Cost |
|---|---|---|
| `clean` (`OUTCOME_CLEAN`) | <= 10% | None |
| `caught` (`OUTCOME_CAUGHT`) | 10-35% | Draconis rep -0.10, August's personal rep -0.05 |
| `revealed` (`OUTCOME_REVEALED`) | > 35% | None immediate |

Thresholds and rep deltas are tunable starting points, not final.

**`$raidDifficulty` tuning history, corrected (later session) - the 3000 -> 7000 reasoning below was
checking the wrong gate entirely; kept here (struck through in spirit, not in fact) so nobody
re-derives the same mistake.** The original reasoning: 3000 matched vanilla's toughest realistic
colony defense, but that's parity with the hardest defense the *base game* can present, not a
guarantee against a marine complement built specifically to beat *this* raid - a heavily-optimized
late-game fleet could plausibly push `raidMult` (`attackerStr/(attackerStr+defenderStr)`) up past
`MIN_RE_TO_REDUCE_MARINE_LOSSES` (0.5), so 7000 was chosen to keep even that fleet's `raidMult` down
near `RE_PER_MARINE_TOKEN` (0.1) instead, holding losses near the engine's hard ceiling
(`MAX_MARINE_LOSSES` = 0.8). **That reasoning is about the marine-*loss* formula, and it's still
true as far as it goes - but it was never the number actually gating whether a player could bring
enough marines to attempt the raid at all.** That gate is `CustomRaidObjective.marinesRequired`
(`AddRaidObjective.java`), set from the danger tier passed to `AddRaidObjective` - `EXTREME` in
`XLII_burn_raid_setup` - via `RaidDangerLevel.EXTREME.marineTokens = 7` (out of `MAX_MARINE_TOKENS =
10`, `MarketCMD.java`'s enum literal). The raid picker's native UI (uncompiled, not in the
decompiled source - which is exactly why this was missed through three rounds of tuning) converts
that token count into an actual required marine count via the same `getMarinesFor()` formula used
elsewhere in `MarketCMD.java`: `marines = tokens * RE_PER_MARINE_TOKEN * defenderStr / (1 - tokens *
RE_PER_MARINE_TOKEN)`. With `tokens=7`, that denominator is `0.3`, so **`marines_required = (7/3) *
$raidDifficulty`** - not the roughly-linear relationship the 5%-effectiveness-floor math (used
elsewhere, e.g. the marine-gate note above) assumed. At `$raidDifficulty=7000` that's ~16,300
marines just to fully commit the objective - confirmed against live play, where the raid actually
needed "closer to 14000" to even attempt it, an order of magnitude past anything a real fleet can
bring, and far closer to this formula's prediction than the old 5%-floor math's ~368.
**Retuned (author request, this session) to target ~6000 marines required at the high end:
`$raidDifficulty = 6000 * 3/7 ~= 2571`**, giving `marines_required = round(0.7*2571/0.3) ~= 5999`. If
`$raidDifficulty` changes again, use `marines_required = (7/3) * $raidDifficulty` (equivalently
`$raidDifficulty = marines_required * 3/7`) - not the old, wrong `VALUABLES_THRESHOLD`-based math.
`EXTREME` as the objective's danger label/lossesMult (`0.32`) was never in question and is unaffected
either way - it's the *same enum entry's* `marineTokens=7` field that actually drives the marine
requirement, a coupling that isn't obvious from reading `AddRaidObjective`'s own params list (`EXTREME`
only looks like a display/severity label there).

**Bug fix (author request, same session as the retune): added `unset $market.core_defenderIncrease`
to `XLII_burn_raid_setup`'s script.** `MarketCMD.raidConfirm()` unconditionally calls
`applyDefenderIncreaseFromRaid(market)` whenever `market != null` - not gated on `temp.nonMarket` -
and Kori is a real, sized market (`kori_market`, size 6, `XLII_System.java`), so every actual
"Launch raid" attempt against it (win, loss, or backing out afterward) permanently ratchets up a
"recently raided, defenses reinforced" escalation on Kori's own market memory
(`$core_defenderIncrease`, capped after ~10 raids at +`getBaseGroundDefenses(6)*30/3` = +3000 to
`defenderStr`). That's vanilla's anti-farming mechanic for a repeatable market raid; it makes no
sense for a one-shot story set-piece, and would have silently pushed the retuned target back up over
repeated test attempts (or a real player's retries) without ever showing up in this row's own
`$raidDifficulty` value. Resetting it on every visit to the setup screen means every attempt starts
from a clean, exactly-known `defenderStr` regardless of how many times this raid has been tried
before.

**`showRaidAftermath()`** persists `MEM_MARINES_LOST`/`XLII_KoriInfiltration.MEM_OUTCOME` to global
memory here (moved this session from `finalizeStrike()`, which now runs much later) - a fresh
`XLII_KoriStrike` instance created after the interception's round-trip through rules.csv needs to
read these back rather than have them passed in, since Java object state doesn't survive that hop.
It also sets `MEM_RAID_COMPLETE` (see above). Immediately hands off to `showChamberEntry()` (below)
instead of narrating the outcome directly, then hands off to the interception (see below) instead of
calling `beginAugustScene()` directly - that only happens later, via the Commit path.

**The chamber scene (`showChamberEntry()`/`showChamberOrb()`/`showChamberCouncil()`/
`showChamberAftermath()`) - new this session.** Inserted between the raid resolving and its
practical outcome being reported: the player and Korrin descend into the secured undercroft
personally and get a first real look at what the archive/uplink actually was - a shape-shifting
metallic sphere the size of a frigate's hull, suspended in a scaffold of thousands of
individually-housed AI cores wired inward into it. Four beats: entry (pure environment, no
portrait) → the sphere itself (Korrin's portrait, his first reaction) → the scaffold of cores (his
own reaction to it) → an unexplained beat where the sphere's shifting briefly, precisely stops, then
the raid's existing practical text (marine losses, severed uplink).

**Deliberately never states outright that the sphere is Longsight's own body** (no longer its only
one - it isn't confined to it anymore) **and Longsight never speaks anywhere in this scene** -
everything here arrives through environment and Korrin's own reaction, including a
plural/singular ambiguity about what the sphere actually is that is deliberately left unresolved.

**Gotcha found by live testing, fixed:** `$raidGoBackTrigger` used to be left at the vanilla
default (`"PopulateOptions"`, fired by `MarketCMD.goBackToDefenses()` via `FireAll.fire(...)` when
unset). Reading `FireAll.java` directly: it only clears and repopulates the option panel if it
finds matching `PopulateOptions` rows that actually contribute options - if none match in this
deep, multi-plugin-swap context (confirmed: none did), it does nothing at all, leaving the raid
picker's own "Designate raid objectives"/"Go back" buttons stuck on screen. Fixed by pointing
`$raidGoBackTrigger` at a new custom trigger, `XLII_burn_raid_goback`, that just calls
`DismissDialog` - the standing `XLII_kori_opt_strike_launch` re-entry option still lets the player
come back in on a later dock, so nothing is lost by not returning to the market menu in the same
breath. **If you ever see `$raidGoBackTrigger`/`$raidContinueTrigger` left at a vanilla default
instead of a custom trigger you control, verify it actually works live** - the failure mode is
silent (nothing visibly breaks except the button doing nothing).

**Bug fix (author request, this session): the raid's own Story-Point "keep it secret" option
bypassed a real reputation penalty against Draconis.** `MarketCMD`'s raid-confirm screen
(`addConfirmOptions()`, read from the decompiled source) offers "Make special efforts to keep your
preparations secret, then proceed" for 1 Story Point. Tracing into `raidConfirm(secret)`: when
`secret=true`, it skips `impact.delta = market.getSize() * -0.01f` applied against the raided
faction (Draconis, since Kori is a Draconis market and Draconis isn't neutral to the player) - a
real, separate reputation hit from `XLII_ResolveBurnRaid`'s own caught-tier penalty, that would
otherwise apply to *every* raid regardless of outcome tier. Unlike the fleet fight's `FIDConfig`
(see "The fleet fight" below), `MarketCMD`'s confirm screen has no per-call config flag or rules.csv
hook to suppress just this option - `addConfirmOptions()` fires from inside a native
`GroundRaidTargetPickerDelegate` callback with no `FireAll`/`FireBest` in between the objective
picker and the confirm screen, confirmed by reading the source directly. The option is gated by
`if (tOn) options.setEnabled(RAID_CONFIRM_STORY, false)` - so **`XLII_KoriStrike.launchRaid()` now
forces the player's transponder on for the raid's duration**, using that same intended gate rather
than a hack. Prior transponder state persists to `$XLII_burnRaidTransponderWasOn` and is restored by
a new shared helper, `XLII_KoriStrike.restoreTransponderIfNeeded()`, called from both
`XLII_ResolveBurnRaid` (raid completed) and a new rulecmd, `XLII_RestoreBurnRaidTransponder` (added
to `XLII_burn_raid_goback`'s script, alongside `DismissDialog`) - backing out of the picker before
committing never reaches `XLII_ResolveBurnRaid`, so without this the transponder would stay stuck on
until the player noticed. `launchRaid()` also guards against re-snapshotting on a retry after a
go-back (`if (!sectorMem.contains(MEM_TRANSPONDER_WAS_ON))`) - without that guard, backing out and
relaunching before the flag was cleared would capture the forced-on value as if it were the player's
real original state.

---

## The interception — August, the Forty-Second, and Ancker

**Superseded by the endgame redesign (see docs/architecture/uplink-to-god-endgame-redesign.md) -
this section originally described a Commit/Cave fork living here; that fork no longer exists.**
Cave moved pre-raid entirely (`XLII_KoriStrike`'s `State.AUGUST_INTERCEPT` -
`showAugustInterceptOffer()`/`showAugustInterceptCave()`, reached from the standing "Launch the
strike on Kori" market option, before any marines move) and is unreachable once the raid has
launched. By the time this interception fires, the player has already committed - there is nothing
left to decide here, only to react to.

Fires from `XLII_KoriStrike.launchInterception()` (called from `showRaidAftermath()`'s "Continue"),
which hands off via `dialog.setPlugin(new RuleBasedInteractionDialogPluginImpl("XLII_interception_open"))`
to a rules.csv chain (`XLII_interception_open` → `_press` → `_declare`).

**Reuses the old confrontation chain's actual reasoning almost verbatim** (`XLII_burn_state_concern`/
`_press`/`_declare`'s text - his arithmetic about Longsight and Fafnir's survival doesn't need to
change), but reframed from "are you certain you want to do this" to "you already did it, and I
already know" - he's reacting to a fait accompli, not being asked permission. The closing line was
later repointed again (endgame redesign) to warn about the fleet fight ahead rather than the raid
already behind the player - see that doc's "New technical pieces" for the exact wording.

**Bug fix (author request, earlier session): `XLII_interception_open` never actually showed August's
portrait.** The interaction target throughout the whole `XLII_KoriStrike` flow is Kori's own entity,
not August, and no `ShowPersonVisual`/`ShowSecondPerson` command had ever been added for this row -
his dialogue ran with nothing but whatever visual happened to already be on screen. Fixed with
`ShowSecondPerson XLII_fleet_admiral_emil`, not a bare/two-arg `ShowPersonVisual`, because Korrin is
already the active portrait at this point (his own, set in `XLII_KoriStrike`'s chamber scene -
`showChamberOrb()`/`showChamberCouncil()` - and still showing when `dialog.setPlugin()` swaps into
this rules.csv chain): August is joining as a second party, not replacing Korrin. The row's opening
line was also rewritten to name and place both of them, per this mod's character-handoff
convention - the portrait command alone doesn't establish who's on screen for a reader who's
reading text, not watching the swap happen.

**Ends in `XLII_interception_declare`'s single pacing Continue, not a fork anymore
(endgame redesign).** "Finish it, Commander, or don't" became "Finish it, Commander. There is
nothing left here to decide." → `XLII_interception_commit`: no longer sets
`$global.XLII_burnTheMachineCommitted` at all (that flag's only reader, the standing battlegroup
retry menu, is deleted - see "The fleet fight" below) - just
`FireBest XLII_BurnEliasFork` - **the existing Elias fork rows are reused completely unchanged**
(`XLII_burn_elias_stays`/`_leaves`), only their *options column* changed
(`return_to_main_menu` → `interception_begin_fight`, since there's no admiral menu to return to
anymore) → `XLII_interception_begin_fight` fires `XLII_BeginBattlegroupFight`.
`XLII_interception_cave`/`_cave_close` (the old Stand down branch) are **deleted** - nothing points
to them anymore; standing down now only happens pre-raid, at `showAugustInterceptCave()`.

**`XLII_LongsightWatchdog`'s re-registration gate (bug fix, earlier session, still correct under the
new Cave location).** The watchdog (registered by `XLII_NanoforgeExchange.giveUplink()` the moment
the uplink is actually granted, monitoring Draconis rep and firing a warning/confrontation if the
player goes hostile while carrying the Longsight core) is only supposed to apply to the Status Quo
ending. First-time registration was already correct, but `XLII_ModPlugin.onGameLoad()`'s
re-registration check on subsequent loads used to gate on `$XLII_nanoforgeQuestComplete` - set the
moment the nanoforge is merely *delivered*, the very first step of the whole questline, true for
virtually every player regardless of which ending they take. That let the watchdog re-arm and fire
its rep-drop warning even for a player who went Burn the Machine (destroy) and never held the core.
Fixed by renaming the constant to `UPLINK_GRANTED_FLAG` and pointing it at
`$XLII_longsightUplinkGranted` instead - the same flag `showAugustInterceptCave()` (and now, also,
the Walk Away ending - see "Memory Flags" below) sets, and `LongsightQuestMission` already reads for
its own `COMPLETED` transition.

**Elias's fork stays on "commit to the fight," unaffected by Cave's later move.** It resolves here,
on the Commit path only - his actual lines ("I'm coming... ask me again after") are about riding
along for a fight, which doesn't make sense to ask about on the Status Quo path where no fight
happens at all.

---

## The fleet fight — the Forty-Second Defense Battlegroup

**New this session.** `XLII_KoriStrike.launchBattlegroupFight()`, reached via
`XLII_BeginBattlegroupFight` (new, mirrors `XLII_BeginKoriStrike`'s dismiss-then-reopen pattern) or
the standing retry option (see below). Real space combat, hand-authored the same way
`XLII_RingPortAssault`'s own defender-fleet FID is - **no station involved** (author decision), just
the Battlegroup.

**Uses the mod's real Forty-Second faction, not a faction-swap hack.** First implementation spawned
Draconis-hulled ships and reassigned them to vanilla `PIRATES` purely for FID hostility resolution -
copied from `XLII_RingPortAssault`'s defender-fleet trick, which does the same thing for an
unrelated fleet that has no real faction of its own. **The Forty-Second does have a real faction**
(`Factions.FORTYSECOND` = `"XLII_fortysecond"`, `data/world/factions/XLII_fortysecond.faction`)
with its own dedicated hull pool (`FortySecond_*` variants under `data/variants/fortysecond/`) and
is already used directly as a `FleetParamsV3` faction id elsewhere in this mod
(`XLII_HighCommand.spawnFleet()`, `DraconisFleetHostileActivityFactor`) with zero faction-swap. Fixed
to spawn from `Factions.FORTYSECOND` for real, and since it defaults to neutral with both the player
and Draconis (separate command structures - `DraconisWorldGen.setRelationship(FORTYSECOND, NEUTRAL)`),
made hostile for this one scripted encounter via the same explicit override this codebase already
uses for exactly this problem:
`MEMORY_KEY_MAKE_HOSTILE`/`MEMORY_KEY_MAKE_AGGRESSIVE`/`MEMORY_KEY_IGNORE_PLAYER_COMMS` set on the
fleet's own memory (matches `XLII_OfficeSystem.applyHostility()` and
`XLII_LongsightBastionIntel.applyCrisisHostility()`), not a faction reassignment. **If you're ever
tempted to reassign a fleet to `PIRATES` purely for FID hostility, check whether the fleet actually
represents a real in-mod faction first** - if it does, use the hostility-flag override instead; the
pirates trick is for fleets (like Ring-Port's own "First Fleet" placeholder) that have no real
faction to draw from at all.

Quality/combat points (0.9/320) are starting values, tuned up from Ring-Port's own defender fleet
(0.5/200) - not final, not playtested for balance.

**Loss handling - superseded by the endgame redesign (see
docs/architecture/uplink-to-god-endgame-redesign.md), permanent and terminal, no retry.** An earlier
session's fix gave losing/fleeing the fight a standing retry menu
(`XLII_kori_opt_battlegroup_retry`, `committed && !complete`) offering a re-fight or a fallback to
Cave. **That menu, and the `$global.XLII_burnTheMachineCommitted` flag that only it read, are both
deleted** - once the player commits (`XLII_interception_commit`, which no longer sets that flag at
all), there is no menu to come back to. `notifyLeave()`'s losing branch
(`XLII_KoriStrike.launchBattlegroupFight()`) now routes into `State.FAILURE` instead of despawning
the fleet and returning control: Longsight kills August directly (`showFailureDeath()`), Korrin
leaves permanently if he rode along (`showFailureKorrinReaction()`), Monroe takes over August's
channel (`showFailureMonroeTakeover()`), then `finalizeFailure()` closes it out - this is the
**Office Takeover** ending, and the only path that registers `XLII_LongsightCrisisManager`'s
sector-wide crisis. "August's fate" below (the execute/spare Q&A) is win-path only - on this branch
his fate is already decided, by Longsight, not the player.

**Bug fix (author request, this session): the player could skip the fight entirely, with zero
combat, before it ever started.** `FleetInteractionDialogPluginImpl`'s pre-battle option screen
offers both a plain "Disengage"/"Attempt to disengage" and a Story-Point-cost "Disengage by
executing a series of special maneuvers" (guaranteed, no-pursuit escape) - confirmed by reading the
decompiled source directly, both gated behind the same check: `noLeave = !context.
isEngagedInHostilities() && config.noLeaveOptionOnFirstEngagement`. Since `launchBattlegroupFight()`
never set that flag, either option let the player back out of the scripted Battlegroup fight with no
combat at all. Fixed with `config.noLeaveOptionOnFirstEngagement = true` - real vanilla precedent for
this exact "must fight once" shape: `DwellerCMD.java` (the Shrouded Dweller encounter) sets the same
flag for the same reason. **Does not prevent a genuine mid-battle retreat or loss once combat has
actually started** - that continues to route through the loss/flee handling above (`notifyLeave()`
with `won=false`, standing retry menu), which was already correct. The vanilla source also has a
commented-out full `noLeaveOption` field that blocks leaving even mid-engagement - deliberately not
used here; its own doc comment warns it breaks retreat entirely and "gets broken completely by e.g.
Phase Anchor."

---

## Boarding the flagship — hand-authored, no marine-raid mechanic

On winning the fleet fight, `XLII_KoriStrike` reopens itself (same instance, same
dismiss-then-`addTransientScript`-reopen pattern Ring-Port uses) at `BOARDING`. 2-3 sequential
narrated beats (`showBoardingBeat()`), **no RISKY/SAFE/SP choice framework** - the outcome is fixed
regardless of input (the player always reaches August, Ancker always escapes), so this is pure
pacing, the same job the old, removed Breach/Garrison/Installation beats used to do.

**Content, per author direction across several rounds of feedback:**
- The Battlegroup's own men consistently give ground or fail to press their advantage.
- August's personal guard fights hard, only overcome at the very end.
- **Ancker's sabotage is openly narrated during the fight, not a retroactive-only reveal** (jammed
  comms, blast doors sealing badly, misdirected reports, corrupted nav data) - the player should be
  able to tell in the moment something is actively working against their pursuit, without knowing
  who yet. This was corrected after author feedback that it originally read as a subtle,
  purely-in-hindsight pattern - it needed to be felt, not just inferable.
- Ancker themselves is never physically present for any of this - present alongside August only at
  the *start* of the interception, transferring off the flagship (off-page) once the fleet fight
  turns against the Battlegroup, while August makes the opposite choice and stays. Never directly
  involved in combat, by design - sabotage/intel-warfare only, consistent with their established
  character as a remote correspondent (this is an escalation of role, not of physical presence).

Ends by calling the existing, unmodified `beginAugustScene()` - see below.

---

## August's fate — unchanged in shape

Q&A shape modeled on `XLII_MonroeVettingDialog`, then a fate choice (execute / spare) embedded
directly in Java, same shape as `XLII_RingPortAssault`'s "Last Stand" beat
(`showBeat5()`/`showBeatDetail()` case 5 - **not** a "Michal spare-or-kill beat," a citation error
in an earlier planning doc, corrected). None of this scene depended on the removed combat/beat
mechanic or the new fleet-fight/boarding sequence, so it carried over completely unmodified. He's
waiting at the helm with a handful of men - no ambush, he arranged this exactly the way he wanted
it, consistent with how he's already written ("he has clearly already run this outcome and several
others").

**Ancker's parting taunt (`showAnckerTaunt()`/`showAnckerTauntFarewell()`) - new this session.**
Fires from the "Continue" that used to lead straight from `showEscapeReveal()` into
`finalizeStrike()`, on **both** August fates (Execute/Spare). Originally gated to Execute only;
changed to fire on both since Ancker was already introduced via
`showEscapeReveal()` regardless of fate, so skipping this beat on Spare left that setup a dead end.
No text changes were needed for the gate removal - the existing lines don't specify execution or
exile, and hold on Spare too, since `resolveFate()`'s own Spare branch ends August's command
authority regardless of whether he lives. He already escaped the flagship during the boarding fight
(see "The escape" below); this is him calling in from a safe remove once word of August's fate
reaches him. Two beats (entrance, then farewell) per the Continue convention.

**"Hand him to the Hegemony" removed (author request, later session) - functionally identical to
Spare.** The third fate (`OPT_HEGEMONY`, `showFateDetail()`'s Hegemony branch, `resolveFate()`'s
`"hegemony"` flag) delivered the same outcome as Spare - August lives, loses all authority - with a
different frame (due process instead of "live with what he built"), so it was cut rather than kept
as a redundant third option. `XLII_BurnTheMachineEpilogue`'s matching `"hegemony".equals(fate)`
epilogue paragraph (the Hegemony inspection-fleet callback) was removed with it - nothing reads
`$XLII_augustFate == "hegemony"` anywhere anymore. Ancker's taunt and the escape reveal needed no
changes - they already fire on "either fate," not "all three."

---

## The escape — Ancker and the Battlegroup's survivors

**New this session.** Immediately after `resolveFate()`'s "Understood," `showEscapeReveal()` (new
`ESCAPE_REVEAL` state) fires before `finalizeStrike()`: word that shuttles launched during the
boarding fight, boarded a second ship - the one Ancker transferred to - and jumped out before the
fleet could intercept. Names what "Boarding the flagship" already made felt but didn't confirm: the
sabotage was purpose-built cover for the Battlegroup's own extraction, not random interference.
Mirrors "the Office disappears" from the existing epilogue and Monroe's own established
untouchability - now dramatized in the moment rather than only stated in retrospect.

Then calls `finalizeStrike()` exactly as it existed before this session - no changes needed there.

### The bastion finale — reuse, not new combat content (unaffected by this session)

`XLII_OfficeSystem`'s bastion is already a real, combat-capable `BATTLESTATION` fleet;
`finalizeStrike()` unsetting `ACCESS_GRANTED_FLAG` makes it hostile again automatically via
`XLII_OfficeGarrisonManager`'s existing per-tick reapplication. `XLII_BastionDestructionMonitor`
polls for its destruction and opens `XLII_BurnTheMachineEpilogue`.

**Monroe's final transmission + station-battle fleet (author request).** While
`XLII_BastionDestructionMonitor.shouldRegister()` holds, `XLII_CampaignPlugin` routes bastion clicks
ahead of the Monroe exchange branch (which has no hostility gate and used to open her trade menu
on the hostile bastion). First click: `XLII_MonroeFinale` (rules.csv `# [UPLINK TO GOD] Monroe
Confrontation`, three response branches, sets `$global.XLII_monroeFinaleSeen`), ending in
`XLII_BeginBastionBattle`. Later clicks go straight to a vanilla `FleetInteractionDialogPluginImpl`.
Both paths call `XLII_OfficeGarrisonManager.ensureStationBattleFleet()` first: if no Office fleet
is within `battleJoinRange` of the bastion (same test as `pullInNearbyFleets()`), it spawns a
garrison-spec fleet on the station, flagged `$XLII_bastionStationGuard`; a stray flagged guard
out of range is despawned before a new one spawns. Only the station's own click path is covered -
if a garrison fleet attacks the player first and pulls the station in, the transmission is skipped.

---

## Kori Archive Infiltration (folded into the merged raid, unaffected by this session's restructure)

**No longer a standalone raid** - see "The raid" above. `XLII_KoriInfiltration.java` survives only
as a flag-name constants holder (`MEM_COMPLETE`/`MEM_OUTCOME`/`OUTCOME_*`) so `ShapesOfOldMission`
doesn't need to change. Elias's proposal (`XLII_korrin_opt_archive_hint`/`_archive_hint_go`) is
untouched; what changed (last session) is that the flag it sets now gates the automatic
`MarketPostDock` warning trigger instead of a standing "go dig now" market option, and the flag it
sets no longer means "the dig is done" - just "he has a lead."

**Archive-hint gate tightened (author request, later session): from the raw tour counter to all four
per-site "heard" flags.** `XLII_korrin_opt_archive_hint` used to gate on
`$global.XLII_tourStopsComplete >= 4` alone - that counter increments the instant
`XLII_SectorTourListener.reportBattleOccurred()` sees a win, independent of whether the player has
actually opened the matching `korrin_tour_<site>` backlog comment yet (backlog options are
pruned/budgeted per Talk-menu draw, per `korrin-companion.md`, so winning all four fights in quick
succession doesn't guarantee all four get drawn on the very next visit). That let the archive-hint
option appear before the player had actually heard all four reactions, contradicting its own opening
line ("you heard the rest of what I wanted to say, back at the last stop"). Fixed by adding
`$global.XLII_tour_<site>_heard` (`remnant`/`omega`/`threat`/`dweller`), set in each site's own
`XLII_korrin_c_tour_<site>` row's script - fired the moment that topic's text is actually shown, not
merely queued - and gating `XLII_korrin_opt_archive_hint` on all four instead of the counter. The dev
sector-tour shortcut (`XLII_korrin_dev_opt_tour_complete`) deliberately still only queues the four
topics rather than faking these flags too, matching real play: the dev tester still has to click
through all four from the Talk menu before the archive-hint option appears.

**Debrief:** `korrin_infiltration_debrief` (queued unconditionally from `finalizeStrike()`) branches
on `caught` vs. not-caught. **Bug found and fixed earlier:** the queue call was accidentally made
conditional on `outcome != CLEAN` at one point during implementation, which would have silently
dropped the debrief topic on a clean outcome - caught before it shipped, restored to unconditional.

**Content fix (author request, this session): both `XLII_korrin_c_infil_debrief_clean` and
`XLII_korrin_c_infil_debrief_caught` were rewritten.** Both used to describe Elias returning
separately - the clean row had him "back before you are, cargo already stowed," handing over "the
recovered drive"; the caught row opened on "he is quieter than usual when he finds you." Both are a
holdover from the standalone-infiltration era and directly contradict `XLII_KoriStrike`'s new
chamber scene (see "The raid" above), which puts him physically alongside the player for the entire
encounter with the sphere - there's no separate dig for him to report back on anymore, and no
separate return for him to be found after. Both rewritten as ordinary post-mission companion beats
reflecting on the shared experience (and its cost, on the caught side) instead of implying he'd been
off on his own.

**Second pass on `XLII_korrin_c_infil_debrief_clean` (author feedback): the first rewrite's "Zero
losses, nothing logged behind us" was itself wrong.** This row's condition
(`$global.XLII_koriInfiltrationOutcome != caught`) covers both the `clean` *and* `revealed` outcome
tiers (see "The raid" above), not literal cleanliness - `clean` only means the loss ratio was <=10%,
not necessarily zero, and the raid itself is tuned as a real EXTREME-danger assault (`$raidDifficulty
= 2571`, see "The raid mechanism" above) that's expected to cost real marines even on a good run;
`revealed` by definition means Longsight *did* notice, making "nothing logged" flatly false
on that branch. Reworded to acknowledge real losses ("we didn't get everyone back... I'll read the
names again later, when I've got room for it") without asserting a specific count or a
detected/undetected status either way, since both vary across the two tiers this row actually
covers.

---

## Status / needs further polish

Explicitly not "done" - noted here per author direction so a future session (or a future pass in
this one) doesn't mistake "compiles and holds up under a few playtests" for finished:

- **Combat/balance numbers are unplaytested starting points**: `$raidDifficulty = 2571` (targeting
  ~6000 marines required, see "The raid mechanism" above), the
  Battlegroup's quality (0.9) and combat points (320), the raid outcome-tier loss-ratio thresholds
  (10%/35%). None have been tuned against actual marine/fleet counts a player is likely to bring.
- **Known narrative inconsistency, not fixed**: reconsidering to Cave from the Battlegroup retry
  menu doesn't undo Elias's fork if he already committed to the fight.
- **The Ring-Port continuity fix (cutting First Fleet's screening action) removes a beat but doesn't
  replace it with anything** - the raid's briefing just asserts "nobody expects this" now. That's a
  deliberate, reasonable choice, but hasn't been checked against how the rest of the briefing reads
  as a whole.
- **Not live-tested end to end in a single continuous playthrough** - each fix this session was
  verified for its specific reported symptom, not by replaying the entire warning-to-epilogue chain
  fresh afterward. Do that before calling this arc stable.
- **Three real bugs were found by actual play, not by reading the code**, despite fairly careful
  implementation: a missing `OptionPanelAPI.clearOptions()` call, a vanilla `FireAll`/
  `PopulateOptions` silent-failure mode, and a fleet spawned under the wrong faction. Take this as a
  signal that this arc specifically needs *more* live testing before the next round of changes, not
  less - see "Gotchas" below for what each of those actually was, so they don't recur elsewhere.

---

## Memory Flags

| Flag | Set by | Meaning |
|---|---|---|
| `$XLII_koriInfiltrationOffered` | `XLII_korrin_archive_hint_go` | Elias has offered his lead (not a completed dig); gates the archive-hint Talk option, the automatic Longsight-warning `MarketPostDock` trigger, and softens the raid's loss-ratio-to-outcome bucketing |
| `$XLII_koriInvestigationRaised` | `XLII_kori_longsight_warning_dock` | Set the instant the warning fires (not via a menu anymore); closes out `ShapesOfOldMission`, same row creates `LongsightQuestMission` |
| `$XLII_longsightContactDone` | rules.csv, `XLII_longsight_walkaway_close_sel`/`XLII_longsight_korrin_continue_close_sel` (either branch) | Warning scene done |
| `$XLII_burnTheMachineDeclared` | rules.csv, `XLII_longsight_korrin_continue_close_sel` | Set at the first branch point now, not by a confrontation chain with August |
| `$XLII_burnTheMachineRaidComplete` (`XLII_KoriStrike.MEM_RAID_COMPLETE`) | `XLII_ResolveBurnRaid` | **New this session.** Set the moment the raid itself resolves, well before `MEM_COMPLETE` - fixes `XLII_kori_opt_strike_launch` staying visible (and re-launchable) all the way through the aftermath/interception/fleet fight/boarding |
| `$raidDifficulty` / `$raidGoBackTrigger` / `$raidContinueTrigger` | `XLII_burn_raid_setup` (entity/LOCAL memory on Kori) | Vanilla `MarketCMD.raidNonMarket()` inputs. `$raidGoBackTrigger` changed this session from the vanilla default (`"PopulateOptions"`, confirmed broken) to a custom trigger, `XLII_burn_raid_goback` |
| `$raidMarinesLost` | Vanilla `AddRaidObjective.CustomRaidObjectiveAdder` | Read by `XLII_ResolveBurnRaid` to derive the outcome tier |
| `$XLII_koriInfiltrationComplete`/`Outcome` (`XLII_KoriInfiltration.MEM_*`) | `showRaidAftermath()` (moved this session from `finalizeStrike()`) | Backward-compat only; persisted early so a fresh `XLII_KoriStrike` instance can read them back after the interception's round-trip through rules.csv |
| `$global.XLII_burnTheMachineCommitted` | *(nobody - removed)* | **Deleted in the endgame redesign.** Used to be set by `XLII_interception_commit` to gate the standing `XLII_kori_opt_battlegroup_retry` re-entry option; that menu is also deleted, so nothing sets or reads this anymore |
| `$XLII_burnTheMachineComplete` (`XLII_KoriStrike.MEM_COMPLETE`) | `finalizeStrike()` | Strike concluded (Commit-and-win path only); arms the bastion |
| `$XLII_burnTheMachineFailed` (`XLII_KoriStrike.MEM_FAILED`) | `finalizeFailure()` | Fleet fight lost, permanent and terminal (endgame redesign - no retry). Fourth `COMPLETED` trigger for `LongsightQuestMission`; also the **Office Takeover** ending and the only trigger for `XLII_LongsightCrisisManager`'s sector-wide crisis |
| `$XLII_augustFate` | `resolveFate()` | `"executed"` / `"spared"` - win path only; on the failure branch August is killed by Longsight directly, not via this flag |
| `$XLII_longsightUplinkGranted` | `XLII_KoriStrike.showAugustInterceptCave()` (endgame redesign moved this off `XLII_interception_cave`, since deleted - see that method's own doc comment) **and**, as of a later author decision, `XLII_longsight_walkaway_close_sel` too (the Walk Away ending now grants the uplink as well, see that row's own notes) | **Status Quo** entry point (either door); advances `LongsightQuestMission` to `COMPLETED`. Does **not** register the crisis - see `$XLII_burnTheMachineFailed` above for the ending that does |
| `$XLII_longsightUplinkRefused` | *(nobody - legacy)* | Used to be set by `XLII_longsight_walkaway_close_sel` for the pre-uplink-grant Walk Away ending; that row now sets `$XLII_longsightUplinkGranted` instead (see above). `LongsightQuestMission` still watches this flag as a harmless dead `COMPLETED` trigger, but nothing sets it on a fresh playthrough anymore |
| `$XLII_burnTheMachineEliasStayed` | `XLII_burn_elias_stays` (fires from the interception's Commit path now, not a pre-raid declare) | Read by `XLII_KoriStrike.finalizeStrike()` for the epilogue queue only - no longer read in the briefing (that check was dead code, removed this session; the flag isn't known yet at briefing time) |
| `$XLII_riftCollapsed` | `finalizeStrike()` / `XLII_MirrorAssault.arrayRaided()` | Collapses Fafnir Rift terrain (`XLII_System.disableRiftTerrain()`), clears Nexerelin invasion exclusion, and locks out Blind Eye / Stellar Mirror cross-entry |
| `$XLII_burnTheMachineFinale` (`XLII_BastionDestructionMonitor.FINALE_FLAG`) | `XLII_BastionDestructionMonitor` | Bastion destroyed, epilogue delivered |

---

## Key Java Classes

| Class | Package | Role |
|---|---|---|
| `OfficeReferralMission` | `intel/longsight/` | Quest tracker ("Chain of Custody") |
| `ShapesOfOldMission` | `intel/longsight/` | Quest tracker ("Shapes of Old") for the sector tour and Elias's lead |
| `LongsightQuestMission` | `intel/longsight/` | Quest tracker ("Uplink to God") for the warning through the ending |
| `XLII_KoriInfiltration` | `campaign/events/` | Flag-name constants holder only - no longer a raid |
| `XLII_LongsightContactDialog` | `intel/longsight/` | Flag-name constants holder only, later session - the warning scene itself (opening, Q&A, verdict, the first branch point, Korrin's two reaction beats) was ported to rules.csv (`# [UPLINK TO GOD] Longsight Contact`) in full; only `CONTACT_DONE_FLAG` survives, same pattern as `XLII_KoriInfiltration` |
| `XLII_ShowLongsightVisual` | `campaign/rulecmd/` | **New, later session.** Builds Longsight's synthetic `PersonAPI` portrait for the rules.csv-ported scene - it has no person data registered anywhere else in the mod |
| `XLII_BeginLongsightContact` | `campaign/rulecmd/` | In-place `dialog.setPlugin()` swap - changed this session from dismiss-then-reopen (since it now fires from an active dock dialog), then changed again, later session, from instantiating the old Java dialog to `dialog.setPlugin(new RuleBasedInteractionDialogPluginImpl("XLII_longsight_contact_open"))` once that scene moved to rules.csv |
| `XLII_NanoforgeExchange` | `campaign/rulecmd/` | `install` delivers the forge, `give_uplink` grants the Longsight core (now called from the interception's Cave branch, not a decision-hub option) |
| `XLII_KoriStrike` | `campaign/events/` | The whole climax: briefing → raid handoff → aftermath → interception handoff → fleet fight (new) → boarding beats (new) → August's fate (unchanged) → escape reveal (new) → finalize |
| `XLII_BeginKoriStrike` | `campaign/rulecmd/` | Opens `XLII_KoriStrike` on Kori's entity (briefing) |
| `XLII_ResolveBurnRaid` | `campaign/rulecmd/` | Derives the outcome tier, applies the caught-tier rep penalty, reopens `XLII_KoriStrike` at `AFTERMATH`; also restores the transponder (see `XLII_KoriStrike.launchRaid()`'s notes) |
| `XLII_RestoreBurnRaidTransponder` | `campaign/rulecmd/` | **New this session.** Fired from `XLII_burn_raid_goback` - restores the transponder if the player backs out of the raid picker before completing it |
| `XLII_BeginBattlegroupFight` | `campaign/rulecmd/` | **New this session.** Opens `XLII_KoriStrike.forFleetFight()` on Kori's entity - fired both from the interception's Commit path and the standing retry option |
| `XLII_BastionDestructionMonitor` | `campaign/events/` | Polls for the bastion's destruction, delivers the epilogue |
| `XLII_BurnTheMachineEpilogue` | `campaign/events/` | The closing scene |

---

## Gotchas

- **`setStageOnGlobalFlag` is never safe for a flag anything outside the mission reads** - every
  stage transition in all four trackers uses `setStageOnCustomCondition` + `GlobalBooleanChecker`.
  See `docs/architecture/intel.md`.
- **`person_missions.csv` registration is mandatory and not hot-reloadable** - requires a full game
  restart, not just a save reload.
- **A one-shot rules.csv chain that hands off to a hard-gated Java mission plugin needs a standing
  re-entry point - unless losing is meant to be permanent.** This bit twice this session, in two
  different places: the raid itself (`XLII_kori_opt_strike_launch`, predates this session) and, at
  the time, the fleet fight (`XLII_kori_opt_battlegroup_retry`, added after live testing confirmed
  the fight had no way back in on a loss). The fleet-fight retry menu was later deleted entirely by
  the endgame redesign (see docs/architecture/uplink-to-god-endgame-redesign.md) once losing became a
  deliberate, permanent failure state (`finalizeFailure()`) rather than something to retry - so the
  lesson here is conditional on the design wanting a retry at all; check that first, then apply this
  pattern only if it does.
- **Never reopen a bare `RuleBasedInteractionDialogPluginImpl` as a "let the player leave normally"
  fallback on a hostile entity** - no rules.csv content exists for that shape; show a beat in the
  current dialog and `dismiss()` instead.
- **A rules.csv scene fired via a bare `RuleBasedInteractionDialogPluginImpl` must close with
  `DismissDialog`, not `EndConversation`** - `EndConversation` falls back to a parent menu, and with
  none present it fires `FireAll PopulateOptions`, finds nothing, and soft-locks.
- **Hand-authored `InteractionDialogPlugin` classes must call `OptionPanelAPI.clearOptions()`
  themselves before adding new options - the framework does not do this for you across a
  `dialog.setPlugin()` swap.** Found by live testing this session: `XLII_KoriStrike.showBriefing()`
  was the one method in that class missing this call. It was invisible for the file's entire
  history because `XLII_KoriStrike` only ever opened via a fresh `showInteractionDialog()` call
  (empty option panel to start with) - `continueToRaid()`'s new in-place swap from
  `XLII_LongsightContactDialog` (which still had its own two options rendered) exposed it: the
  briefing's two new options got added on top of the old ones instead of replacing them, showing
  four options at once. **Audit every hand-authored scene method for this specifically whenever you
  add a new `dialog.setPlugin()` hand-off between two already-populated dialogs** - it's easy to
  miss by reading the code once, since the bug is silent unless that exact transition path is
  exercised live.
- **`FireAll.fire(..., "PopulateOptions")` (the vanilla default for `$raidGoBackTrigger`/similar
  "go back" hooks) silently does nothing if no `PopulateOptions` rows match the current context** -
  confirmed by reading `FireAll.java`: it only calls `clearOptions()` if it finds matches that
  contribute actual options; zero matches means zero UI change, leaving whatever was on screen
  stuck. Don't rely on this default in a non-standard context (several plugin swaps deep, not a
  normal market interaction) without live-testing it - point `$raidGoBackTrigger` at your own
  custom trigger (e.g. a bare `DismissDialog`) if there's any doubt, the way `XLII_burn_raid_goback`
  does now.
- **Check whether a fleet you're about to spawn represents a real in-mod faction before reassigning
  it to `PIRATES` for FID hostility.** The Battlegroup fleet was first built as Draconis hulls
  reassigned to pirates (copying `XLII_RingPortAssault`'s trick for an unrelated placeholder fleet)
  - but the Forty-Second (`Factions.FORTYSECOND`) is a real, combat-capable faction with its own
  dedicated hull pool already used elsewhere in this mod (`XLII_HighCommand`). If a real faction
  exists, spawn from it directly and use the `MEMORY_KEY_MAKE_HOSTILE`/`_AGGRESSIVE`/
  `_IGNORE_PLAYER_COMMS` memory-flag override (see `XLII_OfficeSystem.applyHostility()`) to force
  hostility for a scripted encounter, instead of a faction-reassignment hack - it also gets you that
  faction's actual intended hulls for free.
- **Two generic "Continue" buttons in direct succession, where one silently commits to something
  real and the other is just narration, are indistinguishable to the player.** Hit twice in the same
  scene transition this session: first the label collision (fixed by renaming the briefing's launch
  option), then the redundant screen itself (fixed by removing it and folding the reaction into the
  next real screen's opening lines). If a "just advance" step and a "make a real choice" step are
  adjacent, either label them so the weight difference is obvious, or don't put them in separate
  clicks at all.
- **Longsight never explains itself, even under player pressure** - any new information about it
  belongs in a report or artifact, never in Longsight narrating its own nature directly.
- **The two Kori raids are merged; don't assume `$XLII_koriInfiltrationComplete` fires before
  Longsight's warning** - it's set at the very end of the whole Commit path now, backward-compat only.
- **Real bug found and fixed (author report, later session): the entire post-raid chain (chamber/
  Longsight exploration, the August/Ancker interception, the fleet fight) silently never fired.**
  Root cause: `XLII_burn_raid_success` and `XLII_burn_raid_continue` had their `script`/`text`
  columns swapped in rules.csv - `_success` (which fires mid-flow, before `$raidMarinesLost` is
  known - see "The raid mechanism" above) was calling `XLII_ResolveBurnRaid` with an empty text,
  while `_continue` (which fires once the raid result flow is actually done) carried the flavor text
  with an empty script and never called it at all. `XLII_ResolveBurnRaid` reopening `XLII_KoriStrike`
  mid-flow, before `MarketCMD` had finished its own raid-result flow, is what broke the handoff -
  both rows' own `notes` columns already described the correct intended wiring throughout, only the
  actual `script`/`text` values had drifted out of sync with them. Fixed by swapping the two fields
  back. If a rules.csv chain like this ever goes silent again with no error, check whether a row's
  actual `script`/`text` contents still match what its own `notes` column says they should be -
  drift between the two is easy to introduce with a hand-edit and won't throw any error, since both
  rows individually still parse as perfectly valid CSV.
