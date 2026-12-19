package mod.azure.atomicdawn.worldgen.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public record LandmarkFoundation(
    BlockState state,
    int depth
) {

    public static final LandmarkFoundation NONE = new LandmarkFoundation(Blocks.STONE.defaultBlockState(), 0);

    public static final Codec<LandmarkFoundation> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            BlockState.CODEC.fieldOf("state").forGetter(LandmarkFoundation::state),
            Codec.intRange(0, 64).optionalFieldOf("depth", 12).forGetter(LandmarkFoundation::depth)
        ).apply(instance, LandmarkFoundation::new)
    );
}
