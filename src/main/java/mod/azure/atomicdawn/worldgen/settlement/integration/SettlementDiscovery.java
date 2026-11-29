package mod.azure.atomicdawn.worldgen.settlement.integration;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.pipboy.location.DiscoveredLocation;
import mod.azure.atomicdawn.pipboy.location.LocationService;
import mod.azure.atomicdawn.worldgen.settlement.planning.MarkerPlan;

public final class SettlementDiscovery {

    private static final int SAME_LOCATION_DISTANCE = 96;

    private SettlementDiscovery() {}

    public static boolean enabled() {
        return AtomicDawn.CONFIG.server.world.settlements.SETTLEMENT_DISCOVERY_ENABLED;
    }

    public static void visit(ServerPlayer player, List<ADWorldgenUtil.StructureHit> hits) {
        var level = player.level();
        for (var hit : hits) {
            var key = hit.structure().unwrapKey().orElse(null);
            var info = SettlementPopulation.info(hit.start()).orElse(null);
            if (key == null || info == null) {
                continue;
            }
            var pos = info.markers(MarkerPlan.Kind.DISCOVERY)
                .stream()
                .findFirst()
                .map(marker -> new BlockPos(marker.x(), marker.y(), marker.z()))
                .orElse(info.center());
            var known = LocationService.log(player)
                .discovered()
                .stream()
                .anyMatch(
                    location -> location.dimension() == level.dimension() && location.pos()
                        .closerThan(pos, SAME_LOCATION_DISTANCE)
                        && location.structure().equals(key.identifier())
                );
            if (known) {
                continue;
            }
            LocationService.discover(
                player,
                new DiscoveredLocation(
                    key.identifier(),
                    level.dimension(),
                    pos,
                    level.getGameTime(),
                    info.name()
                )
            );
        }
    }
}
