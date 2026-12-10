package mod.azure.atomicdawn.worldgen.settlement.integration;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADEntityUtil;
import mod.azure.atomicdawn.helper.ADRegistryUtil;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.worldgen.settlement.planning.MarkerPlan;
import mod.azure.atomicdawn.worldgen.settlement.structure.SettlementInfoPiece;

public final class SettlementPopulation {

    public static final String ENTITY_TAG = "atomicdawn.settlement";

    public static final TagKey<EntityType<?>> EXCLUDED = TagKey.create(
        Registries.ENTITY_TYPE,
        AtomicDawn.id("settlement_excluded")
    );

    private static final double MIN_PLAYER_DISTANCE = 6.0;

    private static final double LOCAL_RADIUS = 64.0;

    private static final int[][] SPREAD = {
        { 0, 0 },
        { 1, 0 },
        { 0, 1 },
        { -1, 0 },
        { 0, -1 },
        { 1, 1 },
        { -1, -1 },
        { 1, -1 },
        { -1, 1 } };

    private SettlementPopulation() {}

    public static Optional<SettlementInfoPiece> info(StructureStart start) {
        for (var piece : start.getPieces()) {
            if (piece instanceof SettlementInfoPiece info) {
                return Optional.of(info);
            }
        }
        return Optional.empty();
    }

    public static AABB area(StructureStart start) {
        var box = start.getBoundingBox();
        return new AABB(box.minX(), box.minY() - 8, box.minZ(), box.maxX() + 1, box.maxY() + 16, box.maxZ() + 1);
    }

    public static int active(ServerLevel level, AABB area) {
        return level.getEntitiesOfClass(
            Mob.class,
            area,
            mob -> mob.isAlive() && mob.entityTags().contains(ENTITY_TAG)
        ).size();
    }

    public static boolean enabled(ServerLevel level) {
        return AtomicDawn.CONFIG.server.world.settlements.SETTLEMENT_POPULATION_ENABLED && level
            .getDifficulty() != Difficulty.PEACEFUL;
    }

    public static void visit(ServerLevel level, ServerPlayer player, List<ADWorldgenUtil.StructureHit> hits) {
        for (var hit : hits) {
            info(hit.start()).ifPresent(info -> activate(level, player, hit.start(), info));
        }
    }

    private static void activate(
        ServerLevel level,
        ServerPlayer player,
        StructureStart start,
        SettlementInfoPiece info
    ) {
        var config = AtomicDawn.CONFIG.server.world.settlements;
        var log = SettlementMarkers.get(level);
        var id = info.settlementId();
        var pending = info.markers()
            .stream()
            .anyMatch(marker -> marker.kind() == MarkerPlan.Kind.SPAWN && !log.has(id, marker.id()));
        if (!pending) {
            return;
        }
        var cap = (int) Math.round(info.maxActive() * config.SETTLEMENT_ACTIVE_CAP_MULTIPLIER);
        var area = area(start);
        var active = active(level, area);
        var local = active(level, player.getBoundingBox().inflate(LOCAL_RADIUS));
        var radius = config.SETTLEMENT_ACTIVATION_RADIUS;
        for (var marker : info.markers()) {
            if (marker.kind() != MarkerPlan.Kind.SPAWN || log.has(id, marker.id())) {
                continue;
            }
            if (active >= cap || local >= config.SETTLEMENT_LOCAL_ACTIVE_CAP) {
                return;
            }
            var pos = new BlockPos(marker.x(), marker.y(), marker.z());
            var distance = player.distanceToSqr(marker.x() + 0.5, marker.y(), marker.z() + 0.5);
            if (distance > radius * (double) radius || distance < MIN_PLAYER_DISTANCE * MIN_PLAYER_DISTANCE) {
                continue;
            }
            if (
                level.getChunk(
                    SectionPos.blockToSectionCoord(pos.getX()),
                    SectionPos.blockToSectionCoord(pos.getZ()),
                    ChunkStatus.FULL,
                    false
                ) == null
            ) {
                continue;
            }
            SettlementMarkers.mark(level, id, marker.id());
            var type = resolve(marker.entity());
            if (type == null) {
                continue;
            }
            var budget = Math.min(marker.count(), Math.min(cap - active, config.SETTLEMENT_LOCAL_ACTIVE_CAP - local));
            var spawned = spawn(level, type, pos, budget);
            active += spawned;
            local += spawned;
        }
    }

    @Nullable
    private static EntityType<?> resolve(String entity) {
        var id = ADRegistryUtil.tryParse(entity);
        if (id == null) {
            return null;
        }
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        if (type == null || BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type).is(EXCLUDED)) {
            return null;
        }
        return type;
    }

    private static int spawn(ServerLevel level, EntityType<?> type, BlockPos origin, int count) {
        var spawned = 0;
        for (var i = 0; i < SPREAD.length && spawned < count; i++) {
            var spot = safeSpot(level, origin.offset(SPREAD[i][0], 0, SPREAD[i][1]));
            if (spot == null) {
                continue;
            }
            @Nullable
            Entity entity = ADEntityUtil.create(type, level, EntitySpawnReason.STRUCTURE);
            if (!(entity instanceof Mob mob)) {
                if (entity != null) {
                    entity.discard();
                }
                continue;
            }
            mob.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            mob.setYRot(level.getRandom().nextFloat() * 360F);
            if (!level.noCollision(mob)) {
                mob.discard();
                continue;
            }
            EventHooks.finalizeMobSpawn(
                mob,
                level,
                level.getCurrentDifficultyAt(spot),
                EntitySpawnReason.STRUCTURE,
                null
            );
            mob.setPersistenceRequired();
            mob.addTag(ENTITY_TAG);
            level.addFreshEntity(mob);
            spawned++;
        }
        return spawned;
    }

    @Nullable
    private static BlockPos safeSpot(ServerLevel level, BlockPos origin) {
        for (var dy = 0; dy <= 4; dy++) {
            for (var sign : new int[] { 1, -1 }) {
                if (dy == 0 && sign < 0) {
                    continue;
                }
                var pos = origin.above(dy * sign);
                var below = pos.below();
                var floor = level.getBlockState(below);
                if (!floor.isFaceSturdy(level, below, Direction.UP)) {
                    continue;
                }
                var feet = level.getBlockState(pos);
                var head = level.getBlockState(pos.above());
                if (
                    feet.getCollisionShape(level, pos).isEmpty() && head.getCollisionShape(level, pos.above()).isEmpty()
                        && feet.getFluidState().isEmpty()
                ) {
                    return pos;
                }
            }
        }
        return null;
    }
}
