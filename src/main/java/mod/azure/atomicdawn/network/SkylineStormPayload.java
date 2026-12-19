package mod.azure.atomicdawn.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

import mod.azure.atomicdawn.AtomicDawn;

public record SkylineStormPayload(
    boolean present,
    double x,
    double z,
    float radius
) implements CustomPacketPayload {

    public static final Type<SkylineStormPayload> TYPE = new Type<>(AtomicDawn.id("skyline_storm"));

    public static final StreamCodec<ByteBuf, SkylineStormPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL,
        SkylineStormPayload::present,
        ByteBufCodecs.DOUBLE,
        SkylineStormPayload::x,
        ByteBufCodecs.DOUBLE,
        SkylineStormPayload::z,
        ByteBufCodecs.FLOAT,
        SkylineStormPayload::radius,
        SkylineStormPayload::new
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
