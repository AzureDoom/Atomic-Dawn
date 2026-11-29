package mod.azure.atomicdawn.worldgen.settlement.processor;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

public class OvergrowthProcessor implements StructureProcessor {

    public static final MapCodec<OvergrowthProcessor> CODEC = SettlementProcessorSettings.MAP_CODEC.xmap(
        OvergrowthProcessor::new,
        OvergrowthProcessor::settings
    );

    private final SettlementProcessorSettings settings;

    public OvergrowthProcessor(SettlementProcessorSettings settings) {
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
        var profile = settings.profile();
        if (profile.vegetationBlocks().isEmpty() || !settings.isFloorSpace(original, current)) {
            return current;
        }
        if (settings.roll(current.pos(), 30) >= profile.vegetation()) {
            return current;
        }
        return SettlementProcessorSettings.replace(
            current,
            SettlementProcessorSettings.pick(profile.vegetationBlocks(), settings.roll(current.pos(), 31))
        );
    }

    @Override
    public @NonNull MapCodec<OvergrowthProcessor> codec() {
        return CODEC;
    }
}
