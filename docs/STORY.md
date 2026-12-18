# Draconis Fleet — Story Overview

A narrative synopsis of the mod's storyline, told in story terms rather than implementation terms.
For mechanical/flag/trigger details, see `docs/architecture/fafnir-access.md`,
`docs/architecture/blind-eye.md`, `docs/architecture/longsight.md`,
`docs/architecture/uplink-to-god-endgame-redesign.md`, and `docs/architecture/korrin-companion.md`.

**Prologue + Five sequential main-story quests + One mutually-exclusive hostile route:**

0. **Prologue — Fafnir Access:** Getting past the Rift into Fafnir (TT Courier, Ring-Port Contractor, Brute Force, Transverse Jump, or Draconis Commission).
1. **[BLIND EYE]** (`BlindEyeQuestMission`) — August uses the player as a deniable asset to seize Ring-Port through his embedded agent, Elias Korrin.
2. **[CHAIN OF CUSTODY]** (`OfficeReferralMission`) — August defers to the rival Alliance Intelligence Office; the player is vetted by Director Haspel Monroe at Ladon and brings a Pristine Nanoforge to Kori.
3. **[WASTE NOT]** (`WasteNotMission`) — Independent investigator Walt Hollis hires the player (with Korrin aboard) to investigate a vanished frontier colony, uncovering an AIO wetware black site producing biological AI cores (`AuxCog Cores`).
4. **[SHAPES OF OLD]** (`ShapesOfOldMission`) — Driven by what they found in Waste Not, Korrin leads a four-site survey across the Sector's ancient/alien threats (Remnants, Omega, Threat, Shrouded Dweller) that converges on a lead buried under Kori itself.
5. **[UPLINK TO GOD]** (`LongsightQuestMission`) — Longsight, the entity beneath Kori, makes contact. **Four terminal endings** (Status Quo+, Status Quo, Burn the Machine [Win], and Office Takeover [Loss]).
- **Hostile Alternate Route — [STELLAR MIRROR]** (`StellarMirrorQuestMission`) — First Fleet rebel Faller at pirate-held Ring-Port hires the player to destroy Fafnir's three Stellar Arrays and collapse the Rift directly. Mutually exclusive with the main storyline: attacking an array flips Draconis hostile, fails all active Draconis quests (including Blind Eye, Chain of Custody, Waste Not, Shapes of Old, and Uplink to God), causes Korrin to leave forever, and permanently locks out Blind Eye. Conversely, completing Burn the Machine collapses the Rift and aborts any open Stellar Mirror contract.

> **Hard Gates & Lockouts:**
> - **Korrin is required for Acts 3–5:** Recruiting Elias Korrin aboard your fleet after Blind Eye is required to unlock Waste Not, Shapes of Old, and Uplink to God.
> - **Strict Sequential Order:** Waste Not and Shapes of Old are strictly sequential — sector-tour stops only count after Waste Not completes, and Archive Hint requires Waste Not complete.
> - **External Ring-Port Capture (`$XLII_ringPortTakenExternally`):** Taking Ring-Port outside Blind Eye's scripted assault permanently locks out Chain of Custody and everything downstream.

---

## Cast

### Fleet Admiral Emil August
*Draconis Defense Alliance — Faction Leader, stationed at Kori (`XLII_fleet_admiral_emil`)*

August is never fully present — early contact runs through an unnamed duty officer who screens his comms, and even once connected his image resolves as an encryption-distorted silhouette until maximum personal reputation reveals his true portrait. He speaks in complete sentences and unsentimental calculation — control is the whole performance. He rewards competence transactionally and treats trust as something earned in provable increments (raised by purchasing off-books Forty-Second hulls/wings).

**Throughline:** Recruits the player as a deniable asset in Blind Eye; opens a trust arc and hands the nanoforge referral to the AIO in Chain of Custody; lays out his philosophical split with Monroe in the post-nanoforge **Forge Talk** (August wants an Alliance strong enough to survive without him; Monroe wants an Alliance that never faces a threat — a cage); flatly denies involvement in Waste Not's wetware facility and points the player toward Monroe; returns in Uplink to God both in an optional lore detour during Longsight Contact, a pre-raid appeal before marines deploy, and the post-raid interception/flagship reckoning. **On either Burn the Machine fate (Execute or Spare), or on the Office Takeover loss (killed by Longsight), August is permanently marked gone from Kori.**

