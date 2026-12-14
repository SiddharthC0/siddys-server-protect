package org.siddharth.ssp.mechanics.culling;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Hanging;
import org.bukkit.entity.Item;
import org.bukkit.entity.Minecart;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Per-viewer entity culling. Entities are hidden when outside their configured
 * range OR when the viewer has no line of sight to them.
 * All methods must be called on the server thread.
 */
public final class EntityCullingManager {
    private final JavaPlugin plugin;
    private final CullingConfig config;
    private final Map<UUID, Map<UUID, Entity>> hiddenByViewer = new HashMap<>();

    public EntityCullingManager(JavaPlugin plugin, CullingConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    public void update() {
        if (!config.entitiesEnabled()) {
            restoreAll();
            return;
        }
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.isOnline()) updateViewer(viewer);
        }
    }

    private void updateViewer(Player viewer) {
        Location origin = viewer.getLocation();
        double scanHorizontal = config.entityScanHorizontalRange();
        double scanVertical = config.entityScanVerticalRange();
        Map<UUID, Entity> hidden = hiddenByViewer.computeIfAbsent(
                viewer.getUniqueId(), ignored -> new LinkedHashMap<>()
        );

        for (Entity entity : viewer.getWorld().getNearbyEntities(
                origin, scanHorizontal, scanVertical, scanHorizontal)) {
            if (entity.equals(viewer) || !entity.isValid() || entity.isDead()) continue;

            String category = category(entity);
            if (category == null || !config.entityCategoryEnabled(category)) continue;

            boolean shouldHide = outsideRange(
                    origin,
                    entity.getLocation(),
                    config.entityHorizontalRange(category),
                    config.entityVerticalRange(category)
            );
            if (!shouldHide && config.occlusionEnabled()) {
                shouldHide = !viewer.hasLineOfSight(entity);
            }

            if (shouldHide) {
                hide(viewer, entity, hidden);
            } else {
                show(viewer, entity, hidden);
            }
        }

        // Restore stale entries when the target unloads, changes world, or leaves
        // the manager's scan volume. This also prevents UUID-map growth over time.
        Iterator<Map.Entry<UUID, Entity>> iterator = hidden.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Entity> entry = iterator.next();
            Entity entity = entry.getValue();
            if (!entity.isValid() || entity.isDead()) {
                iterator.remove();
                continue;
            }
            if (!entity.getWorld().equals(viewer.getWorld())
                    || outsideRange(origin, entity.getLocation(), scanHorizontal, scanVertical)) {
                restore(viewer, entity);
                iterator.remove();
            }
        }

        if (hidden.isEmpty()) hiddenByViewer.remove(viewer.getUniqueId());
    }

    private void hide(Player viewer, Entity entity, Map<UUID, Entity> hidden) {
        if (hidden.containsKey(entity.getUniqueId())) return;

        // Do not take ownership of visibility hidden by another plugin.
        if (!viewer.canSee(entity)) return;

        if (entity instanceof Player target) {
            viewer.hidePlayer(plugin, target);
        } else {
            viewer.hideEntity(plugin, entity);
        }
        hidden.put(entity.getUniqueId(), entity);
    }

    private void show(Player viewer, Entity entity, Map<UUID, Entity> hidden) {
        if (hidden.remove(entity.getUniqueId()) == null) return;
        restore(viewer, entity);
    }

    private void restore(Player viewer, Entity entity) {
        if (entity instanceof Player target) {
            viewer.showPlayer(plugin, target);
        } else if (entity.isValid()) {
            viewer.showEntity(plugin, entity);
        }
    }

    private String category(Entity entity) {
        if (entity instanceof Player) return "players";
        String type = entity.getType().name();
        if (type.contains("MINECART") && type.contains("CHEST")) return "chests";
        if (entity instanceof Minecart) return "minecarts";
        if (entity instanceof Boat) return "vehicles";
        if (entity instanceof Hanging || entity instanceof ArmorStand) return "decorations";
        if (entity instanceof Mob) return "mobs";
        if (entity instanceof Item || entity instanceof ExperienceOrb) return "misc";
        return null;
    }

    private boolean outsideRange(
            Location viewer,
            Location target,
            double horizontalRange,
            double verticalRange
    ) {
        if (!viewer.getWorld().equals(target.getWorld())) return true;
        double dx = viewer.getX() - target.getX();
        double dz = viewer.getZ() - target.getZ();
        return dx * dx + dz * dz > horizontalRange * horizontalRange
                || Math.abs(viewer.getY() - target.getY()) > verticalRange;
    }

    public void removeViewer(Player viewer) {
        restoreViewer(viewer);
    }

    public void restoreViewer(Player viewer) {
        Map<UUID, Entity> hidden = hiddenByViewer.remove(viewer.getUniqueId());
        if (hidden == null) return;
        for (Entity entity : hidden.values()) restore(viewer, entity);
    }

    public void removeTarget(Player target) {
        for (Map<UUID, Entity> hidden : hiddenByViewer.values()) {
            hidden.remove(target.getUniqueId());
        }
    }

    public void restoreAll() {
        for (Player viewer : Bukkit.getOnlinePlayers()) restoreViewer(viewer);
        hiddenByViewer.clear();
    }
}
