package mod.azure.atomicdawn.worldgen.settlement.structure;

import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;

import mod.azure.atomicdawn.worldgen.settlement.data.DecayProfile;
import mod.azure.atomicdawn.worldgen.settlement.data.RoadPalette;
import mod.azure.atomicdawn.worldgen.settlement.data.SettlementDefinitions;
import mod.azure.atomicdawn.worldgen.settlement.planning.MarkerPlan;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementPlan;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSeed;

public final class SettlementPieces {

    private SettlementPieces() {}

    public static int count(SettlementPlan plan) {
        var hotspots = (int) plan.markers().stream().filter(marker -> marker.kind() == MarkerPlan.Kind.HOTSPOT).count();
        return plan.roads().size() + plan.buildings().size() + hotspots + 1;
    }

    public static void add(
        StructurePiecesBuilder builder,
        SettlementPlan plan,
        SettlementDefinitions.Snapshot snapshot
    ) {
        var style = snapshot.styleDefinition(plan.styleId());
        var palette = style == null ? RoadPalette.DEFAULT : style.road();
        var type = snapshot.typeDefinition(plan.typeId());
        builder.addPiece(new SettlementInfoPiece(plan, type == null ? 8 : type.maxActive()));
        for (var road : plan.roads()) {
            builder.addPiece(
                new SettlementRoadPiece(road, SettlementSeed.hash(plan.seed(), road.index(), 0, 0, 80), palette)
            );
        }
        for (var building : plan.buildings()) {
            var definition = snapshot.buildingDefinition(building.buildingId());
            if (definition == null) {
                SettlementPieceData.warnOnce(
                    "building:" + building.buildingId(),
                    "Settlement building {} vanished between planning and placement; skipping",
                    building.buildingId()
                );
                continue;
            }
            var decay = building.decayId().isEmpty() ? null : snapshot.decay(building.decayId());
            builder.addPiece(
                new SettlementBuildingPiece(building, definition, decay == null ? DecayProfile.NONE : decay)
            );
        }
        for (var marker : plan.markers()) {
            if (marker.kind() == MarkerPlan.Kind.HOTSPOT) {
                builder.addPiece(
                    new SettlementHotspotPiece(marker, SettlementSeed.hash(plan.seed(), marker.id(), 0, 0, 81))
                );
            }
        }
    }
}
