package de.miraculixx.veinminer.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * JSON-based config, mirroring the upstream config layout
 * (config/Veinminer/settings.json, blocks.json, groups.json).
 * Sets are serialized as plain JSON arrays, matching the upstream kotlinx.serialization output.
 */
public class ConfigManager {
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static final Type SET_TYPE = new TypeToken<LinkedHashSet<String>>() {
    }.getType();
    private static final Type GROUP_LIST_TYPE = new TypeToken<List<BlockGroup>>() {
    }.getType();

    private static final Path SETTINGS_FILE = Paths.get("config", "Veinminer", "settings.json");
    private static final Path BLOCKS_FILE = Paths.get("config", "Veinminer", "blocks.json");
    private static final Path GROUPS_FILE = Paths.get("config", "Veinminer", "groups.json");

    private VeinminerSettings settings;
    private Set<String> veinBlocks;
    private List<BlockGroup> groups;

    public static ConfigManager INSTANCE = new ConfigManager();

    private ConfigManager() {
        reload();
    }

    public VeinminerSettings settings() {
        return settings;
    }

    public Set<String> veinBlocks() {
        return veinBlocks;
    }

    public List<BlockGroup> groups() {
        return groups;
    }

    public void reload() {
        settings = loadJson(SETTINGS_FILE, VeinminerSettings.class, new VeinminerSettings());
        Set<String> loadedBlocks = loadTyped(BLOCKS_FILE, SET_TYPE);
        // Only fall back to defaults when the file is missing or unreadable;
        // an intentionally emptied file must survive /veinminer reload.
        veinBlocks = loadedBlocks != null
                ? loadedBlocks
                : new LinkedHashSet<>(defaultOres());
        List<BlockGroup> loadedGroups = loadTyped(GROUPS_FILE, GROUP_LIST_TYPE);
        groups = loadedGroups != null
                ? loadedGroups
                : new ArrayList<>(Collections.singleton(new BlockGroup("Ores", defaultOres())));
    }

    public void save() {
        writeJson(SETTINGS_FILE, settings);
        writeJson(BLOCKS_FILE, veinBlocks);
        writeJson(GROUPS_FILE, groups);
    }

    private static <T> T loadJson(Path file, Class<T> type, T fallback) {
        T loaded = loadTyped(file, type);
        return loaded != null ? loaded : fallback;
    }

    private static <T> T loadTyped(Path file, Type type) {
        if (!Files.exists(file)) {
            return null;
        }
        try {
            String content = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            return GSON.fromJson(content, type);
        } catch (Exception e) {
            return null;
        }
    }

    private static void writeJson(Path file, Object value) {
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, GSON.toJson(value).getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
    }

    /** Default ore set; includes deepslate/copper variants as of 1.16-1.21 default layout. */
    public static Set<String> defaultOres() {
        Set<String> set = new LinkedHashSet<>();
        String[] ores = {"coal", "iron", "copper", "gold", "redstone", "lapis", "diamond", "emerald"};
        for (String ore : ores) {
            set.add("minecraft:" + ore + "_ore");
            set.add("minecraft:deepslate_" + ore + "_ore");
        }
        set.add("minecraft:nether_gold_ore");
        set.add("minecraft:nether_quartz_ore");
        return set;
    }
}
