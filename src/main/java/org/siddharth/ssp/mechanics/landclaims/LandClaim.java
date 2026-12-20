package org.siddharth.ssp.mechanics.landclaims;

import org.bukkit.Location;
import org.bukkit.World;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** A persistent, rectangular X/Z land claim. */
public final class LandClaim {
    private final String id;
    private final UUID worldId;
    private final String worldName;
    private final UUID ownerId;
    private final String ownerName;
    private final int minX;
    private final int minZ;
    private final int maxX;
    private final int maxZ;
    private final Set<UUID> trusted = new HashSet<>();

    public LandClaim(String id, UUID worldId, String worldName, UUID ownerId, String ownerName,
                     int minX, int minZ, int maxX, int maxZ) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Claim ID cannot be blank");
        if (worldId == null || ownerId == null) throw new IllegalArgumentException("World and owner UUIDs are required");
        this.id = id;
        this.worldId = worldId;
        this.worldName = worldName == null ? "unknown" : worldName;
        this.ownerId = ownerId;
        this.ownerName = ownerName == null ? "unknown" : ownerName;
        this.minX = Math.min(minX, maxX);
        this.minZ = Math.min(minZ, maxZ);
        this.maxX = Math.max(minX, maxX);
        this.maxZ = Math.max(minZ, maxZ);
    }

    public String getId() { return id; }
    public UUID getWorldId() { return worldId; }
    public String getWorldName() { return worldName; }
    public UUID getOwnerId() { return ownerId; }
    public String getOwnerName() { return ownerName; }
    public int getMinX() { return minX; }
    public int getMinZ() { return minZ; }
    public int getMaxX() { return maxX; }
    public int getMaxZ() { return maxZ; }

    public boolean contains(Location location) {
        if (location == null || location.getWorld() == null || !worldId.equals(location.getWorld().getUID())) return false;
        int x = location.getBlockX();
        int z = location.getBlockZ();
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    public boolean overlaps(LandClaim other) {
        return other != null && worldId.equals(other.worldId)
                && minX <= other.maxX && maxX >= other.minX
                && minZ <= other.maxZ && maxZ >= other.minZ;
    }

    public boolean isOwner(UUID playerId) { return ownerId.equals(playerId); }
    public boolean isTrusted(UUID playerId) { return trusted.contains(playerId); }
    public boolean canBuild(UUID playerId) { return isOwner(playerId) || isTrusted(playerId); }
    public Set<UUID> getTrustedPlayers() { return Collections.unmodifiableSet(trusted); }

    public boolean addTrusted(UUID playerId) {
        if (playerId == null || ownerId.equals(playerId)) return false;
        return trusted.add(playerId);
    }

    public boolean removeTrusted(UUID playerId) { return trusted.remove(playerId); }
}