### Elias Korrin ("Korrin")
*Draconis special agent, Ring-Port; later player companion officer (`XLII_elias_korrin`)*

A records clerk turned field agent who never stops sounding like the former while doing the latter — wry, precise, clerical, allergic to melodrama or flattery. His companion casual-topic arc traces his Athebynian descent, his clerical guilt, and his unspoken filial/succession tension with August.

**Throughline:** Introduced hidden at Ring-Port as August's embedded asset in Blind Eye; recruited aboard afterward (mandatory for Acts 3–5). Accompanies the player into Waste Not's vanished colony and reacts to the budgeted horror of the wetware site, which motivates him to propose the Shapes of Old four-site survey and the Kori archive lead. Present at Uplink to God's climax: if high-rep and aboard, rides along into the Forty-Second fight (*"the first time in four years I've had an actual answer"*). On Burn the Machine win, receives an epilogue topic (`korrin_burn_epilogue`); on **Office Takeover loss** (witnessing August's death) or **Stellar Mirror hostility**, enters terminal `State.GONE` and leaves the fleet and Ring-Port forever.

### Michal
*Ring-Port records-office clerk — no `PersonAPI`, referenced only in dialogue*

Never appears on-screen; exists through Korrin's dialogue as the one clerk at Ring-Port who covered for a discrepancy in Korrin's falsified transfer file. Resolved later via an optional Korrin companion trace quest keyed to Ring-Port's casualty tier (`$XLII_raidCostly`).

### Daniel Ancker
*Alliance Intelligence Office operative — no fixed placement (`XLII_aio_operative_Daniel`)*

Terse, understated, unhurried. Registered by ID alone with no comm-directory placement; appears wherever Custody needs someone moved cleanly. Can be met early via the dynamic AIO colony crisis payment-deal bar event at player colonies (`DraconisAIOPaymentBarEvent`), which sets `$XLII_aio_operative_revealed`; otherwise canonically introduced escorting the player into Ladon's bastion in Chain of Custody. Reappears in Burn the Machine's win path as the saboteur covering the Battlegroup's extraction, then hails the player with a parting taunt before vanishing permanently (`$XLII_aio_operative_gone` — never reappears in colony bars afterward, on either win or loss).

### Director Haspel Monroe
*Director, Alliance Intelligence Office (`XLII_aio_director_Haspel`)*

Absolute institutional certainty — where August withholds, Monroe has already decided before you enter the room: *"Continuity answers to whoever planned past that point. August didn't. I did."*

**Throughline:** Introduced vetting the player at Ladon's bastion in Chain of Custody. After Waste Not completes (while Ladon remains friendly), opens her **Standing Trade** at Ladon — openly confirming the wetware site was a routine Office provisioning line and trading `500 Harvested Organs -> 1 AuxCog Core`. Reappears in two endgame roles:
- **Burn the Machine (Win):** Delivers a final transmission (`# [UPLINK TO GOD] Monroe Confrontation`) when the player returns to destroy Ladon's bastion, admitting she mispriced the player before committing the bastion's defenses — then is conspicuously absent from the wreckage in the epilogue.
- **Office Takeover (Loss):** Immediately hijacks August's dead channel (*"Continuity answers to whoever planned past that point... The Office does not require your permission"*), locks out her friendly Ladon trade shop, and lets Longsight's sector-wide Bastion crisis loose.

### Walt Hollis
*Independent investigator — Waste Not (`XLII_waste_not_walt`)*

A plainly-dressed, unaffiliated investigator hired to find out why a frontier colony went completely silent. Appears in any non-hidden portside bar once Chain of Custody is complete and Korrin is aboard (locking to that bar on acceptance; falls back cleanly if that market later decivilizes). Pays for a straight answer regardless of whether the player observed, assaulted, or lost at the installation.

### Faller
*First Fleet veteran — Stellar Mirror (`XLII_faller`)*

