# Korrin Companion System

Turns Elias Korrin (`XLII_elias_korrin`) into a persistent follower: an officer who can serve in the
player's fleet, a contact who can be spoken to from the intel screen at any time, and a commentator
who reacts to quest state via dialogue popups.

Status: **complete and play-tested end to end.** State machine, casual-topic conversation set,
comment popups and the backlog have all been exercised in game. Adding content is a **content job,
not an engineering one** - see [Quickstart](#quickstart-adding-content) below. See
[Where This Stands](#where-this-stands) for exactly what is proven and what is next. Code lives in
`src/levianeer/draconis/data/campaign/companion/`, with one rule command in
`src/levianeer/draconis/data/campaign/rulecmd/XLII_Korrin.java`, the topic table at
`data/config/korrin_topics.csv`, and the gift table at `data/config/korrin_gifts.csv`. Dialogue
lives in the `[KORRIN] Companion` section of `data/campaign/rules.csv`.

Existing Korrin code (character creation, Ring-Port placement, comm-directory visibility) lives in
`XLII_PersonEliasKorrin` and is not replaced by this system — the companion layer sits on top of it.
See `docs/architecture/blind-eye.md` for how he is introduced.

---

## Quickstart: Adding Content

**If you are adding a new bark, reaction, or conversation topic for Korrin, this section covers
the CSV/rules.csv wiring. You will not touch Java.** The sections below this one explain *why* the
system works this way; you only need them if something here doesn't cover your case. Korrin's
actual dialogue lines are supplied by the user, not drafted here.

Use `tools/py/csv_tool.py` for every rules.csv edit — see `.claude/skills/rules-csv/SKILL.md`.
Never hand-edit `data/campaign/rules.csv` with a text editor; the multiline quoted cells are
exactly where hand edits break the file.

### Step 0: pick a content type

| You want to... | Content type | Files touched |
|---|---|---|
| Give him a one-line ambient remark when the player docks/visits/discovers something | **Bark** | `korrin_topics.csv` only |
| Give him a question or short scene the player can answer, triggered by a place or flag | **Word/Popup topic** | `korrin_topics.csv` + `rules.csv` |
| Add player-initiated small talk to his Talk menu | **Casual topic** | `rules.csv` only |

### 1. Bark — one-liner, zero rules.csv

A bark is delivered verbatim from `korrin_topics.csv` — no dialogue block, no Java, nothing else to
write. It never plays immediately: it files to the backlog with the same nudge a word topic gets,
then plays automatically as the opening line the next time Talk is opened, with a single
"Continue." dropping into the ordinary menu. Write it as dialogue, not as a message-box line - no
`Korrin: ` speaker tag, since his portrait is already on screen by the time it plays.

```csv
korrin_market_<marketId>,,0,bark,"""Your line here.""",
```

or, for a faction-wide ambient line with no specific-market row:

```csv
korrin_faction_<factionId>,,0,bark,"""Your line here.""",
```

**The `id` is the trigger.** `KorrinObserver` fires candidates in this exact naming pattern when the
player docks, enters a system, or discovers something — no Java call needed as long as the id
matches:

| Player action | Row id to write |
|---|---|
| Docks at a market | `korrin_market_<marketId>` (falls back to `korrin_faction_<factionId>` if no market-specific row exists) |
| Enters a star system | `korrin_system_<systemId>` |
| Discovers a custom entity | `korrin_entity_<customEntityType>` |
| Surveys a planet with no market and no custom entity type | `korrin_entity_<planetId>` |

Find the exact `marketId`/`systemId`/`factionId` strings in the base game or mod's own market/system
data files — they're the same ids used everywhere else in Starsector data.

**A bark with no matching row is simply never said.** There is no generic fallback line, and there
must never be one — that's the specificity floor, and it's what keeps every bark feeling
purpose-written. Don't add a catch-all.

Add the row with `csv_tool.py add-row data/config/korrin_topics.csv --set id=... --set tier=bark
--set text='...'` or a direct `Edit` — this file has no multiline-quoting hazards like rules.csv
does.

### 2. Word/Popup topic — a question with player-picked answers

One CSV row plus a small rules.csv block. `tier` is the only difference between `word` (files
silently to his backlog, no interruption) and `popup` (a popup fires immediately) — pick `word`
unless the moment genuinely warrants interrupting the player.

**a. Row in `data/config/korrin_topics.csv`:**

```csv
<topic_id>,<Backlog menu label>,<priority int>,word,,
```

(`priority` only orders the backlog list when several are pending — pick any int higher than
existing rows if you want it to surface first.)

**b. Rules.csv block** (four rules, minimum — copy-paste and fill in the blanks; use
`csv_tool.py add-row` for each, `--after` the last existing row in `[KORRIN] Dialogue Topics`):

```
<comment_id>,XLII_KorrinComment,XLII_Korrin topicIs <topic_id>,"XLII_Korrin visual
FireAll <YourOptionsTrigger>","<His opening lines/question, in the ""quoted"" style — see
existing rows for the voice.>",,

<opt_answer_id>,<YourOptionsTrigger>,,,,10:<answer_opt_id>:<Player's answer text>,
<opt_defer_id>,<YourOptionsTrigger>,,,,100:korrin_defer:Not now.,

<answer_id>,DialogOptionSelected,$option == <answer_opt_id>,"XLII_Korrin topicDone
XLII_Korrin rep <delta>","<His reply.>",1:<close_id>:Understood.,
<close_id>,DialogOptionSelected,$option == <close_id>,DismissDialog,,,
```

Add one `<opt_answer_id>` / `<answer_id>` / `<close_id>` trio per answer you want the player to be
able to give (see `XLII_korrin_c_chicomoztoc` in rules.csv for a real two-answer example, or
`XLII_korrin_c_first_command` for a one-answer example). **Do not reuse `korrin_defer` for the close
rule** — it goes to `topicDefer`, not `topicDone`; it already exists once, globally, so just add
the option row pointing at it.

**Two rules every writer forgets — both are silent failures, not crashes:**
- Every answer branch **must** call `XLII_Korrin topicDone` (or route to `korrin_defer` for
  `topicDefer`). If neither fires before the dialog closes, the engine treats it as a decline and
  files it to the backlog anyway — content isn't lost, but it resurfaces in the wrong place and you
  won't notice locally.
- **Never `EndConversation`** to close this dialog — it's opened on the player fleet, which has no
  `PopulateOptions` rule to rebuild the menu, so the dialog just hangs open empty. Always
  `DismissDialog`.

**c. Trigger it.** If the topic id already matches the `korrin_market_*` / `korrin_faction_*` /
`korrin_system_*` / `korrin_entity_*` naming convention from Step 1, it fires automatically — no
extra work. Otherwise, either:
- set the `watch` column in `korrin_topics.csv` to a `$global.` flag that should provoke it, or
- add `XLII_Korrin queue <topic_id>` to the `script` column of whatever *existing* rules.csv rule
  fires at the quest beat you want to hang it on.

**If the topic can stop making sense once the quest moves past it, set `expire` too (added this
session).** `korrin_topics.csv` has a seventh column, `expire` — same raw-key semantics as `watch`
(see note 4 below), checked every tick alongside the watch poll
(`KorrinObserver.pollWatches()` → `KorrinTopicQueue.pruneExpired()`). Once that flag is set, the
topic is silently dropped from whichever queue (pending or backlog) it's sitting in, rather than
played as a continuity error — e.g. `korrin_nanoforge_ask` ("where would you even find one of
those?") sets `expire = $XLII_nanoforgeQuestComplete`, so if the player never opens Talk between the
job being offered and the forge actually being delivered, the question just disappears instead of
asking about an item already in Kori's hands. This is a deliberate, narrow exception to "nothing is
ever lost" (see the class doc comment on `KorrinTopicQueue`) — only use it for a topic that is
genuinely invalidated by the later state, not as a general cleanup tool. Leave `expire` empty (the
default) for everything else.

**If `watch` alone fires too early, `watch2` and `delayDays` narrow it down (added a later session).**
`watch` fires the instant its flag goes true, which is sometimes not actually the right gate: a
quest's completion flag can go true before the player has gotten around to a specific *prior*
word-tier conversation (those are picked at the player's own leisure, not forced), and a follow-on
topic written to pick up directly from that conversation can end up queued, and pickable, before
the player has ever read it. `watch2` is a second flag, same raw-key semantics as `watch`, that must
*also* be true before the topic queues — e.g. `korrin_tour_nudge` ("A bad idea") needs both
`watch = $XLII_wasteNotComplete` and `watch2 = $XLII_wasteNotAftermathAcked` (a flag set by
`korrin_waste_not_aftermath`'s own rows, alongside their existing `XLII_Korrin topicDone`, specifically
so something else can gate on "the player has actually had this conversation"). `delayDays` then
holds the topic back a further N days once both flags are satisfied, armed from the moment they
first are — a few days' pacing room so the follow-on doesn't land the instant its prerequisite does,
same self-starting-timer idiom as `XLII_CheckDaysSince` elsewhere in this mod (see
`KorrinObserver.waitedLongEnough()`). Both default to "no extra gate" (empty / `0`) for everything
else.

Only reach for a Java `KorrinTopicQueue.queue("<id>")` call if the triggering beat has no rules.csv
rule at all (i.e. it only exists in Java) — that's the one case this quickstart can't route around.

### 3. Casual topic — Talk-menu small talk

Every chain is: opener (adds the question to the Talk menu) → pick
→ answer → optional follow-up pick → answer, and **every branch ends on `1:korrin_done:Leave it
there.`**, which returns to the Talk menu (no topic ever closes the dialogue).

Minimal one-question, two-answer chain — model it on `XLII_korrin_opt_career` /
`XLII_korrin_open_career` / `XLII_korrin_n_career_who_theory` / `XLII_korrin_n_career_proud` in
rules.csv (search `csv_tool.py find data/campaign/rules.csv --contains korrin_opt_career`):

```
<opener_id>,XLII_KorrinTalkOptions,!$global.XLII_korrin_asked_<topic>,XLII_Korrin offer <ask_id> casual 100,,10:<ask_id>:<Player's opening question>,
<open_id>,DialogOptionSelected,$option == <ask_id>,FireAll <YourPickTrigger>,"<His answering line, sets up the pick.>",,

<opt_a_id>,<YourPickTrigger>,,,,10:<pick_a_id>:<Player's follow-up A>,
<opt_b_id>,<YourPickTrigger>,,,,11:<pick_b_id>:<Player's follow-up B>,

<answer_a_id>,DialogOptionSelected,$option == <pick_a_id>,"$global.XLII_korrin_asked_<topic> = true
XLII_Korrin rep <delta>",<His reply to A.>,1:korrin_done:Leave it there.,
<answer_b_id>,DialogOptionSelected,$option == <pick_b_id>,"$global.XLII_korrin_asked_<topic> = true
XLII_Korrin rep <delta>",<His reply to B.>,1:korrin_done:Leave it there.,
```

The templates above show unquoted placeholder text for readability — any real line containing a
comma, quote mark, or line break must be wrapped in `"…"` per the CSV format rules in
`.claude/skills/rules-csv/SKILL.md` (this is true for every template in this Quickstart, not just
this one). `csv_tool.py add-row --set text='...'` handles the quoting for you; only worry about it
if hand-editing.

Rules to not break:
- Gate any follow-up topic on `$global.XLII_korrin_asked_<topic>` (set once the topic is answered
  by *any* branch) — never gate on one specific branch's flag, since pick-one branching makes
  branch-specific gates unreachable for players who picked the other branch.
- Never chain a follow-up off a sibling branch, for the same reason.
- Every drawable topic needs the `XLII_Korrin offer <id> casual <weight>` script cell on its opener
  row, or the topic draw never includes it in the hand.

### After writing content

1. `python3 tools/py/csv_tool.py validate data/campaign/rules.csv` — catches ragged rows and
   duplicate ids.
2. **Never end an option or a `korrin_topics.csv` label in a trailing period.** This mod never
   quotes spoken options, so the whole file is written bare-style. `?`/`!` are fine; a lone
   closing `.` is not.
3. **Correction: only `rules.csv` genuinely hot-reloads in dev mode.** `korrin_topics.csv` does not -
   confirmed by reading `KorrinTopicQueue.getTopics()`, which caches the parsed file in a `private
   static Map<String, Topic> topics` field, populated lazily on first access and never invalidated
   anywhere in the class. A running game process reads the file at most once per launch; editing
   `korrin_topics.csv` while the game is already running (including reloading a save) has no effect
   until the process is fully quit and relaunched. This is a real, hit-in-production gap between this
   doc's prior claim and the actual code - if you're adding a `watch`, `text`, or any other
   `korrin_topics.csv` change and it doesn't show up, restart the game entirely before assuming the
   content itself is wrong. `rules.csv` changes (steps 1-3 above) do still take effect live.
4. **The `watch` column's raw-key format is normalized by `KorrinTopicQueue.isFlagSet()`.**
   `isFlagSet()` checks the declared key first and falls back to toggling a leading `$` if not found,
   so both `$XLII_*` flags and vanilla mission flags (`$gaKA_missionCompleted`, etc.) resolve
   reliably. Standardize all watch/expire/watch2 keys in `korrin_topics.csv` with a leading `$`
   and 9 columns per row.
5. **Restore the backup file if you used `csv_tool.py set` or `add-row`** — they write
   `data/campaign/rules.csv.bak`, which is a *tracked* file in this repo:
   `git checkout -- data/campaign/rules.csv.bak`.

---

## State Machine

Korrin has exactly one state at a time, persisted in his own memory under `$korrin_state`.

| State | Meaning | In `getOfficersCopy()`? | Visible at Ring-Port? | Popups fire? |
|---|---|---|---|---|
| `UNMET` | Not yet encountered | no | per Blind Eye rules | no |
| `STATIONED` | Posted at Ring-Port — his day job | no | yes | no (goes to backlog) |
| `ABOARD_OFFICER` | On the officer roster, commanding a ship | **yes** | no | yes |
| `ABOARD_RESERVE` | Travelling with the fleet, no command | no | no | yes |
| `GONE` | Permanently departed (August death / Mirror Assault) | no | **no** | no |

The "Visible at Ring-Port?" column is enforced in `XLII_PersonEliasKorrin.updatePlacement()`, which
short-circuits to hidden whenever `KorrinCompanion.isAboard() || KorrinCompanion.isGoneForever()`.
`comeAboard()`, `returnToStation()`, and `leaveForever()` all call `updatePlacement()` so the change
lands immediately; `returnToStation()` also calls `KorrinTopicQueue.deferAllPending()` so pending
popups move cleanly to the backlog. `korrin_first_command` is queued via
`KorrinCompanion.checkFirstCommand()` (polled by `KorrinCommentScript.reconcileOfficerRoster()`)
only once Korrin is actually assigned to command a ship.

**The contact entry only exists while he is aboard.** `KorrinIntel.isHidden()` derives from state, so
returning him to his post drops him off the contact list entirely — he is an ordinary Ring-Port NPC
again, and the player has to go there in person to get him back. That makes the in-person
recruitment rule the *only* route from `STATIONED` to `ABOARD_RESERVE`; do not remove it.

**Design rule: the fleet UI can never get rid of him.** Dismissing Korrin through the vanilla
officer panel moves him to `ABOARD_RESERVE` — he has left the *role*, not the fleet. That path stays
frictionless on purpose: the player dismisses him freely, with no dialogue to sit through. The only way to
send him away is the intel screen (`ABOARD_* → STATIONED`), and even that is framed as a posting
change, not a loss. He is always recoverable.

### Transitions

| From | To | Trigger |
|---|---|---|
| `UNMET` | `STATIONED` | Blind Eye Act 2 (first contact) |
| `STATIONED` | `ABOARD_RESERVE` | In person at Ring-Port (`XLII_korrin_recruit_*`) |
| `ABOARD_RESERVE` | `ABOARD_OFFICER` | Intel: "give him a command" |
| `ABOARD_OFFICER` | `ABOARD_RESERVE` | Intel: "stand him down" **or** vanilla fleet-UI dismissal |
| `ABOARD_*` | `STATIONED` | Intel only: "return to your post" |

`ABOARD_RESERVE` is a pure state flag — there is no mechanical representation of him in the fleet
UI while in reserve. The intel entry is his only surface. That is intentional: it is what makes the
intel screen the sole authority over whether he is with you.

---

## Verified API Basis

Every mechanism below was checked against `src/starfarer.api`. No reflection required.

### Talking to him from intel

`IntelUIAPI.showDialog(SectorEntityToken target, String trigger)`
(`com/fs/starfarer/api/ui/IntelUIAPI.java:14`) opens a full interaction dialog from an intel entry's
button. Vanilla precedent: `PunitiveExpeditionIntel.java:605`, `HegemonyInspectionIntel.java:536`.

The `String trigger` overload builds a `RuleBasedInteractionDialogPluginImpl` with that trigger, so
**the conversation itself lives in rules.csv** — same tooling as the existing 40 `XLII_elias_*` rules.

Pass `playerFleet` as the target. Do **not** pass `null`: `updateMemory()` dereferences
`getInteractionTarget().getMemory()` and will NPE.

### Reaching Korrin from inside a dialog

**Do not scope dialog memory through `setActivePerson`.** The obvious-looking approach is to borrow
the interaction target's active person so `$local` resolves to Korrin's memory
(`RuleBasedInteractionDialogPluginImpl.updatePersonMemory()`, lines 137-155). Vanilla only ever does
this on **market entities** (`MarketCMD.java:3090-3092`) — never on a fleet — and on the player fleet
it does not survive to the dialog. The visible symptom is `ShowPersonVisual` falling through its
`getActivePerson()` branch to `fleet.getCommander()` and rendering the **player's** portrait.
`EndConversation.java:42` also nulls the field on its own.

Everything therefore reaches Korrin through the `XLII_Korrin` rule command instead, which resolves
him from `ImportantPeopleAPI` and reads and writes his person memory directly. Two consequences to
respect when adding content:

- Show his face with `XLII_Korrin visual`, never bare `ShowPersonVisual`.
- Gate comments with `XLII_Korrin topicIs <id>`, never `$korrinTopic == <id>` — `$local` inside these
  dialogs is the player fleet's memory, not his.

### Popups

`CampaignUIAPI.showInteractionDialog(plugin, target)` returns **false** when the UI is busy
(`CampaignUIAPI.java:42`) — that is the retry primitive. Guard pattern is Nexerelin's
`DelayedDialogScreenScript` (source ships inside `ExerelinCore.jar`): an `EveryFrameScript` with
`runWhilePaused() == true` that returns early while `ui.isShowingDialog()`,
`Global.getCurrentState() == GameState.TITLE`, or `isInNewGameAdvance()`, then waits ~0.1 days
before firing. Vanilla does the same in `CampaignTutorialScript.java:189`.

### Officer add / remove

`FleetDataAPI.addOfficer(PersonAPI)` / `removeOfficer(PersonAPI)`.

Removal order matters — null the captain first, as `MarketCMD.mercLeaves()` does (line 3113):

```java
FleetMemberAPI member = playerFleet.getFleetData().getMemberWithCaptain(korrin);
if (member != null) member.setCaptain(null);
playerFleet.getFleetData().removeOfficer(korrin);
```

Because one canonical `PersonAPI` lives in `ImportantPeopleAPI`, his level, XP and skills survive
every transition automatically. Nothing needs to be serialized by hand.

**There is no listener hook for officer dismissal.** The fleet-screen button calls `removeOfficer`
directly from obfuscated UI code — `FleetEventListener` and friends do not cover it. Polling
`getOfficersCopy()` each tick is the only detection route. Under this design that poll drives a
*wanted* transition (`ABOARD_OFFICER → ABOARD_RESERVE`) rather than repairing a desync, and it is a
natural place to queue a reaction topic.

**Do not use `Misc.setMercenary`.** Mercenaries get the vanilla contract-expiry "I'm leaving" dialog
forced on them at markets (`MarketCMD.checkMercsLeaving()`), which would fight the narrative and
could remove him outside the intel screen. A plain officer draws a normal salary and never quits.

Optional: `fleet.getCommander().getStats().getOfficerNumber()` (read by `Misc.getMaxOfficers`,
`Misc.java:5218`) is a `MutableStat` — add a `+1` flat modifier while he is `ABOARD_OFFICER` if he
should not consume a roster slot. Remove it on every other transition.

### Reputation

`SectorAPI.adjustPlayerReputation(action, PersonAPI)` (`SectorAPI.java:222`) and
`person.getRelToPlayer()` — personal rep is native, no custom track needed.
`TooltipMakerAPI.addRelationshipBar(person, width, pad)` renders the bar in the intel panel for free
(as `ContactIntel` does). Gate dialogue on it with a rulecmd modelled on `XLII_CheckAdmiralRep`.

### Intel placement

`getIntelTags()` returning `Tags.INTEL_CONTACTS` files him under Contacts
(`ContactIntel.java:734`). Note vanilla `ContactIntel` has **no** talk button — remote conversation
is a genuinely new affordance, not an override of existing behaviour.

---

## Components

### `KorrinCompanion.java`

Static facade and single entry point for all state mutation — follows the `XLII_Characters`
convention. Owns the state machine, the officer add/remove sequence, comm-directory placement, and
the officer-cap modifier. Every transition method is idempotent.

### `KorrinIntel.java`

`BaseIntelPlugin` tagged `INTEL_CONTACTS`. Created once, **never ends** — so it is `addScript` with
no `endAfterDelay`, and the expiry-leak concern in `docs/architecture/intel.md` does not apply as long
as it is never ended. Still override `notifyEnded()` to remove the script, for consistency.

`createSmallDescription` follows the vanilla `ContactIntel` layout: portrait and Draconis crest side
by side, then two half-width relationship bars beneath them - **his personal standing under the
portrait, the faction's under the crest** - using the same indent and `setYAlignOffset` /
`setXAlignOffset` positioning vanilla uses to seat the second bar beside the first. Below that sits
the posting line, the backlog count, and state-dependent buttons:

| Button | Shown when | Action |
|---|---|---|
| Talk | aboard, either state | `ui.showDialog(playerFleet, "XLII_KorrinTalk")` |
| Give a command | `ABOARD_RESERVE` | → `ABOARD_OFFICER` |
| Stand down | `ABOARD_OFFICER` | → `ABOARD_RESERVE` |
| Return to post | `ABOARD_*` | → `STATIONED`, and the entry hides itself |
| Mute / Unmute his alerts | always | Toggles `$korrin_muted` (`KorrinRateLimit.isMuted()`): no nudge messages, and popup topics are filed to the backlog instead of opening a dialog. Nothing is dropped. Unset reads as muted until he is first seen aboard, so a player who never recruits him gets no "has left word" messages. |

A transition that hides the entry calls `ui.recreateIntelUI()` rather than `updateUIForItem()`, so
it drops out of the list instead of redrawing as a blank panel.

Backlog count surfaces here too (see below).


### `KorrinStrings.java`

Intel-panel and campaign-message text, per the `AIOStrings` / `FafnirAccessStrings` convention.
Conversation text does **not** go here — it belongs in rules.csv.

### `KorrinTopicQueue.java`

The content spine. Two lists in Korrin's memory:

- **`pending`** — queued for a popup
- **`backlog`** — popup was declined, a word/bark topic is waiting, or he was not aboard to give a
  word/popup; surfaces as "You wanted to talk?". Word and popup topics sit here as pickable options.
  A bark sits here too but is never one - see `XLII_Korrin barkIntro` and `peekBarkBacklog()` - it
  plays automatically as the next Talk dialogue's opening line instead.

Any system calls `KorrinTopicQueue.queue("blind_eye_ringport_taken")`. Routing is by tier first, and
then by where he is:

| Tier | Aboard | Stationed |
|---|---|---|
| `bark` | `backlog` (never a pickable option) + "would like a word" nudge | **dropped** |
| `word` | `backlog` + "would like a word when you have a minute" | `backlog` + "has left word for you" |
| `popup` | `pending` | `backlog` + "has left word for you" |

The state split is diegetic as well as convenient: a man posted to a station does not call you
mid-flight, he leaves word. Nothing queued is ever lost — declining a popup only changes *where* the
content is read.

**Barks are still a deliberate exception, just a smaller one now.** A bark is a remark made in the
moment; if he was not there, there is nothing for him to tell you later, so it is dropped rather
than filed when he is not aboard. When he is aboard it is filed like a word topic, but it is
consumed automatically - never a choice the player makes from a list. Barks are also not
deduplicated here — whether an observation is worth making at all is the caller's decision, which
puts that judgement in the observer layer where the state being observed actually lives.

### `KorrinCommentScript.java`

`EveryFrameScript`, `runWhilePaused() == true`. Each tick:

1. Reconcile: if state is `ABOARD_OFFICER` but he is absent from `getOfficersCopy()`, move to
   `ABOARD_RESERVE` and drop the officer-cap modifier. Deliberately silent: dismissal through the
   fleet screen produces a one-line notice that he is still aboard, and no comment popup.
3. If guards pass and a cooldown has elapsed, pop the highest-priority `pending` topic, set it as
   the current topic, and fire `XLII_KorrinComment`.

The cooldown matters: several quest flags flipping on one frame must not stack popups.

### `KorrinRateLimit.java`

How often he may speak, per tier, configured under `korrinReactions` in settings.json.

| Tier | Default | Limits what |
|---|---|---|
| `bark` | 5 days | whether the remark is filed at all |
| `word` | 0 days (off) | **the nudge message only** - filing is never limited |
| `popup` | 2 days | delivery, via `KorrinCommentScript`'s existing cooldown |

**A suppressed bark is dropped, not deferred** - the same rule barks already follow when he is not
aboard. Nothing is lost by it: `queue()` reports false, so `KorrinObserver` does not record the
topic as fired, and the same observation is offered again the next time the player docks somewhere
it applies. The limiter spaces content out rather than deleting it, which is what makes a generous
cooldown safe to set.

**The word tier limits the message, never the filing.** The backlog and the panel count are always
correct whatever the cooldown says.

**It defaults to off, and the mechanism is kept only as a knob.** It shipped at 2 days on the
reasoning that six filings in an afternoon should not be six message-box lines. That did not
survive play: the specificity floor already makes filings rare - two content-bearing markets inside
two days is close to the worst case - so the cooldown almost never fired except when two topics
landed close together, which is exactly when the player is most likely to miss one. The panel count
was right and nothing told anybody to go and look at it. The message box is the only push signal
this tier has, so it now always fires. **`bark` is the cooldown carrying the anti-spam job**, and it
has to, because a suppressed bark is genuinely gone.

Timestamps live in Korrin's memory (`$korrin_last_bark`, `$korrin_last_nudge`), so the limit
survives a save and cannot be reset by reloading.

### `KorrinLeaveTriggers.java` / `data/config/korrin_leave_triggers.csv`

Data-driven replacement for one-off "force Korrin to leave" calls. Columns: `id, watch, action,
message`. `watch` uses the same raw-key semantics as `korrin_topics.csv`'s own `watch` column (see
the quickstart's step 4 above - check how the flag is actually set before picking `$flag` vs
`flag`). `action` is `station` (→ `KorrinCompanion.returnToStation()`, reversible) or `forever`
(→ `KorrinCompanion.leaveForever()`, terminal) - an unknown or missing value falls back to
`station`, the safe one, so a typo never silently costs the player their companion for good.
`message` is an optional campaign-message line shown in highlight color when the trigger fires;
leave it blank for a silent transition.

Polled from `KorrinCommentScript`'s existing tick, right alongside
`KorrinObserver.pollWatches()`/`pollNearbyPlanets()`. A trigger only fires while Korrin is actually
aboard - `leaveForever()`/`returnToStation()` are no-ops otherwise, and a "he leaves in grief"
message makes no sense for a Korrin who was never there - and is deliberately **not** marked fired
in that case, so it is re-checked and still fires later if he comes aboard while the flag is still
set. Once fired, each trigger id is recorded (one-shot) the same way `KorrinObserver` records fired
topic ids.

An optional `topic` column names a korrin_topics.csv id to raise *before* acting - for a trigger
that deserves its own scene rather than just a toast. The action does not fire the instant the
watch flag goes true: the topic is queued first, and the trigger waits (re-checked every tick)
until it is no longer pending or backlogged - i.e. the player has actually read it - before
performing the leave action and marking the trigger fired. Without this, `forever` firing
immediately would lock `GONE` before the popup it just raised could ever be shown or read from the
backlog, stranding it unreachably in his backlog forever. Declining the popup defers it to the
backlog as usual, which also defers the departure itself - he doesn't truly leave until the player
hears him out. Leave `topic` blank for a silent transition (`korrin_august_death`'s shape: the
reaction already lives in a bespoke dialog elsewhere).

**The Uplink to God failure call is converted onto this registry.** `eliasStayed` is a local dialog
variable, not a standing flag, so `XLII_KoriStrike.finalizeFailure()` sets a new derived flag,
`MEM_KORRIN_WITNESSED_AUGUST_DEATH` (`$XLII_korrinWitnessedAugustDeath`), only when `eliasStayed` is
true *and* the fight was lost - the exact AND `leaveForever()` needs, collapsed into one flag at the
one place in Java that knows both facts. The `korrin_august_death` row in
`korrin_leave_triggers.csv` watches that flag with `action=forever` and no `message` - the departure
is already fully narrated in `showFailureKorrinReaction()`'s dialog text, so a toast on top of it
would be redundant. One behavioral change from the direct call it replaces: the transition now lands
on `KorrinCommentScript`'s next tick rather than synchronously inside `finalizeFailure()` - invisible
in practice, since the dialog is dismissing in the same beat either way.

**Second row: the Stellar Mirror assault.** `korrin_mirror_assault` watches
`$XLII_mirrorAssaultHostileDeclared` (`XLII_MirrorAssault.MEM_HOSTILE_DECLARED`, set the instant the
player commits to destroying the first array and Draconis flips hostile), `action=forever`,
`topic=korrin_mirror_assault_reaction`. `KorrinLeaveTriggers` queues leave-trigger topics via
`KorrinTopicQueue.queueForcedPopup()` (bypassing mute, and `KorrinCommentScript.tryShowComment()`
checks `KorrinLeaveTriggers.isLeaveTopic()` so mute never defers it), and `korrin_mirror_assault_reaction`
has no `korrin_defer` option — so muting or deferring cannot be used to keep Korrin indefinitely.
The topic prose is fully written in `rules.csv` (`XLII_korrin_c_mirror_assault`).

### `KorrinObserver.java`

Watches the base game so vanilla can provoke him. Transient listener
(`ColonyInteractionListener`, `CurrentLocationChangedListener`, `DiscoverEntityListener`,
`SurveyPlanetListener`), re-registered each game load from `XLII_ModPlugin`, plus two polls driven
from `KorrinCommentScript`'s existing tick: the `watch` column, and planet proximity.

**It decides whether, never what.** Each callback resolves a situation into candidate topic ids and
hands them to `consider()`, which queues the first candidate that someone has actually written:

| Event | Candidates, most specific first |
|---|---|
| Docked at a market | `korrin_market_<marketId>`, `korrin_faction_<factionId>` |
| Entered a star system | `korrin_system_<systemId>` |
| Discovered an entity | `korrin_entity_<customEntityType>` |
| Surveyed a planet | `korrin_entity_<planetId>` |
| Player fleet came within range of a planet | `korrin_entity_<planetId>` |
| A watched memory flag went true | that row's own id |

**`reportPlayerSurveyedPlanet` does not cover Fafnir's own outer worlds.** Tiamat, Nidhogg,
Jormungandr and Hel sit in Draconis' home system, and the game already treats them as surveyed -
there is no in-fiction "unsurveyed" state for a world your own faction has held for cycles, so the
player never performs the survey action that would raise the listener. Found by play-test: all
four bark rows had a written row in `korrin_topics.csv` and a working `consider()` path, and none
of them ever fired. `pollNearbyPlanets()` is the actual route in for these bodies - it iterates
every planet in the player's current system each tick (cheap: the specificity floor in `consider()`
means a planet with no row costs one distance check and nothing else) and fires the moment the
player fleet comes within `planet.getRadius() + 500` su. `reportPlayerSurveyedPlanet` is left in for
any future content on a planet the player would genuinely have to survey - elsewhere in the sector,
not in Fafnir.

**A candidate with no row in the table is skipped, and that is the specificity floor.** He remarks
on what has a particular line waiting and stays silent everywhere else. There is no generic
fallback and there must never be one — a canned line poisons every specific line near it. The happy
consequence is that adding a reaction is a data edit: nothing in Java knows which markets or systems
have content.

`consider()` stops at the first *written* candidate whether or not it fired, so a faction line never
stands in for a market line the player simply was not aboard to hear.

Everything is **one-shot**: fired ids are recorded in `$korrin_fired` and never re-offered.

### `data/config/korrin_topics.csv`

Columns: `id, label, priority, tier, text, watch`. Loaded via `getMergedSpreadsheetDataForMod` so the table
is extensible by other mods.

`tier` is the delivery channel — `bark`, `word` or `popup` — and is the knob that decides how much of
the player's attention the topic is allowed to take. An unknown or missing tier falls back to
`popup`, which is the loud one, so a typo is visible rather than silent. `text` carries the bark line
itself and is empty for the other two tiers, whose lines live in rules.csv.

`watch` names a memory flag that should provoke the topic when it goes true — the route vanilla
quests take, since they have no listener. `pollWatches()` checks sector memory first, then the
player person's memory (some vanilla quests, e.g. Sword of Eventide, write branch flags to the
latter instead). Only declared flags are read; do not widen that into a scan of either memory map.

This registry exists for exactly one reason: the backlog menu needs a human-readable label per topic
*before* the conversation opens. Everything else stays in rules.csv.

### `KorrinGiftRegistry.java` / `data/config/korrin_gifts.csv`

A separate, simpler registry for one-time personal gifts, following the same
`getMergedSpreadsheetDataForMod` pattern as `korrin_topics.csv` for the same reason: another mod
can register a giftable item without touching Java. Columns: `id, itemId, itemType, quantity,
label, priority`.

`itemType` is `commodity` (default if blank - `CargoAPI.getCommodityQuantity`/`removeCommodity`;
Volturnian Lobster, Survey Data I-V) or `special` (a stack-based special item, checked by summing
matching `CargoStackAPI.getSpecialDataIfSpecial()` stacks and removed via
`CargoAPI.CargoItemType.SPECIAL` - the same route `XLII_NanoforgeExchange` uses for the Pristine
Nanoforge. Topographic Data, the highest-value gift, is the one `special` row so far). Each row maps
to a one-shot reaction. Given-once state lives on sector memory as `$XLII_korrin_gifted_<id>`
(`$global.` in rules.csv), the same naming convention every other one-shot flag in this system uses.
There is no un-give.

"Give him something." (`XLII_korrin_opt_gift`, order 89, directly above "Ask him about something
else." at 90) is a fixed row gated on `XLII_Korrin hasGiftable`, **not** part of the weighted topic
draw — gift availability is cargo state, not narrative pacing, so it never calls `KorrinTalkMenu.offer`
and never competes with casual/reaction content for the menu's budget. Picking it fires
`XLII_KorrinGiftOptions`, populated by `XLII_KorrinOptions gifts` (one option per eligible, ungiven
gift, ordinary option colour — this is the player's initiative, not something Korrin raised, so it
does not use the backlog's highlight yellow) plus a "Never mind." row reusing the shared
`korrin_topic_back` handler. Each gift's own banter is a normal `DialogOptionSelected` block matching
`$option == <giftId>` directly - no generic dispatcher needed, since the gift set is small and fixed
rather than open-ended like backlog topics are.

**Each gift scene runs two exchanges, not one** - opener/pick/react/pick/react - since a gift is a
one-off, special-item event and warrants more depth than the ordinary casual topic's single pick.
Worked example: `korrin_gift_lobster` in rules.csv. Three level-1 branches (2-3 options) each give a
short reaction and converge on one shared level-2 trigger (`XLII_KorrinGLobsterFollowup` for Lobster)
rather than each growing its own second level - same "never gate a follow-up on one branch" discipline
Casual Topics uses, just applied to converging mid-scene instead of gating a later topic.

### `rulecmd/XLII_Korrin.java`

The whole rules.csv surface, mode-dispatched in one command rather than split across eight
one-line classes — so adding content means editing rules.csv, not writing Java.

| Column | Usage | Effect |
|---|---|---|
| conditions | `XLII_Korrin state STATIONED` | true if in the named state |
| conditions | `XLII_Korrin aboard` | true in either aboard state |
| conditions | `XLII_Korrin hasBacklog` | true if he has undelivered comments |
| conditions | `XLII_Korrin hasPendingBark` | true if a bark is waiting to open the next Talk dialog |
| conditions | `XLII_Korrin isTopicOption` | true if `$option` is a known topic id |
| conditions | `XLII_Korrin topicIs <id>` | true if that comment is the one being played |
| script | `XLII_Korrin meet` | UNMET → STATIONED |
| script | `XLII_Korrin comeAboard` | STATIONED → ABOARD_RESERVE |
| script | `XLII_Korrin takeCommand` | ABOARD_RESERVE → ABOARD_OFFICER |
| script | `XLII_Korrin standDown` | ABOARD_OFFICER → ABOARD_RESERVE |
| script | `XLII_Korrin returnToStation` | ABOARD_* → STATIONED |
| script | `XLII_Korrin queue <topicId>` | queue a comment |
| script | `XLII_KorrinOptions backlog` | add one option per backlogged topic |
| script | `XLII_Korrin openTopic` | set `$korrinTopic` from the selected `$option` |
| script | `XLII_Korrin topicDone` | mark `$korrinTopic` delivered |
| script | `XLII_Korrin topicDefer` | move the current comment to the backlog |
| script | `XLII_Korrin visual` | show Korrin's portrait |
| script | `XLII_Korrin barkIntro` | write the pending bark's text straight into the dialog's text panel, mark it delivered |
| script | `XLII_Korrin rep <delta>` | adjust his personal rep with the player (-1..1 scale) |
| conditions | `XLII_Korrin repAtLeast <level>` | true if his rep is at or above that `RepLevel` |
| script | `XLII_Korrin offer <optId> <class> <weight>` | register this topic as drawable |
| script | `XLII_Korrin menu` | build the Talk menu: fire the options trigger, then prune |
| script | `XLII_Korrin reroll` | discard the current hand and turn the page |
| conditions | `XLII_Korrin hasGiftable` | true if any registered gift (`KorrinGiftRegistry`) is in cargo and not yet given |
| script | `XLII_Korrin giveGift <giftId>` | remove the gift's item from cargo, mark it given |
| script | `XLII_KorrinOptions gifts` | add one option per eligible, ungiven gift - the picker opened by "Give him something." |
| script | `XLII_KorrinOptions archiveHint` | add the fixed, highlighted "Ask about the tooling marks" option (see Kori Archive Infiltration in `docs/architecture/longsight.md`) |
| script | `XLII_KorrinOptions koriInfiltration` | add the fixed, highlighted Kori-market infiltration-launch option (same doc) |

**Never write `FireAll XLII_KorrinTalkOptions`.** Use `XLII_Korrin menu`, which fires the trigger and
then runs the draw. Firing the trigger alone renders the whole unpruned menu. A topic row without an
`offer` cell is never pruned and always shows — the right default, since forgetting it is loud the
first time the menu is opened. Exit and filler rows deliberately have none.

Option-adding modes live in a **separate command class**, `XLII_KorrinOptions`. That split is
load-bearing, not tidiness: `doesCommandAddOptions()` takes no parameters, so declaring true for one
mode declares it for every mode on the class, and the engine then runs all of them twice. Keep
`XLII_Korrin` free of anything that adds an option.

Backlog options are drawn in `Misc.getHighlightColor()` - the yellow the game uses to mark a bar
entry the player should not walk past. Standing casual topics keep the ordinary option colour, so
something he raised himself is visually distinct from small talk that is always on the menu. A bark
sits in the backlog too, but `XLII_KorrinOptions.addBacklogOptions` filters it out by tier - it is
never a pickable option, only ever consumed automatically by `XLII_Korrin barkIntro`.

**The two Kori-infiltration options (`archiveHint`, `koriInfiltration`) are highlighted the same
way, but not via the topic draw - they add themselves pre-colored at add-time, same mechanism as
`addBacklogOptions`.** This was a real, confirmed-in-play fix, not a stylistic choice: the first
version used a plain `options`-column entry plus a same-row `SetOptionColor ... highlight` script
call (the pattern vanilla itself uses for `SetOptionColor <id> gray` dev options everywhere in its
own rules.csv), which did not actually render highlighted on Korrin's own Talk dialog after a full
game restart. Root cause unconfirmed - possibly related to this dialog being fleet-backed rather
than market/person-backed, see "Reaching Korrin from inside a dialog" above for this dialog's other
API quirks - but the fix is solid either way: **if a rules.csv row needs a highlighted option on
Korrin's Talk dialog, add it via a `XLII_KorrinOptions` mode that calls `addOption(text, id,
Misc.getHighlightColor(), null)` directly, not via a declarative `options` column plus
`SetOptionColor`.**

`XLII_KorrinOptions backlog` participates in the engine's option sort-order merge — it overrides
`doesCommandAddOptions()` and `getOptionOrder()`, the way vanilla's `AddOption` does. Backlog
entries land at order 1, so keep standing menu entries above that. It still executes twice, so each
`addOption` is guarded by `hasOption(id)`.

### rules.csv layout

All dialogue sits in the `[KORRIN] Companion` section of `data/campaign/rules.csv` (between
`[FAFNIR LORE]` and `[BLIND EYE]`), including `XLII_korrin_recruit_opt`, which hangs off the Blind
Eye Act 3 trigger `XLII_EliasContactOptions`. Triggers do not care about file position, and keeping
the companion content together beats scattering it through the questline.

| Nested section | Covers |
|---|---|
| `[KORRIN] Recruitment` | In-person Ring-Port conversation, `STATIONED` → `ABOARD_RESERVE` |
| `[KORRIN] Companion Conversation` | `XLII_KorrinTalk` menu, backlog listing, topic dispatch |
| `[KORRIN] Dialogue Topics` | One block per topic on the `XLII_KorrinComment` trigger |
| `[KORRIN] Casual Topics` | Player-initiated standing topics on the Talk menu (see below), plus the gift system - it lives here rather than in its own section because `XLII_korrin_opt_gift` and `XLII_korrin_talk_opt_flip` (the fixed order-90 row it sits above) were already anchored at the end of this section before gifts existed |
| `[KORRIN] Dev Testing` | Dev-only rep menu (`>> (dev) adjust reputation`) and sector-tour skip button, both gated on `$global.isDevMode` |

`XLII_korrin_topic_open` is the catch-all that turns a backlog option into a played comment. It
carries `score:500` because it matches on `XLII_Korrin isTopicOption` rather than a literal
`$option ==`, and would otherwise tie with every ordinary option rule in the file.

---

## Where This Stands

### Working and play-tested

- All four states and every transition between them, including the officer-slot modifier.
- Re-recruitment in person at Ring-Port (`XLII_korrin_recruit_*`), and the contact entry hiding
  itself the moment he goes back to his post.
- The Talk conversation off the intel screen, with his portrait rendering correctly.
- Dismissal through the vanilla fleet screen, reconciled by polling and left deliberately silent.
- **The topic draw** — the menu holds its budget, the hand is stable across backing out of a topic
  and fresh on reopening, and the flip turns over the drawn band while leaving pinned entries and
  the backlog put. Reputation deltas apply at the value written in the cell.
- **The delivery ladder** — word topics file to the backlog with the nudge and no popup; backlog
  options draw in the highlight yellow. Barks now file to the backlog the same way and play back as
  the Talk dialogue's opening line (`XLII_Korrin barkIntro`, `XLII_korrin_talk_bark_intro` in
  rules.csv) - verified in play at Vorium. The message-box path (`KorrinBark`) it replaced was
  play-tested and has been removed. **First version shipped broken**: it wrote the bark text into a
  memory variable and left the rules.csv row's `text` cell as a bare `$variable` reference, on the
  assumption that token substitution works for arbitrary memory keys - it does not, only for
  engine-known tokens (`$playerName` and its kind). The dialogue showed the literal string
  `$korrinBarkText`. Fixed by having `barkIntro` write straight into the dialog's text panel via
  `dialog.getTextPanel().addParagraph(...)`, the same way `XLII_Korrin visual` writes the portrait
  directly rather than through a rules.csv cell - the row's `text` column is now deliberately blank.
- **The observer layer** — market, system-entry and entity-discovery reactions all fire, once each,
  from the base game.
- **Rate limiting** — bark, nudge and popup cooldowns hold.

### Proven in game

The comment pipeline now has exactly one topic. `korrin_first_command` is queued the first time
Korrin is given a command, which makes it easy to trigger on demand: stand him down, give him a
command again on a fresh save, or just recruit and appoint him.

One defect was found by inspection and fixed while writing it: `tryShowComment` set
`$korrinTopic` before checking whether `showInteractionDialog` actually opened. On a refusal the
topic stayed set, which would make `XLII_Korrin topicIs` true inside unrelated dialogs and let a
comment fire off the back of the Talk menu. It now clears on refusal and retries on a later tick.

All of it now runs: the popup and its `showInteractionDialog` guards, the settle delay and
cooldown, the decline path into the backlog, `XLII_Korrin backlogOptions` sort-order merging, and
the `resolveClosedPopup` safety net.

### Everything else, now built

- **Reputation.** `XLII_Korrin rep <delta>` and `XLII_Korrin repAtLeast <level>` are live, and the
  casual-topic set uses both. Losses are floored at `NEUTRAL` deliberately - he goes professional,
  never hostile. Recruitment grants no rep - he comes aboard at whatever standing conversation has
  already earned, starting at `NEUTRAL`. (An earlier version granted `+0.1` on recruitment, which
  put him past `FAVORABLE`'s 0.09 floor immediately and made that gate meaningless; removed for that
  reason - see `korrin_ask_michal` in Casual Topics, gated at `WELCOMING` for the same reason.)
- **Dev-only rep menu, for testing.** Surfaced as `>> (dev) adjust reputation` at the bottom of the
  Talk menu (`[KORRIN] Dev Testing` in rules.csv, ids `XLII_korrin_dev_*`), gated on `$global.isDevMode` -
  the same convention vanilla uses for its own dev-only options (e.g. `lkeDevMazMenuOption` in the
  base game's rules.csv). Two options, Increase and Decrease, each just call the ordinary
  `XLII_Korrin rep 0.1` / `XLII_Korrin rep -0.1` - no separate dev-only code path, so it clamps at
  `NEUTRAL`/`COOPERATIVE` the same way a real conversation would. Picking one loops back into the
  same submenu (`FireAll XLII_KorrinDevOptions`) rather than returning to the Talk menu, so repeated
  clicks don't mean re-opening the menu each time. Colored `122,122,122` (`SetOptionColor <id>
  "122,122,122,255"`) rather than the vanilla `gray` token, to read as this mod's own dev convention
  rather than borrowing the base game's. Reaching for this over manually playing every conversation
  is expected - COOPERATIVE (needed by the `stay` topic, among other things) takes over a dozen
  conversations to earn legitimately.
- **Comment content.** Seventeen topics: `korrin_first_command` (queued from
  `KorrinCompanion.takeCommand()`), the Domain opener, and the Hegemony, Tri-Tachyon and League
  threads, all reached through `KorrinObserver`. More is a content job - three edits, per
  [Adding Content](#adding-content).
- **Officer crest.** `KorrinIntel.crestForState()` returns `XLII_korrin_crest_green`, `_red` or
  `_white`, registered under `graphics.misc` in `data/config/settings.json`. It splits on the same
  three situations as `postingText()`: green while he is helming a ship, red while he holds a
  commission with no hull under him, white while he is idle and not an acting officer. It is still
  never `korrin.getFaction()`, which follows him onto the player's roster.
- ~~**Intel panel styling.**~~ **Done.** Vanilla `ContactIntel` layout, two relationship bars, and a
  posting line that cycles (below).
- **The Michal personal quest.** Built and play-tested end to end. Setup lives in the Ring-Port
  "liked any of them?" branch (`XLII_korrin_n_ringport_liked`), gated separately from the general
  `asked_ringport` flag via `$global.XLII_korrin_heard_michal` - a deliberate exception to the usual
  "gate on the topic having been answered, not one branch" rule, because Michal himself is only ever
  named in that one branch and a gate on the general flag let the quest offer appear with no
  antecedent. The offer (`korrin_ask_michal`, Casual Topics) is gated at `WELCOMING`, not
  `FAVORABLE` - see the reputation note above for why `FAVORABLE` doesn't gate anything on its own
  anymore. Resolution (`korrin_michal_trace`, a `word` topic) branches on the existing
  `$global.XLII_raidCostly` flag from Blind Eye with no new state: records survived if the raid was
  clean, burned if it was costly. An epilogue casual topic (`korrin_michal_epilogue`) closes the
  thread once. Superseded content: an earlier version of the Ring-Port "liked" branch named a
  different, unresolvable character (Vess); cut entirely rather than reskinned, since Michal's setup
  (a fellow records clerk who altered a file, not a supervisor who covered absences) and his
  resolvability are both load-bearing to the quest that replaced it.
- **The gift system.** Built and play-tested end to end - Volturnian Lobster, Class I-V Survey Data,
  and Topographic Data, seven scenes total. `KorrinGiftRegistry` (`data/config/korrin_gifts.csv`,
  merged-spreadsheet loaded like `korrin_topics.csv` for the same cross-mod reason) supports both
  plain commodities and stack-based special items (`itemType` column) - the latter needed for
  Topographic Data, checked and removed the same way `XLII_NanoforgeExchange` handles the Pristine
  Nanoforge. "Give him something." (`XLII_korrin_opt_gift`, order 89) is a fixed row outside the
  topic draw, gated purely on `XLII_Korrin hasGiftable`. **One bug found in play and fixed**: the
  4-arg `OptionPanelAPI.addOption(text, data, Color, tooltip)` overload does not null-check its Color
  argument and throws an NPE if passed `null` - unlike every other call site in this codebase, which
  always pass a real Color. Fixed by using the 2-arg overload for gift options instead of trying to
  find the "correct" default Color constant. Each gift scene runs two exchanges (opener/pick/react/
  pick/react, converging to one shared level-2 trigger) rather than the ordinary casual topic's one,
  per user direction that a one-off special-item gift warrants more depth - see the
  `KorrinGiftRegistry.java` component section above for the full convention. **Content note**: no
  scene ever has Korrin read the item's proper name aloud (`"Class II."`, `"Topographic Data."`) -
  found to read as silly in testing and rewritten to react to what the item observably is instead,
  grounded in the item's real in-game description where one exists (Volturnian Lobster's live-packed/
  Volturn-origin flavor from base-game rules.csv; Topographic Data's Domain Explorarium/TriPad
  description from `special_items.csv`). Survey Data has no vanilla flavor text to ground in, so its
  five scenes escalate through implied acquisition effort/danger instead, tier by tier.

### The topic draw — built, one step outstanding

The topic draw caps the Talk menu at a fixed size once the topic set outgrows it, using a weighted
draw and a pity floor so nothing becomes unreachable. **Built and play-tested**: `KorrinTopicDraw`
(pure selection logic), the `offer` / `menu` / `reroll` modes on `XLII_Korrin`, the `korrinTalk`
settings block, and pressure persistence. `XLII_Korrin menu` replaces `FireAll
XLII_KorrinTalkOptions` at every call site, and each drawable casual topic carries an `offer <id>
casual <weight>` script cell. It holds five content classes: `arc`, `reaction`, `offer`, `casual`,
`world`.

Backlog entries (queued word/popup topics) are routed through the same pruning pass too, capped at
2 of the 3 budget slots as `reaction`-class candidates — `XLII_KorrinOptions.addBacklogOptions`
registers each one with `KorrinTalkMenu.offer(id, "reaction", ...)` alongside adding its option.

### Suggested next step

**The engineering is finished and play-tested**, including the bark-as-Talk-intro path
(`XLII_Korrin barkIntro`) - verified at Vorium after a fix (see Working and play-tested, above:
the first version left a bare `$variable` in the rules.csv text cell, which does not substitute
arbitrary memory keys), the Michal personal quest, and the gift system. What is left is one content
thread within this original four-thread scope (Domain-era tech, below), plus a separate,
newer content thread reacting to vanilla base-game story missions.

**Reactions to vanilla base-game story missions.** The Galatia Academy arc is fully written and
play-tested (four topics: `korrin_ga_archive`, `korrin_ga_ziggurat`, `korrin_ga_loke` - branches on
`$global.murderedCloneLoke` - and `korrin_ga_baird_betrayal`). `korrin_sdtu_macario` (Sword of
Eventide) is written but not yet play-tested. Remaining planned: the Bornanew arc (`lke` + `bffi`,
two sequenced topics), then the rest of Sword of Eventide and A New Hope. Verify any new
`_missionCompleted` flag against the decompiled Java mission class, not just a rules.csv grep,
before gating new content on it.

Six reaction threads exist:

1. **Hegemony** - written and verified in play. Four `word` topics on Hegemony markets
   (`korrin_market_chicomoztoc`, `korrin_market_jangala`, `korrin_market_ragnar_complex`,
   `korrin_market_coatl`), plus `korrin_faction_hegemony` as the ambient bark.
2. **Tri-Tachyon** - written and verified in play. Four `word` topics
   (`korrin_market_culann`, `korrin_market_eochu_bres`, `korrin_market_tibicena`,
   `korrin_market_port_tse`), plus `korrin_faction_tritachyon` as the ambient bark.
3. **Persean League** - written and verified in play. Four barks
   (`korrin_faction_persean`, `korrin_market_kazeron`, `korrin_market_mazalot`,
   `korrin_market_fikenhild`) and one `word` topic, `korrin_market_mairaath`.
4. **Domain-era tech** - an arc, the one still outstanding. `korrin_entity_derelict_survey_ship`
   (opening beat) is written. Scoped, not yet written: three more beats on real vanilla entity
   types (`Entities.DERELICT_SURVEY_PROBE/MOTHERSHIP/GATEHAULER`) -
   `korrin_entity_derelict_probe`, `korrin_entity_derelict_mothership`,
   `korrin_entity_derelict_gatehauler`. Deliberately excludes `coronal_tap` (also a vanilla entity
   type, a passive energy siphon) to avoid implying an unrelated lore connection.
5. **Fafnir itself** - docking reactions at Athebyne and Kori
   (`korrin_market_athebyne_market`, `korrin_market_kori_market`) as `word` topics, and a bark at
   Vorium (`korrin_market_vorium_market`), all verified in play. An Itoron docking reaction
   (`korrin_market_itoron_market`) was written and then cut (kept as a standing casual topic
   instead, `XLII_korrin_opt_itoron`). Four barks on the uninhabited outer bodies
   (`korrin_entity_tiamat`, `korrin_entity_nidhogg`, `korrin_entity_jormungandr`,
   `korrin_entity_hel`) needed `KorrinObserver.pollNearbyPlanets()` (a proximity poll alongside
   `pollWatches()` in `KorrinCommentScript`), since `reportPlayerSurveyedPlanet` never fires for
   Draconis' own home worlds - fixed and verified in play. Ring-Port, Ladon and Vritra are out of
   scope (Ring-Port already has its own content; Ladon/Vritra have no planet token or market to
   hang a trigger on).
6. **AIO crisis system** - a two-beat arc reacting to the AIO tracker mechanic (see
   `docs/architecture/aio-crisis.md`). Written, not yet play-tested.
   - **Beat 1 - `korrin_aio_ancker`** (`word`, priority 32). Fires when the Office's payment deal is
     first offered in `DraconisAIOPaymentBarEvent`, regardless of what the player goes on to choose
     - there is no rules.csv rule at that beat, so it is queued directly via
     `KorrinTopicQueue.queue("korrin_aio_ancker")` from `addOfferOptions()` (one-shot, guarded by
     `$XLII_korrin_aio_offer_queued`), the Quickstart's own stated exception for a beat that only
     exists in Java. Two answers, neither a trap, 0.03 rep either way.
   - **Beat 2 - `korrin_aio_invasion`** (`popup`, priority 40). Fires when a punitive expedition
     actually launches - `DraconisFleetHostileActivityFactor.startAttack()`, the real spawn point
     for `DraconisPunitiveExpedition`, one-shot via `$XLII_korrin_aio_invasion_queued` (later
     escalations of an already-known threat don't repeat the reaction). Two answers, 0.04 rep
     either way.

The Corvus bark was cut - it existed because it was convenient to trigger, not because there was
content for it.

**To play-test the written threads:** dock with him aboard at Chicomoztoc, Jangala, Ragnar Complex
or Coatl (Hegemony); Culann, Eochu Bres, Tibicena or Port Tse (Tri-Tachyon); Mairaath (League); or
Athebyne or Kori (Fafnir). Each files to the backlog with the nudge rather than popping, so
the questions are read from the Talk menu in the highlight yellow. Barks (Vorium, Tiamat, Nidhogg,
Jormungandr, Hel, and the faction-wide ones) file the same way but never appear in that list - open
Talk again afterward and the highest-priority one plays as the opening line, with "Continue."
dropping into the ordinary menu. Barks need a 5-day gap between them, so cross several of these in
one run and expect some to be dropped and re-offered later rather than queued.

---

## Adding Content

See [Quickstart: Adding Content](#quickstart-adding-content) at the top of this file — copy-paste
templates for barks, word/popup topics, and casual topics, plus the tooling and voice references.

---

## Casual Topics

Player-initiated small talk on the Talk menu - the original nine flagship topics (branching,
moving his personal reputation), plus one lighter topic per Fafnir body with content (Itoron,
Athebyne, Kori, Vorium, Tiamat, Nidhogg, Jormungandr, Hel), each a single opener/pick/answer level
rather than the flagship nine's deeper branching. Lives in the `[KORRIN] Casual Topics` nested section of
rules.csv and uses **no** `korrin_topics.csv` rows; that registry is only for queued comments.

A tenth, added later: `korrin_ask_stay` (`XLII_korrin_opt_stay` and its branches, `id`s prefixed
`XLII_korrin_*_stay`), gated at `COOPERATIVE` — the rep ceiling — and on succession having been
answered.

The three things to know before touching the chain shape:

- Chains run opener → pick → answer → pick → answer, and **every one terminates on "Leave it there."**
  which returns to the Talk menu. No topic closes the dialogue.
- Gate a topic on another topic having been *answered* (`$global.XLII_korrin_asked_<id>`), never on a
  specific branch of it - pick-one makes branch-specific gates unreachable.
- Never chain a follow-up off a sibling branch, for the same reason.

---

## Known Constraints

- ~~**Every `XLII_Korrin` script call executes twice.**~~ **Fixed.** The option-adding modes moved
  to `XLII_KorrinOptions`, which declares `doesCommandAddOptions()`; `XLII_Korrin` no longer does, so
  its script calls run once. `rep` deltas now apply at the value written in the cell. **Saves made
  before the fix carry inflated standing** — harmless, `adjustRelationship` clamps at COOPERATIVE.
  Any future mode that adds an option goes in `XLII_KorrinOptions`, never here. See
  `.claude/skills/rules-csv/SKILL.md` § doesCommandAddOptions.

- **Never close one of these dialogs with `EndConversation`.** It does not dismiss anything - it
  clears the active person and then re-fires `PopulateOptions` (or `MarketPostOpen`) to rebuild the
  option list. That works from a market dock. Both the intel Talk dialog and the comment popup are
  opened on the **player fleet**, which has no market and matches no `PopulateOptions` rule, so the
  dialog stays open with an empty option list and the button appears to do nothing. **Use
  `DismissDialog`.** The in-person recruitment rules are the exception: they run inside Ring-Port's
  comm dialog, where `EndConversation` correctly returns the player to the comm directory.

- **Officers do not die in vanilla.** A lost ship leaves its officer unassigned, not dead. "Korrin
  cannot be killed" is an inherited constraint unless deliberately scripted around.
- **Popups can interrupt a paused game.** `runWhilePaused() == true` is correct for responsiveness;
  the ~0.1-day settle delay is what keeps it from feeling abrupt.
- **Do not use `korrin.getFaction()` for the intel crest.** His faction follows him onto the
  player's roster, so the flag swaps mid-panel. `KorrinIntel.crestForState()` pins it to Draconis in
  every state and varies only the status colour.
- **Status belongs on the panel; where he is belongs in the conversation.** The intel entry states
  his status plainly (`KorrinStrings.STATUS_*`). The scene-setting — which compartment he is in and
  what he is doing — is the greeting text on the `XLII_KorrinTalk` rules, cycled through `OR`
  variants so he reads as moving around the ship. Do not move that flavour back onto the panel.
- **Three aboard situations, not two.** `ABOARD_OFFICER` covers a man with a hull and a man with a
  roster slot and nothing to put it on, because the fleet screen lets the player strip his command
  without standing him down. `KorrinCompanion.hasCommand()` checks `getMemberWithCaptain` and is
  exposed to rules.csv as `XLII_Korrin hasCommand`. There is no `!hasCommand` — rules.csv negation
  only works on variables — so the three greetings separate on FireBest scoring instead: the
  commanding rule carries two conditions and wins whenever he has a hull, and the roster-only rule
  carries one and picks up the remainder.
- **`GRANTS_OFFICER_SLOT`** in `KorrinCompanion` defaults to true: holding a command adds a matching
  officer slot so taking him on never costs the player one of their own. Flip it to false to make
  him consume a slot instead.
