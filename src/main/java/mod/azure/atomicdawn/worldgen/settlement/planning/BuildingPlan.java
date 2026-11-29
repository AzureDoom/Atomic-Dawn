package mod.azure.atomicdawn.worldgen.settlement.planning;

public record BuildingPlan(
    int index,
    String buildingId,
    String templateId,
    String category,
    int x,
    int y,
    int z,
    int rotation,
    Bounds bounds,
    int sizeX,
    int sizeY,
    int sizeZ,
    Side facing,
    int entranceX,
    int entranceZ,
    int pathLength,
    int foundationDepth,
    String decayId,
    long seed
) {

    public Bounds pathBounds() {
        if (pathLength <= 0) {
            return new Bounds(entranceX, entranceZ, entranceX, entranceZ);
        }
        return Bounds.of(
            entranceX + facing.dx(),
            entranceZ + facing.dz(),
            entranceX + facing.dx() * pathLength,
            entranceZ + facing.dz() * pathLength
        );
    }

    public Bounds reserved() {
        return bounds.union(pathBounds());
    }

    public BuildingPlan withDecay(String decay, long pieceSeed) {
        return new BuildingPlan(
            index,
            buildingId,
            templateId,
            category,
            x,
            y,
            z,
            rotation,
            bounds,
            sizeX,
            sizeY,
            sizeZ,
            facing,
            entranceX,
            entranceZ,
            pathLength,
            foundationDepth,
            decay,
            pieceSeed
        );
    }
}