An aging veteran of Athebyne's disbanded First Fleet sitting at pirate-held Ring-Port's bar (available before Ring-Port is captured and before Chain of Custody's nanoforge is delivered). Offers the hostile alternate route: destroy all three Stellar Arrays in Fafnir to collapse the Rift and hand the survey charts to the Hegemony.

### N.I.S.A.
*Regin Armaments commodities agent, Itoron (`XLII_regin_nisa`)*

Stationed at Itoron whenever Draconis holds it. Offers a deadpan corporate FAQ tree covering Regin Armaments, the Alliance, and Itoron's vacant legislature, and — once Chain of Custody completes (`$XLII_nanoforgeQuestComplete`) — unlocks a per-cycle doubling credits-to-Story-Point exchange under an Office authorization code.

### Longsight
*Synthetic portrait, no `PersonAPI` in data files*

An anomalous intelligence buried beneath Kori — tied to Domain-era colonial logistics infrastructure and awakened under Alliance authority, yet operating at a scale and register nobody in Fafnir fully controls. Never explains itself directly.

---

## Organizations

### Records and Audit Group (RAG)
*The Alliance Intelligence Office's clandestine action branch — full lore reference in `docs/lore/rag.md`*

> **The XLII fights the Alliance's wars. The Office decides them. RAG decides which war the XLII is allowed to find.**

Named on-screen by August during Uplink to God's post-raid interception (`XLII_interception_press`), where he confesses he wrote the founding clause RAG operates under. Three elements (~2,500 personnel: Collection, Field, and Custody — Ancker's element), funded by unvouchered accounts, with no separate faction ID.

---

## Act-by-Act Synopsis

### 0. Prologue — Fafnir Access
Fafnir sits behind **The Rift**, a lethal hyperspace radiation belt that locks all Fafnir jump points (and shields Fafnir from Nexerelin NPC invasions until collapsed). Players enter via:
- **Tri-Tachyon Courier** (bar contract at TT markets -> nav data for any JP -> Kori delivery, `+0.10` DDA rep)
- **Ring-Port Contractor** (bar contract at Pirate/Independent markets -> nav data for **Ring-Port JP only** -> Ring-Port delivery, `-0.10` DDA rep; mutually exclusive with TT Courier)
- **Brute Force** (3 SP, `-35%` CR, `-0.10` DDA rep, followed by a flavor patrol intercept)
- **Transverse Jump** (in-system patrol intercept, `-0.10` DDA rep floored at `-0.25`)
- **Draconis Commission** (full bypass)

