package mod.azure.atomicdawn.pipboy.location;

import net.blay09.mods.waystones.api.WaystonesAPI;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;

final class WaystonesCompat {

    private WaystonesCompat() {}

    static List<DiscoveredLocation> activated(ServerPlayer player) {
        var now = player.level().getGameTime();
        var result = new ArrayList<DiscoveredLocation>();
        for (var waystone : WaystonesAPI.getActivatedWaystones(player)) {
            if (!waystone.isValid() || waystone.isTransient()) {
                continue;
            }
            result.add(
                new DiscoveredLocation(
                    LocationService.WAYSTONE,
                    waystone.getDimension(),
                    waystone.getPos(),
                    now,
                    waystone.hasName() ? waystone.getName().getString() : ""
                )
            );
        }
        return result;
    }
}
