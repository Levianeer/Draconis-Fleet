package levianeer.draconis.data.scripts.shipsystems;

import java.awt.Color;
import java.util.List;

import com.fs.starfarer.api.graphics.SpriteAPI;
import org.lazywizard.lazylib.combat.CombatUtils;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.vector.Vector2f;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipwideAIFlags.AIFlags;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.util.Misc;

import static com.fs.starfarer.api.combat.CollisionClass.NONE;

public class XLII_ECM_StrikeStats extends BaseShipSystemScript {

    private static final float MAX_RANGE = 1500f;
    private static final float AOE_RADIUS = 250f;

    private static final float ROTATION_SPEED = 5f; // degrees per second
    private static final float SPRITE_ALIGNMENT_SCALE = 512f / 448f; // ring art is smaller than PNG bounds
    private static final Color RING_COLOR = new Color(255, 165, 90, 55);
    private static final Color LINK_LINE_COLOR = new Color(255, 165, 90, 200);
    private static final float LINK_LINE_THICKNESS = 10f;

    public static Color TEXT_COLOR = new Color(200, 200, 200);

    private SpriteAPI ringSprite = null;
    private SpriteAPI lineSprite = null;
    private boolean textDisplayed = false;
    private Vector2f lockedTarget = null;

    public static float getRange(ShipAPI ship) {
        if (ship == null) return MAX_RANGE;
        return ship.getMutableStats().getSystemRangeBonus().computeEffective(MAX_RANGE);
    }

    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        ShipAPI ship = (ShipAPI) stats.getEntity();
        if (ship == null) return;

        if (effectLevel > 0f && lockedTarget == null) {
            lockedTarget = resolveTargetPoint(ship);
        }
        if (lockedTarget == null) return;

        if (state == State.ACTIVE && !textDisplayed) {
            ship.getFluxTracker().showOverloadFloatyIfNeeded("Jamming!", TEXT_COLOR, 1f, true);
            textDisplayed = true;
        }

        // Ring FX: rendered in screen space so it's pixel-perfect at any zoom level.
        // effectLevel fades the ring in on IN and out on OUT.
        if (effectLevel > 0f) {
            CombatEngineAPI engine = Global.getCombatEngine();
            ViewportAPI view = engine.getViewport();
            if (view.isNearViewport(lockedTarget, AOE_RADIUS)) {
                float screenScale = Global.getSettings().getScreenScaleMult();
                float radius = AOE_RADIUS * 2f * SPRITE_ALIGNMENT_SCALE * screenScale * effectLevel / view.getViewMult();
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
                        view.convertWorldXtoScreenX(lockedTarget.x) * screenScale,
                        view.convertWorldYtoScreenY(lockedTarget.y) * screenScale
                );
                renderLinkLine(ship, view, screenScale, effectLevel);
                GL11.glPopMatrix();
                GL11.glPopAttrib();
            }
        }

        // Missile disable logic - use spatial query instead of iterating all missiles
        int enemyOwner = ship.getOwner() == 0 ? 1 : 0;
        List<MissileAPI> nearbyMissiles = CombatUtils.getMissilesWithinRange(lockedTarget, AOE_RADIUS);
        for (MissileAPI missile : nearbyMissiles) {
            // The missile's own owner rather than its source's - the source ship can die mid-flight and
            // become a neutral (owner 100) hulk while its missiles keep their side. Must be the enemy
            // owner specifically, not just "not mine", so missiles already jammed to owner 100 below
            // aren't jammed again every frame.
            if (missile.getSource() != null && missile.getOwner() == enemyOwner) {
                missile.setDamageAmount(0);
                missile.setOwner(100);
                missile.setMissileAI(null);
                missile.setCollisionClass(NONE);
                missile.flameOut();
                spawnHitParticle(missile.getLocation());
            }
        }
    }

    private Vector2f resolveTargetPoint(ShipAPI ship) {
        Vector2f target = ship.getMouseTarget();
        if (ship.getShipAI() != null && ship.getAIFlags().hasFlag(AIFlags.SYSTEM_TARGET_COORDS)) {
            target = (Vector2f) ship.getAIFlags().getCustom(AIFlags.SYSTEM_TARGET_COORDS);
        }
        if (target == null) return null;

        float dist = Misc.getDistance(ship.getLocation(), target);
        float max = getRange(ship) + ship.getCollisionRadius();
        if (dist > max) {
            float dir = Misc.getAngleInDegrees(ship.getLocation(), target);
            target = Misc.getUnitVectorAtDegreeAngle(dir);
            target.scale(max);
            Vector2f.add(target, ship.getLocation(), target);
        }
        return new Vector2f(target);
    }

    @Override
    public void unapply(MutableShipStatsAPI stats, String id) {
        textDisplayed = false;
        lockedTarget = null;
    }

    // Straight glowing line from the ship to the locked target, drawn as a stretched quad in the
    // same screen-space pass as the ring so it tracks the ship and fades in/out with effectLevel.
    private void renderLinkLine(ShipAPI ship, ViewportAPI view, float screenScale, float effectLevel) {
        Vector2f from = new Vector2f(
                view.convertWorldXtoScreenX(ship.getLocation().x) * screenScale,
                view.convertWorldYtoScreenY(ship.getLocation().y) * screenScale
        );
        Vector2f to = new Vector2f(
                view.convertWorldXtoScreenX(lockedTarget.x) * screenScale,
                view.convertWorldYtoScreenY(lockedTarget.y) * screenScale
        );

        Vector2f dir = Vector2f.sub(to, from, new Vector2f());
        if (dir.lengthSquared() < 1f) return;
        dir.normalise();
        Vector2f perp = new Vector2f(-dir.y, dir.x);
        float halfThickness = LINK_LINE_THICKNESS * 0.5f * screenScale * effectLevel / view.getViewMult();
        perp.scale(halfThickness);

        if (lineSprite == null) lineSprite = Global.getSettings().getSprite("fx", "XLII_beam_contrail");
        lineSprite.setColor(LINK_LINE_COLOR);
        lineSprite.setAlphaMult(effectLevel);
        lineSprite.setAdditiveBlend();
        lineSprite.renderWithCorners(
                from.x - perp.x, from.y - perp.y,
                from.x + perp.x, from.y + perp.y,
                to.x + perp.x, to.y + perp.y,
                to.x - perp.x, to.y - perp.y
        );
    }

    private void spawnHitParticle(Vector2f location) {
        float angle = 0f;

        Global.getCombatEngine().addHitParticle(
                location,
                new Vector2f((float) Math.cos(Math.toRadians(angle)), (float) Math.sin(Math.toRadians(angle))),
                10f,
                1f,
                0.1f,
                new Color(255, 140, 50, 155)
        );
    }

    public StatusData getStatusData(int index, State state, float effectLevel) {
        if (index == 0) {
            return new StatusData("Jamming Enemy Missiles!", false);
        }
        return null;
    }

    @Override
    public boolean isUsable(com.fs.starfarer.api.combat.ShipSystemAPI system, ShipAPI ship) {
        return ship.getMouseTarget() != null;
    }
}
