package dev.nova.perf;

import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Item;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.inventory.ItemStack;

/**
 * The only class that removes entities.
 * Arrows: stuck in a block, not pickable by survival players, never tridents.
 * Items: only listed materials without custom metadata, only above the limit.
 */
final class Cleanup {
    private final EntityTracker tracker;
    private long arrowsRemoved;
    private long itemsRemoved;

    Cleanup(EntityTracker tracker) { this.tracker = tracker; }

    void run(Settings s, boolean underLoad) {
        if (s.arrowCleanup()) {
            int age = underLoad ? Math.min(s.arrowAgeSeconds(), s.arrowAgeUnderLoadSeconds()) : s.arrowAgeSeconds();
            arrows(age * 20, s.maxRemovalsPerPass());
        }
        if (s.itemCleanup() && !s.removableItems().isEmpty()) items(s);
    }

    private void arrows(int minTicks, int budget) {
        for (Projectile p : tracker.projectiles()) {
            if (budget <= 0) return;
            if (!(p instanceof AbstractArrow arrow) || p instanceof Trident) continue;
            if (!arrow.isValid() || !arrow.isInBlock() || arrow.getTicksLived() < minTicks) continue;
            if (arrow.getPickupStatus() == AbstractArrow.PickupStatus.ALLOWED) continue;
            arrow.remove();
            arrowsRemoved++;
            budget--;
        }
    }

    private void items(Settings s) {
        int excess = Math.min(tracker.itemCount() - s.itemLimit(), s.maxRemovalsPerPass());
        if (excess <= 0) return;
        for (Item item : tracker.items()) { // insertion order: longest tracked first
            if (excess <= 0) return;
            if (!item.isValid() || item.getTicksLived() < s.itemAgeSeconds() * 20) continue;
            ItemStack stack = item.getItemStack();
            if (stack.hasItemMeta() || !s.removableItems().contains(stack.getType())) continue;
            item.remove();
            itemsRemoved++;
            excess--;
        }
    }

    long arrowsRemoved() { return arrowsRemoved; }
    long itemsRemoved() { return itemsRemoved; }
}
