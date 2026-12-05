package mod.azure.atomicdawn.terminal.integration;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import mod.azure.atomicdawn.quest.QuestActions;

public final class TerminalQuestBridge {

    private TerminalQuestBridge() {}

    public static void fire(ServerPlayer player, Identifier event, int amount) {
        QuestActions.trigger(player, event, amount);
    }

    public static void hacked(ServerPlayer player) {
        QuestActions.trigger(player, QuestActions.HACK_TERMINAL);
    }
}
