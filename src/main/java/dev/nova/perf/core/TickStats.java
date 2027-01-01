package dev.nova.perf.core;

import java.util.Arrays;

/** Fixed-size ring of tick durations in milliseconds. record() does not allocate. */
public final class TickStats {
    private final double[] ring;
    private int next;
    private int size;

    public TickStats(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("capacity must be positive");
        ring = new double[capacity];
    }

    public void record(double ms) {
        ring[next] = ms;
        next = (next + 1) % ring.length;
        if (size < ring.length) size++;
    }

    public int size() { return size; }

    public double average() {
        if (size == 0) return 0;
        double sum = 0;
        for (int i = 0; i < size; i++) sum += ring[i];
        return sum / size;
    }

    public double max() {
        double max = 0;
        for (int i = 0; i < size; i++) max = Math.max(max, ring[i]);
        return max;
    }

    /** Nearest-rank percentile, p in (0, 100]. Sorts a copy, so call it rarely. */
    public double percentile(double p) {
        if (size == 0) return 0;
        double[] copy = Arrays.copyOf(ring, size);
        Arrays.sort(copy);
        int rank = (int) Math.ceil(p / 100.0 * size);
        return copy[Math.max(0, Math.min(size - 1, rank - 1))];
    }
}
