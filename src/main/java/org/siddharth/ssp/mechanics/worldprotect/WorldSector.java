package org.siddharth.ssp.mechanics.worldprotect;

import org.bukkit.Location;
import org.bukkit.World;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** A rectangular X/Z sector. Unset rules inherit from the world's defaults. */
public final class WorldSector {
    private final String id;
    private final UUID worldId;
    private final String worldName;
    private final int minX, maxX, minZ, maxZ;
    private final int priority;
    private final EnumMap<WorldProtect.Rule, Boolean> rules = new EnumMap<>(WorldProtect.Rule.class);

    public WorldSector(String id, World world, int x1, int z1, int x2, int z2, int priority) {
        this(id, Objects.requireNonNull(world).getUID(), world.getName(),
                Math.min(x1, x2), Math.max(x1, x2), Math.min(z1, z2), Math.max(z1, z2), priority);
    }

    public WorldSector(String id, UUID worldId, String worldName,
                       int minX, int maxX, int minZ, int maxZ, int priority) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Sector id cannot be blank.");
        this.id = id;
        this.worldId = Objects.requireNonNull(worldId);
        this.worldName = Objects.requireNonNull(worldName);
        this.minX = minX; this.maxX = maxX; this.minZ = minZ; this.maxZ = maxZ;
        this.priority = priority;
    }

    public boolean contains(Location location) {
        return location != null && location.getWorld() != null
                && worldId.equals(location.getWorld().getUID())
                && location.getBlockX() >= minX && location.getBlockX() <= maxX
                && location.getBlockZ() >= minZ && location.getBlockZ() <= maxZ;
    }

    public String getId() { return id; }
    public UUID getWorldId() { return worldId; }
    public String getWorldName() { return worldName; }
    public int getMinX() { return minX; }
    public int getMaxX() { return maxX; }
    public int getMinZ() { return minZ; }
    public int getMaxZ() { return maxZ; }
    public int getPriority() { return priority; }

    public void setRule(WorldProtect.Rule rule, Boolean value) {
        Objects.requireNonNull(rule);
        if (value == null) rules.remove(rule); else rules.put(rule, value);
    }

    public Boolean getRule(WorldProtect.Rule rule) { return rules.get(rule); }
    public Map<WorldProtect.Rule, Boolean> getRules() { return Map.copyOf(rules); }
}
