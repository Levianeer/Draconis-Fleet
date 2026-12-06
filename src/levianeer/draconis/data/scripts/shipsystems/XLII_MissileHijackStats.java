package levianeer.draconis.data.scripts.shipsystems;

import java.awt.Color;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fs.starfarer.api.graphics.SpriteAPI;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lazywizard.lazylib.combat.CombatUtils;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector2f;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CollisionClass;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.GuidedMissileAI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;

public class XLII_MissileHijackStats extends BaseShipSystemScript {

    private static final float DISABLE_RADIUS = 1500f;

    private static final float ROTATION_SPEED = 0f; // degrees per second
    private static final Color RING_COLOR = new Color(255, 90, 165, 40);
    private static final Color CONVERSION_COLOR = new Color(50, 255, 50, 155);

    // Two-stage target-lock marker, drawn on each missile currently dwelling in range: the
    // picked brackets stay at MARKER_SIZE, and the jammed diamond closes in from
    // MARKER_START_SIZE_MULT times that as the missile's own dwell timer fills, nesting
    // inside the brackets exactly as it completes and the missile converts. The closed marker
    // then stays on the converted missile for JAMMED_HOLD_TIME in JAMMED_COLOR, so it is on
    // screen long enough to read as closed.
    // Sprites, sizes and the hold are shared with XLII_FortySecond's passive missile defense.
    public static final String MARKER_SPRITE_CATEGORY = "fx";
    public static final String PICKED_SPRITE_ID = "XLII_msl_picked";
    public static final String JAMMED_SPRITE_ID = "XLII_msl_jammed";
    private static final Color MARKER_COLOR = new Color(255, 90, 165, 200);
    public static final float MARKER_SIZE = 64f; // bracket size, tune in-game
    private static final float MARKER_START_SIZE_MULT = 2.5f;
    public static final float JAMMED_HOLD_TIME = 1f;
    public static final Color JAMMED_COLOR = new Color(50, 255, 50, 200);

    // Seconds a missile must stay continuously in range (while the system is ACTIVE)
    // before it converts. Leaving range at any point resets its progress to zero.
    // Scaled up per-missile by ECCM rating - see getDwellThreshold().
    public static final float DWELL_THRESHOLD = 0.75f;

    // Converted missiles get this multiple of their original max flight time as fresh
    // remaining flight time, on top of the plain 1:1 reset - the dwell delay already eats
    // into their original flight time, so a straight reset isn't enough for them to
    // reliably reach a newly-assigned target.
    private static final float CONVERSION_FLIGHT_TIME_MULT = 1.5f;
    private static final String ORIGINAL_FLIGHT_TIME_KEY = "XLII_hijack_original_flight_time";

    private SpriteAPI ringSprite = null;
    private SpriteAPI pickedSprite = null;
    private SpriteAPI jammedSprite = null;
    private boolean textDisplayed = false;
    private final Map<MissileAPI, Float> missileDwellTime = new HashMap<>();
    // Just-converted missiles and the seconds their closed marker has left on screen
    private final Map<MissileAPI, Float> jammedHold = new HashMap<>();

    public static Color TEXT_COLOR = new Color(200, 200, 200);

    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        ShipAPI ship = (ShipAPI) stats.getEntity();
        if (ship == null || ship.isHulk()) {
            missileDwellTime.clear();
            jammedHold.clear();
            return;
        }

        float effectiveDisableRadius = DISABLE_RADIUS;
        if (ship.isFighter()) {
            effectiveDisableRadius = DISABLE_RADIUS * 0.25f;
        }

        if (state == State.ACTIVE && !textDisplayed) {
            ship.getFluxTracker().showOverloadFloatyIfNeeded("Jamming!", TEXT_COLOR, 1f, true);
            textDisplayed = true;
        }

        // Animated ring: grows in on IN and fades out on OUT, scaled by effectLevel.
        if (effectLevel > 0f) {
            drawScreenSpaceRing(ship, effectiveDisableRadius, effectLevel);
        }

