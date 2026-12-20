
package org.siddharth.ssp.mechanics.worldprotect;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

public final class WorldProtectCommands {

    private static final String PERMISSION = "ssp.worldprotect.admin";

    private WorldProtectCommands() {
    }

    public static void register(
            com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> root,
            Supplier<WorldProtect> worldProtectSupplier
    ) {
        root.then(Commands.literal("sector")
                .requires(source ->
                        source.getSender().hasPermission(PERMISSION)
                )
                .executes(context -> {
                    context.getSource().getSender().sendMessage(
                            "§b/ssp sector wand"
                    );
                    context.getSource().getSender().sendMessage(
                            "§b/ssp sector create <id>"
                    );
                    context.getSource().getSender().sendMessage(
                            "§b/ssp sector delete <id>"
                    );
                    context.getSource().getSender().sendMessage(
                            "§b/ssp sector info <id>"
                    );
                    context.getSource().getSender().sendMessage(
                            "§b/ssp sector list"
                    );
                    return Command.SINGLE_SUCCESS;
                })
                .then(Commands.literal("wand")
                        .executes(context ->
                                giveWand(context.getSource().getSender(),
                                        worldProtectSupplier)
                        )
                )
                .then(Commands.literal("create")
                        .then(Commands.argument(
                                                "id",
                                                StringArgumentType.word()
                                        )
                                        .executes(context -> createSector(
                                                context.getSource().getSender(),
                                                StringArgumentType.getString(
                                                        context, "id"
                                                ),
                                                worldProtectSupplier
                                        ))
                        )
                )
                .then(Commands.literal("delete")
                        .then(Commands.argument(
                                                "id",
                                                StringArgumentType.word()
                                        )
                                        .executes(context -> deleteSector(
                                                context.getSource().getSender(),
                                                StringArgumentType.getString(
                                                        context, "id"
                                                ),
                                                worldProtectSupplier
                                        ))
                        )
                )
                .then(Commands.literal("info")
                        .then(Commands.argument(
                                                "id",
                                                StringArgumentType.word()
                                        )
                                        .executes(context -> showInfo(
                                                context.getSource().getSender(),
                                                StringArgumentType.getString(
                                                        context, "id"
                                                ),
                                                worldProtectSupplier
                                        ))
                        )
                )
                .then(Commands.literal("list")
                        .executes(context ->
                                listSectors(
                                        context.getSource().getSender(),
                                        worldProtectSupplier
                                )
                        )
                )
        );
    }

