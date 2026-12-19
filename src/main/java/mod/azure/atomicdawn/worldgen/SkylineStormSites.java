package mod.azure.atomicdawn.worldgen;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.network.SkylineStormPayload;

@EventBusSubscriber(modid = AtomicDawn.MOD_ID)
public final class SkylineStormSites {

    public record Site(
        double x,
        double z,
        float radius
    ) {}

    private record Result(
        @Nullable Site site,
        boolean complete
    ) {}

    private record Sent(
        ResourceKey<Level> dimension,
        @Nullable Site site
    ) {}

    private static final Result PENDING = new Result(null, false);

    private static final Result NONE = new Result(null, true);

    private static final Map<ResourceKey<Level>, LevelCache> CACHES = new HashMap<>();

    private static final Map<UUID, Sent> SENT = new HashMap<>();

    private SkylineStormSites() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if ((player.tickCount + player.getId()) % 20 != 0) {
            return;
        }
        var result = find(level, player.blockPosition());
        if (!result.complete()) {
            return;
        }
        var sent = new Sent(level.dimension(), result.site());
        if (sent.equals(SENT.get(player.getUUID()))) {
            return;
        }
        SENT.put(player.getUUID(), sent);
        var site = result.site();
        PacketDistributor.sendToPlayer(
            player,
            site == null
                ? new SkylineStormPayload(false, 0.0, 0.0, 0F)
                : new SkylineStormPayload(true, site.x(), site.z(), site.radius())
        );
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SENT.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        CACHES.clear();
        SENT.clear();
    }

    private static Result find(ServerLevel level, BlockPos origin) {
        var cache = CACHES.computeIfAbsent(level.dimension(), ignored -> new LevelCache());
        var budget = new int[] { 96 };
        var originX = Math.floorDiv(origin.getX(), 32);
        var originZ = Math.floorDiv(origin.getZ(), 32);
        for (var r = 0; r <= 20; r++) {
            var incomplete = false;
            var best = Long.MIN_VALUE;
            var bestDistance = Double.MAX_VALUE;
            for (var dx = -r; dx <= r; dx++) {
                for (var dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    var value = cell(level, cache, originX + dx, originZ + dz, budget);
                    if (value < 0) {
                        incomplete = true;
                    } else if (value == 1) {
                        var distance = (double) dx * dx + (double) dz * dz;
                        if (distance < bestDistance) {
                            bestDistance = distance;
                            best = key(originX + dx, originZ + dz);
                        }
                    }
                }
            }
            if (best != Long.MIN_VALUE) {
                var site = component(level, cache, best, budget);
                return site == null ? PENDING : new Result(site, true);
            }
            if (incomplete) {
                return PENDING;
            }
        }
        return NONE;
    }

    private static @Nullable Site component(ServerLevel level, LevelCache cache, long start, int[] budget) {
        var known = cache.sites.get(start);
        if (known != null) {
            return known;
        }
        var queue = new LongArrayFIFOQueue();
        var visited = new LongOpenHashSet();
        var members = new LongArrayList();
        queue.enqueue(start);
        visited.add(start);
        while (!queue.isEmpty() && members.size() < 2048) {
            var current = queue.dequeueLong();
            members.add(current);
            var x = cellX(current);
            var z = cellZ(current);
            for (var dx = -4; dx <= 4; dx++) {
                for (var dz = -4; dz <= 4; dz++) {
                    if ((dx == 0 && dz == 0) || dx * dx + dz * dz > 4 * 4) {
                        continue;
                    }
                    var nx = x + dx;
                    var nz = z + dz;
                    var neighbor = key(nx, nz);
                    if (visited.contains(neighbor)) {
                        continue;
                    }
                    var value = cell(level, cache, nx, nz, budget);
                    if (value < 0) {
                        return null;
                    }
                    visited.add(neighbor);
                    if (value == 1) {
                        queue.enqueue(neighbor);
                    }
                }
            }
        }
        var sumX = 0.0;
        var sumZ = 0.0;
        for (var i = 0; i < members.size(); i++) {
            sumX += center(cellX(members.getLong(i)));
            sumZ += center(cellZ(members.getLong(i)));
        }
        var centerX = sumX / members.size();
        var centerZ = sumZ / members.size();
        var radius = 0.0;
        for (var i = 0; i < members.size(); i++) {
            var dx = center(cellX(members.getLong(i))) - centerX;
            var dz = center(cellZ(members.getLong(i))) - centerZ;
            radius = Math.max(radius, Math.sqrt(dx * dx + dz * dz));
        }
        var site = new Site(centerX, centerZ, (float) (radius + 32 * 0.5));
        for (var i = 0; i < members.size(); i++) {
            cache.sites.put(members.getLong(i), site);
        }
        return site;
    }

    private static int cell(ServerLevel level, LevelCache cache, int x, int z, int[] budget) {
        var key = key(x, z);
        var value = cache.cells.get(key);
        if (value >= 0) {
            return value;
        }
        if (budget[0] <= 0) {
            return -1;
        }
        budget[0]--;
        var blockX = (int) center(x);
        var blockZ = (int) center(z);
        var probe = new BlockPos(blockX, level.getSeaLevel(), blockZ);
        boolean valley;
        if (SkylineStormEvents.hasChunkAt(level, probe)) {
            var y = level.getHeight(Heightmap.Types.WORLD_SURFACE, blockX, blockZ);
            valley = ADWorldgenUtil.biomeIs(level, probe.atY(y), ADBiomes.SKYLINE_VALLEY);
        } else {
            var y = ADWorldgenUtil.generatorHeight(level, blockX, blockZ, Heightmap.Types.WORLD_SURFACE_WG);
            valley = ADWorldgenUtil.uncachedNoiseBiome(level, blockX, y, blockZ).is(ADBiomes.SKYLINE_VALLEY);
        }
        value = (byte) (valley ? 1 : 0);
        cache.cells.put(key, value);
        return value;
    }

    private static double center(int cell) {
        return cell * 32D + 32D * 0.5;
    }

    private static long key(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    private static int cellX(long key) {
        return (int) (key >> 32);
    }

    private static int cellZ(long key) {
        return (int) key;
    }

    private static final class LevelCache {

        private final Long2ByteOpenHashMap cells = new Long2ByteOpenHashMap();

        private final Long2ObjectOpenHashMap<Site> sites = new Long2ObjectOpenHashMap<>();

        private LevelCache() {
            cells.defaultReturnValue((byte) -1);
        }
    }
}
