package mod.azure.atomicdawn.npc.wasteland;

import net.minecraft.util.RandomSource;

import java.util.List;

public final class WastelandNames {

    private static final List<String> FEMALE = List.of(
        "Abigail",
        "Beatrice",
        "Clara",
        "Dolores",
        "Edith",
        "Frances",
        "Grace",
        "Hazel",
        "Ida",
        "June",
        "Lorraine",
        "Mabel",
        "Nora",
        "Opal",
        "Peggy",
        "Rosa",
        "Shirley",
        "Vera",
        "Wilma",
        "Zelda"
    );

    private static final List<String> MALE = List.of(
        "Arthur",
        "Bernard",
        "Calvin",
        "Douglas",
        "Earl",
        "Floyd",
        "Gus",
        "Harold",
        "Irving",
        "Jasper",
        "Lyle",
        "Mack",
        "Norman",
        "Otis",
        "Roy",
        "Silas",
        "Walter",
        "Vernon",
        "Wade",
        "Ezra"
    );

    private static final List<String> SURNAMES = List.of(
        "Abernathy",
        "Barnes",
        "Calloway",
        "Dawson",
        "Fletcher",
        "Garrett",
        "Hollis",
        "Jennings",
        "Keller",
        "Lowry",
        "McCoy",
        "Pruitt",
        "Ramsey",
        "Sutter",
        "Tate",
        "Whitaker"
    );

    private static final List<String> RAIDER_NICKNAMES = List.of(
        "Rusty",
        "Knuckles",
        "Scab",
        "Jinx",
        "Ripper",
        "Cinder",
        "Hatchet",
        "Viper",
        "Grimy",
        "Spike",
        "Mad Dog",
        "Tinder"
    );

    private WastelandNames() {}

    public static String roll(WastelandArchetype archetype, boolean female, RandomSource random) {
        var first = pick(female ? FEMALE : MALE, random);
        return switch (archetype) {
            case RAIDER -> pick(RAIDER_NICKNAMES, random) + " " + first;
            case BROTHERHOOD -> first + " " + pick(SURNAMES, random);
            default -> random.nextBoolean() ? first + " " + pick(SURNAMES, random) : first;
        };
    }

    private static String pick(List<String> values, RandomSource random) {
        return values.get(random.nextInt(values.size()));
    }
}
