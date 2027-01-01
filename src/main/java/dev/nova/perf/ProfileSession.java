package dev.nova.perf;

import dev.nova.perf.core.TickStats;

import java.lang.management.ManagementFactory;

/** A timed recording: tick percentiles, process CPU, and combat activity in slow ticks versus all ticks. */
final class ProfileSession {
    private final TickStats stats;
    private final StringBuilder csv = new StringBuilder("tick,mspt,hits,launches\n");
    private final int target;
    private int ticks;
    private int slow;
    private long lastHits;
    private long lastLaunches;
    private long totalHits;
    private long slowHits;
    private long totalLaunches;
    private long slowLaunches;
    private double cpuSum;
    private int cpuSamples;

    ProfileSession(int seconds, long hits, long launches) {
        target = seconds * 20;
        stats = new TickStats(target);
        lastHits = hits;
        lastLaunches = launches;
    }

    void tick(double ms, long hits, long launches) {
        if (done()) return;
        long h = hits - lastHits;
        long l = launches - lastLaunches;
        lastHits = hits;
        lastLaunches = launches;
        stats.record(ms);
        totalHits += h;
        totalLaunches += l;
        if (ms > 50) {
            slow++;
            slowHits += h;
            slowLaunches += l;
        }
        ticks++;
        csv.append(ticks).append(',').append(ms).append(',').append(h).append(',').append(l).append('\n');
        if (ticks % 20 == 0) sampleCpu();
    }

    private void sampleCpu() {
        if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os) {
            double load = os.getProcessCpuLoad();
            if (load >= 0) {
                cpuSum += load;
                cpuSamples++;
            }
        }
    }

    boolean done() { return ticks >= target; }

    String csv() { return csv.toString(); }

    String[] summary() {
        return new String[] {
            String.format("Ticks %d | MSPT avg %.2f, p95 %.2f, p99 %.2f, max %.2f",
                    ticks, stats.average(), stats.percentile(95), stats.percentile(99), stats.max()),
            String.format("Ticks over 50 ms: %d | process CPU %s", slow,
                    cpuSamples == 0 ? "unavailable" : String.format("%.0f%% of visible cores", 100 * cpuSum / cpuSamples)),
            String.format("Hits per tick: %.2f overall, %.2f in slow ticks", per(totalHits, ticks), per(slowHits, slow)),
            String.format("Launches per tick: %.2f overall, %.2f in slow ticks", per(totalLaunches, ticks), per(slowLaunches, slow)),
            "This shows correlation only. For the methods using CPU time, run /spark profiler."
        };
    }

    private static double per(long count, int n) { return n == 0 ? 0 : (double) count / n; }
}
