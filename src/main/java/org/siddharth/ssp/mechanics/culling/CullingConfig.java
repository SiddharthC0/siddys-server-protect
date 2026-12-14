package org.siddharth.ssp.mechanics.culling;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;

public final class CullingConfig {
    private final JavaPlugin plugin;
    private final File file;
    private YamlConfiguration config;

    public CullingConfig(JavaPlugin plugin) {
        if (plugin == null) throw new IllegalArgumentException("Plugin cannot be null.");
        this.plugin = plugin;
        File folder = new File(plugin.getDataFolder(), "culling");
        if (!folder.exists() && !folder.mkdirs()) {
            throw new IllegalStateException("Could not create culling data folder.");
        }
        file = new File(folder, "config.yml");
    }

    public void load() {
        config = YamlConfiguration.loadConfiguration(file);
        config.addDefault("enabled", true);
        config.addDefault("update-interval-ticks", 10);
        config.addDefault("entities.enabled", true);
        config.addDefault("entities.occlusion.enabled", true);
        config.addDefault("entities.scan-horizontal-range", 128);
        config.addDefault("entities.scan-vertical-range", 96);
        addEntityDefaults("mobs", true, 48, 32);
        addEntityDefaults("players", true, 64, 32);
        addEntityDefaults("chests", true, 32, 24);
        addEntityDefaults("minecarts", true, 32, 24);
        addEntityDefaults("decorations", true, 24, 16);
        addEntityDefaults("vehicles", true, 32, 24);
        addEntityDefaults("misc", false, 24, 16);

        config.addDefault("blocks.enabled", true);
        config.addDefault("blocks.scan-min-y", -64);
        config.addDefault("blocks.scan-max-y", 320);
        config.addDefault("blocks.chests.enabled", true);
        config.addDefault("blocks.chests.horizontal-range", 32);
        config.addDefault("blocks.chests.vertical-range", 16);
        config.addDefault("blocks.fluids.enabled", true);
        config.addDefault("blocks.fluids.water", true);
        config.addDefault("blocks.fluids.lava", true);
        config.addDefault("blocks.fluids.horizontal-range", 24);
        config.addDefault("blocks.fluids.vertical-range", 12);
        config.addDefault("sounds.enabled", false);
        config.options().copyDefaults(true);
        save();
    }

    private void addEntityDefaults(String category, boolean enabled, int horizontal, int vertical) {
        config.addDefault("entities." + category + ".enabled", enabled);
        config.addDefault("entities." + category + ".horizontal-range", horizontal);
        config.addDefault("entities." + category + ".vertical-range", vertical);
    }

    public void save() {
        try {
            config.save(file);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not save culling configuration.", exception);
        }
    }

    public boolean isEnabled() { return config.getBoolean("enabled", true); }
    public int updateIntervalTicks() { return Math.max(1, config.getInt("update-interval-ticks", 10)); }
    public boolean entitiesEnabled() { return isEnabled() && config.getBoolean("entities.enabled", true); }
    public boolean occlusionEnabled() { return entitiesEnabled() && config.getBoolean("entities.occlusion.enabled", true); }
    public int entityScanHorizontalRange() { return Math.max(16, config.getInt("entities.scan-horizontal-range", 128)); }
    public int entityScanVerticalRange() { return Math.max(16, config.getInt("entities.scan-vertical-range", 96)); }
    public boolean entityCategoryEnabled(String category) { return entitiesEnabled() && config.getBoolean("entities." + category + ".enabled", false); }
    public double entityHorizontalRange(String category) { return Math.max(0, config.getDouble("entities." + category + ".horizontal-range", 32)); }
    public double entityVerticalRange(String category) { return Math.max(0, config.getDouble("entities." + category + ".vertical-range", 24)); }

    public boolean blocksEnabled() { return isEnabled() && config.getBoolean("blocks.enabled", true); }
    public int blockScanMinY() { return config.getInt("blocks.scan-min-y", -64); }
    public int blockScanMaxY() { return config.getInt("blocks.scan-max-y", 320); }
    public boolean chestBlocksEnabled() { return blocksEnabled() && config.getBoolean("blocks.chests.enabled", true); }
    public boolean fluidsEnabled() { return blocksEnabled() && config.getBoolean("blocks.fluids.enabled", true); }
    public boolean waterEnabled() { return fluidsEnabled() && config.getBoolean("blocks.fluids.water", true); }
    public boolean lavaEnabled() { return fluidsEnabled() && config.getBoolean("blocks.fluids.lava", true); }
    public double blockHorizontalRange(boolean chest) {
        return Math.max(0, config.getDouble(chest ? "blocks.chests.horizontal-range" : "blocks.fluids.horizontal-range", chest ? 32 : 24));
    }
    public double blockVerticalRange(boolean chest) {
        return Math.max(0, config.getDouble(chest ? "blocks.chests.vertical-range" : "blocks.fluids.vertical-range", chest ? 16 : 12));
    }

    // Sound culling is deliberately unsupported and permanently disabled.
    public boolean soundsEnabled() { return false; }
}
