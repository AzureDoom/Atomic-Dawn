package mod.azure.atomicdawn.worldgen.settlement.structure;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;

import mod.azure.atomicdawn.worldgen.settlement.planning.RejectReason;

public final class SettlementMetrics {

    private static final int WINDOW = 256;

    private static final LongAdder ACCEPTED = new LongAdder();

    private static final LongAdder PIECES = new LongAdder();

    private static final Map<RejectReason, LongAdder> REJECTED = new EnumMap<>(RejectReason.class);

    private static final long[] LATENCIES = new long[WINDOW];

    private static int cursor;

    private static int filled;

    static {
        for (var reason : RejectReason.values()) {
            REJECTED.put(reason, new LongAdder());
        }
    }

    private SettlementMetrics() {}

    public record Snapshot(
        long accepted,
        Map<RejectReason, Long> rejected,
        double medianMillis,
        double p95Millis,
        double maxMillis,
        double averagePieces
    ) {}

    public static void record(RejectReason reason, long nanos, int pieces) {
        if (reason == null) {
            ACCEPTED.increment();
            PIECES.add(pieces);
        } else {
            REJECTED.get(reason).increment();
        }
        if (reason == RejectReason.DISABLED || reason == RejectReason.CENTER_INELIGIBLE) {
            return;
        }
        synchronized (LATENCIES) {
            LATENCIES[cursor] = nanos;
            cursor = (cursor + 1) % WINDOW;
            filled = Math.min(WINDOW, filled + 1);
        }
    }

    public static Snapshot snapshot() {
        long[] samples;
        synchronized (LATENCIES) {
            samples = Arrays.copyOf(LATENCIES, filled);
        }
        Arrays.sort(samples);
        var rejected = new EnumMap<RejectReason, Long>(RejectReason.class);
        REJECTED.forEach((reason, count) -> {
            var value = count.sum();
            if (value > 0) {
                rejected.put(reason, value);
            }
        });
        var accepted = ACCEPTED.sum();
        return new Snapshot(
            accepted,
            rejected,
            percentile(samples, 0.5),
            percentile(samples, 0.95),
            samples.length == 0 ? 0 : samples[samples.length - 1] / 1_000_000.0,
            accepted == 0 ? 0 : PIECES.sum() / (double) accepted
        );
    }

    public static void reset() {
        ACCEPTED.reset();
        PIECES.reset();
        REJECTED.values().forEach(LongAdder::reset);
        synchronized (LATENCIES) {
            cursor = 0;
            filled = 0;
        }
    }

    private static double percentile(long[] sorted, double fraction) {
        if (sorted.length == 0) {
            return 0;
        }
        var index = Math.min(sorted.length - 1, (int) Math.ceil(fraction * sorted.length) - 1);
        return sorted[Math.max(0, index)] / 1_000_000.0;
    }
}
