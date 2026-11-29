package mod.azure.atomicdawn.worldgen.settlement.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import org.jetbrains.annotations.NotNull;

import mod.azure.atomicdawn.block.WasteBarrelBlock;
import mod.azure.atomicdawn.helper.ADSerialization;
import mod.azure.atomicdawn.registry.ADBlocks;
import mod.azure.atomicdawn.registry.ADStructureTypes;
import mod.azure.atomicdawn.worldgen.settlement.planning.MarkerPlan;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSeed;

public class SettlementHotspotPiece extends StructurePiece {

    private static final int RADIUS = 2;

    private static final int SEARCH = 4;

    private final BlockPos center;

    private final long seed;

    public SettlementHotspotPiece(MarkerPlan marker, long seed) {
        super(ADStructureTypes.SETTLEMENT_HOTSPOT_PIECE.get(), 2, box(marker.x(), marker.y(), marker.z()));
        this.center = new BlockPos(marker.x(), marker.y(), marker.z());
        this.seed = seed;
    }

    public SettlementHotspotPiece(CompoundTag tag) {
        super(ADStructureTypes.SETTLEMENT_HOTSPOT_PIECE.get(), tag);
        this.center = new BlockPos(
            ADSerialization.getInt(tag, "CX", 0),
            ADSerialization.getInt(tag, "CY", 0),
            ADSerialization.getInt(tag, "CZ", 0)
        );
        this.seed = ADSerialization.getLong(tag, "Seed", 0L);
    }

    private static BoundingBox box(int x, int y, int z) {
        return new BoundingBox(x - RADIUS, y, z - RADIUS, x + RADIUS, y + 2, z + RADIUS);
    }

    @Override
    protected void addAdditionalSaveData(
        @NotNull StructurePieceSerializationContext context,
        @NotNull CompoundTag tag
    ) {
        tag.putInt("Version", SettlementPieceData.PIECE_VERSION);
        tag.putInt("CX", center.getX());
        tag.putInt("CY", center.getY());
        tag.putInt("CZ", center.getZ());
        tag.putLong("Seed", seed);
    }

    @Override
    public void postProcess(
        @NotNull WorldGenLevel level,
        @NotNull StructureManager structureManager,
        @NotNull ChunkGenerator generator,
        @NotNull RandomSource random,
        @NotNull BoundingBox box,
        @NotNull ChunkPos chunkPos,
        @NotNull BlockPos pivot
    ) {
        var cursor = new BlockPos.MutableBlockPos();
        for (var dx = -RADIUS; dx <= RADIUS; dx++) {
            for (var dz = -RADIUS; dz <= RADIUS; dz++) {
                var x = center.getX() + dx;
                var z = center.getZ() + dz;
                if (x < box.minX() || x > box.maxX() || z < box.minZ() || z > box.maxZ()) {
                    continue;
                }
                var roll = roll(x, z, 1);
                var distance = Math.abs(dx) + Math.abs(dz);
                BlockState state;
                if (distance == 0) {
                    state = barrel(true, x, z);
                } else if (distance == 1 && roll < 0.6) {
                    state = barrel(roll < 0.25, x, z);
                } else if (roll < 0.45) {
                    state = ADBlocks.TOXIC_SLUDGE.get().defaultBlockState();
                } else {
                    continue;
                }
                var ground = ground(level, cursor, x, z);
                if (ground == Integer.MIN_VALUE) {
                    continue;
                }
                SettlementPieceData.set(level, box, cursor.set(x, ground + 1, z), state);
            }
        }
    }

    private int ground(WorldGenLevel level, BlockPos.MutableBlockPos cursor, int x, int z) {
        for (var y = center.getY() + SEARCH; y >= center.getY() - SEARCH; y--) {
            var state = level.getBlockState(cursor.set(x, y, z));
            if (!SettlementPieceData.fillable(state) && !state.is(Blocks.SNOW)) {
                var above = level.getBlockState(cursor.set(x, y + 1, z));
                return SettlementPieceData.fillable(above) && above.getFluidState().isEmpty() ? y : Integer.MIN_VALUE;
            }
        }
        return Integer.MIN_VALUE;
    }

    private BlockState barrel(boolean leaking, int x, int z) {
        var block = leaking ? ADBlocks.LEAKING_WASTE_BARREL.get() : ADBlocks.WASTE_BARREL.get();
        var facing = Direction.from2DDataValue(Mth.floor(roll(x, z, 2) * 4));
        return block.defaultBlockState().setValue(WasteBarrelBlock.FACING, facing);
    }

    private double roll(int x, int z, int salt) {
        return SettlementSeed.unit(SettlementSeed.hash(seed, x, center.getY(), z, 100 + salt));
    }
}
