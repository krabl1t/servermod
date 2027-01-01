package dev.nova.perf;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import dev.nova.perf.core.HeapTrend;
import dev.nova.perf.core.TickStats;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.util.ArrayList;
import java.util.List;

/** Tick timings, combat counters and memory. Handlers only record numbers. */
final class Monitor implements Listener {
    final TickStats recent = new TickStats(200);   // about 10 s
    final TickStats window = new TickStats(6000);  // about 5 min
    private final HeapTrend heapTrend = new HeapTrend(30, 15);
    private long hits;
    private long launches;
    private long lastTrendSample;
    private ProfileSession session;

    @EventHandler
    public void onTick(ServerTickEndEvent event) {
        double ms = event.getTickDuration();
        recent.record(ms);
        window.record(ms);
        if (session != null) session.tick(ms, hits, launches);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) { hits++; }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onLaunch(ProjectileLaunchEvent event) { launches++; }

    long hits() { return hits; }
    long launches() { return launches; }

    ProfileSession session() { return session; }
    void session(ProfileSession s) { session = s; }

    /** Call periodically. Records the post-GC heap floor once a minute. Never triggers a GC. */
    void sampleMemory(long now) {
        if (now - lastTrendSample < 60_000) return;
        lastTrendSample = now;
        double percent = afterGcPercent();
        if (percent >= 0) heapTrend.add(percent);
    }

    static double heapPercent() {
        MemoryUsage u = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        return u.getMax() <= 0 ? 0 : 100.0 * u.getUsed() / u.getMax();
    }

    /** Old-generation occupancy after its last collection, or -1 if unavailable. */
    private static double afterGcPercent() {
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            String name = pool.getName();
            if (pool.getType() != MemoryType.HEAP || !(name.contains("Old") || name.contains("Tenured"))) continue;
            MemoryUsage u = pool.getCollectionUsage();
            if (u != null && u.getMax() > 0 && u.getUsed() > 0) return 100.0 * u.getUsed() / u.getMax();
        }
        return -1;
    }

    static int entityCount() {
        int n = 0;
        for (World w : Bukkit.getWorlds()) n += w.getEntityCount();
        return n;
    }

    static int chunkCount() {
        int n = 0;
        for (World w : Bukkit.getWorlds()) n += w.getChunkCount();
        return n;
    }

    List<String> warnings(Settings s, EntityTracker tracker) {
        List<String> out = new ArrayList<>();
        double p95 = recent.percentile(95);
        if (p95 > 50) out.add(String.format("95th percentile MSPT is %.1f, over the 50 ms tick budget", p95));
        int entities = entityCount();
        if (entities > s.warnEntities()) out.add("High entity count: " + entities);
        if (tracker.itemCount() > s.warnItems()) out.add("Many dropped items: " + tracker.itemCount());
        if (tracker.projectileCount() > s.warnProjectiles()) out.add("Many projectiles: " + tracker.projectileCount());
        if (heapPercent() > s.warnHeapPercent()) out.add(String.format("Heap in use: %.0f%%", heapPercent()));
        if (heapTrend.rising()) out.add("Post-GC heap has risen steadily for 30 min; check for a leak with /spark heapsummary");
        return out;
    }
}
