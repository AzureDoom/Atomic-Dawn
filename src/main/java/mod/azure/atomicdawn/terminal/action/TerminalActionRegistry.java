package mod.azure.atomicdawn.terminal.action;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import mod.azure.atomicdawn.AtomicDawn;

public final class TerminalActionRegistry {

    private static final Map<Identifier, TerminalActionType<?>> TYPES = new LinkedHashMap<>();

    public static final TerminalActionType<DoorControlAction.Config> DOOR_CONTROL = register(
        AtomicDawn.id("door_control"),
        DoorControlAction.Config.class,
        DoorControlAction.Config.CODEC,
        new DoorControlAction()
    );

    public static final TerminalActionType<RedstoneControlAction.Config> REDSTONE_CONTROL = register(
        AtomicDawn.id("redstone_control"),
        RedstoneControlAction.Config.class,
        RedstoneControlAction.Config.CODEC,
        new RedstoneControlAction()
    );

    public static final TerminalActionType<QuestEventAction.Config> QUEST_EVENT = register(
        AtomicDawn.id("quest_event"),
        QuestEventAction.Config.class,
        QuestEventAction.Config.CODEC,
        new QuestEventAction()
    );

    public static final TerminalActionType<PipBoyDiscoveryAction.Config> PIPBOY_DISCOVERY = register(
        AtomicDawn.id("pipboy_discovery"),
        PipBoyDiscoveryAction.Config.class,
        PipBoyDiscoveryAction.Config.CODEC,
        new PipBoyDiscoveryAction()
    );

    public static final TerminalActionType<HolotapeAccessAction.Config> HOLOTAPE_ACCESS = register(
        AtomicDawn.id("holotape_access"),
        HolotapeAccessAction.Config.class,
        HolotapeAccessAction.Config.CODEC,
        new HolotapeAccessAction()
    );

    public static final Codec<TerminalActionConfig> CODEC = Identifier.CODEC.partialDispatch(
        "type",
        config -> DataResult.success(config.type().id()),
        TerminalActionRegistry::codec
    );

    private TerminalActionRegistry() {}

    public static synchronized <C extends TerminalActionConfig> TerminalActionType<C> register(
        Identifier id,
        Class<C> configClass,
        MapCodec<C> codec,
        TerminalAction<C> handler
    ) {
        var type = new TerminalActionType<>(id, configClass, codec, handler);
        if (TYPES.putIfAbsent(id, type) != null) {
            throw new IllegalStateException("Duplicate terminal action type " + id);
        }
        return type;
    }

    private static DataResult<MapCodec<? extends TerminalActionConfig>> codec(Identifier id) {
        var type = TYPES.get(id);
        if (type == null) {
            return DataResult.error(() -> "unregistered terminal action type '" + id + "'");
        }
        return DataResult.success(type.codec());
    }

    public static Collection<Identifier> ids() {
        return List.copyOf(TYPES.keySet());
    }

    public static TerminalActionResult execute(TerminalActionContext context, TerminalActionConfig config) {
        return config.type().execute(context, config);
    }
}
