package org.siddharth.ssp.mechanics.antixray;

import org.bukkit.Material;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class OreHistoryRepository {
    private final JavaPlugin plugin;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "SSP-Ore-History");
        thread.setDaemon(true);
        return thread;
    });
    private Connection connection;

    public OreHistoryRepository(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public CompletableFuture<Void> initialize() {
        return submit(() -> {
            File folder = new File(plugin.getDataFolder(), "antixray");
            if (!folder.exists() && !folder.mkdirs()) {
                throw new IllegalStateException("Could not create AntiXray data folder.");
            }
            connection = DriverManager.getConnection("jdbc:sqlite:" + new File(folder, "ore-history.db").getAbsolutePath());
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS ore_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        player_uuid TEXT NOT NULL,
                        player_name TEXT NOT NULL,
                        ore_type TEXT NOT NULL,
                        world TEXT NOT NULL,
                        x INTEGER NOT NULL,
                        y INTEGER NOT NULL,
                        z INTEGER NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """);
                statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_ore_history_player_time ON ore_history(player_uuid, timestamp)");
                statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_ore_history_ore_time ON ore_history(ore_type, timestamp)");
            }
            return null;
        });
    }

    public CompletableFuture<Void> record(UUID uuid, String playerName, Material ore,
                                          String world, int x, int y, int z, long timestamp) {
        return submit(() -> {
            String sql = "INSERT INTO ore_history (player_uuid, player_name, ore_type, world, x, y, z, timestamp) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, uuid.toString());
                statement.setString(2, playerName);
                statement.setString(3, ore.name());
                statement.setString(4, world);
                statement.setInt(5, x);
                statement.setInt(6, y);
                statement.setInt(7, z);
                statement.setLong(8, timestamp);
                statement.executeUpdate();
            }
            return null;
        });
    }

    private <T> CompletableFuture<T> submit(SqlTask<T> task) {
        CompletableFuture<T> future = new CompletableFuture<>();
        try {
            executor.execute(() -> {
                try {
                    future.complete(task.run());
                } catch (Throwable throwable) {
                    future.completeExceptionally(throwable);
                }
            });
        } catch (RuntimeException exception) {
            future.completeExceptionally(exception);
        }
        return future;
    }

    public void close() {
        try {
            executor.execute(() -> {
                try {
                    if (connection != null && !connection.isClosed()) connection.close();
                } catch (Exception exception) {
                    plugin.getLogger().warning("Could not close ore history database: " + exception.getMessage());
                }
            });
        } catch (RuntimeException ignored) {
            // Already shutting down.
        }
        executor.shutdown();
    }

    @FunctionalInterface
    private interface SqlTask<T> { T run() throws Exception; }
}
