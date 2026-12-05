package mod.azure.atomicdawn.terminal.action;

import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.terminal.block.TerminalBlockEntity;
import mod.azure.atomicdawn.terminal.definition.TerminalDefinition;
import mod.azure.atomicdawn.terminal.session.TerminalKey;

public record TerminalActionContext(
    ServerPlayer player,
    ServerLevel level,
    TerminalBlockEntity terminal,
    TerminalKey key,
    Identifier definitionId,
    TerminalDefinition definition,
    String actionId
) {

    public Optional<GlobalPos> resolve(String target) {
        var bound = terminal.binding(target);
        if (bound.isPresent()) {
            return bound;
        }
        var offset = definition.targets().get(target);
        if (offset == null) {
            return Optional.empty();
        }
        return Optional.of(GlobalPos.of(level.dimension(), terminal.relative(offset)));
    }

    public String onceKey() {
        return key.asString() + "#" + definitionId + "#" + actionId;
    }

    public void audit(String message) {
        AtomicDawn.LOGGER.info(
            "Terminal {} ({}) at {} {}: {} ran '{}': {}",
            definitionId,
            key.id(),
            level.dimension().identifier(),
            terminal.getBlockPos().toShortString(),
            player.getScoreboardName(),
            actionId,
            message
        );
    }
}
