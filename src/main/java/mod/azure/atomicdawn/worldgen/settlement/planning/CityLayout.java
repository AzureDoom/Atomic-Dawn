package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class CityLayout {

    private static final double EDGE_CHANCE = 0.85;

    private static final double CORNER_CHANCE = 0.55;

    private CityLayout() {}

    public record City(
        String specId,
        int regionX,
        int regionZ,
        int centerX,
        int centerZ,
        long seed,
        Set<Long> cells
    ) {

        public City {
            cells = Set.copyOf(cells);
        }

        public boolean contains(int cellX, int cellZ) {
            return cells.contains(key(cellX, cellZ));
        }

        public boolean isCenter(int cellX, int cellZ) {
            return cellX == centerX && cellZ == centerZ;
        }

        public String id() {
            return specId + "@" + regionX + "," + regionZ;
        }
    }

    public record Validation(
        City city,
        int baseY,
        RejectReason reason,
        String detail
    ) {

        public boolean valid() {
            return reason == null;
        }
    }

    public static long key(int cellX, int cellZ) {
        return ((long) cellX << 32) ^ (cellZ & 0xFFFFFFFFL);
    }

    public static int cellMinBlock(int cell, SettlementSpecs.CitySpec spec) {
        return (cell * spec.districtChunks() - spec.districtChunks() / 2) * 16;
    }

    public static int cellCenterBlock(int cell, SettlementSpecs.CitySpec spec) {
        return cell * spec.districtChunks() * 16;
    }

    public static City at(long worldSeed, SettlementSpecs.CitySpec spec, int cellX, int cellZ) {
        var city = city(
            worldSeed,
            spec,
            Math.floorDiv(cellX, spec.regionCells()),
            Math.floorDiv(cellZ, spec.regionCells())
        );
        return city != null && city.contains(cellX, cellZ) ? city : null;
    }

    public static City city(long worldSeed, SettlementSpecs.CitySpec spec, int regionX, int regionZ) {
        var seed = SettlementSeed.hash(
            worldSeed,
            regionX,
            0,
            regionZ,
            (int) SettlementSeed.stringHash(spec.id())
        );
        if (SettlementSeed.unit(SettlementSeed.hash(seed, 0, 0, 0, 1)) >= spec.chance()) {
            return null;
        }
        var radius = spec.maxRadius();
        var span = Math.max(1, spec.regionCells() - radius * 2);
        var centerX = regionX * spec.regionCells() + radius + (int) Long.remainderUnsigned(
            SettlementSeed.hash(seed, 0, 0, 0, 2),
            span
        );
        var centerZ = regionZ * spec.regionCells() + radius + (int) Long.remainderUnsigned(
            SettlementSeed.hash(seed, 0, 0, 0, 3),
            span
        );
        var cells = new TreeSet<Long>();
        for (var dx = -radius; dx <= radius; dx++) {
            for (var dz = -radius; dz <= radius; dz++) {
                var ring = Math.max(Math.abs(dx), Math.abs(dz));
                var corner = Math.abs(dx) == ring && Math.abs(dz) == ring && ring > 0;
                var keep = ring == 0 || SettlementSeed.unit(
                    SettlementSeed.hash(seed, dx, ring, dz, 4)
                ) < (corner ? CORNER_CHANCE : EDGE_CHANCE) / ring;
                if (keep) {
                    cells.add(key(centerX + dx, centerZ + dz));
                }
            }
        }
        if (cells.size() < spec.minCells()) {
            return null;
        }
        return new City(spec.id(), regionX, regionZ, centerX, centerZ, seed, connected(cells, centerX, centerZ));
    }

    private static Set<Long> connected(Set<Long> cells, int centerX, int centerZ) {
        var reached = new TreeSet<Long>();
        var queue = new ArrayList<long[]>();
        queue.add(new long[] { centerX, centerZ });
        reached.add(key(centerX, centerZ));
        while (!queue.isEmpty()) {
            var cell = queue.removeLast();
            for (var step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
                var x = (int) cell[0] + step[0];
                var z = (int) cell[1] + step[1];
                var key = key(x, z);
                if (cells.contains(key) && reached.add(key)) {
                    queue.add(new long[] { x, z });
                }
            }
        }
        return reached;
    }

    public static String districtType(City city, SettlementSpecs.CitySpec spec, int cellX, int cellZ) {
        if (city.isCenter(cellX, cellZ) || spec.districtTypes().isEmpty()) {
            return spec.centerType();
        }
        var random = new PlanRandom(SettlementSeed.hash(city.seed(), cellX, 0, cellZ, 5));
        var chosen = random.weighted(spec.districtTypes(), SettlementSpecs.Weighted::weight);
        return chosen == null ? spec.centerType() : chosen.id();
    }

    public static Validation validate(City city, SettlementSpecs.CitySpec spec, TerrainSampler terrain) {
        var offsets = new int[][] { { 0, 0 }, { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
        var reach = spec.cellSize() / 4;
        var required = Math.max(1, (int) Math.ceil(offsets.length * spec.terrain().minEligibleBiomeFraction()));
        var usable = new TreeMap<Long, int[]>();
        var water = 0;
        var foreign = 0;
        for (var key : city.cells()) {
            var cellX = (int) (key >> 32);
            var cellZ = (int) (long) key;
            var x = cellCenterBlock(cellX, spec);
            var z = cellCenterBlock(cellZ, spec);
            var heights = new ArrayList<Integer>();
            for (var offset : offsets) {
                var sample = terrain.sample(x + offset[0] * reach, z + offset[1] * reach);
                if (sample.water()) {
                    water++;
                } else if (!sample.eligible()) {
                    foreign++;
                } else {
                    heights.add(sample.height());
                }
            }
            if (heights.size() >= required) {
                usable.put(key, heights.stream().mapToInt(Integer::intValue).toArray());
            }
        }
        var center = key(city.centerX(), city.centerZ());
        if (!usable.containsKey(center)) {
            return new Validation(
                city,
                0,
                water >= foreign ? RejectReason.WATER : RejectReason.BIOME_COVERAGE,
                "center district (" + water + " water, " + foreign + " off-biome samples)"
            );
        }
        var all = usable.values().stream().flatMapToInt(Arrays::stream).sorted().toArray();
        var base = all[all.length / 2];
        var kept = new TreeSet<Long>();
        for (var entry : usable.entrySet()) {
            var within = 0;
            for (var height : entry.getValue()) {
                if (Math.abs(height - base) <= spec.terrain().maxCutFill()) {
                    within++;
                }
            }
            if (within >= required) {
                kept.add(entry.getKey());
            }
        }
        if (!kept.contains(center)) {
            return new Validation(
                city,
                base,
                RejectReason.ROAD_TERRAIN,
                "center district is too far from street level " + base
            );
        }
        var cells = connected(kept, city.centerX(), city.centerZ());
        if (cells.size() < spec.minCells()) {
            return new Validation(
                city,
                base,
                RejectReason.TOO_FEW_BUILDINGS,
                "only " + cells.size() + " of " + city.cells().size() + " districts are buildable"
            );
        }
        return new Validation(
            new City(city.specId(), city.regionX(), city.regionZ(), city.centerX(), city.centerZ(), city.seed(), cells),
            base,
            null,
            ""
        );
    }
}
