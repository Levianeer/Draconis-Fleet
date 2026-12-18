# Records and Audit Group (RAG)

The Alliance Intelligence Office's clandestine action branch. Lore reference, not a system doc —
nothing here is implemented yet. For the Office's own narrative role see `docs/STORY.md`;
for its shipped mechanics see `docs/architecture/aio-crisis.md` and `docs/architecture/ai-core-raids.md`.

Inspirations, for tonal calibration: **MACV-SOG** (deniable cross-border action, unacknowledged
dead), the **NSA** (collection at scale, turned inward as readily as outward), and above all the
**Intelligence Support Activity** (small, unmarked, prepares the environment and hands the finish to
someone else).

---

## Definition

> **The XLII fights the Alliance's wars. The Office decides them. RAG decides which war the XLII is
> allowed to find.**

RAG is the only part of the Office that physically leaves Fafnir and touches things. Everything else
in the AIO is paperwork and interception fleets.

**It does not fight.** It finds, fixes, prepares, extracts, and launders. The killing is done by the
42nd, by a punitive expedition, by a deniable proxy — or by the player, who in [BLIND EYE] was
functionally the *finish* on somebody else's *find* and never knew it.

## The name

Official: **Records and Audit Group**. Spoken short: **RAG**. Personnel: **the RAGs**.

