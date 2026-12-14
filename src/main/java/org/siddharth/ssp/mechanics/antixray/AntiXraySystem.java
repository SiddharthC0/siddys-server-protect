package org.siddharth.ssp.mechanics.antixray;

import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AntiXraySystem {
    private final JavaPlugin plugin;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private AntiXrayConfig config;
    private OreHistoryRepository history;
    private OreDetectionEngine detection;
    private OreTrackingListener listener;

    public AntiXraySystem(JavaPlugin plugin) {
        if (plugin == null) throw new IllegalArgumentException("Plugin cannot be null.");
        this.plugin = plugin;
    }

    public CompletableFuture<Void> start() {
        if (!running.compareAndSet(false, true)) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("AntiXray is already running.")
            );
        }

        try {
            config = new AntiXrayConfig(plugin);
            config.load();

            if (!config.isEnabled()) {
                plugin.getLogger().info("SSP AntiXray tracking is disabled in its configuration.");
                return CompletableFuture.completedFuture(null);
            }

            history = new OreHistoryRepository(plugin);
            detection = new OreDetectionEngine(plugin, config);

            if (!config.isDetectionEnabled()) {
                plugin.getLogger().info("AntiXray ore history enabled; detection is disabled.");
            }
        } catch (RuntimeException exception) {
            running.set(false);
            return CompletableFuture.failedFuture(exception);
        }

        return history.initialize().thenCompose(ignored -> {
            CompletableFuture<Void> result = new CompletableFuture<>();
            try {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!running.get() || !plugin.isEnabled()) {
                        result.completeExceptionally(
                                new IllegalStateException("AntiXray stopped during startup.")
                        );
                        return;
                    }

                    listener = new OreTrackingListener(
                            plugin,
                            history,
                            config.isDetectionEnabled() ? detection : null,
                            config.trackedOres()
                    );
                    plugin.getServer().getPluginManager().registerEvents(listener, plugin);
                    plugin.getLogger().info("AntiXray ore tracking initialized.");
                    result.complete(null);
                });
            } catch (RuntimeException exception) {
                result.completeExceptionally(exception);
            }
            return result;
        }).exceptionallyCompose(exception -> {
            stop();
            return CompletableFuture.failedFuture(exception);
        });
    }

    public void stop() {
        if (!running.compareAndSet(true, false)) return;

        if (listener != null) {
            HandlerList.unregisterAll(listener);
            listener = null;
        }

        if (detection != null) detection.clear();

        if (history != null) {
            history.close();
            history = null;
        }

        detection = null;
        plugin.getLogger().info("AntiXray stopped.");
    }

    public boolean isRunning() {
        return running.get();
    }

    public AntiXrayConfig getConfig() {
        return config;
    }
}
