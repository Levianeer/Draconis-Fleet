# DRACON Condition System

Location: `econ/conditions/`

Market condition representing Draconis readiness level.

- `DraconConfig` - singleton config for condition parameters
- **With Nexerelin**: `DraconisSteelCurtainMonitor` manages the condition
- **Without Nexerelin**: `DraconManager` is used instead