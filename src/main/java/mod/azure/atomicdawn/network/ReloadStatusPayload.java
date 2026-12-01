package mod.azure.atomicdawn.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

import mod.azure.atomicdawn.AtomicDawn;

public record ReloadStatusPayload(
    int durationTicks,
    int phase,
    int phaseTicks
) implements CustomPacketPayload {

    public static final Type<ReloadStatusPayload> TYPE = new Type<>(AtomicDawn.id("reload_status"));

    public static final int MAGAZINE = 1, START = 2, INSERT = 3, END = 4, EMPTY = 5;

    public static final StreamCodec<ByteBuf, ReloadStatusPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        ReloadStatusPayload::durationTicks,
        ByteBufCodecs.VAR_INT,
        ReloadStatusPayload::phase,
        ByteBufCodecs.VAR_INT,
        ReloadStatusPayload::phaseTicks,
        ReloadStatusPayload::new
    );

    public static final ReloadStatusPayload IDLE = new ReloadStatusPayload(0, 0, 0);

    public static ReloadStatusPayload phase(int phase, int ticks) {
        return new ReloadStatusPayload(-1, phase, ticks);
    }

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
