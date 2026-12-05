package mod.azure.atomicdawn.terminal.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import mod.azure.atomicdawn.terminal.integration.TerminalQuestBridge;
import mod.azure.atomicdawn.terminal.session.TerminalRecords;

public final class QuestEventAction implements TerminalAction<QuestEventAction.Config> {

    public record Config(
        Identifier event,
        int amount,
        boolean once
    ) implements TerminalActionConfig {

        public static final MapCodec<Config> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                Identifier.CODEC.fieldOf("event").forGetter(Config::event),
                Codec.intRange(1, 64).optionalFieldOf("amount", 1).forGetter(Config::amount),
                Codec.BOOL.optionalFieldOf("once", true).forGetter(Config::once)
            ).apply(instance, Config::new)
        );

        @Override
        public TerminalActionType<?> type() {
            return TerminalActionRegistry.QUEST_EVENT;
        }
    }

    @Override
    public TerminalActionResult execute(TerminalActionContext context, Config config) {
        var player = context.player();
        var once = context.onceKey();
        if (config.once() && TerminalRecords.hasFired(player, once)) {
            return TerminalActionResult.failure("terminal.atomicdawn.action.already_done");
        }
        if (config.once()) {
            TerminalRecords.markFired(player, once);
        }
        TerminalQuestBridge.fire(player, config.event(), config.amount());
        context.audit("quest event " + config.event());
        return TerminalActionResult.success("terminal.atomicdawn.action.quest_event");
    }
}
