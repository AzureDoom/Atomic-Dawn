package mod.azure.atomicdawn.legendary;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.codec.RegistryCodecs;
import net.minecraft.world.entity.EntityType;

import java.util.Map;
import java.util.Optional;

public record LegendaryProfile(
    HolderSet<EntityType<?>> entities,
    int minRank,
    int maxRank,
    float spawnChanceMultiplier,
    Optional<Integer> fixedRank,
    Map<String, Integer> guaranteedRanks,
    Map<LegendaryAbility, Integer> abilityMinRanks,
    boolean bossBar,
    int priority
) {

    private static final Codec<Integer> RANK = Codec.intRange(0, LegendaryRank.MAX_STARS);

    @SuppressWarnings("NullableProblems")
    public static final Codec<LegendaryProfile> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            RegistryCodecs.holderSet(Registries.ENTITY_TYPE).fieldOf("entities").forGetter(LegendaryProfile::entities),
            RANK.optionalFieldOf("min_rank", 0).forGetter(LegendaryProfile::minRank),
            RANK.optionalFieldOf("max_rank", LegendaryRank.MAX_STARS).forGetter(LegendaryProfile::maxRank),
            Codec.floatRange(0F, 100F)
                .optionalFieldOf("spawn_chance_multiplier", 1F)
                .forGetter(LegendaryProfile::spawnChanceMultiplier),
            RANK.optionalFieldOf("fixed_rank").forGetter(LegendaryProfile::fixedRank),
            Codec.unboundedMap(Codec.STRING, RANK)
                .optionalFieldOf("guaranteed_ranks", Map.of())
                .forGetter(LegendaryProfile::guaranteedRanks),
            Codec.unboundedMap(LegendaryAbility.CODEC, Codec.intRange(1, LegendaryRank.MAX_STARS + 1))
                .optionalFieldOf("ability_min_ranks", Map.of())
                .forGetter(LegendaryProfile::abilityMinRanks),
            Codec.BOOL.optionalFieldOf("boss_bar", false).forGetter(LegendaryProfile::bossBar),
            Codec.INT.optionalFieldOf("priority", 0).forGetter(LegendaryProfile::priority)
        ).apply(instance, LegendaryProfile::new)
    );

    public static final LegendaryProfile DEFAULT = new LegendaryProfile(
        HolderSet.empty(),
        0,
        LegendaryRank.MAX_STARS,
        1F,
        Optional.empty(),
        Map.of(),
        Map.of(),
        false,
        Integer.MIN_VALUE
    );

    public boolean forcesLegendary() {
        return minRank > 0 || fixedRank.filter(rank -> rank > 0).isPresent() || !guaranteedRanks.isEmpty();
    }
}
