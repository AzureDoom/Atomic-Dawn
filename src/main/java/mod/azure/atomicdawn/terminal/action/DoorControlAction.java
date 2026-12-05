package mod.azure.atomicdawn.terminal.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import mod.azure.atomicdawn.lock.Lock;
import mod.azure.atomicdawn.lock.LockLevel;
import mod.azure.atomicdawn.lock.LockService;
import mod.azure.atomicdawn.vault.VaultDoorBlock;

public final class DoorControlAction implements TerminalAction<DoorControlAction.Config> {

    public enum Operation implements StringRepresentable {

        UNLOCK,
        LOCK,
        OPEN,
        CLOSE;

        public static final Codec<Operation> CODEC = StringRepresentable.fromEnum(Operation::values);

        public boolean opens() {
            return this == UNLOCK || this == OPEN;
        }

        @Override
        public @NotNull String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public record Config(
        String target,
        Operation operation,
        LockLevel lockLevel
    ) implements TerminalActionConfig {

        public static final MapCodec<Config> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                Codec.STRING.fieldOf("target").forGetter(Config::target),
                Operation.CODEC.fieldOf("operation").forGetter(Config::operation),
                LockLevel.CODEC.optionalFieldOf("lock_level", LockLevel.MASTER).forGetter(Config::lockLevel)
            ).apply(instance, Config::new)
        );

        @Override
        public TerminalActionType<?> type() {
            return TerminalActionRegistry.DOOR_CONTROL;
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
        var server = context.level().getServer();
        var level = server.getLevel(resolved.get().dimension());
        var pos = resolved.get().pos();
        if (level == null || !level.isLoaded(pos)) {
            return TerminalActionResult.failure("terminal.atomicdawn.action.unavailable");
        }
        var state = level.getBlockState(pos);
        TerminalActionResult result;
        if (state.getBlock() instanceof VaultDoorBlock) {
            result = vaultDoor(level, pos, state, config.operation());
        } else if (state.hasProperty(BlockStateProperties.OPEN)) {
            result = door(level, pos, state, config);
        } else {
            result = TerminalActionResult.failure("terminal.atomicdawn.action.unsupported", config.target());
        }
        if (result.success()) {
            context.audit(
                config.operation().getSerializedName() + " " + config.target() + " at " + pos.toShortString()
            );
        }
        return result;
    }

    private static TerminalActionResult vaultDoor(
        ServerLevel level,
        BlockPos pos,
        BlockState state,
        Operation operation
    ) {
        var master = VaultDoorBlock.masterPos(pos, state);
        var masterState = level.getBlockState(master);
        if (!(masterState.getBlock() instanceof VaultDoorBlock) || !VaultDoorBlock.isMaster(masterState)) {
            return TerminalActionResult.failure("terminal.atomicdawn.action.unavailable");
        }
        if (masterState.getValue(VaultDoorBlock.OPEN) != operation.opens()) {
            VaultDoorBlock.toggle(level, master);
        }
        return TerminalActionResult.success(message(operation));
    }

    private static TerminalActionResult door(ServerLevel level, BlockPos pos, BlockState state, Config config) {
        var operation = config.operation();
        var anchor = LockService.anchor(state, pos);
        switch (operation) {
            case UNLOCK -> {
                LockService.find(level, pos).ifPresent(located -> LockService.put(level, located.pos(), null));
                if (state.getBlock() instanceof DoorBlock door && !door.type().canOpenByHand()) {
                    setOpen(level, pos, state, true);
                }
                level.playSound(null, anchor, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.7F, 1.2F);
            }
            case LOCK -> {
                setOpen(level, pos, state, false);
                if (
                    LockService.enabled() && LockService.find(level, pos).isEmpty()
                        && LockService.lockable(level, anchor, level.getBlockState(anchor))
                ) {
                    LockService.put(level, anchor, Lock.world(config.lockLevel()));
                }
                level.playSound(null, anchor, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7F, 1.4F);
            }
            case OPEN -> setOpen(level, pos, state, true);
            case CLOSE -> setOpen(level, pos, state, false);
        }
        return TerminalActionResult.success(message(operation));
    }

    private static void setOpen(ServerLevel level, BlockPos pos, BlockState state, boolean open) {
        if (state.getValue(BlockStateProperties.OPEN) == open) {
            return;
        }
        if (state.getBlock() instanceof DoorBlock door) {
            door.setOpen(null, level, state, pos, open);
            return;
        }
        level.setBlock(pos, state.setValue(BlockStateProperties.OPEN, open), Block.UPDATE_ALL);
        level.playSound(
            null,
            pos,
            open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE,
            SoundSource.BLOCKS,
            0.8F,
            1F
        );
    }

    private static String message(Operation operation) {
        return "terminal.atomicdawn.action.door." + operation.getSerializedName();
    }
}
