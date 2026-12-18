package levianeer.draconis.data.campaign.intel.longsight;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.missions.hub.BaseHubMission.GlobalBooleanChecker;
import com.fs.starfarer.api.impl.campaign.missions.hub.HubMissionWithBarEvent;
import com.fs.starfarer.api.ui.IntelUIAPI;
import com.fs.starfarer.api.ui.SectorMapAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import levianeer.draconis.data.campaign.events.XLII_BastionDestructionMonitor;
import levianeer.draconis.data.campaign.events.XLII_KoriStrike;
import levianeer.draconis.data.scripts.world.systems.XLII_OfficeSystem;

import java.awt.Color;
import java.util.Set;

/**
 * Quest tracker for the Longsight contact, decision hub, and ending - picks up exactly where
 * {@link ShapesOfOldMission} leaves off (the Kori archive infiltration) and runs through
 * Burn the Machine's conclusion at Ladon.
 * <p>
 * Originally this class also covered the referral, Monroe's vetting, the nanoforge exchange, and
 * the sector tour; that's now split into three sequential trackers ({@link OfficeReferralMission},
 * {@link ShapesOfOldMission}, this class) so only one story-important intel entry is ever active at
 * a time. See {@code work/outline/main-story-endings.md}'s "0b" step 3d.
 * <p>
 * Created via {@code BeginMission LongsightQuestMission} from {@code XLII_kori_longsight_warning_dock}
 * - the {@code MarketPostDock} row that fires automatically the moment the player docks at Kori with
 * Elias's lead in hand, setting {@code $global.XLII_koriInvestigationRaised}, which also closes out
 * {@link ShapesOfOldMission}. The archive dig itself doesn't happen until much later - it was folded
 * into the merged Burn the Machine raid at {@code KORI_STRIKE} below (see {@code XLII_KoriStrike}/
 * {@code XLII_ResolveBurnRaid}) - so this handoff reflects Elias having a lead in hand, not a
 * completed operation. Every gate past that point is still a global flag read by rules.csv or Java;
 * this is a tracker, not new logic.
 * <p>
 * See {@link OfficeReferralMission} and {@link ShapesOfOldMission} for the arcs this continues
 * from, and the comment above this class's {@code create()} for why stage transitions use
 * {@code setStageOnCustomCondition} rather than {@code setStageOnGlobalFlag}.
 */
public class LongsightQuestMission extends HubMissionWithBarEvent {

    public enum Stage {
        /** Longsight intercepts the moment you dock at Kori with Elias's lead in hand - no waiting on a channel, and no meeting with August first. */
        LONGSIGHT_CONTACT,
        /** Longsight's warning is over and the choice is made - walk away, or go through with it. What follows is between you and Kori now, not August. */
        CONFRONT_AUGUST,
        /** Declared intent. Travel to Kori and launch the strike when ready - no rush, no going back. */
        KORI_STRIKE,
        /** Kori is settled. One loose end remains at Ladon. */
        BASTION,
        /** Ladon is gone. There is nothing further to do here. */
        COMPLETED,
        /** Committed to the strike and lost to the Forty-Second Battlegroup (Office Takeover). */
        FAILED,
    }

    @Override
    protected boolean create(MarketAPI createdAt, boolean barEvent) {
        if (!setGlobalReference("$XLII_longsightQuest_missionRef")) return false;

        setStartingStage(determineStartingStage());
        setSuccessStage(Stage.COMPLETED);
        setFailureStage(Stage.FAILED);
        setNoAbandon();
        setStoryMission();
        setImportant(true);

        // setStageOnCustomCondition + GlobalBooleanChecker, not setStageOnGlobalFlag - see
        // BlindEyeQuestMission.create() for why setStageOnGlobalFlag silently unsets every flag
        // it watches the instant this mission reaches a terminal stage.
        setStageOnCustomCondition(Stage.KORI_STRIKE,          new GlobalBooleanChecker("$XLII_burnTheMachineDeclared"));
        setStageOnCustomCondition(Stage.BASTION,              new GlobalBooleanChecker(XLII_KoriStrike.MEM_COMPLETE));
        setStageOnCustomCondition(Stage.COMPLETED,            new GlobalBooleanChecker(XLII_BastionDestructionMonitor.FINALE_FLAG));
        setStageOnCustomCondition(Stage.COMPLETED,            new GlobalBooleanChecker("$XLII_longsightUplinkGranted"));
        setStageOnCustomCondition(Stage.COMPLETED,            new GlobalBooleanChecker("$XLII_longsightUplinkRefused"));
        setStageOnCustomCondition(Stage.FAILED,               new GlobalBooleanChecker(XLII_KoriStrike.MEM_FAILED));

        addStageMarkers();

        return true;
    }

