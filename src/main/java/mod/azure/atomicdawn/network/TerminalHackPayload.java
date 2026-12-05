package mod.azure.atomicdawn.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

import java.util.List;

import mod.azure.atomicdawn.AtomicDawn;

public record TerminalHackPayload(
    int token,
    Status status,
    Board board,
    Progress progress,
    List<LogEntry> log
) implements CustomPacketPayload {

    public enum Status {

        STARTED,
        LIKENESS,
        DUD_REMOVED,
        ATTEMPTS_RESET,
        INVALID,
        LOCKED_OUT,
        SUCCESS,
        DENIED;

        private static final Status[] VALUES = values();

        static Status byIndex(int index) {
            return VALUES[Math.floorMod(index, VALUES.length)];
        }
    }

    public record Board(
        String dump,
        List<Integer> words,
        List<Integer> brackets,
        int wordLength,
        int address
    ) {

        public static final Board EMPTY = new Board("", List.of(), List.of(), 0, 0);

        public static final StreamCodec<ByteBuf, Board> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(512),
            Board::dump,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(64)),
            Board::words,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(512)),
            Board::brackets,
            ByteBufCodecs.VAR_INT,
            Board::wordLength,
            ByteBufCodecs.VAR_INT,
            Board::address,
            Board::new
        );
    }

    public record Progress(
        int attemptsLeft,
        int maxAttempts,
        int lockoutSeconds,
        int requiredTier
    ) {

        public static final StreamCodec<ByteBuf, Progress> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            Progress::attemptsLeft,
            ByteBufCodecs.VAR_INT,
            Progress::maxAttempts,
            ByteBufCodecs.VAR_INT,
            Progress::lockoutSeconds,
            ByteBufCodecs.VAR_INT,
            Progress::requiredTier,
            Progress::new
        );
    }

    public record LogEntry(
        int kind,
        String text,
        int value
    ) {

        public static final StreamCodec<ByteBuf, LogEntry> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            LogEntry::kind,
            ByteBufCodecs.stringUtf8(32),
            LogEntry::text,
            ByteBufCodecs.VAR_INT,
            LogEntry::value,
            LogEntry::new
        );
    }

    public static final Type<TerminalHackPayload> TYPE = new Type<>(AtomicDawn.id("terminal_hack"));

    public static final StreamCodec<ByteBuf, TerminalHackPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.INT,
        TerminalHackPayload::token,
        ByteBufCodecs.VAR_INT.map(Status::byIndex, Status::ordinal),
        TerminalHackPayload::status,
        Board.STREAM_CODEC,
        TerminalHackPayload::board,
        Progress.STREAM_CODEC,
        TerminalHackPayload::progress,
        LogEntry.STREAM_CODEC.apply(ByteBufCodecs.list(64)),
        TerminalHackPayload::log,
        TerminalHackPayload::new
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
