
package org.siddharth.ssp.mechanics.logging;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.siddharth.ssp.logging.LogEntry;
import org.siddharth.ssp.logging.LogType;

public final class LogEventFactory {

    private LogEventFactory() {
    }

    public static LogEntry player(
            Player player,
            LogType type,
            String action,
            String details
    ) {
        return create(player, type, action, player.getLocation(), details);
    }

    public static LogEntry block(
            Player player,
            LogType type,
            String action,
            Block block,
            String details
    ) {
        return create(player, type, action, block.getLocation(), details);
    }

    public static LogEntry server(
            LogType type,
            String action,
            Location location,
            String details
    ) {
        return create(null, type, action, location, details);
    }

    public static LogEntry createEntityDeath(Player killer, Entity entity) {
        return create(
                killer,
                LogType.ENTITY,
                "ENTITY_DEATH",
                entity.getLocation(),
                "Entity: " + entity.getType()
        );
    }

    public static LogEntry create(
            Player player,
            LogType type,
            String action,
            Location location,
            String details
    ) {
        return new LogEntry(
                player == null ? null : player.getUniqueId(),
                player == null ? null : player.getName(),
                type,
                action,
                location == null || location.getWorld() == null
                        ? null : location.getWorld().getName(),
                location == null ? null : location.getBlockX(),
                location == null ? null : location.getBlockY(),
                location == null ? null : location.getBlockZ(),
                details,
                System.currentTimeMillis()
        );
    }
}
