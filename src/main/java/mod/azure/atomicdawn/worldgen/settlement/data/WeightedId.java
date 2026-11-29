package mod.azure.atomicdawn.worldgen.settlement.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ExtraCodecs;

import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSpecs;

public record WeightedId(
    Identifier id,
    int weight
) {

    public static final Codec<WeightedId> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            Identifier.CODEC.fieldOf("id").forGetter(WeightedId::id),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("weight", 1).forGetter(WeightedId::weight)
        ).apply(instance, WeightedId::new)
    );

    public SettlementSpecs.Weighted spec() {
        return new SettlementSpecs.Weighted(id.toString(), weight);
    }
}
