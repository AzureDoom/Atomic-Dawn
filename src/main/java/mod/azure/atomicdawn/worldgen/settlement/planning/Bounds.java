package mod.azure.atomicdawn.worldgen.settlement.planning;

public record Bounds(
    int minX,
    int minZ,
    int maxX,
    int maxZ
) {

    public Bounds {
        if (maxX < minX || maxZ < minZ) {
            throw new IllegalArgumentException("Inverted bounds " + minX + "," + minZ + " -> " + maxX + "," + maxZ);
        }
    }

    public static Bounds of(int x0, int z0, int x1, int z1) {
        return new Bounds(Math.min(x0, x1), Math.min(z0, z1), Math.max(x0, x1), Math.max(z0, z1));
    }

    public int width() {
        return maxX - minX + 1;
    }

    public int depth() {
        return maxZ - minZ + 1;
    }

    public int centerX() {
        return Math.floorDiv(minX + maxX, 2);
    }

    public int centerZ() {
        return Math.floorDiv(minZ + maxZ, 2);
    }

    public boolean contains(int x, int z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    public boolean intersects(Bounds other) {
        return minX <= other.maxX && maxX >= other.minX && minZ <= other.maxZ && maxZ >= other.minZ;
    }

    public boolean touches(Bounds other) {
        return inflate(1).intersects(other);
    }

    public Bounds inflate(int amount) {
        return new Bounds(minX - amount, minZ - amount, maxX + amount, maxZ + amount);
    }

    public Bounds union(Bounds other) {
        return new Bounds(
            Math.min(minX, other.minX),
            Math.min(minZ, other.minZ),
            Math.max(maxX, other.maxX),
            Math.max(maxZ, other.maxZ)
        );
    }
}
