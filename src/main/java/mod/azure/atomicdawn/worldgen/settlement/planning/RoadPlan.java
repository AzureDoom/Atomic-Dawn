package mod.azure.atomicdawn.worldgen.settlement.planning;

@SuppressWarnings("unused")
public record RoadPlan(
    int index,
    Kind kind,
    Axis axis,
    Bounds bounds,
    int y,
    int yBefore,
    int yAfter,
    int connections,
    int street
) {

    public enum Kind {
        STRAIGHT,
        INTERSECTION,
        END
    }

    public enum Axis {

        X,
        Z;

        public Axis other() {
            return this == X ? Z : X;
        }
    }

    public boolean connects(Side side) {
        return (connections & side.bit()) != 0;
    }

    public int alongMin() {
        return axis == Axis.X ? bounds.minX() : bounds.minZ();
    }

    public int alongMax() {
        return axis == Axis.X ? bounds.maxX() : bounds.maxZ();
    }
}
