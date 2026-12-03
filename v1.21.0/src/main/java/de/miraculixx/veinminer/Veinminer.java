package de.miraculixx.veinminer;

import net.minecraftforge.fml.common.Mod;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Veinminer - Forge port for Minecraft 1.21.
 * Port of https://github.com/MiraculixxT/Veinminer (AGPL 3.0).
 */
@Mod(Veinminer.MOD_ID)
public class Veinminer {
    public static final String MOD_ID = "veinminer";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);
    public static final String VERSION = "1.0.1";

    /** Global toggle, mirrors upstream `Veinminer.active`. */
    public static boolean active = true;

    public Veinminer() {
        // VeinminerEventHandler and VeinminerCommand use @Mod.EventBusSubscriber (auto-registered on the FORGE bus).
        LOGGER.info("Veinminer {} (forge, 1.21.0) loaded", VERSION);
    }
}
