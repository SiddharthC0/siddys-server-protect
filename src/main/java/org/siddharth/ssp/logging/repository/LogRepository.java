
package org.siddharth.ssp.logging.repository;

import org.siddharth.ssp.logging.LogEntry;
import org.siddharth.ssp.logging.LogType;
import org.siddharth.ssp.logging.database.DatabaseManager;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class LogRepository {

    private final DatabaseManager database;

    public LogRepository(DatabaseManager database) {
        if (database == null) {
            throw new IllegalArgumentException("Database manager cannot be null.");
        }
        this.database = database;
    }

    public CompletableFuture<Long> save(LogEntry entry) {
        return database.submit(connection -> {
            String sql = """
                INSERT INTO server_logs (
                    player_uuid, player_name, log_type, action,
                    world, x, y, z, details, timestamp
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, entry.playerUUID() == null ? null : entry.playerUUID().toString());
                statement.setString(2, entry.playerName());
                statement.setString(3, entry.type().name());
                statement.setString(4, entry.action());
                statement.setString(5, entry.world());

                setInteger(statement, 6, entry.x());
                setInteger(statement, 7, entry.y());
                setInteger(statement, 8, entry.z());

                statement.setString(9, entry.details());
                statement.setLong(10, entry.timestamp());

                statement.executeUpdate();

                try (Statement idStatement = connection.createStatement();
                     ResultSet result = idStatement.executeQuery("SELECT last_insert_rowid()")) {
                    return result.next() ? result.getLong(1) : -1L;
                }
            }
        });
    }

    public CompletableFuture<List<LogEntry>> findRecent(int limit) {
        return search(LogQuery.recent(limit));
    }

    public CompletableFuture<List<LogEntry>> search(LogQuery query) {
        return database.submit(connection -> {
            StringBuilder sql = new StringBuilder(
                    "SELECT * FROM server_logs WHERE 1=1"
            );

            List<Object> parameters = new ArrayList<>();

            if (query.playerUUID() != null) {
                sql.append(" AND player_uuid = ?");
                parameters.add(query.playerUUID().toString());
            }

            if (query.type() != null) {
                sql.append(" AND log_type = ?");
                parameters.add(query.type().name());
            }

            if (query.world() != null && !query.world().isBlank()) {
                sql.append(" AND world = ?");
                parameters.add(query.world());
            }

            if (query.action() != null && !query.action().isBlank()) {
                sql.append(" AND action LIKE ?");
                parameters.add("%" + query.action() + "%");
            }

            if (query.fromTimestamp() != null) {
                sql.append(" AND timestamp >= ?");
                parameters.add(query.fromTimestamp());
            }

            if (query.toTimestamp() != null) {
                sql.append(" AND timestamp <= ?");
                parameters.add(query.toTimestamp());
            }

            sql.append(" ORDER BY timestamp DESC LIMIT ? OFFSET ?");

            try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
                int index = 1;

                for (Object parameter : parameters) {
                    statement.setObject(index++, parameter);
                }

                statement.setInt(index++, query.limit());
                statement.setInt(index, query.offset());

                List<LogEntry> entries = new ArrayList<>();

                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        String uuid = result.getString("player_uuid");

                        entries.add(new LogEntry(
                                uuid == null ? null : UUID.fromString(uuid),
                                result.getString("player_name"),
                                LogType.valueOf(result.getString("log_type")),
                                result.getString("action"),
                                result.getString("world"),
                                getInteger(result, "x"),
                                getInteger(result, "y"),
                                getInteger(result, "z"),
                                result.getString("details"),
                                result.getLong("timestamp")
                        ));
                    }
                }

                return entries;
            }
        });
    }

    public CompletableFuture<Integer> deleteOlderThan(long timestamp) {
        return database.submit(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "DELETE FROM server_logs WHERE timestamp < ?"
            )) {
                statement.setLong(1, timestamp);
                return statement.executeUpdate();
            }
        });
    }

    public CompletableFuture<Long> count() {
        return database.submit(connection -> {
            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery(
                         "SELECT COUNT(*) FROM server_logs"
                 )) {
                return result.next() ? result.getLong(1) : 0L;
            }
        });
    }

    private static void setInteger(
            PreparedStatement statement,
            int index,
            Integer value
    ) throws Exception {
        if (value == null) {
            statement.setNull(index, Types.INTEGER);
        } else {
            statement.setInt(index, value);
        }
    }

    private static Integer getInteger(ResultSet result, String column) throws Exception {
        int value = result.getInt(column);
        return result.wasNull() ? null : value;
    }
}
