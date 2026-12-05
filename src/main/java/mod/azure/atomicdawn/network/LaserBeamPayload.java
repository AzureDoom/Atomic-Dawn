package mod.azure.atomicdawn.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

import mod.azure.atomicdawn.AtomicDawn;

public record LaserBeamPayload(
    int shooterId,
    Vec3 start,
    Vec3 end,
    int color,
    float size
) implements CustomPacketPayload {

    public static final Type<LaserBeamPayload> TYPE = new Type<>(AtomicDawn.id("laser_beam"));

    public static final StreamCodec<ByteBuf, LaserBeamPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        LaserBeamPayload::shooterId,
        Vec3.STREAM_CODEC,
        LaserBeamPayload::start,
        Vec3.STREAM_CODEC,
        LaserBeamPayload::end,
        ByteBufCodecs.INT,
        LaserBeamPayload::color,
        ByteBufCodecs.FLOAT,
        LaserBeamPayload::size,
        LaserBeamPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
