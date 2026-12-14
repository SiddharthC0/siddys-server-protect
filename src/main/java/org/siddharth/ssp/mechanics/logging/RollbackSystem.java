
package org.siddharth.ssp.mechanics.logging;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.plugin.java.JavaPlugin;
import org.siddharth.ssp.logging.BlockChange;
import org.siddharth.ssp.logging.repository.BlockChangeRepository;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class RollbackSystem {

    private final JavaPlugin plugin;
    private final BlockChangeRepository repository;

    public RollbackSystem(
            JavaPlugin plugin,
            BlockChangeRepository repository
    ) {
        this.plugin = plugin;
        this.repository = repository;
    }

    public CompletableFuture<List<BlockChange>> preview(
            UUID player, long since, int limit
    ) {
        return repository.findRecent(player, null, since, limit);
    }

    public CompletableFuture<RollbackResult> rollback(
            UUID player, long since, int limit
    ) {
        CompletableFuture<RollbackResult> result = new CompletableFuture<>();

        repository.findRecent(player, null, since, limit)
                .whenComplete((changes, error) -> {
                    if (error != null) {
                        result.completeExceptionally(error);
                        return;
                    }

                    try {
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            try {
                                result.complete(apply(changes));
                            } catch (RuntimeException exception) {
                                result.completeExceptionally(exception);
                            }
                        });
                    } catch (RuntimeException exception) {
                        result.completeExceptionally(exception);
                    }
                });

        return result;
    }

    private RollbackResult apply(List<BlockChange> changes) {
        int restored = 0;
        int skipped = 0;

        Set<String> conflictedLocations = new HashSet<>();

        for (BlockChange change : changes) {
            String key = change.world() + ':'
                    + change.x() + ':'
                    + change.y() + ':'
                    + change.z();

            if (conflictedLocations.contains(key)) {
                skipped++;
                continue;
            }

            World world = Bukkit.getWorld(change.world());

            if (world == null ||
                    !world.isChunkLoaded(change.x() >> 4, change.z() >> 4)) {
                conflictedLocations.add(key);
                skipped++;
                continue;
            }

            Block block = world.getBlockAt(
                    change.x(), change.y(), change.z()
            );

            if (!block.getBlockData().getAsString()
                    .equals(change.afterData())) {
                conflictedLocations.add(key);
                skipped++;
                continue;
            }

            try {
                block.setBlockData(
                        Bukkit.createBlockData(change.beforeData()),
                        false
                );
                restored++;
            } catch (IllegalArgumentException exception) {
                conflictedLocations.add(key);
                skipped++;

                plugin.getLogger().warning(
                        "Could not restore block change "
                                + change.id() + ": "
                                + exception.getMessage()
                );
            }
        }

        return new RollbackResult(restored, skipped);
    }

    public record RollbackResult(int restored, int skipped) {}
}
