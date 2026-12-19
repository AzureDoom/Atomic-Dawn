package mod.azure.atomicdawn.worldgen.structure;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import mod.azure.atomicdawn.AtomicDawn;
import mod.azure.atomicdawn.helper.ADRegistryUtil;
import mod.azure.atomicdawn.helper.ADWorldgenUtil;
import mod.azure.atomicdawn.registry.ADStructureTypes;
import mod.azure.atomicdawn.worldgen.layout.LayoutBox;
import mod.azure.atomicdawn.worldgen.layout.LayoutPlacement;
import mod.azure.atomicdawn.worldgen.layout.LayoutPlanner;
import mod.azure.atomicdawn.worldgen.layout.LayoutRules;
import mod.azure.atomicdawn.worldgen.layout.LayoutVec;

public class MountainVaultStructure extends Structure {

    public static final MapCodec<MountainVaultStructure> CODEC = RecordCodecBuilder.mapCodec(
        instance -> instance.group(
            settingsCodec(instance),
            VaultLayout.CODEC.fieldOf("layout").forGetter(structure -> structure.layout),
            Codec.intRange(0, 64).optionalFieldOf("floor_offset", 3).forGetter(structure -> structure.floorOffset),
            Codec.intRange(4, 64).optionalFieldOf("min_rise", 10).forGetter(structure -> structure.minRise),
            Codec.intRange(1, 32).optionalFieldOf("attempts", 12).forGetter(structure -> structure.attempts)
        ).apply(instance, MountainVaultStructure::new)
    );

    private static final int[][] ORIGIN_OFFSETS = { { 0, 0 }, { 16, 0 }, { -16, 0 }, { 0, 16 }, { 0, -16 } };

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private final VaultLayout layout;

    private final LayoutRules rules;

    private final int floorOffset;

    private final int minRise;

    private final int attempts;

    public MountainVaultStructure(
        StructureSettings settings,
        VaultLayout layout,
        int floorOffset,
        int minRise,
        int attempts
    ) {
        super(settings);
        this.layout = layout;
        this.rules = layout.rules();
        this.floorOffset = floorOffset;
        this.minRise = minRise;
        this.attempts = attempts;
    }

    @Override
    protected @NotNull Optional<GenerationStub> findGenerationPoint(@NotNull GenerationContext context) {
        var chunk = context.chunkPos();
        var middle = new BlockPos(chunk.getMiddleBlockX(), 0, chunk.getMiddleBlockZ());
        var reach = LandmarkComplexStructure.reach(context, chunk);
        for (var offset : ORIGIN_OFFSETS) {
            var origin = middle.offset(offset[0], 0, offset[1]);
            var facings = new ArrayList<>(slopes(context, origin));
            for (var i = facings.size() - 1; i > 0; i--) {
                var j = context.random().nextInt(i + 1);
                var swap = facings.get(i);
                facings.set(i, facings.get(j));
                facings.set(j, swap);
            }
            for (var facing : facings) {
                var found = tryOrigin(context, origin, facing, reach);
                if (found.isPresent()) {
                    return found;
                }
            }
        }
        return Optional.empty();
    }

    private Optional<GenerationStub> tryOrigin(
        GenerationContext context,
        BlockPos origin,
        Direction facing,
        BoundingBox reach
    ) {
        var rotation = rotationFor(facing);
        var entrance = LayoutPlacement.of(rules.entrance(), LayoutVec.ZERO, 0);
        var flat = worldBox(entrance.box(), origin.atY(0), rotation);
        var placed = place(context, facing, flat);
        if (placed.isEmpty()) {
            return Optional.empty();
        }
        int frontY = placed.get();
        var base = origin.atY(frontY - 1 - floorOffset);
        var entranceBox = worldBox(entrance.box(), base, rotation);
        for (var attempt = 0; attempt < attempts; attempt++) {
            var plan = LayoutPlanner.plan(
                rules,
                box -> accepts(context, worldBox(box, base, rotation), reach),
                context.random().nextLong()
            );
            if (plan.isEmpty()) {
                continue;
            }
            var pieces = new ArrayList<StructurePiece>();
            for (var placement : plan.get()) {
                var piece = toPiece(placement, base, rotation);
                if (piece != null) {
                    pieces.add(piece);
                }
            }
            if (pieces.size() < 2) {
                continue;
            }
            var front = SurfaceApproachPiece.frontOf(entranceBox, facing, frontY);
            var approach = SurfaceApproachPiece.create(context, front, facing, 16, 4, pieces);
            if (approach.isEmpty()) {
                continue;
            }
            var builder = new StructurePiecesBuilder();
            pieces.forEach(builder::addPiece);
            builder.addPiece(approach.get());
            var center = entranceBox.getCenter();
            return Optional.of(
                new GenerationStub(new BlockPos(center.getX(), frontY, center.getZ()), Either.right(builder))
            );
        }
        return Optional.empty();
    }

