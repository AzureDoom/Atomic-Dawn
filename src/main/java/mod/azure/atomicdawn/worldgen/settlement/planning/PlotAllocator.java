package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class PlotAllocator {

    private static final int PICK_ATTEMPTS = 3;

    private static final int CURSOR_STEP = 3;

    private static final int LANDMARK_STEP = 2;

    private static final int GAP_JITTER = 6;

    private final SettlementSpecs.TerrainLimits limits;

    private final SettlementSpecs.StyleSpec style;

    private final Map<String, SettlementSpecs.BuildingSpec> buildings;

    private final TerrainSampler terrain;

    private final PlanRandom random;

    private final List<RoadPlan> roads;

    private final List<BuildingPlan> placed = new ArrayList<>();

    private final Map<String, Integer> usage = new HashMap<>();

    private final Bounds limit;

    PlotAllocator(
        SettlementSpecs.TerrainLimits limits,
        SettlementSpecs.StyleSpec style,
        Map<String, SettlementSpecs.BuildingSpec> buildings,
        TerrainSampler terrain,
        PlanRandom random,
        List<RoadPlan> roads
    ) {
        this(limits, style, buildings, terrain, random, roads, null);
    }

    PlotAllocator(
        SettlementSpecs.TerrainLimits limits,
        SettlementSpecs.StyleSpec style,
        Map<String, SettlementSpecs.BuildingSpec> buildings,
        TerrainSampler terrain,
        PlanRandom random,
        List<RoadPlan> roads,
        Bounds limit
    ) {
        this.limits = limits;
        this.style = style;
        this.buildings = buildings;
        this.terrain = terrain;
        this.random = random;
        this.roads = roads;
        this.limit = limit;
    }

    List<BuildingPlan> placed() {
        return placed;
    }

    boolean placeLandmark(String category, List<RoadPlanner.Frontage> frontages) {
        for (var frontage : frontages) {
            for (var along = frontage.from(); along <= frontage.to(); along += LANDMARK_STEP) {
                for (var attempt = 0; attempt < PICK_ATTEMPTS; attempt++) {
                    var spec = pick(category);
                    if (spec == null) {
                        return false;
                    }
                    var plan = tryPlace(frontage, along, spec);
                    if (plan != null) {
                        commit(plan);
                        return true;
                    }
                }
            }
        }
        return false;
    }

    void fill(int target, List<RoadPlanner.Frontage> frontages) {
        var cursors = new int[frontages.size()];
        for (var i = 0; i < cursors.length; i++) {
            var frontage = frontages.get(i);
            cursors[i] = frontage.from() + random.nextInt(Math.max(1, (frontage.to() - frontage.from()) / 4));
        }
        var progress = true;
        while (placed.size() < target && progress) {
            progress = false;
            for (var i = 0; i < frontages.size() && placed.size() < target; i++) {
                var frontage = frontages.get(i);
                while (cursors[i] <= frontage.to()) {
                    BuildingPlan plan = null;
                    SettlementSpecs.BuildingSpec chosen = null;
                    for (var attempt = 0; attempt < PICK_ATTEMPTS && plan == null; attempt++) {
                        chosen = pick(null);
                        if (chosen == null) {
                            return;
                        }
                        plan = tryPlace(frontage, cursors[i], chosen);
                    }
                    if (plan != null) {
                        commit(plan);
                        var far = frontage.axis() == RoadPlan.Axis.X ? plan.bounds().maxX() : plan.bounds().maxZ();
                        cursors[i] = far + Math.max(1, chosen.clearance()) + 1 + random.nextInt(GAP_JITTER);
                        progress = true;
                        break;
                    }
                    cursors[i] += CURSOR_STEP;
                }
            }
        }
    }

    void fillGaps(int target, List<RoadPlanner.Frontage> frontages) {
        var candidates = style.buildings()
            .stream()
            .map(entry -> buildings.get(entry.id()))
            .filter(java.util.Objects::nonNull)
            .filter(spec -> !spec.category().equals("lot") && !spec.category().equals("plaza"))
            .sorted(
                java.util.Comparator.comparingInt((SettlementSpecs.BuildingSpec spec) -> spec.sizeX() * spec.sizeZ())
                    .thenComparing(SettlementSpecs.BuildingSpec::id)
            )
            .toList();
        for (var frontage : frontages) {
            for (var along = frontage.from(); along <= frontage.to() && placed.size() < target; along++) {
                for (var spec : candidates) {
                    var plan = tryPlace(frontage, along, spec);
                    if (plan != null) {
                        commit(plan);
                        break;
                    }
                }
            }
            if (placed.size() >= target) {
                return;
            }
        }
    }

    private void commit(BuildingPlan plan) {
        placed.add(plan);
        usage.merge(plan.buildingId(), 1, Integer::sum);
    }

    private SettlementSpecs.BuildingSpec pick(String category) {
        var options = new ArrayList<SettlementSpecs.Weighted>();
        for (var entry : style.buildings()) {
            var spec = buildings.get(entry.id());
            if (spec == null || (category != null && !category.equals(spec.category()))) {
                continue;
            }
            if (spec.maxPerSettlement() > 0 && usage.getOrDefault(spec.id(), 0) >= spec.maxPerSettlement()) {
                continue;
            }
            options.add(entry);
        }
        var chosen = random.weighted(options, SettlementSpecs.Weighted::weight);
        return chosen == null ? null : buildings.get(chosen.id());
    }

    BuildingPlan tryPlace(RoadPlanner.Frontage frontage, int along, SettlementSpecs.BuildingSpec spec) {
        var degrees = PlanRotation.degreesBetween(spec.entrance(), frontage.facing());
        if (!spec.rotations().contains(degrees)) {
            return null;
        }
        if (spec.maxPerSettlement() > 0 && usage.getOrDefault(spec.id(), 0) >= spec.maxPerSettlement()) {
            return null;
        }
        var sizeX = PlanRotation.rotatedSizeX(spec.sizeX(), spec.sizeZ(), degrees);
        var sizeZ = PlanRotation.rotatedSizeZ(spec.sizeX(), spec.sizeZ(), degrees);
        var alongX = frontage.axis() == RoadPlan.Axis.X;
        var width = alongX ? sizeX : sizeZ;
        var depth = alongX ? sizeZ : sizeX;
        if (along + width - 1 > frontage.to()) {
            return null;
        }
        var setback = Math.max(1, spec.clearance());
        var near = frontage.dir() < 0 ? frontage.edge() - 1 - setback : frontage.edge() + 1 + setback;
        var far = frontage.dir() < 0 ? near - depth + 1 : near + depth - 1;
        var footprint = alongX
            ? Bounds.of(along, near, along + width - 1, far)
            : Bounds.of(near, along, far, along + width - 1);
        var origin = PlanRotation.origin(footprint.minX(), footprint.minZ(), spec.sizeX(), spec.sizeZ(), degrees);
        var local = PlanRotation.localEntrance(spec.entrance(), spec.entranceOffset(), spec.sizeX(), spec.sizeZ());
        var entrance = PlanRotation.toWorld(local[0], local[1], origin[0], origin[1], degrees);
        if (!footprint.contains(entrance[0], entrance[1])) {
            return null;
        }
        var frontCoordinate = alongX ? entrance[1] : entrance[0];
        if (frontCoordinate != near) {
            return null;
        }
        var path = Bounds.of(
            entrance[0] + frontage.facing().dx(),
            entrance[1] + frontage.facing().dz(),
            entrance[0] + frontage.facing().dx() * setback,
            entrance[1] + frontage.facing().dz() * setback
        );
        if (limit != null && (!contains(limit, footprint) || !contains(limit, path))) {
            return null;
        }
        for (var road : roads) {
            if (footprint.intersects(road.bounds().inflate(1)) || path.intersects(road.bounds())) {
                return null;
            }
        }
        var padded = footprint.inflate(Math.max(1, spec.clearance()));
        var reserved = footprint.union(path);
        for (var other : placed) {
            if (
                reserved.intersects(other.reserved()) || padded.intersects(other.reserved()) || path.intersects(
                    other.bounds().inflate(1)
                )
            ) {
                return null;
            }
        }
        var roadY = frontage.roadY(along + width / 2);
        var total = 0L;
        var count = 0;
        var heights = new int[9];
        for (var ix = 0; ix < 3; ix++) {
            for (var iz = 0; iz < 3; iz++) {
                var x = footprint.minX() + (footprint.width() - 1) * ix / 2;
                var z = footprint.minZ() + (footprint.depth() - 1) * iz / 2;
                var sample = terrain.sample(x, z);
                if (sample.water()) {
                    return null;
                }
                heights[count++] = sample.height();
                total += sample.height();
            }
        }
        var floor = RoadPlanner.clamp(Math.round(total / (float) count), roadY, roadY + 1);
        for (var height : heights) {
            if (Math.abs(height - floor) > limits.maxCutFill()) {
                return null;
            }
        }
        return new BuildingPlan(
            placed.size(),
            spec.id(),
            spec.template(),
            spec.category(),
            origin[0],
            floor,
            origin[1],
            degrees,
            footprint,
            spec.sizeX(),
            spec.sizeY(),
            spec.sizeZ(),
            frontage.facing(),
            entrance[0],
            entrance[1],
            setback,
            spec.foundationDepth(),
            "",
            0L
        );
    }

    private static boolean contains(Bounds outer, Bounds inner) {
        return inner.minX() >= outer.minX() && inner.maxX() <= outer.maxX() && inner.minZ() >= outer.minZ() && inner
            .maxZ() <= outer.maxZ();
    }
}
