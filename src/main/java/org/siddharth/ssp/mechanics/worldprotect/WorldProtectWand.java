
package org.siddharth.ssp.mechanics.worldprotect;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class WorldProtectWand implements Listener {

    private final NamespacedKey wandKey;
    private final Map<UUID, Selection> selections = new ConcurrentHashMap<>();

    public WorldProtectWand(JavaPlugin plugin) {
        this.wandKey = new NamespacedKey(plugin, "worldprotect_wand");
    }

    public void giveWand(Player player) {
        ItemStack wand = new ItemStack(Material.WOODEN_AXE);
        ItemMeta meta = wand.getItemMeta();

        if (meta == null) return;

        meta.setDisplayName("§bWorldProtect Selection Wand");
        meta.setLore(java.util.List.of(
                "§7Left-click a block: §fPosition 1",
                "§7Right-click a block: §fPosition 2",
                "§8Used to define protection sectors."
        ));

        meta.getPersistentDataContainer().set(
                wandKey,
                PersistentDataType.BYTE,
                (byte) 1
        );

        wand.setItemMeta(meta);

        PlayerInventory inventory = player.getInventory();

        Map<Integer, ItemStack> overflow = inventory.addItem(wand);
        overflow.values().forEach(item ->
                player.getWorld().dropItemNaturally(player.getLocation(), item)
        );

        player.sendMessage("§aYou received the WorldProtect selection wand.");
    }

    public boolean isWand(ItemStack item) {
        if (item == null || item.getType() != Material.WOODEN_AXE) {
            return false;
        }

        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;

        Byte value = meta.getPersistentDataContainer().get(
                wandKey,
                PersistentDataType.BYTE
        );

        return value != null && value == (byte) 1;
    }

    @EventHandler
    public void onWandUse(PlayerInteractEvent event) {
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        if (!isWand(event.getItem())) return;

        Action action = event.getAction();

        if (action != Action.LEFT_CLICK_BLOCK
                && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        Location clicked = event.getClickedBlock() == null
                ? null
                : event.getClickedBlock().getLocation();

        if (clicked == null) return;

        event.setCancelled(true);

        Player player = event.getPlayer();
        Selection selection = selections.computeIfAbsent(
                player.getUniqueId(),
                ignored -> new Selection()
        );

        if (action == Action.LEFT_CLICK_BLOCK) {
            selection.setPos1(clicked);
            player.sendMessage("§aPosition 1 set: §f"
                    + format(clicked));
        } else {
            selection.setPos2(clicked);
            player.sendMessage("§aPosition 2 set: §f"
                    + format(clicked));
        }
    }

    public Selection getSelection(Player player) {
        return player == null ? null : selections.get(player.getUniqueId());
    }

    public void clearSelection(Player player) {
        if (player != null) {
            selections.remove(player.getUniqueId());
        }
    }

    private String format(Location location) {
        return location.getBlockX() + ", "
                + location.getBlockY() + ", "
                + location.getBlockZ();
    }

    public static final class Selection {

        private Location pos1;
        private Location pos2;

        public Location getPos1() {
            return pos1 == null ? null : pos1.clone();
        }

        public Location getPos2() {
            return pos2 == null ? null : pos2.clone();
        }

        public boolean isComplete() {
            return pos1 != null && pos2 != null;
        }

        public boolean isSameWorld() {
            return isComplete()
                    && pos1.getWorld() != null
                    && pos2.getWorld() != null
                    && pos1.getWorld().getUID()
                    .equals(pos2.getWorld().getUID());
        }

        private void setPos1(Location location) {
            this.pos1 = location.clone();
        }

        private void setPos2(Location location) {
            this.pos2 = location.clone();
        }
    }
}
