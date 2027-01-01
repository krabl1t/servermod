package dev.nova.perf;

import dev.nova.perf.core.LoadController;
import dev.nova.perf.core.LoadController.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public final class NovaPlugin extends JavaPlugin {
    Settings settings;
    Monitor monitor;
    EntityTracker tracker;
    Cleanup cleanup;
    ArenaChunks arena;
    private Distances distances;
    private LoadController controller;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        PluginCommand command = getCommand("nova");
        if (command == null) throw new IllegalStateException("Command 'nova' missing from plugin.yml");
        NovaCommand handler = new NovaCommand(this);
        command.setExecutor(handler);
        command.setTabCompleter(handler);
        start();
    }

    @Override
    public void onDisable() { stop(); }

    void reload() {
        stop();
        reloadConfig();
        start();
    }

    private void start() {
        settings = Settings.load(getConfig(), getLogger());
        monitor = new Monitor();
        tracker = new EntityTracker();
        cleanup = new Cleanup(tracker);
        arena = new ArenaChunks(this);
        distances = new Distances();
        controller = new LoadController(settings.thresholds());

        Bukkit.getPluginManager().registerEvents(monitor, this);
        Bukkit.getPluginManager().registerEvents(tracker, this);
        tracker.seed();
        arena.start(settings);
        long period = settings.sampleSeconds() * 20L;
        Bukkit.getScheduler().runTaskTimer(this, this::sample, period, period);
    }

    private void stop() {
        Bukkit.getScheduler().cancelTasks(this);
        HandlerList.unregisterAll(this);
        if (distances != null) distances.restore();
        if (arena != null) arena.stop();
        if (tracker != null) tracker.clear();
    }

    private void sample() {
        long now = System.currentTimeMillis();
        monitor.sampleMemory(now);
        if (settings.adaptive() && monitor.recent.size() >= 100) {
            Level before = controller.level();
            Level after = controller.update(monitor.recent.average(), now);
            if (before != after) {
                getLogger().info("Load level " + before + " -> " + after);
                distances.apply(settings, after);
            }
        }
        cleanup.run(settings, controller.level() != Level.NORMAL);
        if (settings.debug()) {
            getLogger().info(String.format("mspt=%.2f items=%d projectiles=%d",
                    monitor.recent.average(), tracker.itemCount(), tracker.projectileCount()));
        }
    }

    Level level() { return controller.level(); }

    void optimizeNow() { cleanup.run(settings, true); }
}