    private LandmarkPartPiece toPiece(LayoutPlacement placement, BlockPos base, Rotation rotation) {
        var template = placement.piece().template();
        var id = ADRegistryUtil.tryParse(template);
        if (id == null) {
            if (WARNED.add(template)) {
                AtomicDawn.LOGGER.warn("[Atomic Dawn vaults] Invalid template id {}; piece skipped", template);
            }
            return null;
        }
        var origin = placement.origin();
        var position = base.offset(new BlockPos(origin.x(), origin.y(), origin.z()).rotate(rotation));
        var rotations = Rotation.values();
        var combined = rotations[Math.floorMod(rotation.ordinal() + placement.turns(), rotations.length)];
        return new LandmarkPartPiece(
            id,
            position,
            combined,
            worldBox(placement.box(), base, rotation),
            false,
            LandmarkFoundation.NONE
        );
    }

    private static BoundingBox worldBox(LayoutBox box, BlockPos base, Rotation rotation) {
        var min = box.min();
        var max = box.max();
        return BoundingBox.fromCorners(
            base.offset(new BlockPos(min.x(), min.y(), min.z()).rotate(rotation)),
            base.offset(new BlockPos(max.x(), max.y(), max.z()).rotate(rotation))
        );
    }

    private static Rotation rotationFor(Direction facing) {
        for (var rotation : Rotation.values()) {
            if (rotation.rotate(Direction.NORTH) == facing) {
                return rotation;
            }
        }
        return Rotation.NONE;
    }

    private boolean accepts(GenerationContext context, BoundingBox box, BoundingBox reach) {
        if (
            box.minX() < reach.minX() || box.maxX() > reach.maxX() || box.minZ() < reach.minZ()
                || box.maxZ() > reach.maxZ()
        ) {
            return false;
        }
        if (box.minY() <= context.heightAccessor().getMinY() + 4) {
            return false;
        }
        return buried(context, box);
    }

    private Set<Direction> slopes(GenerationContext context, BlockPos origin) {
        var found = EnumSet.noneOf(Direction.class);
        for (var facing : Direction.Plane.HORIZONTAL) {
            var front = height(context, origin.relative(facing, 8));
            var back = height(context, origin.relative(facing.getOpposite(), 8));
            if (back >= front + minRise && front > context.chunkGenerator().getSeaLevel() + 2) {
                found.add(facing);
            }
        }
        return found;
    }

    private Optional<Integer> place(GenerationContext context, Direction facing, BoundingBox box) {
        var center = new BlockPos(box.getCenter().getX(), 0, box.getCenter().getZ());
        var front = SurfaceApproachPiece.frontOf(box, facing, 0).relative(facing, 5);
        var frontY = height(context, front);
        if (frontY <= context.chunkGenerator().getSeaLevel() + 2) {
            return Optional.empty();
        }
        if (height(context, front.relative(facing, 6)) > frontY + 3) {
            return Optional.empty();
        }
        if (height(context, center) < frontY + minRise) {
            return Optional.empty();
        }
        if (height(context, center.relative(facing.getOpposite(), 10)) < frontY + minRise + 4) {
            return Optional.empty();
        }
        return Optional.of(frontY);
    }

    private static boolean buried(GenerationContext context, BoundingBox box) {
        var center = box.getCenter();
        for (var x = box.minX(); x <= box.maxX(); x += Math.max(1, box.getXSpan() - 1)) {
            for (var z = box.minZ(); z <= box.maxZ(); z += Math.max(1, box.getZSpan() - 1)) {
                if (height(context, new BlockPos(x, 0, z)) <= box.maxY() + 1) {
                    return false;
                }
            }
        }
        return height(context, center) > box.maxY() + 1;
    }

    private static int height(GenerationContext context, BlockPos pos) {
        return ADWorldgenUtil.firstFreeHeight(context, pos.getX(), pos.getZ(), Heightmap.Types.WORLD_SURFACE_WG);
    }

    @Override
    public @NotNull StructureType<?> type() {
        return ADStructureTypes.MOUNTAIN_VAULT.get();
    }
}
