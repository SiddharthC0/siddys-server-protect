package org.siddharth.ssp.mechanics.antixray;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class OreDetectionEngine {
    private final JavaPlugin plugin;
    private final AntiXrayConfig config;
    private final Map<UUID, Map<Material, MiningSession>> sessions = new HashMap<>();

    public OreDetectionEngine(JavaPlugin plugin, AntiXrayConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    public void record(Player player, Material ore, int x, int y, int z, long timestamp) {
        record(player, ore, player.getWorld().getName(), x, y, z, timestamp);
    }

    public void record(Player player, Material ore, String world,
                       int x, int y, int z, long timestamp) {
        if (player == null || ore == null || world == null || world.isBlank()) return;

        Map<Material, MiningSession> playerSessions =
                sessions.computeIfAbsent(player.getUniqueId(), ignored -> new HashMap<>());
        MiningSession session = playerSessions.computeIfAbsent(ore, ignored -> new MiningSession());
        session.prune(timestamp - config.evaluationWindowMillis());

        Cluster matching = null;
        for (Cluster cluster : session.clusters) {
            if (cluster.world.equals(world)
                    && timestamp - cluster.lastTimestamp <= config.veinSuppressionMillis()
                    && distanceSquared(cluster.x, cluster.y, cluster.z, x, y, z)
                    <= config.veinRadiusSquared()) {
                matching = cluster;
                break;
            }
        }

        if (matching == null) {
            session.clusters.add(new Cluster(world, x, y, z, timestamp));
        } else {
            matching.x = x;
            matching.y = y;
            matching.z = z;
            matching.lastTimestamp = timestamp;
        }

        if (session.clusters.size() >= config.minimumVeinGroups()
                && timestamp - session.lastAlert >= config.alertCooldownMillis()) {
            session.lastAlert = timestamp;
            alert(player, ore, session.clusters.size());
        }
    }

    public void remove(UUID playerId) {
        if (playerId != null) sessions.remove(playerId);
    }

    public void clear() {
        sessions.clear();
    }

    private void alert(Player player, Material ore, int groups) {
        String permission = config.alertPermission();
        String message = "§8[§cSSP AntiXray§8] §e" + player.getName()
                + " §7has mined §f" + groups + " §7separate " + ore.name()
                + " discovery groups within the configured evaluation window.";
        Bukkit.getOnlinePlayers().stream()
                .filter(recipient -> recipient.hasPermission(permission))
                .forEach(recipient -> recipient.sendMessage(message));
        plugin.getLogger().warning("AntiXray alert: " + player.getName()
                + " - " + ore.name() + " - " + groups + " discovery groups.");
    }

    private static double distanceSquared(int x1, int y1, int z1,
                                          int x2, int y2, int z2) {
        long dx = (long) x1 - x2;
        long dy = (long) y1 - y2;
        long dz = (long) z1 - z2;
        return (double) dx * dx + (double) dy * dy + (double) dz * dz;
    }

    private static final class MiningSession {
        private final List<Cluster> clusters = new ArrayList<>();
        private long lastAlert;

        private void prune(long cutoff) {
            Iterator<Cluster> iterator = clusters.iterator();
            while (iterator.hasNext()) {
                if (iterator.next().lastTimestamp < cutoff) iterator.remove();
            }
        }
    }

    private static final class Cluster {
        private final String world;
        private int x, y, z;
        private long lastTimestamp;

        private Cluster(String world, int x, int y, int z, long timestamp) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.lastTimestamp = timestamp;
        }
    }
}
