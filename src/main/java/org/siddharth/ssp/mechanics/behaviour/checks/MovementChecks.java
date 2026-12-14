
package org.siddharth.ssp.mechanics.behaviour.checks;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerVelocityEvent;
import org.bukkit.potion.PotionEffectType;
import org.siddharth.ssp.mechanics.behaviour.BehaviourAnalyzer;
import org.siddharth.ssp.mechanics.behaviour.BehaviourConfig;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class MovementChecks {

    private final BehaviourConfig config;
    private final BehaviourAnalyzer analyzer;

    private final Map<UUID, Long> ignoredUntil = new HashMap<>();
    private final Map<UUID, Long> lastViolation = new HashMap<>();

    public MovementChecks(
            BehaviourConfig config,
            BehaviourAnalyzer analyzer
    ) {
        this.config = config;
        this.analyzer = analyzer;
    }

    public void handle(PlayerMoveEvent event) {
        if (!config.enabled("movement.enabled")) return;

        Player player = event.getPlayer();
        Location from = event.getFrom();
        Location to = event.getTo();

        if (to == null || from.getWorld() != to.getWorld()) return;

        long now = System.currentTimeMillis();

        if (now < ignoredUntil.getOrDefault(player.getUniqueId(), 0L)) return;

        if (player.getGameMode() != GameMode.SURVIVAL
                && player.getGameMode() != GameMode.ADVENTURE) {
            return;
        }

        if (player.isFlying()
                || player.isGliding()
                || player.isInsideVehicle()
                || player.isSwimming()
                || player.isClimbing()
                || player.isRiptiding()
                || player.isInWater()) {
            return;
        }

        if (player.getActivePotionEffects().stream().anyMatch(
                effect -> effect.getType().equals(PotionEffectType.SPEED)
        )) {
            return;
        }

        if (player.getVelocity().lengthSquared() > 0.36) return;

        double dx = to.getX() - from.getX();
        double dz = to.getZ() - from.getZ();

        double distance = Math.sqrt(dx * dx + dz * dz);

        double maximum = config.getDouble(
                "movement.max_distance_per_move", 1.45
        );

        if (distance <= maximum) return;

        long cooldown = config.getInt("movement.cooldown_ms", 1000);
        long previous = lastViolation.getOrDefault(
                player.getUniqueId(), 0L
        );

        if (now - previous < cooldown) return;

        lastViolation.put(player.getUniqueId(), now);

        analyzer.record(
                player,
                "Movement",
                String.format(
                        "Horizontal displacement %.2f blocks exceeded %.2f.",
                        distance,
                        maximum
                ),
                config.getDouble("movement.violation_weight", 1.5)
        );
    }

    public void handleTeleport(PlayerTeleportEvent event) {
        ignoredUntil.put(
                event.getPlayer().getUniqueId(),
                System.currentTimeMillis() + 1500L
        );
    }

    public void handleVelocity(PlayerVelocityEvent event) {
        ignoredUntil.put(
                event.getPlayer().getUniqueId(),
                System.currentTimeMillis() + 1000L
        );
    }

    public void clear() {
        ignoredUntil.clear();
        lastViolation.clear();
    }
}
