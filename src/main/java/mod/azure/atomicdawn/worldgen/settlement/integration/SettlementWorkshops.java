package mod.azure.atomicdawn.worldgen.settlement.integration;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.camp.CampManager;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.worldgen.settlement.planning.MarkerPlan;
import mod.azure.atomicdawn.worldgen.settlement.structure.SettlementStructure;

public final class SettlementWorkshops {

    private SettlementWorkshops() {}

    public static Optional<Component> deployError(ServerLevel level, BlockPos pos) {
        var config = AtomicDawn.CONFIG.server.world.settlements;
        if (!config.SETTLEMENT_CAMPS_AT_WORKSHOPS_ONLY) {
            return Optional.empty();
        }
        var radius = config.SETTLEMENT_WORKSHOP_RADIUS;
        var hits = ADWorldgenUtil.structuresAt(level, pos, SettlementStructure.SETTLEMENTS);
        if (hits.isEmpty()) {
            return Optional.empty();
        }
        var nearest = Double.MAX_VALUE;
        for (var hit : hits) {
            var info = SettlementPopulation.info(hit.start()).orElse(null);
            if (info == null) {
                continue;
            }
            for (var workshop : info.markers(MarkerPlan.Kind.WORKSHOP)) {
                var site = new BlockPos(workshop.x(), workshop.y(), workshop.z());
                var distance = Math.sqrt(horizontal(site, pos));
                nearest = Math.min(nearest, distance);
                if (distance > radius) {
                    continue;
                }
                if (claimed(level, site, radius)) {
                    return Optional.of(Component.translatable("camp.atomicdawn.error.workshop_claimed", info.name()));
                }
                return Optional.empty();
            }
        }
        if (nearest == Double.MAX_VALUE) {
            return Optional.of(Component.translatable("camp.atomicdawn.error.settlement_no_workshop"));
        }
        return Optional.of(Component.translatable("camp.atomicdawn.error.settlement_workshop_far", (int) nearest));
    }

    private static boolean claimed(ServerLevel level, BlockPos site, int radius) {
        for (var camp : CampManager.inDimension(level.getServer(), level.dimension())) {
            if (camp.deployed() && horizontal(camp.origin(), site) <= (double) radius * radius) {
                return true;
            }
        }
        return false;
    }

    private static double horizontal(BlockPos a, BlockPos b) {
        var dx = (double) a.getX() - b.getX();
        var dz = (double) a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }
}
