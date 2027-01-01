package dev.nova.perf.core;

/** Load level with separate raise/lower thresholds, streaks and a minimum dwell time. */
public final class LoadController {
    public enum Level { NORMAL, ELEVATED, CRITICAL }

    public record Thresholds(double elevatedEnter, double elevatedExit,
                             double criticalEnter, double criticalExit,
                             int raiseAfter, int lowerAfter, long minDwellMillis) {
        public boolean valid() {
            return elevatedExit < elevatedEnter && criticalExit < criticalEnter
                    && elevatedEnter < criticalEnter && elevatedExit <= criticalExit
                    && raiseAfter > 0 && lowerAfter > 0 && minDwellMillis >= 0;
        }
        public static Thresholds defaults() {
            return new Thresholds(40, 34, 48, 42, 3, 6, 30_000);
        }
    }

    private final Thresholds t;
    private Level level = Level.NORMAL;
    private int high;
    private int low;
    private long changedAt;
    private boolean changed;

    public LoadController(Thresholds t) { this.t = t; }

    public Level level() { return level; }

    /** Feed one sample. Moves at most one level per call. */
    public Level update(double avgMspt, long nowMillis) {
        boolean above = (level == Level.NORMAL && avgMspt >= t.elevatedEnter())
                || (level == Level.ELEVATED && avgMspt >= t.criticalEnter());
        boolean below = (level == Level.CRITICAL && avgMspt <= t.criticalExit())
                || (level == Level.ELEVATED && avgMspt <= t.elevatedExit());
        high = above ? high + 1 : 0;
        low = below ? low + 1 : 0;
        if (changed && nowMillis - changedAt < t.minDwellMillis()) return level;
        if (high >= t.raiseAfter()) move(level.ordinal() + 1, nowMillis);
        else if (low >= t.lowerAfter()) move(level.ordinal() - 1, nowMillis);
        return level;
    }

    private void move(int ordinal, long now) {
        level = Level.values()[ordinal];
        high = 0;
        low = 0;
        changedAt = now;
        changed = true;
    }
}