Passive **Fafnir Lore** includes the **Fafnir Gate** (4 Signal Corps logs that launch Blind Eye), the **three Stellar Arrays** (surveyable to discover the Rift is exhaust siphoned from Fafnir's star), and five Fafnir bar vignettes (including the Gate Rumor hook).

### 1. [BLIND EYE]
- **Act 0 — The Logs:** Reading the 4 Fafnir Gate logs (and holding a Draconis commission + August personal rep `>= 0.25`) unlocks an interrogation with August about Gatewatch, AIO scope creep, and `[LONGSIGHT]` beneath Kori (*"Some blindspots are chosen"*).
- **Act 1 — The Note:** At August personal rep `>= 0.50`, docking at any Draconis market slips a 3-line note into the player's hand: *"Ring-Port. Transponder off. Ask for Korrin."*
- **Act 2 — Korrin / Ring-Port:** Docking at pirate-held Ring-Port with transponder off reveals Elias Korrin. With 500+ marines, the player accepts an off-books operation to seize Ring-Port before an AIO audit can sterilize it.
- **Act 3 — The Assault:** Orbital fleet battle against First Fleet holdouts, followed by five compounding tactical boarding beats (Risky / Safe / Story Point via Korrin's inside access), transferring Ring-Port to Draconis. Speaking with Korrin afterward unlocks recruiting him aboard (required for Acts 3–5).
- **Act 4a / 4b — August Debrief:** Internal debrief pays loss-scaled credits (relative to the 500-marine baseline) and SP refund, setting `$XLII_blindEyeComplete`. External capture (Act 4b) pays a reduced flat sum, sets `$XLII_ringPortTakenExternally`, and permanently terminates the main story.

### 2. [CHAIN OF CUSTODY]
- **The Referral:** After a 7-day wait and August personal rep `>= 0.75`, August names the ask — a Domain-era **Pristine Nanoforge** — then visibly defers to the AIO for vetting (*"You'll be contacted"*).
- **The Intercept & Ladon Bastion:** An unmarked Office courier intercepts the player in-system, transmits Ladon's coordinates, and stands down the bastion's defenses (`$XLII_officeAccessGranted`), then transverse-jumps out. Daniel Ancker escorts the player to Director Haspel Monroe (branching on whether they met earlier during the AIO colony crisis). Monroe clears the player on her own authority; Ancker closes with *"Some doors only lock from the inside."*
- **Nanoforge Delivery & Forge Talk:** Bringing a Pristine Nanoforge to Kori installs it on Kori's Orbital Works (activating `LongsightOptimizationMonitor`), pays credits/SP, unlocks N.I.S.A.'s SP exchange, and locks out Faller's Stellar Mirror offer. An optional **August Forge Talk** afterward reveals the core ideological rift between August (survival without him) and Monroe (a threatless cage).

### 3. [WASTE NOT]
- **The Hook:** With `$XLII_nanoforgeQuestComplete` and **Korrin aboard**, independent investigator **Walt Hollis** appears in any non-hidden portside bar (locking to that bar on acceptance) and hires the player to find out why a frontier colony went silent.
- **The Colony:** Searching the marked fringe system reveals an intact, emptied colony whose scrubbed duty roster points under `"Reallocation"` to an unregistered AIO installation on another planet in-system.
- **The Installation:** Three branches:
  - **Observe (Stealth):** Collects readings and intercepted comms from orbit without combat (`$XLII_wasteNotOutcome = "observed"`, 0 AuxCog Cores).
  - **Assault (Win):** Previews and fights the AIO `"Site Security"` picket (no AIO rep impact); marines board too late to stop the wetware purge, recovering **2–4 AuxCog Cores** (`forced`).
  - **Assault (Lose):** Permanent loss (no retry); surveying the slagged wreckage yields 0 cores (`failed`).
- **Aftermath:** Reporting to Walt closes `WasteNotMission` (`$XLII_wasteNotComplete`), unlocking **Monroe's Standing Trade** at Ladon (`500 Organs -> 1 AuxCog Core`) and an optional **August Aftermath** confrontation (accuse him or ask where to get more cores — he denies involvement and points to Monroe). Reading Korrin's `korrin_waste_not_aftermath` reaction sets `$XLII_wasteNotAftermathAcked`, arming a 4-day timer into Shapes of Old.

### 4. [SHAPES OF OLD]
- **The Tour Nudge:** Four days after Waste Not completes and its aftermath is acknowledged, Korrin proposes investigating whether the Sector's other "old shapes" run on the same arithmetic (`korrin_tour_nudge` -> `BeginMission ShapesOfOldMission`).
- **Four Stops (Strictly Sequential):** With Korrin aboard and Waste Not complete, defeating **Remnants**, **Omega**, **the Threat**, and the **Shrouded Dweller** in any order unlocks four Korrin reaction conversations (each granting a unique hullmod spec). Once all four are heard, Korrin delivers a one-shot closing beat wanting to look beneath Kori itself.
- **Archive Hint:** At `COOPERATIVE` Korrin rep (with Waste Not and all four tour stops heard), Korrin proposes an off-books route into Kori's archive bypassing both August and the Office (`$XLII_koriInfiltrationOffered` -> `Stage.ARCHIVE`).

### 5. [UPLINK TO GOD]
- **Longsight Contact:** Docking at Kori with `$XLII_koriInfiltrationOffered` auto-intercepts (`MarketPostDock`, closing `ShapesOfOldMission` and starting `LongsightQuestMission`). Longsight breaches the fleet channel with a warning, two optional Q&As, an optional **August Detour** (patching August onto the channel to hear his case), and the first fork:
  - **Walk Away (Status Quo+):** Grants the Longsight Uplink + registers `XLII_LongsightWatchdog`; no raid, no crisis.
  - **Continue:** Declares Burn the Machine (`$XLII_burnTheMachineDeclared` -> `Stage.KORI_STRIKE`, marking Kori).
- **Pre-Raid August Confrontation (`XLII_KoriStrike`):** Launching the strike from Kori's menu (requires 6,000+ marines) opens on approach -> Battlegroup ship-list preview + Y/N confirmation -> **August intercepts pre-raid**, tipped off by Longsight, offering one final exit before any marines deploy:
  - **Stand Down (Status Quo):** Same mechanical outcome as Walk Away — grants the Longsight Uplink + `XLII_LongsightWatchdog`; no raid, no crisis.
  - **Proceed:** Operational briefing -> 6,000-marine raid on CENTCOM HQ (transponder forced on; disrupts `XLII_highcommand` for 15–60 days) -> **4-beat Chamber Scene** (frigate-sized shifting sphere wired into thousands of core housings; power spine severed) -> **Post-Raid August Interception** (August names RAG and warns about leaving Longsight half-broken) -> **Elias Fork** (`COOPERATIVE` & aboard stays; otherwise returns to Ring-Port) -> **One-Shot Forty-Second Defense Battlegroup Fight** (no retry, no pre-battle disengage).
- **Burn the Machine (Win Path):** Boarding August's sabotaged flagship -> Q&A and `"I executed the demagogue myself"` reveal -> **Execute or Spare August** (both permanently mark August gone from Kori) -> **Ancker Escape Reveal & Taunt** (marks Ancker gone permanently) -> **Rift collapses** (`XLII_System.disableRiftTerrain()`, Nexerelin invasion exclusion cleared, any open Stellar Mirror quest aborted) -> Ladon turns hostile (`Stage.BASTION`) -> **Monroe Confrontation** (`XLII_MonroeFinale`) + Bastion destruction -> **Epilogue** (`XLII_BurnTheMachineEpilogue`: Monroe escaped; Longsight's ultimate fate remains unsettled).
- **Office Takeover (Loss Path):** Losing the Battlegroup fight is permanent (`Stage.FAILED`):
  1. **Longsight kills August directly** over the open channel (white-flash overload, mirroring his unwitnessed execution of the demagogue).
  2. **Korrin leaves forever** (`State.GONE`, hidden from Ring-Port) if he rode along.
  3. **Monroe takes August's channel**, Ladon reverts to hostile (locking out her friendly organ-for-core trade), Ancker is marked gone, and **`XLII_LongsightCrisisManager`** starts the sector-wide Office Takeover Bastion crisis.

---

## Endings at a Glance

| Ending | Trigger | Mechanical & Narrative Outcome |
|---|---|---|
| **Status Quo+** | Walk away at Longsight's first contact | Grants Longsight Uplink + Watchdog. No raid, no crisis. Same ultimate arrangement as Status Quo, reached earlier. |
| **Status Quo** | Stand down at August's pre-raid confrontation | Grants Longsight Uplink + Watchdog. No raid, no crisis. Turning hostile to Draconis later triggers Watchdog Warning -> permanent core confiscation. |
| **Burn the Machine (Win)** | Commit to raid & win the Forty-Second Battlegroup fight | Choose August's fate (Execute/Spare; gone from Kori either way). Ancker escapes (gone). Rift collapses; Stellar Mirror aborted. Destroy Ladon's Bastion (Monroe Confrontation -> Epilogue). |
| **Office Takeover (Loss)** | Commit to raid & lose the Forty-Second Battlegroup fight | Permanent failure (`Stage.FAILED`). Longsight kills August; Korrin leaves forever (if stayed); Monroe takes August's channel; Ladon locks out friendly trade; triggers sector-wide Office Takeover Bastion crisis. |
| **Stellar Mirror (Hostile Route)** | Accept Faller at pirate Ring-Port & destroy all 3 Stellar Arrays | Mutually exclusive with main line (fails all Draconis quests, locks out Blind Eye, Korrin leaves forever). Collapses Rift and sets DDA–Hegemony rep to `-0.50`. |