        // Static ring at the system's true max range - unaffected by effectLevel,
        // constant for the whole IN/ACTIVE/OUT window so the full engagement zone
        // is visible immediately instead of only once chargeup finishes.
        boolean systemActive = state == State.IN || state == State.ACTIVE || state == State.OUT;
        if (systemActive) {
            drawScreenSpaceRing(ship, effectiveDisableRadius, 1f);
        }

        if (state == State.ACTIVE) {
            trackAndConvertMissiles(ship, effectiveDisableRadius);
        } else {
            missileDwellTime.clear();
        }

        // Outside ACTIVE too, so a missile converted as the system winds down keeps its marker
        advanceJammedHold(jammedHold, Global.getCombatEngine().getElapsedInLastFrame());
        drawMissileMarkers();
    }

    // Rendered in screen space so it's pixel-perfect at any zoom level. sizeFraction
    // scales the radius: pass effectLevel for the animated ring, 1f for the static one.
    private void drawScreenSpaceRing(ShipAPI ship, float effectiveDisableRadius, float sizeFraction) {
        CombatEngineAPI engine = Global.getCombatEngine();
        ViewportAPI view = engine.getViewport();
        Vector2f loc = ship.getLocation();
        if (!view.isNearViewport(loc, effectiveDisableRadius)) return;

        float screenScale = Global.getSettings().getScreenScaleMult();
        float radius = (effectiveDisableRadius + ship.getCollisionRadius()) * 2f * screenScale * sizeFraction / view.getViewMult();
        float angle = engine.getTotalElapsedTime(false) * ROTATION_SPEED;
        if (ringSprite == null) ringSprite = Global.getSettings().getSprite("fx", "XLII_jammer_ring");
        ringSprite.setSize(radius, radius);
        ringSprite.setColor(RING_COLOR);
        ringSprite.setAdditiveBlend();
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glViewport(0, 0, Display.getWidth(), Display.getHeight());
        GL11.glOrtho(0, Display.getWidth(), 0, Display.getHeight(), -1, 1);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        ringSprite.setAngle(angle);
        ringSprite.renderAtCenter(
                view.convertWorldXtoScreenX(loc.x) * screenScale,
                view.convertWorldYtoScreenY(loc.y) * screenScale
        );
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    private void trackAndConvertMissiles(ShipAPI ship, float effectiveDisableRadius) {
        float elapsed = Global.getCombatEngine().getElapsedInLastFrame();

        List<MissileAPI> nearbyMissiles = CombatUtils.getMissilesWithinRange(ship.getLocation(), effectiveDisableRadius);
        Set<MissileAPI> inRangeNow = new HashSet<>();
        for (MissileAPI missile : nearbyMissiles) {
            // The missile's own owner, not its source's: a destroyed launcher becomes owner 100,
            // which would make a friendly missile it left behind read as hostile.
            if (missile.getSource() == null || missile.getOwner() == ship.getOwner()) continue;
            if (missile.isFading()) continue;
            if (missile.isFizzling()) continue;
            if (missile.isFlare()) continue;
            inRangeNow.add(missile);
        }

        // Leaving range (or dying) at any point breaks the lock and resets progress.
        missileDwellTime.keySet().removeIf(m -> !inRangeNow.contains(m));

        for (MissileAPI missile : inRangeNow) {
            if (advanceDwell(missile, ship, missileDwellTime, elapsed)) {
                jammedHold.put(missile, JAMMED_HOLD_TIME);
            }
        }
    }

    /**
     * Advances one in-range missile's dwell timer and converts it once the timer fills. Shared with
     * XLII_FortySecond's passive missile defense, which keeps its own dwell map.
     *
     * @return true on the frame the missile converts
     */
    public static boolean advanceDwell(MissileAPI missile, ShipAPI ship, Map<MissileAPI, Float> dwellTimes, float elapsed) {
        float threshold = getDwellThreshold(missile);
        float dwell = dwellTimes.getOrDefault(missile, 0f) + elapsed;
        if (dwell < threshold) {
            dwellTimes.put(missile, dwell);
            return false;
        }

        CombatEntityAPI redirectTarget = pickRedirectTarget(ship);
        if (redirectTarget == null) {
            // Ready to convert but nothing to redirect at yet - hold at the
            // threshold and retry next frame instead of losing the lock.
            dwellTimes.put(missile, threshold);
            return false;
        }

        hijackMissile(missile, ship, redirectTarget);
        dwellTimes.remove(missile);
        return true;
    }

    // The ship's own target when that is a live enemy (the player can have an ally or a hulk
    // selected), otherwise the nearest enemy, preferring real ships over fighters and drones.
    private static CombatEntityAPI pickRedirectTarget(ShipAPI ship) {
        ShipAPI shipTarget = ship.getShipTarget();
        if (shipTarget != null && shipTarget.isAlive() && shipTarget.getOwner() != ship.getOwner()) {
            return shipTarget;
        }

        ShipAPI nearestShip = null;
        ShipAPI nearestSmallCraft = null;
        float nearestShipDistSq = Float.MAX_VALUE;
        float nearestSmallCraftDistSq = Float.MAX_VALUE;
        for (ShipAPI enemy : AIUtils.getEnemiesOnMap(ship)) {
            // DEM beam drones count as enemy ships but can't be collided with
            if (enemy.getCollisionClass() == CollisionClass.NONE) continue;

            float distSq = MathUtils.getDistanceSquared(ship.getLocation(), enemy.getLocation());
            if (enemy.isFighter() || enemy.isDrone()) {
                if (distSq < nearestSmallCraftDistSq) {
                    nearestSmallCraftDistSq = distSq;
                    nearestSmallCraft = enemy;
                }
            } else if (distSq < nearestShipDistSq) {
                nearestShipDistSq = distSq;
                nearestShip = enemy;
            }
        }
        return nearestShip != null ? nearestShip : nearestSmallCraft;
    }

    // Missiles with a better ECCM rating resist the jam signal longer, so their dwell
    // timer takes proportionally longer to fill. 0 ECCM chance is the plain DWELL_THRESHOLD;
    // 1.0 (full ECCM resistance) doubles it.
    public static float getDwellThreshold(MissileAPI missile) {
        return DWELL_THRESHOLD * (1f + missile.getECCMChance());
    }

    // Size of the jammed diamond at this point in a missile's dwell: MARKER_START_SIZE_MULT
    // times MARKER_SIZE as the dwell starts, down to MARKER_SIZE as it completes.
    public static float getJammedMarkerSize(MissileAPI missile, float dwell) {
        float progress = Math.min(1f, dwell / getDwellThreshold(missile));
        return MARKER_SIZE * (MARKER_START_SIZE_MULT - (MARKER_START_SIZE_MULT - 1f) * progress);
    }

    // Counts down the hold on each just-converted missile's marker and drops it once that is up.
    public static void advanceJammedHold(Map<MissileAPI, Float> jammedHold, float elapsed) {
        jammedHold.replaceAll((missile, remaining) -> remaining - elapsed);
        jammedHold.values().removeIf(remaining -> remaining <= 0f);
    }

    // Each tracked missile has its own dwell progress, so its diamond closes in
    // independently of the others. Redrawn fresh every frame from live dwell time.
    private void drawMissileMarkers() {
        if (missileDwellTime.isEmpty() && jammedHold.isEmpty()) return;

        CombatEngineAPI engine = Global.getCombatEngine();
        ViewportAPI view = engine.getViewport();
        float screenScale = Global.getSettings().getScreenScaleMult();
        if (pickedSprite == null) pickedSprite = Global.getSettings().getSprite(MARKER_SPRITE_CATEGORY, PICKED_SPRITE_ID);
        if (jammedSprite == null) jammedSprite = Global.getSettings().getSprite(MARKER_SPRITE_CATEGORY, JAMMED_SPRITE_ID);
        float pickedSize = MARKER_SIZE * screenScale / view.getViewMult();
        pickedSprite.setSize(pickedSize, pickedSize);
        pickedSprite.setColor(MARKER_COLOR);
        pickedSprite.setAdditiveBlend();
        jammedSprite.setColor(MARKER_COLOR);
        jammedSprite.setAdditiveBlend();

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glViewport(0, 0, Display.getWidth(), Display.getHeight());
        GL11.glOrtho(0, Display.getWidth(), 0, Display.getHeight(), -1, 1);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        for (Map.Entry<MissileAPI, Float> entry : missileDwellTime.entrySet()) {
            MissileAPI missile = entry.getKey();
            if (missile.isFading() || !engine.isEntityInPlay(missile)) continue;
            float jammedSize = getJammedMarkerSize(missile, entry.getValue()) * screenScale / view.getViewMult();
            jammedSprite.setSize(jammedSize, jammedSize);
            // Missiles can be well outside the camera viewport while still within the
            // (much larger) hijack range, unlike the ship-anchored ring above - GL
            // clips off-screen sprites for free, so skip the viewport pre-check here.
            float x = view.convertWorldXtoScreenX(missile.getLocation().x) * screenScale;
            float y = view.convertWorldYtoScreenY(missile.getLocation().y) * screenScale;
            pickedSprite.renderAtCenter(x, y);
            jammedSprite.renderAtCenter(x, y);
        }

        // Just-converted missiles: the closed marker, held in green
        pickedSprite.setColor(JAMMED_COLOR);
        jammedSprite.setColor(JAMMED_COLOR);
        jammedSprite.setSize(pickedSize, pickedSize);
        for (MissileAPI missile : jammedHold.keySet()) {
            if (missile.isFading() || !engine.isEntityInPlay(missile)) continue;
            float x = view.convertWorldXtoScreenX(missile.getLocation().x) * screenScale;
            float y = view.convertWorldYtoScreenY(missile.getLocation().y) * screenScale;
            pickedSprite.renderAtCenter(x, y);
            jammedSprite.renderAtCenter(x, y);
        }
        GL11.glPopMatrix();
        GL11.glPopAttrib();
    }

    private static void hijackMissile(MissileAPI missile, ShipAPI ship, CombatEntityAPI redirectTarget) {
        missile.setOwner(ship.getOwner());
        missile.setSource(ship);

        // Set collision class to prevent friendly fire while still hitting enemies
        missile.setCollisionClass(CollisionClass.MISSILE_NO_FF);

        if (missile.getAI() instanceof GuidedMissileAI ai) {
            ai.setTarget(redirectTarget);
        }

        missile.setFacing(VectorUtils.getAngle(missile.getLocation(), redirectTarget.getLocation()));

        // Missiles with fizzleOnReachingWeaponRange flame out by distance from their start point, so
        // restart that from here or the new target is usually out of reach. Copied because setStart
        // keeps the reference and getLocation() is the live position.
        missile.setStart(new Vector2f(missile.getLocation()));

        // Fresh flight time scaled by CONVERSION_FLIGHT_TIME_MULT to offset time already spent dwelling (see field doc above).
        // Scaled from the max flight time before the first conversion, so a missile converted back
        // and forth in a mirror match doesn't compound the bonus.
        Float originalMaxFlightTime = (Float) missile.getCustomData().get(ORIGINAL_FLIGHT_TIME_KEY);
        if (originalMaxFlightTime == null) {
            originalMaxFlightTime = missile.getMaxFlightTime();
            missile.setCustomData(ORIGINAL_FLIGHT_TIME_KEY, originalMaxFlightTime);
        }
        float elapsedTime = missile.getFlightTime();
        missile.setMaxFlightTime(elapsedTime + originalMaxFlightTime * CONVERSION_FLIGHT_TIME_MULT);

        spawnConversionParticle(missile.getLocation());
    }

    @Override
    public void unapply(MutableShipStatsAPI stats, String id) {
        textDisplayed = false;
        missileDwellTime.clear();
        jammedHold.clear();
    }

    private static void spawnConversionParticle(Vector2f location) {
        float angle = 0f;

        Global.getCombatEngine().addHitParticle(
                location,
                new Vector2f((float) Math.cos(Math.toRadians(angle)), (float) Math.sin(Math.toRadians(angle))),
                10f,
                1f,
                0.1f,
                CONVERSION_COLOR
        );
    }

    public StatusData getStatusData(int index, State state, float effectLevel) {
        if (index == 0) {
            return new StatusData("Hijacking Enemy Missiles!", false);
        }
        return null;
    }
}
