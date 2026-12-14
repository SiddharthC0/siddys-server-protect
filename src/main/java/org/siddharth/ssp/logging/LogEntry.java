
package org.siddharth.ssp.logging;

import java.util.UUID;

public record LogEntry(UUID playerUUID, String playerName, LogType type, String action, String world, Integer x, Integer y,
        Integer z, String details, long timestamp) {
    public LogEntry {
        if (type == null) {throw new IllegalArgumentException("Log type cannot be null.");}
        if (action == null || action.isBlank()) {throw new IllegalArgumentException("Log action cannot be empty.");}
        if (timestamp <= 0) {throw new IllegalArgumentException("Invalid log timestamp.");}
    }
}
