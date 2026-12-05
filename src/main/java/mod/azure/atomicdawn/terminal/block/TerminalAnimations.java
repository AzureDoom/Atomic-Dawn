package mod.azure.atomicdawn.terminal.block;

import mod.azure.azurelib.animation.dispatch.command.AzCommand;
import mod.azure.azurelib.animation.play_behavior.AzPlayBehaviors;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class TerminalAnimations {

    public static final String BASE = "base";

    private static final AzCommand ON = AzCommand.create(BASE, "on", AzPlayBehaviors.LOOP);

    private static final AzCommand OFF = AzCommand.create(BASE, "off", AzPlayBehaviors.LOOP);

    private TerminalAnimations() {}

    public static void power(BlockEntity terminal, boolean powered) {
        (powered ? ON : OFF).sendForBlockEntity(terminal);
    }
}
