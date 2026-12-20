
package org.siddharth.ssp.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.siddharth.ssp.mechanics.landclaims.LandClaimCommands;
import org.siddharth.ssp.mechanics.landclaims.LandClaimSystem;
import org.siddharth.ssp.mechanics.logging.RollbackSystem;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import org.siddharth.ssp.mechanics.worldprotect.WorldProtect;
import org.siddharth.ssp.mechanics.worldprotect.WorldProtectCommands;

public final class SSPCommands {

    private static final String PERMISSION = "ssp.rollback";
    private static final int DEFAULT_LIMIT = 500;
    private static final int MAX_LIMIT = 5000;

    private SSPCommands() {}

    public static void register(
            Commands commands,
            JavaPlugin plugin,
            Supplier<RollbackSystem> rollbackSupplier,
            Supplier<LandClaimSystem> landClaimSupplier,
            Supplier<WorldProtect> worldProtectSupplier
    ) {
        var root = Commands.literal("ssp")
                .executes(context -> {
                    context.getSource().getSender().sendMessage(
                            "§8§m--------§r §bSSP §8§m--------"
                    );
                    context.getSource().getSender().sendMessage(
                            "§b/ssp rollback <player> <duration> [limit]"
                    );
                    context.getSource().getSender().sendMessage(
                            "§b/ssp rollback preview <player> <duration> [limit]"
                    );
                    context.getSource().getSender().sendMessage(
                            "§b/ssp claim <create|delete|info|trust|untrust|list>"
                    );
                    return Command.SINGLE_SUCCESS;
                })
                .then(rollbackCommand(plugin, rollbackSupplier));

        LandClaimCommands.register(root, landClaimSupplier);
        LandClaimCommands.register(root, landClaimSupplier);
        WorldProtectCommands.register(root, worldProtectSupplier);

        commands.register(
                root.build(),
                "Siddy's Server Protect commands",
                List.of("ssprotect")
        );
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack>
    rollbackCommand(
            JavaPlugin plugin,
            Supplier<RollbackSystem> rollbackSupplier
    ) {
        return Commands.literal("rollback")
                .requires(source ->
                        source.getSender().hasPermission(PERMISSION)
                )

                // Actual rollback
                .then(Commands.argument(
                                        "player",
                                        StringArgumentType.word()
                                )
                                .then(Commands.argument(
                                                        "duration",
                                                        StringArgumentType.word()
                                                )
                                                .executes(context -> executeRollback(
                                                        context, plugin, rollbackSupplier,
                                                        DEFAULT_LIMIT
                                                ))
                                                .then(Commands.argument(
                                                                        "limit",
                                                                        IntegerArgumentType.integer(1, MAX_LIMIT)
                                                                )
                                                                .executes(context -> executeRollback(
                                                                        context, plugin, rollbackSupplier,
                                                                        IntegerArgumentType.getInteger(context, "limit")
                                                                ))
                                                )
                                )
                )

                // Preview
                .then(Commands.literal("preview")
                        .then(Commands.argument(
                                                "player",
                                                StringArgumentType.word()
                                        )
                                        .then(Commands.argument(
                                                                "duration",
                                                                StringArgumentType.word()
                                                        )
                                                        .executes(context -> executePreview(
                                                                context, plugin, rollbackSupplier,
                                                                DEFAULT_LIMIT
                                                        ))
                                                        .then(Commands.argument(
                                                                                "limit",
                                                                                IntegerArgumentType.integer(1, MAX_LIMIT)
                                                                        )
                                                                        .executes(context -> executePreview(
                                                                                context, plugin, rollbackSupplier,
                                                                                IntegerArgumentType.getInteger(context, "limit")
                                                                        ))
                                                        )
                                        )
                        )
                );
    }

    private static int executeRollback(
            CommandContext<CommandSourceStack> context,
            JavaPlugin plugin,
            Supplier<RollbackSystem> rollbackSupplier,
            int limit
    ) {
        CommandSender sender = context.getSource().getSender();

        RollbackSystem rollback = rollbackSupplier.get();
        if (rollback == null) {
            sender.sendMessage("§cRollback system is not ready.");
            return 0;
        }

        Player target = Bukkit.getPlayerExact(
                StringArgumentType.getString(context, "player")
        );

        if (target == null) {
            sender.sendMessage("§cThat player must be online.");
            return 0;
        }

        long duration;
        try {
            duration = parseDuration(
                    StringArgumentType.getString(context, "duration")
            );
        } catch (IllegalArgumentException exception) {
            sender.sendMessage("§cInvalid duration. Use 30s, 10m, 2h or 1d.");
            return 0;
        }

        long since = System.currentTimeMillis() - duration;

        sender.sendMessage("§eStarting rollback for §f"
                + target.getName() + "§e...");

        rollback.rollback(target.getUniqueId(), since, limit)
                .whenComplete((result, error) -> runOnMain(plugin, () -> {
                    if (error != null) {
                        sender.sendMessage("§cRollback failed: "
                                + error.getMessage());
                        return;
                    }

                    sender.sendMessage("§aRollback completed!");
                    sender.sendMessage("§7Restored: §a" + result.restored());
                    sender.sendMessage("§7Skipped: §c" + result.skipped());
                }));

        return Command.SINGLE_SUCCESS;
    }

    private static int executePreview(
            CommandContext<CommandSourceStack> context,
            JavaPlugin plugin,
            Supplier<RollbackSystem> rollbackSupplier,
            int limit
    ) {
        CommandSender sender = context.getSource().getSender();

        RollbackSystem rollback = rollbackSupplier.get();
        if (rollback == null) {
            sender.sendMessage("§cRollback system is not ready.");
            return 0;
        }

        Player target = Bukkit.getPlayerExact(
                StringArgumentType.getString(context, "player")
        );

        if (target == null) {
            sender.sendMessage("§cThat player must be online.");
            return 0;
        }

        long duration;
        try {
            duration = parseDuration(
                    StringArgumentType.getString(context, "duration")
            );
        } catch (IllegalArgumentException exception) {
            sender.sendMessage("§cInvalid duration. Use 30s, 10m, 2h or 1d.");
            return 0;
        }

        long since = System.currentTimeMillis() - duration;

        rollback.preview(target.getUniqueId(), since, limit)
                .whenComplete((changes, error) -> runOnMain(plugin, () -> {
                    if (error != null) {
                        sender.sendMessage("§cPreview failed: "
                                + error.getMessage());
                        return;
                    }

                    sender.sendMessage("§bRollback preview for §f"
                            + target.getName());
                    sender.sendMessage("§7Recorded changes: §e"
                            + changes.size());
                    sender.sendMessage("§7Maximum requested: §e" + limit);
                    sender.sendMessage("§7Use §f/ssp rollback "
                            + target.getName() + " "
                            + StringArgumentType.getString(context, "duration")
                            + " " + limit + " §7to execute.");
                }));

        return Command.SINGLE_SUCCESS;
    }

    private static long parseDuration(String input) {
        String value = input.toLowerCase(Locale.ROOT);

        if (value.length() < 2) {
            throw new IllegalArgumentException("Invalid duration.");
        }

        String number = value.substring(0, value.length() - 1);
        char unit = value.charAt(value.length() - 1);

        long amount;
        try {
            amount = Long.parseLong(number);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid duration.");
        }

        if (amount < 1) {
            throw new IllegalArgumentException("Duration must be positive.");
        }

        long multiplier = switch (unit) {
            case 's' -> 1_000L;
            case 'm' -> 60_000L;
            case 'h' -> 3_600_000L;
            case 'd' -> 86_400_000L;
            default -> throw new IllegalArgumentException("Unknown time unit.");
        };

        try {
            return Math.multiplyExact(amount, multiplier);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("Duration is too large.");
        }
    }

    private static void runOnMain(JavaPlugin plugin, Runnable task) {
        if (!plugin.isEnabled()) return;

        try {
            Bukkit.getScheduler().runTask(plugin, task);
        } catch (IllegalStateException ignored) {
            // Plugin is shutting down.
        }
    }
}
