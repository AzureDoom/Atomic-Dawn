package mod.azure.atomicdawn.terminal.action;

import com.mojang.serialization.MapCodec;
import net.minecraft.resources.Identifier;

public record TerminalActionType<C extends TerminalActionConfig>(
    Identifier id,
    Class<C> configClass,
    MapCodec<C> codec,
    TerminalAction<C> handler
) {

    public TerminalActionResult execute(TerminalActionContext context, TerminalActionConfig config) {
        if (!configClass.isInstance(config)) {
            return TerminalActionResult.failure("terminal.atomicdawn.action.invalid");
        }
        return handler.execute(context, configClass.cast(config));
    }
}
