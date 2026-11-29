package mod.azure.atomicdawn.worldgen.settlement.planning;

public final class PlanRotation {

    private PlanRotation() {}

    public static boolean valid(int degrees) {
        return degrees == 0 || degrees == 90 || degrees == 180 || degrees == 270;
    }

    public static int steps(int degrees) {
        return Math.floorMod(degrees / 90, 4);
    }

    public static int degreesBetween(Side from, Side to) {
        return Math.floorMod(to.ordinal() - from.ordinal(), 4) * 90;
    }

    public static int rotatedSizeX(int sizeX, int sizeZ, int degrees) {
        return steps(degrees) % 2 == 0 ? sizeX : sizeZ;
    }

    public static int rotatedSizeZ(int sizeX, int sizeZ, int degrees) {
        return steps(degrees) % 2 == 0 ? sizeZ : sizeX;
    }

    public static int[] rotate(int x, int z, int degrees) {
        return switch (steps(degrees)) {
            case 1 -> new int[] { -z, x };
            case 2 -> new int[] { -x, -z };
            case 3 -> new int[] { z, -x };
            default -> new int[] { x, z };
        };
    }

    public static int[] origin(int plotMinX, int plotMinZ, int sizeX, int sizeZ, int degrees) {
        return switch (steps(degrees)) {
            case 1 -> new int[] { plotMinX + sizeZ - 1, plotMinZ };
            case 2 -> new int[] { plotMinX + sizeX - 1, plotMinZ + sizeZ - 1 };
            case 3 -> new int[] { plotMinX, plotMinZ + sizeX - 1 };
            default -> new int[] { plotMinX, plotMinZ };
        };
    }

    public static int[] toWorld(int localX, int localZ, int originX, int originZ, int degrees) {
        var rotated = rotate(localX, localZ, degrees);
        return new int[] { originX + rotated[0], originZ + rotated[1] };
    }

    public static int[] localEntrance(Side side, int offset, int sizeX, int sizeZ) {
        return switch (side) {
            case NORTH -> new int[] { clamp(offset, sizeX), 0 };
            case SOUTH -> new int[] { clamp(offset, sizeX), sizeZ - 1 };
            case WEST -> new int[] { 0, clamp(offset, sizeZ) };
            case EAST -> new int[] { sizeX - 1, clamp(offset, sizeZ) };
        };
    }

    private static int clamp(int offset, int size) {
        return Math.max(0, Math.min(size - 1, offset));
    }
}
