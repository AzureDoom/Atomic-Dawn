package mod.azure.atomicdawn.worldgen.settlement.processor;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.Optional;
import java.util.Set;

import mod.azure.atomicdawn.helper.ADSerialization;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSeed;

@SuppressWarnings("OptionalUsedAsFieldOrParameterType")
public class ContainerLootProcessor implements StructureProcessor {

    private static final Set<String> CONTAINERS = Set.of(
        "minecraft:chest",
        "minecraft:trapped_chest",
        "minecraft:barrel"
    );

    public static final MapCodec<ContainerLootProcessor> CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            Codec.LONG.optionalFieldOf("seed", 0L).forGetter(processor -> processor.seed),
            Identifier.CODEC.optionalFieldOf("loot_table").forGetter(processor -> processor.fallback)
        ).apply(instance, ContainerLootProcessor::new)
    );

    private final long seed;

    private final Optional<Identifier> fallback;

    public ContainerLootProcessor(long seed, Optional<Identifier> fallback) {
        this.seed = seed;
        this.fallback = fallback;
    }

    @Override
    public @Nullable StructureTemplate.StructureBlockInfo processBlock(
        @NotNull LevelReader level,
        @NotNull BlockPos offset,
        @NotNull BlockPos pos,
        StructureTemplate.@NonNull StructureBlockInfo original,
        StructureTemplate.@NonNull StructureBlockInfo current,
        @NotNull StructurePlaceSettings placeSettings,
        @Nullable StructureTemplate template
    ) {
        var nbt = current.nbt();
        if (nbt == null || !CONTAINERS.contains(ADSerialization.getString(nbt, "id", ""))) {
            return current;
        }
        var table = ADSerialization.getString(nbt, "LootTable", "");
        if (table.isEmpty() && fallback.isEmpty()) {
            return current;
        }
        var copy = nbt.copy();
        if (table.isEmpty()) {
            copy.putString("LootTable", fallback.get().toString());
        }
        var world = current.pos();
        copy.putLong("LootTableSeed", SettlementSeed.hash(seed, world.getX(), world.getY(), world.getZ(), 40));
        return new StructureTemplate.StructureBlockInfo(world, current.state(), copy);
    }

    @Override
    public @NonNull MapCodec<ContainerLootProcessor> codec() {
        return CODEC;
    }
}