    private static int giveWand(
            CommandSender sender,
            Supplier<WorldProtect> supplier
    ) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cOnly players can use the selection wand.");
            return 0;
        }

        WorldProtect protect = supplier.get();

        if (protect == null || protect.getWand() == null) {
            sender.sendMessage("§cWorldProtect is not ready.");
            return 0;
        }

        protect.getWand().giveWand(player);
        return Command.SINGLE_SUCCESS;
    }

    private static int createSector(
            CommandSender sender,
            String id,
            Supplier<WorldProtect> supplier
    ) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cOnly players can create sectors.");
            return 0;
        }

        if (!id.matches("[a-zA-Z0-9_-]{1,32}")) {
            sender.sendMessage(
                    "§cInvalid sector ID. Use 1-32 letters, numbers, _ or -."
            );
            return 0;
        }

        WorldProtect protect = supplier.get();

        if (protect == null || protect.getWand() == null) {
            sender.sendMessage("§cWorldProtect is not ready.");
            return 0;
        }

        WorldProtectWand.Selection selection =
                protect.getWand().getSelection(player);

        if (selection == null || !selection.isComplete()) {
            sender.sendMessage(
                    "§cSelect both positions using the WorldProtect wand first."
            );
            return 0;
        }

        if (!selection.isSameWorld()) {
            sender.sendMessage(
                    "§cBoth positions must be in the same world."
            );
            return 0;
        }

        Location pos1 = selection.getPos1();
        Location pos2 = selection.getPos2();

        WorldSector sector = new WorldSector(
                id,
                pos1.getWorld(),
                pos1.getBlockX(),
                pos1.getBlockZ(),
                pos2.getBlockX(),
                pos2.getBlockZ(),
                0
        );

        if (!protect.addSector(sector)) {
            sender.sendMessage(
                    "§cA sector with that ID already exists."
            );
            return 0;
        }

        protect.getWand().clearSelection(player);

        sender.sendMessage("§aCreated sector §f" + id + "§a.");
        sender.sendMessage(
                "§7World: §f" + sector.getWorldName()
        );
        sender.sendMessage(
                "§7X: §f" + sector.getMinX() + " §7to §f"
                        + sector.getMaxX()
        );
        sender.sendMessage(
                "§7Z: §f" + sector.getMinZ() + " §7to §f"
                        + sector.getMaxZ()
        );

        return Command.SINGLE_SUCCESS;
    }

    private static int deleteSector(
            CommandSender sender,
            String id,
            Supplier<WorldProtect> supplier
    ) {
        WorldProtect protect = supplier.get();

        if (protect == null) {
            sender.sendMessage("§cWorldProtect is not ready.");
            return 0;
        }

        if (!protect.removeSector(id)) {
            sender.sendMessage("§cThat sector does not exist.");
            return 0;
        }

        sender.sendMessage("§aDeleted sector §f" + id + "§a.");
        return Command.SINGLE_SUCCESS;
    }

    private static int showInfo(
            CommandSender sender,
            String id,
            Supplier<WorldProtect> supplier
    ) {
        WorldProtect protect = supplier.get();

        if (protect == null) {
            sender.sendMessage("§cWorldProtect is not ready.");
            return 0;
        }

        WorldSector sector = protect.getSector(id);

        if (sector == null) {
            sender.sendMessage("§cThat sector does not exist.");
            return 0;
        }

        sender.sendMessage("§8§m--------§r §bSector Info §8§m--------");
        sender.sendMessage("§7ID: §f" + sector.getId());
        sender.sendMessage("§7World: §f" + sector.getWorldName());
        sender.sendMessage("§7World UUID: §f" + sector.getWorldId());
        sender.sendMessage("§7Priority: §f" + sector.getPriority());

        sender.sendMessage(
                "§7X: §f" + sector.getMinX() + " §7to §f"
                        + sector.getMaxX()
        );
        sender.sendMessage(
                "§7Z: §f" + sector.getMinZ() + " §7to §f"
                        + sector.getMaxZ()
        );

        if (sector.getRules().isEmpty()) {
            sender.sendMessage("§7Rule overrides: §fNone");
        } else {
            sender.sendMessage("§7Rule overrides:");

            sector.getRules().forEach((rule, value) ->
                    sender.sendMessage(
                            " §8- §f" + rule.name()
                                    + "§7: " + (value ? "§aALLOW" : "§cDENY")
                    )
            );
        }

        return Command.SINGLE_SUCCESS;
    }

    private static int listSectors(
            CommandSender sender,
            Supplier<WorldProtect> supplier
    ) {
        WorldProtect protect = supplier.get();

        if (protect == null) {
            sender.sendMessage("§cWorldProtect is not ready.");
            return 0;
        }

        List<WorldSector> sectors = protect.getSectors().stream()
                .sorted(Comparator.comparing(
                        WorldSector::getId,
                        String.CASE_INSENSITIVE_ORDER
                ))
                .toList();

        sender.sendMessage("§8§m--------§r §bWorldProtect Sectors §8§m--------");

        if (sectors.isEmpty()) {
            sender.sendMessage("§7No sectors have been created.");
            return Command.SINGLE_SUCCESS;
        }

        for (WorldSector sector : sectors) {
            sender.sendMessage(
                    "§b" + sector.getId()
                            + " §8- §7" + sector.getWorldName()
                            + " §8(X: " + sector.getMinX() + " to "
                            + sector.getMaxX()
                            + ", Z: " + sector.getMinZ() + " to "
                            + sector.getMaxZ() + ")"
            );
        }

        sender.sendMessage("§7Total: §f" + sectors.size());
        return Command.SINGLE_SUCCESS;
    }
}
