# Draconis Fleet — project rules

Starsector mod adding the **Draconis Defense Alliance** faction — a military junta holding the isolated Fafnir system, specializing in fast hulls, guided munitions, point defense, and ballistic weapons. Current version: `0.8.0` (on `beta`), targeting Starsector `0.98.5a-RC5`.

- Canonical storyline & quest ordering: `docs/STORY.md`
- Current plan and task list: `docs/ROADMAP.md` (finished tasks archive to `docs/ROADMAP_DONE.md`; read that only when a pointer sends you there)
- Map of systems: `docs/ARCHITECTURE.md` (index; detail per area in `docs/architecture/`)
- Where the last session stopped: `docs/HANDOFF.md` (read it first; "close out" rewrites it)
- Settled decisions: `docs/DECISIONS.md`
- Balance & ship identity guidelines: `docs/BALANCE.md` (read before numeric tuning work)
- Worldbuilding & faction lore: `docs/lore/rag.md`

## Starting a session

- Read `docs/HANDOFF.md` first and check `git status`; state the roadmap task you will take and wait for the developer's go before changing code.
- A session is one feature (a roadmap task or non-trivial bugfix) or a run of small changes (`Small changes`, below). When it is committed and ready for playtest, close out (`.claude/skills/closeout/SKILL.md`) and say so.

## Small changes

A targeted fix, prose edit, or small tweak takes this short path; a feature takes the full one.
- Small means inside systems that exist: no new quest/intel lifecycle, no new `settings.json`/`LunaSettings.csv` schema, no new public interface or faction system. A change requested by name needs no further go.
- Several per session, each its own commit. One playtest checklist at the end, then one close-out.
- Checks: validate any touched CSVs (`python3 tools/py/csv_tool.py validate data/campaign/rules.csv`) and verify Java compiles cleanly (`javac` or IntelliJ build).
- Docs: update `docs/ROADMAP.md` if tracked there, add a `docs/DECISIONS.md` line if the developer decided something, and edit an area doc in `docs/architecture/` only where the change makes a line in it wrong.
- If a fix fails twice, stop guessing: add logging, explain the root cause, propose a fix, and wait for the developer.

## Engine, Build & Verification

- **Mod path:** `/mnt/games/media/Games/starsector/mods/Draconis-Fleet/` (symlinked from `/home/levianeer/WD_Black/media/Games/starsector/mods/Draconis-Fleet/`).
- **Starsector game root:** two levels up (`../../`). Base game API sources live at `../../src/starfarer.api/`.
- **Build (IntelliJ IDEA):** Artifact `jars/Draconis.jar` builds on Make (`build-on-make="true"`), or via `Build > Build Artifacts > Create .jar`. Run configuration `.run/Run Starsector.run.xml` launches `com.fs.starfarer.StarfarerLauncher` from `../../` with Azul JDK 17.
  - When JetBrains MCP `mcp__idea__build_project` is available, pass `projectPath=/mnt/games/media/Games/starsector/mods/Draconis-Fleet` (never the `/home/levianeer/WD_Black/...` symlink).
- **Compile verification (CLI):** Verify Java edits compile cleanly against the Starsector and dependency JARs with Azul JDK 17:
  ```bash
  find src -name "*.java" > /tmp/draconis-sources.txt && mkdir -p /tmp/draconis-check
  javac -d /tmp/draconis-check -cp "../../starfarer.api.jar:../../starfarer_obf.jar:../../fs.common_obf.jar:../../fs.sound_obf.jar:../../json.jar:../../log4j-1.2.9.jar:../../lwjgl.jar:../../lwjgl_util.jar:../../xstream-1.4.10.jar:../LazyLib/jars/*:../MagicLib/jars/*:../GraphicsLib/jars/*:../Nexerelin/jars/*:../LunaLib/jars/*:../SecondInCommand/jars/*" @/tmp/draconis-sources.txt
  rm -rf /tmp/draconis-check /tmp/draconis-sources.txt
  ```
