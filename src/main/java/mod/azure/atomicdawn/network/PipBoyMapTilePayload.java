package mod.azure.atomicdawn.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

import mod.azure.atomicdawn.AtomicDawn;

public record PipBoyMapTilePayload(
    PipBoyMapRequestPayload request,
    int[] samples
) implements CustomPacketPayload {

    public static final int SIZE = 16 * 16;

    public static final Type<PipBoyMapTilePayload> TYPE = new Type<>(AtomicDawn.id("pipboy_map_tile"));

    public static final StreamCodec<ByteBuf, PipBoyMapTilePayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> {
            PipBoyMapRequestPayload.STREAM_CODEC.encode(buf, payload.request());
            var available = payload.samples().length == SIZE;
            buf.writeBoolean(available);
            if (available) {
                for (var sample : payload.samples()) {
                    buf.writeInt(sample);
                }
            }
        },
        buf -> {
            var request = PipBoyMapRequestPayload.STREAM_CODEC.decode(buf);
            var samples = new int[buf.readBoolean() ? SIZE : 0];
            for (var i = 0; i < samples.length; i++) {
                samples[i] = buf.readInt();
            }
            return new PipBoyMapTilePayload(request, samples);
        }
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
