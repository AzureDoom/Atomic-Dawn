package mod.azure.atomicdawn.worldgen.layout;

public record LayoutPlacement(
    LayoutPiece piece,
    LayoutVec origin,
    int turns,
    LayoutBox box
) {

    public static LayoutPlacement of(LayoutPiece piece, LayoutVec origin, int turns) {
        var size = piece.size();
        var far = origin.plus(new LayoutVec(size.x() - 1, size.y() - 1, size.z() - 1).rotate(turns));
        return new LayoutPlacement(piece, origin, turns, LayoutBox.of(origin, far));
    }

    public LayoutDoor door(LayoutDoor local) {
        return new LayoutDoor(origin.plus(local.pos().rotate(turns)), local.facing().rotate(turns));
    }
}
