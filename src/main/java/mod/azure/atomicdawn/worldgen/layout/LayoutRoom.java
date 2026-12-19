package mod.azure.atomicdawn.worldgen.layout;

public record LayoutRoom(
    LayoutPiece piece,
    int weight,
    int min,
    int max
) {

    public boolean allows(int placed) {
        return max < 0 || placed < max;
    }
}
