package org.siddharth.ssp.mechanics.culling;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class CullingListener implements Listener {
    private final EntityCullingManager entities;
    private final BlockCullingManager blocks;

    public CullingListener(EntityCullingManager entities, BlockCullingManager blocks) {
        this.entities = entities;
        this.blocks = blocks;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        entities.removeViewer(player);
        entities.removeTarget(player);
        blocks.removeViewer(player);
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        Player player = event.getPlayer();
        entities.restoreViewer(player);
        blocks.clearViewerChunks(player);
    }
}
