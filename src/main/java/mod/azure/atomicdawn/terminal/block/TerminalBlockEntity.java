package mod.azure.atomicdawn.terminal.block;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import mod.azure.atomicdawn.helper.ADSerialization;
import mod.azure.atomicdawn.registry.ADBlockEntities;
import mod.azure.atomicdawn.terminal.session.TerminalKey;
import mod.azure.atomicdawn.terminal.session.TerminalSessionManager;

public class TerminalBlockEntity extends BlockEntity {

    public static final int SCHEMA_VERSION = 1;

    public static final int MAX_BINDINGS = 64;

    private static final Codec<Map<String, GlobalPos>> BINDINGS_CODEC = Codec.unboundedMap(
        Codec.STRING,
        GlobalPos.CODEC
    );

    @Nullable
    private Identifier definitionId;

    private UUID terminalId = UUID.randomUUID();

    private boolean sharedUnlocked;

    private final Map<String, GlobalPos> bindings = new LinkedHashMap<>();

    private String customName = "";

    @Nullable
    private Boolean shownPowered;

    public TerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ADBlockEntities.TERMINAL.get(), pos, state);
    }

    public Optional<Identifier> definitionId() {
        return Optional.ofNullable(definitionId);
    }

    public void setDefinitionId(@Nullable Identifier definitionId) {
        this.definitionId = definitionId;
        setChanged();
    }

    public UUID terminalId() {
        return terminalId;
    }

    public boolean sharedUnlocked() {
        return sharedUnlocked;
    }

    public void setSharedUnlocked(boolean sharedUnlocked) {
        if (this.sharedUnlocked != sharedUnlocked) {
            this.sharedUnlocked = sharedUnlocked;
            setChanged();
        }
    }

    public String customName() {
        return customName;
    }

    public void setCustomName(String customName) {
        this.customName = customName == null ? "" : customName;
        setChanged();
    }

    public Map<String, GlobalPos> bindings() {
        return Map.copyOf(bindings);
    }

    public Optional<GlobalPos> binding(String name) {
        return Optional.ofNullable(bindings.get(name));
    }

    public boolean bind(String name, GlobalPos target) {
        if (!bindings.containsKey(name) && bindings.size() >= MAX_BINDINGS) {
            return false;
        }
        bindings.put(name, target);
        setChanged();
        return true;
    }

    public boolean unbind(String name) {
        if (bindings.remove(name) == null) {
            return false;
        }
        setChanged();
        return true;
    }

    public void resetIdentity() {
        terminalId = UUID.randomUUID();
        sharedUnlocked = false;
        setChanged();
    }

    public boolean powered() {
        var state = getBlockState();
        return !state.hasProperty(TerminalBlock.POWERED) || state.getValue(TerminalBlock.POWERED);
    }

    public Direction facing() {
        var state = getBlockState();
        return state.hasProperty(TerminalBlock.FACING) ? state.getValue(TerminalBlock.FACING) : Direction.NORTH;
    }

    public BlockPos relative(BlockPos offset) {
        var rotation = switch (facing()) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        return worldPosition.offset(offset.rotate(rotation));
    }

    public @Nullable TerminalKey key() {
        if (level == null) {
            return null;
        }
        return new TerminalKey(terminalId, level.dimension(), worldPosition);
    }

    @Override
    protected void loadAdditional(@NotNull ValueInput input) {
        super.loadAdditional(input);
        definitionId = ADSerialization.read(input, "definition", Identifier.CODEC).orElse(null);
        terminalId = ADSerialization.read(input, "terminal_id", UUIDUtil.CODEC).orElseGet(UUID::randomUUID);
        sharedUnlocked = ADSerialization.getBoolean(input, "shared_unlocked", false);
        customName = ADSerialization.getString(input, "custom_name", "");
        bindings.clear();
        ADSerialization.read(input, "bindings", BINDINGS_CODEC).ifPresent(bindings::putAll);
    }

    @Override
    protected void saveAdditional(@NotNull ValueOutput output) {
        super.saveAdditional(output);
        ADSerialization.store(output, "schema_version", Codec.INT, SCHEMA_VERSION);
        if (definitionId != null) {
            ADSerialization.store(output, "definition", Identifier.CODEC, definitionId);
        }
        ADSerialization.store(output, "terminal_id", UUIDUtil.CODEC, terminalId);
        if (sharedUnlocked) {
            ADSerialization.store(output, "shared_unlocked", Codec.BOOL, true);
        }
        if (!customName.isEmpty()) {
            ADSerialization.store(output, "custom_name", Codec.STRING, customName);
        }
        if (!bindings.isEmpty()) {
            ADSerialization.store(output, "bindings", BINDINGS_CODEC, Map.copyOf(bindings));
        }
    }

    @Override
    public void setRemoved() {
        if (level != null && !level.isClientSide()) {
            TerminalSessionManager.invalidate(level.dimension(), worldPosition);
        }
        super.setRemoved();
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, TerminalBlockEntity terminal) {
        var powered = terminal.powered();
        if (terminal.shownPowered == null || terminal.shownPowered != powered) {
            terminal.shownPowered = powered;
            TerminalAnimations.power(terminal, powered);
        }
    }
}
