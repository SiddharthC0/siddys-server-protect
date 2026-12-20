package org.siddharth.ssp.mechanics.logging;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.java.JavaPlugin;
import org.siddharth.ssp.logging.BlockChange;
import org.siddharth.ssp.logging.repository.BlockChangeRepository;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

// import java.util.logging.ConsoleHandler;

public final class RollbackSystem {

    private final JavaPlugin plugin;
    private final BlockChangeRepository repository;
    private final Executor mainThread;

    public RollbackSystem(
            JavaPlugin plugin,
            BlockChangeRepository repository
    ) {
        this.plugin = Objects.requireNonNull(plugin);
        this.repository = Objects.requireNonNull(repository);
        this.mainThread = task -> Bukkit
                .getScheduler()
                .runTask(
                        plugin,
                        task
                );
    }

    public CompletableFuture<List<BlockChange>> preview(
            UUID player,
            long since,
            int limit
    ) {
        return repository.findRecent(
                player,
                null,
                since,
                limit
        );
    }

    public CompletableFuture<RollbackResult> rollback(
            UUID player,
            long since,
            int limit
    ) {
        return repository
                .findRecent(
                        player,
                        null,
                        since,
                        limit
                )
                .thenApplyAsync(
                        this::apply,
                        mainThread
                );
    }

    private RollbackResult apply(List<BlockChange> changes) {
        int restored = 0;
        int skipped = 0;

        Set<String> conflictedLocations = new HashSet<>();

        for (BlockChange change : changes) {
            String key = locationKey(change);

            if (conflictedLocations.contains(key)) {
                skipped++;
                continue;
            }

            if (restore(change)) {
                restored++;
                continue;
            }

            conflictedLocations.add(key);
            skipped++;
        }

        return new RollbackResult(
                restored,
                skipped
        );
    }

    private boolean restore(BlockChange change) {
        World world = Bukkit.getWorld(change.world());

        if (world == null) {
            return false;
        }

        int chunkX = change.x() >> 4;
        int chunkZ = change.z() >> 4;

        if (!world.isChunkLoaded(chunkX, chunkZ)
                && !world.loadChunk(chunkX, chunkZ, false)) {
            return false;
        }

        Block block = world.getBlockAt(
                change.x(),
                change.y(),
                change.z()
        );

        try {
            BlockData expected = Bukkit.createBlockData(
                    change.afterData()
            );

            if (!block.getBlockData().matches(expected)) {
                return false;
            }

            block.setBlockData(
                    Bukkit.createBlockData(
                            change.beforeData()
                    ),
                    false
            );

            return true;
        } catch (IllegalArgumentException exception) {
            plugin.getLogger().warning(
                    "Could not restore block change " + change.id() + ": " + exception.getMessage());

            return false;
        }
    }

    private static String locationKey(BlockChange change) {
        return change.world() + ":" + change.x() + ":" + change.y() + ":" + change.z();
    }

    public record RollbackResult(
            int restored,
            int skipped
    ) {}
}