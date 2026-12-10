package mod.azure.atomicdawn.client.effect;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

public final class RgbLightVolume {

    static final int SIZE = 64;

    private static final int HEADER = 16;

    private static final int BYTES = HEADER + SIZE * SIZE * SIZE * 4;

    private static final int USAGE = 264;

    private static volatile Volume volume;

    private static Volume uploaded;

    private static GpuBuffer buffer;

    private static final ByteBuffer HEADER_BYTES = ByteBuffer.allocateDirect(HEADER).order(ByteOrder.LITTLE_ENDIAN);

    record Volume(
        BlockPos origin,
        byte[] cells
    ) {}

    private RgbLightVolume() {}

    private static BlockPos origin() {
        var player = Minecraft.getInstance().player;
        if (player == null) {
            return BlockPos.ZERO;
        }
        var pos = player.blockPosition();
        return new BlockPos((pos.getX() & ~7) - SIZE / 2, (pos.getY() & ~7) - SIZE / 2, (pos.getZ() & ~7) - SIZE / 2);
    }

    static boolean needsUpdate(ClientLevel level) {
        var current = volume;
        return LightingBackend.rgbVolume() && current != null && !current.origin().equals(origin());
    }

    static void update(ClientLevel level, List<DynamicLights.Source> sources) {
        if (!LightingBackend.rgbVolume() || sources.isEmpty()) {
            clear();
            return;
        }
        var origin = origin();
        var cells = new byte[SIZE * SIZE * SIZE * 4];
        for (int channel = 0; channel < 3; channel++) {
            int shift = (2 - channel) * 8;
            var emitters = new ArrayList<DynamicLights.Source>();
            for (var source : sources) {
                int component = (source.color() >>> shift) & 255;
                int strength = Math.round(source.strength() * component / 255F);
                if (strength > 0) {
                    emitters.add(new DynamicLights.Source(source.pos(), strength, source.color()));
                }
            }
            var light = DynamicLights.propagate(level, emitters);
            for (var entry : light.long2ByteEntrySet()) {
                var pos = BlockPos.of(entry.getLongKey());
                int x = pos.getX() - origin.getX();
                int y = pos.getY() - origin.getY();
                int z = pos.getZ() - origin.getZ();
                if (x >= 0 && x < SIZE && y >= 0 && y < SIZE && z >= 0 && z < SIZE) {
                    int index = (x + SIZE * (z + SIZE * y)) * 4;
                    cells[index + channel] = (byte) (entry.getByteValue() * 17);
                }
            }
        }
        volume = new Volume(origin, cells);
    }

    static Volume snapshot() {
        return volume;
    }

    public static void clear() {
        volume = null;
    }

    public static void upload(Vec3 camera) {
        var current = (LightingBackend.nativeRgb() || LightingBackend.sodiumRgb()) ? volume : null;
        ensureBuffer();
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        if (current != null && current != uploaded) {
            var data = ByteBuffer.allocateDirect(current.cells().length);
            data.put(current.cells()).flip();
            encoder.writeToBuffer(buffer.slice(HEADER, current.cells().length), data);
        }
        HEADER_BYTES.clear();
        if (current == null) {
            putHeader(0, 0, 0, 0);
        } else {
            putHeader(
                current.origin().getX() - camera.x,
                current.origin().getY() - camera.y,
                current.origin().getZ() - camera.z,
                SIZE
            );
        }
        HEADER_BYTES.flip();
        encoder.writeToBuffer(buffer.slice(0, HEADER), HEADER_BYTES);
        uploaded = current;
    }

    private static void putHeader(double x, double y, double z, int size) {
        for (double value : new double[] { x, y, z, size }) {
            HEADER_BYTES.putInt((int) Math.clamp(Math.round(value * 256) + 8388608L, 0L, 16777215L));
        }
    }

    private static void ensureBuffer() {
        if (buffer == null || buffer.isClosed()) {
            buffer = RenderSystem.getDevice().createBuffer(() -> "Atomic Dawn RGB light volume", USAGE, (long) BYTES);
            uploaded = null;
            HEADER_BYTES.clear();
            putHeader(0, 0, 0, 0);
            HEADER_BYTES.flip();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(0, HEADER), HEADER_BYTES);
        }
    }

    public static GpuBuffer bind() {
        ensureBuffer();
        return buffer;
    }
}
