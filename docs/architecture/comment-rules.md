# Comment Rules

Hard rules for when a comment should exist in this codebase. Distilled from
`Code_Sense.md` (Hal Abelson / App Inventor's "How to Write Comments" — read
that file for the full rationale and examples behind each rule below).

Applies to Java source only (`src/levianeer/draconis/**`). This is a
comment-content pass: it never changes code logic, formatting, or behavior.

## Default

No comment. If the code is well-named, it should not need one. When you're
about to write a comment, ask "would this survive being deleted?" — if
nothing is lost, don't write it.

## Keep a comment only if it does one of these

1. **WHY, not WHAT.** Explains a non-obvious reason, hidden constraint, or
   workaround — something the code's *shape* can't tell you. ("Must run
   after X or the buff evaporates"; "guarding against a null the engine
   hands us here, not a null we produce.")
2. **API/engine quirk.** Documents surprising or undocumented behavior of
   Starsector, LazyLib, MagicLib, or GraphicsLib that isn't evident from the
   call site itself (see AGENTS.md's own examples of this — e.g. the
   `endSuccess()` flag-setting behavior, or `RuleBasedInteractionDialogPluginImpl`
   vs. bespoke dialogs).
3. **Attribution / external reference.** Links to the source of copied or
   adapted code, or to an external reference (RFC, wiki, forum thread, GDC
   talk) needed to understand a formula or algorithm.
4. **TODO / FIXME.** Marks real, known-incomplete work, with enough detail
   for a future reader to act on it. Reference an issue if one exists.
5. **Bug-fix note.** Explains *why* a fix or workaround exists, especially
   when the fix looks unnecessary, redundant, or wrong at a glance.
6. **Short joke.** A short, genuinely funny one-liner. Always keep these —
   this is the one exception that overrides every rule below. Don't add new
   ones; just don't touch existing ones.

## Delete a comment if it

1. Restates the code (`// increment i`, `// loop over ships`, `// return
   the value`).
2. Restates the method/class name or signature without adding information
   that a better name wouldn't already convey.
3. Is a content-free label (`// Getters`, `// Fields`) — *unless* it's a
   real section divider in a long class (200+ lines) separating genuinely
   distinct regions. Keep at most the dividers already doing real
   navigational work; don't add new ones.
4. Is vague filler that doesn't survive rereading (`// handle the case`,
   `// logic here`, `// do the thing`).
5. Duplicates a Javadoc/`@param` that already says the same thing.

## Compress, don't just keep-or-delete

A comment can pass every test above and still be too long. Content that earns
a place under "Keep" still gets trimmed to its essence:

- State the invariant/bug/fix in the fewest sentences that survive rereading.
  One tight paragraph beats four short ones saying the same thing different
  ways.
- Cut narrative framing - "author requested," "after live testing," "revised
  per author decision," transcribed bug-report quotes. Keep the fact being
  reported (what broke, what fixes it), drop the story of how it was
  reported.
- Keep specific rejected alternatives only when naming them prevents a future
  editor from retrying a dead end (e.g. "tried X and Y first, both wrong tool
  for this because Z"). Cut rejected-alternative narration that's just
  process history with no forward-looking value.
- If the same rationale is explained in more than one place in a file, state
  it once at the primary site and point to it from the others
  (`@see`/`@link`) instead of repeating the full explanation.
- A multi-paragraph javadoc is a signal to re-read, not an automatic keep.

## Process rules

- Prefer fixing the code (rename a variable, extract a method) over keeping
  a comment that only exists because the code is unclear — but only for
  trivial, safe, purely-local renames. If it needs real refactoring, leave
  code and comment as-is and flag it; don't mix logic changes into a comment
  pass.
- Never invent or guess at a rationale. If you can't verify why a comment's
  claim is true, leave it and flag it for human review rather than paraphrase
  it confidently.
- Commented-out code blocks are out of scope for this pass — this is about
  prose comments, not dead code removal.
- License/header comments at the top of a file are out of scope.
- Javadoc on public API that other mods or MagicLib/Nexerelin hook into
  (e.g. `BaseModPlugin` overrides with contractual behavior) is documentation,
  not clutter — judge it by the same WHY-not-WHAT standard, don't blanket-delete.
