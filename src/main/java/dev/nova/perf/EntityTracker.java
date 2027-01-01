package dev.nova.perf;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Live index of projectiles and dropped items, so that no periodic world scan is needed. */
final class EntityTracker implements Listener {
    private final Map<UUID, Projectile> projectiles = new LinkedHashMap<>();
    private final Map<UUID, Item> items = new LinkedHashMap<>();

    /** One-off scan for entities that existed before the listener was registered. */
    void seed() {
        for (World world : Bukkit.getWorlds()) {
            for (Entity e : world.getEntities()) add(e);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAdd(EntityAddToWorldEvent event) { add(event.getEntity()); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onRemove(EntityRemoveFromWorldEvent event) {
        UUID id = event.getEntity().getUniqueId();
        projectiles.remove(id);
        items.remove(id);
    }

    private void add(Entity e) {
        if (e instanceof Projectile p) projectiles.put(e.getUniqueId(), p);
        else if (e instanceof Item i) items.put(e.getUniqueId(), i);
    }

    int projectileCount() { return projectiles.size(); }
    int itemCount() { return items.size(); }

    /** Copies, because removing an entity modifies the maps. */
    List<Projectile> projectiles() { return new ArrayList<>(projectiles.values()); }
    List<Item> items() { return new ArrayList<>(items.values()); }

    void clear() {
        projectiles.clear();
        items.clear();
    }
}
