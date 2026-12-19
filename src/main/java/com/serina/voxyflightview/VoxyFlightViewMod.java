package com.serina.voxyflightview;

import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Standalone flight-horizon optimizer extracted from Maid Tweaks.
 * No Touhou Little Maid classes, assets, mixins or dependencies are referenced.
 */
@Mod(VoxyFlightViewMod.MODID)
public final class VoxyFlightViewMod {
    public static final String MODID = "voxyflightview";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public VoxyFlightViewMod() {
        LOGGER.info("Voxy Flight View initialized (standalone; no maid dependency)");
    }
}
