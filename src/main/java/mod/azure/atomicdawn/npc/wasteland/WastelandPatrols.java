package mod.azure.atomicdawn.npc.wasteland;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

import mod.azure.atomicdawn.helper.ADEntityUtil;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.registry.ADEntities;
import mod.azure.atomicdawn.worldgen.ADBiomes;

public final class WastelandPatrols {

    private static final WastelandArchetype[] PATROLLING = {
        WastelandArchetype.SETTLER,
        WastelandArchetype.BROTHERHOOD,
        WastelandArchetype.RAIDER };

    private static final double NEARBY_RADIUS = 96.0;

    private static final int MIN_DISTANCE = 32;

    private static final int MAX_DISTANCE = 56;

    private static final double PLAYER_CLEARANCE = 24.0;

    private static final int ATTEMPTS = 10;

    private WastelandPatrols() {}

    public static void tick(ServerLevel level, int tick) {
        if (level.players().isEmpty()) {
            return;
        }
        for (var archetype : PATROLLING) {
            var patrols = WastelandSettings.patrols(archetype);
            if (!patrols.enabled() || patrols.chance() <= 0.0) {
                continue;
            }
            var interval = Math.max(200, patrols.intervalSeconds() * 20);
            if ((tick + archetype.ordinal() * 211) % interval != 0) {
                continue;
            }
            if (archetype == WastelandArchetype.RAIDER && level.getDifficulty() == Difficulty.PEACEFUL) {
                continue;
            }
            for (var player : level.players()) {
                if (player.isSpectator() || level.getRandom().nextDouble() >= patrols.chance()) {
                    continue;
                }
                attempt(level, player, archetype, patrols);
            }
        }
    }

    public static int nearby(ServerLevel level, BlockPos pos, WastelandArchetype archetype) {
        return level.getEntitiesOfClass(
            WastelandNpcEntity.class,
            new AABB(pos).inflate(NEARBY_RADIUS),
            npc -> npc.isAlive() && npc.archetype() == archetype
        ).size();
    }

    private static void attempt(
        ServerLevel level,
        ServerPlayer player,
        WastelandArchetype archetype,
        WastelandSettings.Patrols patrols
    ) {
        if (nearby(level, player.blockPosition(), archetype) >= patrols.maxNearby()) {
            return;
        }
        var random = level.getRandom();
        for (var i = 0; i < ATTEMPTS; i++) {
            var angle = random.nextFloat() * (float) (Math.PI * 2.0);
            var distance = MIN_DISTANCE + random.nextInt(MAX_DISTANCE - MIN_DISTANCE + 1);
            var x = Mth.floor(player.getX() + Mth.cos(angle) * distance);
            var z = Mth.floor(player.getZ() + Mth.sin(angle) * distance);
            var pos = surface(level, x, z);
            if (pos == null || !ADWorldgenUtil.biomeIs(level, pos, ADBiomes.WASTELAND) || nearPlayer(level, pos)) {
                continue;
            }
            var size = patrols.groupMin() + random.nextInt(patrols.groupMax() - patrols.groupMin() + 1);
            spawnGroup(level, archetype, pos, size, random);
            return;
        }
    }

    public static int spawnGroup(
        ServerLevel level,
        WastelandArchetype archetype,
        BlockPos origin,
        int size,
        RandomSource random
    ) {
        return spawnGroup(level, archetype, origin, size, random, null, EntitySpawnReason.PATROL);
    }

    public static int spawnGroup(
        ServerLevel level,
        WastelandArchetype archetype,
        BlockPos origin,
        int size,
        RandomSource random,
        @Nullable Boolean leaderPowerArmor,
        EntitySpawnReason reason
    ) {
        var settings = WastelandSettings.of(archetype);
        var heading = random.nextFloat() * 360F;
        UUID leader = null;
        var spawned = 0;
        for (var i = 0; i < size; i++) {
            var spot = i == 0 ? origin : near(level, origin, random);
            if (spot == null) {
                continue;
            }
            var npc = ADEntityUtil.create(ADEntities.human(archetype), level, reason);
            if (npc == null) {
                continue;
            }
            npc.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            npc.setYRot(heading);
            npc.setYHeadRot(heading);
            npc.yBodyRot = heading;
            if (!level.noCollision(npc)) {
                npc.discard();
                continue;
            }
            if (archetype.canWearPowerArmor()) {
                var first = leader == null;
                var leaderArmor = leaderPowerArmor != null ? leaderPowerArmor : settings.leaderPowerArmor();
                npc.setPendingPowerArmor(first && leaderArmor || random.nextDouble() < settings.powerArmorChance());
            }
            npc.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), reason, null);
            npc.startPatrol(leader, heading);
            level.addFreshEntity(npc);
            if (leader == null) {
                leader = npc.getUUID();
            }
            spawned++;
        }
        return spawned;
    }

    @Nullable
    private static BlockPos near(ServerLevel level, BlockPos origin, RandomSource random) {
        for (var i = 0; i < 6; i++) {
            var pos = surface(level, origin.getX() + random.nextInt(7) - 3, origin.getZ() + random.nextInt(7) - 3);
            if (pos != null && Math.abs(pos.getY() - origin.getY()) <= 3) {
                return pos;
            }
        }
        return null;
    }

    @Nullable
    public static BlockPos surface(ServerLevel level, int x, int z) {
        if (
            level.getChunkSource()
                .getChunkNow(
                    SectionPos.blockToSectionCoord(x),
                    SectionPos.blockToSectionCoord(z)
                ) == null
        ) {
            return null;
        }

        var pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        return standable(level, pos) ? pos : null;
    }

    public static boolean standable(ServerLevel level, BlockPos pos) {
        var below = pos.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
            return false;
        }
        var feet = level.getBlockState(pos);
        var head = level.getBlockState(pos.above());
        return feet.getCollisionShape(level, pos).isEmpty() && head.getCollisionShape(level, pos.above()).isEmpty()
            && feet.getFluidState().isEmpty() && level.getFluidState(below).isEmpty();
    }

    private static boolean nearPlayer(ServerLevel level, BlockPos pos) {
        for (var player : level.players()) {
            if (
                !player.isSpectator() && player.distanceToSqr(
                    pos.getX() + 0.5D,
                    pos.getY() + 0.5D,
                    pos.getZ() + 0.5D
                ) < PLAYER_CLEARANCE * PLAYER_CLEARANCE
            ) {
                return true;
            }
        }
        return false;
    }
}
