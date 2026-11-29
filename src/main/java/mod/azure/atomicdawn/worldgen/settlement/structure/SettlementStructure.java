package mod.azure.atomicdawn.worldgen.settlement.structure;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.registry.ADStructureTypes;
import mod.azure.atomicdawn.worldgen.settlement.data.SettlementDefinitions;
import mod.azure.atomicdawn.worldgen.settlement.planning.PlanResult;
import mod.azure.atomicdawn.worldgen.settlement.planning.RejectReason;

public class SettlementStructure extends Structure {

    public static final TagKey<Structure> SETTLEMENTS = TagKey.create(
        Registries.STRUCTURE,
        AtomicDawn.id("settlements")
    );

    public static final MapCodec<SettlementStructure> CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            settingsCodec(instance),
            Identifier.CODEC.fieldOf("settlement_type").forGetter(SettlementStructure::typeId)
        ).apply(instance, SettlementStructure::new)
    );

    private final Identifier typeId;

    public SettlementStructure(StructureSettings settings, Identifier typeId) {
        super(settings);
        this.typeId = typeId;
    }

    public Identifier typeId() {
        return typeId;
    }

    @Override
    protected @NotNull Optional<GenerationStub> findGenerationPoint(@NotNull GenerationContext context) {
        var started = System.nanoTime();
        var chunk = context.chunkPos();
        var result = SettlementGeneration.plan(
            SettlementGeneration.view(context),
            context.registryAccess(),
            context.structureTemplateManager(),
            context.seed(),
            chunk.getMiddleBlockX(),
            chunk.getMiddleBlockZ(),
            typeId,
            true
        );
        var plan = result.plan();
        SettlementMetrics.record(
            result.reason(),
            System.nanoTime() - started,
            plan == null ? 0 : SettlementPieces.count(plan)
        );
        if (AtomicDawn.CONFIG.server.world.settlements.SETTLEMENT_DEBUG_LOGGING) {
            log(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ(), result);
        }
        if (plan == null) {
            return Optional.empty();
        }
        var snapshot = SettlementDefinitions.get(context.registryAccess());
        return Optional.of(
            new GenerationStub(
                new BlockPos(plan.centerX(), plan.centerY(), plan.centerZ()),
                builder -> SettlementPieces.add(builder, plan, snapshot)
            )
        );
    }

    private void log(int x, int z, PlanResult result) {
        if (result.isAccepted()) {
            AtomicDawn.LOGGER.info(
                "[Atomic Dawn settlements] Accepted {} at {},{} ({} buildings, hash {})",
                result.plan().id(),
                x,
                z,
                result.plan().buildings().size(),
                Long.toHexString(result.plan().hash())
            );
        } else if (result.reason() != RejectReason.DISABLED) {
            AtomicDawn.LOGGER.info(
                "[Atomic Dawn settlements] Rejected {} at {},{}: {} {}",
                typeId,
                x,
                z,
                result.reason(),
                result.detail()
            );
        }
    }

    @Override
    public @NotNull StructureType<?> type() {
        return ADStructureTypes.SETTLEMENT.get();
    }
}
