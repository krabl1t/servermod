package dev.nova.perf;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Entity;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitTask;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class NovaCommand implements TabExecutor {
    private static final List<String> SUBCOMMANDS = List.of("status", "diagnose", "profile", "optimize", "reload");
    private final NovaPlugin plugin;

    NovaCommand(NovaPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase();
        if (!SUBCOMMANDS.contains(sub)) {
            sender.sendMessage("NOVA: /nova <status|diagnose|profile [seconds]|optimize|reload>");
            return true;
        }
        if (!sender.hasPermission("nova." + sub)) {
            sender.sendMessage("You do not have permission: nova." + sub);
            return true;
        }
        switch (sub) {
            case "status" -> status(sender);
            case "diagnose" -> diagnose(sender);
            case "profile" -> profile(sender, args);
            case "optimize" -> {
                long arrows = plugin.cleanup.arrowsRemoved();
                long items = plugin.cleanup.itemsRemoved();
                plugin.optimizeNow();
                sender.sendMessage("Removed " + (plugin.cleanup.arrowsRemoved() - arrows) + " spent arrows and "
                        + (plugin.cleanup.itemsRemoved() - items) + " items, following config rules.");
            }
            default -> {
                plugin.reload();
                sender.sendMessage("NOVA configuration reloaded.");
            }
        }
        return true;
    }

    private void status(CommandSender to) {
        Monitor m = plugin.monitor;
        double[] tps = Bukkit.getTPS();
        to.sendMessage(String.format("TPS (1m/5m/15m): %.2f / %.2f / %.2f", tps[0], tps[1], tps[2]));
        to.sendMessage(String.format("MSPT 10s: avg %.2f, max %.2f", m.recent.average(), m.recent.max()));
        to.sendMessage(String.format("MSPT 5m: avg %.2f, p95 %.2f, p99 %.2f, max %.2f",
                m.window.average(), m.window.percentile(95), m.window.percentile(99), m.window.max()));
        to.sendMessage(String.format("Heap: %.0f%% of %d MB", Monitor.heapPercent(),
                Runtime.getRuntime().maxMemory() / 1_048_576));
        to.sendMessage("Entities: " + Monitor.entityCount() + " | chunks: " + Monitor.chunkCount()
                + " | projectiles: " + plugin.tracker.projectileCount() + " | items: " + plugin.tracker.itemCount());
        to.sendMessage("Load level: " + plugin.level() + " | arena: " + plugin.arena.describe());
        List<String> warnings = m.warnings(plugin.settings, plugin.tracker);
        if (warnings.isEmpty()) to.sendMessage("Warnings: none");
        else warnings.forEach(w -> to.sendMessage("Warning: " + w));
    }

    /** On-demand scan: costs one pass over all entities, only when asked. */
    private void diagnose(CommandSender to) {
        status(to);
        Map<String, Integer> types = new TreeMap<>();
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : w.getEntities()) types.merge(e.getType().name(), 1, Integer::sum);
        }
        to.sendMessage("Top entity types:");
        types.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(8)
                .forEach(e -> to.sendMessage("  " + e.getKey() + ": " + e.getValue()));
        Map<String, Integer> tasks = new TreeMap<>();
        for (BukkitTask t : Bukkit.getScheduler().getPendingTasks()) {
            tasks.merge(t.getOwner().getName() + (t.isSync() ? " (sync)" : " (async)"), 1, Integer::sum);
        }
        to.sendMessage("Pending scheduler tasks by plugin (a count, not their cost):");
        tasks.forEach((name, n) -> to.sendMessage("  " + name + ": " + n));
        to.sendMessage("Removed since load: " + plugin.cleanup.arrowsRemoved() + " arrows, "
                + plugin.cleanup.itemsRemoved() + " items");
    }

    private void profile(CommandSender to, String[] args) {
        if (plugin.monitor.session() != null) {
            to.sendMessage("A profile is already running.");
            return;
        }
        int seconds = 60;
        if (args.length > 1) {
            try {
                seconds = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                to.sendMessage("Seconds must be a whole number.");
                return;
            }
        }
        seconds = Math.max(10, Math.min(600, seconds));
        Monitor monitor = plugin.monitor;
        ProfileSession session = new ProfileSession(seconds, monitor.hits(), monitor.launches());
        monitor.session(session);
        to.sendMessage("Profiling for " + seconds + " s...");
        finishWhenDone(to, monitor, session, seconds * 20L + 20);
    }

    /** If the server lags, 20 ticks per second is not reached, so check again later. */
    private void finishWhenDone(CommandSender to, Monitor monitor, ProfileSession session, long delay) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!session.done()) {
                finishWhenDone(to, monitor, session, 20);
                return;
            }
            monitor.session(null);
            for (String line : session.summary()) to.sendMessage(line);
            String csv = session.csv();
            Path file = plugin.getDataFolder().toPath().resolve("profile-" + System.currentTimeMillis() + ".csv");
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                try {
                    Files.createDirectories(file.getParent());
                    Files.writeString(file, csv);
                    plugin.getLogger().info("Profile saved to " + file);
                } catch (IOException e) {
                    plugin.getLogger().warning("Could not save profile: " + e.getMessage());
                }
            });
        }, delay);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) return List.of();
        return SUBCOMMANDS.stream()
                .filter(s -> s.startsWith(args[0].toLowerCase()) && sender.hasPermission("nova." + s))
                .toList();
    }
}
