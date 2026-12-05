package mod.azure.atomicdawn.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

import mod.azure.atomicdawn.AtomicDawn;

public record TerminalResultPayload(
    int token,
    boolean success,
    String messageKey,
    String argument
) implements CustomPacketPayload {

    public static final Type<TerminalResultPayload> TYPE = new Type<>(AtomicDawn.id("terminal_result"));

    public static final StreamCodec<ByteBuf, TerminalResultPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.INT,
        TerminalResultPayload::token,
        ByteBufCodecs.BOOL,
        TerminalResultPayload::success,
        ByteBufCodecs.stringUtf8(128),
        TerminalResultPayload::messageKey,
        ByteBufCodecs.stringUtf8(64),
        TerminalResultPayload::argument,
        TerminalResultPayload::new
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
