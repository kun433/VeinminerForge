package de.miraculixx.veinminer.config;

/**
 * Server-side settings, serialized to config/Veinminer/settings.json.
 * Values mirror upstream VeinminerSettings defaults.
 */
public class VeinminerSettings {
    public int cooldown = 20;
    public boolean mustSneak = false;
    public int delay = 1;
    public int maxChain = 100;
    public boolean needCorrectTool = true;
    public int searchRadius = 1;
    public boolean permissionRestricted = false;
    public boolean mergeItemDrops = false;
}
