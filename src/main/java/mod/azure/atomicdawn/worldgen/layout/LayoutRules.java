package mod.azure.atomicdawn.worldgen.layout;

import java.util.List;

public record LayoutRules(
    LayoutPiece entrance,
    LayoutPiece stairwell,
    LayoutPiece hub,
    List<LayoutRoom> rooms,
    List<LayoutRoom> caps,
    int minRooms,
    int maxRooms
) {

    public LayoutRules {
        rooms = List.copyOf(rooms);
        caps = List.copyOf(caps);
    }
}
