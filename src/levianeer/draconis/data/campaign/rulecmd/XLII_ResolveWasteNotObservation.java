package levianeer.draconis.data.campaign.rulecmd;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc;

import java.util.List;
import java.util.Map;

/**
 * Resolves the stealth/observe branch of the Waste Not installation scene.
 * Grants no AuxCog Cores (only assaulting the installation yields cores) and sets
 * the outcome/resolved flags watched by {@code WasteNotMission}.
 */
public class XLII_ResolveWasteNotObservation extends BaseCommandPlugin {

    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog,
                            List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        MemoryAPI mem = Global.getSector().getMemoryWithoutUpdate();
        mem.set("$XLII_wasteNotOutcome", "observed");
        mem.set("$XLII_wasteNotInstallationResolved", true);

        return true;
    }
}
