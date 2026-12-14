package org.siddharth.ssp.mechanics.culling;

import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import io.papermc.paper.event.packet.PlayerChunkUnloadEvent;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class BlockCullingManager implements Listener {
    private static final BlockData HIDDEN_CHEST = Material.STONE.createBlockData();
    private static final BlockData HIDDEN_FLUID = Material.AIR.createBlockData();

    private final JavaPlugin plugin;
    private final CullingConfig config;
    private final Map<ChunkKey, Set<BlockPosition>> cachedBlocks = new HashMap<>();
    private final Map<UUID, Set<ChunkKey>> chunksByViewer = new HashMap<>();
    private final Map<UUID, Set<BlockPosition>> hiddenByViewer = new HashMap<>();
    private final Deque<ChunkScan> scanQueue = new ArrayDeque<>();
    private final Set<ChunkKey> queuedScans = new HashSet<>();

    public BlockCullingManager(JavaPlugin plugin, CullingConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerChunkLoad(PlayerChunkLoadEvent event) {
        if (!config.blocksEnabled() || (!config.chestBlocksEnabled() && !config.fluidsEnabled())) return;
        Player player = event.getPlayer();
        Chunk chunk = event.getChunk();
        ChunkKey key = key(chunk);
        chunksByViewer.computeIfAbsent(player.getUniqueId(), ignored -> new HashSet<>()).add(key);
        Set<BlockPosition> cached = cachedBlocks.get(key);
        if (cached != null) {
            applyChunk(player, key, cached);
        } else if (queuedScans.add(key)) {
            scanQueue.addLast(new ChunkScan(chunk, key));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerChunkUnload(PlayerChunkUnloadEvent event) {
        Player player = event.getPlayer();
        ChunkKey key = key(event.getChunk());
        Set<ChunkKey> chunks = chunksByViewer.get(player.getUniqueId());
        if (chunks != null) {
            chunks.remove(key);
            if (chunks.isEmpty()) chunksByViewer.remove(player.getUniqueId());
        }
        Set<BlockPosition> hidden = hiddenByViewer.get(player.getUniqueId());
        if (hidden != null) {
            hidden.removeIf(position -> position.chunk().equals(key));
            if (hidden.isEmpty()) hiddenByViewer.remove(player.getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) { scheduleRefresh(event.getBlock()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) { scheduleRefresh(event.getBlockPlaced()); }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFluidFlow(BlockFromToEvent event) {
        scheduleRefresh(event.getBlock());
        scheduleRefresh(event.getToBlock());
    }


    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        ChunkKey key = key(event.getChunk());
        cachedBlocks.remove(key);
        queuedScans.remove(key);
        scanQueue.removeIf(scan -> scan.key().equals(key));
    }

    public void tick(boolean updateViewers) {
        processOneScanSlice();
        if (updateViewers) updateViewers();
    }

    private void processOneScanSlice() {
        ChunkScan scan = scanQueue.peekFirst();
        if (scan == null) return;
        if (!scan.chunk().isLoaded()) {
            scanQueue.removeFirst();
            queuedScans.remove(scan.key());
            return;
        }

        World world = scan.chunk().getWorld();
        int minY = Math.max(world.getMinHeight(), config.blockScanMinY());
        int maxY = Math.min(world.getMaxHeight(), config.blockScanMaxY() + 1);
        if (scan.nextY() < minY) scan.setNextY(minY);
        int endY = Math.min(maxY, scan.nextY() + 16);
        Set<BlockPosition> found = scan.found();

        for (int y = scan.nextY(); y < endY; y++) {
            for (int localX = 0; localX < 16; localX++) {
                for (int localZ = 0; localZ < 16; localZ++) {
                    Material type = scan.chunk().getBlock(localX, y, localZ).getType();
                    BlockKind kind = classify(type);
                    if (kind != null) {
                        found.add(new BlockPosition(scan.key(), (scan.key().x() << 4) + localX,
                                y, (scan.key().z() << 4) + localZ, kind));
                    }
                }
            }
        }
        scan.setNextY(endY);

        if (endY >= maxY) {
            scanQueue.removeFirst();
            queuedScans.remove(scan.key());
            Set<BlockPosition> completed = Set.copyOf(found);
            cachedBlocks.put(scan.key(), completed);
            for (Player player : Bukkit.getOnlinePlayers()) {
                Set<ChunkKey> tracked = chunksByViewer.get(player.getUniqueId());
                if (tracked != null && tracked.contains(scan.key())) applyChunk(player, scan.key(), completed);
            }
        }
    }

    private void updateViewers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            Set<ChunkKey> chunks = chunksByViewer.get(player.getUniqueId());
            if (chunks == null || chunks.isEmpty()) continue;
            for (ChunkKey key : List.copyOf(chunks)) {
                Set<BlockPosition> positions = cachedBlocks.get(key);
                if (positions != null) applyChunk(player, key, positions);
            }
        }
    }

    private void applyChunk(Player player, ChunkKey key, Set<BlockPosition> positions) {
        if (!player.isOnline() || !player.getWorld().getUID().equals(key.worldId())) return;
        for (BlockPosition position : positions) applyPosition(player, position);
    }

    private void applyPosition(Player player, BlockPosition position) {
        World world = Bukkit.getWorld(position.chunk().worldId());
        if (world == null || !world.isChunkLoaded(position.chunk().x(), position.chunk().z())) return;
        Block block = world.getBlockAt(position.x(), position.y(), position.z());
        BlockKind currentKind = classify(block.getType());
        Set<BlockPosition> hidden = hiddenByViewer.computeIfAbsent(player.getUniqueId(), ignored -> new HashSet<>());
        boolean currentlyHidden = hidden.contains(position);

        if (currentKind == null || currentKind != position.kind()) {
            if (currentlyHidden) {
                player.sendBlockChange(block.getLocation(), block.getBlockData());
                hidden.remove(position);
            }
            return;
        }

        boolean shouldHide = outsideRange(player.getLocation(), block.getLocation(), position.kind());
        if (shouldHide && !currentlyHidden) {
            player.sendBlockChange(block.getLocation(), position.kind() == BlockKind.CHEST ? HIDDEN_CHEST : HIDDEN_FLUID);
            hidden.add(position);
        } else if (!shouldHide && currentlyHidden) {
            player.sendBlockChange(block.getLocation(), block.getBlockData());
            hidden.remove(position);
        }
        if (hidden.isEmpty()) hiddenByViewer.remove(player.getUniqueId());
    }

    private boolean outsideRange(Location viewer, Location block, BlockKind kind) {
        boolean chest = kind == BlockKind.CHEST;
        double horizontal = config.blockHorizontalRange(chest);
        double vertical = config.blockVerticalRange(chest);
        double dx = viewer.getX() - (block.getBlockX() + 0.5);
        double dz = viewer.getZ() - (block.getBlockZ() + 0.5);
        return dx * dx + dz * dz > horizontal * horizontal
                || Math.abs(viewer.getY() - (block.getBlockY() + 0.5)) > vertical;
    }

    private void scheduleRefresh(Block block) {
        if (!config.blocksEnabled()) return;
        try {
            Bukkit.getScheduler().runTask(plugin, () -> refreshBlock(block));
        } catch (IllegalStateException ignored) {
            // Plugin is shutting down.
        }
    }

    private void refreshBlock(Block block) {
        ChunkKey key = key(block.getChunk());
        Set<BlockPosition> positions = cachedBlocks.get(key);
        if (positions == null) return;
        Set<BlockPosition> updated = new HashSet<>(positions);
        List<BlockPosition> removed = new ArrayList<>();
        for (BlockPosition position : updated) {
            if (position.x() == block.getX() && position.y() == block.getY() && position.z() == block.getZ()) {
                removed.add(position);
            }
        }
        for (BlockPosition old : removed) {
            for (UUID viewerId : List.copyOf(chunksByViewer.keySet())) {
                Player viewer = Bukkit.getPlayer(viewerId);
                Set<BlockPosition> hidden = hiddenByViewer.get(viewerId);
                if (viewer != null && hidden != null && hidden.remove(old)) {
                    viewer.sendBlockChange(block.getLocation(), block.getBlockData());
                }
            }
            updated.remove(old);
        }
        BlockKind newKind = classify(block.getType());
        if (newKind != null) {
            updated.add(new BlockPosition(key, block.getX(), block.getY(), block.getZ(), newKind));
        }
        cachedBlocks.put(key, Set.copyOf(updated));
        for (UUID viewerId : List.copyOf(chunksByViewer.keySet())) {
            Player viewer = Bukkit.getPlayer(viewerId);
            Set<ChunkKey> tracked = chunksByViewer.get(viewerId);
            if (viewer != null && tracked != null && tracked.contains(key)) {
                if (newKind != null) applyPosition(viewer,
                        new BlockPosition(key, block.getX(), block.getY(), block.getZ(), newKind));
            }
        }
    }

    private BlockKind classify(Material material) {
        if (config.chestBlocksEnabled() && (material == Material.CHEST
                || material == Material.TRAPPED_CHEST || material == Material.ENDER_CHEST
                || material == Material.BARREL)) return BlockKind.CHEST;
        if (config.waterEnabled() && material == Material.WATER) return BlockKind.WATER;
        if (config.lavaEnabled() && material == Material.LAVA) return BlockKind.LAVA;
        return null;
    }

    private ChunkKey key(Chunk chunk) {
        return new ChunkKey(chunk.getWorld().getUID(), chunk.getX(), chunk.getZ());
    }

    public void removeViewer(Player player) {
        chunksByViewer.remove(player.getUniqueId());
        hiddenByViewer.remove(player.getUniqueId());
    }

    public void clearViewerChunks(Player player) {
        chunksByViewer.remove(player.getUniqueId());
        hiddenByViewer.remove(player.getUniqueId());
    }

    public void restoreAll() {
        for (Map.Entry<UUID, Set<BlockPosition>> entry : hiddenByViewer.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) continue;
            for (BlockPosition position : entry.getValue()) {
                World world = Bukkit.getWorld(position.chunk().worldId());
                if (world == null || !world.isChunkLoaded(position.chunk().x(), position.chunk().z())) continue;
                Block block = world.getBlockAt(position.x(), position.y(), position.z());
                player.sendBlockChange(block.getLocation(), block.getBlockData());
            }
        }
        hiddenByViewer.clear();
        chunksByViewer.clear();
        scanQueue.clear();
        queuedScans.clear();
        cachedBlocks.clear();
    }

    private enum BlockKind { CHEST, WATER, LAVA }
    private record ChunkKey(UUID worldId, int x, int z) {}
    private record BlockPosition(ChunkKey chunk, int x, int y, int z, BlockKind kind) {}

    private static final class ChunkScan {
        private final Chunk chunk;
        private final ChunkKey key;
        private final Set<BlockPosition> found = new HashSet<>();
        private int nextY;
        private ChunkScan(Chunk chunk, ChunkKey key) { this.chunk = chunk; this.key = key; }
        private Chunk chunk() { return chunk; }
        private ChunkKey key() { return key; }
        private Set<BlockPosition> found() { return found; }
        private int nextY() { return nextY; }
        private void setNextY(int nextY) { this.nextY = nextY; }
    }
}
