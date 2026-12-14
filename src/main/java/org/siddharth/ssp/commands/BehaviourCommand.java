
package org.siddharth.ssp.commands;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.siddharth.ssp.mechanics.behaviour.BehaviourAnalyzer;
import org.siddharth.ssp.mechanics.behaviour.BehaviourViolation;
import org.siddharth.ssp.mechanics.behaviour.PlayerBehaviourSystem;

import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

public final class BehaviourCommand implements BasicCommand {

    private final Supplier<PlayerBehaviourSystem> systemSupplier;

    public BehaviourCommand(Supplier<PlayerBehaviourSystem> systemSupplier) {
        this.systemSupplier = systemSupplier;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();

        PlayerBehaviourSystem system = systemSupplier.get();

        if (system == null || !system.isRunning()) {
            sender.sendMessage("[SSP] Behaviour is unavailable.");
            return;
        }

        if (args.length == 0) {
            sender.sendMessage("§6SSP Behaviour commands:");
            sender.sendMessage("§e/sspbehaviour inspect <player>");
            sender.sendMessage("§e/sspbehaviour clear <player>");
            sender.sendMessage("§e/sspbehaviour reload");
            return;
        }

        switch (args[0].toLowerCase()) {
            case "reload" -> {
                system.reload();
                sender.sendMessage("§a[SSP] Behaviour configuration reloaded.");
            }

            case "inspect" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUsage: /sspbehaviour inspect <player>");
                    return;
                }

                Player target = Bukkit.getPlayerExact(args[1]);

                if (target == null) {
                    sender.sendMessage("§cThat player is not online.");
                    return;
                }

                BehaviourAnalyzer analyzer = system.getAnalyzer();

                if (analyzer == null) {
                    sender.sendMessage("§cBehaviour is disabled.");
                    return;
                }

                sender.sendMessage("§6Behaviour report: §e" + target.getName());
                sender.sendMessage("§7Accumulated score: §f"
                        + String.format("%.2f", analyzer.getScore(target.getUniqueId())));

                List<BehaviourViolation> history =
                        analyzer.getHistory(target.getUniqueId());

                if (history.isEmpty()) {
                    sender.sendMessage("§aNo recorded violations.");
                    return;
                }

                for (BehaviourViolation violation : history) {
                    sender.sendMessage("§c[" + violation.check() + "] §7"
                            + violation.detail()
                            + " §8(Confidence: "
                            + String.format("%.0f%%", violation.confidence())
                            + ")");
                }
            }

            case "clear" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUsage: /sspbehaviour clear <player>");
                    return;
                }

                Player target = Bukkit.getPlayerExact(args[1]);

                if (target == null) {
                    sender.sendMessage("§cThat player is not online.");
                    return;
                }

                BehaviourAnalyzer analyzer = system.getAnalyzer();

                if (analyzer == null) {
                    sender.sendMessage("§cBehaviour is disabled.");
                    return;
                }

                analyzer.clear(target.getUniqueId());
                sender.sendMessage("§a[SSP] Cleared behaviour evidence for "
                        + target.getName() + ".");
            }

            default -> sender.sendMessage(
                    "§cUnknown subcommand. Use /sspbehaviour."
            );
        }
    }

    @Override
    public String permission() {
        return "ssp.behaviour";
    }

    @Override
    public Collection<String> suggest(
            CommandSourceStack source,
            String[] args
    ) {
        if (args.length == 1) {
            return List.of("inspect", "clear", "reload");
        }

        if (args.length == 2
                && (args[0].equalsIgnoreCase("inspect")
                || args[0].equalsIgnoreCase("clear"))) {
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .toList();
        }

        return List.of();
    }
}
