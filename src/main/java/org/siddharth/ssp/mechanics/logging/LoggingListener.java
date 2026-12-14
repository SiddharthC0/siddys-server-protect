
package org.siddharth.ssp.mechanics.logging;

import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.plugin.java.JavaPlugin;
import org.siddharth.ssp.logging.LogEntry;
import org.siddharth.ssp.logging.LogType;
import org.siddharth.ssp.logging.repository.LogRepository;

import java.util.concurrent.CompletionException;

public final class LoggingListener implements Listener {

    private final JavaPlugin plugin;
    private final LogRepository repository;
    private final LoggingSettings settings;

    public LoggingListener(
            JavaPlugin plugin,
            LogRepository repository,
            LoggingSettings settings
    ) {
        this.plugin = plugin;
        this.repository = repository;
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (!settings.isEnabled("blocks")) return;

        Block block = event.getBlock();

        save(LogEventFactory.block(
                event.getPlayer(), LogType.BLOCK,
                "BLOCK_BREAK", block, "Block: " + block.getType()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!settings.isEnabled("blocks")) return;

        Block block = event.getBlockPlaced();

        save(LogEventFactory.block(
                event.getPlayer(), LogType.BLOCK,
                "BLOCK_PLACE", block, "Block: " + block.getType()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        if (!settings.isEnabled("players")) return;

        save(LogEventFactory.player(
                event.getPlayer(), LogType.PLAYER,
                "PLAYER_JOIN", "Player joined the server"
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        if (!settings.isEnabled("players")) return;

        save(LogEventFactory.player(
                event.getPlayer(), LogType.PLAYER,
                "PLAYER_QUIT", "Player left the server"
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        if (!settings.isEnabled("players")) return;

        save(LogEventFactory.player(
                event.getEntity(), LogType.DEATH,
                "PLAYER_DEATH", "Message: " + event.getDeathMessage()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (!settings.isEnabled("interactions")) return;

        Block block = event.getClickedBlock();
        if (block == null) return;

        save(LogEventFactory.block(
                event.getPlayer(), LogType.BLOCK,
                "BLOCK_INTERACT", block,
                "Interaction: " + event.getAction()
                        + ", Block: " + block.getType()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (!settings.isEnabled("entities")) return;

        Player player = getPlayer(event.getDamager());
        if (player == null) return;

        Entity target = event.getEntity();

        save(LogEventFactory.player(
                player, LogType.ENTITY, "ENTITY_DAMAGE",
                "Target: " + target.getType()
                        + ", Damage: " + event.getFinalDamage()
                        + ", Cause: " + event.getCause()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntityDeath(EntityDeathEvent event) {
        if (!settings.isEnabled("entities")) return;

        save(LogEventFactory.createEntityDeath(
                event.getEntity().getKiller(),
                event.getEntity()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (!settings.isEnabled("explosions")) return;

        save(LogEventFactory.server(
                LogType.EXPLOSION, "ENTITY_EXPLOSION",
                event.getLocation(),
                "Entity: " + event.getEntityType()
                        + ", Affected blocks: " + event.blockList().size()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (!settings.isEnabled("explosions")) return;

        save(LogEventFactory.server(
                LogType.EXPLOSION, "BLOCK_EXPLOSION",
                event.getBlock().getLocation(),
                "Affected blocks: " + event.blockList().size()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (!settings.isEnabled("buckets")) return;

        save(LogEventFactory.block(
                event.getPlayer(), LogType.BUCKET,
                "BUCKET_EMPTY", event.getBlockClicked(),
                "Bucket: " + event.getBucket()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (!settings.isEnabled("buckets")) return;

        save(LogEventFactory.block(
                event.getPlayer(), LogType.BUCKET,
                "BUCKET_FILL", event.getBlockClicked(),
                "Bucket: " + event.getBucket()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onTeleport(PlayerTeleportEvent event) {
        if (!settings.isEnabled("teleports")) return;

        save(LogEventFactory.player(
                event.getPlayer(), LogType.TELEPORT,
                "PLAYER_TELEPORT",
                "From: " + event.getFrom()
                        + ", To: " + event.getTo()
                        + ", Cause: " + event.getCause()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        if (!settings.isEnabled("players")) return;

        save(LogEventFactory.player(
                event.getPlayer(), LogType.ADMIN,
                "GAMEMODE_CHANGE",
                "New game mode: " + event.getNewGameMode()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!settings.isEnabled("commands")) return;

        String command = event.getMessage().split(" ")[0];

        save(LogEventFactory.player(
                event.getPlayer(), LogType.COMMAND,
                "PLAYER_COMMAND",
                "Command: " + command
        ));
    }

    private Player getPlayer(Entity entity) {
        if (entity instanceof Player player) return player;

        if (entity instanceof Projectile projectile) {
            ProjectileSource source = projectile.getShooter();
            if (source instanceof Player player) return player;
        }

        return null;
    }

    private void save(LogEntry entry) {
        repository.save(entry).whenComplete((id, throwable) -> {
            if (throwable != null) {
                Throwable cause = throwable instanceof CompletionException
                        ? throwable.getCause() : throwable;

                plugin.getLogger().severe(
                        "Failed to save log entry: " + cause.getMessage()
                );
            }
        });
    }
}
