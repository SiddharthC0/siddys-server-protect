
package org.siddharth.ssp.mechanics.behaviour.checks;

import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.siddharth.ssp.mechanics.behaviour.BehaviourAnalyzer;
import org.siddharth.ssp.mechanics.behaviour.BehaviourConfig;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class InteractionChecks {

    private final BehaviourConfig config;
    private final BehaviourAnalyzer analyzer;

    private final Map<UUID, Deque<Long>> actions = new HashMap<>();

    public InteractionChecks(
            BehaviourConfig config,
            BehaviourAnalyzer analyzer
    ) {
        this.config = config;
        this.analyzer = analyzer;
    }

    public void handle(BlockBreakEvent event) {
        if (!event.isCancelled()) record(event.getPlayer());
    }

    public void handle(BlockPlaceEvent event) {
        if (!event.isCancelled()) record(event.getPlayer());
    }

    private void record(Player player) {
        if (!config.enabled("interaction.enabled")) return;

        long now = System.currentTimeMillis();

        Deque<Long> history = actions.computeIfAbsent(
                player.getUniqueId(),
                ignored -> new ArrayDeque<>()
        );

        history.addLast(now);

        while (!history.isEmpty() && now - history.peekFirst() > 1000L) {
            history.removeFirst();
        }

        int maximum = config.getInt(
                "interaction.max_actions_per_second", 25
        );

        if (history.size() != maximum + 1) return;

        analyzer.record(
                player,
                "Block interaction rate",
                "Observed more than " + maximum
                        + " block actions within one second.",
                config.getDouble("interaction.violation_weight", 1.0)
        );
    }

    public void clear() {
        actions.clear();
    }
}
