package org.siddharth.ssp.mechanics.landclaims;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import com.mojang.brigadier.arguments.LongArgumentType;
import java.util.Locale;
import java.util.function.Supplier;


/** Adds the /ssp claim branch to the existing SSP Brigadier root. */
public final class LandClaimCommands {
    private static final String USE_PERMISSION = "ssp.landclaims.use";
    private static final String ADMIN_PERMISSION = "ssp.landclaims.admin";

    private LandClaimCommands() { }

    private static LiteralArgumentBuilder<CommandSourceStack> literal(String name) {
        return LiteralArgumentBuilder.<CommandSourceStack>literal(name);
    }

    private static RequiredArgumentBuilder<CommandSourceStack, String> word(String name) {
        return RequiredArgumentBuilder.<CommandSourceStack, String>argument(name, StringArgumentType.word());
    }

    private static RequiredArgumentBuilder<CommandSourceStack, Integer> integer(String name, int minimum) {
        return RequiredArgumentBuilder.<CommandSourceStack, Integer>argument(name, IntegerArgumentType.integer(minimum));
    }

    /**
     * Attach this branch to the existing /ssp root in SSPCommands.register(...).
     * Example: LandClaimCommands.register(root, () -> plugin.getLandClaims());
     */
    public static void register(LiteralArgumentBuilder<CommandSourceStack> root,
                                Supplier<LandClaimSystem> systemSupplier) {
        root.then(literal("claim")
                .requires(source -> source.getSender().hasPermission(USE_PERMISSION)
                        || source.getSender().hasPermission(ADMIN_PERMISSION))
                .then(literal("create")
                        .then(word("name")
                                .executes(context -> create(context.getSource(), systemSupplier,
                                        StringArgumentType.getString(context, "name"), null))
                                .then(integer("radius", 1)
                                        .executes(context -> create(context.getSource(), systemSupplier,
                                                StringArgumentType.getString(context, "name"),
                                                IntegerArgumentType.getInteger(context, "radius"))))))
                .then(literal("delete")
                        .then(word("name")
                                .suggests((context, builder) -> {
                                    LandClaimSystem system = systemSupplier.get();
                                    if (system != null) {
                                        String remaining = builder.getRemainingLowerCase();
                                        system.getClaims().stream().map(LandClaim::getId)
                                                .filter(id -> id.startsWith(remaining)).sorted()
                                                .forEach(builder::suggest);
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(context -> delete(context.getSource(), systemSupplier,
                                        StringArgumentType.getString(context, "name")))))
                .then(literal("info")
                        .executes(context -> info(context.getSource(), systemSupplier, null))
                        .then(word("name")
                                .suggests((context, builder) -> {
                                    LandClaimSystem system = systemSupplier.get();
                                    if (system != null) {
                                        String remaining = builder.getRemainingLowerCase();
                                        system.getClaims().stream().map(LandClaim::getId)
                                                .filter(id -> id.startsWith(remaining)).sorted()
                                                .forEach(builder::suggest);
                                    }
                                    return builder.buildFuture();
                                })
                                .executes(context -> info(context.getSource(), systemSupplier,
                                        StringArgumentType.getString(context, "name")))))
                .then(literal("trust")
                        .then(word("name")
                                .suggests((context, builder) -> {
                                    LandClaimSystem system = systemSupplier.get();
                                    if (system != null) {
                                        String remaining = builder.getRemainingLowerCase();
                                        system.getClaims().stream().map(LandClaim::getId)
                                                .filter(id -> id.startsWith(remaining)).sorted()
                                                .forEach(builder::suggest);
                                    }
                                    return builder.buildFuture();
                                })
                                .then(word("player")
                                        .suggests((context, builder) -> {
                                            String remaining = builder.getRemainingLowerCase();
                                            Bukkit.getOnlinePlayers().stream()
                                                    .map(Player::getName)
                                                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(remaining))
                                                    .forEach(builder::suggest);
                                            return builder.buildFuture();
                                        })
                                        .executes(context -> trust(context.getSource(), systemSupplier,
                                                StringArgumentType.getString(context, "name"),
                                                StringArgumentType.getString(context, "player"), true)))))
                .then(literal("untrust")
                        .then(word("name")
                                .suggests((context, builder) -> {
                                    LandClaimSystem system = systemSupplier.get();
                                    if (system != null) {
                                        String remaining = builder.getRemainingLowerCase();
                                        system.getClaims().stream().map(LandClaim::getId)
                                                .filter(id -> id.startsWith(remaining)).sorted()
                                                .forEach(builder::suggest);
                                    }
                                    return builder.buildFuture();
                                })
                                .then(word("player")
                                        .suggests((context, builder) -> {
                                            String remaining = builder.getRemainingLowerCase();
                                            Bukkit.getOnlinePlayers().stream()
                                                    .map(Player::getName)
                                                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(remaining))
                                                    .forEach(builder::suggest);
                                            return builder.buildFuture();
                                        })
                                        .executes(context -> trust(context.getSource(), systemSupplier,
                                                StringArgumentType.getString(context, "name"),
                                                StringArgumentType.getString(context, "player"), false)))))
                .then(literal("list").executes(context -> list(context.getSource(), systemSupplier))));

        root.then(literal("claimblocks")
                .requires(source -> source.getSender().hasPermission(USE_PERMISSION)
                        || source.getSender().hasPermission(ADMIN_PERMISSION))
                .executes(context -> showClaimBlocks(context.getSource(), systemSupplier, null))
                .then(word("player")
                        .suggests((context, builder) -> {
                            String remaining = builder.getRemainingLowerCase();
                            Bukkit.getOnlinePlayers().stream()
                                    .map(Player::getName)
                                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(remaining))
                                    .forEach(builder::suggest);
                            return builder.buildFuture();
                        })
                        .executes(context -> showClaimBlocks(context.getSource(), systemSupplier,
                                StringArgumentType.getString(context, "player"))))
                .then(literal("grant")
                        .then(word("player")
                                .then(RequiredArgumentBuilder.<CommandSourceStack, Long>argument(
                                                "amount", LongArgumentType.longArg(1))
                                        .executes(context -> changeClaimBlocks(
                                                context.getSource(), systemSupplier,
                                                StringArgumentType.getString(context, "player"),
                                                LongArgumentType.getLong(context, "amount"), "grant")))))
                .then(literal("remove")
                        .then(word("player")
                                .then(RequiredArgumentBuilder.<CommandSourceStack, Long>argument(
                                                "amount", LongArgumentType.longArg(1))
                                        .executes(context -> changeClaimBlocks(
                                                context.getSource(), systemSupplier,
                                                StringArgumentType.getString(context, "player"),
                                                LongArgumentType.getLong(context, "amount"), "remove")))))
                .then(literal("set")
                        .then(word("player")
                                .then(RequiredArgumentBuilder.<CommandSourceStack, Long>argument(
                                                "amount", LongArgumentType.longArg(0))
                                        .executes(context -> changeClaimBlocks(
                                                context.getSource(), systemSupplier,
                                                StringArgumentType.getString(context, "player"),
                                                LongArgumentType.getLong(context, "amount"), "set"))))));

    }

