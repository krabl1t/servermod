package dev.nova.perf.core;

import dev.nova.perf.core.LoadController.Level;

/** Dependency-free tests of the logic that does not need a server. */
public final class CoreTest {
    private static int checks;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        TickStats s = new TickStats(100);
        check(s.average() == 0 && s.percentile(99) == 0, "empty stats");
        for (int i = 1; i <= 100; i++) s.record(i);
        check(s.average() == 50.5, "average");
        check(s.percentile(95) == 95 && s.percentile(99) == 99 && s.max() == 100, "percentiles");
        s.record(200); // overwrites the oldest value
        check(s.size() == 100 && s.max() == 200, "ring wraps");

        LoadController c = new LoadController(LoadController.Thresholds.defaults());
        check(c.update(45, 0) == Level.NORMAL && c.update(45, 5000) == Level.NORMAL, "needs a streak");
        check(c.update(45, 10_000) == Level.ELEVATED, "raises");
        for (long t = 15_000; t < 40_000; t += 5000) check(c.update(60, t) == Level.ELEVATED, "dwell holds");
        check(c.update(60, 40_000) == Level.CRITICAL, "raises after dwell");
        for (long t = 70_000; t < 95_000; t += 5000) check(c.update(45, t) == Level.CRITICAL, "between thresholds holds");
        for (int i = 0; i < 5; i++) c.update(20, 100_000 + i * 5000L);
        check(c.level() == Level.CRITICAL, "lowering needs a longer streak");
        check(c.update(20, 125_000) == Level.ELEVATED, "lowers one level only");
        check(LoadController.Thresholds.defaults().valid(), "defaults valid");
        check(!new LoadController.Thresholds(40, 45, 48, 42, 3, 6, 0).valid(), "inverted rejected");

        HeapTrend flat = new HeapTrend(30, 15);
        HeapTrend leak = new HeapTrend(30, 15);
        for (int i = 0; i < 30; i++) {
            flat.add(40 + (i % 5));
            leak.add(30 + i);
        }
        check(!flat.rising(), "flat heap");
        check(leak.rising(), "rising heap");

        System.out.println("All " + checks + " checks passed");
    }
}
