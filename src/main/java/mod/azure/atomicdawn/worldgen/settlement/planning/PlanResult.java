package mod.azure.atomicdawn.worldgen.settlement.planning;

public record PlanResult(
    SettlementPlan plan,
    RejectReason reason,
    String detail
) {

    public static PlanResult accepted(SettlementPlan plan) {
        return new PlanResult(plan, null, "");
    }

    public static PlanResult rejected(RejectReason reason, String detail) {
        return new PlanResult(null, reason, detail);
    }

    public boolean isAccepted() {
        return plan != null;
    }
}
