package mod.azure.atomicdawn.worldgen.layout;

public record LayoutVec(
    int x,
    int y,
    int z
) {

    public static final LayoutVec ZERO = new LayoutVec(0, 0, 0);

    public LayoutVec plus(LayoutVec other) {
        return new LayoutVec(x + other.x, y + other.y, z + other.z);
    }

    public LayoutVec minus(LayoutVec other) {
        return new LayoutVec(x - other.x, y - other.y, z - other.z);
    }

    public LayoutVec step(LayoutFacing facing) {
        return new LayoutVec(x + facing.stepX(), y, z + facing.stepZ());
    }

    public LayoutVec rotate(int turns) {
        return switch (Math.floorMod(turns, 4)) {
            case 1 -> new LayoutVec(-z, y, x);
            case 2 -> new LayoutVec(-x, y, -z);
            case 3 -> new LayoutVec(z, y, -x);
            default -> this;
        };
    }
}
