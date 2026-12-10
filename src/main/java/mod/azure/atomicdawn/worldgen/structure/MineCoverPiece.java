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
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

import mod.azure.atomicdawn.helper.ADSerialization;
import mod.azure.atomicdawn.registry.ADStructureTypes;

public final class MineCoverPiece extends StructurePiece {

    private final List<BoundingBox> protectedAreas;

    private final List<BoundingBox> shells;

    private MineCoverPiece(List<BoundingBox> protectedAreas, List<BoundingBox> shells) {
        super(ADStructureTypes.MINE_COVER_PIECE.get(), 0, bounds(shells));
        this.protectedAreas = List.copyOf(protectedAreas);
        this.shells = List.copyOf(shells);
    }

    public MineCoverPiece(CompoundTag tag) {
        super(ADStructureTypes.MINE_COVER_PIECE.get(), tag);
        protectedAreas = decode(ADSerialization.getIntArray(tag, "Protected", new int[0]));
        shells = decode(ADSerialization.getIntArray(tag, "Shells", new int[0]));
    }

    public static MineCoverPiece create(
        BlockPos front,
        Direction facing,
        BoundingBox start,
        List<StructurePiece> pieces,
        SurfaceApproachPiece approach
    ) {
        var protectedAreas = new ArrayList<BoundingBox>();
        var shells = new ArrayList<BoundingBox>();
        var base = start.minY();
        protectedAreas.add(slice(front, facing, 0, 4, 3, base + 18, base + 24));
        for (var distance = 5; distance <= 15; distance++) {
            var core = slice(front, facing, distance, distance, 3, base + 22 - distance, base + 27 - distance);
            protectedAreas.add(core);
            if (distance >= 9) {
                shells.add(shell(core));
            }
        }
        var tunnel = slice(front, facing, 16, 22, 3, base + 6, base + 11);
        var gallery = slice(front, facing, 23, 39, 8, base + 6, base + 11);
        protectedAreas.add(tunnel);
        protectedAreas.add(gallery);
        shells.add(shell(tunnel));
        shells.add(shell(gallery));
        for (var i = 1; i < pieces.size(); i++) {
            var core = pieces.get(i).getBoundingBox();
            protectedAreas.add(core);
            shells.add(shell(core));
        }
        protectedAreas.add(approach.getBoundingBox());
        return new MineCoverPiece(protectedAreas, shells);
    }

    private static BoundingBox slice(
        BlockPos front,
        Direction facing,
        int from,
        int to,
        int width,
        int bottom,
        int top
    ) {
        var side = facing.getClockWise();
        var a = front.relative(facing.getOpposite(), from).relative(side, width);
        var b = front.relative(facing.getOpposite(), to).relative(side.getOpposite(), width);
        return new BoundingBox(
            Math.min(a.getX(), b.getX()),
            bottom,
            Math.min(a.getZ(), b.getZ()),
            Math.max(a.getX(), b.getX()),
            top,
            Math.max(a.getZ(), b.getZ())
        );
    }

    private static BoundingBox shell(BoundingBox core) {
        return new BoundingBox(
            core.minX() - 2,
            core.minY() - 2,
            core.minZ() - 2,
            core.maxX() + 2,
            core.maxY() + 3,
            core.maxZ() + 2
        );
    }

    private static BoundingBox bounds(List<BoundingBox> boxes) {
        return new BoundingBox(
            boxes.stream().mapToInt(BoundingBox::minX).min().orElseThrow(),
            boxes.stream().mapToInt(BoundingBox::minY).min().orElseThrow(),
            boxes.stream().mapToInt(BoundingBox::minZ).min().orElseThrow(),
            boxes.stream().mapToInt(BoundingBox::maxX).max().orElseThrow(),
            boxes.stream().mapToInt(BoundingBox::maxY).max().orElseThrow(),
            boxes.stream().mapToInt(BoundingBox::maxZ).max().orElseThrow()
        );
    }

    private static int[] encode(List<BoundingBox> boxes) {
        var result = new int[boxes.size() * 6];
        var index = 0;
        for (var box : boxes) {
            result[index++] = box.minX();
            result[index++] = box.minY();
            result[index++] = box.minZ();
            result[index++] = box.maxX();
            result[index++] = box.maxY();
            result[index++] = box.maxZ();
        }
        return result;
    }

    private static List<BoundingBox> decode(int[] data) {
        var result = new ArrayList<BoundingBox>();
        for (var i = 0; i + 5 < data.length; i += 6) {
            result.add(new BoundingBox(data[i], data[i + 1], data[i + 2], data[i + 3], data[i + 4], data[i + 5]));
        }
        return List.copyOf(result);
    }

    @Override
    protected void addAdditionalSaveData(
        @NotNull StructurePieceSerializationContext context,
        @NotNull CompoundTag tag
    ) {
        tag.putIntArray("Protected", encode(protectedAreas));
        tag.putIntArray("Shells", encode(shells));
    }

    private boolean protectedAt(BlockPos pos) {
        for (var area : protectedAreas) {
            if (area.isInside(pos)) {
                return true;
            }
        }
        return false;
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
        var cursor = new BlockPos.MutableBlockPos();
        for (var shell : shells) {
            var minX = Math.max(box.minX(), shell.minX());
            var minY = Math.max(Math.max(box.minY(), shell.minY()), level.getMinY());
            var minZ = Math.max(box.minZ(), shell.minZ());
            var maxX = Math.min(box.maxX(), shell.maxX());
            var maxY = Math.min(Math.min(box.maxY(), shell.maxY()), level.getMaxY() - 1);
            var maxZ = Math.min(box.maxZ(), shell.maxZ());
            for (var x = minX; x <= maxX; x++) {
                for (var z = minZ; z <= maxZ; z++) {
                    for (var y = minY; y <= maxY; y++) {
                        cursor.set(x, y, z);
                        if (level.getBlockState(cursor).isAir() && !protectedAt(cursor)) {
                            var state = y < 0 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState();
                            level.setBlock(cursor, state, Block.UPDATE_CLIENTS);
                        }
                    }
                }
            }
        }
    }
}
