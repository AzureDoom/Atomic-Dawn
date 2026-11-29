package mod.azure.atomicdawn.worldgen.settlement.planning;

import java.util.function.Predicate;

public final class SettlementOverlapResolver {

    private SettlementOverlapResolver() {}

    public record Candidate(
        int x,
        int z,
        int envelope,
        int priority,
        long tieBreak
    ) {}

    public static boolean overlaps(Candidate a, Candidate b) {
        var reach = a.envelope() + b.envelope();
        return Math.abs(a.x() - b.x()) < reach && Math.abs(a.z() - b.z()) < reach;
    }

    public static boolean outranks(Candidate a, Candidate b) {
        if (a.priority() != b.priority()) {
            return a.priority() > b.priority();
        }
        if (a.tieBreak() != b.tieBreak()) {
            return Long.compareUnsigned(a.tieBreak(), b.tieBreak()) > 0;
        }
        return a.x() != b.x() ? a.x() > b.x() : a.z() > b.z();
    }

    public static boolean loses(Candidate self, Iterable<Candidate> neighbors, Predicate<Candidate> eligible) {
        for (var other : neighbors) {
            if (other.x() == self.x() && other.z() == self.z()) {
                continue;
            }
            if (overlaps(self, other) && outranks(other, self) && eligible.test(other)) {
                return true;
            }
        }
        return false;
    }
}
