
package org.siddharth.ssp.mechanics.logging;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.siddharth.ssp.logging.LogType;
import org.siddharth.ssp.logging.repository.LogRepository;

public final class InventoryLoggingListener implements Listener {

    private final JavaPlugin plugin;
    private final LogRepository repository;
    private final LoggingSettings settings;

    public InventoryLoggingListener(
            JavaPlugin plugin,
            LogRepository repository,
            LoggingSettings settings
    ) {
        this.plugin = plugin;
        this.repository = repository;
        this.settings = settings;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!settings.isEnabled("containers")) return;
        if (event.getClickedInventory() == null) return;

        ItemStack item = event.getCurrentItem();

        if (item == null || item.getType().isAir()) {
            item = event.getCursor();
        }

        if (item == null || item.getType().isAir()) return;

        String details = "Inventory: " + event.getView().getType()
                + ", Action: " + event.getAction()
                + ", Item: " + item.getType()
                + ", Amount: " + item.getAmount()
                + ", Slot: " + event.getSlot();

        save(LogEventFactory.player(
                player,
                LogType.CONTAINER,
                "INVENTORY_CLICK",
                details
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (!settings.isEnabled("containers")) return;

        ItemStack item = event.getOldCursor();

        if (item == null || item.getType().isAir()) return;

        save(LogEventFactory.player(
                player,
                LogType.CONTAINER,
                "INVENTORY_DRAG",
                "Item: " + item.getType()
                        + ", Amount: " + item.getAmount()
                        + ", Slots: " + event.getRawSlots()
        ));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryMove(InventoryMoveItemEvent event) {
        if (!settings.isEnabled("items")) return;

        ItemStack item = event.getItem();

        Location location = event.getSource().getLocation();

        if (location == null) {
            location = event.getDestination().getLocation();
        }

        save(LogEventFactory.server(
                LogType.ITEM,
                "AUTOMATED_ITEM_TRANSFER",
                location,
                "Item: " + item.getType()
                        + ", Amount: " + item.getAmount()
                        + ", Source: " + event.getSource().getType()
                        + ", Destination: " + event.getDestination().getType()
        ));
    }

    private void save(org.siddharth.ssp.logging.LogEntry entry) {
        repository.save(entry).whenComplete((id, throwable) -> {
            if (throwable != null) {
                plugin.getLogger().severe(
                        "Failed to save inventory log: " + throwable.getMessage()
                );
            }
        });
    }
}
