# AI Core Raid System

**Nexerelin only.** Location: `intel/aicore/`

Draconis periodically raids player colonies for AI cores.

- `DraconisAICoreRaidManager` - orchestrates raid scheduling and execution
- `DraconisSingleTargetScanner` - selects player colony targets
- `DraconisRemnantTargetScanner` - selects Remnant targets
- `DraconisAICoreStockpile` - tracks Draconis AI core inventory
- `DraconisAICorePriorityManager` - prioritizes which colonies to raid based on core concentrations

In Extended Mode a Remnant raid fleet's haul is capped at one Gamma core (`RemnantRaidFleetBehavior.acquireAICores`), since the haul is also the player's guaranteed salvage for beating the fleet.

Without Nexerelin, the raid system is fully disabled. The DRACON condition system replaces the Steel Curtain Monitor instead.