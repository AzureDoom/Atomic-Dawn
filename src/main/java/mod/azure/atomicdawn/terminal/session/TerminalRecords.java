package mod.azure.atomicdawn.terminal.session;

import net.minecraft.server.level.ServerPlayer;

import mod.azure.atomicdawn.registry.ADAttachments;

public final class TerminalRecords {

    private TerminalRecords() {}

    public static TerminalRecord get(ServerPlayer player) {
        return player.getData(ADAttachments.TERMINALS.get());
    }

    public static boolean isUnlocked(ServerPlayer player, TerminalKey key) {
        return get(player).isUnlocked(key);
    }

    public static void unlock(ServerPlayer player, TerminalKey key) {
        var record = get(player);
        var updated = record.withUnlocked(key);
        if (updated != record) {
            player.setData(ADAttachments.TERMINALS.get(), updated);
        }
    }

    public static boolean hasFired(ServerPlayer player, String key) {
        return get(player).hasFired(key);
    }

    public static void markFired(ServerPlayer player, String key) {
        var record = get(player);
        var updated = record.withFired(key);
        if (updated != record) {
            player.setData(ADAttachments.TERMINALS.get(), updated);
        }
    }

    public static void forget(ServerPlayer player, TerminalKey key) {
        var record = get(player);
        var updated = record.without(key);
        if (updated != record) {
            player.setData(ADAttachments.TERMINALS.get(), updated);
        }
    }
}
