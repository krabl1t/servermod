package dev.nova.perf;

import dev.nova.perf.core.LoadController.Level;
import org.bukkit.Bukkit;
import org.bukkit.World;

/** Optionally lowers the arena world's view/simulation distance under load, then restores it. */
final class Distances {
    private String world;
    private int view;
    private int simulation;

    void apply(Settings s, Level level) {
        if (!s.adjustDistances() || level == Level.NORMAL) {
            restore();
            return;
        }
        World w = Bukkit.getWorld(s.arenaWorld());
        if (w == null) return;
        if (world == null) {
            world = w.getName();
            view = w.getViewDistance();
            simulation = w.getSimulationDistance();
        }
        boolean critical = level == Level.CRITICAL;
        // Math.min: this feature only ever lowers a distance.
        w.setViewDistance(Math.min(view, critical ? s.criticalView() : s.elevatedView()));
        w.setSimulationDistance(Math.min(simulation, critical ? s.criticalSim() : s.elevatedSim()));
    }

    void restore() {
        if (world == null) return;
        World w = Bukkit.getWorld(world);
        if (w != null) {
            w.setViewDistance(view);
            w.setSimulationDistance(simulation);
        }
        world = null;
    }
}