- **CSV validation:** Always edit `data/campaign/rules.csv` via `python3 tools/py/csv_tool.py` (`.claude/skills/rules-csv/SKILL.md`), never leave `rules.csv.bak` behind, and run `python3 tools/py/csv_tool.py validate data/campaign/rules.csv` after edits.
- **No automated test suite:** Runtime validation is done by rebuilding `jars/Draconis.jar` in IntelliJ and playtesting in Starsector.

## Dependencies & LunaLib Settings

Declared in `mod_info.json` and `.idea/libraries/`:
- **Required:** LazyLib (`lw_lazylib`), MagicLib (`MagicLib`), GraphicsLib (`shaderLib`).
- **Optional:**
  - **Nexerelin** (`nexerelin`) — detected via `Global.getSettings().getModManager().isModEnabled("nexerelin")`. When absent, AI core raids, remnant raids, and diplomacy strain are disabled, and the DRACON condition replaces the Steel Curtain Monitor.
  - **LunaLib** (`lunalib`) — powers the automated-conversion refit button and in-game settings menu.
  - **Second-in-Command** — powers the Signals XO aptitude (`docs/architecture/signals-aptitude.md`).

**LunaLib rules:**
- **Any new player-facing setting added to `data/config/settings.json` must also be added to `data/config/LunaSettings.csv`** and read through `DraconisSettings.getFloat/getInt/getBoolean` (`src/levianeer/draconis/DraconisSettings.java`) instead of `Global.getSettings()`.
- **Escape `%` as `%%`** in `fieldName`, `fieldDescription`, and Header/Text `defaultValue` (LunaLib runs `String.format`).
- **Match defaults** in both files; debug toggles default off in the `Debug` tab. Internal tuning tables stay in `settings.json` only.
- **Label cached settings** with `(Requires Restart)` or `(Requires Save Reload)` as appropriate.
- **Nested JSON objects** get a flat Luna key with the nested JSON value passed as fallback. LunaLib keys everything under mod ID `levianeer_draconis`.

## Structure & Conventions

- **Naming:** Legacy classes use `XLII_`; newer classes omit it (e.g. `DraconisAICoreRaidManager`, `DraconCondition`, `KorrinCompanion`). Mod ID is `levianeer_draconis`; faction ID in data files is `XLII_draconis`. Never print `"XLII"` in player-facing prose — use `"Forty-Second"`.
- **Comment rules:** Read `docs/architecture/comment-rules.md` before writing, editing, or cleaning up Java comments (WHY not WHAT; no process history).
- **Intel expiry pattern (critical):** Every intel class must follow the `addScript` + `endImmediately` pattern in `docs/architecture/intel.md` or timers silently leak.
- **Starsector API gotchas:**
  - **Vanilla mission flags:** Grepping `rules.csv` alone is not enough to verify `$global.<prefix>_missionCompleted` — `BaseHubMission.endSuccess()` sets `$<missionId>_missionCompleted = true` from Java (`src/starfarer.api/.../missions/hub/BaseHubMission.java`). Cross-check `src/starfarer.api/.../missions/` and `ids/Missions.java`.
  - **Hand-rolled `InteractionDialogPlugin`s:** Not every vanilla dialog fires `FireAll`/`FireBest` (e.g., `JumpPointInteractionDialogPluginImpl` never does, so rules.csv cannot inject into it — you must replace it via `pickInteractionDialogPlugin()`). Check the decompiled class in `src/starfarer.api/.../impl/campaign/` before assuming. See `docs/architecture/fafnir-access.md` and `.claude/skills/rules-csv/SKILL.md`.
- **Before writing a new helper or system**, check `docs/ARCHITECTURE.md` and its area doc first.

## Keeping docs true

- When a system lands or changes shape, update its area doc in `docs/architecture/` and its line in `docs/ARCHITECTURE.md` (and `docs/STORY.md` if storyline flow/flags change).
- When the developer makes a design decision, add a dated line to `docs/DECISIONS.md`. Never argue against a listed decision without saying so explicitly and asking first.
- End sessions with the `closeout` skill (`.claude/skills/closeout/SKILL.md`): bring docs in line, rewrite `docs/HANDOFF.md` (never append), and commit docs separately.

## Working with me

