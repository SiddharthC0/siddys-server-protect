
package org.siddharth.ssp.mechanics.logging;

import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.siddharth.ssp.logging.LogType;
import org.siddharth.ssp.logging.repository.LogRepository;

public final class WorldLoggingListener implements Listener {

    private final JavaPlugin plugin;
    private final LogRepository repository;
    private final LoggingSettings settings;

    public WorldLoggingListener(
            JavaPlugin plugin,
            LogRepository repository,
            LoggingSettings settings
    ) {
        this.plugin = plugin;
        this.repository = repository;
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBurn(BlockBurnEvent event) {
        if (!settings.isEnabled("environment")) return;

        save(LogEventFactory.server(
                LogType.FIRE,
                "BLOCK_BURN",
                event.getBlock().getLocation(),
                "Burned block: " + event.getBlock().getType()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockIgnite(BlockIgniteEvent event) {
        if (!settings.isEnabled("environment")) return;

        save(LogEventFactory.block(
                event.getPlayer(),
                LogType.FIRE,
                "BLOCK_IGNITE",
                event.getBlock(),
                "Cause: " + event.getCause()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockSpread(BlockSpreadEvent event) {
        if (!settings.isEnabled("environment")) return;

        save(LogEventFactory.server(
                LogType.ENVIRONMENT,
                "BLOCK_SPREAD",
                event.getBlock().getLocation(),
                "Source: " + event.getSource().getType()
                        + ", Result: " + event.getNewState().getType()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockForm(BlockFormEvent event) {
        if (!settings.isEnabled("environment")) return;

        save(LogEventFactory.server(
                LogType.ENVIRONMENT,
                "BLOCK_FORM",
                event.getBlock().getLocation(),
                "New state: " + event.getNewState().getType()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockFade(BlockFadeEvent event) {
        if (!settings.isEnabled("environment")) return;

        save(LogEventFactory.server(
                LogType.ENVIRONMENT,
                "BLOCK_FADE",
                event.getBlock().getLocation(),
                "New state: " + event.getNewState().getType()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLeavesDecay(LeavesDecayEvent event) {
        if (!settings.isEnabled("environment")) return;

        save(LogEventFactory.server(
                LogType.ENVIRONMENT,
                "LEAVES_DECAY",
                event.getBlock().getLocation(),
                "Leaves decayed"
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockFromTo(BlockFromToEvent event) {
        if (!settings.isEnabled("environment")) return;

        Block source = event.getBlock();

        save(LogEventFactory.server(
                LogType.ENVIRONMENT,
                "BLOCK_FLOW",
                event.getToBlock().getLocation(),
                "Source: " + source.getType()
                        + ", Destination: " + event.getToBlock().getType()
        ));
    }

    private void save(org.siddharth.ssp.logging.LogEntry entry) {
        repository.save(entry).whenComplete((id, throwable) -> {
            if (throwable != null) {
                plugin.getLogger().severe(
                        "Failed to save world log: " + throwable.getMessage()
                );
            }
        });
    }
}
