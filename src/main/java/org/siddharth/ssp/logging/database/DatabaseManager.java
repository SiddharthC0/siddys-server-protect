
package org.siddharth.ssp.logging.database;

import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class DatabaseManager {

    private final JavaPlugin plugin;
    private final ExecutorService executor;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private Connection connection;

    public DatabaseManager(JavaPlugin plugin) {
        if (plugin == null) {
            throw new IllegalArgumentException("Plugin cannot be null.");
        }

        this.plugin = plugin;
        this.executor = Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "SSP-Database");
            thread.setDaemon(true);
            return thread;
        });
    }

    public CompletableFuture<Void> initialize() {
        return enqueue(() -> {
            File directory = new File(plugin.getDataFolder(), "logging");

            if (!directory.exists() && !directory.mkdirs()) {
                throw new SQLException("Could not create logging database directory.");
            }

            Class.forName("org.sqlite.JDBC");

            File databaseFile = new File(directory, "logs.db");
            connection = DriverManager.getConnection(
                    "jdbc:sqlite:" + databaseFile.getAbsolutePath()
            );

            try (var statement = connection.createStatement()) {
                statement.execute("PRAGMA journal_mode=WAL");
                statement.execute("PRAGMA foreign_keys=ON");
                statement.execute("PRAGMA busy_timeout=5000");
            }

            DatabaseInitializer.initialize(connection);
            plugin.getLogger().info("Logging database initialized.");
            return null;
        });
    }

    public <T> CompletableFuture<T> submit(SqlTask<T> task) {
        return enqueue(() -> {
            if (connection == null || connection.isClosed()) {
                throw new SQLException("Database is not initialized.");
            }

            return task.execute(connection);
        });
    }

    private <T> CompletableFuture<T> enqueue(SqlOperation<T> operation) {
        CompletableFuture<T> future = new CompletableFuture<>();

        if (closed.get()) {
            future.completeExceptionally(
                    new IllegalStateException("Database manager is closed.")
            );
            return future;
        }

        try {
            executor.execute(() -> {
                try {
                    future.complete(operation.execute());
                } catch (Exception exception) {
                    future.completeExceptionally(exception);
                }
            });
        } catch (RuntimeException exception) {
            future.completeExceptionally(exception);
        }

        return future;
    }


    public void close() {
        if (!closed.compareAndSet(false, true)) return;

        CompletableFuture<Void> closeFuture = new CompletableFuture<>();

        try {
            executor.execute(() -> {
                try {
                    if (connection != null && !connection.isClosed()) {
                        connection.close();
                    }
                    closeFuture.complete(null);
                } catch (Exception exception) {
                    closeFuture.completeExceptionally(exception);
                }
            });

            executor.shutdown();
            closeFuture.get(5, TimeUnit.SECONDS);

        } catch (Exception exception) {
            plugin.getLogger().severe(
                    "Database shutdown failed: " + exception.getMessage()
            );
            executor.shutdownNow();
        }
    }


    @FunctionalInterface
    public interface SqlTask<T> {
        T execute(Connection connection) throws Exception;
    }

    @FunctionalInterface
    private interface SqlOperation<T> {
        T execute() throws Exception;
    }
}
