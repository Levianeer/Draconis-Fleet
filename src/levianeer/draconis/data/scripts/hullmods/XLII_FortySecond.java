package levianeer.draconis.data.scripts.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseCombatLayeredRenderingPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEngineLayers;
import com.fs.starfarer.api.combat.GuidedMissileAI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import levianeer.draconis.data.scripts.shipsystems.XLII_MissileHijackStats;
import org.apache.log4j.Logger;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.combat.CombatUtils;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class XLII_FortySecond extends XLII_SystemHullModBase {

    private static final Logger log = Global.getLogger(XLII_FortySecond.class);

    // Ready for pain? 'bout to make it RAIN
    private static final Map<HullSize, Float> combatMag = new HashMap<>();
    static {
        combatMag.put(HullSize.FRIGATE, 250f);
        combatMag.put(HullSize.DESTROYER, 500f);
        combatMag.put(HullSize.CRUISER, 750f);
        combatMag.put(HullSize.CAPITAL_SHIP, 1000f);
    }

    private static final Map<HullSize, Float> missileDefenseRange = new HashMap<>();
    // Missile defense range = collision radius * this multiplier
    static {
        missileDefenseRange.put(HullSize.FRIGATE, 5f);
        missileDefenseRange.put(HullSize.DESTROYER, 4f);
        missileDefenseRange.put(HullSize.CRUISER, 3f);
        missileDefenseRange.put(HullSize.CAPITAL_SHIP, 2f);
    }

    public static float PROFILE_MULT = 0.9f;
    public static float MISSILE_AFFECT_CHANCE = 0.2f;
    public static final float DEGRADE_INCREASE_PERCENT = 100f;

    // ID and bonus for the upgrade hullmod (@XLII_FortySecondMk2)
    public static final String UPGRADE_HULLMOD_ID = "XLII_fortysecond_mk2";
    public static final float UPGRADE_CHANCE_BONUS = 0.3f;
    private static final Color MARKER_COLOR = new Color(90, 165, 255, 135);

    @Override
    public void applyEffectsBeforeShipCreation(HullSize hullSize, MutableShipStatsAPI stats, String id) {
        stats.getSightRadiusMod().modifyFlat(id, combatMag.get(hullSize));
        stats.getSensorProfile().modifyMult(id, PROFILE_MULT);
        stats.getCRLossPerSecondPercent().modifyPercent(id, DEGRADE_INCREASE_PERCENT);
    }

    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        if (ship == null || !ship.isAlive()) return;

        CombatEngineAPI engine = Global.getCombatEngine();
        // Not in play covers the refit screen, which still calls advanceInCombat
        if (engine == null || !engine.isEntityInPlay(ship)) return;

        MissileDefenseManager.getOrCreate(engine).register(ship);
    }

    private static void advanceMissileDefense(CombatEngineAPI engine, ShipAPI ship, ShipState state, float amount) {
        state.processed.removeIf(m -> m.isFading() || !engine.isEntityInPlay(m));
        state.locked.removeIf(m -> m.isFading() || !engine.isEntityInPlay(m));
        XLII_MissileHijackStats.advanceJammedHold(state.jammedHold, amount);

        if (ship.getFluxTracker().isOverloaded() ||  // Ship is overloaded (can't use systems)
            ship.isPhased()                          // Ship is phased (can't interact with missiles)
        ) {
            state.dwell.clear();
            return;
        }

        Float defenseRangeMult = missileDefenseRange.get(ship.getHullSize());
        if (defenseRangeMult == null) return;
        float defenseRange = ship.getCollisionRadius() * defenseRangeMult;

        // Cache ship location and owner to avoid repeated method calls
        Vector2f shipLocation = ship.getLocation();
        int owner = ship.getOwner();

        // Use LazyLib's optimized spatial query instead of iterating all missiles
        List<MissileAPI> nearbyMissiles = CombatUtils.getMissilesWithinRange(shipLocation, defenseRange);
        if (nearbyMissiles.isEmpty()) {
            state.dwell.clear();
            return;
        }

        // Pre-square range for faster distance comparisons
        float defenseRangeSq = defenseRange * defenseRange;

        Set<MissileAPI> inRangeLockedNow = new HashSet<>();
        for (MissileAPI missile : nearbyMissiles) {
            // Already rolled and not holding a lock: failed its roll, or was converted
            if (state.processed.contains(missile) && !state.locked.contains(missile)) continue;

            if (missile.isFading() || missile.isFizzling() || missile.isFlare()) continue;

            // Skip SLAP-ER torps - defense interacting with them causes bugs in DDA mirror matches
            if ("XLII_SLAP-ER_torp".equals(missile.getProjectileSpecId())) continue;

            // The missile's own owner, not its source's: a destroyed launcher becomes owner 100,
            // which would make a friendly missile it left behind read as hostile.
            if (missile.getSource() == null || missile.getOwner() == owner) continue;

            if (!(missile.getUnwrappedMissileAI() instanceof GuidedMissileAI)) continue;

            // Check if missile is within range using squared distance (avoids expensive sqrt)
            float distSq = MathUtils.getDistanceSquared(shipLocation, missile.getLocation());
            if (distSq > defenseRangeSq) continue;

            if (state.processed.add(missile)) {
                // Roll chance to affect this missile (boosted if upgrade hullmod is also installed)
                float effectiveChance = MISSILE_AFFECT_CHANCE;
                if (ship.getVariant().hasHullMod(UPGRADE_HULLMOD_ID)) {
                    effectiveChance = Math.min(1f, effectiveChance + UPGRADE_CHANCE_BONUS);
                }
                if (Math.random() <= effectiveChance) {
                    state.locked.add(missile);
                }
            }

            if (state.locked.contains(missile)) {
                inRangeLockedNow.add(missile);
            }
        }

        // Leaving range (or dying) at any point resets dwell progress. The lock itself is kept, so
        // a missile that comes back in range dwells again without a new roll.
        state.dwell.keySet().removeIf(m -> !inRangeLockedNow.contains(m));

        for (MissileAPI missile : inRangeLockedNow) {
            if (XLII_MissileHijackStats.advanceDwell(missile, ship, state.dwell, amount)) {
                missile.setEccmChanceOverride(1f);
                state.locked.remove(missile);
                state.jammedHold.put(missile, XLII_MissileHijackStats.JAMMED_HOLD_TIME);
            }
        }
    }

    private static class ShipState {
        // Every missile rolled so far, so each is only rolled once; locked holds those that passed.
        final Set<MissileAPI> processed = new HashSet<>();
        final Set<MissileAPI> locked = new HashSet<>();
        final Map<MissileAPI, Float> dwell = new HashMap<>();
        // Just-converted missiles and the seconds their closed marker has left on screen
        final Map<MissileAPI, Float> jammedHold = new HashMap<>();
    }

    /**
     * Engine-scoped missile defense state for every ship with this hullmod, and the renderer for their
     * lock markers. Ships are pruned here because advanceInCombat stops being called for one that
     * retreats or Transverse Jumps out, which would otherwise leave its markers frozen on screen.
     */
    private static class MissileDefenseManager extends BaseCombatLayeredRenderingPlugin {

        private static final String ENGINE_KEY = "XLII_fortysecond_missile_defense";
        private static final EnumSet<CombatEngineLayers> LAYERS = EnumSet.of(CombatEngineLayers.ABOVE_SHIPS_AND_MISSILES_LAYER);

        private final Map<ShipAPI, ShipState> ships = new HashMap<>();
        private SpriteAPI pickedSprite;
        private SpriteAPI jammedSprite;

        static MissileDefenseManager getOrCreate(CombatEngineAPI engine) {
            MissileDefenseManager mgr = (MissileDefenseManager) engine.getCustomData().get(ENGINE_KEY);
            if (mgr == null) {
                mgr = new MissileDefenseManager();
                engine.getCustomData().put(ENGINE_KEY, mgr);
                engine.addLayeredRenderingPlugin(mgr);
            }
            return mgr;
        }

        void register(ShipAPI ship) {
            ships.computeIfAbsent(ship, k -> new ShipState());
        }

        @Override
        public void advance(float amount) {
            CombatEngineAPI engine = Global.getCombatEngine();
            if (engine == null || engine.isPaused()) return;

            Iterator<Map.Entry<ShipAPI, ShipState>> it = ships.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<ShipAPI, ShipState> entry = it.next();
                ShipAPI ship = entry.getKey();
                if (!ship.isAlive() || !engine.isEntityInPlay(ship)) {
                    it.remove();
                    continue;
                }
                advanceMissileDefense(engine, ship, entry.getValue(), amount);
            }
        }

        @Override
        public EnumSet<CombatEngineLayers> getActiveLayers() {
            return LAYERS;
        }

        @Override
        public float getRenderRadius() {
            return Float.MAX_VALUE;
        }

        @Override
        public void render(CombatEngineLayers layer, ViewportAPI viewport) {
            CombatEngineAPI engine = Global.getCombatEngine();
            if (engine == null) return;

            if (pickedSprite == null) {
                pickedSprite = Global.getSettings().getSprite(XLII_MissileHijackStats.MARKER_SPRITE_CATEGORY, XLII_MissileHijackStats.PICKED_SPRITE_ID);
                jammedSprite = Global.getSettings().getSprite(XLII_MissileHijackStats.MARKER_SPRITE_CATEGORY, XLII_MissileHijackStats.JAMMED_SPRITE_ID);
            }
            pickedSprite.setSize(XLII_MissileHijackStats.MARKER_SIZE, XLII_MissileHijackStats.MARKER_SIZE);
            pickedSprite.setColor(MARKER_COLOR);
            pickedSprite.setAlphaMult(viewport.getAlphaMult());
            pickedSprite.setAdditiveBlend();
            jammedSprite.setColor(MARKER_COLOR);
            jammedSprite.setAlphaMult(viewport.getAlphaMult());
            jammedSprite.setAdditiveBlend();

            for (Map.Entry<ShipAPI, ShipState> shipEntry : ships.entrySet()) {
                int shipOwner = shipEntry.getKey().getOwner();
                ShipState state = shipEntry.getValue();
                // Brackets on every missile holding a lock, in range or not; the diamond only
                // while it dwells. A lock outlives the missile burning out, hence the fizzle check.
                for (MissileAPI missile : state.locked) {
                    if (missile.isFading() || missile.isFizzling() || !engine.isEntityInPlay(missile) || missile.getOwner() == shipOwner) continue;

                    Vector2f loc = missile.getLocation();
                    pickedSprite.renderAtCenter(loc.x, loc.y);

                    Float dwell = state.dwell.get(missile);
                    if (dwell == null) continue;

                    float size = XLII_MissileHijackStats.getJammedMarkerSize(missile, dwell);
                    jammedSprite.setSize(size, size);
                    jammedSprite.renderAtCenter(loc.x, loc.y);
                }
            }

            // Just-converted missiles: the closed marker, held in green
            pickedSprite.setColor(XLII_MissileHijackStats.JAMMED_COLOR);
            jammedSprite.setColor(XLII_MissileHijackStats.JAMMED_COLOR);
            jammedSprite.setSize(XLII_MissileHijackStats.MARKER_SIZE, XLII_MissileHijackStats.MARKER_SIZE);
            for (ShipState state : ships.values()) {
                for (MissileAPI missile : state.jammedHold.keySet()) {
                    if (missile.isFading() || !engine.isEntityInPlay(missile)) continue;

                    Vector2f loc = missile.getLocation();
                    pickedSprite.renderAtCenter(loc.x, loc.y);
                    jammedSprite.renderAtCenter(loc.x, loc.y);
                }
            }
        }
    }

    @Override
    public String getDescriptionParam(int index, HullSize hullSize) {
        if (index == 0) return "" + combatMag.get(HullSize.FRIGATE).intValue();
        if (index == 1) return "" + combatMag.get(HullSize.DESTROYER).intValue();
        if (index == 2) return "" + combatMag.get(HullSize.CRUISER).intValue();
        if (index == 3) return "" + combatMag.get(HullSize.CAPITAL_SHIP).intValue();
        if (index == 4) return Math.round((1f - PROFILE_MULT) * 100f) + "%";
        if (index == 5) return Math.round(MISSILE_AFFECT_CHANCE * 100f) + "%";
        return null;
    }

    @Override
    public boolean shouldAddDescriptionToTooltip(HullSize hullSize, ShipAPI ship, boolean isForModSpec) {
        return false;
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        float opad = 10f;
        Color h = Misc.getHighlightColor();

        tooltip.addPara("XLII custom hulls have a number of shared properties.", opad);

        addTransverseJumpTooltipSection(tooltip, opad, h);

        tooltip.addSectionHeading("Sensors & Detection", Alignment.MID, opad);
        tooltip.addPara("Increases ship's in-combat vision range by %s/%s/%s/%s and reduces sensor profile by %s.",
                opad, h,
                combatMag.get(HullSize.FRIGATE).intValue() + "",
                combatMag.get(HullSize.DESTROYER).intValue() + "",
                combatMag.get(HullSize.CRUISER).intValue() + "",
                combatMag.get(HullSize.CAPITAL_SHIP).intValue() + "",
                Math.round((1f - PROFILE_MULT) * 100f) + "%");

        tooltip.addSectionHeading("Missile Defense", Alignment.MID, opad);
        tooltip.addPara("Ship has a %s chance to lock onto incoming guided missiles within range, converting and redirecting them toward the ship's target after %s (extended by the missile's ECCM). Unguided missiles are unaffected.",
                opad, h,
                Math.round(MISSILE_AFFECT_CHANCE * 100f) + "%",
                XLII_MissileHijackStats.DWELL_THRESHOLD + "s");

        tooltip.addSectionHeading("Maintenance", new Color(255,100,0) , new Color(105,40,0,175) , Alignment.MID, opad);
        tooltip.addPara("XLII custom hulls require excessive maintenance and do not stand up well under the rigours of prolonged engagements.", opad);

        tooltip.addPara("Increases the rate of in-combat CR decay after peak performance time runs out by %s.",
                opad, h,
                (int) DEGRADE_INCREASE_PERCENT + "%");
    }

    @Override
    public int getDisplaySortOrder() {
        return 1;
    }

    @Override
    public int getDisplayCategoryIndex() {
        return 0;
    }
}