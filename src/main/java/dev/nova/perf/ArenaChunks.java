package dev.nova.perf;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

/** Holds plugin chunk tickets on the arena so its chunks are not unloaded and reloaded. */
final class ArenaChunks {
    private final Plugin plugin;
    private boolean active;
    private int held;
    private int missing;
    private String state = "disabled";

    ArenaChunks(Plugin plugin) { this.plugin = plugin; }

    void start(Settings s) {
        if (!s.arenaTickets()) return;
        World world = Bukkit.getWorld(s.arenaWorld());
        if (world == null) {
            state = "world '" + s.arenaWorld() + "' is not loaded";
            plugin.getLogger().warning("Arena " + state);
            return;
        }
        active = true;
        state = "holding";
        for (int x = s.minChunkX(); x <= s.maxChunkX(); x++) {
            for (int z = s.minChunkZ(); z <= s.maxChunkZ(); z++) {
                if (!s.generateMissing() && !world.isChunkGenerated(x, z)) {
                    missing++;
                    continue;
                }
                int cx = x, cz = z;
                // The future completes on the main thread.
                world.getChunkAtAsync(cx, cz, s.generateMissing()).whenComplete((chunk, error) -> {
                    if (error != null) {
                        plugin.getLogger().warning("Arena chunk " + cx + "," + cz + " failed: " + error);
                    } else if (active && chunk != null) {
                        world.addPluginChunkTicket(cx, cz, plugin);
                        held++;
                    }
                });
            }
        }
        if (missing > 0) {
            plugin.getLogger().warning(missing + " arena chunks are not generated yet. Pre-generate the arena.");
        }
    }

    void stop() {
        active = false;
        for (World world : Bukkit.getWorlds()) world.removePluginChunkTickets(plugin);
        held = 0;
        missing = 0;
        state = "disabled";
    }

    String describe() { return state + " (" + held + " chunks, " + missing + " ungenerated)"; }
}
