package mod.azure.atomicdawn.terminal.integration;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import mod.azure.atomicdawn.pipboy.location.LocationService;

public final class TerminalPipBoyBridge {

    private static final int MAX_NAME = 32;

    private TerminalPipBoyBridge() {}

    public static void addWaypoint(ServerPlayer player, BlockPos pos, String name, int color) {
        var trimmed = name.strip();
        if (trimmed.length() > MAX_NAME) {
            trimmed = trimmed.substring(0, MAX_NAME);
        }
        LocationService.addWaypoint(player, pos, trimmed, color);
    }
}
