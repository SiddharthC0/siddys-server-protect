package org.siddharth.ssp.mechanics.antixray;

import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Set;

public final class OreTrackingListener implements Listener {
    private final JavaPlugin plugin;
    private final OreHistoryRepository history;
    private final OreDetectionEngine detection;
    private final Set<Material> trackedOres;

    public OreTrackingListener(
            JavaPlugin plugin,
            OreHistoryRepository history,
            OreDetectionEngine detection,
            Set<Material> trackedOres
    ) {
        this.plugin = plugin;
        this.history = history;
        this.detection = detection;
        this.trackedOres = Set.copyOf(trackedOres);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Material ore = event.getBlock().getType();
        if (!trackedOres.contains(ore)) return;

        var player = event.getPlayer();
        var block = event.getBlock();
        long timestamp = System.currentTimeMillis();
        String world = block.getWorld().getName();

        history.record(
                player.getUniqueId(), player.getName(), ore,
                world, block.getX(), block.getY(), block.getZ(), timestamp
        ).exceptionally(exception -> {
            plugin.getLogger().severe("Failed to record ore history: " + exception.getMessage());
            return null;
        });

        if (detection != null) {
            detection.record(player, ore, world,
                    block.getX(), block.getY(), block.getZ(), timestamp);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (detection != null) detection.remove(event.getPlayer().getUniqueId());
    }
}
