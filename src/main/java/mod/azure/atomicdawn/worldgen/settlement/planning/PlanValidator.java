package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.util.List;

public final class PlanValidator {

    private PlanValidator() {}

    public static String validate(SettlementPlan plan) {
        var buildings = plan.buildings();
        var roads = plan.roads();
        if (roads.isEmpty()) {
            return "no roads";
        }
        for (var i = 0; i < buildings.size(); i++) {
            var building = buildings.get(i);
            if (
                !plan.bounds().contains(building.bounds().minX(), building.bounds().minZ())
                    || !plan.bounds().contains(building.bounds().maxX(), building.bounds().maxZ())
            ) {
                return "building " + i + " outside settlement bounds";
            }
            for (var j = i + 1; j < buildings.size(); j++) {
                if (building.reserved().intersects(buildings.get(j).reserved())) {
                    return "buildings " + i + " and " + j + " overlap";
                }
            }
            for (var road : roads) {
                if (building.bounds().intersects(road.bounds())) {
                    return "building " + i + " overlaps road " + road.index();
                }
            }
            if (!reachable(building, roads)) {
                return "building " + i + " entrance does not reach a road";
            }
        }
        if (!connected(roads)) {
            return "road graph is disconnected";
        }
        return null;
    }

    private static boolean reachable(BuildingPlan building, List<RoadPlan> roads) {
        var x = building.entranceX() + building.facing().dx() * (building.pathLength() + 1);
        var z = building.entranceZ() + building.facing().dz() * (building.pathLength() + 1);
        for (var road : roads) {
            if (road.bounds().contains(x, z)) {
                return true;
            }
        }
        return false;
    }

    private static boolean connected(List<RoadPlan> roads) {
        var parent = new int[roads.size()];
        for (var i = 0; i < parent.length; i++) {
            parent[i] = i;
        }
        for (var i = 0; i < roads.size(); i++) {
            for (var j = i + 1; j < roads.size(); j++) {
                if (roads.get(i).bounds().touches(roads.get(j).bounds())) {
                    parent[find(parent, i)] = find(parent, j);
                }
            }
        }
        var root = find(parent, 0);
        for (var i = 1; i < parent.length; i++) {
            if (find(parent, i) != root) {
                return false;
            }
        }
        return true;
    }

    private static int find(int[] parent, int index) {
        while (parent[index] != index) {
            parent[index] = parent[parent[index]];
            index = parent[index];
        }
        return index;
    }
}
