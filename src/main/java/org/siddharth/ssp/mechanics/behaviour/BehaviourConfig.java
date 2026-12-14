
package org.siddharth.ssp.mechanics.behaviour;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;

public final class BehaviourConfig {

    private final JavaPlugin plugin;
    private final File file;
    private YamlConfiguration config;

    public BehaviourConfig(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "behaviour.yml");
        reload();
    }

    public void reload() {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }

        config = YamlConfiguration.loadConfiguration(file);

        config.addDefault("enabled", true);

        config.addDefault("movement.enabled", true);
        config.addDefault("movement.max_distance_per_move", 1.45);
        config.addDefault("movement.violation_weight", 1.5);
        config.addDefault("movement.cooldown_ms", 1000);

        config.addDefault("combat.enabled", true);
        config.addDefault("combat.max_reach", 4.2);
        config.addDefault("combat.max_attacks_per_second", 16);
        config.addDefault("combat.violation_weight", 1.5);

        config.addDefault("interaction.enabled", true);
        config.addDefault("interaction.max_actions_per_second", 25);
        config.addDefault("interaction.violation_weight", 1.0);

        config.addDefault("packet.enabled", true);
        config.addDefault("packet.max_input_events_per_second", 50);
        config.addDefault("packet.violation_weight", 0.75);

        config.addDefault("evidence.decay_per_minute", 0.5);
        config.addDefault("evidence.maximum_history", 30);

        config.addDefault("alerts.enabled", true);
        config.addDefault("alerts.permission", "ssp.behaviour.alerts");
        config.addDefault("alerts.threshold", 5.0);
        config.addDefault("alerts.cooldown_seconds", 10);

        config.options().copyDefaults(true);
        save();
    }

    public void save() {
        try {
            config.save(file);
        } catch (IOException exception) {
            plugin.getLogger().severe(
                    "Could not save behaviour.yml: " + exception.getMessage()
            );
        }
    }

    public boolean enabled(String path) {
        return config.getBoolean(path, true) && isEnabled();
    }

    public boolean isEnabled() {
        return config.getBoolean("enabled", true);
    }

    public double getDouble(String path, double fallback) {
        return config.getDouble(path, fallback);
    }

    public int getInt(String path, int fallback) {
        return config.getInt(path, fallback);
    }

    public String getString(String path, String fallback) {
        return config.getString(path, fallback);
    }
}
