package org.siddharth.ssp.mechanics.logging;

import org.bukkit.block.BlockState;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.siddharth.ssp.logging.repository.BlockChangeRepository;

import java.util.UUID;

public final class BlockChangeLoggingListener implements Listener {

    private final JavaPlugin plugin;
    private final BlockChangeRepository repository;

    public BlockChangeLoggingListener(JavaPlugin plugin, BlockChangeRepository repository) {
        if (plugin == null || repository == null) {
            throw new IllegalArgumentException("Plugin and repository cannot be null.");
        }
        this.plugin = plugin;
        this.repository = repository;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        var block = event.getBlock();
        save(
                event.getPlayer().getUniqueId(),
                event.getPlayer().getName(),
                block.getWorld().getName(),
                block.getX(), block.getY(), block.getZ(),
                block.getBlockData().getAsString(),
                "minecraft:air"
        );
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        var block = event.getBlockPlaced();
        BlockState replaced = event.getBlockReplacedState();
        save(
                event.getPlayer().getUniqueId(),
                event.getPlayer().getName(),
                block.getWorld().getName(),
                block.getX(), block.getY(), block.getZ(),
                replaced.getBlockData().getAsString(),
                block.getBlockData().getAsString()
        );
    }

    private void save(
            UUID uuid,
            String name,
            String world,
            int x,
            int y,
            int z,
            String before,
            String after
    ) {
        repository.saveBlockChange(uuid, name, world, x, y, z, before, after)
                .exceptionally(exception -> {
                    plugin.getLogger().severe(
                            "Failed to save block change: " + exception.getMessage()
                    );
                    return null;
                });
    }
}
