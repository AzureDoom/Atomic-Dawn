package mod.azure.atomicdawn.worldgen.settlement.structure;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.worldgen.settlement.data.SettlementDefinitions;
import mod.azure.atomicdawn.worldgen.settlement.planning.CityLayout;
import mod.azure.atomicdawn.worldgen.settlement.planning.PlanResult;
import mod.azure.atomicdawn.worldgen.settlement.planning.RejectReason;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementOverlapResolver;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementPlanner;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSeed;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSpecs;
import mod.azure.atomicdawn.worldgen.settlement.planning.TerrainSampler;

public final class SettlementGeneration {

    public static final int MAX_REACH = 7 * 16;

    private SettlementGeneration() {}

    public interface WorldView {

        int surface(int x, int z);

        int floor(int x, int z);

        Holder<Biome> biome(int x, int y, int z);
    }

    public static WorldView view(Structure.GenerationContext context) {
        return new WorldView() {

            @Override
            public int surface(int x, int z) {
                return ADWorldgenUtil.firstFreeHeight(context, x, z, Heightmap.Types.WORLD_SURFACE_WG);
            }

            @Override
            public int floor(int x, int z) {
                return ADWorldgenUtil.firstFreeHeight(context, x, z, Heightmap.Types.OCEAN_FLOOR_WG);
            }

            @Override
            public Holder<Biome> biome(int x, int y, int z) {
                return ADWorldgenUtil.noiseBiome(context, x, y, z);
            }
        };
    }

    public static WorldView view(ServerLevel level) {
        return new WorldView() {

            @Override
            public int surface(int x, int z) {
                return ADWorldgenUtil.generatorHeight(level, x, z, Heightmap.Types.WORLD_SURFACE_WG);
            }

            @Override
            public int floor(int x, int z) {
                return ADWorldgenUtil.generatorHeight(level, x, z, Heightmap.Types.OCEAN_FLOOR_WG);
            }

            @Override
            public Holder<Biome> biome(int x, int y, int z) {
                return ADWorldgenUtil.uncachedNoiseBiome(level, x, y, z);
            }
        };
    }

    public static PlanResult plan(
        WorldView view,
        HolderGetter.Provider access,
        StructureTemplateManager templates,
        long worldSeed,
        int centerX,
        int centerZ,
        Identifier typeId,
        boolean resolveConflicts
    ) {
        if (!AtomicDawn.CONFIG.server.world.settlements.SETTLEMENTS_ENABLED) {
            return PlanResult.rejected(RejectReason.DISABLED, "");
        }
        var snapshot = SettlementDefinitions.get(access);
        var type = snapshot.type(typeId.toString());
        var definition = snapshot.typeDefinition(typeId.toString());
        if (type == null || definition == null) {
            return PlanResult.rejected(RejectReason.INVALID_DEFINITION, "unknown or disabled type " + typeId);
        }
        var terrain = sampler(view, definition.biomes());
        var center = terrain.sample(centerX, centerZ);
        if (center.water() || !center.eligible()) {
            return PlanResult.rejected(RejectReason.CENTER_INELIGIBLE, centerX + "," + centerZ);
        }
        var chunkX = SectionPos.blockToSectionCoord(centerX);
        var chunkZ = SectionPos.blockToSectionCoord(centerZ);
        var centerBiome = view.biome(centerX, center.height() + 1, centerZ);
        var request = new SettlementPlanner.Request(
            new SettlementSeed(worldSeed, chunkX, chunkZ, type.id()),
            centerX,
            centerZ,
            type,
            snapshot.styles(),
            snapshot.buildingsFor(type, templates),
            snapshot.occupations(),
            styleEligible(snapshot, centerBiome),
            terrain,
            MAX_REACH,
            () -> resolveConflicts && conflicts(view, access, snapshot, worldSeed, centerX, centerZ, type)
        );
        return SettlementPlanner.plan(request);
    }

    public static TerrainSampler sampler(WorldView view, TagKey<Biome> biomes) {
        return (x, z) -> {
            var surface = view.surface(x, z);
            var floor = view.floor(x, z);
            var water = surface > floor;
            var eligible = view.biome(x, surface, z).is(biomes);
            return new TerrainSampler.Sample((water ? floor : surface) - 1, water, eligible);
        };
    }

    public static Predicate<String> styleEligible(SettlementDefinitions.Snapshot snapshot, Holder<Biome> centerBiome) {
        return id -> {
            var style = snapshot.styleDefinition(id);
            return style != null && style.biomes().map(centerBiome::is).orElse(true);
        };
    }

