package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.util.HashMap;
import java.util.Map;

public interface TerrainSampler {

    Sample sample(int x, int z);

    record Sample(
        int height,
        boolean water,
        boolean eligible
    ) {}

    static TerrainSampler caching(TerrainSampler delegate) {
        Map<Long, Sample> cache = new HashMap<>();
        return (x, z) -> cache.computeIfAbsent(((long) x << 32) ^ (z & 0xFFFFFFFFL), ignored -> delegate.sample(x, z));
    }
}
