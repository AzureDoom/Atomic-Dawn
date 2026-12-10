package mod.azure.atomicdawn.terminal.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public final class RedstoneControlAction implements TerminalAction<RedstoneControlAction.Config> {

    public enum Operation implements StringRepresentable {

        ON,
        OFF;

        public static final Codec<Operation> CODEC = StringRepresentable.fromEnum(Operation::values);

        @Override
        public @NonNull String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public record Config(
        String target,
        Operation operation
    ) implements TerminalActionConfig {

        public static final MapCodec<Config> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                Codec.STRING.fieldOf("target").forGetter(Config::target),
                Operation.CODEC.fieldOf("operation").forGetter(Config::operation)
            ).apply(instance, Config::new)
        );

        @Override
        public TerminalActionType<?> type() {
            return TerminalActionRegistry.REDSTONE_CONTROL;
        }

        @Override
        public List<String> targets() {
            return List.of(target);
        }

        @Override
        public void validate(Consumer<String> errors) {
            if (target.isBlank() || target.length() > 32) {
                errors.accept("target must be 1-32 characters");
            }
        }
    }

    @Override
    public TerminalActionResult execute(TerminalActionContext context, Config config) {
        var resolved = context.resolve(config.target());
        if (resolved.isEmpty()) {
            return TerminalActionResult.failure("terminal.atomicdawn.action.unbound", config.target());
        }
        var level = context.level().getServer().getLevel(resolved.get().dimension());
        var pos = resolved.get().pos();
        if (level == null || !level.isLoaded(pos)) {
            return TerminalActionResult.failure("terminal.atomicdawn.action.unavailable");
        }
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LeverBlock)) {
            return TerminalActionResult.failure("terminal.atomicdawn.action.unsupported", config.target());
        }
        boolean powered = config.operation() == Operation.ON;
        if (state.getValue(BlockStateProperties.POWERED) != powered) {
            level.setBlock(pos, state.setValue(BlockStateProperties.POWERED, powered), Block.UPDATE_ALL);
            for (var direction : Direction.values()) {
                var neighbor = pos.relative(direction);
                if (level.isLoaded(neighbor)) {
                    level.updateNeighborsAt(neighbor, state.getBlock());
                }
            }
        }
        context.audit(config.operation().getSerializedName() + " " + config.target() + " at " + pos.toShortString());
        return TerminalActionResult.success(
            "terminal.atomicdawn.action.redstone." + config.operation().getSerializedName()
        );
    }
}
