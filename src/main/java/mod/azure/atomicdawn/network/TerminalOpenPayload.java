package mod.azure.atomicdawn.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.terminal.definition.TerminalText;

public record TerminalOpenPayload(
    int token,
    TerminalText title,
    TerminalText header,
    int securityLevel
) implements CustomPacketPayload {

    public static final Type<TerminalOpenPayload> TYPE = new Type<>(AtomicDawn.id("terminal_open"));

    public static final StreamCodec<ByteBuf, TerminalOpenPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.INT,
        TerminalOpenPayload::token,
        TerminalText.STREAM_CODEC,
        TerminalOpenPayload::title,
        TerminalText.STREAM_CODEC,
        TerminalOpenPayload::header,
        ByteBufCodecs.VAR_INT,
        TerminalOpenPayload::securityLevel,
        TerminalOpenPayload::new
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
