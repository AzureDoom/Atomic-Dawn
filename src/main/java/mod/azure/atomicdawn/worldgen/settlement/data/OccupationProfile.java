package mod.azure.atomicdawn.worldgen.settlement.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

import java.util.List;

import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSpecs;

public record OccupationProfile(
    List<Spawn> spawns,
    float buildingChance,
    int streetMarkers,
    int hotspots
) {

    public record Spawn(
        Identifier entity,
        int weight,
        int minCount,
        int maxCount
    ) {

        public static final Codec<Spawn> CODEC = RecordCodecBuilder.<Spawn>create(
            instance -> instance.group(
                Identifier.CODEC.fieldOf("entity").forGetter(Spawn::entity),
                ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(Spawn::weight),
                Codec.intRange(1, 16).optionalFieldOf("min_count", 1).forGetter(Spawn::minCount),
                Codec.intRange(1, 16).optionalFieldOf("max_count", 1).forGetter(Spawn::maxCount)
            ).apply(instance, Spawn::new)
        )
            .validate(
                spawn -> spawn.minCount() > spawn.maxCount()
                    ? DataResult.error(() -> "min_count must not exceed max_count for " + spawn.entity())
                    : DataResult.success(spawn)
            );
    }

    public static final Codec<OccupationProfile> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            Spawn.CODEC.listOf().optionalFieldOf("spawns", List.of()).forGetter(OccupationProfile::spawns),
            Codec.floatRange(0F, 1F)
                .optionalFieldOf("building_chance", 0F)
                .forGetter(OccupationProfile::buildingChance),
            Codec.intRange(0, 16).optionalFieldOf("street_markers", 0).forGetter(OccupationProfile::streetMarkers),
            Codec.intRange(0, 8).optionalFieldOf("hotspots", 0).forGetter(OccupationProfile::hotspots)
        ).apply(instance, OccupationProfile::new)
    );

    public SettlementSpecs.OccupationSpec spec(String id, List<Spawn> validSpawns) {
        return new SettlementSpecs.OccupationSpec(
            id,
            validSpawns.stream()
                .map(
                    spawn -> new SettlementSpecs.SpawnSpec(
                        spawn.entity().toString(),
                        spawn.weight(),
                        spawn.minCount(),
                        spawn.maxCount()
                    )
                )
                .toList(),
            buildingChance,
            streetMarkers,
            hotspots
        );
    }
}
