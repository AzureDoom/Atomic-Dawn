package mod.azure.atomicdawn.worldgen.layout;

public enum LayoutFacing {

    NORTH(0, -1),
    EAST(1, 0),
    SOUTH(0, 1),
    WEST(-1, 0);

    private final int stepX;

    private final int stepZ;

    LayoutFacing(int stepX, int stepZ) {
        this.stepX = stepX;
        this.stepZ = stepZ;
    }

    public int stepX() {
        return stepX;
    }

    public int stepZ() {
        return stepZ;
    }

    public LayoutFacing rotate(int turns) {
        var values = values();
        return values[Math.floorMod(ordinal() + turns, values.length)];
    }

    public LayoutFacing opposite() {
        return rotate(2);
    }

    public int turnsTo(LayoutFacing target) {
        return Math.floorMod(target.ordinal() - ordinal(), values().length);
    }
}
