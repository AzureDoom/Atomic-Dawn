package mod.azure.atomicdawn.worldgen.layout;

public record LayoutBox(
    int minX,
    int minY,
    int minZ,
    int maxX,
    int maxY,
    int maxZ
) {

    public static LayoutBox of(LayoutVec a, LayoutVec b) {
        return new LayoutBox(
            Math.min(a.x(), b.x()),
            Math.min(a.y(), b.y()),
            Math.min(a.z(), b.z()),
            Math.max(a.x(), b.x()),
            Math.max(a.y(), b.y()),
            Math.max(a.z(), b.z())
        );
    }

    public boolean intersects(LayoutBox other) {
        return minX <= other.maxX && maxX >= other.minX && minY <= other.maxY && maxY >= other.minY
            && minZ <= other.maxZ && maxZ >= other.minZ;
    }

    public LayoutVec min() {
        return new LayoutVec(minX, minY, minZ);
    }

    public LayoutVec max() {
        return new LayoutVec(maxX, maxY, maxZ);
    }
}
