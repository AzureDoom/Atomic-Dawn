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

public class RubbleProcessor implements StructureProcessor {

    public static final MapCodec<RubbleProcessor> CODEC = SettlementProcessorSettings.MAP_CODEC.xmap(
        RubbleProcessor::new,
        RubbleProcessor::settings
    );

    private final SettlementProcessorSettings settings;

    public RubbleProcessor(SettlementProcessorSettings settings) {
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
        if (profile.rubbleBlocks().isEmpty() || !settings.isFloorSpace(original, current)) {
            return current;
        }
        if (settings.roll(current.pos(), 20) >= profile.rubble()) {
            return current;
        }
        return SettlementProcessorSettings.replace(
            current,
            SettlementProcessorSettings.pick(profile.rubbleBlocks(), settings.roll(current.pos(), 21))
        );
    }

    @Override
    public @NonNull MapCodec<RubbleProcessor> codec() {
        return CODEC;
    }
}
