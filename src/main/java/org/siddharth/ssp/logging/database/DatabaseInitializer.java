package org.siddharth.ssp.logging.database;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class DatabaseInitializer {

    private DatabaseInitializer() {
    }

    public static void initialize(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS server_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        player_uuid TEXT,
                        player_name TEXT,
                        log_type TEXT NOT NULL,
                        action TEXT NOT NULL,
                        world TEXT,
                        x INTEGER,
                        y INTEGER,
                        z INTEGER,
                        details TEXT,
                        timestamp INTEGER NOT NULL
                    )
                    """);

            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_logs_player ON server_logs(player_uuid)");
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_logs_type ON server_logs(log_type)");
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_logs_timestamp ON server_logs(timestamp)");
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_logs_world ON server_logs(world)");

            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS block_changes (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        player_uuid TEXT,
                        player_name TEXT,
                        world TEXT NOT NULL,
                        x INTEGER NOT NULL,
                        y INTEGER NOT NULL,
                        z INTEGER NOT NULL,
                        before_data TEXT NOT NULL,
                        after_data TEXT NOT NULL,
                        timestamp INTEGER NOT NULL
                    )
                    """);

            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_block_changes_player ON block_changes(player_uuid)");
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_block_changes_timestamp ON block_changes(timestamp)");
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_block_changes_world_position ON block_changes(world, x, y, z)");
        }
    }
}
