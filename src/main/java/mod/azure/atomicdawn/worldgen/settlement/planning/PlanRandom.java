package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.util.List;
import java.util.function.ToIntFunction;

public final class PlanRandom {

    private long state;

    public PlanRandom(long seed) {
        this.state = seed;
    }

    public long nextLong() {
        state += 0x9E3779B97F4A7C15L;
        return SettlementSeed.mix(state);
    }

    public int nextInt(int bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("bound must be positive");
        }
        return (int) Long.remainderUnsigned(nextLong(), bound);
    }

    public int range(int min, int max) {
        return max <= min ? min : min + nextInt(max - min + 1);
    }

    public double nextDouble() {
        return SettlementSeed.unit(nextLong());
    }

    public boolean chance(double probability) {
        return probability > 0 && nextDouble() < probability;
    }

    public <T> T weighted(List<T> items, ToIntFunction<T> weight) {
        long total = 0;
        for (var item : items) {
            total += Math.max(0, weight.applyAsInt(item));
        }
        if (total <= 0) {
            return null;
        }
        var roll = Long.remainderUnsigned(nextLong(), total);
        for (var item : items) {
            roll -= Math.max(0, weight.applyAsInt(item));
            if (roll < 0) {
                return item;
            }
        }
        return items.getLast();
    }
}
