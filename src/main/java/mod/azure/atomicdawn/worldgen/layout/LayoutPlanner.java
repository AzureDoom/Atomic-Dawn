package mod.azure.atomicdawn.worldgen.layout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Predicate;

public final class LayoutPlanner {

    private final LayoutRules rules;

    private final Predicate<LayoutBox> accept;

    private final Random random;

    private final List<LayoutPlacement> placed = new ArrayList<>();

    private final List<LayoutDoor> open = new ArrayList<>();

    private final Map<LayoutRoom, Integer> counts = new HashMap<>();

    private LayoutPlanner(LayoutRules rules, Predicate<LayoutBox> accept, long seed) {
        this.rules = rules;
        this.accept = accept;
        this.random = new Random(seed);
    }

    public static Optional<List<LayoutPlacement>> plan(LayoutRules rules, Predicate<LayoutBox> accept, long seed) {
        return new LayoutPlanner(rules, accept, seed).run();
    }

    private Optional<List<LayoutPlacement>> run() {
        var entrance = LayoutPlacement.of(rules.entrance(), LayoutVec.ZERO, 0);
        placed.add(entrance);
        var spine = new ArrayList<LayoutDoor>();
        for (var door : rules.entrance().doors()) {
            spine.add(entrance.door(door));
        }
        if (spine.isEmpty()) {
            return Optional.empty();
        }
        var stairwell = attach(rules.stairwell(), spine.getFirst(), true);
        if (stairwell.isEmpty()) {
            return Optional.empty();
        }
        var hubDoors = stairwell.get();
        if (hubDoors.isEmpty()) {
            return Optional.empty();
        }
        var hub = attach(rules.hub(), hubDoors.getFirst(), true);
        if (hub.isEmpty()) {
            return Optional.empty();
        }
        open.addAll(hub.get());
        shuffle(open);
        var rooms = 0;
        for (var room : rules.rooms()) {
            for (var i = 0; i < room.min(); i++) {
                if (!placeRequired(room)) {
                    return Optional.empty();
                }
                rooms++;
            }
        }
        var dead = new ArrayList<LayoutDoor>();
        while (!open.isEmpty() && rooms < rules.maxRooms()) {
            var door = open.remove(random.nextInt(open.size()));
            if (placeRandom(door, rooms + open.size() + 1 < rules.minRooms())) {
                rooms++;
            } else {
                dead.add(door);
            }
        }
        if (rooms < rules.minRooms()) {
            return Optional.empty();
        }
        dead.addAll(open);
        open.clear();
        for (var door : dead) {
            placeCap(door);
        }
        return Optional.of(List.copyOf(placed));
    }

    private boolean placeRequired(LayoutRoom room) {
        for (var i = 0; i < open.size(); i++) {
            var door = open.get(i);
            var doors = attach(room.piece(), door, false);
            if (doors.isPresent()) {
                open.remove(i);
                counts.merge(room, 1, Integer::sum);
                open.addAll(doors.get());
                return true;
            }
        }
        return false;
    }

    private boolean placeRandom(LayoutDoor door, boolean grow) {
        var pool = new ArrayList<LayoutRoom>();
        for (var room : rules.rooms()) {
            if (room.weight() > 0 && room.allows(counts.getOrDefault(room, 0))) {
                pool.add(room);
            }
        }
        if (grow) {
            var branching = new ArrayList<LayoutRoom>();
            for (var room : pool) {
                if (room.piece().doors().size() > 1) {
                    branching.add(room);
                }
            }
            if (placeFrom(branching, door)) {
                return true;
            }
        }
        return placeFrom(pool, door);
    }

    private boolean placeFrom(List<LayoutRoom> candidates, LayoutDoor door) {
        var pool = new ArrayList<>(candidates);
        while (!pool.isEmpty()) {
            var room = pick(pool);
            pool.remove(room);
            var doors = attach(room.piece(), door, false);
            if (doors.isPresent()) {
                counts.merge(room, 1, Integer::sum);
                var fresh = new ArrayList<>(doors.get());
                shuffle(fresh);
                open.addAll(fresh);
                return true;
            }
        }
        return false;
    }

    private void placeCap(LayoutDoor door) {
        var pool = new ArrayList<>(rules.caps());
        while (!pool.isEmpty()) {
            var cap = pick(pool);
            pool.remove(cap);
            if (attach(cap.piece(), door, false).isPresent()) {
                return;
            }
        }
    }

    private Optional<List<LayoutDoor>> attach(LayoutPiece piece, LayoutDoor target, boolean firstDoor) {
        var options = new ArrayList<Integer>();
        for (var i = 0; i < (firstDoor ? Math.min(1, piece.doors().size()) : piece.doors().size()); i++) {
            options.add(i);
        }
        shuffle(options);
        var wanted = target.facing().opposite();
        var anchor = target.pos().step(target.facing());
        for (var index : options) {
            var local = piece.doors().get(index);
            var turns = local.facing().turnsTo(wanted);
            var origin = anchor.minus(local.pos().rotate(turns));
            var candidate = LayoutPlacement.of(piece, origin, turns);
            if (!fits(candidate.box())) {
                continue;
            }
            placed.add(candidate);
            var remaining = new ArrayList<LayoutDoor>();
            for (var i = 0; i < piece.doors().size(); i++) {
                if (i != index) {
                    remaining.add(candidate.door(piece.doors().get(i)));
                }
            }
            return Optional.of(remaining);
        }
        return Optional.empty();
    }

    private boolean fits(LayoutBox box) {
        for (var existing : placed) {
            if (existing.box().intersects(box)) {
                return false;
            }
        }
        return accept.test(box);
    }

    private LayoutRoom pick(List<LayoutRoom> pool) {
        var total = 0;
        for (var room : pool) {
            total += Math.max(1, room.weight());
        }
        var roll = random.nextInt(total);
        for (var room : pool) {
            roll -= Math.max(1, room.weight());
            if (roll < 0) {
                return room;
            }
        }
        return pool.getLast();
    }

    private <T> void shuffle(List<T> list) {
        for (var i = list.size() - 1; i > 0; i--) {
            var j = random.nextInt(i + 1);
            var swap = list.get(i);
            list.set(i, list.get(j));
            list.set(j, swap);
        }
    }
}
