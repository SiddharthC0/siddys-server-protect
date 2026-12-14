package org.siddharth.ssp.mechanics.logging;

import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.siddharth.ssp.logging.database.DatabaseManager;
import org.siddharth.ssp.logging.repository.BlockChangeRepository;
import org.siddharth.ssp.logging.repository.LogRepository;
import org.siddharth.ssp.logging.tools.LogRetention;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

public final class LoggingSystem {

    private final JavaPlugin plugin;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final List<org.bukkit.event.Listener> registeredListeners = new ArrayList<>();

    private DatabaseManager database;
    private LogRepository repository;
    private BlockChangeRepository blockChangeRepository;
    private LoggingSettings settings;
    private LogRetention retention;
    private BukkitTask retentionTask;

    public LoggingSystem(JavaPlugin plugin) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null.");
        }
        this.plugin = plugin;
    }

    public CompletableFuture<Void> start() {
        if (!running.compareAndSet(false, true)) {
            return CompletableFuture.failedFuture(
                    new IllegalStateException("Logging system is already running.")
            );
        }

        settings = new LoggingSettings(plugin);
        settings.initialize();

        database = new DatabaseManager(plugin);
        repository = new LogRepository(database);
        blockChangeRepository = new BlockChangeRepository(database);
        retention = new LogRetention(repository);

        CompletableFuture<Void> result = new CompletableFuture<>();

        database.initialize().whenComplete((ignored, throwable) -> {
            if (throwable != null) {
                running.set(false);
                plugin.getLogger().severe(
                        "Logging database initialization failed: " + throwable.getMessage()
                );
                database.close();
                result.completeExceptionally(throwable);
                return;
            }

            if (!running.get() || !plugin.isEnabled()) {
                result.completeExceptionally(
                        new IllegalStateException("Logging system stopped during startup.")
                );
                database.close();
                return;
            }

            try {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (!running.get()) {
                        result.completeExceptionally(
                                new IllegalStateException("Logging system stopped during startup.")
                        );
                        return;
                    }

                    if (settings.isLoggingEnabled()) {
                        register(new LoggingListener(plugin, repository, settings));
                        register(new InventoryLoggingListener(plugin, repository, settings));
                        register(new WorldLoggingListener(plugin, repository, settings));
                    }

                    if (settings.isRollbackEnabled()) {
                        register(new BlockChangeLoggingListener(plugin, blockChangeRepository));
                    }

                    startRetention();
                    plugin.getLogger().info("Logging system initialized.");
                    result.complete(null);
                });
            } catch (RuntimeException exception) {
                running.set(false);
                database.close();
                result.completeExceptionally(exception);
            }
        });

        return result;
    }

    private void register(org.bukkit.event.Listener listener) {
        plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        registeredListeners.add(listener);
    }


    private void startRetention() {
        if (!settings.isRetentionEnabled()) return;

        long interval = settings.getRetentionIntervalHours() * 60L * 60L * 20L;

        retentionTask = plugin.getServer().getScheduler().runTaskTimerAsynchronously(
                plugin,
                () -> {
                    long cutoff = System.currentTimeMillis()
                            - java.util.concurrent.TimeUnit.DAYS.toMillis(settings.getRetentionDays());

                    CompletableFuture<Integer> logCleanup = retention.cleanup(settings.getRetentionDays());
                    CompletableFuture<Integer> blockCleanup = blockChangeRepository.deleteOlderThan(cutoff);

                    logCleanup.thenCombine(blockCleanup, Integer::sum)
                            .whenComplete((deleted, throwable) -> {
                                if (throwable != null) {
                                    plugin.getLogger().severe(
                                            "Log retention failed: " + throwable.getMessage()
                                    );
                                } else if (deleted > 0) {
                                    plugin.getLogger().info(
                                            "Log retention removed " + deleted + " old entries."
                                    );
                                }
                            });
                },
                interval,
                interval
        );
    }

    public void stop() {
        if (!running.compareAndSet(true, false)) return;

        if (retentionTask != null) {
            retentionTask.cancel();
            retentionTask = null;
        }

        for (org.bukkit.event.Listener listener : registeredListeners) {
            HandlerList.unregisterAll(listener);
        }
        registeredListeners.clear();

        if (database != null) {
            database.close();
            database = null;
        }

        repository = null;
        blockChangeRepository = null;
        retention = null;
        plugin.getLogger().info("Logging system stopped.");
    }

    public boolean isRunning() {
        return running.get();
    }

    public LogRepository getRepository() {
        return repository;
    }

    public BlockChangeRepository getBlockChangeRepository() {
        return blockChangeRepository;
    }

    public DatabaseManager getDatabase() {
        return database;
    }

    public LoggingSettings getSettings() {
        return settings;
    }
}
