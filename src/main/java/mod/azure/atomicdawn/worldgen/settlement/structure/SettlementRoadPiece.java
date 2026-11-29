package mod.azure.atomicdawn.worldgen.settlement.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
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

import mod.azure.atomicdawn.helper.ADSerialization;
import mod.azure.atomicdawn.registry.ADStructureTypes;
import mod.azure.atomicdawn.worldgen.settlement.data.RoadPalette;
import mod.azure.atomicdawn.worldgen.settlement.planning.Bounds;
import mod.azure.atomicdawn.worldgen.settlement.planning.RoadPlan;
import mod.azure.atomicdawn.worldgen.settlement.planning.SettlementSeed;
import mod.azure.atomicdawn.worldgen.settlement.planning.Side;

public class SettlementRoadPiece extends StructurePiece {

    private static final int FOUNDATION_DEPTH = 6;

    private static final int CLEARANCE = 5;

    private static final int DASH = 3;

    private static final int DEBRIS_PERIOD = 4;

    private final RoadPlan.Kind kind;

    private final RoadPlan.Axis axis;

    private final Bounds area;

    private final int surfaceY;

    private final int yBefore;

    private final int yAfter;

    private final int connections;

    private final long seed;

    private final RoadPalette palette;

    public SettlementRoadPiece(RoadPlan road, long seed, RoadPalette palette) {
        super(ADStructureTypes.SETTLEMENT_ROAD_PIECE.get(), 0, box(road.bounds(), road.y()));
        this.kind = road.kind();
        this.axis = road.axis();
        this.area = road.bounds();
        this.surfaceY = road.y();
        this.yBefore = road.yBefore();
        this.yAfter = road.yAfter();
        this.connections = road.connections();
        this.seed = seed;
        this.palette = palette;
    }

    public SettlementRoadPiece(CompoundTag tag) {
        super(ADStructureTypes.SETTLEMENT_ROAD_PIECE.get(), tag);
        this.kind = RoadPlan.Kind.values()[Math.floorMod(ADSerialization.getInt(tag, "Kind", 0), 3)];
        this.axis = ADSerialization.getInt(tag, "Axis", 0) == 0 ? RoadPlan.Axis.X : RoadPlan.Axis.Z;
        this.area = SettlementPieceData.getBounds(tag, "Area");
        this.surfaceY = ADSerialization.getInt(tag, "Y", 64);
        this.yBefore = ADSerialization.getInt(tag, "YBefore", surfaceY);
        this.yAfter = ADSerialization.getInt(tag, "YAfter", surfaceY);
        this.connections = ADSerialization.getInt(tag, "Connections", 0);
        this.seed = ADSerialization.getLong(tag, "Seed", 0L);
        this.palette = ADSerialization.read(tag, "Palette", RoadPalette.CODEC).orElse(RoadPalette.DEFAULT);
    }

    private static BoundingBox box(Bounds bounds, int y) {
        return new BoundingBox(bounds.minX(), y, bounds.minZ(), bounds.maxX(), y + 4, bounds.maxZ());
    }

    @Override
    protected void addAdditionalSaveData(
        @NotNull StructurePieceSerializationContext context,
        @NotNull CompoundTag tag
    ) {
        tag.putInt("Version", SettlementPieceData.PIECE_VERSION);
        tag.putInt("Kind", kind.ordinal());
        tag.putInt("Axis", axis.ordinal());
        SettlementPieceData.putBounds(tag, "Area", area);
        tag.putInt("Y", surfaceY);
        tag.putInt("YBefore", yBefore);
        tag.putInt("YAfter", yAfter);
        tag.putInt("Connections", connections);
        tag.putLong("Seed", seed);
        ADSerialization.store(tag, "Palette", RoadPalette.CODEC, palette);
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
        var minX = Math.max(box.minX(), area.minX());
        var maxX = Math.min(box.maxX(), area.maxX());
        var minZ = Math.max(box.minZ(), area.minZ());
        var maxZ = Math.min(box.maxZ(), area.maxZ());
        for (var x = minX; x <= maxX; x++) {
            for (var z = minZ; z <= maxZ; z++) {
                for (var y = surfaceY + 1; y <= surfaceY + CLEARANCE; y++) {
                    var state = level.getBlockState(cursor.set(x, y, z));
                    if (!state.isAir() && !state.hasBlockEntity()) {
                        SettlementPieceData.set(level, box, cursor, Blocks.AIR.defaultBlockState());
                    }
                }
                SettlementPieceData.set(level, box, cursor.set(x, surfaceY, z), surface(x, z));
                for (var y = surfaceY - 1; y >= surfaceY - FOUNDATION_DEPTH; y--) {
                    if (!SettlementPieceData.fillable(level.getBlockState(cursor.set(x, y, z)))) {
                        break;
                    }
                    SettlementPieceData.set(level, box, cursor, palette.foundation());
                }
                var debris = debrisAt(x, z);
                if (debris != null) {
                    SettlementPieceData.set(level, box, cursor.set(x, surfaceY + 1, z), debris);
                }
                var step = stepAt(x, z);
                if (step) {
                    SettlementPieceData.set(level, box, cursor.set(x, surfaceY + 1, z), palette.step());
                }
            }
        }
    }

