package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.util.Locale;

public enum Side {

    NORTH(0, -1),
    EAST(1, 0),
    SOUTH(0, 1),
    WEST(-1, 0);

    private static final Side[] VALUES = values();

    private final int dx;

    private final int dz;

    Side(int dx, int dz) {
        this.dx = dx;
        this.dz = dz;
    }

    public int dx() {
        return dx;
    }

    public int dz() {
        return dz;
    }

    public int bit() {
        return 1 << ordinal();
    }

    public Side clockwise(int steps) {
        return VALUES[Math.floorMod(ordinal() + steps, VALUES.length)];
    }

    public Side opposite() {
        return clockwise(2);
    }

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Side byName(String name) {
        for (var side : VALUES) {
            if (side.serializedName().equals(name)) {
                return side;
            }
        }
        return null;
    }

    public static Side byIndex(int index) {
        return VALUES[Math.floorMod(index, VALUES.length)];
    }
}
