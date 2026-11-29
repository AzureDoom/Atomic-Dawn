package mod.azure.atomicdawn.worldgen.settlement.structure;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.registry.ADStructureTypes;
import mod.azure.atomicdawn.worldgen.settlement.data.SettlementDefinitions;
import mod.azure.atomicdawn.worldgen.settlement.planning.CityDistrictPlanner;
import mod.azure.atomicdawn.worldgen.settlement.planning.CityLayout;
import mod.azure.atomicdawn.worldgen.settlement.planning.PlanResult;
import mod.azure.atomicdawn.worldgen.settlement.planning.RejectReason;

public class CityDistrictStructure extends Structure {

    public static final MapCodec<CityDistrictStructure> CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            settingsCodec(instance),
            Identifier.CODEC.fieldOf("city").forGetter(CityDistrictStructure::cityId)
        ).apply(instance, CityDistrictStructure::new)
    );

    private final Identifier cityId;

    public CityDistrictStructure(StructureSettings settings, Identifier cityId) {
        super(settings);
        this.cityId = cityId;
    }

    public Identifier cityId() {
        return cityId;
    }

    @Override
    protected @NotNull Optional<GenerationStub> findGenerationPoint(@NotNull GenerationContext context) {
        if (!AtomicDawn.CONFIG.server.world.settlements.SETTLEMENTS_ENABLED) {
            return Optional.empty();
        }
        var snapshot = SettlementDefinitions.get(context.registryAccess());
        var spec = snapshot.city(cityId.toString());
        var definition = snapshot.cityDefinition(cityId.toString());
        if (spec == null || definition == null) {
            SettlementPieceData.warnOnce(
                "city:" + cityId,
                "City {} is missing or disabled; its districts will not generate",
                cityId
            );
            return Optional.empty();
        }
        var chunk = context.chunkPos();
        var chunkX = SectionPos.blockToSectionCoord(chunk.getMinBlockX());
        var chunkZ = SectionPos.blockToSectionCoord(chunk.getMinBlockZ());
        var districtChunks = spec.districtChunks();
        if (Math.floorMod(chunkX, districtChunks) != 0 || Math.floorMod(chunkZ, districtChunks) != 0) {
            SettlementPieceData.warnOnce(
                "city-grid:" + cityId,
                "City {} expects its structure set to use spacing {} and separation {}; districts skipped",
                cityId,
                districtChunks,
                districtChunks - 1
            );
            return Optional.empty();
        }
        var cellX = Math.floorDiv(chunkX, districtChunks);
        var cellZ = Math.floorDiv(chunkZ, districtChunks);
        var city = CityLayout.at(context.seed(), spec, cellX, cellZ);
        if (city == null) {
            return Optional.empty();
        }
        var started = System.nanoTime();
        var view = SettlementGeneration.view(context);
        var terrain = SettlementGeneration.sampler(view, definition.biomes());
        var validation = CityLayout.validate(city, spec, terrain);
        if (!validation.valid()) {
            var rejected = PlanResult.rejected(validation.reason(), validation.detail());
            SettlementMetrics.record(rejected.reason(), System.nanoTime() - started, 0);
            log(city, cellX, cellZ, rejected);
            return Optional.empty();
        }
        var planned = validation.city();
        if (!planned.contains(cellX, cellZ)) {
            return Optional.empty();
        }
        var typeId = CityLayout.districtType(planned, spec, cellX, cellZ);
        var type = snapshot.type(typeId);
        if (type == null) {
            var rejected = PlanResult.rejected(RejectReason.INVALID_DEFINITION, "district type " + typeId);
            SettlementMetrics.record(rejected.reason(), System.nanoTime() - started, 0);
            log(city, cellX, cellZ, rejected);
            return Optional.empty();
        }
        var centerX = CityLayout.cellCenterBlock(cellX, spec);
        var centerZ = CityLayout.cellCenterBlock(cellZ, spec);
        var centerBiome = view.biome(centerX, validation.baseY() + 1, centerZ);
        var result = CityDistrictPlanner.plan(
            new CityDistrictPlanner.Request(
                spec,
                planned,
                cellX,
                cellZ,
                validation.baseY(),
                type,
                snapshot.styles(),
                snapshot.buildingsFor(type, context.structureTemplateManager()),
                snapshot.occupations(),
                SettlementGeneration.styleEligible(snapshot, centerBiome),
                terrain
            )
        );
        var plan = result.plan();
        SettlementMetrics.record(
            result.reason(),
            System.nanoTime() - started,
            plan == null ? 0 : SettlementPieces.count(plan)
        );
        log(city, cellX, cellZ, result);
        if (plan == null) {
            return Optional.empty();
        }
        return Optional.of(
            new GenerationStub(
                new BlockPos(centerX, validation.baseY(), centerZ),
                builder -> SettlementPieces.add(builder, plan, snapshot)
            )
        );
    }

    private void log(CityLayout.City city, int cellX, int cellZ, PlanResult result) {
        if (!AtomicDawn.CONFIG.server.world.settlements.SETTLEMENT_DEBUG_LOGGING) {
            return;
        }
        if (result.isAccepted()) {
            AtomicDawn.LOGGER.info(
                "[Atomic Dawn settlements] Accepted district {} of {} ({} buildings, hash {})",
                cellX + "," + cellZ,
                city.id(),
                result.plan().buildings().size(),
                Long.toHexString(result.plan().hash())
            );
        } else {
            AtomicDawn.LOGGER.info(
                "[Atomic Dawn settlements] Rejected district {} of {}: {} {}",
                cellX + "," + cellZ,
                city.id(),
                result.reason(),
                result.detail()
            );
        }
    }

    @Override
    public @NotNull StructureType<?> type() {
        return ADStructureTypes.CITY_DISTRICT.get();
    }
}
