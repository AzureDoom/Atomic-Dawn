package mod.azure.atomicdawn.terminal.action;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import mod.azure.atomicdawn.terminal.integration.TerminalHolotapeBridge;

public final class HolotapeAccessAction implements TerminalAction<HolotapeAccessAction.Config> {

    public record Config(Identifier holotape) implements TerminalActionConfig {

        public static final MapCodec<Config> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(Identifier.CODEC.fieldOf("holotape").forGetter(Config::holotape))
                .apply(instance, Config::new)
        );

        @Override
        public TerminalActionType<?> type() {
            return TerminalActionRegistry.HOLOTAPE_ACCESS;
        }
    }

    @Override
    public TerminalActionResult execute(TerminalActionContext context, Config config) {
        if (!TerminalHolotapeBridge.play(context.player(), config.holotape())) {
            return TerminalActionResult.failure("terminal.atomicdawn.action.unavailable");
        }
        return TerminalActionResult.success("terminal.atomicdawn.action.holotape");
    }
}
