package mod.azure.atomicdawn.worldgen.settlement.processor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.List;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.worldgen.settlement.data.DecayProfile;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSeed;

public record SettlementProcessorSettings(
    long seed,
    DecayProfile profile,
    int height,
    int entranceX,
    int entranceZ
) {

    public static final TagKey<Block> WINDOWS = TagKey.create(Registries.BLOCK, AtomicDawn.id("settlement/windows"));

    public static final TagKey<Block> ROOFING = TagKey.create(Registries.BLOCK, AtomicDawn.id("settlement/roofing"));

    public static final TagKey<Block> PROTECTED = TagKey.create(
        Registries.BLOCK,
        AtomicDawn.id("settlement/decay_protected")
    );

    public static final MapCodec<SettlementProcessorSettings> MAP_CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            Codec.LONG.optionalFieldOf("seed", 0L).forGetter(SettlementProcessorSettings::seed),
            DecayProfile.CODEC.fieldOf("profile").forGetter(SettlementProcessorSettings::profile),
            Codec.INT.optionalFieldOf("height", 0).forGetter(SettlementProcessorSettings::height),
            Codec.INT.optionalFieldOf("entrance_x", -100).forGetter(SettlementProcessorSettings::entranceX),
            Codec.INT.optionalFieldOf("entrance_z", -100).forGetter(SettlementProcessorSettings::entranceZ)
        ).apply(instance, SettlementProcessorSettings::new)
    );

    public double roll(BlockPos pos, int salt) {
        return SettlementSeed.unit(SettlementSeed.hash(seed, pos.getX(), pos.getY(), pos.getZ(), salt));
    }

    public double clusterRoll(BlockPos pos, int salt) {
        return SettlementSeed.unit(SettlementSeed.hash(seed, pos.getX() >> 1, pos.getY() >> 1, pos.getZ() >> 1, salt));
    }

    public boolean isProtected(StructureTemplate.StructureBlockInfo current) {
        var state = current.state();
        return current.nbt() != null || state.is(PROTECTED) || state.is(Blocks.STRUCTURE_BLOCK) || state.is(
            Blocks.JIGSAW
        );
    }

    public boolean nearEntrance(BlockPos local) {
        return Math.abs(local.getX() - entranceX) <= 1 && Math.abs(local.getZ() - entranceZ) <= 2;
    }

    public boolean isFloorSpace(
        StructureTemplate.StructureBlockInfo original,
        StructureTemplate.StructureBlockInfo current
    ) {
        return original.pos().getY() == 1 && current.state().isAir() && !nearEntrance(original.pos());
    }

    public static StructureTemplate.StructureBlockInfo replace(
        StructureTemplate.StructureBlockInfo current,
        BlockState state
    ) {
        return new StructureTemplate.StructureBlockInfo(current.pos(), state, null);
    }

    public static BlockState pick(List<BlockState> states, double roll) {
        return states.get(Math.min(states.size() - 1, (int) (roll * states.size())));
    }
}
