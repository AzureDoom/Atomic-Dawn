package mod.azure.atomicdawn.terminal.integration;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import mod.azure.atomicdawn.pipboy.holotape.Holotape;
import mod.azure.atomicdawn.pipboy.holotape.HolotapeService;

public final class TerminalHolotapeBridge {

    private TerminalHolotapeBridge() {}

    public static boolean exists(ServerPlayer player, Identifier holotape) {
        return Holotape.get(player.level().registryAccess(), holotape).isPresent();
    }

    public static boolean collect(ServerPlayer player, Identifier holotape) {
        return HolotapeService.collect(player, holotape);
    }

    public static boolean play(ServerPlayer player, Identifier holotape) {
        if (!exists(player, holotape)) {
            return false;
        }
        HolotapeService.play(player, holotape);
        return true;
    }
}
