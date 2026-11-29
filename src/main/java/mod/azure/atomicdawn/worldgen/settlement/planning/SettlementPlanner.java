package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class SettlementPlanner {

    public static final int SURVEY_STEP = 16;

    private static final int HOTSPOT_ATTEMPTS = 12;

    private SettlementPlanner() {}

    public record Request(
        SettlementSeed seed,
        int centerX,
        int centerZ,
        SettlementSpecs.TypeSpec type,
        Map<String, SettlementSpecs.StyleSpec> styles,
        Map<String, SettlementSpecs.BuildingSpec> buildings,
        Map<String, SettlementSpecs.OccupationSpec> occupations,
        Predicate<String> styleEligible,
        TerrainSampler terrain,
        int maxReach,
        java.util.function.BooleanSupplier conflicts
    ) {

        public Request {
            styles = Map.copyOf(styles);
            buildings = Map.copyOf(buildings);
            occupations = Map.copyOf(occupations);
        }
    }

    public static PlanResult plan(Request request) {
        var type = request.type();
        var terrain = TerrainSampler.caching(request.terrain());
        var random = new PlanRandom(request.seed().value());
        var size = random.range(type.minSize(), type.maxSize());
        var half = size / 2;
        var styleOptions = new ArrayList<SettlementSpecs.Weighted>();
        for (var entry : type.styles()) {
            if (request.styles().containsKey(entry.id()) && request.styleEligible().test(entry.id())) {
                styleOptions.add(entry);
            }
        }
        var styleEntry = random.weighted(styleOptions, SettlementSpecs.Weighted::weight);
        if (styleEntry == null) {
            return PlanResult.rejected(RejectReason.NO_STYLE, type.id());
        }
        var style = request.styles().get(styleEntry.id());
        var limits = style.limits(type);
        var survey = survey(terrain, request.centerX(), request.centerZ(), half, limits);
        if (survey.rejection() != null) {
            return PlanResult.rejected(survey.rejection(), survey.detail());
        }
        if (request.conflicts().getAsBoolean()) {
            return PlanResult.rejected(RejectReason.CONFLICT, request.centerX() + "," + request.centerZ());
        }
        var network = new RoadPlanner(type, limits, terrain, random, request.centerX(), request.centerZ(), half).plan();
        if (network.network() == null) {
            return PlanResult.rejected(network.reason(), network.detail());
        }
        var roads = network.network().roads();
        var frontages = network.network().frontages();
        var allocator = new PlotAllocator(limits, style, request.buildings(), terrain, random, roads);
        for (var landmark : type.requiredLandmarks()) {
            if (!allocator.placeLandmark(landmark, frontages)) {
                return PlanResult.rejected(RejectReason.MISSING_LANDMARK, landmark);
            }
        }
        var target = Math.max(allocator.placed().size(), random.range(type.minBuildings(), type.maxBuildings()));
        allocator.fill(target, frontages);
        if (allocator.placed().size() < type.minBuildings()) {
            return PlanResult.rejected(
                RejectReason.TOO_FEW_BUILDINGS,
                allocator.placed().size() + "/" + type.minBuildings()
            );
        }
        var buildings = new ArrayList<BuildingPlan>();
        for (var building : allocator.placed()) {
            var spec = request.buildings().get(building.buildingId());
            buildings.add(building.withDecay(decay(random, style, spec), random.nextLong()));
        }
        var bounds = roads.getFirst().bounds();
        for (var road : roads) {
            bounds = bounds.union(road.bounds());
        }
        for (var building : buildings) {
            bounds = bounds.union(building.reserved());
        }
        bounds = bounds.inflate(2);
        var reach = request.maxReach();
        if (
            request.centerX() - bounds.minX() > reach || bounds.maxX() - request.centerX() > reach
                || request.centerZ() - bounds.minZ() > reach || bounds.maxZ() - request.centerZ() > reach
        ) {
            return PlanResult.rejected(RejectReason.REACH, bounds.toString());
        }
        var occupationEntry = random.weighted(style.occupations(), SettlementSpecs.Weighted::weight);
        var occupation = occupationEntry == null ? null : request.occupations().get(occupationEntry.id());
        var markers = markers(
            random,
            type,
            occupation,
            network.network(),
            buildings,
            request.buildings(),
            terrain,
            bounds
        );
        var plan = new SettlementPlan(
            request.seed().id(),
            SettlementNames.generate(request.seed().value()),
            type.id(),
            style.id(),
            request.seed().value(),
            SettlementPlan.GENERATION_VERSION,
            bounds,
            network.network().centerX(),
            network.network().centerY(),
            network.network().centerZ(),
            roads,
            buildings,
            markers,
            occupation == null ? "" : occupation.id()
        );
        var error = PlanValidator.validate(plan);
        if (error != null) {
            return PlanResult.rejected(RejectReason.INVALID_PLAN, error);
        }
        return PlanResult.accepted(plan);
    }

    public record Survey(
        double eligibleFraction,
        double waterFraction,
        int relief,
        int samples,
        RejectReason rejection,
        String detail
    ) {}

    public static Survey survey(
        TerrainSampler terrain,
        int centerX,
        int centerZ,
        int half,
        SettlementSpecs.TerrainLimits limits
    ) {
        var steps = Math.max(1, half / SURVEY_STEP);
        var side = steps * 2 + 1;
        var total = side * side;
        var order = new ArrayList<int[]>(total);
        var coarse = new boolean[side][side];
        for (var ix : coarseIndices(steps)) {
            for (var iz : coarseIndices(steps)) {
                if (!coarse[ix + steps][iz + steps]) {
                    coarse[ix + steps][iz + steps] = true;
                    order.add(new int[] { ix, iz });
                }
            }
        }
        for (var ix = -steps; ix <= steps; ix++) {
            for (var iz = -steps; iz <= steps; iz++) {
                if (!coarse[ix + steps][iz + steps]) {
                    order.add(new int[] { ix, iz });
                }
            }
        }
        var eligible = 0;
        var water = 0;
        var samples = 0;
        var min = Integer.MAX_VALUE;
        var max = Integer.MIN_VALUE;
        for (var point : order) {
            var x = centerX + Math.round(point[0] * (float) half / steps);
            var z = centerZ + Math.round(point[1] * (float) half / steps);
            var sample = terrain.sample(x, z);
            samples++;
            if (sample.eligible()) {
                eligible++;
            }
            if (sample.water()) {
                water++;
            } else {
                min = Math.min(min, sample.height());
                max = Math.max(max, sample.height());
            }
            var remaining = total - samples;
            if ((eligible + remaining) / (double) total < limits.minEligibleBiomeFraction()) {
                return result(eligible, water, min, max, samples, total, RejectReason.BIOME_COVERAGE);
            }
            if (water / (double) total > limits.maxWaterFraction()) {
                return result(eligible, water, min, max, samples, total, RejectReason.WATER);
            }
            if (max >= min && max - min > limits.maxRelief()) {
                return result(eligible, water, min, max, samples, total, RejectReason.RELIEF);
            }
        }
        return result(eligible, water, min, max, samples, total, null);
    }

    private static int[] coarseIndices(int steps) {
        var half = steps / 2;
        return new int[] { -steps, -half, 0, half, steps };
    }

    private static Survey result(
        int eligible,
        int water,
        int min,
        int max,
        int samples,
        int total,
        RejectReason reason
    ) {
        var relief = max < min ? 0 : max - min;
        var eligibleFraction = eligible / (double) total;
        var waterFraction = water / (double) total;
        var detail = reason == null
            ? ""
            : switch (reason) {
                case BIOME_COVERAGE -> format(eligibleFraction) + " after " + samples + "/" + total + " samples";
                case WATER -> format(waterFraction) + " after " + samples + "/" + total + " samples";
                default -> relief + " after " + samples + "/" + total + " samples";
            };
        return new Survey(eligibleFraction, waterFraction, relief, samples, reason, detail);
    }

    static String decay(PlanRandom random, SettlementSpecs.StyleSpec style, SettlementSpecs.BuildingSpec spec) {
        var options = new ArrayList<SettlementSpecs.Weighted>();
        for (var entry : style.decays()) {
            if (spec == null || spec.allowedDecay().isEmpty() || spec.allowedDecay().contains(entry.id())) {
                options.add(entry);
            }
        }
        var chosen = random.weighted(options, SettlementSpecs.Weighted::weight);
        return chosen == null ? "" : chosen.id();
    }

    static List<MarkerPlan> markers(
        PlanRandom random,
        SettlementSpecs.TypeSpec type,
        SettlementSpecs.OccupationSpec occupation,
        RoadPlanner.Network network,
        List<BuildingPlan> buildings,
        Map<String, SettlementSpecs.BuildingSpec> specs,
        TerrainSampler terrain,
        Bounds bounds
    ) {
        var markers = spawnMarkers(random, type, occupation, network, buildings, specs);
        var workshops = 0;
        for (var building : buildings) {
            var spec = specs.get(building.buildingId());
            var outside = building.pathLength() + 1;
            var x = building.entranceX() + building.facing().dx() * Math.max(1, outside - 1);
            var z = building.entranceZ() + building.facing().dz() * Math.max(1, outside - 1);
            markers.add(
                new MarkerPlan(
                    0,
                    MarkerPlan.Kind.LANDMARK,
                    x,
                    building.y() + 1,
                    z,
                    building.category(),
                    0,
                    building.index()
                )
            );
            if (spec != null && spec.workshop() && workshops < type.maxWorkshops()) {
                workshops++;
                markers.add(
                    new MarkerPlan(
                        0,
                        MarkerPlan.Kind.WORKSHOP,
                        x,
                        building.y() + 1,
                        z,
                        building.buildingId(),
                        0,
                        building.index()
                    )
                );
            }
        }
        if (occupation != null) {
            hotspots(random, occupation.hotspots(), network, buildings, terrain, bounds, markers);
        }
        var numbered = new ArrayList<MarkerPlan>(markers.size());
        for (var marker : markers) {
            numbered.add(marker.withId(numbered.size()));
        }
        return numbered;
    }

    private static void hotspots(
        PlanRandom random,
        int count,
        RoadPlanner.Network network,
        List<BuildingPlan> buildings,
        TerrainSampler terrain,
        Bounds bounds,
        List<MarkerPlan> markers
    ) {
        var placed = new ArrayList<Bounds>();
        for (var i = 0; i < count; i++) {
            for (var attempt = 0; attempt < HOTSPOT_ATTEMPTS; attempt++) {
                var x = random.range(bounds.minX() + 4, bounds.maxX() - 4);
                var z = random.range(bounds.minZ() + 4, bounds.maxZ() - 4);
                var area = new Bounds(x - 2, z - 2, x + 2, z + 2);
                if (blocked(area, network.roads(), buildings, placed)) {
                    continue;
                }
                var sample = terrain.sample(x, z);
                if (sample.water()) {
                    continue;
                }
                placed.add(area);
                markers.add(new MarkerPlan(0, MarkerPlan.Kind.HOTSPOT, x, sample.height() + 1, z, "", 0, -1));
                break;
            }
        }
    }

    private static boolean blocked(
        Bounds area,
        List<RoadPlan> roads,
        List<BuildingPlan> buildings,
        List<Bounds> placed
    ) {
        for (var road : roads) {
            if (area.intersects(road.bounds().inflate(1))) {
                return true;
            }
        }
        for (var building : buildings) {
            if (area.intersects(building.reserved().inflate(1))) {
                return true;
            }
        }
        for (var other : placed) {
            if (area.intersects(other.inflate(4))) {
                return true;
            }
        }
        return false;
    }

    private static List<MarkerPlan> spawnMarkers(
        PlanRandom random,
        SettlementSpecs.TypeSpec type,
        SettlementSpecs.OccupationSpec occupation,
        RoadPlanner.Network network,
        List<BuildingPlan> buildings,
        Map<String, SettlementSpecs.BuildingSpec> specs
    ) {
        var markers = new ArrayList<MarkerPlan>();
        markers.add(
            new MarkerPlan(
                0,
                MarkerPlan.Kind.DISCOVERY,
                network.centerX(),
                network.centerY() + 1,
                network.centerZ(),
                "",
                0,
                -1
            )
        );
        if (occupation == null || occupation.spawns().isEmpty()) {
            return new ArrayList<>(markers);
        }
        for (var building : buildings) {
            var spec = specs.get(building.buildingId());
            if (spec == null || !spec.spawnMarkers() || !random.chance(occupation.buildingChance())) {
                continue;
            }
            var spawn = random.weighted(occupation.spawns(), SettlementSpecs.SpawnSpec::weight);
            if (spawn == null) {
                continue;
            }
            var inward = building.facing().opposite();
            var depth = Math.min(2, Math.max(1, Math.min(building.bounds().width(), building.bounds().depth()) / 2));
            markers.add(
                new MarkerPlan(
                    markers.size(),
                    MarkerPlan.Kind.SPAWN,
                    building.entranceX() + inward.dx() * depth,
                    building.y() + 1,
                    building.entranceZ() + inward.dz() * depth,
                    spawn.entity(),
                    random.range(spawn.minCount(), spawn.maxCount()),
                    building.index()
                )
            );
        }
        var streets = new ArrayList<RoadPlan>();
        for (var road : network.roads()) {
            if (road.kind() != RoadPlan.Kind.INTERSECTION) {
                streets.add(road);
            }
        }
        for (var i = 0; i < occupation.streetMarkers() && !streets.isEmpty(); i++) {
            var road = streets.get(random.nextInt(streets.size()));
            var spawn = random.weighted(occupation.spawns(), SettlementSpecs.SpawnSpec::weight);
            if (spawn == null) {
                break;
            }
            markers.add(
                new MarkerPlan(
                    markers.size(),
                    MarkerPlan.Kind.SPAWN,
                    road.bounds().centerX(),
                    road.y() + 1,
                    road.bounds().centerZ(),
                    spawn.entity(),
                    random.range(spawn.minCount(), spawn.maxCount()),
                    -1
                )
            );
        }
        var budget = type.maxPopulation();
        var capped = new ArrayList<MarkerPlan>();
        for (var marker : markers) {
            if (marker.kind() != MarkerPlan.Kind.SPAWN) {
                capped.add(marker);
                continue;
            }
            var count = Math.min(marker.count(), budget);
            budget -= count;
            if (count > 0) {
                capped.add(marker.withCount(count));
            }
        }
        return new ArrayList<>(capped);
    }

    private static String format(double value) {
        return String.format(java.util.Locale.ROOT, "%.2f", value);
    }
}
