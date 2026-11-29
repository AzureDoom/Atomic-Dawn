package mod.azure.atomicdawn.worldgen.settlement.integration;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.worldgen.settlement.structure.SettlementBuildingPiece;
import mod.azure.atomicdawn.worldgen.settlement.structure.SettlementStructure;

public final class SettlementLandmarks {

    private static final int REACH = 2;

    private SettlementLandmarks() {}

    public static boolean visiting(ServerPlayer player, Identifier category) {
        var level = player.level();
        var pos = player.blockPosition();
        for (var hit : ADWorldgenUtil.structuresAt(level, pos, SettlementStructure.SETTLEMENTS)) {
            for (var piece : hit.start().getPieces()) {
                if (
                    piece instanceof SettlementBuildingPiece building && building.category().equals(category.getPath())
                        && building.getBoundingBox().inflatedBy(REACH).isInside(pos)
                ) {
                    return true;
                }
            }
        }
        return false;
    }
}
