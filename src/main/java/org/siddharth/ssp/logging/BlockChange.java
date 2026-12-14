package org.siddharth.ssp.logging;

import java.util.UUID;

public record BlockChange(
        long id,
        UUID playerUUID,
        String playerName,
        String world,
        int x,
        int y,
        int z,
        String beforeData,
        String afterData,
        long timestamp
) {
    public BlockChange {
        if (world == null || world.isBlank()) {
            throw new IllegalArgumentException("World cannot be null or blank.");
        }
        if (beforeData == null || beforeData.isBlank()) {
            throw new IllegalArgumentException("Previous block data cannot be null or blank.");
        }
        if (afterData == null || afterData.isBlank()) {
            throw new IllegalArgumentException("New block data cannot be null or blank.");
        }
    }
}
