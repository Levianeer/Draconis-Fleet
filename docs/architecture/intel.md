# Intel System Patterns

## Intel Expiry Pattern

`BaseIntelPlugin` implements `EveryFrameScript`, but **`advance()` is only called if the intel is registered as a script**. Without `addScript(this)`, `endAfterDelay()` timers never tick and intel never expires. Every intel class in this mod must follow this pattern:

```java
// Constructor - always self-register
public MyIntel(...) {
    // ... set fields ...
    Global.getSector().getIntelManager().addIntel(this, false); // false = show notification popup
    Global.getSector().addScript(this);                         // REQUIRED for advance() to tick
}

// Always override notifyEnded() to remove the script
@Override
protected void notifyEnded() {
    super.notifyEnded();
    Global.getSector().removeScript(this);
}
```

**Expiry via `endAfterDelay()`** (time-capped intel like `FafnirAccessMissionIntel`):
- Call `endAfterDelay()` when done (e.g. in `complete()`). Uses `getBaseDaysAfterEnd()` as the fadeout.
- For a fallback safety check in `shouldRemoveIntel()`, call `endImmediately()` instead of setting `ended = true` directly. `endImmediately()` calls `notifyEnded()` synchronously; bare `ended = true` does not.

**Expiry via timestamp** (intel that must stay visible for exactly N days, like `DraconisAIODisruptionIntel`):
- Store the creation timestamp in a `final long` field; compare in `shouldRemoveIntel()`.
- Call `endImmediately()` - not `ended = true` - when expired, so `notifyEnded()` fires.

**Why `endImmediately()` not `ended = true`**: `endAfterDelay(0)` / `endImmediately()` explicitly calls `notifyEnding()` then `notifyEnded()`. Setting `ended = true` directly bypasses both, silently leaking the registered script.

---

## Quest Tracker / Questline Intel — Use `HubMissionWithBarEvent`

**Do not use `BaseIntelPlugin` for quest trackers.** Despite extensive debugging, `addIntel()` called
directly from a `BaseIntelPlugin` constructor (whether from `onGameLoad()`, a transient monitor, or
a rule command) failed silently and produced no visible intel entry. Root cause was never isolated.

**The working pattern** (confirmed by Domain Phase Lab and now used by Draconis) is:

### 1. Extend `HubMissionWithBarEvent`

```java
public class BlindEyeQuestMission extends HubMissionWithBarEvent {

    public enum Stage { EXPLORE_GATE, FIND_NANOFORGE, COMPLETED }

    @Override
    protected boolean create(MarketAPI createdAt, boolean barEvent) {
        if (!setGlobalReference("$XLII_blindEye_missionRef")) return false; // idempotency guard
        setStartingStage(determineStartingStage());
        setSuccessStage(Stage.COMPLETED);
        setNoAbandon();       // hides the abandon button
        setImportant(true);   // marks as priority (orange star)
        setStageOnCustomCondition(Stage.FIND_NANOFORGE, new GlobalBooleanChecker("$XLII_nanoforgeQuestOffered"));
        setStageOnCustomCondition(Stage.COMPLETED,      new GlobalBooleanChecker("$XLII_nanoforgeQuestComplete"));
        return true;
    }

    @Override public String getBaseName() { return "Blind Eye"; }
    @Override public String getIcon() { return Global.getSettings().getSpriteName("intel", "XLII_smuggling"); }
    // ... addNextStepText(), addDescriptionForNonEndStage(), getIntelTags() as normal
}
```

The framework calls `addIntel()` and `addScript()` automatically inside `accept()` — no manual calls.
`setGlobalReference(key)` returns `false` if the key is already in sector memory, preventing duplicates.

### 2. Register in `data/campaign/person_missions.csv`

`BeginMission` looks missions up by ID from this spec file. Without this entry, it throws
`"Mission with spec [X] not found"` and the quest never starts.

```csv
mission id,person id,tagsAll,tagsAny,tagsNotAny,tags,freq,min timeout,max timeout,min rep,max rep,importance,reqMissionAny,reqMissionAll,reqMissionNone,icon,plugin
BlindEyeQuestMission,,,,,"priority, non_repeatable",0,,,,,,,,,graphics/icons/missions/data_retrieval.png,levianeer.draconis.data.campaign.intel.blind_eye.BlindEyeQuestMission
```

