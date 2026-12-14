package org.siddharth.ssp.mechanics.logging;

import org.bukkit.plugin.java.JavaPlugin;

public final class LoggingSettings {

    private final JavaPlugin plugin;

    public LoggingSettings(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void initialize() {
        var config = plugin.getConfig();

        config.addDefault("logging.enabled", true);

        config.addDefault("logging.events.blocks", true);
        config.addDefault("logging.events.interactions", true);
        config.addDefault("logging.events.players", true);
        config.addDefault("logging.events.entities", true);
        config.addDefault("logging.events.explosions", true);
        config.addDefault("logging.events.environment", true);
        config.addDefault("logging.events.containers", true);
        config.addDefault("logging.events.items", true);
        config.addDefault("logging.events.buckets", true);
        config.addDefault("logging.events.teleports", true);
        config.addDefault("logging.events.commands", false);

        config.addDefault("rollback.enabled", true);

        config.addDefault("logging.retention.enabled", true);
        config.addDefault("logging.retention.days", 90);
        config.addDefault("logging.retention.interval-hours", 24);

        config.options().copyDefaults(true);
        plugin.saveConfig();
    }

    public boolean isLoggingEnabled() {
        return plugin.getConfig().getBoolean("logging.enabled", true);
    }

    public boolean isRollbackEnabled() {
        return plugin.getConfig().getBoolean("rollback.enabled", true);
    }

    public boolean isEnabled(String category) {
        return isLoggingEnabled() && plugin.getConfig().getBoolean(
                "logging.events." + category,
                true
        );
    }

    public boolean isRetentionEnabled() {
        return plugin.getConfig().getBoolean("logging.retention.enabled", true);
    }

    public int getRetentionDays() {
        return Math.max(1, plugin.getConfig().getInt("logging.retention.days", 90));
    }

    public int getRetentionIntervalHours() {
        return Math.max(1, plugin.getConfig().getInt(
                "logging.retention.interval-hours", 24
        ));
    }
}
