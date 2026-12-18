# Draconis Fleet — Balance Knowledge Base & Ship Guidelines

Use these principles whenever tuning weapon, ship, hullmod, wing, or campaign crisis numbers. This applies only to balance/numeric-tuning work, not general coding tasks.

---

## Part 1 — Draconis Ship Identity (`ship_data.csv`)

Loose guidelines governing the playstyle and feel of Draconis ships in **contrast** to vanilla hulls:

- **The Good:**
  - *Speed / Agility*
  - *Max Flux*
  - *Flux Dissipation* — vent rate should generally sit around ~8% / 6% / 5% / 4% of max flux capacity for frigate / destroyer / cruiser / capital ships.
- **The Average:**
  - *Hitpoints / Hull*
  - *Weapon Mounts*
- **The Bad:**
  - *Armor*
  - *Shields*

### `ship_data.csv` Reminders
- `fleet pts` — FP; governs effectiveness in auto-resolved battles.
- `supplies/rec` & `supplies/mo` — DP; governs deployment cost.
- `shield efficiency` — inverted multiplier on shield damage; **lower = better**.

---

## Part 2 — Core Balance Framework

> Distilled from Jaime Griesemer (Bungie), GDC 2010: *"Design in Detail: Changing the Time Between Shots for the Sniper Rifle from 0.5 to 0.7 Seconds for Halo 3."*

### 0. Prime Directive
Balance is about the **player's perceived experience**, not spreadsheet averages. A change to `<0.00001` of the game's data (`0.5s → 0.7s`) re-balanced Halo 3's sniper because it changed how every *encounter* felt — not because it moved an aggregate stat. When in doubt, optimize for what the player can directly perceive and feel.

### 1. Definitions & Mental Models
- **Balance = Longevity.** Something is balanced if it stays fair, fun, and interesting for a long time after you set it. Balance is a *state*, not a process.
- **Role.** Every element has one job: the time/place where it is the best choice. Write it in 1–2 sentences before tuning anything.
- **Knob taxonomy:**
  - *Flow / Fun knobs* — settings that define feel/flow (often pinned at an extreme). Set to the extreme; note them; avoid touching later.
  - *Strength / Power knobs* — what makes the element strong. Crank them; don't backtrack.
  - *Cadence* — the rhythm of inputs; the most flexible flow knob; most feel problems are cadence problems.
- **Optimizers vs. Role-players.** Optimizers exploit the single best option; Role-players use elements as intended. Watching both reveals imbalance.

### 2. Core Principles
1. **Balance is Longevity** — design for durability, not a snapshot.
2. **Balance in Passes** — resolve circular dependencies by keeping the game shippable-balanced and refining in ordered passes: `Role → Flow/Initial Settings → Strength/Power → Limitations → Polish (→ Exceptions → Perceptions)`. Never backtrack a pass's locked level without flagging the cost.
3. **Develop Your Sense of Balance** — get the game inside your head so you can predict play before touching numbers; then trust *and* cross-check that intuition.
4. **Make the Hard Choices** — never leave a tough call to chance because it's hard.

### 3. Heuristics
- **If everything is overpowered, nothing is.** Make every element genuinely strong so they blend into a balanced whole. Weakness makes balance harder.
- **An element cannot be "too good" at its role.** Fix over-use by *constraining the role through limitations*, never by nerfing defining strengths or "adding a weakness."
- **Change one thing, but change it a lot.** You cannot reliably perceive `<~10%` tweaks. Overshoot to confirm the causal chain, then dial back to the smallest value that works ("double it or cut it in half").
- **Pick the change with the least ripple.** Enumerate every changeable knob, trace each one's side effects, and choose the fix that removes out-of-role usage while preserving role, cadence, and "cool moments."
- **Predictability = a role is leaking.** If one strategy wins across many situations so players stop choosing, constrain it. If the game is totally unpredictable, elements are too weak at their roles.
- **Preserve productive asymmetry; don't chase "fairness."** Goal: the loser doesn't want to quit.
- **Affordance:** strength must be visually obvious; strengths are things players can get better at.

### 4. Against Statistical Design
- Use statistics to **find** problems, never to **evaluate solutions.** Players experience the game personally, not statistically.
- Reducing aggregate DPS can leave the victim's per-encounter experience unchanged — that's a non-fix.
- If players perceive balance but metrics disagree, the metrics are wrong.
- Perception can sometimes be fixed with communication, not numbers.

### 5. Process Checklist (Per Element)
- Write/confirm the paper design + one-line **role**; list untouchable strengths.
- Verify the build is solid (FX/anim/sound present).
- Confirm the element feels *overpowered in its role* and neighbors are also strong.
- Diagnose by perception & predictability: is it winning outside its role?
- List candidate flow knobs; rule out strengths and "adding a weakness"; trace ripples.
- Make a change big enough to read; overshoot; then dial back.
- Re-test without telling testers what changed; verify mixed strategies and gut check.

### 6. Anti-Patterns
- Nerfing an element's defining strength to fix out-of-role abuse.
- Adding weaknesses / oscillating buffs & nerfs.
- Tuning by aggregate statistics / heat-map flattening.
- Trusting tiny (`<10%`) changes you "feel."
- Designing for fairness at the expense of asymmetry and role identity.