- `freq=0` + `non_repeatable` — excluded from random bar event weighting
- `plugin` — fully-qualified class name, used by the spec to instantiate the mission
- `icon` — shown in the spec system; the `getIcon()` override controls what appears in the intel panel

### 3. Trigger via `BeginMission` in `rules.csv`

```
$global.XLII_logConversationComplete = true
BeginMission BlindEyeQuestMission
EndConversation
```

`BeginMission` is a vanilla rule command. It looks up the spec, instantiates the class, calls
`create(entity.getMarket(), false)`, then `accept(dialog, memoryMap)`. No `onGameLoad()` code needed —
the framework serialises the mission into the save automatically.

### Stage transitions — `setStageOnCustomCondition` + `GlobalBooleanChecker`, NEVER `setStageOnGlobalFlag`

In `create()`, register flag-driven transitions:

```java
setStageOnCustomCondition(Stage.RECEIVE_NOTE, new GlobalBooleanChecker("$XLII_logConversationComplete"));
setStageOnCustomCondition(Stage.COMPLETED,    new GlobalBooleanChecker("$XLII_nanoforgeQuestComplete"));
```

The framework polls these connections each frame and only advances forward. Stage ordinal order must
match the desired quest progression — the framework will not advance backwards.

**This corrects earlier guidance in this file that called `setStageOnGlobalFlag` "the only reliable
method" and warned only about the 3-arg `connectWithGlobalFlag(from, to, flag)` form. That was
wrong, and following it broke `BlindEyeQuestMission` in production** (confirmed live via a memory
dump: `blindEyeComplete`, `logConversationComplete`, `blindEyeNoteReceived`, `officeReferralPending`,
`officeVettingComplete`, `nanoforgeQuestOffered` and `$XLII_ringPortTaken` all went missing the
instant the quest reached `Stage.COMPLETED`, silently reopening every gate downstream content
thought was permanently closed - an infinite loop between two "already done" conversations was the
visible symptom).

**Do NOT use `setStageOnGlobalFlag(to, flag)` at all - it is not a safer 2-arg sibling of
`connectWithGlobalFlag`, it *is* `connectWithGlobalFlag(null, to, flag)` under the hood**
(`BaseHubMission.java`): identical destructive registration regardless of whether `from` is null.
Both forms call `changes.add(new VariableSet(getGlobalMemory(), flag, true))` with
`removeOnMissionOver` hardcoded `true`. The mission's own `endSuccess()` (reached the moment the
mission hits its success stage) unconditionally calls `abort()` — success or not — and
`VariableSet.abort()`'s only early-return guards `removeOnMissionOver == false`, which neither form
of `connectWithGlobalFlag` ever sets. Net effect: **every flag ever registered via
`setStageOnGlobalFlag` gets silently `unset()` the moment the mission reaches its success stage**,
regardless of whether that flag is also permanent, player-facing state that other rules.csv content
depends on staying true forever.

`setStageOnCustomCondition(to, ConditionChecker)` gets the identical watch-and-transition behavior
(`GlobalBooleanChecker` — a public static nested class on `BaseHubMission`, needs
`import com.fs.starfarer.api.impl.campaign.missions.hub.BaseHubMission.GlobalBooleanChecker;` —
wraps exactly the same `Global.getSector().getMemoryWithoutUpdate().getBoolean(flag)` check) without
registering anything in `changes`. Use it for every stage transition gated on a flag anything
outside the mission reads. The only time `setStageOnGlobalFlag`'s auto-unset is actually correct is
a flag that is *purely* the mission's own scratch state, never read by anything else, and even then
it's not worth the risk of a later change turning that flag into shared state without anyone
remembering to swap the transition method.

**Do NOT override `advance(float)`** for stage transitions. `HubMissionWithBarEvent` may not route
`EveryFrameScript` callbacks through the mission subclass; transitions driven from `advance()` will
silently fail.

**Flag timing**: `setStageOnCustomCondition` + `GlobalBooleanChecker` fires the moment the flag
becomes true. If a flag is already set when `create()` runs (e.g. the same rules.csv action that
fires `BeginMission` also sets the flag), the transition fires immediately and skips that stage.
Always use a flag that is set *after* `BeginMission` in the dialog chain.

### Non-flag transitions — `updateInteractionDataImpl()`