    private static final String KORI_MARKET_ID = "kori_market";

    /** Marks Kori for the strike (not August, who has no launch option) and Ladon's bastion for the finale. */
    private void addStageMarkers() {
        MarketAPI kori = Global.getSector().getEconomy().getMarket(KORI_MARKET_ID);
        if (kori != null) {
            makeImportant(kori, null, Stage.KORI_STRIKE);
        }

        StarSystemAPI officeSystem = Global.getSector().getStarSystem(XLII_OfficeSystem.SYSTEM_ID);
        if (officeSystem != null) {
            SectorEntityToken bastion = officeSystem.getEntityById(XLII_OfficeSystem.BASTION_ID);
            if (bastion != null) {
                makeImportant(bastion, null, Stage.BASTION);
            }
        }
    }

    /**
     * Checks existing global flags in reverse quest order to find the most-advanced completed
     * state. Called once during {@link #create} to handle mid-questline saves.
     */
    private Stage determineStartingStage() {
        MemoryAPI g = Global.getSector().getMemoryWithoutUpdate();
        if (g.getBoolean(XLII_KoriStrike.MEM_FAILED))                       return Stage.FAILED;
        if (g.getBoolean(XLII_BastionDestructionMonitor.FINALE_FLAG))       return Stage.COMPLETED;
        if (g.getBoolean("$XLII_longsightUplinkGranted"))                   return Stage.COMPLETED;
        if (g.getBoolean("$XLII_longsightUplinkRefused"))                   return Stage.COMPLETED;
        if (g.getBoolean(XLII_KoriStrike.MEM_COMPLETE))                    return Stage.BASTION;
        if (g.getBoolean("$XLII_burnTheMachineDeclared"))                  return Stage.KORI_STRIKE;
        return Stage.LONGSIGHT_CONTACT;
    }

    @Override
    public String getBaseName() {
        return "Uplink to God";
    }

    @Override
    public String getIcon() {
        return Global.getSettings().getSpriteName("intel", "XLII_uplink");
    }

    @Override
    public Set<String> getIntelTags(SectorMapAPI map) {
        Set<String> tags = super.getIntelTags(map);
        tags.add(Tags.INTEL_MISSIONS);
        tags.add(Tags.INTEL_IMPORTANT);
        tags.add(Tags.INTEL_STORY);
        return tags;
    }

    @Override
    public String getPostfixForState() {
        if (startingStage != null) return "";
        return super.getPostfixForState();
    }

    // =========================================================================
    // Delete entry
    // =========================================================================

    private static final String QUEST_OVERVIEW =
            "Longsight has made contact. What becomes of it - and of the Alliance's "
                    + "arrangement with the Office - is down to you now.";

    @Override
    public void createSmallDescription(TooltipMakerAPI info, float width, float height) {
        info.addPara(QUEST_OVERVIEW, Misc.getTextColor(), 0f);
        super.createSmallDescription(info, width, height);
        addDeleteButton(info, width, "Delete entry");
    }

    @Override
    protected void createDeleteConfirmationPrompt(TooltipMakerAPI prompt) {
        prompt.addPara("Deleting this entry removes the tracker only - the questline itself is "
                        + "unaffected and can still be completed. It cannot be restored.",
                Misc.getTextColor(), 0f);
    }

