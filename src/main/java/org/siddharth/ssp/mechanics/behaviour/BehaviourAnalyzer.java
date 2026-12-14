
package org.siddharth.ssp.mechanics.behaviour;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class BehaviourAnalyzer {

    private final JavaPlugin plugin;
    private final BehaviourConfig config;
    private final Map<UUID, PlayerEvidence> evidence = new HashMap<>();

    public BehaviourAnalyzer(JavaPlugin plugin, BehaviourConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    public void record(Player player, String check, String detail, double weight) {
        if (weight <= 0) return;

        PlayerEvidence state = evidence.computeIfAbsent(
                player.getUniqueId(),
                ignored -> new PlayerEvidence()
        );

        long now = System.currentTimeMillis();
        state.score = Math.min(100.0, state.score + weight);
        state.lastUpdated = now;

        double confidence = 100.0 * (1.0 - Math.exp(-state.score / 8.0));

        BehaviourViolation violation = new BehaviourViolation(
                player.getUniqueId(),
                player.getName(),
                check,
                detail,
                state.score,
                Math.min(99.0, confidence),
                Instant.now()
        );

        state.history.addFirst(violation);

        while (state.history.size() > config.getInt(
                "evidence.maximum_history", 30)) {
            state.history.removeLast();
        }

        alert(player, state, violation, now);
    }

    private void alert(
            Player player,
            PlayerEvidence state,
            BehaviourViolation violation,
            long now
    ) {
        if (!config.enabled("alerts.enabled")) return;
        if (state.score < config.getDouble("alerts.threshold", 5.0)) return;

        long cooldown = config.getInt("alerts.cooldown_seconds", 10) * 1000L;
        if (now - state.lastAlert < cooldown) return;

        state.lastAlert = now;

        String message = "[SSP] Behaviour | " + player.getName()
                + " | " + violation.check()
                + " | Score: " + String.format("%.1f", state.score)
                + " | Confidence: " + String.format("%.0f%%", violation.confidence())
                + " | " + violation.detail();

        plugin.getLogger().warning(message);

        String permission = config.getString(
                "alerts.permission",
                "ssp.behaviour.alerts"
        );

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.hasPermission(permission)) {
                online.sendMessage(message);
            }
        }
    }

    public double getScore(UUID playerId) {
        PlayerEvidence state = evidence.get(playerId);
        return state == null ? 0.0 : state.score;
    }

    public List<BehaviourViolation> getHistory(UUID playerId) {
        PlayerEvidence state = evidence.get(playerId);
        return state == null
                ? List.of()
                : new ArrayList<>(state.history);
    }

    public void decay() {
        double decay = config.getDouble("evidence.decay_per_minute", 0.5)
                / 60.0;

        long now = System.currentTimeMillis();

        evidence.entrySet().removeIf(entry -> {
            PlayerEvidence state = entry.getValue();

            state.score = Math.max(0.0, state.score - decay);

            return state.score == 0.0
                    && now - state.lastUpdated > 600_000L;
        });
    }

    public void clear(UUID playerId) {
        evidence.remove(playerId);
    }

    public void clearAll() {
        evidence.clear();
    }

    private static final class PlayerEvidence {
        private double score;
        private long lastUpdated;
        private long lastAlert;
        private final Deque<BehaviourViolation> history = new ArrayDeque<>();
    }
}
