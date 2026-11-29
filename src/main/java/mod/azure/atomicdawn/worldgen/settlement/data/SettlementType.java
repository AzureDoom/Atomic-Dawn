package mod.azure.atomicdawn.worldgen.settlement.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.util.List;

import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSpecs;

public record SettlementType(
    int minSize,
    int maxSize,
    int minBuildings,
    int maxBuildings,
    TagKey<Biome> biomes,
    List<WeightedId> styles,
    int roadWidth,
    Terrain terrain,
    List<String> requiredLandmarks,
    int maxCrossStreets,
    int maxPopulation,
    int maxActive,
    int priority,
    int minMainStreet,
    int maxWorkshops
) {

    public static final int MAX_FOOTPRINT = 208;

    public record Terrain(
        int maxRelief,
        int maxCutFill,
        float maxWaterFraction,
        float minEligibleBiomeFraction,
        int buffer
    ) {

        public static final MapCodec<Terrain> MAP_CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                Codec.intRange(0, 64).optionalFieldOf("max_relief", 12).forGetter(Terrain::maxRelief),
                Codec.intRange(0, 16).optionalFieldOf("max_cut_fill", 4).forGetter(Terrain::maxCutFill),
                Codec.floatRange(0F, 1F)
                    .optionalFieldOf("max_water_fraction", 0.1F)
                    .forGetter(Terrain::maxWaterFraction),
                Codec.floatRange(0F, 1F)
                    .optionalFieldOf("min_eligible_biome_fraction", 0.8F)
                    .forGetter(Terrain::minEligibleBiomeFraction),
                Codec.intRange(0, 128).optionalFieldOf("buffer", 16).forGetter(Terrain::buffer)
            ).apply(instance, Terrain::new)
        );
    }

    public static final Codec<SettlementType> CODEC = RecordCodecBuilder.<SettlementType>create(
        instance -> instance.group(
            Codec.intRange(32, MAX_FOOTPRINT).fieldOf("min_size").forGetter(SettlementType::minSize),
            Codec.intRange(32, MAX_FOOTPRINT).fieldOf("max_size").forGetter(SettlementType::maxSize),
            Codec.intRange(1, 64).fieldOf("min_buildings").forGetter(SettlementType::minBuildings),
            Codec.intRange(1, 64).fieldOf("max_buildings").forGetter(SettlementType::maxBuildings),
            TagKey.hashedCodec(Registries.BIOME).fieldOf("biomes").forGetter(SettlementType::biomes),
            WeightedId.CODEC.listOf().fieldOf("styles").forGetter(SettlementType::styles),
            Codec.intRange(3, 15).optionalFieldOf("road_width", 7).forGetter(SettlementType::roadWidth),
            Terrain.MAP_CODEC.forGetter(SettlementType::terrain),
            Codec.STRING.listOf()
                .optionalFieldOf("required_landmarks", List.of())
                .forGetter(SettlementType::requiredLandmarks),
            Codec.intRange(0, 4).optionalFieldOf("max_cross_streets", 2).forGetter(SettlementType::maxCrossStreets),
            Codec.intRange(0, 64).optionalFieldOf("max_population", 8).forGetter(SettlementType::maxPopulation),
            Codec.intRange(0, 64).optionalFieldOf("max_active", 8).forGetter(SettlementType::maxActive),
            Codec.INT.optionalFieldOf("priority", 0).forGetter(SettlementType::priority),
            Codec.intRange(16, MAX_FOOTPRINT)
                .optionalFieldOf("min_main_street", 48)
                .forGetter(SettlementType::minMainStreet),
            Codec.intRange(0, 4).optionalFieldOf("max_workshops", 1).forGetter(SettlementType::maxWorkshops)
        ).apply(instance, SettlementType::new)
    ).validate(SettlementType::validate);

    private static DataResult<SettlementType> validate(SettlementType type) {
        if (type.minSize() > type.maxSize()) {
            return DataResult.error(
                () -> "min_size (" + type.minSize() + ") must not exceed max_size (" + type.maxSize() + ")"
            );
        }
        if (type.minBuildings() > type.maxBuildings()) {
            return DataResult.error(
                () -> "min_buildings (" + type.minBuildings() + ") must not exceed max_buildings (" + type
                    .maxBuildings() + ")"
            );
        }
        if (type.roadWidth() % 2 == 0) {
            return DataResult.error(() -> "road_width must be odd (3-15), got " + type.roadWidth());
        }
        if (type.minMainStreet() > type.maxSize() - 8) {
            return DataResult.error(
                () -> "min_main_street (" + type.minMainStreet() + ") must be at most max_size - 8 (" + (type
                    .maxSize() - 8) + ")"
            );
        }
        if (type.styles().isEmpty()) {
            return DataResult.error(() -> "styles must list at least one weighted style id");
        }
        return DataResult.success(type);
    }

    public SettlementSpecs.TypeSpec spec(String id, List<SettlementSpecs.Weighted> validStyles) {
        return new SettlementSpecs.TypeSpec(
            id,
            minSize,
            maxSize,
            minBuildings,
            maxBuildings,
            roadWidth,
            new SettlementSpecs.TerrainLimits(
                terrain.maxRelief(),
                terrain.maxCutFill(),
                terrain.maxWaterFraction(),
                terrain.minEligibleBiomeFraction()
            ),
            terrain.buffer(),
            requiredLandmarks,
            validStyles,
            maxCrossStreets,
            maxPopulation,
            priority,
            minMainStreet,
            maxWorkshops
        );
    }
}
