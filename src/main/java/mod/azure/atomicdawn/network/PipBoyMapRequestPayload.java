package mod.azure.atomicdawn.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.NotNull;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.pipboy.map.PipBoyMapService;

public record PipBoyMapRequestPayload(
    Identifier dimension,
    int chunkX,
    int chunkZ,
    int slice
) implements CustomPacketPayload {

    public static final int SURFACE = Integer.MIN_VALUE;

    public static final Type<PipBoyMapRequestPayload> TYPE = new Type<>(AtomicDawn.id("pipboy_map_request"));

    public static final StreamCodec<ByteBuf, PipBoyMapRequestPayload> STREAM_CODEC = StreamCodec.composite(
        Identifier.STREAM_CODEC,
        PipBoyMapRequestPayload::dimension,
        ByteBufCodecs.INT,
        PipBoyMapRequestPayload::chunkX,
        ByteBufCodecs.INT,
        PipBoyMapRequestPayload::chunkZ,
        ByteBufCodecs.INT,
        PipBoyMapRequestPayload::slice,
        PipBoyMapRequestPayload::new
    );

    @Override
    public @NotNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void handleOnServer(PipBoyMapRequestPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            PipBoyMapService.request(player, payload);
        }
    }
}