    private BlockState debrisAt(int x, int z) {
        if (kind != RoadPlan.Kind.STRAIGHT || palette.debris().isEmpty() || palette.debrisChance() <= 0F) {
            return null;
        }
        var across = axis == RoadPlan.Axis.X ? z - area.centerZ() : x - area.centerX();
        var along = axis == RoadPlan.Axis.X ? x : z;
        if (Math.abs(across) != 2 || Math.floorMod(along, DEBRIS_PERIOD) > 1) {
            return null;
        }
        var anchor = along - Math.floorMod(along, DEBRIS_PERIOD);
        var hashX = axis == RoadPlan.Axis.X ? anchor : x;
        var hashZ = axis == RoadPlan.Axis.X ? z : anchor;
        if (SettlementSeed.unit(SettlementSeed.hash(seed, hashX, surfaceY, hashZ, 52)) >= palette.debrisChance()) {
            return null;
        }
        var pick = SettlementSeed.unit(SettlementSeed.hash(seed, hashX, surfaceY, hashZ, 53));
        return palette.debris().get(Math.min(palette.debris().size() - 1, (int) (pick * palette.debris().size())));
    }

    private boolean stepAt(int x, int z) {
        var along = axis == RoadPlan.Axis.X ? x : z;
        var first = axis == RoadPlan.Axis.X ? area.minX() : area.minZ();
        var last = axis == RoadPlan.Axis.X ? area.maxX() : area.maxZ();
        return along == first && yBefore == surfaceY + 1 || along == last && yAfter == surfaceY + 1;
    }

    private BlockState surface(int x, int z) {
        var across = axis == RoadPlan.Axis.X ? z - area.centerZ() : x - area.centerX();
        var halfWidth = axis == RoadPlan.Axis.X ? (area.depth() - 1) / 2 : (area.width() - 1) / 2;
        if (kind == RoadPlan.Kind.INTERSECTION) {
            if (edgeClosed(x, z)) {
                return palette.shoulder();
            }
            return asphalt(x, z);
        }
        if (Math.abs(across) >= halfWidth) {
            return palette.shoulder();
        }
        if (kind == RoadPlan.Kind.END && capRow(x, z)) {
            return palette.shoulder();
        }
        var along = axis == RoadPlan.Axis.X ? x : z;
        if (across == 0 && Math.floorMod(along, DASH * 2) < DASH) {
            return palette.centerLine();
        }
        return asphalt(x, z);
    }

    private boolean capRow(int x, int z) {
        if (axis == RoadPlan.Axis.X) {
            return x == area.minX() && !connects(Side.WEST) || x == area.maxX() && !connects(Side.EAST);
        }
        return z == area.minZ() && !connects(Side.NORTH) || z == area.maxZ() && !connects(Side.SOUTH);
    }

    private boolean edgeClosed(int x, int z) {
        return x == area.minX() && !connects(Side.WEST) || x == area.maxX() && !connects(Side.EAST)
            || z == area.minZ() && !connects(Side.NORTH) || z == area.maxZ() && !connects(Side.SOUTH);
    }

    private boolean connects(Side side) {
        return (connections & side.bit()) != 0;
    }

    private BlockState asphalt(int x, int z) {
        if (palette.cracks().isEmpty()) {
            return palette.surface();
        }
        var roll = SettlementSeed.unit(SettlementSeed.hash(seed, x, surfaceY, z, 50));
        if (roll >= palette.crackChance()) {
            return palette.surface();
        }
        var pick = SettlementSeed.unit(SettlementSeed.hash(seed, x, surfaceY, z, 51));
        return palette.cracks().get(Math.min(palette.cracks().size() - 1, (int) (pick * palette.cracks().size())));
    }
}
