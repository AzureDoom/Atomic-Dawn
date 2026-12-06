package mod.azure.atomicdawn.terminal.action;

import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.camp.CampManager;
import mod.azure.atomicdawn.terminal.TerminalSetup;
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
            return bound.filter(this::allowedTarget);
        }
        var offset = definition.targets().get(target);
        if (offset == null) {
            return Optional.empty();
        }
        return Optional.of(GlobalPos.of(level.dimension(), terminal.relative(offset))).filter(this::allowedTarget);
    }

    private boolean allowedTarget(GlobalPos target) {
        var server = level.getServer();
        var sourceCamp = CampManager.claimAt(server, level.dimension(), terminal.getBlockPos());
        var targetCamp = CampManager.claimAt(server, target.dimension(), target.pos());
        if (sourceCamp.isPresent() || targetCamp.isPresent() || definitionId.equals(TerminalSetup.CAMP_ID)) {
            return target.dimension().equals(level.dimension())
                && TerminalSetup.sameCamp(player, terminal.getBlockPos(), target.pos());
        }
        return true;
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
