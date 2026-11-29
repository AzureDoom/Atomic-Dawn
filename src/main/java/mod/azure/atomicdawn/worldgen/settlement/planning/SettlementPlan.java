package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.util.List;

public record SettlementPlan(
    String id,
    String name,
    String typeId,
    String styleId,
    long seed,
    int generationVersion,
    Bounds bounds,
    int centerX,
    int centerY,
    int centerZ,
    List<RoadPlan> roads,
    List<BuildingPlan> buildings,
    List<MarkerPlan> markers,
    String occupationId
) {

    public static final int GENERATION_VERSION = 2;

    public SettlementPlan {
        roads = List.copyOf(roads);
        buildings = List.copyOf(buildings);
        markers = List.copyOf(markers);
    }

    public long hash() {
        return SettlementSeed.stringHash(toString());
    }
}