    private static boolean conflicts(
        WorldView view,
        HolderGetter.Provider access,
        SettlementDefinitions.Snapshot snapshot,
        long worldSeed,
        int centerX,
        int centerZ,
        SettlementSpecs.TypeSpec type
    ) {
        var self = new SettlementOverlapResolver.Candidate(
            centerX,
            centerZ,
            type.envelope(),
            type.priority(),
            tieBreak(worldSeed, centerX, centerZ)
        );
        var neighbors = new ArrayList<SettlementOverlapResolver.Candidate>();
        Map<SettlementOverlapResolver.Candidate, BooleanSupplier> eligibility = new HashMap<>();
        Map<String, CityLayout.Validation> cityValidity = new HashMap<>();
        for (var family : snapshot.placementFamilies(access)) {
            if (family.city() != null) {
                cityCandidates(view, worldSeed, self, family, neighbors, eligibility, cityValidity);
                continue;
            }
            var reach = self.envelope() + family.envelope();
            var spacing = family.spread().spacing();
            var minRegionX = Math.floorDiv(SectionPos.blockToSectionCoord(centerX - reach), spacing);
            var maxRegionX = Math.floorDiv(SectionPos.blockToSectionCoord(centerX + reach), spacing);
            var minRegionZ = Math.floorDiv(SectionPos.blockToSectionCoord(centerZ - reach), spacing);
            var maxRegionZ = Math.floorDiv(SectionPos.blockToSectionCoord(centerZ + reach), spacing);
            for (var regionX = minRegionX; regionX <= maxRegionX; regionX++) {
                for (var regionZ = minRegionZ; regionZ <= maxRegionZ; regionZ++) {
                    var potential = family.spread()
                        .getPotentialStructureChunk(worldSeed, regionX * spacing, regionZ * spacing);
                    var x = potential.getMiddleBlockX();
                    var z = potential.getMiddleBlockZ();
                    var candidate = new SettlementOverlapResolver.Candidate(
                        x,
                        z,
                        family.envelope(),
                        family.priority(),
                        tieBreak(worldSeed, x, z)
                    );
                    if (!SettlementOverlapResolver.overlaps(self, candidate)) {
                        continue;
                    }
                    neighbors.add(candidate);
                    var structures = family.structures();
                    eligibility.put(candidate, () -> {
                        var y = view.surface(x, z);
                        var biome = view.biome(x, y, z);
                        return structures.stream().anyMatch(structure -> structure.value().biomes().contains(biome));
                    });
                }
            }
        }
        if (neighbors.isEmpty()) {
            return false;
        }
        return SettlementOverlapResolver.loses(
            self,
            neighbors,
            candidate -> eligibility.getOrDefault(candidate, () -> false).getAsBoolean()
        );
    }

    private static void cityCandidates(
        WorldView view,
        long worldSeed,
        SettlementOverlapResolver.Candidate self,
        SettlementDefinitions.Snapshot.PlacementFamily family,
        List<SettlementOverlapResolver.Candidate> neighbors,
        Map<SettlementOverlapResolver.Candidate, BooleanSupplier> eligibility,
        Map<String, CityLayout.Validation> cityValidity
    ) {
        var spec = family.city();
        var cellSize = spec.cellSize();
        var reach = self.envelope() + family.envelope();
        var minCellX = Math.floorDiv(self.x() - reach + cellSize / 2, cellSize);
        var maxCellX = Math.floorDiv(self.x() + reach + cellSize / 2, cellSize);
        var minCellZ = Math.floorDiv(self.z() - reach + cellSize / 2, cellSize);
        var maxCellZ = Math.floorDiv(self.z() + reach + cellSize / 2, cellSize);
        for (var cellX = minCellX; cellX <= maxCellX; cellX++) {
            for (var cellZ = minCellZ; cellZ <= maxCellZ; cellZ++) {
                var city = CityLayout.at(worldSeed, spec, cellX, cellZ);
                if (city == null) {
                    continue;
                }
                var x = CityLayout.cellCenterBlock(cellX, spec);
                var z = CityLayout.cellCenterBlock(cellZ, spec);
                var candidate = new SettlementOverlapResolver.Candidate(
                    x,
                    z,
                    family.envelope(),
                    family.priority(),
                    tieBreak(worldSeed, x, z)
                );
                if (!SettlementOverlapResolver.overlaps(self, candidate)) {
                    continue;
                }
                neighbors.add(candidate);
                var cell = CityLayout.key(cellX, cellZ);
                eligibility.put(candidate, () -> {
                    var validation = cityValidity.computeIfAbsent(
                        city.id(),
                        ignored -> CityLayout.validate(city, spec, sampler(view, family.cityBiomes()))
                    );
                    return validation.valid() && validation.city().cells().contains(cell);
                });
            }
        }
    }

    private static long tieBreak(long worldSeed, int x, int z) {
        return SettlementSeed.hash(
            worldSeed,
            SectionPos.blockToSectionCoord(x),
            0,
            SectionPos.blockToSectionCoord(z),
            70
        );
    }
}
