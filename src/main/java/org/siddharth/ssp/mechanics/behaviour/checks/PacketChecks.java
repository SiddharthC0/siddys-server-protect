
package org.siddharth.ssp.mechanics.behaviour.checks;

import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.siddharth.ssp.mechanics.behaviour.BehaviourAnalyzer;
import org.siddharth.ssp.mechanics.behaviour.BehaviourConfig;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class PacketChecks {

    private final BehaviourConfig config;
    private final BehaviourAnalyzer analyzer;

    private final Map<UUID, Deque<Long>> inputs = new HashMap<>();

    public PacketChecks(
            BehaviourConfig config,
            BehaviourAnalyzer analyzer
    ) {
        this.config = config;
        this.analyzer = analyzer;
    }

    public void handle(PlayerAnimationEvent event) {
        record(event.getPlayer());
    }

    public void handle(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        record(event.getPlayer());
    }

    private void record(Player player) {
        if (!config.enabled("packet.enabled")) return;

        long now = System.currentTimeMillis();

        Deque<Long> history = inputs.computeIfAbsent(
                player.getUniqueId(),
                ignored -> new ArrayDeque<>()
        );

        history.addLast(now);

        while (!history.isEmpty() && now - history.peekFirst() > 1000L) {
            history.removeFirst();
        }

        int maximum = config.getInt(
                "packet.max_input_events_per_second", 50
        );

        if (history.size() != maximum + 1) return;

        analyzer.record(
                player,
                "Input event frequency",
                "Observed more than " + maximum
                        + " input events within one second.",
                config.getDouble("packet.violation_weight", 0.75)
        );
    }

    public void clear() {
        inputs.clear();
    }
}
