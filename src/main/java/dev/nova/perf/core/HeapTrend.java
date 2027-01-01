package dev.nova.perf.core;

import java.util.ArrayDeque;

/** Watches the post-GC heap floor. A steady rise is a hint to investigate, not proof of a leak. */
public final class HeapTrend {
    private final ArrayDeque<Double> samples = new ArrayDeque<>();
    private final int window;
    private final double risePoints;

    public HeapTrend(int window, double risePoints) {
        this.window = Math.max(6, window);
        this.risePoints = risePoints;
    }

    public void add(double percentAfterGc) {
        samples.addLast(percentAfterGc);
        if (samples.size() > window) samples.removeFirst();
    }

    public boolean rising() {
        if (samples.size() < window) return false;
        int third = window / 3;
        double first = Double.MAX_VALUE;
        double last = Double.MAX_VALUE;
        int i = 0;
        for (double s : samples) {
            if (i < third) first = Math.min(first, s);
            if (i >= window - third) last = Math.min(last, s);
            i++;
        }
        return last - first >= risePoints;
    }
}
