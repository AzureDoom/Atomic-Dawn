package mod.azure.atomicdawn.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

import java.util.List;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.terminal.definition.TerminalDefinitionValidator;
import mod.azure.atomicdawn.terminal.definition.TerminalText;

public record TerminalPagePayload(
    int token,
    TerminalText title,
    List<TerminalText> body,
    List<Entry> entries,
    boolean canGoBack
) implements CustomPacketPayload {

    public record Entry(
        TerminalText label,
        boolean action
    ) {

        public static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
            TerminalText.STREAM_CODEC,
            Entry::label,
            ByteBufCodecs.BOOL,
            Entry::action,
            Entry::new
        );
    }

    public static final Type<TerminalPagePayload> TYPE = new Type<>(AtomicDawn.id("terminal_page"));

    public static final StreamCodec<ByteBuf, TerminalPagePayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.INT,
        TerminalPagePayload::token,
        TerminalText.STREAM_CODEC,
        TerminalPagePayload::title,
        TerminalText.STREAM_CODEC.apply(ByteBufCodecs.list(TerminalDefinitionValidator.MAX_BODY_LINES)),
        TerminalPagePayload::body,
        Entry.STREAM_CODEC.apply(ByteBufCodecs.list(TerminalDefinitionValidator.MAX_ENTRIES)),
        TerminalPagePayload::entries,
        ByteBufCodecs.BOOL,
        TerminalPagePayload::canGoBack,
        TerminalPagePayload::new
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
