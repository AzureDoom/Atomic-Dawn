package mod.azure.atomicdawn.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

import mod.azure.atomicdawn.AtomicDawn;

public record DynamicLightPayload(
    int entityId,
    Vec3 position,
    int strength,
    int duration,
    int color
) implements CustomPacketPayload {

    public static final Type<DynamicLightPayload> TYPE = new Type<>(AtomicDawn.id("dynamic_light"));

    public static final StreamCodec<ByteBuf, DynamicLightPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        DynamicLightPayload::entityId,
        Vec3.STREAM_CODEC,
        DynamicLightPayload::position,
        ByteBufCodecs.VAR_INT,
        DynamicLightPayload::strength,
        ByteBufCodecs.VAR_INT,
        DynamicLightPayload::duration,
        ByteBufCodecs.INT,
        DynamicLightPayload::color,
        DynamicLightPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