For transitions driven by game state (cargo, market condition, etc.), override:

```java
@Override
protected void updateInteractionDataImpl() {
    if (currentStage == Stage.FIND_NANOFORGE && hasNanoforgeInCargo()) {
        setCurrentStage(Stage.DELIVER_NANOFORGE, null, null);
    }
}
```

This is called whenever the player opens any interaction dialog — frequent enough for practical use.

### Description methods — `addDescriptionForNonEndStage` + `addNextStepText`

**Do NOT *replace* `createSmallDescription()` or `addBulletPoints()`** — `HubMissionWithBarEvent`
overrides these internally to drive the stage-based rendering below. Overriding them yourself
and adding to them via `super` is fine and is the pattern all four of this mod's own quest
trackers use (see "`createSmallDescription()` override IS safe" below) — what breaks the
framework is skipping the `super` call, not the override itself. Use: 

```java
/** One-line bullet shown in the intel list panel. Return true if text was added. */
@Override
public boolean addNextStepText(TooltipMakerAPI info, Color tc, float pad) {
    if (currentStage == Stage.FIND_NANOFORGE) {
        info.addPara("Find a Pristine Nanoforge", tc, pad);
        return true;
    }
    return false;
}

/** Full description shown in the intel detail panel. Called for all non-end stages. */
@Override
public void addDescriptionForNonEndStage(TooltipMakerAPI info, float width, float height) {
    if (currentStage == Stage.FIND_NANOFORGE) {
        info.addPara("The Alliance requires a Pristine Nanoforge — Domain-era, undamaged.", 10f);
    }
}
```

### Accessing current stage

Use the protected `currentStage` field directly — do NOT call `getCurrentStage()`:

```java
if (currentStage == Stage.FIND_NANOFORGE) { ... }          // correct
switch ((Stage) currentStage) { ... }                       // correct (cast needed for switch)
Stage s = (Stage) getCurrentStage();                        // avoid — unreliable
```

Always null-check before using: `if (currentStage == null) return;`

### Mid-questline starts — `determineStartingStage()`

When a mission is created after quest flags are already set (e.g. via a mid-questline `BeginMission`),
poll flags in reverse quest order to find the furthest completed state:

```java
private Stage determineStartingStage() {
    MemoryAPI g = Global.getSector().getMemoryWithoutUpdate();
    if (g.getBoolean("$XLII_someLateFlagTrue")) return Stage.LATE_STAGE;
    if (g.getBoolean("$XLII_someMidFlag"))      return Stage.MID_STAGE;
    return Stage.FIRST_STAGE;
}
```

Call `setStartingStage(determineStartingStage())` in `create()` before registering any
`setStageOnCustomCondition` connections.

### No `onGameLoad()` hook needed

The mission is serialised as part of the intel system. On save/load, the framework restores it
automatically. Do not add monitor scripts or direct creation logic in `onGameLoad()` for missions
that use this pattern.

### `createSmallDescription()` override IS safe - if you call `super`

All four of this mod's story-questline classes (`BlindEyeQuestMission`, `OfficeReferralMission`,
`ShapesOfOldMission`, `LongsightQuestMission`) override `createSmallDescription()` - the "do
NOT override" line above means don't replace what the framework builds, not that you can't add
to it. The working pattern, identical in all four:

```java
@Override
public void createSmallDescription(TooltipMakerAPI info, float width, float height) {
    info.addPara(QUEST_OVERVIEW, Misc.getTextColor(), 0f);   // or a manual portrait/crest block, see below
    super.createSmallDescription(info, width, height);        // BaseHubMission: portrait/crest (maybe), stage text, bullets
    addDeleteButton(info, width, "Delete entry");
}
```

Add your own overview text (or image) first, then delegate to `super` for the stage description
(`addDescriptionForNonEndStage`) and bullets (`addNextStepText` via `addBulletPoints`), then the
delete button last.

### `BeginMission` auto-supplies a portrait+crest - but only from a live person-to-person conversation

**This is the important detail to remember before touching any of these four classes' panels
again**: whether a `BeginMission`-created quest tracker gets a free portrait+crest has nothing to
do with the mission class itself - it depends entirely on what entity the *triggering rules.csv
row's interaction target* was at the moment `BeginMission` fired.

