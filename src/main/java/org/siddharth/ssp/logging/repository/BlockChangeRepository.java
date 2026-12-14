package org.siddharth.ssp.logging.repository;

import org.siddharth.ssp.logging.BlockChange;
import org.siddharth.ssp.logging.database.DatabaseManager;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class BlockChangeRepository {

    private final DatabaseManager database;

    public BlockChangeRepository(DatabaseManager database) {
        if (database == null) {
            throw new IllegalArgumentException("Database manager cannot be null.");
        }
        this.database = database;
    }

    public CompletableFuture<Long> saveBlockChange(
            UUID playerUUID,
            String playerName,
            String world,
            int x,
            int y,
            int z,
            String beforeData,
            String afterData
    ) {
        return database.submit(connection -> {
            String sql = """
                    INSERT INTO block_changes (
                        player_uuid, player_name, world, x, y, z,
                        before_data, after_data, timestamp
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;

            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, playerUUID == null ? null : playerUUID.toString());
                statement.setString(2, playerName);
                statement.setString(3, world);
                statement.setInt(4, x);
                statement.setInt(5, y);
                statement.setInt(6, z);
                statement.setString(7, beforeData);
                statement.setString(8, afterData);
                statement.setLong(9, System.currentTimeMillis());
                statement.executeUpdate();

                try (Statement idStatement = connection.createStatement();
                     ResultSet result = idStatement.executeQuery("SELECT last_insert_rowid()")) {
                    return result.next() ? result.getLong(1) : -1L;
                }
            }
        });
    }

    public CompletableFuture<List<BlockChange>> findRecent(
            UUID playerUUID,
            String world,
            long fromTimestamp,
            int limit
    ) {
        if (limit < 1) {
            return CompletableFuture.completedFuture(List.of());
        }

        return database.submit(connection -> {
            StringBuilder sql = new StringBuilder(
                    "SELECT * FROM block_changes WHERE timestamp >= ?"
            );
            if (playerUUID != null) sql.append(" AND player_uuid = ?");
            if (world != null && !world.isBlank()) sql.append(" AND world = ?");
            sql.append(" ORDER BY timestamp DESC, id DESC LIMIT ?");

            try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
                int index = 1;
                statement.setLong(index++, fromTimestamp);
                if (playerUUID != null) statement.setString(index++, playerUUID.toString());
                if (world != null && !world.isBlank()) statement.setString(index++, world);
                statement.setInt(index, limit);

                List<BlockChange> changes = new ArrayList<>();
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        String uuid = result.getString("player_uuid");
                        changes.add(new BlockChange(
                                result.getLong("id"),
                                uuid == null ? null : UUID.fromString(uuid),
                                result.getString("player_name"),
                                result.getString("world"),
                                result.getInt("x"),
                                result.getInt("y"),
                                result.getInt("z"),
                                result.getString("before_data"),
                                result.getString("after_data"),
                                result.getLong("timestamp")
                        ));
                    }
                }
                return changes;
            }
        });
    }

    public CompletableFuture<Integer> deleteOlderThan(long timestamp) {
        return database.submit(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "DELETE FROM block_changes WHERE timestamp < ?")) {
                statement.setLong(1, timestamp);
                return statement.executeUpdate();
            }
        });
    }
}
