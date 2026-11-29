package mod.azure.atomicdawn.worldgen.settlement.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public record RoadPalette(
    BlockState surface,
    List<BlockState> cracks,
    float crackChance,
    BlockState centerLine,
    BlockState shoulder,
    BlockState foundation,
    BlockState step,
    List<BlockState> debris,
    float debrisChance
) {

    public static final RoadPalette DEFAULT = new RoadPalette(
        Blocks.CONCRETE.gray().defaultBlockState(),
        List.of(
            Blocks.ANDESITE.defaultBlockState(),
            Blocks.GRAVEL.defaultBlockState(),
            Blocks.COBBLESTONE.defaultBlockState(),
            Blocks.COARSE_DIRT.defaultBlockState()
        ),
        0.12F,
        Blocks.CONCRETE.yellow().defaultBlockState(),
        Blocks.CONCRETE.lightGray().defaultBlockState(),
        Blocks.COBBLESTONE.defaultBlockState(),
        Blocks.SMOOTH_STONE_SLAB.defaultBlockState(),
        List.of(),
        0F
    );

    public static final Codec<RoadPalette> CODEC = RecordCodecBuilder.create(
        instance -> instance.group(
            BlockState.CODEC.optionalFieldOf("surface", DEFAULT.surface()).forGetter(RoadPalette::surface),
            BlockState.CODEC.listOf().optionalFieldOf("cracks", DEFAULT.cracks()).forGetter(RoadPalette::cracks),
            Codec.floatRange(0F, 1F)
                .optionalFieldOf("crack_chance", DEFAULT.crackChance())
                .forGetter(RoadPalette::crackChance),
            BlockState.CODEC.optionalFieldOf("center_line", DEFAULT.centerLine()).forGetter(RoadPalette::centerLine),
            BlockState.CODEC.optionalFieldOf("shoulder", DEFAULT.shoulder()).forGetter(RoadPalette::shoulder),
            BlockState.CODEC.optionalFieldOf("foundation", DEFAULT.foundation()).forGetter(RoadPalette::foundation),
            BlockState.CODEC.optionalFieldOf("step", DEFAULT.step()).forGetter(RoadPalette::step),
            BlockState.CODEC.listOf().optionalFieldOf("debris", List.of()).forGetter(RoadPalette::debris),
            Codec.floatRange(0F, 1F).optionalFieldOf("debris_chance", 0F).forGetter(RoadPalette::debrisChance)
        ).apply(instance, RoadPalette::new)
    );

    public RoadPalette {
        cracks = List.copyOf(cracks);
        debris = List.copyOf(debris);
    }
}
