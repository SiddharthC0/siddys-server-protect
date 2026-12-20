
package org.siddharth.ssp.mechanics.landclaims;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.siddharth.ssp.mechanics.worldprotect.WorldProtect;

import java.io.File;
import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;

/** Owns claim persistence, claim-block balances and the public LandClaims API. */
public final class LandClaimSystem {
    private static final long DEFAULT_STARTING_BLOCKS = 4096L;
    private final Set<String> paidClaims = new HashSet<>();
    private final JavaPlugin plugin;
    private final WorldProtect worldProtect;
    private final File file;
    private final Map<String, LandClaim> claims = new LinkedHashMap<>();
    private final Map<UUID, Long> claimBlocks = new LinkedHashMap<>();

    private boolean enabled = true;
    private int maxClaimsPerPlayer = 3;
    private int defaultRadius = 16;
    private int maxRadius = 128;
    private long startingClaimBlocks = DEFAULT_STARTING_BLOCKS;

    public LandClaimSystem(JavaPlugin plugin, WorldProtect worldProtect) {
        this.plugin = plugin;
        this.worldProtect = worldProtect;

        File directory = new File(plugin.getDataFolder(), "landclaims");
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IllegalStateException("Could not create LandClaims data directory");
        }

        this.file = new File(directory, "claims.yml");
    }

    public void start() {
        load();
        Bukkit.getPluginManager().registerEvents(new LandClaimListener(this, worldProtect), plugin);
    }

    public void stop() {
        save();
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        config.set("settings.enabled", enabled);
        saveFile(config);
    }

    public boolean createClaim(Player owner, String id) {
        return createClaim(owner, id, defaultRadius);
    }

    public boolean createClaim(Player owner, String id, int radius) {
        if (!enabled || owner == null || id == null || id.isBlank()) return false;
        if (radius < 1 || radius > maxRadius
                || getClaimsOwnedBy(owner.getUniqueId()) >= maxClaimsPerPlayer) {
            return false;
        }

        String key = id.toLowerCase(Locale.ROOT);
        if (claims.containsKey(key)) return false;

        Location center = owner.getLocation();
        int x = center.getBlockX();
        int z = center.getBlockZ();

        LandClaim claim = new LandClaim(
                key,
                center.getWorld().getUID(),
                center.getWorld().getName(),
                owner.getUniqueId(),
                owner.getName(),
                x - radius,
                z - radius,
                x + radius,
                z + radius
        );

        if (overlapsExisting(claim)) return false;

        long cost = getClaimCost(claim);
        long balance = getClaimBlocks(owner.getUniqueId());

        if (balance < cost) return false;

        claimBlocks.put(owner.getUniqueId(), balance - cost);
        claims.put(key, claim);
        paidClaims.add(key);
        save();
        return true;
    }

    public boolean deleteClaim(String id, UUID requester, boolean admin) {
        if (id == null) return false;

        LandClaim claim = claims.get(id.toLowerCase(Locale.ROOT));
        if (claim == null || (!admin && (requester == null || !claim.isOwner(requester)))) {
            return false;
        }

        claims.remove(claim.getId());

        // Only refund claims that were actually paid for.
        // Older claims predate ClaimBlocks and must not generate free blocks.
        // this makes money :>
        if (paidClaims.remove(claim.getId())) {
            long refund = getClaimCost(claim);
            long balance = getClaimBlocks(claim.getOwnerId());
            claimBlocks.put(claim.getOwnerId(), safeAdd(balance, refund));
        }

        save();
        return true;
    }

    public boolean trust(String id, UUID owner, UUID target) {
        LandClaim claim = getClaim(id);
        if (claim == null || !claim.isOwner(owner) || !claim.addTrusted(target)) return false;
        save();
        return true;
    }

    public boolean untrust(String id, UUID owner, UUID target) {
        LandClaim claim = getClaim(id);
        if (claim == null || !claim.isOwner(owner) || !claim.removeTrusted(target)) return false;
        save();
        return true;
    }

    public LandClaim getClaim(String id) {
        return id == null ? null : claims.get(id.toLowerCase(Locale.ROOT));
    }

    public LandClaim getClaim(Location location) {
        if (!enabled || location == null) return null;

        for (LandClaim claim : claims.values()) {
            if (claim.contains(location)) return claim;
        }

        return null;
    }

    public Collection<LandClaim> getClaims() {
        return Collections.unmodifiableCollection(claims.values());
    }

    public long getClaimsOwnedBy(UUID owner) {
        return claims.values().stream().filter(claim -> claim.isOwner(owner)).count();
    }

    public boolean canBuild(Player player, Location location) {
        if (!enabled || player == null || location == null) return true;
        if (player.hasPermission("ssp.landclaims.bypass")) return true;

        LandClaim claim = getClaim(location);
        return claim == null || claim.canBuild(player.getUniqueId());
    }

    public boolean overlapsExisting(LandClaim candidate) {
        return claims.values().stream().anyMatch(candidate::overlaps);
    }

    /**
     * Returns a player's claim-block balance.
     * Players without a saved balance receive the configured starting amount.
     */
    public long getClaimBlocks(UUID playerId) {
        if (playerId == null) return 0L;

        Long balance = claimBlocks.get(playerId);
        if (balance != null) return balance;

        claimBlocks.put(playerId, startingClaimBlocks);
        save();
        return startingClaimBlocks;
    }

    public boolean grantClaimBlocks(UUID playerId, long amount) {
        if (playerId == null || amount <= 0) return false;

        long balance = getClaimBlocks(playerId);
        claimBlocks.put(playerId, safeAdd(balance, amount));
        save();
        return true;
    }

    public boolean removeClaimBlocks(UUID playerId, long amount) {
        if (playerId == null || amount <= 0) return false;

        long balance = getClaimBlocks(playerId);
        claimBlocks.put(playerId, Math.max(0L, balance - Math.min(balance, amount)));
        save();
        return true;
    }

    public boolean setClaimBlocks(UUID playerId, long amount) {
        if (playerId == null || amount < 0) return false;

        claimBlocks.put(playerId, amount);
        save();
        return true;
    }

    /** Inclusive X/Z area: both boundary coordinates count. */
    public long getClaimCost(LandClaim claim) {
        if (claim == null) return 0L;

        long width = (long) claim.getMaxX() - claim.getMinX() + 1L;
        long depth = (long) claim.getMaxZ() - claim.getMinZ() + 1L;
        return width * depth;
    }

    private long safeAdd(long first, long second) {
        try {
            return Math.addExact(first, second);
        } catch (ArithmeticException ignored) {
            return Long.MAX_VALUE;
        }
    }

    public void load() {
        claims.clear();
        claimBlocks.clear();
        paidClaims.clear();

        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);

        enabled = config.getBoolean("settings.enabled", true);
        maxClaimsPerPlayer = Math.max(1, config.getInt("settings.max_claims_per_player", 3));
        defaultRadius = Math.max(1, config.getInt("settings.default_radius", 16));
        maxRadius = Math.max(defaultRadius, config.getInt("settings.max_radius", 128));
        startingClaimBlocks = Math.max(0L,
                config.getLong("settings.starting_claim_blocks", DEFAULT_STARTING_BLOCKS));

        ConfigurationSection balances = config.getConfigurationSection("balances");
        if (balances != null) {
            for (String uuidText : balances.getKeys(false)) {
                try {
                    UUID uuid = UUID.fromString(uuidText);
                    long balance = Math.max(0L, balances.getLong(uuidText));
                    claimBlocks.put(uuid, balance);
                } catch (IllegalArgumentException exception) {
                    plugin.getLogger().warning("Skipping invalid claim-block balance UUID: " + uuidText);
                }
            }
        }

        ConfigurationSection section = config.getConfigurationSection("claims");
        if (section == null) return;

        for (String id : section.getKeys(false)) {
            String path = "claims." + id + ".";

            try {
                UUID worldId = UUID.fromString(config.getString(path + "world_uuid", ""));
                UUID ownerId = UUID.fromString(config.getString(path + "owner_uuid", ""));

                LandClaim claim = new LandClaim(
                        id,
                        worldId,
                        config.getString(path + "world", "unknown"),
                        ownerId,
                        config.getString(path + "owner_name", "unknown"),
                        config.getInt(path + "min_x"),
                        config.getInt(path + "min_z"),
                        config.getInt(path + "max_x"),
                        config.getInt(path + "max_z")
                );

                for (String trusted : config.getStringList(path + "trusted")) {
                    claim.addTrusted(UUID.fromString(trusted));
                }

                if (config.getBoolean(path + "claim_blocks_paid", false)) {
                    paidClaims.add(id.toLowerCase(Locale.ROOT));
                }

                if (!overlapsExisting(claim)) {
                    claims.put(id.toLowerCase(Locale.ROOT), claim);
                } else {
                    plugin.getLogger().warning("Skipping overlapping saved claim: " + id);
                }
            } catch (IllegalArgumentException exception) {
                plugin.getLogger().log(Level.WARNING, "Skipping invalid saved claim: " + id, exception);
            }
        }
    }

    public void save() {
        YamlConfiguration config = new YamlConfiguration();

        config.set("settings.enabled", enabled);
        config.set("settings.max_claims_per_player", maxClaimsPerPlayer);
        config.set("settings.default_radius", defaultRadius);
        config.set("settings.max_radius", maxRadius);
        config.set("settings.starting_claim_blocks", startingClaimBlocks);

        for (Map.Entry<UUID, Long> entry : claimBlocks.entrySet()) {
            config.set("balances." + entry.getKey(), entry.getValue());

        }

        for (LandClaim claim : claims.values()) {
            String path = "claims." + claim.getId() + ".";

            config.set(path + "world_uuid", claim.getWorldId().toString());
            config.set(path + "world", claim.getWorldName());
            config.set(path + "owner_uuid", claim.getOwnerId().toString());
            config.set(path + "owner_name", claim.getOwnerName());
            config.set(path + "min_x", claim.getMinX());
            config.set(path + "min_z", claim.getMinZ());
            config.set(path + "max_x", claim.getMaxX());
            config.set(path + "max_z", claim.getMaxZ());
            config.set(path + "trusted", claim.getTrustedPlayers().stream().map(UUID::toString).toList());
            config.set(path + "claim_blocks_paid", paidClaims.contains(claim.getId()));
        }

        saveFile(config);
    }

    private void saveFile(YamlConfiguration config) {
        try {
            config.save(file);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not save LandClaims data", exception);
        }
    }

    public int getDefaultRadius() {
        return defaultRadius;
    }

    public int getMaxRadius() {
        return maxRadius;
    }

    public int getMaxClaimsPerPlayer() {
        return maxClaimsPerPlayer;
    }

    public long getStartingClaimBlocks() {
        return startingClaimBlocks;
    }
}
