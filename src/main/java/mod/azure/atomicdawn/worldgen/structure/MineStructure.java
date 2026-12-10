package mod.azure.atomicdawn.worldgen.structure;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.registry.ADStructureTypes;
import mod.azure.atomicdawn.worldgen.ADBiomes;

public final class MineStructure extends Structure {

    public static final MapCodec<MineStructure> CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            settingsCodec(instance),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(structure -> structure.startPool),
            Codec.intRange(0, 20).fieldOf("size").forGetter(structure -> structure.size),
            Codec.intRange(1, 128).fieldOf("max_distance_from_center").forGetter(structure -> structure.maxDistance)
        ).apply(instance, MineStructure::new)
    );

    private final Holder<StructureTemplatePool> startPool;

    private final int size;

    private final int maxDistance;

    public MineStructure(
        StructureSettings settings,
        Holder<StructureTemplatePool> startPool,
        int size,
        int maxDistance
    ) {
        super(settings);
        this.startPool = startPool;
        this.size = size;
        this.maxDistance = maxDistance;
    }

    @Override
    protected @NotNull Optional<GenerationStub> findGenerationPoint(@NotNull GenerationContext context) {
        var chunk = context.chunkPos();
        var center = new BlockPos(chunk.getMiddleBlockX(), 0, chunk.getMiddleBlockZ());
        var centerY = SurfaceApproachPiece.height(context, center);
        if (
            centerY <= context.chunkGenerator().getSeaLevel() + 1
                || !ADWorldgenUtil.noiseBiome(context, center.getX(), centerY, center.getZ()).is(ADBiomes.ASH_HEAP)
        ) {
            return Optional.empty();
        }
        var origin = new BlockPos(center.getX(), centerY - 19, center.getZ());
        var heights = new HashMap<Long, Integer>();
        for (var depth : new int[] { size, 0 }) {
            var stub = JigsawPlacement.addPieces(
                context,
                startPool,
                Optional.empty(),
                depth,
                origin,
                false,
                Optional.empty(),
                new JigsawStructure.MaxDistance(maxDistance, maxDistance),
                PoolAliasLookup.EMPTY,
                DimensionPadding.ZERO,
                LiquidSettings.IGNORE_WATERLOGGING
            );
            if (stub.isEmpty()) {
                continue;
            }
            var builder = stub.get().getPiecesBuilder();
            var pieces = builder.build().pieces();
            if (pieces.isEmpty() || !(pieces.getFirst() instanceof PoolElementStructurePiece start)) {
                continue;
            }
            var facing = start.getRotation().rotate(Direction.NORTH);
            var front = SurfaceApproachPiece.frontOf(start.getBoundingBox(), facing, 0);
            var mouth = front.relative(facing, 3);
            var surface = SurfaceApproachPiece.height(context, mouth);
            if (
                surface <= context.chunkGenerator().getSeaLevel() + 1
                    || surface != ADWorldgenUtil.firstFreeHeight(
                        context,
                        mouth.getX(),
                        mouth.getZ(),
                        Heightmap.Types.OCEAN_FLOOR_WG
                    )
            ) {
                continue;
            }
            var startBox = start.getBoundingBox();
            var frontY = buriedEntranceHeight(context, heights, front, facing, surface);
            if (pieces.size() > 17) {
                continue;
            }
            for (var i = 1; i < pieces.size(); i++) {
                var box = pieces.get(i).getBoundingBox();
                var roof = box.maxY() - startBox.minY();
                frontY = Math.min(frontY, lowestRoofTerrain(context, heights, box) + 19 - roof - 3);
                if (surface - frontY > 14) {
                    break;
                }
            }
            if (depth != 0 && surface - frontY > 14) {
                continue;
            }
            var minimumY = Math.max(context.heightAccessor().getMinY() + 19, surface - (depth == 0 ? 6 : 14));
            if (minimumY > surface) {
                continue;
            }
            frontY = Math.clamp(frontY, minimumY, surface);
            var placed = false;
            for (
                var candidateY : depth == 0 && frontY != surface ? new int[] { frontY, surface } : new int[] { frontY }
            ) {
                var offsetY = candidateY - 19 - start.getBoundingBox().minY();
                pieces.forEach(piece -> piece.move(0, offsetY, 0));
                if (
                    pieces.stream()
                        .anyMatch(
                            piece -> piece.getBoundingBox().minY() < context.heightAccessor().getMinY()
                                || piece.getBoundingBox().maxY() >= context.heightAccessor().getMaxY()
                        )
                ) {
                    continue;
                }
                var candidateFront = SurfaceApproachPiece.frontOf(start.getBoundingBox(), facing, candidateY);
                for (var length : new int[] { 16, 24, 32 }) {
                    var approach = SurfaceApproachPiece.createMine(context, candidateFront, facing, length, 3, pieces);
                    if (approach.isEmpty()) {
                        continue;
                    }
                    var cover = MineCoverPiece.create(
                        candidateFront,
                        facing,
                        start.getBoundingBox(),
                        pieces,
                        approach.get()
                    );
                    builder.addPiece(approach.get());
                    builder.addPiece(cover);
                    placed = true;
                    break;
                }
                if (placed) {
                    break;
                }
            }
            if (!placed) {
                continue;
            }
            return Optional.of(
                new GenerationStub(new BlockPos(center.getX(), centerY, center.getZ()), Either.right(builder))
            );
        }
        return Optional.empty();
    }

    private static int buriedEntranceHeight(
        GenerationContext context,
        Map<Long, Integer> heights,
        BlockPos front,
        Direction facing,
        int surface
    ) {
        var side = facing.getClockWise();
        var result = surface;
        for (var distance : new int[] { 9, 15, 23, 31, 39 }) {
            var halfWidth = distance < 23 ? 3 : 8;
            var roof = Math.max(11, 27 - distance);
            for (var lateral : new int[] { -halfWidth, 0, halfWidth }) {
                var sample = front.relative(facing.getOpposite(), distance)
                    .relative(lateral < 0 ? side.getOpposite() : side, Math.abs(lateral));
                result = Math.min(
                    result,
                    terrainHeight(context, heights, sample.getX(), sample.getZ()) + 19 - roof - 3
                );
                if (surface - result > 14) {
                    return result;
                }
            }
        }
        return result;
    }

    private static int lowestRoofTerrain(GenerationContext context, Map<Long, Integer> heights, BoundingBox box) {
        var center = box.getCenter();
        var lowest = terrainHeight(context, heights, center.getX(), center.getZ());
        for (var x : new int[] { box.minX(), box.maxX() }) {
            for (var z : new int[] { box.minZ(), box.maxZ() }) {
                lowest = Math.min(lowest, terrainHeight(context, heights, x, z));
            }
        }
        return lowest;
    }

    private static int terrainHeight(GenerationContext context, Map<Long, Integer> heights, int x, int z) {
        var key = ((long) x << 32) | (z & 0xFFFFFFFFL);
        return heights.computeIfAbsent(key, ignored -> SurfaceApproachPiece.height(context, new BlockPos(x, 0, z)));
    }

    @Override
    public @NotNull StructureType<?> type() {
        return ADStructureTypes.MINE.get();
    }
}