`BeginMission` (`src/starfarer.api/.../rulecmd/BeginMission.java:46-60`) sets the new mission's
`personOverride` from `dialog.getInteractionTarget().getActivePerson()` **at the moment the rule
fires**. `BaseHubMission.getPerson()` returns that override (falling back to a hub-assigned
giver, which none of this mod's `BeginMission`-created quest trackers have - so it's
`personOverride` or nothing). `BaseHubMission.createSmallDescription()`
(`BaseHubMission.java:2356-2368`) only draws `person.getPortraitSprite()` + `faction.getCrest()`
+ a "given by X, affiliated with Y" line **when that person is non-null** - there is no
fallback, no placeholder art, it is just silently skipped.

Checked against every trigger row in this mod (this session):

- `OfficeReferralMission` (← `XLII_nanoforge_discuss_eligible`), `LongsightQuestMission`
  (← `XLII_longsight_signal_open`), and both `BlindEyeQuestMission` trigger paths
  (← `XLII_august_ext_midquest_close` directly, and ← `XLII_august_ext_prequest_reward` via a
  `FireAll` hop from `XLII_august_ext_prequest_helped`/`_info`) all fire from a
  `DialogOptionSelected` row gated on `$tag:XLII_fleet_admiral_emil` - the interaction target is
  August in every case, so `personOverride` = August, and all three get his portrait + the
  Draconis crest automatically. It renders after each class's own overview text because all four
  call `super.createSmallDescription()` after adding that text, not before.
- `ShapesOfOldMission` fires from `XLII_korrin_a_tour_nudge_in`/`_why`, opened via
  `KorrinIntel.openTalkDialog()`'s `ui.showDialog(Global.getSector().getPlayerFleet(),
  TALK_TRIGGER)` - the interaction target is the **player's own fleet**, not Korrin, deliberately
  (see `KorrinIntel`'s own doc comment: a null target would NPE). The fleet has no active person,
  so `personOverride` stays null and the automatic block never fires - hence the manual
  `info.addImages(...)` call in `ShapesOfOldMission.createSmallDescription()`, positioned *after*
  its own overview text so it lands in the same relative spot the automatic block would have.

**Rule of thumb**: before assuming a `BeginMission`-created quest tracker needs (or doesn't need)
its own portrait/crest code, check what the interaction target actually was at *every* rules.csv
row that can fire `BeginMission <ThatClass>` - not just the first one found. A class can have
more than one trigger row reaching it through a `FireAll` hop, and they all need to agree on the
interaction target for the rendering to stay consistent.

---

## Deletable Intel — the "Delete entry" button

**Default for any new intel or quest tracker the player should be able to dismiss.** Added in
0.7.9 and confirmed in-game across all four entries below.

`BaseIntelPlugin` already implements the entire mechanism — `BUTTON_DELETE`, the confirm dialog
(`doesButtonHaveConfirmDialog` / `createConfirmationPrompt`), and `buttonPressConfirmed`, which
calls `endImmediately()` then `ui.recreateIntelUI()`. **Do not re-implement any of it.** Some
mods (e.g. Navarchy of Tania) copy all of those overrides into every intel class; every one of
them is redundant. The only line that does real work is:

```java
@Override
public void createSmallDescription(TooltipMakerAPI info, float width, float height) {
    // ... existing description ...
    addDeleteButton(info, width, "Delete entry");   // last call in the method
}
```

Use `"Delete entry"`, not the base default `"Delete log entry"`, for consistency across the mod.

### Because deletion routes through `endImmediately()`

- `notifyEnded()` fires, so the standard `removeScript(this)` cleanup in the
  [Intel Expiry Pattern](#intel-expiry-pattern) runs. An intel that follows that pattern needs
  nothing extra.
- `shouldRemoveIntel()` must start with `if (isEnded()) return true;` or the entry will not
  actually disappear. All Draconis intel already does.
- Any static `get()` accessor that filters on `!isEnded()` will start returning `null`. Verify
  every caller null-checks — this is how deleting `FafnirAccessMissionIntel` forfeits the reward
  cleanly instead of crashing.

### `HubMissionWithBarEvent` / `BaseMissionIntel` subclasses

The button works unmodified: `BaseHubMission` and `BaseMissionIntel` both handle their own
button IDs and then call `super.buttonPressConfirmed(...)`, so `BUTTON_DELETE` falls through to
`BaseIntelPlugin`. `setNoAbandon()` does not interfere — abandon and delete are separate buttons.

Two extra steps for hub missions:

1. Override `createSmallDescription` to call `super` first, then add the button — the base class
   builds the whole panel.
2. **Clear the stage markers manually.** `endImmediately()` does *not* run
   `BaseHubMission.abort()`, and `setCurrentStage()` only unmarks the *outgoing* stage. Markers
   registered via `makeImportant(person, null, Stage.A, Stage.B, ...)` would stay on their
   targets forever. Clear them before delegating:

```java
@Override
public void buttonPressConfirmed(Object buttonId, IntelUIAPI ui) {
    if (buttonId == BUTTON_DELETE) clearStageMarkers();   // makeUnimportant() on each target
    super.buttonPressConfirmed(buttonId, ui);
}
```

`makeUnimportant(person)` with no stages strips the `ImportanceData` from every stage and calls
`Misc.makeUnimportant(memory, getReason())`, which only removes this mission's own reason — other
systems' markers on the same target are left alone.

**Also call it from `notifyEnded()`, not just the delete button (bug fix, author report).**
`WasteNotMission` reaches a real declared success stage (`setSuccessStage(Stage.COMPLETED)`), unlike
`OfficeReferralMission` (which has no terminal stage of its own - see its own "Mission split" notes
in `docs/architecture/longsight.md` - and so only ever ends via the player's manual delete). A mission
that *can* end on success as well as on manual delete needs `clearStageMarkers()` from both places:

```java
@Override
protected void notifyEnded() {
    super.notifyEnded();
    clearStageMarkers();
}

