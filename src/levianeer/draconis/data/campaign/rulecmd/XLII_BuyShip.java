package levianeer.draconis.data.campaign.rulecmd;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemKeys;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import levianeer.draconis.data.campaign.characters.XLII_PersonEmilAugust;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin.CustomRepImpact;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin.RepActionEnvelope;
import com.fs.starfarer.api.impl.campaign.CoreReputationPlugin.RepActions;
import com.fs.starfarer.api.impl.campaign.rulecmd.AddRemoveCommodity;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc;
import org.apache.log4j.Logger;

import java.util.List;
import java.util.Map;

@SuppressWarnings("unused")
public class XLII_BuyShip extends BaseCommandPlugin {
    private static final Logger log = Global.getLogger(XLII_BuyShip.class);
    private static final int WING_BUNDLE_SIZE = 3;

    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        if (params.isEmpty()) {
            return false;
        }

        String variantId = params.get(0).getString(memoryMap);
        String factionId = "XLII_draconis";
        float minRep = 0.5f;

        // Get the ship/wing base value dynamically by creating a temporary fleet member
        // Try as fighter wing first, then as ship
        int cost = 0;
        FleetMemberAPI tempMember = null;
        boolean isWing = false;

        try {
            tempMember = Global.getFactory().createFleetMember(FleetMemberType.FIGHTER_WING, variantId);
            cost = (int) Global.getSettings().getFighterWingSpec(variantId).getBaseValue() * WING_BUNDLE_SIZE;
            isWing = true;
            log.info("XLII_BuyShip: Successfully identified " + variantId + " as fighter wing");
        } catch (RuntimeException e) {
            // Not a fighter wing - try as hull ID (ships from admiral store are stored by hull ID)
            try {
                ShipHullSpecAPI hull = Global.getSettings().getHullSpec(variantId);
                if (hull != null) {
                    ShipVariantAPI emptyVariant = Global.getSettings()
                            .createEmptyVariant(variantId + "_store_purchase", hull);
                    tempMember = Global.getFactory().createFleetMember(FleetMemberType.SHIP, emptyVariant);
                    cost = (int) tempMember.getBaseValue();
                    log.info("XLII_BuyShip: Successfully identified " + variantId + " as hull ID");
                }
            } catch (Exception e2) {
                log.debug("XLII_BuyShip: hull path failed for " + variantId + " (" + e2.getMessage() + ")");
            }
            // Fall back to variant ID if hull path didn't yield a member
            if (tempMember == null) {
                try {
                    tempMember = Global.getFactory().createFleetMember(FleetMemberType.SHIP, variantId);
                    cost = (int) tempMember.getBaseValue();
                    log.info("XLII_BuyShip: Successfully identified " + variantId + " as ship variant");
                } catch (Exception e2) {
                    log.warn("XLII_BuyShip: Could not retrieve cost for variant: " + variantId, e2);
                    dialog.getTextPanel().addPara("Error: Could not find ship or wing variant '" + variantId + "'.");
                    return false;
                }
            }
        }

        float repCost;
        if (isWing) {
            // Fighter wings cost 1 reputation point per wing in the bundle
            repCost = -0.03f;
        } else {
            repCost = getReputationCostByHullSize(tempMember);
        }

        // Extended Mode raises the price, not how fast August warms to the player, so his
        // personal favor is still earned from the unscaled standing cost. Wings are skipped:
        // their base value is already scaled (see XLII_AdmiralStore#getExtShipMult).
        float baseRepCost = repCost;
        if (!isWing) {
            float extMult = XLII_AdmiralStore.getExtShipMult(tempMember.getHullSpec().getHullSize());
            cost = (int) (cost * extMult);
            repCost *= XLII_AdmiralStore.getExtShipRepMult();
        }

        if (Global.getSector().getPlayerFleet().getCargo().getCredits().get() < cost) {
            String itemType = isWing ? "wing" : "ship";
            dialog.getTextPanel().addPara("Insufficient credits. This " + itemType + " costs " + Misc.getDGSCredits(cost) + ".");
            log.info("XLII_BuyShip: Purchase denied - insufficient credits for " + variantId);
            setPurchaseFailed(memoryMap, "credits");
            return false;
        }

        float currentRep = Global.getSector().getPlayerFaction().getRelationship(factionId);
        float newRep = currentRep + repCost; // repCost is negative, so this decreases rep
        // Compared in whole points: standing drifts in float, and a purchase that lands exactly
        // on the floor (the fifth capital from 100 standing in Extended Mode) must go through.
        if (Math.round(newRep * 100) < Math.round(minRep * 100)) {
            dialog.getTextPanel().addPara("This purchase would reduce your standing with the Draconis Defense Alliance too much. " +
                    "(Current: " + Misc.getRoundedValueMaxOneAfterDecimal(currentRep) +
                    ", After purchase: " + Misc.getRoundedValueMaxOneAfterDecimal(newRep) +
                    ", Minimum allowed: " + Misc.getRoundedValueMaxOneAfterDecimal(minRep) + ")");
            log.info("XLII_BuyShip: Purchase denied - reputation would drop too low for " + variantId);
            setPurchaseFailed(memoryMap, "rep");
            return false;
        }

