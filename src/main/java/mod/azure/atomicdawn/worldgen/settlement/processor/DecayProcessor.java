package mod.azure.atomicdawn.worldgen.settlement.processor;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

public class DecayProcessor implements StructureProcessor {

    public static final MapCodec<DecayProcessor> CODEC = SettlementProcessorSettings.MAP_CODEC.xmap(
        DecayProcessor::new,
        DecayProcessor::settings
    );

    private final SettlementProcessorSettings settings;

    public DecayProcessor(SettlementProcessorSettings settings) {
        this.settings = settings;
    }

    public SettlementProcessorSettings settings() {
        return settings;
    }

    @Override
    public @Nullable StructureTemplate.StructureBlockInfo process(
        @NotNull LevelReader level,
        @NotNull BlockPos offset,
        @NotNull BlockPos pos,
        StructureTemplate.@NonNull StructureBlockInfo original,
        StructureTemplate.@NonNull StructureBlockInfo current,
        @NotNull StructurePlaceSettings placeSettings,
        @Nullable StructureTemplate template
    ) {
        if (settings.isProtected(current) || current.state().isAir()) {
            return current;
        }
        var profile = settings.profile();
        var state = current.state();
        var world = current.pos();
        if (state.is(SettlementProcessorSettings.WINDOWS) && settings.roll(world, 1) < profile.brokenWindows()) {
            return SettlementProcessorSettings.replace(current, Blocks.AIR.defaultBlockState());
        }
        if (
            original.pos().getY() >= settings.height() - 2 && state.is(SettlementProcessorSettings.ROOFING) && settings
                .clusterRoll(world, 2) < profile.missingRoof()
        ) {
            return SettlementProcessorSettings.replace(current, Blocks.AIR.defaultBlockState());
        }
        var replacements = profile.replacements();
        for (var i = 0; i < replacements.size(); i++) {
            var replacement = replacements.get(i);
            if (state.is(replacement.from()) && settings.roll(world, 10 + i) < replacement.chance()) {
                return SettlementProcessorSettings.replace(current, replacement.to());
            }
        }
        return current;
    }

    @Override
    public @NonNull MapCodec<DecayProcessor> codec() {
        return CODEC;
    }
}
