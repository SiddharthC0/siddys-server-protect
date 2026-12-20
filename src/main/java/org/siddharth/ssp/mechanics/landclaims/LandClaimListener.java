package org.siddharth.ssp.mechanics.landclaims;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.block.BlockState;
import org.siddharth.ssp.mechanics.worldprotect.WorldProtect;

/** Applies claim restrictions after WorldProtect's own checks. */
public final class LandClaimListener implements Listener {
    private final LandClaimSystem landClaims;
    private final WorldProtect worldProtect;

    public LandClaimListener(LandClaimSystem landClaims, WorldProtect worldProtect) {
        this.landClaims = landClaims;
        this.worldProtect = worldProtect;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Location location = event.getBlockPlaced().getLocation();
        if (!worldProtect.canBuild(event.getPlayer(), location) || !landClaims.canBuild(event.getPlayer(), location)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Location location = event.getBlock().getLocation();
        if (!worldProtect.canBreak(event.getPlayer(), location) || !landClaims.canBuild(event.getPlayer(), location)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() != null) {
            Location location = event.getClickedBlock().getLocation();
            if (!worldProtect.canInteract(event.getPlayer(), location) || !landClaims.canBuild(event.getPlayer(), location)) event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityInteract(PlayerInteractEntityEvent event) {
        Location location = event.getRightClicked().getLocation();
        if (!worldProtect.canInteract(event.getPlayer(), location) || !landClaims.canBuild(event.getPlayer(), location)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        InventoryHolder holder = event.getInventory().getHolder();
        Location location = holder instanceof BlockState state ? state.getLocation() : event.getInventory().getLocation();
        if (location != null && (!worldProtect.canAccessContainers(player, location) || !landClaims.canBuild(player, location))) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        Location location = event.getEntity().getLocation();
        if (event.getEntity() instanceof Player && !worldProtect.canPvP(player, location)) {
            event.setCancelled(true);
            return;
        }
        if (!landClaims.canBuild(player, location)) event.setCancelled(true);
    }

}