    @Override
    protected void notifyEnded() {
        super.notifyEnded();
        clearStageMarkers();
    }

    @Override
    public void buttonPressConfirmed(Object buttonId, IntelUIAPI ui) {
        if (buttonId == BUTTON_DELETE) {
            clearStageMarkers();
        }
        super.buttonPressConfirmed(buttonId, ui);
    }

    private void clearStageMarkers() {
        MarketAPI kori = Global.getSector().getEconomy().getMarket(KORI_MARKET_ID);
        if (kori != null) makeUnimportant(kori);

        StarSystemAPI officeSystem = Global.getSector().getStarSystem(XLII_OfficeSystem.SYSTEM_ID);
        if (officeSystem != null) {
            SectorEntityToken bastion = officeSystem.getEntityById(XLII_OfficeSystem.BASTION_ID);
            if (bastion != null) makeUnimportant(bastion);
        }
    }

    @Override
    public String getStageDescriptionText() {
        if (currentStage == Stage.FAILED) {
            return "The Forty-Second Battlegroup held. August is dead, Monroe has taken the Alliance's "
                    + "channel, and whatever sat under Kori no longer answers to anyone.";
        }
        if (currentStage == Stage.COMPLETED) {
            MemoryAPI g = Global.getSector().getMemoryWithoutUpdate();
            if (g.getBoolean(XLII_BastionDestructionMonitor.FINALE_FLAG)) {
                return "Kori's archive spine is severed, the Rift has gone quiet, and Ladon's bastion "
                        + "is gone. Monroe was not aboard when it fell.";
            }
            if (g.getBoolean("$XLII_longsightUplinkGranted")) {
                return "You stood down and accepted the uplink. Longsight remains under Kori, and "
                        + "the arrangement with the Alliance holds - for as long as you keep it.";
            }
        }
        return null;
    }

    // =========================================================================
    // Player-facing guidance
    // =========================================================================

    @Override
    public boolean addNextStepText(TooltipMakerAPI info, Color tc, float pad) {
        if (currentStage == null) return false;
        switch ((Stage) currentStage) {
            case LONGSIGHT_CONTACT:
                info.addPara("Hear Longsight out", tc, pad);
                return true;
            case CONFRONT_AUGUST:
                info.addPara("The choice is made - see it through", tc, pad);
                return true;
            case KORI_STRIKE:
                info.addPara("Travel to Kori and launch the strike when ready", tc, pad);
                return true;
            case BASTION:
                info.addPara("Travel to Ladon and finish it", tc, pad);
                return true;
        }
        return false;
    }

    @Override
    public void addDescriptionForNonEndStage(TooltipMakerAPI info, float width, float height) {
        if (currentStage == null) return;
        float opad = 10f;
        switch ((Stage) currentStage) {
            case LONGSIGHT_CONTACT:
                info.addPara("Longsight intercepted your fleet channel the moment you docked at "
                        + "Kori, already aware of why you and Elias came.",
                        opad);
                break;
            case CONFRONT_AUGUST:
                info.addPara("The choice is made. What remains is yours to finish at Kori.", opad);
                break;
            case KORI_STRIKE:
                info.addPara("You refused Longsight's warning. Severing whatever sits under CENTCOM "
                        + "will take a full marine assault.", opad);
                info.addPara("There is no rush here - gather at least 6,000 marines and a fleet "
                        + "ready for what follows, then launch the strike from Kori's main menu.", 5f);
                break;
            case BASTION:
                info.addPara("Kori is settled. Ladon's garrison went hostile the moment it was - the Office does not leave a black site standing for someone it no longer trusts to know where it is.", opad);
                break;
        }
    }

    /**
     * Fails this mission outright - called once when the player destroys a Fafnir Mirror array
     * and goes hostile to Draconis (see XLII_MirrorAssault). No-op if already ended.
     */
    public void failForMirrorAssault() {
        if (getResult() != null) return;
        endFailure(null, null);
    }
}