    private static int create(CommandSourceStack source, Supplier<LandClaimSystem> supplier,
                              String name, Integer radius) {
        Player player = requirePlayer(source.getSender());
        LandClaimSystem system = getSystem(supplier);
        if (player == null || system == null) return 0;
        boolean created = radius == null
                ? system.createClaim(player, name)
                : system.createClaim(player, name, radius);
        if (created) {
            LandClaim claim = system.getClaim(name);
            player.sendMessage(ChatColor.GREEN + "Claim '" + name + "' created. "
                    + ChatColor.GRAY + "X: " + claim.getMinX() + " to " + claim.getMaxX()
                    + ", Z: " + claim.getMinZ() + " to " + claim.getMaxZ());
            return 1;
        }
        player.sendMessage(ChatColor.RED + "Could not create that claim. Check its name, radius, claim limit and overlapping claims.");
        return 0;
    }

    private static int delete(CommandSourceStack source, Supplier<LandClaimSystem> supplier, String name) {
        CommandSender sender = source.getSender();
        LandClaimSystem system = getSystem(supplier);
        if (system == null) return 0;
        Player player = sender instanceof Player p ? p : null;
        boolean admin = sender.hasPermission(ADMIN_PERMISSION);
        if (system.deleteClaim(name, player == null ? null : player.getUniqueId(), admin)) {
            sender.sendMessage(ChatColor.GREEN + "Claim '" + name + "' deleted.");
            return 1;
        }
        sender.sendMessage(ChatColor.RED + "Claim not found, or you do not own it.");
        return 0;
    }

    private static int info(CommandSourceStack source, Supplier<LandClaimSystem> supplier, String name) {
        CommandSender sender = source.getSender();
        LandClaimSystem system = getSystem(supplier);
        if (system == null) return 0;
        LandClaim claim;
        if (name != null) claim = system.getClaim(name);
        else if (sender instanceof Player player) claim = system.getClaim(player.getLocation());
        else claim = null;
        if (claim == null) {
            sender.sendMessage(ChatColor.RED + (name == null ? "You are not standing inside a claim." : "Claim not found."));
            return 0;
        }
        sender.sendMessage(ChatColor.GOLD + "Claim: " + ChatColor.YELLOW + claim.getId());
        sender.sendMessage(ChatColor.GRAY + "Owner: " + ChatColor.WHITE + claim.getOwnerName());
        sender.sendMessage(ChatColor.GRAY + "World: " + ChatColor.WHITE + claim.getWorldName());
        sender.sendMessage(ChatColor.GRAY + "Bounds: X " + claim.getMinX() + ".." + claim.getMaxX()
                + ", Z " + claim.getMinZ() + ".." + claim.getMaxZ());
        sender.sendMessage(ChatColor.GRAY + "Trusted players: " + ChatColor.WHITE + claim.getTrustedPlayers().size());
        return 1;
    }

