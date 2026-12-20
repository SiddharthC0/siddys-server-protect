
package org.siddharth.ssp.mechanics.worldprotect;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Central rule resolver and sector registry for SSP protection mechanics.
 */
public final class WorldProtect {

    public enum Rule {
        BLOCK_PLACE, BLOCK_BREAK, BLOCK_INTERACT, DOOR_INTERACT, BUTTON_INTERACT, LEVER_INTERACT,
        CONTAINER_OPEN, CONTAINER_MODIFY, ITEM_FRAME_INTERACT, ARMOR_STAND_INTERACT,
        PVP, PVE, PLAYER_DAMAGE, FALL_DAMAGE, FIRE_DAMAGE, PROJECTILE_DAMAGE, VOID_DAMAGE,
        MOB_SPAWN, ANIMAL_SPAWN, MONSTER_SPAWN, BREEDING, TAMING, ENTITY_INTERACT, ENTITY_DAMAGE,
        FIRE_SPREAD, FIRE_IGNITE, BLOCK_EXPLOSION, ENTITY_EXPLOSION, CREEPER_EXPLOSION,
        TNT_EXPLOSION, BED_EXPLOSION, RESPAWN_ANCHOR_EXPLOSION, FLUID_FLOW, LEAF_DECAY,
        CROP_TRAMPLE, FARMLAND_TRAMPLE, SNOW_FORM, ICE_FORM, ICE_MELT, WEATHER_CHANGE,
        THUNDER, ITEM_DROP, ITEM_PICKUP, INVENTORY_OPEN, INVENTORY_CLICK, INVENTORY_DRAG,
        PLAYER_DROP, PLAYER_PICKUP, ENDER_PEARL, CHORUS_FRUIT, TELEPORT, ELYTRA,
        FLIGHT, VEHICLE_PLACE, VEHICLE_DESTROY, VEHICLE_USE, BOAT_USE, MINECART_USE,
        PISTON, DISPENSER, DROPPER, HOPPER, REDSTONE, NOTE_BLOCK, JUKEBOX,
        HUNGER, NATURAL_REGENERATION, EXHAUSTION, EXPERIENCE_GAIN, EXPERIENCE_CHANGE,
        FISHING, BUCKET_USE, FLINT_AND_STEEL, SHEARS_USE, BONE_MEAL, POTION_USE,
        PROJECTILE_LAUNCH, PEARL_TELEPORT, PORTAL_USE, CRAFTING, ENCHANTING,
        ANVIL_USE, SMITHING, BREWING, BEACON_USE, TRADE, ITEM_CONSUME
    }

    private final JavaPlugin plugin;
    private final File configFile;
    private final File sectorsFile;

    private final Map<String, WorldSector> sectors = new ConcurrentHashMap<>();
    private final Map<UUID, EnumMap<Rule, Boolean>> worldDefaults = new ConcurrentHashMap<>();
    private final EnumMap<Rule, Boolean> globalDefaults = new EnumMap<>(Rule.class);

    private volatile boolean enabled;
    private volatile YamlConfiguration config;
    private WorldProtectWand wand;

    public WorldProtect(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin);

        File folder = new File(plugin.getDataFolder(), "worldprotect");
        if (!folder.exists() && !folder.mkdirs()) {
            throw new IllegalStateException("Could not create WorldProtect folder.");
        }

