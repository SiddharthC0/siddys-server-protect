package org.siddharth.ssp.commands;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.siddharth.ssp.mechanics.logging.RollbackSystem;

import java.util.List;
import java.util.concurrent.CompletionException;

public final class RollbackCommand implements CommandExecutor, TabCompleter {
    private final JavaPlugin plugin;
    private final RollbackSystem rollback;

    public RollbackCommand(JavaPlugin plugin, RollbackSystem rollback) {
        this.plugin = plugin;
        this.rollback = rollback;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("ssp.rollback")) {
            sender.sendMessage("§cYou do not have permission to use this command.");
            return true;
        }
        if (args.length < 2 || args.length > 3) {
            sender.sendMessage("§eUsage: /" + label + " <player> <minutes> [confirm]");
            return true;
        }

        long minutes;
        try {
            minutes = Long.parseLong(args[1]);
            if (minutes < 1 || minutes > 10080) throw new NumberFormatException();
        } catch (NumberFormatException exception) {
            sender.sendMessage("§cMinutes must be between 1 and 10080 (7 days).");
            return true;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
        long since = System.currentTimeMillis() - minutes * 60_000L;
        boolean confirm = args.length == 3 && args[2].equalsIgnoreCase("confirm");

        if (!confirm) {
            sender.sendMessage("§7Checking block history for §f" + args[0] + "§7...");
            rollback.preview(target.getUniqueId(), since, 10000).whenComplete((changes, error) ->
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        if (error != null) {
                            sender.sendMessage("§cCould not inspect block history: " + rootMessage(error));
                            return;
                        }
                        sender.sendMessage("§eRollback preview for §f" + args[0] + "§e:");
                        sender.sendMessage("§7Recorded block changes: §f" + changes.size());
                        sender.sendMessage("§7Window: §f" + minutes + " minutes");
                        sender.sendMessage("§eRun the same command with §fconfirm §eto apply it.");
                    }));
            return true;
        }

        sender.sendMessage("§7Rolling back recorded block changes for §f" + args[0] + "§7...");
        rollback.rollback(target.getUniqueId(), since, 10000).whenComplete((result, error) ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (error != null) {
                        sender.sendMessage("§cRollback failed: " + rootMessage(error));
                        return;
                    }
                    sender.sendMessage("§aRollback complete. Restored: §f" + result.restored()
                            + " §7| Skipped: §f" + result.skipped());
                }));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase();
            return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                    .filter(name -> name.toLowerCase().startsWith(prefix)).toList();
        }
        if (args.length == 2) return List.of("5", "15", "30", "60", "120");
        if (args.length == 3) return List.of("confirm");
        return List.of();
    }

    private static String rootMessage(Throwable throwable) {
        Throwable cause = throwable;
        while (cause instanceof CompletionException && cause.getCause() != null) cause = cause.getCause();
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }
}
