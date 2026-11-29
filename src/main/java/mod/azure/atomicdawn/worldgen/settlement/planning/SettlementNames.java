package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.util.List;

public final class SettlementNames {

    private static final List<String> FIRST = List.of(
        "Cedar",
        "Pine",
        "Laurel",
        "Hickory",
        "Willow",
        "Maple",
        "Birch",
        "Hemlock",
        "Ash",
        "Chestnut",
        "Coal",
        "Iron",
        "Copper",
        "Silver",
        "Black",
        "Grey",
        "Red",
        "Stone",
        "Mill",
        "Harper",
        "Mercer",
        "Garrett",
        "Tyler",
        "Wayne",
        "Logan",
        "Monroe",
        "Fayette",
        "Boone",
        "Raleigh",
        "Summers"
    );

    private static final List<String> SECOND = List.of(
        " Hollow",
        " Gap",
        " Creek",
        " Run",
        " Ridge",
        " Falls",
        " Springs",
        " Fork",
        " Knob",
        " Bottom",
        "ville",
        "ton",
        "burg",
        " Station",
        " Crossing",
        " Mills",
        " Junction",
        " Point",
        " Valley",
        " Bend"
    );

    private SettlementNames() {}

    public static String generate(long seed) {
        var first = FIRST.get((int) Long.remainderUnsigned(SettlementSeed.hash(seed, 0, 0, 0, 90), FIRST.size()));
        var second = SECOND.get((int) Long.remainderUnsigned(SettlementSeed.hash(seed, 0, 0, 0, 91), SECOND.size()));
        return first + second;
    }
}
