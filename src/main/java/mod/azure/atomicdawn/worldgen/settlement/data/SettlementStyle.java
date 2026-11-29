package mod.azure.atomicdawn.worldgen.settlement.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.util.List;
import java.util.Optional;

import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSpecs;

@SuppressWarnings("OptionalUsedAsFieldOrParameterType")
public record SettlementStyle(
    Optional<TagKey<Biome>> biomes,
    List<WeightedId> buildings,
    List<WeightedId> decayProfiles,
    List<WeightedId> occupations,
    RoadPalette road,
    Optional<TerrainOverride> terrain
) {

    public record TerrainOverride(
        Optional<Integer> maxRelief,
        Optional<Integer> maxCutFill,
        Optional<Float> maxWaterFraction,
        Optional<Float> minEligibleBiomeFraction
    ) {

        public static final Codec<TerrainOverride> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                Codec.intRange(0, 64).optionalFieldOf("max_relief").forGetter(TerrainOverride::maxRelief),
                Codec.intRange(0, 16).optionalFieldOf("max_cut_fill").forGetter(TerrainOverride::maxCutFill),
                Codec.floatRange(0F, 1F)
                    .optionalFieldOf("max_water_fraction")
                    .forGetter(TerrainOverride::maxWaterFraction),
                Codec.floatRange(0F, 1F)
                    .optionalFieldOf("min_eligible_biome_fraction")
                    .forGetter(TerrainOverride::minEligibleBiomeFraction)
            ).apply(instance, TerrainOverride::new)
        );

        public SettlementSpecs.TerrainOverride spec() {
            return new SettlementSpecs.TerrainOverride(
                maxRelief.orElse(null),
                maxCutFill.orElse(null),
                maxWaterFraction.map(Float::doubleValue).orElse(null),
                minEligibleBiomeFraction.map(Float::doubleValue).orElse(null)
            );
        }
    }

    public static final Codec<SettlementStyle> CODEC = RecordCodecBuilder.<SettlementStyle>create(
        instance -> instance.group(
            TagKey.hashedCodec(Registries.BIOME).optionalFieldOf("biomes").forGetter(SettlementStyle::biomes),
            WeightedId.CODEC.listOf().fieldOf("buildings").forGetter(SettlementStyle::buildings),
            WeightedId.CODEC.listOf()
                .optionalFieldOf("decay_profiles", List.of())
                .forGetter(SettlementStyle::decayProfiles),
            WeightedId.CODEC.listOf().optionalFieldOf("occupations", List.of()).forGetter(SettlementStyle::occupations),
            RoadPalette.CODEC.optionalFieldOf("road_palette", RoadPalette.DEFAULT).forGetter(SettlementStyle::road),
            TerrainOverride.CODEC.optionalFieldOf("terrain").forGetter(SettlementStyle::terrain)
        ).apply(instance, SettlementStyle::new)
    )
        .validate(
            style -> style.buildings().isEmpty()
                ? DataResult.error(() -> "buildings must list at least one weighted building id")
                : DataResult.success(style)
        );
}