@Override
public void buttonPressConfirmed(Object buttonId, IntelUIAPI ui) {
    if (buttonId == BUTTON_DELETE) clearStageMarkers();
    super.buttonPressConfirmed(buttonId, ui);
}
```

Calling it twice (e.g. `notifyEnded()` fires, then the player later clicks delete on the already-ended
entry) is harmless - `makeUnimportant` is idempotent per the same reason string.

**Also worth checking on any `syncXMarker()`-style deferred marker registration (e.g.
`WasteNotMission.syncInstallationMarker()`, `OfficeReferralMission.syncBastionMarker()`): guard it on
the mission still actually being in the stage the marker belongs to, not just on the one-shot
backfill flag.** Both of those re-run their guard check once per game load by design (to backfill
saves from before the marker existed), but neither originally checked `currentStage` - so a save
reloaded well after the mission moved past that stage would keep re-registering a fresh
`ImportanceData` entry for a stage the mission will never transition out of again, forever
accumulating dead entries on every subsequent load. Harmless to the live marker itself
(`makeImportant()`'s own `inCurrentStage` check already prevents it from actually re-lighting), but
add `if (currentStage != Stage.X) { synced = true; return; }` before the real registration anyway -
there's nothing left to backfill once the mission has already moved on.

### Confirmation text

The base prompt reads "...permanently delete this fleet log entry?", which is right for pure log
entries and wrong for anything else. Override `createDeleteConfirmationPrompt` whenever deleting
has a consequence, and state the consequence plainly:

- `FafnirAccessMissionIntel` — warns the contract is dropped and unpaid, but only while
  `!completed`.
- `BlindEyeQuestMission` — warns the deletion is one-way. `setGlobalReference()` leaves
  `$XLII_blindEye_missionRef` set, so a later `BeginMission` hits the idempotency guard and will
  not rebuild the tracker. The questline itself still works, since every gate is a global flag
  read by `rules.csv`.

Route new prompt strings through the system's existing strings class (e.g. `FafnirAccessStrings`)
where one exists.

### When NOT to add it

Deleting is a free, silent `endImmediately()`. Do not add the button where that bypasses a
designed exit path or an active game-state hook:

- **`DraconisAIOPaymentDealIntel`** — deliberately has no delete button. `DraconisAIOTracker`
  reads `get() != null` to suppress the AIO crisis, so deleting would be a free cancellation
  bypassing the DDA bar flow. Cancellation must go through the bar.
- **`DraconisAICoreRaidIntel`** — extends vanilla `GenericRaidFGI`; its lifecycle is owned by the
  raid system, not by us.

Rule of thumb: if the intel is a passive report, or a tracker whose real state lives in global
memory, it is safe to delete. If the intel object *is* the game state, it is not.
