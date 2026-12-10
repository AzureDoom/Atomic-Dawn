package mod.azure.atomicdawn.worldgen.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

import mod.azure.atomicdawn.helper.ADSerialization;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.registry.ADStructureTypes;

public final class SurfaceApproachPiece extends StructurePiece {

    private final BlockPos front;

    private final Direction facing;

    private final int length;

    private final int width;

    private final int endY;

    private SurfaceApproachPiece(
        BlockPos front,
        Direction facing,
        int length,
        int width,
        int endY,
        BoundingBox bounds
    ) {
        super(ADStructureTypes.SURFACE_APPROACH_PIECE.get(), 0, bounds);
        this.front = front;
        this.facing = facing;
        this.length = length;
        this.width = width;
        this.endY = endY;
    }

    public SurfaceApproachPiece(CompoundTag tag) {
        super(ADStructureTypes.SURFACE_APPROACH_PIECE.get(), tag);
        front = new BlockPos(
            ADSerialization.getInt(tag, "X", 0),
            ADSerialization.getInt(tag, "Y", 0),
            ADSerialization.getInt(tag, "Z", 0)
        );
        facing = Direction.valueOf(ADSerialization.getString(tag, "Facing", "NORTH"));
        length = ADSerialization.getInt(tag, "Length", 16);
        width = ADSerialization.getInt(tag, "Width", 4);
        endY = ADSerialization.getInt(tag, "EndY", front.getY());
    }

    public static BlockPos frontOf(BoundingBox box, Direction facing, int y) {
        var center = box.getCenter();
        return new BlockPos(
            facing == Direction.WEST ? box.minX() : facing == Direction.EAST ? box.maxX() : center.getX(),
            y,
            facing == Direction.NORTH ? box.minZ() : facing == Direction.SOUTH ? box.maxZ() : center.getZ()
        );
    }

    public static int height(Structure.GenerationContext context, BlockPos pos) {
        return ADWorldgenUtil.firstFreeHeight(context, pos.getX(), pos.getZ(), Heightmap.Types.WORLD_SURFACE_WG);
    }

    public static Optional<SurfaceApproachPiece> create(
        Structure.GenerationContext context,
        BlockPos front,
        Direction facing,
        int length,
        int width,
        List<StructurePiece> pieces
    ) {
        return create(context, front, facing, length, width, pieces, false);
    }

    public static Optional<SurfaceApproachPiece> createMine(
        Structure.GenerationContext context,
        BlockPos front,
        Direction facing,
        int length,
        int width,
        List<StructurePiece> pieces
    ) {
        return create(context, front, facing, length, width, pieces, true);
    }

    private static Optional<SurfaceApproachPiece> create(
        Structure.GenerationContext context,
        BlockPos front,
        Direction facing,
        int length,
        int width,
        List<StructurePiece> pieces,
        boolean mine
    ) {
        var end = front.relative(facing, length);
        var endY = height(context, end);
        if (
            Math.abs(endY - front.getY()) > length - 2
                || endY <= context.chunkGenerator().getSeaLevel() + 1
                || endY != ADWorldgenUtil.firstFreeHeight(
                    context,
                    end.getX(),
                    end.getZ(),
                    Heightmap.Types.OCEAN_FLOOR_WG
                )
        ) {
            return Optional.empty();
        }
        var side = facing.getClockWise();
        var a = front.relative(facing).relative(side, width);
        var b = end.relative(side.getOpposite(), width);
        var minX = Math.min(a.getX(), b.getX());
        var minZ = Math.min(a.getZ(), b.getZ());
        var maxX = Math.max(a.getX(), b.getX());
        var maxZ = Math.max(a.getZ(), b.getZ());
        var maxY = Math.max(front.getY(), endY) + 6;
        if (mine) {
            maxY = context.heightAccessor().getMaxY() - 1;
        } else {
            for (var x = minX; x <= maxX; x++) {
                for (var z = minZ; z <= maxZ; z++) {
                    maxY = Math.max(maxY, height(context, new BlockPos(x, 0, z)) + 4);
                }
            }
        }
        var minY = Math.max(context.heightAccessor().getMinY(), Math.min(front.getY(), endY) - 5);
        var bounds = new BoundingBox(
            minX,
            minY,
            minZ,
            maxX,
            Math.min(context.heightAccessor().getMaxY() - 1, maxY),
            maxZ
        );
        for (var piece : pieces) {
            var other = piece.getBoundingBox();
            if (
                bounds.minX() <= other.maxX() && bounds.maxX() >= other.minX()
                    && bounds.minY() <= other.maxY() && bounds.maxY() >= other.minY()
                    && bounds.minZ() <= other.maxZ() && bounds.maxZ() >= other.minZ()
            ) {
                return Optional.empty();
            }
        }
        return Optional.of(new SurfaceApproachPiece(front, facing, length, width, endY, bounds));
    }

    @Override
    protected void addAdditionalSaveData(
        @NotNull StructurePieceSerializationContext context,
        @NotNull CompoundTag tag
    ) {
        tag.putInt("X", front.getX());
        tag.putInt("Y", front.getY());
        tag.putInt("Z", front.getZ());
        tag.putString("Facing", facing.name());
        tag.putInt("Length", length);
        tag.putInt("Width", width);
        tag.putInt("EndY", endY);
    }

    @Override
    public void postProcess(
        @NotNull WorldGenLevel level,
        @NotNull StructureManager manager,
        @NotNull ChunkGenerator generator,
        @NotNull RandomSource random,
        @NotNull BoundingBox box,
        @NotNull ChunkPos chunkPos,
        @NotNull BlockPos pivot
    ) {
        var side = facing.getClockWise();
        for (var distance = 1; distance <= length; distance++) {
            var progress = Math.max(0, distance - 2) / (float) (length - 2);
            var floor = front.getY() - 1 + Math.round((endY - front.getY()) * progress);
            for (var offset = -width; offset <= width; offset++) {
                var column = front.relative(facing, distance)
                    .relative(offset < 0 ? side.getOpposite() : side, Math.abs(offset));
                if (
                    column.getX() < box.minX() || column.getX() > box.maxX()
                        || column.getZ() < box.minZ() || column.getZ() > box.maxZ()
                ) {
                    continue;
                }
                var surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
                var top = Math.min(getBoundingBox().maxY(), Math.max(surface, floor + 5));
                for (var y = floor + 1; y <= top; y++) {
                    var pos = new BlockPos(column.getX(), y, column.getZ());
                    if (box.isInside(pos)) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
                for (var y = floor; y >= Math.max(getBoundingBox().minY(), floor - 4); y--) {
                    var pos = new BlockPos(column.getX(), y, column.getZ());
                    if (
                        box.isInside(pos) && (y == floor || level.getBlockState(pos).isAir()
                            || !level.getFluidState(pos).isEmpty())
                    ) {
                        level.setBlock(pos, Blocks.COBBLED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }
}
