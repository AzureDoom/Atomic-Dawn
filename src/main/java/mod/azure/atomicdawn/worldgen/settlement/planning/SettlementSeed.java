package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.nio.charset.StandardCharsets;

public record SettlementSeed(
    long worldSeed,
    int chunkX,
    int chunkZ,
    String typeId
) {

    public long value() {
        return mix(worldSeed ^ mix(chunkX * 0x9E3779B97F4A7C15L ^ chunkZ * 0xC2B2AE3D27D4EB4FL) ^ stringHash(typeId));
    }

    public String id() {
        return typeId + "@" + chunkX + "," + chunkZ;
    }

    public static long mix(long value) {
        var z = value;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    public static long hash(long seed, int x, int y, int z, int salt) {
        return mix(
            seed ^ mix(
                x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L ^ salt * 0xD6E8FEB86659FD93L
            )
        );
    }

    public static double unit(long hash) {
        return (hash >>> 11) * 0x1.0p-53;
    }

    public static long stringHash(String value) {
        var hash = 0xCBF29CE484222325L;
        for (var b : value.getBytes(StandardCharsets.UTF_8)) {
            hash ^= b & 0xFF;
            hash *= 0x100000001B3L;
        }
        return hash;
    }
}