        setPurchaseFailed(memoryMap, null);

        AddRemoveCommodity.addCreditsLossText(cost, dialog.getTextPanel());
        Global.getSector().getPlayerFleet().getCargo().getCredits().subtract(cost);

        FactionAPI faction = Global.getSector().getFaction(factionId);
        Global.getSector().getPlayerFaction().adjustRelationship(factionId, repCost);

        // Rounded, not truncated: a scaled cost can land just under the whole point (-0.02f * 5 does)
        int repChange = Math.round(repCost * 100);
        dialog.getTextPanel().addPara("Lost " + Math.abs(repChange) + " reputation with " + faction.getDisplayName() + ".",
                Misc.getNegativeHighlightColor(),
                "" + Math.abs(repChange));

        if (isWing) {
            // Wings are added to cargo, not fleet, in bundles of WING_BUNDLE_SIZE
            Global.getSector().getPlayerFleet().getCargo().addFighters(variantId, WING_BUNDLE_SIZE);
            log.info("XLII_BuyShip: Successfully purchased " + WING_BUNDLE_SIZE + "x wing " + variantId +
                     " for " + cost + " credits and " + Math.abs(repChange) + " reputation (added to cargo)");
        } else {
            Global.getSector().getPlayerFleet().getFleetData().addFleetMember(tempMember);
            log.info("XLII_BuyShip: Successfully purchased ship " + variantId +
                     " for " + cost + " credits and " + Math.abs(repChange) + " reputation (added to fleet)");
        }

        adjustAdmiralReputation(baseRepCost, dialog);

        // Update portrait immediately if rep threshold crossed
        XLII_PersonEmilAugust.updatePortrait();

        return true;
    }

    /**
     * Records whether the purchase was denied, so rules.csv can branch the
     * XLII_AdmiralNarrative fired after this command instead of always
     * playing a "sale completed" flavor line regardless of outcome.
     * @param reason "credits", "rep", or null to clear (purchase succeeded)
     */
    private void setPurchaseFailed(Map<String, MemoryAPI> memoryMap, String reason) {
        MemoryAPI memory = memoryMap.get(MemKeys.LOCAL);
        if (memory == null) return;
        if (reason == null) {
            memory.set("$XLII_store_purchase_failed", false, 0);
            memory.unset("$XLII_store_purchase_fail_reason");
        } else {
            memory.set("$XLII_store_purchase_failed", true, 0);
            memory.set("$XLII_store_purchase_fail_reason", reason, 0);
        }
    }

    /**
     * @return Negative reputation cost (e.g., -0.01f for frigates)
     */
    private float getReputationCostByHullSize(FleetMemberAPI member) {
        return switch (member.getHullSpec().getHullSize()) {
            case FIGHTER -> -0.01f;         // 1 reputation point
            case FRIGATE -> -0.02f;         // 2 reputation point
            case DESTROYER -> -0.03f;       // 3 reputation points
            case CRUISER -> -0.04f;         // 4 reputation points
            case CAPITAL_SHIP -> -0.05f;    // 5 reputation points
            default -> -0.01f;              // Default to frigate cost
        };
    }

    /**
     * Called after a successful ship purchase to increase the admiral's favor.
     *
     * @param repCost The reputation cost of the purchase before any Extended Mode scaling (negative value)
     */
    private void adjustAdmiralReputation(float repCost, InteractionDialogAPI dialog) {
        MarketAPI koriMarket = Global.getSector().getEconomy().getMarket("kori_market");
        if (koriMarket == null) {
            log.debug("XLII_BuyShip: Kori market not found - skipping admiral reputation adjustment");
            return;
        }

        PersonAPI admiral = null;
        for (PersonAPI person : koriMarket.getPeopleCopy()) {
            if ("XLII_fleet_admiral_emil".equals(person.getId())) {
                admiral = person;
                break;
            }
        }

        if (admiral == null) {
            log.debug("XLII_BuyShip: Fleet Admiral Emil August not found on Kori - skipping reputation adjustment");
            return;
        }

        // Convert negative faction cost to positive personal gain
        float repGain = (Math.abs(repCost)*4);

        CustomRepImpact impact = new CustomRepImpact();
        impact.delta = repGain;

        Global.getSector().adjustPlayerReputation(
            new RepActionEnvelope(RepActions.CUSTOM, impact, null, dialog != null ? dialog.getTextPanel() : null, true),
            admiral
        );

        int repPoints = (int)(repGain * 100);
        log.info("XLII_BuyShip: Increased Fleet Admiral Emil August's personal reputation by " +
                 repPoints + " points (new total: " +
                 Misc.getRoundedValueMaxOneAfterDecimal(admiral.getRelToPlayer().getRel()) + ")");
    }
}