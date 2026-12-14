
package org.siddharth.ssp.mechanics.behaviour;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.siddharth.ssp.mechanics.behaviour.checks.CombatChecks;
import org.siddharth.ssp.mechanics.behaviour.checks.InteractionChecks;
import org.siddharth.ssp.mechanics.behaviour.checks.MovementChecks;
import org.siddharth.ssp.mechanics.behaviour.checks.PacketChecks;

public final class BehaviourListener implements Listener {

    private final MovementChecks movement;
    private final CombatChecks combat;
    private final InteractionChecks interaction;
    private final PacketChecks packet;

    public BehaviourListener(
            MovementChecks movement,
            CombatChecks combat,
            InteractionChecks interaction,
            PacketChecks packet
    ) {
        this.movement = movement;
        this.combat = combat;
        this.interaction = interaction;
        this.packet = packet;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        if (event instanceof PlayerTeleportEvent teleport) {
            movement.handleTeleport(teleport);
            return;
        }

        movement.handle(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVelocity(PlayerVelocityEvent event) {
        movement.handleVelocity(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        combat.handle(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        interaction.handle(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        interaction.handle(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAnimation(PlayerAnimationEvent event) {
        packet.handle(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        packet.handle(event);
    }
}
