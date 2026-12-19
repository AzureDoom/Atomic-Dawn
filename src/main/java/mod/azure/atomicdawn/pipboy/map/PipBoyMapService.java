package mod.azure.atomicdawn.pipboy.map;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.IntBinaryOperator;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.mixin.ChunkMapAccessor;
import mod.azure.atomicdawn.mixin.ServerChunkCacheAccessor;
import mod.azure.atomicdawn.network.ADNetwork;
import mod.azure.atomicdawn.network.PipBoyMapRequestPayload;
import mod.azure.atomicdawn.network.PipBoyMapTilePayload;

public final class PipBoyMapService {

    private static final int MAX_CHUNK = 1_875_000;

    private static final int MAX_PENDING = 32;

    private static final int MAX_PLAYER_PENDING = 8;

    private static final Map<MinecraftServer, ServerBudget> SERVERS = new WeakHashMap<>();

    private static final class ServerBudget {

        private final Map<ServerPlayer, Budget> players = new WeakHashMap<>();

        private long window = System.nanoTime();

        private int requests;

        private int pending;
    }

    private PipBoyMapService() {}

    private static final class Budget {

        private long window = System.nanoTime();

        private int requests;

        private int pending;
    }

    public static void request(ServerPlayer player, PipBoyMapRequestPayload request) {
        var level = player.level();
        if (
            !AtomicDawn.CONFIG.common.pipboy.general.PIPBOY_ENABLED
                || !AtomicDawn.CONFIG.common.pipboy.features.PIPBOY_ENABLE_MAP
                || player.isSpectator()
                || !level.dimension().identifier().equals(request.dimension())
                || Math.abs((long) request.chunkX()) >= MAX_CHUNK
                || Math.abs((long) request.chunkZ()) >= MAX_CHUNK
        ) {
            return;
        }
        var ceiling = level.dimensionType().hasCeiling();
        if (
            ceiling
                ? request.slice() < level.getMinY() || request.slice() >= level.getMaxY()
                : request.slice() != PipBoyMapRequestPayload.SURFACE
        ) {
            return;
        }
        var now = System.nanoTime();
        var server = level.getServer();
        var global = SERVERS.computeIfAbsent(server, ignored -> new ServerBudget());
        var budget = global.players.computeIfAbsent(player, ignored -> new Budget());
        if (now - global.window >= 50_000_000L) {
            global.window = now;
            global.requests = 0;
        }
        if (now - budget.window >= 50_000_000L) {
            budget.window = now;
            budget.requests = 0;
        }
        if (
            global.pending >= MAX_PENDING || budget.pending >= MAX_PLAYER_PENDING
                || budget.requests >= 4 || global.requests >= 8
        ) {
            return;
        }
        budget.requests++;
        global.requests++;
        var pos = new ChunkPos(request.chunkX(), request.chunkZ());
        var source = level.getChunkSource();
        var loaded = source.getChunkNow(request.chunkX(), request.chunkZ());
        if (loaded != null) {
            var samples = new int[0];
            try {
                samples = sample(
                    level,
                    pos,
                    request.slice(),
                    loaded::getBlockState,
                    (x, z) -> loaded.getHeight(Heightmap.Types.WORLD_SURFACE, x, z)
                );
            } catch (RuntimeException ignored) {
                samples = new int[0];
            }
            send(player, request, samples);
            return;
        }

        global.pending++;
        budget.pending++;
        var storage = ((ServerChunkCacheAccessor) source).atomicdawn$getChunkMap();
        try {
            ((ChunkMapAccessor) storage).atomicdawn$readChunk(pos).whenComplete((data, error) -> server.execute(() -> {
                global.pending--;
                budget.pending--;
                if (player.hasDisconnected() || player.level() != level) {
                    return;
                }
                var samples = new int[0];
                try {
                    if (error == null && data.isPresent()) {
                        var chunk = SerializableChunkData.parse(level, level.palettedContainerFactory(), data.get());
                        if (chunk != null && chunk.chunkStatus() == ChunkStatus.FULL) {
                            samples = sampleStored(level, pos, request.slice(), chunk);
                        }
                    }
                } catch (RuntimeException ignored) {
                    samples = new int[0];
                }
                send(player, request, samples);
            })
            );
        } catch (RuntimeException ignored) {
            global.pending--;
            budget.pending--;
            send(player, request, new int[0]);
        }
    }

    private static void send(ServerPlayer player, PipBoyMapRequestPayload request, int[] samples) {
        ADNetwork.sendTo(player, new PipBoyMapTilePayload(request, samples));
    }

    private static int[] sampleStored(ServerLevel level, ChunkPos pos, int slice, SerializableChunkData chunk) {
        Map<Integer, LevelChunkSection> sections = new HashMap<>();
        var highest = level.getMinY();
        for (var entry : chunk.sectionData()) {
            var section = entry.chunkSection();
            if (section != null && !section.hasOnlyAir()) {
                sections.put(entry.y(), section);
                highest = Math.max(highest, (entry.y() << 4) + 15);
            }
        }
        var raw = chunk.heightmaps().get(Heightmap.Types.WORLD_SURFACE);
        var bits = Integer.SIZE - Integer.numberOfLeadingZeros(level.getHeight());
        var storage = raw == null ? null : new SimpleBitStorage(bits, 256, raw);
        var top = highest;
        return sample(
            level,
            pos,
            slice,
            block -> {
                var section = sections.get(block.getY() >> 4);
                return section == null
                    ? Blocks.AIR.defaultBlockState()
                    : section.getBlockState(block.getX() & 15, block.getY() & 15, block.getZ() & 15);
            },
            (x, z) -> storage == null ? top : level.getMinY() + storage.get(z * 16 + x) - 1
        );
    }

    private static int[] sample(
        ServerLevel level,
        ChunkPos pos,
        int slice,
        Function<BlockPos, BlockState> blocks,
        IntBinaryOperator surface
    ) {
        var samples = new int[PipBoyMapTilePayload.SIZE];
        var cursor = new BlockPos.MutableBlockPos();
        for (var z = 0; z < 16; z++) {
            for (var x = 0; x < 16; x++) {
                var ceiling = slice != PipBoyMapRequestPayload.SURFACE;
                var top = Math.min(level.getMaxY() - 1, ceiling ? slice + 2 : surface.applyAsInt(x, z));
                var bottom = Math.max(level.getMinY(), ceiling ? top - 63 : level.getMinY());
                var airAbove = false;
                for (var y = top; y >= bottom; y--) {
                    cursor.set(pos.getMinBlockX() + x, y, pos.getMinBlockZ() + z);
                    var state = blocks.apply(cursor);
                    if (ceiling && (state.isAir() || !airAbove)) {
                        airAbove = state.isAir();
                        continue;
                    }
                    var color = state.getMapColor(EmptyBlockGetter.INSTANCE, cursor);
                    if (color != MapColor.NONE) {
                        samples[z * 16 + x] = y << 8 | color.id;
                        break;
                    }
                    if (ceiling) {
                        break;
                    }
                }
            }
        }
        return samples;
    }
}
