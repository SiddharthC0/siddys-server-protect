
package org.siddharth.ssp.mechanics.behaviour;

import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.siddharth.ssp.mechanics.behaviour.checks.CombatChecks;
import org.siddharth.ssp.mechanics.behaviour.checks.InteractionChecks;
import org.siddharth.ssp.mechanics.behaviour.checks.MovementChecks;
import org.siddharth.ssp.mechanics.behaviour.checks.PacketChecks;

public final class PlayerBehaviourSystem {

    private final JavaPlugin plugin;

    private BehaviourConfig config;
    private BehaviourAnalyzer analyzer;

    private MovementChecks movement;
    private CombatChecks combat;
    private InteractionChecks interaction;
    private PacketChecks packet;

    private BehaviourListener listener;
    private BukkitTask decayTask;

    private boolean running;

    public PlayerBehaviourSystem(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (running) return;

        config = new BehaviourConfig(plugin);
        analyzer = new BehaviourAnalyzer(plugin, config);

        running = true;
        register();
    }

    private void register() {
        if (!config.isEnabled()) {
            plugin.getLogger().info("Behaviour is disabled in behaviour.yml.");
            return;
        }

        movement = new MovementChecks(config, analyzer);
        combat = new CombatChecks(config, analyzer);
        interaction = new InteractionChecks(config, analyzer);
        packet = new PacketChecks(config, analyzer);

        listener = new BehaviourListener(
                movement,
                combat,
                interaction,
                packet
        );

        plugin.getServer().getPluginManager()
                .registerEvents(listener, plugin);

        decayTask = plugin.getServer().getScheduler().runTaskTimer(
                plugin,
                analyzer::decay,
                20L,
                20L
        );

        plugin.getLogger().info("Player Behaviour initialized.");
    }

    public void reload() {
        stop();
        start();
    }

    public void stop() {
        if (!running) return;

        running = false;

        if (decayTask != null) {
            decayTask.cancel();
            decayTask = null;
        }

        if (listener != null) {
            HandlerList.unregisterAll(listener);
            listener = null;
        }

        if (movement != null) {
            movement.clear();
            movement = null;
        }

        if (combat != null) {
            combat.clear();
            combat = null;
        }

        if (interaction != null) {
            interaction.clear();
            interaction = null;
        }

        if (packet != null) {
            packet.clear();
            packet = null;
        }

        if (analyzer != null) {
            analyzer.clearAll();
            analyzer = null;
        }

        plugin.getLogger().info("Player Behaviour stopped.");
    }

    public boolean isRunning() {
        return running;
    }

    public boolean isEnabled() {
        return running && config != null && config.isEnabled();
    }

    public BehaviourAnalyzer getAnalyzer() {
        return analyzer;
    }

    public BehaviourConfig getConfig() {
        return config;
    }
}
