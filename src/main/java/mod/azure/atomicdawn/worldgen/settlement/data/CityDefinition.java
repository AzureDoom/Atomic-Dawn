package mod.azure.atomicdawn.worldgen.settlement.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.util.List;

import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSpecs;

public record CityDefinition(
    TagKey<Biome> biomes,
    int regionCells,
    float chance,
    int maxRadius,
    int minCells,
    int districtChunks,
    int streetSpacing,
    int roadWidth,
    int maxRelief,
    int maxCutFill,
    Identifier center,
    List<WeightedId> districts,
    int priority,
    int buffer,
    List<Identifier> avoidStructureSets
) {

    public static final Codec<CityDefinition> CODEC = RecordCodecBuilder.<CityDefinition>create(
        instance -> instance.group(
            TagKey.hashedCodec(Registries.BIOME).fieldOf("biomes").forGetter(CityDefinition::biomes),
            Codec.intRange(4, 256).optionalFieldOf("region_cells", 32).forGetter(CityDefinition::regionCells),
            Codec.floatRange(0F, 1F).optionalFieldOf("chance", 0.6F).forGetter(CityDefinition::chance),
            Codec.intRange(1, 2).optionalFieldOf("max_radius", 1).forGetter(CityDefinition::maxRadius),
            Codec.intRange(1, 25).optionalFieldOf("min_cells", 3).forGetter(CityDefinition::minCells),
            Codec.intRange(6, 13).optionalFieldOf("district_chunks", 12).forGetter(CityDefinition::districtChunks),
            Codec.intRange(24, 96).optionalFieldOf("street_spacing", 48).forGetter(CityDefinition::streetSpacing),
            Codec.intRange(3, 15).optionalFieldOf("road_width", 7).forGetter(CityDefinition::roadWidth),
            Codec.intRange(0, 64).optionalFieldOf("max_relief", 16).forGetter(CityDefinition::maxRelief),
            Codec.intRange(0, 16).optionalFieldOf("max_cut_fill", 8).forGetter(CityDefinition::maxCutFill),
            Identifier.CODEC.fieldOf("center").forGetter(CityDefinition::center),
            WeightedId.CODEC.listOf().optionalFieldOf("districts", List.of()).forGetter(CityDefinition::districts),
            Codec.INT.optionalFieldOf("priority", 50).forGetter(CityDefinition::priority),
            Codec.intRange(0, 128).optionalFieldOf("buffer", 32).forGetter(CityDefinition::buffer),
            Identifier.CODEC.listOf()
                .optionalFieldOf("avoid_structure_sets", List.of())
                .forGetter(CityDefinition::avoidStructureSets)
        ).apply(instance, CityDefinition::new)
    ).validate(CityDefinition::validate);

    private static DataResult<CityDefinition> validate(CityDefinition city) {
        if (city.roadWidth() % 2 == 0) {
            return DataResult.error(() -> "road_width must be odd (3-15), got " + city.roadWidth());
        }
        if (city.regionCells() < city.maxRadius() * 2 + 1) {
            return DataResult.error(
                () -> "region_cells (" + city.regionCells() + ") must be at least 2 * max_radius + 1 (" + (city
                    .maxRadius() * 2 + 1) + ")"
            );
        }
        if (city.minCells() > (city.maxRadius() * 2 + 1) * (city.maxRadius() * 2 + 1)) {
            return DataResult.error(() -> "min_cells (" + city.minCells() + ") is larger than max_radius allows");
        }
        if (city.streetSpacing() >= city.districtChunks() * 16) {
            return DataResult.error(
                () -> "street_spacing (" + city.streetSpacing() + ") must be smaller than district_chunks * 16 (" + city
                    .districtChunks() * 16 + ")"
            );
        }
        return DataResult.success(city);
    }

    public SettlementSpecs.CitySpec spec(String id, List<SettlementSpecs.Weighted> validDistricts) {
        return new SettlementSpecs.CitySpec(
            id,
            regionCells,
            chance,
            maxRadius,
            minCells,
            districtChunks,
            streetSpacing,
            roadWidth,
            new SettlementSpecs.TerrainLimits(maxRelief, maxCutFill, 0.1, 0.8),
            center.toString(),
            validDistricts,
            priority,
            buffer
        );
    }
}
