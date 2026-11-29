package mod.azure.atomicdawn.worldgen.settlement.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public record DecayProfile(
    float brokenWindows,
    float missingRoof,
    List<Replacement> replacements,
    float rubble,
    List<BlockState> rubbleBlocks,
    float vegetation,
    List<BlockState> vegetationBlocks
) {

    public static final DecayProfile NONE = new DecayProfile(0F, 0F, List.of(), 0F, List.of(), 0F, List.of());

    public record Replacement(
        Block from,
        BlockState to,
        float chance
    ) {

        public static final Codec<Replacement> CODEC = RecordCodecBuilder.create(
            instance -> instance.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("from").forGetter(Replacement::from),
                BlockState.CODEC.fieldOf("to").forGetter(Replacement::to),
                Codec.floatRange(0F, 1F).fieldOf("chance").forGetter(Replacement::chance)
            ).apply(instance, Replacement::new)
        );
    }

    public static final Codec<DecayProfile> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            Codec.floatRange(0F, 1F).optionalFieldOf("broken_windows", 0F).forGetter(DecayProfile::brokenWindows),
            Codec.floatRange(0F, 1F).optionalFieldOf("missing_roof", 0F).forGetter(DecayProfile::missingRoof),
            Replacement.CODEC.listOf()
                .optionalFieldOf("replacements", List.of())
                .forGetter(DecayProfile::replacements),
            Codec.floatRange(0F, 1F).optionalFieldOf("rubble", 0F).forGetter(DecayProfile::rubble),
            BlockState.CODEC.listOf().optionalFieldOf("rubble_blocks", List.of()).forGetter(DecayProfile::rubbleBlocks),
            Codec.floatRange(0F, 1F).optionalFieldOf("vegetation", 0F).forGetter(DecayProfile::vegetation),
            BlockState.CODEC.listOf()
                .optionalFieldOf("vegetation_blocks", List.of())
                .forGetter(DecayProfile::vegetationBlocks)
        ).apply(instance, DecayProfile::new)
    );

    public DecayProfile {
        replacements = List.copyOf(replacements);
        rubbleBlocks = List.copyOf(rubbleBlocks);
        vegetationBlocks = List.copyOf(vegetationBlocks);
    }

    public boolean isEmpty() {
        return brokenWindows <= 0F && missingRoof <= 0F && replacements.isEmpty() && (rubble <= 0F || rubbleBlocks
            .isEmpty()) && (vegetation <= 0F || vegetationBlocks.isEmpty());
    }
}
