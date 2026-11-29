package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class RoadPlanner {

    static final int MODULE = 8;

    static final int MIN_ARM = 16;

    static final int MARGIN = 4;

    record Frontage(
        int street,
        RoadPlan.Axis axis,
        int from,
        int to,
        int edge,
        int dir,
        Side facing,
        List<RoadPlan> modules
    ) {

        int roadY(int along) {
            RoadPlan best = modules.getFirst();
            var bestDistance = Integer.MAX_VALUE;
            for (var module : modules) {
                var distance = along < module.alongMin()
                    ? module.alongMin() - along
                    : along > module.alongMax() ? along - module.alongMax() : 0;
                if (distance < bestDistance) {
                    best = module;
                    bestDistance = distance;
                }
            }
            return best.y();
        }
    }

    record Network(
        List<RoadPlan> roads,
        List<Frontage> frontages,
        int centerX,
        int centerY,
        int centerZ
    ) {}

    record Result(
        Network network,
        RejectReason reason,
        String detail
    ) {}

    private record Span(
        int from,
        int to,
        boolean intersection
    ) {

        int mid() {
            return Math.floorDiv(from + to, 2);
        }
    }

    private final SettlementSpecs.TypeSpec type;

    private final SettlementSpecs.TerrainLimits limits;

    private final TerrainSampler terrain;

    private final PlanRandom random;

    private final int centerX;

    private final int centerZ;

    private final int half;

    private final int halfWidth;

    private final List<RoadPlan> roads = new ArrayList<>();

    private final List<Frontage> frontages = new ArrayList<>();

    RoadPlanner(
        SettlementSpecs.TypeSpec type,
        SettlementSpecs.TerrainLimits limits,
        TerrainSampler terrain,
        PlanRandom random,
        int centerX,
        int centerZ,
        int half
    ) {
        this.type = type;
        this.limits = limits;
        this.terrain = terrain;
        this.random = random;
        this.centerX = centerX;
        this.centerZ = centerZ;
        this.half = half;
        this.halfWidth = Math.max(1, type.roadWidth() / 2);
    }

    Result plan() {
        var axis = random.nextInt(2) == 0 ? RoadPlan.Axis.X : RoadPlan.Axis.Z;
        var alongCenter = axis == RoadPlan.Axis.X ? centerX : centerZ;
        var line = axis == RoadPlan.Axis.X ? centerZ : centerX;
        var start = alongCenter - half + MARGIN;
        var end = alongCenter + half - MARGIN;
        var draft = split(start, end, List.of());
        var draftY = smooth(raw(axis, line, draft));
        var run = acceptedRun(axis, line, draft, draftY, alongCenter);
        if (run == null) {
            return new Result(null, RejectReason.ROAD_TERRAIN, "main street exceeds cut/fill near center");
        }
        start = draft.get(run[0]).from();
        end = draft.get(run[1]).to();
        if (end - start + 1 < type.minMainStreet()) {
            return new Result(null, RejectReason.ROAD_TERRAIN, "main street trimmed to " + (end - start + 1));
        }
        var crosses = chooseCrosses(start, end);
        var spans = split(start, end, crosses);
        var rawY = raw(axis, line, spans);
        var mainY = smooth(rawY);
        for (var i = 0; i < spans.size(); i++) {
            if (failsCutFill(axis, line, spans.get(i), rawY[i], mainY[i])) {
                return new Result(null, RejectReason.ROAD_TERRAIN, "main street module " + i + " exceeds cut/fill");
            }
        }
        var arms = new ArrayList<int[]>();
        var armSpans = new ArrayList<List<Span>>();
        var armY = new ArrayList<int[]>();
        var intersectionY = new int[spans.size()];
        var intersectionConnections = new int[spans.size()];
        for (var i = 0; i < spans.size(); i++) {
            var span = spans.get(i);
            if (!span.intersection()) {
                continue;
            }
            intersectionY[i] = mainY[i];
            var pattern = random.nextInt(10);
            for (var dir : new int[] { 1, -1 }) {
                if ((pattern < 2 && dir < 0) || (pattern >= 2 && pattern < 4 && dir > 0)) {
                    continue;
                }
                var length = random.range(24, Math.max(24, half - MARGIN - halfWidth));
                var built = arm(axis.other(), span.mid(), line, dir, length, mainY[i]);
                if (built == null) {
                    continue;
                }
                arms.add(new int[] { i, dir });
                armSpans.add(built.spans);
                armY.add(built.y);
                intersectionConnections[i] |= armSide(axis, dir).bit();
            }
        }
        var mainModules = new ArrayList<RoadPlan>();
        for (var i = 0; i < spans.size(); i++) {
            var span = spans.get(i);
            var before = i > 0 ? mainY[i - 1] : mainY[i];
            var after = i < spans.size() - 1 ? mainY[i + 1] : mainY[i];
            RoadPlan.Kind kind;
            int connections;
            if (span.intersection() && intersectionConnections[i] != 0) {
                kind = RoadPlan.Kind.INTERSECTION;
                connections = alongBits(axis, true, true) | intersectionConnections[i];
            } else if (i == 0 || i == spans.size() - 1) {
                kind = RoadPlan.Kind.END;
                connections = alongBits(axis, i > 0, i < spans.size() - 1);
            } else {
                kind = RoadPlan.Kind.STRAIGHT;
                connections = alongBits(axis, true, true);
            }
            var module = module(axis, line, span, mainY[i], before, after, kind, connections, 0);
            roads.add(module);
            mainModules.add(module);
        }
        addFrontages(0, axis, line, spans, mainModules);
        for (var a = 0; a < arms.size(); a++) {
            var anchor = arms.get(a);
            var cross = spans.get(anchor[0]);
            var dir = anchor[1];
            var list = armSpans.get(a);
            var ys = armY.get(a);
            var armAxis = axis.other();
            var modules = new ArrayList<RoadPlan>();
            for (var k = 0; k < list.size(); k++) {
                var inward = k == 0 ? intersectionY[anchor[0]] : ys[k - 1];
                var outward = k < list.size() - 1 ? ys[k + 1] : ys[k];
                var last = k == list.size() - 1;
                var kind = last ? RoadPlan.Kind.END : RoadPlan.Kind.STRAIGHT;
                var connections = dir > 0 ? alongBits(armAxis, true, !last) : alongBits(armAxis, !last, true);
                var module = module(
                    armAxis,
                    cross.mid(),
                    list.get(k),
                    ys[k],
                    dir > 0 ? inward : outward,
                    dir > 0 ? outward : inward,
                    kind,
                    connections,
                    a + 1
                );
                roads.add(module);
                modules.add(module);
            }
            var sorted = new ArrayList<>(list);
            var sortedModules = new ArrayList<>(modules);
            if (dir < 0) {
                java.util.Collections.reverse(sorted);
                java.util.Collections.reverse(sortedModules);
            }
            addFrontages(a + 1, armAxis, cross.mid(), sorted, sortedModules);
        }
        var centerIndex = 0;
        for (var i = 0; i < spans.size(); i++) {
            if (spans.get(i).from() <= alongCenter && spans.get(i).to() >= alongCenter) {
                centerIndex = i;
            }
        }
        var centerSpan = spans.get(centerIndex);
        var cx = axis == RoadPlan.Axis.X ? centerSpan.mid() : line;
        var cz = axis == RoadPlan.Axis.X ? line : centerSpan.mid();
        for (var i = 0; i < roads.size(); i++) {
            var road = roads.get(i);
            roads.set(
                i,
                new RoadPlan(
                    i,
                    road.kind(),
                    road.axis(),
                    road.bounds(),
                    road.y(),
                    road.yBefore(),
                    road.yAfter(),
                    road.connections(),
                    road.street()
                )
            );
        }
        return new Result(
            new Network(List.copyOf(roads), List.copyOf(frontages), cx, mainY[centerIndex], cz),
            null,
            ""
        );
    }

    private record Arm(
        List<Span> spans,
        int[] y
    ) {}

    private Arm arm(RoadPlan.Axis armAxis, int line, int mainLine, int dir, int length, int anchorY) {
        var near = dir > 0 ? mainLine + halfWidth + 1 : mainLine - halfWidth - 1;
        var far = near + dir * (length - 1);
        var spans = split(Math.min(near, far), Math.max(near, far), List.of());
        if (dir < 0) {
            spans = new ArrayList<>(spans);
            java.util.Collections.reverse(spans);
        }
        var accepted = new ArrayList<Span>();
        var ys = new ArrayList<Integer>();
        var previous = anchorY;
        for (var span : spans) {
            var sample = sampleSpan(armAxis, line, span);
            var y = clamp(sample.height(), previous - 1, previous + 1);
            if (sample.water() || Math.abs(y - sample.height()) > limits.maxCutFill()) {
                break;
            }
            accepted.add(span);
            ys.add(y);
            previous = y;
        }
        var total = 0;
        for (var span : accepted) {
            total += span.to() - span.from() + 1;
        }
        if (total < MIN_ARM) {
            return null;
        }
        var array = new int[ys.size()];
        for (var i = 0; i < array.length; i++) {
            array[i] = ys.get(i);
        }
        return new Arm(accepted, array);
    }

    private void addFrontages(int street, RoadPlan.Axis axis, int line, List<Span> spans, List<RoadPlan> modules) {
        var runStart = -1;
        for (var i = 0; i <= spans.size(); i++) {
            var breaks = i == spans.size() || modules.get(i).kind() == RoadPlan.Kind.INTERSECTION;
            if (!breaks && runStart < 0) {
                runStart = i;
            }
            if (breaks && runStart >= 0) {
                var runModules = List.copyOf(modules.subList(runStart, i));
                var from = spans.get(runStart).from();
                var to = spans.get(i - 1).to();
                for (var dir : new int[] { -1, 1 }) {
                    var edge = dir < 0 ? line - halfWidth : line + halfWidth;
                    frontages.add(new Frontage(street, axis, from, to, edge, dir, facing(axis, dir), runModules));
                }
                runStart = -1;
            }
        }
    }

    private static Side facing(RoadPlan.Axis axis, int dir) {
        if (axis == RoadPlan.Axis.X) {
            return dir < 0 ? Side.SOUTH : Side.NORTH;
        }
        return dir < 0 ? Side.EAST : Side.WEST;
    }

    private static Side armSide(RoadPlan.Axis mainAxis, int dir) {
        if (mainAxis == RoadPlan.Axis.X) {
            return dir > 0 ? Side.SOUTH : Side.NORTH;
        }
        return dir > 0 ? Side.EAST : Side.WEST;
    }

    private static int alongBits(RoadPlan.Axis axis, boolean negative, boolean positive) {
        var bits = 0;
        if (axis == RoadPlan.Axis.X) {
            bits |= negative ? Side.WEST.bit() : 0;
            bits |= positive ? Side.EAST.bit() : 0;
        } else {
            bits |= negative ? Side.NORTH.bit() : 0;
            bits |= positive ? Side.SOUTH.bit() : 0;
        }
        return bits;
    }

    private RoadPlan module(
        RoadPlan.Axis axis,
        int line,
        Span span,
        int y,
        int before,
        int after,
        RoadPlan.Kind kind,
        int connections,
        int street
    ) {
        var bounds = axis == RoadPlan.Axis.X
            ? new Bounds(span.from(), line - halfWidth, span.to(), line + halfWidth)
            : new Bounds(line - halfWidth, span.from(), line + halfWidth, span.to());
        return new RoadPlan(roads.size(), kind, axis, bounds, y, before, after, connections, street);
    }

    private List<Integer> chooseCrosses(int start, int end) {
        var low = start + 24;
        var high = end - 24;
        if (high < low || type.maxCrossStreets() <= 0) {
            return List.of();
        }
        var length = high - low + 1;
        var spacing = type.roadWidth() + MODULE * 4;
        var possible = Math.min(type.maxCrossStreets(), 1 + length / spacing);
        var count = random.range(1, possible);
        var slot = length / count;
        var result = new ArrayList<Integer>();
        for (var k = 0; k < count; k++) {
            var from = low + slot * k + slot / 4;
            var to = low + slot * k + Math.max(slot / 4, (slot * 3) / 4);
            var position = random.range(from, Math.min(to, high));
            if (!result.isEmpty() && position - result.getLast() < spacing) {
                continue;
            }
            result.add(position);
        }
        return result;
    }

    private List<Span> split(int start, int end, List<Integer> crosses) {
        var spans = new ArrayList<Span>();
        var cursor = start;
        var sorted = new ArrayList<>(crosses);
        sorted.sort(Comparator.naturalOrder());
        for (var cross : sorted) {
            chunk(spans, cursor, cross - halfWidth - 1);
            spans.add(new Span(cross - halfWidth, cross + halfWidth, true));
            cursor = cross + halfWidth + 1;
        }
        chunk(spans, cursor, end);
        return spans;
    }

    private static void chunk(List<Span> spans, int from, int to) {
        var length = to - from + 1;
        if (length <= 0) {
            return;
        }
        var count = (length + MODULE - 1) / MODULE;
        var cursor = from;
        for (var i = 0; i < count; i++) {
            var size = length / count + (i < length % count ? 1 : 0);
            spans.add(new Span(cursor, cursor + size - 1, false));
            cursor += size;
        }
    }

    private TerrainSampler.Sample sampleSpan(RoadPlan.Axis axis, int line, Span span) {
        var mid = span.mid();
        return axis == RoadPlan.Axis.X ? terrain.sample(mid, line) : terrain.sample(line, mid);
    }

    private int[] raw(RoadPlan.Axis axis, int line, List<Span> spans) {
        var result = new int[spans.size()];
        for (var i = 0; i < spans.size(); i++) {
            result[i] = sampleSpan(axis, line, spans.get(i)).height();
        }
        return result;
    }

    private boolean failsCutFill(RoadPlan.Axis axis, int line, Span span, int raw, int y) {
        return sampleSpan(axis, line, span).water() || Math.abs(raw - y) > limits.maxCutFill();
    }

    private int[] acceptedRun(RoadPlan.Axis axis, int line, List<Span> spans, int[] y, int alongCenter) {
        var center = -1;
        for (var i = 0; i < spans.size(); i++) {
            if (spans.get(i).from() <= alongCenter && spans.get(i).to() >= alongCenter) {
                center = i;
            }
        }
        if (center < 0) {
            return null;
        }
        var raw = raw(axis, line, spans);
        if (failsCutFill(axis, line, spans.get(center), raw[center], y[center])) {
            return null;
        }
        var low = center;
        while (low > 0 && !failsCutFill(axis, line, spans.get(low - 1), raw[low - 1], y[low - 1])) {
            low--;
        }
        var high = center;
        while (high < spans.size() - 1 && !failsCutFill(axis, line, spans.get(high + 1), raw[high + 1], y[high + 1])) {
            high++;
        }
        return new int[] { low, high };
    }

    static int[] smooth(int[] raw) {
        var y = raw.clone();
        for (var i = 1; i < y.length; i++) {
            y[i] = clamp(y[i], y[i - 1] - 1, y[i - 1] + 1);
        }
        for (var i = y.length - 2; i >= 0; i--) {
            y[i] = clamp(y[i], y[i + 1] - 1, y[i + 1] + 1);
        }
        return y;
    }

    static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
