package mod.azure.atomicdawn.worldgen.layout;

import java.util.List;

public record LayoutPiece(
    String template,
    LayoutVec size,
    List<LayoutDoor> doors
) {

    public LayoutPiece {
        doors = List.copyOf(doors);
    }
}
