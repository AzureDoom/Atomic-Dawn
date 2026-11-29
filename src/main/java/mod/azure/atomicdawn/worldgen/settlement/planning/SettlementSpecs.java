package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.util.List;

public final class SettlementSpecs {

    private SettlementSpecs() {}

    public record Weighted(
        String id,
        int weight
    ) {}

    public record TerrainLimits(
        int maxRelief,
        int maxCutFill,
        double maxWaterFraction,
        double minEligibleBiomeFraction
    ) {}

    public record TerrainOverride(
        Integer maxRelief,
        Integer maxCutFill,
        Double maxWaterFraction,
        Double minEligibleBiomeFraction
    ) {

        public TerrainLimits apply(TerrainLimits base) {
            return new TerrainLimits(
                maxRelief == null ? base.maxRelief() : maxRelief,
                maxCutFill == null ? base.maxCutFill() : maxCutFill,
                maxWaterFraction == null ? base.maxWaterFraction() : maxWaterFraction,
                minEligibleBiomeFraction == null ? base.minEligibleBiomeFraction() : minEligibleBiomeFraction
            );
        }
    }

    public record TypeSpec(
        String id,
        int minSize,
        int maxSize,
        int minBuildings,
        int maxBuildings,
        int roadWidth,
        TerrainLimits terrain,
        int buffer,
        List<String> requiredLandmarks,
        List<Weighted> styles,
        int maxCrossStreets,
        int maxPopulation,
        int priority,
        int minMainStreet,
        int maxWorkshops
    ) {

        public TypeSpec {
            requiredLandmarks = List.copyOf(requiredLandmarks);
            styles = List.copyOf(styles);
        }

        public int envelope() {
            return (maxSize + 1) / 2 + buffer;
        }
    }

    public record StyleSpec(
        String id,
        List<Weighted> buildings,
        List<Weighted> decays,
        List<Weighted> occupations,
        TerrainOverride terrain
    ) {

        public StyleSpec {
            buildings = List.copyOf(buildings);
            decays = List.copyOf(decays);
            occupations = List.copyOf(occupations);
        }

        public TerrainLimits limits(TypeSpec type) {
            return terrain == null ? type.terrain() : terrain.apply(type.terrain());
        }
    }

    public record BuildingSpec(
        String id,
        String template,
        String category,
        int sizeX,
        int sizeY,
        int sizeZ,
        Side entrance,
        int entranceOffset,
        List<Integer> rotations,
        int foundationDepth,
        int clearance,
        List<String> allowedDecay,
        boolean spawnMarkers,
        int maxPerSettlement,
        boolean workshop
    ) {

        public BuildingSpec {
            rotations = List.copyOf(rotations);
            allowedDecay = List.copyOf(allowedDecay);
        }
    }

    public record SpawnSpec(
        String entity,
        int weight,
        int minCount,
        int maxCount
    ) {}

    public record OccupationSpec(
        String id,
        List<SpawnSpec> spawns,
        double buildingChance,
        int streetMarkers,
        int hotspots
    ) {

        public OccupationSpec {
            spawns = List.copyOf(spawns);
        }
    }

    public record CitySpec(
        String id,
        int regionCells,
        double chance,
        int maxRadius,
        int minCells,
        int districtChunks,
        int streetSpacing,
        int roadWidth,
        TerrainLimits terrain,
        String centerType,
        List<Weighted> districtTypes,
        int priority,
        int buffer
    ) {

        public CitySpec {
            districtTypes = List.copyOf(districtTypes);
        }

        public int cellSize() {
            return districtChunks * 16;
        }

        public int envelope() {
            return cellSize() / 2 + buffer;
        }
    }
}
