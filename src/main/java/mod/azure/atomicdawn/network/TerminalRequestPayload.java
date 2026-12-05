package mod.azure.atomicdawn.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.terminal.TerminalService;

public record TerminalRequestPayload(
    int token,
    Action action,
    int index
) implements CustomPacketPayload {

    public enum Action {

        NAVIGATE,
        BACK,
        ACTION,
        GUESS_WORD,
        GUESS_BRACKET,
        RETRY,
        CLOSE;

        private static final Action[] VALUES = values();

        static Action byIndex(int index) {
            return VALUES[Math.floorMod(index, VALUES.length)];
        }
    }

    public static final Type<TerminalRequestPayload> TYPE = new Type<>(AtomicDawn.id("terminal_request"));

    public static final StreamCodec<ByteBuf, TerminalRequestPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.INT,
        TerminalRequestPayload::token,
        ByteBufCodecs.VAR_INT.map(Action::byIndex, Action::ordinal),
        TerminalRequestPayload::action,
        ByteBufCodecs.VAR_INT,
        TerminalRequestPayload::index,
        TerminalRequestPayload::new
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handleOnServer(TerminalRequestPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            TerminalService.request(player, payload);
        }
    }
}
