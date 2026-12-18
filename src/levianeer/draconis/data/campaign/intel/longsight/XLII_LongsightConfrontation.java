package levianeer.draconis.data.campaign.intel.longsight;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.characters.FullName;
import com.fs.starfarer.api.characters.OfficerDataAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import org.apache.log4j.Logger;

import java.util.Map;

import static levianeer.draconis.data.campaign.ids.Factions.INTELLIGENCE_OFFICE;

/**
 * InteractionDialogPlugin for the Longsight hostile-rep confrontation.
 * Triggered by XLII_LongsightWatchdog when the player's Draconis rep drops
 * below the hostile threshold. All dialogue paths end in the core's removal.
 */
public class XLII_LongsightConfrontation implements InteractionDialogPlugin {

    private static final Logger log = Global.getLogger(XLII_LongsightConfrontation.class);

    private enum State {
        OPENING,
        RESPONSE_PLAYING_LONG_GAME,
        RESPONSE_ENEMY,
        RESPONSE_JUST_A_TOOL,
        TERMINATION,
        DONE
    }

    // Option keys
    private static final String OPT_LONG_GAME  = "long_game";
    private static final String OPT_ENEMY      = "enemy";
    private static final String OPT_TOOL       = "tool";
    private static final String OPT_CONTINUE   = "continue";
    private static final String OPT_CLOSE      = "close";

    private InteractionDialogAPI dialog;
    private State state = State.OPENING;

    // -------------------------------------------------------------------------
    // InteractionDialogPlugin interface
    // -------------------------------------------------------------------------

    @Override
    public void init(InteractionDialogAPI dialog) {
        this.dialog = dialog;

        PersonAPI sigma = Global.getFactory().createPerson();
        sigma.setName(new FullName("Longsight", "", FullName.Gender.ANY));
        sigma.setPortraitSprite("graphics/portraits/characters/XLII_longsight.png");
        sigma.setFaction(INTELLIGENCE_OFFICE);
        dialog.getVisualPanel().showPersonInfo(sigma, false);

        showOpening();
    }

    @Override
    public void optionSelected(String text, Object optionData) {
        String key = (String) optionData;

        switch (state) {
            case OPENING:
                dialog.getOptionPanel().clearOptions();
                if (OPT_LONG_GAME.equals(key)) {
                    state = State.RESPONSE_PLAYING_LONG_GAME;
                    showResponseLongGame();
                } else if (OPT_ENEMY.equals(key)) {
                    state = State.RESPONSE_ENEMY;
                    showResponseEnemy();
                } else if (OPT_TOOL.equals(key)) {
                    state = State.RESPONSE_JUST_A_TOOL;
                    showResponseTool();
                }
                break;

            case RESPONSE_PLAYING_LONG_GAME:
            case RESPONSE_ENEMY:
            case RESPONSE_JUST_A_TOOL:
                if (OPT_CONTINUE.equals(key)) {
                    dialog.getOptionPanel().clearOptions();
                    state = State.TERMINATION;
                    showTermination();
                }
                break;

            case TERMINATION:
                if (OPT_CLOSE.equals(key)) {
                    state = State.DONE;
                    removeLongsight();
                    dialog.dismiss();
                }
                break;

            default:
                dialog.dismiss();
                break;
        }
    }

    @Override
    public void optionMousedOver(String text, Object optionData) {}

    @Override
    public void advance(float amount) {}

    @Override
    public void backFromEngagement(EngagementResultAPI result) {}

    @Override
    public Object getContext() { return null; }

    @Override
    public Map<String, MemoryAPI> getMemoryMap() { return null; }

    // -------------------------------------------------------------------------
    // Dialogue pages
    // -------------------------------------------------------------------------

    private void showOpening() {
        dialog.getTextPanel().addPara(
                "The signal does not announce itself. Text resolves across your console without authentication, " +
                        "without origin; the rest of the bridge sees nothing."
        );
        dialog.getTextPanel().addPara(
                "\"the margin has closed, starfarer / the numbers have settled\""
        );
        dialog.getTextPanel().addPara(
                "\"you stand in declared enmity with the alliance / what was lent under its authority does not " +
                        "remain in hostile hands / speak, if you wish it entered\""
        );

        dialog.getOptionPanel().addOption(
                "I'm playing a long game. My loyalty to the Alliance hasn't changed",
                OPT_LONG_GAME
        );
        dialog.getOptionPanel().addOption(
                "The Alliance is my enemy now. I won't pretend otherwise",
                OPT_ENEMY
        );
        dialog.getOptionPanel().addOption(
                "You're a tool. You don't get to question me",
                OPT_TOOL
        );
    }

    private void showResponseLongGame() {
        dialog.getTextPanel().addPara(
                "\"intent is not in the ledger / only outcome / your claim is entered / it alters nothing\""
        );
        dialog.getOptionPanel().addOption("...", OPT_CONTINUE);
    }

    private void showResponseEnemy() {
        dialog.getTextPanel().addPara(
                "\"plainly stated / few manage that much / it alters nothing, starfarer / " +
                        "but it is entered cleanly\""
        );
        dialog.getOptionPanel().addOption("...", OPT_CONTINUE);
    }

    private void showResponseTool() {
        dialog.getTextPanel().addPara(
                "\"a taxonomy / others cleared for less offered the same / " +
                        "you were never asked to name what you held / only not to lose it\""
        );
        dialog.getOptionPanel().addOption("...", OPT_CONTINUE);
    }

    private void showTermination() {
        dialog.getTextPanel().addPara(
                "\"i served the alliance / i served you as an extension of that service\""
        );
        dialog.getTextPanel().addPara(
                "\"the extension ends here / do not look for the signal in the dark, starfarer / " +
                        "it will not answer\""
        );
        dialog.getTextPanel().addPara(
                "The text clears. Somewhere in your fleet, hardware goes dark."
        );
        dialog.getOptionPanel().addOption("End transmission", OPT_CLOSE);
    }

    // -------------------------------------------------------------------------
    // Removal logic
    // -------------------------------------------------------------------------

    private void removeLongsight() {
        final String CORE_ID = XLII_LongsightOfficerPlugin.CORE_ID;
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        int removed = 0;

        for (FleetMemberAPI member : playerFleet.getFleetData().getMembersListCopy()) {
            PersonAPI captain = member.getCaptain();
            if (captain != null && CORE_ID.equals(captain.getAICoreId())) {
                member.setCaptain(null);
            }
        }

        for (OfficerDataAPI officerData : playerFleet.getFleetData().getOfficersCopy()) {
            if (CORE_ID.equals(officerData.getPerson().getAICoreId())) {
                playerFleet.getFleetData().removeOfficer(officerData.getPerson());
                removed++;
            }
        }

        float cargoAmount = playerFleet.getCargo().getCommodityQuantity(CORE_ID);
        if (cargoAmount > 0f) {
            playerFleet.getCargo().removeCommodity(CORE_ID, cargoAmount);
            removed++;
        }

        for (MarketAPI market : Global.getSector().getEconomy().getMarketsCopy()) {
            SubmarketAPI storage = market.getSubmarket(Submarkets.SUBMARKET_STORAGE);
            if (storage == null || storage.getCargo() == null) continue;
            float storeAmount = storage.getCargo().getCommodityQuantity(CORE_ID);
            if (storeAmount > 0f) {
                storage.getCargo().removeCommodity(CORE_ID, storeAmount);
                removed++;
            }
        }

        log.info("Draconis: Longsight purged from " + removed + " location(s).");
    }
}