- **Think before coding:** state assumptions explicitly, surface tradeoffs, and ask when uncertain rather than guessing silently.
- **Simplicity & surgical changes:** minimum code that solves the problem; touch only what is required; clean up only orphans your changes created unless asked to remove pre-existing dead code.
- **Plain-English summaries:** explain what changed in plain words; ask before refactoring outside the task scope.
- **Multi-step work:** propose a plan and wait for approval on anything larger than one roadmap task.

## Autonomous Subagent Delegation & Swarm Defaults

- You may freely define (`define_subagent`) and invoke (`invoke_subagent`) helper subagents whenever it helps — parallel research, independent subsystem work, targeted audits, or keeping the main context clean. No extra user confirmation is required.
- Give each subagent a bounded scope, explicit file ownership, and clear verification criteria. Isolate concurrent editors with `workspace: "share"` or strictly disjoint file sets, and integrate + verify in the lead workspace.
- Whenever `/swarm` is active, spawn **all swarm workers on Hydrogen** unless the developer specifies otherwise. Editing/building workers use `workspace: "share"` (or disjoint file sets); read-only explorers/reviewers/verifiers use `workspace: "inherit"`. The coordinator owns slicing, integration, final verification, and committing.

## Git

- **Never run `git push`** (or any variant — force-push, pushing to another remote/branch, etc.). Commit locally, then stop; the developer pushes manually after reviewing.
- **Commit format (Forebase convention):**
  - **Title:** short and simple, starting with a verb — e.g. `"Fix x"`, `"Update y"`, `"Add z"`, `"Migrate w"`. No conventional-commit prefixes (`feat:`, `fix:`).
  - **Body:** a short description (a line or two, or concise bullets for larger changes) of what changed; may be omitted for trivial commits.
  - **No `Co-Authored-By` or other attribution lines**, ever.
- **Doc commits:** end-of-session doc close-outs go in their own commit titled `"Update docs for end of session"` (never bundled with uncommitted code).
- **Jar commits on `beta`:** rebuilt `jars/Draconis.jar` goes in its own commit titled `"Update Draconis.jar"` with no body.
- **Branch & release model:**
  - `beta` is the active development branch — small, individually committed changes land here.
  - `main` only receives completed releases via merge from `beta` (or a `hotfix/X.Y.Z` branch), tagged `vX.Y.Z` matching `mod_info.json`. The release commit on `main` is titled with the bare version (`0.8.0`) and bundles the version bump (`mod_info.json`, `draconis.version`), `changelog.txt`, and rebuilt `jars/Draconis.jar` (no separate `Update Draconis.jar` commit on `main`, and do not squash individual commits ahead of it). Pushing `main` triggers `.github/workflows/release.yml`, which reads `mod_info.json` and `changelog.txt`.
  - **Hotfix flow:** branch `hotfix/X.Y.Z` from `main` on a clean tree, cherry-pick/port fixes one commit each (preserve CRLF where present), add the bare-version commit with a full jar rebuild, test in-game, fast-forward `main` (`git merge --ff-only`), tag `vX.Y.Z`, then merge `main` back into `beta` keeping `beta`'s side except inserting the hotfix changelog block below the in-progress entry and dropping already-shipped items, then delete the hotfix branch.
- **Release zip exclusions:** `AGENTS.md` and `docs/` are tracked in git for development, and excluded from packaged mod zips via `.github/workflows/blacklist.txt`.

## Available Skills

- `.claude/skills/changelog/SKILL.md` — Updating `changelog.txt`, version files, and cutting releases
- `.claude/skills/rules-csv/SKILL.md` — Creating, editing, and validating `data/campaign/rules.csv`
- `.claude/skills/magic-bounty/SKILL.md` — Authoring MagicLib bounties
- `.claude/skills/closeout/SKILL.md` — End-of-session doc reconciliation, `docs/HANDOFF.md` rewrite, and docs commit

## Cleanup passes

- When asked for a cleanup pass (end of a milestone): audit code and `rules.csv` against `docs/ARCHITECTURE.md` (and `docs/architecture/`), `docs/STORY.md`, and this file; list duplication, dead code, and rule breaks, and change nothing until the developer picks what to fix.
