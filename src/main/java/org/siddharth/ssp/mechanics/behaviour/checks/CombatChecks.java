
package org.siddharth.ssp.mechanics.behaviour.checks;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.util.BoundingBox;
import org.siddharth.ssp.mechanics.behaviour.BehaviourAnalyzer;
import org.siddharth.ssp.mechanics.behaviour.BehaviourConfig;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CombatChecks {

    private final BehaviourConfig config;
    private final BehaviourAnalyzer analyzer;

    private final Map<UUID, Deque<Long>> attacks = new HashMap<>();
    private final Map<UUID, Long> lastReachViolation = new HashMap<>();

    public CombatChecks(
            BehaviourConfig config,
            BehaviourAnalyzer analyzer
    ) {
        this.config = config;
        this.analyzer = analyzer;
    }

    public void handle(EntityDamageByEntityEvent event) {
        if (!config.enabled("combat.enabled")) return;
        if (!(event.getDamager() instanceof Player player)) return;

        if (player.getGameMode() == GameMode.CREATIVE
                || player.getGameMode() == GameMode.SPECTATOR
                || player.isInsideVehicle()
                || player.isGliding()) {
            return;
        }

        Entity target = event.getEntity();

        if (target.getWorld() != player.getWorld()) return;

        checkReach(player, target);
        checkAttackRate(player);
    }

    private void checkReach(Player player, Entity target) {
        Location eye = player.getEyeLocation();
        BoundingBox box = target.getBoundingBox();

        double x = clamp(eye.getX(), box.getMinX(), box.getMaxX());
        double y = clamp(eye.getY(), box.getMinY(), box.getMaxY());
        double z = clamp(eye.getZ(), box.getMinZ(), box.getMaxZ());

        double dx = eye.getX() - x;
        double dy = eye.getY() - y;
        double dz = eye.getZ() - z;

        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);

        double maximum = config.getDouble("combat.max_reach", 4.2);

        if (distance <= maximum) return;

        long now = System.currentTimeMillis();
        long previous = lastReachViolation.getOrDefault(
                player.getUniqueId(), 0L
        );

        if (now - previous < 1500L) return;

        lastReachViolation.put(player.getUniqueId(), now);

        analyzer.record(
                player,
                "Combat reach",
                String.format(
                        "Attack distance %.2f blocks exceeded %.2f.",
                        distance,
                        maximum
                ),
                config.getDouble("combat.violation_weight", 1.5)
        );
    }

    private void checkAttackRate(Player player) {
        long now = System.currentTimeMillis();

        Deque<Long> history = attacks.computeIfAbsent(
                player.getUniqueId(),
                ignored -> new ArrayDeque<>()
        );

        history.addLast(now);

        while (!history.isEmpty() && now - history.peekFirst() > 1000L) {
            history.removeFirst();
        }

        int maximum = config.getInt(
                "combat.max_attacks_per_second", 16
        );

        if (history.size() <= maximum) return;

        // One report per burst, rather than one report per attack.
        if (history.size() == maximum + 1) {
            analyzer.record(
                    player,
                    "Attack frequency",
                    "Observed " + history.size()
                            + " successful attacks within one second.",
                    config.getDouble("combat.violation_weight", 1.5)
            );
        }
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    public void clear() {
        attacks.clear();
        lastReachViolation.clear();
    }
}
