package mod.azure.atomicdawn.npc.wasteland;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.jetbrains.annotations.Nullable;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADEntityUtil;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.registry.ADEntities;
import mod.azure.atomicdawn.worldgen.structure.SurfaceApproachPiece;

public final class WastelandVaults {

    public static final TagKey<Structure> VAULTS = TagKey.create(Registries.STRUCTURE, AtomicDawn.id("vaults"));

    private static final int INTERVAL = 40;

    private static final int ACTIVATION_MARGIN = 24;

    private static final int SPOT_ATTEMPTS = 24;

    private static final long SALT = 0x5DEECE66DL;

    private WastelandVaults() {}

    public static void tick(ServerLevel level, int tick) {
        var config = AtomicDawn.CONFIG.server.entities.humans.vaultDwellers.spawning;
        if (tick % INTERVAL != 13 || !config.VAULT_POPULATION_ENABLED || level.players().isEmpty()) {
            return;
        }
        for (var player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            for (var hit : ADWorldgenUtil.structuresAt(level, player.blockPosition(), VAULTS)) {
                visit(level, player, hit.start());
            }
        }
    }

    public static boolean inhabited(ServerLevel level, StructureStart start) {
        var chance = AtomicDawn.CONFIG.server.entities.humans.vaultDwellers.spawning.INHABITED_VAULT_CHANCE;
        var key = start.getChunkPos().pack();
        return RandomSource.create(level.getSeed() ^ (key * 0x9E3779B97F4A7C15L) ^ SALT).nextDouble() < chance;
    }

    private static void visit(ServerLevel level, ServerPlayer player, StructureStart start) {
        var key = start.getChunkPos().pack();
        if (VaultPopulationLog.get(level).has(key)) {
            return;
        }
        if (!inhabited(level, start)) {
            VaultPopulationLog.mark(level, key);
            return;
        }
        var box = start.getBoundingBox().inflatedBy(ACTIVATION_MARGIN);
        if (!box.isInside(player.blockPosition())) {
            return;
        }
        VaultPopulationLog.mark(level, key);
        var config = AtomicDawn.CONFIG.server.entities.humans.vaultDwellers.spawning;
        var random = RandomSource.create(level.getSeed() ^ key);
        var low = Math.min(config.VAULT_DWELLERS_MIN, config.VAULT_DWELLERS_MAX);
        var high = Math.max(config.VAULT_DWELLERS_MIN, config.VAULT_DWELLERS_MAX);
        var inside = low + random.nextInt(high - low + 1);
        var pieces = start.getPieces().stream().filter(piece -> !(piece instanceof SurfaceApproachPiece)).toList();
        for (var i = 0; i < inside && !pieces.isEmpty(); i++) {
            var piece = pieces.get(random.nextInt(pieces.size()));
            var spot = interiorSpot(level, piece.getBoundingBox(), random);
            if (spot != null) {
                spawn(level, spot, random);
            }
        }
        var outside = config.OUTSIDE_DWELLERS_MAX <= 0 ? 0 : random.nextInt(config.OUTSIDE_DWELLERS_MAX + 1);
        if (outside <= 0 || pieces.isEmpty()) {
            return;
        }
        var entrance = pieces.getFirst().getBoundingBox();
        for (var i = 0; i < outside; i++) {
            var spot = outsideSpot(level, entrance, random);
            if (spot != null) {
                spawn(level, spot, random);
            }
        }
    }

    private static void spawn(ServerLevel level, BlockPos spot, RandomSource random) {
        var npc = ADEntityUtil.create(ADEntities.VAULT_DWELLER.get(), level, EntitySpawnReason.STRUCTURE);
        if (npc == null) {
            return;
        }
        var yaw = random.nextFloat() * 360F;
        npc.setPos(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        npc.setYRot(yaw);
        npc.setYHeadRot(yaw);
        npc.yBodyRot = yaw;
        if (!level.noCollision(npc)) {
            npc.discard();
            return;
        }
        npc.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), EntitySpawnReason.STRUCTURE, null);
        npc.setPersistenceRequired();
        npc.setHome(spot, yaw);
        level.addFreshEntity(npc);
    }

    @Nullable
    private static BlockPos interiorSpot(ServerLevel level, BoundingBox box, RandomSource random) {
        if (box.getXSpan() < 3 || box.getZSpan() < 3 || box.getYSpan() < 3) {
            return null;
        }
        for (var attempt = 0; attempt < SPOT_ATTEMPTS; attempt++) {
            var x = Mth.randomBetweenInclusive(random, box.minX() + 1, box.maxX() - 1);
            var z = Mth.randomBetweenInclusive(random, box.minZ() + 1, box.maxZ() - 1);
            if (
                level.getChunkSource()
                    .getChunkNow(
                        SectionPos.blockToSectionCoord(x),
                        SectionPos.blockToSectionCoord(z)
                    ) == null
            ) {
                continue;
            }
            for (var y = box.minY() + 1; y <= box.maxY() - 2; y++) {
                var pos = new BlockPos(x, y, z);
                if (WastelandPatrols.standable(level, pos) && !level.canSeeSky(pos)) {
                    return pos;
                }
            }
        }
        return null;
    }

    @Nullable
    private static BlockPos outsideSpot(ServerLevel level, BoundingBox entrance, RandomSource random) {
        var center = entrance.getCenter();
        for (var attempt = 0; attempt < SPOT_ATTEMPTS; attempt++) {
            var angle = random.nextFloat() * (float) (Math.PI * 2.0);
            var distance = 6 + random.nextInt(9);
            var x = Mth.floor(center.getX() + Mth.cos(angle) * distance);
            var z = Mth.floor(center.getZ() + Mth.sin(angle) * distance);
            var pos = WastelandPatrols.surface(level, x, z);
            if (pos != null && pos.getY() >= entrance.minY() - 12 && pos.getY() <= entrance.maxY() + 12) {
                return pos;
            }
        }
        return null;
    }
}
