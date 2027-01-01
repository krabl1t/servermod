package dev.nova.perf;

import dev.nova.perf.core.LoadController;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.EnumSet;
import java.util.Set;
import java.util.logging.Logger;

/** Immutable snapshot of config.yml. Bad values are replaced with safe ones and logged. */
record Settings(
        boolean debug, int sampleSeconds,
        int warnEntities, int warnItems, int warnProjectiles, double warnHeapPercent,
        boolean arrowCleanup, int arrowAgeSeconds, int arrowAgeUnderLoadSeconds, int maxRemovalsPerPass,
        boolean itemCleanup, int itemLimit, int itemAgeSeconds, Set<Material> removableItems,
        boolean arenaTickets, String arenaWorld, int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ,
        boolean generateMissing,
        boolean adaptive, boolean adjustDistances, int elevatedView, int elevatedSim,
        int criticalView, int criticalSim, LoadController.Thresholds thresholds) {

    static final int MAX_ARENA_CHUNKS = 625;

    static Settings load(FileConfiguration c, Logger log) {
        Set<Material> removable = EnumSet.noneOf(Material.class);
        for (String name : c.getStringList("items.removable-materials")) {
            Material m = Material.matchMaterial(name);
            if (m == null) log.warning("Unknown material in items.removable-materials: " + name);
            else removable.add(m);
        }

        int x1 = c.getInt("arena.min-x") >> 4, x2 = c.getInt("arena.max-x") >> 4;
        int z1 = c.getInt("arena.min-z") >> 4, z2 = c.getInt("arena.max-z") >> 4;
        int minX = Math.min(x1, x2), maxX = Math.max(x1, x2);
        int minZ = Math.min(z1, z2), maxZ = Math.max(z1, z2);
        boolean tickets = c.getBoolean("arena.keep-loaded", false);
        long area = (long) (maxX - minX + 1) * (maxZ - minZ + 1);
        if (tickets && area > MAX_ARENA_CHUNKS) {
            log.warning("Arena covers " + area + " chunks (limit " + MAX_ARENA_CHUNKS + "); keep-loaded disabled.");
            tickets = false;
        }

        LoadController.Thresholds t = new LoadController.Thresholds(
                c.getDouble("adaptive.elevated-enter-mspt", 40), c.getDouble("adaptive.elevated-exit-mspt", 34),
                c.getDouble("adaptive.critical-enter-mspt", 48), c.getDouble("adaptive.critical-exit-mspt", 42),
                c.getInt("adaptive.raise-after-samples", 3), c.getInt("adaptive.lower-after-samples", 6),
                c.getInt("adaptive.min-seconds-between-changes", 30) * 1000L);
        if (!t.valid()) {
            log.warning("Invalid adaptive thresholds; using defaults.");
            t = LoadController.Thresholds.defaults();
        }

        return new Settings(
                c.getBoolean("debug", false),
                atLeast(c.getInt("monitoring.sample-seconds", 5), 1),
                atLeast(c.getInt("warnings.entities", 800), 1),
                atLeast(c.getInt("warnings.dropped-items", 250), 1),
                atLeast(c.getInt("warnings.projectiles", 300), 1),
                c.getDouble("warnings.heap-percent", 85),
                c.getBoolean("arrows.cleanup", true),
                atLeast(c.getInt("arrows.max-age-seconds", 20), 5),
                atLeast(c.getInt("arrows.max-age-under-load-seconds", 10), 5),
                atLeast(c.getInt("cleanup.max-removals-per-pass", 100), 1),
                c.getBoolean("items.cleanup", false),
                atLeast(c.getInt("items.limit", 200), 0),
                atLeast(c.getInt("items.min-age-seconds", 60), 10),
                removable,
                tickets, c.getString("arena.world", "world"), minX, minZ, maxX, maxZ,
                c.getBoolean("arena.generate-missing-chunks", false),
                c.getBoolean("adaptive.enabled", true),
                c.getBoolean("adaptive.adjust-distances", false),
                distance(c.getInt("adaptive.elevated.view-distance", 7)),
                distance(c.getInt("adaptive.elevated.simulation-distance", 6)),
                distance(c.getInt("adaptive.critical.view-distance", 6)),
                distance(c.getInt("adaptive.critical.simulation-distance", 5)),
                t);
    }

    private static int atLeast(int value, int min) { return Math.max(min, value); }

    private static int distance(int value) { return Math.max(4, Math.min(32, value)); }
}
