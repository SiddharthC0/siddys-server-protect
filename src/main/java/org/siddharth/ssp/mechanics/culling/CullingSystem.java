package org.siddharth.ssp.mechanics.culling;

import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.concurrent.atomic.AtomicBoolean;

public final class CullingSystem {
    private final JavaPlugin plugin;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private CullingConfig config;
    private EntityCullingManager entities;
    private BlockCullingManager blocks;
    private CullingListener listener;
    private BukkitTask task;
    private long ticks;

    public CullingSystem(JavaPlugin plugin) {
        if (plugin == null) throw new IllegalArgumentException("Plugin cannot be null.");
        this.plugin = plugin;
    }

    public void start() {
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("Culling system is already running.");
        }
        try {
            config = new CullingConfig(plugin);
            config.load();
            if (!config.isEnabled()) {
                plugin.getLogger().info("Culling is disabled in its configuration.");
                return;
            }
            entities = new EntityCullingManager(plugin, config);
            blocks = new BlockCullingManager(plugin, config);
            listener = new CullingListener(entities, blocks);
            plugin.getServer().getPluginManager().registerEvents(listener, plugin);
            plugin.getServer().getPluginManager().registerEvents(blocks, plugin);

            task = plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
                if (!running.get()) return;
                ticks++;
                blocks.tick(ticks % config.updateIntervalTicks() == 0);
                if (ticks % config.updateIntervalTicks() == 0) entities.update();
            }, 1L, 1L);
            plugin.getLogger().info("Culling system initialized.");
        } catch (RuntimeException exception) {
            stop();
            throw exception;
        }
    }

    public void stop() {
        if (!running.compareAndSet(true, false)) return;
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (entities != null) entities.restoreAll();
        if (blocks != null) blocks.restoreAll();
        if (listener != null) HandlerList.unregisterAll(listener);
        if (blocks != null) HandlerList.unregisterAll(blocks);
        listener = null;
        entities = null;
        blocks = null;
        plugin.getLogger().info("Culling system stopped.");
    }

    public boolean isRunning() { return running.get(); }
    public CullingConfig getConfig() { return config; }
}
