package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.util.Locale;

public record MarkerPlan(
    int id,
    Kind kind,
    int x,
    int y,
    int z,
    String entity,
    int count,
    int building
) {

    public enum Kind {

        SPAWN,
        DISCOVERY,
        LANDMARK,
        WORKSHOP,
        HOTSPOT;

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Kind byName(String name) {
            for (var kind : values()) {
                if (kind.serializedName().equals(name)) {
                    return kind;
                }
            }
            return SPAWN;
        }
    }

    public MarkerPlan withCount(int value) {
        return new MarkerPlan(id, kind, x, y, z, entity, value, building);
    }

    public MarkerPlan withId(int value) {
        return new MarkerPlan(value, kind, x, y, z, entity, count, building);
    }
}
