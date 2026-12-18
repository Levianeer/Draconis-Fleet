# Uplink to God — Endgame Redesign

**Status: fully implemented and written.** All the mechanical pieces below are built and compiling
(verified via `mcp__idea__build_project`) and the rules.csv changes validate clean (`tools/py/csv_tool.py
validate`) - see "New technical pieces" for exactly what's done. Every new scene has real prose - the
pre-raid August confrontation (five beats), the three failure-sequence beats (August's death, Korrin's
departure, Monroe's takeover), and the repointed "could kill millions" line at the post-raid
interception are all done; nothing in this redesign is placeholder anymore. What's left is a live
playtest, not more writing - build-verified and CSV-validated only, never run in-game as a full
sequence (the author has confirmed the mechanical pieces work in a real build). For what this changes,
see `docs/architecture/longsight.md` ("The interception," "The fleet fight," and "Boarding the
flagship" sections specifically) and `docs/STORY.md` (the narrative synopsis, which still
describes the *pre-redesign* shape of these scenes and needs a rewrite to match what's actually
shipped now). Kept in `docs/architecture/` rather than a `work/` planning doc specifically because
`work/` is gitignored (see `.gitignore:19`) — this repo has already lost multiple prior design docs
that way (`main-story-endings.md`, `ENDING_ROADMAP.md`, `office-takeover-crisis-checklist.md` are all
referenced by name in existing code comments and no longer exist anywhere in the tree). This file is
meant to survive.

**A third structural change landed after the first pass, closing the loop this whole redesign was
about:** Cave is no longer reachable after the raid at all. It moved to a brand new pre-raid
confrontation, `State.AUGUST_INTERCEPT`, that's now the actual entry point when the player clicks
"Launch the strike on Kori." Full sequence: approach (no portrait) → the Battlegroup ship-list
preview + the mechanical confirm, together → August's own channel opens and his appeal plays out →
the operational briefing (now unconfirmed - the confirm already fired earlier) → the raid. August,
tipped off by Longsight itself, gives the player one last clean exit before any marines move. Take
it, and nothing happens - no raid, no deaths, no chamber scene. Refuse, and the post-raid interception
(`XLII_interception_declare` in rules.csv) is no longer a choice at all - "Finish it, Commander, or
don't" became "Finish it, Commander. There is nothing left here to decide," with a single pacing
`Continue` instead of a Commit/Cave fork. `XLII_interception_cave`/`_cave_close` are deleted - nothing
points to them anymore. See §1 and §2 below for the full account, including two rounds of author
correction on the exact beat ordering and portrait timing.

**Three real bugs were found and fixed during implementation, all worth knowing before touching this
area again:**

1. The original pass put the "are you sure" confirm behind a rules.csv rulecmd
   (`XLII_AddOptionConfirmation`, since deleted) called from a `RuleBasedInteractionDialogPluginImpl`
   scene's script column. That silently broke the "Finish it" option entirely - `FireAll`/`FireBest`
   process a row's options column and script column in two separate passes, and an option that exists
   only because a script-column command added it can vanish without any error if that command doesn't
   do what's expected, while a normal options-column entry always shows.
2. Moving the confirm into `XLII_KoriStrike.showBriefingMain()` (direct Java) hit a second, different
   bug: `OptionPanelAPI.addOptionConfirmation()` is **not** a standalone add-and-confirm call. Reading
   vanilla's own usage in `MarketCMD.java` directly: it calls `options.addOption(engageText, ENGAGE)`
   unconditionally first, then *conditionally* calls `options.addOptionConfirmation(ENGAGE, ...)`
   afterward to attach the confirm requirement - the same "modifier keyed off an already-added option
   id" shape as `options.setEnabled(ENGAGE, false)` or `options.setTooltip(ENGAGE, ...)` elsewhere in
   that same method. Calling it alone, with no `addOption()` underneath, adds no visible option at
   all. Fixed by calling `opts.addOption("Launch the operation", OPT_LAUNCH)` first, then
   `opts.addOptionConfirmation(OPT_LAUNCH, ...)` to attach the confirm to it.
3. **(Found after a live playthrough, author report) Standing down at the new pre-raid offer
   (`showAugustInterceptCave()`) never cleared the standing `XLII_kori_opt_strike_launch` market
   option.** That row's rules.csv gate is `declared && !raidComplete` - correct for the raid itself,
   but Cave moving pre-raid (see below) means a player who stands down never triggers
   `XLII_ResolveBurnRaid`, so `$global.XLII_burnTheMachineRaidComplete` never flips and the option
   (plus its `XLII_kori_opt_strike_launch_marine_gate` sibling) stayed visible and re-clickable
   forever after receiving the Uplink and completing the quest via Office Takeover. Fixed by adding
   `!$global.XLII_longsightUplinkGranted` to both rows' conditions - the same flag
   `showAugustInterceptCave()` already sets and `LongsightQuestMission` already reads for its own
   `COMPLETED` transition, so no new flag was needed.

See "The fix, end to end" §1 below for the full account of both.

---

## Why this exists — the diagnosis

Found by re-reading the actual interception/fleet-fight/Cave source against the author's own sense
that the back half of the story "feels flat" and has "no cause and effect":

1. **Every ending has a zero-cost door out of it.**
   - Walk Away (at Longsight's first contact) costs nothing — by design, and that one's fine.
   - Cave costs nothing up front, and its only real cost (the Office Takeover crisis) is
     opt-in-to-discover: it starts hidden, grows silently for a placeholder 5 days, and the player
     only personally faces consequences if they choose to go hostile to Draconis afterward.
   - Commit *looks* like the costly, irreversible choice, but isn't one. `XLII_kori_opt_battlegroup_retry`
     stays open indefinitely (`committed && !complete`), `forFleetFight()` reconstructs state on retry
     with nothing lost, and one of the standing menu's two options (`interception_cave`) is the exact
     same option id as the original Cave choice — reusing the *identical* reward text regardless of
     whether the player tried and failed first. A player can commit, lose repeatedly, and still walk
     away with the clean reward ending.
2. **The one place stakes are telegraphed points at the wrong outcome.** August's interception line —
   *"What you do here could kill millions... wreck what we've spent tens of cycles building"* — warns
   against destroying Longsight. The actual mechanical risk runs the other way: Cave is what quietly
   seeds a sector-wide crisis; Commit-and-succeed is what closes the story out. A player reading the
   scene straight has no way to arrive at an accurate read of what they're risking.
3. **A planted promise never pays off.** Monroe, in Chain of Custody: *"What you will be handed
   answers to questions you haven't been given yet... When the Alliance needs you to have them, you
   will."* Nothing in the interception, or anywhere else, ever cashes this in.
4. **Office Takeover has no epilogue, and the code says so itself.** Burn the Machine gets a real
   closing scene (`XLII_BurnTheMachineEpilogue`, fired on Ladon's destruction). Office Takeover's
   "reveal" scene (`XLII_LongsightRevealDialog`) is explicitly commented `// Placeholder - not real
   writing yet`, fires early rather than at resolution, and the actual resolution
   (`resolveCrisis("LONGSIGHT_WINS" | "PLAYER_WINS")`) is a single-line UI toast with a field
   literally commented `for any future epilogue/logging hook`.

---

## The fix, end to end

### 1. Before commit: real warnings, not vibes

**Final sequence (settled after three rounds of author correction - see the two bug writeups and the
structural-change note at the top of this file for how it got here):**

1. `showAugustInterceptApproach()` - pure environment, no portrait, no contact yet.
2. `showAugustInterceptShipList()` - the Battlegroup ship-list preview, then the mechanical confirm,
   both together, **ahead of August's own confrontation, not after it**. The confirm here doesn't
   claim finality ("Continuing puts you in contact with people who will not let this go quietly. Are
   you certain you want to proceed?") - it isn't the true point of no return yet, August's own offer
   right after still gives a real way out.
3. `showAugustIntercept()` - the channel actually opens here (moved from the approach beat, since
   contact now follows the ship-list/confirm gate rather than preceding it), his reveal and reasoning.
4. `showAugustInterceptOffer()` - the offer, its deadline, and the fork: Stand down (→ Cave, see §2)
   or "This is happening anyway."
5. `showAugustInterceptProceedResponse()` - a short closing line from August, portrait still up.
   Portrait clears only after the player clicks `Continue` (in `optionSelected()`'s own handler for
   that option, via vanilla's `ShowDefaultVisual` called directly - not inside this method itself,
   which would have cleared it while the player was still reading the same screen).
6. `showBriefingMain()` - the operational text, a plain "Launch the operation" (no confirm here
   anymore - it already fired at step 2, and a second one back-to-back would read as nagging).
7. The marine raid, then everything downstream unchanged.

The confirm itself uses the vanilla `OptionPanelAPI.addOptionConfirmation(optionId, text, yes, no)`
method directly in Java (`XLII_KoriStrike` is hand-authored, like vanilla's own `MarketCMD`, the
confirmed real-world precedent for this API) - not through a rules.csv rulecmd, and not as a
standalone call (it's a modifier on an option added via `addOption()` first, same shape as
`MarketCMD`'s own `setEnabled`/`setTooltip` calls). See the two bug writeups at the top of this file
for exactly what broke on the way to this shape.

The ship-list preview uses the vanilla bounty mechanism confirmed in
`BaseCustomBountyCreator.addIntelAssessment()`: `TextPanelAPI.beginTooltip()` →
`TooltipMakerAPI.addShipList(cols, rows, iconSize, factionColor, sampledMemberList, pad)` →
`text.addTooltip()`, embedded directly in the dialogue text (not a separate intel entry). Built as
`XLII_ShowBattlegroupAssessment.render(InteractionDialogAPI)`, a public static method both the
rulecmd's own `execute()` and `XLII_KoriStrike.showAugustInterceptShipList()` call directly (the
rulecmd shape is kept for symmetry/future rules.csv use, but the real call site is hand-authored Java)
- reads from `XLII_KoriStrike.previewBattlegroupFleet()`, a throwaway fleet with the same params as
the real fight, never spawned into the world. `XLII_interception_declare`'s script column is empty,
back to its pre-redesign shape - neither the confirm nor the preview ever touch it now.

August's existing "could kill millions" line at the post-raid interception still hasn't been
repointed (in the eventual writing pass) to warn about the actual risk under this redesign: failing
to finish what you start, not destroying Longsight itself. Still open.

### 2. Cave — becomes an honest, clean ending, and moves entirely to before the raid

**Corrected twice during implementation.** First pass kept Cave where it always lived
(`XLII_interception_cave`, post-raid, part of the Commit/Cave fork) and just stripped the hidden
crisis registration off it. That still let a player raid CENTCOM - killing people to get there - and
then Cave anyway afterward with the same clean reward, which defeated the entire point: the raid
itself is supposed to be the actual point of no return, not a formality on the way to a choice that
still waits for you afterward. Fixed by moving Cave to a **new pre-raid confrontation**:

- `XLII_KoriStrike`'s real entry point (via the standing `XLII_kori_opt_strike_launch` market option)
  is now `State.AUGUST_INTERCEPT`, not `State.BRIEFING`. `showAugustIntercept()` →
  `showAugustInterceptOffer()`: August, tipped off by Longsight itself (it made its own direct offer
  to the player once already at first contact and doesn't repeat itself - going around the player to
  someone who might actually stop this fits it), confronts the player before any marines move and
  offers the same deal Longsight would, with a stated deadline - stand down now, or the offer stops
  meaning anything the moment the raid launches.
- Choosing to stand down calls `showAugustInterceptCave()`, which reuses the exact mechanics the old
  `XLII_interception_cave` row used to (`XLII_NanoforgeExchange.giveUplink()` +
  `$XLII_longsightUplinkGranted` set directly - no `"global."` in the literal key, that's a
  rules.csv-parser-only convention stripped before the key is ever written, confirmed against every
  other `MEM_*` constant already in this class), just called straight from Java instead of through a
  rules.csv round-trip. `LongsightQuestMission` already watches that same flag, so no tracker changes
  were needed. **It did leave one rules.csv gate stale, found after live testing** - see bug 3 at the
  top of this file: `XLII_kori_opt_strike_launch`'s own `!raidComplete` condition assumed Cave always
  implied a finished raid, which stopped being true the moment Cave moved here. Fixed by also gating
  that row (and its marine-gate sibling) on `!$global.XLII_longsightUplinkGranted`.
- Choosing to continue transitions into the existing `showBriefingMain()` (which needed one line
  changed - see §1's "nobody else knows" note) - the confirm and ship-list preview still gate the
  raid launch itself, as a second, mechanical safeguard on top of the narrative one (deliberately
  kept, not redundant - see the note on this in §1/§3).
- The post-raid interception (`XLII_interception_declare`) no longer offers Cave at all - see the
  status note above for the exact line-level change.

`XLII_LongsightCrisisManager` registration still moves off Cave entirely regardless of which entry
point is used (see §4 below for where it moves to) - Cave, wherever it's reached from, is what its
own text already claims to be: a real, kept deal, not a Trojan horse.

Open question, not yet decided: does `XLII_LongsightWatchdog`'s Warning → Confrontation escalation
(core stripped if the player goes hostile to Draconis while holding it) still apply to Cave? Current
lean: yes, keep it — that's a personal "don't betray the deal" consequence tied to holding the item,
separable from the sector-wide Bastion invasion crisis that's moving to the failure branch. Not
explicitly confirmed with the author yet.

### 3. Commit — becomes a genuine one-shot

**Delete `XLII_kori_opt_battlegroup_retry` entirely** — both its "Resume the assault" and
"Reconsider - stand down" options. Once the player commits (`XLII_interception_commit`), there is no
menu to come back to. `notifyLeave()`'s losing branch (`XLII_KoriStrike.launchBattlegroupFight()`,
currently just `battlegroup.despawn()` and nothing else) is replaced with the failure sequence below
instead of silently returning control to the player.

This also finally makes `XLII_interception_commit`'s own existing line true instead of contradicted
by the mechanics: *"There is nothing further to discuss. Whatever happens next, happens now."*

### 4. Losing the fleet fight — the new failure sequence

Three beats, all new content, all firing immediately (same location, same scene, not a later
off-screen report):

1. **Longsight kills August directly**, mirroring his own unwitnessed execution of the demagogue —
   no trial, no one else deciding, the same shape he described committing himself
   (*"I executed the demagogue myself. No trial. No one else present."*). The thing he spent the
   whole story keeping leashed closes the loop on him specifically, the same way he closed it on
   someone else. Deliberately **not** a distant crisis-consequence death reported later — the player
   is present for it, at Kori, immediately after the loss. This is the corrected version of an
   earlier idea in this same design session (August dying "to the crisis, off-screen, sometime
   later") that was rejected for losing the demagogue-mirror irony and reading as too detached from
   the player's own actions to feel earned.
2. **Korrin leaves permanently**, if and only if he rode along (`$global.XLII_burnTheMachineEliasStayed`
   — the high-rep Commit branch, `XLII_burn_elias_stays`). He witnesses August's death directly, not
   secondhand. This is the payoff to his own loyalty-fork line at commit — *"This is the first time
   in four years I've had an actual answer to that question. Ask me again after, and I still might
   not be able to tell you what it means that it was this one."* Requires a **new terminal state** on
   `KorrinCompanion` — the current enum (`UNMET, STATIONED, ABOARD_OFFICER, ABOARD_RESERVE`) has
   no "gone for good" value; every existing transition is designed to be recoverable. This is a
   deliberate, one-time exception to that pattern, not a new general capability.
   If Korrin *didn't* ride along (declined/low-rep, `XLII_burn_elias_leaves`), this consequence does
   **not** apply — he wasn't there, so there's no clean dramatic reason for a hard break over
   something he only heard about.
3. **Monroe takes August's own channel** the instant it goes dark — same `ShowSecondPerson` device
   August used to open the interception, opposite outcome. This is where her two previously-planted,
   never-paid-off lines from Chain of Custody finally land: her claim to be the Alliance's real
   continuity (*"August didn't. I did."*) and her promise that the player would be told things "when
   the Alliance needs you to have them." She isn't written as having engineered this — she's written
   as having already assumed it was possible and being ready for it, consistent with her established
   "never caught flat-footed" characterization (see her epilogue treatment on the win path: warned
   early, never among the wreckage, doesn't need Longsight to keep working).

**This sequence is also the crisis's real inciting moment**, replacing the current silent 5-day
background timer. `XLII_LongsightCrisisManager` registration moves here — Longsight, having just
removed the one person keeping it leashed and beaten back the only attempt to destroy it, has no
remaining reason to stay hidden. This also solves the missing-epilogue problem from the diagnosis
above: this three-beat sequence *is* the failure branch's epilogue, in the same way
`XLII_BurnTheMachineEpilogue` is the win branch's.

### 5. Win path — unchanged

Boarding, August's chosen fate (Execute/Spare — Hegemony removed in a later session, see
`docs/architecture/longsight.md`'s "August's fate" section), Ancker's escape and taunt, the bastion
finale, `XLII_BurnTheMachineEpilogue` — none of this needed to change. The asymmetry is the point:
winning gives the player a real choice over August's fate; losing takes that agency away entirely and
hands his death to the thing he spent the story controlling.

---

## New technical pieces

Done, build-verified:

- Confirm gate on `XLII_KoriStrike.showBriefingMain()`'s `OPT_LAUNCH`, direct
  `OptionPanelAPI.addOptionConfirmation()` call, no rulecmd (see the bug note above for why).
- `XLII_ShowBattlegroupAssessment.render()` — public static method, inline Battlegroup ship-list
  preview via `TextPanelAPI.beginTooltip()`/`TooltipMakerAPI.addShipList()`/`text.addTooltip()`,
  reading from a new `XLII_KoriStrike.previewBattlegroupFleet()` helper (throwaway fleet, same params
  as the real fight, never spawned). Same sampling shape as vanilla's
  `BaseCustomBountyCreator.addIntelAssessment()` (partial list, weighted toward cost, flagship always
  included, "may contain upwards of N other ships" for the remainder). Called directly from
  `XLII_KoriStrike.showBriefingMain()` (Java) before the raid-launch confirm; the rulecmd's own
  `execute()` just delegates to the same method, kept for any future rules.csv use.
- `XLII_kori_opt_battlegroup_retry` / `XLII_battlegroup_retry` removed from rules.csv, along with the
  `$global.XLII_burnTheMachineCommitted` flag that only they read.
- `notifyLeave()`'s losing branch in `XLII_KoriStrike.launchBattlegroupFight()` now routes into a new
  `State.FAILURE` instead of a bare `despawn()`.
- `showFailureDeath()` / `showFailureKorrinReaction()` / `showFailureMonroeTakeover()` /
  `finalizeFailure()` — the three-beat failure sequence, all placeholder script-format text.
- `KorrinCompanion.State.GONE` + `leaveForever()` — new terminal state, guarded so no other
  transition in the class can reach it; `KorrinIntel` updated (safe default button/status handling).
- `XLII_LongsightCrisisManager` registration moved from `XLII_NanoforgeExchange.give_uplink` (Cave)
  to `XLII_KoriStrike.finalizeFailure()`. `XLII_LongsightWatchdog` (the personal item-relationship
  consequence) stays on Cave, unchanged.
- `LongsightQuestMission` — new fourth `Stage.COMPLETED` trigger, `XLII_KoriStrike.MEM_FAILED`.
- New `State.AUGUST_INTERCEPT` (+ `showAugustIntercept()`/`showAugustInterceptOffer()`/
  `showAugustInterceptCave()`) - the real entry point into `XLII_KoriStrike` now, before the briefing.
  `XLII_NanoforgeExchange` refactored so `giveUplink(InteractionDialogAPI)` is a public static method,
  callable directly from this new confrontation as well as from the rulecmd's own `execute()`.
- `XLII_interception_declare` reframed from a Commit/Cave fork into a single-option declaration;
  `XLII_interception_cave`/`_cave_close` deleted from rules.csv (nothing points to them anymore).
  Stale doc-comment references to `XLII_interception_cave` fixed in `LongsightQuestMission` and
  `XLII_LongsightWatchdog`.
- **Real prose written for the pre-raid confrontation** - `showAugustIntercept()` /
  `showAugustInterceptOffer()` / `showAugustInterceptCave()` no longer placeholder. A fourth beat,
  `showAugustInterceptApproach()`, was added ahead of them (author request) - pure environment, no
  portrait, the approach to CENTCOM and the comms request arriving, read alone before August's face
  appears. Same shape as Chain of Custody's Ancker's Escort arrival beat (own doc comment names the
  precedent directly).
- **"Hold position" removed from the offer fork** (author request) - unlike the operational
  briefing's own "Hold position," this was a direct personal appeal with a stated deadline, not a
  standing option; a third "walk away without answering" choice undercut the "no zero-cost outs"
  principle the whole redesign is built on.
- **A fifth beat added**, `showAugustInterceptProceedResponse()`, between "This is happening anyway"
  and the operational briefing (author request) - a short closing line from August, portrait still up.
  **Corrected (author feedback): the portrait clears *after* the player clicks Continue, not inside
  this same beat.** Clearing it before the click meant the visual change happened underneath a screen
  the player was still reading; the `ShowDefaultVisual` call now lives in `optionSelected()`'s own
  handler for `OPT_AUGUST_INTERCEPT_PROCEED_CONTINUE`, firing right before `showBriefingMain()` opens,
  so the change lands on the far side of the click instead.
- **The whole sequence reordered (author feedback):** ship-list preview + the mechanical confirm both
  moved to a new `showAugustInterceptShipList()` beat, positioned *before* August's own confrontation
  rather than after it - Approach → Ship list + confirm → August intercepts (confirm or stand down) →
  Marine raid → rest unchanged. The confirm's wording changed to match ("Continuing puts you in
  contact with people who will not let this go quietly. Are you certain you want to proceed?") since
  it's no longer the literal final step - August's own offer, immediately after, still gives a real
  way out. `showBriefingMain()`'s own "Launch the operation" is a plain option again as a result (the
  confirm already fired earlier; a second one back-to-back would be redundant).
- **"Hold position" removed from the operational briefing too** (author request) - by that point the
  player has already passed both the ship-list confirm and August's own confirm-or-stand-down fork, so
  a third bail-out this late was redundant rather than meaningful. The now-orphaned `OPT_LEAVE`
  constant was removed with it; unrecognized option keys still fall through to
  `leaveToNormalInteraction()`'s existing catch-all in `optionSelected()`, so no dispatch logic needed
  to change.
- **Real prose written for all three failure-sequence beats** - `showFailureDeath()` /
  `showFailureKorrinReaction()` / `showFailureMonroeTakeover()` are no longer placeholder. Longsight's
  kill-line deliberately drops its usual lowercase-verse register for this one moment ("It was
  accounted for. So is this.") - a genuine break from how it speaks everywhere else, not an oversight.
- **Corrected three times more (author feedback) on `showFailureDeath()` specifically:**
  1. **Both portraits now shown, not none.** The original had no portrait call at all, reasoning that
     whatever was already on screen (August's) would carry over from the interception. Author wanted
     both visible - August re-asserted as primary (`showAugustPortrait()`, not assumed carried over),
     Longsight arriving as a second person right as its line lands
     (`dialog.getVisualPanel().showSecondPerson(...)`, the same underlying call the vanilla
     `ShowSecondPerson` rulecmd wraps). Longsight has no `ImportantPeopleAPI` registration to look up
     by id the way that rulecmd expects, so `XLII_ShowLongsightVisual` was refactored to expose its
     person-building as a public static `buildPerson()` - the same synthetic-portrait construction it
     already used for its own primary-slot usage, just called directly here for the second-person
     slot instead of routed through an id lookup that wouldn't have found anything.
  2. **The death itself was made stated outright.** The original left it to be inferred from the
     *absence* of static or "anything that could plausibly be fixed" - author feedback: too unclear
     to actually read as a death. Rewrote to state it plainly, deliberately echoing the same blunt,
     unadorned reporting style `resolveFate()`'s own Execute branch uses for August's *other* possible
     death ("It is over quickly, and quietly, and nobody else is present to record how") - reinforcing
     the mirror between the two deaths instead of leaving this one ambiguous. **Superseded by point 3
     below** - the bald statement this produced ("Fleet Admiral Emil August is dead") read as weak on
     a later pass, and a follow-up attempt to fix it by naming the "Revival Protocol" mechanic
     directly broke the fictional frame outright (a UI tooltip label has no business inside prose).
  3. **Replaced the bald statement with a grounded sensory image, without naming the mechanic.**
     Grounded the kill in `XLII_MarginalAllocation`'s actual established combat signature (forced
     overload, the once-per-battle revival save it denies here) instead of inventing new lore
     machinery or stating the death outright: a single white flash on the feed, no alarm, no
     half-second to brace. The absence of the usual mercy window reads as final because it's measured
     against the ordinary combat overloads the player has already survived dozens of times, not
     because the mechanic or the death is ever named in so many words.

**All writing is now done.** August's "could kill millions" line at `XLII_interception_open` -
the last piece of unwritten/unfixed content in the whole redesign - is repointed: *"What happens here
is not dangerous because you might succeed, Commander. It is dangerous because you might not.
Whatever you leave standing, half-broken, does not simply return to what it was before you arrived.
It stops needing anyone's permission - mine included."* Beyond fixing the direction (it now warns
about the fleet fight ahead, not the raid already behind him), the last line is deliberate dramatic
irony - it foreshadows exactly what happens to August specifically if the player fails that fight
(`showFailureDeath()`). He's more right than he knows.

Still open:

- Live playtest of everything in this document - build-verified and CSV-validated only, never run
  in-game (the author has confirmed the mechanical pieces work in a real build, but the full sequence
  hasn't been played through end to end).

**Note on the confirm popup + preview at the raid launch, since it might look redundant next to the
new pre-raid confrontation: it's deliberately kept, author-confirmed non-negotiable.** Losing the
fleet fight is now a permanent failure state that triggers the sector-wide crisis - for a player who
skims past August's dialogue, a hard native Y/N popup is a much harder wall to click through by
accident than narrative text is. The confrontation and the confirm are answering different questions
("do you want to do this at all" vs. "are you sure, right now, given what this actually risks") and
both stay.

### Post-ship cleanup: August/Ancker comm-directory removal and the Korrin bark bug

Both found by the author via live playtesting after the above was believed finished - worth reading
before assuming this doc's own "done" claims are the last word.

**August and Ancker weren't actually staying removed.** `XLII_ModPlugin.onGameLoad()` calls
`XLII_Characters.initializeAllCharacters()` on every load, which re-syncs everyone's comm-directory
placement from live conditions (market ownership, reveal/rep flags) with no memory of a one-shot
removal ever happening - so the existing Execute/Hegemony removal was silently undone on the next
reload, and neither the failure branch nor Ancker's established escape were wired to remove anyone at
all. Fixed with a persistent `markGone()` on both `XLII_PersonEmilAugust` and
`XLII_PersonDanielAncker` - sets a flag their own `updatePlacement()` now checks first and respects
permanently. Also hardened both to explicitly hide the `CommDirectoryEntryAPI` (`setHidden(true)`) in
addition to `removePerson()`, since that's a demonstrably-working mechanism in Ancker's own class
already (his rep/reveal visibility toggle), not just a repeat of the same pattern.

**Debugging note - the actual root cause of "Ancker still appears," once found, wasn't a code bug at
all.** Every log check confirmed `XLII_PersonEmilAugust.markGone()` fires correctly, every time - but
all three of the author's test sessions hit the *failure* branch (`finalizeFailure()`), never the win
path. `showEscapeReveal()` - the only place `XLII_PersonDanielAncker.markGone()` was ever called -
is win-path-only, so it had simply never run. Not a bug; a scope gap: the failure branch never
addressed Ancker at all. **Fixed by author decision: `finalizeFailure()` now also calls
`XLII_PersonDanielAncker.markGone()`**, implying he's fled now that his own handler (August) is dead
and the operation that employed him is over - silent, no dedicated narration, unlike the win path's
`showEscapeReveal()` which has a whole beat built around his escape already.

**The Korrin bark bug**: every *display* gate (`isAboard()`, `KorrinIntel.isHidden()`,
`tryShowComment()`) already correctly excluded `GONE`. The actual leak was one level up -
`KorrinTopicQueue.queue()` and its three callers in `KorrinObserver` only ever checked
`state == UNMET`, written before `GONE` existed. A WORD-tier topic queued after he's gone fell
straight to an unconditional backlog-add plus a real on-screen "he wants a word" toast, implying he
was still around. Fixed at the source (`queue()`) and at every caller that kept doing pointless work
forever otherwise, using `KorrinCompanion.isGoneForever()`.

## Explicitly not decided yet / Follow-up

- **Post-audit updates landed:**
  - Spared August now also calls `XLII_PersonEmilAugust.markGone()` (so he no longer stays active as Fleet Admiral on Kori).
  - `finalizeFailure()` now unsets `XLII_OfficeSystem.ACCESS_GRANTED_FLAG`, and `XLII_CampaignPlugin` locks out Monroe's friendly organ-for-core trade on Office Takeover loss or Stellar Mirror hostility.
  - `DraconisAIOPaymentBarEvent` checks `XLII_PersonDanielAncker.GONE_FLAG` so Ancker stops appearing in colony bars after fleeing.
  - `LongsightQuestMission` now routes `MEM_FAILED` to `Stage.FAILED` (instead of `Stage.COMPLETED`) and marks Kori (not August) for `Stage.KORI_STRIKE`.
  - `XLII_kori_opt_strike_resume` provides a Kori recovery hook if the dialog between raid resolution and the Battlegroup fight is interrupted.
  - `XLII_LongsightCrisisManager.checkReveal()` and `XLII_LongsightWatchdog` now guard against busy dialogs before consuming one-shot flags.
- **Deferred separate balance pass:** `XLII_LongsightCrisisManager` spawn/grace math (`PLAYER_WINS` currently unreachable because a new bastion spawns before the 30-day clear window finishes), crisis mechanics (`setTargetFailureCooldown` unit bug, defending fleet cleanup, dormant fleets on decivilized worlds), Battlegroup balance (quality 0.9 / CP 320), and crisis epilogue/placeholder copy.