    private static int trust(CommandSourceStack source, Supplier<LandClaimSystem> supplier,
                             String claimName, String playerName, boolean add) {
        CommandSender sender = source.getSender();
        if (!(sender instanceof Player owner)) {
            sender.sendMessage(ChatColor.RED + "Only players can manage trusted players.");
            return 0;
        }
        LandClaimSystem system = getSystem(supplier);
        Player target = Bukkit.getPlayerExact(playerName);
        if (system == null) return 0;
        if (target == null) {
            owner.sendMessage(ChatColor.RED + "That player must be online.");
            return 0;
        }
        boolean changed = add
                ? system.trust(claimName, owner.getUniqueId(), target.getUniqueId())
                : system.untrust(claimName, owner.getUniqueId(), target.getUniqueId());
        if (changed) {
            owner.sendMessage(ChatColor.GREEN + (add ? "Trusted " : "Removed ") + target.getName()
                    + (add ? " in " : " from ") + "claim '" + claimName + "'.");
            return 1;
        }
        owner.sendMessage(ChatColor.RED + "Could not update trust. Check that you own the claim and the player is eligible.");
        return 0;
    }

    private static int list(CommandSourceStack source, Supplier<LandClaimSystem> supplier) {
        CommandSender sender = source.getSender();
        LandClaimSystem system = getSystem(supplier);
        if (system == null) return 0;
        Player player = sender instanceof Player p ? p : null;
        boolean admin = sender.hasPermission(ADMIN_PERMISSION);
        var claims = system.getClaims().stream()
                .filter(claim -> admin || (player != null && claim.isOwner(player.getUniqueId())))
                .toList();
        if (claims.isEmpty()) {
            sender.sendMessage(ChatColor.YELLOW + "No claims to display.");
            return 1;
        }
        sender.sendMessage(ChatColor.GOLD + "Land claims (" + claims.size() + "):");
        claims.forEach(claim -> sender.sendMessage(ChatColor.GRAY + "- " + ChatColor.YELLOW + claim.getId()
                + ChatColor.GRAY + " by " + claim.getOwnerName() + " in " + claim.getWorldName()));
        return 1;
    }

    private static Player requirePlayer(CommandSender sender) {
        if (sender instanceof Player player) return player;
        sender.sendMessage(ChatColor.RED + "This command can only be used by a player.");
        return null;
    }

    private static LandClaimSystem getSystem(Supplier<LandClaimSystem> supplier) {
        return supplier == null ? null : supplier.get();
    }


    private static int showClaimBlocks(CommandSourceStack source,
                                       Supplier<LandClaimSystem> supplier,
                                       String targetName) {
        CommandSender sender = source.getSender();
        LandClaimSystem system = getSystem(supplier);

        if (system == null) return 0;

        Player target;

        if (targetName == null) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(ChatColor.RED + "Specify an online player.");
                return 0;
            }
            target = player;
        } else {
            if (!sender.hasPermission(ADMIN_PERMISSION)) {
                sender.sendMessage(ChatColor.RED + "You need permission to view another player's balance.");
                return 0;
            }

            target = Bukkit.getPlayerExact(targetName);
            if (target == null) {
                sender.sendMessage(ChatColor.RED + "That player must be online.");
                return 0;
            }
        }

        long balance = system.getClaimBlocks(target.getUniqueId());
        sender.sendMessage(ChatColor.GOLD + target.getName() + "'s claim blocks: "
                + ChatColor.YELLOW + balance);
        return 1;
    }

    private static int changeClaimBlocks(CommandSourceStack source,
                                         Supplier<LandClaimSystem> supplier,
                                         String targetName,
                                         long amount,
                                         String operation) {
        CommandSender sender = source.getSender();

        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            sender.sendMessage(ChatColor.RED + "You do not have permission to manage claim blocks.");
            return 0;
        }

        LandClaimSystem system = getSystem(supplier);
        if (system == null) return 0;

        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            sender.sendMessage(ChatColor.RED + "That player must be online.");
            return 0;
        }

        boolean changed = switch (operation) {
            case "grant" -> system.grantClaimBlocks(target.getUniqueId(), amount);
            case "remove" -> system.removeClaimBlocks(target.getUniqueId(), amount);
            case "set" -> system.setClaimBlocks(target.getUniqueId(), amount);
            default -> false;
        };

        if (!changed) {
            sender.sendMessage(ChatColor.RED + "Could not update that player's claim blocks.");
            return 0;
        }

        sender.sendMessage(ChatColor.GREEN + "Updated " + target.getName()
                + "'s claim blocks. New balance: " + ChatColor.YELLOW
                + system.getClaimBlocks(target.getUniqueId()));
        return 1;
    }

}