A cover name chosen to be boring, in the MACV-SOG tradition ("Studies and Observations Group"), and
to be *literally true* — they do reconcile records, and they do run on unvouchered accounts.
"Audit" is already established Office vocabulary (`data/campaign/rules.csv:3234`, Korrin on the Kori
infiltration: *"Documentation, review, a multi-cycle audit of this facility before anyone discussed
an assault."*), so the word carries institutional menace without needing to be taught.

The nickname has a second, deniable origin: plain clothes, no insignia, nothing marking a profession
or a unit — *rags*. Never confirm the derivation on-screen. Let different characters assume
different sources.

### Tradecraft jargon

> **reconcile** *(v.)* — to adjust the record so that it matches what is permitted to be true. A
> team that does not come back is not reported lost. It is **reconciled**.

The Group's euphemism for its own unacknowledged dead. Should be said flat, in front of the player,
with no gloss attached — *"It's been reconciled."* Pays off the mod's standing paperwork theme
(Korrin's falsified transfer file, Michal signing off on it anyway, the Expeditionary Forces
requisition forms, the Kori archive burning).

## Authority and origin

RAG is **a creation of the Office**, not a survival of anything older. The Office's own lineage —
Signal Corps detachment `GATEWATCH` → Alliance Intelligence Section (provisional) under Rear Admiral
S. Surher → the Alliance Intelligence Office — is already canon in Gate Log Fragments 3 and 4
(`data/campaign/rules.csv:665-671`, the Act 0 read that opens [BLIND EYE]). RAG came later, built by
the Office to execute a mandate the Office had held, unexercised, from its founding.

That mandate is the Section's fourth mission parameter, written verbatim in Fragment 4:

> *"Elimination or reorientation of personnel who represent unacceptable risk to operational
> security."*

Established in the same fragment and load-bearing for everything below: the charter is countersigned
by the "AIO precursor cell," and its closing line is cipher-matched to **August himself** —
*"You are no longer watchers. You are keepers. And you shall keep what must never be loosed upon the
Sector... or what must be loosed only by our hand."*

**Created under Monroe.** RAG is the newest part of the Office, and the instrument of the thing her
single scene claims for her: *"Continuity answers to whoever planned past that point. August didn't.
I did."* She did not write the charter. She built the body for it.

### Who runs it

Monroe, directly, and **nobody else is named.** Ancker is the Group's face; Monroe is its author;
nothing in between needs a portrait. (Same reasoning that folded Michal down to dialogue-only — one
more named officer would compete for beats that are already crowded.)

This also gives the Office Takeover epilogue's loose thread a shape without closing it: *"whatever
fragment of Longsight lived there went with the station. Not with her. She does not need it to keep
working."* She does not need it because she **is** the Group, distributed. Ladon was a building.

## The three elements

Small by Sector standards, large next to its real-world models. **~2,500 total.** Drawn from three
separate pools when the Office stood it up:

| Element | Pillar | Recruited from | Size |
|---|---|---|---|
| **Collection** | NSA | The Gatewatch-descended signals establishment already posted to Ladon | ~2,000 — the bulk |
| **Field** | MACV-SOG | 42nd veterans whose war record the formal file could not absorb | ~300 operators |
| **Custody** | ISA | The successors of Gatewatch's Kori subsurface detachment | ~50. Ancker's element |

The field element stays genuinely small on purpose: that is what makes its losses unabsorbable, and
reconciliation necessary.

The three distrust each other structurally, not because anyone wrote a feud. Collection was never
cleared for what Custody guards. Custody considers Field a liability that walks around outside in
daylight. Field is staffed by exactly the men the charter's fourth clause was written about.

**Collection** reads the Sector's traffic, and the Alliance's. Staffing is canon — a bar rumor
(`rules.csv:1123`) has *"half the Signal Corps roster from that era has been reassigned to Ladon."*

**Field** goes outside Fafnir — Persean space, Tri-Tachyon's edge, Remnant systems, the Threat — and
brings things back. Operations are formally denied; teams that do not return were never recorded as
deployed.

**Custody** controls access to `[LONGSIGHT]`: vetting, escort, sabotage, extraction. The only element
the player ever sees. Its charter is Ancker's own introduction — *"I just make sure people enter the
rooms the way they're supposed to. This one, today."* Its nature is his warning, stated as
architecture — *"Some doors only lock from the inside."*

### Funding

**Unvouchered accounts**, underneath all three elements — the ISA's historical downfall, and the
reason RAG can buy a Pristine Nanoforge with no provenance. [CHAIN OF CUSTODY]'s "don't ask, don't
tell" is not August being squeamish; it is RAG's standard accounting practice. The AIO payment deal
(`DraconisAIOPaymentBarEvent`) is that funding model pointed at the player, and Korrin already reads
it correctly: *"An excuse to take them costs the Office nothing and saves them the trouble of asking
politely."*

## Designations

Both conventions are already in use in shipped files; this only names the pattern.

| Form | Scope | Rotation |
|---|---|---|
| `[BRACKETED CAPS]` | Standing programs the Office holds — `[LONGSIGHT]`, later `SIGMA LONGSIGHT` | Never. Permanent, compartmented. |
| Adjective + animal | Field compartments that operate outside — `IRON MOTH` | Burned and replaced the moment the name is spoken outside the compartment. |

**`IRON MOTH` is a compartment, not a man.** Ancker stays Ancker. Korrin heard a program designator
and attached it to a person, because nobody outside RAG is ever in a position to tell the difference
— which makes the existing author note calling the designation *"never confirmed"*
(`rules.csv:1946`) literally accurate rather than merely cautious.

Consequence worth keeping: RAG has no recoverable institutional history. There is no through-line of
names to follow, only burned ones.

## People

- **No ranks that mean anything.** Ancker is already `Ranks.SPECIAL_AGENT` / `POST_SPECIAL_AGENT` —
  keep that for any future RAG `PersonAPI`. Nobody in the Group is addressed by rank. They carry
  verification credentials, not commissions.
- **Surname and nothing else.** Already exactly what Ancker does, twice. *"Ancker."* Full stop.
- **No uniforms.** Already staged in the retired bar event: *"Civilian clothes, nothing that marks a
  profession or a unit."*
- **Recruited out of the 42nd.** Sharp symmetry with Ring-Port: some First Fleet veterans refused
  post-war integration and became the holdouts the player kills; others were integrated *downward*,
  into RAG. Same war, same refusal, two different disposals.

## Relationships

### August

He knows RAG exists. He does not know the current designation — not because it is hidden from him,
but because designations rotate on contact and he has no standing to ask. *"Some blindspots are
chosen, Commander."*

His loyal contingent is canonically **unnamed and informal** — Korrin is a "special agent" with
"embedded personnel," and August has merely *"been assembling a contingent of those loyal to him."* A
contingent, not a service; it cannot compete with a chartered branch and knows it. It found RAG's
edges — a shipment that did not reconcile, a roster that went to Ladon, a designation heard twice in
rooms that went quiet afterward — and reported upward. What came back was an instruction to stop
looking.

The bind, and the reason he works around RAG instead of against it:

> August wrote the mandate RAG operates under. He cannot move against it without producing the
> document that created it, countersigned in his own cipher, declaring the emergency permanent.

He is not outmatched. The only weapon that would work on RAG is also the only evidence that convicts
him. Every path to dismantling it runs through *"You are no longer watchers. You are keepers."* He
authorized the category; someone else later built a body for it.

This makes his Act 0 account of the Office's scope creep (*"Counterintelligence. Then signals. Then
guarding Kori"*) a confession rather than a complaint, and recontextualizes his standing
self-indictment: *"The problem with principle is that it requires you to identify the line before
you've crossed it."* He identified it. He signed it.

### The XLII

RAG does the find and the fix; the XLII does the finish, usually without being told which. The 42nd
is the hammer RAG aims and never holds.

### The player

Every RAG contact in the shipped story is the Group using the player as its finish:

- **[BLIND EYE]** — the premise only works because Collection is listening. August needed a deniable
  asset not for political cover but because anything carrying an Alliance transponder would have been
  seen before it burned. *The player exists in this story because RAG reads the Alliance's traffic.*
- **[SHAPES OF OLD]** — Korrin's Remnant beat (*"Nobody ever writes 'purged automated fleet' on
  them,"* and filing paperwork on such a shipment *"before I understood what I was filing"*) was him
  unknowingly laundering Field's cross-border take through the conventional fleet's supply chain. His
  guilt is clerical and on-the-record, and now it has a counterparty.
- **[UPLINK TO GOD]** — Ancker's escape is Custody doing its job, not a betrayal twist: jammed
  comms, a blast door sealed too cleanly, a second ship never actually disabled. He enabled and
  exfiltrated and never fired a shot. His parting taunt reads as an assessment report — *"An
  interesting variable, in the end."*

## Deliberate non-decisions

**No faction ID.** There is precedent for a separate one (`XLII_fortysecond.faction` exists for the
final fight), but RAG's defining trait is that it has *no combat identity* — it borrows the Office's
or the XLII's. Fleets under its own colors would contradict the thing that makes it frightening.

Its physical footprint is already built: **Ladon**, plus the Office Takeover bastions, which
`story-overview.md` describes as *"hostile installations dressed as Alliance Intelligence Office
sites"* chosen so *"the Sector still ends up blaming Draconis for the outcome, just not for the raw
combat identity of the raiding force itself."* That is RAG tradecraft, described in the design notes
before the Group had a name.

If mechanical presence is wanted later, the cheap hook is unmarked or unidentified fleets under the
existing `XLII_intelligence_office` id — not a new faction.

## Open threads

- **Rear Admiral S. Surher** — named in the founding charter as the Section's first overseer, never
  mentioned again. A free dead-or-vanished predecessor for Monroe. Unresolved by choice.
- **The Gate wreck.** Fragment 3 orders all Gate monitoring logs *"archived under maximum encryption
  and physically transferred to Kori vault"* with *"demolition charges remain on standby."* The bar
  rumor (`rules.csv:1110-1123`) says the sweep was reported complete and **nobody ever went back to
  confirm it** — *"if nobody torched it, sure."* RAG's own founding records may still be sitting
  physically unsecured at the Gate. Door has been standing open since Act 0.
- **Does a character say "reconciled" out loud?** The jargon only works heard cold, without a gloss.
  Ancker's register could carry it in one line. Not yet written anywhere.
