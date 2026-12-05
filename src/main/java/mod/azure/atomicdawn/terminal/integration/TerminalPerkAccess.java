package mod.azure.atomicdawn.terminal.integration;

import net.minecraft.server.level.ServerPlayer;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.perks.PerkHooks;

public final class TerminalPerkAccess {

    public record Bonuses(
        int tier,
        int extraTiers
    ) {}

    private TerminalPerkAccess() {}

    public static int tier(ServerPlayer player) {
        return Math.max(0, PerkHooks.hackTier(player));
    }

    public static boolean canAttempt(ServerPlayer player, int requiredLevel) {
        if (requiredLevel <= 0 || !AtomicDawn.CONFIG.common.settlement.terminals.hacking.TERMINAL_REQUIRE_PERKS) {
            return true;
        }
        return tier(player) >= requiredLevel;
    }

    public static Bonuses getBonuses(ServerPlayer player, int requiredLevel) {
        var tier = tier(player);
        return new Bonuses(tier, Math.clamp(tier - Math.max(0, requiredLevel), 0, 2));
    }
}
