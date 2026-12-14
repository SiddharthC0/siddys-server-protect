package org.siddharth.ssp.logging.repository;
import org.siddharth.ssp.logging.LogType;
import java.util.UUID;
public record LogQuery(UUID playerUUID, LogType type, String world, String action, Long fromTimestamp,
        Long toTimestamp, int limit, int offset
) {
    public LogQuery {
        limit = Math.max(1, Math.min(limit, 1000));
        offset = Math.max(0, offset);
    }

    public static LogQuery recent(int limit) {
        return new LogQuery(null, null, null, null, null, null, limit, 0);
    }

    public static LogQuery player(UUID uuid, int limit) {
        return new LogQuery(uuid, null, null, null, null, null, limit, 0);
    }

    public static LogQuery type(LogType type, int limit) {
        return new LogQuery(null, type, null, null, null, null, limit, 0);
    }
}
