package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public final class CityDistrictPlanner {

    private CityDistrictPlanner() {}

    public record Request(
        SettlementSpecs.CitySpec spec,
        CityLayout.City city,
        int cellX,
        int cellZ,
        int baseY,
        SettlementSpecs.TypeSpec type,
        Map<String, SettlementSpecs.StyleSpec> styles,
        Map<String, SettlementSpecs.BuildingSpec> buildings,
        Map<String, SettlementSpecs.OccupationSpec> occupations,
        Predicate<String> styleEligible,
        TerrainSampler terrain
    ) {

        public Request {
            styles = Map.copyOf(styles);
            buildings = Map.copyOf(buildings);
            occupations = Map.copyOf(occupations);
        }
    }

    private record Span(
        int from,
        int to,
        boolean intersection
    ) {}

    public static PlanResult plan(Request request) {
        var spec = request.spec();
        var city = request.city();
        var type = request.type();
        var terrain = TerrainSampler.caching(request.terrain());
        var random = new PlanRandom(SettlementSeed.hash(city.seed(), request.cellX(), 0, request.cellZ(), 6));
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
        var x0 = CityLayout.cellMinBlock(request.cellX(), spec);
        var z0 = CityLayout.cellMinBlock(request.cellZ(), spec);
        var size = spec.cellSize();
        var halfWidth = Math.max(1, spec.roadWidth() / 2);
        var offsets = new ArrayList<Integer>();
        for (var offset = spec.streetSpacing() / 2; offset < size; offset += spec.streetSpacing()) {
            offsets.add(offset);
        }
        if (offsets.isEmpty()) {
            return PlanResult.rejected(RejectReason.INVALID_DEFINITION, "street_spacing larger than district");
        }
        var west = city.contains(request.cellX() - 1, request.cellZ());
        var east = city.contains(request.cellX() + 1, request.cellZ());
        var north = city.contains(request.cellX(), request.cellZ() - 1);
        var south = city.contains(request.cellX(), request.cellZ() + 1);
        var xFrom = west ? x0 : x0 + offsets.getFirst() - halfWidth;
        var xTo = east ? x0 + size - 1 : x0 + offsets.getLast() + halfWidth;
        var zFrom = north ? z0 : z0 + offsets.getFirst() - halfWidth;
        var zTo = south ? z0 + size - 1 : z0 + offsets.getLast() + halfWidth;
        var xLines = offsets.stream().map(offset -> x0 + offset).toList();
        var zLines = offsets.stream().map(offset -> z0 + offset).toList();
        var y = request.baseY();
        var roads = new ArrayList<RoadPlan>();
        var frontages = new ArrayList<RoadPlanner.Frontage>();
        var street = 0;
        for (var line : zLines) {
            var modules = new ArrayList<RoadPlan>();
            for (var span : split(xFrom, xTo, xLines, halfWidth)) {
                var bounds = new Bounds(span.from(), line - halfWidth, span.to(), line + halfWidth);
                if (span.intersection()) {
                    var connections = (span.from() > xFrom ? Side.WEST.bit() : 0) | (span.to() < xTo
                        ? Side.EAST.bit()
                        : 0) | (line - halfWidth > zFrom ? Side.NORTH.bit() : 0) | (line + halfWidth < zTo
                            ? Side.SOUTH.bit()
                            : 0);
                    modules.add(
                        new RoadPlan(
                            roads.size(),
                            RoadPlan.Kind.INTERSECTION,
                            RoadPlan.Axis.X,
                            bounds,
                            y,
                            y,
                            y,
                            connections,
                            street
                        )
                    );
                } else {
                    modules.add(
                        new RoadPlan(
                            roads.size(),
                            RoadPlan.Kind.STRAIGHT,
                            RoadPlan.Axis.X,
                            bounds,
                            y,
                            y,
                            y,
                            Side.WEST.bit() | Side.EAST.bit(),
                            street
                        )
                    );
                }
                roads.add(modules.getLast());
            }
            addFrontages(frontages, street, RoadPlan.Axis.X, line, halfWidth, modules);
            street++;
        }
        for (var line : xLines) {
            var modules = new ArrayList<RoadPlan>();
            for (var span : split(zFrom, zTo, zLines, halfWidth)) {
                if (span.intersection()) {
                    modules.add(null);
                    continue;
                }
                var bounds = new Bounds(line - halfWidth, span.from(), line + halfWidth, span.to());
                var module = new RoadPlan(
                    roads.size(),
                    RoadPlan.Kind.STRAIGHT,
                    RoadPlan.Axis.Z,
                    bounds,
                    y,
                    y,
                    y,
                    Side.NORTH.bit() | Side.SOUTH.bit(),
                    street
                );
                roads.add(module);
                modules.add(module);
            }
            addFrontages(frontages, street, RoadPlan.Axis.Z, line, halfWidth, modules);
            street++;
        }
        var cell = new Bounds(x0, z0, x0 + size - 1, z0 + size - 1);
        var allocator = new PlotAllocator(limits, style, request.buildings(), terrain, random, roads, cell);
        for (var landmark : type.requiredLandmarks()) {
            allocator.placeLandmark(landmark, frontages);
        }
        var target = Math.max(allocator.placed().size(), random.range(type.minBuildings(), type.maxBuildings()));
        allocator.fill(target, frontages);
        allocator.fillGaps(type.maxBuildings(), frontages);
        var buildings = new ArrayList<BuildingPlan>();
        for (var building : allocator.placed()) {
            var buildingSpec = request.buildings().get(building.buildingId());
            buildings.add(building.withDecay(SettlementPlanner.decay(random, style, buildingSpec), random.nextLong()));
        }
        var bounds = roads.getFirst().bounds();
        for (var road : roads) {
            bounds = bounds.union(road.bounds());
        }
        for (var building : buildings) {
            bounds = bounds.union(building.reserved());
        }
        bounds = bounds.inflate(2);
        var centerX = x0 + offsets.get(offsets.size() / 2);
        var centerZ = z0 + offsets.get(offsets.size() / 2);
        var network = new RoadPlanner.Network(List.copyOf(roads), List.copyOf(frontages), centerX, y, centerZ);
        var occupationEntry = random.weighted(style.occupations(), SettlementSpecs.Weighted::weight);
        var occupation = occupationEntry == null ? null : request.occupations().get(occupationEntry.id());
        var markers = new ArrayList<MarkerPlan>();
        var cityX = CityLayout.cellCenterBlock(city.centerX(), spec);
        var cityZ = CityLayout.cellCenterBlock(city.centerZ(), spec);
        for (
            var marker : SettlementPlanner.markers(
                random,
                type,
                occupation,
                network,
                buildings,
                request.buildings(),
                terrain,
                bounds
            )
        ) {
            markers.add(
                marker.kind() == MarkerPlan.Kind.DISCOVERY
                    ? new MarkerPlan(marker.id(), marker.kind(), cityX, y + 1, cityZ, "", 0, -1)
                    : marker
            );
        }
        var plan = new SettlementPlan(
            city.id() + "#" + request.cellX() + "," + request.cellZ(),
            SettlementNames.generate(city.seed()),
            type.id(),
            style.id(),
            SettlementSeed.hash(city.seed(), request.cellX(), 1, request.cellZ(), 8),
            SettlementPlan.GENERATION_VERSION,
            bounds,
            centerX,
            y,
            centerZ,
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

    private static void addFrontages(
        List<RoadPlanner.Frontage> frontages,
        int street,
        RoadPlan.Axis axis,
        int line,
        int halfWidth,
        List<RoadPlan> modules
    ) {
        var run = new ArrayList<RoadPlan>();
        for (var i = 0; i <= modules.size(); i++) {
            var module = i < modules.size() ? modules.get(i) : null;
            if (module != null && module.kind() != RoadPlan.Kind.INTERSECTION) {
                run.add(module);
                continue;
            }
            if (!run.isEmpty()) {
                var from = run.getFirst().alongMin();
                var to = run.getLast().alongMax();
                for (var dir : new int[] { -1, 1 }) {
                    var edge = dir < 0 ? line - halfWidth : line + halfWidth;
                    var facing = axis == RoadPlan.Axis.X
                        ? (dir < 0 ? Side.SOUTH : Side.NORTH)
                        : (dir < 0 ? Side.EAST : Side.WEST);
                    frontages.add(
                        new RoadPlanner.Frontage(street, axis, from, to, edge, dir, facing, List.copyOf(run))
                    );
                }
                run.clear();
            }
        }
    }

    private static List<Span> split(int from, int to, List<Integer> crossings, int halfWidth) {
        var spans = new ArrayList<Span>();
        var cursor = from;
        for (var crossing : crossings) {
            var start = crossing - halfWidth;
            var end = crossing + halfWidth;
            if (end < from || start > to) {
                continue;
            }
            chunk(spans, cursor, start - 1);
            spans.add(new Span(Math.max(start, from), Math.min(end, to), true));
            cursor = end + 1;
        }
        chunk(spans, cursor, to);
        return spans;
    }

    private static void chunk(List<Span> spans, int from, int to) {
        var length = to - from + 1;
        if (length <= 0) {
            return;
        }
        var count = (length + RoadPlanner.MODULE - 1) / RoadPlanner.MODULE;
        var cursor = from;
        for (var i = 0; i < count; i++) {
            var part = length / count + (i < length % count ? 1 : 0);
            spans.add(new Span(cursor, cursor + part - 1, false));
            cursor += part;
        }
    }
}
