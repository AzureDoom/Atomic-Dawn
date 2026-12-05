package mod.azure.atomicdawn.terminal.session;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import mod.azure.atomicdawn.network.ADNetwork;
import mod.azure.atomicdawn.network.TerminalClosePayload;

public final class TerminalSessionManager {

    private static final int CHECK_INTERVAL = 10;

    private static final Map<UUID, TerminalSession> SESSIONS = new ConcurrentHashMap<>();

    @Nullable
    private static MinecraftServer server;

    private TerminalSessionManager() {}

    public interface Validator {

        @Nullable
        String check(ServerPlayer player, TerminalSession session);
    }

    public static TerminalSession create(
        ServerPlayer player,
        TerminalKey key,
        Identifier definitionId,
        int generation,
        TerminalSession.State state
    ) {
        server = player.level().getServer();
        var token = player.getRandom().nextInt();
        if (token == 0) {
            token = 1;
        }
        var session = new TerminalSession(
            token,
            player.getUUID(),
            key,
            definitionId,
            generation,
            state,
            player.level().getServer().getTickCount()
        );
        SESSIONS.put(player.getUUID(), session);
        return session;
    }

    public static @Nullable TerminalSession get(ServerPlayer player) {
        return SESSIONS.get(player.getUUID());
    }

    public static void remove(ServerPlayer player) {
        SESSIONS.remove(player.getUUID());
    }

    public static void forget(UUID player) {
        SESSIONS.remove(player);
    }

    public static void close(ServerPlayer player, String reasonKey) {
        var session = SESSIONS.remove(player.getUUID());
        if (session != null) {
            ADNetwork.sendTo(player, new TerminalClosePayload(session.token(), reasonKey));
        }
    }

    public static void close(ServerPlayer player, TerminalSession session, String reasonKey) {
        SESSIONS.remove(player.getUUID(), session);
        ADNetwork.sendTo(player, new TerminalClosePayload(session.token(), reasonKey));
    }

    public static void invalidate(ResourceKey<Level> dimension, BlockPos pos) {
        if (SESSIONS.isEmpty()) {
            return;
        }
        for (var session : new ArrayList<>(SESSIONS.values())) {
            if (session.dimension().equals(dimension) && session.pos().equals(pos)) {
                closeById(session, "terminal.atomicdawn.offline");
            }
        }
    }

    public static void invalidate(TerminalKey key, String reasonKey) {
        for (var session : new ArrayList<>(SESSIONS.values())) {
            if (session.key().equals(key)) {
                closeById(session, reasonKey);
            }
        }
    }

    public static void invalidateAll(String reasonKey) {
        for (var session : new ArrayList<>(SESSIONS.values())) {
            closeById(session, reasonKey);
        }
    }

    private static void closeById(TerminalSession session, String reasonKey) {
        if (!SESSIONS.remove(session.player(), session)) {
            return;
        }
        var current = server;
        if (current == null) {
            return;
        }
        var player = current.getPlayerList().getPlayer(session.player());
        if (player != null) {
            ADNetwork.sendTo(player, new TerminalClosePayload(session.token(), reasonKey));
        }
    }

    public static void tick(MinecraftServer current, Validator validator) {
        server = current;
        if (SESSIONS.isEmpty() || current.getTickCount() % CHECK_INTERVAL != 0) {
            return;
        }
        for (var session : new ArrayList<>(SESSIONS.values())) {
            var player = current.getPlayerList().getPlayer(session.player());
            if (player == null) {
                SESSIONS.remove(session.player(), session);
                continue;
            }
            var reason = validator.check(player, session);
            if (reason != null) {
                close(player, session, reason);
            }
        }
    }

    public static int count() {
        return SESSIONS.size();
    }

    public static void clear() {
        SESSIONS.clear();
        server = null;
    }
}
