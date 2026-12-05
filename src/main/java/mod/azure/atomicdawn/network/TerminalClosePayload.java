package mod.azure.atomicdawn.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

import mod.azure.atomicdawn.AtomicDawn;

public record TerminalClosePayload(
    int token,
    String reasonKey
) implements CustomPacketPayload {

    public static final Type<TerminalClosePayload> TYPE = new Type<>(AtomicDawn.id("terminal_close"));

    public static final StreamCodec<ByteBuf, TerminalClosePayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.INT,
        TerminalClosePayload::token,
        ByteBufCodecs.stringUtf8(128),
        TerminalClosePayload::reasonKey,
        TerminalClosePayload::new
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
