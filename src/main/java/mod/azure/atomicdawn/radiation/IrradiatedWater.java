package mod.azure.atomicdawn.radiation;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.NeoForgeMod;

import java.util.ArrayList;
import java.util.function.Predicate;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADRegistryUtil;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;

public final class IrradiatedWater {

    public static final ResourceKey<Biome> POOL = ResourceKey.create(
        Registries.BIOME,
        AtomicDawn.id("irradiated_pool")
    );

    public static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME, AtomicDawn.id("irradiated_water"));

    private IrradiatedWater() {}

    public static boolean isIrradiated(LevelReader level, BlockPos pos, FluidState fluid) {
        return fluid.is(FluidTags.WATER) && ADWorldgenUtil.biomeIs(level, pos, BIOMES);
    }

    public static float exposure(LivingEntity living, float rate) {
        var type = NeoForgeMod.WATER_TYPE.value();
        if (rate <= 0F || !living.isInFluidType(type)) {
            return 0F;
        }
        var level = living.level();
        if (
            living.isEyeInFluidType(type) && ADWorldgenUtil.biomeIs(
                level,
                BlockPos.containing(living.getEyePosition()),
                BIOMES
            )
        ) {
            return rate * 2F;
        }
        return ADWorldgenUtil.biomeIs(level, living.blockPosition(), BIOMES) ? rate : 0F;
    }

    public static Mask mask() {
        return new Mask();
    }

    public static void paint(WorldGenLevel level, ChunkPos chunkPos, Mask mask) {
        if (mask.quarts.isEmpty()) {
            return;
        }
        var chunk = level.getChunk(
            SectionPos.blockToSectionCoord(chunkPos.getMinBlockX()),
            SectionPos.blockToSectionCoord(chunkPos.getMinBlockZ())
        );
        paint(level.getLevel(), chunk, mask.quarts);
    }

    public static void irradiate(ServerLevel level, BlockPos center, double radius, Predicate<BlockPos> allowed) {
        if (radius <= 0) {
            return;
        }
        var r = (int) Math.ceil(radius);
        var radiusSq = radius * radius;
        var cursor = new BlockPos.MutableBlockPos();
        var byChunk = new Long2ObjectOpenHashMap<LongSet>();
        for (var dx = -r; dx <= r; dx++) {
            for (var dy = -r; dy <= r; dy++) {
                for (var dz = -r; dz <= r; dz++) {
                    if (dx * dx + dy * dy + dz * dz > radiusSq) {
                        continue;
                    }
                    cursor.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    if (!level.isLoaded(cursor) || !level.getFluidState(cursor).is(FluidTags.WATER)) {
                        continue;
                    }
                    var key = chunkKey(
                        SectionPos.blockToSectionCoord(cursor.getX()),
                        SectionPos.blockToSectionCoord(cursor.getZ())
                    );
                    var quart = quart(cursor.getX(), cursor.getY(), cursor.getZ());
                    var quarts = byChunk.get(key);
                    if (quarts != null && quarts.contains(quart)) {
                        continue;
                    }
                    if (!allowed.test(cursor)) {
                        continue;
                    }
                    if (quarts == null) {
                        quarts = new LongOpenHashSet();
                        byChunk.put(key, quarts);
                    }
                    quarts.add(quart);
                }
            }
        }
        var changed = new ArrayList<ChunkAccess>();
        for (var entry : byChunk.long2ObjectEntrySet()) {
            var key = entry.getLongKey();
            var chunk = level.getChunk((int) (key >> 32), (int) key);
            if (paint(level, chunk, entry.getValue())) {
                changed.add(chunk);
            }
        }
        if (!changed.isEmpty()) {
            level.getChunkSource().chunkMap.resendBiomesForChunks(changed);
        }
    }

    private static boolean paint(ServerLevel level, ChunkAccess chunk, LongSet quarts) {
        Registry<Biome> biomes = ADRegistryUtil.registry(level.registryAccess(), Registries.BIOME);
        Holder<Biome> pool = biomes.getOrThrow(POOL);
        var changed = new boolean[1];

        chunk.fillBiomesFromNoise((x, y, z) -> {
            var current = chunk.getNoiseBiome(x, y, z);
            if (!quarts.contains(BlockPos.asLong(x, y, z)) || current.is(BIOMES)) {
                return current;
            }
            changed[0] = true;
            return pool;
        });

        if (changed[0]) {
            chunk.markUnsaved();
        }

        return changed[0];
    }

    private static long quart(int x, int y, int z) {
        return BlockPos.asLong(QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z));
    }

    private static long chunkKey(int x, int z) {
        return ((long) x << 32) | (z & 0xFFFFFFFFL);
    }

    public static final class Mask {

        private final LongSet quarts = new LongOpenHashSet();

        private Mask() {}

        public void add(BlockPos pos) {
            quarts.add(quart(pos.getX(), pos.getY(), pos.getZ()));
        }
    }
}
