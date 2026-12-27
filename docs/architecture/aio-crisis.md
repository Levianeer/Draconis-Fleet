# AIO Crisis System

Location: `intel/events/crisis/`

Modular colony crisis architecture built around `DraconisAIOTracker` - a `BaseEventIntel` visible to the player representing a 0-100 threat score.

## Phases

| Range | Phase | Effect |
|---|---|---|
| 0–34 | WATCHING | Debuffs only |
| 35–64 | ACTIVE_MEASURES | Shadow fleets spawn |
| 65–99 | LIABILITY | Peak debuffs |
| 100 | INVASION | Punitive expedition dispatched |

## Monthly Progression Factors

Monthly ticks sum contributions from pluggable factor classes in `crisis/factors/`:

- `DraconisAIOAICoreFactor` - AI cores installed in player industries (alpha 3×, beta 2×, gamma 1×); admin-slotted cores are presumed Alpha-tier and weighted 8× (well above an industry Alpha). The same 8× admin weight applies to the `DraconisAIOPaymentDealIntel` protection-fee calc.
- `DraconisAIOWeaponsFactor` - heavy weapons production volume
- `DraconisAIOBaselineFactor` - minimum floor advancement (tracker never stalls)
- `DraconisAIOOneTimeFactor` - one-time boosts from external events
- `DraconisFleetHostileActivityFactor` - integrates with the HAE colony crisis bar; also spawns shadow fleets scaled by tracker progress

## Punitive Expedition

`DraconisPunitiveExpedition` (`crisis/core/`, extends `GenericRaidFGI`) fires at tracker=100.

- **Draconis win**: steals AI cores, resets tracker
- **Player victory**: resets to escalating floor (50/65), escalation multiplier slows future climbs
- **Third player victory**: ends crisis permanently via `DraconisArmamentsBonus` (`crisis/reward/`)

## Suppression & Pausing

- Commission pauses the tracker, and both commission and Nexerelin alliance suppress DDA HAE progress and block tracker creation.
- Payment suppression negotiated via `DraconisAIOPaymentBarEvent` (`campaign/events/`) at colony bars, creating a `DraconisAIOPaymentDealIntel` (`crisis/deal/`) that deducts credits monthly.
- `DraconisFleetCombatListener` (`crisis/listener/`) is a transient re-registered listener that adds +5 tracker points per DDA/XLII engagement.
- `DraconisHostileActivityManager` (`crisis/util/`) is a one-shot registration script.
- All thresholds and rates tuned via `settings.json`.

## String Constants

All player-facing strings for the crisis system live in `AIOStrings.java` (`intel/events/crisis/`). Bar event dialog strings (`BAR_*`) live as private constants in `DraconisAIOPaymentBarEvent` instead. When adding new UI text, add it as a constant in the appropriate class first — do not inline literals directly in the code.