        configFile = new File(folder, "config.yml");
        sectorsFile = new File(folder, "sectors.yml");
    }

    public void start() {
        loadConfig();
        loadSectors();

        wand = new WorldProtectWand(plugin);

        plugin.getServer().getPluginManager().registerEvents(
                new WorldProtectListener(this), plugin
        );
        plugin.getServer().getPluginManager().registerEvents(wand, plugin);

        plugin.getLogger().info(
                "WorldProtect initialized with " + sectors.size() + " sectors."
        );
    }

    public void stop() {
        saveSectors();
        wand = null;
    }

    public synchronized void reload() {
        loadConfig();
        loadSectors();
    }

    private void loadConfig() {
        if (!configFile.exists()) {
            YamlConfiguration defaults = new YamlConfiguration();

            defaults.set("enabled", true);
            defaults.set("rules.block-place", true);
            defaults.set("rules.block-break", true);
            defaults.set("rules.block-interact", true);
            defaults.set("rules.pvp", true);
            defaults.set("rules.pve", true);
            defaults.set("rules.container-open", true);
            defaults.set("rules.container-modify", true);

            try {
                defaults.save(configFile);
            } catch (IOException exception) {
                throw new IllegalStateException(
                        "Could not create WorldProtect config.", exception
                );
            }
        }

        config = YamlConfiguration.loadConfiguration(configFile);
        enabled = config.getBoolean("enabled", true);

        globalDefaults.clear();

        ConfigurationSection section =
                config.getConfigurationSection("rules");

        if (section != null) {
            for (String key : section.getKeys(false)) {
                Rule rule = parseRule(key);
                if (rule != null) {
                    globalDefaults.put(rule, section.getBoolean(key));
                }
            }
        }
    }

    private Rule parseRule(String key) {
        try {
            return Rule.valueOf(
                    key.replace('-', '_').toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private void loadSectors() {
        sectors.clear();

        YamlConfiguration yaml =
                YamlConfiguration.loadConfiguration(sectorsFile);

        ConfigurationSection root = yaml.getConfigurationSection("sectors");
        if (root == null) return;

        for (String id : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(id);
            if (section == null) continue;

            try {
                UUID worldId = UUID.fromString(
                        section.getString("world-uuid", "")
                );

                WorldSector sector = new WorldSector(
                        id,
                        worldId,
                        section.getString("world", "unknown"),
                        section.getInt("bounds.min-x"),
                        section.getInt("bounds.max-x"),
                        section.getInt("bounds.min-z"),
                        section.getInt("bounds.max-z"),
                        section.getInt("priority")
                );

                ConfigurationSection rules =
                        section.getConfigurationSection("rules");

                if (rules != null) {
                    for (String key : rules.getKeys(false)) {
                        Rule rule = parseRule(key);
                        if (rule != null) {
                            sector.setRule(rule, rules.getBoolean(key));
                        }
                    }
                }

                sectors.put(id.toLowerCase(Locale.ROOT), sector);

            } catch (IllegalArgumentException exception) {
                plugin.getLogger().warning(
                        "Skipping invalid WorldProtect sector '" + id
                                + "': " + exception.getMessage()
                );
            }
        }
    }

    public synchronized void saveSectors() {
        YamlConfiguration yaml = new YamlConfiguration();

        for (WorldSector sector : sectors.values()) {
            String path = "sectors." + sector.getId();

            yaml.set(path + ".world", sector.getWorldName());
            yaml.set(path + ".world-uuid", sector.getWorldId().toString());
            yaml.set(path + ".priority", sector.getPriority());

            yaml.set(path + ".bounds.min-x", sector.getMinX());
            yaml.set(path + ".bounds.max-x", sector.getMaxX());
            yaml.set(path + ".bounds.min-z", sector.getMinZ());
            yaml.set(path + ".bounds.max-z", sector.getMaxZ());

            for (Map.Entry<Rule, Boolean> entry :
                    sector.getRules().entrySet()) {
                yaml.set(
                        path + ".rules."
                                + entry.getKey().name()
                                .toLowerCase(Locale.ROOT)
                                .replace('_', '-'),
                        entry.getValue()
                );
            }
        }

        try {
            yaml.save(sectorsFile);
        } catch (IOException exception) {
            plugin.getLogger().severe(
                    "Could not save WorldProtect sectors: "
                            + exception.getMessage()
            );
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public synchronized void setEnabled(boolean enabled) {
        this.enabled = enabled;
        config.set("enabled", enabled);

        try {
            config.save(configFile);
        } catch (IOException exception) {
            plugin.getLogger().severe(
                    "Could not save WorldProtect enabled state: "
                            + exception.getMessage()
            );
        }
    }

    public WorldProtectWand getWand() {
        return wand;
    }

    public boolean addSector(WorldSector sector) {
        Objects.requireNonNull(sector);

        String key = sector.getId().toLowerCase(Locale.ROOT);

        if (sectors.putIfAbsent(key, sector) != null) {
            return false;
        }

        saveSectors();
        return true;
    }

    public boolean removeSector(String id) {
        if (id == null ||
                sectors.remove(id.toLowerCase(Locale.ROOT)) == null) {
            return false;
        }

        saveSectors();
        return true;
    }

    public WorldSector getSector(String id) {
        if (id == null) return null;
        return sectors.get(id.toLowerCase(Locale.ROOT));
    }

    public WorldSector getSector(Location location) {
        if (location == null) return null;

        return sectors.values().stream()
                .filter(sector -> sector.contains(location))
                .max(
                        Comparator.comparingInt(WorldSector::getPriority)
                                .thenComparing(
                                        WorldSector::getId,
                                        String.CASE_INSENSITIVE_ORDER
                                )
                )
                .orElse(null);
    }

    public Collection<WorldSector> getSectors() {
        return List.copyOf(sectors.values());
    }

    public void setWorldDefault(World world, Rule rule, boolean value) {
        worldDefaults.computeIfAbsent(
                world.getUID(),
                ignored -> new EnumMap<>(Rule.class)
        ).put(rule, value);
    }

    public void setGlobalDefault(Rule rule, boolean value) {
        globalDefaults.put(rule, value);
    }

    public boolean isAllowed(Player player, Location location, Rule rule) {
        if (!enabled || location == null || location.getWorld() == null) {
            return true;
        }

        if (player != null &&
                player.hasPermission("ssp.worldprotect.bypass")) {
            return true;
        }

        WorldSector sector = getSector(location);

        if (sector != null) {
            Boolean override = sector.getRule(rule);
            if (override != null) return override;
        }

        EnumMap<Rule, Boolean> defaults =
                worldDefaults.get(location.getWorld().getUID());

        if (defaults != null && defaults.containsKey(rule)) {
            return defaults.get(rule);
        }

        return globalDefaults.getOrDefault(rule, true);
    }

    public boolean canBuild(Player player, Location location) {
        return isAllowed(player, location, Rule.BLOCK_PLACE);
    }

    public boolean canBreak(Player player, Location location) {
        return isAllowed(player, location, Rule.BLOCK_BREAK);
    }

    public boolean canInteract(Player player, Location location) {
        return isAllowed(player, location, Rule.BLOCK_INTERACT);
    }

    public boolean canPvP(Player player, Location location) {
        return isAllowed(player, location, Rule.PVP);
    }

    public boolean canAccessContainers(Player player, Location location) {
        return isAllowed(player, location, Rule.CONTAINER_OPEN);
    }
}
