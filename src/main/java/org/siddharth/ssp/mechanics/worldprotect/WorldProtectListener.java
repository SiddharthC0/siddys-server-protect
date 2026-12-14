package org.siddharth.ssp.mechanics.worldprotect;

import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.vehicle.VehicleDestroyEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;

import java.util.Iterator;

public final class WorldProtectListener implements Listener {
    private final WorldProtect protect;

    public WorldProtectListener(WorldProtect protect) { this.protect = protect; }

    private boolean denied(Player player, org.bukkit.Location location, WorldProtect.Rule rule) {
        if (protect.isAllowed(player, location, rule)) return false;
        player.sendMessage("§cYou cannot do that in this protected area.");
        return true;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (denied(event.getPlayer(), event.getBlockPlaced().getLocation(), WorldProtect.Rule.BLOCK_PLACE)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (denied(event.getPlayer(), event.getBlock().getLocation(), WorldProtect.Rule.BLOCK_BREAK)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null) return;
        Block block = event.getClickedBlock();
        if (denied(event.getPlayer(), block.getLocation(), WorldProtect.Rule.BLOCK_INTERACT)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityInteract(PlayerInteractEntityEvent event) {
        if (denied(event.getPlayer(), event.getRightClicked().getLocation(), WorldProtect.Rule.ENTITY_INTERACT)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        Entity victim = event.getEntity();
        if (damager instanceof Player player) {
            WorldProtect.Rule rule = victim instanceof Player ? WorldProtect.Rule.PVP : WorldProtect.Rule.PVE;
            if (denied(player, victim.getLocation(), rule)) event.setCancelled(true);
        } else if (damager instanceof org.bukkit.projectiles.Projectile projectile
                && projectile.getShooter() instanceof Player player) {
            WorldProtect.Rule rule = victim instanceof Player ? WorldProtect.Rule.PVP : WorldProtect.Rule.PVE;
            if (denied(player, victim.getLocation(), rule)) event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onContainerOpen(org.bukkit.event.inventory.InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        org.bukkit.inventory.InventoryHolder holder = event.getInventory().getHolder();
        if (holder instanceof org.bukkit.block.BlockState state
                && denied(player, state.getLocation(), WorldProtect.Rule.CONTAINER_OPEN)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        WorldProtect.Rule rule = event.getEntity() instanceof org.bukkit.entity.TNTPrimed
                ? WorldProtect.Rule.TNT_EXPLOSION : WorldProtect.Rule.ENTITY_EXPLOSION;
        if (!protect.isEnabled()) return;
        event.blockList().removeIf(block -> !protect.isAllowed(null, block.getLocation(), rule));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (!protect.isEnabled()) return;
        event.blockList().removeIf(block -> !protect.isAllowed(null, block.getLocation(), WorldProtect.Rule.BLOCK_EXPLOSION));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        Player player = event.getPlayer();
        if (player != null && denied(player, event.getBlock().getLocation(), WorldProtect.Rule.FIRE_IGNITE)) event.setCancelled(true);
        else if (player == null && !protect.isAllowed(null, event.getBlock().getLocation(), WorldProtect.Rule.FIRE_SPREAD)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (!protect.isAllowed(null, event.getBlock().getLocation(), WorldProtect.Rule.FIRE_SPREAD)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        WorldProtect.Rule rule = event.getEntity() instanceof org.bukkit.entity.Monster
                ? WorldProtect.Rule.MONSTER_SPAWN : WorldProtect.Rule.ANIMAL_SPAWN;
        if (!protect.isAllowed(null, event.getLocation(), rule)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingPlace(HangingPlaceEvent event) {
        if (denied(event.getPlayer(), event.getBlock().getLocation(), WorldProtect.Rule.BLOCK_PLACE)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHangingBreak(HangingBreakByEntityEvent event) {
        if (event.getRemover() instanceof Player player
                && denied(player, event.getEntity().getLocation(), WorldProtect.Rule.BLOCK_BREAK)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        if (denied(event.getPlayer(), event.getBlock().getRelative(event.getBlockFace()).getLocation(), WorldProtect.Rule.BUCKET_USE)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        if (denied(event.getPlayer(), event.getBlock().getLocation(), WorldProtect.Rule.BUCKET_USE)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVehicleEnter(VehicleEnterEvent event) {
        if (event.getEntered() instanceof Player player
                && denied(player, event.getVehicle().getLocation(), WorldProtect.Rule.VEHICLE_USE)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVehicleDestroy(VehicleDestroyEvent event) {
        if (event.getAttacker() instanceof Player player
                && denied(player, event.getVehicle().getLocation(), WorldProtect.Rule.VEHICLE_DESTROY)) event.setCancelled(true);
    }
}
