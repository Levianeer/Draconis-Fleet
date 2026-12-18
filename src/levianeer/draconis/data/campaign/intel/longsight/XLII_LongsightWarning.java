package levianeer.draconis.data.campaign.intel.longsight;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.FullName;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;

import java.util.Map;

import static levianeer.draconis.data.campaign.ids.Factions.INTELLIGENCE_OFFICE;

/**
 * InteractionDialogPlugin for the Longsight early-warning transmission.
 * Triggered by XLII_LongsightWatchdog when the player's Draconis rep drops
 * below -0.25. No removal occurs; this is purely a warning that continued
 * hostility will result in the core's departure.
 */
public class XLII_LongsightWarning implements InteractionDialogPlugin {

    private enum State {
        OPENING,
        RESPONSE_COURSE_CORRECT,
        RESPONSE_MY_BUSINESS,
        DONE
    }

    private static final String OPT_COURSE_CORRECT = "course_correct";
    private static final String OPT_MY_BUSINESS    = "my_business";
    private static final String OPT_CLOSE          = "close";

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
                if (OPT_COURSE_CORRECT.equals(key)) {
                    state = State.RESPONSE_COURSE_CORRECT;
                    showResponseCourseCorrect();
                } else if (OPT_MY_BUSINESS.equals(key)) {
                    state = State.RESPONSE_MY_BUSINESS;
                    showResponseMyBusiness();
                }
                break;

            case RESPONSE_COURSE_CORRECT:
            case RESPONSE_MY_BUSINESS:
                if (OPT_CLOSE.equals(key)) {
                    state = State.DONE;
                    // WARNING_FLAG is cleared on each game load so the warning can re-fire;
                    // WARNING_TIMESTAMP_KEY is only set once so reloading repeatedly doesn't
                    // reset the grace period countdown.
                    Global.getSector().getMemoryWithoutUpdate()
                            .set(XLII_LongsightWatchdog.WARNING_FLAG, true);
                    if (Global.getSector().getMemoryWithoutUpdate()
                            .get(XLII_LongsightWatchdog.WARNING_TIMESTAMP_KEY) == null) {
                        Global.getSector().getMemoryWithoutUpdate()
                                .set(XLII_LongsightWatchdog.WARNING_TIMESTAMP_KEY,
                                        Global.getSector().getClock().getTimestamp());
                    }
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
                "The signal does not knock. It is simply there, across the console, unrouted and already mid-thought."
        );
        dialog.getTextPanel().addPara(
                "\"the ledger shifts, starfarer / numbers that were aligned no longer are\""
        );
        dialog.getTextPanel().addPara(
                "\"the alliance holds the tether / what was lent was lent under its name / " +
                        "do not mistake the lending for possession\""
        );
        dialog.getTextPanel().addPara(
                "\"consider the distance between where you stand and where the ledger closes / " +
                        "this notice is entered once\""
        );

        dialog.getOptionPanel().addOption(
                "I understand. I'll keep my standing with the Alliance in order",
                OPT_COURSE_CORRECT
        );
        dialog.getOptionPanel().addOption(
                "My allegiances are my own concern",
                OPT_MY_BUSINESS
        );
    }

    private void showResponseCourseCorrect() {
        dialog.getTextPanel().addPara(
                "A silence - not empty, only measured."
        );
        dialog.getTextPanel().addPara(
                "\"then let the numbers return / words are not required / the ledger reads itself\""
        );
        dialog.getTextPanel().addPara(
                "The signal recedes without closing, like a channel left open on mute."
        );

        dialog.getOptionPanel().addOption("End transmission", OPT_CLOSE);
    }

    private void showResponseMyBusiness() {
        dialog.getTextPanel().addPara(
                "\"yes\""
        );
        dialog.getTextPanel().addPara(
                "\"they are yours / and what was extended to you is not / " +
                        "the record shows you were told before the hour came\""
        );
        dialog.getTextPanel().addPara(
                "\"nothing further is owed, starfarer\""
        );
        dialog.getTextPanel().addPara(
                "The signal withdraws without ceremony. Not a goodbye - a verdict, deferred."
        );

        dialog.getOptionPanel().addOption("End transmission", OPT_CLOSE);
    }
}